package com.jingping.adshield.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class FilterMode { ALL, SELECTED }
enum class BlockResponse { NXDOMAIN, ZERO }
enum class ThemeMode { SYSTEM, LIGHT, DARK }

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("adshield_settings", Context.MODE_PRIVATE)

    private val _skipEnabled = MutableStateFlow(prefs.getBoolean(KEY_SKIP, true))
    val skipEnabled: StateFlow<Boolean> = _skipEnabled.asStateFlow()

    private val _listenRewardGuard = MutableStateFlow(prefs.getBoolean(KEY_LISTEN_GUARD, true))
    val listenRewardGuard: StateFlow<Boolean> = _listenRewardGuard.asStateFlow()

    private val _longPressIdentify = MutableStateFlow(prefs.getBoolean(KEY_LONG_PRESS, true))
    val longPressIdentify: StateFlow<Boolean> = _longPressIdentify.asStateFlow()

    private val _backgroundResident = MutableStateFlow(prefs.getBoolean(KEY_BACKGROUND_RESIDENT, true))
    val backgroundResident: StateFlow<Boolean> = _backgroundResident.asStateFlow()

    private val _memorySaver = MutableStateFlow(prefs.getBoolean(KEY_MEMORY_SAVER, true))
    val memorySaver: StateFlow<Boolean> = _memorySaver.asStateFlow()

    private val _appSource = MutableStateFlow(prefs.getBoolean(KEY_APP_SOURCE, true))
    val appSource: StateFlow<Boolean> = _appSource.asStateFlow()

    /** 拦截总开关：关闭后所有拦截规则（内置分组、自定义规则）都不生效。 */
    private val _blockMaster = MutableStateFlow(prefs.getBoolean(KEY_BLOCK_MASTER, true))
    val blockMaster: StateFlow<Boolean> = _blockMaster.asStateFlow()

    /** 放行总开关：关闭后白名单不生效。 */
    private val _allowMaster = MutableStateFlow(prefs.getBoolean(KEY_ALLOW_MASTER, true))
    val allowMaster: StateFlow<Boolean> = _allowMaster.asStateFlow()

    /** 自定义规则子开关。 */
    private val _customRulesEnabled = MutableStateFlow(prefs.getBoolean(KEY_CUSTOM_ENABLED, true))
    val customRulesEnabled: StateFlow<Boolean> = _customRulesEnabled.asStateFlow()

    /** 白名单子开关。 */
    private val _whitelistEnabled = MutableStateFlow(prefs.getBoolean(KEY_WHITELIST_ENABLED, true))
    val whitelistEnabled: StateFlow<Boolean> = _whitelistEnabled.asStateFlow()

    /** 每秒请求上限，0 表示不限制。 */
    private val _rateLimitPerSecond = MutableStateFlow(prefs.getInt(KEY_RATE_PER_SECOND, 0))
    val rateLimitPerSecond: StateFlow<Int> = _rateLimitPerSecond.asStateFlow()

    /** 每分钟请求上限，0 表示不限制。 */
    private val _rateLimitPerMinute = MutableStateFlow(prefs.getInt(KEY_RATE_PER_MINUTE, 0))
    val rateLimitPerMinute: StateFlow<Int> = _rateLimitPerMinute.asStateFlow()

    private val _filterMode = MutableStateFlow(
        runCatching { FilterMode.valueOf(prefs.getString(KEY_FILTER_MODE, FilterMode.SELECTED.name)!!) }
            .getOrDefault(FilterMode.SELECTED)
    )
    val filterMode: StateFlow<FilterMode> = _filterMode.asStateFlow()

    private val _selectedPackages = MutableStateFlow(
        prefs.getStringSet(KEY_SELECTED, setOf(DEFAULT_APP))?.toSet() ?: setOf(DEFAULT_APP)
    )
    val selectedPackages: StateFlow<Set<String>> = _selectedPackages.asStateFlow()

    private val _customRules = MutableStateFlow(prefs.getString(KEY_CUSTOM_RULES, "") ?: "")
    val customRules: StateFlow<String> = _customRules.asStateFlow()

    private val _whitelist = MutableStateFlow(prefs.getString(KEY_WHITELIST, "") ?: "")
    val whitelist: StateFlow<String> = _whitelist.asStateFlow()

    private val _dnsUpstream = MutableStateFlow(prefs.getString(KEY_DNS, "223.5.5.5") ?: "223.5.5.5")
    val dnsUpstream: StateFlow<String> = _dnsUpstream.asStateFlow()

    private val _blockResponse = MutableStateFlow(
        runCatching { BlockResponse.valueOf(prefs.getString(KEY_BLOCK_RESPONSE, BlockResponse.NXDOMAIN.name)!!) }
            .getOrDefault(BlockResponse.NXDOMAIN)
    )
    val blockResponse: StateFlow<BlockResponse> = _blockResponse.asStateFlow()

    private val _themeMode = MutableStateFlow(
        runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name)!!) }
            .getOrDefault(ThemeMode.SYSTEM)
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _autoUpdate = MutableStateFlow(prefs.getBoolean(KEY_AUTO_UPDATE, false))
    val autoUpdate: StateFlow<Boolean> = _autoUpdate.asStateFlow()

    private val _strongMode = MutableStateFlow(prefs.getBoolean(KEY_STRONG_MODE, false))
    val strongMode: StateFlow<Boolean> = _strongMode.asStateFlow()

    private val _compatMode = MutableStateFlow(prefs.getBoolean(KEY_COMPAT_MODE, false))
    val compatMode: StateFlow<Boolean> = _compatMode.asStateFlow()

    private val _upstreamType = MutableStateFlow(
        runCatching { UpstreamType.valueOf(prefs.getString(KEY_UPSTREAM_TYPE, UpstreamType.DIRECT.name)!!) }
            .getOrDefault(UpstreamType.DIRECT)
    )
    val upstreamType: StateFlow<UpstreamType> = _upstreamType.asStateFlow()

    private val _upstreamHost = MutableStateFlow(prefs.getString(KEY_UPSTREAM_HOST, "127.0.0.1") ?: "127.0.0.1")
    val upstreamHost: StateFlow<String> = _upstreamHost.asStateFlow()

    private val _upstreamPort = MutableStateFlow(prefs.getInt(KEY_UPSTREAM_PORT, 7890))
    val upstreamPort: StateFlow<Int> = _upstreamPort.asStateFlow()

    private val _lastRuleUpdate = MutableStateFlow(prefs.getLong(KEY_LAST_UPDATE, 0L))
    val lastRuleUpdate: StateFlow<Long> = _lastRuleUpdate.asStateFlow()

    fun setSkipEnabled(value: Boolean) {
        prefs.edit().putBoolean(KEY_SKIP, value).apply()
        _skipEnabled.value = value
    }

    fun setListenRewardGuard(value: Boolean) {
        prefs.edit().putBoolean(KEY_LISTEN_GUARD, value).apply()
        _listenRewardGuard.value = value
    }

    fun setLongPressIdentify(value: Boolean) {
        prefs.edit().putBoolean(KEY_LONG_PRESS, value).apply()
        _longPressIdentify.value = value
    }

    fun setBackgroundResident(value: Boolean) {
        prefs.edit().putBoolean(KEY_BACKGROUND_RESIDENT, value).apply()
        _backgroundResident.value = value
    }

    fun setMemorySaver(value: Boolean) {
        prefs.edit().putBoolean(KEY_MEMORY_SAVER, value).apply()
        _memorySaver.value = value
    }

    fun setAppSource(value: Boolean) {
        prefs.edit().putBoolean(KEY_APP_SOURCE, value).apply()
        _appSource.value = value
    }

    fun setBlockMaster(value: Boolean) {
        prefs.edit().putBoolean(KEY_BLOCK_MASTER, value).apply()
        _blockMaster.value = value
    }

    fun setAllowMaster(value: Boolean) {
        prefs.edit().putBoolean(KEY_ALLOW_MASTER, value).apply()
        _allowMaster.value = value
    }

    fun setCustomRulesEnabled(value: Boolean) {
        prefs.edit().putBoolean(KEY_CUSTOM_ENABLED, value).apply()
        _customRulesEnabled.value = value
    }

    fun setWhitelistEnabled(value: Boolean) {
        prefs.edit().putBoolean(KEY_WHITELIST_ENABLED, value).apply()
        _whitelistEnabled.value = value
    }

    fun setRateLimitPerSecond(value: Int) {
        val safe = value.coerceIn(0, 100_000)
        prefs.edit().putInt(KEY_RATE_PER_SECOND, safe).apply()
        _rateLimitPerSecond.value = safe
    }

    fun setRateLimitPerMinute(value: Int) {
        val safe = value.coerceIn(0, 1_000_000)
        prefs.edit().putInt(KEY_RATE_PER_MINUTE, safe).apply()
        _rateLimitPerMinute.value = safe
    }

    fun setFilterMode(value: FilterMode) {
        prefs.edit().putString(KEY_FILTER_MODE, value.name).apply()
        _filterMode.value = value
    }

    fun setSelectedPackages(value: Set<String>) {
        prefs.edit().putStringSet(KEY_SELECTED, value).apply()
        _selectedPackages.value = value
    }

    fun setCustomRules(value: String) {
        prefs.edit().putString(KEY_CUSTOM_RULES, value).apply()
        _customRules.value = value
    }

    fun setWhitelist(value: String) {
        prefs.edit().putString(KEY_WHITELIST, value).apply()
        _whitelist.value = value
    }

    fun setDnsUpstream(value: String) {
        prefs.edit().putString(KEY_DNS, value).apply()
        _dnsUpstream.value = value
    }

    fun setBlockResponse(value: BlockResponse) {
        prefs.edit().putString(KEY_BLOCK_RESPONSE, value.name).apply()
        _blockResponse.value = value
    }

    fun setThemeMode(value: ThemeMode) {
        prefs.edit().putString(KEY_THEME, value.name).apply()
        _themeMode.value = value
    }

    fun setAutoUpdate(value: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_UPDATE, value).apply()
        _autoUpdate.value = value
    }

    fun setStrongMode(value: Boolean) {
        prefs.edit().putBoolean(KEY_STRONG_MODE, value).apply()
        _strongMode.value = value
    }

    fun setCompatMode(value: Boolean) {
        prefs.edit().putBoolean(KEY_COMPAT_MODE, value).apply()
        _compatMode.value = value
    }

    fun setUpstream(type: UpstreamType, host: String, port: Int) {
        prefs.edit()
            .putString(KEY_UPSTREAM_TYPE, type.name)
            .putString(KEY_UPSTREAM_HOST, host)
            .putInt(KEY_UPSTREAM_PORT, port)
            .apply()
        _upstreamType.value = type
        _upstreamHost.value = host
        _upstreamPort.value = port
    }

    fun upstreamProxy(): UpstreamProxy =
        UpstreamProxy(_upstreamType.value, _upstreamHost.value, _upstreamPort.value)

    fun setLastRuleUpdate(value: Long) {
        prefs.edit().putLong(KEY_LAST_UPDATE, value).apply()
        _lastRuleUpdate.value = value
    }

    fun groupEnabled(groupId: String, defaultEnabled: Boolean): Boolean =
        prefs.getBoolean("group_$groupId", defaultEnabled)

    fun setGroupEnabled(groupId: String, enabled: Boolean) {
        prefs.edit().putBoolean("group_$groupId", enabled).apply()
    }

    /** 当前设置的完整快照，用于导出备份。 */
    fun snapshot(now: Long = System.currentTimeMillis()): BackupPayload {
        val groups = prefs.all.entries
            .filter { it.key.startsWith("group_") && it.value is Boolean }
            .associate { it.key.removePrefix("group_") to it.value as Boolean }
        return BackupPayload(
            schema = BackupPayload.SCHEMA_VERSION,
            exportedAt = now,
            selectedPackages = _selectedPackages.value.toList().sorted(),
            customRules = _customRules.value,
            whitelist = _whitelist.value,
            dnsUpstream = _dnsUpstream.value,
            blockResponse = _blockResponse.value.name,
            themeMode = _themeMode.value.name,
            filterMode = _filterMode.value.name,
            upstreamType = _upstreamType.value.name,
            upstreamHost = _upstreamHost.value,
            upstreamPort = _upstreamPort.value,
            skipEnabled = _skipEnabled.value,
            listenRewardGuard = _listenRewardGuard.value,
            longPressIdentify = _longPressIdentify.value,
            autoUpdate = _autoUpdate.value,
            strongMode = _strongMode.value,
            compatMode = _compatMode.value,
            backgroundResident = _backgroundResident.value,
            memorySaver = _memorySaver.value,
            appSource = _appSource.value,
            blockMaster = _blockMaster.value,
            allowMaster = _allowMaster.value,
            customRulesEnabled = _customRulesEnabled.value,
            whitelistEnabled = _whitelistEnabled.value,
            rateLimitPerSecond = _rateLimitPerSecond.value,
            rateLimitPerMinute = _rateLimitPerMinute.value,
            groups = groups
        )
    }

    /**
     * 用备份覆盖当前设置。无法识别的枚举值回退到默认值，端口越界会被夹到合法范围。
     * 返回实际写入的字段数，便于界面提示。
     */
    fun restore(payload: BackupPayload): Int {
        val selected = payload.selectedPackages.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val block = runCatching { BlockResponse.valueOf(payload.blockResponse) }.getOrDefault(BlockResponse.NXDOMAIN)
        val theme = runCatching { ThemeMode.valueOf(payload.themeMode) }.getOrDefault(ThemeMode.SYSTEM)
        val filter = runCatching { FilterMode.valueOf(payload.filterMode) }.getOrDefault(FilterMode.SELECTED)
        val upstream = runCatching { UpstreamType.valueOf(payload.upstreamType) }.getOrDefault(UpstreamType.DIRECT)
        val port = payload.upstreamPort.coerceIn(1, 65535)
        val host = payload.upstreamHost.trim().ifBlank { "127.0.0.1" }
        val dns = payload.dnsUpstream.trim().ifBlank { "223.5.5.5" }

        val editor = prefs.edit()
            .putStringSet(KEY_SELECTED, selected)
            .putString(KEY_CUSTOM_RULES, payload.customRules)
            .putString(KEY_WHITELIST, payload.whitelist)
            .putString(KEY_DNS, dns)
            .putString(KEY_BLOCK_RESPONSE, block.name)
            .putString(KEY_THEME, theme.name)
            .putString(KEY_FILTER_MODE, filter.name)
            .putString(KEY_UPSTREAM_TYPE, upstream.name)
            .putString(KEY_UPSTREAM_HOST, host)
            .putInt(KEY_UPSTREAM_PORT, port)
            .putBoolean(KEY_SKIP, payload.skipEnabled)
            .putBoolean(KEY_LISTEN_GUARD, payload.listenRewardGuard)
            .putBoolean(KEY_LONG_PRESS, payload.longPressIdentify)
            .putBoolean(KEY_AUTO_UPDATE, payload.autoUpdate)
            .putBoolean(KEY_STRONG_MODE, payload.strongMode)
            .putBoolean(KEY_COMPAT_MODE, payload.compatMode)
            .putBoolean(KEY_BACKGROUND_RESIDENT, payload.backgroundResident)
            .putBoolean(KEY_MEMORY_SAVER, payload.memorySaver)
            .putBoolean(KEY_APP_SOURCE, payload.appSource)
            .putBoolean(KEY_BLOCK_MASTER, payload.blockMaster)
            .putBoolean(KEY_ALLOW_MASTER, payload.allowMaster)
            .putBoolean(KEY_CUSTOM_ENABLED, payload.customRulesEnabled)
            .putBoolean(KEY_WHITELIST_ENABLED, payload.whitelistEnabled)
            .putInt(KEY_RATE_PER_SECOND, payload.rateLimitPerSecond.coerceIn(0, 100_000))
            .putInt(KEY_RATE_PER_MINUTE, payload.rateLimitPerMinute.coerceIn(0, 1_000_000))
        payload.groups.forEach { (id, enabled) ->
            if (id.isNotBlank()) editor.putBoolean("group_$id", enabled)
        }
        editor.apply()

        _selectedPackages.value = selected
        _customRules.value = payload.customRules
        _whitelist.value = payload.whitelist
        _dnsUpstream.value = dns
        _blockResponse.value = block
        _themeMode.value = theme
        _filterMode.value = filter
        _upstreamType.value = upstream
        _upstreamHost.value = host
        _upstreamPort.value = port
        _skipEnabled.value = payload.skipEnabled
        _listenRewardGuard.value = payload.listenRewardGuard
        _longPressIdentify.value = payload.longPressIdentify
        _autoUpdate.value = payload.autoUpdate
        _strongMode.value = payload.strongMode
        _compatMode.value = payload.compatMode
        _backgroundResident.value = payload.backgroundResident
        _memorySaver.value = payload.memorySaver
        _appSource.value = payload.appSource
        _blockMaster.value = payload.blockMaster
        _allowMaster.value = payload.allowMaster
        _customRulesEnabled.value = payload.customRulesEnabled
        _whitelistEnabled.value = payload.whitelistEnabled
        _rateLimitPerSecond.value = payload.rateLimitPerSecond.coerceIn(0, 100_000)
        _rateLimitPerMinute.value = payload.rateLimitPerMinute.coerceIn(0, 1_000_000)
        return 25 + payload.groups.size
    }

    companion object {
        const val DEFAULT_APP = "com.dragon.read"
        private const val KEY_SKIP = "skip_enabled"
        private const val KEY_LISTEN_GUARD = "listen_reward_guard"
        private const val KEY_LONG_PRESS = "long_press_identify"
        private const val KEY_BACKGROUND_RESIDENT = "background_resident"
        private const val KEY_MEMORY_SAVER = "memory_saver"
        private const val KEY_APP_SOURCE = "app_source"
        private const val KEY_FILTER_MODE = "filter_mode"
        private const val KEY_SELECTED = "selected_packages"
        private const val KEY_CUSTOM_RULES = "custom_rules"
        private const val KEY_WHITELIST = "whitelist"
        private const val KEY_DNS = "dns_upstream"
        private const val KEY_BLOCK_RESPONSE = "block_response"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_AUTO_UPDATE = "auto_update"
        private const val KEY_STRONG_MODE = "strong_mode"
        private const val KEY_COMPAT_MODE = "compat_mode"
        private const val KEY_UPSTREAM_TYPE = "upstream_type"
        private const val KEY_UPSTREAM_HOST = "upstream_host"
        private const val KEY_UPSTREAM_PORT = "upstream_port"
        private const val KEY_LAST_UPDATE = "last_rule_update"
        private const val KEY_BLOCK_MASTER = "block_master"
        private const val KEY_ALLOW_MASTER = "allow_master"
        private const val KEY_CUSTOM_ENABLED = "custom_rules_enabled"
        private const val KEY_WHITELIST_ENABLED = "whitelist_enabled"
        private const val KEY_RATE_PER_SECOND = "rate_limit_per_second"
        private const val KEY_RATE_PER_MINUTE = "rate_limit_per_minute"
    }
}
