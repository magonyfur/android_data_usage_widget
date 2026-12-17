package com.pawbytes.tracker.util

/** Minimal RFC 4180 CSV writer (CRLF line endings, quotes only where needed). */
object Csv {
    fun build(header: List<String>, rows: List<List<Any?>>): String {
        val sb = StringBuilder()
        sb.append(header.joinToString(",") { field(it) }).append("\r\n")
        rows.forEach { row -> sb.append(row.joinToString(",") { field(it) }).append("\r\n") }
        return sb.toString()
    }

    fun field(value: Any?): String {
        val s = value?.toString() ?: ""
        val needsQuotes = s.any { it == ',' || it == '"' || it == '\n' || it == '\r' } || s != s.trim()
        return if (needsQuotes) "\"" + s.replace("\"", "\"\"") + "\"" else s
    }
}
