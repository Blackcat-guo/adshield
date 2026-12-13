package com.jingping.adshield.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jingping.adshield.core.AppDomainHit
import com.jingping.adshield.core.AppOrigin
import com.jingping.adshield.core.AppRef
import com.jingping.adshield.core.AppRuleDigest
import com.jingping.adshield.ui.components.AppIcon
import com.jingping.adshield.ui.components.IosBadge
import com.jingping.adshield.ui.components.IosDivider
import com.jingping.adshield.ui.theme.IosTheme

/**
 * 应用详情：解释“这个应用触达了哪些域名、命中了什么规则”。
 *
 * 数据来自内存中的实时事件，关闭应用后不保留；来源应用是按域名推定的，
 * 所以这里只用于排查，不作为规则作用范围的承诺。
 */
@Composable
fun AppRulesSheet(
    app: AppRef?,
    digest: AppRuleDigest,
    onDismiss: () -> Unit,
    onBlockAll: (() -> Unit)? = null,
    onAllowAll: (() -> Unit)? = null,
    onToggleDomain: ((String, Boolean) -> Unit)? = null
) {
    val colors = IosTheme.colors
    val blocked = digest.domains.count { it.blocked }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(packageName = app?.packageName, size = 40.dp, corner = 10.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app?.label ?: "未知应用",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = app?.packageName ?: "无法确定包名",
                        fontSize = 11.sp,
                        color = colors.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IosBadge(
                        text = originLabel(app?.origin),
                        color = if (app?.origin == AppOrigin.DOMAIN) colors.warning else colors.success
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "域名 " + digest.domains.size + " · 拦截 " + blocked,
                        fontSize = 11.sp,
                        color = colors.textSecondary
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (digest.domains.isEmpty()) {
                    Text(
                        text = "该应用暂时没有可展示的域名。实时列表只保留最近 400 条请求，清空或重启后会重新统计。",
                        fontSize = 12.sp,
                        color = colors.textSecondary
                    )
                } else {
                    digest.domains.forEachIndexed { index, hit ->
                        if (index > 0) IosDivider(startIndent = 0.dp)
                        DomainRow(hit, onToggleDomain)
                    }
                }
                if (digest.customLines.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    RuleLines(title = "命中的自定义规则", lines = digest.customLines)
                }
                if (digest.whitelistLines.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    RuleLines(title = "命中的白名单", lines = digest.whitelistLines)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "来源应用按授权范围与域名特征推定，同一域名可能被多个应用共用；结论仅供排查，不作为规则作用范围的依据。",
                    fontSize = 10.sp,
                    color = colors.textTertiary
                )
                if (onAllowAll != null || onBlockAll != null) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "批量操作：",
                            fontSize = 11.sp,
                            color = colors.textSecondary
                        )
                        onAllowAll?.let {
                            Spacer(Modifier.width(4.dp))
                            TextButton(onClick = it) {
                                Text(
                                    text = "放行该应用",
                                    color = colors.success,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        onBlockAll?.let {
                            Spacer(Modifier.width(4.dp))
                            TextButton(onClick = it) {
                                Text(
                                    text = "拦截该应用",
                                    color = colors.danger,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "关闭", color = colors.primary, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun DomainRow(hit: AppDomainHit, onToggle: ((String, Boolean) -> Unit)? = null) {
    val colors = IosTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = hit.domain,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            IosBadge(
                text = if (hit.blocked) "拦截" else "放行",
                color = if (hit.blocked) colors.danger else colors.success
            )
            onToggle?.let { toggle ->
                TextButton(
                    onClick = { toggle(hit.domain, hit.blocked) },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = if (hit.blocked) "放行" else "拦截",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (hit.blocked) colors.success else colors.danger
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = "出现 " + hit.count + " 次" + (hit.rule?.let { " · 规则 " + it } ?: " · 未命中规则"),
            fontSize = 11.sp,
            color = colors.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RuleLines(title: String, lines: List<String>) {
    val colors = IosTheme.colors
    Text(
        text = title,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = colors.textSecondary
    )
    Spacer(Modifier.height(6.dp))
    lines.take(6).forEach { line ->
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(colors.fill)
                .padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            Text(
                text = line,
                fontSize = 11.sp,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(5.dp))
    }
}

private fun originLabel(origin: AppOrigin?): String = when (origin) {
    AppOrigin.SCOPE -> "授权范围"
    AppOrigin.SHARED -> "共享范围"
    AppOrigin.DOMAIN -> "域名推定"
    null -> "未知来源"
}
