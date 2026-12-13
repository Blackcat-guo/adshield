package com.jingping.adshield.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jingping.adshield.core.AppRef
import com.jingping.adshield.core.DomainSort
import com.jingping.adshield.core.DomainUsage
import com.jingping.adshield.core.RuleStats
import com.jingping.adshield.ui.AppUiState
import com.jingping.adshield.ui.AppViewModel
import com.jingping.adshield.ui.HealthReport
import com.jingping.adshield.ui.components.AppIcon
import com.jingping.adshield.ui.components.CaptionText
import com.jingping.adshield.ui.components.IosBadge
import com.jingping.adshield.ui.components.IosButton
import com.jingping.adshield.ui.components.IosCard
import com.jingping.adshield.ui.components.IosDivider
import com.jingping.adshield.ui.components.IosEmptyState
import com.jingping.adshield.ui.components.IosIconType
import com.jingping.adshield.ui.components.IosRow
import com.jingping.adshield.ui.components.IosSegmentedControl
import com.jingping.adshield.ui.components.IosTextField
import com.jingping.adshield.ui.components.IosTextButton
import com.jingping.adshield.ui.components.IosToggle
import com.jingping.adshield.ui.components.LargeTitle
import com.jingping.adshield.ui.theme.IosTheme
import com.jingping.adshield.ui.theme.IosType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val DEFAULT_SUBSCRIPTION_URL =
    "https://raw.githubusercontent.com/privacy-protection-tools/anti-AD/master/anti-ad-adguard.txt"

private const val CUSTOM_RULES_HINT =
    "每行一条，支持以下写法：\n" +
        "example.com\n" +
        "0.0.0.0 example.com\n" +
        "||example.com^\n" +
        "@@||example.com^（放行）\n" +
        "*.example.com\n" +
        "# 注释"

private const val WHITELIST_HINT =
    "白名单中的域名不会被拦截，每行一条：\n" +
        "@@||example.com^\n" +
        "example.com\n" +
        "# 注释"

/** 规则页：内置分组、订阅、自定义规则与白名单。 */
@Composable
fun RulesScreen(
    state: AppUiState,
    viewModel: AppViewModel,
    onShowMessage: (String) -> Unit
) {
    var tab by rememberSaveable { mutableStateOf(0) }
    val context = LocalContext.current
    var healthReport by remember { mutableStateOf<HealthReport?>(null) }
    var healthVisible by rememberSaveable { mutableStateOf(false) }

    val enabledGroups = state.groups.count { it.enabled }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        LargeTitle(
            title = "规则",
            subtitle = state.ruleTotal.toString() + " 条域名规则 · " + enabledGroups + " 个分组已启用",
            modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 14.dp)
        )

        IosSegmentedControl(
            options = listOf("内置规则", "自定义", "白名单", "域名", "按应用"),
            selectedIndex = tab,
            onSelect = { tab = it }
        )

        Spacer(Modifier.height(18.dp))

        when (tab) {
            0 -> BuiltinSection(
                state = state,
                viewModel = viewModel,
                onToggleGroup = { id, enabled -> viewModel.setGroupEnabled(id, enabled) },
                onSelfCheck = {
                    healthReport = viewModel.buildHealthReport(context)
                    healthVisible = true
                }
            )

            1 -> CustomSection(
                state = state,
                viewModel = viewModel,
                onSave = { viewModel.saveCustomRules(it) },
                onShowMessage = onShowMessage
            )

            2 -> WhitelistSection(
                state = state,
                viewModel = viewModel,
                onSave = { viewModel.saveWhitelist(it) },
                onShowMessage = onShowMessage
            )

            3 -> DomainSection(
                state = state,
                viewModel = viewModel,
                onShowMessage = onShowMessage
            )

            4 -> AppUsageSection(
                state = state,
                viewModel = viewModel,
                onShowMessage = onShowMessage
            )

            else -> {}
        }

        Spacer(Modifier.height(24.dp))
    }

    if (healthVisible) {
        HealthSheet(
            report = healthReport ?: HealthReport(),
            onDismiss = { healthVisible = false }
        )
    }
}

@Composable
private fun BuiltinSection(
    state: AppUiState,
    viewModel: AppViewModel,
    onToggleGroup: (String, Boolean) -> Unit,
    onSelfCheck: () -> Unit
) {
    val colors = IosTheme.colors

    IosCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "生效规则总数",
                    style = IosType.body,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
                CaptionText(text = "内置分组 + 自定义规则 + 订阅导入")
            }
            Text(
                text = state.ruleTotal.toString(),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = colors.primary
            )
        }
        IosDivider()
        IosRow(
            title = "规则自检",
            subtitle = "检测内置域名是否命中拦截",
            icon = IosIconType.SHIELD_CHECK,
            iconTint = colors.success,
            showChevron = true,
            onClick = onSelfCheck
        )
    }

    Spacer(Modifier.height(18.dp))

    SubscriptionCard(state = state, viewModel = viewModel)

    Spacer(Modifier.height(18.dp))

    Text(
        text = "内置分组",
        style = IosType.footnote,
        fontWeight = FontWeight.SemiBold,
        color = colors.textSecondary,
        modifier = Modifier.padding(start = 16.dp, bottom = 7.dp)
    )

    IosCard {
        if (state.groups.isEmpty()) {
            IosEmptyState(
                icon = IosIconType.LIST,
                title = "规则加载中",
                subtitle = "内置规则分组载入后会显示在这里"
            )
        } else {
            state.groups.forEachIndexed { index, group ->
                if (index > 0) IosDivider()
                IosRow(
                    title = group.name,
                    subtitle = group.description,
                    icon = IosIconType.LIST,
                    iconTint = colors.primary,
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = group.ruleCount.toString() + " 条",
                                fontSize = 13.sp,
                                color = colors.textSecondary
                            )
                            Spacer(Modifier.width(10.dp))
                            IosToggle(
                                checked = group.enabled,
                                onCheckedChange = { onToggleGroup(group.id, it) }
                            )
                        }
                    }
                )
            }
        }
    }

    Spacer(Modifier.height(8.dp))
    CaptionText(
        text = "关闭分组后，其中的域名将不再拦截；修改立即生效。",
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun SubscriptionCard(state: AppUiState, viewModel: AppViewModel) {
    var url by rememberSaveable { mutableStateOf(DEFAULT_SUBSCRIPTION_URL) }
    var importing by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val colors = IosTheme.colors

    IosCard(title = "订阅规则") {
        Column(modifier = Modifier.padding(16.dp)) {
            IosTextField(
                value = url,
                onValueChange = { url = it },
                placeholder = DEFAULT_SUBSCRIPTION_URL,
                singleLine = false,
                minLines = 2,
                maxLines = 4,
                textStyle = IosType.footnote
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IosButton(
                    text = if (importing) "正在导入…" else "导入订阅",
                    enabled = !importing && url.isNotBlank(),
                    onClick = {
                        importing = true
                        feedback = null
                        viewModel.importSubscription(context, url.trim()) { message ->
                            importing = false
                            feedback = message
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                feedback?.let {
                    Text(text = it, fontSize = 12.sp, color = colors.textSecondary)
                }
            }
            Spacer(Modifier.height(10.dp))
            CaptionText(
                text = "最近更新：" +
                    if (state.lastRuleUpdate <= 0L) "从未更新"
                    else SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(state.lastRuleUpdate))
            )
            CaptionText(text = "订阅内容只保存在本机，不会上传服务器。")
        }
    }
}

@Composable
private fun CustomSection(
    state: AppUiState,
    viewModel: AppViewModel,
    onSave: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var draft by rememberSaveable { mutableStateOf(state.customRules) }
    val colors = IosTheme.colors
    val dirty = draft != state.customRules

    LaunchedEffect(state.customRules) {
        if (!dirty) draft = state.customRules
    }

    Column {
        DomainPickerCard(
            title = "勾选即拦截",
            caption = if (state.blockMaster) {
                "勾选后该域名立即写入自定义规则并开始拦截，同时从白名单移除；先取消勾选再保存文本也可以。"
            } else {
                "拦截总开关当前关闭，勾选只会记录规则、不会真的拦截；可在设置 → 拦截与放行中打开。"
            },
            checked = state.customDomains.toSet(),
            candidates = candidateDomains(state, state.customDomains),
            onToggle = { domain, selected -> viewModel.setCustomDomain(domain, selected) },
            onSelectAll = { domains -> domains.forEach { viewModel.setCustomDomain(it, true) }; onShowMessage("已勾选 " + domains.size + " 个域名拦截") },
            onClear = { state.customDomains.forEach { viewModel.setCustomDomain(it, false) }; onShowMessage("已清空拦截勾选") }
        )
        Spacer(Modifier.height(18.dp))
        IosCard(title = "自定义规则") {
            Column(modifier = Modifier.padding(16.dp)) {
                IosTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = CUSTOM_RULES_HINT,
                    singleLine = false,
                    minLines = 8,
                    maxLines = 16,
                    textStyle = IosType.footnote
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IosButton(
                        text = "保存",
                        enabled = dirty,
                        onClick = {
                            onSave(draft)
                            onShowMessage("自定义规则已保存")
                        },
                        modifier = Modifier.weight(1f)
                    )
                    IosButton(
                        text = "重置",
                        enabled = dirty,
                        onClick = { draft = state.customRules },
                        modifier = Modifier.weight(1f),
                        color = colors.fill,
                        textColor = colors.textPrimary
                    )
                }
                Spacer(Modifier.height(10.dp))
                CaptionText(text = "保存后立即重建规则引擎；以 # 开头的行会被忽略。")
            }
        }
    }
}

@Composable
private fun WhitelistSection(
    state: AppUiState,
    viewModel: AppViewModel,
    onSave: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var draft by rememberSaveable { mutableStateOf(state.whitelist) }
    val colors = IosTheme.colors
    val dirty = draft != state.whitelist

    LaunchedEffect(state.whitelist) {
        if (!dirty) draft = state.whitelist
    }

    Column {
        DomainPickerCard(
            title = "勾选即放行",
            caption = if (state.allowMaster) {
                "勾选后该域名立即写入白名单并始终放行，同时从自定义规则移除。"
            } else {
                "放行总开关当前关闭，勾选只会记录名单、不会生效；可在设置 → 拦截与放行中打开。"
            },
            checked = state.whitelistDomains.toSet(),
            candidates = candidateDomains(state, state.whitelistDomains),
            onToggle = { domain, selected -> viewModel.setWhitelistDomain(domain, selected) },
            onSelectAll = { domains -> domains.forEach { viewModel.setWhitelistDomain(it, true) }; onShowMessage("已勾选 " + domains.size + " 个域名放行") },
            onClear = { state.whitelistDomains.forEach { viewModel.setWhitelistDomain(it, false) }; onShowMessage("已清空放行勾选") }
        )
        Spacer(Modifier.height(18.dp))
        IosCard(title = "白名单") {
            Column(modifier = Modifier.padding(16.dp)) {
                IosTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = WHITELIST_HINT,
                    singleLine = false,
                    minLines = 8,
                    maxLines = 16,
                    textStyle = IosType.footnote
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IosButton(
                        text = "保存",
                        enabled = dirty,
                        onClick = {
                            onSave(draft)
                            onShowMessage("白名单已保存")
                        },
                        modifier = Modifier.weight(1f)
                    )
                    IosButton(
                        text = "重置",
                        enabled = dirty,
                        onClick = { draft = state.whitelist },
                        modifier = Modifier.weight(1f),
                        color = colors.fill,
                        textColor = colors.textPrimary
                    )
                }
                Spacer(Modifier.height(10.dp))
                CaptionText(text = "白名单优先于内置规则，填写后对应域名将始终放行。")
            }
        }
    }
}

/** 候选域名：已使用过的域名 + 当前名单，去重后按使用次数排序，最多 60 条。 */
private fun candidateDomains(state: AppUiState, current: List<String>): List<String> {
    val used = state.ruleUsages.sortedByDescending { it.count }.map { it.domain }
    return (used + current).distinct().take(60)
}

/** 勾选式域名列表：把“记住域名再手写规则”变成一行一个开关。 */
@Composable
private fun DomainPickerCard(
    title: String,
    caption: String,
    checked: Set<String>,
    candidates: List<String>,
    onToggle: (String, Boolean) -> Unit,
    onSelectAll: (List<String>) -> Unit,
    onClear: () -> Unit
) {
    val colors = IosTheme.colors
    IosCard(title = title) {
        Column(modifier = Modifier.padding(16.dp)) {
            CaptionText(text = caption)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IosButton(
                    text = "全选本页",
                    enabled = candidates.isNotEmpty(),
                    onClick = { onSelectAll(candidates) },
                    modifier = Modifier.weight(1f),
                    color = colors.fill,
                    textColor = colors.textPrimary
                )
                IosButton(
                    text = "清空勾选",
                    enabled = checked.isNotEmpty(),
                    onClick = onClear,
                    modifier = Modifier.weight(1f),
                    color = colors.fill,
                    textColor = colors.textPrimary
                )
            }
        }
        if (candidates.isEmpty()) {
            IosDivider()
            Column(modifier = Modifier.padding(16.dp)) {
                CaptionText(text = "暂无候选域名：开启防护并浏览一段时间后，这里会列出实际请求过的域名。")
            }
        }
        candidates.forEachIndexed { index, domain ->
            if (index > 0) IosDivider()
            IosRow(
                title = domain,
                subtitle = if (checked.contains(domain)) "已勾选" else "未勾选",
                icon = IosIconType.GLOBE,
                iconTint = if (checked.contains(domain)) colors.primary else colors.textTertiary,
                trailing = {
                    IosToggle(
                        checked = checked.contains(domain),
                        onCheckedChange = { onToggle(domain, it) }
                    )
                }
            )
        }
        if (candidates.size >= 60) {
            IosDivider()
            Column(modifier = Modifier.padding(16.dp)) {
                CaptionText(text = "仅列出使用最多的 60 个域名，其余可在下方文本框中补充。")
            }
        }
    }
}

@Composable
private fun DomainSection(
    state: AppUiState,
    viewModel: AppViewModel,
    onShowMessage: (String) -> Unit
) {
    val colors = IosTheme.colors
    var input by rememberSaveable { mutableStateOf("") }
    var testInput by rememberSaveable { mutableStateOf("") }
    var testOutput by rememberSaveable { mutableStateOf("") }
    var testBlocked by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var sortMode by rememberSaveable { mutableIntStateOf(DomainSort.USAGE.ordinal) }
    var groupMode by rememberSaveable { mutableIntStateOf(0) }
    var usageFilter by rememberSaveable { mutableStateOf("") }
    var selectedApp by remember { mutableStateOf<AppRef?>(null) }
    val entries = viewModel.domainEntries()
    val usages = state.ruleUsages

    val usageKey = usageFilter.trim()
    val filteredUsages = if (usageKey.isEmpty()) {
        usages
    } else {
        usages.filter { it.domain.contains(usageKey, ignoreCase = true) }
    }

    val sortedUsages = remember(filteredUsages, sortMode) {
        RuleStats.sort(filteredUsages, DomainSort.values()[sortMode])
    }
    val appGroups = remember(filteredUsages) { RuleStats.groupByApp(filteredUsages) }
    val categoryGroups = if (usageKey.isEmpty()) {
        state.appCategories
    } else {
        state.appCategories.map { (label, items) ->
            label to items.filter { it.domain.contains(usageKey, ignoreCase = true) }
        }
    }
    val domainClassGroups = if (usageKey.isEmpty()) {
        state.domainClasses
    } else {
        state.domainClasses.map { (label, items) ->
            label to items.filter { it.domain.contains(usageKey, ignoreCase = true) }
        }
    }

    Column {
        IosCard(title = "添加域名或 IP") {
            Column(modifier = Modifier.padding(16.dp)) {
                IosTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = "example.com 或 1.2.3.4",
                    singleLine = true
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IosButton(
                        text = "拦截",
                        enabled = input.isNotBlank(),
                        color = colors.danger,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val domain = input.trim()
                            if (domain.isNotEmpty()) {
                                viewModel.setDomainAllowed(domain, false)
                                input = ""
                                onShowMessage("已加入拦截：$domain")
                            }
                        }
                    )
                    IosButton(
                        text = "放行",
                        enabled = input.isNotBlank(),
                        color = colors.success,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val domain = input.trim()
                            if (domain.isNotEmpty()) {
                                viewModel.setDomainAllowed(domain, true)
                                input = ""
                                onShowMessage("已加入放行：$domain")
                            }
                        }
                    )
                }
                Spacer(Modifier.height(8.dp))
                CaptionText(text = "支持域名或 IP；放行优先于拦截，同一域名只会保留一种状态。")
            }
        }

        Spacer(Modifier.height(18.dp))

        IosCard(title = "域名测试") {
            Column(modifier = Modifier.padding(16.dp)) {
                IosTextField(
                    value = testInput,
                    onValueChange = {
                        testInput = it
                        testOutput = ""
                        testBlocked = null
                    },
                    placeholder = "输入域名，检查是否会被拦截",
                    singleLine = true
                )
                Spacer(Modifier.height(10.dp))
                IosButton(
                    text = "测试",
                    enabled = testInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val result = viewModel.testDomain(testInput)
                        if (result.domain.isBlank()) {
                            testOutput = result.rule
                            testBlocked = null
                        } else if (result.blocked) {
                            testOutput = "会被拦截 · " + result.rule
                            testBlocked = true
                        } else {
                            testOutput = "不会拦截 · " + result.rule
                            testBlocked = false
                        }
                    }
                )
                if (testOutput.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = testOutput,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = when (testBlocked) {
                            true -> colors.danger
                            false -> colors.success
                            else -> colors.textSecondary
                        }
                    )
                }
                Spacer(Modifier.height(8.dp))
                CaptionText(text = "使用当前内置规则、自定义规则与白名单即时判断，不发起真实请求。")
            }
        }

        Spacer(Modifier.height(18.dp))

        IosCard(title = "域名使用排序") {
            Column(modifier = Modifier.padding(16.dp)) {
                CaptionText(text = "按使用次数从高到低排序，可切换按应用、按应用类或按域名分类分组；分组只影响展示，不改变规则。")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UsageChip(
                        text = "按使用次数",
                        selected = sortMode == DomainSort.USAGE.ordinal,
                        onClick = { sortMode = DomainSort.USAGE.ordinal }
                    )
                    UsageChip(
                        text = "最近使用",
                        selected = sortMode == DomainSort.LAST_SEEN.ordinal,
                        onClick = { sortMode = DomainSort.LAST_SEEN.ordinal }
                    )
                    UsageChip(
                        text = "按域名",
                        selected = sortMode == DomainSort.NAME.ordinal,
                        onClick = { sortMode = DomainSort.NAME.ordinal }
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UsageChip(
                        text = "全部",
                        selected = groupMode == 0,
                        onClick = { groupMode = 0 }
                    )
                    UsageChip(
                        text = "按应用",
                        selected = groupMode == 1,
                        onClick = { groupMode = 1 }
                    )
                    UsageChip(
                        text = "按应用类",
                        selected = groupMode == 2,
                        onClick = { groupMode = 2 }
                    )
                    UsageChip(
                        text = "按域名分类",
                        selected = groupMode == 3,
                        onClick = { groupMode = 3 }
                    )
                }
                Spacer(Modifier.height(10.dp))
                IosTextField(
                    value = usageFilter,
                    onValueChange = { usageFilter = it },
                    placeholder = "搜索域名（在下列列表中过滤）"
                )
                Spacer(Modifier.height(10.dp))

                when (groupMode) {
                    0 -> {
                        if (sortedUsages.isEmpty()) {
                            IosEmptyState(
                                icon = IosIconType.GLOBE,
                                title = "暂无使用记录",
                                subtitle = "开启防护并打开应用后，这里会按使用次数统计域名"
                            )
                        } else {
                            sortedUsages.forEachIndexed { index, usage ->
                                if (index > 0) IosDivider()
                                UsageDomainRow(
                                    usage,
                                    onOpenApp = { selectedApp = usage.app },
                                    onToggleDomain = { blocked ->
                                        viewModel.setDomainAllowed(usage.domain, !blocked)
                                        onShowMessage(if (blocked) "已放行 " + usage.domain else "已拦截 " + usage.domain)
                                    }
                                )
                            }
                        }
                    }

                    1 -> {
                        if (appGroups.isEmpty()) {
                            IosEmptyState(
                                icon = IosIconType.APPS,
                                title = "暂无来源应用",
                                subtitle = "开启“显示来源应用”后，域名会按所属应用分组"
                            )
                        } else {
                            appGroups.forEach { (app, items) ->
                                UsageGroupHeader(
                                    title = app?.label ?: RuleStats.UNKNOWN_APP_LABEL,
                                    subtitle = (app?.packageName ?: "无归属") + " · " + items.size + " 个域名",
                                    onBlockAll = {
                                        val n = viewModel.blockDomains(items.map { it.domain })
                                        onShowMessage("已批量拦截 " + n + " 个域名")
                                    },
                                    onAllowAll = {
                                        val n = viewModel.allowDomains(items.map { it.domain })
                                        onShowMessage("已批量放行 " + n + " 个域名")
                                    }
                                )
                                items.forEachIndexed { index, usage ->
                                    if (index > 0) IosDivider()
                                    UsageDomainRow(
                                        usage,
                                        onOpenApp = { selectedApp = usage.app },
                                        onToggleDomain = { blocked ->
                                        viewModel.setDomainAllowed(usage.domain, !blocked)
                                        onShowMessage(if (blocked) "已放行 " + usage.domain else "已拦截 " + usage.domain)
                                        }
                                    )
                                }
                                IosDivider()
                            }
                        }
                    }

                    2 -> {
                        if (categoryGroups.isEmpty()) {
                            IosEmptyState(
                                icon = IosIconType.APPS,
                                title = "暂无应用分类",
                                subtitle = "域名按来源应用归类后，会按应用类分组显示"
                            )
                        } else {
                            categoryGroups.forEach { (category, items) ->
                                UsageGroupHeader(
                                    title = category,
                                    subtitle = items.size.toString() + " 个域名 · " + items.sumOf { it.count } + " 次",
                                    onBlockAll = {
                                        val n = viewModel.blockDomains(items.map { it.domain })
                                        onShowMessage("已批量拦截 " + n + " 个域名")
                                    },
                                    onAllowAll = {
                                        val n = viewModel.allowDomains(items.map { it.domain })
                                        onShowMessage("已批量放行 " + n + " 个域名")
                                    }
                                )
                                items.forEachIndexed { index, usage ->
                                    if (index > 0) IosDivider()
                                    UsageDomainRow(
                                        usage,
                                        onOpenApp = { selectedApp = usage.app },
                                        onToggleDomain = { blocked ->
                                        viewModel.setDomainAllowed(usage.domain, !blocked)
                                        onShowMessage(if (blocked) "已放行 " + usage.domain else "已拦截 " + usage.domain)
                                        }
                                    )
                                }
                                IosDivider()
                            }
                        }
                    }

                    3 -> {
                        if (domainClassGroups.isEmpty()) {
                            IosEmptyState(
                                icon = IosIconType.GLOBE,
                                title = "暂无域名分类",
                                subtitle = "域名会按广告、统计、CDN、内容等业务大类分组显示"
                            )
                        } else {
                            domainClassGroups.forEach { (label, items) ->
                                UsageGroupHeader(
                                    title = label,
                                    subtitle = items.size.toString() + " 个域名 · " + items.sumOf { it.count } + " 次",
                                    onBlockAll = {
                                        val n = viewModel.blockDomains(items.map { it.domain })
                                        onShowMessage("已批量拦截 " + n + " 个域名")
                                    },
                                    onAllowAll = {
                                        val n = viewModel.allowDomains(items.map { it.domain })
                                        onShowMessage("已批量放行 " + n + " 个域名")
                                    }
                                )
                                items.forEachIndexed { index, usage ->
                                    if (index > 0) IosDivider()
                                    UsageDomainRow(
                                        usage,
                                        onOpenApp = { selectedApp = usage.app },
                                        onToggleDomain = { blocked ->
                                            viewModel.setDomainAllowed(usage.domain, !blocked)
                                            onShowMessage(if (blocked) "已放行 " + usage.domain else "已拦截 " + usage.domain)
                                        }
                                    )
                                }
                                IosDivider()
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        IosCard(title = "识别到的域名 / IP") {
            if (entries.isEmpty()) {
                IosEmptyState(
                    icon = IosIconType.GLOBE,
                    title = "还没有记录",
                    subtitle = "开启防护并打开番茄小说后，这里会显示拦截到的域名或 IP"
                )
            } else {
                entries.forEachIndexed { index, entry ->
                    if (index > 0) IosDivider()
                    IosRow(
                        title = entry.domain,
                        subtitle = entry.source + if (entry.count > 0) " · " + entry.count + " 次" else "",
                        icon = IosIconType.GLOBE,
                        iconTint = if (entry.blocked) colors.danger else colors.success,
                        trailing = {
                            Column(horizontalAlignment = Alignment.End) {
                                IosToggle(
                                    checked = entry.blocked,
                                    onCheckedChange = { checked ->
                                        viewModel.setDomainAllowed(entry.domain, !checked)
                                        onShowMessage(
                                            if (checked) "已拦截 " + entry.domain else "已放行 " + entry.domain
                                        )
                                    }
                                )
                                IosTextButton(
                                    text = "移除",
                                    color = colors.textTertiary,
                                    onClick = {
                                        viewModel.removeDomain(entry.domain)
                                        onShowMessage("已移除 " + entry.domain)
                                    }
                                )
                            }
                        }
                    )
                }
            }
        }

        CaptionText(
            text = "拦截日志、自定义规则和白名单中的域名/ IP 会汇总在这里；开关控制拦截或放行。",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )
    }

    selectedApp?.let { app ->
        AppRulesSheet(
            app = app,
            digest = viewModel.digestFor(app),
            onDismiss = { selectedApp = null },
            onBlockAll = {
                val n = viewModel.blockDomainsOfApp(app)
                onShowMessage("已批量拦截 " + n + " 个域名")
            },
            onAllowAll = {
                val n = viewModel.allowDomainsOfApp(app)
                onShowMessage("已批量放行 " + n + " 个域名")
            },
            onToggleDomain = { domain, blocked ->
                viewModel.setDomainAllowed(domain, !blocked)
                onShowMessage(if (blocked) "已放行 " + domain else "已拦截 " + domain)
            }
        )
    }
}

/** 使用排序/分组的筛选 chip。 */
@Composable
private fun UsageChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val colors = IosTheme.colors
    val selectedColor = if (colors.isDark) Color(0xFF636366) else Color.White
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) selectedColor else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) colors.textPrimary else colors.textSecondary
        )
    }
}

/** 分组标题：应用名或应用类名加统计。 */
@Composable
private fun UsageGroupHeader(
    title: String,
    subtitle: String,
    onBlockAll: (() -> Unit)? = null,
    onAllowAll: (() -> Unit)? = null
) {
    val colors = IosTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(8.dp))
        IosBadge(text = subtitle, color = colors.primary)
        // 组头一键批量：只改这一组内的域名，不影响其他分组。
        if (onBlockAll != null || onAllowAll != null) {
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                onAllowAll?.let {
                    IosTextButton(
                        text = "全部放行",
                        color = colors.success,
                        onClick = it
                    )
                    Spacer(Modifier.width(4.dp))
                }
                onBlockAll?.let {
                    IosTextButton(
                        text = "全部拦截",
                        color = colors.danger,
                        onClick = it
                    )
                }
            }
        }
    }
}

/** 单条域名使用记录：域名、次数、来源应用、拦截状态，以及行内一键拦截/放行。 */
@Composable
private fun UsageDomainRow(
    usage: DomainUsage,
    onOpenApp: () -> Unit,
    onToggleDomain: (blocked: Boolean) -> Unit
) {
    val colors = IosTheme.colors
    val app = usage.app
    IosRow(
        title = usage.domain,
        subtitle = usage.source + " · " + usage.count + " 次 · " +
            (if (usage.blocked) "已拦截" else "已放行"),
        icon = IosIconType.GLOBE,
        iconTint = if (usage.blocked) colors.danger else colors.success,
        showChevron = app != null,
        onClick = if (app != null) onOpenApp else null,
        trailing = {
            Column(horizontalAlignment = Alignment.End) {
                if (app != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(packageName = app.packageName, size = 18.dp, corner = 4.dp)
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = app.label,
                            fontSize = 11.sp,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                }
                // 行内一键操作：当前为拦截就放行，当前放行就拦截，不必先进入域名管理。
                IosTextButton(
                    text = if (usage.blocked) "放行" else "拦截",
                    color = if (usage.blocked) colors.success else colors.danger,
                    onClick = { onToggleDomain(usage.blocked) }
                )
                Spacer(Modifier.height(2.dp))
                IosBadge(
                    text = if (usage.blocked) "拦截" else "放行",
                    color = if (usage.blocked) colors.danger else colors.success
                )
            }
        }
    )
}

/** “按应用”页：来源应用使用概览、按应用列表与按应用类分组。 */
@Composable
private fun AppUsageSection(
    state: AppUiState,
    viewModel: AppViewModel,
    onShowMessage: (String) -> Unit
) {
    val colors = IosTheme.colors
    var selectedApp by remember { mutableStateOf<AppRef?>(null) }
    val appStats = state.appStats
    val categoryGroups = state.appCategories
    val totalUses = appStats.sumOf { it.totalCount }
    val totalBlocked = appStats.sumOf { it.blockedCount }

    Column {
        IosCard(title = "使用概览") {
            Column(modifier = Modifier.padding(16.dp)) {
                if (appStats.isEmpty()) {
                    IosEmptyState(
                        icon = IosIconType.APPS,
                        title = "暂无来源应用数据",
                        subtitle = "开启防护并打开应用后，这里会按应用统计使用情况"
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = appStats.size.toString(),
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.primary
                            )
                            CaptionText(text = "个来源应用")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = totalUses.toString(),
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.primary
                            )
                            CaptionText(text = "次使用")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = totalBlocked.toString(),
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.danger
                            )
                            CaptionText(text = "次拦截")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    CaptionText(text = "来源应用由域名特征推定，仅用于统计与规则定位，不代表精确归属。")
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        IosCard(title = "按应用显示") {
            if (appStats.isEmpty()) {
                IosEmptyState(
                    icon = IosIconType.APPS,
                    title = "暂无应用统计",
                    subtitle = "开启防护后，这里会按应用列出使用与拦截情况"
                )
            } else {
                appStats.forEachIndexed { index, stat ->
                    if (index > 0) IosDivider()
                    IosRow(
                        title = stat.app.label,
                        subtitle = (stat.app.packageName ?: "") + " · " +
                            RuleStats.categoryLabel(stat.category) + " · " +
                            stat.domainCount + " 个域名 · " + stat.totalCount + " 次",
                        icon = IosIconType.APPS,
                        iconTint = colors.primary,
                        showChevron = true,
                        onClick = { selectedApp = stat.app },
                        trailing = {
                            Column(horizontalAlignment = Alignment.End) {
                                IosBadge(
                                    text = stat.blockedCount.toString() + " 拦截",
                                    color = if (stat.blockedCount > 0) colors.danger else colors.success
                                )
                                Spacer(Modifier.height(2.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IosTextButton(
                                        text = "放行全部",
                                        color = colors.success,
                                        onClick = {
                                            val n = viewModel.allowDomainsOfApp(stat.app)
                                            onShowMessage("已放行 " + n + " 个域名")
                                        }
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    IosTextButton(
                                        text = "拦截全部",
                                        color = colors.danger,
                                        onClick = {
                                            val n = viewModel.blockDomainsOfApp(stat.app)
                                            onShowMessage("已拦截 " + n + " 个域名")
                                        }
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        IosCard(title = "按应用类显示") {
            if (categoryGroups.isEmpty()) {
                IosEmptyState(
                    icon = IosIconType.APPS,
                    title = "暂无应用分类",
                    subtitle = "域名按来源应用归类后，会按应用类分组显示"
                )
            } else {
                categoryGroups.forEachIndexed { index, group ->
                    if (index > 0) IosDivider()
                    UsageGroupHeader(
                        title = group.first,
                        subtitle = group.second.size.toString() + " 个域名 · " +
                            group.second.sumOf { it.count } + " 次",
                        onBlockAll = {
                            val n = viewModel.blockDomains(group.second.map { it.domain })
                            onShowMessage("已批量拦截 " + n + " 个域名")
                        },
                        onAllowAll = {
                            val n = viewModel.allowDomains(group.second.map { it.domain })
                            onShowMessage("已批量放行 " + n + " 个域名")
                        }
                    )
                    group.second.forEachIndexed { itemIndex, usage ->
                        if (itemIndex > 0) IosDivider()
                        UsageDomainRow(
                            usage,
                            onOpenApp = { selectedApp = usage.app },
                            onToggleDomain = { blocked ->
                                        viewModel.setDomainAllowed(usage.domain, !blocked)
                                        onShowMessage(if (blocked) "已放行 " + usage.domain else "已拦截 " + usage.domain)
                            }
                        )
                    }
                    IosDivider()
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        IosCard(title = "按域名分类显示") {
            if (state.domainClasses.isEmpty()) {
                IosEmptyState(
                    icon = IosIconType.GLOBE,
                    title = "暂无域名分类",
                    subtitle = "来源应用未知的域名，会按广告、统计、CDN、内容等业务大类归类"
                )
            } else {
                state.domainClasses.forEachIndexed { index, group ->
                    if (index > 0) IosDivider()
                    UsageGroupHeader(
                        title = group.first,
                        subtitle = group.second.size.toString() + " 个域名 · " +
                            group.second.sumOf { it.count } + " 次",
                        onBlockAll = {
                            val n = viewModel.blockDomains(group.second.map { it.domain })
                            onShowMessage("已批量拦截 " + n + " 个域名")
                        },
                        onAllowAll = {
                            val n = viewModel.allowDomains(group.second.map { it.domain })
                            onShowMessage("已批量放行 " + n + " 个域名")
                        }
                    )
                    group.second.forEachIndexed { itemIndex, usage ->
                        if (itemIndex > 0) IosDivider()
                        UsageDomainRow(
                            usage,
                            onOpenApp = { selectedApp = usage.app },
                            onToggleDomain = { blocked ->
                                        viewModel.setDomainAllowed(usage.domain, !blocked)
                                        onShowMessage(if (blocked) "已放行 " + usage.domain else "已拦截 " + usage.domain)
                            }
                        )
                    }
                    IosDivider()
                }
            }
        }

        CaptionText(
            text = "点击应用可查看它触达的域名与相关规则；未识别到来源应用的域名按业务大类归组，并可在组内或行内直接拦截。",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )
    }

    selectedApp?.let { app ->
        AppRulesSheet(
            app = app,
            digest = viewModel.digestFor(app),
            onDismiss = { selectedApp = null },
            onBlockAll = {
                val n = viewModel.blockDomainsOfApp(app)
                onShowMessage("已批量拦截 " + n + " 个域名")
            },
            onAllowAll = {
                val n = viewModel.allowDomainsOfApp(app)
                onShowMessage("已批量放行 " + n + " 个域名")
            },
            onToggleDomain = { domain, blocked ->
                viewModel.setDomainAllowed(domain, !blocked)
                onShowMessage(if (blocked) "已放行 " + domain else "已拦截 " + domain)
            }
        )
    }
}