package com.aimobix.plus.data

import android.content.Context
import com.aimobix.plus.model.LogEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/**
 * Central in-app connection log.
 *
 * Privacy rules:
 *  - no credentials, config payloads, IPs of private hosts or user content are logged;
 *  - entries stay on the device (plain file under filesDir) and never leave it
 *    unless the user exports them explicitly.
 */
class LogRepository(private val context: Context) {

    companion object {
        private const val MAX_ENTRIES = 1000
        private const val LEVEL_INFO = "INFO"
        private const val LEVEL_ERROR = "ERROR"
        private const val LEVEL_STATUS = "STATUS"
        private val INSTANCE_LOCK = Any()
        private var instance: LogRepository? = null

        fun get(context: Context): LogRepository = synchronized(INSTANCE_LOCK) {
            instance ?: LogRepository(context.applicationContext).also { instance = it }
        }
    }

    private val file = File(context.filesDir, "connection.log")
    private val _entries = MutableStateFlow<List<LogEntry>>(load())

    val entries: StateFlow<List<LogEntry>> = _entries

    private fun load(): List<LogEntry> = try {
        file.readLines().takeLast(MAX_ENTRIES).mapNotNull { line ->
            val parts = line.split(" | ", limit = 3)
            if (parts.size == 3) {
                parts[0].toLongOrNull()?.let { LogEntry(it, parts[1], parts[2]) }
            } else null
        }
    } catch (_: Exception) {
        emptyList()
    }

    private fun persist(entries: List<LogEntry>) {
        try {
            file.writeText(entries.joinToString("\n") { "${it.timestamp} | ${it.level} | ${it.message}" })
        } catch (_: Exception) {
            // logging must never crash the app
        }
    }

    @Synchronized
    fun log(level: String, message: String) {
        val entry = LogEntry(System.currentTimeMillis(), level, message.take(300))
        val updated = (_entries.value + entry).takeLast(MAX_ENTRIES)
        _entries.value = updated
        persist(updated)
    }

    fun info(message: String) = log(LEVEL_INFO, message)
    fun error(message: String) = log(LEVEL_ERROR, message)
    fun status(message: String) = log(LEVEL_STATUS, message)

    @Synchronized
    fun clear() {
        _entries.value = emptyList()
        try {
            file.delete()
        } catch (_: Exception) {
        }
    }

    /** Plain-text export, used by the Logs screen "Export" action. */
    fun exportText(): String = _entries.value.joinToString("\n") { entry ->
        val date = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US)
            .format(java.util.Date(entry.timestamp))
        "$date [${entry.level}] ${entry.message}"
    }
}
