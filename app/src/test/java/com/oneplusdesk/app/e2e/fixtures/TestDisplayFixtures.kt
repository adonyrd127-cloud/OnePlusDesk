package com.oneplusdesk.app.e2e.fixtures

import com.oneplusdesk.app.display.ExternalDisplayInfo

/**
 * Shared pure-Kotlin display fixtures for Phase A and Phase B E2E tests.
 * Models physical monitors from ORIGINAL_REQUEST.md (OnePlus 15 ColorOS 17).
 */
object TestDisplayFixtures {

    const val DISPLAY_ID_DELL_SE2416H = 22
    const val DISPLAY_ID_HP_P242VA = 23

    const val FLAGS_PUBLIC_PRESENTATION_0X000B =
        ExternalDisplayInfo.FLAG_PRESENTATION or
            ExternalDisplayInfo.FLAG_SECURE or
            ExternalDisplayInfo.FLAG_SUPPORTS_PROTECTED_BUFFERS

    const val FLAGS_COLOROS_PRESENTATION_0X808B = 0x808b

    fun dellSe2416h0x808b(
        displayId: Int = DISPLAY_ID_DELL_SE2416H
    ): ExternalDisplayInfo = ExternalDisplayInfo(
        displayId = displayId,
        name = "DELL SE2416H",
        widthPx = 1920,
        heightPx = 1080,
        refreshRate = 60f,
        densityDpi = 160,
        isPresentation = true,
        supportsNativeActivities = false,
        displayFlags = FLAGS_COLOROS_PRESENTATION_0X808B,
        displayState = ExternalDisplayInfo.DISPLAY_STATE_ON,
        isPrivate = false,
        isSecure = true,
        supportsThirdPartyLaunch = false
    )

    fun dellSe2416h0x000b(
        displayId: Int = DISPLAY_ID_DELL_SE2416H
    ): ExternalDisplayInfo = ExternalDisplayInfo(
        displayId = displayId,
        name = "DELL SE2416H",
        widthPx = 1920,
        heightPx = 1080,
        refreshRate = 60f,
        densityDpi = 160,
        isPresentation = true,
        supportsNativeActivities = false,
        displayFlags = FLAGS_PUBLIC_PRESENTATION_0X000B,
        displayState = ExternalDisplayInfo.DISPLAY_STATE_ON,
        isPrivate = false,
        isSecure = true,
        supportsThirdPartyLaunch = false
    )

    fun hpP242vaEligible(
        displayId: Int = DISPLAY_ID_HP_P242VA
    ): ExternalDisplayInfo = ExternalDisplayInfo(
        displayId = displayId,
        name = "HP P242va",
        widthPx = 1920,
        heightPx = 1080,
        refreshRate = 60f,
        densityDpi = 160,
        isPresentation = true,
        supportsNativeActivities = true,
        displayFlags = ExternalDisplayInfo.FLAG_PRESENTATION,
        displayState = ExternalDisplayInfo.DISPLAY_STATE_ON,
        isPrivate = false,
        isSecure = false,
        supportsThirdPartyLaunch = true
    )

    fun hpP242vaBlocked(
        displayId: Int = DISPLAY_ID_HP_P242VA
    ): ExternalDisplayInfo = ExternalDisplayInfo(
        displayId = displayId,
        name = "HP P242va",
        widthPx = 1920,
        heightPx = 1080,
        refreshRate = 60f,
        densityDpi = 160,
        isPresentation = true,
        supportsNativeActivities = false,
        displayFlags = FLAGS_COLOROS_PRESENTATION_0X808B,
        displayState = ExternalDisplayInfo.DISPLAY_STATE_ON,
        isPrivate = false,
        isSecure = true,
        supportsThirdPartyLaunch = false
    )

    fun nativeOnlyMonitor(
        displayId: Int = 24,
        name: String = "Native Desktop Monitor"
    ): ExternalDisplayInfo = ExternalDisplayInfo(
        displayId = displayId,
        name = name,
        widthPx = 2560,
        heightPx = 1440,
        refreshRate = 60f,
        densityDpi = 160,
        isPresentation = false,
        supportsNativeActivities = true,
        displayFlags = 0,
        displayState = ExternalDisplayInfo.DISPLAY_STATE_ON,
        isPrivate = false,
        isSecure = false,
        supportsThirdPartyLaunch = false
    )

    fun publicPresentationMonitor(
        displayId: Int = 25,
        name: String = "Public Presentation Monitor"
    ): ExternalDisplayInfo = ExternalDisplayInfo(
        displayId = displayId,
        name = name,
        widthPx = 1920,
        heightPx = 1080,
        refreshRate = 60f,
        densityDpi = 160,
        isPresentation = true,
        supportsNativeActivities = false,
        displayFlags = ExternalDisplayInfo.FLAG_PRESENTATION,
        displayState = ExternalDisplayInfo.DISPLAY_STATE_ON,
        isPrivate = false,
        isSecure = false,
        supportsThirdPartyLaunch = false
    )

    fun privatePresentationMonitor(
        displayId: Int = 26,
        name: String = "Private Presentation Monitor"
    ): ExternalDisplayInfo = ExternalDisplayInfo(
        displayId = displayId,
        name = name,
        widthPx = 1920,
        heightPx = 1080,
        refreshRate = 60f,
        densityDpi = 160,
        isPresentation = true,
        supportsNativeActivities = false,
        displayFlags = ExternalDisplayInfo.FLAG_PRESENTATION or ExternalDisplayInfo.FLAG_PRIVATE,
        displayState = ExternalDisplayInfo.DISPLAY_STATE_ON,
        isPrivate = true,
        isSecure = false,
        supportsThirdPartyLaunch = false
    )
}
