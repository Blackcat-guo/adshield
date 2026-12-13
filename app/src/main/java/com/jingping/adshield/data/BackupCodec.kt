package com.jingping.adshield.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * 设置备份。用字符串保存枚举，升级时即使枚举增减也能尽量兼容。
 * 备份只包含用户设置，不包含日志、统计与任何应用列表。
 */
@Serializable
data class BackupPayload(
    @SerialName("schema") val schema: Int = SCHEMA_VERSION,
    @SerialName("exported_at") val exportedAt: Long = 0L,
    @SerialName("selected_packages") val selectedPackages: List<String> = emptyList(),
    @SerialName("custom_rules") val customRules: String = "",
    @SerialName("whitelist") val whitelist: String = "",
    @SerialName("dns_upstream") val dnsUpstream: String = "223.5.5.5",
    @SerialName("block_response") val blockResponse: String = "NXDOMAIN",
    @SerialName("theme_mode") val themeMode: String = "SYSTEM",
    @SerialName("filter_mode") val filterMode: String = "SELECTED",
    @SerialName("upstream_type") val upstreamType: String = "DIRECT",
    @SerialName("upstream_host") val upstreamHost: String = "127.0.0.1",
    @SerialName("upstream_port") val upstreamPort: Int = 7890,
    @SerialName("skip_enabled") val skipEnabled: Boolean = true,
    @SerialName("listen_reward_guard") val listenRewardGuard: Boolean = true,
    @SerialName("long_press_identify") val longPressIdentify: Boolean = true,
    @SerialName("auto_update") val autoUpdate: Boolean = false,
    @SerialName("strong_mode") val strongMode: Boolean = false,
    @SerialName("compat_mode") val compatMode: Boolean = false,
    @SerialName("background_resident") val backgroundResident: Boolean = true,
    @SerialName("memory_saver") val memorySaver: Boolean = true,
    @SerialName("app_source") val appSource: Boolean = true,
    @SerialName("block_master") val blockMaster: Boolean = true,
    @SerialName("allow_master") val allowMaster: Boolean = true,
    @SerialName("custom_rules_enabled") val customRulesEnabled: Boolean = true,
    @SerialName("whitelist_enabled") val whitelistEnabled: Boolean = true,
    @SerialName("rate_limit_per_second") val rateLimitPerSecond: Int = 0,
    @SerialName("rate_limit_per_minute") val rateLimitPerMinute: Int = 0,
    @SerialName("groups") val groups: Map<String, Boolean> = emptyMap()
) {
    companion object {
        const val SCHEMA_VERSION = 1
    }
}

object BackupCodec {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = false
    }

    fun encode(payload: BackupPayload): String = json.encodeToString(payload)

    /** 解析失败返回 null，调用方给出友好提示而不是崩溃。 */
    fun decode(text: String): BackupPayload? {
        if (text.isBlank()) return null
        return runCatching { json.decodeFromString<BackupPayload>(text) }.getOrNull()
            ?.takeIf { it.schema in 1..BackupPayload.SCHEMA_VERSION }
    }

    fun fileName(now: Long = System.currentTimeMillis()): String =
        "adshield-backup-" + java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date(now)) + ".json"
}
