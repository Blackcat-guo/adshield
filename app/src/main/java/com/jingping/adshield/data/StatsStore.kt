package com.jingping.adshield.data

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import com.jingping.adshield.core.HourBucketSeries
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

    /** 最近 24 小时每小时的拦截量，供图表展示。 */
    private val hourlyBlocked = HourBucketSeries(24)

    private val logLock = Any()
    private val workerThread = HandlerThread("adshield-stats").apply { start() }
    private val worker = Handler(workerThread.looper)
    private val persistRunnable = Runnable { persistNow() }

    @Volatile
    private var persistScheduled = false

    init {
        rollDayIfNeeded()
        _todayBlocked.value = prefs.getInt(todayKey(), 0)
        _logs.value = loadLogs()
    }

    fun recordBlocked(host: String, ruleId: String) {
        synchronized(logLock) {
            rollDayIfNeeded()
            val today = _todayBlocked.value + 1
            val total = _totalBlocked.value + 1
            _todayBlocked.value = today
            _totalBlocked.value = total
            hourlyBlocked.record()
            appendLog(BlockLog(System.currentTimeMillis(), "BLOCK", host, ruleId))
        }
    }

    fun recordSkip(packageName: String, text: String) {
        synchronized(logLock) {
            val total = _totalSkipped.value + 1
            _totalSkipped.value = total
            appendLog(BlockLog(System.currentTimeMillis(), "SKIP", packageName, text))
        }
    }

    fun recordInfo(title: String, detail: String = "") {
        synchronized(logLock) {
            appendLog(BlockLog(System.currentTimeMillis(), "INFO", title, detail))
        }
    }

    /** 最近 [hours] 小时每小时的拦截量，按时间升序；不足补 0。 */
    fun hourlyBlocked(hours: Int = 12): List<Int> = hourlyBlocked.series(hours)

    fun clearLogs() {
        synchronized(logLock) {
            worker.removeCallbacks(persistRunnable)
            persistScheduled = false
            runCatching { logFile.delete() }
            _logs.value = emptyList()
        }
    }

    fun clearCounters() {
        synchronized(logLock) {
            _todayBlocked.value = 0
            _totalBlocked.value = 0
            _totalSkipped.value = 0
            hourlyBlocked.reset()
            runCatching {
                prefs.edit()
                    .putInt(todayKey(), 0)
                    .putInt(KEY_TOTAL_BLOCKED, 0)
                    .putInt(KEY_TOTAL_SKIPPED, 0)
                    .apply()
            }
        }
    }

    /** 立即把内存计数与日志落盘，供退出或调试时调用。 */
    fun flush() {
        worker.removeCallbacks(persistRunnable)
        persistNow()
    }

    /** 不阻塞调用线程的落盘，用于 onTrimMemory 等系统回调。 */
    fun flushAsync() {
        worker.removeCallbacks(persistRunnable)
        worker.post(persistRunnable)
    }

    /** 低内存时截断最旧的日志，返回真正移除的条数。 */
    fun trimLogs(max: Int): Int {
        synchronized(logLock) {
            val target = max.coerceAtLeast(0)
            val current = _logs.value
            if (current.size <= target) return 0
            val removed = current.size - target
            _logs.value = current.take(target)
            schedulePersist()
            return removed
        }
    }

    private fun appendLog(log: BlockLog) {
        val list = ArrayList(_logs.value)
        list.add(0, log)
        while (list.size > MAX_LOGS) list.removeAt(list.size - 1)
        _logs.value = list
        schedulePersist()
    }

    /** 流量高峰每秒可能有上百条日志，合并为 1.2 秒一次批量写盘。 */
    private fun schedulePersist() {
        if (persistScheduled) return
        persistScheduled = true
        worker.postDelayed(persistRunnable, PERSIST_DELAY_MS)
    }

    private fun persistNow() {
        persistScheduled = false
        runCatching {
            prefs.edit()
                .putInt(todayKey(), _todayBlocked.value)
                .putInt(KEY_TOTAL_BLOCKED, _totalBlocked.value)
                .putInt(KEY_TOTAL_SKIPPED, _totalSkipped.value)
                .apply()
            persistLogs(_logs.value)
        }
    }

    private fun rollDayIfNeeded() {
        val last = prefs.getString(KEY_DAY, "") ?: ""
        if (last != dayKey()) {
            prefs.edit().putString(KEY_DAY, dayKey()).putInt(todayKey(), 0).apply()
            _todayBlocked.value = 0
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
        private const val PERSIST_DELAY_MS = 1200L
    }
}
