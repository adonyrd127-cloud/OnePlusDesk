package com.oneplusdesk.app.display

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import kotlinx.coroutines.flow.StateFlow
import java.lang.ref.WeakReference

data class VirtualCursorState(
    val activeDisplayId: Int = -1,
    val x: Float = 200f,
    val y: Float = 200f,
    val visible: Boolean = false,
    val isPrimaryPressed: Boolean = false,
    val swapMonitors: Boolean = false
)

/**
 * Bridges captured physical USB/Bluetooth mouse events (via official View.requestPointerCapture)
 * and phone touchpad gestures into a live 60 FPS virtual cursor across all active external monitors,
 * dispatching standard MotionEvents directly to our own ComposeView hierarchy (100% public SDK, Nivel 1).
 */
object ExternalCursorController {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val lock = Any()
    private val engine = VirtualCursorEngine()
    private val targetViews = linkedMapOf<Int, WeakReference<View>>()

    val cursorState: StateFlow<VirtualCursorState> = engine.cursorState

    private var downTimeMillis: Long = 0L

    fun registerTarget(displayId: Int, widthPx: Int, heightPx: Int, view: View) {
        synchronized(lock) {
            targetViews[displayId] = WeakReference(view)
            engine.registerTarget(displayId = displayId, widthPx = widthPx, heightPx = heightPx)
        }
    }

    fun unregisterTarget(displayId: Int) {
        val departingView: View?
        val cancelCommand: VirtualCursorEngine.CursorDispatchCommand?
        synchronized(lock) {
            departingView = targetViews.remove(displayId)?.get()
            cancelCommand = engine.unregisterTarget(displayId)
            if (targetViews.isEmpty()) {
                mainHandler.removeCallbacksAndMessages(null)
            }
        }
        if (cancelCommand is VirtualCursorEngine.CursorDispatchCommand.DispatchCancel && departingView != null) {
            dispatchTouchToView(
                view = departingView,
                action = MotionEvent.ACTION_CANCEL,
                x = cancelCommand.x,
                y = cancelCommand.y,
                downTime = downTimeMillis
            )
        }
    }

    fun setVisible(visible: Boolean) {
        val cancelCommand: VirtualCursorEngine.CursorDispatchCommand?
        val view: View?
        synchronized(lock) {
            cancelCommand = engine.setVisible(visible)
            view = if (cancelCommand is VirtualCursorEngine.CursorDispatchCommand.DispatchCancel) {
                targetViews[cancelCommand.displayId]?.get()
            } else {
                null
            }
        }
        if (cancelCommand is VirtualCursorEngine.CursorDispatchCommand.DispatchCancel && view != null) {
            dispatchTouchToView(
                view = view,
                action = MotionEvent.ACTION_CANCEL,
                x = cancelCommand.x,
                y = cancelCommand.y,
                downTime = downTimeMillis
            )
        }
    }

    fun toggleSwapMonitors() {
        synchronized(lock) {
            engine.toggleSwapMonitors()
        }
    }

    fun moveBy(dx: Float, dy: Float) {
        val command: VirtualCursorEngine.CursorDispatchCommand?
        val view: View?
        synchronized(lock) {
            command = engine.moveBy(dx, dy)
            view = when (command) {
                is VirtualCursorEngine.CursorDispatchCommand.DispatchMove -> targetViews[command.displayId]?.get()
                else -> null
            }
        }
        if (command is VirtualCursorEngine.CursorDispatchCommand.DispatchMove && view != null) {
            dispatchTouchToView(
                view = view,
                action = MotionEvent.ACTION_MOVE,
                x = command.x,
                y = command.y,
                downTime = downTimeMillis
            )
        }
    }

    fun primaryDown() {
        val command: VirtualCursorEngine.CursorDispatchCommand?
        val view: View?
        val pressTime: Long
        synchronized(lock) {
            command = engine.primaryDown() ?: return
            pressTime = SystemClock.uptimeMillis()
            downTimeMillis = pressTime
            view = when (command) {
                is VirtualCursorEngine.CursorDispatchCommand.DispatchPrimaryDown ->
                    targetViews[command.displayId]?.get()
                else -> null
            }
        }
        if (command is VirtualCursorEngine.CursorDispatchCommand.DispatchPrimaryDown && view != null) {
            dispatchTouchToView(
                view = view,
                action = MotionEvent.ACTION_DOWN,
                x = command.x,
                y = command.y,
                downTime = pressTime
            )
        }
    }

    fun primaryUp() {
        val command: VirtualCursorEngine.CursorDispatchCommand?
        val view: View?
        val pressTime: Long
        synchronized(lock) {
            command = engine.primaryUp() ?: return
            pressTime = downTimeMillis
            view = when (command) {
                is VirtualCursorEngine.CursorDispatchCommand.DispatchPrimaryUp ->
                    targetViews[command.displayId]?.get()
                else -> null
            }
        }
        if (command is VirtualCursorEngine.CursorDispatchCommand.DispatchPrimaryUp && view != null) {
            dispatchTouchToView(
                view = view,
                action = MotionEvent.ACTION_UP,
                x = command.x,
                y = command.y,
                downTime = pressTime
            )
        }
    }

    fun primaryClick() {
        primaryDown()
        mainHandler.postDelayed({ primaryUp() }, 28L)
    }

    fun secondaryClick() {
        val state: VirtualCursorState
        val view: View
        synchronized(lock) {
            val current = engine.cursorState.value
            if (current.activeDisplayId == -1) {
                engine.setVisible(true)
            }
            state = engine.cursorState.value
            view = targetViews[state.activeDisplayId]?.get() ?: return
        }

        runOnMainThread {
            val now = SystemClock.uptimeMillis()
            val props = arrayOf(
                MotionEvent.PointerProperties().apply {
                    id = 0
                    toolType = MotionEvent.TOOL_TYPE_MOUSE
                }
            )
            val coords = arrayOf(
                MotionEvent.PointerCoords().apply {
                    x = state.x
                    y = state.y
                    pressure = 1f
                    size = 1f
                }
            )
            val downEvent = MotionEvent.obtain(
                now,
                now,
                MotionEvent.ACTION_DOWN,
                1,
                props,
                coords,
                0,
                MotionEvent.BUTTON_SECONDARY,
                1f,
                1f,
                0,
                0,
                InputDevice.SOURCE_MOUSE,
                0
            )
            view.dispatchTouchEvent(downEvent)
            downEvent.recycle()

            val upEvent = MotionEvent.obtain(
                now,
                now + 24L,
                MotionEvent.ACTION_UP,
                1,
                props,
                coords,
                0,
                0,
                1f,
                1f,
                0,
                0,
                InputDevice.SOURCE_MOUSE,
                0
            )
            view.dispatchTouchEvent(upEvent)
            upEvent.recycle()
        }
    }

    fun scrollVertical(deltaY: Float) {
        if (!deltaY.isFinite() || deltaY == 0f) return
        val state: VirtualCursorState
        val view: View
        synchronized(lock) {
            state = engine.cursorState.value
            view = targetViews[state.activeDisplayId]?.get() ?: return
        }

        runOnMainThread {
            val now = SystemClock.uptimeMillis()
            val props = arrayOf(
                MotionEvent.PointerProperties().apply {
                    id = 0
                    toolType = MotionEvent.TOOL_TYPE_MOUSE
                }
            )
            val coords = arrayOf(
                MotionEvent.PointerCoords().apply {
                    x = state.x
                    y = state.y
                    setAxisValue(MotionEvent.AXIS_VSCROLL, deltaY)
                }
            )
            val scrollEvent = MotionEvent.obtain(
                now,
                now,
                MotionEvent.ACTION_SCROLL,
                1,
                props,
                coords,
                0,
                0,
                1f,
                1f,
                0,
                0,
                InputDevice.SOURCE_MOUSE,
                0
            )
            view.dispatchGenericMotionEvent(scrollEvent)
            scrollEvent.recycle()
        }
    }

    private fun dispatchTouchToView(
        view: View,
        action: Int,
        x: Float,
        y: Float,
        downTime: Long
    ) {
        runOnMainThread {
            val eventTime = maxOf(downTime, SystemClock.uptimeMillis())
            val event = MotionEvent.obtain(
                downTime,
                eventTime,
                action,
                x,
                y,
                0
            )
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            view.dispatchTouchEvent(event)
            event.recycle()
        }
    }

    private fun runOnMainThread(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }
}
