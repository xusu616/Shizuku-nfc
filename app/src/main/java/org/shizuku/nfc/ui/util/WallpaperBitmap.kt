package org.shizuku.nfc.ui.util

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

internal fun wallpaperSampleSize(width: Int, height: Int): Int {
    var sampleSize = 1
    val longestSide = maxOf(width, height)
    while (longestSide / sampleSize > 1080) sampleSize *= 2
    return sampleSize
}

/** Decode only the pixels needed for display, matching the bundled wallpaper. */
internal fun decodeWallpaperFile(path: String): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val options = BitmapFactory.Options().apply {
        inSampleSize = wallpaperSampleSize(bounds.outWidth, bounds.outHeight)
        inScaled = false
    }
    return BitmapFactory.decodeFile(path, options)?.asImageBitmap()
}
