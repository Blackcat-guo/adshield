package com.jingping.adshield.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningRewardGuardTest {

    @Test
    fun protectsFanqieBusinessHostsButNotSsnssdkAds() {
        val rules = ArrayList<DomainRule>()
        rules.add(DomainRule("snssdk.com", PatternKind.SUFFIX, RuleAction.BLOCK, "test"))
        rules.add(DomainRule("pangolin-sdk-toutiao.com", PatternKind.SUFFIX, RuleAction.BLOCK, "test"))
        rules.add(DomainRule("fanqienovel.com", PatternKind.SUFFIX, RuleAction.BLOCK, "test"))
        rules.addAll(ListeningRewardGuard.protectionRules())
        val engine = RuleEngine.Builder().addRules(rules).build()

        assertFalse(engine.match("fanqienovel.com").blocked)
        assertFalse(engine.match("api.fanqienovel.com").blocked)
        assertFalse(engine.match("reading.fanqienovel.com").blocked)
        assertFalse(engine.match("novel.snssdk.com").blocked)
        // 精确放行 novel.snssdk.com，不应顺带放行穿山甲广告子域
        assertTrue(engine.match("pangolin.snssdk.com").blocked)
        assertTrue(engine.match("api-access.pangolin-sdk-toutiao.com").blocked)
    }

    @Test
    fun hostProtectionUsesDomainBoundary() {
        assertTrue(ListeningRewardGuard.isProtectedHost("fanqienovel.com"))
        assertTrue(ListeningRewardGuard.isProtectedHost("API.FANQIENOVEL.COM."))
        assertTrue(ListeningRewardGuard.isProtectedHost("novel.snssdk.com"))
        assertFalse(ListeningRewardGuard.isProtectedHost("evilfanqienovel.com"))
        assertFalse(ListeningRewardGuard.isProtectedHost("fanqienovel.com.evil.example"))
        assertFalse(ListeningRewardGuard.isProtectedHost("pangolin.snssdk.com"))
    }

    @Test
    fun recognizesRewardFlowCopy() {
        assertTrue(ListeningRewardGuard.isRewardFlow(listOf(UiNodeSnapshot(text = "看视频得金币"))))
        assertTrue(ListeningRewardGuard.isRewardFlow(listOf(UiNodeSnapshot(text = "观看完整视频解锁听书时长"))))
        assertTrue(ListeningRewardGuard.isRewardFlow(listOf(UiNodeSnapshot(text = "金币已到账，点击领取"))))
        assertTrue(ListeningRewardGuard.isRewardFlow(listOf(UiNodeSnapshot(contentDescription = "看广告免广告"))))
    }

    @Test
    fun doesNotTreatNormalReadingOrSkipCopyAsRewardFlow() {
        assertFalse(ListeningRewardGuard.isRewardFlow(listOf(UiNodeSnapshot(text = "跳过广告"))))
        assertFalse(ListeningRewardGuard.isRewardFlow(listOf(UiNodeSnapshot(text = "继续阅读"))))
        assertFalse(ListeningRewardGuard.isRewardFlow(listOf(UiNodeSnapshot(text = "听书"))))
        assertFalse(ListeningRewardGuard.isRewardFlow(emptyList()))
    }
}
