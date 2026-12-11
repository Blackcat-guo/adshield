package com.jingping.adshield.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleEngineTest {

    private fun block(
        pattern: String,
        kind: PatternKind = PatternKind.SUFFIX,
        groupId: String = "block"
    ): DomainRule = DomainRule(pattern = pattern, kind = kind, action = RuleAction.BLOCK, groupId = groupId)

    private fun allow(
        pattern: String,
        kind: PatternKind = PatternKind.SUFFIX,
        groupId: String = "allow"
    ): DomainRule = DomainRule(pattern = pattern, kind = kind, action = RuleAction.ALLOW, groupId = groupId)

    @Test
    fun allowWinsOverBlockForSameDomain() {
        val engine = RuleEngine.Builder()
            .addRules(listOf(block("ads.example.com"), allow("ads.example.com")))
            .build()

        val result = engine.match("ads.example.com")
        assertFalse(result.blocked)
        assertEquals(RuleAction.ALLOW, result.rule?.action)
        assertEquals("allow", result.rule?.groupId)
    }

    @Test
    fun allowOnParentDomainOverridesBlockedSubdomain() {
        val engine = RuleEngine.Builder()
            .addRules(
                listOf(
                    block("track.ads.example.com"),
                    allow("example.com")
                )
            )
            .build()

        val result = engine.match("track.ads.example.com")
        assertFalse(result.blocked)
        assertEquals("allow", result.rule?.groupId)
    }

    @Test
    fun blockRuleReportsBlockedAndGroup() {
        val engine = RuleEngine.Builder()
            .addRules(listOf(block("ads.example.com", groupId = "pangle")))
            .build()

        val result = engine.match("x.ads.example.com")
        assertTrue(result.blocked)
        assertEquals("pangle", result.rule?.groupId)
        assertEquals(PatternKind.SUFFIX, result.rule?.kind)
    }

    @Test
    fun multipleGroupsAreMerged() {
        val g1 = RuleGroup(
            id = "g1",
            name = "组1",
            description = "",
            rules = listOf(
                block("a.example.com", groupId = "g1"),
                block("b.example.com", PatternKind.EXACT, "g1")
            )
        )
        val g2 = RuleGroup(
            id = "g2",
            name = "组2",
            description = "",
            rules = listOf(block("*.c.example.net", PatternKind.WILDCARD, "g2"))
        )

        val engine = RuleEngine.of(listOf(g1, g2))

        assertEquals(3, engine.ruleCount)
        assertTrue(engine.match("x.a.example.com").blocked)
        assertTrue(engine.match("b.example.com").blocked)
        assertFalse(engine.match("x.b.example.com").blocked)
        assertTrue(engine.match("x.c.example.net").blocked)
    }

    @Test
    fun builderAddGroupAndAddRulesBothWork() {
        val group = RuleGroup(
            id = "g",
            name = "g",
            description = "",
            rules = listOf(block("one.example.com"))
        )
        val engine = RuleEngine.Builder()
            .addGroup(group)
            .addRules(listOf(block("two.example.com")))
            .build()

        assertEquals(2, engine.ruleCount)
        assertTrue(engine.match("one.example.com").blocked)
        assertTrue(engine.match("two.example.com").blocked)
    }

    @Test
    fun emptyEngineReturnsUnblocked() {
        val engine = RuleEngine.empty()

        assertEquals(0, engine.ruleCount)
        val result = engine.match("ads.example.com")
        assertFalse(result.blocked)
        assertNull(result.rule)
        assertEquals("ads.example.com", result.host)
    }
}
