package com.jingping.adshield.core

/**
 * 轻量广告域名启发式：只用于「长按识别」浮层的排序与标记，不参与实际拦截决策。
 * 命中强特征（穿山甲、广点通、Google Ads 等）时排前面，避免把正文/图片域名误标。
 */
object AdDomainHeuristics {

    private val strongTokens = listOf(
        "pangolin", "pangle", "snssdk", "toutiao", "gdt.qq.com", "doubleclick",
        "googlesyndication", "googleads", "umeng", "applovin", "unityads",
        "mintegral", "mobads", "adcolony", "chartboost", "vungle", "ironsource",
        "tapjoy", "mopub", "inmobi", "admaster", "adservice", "adsystem",
        "cpro.baidu", "pos.baidu", "tanx.com", "alimama"
    )

    private val weakTokens = listOf(
        "advert", "adserver", "adx", "dsp", "cpm", "banner", "splash",
        "promotion", "market", "track", "analytics"
    )

    fun score(host: String): Int {
        val value = host.trim().lowercase()
        if (value.isEmpty()) return 0
        var score = 0
        strongTokens.forEach { token -> if (value.contains(token)) score += 3 }
        weakTokens.forEach { token -> if (value.contains(token)) score += 1 }
        value.split('.').forEach { segment ->
            if (segment == "ad" || segment == "ads" || segment.startsWith("ad-") || segment.startsWith("ads-")) {
                score += 2
            }
        }
        return score
    }

    fun isLikelyAd(host: String): Boolean = score(host) > 0
}
