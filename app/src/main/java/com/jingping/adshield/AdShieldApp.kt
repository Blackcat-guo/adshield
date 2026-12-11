package com.jingping.adshield

import android.app.Application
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

    companion object {
        lateinit var instance: AdShieldApp
            private set
    }
}
