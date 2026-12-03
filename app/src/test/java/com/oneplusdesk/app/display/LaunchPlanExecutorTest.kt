package com.oneplusdesk.app.display

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LaunchPlanExecutorTest {

    private val dellDisplay = ExternalDisplayInfo(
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

    private val hpDisplayEligible = ExternalDisplayInfo(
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

    @Test
    fun intentFlags_stripsUriGrantsAndSetsNewTaskAndMultipleTask() {
        val initialFlags = LaunchIntentPolicy.FLAG_GRANT_READ_URI_PERMISSION or
            LaunchIntentPolicy.FLAG_GRANT_WRITE_URI_PERMISSION or
            0x00200000 // FLAG_ACTIVITY_RESET_TASK_IF_NEEDED

        val computed = LaunchIntentPolicy.computeExternalLaunchFlags(initialFlags)

        assertEquals(0, computed and LaunchIntentPolicy.FLAG_GRANT_READ_URI_PERMISSION)
        assertEquals(0, computed and LaunchIntentPolicy.FLAG_GRANT_WRITE_URI_PERMISSION)
        assertTrue((computed and LaunchIntentPolicy.FLAG_ACTIVITY_NEW_TASK) != 0)
        assertTrue((computed and LaunchIntentPolicy.FLAG_ACTIVITY_MULTIPLE_TASK) != 0)
        assertTrue((computed and 0x00200000) != 0)
    }

    @Test
    fun buildPlan_serviceCallerWithBounds_includesDirectBalTrampolineAndEligibleAlternate() {
        val request = LaunchPlanRequest(
            packageName = "com.android.chrome",
            primaryDisplay = dellDisplay,
            allExternalDisplays = listOf(dellDisplay, hpDisplayEligible),
            callerType = CallerContextType.SERVICE,
            hasBounds = true,
            allowedOnPrimaryForApp = false,
            allowedDisplayIdsForApp = setOf(hpDisplayEligible.displayId)
        )

        val plan = LaunchAttemptPlanner.buildPlan(request)

        assertEquals(7, plan.size)
        assertEquals(LaunchMechanism.DIRECT_START_ACTIVITY to true, plan[0].mechanism to plan[0].withBounds)
        assertEquals(21, plan[0].targetDisplayId)
        assertEquals(LaunchMechanism.DIRECT_START_ACTIVITY to false, plan[1].mechanism to plan[1].withBounds)
        assertEquals(LaunchMechanism.PENDING_INTENT_BAL to true, plan[2].mechanism to plan[2].withBounds)
        assertEquals(LaunchMechanism.PENDING_INTENT_BAL to false, plan[3].mechanism to plan[3].withBounds)
        assertEquals(LaunchMechanism.TRANSLUCENT_TRAMPOLINE to false, plan[4].mechanism to plan[4].withBounds)

        assertTrue(plan[5].isAlternateDisplay)
        assertEquals(22, plan[5].targetDisplayId)
        assertEquals(LaunchMechanism.DIRECT_START_ACTIVITY, plan[5].mechanism)

        assertTrue(plan[6].isAlternateDisplay)
        assertEquals(22, plan[6].targetDisplayId)
        assertEquals(LaunchMechanism.PENDING_INTENT_BAL, plan[6].mechanism)
    }

    @Test
    fun buildPlan_activityCaller_skipsNonActivityBalAndTrampolineSteps() {
        val request = LaunchPlanRequest(
            packageName = "com.android.chrome",
            primaryDisplay = dellDisplay,
            allExternalDisplays = listOf(dellDisplay, hpDisplayEligible),
            callerType = CallerContextType.ACTIVITY,
            hasBounds = true,
            allowedOnPrimaryForApp = false,
            allowedDisplayIdsForApp = setOf(hpDisplayEligible.displayId)
        )

        val plan = LaunchAttemptPlanner.buildPlan(request)

        assertEquals(3, plan.size)
        assertTrue(plan.none { it.mechanism == LaunchMechanism.PENDING_INTENT_BAL })
        assertTrue(plan.none { it.mechanism == LaunchMechanism.TRANSLUCENT_TRAMPOLINE })
        assertEquals(21, plan[0].targetDisplayId)
        assertTrue(plan[0].withBounds)
        assertEquals(21, plan[1].targetDisplayId)
        assertFalse(plan[1].withBounds)
        assertEquals(22, plan[2].targetDisplayId)
        assertTrue(plan[2].isAlternateDisplay)
    }

    @Test
    fun executePlan_pendingIntentBalSucceedsAfterDirectSecurityExceptions() {
        val request = LaunchPlanRequest(
            packageName = "com.whatsapp",
            primaryDisplay = dellDisplay,
            allExternalDisplays = listOf(dellDisplay),
            callerType = CallerContextType.APPLICATION,
            hasBounds = true,
            allowedOnPrimaryForApp = true,
            allowedDisplayIdsForApp = setOf(dellDisplay.displayId)
        )

        val visited = mutableListOf<String>()
        val result = LaunchPlanExecutor.executePlan(request) { spec ->
            visited.add("${spec.mechanism.label}:${spec.withBounds}")
            if (spec.mechanism == LaunchMechanism.PENDING_INTENT_BAL && !spec.withBounds) {
                StepOutcome.Launched
            } else {
                StepOutcome.SecurityBlocked("SecurityException", "BAL blocked for Service/Application")
            }
        }

        assertTrue(result is LaunchResult.Success)
        val success = result as LaunchResult.Success
        assertEquals(21, success.launchedDisplayId)
        assertEquals(LaunchMechanism.PENDING_INTENT_BAL, success.mechanismUsed)
        assertFalse(success.usedAlternateDisplay)
        assertEquals(
            listOf(
                "Direct:true",
                "Direct:false",
                "TrampolineActivity:false",
                "PendingIntent+BAL:true",
                "PendingIntent+BAL:false"
            ),
            visited
        )
    }

    @Test
    fun buildPlan_applicationCallerOrdering_putsTrampolineBeforePendingIntentBalWhenEnabled() {
        val enabledRequest = LaunchPlanRequest(
            packageName = "com.whatsapp",
            primaryDisplay = dellDisplay,
            allExternalDisplays = listOf(dellDisplay),
            callerType = CallerContextType.APPLICATION,
            hasBounds = true,
            allowedOnPrimaryForApp = true,
            allowedDisplayIdsForApp = setOf(dellDisplay.displayId),
            trampolineEnabled = true
        )
        val enabledPlan = LaunchAttemptPlanner.buildPlan(enabledRequest)
        assertEquals(
            listOf(
                LaunchMechanism.DIRECT_START_ACTIVITY to true,
                LaunchMechanism.DIRECT_START_ACTIVITY to false,
                LaunchMechanism.TRANSLUCENT_TRAMPOLINE to false,
                LaunchMechanism.PENDING_INTENT_BAL to true,
                LaunchMechanism.PENDING_INTENT_BAL to false
            ),
            enabledPlan.map { it.mechanism to it.withBounds }
        )

        val disabledPlan = LaunchAttemptPlanner.buildPlan(enabledRequest.copy(trampolineEnabled = false))
        assertEquals(
            listOf(
                LaunchMechanism.DIRECT_START_ACTIVITY to true,
                LaunchMechanism.DIRECT_START_ACTIVITY to false,
                LaunchMechanism.PENDING_INTENT_BAL to true,
                LaunchMechanism.PENDING_INTENT_BAL to false
            ),
            disabledPlan.map { it.mechanism to it.withBounds }
        )
    }

    @Test
    fun buildPlan_serviceCallerOrdering_putsPendingIntentBalBeforeTrampoline() {
        val request = LaunchPlanRequest(
            packageName = "com.whatsapp",
            primaryDisplay = dellDisplay,
            allExternalDisplays = listOf(dellDisplay),
            callerType = CallerContextType.SERVICE,
            hasBounds = true,
            allowedOnPrimaryForApp = true,
            allowedDisplayIdsForApp = setOf(dellDisplay.displayId),
            trampolineEnabled = true
        )
        val plan = LaunchAttemptPlanner.buildPlan(request)
        assertEquals(
            listOf(
                LaunchMechanism.DIRECT_START_ACTIVITY to true,
                LaunchMechanism.DIRECT_START_ACTIVITY to false,
                LaunchMechanism.PENDING_INTENT_BAL to true,
                LaunchMechanism.PENDING_INTENT_BAL to false,
                LaunchMechanism.TRANSLUCENT_TRAMPOLINE to false
            ),
            plan.map { it.mechanism to it.withBounds }
        )
    }

    @Test
    fun executePlan_intermediateFailedStep_continuesToTrampolineAndAlternateDisplay() {
        val request = LaunchPlanRequest(
            packageName = "com.whatsapp",
            primaryDisplay = dellDisplay,
            allExternalDisplays = listOf(dellDisplay, hpDisplayEligible),
            callerType = CallerContextType.SERVICE,
            hasBounds = true,
            allowedOnPrimaryForApp = false,
            allowedDisplayIdsForApp = setOf(hpDisplayEligible.displayId)
        )

        val visited = mutableListOf<LaunchAttemptSpec>()
        val resultToTrampoline = LaunchPlanExecutor.executePlan(request) { spec ->
            visited.add(spec)
            when (spec.mechanism) {
                LaunchMechanism.DIRECT_START_ACTIVITY -> StepOutcome.Failed("bounds failed")
                LaunchMechanism.PENDING_INTENT_BAL -> StepOutcome.Failed("pi send failed")
                LaunchMechanism.TRANSLUCENT_TRAMPOLINE -> StepOutcome.Launched
            }
        }
        assertTrue(resultToTrampoline is LaunchResult.Success)
        val trampolineSuccess = resultToTrampoline as LaunchResult.Success
        assertEquals(LaunchMechanism.TRANSLUCENT_TRAMPOLINE, trampolineSuccess.mechanismUsed)
        assertEquals(21, trampolineSuccess.launchedDisplayId)
        assertEquals(5, visited.size)

        val altVisited = mutableListOf<LaunchAttemptSpec>()
        val resultToAlternate = LaunchPlanExecutor.executePlan(request) { spec ->
            altVisited.add(spec)
            if (spec.isAlternateDisplay) {
                StepOutcome.Launched
            } else {
                StepOutcome.Failed("primary step failed")
            }
        }
        assertTrue(resultToAlternate is LaunchResult.Success)
        val altSuccess = resultToAlternate as LaunchResult.Success
        assertTrue(altSuccess.usedAlternateDisplay)
        assertEquals(22, altSuccess.launchedDisplayId)
        assertEquals(6, altVisited.size)
    }

    @Test
    fun executePlan_allStepsFailWithFailedOutcome_exhaustsPlanBeforeReturningError() {
        val request = LaunchPlanRequest(
            packageName = "com.whatsapp",
            primaryDisplay = dellDisplay,
            allExternalDisplays = listOf(dellDisplay, hpDisplayEligible),
            callerType = CallerContextType.SERVICE,
            hasBounds = true,
            allowedOnPrimaryForApp = false,
            allowedDisplayIdsForApp = setOf(hpDisplayEligible.displayId)
        )

        val visited = mutableListOf<LaunchAttemptSpec>()
        val result = LaunchPlanExecutor.executePlan(request) { spec ->
            visited.add(spec)
            StepOutcome.Failed("OEM transient error on step ${spec.stepIndex}")
        }

        assertEquals(7, visited.size)
        assertTrue(result is LaunchResult.Error)
        val err = result as LaunchResult.Error
        assertTrue(err.message.contains("OEM transient error"))
        assertTrue(err.diagnosticDetail?.contains("attempts=[") == true)
    }

    @Test
    fun executePlan_mixedFailedAndSecurityBlocked_preservesFailuresAndReturnsPermissionBlocked() {
        val request = LaunchPlanRequest(
            packageName = "com.whatsapp",
            primaryDisplay = dellDisplay,
            allExternalDisplays = listOf(dellDisplay),
            callerType = CallerContextType.SERVICE,
            hasBounds = true,
            allowedOnPrimaryForApp = false,
            allowedDisplayIdsForApp = emptySet()
        )

        val result = LaunchPlanExecutor.executePlan(request) { spec ->
            if (spec.withBounds) {
                StepOutcome.Failed("launchBounds unsupported")
            } else {
                StepOutcome.SecurityBlocked("SecurityException", "BAL denied on display 21")
            }
        }

        assertTrue(result is LaunchResult.PermissionBlocked)
        val blocked = result as LaunchResult.PermissionBlocked
        assertTrue(blocked.diagnosticDetail.contains("launchBounds unsupported"))
        assertTrue(blocked.diagnosticDetail.contains("BAL denied on display 21"))
    }

    @Test
    fun executePlan_trampolineActivitySucceedsAfterDirectAndBalBlocked() {
        val request = LaunchPlanRequest(
            packageName = "com.whatsapp",
            primaryDisplay = dellDisplay,
            allExternalDisplays = listOf(dellDisplay),
            callerType = CallerContextType.SERVICE,
            hasBounds = false,
            allowedOnPrimaryForApp = true,
            allowedDisplayIdsForApp = setOf(dellDisplay.displayId)
        )

        val visited = mutableListOf<LaunchMechanism>()
        val result = LaunchPlanExecutor.executePlan(request) { spec ->
            visited.add(spec.mechanism)
            if (spec.mechanism == LaunchMechanism.TRANSLUCENT_TRAMPOLINE) {
                StepOutcome.Launched
            } else {
                StepOutcome.SecurityBlocked("SecurityException", "Background start denied")
            }
        }

        assertTrue(result is LaunchResult.Success)
        val success = result as LaunchResult.Success
        assertEquals(LaunchMechanism.TRANSLUCENT_TRAMPOLINE, success.mechanismUsed)
        assertEquals(
            listOf(
                LaunchMechanism.DIRECT_START_ACTIVITY,
                LaunchMechanism.PENDING_INTENT_BAL,
                LaunchMechanism.TRANSLUCENT_TRAMPOLINE
            ),
            visited
        )
    }

    @Test
    fun executePlan_allBlocked_preservesVerbatimSecurityExceptionAndExposesAlternateAndPhoneFallback() {
        val hpNonEligible = hpDisplayEligible.copy(
            supportsNativeActivities = false,
            supportsThirdPartyLaunch = false
        )
        val request = LaunchPlanRequest(
            packageName = "com.android.chrome",
            primaryDisplay = dellDisplay,
            allExternalDisplays = listOf(dellDisplay, hpNonEligible),
            callerType = CallerContextType.SERVICE,
            hasBounds = true,
            allowedOnPrimaryForApp = false,
            allowedDisplayIdsForApp = emptySet()
        )

        val osError = "Permission Denial: starting Intent { cmp=com.android.chrome } with launchDisplayId=21"
        val result = LaunchPlanExecutor.executePlan(request) {
            StepOutcome.SecurityBlocked("SecurityException", osError)
        }

        assertTrue(result is LaunchResult.PermissionBlocked)
        val blocked = result as LaunchResult.PermissionBlocked
        assertTrue(blocked.message.contains("DELL SE2416H"))
        assertTrue(blocked.message.contains("ID 21"))
        assertTrue(blocked.message.contains(osError))
        assertTrue(blocked.diagnosticDetail.contains("pkg=com.android.chrome"))
        assertTrue(blocked.diagnosticDetail.contains("caller=Service"))
        assertTrue(blocked.diagnosticDetail.contains("allowedForApp=false"))
        assertTrue(blocked.diagnosticDetail.contains(osError))
        assertEquals("com.android.chrome", blocked.failedPackageName)
        assertTrue(blocked.canFallbackToPhoneDisplay)
        assertEquals(hpNonEligible, blocked.alternateDisplay)
    }

    @Test
    fun executePlan_alternateEligibleDisplaySucceedsWhenPrimaryDisplayIsBlocked() {
        val request = LaunchPlanRequest(
            packageName = "org.mozilla.firefox",
            primaryDisplay = dellDisplay,
            allExternalDisplays = listOf(dellDisplay, hpDisplayEligible),
            callerType = CallerContextType.ACTIVITY,
            hasBounds = true,
            allowedOnPrimaryForApp = false,
            allowedDisplayIdsForApp = setOf(hpDisplayEligible.displayId)
        )

        val result = LaunchPlanExecutor.executePlan(request) { spec ->
            if (spec.targetDisplayId == 22) {
                StepOutcome.Launched
            } else {
                StepOutcome.SecurityBlocked("SecurityException", "launchDisplayId=21 denied")
            }
        }

        assertTrue(result is LaunchResult.Success)
        val success = result as LaunchResult.Success
        assertEquals(22, success.launchedDisplayId)
        assertEquals("HP P242va", success.launchedDisplayName)
        assertTrue(success.usedAlternateDisplay)
        assertFalse(success.usedDefaultDisplayFallback)
    }

    @Test
    fun executePlan_notFoundAndInvalidTargetShortCircuitImmediately() {
        val request = LaunchPlanRequest(
            packageName = "com.missing.app",
            primaryDisplay = dellDisplay,
            allExternalDisplays = listOf(dellDisplay, hpDisplayEligible),
            callerType = CallerContextType.SERVICE,
            hasBounds = true,
            allowedOnPrimaryForApp = true,
            allowedDisplayIdsForApp = setOf(dellDisplay.displayId, hpDisplayEligible.displayId)
        )

        var attemptsNotFound = 0
        val notFoundResult = LaunchPlanExecutor.executePlan(request) {
            attemptsNotFound++
            StepOutcome.NotFound("No Activity found")
        }
        assertTrue(notFoundResult is LaunchResult.Error)
        assertEquals(1, attemptsNotFound)

        var attemptsInvalid = 0
        val invalidResult = LaunchPlanExecutor.executePlan(request) {
            attemptsInvalid++
            StepOutcome.InvalidTarget("Display 21 disconnected")
        }
        assertTrue(invalidResult is LaunchResult.Error)
        assertTrue((invalidResult as LaunchResult.Error).message.contains("ID 21"))
        assertEquals(1, attemptsInvalid)
    }

    @Test
    fun selectAlternateDisplay_returnsNullWhenOnlyPrimaryConnected() {
        val alt = LaunchAttemptPlanner.selectAlternateDisplay(
            primaryDisplayId = 21,
            allExternalDisplays = listOf(dellDisplay),
            allowedDisplayIdsForApp = setOf(21)
        )
        assertNull(alt)
    }

    @Test
    fun executePlan_permissionBlockedOn0x808bDisplay_populatesEquivalentBuiltInAndExplanation() {
        val dell0x808b = dellDisplay.copy(
            displayId = 22,
            displayFlags = 0x808b,
            isSecure = true
        )
        val request = LaunchPlanRequest(
            packageName = "com.oneplus.note",
            primaryDisplay = dell0x808b,
            allExternalDisplays = listOf(dell0x808b),
            callerType = CallerContextType.ACTIVITY,
            hasBounds = true,
            allowedOnPrimaryForApp = false,
            allowedDisplayIdsForApp = emptySet()
        )

        val result = LaunchPlanExecutor.executePlan(request) {
            StepOutcome.SecurityBlocked(
                "SecurityException",
                "Permission Denial: starting Intent with launchDisplayId=22"
            )
        }

        assertTrue(result is LaunchResult.PermissionBlocked)
        val blocked = result as LaunchResult.PermissionBlocked
        assertEquals(BuiltInAppKind.NOTES, blocked.equivalentBuiltInApp)
        assertEquals(dell0x808b, blocked.blockedDisplay)
        assertTrue(blocked.colorOsExplanation.contains("0x808b"))
        assertTrue(blocked.colorOsExplanation.contains("launchDisplayId=22"))
    }
}
