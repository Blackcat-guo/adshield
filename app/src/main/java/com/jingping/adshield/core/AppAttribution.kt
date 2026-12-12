package com.jingping.adshield.core

import java.util.Locale

/** 一个已安装应用的轻量描述：只保留判定所需的包名与显示名。 */
data class AppEntry(
    val packageName: String,
    val label: String
)

/**
 * 域名来源应用的判定结果。
 *
 * - [AppOrigin.SCOPE]：由 VPN 授权范围唯一确定，基本可视为精确；
 * - [AppOrigin.SHARED]：多个应用共用同一 VPN 范围，只能确定到“其中某一个”；
 * - [AppOrigin.DOMAIN]：由域名与包名/常见域名特征推断，仅供参考。
 */
enum class AppOrigin { SCOPE, SHARED, DOMAIN }

data class AppRef(
    val packageName: String?,
    val label: String,
    val origin: AppOrigin
)

/**
 * 把域名映射到发起请求的应用。
 *
 * VPN 层拿不到发起方 UID（DNS 请求由系统解析器代发），因此这里用两条可得信息推断：
 * 1. 授权范围：只勾选了一个应用时，经过 VPN 的流量必然来自它；
 * 2. 域名特征：包名分段与常见域名前缀。
 *
 * 推断结果一律标记为“推定”，界面上不把它当作精确事实展示。
 */
object AppAttribution {

    const val UNKNOWN_LABEL = "未知应用"

    /** 低于该分数宁可不猜。 */
    const val MIN_SCORE = 60

    /** 包名里过于通用的分段，参与匹配只会产生误判。 */
    private val genericTokens = setOf(
        "com", "cn", "org", "net", "android", "google", "gms", "app", "apps", "application",
        "mobile", "client", "main", "plus", "pro", "lite", "free", "demo", "sample", "test",
        "sdk", "http", "https", "www", "service", "services", "system", "data", "cloud",
        "api", "static", "cdn", "img", "image", "pic", "video", "audio", "music", "media",
        "read", "book", "news", "shop", "mall", "store", "game", "games", "phone", "camera",
        "photo", "gallery", "file", "files", "download", "update", "weather", "clock",
        "calendar", "contact", "message", "sms", "mail", "email", "map", "maps", "note",
        "notes", "health", "wallet", "bank", "travel", "hotel", "food", "home", "work",
        "office", "study", "learn", "player", "browser", "search", "share", "live", "ads",
        "ad", "res", "asset", "assets", "web", "dev", "inc", "ltd", "co", "me", "tv", "fm",
        "io", "hd", "premium", "version", "activity", "base", "core", "utils", "a", "b"
    )

    /**
     * 常见应用与业务域名前缀。命中前提是该应用确实已安装，
     * 因此不会把 qq.com 之类判给一个没装 QQ 的手机。
     */
    private val curatedTokens: List<Pair<String, String>> = listOf(
        "fanqienovel" to "com.dragon.read",
        "fqnovel" to "com.dragon.read",
        "fqbook" to "com.dragon.read",
        "xhscdn" to "com.xingin.xhs",
        "xiaohongshu" to "com.xingin.xhs",
        "douyin" to "com.ss.android.ugc.aweme",
        "aweme" to "com.ss.android.ugc.aweme",
        "amemv" to "com.ss.android.ugc.aweme",
        "kuaishou" to "com.smile.gifmaker",
        "gifshow" to "com.smile.gifmaker",
        "bilibili" to "tv.danmaku.bili",
        "hdslb" to "tv.danmaku.bili",
        "taobao" to "com.taobao.taobao",
        "tbcdn" to "com.taobao.taobao",
        "tmall" to "com.tmall.wireless",
        "alipayobjects" to "com.eg.android.AlipayGphone",
        "360buyimg" to "com.jingdong.app.mall",
        "pinduoduo" to "com.xunmeng.pinduoduo",
        "yangkeduo" to "com.xunmeng.pinduoduo",
        "zhimg" to "com.zhihu.android",
        "douban" to "com.douban.frodo",
        "iqiyi" to "com.qiyi.video",
        "youku" to "com.youku.phone",
        "weibo" to "com.sina.weibo",
        "sinaimg" to "com.sina.weibo",
        "autonavi" to "com.autonavi.minimap",
        "amap" to "com.autonavi.minimap",
        "sankuai" to "com.sankuai.meituan",
        "meituan" to "com.sankuai.meituan",
        "dingtalk" to "com.alibaba.android.rimet",
        "wework" to "com.tencent.wework",
        "weixin" to "com.tencent.mm",
        "mmbiz" to "com.tencent.mm",
        "mobileqq" to "com.tencent.mobileqq",
        "ximalaya" to "com.ximalaya.ting.android",
        "kugou" to "com.kugou.android",
        "sohu" to "com.sohu.newsclient",
        "ifeng" to "com.ifeng.news2",
        "qqlive" to "com.tencent.qqlive",
        "smzdm" to "com.smzdm.client.android",
        "ctrip" to "ctrip.android.view",
        "qidian" to "com.qidian.QDReader"
    )

    fun normalize(host: String): String = host.trim().trimEnd('.').lowercase(Locale.ROOT)

    /** 包名 -> 可参与域名匹配的分段（去掉通用词，按大小写再拆一次）。 */
    fun tokensOf(packageName: String): List<String> {
        val result = LinkedHashSet<String>()
        packageName.split('.', ':', '_', '-').forEach { segment ->
            segment.split(Regex("(?<=[a-z])(?=[A-Z])")).forEach { part ->
                val token = part.lowercase(Locale.ROOT)
                if (token.length >= 3 && token !in genericTokens) result.add(token)
            }
        }
        return result.toList()
    }

    /**
     * 综合 VPN 范围与域名特征给出判定。
     * [scopePackages] 是本次 VPN 放行的应用包名；为空表示全局模式，只能按域名推断。
     */
    fun resolve(host: String, installed: List<AppEntry>, scopePackages: Set<String>): AppRef? {
        val scope = if (scopePackages.isEmpty()) {
            emptyList()
        } else {
            scopePackages.map { pkg ->
                installed.firstOrNull { it.packageName == pkg } ?: AppEntry(pkg, pkg)
            }
        }
        if (scope.size == 1) {
            val only = scope[0]
            return AppRef(only.packageName, only.label, AppOrigin.SCOPE)
        }
        if (scope.size > 1) {
            // 多个应用共用同一 VPN 范围时，再尝试用域名在其中缩小范围。
            guess(host, scope)?.let { return it }
            return AppRef(null, scope.size.toString() + " 个应用", AppOrigin.SHARED)
        }
        return guess(host, installed)
    }

    /** 只按域名特征推断；拿不准时返回 null，界面上显示“未知应用”。 */
    fun guess(host: String, installed: List<AppEntry>): AppRef? {
        val normalized = normalize(host)
        if (normalized.isEmpty() || installed.isEmpty()) return null
        val byPackage = installed.associateBy { it.packageName }

        var best: AppRef? = null
        var bestScore = 0

        curatedTokens.forEach { (token, packageName) ->
            if (!normalized.contains(token)) return@forEach
            val app = byPackage[packageName] ?: return@forEach
            val score = 200 + token.length
            if (score > bestScore) {
                bestScore = score
                best = AppRef(app.packageName, app.label, AppOrigin.DOMAIN)
            }
        }

        installed.forEach { app ->
            tokensOf(app.packageName).forEach { token ->
                val score = scoreToken(normalized, token)
                if (score > bestScore) {
                    bestScore = score
                    best = AppRef(app.packageName, app.label, AppOrigin.DOMAIN)
                }
            }
        }
        return if (bestScore >= MIN_SCORE) best else null
    }

    /** 域名标签与包名分段的对齐程度：整段相同 > 前缀/后缀命中。 */
    private fun scoreToken(host: String, token: String): Int {
        if (token.length < 3) return 0
        var best = 0
        host.split('.').forEach { label ->
            val value = when {
                label == token -> 90 + token.length
                label.startsWith(token) || label.endsWith(token) -> 60 + token.length
                else -> 0
            }
            if (value > best) best = value
        }
        return best
    }
}
