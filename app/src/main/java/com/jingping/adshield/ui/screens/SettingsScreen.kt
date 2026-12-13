package com.jingping.adshield.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jingping.adshield.AppGraph
import com.jingping.adshield.data.BackupCodec
import com.jingping.adshield.data.BackupPayload
import com.jingping.adshield.data.BlockResponse
import com.jingping.adshield.data.MemoryFormat
import com.jingping.adshield.data.ThemeMode
import com.jingping.adshield.data.UpstreamType
import com.jingping.adshield.ui.AppUiState
import com.jingping.adshield.ui.AppViewModel
import com.jingping.adshield.ui.components.CaptionText
import com.jingping.adshield.ui.components.IosBadge
import com.jingping.adshield.ui.components.IosButton
import com.jingping.adshield.ui.components.IosCard
import com.jingping.adshield.ui.components.IosConfirmDialog
import com.jingping.adshield.ui.components.IosDivider
import com.jingping.adshield.ui.components.IosIcon
import com.jingping.adshield.ui.components.IosIconType
import com.jingping.adshield.ui.components.IosRadio
import com.jingping.adshield.ui.components.IosRow
import com.jingping.adshield.ui.components.IosSegmentedControl
import com.jingping.adshield.ui.components.IosTextField
import com.jingping.adshield.ui.components.IosToggle
import com.jingping.adshield.ui.components.LargeTitle
import com.jingping.adshield.ui.theme.IosTheme
import com.jingping.adshield.ui.theme.IosType

private val dnsOptions = listOf(
    "223.5.5.5" to "阿里 DNS",
    "119.29.29.29" to "腾讯 DNS",
    "1.1.1.1" to "Cloudflare",
    "8.8.8.8" to "Google"
)

/** 设置页：防护开关、外观、DNS、系统入口、数据与关于。 */
@Composable
fun SettingsScreen(
    state: AppUiState,
    viewModel: AppViewModel,
    onOpenAccessibility: () -> Unit,
    onOpenVpnSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = IosTheme.colors
    var confirmClearLogs by remember { mutableStateOf(false) }
    var confirmClearStats by remember { mutableStateOf(false) }
    var pendingBackup by remember { mutableStateOf<BackupPayload?>(null) }
    var showDisclaimer by remember { mutableStateOf(false) }
    val backupFileName = remember { BackupCodec.fileName() }
    val exportBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.writeBackup(context, uri) { message -> onShowMessage(message) }
        }
    }
    val importBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.readBackup(context, uri) { text ->
                val payload = text?.let { viewModel.decodeBackup(it) }
                if (payload == null) {
                    onShowMessage("无法识别备份文件，请选择由净屏导出的 JSON")
                } else {
                    pendingBackup = payload
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)
    ) {
        item {
            LargeTitle(
                title = "设置",
                subtitle = "净屏 AdShield 1.8.0",
                modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 14.dp)
            )
        }

        item {
            IosCard(title = "防护") {
                IosRow(
                    title = "跳过广告",
                    subtitle = "使用无障碍服务自动点击开屏广告的跳过按钮",
                    icon = IosIconType.SKIP,
                    iconTint = colors.warning,
                    trailing = {
                        IosToggle(
                            checked = state.skipEnabled,
                            onCheckedChange = { viewModel.setSkipEnabled(it) }
                        )
                    }
                )
                IosDivider()
                IosRow(
                    title = "兼容其他 VPN",
                    subtitle = "开启后不启动本机 VPN，只保留无障碍跳过；可导出规则给其他 VPN 使用",
                    icon = IosIconType.SHIELD,
                    iconTint = colors.success,
                    trailing = {
                        IosToggle(
                            checked = state.compatMode,
                            onCheckedChange = { viewModel.setCompatMode(it) }
                        )
                    }
                )
                if (state.otherVpnActive && !state.compatMode) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        CaptionText(
                            text = "检测到其他 VPN 正在运行。Android 同时只能运行一个 VPN，请开启“兼容其他 VPN”或先关闭另一个 VPN。"
                        )
                    }
                }
                IosDivider()
                IosRow(
                    title = "自动检查更新",
                    subtitle = "订阅规则仍需在规则页手动导入更新",
                    icon = IosIconType.REFRESH,
                    iconTint = colors.primary,
                    trailing = {
                        IosToggle(
                            checked = state.autoUpdate,
                            onCheckedChange = { viewModel.setAutoUpdate(it) }
                        )
                    }
                )
            }
        }

        item {
            Spacer(Modifier.height(18.dp))
            IosCard(title = "拦截与放行") {
                IosRow(
                    title = "拦截总开关",
                    subtitle = "关闭后内置规则、听书保护与自定义规则全部停用，只按白名单放行",
                    icon = IosIconType.SHIELD_CHECK,
                    iconTint = colors.danger,
                    trailing = {
                        IosToggle(
                            checked = state.blockMaster,
                            onCheckedChange = { viewModel.setBlockMaster(it) }
                        )
                    }
                )
                IosDivider()
                IosRow(
                    title = "放行总开关",
                    subtitle = "关闭后白名单不参与匹配，命中的域名一律按规则处理",
                    icon = IosIconType.CHECK,
                    iconTint = colors.success,
                    trailing = {
                        IosToggle(
                            checked = state.allowMaster,
                            onCheckedChange = { viewModel.setAllowMaster(it) }
                        )
                    }
                )
                IosDivider()
                IosRow(
                    title = "自定义规则",
                    subtitle = "规则页「自定义」中勾选或填写的域名",
                    icon = IosIconType.DOC,
                    iconTint = colors.primary,
                    trailing = {
                        IosToggle(
                            checked = state.customRulesEnabled,
                            onCheckedChange = { viewModel.setCustomRulesEnabled(it) }
                        )
                    }
                )
                IosDivider()
                IosRow(
                    title = "白名单",
                    subtitle = "规则页「白名单」中勾选或填写的域名",
                    icon = IosIconType.LIST,
                    iconTint = colors.warning,
                    trailing = {
                        IosToggle(
                            checked = state.whitelistEnabled,
                            onCheckedChange = { viewModel.setWhitelistEnabled(it) }
                        )
                    }
                )
            }
        }

        item {
            Spacer(Modifier.height(18.dp))
            IosCard(title = "请求限流") {
                IosRow(
                    title = "每秒上限",
                    subtitle = "0 表示不限；超出后新请求直接拒绝，不进入规则匹配",
                    icon = IosIconType.SPEED,
                    iconTint = colors.primary,
                    trailing = {
                        Box(modifier = Modifier.width(96.dp)) {
                            IosTextField(
                                value = state.rateLimitPerSecond.toString(),
                                onValueChange = { text ->
                                    val digits = text.filter { it.isDigit() }.take(5)
                                    viewModel.setRateLimit(digits.toIntOrNull() ?: 0, state.rateLimitPerMinute)
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textStyle = IosType.footnote
                            )
                        }
                    }
                )
                IosDivider()
                IosRow(
                    title = "每分钟上限",
                    subtitle = "用于兜住后台高频轮询；与每秒上限同时生效，任一超限即拒绝",
                    icon = IosIconType.SPEED,
                    iconTint = colors.success,
                    trailing = {
                        Box(modifier = Modifier.width(96.dp)) {
                            IosTextField(
                                value = state.rateLimitPerMinute.toString(),
                                onValueChange = { text ->
                                    val digits = text.filter { it.isDigit() }.take(6)
                                    viewModel.setRateLimit(state.rateLimitPerSecond, digits.toIntOrNull() ?: 0)
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textStyle = IosType.footnote
                            )
                        }
                    }
                )
                Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
                    CaptionText(
                        text = "红色数字为最近 12 小时被限流拒绝的请求；限流只作用于经过本机 VPN 的流量，" +
                            "不会影响其他应用本身的联网。"
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(18.dp))
            IosCard(title = "番茄听书收益") {
                IosRow(
                    title = "听书收益保护",
                    subtitle = "放行番茄业务与阅读接口，奖励界面不自动跳过，避免时长和金币上报被误拦",
                    icon = IosIconType.BOOK,
                    iconTint = colors.success,
                    trailing = {
                        IosToggle(
                            checked = state.listenRewardGuard,
                            onCheckedChange = { viewModel.setListenRewardGuard(it) }
                        )
                    }
                )
                IosDivider()
                IosRow(
                    title = "保护自检",
                    subtitle = "检查关键业务域是否被误拦、奖励流程是否会被自动关闭",
                    icon = IosIconType.CHECK,
                    iconTint = colors.primary,
                    showChevron = true,
                    onClick = { onShowMessage(viewModel.checkListenRewardGuard()) }
                )
                Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
                    CaptionText(
                        text = "开启后，fanqienovel.com、fqnovel.com 与 novel.snssdk.com 始终放行；" +
                            "「看视频得金币 / 解锁听书时长」等奖励界面不会被无障碍自动点击。"
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(18.dp))
            IosCard(title = "识别与实时") {
                IosRow(
                    title = "长按识别广告域名",
                    subtitle = "在应用页面长按，列出最近 8 秒经过 VPN 的域名，一键拦截或放行",
                    icon = IosIconType.SEARCH,
                    iconTint = colors.primary,
                    trailing = {
                        IosToggle(
                            checked = state.longPressIdentify,
                            onCheckedChange = { viewModel.setLongPressIdentify(it) }
                        )
                    }
                )
                IosDivider()
                IosRow(
                    title = "显示来源应用",
                    subtitle = "实时流量里显示请求所属的应用与图标；按 VPN 授权范围和域名特征推定",
                    icon = IosIconType.APPS,
                    iconTint = colors.success,
                    trailing = {
                        IosToggle(
                            checked = state.appSource,
                            onCheckedChange = { viewModel.setAppSource(it) }
                        )
                    }
                )
                IosDivider()
                IosRow(
                    title = "实时流量",
                    subtitle = "实时页最多保留 400 条，只保存在内存，不写磁盘、不上传",
                    icon = IosIconType.SPEED,
                    iconTint = colors.primary
                )
            }
        }

        item {
            Spacer(Modifier.height(18.dp))
            IosCard(title = "强力模式") {
                IosRow(
                    title = "HTTP/HTTPS 广告过滤",
                    subtitle = "本机代理识别请求域名；HTTPS 只读取 CONNECT 主机名，不解密内容",
                    icon = IosIconType.SHIELD_CHECK,
                    iconTint = colors.danger,
                    trailing = {
                        IosToggle(
                            checked = state.strongMode,
                            onCheckedChange = { viewModel.setStrongMode(it) }
                        )
                    }
                )
                IosDivider()
                Column(modifier = Modifier.padding(16.dp)) {
                    CaptionText(
                        text = "开启后会重启当前防护。不遵守系统代理的应用仍只受 DNS 拦截；番茄视频广告建议同时开启。"
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(18.dp))
            IosCard(title = "上游代理（其他 VPN）") {
                Column(modifier = Modifier.padding(16.dp)) {
                    var selectedType by rememberSaveable { mutableStateOf(state.upstreamType) }
                    var hostDraft by rememberSaveable { mutableStateOf(state.upstreamHost) }
                    var portDraft by rememberSaveable { mutableStateOf(state.upstreamPort.toString()) }
                    IosSegmentedControl(
                        options = listOf("直连", "HTTP", "SOCKS5"),
                        selectedIndex = when (selectedType) {
                            UpstreamType.DIRECT -> 0
                            UpstreamType.HTTP -> 1
                            UpstreamType.SOCKS5 -> 2
                        },
                        onSelect = { index ->
                            selectedType = when (index) {
                                1 -> UpstreamType.HTTP
                                2 -> UpstreamType.SOCKS5
                                else -> UpstreamType.DIRECT
                            }
                        }
                    )
                    Spacer(Modifier.height(10.dp))
                    IosTextField(
                        value = hostDraft,
                        onValueChange = { hostDraft = it },
                        placeholder = "代理主机，如 127.0.0.1"
                    )
                    Spacer(Modifier.height(8.dp))
                    IosTextField(
                        value = portDraft,
                        onValueChange = { portDraft = it.filter { ch -> ch.isDigit() } },
                        placeholder = "代理端口，如 7890"
                    )
                    Spacer(Modifier.height(10.dp))
                    IosButton(
                        text = "保存上游代理",
                        modifier = Modifier.fillMaxWidth(),
                        enabled = hostDraft.isNotBlank() && (portDraft.toIntOrNull() ?: 0) in 1..65535,
                        onClick = {
                            val port = portDraft.toIntOrNull()
                            if (port != null) {
                                viewModel.setUpstreamProxy(selectedType, hostDraft, port)
                                onShowMessage("已保存上游代理")
                            }
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    CaptionText(
                        text = "让强力模式的流量经其他 VPN 的本机代理出站（Clash 7890、v2rayNG 10808 等）；需同时开启强力模式。选择直连表示不经过上游。"
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(18.dp))
            IosCard(title = "外观") {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "主题",
                        style = IosType.body,
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    IosSegmentedControl(
                        options = listOf("跟随系统", "浅色", "深色"),
                        selectedIndex = when (state.themeMode) {
                            ThemeMode.SYSTEM -> 0
                            ThemeMode.LIGHT -> 1
                            ThemeMode.DARK -> 2
                        },
                        onSelect = { index ->
                            viewModel.setThemeMode(
                                when (index) {
                                    1 -> ThemeMode.LIGHT
                                    2 -> ThemeMode.DARK
                                    else -> ThemeMode.SYSTEM
                                }
                            )
                        }
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(18.dp))
            IosCard(title = "拦截响应") {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "被拦截域名的返回方式",
                        style = IosType.body,
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    IosSegmentedControl(
                        options = listOf("返回 NXDOMAIN", "返回 0.0.0.0"),
                        selectedIndex = if (state.blockResponse == BlockResponse.NXDOMAIN) 0 else 1,
                        onSelect = { index ->
                            viewModel.setBlockResponse(
                                if (index == 0) BlockResponse.NXDOMAIN else BlockResponse.ZERO
                            )
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    CaptionText(
                        text = "NXDOMAIN 表示域名不存在；0.0.0.0 会立即返回空地址，速度更快。"
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(18.dp))
            IosCard(title = "上游 DNS") {
                dnsOptions.forEachIndexed { index, option ->
                    if (index > 0) IosDivider()
                    val selected = state.dnsUpstream == option.first
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.setDnsUpstream(option.first) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.primary.copy(alpha = 0.12f))
                                .padding(6.dp)
                        ) {
                            IosIcon(type = IosIconType.GLOBE, tint = colors.primary, iconSize = 15.dp)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option.second,
                                style = IosType.body,
                                color = colors.textPrimary
                            )
                            CaptionText(text = option.first)
                        }
                        IosRadio(selected = selected)
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(18.dp))
            IosCard(title = "系统设置") {
                IosRow(
                    title = "无障碍服务",
                    subtitle = if (state.accessibilityEnabled) {
                        "已开启 · 开屏广告会被自动点击跳过"
                    } else {
                        "未开启 · 点此直接打开系统授权页"
                    },
                    icon = IosIconType.PERSON,
                    iconTint = if (state.accessibilityEnabled) colors.success else colors.warning,
                    showChevron = true,
                    onClick = onOpenAccessibility,
                    trailing = {
                        IosBadge(
                            text = if (state.accessibilityEnabled) "已开启" else "去授权",
                            color = if (state.accessibilityEnabled) colors.success else colors.warning
                        )
                    }
                )
                IosDivider()
                IosRow(
                    title = "VPN 设置",
                    subtitle = "在系统设置中管理净屏的 VPN 权限",
                    icon = IosIconType.SHIELD,
                    iconTint = colors.success,
                    showChevron = true,
                    onClick = onOpenVpnSettings
                )
                IosDivider()
                IosRow(
                    title = "电池优化",
                    subtitle = "关闭电池优化可避免后台被系统回收",
                    icon = IosIconType.BATTERY,
                    iconTint = colors.warning,
                    showChevron = true,
                    onClick = onOpenBatterySettings
                )
                IosDivider()
                IosRow(
                    title = "通知设置",
                    subtitle = "管理拦截统计与更新提醒",
                    icon = IosIconType.BELL,
                    iconTint = colors.danger,
                    showChevron = true,
                    onClick = onOpenNotificationSettings
                )
            }
        }

        item {
            Spacer(Modifier.height(18.dp))
            IosCard(title = "性能与后台") {
                IosRow(
                    title = "本应用内存",
                    subtitle = MemoryFormat.summary(state.memory) +
                        if (state.memory.lowMemory) " · 系统内存紧张" else "",
                    icon = IosIconType.SPEED,
                    iconTint = if (state.memory.lowMemory) colors.warning else colors.primary,
                    trailing = {
                        IosBadge(
                            text = when {
                                state.memory.pssMb <= 0 -> "采样中"
                                state.memory.lowMemory -> "偏高"
                                else -> "正常"
                            },
                            color = if (state.memory.lowMemory) colors.warning else colors.success
                        )
                    }
                )
                IosDivider()
                IosRow(
                    title = "后台常驻",
                    subtitle = "划掉最近任务后自动恢复防护；关闭则结束当前防护以省电",
                    icon = IosIconType.SHIELD,
                    iconTint = colors.success,
                    trailing = {
                        IosToggle(
                            checked = state.backgroundResident,
                            onCheckedChange = { viewModel.setBackgroundResident(it) }
                        )
                    }
                )
                IosDivider()
                IosRow(
                    title = "省内存模式",
                    subtitle = "内存紧张时自动压缩实时缓存与旧日志，拦截统计不受影响",
                    icon = IosIconType.BATTERY,
                    iconTint = colors.warning,
                    trailing = {
                        IosToggle(
                            checked = state.memorySaver,
                            onCheckedChange = { viewModel.setMemorySaver(it) }
                        )
                    }
                )
                IosDivider()
                IosRow(
                    title = "识别加速缓存",
                    subtitle = (if (state.cacheStats.isEmpty()) "统计中" else state.cacheStats) +
                        " · 同一域名只分类一次，来源应用只推定一次",
                    icon = IosIconType.SPEED,
                    iconTint = colors.primary
                )
                IosDivider()
                IosRow(
                    title = "立即释放内存",
                    subtitle = "清理实时流量与旧日志缓存，可随时再采集",
                    icon = IosIconType.REFRESH,
                    iconTint = colors.primary,
                    showChevron = true,
                    onClick = { onShowMessage(viewModel.releaseMemoryNow()) }
                )
            }
        }

        item {
            Spacer(Modifier.height(18.dp))
            IosCard(title = "数据") {
                IosRow(
                    title = "导出规则给其他 VPN",
                    subtitle = "生成域名列表与 Clash YAML 到 下载/DSH-Go/adshield/",
                    icon = IosIconType.EXPORT,
                    iconTint = colors.success,
                    showChevron = true,
                    onClick = {
                        viewModel.exportRules(context) { message -> onShowMessage(message) }
                    }
                )
                IosDivider()
                IosRow(
                    title = "备份设置",
                    subtitle = "把规则、白名单、应用选择与偏好导出为 JSON",
                    icon = IosIconType.DOC,
                    iconTint = colors.primary,
                    showChevron = true,
                    onClick = { exportBackup.launch(backupFileName) }
                )
                IosDivider()
                IosRow(
                    title = "恢复备份",
                    subtitle = "从 JSON 备份恢复设置，恢复前会再次确认",
                    icon = IosIconType.REFRESH,
                    iconTint = colors.warning,
                    showChevron = true,
                    onClick = { importBackup.launch(arrayOf("application/json")) }
                )
                IosDivider()
                IosRow(
                    title = "导出诊断",
                    subtitle = "生成一份本机状态与环境信息的文本文件",
                    icon = IosIconType.EXPORT,
                    iconTint = colors.primary,
                    showChevron = true,
                    onClick = {
                        viewModel.exportDiagnostics(context) { message ->
                            onShowMessage(
                                if (message.startsWith("导出失败")) "导出失败，请稍后再试"
                                else "诊断已导出：$message"
                            )
                        }
                    }
                )
                IosDivider()
                IosRow(
                    title = "清空日志",
                    subtitle = "删除本机保存的拦截与跳过记录",
                    icon = IosIconType.TRASH,
                    iconTint = colors.danger,
                    onClick = { confirmClearLogs = true }
                )
                IosDivider()
                IosRow(
                    title = "清空统计",
                    subtitle = "将今日拦截、累计拦截与跳过次数归零",
                    icon = IosIconType.TRASH,
                    iconTint = colors.danger,
                    onClick = { confirmClearStats = true }
                )
            }
        }

        item {
            Spacer(Modifier.height(18.dp))
            IosCard(title = "关于") {
                IosRow(
                    title = "净屏 AdShield",
                    subtitle = "版本 1.8.0 · 本地优先的广告拦截工具",
                    icon = IosIconType.SHIELD_CHECK,
                    iconTint = colors.success
                )
                IosDivider()
                IosRow(
                    title = "免责声明",
                    subtitle = "仅供个人学习与自用，请遵守服务条款与当地法律",
                    icon = IosIconType.INFO,
                    iconTint = colors.warning,
                    showChevron = true,
                    onClick = { showDisclaimer = true }
                )
                IosDivider()
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "隐私说明",
                        style = IosType.body,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(6.dp))
                    CaptionText(
                        text = "所有广告规则与拦截记录仅保存在本机，不上传服务器；应用不收集任何个人数据。"
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(20.dp))
            CaptionText(
                text = "净屏 AdShield · 1.8.0",
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(8.dp))
        }
    }

    if (confirmClearLogs) {
        IosConfirmDialog(
            title = "清空日志",
            message = "将删除本机保存的全部拦截与跳过记录，累计统计不会重置。",
            confirmText = "清空",
            destructive = true,
            onConfirm = {
                viewModel.clearLogs()
                onShowMessage("日志已清空")
            },
            onDismiss = { confirmClearLogs = false }
        )
    }

    if (confirmClearStats) {
        IosConfirmDialog(
            title = "清空统计",
            message = "今日拦截、累计拦截与累计跳过将归零，且不可恢复。",
            confirmText = "清空",
            destructive = true,
            onConfirm = {
                runCatching { AppGraph.stats.clearCounters() }
                onShowMessage("统计已清空")
            },
            onDismiss = { confirmClearStats = false }
        )
    }

    pendingBackup?.let { payload ->
        IosConfirmDialog(
            title = "恢复备份",
            message = "将恢复 " + payload.selectedPackages.size +
                " 个应用选择与全部规则、白名单和偏好设置，当前设置会被覆盖。",
            confirmText = "恢复",
            destructive = true,
            onConfirm = {
                val count = viewModel.applyBackup(payload)
                onShowMessage("已恢复 $count 项设置")
            },
            onDismiss = { pendingBackup = null }
        )
    }

    if (showDisclaimer) {
        IosConfirmDialog(
            title = "免责声明",
            message = "净屏是本地广告过滤与自动跳过工具，仅供个人学习和技术研究使用。" +
                "请遵守你所在地区的法律法规及相关应用的服务条款；因使用本工具造成的任何影响由使用者自行承担。" +
                "本工具与任何应用、广告平台无关联，也不保证拦截效果；如遇应用异常，请先暂停防护或加入白名单。",
            confirmText = "我已知晓",
            dismissText = "关闭",
            onConfirm = {},
            onDismiss = { showDisclaimer = false }
        )
    }
}