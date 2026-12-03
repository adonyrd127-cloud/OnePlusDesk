package com.oneplusdesk.app.display

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VirtualCursorEngineTest {

    @Test
    fun registerTarget_initializesActiveDisplayAtCenter() {
        val engine = VirtualCursorEngine()
        engine.registerTarget(displayId = 1, widthPx = 1920, heightPx = 1080)

        val state = engine.cursorState.value
        assertEquals(1, state.activeDisplayId)
        assertEquals(960f, state.x, 0.01f)
        assertEquals(540f, state.y, 0.01f)
        assertFalse(state.visible)
    }

    @Test
    fun setVisible_withoutTargets_staysHiddenAndPrimaryDownReturnsNull() {
        val engine = VirtualCursorEngine()
        assertNull(engine.setVisible(true))
        assertFalse(engine.cursorState.value.visible)
        assertEquals(-1, engine.cursorState.value.activeDisplayId)

        assertNull(engine.primaryDown())
        assertFalse(engine.cursorState.value.isPrimaryPressed)
    }

    @Test
    fun moveBy_crossesBetweenMonitorsForwardAndBackward() {
        val engine = VirtualCursorEngine()
        engine.registerTarget(displayId = 1, widthPx = 1920, heightPx = 1080)
        engine.registerTarget(displayId = 2, widthPx = 1920, heightPx = 1080)
        engine.setVisible(true)

        // Move past right edge of monitor 1 (starts at x=960 -> +980 = 1940 -> overflow 20 onto display 2)
        assertNull(engine.moveBy(980f, 0f))
        var state = engine.cursorState.value
        assertEquals(2, state.activeDisplayId)
        assertEquals(20f, state.x, 0.01f)
        assertTrue(state.visible)

        // Move past left edge of monitor 2 (20 - 30 = -10 -> underflow 10 back onto display 1)
        assertNull(engine.moveBy(-30f, 0f))
        state = engine.cursorState.value
        assertEquals(1, state.activeDisplayId)
        assertEquals(1909f, state.x, 0.01f)
    }

    @Test
    fun moveBy_respectsSwapMonitorsOrder() {
        val engine = VirtualCursorEngine()
        engine.registerTarget(displayId = 10, widthPx = 1920, heightPx = 1080)
        engine.registerTarget(displayId = 20, widthPx = 1920, heightPx = 1080)
        engine.toggleSwapMonitors()

        assertEquals(listOf(20, 10), engine.orderedDisplayIds())

        // Active display is still 10 (now at index 1 in swapped order), so moving left crosses onto 20
        engine.moveBy(-1000f, 0f)
        assertEquals(20, engine.cursorState.value.activeDisplayId)
    }

    @Test
    fun moveBy_whilePrimaryPressed_clampsWithinActiveDisplayInsteadOfOrphaningDown() {
        val engine = VirtualCursorEngine()
        engine.registerTarget(displayId = 1, widthPx = 1920, heightPx = 1080)
        engine.registerTarget(displayId = 2, widthPx = 1920, heightPx = 1080)

        val downCmd = engine.primaryDown()
        assertEquals(
            VirtualCursorEngine.CursorDispatchCommand.DispatchPrimaryDown(1, 960f, 540f),
            downCmd
        )

        // Drag far past right edge of monitor 1: must stay on display 1 and clamp at 1919f
        val moveCmd = engine.moveBy(1500f, 10f)
        assertEquals(
            VirtualCursorEngine.CursorDispatchCommand.DispatchMove(1, 1919f, 550f),
            moveCmd
        )
        assertEquals(1, engine.cursorState.value.activeDisplayId)
        assertTrue(engine.cursorState.value.isPrimaryPressed)

        val upCmd = engine.primaryUp()
        assertEquals(
            VirtualCursorEngine.CursorDispatchCommand.DispatchPrimaryUp(1, 1919f, 550f),
            upCmd
        )
        assertFalse(engine.cursorState.value.isPrimaryPressed)

        // Once released, moving right crosses cleanly onto display 2
        engine.moveBy(25f, 0f)
        assertEquals(2, engine.cursorState.value.activeDisplayId)
    }

    @Test
    fun primaryDownAndUp_areIdempotent() {
        val engine = VirtualCursorEngine()
        engine.registerTarget(displayId = 1, widthPx = 1280, heightPx = 720)

        val firstDown = engine.primaryDown()
        assertTrue(firstDown is VirtualCursorEngine.CursorDispatchCommand.DispatchPrimaryDown)
        assertNull(engine.primaryDown())

        val firstUp = engine.primaryUp()
        assertTrue(firstUp is VirtualCursorEngine.CursorDispatchCommand.DispatchPrimaryUp)
        assertNull(engine.primaryUp())
    }

    @Test
    fun unregisterActiveTarget_whilePrimaryPressed_emitsCancelAndClearsPressedState() {
        val engine = VirtualCursorEngine()
        engine.registerTarget(displayId = 1, widthPx = 1920, heightPx = 1080)
        engine.registerTarget(displayId = 2, widthPx = 1920, heightPx = 1080)
        engine.primaryDown()

        val cancelCmd = engine.unregisterTarget(1)
        assertEquals(
            VirtualCursorEngine.CursorDispatchCommand.DispatchCancel(1, 960f, 540f),
            cancelCmd
        )
        assertEquals(2, engine.cursorState.value.activeDisplayId)
        assertFalse(engine.cursorState.value.isPrimaryPressed)
    }

    @Test
    fun setVisibleFalse_whilePrimaryPressed_emitsCancelAndResetsPressed() {
        val engine = VirtualCursorEngine()
        engine.registerTarget(displayId = 1, widthPx = 1920, heightPx = 1080)
        engine.primaryDown()

        val cancelCmd = engine.setVisible(false)
        assertEquals(
            VirtualCursorEngine.CursorDispatchCommand.DispatchCancel(1, 960f, 540f),
            cancelCmd
        )
        assertFalse(engine.cursorState.value.visible)
        assertFalse(engine.cursorState.value.isPrimaryPressed)
    }
}
