package com.jingping.adshield.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BlockLog(
    val time: Long,
    val kind: String, // BLOCK / SKIP / INFO
    val title: String,
    val detail: String = ""
)

class StatsStore(context: Context) {
    private val prefs = context.getSharedPreferences("adshield_stats", Context.MODE_PRIVATE)
    private val logFile = File(context.filesDir, "adshield_logs.json")

    private val _todayBlocked = MutableStateFlow(0)
    val todayBlocked: StateFlow<Int> = _todayBlocked.asStateFlow()

    private val _totalBlocked = MutableStateFlow(prefs.getInt(KEY_TOTAL_BLOCKED, 0))
    val totalBlocked: StateFlow<Int> = _totalBlocked.asStateFlow()

    private val _totalSkipped = MutableStateFlow(prefs.getInt(KEY_TOTAL_SKIPPED, 0))
    val totalSkipped: StateFlow<Int> = _totalSkipped.asStateFlow()

    private val _logs = MutableStateFlow<List<BlockLog>>(emptyList())
    val logs: StateFlow<List<BlockLog>> = _logs.asStateFlow()

    init {
        rollDayIfNeeded()
        _todayBlocked.value = prefs.getInt(todayKey(), 0)
        _logs.value = loadLogs()
    }

    fun recordBlocked(host: String, ruleId: String) {
        rollDayIfNeeded()
        val today = prefs.getInt(todayKey(), 0) + 1
        val total = _totalBlocked.value + 1
        prefs.edit().putInt(todayKey(), today).putInt(KEY_TOTAL_BLOCKED, total).apply()
        _todayBlocked.value = today
        _totalBlocked.value = total
        appendLog(BlockLog(System.currentTimeMillis(), "BLOCK", host, ruleId))
    }

    fun recordSkip(packageName: String, text: String) {
        val total = _totalSkipped.value + 1
        prefs.edit().putInt(KEY_TOTAL_SKIPPED, total).apply()
        _totalSkipped.value = total
        appendLog(BlockLog(System.currentTimeMillis(), "SKIP", packageName, text))
    }

    fun clearLogs() {
        logFile.delete()
        _logs.value = emptyList()
    }

    fun clearCounters() {
        prefs.edit().putInt(todayKey(), 0).putInt(KEY_TOTAL_BLOCKED, 0).putInt(KEY_TOTAL_SKIPPED, 0).apply()
        _todayBlocked.value = 0
        _totalBlocked.value = 0
        _totalSkipped.value = 0
    }

    private fun appendLog(log: BlockLog) {
        val list = ArrayList(_logs.value)
        list.add(0, log)
        while (list.size > MAX_LOGS) list.removeAt(list.size - 1)
        _logs.value = list
        runCatching { persistLogs(list) }
    }

    private fun rollDayIfNeeded() {
        val last = prefs.getString(KEY_DAY, "") ?: ""
        if (last != dayKey()) {
            prefs.edit().putString(KEY_DAY, dayKey()).putInt(todayKey(), 0).apply()
        }
    }

    private fun dayKey(): String = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
    private fun todayKey(): String = "blocked_" + dayKey()

    private fun persistLogs(list: List<BlockLog>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("t", it.time).put("k", it.kind).put("ti", it.title).put("d", it.detail))
        }
        logFile.writeText(arr.toString())
    }

    private fun loadLogs(): List<BlockLog> {
        if (!logFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(logFile.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                BlockLog(o.optLong("t"), o.optString("k"), o.optString("ti"), o.optString("d"))
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val KEY_TOTAL_BLOCKED = "total_blocked"
        private const val KEY_TOTAL_SKIPPED = "total_skipped"
        private const val KEY_DAY = "stat_day"
        private const val MAX_LOGS = 300
    }
}
