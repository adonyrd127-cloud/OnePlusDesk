package com.oneplusdesk.app.e2e

import com.oneplusdesk.app.display.DisplayRanking
import com.oneplusdesk.app.display.VirtualCursorEngine
import com.oneplusdesk.app.e2e.fixtures.TestDisplayFixtures
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Feature 3 (Multi-Monitor Promotion & Service/VM Lifecycle) — Phase A pure-JVM E2E tests.
 * Covers Tier 1 (E2E-F3-T1-01, E2E-F3-T1-02) and Tier 2 (E2E-F3-T2-01).
 */
class MultiMonitorLifecycleE2ETest {

    /**
     * Test ID: E2E-F3-T1-01
     * Requirement: PROJECT.md F3 (DisplayRanking)
     */
    @Test
    fun e2e_f3_t1_01_displayRanking_promotesRemainingMonitorWhenPreferredDisconnects() {
        val dell = TestDisplayFixtures.dellSe2416h0x808b(displayId = 21)
        val hpNative = TestDisplayFixtures.nativeOnlyMonitor(displayId = 22, name = "HP P242va")

        assertEquals(
            hpNative,
            DisplayRanking.selectPreferredExternalDisplay(listOf(dell, hpNative))
        )

        // HP disconnects -> remaining DELL is promoted as preferred display
        assertEquals(
            dell,
            DisplayRanking.selectPreferredExternalDisplay(listOf(dell))
        )
    }

    /**
     * Test ID: E2E-F3-T1-02
     * Requirement: PROJECT.md F3 (VirtualCursorEngine)
     */
    @Test
    fun e2e_f3_t1_02_virtualCursorEngine_promotesRemainingDisplayCenteredOnUnregister() {
        runBlocking {
            val engine = VirtualCursorEngine()
            engine.registerTarget(displayId = 21, widthPx = 1920, heightPx = 1080)
            engine.registerTarget(displayId = 22, widthPx = 1280, heightPx = 720)
            engine.setVisible(true)

            assertEquals(21, engine.cursorState.first().activeDisplayId)

            val cancelCmd = engine.unregisterTarget(21)
            assertNull(cancelCmd)

            val state = engine.cursorState.first()
            assertEquals(22, state.activeDisplayId)
            assertEquals(640f, state.x, 0.01f)
            assertEquals(360f, state.y, 0.01f)
            assertFalse(state.isPrimaryPressed)
        }
    }

    /**
     * Test ID: E2E-F3-T2-01
     * Requirement: PROJECT.md F3
     */
    @Test
    fun e2e_f3_t2_01_emptyDisplayListAndUnknownOrLastUnregister_handlesGracefully() {
        assertNull(DisplayRanking.selectPreferredExternalDisplay(emptyList()))

        val engine = VirtualCursorEngine()
        assertNull(engine.unregisterTarget(999))
        assertEquals(-1, engine.cursorState.value.activeDisplayId)

        engine.registerTarget(displayId = 21, widthPx = 1920, heightPx = 1080)
        engine.setVisible(true)
        assertNull(engine.unregisterTarget(999))
        assertEquals(21, engine.cursorState.value.activeDisplayId)

        engine.unregisterTarget(21)
        val resetState = engine.cursorState.value
        assertEquals(-1, resetState.activeDisplayId)
        assertFalse(resetState.visible)
        assertFalse(resetState.isPrimaryPressed)
    }
}
