package com.jingping.adshield.data

import org.junit.Assert.assertEquals
import org.junit.Test

class MemoryFormatTest {

    @Test
    fun megabytesStayInMbBelowOneGigabyte() {
        assertEquals("512 MB", MemoryFormat.mb(512))
        assertEquals("0 MB", MemoryFormat.mb(0))
    }

    @Test
    fun largeValuesSwitchToGigabytes() {
        assertEquals("1.0 GB", MemoryFormat.mb(1024))
        assertEquals("3.5 GB", MemoryFormat.mb(3584))
    }

    @Test
    fun orDashHidesMissingValues() {
        assertEquals("—", MemoryFormat.orDash(0))
        assertEquals("—", MemoryFormat.orDash(-1))
        assertEquals("128 MB", MemoryFormat.orDash(128))
    }

    @Test
    fun summaryMentionsPssHeapAndSystem() {
        val text = MemoryFormat.summary(
            MemorySnapshot(
                pssMb = 48,
                heapUsedMb = 18,
                heapMaxMb = 64,
                systemAvailableMb = 2048
            )
        )
        assertEquals("占用 48 MB · 堆 18/64 MB · 系统可用 2.0 GB", text)
    }
}
