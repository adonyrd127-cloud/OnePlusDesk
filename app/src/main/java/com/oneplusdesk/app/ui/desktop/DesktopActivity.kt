package com.oneplusdesk.app.ui.desktop

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Display
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import androidx.compose.ui.platform.ComposeView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.oneplusdesk.app.OnePlusDeskApp
import com.oneplusdesk.app.display.AppLauncher
import com.oneplusdesk.app.display.ExternalCursorController
import com.oneplusdesk.app.ui.theme.OnePlusDeskTheme
import com.oneplusdesk.app.viewmodel.DesktopViewModel
import kotlinx.coroutines.launch

class DesktopActivity : ComponentActivity() {

    private val viewModel: DesktopViewModel by viewModels()
    private var presentationHost: MultiDisplayPresentationHost? = null
    private var registeredDisplayId: Int? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Never hijack the phone's default display: DesktopActivity belongs on external monitors only.
        val hostDisplayId = display?.displayId ?: Display.DEFAULT_DISPLAY
        if (hostDisplayId == Display.DEFAULT_DISPLAY) {
            finish()
            return
        }

        configureImmersiveMode()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val app = application as OnePlusDeskApp
        presentationHost = MultiDisplayPresentationHost(
            hostContext = this,
            hostDisplayIdProvider = { display?.displayId ?: Display.DEFAULT_DISPLAY },
            displayMonitor = app.displayMonitor,
            desktopViewModel = viewModel,
            useOverlayWindowType = false,
            primaryExternalFullDesktop = false,
            onOpenNotificationSettings = ::openNotificationSettings
        )

        lifecycleScope.launch {
            app.displayMonitor.externalDisplays.collect { displays ->
                presentationHost?.syncWithDisplays(displays)
            }
        }

        val composeView = ComposeView(this).apply {
            setContent {
                OnePlusDeskTheme {
                    DesktopScreen(
                        viewModel = viewModel,
                        onOpenNotificationSettings = ::openNotificationSettings,
                        callerContext = this@DesktopActivity,
                        onExitDesktop = ::finish,
                        hostDisplayId = hostDisplayId
                    )
                }
            }
            addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                if (v.width > 0 && v.height > 0) {
                    ExternalCursorController.registerTarget(
                        displayId = hostDisplayId,
                        widthPx = v.width,
                        heightPx = v.height,
                        view = this
                    )
                }
            }
        }
        setContentView(composeView)
        registeredDisplayId = hostDisplayId
        val metrics = resources.displayMetrics
        ExternalCursorController.registerTarget(
            displayId = hostDisplayId,
            widthPx = metrics.widthPixels,
            heightPx = metrics.heightPixels,
            view = composeView
        )
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        bindCurrentDisplay()
    }

    override fun onResume() {
        super.onResume()
        configureImmersiveMode()
        bindCurrentDisplay()
        val app = application as OnePlusDeskApp
        presentationHost?.syncWithDisplays(app.displayMonitor.refreshAllDisplays())
    }

    override fun onPause() {
        super.onPause()
        viewModel.onDesktopPaused()
    }

    override fun onDestroy() {
        registeredDisplayId?.let { ExternalCursorController.unregisterTarget(it) }
        registeredDisplayId = null
        presentationHost?.dismissAll()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            configureImmersiveMode()
        }
    }

    private fun bindCurrentDisplay() {
        val currentDisplayId = display?.displayId
            ?.takeIf { it != Display.DEFAULT_DISPLAY && it != Display.INVALID_DISPLAY }
            ?: intent.getIntExtra(AppLauncher.EXTRA_EXTERNAL_DISPLAY_ID, Display.INVALID_DISPLAY)
        viewModel.bindHostDisplay(displayId = currentDisplayId)
    }

    private fun configureImmersiveMode() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun openNotificationSettings() {
        try {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(
                    Intent(Settings.ACTION_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            } catch (_: Exception) {
                // Ignored safely
            }
        }
    }
}
