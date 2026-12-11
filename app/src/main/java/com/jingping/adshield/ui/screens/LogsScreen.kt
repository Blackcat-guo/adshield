package com.jingping.adshield.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jingping.adshield.data.BlockLog
import com.jingping.adshield.data.MemoryFormat
import com.jingping.adshield.data.TrafficAction
import com.jingping.adshield.data.TrafficChannel
import com.jingping.adshield.data.TrafficEvent
import com.jingping.adshield.ui.AppUiState
import com.jingping.adshield.ui.AppViewModel
import com.jingping.adshield.ui.components.CaptionText
import com.jingping.adshield.ui.components.IosBadge
import com.jingping.adshield.ui.components.IosCard
import com.jingping.adshield.ui.components.IosConfirmDialog
import com.jingping.adshield.ui.components.IosDivider
import com.jingping.adshield.ui.components.IosEmptyState
import com.jingping.adshield.ui.components.IosIcon
import com.jingping.adshield.ui.components.IosIconType
import com.jingping.adshield.ui.components.IosMetricTile
import com.jingping.adshield.ui.components.IosSegmentedControl
import com.jingping.adshield.ui.components.IosTextButton
import com.jingping.adshield.ui.components.IosTextField
import com.jingping.adshield.ui.components.LargeTitle
import com.jingping.adshield.ui.theme.IosTheme
import com.jingping.adshield.ui.theme.IosType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val logFilters = listOf("全部", "拦截", "跳过")
private val trafficFilters = listOf("全部", "已拦截", "已放行")

/**
 * 实时页：实时域名/IP 流量，以及历史拦截记录。
 * 实时数据只保存在内存中，最多 400 条；历史记录由 StatsStore 持久化。
 */
@Composable
fun LogsScreen(
    state: AppUiState,
    viewModel: AppViewModel,
    onShowMessage: (String) -> Unit
) {
    var segment by rememberSaveable { mutableStateOf(0) }
    var filter by rememberSaveable { mutableStateOf(0) }
    var trafficFilter by rememberSaveable { mutableStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showClearTrafficConfirm by remember { mutableStateOf(false) }
    val colors = IosTheme.colors

    val filteredLogs = when (filter) {
        1 -> state.logs.filter { it.kind == "BLOCK" }
        2 -> state.logs.filter { it.kind == "SKIP" }
        else -> state.logs
    }
    val needle = query.trim().lowercase()
    val filteredTraffic = state.traffic.events.filter { event ->
        val actionMatch = when (trafficFilter) {
            1 -> event.action == TrafficAction.BLOCKED
            2 -> event.action == TrafficAction.ALLOWED || event.action == TrafficAction.CACHED
            else -> true
        }
        val queryMatch = needle.isEmpty() ||
            event.host.contains(needle) ||
            (event.ip?.contains(needle) == true) ||
            (event.rule?.contains(needle, ignoreCase = true) == true)
        actionMatch && queryMatch
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)
    ) {
        item {
            LargeTitle(
                title = if (segment == 0) "实时" else "日志",
                subtitle = if (segment == 0) {
                    "经过 VPN 的请求实时显示 · 仅保存在内存"
                } else {
                    "共 " + state.logs.size + " 条记录 · 仅保存在本机"
                },
                modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 14.dp)
            )
        }

        item {
            IosSegmentedControl(
                options = listOf("实时流量", "拦截记录"),
                selectedIndex = segment,
                onSelect = { segment = it }
            )
        }

        if (segment == 0) {
            item {
                Spacer(Modifier.height(12.dp))
                TrafficStatusCard(
                    state = state,
                    onTogglePause = { viewModel.toggleTrafficPause() },
                    onClear = { showClearTrafficConfirm = true }
                )
            }

            item {
                Spacer(Modifier.height(12.dp))
                IosTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "搜索域名、IP 或规则",
                    singleLine = true
                )
            }

            item {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    trafficFilters.forEachIndexed { index, label ->
                        LogFilterChip(
                            text = label,
                            selected = trafficFilter == index,
                            onClick = { trafficFilter = index }
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = filteredTraffic.size.toString() + " 条",
                        fontSize = 12.sp,
                        color = colors.textTertiary
                    )
                }
            }

            item {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (state.traffic.paused) "已暂停刷新 · 后台仍在采集" else "实时刷新中 · 每 250ms 更新",
                    style = IosType.footnote,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(start = 16.dp, bottom = 8.dp)
                )
            }

            if (filteredTraffic.isEmpty()) {
                item {
                    IosEmptyState(
                        icon = IosIconType.SPEED,
                        title = if (state.traffic.total == 0) "暂无流量" else "没有匹配的流量",
                        subtitle = if (state.traffic.total == 0) {
                            "开启防护后，经过 VPN 的域名与 IP 会实时出现在这里"
                        } else {
                            "换个关键词或筛选条件试试"
                        }
                    )
                    CaptionText(
                        text = "实时列表不上传、不落盘；点右侧「拦截」可立即把该域名加入自定义规则。",
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            } else {
                itemsIndexed(filteredTraffic, key = { _, event -> event.id }) { index, event ->
                    if (index > 0) Spacer(Modifier.height(8.dp))
                    TrafficRow(
                        event = event,
                        onAllow = {
                            viewModel.setDomainAllowed(event.host, true)
                            onShowMessage("已放行 " + event.host)
                        },
                        onBlock = {
                            viewModel.setDomainAllowed(event.host, false)
                            onShowMessage("已拦截 " + event.host)
                        }
                    )
                }
            }
        } else {
            item {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    logFilters.forEachIndexed { index, label ->
                        LogFilterChip(
                            text = label,
                            selected = filter == index,
                            onClick = { filter = index }
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    IosTextButton(
                        text = "清空",
                        color = colors.danger,
                        enabled = state.logs.isNotEmpty(),
                        onClick = { showClearConfirm = true }
                    )
                }
            }

            item {
                Spacer(Modifier.height(12.dp))
                IosCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IosMetricTile(
                            value = state.todayBlocked.toString(),
                            label = "今日拦截",
                            modifier = Modifier.weight(1f),
                            tint = colors.danger
                        )
                        Box(
                            modifier = Modifier
                                .width(0.5.dp)
                                .height(28.dp)
                                .background(colors.separator)
                        )
                        IosMetricTile(
                            value = state.totalBlocked.toString(),
                            label = "累计拦截",
                            modifier = Modifier.weight(1f),
                            tint = colors.primary
                        )
                        Box(
                            modifier = Modifier
                                .width(0.5.dp)
                                .height(28.dp)
                                .background(colors.separator)
                        )
                        IosMetricTile(
                            value = state.totalSkipped.toString(),
                            label = "累计跳过",
                            modifier = Modifier.weight(1f),
                            tint = colors.success
                        )
                    }
                }
            }

            if (state.topDomains.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(18.dp))
                    TopDomainsCard(state)
                }
            }

            item {
                Spacer(Modifier.height(18.dp))
                Text(
                    text = if (filter == 0) "全部记录" else logFilters[filter] + "记录",
                    style = IosType.footnote,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(start = 16.dp, bottom = 8.dp)
                )
            }

            if (filteredLogs.isEmpty()) {
                item {
                    IosEmptyState(
                        icon = IosIconType.LOGS,
                        title = "暂无记录",
                        subtitle = "被拦截或跳过的广告会显示在这里"
                    )
                    CaptionText(
                        text = "日志最多保留最近若干条，清空后不可恢复。",
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            } else {
                itemsIndexed(filteredLogs) { index, log ->
                    if (index > 0) Spacer(Modifier.height(8.dp))
                    LogRow(log)
                }
            }
        }
    }

    if (showClearConfirm) {
        IosConfirmDialog(
            title = "清空日志",
            message = "将删除本机保存的全部拦截与跳过记录，累计统计不会重置。",
            confirmText = "清空",
            destructive = true,
            onConfirm = {
                viewModel.clearLogs()
                onShowMessage("日志已清空")
            },
            onDismiss = { showClearConfirm = false }
        )
    }

    if (showClearTrafficConfirm) {
        IosConfirmDialog(
            title = "清空实时列表",
            message = "仅清空当前内存中的实时流量列表，不影响拦截统计与历史日志。",
            confirmText = "清空",
            destructive = true,
            onConfirm = {
                viewModel.clearTraffic()
                onShowMessage("实时列表已清空")
            },
            onDismiss = { showClearTrafficConfirm = false }
        )
    }
}

@Composable
private fun TrafficStatusCard(
    state: AppUiState,
    onTogglePause: () -> Unit,
    onClear: () -> Unit
) {
    val colors = IosTheme.colors
    val traffic = state.traffic
    IosCard {
        Column(modifier = Modifier.padding(vertical = 16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IosMetricTile(
                    value = traffic.ratePerSecond.toString(),
                    label = "条/秒",
                    modifier = Modifier.weight(1f),
                    tint = colors.primary
                )
                Box(
                    modifier = Modifier
                        .width(0.5.dp)
                        .height(28.dp)
                        .background(colors.separator)
                )
                IosMetricTile(
                    value = traffic.total.toString(),
                    label = "已采样",
                    modifier = Modifier.weight(1f),
                    tint = colors.textPrimary
                )
                Box(
                    modifier = Modifier
                        .width(0.5.dp)
                        .height(28.dp)
                        .background(colors.separator)
                )
                IosMetricTile(
                    value = traffic.blocked.toString(),
                    label = "已拦截",
                    modifier = Modifier.weight(1f),
                    tint = colors.danger
                )
            }
            IosDivider(startIndent = 16.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (state.vpnRunning) colors.success else colors.textTertiary)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (state.vpnRunning) {
                        "防护运行中 · 放行 " + traffic.allowed + " · 错误 " + traffic.errors
                    } else {
                        "防护未开启 · 打开首页开关后开始采集"
                    },
                    fontSize = 12.sp,
                    color = colors.textSecondary,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                IosTextButton(
                    text = if (traffic.paused) "继续" else "暂停",
                    onClick = onTogglePause
                )
                IosTextButton(
                    text = "清空",
                    color = colors.danger,
                    enabled = traffic.total > 0,
                    onClick = onClear
                )
            }
            IosDivider(startIndent = 16.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "本应用内存", fontSize = 12.sp, color = colors.textSecondary)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = MemoryFormat.orDash(state.memory.pssMb),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "系统可用 " + MemoryFormat.orDash(state.memory.systemAvailableMb),
                    fontSize = 11.sp,
                    color = colors.textTertiary
                )
            }
        }
    }
}

@Composable
private fun TrafficRow(
    event: TrafficEvent,
    onAllow: () -> Unit,
    onBlock: () -> Unit
) {
    val colors = IosTheme.colors
    val isBlocked = event.action == TrafficAction.BLOCKED
    val tint = when (event.action) {
        TrafficAction.BLOCKED -> colors.danger
        TrafficAction.ALLOWED -> colors.success
        TrafficAction.CACHED -> colors.primary
        TrafficAction.ERROR -> colors.warning
    }
    val label = when (event.action) {
        TrafficAction.BLOCKED -> "拦截"
        TrafficAction.ALLOWED -> "放行"
        TrafficAction.CACHED -> "缓存"
        TrafficAction.ERROR -> "错误"
    }
    val icon = when (event.action) {
        TrafficAction.BLOCKED -> IosIconType.BLOCK
        TrafficAction.ALLOWED -> IosIconType.CHECK
        TrafficAction.CACHED -> IosIconType.REFRESH
        TrafficAction.ERROR -> IosIconType.INFO
    }
    val channel = when (event.channel) {
        TrafficChannel.DNS -> "DNS"
        TrafficChannel.HTTP -> "HTTP"
        TrafficChannel.HTTPS -> "HTTPS"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.card)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(tint.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center
        ) {
            IosIcon(type = icon, tint = tint, iconSize = 16.dp)
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = event.host.ifEmpty { event.ip ?: "未知地址" },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                IosBadge(text = label, color = tint)
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = buildString {
                    append(channel)
                    if (event.port > 0) append(" · ").append(event.port)
                    if (!event.ip.isNullOrBlank() && event.ip != event.host) append(" · ").append(event.ip)
                    if (event.latencyMs > 0) append(" · ").append(event.latencyMs).append("ms")
                },
                fontSize = 11.sp,
                color = colors.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = event.rule?.takeIf { it.isNotBlank() }?.let { "规则 " + it } ?: "未命中规则",
                    fontSize = 11.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatLogTime(event.time),
                    fontSize = 11.sp,
                    color = colors.textTertiary
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        IosTextButton(
            text = if (isBlocked) "放行" else "拦截",
            color = if (isBlocked) colors.success else colors.danger,
            onClick = if (isBlocked) onAllow else onBlock
        )
    }
}

@Composable
private fun TopDomainsCard(state: AppUiState) {
    val colors = IosTheme.colors
    val max = (state.topDomains.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
    IosCard(title = "拦截最多的域名") {
        state.topDomains.forEachIndexed { index, item ->
            if (index > 0) IosDivider(startIndent = 16.dp)
            val fraction = (item.second.toFloat() / max).coerceIn(0.06f, 1f)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 9.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.first,
                        fontSize = 13.sp,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = item.second.toString() + " 次",
                        fontSize = 12.sp,
                        color = colors.textSecondary
                    )
                }
                Spacer(Modifier.height(5.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(colors.fill)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(3.dp))
                            .background(colors.primary)
                    )
                }
            }
        }
    }
}

@Composable
private fun LogFilterChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val colors = IosTheme.colors
    Text(
        text = text,
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        color = if (selected) Color.White else colors.textSecondary,
        modifier = Modifier
            .clip(RoundedCornerShape(15.dp))
            .background(if (selected) colors.primary else colors.fill)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        maxLines = 1
    )
}

@Composable
private fun LogRow(log: BlockLog) {
    val colors = IosTheme.colors
    val tint = when (log.kind) {
        "BLOCK" -> colors.danger
        "SKIP" -> colors.warning
        else -> colors.primary
    }
    val label = when (log.kind) {
        "BLOCK" -> "拦截"
        "SKIP" -> "跳过"
        else -> "信息"
    }
    val icon = when (log.kind) {
        "BLOCK" -> IosIconType.BLOCK
        "SKIP" -> IosIconType.SKIP
        else -> IosIconType.INFO
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.card)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(tint.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center
        ) {
            IosIcon(type = icon, tint = tint, iconSize = 16.dp)
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IosBadge(text = label, color = tint)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatLogTime(log.time),
                    fontSize = 11.sp,
                    color = colors.textTertiary
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = log.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (log.detail.isNotBlank()) {
                Text(
                    text = log.detail,
                    fontSize = 12.sp,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

private fun formatLogTime(millis: Long): String =
    SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(millis))
