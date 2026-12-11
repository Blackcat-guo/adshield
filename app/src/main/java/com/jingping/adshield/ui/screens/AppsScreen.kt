package com.jingping.adshield.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.jingping.adshield.data.FilterMode
import com.jingping.adshield.ui.AppUiState
import com.jingping.adshield.ui.AppViewModel
import com.jingping.adshield.ui.InstalledApp
import com.jingping.adshield.ui.components.CaptionText
import com.jingping.adshield.ui.components.IosBadge
import com.jingping.adshield.ui.components.IosButton
import com.jingping.adshield.ui.components.IosCard
import com.jingping.adshield.ui.components.IosEmptyState
import com.jingping.adshield.ui.components.IosIcon
import com.jingping.adshield.ui.components.IosIconType
import com.jingping.adshield.ui.components.IosRow
import com.jingping.adshield.ui.components.IosSegmentedControl
import com.jingping.adshield.ui.components.IosTextField
import com.jingping.adshield.ui.components.LargeTitle
import com.jingping.adshield.ui.theme.IosTheme
import com.jingping.adshield.ui.theme.IosType
import kotlin.math.abs

private const val FANQIE_PACKAGE = "com.dragon.read"

private val avatarColors = listOf(
    Color(0xFFFF9500),
    Color(0xFFFF3B30),
    Color(0xFF34C759),
    Color(0xFF007AFF),
    Color(0xFF5856D6),
    Color(0xFFAF52DE),
    Color(0xFFFF2D55),
    Color(0xFF00C7BE)
)

/** 应用页：智能推荐、全局 / 仅选中模式、搜索与逐应用勾选。 */
@Composable
fun AppsScreen(
    state: AppUiState,
    viewModel: AppViewModel,
    onOpenAccessibility: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val colors = IosTheme.colors
    val recommendedCount = state.installedApps.count { it.recommended }
    val filtered = if (query.isBlank()) {
        state.installedApps
    } else {
        val keyword = query.trim()
        state.installedApps.filter {
            it.label.contains(keyword, ignoreCase = true) || it.packageName.contains(keyword, ignoreCase = true)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LargeTitle(
            title = "应用",
            subtitle = "已选择 " + state.selectedPackages.size + " 个 · 推荐 " + recommendedCount + " 个",
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 14.dp)
        )

        IosSegmentedControl(
            options = listOf("全局过滤", "仅选中"),
            selectedIndex = if (state.filterMode == FilterMode.ALL) 0 else 1,
            onSelect = { index ->
                viewModel.setFilterMode(if (index == 0) FilterMode.ALL else FilterMode.SELECTED)
            },
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IosTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = "搜索应用名称或包名",
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            if (query.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "清除",
                    fontSize = 15.sp,
                    color = colors.primary,
                    modifier = Modifier
                        .clickable { query = "" }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        IosCard {
            IosRow(
                title = if (state.filterMode == FilterMode.ALL) "全局过滤已开启" else "仅过滤选中的应用",
                subtitle = if (state.filterMode == FilterMode.ALL) {
                    "所有应用的广告域名都会被拦截"
                } else {
                    "只有勾选的应用会被过滤，其余应用不受影响"
                },
                icon = IosIconType.INFO,
                iconTint = colors.primary
            )
        }

        Spacer(Modifier.height(12.dp))

        if (!state.accessibilityEnabled) {
            IosCard {
                IosRow(
                    title = "开启无障碍，自动跳过开屏广告",
                    subtitle = "授权后，开屏广告出现时会自动点击「跳过」",
                    icon = IosIconType.SKIP,
                    iconTint = colors.warning,
                    showChevron = true,
                    onClick = onOpenAccessibility,
                    trailing = {
                        IosBadge(text = "去授权", color = colors.warning)
                    }
                )
            }
            Spacer(Modifier.height(12.dp))
        }

        IosCard(title = "智能推荐") {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "一键选出需要过滤的应用",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(5.dp))
                CaptionText(
                    text = "自动勾选阅读、视频、游戏、工具、购物类；跳过支付、银行、浏览器与输入法。推荐仅供参考，可再手动调整。"
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IosButton(
                        text = if (recommendedCount == 0) "正在识别…" else "一键选择 " + recommendedCount + " 个",
                        enabled = recommendedCount > 0,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val count = viewModel.autoSelectAdApps()
                            onShowMessage(if (count > 0) "已选择 $count 个推荐应用" else "没有识别到推荐应用")
                        }
                    )
                    IosButton(
                        text = "清空",
                        enabled = state.selectedPackages.isNotEmpty(),
                        color = colors.fill,
                        textColor = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            viewModel.clearSelectedApps()
                            onShowMessage("已清空选择")
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            IosEmptyState(
                icon = IosIconType.SEARCH,
                title = if (query.isBlank()) "没有可显示的应用" else "没有匹配的应用",
                subtitle = if (query.isBlank()) "应用列表加载中，请稍候" else "换个关键词试试",
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    AppRow(
                        app = app,
                        selected = state.selectedPackages.contains(app.packageName),
                        onToggle = { viewModel.toggleApp(app.packageName) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AppRow(app: InstalledApp, selected: Boolean, onToggle: () -> Unit) {
    val colors = IosTheme.colors
    val letter = app.label.trim().take(1).uppercase().ifBlank { "?" }
    val avatarColor = avatarColors[abs(app.label.hashCode()) % avatarColors.size]

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.card)
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(avatarColor),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = letter,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = app.label,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (app.packageName == FANQIE_PACKAGE) {
                    Spacer(Modifier.width(6.dp))
                    IosBadge(text = "预置", color = colors.success)
                }
                if (app.isSystem) {
                    Spacer(Modifier.width(6.dp))
                    IosBadge(text = "系统", color = colors.textSecondary)
                }
                if (app.recommended) {
                    Spacer(Modifier.width(6.dp))
                    IosBadge(text = "推荐", color = colors.primary)
                }
            }
            Text(
                text = app.packageName,
                fontSize = 11.sp,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (app.recommended && app.reason.isNotBlank()) {
                Text(
                    text = app.reason,
                    fontSize = 10.sp,
                    color = colors.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        CheckCircle(selected = selected)
    }
}

@Composable
private fun CheckCircle(selected: Boolean) {
    val colors = IosTheme.colors
    if (selected) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(colors.primary),
            contentAlignment = Alignment.Center
        ) {
            IosIcon(type = IosIconType.CHECK, tint = Color.White, iconSize = 13.dp)
        }
    } else {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .border(width = 1.5.dp, color = colors.separator, shape = CircleShape)
        )
    }
}
