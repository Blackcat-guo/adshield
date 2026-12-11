package com.jingping.adshield.vpn

import com.jingping.adshield.core.DomainMatcher
import com.jingping.adshield.core.DomainRule
import com.jingping.adshield.core.MatchResult
import com.jingping.adshield.core.PatternKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.InputStream
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

class AdProxyTest {

    private fun allowAll(): DomainMatcher = object : DomainMatcher {
        override fun match(host: String) = MatchResult(false, null, host)
    }

    private fun block(domain: String): DomainMatcher = object : DomainMatcher {
        override fun match(host: String): MatchResult =
            if (host.equals(domain, ignoreCase = true)) {
                MatchResult(true, DomainRule(domain, PatternKind.SUFFIX), host)
            } else {
                MatchResult(false, null, host)
            }
    }

    private fun freePort(): Int = ServerSocket(0).use { it.localPort }

    private fun readLine(input: InputStream): String {
        val sb = StringBuilder()
        while (true) {
            val b = input.read()
            if (b < 0) break
            if (b == '\n'.code) break
            if (b != '\r'.code) sb.append(b.toChar())
        }
        return sb.toString()
    }

    private fun readFully(input: InputStream, buffer: ByteArray) {
        var offset = 0
        while (offset < buffer.size) {
            val read = input.read(buffer, offset, buffer.size - offset)
            if (read <= 0) break
            offset += read
        }
    }

    @Test
    fun blockedHttpsConnectReturns403AndReports() {
        val reported = ArrayList<String>()
        val proxy = AdProxy(
            matcher = { block("ads.example.com") },
            protect = { true },
            onBlocked = { host, _ -> reported.add(host) }
        )
        val port = freePort()
        assertTrue(proxy.start(port))
        try {
            Socket("127.0.0.1", port).use { client ->
                client.soTimeout = 5000
                client.getOutputStream().write(
                    "CONNECT ads.example.com:443 HTTP/1.1\r\nHost: ads.example.com:443\r\n\r\n"
                        .toByteArray(Charsets.ISO_8859_1)
                )
                client.getOutputStream().flush()
                val status = readLine(client.getInputStream())
                assertTrue("应返回 403，实际: $status", status.startsWith("HTTP/1.1 403"))
            }
            assertEquals(listOf("ads.example.com"), reported)
        } finally {
            proxy.stop()
        }
    }

    @Test
    fun allowedConnectTunnelsBytes() {
        val upstream = ServerSocket(0)
        val echo = thread(start = true, isDaemon = true) {
            runCatching {
                upstream.accept().use { socket ->
                    val buffer = ByteArray(64)
                    val read = socket.getInputStream().read(buffer)
                    if (read > 0) {
                        socket.getOutputStream().write(buffer, 0, read)
                        socket.getOutputStream().flush()
                    }
                }
            }
        }
        val proxy = AdProxy(
            matcher = { allowAll() },
            protect = { true },
            onBlocked = { _, _ -> }
        )
        val port = freePort()
        assertTrue(proxy.start(port))
        try {
            Socket("127.0.0.1", port).use { client ->
                client.soTimeout = 5000
                val out = client.getOutputStream()
                out.write(
                    "CONNECT 127.0.0.1:${upstream.localPort} HTTP/1.1\r\nHost: 127.0.0.1\r\n\r\n"
                        .toByteArray(Charsets.ISO_8859_1)
                )
                out.flush()
                val input = client.getInputStream()
                val status = readLine(input)
                assertTrue("应返回 200，实际: $status", status.startsWith("HTTP/1.1 200"))
                while (readLine(input).isNotEmpty()) {
                    // 跳过响应头
                }
                out.write("hello".toByteArray())
                out.flush()
                val buffer = ByteArray(5)
                readFully(input, buffer)
                assertEquals("hello", String(buffer))
            }
        } finally {
            proxy.stop()
            runCatching { upstream.close() }
            runCatching { echo.interrupt() }
        }
    }

    @Test
    fun plainHttpRewritesAbsoluteUriToOriginForm() {
        val upstream = ServerSocket(0)
        val received = java.util.concurrent.atomic.AtomicReference<String>()
        val server = thread(start = true, isDaemon = true) {
            runCatching {
                upstream.accept().use { socket ->
                    val input = socket.getInputStream()
                    val first = readLine(input)
                    received.set(first)
                    while (readLine(input).isNotEmpty()) {
                        // 跳过请求头
                    }
                    socket.getOutputStream().write(
                        "HTTP/1.1 200 OK\r\nContent-Length: 2\r\nConnection: close\r\n\r\n".toByteArray()
                    )
                    socket.getOutputStream().write("ok".toByteArray())
                    socket.getOutputStream().flush()
                }
            }
        }
        val proxy = AdProxy(
            matcher = { allowAll() },
            protect = { true },
            onBlocked = { _, _ -> }
        )
        val port = freePort()
        assertTrue(proxy.start(port))
        try {
            Socket("127.0.0.1", port).use { client ->
                client.soTimeout = 5000
                val out = client.getOutputStream()
                out.write(
                    ("GET http://127.0.0.1:${upstream.localPort}/book/1?x=1 HTTP/1.1\r\n" +
                        "Host: 127.0.0.1:${upstream.localPort}\r\n\r\n").toByteArray(Charsets.ISO_8859_1)
                )
                out.flush()
                val input = client.getInputStream()
                val status = readLine(input)
                assertTrue("应返回 200，实际: $status", status.startsWith("HTTP/1.1 200"))
                while (readLine(input).isNotEmpty()) {
                    // 跳过响应头
                }
                val body = ByteArray(2)
                readFully(input, body)
                assertEquals("ok", String(body))
            }
            assertEquals("GET /book/1?x=1 HTTP/1.1", received.get())
        } finally {
            proxy.stop()
            runCatching { upstream.close() }
            runCatching { server.interrupt() }
        }
    }
}
