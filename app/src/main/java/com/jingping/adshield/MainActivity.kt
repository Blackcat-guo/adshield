package com.jingping.adshield

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jingping.adshield.ui.AdShieldRoot
import com.jingping.adshield.ui.AppViewModel
import com.jingping.adshield.ui.theme.AdShieldTheme
import com.jingping.adshield.util.AccessibilityLauncher
import com.jingping.adshield.util.VpnController

class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels()

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            VpnController.start(this)
        } else {
            Toast.makeText(this, "需要 VPN 授权才能进行 DNS 广告拦截", Toast.LENGTH_LONG).show()
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        AppGraph.init(this)
        requestNotificationPermissionIfNeeded()

        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            AdShieldTheme(themeMode = state.themeMode) {
                AdShieldRoot(
                    viewModel = viewModel,
                    onToggleVpn = { currentlyRunning ->
                        if (currentlyRunning) {
                            VpnController.stop(this)
                        } else {
                            requestVpnPermission()
                        }
                    },
                    onOpenAccessibility = {
                        val opened = AccessibilityLauncher.open(
                            this,
                            com.jingping.adshield.skip.SkipAccessibilityService::class.java
                        )
                        if (!opened) {
                            Toast.makeText(
                                this,
                                "无法打开无障碍设置，请在系统设置中手动找到「净屏 · 广告跳过」",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    onOpenVpnSettings = {
                        runCatching {
                            startActivity(Intent(Settings.ACTION_VPN_SETTINGS))
                        }
                    },
                    onOpenBatterySettings = {
                        runCatching {
                            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        }
                    },
                    onOpenNotificationSettings = {
                        runCatching {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                            startActivity(intent)
                        }
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshAccessibility()
        viewModel.refreshVpnConflict()
    }

    private fun requestVpnPermission() {
        if (AppGraph.settings.compatMode.value) {
            Toast.makeText(this, "兼容其他 VPN 已开启，本应用不启动 VPN", Toast.LENGTH_LONG).show()
            return
        }
        val intent: Intent? = VpnService.prepare(this)
        if (intent != null) {
            vpnPermissionLauncher.launch(intent)
        } else {
            VpnController.start(this)
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    @Suppress("unused")
    private fun openFanqie() {
        val intent = packageManager.getLaunchIntentForPackage("com.dragon.read") ?: return
        startActivity(intent)
    }
}