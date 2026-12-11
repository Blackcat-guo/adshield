package com.jingping.adshield.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleParserTest {

    @Test
    fun parsesHostsLines() {
        val rules = RuleParser.parse(
            """
            0.0.0.0 ads.example.com
            127.0.0.1 tracker.example.net
            """.trimIndent(),
            "hosts"
        )

        assertEquals(2, rules.size)
        assertEquals("ads.example.com", rules[0].pattern)
        assertEquals(PatternKind.SUFFIX, rules[0].kind)
        assertEquals(RuleAction.BLOCK, rules[0].action)
        assertEquals("hosts", rules[0].groupId)
        assertEquals("tracker.example.net", rules[1].pattern)
        assertEquals(PatternKind.SUFFIX, rules[1].kind)
    }

    @Test
    fun parsesAdblockBlockAndAllowRules() {
        val rules = RuleParser.parse("||ads.example.com^\n@@||good.example.com^", "adblock")

        assertEquals(2, rules.size)
        assertEquals("ads.example.com", rules[0].pattern)
        assertEquals(PatternKind.SUFFIX, rules[0].kind)
        assertEquals(RuleAction.BLOCK, rules[0].action)
        assertEquals("good.example.com", rules[1].pattern)
        assertEquals(PatternKind.SUFFIX, rules[1].kind)
        assertEquals(RuleAction.ALLOW, rules[1].action)
    }

    @Test
    fun stripsAdblockOptionsAndUrlPaths() {
        val rules = RuleParser.parse("||cdn.example.com^\$third-party\nhttps://ads.example.com/track?x=1", "adblock")

        assertEquals(2, rules.size)
        assertEquals("cdn.example.com", rules[0].pattern)
        assertEquals("ads.example.com", rules[1].pattern)
    }

    @Test
    fun parsesPlainDomainAsSuffixAndWildcardAsWildcard() {
        val rules = RuleParser.parse("plain.example.com\n*.wild.example.com", "custom")

        assertEquals(2, rules.size)
        assertEquals(PatternKind.SUFFIX, rules[0].kind)
        assertEquals("plain.example.com", rules[0].pattern)
        assertEquals(PatternKind.WILDCARD, rules[1].kind)
        assertEquals("*.wild.example.com", rules[1].pattern)
    }

    @Test
    fun ignoresCommentsBlankLinesAndInlineComments() {
        val rules = RuleParser.parse(
            "# hosts 注释\n! adblock 注释\n\n   \nads.example.com # 行内注释",
            "custom"
        )

        assertEquals(1, rules.size)
        assertEquals("ads.example.com", rules.single().pattern)
    }

    @Test
    fun deduplicatesSameActionAndPattern() {
        val rules = RuleParser.parse(
            "ads.example.com\n||ads.example.com^\n0.0.0.0 ads.example.com",
            "custom"
        )

        assertEquals(1, rules.size)
        assertEquals("ads.example.com", rules.single().pattern)
    }

    @Test
    fun keepsAllowAndBlockOfSameDomain() {
        val rules = RuleParser.parse("ads.example.com\n@@||ads.example.com^", "custom")

        assertEquals(2, rules.size)
        assertEquals(RuleAction.BLOCK, rules[0].action)
        assertEquals(RuleAction.ALLOW, rules[1].action)
    }

    @Test
    fun ignoresInvalidLines() {
        val rules = RuleParser.parse("||^\n|\n..\nnotadomain\n", "custom")

        assertEquals(0, rules.size)
    }

    @Test
    fun allowsLocalhostButRejectsOtherSingleLabels() {
        assertEquals(1, RuleParser.parse("localhost", "custom").size)
        assertEquals(0, RuleParser.parse("intranet", "custom").size)
    }

    @Test
    fun defaultActionAppliesToPlainRules() {
        val rules = RuleParser.parse("example.com\n@@||good.example.com^", "custom", RuleAction.ALLOW)

        assertEquals(2, rules.size)
        assertTrue(rules.all { it.action == RuleAction.ALLOW })
    }
}
