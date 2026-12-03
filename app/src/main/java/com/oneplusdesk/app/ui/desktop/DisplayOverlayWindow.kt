package com.oneplusdesk.app.ui.desktop

import android.content.Context
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.ContextThemeWrapper
import android.view.Display
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.coroutineScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.oneplusdesk.app.R
import com.oneplusdesk.app.display.ExternalCursorController
import com.oneplusdesk.app.display.ExternalDisplayInfo
import com.oneplusdesk.app.ui.theme.OnePlusDeskTheme
import com.oneplusdesk.app.viewmodel.DesktopViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Renders Jetpack Compose directly onto an external [Display] using the official API 31+
 * 3-argument createWindowContext(display, TYPE_APPLICATION_OVERLAY, null) + WindowManager.addView.
 * Designed for ColorOS 16/17 & Android 15–17 strict display-context and theme requirements,
 * keeping the user's phone screen 100% free while external monitors stay active.
 */
class DisplayOverlayWindow(
    serviceContext: Context,
    private val targetDisplay: Display,
    private val displayInfo: ExternalDisplayInfo,
    private val desktopViewModel: DesktopViewModel,
    private val isSecondaryCompanion: Boolean,
    private val callerContextForLaunches: Context,
    private val onOpenNotificationSettings: () -> Unit
) : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()
    private val mainHandler = Handler(Looper.getMainLooper())

    private val windowContext: Context = serviceContext.createWindowContext(
        targetDisplay,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        null
    )
    private val themedContext: Context =
        ContextThemeWrapper(windowContext, R.style.Theme_OnePlusDesk_Desktop)
    private val displayWindowManager: WindowManager =
        windowContext.getSystemService(WindowManager::class.java)

    private var rootContainer: FrameLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var focusObserverJob: Job? = null

    var isShowing: Boolean = false
        private set

    var isWindowFocusable: Boolean = false
        private set

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    override val viewModelStore: ViewModelStore
        get() = store

    fun show() {
        if (isShowing) return

        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        val composeView = ComposeView(themedContext).apply {
            setViewTreeLifecycleOwner(this@DisplayOverlayWindow)
            setViewTreeSavedStateRegistryOwner(this@DisplayOverlayWindow)
            setViewTreeViewModelStoreOwner(this@DisplayOverlayWindow)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                OnePlusDeskTheme {
                    if (isSecondaryCompanion) {
                        SecondaryMonitorDesktopScreen(
                            viewModel = desktopViewModel,
                            monitorInfo = displayInfo
                        )
                    } else {
                        DesktopScreen(
                            viewModel = desktopViewModel,
                            onOpenNotificationSettings = onOpenNotificationSettings,
                            callerContext = callerContextForLaunches,
                            onExitDesktop = null,
                            hostDisplayId = displayInfo.displayId
                        )
                    }
                }
            }
        }

        val container = OverlayRootContainer(themedContext).apply {
            setViewTreeLifecycleOwner(this@DisplayOverlayWindow)
            setViewTreeSavedStateRegistryOwner(this@DisplayOverlayWindow)
            setViewTreeViewModelStoreOwner(this@DisplayOverlayWindow)
            addView(
                composeView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
            addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                if (v.width > 0 && v.height > 0) {
                    ExternalCursorController.registerTarget(
                        displayId = displayInfo.displayId,
                        widthPx = v.width,
                        heightPx = v.height,
                        view = composeView
                    )
                }
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            title = "OnePlusDesk-${displayInfo.displayId}"
        }

        layoutParams = params
        try {
            displayWindowManager.addView(container, params)
        } catch (t: Throwable) {
            layoutParams = null
            if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.CREATED)) {
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            }
            store.clear()
            throw t
        }
        rootContainer = container
        isShowing = true
        isWindowFocusable = false

        if (!isSecondaryCompanion) {
            desktopViewModel.bindHostDisplay(displayInfo.displayId)
        }
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        if (!isSecondaryCompanion) {
            focusObserverJob = lifecycle.coroutineScope.launch {
                lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    desktopViewModel.overlayWindowFocusable.collect { focusable ->
                        setWindowFocusable(focusable)
                    }
                }
            }
        }

        ExternalCursorController.registerTarget(
            displayId = displayInfo.displayId,
            widthPx = displayInfo.widthPx,
            heightPx = displayInfo.heightPx,
            view = composeView
        )
    }

    fun setWindowFocusable(focusable: Boolean) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { setWindowFocusable(focusable) }
            return
        }
        if (!isShowing || isSecondaryCompanion) return
        val container = rootContainer ?: return
        val params = layoutParams ?: return
        if (!container.isAttachedToWindow) return

        val newFlags = if (focusable) {
            params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        } else {
            params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        if (newFlags == params.flags && isWindowFocusable == focusable) return

        params.flags = newFlags
        try {
            displayWindowManager.updateViewLayout(container, params)
            isWindowFocusable = focusable
        } catch (_: IllegalArgumentException) {
            // View detached concurrently during display disconnect
        } catch (_: WindowManager.BadTokenException) {
            // Window token invalidated concurrently
        }
    }

    fun dismiss() {
        if (!isShowing) return
        isShowing = false
        isWindowFocusable = false
        focusObserverJob?.cancel()
        focusObserverJob = null
        mainHandler.removeCallbacksAndMessages(null)
        ExternalCursorController.unregisterTarget(displayInfo.displayId)

        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
        if (!isSecondaryCompanion) {
            desktopViewModel.onDesktopPaused()
        }

        rootContainer?.let { view ->
            try {
                displayWindowManager.removeViewImmediate(view)
            } catch (_: Exception) {
                try {
                    displayWindowManager.removeView(view)
                } catch (_: Exception) {
                    // Already removed
                }
            }
        }
        rootContainer = null
        layoutParams = null

        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.CREATED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        }
        store.clear()
    }

    private inner class OverlayRootContainer(context: Context) : FrameLayout(context) {
        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (isWindowFocusable && event.keyCode == KeyEvent.KEYCODE_BACK) {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    return true
                }
                if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) {
                    desktopViewModel.dispatchOverlayKeyEscape()
                    return true
                }
            }
            return super.dispatchKeyEvent(event)
        }
    }
}
