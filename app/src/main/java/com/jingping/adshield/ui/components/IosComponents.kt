package com.jingping.adshield.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jingping.adshield.ui.theme.IosTheme
import com.jingping.adshield.ui.theme.IosType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** 自绘矢量图标类型，不引入 material-icons-extended。 */
enum class IosIconType {
    SHIELD,
    SHIELD_CHECK,
    SPEED,
    LIST,
    GRID,
    APPS,
    DOC,
    LOGS,
    GEAR,
    SETTINGS,
    PAUSE,
    PLAY,
    CHECK,
    CHEVRON_RIGHT,
    CHEVRON_DOWN,
    CLOSE,
    SEARCH,
    HOME,
    BLOCK,
    SKIP,
    INFO,
    PLUS,
    GLOBE,
    BELL,
    BATTERY,
    PERSON,
    BOOK,
    FIRE,
    CALENDAR,
    REFRESH,
    TRASH,
    EXPORT
}

/** 用 Canvas 绘制的苹果风格线框图标。 */
@Composable
fun IosIcon(
    type: IosIconType,
    tint: Color,
    modifier: Modifier = Modifier,
    iconSize: Dp = 22.dp
) {
    Canvas(modifier = modifier.size(iconSize)) {
        drawIosGlyph(type, tint)
    }
}

private fun DrawScope.drawIosGlyph(type: IosIconType, tint: Color) {
    val s = size.minDimension
    val w = s * 0.085f
    val stroke = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (type) {
        IosIconType.SHIELD -> drawPath(shieldPath(s), tint, style = stroke)

        IosIconType.SHIELD_CHECK -> {
            drawPath(shieldPath(s), tint, style = stroke)
            val check = Path().apply {
                moveTo(s * 0.36f, s * 0.50f)
                lineTo(s * 0.46f, s * 0.60f)
                lineTo(s * 0.65f, s * 0.40f)
            }
            drawPath(check, tint, style = stroke)
        }

        IosIconType.SPEED -> {
            drawArc(
                color = tint,
                startAngle = 150f,
                sweepAngle = 240f,
                useCenter = false,
                topLeft = Offset(s * 0.14f, s * 0.14f),
                size = Size(s * 0.72f, s * 0.72f),
                style = stroke
            )
            drawLine(
                color = tint,
                start = Offset(s * 0.50f, s * 0.56f),
                end = Offset(s * 0.67f, s * 0.30f),
                strokeWidth = w,
                cap = StrokeCap.Round
            )
            drawCircle(color = tint, radius = s * 0.055f, center = Offset(s * 0.50f, s * 0.56f))
        }

        IosIconType.LIST -> {
            val ys = listOf(0.24f, 0.50f, 0.76f)
            ys.forEach { y ->
                drawCircle(color = tint, radius = s * 0.045f, center = Offset(s * 0.17f, s * y))
                drawLine(
                    color = tint,
                    start = Offset(s * 0.32f, s * y),
                    end = Offset(s * 0.87f, s * y),
                    strokeWidth = w,
                    cap = StrokeCap.Round
                )
            }
        }

        IosIconType.LOGS -> {
            val ys = listOf(0.22f, 0.50f, 0.78f)
            ys.forEach { y ->
                drawLine(
                    color = tint,
                    start = Offset(s * 0.14f, s * y),
                    end = Offset(s * 0.86f, s * y),
                    strokeWidth = w,
                    cap = StrokeCap.Round
                )
            }
        }

        IosIconType.GRID -> {
            val cell = s * 0.30f
            listOf(
                0.12f to 0.12f,
                0.58f to 0.12f,
                0.12f to 0.58f,
                0.58f to 0.58f
            ).forEach { (x, y) ->
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(s * x, s * y),
                    size = Size(cell, cell),
                    cornerRadius = CornerRadius(s * 0.075f),
                    style = stroke
                )
            }
        }

        IosIconType.APPS -> {
            val cell = s * 0.30f
            listOf(
                0.12f to 0.12f,
                0.58f to 0.12f,
                0.12f to 0.58f,
                0.58f to 0.58f
            ).forEach { (x, y) ->
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(s * x, s * y),
                    size = Size(cell, cell),
                    cornerRadius = CornerRadius(s * 0.085f)
                )
            }
        }

        IosIconType.DOC -> {
            val page = Path().apply {
                moveTo(s * 0.26f, s * 0.10f)
                lineTo(s * 0.62f, s * 0.10f)
                lineTo(s * 0.78f, s * 0.26f)
                lineTo(s * 0.78f, s * 0.90f)
                lineTo(s * 0.26f, s * 0.90f)
                close()
            }
            drawPath(page, tint, style = stroke)
            val fold = Path().apply {
                moveTo(s * 0.62f, s * 0.10f)
                lineTo(s * 0.62f, s * 0.26f)
                lineTo(s * 0.78f, s * 0.26f)
            }
            drawPath(fold, tint, style = stroke)
            drawLine(tint, Offset(s * 0.36f, s * 0.46f), Offset(s * 0.66f, s * 0.46f), strokeWidth = w, cap = StrokeCap.Round)
            drawLine(tint, Offset(s * 0.36f, s * 0.62f), Offset(s * 0.66f, s * 0.62f), strokeWidth = w, cap = StrokeCap.Round)
            drawLine(tint, Offset(s * 0.36f, s * 0.78f), Offset(s * 0.56f, s * 0.78f), strokeWidth = w, cap = StrokeCap.Round)
        }

        IosIconType.GEAR, IosIconType.SETTINGS -> {
            val cx = s * 0.5f
            val cy = s * 0.5f
            for (i in 0 until 8) {
                val a = i * (PI.toFloat() / 4f)
                val r1 = s * 0.30f
                val r2 = s * 0.43f
                drawLine(
                    color = tint,
                    start = Offset(cx + cos(a) * r1, cy + sin(a) * r1),
                    end = Offset(cx + cos(a) * r2, cy + sin(a) * r2),
                    strokeWidth = w,
                    cap = StrokeCap.Round
                )
            }
            drawCircle(color = tint, radius = s * 0.26f, center = Offset(cx, cy), style = stroke)
            drawCircle(color = tint, radius = s * 0.09f, center = Offset(cx, cy), style = stroke)
        }

        IosIconType.PAUSE -> {
            drawRoundRect(
                color = tint,
                topLeft = Offset(s * 0.30f, s * 0.22f),
                size = Size(s * 0.13f, s * 0.56f),
                cornerRadius = CornerRadius(s * 0.05f)
            )
            drawRoundRect(
                color = tint,
                topLeft = Offset(s * 0.57f, s * 0.22f),
                size = Size(s * 0.13f, s * 0.56f),
                cornerRadius = CornerRadius(s * 0.05f)
            )
        }

        IosIconType.PLAY -> {
            val tri = Path().apply {
                moveTo(s * 0.34f, s * 0.20f)
                lineTo(s * 0.82f, s * 0.50f)
                lineTo(s * 0.34f, s * 0.80f)
                close()
            }
            drawPath(tri, tint)
        }

        IosIconType.CHECK -> {
            val check = Path().apply {
                moveTo(s * 0.18f, s * 0.52f)
                lineTo(s * 0.42f, s * 0.76f)
                lineTo(s * 0.84f, s * 0.26f)
            }
            drawPath(check, tint, style = stroke)
        }

        IosIconType.CHEVRON_RIGHT -> {
            val p = Path().apply {
                moveTo(s * 0.38f, s * 0.20f)
                lineTo(s * 0.66f, s * 0.50f)
                lineTo(s * 0.38f, s * 0.80f)
            }
            drawPath(p, tint, style = stroke)
        }

        IosIconType.CHEVRON_DOWN -> {
            val p = Path().apply {
                moveTo(s * 0.20f, s * 0.38f)
                lineTo(s * 0.50f, s * 0.66f)
                lineTo(s * 0.80f, s * 0.38f)
            }
            drawPath(p, tint, style = stroke)
        }

        IosIconType.CLOSE -> {
            drawLine(tint, Offset(s * 0.26f, s * 0.26f), Offset(s * 0.74f, s * 0.74f), strokeWidth = w, cap = StrokeCap.Round)
            drawLine(tint, Offset(s * 0.74f, s * 0.26f), Offset(s * 0.26f, s * 0.74f), strokeWidth = w, cap = StrokeCap.Round)
        }

        IosIconType.SEARCH -> {
            drawCircle(
                color = tint,
                radius = s * 0.28f,
                center = Offset(s * 0.44f, s * 0.44f),
                style = stroke
            )
            drawLine(
                tint,
                Offset(s * 0.65f, s * 0.65f),
                Offset(s * 0.86f, s * 0.86f),
                strokeWidth = w,
                cap = StrokeCap.Round
            )
        }

        IosIconType.HOME -> {
            val roof = Path().apply {
                moveTo(s * 0.12f, s * 0.46f)
                lineTo(s * 0.50f, s * 0.14f)
                lineTo(s * 0.88f, s * 0.46f)
            }
            drawPath(roof, tint, style = stroke)
            val walls = Path().apply {
                moveTo(s * 0.22f, s * 0.40f)
                lineTo(s * 0.22f, s * 0.86f)
                lineTo(s * 0.78f, s * 0.86f)
                lineTo(s * 0.78f, s * 0.40f)
            }
            drawPath(walls, tint, style = stroke)
            drawRoundRect(
                color = tint,
                topLeft = Offset(s * 0.42f, s * 0.60f),
                size = Size(s * 0.16f, s * 0.26f),
                cornerRadius = CornerRadius(s * 0.03f),
                style = stroke
            )
        }

        IosIconType.BLOCK -> {
            drawCircle(color = tint, radius = s * 0.36f, center = Offset(s * 0.5f, s * 0.5f), style = stroke)
            drawLine(tint, Offset(s * 0.25f, s * 0.75f), Offset(s * 0.75f, s * 0.25f), strokeWidth = w, cap = StrokeCap.Round)
        }

        IosIconType.SKIP -> {
            val t1 = Path().apply {
                moveTo(s * 0.16f, s * 0.24f)
                lineTo(s * 0.44f, s * 0.50f)
                lineTo(s * 0.16f, s * 0.76f)
                close()
            }
            val t2 = Path().apply {
                moveTo(s * 0.44f, s * 0.24f)
                lineTo(s * 0.72f, s * 0.50f)
                lineTo(s * 0.44f, s * 0.76f)
                close()
            }
            drawPath(t1, tint)
            drawPath(t2, tint)
            drawLine(tint, Offset(s * 0.80f, s * 0.24f), Offset(s * 0.80f, s * 0.76f), strokeWidth = w, cap = StrokeCap.Round)
        }

        IosIconType.INFO -> {
            drawCircle(color = tint, radius = s * 0.38f, center = Offset(s * 0.5f, s * 0.5f), style = stroke)
            drawCircle(color = tint, radius = s * 0.04f, center = Offset(s * 0.5f, s * 0.32f))
            drawLine(tint, Offset(s * 0.5f, s * 0.44f), Offset(s * 0.5f, s * 0.70f), strokeWidth = w, cap = StrokeCap.Round)
        }

        IosIconType.PLUS -> {
            drawLine(tint, Offset(s * 0.22f, s * 0.50f), Offset(s * 0.78f, s * 0.50f), strokeWidth = w, cap = StrokeCap.Round)
            drawLine(tint, Offset(s * 0.50f, s * 0.22f), Offset(s * 0.50f, s * 0.78f), strokeWidth = w, cap = StrokeCap.Round)
        }

        IosIconType.GLOBE -> {
            drawCircle(color = tint, radius = s * 0.36f, center = Offset(s * 0.5f, s * 0.5f), style = stroke)
            drawOval(
                color = tint,
                topLeft = Offset(s * 0.32f, s * 0.14f),
                size = Size(s * 0.36f, s * 0.72f),
                style = stroke
            )
            drawLine(tint, Offset(s * 0.14f, s * 0.50f), Offset(s * 0.86f, s * 0.50f), strokeWidth = w, cap = StrokeCap.Round)
        }

        IosIconType.BELL -> {
            val bell = Path().apply {
                moveTo(s * 0.20f, s * 0.68f)
                lineTo(s * 0.80f, s * 0.68f)
                lineTo(s * 0.72f, s * 0.56f)
                lineTo(s * 0.72f, s * 0.40f)
                cubicTo(s * 0.72f, s * 0.24f, s * 0.62f, s * 0.14f, s * 0.50f, s * 0.14f)
                cubicTo(s * 0.38f, s * 0.14f, s * 0.28f, s * 0.24f, s * 0.28f, s * 0.40f)
                lineTo(s * 0.28f, s * 0.56f)
                close()
            }
            drawPath(bell, tint, style = stroke)
            drawLine(tint, Offset(s * 0.42f, s * 0.78f), Offset(s * 0.58f, s * 0.78f), strokeWidth = w, cap = StrokeCap.Round)
        }

        IosIconType.BATTERY -> {
            drawRoundRect(
                color = tint,
                topLeft = Offset(s * 0.10f, s * 0.32f),
                size = Size(s * 0.68f, s * 0.36f),
                cornerRadius = CornerRadius(s * 0.08f),
                style = stroke
            )
            drawRoundRect(
                color = tint,
                topLeft = Offset(s * 0.82f, s * 0.42f),
                size = Size(s * 0.08f, s * 0.16f),
                cornerRadius = CornerRadius(s * 0.03f)
            )
            drawRoundRect(
                color = tint,
                topLeft = Offset(s * 0.18f, s * 0.40f),
                size = Size(s * 0.34f, s * 0.20f),
                cornerRadius = CornerRadius(s * 0.03f)
            )
        }

        IosIconType.PERSON -> {
            drawCircle(color = tint, radius = s * 0.16f, center = Offset(s * 0.5f, s * 0.30f), style = stroke)
            val body = Path().apply {
                moveTo(s * 0.20f, s * 0.84f)
                cubicTo(s * 0.20f, s * 0.62f, s * 0.34f, s * 0.54f, s * 0.50f, s * 0.54f)
                cubicTo(s * 0.66f, s * 0.54f, s * 0.80f, s * 0.62f, s * 0.80f, s * 0.84f)
            }
            drawPath(body, tint, style = stroke)
        }

        IosIconType.BOOK -> {
            val book = Path().apply {
                moveTo(s * 0.50f, s * 0.28f)
                cubicTo(s * 0.38f, s * 0.20f, s * 0.24f, s * 0.20f, s * 0.14f, s * 0.24f)
                lineTo(s * 0.14f, s * 0.78f)
                cubicTo(s * 0.26f, s * 0.74f, s * 0.38f, s * 0.76f, s * 0.50f, s * 0.84f)
                cubicTo(s * 0.62f, s * 0.76f, s * 0.74f, s * 0.74f, s * 0.86f, s * 0.78f)
                lineTo(s * 0.86f, s * 0.24f)
                cubicTo(s * 0.76f, s * 0.20f, s * 0.62f, s * 0.20f, s * 0.50f, s * 0.28f)
                close()
            }
            drawPath(book, tint, style = stroke)
            drawLine(tint, Offset(s * 0.50f, s * 0.30f), Offset(s * 0.50f, s * 0.82f), strokeWidth = w, cap = StrokeCap.Round)
        }

        IosIconType.FIRE -> {
            val fire = Path().apply {
                moveTo(s * 0.50f, s * 0.10f)
                cubicTo(s * 0.62f, s * 0.26f, s * 0.78f, s * 0.34f, s * 0.78f, s * 0.56f)
                cubicTo(s * 0.78f, s * 0.76f, s * 0.66f, s * 0.90f, s * 0.50f, s * 0.90f)
                cubicTo(s * 0.34f, s * 0.90f, s * 0.22f, s * 0.76f, s * 0.22f, s * 0.56f)
                cubicTo(s * 0.22f, s * 0.42f, s * 0.32f, s * 0.34f, s * 0.38f, s * 0.24f)
                cubicTo(s * 0.42f, s * 0.34f, s * 0.44f, s * 0.40f, s * 0.46f, s * 0.42f)
                cubicTo(s * 0.47f, s * 0.30f, s * 0.48f, s * 0.20f, s * 0.50f, s * 0.10f)
                close()
            }
            drawPath(fire, tint, style = stroke)
        }

        IosIconType.CALENDAR -> {
            drawRoundRect(
                color = tint,
                topLeft = Offset(s * 0.14f, s * 0.20f),
                size = Size(s * 0.72f, s * 0.68f),
                cornerRadius = CornerRadius(s * 0.10f),
                style = stroke
            )
            drawLine(tint, Offset(s * 0.14f, s * 0.38f), Offset(s * 0.86f, s * 0.38f), strokeWidth = w, cap = StrokeCap.Round)
            drawLine(tint, Offset(s * 0.30f, s * 0.14f), Offset(s * 0.30f, s * 0.28f), strokeWidth = w, cap = StrokeCap.Round)
            drawLine(tint, Offset(s * 0.70f, s * 0.14f), Offset(s * 0.70f, s * 0.28f), strokeWidth = w, cap = StrokeCap.Round)
            drawCircle(color = tint, radius = s * 0.028f, center = Offset(s * 0.32f, s * 0.56f))
            drawCircle(color = tint, radius = s * 0.028f, center = Offset(s * 0.50f, s * 0.56f))
            drawCircle(color = tint, radius = s * 0.028f, center = Offset(s * 0.68f, s * 0.56f))
        }

        IosIconType.REFRESH -> {
            drawArc(
                color = tint,
                startAngle = -50f,
                sweepAngle = 280f,
                useCenter = false,
                topLeft = Offset(s * 0.16f, s * 0.16f),
                size = Size(s * 0.68f, s * 0.68f),
                style = stroke
            )
            val angle = -50f * PI.toFloat() / 180f
            val px = s * 0.5f + cos(angle) * s * 0.34f
            val py = s * 0.5f + sin(angle) * s * 0.34f
            drawLine(tint, Offset(px, py), Offset(px - s * 0.12f, py), strokeWidth = w, cap = StrokeCap.Round)
            drawLine(tint, Offset(px, py), Offset(px, py - s * 0.12f), strokeWidth = w, cap = StrokeCap.Round)
        }

        IosIconType.TRASH -> {
            drawLine(tint, Offset(s * 0.18f, s * 0.26f), Offset(s * 0.82f, s * 0.26f), strokeWidth = w, cap = StrokeCap.Round)
            drawRoundRect(
                color = tint,
                topLeft = Offset(s * 0.24f, s * 0.26f),
                size = Size(s * 0.52f, s * 0.60f),
                cornerRadius = CornerRadius(s * 0.08f),
                style = stroke
            )
            drawLine(tint, Offset(s * 0.40f, s * 0.26f), Offset(s * 0.40f, s * 0.14f), strokeWidth = w, cap = StrokeCap.Round)
            drawLine(tint, Offset(s * 0.60f, s * 0.26f), Offset(s * 0.60f, s * 0.14f), strokeWidth = w, cap = StrokeCap.Round)
            drawLine(tint, Offset(s * 0.40f, s * 0.40f), Offset(s * 0.40f, s * 0.72f), strokeWidth = w * 0.8f, cap = StrokeCap.Round)
            drawLine(tint, Offset(s * 0.60f, s * 0.40f), Offset(s * 0.60f, s * 0.72f), strokeWidth = w * 0.8f, cap = StrokeCap.Round)
        }

        IosIconType.EXPORT -> {
            drawLine(tint, Offset(s * 0.50f, s * 0.14f), Offset(s * 0.50f, s * 0.62f), strokeWidth = w, cap = StrokeCap.Round)
            val arrow = Path().apply {
                moveTo(s * 0.34f, s * 0.32f)
                lineTo(s * 0.50f, s * 0.14f)
                lineTo(s * 0.66f, s * 0.32f)
            }
            drawPath(arrow, tint, style = stroke)
            val box = Path().apply {
                moveTo(s * 0.18f, s * 0.54f)
                lineTo(s * 0.18f, s * 0.86f)
                lineTo(s * 0.82f, s * 0.86f)
                lineTo(s * 0.82f, s * 0.54f)
            }
            drawPath(box, tint, style = stroke)
        }
    }
}

private fun shieldPath(s: Float): Path = Path().apply {
    moveTo(s * 0.50f, s * 0.08f)
    lineTo(s * 0.86f, s * 0.22f)
    lineTo(s * 0.86f, s * 0.52f)
    cubicTo(s * 0.86f, s * 0.74f, s * 0.68f, s * 0.88f, s * 0.50f, s * 0.94f)
    cubicTo(s * 0.32f, s * 0.88f, s * 0.14f, s * 0.74f, s * 0.14f, s * 0.52f)
    lineTo(s * 0.14f, s * 0.22f)
    close()
}

/** iOS 分组卡片。 */
@Composable
fun IosCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title.uppercase(),
                style = IosType.footnote,
                color = IosTheme.colors.textSecondary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 7.dp)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(IosTheme.colors.card)
                .padding(contentPadding),
            content = content
        )
    }
}

/** 分组卡片内的大标题（用于页面顶部之外的分组）。 */
@Composable
fun IosSectionHeader(
    text: String,
    modifier: Modifier = Modifier,
    paddingStart: Dp = 16.dp
) {
    Text(
        text = text.uppercase(),
        style = IosType.footnote,
        color = IosTheme.colors.textSecondary,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier.padding(start = paddingStart, end = 16.dp, top = 20.dp, bottom = 7.dp)
    )
}

/** iOS 设置行：图标 + 标题 + 副标题 + 右侧自定义内容 / 箭头。 */
@Composable
fun IosRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: IosIconType? = null,
    iconTint: Color = IosTheme.colors.primary,
    showChevron: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(29.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(iconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                IosIcon(type = icon, tint = iconTint, iconSize = 17.dp)
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = IosType.body,
                color = IosTheme.colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = IosType.footnote,
                    color = IosTheme.colors.textSecondary,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
        if (showChevron && trailing == null) {
            Spacer(Modifier.width(6.dp))
            IosIcon(type = IosIconType.CHEVRON_RIGHT, tint = IosTheme.colors.textTertiary, iconSize = 14.dp)
        }
    }
}

/** 0.5dp 分隔线。 */
@Composable
fun IosDivider(modifier: Modifier = Modifier, startIndent: Dp = 52.dp) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = startIndent)
            .height(0.5.dp)
            .background(IosTheme.colors.separator)
    )
}

/** 自绘 iOS 滑动开关：轨道 51x31dp，滑块 27dp，开为绿色。 */
@Composable
fun IosToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "ios-switch"
    )
    val trackColor = lerp(IosTheme.colors.switchOff, IosTheme.colors.success, progress)
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(width = 51.dp, height = 31.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) trackColor else trackColor.copy(alpha = 0.55f))
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null,
                onValueChange = onCheckedChange
            )
    ) {
        Box(
            modifier = Modifier
                .offset(x = 2.dp + 20.dp * progress, y = 2.dp)
                .size(27.dp)
                .shadow(elevation = 2.dp, shape = CircleShape)
                .background(Color.White, CircleShape)
        )
    }
}

/** iOS 分段控件。 */
@Composable
fun IosSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (options.isEmpty()) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(IosTheme.colors.fill)
            .padding(2.dp)
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val selectedColor = if (IosTheme.colors.isDark) Color(0xFF636366) else Color.White
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .then(if (selected) Modifier.shadow(1.5.dp, RoundedCornerShape(8.dp)) else Modifier)
                    .background(if (selected) selectedColor else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) IosTheme.colors.textPrimary else IosTheme.colors.textSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

/** 主按钮。 */
@Composable
fun IosButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = IosTheme.colors.primary,
    textColor: Color = Color.White
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (enabled) color else color.copy(alpha = 0.4f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = IosType.button,
            color = textColor,
            maxLines = 1
        )
    }
}

/** 文字按钮。 */
@Composable
fun IosTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = IosTheme.colors.primary
) {
    Text(
        text = text,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        color = if (enabled) color else color.copy(alpha = 0.4f)
    )
}

/** 图标按钮。 */
@Composable
fun IosIconButton(
    icon: IosIconType,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = IosTheme.colors.primary,
    contentDescription: String? = null,
    iconSize: Dp = 20.dp
) {
    val base = modifier
        .size(32.dp)
        .clip(CircleShape)
        .clickable(onClick = onClick)
    val described = if (contentDescription != null) {
        base.semantics { this.contentDescription = contentDescription }
    } else {
        base
    }
    Box(modifier = described, contentAlignment = Alignment.Center) {
        IosIcon(type = icon, tint = tint, iconSize = iconSize)
    }
}

/** 状态徽标 / 胶囊。 */
@Composable
fun IosBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        color = color,
        maxLines = 1
    )
}

/** 次要说明文字。 */
@Composable
fun CaptionText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = IosTheme.colors.textSecondary
) {
    Text(
        text = text,
        modifier = modifier,
        style = IosType.footnote,
        color = color
    )
}

/** 空状态占位。 */
@Composable
fun IosEmptyState(
    icon: IosIconType? = null,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (icon != null) {
            IosIcon(type = icon, tint = IosTheme.colors.textTertiary, iconSize = 40.dp)
            Spacer(Modifier.height(12.dp))
        }
        Text(
            text = title,
            style = IosType.subheadline,
            color = IosTheme.colors.textSecondary,
            fontWeight = FontWeight.Medium
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = IosType.footnote,
                color = IosTheme.colors.textTertiary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

/** iOS 风格输入框。 */
@Composable
fun IosTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 12,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    textStyle: TextStyle = IosType.body
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        keyboardOptions = keyboardOptions,
        textStyle = textStyle.copy(color = IosTheme.colors.textPrimary),
        cursorBrush = SolidColor(IosTheme.colors.primary),
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(IosTheme.colors.fill)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        style = textStyle,
                        color = IosTheme.colors.textSecondary,
                        maxLines = if (singleLine) 1 else 3
                    )
                }
                innerTextField()
            }
        }
    )
}

/** 单选圆点。 */
@Composable
fun IosRadio(selected: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(22.dp)
            .border(
                width = 1.5.dp,
                color = if (selected) IosTheme.colors.primary else IosTheme.colors.separator,
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(IosTheme.colors.primary)
            )
        }
    }
}

/** 指标块：大数字 + 说明。 */
@Composable
fun IosMetricTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    tint: Color = IosTheme.colors.textPrimary
) {
    Column(
        modifier = modifier.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = tint,
            maxLines = 1
        )
        Text(
            text = label,
            style = IosType.caption,
            color = IosTheme.colors.textSecondary,
            modifier = Modifier.padding(top = 2.dp),
            maxLines = 1
        )
    }
}

/** 页面大标题 + 日期 / 副标题。 */
@Composable
fun LargeTitle(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = IosType.largeTitle,
            color = IosTheme.colors.textPrimary
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = IosType.footnote,
                color = IosTheme.colors.textSecondary,
                modifier = Modifier.padding(top = 3.dp)
            )
        }
    }
}

/** 状态圆点。 */
@Composable
fun IosStatusDot(
    ok: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 8.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (ok) IosTheme.colors.success else IosTheme.colors.danger)
    )
}

/** iOS 风格确认弹窗。 */
@Composable
fun IosConfirmDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmText: String = "确认",
    dismissText: String = "取消",
    destructive: Boolean = false
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = IosTheme.colors.card,
        titleContentColor = IosTheme.colors.textPrimary,
        textContentColor = IosTheme.colors.textSecondary,
        title = {
            Text(text = title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        },
        text = {
            Text(text = message, style = IosType.footnote)
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(); onDismiss() }) {
                Text(
                    text = confirmText,
                    color = if (destructive) IosTheme.colors.danger else IosTheme.colors.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = dismissText, color = IosTheme.colors.primary)
            }
        }
    )
}

// ---------------------------------------------------------------------------
// 兼容别名：同时满足两套组件命名约定。
// ---------------------------------------------------------------------------

@Composable
fun GroupCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit
) = IosCard(title = title, modifier = modifier, contentPadding = contentPadding, content = content)

@Composable
fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: IosIconType? = null,
    iconTint: Color = IosTheme.colors.primary,
    showChevron: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null
) = IosRow(
    title = title,
    modifier = modifier,
    subtitle = subtitle,
    icon = icon,
    iconTint = iconTint,
    showChevron = showChevron,
    onClick = onClick,
    trailing = trailing
)

@Composable
fun IOSSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) = IosToggle(checked = checked, onCheckedChange = onCheckedChange, modifier = modifier, enabled = enabled)

@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) = IosSegmentedControl(options = options, selectedIndex = selectedIndex, onSelect = onSelect, modifier = modifier)

@Composable
fun MetricTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    tint: Color = IosTheme.colors.textPrimary
) = IosMetricTile(value = value, label = label, modifier = modifier, tint = tint)

@Composable
fun Pill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) = IosBadge(text = text, color = color, modifier = modifier)

@Composable
fun EmptyState(
    icon: IosIconType? = null,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) = IosEmptyState(icon = icon, title = title, subtitle = subtitle, modifier = modifier)
