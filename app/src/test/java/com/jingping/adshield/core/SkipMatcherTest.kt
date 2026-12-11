package com.jingping.adshield.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SkipMatcherTest {

    private val matcher = SkipMatcher()

    private fun node(
        text: String? = null,
        contentDescription: String? = null,
        clickable: Boolean = true,
        actionCount: Int = 0
    ): UiNodeSnapshot = UiNodeSnapshot(
        text = text,
        contentDescription = contentDescription,
        clickable = clickable,
        actionCount = actionCount
    )

    private fun assertSkipped(packageName: String, text: String, expectedRuleId: String? = null) {
        val decision = matcher.decide(packageName, listOf(node(text = text)))
        assertNotNull("应匹配: $text", decision)
        decision!!
        assertTrue(decision.shouldClick)
        assertEquals(text.trim(), decision.nodeText)
        if (expectedRuleId != null) assertEquals(expectedRuleId, decision.ruleId)
    }

    private fun assertNotSkipped(packageName: String, text: String) {
        assertNull("不应匹配: $text", matcher.decide(packageName, listOf(node(text = text))))
    }

    @Test
    fun matchesPlainSkipInFanqie() {
        assertSkipped("com.dragon.read", "跳过", "fanqie_skip")
    }

    @Test
    fun plainSkipDoesNotMatchInOtherPackages() {
        assertNotSkipped("com.other.app", "跳过")
    }

    @Test
    fun matchesSkipAdVariants() {
        assertSkipped("com.other.app", "跳过广告", "skip_common")
        assertSkipped("com.other.app", "跳过此广告")
        assertSkipped("com.other.app", "跳过 5s")
        assertSkipped("com.other.app", "跳过5秒")
        assertSkipped("com.other.app", "5秒 跳过")
        assertSkipped("com.other.app", "关闭广告", "skip_common")
        assertSkipped("com.other.app", "Skip Ad", "skip_common")
        assertSkipped("com.other.app", "SKIP AD")
    }

    @Test
    fun doesNotMatchBodyTextContainingSkip() {
        assertNotSkipped("com.other.app", "他跳过小河")
        assertNotSkipped("com.other.app", "我跳过广告了")
        assertNotSkipped("com.other.app", "跳过广告按钮在右上角")
    }

    @Test
    fun ignoresTextLongerThanLimit() {
        val longText = "跳过 " + "1".repeat(23)
        assertTrue(longText.length > 24)
        assertNotSkipped("com.dragon.read", longText)
    }

    @Test
    fun requireClickableSkipsNonClickableNodes() {
        val decision = matcher.decide(
            "com.other.app",
            listOf(node(text = "关闭广告", clickable = false))
        )
        assertNull(decision)
    }

    @Test
    fun actionCountMakesNonClickableNodeActionable() {
        val decision = matcher.decide(
            "com.other.app",
            listOf(node(text = "关闭广告", clickable = false, actionCount = 1))
        )
        assertNotNull(decision)
        assertTrue(decision!!.shouldClick)
    }

    @Test
    fun matchesContentDescription() {
        val decision = matcher.decide(
            "com.other.app",
            listOf(node(contentDescription = "跳过广告"))
        )
        assertNotNull(decision)
        assertEquals("跳过广告", decision!!.nodeText)
    }

    @Test
    fun trimsNodeText() {
        val decision = matcher.decide("com.other.app", listOf(node(text = "  关闭广告  ")))
        assertNotNull(decision)
        assertEquals("关闭广告", decision!!.nodeText)
    }

    @Test
    fun fanqieOnlyRulesRespectPackage() {
        assertSkipped("com.dragon.read", "忽略广告", "fanqie_skip")
        assertNotSkipped("com.other.app", "忽略广告")
    }

    @Test
    fun commonRuleAppliesAcrossPackages() {
        assertSkipped("com.any.package", "关闭广告", "skip_common")
        assertSkipped("com.dragon.read", "关闭广告", "skip_common")
    }

    @Test
    fun emptyNodesReturnNull() {
        assertNull(matcher.decide("com.other.app", emptyList()))
    }

    @Test
    fun customRuleCanOptOutOfClickableRequirement() {
        val custom = SkipMatcher(
            listOf(
                UiSkipRule(
                    id = "custom_skip",
                    name = "自定义跳过",
                    packages = setOf("com.custom.app"),
                    textPatterns = listOf("^跳过$"),
                    requireClickable = false
                )
            )
        )

        val decision = custom.decide("com.custom.app", listOf(node(text = "跳过", clickable = false)))
        assertNotNull(decision)
        assertEquals("custom_skip", decision!!.ruleId)

        assertNull(custom.decide("com.other.app", listOf(node(text = "跳过"))))
    }

    @Test
    fun rewardGuardDoesNotClickRewardFlowInFanqie() {
        val guarded = SkipMatcher(rewardGuard = { true })
        val decision = guarded.decide(
            "com.dragon.read",
            listOf(
                node(text = "看视频得金币"),
                node(text = "跳过广告")
            )
        )
        assertNull(decision)
    }

    @Test
    fun rewardGuardDoesNotAffectOtherPackages() {
        val guarded = SkipMatcher(rewardGuard = { true })
        val decision = guarded.decide(
            "com.other.app",
            listOf(
                node(text = "看视频得金币"),
                node(text = "跳过广告")
            )
        )
        assertNotNull(decision)
        assertEquals("跳过广告", decision!!.nodeText)
    }

    @Test
    fun rewardGuardStillAllowsNormalSkipWithoutRewardCopy() {
        val guarded = SkipMatcher(rewardGuard = { true })
        val decision = guarded.decide("com.dragon.read", listOf(node(text = "跳过广告")))
        assertNotNull(decision)
        assertEquals("跳过广告", decision!!.nodeText)
    }

    @Test
    fun scansAllNodesUntilMatch() {
        val nodes = listOf(
            node(text = "正文内容"),
            node(text = "继续阅读"),
            node(text = "跳过广告")
        )

        val decision = matcher.decide("com.other.app", nodes)

        assertNotNull(decision)
        assertEquals("跳过广告", decision!!.nodeText)
    }
}
