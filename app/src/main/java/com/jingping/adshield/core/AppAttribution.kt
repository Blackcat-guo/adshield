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
        // 阅读 / 网文
        "fanqienovel" to "com.dragon.read",
        "fqnovel" to "com.dragon.read",
        "fqbook" to "com.dragon.read",
        "fanqie" to "com.dragon.read",
        "fanqievideo" to "com.fanqie.video",
        "qidian" to "com.qidian.QDReader",
        "qqreader" to "com.tencent.qqreader",
        "weread" to "com.tencent.weread",
        "ciweimao" to "com.ciweimao.app",
        "baiduwenku" to "com.baidu.wenku",
        "jianshu" to "com.jianshu.app",
        // 视频 / 短视频
        "bilibili" to "tv.danmaku.bili",
        "hdslb" to "tv.danmaku.bili",
        "acfun" to "com.acfun.mobile",
        "iqiyi" to "com.qiyi.video",
        "youku" to "com.youku.phone",
        "haokan" to "com.baidu.haokan",
        "ixigua" to "com.ixigua.video",
        "mgtv" to "com.mgtv.video",
        "qqlive" to "com.tencent.qqlive",
        "douyin" to "com.ss.android.ugc.aweme",
        "aweme" to "com.ss.android.ugc.aweme",
        "amemv" to "com.ss.android.ugc.aweme",
        "kuaishou" to "com.smile.gifmaker",
        "gifshow" to "com.smile.gifmaker",
        // 社交 / 社区 / 资讯
        "weibo" to "com.sina.weibo",
        "sinaimg" to "com.sina.weibo",
        "weixin" to "com.tencent.mm",
        "mmbiz" to "com.tencent.mm",
        "mobileqq" to "com.tencent.mobileqq",
        "dingtalk" to "com.alibaba.android.rimet",
        "wework" to "com.tencent.wework",
        "telegram" to "org.telegram.messenger",
        "twimg" to "com.twitter.android",
        "twitter" to "com.twitter.android",
        "facebook" to "com.facebook.katana",
        "instagram" to "com.instagram.android",
        "snapchat" to "com.snapchat.android",
        "linkedin" to "com.linkedin.android",
        "xiaohongshu" to "com.xingin.xhs",
        "xhscdn" to "com.xingin.xhs",
        "toutiao" to "com.ss.android.news",
        "baijiahao" to "com.baidu.baijiahao",
        "sohu" to "com.sohu.newsclient",
        "ifeng" to "com.ifeng.news2",
        "thepaper" to "com.thepaper.android",
        // 音乐 / 音频
        "kugou" to "com.kugou.android",
        "ximalaya" to "com.ximalaya.ting.android",
        "qqmusic" to "com.tencent.qqmusic",
        "xiami" to "com.xiami.android",
        "kuwo" to "com.kuwo.player",
        // 购物 / 电商
        "taobao" to "com.taobao.taobao",
        "tbcdn" to "com.taobao.taobao",
        "tmall" to "com.tmall.wireless",
        "pinduoduo" to "com.xunmeng.pinduoduo",
        "yangkeduo" to "com.xunmeng.pinduoduo",
        "360buyimg" to "com.jingdong.app.mall",
        "jdcdn" to "com.jingdong.app.mall",
        "suning" to "com.suning.phone",
        "amazon" to "com.amazon.mShop",
        "dianping" to "com.dianping.android",
        "alipay" to "com.eg.android.AlipayGphone",
        "alipayobjects" to "com.eg.android.AlipayGphone",
        // 生活 / 出行 / 餐饮
        "meituan" to "com.sankuai.meituan",
        "sankuai" to "com.sankuai.meituan",
        "eleme" to "com.eleme.android",
        "ctrip" to "ctrip.android.view",
        "autonavi" to "com.autonavi.minimap",
        "amap" to "com.autonavi.minimap",
        // 游戏 / 应用商店
        "taptap" to "com.taptap.app",
        "mihoyo" to "com.mihoyo.hkrpg",
        "qqgame" to "com.tencent.qqgame",
        "yingyongbao" to "com.tencent.app",
        // 浏览器 / 工具
        "quark" to "com.quark.browser",
        "ucbrowser" to "com.uc.browser",
        "ucweb" to "com.uc.browser",
        "qbrowser" to "com.tencent.browser",
        "baidubrowser" to "com.baidu.browser",
        "cleanmaster" to "com.cleanmaster.mcm",
        "esfile" to "com.estrongs.android.pop",
        // 输入法
        "sogou" to "com.sogou.inputer",
        "sogouinput" to "com.sogou.inputer",
        "baiduinput" to "com.baidu.input",
        "baiduime" to "com.baidu.input",
        "qqinput" to "com.tencent.qqinput",
        // 阅读 / 网文（补充）
        "zhangyue" to "com.zhangyue.android.reading",
        "ireader" to "com.ireader.reader",
        "qimao" to "com.qimao.novel",
        "zongheng" to "com.zongheng.novel",
        "hongxiu" to "com.hongxiu.novel",
        "17k" to "com.17k.reader",
        "douban" to "com.douban.fr",
        "doubanread" to "com.douban.fr",
        "zhihu" to "com.zhihu.android",
        "zhihudaily" to "com.zhihu.android",
        // 视频 / 短视频（补充）
        "pptv" to "com.pptv.video",
        "letv" to "com.letv.android.client",
        "funshion" to "com.funshion.video.android",
        "huoshan" to "com.huoshan.video",
        "huoshancdn" to "com.huoshan.video",
        "xigua" to "com.ixigua.video",
        "bili" to "tv.danmaku.bili",
        "bilivideo" to "tv.danmaku.bili",
        "huya" to "com.huya.android",
        "douyu" to "com.douyu.tv",
        "tiktok" to "com.ss.android.ugc.aweme",
        "douyincdn" to "com.ss.android.ugc.aweme",
        "douyinstatic" to "com.ss.android.ugc.aweme",
        "youtube" to "com.google.android.youtube",
        "youtu" to "com.google.android.youtube",
        "netflix" to "com.netflix.mediaclient",
        "twitch" to "tv.twitch.android.app",
        // 音乐 / 音频（补充）
        "netease" to "com.netease.cloudmusic",
        "neteasemusic" to "com.netease.cloudmusic",
        "fivesing" to "com.kugou.android",
        "ximalayafm" to "com.ximalaya.ting.android",
        "dewu" to "com.shizhuan.app",
        "kuwomusic" to "com.kuwo.player",
        // 社交 / 社区（补充）
        "tieba" to "com.baidu.tieba",
        "baidutieba" to "com.baidu.tieba",
        "lofter" to "com.lofter.android",
        "soul" to "com.soulapp",
        "feishu" to "com.larkoffice.feishu",
        "lark" to "com.larkoffice.feishu",
        "wechat" to "com.tencent.mm",
        "discord" to "com.discord",
        "line" to "jp.naver.line.android",
        "naver" to "jp.naver.line.android",
        "vkontakte" to "com.vk.android",
        "vk" to "com.vk.android",
        "zhihuzhuanlan" to "com.zhihu.android",
        // 资讯 / 财经（补充）
        "sina" to "com.sina.news",
        "sinanews" to "com.sina.news",
        "36kr" to "com.36kr.news",
        "huxiu" to "com.huxiu.android",
        "xueqiu" to "com.xueqiu.android",
        "eastmoney" to "com.eastmoney.android",
        "hexun" to "com.hexun.android",
        "10jqka" to "com.hexun.android",
        "cls" to "com.cls.cn.news",
        "thepaper" to "com.thepaper.android",
        "huajiao" to "com.huajiao.android",
        // 购物 / 电商（补充）
        "jd" to "com.jingdong.app.mall",
        "jingdong" to "com.jingdong.app.mall",
        "jd.com" to "com.jingdong.app.mall",
        "dangdang" to "com.dangdang.reader",
        "shopee" to "com.shopee.android",
        "lazada" to "com.lazada.android",
        "aliexpress" to "com.alibaba.international",
        "temu" to "com.temu.android",
        "shein" to "com.shein.android",
        "wish" to "com.wish.com",
        "fliggy" to "com.taobao.taobao",
        "youzan" to "com.youzan.android",
        "dewushang" to "com.shizhuan.app",
        // 生活 / 出行 / 餐饮（补充）
        "didi" to "com.sdu.didi.psnger",
        "didicdn" to "com.sdu.didi.psnger",
        "qunar" to "com.ctrip.qunar",
        "tongcheng" to "com.tongcheng.android",
        "baidumap" to "com.baidu.map",
        "baidulbs" to "com.baidu.map",
        "amapnavi" to "com.autonavi.minimap",
        "ganji" to "com.ganji.android.app",
        "anjuke" to "com.anjuke.android.app",
        "lianjia" to "com.lianjia.android",
        "ke" to "com.ke.com",
        "58" to "com.58.com",
        "58com" to "com.58.com",
        "zhaopin" to "com.zhaopin.android",
        "lagou" to "com.lagou.android",
        "51job" to "com.51job.android",
        // 工具 / 网盘 / 浏览器（补充）
        "apkpure" to "com.apkpure.aegon",
        "baidunetdisk" to "com.baidu.netdisk",
        "xunlei" to "com.xunlei.android",
        "xunleicdn" to "com.xunlei.android",
        "thunder" to "com.xunlei.android",
        "alook" to "com.alook.browser",
        "kiwi" to "com.kiwi.browser",
        "viva" to "com.viva.browser",
        "yandex" to "com.yandex.browser",
        "edge" to "com.microsoft.edge",
        "firefox" to "org.mozilla.firefox",
        // 支付 / 金融（补充）
        "tenpay" to "com.tencent.wechat",
        "yeepay" to "com.yeepay.android",
        "allinpay" to "com.allinpay.app",
        "lakala" to "com.lakala.android",
        "umpay" to "com.umpay.android",
        "cmbchina" to "com.cmbchina.ccd.pluto.cmbActivity",
        "icbc" to "com.icbc.android",
        "abchina" to "com.abchina.android",
        "bankcomm" to "com.bankcomm.android",
        "spdb" to "com.spdb.android",
        "cebbank" to "com.cebbank.android",
        "pingan" to "com.pingan.pabank",
        "cgbchina" to "com.cgbchina.android",
        "99bill" to "com.99bill.android",
        // 系统 / 厂商
        "xiaomi" to "com.miui.home",
        "mi.com" to "com.miui.home",
        "huawei" to "com.huawei.android",
        "oppo" to "com.coloros.home",
        "vivo.com" to "com.vivo.android.launcher",
        "oneplus" to "com.coloros.home",
        "realme" to "com.coloros.home",
        "meizu" to "com.meizu.home",
        "flyme" to "com.meizu.home",
        "smartisan" to "com.smartisanos.home",
        "nubia" to "com.nubia.launcher",
        "lenovo" to "com.lenovo.home",
        "motorola" to "com.motorola.launcher3",
        // 游戏 / 应用商店（补充）
        "mihoyos" to "com.mihoyo.hkrpg",
        "hoyoverse" to "com.mihoyo.hkrpg",
        "hoyolab" to "com.mihoyo.hkrpg",
        "qooapp" to "com.qooapp.android",
        "haoyou" to "com.haoyou.android",
        "4399" to "com.m4399.game",
        "googleplay" to "com.android.vending",
        "appstore" to "com.apple.appstore"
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
