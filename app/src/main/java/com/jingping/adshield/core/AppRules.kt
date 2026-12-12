package com.jingping.adshield.core

import com.jingping.adshield.data.TrafficAction
import com.jingping.adshield.data.TrafficEvent

/** 某个应用触达的一个域名，以及它最近的命中情况。 */
data class AppDomainHit(
    val domain: String,
    val count: Int,
    val blocked: Boolean,
    val rule: String?,
    val lastSeen: Long
)

/** “应用 → 相关域名 → 相关规则”的只读汇总，供应用详情弹窗使用。 */
data class AppRuleDigest(
    val domains: List<AppDomainHit> = emptyList(),
    val customLines: List<String> = emptyList(),
    val whitelistLines: List<String> = emptyList()
)

object AppRules {

    /**
     * 从实时流量中反查某个应用触达的域名，并挑出用户自定义/白名单中与之相关的行。
     * 只做只读汇总，不修改任何规则。
     */
    fun digest(
        app: AppRef,
        events: List<TrafficEvent>,
        customRules: String,
        whitelist: String,
        limit: Int = 20
    ): AppRuleDigest {
        val pkg = app.packageName ?: return AppRuleDigest()
        val hits = events
            .filter { it.app?.packageName == pkg && it.host.isNotBlank() }
            .groupBy { it.host }
            .map { (host, list) ->
                val latest = list.maxByOrNull { it.time }
                AppDomainHit(
                    domain = host,
                    count = list.size,
                    blocked = list.any { it.action == TrafficAction.BLOCKED },
                    rule = latest?.rule?.takeIf { it.isNotBlank() },
                    lastSeen = latest?.time ?: 0L
                )
            }
            .sortedWith(compareByDescending<AppDomainHit> { it.count }.thenByDescending { it.lastSeen })
            .take(limit.coerceAtLeast(1))
        val domains = hits.map { it.domain }
        return AppRuleDigest(
            domains = hits,
            customLines = matchingLines(customRules, domains),
            whitelistLines = matchingLines(whitelist, domains)
        )
    }

    /** 按行找出包含任一域名的规则文本；跳过空行与注释。 */
    fun matchingLines(text: String, domains: List<String>): List<String> {
        if (text.isBlank() || domains.isEmpty()) return emptyList()
        val needles = domains.map { it.lowercase() }
        return text.lineSequence()
            .map { it.trim() }
            .filter { line ->
                line.isNotEmpty() && !line.startsWith("#") && !line.startsWith("!") &&
                    needles.any { line.lowercase().contains(it) }
            }
            .distinct()
            .toList()
    }
}
