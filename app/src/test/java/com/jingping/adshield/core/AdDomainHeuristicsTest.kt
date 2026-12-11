package com.jingping.adshield.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdDomainHeuristicsTest {

    @Test
    fun knownAdNetworksScoreHigherThanContentHosts() {
        assertTrue(AdDomainHeuristics.score("pangolin.snssdk.com") > AdDomainHeuristics.score("fanqienovel.com"))
        assertTrue(AdDomainHeuristics.isLikelyAd("gdt.qq.com"))
        assertTrue(AdDomainHeuristics.isLikelyAd("doubleclick.net"))
    }

    @Test
    fun genericAdLabelsAreDetected() {
        assertTrue(AdDomainHeuristics.isLikelyAd("ad.example.com"))
        assertTrue(AdDomainHeuristics.isLikelyAd("ads.example.com"))
        assertFalse(AdDomainHeuristics.isLikelyAd("download.example.com"))
        assertFalse(AdDomainHeuristics.isLikelyAd(""))
    }

    @Test
    fun strongTokensOutrankWeakSignals() {
        assertTrue(AdDomainHeuristics.score("pangle.example.com") > AdDomainHeuristics.score("track.example.com"))
        assertEquals(0, AdDomainHeuristics.score("example.com"))
    }
}
