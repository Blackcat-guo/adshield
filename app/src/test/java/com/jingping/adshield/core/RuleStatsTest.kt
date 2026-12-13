package com.jingping.adshield.core

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 域名使用排序、按应用/按应用类分组与应用聚合的单元测试。
 */
class RuleStatsTest {

    private val appA = AppRef("com.example.a", "应用A", AppOrigin.SCOPE)
    private val appB = AppRef("com.example.b", "应用B", AppOrigin.SHARED)

    private fun usage(
        domain: String,
        count: Int = 1,
        blockedCount: Int = 0,
        lastSeen: Long = 0L,
        app: AppRef? = null
    ) = DomainUsage(
        domain = domain,
        count = count,
        blockedCount = blockedCount,
        allowedCount = count - blockedCount,
        lastSeen = lastSeen,
        app = app
    )

    @Test
    fun sortByUsageDescendingAndLastSeenTieBreak() {
        val usages = listOf(
            usage("a.com", count = 1, lastSeen = 10L, app = appA),
            usage("b.com", count = 3, lastSeen = 20L, app = appA),
            usage("c.com", count = 3, lastSeen = 50L, app = appB)
        )
        val sorted = RuleStats.sort(usages, DomainSort.USAGE)
        assertEquals(listOf("c.com", "b.com", "a.com"), sorted.map { it.domain })
    }

    @Test
    fun sortByLastSeenDescending() {
        val usages = listOf(
            usage("a.com", count = 9, lastSeen = 10L),
            usage("b.com", count = 2, lastSeen = 80L),
            usage("c.com", count = 5, lastSeen = 40L)
        )
        val sorted = RuleStats.sort(usages, DomainSort.LAST_SEEN)
        assertEquals(listOf("b.com", "c.com", "a.com"), sorted.map { it.domain })
    }

    @Test
    fun sortByNameAlphabetical() {
        val usages = listOf(
            usage("z.com", count = 9),
            usage("a.com", count = 1),
            usage("m.com", count = 5)
        )
        val sorted = RuleStats.sort(usages, DomainSort.NAME)
        assertEquals(listOf("a.com", "m.com", "z.com"), sorted.map { it.domain })
    }

    @Test
    fun groupByAppGroupsUnknownFirstAndSortsByTotalCount() {
        val usages = listOf(
            usage("a.com", count = 1, app = appA),
            usage("b.com", count = 5, app = appA),
            usage("c.com", count = 2, app = appB),
            usage("d.com", count = 7)
        )
        val groups = RuleStats.groupByApp(usages)

        // 无归属组（未知应用）与两个已知应用组；组按总次数降序。
        assertEquals(3, groups.size)
        assertEquals(listOf("", "com.example.a", "com.example.b"), groups.map { it.first?.packageName ?: "" })

        // 每组内按次数降序。
        assertEquals(listOf("b.com", "a.com"), groups[1].second.map { it.domain })
        // 无归属组保留 null 的 AppRef，由界面渲染为“未知应用”。
        assertEquals(null, groups[0].first)
        assertEquals("d.com", groups[0].second.first().domain)
    }

    @Test
    fun groupByCategoryMapsUnknownToUncategorized() {
        val usages = listOf(
            usage("a.com", count = 1, app = appA),
            usage("b.com", count = 2, app = appB),
            usage("c.com", count = 4)
        )
        val categories = RuleStats.groupByCategory(usages) { pkg ->
            if (pkg == "com.example.a") "阅读" else "视频"
        }

        // 无归属归入“未归类”，组按总次数降序。
        assertEquals(listOf(RuleStats.UNCATEGORIZED, "视频", "阅读"), categories.map { it.first })
        assertEquals("c.com", categories[0].second.first().domain)
    }

    @Test
    fun appsAggregatesCountsAndSortsByTotal() {
        val usages = listOf(
            usage("a.com", count = 2, blockedCount = 1, app = appA),
            usage("a2.com", count = 1, blockedCount = 0, app = appA),
            usage("b.com", count = 5, blockedCount = 5, app = appB)
        )
        val stats = RuleStats.apps(usages) { if (it == "com.example.a") AppCategory.READING else AppCategory.TOOL }

        assertEquals(2, stats.size)
        assertEquals("应用B", stats[0].app.label)
        assertEquals(5, stats[0].totalCount)
        assertEquals(5, stats[0].blockedCount)
        assertEquals(1, stats[0].domainCount)

        assertEquals("应用A", stats[1].app.label)
        assertEquals(3, stats[1].totalCount)
        assertEquals(1, stats[1].blockedCount)
        assertEquals(2, stats[1].domainCount)
        assertEquals(AppCategory.READING, stats[1].category)
    }

    @Test
    fun appsAssignsUnknownAppForMissingAttribution() {
        val usages = listOf(usage("d.com", count = 4))
        val stats = RuleStats.apps(usages) { AppCategory.UNKNOWN }

        assertEquals(1, stats.size)
        assertEquals(RuleStats.UNKNOWN_APP_LABEL, stats[0].app.label)
        assertEquals(null, stats[0].app.packageName)
        assertEquals(AppOrigin.SCOPE, stats[0].app.origin)
        assertEquals(4, stats[0].totalCount)
    }

    @Test
    fun categoryLabelMapsEachCategory() {
        assertEquals("阅读", RuleStats.categoryLabel(AppCategory.READING))
        assertEquals("游戏", RuleStats.categoryLabel(AppCategory.GAME))
        assertEquals("支付/金融", RuleStats.categoryLabel(AppCategory.PAYMENT))
        assertEquals("其他", RuleStats.categoryLabel(AppCategory.UNKNOWN))
    }

    @Test
    fun groupByDomainClassGroupsAndSortsByTotal() {
        val usages = listOf(
            DomainUsage("googlesyndication.com", count = 5, blockedCount = 4, domainClass = DomainClass.AD),
            DomainUsage("x-ad.com", count = 9, blockedCount = 0, domainClass = DomainClass.AD),
            DomainUsage("iqiyi.com", count = 7, blockedCount = 0, domainClass = DomainClass.VIDEO),
            DomainUsage("some.unknown.host", count = 2, blockedCount = 1, domainClass = DomainClass.OTHER)
        )
        val groups = RuleStats.groupByDomainClass(usages)

        assertEquals(listOf("广告", "视频", "其他"), groups.map { it.first })
        assertEquals(listOf("x-ad.com", "googlesyndication.com"), groups[0].second.map { it.domain })
        assertEquals(9, groups[0].second.first().count)
        assertEquals("iqiyi.com", groups[1].second.first().domain)
    }
}
