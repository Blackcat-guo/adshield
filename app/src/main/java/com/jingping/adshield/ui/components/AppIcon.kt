package com.jingping.adshield.ui.components

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.jingping.adshield.ui.theme.IosTheme

/** 应用图标缓存，避免实时列表快速刷新时反复解码 Drawable。 */
private object AppIconCache {
    private val cache = LruCache<String, Bitmap>(64)

    fun get(packageName: String, loader: () -> Bitmap?): Bitmap? {
        cache.get(packageName)?.let { return it }
        val bitmap = loader() ?: return null
        cache.put(packageName, bitmap)
        return bitmap
    }
}

/**
 * 已安装应用的小图标。取不到图标时退回一个中性的占位方块，
 * 不因为在递归/动画中加载失败而抛异常。
 */
@Composable
fun AppIcon(
    packageName: String?,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
    corner: Dp = 8.dp
) {
    val context = LocalContext.current
    val bitmap = remember(packageName) {
        if (packageName.isNullOrBlank()) {
            null
        } else {
            AppIconCache.get(packageName) {
                runCatching {
                    val drawable = context.packageManager.getApplicationIcon(packageName)
                    val source = (drawable as? BitmapDrawable)?.bitmap
                    source ?: drawable.toBitmap(96, 96)
                }.getOrNull()
            }
        }
    }
    val colors = IosTheme.colors
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(corner))
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(corner))
                .background(colors.fill),
            contentAlignment = Alignment.Center
        ) {
            IosIcon(type = IosIconType.APPS, tint = colors.textTertiary, iconSize = size * 0.52f)
        }
    }
}
