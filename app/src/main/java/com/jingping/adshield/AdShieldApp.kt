package com.jingping.adshield

import android.app.Application
import android.content.ComponentCallbacks2
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AdShieldApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        instance = this
        AppGraph.init(this)
        scope.launch { AppGraph.rules.loadBuiltin() }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        AppGraph.onTrimMemory(level)
    }

    override fun onLowMemory() {
        super.onLowMemory()
        AppGraph.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_COMPLETE)
    }

    companion object {
        lateinit var instance: AdShieldApp
            private set
    }
}
