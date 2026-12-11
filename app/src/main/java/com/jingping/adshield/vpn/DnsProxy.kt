package com.jingping.adshield.vpn

import android.os.ParcelFileDescriptor
import com.jingping.adshield.core.DomainMatcher
import com.jingping.adshield.data.BlockResponse
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class DnsProxy(
    private val tun: ParcelFileDescriptor,
    private val matcher: () -> DomainMatcher,
    private val upstream: () -> String,
    private val blockResponse: () -> BlockResponse,
    private val paused: () -> Boolean,
    private val protect: (DatagramSocket) -> Boolean,
    private val onBlocked: (host: String, ruleId: String) -> Unit
) {
    private val running = AtomicBoolean(false)
    private val cache = ConcurrentHashMap<String, CacheEntry>()
    private val executor: ExecutorService = Executors.newFixedThreadPool(4)
    private var reader: Thread? = null
    private val input by lazy { FileInputStream(tun.fileDescriptor) }
    private val output by lazy { FileOutputStream(tun.fileDescriptor) }
    private val writeLock = Any()

    fun start() {
        if (!running.compareAndSet(false, true)) return
        reader = Thread({ readLoop() }, "adshield-dns-reader").apply {
            priority = Thread.NORM_PRIORITY + 1
            start()
        }
    }

    fun stop() {
        running.set(false)
        runCatching { input.close() }
        runCatching { output.close() }
        runCatching { tun.close() }
        executor.shutdownNow()
        reader?.interrupt()
    }

    private fun readLoop() {
        val buffer = ByteArray(32767)
        while (running.get()) {
            val length = try {
                input.read(buffer)
            } catch (_: Exception) {
                break
            }
            if (length <= 0) break
            val packet = buffer.copyOf(length)
            val parsed = Packet.parse(packet, length)
            if (parsed != null && !parsed.isIpv6) {
                if (parsed.dstPort == 53) {
                    val query = parsed.payload
                    executor.execute { handleQuery(parsed, query) }
                }
            } else if (parsed != null && parsed.isIpv6 && parsed.dstPort == 53) {
                executor.execute { handleQuery(parsed, parsed.payload) }
            }
        }
        running.set(false)
    }

    private fun handleQuery(packet: Packet, dnsPayload: ByteArray) {
        val query = try {
            DnsCodec.parseQuery(dnsPayload)
        } catch (_: Exception) {
            null
        } ?: return

        val hit = if (paused()) null else matcher().match(query.name)
        if (hit != null && hit.blocked) {
            val response = DnsCodec.buildBlockedResponse(query, blockResponse())
            writeAnswer(packet, response)
            onBlocked(query.name, hit.rule?.groupId ?: "block")
            return
        }

        val cacheValueKey = query.name.lowercase() + "|" + query.qtype
        val cached = cache[cacheValueKey]
        if (cached != null && cached.expireAt > System.currentTimeMillis()) {
            val response = DnsCodec.patchId(cached.payload.copyOf(), query.id)
            writeAnswer(packet, response)
            return
        }

        val response = forward(query)
        if (response == null) {
            writeAnswer(packet, DnsCodec.buildErrorResponse(query, 2))
            return
        }
        cache[cacheValueKey] = CacheEntry(response.copyOf(), System.currentTimeMillis() + CACHE_MS)
        writeAnswer(packet, DnsCodec.patchId(response, query.id))
    }

    private fun forward(query: DnsQuestion): ByteArray? {
        val server = runCatching { InetAddress.getByName(upstream()) }.getOrNull() ?: return null
        val socket = try {
            DatagramSocket()
        } catch (_: Exception) {
            return null
        }
        return try {
            if (!protect(socket)) return null
            socket.soTimeout = 4000
            val request = DatagramPacket(query.payload, query.payload.size, server, 53)
            socket.send(request)
            val buffer = ByteArray(4096)
            val response = DatagramPacket(buffer, buffer.size)
            socket.receive(response)
            buffer.copyOf(response.length)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { socket.close() }
        }
    }

    private fun writeAnswer(request: Packet, dnsPayload: ByteArray) {
        val response = Packet.buildReply(request, dnsPayload)
        synchronized(writeLock) {
            runCatching { output.write(response) }
        }
    }

    private data class CacheEntry(val payload: ByteArray, val expireAt: Long)

    companion object {
        private const val CACHE_MS = 30_000L
    }
}

/** IPv4/IPv6 UDP 报文的最小解析与回包构造。 */
class Packet(
    val isIpv6: Boolean,
    val srcAddress: ByteArray,
    val dstAddress: ByteArray,
    val srcPort: Int,
    val dstPort: Int,
    val payload: ByteArray,
    val payloadOffset: Int
) {
    companion object {
        fun parse(data: ByteArray, length: Int): Packet? {
            if (length < 1) return null
            val version = (data[0].toInt() shr 4) and 0x0F
            return if (version == 4) parseV4(data, length) else if (version == 6) parseV6(data, length) else null
        }

        private fun parseV4(data: ByteArray, length: Int): Packet? {
            if (length < 20) return null
            val ihl = (data[0].toInt() and 0x0F) * 4
            if (ihl < 20 || length < ihl + 8) return null
            if (data[9].toInt() and 0xFF != 17) return null
            val totalLength = DnsCodec.readU16(data, 2)
            val src = data.copyOfRange(12, 16)
            val dst = data.copyOfRange(16, 20)
            val srcPort = DnsCodec.readU16(data, ihl)
            val dstPort = DnsCodec.readU16(data, ihl + 2)
            val udpLength = DnsCodec.readU16(data, ihl + 4)
            val payloadLength = (udpLength - 8).coerceAtLeast(0).coerceAtMost(length - ihl - 8)
            val payload = data.copyOfRange(ihl + 8, ihl + 8 + payloadLength)
            return Packet(false, src, dst, srcPort, dstPort, payload, ihl + 8)
        }

        private fun parseV6(data: ByteArray, length: Int): Packet? {
            if (length < 48) return null
            if (data[6].toInt() and 0xFF != 17) return null
            val src = data.copyOfRange(8, 24)
            val dst = data.copyOfRange(24, 40)
            val srcPort = DnsCodec.readU16(data, 40)
            val dstPort = DnsCodec.readU16(data, 42)
            val udpLength = DnsCodec.readU16(data, 44)
            val payloadLength = (udpLength - 8).coerceAtLeast(0).coerceAtMost(length - 48)
            val payload = data.copyOfRange(48, 48 + payloadLength)
            return Packet(true, src, dst, srcPort, dstPort, payload, 48)
        }

        fun buildReply(request: Packet, dnsPayload: ByteArray): ByteArray {
            return if (request.isIpv6) buildV6(request, dnsPayload) else buildV4(request, dnsPayload)
        }

        private fun buildV4(request: Packet, dnsPayload: ByteArray): ByteArray {
            val totalLength = 20 + 8 + dnsPayload.size
            val out = ByteArray(totalLength)
            out[0] = 0x45
            DnsCodec.writeU16(out, 2, totalLength)
            DnsCodec.writeU16(out, 4, 0)
            DnsCodec.writeU16(out, 6, 0x4000)
            out[8] = 64
            out[9] = 17
            System.arraycopy(request.dstAddress, 0, out, 12, 4)
            System.arraycopy(request.srcAddress, 0, out, 16, 4)
            DnsCodec.writeU16(out, 20, request.dstPort)
            DnsCodec.writeU16(out, 22, request.srcPort)
            DnsCodec.writeU16(out, 24, 8 + dnsPayload.size)
            DnsCodec.writeU16(out, 26, 0)
            System.arraycopy(dnsPayload, 0, out, 28, dnsPayload.size)
            val checksum = ipv4Checksum(out, 0, 20)
            DnsCodec.writeU16(out, 10, checksum)
            return out
        }

        private fun buildV6(request: Packet, dnsPayload: ByteArray): ByteArray {
            val totalLength = 48 + dnsPayload.size
            val out = ByteArray(totalLength)
            out[0] = 0x60
            DnsCodec.writeU16(out, 4, 8 + dnsPayload.size)
            out[6] = 17
            out[7] = 64
            System.arraycopy(request.dstAddress, 0, out, 8, 16)
            System.arraycopy(request.srcAddress, 0, out, 24, 16)
            DnsCodec.writeU16(out, 40, request.dstPort)
            DnsCodec.writeU16(out, 42, request.srcPort)
            DnsCodec.writeU16(out, 44, 8 + dnsPayload.size)
            System.arraycopy(dnsPayload, 0, out, 48, dnsPayload.size)
            val checksum = udpV6Checksum(out, dnsPayload.size)
            DnsCodec.writeU16(out, 46, checksum)
            return out
        }

        private fun ipv4Checksum(data: ByteArray, offset: Int, length: Int): Int {
            var sum = 0L
            var i = offset
            while (i < offset + length - 1) {
                sum += DnsCodec.readU16(data, i).toLong()
                i += 2
            }
            if (i < offset + length) sum += (data[i].toInt() and 0xFF) shl 8
            while (sum shr 16 != 0L) sum = (sum and 0xFFFF) + (sum shr 16)
            return (sum.inv() and 0xFFFF).toInt()
        }

        private fun udpV6Checksum(packet: ByteArray, dnsLength: Int): Int {
            var sum = 0L
            var i = 8
            while (i < 40) {
                sum += DnsCodec.readU16(packet, i).toLong()
                i += 2
            }
            sum += (8 + dnsLength).toLong()
            sum += 17
            i = 40
            val end = 40 + 8 + dnsLength
            while (i < end - 1) {
                sum += DnsCodec.readU16(packet, i).toLong()
                i += 2
            }
            if (i < end) sum += (packet[i].toInt() and 0xFF) shl 8
            while (sum shr 16 != 0L) sum = (sum and 0xFFFF) + (sum shr 16)
            val result = (sum.inv() and 0xFFFF).toInt()
            return if (result == 0) 0xFFFF else result
        }
    }
}
