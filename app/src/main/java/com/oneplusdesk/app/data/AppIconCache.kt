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
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Collections

/**
 * Byte-budgeted memory cache for app icons, web app favicons, and downsampled wallpapers.
 * Responds to OS memory trim callbacks (important on ColorOS 17 background management)
 * and enforces strict URI scheme + image dimension bounds against decompression bombs.
 */
class AppIconCache(private val context: Context) {

    // 12 MB budget for app icons and favicons (measured in KB)
    private val iconCache = object : LruCache<String, ImageBitmap>(12 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            val bytes = value.width.toLong() * value.height.toLong() * 4L
            return (bytes / 1024L).toInt().coerceAtLeast(1)
        }
    }

    // Track hosts whose favicon fetch failed recently to avoid repeated network calls
    private val failedFaviconHosts = Collections.synchronizedSet(HashSet<String>())

    // Single active wallpaper entry (~4 MB at 1080p RGB_565)
    private val wallpaperCache = object : LruCache<String, ImageBitmap>(1) {}

    fun getCachedIcon(packageName: String): ImageBitmap? = iconCache.get(packageName)

    fun getCachedFirstInstalledIcon(packageNames: List<String>): ImageBitmap? {
        for (pkg in packageNames) {
            iconCache.get(pkg)?.let { return it }
        }
        return null
    }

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

    /**
     * Loads the real Android launcher icon for the first installed package in [packageNames].
     * Used so Desktop Web Apps and Built-In tools display the authentic icon of the app on the phone.
     */
    suspend fun loadFirstInstalledIcon(
        packageNames: List<String>,
        iconSizePx: Int = 96
    ): ImageBitmap? {
        if (packageNames.isEmpty()) return null
        getCachedFirstInstalledIcon(packageNames)?.let { return it }
        return withContext(Dispatchers.IO) {
            getCachedFirstInstalledIcon(packageNames)?.let { return@withContext it }
            for (pkg in packageNames) {
                try {
                    val drawable = context.packageManager.getApplicationIcon(pkg)
                    val bitmap = drawableToBitmap(drawable, iconSizePx)
                    val imageBitmap = bitmap.asImageBitmap()
                    iconCache.put(pkg, imageBitmap)
                    return@withContext imageBitmap
                } catch (_: Exception) {
                    // Package not installed; try next candidate
                }
            }
            null
        }
    }

    fun getCachedFavicon(siteUrl: String): ImageBitmap? {
        val host = DesktopWebAppCatalog.extractSafeFaviconHost(siteUrl) ?: return null
        return iconCache.get("$FAVICON_KEY_PREFIX$host")
    }

    /**
     * Fetches and caches a real site favicon over HTTPS with strict byte & timeout caps.
     */
    suspend fun loadFavicon(siteUrl: String, iconSizePx: Int = 96): ImageBitmap? {
        val host = DesktopWebAppCatalog.extractSafeFaviconHost(siteUrl) ?: return null
        val cacheKey = "$FAVICON_KEY_PREFIX$host"
        iconCache.get(cacheKey)?.let { return it }
        if (failedFaviconHosts.contains(host)) return null

        val endpoint = DesktopWebAppCatalog.extractSafeFaviconEndpoint(siteUrl) ?: return null
        return withContext(Dispatchers.IO) {
            iconCache.get(cacheKey)?.let { return@withContext it }
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    connectTimeout = FAVICON_TIMEOUT_MS
                    readTimeout = FAVICON_TIMEOUT_MS
                    instanceFollowRedirects = true
                    requestMethod = "GET"
                    setRequestProperty("Accept", "image/png,image/webp,image/*")
                }
                if (connection.responseCode !in 200..299) {
                    recordFaviconFailure(host)
                    return@withContext null
                }
                val bytes = connection.inputStream.use { input ->
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(4096)
                    var total = 0
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_FAVICON_BYTES) {
                            return@withContext null
                        }
                        out.write(buffer, 0, read)
                    }
                    out.toByteArray()
                }
                if (bytes.isEmpty()) {
                    recordFaviconFailure(host)
                    return@withContext null
                }
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: run {
                    recordFaviconFailure(host)
                    return@withContext null
                }
                // Reject tiny 16x16 generic globe placeholders if possible? Actually allow >= 16px
                val scaled = if (decoded.width > iconSizePx || decoded.height > iconSizePx) {
                    Bitmap.createScaledBitmap(decoded, iconSizePx, iconSizePx, true)
                } else {
                    decoded
                }
                val imageBitmap = scaled.asImageBitmap()
                iconCache.put(cacheKey, imageBitmap)
                imageBitmap
            } catch (_: Exception) {
                recordFaviconFailure(host)
                null
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun recordFaviconFailure(host: String) {
        if (failedFaviconHosts.size > 64) {
            failedFaviconHosts.clear()
        }
        failedFaviconHosts.add(host)
    }

    fun evictIcon(packageName: String) {
        iconCache.remove(packageName)
    }

    fun trimMemory(level: Int) {
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> {
                iconCache.evictAll()
                wallpaperCache.evictAll()
                failedFaviconHosts.clear()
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
        private const val FAVICON_KEY_PREFIX = "favicon:"
        private const val FAVICON_TIMEOUT_MS = 4_000
        private const val MAX_FAVICON_BYTES = 256 * 1024
    }
}
