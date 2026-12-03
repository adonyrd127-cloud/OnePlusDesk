package com.oneplusdesk.app.ui.desktop

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.oneplusdesk.app.display.BuiltInAppKind
import com.oneplusdesk.app.ui.theme.DeskBorderHighlight
import com.oneplusdesk.app.ui.theme.DeskBorderSubtle
import com.oneplusdesk.app.ui.theme.DeskGlassSurface
import com.oneplusdesk.app.ui.theme.DeskSurfaceElevated
import com.oneplusdesk.app.ui.theme.DeskTextPrimary
import com.oneplusdesk.app.ui.theme.DeskTextSecondary
import com.oneplusdesk.app.ui.theme.OnePlusRed
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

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

@Stable
class FloatingWindow(
    val id: Int,
    val kind: BuiltInAppKind,
    offset: IntOffset,
    size: IntSize
) {
    var offset by mutableStateOf(offset)
    var size by mutableStateOf(size)
}

@Stable
class FloatingWindowManager {
    val windows = mutableStateListOf<FloatingWindow>()
    var bounds by mutableStateOf(IntSize(1920, 1000))
    var density: Float = 1f
    private var nextId = 1

    fun open(kind: BuiltInAppKind): Boolean {
        if (kind == BuiltInAppKind.DIAGNOSTICS) return false
        windows.firstOrNull { it.kind == kind }?.let {
            bringToFront(it)
            return true
        }
        val (wDp, hDp) = when (kind) {
            BuiltInAppKind.BROWSER -> 880 to 600
            BuiltInAppKind.CALCULATOR -> 320 to 460
            BuiltInAppKind.NOTES -> 460 to 420
            BuiltInAppKind.FILES -> 560 to 420
            BuiltInAppKind.DIAGNOSTICS -> 400 to 300
        }
        val width = (wDp * density).roundToInt().coerceAtMost(bounds.width)
        val height = (hDp * density).roundToInt().coerceAtMost(bounds.height)
        val step = ((windows.size % 6) * 34 * density).roundToInt()
        val x = (((bounds.width - width) / 2) + step - (60 * density).roundToInt()).coerceAtLeast(0)
        val y = (((bounds.height - height) / 2) + step - (40 * density).roundToInt()).coerceAtLeast(0)
        windows.add(FloatingWindow(nextId++, kind, IntOffset(x, y), IntSize(width, height)))
        return true
    }

    fun bringToFront(window: FloatingWindow) {
        if (windows.lastOrNull() !== window && windows.remove(window)) {
            windows.add(window)
        }
    }

    fun close(window: FloatingWindow) {
        windows.remove(window)
    }

    fun move(window: FloatingWindow, dx: Int, dy: Int) {
        val grab = (140 * density).roundToInt()
        val titleBar = (38 * density).roundToInt()
        val x = (window.offset.x + dx).coerceIn(-(window.size.width - grab), bounds.width - grab)
        val y = (window.offset.y + dy).coerceIn(0, (bounds.height - titleBar).coerceAtLeast(0))
        window.offset = IntOffset(x, y)
    }

    fun resize(window: FloatingWindow, dx: Int, dy: Int) {
        val minW = (300 * density).roundToInt()
        val minH = (220 * density).roundToInt()
        val maxW = (bounds.width - window.offset.x).coerceAtLeast(minW)
        val maxH = (bounds.height - window.offset.y).coerceAtLeast(minH)
        window.size = IntSize(
            (window.size.width + dx).coerceIn(minW, maxW),
            (window.size.height + dy).coerceIn(minH, maxH)
        )
    }
}

private fun BuiltInAppKind.icon(): ImageVector = when (this) {
    BuiltInAppKind.BROWSER -> Icons.Rounded.Language
    BuiltInAppKind.NOTES -> Icons.Rounded.EditNote
    BuiltInAppKind.CALCULATOR -> Icons.Rounded.Calculate
    BuiltInAppKind.FILES -> Icons.Rounded.Folder
    BuiltInAppKind.DIAGNOSTICS -> Icons.Rounded.Description
}

@Composable
fun FloatingWindowLayer(
    manager: FloatingWindowManager,
    modifier: Modifier = Modifier
) {
    manager.density = LocalDensity.current.density
    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { manager.bounds = it }
    ) {
        manager.windows.forEach { window ->
            key(window.id) { FloatingWindowFrame(manager, window) }
        }
        BuiltInDock(
            manager = manager,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp)
        )
    }
}

@Composable
private fun BuiltInDock(manager: FloatingWindowManager, modifier: Modifier = Modifier) {
    val kinds = listOf(
        BuiltInAppKind.BROWSER,
        BuiltInAppKind.NOTES,
        BuiltInAppKind.CALCULATOR,
        BuiltInAppKind.FILES
    )
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = DeskGlassSurface,
        border = BorderStroke(1.dp, DeskBorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            kinds.forEach { kind ->
                val open = manager.windows.any { it.kind == kind }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (open) OnePlusRed.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f))
                        .clickable { manager.open(kind) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = kind.icon(),
                        contentDescription = kind.label,
                        tint = if (open) OnePlusRed else DeskTextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingWindowFrame(manager: FloatingWindowManager, window: FloatingWindow) {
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
        shape = RoundedCornerShape(12.dp),
        color = DeskGlassSurface,
        border = BorderStroke(1.dp, DeskBorderHighlight),
        shadowElevation = 18.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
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
                Icon(
                    imageVector = window.kind.icon(),
                    contentDescription = null,
                    tint = OnePlusRed,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = window.kind.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = DeskTextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { manager.close(window) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cerrar ventana",
                        tint = DeskTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Box(modifier = Modifier
                .weight(1f)
                .fillMaxWidth()) {
                when (window.kind) {
                    BuiltInAppKind.BROWSER -> BrowserContent()
                    BuiltInAppKind.NOTES -> NotesContent()
                    BuiltInAppKind.CALCULATOR -> CalculatorContent()
                    BuiltInAppKind.FILES -> FilesContent()
                    BuiltInAppKind.DIAGNOSTICS -> Unit
                }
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
private fun BrowserContent() {
    var urlField by remember { mutableStateOf("https://www.google.com") }
    var webView by remember { mutableStateOf<WebView?>(null) }

    fun go(raw: String) {
        val target = normalizeBrowserUrl(raw) ?: return
        urlField = target
        webView?.loadUrl(target)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .clickable { webView?.takeIf { it.canGoBack() }?.goBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Atrás",
                    tint = DeskTextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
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
                    .background(OnePlusRed)
                    .clickable { go(urlField) }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Ir", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "Google" to "https://www.google.com",
                "YouTube" to "https://www.youtube.com",
                "Wikipedia" to "https://es.wikipedia.org",
                "Gmail" to "https://mail.google.com"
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
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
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
                    loadUrl("https://www.google.com")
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
private fun FilesContent() {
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
                text = "Carpeta vacía. Esta vista solo accede al almacenamiento propio de OnePlusDesk (sin permisos amplios). Para el resto de tus archivos usa «Abrir en teléfono».",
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

private const val NOTES_PREFS = "oneplusdesk_notes"
private const val NOTES_KEY = "note"
private const val MAX_NOTE_CHARS = 20_000
