package com.oneplusdesk.app.display

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopKeyRouterTest {

    @Test
    fun startMenuOpen_routesCharsBackspaceEnterAndEscapeToStartMenuEvenWithWindowListener() {
        val windowActions = mutableListOf<DesktopKeyAction>()
        val listener = DesktopWindowKeyListener { action ->
            windowActions.add(action)
            true
        }

        assertEquals(
            KeyRouteDecision.AppendStartMenuSearch("n"),
            DesktopKeyRouter.route(
                DesktopKeyAction.TextChar("n"),
                KeyRouteOverlayMode.START_MENU,
                listener
            )
        )
        assertEquals(
            KeyRouteDecision.Ignored,
            DesktopKeyRouter.route(
                DesktopKeyAction.TextChar(""),
                KeyRouteOverlayMode.START_MENU,
                listener
            )
        )
        assertEquals(
            KeyRouteDecision.BackspaceStartMenuSearch,
            DesktopKeyRouter.route(
                DesktopKeyAction.Backspace,
                KeyRouteOverlayMode.START_MENU,
                listener
            )
        )
        assertEquals(
            KeyRouteDecision.LaunchFirstStartMenuMatch,
            DesktopKeyRouter.route(
                DesktopKeyAction.Enter,
                KeyRouteOverlayMode.START_MENU,
                listener
            )
        )
        assertEquals(
            KeyRouteDecision.CloseOverlays,
            DesktopKeyRouter.route(
                DesktopKeyAction.Escape,
                KeyRouteOverlayMode.START_MENU,
                listener
            )
        )
        assertTrue(windowActions.isEmpty())
    }

    @Test
    fun startMenuClosedWithConsumingWindowListener_delegatesAllKeysWithoutOpeningStartMenu() {
        val captured = mutableListOf<DesktopKeyAction>()
        val listener = DesktopWindowKeyListener { action ->
            captured.add(action)
            true
        }

        assertEquals(
            KeyRouteDecision.DelegatedToWindow,
            DesktopKeyRouter.route(DesktopKeyAction.TextChar("4"), KeyRouteOverlayMode.NONE, listener)
        )
        assertEquals(
            KeyRouteDecision.DelegatedToWindow,
            DesktopKeyRouter.route(DesktopKeyAction.Backspace, KeyRouteOverlayMode.NONE, listener)
        )
        assertEquals(
            KeyRouteDecision.DelegatedToWindow,
            DesktopKeyRouter.route(DesktopKeyAction.Enter, KeyRouteOverlayMode.NONE, listener)
        )
        assertEquals(
            KeyRouteDecision.DelegatedToWindow,
            DesktopKeyRouter.route(DesktopKeyAction.Escape, KeyRouteOverlayMode.NONE, listener)
        )
        assertEquals(4, captured.size)
    }

    @Test
    fun otherOverlayOpenAndListenerDoesNotConsumeEscape_fallsThroughToCloseOverlays() {
        val listener = DesktopWindowKeyListener { false }

        assertEquals(
            KeyRouteDecision.CloseOverlays,
            DesktopKeyRouter.route(DesktopKeyAction.Escape, KeyRouteOverlayMode.OTHER, listener)
        )
        assertEquals(
            KeyRouteDecision.Ignored,
            DesktopKeyRouter.route(DesktopKeyAction.Enter, KeyRouteOverlayMode.OTHER, listener)
        )
    }

    @Test
    fun idleDesktopWithNoWindowListener_opensStartMenuOnTextOnlyAndIgnoresEnterBackspaceEscape() {
        assertEquals(
            KeyRouteDecision.OpenStartMenuWithText("c"),
            DesktopKeyRouter.route(DesktopKeyAction.TextChar("c"), KeyRouteOverlayMode.NONE, null)
        )
        assertEquals(
            KeyRouteDecision.Ignored,
            DesktopKeyRouter.route(DesktopKeyAction.TextChar(""), KeyRouteOverlayMode.NONE, null)
        )
        assertEquals(
            KeyRouteDecision.Ignored,
            DesktopKeyRouter.route(DesktopKeyAction.Backspace, KeyRouteOverlayMode.NONE, null)
        )
        assertEquals(
            KeyRouteDecision.Ignored,
            DesktopKeyRouter.route(DesktopKeyAction.Enter, KeyRouteOverlayMode.NONE, null)
        )
        assertEquals(
            KeyRouteDecision.Ignored,
            DesktopKeyRouter.route(DesktopKeyAction.Escape, KeyRouteOverlayMode.NONE, null)
        )
    }

    @Test
    fun overlayFocusCoordinator_respectsTokensAndPointerCapturePrecedence() {
        val coordinator = OverlayFocusCoordinator()
        assertFalse(coordinator.isOverlayWindowFocusable)
        assertFalse(coordinator.hasFocusedTokens)

        // Blank tokens are ignored
        assertFalse(coordinator.setTokenFocused("   ", true))

        // Focus token makes overlay focusable when pointer capture is off
        assertTrue(coordinator.setTokenFocused("start_menu_search", true))
        assertTrue(coordinator.isOverlayWindowFocusable)
        assertTrue(coordinator.hasToken("start_menu_search"))

        // Pointer capture overrides window focusability without losing token state
        assertFalse(coordinator.setPointerCaptureActive(true))
        assertFalse(coordinator.isOverlayWindowFocusable)
        assertTrue(coordinator.hasFocusedTokens)

        // Releasing pointer capture restores focusability if token is still active
        assertTrue(coordinator.setPointerCaptureActive(false))
        assertTrue(coordinator.isOverlayWindowFocusable)

        // Multiple tokens require both to be released or clearAllTokens()
        assertTrue(coordinator.setTokenFocused("notes_editor", true))
        assertTrue(coordinator.setTokenFocused("start_menu_search", false))
        assertTrue(coordinator.isOverlayWindowFocusable)

        assertFalse(coordinator.clearAllTokens())
        assertFalse(coordinator.isOverlayWindowFocusable)
        assertFalse(coordinator.hasFocusedTokens)
    }
}
