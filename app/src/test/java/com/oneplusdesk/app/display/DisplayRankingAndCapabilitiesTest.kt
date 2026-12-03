package com.oneplusdesk.app.display

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DisplayRankingAndCapabilitiesTest {

    @Test
    fun rankExternalDisplays_prefersThirdPartyEligibleMonitorOverLowerIdBlockedMonitor() {
        val dellBlocked = ExternalDisplayInfo(
            displayId = 21,
            name = "DELL SE2416H",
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

        val hpEligible = ExternalDisplayInfo(
            displayId = 22,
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

        val ranked = DisplayRanking.rankExternalDisplays(listOf(dellBlocked, hpEligible))

        assertEquals(listOf(22, 21), ranked.map { it.displayId })
        assertEquals(hpEligible, DisplayRanking.selectPreferredExternalDisplay(listOf(dellBlocked, hpEligible)))
    }

    @Test
    fun rankExternalDisplays_breaksTiesByNativeActivitiesThenPublicThenPresentationThenId() {
        val privatePres = ExternalDisplayInfo(
            displayId = 5,
            name = "Private Monitor",
            widthPx = 1920,
            heightPx = 1080,
            refreshRate = 60f,
            densityDpi = 160,
            isPresentation = true,
            supportsNativeActivities = false,
            displayFlags = ExternalDisplayInfo.FLAG_PRESENTATION or ExternalDisplayInfo.FLAG_PRIVATE,
            isPrivate = true,
            supportsThirdPartyLaunch = false
        )
        val publicNonPres = ExternalDisplayInfo(
            displayId = 8,
            name = "Public Non-Presentation",
            widthPx = 1920,
            heightPx = 1080,
            refreshRate = 60f,
            densityDpi = 160,
            isPresentation = false,
            supportsNativeActivities = false,
            displayFlags = 0,
            isPrivate = false,
            supportsThirdPartyLaunch = false
        )
        val publicPres = ExternalDisplayInfo(
            displayId = 9,
            name = "Public Presentation",
            widthPx = 1920,
            heightPx = 1080,
            refreshRate = 60f,
            densityDpi = 160,
            isPresentation = true,
            supportsNativeActivities = false,
            displayFlags = ExternalDisplayInfo.FLAG_PRESENTATION,
            isPrivate = false,
            supportsThirdPartyLaunch = false
        )
        val nativeOnly = ExternalDisplayInfo(
            displayId = 12,
            name = "Native Desktop Monitor",
            widthPx = 2560,
            heightPx = 1440,
            refreshRate = 60f,
            densityDpi = 160,
            isPresentation = false,
            supportsNativeActivities = true,
            displayFlags = 0,
            isPrivate = false,
            supportsThirdPartyLaunch = false
        )

        val ranked = DisplayRanking.rankExternalDisplays(
            listOf(privatePres, publicNonPres, publicPres, nativeOnly)
        )

        assertEquals(listOf(12, 9, 8, 5), ranked.map { it.displayId })
    }

    @Test
    fun selectPreferredExternalDisplay_returnsNullWhenEmpty() {
        assertNull(DisplayRanking.selectPreferredExternalDisplay(emptyList()))
    }

    @Test
    fun capabilityBadgesAndFlagsSummary_formatFlagsStateAndLaunchCapabilitiesCleanly() {
        val info = ExternalDisplayInfo(
            displayId = 21,
            name = "DELL SE2416H",
            widthPx = 1920,
            heightPx = 1080,
            refreshRate = 60f,
            densityDpi = 160,
            isPresentation = true,
            supportsNativeActivities = false,
            displayFlags = ExternalDisplayInfo.FLAG_PRESENTATION or
                ExternalDisplayInfo.FLAG_PRIVATE or
                ExternalDisplayInfo.FLAG_SECURE,
            displayState = ExternalDisplayInfo.DISPLAY_STATE_ON,
            isPrivate = true,
            isSecure = true,
            supportsThirdPartyLaunch = false
        )

        assertTrue(info.flagsSummary.contains("PRESENTATION"))
        assertTrue(info.flagsSummary.contains("PRIVATE"))
        assertTrue(info.flagsSummary.contains("SECURE"))
        assertEquals("ON", info.stateLabel)
        assertEquals(
            listOf("ID 21", "Presentation", "Private", "Secure", "NativeDesktop ✗", "3rdPartyApps ✗"),
            info.capabilityBadges
        )
        assertTrue(info.diagnosticSummary.contains("ID=21"))
        assertTrue(info.diagnosticSummary.contains("DELL SE2416H"))
        assertTrue(info.diagnosticSummary.contains("thirdParty=false"))
    }

    @Test
    fun flags0x808b_decodesAllColorOsBitsAndExplainsMirrorSinkMode() {
        val dell0x808b = ExternalDisplayInfo(
            displayId = 22,
            name = "DELL SE2416H",
            widthPx = 1920,
            heightPx = 1080,
            refreshRate = 60f,
            densityDpi = 160,
            isPresentation = true,
            supportsNativeActivities = false,
            displayFlags = 0x808b,
            displayState = ExternalDisplayInfo.DISPLAY_STATE_ON,
            isPrivate = false,
            isSecure = true,
            supportsThirdPartyLaunch = false
        )

        assertFalse(dell0x808b.hasSystemDecorations)
        assertTrue(dell0x808b.isTrustedDisplay)
        assertTrue(dell0x808b.allowsContentModeSwitch)
        assertEquals(
            "PRESENTATION|SECURE|PROTECTED_BUFFERS|TRUSTED|CONTENT_MODE_SWITCH(0x808b)",
            dell0x808b.flagsSummary
        )
        assertEquals(
            listOf(
                "ID 22",
                "Presentation",
                "Public",
                "Secure",
                "NativeDesktop ✗",
                "3rdPartyApps ✗",
                "Trusted",
                "ModeSwitch"
            ),
            dell0x808b.capabilityBadges
        )
        assertTrue(dell0x808b.diagnosticSummary.contains("sysDecor=false"))
        assertTrue(dell0x808b.diagnosticSummary.contains("trusted=true"))
        assertTrue(dell0x808b.diagnosticSummary.contains("modeSwitch=true"))

        val explanation = dell0x808b.colorOsModeExplanation()
        assertTrue(explanation.contains("0x808b"))
        assertTrue(explanation.contains("SYSTEM_DECORATIONS"))
        assertTrue(explanation.contains("launchDisplayId=22"))
        assertTrue(explanation.contains("Nivel 1"))
    }

    @Test
    fun extendedDisplayFlags_decodeSystemDecorationsOwnGroupRotatesKeyguardAndUnknownBits() {
        val flags = ExternalDisplayInfo.FLAG_CAN_SHOW_WITH_INSECURE_KEYGUARD or
            ExternalDisplayInfo.FLAG_SHOULD_SHOW_SYSTEM_DECORATIONS or
            ExternalDisplayInfo.FLAG_OWN_DISPLAY_GROUP or
            ExternalDisplayInfo.FLAG_ROTATES_WITH_CONTENT or
            0x2000

        val info = ExternalDisplayInfo(
            displayId = 30,
            name = "Desktop Monitor",
            widthPx = 2560,
            heightPx = 1440,
            refreshRate = 60f,
            densityDpi = 160,
            isPresentation = false,
            supportsNativeActivities = true,
            displayFlags = flags,
            supportsThirdPartyLaunch = true
        )

        assertTrue(info.hasSystemDecorations)
        assertFalse(info.isTrustedDisplay)
        assertFalse(info.allowsContentModeSwitch)
        assertTrue(info.flagsSummary.contains("INSECURE_KEYGUARD"))
        assertTrue(info.flagsSummary.contains("SYSTEM_DECORATIONS"))
        assertTrue(info.flagsSummary.contains("OWN_DISPLAY_GROUP"))
        assertTrue(info.flagsSummary.contains("ROTATES_WITH_CONTENT"))
        assertTrue(info.flagsSummary.contains("UNKNOWN_0x2000"))
        assertTrue(info.capabilityBadges.contains("SysDecor ✓"))
        assertFalse(info.capabilityBadges.contains("Trusted"))
        assertFalse(info.capabilityBadges.contains("ModeSwitch"))
        assertTrue(info.colorOsModeExplanation().contains("terceros"))

        val nativeOnly = info.copy(supportsThirdPartyLaunch = false)
        assertTrue(nativeOnly.colorOsModeExplanation().contains("native=true"))
    }
}
