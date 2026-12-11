package com.jingping.adshield.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleMatcherTest {

    private fun rule(
        pattern: String,
        kind: PatternKind = PatternKind.SUFFIX,
        action: RuleAction = RuleAction.BLOCK
    ): DomainRule = DomainRule(pattern = pattern, kind = kind, action = action)

    @Test
    fun suffixMatch_hitsApexAndSubdomains() {
        val matcher = RuleMatcher(listOf(rule("example.com")))

        assertTrue(matcher.match("example.com").blocked)
        assertTrue(matcher.match("a.example.com").blocked)
        assertTrue(matcher.match("a.b.example.com").blocked)
        assertEquals("example.com", matcher.match("a.b.example.com").rule?.pattern)
    }

    @Test
    fun suffixMatch_doesNotHitLookalikes() {
        val matcher = RuleMatcher(listOf(rule("example.com")))

        assertFalse(matcher.match("badexample.com").blocked)
        assertNull(matcher.match("badexample.com").rule)
        assertFalse(matcher.match("example.com.evil.com").blocked)
        assertFalse(matcher.match("notexample.com").blocked)
    }

    @Test
    fun suffixMatch_isCaseAndTrailingDotInsensitive() {
        val matcher = RuleMatcher(listOf(rule("example.com")))

        assertTrue(matcher.match("A.B.EXAMPLE.COM.").blocked)
    }

    @Test
    fun exactMatch_onlyHitsItself() {
        val matcher = RuleMatcher(listOf(rule("exact.example.com", PatternKind.EXACT)))

        assertTrue(matcher.match("exact.example.com").blocked)
        assertFalse(matcher.match("a.exact.example.com").blocked)
        assertFalse(matcher.match("sub.exact.example.com").blocked)
        assertFalse(matcher.match("example.com").blocked)
    }

    @Test
    fun wildcardMatch_hitsSubdomainsButNotApex() {
        val matcher = RuleMatcher(listOf(rule("*.example.com", PatternKind.WILDCARD)))

        assertTrue(matcher.match("a.example.com").blocked)
        assertTrue(matcher.match("a.b.example.com").blocked)
        assertFalse(matcher.match("example.com").blocked)
        assertFalse(matcher.match("badexample.com").blocked)
    }

    @Test
    fun allowRuleIsReportedButNotBlocked() {
        val matcher = RuleMatcher(listOf(rule("good.example.com", PatternKind.EXACT, RuleAction.ALLOW)))

        val result = matcher.match("good.example.com")
        assertFalse(result.blocked)
        assertEquals(RuleAction.ALLOW, result.rule?.action)
    }

    @Test
    fun emptyHostNeverMatches() {
        val matcher = RuleMatcher(listOf(rule("example.com")))

        val result = matcher.match(" . ")
        assertFalse(result.blocked)
        assertNull(result.rule)
        assertEquals("", result.host)
    }

    @Test
    fun normalizeHost_lowercasesAndTrimsDots() {
        assertEquals("example.com", RuleMatcher.normalizeHost(" EXAMPLE.COM. "))
        assertEquals("example.com", RuleMatcher.normalizeHost(".example.com"))
        assertEquals("example.com", RuleMatcher.normalizeHost("example.com."))
        assertEquals("a.b.example.com", RuleMatcher.normalizeHost("A.B.Example.Com"))
        assertEquals("", RuleMatcher.normalizeHost("."))
    }

    @Test
    fun normalizeHost_convertsIdnToPunycode() {
        assertEquals("xn--fsqu00a.xn--0zwm56d", RuleMatcher.normalizeHost("例子.测试"))
    }

    @Test
    fun idnRule_matchesIdnAndPunycodeHost() {
        val matcher = RuleMatcher(listOf(rule("例子.测试")))

        assertTrue(matcher.match("www.例子.测试").blocked)
        assertTrue(matcher.match("xn--fsqu00a.xn--0zwm56d").blocked)
        assertFalse(matcher.match("xn--fsqu00a.xn--0zwm56e").blocked)
    }

    @Test
    fun wildcardToRegex_escapesDots() {
        val regex = RuleMatcher.wildcardToRegex("*.example.com")

        assertEquals("^.*\\.example\\.com$", regex.pattern)
        assertTrue(regex.matches("a.example.com"))
        assertTrue(regex.matches("a.b.example.com"))
        assertFalse(regex.matches("example.com"))
        assertFalse(regex.matches("aXexampleXcom"))
        assertFalse(regex.matches("a.example.com.evil.com"))
    }

    @Test
    fun wildcardToRegex_escapesRegexSpecialCharacters() {
        val regex = RuleMatcher.wildcardToRegex("ad+track.example.com")

        assertTrue(regex.matches("ad+track.example.com"))
        assertFalse(regex.matches("adXtrack.example.com"))
        assertFalse(regex.matches("adtrack.example.com"))
    }
}
