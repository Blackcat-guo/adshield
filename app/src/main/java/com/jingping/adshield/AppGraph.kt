package com.jingping.adshield

import android.content.Context
import com.jingping.adshield.data.RuleRepository
import com.jingping.adshield.data.SettingsStore
import com.jingping.adshield.data.StatsStore

object AppGraph {
    lateinit var settings: SettingsStore
        private set
    lateinit var stats: StatsStore
        private set
    lateinit var rules: RuleRepository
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
            initialized = true
        }
    }
}
