package com.jingping.adshield.core

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 域名业务分类器的单元测试：最长命中优先、边界与显示名。
 */
class DomainClassifierTest {

    @Test
    fun classifiesAdNetworkByLongestToken() {
        assertEquals(DomainClass.AD, DomainClassifier.classify("googlesyndication.com"))
        assertEquals(DomainClass.AD, DomainClassifier.classify("ad.pangle.cn"))
        assertEquals(DomainClass.AD, DomainClassifier.classify("i.snssdk.com"))
    }

    @Test
    fun classifiesBusinessCategories() {
        assertEquals(DomainClass.VIDEO, DomainClassifier.classify("iqiyi.com"))
        assertEquals(DomainClass.READING, DomainClassifier.classify("fanqienovel.com"))
        assertEquals(DomainClass.SHOPPING, DomainClassifier.classify("taobao.com"))
        assertEquals(DomainClass.TRACKER, DomainClassifier.classify("umeng.com"))
        assertEquals(DomainClass.CDN, DomainClassifier.classify("gstatic.com"))
    }

    @Test
    fun specificTokenWinsOverGenericToken() {
        // "googlesyndication" 更长，应判为广告而不是系统/其他。
        assertEquals(DomainClass.AD, DomainClassifier.classify("googlesyndication.com"))
        // 普通域名没有命中任何特征。
        assertEquals(DomainClass.OTHER, DomainClassifier.classify("unknown-example.org"))
        assertEquals(DomainClass.OTHER, DomainClassifier.classify(""))
    }

    @Test
    fun labelMapsEveryClass() {
        assertEquals("广告", DomainClassifier.label(DomainClass.AD))
        assertEquals("统计/归因", DomainClassifier.label(DomainClass.TRACKER))
        assertEquals("CDN/加速", DomainClassifier.label(DomainClass.CDN))
        assertEquals("视频", DomainClassifier.label(DomainClass.VIDEO))
        assertEquals("阅读", DomainClassifier.label(DomainClass.READING))
        assertEquals("游戏", DomainClassifier.label(DomainClass.GAME))
        assertEquals("社交/资讯", DomainClassifier.label(DomainClass.SOCIAL))
        assertEquals("购物", DomainClassifier.label(DomainClass.SHOPPING))
        assertEquals("工具", DomainClassifier.label(DomainClass.TOOL))
        assertEquals("浏览器", DomainClassifier.label(DomainClass.BROWSER))
        assertEquals("支付/金融", DomainClassifier.label(DomainClass.PAYMENT))
        assertEquals("系统", DomainClassifier.label(DomainClass.SYSTEM))
        assertEquals("其他", DomainClassifier.label(DomainClass.OTHER))
    }

    @Test
    fun normalizesHostBeforeClassifying() {
        assertEquals(DomainClass.VIDEO, DomainClassifier.classify("  IQIYI.COM. "))
    }

    @Test
    fun classifiesByWholeSegmentWhenTokenAbsent() {
        // 后缀用不含任何品牌词的 testnet.com，避免子串误命中其他大类词。
        assertEquals(DomainClass.AD, DomainClassifier.classify("ad.testnet.com"))
        assertEquals(DomainClass.TRACKER, DomainClassifier.classify("stat.testnet.com"))
        assertEquals(DomainClass.CDN, DomainClassifier.classify("cdn.testnet.com"))
        assertEquals(DomainClass.VIDEO, DomainClassifier.classify("video.testnet.com"))
        assertEquals(DomainClass.PAYMENT, DomainClassifier.classify("pay.testnet.com"))
    }

    @Test
    fun coverageIncludesTokensAndSegments() {
        // 1.10 扩充后：词表 ≥300 个特征、整段规则 ≥60 个，覆盖规模远超 1.9。
        assertTrue(DomainClassifier.tokenCount >= 300)
        assertTrue(DomainClassifier.segmentCount >= 60)
    }

    private fun assertTrue(condition: Boolean) {
        org.junit.Assert.assertTrue(condition)
    }
}
