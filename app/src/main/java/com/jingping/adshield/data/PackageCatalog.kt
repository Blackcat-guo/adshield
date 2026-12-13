package com.jingping.adshield.data

import android.content.Context
import com.jingping.adshield.core.AppEntry

/**
 * 已安装应用的轻量索引，只保存包名与显示名，供“来源应用”判定使用。
 * 图标由界面按包名自行加载，这里不持有 Drawable，避免常驻内存。
 */
class PackageCatalog(private val context: Context) {

    private val lock = Any()
    @Volatile
    private var entries: List<AppEntry> = emptyList()
    @Volatile
    private var labels: Map<String, String> = emptyMap()
    @Volatile
    private var loadedAt = 0L
    @Volatile
    private var version = 0L

    fun entries(): List<AppEntry> = entries

    /** 索引代次：每次刷新自增，供调用方缓存失效。 */
    fun generation(): Long = version

    fun label(packageName: String): String? = labels[packageName]

    /** 刷新索引；[force] 为假时 5 分钟内复用上次结果。 */
    fun refresh(force: Boolean = false) {
        val now = System.currentTimeMillis()
        synchronized(lock) {
            if (!force && entries.isNotEmpty() && now - loadedAt < REFRESH_MS) return
            val pm = context.packageManager
            val apps = runCatching { pm.getInstalledApplications(0) }.getOrDefault(emptyList())
            val built = ArrayList<AppEntry>(apps.size)
            apps.forEach { info ->
                val label = runCatching { pm.getApplicationLabel(info).toString() }.getOrNull()
                if (!label.isNullOrBlank()) built.add(AppEntry(info.packageName, label))
            }
            entries = built
            labels = built.associate { it.packageName to it.label }
            loadedAt = now
            version += 1
        }
    }

    companion object {
        private const val REFRESH_MS = 5 * 60 * 1000L
    }
}
