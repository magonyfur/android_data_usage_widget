package com.pawbytes.tracker.tracking

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi
import com.pawbytes.tracker.data.NetId
import com.pawbytes.tracker.data.NetType
import com.pawbytes.tracker.data.Prefs
import com.pawbytes.tracker.util.Permissions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** What the device is connected to right now. */
data class NetworkNow(
    /** Connected Wi-Fi network, or null when Wi-Fi is off / disconnected. */
    val wifi: NetId?,
    /** Mobile carrier of the default data SIM, if there is one. */
    val carrier: NetId?,
    /** True when mobile data is the main connection (no Wi-Fi). */
    val onMobile: Boolean,
    /** False when Wi-Fi is connected but Android hid its name from us. */
    val wifiNameKnown: Boolean,
)

object NetworkInspector {
    /** Key/name used for Wi-Fi whose SSID Android won't reveal (no location access). */
    const val HIDDEN_WIFI_KEY = "?hidden"
    const val HIDDEN_WIFI_NAME = "Mystery Wi-Fi"

    suspend fun inspect(context: Context, prefs: Prefs = Prefs(context)): NetworkNow =
        withContext(Dispatchers.IO) { inspectBlocking(context, prefs) }

    private suspend fun inspectBlocking(context: Context, prefs: Prefs): NetworkNow {
        val cm = context.getSystemService(ConnectivityManager::class.java)
            ?: return NetworkNow(null, carrier(context), onMobile = false, wifiNameKnown = false)

        val wifiNetwork = findNetwork(cm, NetworkCapabilities.TRANSPORT_WIFI)
        val mobileNetwork = findNetwork(cm, NetworkCapabilities.TRANSPORT_CELLULAR)

        var wifi: NetId? = null
        var nameKnown = true
        if (wifiNetwork != null) {
            val ssid = readSsid(context, cm, wifiNetwork)
            if (ssid != null) {
                prefs.rememberSsid(wifiNetwork.networkHandle, ssid)
                wifi = NetId(NetType.WIFI, ssid, ssid)
            } else {
                val cached = prefs.cachedSsid(wifiNetwork.networkHandle)
                if (cached != null) {
                    wifi = NetId(NetType.WIFI, cached, cached)
                } else {
                    nameKnown = false
                    wifi = NetId(NetType.WIFI, HIDDEN_WIFI_KEY, HIDDEN_WIFI_NAME)
                }
            }
        }
        return NetworkNow(
            wifi = wifi,
            carrier = carrier(context),
            onMobile = wifiNetwork == null && mobileNetwork != null,
            wifiNameKnown = nameKnown,
        )
    }

    @Suppress("DEPRECATION")
    private fun findNetwork(cm: ConnectivityManager, transport: Int): Network? {
        // Check the active network first, then everything else (e.g. Wi-Fi underneath a VPN).
        val active = cm.activeNetwork
        if (active != null && cm.getNetworkCapabilities(active)?.hasTransport(transport) == true &&
            cm.getNetworkCapabilities(active)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) != true
        ) {
            return active
        }
        return try {
            cm.allNetworks.firstOrNull { n ->
                val caps = cm.getNetworkCapabilities(n) ?: return@firstOrNull false
                caps.hasTransport(transport) &&
                    !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            }
        } catch (_: SecurityException) {
            null
        }
    }

    private suspend fun readSsid(context: Context, cm: ConnectivityManager, network: Network): String? {
        if (!Permissions.hasFineLocation(context)) return null
        ssidFromWifiManager(context)?.let { return it }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ssidFromCapabilities(cm, network)?.let { return it }
            ssidFromCallback(cm)?.let { return it }
        }
        return null
    }

    @Suppress("DEPRECATION")
    private fun ssidFromWifiManager(context: Context): String? = try {
        val wm = context.applicationContext.getSystemService(WifiManager::class.java)
        cleanSsid(wm?.connectionInfo?.ssid)
    } catch (_: SecurityException) {
        null
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun ssidFromCapabilities(cm: ConnectivityManager, network: Network): String? =
        cleanSsid((cm.getNetworkCapabilities(network)?.transportInfo as? WifiInfo)?.ssid)

    /** Android 12+: a callback asking for location info receives the un-redacted SSID. */
    @RequiresApi(Build.VERSION_CODES.S)
    private suspend fun ssidFromCallback(cm: ConnectivityManager): String? {
        var registered: ConnectivityManager.NetworkCallback? = null
        try {
            return withTimeoutOrNull(1_500) {
                suspendCancellableCoroutine { cont ->
                    val callback = object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
                        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                            val ssid = cleanSsid((caps.transportInfo as? WifiInfo)?.ssid)
                            if (ssid != null && cont.isActive) cont.resume(ssid)
                        }
                    }
                    val request = NetworkRequest.Builder()
                        .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                        .build()
                    try {
                        cm.registerNetworkCallback(request, callback)
                        registered = callback
                    } catch (_: RuntimeException) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        } finally {
            registered?.let { cb -> runCatching { cm.unregisterNetworkCallback(cb) } }
        }
    }

    fun cleanSsid(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        if (raw == WifiManager.UNKNOWN_SSID || raw == "0x" || raw == "<unknown ssid>") return null
        val s = raw.removeSurrounding("\"").trim()
        return s.ifEmpty { null }
    }

    /** Name of the carrier on the default data SIM. Needs no permission. */
    fun carrier(context: Context): NetId? = try {
        val base = context.getSystemService(TelephonyManager::class.java)
        if (base == null) {
            null
        } else {
            val subId = SubscriptionManager.getDefaultDataSubscriptionId()
            val tm = if (subId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) base.createForSubscriptionId(subId) else base
            val name = tm.simOperatorName?.takeIf { it.isNotBlank() }
                ?: tm.networkOperatorName?.takeIf { it.isNotBlank() }
            val code = tm.simOperator?.takeIf { it.isNotBlank() }
            when {
                name != null -> NetId(NetType.MOBILE, code ?: name.lowercase(), name)
                code != null -> NetId(NetType.MOBILE, code, "Carrier $code")
                else -> null
            }
        }
    } catch (_: RuntimeException) {
        null
    }
}
