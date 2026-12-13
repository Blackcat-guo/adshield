package com.jingping.adshield.core

import java.util.Locale

/**
 * 按域名特征把一个域名归入业务大类。
 *
 * 与 [AppAttribution] 不同，这里**不要求**应用已安装，只依据域名本身判断，
 * 因此能覆盖大量没有明确归属应用的域名（CDN、广告、统计、内容站点等），
 * 让“按应用类显示”在来源应用未知时也能归组。
 *
 * 判定按“最长命中分词”取类：越具体的域名特征优先级越高，
 * 例如 `googlesyndication.com` 命中更长的广告词，不会被 `google` 的系统类抢走。
 */
enum class DomainClass {
    AD, TRACKER, CDN, VIDEO, READING, GAME, SOCIAL, SHOPPING, TOOL, BROWSER, PAYMENT, SYSTEM, OTHER
}

/**
 * 域名业务分类器：纯函数，无 Android 依赖，便于单元测试。
 */
object DomainClassifier {

    /** 分词 -> 业务大类。键为域名中的子串，命中越长的键越可信。 */
    private val tokens: Map<String, DomainClass> = buildMap {
        // 广告与广告联盟
        put("doubleclick", DomainClass.AD)
        put("googlesyndication", DomainClass.AD)
        put("googleads", DomainClass.AD)
        put("adservice", DomainClass.AD)
        put("adsystem", DomainClass.AD)
        put("admaster", DomainClass.AD)
        put("adsense", DomainClass.AD)
        put("admob", DomainClass.AD)
        put("adcolony", DomainClass.AD)
        put("chartboost", DomainClass.AD)
        put("vungle", DomainClass.AD)
        put("ironsource", DomainClass.AD)
        put("tapjoy", DomainClass.AD)
        put("mopub", DomainClass.AD)
        put("inmobi", DomainClass.AD)
        put("mobads", DomainClass.AD)
        put("applovin", DomainClass.AD)
        put("unityads", DomainClass.AD)
        put("mintegral", DomainClass.AD)
        put("pangle", DomainClass.AD)
        put("pangolin", DomainClass.AD)
        put("snssdk", DomainClass.AD)
        put("csj", DomainClass.AD)
        put("kscdn", DomainClass.AD)
        put("kwaicdn", DomainClass.AD)
        put("gdt.qq.com", DomainClass.AD)
        put("gdt", DomainClass.AD)
        put("alimama", DomainClass.AD)
        put("tanx", DomainClass.AD)
        put("mobclick", DomainClass.AD)
        put("cpro.baidu", DomainClass.AD)
        put("pos.baidu", DomainClass.AD)
        put("eyun", DomainClass.AD)
        put("advert", DomainClass.AD)
        put("adserver", DomainClass.AD)
        put("adx", DomainClass.AD)
        put("cpm", DomainClass.AD)
        put("banner", DomainClass.AD)
        put("splash", DomainClass.AD)
        put("promotion", DomainClass.AD)
        put("market", DomainClass.AD)

        // 统计、归因、崩溃与推送
        put("umeng", DomainClass.TRACKER)
        put("sensorsdata", DomainClass.TRACKER)
        put("talkingdata", DomainClass.TRACKER)
        put("bugly", DomainClass.TRACKER)
        put("googletagmanager", DomainClass.TRACKER)
        put("google-analytics", DomainClass.TRACKER)
        put("googletag", DomainClass.TRACKER)
        put("flurry", DomainClass.TRACKER)
        put("apkpure", DomainClass.TRACKER)
        put("qimai", DomainClass.TRACKER)
        put("jpush", DomainClass.TRACKER)
        put("getui", DomainClass.TRACKER)
        put("mmstat", DomainClass.TRACKER)
        put("iuu", DomainClass.TRACKER)
        put("yingxiao", DomainClass.TRACKER)
        put("cnzz", DomainClass.TRACKER)
        put("51la", DomainClass.TRACKER)
        put("apsns", DomainClass.TRACKER)
        put("tracker", DomainClass.TRACKER)
        put("track", DomainClass.TRACKER)
        put("analytics", DomainClass.TRACKER)
        put("stats", DomainClass.TRACKER)
        put("monitor", DomainClass.TRACKER)
        put("report", DomainClass.TRACKER)

        // 内容分发与加速
        put("alicdn", DomainClass.CDN)
        put("qbox", DomainClass.CDN)
        put("qiniu", DomainClass.CDN)
        put("bdstatic", DomainClass.CDN)
        put("bdimg", DomainClass.CDN)
        put("gstatic", DomainClass.CDN)
        put("googleusercontent", DomainClass.CDN)
        put("cloudfront", DomainClass.CDN)
        put("akamai", DomainClass.CDN)
        put("cloudflare", DomainClass.CDN)
        put("fastly", DomainClass.CDN)
        put("jsdelivr", DomainClass.CDN)
        put("unpkg", DomainClass.CDN)
        put("bootcdn", DomainClass.CDN)
        put("staticfile", DomainClass.CDN)
        put("bj1", DomainClass.CDN)
        put("cdn", DomainClass.CDN)
        put("cdn20", DomainClass.CDN)
        put("myqcloud", DomainClass.CDN)
        put("aliyuncs", DomainClass.CDN)
        put("bcebos", DomainClass.CDN)
        put("bytedancecdn", DomainClass.CDN)
        put("bytecdn", DomainClass.CDN)
        put("ksyun", DomainClass.CDN)
        put("qcloud", DomainClass.CDN)
        put("daocloud", DomainClass.CDN)

        // 视频与直播
        put("douyin", DomainClass.VIDEO)
        put("amemv", DomainClass.VIDEO)
        put("iqiyi", DomainClass.VIDEO)
        put("youku", DomainClass.VIDEO)
        put("bilibili", DomainClass.VIDEO)
        put("hdslb", DomainClass.VIDEO)
        put("bilivideo", DomainClass.VIDEO)
        put("qqlive", DomainClass.VIDEO)
        put("qqvideo", DomainClass.VIDEO)
        put("mgtv", DomainClass.VIDEO)
        put("sohu", DomainClass.VIDEO)
        put("ifeng", DomainClass.VIDEO)
        put("acfun", DomainClass.VIDEO)
        put("youtube", DomainClass.VIDEO)
        put("youtu", DomainClass.VIDEO)
        put("tiktok", DomainClass.VIDEO)
        put("kwai", DomainClass.VIDEO)
        put("kuaishou", DomainClass.VIDEO)
        put("kuaikan", DomainClass.VIDEO)
        put("hanju", DomainClass.VIDEO)
        put("pptv", DomainClass.VIDEO)
        put("funshion", DomainClass.VIDEO)
        put("letv", DomainClass.VIDEO)
        put("douyu", DomainClass.VIDEO)
        put("huya", DomainClass.VIDEO)

        // 阅读与小说
        put("qidian", DomainClass.READING)
        put("fanqienovel", DomainClass.READING)
        put("fqnovel", DomainClass.READING)
        put("fqbook", DomainClass.READING)
        put("zhihu", DomainClass.READING)
        put("douban", DomainClass.READING)
        put("shuqi", DomainClass.READING)
        put("weread", DomainClass.READING)
        put("idun", DomainClass.READING)
        put("hongxiu", DomainClass.READING)
        put("ciweimai", DomainClass.READING)
        put("biquge", DomainClass.READING)
        put("shuhai", DomainClass.READING)
        put("duokan", DomainClass.READING)
        put("book", DomainClass.READING)
        put("novel", DomainClass.READING)

        // 游戏
        put("taptap", DomainClass.GAME)
        put("mihoyo", DomainClass.GAME)
        put("biligame", DomainClass.GAME)
        put("epicgames", DomainClass.GAME)
        put("roblox", DomainClass.GAME)
        put("miniclip", DomainClass.GAME)
        put("ttgames", DomainClass.GAME)
        put("yxdown", DomainClass.GAME)
        put("yxwu", DomainClass.GAME)
        put("game", DomainClass.GAME)
        put("games", DomainClass.GAME)
        put("4399", DomainClass.GAME)
        put("9game", DomainClass.GAME)

        // 社交与资讯
        put("weibo", DomainClass.SOCIAL)
        put("mmbiz", DomainClass.SOCIAL)
        put("xiaohongshu", DomainClass.SOCIAL)
        put("xhscdn", DomainClass.SOCIAL)
        put("instagram", DomainClass.SOCIAL)
        put("facebook", DomainClass.SOCIAL)
        put("twitter", DomainClass.SOCIAL)
        put("telegram", DomainClass.SOCIAL)
        put("discord", DomainClass.SOCIAL)
        put("linkedin", DomainClass.SOCIAL)
        put("moj", DomainClass.SOCIAL)
        put("wechat", DomainClass.SOCIAL)
        put("weixin", DomainClass.SOCIAL)
        put("qq.com", DomainClass.SOCIAL)
        put("qzone", DomainClass.SOCIAL)
        put("tieba", DomainClass.SOCIAL)
        put("hupu", DomainClass.SOCIAL)
        put("baijiahao", DomainClass.SOCIAL)

        // 购物
        put("taobao", DomainClass.SHOPPING)
        put("tmall", DomainClass.SHOPPING)
        put("alipay", DomainClass.SHOPPING)
        put("jd.com", DomainClass.SHOPPING)
        put("360buyimg", DomainClass.SHOPPING)
        put("pinduoduo", DomainClass.SHOPPING)
        put("yangkeduo", DomainClass.SHOPPING)
        put("suning", DomainClass.SHOPPING)
        put("dangdang", DomainClass.SHOPPING)
        put("vip", DomainClass.SHOPPING)
        put("meituan", DomainClass.SHOPPING)
        put("sankuai", DomainClass.SHOPPING)
        put("dianping", DomainClass.SHOPPING)
        put("eleme", DomainClass.SHOPPING)
        put("amazon", DomainClass.SHOPPING)
        put("ebay", DomainClass.SHOPPING)
        put("1688", DomainClass.SHOPPING)
        put("shop", DomainClass.SHOPPING)
        put("mall", DomainClass.SHOPPING)
        put("store", DomainClass.SHOPPING)

        // 工具与生活
        put("baidu", DomainClass.TOOL)
        put("hao123", DomainClass.TOOL)
        put("qianbao", DomainClass.TOOL)
        put("qihoo", DomainClass.TOOL)
        put("360", DomainClass.TOOL)
        put("sogou", DomainClass.TOOL)
        put("iflytek", DomainClass.TOOL)
        put("ximalaya", DomainClass.TOOL)
        put("kugou", DomainClass.TOOL)
        put("qqmusic", DomainClass.TOOL)
        put("netease", DomainClass.TOOL)
        put("ctrip", DomainClass.TOOL)
        put("qunar", DomainClass.TOOL)
        put("autonavi", DomainClass.TOOL)
        put("amap", DomainClass.TOOL)
        put("baidumap", DomainClass.TOOL)
        put("didi", DomainClass.TOOL)
        put("ddmap", DomainClass.TOOL)
        put("wps", DomainClass.TOOL)
        put("youdao", DomainClass.TOOL)

        // 浏览器
        put("browser", DomainClass.BROWSER)
        put("chrome", DomainClass.BROWSER)
        put("firefox", DomainClass.BROWSER)
        put("edge", DomainClass.BROWSER)
        put("brave", DomainClass.BROWSER)
        put("vivaldi", DomainClass.BROWSER)
        put("yandex", DomainClass.BROWSER)
        put("ucbrowser", DomainClass.BROWSER)
        put("mxbrowser", DomainClass.BROWSER)
        put("qqbrowser", DomainClass.BROWSER)

        // 支付与金融
        put("wechatpay", DomainClass.PAYMENT)
        put("unionpay", DomainClass.PAYMENT)
        put("95516", DomainClass.PAYMENT)
        put("paypal", DomainClass.PAYMENT)
        put("creditcard", DomainClass.PAYMENT)
        put("wallet", DomainClass.PAYMENT)

        // 系统与厂商
        put("miui", DomainClass.SYSTEM)
        put("emui", DomainClass.SYSTEM)
        put("coloros", DomainClass.SYSTEM)
        put("funtouch", DomainClass.SYSTEM)
        put("samsung", DomainClass.SYSTEM)
        put("google", DomainClass.SYSTEM)
        put("gms", DomainClass.SYSTEM)
        put("android", DomainClass.SYSTEM)
        put("harmony", DomainClass.SYSTEM)

        // ===== 1.10 扩充词表：广告联盟与广告 SDK =====
        put("adnxs", DomainClass.AD)
        put("adsrvr", DomainClass.AD)
        put("adform", DomainClass.AD)
        put("adition", DomainClass.AD)
        put("adkernel", DomainClass.AD)
        put("adroll", DomainClass.AD)
        put("adscale", DomainClass.AD)
        put("adskeeper", DomainClass.AD)
        put("adspirit", DomainClass.AD)
        put("adswizz", DomainClass.AD)
        put("adtelligent", DomainClass.AD)
        put("adthrive", DomainClass.AD)
        put("adunit", DomainClass.AD)
        put("adverline", DomainClass.AD)
        put("advertising", DomainClass.AD)
        put("adwords", DomainClass.AD)
        put("appier", DomainClass.AD)
        put("appnext", DomainClass.AD)
        put("bidease", DomainClass.AD)
        put("casalemedia", DomainClass.AD)
        put("clickagy", DomainClass.AD)
        put("criteo", DomainClass.AD)
        put("digitalturbine", DomainClass.AD)
        put("fyber", DomainClass.AD)
        put("gumgum", DomainClass.AD)
        put("inner-active", DomainClass.AD)
        put("juicyads", DomainClass.AD)
        put("liftoff", DomainClass.AD)
        put("loopme", DomainClass.AD)
        put("mgid", DomainClass.AD)
        put("mobfox", DomainClass.AD)
        put("moloco", DomainClass.AD)
        put("nativeads", DomainClass.AD)
        put("openx", DomainClass.AD)
        put("outbrain", DomainClass.AD)
        put("pubmatic", DomainClass.AD)
        put("rubiconproject", DomainClass.AD)
        put("sharethrough", DomainClass.AD)
        put("smaato", DomainClass.AD)
        put("smartadserver", DomainClass.AD)
        put("sonobi", DomainClass.AD)
        put("spotx", DomainClass.AD)
        put("supersonicads", DomainClass.AD)
        put("taboola", DomainClass.AD)
        put("teads", DomainClass.AD)
        put("tremor", DomainClass.AD)
        put("triplelift", DomainClass.AD)
        put("undertone", DomainClass.AD)
        put("vidoomy", DomainClass.AD)
        put("yieldmo", DomainClass.AD)
        put("zemanta", DomainClass.AD)
        put("adview", DomainClass.AD)
        put("allyes", DomainClass.AD)
        put("chanet", DomainClass.AD)
        put("domob", DomainClass.AD)
        put("ipinyou", DomainClass.AD)
        put("mediav", DomainClass.AD)
        put("miaozhen", DomainClass.AD)
        put("adwo", DomainClass.AD)
        put("youmi", DomainClass.AD)
        put("waps", DomainClass.AD)
        put("appcoach", DomainClass.AD)
        put("mobvista", DomainClass.AD)
        put("biddingx", DomainClass.AD)
        put("sunteng", DomainClass.AD)
        put("gridsum", DomainClass.AD)
        put("adchina", DomainClass.AD)
        put("adpumb", DomainClass.AD)
        put("mobgi", DomainClass.AD)
        put("appicad", DomainClass.AD)
        put("adget", DomainClass.AD)
        put("beizi", DomainClass.AD)
        put("cpro", DomainClass.AD)
        put("kuaishouad", DomainClass.AD)
        put("pangle-ads", DomainClass.AD)
        put("pangolin", DomainClass.AD)
        put("pangolin-sdk", DomainClass.AD)

        // ===== 1.10 扩充词表：统计、归因、崩溃与性能 =====
        put("appsflyer", DomainClass.TRACKER)
        put("adjust", DomainClass.TRACKER)
        put("kochava", DomainClass.TRACKER)
        put("singular", DomainClass.TRACKER)
        put("tenjin", DomainClass.TRACKER)
        put("amplitude", DomainClass.TRACKER)
        put("mixpanel", DomainClass.TRACKER)
        put("segment.io", DomainClass.TRACKER)
        put("crashlytics", DomainClass.TRACKER)
        put("bugsnag", DomainClass.TRACKER)
        put("sentry", DomainClass.TRACKER)
        put("newrelic", DomainClass.TRACKER)
        put("datadog", DomainClass.TRACKER)
        put("appdynamics", DomainClass.TRACKER)
        put("thinkingdata", DomainClass.TRACKER)
        put("growingio", DomainClass.TRACKER)
        put("appmetrica", DomainClass.TRACKER)
        put("mobstat", DomainClass.TRACKER)
        put("appsee", DomainClass.TRACKER)
        put("apsalar", DomainClass.TRACKER)
        put("countly", DomainClass.TRACKER)
        put("localytics", DomainClass.TRACKER)
        put("leanplum", DomainClass.TRACKER)
        put("moengage", DomainClass.TRACKER)
        put("clevertap", DomainClass.TRACKER)
        put("swrve", DomainClass.TRACKER)
        put("uxcam", DomainClass.TRACKER)
        put("smartlook", DomainClass.TRACKER)
        put("hotjar", DomainClass.TRACKER)
        put("fullstory", DomainClass.TRACKER)
        put("logrocket", DomainClass.TRACKER)
        put("jiguang", DomainClass.TRACKER)
        put("openinstall", DomainClass.TRACKER)
        put("shumei", DomainClass.TRACKER)
        put("tongdun", DomainClass.TRACKER)
        put("51yes", DomainClass.TRACKER)
        put("tongji", DomainClass.TRACKER)
        put("apptrace", DomainClass.TRACKER)
        put("attribution", DomainClass.TRACKER)
        put("impression", DomainClass.TRACKER)
        put("beacon", DomainClass.TRACKER)

        // ===== 1.10 扩充词表：内容分发与对象存储 =====
        put("gtimg", DomainClass.CDN)
        put("qpic", DomainClass.CDN)
        put("qlogo", DomainClass.CDN)
        put("sinaimg", DomainClass.CDN)
        put("weibocdn", DomainClass.CDN)
        put("douyincdn", DomainClass.CDN)
        put("douyinstatic", DomainClass.CDN)
        put("douyinpic", DomainClass.CDN)
        put("douyinvod", DomainClass.CDN)
        put("kuaishoucdn", DomainClass.CDN)
        put("ibytedtos", DomainClass.CDN)
        put("volccdn", DomainClass.CDN)
        put("volcimagex", DomainClass.CDN)
        put("bytetos", DomainClass.CDN)
        put("hwcdn", DomainClass.CDN)
        put("huaweicloud", DomainClass.CDN)
        put("hicloud", DomainClass.CDN)
        put("dbankcdn", DomainClass.CDN)
        put("126.net", DomainClass.CDN)
        put("127.net", DomainClass.CDN)
        put("taobaocdn", DomainClass.CDN)
        put("tbcdn", DomainClass.CDN)
        put("jdcdn", DomainClass.CDN)
        put("bytedns", DomainClass.CDN)
        put("kspkg", DomainClass.CDN)

        // ===== 1.10 扩充词表：视频与直播 =====
        put("ixigua", DomainClass.VIDEO)
        put("huoshan", DomainClass.VIDEO)
        put("gifshow", DomainClass.VIDEO)
        put("miguvideo", DomainClass.VIDEO)
        put("cntv", DomainClass.VIDEO)
        put("cctv", DomainClass.VIDEO)
        put("wasu", DomainClass.VIDEO)
        // 注意：不收录 "le.com" 这类短后缀，否则会作为子串误命中 example.com 等域名。
        put("vimeo", DomainClass.VIDEO)
        put("dailymotion", DomainClass.VIDEO)
        put("twitch", DomainClass.VIDEO)
        put("netflix", DomainClass.VIDEO)
        put("hulu", DomainClass.VIDEO)
        put("disneyplus", DomainClass.VIDEO)
        put("miaopai", DomainClass.VIDEO)
        put("inke", DomainClass.VIDEO)
        put("huajiao", DomainClass.VIDEO)
        put("yy.com", DomainClass.VIDEO)
        put("bigo", DomainClass.VIDEO)
        put("likee", DomainClass.VIDEO)

        // ===== 1.10 扩充词表：阅读与小说 =====
        put("zongheng", DomainClass.READING)
        put("jjwxc", DomainClass.READING)
        put("qimao", DomainClass.READING)
        put("ireader", DomainClass.READING)
        put("zhangyue", DomainClass.READING)
        put("qqreader", DomainClass.READING)
        put("kindle", DomainClass.READING)
        put("audible", DomainClass.READING)
        put("wattpad", DomainClass.READING)
        put("substack", DomainClass.READING)
        put("jianshu", DomainClass.READING)
        put("youshu", DomainClass.READING)

        // ===== 1.10 扩充词表：游戏 =====
        put("supercell", DomainClass.GAME)
        put("zynga", DomainClass.GAME)
        put("ubisoft", DomainClass.GAME)
        put("activision", DomainClass.GAME)
        put("blizzard", DomainClass.GAME)
        put("qooapp", DomainClass.GAME)
        put("hoyoverse", DomainClass.GAME)
        put("hoyolab", DomainClass.GAME)
        put("garena", DomainClass.GAME)
        put("moonton", DomainClass.GAME)
        put("lilith", DomainClass.GAME)
        put("hypergryph", DomainClass.GAME)

        // ===== 1.10 扩充词表：社交与资讯 =====
        put("reddit", DomainClass.SOCIAL)
        put("quora", DomainClass.SOCIAL)
        put("pinterest", DomainClass.SOCIAL)
        put("snapchat", DomainClass.SOCIAL)
        put("whatsapp", DomainClass.SOCIAL)
        put("kakao", DomainClass.SOCIAL)
        put("viber", DomainClass.SOCIAL)
        put("lofter", DomainClass.SOCIAL)
        put("jike", DomainClass.SOCIAL)
        put("qutoutiao", DomainClass.SOCIAL)
        put("jiemian", DomainClass.SOCIAL)
        put("thepaper", DomainClass.SOCIAL)
        put("yicai", DomainClass.SOCIAL)
        put("sina", DomainClass.SOCIAL)

        // ===== 1.10 扩充词表：购物电商 =====
        put("mogujie", DomainClass.SHOPPING)
        put("meilishuo", DomainClass.SHOPPING)
        put("kaola", DomainClass.SHOPPING)
        put("gome", DomainClass.SHOPPING)
        put("shopee", DomainClass.SHOPPING)
        put("lazada", DomainClass.SHOPPING)
        put("aliexpress", DomainClass.SHOPPING)
        put("temu", DomainClass.SHOPPING)
        put("shein", DomainClass.SHOPPING)
        put("wish", DomainClass.SHOPPING)

        // ===== 1.10 扩充词表：工具、出行与生活 =====
        put("fliggy", DomainClass.TOOL)
        put("tuniu", DomainClass.TOOL)
        put("58.com", DomainClass.TOOL)
        put("ganji", DomainClass.TOOL)
        put("anjuke", DomainClass.TOOL)
        put("lianjia", DomainClass.TOOL)
        put("ke.com", DomainClass.TOOL)
        put("zhaopin", DomainClass.TOOL)
        put("lagou", DomainClass.TOOL)
        put("51job", DomainClass.TOOL)
        put("xueqiu", DomainClass.TOOL)
        put("eastmoney", DomainClass.TOOL)
        put("hexun", DomainClass.TOOL)
        put("10jqka", DomainClass.TOOL)
        put("kuwo", DomainClass.TOOL)
        put("migu", DomainClass.TOOL)
        put("qcc", DomainClass.TOOL)
        put("tianyancha", DomainClass.TOOL)
        put("cnki", DomainClass.TOOL)
        put("wanfang", DomainClass.TOOL)

        // ===== 1.10 扩充词表：浏览器 =====
        put("quark", DomainClass.BROWSER)
        put("ucweb", DomainClass.BROWSER)
        put("alook", DomainClass.BROWSER)
        put("kiwi", DomainClass.BROWSER)

        // ===== 1.10 扩充词表：支付与金融 =====
        put("tenpay", DomainClass.PAYMENT)
        put("yeepay", DomainClass.PAYMENT)
        put("allinpay", DomainClass.PAYMENT)
        put("lakala", DomainClass.PAYMENT)
        put("99bill", DomainClass.PAYMENT)
        put("umpay", DomainClass.PAYMENT)
        put("cmbchina", DomainClass.PAYMENT)
        put("icbc", DomainClass.PAYMENT)
        put("abchina", DomainClass.PAYMENT)
        put("bankcomm", DomainClass.PAYMENT)
        put("spdb", DomainClass.PAYMENT)
        put("cebbank", DomainClass.PAYMENT)
        put("pingan", DomainClass.PAYMENT)
        put("cgbchina", DomainClass.PAYMENT)

        // ===== 1.10 扩充词表：系统与厂商 =====
        put("xiaomi", DomainClass.SYSTEM)
        put("mi.com", DomainClass.SYSTEM)
        put("huawei", DomainClass.SYSTEM)
        put("oppo", DomainClass.SYSTEM)
        put("vivo.com", DomainClass.SYSTEM)
        put("oneplus", DomainClass.SYSTEM)
        put("realme", DomainClass.SYSTEM)
        put("meizu", DomainClass.SYSTEM)
        put("flyme", DomainClass.SYSTEM)
        put("smartisan", DomainClass.SYSTEM)
        put("nubia", DomainClass.SYSTEM)
        put("lenovo", DomainClass.SYSTEM)
        put("motorola", DomainClass.SYSTEM)
    }

    /**
     * 整段（按 . 与 - 切分后完全相等）命中规则，用于覆盖词表装不下的通用形态，
     * 例如 ad.example.com、stat.example.com、cdn.example.com。整段相等比子串更严格，
     * 只在词表没有命中时兜底，避免把 legit 域名误判。
     */
    private val segments: Map<String, DomainClass> = mapOf(
        // 广告
        "ad" to DomainClass.AD, "ads" to DomainClass.AD, "adx" to DomainClass.AD,
        "adserver" to DomainClass.AD, "adserve" to DomainClass.AD, "banner" to DomainClass.AD,
        "splash" to DomainClass.AD, "promo" to DomainClass.AD, "promotion" to DomainClass.AD,
        "cpm" to DomainClass.AD, "cpc" to DomainClass.AD, "dsp" to DomainClass.AD,
        "ssp" to DomainClass.AD, "adview" to DomainClass.AD,
        // 统计与归因
        "stat" to DomainClass.TRACKER, "stats" to DomainClass.TRACKER,
        "track" to DomainClass.TRACKER, "tracker" to DomainClass.TRACKER,
        "tracking" to DomainClass.TRACKER, "analytics" to DomainClass.TRACKER,
        "click" to DomainClass.TRACKER, "log" to DomainClass.TRACKER,
        "logs" to DomainClass.TRACKER, "report" to DomainClass.TRACKER,
        "monitor" to DomainClass.TRACKER, "metrics" to DomainClass.TRACKER,
        // 内容分发
        "cdn" to DomainClass.CDN, "static" to DomainClass.CDN, "img" to DomainClass.CDN,
        "images" to DomainClass.CDN, "image" to DomainClass.CDN, "pic" to DomainClass.CDN,
        "pics" to DomainClass.CDN, "res" to DomainClass.CDN, "resource" to DomainClass.CDN,
        "assets" to DomainClass.CDN, "asset" to DomainClass.CDN, "files" to DomainClass.CDN,
        "download" to DomainClass.CDN, "upload" to DomainClass.CDN, "oss" to DomainClass.CDN,
        // 视频
        "video" to DomainClass.VIDEO, "vod" to DomainClass.VIDEO, "live" to DomainClass.VIDEO,
        "stream" to DomainClass.VIDEO, "hls" to DomainClass.VIDEO,
        // 阅读
        "novel" to DomainClass.READING, "book" to DomainClass.READING,
        "books" to DomainClass.READING, "read" to DomainClass.READING,
        "reader" to DomainClass.READING,
        // 游戏
        "game" to DomainClass.GAME, "games" to DomainClass.GAME,
        // 购物
        "shop" to DomainClass.SHOPPING, "mall" to DomainClass.SHOPPING,
        "store" to DomainClass.SHOPPING, "cart" to DomainClass.SHOPPING,
        // 社交
        "social" to DomainClass.SOCIAL, "feed" to DomainClass.SOCIAL,
        "community" to DomainClass.SOCIAL, "forum" to DomainClass.SOCIAL,
        // 支付
        "pay" to DomainClass.PAYMENT, "payment" to DomainClass.PAYMENT,
        "wallet" to DomainClass.PAYMENT, "checkout" to DomainClass.PAYMENT
    )

    /** 归一化域名：去空白、去尾部点、转小写。 */
    fun normalize(host: String): String = host.trim().trimEnd('.').lowercase(Locale.ROOT)

    /** 域名分类结果缓存：同一域名在流量里会反复出现，避免每次重扫全量词表。 */
    private val classifyCache = java.util.concurrent.ConcurrentHashMap<String, DomainClass>()

    /** 分类缓存上限，超出时整体清空，避免长期运行后缓存无界增长。 */
    private const val CLASSIFY_CACHE_MAX = 4000

    /** 清空分类缓存（词表变更或测试需要时调用）。 */
    fun clearClassifyCache() = classifyCache.clear()

    /** 当前分类缓存条目数，供设置页展示加速效果。 */
    val cacheSize: Int get() = classifyCache.size

    /**
     * 对域名做业务分类。没有命中任何特征时返回 [DomainClass.OTHER]。
     * 采用“最长命中分词”优先：具体特征覆盖通用特征，减少误归类。
     * 结果按归一化域名缓存，同一域名只计算一次。
     */
    fun classify(host: String): DomainClass {
        val normalized = normalize(host)
        if (normalized.isEmpty()) return DomainClass.OTHER
        classifyCache[normalized]?.let { return it }
        val result = classifyLocked(normalized)
        if (classifyCache.size >= CLASSIFY_CACHE_MAX) classifyCache.clear()
        classifyCache[normalized] = result
        return result
    }

    private fun classifyLocked(normalized: String): DomainClass {
        if (normalized.isEmpty()) return DomainClass.OTHER

        // 1. 词表子串命中，最长优先：越具体的品牌特征越可信。
        var best: DomainClass? = null
        var bestLength = 0
        tokens.forEach { (token, domainClass) ->
            if (token.length > bestLength && normalized.contains(token)) {
                bestLength = token.length
                best = domainClass
            }
        }
        if (best != null) return best

        // 2. 整段命中：ad.example.com / stat.example.com / cdn.example.com 这类通用形态。
        normalized.split('.', '-').forEach { part ->
            segments[part]?.let { return it }
        }

        // 3. 结构启发式兜底：兜住词表与整段都没收录、但明显是广告或统计的域名。
        if (AdDomainHeuristics.isLikelyAd(normalized)) return DomainClass.AD

        return DomainClass.OTHER
    }

    /** 分类的中文显示名，与 [DomainClass] 一一对应。 */
    fun label(domainClass: DomainClass): String = when (domainClass) {
        DomainClass.AD -> "广告"
        DomainClass.TRACKER -> "统计/归因"
        DomainClass.CDN -> "CDN/加速"
        DomainClass.VIDEO -> "视频"
        DomainClass.READING -> "阅读"
        DomainClass.GAME -> "游戏"
        DomainClass.SOCIAL -> "社交/资讯"
        DomainClass.SHOPPING -> "购物"
        DomainClass.TOOL -> "工具"
        DomainClass.BROWSER -> "浏览器"
        DomainClass.PAYMENT -> "支付/金融"
        DomainClass.SYSTEM -> "系统"
        DomainClass.OTHER -> "其他"
    }

    /** 参与分类的域名特征数量，供诊断与文档说明覆盖规模。 */
    val tokenCount: Int get() = tokens.size

    /** 参与分类的整段规则数量，与 [tokenCount] 一起构成覆盖规模。 */
    val segmentCount: Int get() = segments.size
}
