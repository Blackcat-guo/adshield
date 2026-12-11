package com.jingping.adshield.util

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.jingping.adshield.BuildConfig
import com.jingping.adshield.ui.AppUiState
import com.jingping.adshield.ui.HealthReport
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DiagnosticsExporter {

    fun export(context: Context, state: AppUiState, health: HealthReport): String {
        val text = buildText(context, state, health)
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val fileName = "adshield-diag-$stamp.txt"
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveWithMediaStore(context, fileName, text)
        } else {
            saveLegacy(fileName, text)
        }
    }

    private fun buildText(context: Context, state: AppUiState, health: HealthReport): String {
        val sb = StringBuilder()
        sb.appendLine("净屏 AdShield 诊断报告")
        sb.appendLine("版本: " + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")")
        sb.appendLine("时间: " + SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()))
        sb.appendLine("设备: " + Build.MANUFACTURER + " " + Build.MODEL + " / Android " + Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ")")
        sb.appendLine("VPN 运行: " + state.vpnRunning)
        sb.appendLine("暂停至: " + state.pausedUntil)
        sb.appendLine("广告跳过: " + state.skipEnabled + " / 无障碍: " + state.accessibilityEnabled)
        sb.appendLine("过滤模式: " + state.filterMode + " / 选中应用: " + state.selectedPackages.joinToString(","))
        sb.appendLine("规则总数: " + state.ruleTotal + " / 上游 DNS: " + state.dnsUpstream + " / 拦截响应: " + state.blockResponse)
        sb.appendLine("今日拦截: " + state.todayBlocked + " / 累计拦截: " + state.totalBlocked + " / 累计跳过: " + state.totalSkipped)
        sb.appendLine(
            "内存: PSS " + state.memory.pssMb + " MB / 堆 " + state.memory.heapUsedMb + "/" + state.memory.heapMaxMb +
                " MB / 系统可用 " + state.memory.systemAvailableMb + "/" + state.memory.systemTotalMb +
                " MB / 低内存=" + state.memory.lowMemory
        )
        sb.appendLine("后台常驻: " + state.backgroundResident + " / 省内存模式: " + state.memorySaver)
        sb.appendLine()
        sb.appendLine("[规则分组]")
        state.groups.forEach { g ->
            sb.appendLine("- " + g.id + " | " + g.name + " | enabled=" + g.enabled + " | rules=" + g.ruleCount)
        }
        sb.appendLine()
        sb.appendLine("[自检]")
        health.items.forEach { item ->
            sb.appendLine("- " + (if (item.ok) "OK  " else "FAIL") + " " + item.title + " : " + item.detail)
        }
        health.tests.forEach { t ->
            sb.appendLine("- " + t.domain + " blocked=" + t.blocked + " rule=" + t.rule)
        }
        sb.appendLine()
        sb.appendLine("[最近日志]")
        state.logs.take(30).forEach { log ->
            val time = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(Date(log.time))
            sb.appendLine(time + " | " + log.kind + " | " + log.title + " | " + log.detail)
        }
        return sb.toString()
    }

    private fun saveWithMediaStore(context: Context, fileName: String, text: String): String {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/DSH-Go/adshield")
        }
        val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: return "导出失败：无法创建文件"
        context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
            ?: return "导出失败：无法写入文件"
        return "已导出到 下载/DSH-Go/adshield/" + fileName
    }

    @Suppress("DEPRECATION")
    private fun saveLegacy(fileName: String, text: String): String {
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "DSH-Go/adshield")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, fileName)
        file.writeText(text)
        return "已导出到 " + file.absolutePath
    }
}
