package com.jingping.adshield.core

import java.net.IDN
import java.util.Locale

/**
 * 高效域名匹配器：
 * - exact: 精确匹配
 * - suffix: 后缀匹配（example.com 命中 a.b.example.com）
 * - wildcard: glob（* 匹配任意字符）
 */
class RuleMatcher(rules: List<DomainRule>) : DomainMatcher {

    private class Node {
        val children = HashMap<String, Node>(4)
        var rule: DomainRule? = null
    }

    private val exact = HashMap<String, DomainRule>(rules.size)
    private val suffixRoot = Node()
    private val wildcards: List<Pair<Regex, DomainRule>>

    init {
        val wildcardList = ArrayList<Pair<Regex, DomainRule>>()
        for (rule in rules) {
            when (rule.kind) {
                PatternKind.EXACT -> exact[normalizeHost(rule.pattern)] = rule
                PatternKind.SUFFIX -> insertSuffix(normalizeHost(rule.pattern), rule)
                PatternKind.WILDCARD -> {
                    val regex = wildcardToRegex(normalizeHost(rule.pattern))
                    wildcardList.add(regex to rule)
                }
            }
        }
        wildcards = wildcardList
    }

    private fun insertSuffix(host: String, rule: DomainRule) {
        val labels = host.split('.').filter { it.isNotEmpty() }
        if (labels.isEmpty()) return
        var node = suffixRoot
        for (i in labels.indices.reversed()) {
            node = node.children.getOrPut(labels[i]) { Node() }
        }
        // 同一后缀若有多条，BLOCK 优先于 ALLOW（ALLOW 由上层单独处理）
        if (node.rule == null || rule.action == RuleAction.BLOCK) node.rule = rule
    }

    override fun match(host: String): MatchResult {
        val normalized = normalizeHost(host)
        if (normalized.isEmpty()) return MatchResult(false, null, normalized)

        exact[normalized]?.let { return MatchResult(it.action == RuleAction.BLOCK, it, normalized) }

        var node: Node? = suffixRoot
        var matched: DomainRule? = null
        val labels = normalized.split('.')
        for (i in labels.indices.reversed()) {
            node = node?.children?.get(labels[i]) ?: break
            node?.rule?.let { matched = it }
        }
        if (matched != null) {
            return MatchResult(matched.action == RuleAction.BLOCK, matched, normalized)
        }
        for ((regex, rule) in wildcards) {
            if (regex.matches(normalized)) {
                return MatchResult(rule.action == RuleAction.BLOCK, rule, normalized)
            }
        }
        return MatchResult(false, null, normalized)
    }

    companion object {
        fun normalizeHost(raw: String): String {
            var host = raw.trim().lowercase(Locale.ROOT)
            if (host.startsWith(".")) host = host.substring(1)
            if (host.endsWith(".")) host = host.dropLast(1)
            if (host.isEmpty()) return host
            return try {
                IDN.toASCII(host)
            } catch (_: Exception) {
                host
            }
        }

        fun wildcardToRegex(pattern: String): Regex {
            val sb = StringBuilder("^")
            for (ch in pattern) {
                when (ch) {
                    '*' -> sb.append(".*")
                    '.', '-', '_' -> sb.append('\\').append(ch)
                    else -> if (ch.isLetterOrDigit()) sb.append(ch) else sb.append('\\').append(ch)
                }
            }
            sb.append('$')
            return Regex(sb.toString())
        }
    }
}
