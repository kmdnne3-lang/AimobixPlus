package com.aimobix.plus.model

/** Connection lifecycle of the VPN engine. */
enum class VpnState { IDLE, CONNECTING, CONNECTED, DISCONNECTING }

/** Live statistics gathered from the VPN tunnel. */
data class VpnStats(
    val startedAtMillis: Long = 0L,
    val bytesIn: Long = 0L,
    val bytesOut: Long = 0L,
    val dnsQueries: Long = 0L,
    val blockedQueries: Long = 0L
)

/** Public IP / rough location shown on the home screen. */
data class NetInfo(
    val ip: String? = null,
    val country: String? = null,
    val city: String? = null,
    val flag: String? = null
)

/** A third-party VPN config imported by the user (stored encrypted). */
data class ImportedConfig(
    val id: Long,
    val protocol: String,
    val server: String,
    val port: Int,
    val remark: String,
    val raw: String,
    val createdAt: Long
)

/** One entry of the in-app connection log (never contains sensitive data). */
data class LogEntry(
    val timestamp: Long,
    val level: String,
    val message: String
)

/** Lightweight info about an installed app (for VPN exclusion picker). */
data class AppItem(
    val packageName: String,
    val label: String
)
