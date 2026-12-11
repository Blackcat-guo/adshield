package com.jingping.adshield.util

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.jingping.adshield.AppGraph
import com.jingping.adshield.core.RuleAction
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 导出当前生效的拦截域名，方便导入其他 VPN / Clash / Surge / AdGuard。
 * 导出的是域名或通配规则，不含 IP；IPv4/IPv6 规则会按原样输出。
 */
object RuleExporter {

    fun export(context: Context): String {
        val rules = runCatching {
            AppGraph.rules.effectiveGroups()
                .flatMap { it.rules }
                .filter { it.action == RuleAction.BLOCK }
                .map { it.pattern }
                .distinct()
                .sorted()
        }.getOrDefault(emptyList())
        if (rules.isEmpty()) return "导出失败：当前没有生效的拦截规则"

        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val header = buildString {
            appendLine("# 净屏 AdShield 拦截规则")
            appendLine("# 生成时间: " + SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()))
            appendLine("# 共 " + rules.size + " 条；一行一个域名，可直接导入 hosts / AdGuard / Clash 的域名列表")
            appendLine()
        }
        val plain = header + rules.joinToString("\n")
        val yaml = buildString {
            appendLine("payload:")
            rules.forEach { rule ->
                val value = if (rule.contains('*')) rule else "+." + rule
                appendLine("  - '" + value + "'")
            }
        }

        val txtName = "adshield-domains-$stamp.txt"
        val yamlName = "adshield-clash-$stamp.yaml"
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val a = saveWithMediaStore(context, txtName, plain, "text/plain")
            val b = saveWithMediaStore(context, yamlName, yaml, "text/yaml")
            if (a == null || b == null) "导出失败：无法写入下载目录" else "已导出 " + rules.size + " 条到 下载/DSH-Go/adshield/"
        } else {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "DSH-Go/adshield")
            if (!dir.exists()) dir.mkdirs()
            File(dir, txtName).writeText(plain)
            File(dir, yamlName).writeText(yaml)
            "已导出 " + rules.size + " 条到 " + dir.absolutePath
        }
    }

    private fun saveWithMediaStore(context: Context, fileName: String, text: String, mime: String): String? {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/DSH-Go/adshield")
        }
        val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
        return runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
            uri.toString()
        }.getOrNull()
    }
}
