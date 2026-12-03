package com.oneplusdesk.app.data

import android.content.ComponentCallbacks2
import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Byte-budgeted memory cache for app icons and downsampled wallpapers.
 * Responds to OS memory trim callbacks (important on ColorOS 17 background management)
 * and enforces strict URI scheme + image dimension bounds against decompression bombs.
 */
class AppIconCache(private val context: Context) {

    // 12 MB budget for app icons (measured in KB)
    private val iconCache = object : LruCache<String, ImageBitmap>(12 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            val bytes = value.width.toLong() * value.height.toLong() * 4L
            return (bytes / 1024L).toInt().coerceAtLeast(1)
        }
    }

    // Single active wallpaper entry (~4 MB at 1080p RGB_565)
    private val wallpaperCache = object : LruCache<String, ImageBitmap>(1) {}

    fun getCachedIcon(packageName: String): ImageBitmap? = iconCache.get(packageName)

    suspend fun loadIcon(packageName: String, iconSizePx: Int = 96): ImageBitmap? {
        iconCache.get(packageName)?.let { return it }
        return withContext(Dispatchers.IO) {
            iconCache.get(packageName)?.let { return@withContext it }
            try {
                val drawable = context.packageManager.getApplicationIcon(packageName)
                val bitmap = drawableToBitmap(drawable, iconSizePx)
                val imageBitmap = bitmap.asImageBitmap()
                iconCache.put(packageName, imageBitmap)
                imageBitmap
            } catch (_: Exception) {
                null
            }
        }
    }

    fun evictIcon(packageName: String) {
        iconCache.remove(packageName)
    }

    fun trimMemory(level: Int) {
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> {
                iconCache.evictAll()
                wallpaperCache.evictAll()
            }

            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
                iconCache.trimToSize(iconCache.maxSize() / 2)
            }
        }
    }

    suspend fun loadWallpaper(uriString: String, maxWidth: Int = 1920, maxHeight: Int = 1080): ImageBitmap? {
        val cacheKey = "$uriString@${maxWidth}x$maxHeight"
        wallpaperCache.get(cacheKey)?.let { return it }
        return withContext(Dispatchers.IO) {
            wallpaperCache.get(cacheKey)?.let { return@withContext it }
            try {
                val uri = Uri.parse(uriString)
                // Security: allow only SAF/MediaStore content:// URIs (reject file:// or arbitrary schemes)
                if (uri.scheme != ContentResolver.SCHEME_CONTENT) {
                    return@withContext null
                }
                val mimeType = context.contentResolver.getType(uri)
                if (mimeType != null && !mimeType.startsWith("image/", ignoreCase = true)) {
                    return@withContext null
                }

                val boundsOptions = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOptions)
                }
                val rawW = boundsOptions.outWidth
                val rawH = boundsOptions.outHeight
                if (rawW <= 0 || rawH <= 0) {
                    return@withContext null
                }
                // Guard against extreme decompression bombs (> 120 megapixels)
                if (rawW.toLong() * rawH.toLong() > MAX_DECODE_PIXELS) {
                    return@withContext null
                }

                val sampleSize = calculateInSampleSize(rawW, rawH, maxWidth, maxHeight)
                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    // RGB_565 halves wallpaper RAM footprint (~4 MB vs ~8 MB at 1080p)
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOptions)
                } ?: return@withContext null

                val imageBitmap = bitmap.asImageBitmap()
                wallpaperCache.put(cacheKey, imageBitmap)
                imageBitmap
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            if (src.width <= sizePx && src.height <= sizePx) {
                return src
            }
            return Bitmap.createScaledBitmap(src, sizePx, sizePx, true)
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqWidth: Int, reqHeight: Int): Int {
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    companion object {
        private const val MAX_DECODE_PIXELS = 120_000_000L
    }
}
