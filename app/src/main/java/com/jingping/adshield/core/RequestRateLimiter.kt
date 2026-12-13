package com.jingping.adshield.core

/**
 * 请求限流器：用滑动时间窗统计窗口内**已放行**的请求数，超过阈值即拒绝。
 *
 * 用途：给 DNS 与代理通道做总量闸门，避免某些应用在后台高频轮询把
 * 隧道打满。纯 Kotlin、可注入时钟，便于单测。
 *
 * 设计要点：
 * - [maxPerSecond] / [maxPerMinute] 两档窗口独立计数，任一超限即拒绝；
 * - 被拒绝的请求**不计入**窗口，否则拒绝本身会不断延长窗口、把限流永久卡死；
 * - 计数为“已放行”数量，便于界面如实展示当前窗口内的实际通过量。
 */
class RequestRateLimiter(
    private val clock: () -> Long = { System.nanoTime() }
) {

    /** 限流配置；[maxPerSecond] 或 [maxPerMinute] <= 0 表示该档不限。 */
    data class Config(
        val maxPerSecond: Int = 0,
        val maxPerMinute: Int = 0
    ) {
        val enabled: Boolean get() = maxPerSecond > 0 || maxPerMinute > 0
    }

    private val lock = Any()
    private val secondBuckets = ArrayDeque<Long>()
    private val minuteBuckets = ArrayDeque<Long>()

    @Volatile
    var config: Config = Config()

    /** 是否放行本次请求；返回 false 表示本次请求被限流拦截。 */
    fun tryAcquire(): Boolean {
        val cfg = config
        if (!cfg.enabled) return true
        val now = clock()
        synchronized(lock) {
            trimLocked(secondBuckets, now - SECOND_MS)
            trimLocked(minuteBuckets, now - MINUTE_MS)
            val perSecondOk = cfg.maxPerSecond <= 0 || secondBuckets.size < cfg.maxPerSecond
            val perMinuteOk = cfg.maxPerMinute <= 0 || minuteBuckets.size < cfg.maxPerMinute
            if (perSecondOk && perMinuteOk) {
                secondBuckets.addLast(now)
                minuteBuckets.addLast(now)
            }
            return perSecondOk && perMinuteOk
        }
    }

    /** 当前每秒窗口内的已放行请求数。 */
    fun currentPerSecond(): Int = synchronized(lock) {
        trimLocked(secondBuckets, clock() - SECOND_MS)
        secondBuckets.size
    }

    /** 当前每分钟窗口内的已放行请求数。 */
    fun currentPerMinute(): Int = synchronized(lock) {
        trimLocked(minuteBuckets, clock() - MINUTE_MS)
        minuteBuckets.size
    }

    /** 清空窗口计数。 */
    fun reset() {
        synchronized(lock) {
            secondBuckets.clear()
            minuteBuckets.clear()
        }
    }

    private fun trimLocked(buckets: ArrayDeque<Long>, floor: Long) {
        // 刚好落在窗口边界上的请求已经离开窗口，一并清掉。
        while (buckets.isNotEmpty() && buckets.first() <= floor) buckets.removeFirst()
    }

    companion object {
        private const val SECOND_MS = 1_000_000_000L
        private const val MINUTE_MS = 60_000_000_000L
    }
}
