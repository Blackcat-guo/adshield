package com.jingping.adshield.core

/**
 * 番茄小说「听书收益保护」。
 *
 * 只在本机做两件事：
 * 1. 把番茄业务与内容接口放在 ALLOW 最高优先级，避免订阅/自定义规则误伤听书时长、
 *    播放进度、金币任务等业务请求；
 * 2. 告诉无障碍跳过器：当前界面明显是「看视频得金币 / 解锁听书时长」时不要自动点，
 *    以免把用户主动触发的激励流程关掉，导致奖励或时长不到账。
 *
 * 这里不伪造、不修改番茄请求，也不绕过广告；只是不切断业务链路。
 */
object ListeningRewardGuard {

    const val TARGET_PACKAGE = "com.dragon.read"

    /** 自检与文档使用的关键域名（应始终为放行）。 */
    val criticalHosts: List<String> = listOf(
        "fanqienovel.com",
        "api.fanqienovel.com",
        "novel.snssdk.com"
    )

    private val protectedSuffixes = listOf(
        "fanqienovel.com",
        "fqnovel.com"
    )

    private val protectedExact = listOf(
        "novel.snssdk.com"
    )

    /**
     * 页面出现这些文案时，说明用户正在主动看广告换金币/听书时长或领取奖励。
     * 只做保守匹配，不把普通的「听书」「金币」标签当成激励流程。
     */
    private val rewardPatterns = listOf(
        Regex("看(?:视频|广告|完).{0,8}(?:得|领|赚|拿|获得|赚取).{0,6}(?:金币|收益|奖励|时长|免广告)", RegexOption.IGNORE_CASE),
        Regex("(?:观看|看完).{0,6}视频.{0,8}(?:得|领|赚|获得|解锁|免)", RegexOption.IGNORE_CASE),
        Regex("(?:听书|畅听|收听).{0,6}(?:赚|得|领).{0,6}(?:金币|收益|奖励)", RegexOption.IGNORE_CASE),
        Regex("(?:金币|收益|奖励).{0,4}(?:到账|到帐|领取|翻倍)", RegexOption.IGNORE_CASE),
        Regex("(?:解锁|领取|获得).{0,6}(?:听书时长|畅听时长|免费时长|免广告)", RegexOption.IGNORE_CASE),
        Regex("看广告.{0,4}(?:免广告|解锁|继续听|畅听)", RegexOption.IGNORE_CASE)
    )

    /** 生成放入规则引擎的 ALLOW 组；ALLOW 优先于所有 BLOCK。 */
    fun protectionRules(): List<DomainRule> {
        val rules = ArrayList<DomainRule>(protectedSuffixes.size + protectedExact.size)
        protectedSuffixes.forEach { host ->
            rules.add(
                DomainRule(
                    pattern = host,
                    kind = PatternKind.SUFFIX,
                    action = RuleAction.ALLOW,
                    groupId = "listen_reward",
                    note = "番茄听书收益保护"
                )
            )
        }
        protectedExact.forEach { host ->
            rules.add(
                DomainRule(
                    pattern = host,
                    kind = PatternKind.EXACT,
                    action = RuleAction.ALLOW,
                    groupId = "listen_reward",
                    note = "番茄阅读/听书接口"
                )
            )
        }
        return rules
    }

    fun protectionGroup(): RuleGroup = RuleGroup(
        id = "listen_reward",
        name = "听书收益保护",
        description = "放行番茄业务、听书与收益接口，避免时长/金币上报被误拦",
        category = "allow",
        defaultEnabled = true,
        rules = protectionRules()
    )

    fun isProtectedHost(host: String): Boolean {
        val normalized = host.trim().trimEnd('.').lowercase()
        if (normalized.isEmpty()) return false
        if (protectedExact.any { normalized == it }) return true
        return protectedSuffixes.any { normalized == it || normalized.endsWith("." + it) }
    }

    /** 当前页面是否像用户主动触发的激励/收益流程。 */
    fun isRewardFlow(nodes: List<UiNodeSnapshot>): Boolean {
        if (nodes.isEmpty()) return false
        for (node in nodes) {
            for (raw in listOfNotNull(node.text, node.contentDescription)) {
                val text = raw.trim()
                if (text.isEmpty() || text.length > 48) continue
                if (rewardPatterns.any { it.containsMatchIn(text) }) return true
            }
        }
        return false
    }
}
