package com.jingping.adshield.vpn

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class Socks5Test {

    @Test
    fun buildRequestUsesDomainAddress() {
        val bytes = Socks5.buildRequest("ads.example.com", 443)
        assertEquals(5, bytes[0].toInt())
        assertEquals(1, bytes[1].toInt())
        assertEquals(0, bytes[2].toInt())
        assertEquals(3, bytes[3].toInt())
        assertEquals("ads.example.com".length, bytes[4].toInt())
        assertEquals("ads.example.com", String(bytes, 5, bytes[4].toInt()))
        assertEquals(443, ((bytes[bytes.size - 2].toInt() and 0xFF) shl 8) or (bytes[bytes.size - 1].toInt() and 0xFF))
    }

    @Test
    fun buildRequestUsesIpv4Address() {
        val bytes = Socks5.buildRequest("192.168.1.10", 8080)
        assertArrayEquals(byteArrayOf(5, 1, 0, 1, 192.toByte(), 168.toByte(), 1, 10, 0x1F, 0x90.toByte()), bytes)
    }

    @Test
    fun buildRequestSupportsIpv6Literal() {
        val bytes = Socks5.buildRequest("2001:db8::1", 443)
        assertEquals(5, bytes[0].toInt())
        assertEquals(4, bytes[3].toInt())
    }
}
