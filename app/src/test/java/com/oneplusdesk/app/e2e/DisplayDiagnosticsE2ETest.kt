package com.oneplusdesk.app.e2e

import com.oneplusdesk.app.display.DisplayRanking
import com.oneplusdesk.app.display.ExternalDisplayInfo
import com.oneplusdesk.app.e2e.fixtures.TestDisplayFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Feature 1 (0x808b Flag Bitmask Decoding & Diagnostics) — Phase A pure-JVM E2E tests.
 * Covers Tier 1 (E2E-F1-T1-01, E2E-F1-T1-02, E2E-F1-T1-06) and Tier 2 (E2E-F1-T2-01, E2E-F1-T2-02).
 */
class DisplayDiagnosticsE2ETest {

    /**
     * Test ID: E2E-F1-T1-01
     * Requirement: ORIGINAL_REQUEST.md:12; PROJECT.md F1
     */
    @Test
    fun e2e_f1_t1_01_dellPublicFlags0x000bAnd0x808b_decodesFlagsBadgesAndDiagnosticSummary() {
        val dell0x000b = TestDisplayFixtures.dellSe2416h0x000b()
        val flagsSummary0x000b = dell0x000b.flagsSummary
        assertTrue(flagsSummary0x000b.contains("PRESENTATION"))
        assertTrue(flagsSummary0x000b.contains("SECURE"))
        assertTrue(flagsSummary0x000b.contains("PROTECTED_BUFFERS"))
        assertTrue(flagsSummary0x000b.contains("(0xb)"))

        assertEquals(
            listOf(
                "ID 22",
                "Presentation",
                "Public",
                "Secure",
                "NativeDesktop ✗",
                "3rdPartyApps ✗"
            ),
            dell0x000b.capabilityBadges
        )

        val summary = dell0x000b.diagnosticSummary
        assertTrue(summary.contains("ID=22"))
        assertTrue(summary.contains("name=\"DELL SE2416H\""))
        assertTrue(summary.contains("1920 × 1080@60 Hz"))
        assertTrue(summary.contains("state=ON"))
        assertTrue(summary.contains("native=false"))
        assertTrue(summary.contains("thirdParty=false"))

        // Forward-compatible verification for ColorOS 17 0x808b bitmask before & after M1 decoding
        val dell0x808b = TestDisplayFixtures.dellSe2416h0x808b()
        val flagsSummary0x808b = dell0x808b.flagsSummary
        assertTrue(flagsSummary0x808b.contains("PRESENTATION"))
        assertTrue(flagsSummary0x808b.contains("SECURE"))
        assertTrue(flagsSummary0x808b.contains("PROTECTED_BUFFERS"))
        assertTrue(flagsSummary0x808b.contains("(0x808b)"))
    }

    /**
     * Test ID: E2E-F1-T1-02
     * Requirement: PROJECT.md F1; DisplayRanking
     */
    @Test
    fun e2e_f1_t1_02_displayRanking_ordersThirdPartyNativePublicPresThenPrivatePres() {
        val privatePres = TestDisplayFixtures.privatePresentationMonitor(displayId = 5)
        val publicPres = TestDisplayFixtures.publicPresentationMonitor(displayId = 9)
        val nativeOnly = TestDisplayFixtures.nativeOnlyMonitor(displayId = 12)
        val thirdPartyEligible = TestDisplayFixtures.hpP242vaEligible(displayId = 23)

        val ranked = DisplayRanking.rankExternalDisplays(
            listOf(privatePres, publicPres, nativeOnly, thirdPartyEligible)
        )

        assertEquals(
            listOf(thirdPartyEligible, nativeOnly, publicPres, privatePres),
            ranked
        )
        assertEquals(
            thirdPartyEligible,
            DisplayRanking.selectPreferredExternalDisplay(
                listOf(privatePres, publicPres, nativeOnly, thirdPartyEligible)
            )
        )
    }

    /**
     * Test ID: E2E-F1-T1-06
     * Requirement: PROJECT.md F1 (ExternalDisplayInfo.stateLabel)
     */
    @Test
    fun e2e_f1_t1_06_stateLabel_mapsAllKnownDisplayStates0Through6() {
        val expectedStates = listOf(
            ExternalDisplayInfo.DISPLAY_STATE_UNKNOWN to "UNKNOWN",
            ExternalDisplayInfo.DISPLAY_STATE_OFF to "OFF",
            ExternalDisplayInfo.DISPLAY_STATE_ON to "ON",
            ExternalDisplayInfo.DISPLAY_STATE_DOZE to "DOZE",
            ExternalDisplayInfo.DISPLAY_STATE_DOZE_SUSPEND to "DOZE_SUSPEND",
            ExternalDisplayInfo.DISPLAY_STATE_VR to "VR",
            ExternalDisplayInfo.DISPLAY_STATE_ON_SUSPEND to "ON_SUSPEND"
        )

        for ((stateCode, expectedLabel) in expectedStates) {
            val info = TestDisplayFixtures.dellSe2416h0x808b().copy(displayState = stateCode)
            assertEquals(expectedLabel, info.stateLabel)
        }
    }

    /**
     * Test ID: E2E-F1-T2-01
     * Requirement: PROJECT.md F1
     */
    @Test
    fun e2e_f1_t2_01_zeroDimensionsEmptyNameZeroFlags_formatsNoneAndSafeBadges() {
        val minimal = ExternalDisplayInfo(
            displayId = 0,
            name = "",
            widthPx = 0,
            heightPx = 0,
            refreshRate = 0f,
            densityDpi = 0,
            isPresentation = false,
            displayFlags = 0,
            isPrivate = false,
            isSecure = false
        )

        assertEquals("NONE(0x0)", minimal.flagsSummary)
        assertEquals("0 × 0", minimal.resolutionLabel)
        assertEquals("0 Hz", minimal.refreshRateLabel)
        assertEquals(
            listOf("ID 0", "No-Pres", "Public", "NativeDesktop ✗", "3rdPartyApps ✗"),
            minimal.capabilityBadges
        )
        assertFalse(minimal.capabilityBadges.contains("Secure"))
        assertTrue(minimal.diagnosticSummary.contains("ID=0 name=\"\" res=0 × 0@0 Hz"))
    }

    /**
     * Test ID: E2E-F1-T2-02
     * Requirement: PROJECT.md F1
     */
    @Test
    fun e2e_f1_t2_02_negativeAndUnknownStatesAndHighBitFlags_formatsUnsignedHexCleanly() {
        val negativeState = TestDisplayFixtures.publicPresentationMonitor(displayId = 30)
            .copy(displayState = -1)
        val unknownState = TestDisplayFixtures.publicPresentationMonitor(displayId = 31)
            .copy(displayState = 99)
        val highBitFlags = ExternalDisplayInfo(
            displayId = 32,
            name = "Vendor HighBit Display",
            widthPx = 1920,
            heightPx = 1080,
            refreshRate = 60f,
            densityDpi = 160,
            isPresentation = false,
            displayFlags = Int.MIN_VALUE,
            isPrivate = false,
            isSecure = false
        )

        assertEquals("STATE_-1", negativeState.stateLabel)
        assertEquals("STATE_99", unknownState.stateLabel)
        assertTrue(highBitFlags.flagsSummary.endsWith("(0x80000000)"))
        assertFalse(highBitFlags.flagsSummary.contains("-"))
    }
}
