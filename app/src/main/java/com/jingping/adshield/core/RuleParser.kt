package com.jingping.adshield.core

/**
 * 支持格式：
 *  - hosts: 0.0.0.0 example.com / 127.0.0.1 example.com
 *  - AdBlock: ||example.com^ 、 @@||example.com^ （白名单）
 *  - 纯域名: example.com
 *  - 通配符: *.example.com
 *  - 注释: # 或 ! 开头
 */
object RuleParser {

    fun parse(text: String, groupId: String, defaultAction: RuleAction = RuleAction.BLOCK): List<DomainRule> {
        val result = ArrayList<DomainRule>()
        val seen = HashSet<String>()
        text.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("!")) return@forEach

            var action = defaultAction
            var body = line

            if (body.startsWith("@@")) {
                action = RuleAction.ALLOW
                body = body.removePrefix("@@")
            }
            body = body.substringBefore("##").substringBefore("#").trim()
            if (body.isEmpty()) return@forEach

            val rule = when {
                body.startsWith("||") -> {
                    val domain = body.removePrefix("||").substringBefore("^").substringBefore("$")
                    build(domain, PatternKind.SUFFIX, action, groupId) ?: return@forEach
                }
                body.startsWith("|") || body.startsWith("http://") || body.startsWith("https://") -> {
                    val domain = body.removePrefix("|").removePrefix("http://").removePrefix("https://")
                        .substringBefore("/").substringBefore("^").substringBefore("$")
                    build(domain, PatternKind.SUFFIX, action, groupId) ?: return@forEach
                }
                body.startsWith("0.0.0.0 ") || body.startsWith("127.0.0.1 ") || body.startsWith(":: ") -> {
                    val parts = body.split(Regex("\\s+"))
                    if (parts.size < 2) return@forEach
                    build(parts[1], PatternKind.SUFFIX, action, groupId) ?: return@forEach
                }
                else -> {
                    val domain = body.substringBefore(" ").trim()
                    val kind = if (domain.contains('*')) PatternKind.WILDCARD else PatternKind.SUFFIX
                    build(domain, kind, action, groupId) ?: return@forEach
                }
            }
            val key = rule.action.name + "|" + rule.kind.name + "|" + rule.pattern
            if (seen.add(key)) result.add(rule)
        }
        return result
    }

    private fun build(domain: String, kind: PatternKind, action: RuleAction, groupId: String): DomainRule? {
        val normalized = RuleMatcher.normalizeHost(domain)
        if (normalized.isEmpty()) return null
        if (normalized.length > 253) return null
        if (!normalized.contains('*') && !normalized.contains('.')) {
            // 允许 localhost 之类，但拒绝明显无效的行
            if (normalized != "localhost") return null
        }
        return DomainRule(pattern = normalized, kind = kind, action = action, groupId = groupId)
    }
}
