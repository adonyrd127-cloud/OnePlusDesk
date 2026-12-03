package com.oneplusdesk.app.ui.desktop

import android.content.Context
import com.oneplusdesk.app.display.DisplayMonitor
import com.oneplusdesk.app.display.ExistingSurfaceState
import com.oneplusdesk.app.display.ExternalDisplayInfo
import com.oneplusdesk.app.display.PresentationSurfacePlanner
import com.oneplusdesk.app.viewmodel.DesktopViewModel

/**
 * Manages one desktop surface per connected external [android.view.Display]:
 * - Uses [DisplayOverlayWindow] (official WindowContext + WindowManager.addView TYPE_APPLICATION_OVERLAY)
 *   when hosted by [com.oneplusdesk.app.service.DesktopOverlayService] so external monitors stay active
 *   even when the user presses Home and uses other apps on their phone.
 * - Uses [DesktopPresentation] when hosted by an Activity.
 */
class MultiDisplayPresentationHost(
    private val hostContext: Context,
    private val hostDisplayIdProvider: () -> Int,
    private val displayMonitor: DisplayMonitor,
    private val desktopViewModel: DesktopViewModel,
    private val useOverlayWindowType: Boolean,
    private val primaryExternalFullDesktop: Boolean,
    private val onOpenNotificationSettings: () -> Unit,
    private val onActiveCountChanged: (Int) -> Unit = {},
    private val onError: (String) -> Unit = {},
    private val onPrimaryDisplayChanged: (Int?) -> Unit = {}
) {
    private sealed class SurfaceHandle {
        abstract val isShowing: Boolean
        abstract val isSecondaryCompanion: Boolean
        abstract fun dismiss()

        class Overlay(
            val window: DisplayOverlayWindow,
            override val isSecondaryCompanion: Boolean
        ) : SurfaceHandle() {
            override val isShowing: Boolean get() = window.isShowing
            override fun dismiss() = window.dismiss()
        }

        class Pres(
            val presentation: DesktopPresentation,
            override val isSecondaryCompanion: Boolean
        ) : SurfaceHandle() {
            override val isShowing: Boolean get() = presentation.isShowing
            override fun dismiss() = presentation.dismiss()
        }
    }

    private val surfaces = linkedMapOf<Int, SurfaceHandle>()
    private var lastPrimaryDisplayId: Int? = null

    val activeDisplayIds: Set<Int>
        get() = surfaces.keys.toSet()

    fun syncWithDisplays(displays: List<ExternalDisplayInfo>): Int {
        val hostDisplayId = hostDisplayIdProvider()
        val existingStates = surfaces.mapValues { (id, handle) ->
            ExistingSurfaceState(
                displayId = id,
                isSecondaryCompanion = handle.isSecondaryCompanion,
                isShowing = handle.isShowing
            )
        }
        val plan = PresentationSurfacePlanner.planSync(
            displays = displays,
            hostDisplayId = hostDisplayId,
            primaryExternalFullDesktop = primaryExternalFullDesktop,
            existingSurfaces = existingStates
        )

        // Dismiss removed or role-changed surfaces BEFORE creating promoted/demoted ones
        // so outgoing primary calls onDesktopPaused() before incoming primary calls bindHostDisplay().
        for (id in plan.dismissIds) {
            dismissDisplayInternal(id)
        }

        for (spec in plan.createSpecs) {
            val info = spec.displayInfo
            val isSecondary = spec.isSecondaryCompanion
            val androidDisplay = displayMonitor.getAndroidDisplay(info.displayId) ?: continue
            try {
                if (useOverlayWindowType) {
                    val overlayWindow = DisplayOverlayWindow(
                        serviceContext = hostContext,
                        targetDisplay = androidDisplay,
                        displayInfo = info,
                        desktopViewModel = desktopViewModel,
                        isSecondaryCompanion = isSecondary,
                        callerContextForLaunches = hostContext,
                        onOpenNotificationSettings = onOpenNotificationSettings
                    )
                    overlayWindow.show()
                    surfaces[info.displayId] = SurfaceHandle.Overlay(overlayWindow, isSecondary)
                } else {
                    val presentation = DesktopPresentation(
                        outerContext = hostContext,
                        targetDisplay = androidDisplay,
                        displayInfo = info,
                        desktopViewModel = desktopViewModel,
                        isSecondaryCompanion = isSecondary,
                        callerContextForLaunches = hostContext,
                        onOpenNotificationSettings = onOpenNotificationSettings
                    )
                    presentation.setOnDismissListener {
                        if ((surfaces[info.displayId] as? SurfaceHandle.Pres)?.presentation === presentation) {
                            surfaces.remove(info.displayId)
                            onActiveCountChanged(surfaces.size)
                            notifyPrimaryDisplayIfChanged()
                        }
                    }
                    presentation.show()
                    surfaces[info.displayId] = SurfaceHandle.Pres(presentation, isSecondary)
                }
            } catch (e: Exception) {
                surfaces.remove(info.displayId)
                onError("Error al proyectar en ${info.name}: ${e.javaClass.simpleName}: ${e.localizedMessage ?: ""}")
            }
        }

        notifyPrimaryDisplayIfChanged()
        onActiveCountChanged(surfaces.size)
        return surfaces.size
    }

    fun dismissDisplay(displayId: Int) {
        if (!dismissDisplayInternal(displayId)) return
        notifyPrimaryDisplayIfChanged()
        onActiveCountChanged(surfaces.size)
    }

    fun dismissAll() {
        val snapshot = surfaces.values.toList()
        surfaces.clear()
        for (handle in snapshot) {
            try {
                if (handle.isShowing) {
                    handle.dismiss()
                }
            } catch (_: Exception) {
                // Safe cleanup
            }
        }
        notifyPrimaryDisplayIfChanged()
        onActiveCountChanged(0)
    }

    private fun dismissDisplayInternal(displayId: Int): Boolean {
        val handle = surfaces.remove(displayId) ?: return false
        try {
            if (handle.isShowing) {
                handle.dismiss()
            }
        } catch (_: Exception) {
            // Safe cleanup
        }
        return true
    }

    private fun notifyPrimaryDisplayIfChanged() {
        val activePrimary = if (primaryExternalFullDesktop) {
            surfaces.entries.firstOrNull { !it.value.isSecondaryCompanion && it.value.isShowing }?.key
        } else {
            null
        }
        if (activePrimary != lastPrimaryDisplayId) {
            lastPrimaryDisplayId = activePrimary
            onPrimaryDisplayChanged(activePrimary)
        }
    }
}
