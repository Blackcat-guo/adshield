package com.jingping.adshield.ui.screens

import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jingping.adshield.data.BlockLog
import com.jingping.adshield.data.MemoryFormat
import com.jingping.adshield.ui.AppUiState
import com.jingping.adshield.ui.AppViewModel
import com.jingping.adshield.ui.HealthReport
import com.jingping.adshield.ui.components.BarChart
import com.jingping.adshield.ui.components.CaptionText
import com.jingping.adshield.ui.components.ChartLegend
import com.jingping.adshield.ui.components.DonutChart
import com.jingping.adshield.ui.components.IosButton
import com.jingping.adshield.ui.components.IosCard
import com.jingping.adshield.ui.components.IosDivider
import com.jingping.adshield.ui.components.IosEmptyState
import com.jingping.adshield.ui.components.IosIcon
import com.jingping.adshield.ui.components.IosIconType
import com.jingping.adshield.ui.components.IosMetricTile
import com.jingping.adshield.ui.components.IosRow
import com.jingping.adshield.ui.components.IosToggle
import com.jingping.adshield.ui.components.LargeTitle
import com.jingping.adshield.ui.components.LineChart
import com.jingping.adshield.ui.theme.IosTheme
import com.jingping.adshield.ui.theme.IosType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

private const val FANQIE_PACKAGE = "com.dragon.read"
private const val HERO_BLUE = 0xFF0A84FF
private const val HERO_INDIGO = 0xFF5E5CE6
private const val HERO_GRAY = 0xFF8E8E93
private const val HERO_GRAY_LIGHT = 0xFFAEAEB2

/** 首页：防护开关、统计、快捷操作与最近拦截。 */
@Composable
fun HomeScreen(
    state: AppUiState,
    viewModel: AppViewModel,
    onToggleVpn: (Boolean) -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenRules: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val colors = IosTheme.colors
    val context = LocalContext.current
    val health by viewModel.health.collectAsStateWithLifecycle()
    var healthReport by remember { mutableStateOf<HealthReport?>(null) }
    var healthVisible by rememberSaveable { mutableStateOf(false) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    val fanqieInstalled = remember(context) {
        runCatching { context.packageManager.getPackageInfo(FANQIE_PACKAGE, 0) }.isSuccess
    }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    LaunchedEffect(state.message) {
        val message = state.message
        if (!message.isNullOrBlank()) onShowMessage(message)
    }

    val paused = state.vpnRunning && state.pausedUntil > now
    val needsAttention = !state.vpnRunning || !state.accessibilityEnabled || !fanqieInstalled

    fun openHealthCheck() {
        healthReport = viewModel.buildHealthReport(context)
        healthVisible = true
    }

    fun openFanqie() {
        val intent = context.packageManager.getLaunchIntentForPackage(FANQIE_PACKAGE)
        if (intent == null) {
            onShowMessage("未检测到番茄小说，请先安装")
        } else {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
                .onFailure { onShowMessage("无法打开番茄小说") }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        LargeTitle(
            title = "净屏",
            subtitle = formatToday(),
            modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 16.dp)
        )

        StatusHero(
            running = state.vpnRunning,
            paused = paused,
            pausedUntil = state.pausedUntil,
            skipEnabled = state.skipEnabled,
            accessibilityEnabled = state.accessibilityEnabled,
            onToggle = { onToggleVpn(state.vpnRunning) }
        )

        Spacer(Modifier.height(10.dp))

        IosCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IosMetricTile(
                    value = formatCount(state.todayBlocked),
                    label = "今日拦截",
                    modifier = Modifier.weight(1f),
                    tint = colors.danger
                )
                MetricDivider()
                IosMetricTile(
                    value = formatCount(state.totalBlocked),
                    label = "累计拦截",
                    modifier = Modifier.weight(1f),
                    tint = colors.primary
                )
                MetricDivider()
                IosMetricTile(
                    value = formatCount(state.totalSkipped),
                    label = "累计跳过",
                    modifier = Modifier.weight(1f),
                    tint = colors.success
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        IosCard(title = "最近 12 小时") {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    CaptionText(text = "经过 VPN 的请求")
                    Text(
                        text = state.hourlyTraffic.sum().toString() + " 次",
                        fontSize = 13.sp,
                        color = colors.textSecondary
                    )
                }
                Spacer(Modifier.height(6.dp))
                LineChart(values = state.hourlyTraffic, lineColor = colors.primary)
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    CaptionText(text = "被拦截的请求")
                    Text(
                        text = state.hourlyBlocked.sum().toString() + " 次",
                        fontSize = 13.sp,
                        color = colors.textSecondary
                    )
                }
                Spacer(Modifier.height(6.dp))
                BarChart(values = state.hourlyBlocked, barColor = colors.danger)
                Spacer(Modifier.height(8.dp))
                CaptionText(text = "左侧为 12 小时前，右侧为当前；只统计本机内存中的最近数据。")
            }
        }

        Spacer(Modifier.height(18.dp))

        if (state.domainClasses.isNotEmpty()) {
            val allSlices = state.domainClasses.map { it.first to it.second.sumOf { usage -> usage.count } }
            val shown = allSlices.take(4)
            val restCount = allSlices.drop(4).sumOf { it.second }
            val slices = if (restCount > 0) shown + ("其他" to restCount) else shown
            val total = slices.sumOf { it.second }
            val palette = listOf(colors.primary, colors.success, colors.warning, colors.danger, colors.textTertiary)
            IosCard(title = "域名分类占比") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DonutChart(
                        slices = slices,
                        colorsList = palette,
                        centerTitle = total.toString(),
                        centerCaption = "次请求"
                    )
                    Spacer(Modifier.width(16.dp))
                    ChartLegend(
                        items = slices.mapIndexed { index, slice ->
                            Triple(slice.first, slice.second, palette[index % palette.size])
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
        }

        if (needsAttention) {
            IosCard(title = "需要处理") {
                if (!state.vpnRunning) {
                    IosRow(
                        title = "开启 VPN 防护",
                        subtitle = "在本机拦截广告域名，不经过服务器",
                        icon = IosIconType.SHIELD,
                        iconTint = colors.primary,
                        showChevron = true,
                        onClick = { onToggleVpn(false) }
                    )
                    IosDivider()
                }
                if (!state.accessibilityEnabled) {
                    IosRow(
                        title = "开启无障碍服务",
                        subtitle = "用于自动跳过开屏广告",
                        icon = IosIconType.PERSON,
                        iconTint = colors.warning,
                        showChevron = true,
                        onClick = onOpenAccessibility
                    )
                    if (!fanqieInstalled) IosDivider()
                }
                if (!fanqieInstalled) {
                    IosRow(
                        title = "安装番茄小说",
                        subtitle = "已为 com.dragon.read 预置跳过策略",
                        icon = IosIconType.DOC,
                        iconTint = colors.success,
                        showChevron = true,
                        onClick = { onShowMessage("请先在应用商店安装番茄小说") }
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
        }

        IosCard(title = "防护") {
            IosRow(
                title = "生效规则",
                subtitle = "内置分组与自定义规则",
                icon = IosIconType.LIST,
                iconTint = colors.primary,
                showChevron = true,
                onClick = onOpenRules,
                trailing = {
                    Text(
                        text = state.ruleTotal.toString() + " 条",
                        fontSize = 15.sp,
                        color = colors.textSecondary
                    )
                }
            )
            IosDivider()
            IosRow(
                title = "今日拦截",
                subtitle = "实时统计，仅保存在本机",
                icon = IosIconType.BLOCK,
                iconTint = colors.danger,
                trailing = {
                    Text(
                        text = formatCount(state.todayBlocked),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                }
            )
            IosDivider()
            IosRow(
                title = "本应用内存",
                subtitle = "堆 " + state.memory.heapUsedMb + "/" + state.memory.heapMaxMb +
                    " MB · 系统可用 " + MemoryFormat.orDash(state.memory.systemAvailableMb),
                icon = IosIconType.SPEED,
                iconTint = if (state.memory.lowMemory) colors.warning else colors.success,
                trailing = {
                    Text(
                        text = MemoryFormat.orDash(state.memory.pssMb),
                        fontSize = 15.sp,
                        color = colors.textSecondary
                    )
                }
            )
        }

        Spacer(Modifier.height(18.dp))

        IosCard(title = "快捷操作") {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickAction(
                        title = "一键体检",
                        subtitle = "检查防护状态",
                        icon = IosIconType.SHIELD_CHECK,
                        tint = colors.primary,
                        modifier = Modifier.weight(1f),
                        onClick = { openHealthCheck() }
                    )
                    QuickAction(
                        title = "番茄小说",
                        subtitle = if (fanqieInstalled) "启动应用" else "未安装",
                        icon = IosIconType.PLAY,
                        tint = colors.success,
                        modifier = Modifier.weight(1f),
                        onClick = { openFanqie() }
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickAction(
                        title = if (paused) "恢复防护" else "暂停 10 分钟",
                        subtitle = if (paused) "立即恢复拦截" else "临时放行全部域名",
                        icon = IosIconType.PAUSE,
                        tint = colors.warning,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (paused) {
                                viewModel.pauseFor(0)
                                onShowMessage("已恢复防护")
                            } else {
                                viewModel.pauseFor(10)
                                onShowMessage("已暂停 10 分钟")
                            }
                        }
                    )
                    QuickAction(
                        title = "规则中心",
                        subtitle = state.ruleTotal.toString() + " 条规则",
                        icon = IosIconType.LIST,
                        tint = colors.primary,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenRules
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        IosCard(title = "最近拦截") {
            val recent = state.logs.filter { it.kind == "BLOCK" }.take(3)
            if (recent.isEmpty()) {
                IosEmptyState(
                    icon = IosIconType.SHIELD,
                    title = "还没有拦截记录",
                    subtitle = "开启防护后，被拦截的域名会显示在这里"
                )
            } else {
                recent.forEachIndexed { index, log ->
                    if (index > 0) IosDivider()
                    RecentLogRow(log)
                }
            }
        }

        if (state.topDomains.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            IosCard(title = "拦截最多的域名") {
                state.topDomains.take(3).forEachIndexed { index, item ->
                    if (index > 0) IosDivider()
                    TopDomainRow(rank = index + 1, domain = item.first, count = item.second)
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        IosCard(title = "番茄小说验证") {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.success.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        IosIcon(type = IosIconType.DOC, tint = colors.success, iconSize = 19.dp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "番茄小说",
                            style = IosType.body,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                        CaptionText(
                            text = if (fanqieInstalled) "已安装 · com.dragon.read" else "未安装 · 请先安装应用"
                        )
                    }
                    HeroStatusInline(ok = fanqieInstalled, text = if (fanqieInstalled) "已就绪" else "待安装")
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    CheckChip(text = "无障碍", ok = state.accessibilityEnabled)
                    CheckChip(text = "VPN", ok = state.vpnRunning)
                    CheckChip(text = "广告跳过", ok = state.skipEnabled)
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IosButton(
                        text = "打开番茄小说",
                        onClick = { openFanqie() },
                        modifier = Modifier.weight(1f)
                    )
                    IosButton(
                        text = "去体检",
                        onClick = { openHealthCheck() },
                        modifier = Modifier.weight(1f),
                        color = colors.success
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        CaptionText(
            text = "所有广告规则与拦截记录仅保存在本机，不上传服务器。",
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Spacer(Modifier.height(24.dp))
    }

    if (healthVisible) {
        HealthSheet(
            report = healthReport ?: health,
            onDismiss = { healthVisible = false }
        )
    }
}

@Composable
private fun StatusHero(
    running: Boolean,
    paused: Boolean,
    pausedUntil: Long,
    skipEnabled: Boolean,
    accessibilityEnabled: Boolean,
    onToggle: () -> Unit
) {
    val startColor = if (running) Color(HERO_BLUE) else Color(HERO_GRAY)
    val endColor = if (running) Color(HERO_INDIGO) else Color(HERO_GRAY_LIGHT)
    IosCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(startColor, endColor)))
                .padding(horizontal = 18.dp, vertical = 18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    IosIcon(type = IosIconType.SHIELD, tint = Color.White, iconSize = 27.dp)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (running) "防护已开启" else "防护已关闭",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White.copy(alpha = 0.22f))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = if (running) "运行中" else "已停止",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = when {
                            paused -> "已暂停 · " + formatTimeOfDay(pausedUntil) + " 后自动恢复"
                            running -> "DNS 过滤 · 广告跳过"
                            else -> "开启后自动拦截广告与追踪域名"
                        },
                        fontSize = 13.sp,
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IosToggle(checked = running, onCheckedChange = { onToggle() })
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroChip(text = "DNS 过滤", ok = running)
                HeroChip(text = "无障碍", ok = accessibilityEnabled)
                HeroChip(text = "广告跳过", ok = skipEnabled)
            }
        }
    }
}

@Composable
private fun HeroChip(text: String, ok: Boolean) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = 0.16f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (ok) Color(0xFF8DF5A8) else Color.White.copy(alpha = 0.45f))
        )
        Spacer(Modifier.width(5.dp))
        Text(text = text, fontSize = 11.sp, color = Color.White.copy(alpha = 0.95f), maxLines = 1)
    }
}

@Composable
private fun MetricDivider() {
    Box(
        modifier = Modifier
            .width(0.5.dp)
            .height(28.dp)
            .background(IosTheme.colors.separator)
    )
}

@Composable
private fun QuickAction(
    title: String,
    subtitle: String,
    icon: IosIconType,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = IosTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.fill.copy(alpha = 0.55f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            IosIcon(type = icon, tint = tint, iconSize = 17.dp)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            fontSize = 11.sp,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RecentLogRow(log: BlockLog) {
    val colors = IosTheme.colors
    val tint = when (log.kind) {
        "BLOCK" -> colors.danger
        "SKIP" -> colors.warning
        else -> colors.primary
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(tint.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center
        ) {
            IosIcon(
                type = if (log.kind == "SKIP") IosIconType.SKIP else IosIconType.SHIELD,
                tint = tint,
                iconSize = 15.dp
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = log.title,
                fontSize = 15.sp,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (log.detail.isNotBlank()) {
                Text(
                    text = log.detail,
                    fontSize = 12.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(text = formatClock(log.time), fontSize = 11.sp, color = colors.textTertiary, maxLines = 1)
    }
}

@Composable
private fun TopDomainRow(rank: Int, domain: String, count: Int) {
    val colors = IosTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(colors.fill),
            contentAlignment = Alignment.Center
        ) {
            Text(text = rank.toString(), fontSize = 11.sp, color = colors.textSecondary)
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = domain,
            fontSize = 14.sp,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(text = count.toString() + " 次", fontSize = 13.sp, color = colors.textSecondary)
    }
}

@Composable
private fun CheckChip(text: String, ok: Boolean) {
    val colors = IosTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (ok) colors.success else colors.danger)
        )
        Spacer(Modifier.width(5.dp))
        Text(text = text, fontSize = 12.sp, color = colors.textSecondary)
    }
}

@Composable
private fun HeroStatusInline(ok: Boolean, text: String) {
    val colors = IosTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (ok) colors.success else colors.warning)
        )
        Spacer(Modifier.width(5.dp))
        Text(text = text, fontSize = 12.sp, color = colors.textSecondary)
    }
}

private fun formatToday(): String =
    SimpleDateFormat("M月d日 EEEE", Locale.SIMPLIFIED_CHINESE).format(Date())

private fun formatClock(millis: Long): String =
    SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(millis))

private fun formatTimeOfDay(millis: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))

private fun formatCount(value: Int): String =
    if (value >= 10_000) String.format(Locale.getDefault(), "%.1f万", value / 10_000.0) else value.toString()
