package com.oneplusdesk.app.display

import com.oneplusdesk.app.data.BlockedLaunchBehavior
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockedLaunchPolicyAndBuiltInResolverTest {

    @Test
    fun blockedLaunchBehaviorFromId_handlesAllEnumValuesNullAndUnknown() {
        assertEquals(BlockedLaunchBehavior.ASK_WITH_BANNER, BlockedLaunchBehavior.fromId(null))
        assertEquals(BlockedLaunchBehavior.ASK_WITH_BANNER, BlockedLaunchBehavior.fromId(""))
        assertEquals(BlockedLaunchBehavior.ASK_WITH_BANNER, BlockedLaunchBehavior.fromId("unknown_mode"))
        assertEquals(
            BlockedLaunchBehavior.ASK_WITH_BANNER,
            BlockedLaunchBehavior.fromId(BlockedLaunchBehavior.ASK_WITH_BANNER.id)
        )
        assertEquals(
            BlockedLaunchBehavior.PREFER_BUILTIN_APP,
            BlockedLaunchBehavior.fromId(BlockedLaunchBehavior.PREFER_BUILTIN_APP.id)
        )
        assertEquals(
            BlockedLaunchBehavior.OPEN_ON_PHONE,
            BlockedLaunchBehavior.fromId(BlockedLaunchBehavior.OPEN_ON_PHONE.id)
        )
    }

    @Test
    fun resolveEquivalentBuiltInApp_mapsNotesBrowsersCalculatorAndFiles() {
        assertEquals(BuiltInAppKind.NOTES, resolveEquivalentBuiltInApp("com.oneplus.note"))
        assertEquals(BuiltInAppKind.NOTES, resolveEquivalentBuiltInApp("com.coloros.note"))
        assertEquals(BuiltInAppKind.NOTES, resolveEquivalentBuiltInApp("com.google.android.keep"))
        assertEquals(BuiltInAppKind.NOTES, resolveEquivalentBuiltInApp("  COM.ONEPLUS.NOTE  "))

        assertEquals(BuiltInAppKind.BROWSER, resolveEquivalentBuiltInApp("com.android.chrome"))
        assertEquals(BuiltInAppKind.BROWSER, resolveEquivalentBuiltInApp("org.mozilla.firefox"))
        assertEquals(BuiltInAppKind.BROWSER, resolveEquivalentBuiltInApp("com.heytap.browser"))

        assertEquals(BuiltInAppKind.CALCULATOR, resolveEquivalentBuiltInApp("com.oneplus.calculator"))
        assertEquals(BuiltInAppKind.CALCULATOR, resolveEquivalentBuiltInApp("com.google.android.calculator"))

        assertEquals(BuiltInAppKind.FILES, resolveEquivalentBuiltInApp("com.oneplus.filemanager"))
        assertEquals(BuiltInAppKind.FILES, resolveEquivalentBuiltInApp("com.google.android.apps.nbu.files"))

        assertNull(resolveEquivalentBuiltInApp("com.whatsapp"))
        assertNull(resolveEquivalentBuiltInApp("com.android.settings"))
        assertNull(resolveEquivalentBuiltInApp(""))
        assertNull(resolveEquivalentBuiltInApp("   "))
    }

    @Test
    fun resolveBlockedLaunchAction_respectsPolicyAndEquivalentAvailability() {
        val mappedBlocked = LaunchResult.PermissionBlocked(
            message = "Blocked",
            failedPackageName = "com.oneplus.note",
            canFallbackToPhoneDisplay = true
        )
        val unmappedBlocked = LaunchResult.PermissionBlocked(
            message = "Blocked",
            failedPackageName = "com.whatsapp",
            canFallbackToPhoneDisplay = true
        )
        val phoneFallbackDisabled = LaunchResult.PermissionBlocked(
            message = "Blocked",
            failedPackageName = "com.whatsapp",
            canFallbackToPhoneDisplay = false
        )
        val blankPackage = LaunchResult.PermissionBlocked(
            message = "Blocked",
            failedPackageName = "",
            canFallbackToPhoneDisplay = true
        )

        assertTrue(
            resolveBlockedLaunchAction(mappedBlocked, BlockedLaunchBehavior.ASK_WITH_BANNER)
                is BlockedLaunchAction.ShowBanner
        )
        assertTrue(
            resolveBlockedLaunchAction(unmappedBlocked, BlockedLaunchBehavior.ASK_WITH_BANNER)
                is BlockedLaunchAction.ShowBanner
        )

        val builtInAction = resolveBlockedLaunchAction(
            mappedBlocked,
            BlockedLaunchBehavior.PREFER_BUILTIN_APP
        )
        assertTrue(builtInAction is BlockedLaunchAction.OpenBuiltInApp)
        assertEquals(BuiltInAppKind.NOTES, (builtInAction as BlockedLaunchAction.OpenBuiltInApp).kind)

        assertTrue(
            resolveBlockedLaunchAction(unmappedBlocked, BlockedLaunchBehavior.PREFER_BUILTIN_APP)
                is BlockedLaunchAction.ShowBanner
        )

        val phoneAction = resolveBlockedLaunchAction(
            unmappedBlocked,
            BlockedLaunchBehavior.OPEN_ON_PHONE
        )
        assertTrue(phoneAction is BlockedLaunchAction.OpenOnPhone)
        assertEquals("com.whatsapp", (phoneAction as BlockedLaunchAction.OpenOnPhone).packageName)

        assertTrue(
            resolveBlockedLaunchAction(phoneFallbackDisabled, BlockedLaunchBehavior.OPEN_ON_PHONE)
                is BlockedLaunchAction.ShowBanner
        )
        assertTrue(
            resolveBlockedLaunchAction(blankPackage, BlockedLaunchBehavior.OPEN_ON_PHONE)
                is BlockedLaunchAction.ShowBanner
        )
    }
}
