package com.jingping.adshield.core


/**
 * 广告跳过规则匹配器（纯函数，便于单测）。
 * 只匹配明确的「跳过/关闭广告」按钮，避免误点正文里的「跳过」二字。
 */
class SkipMatcher(
    rules: List<UiSkipRule> = defaultRules(),
    private val rewardGuard: () -> Boolean = { false }
) {

    private class Compiled(val rule: UiSkipRule, val regexes: List<Regex>)

    private val compiled: List<Compiled> = rules.map { rule ->
        Compiled(rule, rule.textPatterns.map { Regex(it, RegexOption.IGNORE_CASE) })
    }

    fun decide(packageName: String, nodes: List<UiNodeSnapshot>): SkipDecision? {
        if (nodes.isEmpty()) return null
        // 收益保护开启时，番茄的「看视频得金币 / 解锁听书时长」页面不自动点，
        // 避免把用户主动触发的激励流程关掉，导致奖励或时长不到账。
        if (rewardGuard() &&
            packageName == ListeningRewardGuard.TARGET_PACKAGE &&
            ListeningRewardGuard.isRewardFlow(nodes)
        ) {
            return null
        }
        for (entry in compiled) {
            val rule = entry.rule
            if (rule.packages.isNotEmpty() && packageName !in rule.packages) continue
            for (node in nodes) {
                val candidates = ArrayList<String>(2)
                node.text?.let { candidates.add(it) }
                node.contentDescription?.let { candidates.add(it) }
                for (raw in candidates) {
                    val text = raw.trim()
                    if (text.isEmpty() || text.length > 24) continue
                    if (entry.regexes.any { it.matches(text) }) {
                        if (rule.requireClickable && !node.clickable && node.actionCount == 0) continue
                        return SkipDecision(
                            shouldClick = true,
                            nodeText = text,
                            ruleId = rule.id,
                            reason = "matched: " + text
                        )
                    }
                }
            }
        }
        return null
    }

    companion object {
        fun defaultRules(): List<UiSkipRule> = listOf(
            UiSkipRule(
                id = "skip_common",
                name = "通用广告跳过",
                packages = emptySet(),
                textPatterns = listOf(
                    "^跳过广告$",
                    "^跳过此广告$",
                    "^跳过\\s*[0-9]+\\s*[sS秒]?$",
                    "^[0-9]+\\s*[sS秒]\\s*跳过$",
                    "^关闭广告$",
                    "^skip\\s*ad$"
                )
            ),
            UiSkipRule(
                id = "fanqie_skip",
                name = "番茄小说跳过",
                packages = setOf("com.dragon.read"),
                requireClickable = false,
                textPatterns = listOf(
                    "^跳过(广告)?\\s*[0-9]*\\s*[sS秒]?$",
                    "^忽略广告$",
                    "^关闭(广告|此广告)$"
                )
            )
        )
    }
}
