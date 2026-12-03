package com.oneplusdesk.app.ui.desktop

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.DocumentsContract
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FilterNone
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Minimize
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.oneplusdesk.app.R
import com.oneplusdesk.app.data.AppIconCache
import com.oneplusdesk.app.data.DesktopWebApp
import com.oneplusdesk.app.data.DesktopWebAppCatalog
import com.oneplusdesk.app.display.BuiltInAppKind
import com.oneplusdesk.app.ui.theme.DeskBorderHighlight
import com.oneplusdesk.app.ui.theme.DeskBorderSubtle
import com.oneplusdesk.app.ui.theme.DeskGlassSurface
import com.oneplusdesk.app.ui.theme.DeskSurfaceElevated
import com.oneplusdesk.app.ui.theme.DeskTextPrimary
import com.oneplusdesk.app.ui.theme.DeskTextSecondary
import com.oneplusdesk.app.ui.theme.OnePlusRed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

private const val DESKTOP_CHROME_UA =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

/**
 * Normalizes whatever the user typed in the browser bar into a safe https URL or a search query.
 * Plain http is upgraded to https (cleartext traffic is disabled app-wide); other schemes are rejected.
 */
fun normalizeBrowserUrl(raw: String): String? {
    val input = raw.trim()
    if (input.isEmpty()) return null
    val lower = input.lowercase()
    return when {
        lower.startsWith("https://") -> input
        lower.startsWith("http://") -> "https://" + input.substring(7)
        lower.contains("://") || lower.startsWith("javascript:") || lower.startsWith("file:") ||
            lower.startsWith("data:") || lower.startsWith("intent:") -> null
        input.contains(' ') || !input.contains('.') ->
            "https://www.google.com/search?q=" + Uri.encode(input)
        else -> "https://$input"
    }
}

/** Pure calculator model so the arithmetic is unit-testable without Android. */
class CalculatorModel {
    var display: String = "0"
        private set
    private var accumulator: Double? = null
    private var pendingOp: Char? = null
    private var freshEntry: Boolean = true

    fun press(key: String) {
        when (key) {
            in DIGITS -> enterDigit(key)
            "." -> enterDot()
            "+", "−", "×", "÷" -> enterOperator(key[0])
            "=" -> equals()
            "C" -> clear()
            "±" -> display = format(-current())
            "%" -> display = format(current() / 100.0)
            "⌫" -> backspace()
        }
    }

    private fun current(): Double = display.toDoubleOrNull() ?: 0.0

    private fun enterDigit(d: String) {
        display = if (freshEntry || display == "0" || display == "Error") {
            d
        } else if (display.length < MAX_LEN) {
            display + d
        } else {
            display
        }
        freshEntry = false
    }

    private fun enterDot() {
        if (freshEntry || display == "Error") {
            display = "0."
            freshEntry = false
        } else if (!display.contains('.') && display.length < MAX_LEN) {
            display += "."
        }
    }

    private fun enterOperator(op: Char) {
        val acc = accumulator
        val pending = pendingOp
        accumulator = if (acc != null && pending != null && !freshEntry) {
            val result = apply(acc, current(), pending)
            display = format(result)
            result
        } else {
            current()
        }
        pendingOp = op
        freshEntry = true
    }

    private fun equals() {
        val acc = accumulator
        val pending = pendingOp
        if (acc != null && pending != null) {
            display = format(apply(acc, current(), pending))
            accumulator = null
            pendingOp = null
            freshEntry = true
        }
    }

    private fun clear() {
        display = "0"
        accumulator = null
        pendingOp = null
        freshEntry = true
    }

    private fun backspace() {
        display = if (!freshEntry && display.length > 1 && display != "Error") {
            display.dropLast(1)
        } else {
            "0"
        }
    }

    private fun apply(a: Double, b: Double, op: Char): Double = when (op) {
        '+' -> a + b
        '−' -> a - b
        '×' -> a * b
        '÷' -> if (b == 0.0) Double.NaN else a / b
        else -> b
    }

    private fun format(v: Double): String = when {
        v.isNaN() || v.isInfinite() -> "Error"
        v == v.toLong().toDouble() && abs(v) < 1e15 -> v.toLong().toString()
        else -> v.toString().take(MAX_LEN)
    }

    private companion object {
        val DIGITS = setOf("0", "1", "2", "3", "4", "5", "6", "7", "8", "9")
        const val MAX_LEN = 15
    }
}

enum class WindowSnapState {
    NORMAL,
    MAXIMIZED,
    LEFT_HALF,
    RIGHT_HALF
}

@Stable
class FloatingWindow(
    val id: Int,
    val windowKey: String,
    val title: String,
    val kind: BuiltInAppKind,
    val webApp: DesktopWebApp? = null,
    offset: IntOffset,
    size: IntSize
) {
    var offset by mutableStateOf(offset)
    var size by mutableStateOf(size)
    var isMinimized by mutableStateOf(false)
    var snapState by mutableStateOf(WindowSnapState.NORMAL)
    internal var restoreOffset: IntOffset = offset
    internal var restoreSize: IntSize = size
}

@Stable
class FloatingWindowManager {
    val windows = mutableStateListOf<FloatingWindow>()
    var bounds by mutableStateOf(IntSize(1920, 1000))
    var density: Float = 1f
    private var nextId = 1

    fun open(kind: BuiltInAppKind): Boolean {
        if (kind == BuiltInAppKind.DIAGNOSTICS) return false
        val key = "builtin:${kind.id}"
        windows.firstOrNull { it.windowKey == key }?.let {
            it.isMinimized = false
            bringToFront(it)
            return true
        }
        val (wDp, hDp) = when (kind) {
            BuiltInAppKind.BROWSER -> 920 to 620
            BuiltInAppKind.CALCULATOR -> 320 to 460
            BuiltInAppKind.NOTES -> 480 to 440
            BuiltInAppKind.FILES -> 620 to 460
            BuiltInAppKind.DIAGNOSTICS -> 400 to 300
        }
        addWindow(
            windowKey = key,
            title = kind.label,
            kind = kind,
            webApp = null,
            wDp = wDp,
            hDp = hDp
        )
        return true
    }

    fun openWebApp(webApp: DesktopWebApp): Boolean {
        val key = "webapp:${webApp.id}"
        windows.firstOrNull { it.windowKey == key }?.let {
            it.isMinimized = false
            bringToFront(it)
            return true
        }
        addWindow(
            windowKey = key,
            title = webApp.name,
            kind = BuiltInAppKind.BROWSER,
            webApp = webApp,
            wDp = 960,
            hDp = 640
        )
        return true
    }

    private fun addWindow(
        windowKey: String,
        title: String,
        kind: BuiltInAppKind,
        webApp: DesktopWebApp?,
        wDp: Int,
        hDp: Int
    ) {
        val width = (wDp * density).roundToInt().coerceAtMost(bounds.width)
        val height = (hDp * density).roundToInt().coerceAtMost(bounds.height)
        val step = ((windows.size % 6) * 34 * density).roundToInt()
        val x = (((bounds.width - width) / 2) + step - (60 * density).roundToInt())
            .coerceIn(0, (bounds.width - width).coerceAtLeast(0))
        val y = (((bounds.height - height) / 2) + step - (40 * density).roundToInt())
            .coerceIn(0, (bounds.height - height).coerceAtLeast(0))
        windows.add(
            FloatingWindow(
                id = nextId++,
                windowKey = windowKey,
                title = title,
                kind = kind,
                webApp = webApp,
                offset = IntOffset(x, y),
                size = IntSize(width, height)
            )
        )
    }

    fun bringToFront(window: FloatingWindow) {
        window.isMinimized = false
        if (windows.lastOrNull() !== window && windows.remove(window)) {
            windows.add(window)
        }
    }

    fun toggleMinimizeFromTaskbar(window: FloatingWindow) {
        if (window.isMinimized) {
            bringToFront(window)
        } else if (windows.lastOrNull { !it.isMinimized } === window) {
            window.isMinimized = true
        } else {
            bringToFront(window)
        }
    }

    fun minimize(window: FloatingWindow) {
        window.isMinimized = true
    }

    fun toggleMaximize(window: FloatingWindow) {
        if (window.snapState == WindowSnapState.MAXIMIZED) {
            window.offset = window.restoreOffset
            window.size = window.restoreSize
            window.snapState = WindowSnapState.NORMAL
        } else {
            if (window.snapState == WindowSnapState.NORMAL) {
                window.restoreOffset = window.offset
                window.restoreSize = window.size
            }
            window.offset = IntOffset.Zero
            window.size = bounds
            window.snapState = WindowSnapState.MAXIMIZED
        }
        bringToFront(window)
    }

    fun snapLeft(window: FloatingWindow) {
        if (window.snapState == WindowSnapState.NORMAL) {
            window.restoreOffset = window.offset
            window.restoreSize = window.size
        }
        val halfW = (bounds.width / 2).coerceAtLeast(300)
        window.offset = IntOffset.Zero
        window.size = IntSize(halfW, bounds.height)
        window.snapState = WindowSnapState.LEFT_HALF
        bringToFront(window)
    }

    fun snapRight(window: FloatingWindow) {
        if (window.snapState == WindowSnapState.NORMAL) {
            window.restoreOffset = window.offset
            window.restoreSize = window.size
        }
        val halfW = (bounds.width / 2).coerceAtLeast(300)
        window.offset = IntOffset(bounds.width - halfW, 0)
        window.size = IntSize(halfW, bounds.height)
        window.snapState = WindowSnapState.RIGHT_HALF
        bringToFront(window)
    }

    fun close(window: FloatingWindow) {
        windows.remove(window)
    }

    fun move(window: FloatingWindow, dx: Int, dy: Int) {
        if (window.snapState != WindowSnapState.NORMAL) {
            window.size = window.restoreSize
            window.snapState = WindowSnapState.NORMAL
        }
        val grab = (140 * density).roundToInt()
        val titleBar = (38 * density).roundToInt()
        val x = (window.offset.x + dx).coerceIn(-(window.size.width - grab), bounds.width - grab)
        val y = (window.offset.y + dy).coerceIn(0, (bounds.height - titleBar).coerceAtLeast(0))
        window.offset = IntOffset(x, y)
    }

    fun resize(window: FloatingWindow, dx: Int, dy: Int) {
        window.snapState = WindowSnapState.NORMAL
        val minW = (300 * density).roundToInt()
        val minH = (220 * density).roundToInt()
        val maxW = (bounds.width - window.offset.x).coerceAtLeast(minW)
        val maxH = (bounds.height - window.offset.y).coerceAtLeast(minH)
        window.size = IntSize(
            (window.size.width + dx).coerceIn(minW, maxW),
            (window.size.height + dy).coerceIn(minH, maxH)
        )
        window.restoreSize = window.size
    }
}

fun BuiltInAppKind.icon(): ImageVector = when (this) {
    BuiltInAppKind.BROWSER -> Icons.Rounded.Language
    BuiltInAppKind.NOTES -> Icons.Rounded.EditNote
    BuiltInAppKind.CALCULATOR -> Icons.Rounded.Calculate
    BuiltInAppKind.FILES -> Icons.Rounded.Folder
    BuiltInAppKind.DIAGNOSTICS -> Icons.Rounded.Description
}

fun DesktopWebApp.icon(): ImageVector = when (id) {
    DesktopWebAppCatalog.YOUTUBE.id -> Icons.Rounded.PlayCircle
    DesktopWebAppCatalog.WHATSAPP.id, DesktopWebAppCatalog.TELEGRAM.id -> Icons.AutoMirrored.Rounded.Chat
    DesktopWebAppCatalog.GMAIL.id, DesktopWebAppCatalog.OUTLOOK.id -> Icons.Rounded.Mail
    DesktopWebAppCatalog.DRIVE.id -> Icons.Rounded.Folder
    DesktopWebAppCatalog.YOUTUBE_MUSIC.id, DesktopWebAppCatalog.SPOTIFY.id -> Icons.Rounded.MusicNote
    DesktopWebAppCatalog.CHATGPT.id -> Icons.Rounded.SmartToy
    else -> Icons.Rounded.Public
}

fun FloatingWindow.icon(): ImageVector = webApp?.icon() ?: kind.icon()

fun BuiltInAppKind.sourcePackageNames(): List<String> = when (this) {
    BuiltInAppKind.BROWSER -> listOf(
        "com.android.chrome",
        "com.heytap.browser",
        "com.coloros.browser",
        "org.mozilla.firefox",
        "com.brave.browser",
        "com.microsoft.emmx"
    )
    BuiltInAppKind.NOTES -> listOf(
        "com.oneplus.note",
        "com.coloros.note",
        "com.heytap.note",
        "com.google.android.keep"
    )
    BuiltInAppKind.CALCULATOR -> listOf(
        "com.oneplus.calculator",
        "com.coloros.calculator",
        "com.google.android.calculator"
    )
    BuiltInAppKind.FILES -> listOf(
        "com.oneplus.filemanager",
        "com.coloros.filemanager",
        "com.google.android.apps.nbu.files",
        "com.google.android.documentsui"
    )
    BuiltInAppKind.DIAGNOSTICS -> emptyList()
}

@DrawableRes
fun DesktopWebApp.fallbackDrawableRes(): Int = when (id) {
    DesktopWebAppCatalog.YOUTUBE.id -> R.drawable.ic_webapp_youtube
    DesktopWebAppCatalog.WHATSAPP.id -> R.drawable.ic_webapp_whatsapp
    DesktopWebAppCatalog.GMAIL.id -> R.drawable.ic_webapp_gmail
    DesktopWebAppCatalog.DRIVE.id -> R.drawable.ic_webapp_drive
    DesktopWebAppCatalog.YOUTUBE_MUSIC.id -> R.drawable.ic_webapp_ytmusic
    DesktopWebAppCatalog.CHATGPT.id -> R.drawable.ic_webapp_chatgpt
    DesktopWebAppCatalog.TELEGRAM.id -> R.drawable.ic_webapp_telegram
    DesktopWebAppCatalog.SPOTIFY.id -> R.drawable.ic_webapp_spotify
    else -> R.drawable.ic_webapp_web
}

@DrawableRes
fun BuiltInAppKind.fallbackDrawableRes(): Int = when (this) {
    BuiltInAppKind.BROWSER -> R.drawable.ic_webapp_web
    BuiltInAppKind.NOTES -> R.drawable.ic_builtin_notes
    BuiltInAppKind.CALCULATOR -> R.drawable.ic_builtin_calculator
    BuiltInAppKind.FILES -> R.drawable.ic_builtin_files
    BuiltInAppKind.DIAGNOSTICS -> R.drawable.ic_webapp_web
}

/**
 * Renders the authentic app icon for a Desktop Web App or Built-In Desktop tool:
 * 1) Real installed Android app icon via PackageManager (e.g., YouTube, WhatsApp, Chrome, OnePlus Notes).
 * 2) Real site favicon over HTTPS for custom/uninstalled Web Apps.
 * 3) Full-color branded vector drawable fallback when offline or uninstalled.
 */
@Composable
fun DesktopAppBadgeIcon(
    webApp: DesktopWebApp?,
    builtInKind: BuiltInAppKind?,
    iconCache: AppIconCache,
    size: Dp,
    contentDescription: String? = null,
    modifier: Modifier = Modifier
) {
    val sourcePackages = remember(webApp?.id, builtInKind) {
        webApp?.sourcePackageNames ?: builtInKind?.sourcePackageNames().orEmpty()
    }
    val siteUrl = webApp?.url
    val cacheKey = webApp?.id ?: builtInKind?.id ?: "default"

    var resolvedBitmap by remember(cacheKey, siteUrl) {
        mutableStateOf(
            iconCache.getCachedFirstInstalledIcon(sourcePackages)
                ?: siteUrl?.let { iconCache.getCachedFavicon(it) }
        )
    }

    LaunchedEffect(cacheKey, siteUrl) {
        if (resolvedBitmap == null) {
            val nativeIcon = iconCache.loadFirstInstalledIcon(sourcePackages)
            if (nativeIcon != null) {
                resolvedBitmap = nativeIcon
            } else if (!siteUrl.isNullOrBlank()) {
                val favicon = iconCache.loadFavicon(siteUrl)
                if (favicon != null) {
                    resolvedBitmap = favicon
                }
            }
        }
    }

    val shape = RoundedCornerShape((size.value * 0.24f).coerceIn(4f, 10f).dp)
    val bitmap = resolvedBitmap
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(shape)
        )
    } else {
        val fallbackRes = webApp?.fallbackDrawableRes()
            ?: builtInKind?.fallbackDrawableRes()
            ?: R.drawable.ic_webapp_web
        Image(
            painter = painterResource(id = fallbackRes),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = modifier
                .size(size)
                .clip(shape)
        )
    }
}

@Composable
fun FloatingWindowLayer(
    manager: FloatingWindowManager,
    linkedFilesTreeUri: String?,
    iconCache: AppIconCache,
    modifier: Modifier = Modifier
) {
    manager.density = LocalDensity.current.density
    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { manager.bounds = it }
    ) {
        manager.windows.forEach { window ->
            key(window.id) {
                if (!window.isMinimized) {
                    FloatingWindowFrame(
                        manager = manager,
                        window = window,
                        linkedFilesTreeUri = linkedFilesTreeUri,
                        iconCache = iconCache
                    )
                }
            }
        }
        BuiltInDock(
            manager = manager,
            iconCache = iconCache,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp)
        )
    }
}

@Composable
private fun BuiltInDock(
    manager: FloatingWindowManager,
    iconCache: AppIconCache,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = DeskGlassSurface,
        border = BorderStroke(1.dp, DeskBorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            listOf(
                DesktopWebAppCatalog.YOUTUBE,
                DesktopWebAppCatalog.WHATSAPP,
                DesktopWebAppCatalog.GMAIL
            ).forEach { webApp ->
                val open = manager.windows.any { it.windowKey == "webapp:${webApp.id}" }
                DockIconTile(
                    webApp = webApp,
                    builtInKind = null,
                    iconCache = iconCache,
                    label = webApp.name,
                    active = open,
                    onClick = { manager.openWebApp(webApp) }
                )
            }

            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(1.dp)
                    .background(DeskBorderSubtle)
            )

            listOf(
                BuiltInAppKind.BROWSER,
                BuiltInAppKind.NOTES,
                BuiltInAppKind.CALCULATOR,
                BuiltInAppKind.FILES
            ).forEach { kind ->
                val open = manager.windows.any { it.windowKey == "builtin:${kind.id}" }
                DockIconTile(
                    webApp = null,
                    builtInKind = kind,
                    iconCache = iconCache,
                    label = kind.label,
                    active = open,
                    onClick = { manager.open(kind) }
                )
            }
        }
    }
}

@Composable
private fun DockIconTile(
    webApp: DesktopWebApp?,
    builtInKind: BuiltInAppKind?,
    iconCache: AppIconCache,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(42.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(11.dp),
        color = if (active) OnePlusRed.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f),
        border = if (active) BorderStroke(1.dp, OnePlusRed.copy(alpha = 0.75f)) else null
    ) {
        Box(contentAlignment = Alignment.Center) {
            DesktopAppBadgeIcon(
                webApp = webApp,
                builtInKind = builtInKind,
                iconCache = iconCache,
                size = 28.dp,
                contentDescription = label
            )
        }
    }
}

@Composable
private fun FloatingWindowFrame(
    manager: FloatingWindowManager,
    window: FloatingWindow,
    linkedFilesTreeUri: String?,
    iconCache: AppIconCache
) {
    val density = LocalDensity.current
    Surface(
        modifier = Modifier
            .offset { window.offset }
            .size(
                with(density) { window.size.width.toDp() },
                with(density) { window.size.height.toDp() }
            )
            .pointerInput(window.id) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.type == PointerEventType.Press) manager.bringToFront(window)
                    }
                }
            },
        shape = RoundedCornerShape(if (window.snapState == WindowSnapState.MAXIMIZED) 0.dp else 12.dp),
        color = DeskGlassSurface,
        border = BorderStroke(1.dp, DeskBorderHighlight),
        shadowElevation = 18.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Window Title Bar with drag + snap left/right + minimize + maximize + close
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .background(DeskSurfaceElevated)
                    .pointerInput(window.id) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            manager.move(window, drag.x.roundToInt(), drag.y.roundToInt())
                        }
                    }
                    .padding(start = 12.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DesktopAppBadgeIcon(
                    webApp = window.webApp,
                    builtInKind = window.kind,
                    iconCache = iconCache,
                    size = 20.dp
                )
                Text(
                    text = window.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = DeskTextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                // Snap Left half
                WindowTitleTextButton(
                    text = "◧",
                    active = window.snapState == WindowSnapState.LEFT_HALF,
                    onClick = { manager.snapLeft(window) }
                )
                // Snap Right half
                WindowTitleTextButton(
                    text = "◨",
                    active = window.snapState == WindowSnapState.RIGHT_HALF,
                    onClick = { manager.snapRight(window) }
                )
                // Minimize to taskbar
                WindowTitleIconButton(
                    icon = Icons.Rounded.Minimize,
                    contentDescription = "Minimizar",
                    onClick = { manager.minimize(window) }
                )
                // Maximize / Restore
                WindowTitleIconButton(
                    icon = if (window.snapState == WindowSnapState.MAXIMIZED) {
                        Icons.Rounded.FilterNone
                    } else {
                        Icons.Rounded.CropSquare
                    },
                    contentDescription = "Maximizar o restaurar",
                    onClick = { manager.toggleMaximize(window) }
                )
                // Close
                WindowTitleIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Cerrar ventana",
                    tint = OnePlusRed,
                    onClick = { manager.close(window) }
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when {
                    window.webApp != null -> BrowserContent(
                        initialUrl = window.webApp.url,
                        initialDesktopMode = window.webApp.useDesktopUserAgent,
                        showBookmarksBar = false
                    )
                    window.kind == BuiltInAppKind.BROWSER -> BrowserContent(
                        initialUrl = "https://www.google.com",
                        initialDesktopMode = true,
                        showBookmarksBar = true
                    )
                    window.kind == BuiltInAppKind.NOTES -> NotesContent()
                    window.kind == BuiltInAppKind.CALCULATOR -> CalculatorContent()
                    window.kind == BuiltInAppKind.FILES -> FilesContent(linkedFilesTreeUri)
                    else -> Unit
                }

                if (window.snapState != WindowSnapState.MAXIMIZED) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(26.dp)
                            .pointerInput(window.id) {
                                detectDragGestures { change, drag ->
                                    change.consume()
                                    manager.resize(window, drag.x.roundToInt(), drag.y.roundToInt())
                                }
                            },
                        contentAlignment = Alignment.BottomEnd
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = "Redimensionar",
                            tint = DeskTextSecondary.copy(alpha = 0.6f),
                            modifier = Modifier
                                .padding(4.dp)
                                .size(12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WindowTitleIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color = DeskTextSecondary,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(7.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun WindowTitleTextButton(
    text: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (active) OnePlusRed.copy(alpha = 0.25f) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (active) OnePlusRed else DeskTextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun CalculatorContent() {
    val model = remember { CalculatorModel() }
    var display by remember { mutableStateOf(model.display) }
    val rows = listOf(
        listOf("C", "±", "%", "÷"),
        listOf("7", "8", "9", "×"),
        listOf("4", "5", "6", "−"),
        listOf("1", "2", "3", "+"),
        listOf("0", ".", "⌫", "=")
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = display,
            color = Color.White,
            fontSize = 34.sp,
            fontWeight = FontWeight.Light,
            maxLines = 1,
            textAlign = TextAlign.End,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp, horizontal = 4.dp)
        )
        rows.forEach { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                row.forEach { key ->
                    val isOp = key in setOf("÷", "×", "−", "+", "=")
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                when {
                                    isOp -> OnePlusRed
                                    key in setOf("C", "±", "%", "⌫") -> Color.White.copy(alpha = 0.12f)
                                    else -> Color.White.copy(alpha = 0.06f)
                                }
                            )
                            .clickable {
                                model.press(key)
                                display = model.display
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = key, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun NotesContent() {
    val context = LocalContext.current
    val prefs = remember {
        context.applicationContext.getSharedPreferences(NOTES_PREFS, Context.MODE_PRIVATE)
    }
    var text by remember { mutableStateOf(prefs.getString(NOTES_KEY, "") ?: "") }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        if (text.isEmpty()) {
            Text(
                text = "Escribe aquí… las notas se guardan automáticamente en el teléfono.",
                color = DeskTextSecondary,
                fontSize = 14.sp
            )
        }
        BasicTextField(
            value = text,
            onValueChange = {
                text = it.take(MAX_NOTE_CHARS)
                prefs.edit().putString(NOTES_KEY, text).apply()
            },
            textStyle = TextStyle(color = DeskTextPrimary, fontSize = 15.sp),
            cursorBrush = SolidColor(OnePlusRed),
            modifier = Modifier.fillMaxSize()
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun BrowserContent(
    initialUrl: String,
    initialDesktopMode: Boolean,
    showBookmarksBar: Boolean
) {
    var urlField by remember(initialUrl) { mutableStateOf(initialUrl) }
    var desktopMode by remember(initialUrl) { mutableStateOf(initialDesktopMode) }
    var webView by remember { mutableStateOf<WebView?>(null) }

    fun go(raw: String) {
        val target = normalizeBrowserUrl(raw) ?: return
        urlField = target
        webView?.loadUrl(target)
    }

    fun applyUserAgentAndReload(wv: WebView, desktop: Boolean) {
        wv.settings.userAgentString = if (desktop) DESKTOP_CHROME_UA else null
        wv.settings.useWideViewPort = desktop
        wv.settings.loadWithOverviewMode = desktop
        wv.reload()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            BrowserNavButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Atrás",
                onClick = { webView?.takeIf { it.canGoBack() }?.goBack() }
            )
            BrowserNavButton(
                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Adelante",
                onClick = { webView?.takeIf { it.canGoForward() }?.goForward() }
            )
            BrowserNavButton(
                icon = Icons.Rounded.Refresh,
                contentDescription = "Recargar",
                onClick = { webView?.reload() }
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                BasicTextField(
                    value = urlField,
                    onValueChange = { urlField = it.take(2048) },
                    singleLine = true,
                    textStyle = TextStyle(color = DeskTextPrimary, fontSize = 13.sp),
                    cursorBrush = SolidColor(OnePlusRed),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { go(urlField) }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Box(
                modifier = Modifier
                    .height(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (desktopMode) OnePlusRed.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f))
                    .clickable {
                        desktopMode = !desktopMode
                        webView?.let { applyUserAgentAndReload(it, desktopMode) }
                    }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (desktopMode) Icons.Rounded.DesktopWindows else Icons.Rounded.Smartphone,
                        contentDescription = "Modo PC o móvil",
                        tint = if (desktopMode) OnePlusRed else DeskTextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (desktopMode) "PC" else "Móvil",
                        color = if (desktopMode) OnePlusRed else DeskTextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Box(
                modifier = Modifier
                    .height(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(OnePlusRed)
                    .clickable { go(urlField) }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Ir", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        if (showBookmarksBar) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "Google" to "https://www.google.com",
                    "YouTube" to "https://www.youtube.com",
                    "WhatsApp" to "https://web.whatsapp.com",
                    "Gmail" to "https://mail.google.com",
                    "ChatGPT" to "https://chatgpt.com"
                ).forEach { (label, link) ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .clickable { go(link) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(label, color = DeskTextSecondary, fontSize = 12.sp)
                    }
                }
            }
        }

        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.builtInZoomControls = true
                    settings.displayZoomControls = false
                    if (initialDesktopMode) {
                        settings.userAgentString = DESKTOP_CHROME_UA
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                    }
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView,
                            request: WebResourceRequest
                        ): Boolean {
                            val scheme = request.url.scheme
                            return scheme != "https" && scheme != "http"
                        }

                        override fun onPageFinished(view: WebView, url: String?) {
                            if (!url.isNullOrBlank()) urlField = url
                        }
                    }
                    loadUrl(initialUrl)
                    webView = this
                }
            },
            onRelease = {
                it.stopLoading()
                it.destroy()
                webView = null
            },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(top = 6.dp)
        )
    }
}

@Composable
private fun BrowserNavButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = DeskTextPrimary,
            modifier = Modifier.size(17.dp)
        )
    }
}

private data class SafDocItem(
    val documentId: String,
    val uri: Uri,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long
) {
    val isDirectory: Boolean get() = mimeType == DocumentsContract.Document.MIME_TYPE_DIR
    val isImage: Boolean get() = mimeType.startsWith("image/", ignoreCase = true)
    val isText: Boolean get() = mimeType.startsWith("text/", ignoreCase = true) ||
        name.endsWith(".txt", true) || name.endsWith(".md", true) || name.endsWith(".json", true)
}

@Composable
private fun FilesContent(linkedFilesTreeUri: String?) {
    if (!linkedFilesTreeUri.isNullOrBlank()) {
        SafFilesBrowser(treeUriString = linkedFilesTreeUri)
    } else {
        AppPrivateFilesBrowser()
    }
}

@Composable
private fun SafFilesBrowser(treeUriString: String) {
    val context = LocalContext.current
    val treeUri = remember(treeUriString) { Uri.parse(treeUriString) }
    val rootDocId = remember(treeUri) {
        try {
            DocumentsContract.getTreeDocumentId(treeUri)
        } catch (_: Exception) {
            null
        }
    }

    if (rootDocId == null) {
        AppPrivateFilesBrowser()
        return
    }

    val navStack = remember(treeUriString) { mutableStateListOf(rootDocId to "Carpeta vinculada") }
    val currentDocId = navStack.last().first
    val currentTitle = navStack.last().second

    var items by remember { mutableStateOf<List<SafDocItem>>(emptyList()) }
    var previewImage by remember { mutableStateOf<Pair<String, ImageBitmap>?>(null) }
    var previewText by remember { mutableStateOf<Pair<String, String>?>(null) }

    LaunchedEffect(treeUri, currentDocId) {
        items = withContext(Dispatchers.IO) {
            querySafChildren(context, treeUri, currentDocId)
        }
    }

    if (previewImage != null) {
        val (name, bitmap) = previewImage!!
        Column(modifier = Modifier.fillMaxSize()) {
            PreviewHeader(title = name, onBack = { previewImage = null })
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = bitmap,
                    contentDescription = name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        return
    }

    if (previewText != null) {
        val (name, content) = previewText!!
        Column(modifier = Modifier.fillMaxSize()) {
            PreviewHeader(title = name, onBack = { previewText = null })
            Text(
                text = content,
                color = DeskTextPrimary,
                fontSize = 13.sp,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
            )
        }
        return
    }

    var pendingOpenItem by remember { mutableStateOf<SafDocItem?>(null) }
    LaunchedEffect(pendingOpenItem) {
        val item = pendingOpenItem ?: return@LaunchedEffect
        pendingOpenItem = null
        if (item.isImage) {
            val bmp = withContext(Dispatchers.IO) { decodeSafImage(context, item.uri) }
            if (bmp != null) previewImage = item.name to bmp
        } else if (item.isText) {
            val txt = withContext(Dispatchers.IO) { readSafText(context, item.uri) }
            if (txt != null) previewText = item.name to txt
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .clickable {
                        if (navStack.size > 1) navStack.removeAt(navStack.lastIndex)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = "Subir",
                    tint = DeskTextPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = currentTitle,
                color = DeskTextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${items.size} elementos",
                color = DeskTextSecondary,
                fontSize = 11.sp
            )
        }

        if (items.isEmpty()) {
            Text(
                text = "Carpeta vacía.",
                color = DeskTextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(16.dp)
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(items, key = { it.documentId }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                when {
                                    item.isDirectory -> navStack.add(item.documentId to item.name)
                                    item.isImage || item.isText -> pendingOpenItem = item
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                item.isDirectory -> Icons.Rounded.Folder
                                item.isImage -> Icons.Rounded.Image
                                else -> Icons.Rounded.Description
                            },
                            contentDescription = null,
                            tint = if (item.isDirectory || item.isImage) OnePlusRed else DeskTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = item.name,
                            color = DeskTextPrimary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (!item.isDirectory) {
                            Text(
                                text = "${(item.sizeBytes / 1024L).coerceAtLeast(1)} KB",
                                color = DeskTextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(DeskSurfaceElevated)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BrowserNavButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Volver",
            onClick = onBack
        )
        Text(
            text = title,
            color = DeskTextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AppPrivateFilesBrowser() {
    val context = LocalContext.current
    val root = remember {
        val app = context.applicationContext
        app.getExternalFilesDir(null) ?: app.filesDir
    }
    var dir by remember { mutableStateOf(root) }
    val entries = remember(dir) {
        dir.listFiles()
            ?.sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() })
            ?: emptyList()
    }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .clickable {
                        if (dir != root) dir.parentFile?.let { dir = it }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = "Subir",
                    tint = DeskTextPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = dir.absolutePath.removePrefix(root.parentFile?.absolutePath ?: ""),
                color = DeskTextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (entries.isEmpty()) {
            Text(
                text = "Sin carpeta vinculada aún. En el panel del teléfono toca «Vincular carpeta de archivos» para explorar Descargas, Documentos o Fotos directamente aquí en el monitor.",
                color = DeskTextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(16.dp)
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(entries, key = { it.absolutePath }) { file ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { if (file.isDirectory) dir = file }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (file.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
                            contentDescription = null,
                            tint = if (file.isDirectory) OnePlusRed else DeskTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = file.name,
                            color = DeskTextPrimary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (file.isFile) {
                            Text(
                                text = "${file.length() / 1024} KB",
                                color = DeskTextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun querySafChildren(context: Context, treeUri: Uri, parentDocId: String): List<SafDocItem> {
    return try {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )
        val results = mutableListOf<SafDocItem>()
        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
            while (cursor.moveToNext() && results.size < 200) {
                val docId = cursor.getString(idIdx) ?: continue
                val name = cursor.getString(nameIdx) ?: docId
                val mime = cursor.getString(mimeIdx) ?: "application/octet-stream"
                val size = if (cursor.isNull(sizeIdx)) 0L else cursor.getLong(sizeIdx)
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                results.add(SafDocItem(docId, docUri, name, mime, size))
            }
        }
        results.sortedWith(compareByDescending<SafDocItem> { it.isDirectory }.thenBy { it.name.lowercase() })
    } catch (_: Exception) {
        emptyList()
    }
}

private fun decodeSafImage(context: Context, uri: Uri): ImageBitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        if (bounds.outWidth.toLong() * bounds.outHeight.toLong() > 120_000_000L) return null
        var sample = 1
        while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1200) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val bmp = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return null
        bmp.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}

private fun readSafText(context: Context, uri: Uri): String? {
    return try {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
            val buf = CharArray(24_000)
            val read = reader.read(buf)
            if (read > 0) String(buf, 0, read) else ""
        }
    } catch (_: Exception) {
        null
    }
}

private const val NOTES_PREFS = "oneplusdesk_notes"
private const val NOTES_KEY = "note"
private const val MAX_NOTE_CHARS = 20_000
