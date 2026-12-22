package com.aimobix.plus.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.aimobix.plus.MainActivity
import com.aimobix.plus.R
import com.aimobix.plus.data.LogRepository
import com.aimobix.plus.data.SettingsRepository
import com.aimobix.plus.model.VpnState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Aimobix Plus — DNS Shield.
 *
 * A real, standard Android VpnService: it creates a TUN interface that carries
 * only the device's DNS traffic (the VPN provides the local resolver
 * 10.111.222.3 and routes it into the tunnel), forwards every query to the
 * upstream DNS chosen by the user, and optionally answers ad/tracker names
 * with NXDOMAIN. All other traffic keeps its normal network path, so no
 * third-party tunneling SDK is required.
 */
class DnsVpnService : VpnService() {

    companion object {
        const val ACTION_CONNECT = "com.aimobix.plus.CONNECT"
        const val ACTION_DISCONNECT = "com.aimobix.plus.DISCONNECT"
        private const val VPN_DNS_ALIAS = "10.111.222.3"
        private const val CHANNEL_ID = "aimobix_vpn_channel"
        private const val NOTIFICATION_ID = 11
    }

    private val running = AtomicBoolean(false)
    private var tunInterface: ParcelFileDescriptor? = null
    private var serviceScope: CoroutineScope? = null
    private var readerThread: Thread? = null
    private lateinit var logger: LogRepository
    private var upstreamDns: String = "1.1.1.1"
    private var adblockEnabled: Boolean = true
    private var showIpInNotification: Boolean = false
    private var lastKnownIp: String = ""
    private val writeLock = Any()

    override fun onCreate() {
        super.onCreate()
        logger = LogRepository.get(this)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISCONNECT -> {
                stopVpn()
                stopSelf()
            }
            else -> startVpn()
        }
        return START_NOT_STICKY
    }

    // ------------------------------------------------------------------ VPN

    private fun loadSettings() {
        val settings = runBlocking { SettingsRepository(this@DnsVpnService).settings.first() }
        upstreamDns = settings.resolvedDns()
        adblockEnabled = settings.adblock
        showIpInNotification = settings.showIpInNotification
        if (upstreamDns.isBlank()) upstreamDns = "1.1.1.1"
    }

    private fun startVpn() {
        if (running.get()) return
        VpnStateHolder.updateState(VpnState.CONNECTING)
        logger.status("Connecting DNS Shield (upstream DNS: $upstreamDns)")

        loadSettings()

        val fd = try {
            establishTunnel()
        } catch (e: Exception) {
            logger.error("Tunnel error: ${e.message ?: "unknown"}")
            null
        }

        if (fd == null) {
            VpnStateHolder.updateState(VpnState.IDLE)
            logger.error("Failed to establish VPN interface")
            stopSelf()
            return
        }

        tunInterface = fd
        VpnStateHolder.resetStats()
        VpnStateHolder.setActiveDns(upstreamDns)
        running.set(true)
        VpnStateHolder.updateState(VpnState.CONNECTED)
        logger.status("DNS Shield connected")

        startForeground(NOTIFICATION_ID, buildNotification())

        serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob()).also { scope ->
            scope.launch { notificationRefresher() }
            readerThread = Thread({ packetLoop(fd) }, "aimobix-packet-loop").apply { start() }
        }
    }

    private fun establishTunnel(): ParcelFileDescriptor? {
        val builder = Builder()
            .setSession("Aimobix Plus — DNS Shield")
            .setMtu(1500)
            .addAddress("10.111.222.1", 32)
            .addDnsServer(VPN_DNS_ALIAS)
            .addRoute(VPN_DNS_ALIAS, 32)

        // Apps excluded by the user fully bypass the tunnel.
        val excluded = runBlocking { SettingsRepository(this@DnsVpnService).settings.first().excludedApps }
        excluded.forEach { pkg ->
            try {
                builder.addDisallowedApplication(pkg)
            } catch (_: Exception) {
                logger.error("Could not exclude app: $pkg")
            }
        }
        return builder.establish()
    }

    private fun stopVpn() {
        if (!running.getAndSet(false) && tunInterface == null) return
        VpnStateHolder.updateState(VpnState.DISCONNECTING)
        logger.status("Disconnecting DNS Shield")
        try {
            serviceScope?.cancel()
            serviceScope = null
        } catch (_: Exception) {
        }
        try {
            readerThread?.interrupt()
            readerThread = null
        } catch (_: Exception) {
        }
        try {
            tunInterface?.close()
        } catch (_: Exception) {
        }
        tunInterface = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        val stats = VpnStateHolder.stats.value
        logger.status(
            "Disconnected · queries=${stats.dnsQueries} blocked=${stats.blockedQueries} " +
                "in=${stats.bytesIn} out=${stats.bytesOut}"
        )
        VpnStateHolder.updateState(VpnState.IDLE)
    }

    // -------------------------------------------------------- packet engine

    private fun packetLoop(fd: ParcelFileDescriptor) {
        val input = FileInputStream(fd.fileDescriptor)
        val output = FileOutputStream(fd.fileDescriptor)
        val buffer = ByteArray(65535)
        val aliasBytes = InetAddress.getByName(VPN_DNS_ALIAS).address
        val scope = serviceScope ?: return

        try {
            while (running.get() && !Thread.currentThread().isInterrupted) {
                val readLen = input.read(buffer)
                if (readLen <= 0) continue
                VpnStateHolder.addBytes(down = readLen.toLong(), up = 0L)

                var offset = 0
                while (offset + 20 <= readLen) {
                    val header = PacketUtils.parseIpv4(buffer, readLen - offset)
                    if (!header.valid || header.totalLen <= 0) break
                    val packetEnd = offset + header.totalLen
                    if (packetEnd > readLen) break

                    val dstPort: Int
                    val srcPort: Int
                    when (header.protocol) {
                        PacketUtils.PROTO_UDP -> {
                            srcPort = ((buffer[offset + header.headerLen].toInt() and 0xFF) shl 8) or
                                (buffer[offset + header.headerLen + 1].toInt() and 0xFF)
                            dstPort = ((buffer[offset + header.headerLen + 2].toInt() and 0xFF) shl 8) or
                                (buffer[offset + header.headerLen + 3].toInt() and 0xFF)
                            val isDnsToAlias = dstPort == 53 && header.dstIp.contentEquals(aliasBytes)
                            if (isDnsToAlias && header.fragmentOffset == 0) {
                                val dnsOff = offset + header.headerLen + 8
                                val dnsLen = header.totalLen - header.headerLen - 8
                                if (dnsLen > 12) {
                                    val packetCopy = buffer.copyOfRange(offset, packetEnd)
                                    val srcIpCopy = header.srcIp.copyOf()
                                    val srcPortCopy = srcPort
                                    scope.launch {
                                        handleDnsQuery(packetCopy, dnsOff, dnsLen, srcIpCopy, srcPortCopy, output)
                                    }
                                }
                            } else {
                                // Only the resolver alias is routed here; drop strays.
                            }
                        }
                        PacketUtils.PROTO_TCP -> {
                            // Close TCP DNS attempts gracefully so clients fall back to UDP.
                            val rst = PacketUtils.buildTcpRst(buffer.copyOfRange(offset, packetEnd), header)
                            if (rst != null) {
                                synchronized(writeLock) { runCatching { output.write(rst) } }
                            }
                        }
                        else -> {
                            // non-TCP/UDP: nothing to do inside a DNS-only tunnel
                        }
                    }
                    offset = packetEnd
                }
            }
        } catch (_: InterruptedException) {
            // normal shutdown
        } catch (e: Exception) {
            if (running.get()) {
                logger.error("Tunnel loop stopped: ${e.message ?: "unknown"}")
            }
        } finally {
            try {
                output.flush()
            } catch (_: Exception) {
            }
        }
    }

    /** Forwards one DNS query to the upstream resolver and writes the reply into the TUN. */
    private fun handleDnsQuery(
        packet: ByteArray,
        dnsOff: Int,
        dnsLen: Int,
        clientIp: ByteArray,
        clientPort: Int,
        output: FileOutputStream
    ) {
        val queryName = PacketUtils.dnsQueryName(packet, dnsOff, dnsLen) ?: ""
        VpnStateHolder.addQueries(queries = 1, blocked = 0)
        val aliasBytes = InetAddress.getByName(VPN_DNS_ALIAS).address

        if (adblockEnabled && queryName.isNotEmpty() && DnsBlocklist.shouldBlock(queryName)) {
            val blocked = PacketUtils.buildDnsErrorResponse(packet, dnsOff, dnsLen, rcode = 3)
            if (blocked != null) {
                val response = PacketUtils.buildUdp4(
                    aliasBytes, clientIp, 53, clientPort, blocked
                )
                synchronized(writeLock) {
                    runCatching { output.write(response) }
                }
                VpnStateHolder.addQueries(0, 1)
            }
            return
        }

        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket()
            protect(socket) // critical: upstream traffic must bypass our own TUN
            socket.soTimeout = 4000

            val upstreamAddr = InetAddress.getByName(upstreamDns)
            val upstream = InetSocketAddress(upstreamAddr, 53)
            val sendBuf = packet.copyOfRange(dnsOff, dnsOff + dnsLen)
            socket.send(DatagramPacket(sendBuf, sendBuf.size, upstream))

            val recvBuf = ByteArray(4096)
            val recv = DatagramPacket(recvBuf, recvBuf.size)
            socket.receive(recv)
            val answerLen = recv.length
            VpnStateHolder.addBytes(0, answerLen.toLong())

            val answer = recvBuf.copyOf(answerLen)
            val response = PacketUtils.buildUdp4(
                aliasBytes, clientIp, 53, clientPort, answer
            )
            synchronized(writeLock) {
                runCatching { output.write(response) }
            }
        } catch (_: Exception) {
            // Resolver unreachable: answer SERVFAIL so the client retries fast.
            val fail = PacketUtils.buildDnsErrorResponse(packet, dnsOff, dnsLen, rcode = 2)
            if (fail != null) {
                val response = PacketUtils.buildUdp4(aliasBytes, clientIp, 53, clientPort, fail)
                synchronized(writeLock) {
                    runCatching { output.write(response) }
                }
            }
            if (queryName.isNotEmpty()) {
                logger.error("DNS lookup failed for $queryName")
            }
        } finally {
            socket?.close()
        }
    }

    // ---------------------------------------------------------- notification

    private fun createChannel() {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notif_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val disconnect = PendingIntent.getService(
            this, 1,
            Intent(this, DnsVpnService::class.java).setAction(ACTION_DISCONNECT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = if (showIpInNotification && lastKnownIp.isNotBlank()) {
            "$upstreamDns · $lastKnownIp"
        } else {
            upstreamDns
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_shield)
            .setContentTitle(getString(R.string.notif_connected_title))
            .setContentText(getString(R.string.notif_connected_text, text))
            .setContentIntent(openApp)
            .addAction(0, getString(R.string.notif_disconnect), disconnect)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    /** Keeps the ongoing notification informative (queries / blocked counters). */
    private suspend fun notificationRefresher() {
        while (serviceScope?.isActive == true) {
            delay(10_000)
            val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            val stats = VpnStateHolder.stats.value
            val extra = getString(R.string.vpn_dns_query_count, stats.dnsQueries, stats.blockedQueries)
            val notification = NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_shield)
                .setContentTitle(getString(R.string.notif_connected_title))
                .setContentText(
                    getString(R.string.notif_connected_text, upstreamDns) + "  " + extra
                )
                .setOngoing(true)
                .build()
            runCatching { manager.notify(NOTIFICATION_ID, notification) }
        }
    }

    override fun onRevoke() {
        logger.status("VPN permission revoked by the system")
        stopVpn()
        stopSelf()
    }

    override fun onDestroy() {
        stopVpn()
        super.onDestroy()
    }
}
