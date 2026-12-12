package com.jingping.adshield.core

import com.jingping.adshield.data.TrafficAction
import com.jingping.adshield.data.TrafficEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppRulesTest {

    private val app = AppRef("com.dragon.read", "番茄小说", AppOrigin.SCOPE)

    private fun event(
        host: String,
        action: TrafficAction = TrafficAction.ALLOWED,
        rule: String? = null,
        time: Long = 0L,
        owner: AppRef? = app
    ): TrafficEvent = TrafficEvent(
        time = time,
        host = host,
        action = action,
        rule = rule,
        app = owner
    )

    @Test
    fun digestGroupsDomainsAndKeepsLatestRule() {
        val events = listOf(
            event("a.snssdk.com", TrafficAction.BLOCKED, "pangle", time = 10),
            event("a.snssdk.com", TrafficAction.BLOCKED, "pangle", time = 30),
            event("b.snssdk.com", TrafficAction.BLOCKED, "pangle", time = 20),
            event("reading.fanqienovel.com", TrafficAction.ALLOWED, "allow", time = 40),
            event("other.example.com", TrafficAction.ALLOWED, owner = AppRef("com.other", "其他", AppOrigin.DOMAIN))
        )

        val digest = AppRules.digest(app, events, customRules = "", whitelist = "")

        assertEquals(3, digest.domains.size)
        val first = digest.domains.first()
        assertEquals("a.snssdk.com", first.domain)
        assertEquals(2, first.count)
        assertTrue(first.blocked)
        assertEquals("pangle", first.rule)
    }

    @Test
    fun digestWithoutPackageNameReturnsEmpty() {
        val digest = AppRules.digest(
            app = AppRef(null, "未知应用", AppOrigin.DOMAIN),
            events = listOf(event("a.snssdk.com")),
            customRules = "",
            whitelist = ""
        )
        assertTrue(digest.domains.isEmpty())
        assertTrue(digest.customLines.isEmpty())
    }

    @Test
    fun matchingLinesFindsDomainLinesAndSkipsComments() {
        val text = """
            # 注释行
            ||a.snssdk.com^
            ! 另一条注释
            ||b.snssdk.com^
            ||unrelated.com^
        """.trimIndent()

        val lines = AppRules.matchingLines(text, listOf("a.snssdk.com", "b.snssdk.com"))

        assertEquals(2, lines.size)
        assertTrue(lines.contains("||a.snssdk.com^"))
        assertTrue(lines.contains("||b.snssdk.com^"))
    }
}
