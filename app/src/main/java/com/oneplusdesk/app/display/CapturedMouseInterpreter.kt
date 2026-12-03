package com.oneplusdesk.app.display

data class CapturedPointerSample(
    val x: Float = 0f,
    val y: Float = 0f,
    val relativeX: Float = 0f,
    val relativeY: Float = 0f,
    val vScroll: Float = 0f
)

data class CapturedPointerEvent(
    val actionMasked: Int,
    val source: Int,
    val actionButton: Int = 0,
    val buttonState: Int = 0,
    val samples: List<CapturedPointerSample>
)

sealed interface CapturedMouseAction {
    data class Move(val dx: Float, val dy: Float) : CapturedMouseAction
    data object PrimaryDown : CapturedMouseAction
    data object PrimaryUp : CapturedMouseAction
    data object SecondaryClick : CapturedMouseAction
    data class ScrollVertical(val deltaY: Float) : CapturedMouseAction
}

/**
 * Pure-Kotlin state machine that decodes Android pointer-capture MotionEvents into
 * normalized virtual cursor actions. Designed to run cleanly in JVM unit tests as well
 * as MainActivity's PointerCaptureHostLayout.
 */
class CapturedMouseInterpreter(
    private val sensitivity: Float = DEFAULT_SENSITIVITY
) {
    var isPrimaryButtonDown: Boolean = false
        private set

    fun reset(): List<CapturedMouseAction> {
        if (!isPrimaryButtonDown) return emptyList()
        isPrimaryButtonDown = false
        return listOf(CapturedMouseAction.PrimaryUp)
    }

    fun process(event: CapturedPointerEvent): List<CapturedMouseAction> {
        return when (event.actionMasked) {
            ACTION_MOVE, ACTION_HOVER_MOVE -> decodeMovement(event)

            ACTION_BUTTON_PRESS -> {
                when (event.actionButton) {
                    BUTTON_PRIMARY -> {
                        if (!isPrimaryButtonDown) {
                            isPrimaryButtonDown = true
                            listOf(CapturedMouseAction.PrimaryDown)
                        } else {
                            emptyList()
                        }
                    }

                    BUTTON_SECONDARY -> listOf(CapturedMouseAction.SecondaryClick)

                    else -> emptyList()
                }
            }

            ACTION_BUTTON_RELEASE -> {
                when (event.actionButton) {
                    BUTTON_PRIMARY -> releasePrimaryIfDown()
                    else -> emptyList()
                }
            }

            ACTION_DOWN -> {
                // Android delivers ACTION_DOWN (with buttonState set) immediately before
                // ACTION_BUTTON_PRESS. Only fall back to ACTION_DOWN when no mouse button
                // state or actionButton is reported (synthetic/legacy drivers).
                if (event.actionButton == 0 && (event.buttonState and ANY_MOUSE_BUTTON_MASK) == 0) {
                    if (!isPrimaryButtonDown) {
                        isPrimaryButtonDown = true
                        listOf(CapturedMouseAction.PrimaryDown)
                    } else {
                        emptyList()
                    }
                } else {
                    emptyList()
                }
            }

            ACTION_UP -> {
                // If ACTION_BUTTON_RELEASE already ran, isPrimaryButtonDown is already false.
                // Releasing here catches synthetic ACTION_DOWN/ACTION_UP pairs and missed releases.
                if ((event.buttonState and BUTTON_PRIMARY) == 0) {
                    releasePrimaryIfDown()
                } else {
                    emptyList()
                }
            }

            ACTION_CANCEL -> releasePrimaryIfDown()

            ACTION_SCROLL -> decodeScroll(event)

            else -> emptyList()
        }
    }

    private fun releasePrimaryIfDown(): List<CapturedMouseAction> {
        if (!isPrimaryButtonDown) return emptyList()
        isPrimaryButtonDown = false
        return listOf(CapturedMouseAction.PrimaryUp)
    }

    private fun decodeMovement(event: CapturedPointerEvent): List<CapturedMouseAction> {
        if (event.samples.isEmpty()) return emptyList()

        val isTouchpad = (event.source and SOURCE_TOUCHPAD) == SOURCE_TOUCHPAD
        var totalDx = 0f
        var totalDy = 0f

        for (sample in event.samples) {
            val relX = finiteOrZero(sample.relativeX)
            val relY = finiteOrZero(sample.relativeY)
            val sampleDx: Float
            val sampleDy: Float

            if (isTouchpad) {
                // Under pointer capture, SOURCE_TOUCHPAD puts raw pad coordinates in x/y
                // and relative deltas in AXIS_RELATIVE_X/Y. Never treat raw x/y as delta.
                sampleDx = relX
                sampleDy = relY
            } else if (relX != 0f || relY != 0f) {
                sampleDx = relX
                sampleDy = relY
            } else {
                sampleDx = finiteOrZero(sample.x)
                sampleDy = finiteOrZero(sample.y)
            }

            totalDx += sampleDx
            totalDy += sampleDy
        }

        val scaledDx = totalDx * sensitivity
        val scaledDy = totalDy * sensitivity
        if (scaledDx == 0f && scaledDy == 0f) return emptyList()
        return listOf(CapturedMouseAction.Move(scaledDx, scaledDy))
    }

    private fun decodeScroll(event: CapturedPointerEvent): List<CapturedMouseAction> {
        if (event.samples.isEmpty()) return emptyList()
        var totalVScroll = 0f
        for (sample in event.samples) {
            totalVScroll += finiteOrZero(sample.vScroll)
        }
        if (totalVScroll == 0f) return emptyList()
        return listOf(CapturedMouseAction.ScrollVertical(totalVScroll))
    }

    private fun finiteOrZero(value: Float): Float = if (value.isFinite()) value else 0f

    companion object {
        const val DEFAULT_SENSITIVITY = 1.65f

        // Mirror android.view.MotionEvent action/button constants for pure-JVM testability
        const val ACTION_DOWN = 0
        const val ACTION_UP = 1
        const val ACTION_MOVE = 2
        const val ACTION_CANCEL = 3
        const val ACTION_HOVER_MOVE = 7
        const val ACTION_SCROLL = 8
        const val ACTION_BUTTON_PRESS = 11
        const val ACTION_BUTTON_RELEASE = 12

        const val BUTTON_PRIMARY = 1
        const val BUTTON_SECONDARY = 2
        const val BUTTON_TERTIARY = 4
        const val BUTTON_BACK = 8
        const val BUTTON_FORWARD = 16
        const val ANY_MOUSE_BUTTON_MASK =
            BUTTON_PRIMARY or BUTTON_SECONDARY or BUTTON_TERTIARY or BUTTON_BACK or BUTTON_FORWARD

        // Mirror android.view.InputDevice source constants
        const val SOURCE_MOUSE = 0x00002002
        const val SOURCE_MOUSE_RELATIVE = 0x00020004
        const val SOURCE_TOUCHPAD = 0x00100008
    }
}
