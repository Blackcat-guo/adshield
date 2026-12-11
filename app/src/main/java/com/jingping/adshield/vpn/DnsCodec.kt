package com.jingping.adshield.vpn

import com.jingping.adshield.data.BlockResponse
import java.net.IDN
import java.util.Locale

data class DnsQuestion(
    val id: Int,
    val name: String,
    val qtype: Int,
    val qclass: Int,
    val questionBytes: ByteArray,
    val payload: ByteArray
)

object DnsCodec {

    fun parseQuery(payload: ByteArray, length: Int = payload.size): DnsQuestion? {
        if (length < 12) return null
        val id = readU16(payload, 0)
        val flags = readU16(payload, 2)
        if (flags and 0x8000 != 0) return null // 不是查询
        val qd = readU16(payload, 4)
        if (qd < 1) return null
        val nameResult = readName(payload, 12, length) ?: return null
        val qtypeOffset = nameResult.second
        if (qtypeOffset + 4 > length) return null
        val qtype = readU16(payload, qtypeOffset)
        val qclass = readU16(payload, qtypeOffset + 2)
        val questionEnd = qtypeOffset + 4
        val questionBytes = payload.copyOfRange(12, questionEnd)
        return DnsQuestion(
            id = id,
            name = normalize(nameResult.first),
            qtype = qtype,
            qclass = qclass,
            questionBytes = questionBytes,
            payload = payload.copyOf(length)
        )
    }

    fun buildBlockedResponse(q: DnsQuestion, mode: BlockResponse): ByteArray {
        val isAaaa = q.qtype == 28
        val zeroAnswer = mode == BlockResponse.ZERO && (q.qtype == 1 || isAaaa)
        val question = q.questionBytes
        val answer = if (zeroAnswer) {
            val rdlen = if (isAaaa) 16 else 4
            val buf = ByteArray(12 + rdlen)
            buf[0] = 0xC0.toByte(); buf[1] = 0x0C.toByte()
            writeU16(buf, 2, q.qtype)
            writeU16(buf, 4, 1)
            writeU16(buf, 6, 60)
            writeU16(buf, 8, rdlen)
            buf
        } else {
            ByteArray(0)
        }
        val out = ByteArray(12 + question.size + answer.size)
        writeU16(out, 0, q.id)
        val rcode = if (zeroAnswer) 0 else 3
        var flags = 0x8180 // QR + RD + RA
        flags = flags or rcode
        writeU16(out, 2, flags)
        writeU16(out, 4, 1)
        writeU16(out, 6, if (zeroAnswer) 1 else 0)
        writeU16(out, 8, 0)
        writeU16(out, 10, 0)
        System.arraycopy(question, 0, out, 12, question.size)
        if (answer.isNotEmpty()) System.arraycopy(answer, 0, out, 12 + question.size, answer.size)
        return out
    }

    fun buildErrorResponse(q: DnsQuestion, rcode: Int): ByteArray {
        val out = ByteArray(12 + q.questionBytes.size)
        writeU16(out, 0, q.id)
        writeU16(out, 2, 0x8180 or (rcode and 0x0F))
        writeU16(out, 4, 1)
        System.arraycopy(q.questionBytes, 0, out, 12, q.questionBytes.size)
        return out
    }

    /**
     * 从 DNS 应答中提取 A/AAAA 记录，仅用于实时流量展示；遇到无法解析的记录时返回已解析的部分。
     */
    fun parseAnswerAddresses(payload: ByteArray, length: Int = payload.size): List<String> {
        if (length < 12) return emptyList()
        val questionCount = readU16(payload, 4)
        val answerCount = readU16(payload, 6)
        if (answerCount <= 0) return emptyList()
        var offset = 12
        repeat(questionCount) {
            val question = readName(payload, offset, length) ?: return emptyList()
            offset = question.second + 4
            if (offset > length) return emptyList()
        }
        val addresses = ArrayList<String>(answerCount.coerceAtMost(8))
        repeat(answerCount) {
            val recordName = readName(payload, offset, length) ?: return addresses
            offset = recordName.second
            if (offset + 10 > length) return addresses
            val type = readU16(payload, offset)
            val dataLength = readU16(payload, offset + 8)
            val dataOffset = offset + 10
            if (dataOffset + dataLength > length) return addresses
            when (type) {
                1 -> if (dataLength == 4) {
                    addresses.add(
                        (0 until 4).joinToString(".") {
                            (payload[dataOffset + it].toInt() and 0xFF).toString()
                        }
                    )
                }
                28 -> if (dataLength == 16) addresses.add(formatIpv6(payload, dataOffset))
            }
            offset = dataOffset + dataLength
        }
        return addresses
    }

    fun patchId(payload: ByteArray, id: Int): ByteArray {
        if (payload.size >= 2) {
            payload[0] = ((id shr 8) and 0xFF).toByte()
            payload[1] = (id and 0xFF).toByte()
        }
        return payload
    }

    private fun formatIpv6(data: ByteArray, offset: Int): String {
        val groups = IntArray(8) { readU16(data, offset + it * 2) }
        var bestStart = -1
        var bestLength = 0
        var index = 0
        while (index < groups.size) {
            if (groups[index] != 0) {
                index++
                continue
            }
            var end = index
            while (end < groups.size && groups[end] == 0) end++
            if (end - index > bestLength) {
                bestLength = end - index
                bestStart = index
            }
            index = end
        }
        if (bestLength < 2) return groups.joinToString(":") { it.toString(16) }
        val head = (0 until bestStart).joinToString(":") { groups[it].toString(16) }
        val tail = (bestStart + bestLength until groups.size).joinToString(":") { groups[it].toString(16) }
        return head + "::" + tail
    }

    private fun normalize(raw: String): String {
        val cleaned = raw.trim().trimEnd('.').lowercase(Locale.ROOT)
        return try {
            IDN.toASCII(cleaned)
        } catch (_: Exception) {
            cleaned
        }
    }

    private fun readName(data: ByteArray, start: Int, limit: Int): Pair<String, Int>? {
        val sb = StringBuilder()
        var offset = start
        var nextOffset = -1
        var hops = 0
        while (true) {
            if (offset >= limit || hops > 16) return null
            val len = data[offset].toInt() and 0xFF
            if (len == 0) {
                offset++
                if (nextOffset < 0) nextOffset = offset
                break
            }
            if (len and 0xC0 == 0xC0) {
                if (offset + 1 >= limit) return null
                val pointer = ((len and 0x3F) shl 8) or (data[offset + 1].toInt() and 0xFF)
                if (nextOffset < 0) nextOffset = offset + 2
                offset = pointer
                hops++
                continue
            }
            if (offset + 1 + len > limit) return null
            if (sb.isNotEmpty()) sb.append('.')
            sb.append(String(data, offset + 1, len, Charsets.ISO_8859_1))
            offset += 1 + len
        }
        return if (nextOffset < 0) null else sb.toString() to nextOffset
    }

    fun readU16(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)

    fun writeU16(data: ByteArray, offset: Int, value: Int) {
        data[offset] = ((value shr 8) and 0xFF).toByte()
        data[offset + 1] = (value and 0xFF).toByte()
    }
}
