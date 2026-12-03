package com.oneplusdesk.app.ui.phone

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Display
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.lifecycleScope
import com.oneplusdesk.app.OnePlusDeskApp
import com.oneplusdesk.app.display.CapturedMouseAction
import com.oneplusdesk.app.display.CapturedMouseInterpreter
import com.oneplusdesk.app.display.CapturedPointerEvent
import com.oneplusdesk.app.display.CapturedPointerSample
import com.oneplusdesk.app.display.ExternalCursorController
import com.oneplusdesk.app.service.DesktopOverlayService
import com.oneplusdesk.app.ui.desktop.MultiDisplayPresentationHost
import com.oneplusdesk.app.ui.theme.OnePlusDeskTheme
import com.oneplusdesk.app.viewmodel.DesktopOverlay
import com.oneplusdesk.app.viewmodel.DesktopViewModel
import com.oneplusdesk.app.viewmodel.PhoneViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val phoneViewModel: PhoneViewModel by viewModels()
    private val desktopViewModel: DesktopViewModel by viewModels()

    private var localPresentationHost: MultiDisplayPresentationHost? = null
    private var pointerCaptureHost: PointerCaptureHostLayout? = null
    private var pendingPointerCaptureRequest: Boolean = false
    private val mouseInterpreter = CapturedMouseInterpreter(sensitivity = MOUSE_SENSITIVITY)

    private val pickFilesFolderLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Provider may not support persistable grants
            }
            phoneViewModel.setLinkedFilesTreeUri(uri.toString())
        }
    }

    private val pickWallpaperLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val mimeType = contentResolver.getType(uri)
            if (uri.scheme != ContentResolver.SCHEME_CONTENT ||
                (mimeType != null && !mimeType.startsWith("image/", ignoreCase = true))
            ) {
                phoneViewModel.emitMessage("Archivo no válido: selecciona una imagen de la galería.")
                return@registerForActivityResult
            }
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Provider may not support persistable grants; URI remains usable for current session
            }
            phoneViewModel.selectCustomWallpaper(uri.toString())
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        val app = application as OnePlusDeskApp
        localPresentationHost = MultiDisplayPresentationHost(
            hostContext = this,
            hostDisplayIdProvider = { Display.DEFAULT_DISPLAY },
            displayMonitor = app.displayMonitor,
            desktopViewModel = desktopViewModel,
            useOverlayWindowType = false,
            primaryExternalFullDesktop = true,
            onOpenNotificationSettings = ::openNotificationListenerSettings,
            onActiveCountChanged = { count ->
                phoneViewModel.setLocalPresentationCount(count)
            },
            onError = { err ->
                phoneViewModel.emitMessage(err)
            },
            onPrimaryDisplayChanged = { primaryId ->
                desktopViewModel.updateHostDisplayId(primaryId)
            }
        )

        setupDecorFallbackListener()

        lifecycleScope.launch {
            phoneViewModel.externalDisplays.collect { displays ->
                if (displays.isEmpty()) {
                    releaseExternalPointerCapture()
                    localPresentationHost?.dismissAll()
                } else if (localPresentationHost?.activeDisplayIds?.isNotEmpty() == true) {
                    localPresentationHost?.syncWithDisplays(displays)
                }
            }
        }

        // If DesktopOverlayService hits an OEM error, notify and fall back automatically to Activity Presentation
        lifecycleScope.launch {
            DesktopOverlayService.lastError.collect { err ->
                if (err != null) {
                    phoneViewModel.emitMessage(err)
                    val displays = app.displayMonitor.refreshAllDisplays()
                    if (displays.isNotEmpty() && !DesktopOverlayService.isRunning.value) {
                        localPresentationHost?.syncWithDisplays(displays)
                    }
                }
            }
        }

        lifecycleScope.launch {
            app.displayMonitor.displayConnectedEvents.collect {
                val prefs = app.preferencesRepository.preferencesFlow.first()
                if (prefs.autoLaunchOnConnect) {
                    launchExternalDesktop()
                }
            }
        }

        val composeView = ComposeView(this).apply {
            setContent {
                OnePlusDeskTheme {
                    PhoneDashboardScreen(
                        viewModel = phoneViewModel,
                        onLaunchDesktop = ::launchExternalDesktop,
                        onStopDesktop = ::stopExternalDesktop,
                        onRemoteToggleOverlay = ::toggleRemoteOverlay,
                        onTogglePointerCapture = ::toggleExternalPointerCapture,
                        onOpenAppInfo = ::openAppInfoSettings,
                        onOpenOverlayPermission = ::openOverlayPermissionSettings,
                        onOpenDeveloperOptions = ::openDeveloperOptions,
                        onOpenNotificationAccess = ::openNotificationListenerSettings,
                        onOpenHomeSettings = ::openHomeSettings,
                        onOpenDisplaySettings = ::openDisplaySettings,
                        onPickGalleryWallpaper = {
                            pickWallpaperLauncher.launch(arrayOf("image/*"))
                        },
                        onPickFilesFolder = {
                            pickFilesFolderLauncher.launch(null)
                        }
                    )
                }
            }
        }

        val host = PointerCaptureHostLayout(this).apply {
            addView(
                composeView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }
        pointerCaptureHost = host
        setContentView(host)
    }

    override fun onResume() {
        super.onResume()
        phoneViewModel.refreshStatus()
        if (Settings.canDrawOverlays(this) && localPresentationHost?.activeDisplayIds?.isNotEmpty() == true) {
            localPresentationHost?.dismissAll()
            DesktopOverlayService.start(this)
        }
    }

    override fun onPause() {
        releaseExternalPointerCapture()
        super.onPause()
    }

    override fun onDestroy() {
        releaseExternalPointerCapture()
        pointerCaptureHost = null
        localPresentationHost?.dismissAll()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && pendingPointerCaptureRequest) {
            pendingPointerCaptureRequest = false
            pointerCaptureHost?.let { performHostPointerCapture(it) }
        }
    }

    override fun onPointerCaptureChanged(hasCapture: Boolean) {
        super.onPointerCaptureChanged(hasCapture)
        syncPointerCaptureState(hasCapture)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (phoneViewModel.isPointerCaptured.value && event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_ESCAPE -> {
                    releaseExternalPointerCapture()
                    forwardEscapeToMonitor()
                    return true
                }

                KeyEvent.KEYCODE_DEL -> {
                    forwardBackspaceToMonitor()
                    return true
                }

                KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                    forwardEnterToMonitor()
                    return true
                }

                else -> {
                    val unicode = event.unicodeChar
                    if (unicode != 0 && !Character.isISOControl(unicode)) {
                        forwardCharToMonitor(unicode.toChar().toString())
                        return true
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun setupDecorFallbackListener() {
        window.decorView.setOnCapturedPointerListener { _, event ->
            if (isCaptureActiveForHost()) {
                handleCapturedMouseEvent(event)
                true
            } else {
                false
            }
        }
    }

    private fun isCaptureActiveForHost(): Boolean {
        val host = pointerCaptureHost
        return (host != null && host.hasPointerCapture()) || phoneViewModel.isPointerCaptured.value
    }

    private fun handleCapturedMouseEvent(event: MotionEvent) {
        val actions = mouseInterpreter.process(event.toCapturedPointerEvent())
        for (action in actions) {
            when (action) {
                is CapturedMouseAction.Move -> ExternalCursorController.moveBy(action.dx, action.dy)
                CapturedMouseAction.PrimaryDown -> ExternalCursorController.primaryDown()
                CapturedMouseAction.PrimaryUp -> ExternalCursorController.primaryUp()
                CapturedMouseAction.SecondaryClick -> ExternalCursorController.secondaryClick()
                is CapturedMouseAction.ScrollVertical -> ExternalCursorController.scrollVertical(action.deltaY)
            }
        }
    }

    private fun toggleExternalPointerCapture() {
        val host = pointerCaptureHost ?: return
        if (phoneViewModel.isPointerCaptured.value || host.hasPointerCapture()) {
            releaseExternalPointerCapture()
            return
        }
        if (!host.hasWindowFocus()) {
            pendingPointerCaptureRequest = true
            host.post {
                if (pendingPointerCaptureRequest && host.hasWindowFocus()) {
                    pendingPointerCaptureRequest = false
                    performHostPointerCapture(host)
                }
            }
            return
        }
        pendingPointerCaptureRequest = false
        performHostPointerCapture(host)
    }

    private fun performHostPointerCapture(host: PointerCaptureHostLayout) {
        host.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        host.requestFocus()
        host.requestPointerCapture()
    }

    private fun releaseExternalPointerCapture() {
        pendingPointerCaptureRequest = false
        val host = pointerCaptureHost
        try {
            if (host?.hasPointerCapture() == true) {
                host.releasePointerCapture()
            } else if (window.decorView.hasPointerCapture()) {
                window.decorView.releasePointerCapture()
            }
        } catch (_: Exception) {
            // Safe fallback
        }
        syncPointerCaptureState(false)
    }

    private fun syncPointerCaptureState(hasCapture: Boolean) {
        val wasCaptured = phoneViewModel.isPointerCaptured.value
        desktopViewModel.setPointerCaptureActive(hasCapture)
        if (hasCapture) {
            pendingPointerCaptureRequest = false
            pointerCaptureHost?.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
            phoneViewModel.setPointerCaptured(true)
            ExternalCursorController.setVisible(true)
            if (!wasCaptured) {
                phoneViewModel.emitMessage(
                    "Mouse capturado para los monitores externos. Pulsa ESC o toca \"Liberar Mouse USB\" para liberarlo."
                )
            }
        } else {
            pointerCaptureHost?.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
            val cleanupActions = mouseInterpreter.reset()
            for (action in cleanupActions) {
                if (action is CapturedMouseAction.PrimaryUp) {
                    ExternalCursorController.primaryUp()
                }
            }
            phoneViewModel.setPointerCaptured(false)
        }
    }

    private fun MotionEvent.toCapturedPointerEvent(): CapturedPointerEvent {
        val sampleCount = historySize + 1
        val samples = ArrayList<CapturedPointerSample>(sampleCount)
        for (i in 0 until historySize) {
            samples.add(
                CapturedPointerSample(
                    x = getHistoricalX(i),
                    y = getHistoricalY(i),
                    relativeX = getHistoricalAxisValue(MotionEvent.AXIS_RELATIVE_X, i),
                    relativeY = getHistoricalAxisValue(MotionEvent.AXIS_RELATIVE_Y, i),
                    vScroll = getHistoricalAxisValue(MotionEvent.AXIS_VSCROLL, i)
                )
            )
        }
        samples.add(
            CapturedPointerSample(
                x = x,
                y = y,
                relativeX = getAxisValue(MotionEvent.AXIS_RELATIVE_X),
                relativeY = getAxisValue(MotionEvent.AXIS_RELATIVE_Y),
                vScroll = getAxisValue(MotionEvent.AXIS_VSCROLL)
            )
        )
        return CapturedPointerEvent(
            actionMasked = actionMasked,
            source = source,
            actionButton = actionButton,
            buttonState = buttonState,
            samples = samples
        )
    }

    /**
     * Dedicated focusable host wrapping our phone ComposeView so ViewGroup.dispatchCapturedPointerEvent
     * delivers captured physical mouse events directly to MainActivity instead of letting
     * AndroidComposeView swallow them while keeping phone touch controls interactive.
     */
    private inner class PointerCaptureHostLayout(context: Context) : FrameLayout(context) {
        init {
            isFocusable = true
            isFocusableInTouchMode = true
            defaultFocusHighlightEnabled = false
            descendantFocusability = FOCUS_AFTER_DESCENDANTS
            setOnCapturedPointerListener { _, event ->
                if (isCaptureActiveForHost()) {
                    handleCapturedMouseEvent(event)
                    true
                } else {
                    false
                }
            }
        }

        override fun dispatchCapturedPointerEvent(event: MotionEvent): Boolean {
            if (isCaptureActiveForHost()) {
                handleCapturedMouseEvent(event)
                return true
            }
            return super.dispatchCapturedPointerEvent(event)
        }

        override fun onCapturedPointerEvent(event: MotionEvent): Boolean {
            if (isCaptureActiveForHost()) {
                handleCapturedMouseEvent(event)
                return true
            }
            return super.onCapturedPointerEvent(event)
        }

        override fun onPointerCaptureChange(hasCapture: Boolean) {
            super.onPointerCaptureChange(hasCapture)
            syncPointerCaptureState(hasCapture)
        }
    }

    private fun forwardCharToMonitor(text: String) {
        if (DesktopOverlayService.isRunning.value) {
            DesktopOverlayService.sendTypedChar(this, text)
        } else {
            desktopViewModel.dispatchOverlayKeyChar(text)
        }
    }

    private fun forwardBackspaceToMonitor() {
        if (DesktopOverlayService.isRunning.value) {
            DesktopOverlayService.sendBackspace(this)
        } else {
            desktopViewModel.dispatchOverlayKeyBackspace()
        }
    }

    private fun forwardEnterToMonitor() {
        if (DesktopOverlayService.isRunning.value) {
            DesktopOverlayService.sendEnter(this)
        } else {
            desktopViewModel.dispatchOverlayKeyEnter(this)
        }
    }

    private fun forwardEscapeToMonitor() {
        if (DesktopOverlayService.isRunning.value) {
            DesktopOverlayService.sendEscape(this)
        } else {
            desktopViewModel.dispatchOverlayKeyEscape()
        }
    }

    private fun launchExternalDesktop() {
        phoneViewModel.launchDesktopOnExternalMonitors(
            hostActivity = this,
            onLaunchActivityHostedPresentation = { displays ->
                localPresentationHost?.syncWithDisplays(displays) ?: 0
            }
        )
    }

    private fun stopExternalDesktop() {
        releaseExternalPointerCapture()
        ExternalCursorController.setVisible(false)
        localPresentationHost?.dismissAll()
        if (DesktopOverlayService.isRunning.value) {
            DesktopOverlayService.stop(this)
        }
    }

    private fun toggleRemoteOverlay(overlay: DesktopOverlay) {
        if (DesktopOverlayService.isRunning.value) {
            DesktopOverlayService.toggleOverlay(this, overlay)
        } else {
            desktopViewModel.toggleOverlay(overlay)
        }
    }

    private fun openAppInfoSettings() {
        try {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(
                    this,
                    "No se pudo abrir la información de la aplicación.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun openOverlayPermissionSettings() {
        try {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(
                    this,
                    "No se pudo abrir el permiso de superposición.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun openDeveloperOptions() {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS))
                Toast.makeText(
                    this,
                    "Activa primero Opciones de desarrollador tocando 7 veces en Número de compilación.",
                    Toast.LENGTH_LONG
                ).show()
            } catch (_: Exception) {
                Toast.makeText(
                    this,
                    "No se pudo abrir Ajustes del sistema.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        } catch (_: SecurityException) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun openNotificationListenerSettings() {
        try {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(
                    this,
                    "No se pudo abrir la configuración de notificaciones.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun openHomeSettings() {
        try {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
            } catch (_: Exception) {
                try {
                    startActivity(Intent(Settings.ACTION_SETTINGS))
                } catch (_: Exception) {
                    Toast.makeText(
                        this,
                        "No se pudo abrir la selección de App de inicio.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun openDisplaySettings() {
        try {
            startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(
                    this,
                    "No se pudo abrir los ajustes de pantalla.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    companion object {
        private const val MOUSE_SENSITIVITY = 1.65f
    }
}
