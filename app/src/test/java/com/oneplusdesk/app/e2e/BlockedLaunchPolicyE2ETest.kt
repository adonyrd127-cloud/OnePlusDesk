package com.oneplusdesk.app.e2e

import com.oneplusdesk.app.display.CallerContextType
import com.oneplusdesk.app.display.LaunchAttemptPlanner
import com.oneplusdesk.app.display.LaunchIntentPolicy
import com.oneplusdesk.app.display.LaunchMechanism
import com.oneplusdesk.app.display.LaunchPlanExecutor
import com.oneplusdesk.app.display.LaunchResult
import com.oneplusdesk.app.display.StepOutcome
import com.oneplusdesk.app.e2e.fixtures.TestDisplayFixtures
import com.oneplusdesk.app.e2e.fixtures.TestLaunchFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Feature 2 (Configurable Blocked-Launch Policy & Smart Fallback) — Phase A pure-JVM E2E tests.
 * Covers Tier 1 (E2E-F2-T1-01..03) and Tier 2 (E2E-F2-T2-01..02).
 */
class BlockedLaunchPolicyE2ETest {

    /**
     * Test ID: E2E-F2-T1-01
     * Requirement: PROJECT.md F2 (LaunchIntentPolicy)
     */
    @Test
    fun e2e_f2_t1_01_computeExternalLaunchFlags_stripsUriGrantsAndPreservesTaskFlags() {
        val extraFlag = 0x00200000 // FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        val existing = LaunchIntentPolicy.FLAG_GRANT_READ_URI_PERMISSION or
            LaunchIntentPolicy.FLAG_GRANT_WRITE_URI_PERMISSION or
            extraFlag

        val result = LaunchIntentPolicy.computeExternalLaunchFlags(existing)

        assertEquals(0, result and LaunchIntentPolicy.FLAG_GRANT_READ_URI_PERMISSION)
        assertEquals(0, result and LaunchIntentPolicy.FLAG_GRANT_WRITE_URI_PERMISSION)
        assertTrue((result and LaunchIntentPolicy.FLAG_ACTIVITY_NEW_TASK) != 0)
        assertTrue((result and LaunchIntentPolicy.FLAG_ACTIVITY_MULTIPLE_TASK) != 0)
        assertTrue((result and extraFlag) != 0)
    }

    /**
     * Test ID: E2E-F2-T1-02
     * Requirement: PROJECT.md F2 (LaunchAttemptPlanner)
     */
    @Test
    fun e2e_f2_t1_02_buildPlan_ordersMechanismsPerCallerContextTypeWithAlternateDisplay() {
        val dell = TestDisplayFixtures.dellSe2416h0x808b()
        val hp = TestDisplayFixtures.hpP242vaEligible()

        val servicePlan = LaunchAttemptPlanner.buildPlan(
            TestLaunchFixtures.launchPlanRequest(
                packageName = TestLaunchFixtures.PKG_CHROME,
                primaryDisplay = dell,
                allExternalDisplays = listOf(dell, hp),
                callerType = CallerContextType.SERVICE,
                hasBounds = true,
                allowedOnPrimaryForApp = false,
                allowedDisplayIdsForApp = setOf(hp.displayId),
                trampolineEnabled = true
            )
        )
        assertEquals(
            listOf(
                LaunchMechanism.DIRECT_START_ACTIVITY to false,
                LaunchMechanism.DIRECT_START_ACTIVITY to false,
                LaunchMechanism.PENDING_INTENT_BAL to false,
                LaunchMechanism.PENDING_INTENT_BAL to false,
                LaunchMechanism.TRANSLUCENT_TRAMPOLINE to false,
                LaunchMechanism.DIRECT_START_ACTIVITY to true,
                LaunchMechanism.PENDING_INTENT_BAL to true
            ),
            servicePlan.map { it.mechanism to it.isAlternateDisplay }
        )
        assertTrue(servicePlan[0].withBounds)
        assertFalse(servicePlan[1].withBounds)
        assertTrue(servicePlan[2].withBounds)
        assertFalse(servicePlan[3].withBounds)
        assertEquals(hp.displayId, servicePlan[5].targetDisplayId)
        assertEquals(hp.displayId, servicePlan[6].targetDisplayId)

        val appPlan = LaunchAttemptPlanner.buildPlan(
            TestLaunchFixtures.launchPlanRequest(
                packageName = TestLaunchFixtures.PKG_CHROME,
                primaryDisplay = dell,
                allExternalDisplays = listOf(dell, hp),
                callerType = CallerContextType.APPLICATION,
                hasBounds = true,
                allowedOnPrimaryForApp = false,
                allowedDisplayIdsForApp = setOf(hp.displayId),
                trampolineEnabled = true
            )
        )
        assertEquals(
            listOf(
                LaunchMechanism.DIRECT_START_ACTIVITY to false,
                LaunchMechanism.DIRECT_START_ACTIVITY to false,
                LaunchMechanism.TRANSLUCENT_TRAMPOLINE to false,
                LaunchMechanism.PENDING_INTENT_BAL to false,
                LaunchMechanism.PENDING_INTENT_BAL to false,
                LaunchMechanism.DIRECT_START_ACTIVITY to true,
                LaunchMechanism.PENDING_INTENT_BAL to true
            ),
            appPlan.map { it.mechanism to it.isAlternateDisplay }
        )
        assertTrue(appPlan[0].withBounds)
        assertFalse(appPlan[1].withBounds)
        assertTrue(appPlan[3].withBounds)
        assertFalse(appPlan[4].withBounds)

        val activityPlan = LaunchAttemptPlanner.buildPlan(
            TestLaunchFixtures.launchPlanRequest(
                packageName = TestLaunchFixtures.PKG_CHROME,
                primaryDisplay = dell,
                allExternalDisplays = listOf(dell, hp),
                callerType = CallerContextType.ACTIVITY,
                hasBounds = true,
                allowedOnPrimaryForApp = false,
                allowedDisplayIdsForApp = setOf(hp.displayId),
                trampolineEnabled = true
            )
        )
        assertEquals(
            listOf(
                LaunchMechanism.DIRECT_START_ACTIVITY to false,
                LaunchMechanism.DIRECT_START_ACTIVITY to false,
                LaunchMechanism.DIRECT_START_ACTIVITY to true
            ),
            activityPlan.map { it.mechanism to it.isAlternateDisplay }
        )
        assertTrue(activityPlan.none { it.mechanism == LaunchMechanism.PENDING_INTENT_BAL })
        assertTrue(activityPlan.none { it.mechanism == LaunchMechanism.TRANSLUCENT_TRAMPOLINE })
    }

    /**
     * Test ID: E2E-F2-T1-03
     * Requirement: PROJECT.md F2 (LaunchPlanExecutor)
     */
    @Test
    fun e2e_f2_t1_03_executePlan_serviceTrampolineSucceedsAfterDirectAndBalBlocked() {
        val dell = TestDisplayFixtures.dellSe2416h0x808b()
        val request = TestLaunchFixtures.launchPlanRequest(
            packageName = TestLaunchFixtures.PKG_ONEPLUS_NOTE,
            primaryDisplay = dell,
            allExternalDisplays = listOf(dell),
            callerType = CallerContextType.SERVICE,
            hasBounds = true,
            allowedOnPrimaryForApp = false,
            allowedDisplayIdsForApp = emptySet()
        )

        val result = LaunchPlanExecutor.executePlan(request) { spec ->
            when (spec.mechanism) {
                LaunchMechanism.DIRECT_START_ACTIVITY,
                LaunchMechanism.PENDING_INTENT_BAL ->
                    StepOutcome.SecurityBlocked(
                        "SecurityException",
                        TestLaunchFixtures.onePlusNoteSecurityExceptionMessage(dell.displayId)
                    )

                LaunchMechanism.TRANSLUCENT_TRAMPOLINE -> StepOutcome.Launched
            }
        }

        assertEquals(
            LaunchResult.Success(
                launchedDisplayId = dell.displayId,
                launchedDisplayName = dell.name,
                usedAlternateDisplay = false,
                usedDefaultDisplayFallback = false,
                mechanismUsed = LaunchMechanism.TRANSLUCENT_TRAMPOLINE
            ),
            result
        )
    }

    /**
     * Test ID: E2E-F2-T2-01
     * Requirement: PROJECT.md F2 (LaunchPlanExecutor)
     */
    @Test
    fun e2e_f2_t2_01_executePlan_notFoundAndPrimaryInvalidTargetShortCircuitWhileAlternateContinues() {
        val dell = TestDisplayFixtures.dellSe2416h0x808b()
        val hp = TestDisplayFixtures.hpP242vaEligible()
        val request = TestLaunchFixtures.launchPlanRequest(
            packageName = "com.missing.package",
            primaryDisplay = dell,
            allExternalDisplays = listOf(dell, hp),
            callerType = CallerContextType.ACTIVITY,
            hasBounds = true,
            allowedOnPrimaryForApp = false,
            allowedDisplayIdsForApp = setOf(hp.displayId)
        )

        var notFoundCalls = 0
        val notFoundResult = LaunchPlanExecutor.executePlan(request) {
            notFoundCalls++
            StepOutcome.NotFound("Activity not found")
        }
        assertTrue(notFoundResult is LaunchResult.Error)
        assertEquals(1, notFoundCalls)

        var primaryInvalidCalls = 0
        val primaryInvalidResult = LaunchPlanExecutor.executePlan(request) {
            primaryInvalidCalls++
            StepOutcome.InvalidTarget("Display ${dell.displayId} disconnected")
        }
        assertTrue(primaryInvalidResult is LaunchResult.Error)
        assertTrue((primaryInvalidResult as LaunchResult.Error).message.contains("ID ${dell.displayId}"))
        assertEquals(1, primaryInvalidCalls)

        var altInvalidCalls = 0
        val altInvalidResult = LaunchPlanExecutor.executePlan(request) { spec ->
            altInvalidCalls++
            if (spec.isAlternateDisplay) {
                StepOutcome.InvalidTarget("Alternate display ${spec.targetDisplayId} lost")
            } else {
                StepOutcome.SecurityBlocked("SecurityException", "Primary blocked")
            }
        }
        assertEquals(3, altInvalidCalls)
        assertTrue(altInvalidResult is LaunchResult.PermissionBlocked)
        val blocked = altInvalidResult as LaunchResult.PermissionBlocked
        assertTrue(blocked.diagnosticDetail.contains("IllegalArgumentException"))
        assertTrue(blocked.diagnosticDetail.contains("Alternate display ${hp.displayId} lost"))
    }

    /**
     * Test ID: E2E-F2-T2-02
     * Requirement: ORIGINAL_REQUEST.md:10-12; PROJECT.md F2
     */
    @Test
    fun e2e_f2_t2_02_executePlan_blankSecurityExceptionMessageFallsBackToExceptionClassAndDiagnostics() {
        val dell = TestDisplayFixtures.dellSe2416h0x808b()
        val request = TestLaunchFixtures.launchPlanRequest(
            packageName = TestLaunchFixtures.PKG_ONEPLUS_NOTE,
            primaryDisplay = dell,
            allExternalDisplays = listOf(dell),
            callerType = CallerContextType.ACTIVITY,
            hasBounds = true,
            allowedOnPrimaryForApp = false,
            allowedDisplayIdsForApp = emptySet()
        )

        val resultNullMsg = LaunchPlanExecutor.executePlan(request) {
            StepOutcome.SecurityBlocked("SecurityException", null)
        }
        assertTrue(resultNullMsg is LaunchResult.PermissionBlocked)
        val blockedNull = resultNullMsg as LaunchResult.PermissionBlocked
        assertTrue(blockedNull.message.isNotBlank())
        assertTrue(blockedNull.message.contains("Motivo: SecurityException"))
        assertEquals(TestLaunchFixtures.PKG_ONEPLUS_NOTE, blockedNull.failedPackageName)
        assertTrue(blockedNull.canFallbackToPhoneDisplay)
        assertTrue(blockedNull.diagnosticDetail.contains("pkg=${TestLaunchFixtures.PKG_ONEPLUS_NOTE}"))
        assertTrue(blockedNull.diagnosticDetail.contains("caller=Activity"))
        assertTrue(blockedNull.diagnosticDetail.contains("allowedForApp=false"))
        assertTrue(blockedNull.diagnosticDetail.contains("<sin mensaje>"))

        val resultBlankMsg = LaunchPlanExecutor.executePlan(request) {
            StepOutcome.SecurityBlocked("SecurityException", "   ")
        }
        assertTrue(resultBlankMsg is LaunchResult.PermissionBlocked)
        assertTrue((resultBlankMsg as LaunchResult.PermissionBlocked).message.contains("Motivo: SecurityException"))
    }
}
