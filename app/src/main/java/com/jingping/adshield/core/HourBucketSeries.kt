package com.jingping.adshield.core

import java.util.Calendar
import java.util.Locale

/**
 * 按小时聚合的计数序列，保留最近 [capacity] 小时，供图表展示。
 *
 * 纯 Kotlin、可注入时钟，便于单测。事件只累加计数，不做逐条记录，
 * 避免长会话里无限堆积内存。
 */
class HourBucketSeries(
    private val capacity: Int = 24,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {

    private data class Bucket(val hourStart: Long, var count: Int)

    private val lock = Any()
    private val buckets = ArrayDeque<Bucket>(capacity.coerceAtLeast(1))

    /** 记录 [count] 次事件（默认 1）。 */
    fun record(count: Int = 1) {
        if (count <= 0) return
        val now = clock()
        val hourStart = hourStartOf(now)
        synchronized(lock) {
            val existing = buckets.lastOrNull { it.hourStart == hourStart }
            if (existing != null) {
                existing.count += count
                return
            }
            buckets.addLast(Bucket(hourStart, count))
            while (buckets.size > capacity) buckets.removeFirst()
        }
    }

    /** 最近 [hours] 小时的计数，按时间升序；不足补 0。 */
    fun series(hours: Int = capacity): List<Int> =
        seriesWithHours(hours).map { it.second }

    /** 最近 [hours] 小时的 (小时起点, 计数)，按时间升序。 */
    fun seriesWithHours(hours: Int = capacity): List<Pair<Long, Int>> {
        val count = hours.coerceIn(1, capacity)
        val currentHour = hourStartOf(clock())
        val byHour = LinkedHashMap<Long, Int>()
        synchronized(lock) {
            buckets.forEach { byHour[it.hourStart] = it.count }
        }
        return (0 until count).map { index ->
            val hour = currentHour - (count - 1 - index) * HOUR_MS
            hour to (byHour[hour] ?: 0)
        }
    }

    /** 清空所有小时桶。 */
    fun reset() {
        synchronized(lock) { buckets.clear() }
    }

    private fun hourStartOf(millis: Long): Long {
        val c = Calendar.getInstance(Locale.US)
        c.timeInMillis = millis
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    companion object {
        private const val HOUR_MS = 3_600_000L
    }
}
