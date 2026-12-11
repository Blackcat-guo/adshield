package com.jingping.adshield

import android.content.ComponentCallbacks2
import android.content.Context
import com.jingping.adshield.data.MemoryMonitor
import com.jingping.adshield.data.MemoryPressure
import com.jingping.adshield.data.RuleRepository
import com.jingping.adshield.data.SettingsStore
import com.jingping.adshield.data.StatsStore
import com.jingping.adshield.data.TrafficStore

object AppGraph {
    lateinit var settings: SettingsStore
        private set
    lateinit var stats: StatsStore
        private set
    lateinit var rules: RuleRepository
        private set
    lateinit var traffic: TrafficStore
        private set
    lateinit var memory: MemoryMonitor
        private set

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            settings = SettingsStore(context.applicationContext)
            stats = StatsStore(context.applicationContext)
            rules = RuleRepository(context.applicationContext, settings)
            traffic = TrafficStore()
            memory = MemoryMonitor(
                context = context.applicationContext,
                saverEnabled = { settings.memorySaver.value },
                onPressure = { releaseMemory(true) }
            )
            initialized = true
        }
    }

    /**
     * 释放可回收的内存：实时流量事件与旧日志都只是“最近的观察记录”，
     * 拦截统计不受影响。返回清理的条数，便于界面给出反馈。
     */
    fun releaseMemory(pressure: Boolean = true): Int {
        if (!initialized) return 0
        val removedTraffic = runCatching { traffic.trimTo(if (pressure) 120 else 220) }.getOrDefault(0)
        val removedLogs = runCatching { stats.trimLogs(if (pressure) 140 else 240) }.getOrDefault(0)
        return removedTraffic + removedLogs
    }

    /** 系统内存回调：只处理真正表示紧张的级别，避免频繁打断前台使用。 */
    fun onTrimMemory(level: Int) {
        if (!initialized) return
        when (level) {
            ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW,
            ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL,
            ComponentCallbacks2.TRIM_MEMORY_BACKGROUND,
            ComponentCallbacks2.TRIM_MEMORY_MODERATE,
            ComponentCallbacks2.TRIM_MEMORY_COMPLETE -> {
                MemoryPressure.low = true
                releaseMemory(true)
                stats.flushAsync()
            }
            ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> stats.flushAsync()
        }
    }
}
