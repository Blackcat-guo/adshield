package com.jingping.adshield.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrafficStoreTest {

    private var now = 1_000L
    private fun store(capacity: Int = 3) = TrafficStore(capacity = capacity, clock = { now })

    private fun TrafficStore.add(host: String, action: TrafficAction = TrafficAction.ALLOWED) {
        record(host, null, 53, TrafficChannel.DNS, action, null, 1L, null)
    }

    @Test
    fun recordPublishesCountersOnFlush() {
        val store = store()
        store.add("a.example.com")
        store.add("ads.example.com", TrafficAction.BLOCKED)
        store.add("bad.example.com", TrafficAction.ERROR)
        store.flush()

        val snapshot = store.snapshot.value
        assertEquals(3, snapshot.total)
        assertEquals(1, snapshot.blocked)
        assertEquals(1, snapshot.allowed)
        assertEquals(1, snapshot.errors)
        assertEquals(3, snapshot.events.size)
        assertEquals("bad.example.com", snapshot.events.first().host)
    }

    @Test
    fun capacityKeepsNewestEvents() {
        val store = store(capacity = 2)
        store.add("one.example.com")
        store.add("two.example.com")
        store.add("three.example.com")
        store.flush()

        assertEquals(3, store.snapshot.value.total)
        assertEquals(
            listOf("three.example.com", "two.example.com"),
            store.snapshot.value.events.map { it.host }
        )
    }

    @Test
    fun recentSinceFiltersByWindow() {
        val store = store()
        store.add("old.example.com")
        now += 9_000L
        store.add("new.example.com")

        val recent = store.recentSince(8_000L)
        assertEquals(listOf("new.example.com"), recent.map { it.host })
        assertEquals(2, store.recentSince(20_000L).size)
    }

    @Test
    fun pausedSnapshotStillCollectsAndClearResets() {
        val store = store()
        store.setPaused(true)
        assertTrue(store.snapshot.value.paused)
        store.add("ads.example.com", TrafficAction.BLOCKED)
        store.flush()
        assertEquals(1, store.snapshot.value.total)

        store.clear()
        assertFalse(store.snapshot.value.paused)
        assertEquals(0, store.snapshot.value.total)
        assertEquals(0, store.snapshot.value.blocked)
        assertTrue(store.snapshot.value.events.isEmpty())
    }

    @Test
    fun trimToDropsOldestEventsButKeepsCounters() {
        val store = store(capacity = 20)
        repeat(10) { index -> store.add("host" + index + ".example.com") }
        store.flush()
        assertEquals(10, store.snapshot.value.total)

        val removed = store.trimTo(4)
        assertEquals(6, removed)
        assertEquals(4, store.snapshot.value.events.size)
        assertEquals("host9.example.com", store.snapshot.value.events.first().host)
        assertEquals(10, store.snapshot.value.total)
        assertEquals(0, store.trimTo(4))
    }

    @Test
    fun normalizeHostTrimsAndLowercases() {
        assertEquals("example.com", TrafficStore.normalizeHost("  Example.COM.  "))
        assertEquals("10.0.0.1", TrafficStore.normalizeHost("10.0.0.1"))
    }

    @Test
    fun blankEventIsIgnored() {
        val store = store()
        store.record("   ", null, 53, TrafficChannel.DNS, TrafficAction.ALLOWED, null, 0L, null)
        store.flush()
        assertEquals(0, store.snapshot.value.total)
    }
}
