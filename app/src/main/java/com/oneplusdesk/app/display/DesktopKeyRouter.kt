package com.oneplusdesk.app.display

sealed interface DesktopKeyAction {
    data class TextChar(val text: String) : DesktopKeyAction
    data object Backspace : DesktopKeyAction
    data object Enter : DesktopKeyAction
    data object Escape : DesktopKeyAction
}

fun interface DesktopWindowKeyListener {
    fun onKeyAction(action: DesktopKeyAction): Boolean
}

enum class KeyRouteOverlayMode {
    NONE,
    START_MENU,
    OTHER
}

sealed interface KeyRouteDecision {
    data class AppendStartMenuSearch(val text: String) : KeyRouteDecision
    data object BackspaceStartMenuSearch : KeyRouteDecision
    data object LaunchFirstStartMenuMatch : KeyRouteDecision
    data class OpenStartMenuWithText(val text: String) : KeyRouteDecision
    data object CloseOverlays : KeyRouteDecision
    data object DelegatedToWindow : KeyRouteDecision
    data object Ignored : KeyRouteDecision
}

object DesktopKeyRouter {

    fun route(
        action: DesktopKeyAction,
        overlayMode: KeyRouteOverlayMode,
        activeWindowKeyListener: DesktopWindowKeyListener?
    ): KeyRouteDecision {
        return when (overlayMode) {
            KeyRouteOverlayMode.START_MENU -> when (action) {
                is DesktopKeyAction.TextChar -> {
                    if (action.text.isNotEmpty()) {
                        KeyRouteDecision.AppendStartMenuSearch(action.text)
                    } else {
                        KeyRouteDecision.Ignored
                    }
                }
                DesktopKeyAction.Backspace -> KeyRouteDecision.BackspaceStartMenuSearch
                DesktopKeyAction.Enter -> KeyRouteDecision.LaunchFirstStartMenuMatch
                DesktopKeyAction.Escape -> KeyRouteDecision.CloseOverlays
            }

            KeyRouteOverlayMode.OTHER -> {
                if (activeWindowKeyListener?.onKeyAction(action) == true) {
                    KeyRouteDecision.DelegatedToWindow
                } else {
                    when (action) {
                        DesktopKeyAction.Escape -> KeyRouteDecision.CloseOverlays
                        is DesktopKeyAction.TextChar -> {
                            if (action.text.isNotEmpty()) {
                                KeyRouteDecision.OpenStartMenuWithText(action.text)
                            } else {
                                KeyRouteDecision.Ignored
                            }
                        }
                        DesktopKeyAction.Backspace,
                        DesktopKeyAction.Enter -> KeyRouteDecision.Ignored
                    }
                }
            }

            KeyRouteOverlayMode.NONE -> {
                if (activeWindowKeyListener?.onKeyAction(action) == true) {
                    KeyRouteDecision.DelegatedToWindow
                } else if (action is DesktopKeyAction.TextChar && action.text.isNotEmpty()) {
                    KeyRouteDecision.OpenStartMenuWithText(action.text)
                } else {
                    KeyRouteDecision.Ignored
                }
            }
        }
    }
}

class OverlayFocusCoordinator {
    private val activeFocusTokens = linkedSetOf<String>()

    var isPointerCaptureActive: Boolean = false
        private set

    val hasFocusedTokens: Boolean
        get() = activeFocusTokens.isNotEmpty()

    val isOverlayWindowFocusable: Boolean
        get() = activeFocusTokens.isNotEmpty() && !isPointerCaptureActive

    fun setTokenFocused(token: String, focused: Boolean): Boolean {
        if (token.isBlank()) return isOverlayWindowFocusable
        if (focused) {
            activeFocusTokens.add(token)
        } else {
            activeFocusTokens.remove(token)
        }
        return isOverlayWindowFocusable
    }

    fun clearAllTokens(): Boolean {
        activeFocusTokens.clear()
        return isOverlayWindowFocusable
    }

    fun setPointerCaptureActive(active: Boolean): Boolean {
        isPointerCaptureActive = active
        return isOverlayWindowFocusable
    }

    fun hasToken(token: String): Boolean = token in activeFocusTokens
}
