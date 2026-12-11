package com.jingping.adshield.util

import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.jingping.adshield.MainActivity
import com.jingping.adshield.vpn.VpnState

class QuickTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile(VpnState.running.value)
    }

    override fun onClick() {
        super.onClick()
        val prepared = VpnService.prepare(this) == null
        if (!prepared) {
            openApp()
            return
        }
        if (VpnState.running.value) {
            VpnController.stop(this)
            updateTile(false)
        } else {
            VpnController.start(this)
            updateTile(true)
        }
    }

    private fun updateTile(running: Boolean) {
        val tile: Tile = qsTile ?: return
        tile.state = if (running) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.label = if (running) "净屏 · 已开启" else "净屏 · 已关闭"
            tile.subtitle = if (running) "广告域名拦截中" else "点击开启"
        }
        tile.updateTile()
    }

    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pending = PendingIntent.getActivity(
                this, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
