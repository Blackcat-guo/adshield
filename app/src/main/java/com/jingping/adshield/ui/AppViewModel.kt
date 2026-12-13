package com.jingping.adshield.ui

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jingping.adshield.AppGraph
import com.jingping.adshield.core.AdAppClassifier
import com.jingping.adshield.core.AppCategory
import com.jingping.adshield.core.AppOrigin
import com.jingping.adshield.core.AppRef
import com.jingping.adshield.core.AppRuleDigest
import com.jingping.adshield.core.AppRules
import com.jingping.adshield.core.AppSignal
import com.jingping.adshield.core.AppUsageStat
import com.jingping.adshield.core.DomainClass
import com.jingping.adshield.core.DomainClassifier
import com.jingping.adshield.core.DomainUsage
import com.jingping.adshield.core.ListeningRewardGuard
import com.jingping.adshield.core.RuleGroup
import com.jingping.adshield.core.RuleStats
import com.jingping.adshield.core.SkipMatcher
import com.jingping.adshield.core.UiNodeSnapshot
import com.jingping.adshield.data.BackupCodec
import com.jingping.adshield.data.BackupPayload
import com.jingping.adshield.data.BlockLog
import com.jingping.adshield.data.BlockResponse
import com.jingping.adshield.data.FilterMode
import com.jingping.adshield.data.MemoryFormat
import com.jingping.adshield.data.MemorySnapshot
import com.jingping.adshield.data.RuleRepository
import com.jingping.adshield.data.StatsStore
import com.jingping.adshield.data.ThemeMode
import com.jingping.adshield.data.TrafficAction
import com.jingping.adshield.data.TrafficSnapshot
import com.jingping.adshield.data.UpstreamType
import com.jingping.adshield.util.DiagnosticsExporter
import com.jingping.adshield.util.RuleExporter
import com.jingping.adshield.util.VpnController
import com.jingping.adshield.vpn.VpnState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class InstalledApp(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    val hasLaunchIntent: Boolean = true,
    val hasInternet: Boolean = true,
    val recommended: Boolean = false,
    val category: String = "",
    val reason: String = ""
)

data class RuleGroupUi(
    val id: String,
    val name: String,
    val description: String,
    val enabled: Boolean,
    val ruleCount: Int
)

data class RuleTestResult(val domain: String, val blocked: Boolean, val rule: String)

/** 一个可被识别/管理的域名或 IP 条目。 */
data class DomainEntry(
    val domain: String,
    val blocked: Boolean,
    val source: String,
    val count: Int
)

data class HealthItem(val title: String, val ok: Boolean, val detail: String)

data class HealthReport(
    val items: List<HealthItem> = emptyList(),
    val tests: List<RuleTestResult> = emptyList()
)

data class AppUiState(
    val vpnRunning: Boolean = false,
    val pausedUntil: Long = 0L,
    val skipEnabled: Boolean = true,
    val listenRewardGuard: Boolean = true,
    val longPressIdentify: Boolean = true,
    val appSource: Boolean = true,
    val filterMode: FilterMode = FilterMode.SELECTED,
    val selectedPackages: Set<String> = setOf("com.dragon.read"),
    val groups: List<RuleGroupUi> = emptyList(),
    val blockMaster: Boolean = true,
    val allowMaster: Boolean = true,
    val customRulesEnabled: Boolean = true,
    val whitelistEnabled: Boolean = true,
    val rateLimitPerSecond: Int = 0,
    val rateLimitPerMinute: Int = 0,
    val customRules: String = "",
    val customDomains: List<String> = emptyList(),
    val whitelist: String = "",
    val whitelistDomains: List<String> = emptyList(),
    val dnsUpstream: String = "223.5.5.5",
    val blockResponse: BlockResponse = BlockResponse.NXDOMAIN,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val autoUpdate: Boolean = false,
    val strongMode: Boolean = false,
    val compatMode: Boolean = false,
    val backgroundResident: Boolean = true,
    val memorySaver: Boolean = true,
    val memory: MemorySnapshot = MemorySnapshot(),
    val otherVpnActive: Boolean = false,
    val upstreamType: UpstreamType = UpstreamType.DIRECT,
    val upstreamHost: String = "127.0.0.1",
    val upstreamPort: Int = 7890,
    val todayBlocked: Int = 0,
    val totalBlocked: Int = 0,
    val totalSkipped: Int = 0,
    val logs: List<BlockLog> = emptyList(),
    val topDomains: List<Pair<String, Int>> = emptyList(),
    val ruleUsages: List<DomainUsage> = emptyList(),
    val appStats: List<AppUsageStat> = emptyList(),
    val appCategories: List<Pair<String, List<DomainUsage>>> = emptyList(),
    val domainClasses: List<Pair<String, List<DomainUsage>>> = emptyList(),
    val traffic: TrafficSnapshot = TrafficSnapshot(),
    val hourlyTraffic: List<Int> = emptyList(),
    val hourlyBlocked: List<Int> = emptyList(),
    /** 识别加速缓存规模，设置页用来展示“同一域名只算一次”的效果。 */
    val cacheStats: String = "",
    val accessibilityEnabled: Boolean = false,
    val installedApps: List<InstalledApp> = emptyList(),
    val lastRuleUpdate: Long = 0L,
    val ruleTotal: Int = 0,
    val message: String? = null
)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val settings = AppGraph.settings
    private val stats: StatsStore = AppGraph.stats
    private val repository: RuleRepository = AppGraph.rules

    private val _state = MutableStateFlow(AppUiState())
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    private val _health = MutableStateFlow(HealthReport())
    val health: StateFlow<HealthReport> = _health.asStateFlow()

    init {
        collectSettings()
        collectStats()
        AppGraph.memory.start()
        viewModelScope.launch {
            repository.loadBuiltin()
            refreshGroups()
        }
        refreshAccessibility()
        loadInstalledApps()
        refreshVpnConflict()
    }

    private fun collectSettings() {
        viewModelScope.launch { settings.skipEnabled.collect { v -> _state.update { it.copy(skipEnabled = v) } } }
        viewModelScope.launch { settings.listenRewardGuard.collect { v -> _state.update { it.copy(listenRewardGuard = v) } } }
        viewModelScope.launch { settings.longPressIdentify.collect { v -> _state.update { it.copy(longPressIdentify = v) } } }
        viewModelScope.launch { settings.appSource.collect { v -> _state.update { it.copy(appSource = v) } } }
        viewModelScope.launch { settings.filterMode.collect { v -> _state.update { it.copy(filterMode = v) } } }
        viewModelScope.launch { settings.selectedPackages.collect { v -> _state.update { it.copy(selectedPackages = v) } } }
        viewModelScope.launch { settings.blockMaster.collect { v -> _state.update { it.copy(blockMaster = v) } } }
        viewModelScope.launch { settings.allowMaster.collect { v -> _state.update { it.copy(allowMaster = v) } } }
        viewModelScope.launch { settings.customRulesEnabled.collect { v -> _state.update { it.copy(customRulesEnabled = v) } } }
        viewModelScope.launch { settings.whitelistEnabled.collect { v -> _state.update { it.copy(whitelistEnabled = v) } } }
        viewModelScope.launch { settings.rateLimitPerSecond.collect { v -> _state.update { it.copy(rateLimitPerSecond = v) } } }
        viewModelScope.launch { settings.rateLimitPerMinute.collect { v -> _state.update { it.copy(rateLimitPerMinute = v) } } }
        viewModelScope.launch {
            settings.customRules.collect { v ->
                _state.update { it.copy(customRules = v, customDomains = domainsOf(v)) }
            }
        }
        viewModelScope.launch {
            settings.whitelist.collect { v ->
                _state.update { it.copy(whitelist = v, whitelistDomains = domainsOf(v)) }
            }
        }
        viewModelScope.launch { settings.dnsUpstream.collect { v -> _state.update { it.copy(dnsUpstream = v) } } }
        viewModelScope.launch { settings.blockResponse.collect { v -> _state.update { it.copy(blockResponse = v) } } }
        viewModelScope.launch { settings.themeMode.collect { v -> _state.update { it.copy(themeMode = v) } } }
        viewModelScope.launch { settings.autoUpdate.collect { v -> _state.update { it.copy(autoUpdate = v) } } }
        viewModelScope.launch { settings.strongMode.collect { v -> _state.update { it.copy(strongMode = v) } } }
        viewModelScope.launch { settings.compatMode.collect { v -> _state.update { it.copy(compatMode = v) } } }
        viewModelScope.launch { settings.backgroundResident.collect { v -> _state.update { it.copy(backgroundResident = v) } } }
        viewModelScope.launch { settings.memorySaver.collect { v -> _state.update { it.copy(memorySaver = v) } } }
        viewModelScope.launch { settings.upstreamType.collect { v -> _state.update { it.copy(upstreamType = v) } } }
        viewModelScope.launch { settings.upstreamHost.collect { v -> _state.update { it.copy(upstreamHost = v) } } }
        viewModelScope.launch { settings.upstreamPort.collect { v -> _state.update { it.copy(upstreamPort = v) } } }
        viewModelScope.launch { settings.lastRuleUpdate.collect { v -> _state.update { it.copy(lastRuleUpdate = v) } } }
        viewModelScope.launch {
            VpnState.running.collect { v ->
                _state.update { it.copy(vpnRunning = v) }
                refreshVpnConflict()
            }
        }
        viewModelScope.launch { VpnState.pausedUntil.collect { v -> _state.update { it.copy(pausedUntil = v) } } }
    }

    private fun collectStats() {
        viewModelScope.launch { stats.todayBlocked.collect { v -> _state.update { it.copy(todayBlocked = v) } } }
        viewModelScope.launch { stats.totalBlocked.collect { v -> _state.update { it.copy(totalBlocked = v) } } }
        viewModelScope.launch { stats.totalSkipped.collect { v -> _state.update { it.copy(totalSkipped = v) } } }
        viewModelScope.launch {
            stats.logs.collect { logs ->
                val counts = logs.filter { it.kind == "BLOCK" }.groupingBy { it.title }.eachCount()
                val top = counts.entries.sortedByDescending { it.value }.take(5).map { (domain, count) -> domain to count }
                _state.update {
                    it.copy(logs = logs, topDomains = top, hourlyBlocked = stats.hourlyBlocked(CHART_HOURS))
                }
                refreshUsageStats()
            }
        }
        viewModelScope.launch {
            AppGraph.traffic.snapshot.collect { snapshot ->
                _state.update {
                    it.copy(
                        traffic = snapshot,
                        hourlyTraffic = AppGraph.traffic.hourlyRequests(CHART_HOURS)
                    )
                }
                refreshUsageStats()
            }
        }
        viewModelScope.launch {
            AppGraph.memory.snapshot.collect { snapshot ->
                _state.update { it.copy(memory = snapshot) }
            }
        }
    }

    private fun refreshGroups() {
        val groups = repository.allGroupsForUi().map { g: RuleGroup ->
            RuleGroupUi(
                id = g.id,
                name = g.name,
                description = g.description,
                enabled = settings.groupEnabled(g.id, g.defaultEnabled),
                ruleCount = g.rules.size
            )
        }
        val total = repository.engine.value.ruleCount
        _state.update { it.copy(groups = groups, ruleTotal = total) }
    }

    /**
     * 汇总规则使用情况：把实时流量与拦截日志聚合成带归属应用的 [DomainUsage]，
     * 再派生出按应用、按应用类的统计，供规则页排序与分组展示。
     *
     * 只做只读聚合，不修改任何规则；拦截日志补足实时窗口之外的命中。
     */
    fun refreshUsageStats() {
        val usages = buildUsages()
        val byPackage = _state.value.installedApps.associate { app ->
            app.packageName to runCatching { AppCategory.valueOf(app.category) }
                .getOrDefault(AppCategory.UNKNOWN)
        }
        _state.update {
            it.copy(
                ruleUsages = usages,
                appStats = RuleStats.apps(usages) { pkg -> byPackage[pkg] ?: AppCategory.UNKNOWN },
                appCategories = RuleStats.groupByCategory(usages) { pkg ->
                    RuleStats.categoryLabel(byPackage[pkg] ?: AppCategory.UNKNOWN)
                },
                domainClasses = RuleStats.groupByDomainClass(usages),
                cacheStats = "分类缓存 " + DomainClassifier.cacheSize +
                    " 条 · 归因缓存 " + AppGraph.resolveCacheSize + " 条"
            )
        }
    }

    private fun buildUsages(): List<DomainUsage> {
        val acc = LinkedHashMap<String, UsageAccumulator>()

        // 实时流量：带来源应用归属，能反映当前实际使用的域名。
        _state.value.traffic.events.forEach { event ->
            val key = event.host.lowercase()
            if (key.isBlank()) return@forEach
            val entry = acc.getOrPut(key) { UsageAccumulator(domain = event.host) }
            entry.classifyIfUnknown()
            entry.count += 1
            if (event.action == TrafficAction.BLOCKED) entry.blockedCount += 1 else entry.allowedCount += 1
            if (event.time > entry.lastSeen) entry.lastSeen = event.time
            entry.app = entry.app ?: event.app
            entry.source = "实时流量"
        }

        // 拦截日志：补足实时列表已清空的域名，便于回看使用情况。
        _state.value.logs.filter { it.kind == "BLOCK" }.forEach { log ->
            val key = log.title.lowercase()
            if (key.isBlank()) return@forEach
            val entry = acc.getOrPut(key) { UsageAccumulator(domain = log.title) }
            entry.classifyIfUnknown()
            entry.count += 1
            entry.blockedCount += 1
            if (log.time > entry.lastSeen) entry.lastSeen = log.time
            if (entry.app == null) entry.source = "拦截记录"
        }

        return acc.values.map { it.toUsage() }
    }

    private class UsageAccumulator(domain: String) {
        val domain: String = domain
        var count: Int = 0
        var blockedCount: Int = 0
        var allowedCount: Int = 0
        var source: String = "拦截记录"
        var lastSeen: Long = 0L
        var app: AppRef? = null
        var domainClass: DomainClass = DomainClass.OTHER

        /** 来源应用未知时，用域名特征判定业务大类，仍能按类分组展示。 */
        fun classifyIfUnknown() {
            if (domainClass == DomainClass.OTHER) {
                domainClass = DomainClassifier.classify(domain)
            }
        }

        fun toUsage(): DomainUsage = DomainUsage(
            domain = domain,
            count = count,
            blockedCount = blockedCount,
            allowedCount = allowedCount,
            source = source,
            lastSeen = lastSeen,
            app = app,
            domainClass = domainClass
        )
    }

    fun setSkipEnabled(value: Boolean) {
        settings.setSkipEnabled(value)
    }

    fun setListenRewardGuard(value: Boolean) {
        settings.setListenRewardGuard(value)
        repository.rebuild()
        refreshGroups()
    }

    fun setLongPressIdentify(value: Boolean) {
        settings.setLongPressIdentify(value)
    }

    fun setAppSource(value: Boolean) {
        settings.setAppSource(value)
    }

    fun setBackgroundResident(value: Boolean) {
        settings.setBackgroundResident(value)
    }

    fun setMemorySaver(value: Boolean) {
        settings.setMemorySaver(value)
    }

    /**
     * 汇总某个应用在实时列表里出现过的域名与命中规则。
     *
     * 只在用户点开详情时计算，避免实时列表刷新时反复匹配规则。
     */
    fun digestFor(app: AppRef): AppRuleDigest = AppRules.digest(
        app = app,
        events = _state.value.traffic.events,
        customRules = settings.customRules.value,
        whitelist = settings.whitelist.value
    )

    /** 立即释放可回收缓存并重新采样，返回一句可直接展示的反馈。 */
    fun releaseMemoryNow(): String {
        val removed = AppGraph.releaseMemory(true)
        val snapshot = AppGraph.memory.sample()
        return if (removed > 0) {
            "已清理 " + removed + " 条缓存，当前占用 " + MemoryFormat.mb(snapshot.pssMb)
        } else {
            "当前占用 " + MemoryFormat.mb(snapshot.pssMb) + "，暂无可清理缓存"
        }
    }

    /** 暂停/恢复实时列表刷新；采集仍在后台继续，恢复后一次性补齐。 */
    fun toggleTrafficPause() {
        val store = AppGraph.traffic
        store.setPaused(!store.snapshot.value.paused)
    }

    fun clearTraffic() {
        AppGraph.traffic.clear()
    }

    /** 设置页“保护自检”：关键域是否被误拦、奖励界面是否会被自动点掉。 */
    fun checkListenRewardGuard(): String {
        if (!settings.listenRewardGuard.value) return "未开启听书收益保护"
        val engine = repository.engine.value
        val blocked = ListeningRewardGuard.criticalHosts.filter { engine.match(it).blocked }
        if (blocked.isNotEmpty()) {
            return "保护未生效：" + blocked.joinToString("、") + " 仍被拦截"
        }
        val matcher = SkipMatcher(rewardGuard = { true })
        val sample = listOf(
            UiNodeSnapshot(text = "看视频得金币"),
            UiNodeSnapshot(text = "跳过广告", clickable = true)
        )
        if (matcher.decide(ListeningRewardGuard.TARGET_PACKAGE, sample) != null) {
            return "奖励流程避让未生效：请反馈此问题"
        }
        return "保护已生效：番茄业务域已放行，奖励界面不会被自动跳过"
    }

    fun setFilterMode(mode: FilterMode) = settings.setFilterMode(mode)

    fun toggleApp(packageName: String) {
        val current = settings.selectedPackages.value.toMutableSet()
        if (!current.add(packageName)) current.remove(packageName)
        settings.setSelectedPackages(current)
    }

    /** 一键只选中分类器推荐的广告应用，并切换到“仅选中”模式。返回选中的应用数。 */
    fun autoSelectAdApps(): Int {
        val targets = _state.value.installedApps
            .filter { it.recommended }
            .map { it.packageName }
            .toSet()
        if (targets.isEmpty()) return 0
        settings.setSelectedPackages(targets)
        settings.setFilterMode(FilterMode.SELECTED)
        return targets.size
    }

    fun clearSelectedApps() {
        settings.setSelectedPackages(emptySet())
        settings.setFilterMode(FilterMode.SELECTED)
    }

    /** 用当前规则引擎测试单个域名，供规则页的“域名测试”使用。 */
    fun testDomain(domain: String): RuleTestResult {
        val normalized = normalizeTestDomain(domain)
        if (normalized.isBlank()) return RuleTestResult("", false, "请输入域名")
        val result = repository.engine.value.match(normalized)
        return RuleTestResult(
            domain = normalized,
            blocked = result.blocked,
            rule = result.rule?.let { it.groupId + " · " + it.pattern } ?: "未命中"
        )
    }

    private fun normalizeTestDomain(input: String): String =
        input.trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore(':')
            .lowercase()

    fun decodeBackup(text: String): BackupPayload? = BackupCodec.decode(text)

    fun backupJson(): String = BackupCodec.encode(settings.snapshot())

    fun writeBackup(context: Context, uri: Uri, onDone: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val message = runCatching {
                val text = backupJson()
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(text) }
                    ?: error("无法写入文件")
                "设置备份已导出"
            }.getOrElse { "导出失败，请换个位置再试" }
            withContext(Dispatchers.Main) { onDone(message) }
        }
    }

    fun readBackup(context: Context, uri: Uri, onDone: (String?) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            withContext(Dispatchers.Main) { onDone(text) }
        }
    }

    /** 应用备份并重建规则引擎；返回写入的字段数。 */
    fun applyBackup(payload: BackupPayload): Int {
        val count = settings.restore(payload)
        repository.rebuild()
        refreshGroups()
        return count
    }

    fun setGroupEnabled(id: String, enabled: Boolean) {
        settings.setGroupEnabled(id, enabled)
        repository.rebuild()
        refreshGroups()
    }

    fun saveCustomRules(text: String) {
        settings.setCustomRules(text)
        repository.rebuild()
        refreshGroups()
    }

    fun saveWhitelist(text: String) {
        settings.setWhitelist(text)
        repository.rebuild()
    }

    /** 展示识别到的域名/IP：拦截日志中的域名、自定义规则与白名单条目。 */
    fun domainEntries(): List<DomainEntry> {
        val customDomains = settings.customRules.value.lines()
            .mapNotNull { parseDomainLine(it) }
            .map { it.lowercase() }
            .toSet()
        val whitelistDomains = settings.whitelist.value.lines()
            .mapNotNull { parseDomainLine(it) }
            .map { it.lowercase() }
            .toSet()
        val observed = _state.value.logs
            .filter { it.kind == "BLOCK" }
            .groupingBy { it.title }
            .eachCount()
            .entries
            .sortedByDescending { it.value }

        val result = LinkedHashMap<String, DomainEntry>()
        observed.forEach { (domain, count) ->
            val key = domain.lowercase()
            val source = when {
                key in whitelistDomains -> "白名单"
                key in customDomains -> "自定义规则"
                else -> "拦截记录"
            }
            val blocked = key !in whitelistDomains
            result[domain] = DomainEntry(domain, blocked, source, count)
        }
        customDomains.forEach { domain ->
            if (result.keys.none { it.equals(domain, ignoreCase = true) }) {
                result[domain] = DomainEntry(domain, true, "自定义规则", 0)
            }
        }
        whitelistDomains.forEach { domain ->
            if (result.keys.none { it.equals(domain, ignoreCase = true) }) {
                result[domain] = DomainEntry(domain, false, "白名单", 0)
            }
        }
        return result.values.toList()
    }

    /** 指定某个域名/IP 是拦截还是放行；两边同时清理，避免白名单与黑名单冲突。 */
    fun setDomainAllowed(domain: String, allowed: Boolean) {
        val target = domain.trim().lowercase()
        if (target.isBlank()) return
        val custom = filterDomain(settings.customRules.value, target)
        val whitelist = filterDomain(settings.whitelist.value, target)
        if (allowed) {
            settings.setWhitelist(appendDomain(whitelist, target))
        } else {
            settings.setCustomRules(appendDomain(custom, target))
        }
        repository.rebuild()
        refreshGroups()
    }

    fun removeDomain(domain: String) {
        val target = domain.trim().lowercase()
        if (target.isBlank()) return
        settings.setCustomRules(filterDomain(settings.customRules.value, target))
        settings.setWhitelist(filterDomain(settings.whitelist.value, target))
        repository.rebuild()
        refreshGroups()
    }

    /**
     * 批量拦截：把一批域名写入自定义规则，同时从白名单移除，避免两边冲突。
     * 返回实际写入的数量；用于规则页“按应用 / 按应用类 / 按域名大类”一键拦截。
     */
    fun blockDomains(domains: List<String>): Int {
        val targets = domains.map { it.trim().lowercase() }.filter { it.isNotBlank() }.toSet()
        if (targets.isEmpty()) return 0
        var custom = settings.customRules.value
        var whitelist = settings.whitelist.value
        targets.forEach { domain ->
            whitelist = filterDomain(whitelist, domain)
            custom = appendDomain(custom, domain)
        }
        settings.setCustomRules(custom)
        settings.setWhitelist(whitelist)
        repository.rebuild()
        refreshGroups()
        return targets.size
    }

    /** 批量放行：把一批域名写入白名单，同时从自定义规则移除。返回实际写入的数量。 */
    fun allowDomains(domains: List<String>): Int {
        val targets = domains.map { it.trim().lowercase() }.filter { it.isNotBlank() }.toSet()
        if (targets.isEmpty()) return 0
        var custom = settings.customRules.value
        var whitelist = settings.whitelist.value
        targets.forEach { domain ->
            custom = filterDomain(custom, domain)
            whitelist = appendDomain(whitelist, domain)
        }
        settings.setCustomRules(custom)
        settings.setWhitelist(whitelist)
        repository.rebuild()
        refreshGroups()
        return targets.size
    }

    /** 拦截某个来源应用下所有已识别到的域名，返回写入数量。 */
    fun blockDomainsOfApp(app: AppRef): Int =
        blockDomains(_state.value.ruleUsages.filter { it.app?.packageName == app.packageName }.map { it.domain })

    /** 放行某个来源应用下所有已识别到的域名，返回写入数量。 */
    fun allowDomainsOfApp(app: AppRef): Int =
        allowDomains(_state.value.ruleUsages.filter { it.app?.packageName == app.packageName }.map { it.domain })

    /** 按分组标签（应用类或域名大类）批量拦截，返回写入数量。 */
    fun blockDomainsOfGroup(label: String): Int {
        val domains = domainListOfGroup(label)
        return if (domains.isEmpty()) 0 else blockDomains(domains)
    }

    /** 按分组标签（应用类或域名大类）批量放行，返回写入数量。 */
    fun allowDomainsOfGroup(label: String): Int {
        val domains = domainListOfGroup(label)
        return if (domains.isEmpty()) 0 else allowDomains(domains)
    }

    /** 取分组标签下的域名列表，优先按应用类，其次按域名大类。 */
    fun domainListOfGroup(label: String): List<String> {
        val byApp = _state.value.appCategories.firstOrNull { it.first == label }
        if (byApp != null) return byApp.second.map { it.domain }
        val byClass = _state.value.domainClasses.firstOrNull { it.first == label }
        return byClass?.second?.map { it.domain } ?: emptyList()
    }

    /** 拦截总开关：关掉后内置、听书保护与自定义规则全部停用，只保留白名单。 */
    fun setBlockMaster(enabled: Boolean) {
        settings.setBlockMaster(enabled)
        repository.rebuild()
        refreshGroups()
    }

    /** 放行总开关：关掉后白名单不再参与匹配，命中的域名一律按规则处理。 */
    fun setAllowMaster(enabled: Boolean) {
        settings.setAllowMaster(enabled)
        repository.rebuild()
        refreshGroups()
    }

    fun setCustomRulesEnabled(enabled: Boolean) {
        settings.setCustomRulesEnabled(enabled)
        repository.rebuild()
        refreshGroups()
    }

    fun setWhitelistEnabled(enabled: Boolean) {
        settings.setWhitelistEnabled(enabled)
        repository.rebuild()
        refreshGroups()
    }

    /** 请求限流：0 表示该档不限；改完立刻清空窗口，避免旧计数继续拦新请求。 */
    fun setRateLimit(perSecond: Int, perMinute: Int) {
        settings.setRateLimitPerSecond(perSecond)
        settings.setRateLimitPerMinute(perMinute)
        AppGraph.rateLimiter.reset()
    }

    /** 勾选/取消某个域名的拦截；勾选即写入自定义规则并从白名单移除。 */
    fun setCustomDomain(domain: String, selected: Boolean) {
        val target = domain.trim().lowercase()
        if (target.isBlank()) return
        if (selected) {
            settings.setWhitelist(filterDomain(settings.whitelist.value, target))
            settings.setCustomRules(appendDomain(settings.customRules.value, target))
        } else {
            settings.setCustomRules(filterDomain(settings.customRules.value, target))
        }
        repository.rebuild()
        refreshGroups()
    }

    /** 勾选/取消某个域名的放行；勾选即写入白名单并从自定义规则移除。 */
    fun setWhitelistDomain(domain: String, selected: Boolean) {
        val target = domain.trim().lowercase()
        if (target.isBlank()) return
        if (selected) {
            settings.setCustomRules(filterDomain(settings.customRules.value, target))
            settings.setWhitelist(appendDomain(settings.whitelist.value, target))
        } else {
            settings.setWhitelist(filterDomain(settings.whitelist.value, target))
        }
        repository.rebuild()
        refreshGroups()
    }

    /** 把文本规则里的有效域名抽出来，供多选列表展示。 */
    fun domainsOf(text: String): List<String> =
        text.lines().mapNotNull { parseDomainLine(it)?.lowercase() }.distinct().sorted()

    private fun parseDomainLine(line: String): String? {
        val token = line.trim().let {
            if (it.contains(' ')) it.substringAfterLast(' ') else it
        }
        val cleaned = token
            .removePrefix("@@")
            .removePrefix("||")
            .removeSuffix("^")
            .trim()
        return if (cleaned.isBlank() || cleaned.startsWith("#") || cleaned.startsWith("!")) null else cleaned
    }

    private fun filterDomain(text: String, target: String): String =
        text.lines()
            .filter { parseDomainLine(it)?.lowercase() != target }
            .joinToString("\n")
            .trim()

    private fun appendDomain(text: String, domain: String): String {
        val base = text.trim()
        return if (base.isBlank()) domain else base + "\n" + domain
    }

    fun setDnsUpstream(value: String) = settings.setDnsUpstream(value)

    fun setBlockResponse(value: BlockResponse) = settings.setBlockResponse(value)

    fun setThemeMode(value: ThemeMode) = settings.setThemeMode(value)

    fun setAutoUpdate(value: Boolean) = settings.setAutoUpdate(value)

    fun setStrongMode(value: Boolean) {
        settings.setStrongMode(value)
        if (VpnState.running.value) VpnController.restart(getApplication())
    }

    /** 兼容其他 VPN：开启后本应用不再启动 VPN，只保留无障碍跳过与规则导出。 */
    fun setCompatMode(value: Boolean) {
        settings.setCompatMode(value)
        if (value && VpnState.running.value) VpnController.stop(getApplication())
        refreshVpnConflict()
    }

    /** 检测是否有其他 VPN 正在占用系统唯一的 VPN 通道。 */
    fun refreshVpnConflict() {
        val context = getApplication<Application>()
        val active = runCatching {
            if (VpnState.running.value) {
                false
            } else {
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                cm?.allNetworks?.any { network ->
                    cm.getNetworkCapabilities(network)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
                } ?: false
            }
        }.getOrDefault(false)
        _state.update { it.copy(otherVpnActive = active) }
    }

    fun setUpstreamProxy(type: UpstreamType, host: String, port: Int) {
        val safePort = port.coerceIn(1, 65535)
        settings.setUpstream(type, host.trim(), safePort)
        if (VpnState.running.value) VpnController.restart(getApplication())
    }

    fun exportRules(context: Context, onDone: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val message = runCatching { RuleExporter.export(context) }.getOrDefault("导出失败：请稍后重试")
            withContext(Dispatchers.Main) { onDone(message) }
        }
    }

    fun importSubscription(context: Context, url: String, onDone: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val text = runCatching {
                val conn = java.net.URL(url).openConnection() as java.net.HttpURLConnection
                conn.connectTimeout = 15000
                conn.readTimeout = 30000
                conn.setRequestProperty("User-Agent", "AdShield/1.0 (Android)")
                conn.inputStream.bufferedReader().use { it.readText() }
            }.getOrNull()
            if (text.isNullOrBlank()) {
                withContext(Dispatchers.Main) { onDone("下载失败，请检查网络或规则地址") }
                return@launch
            }
            val count = repository.importFromText(text.take(4_000_000), "subscription")
            settings.setLastRuleUpdate(System.currentTimeMillis())
            refreshGroups()
            withContext(Dispatchers.Main) {
                onDone(if (count > 0) "已导入 $count 条规则" else "未识别到可用规则")
            }
        }
    }

    fun pauseFor(minutes: Int) = VpnState.pauseFor(minutes)

    fun clearLogs() = stats.clearLogs()

    fun refreshAccessibility() {
        _state.update { it.copy(accessibilityEnabled = isAccessibilityEnabled(getApplication())) }
    }

    fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val context = getApplication<Application>()
            val pm = context.packageManager
            val apps = runCatching {
                val signals = pm.getInstalledApplications(PackageManager.GET_META_DATA)
                    .asSequence()
                    .filter { it.packageName != context.packageName }
                    .map { info ->
                        AppSignal(
                            packageName = info.packageName,
                            label = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(info.packageName),
                            isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
                            hasLaunchIntent = runCatching { pm.getLaunchIntentForPackage(info.packageName) != null }.getOrDefault(false),
                            hasInternet = runCatching {
                                pm.checkPermission(Manifest.permission.INTERNET, info.packageName) == PackageManager.PERMISSION_GRANTED
                            }.getOrDefault(false)
                        )
                    }
                    .toList()
                val signalByPackage = signals.associateBy { it.packageName }
                AdAppClassifier.classify(signals).map { suggestion ->
                    val signal = signalByPackage[suggestion.packageName]
                    InstalledApp(
                        packageName = suggestion.packageName,
                        label = suggestion.label,
                        isSystem = signal?.isSystem == true,
                        hasLaunchIntent = signal?.hasLaunchIntent == true,
                        hasInternet = signal?.hasInternet == true,
                        recommended = suggestion.recommended,
                        category = suggestion.category.name,
                        reason = suggestion.reason
                    )
                }
                    .sortedWith(
                        compareByDescending<InstalledApp> { it.packageName == "com.dragon.read" }
                            .thenByDescending { it.recommended }
                            .thenBy { it.label }
                    )
            }.getOrDefault(emptyList())
            _state.update { it.copy(installedApps = apps) }
        }
    }

    fun buildHealthReport(context: Context): HealthReport {
        val items = ArrayList<HealthItem>()
        val vpn = VpnState.running.value
        items.add(HealthItem("DNS 防护已开启", vpn, if (vpn) "广告域名将在本机被拦截" else "需要在首页开启防护并授权 VPN"))
        val accessibility = isAccessibilityEnabled(context)
        items.add(HealthItem("广告跳过已开启", accessibility && settings.skipEnabled.value, if (accessibility) "无障碍服务已授权" else "请在系统设置 → 无障碍中开启「净屏 · 广告跳过」"))
        val strong = settings.strongMode.value
        items.add(HealthItem("强力模式（HTTP/HTTPS）", strong, if (strong) "本机代理已随防护启动" else "仅 DNS 拦截，可在设置中开启"))
        val fanqie = isPackageInstalled(context, "com.dragon.read")
        items.add(HealthItem("番茄小说已安装", fanqie, if (fanqie) "com.dragon.read" else "未检测到番茄小说"))
        val guard = settings.listenRewardGuard.value
        items.add(
            HealthItem(
                "听书收益保护",
                guard && fanqie,
                when {
                    !fanqie -> "未检测到番茄小说"
                    !guard -> "已关闭：看广告解锁听书时长/金币可能受影响"
                    else -> "业务域已放行，奖励界面不会自动跳过"
                }
            )
        )
        val ruleTotal = repository.engine.value.ruleCount
        items.add(HealthItem("规则已加载", ruleTotal > 0, "共 $ruleTotal 条生效域名规则"))

        val tests = ArrayList<RuleTestResult>()
        TEST_DOMAINS.forEach { domain ->
            val result = repository.engine.value.match(domain)
            tests.add(
                RuleTestResult(
                    domain = domain,
                    blocked = result.blocked,
                    rule = result.rule?.let { it.groupId + " · " + it.pattern } ?: "未命中"
                )
            )
        }
        val report = HealthReport(items, tests)
        _health.value = report
        return report
    }

    fun exportDiagnostics(context: Context, onDone: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val path = runCatching { DiagnosticsExporter.export(context, _state.value, _health.value) }.getOrNull()
            withContext(Dispatchers.Main) {
                onDone(path ?: "导出失败")
            }
        }
    }

    fun isAccessibilityEnabled(context: Context): Boolean {
        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? android.view.accessibility.AccessibilityManager
        if (manager?.isEnabled != true) return false
        val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        val target = context.packageName + "/" + com.jingping.adshield.skip.SkipAccessibilityService::class.java.name
        return enabled.split(':').any { it.equals(target, true) }
    }

    private fun isPackageInstalled(context: Context, pkg: String): Boolean =
        runCatching { context.packageManager.getPackageInfo(pkg, 0) }.isSuccess

    override fun onCleared() {
        // 界面不可见时停止 2 秒一次的内存采样，避免为了“显示内存”而增加后台唤醒。
        AppGraph.memory.stop()
        super.onCleared()
    }

    companion object {
        /** 首页图表展示的小时数。 */
        const val CHART_HOURS = 12

        val TEST_DOMAINS = listOf(
            "api-access.pangolin-sdk-toutiao.com",
            "gromore.pangolin-sdk-toutiao.com",
            "pangolin.snssdk.com",
            "ad.toutiao.com",
            "pangle.cn",
            "adsmind.gdtimg.com",
            "sdk.e.qq.com",
            "api.pangle.io",
            "fanqienovel.com",
            "reading.fanqienovel.com"
        )
    }
}
