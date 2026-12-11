package com.jingping.adshield.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jingping.adshield.ui.AppUiState
import com.jingping.adshield.ui.AppViewModel
import com.jingping.adshield.ui.HealthReport
import com.jingping.adshield.ui.components.CaptionText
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
            options = listOf("内置规则", "自定义", "白名单", "域名"),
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
                onSave = { viewModel.saveCustomRules(it) },
                onShowMessage = onShowMessage
            )

            2 -> WhitelistSection(
                state = state,
                onSave = { viewModel.saveWhitelist(it) },
                onShowMessage = onShowMessage
            )

            else -> DomainSection(
                state = state,
                viewModel = viewModel,
                onShowMessage = onShowMessage
            )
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
    onSave: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var draft by rememberSaveable { mutableStateOf(state.customRules) }
    val colors = IosTheme.colors
    val dirty = draft != state.customRules

    LaunchedEffect(state.customRules) {
        if (!dirty) draft = state.customRules
    }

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

@Composable
private fun WhitelistSection(
    state: AppUiState,
    onSave: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var draft by rememberSaveable { mutableStateOf(state.whitelist) }
    val colors = IosTheme.colors
    val dirty = draft != state.whitelist

    LaunchedEffect(state.whitelist) {
        if (!dirty) draft = state.whitelist
    }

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
    val entries = viewModel.domainEntries()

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
}
