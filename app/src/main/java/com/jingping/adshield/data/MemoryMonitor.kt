package com.jingping.adshield.data

import android.app.ActivityManager
import android.content.Context
import android.os.Debug
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/** 一次内存采样。pss 单位为 MB，system 字段为整机内存。 */
data class MemorySnapshot(
    val pssMb: Int = 0,
    val heapUsedMb: Int = 0,
    val heapMaxMb: Int = 0,
    val systemAvailableMb: Int = 0,
    val systemTotalMb: Int = 0,
    val lowMemory: Boolean = false,
    val sampledAt: Long = 0L
)

/** 进程级内存压力标记，供 DNS 缓存等非 UI 模块在低内存时自动收缩。 */
object MemoryPressure {
    @Volatile
    var low: Boolean = false
}

/** 内存数字的展示格式，抽成纯函数便于单元测试。 */
object MemoryFormat {
    fun mb(valueMb: Int): String =
        if (valueMb >= 1024) String.format(Locale.US, "%.1f GB", valueMb / 1024f) else valueMb.toString() + " MB"

    fun orDash(valueMb: Int): String = if (valueMb <= 0) "—" else mb(valueMb)

    fun summary(snapshot: MemorySnapshot): String =
        "占用 " + orDash(snapshot.pssMb) +
            " · 堆 " + snapshot.heapUsedMb + "/" + snapshot.heapMaxMb + " MB" +
            " · 系统可用 " + orDash(snapshot.systemAvailableMb)
}

/**
 * 轻量内存采样器。只在界面可见时启动，2 秒一次；
 * 采样走主线程 Handler，不额外常驻线程，避免为了显示内存反而增加内存。
 */
class MemoryMonitor(
    context: Context,
    private val saverEnabled: () -> Boolean = { true },
    private val onPressure: () -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val activityManager =
        appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    private val handler = Handler(Looper.getMainLooper())

    private val _snapshot = MutableStateFlow(MemorySnapshot())
    val snapshot: StateFlow<MemorySnapshot> = _snapshot.asStateFlow()

    @Volatile
    private var running = false

    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            sample()
            handler.postDelayed(this, if (MemoryPressure.low) SLOW_INTERVAL_MS else INTERVAL_MS)
        }
    }

    fun start() {
        if (running) return
        running = true
        handler.post(tick)
    }

    fun stop() {
        running = false
        handler.removeCallbacks(tick)
    }

    /** 立即采样一次并发布，用于“立即释放内存”后的即时反馈。 */
    fun sample(): MemorySnapshot {
        val runtime = Runtime.getRuntime()
        val heapUsedMb = ((runtime.totalMemory() - runtime.freeMemory()) / MB).toInt().coerceAtLeast(0)
        val heapMaxMb = (runtime.maxMemory() / MB).toInt().coerceAtLeast(1)

        val pssKb = runCatching {
            val info = Debug.MemoryInfo()
            Debug.getMemoryInfo(info)
            info.totalPss
        }.getOrDefault(0)

        val systemInfo = ActivityManager.MemoryInfo()
        val systemOk = runCatching {
            activityManager?.getMemoryInfo(systemInfo)
            systemInfo.totalMem > 0
        }.getOrDefault(false)
        val totalMb = if (systemOk) (systemInfo.totalMem / MB).toInt() else 0
        val availableMb = if (systemOk) (systemInfo.availMem / MB).toInt() else 0
        val low = systemOk && (
            systemInfo.lowMemory ||
                (totalMb > 0 && availableMb.toLong() * 100 / totalMb < LOW_PERCENT)
            )

        val snapshot = MemorySnapshot(
            pssMb = if (pssKb > 0) pssKb / 1024 else heapUsedMb,
            heapUsedMb = heapUsedMb,
            heapMaxMb = heapMaxMb,
            systemAvailableMb = availableMb,
            systemTotalMb = totalMb,
            lowMemory = low,
            sampledAt = System.currentTimeMillis()
        )
        _snapshot.value = snapshot
        MemoryPressure.low = low
        if (low && saverEnabled()) onPressure()
        return snapshot
    }

    companion object {
        private const val MB = 1024L * 1024L
        private const val INTERVAL_MS = 2_000L
        private const val SLOW_INTERVAL_MS = 5_000L
        private const val LOW_PERCENT = 12L
    }
}
