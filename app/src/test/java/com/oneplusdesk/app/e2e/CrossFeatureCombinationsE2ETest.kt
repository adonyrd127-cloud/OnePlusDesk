package com.oneplusdesk.app.e2e

import com.oneplusdesk.app.display.CallerContextType
import com.oneplusdesk.app.display.CapturedMouseAction
import com.oneplusdesk.app.display.CapturedMouseInterpreter
import com.oneplusdesk.app.display.CapturedPointerEvent
import com.oneplusdesk.app.display.CapturedPointerSample
import com.oneplusdesk.app.display.DisplayRanking
import com.oneplusdesk.app.display.LaunchMechanism
import com.oneplusdesk.app.display.LaunchPlanExecutor
import com.oneplusdesk.app.display.LaunchResult
import com.oneplusdesk.app.display.StepOutcome
import com.oneplusdesk.app.display.VirtualCursorEngine
import com.oneplusdesk.app.e2e.fixtures.TestDisplayFixtures
import com.oneplusdesk.app.e2e.fixtures.TestLaunchFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tier 3 Cross-Feature Combinations — Phase A pure-JVM E2E tests.
 * Covers E2E-T3-01 (F1, F2, F3) and E2E-T3-02 (F3, F4).
 */
class CrossFeatureCombinationsE2ETest {

    /**
     * Test ID: E2E-T3-01
     * Features: F1, F2, F3
     * Requirement: ORIGINAL_REQUEST.md:7,12; PROJECT.md F1-F3
     */
    @Test
    fun e2e_t3_01_f1F2F3_dualMonitorBlockedDellAndEligibleHp_ranksAndFallsBackToAlternateDisplay() {
        val dellBlocked = TestDisplayFixtures.dellSe2416h0x808b(displayId = 22)
        val hpEligible = TestDisplayFixtures.hpP242vaEligible(displayId = 23)

        // F1 + F3: Ranking prefers 3rd-party-eligible HP P242va over 0x808b-blocked DELL SE2416H
        val ranked = DisplayRanking.rankExternalDisplays(listOf(dellBlocked, hpEligible))
        assertEquals(listOf(hpEligible, dellBlocked), ranked)
        assertEquals(hpEligible, DisplayRanking.selectPreferredExternalDisplay(listOf(dellBlocked, hpEligible)))

        // F2 + F3: Even when DELL (ID 22) is supplied as primaryDisplay, LaunchPlanExecutor
        // falls back from blocked DELL to eligible alternate HP (ID 23)
        val request = TestLaunchFixtures.launchPlanRequest(
            packageName = TestLaunchFixtures.PKG_CHROME,
            primaryDisplay = dellBlocked,
            allExternalDisplays = listOf(dellBlocked, hpEligible),
            callerType = CallerContextType.SERVICE,
            hasBounds = true,
            allowedOnPrimaryForApp = false,
            allowedDisplayIdsForApp = setOf(hpEligible.displayId)
        )

        val visitedDisplayIds = mutableListOf<Int>()
        val result = LaunchPlanExecutor.executePlan(request) { spec ->
            visitedDisplayIds.add(spec.targetDisplayId)
            if (spec.targetDisplayId == hpEligible.displayId) {
                StepOutcome.Launched
            } else {
                StepOutcome.SecurityBlocked(
                    "SecurityException",
                    "Permission Denial: launchDisplayId=${spec.targetDisplayId} blocked"
                )
            }
        }

        assertTrue(visitedDisplayIds.all { it == dellBlocked.displayId || it == hpEligible.displayId })
        assertTrue(visitedDisplayIds.contains(dellBlocked.displayId))
        assertEquals(hpEligible.displayId, visitedDisplayIds.last())
        assertEquals(
            LaunchResult.Success(
                launchedDisplayId = hpEligible.displayId,
                launchedDisplayName = hpEligible.name,
                usedAlternateDisplay = true,
                usedDefaultDisplayFallback = false,
                mechanismUsed = LaunchMechanism.DIRECT_START_ACTIVITY
            ),
            result
        )
    }

    /**
     * Test ID: E2E-T3-02
     * Features: F3, F4
     * Requirement: PROJECT.md F3-F4
     */
    @Test
    fun e2e_t3_02_f3F4_hotUnplugActiveMonitorMidDrag_emitsCancelClearsPressAndPromotesRemaining() {
        val interpreter = CapturedMouseInterpreter(sensitivity = 1.0f)
        val engine = VirtualCursorEngine()
        engine.registerTarget(displayId = 21, widthPx = 1920, heightPx = 1080)
        engine.registerTarget(displayId = 22, widthPx = 1280, heightPx = 720)
        engine.setVisible(true)

        val pressActions = interpreter.process(
            CapturedPointerEvent(
                actionMasked = CapturedMouseInterpreter.ACTION_BUTTON_PRESS,
                source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                actionButton = CapturedMouseInterpreter.BUTTON_PRIMARY,
                buttonState = CapturedMouseInterpreter.BUTTON_PRIMARY,
                samples = listOf(CapturedPointerSample())
            )
        )
        val dragActions = interpreter.process(
            CapturedPointerEvent(
                actionMasked = CapturedMouseInterpreter.ACTION_MOVE,
                source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                samples = listOf(CapturedPointerSample(relativeX = 120f, relativeY = 40f))
            )
        )

        val commands = mutableListOf<VirtualCursorEngine.CursorDispatchCommand>()
        for (action in pressActions + dragActions) {
            when (action) {
                CapturedMouseAction.PrimaryDown -> engine.primaryDown()?.let(commands::add)
                is CapturedMouseAction.Move -> engine.moveBy(action.dx, action.dy)?.let(commands::add)
                CapturedMouseAction.PrimaryUp,
                CapturedMouseAction.SecondaryClick,
                is CapturedMouseAction.ScrollVertical -> Unit
            }
        }

        assertEquals(
            listOf(
                VirtualCursorEngine.CursorDispatchCommand.DispatchPrimaryDown(21, 960f, 540f),
                VirtualCursorEngine.CursorDispatchCommand.DispatchMove(21, 1080f, 580f)
            ),
            commands
        )
        assertTrue(engine.cursorState.value.isPrimaryPressed)
        assertEquals(21, engine.cursorState.value.activeDisplayId)

        // Hot-unplug display 21 mid-drag
        val cancelCmd = engine.unregisterTarget(21)
        assertEquals(
            VirtualCursorEngine.CursorDispatchCommand.DispatchCancel(21, 1080f, 580f),
            cancelCmd
        )

        val postUnplugState = engine.cursorState.value
        assertEquals(22, postUnplugState.activeDisplayId)
        assertEquals(640f, postUnplugState.x, 0.01f)
        assertEquals(360f, postUnplugState.y, 0.01f)
        assertFalse(postUnplugState.isPrimaryPressed)
        assertTrue(postUnplugState.visible)

        // Clean interpreter reset emits PrimaryUp without throwing
        assertEquals(listOf(CapturedMouseAction.PrimaryUp), interpreter.reset())
        assertFalse(interpreter.isPrimaryButtonDown)
    }
}
