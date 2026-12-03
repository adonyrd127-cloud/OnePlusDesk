package com.oneplusdesk.app.e2e

import com.oneplusdesk.app.display.CallerContextType
import com.oneplusdesk.app.display.LaunchPlanExecutor
import com.oneplusdesk.app.display.LaunchResult
import com.oneplusdesk.app.display.StepOutcome
import com.oneplusdesk.app.e2e.fixtures.TestDisplayFixtures
import com.oneplusdesk.app.e2e.fixtures.TestLaunchFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tier 4 Real-World OnePlus 15 ColorOS 17 Scenarios — Phase A pure-JVM E2E tests.
 * Covers E2E-T4-01.
 */
class RealWorldScenariosE2ETest {

    /**
     * Test ID: E2E-T4-01
     * Features: F1, F2
     * Requirement: ORIGINAL_REQUEST.md:8-12 (exact photo error baseline)
     */
    @Test
    fun e2e_t4_01_onePlus15ColorOs17DellSe2416h0x808bOnePlusNote_preservesExactPermissionBlockedBaseline() {
        val dell = TestDisplayFixtures.dellSe2416h0x808b()
        val verbatimOsReason = TestLaunchFixtures.onePlusNoteSecurityExceptionMessage(dell.displayId)
        val request = TestLaunchFixtures.launchPlanRequest(
            packageName = TestLaunchFixtures.PKG_ONEPLUS_NOTE,
            primaryDisplay = dell,
            allExternalDisplays = listOf(dell),
            callerType = CallerContextType.ACTIVITY,
            hasBounds = true,
            allowedOnPrimaryForApp = false,
            allowedDisplayIdsForApp = emptySet()
        )

        val result = LaunchPlanExecutor.executePlan(request) {
            StepOutcome.SecurityBlocked("SecurityException", verbatimOsReason)
        }

        assertTrue(result is LaunchResult.PermissionBlocked)
        val blocked = result as LaunchResult.PermissionBlocked

        assertTrue(blocked.message.contains("DELL SE2416H"))
        assertTrue(blocked.message.contains("ID 22"))
        assertTrue(blocked.message.contains("pantalla no elegible para apps externas"))
        assertTrue(blocked.message.contains(verbatimOsReason))
        assertEquals(TestLaunchFixtures.PKG_ONEPLUS_NOTE, blocked.failedPackageName)
        assertTrue(blocked.canFallbackToPhoneDisplay)
        assertNull(blocked.alternateDisplay)

        val detail = blocked.diagnosticDetail
        assertTrue(detail.contains("pkg=com.oneplus.note"))
        assertTrue(detail.contains("caller=Activity"))
        assertTrue(detail.contains("allowedForApp=false"))
        assertTrue(detail.contains("ID=22"))
        assertTrue(detail.contains("name=\"DELL SE2416H\""))
        assertTrue(detail.contains("1920 × 1080@60 Hz"))
        assertTrue(detail.contains("state=ON"))
        assertTrue(detail.contains("PRESENTATION"))
        assertTrue(detail.contains("SECURE"))
        assertTrue(detail.contains("PROTECTED_BUFFERS"))
        assertTrue(detail.contains("(0x808b)"))
        assertTrue(detail.contains("native=false"))
        assertTrue(detail.contains("thirdParty=false"))
        assertTrue(detail.contains("#1 Direct(display=22, bounds=true) -> SecurityException: $verbatimOsReason"))
        assertTrue(detail.contains("#2 Direct(display=22, bounds=false) -> SecurityException: $verbatimOsReason"))
    }
}
