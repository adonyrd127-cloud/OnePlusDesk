package com.oneplusdesk.app.display

import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Display
import com.oneplusdesk.app.OnePlusDeskApp
import com.oneplusdesk.app.ui.desktop.DesktopActivity
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

class DisplayMonitor(private val context: Context) {

    private val displayManager =
        context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private val activityManager =
        context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _externalDisplays = MutableStateFlow<List<ExternalDisplayInfo>>(emptyList())
    val externalDisplays: StateFlow<List<ExternalDisplayInfo>> = _externalDisplays.asStateFlow()

    private val _externalDisplay = MutableStateFlow<ExternalDisplayInfo?>(null)
    val externalDisplay: StateFlow<ExternalDisplayInfo?> = _externalDisplay.asStateFlow()

    private val _displayConnectedEvents = MutableSharedFlow<ExternalDisplayInfo>(
        extraBufferCapacity = 4
    )
    val displayConnectedEvents: SharedFlow<ExternalDisplayInfo> =
        _displayConnectedEvents.asSharedFlow()

    private var isListening = false

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {
            val previousIds = _externalDisplays.value.map { it.displayId }.toSet()
            val updatedList = refreshAllDisplays()
            val newlyAdded = updatedList.firstOrNull { it.displayId !in previousIds }
            if (newlyAdded != null) {
                _displayConnectedEvents.tryEmit(newlyAdded)
            }
        }

        override fun onDisplayRemoved(displayId: Int) {
            refreshAllDisplays()
        }

        override fun onDisplayChanged(displayId: Int) {
            refreshAllDisplays()
        }
    }

    fun start() {
        if (!isListening) {
            isListening = true
            displayManager.registerDisplayListener(displayListener, mainHandler)
        }
        refreshAllDisplays()
    }

    fun stop() {
        if (isListening) {
            isListening = false
            displayManager.unregisterDisplayListener(displayListener)
        }
    }

    fun getAndroidDisplay(displayId: Int): Display? {
        return displayManager.getDisplay(displayId)
    }

    fun refreshDisplays(): ExternalDisplayInfo? {
        return refreshAllDisplays().firstOrNull()
    }

    fun refreshAllDisplays(): List<ExternalDisplayInfo> {
        val presentationIds = displayManager
            .getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .map { it.displayId }
            .toSet()

        val thirdPartyProbeIntent = resolveSampleThirdPartyLaunchIntent()
        val validExternal = DisplayRanking.rankExternalDisplays(
            displayManager.displays
                .filter { display ->
                    display.displayId != Display.DEFAULT_DISPLAY &&
                        display.state != Display.STATE_OFF &&
                        display.mode.physicalWidth > 0 &&
                        display.mode.physicalHeight > 0
                }
                .map { display ->
                    buildDisplayInfo(
                        display = display,
                        isPresentation = display.displayId in presentationIds,
                        thirdPartyProbeIntent = thirdPartyProbeIntent
                    )
                }
        )

        _externalDisplays.value = validExternal
        _externalDisplay.value = validExternal.firstOrNull()
        return validExternal
    }

    fun getDisplayInfoById(displayId: Int): ExternalDisplayInfo? {
        if (displayId == Display.DEFAULT_DISPLAY) return null
        val display = displayManager.getDisplay(displayId) ?: return null
        val isPresentation = displayManager
            .getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .any { it.displayId == displayId }
        return buildDisplayInfo(
            display = display,
            isPresentation = isPresentation,
            thirdPartyProbeIntent = resolveSampleThirdPartyLaunchIntent()
        )
    }

    fun getDefaultDisplayInfo(): ExternalDisplayInfo {
        val display = displayManager.getDisplay(Display.DEFAULT_DISPLAY)
        if (display != null) {
            val mode = display.mode
            val densityDpi = try {
                context.createDisplayContext(display).resources.displayMetrics.densityDpi
            } catch (_: Exception) {
                DisplayMetrics.DENSITY_DEFAULT
            }
            val flags = display.flags
            // In landscape dual-screen mode, width is the longer edge
            val longEdge = maxOf(mode.physicalWidth, mode.physicalHeight).coerceAtLeast(1280)
            val shortEdge = minOf(mode.physicalWidth, mode.physicalHeight).coerceAtLeast(720)
            return ExternalDisplayInfo(
                displayId = Display.DEFAULT_DISPLAY,
                name = "Pantalla Principal",
                widthPx = longEdge,
                heightPx = shortEdge,
                refreshRate = mode.refreshRate.coerceAtLeast(60f),
                densityDpi = densityDpi.coerceAtLeast(DisplayMetrics.DENSITY_MEDIUM),
                isPresentation = false,
                supportsNativeActivities = true,
                displayFlags = flags,
                displayState = display.state,
                isPrivate = (flags and Display.FLAG_PRIVATE) != 0,
                isSecure = (flags and Display.FLAG_SECURE) != 0,
                supportsThirdPartyLaunch = true
            )
        }
        return ExternalDisplayInfo(
            displayId = Display.DEFAULT_DISPLAY,
            name = "Pantalla Principal",
            widthPx = 1920,
            heightPx = 1080,
            refreshRate = 60f,
            densityDpi = DisplayMetrics.DENSITY_HIGH,
            isPresentation = false,
            supportsNativeActivities = true,
            displayFlags = 0,
            displayState = Display.STATE_ON,
            isPrivate = false,
            isSecure = false,
            supportsThirdPartyLaunch = true
        )
    }

    private fun buildDisplayInfo(
        display: Display,
        isPresentation: Boolean,
        thirdPartyProbeIntent: Intent?
    ): ExternalDisplayInfo {
        val mode = display.mode
        val densityDpi = try {
            context.createDisplayContext(display).resources.displayMetrics.densityDpi
        } catch (_: Exception) {
            DisplayMetrics.DENSITY_DEFAULT
        }
        val cleanName = display.name?.takeIf { it.isNotBlank() } ?: "Monitor Externo"
        val flags = display.flags
        val state = display.state
        val isPrivate = (flags and Display.FLAG_PRIVATE) != 0
        val isSecure = (flags and Display.FLAG_SECURE) != 0

        val probeContext = (context.applicationContext as? OnePlusDeskApp)
            ?.resolveBestLaunchContext(display.displayId, context)
            ?: context
        val supportsNative = checkActivityLaunchAllowed(
            probeContext = probeContext,
            displayId = display.displayId,
            probeIntent = Intent(probeContext, DesktopActivity::class.java)
        )
        val supportsThirdParty = if (thirdPartyProbeIntent != null) {
            checkActivityLaunchAllowed(
                probeContext = probeContext,
                displayId = display.displayId,
                probeIntent = thirdPartyProbeIntent
            )
        } else {
            false
        }

        return ExternalDisplayInfo(
            displayId = display.displayId,
            name = cleanName,
            widthPx = mode.physicalWidth.coerceAtLeast(1280),
            heightPx = mode.physicalHeight.coerceAtLeast(720),
            refreshRate = mode.refreshRate.coerceAtLeast(30f),
            densityDpi = densityDpi.coerceAtLeast(DisplayMetrics.DENSITY_MEDIUM),
            isPresentation = isPresentation,
            supportsNativeActivities = supportsNative,
            displayFlags = flags,
            displayState = state,
            isPrivate = isPrivate,
            isSecure = isSecure,
            supportsThirdPartyLaunch = supportsThirdParty
        )
    }

    private fun checkActivityLaunchAllowed(
        probeContext: Context,
        displayId: Int,
        probeIntent: Intent
    ): Boolean {
        return try {
            activityManager.isActivityStartAllowedOnDisplay(probeContext, displayId, probeIntent)
        } catch (_: Exception) {
            false
        }
    }

    private fun resolveSampleThirdPartyLaunchIntent(): Intent? {
        return try {
            val pm = context.packageManager
            val queryIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    queryIntent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(queryIntent, PackageManager.MATCH_ALL)
            }
            val selfPackage = context.packageName
            val candidate = resolveInfos
                .mapNotNull { it.activityInfo }
                .filter { info ->
                    val pkg = info.packageName
                    !pkg.isNullOrBlank() && pkg != selfPackage && !info.name.isNullOrBlank()
                }
                .minWithOrNull(compareBy({ it.packageName }, { it.name }))
                ?: return null

            Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(candidate.packageName, candidate.name)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
            }
        } catch (_: Exception) {
            null
        }
    }
}
