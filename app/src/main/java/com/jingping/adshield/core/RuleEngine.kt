package com.jingping.adshield.core

/**
 * 规则引擎：白名单（ALLOW）优先级最高，其余按分组汇总后匹配。
 */
class RuleEngine private constructor(
    private val allowMatcher: RuleMatcher,
    private val blockMatcher: RuleMatcher,
    val ruleCount: Int
) : DomainMatcher {

    override fun match(host: String): MatchResult {
        val allow = allowMatcher.match(host)
        if (allow.rule != null) {
            return MatchResult(blocked = false, rule = allow.rule, host = allow.host)
        }
        val blocked = blockMatcher.match(host)
        if (blocked.rule != null) {
            return MatchResult(blocked = true, rule = blocked.rule, host = blocked.host)
        }
        return MatchResult(false, null, host)
    }

    class Builder {
        private val rules = ArrayList<DomainRule>(1024)

        fun addGroup(group: RuleGroup): Builder {
            rules.addAll(group.rules)
            return this
        }

        fun addRules(list: List<DomainRule>): Builder {
            rules.addAll(list)
            return this
        }

        fun build(): RuleEngine {
            val allow = ArrayList<DomainRule>()
            val block = ArrayList<DomainRule>()
            for (rule in rules) {
                if (rule.action == RuleAction.ALLOW) allow.add(rule) else block.add(rule)
            }
            return RuleEngine(RuleMatcher(allow), RuleMatcher(block), rules.size)
        }
    }

    companion object {
        fun empty(): RuleEngine = Builder().build()
        fun of(groups: List<RuleGroup>): RuleEngine {
            val b = Builder()
            groups.forEach { b.addGroup(it) }
            return b.build()
        }
    }
}
