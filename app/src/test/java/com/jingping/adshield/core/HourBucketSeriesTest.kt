package com.jingping.adshield.core

import org.junit.Assert.assertEquals
import org.junit.Test

class HourBucketSeriesTest {

    private var now = 1_700_000_000_000L

    @Test
    fun seriesFillsZeroForHoursWithoutData() {
        val series = HourBucketSeries(24) { now }
        series.record()
        assertEquals(listOf(0, 0, 1), series.series(3))
    }

    @Test
    fun recordsAccumulateInsideSameHour() {
        val series = HourBucketSeries(24) { now }
        series.record()
        series.record()
        series.record(2)
        assertEquals(4, series.series(1).last())
    }

    @Test
    fun dataOlderThanWindowIsDropped() {
        val series = HourBucketSeries(24) { now }
        series.record()
        now += 3 * 3_600_000L
        series.record()
        assertEquals(listOf(0, 0, 1), series.series(3))
    }

    @Test
    fun resetClearsAllBuckets() {
        val series = HourBucketSeries(24) { now }
        series.record(5)
        series.reset()
        assertEquals(0, series.series(1).single())
    }
}
