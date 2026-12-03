package com.oneplusdesk.app.e2e

import com.oneplusdesk.app.display.WindowSizeProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Feature 10 (Desktop Start Menu, Taskbar & Phone UI Integration) — Phase A pure-JVM E2E tests.
 * Covers Tier 1 (E2E-F10-T1-01) and Tier 2 (E2E-F10-T2-01).
 */
class DesktopShellAndPhoneIntegrationE2ETest {

    /**
     * Test ID: E2E-F10-T1-01
     * Requirement: PROJECT.md F10 (WindowSizeProfile)
     */
    @Test
    fun e2e_f10_t1_01_windowSizeProfileFromId_mapsAllCanonicalProfiles() {
        assertEquals(WindowSizeProfile.CENTERED, WindowSizeProfile.fromId("centered"))
        assertEquals(WindowSizeProfile.LEFT_HALF, WindowSizeProfile.fromId("left_half"))
        assertEquals(WindowSizeProfile.RIGHT_HALF, WindowSizeProfile.fromId("right_half"))
        assertEquals(WindowSizeProfile.LARGE_SCREEN, WindowSizeProfile.fromId("large_screen"))

        for (profile in WindowSizeProfile.entries) {
            assertEquals(profile, WindowSizeProfile.fromId(profile.id))
            assertTrue(profile.label.isNotBlank())
            assertTrue(profile.shortLabel.isNotBlank())
        }
    }

    /**
     * Test ID: E2E-F10-T2-01
     * Requirement: PROJECT.md F10 (WindowSizeProfile)
     */
    @Test
    fun e2e_f10_t2_01_windowSizeProfileFromId_defaultsToCenteredOnNullEmptyAndUnknown() {
        assertEquals(WindowSizeProfile.CENTERED, WindowSizeProfile.fromId(null))
        assertEquals(WindowSizeProfile.CENTERED, WindowSizeProfile.fromId(""))
        assertEquals(WindowSizeProfile.CENTERED, WindowSizeProfile.fromId("   "))
        assertEquals(WindowSizeProfile.CENTERED, WindowSizeProfile.fromId("UNKNOWN"))
        assertEquals(WindowSizeProfile.CENTERED, WindowSizeProfile.fromId("LEFT_HALF"))
    }
}
