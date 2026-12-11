package com.jingping.adshield.vpn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProxyRequestParserTest {

    private fun head(vararg lines: String): ByteArray =
        (lines.joinToString("\r\n") + "\r\n\r\n").toByteArray(Charsets.ISO_8859_1)

    @Test
    fun connectParsesHostAndPort() {
        val req = ProxyRequestParser.parse(head("CONNECT ads.example.com:443 HTTP/1.1", "Host: ads.example.com:443"))!!
        assertEquals("CONNECT", req.method)
        assertEquals("ads.example.com", req.host)
        assertEquals(443, req.port)
    }

    @Test
    fun connectWithoutPortDefaultsTo443() {
        val req = ProxyRequestParser.parse(head("CONNECT ads.example.com HTTP/1.1"))!!
        assertEquals(443, req.port)
    }

    @Test
    fun connectParsesIpv6Literal() {
        val req = ProxyRequestParser.parse(head("CONNECT [2001:db8::1]:8443 HTTP/1.1"))!!
        assertEquals("2001:db8::1", req.host)
        assertEquals(8443, req.port)
    }

    @Test
    fun absoluteHttpUriUsesHostAndOriginForm() {
        val req = ProxyRequestParser.parse(
            head("GET http://ads.example.com/a?b=1 HTTP/1.1", "Host: ads.example.com")
        )!!
        assertEquals("ads.example.com", req.host)
        assertEquals(80, req.port)
        assertEquals("/a?b=1", req.originFormTarget)
    }

    @Test
    fun absoluteHttpsUriUsesPort443() {
        val req = ProxyRequestParser.parse(
            head("GET https://ads.example.com/x HTTP/1.1", "Host: ads.example.com")
        )!!
        assertEquals(443, req.port)
    }

    @Test
    fun originFormUsesHostHeader() {
        val req = ProxyRequestParser.parse(
            head("GET /book/1 HTTP/1.1", "Host: reading.example.com:8080", "User-Agent: test")
        )!!
        assertEquals("reading.example.com", req.host)
        assertEquals(8080, req.port)
        assertEquals("/book/1", req.originFormTarget)
    }

    @Test
    fun missingHostReturnsNull() {
        assertNull(ProxyRequestParser.parse(head("GET /book/1 HTTP/1.1", "User-Agent: test")))
    }

    @Test
    fun invalidRequestReturnsNull() {
        assertNull(ProxyRequestParser.parse("not a request\r\n\r\n".toByteArray()))
        assertNull(ProxyRequestParser.parse(head("CONNECT bad:port HTTP/1.1")))
    }

    @Test
    fun rewriteHeadKeepsHeadersAndChangesRequestLine() {
        val raw = head("GET http://ads.example.com/a?b=1 HTTP/1.1", "Host: ads.example.com", "User-Agent: test")
        val req = ProxyRequestParser.parse(raw)!!
        val rewritten = String(req.rewriteHead(raw), Charsets.ISO_8859_1)
        assertTrue(rewritten.startsWith("GET /a?b=1 HTTP/1.1\r\n"))
        assertTrue(rewritten.contains("Host: ads.example.com\r\n"))
        assertTrue(rewritten.contains("User-Agent: test\r\n"))
    }

    @Test
    fun authorityWithBadPortIsRejected() {
        assertNull(ProxyRequestParser.parseAuthority("example.com:99999", 80))
        assertNull(ProxyRequestParser.parseAuthority("example.com:abc", 80))
        assertEquals("example.com" to 80, ProxyRequestParser.parseAuthority("example.com", 80))
    }
}
