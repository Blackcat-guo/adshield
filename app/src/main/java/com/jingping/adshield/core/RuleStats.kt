package com.jingping.adshield.core

/**
 * 一条被“使用过”的域名规则：命中次数、拦截/放行次数、最近使用时间、来源与归属应用。
 *
 * 由拦截日志与实时流量聚合而来，只用于排序与分组展示，不修改任何规则。
 * [domainClass] 是按域名特征得到的业务大类，来源应用未知时用于分组与展示。
 */
data class DomainUsage(
    val domain: String,
    val count: Int = 0,
    val blockedCount: Int = 0,
    val allowedCount: Int = 0,
    val source: String = "拦截记录",
    val lastSeen: Long = 0L,
    val app: AppRef? = null,
    val domainClass: DomainClass = DomainClass.OTHER
) {
    /** 是否被拦截过；白名单或只被放行的域名返回 false。 */
    val blocked: Boolean get() = blockedCount > 0
}

/** 域名列表的排序方式。 */
enum class DomainSort { USAGE, LAST_SEEN, NAME }

/** 按应用聚合的域名使用统计。 */
data class AppUsageStat(
    val app: AppRef,
    val category: AppCategory,
    val domainCount: Int,
    val totalCount: Int,
    val blockedCount: Int
)

/**
 * 域名使用情况的排序、分组与聚合，全部是纯函数，便于单元测试。
 */
object RuleStats {

    /**
     * 按指定方式排序：使用次数、最近使用时间、域名字母序。
     * 前两种取最大值排序，[DomainSort.NAME] 用域名比较并保持稳定。
     */
    fun sort(usages: List<DomainUsage>, sort: DomainSort): List<DomainUsage> = when (sort) {
        DomainSort.USAGE -> usages.sortedWith(
            compareByDescending<DomainUsage> { it.count }.thenByDescending { it.lastSeen }
        )
        DomainSort.LAST_SEEN -> usages.sortedByDescending { it.lastSeen }
        DomainSort.NAME -> usages.sortedWith(
            compareBy<DomainUsage> { it.domain }.thenByDescending { it.count }
        )
    }

    /** 按归属应用分组，没有归属的域名归入“未知应用”。 */
    fun groupByApp(
        usages: List<DomainUsage>
    ): List<Pair<AppRef?, List<DomainUsage>>> {
        val groups = LinkedHashMap<String, Pair<AppRef?, MutableList<DomainUsage>>>()
        usages.forEach { usage ->
            val key = usage.app?.packageName ?: ""
            val existing = groups[key]
            if (existing == null) {
                groups[key] = usage.app to mutableListOf(usage)
            } else {
                existing.second.add(usage)
            }
        }
        return groups.values
            .map { it.first to it.second.sortedByDescending { item -> item.count } }
            .sortedByDescending { it.second.sumOf { item -> item.count } }
    }

    /**
     * 按应用分类分组，分类之间按该分类下的总命中次数降序。
     * [categoryOf] 把包名映射为分类名；没有归属的域名归入“未归类”。
     */
    fun groupByCategory(
        usages: List<DomainUsage>,
        categoryOf: (String?) -> String
    ): List<Pair<String, List<DomainUsage>>> {
        val groups = LinkedHashMap<String, MutableList<DomainUsage>>()
        usages.forEach { usage ->
            val category = if (usage.app == null) UNCATEGORIZED else categoryOf(usage.app.packageName)
            groups.getOrPut(category) { mutableListOf() }.add(usage)
        }
        return groups.map { (category, items) -> category to items.sortedByDescending { item -> item.count } }
            .sortedByDescending { it.second.sumOf { item -> item.count } }
    }

    /**
     * 按应用聚合使用情况，并按总命中次数降序排列。
     * [categoryOf] 把包名映射为应用分类，用于按应用类展示。
     */
    fun apps(
        usages: List<DomainUsage>,
        categoryOf: (String?) -> AppCategory
    ): List<AppUsageStat> {
        val groups = LinkedHashMap<String, AppUsageStat>()
        usages.forEach { usage ->
            val key = usage.app?.packageName ?: ""
            val existing = groups[key]
            if (existing == null) {
                groups[key] = AppUsageStat(
                    app = usage.app ?: AppRef(null, UNKNOWN_APP_LABEL, AppOrigin.SCOPE),
                    category = categoryOf(key),
                    domainCount = 1,
                    totalCount = usage.count,
                    blockedCount = usage.blockedCount
                )
            } else {
                groups[key] = existing.copy(
                    domainCount = existing.domainCount + 1,
                    totalCount = existing.totalCount + usage.count,
                    blockedCount = existing.blockedCount + usage.blockedCount
                )
            }
        }
        return groups.values.sortedByDescending { it.totalCount }
    }

    /**
     * 按域名业务大类分组：来源应用未知的域名也能归入广告、统计、CDN、内容等大类。
     * 组内按使用次数降序，组间按总次数降序；[DomainClass.OTHER] 归入“其他”。
     */
    fun groupByDomainClass(
        usages: List<DomainUsage>
    ): List<Pair<String, List<DomainUsage>>> {
        val groups = LinkedHashMap<String, MutableList<DomainUsage>>()
        usages.forEach { usage ->
            val label = DomainClassifier.label(usage.domainClass)
            groups.getOrPut(label) { mutableListOf() }.add(usage)
        }
        return groups.map { (label, items) -> label to items.sortedByDescending { item -> item.count } }
            .sortedByDescending { it.second.sumOf { item -> item.count } }
    }

    const val UNCATEGORIZED = "未归类"
    const val UNKNOWN_APP_LABEL = "未知应用"

    /** 分类的中文显示名；与 [AppCategory] 一一对应。 */
    fun categoryLabel(category: AppCategory): String = when (category) {
        AppCategory.READING -> "阅读"
        AppCategory.VIDEO -> "视频"
        AppCategory.GAME -> "游戏"
        AppCategory.TOOL -> "工具"
        AppCategory.SHOPPING -> "购物"
        AppCategory.SOCIAL -> "社交/资讯"
        AppCategory.BROWSER -> "浏览器"
        AppCategory.PAYMENT -> "支付/金融"
        AppCategory.INPUT -> "输入法"
        AppCategory.SYSTEM -> "系统"
        AppCategory.UNKNOWN -> "其他"
    }
}
