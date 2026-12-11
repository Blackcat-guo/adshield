package com.jingping.adshield.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jingping.adshield.ui.HealthItem
import com.jingping.adshield.ui.HealthReport
import com.jingping.adshield.ui.RuleTestResult
import com.jingping.adshield.ui.components.CaptionText
import com.jingping.adshield.ui.components.IosBadge
import com.jingping.adshield.ui.components.IosButton
import com.jingping.adshield.ui.components.IosCard
import com.jingping.adshield.ui.components.IosDivider
import com.jingping.adshield.ui.components.IosEmptyState
import com.jingping.adshield.ui.components.IosIcon
import com.jingping.adshield.ui.components.IosIconButton
import com.jingping.adshield.ui.components.IosIconType
import com.jingping.adshield.ui.components.IosSectionHeader
import com.jingping.adshield.ui.theme.IosTheme
import com.jingping.adshield.ui.theme.IosType

/** 一键体检弹窗：展示健康检查项与域名命中测试。 */
@Composable
fun HealthSheet(
    report: HealthReport,
    onDismiss: () -> Unit
) {
    val colors = IosTheme.colors
    val passed = report.items.count { it.ok }
    val total = report.items.size

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.card)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.success.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        IosIcon(type = IosIconType.SHIELD_CHECK, tint = colors.success, iconSize = 22.dp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "一键体检",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        CaptionText(
                            text = if (total == 0) "检查防护链路与规则状态" else "$passed / $total 项通过"
                        )
                    }
                    IosIconButton(
                        icon = IosIconType.CLOSE,
                        onClick = onDismiss,
                        tint = colors.textSecondary,
                        contentDescription = "关闭",
                        iconSize = 16.dp
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                ) {
                    if (report.items.isEmpty()) {
                        IosEmptyState(
                            icon = IosIconType.SHIELD_CHECK,
                            title = "还没有体检结果",
                            subtitle = "点击首页「一键体检」生成检查报告"
                        )
                    } else {
                        IosCard {
                            report.items.forEachIndexed { index, item ->
                                if (index > 0) IosDivider(startIndent = 16.dp)
                                HealthItemRow(item)
                            }
                        }
                    }

                    if (report.tests.isNotEmpty()) {
                        IosSectionHeader(text = "域名测试")
                        IosCard {
                            report.tests.forEachIndexed { index, test ->
                                if (index > 0) IosDivider(startIndent = 16.dp)
                                DomainTestRow(test)
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                }

                Column(modifier = Modifier.padding(16.dp)) {
                    IosButton(
                        text = "完成",
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun HealthItemRow(item: HealthItem) {
    val colors = IosTheme.colors
    val tint = if (item.ok) colors.success else colors.danger
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            IosIcon(
                type = if (item.ok) IosIconType.CHECK else IosIconType.CLOSE,
                tint = tint,
                iconSize = 13.dp
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary
            )
            if (item.detail.isNotBlank()) {
                Text(
                    text = item.detail,
                    fontSize = 12.sp,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        IosBadge(
            text = if (item.ok) "正常" else "异常",
            color = tint
        )
    }
}

@Composable
private fun DomainTestRow(test: RuleTestResult) {
    val colors = IosTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IosIcon(
            type = if (test.blocked) IosIconType.BLOCK else IosIconType.INFO,
            tint = if (test.blocked) colors.success else colors.textTertiary,
            iconSize = 16.dp
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = test.domain,
                fontSize = 13.sp,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (test.rule.isNotBlank()) {
                Text(
                    text = test.rule,
                    fontSize = 11.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        IosBadge(
            text = if (test.blocked) "已拦截" else "未命中",
            color = if (test.blocked) colors.success else colors.warning
        )
    }
}
