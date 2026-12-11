package com.jingping.adshield.vpn

import com.jingping.adshield.data.BlockResponse
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class DnsCodecTest {

    private fun writeName(out: ByteArrayOutputStream, name: String) {
        for (label in name.split('.')) {
            val bytes = label.toByteArray(Charsets.ISO_8859_1)
            out.write(bytes.size)
            out.write(bytes)
        }
        out.write(0)
    }

    private fun buildQuery(id: Int, name: String, qtype: Int = 1, qclass: Int = 1): ByteArray {
        val out = ByteArrayOutputStream()
        val header = ByteArray(12)
        DnsCodec.writeU16(header, 0, id)
        DnsCodec.writeU16(header, 2, 0x0100) // standard query, RD=1
        DnsCodec.writeU16(header, 4, 1)      // QDCOUNT
        out.write(header)
        writeName(out, name)
        val tail = ByteArray(4)
        DnsCodec.writeU16(tail, 0, qtype)
        DnsCodec.writeU16(tail, 2, qclass)
        out.write(tail)
        return out.toByteArray()
    }

    @Test
    fun parseQuery_extractsHeaderAndQuestion() {
        val bytes = buildQuery(0x1234, "example.com", 1)

        val q = DnsCodec.parseQuery(bytes)

        assertNotNull(q)
        q!!
        assertEquals(0x1234, q.id)
        assertEquals("example.com", q.name)
        assertEquals(1, q.qtype)
        assertEquals(1, q.qclass)
        assertEquals(bytes.size, q.payload.size)
        assertEquals(bytes.size - 12, q.questionBytes.size)
        assertArrayEquals(bytes.copyOfRange(12, bytes.size), q.questionBytes)
    }

    @Test
    fun parseQuery_respectsExplicitLength() {
        val bytes = buildQuery(0x1234, "example.com")
        val padded = bytes.copyOf(bytes.size + 20)

        val q = DnsCodec.parseQuery(padded, bytes.size)

        assertNotNull(q)
        assertEquals(bytes.size, q!!.payload.size)
        assertEquals(bytes.size - 12, q.questionBytes.size)
    }

    @Test
    fun parseQuery_normalizesNameToLowerCase() {
        val q = DnsCodec.parseQuery(buildQuery(1, "ExAmPle.COM"))

        assertNotNull(q)
        assertEquals("example.com", q!!.name)
    }

    @Test
    fun parseQuery_rejectsShortResponseAndEmptyQuestion() {
        assertNull(DnsCodec.parseQuery(ByteArray(11)))
        assertNull(DnsCodec.parseQuery(ByteArray(12)))

        val responseFlags = buildQuery(0x1234, "example.com")
        DnsCodec.writeU16(responseFlags, 2, 0x8180) // QR=1，属于响应包
        assertNull(DnsCodec.parseQuery(responseFlags))

        val noQuestion = buildQuery(0x1234, "example.com")
        DnsCodec.writeU16(noQuestion, 4, 0)
        assertNull(DnsCodec.parseQuery(noQuestion))

        val truncated = buildQuery(0x1234, "example.com").copyOf(14)
        assertNull(DnsCodec.parseQuery(truncated))
    }

    @Test
    fun buildBlockedResponse_nxdomainSetsRcode3AndCopiesQuestion() {
        val query = DnsCodec.parseQuery(buildQuery(0x1234, "ads.example.com", 1))!!
        val response = DnsCodec.buildBlockedResponse(query, BlockResponse.NXDOMAIN)

        assertEquals(0x1234, DnsCodec.readU16(response, 0))
        val flags = DnsCodec.readU16(response, 2)
        assertEquals(0x8000, flags and 0x8000) // QR
        assertEquals(3, flags and 0x000F)       // NXDOMAIN
        assertEquals(1, DnsCodec.readU16(response, 4)) // QDCOUNT
        assertEquals(0, DnsCodec.readU16(response, 6)) // ANCOUNT
        assertEquals(0, DnsCodec.readU16(response, 8))
        assertEquals(0, DnsCodec.readU16(response, 10))
        assertEquals(12 + query.questionBytes.size, response.size)
        assertArrayEquals(query.questionBytes, response.copyOfRange(12, response.size))
    }

    @Test
    fun buildBlockedResponse_zeroModeReturns0000ForAQuery() {
        val query = DnsCodec.parseQuery(buildQuery(0x0102, "ads.example.com", 1))!!
        val response = DnsCodec.buildBlockedResponse(query, BlockResponse.ZERO)

        val flags = DnsCodec.readU16(response, 2)
        assertEquals(0, flags and 0x000F) // NOERROR
        assertEquals(1, DnsCodec.readU16(response, 4))
        assertEquals(1, DnsCodec.readU16(response, 6)) // ANCOUNT

        val answer = 12 + query.questionBytes.size
        assertEquals(0xC0, response[answer].toInt() and 0xFF)
        assertEquals(0x0C, response[answer + 1].toInt() and 0xFF)
        assertEquals(1, DnsCodec.readU16(response, answer + 2))  // TYPE A
        assertEquals(1, DnsCodec.readU16(response, answer + 4))  // CLASS IN
        assertEquals(60, DnsCodec.readU16(response, answer + 6)) // TTL
        assertEquals(4, DnsCodec.readU16(response, answer + 8))  // RDLENGTH
        assertArrayEquals(byteArrayOf(0, 0, 0, 0), response.copyOfRange(answer + 10, answer + 14))
    }

    @Test
    fun buildBlockedResponse_zeroModeForAaaaUses16ByteAnswer() {
        val query = DnsCodec.parseQuery(buildQuery(9, "ads.example.com", 28))!!
        val response = DnsCodec.buildBlockedResponse(query, BlockResponse.ZERO)

        assertEquals(0, DnsCodec.readU16(response, 2) and 0x000F)
        assertEquals(1, DnsCodec.readU16(response, 6))
        val answer = 12 + query.questionBytes.size
        assertEquals(28, DnsCodec.readU16(response, answer + 2))
        assertEquals(16, DnsCodec.readU16(response, answer + 8))
        assertArrayEquals(ByteArray(16), response.copyOfRange(answer + 10, answer + 26))
    }

    @Test
    fun buildBlockedResponse_zeroFallsBackToNxdomainForOtherTypes() {
        val query = DnsCodec.parseQuery(buildQuery(7, "ads.example.com", 16))!!
        val response = DnsCodec.buildBlockedResponse(query, BlockResponse.ZERO)

        assertEquals(3, DnsCodec.readU16(response, 2) and 0x000F)
        assertEquals(0, DnsCodec.readU16(response, 6))
        assertEquals(12 + query.questionBytes.size, response.size)
    }

    @Test
    fun patchId_replacesOnlyId() {
        val query = DnsCodec.parseQuery(buildQuery(0x1234, "example.com"))!!
        val response = DnsCodec.buildBlockedResponse(query, BlockResponse.NXDOMAIN)
        val flagsBefore = DnsCodec.readU16(response, 2)

        val patched = DnsCodec.patchId(response, 0xBEEF)

        assertSame(response, patched)
        assertEquals(0xBEEF, DnsCodec.readU16(patched, 0))
        assertEquals(0xBE, patched[0].toInt() and 0xFF)
        assertEquals(0xEF, patched[1].toInt() and 0xFF)
        assertEquals(flagsBefore, DnsCodec.readU16(patched, 2))
    }

    @Test
    fun parseAnswerAddressesReadsAAndAaaa() {
        val query = buildQuery(0x2222, "example.com", 1)
        val a = byteArrayOf(93, 184.toByte(), 216.toByte(), 34)
        val aaaa = ByteArray(16).apply {
            this[0] = 0x24
            this[1] = 0x01
            this[15] = 0x01
        }
        val response = buildResponse(query, listOf(1 to a, 28 to aaaa))

        assertEquals(listOf("93.184.216.34", "2401::1"), DnsCodec.parseAnswerAddresses(response))
    }

    @Test
    fun parseAnswerAddressesReturnsEmptyForNoAnswersOrTruncatedData() {
        val query = buildQuery(0x3333, "example.com", 1)
        assertTrue(DnsCodec.parseAnswerAddresses(query).isEmpty())

        val full = buildResponse(query, listOf(1 to byteArrayOf(1, 2, 3, 4)))
        val truncated = full.copyOf(full.size - 1)
        assertTrue(DnsCodec.parseAnswerAddresses(truncated).isEmpty())
    }

    private fun buildResponse(
        query: ByteArray,
        answers: List<Pair<Int, ByteArray>>
    ): ByteArray {
        val out = ByteArrayOutputStream()
        val header = query.copyOfRange(0, 12)
        DnsCodec.writeU16(header, 2, 0x8180)
        DnsCodec.writeU16(header, 6, answers.size)
        out.write(header)
        out.write(query.copyOfRange(12, query.size))
        answers.forEach { (type, data) ->
            out.write(0xC0)
            out.write(0x0C)
            val fixed = ByteArray(10)
            DnsCodec.writeU16(fixed, 0, type)
            DnsCodec.writeU16(fixed, 2, 1)
            // TTL 是 4 字节：高 16 位为 0，低 16 位写 60 秒。
            DnsCodec.writeU16(fixed, 4, 0)
            DnsCodec.writeU16(fixed, 6, 60)
            DnsCodec.writeU16(fixed, 8, data.size)
            out.write(fixed)
            out.write(data)
        }
        return out.toByteArray()
    }

    @Test
    fun readWriteU16RoundTrip() {
        val data = ByteArray(2)
        for (value in listOf(0, 1, 0x1234, 0xFFFF)) {
            DnsCodec.writeU16(data, 0, value)
            assertEquals(value, DnsCodec.readU16(data, 0))
        }
    }
}
