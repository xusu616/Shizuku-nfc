package org.shizuku.nfc.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.luminance
import org.shizuku.nfc.ui.data.ColorBag

/**
 * 依据壁纸提取的色彩包为 Material 控件提供自适应配色，完全对齐 shizuku-ftp/WallpaperControlsTheme
 */
@Composable
internal fun WallpaperControlsTheme(colorBag: ColorBag, content: @Composable () -> Unit) {
    val base = MaterialTheme.colorScheme
    val dark = base.background.luminance() < 0.5f
    val accent = if (dark) colorBag.vibrant else colorBag.muted
    val onAccent = contrastingText(accent)
    val colors = if (colorBag.useM3Color) base else base.copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = colorBag.vibrant,
        onPrimaryContainer = contrastingText(colorBag.vibrant),
        secondary = accent,
        onSecondary = onAccent,
        secondaryContainer = colorBag.vibrant,
        onSecondaryContainer = contrastingText(colorBag.vibrant),
        tertiary = accent,
        onTertiary = onAccent,
        tertiaryContainer = colorBag.lightMuted,
        onTertiaryContainer = contrastingText(colorBag.lightMuted),
        surfaceTint = accent,
    )
    MaterialTheme(colorScheme = colors.withNeutralSurfaces(dark), content = content)
}
