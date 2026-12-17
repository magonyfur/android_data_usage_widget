package com.pawbytes.tracker.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.pawbytes.tracker.tracking.Counters
import com.pawbytes.tracker.tracking.SamplerState
import com.pawbytes.tracker.tracking.UsageRow

/**
 * Local store for the sniffer: one row per (local hour, network) with bytes in/out, plus the
 * sampler's last reading. Both are written in a single transaction so a crash can never count
 * the same bytes twice.
 */
class UsageDb private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE hourly (
                hour_start INTEGER NOT NULL,
                net_type INTEGER NOT NULL,
                net_key TEXT NOT NULL,
                net_name TEXT NOT NULL,
                rx INTEGER NOT NULL DEFAULT 0,
                tx INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY (hour_start, net_type, net_key)
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX idx_hourly_net ON hourly(net_type, net_key, hour_start)")
        db.execSQL(
            """
            CREATE TABLE sampler_state (
                id INTEGER PRIMARY KEY CHECK (id = 1),
                time INTEGER NOT NULL,
                boot_id INTEGER NOT NULL,
                total_rx INTEGER NOT NULL,
                total_tx INTEGER NOT NULL,
                mobile_rx INTEGER NOT NULL,
                mobile_tx INTEGER NOT NULL,
                wifi_key TEXT,
                wifi_name TEXT,
                carrier_key TEXT,
                carrier_name TEXT,
                on_mobile INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        createNicknames(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // 1 -> 2: nicknames for networks.
        if (oldVersion < 2) createNicknames(db)
    }

    private fun createNicknames(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS nicknames (
                net_type INTEGER NOT NULL,
                net_key TEXT NOT NULL,
                nickname TEXT NOT NULL,
                PRIMARY KEY (net_type, net_key)
            )
            """.trimIndent(),
        )
    }

    fun readState(): SamplerState? {
        readableDatabase.rawQuery("SELECT * FROM sampler_state WHERE id = 1", null).use { c ->
            if (!c.moveToFirst()) return null
            fun str(col: String) = c.getColumnIndexOrThrow(col).let { if (c.isNull(it)) null else c.getString(it) }
            fun long(col: String) = c.getLong(c.getColumnIndexOrThrow(col))
            val wifiKey = str("wifi_key")
            val carrierKey = str("carrier_key")
            return SamplerState(
                time = long("time"),
                bootId = long("boot_id"),
                counters = Counters(long("total_rx"), long("total_tx"), long("mobile_rx"), long("mobile_tx")),
                wifi = wifiKey?.let { NetId(NetType.WIFI, it, str("wifi_name") ?: it) },
                carrier = carrierKey?.let { NetId(NetType.MOBILE, it, str("carrier_name") ?: it) },
                onMobile = long("on_mobile") != 0L,
            )
        }
    }

    /** Adds [rows] to the hourly table and stores [state], atomically. */
    fun applySample(rows: List<UsageRow>, state: SamplerState) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val update = db.compileStatement(
                "UPDATE hourly SET rx = rx + ?, tx = tx + ?, net_name = ? " +
                    "WHERE hour_start = ? AND net_type = ? AND net_key = ?",
            )
            val insert = db.compileStatement(
                "INSERT INTO hourly (hour_start, net_type, net_key, net_name, rx, tx) VALUES (?, ?, ?, ?, ?, ?)",
            )
            for (row in rows) {
                update.clearBindings()
                update.bindLong(1, row.traffic.rx)
                update.bindLong(2, row.traffic.tx)
                update.bindString(3, row.net.name)
                update.bindLong(4, row.hourStart)
                update.bindLong(5, row.net.type.code.toLong())
                update.bindString(6, row.net.key)
                if (update.executeUpdateDelete() == 0) {
                    insert.clearBindings()
                    insert.bindLong(1, row.hourStart)
                    insert.bindLong(2, row.net.type.code.toLong())
                    insert.bindString(3, row.net.key)
                    insert.bindString(4, row.net.name)
                    insert.bindLong(5, row.traffic.rx)
                    insert.bindLong(6, row.traffic.tx)
                    insert.executeInsert()
                }
            }
            val cv = ContentValues().apply {
                put("id", 1)
                put("time", state.time)
                put("boot_id", state.bootId)
                put("total_rx", state.counters.totalRx)
                put("total_tx", state.counters.totalTx)
                put("mobile_rx", state.counters.mobileRx)
                put("mobile_tx", state.counters.mobileTx)
                put("wifi_key", state.wifi?.key)
                put("wifi_name", state.wifi?.name)
                put("carrier_key", state.carrier?.key)
                put("carrier_name", state.carrier?.name)
                put("on_mobile", if (state.onMobile) 1 else 0)
            }
            db.insertWithOnConflict("sampler_state", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Wi-Fi / mobile totals per stored hour in [from, to). */
    fun hourlyByType(from: Long, to: Long): Map<Long, Map<NetType, Traffic>> {
        val out = HashMap<Long, MutableMap<NetType, Traffic>>()
        readableDatabase.rawQuery(
            "SELECT hour_start, net_type, SUM(rx), SUM(tx) FROM hourly " +
                "WHERE hour_start >= ? AND hour_start < ? GROUP BY hour_start, net_type",
            arrayOf(from.toString(), to.toString()),
        ).use { c ->
            while (c.moveToNext()) {
                val type = NetType.of(c.getInt(1))
                val map = out.getOrPut(c.getLong(0)) { HashMap() }
                map[type] = (map[type] ?: Traffic.ZERO) + Traffic(c.getLong(2), c.getLong(3))
            }
        }
        return out
    }

    /** Per-network totals for hours in [from, to), biggest first. */
    fun networkTotals(from: Long, to: Long): List<NetworkUsage> {
        val out = ArrayList<NetworkUsage>()
        readableDatabase.rawQuery(
            "SELECT net_type, net_key, " +
                "(SELECT h2.net_name FROM hourly h2 WHERE h2.net_type = h.net_type AND h2.net_key = h.net_key " +
                "ORDER BY h2.hour_start DESC LIMIT 1), " +
                "SUM(rx), SUM(tx), MIN(hour_start), MAX(hour_start) FROM hourly h " +
                "WHERE hour_start >= ? AND hour_start < ? GROUP BY net_type, net_key " +
                "ORDER BY SUM(rx) + SUM(tx) DESC",
            arrayOf(from.toString(), to.toString()),
        ).use { c ->
            while (c.moveToNext()) {
                val type = NetType.of(c.getInt(0))
                val key = c.getString(1)
                out += NetworkUsage(
                    id = NetId(type, key, c.getString(2) ?: key),
                    traffic = Traffic(c.getLong(3), c.getLong(4)),
                    firstSeen = c.getLong(5),
                    lastSeen = c.getLong(6),
                )
            }
        }
        return out
    }

    /** Hourly bytes of one network in [from, to): hour start -> traffic. */
    fun networkHourly(type: NetType, key: String, from: Long, to: Long): Map<Long, Traffic> {
        val out = HashMap<Long, Traffic>()
        readableDatabase.rawQuery(
            "SELECT hour_start, rx, tx FROM hourly WHERE net_type = ? AND net_key = ? " +
                "AND hour_start >= ? AND hour_start < ?",
            arrayOf(type.code.toString(), key, from.toString(), to.toString()),
        ).use { c ->
            while (c.moveToNext()) out[c.getLong(0)] = Traffic(c.getLong(1), c.getLong(2))
        }
        return out
    }

    /** Total bytes of [type] in [from, to). */
    fun totalOf(type: NetType, from: Long, to: Long): Traffic =
        readableDatabase.rawQuery(
            "SELECT SUM(rx), SUM(tx) FROM hourly WHERE net_type = ? AND hour_start >= ? AND hour_start < ?",
            arrayOf(type.code.toString(), from.toString(), to.toString()),
        ).use { c -> if (c.moveToFirst()) Traffic(c.getLong(0), c.getLong(1)) else Traffic.ZERO }

    /** Every stored row, oldest first, for CSV export. */
    fun forEachRow(block: (hourStart: Long, type: NetType, key: String, name: String, traffic: Traffic) -> Unit) {
        readableDatabase.rawQuery(
            "SELECT hour_start, net_type, net_key, net_name, rx, tx FROM hourly ORDER BY hour_start, net_type, net_key",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                block(c.getLong(0), NetType.of(c.getInt(1)), c.getString(2), c.getString(3), Traffic(c.getLong(4), c.getLong(5)))
            }
        }
    }

    /** Nicknames the user gave networks: (type, key) -> nickname. */
    fun nicknames(): Map<Pair<NetType, String>, String> {
        val out = HashMap<Pair<NetType, String>, String>()
        readableDatabase.rawQuery("SELECT net_type, net_key, nickname FROM nicknames", null).use { c ->
            while (c.moveToNext()) out[NetType.of(c.getInt(0)) to c.getString(1)] = c.getString(2)
        }
        return out
    }

    /** Sets a network's nickname; a blank [nickname] goes back to the real name. */
    fun setNickname(type: NetType, key: String, nickname: String?) {
        val name = nickname?.trim().orEmpty()
        if (name.isEmpty()) {
            writableDatabase.delete("nicknames", "net_type = ? AND net_key = ?", arrayOf(type.code.toString(), key))
        } else {
            val cv = ContentValues().apply {
                put("net_type", type.code)
                put("net_key", key)
                put("nickname", name)
            }
            writableDatabase.insertWithOnConflict("nicknames", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    /** When the sniffer recorded its first bytes, or null if it hasn't yet. */
    fun firstRecordedHour(): Long? =
        readableDatabase.rawQuery("SELECT MIN(hour_start) FROM hourly", null).use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
        }

    fun pruneOlderThan(time: Long) {
        writableDatabase.delete("hourly", "hour_start < ?", arrayOf(time.toString()))
    }

    /** Forgets all recorded usage; the sampler keeps counting from now on. */
    fun clearUsage() {
        writableDatabase.delete("hourly", null, null)
    }

    companion object {
        private const val DB_NAME = "pawbytes.db"
        private const val DB_VERSION = 2

        @Volatile
        private var instance: UsageDb? = null

        fun get(context: Context): UsageDb =
            instance ?: synchronized(this) {
                instance ?: UsageDb(context).also { instance = it }
            }
    }
}
