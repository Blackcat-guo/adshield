package com.jingping.adshield.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RequestRateLimiterTest {

    private var now = 0L
    private val limiter = RequestRateLimiter { now }

    @Test
    fun allowsUpToPerSecondLimitThenRejects() {
        limiter.config = RequestRateLimiter.Config(maxPerSecond = 3)
        assertTrue(limiter.tryAcquire())
        assertTrue(limiter.tryAcquire())
        assertTrue(limiter.tryAcquire())
        assertFalse(limiter.tryAcquire())
        assertEquals(3, limiter.currentPerSecond())
    }

    @Test
    fun rejectedRequestsDoNotExtendTheWindow() {
        limiter.config = RequestRateLimiter.Config(maxPerSecond = 1)
        assertTrue(limiter.tryAcquire())
        repeat(50) { assertFalse(limiter.tryAcquire()) }
        // 一秒钟之后窗口清空，被拒绝的请求没有占据名额。
        now += 1_000_000_000L
        assertTrue(limiter.tryAcquire())
    }

    @Test
    fun minuteWindowRejectsEvenWhenSecondWindowIsFree() {
        limiter.config = RequestRateLimiter.Config(maxPerMinute = 2)
        assertTrue(limiter.tryAcquire())
        now += 1_000_000_000L
        assertTrue(limiter.tryAcquire())
        now += 1_000_000_000L
        assertFalse(limiter.tryAcquire())
        assertEquals(2, limiter.currentPerMinute())
    }

    @Test
    fun disabledWhenBothLimitsAreZero() {
        limiter.config = RequestRateLimiter.Config()
        repeat(1000) { assertTrue(limiter.tryAcquire()) }
        assertEquals(0, limiter.currentPerSecond())
    }

    @Test
    fun resetClearsCounters() {
        limiter.config = RequestRateLimiter.Config(maxPerSecond = 1)
        assertTrue(limiter.tryAcquire())
        assertFalse(limiter.tryAcquire())
        limiter.reset()
        assertTrue(limiter.tryAcquire())
    }
}
