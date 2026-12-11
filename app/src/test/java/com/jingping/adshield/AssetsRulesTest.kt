package com.jingping.adshield

import com.jingping.adshield.core.RuleEngine
import com.jingping.adshield.core.RuleParser
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 用真实内置资产验证规则管线：manifest -> txt -> RuleParser -> RuleEngine。
 * 这是单元测试，不依赖 Android 运行时；工作目录为 app/。
 */
class AssetsRulesTest {

    private val dir = File("src/main/assets/rules")
    private val manifest by lazy {
        Json.parseToJsonElement(File(dir, "manifest.json").readText()).jsonObject
    }
    private val groups by lazy { manifest["groups"]!!.jsonArray.map { it.jsonObject } }

    private data class Loaded(val id: String, val defaultEnabled: Boolean, val count: Int)

    private fun loadAll(): List<Loaded> = groups.map { g ->
        val id = g["id"]!!.jsonPrimitive.content
        val file = g["file"]!!.jsonPrimitive.content
        val rules = RuleParser.parse(File(dir, file).readText(), id)
        Loaded(id, g["defaultEnabled"]?.jsonPrimitive?.booleanOrNull ?: true, rules.size)
    }

    private fun allEngine(): RuleEngine {
        val rules = groups.flatMap { g ->
            val id = g["id"]!!.jsonPrimitive.content
            val file = g["file"]!!.jsonPrimitive.content
            RuleParser.parse(File(dir, file).readText(), id)
        }
        return RuleEngine.Builder().addRules(rules).build()
    }

    private fun defaultEngine(): RuleEngine {
        val rules = groups.filter { g ->
            g["defaultEnabled"]?.jsonPrimitive?.booleanOrNull ?: true
        }.flatMap { g ->
            val id = g["id"]!!.jsonPrimitive.content
            val file = g["file"]!!.jsonPrimitive.content
            RuleParser.parse(File(dir, file).readText(), id)
        }
        return RuleEngine.Builder().addRules(rules).build()
    }

    @Test
    fun manifestHasSixGroupsAndExpectedTotal() {
        val loaded = loadAll()
        assertEquals(7, loaded.size)
        assertEquals(730, loaded.sumOf { it.count })
        assertEquals(7, loaded.first { it.id == "fanqie_video" }.count)
        assertTrue(loaded.all { it.count > 0 })
        assertEquals(182, loaded.first { it.id == "tracker" }.count)
        assertFalse(loaded.first { it.id == "tracker" }.defaultEnabled)
    }

    @Test
    fun defaultEngineBlocksAdSdksAndKeepsFanqieContent() {
        val engine = defaultEngine()

        assertTrue(engine.match("api-access.pangolin-sdk-toutiao.com").blocked)
        assertTrue(engine.match("gromore.pangolin-sdk-toutiao.com").blocked)
        assertTrue(engine.match("pangolin.snssdk.com").blocked)
        assertTrue(engine.match("pangolin-lf.snssdk.com").blocked)
        assertTrue(engine.match("ad.toutiao.com").blocked)
        assertTrue(engine.match("adsmind.gdtimg.com").blocked)
        assertTrue(engine.match("adkwai.com").blocked)
        assertTrue(engine.match("mobads.baidu.com").blocked)

        assertFalse(engine.match("fanqienovel.com").blocked)
        assertFalse(engine.match("api5-normal-lf.fqnovel.com").blocked)
        assertFalse(engine.match("p3.byteimg.com").blocked)
        assertFalse(engine.match("snssdk.com").blocked)
        assertFalse(engine.match("pstatp.com").blocked)
        assertFalse(engine.match("toutiao.com").blocked)
        assertFalse(engine.match("bytedance.com").blocked)
        assertFalse(engine.match("dragon.read").blocked)
        // tracker 默认关闭
        assertFalse(engine.match("umeng.com").blocked)
    }

    @Test
    fun testDomainsFileMatchesFullEngine() {
        val engine = allEngine()
        val lines = File(dir, "test_domains.txt").readLines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
        var blocks = 0
        var allows = 0
        lines.forEach { line ->
            val parts = line.split(Regex("\\s+"), limit = 2)
            assertEquals("格式应为 block/allow 域名: $line", 2, parts.size)
            val verdict = parts[0]
            val host = parts[1].trim()
            when (verdict) {
                "block" -> {
                    blocks++
                    assertTrue("应拦截 $host", engine.match(host).blocked)
                }
                "allow" -> {
                    allows++
                    assertFalse("应放行 $host", engine.match(host).blocked)
                }
                else -> throw AssertionError("未知判定: $line")
            }
        }
        assertEquals(19, blocks)
        assertEquals(11, allows)
    }
}
