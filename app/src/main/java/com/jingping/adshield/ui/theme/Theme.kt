package com.jingping.adshield.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jingping.adshield.data.ThemeMode

/**
 * 苹果风格配色表。浅色 / 深色两套，使用 CompositionLocal 下发，
 * 业务组件统一通过 IosTheme.colors 读取，避免散落硬编码。
 */
data class IosColors(
    val isDark: Boolean,
    val background: Color,
    val card: Color,
    val fill: Color,
    val primary: Color,
    val success: Color,
    val danger: Color,
    val warning: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val separator: Color,
    val switchOff: Color,
    val tabBar: Color,
    val scrim: Color
)

private val LightIosColors = IosColors(
    isDark = false,
    background = Color(0xFFF2F2F7),
    card = Color(0xFFFFFFFF),
    fill = Color(0xFFE9E9EB),
    primary = Color(0xFF007AFF),
    success = Color(0xFF34C759),
    danger = Color(0xFFFF3B30),
    warning = Color(0xFFFF9500),
    textPrimary = Color(0xFF000000),
    textSecondary = Color(0xFF8E8E93),
    textTertiary = Color(0xFFC7C7CC),
    separator = Color(0xFFC6C6C8),
    switchOff = Color(0xFFE9E9EB),
    tabBar = Color(0xFFF9F9F9),
    scrim = Color(0x66000000)
)

private val DarkIosColors = IosColors(
    isDark = true,
    background = Color(0xFF000000),
    card = Color(0xFF1C1C1E),
    fill = Color(0xFF2C2C2E),
    primary = Color(0xFF0A84FF),
    success = Color(0xFF30D158),
    danger = Color(0xFFFF453A),
    warning = Color(0xFFFF9F0A),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFF8E8E93),
    textTertiary = Color(0xFF48484A),
    separator = Color(0xFF38383A),
    switchOff = Color(0xFF39393D),
    tabBar = Color(0xFF1C1C1E),
    scrim = Color(0x99000000)
)

private val LocalIosColors = staticCompositionLocalOf { LightIosColors }

/** 读取当前主题的苹果配色。 */
object IosTheme {
    val colors: IosColors
        @Composable
        @ReadOnlyComposable
        get() = LocalIosColors.current
}

/** 苹果风格字号体系，全部使用系统 sans-serif 字体。 */
object IosType {
    val largeTitle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 41.sp,
        letterSpacing = (-0.4).sp
    )
    val title = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp
    )
    val headline = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    )
    val body = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 17.sp,
        lineHeight = 22.sp
    )
    val callout = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 21.sp
    )
    val subheadline = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 20.sp
    )
    val footnote = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    )
    val caption = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
    val button = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 20.sp
    )
}

private val IosShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

private fun iosTypography(): Typography = Typography(
    displayLarge = IosType.largeTitle,
    headlineLarge = IosType.title,
    headlineSmall = IosType.headline,
    bodyLarge = IosType.body,
    bodyMedium = IosType.callout,
    bodySmall = IosType.footnote,
    labelLarge = IosType.button,
    labelSmall = IosType.caption
)

/**
 * 应用主题入口。themeMode 为 SYSTEM 时跟随系统深浅色，否则强制浅色 / 深色。
 */
@Composable
fun AdShieldTheme(themeMode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = if (dark) DarkIosColors else LightIosColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = colors.primary,
            onPrimary = Color.White,
            secondary = colors.success,
            onSecondary = Color.White,
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.card,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.fill,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.separator,
            error = colors.danger
        )
    } else {
        lightColorScheme(
            primary = colors.primary,
            onPrimary = Color.White,
            secondary = colors.success,
            onSecondary = Color.White,
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.card,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.fill,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.separator,
            error = colors.danger
        )
    }

    CompositionLocalProvider(LocalIosColors provides colors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = iosTypography(),
            shapes = IosShapes,
            content = content
        )
    }
}
