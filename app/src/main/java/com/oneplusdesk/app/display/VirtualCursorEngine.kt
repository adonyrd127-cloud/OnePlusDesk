package com.oneplusdesk.app.display

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CursorTargetGeometry(
    val displayId: Int,
    val widthPx: Int,
    val heightPx: Int
)

/**
 * Pure-Kotlin state & geometry engine for the multi-monitor virtual cursor.
 * Handles monitor registration, display ordering/swapping, multi-monitor crossing,
 * drag boundary clamping, and idempotent primary button state transitions.
 */
class VirtualCursorEngine {

    sealed interface CursorDispatchCommand {
        data class DispatchPrimaryDown(val displayId: Int, val x: Float, val y: Float) : CursorDispatchCommand
        data class DispatchMove(val displayId: Int, val x: Float, val y: Float) : CursorDispatchCommand
        data class DispatchPrimaryUp(val displayId: Int, val x: Float, val y: Float) : CursorDispatchCommand
        data class DispatchCancel(val displayId: Int, val x: Float, val y: Float) : CursorDispatchCommand
    }

    private val targets = linkedMapOf<Int, CursorTargetGeometry>()

    private val _cursorState = MutableStateFlow(VirtualCursorState())
    val cursorState: StateFlow<VirtualCursorState> = _cursorState.asStateFlow()

    fun orderedDisplayIds(): List<Int> = orderedTargets().map { it.displayId }

    fun activeTargetGeometry(): CursorTargetGeometry? = targets[_cursorState.value.activeDisplayId]

    fun registerTarget(displayId: Int, widthPx: Int, heightPx: Int) {
        val coercedWidth = widthPx.coerceAtLeast(MIN_WIDTH_PX)
        val coercedHeight = heightPx.coerceAtLeast(MIN_HEIGHT_PX)
        val geometry = CursorTargetGeometry(
            displayId = displayId,
            widthPx = coercedWidth,
            heightPx = coercedHeight
        )
        targets[displayId] = geometry

        val current = _cursorState.value
        if (current.activeDisplayId == -1 || current.activeDisplayId !in targets) {
            _cursorState.value = current.copy(
                activeDisplayId = displayId,
                x = coercedWidth * 0.5f,
                y = coercedHeight * 0.5f
            )
        } else if (current.activeDisplayId == displayId) {
            _cursorState.value = current.copy(
                x = current.x.coerceIn(0f, (coercedWidth - 1).toFloat()),
                y = current.y.coerceIn(0f, (coercedHeight - 1).toFloat())
            )
        }
    }

    fun unregisterTarget(displayId: Int): CursorDispatchCommand? {
        val current = _cursorState.value
        val removed = targets.remove(displayId)
        if (current.activeDisplayId != displayId) {
            return null
        }

        val cancelCommand = if (current.isPrimaryPressed && removed != null) {
            CursorDispatchCommand.DispatchCancel(displayId, current.x, current.y)
        } else {
            null
        }

        val next = orderedTargets().firstOrNull()
        if (next != null) {
            _cursorState.value = current.copy(
                activeDisplayId = next.displayId,
                x = next.widthPx * 0.5f,
                y = next.heightPx * 0.5f,
                isPrimaryPressed = false
            )
        } else {
            _cursorState.value = VirtualCursorState(swapMonitors = current.swapMonitors)
        }
        return cancelCommand
    }

    fun setVisible(visible: Boolean): CursorDispatchCommand? {
        val list = orderedTargets()
        val current = _cursorState.value
        val activeId = if (current.activeDisplayId in targets) {
            current.activeDisplayId
        } else {
            list.firstOrNull()?.displayId ?: -1
        }
        val target = targets[activeId]
        val resolvedVisible = visible && activeId != -1

        val cancelCommand = if (!resolvedVisible && current.isPrimaryPressed && current.activeDisplayId in targets) {
            CursorDispatchCommand.DispatchCancel(current.activeDisplayId, current.x, current.y)
        } else {
            null
        }

        _cursorState.value = current.copy(
            activeDisplayId = activeId,
            x = if (target != null) current.x.coerceIn(0f, (target.widthPx - 1).toFloat()) else current.x,
            y = if (target != null) current.y.coerceIn(0f, (target.heightPx - 1).toFloat()) else current.y,
            visible = resolvedVisible,
            isPrimaryPressed = if (resolvedVisible) current.isPrimaryPressed else false
        )
        return cancelCommand
    }

    fun toggleSwapMonitors() {
        _cursorState.value = _cursorState.value.copy(
            swapMonitors = !_cursorState.value.swapMonitors
        )
    }

    fun moveBy(dx: Float, dy: Float): CursorDispatchCommand? {
        if (!dx.isFinite() || !dy.isFinite()) return null
        val list = orderedTargets()
        if (list.isEmpty()) return null

        val current = _cursorState.value
        var index = list.indexOfFirst { it.displayId == current.activeDisplayId }
        if (index == -1) index = 0

        var target = list[index]
        var nextX = current.x + dx
        var nextY = (current.y + dy).coerceIn(0f, (target.heightPx - 1).toFloat())

        if (current.isPrimaryPressed) {
            // Keep active drags clamped inside the monitor where ACTION_DOWN started so we
            // never leave an orphaned ACTION_DOWN on Monitor 1 while dispatching ACTION_MOVE
            // to Monitor 2.
            nextX = nextX.coerceIn(0f, (target.widthPx - 1).toFloat())
        } else {
            // Seamless cursor crossing across multiple external monitors when button is released
            if (nextX >= target.widthPx && index < list.lastIndex) {
                val overflow = nextX - target.widthPx
                index += 1
                target = list[index]
                nextX = overflow.coerceIn(1f, (target.widthPx - 1).toFloat())
                nextY = nextY.coerceIn(0f, (target.heightPx - 1).toFloat())
            } else if (nextX < 0f && index > 0) {
                val underflow = -nextX
                index -= 1
                target = list[index]
                nextX = (target.widthPx - 1f - underflow).coerceIn(0f, (target.widthPx - 2).toFloat())
                nextY = nextY.coerceIn(0f, (target.heightPx - 1).toFloat())
            } else {
                nextX = nextX.coerceIn(0f, (target.widthPx - 1).toFloat())
            }
        }

        _cursorState.value = current.copy(
            activeDisplayId = target.displayId,
            x = nextX,
            y = nextY,
            visible = true
        )

        return if (current.isPrimaryPressed) {
            CursorDispatchCommand.DispatchMove(target.displayId, nextX, nextY)
        } else {
            null
        }
    }

    fun primaryDown(): CursorDispatchCommand? {
        val current = _cursorState.value
        if (current.isPrimaryPressed) return null

        if (current.activeDisplayId == -1 || current.activeDisplayId !in targets) {
            setVisible(true)
        }
        val state = _cursorState.value
        if (state.activeDisplayId == -1 || state.activeDisplayId !in targets) {
            return null
        }

        _cursorState.value = state.copy(visible = true, isPrimaryPressed = true)
        return CursorDispatchCommand.DispatchPrimaryDown(state.activeDisplayId, state.x, state.y)
    }

    fun primaryUp(): CursorDispatchCommand? {
        val current = _cursorState.value
        if (!current.isPrimaryPressed) return null

        _cursorState.value = current.copy(isPrimaryPressed = false)
        if (current.activeDisplayId == -1 || current.activeDisplayId !in targets) {
            return null
        }
        return CursorDispatchCommand.DispatchPrimaryUp(current.activeDisplayId, current.x, current.y)
    }

    private fun orderedTargets(): List<CursorTargetGeometry> {
        val base = targets.values.toList()
        return if (_cursorState.value.swapMonitors) base.reversed() else base
    }

    companion object {
        private const val MIN_WIDTH_PX = 320
        private const val MIN_HEIGHT_PX = 240
    }
}
