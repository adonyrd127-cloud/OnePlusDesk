package com.oneplusdesk.app.e2e.fixtures

import com.oneplusdesk.app.display.CallerContextType
import com.oneplusdesk.app.display.ExternalDisplayInfo
import com.oneplusdesk.app.display.LaunchPlanRequest

/**
 * Shared pure-Kotlin launch request and verbatim ColorOS 17 SecurityException builders
 * grounded in ORIGINAL_REQUEST.md.
 */
object TestLaunchFixtures {

    const val PKG_ONEPLUS_NOTE = "com.oneplus.note"
    const val CMP_ONEPLUS_NOTE = "com.oneplus.note/com.nearme.note.main.MainActivity"
    const val PKG_CHROME = "com.android.chrome"

    fun onePlusNoteSecurityExceptionMessage(
        displayId: Int = TestDisplayFixtures.DISPLAY_ID_DELL_SE2416H
    ): String =
        "Permission Denial: starting Intent { act=android.intent.action.MAIN " +
            "cat=[android.intent.category.LAUNCHER] flg=0x18000000 xflg=0x4 " +
            "pkg=$PKG_ONEPLUS_NOTE cmp=$CMP_ONEPLUS_NOTE mCallingUid=10487 } " +
            "from ProcessRecord{d2f1d8f 28462:com.oneplusdesk.app/u0a487} " +
            "(pid=28462, uid=10487) with launchDisplayId=$displayId"

    fun launchPlanRequest(
        packageName: String = PKG_ONEPLUS_NOTE,
        primaryDisplay: ExternalDisplayInfo = TestDisplayFixtures.dellSe2416h0x808b(),
        allExternalDisplays: List<ExternalDisplayInfo> = listOf(primaryDisplay),
        callerType: CallerContextType = CallerContextType.ACTIVITY,
        hasBounds: Boolean = true,
        allowedOnPrimaryForApp: Boolean = false,
        allowedDisplayIdsForApp: Set<Int> = emptySet(),
        trampolineEnabled: Boolean = true
    ): LaunchPlanRequest = LaunchPlanRequest(
        packageName = packageName,
        primaryDisplay = primaryDisplay,
        allExternalDisplays = allExternalDisplays,
        callerType = callerType,
        hasBounds = hasBounds,
        allowedOnPrimaryForApp = allowedOnPrimaryForApp,
        allowedDisplayIdsForApp = allowedDisplayIdsForApp,
        trampolineEnabled = trampolineEnabled
    )
}
