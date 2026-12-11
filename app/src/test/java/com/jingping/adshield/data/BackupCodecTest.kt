package com.jingping.adshield.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {

    private fun payload() = BackupPayload(
        exportedAt = 1_700_000_000_000L,
        selectedPackages = listOf("com.dragon.read", "tv.danmaku.bili"),
        customRules = "ads.example.com",
        whitelist = "safe.example.com",
        dnsUpstream = "119.29.29.29",
        blockResponse = "ZERO",
        themeMode = "DARK",
        filterMode = "SELECTED",
        upstreamType = "HTTP",
        upstreamHost = "10.0.2.2",
        upstreamPort = 7890,
        skipEnabled = false,
        listenRewardGuard = false,
        longPressIdentify = false,
        autoUpdate = true,
        strongMode = true,
        compatMode = false,
        backgroundResident = false,
        memorySaver = false,
        groups = mapOf("pangle" to true, "gdt" to false)
    )

    @Test
    fun roundTripPreservesSettings() {
        val decoded = BackupCodec.decode(BackupCodec.encode(payload()))
        assertNotNull(decoded)
        assertEquals(payload(), decoded)
    }

    @Test
    fun decodeRejectsBlankOrGarbage() {
        assertNull(BackupCodec.decode(""))
        assertNull(BackupCodec.decode("not json"))
    }

    @Test
    fun decodeRejectsUnsupportedSchema() {
        assertNull(BackupCodec.decode("{\"schema\":99}"))
    }

    @Test
    fun decodeIgnoresUnknownFields() {
        val text = "{\"schema\":1,\"future_field\":true,\"selected_packages\":[\"a\"]}"
        val decoded = BackupCodec.decode(text)
        assertNotNull(decoded)
        assertEquals(listOf("a"), decoded!!.selectedPackages)
    }

    @Test
    fun oldBackupWithoutListenGuardDefaultsToTrue() {
        val decoded = BackupCodec.decode("{\"schema\":1,\"selected_packages\":[\"a\"]}")
        assertNotNull(decoded)
        assertTrue(decoded!!.listenRewardGuard)
        assertTrue(decoded.longPressIdentify)
        assertTrue(decoded.backgroundResident)
        assertTrue(decoded.memorySaver)
    }

    @Test
    fun fileNameUsesTimestampAndJsonExtension() {
        val name = BackupCodec.fileName(0L)
        assertTrue(name.startsWith("adshield-backup-"))
        assertTrue(name.endsWith(".json"))
    }
}
