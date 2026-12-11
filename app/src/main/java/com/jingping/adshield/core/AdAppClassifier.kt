package com.jingping.adshield.core

/** 判断一个已安装应用是否适合加入广告过滤。纯 Kotlin，便于单元测试。 */
enum class AppCategory {
    READING,
    VIDEO,
    GAME,
    TOOL,
    SHOPPING,
    SOCIAL,
    BROWSER,
    PAYMENT,
    INPUT,
    SYSTEM,
    UNKNOWN
}

/** PackageManager 能提供的、与“是否值得过滤”相关的信号。 */
data class AppSignal(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    val hasLaunchIntent: Boolean,
    val hasInternet: Boolean
)

data class AppSuggestion(
    val packageName: String,
    val label: String,
    val category: AppCategory,
    val recommended: Boolean,
    val reason: String
)

/**
 * 广告应用分类器。
 *
 * 只根据本地可见的信号判断，不联网、不上传应用列表。
 * 默认推荐阅读、视频、游戏、工具和购物类应用；支付、银行、浏览器、
 * 输入法、系统应用一律不推荐，避免影响支付安全与正常上网。
 */
object AdAppClassifier {

    private val paymentPackages = setOf(
        "com.eg.android.AlipayGphone",
        "com.tencent.mm",
        "com.unionpay",
        "com.icbc",
        "com.chinamworld.main",
        "com.ccb.longjiLife",
        "com.bankcomm.Bankcomm",
        "com.cmbchina.ccd.pluto.cmbActivity",
        "com.pingan.paces.ccms",
        "com.antfortune.wealth"
    )

    private val browserPackages = setOf(
        "com.android.chrome",
        "com.android.browser",
        "com.tencent.mtt",
        "com.UCMobile",
        "com.huawei.browser",
        "com.miui.browser",
        "com.opera.browser",
        "com.microsoft.emmx",
        "org.mozilla.firefox",
        "com.baidu.searchbox"
    )

    private val inputPackages = setOf(
        "com.sohu.inputmethod.sogou",
        "com.baidu.input",
        "com.iflytek.inputmethod",
        "com.google.android.inputmethod.latin",
        "com.tencent.qqpinyin",
        "com.netease.nim.input"
    )

    private val readingPackages = setOf(
        "com.dragon.read",
        "com.qidian.QDReader",
        "com.tencent.weread",
        "com.dz.reader",
        "com.km.comics",
        "com.kuaikan.comic",
        "com.manhua.tencent"
    )

    private val videoPackages = setOf(
        "com.ss.android.ugc.aweme",
        "com.smile.gifmaker",
        "tv.danmaku.bili",
        "com.youku.phone",
        "com.qiyi.video",
        "com.tencent.qqlive",
        "com.mgtv",
        "com.hunantv.imgo.activity",
        "com.ss.android.article.news"
    )

    private val gamePackages = setOf(
        "com.tencent.tmgp.sgame",
        "com.tencent.tmgp.pubgmhd",
        "com.miHoYo.Yuanshen",
        "com.netease.my"
    )

    private val shoppingPackages = setOf(
        "com.taobao.taobao",
        "com.jingdong.app.mall",
        "com.xunmeng.pinduoduo",
        "com.xingin.xhs",
        "com.taobao.idlefish"
    )

    private val socialPackages = setOf(
        "com.sina.weibo",
        "com.zhihu.android",
        "com.baidu.tieba",
        "com.tencent.mobileqq",
        "com.tencent.wework"
    )

    private val paymentKeywords = listOf("银行", "支付", "钱包", "证券", "保险", "信用卡", "贷款", "金融", "理财")
    private val browserKeywords = listOf("浏览器", "browser")
    private val inputKeywords = listOf("输入法", "键盘")
    private val systemKeywords = listOf("设置", "桌面", "启动器", "电话", "短信", "相机")
    private val readingKeywords = listOf("小说", "阅读", "看书", "漫画", "听书", "书城", "书院")
    private val videoKeywords = listOf("视频", "影视", "短视频", "直播", "电影", "剧场", "影院")
    private val gameKeywords = listOf("游戏", "棋牌", "传奇", "王者", "和平精英", "消消乐")
    private val toolKeywords = listOf("工具", "清理", "天气", "日历", "文件", "扫描", "翻译", "笔记", "词典", "助手")
    private val shoppingKeywords = listOf("购物", "商城", "优惠", "特卖", "团购", "好物")
    private val socialKeywords = listOf("社区", "资讯", "新闻", "头条", "微博", "贴吧", "交友", "直播")

    fun classify(apps: List<AppSignal>): List<AppSuggestion> =
        apps.map { classifyOne(it) }
            .sortedWith(
                compareByDescending<AppSuggestion> { it.recommended }
                    .thenBy { categoryRank(it.category) }
                    .thenBy { it.label }
            )

    fun classifyOne(app: AppSignal): AppSuggestion {
        val pkg = app.packageName
        val label = app.label.ifBlank { pkg }

        if (pkg == "com.jingping.adshield") {
            return AppSuggestion(pkg, label, AppCategory.SYSTEM, false, "本应用")
        }
        if (app.isSystem) {
            return AppSuggestion(pkg, label, AppCategory.SYSTEM, false, "系统应用，默认不选")
        }
        if (!app.hasLaunchIntent) {
            return AppSuggestion(pkg, label, AppCategory.SYSTEM, false, "没有可打开的界面")
        }
        if (pkg in paymentPackages || containsAny(label, paymentKeywords)) {
            return AppSuggestion(pkg, label, AppCategory.PAYMENT, false, "涉及支付/金融，默认不选")
        }
        if (pkg in inputPackages || containsAny(label, inputKeywords)) {
            return AppSuggestion(pkg, label, AppCategory.INPUT, false, "输入法，默认不选")
        }
        if (pkg in browserPackages || containsAny(label, browserKeywords)) {
            return AppSuggestion(pkg, label, AppCategory.BROWSER, false, "浏览器，默认不选")
        }
        if (containsAny(label, systemKeywords)) {
            return AppSuggestion(pkg, label, AppCategory.SYSTEM, false, "系统工具，默认不选")
        }
        if (!app.hasInternet) {
            return AppSuggestion(pkg, label, AppCategory.UNKNOWN, false, "不联网，无需过滤")
        }

        val category = when {
            pkg in readingPackages || containsAny(label, readingKeywords) -> AppCategory.READING
            pkg in videoPackages || containsAny(label, videoKeywords) -> AppCategory.VIDEO
            pkg in gamePackages || containsAny(label, gameKeywords) -> AppCategory.GAME
            pkg in shoppingPackages || containsAny(label, shoppingKeywords) -> AppCategory.SHOPPING
            pkg in socialPackages || containsAny(label, socialKeywords) -> AppCategory.SOCIAL
            containsAny(label, toolKeywords) -> AppCategory.TOOL
            else -> AppCategory.UNKNOWN
        }
        return when (category) {
            AppCategory.READING -> AppSuggestion(pkg, label, category, true, "阅读类，常见开屏/插页广告")
            AppCategory.VIDEO -> AppSuggestion(pkg, label, category, true, "视频类，常见贴片/开屏广告")
            AppCategory.GAME -> AppSuggestion(pkg, label, category, true, "游戏类，常见激励视频广告")
            AppCategory.SHOPPING -> AppSuggestion(pkg, label, category, true, "购物类，常见信息流广告")
            AppCategory.SOCIAL -> AppSuggestion(pkg, label, category, true, "社区/资讯类，常见信息流广告")
            AppCategory.TOOL -> AppSuggestion(pkg, label, category, true, "工具类，常见 banner/开屏广告")
            else -> AppSuggestion(pkg, label, category, false, "未识别为常见广告应用，可手动勾选")
        }
    }

    private fun containsAny(text: String, keywords: List<String>): Boolean =
        keywords.any { text.contains(it, ignoreCase = true) }

    private fun categoryRank(category: AppCategory): Int = when (category) {
        AppCategory.READING -> 0
        AppCategory.VIDEO -> 1
        AppCategory.GAME -> 2
        AppCategory.TOOL -> 3
        AppCategory.SHOPPING -> 4
        AppCategory.SOCIAL -> 5
        AppCategory.UNKNOWN -> 6
        AppCategory.BROWSER -> 7
        AppCategory.PAYMENT -> 8
        AppCategory.INPUT -> 9
        AppCategory.SYSTEM -> 10
    }
}
