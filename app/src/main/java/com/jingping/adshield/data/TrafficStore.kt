package com.jingping.adshield.data

import com.jingping.adshield.core.AppRef
import com.jingping.adshield.core.HourBucketSeries
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.ArrayDeque

enum class TrafficAction { ALLOWED, BLOCKED, CACHED, ERROR, RATE_LIMITED }

enum class TrafficChannel { DNS, HTTP, HTTPS }

/** 一条经过 VPN 的请求。host 为域名，ip 为 DNS 应答中的地址（HTTP 代理没有时为空）。 */
data class TrafficEvent(
    val id: Long = 0L,
    val time: Long = 0L,
    val host: String = "",
    val ip: String? = null,
    val port: Int = 0,
    val channel: TrafficChannel = TrafficChannel.DNS,
    val action: TrafficAction = TrafficAction.ALLOWED,
    val rule: String? = null,
    val latencyMs: Long = 0L,
    /** 来源应用；无法判定时为 null。 */
    val app: AppRef? = null
)

data class TrafficSnapshot(
    val events: List<TrafficEvent> = emptyList(),
    val total: Int = 0,
    val blocked: Int = 0,
    val allowed: Int = 0,
    val errors: Int = 0,
    /** 因请求频率超过限流阈值而被拒绝的条数。 */
    val rateLimited: Int = 0,
    val ratePerSecond: Int = 0,
    val sessionStartedAt: Long = 0L,
    val paused: Boolean = false
)

/** 代理层只依赖这个接口，便于单测时注入假实现。 */
fun interface TrafficSink {
    fun record(
        host: String,
        ip: String?,
        port: Int,
        channel: TrafficChannel,
        action: TrafficAction,
        rule: String?,
        latencyMs: Long,
        app: AppRef?
    )

    companion object {
        val NONE = TrafficSink { _, _, _, _, _, _, _, _ -> }
    }
}

/**
 * 实时流量仓库：内存环形缓冲 + 250ms 批量发布，避免每个 DNS 查询都触发一次 Compose 重组。
 * 只在内存中保留最近 [capacity] 条，不写磁盘。
 */
class TrafficStore(
    private val capacity: Int = 400,
    private val publishIntervalMs: Long = 250L,
    private val clock: () -> Long = { System.currentTimeMillis() },
    /** 域名 -> 来源应用；传 null 表示不做归属判定。 */
    private val attributor: ((String) -> AppRef?)? = null,
    /** 界面上“显示来源应用”开关关闭时不再计算，省掉每次请求的推断开销。 */
    private val attributionEnabled: () -> Boolean = { true }
) : TrafficSink {

    private val lock = Any()
    private val events = ArrayDeque<TrafficEvent>(capacity)
    private var total = 0
    private var blocked = 0
    private var allowed = 0
    private var errors = 0
    private var rateLimited = 0
    private var sequence = 0L
    private var lastPublishAt = 0L
    private var dirty = false
    private var paused = false
    private var sessionStartedAt = clock()

    /** 最近 24 小时的请求量，供首页图表展示；只保留计数，不存明细。 */
    private val hourly = HourBucketSeries(24, clock)

    private val _snapshot = MutableStateFlow(TrafficSnapshot(sessionStartedAt = sessionStartedAt))
    val snapshot: StateFlow<TrafficSnapshot> = _snapshot.asStateFlow()

    override fun record(
        host: String,
        ip: String?,
        port: Int,
        channel: TrafficChannel,
        action: TrafficAction,
        rule: String?,
        latencyMs: Long,
        app: AppRef?
    ) {
        val normalized = normalizeHost(host)
        if (normalized.isEmpty() && ip.isNullOrEmpty()) return
        val now = clock()
        val resolvedApp = app ?: resolveApp(normalized)
        synchronized(lock) {
            sequence += 1
            events.addFirst(
                TrafficEvent(
                    id = sequence,
                    time = now,
                    host = normalized,
                    ip = ip?.trim()?.takeIf { it.isNotEmpty() },
                    port = port,
                    channel = channel,
                    action = action,
                    rule = rule,
                    latencyMs = latencyMs.coerceAtLeast(0L),
                    app = resolvedApp
                )
            )
            while (events.size > capacity) events.removeLast()
            total += 1
            hourly.record()
            when (action) {
                TrafficAction.BLOCKED -> blocked += 1
                TrafficAction.ALLOWED, TrafficAction.CACHED -> allowed += 1
                TrafficAction.ERROR -> errors += 1
                TrafficAction.RATE_LIMITED -> rateLimited += 1
            }
            dirty = true
            if (now - lastPublishAt >= publishIntervalMs) {
                lastPublishAt = now
                publishLocked(now)
            }
        }
    }

    private fun resolveApp(host: String): AppRef? {
        val resolver = attributor ?: return null
        if (host.isEmpty() || !attributionEnabled()) return null
        return runCatching { resolver(host) }.getOrNull()
    }

    /** 立即发布未刷新的计数，供界面切换、暂停或测试使用。 */
    fun flush() {
        val now = clock()
        synchronized(lock) {
            if (dirty) {
                lastPublishAt = now
                publishLocked(now)
            }
        }
    }

    fun setPaused(value: Boolean) {
        synchronized(lock) {
            paused = value
            publishLocked(clock())
        }
    }

    /** 低内存时主动收缩保留条数，返回真正移除的条数。 */
    fun trimTo(max: Int): Int {
        synchronized(lock) {
            val target = max.coerceAtLeast(1)
            var removed = 0
            while (events.size > target) {
                events.removeLast()
                removed += 1
            }
            if (removed > 0) {
                dirty = true
                publishLocked(clock())
            }
            return removed
        }
    }

    fun clear() {
        synchronized(lock) {
            events.clear()
            total = 0
            blocked = 0
            allowed = 0
            errors = 0
            rateLimited = 0
            hourly.reset()
            sequence = 0L
            dirty = false
            paused = false
            sessionStartedAt = clock()
            publishLocked(sessionStartedAt)
        }
    }

    /** 最近 [sinceMillis] 毫秒内的域名/IP 候选，新的在前；用于长按识别浮层的候选列表。 */
    fun recentSince(sinceMillis: Long, limit: Int = 12): List<TrafficEvent> {
        val now = clock()
        val floor = now - sinceMillis.coerceAtLeast(0L)
        synchronized(lock) {
            return events.asSequence().filter { it.time >= floor }.take(limit.coerceAtLeast(1)).toList()
        }
    }

    fun latest(): TrafficSnapshot = _snapshot.value

    /** 最近 [hours] 小时的请求量，按时间升序；不足补 0。 */
    fun hourlyRequests(hours: Int = 12): List<Int> = hourly.series(hours)

    private fun publishLocked(now: Long) {
        val rate = events.asSequence().count { it.time >= now - 1000L }
        _snapshot.value = TrafficSnapshot(
            events = events.toList(),
            total = total,
            blocked = blocked,
            allowed = allowed,
            errors = errors,
            rateLimited = rateLimited,
            ratePerSecond = rate,
            sessionStartedAt = sessionStartedAt,
            paused = paused
        )
        dirty = false
    }

    companion object {
        fun normalizeHost(raw: String): String =
            raw.trim().trimEnd('.').lowercase(java.util.Locale.ROOT)
    }
}
