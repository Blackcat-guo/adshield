package com.jingping.adshield.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdAppClassifierTest {

    private fun signal(
        pkg: String,
        label: String,
        system: Boolean = false,
        launch: Boolean = true,
        internet: Boolean = true
    ) = AppSignal(pkg, label, system, launch, internet)

    @Test
    fun recommendsReadingApp() {
        val result = AdAppClassifier.classifyOne(signal("com.example.novel", "某某小说"))
        assertEquals(AppCategory.READING, result.category)
        assertTrue(result.recommended)
        assertTrue(result.reason.contains("阅读"))
    }

    @Test
    fun recommendsKnownVideoPackageEvenWithPlainLabel() {
        val result = AdAppClassifier.classifyOne(signal("tv.danmaku.bili", "哔哩哔哩"))
        assertEquals(AppCategory.VIDEO, result.category)
        assertTrue(result.recommended)
    }

    @Test
    fun excludesPaymentApps() {
        val result = AdAppClassifier.classifyOne(signal("com.eg.android.AlipayGphone", "支付宝"))
        assertEquals(AppCategory.PAYMENT, result.category)
        assertFalse(result.recommended)
    }

    @Test
    fun excludesBrowserApps() {
        val result = AdAppClassifier.classifyOne(signal("com.example.browser", "某某浏览器"))
        assertEquals(AppCategory.BROWSER, result.category)
        assertFalse(result.recommended)
    }

    @Test
    fun excludesSystemAppsAndAppsWithoutLauncher() {
        assertFalse(AdAppClassifier.classifyOne(signal("com.android.settings", "设置", system = true)).recommended)
        assertFalse(AdAppClassifier.classifyOne(signal("com.example.service", "后台服务", launch = false)).recommended)
    }

    @Test
    fun excludesAppsWithoutInternet() {
        val result = AdAppClassifier.classifyOne(signal("com.example.offline", "离线笔记", internet = false))
        assertFalse(result.recommended)
        assertEquals(AppCategory.UNKNOWN, result.category)
    }

    @Test
    fun classifySortsRecommendedFirst() {
        val result = AdAppClassifier.classify(
            listOf(
                signal("com.example.pay", "支付钱包"),
                signal("com.example.game", "某某游戏"),
                signal("com.example.tool", "清理助手")
            )
        )
        assertTrue(result.first().recommended)
        assertEquals(3, result.size)
        assertFalse(result.last().recommended)
    }
}
