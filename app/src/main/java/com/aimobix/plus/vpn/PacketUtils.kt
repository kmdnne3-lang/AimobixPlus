package com.aimobix.plus.vpn

/**
 * Minimal IPv4 / UDP / TCP packet helpers for the DNS Shield tunnel.
 * Only what the service needs: parse inbound packets, craft DNS answers,
 * NXDOMAIN replies and TCP RSTs.
 */
object PacketUtils {

    const val PROTO_TCP = 6
    const val PROTO_UDP = 17

    class IpHeader(
        val valid: Boolean,
        val protocol: Int,
        val srcIp: ByteArray,
        val dstIp: ByteArray,
        val totalLen: Int,
        val headerLen: Int,
        val fragmentOffset: Int
    )

    fun parseIpv4(packet: ByteArray, len: Int): IpHeader {
        if (len < 20) return IpHeader(false, 0, ByteArray(4), ByteArray(4), 0, 0, 0)
        val version = (packet[0].toInt() shr 4) and 0xF
        if (version != 4) return IpHeader(false, 0, ByteArray(4), ByteArray(4), 0, 0, 0)
        val ihl = (packet[0].toInt() and 0xF) * 4
        if (ihl < 20 || len < ihl) return IpHeader(false, 0, ByteArray(4), ByteArray(4), 0, 0, 0)
        val totalLen = ((packet[2].toInt() and 0xFF) shl 8) or (packet[3].toInt() and 0xFF)
        val flagsFrag = ((packet[6].toInt() and 0xFF) shl 8) or (packet[7].toInt() and 0xFF)
        val fragOffset = flagsFrag and 0x1FFF
        val protocol = packet[9].toInt() and 0xFF
        val src = packet.copyOfRange(12, 16)
        val dst = packet.copyOfRange(16, 20)
        return IpHeader(true, protocol, src, dst, minOf(totalLen, len), ihl, fragOffset)
    }

    /** Builds a complete IPv4 + UDP packet. UDP checksum = 0 (allowed for IPv4). */
    fun buildUdp4(srcIp: ByteArray, dstIp: ByteArray, srcPort: Int, dstPort: Int, payload: ByteArray): ByteArray {
        val total = 20 + 8 + payload.size
        val buf = ByteArray(total)
        buf[0] = 0x45
        buf[1] = 0x00
        buf[2] = (total shr 8).toByte()
        buf[3] = (total and 0xFF).toByte()
        buf[4] = 0x00
        buf[5] = 0x00
        buf[6] = 0x40
        buf[7] = 0x00
        buf[8] = 64
        buf[9] = PROTO_UDP.toByte()
        System.arraycopy(srcIp, 0, buf, 12, 4)
        System.arraycopy(dstIp, 0, buf, 16, 4)
        val checksum = ipv4Checksum(buf, 0, 20)
        buf[10] = ((checksum shr 8) and 0xFF).toByte()
        buf[11] = (checksum and 0xFF).toByte()

        buf[20] = ((srcPort shr 8) and 0xFF).toByte()
        buf[21] = (srcPort and 0xFF).toByte()
        buf[22] = ((dstPort shr 8) and 0xFF).toByte()
        buf[23] = (dstPort and 0xFF).toByte()
        val udpLen = 8 + payload.size
        buf[24] = ((udpLen shr 8) and 0xFF).toByte()
        buf[25] = (udpLen and 0xFF).toByte()
        buf[26] = 0
        buf[27] = 0
        System.arraycopy(payload, 0, buf, 28, payload.size)
        return buf
    }

    /**
     * Builds a TCP RST answering an inbound TCP packet so clients fail fast
     * instead of hanging (used for TCP DNS which the shield does not proxy).
     */
    fun buildTcpRst(packet: ByteArray, header: IpHeader): ByteArray? {
        if (header.totalLen < header.headerLen + 20) return null
        val tcpOff = header.headerLen
        val srcPort = ((packet[tcpOff].toInt() and 0xFF) shl 8) or (packet[tcpOff + 1].toInt() and 0xFF)
        val dstPort = ((packet[tcpOff + 2].toInt() and 0xFF) shl 8) or (packet[tcpOff + 3].toInt() and 0xFF)
        val seq = readInt32(packet, tcpOff + 4)
        val ack = readInt32(packet, tcpOff + 8)
        val dataOffset = ((packet[tcpOff + 12].toInt() shr 4) and 0xF) * 4
        val payloadLen = header.totalLen - header.headerLen - dataOffset

        val total = 20 + 20
        val buf = ByteArray(total)
        // IPv4
        buf[0] = 0x45
        buf[1] = 0x00
        buf[2] = (total shr 8).toByte()
        buf[3] = (total and 0xFF).toByte()
        buf[6] = 0x40
        buf[8] = 64
        buf[9] = PROTO_TCP.toByte()
        System.arraycopy(header.dstIp, 0, buf, 12, 4)  // response src = original dst
        System.arraycopy(header.srcIp, 0, buf, 16, 4)  // response dst = original src
        val ipChecksum = ipv4Checksum(buf, 0, 20)
        buf[10] = ((ipChecksum shr 8) and 0xFF).toByte()
        buf[11] = (ipChecksum and 0xFF).toByte()
        // TCP (RST + ACK)
        buf[20] = ((dstPort shr 8) and 0xFF).toByte()
        buf[21] = (dstPort and 0xFF).toByte()
        buf[22] = ((srcPort shr 8) and 0xFF).toByte()
        buf[23] = (srcPort and 0xFF).toByte()
        writeInt32(buf, 24, ack)                 // seq = incoming ack
        writeInt32(buf, 28, seq + payloadLen)    // ack = incoming seq + payload
        buf[32] = 0x50
        buf[33] = 0x14                           // RST | ACK
        writeInt16(buf, 34, 0)                   // window
        val tcpChecksum = tcpChecksum(buf, 20, 20, header.dstIp, header.srcIp)
        buf[36] = ((tcpChecksum shr 8) and 0xFF).toByte()
        buf[37] = (tcpChecksum and 0xFF).toByte()
        return buf
    }

    /** Extracts the first question name of a DNS message, e.g. "ads.example.com". */
    fun dnsQueryName(dnsMsg: ByteArray, off: Int, len: Int): String? {
        if (len < 14) return null
        val sb = StringBuilder()
        var p = off + 12
        while (p < off + len) {
            val labelLen = dnsMsg[p].toInt() and 0xFF
            if (labelLen == 0) break
            if (p + 1 + labelLen > off + len || sb.length > 253) return null
            if (sb.isNotEmpty()) sb.append('.')
            for (i in 1..labelLen) sb.append((dnsMsg[p + i].toInt() and 0xFF).toChar())
            p += 1 + labelLen
        }
        val name = sb.toString().lowercase()
        return if (name.isEmpty()) null else name
    }

    /**
     * Builds a DNS response carrying the given RCODE (3 = NXDOMAIN, 2 = SERVFAIL)
     * for the supplied query message.
     */
    fun buildDnsErrorResponse(query: ByteArray, off: Int, len: Int, rcode: Int): ByteArray? {
        if (len < 12) return null
        // find end of question section
        var p = off + 12
        while (p < off + len) {
            val labelLen = query[p].toInt() and 0xFF
            if (labelLen == 0) break
            p += 1 + labelLen
        }
        if (p + 4 > off + len) return null
        val questionEnd = p + 4
        val response = ByteArray(12 + (questionEnd - (off + 12)))
        System.arraycopy(query, off, response, 0, response.size)
        response[0] = (response[0].toInt() or 0x80).toByte()          // QR = response
        response[2] = (response[2].toInt() and 0x7F).toByte()         // keep RD
        response[3] = ((response[3].toInt() and 0xF0) or (rcode and 0xF)).toByte()
        response[6] = 0; response[7] = 0                              // ANCOUNT = 0
        response[8] = 0; response[9] = 0                              // NSCOUNT = 0
        response[10] = 0; response[11] = 0                            // ARCOUNT = 0
        return response
    }

    // ---------- low level ----------

    private fun ipv4Checksum(header: ByteArray, off: Int, len: Int): Int {
        var sum = 0
        var i = off
        while (i < off + len) {
            sum += ((header[i].toInt() and 0xFF) shl 8) or (header[i + 1].toInt() and 0xFF)
            i += 2
        }
        while (sum > 0xFFFF) sum = (sum and 0xFFFF) + (sum shr 16)
        return (sum.inv()) and 0xFFFF
    }

    private fun tcpChecksum(packet: ByteArray, tcpOff: Int, tcpLen: Int, srcIp: ByteArray, dstIp: ByteArray): Int {
        var sum = 0
        // pseudo header (src, dst, zero byte, protocol, tcp length)
        var i = 0
        while (i < 4) {
            sum += ((srcIp[i].toInt() and 0xFF) shl 8) or (srcIp[i + 1].toInt() and 0xFF)
            sum += ((dstIp[i].toInt() and 0xFF) shl 8) or (dstIp[i + 1].toInt() and 0xFF)
            i += 2
        }
        sum += PROTO_TCP
        sum += tcpLen
        // TCP segment
        i = 0
        while (i < tcpLen - 1) {
            sum += ((packet[tcpOff + i].toInt() and 0xFF) shl 8) or (packet[tcpOff + i + 1].toInt() and 0xFF)
            i += 2
        }
        if (i < tcpLen) sum += (packet[tcpOff + i].toInt() and 0xFF) shl 8
        while (sum > 0xFFFF) sum = (sum and 0xFFFF) + (sum shr 16)
        return (sum.inv()) and 0xFFFF
    }

    private fun readInt32(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 24) or ((b[off + 1].toInt() and 0xFF) shl 16) or
            ((b[off + 2].toInt() and 0xFF) shl 8) or (b[off + 3].toInt() and 0xFF)

    private fun writeInt32(b: ByteArray, off: Int, v: Int) {
        b[off] = (v shr 24).toByte(); b[off + 1] = (v shr 16).toByte()
        b[off + 2] = (v shr 8).toByte(); b[off + 3] = v.toByte()
    }

    private fun writeInt16(b: ByteArray, off: Int, v: Int) {
        b[off] = ((v shr 8) and 0xFF).toByte(); b[off + 1] = (v and 0xFF).toByte()
    }
}
