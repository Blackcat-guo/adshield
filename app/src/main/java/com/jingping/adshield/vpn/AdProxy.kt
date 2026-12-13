package com.jingping.adshield.vpn

import com.jingping.adshield.core.DomainMatcher
import com.jingping.adshield.data.TrafficAction
import com.jingping.adshield.data.TrafficChannel
import com.jingping.adshield.data.TrafficSink
import com.jingping.adshield.data.UpstreamProxy
import com.jingping.adshield.data.UpstreamType
import java.io.BufferedInputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors
import java.util.concurrent.ThreadFactory
import com.jingping.adshield.core.RequestRateLimiter
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 强力模式使用的本地 HTTP/HTTPS 代理。
 *
 * - HTTP：读取 Host 头并匹配规则；
 * - HTTPS：只读取 CONNECT 的目标主机名，命中规则直接 403，不进行 MITM；
 * - 未命中的连接原样转发，不做内容解密，不修改数据。
 */
class AdProxy(
    private val matcher: () -> DomainMatcher,
    private val protect: (Socket) -> Boolean,
    private val onBlocked: (host: String, ruleId: String) -> Unit,
    private val upstreamProvider: () -> UpstreamProxy? = { null },
    private val traffic: TrafficSink = TrafficSink.NONE,
    private val rateLimit: () -> RequestRateLimiter? = { null }
) {
    private val running = AtomicBoolean(false)
    private var server: ServerSocket? = null
    private var acceptThread: Thread? = null
    private val pool = Executors.newFixedThreadPool(8, object : ThreadFactory {
        private var index = 0
        override fun newThread(r: Runnable): Thread = Thread(r, "adshield-proxy-${index++}").apply {
            isDaemon = true
        }
    })

    fun start(port: Int): Boolean {
        if (!running.compareAndSet(false, true)) return true
        return try {
            val socket = ServerSocket()
            socket.reuseAddress = true
            socket.bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), port))
            server = socket
            acceptThread = Thread({ acceptLoop(socket) }, "adshield-proxy-accept").apply {
                isDaemon = true
                start()
            }
            true
        } catch (_: Exception) {
            running.set(false)
            server = null
            false
        }
    }

    fun stop() {
        running.set(false)
        runCatching { server?.close() }
        server = null
        runCatching { pool.shutdownNow() }
        acceptThread = null
    }

    private fun acceptLoop(socket: ServerSocket) {
        while (running.get()) {
            val client = try {
                socket.accept()
            } catch (_: Exception) {
                break
            }
            try {
                pool.execute { handle(client) }
            } catch (_: Exception) {
                runCatching { client.close() }
            }
        }
    }

    private fun handle(client: Socket) {
        client.use { c ->
            runCatching { process(c) }
        }
    }

    private fun process(client: Socket) {
        client.soTimeout = 15000
        val clientIn = BufferedInputStream(client.getInputStream())
        val clientOut = client.getOutputStream()
        val head = readHead(clientIn) ?: return
        val request = ProxyRequestParser.parse(head)
        if (request == null) {
            writeForbidden(clientOut)
            return
        }

        val startedNs = System.nanoTime()
        val channel = if (request.method == "CONNECT") TrafficChannel.HTTPS else TrafficChannel.HTTP
        val limiter = rateLimit()
        if (limiter != null && !limiter.tryAcquire()) {
            recordTraffic(request, channel, TrafficAction.RATE_LIMITED, "rate_limit", startedNs)
            writeForbidden(clientOut)
            return
        }
        val hit = matcher().match(request.host)
        if (hit != null && hit.blocked) {
            onBlocked(request.host, hit.rule?.groupId ?: "proxy")
            recordTraffic(request, channel, TrafficAction.BLOCKED, hit.rule?.groupId ?: "proxy", startedNs)
            writeForbidden(clientOut)
            return
        }

        val upstreamProxy = upstreamProvider()
        if (upstreamProxy != null && upstreamProxy.enabled) {
            processViaUpstream(upstreamProxy, request, head, clientIn, clientOut, channel, startedNs)
            return
        }

        val upstream = Socket()
        try {
            if (!protect(upstream)) {
                recordTraffic(request, channel, TrafficAction.ERROR, null, startedNs)
                writeBadGateway(clientOut)
                return
            }
            try {
                upstream.connect(InetSocketAddress(request.host, request.port), 15000)
            } catch (_: Exception) {
                recordTraffic(request, channel, TrafficAction.ERROR, null, startedNs)
                writeBadGateway(clientOut)
                return
            }
            upstream.soTimeout = 0
            recordTraffic(request, channel, TrafficAction.ALLOWED, hit?.rule?.groupId, startedNs)

            if (request.method == "CONNECT") {
                clientOut.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray(StandardCharsets.ISO_8859_1))
                clientOut.flush()
                relay(clientIn, clientOut, upstream)
            } else {
                val upOut = upstream.getOutputStream()
                upOut.write(request.rewriteHead(head))
                upOut.flush()
                relay(clientIn, clientOut, upstream)
            }
        } finally {
            runCatching { upstream.close() }
        }
    }

    private fun processViaUpstream(
        proxy: UpstreamProxy,
        request: ProxyRequestParser.Request,
        head: ByteArray,
        clientIn: InputStream,
        clientOut: OutputStream,
        channel: TrafficChannel,
        startedNs: Long
    ) {
        val upstream = Socket()
        try {
            if (!protect(upstream)) {
                recordTraffic(request, channel, TrafficAction.ERROR, null, startedNs)
                writeBadGateway(clientOut)
                return
            }
            try {
                upstream.connect(InetSocketAddress(proxy.host, proxy.port), 15000)
            } catch (_: Exception) {
                recordTraffic(request, channel, TrafficAction.ERROR, null, startedNs)
                writeBadGateway(clientOut)
                return
            }
            upstream.soTimeout = 15000
            val out = upstream.getOutputStream()
            val input = BufferedInputStream(upstream.getInputStream())

            when (proxy.type) {
                UpstreamType.HTTP -> {
                    if (request.method == "CONNECT") {
                        val authority = request.host + ":" + request.port
                        out.write(
                            ("CONNECT " + authority + " HTTP/1.1\r\n" +
                                "Host: " + authority + "\r\n\r\n").toByteArray(StandardCharsets.ISO_8859_1)
                        )
                        out.flush()
                        val status = readLine(input)
                        if (!status.contains(" 200 ")) {
                            recordTraffic(request, channel, TrafficAction.ERROR, null, startedNs)
                            writeBadGateway(clientOut)
                            return
                        }
                        while (readLine(input).isNotEmpty()) {
                            // drain proxy headers
                        }
                        recordTraffic(request, channel, TrafficAction.ALLOWED, null, startedNs)
                        clientOut.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray(StandardCharsets.ISO_8859_1))
                        clientOut.flush()
                        relay(clientIn, clientOut, upstream, input, out)
                    } else {
                        out.write(head)
                        out.flush()
                        recordTraffic(request, channel, TrafficAction.ALLOWED, null, startedNs)
                        relay(clientIn, clientOut, upstream, input, out)
                    }
                }

                UpstreamType.SOCKS5 -> {
                    if (!Socks5.connect(out, input, request.host, request.port)) {
                        recordTraffic(request, channel, TrafficAction.ERROR, null, startedNs)
                        writeBadGateway(clientOut)
                        return
                    }
                    recordTraffic(request, channel, TrafficAction.ALLOWED, null, startedNs)
                    if (request.method == "CONNECT") {
                        clientOut.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray(StandardCharsets.ISO_8859_1))
                        clientOut.flush()
                        relay(clientIn, clientOut, upstream, input, out)
                    } else {
                        out.write(request.rewriteHead(head))
                        out.flush()
                        relay(clientIn, clientOut, upstream, input, out)
                    }
                }

                UpstreamType.DIRECT -> Unit
            }
        } finally {
            runCatching { upstream.close() }
        }
    }

    private fun recordTraffic(
        request: ProxyRequestParser.Request,
        channel: TrafficChannel,
        action: TrafficAction,
        rule: String?,
        startedNs: Long
    ) {
        traffic.record(
            host = request.host,
            ip = null,
            port = request.port,
            channel = channel,
            action = action,
            rule = rule,
            latencyMs = (System.nanoTime() - startedNs) / 1_000_000L,
            app = null
        )
    }

    private fun relay(
        clientIn: InputStream,
        clientOut: OutputStream,
        upstream: Socket,
        upIn: InputStream = upstream.getInputStream(),
        upOut: OutputStream = upstream.getOutputStream()
    ) {
        val toUpstream = Thread({
            copyStream(clientIn, upOut)
            runCatching { upstream.shutdownOutput() }
        }, "adshield-proxy-up").apply { isDaemon = true }
        toUpstream.start()
        copyStream(upIn, clientOut)
        runCatching { upstream.shutdownInput() }
        runCatching { toUpstream.join(1000) }
    }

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

    private fun copyStream(input: InputStream, output: OutputStream) {
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val read = try {
                input.read(buffer)
            } catch (_: Exception) {
                break
            }
            if (read <= 0) break
            try {
                output.write(buffer, 0, read)
                output.flush()
            } catch (_: Exception) {
                break
            }
        }
    }

    private fun readHead(input: InputStream): ByteArray? {
        val out = java.io.ByteArrayOutputStream(1024)
        var matched = 0
        while (out.size() < MAX_HEAD) {
            val b = input.read()
            if (b < 0) return null
            out.write(b)
            matched = when {
                (matched == 0 || matched == 2) && b == '\r'.code -> matched + 1
                (matched == 1 || matched == 3) && b == '\n'.code -> matched + 1
                else -> if (b == '\r'.code) 1 else 0
            }
            if (matched == 4) return out.toByteArray()
        }
        return null
    }

    private fun writeForbidden(output: OutputStream) = runCatching {
        val body = "该域名已被净屏拦截".toByteArray(StandardCharsets.UTF_8)
        val head = "HTTP/1.1 403 Forbidden\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
        output.write(head.toByteArray(StandardCharsets.ISO_8859_1))
        output.write(body)
        output.flush()
    }

    private fun writeBadGateway(output: OutputStream) = runCatching {
        output.write("HTTP/1.1 502 Bad Gateway\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray(StandardCharsets.ISO_8859_1))
        output.flush()
    }

    companion object {
        const val DEFAULT_PORT = 8899
        private const val MAX_HEAD = 64 * 1024
    }
}

/** 只做协议解析，便于 JVM 单测；不依赖 Android。 */
object ProxyRequestParser {

    data class Request(
        val method: String,
        val host: String,
        val port: Int,
        val originFormTarget: String,
        val version: String
    ) {
        /** 把绝对 URI 的请求行改写成 origin-form，代理转发时必须这样发。 */
        fun rewriteHead(head: ByteArray): ByteArray {
            val text = String(head, StandardCharsets.ISO_8859_1)
            val lineEnd = text.indexOf("\r\n")
            if (lineEnd < 0) return head
            val rest = text.substring(lineEnd + 2)
            val first = "$method $originFormTarget $version\r\n"
            return (first + rest).toByteArray(StandardCharsets.ISO_8859_1)
        }
    }

    fun parse(head: ByteArray): Request? {
        val text = String(head, StandardCharsets.ISO_8859_1)
        val lines = text.split("\r\n")
        val first = lines.firstOrNull()?.trim().orEmpty()
        val parts = first.split(" ")
        if (parts.size < 3) return null
        val method = parts[0].uppercase()
        val target = parts[1]
        val version = parts[2]
        if (!version.startsWith("HTTP/")) return null

        val headers = HashMap<String, String>()
        for (line in lines.drop(1)) {
            if (line.isEmpty()) break
            val colon = line.indexOf(':')
            if (colon <= 0) continue
            headers[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
        }

        if (method == "CONNECT") {
            val (host, port) = parseAuthority(target, 443) ?: return null
            return Request(method, host, port, target, version)
        }

        val absolute = target.startsWith("http://", true) || target.startsWith("https://", true)
        if (absolute) {
            val uri = runCatching { URI(target) }.getOrNull() ?: return null
            val host = uri.host ?: return null
            val https = uri.scheme.equals("https", true)
            val port = if (uri.port > 0) uri.port else if (https) 443 else 80
            val origin = buildString {
                append(uri.rawPath?.ifEmpty { "/" } ?: "/")
                uri.rawQuery?.let { append('?').append(it) }
            }
            return Request(method, host, port, origin, version)
        }

        val hostHeader = headers["host"] ?: return null
        val (host, port) = parseAuthority(hostHeader, 80) ?: return null
        return Request(method, host, port, target, version)
    }

    fun parseAuthority(authority: String, defaultPort: Int): Pair<String, Int>? {
        if (authority.isBlank()) return null
        if (authority.startsWith("[")) {
            val close = authority.indexOf(']')
            if (close <= 1) return null
            val host = authority.substring(1, close)
            val rest = authority.substring(close + 1)
            val port = if (rest.startsWith(":")) rest.substring(1).toIntOrNull() ?: return null else defaultPort
            return host to port
        }
        val colon = authority.lastIndexOf(':')
        if (colon > 0 && authority.indexOf(':') == colon) {
            val host = authority.substring(0, colon)
            val port = authority.substring(colon + 1).toIntOrNull() ?: return null
            if (host.isBlank() || port !in 1..65535) return null
            return host to port
        }
        if (authority.contains(':')) return null
        return authority to defaultPort
    }
}

/** 极简 SOCKS5 客户端：只做无认证 CONNECT。 */
object Socks5 {

    fun connect(out: OutputStream, input: InputStream, host: String, port: Int): Boolean {
        return try {
            out.write(byteArrayOf(5, 1, 0))
            out.flush()
            val hello = ByteArray(2)
            if (!readFully(input, hello)) return false
            if ((hello[0].toInt() and 0xFF) != 5 || hello[1].toInt() != 0) return false

            out.write(buildRequest(host, port))
            out.flush()
            val reply = ByteArray(4)
            if (!readFully(input, reply)) return false
            if ((reply[0].toInt() and 0xFF) != 5 || reply[1].toInt() != 0) return false
            val atyp = reply[3].toInt() and 0xFF
            val addressLength = when (atyp) {
                0x01 -> 4
                0x04 -> 16
                0x03 -> {
                    val len = ByteArray(1)
                    if (!readFully(input, len)) return false
                    len[0].toInt() and 0xFF
                }
                else -> return false
            }
            readFully(input, ByteArray(addressLength + 2))
        } catch (_: Exception) {
            false
        }
    }

    fun buildRequest(host: String, port: Int): ByteArray {
        val address = addressBytes(host)
        val out = java.io.ByteArrayOutputStream()
        out.write(5)
        out.write(1)
        out.write(0)
        out.write(address)
        out.write((port ushr 8) and 0xFF)
        out.write(port and 0xFF)
        return out.toByteArray()
    }

    private fun addressBytes(host: String): ByteArray {
        val parts = host.split(".").mapNotNull { it.toIntOrNull() }
        if (parts.size == 4 && parts.all { it in 0..255 }) {
            return byteArrayOf(1, parts[0].toByte(), parts[1].toByte(), parts[2].toByte(), parts[3].toByte())
        }
        if (host.contains(':')) {
            val bytes = runCatching { java.net.InetAddress.getByName(host).address }.getOrNull()
            if (bytes != null && bytes.size == 16) return byteArrayOf(4) + bytes
        }
        val domain = host.toByteArray(StandardCharsets.UTF_8)
        return byteArrayOf(3, domain.size.toByte()) + domain
    }

    private fun readFully(input: InputStream, buffer: ByteArray): Boolean {
        var offset = 0
        while (offset < buffer.size) {
            val read = input.read(buffer, offset, buffer.size - offset)
            if (read <= 0) return false
            offset += read
        }
        return true
    }
}
