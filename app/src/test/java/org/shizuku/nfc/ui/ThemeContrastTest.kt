package org.shizuku.nfc.ui

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {
    @Test
    fun dayAndNightUseOppositeNeutralSurfaces() {
        val day = lightColorScheme().withNeutralSurfaces(false)
        val night = darkColorScheme().withNeutralSurfaces(true)
        assertEquals(Color.White, day.background)
        assertEquals(Color.Black, day.onBackground)
        assertEquals(Color.Black, night.background)
        assertEquals(Color.White, night.onBackground)
        listOf(day, night).forEach {
            assertTrue(contrastRatio(it.onSurface, it.surface) >= 4.5f)
            assertTrue(contrastRatio(it.onSurfaceVariant, it.surfaceVariant) >= 4.5f)
        }
    }

    @Test
    fun paleAndDarkWallpaperAccentsStayReadableInBothModes() {
        listOf(Color.White, Color.Black, Color(0xFF90CAF9), Color(0xFF1E3A5F), Color.Yellow).forEach { accent ->
            listOf(lightColorScheme().withNeutralSurfaces(false), darkColorScheme().withNeutralSurfaces(true)).forEach { theme ->
                val adjusted = readableAccent(accent, theme.surfaceVariant)
                assertTrue(contrastRatio(adjusted, theme.surfaceVariant) >= 4.5f)
                assertTrue(contrastRatio(adjusted, theme.background) >= 4.5f)
                assertTrue(contrastRatio(contrastingText(adjusted), adjusted) >= 4.5f)
            }
        }
    }
}
