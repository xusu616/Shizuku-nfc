package org.shizuku.nfc.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperBitmapTest {
    @Test
    fun keepsSmallImagesAtOriginalResolution() {
        assertEquals(1, wallpaperSampleSize(720, 1080))
    }

    @Test
    fun boundsLargePortraitAndLandscapeImages() {
        for ((width, height) in listOf(4000 to 4249, 16000 to 9000, 9000 to 16000)) {
            val sample = wallpaperSampleSize(width, height)
            assertTrue(maxOf(width, height) / sample <= 1080)
            assertTrue(maxOf(width, height) / (sample / 2) > 1080)
        }
    }
}
