package com.jingping.adshield.util

/** 防止连续误点：同包同文案 1.5 秒内只点一次，每分钟最多 8 次。 */
class ClickThrottle {
    private val lastByText = HashMap<String, Long>()
    private val clicksByPackage = HashMap<String, MutableList<Long>>()

    fun allow(packageName: String, text: String): Boolean {
        val now = System.currentTimeMillis()
        val last = lastByText[packageName + "|" + text] ?: 0L
        if (now - last < 1500L) return false
        val list = clicksByPackage.getOrPut(packageName) { ArrayList() }
        list.removeAll { now - it > 60_000L }
        return list.size < 8
    }

    fun record(packageName: String, text: String) {
        val now = System.currentTimeMillis()
        lastByText[packageName + "|" + text] = now
        clicksByPackage.getOrPut(packageName) { ArrayList() }.add(now)
    }
}
