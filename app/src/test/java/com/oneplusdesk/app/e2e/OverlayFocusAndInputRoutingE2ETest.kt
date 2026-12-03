package com.oneplusdesk.app.e2e

import com.oneplusdesk.app.display.CapturedMouseAction
import com.oneplusdesk.app.display.CapturedMouseInterpreter
import com.oneplusdesk.app.display.CapturedPointerEvent
import com.oneplusdesk.app.display.CapturedPointerSample
import com.oneplusdesk.app.display.CursorTargetGeometry
import com.oneplusdesk.app.display.VirtualCursorEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Feature 4 (Dynamic Overlay Focus & Keyboard/IME Routing) — Phase A pure-JVM E2E tests.
 * Covers Tier 1 (E2E-F4-T1-01, E2E-F4-T1-02) and Tier 2 (E2E-F4-T2-01, E2E-F4-T2-02).
 */
class OverlayFocusAndInputRoutingE2ETest {

    /**
     * Test ID: E2E-F4-T1-01
     * Requirement: PROJECT.md F4 (CapturedMouseInterpreter -> VirtualCursorEngine)
     */
    @Test
    fun e2e_f4_t1_01_capturedMouseInterpreter_decodesMovePrimarySecondaryAndScrollSequence() {
        val interpreter = CapturedMouseInterpreter(sensitivity = 2.0f)
        val engine = VirtualCursorEngine()
        engine.registerTarget(displayId = 22, widthPx = 1920, heightPx = 1080)
        engine.setVisible(true)

        val events = listOf(
            CapturedPointerEvent(
                actionMasked = CapturedMouseInterpreter.ACTION_MOVE,
                source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                samples = listOf(CapturedPointerSample(relativeX = 4f, relativeY = -3f))
            ),
            CapturedPointerEvent(
                actionMasked = CapturedMouseInterpreter.ACTION_BUTTON_PRESS,
                source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                actionButton = CapturedMouseInterpreter.BUTTON_PRIMARY,
                buttonState = CapturedMouseInterpreter.BUTTON_PRIMARY,
                samples = listOf(CapturedPointerSample())
            ),
            CapturedPointerEvent(
                actionMasked = CapturedMouseInterpreter.ACTION_BUTTON_RELEASE,
                source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                actionButton = CapturedMouseInterpreter.BUTTON_PRIMARY,
                buttonState = 0,
                samples = listOf(CapturedPointerSample())
            ),
            CapturedPointerEvent(
                actionMasked = CapturedMouseInterpreter.ACTION_BUTTON_PRESS,
                source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                actionButton = CapturedMouseInterpreter.BUTTON_SECONDARY,
                buttonState = CapturedMouseInterpreter.BUTTON_SECONDARY,
                samples = listOf(CapturedPointerSample())
            ),
            CapturedPointerEvent(
                actionMasked = CapturedMouseInterpreter.ACTION_SCROLL,
                source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                samples = listOf(CapturedPointerSample(vScroll = -2.5f))
            )
        )

        val emittedActions = events.flatMap { interpreter.process(it) }
        assertEquals(
            listOf(
                CapturedMouseAction.Move(8f, -6f),
                CapturedMouseAction.PrimaryDown,
                CapturedMouseAction.PrimaryUp,
                CapturedMouseAction.SecondaryClick,
                CapturedMouseAction.ScrollVertical(-2.5f)
            ),
            emittedActions
        )

        val dispatchedCommands = mutableListOf<VirtualCursorEngine.CursorDispatchCommand>()
        for (action in emittedActions) {
            when (action) {
                is CapturedMouseAction.Move -> engine.moveBy(action.dx, action.dy)?.let(dispatchedCommands::add)
                CapturedMouseAction.PrimaryDown -> engine.primaryDown()?.let(dispatchedCommands::add)
                CapturedMouseAction.PrimaryUp -> engine.primaryUp()?.let(dispatchedCommands::add)
                CapturedMouseAction.SecondaryClick,
                is CapturedMouseAction.ScrollVertical -> Unit
            }
        }
        assertEquals(
            listOf(
                VirtualCursorEngine.CursorDispatchCommand.DispatchPrimaryDown(22, 968f, 534f),
                VirtualCursorEngine.CursorDispatchCommand.DispatchPrimaryUp(22, 968f, 534f)
            ),
            dispatchedCommands
        )
    }

    /**
     * Test ID: E2E-F4-T1-02
     * Requirement: PROJECT.md F4 (VirtualCursorEngine)
     */
    @Test
    fun e2e_f4_t1_02_virtualCursorEngine_crossesMonitorsReleasedAndClampsDuringDrag() {
        runBlocking {
            val engine = VirtualCursorEngine()
            engine.registerTarget(displayId = 21, widthPx = 1920, heightPx = 1080)
            engine.registerTarget(displayId = 22, widthPx = 1920, heightPx = 1080)
            engine.setVisible(true)

            // Start at display 21 center (960, 540); move right by +1000 -> overflow 40 onto display 22
            assertNull(engine.moveBy(1000f, 0f))
            val crossedState = engine.cursorState.first()
            assertEquals(22, crossedState.activeDisplayId)
            assertEquals(40f, crossedState.x, 0.01f)

            val downCmd = engine.primaryDown()
            assertEquals(
                VirtualCursorEngine.CursorDispatchCommand.DispatchPrimaryDown(22, 40f, 540f),
                downCmd
            )

            // Dragging past left edge of display 22 must stay clamped on display 22
            val moveCmd = engine.moveBy(-100f, 20f)
            assertEquals(
                VirtualCursorEngine.CursorDispatchCommand.DispatchMove(22, 0f, 560f),
                moveCmd
            )
            val dragState = engine.cursorState.first()
            assertEquals(22, dragState.activeDisplayId)
            assertTrue(dragState.isPrimaryPressed)
        }
    }

    /**
     * Test ID: E2E-F4-T2-01
     * Requirement: PROJECT.md F4 (CapturedMouseInterpreter)
     */
    @Test
    fun e2e_f4_t2_01_capturedMouseInterpreter_ignoresNonFiniteAndTertiaryAndResetsIdempotently() {
        val interpreter = CapturedMouseInterpreter()

        val nonFiniteActions = interpreter.process(
            CapturedPointerEvent(
                actionMasked = CapturedMouseInterpreter.ACTION_MOVE,
                source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                samples = listOf(
                    CapturedPointerSample(relativeX = Float.NaN, relativeY = Float.POSITIVE_INFINITY)
                )
            )
        )
        assertTrue(nonFiniteActions.isEmpty())

        val tertiaryPress = interpreter.process(
            CapturedPointerEvent(
                actionMasked = CapturedMouseInterpreter.ACTION_BUTTON_PRESS,
                source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                actionButton = CapturedMouseInterpreter.BUTTON_TERTIARY,
                buttonState = CapturedMouseInterpreter.BUTTON_TERTIARY,
                samples = listOf(CapturedPointerSample())
            )
        )
        assertTrue(tertiaryPress.isEmpty())
        assertFalse(interpreter.isPrimaryButtonDown)

        interpreter.process(
            CapturedPointerEvent(
                actionMasked = CapturedMouseInterpreter.ACTION_BUTTON_PRESS,
                source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                actionButton = CapturedMouseInterpreter.BUTTON_PRIMARY,
                buttonState = CapturedMouseInterpreter.BUTTON_PRIMARY,
                samples = listOf(CapturedPointerSample())
            )
        )
        assertTrue(interpreter.isPrimaryButtonDown)

        assertEquals(listOf(CapturedMouseAction.PrimaryUp), interpreter.reset())
        assertFalse(interpreter.isPrimaryButtonDown)
        assertTrue(interpreter.reset().isEmpty())
    }

    /**
     * Test ID: E2E-F4-T2-02
     * Requirement: PROJECT.md F4 (VirtualCursorEngine)
     */
    @Test
    fun e2e_f4_t2_02_virtualCursorEngine_coercesMinGeometryIgnoresNaNAndStaysHiddenWithoutTargets() {
        val engine = VirtualCursorEngine()

        assertNull(engine.setVisible(true))
        assertFalse(engine.cursorState.value.visible)
        assertEquals(-1, engine.cursorState.value.activeDisplayId)

        engine.registerTarget(displayId = 1, widthPx = 0, heightPx = -50)
        assertEquals(CursorTargetGeometry(displayId = 1, widthPx = 320, heightPx = 240), engine.activeTargetGeometry())
        assertEquals(160f, engine.cursorState.value.x, 0.01f)
        assertEquals(120f, engine.cursorState.value.y, 0.01f)

        assertNull(engine.moveBy(Float.NaN, 10f))
        assertNull(engine.moveBy(10f, Float.POSITIVE_INFINITY))
        assertEquals(160f, engine.cursorState.value.x, 0.01f)
        assertEquals(120f, engine.cursorState.value.y, 0.01f)
    }
}
