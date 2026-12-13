package com.jingping.adshield.data

import android.content.Context
import com.jingping.adshield.core.ListeningRewardGuard
import com.jingping.adshield.core.PatternKind
import com.jingping.adshield.core.RuleAction
import com.jingping.adshield.core.RuleEngine
import com.jingping.adshield.core.RuleGroup
import com.jingping.adshield.core.RuleParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class Manifest(val groups: List<ManifestGroup> = emptyList())

@Serializable
private data class ManifestGroup(
    val id: String,
    val name: String,
    val description: String = "",
    val category: String = "ad",
    val defaultEnabled: Boolean = true,
    val file: String
)

class RuleRepository(
    private val context: Context,
    private val settings: SettingsStore
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val _builtinGroups = MutableStateFlow<List<RuleGroup>>(emptyList())
    val builtinGroups: StateFlow<List<RuleGroup>> = _builtinGroups.asStateFlow()

    private val _engine = MutableStateFlow(RuleEngine.empty())
    val engine: StateFlow<RuleEngine> = _engine.asStateFlow()

    suspend fun loadBuiltin() {
        withContext(Dispatchers.IO) {
            val groups = ArrayList<RuleGroup>()
            runCatching {
                val manifestText = context.assets.open("rules/manifest.json").bufferedReader().use { it.readText() }
                val manifest = json.decodeFromString<Manifest>(manifestText)
                manifest.groups.forEach { g ->
                    val text = context.assets.open("rules/" + g.file).bufferedReader().use { it.readText() }
                    val rules = RuleParser.parse(text, g.id)
                    groups.add(
                        RuleGroup(
                            id = g.id,
                            name = g.name,
                            description = g.description,
                            category = g.category,
                            defaultEnabled = g.defaultEnabled,
                            rules = rules
                        )
                    )
                }
            }
            _builtinGroups.value = groups
            rebuild()
        }
    }

    /**
     * 当前生效的规则集合。总开关优先于子开关：
     * - [SettingsStore.blockMaster] 关闭时，所有拦截分组（内置、听书保护、自定义）都不参与；
     * - [SettingsStore.allowMaster] 关闭时，白名单不参与，被白名单覆盖的域名会照常拦截；
     * - 子开关 [SettingsStore.customRulesEnabled] / [SettingsStore.whitelistEnabled] 再各自控制
     *   自定义规则与白名单是否启用，内置分组仍用 [SettingsStore.groupEnabled] 逐个控制。
     */
    fun effectiveGroups(): List<RuleGroup> {
        val list = ArrayList<RuleGroup>()
        val blockOn = settings.blockMaster.value
        if (blockOn) {
            _builtinGroups.value.forEach { group ->
                val enabled = settings.groupEnabled(group.id, group.defaultEnabled)
                if (enabled) list.add(group)
            }
            if (settings.listenRewardGuard.value) {
                list.add(ListeningRewardGuard.protectionGroup())
            }
            val custom = settings.customRules.value
            if (settings.customRulesEnabled.value && custom.isNotBlank()) {
                val rules = RuleParser.parse(custom, "custom")
                if (rules.isNotEmpty()) {
                    list.add(RuleGroup("custom", "我的规则", "用户自定义规则", "custom", true, rules))
                }
            }
        }
        val whitelist = settings.whitelist.value
        val allowOn = settings.allowMaster.value && settings.whitelistEnabled.value
        if (allowOn && whitelist.isNotBlank()) {
            val rules = RuleParser.parse(whitelist, "whitelist", RuleAction.ALLOW).map {
                it.copy(action = RuleAction.ALLOW, kind = PatternKind.SUFFIX)
            }
            if (rules.isNotEmpty()) {
                list.add(RuleGroup("whitelist", "白名单", "永不拦截的域名", "allow", true, rules))
            }
        }
        return list
    }

    fun rebuild(): RuleEngine {
        val engine = RuleEngine.of(effectiveGroups())
        _engine.value = engine
        RuleRuntime.set(engine)
        return engine
    }

    fun allGroupsForUi(): List<RuleGroup> = _builtinGroups.value

    fun importFromText(text: String, groupName: String): Int {
        val rules = RuleParser.parse(text, "imported").filter { it.action == RuleAction.BLOCK }
        if (rules.isEmpty()) return 0
        val existing = settings.customRules.value
        val sb = StringBuilder(existing)
        if (existing.isNotBlank()) sb.append('\n')
        sb.append("# imported: ").append(groupName).append('\n')
        rules.forEach { sb.append(it.pattern).append('\n') }
        settings.setCustomRules(sb.toString())
        rebuild()
        return rules.size
    }
}

/** 运行期共享的规则引擎，VPN 服务直接读取。 */
object RuleRuntime {
    @Volatile
    var engine: RuleEngine = RuleEngine.empty()
        private set

    private val _generation = java.util.concurrent.atomic.AtomicLong(0L)

    /** 每次重建规则自增；DNS 缓存据此失效，让“放行/拦截”立即生效。 */
    val generation: Long
        get() = _generation.get()

    fun set(engine: RuleEngine) {
        this.engine = engine
        _generation.incrementAndGet()
    }
}
