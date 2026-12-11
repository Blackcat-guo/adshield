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
import com.jingping.adshield.ui.components.IosTextButton
import com.jingping.adshield.ui.components.LargeTitle
import com.jingping.adshield.ui.theme.IosTheme
import com.jingping.adshield.ui.theme.IosType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val logFilters = listOf("全部", "拦截", "跳过")

/** 日志页：筛选、统计、Top 域名与拦截记录。 */
@Composable
fun LogsScreen(
    state: AppUiState,
    viewModel: AppViewModel,
    onShowMessage: (String) -> Unit
) {
    var filter by rememberSaveable { mutableStateOf(0) }
    var showClearConfirm by remember { mutableStateOf(false) }
    val colors = IosTheme.colors

    val filteredLogs = when (filter) {
        1 -> state.logs.filter { it.kind == "BLOCK" }
        2 -> state.logs.filter { it.kind == "SKIP" }
        else -> state.logs
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)
    ) {
        item {
            LargeTitle(
                title = "日志",
                subtitle = "共 " + state.logs.size + " 条记录 · 仅保存在本机",
                modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 14.dp)
            )
        }

        item {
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
