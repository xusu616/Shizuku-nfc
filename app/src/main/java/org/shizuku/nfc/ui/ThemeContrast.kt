package org.shizuku.nfc.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

internal fun contrastRatio(first: Color, second: Color): Float {
    val firstLuminance = first.luminance()
    val secondLuminance = second.luminance()
    return (maxOf(firstLuminance, secondLuminance) + 0.05f) /
        (minOf(firstLuminance, secondLuminance) + 0.05f)
}

internal fun contrastingText(background: Color): Color =
    if (contrastRatio(Color.Black, background) >= contrastRatio(Color.White, background)) Color.Black else Color.White

/** Preserve the accent hue while meeting normal text contrast on its surface. */
internal fun readableAccent(accent: Color, surface: Color): Color {
    val opaque = accent.copy(alpha = 1f)
    if (contrastRatio(opaque, surface) >= 4.5f) return opaque
    val target = contrastingText(surface)
    var low = 0f
    var high = 1f
    repeat(16) {
        val middle = (low + high) / 2
        if (contrastRatio(lerp(opaque, target, middle), surface) >= 4.5f) high = middle else low = middle
    }
    return lerp(opaque, target, high)
}

internal fun ColorScheme.withNeutralSurfaces(dark: Boolean): ColorScheme {
    val background = if (dark) Color.Black else Color.White
    val foreground = if (dark) Color.White else Color.Black
    val container = if (dark) Color(0xFF1E1E1E) else Color(0xFFF2F2F2)
    val readablePrimary = readableAccent(primary, container)
    val readableSecondary = readableAccent(secondary, container)
    val readableTertiary = readableAccent(tertiary, container)
    return copy(
        background = background, onBackground = foreground,
        surface = background, onSurface = foreground,
        surfaceVariant = container, onSurfaceVariant = foreground,
        surfaceDim = container, surfaceBright = container,
        surfaceContainerLowest = background, surfaceContainerLow = container,
        surfaceContainer = container, surfaceContainerHigh = container, surfaceContainerHighest = container,
        primary = readablePrimary, onPrimary = contrastingText(readablePrimary),
        secondary = readableSecondary, onSecondary = contrastingText(readableSecondary),
        tertiary = readableTertiary, onTertiary = contrastingText(readableTertiary),
        onPrimaryContainer = contrastingText(primaryContainer),
        onSecondaryContainer = contrastingText(secondaryContainer),
        onTertiaryContainer = contrastingText(tertiaryContainer)
    )
}
