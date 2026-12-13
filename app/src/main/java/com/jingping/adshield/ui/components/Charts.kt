package com.jingping.adshield.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jingping.adshield.ui.theme.IosTheme
import com.jingping.adshield.ui.theme.IosType

/**
 * 轻量自绘图表：只用 Compose Canvas，不引入第三方图表库，
 * 保证 APK 体积与启动开销不因“显示图表”而增加。
 */

/** 柱状图：等宽柱子，空数据时画一条基线，便于界面保持稳定高度。 */
@Composable
fun BarChart(
    values: List<Int>,
    modifier: Modifier = Modifier,
    labels: List<String> = emptyList(),
    barColor: Color = IosTheme.colors.primary,
    height: Dp = 110.dp
) {
    val colors = IosTheme.colors
    val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            val count = values.size.coerceAtLeast(1)
            val gap = size.width * 0.02f
            val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1f)
            val bottom = size.height
            values.forEachIndexed { index, value ->
                val ratio = value.toFloat() / max
                val barHeight = (size.height - 4.dp.toPx()) * ratio.coerceAtLeast(0.02f)
                drawRoundRect(
                    color = if (value > 0) barColor else colors.fill,
                    topLeft = Offset(index * (barWidth + gap), bottom - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 3f, barWidth / 3f)
                )
            }
            if (values.isEmpty()) {
                drawLine(
                    color = colors.separator,
                    start = Offset(0f, bottom - 1f),
                    end = Offset(size.width, bottom - 1f),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }
        if (labels.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                labels.forEach {
                    Text(
                        text = it,
                        style = IosType.caption,
                        color = colors.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }
    }
}

/** 折线图：面积渐变 + 折线，适合看请求量的起伏。 */
@Composable
fun LineChart(
    values: List<Int>,
    modifier: Modifier = Modifier,
    lineColor: Color = IosTheme.colors.success,
    height: Dp = 110.dp
) {
    val colors = IosTheme.colors
    val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        if (values.size < 2) {
            drawLine(
                color = colors.separator,
                start = Offset(0f, size.height - 1f),
                end = Offset(size.width, size.height - 1f),
                strokeWidth = 1.dp.toPx()
            )
            return@Canvas
        }
        val stepX = size.width / (values.size - 1)
        val points = values.mapIndexed { index, value ->
            Offset(index * stepX, size.height - (size.height - 4.dp.toPx()) * (value.toFloat() / max))
        }
        val line = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
        val area = Path().apply {
            addPath(line)
            lineTo(points.last().x, size.height)
            lineTo(points.first().x, size.height)
            close()
        }
        drawPath(
            path = area,
            brush = Brush.verticalGradient(
                listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0f))
            )
        )
        drawPath(path = line, color = lineColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
        points.forEach { point ->
            drawCircle(color = lineColor, radius = 2.dp.toPx(), center = point)
        }
    }
}

/** 环形图：按占比画扇区，中心显示主标题；总数为 0 时画一个灰色空环。 */
@Composable
fun DonutChart(
    slices: List<Pair<String, Int>>,
    modifier: Modifier = Modifier,
    colorsList: List<Color> = listOf(
        IosTheme.colors.primary,
        IosTheme.colors.success,
        IosTheme.colors.warning,
        IosTheme.colors.danger,
        IosTheme.colors.textTertiary
    ),
    centerTitle: String? = null,
    centerCaption: String? = null,
    size: Dp = 132.dp,
    strokeWidth: Dp = 16.dp
) {
    val colors = IosTheme.colors
    val total = slices.sumOf { it.second }
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2f
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            if (total <= 0) {
                drawArc(
                    color = colors.fill,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            } else {
                var start = -90f
                slices.forEachIndexed { index, slice ->
                    if (slice.second <= 0) return@forEachIndexed
                    val sweep = 360f * slice.second / total
                    drawArc(
                        color = colorsList[index % colorsList.size],
                        startAngle = start,
                        sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Butt)
                    )
                    start += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (centerTitle != null) {
                Text(text = centerTitle, style = IosType.title, color = colors.textPrimary)
            }
            if (centerCaption != null) {
                Text(text = centerCaption, style = IosType.caption, color = colors.textTertiary)
            }
        }
    }
}

/** 图例：小色块 + 名称 + 数值，配合环形图使用。 */
@Composable
fun ChartLegend(
    items: List<Triple<String, Int, Color>>,
    modifier: Modifier = Modifier
) {
    val colors = IosTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { (label, value, color) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Canvas(modifier = Modifier.size(8.dp)) {
                    drawCircle(color = color)
                }
                Text(
                    text = label,
                    style = IosType.footnote,
                    color = colors.textSecondary,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(text = value.toString(), style = IosType.footnote, color = colors.textPrimary)
            }
        }
    }
}
