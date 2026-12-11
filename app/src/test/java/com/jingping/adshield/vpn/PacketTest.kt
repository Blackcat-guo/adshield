package com.jingping.adshield.vpn

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PacketTest {

    private val dnsPayload = byteArrayOf(
        0x12, 0x34, 0x01, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00
    )

    private fun u16(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)

    private fun putU16(data: ByteArray, offset: Int, value: Int) {
        data[offset] = ((value shr 8) and 0xFF).toByte()
        data[offset + 1] = (value and 0xFF).toByte()
    }

    /** 折叠后的 16 位反码和；包含校验字段时整包应为 0xFFFF。 */
    private fun sum16(data: ByteArray, offset: Int, length: Int): Int {
        var sum = 0L
        var i = offset
        while (i < offset + length - 1) {
            sum += u16(data, i).toLong()
            i += 2
        }
        if (i < offset + length) sum += ((data[i].toInt() and 0xFF) shl 8).toLong()
        while (sum shr 16 != 0L) sum = (sum and 0xFFFF) + (sum shr 16)
        return (sum and 0xFFFF).toInt()
    }

    /** 16 位反码和取反，用于生成 IPv4 头校验和。 */
    private fun checksum16(data: ByteArray, offset: Int, length: Int): Int =
        sum16(data, offset, length).inv() and 0xFFFF

    private fun buildIpv4Udp(
        src: ByteArray = byteArrayOf(10, 0, 0, 2),
        dst: ByteArray = byteArrayOf(8, 8, 8, 8),
        srcPort: Int = 40000,
        dstPort: Int = 53,
        payload: ByteArray = dnsPayload
    ): ByteArray {
        val total = 20 + 8 + payload.size
        val out = ByteArray(total)
        out[0] = 0x45
        putU16(out, 2, total)
        putU16(out, 4, 0xABCD)
        putU16(out, 6, 0x4000)
        out[8] = 64
        out[9] = 17
        System.arraycopy(src, 0, out, 12, 4)
        System.arraycopy(dst, 0, out, 16, 4)
        putU16(out, 10, checksum16(out, 0, 20))
        putU16(out, 20, srcPort)
        putU16(out, 22, dstPort)
        putU16(out, 24, 8 + payload.size)
        putU16(out, 26, 0)
        System.arraycopy(payload, 0, out, 28, payload.size)
        return out
    }

    private val src6 = ByteArray(16) { (0x20 + it).toByte() }
    private val dst6 = ByteArray(16) { (0x30 + it).toByte() }

    /** IPv6 UDP 伪首部 + UDP 报文的反码和（含校验字段），通过时应为 0xFFFF。 */
    private fun ipv6VerifySum(packet: ByteArray, dnsLength: Int): Int {
        var sum = 0L
        var i = 8
        while (i < 40) {
            sum += u16(packet, i).toLong()
            i += 2
        }
        sum += (8 + dnsLength).toLong()
        sum += 17L
        i = 40
        val end = 40 + 8 + dnsLength
        while (i < end - 1) {
            sum += u16(packet, i).toLong()
            i += 2
        }
        if (i < end) sum += ((packet[i].toInt() and 0xFF) shl 8).toLong()
        while (sum shr 16 != 0L) sum = (sum and 0xFFFF) + (sum shr 16)
        return (sum and 0xFFFF).toInt()
    }

    private fun ipv6Checksum(packet: ByteArray, dnsLength: Int): Int {
        val result = ipv6VerifySum(packet, dnsLength).inv() and 0xFFFF
        return if (result == 0) 0xFFFF else result
    }

    private fun buildIpv6Udp(
        src: ByteArray = src6,
        dst: ByteArray = dst6,
        srcPort: Int = 40001,
        dstPort: Int = 53,
        payload: ByteArray = dnsPayload
    ): ByteArray {
        val total = 48 + payload.size
        val out = ByteArray(total)
        out[0] = 0x60
        putU16(out, 4, 8 + payload.size)
        out[6] = 17
        out[7] = 64
        System.arraycopy(src, 0, out, 8, 16)
        System.arraycopy(dst, 0, out, 24, 16)
        putU16(out, 40, srcPort)
        putU16(out, 42, dstPort)
        putU16(out, 44, 8 + payload.size)
        putU16(out, 46, 0)
        System.arraycopy(payload, 0, out, 48, payload.size)
        putU16(out, 46, ipv6Checksum(out, payload.size))
        return out
    }

    @Test
    fun parseIpv4UdpRequest_extractsEndpointsAndPayload() {
        val bytes = buildIpv4Udp()
        val packet = Packet.parse(bytes, bytes.size)

        assertNotNull(packet)
        packet!!
        assertFalse(packet.isIpv6)
        assertArrayEquals(byteArrayOf(10, 0, 0, 2), packet.srcAddress)
        assertArrayEquals(byteArrayOf(8, 8, 8, 8), packet.dstAddress)
        assertEquals(40000, packet.srcPort)
        assertEquals(53, packet.dstPort)
        assertArrayEquals(dnsPayload, packet.payload)
        assertEquals(28, packet.payloadOffset)
    }

    @Test
    fun parse_rejectsNonUdpShortAndBadVersionPackets() {
        val tcp = buildIpv4Udp()
        tcp[9] = 6
        assertNull(Packet.parse(tcp, tcp.size))

        val badVersion = buildIpv4Udp()
        badVersion[0] = 0x55
        assertNull(Packet.parse(badVersion, badVersion.size))

        val badIhl = buildIpv4Udp()
        badIhl[0] = 0x44
        assertNull(Packet.parse(badIhl, badIhl.size))

        assertNull(Packet.parse(ByteArray(19), 19))
    }

    @Test
    fun buildReplySwapsIpv4EndpointsAndKeepsPayload() {
        val requestBytes = buildIpv4Udp(srcPort = 41234, dstPort = 53)
        val request = Packet.parse(requestBytes, requestBytes.size)!!
        val replyPayload = byteArrayOf(
            0x12, 0x34, 0x81.toByte(), 0x80.toByte(), 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00
        )

        val reply = Packet.buildReply(request, replyPayload)

        assertEquals(20 + 8 + replyPayload.size, reply.size)
        assertEquals(0x45, reply[0].toInt() and 0xFF)
        assertEquals(reply.size, u16(reply, 2))
        assertEquals(17, reply[9].toInt() and 0xFF)
        assertEquals(64, reply[8].toInt() and 0xFF)
        assertArrayEquals(byteArrayOf(8, 8, 8, 8), reply.copyOfRange(12, 16))
        assertArrayEquals(byteArrayOf(10, 0, 0, 2), reply.copyOfRange(16, 20))
        assertEquals(53, u16(reply, 20))
        assertEquals(41234, u16(reply, 22))
        assertEquals(8 + replyPayload.size, u16(reply, 24))
        assertEquals(0, u16(reply, 26))
        assertArrayEquals(replyPayload, reply.copyOfRange(28, reply.size))

        // 独立重算 IPv4 头 checksum：先清零校验字段再计算，结果应与写入值一致
        val headerWithoutChecksum = reply.copyOf()
        putU16(headerWithoutChecksum, 10, 0)
        assertEquals(checksum16(headerWithoutChecksum, 0, 20), u16(reply, 10))
        assertEquals(0xFFFF, sum16(reply, 0, 20))
    }

    @Test
    fun parseIpv6UdpRequest_extractsEndpointsAndPayload() {
        val bytes = buildIpv6Udp()
        val packet = Packet.parse(bytes, bytes.size)

        assertNotNull(packet)
        packet!!
        assertTrue(packet.isIpv6)
        assertArrayEquals(src6, packet.srcAddress)
        assertArrayEquals(dst6, packet.dstAddress)
        assertEquals(40001, packet.srcPort)
        assertEquals(53, packet.dstPort)
        assertArrayEquals(dnsPayload, packet.payload)
        assertEquals(48, packet.payloadOffset)
    }

    @Test
    fun buildReplySwapsIpv6EndpointsAndKeepsPayload() {
        val requestBytes = buildIpv6Udp(srcPort = 41235, dstPort = 53)
        val request = Packet.parse(requestBytes, requestBytes.size)!!
        val replyPayload = byteArrayOf(
            0x12, 0x34, 0x81.toByte(), 0x80.toByte(), 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00
        )

        val reply = Packet.buildReply(request, replyPayload)

        assertEquals(48 + replyPayload.size, reply.size)
        assertEquals(6, (reply[0].toInt() shr 4) and 0x0F)
        assertEquals(8 + replyPayload.size, u16(reply, 4))
        assertEquals(17, reply[6].toInt() and 0xFF)
        assertEquals(64, reply[7].toInt() and 0xFF)
        assertArrayEquals(dst6, reply.copyOfRange(8, 24))
        assertArrayEquals(src6, reply.copyOfRange(24, 40))
        assertEquals(53, u16(reply, 40))
        assertEquals(41235, u16(reply, 42))
        assertEquals(8 + replyPayload.size, u16(reply, 44))
        assertArrayEquals(replyPayload, reply.copyOfRange(48, reply.size))
        assertEquals(0xFFFF, ipv6VerifySum(reply, replyPayload.size))
    }
}
