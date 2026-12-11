package com.jingping.adshield.vpn

import com.jingping.adshield.core.DomainMatcher
import com.jingping.adshield.core.MatchResult
import com.jingping.adshield.data.UpstreamProxy
import com.jingping.adshield.data.UpstreamType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.InputStream
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

class UpstreamProxyTest {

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
    fun httpUpstreamConnectTunnelsBytes() {
        val upstream = ServerSocket(0)
        val requestLine = java.util.concurrent.atomic.AtomicReference<String>()
        val server = thread(start = true, isDaemon = true) {
            runCatching {
                upstream.accept().use { socket ->
                    val input = socket.getInputStream()
                    requestLine.set(readLine(input))
                    while (readLine(input).isNotEmpty()) {
                        // skip headers
                    }
                    socket.getOutputStream().write(
                        "HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray()
                    )
                    socket.getOutputStream().flush()
                    val body = ByteArray(5)
                    readFully(input, body)
                    socket.getOutputStream().write(body)
                    socket.getOutputStream().flush()
                }
            }
        }
        val allowAll = object : DomainMatcher {
            override fun match(host: String) = MatchResult(false, null, host)
        }
        val proxy = AdProxy(
            matcher = { allowAll },
            protect = { true },
            onBlocked = { _, _ -> },
            upstreamProvider = {
                UpstreamProxy(UpstreamType.HTTP, "127.0.0.1", upstream.localPort)
            }
        )
        val port = ServerSocket(0).use { it.localPort }
        assertTrue(proxy.start(port))
        try {
            Socket("127.0.0.1", port).use { client ->
                client.soTimeout = 5000
                client.getOutputStream().write(
                    "CONNECT ads.example.com:443 HTTP/1.1\r\nHost: ads.example.com:443\r\n\r\n"
                        .toByteArray(Charsets.ISO_8859_1)
                )
                client.getOutputStream().flush()
                val input = client.getInputStream()
                val status = readLine(input)
                assertTrue("应返回 200，实际: $status", status.startsWith("HTTP/1.1 200"))
                while (readLine(input).isNotEmpty()) {
                    // skip
                }
                client.getOutputStream().write("hello".toByteArray())
                client.getOutputStream().flush()
                val body = ByteArray(5)
                readFully(input, body)
                assertEquals("hello", String(body))
            }
            assertEquals("CONNECT ads.example.com:443 HTTP/1.1", requestLine.get())
        } finally {
            proxy.stop()
            runCatching { upstream.close() }
            runCatching { server.interrupt() }
        }
    }
}
