package com.jingping.adshield.util

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings

/**
 * 打开系统无障碍授权页。
 *
 * Android 不允许应用自行授予无障碍权限，但部分系统支持直接跳到某个服务的详情页。
 * 这里优先尝试 details 页面，失败后退回无障碍列表，并尽量高亮本应用的服务。
 */
object AccessibilityLauncher {

    private const val ACTION_DETAILS = "android.settings.ACCESSIBILITY_DETAILS_SETTINGS"
    private const val EXTRA_COMPONENT = "android.provider.extra.COMPONENT_NAME"
    private const val FRAGMENT_KEY = ":settings:fragment_args_key"
    private const val FRAGMENT_ARGS = ":settings:show_fragment_args"

    fun open(context: Context, serviceClass: Class<*>): Boolean {
        val component = ComponentName(context, serviceClass)
        val candidates = listOf(
            Intent(ACTION_DETAILS).apply {
                putExtra(EXTRA_COMPONENT, component)
                putExtra("componentName", component)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                putExtra(FRAGMENT_KEY, component.flattenToString())
                putExtra(FRAGMENT_ARGS, Bundle().apply {
                    putString(FRAGMENT_KEY, component.flattenToString())
                })
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        for (intent in candidates) {
            try {
                context.startActivity(intent)
                return true
            } catch (_: ActivityNotFoundException) {
                // 尝试下一个入口
            } catch (_: SecurityException) {
                // 部分 ROM 限制跳转，继续尝试
            }
        }
        return false
    }
}
