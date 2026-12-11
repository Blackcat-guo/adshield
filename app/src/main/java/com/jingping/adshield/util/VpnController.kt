package com.jingping.adshield.util

import android.content.Context
import android.content.Intent
import android.net.VpnService
import com.jingping.adshield.AppGraph
import com.jingping.adshield.vpn.AdShieldVpnService

object VpnController {
    fun start(context: Context) {
        // 兼容其他 VPN：不抢占系统唯一的 VPN 通道。
        if (runCatching { AppGraph.settings.compatMode.value }.getOrDefault(false)) return
        val intent = Intent(context, AdShieldVpnService::class.java).apply {
            action = AdShieldVpnService.ACTION_START
        }
        context.startForegroundService(intent)
    }

    fun stop(context: Context) {
        val intent = Intent(context, AdShieldVpnService::class.java).apply {
            action = AdShieldVpnService.ACTION_STOP
        }
        runCatching { context.startService(intent) }
        runCatching { context.stopService(Intent(context, AdShieldVpnService::class.java)) }
    }

    fun restart(context: Context) {
        stop(context)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            runCatching { start(context) }
        }, 400)
    }

    fun isPrepared(context: Context): Boolean = VpnService.prepare(context) == null
}
