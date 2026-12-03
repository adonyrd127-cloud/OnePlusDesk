package com.oneplusdesk.app.ui.desktop

import android.app.Presentation
import android.content.Context
import android.os.Bundle
import android.view.Display
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.oneplusdesk.app.display.ExternalCursorController
import com.oneplusdesk.app.display.ExternalDisplayInfo
import com.oneplusdesk.app.ui.theme.OnePlusDeskTheme
import com.oneplusdesk.app.viewmodel.DesktopViewModel

class DesktopPresentation(
    outerContext: Context,
    private val targetDisplay: Display,
    private val displayInfo: ExternalDisplayInfo,
    private val desktopViewModel: DesktopViewModel,
    private val isSecondaryCompanion: Boolean,
    private val callerContextForLaunches: Context,
    private val onOpenNotificationSettings: () -> Unit
) : Presentation(outerContext, targetDisplay),
    LifecycleOwner,
    SavedStateRegistryOwner,
    ViewModelStoreOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    override val viewModelStore: ViewModelStore
        get() = store

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        savedStateRegistryController.performRestore(savedInstanceState)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        window?.let { win ->
            win.addFlags(
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            )
            WindowCompat.setDecorFitsSystemWindows(win, false)
            val controller = WindowInsetsControllerCompat(win, win.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())

            win.decorView.setViewTreeLifecycleOwner(this)
            win.decorView.setViewTreeSavedStateRegistryOwner(this)
            win.decorView.setViewTreeViewModelStoreOwner(this)
        }

        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(this@DesktopPresentation)
            setViewTreeSavedStateRegistryOwner(this@DesktopPresentation)
            setViewTreeViewModelStoreOwner(this@DesktopPresentation)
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
            addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                if (v.width > 0 && v.height > 0) {
                    ExternalCursorController.registerTarget(
                        displayId = displayInfo.displayId,
                        widthPx = v.width,
                        heightPx = v.height,
                        view = this
                    )
                }
            }
        }

        setContentView(composeView)
        ExternalCursorController.registerTarget(
            displayId = displayInfo.displayId,
            widthPx = displayInfo.widthPx,
            heightPx = displayInfo.heightPx,
            view = composeView
        )
    }

    override fun onStart() {
        super.onStart()
        if (!isSecondaryCompanion) {
            desktopViewModel.bindHostDisplay(targetDisplay.displayId)
        }
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onStop() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        if (!isSecondaryCompanion) {
            desktopViewModel.onDesktopPaused()
        }
        super.onStop()
    }

    override fun dismiss() {
        ExternalCursorController.unregisterTarget(displayInfo.displayId)
        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.CREATED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        }
        store.clear()
        super.dismiss()
    }
}
