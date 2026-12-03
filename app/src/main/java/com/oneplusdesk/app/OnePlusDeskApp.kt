package com.oneplusdesk.app

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import android.provider.Settings
import android.view.Display
import com.oneplusdesk.app.data.AppIconCache
import com.oneplusdesk.app.data.AppRepository
import com.oneplusdesk.app.data.PreferencesRepository
import com.oneplusdesk.app.display.AppLauncher
import com.oneplusdesk.app.display.DisplayMonitor
import com.oneplusdesk.app.display.LaunchResult
import com.oneplusdesk.app.service.DesktopOverlayService
import com.oneplusdesk.app.service.SystemStatusMonitor
import com.oneplusdesk.app.ui.desktop.DesktopActivity
import com.oneplusdesk.app.ui.phone.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap

class OnePlusDeskApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var resumedMainActivity: WeakReference<Activity>? = null
    private val resumedDesktopActivities = ConcurrentHashMap<Int, WeakReference<Activity>>()

    private val _lastDesktopLaunchDiagnostic = MutableStateFlow<String?>(null)
    val lastDesktopLaunchDiagnostic: StateFlow<String?> = _lastDesktopLaunchDiagnostic.asStateFlow()

    private val _isPointerCaptureActive = MutableStateFlow(false)
    val isPointerCaptureActive: StateFlow<Boolean> = _isPointerCaptureActive.asStateFlow()

    lateinit var preferencesRepository: PreferencesRepository
        private set
    lateinit var iconCache: AppIconCache
        private set
    lateinit var appRepository: AppRepository
        private set
    lateinit var displayMonitor: DisplayMonitor
        private set
    lateinit var appLauncher: AppLauncher
        private set
    lateinit var systemStatusMonitor: SystemStatusMonitor
        private set

    private val activityLifecycleCallbacks = object : ActivityLifecycleCallbacks {
        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityStarted(activity: Activity) = Unit

        override fun onActivityResumed(activity: Activity) {
            when (activity) {
                is MainActivity -> {
                    resumedMainActivity = WeakReference(activity)
                }

                is DesktopActivity -> {
                    val displayId = resolveDesktopActivityDisplayId(activity)
                    if (displayId != Display.DEFAULT_DISPLAY && displayId != Display.INVALID_DISPLAY) {
                        resumedDesktopActivities[displayId] = WeakReference(activity)
                    }
                }
            }
        }

        override fun onActivityPaused(activity: Activity) {
            clearTrackedActivity(activity)
        }

        override fun onActivityStopped(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

        override fun onActivityDestroyed(activity: Activity) {
            clearTrackedActivity(activity)
        }
    }

    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(activityLifecycleCallbacks)

        preferencesRepository = PreferencesRepository(this)
        iconCache = AppIconCache(this)
        appRepository = AppRepository(this, iconCache)
        displayMonitor = DisplayMonitor(this)
        appLauncher = AppLauncher(this)
        systemStatusMonitor = SystemStatusMonitor(this)

        displayMonitor.start()
        observeAutoLaunch()
        seedInitialShortcutsOnce()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (::iconCache.isInitialized) {
            iconCache.trimMemory(level)
        }
    }

    /**
     * Resolves the highest-priority alive Activity context for launching windows:
     * (1) active DesktopActivity on [targetDisplayId],
     * (2) any active DesktopActivity on another external display,
     * (3) active/resumed MainActivity,
     * (4) [fallbackContext].
     */
    fun resolveBestLaunchContext(targetDisplayId: Int, fallbackContext: Context): Context {
        resumedDesktopActivities[targetDisplayId]?.get()?.takeIf { it.isAlive() }?.let { return it }

        val iter = resumedDesktopActivities.entries.iterator()
        while (iter.hasNext()) {
            val act = iter.next().value.get()
            if (act.isAlive()) {
                return act!!
            } else {
                iter.remove()
            }
        }

        resumedMainActivity?.get()?.takeIf { it.isAlive() }?.let { return it }
        return fallbackContext
    }

    fun setDesktopLaunchDiagnostic(diagnostic: String?) {
        _lastDesktopLaunchDiagnostic.value = diagnostic
    }

    fun setPointerCaptureActive(active: Boolean) {
        _isPointerCaptureActive.value = active
    }

    private fun resolveDesktopActivityDisplayId(activity: Activity): Int {
        val fromDisplay = activity.display?.displayId
        if (fromDisplay != null && fromDisplay != Display.DEFAULT_DISPLAY && fromDisplay != Display.INVALID_DISPLAY) {
            return fromDisplay
        }
        return activity.intent?.getIntExtra(
            AppLauncher.EXTRA_EXTERNAL_DISPLAY_ID,
            Display.INVALID_DISPLAY
        ) ?: Display.INVALID_DISPLAY
    }

    private fun clearTrackedActivity(activity: Activity) {
        if (activity is MainActivity && resumedMainActivity?.get() === activity) {
            resumedMainActivity = null
        }
        if (activity is DesktopActivity) {
            val iter = resumedDesktopActivities.entries.iterator()
            while (iter.hasNext()) {
                val tracked = iter.next().value.get()
                if (tracked == null || tracked === activity || !tracked.isAlive()) {
                    iter.remove()
                }
            }
        }
    }

    private fun Activity?.isAlive(): Boolean {
        return this != null && !isFinishing && !isDestroyed
    }

    private fun observeAutoLaunch() {
        appScope.launch {
            displayMonitor.displayConnectedEvents.collect { displayInfo ->
                val prefs = preferencesRepository.preferencesFlow.first()
                if (!prefs.autoLaunchOnConnect) return@collect
                val caller = resolveBestLaunchContext(displayInfo.displayId, this@OnePlusDeskApp)
                if (displayInfo.supportsNativeActivities) {
                    when (val result = appLauncher.launchDesktop(displayInfo, callerContext = caller)) {
                        is LaunchResult.Success -> {
                            _lastDesktopLaunchDiagnostic.value = null
                            return@collect
                        }

                        is LaunchResult.PermissionBlocked -> {
                            _lastDesktopLaunchDiagnostic.value =
                                "${result.message}\n${result.diagnosticDetail}"
                        }

                        is LaunchResult.Error -> {
                            _lastDesktopLaunchDiagnostic.value =
                                result.diagnosticDetail ?: result.message
                        }
                    }
                } else {
                    _lastDesktopLaunchDiagnostic.value =
                        "ColorOS/Android reportó supportsNativeActivities=false para ${displayInfo.name} (${displayInfo.diagnosticSummary}). Usando modo Overlay/Presentación."
                }
                if (Settings.canDrawOverlays(this@OnePlusDeskApp)) {
                    DesktopOverlayService.start(this@OnePlusDeskApp)
                }
            }
        }
    }

    private fun seedInitialShortcutsOnce() {
        appScope.launch(Dispatchers.IO) {
            // Completes immediately after first non-empty emission so no permanent collector stays alive
            val apps = appRepository.installedApps.first { it.isNotEmpty() }
            preferencesRepository.seedInitialShortcutsIfNeeded(apps)
        }
    }
}
