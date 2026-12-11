package com.jingping.adshield.core

/** 一条域名规则。 */
enum class RuleAction { BLOCK, ALLOW }

enum class PatternKind { EXACT, SUFFIX, WILDCARD }

data class DomainRule(
    val pattern: String,
    val kind: PatternKind,
    val action: RuleAction = RuleAction.BLOCK,
    val groupId: String = "custom",
    val note: String = ""
)

/** 一组规则（内置分组或用户自定义）。 */
data class RuleGroup(
    val id: String,
    val name: String,
    val description: String,
    val category: String = "ad",
    val defaultEnabled: Boolean = true,
    val rules: List<DomainRule> = emptyList()
)

data class MatchResult(
    val blocked: Boolean,
    val rule: DomainRule? = null,
    val host: String = ""
)

interface DomainMatcher {
    fun match(host: String): MatchResult
}

/** UI 自动化规则（无障碍点击）。 */
data class UiSkipRule(
    val id: String,
    val name: String,
    val packages: Set<String> = emptySet(),
    val textPatterns: List<String> = emptyList(),
    val requireClickable: Boolean = true
)

/** 用于单元测试与规则匹配的界面节点快照。 */
data class UiNodeSnapshot(
    val text: String? = null,
    val contentDescription: String? = null,
    val viewId: String? = null,
    val clickable: Boolean = false,
    val actionCount: Int = 0
)

data class SkipDecision(
    val shouldClick: Boolean,
    val nodeText: String? = null,
    val ruleId: String? = null,
    val reason: String = ""
)
