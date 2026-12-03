package com.oneplusdesk.app.display

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CapturedMouseInterpreterTest {

    @Test
    fun relativeMouseMove_usesRelativeAxesWhenPresent() {
        val interpreter = CapturedMouseInterpreter(sensitivity = 2.0f)

        val actions = interpreter.process(
            CapturedPointerEvent(
                actionMasked = CapturedMouseInterpreter.ACTION_MOVE,
                source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                samples = listOf(
                    CapturedPointerSample(x = 999f, y = 888f, relativeX = 4f, relativeY = -3f)
                )
            )
        )

        assertEquals(listOf(CapturedMouseAction.Move(8f, -6f)), actions)
    }

    @Test
    fun relativeMouseMove_fallsBackToXYWhenRelativeAxesAreZero() {
        val interpreter = CapturedMouseInterpreter(sensitivity = 1.5f)

        val actions = interpreter.process(
            CapturedPointerEvent(
                actionMasked = CapturedMouseInterpreter.ACTION_MOVE,
                source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                samples = listOf(
                    CapturedPointerSample(x = 10f, y = -4f, relativeX = 0f, relativeY = 0f)
                )
            )
        )

        assertEquals(listOf(CapturedMouseAction.Move(15f, -6f)), actions)
    }

    @Test
    fun relativeMouseMove_accumulatesBatchedHistoricalSamplesAndHoverMove() {
        val interpreter = CapturedMouseInterpreter(sensitivity = 1.0f)

        val moveActions = interpreter.process(
            CapturedPointerEvent(
                actionMasked = CapturedMouseInterpreter.ACTION_MOVE,
                source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                samples = listOf(
                    CapturedPointerSample(x = 2f, y = 1f),
                    CapturedPointerSample(x = 3f, y = -4f),
                    CapturedPointerSample(relativeX = 5f, relativeY = 2f)
                )
            )
        )
        assertEquals(listOf(CapturedMouseAction.Move(10f, -1f)), moveActions)

        val hoverActions = interpreter.process(
            CapturedPointerEvent(
                actionMasked = CapturedMouseInterpreter.ACTION_HOVER_MOVE,
                source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                samples = listOf(
                    CapturedPointerSample(relativeX = -2f, relativeY = 3f)
                )
            )
        )
        assertEquals(listOf(CapturedMouseAction.Move(-2f, 3f)), hoverActions)
    }

    @Test
    fun relativeMouseMove_doesNotMixAxisRelativeXWithRawY() {
        val interpreter = CapturedMouseInterpreter(sensitivity = 1.0f)

        val actions = interpreter.process(
            CapturedPointerEvent(
                actionMasked = CapturedMouseInterpreter.ACTION_MOVE,
                source = CapturedMouseInterpreter.SOURCE_MOUSE,
                samples = listOf(
                    CapturedPointerSample(x = 540f, y = 960f, relativeX = 7f, relativeY = 0f)
                )
            )
        )

        assertEquals(listOf(CapturedMouseAction.Move(7f, 0f)), actions)
    }

    @Test
    fun touchpadMove_usesAxisRelativeOnlyAndIgnoresRawAbsoluteCoords() {
        val interpreter = CapturedMouseInterpreter(sensitivity = 1.5f)

        val zeroRelActions = interpreter.process(
            CapturedPointerEvent(
                actionMasked = CapturedMouseInterpreter.ACTION_MOVE,
                source = CapturedMouseInterpreter.SOURCE_TOUCHPAD,
                samples = listOf(
                    CapturedPointerSample(x = 640f, y = 420f, relativeX = 0f, relativeY = 0f)
                )
            )
        )
        assertTrue(zeroRelActions.isEmpty())

        val relActions = interpreter.process(
            CapturedPointerEvent(
                actionMasked = CapturedMouseInterpreter.ACTION_MOVE,
                source = CapturedMouseInterpreter.SOURCE_TOUCHPAD,
                samples = listOf(
                    CapturedPointerSample(x = 645f, y = 425f, relativeX = 4f, relativeY = -2f),
                    CapturedPointerSample(x = 650f, y = 430f, relativeX = 2f, relativeY = 4f)
                )
            )
        )
        assertEquals(listOf(CapturedMouseAction.Move(9f, 3f)), relActions)
    }

    @Test
    fun primaryClickSequence_downPlusButtonPressAndReleasePlusUp_firesOnceEach() {
        val interpreter = CapturedMouseInterpreter()

        // Android sequence: ACTION_DOWN (buttonState=PRIMARY) -> ACTION_BUTTON_PRESS (actionButton=PRIMARY)
        assertEquals(
            emptyList<CapturedMouseAction>(),
            interpreter.process(
                CapturedPointerEvent(
                    actionMasked = CapturedMouseInterpreter.ACTION_DOWN,
                    source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                    actionButton = 0,
                    buttonState = CapturedMouseInterpreter.BUTTON_PRIMARY,
                    samples = listOf(CapturedPointerSample())
                )
            )
        )
        assertFalse(interpreter.isPrimaryButtonDown)

        assertEquals(
            listOf(CapturedMouseAction.PrimaryDown),
            interpreter.process(
                CapturedPointerEvent(
                    actionMasked = CapturedMouseInterpreter.ACTION_BUTTON_PRESS,
                    source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                    actionButton = CapturedMouseInterpreter.BUTTON_PRIMARY,
                    buttonState = CapturedMouseInterpreter.BUTTON_PRIMARY,
                    samples = listOf(CapturedPointerSample())
                )
            )
        )
        assertTrue(interpreter.isPrimaryButtonDown)

        // Release sequence: ACTION_BUTTON_RELEASE (actionButton=PRIMARY) -> ACTION_UP (buttonState=0)
        assertEquals(
            listOf(CapturedMouseAction.PrimaryUp),
            interpreter.process(
                CapturedPointerEvent(
                    actionMasked = CapturedMouseInterpreter.ACTION_BUTTON_RELEASE,
                    source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                    actionButton = CapturedMouseInterpreter.BUTTON_PRIMARY,
                    buttonState = 0,
                    samples = listOf(CapturedPointerSample())
                )
            )
        )
        assertFalse(interpreter.isPrimaryButtonDown)

        assertEquals(
            emptyList<CapturedMouseAction>(),
            interpreter.process(
                CapturedPointerEvent(
                    actionMasked = CapturedMouseInterpreter.ACTION_UP,
                    source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                    actionButton = 0,
                    buttonState = 0,
                    samples = listOf(CapturedPointerSample())
                )
            )
        )
    }

    @Test
    fun secondaryClickSequence_downPlusButtonPressAndReleasePlusUp_firesSecondaryOnceWithoutPrimary() {
        val interpreter = CapturedMouseInterpreter()

        assertEquals(
            emptyList<CapturedMouseAction>(),
            interpreter.process(
                CapturedPointerEvent(
                    actionMasked = CapturedMouseInterpreter.ACTION_DOWN,
                    source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                    actionButton = 0,
                    buttonState = CapturedMouseInterpreter.BUTTON_SECONDARY,
                    samples = listOf(CapturedPointerSample())
                )
            )
        )
        assertEquals(
            listOf(CapturedMouseAction.SecondaryClick),
            interpreter.process(
                CapturedPointerEvent(
                    actionMasked = CapturedMouseInterpreter.ACTION_BUTTON_PRESS,
                    source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                    actionButton = CapturedMouseInterpreter.BUTTON_SECONDARY,
                    buttonState = CapturedMouseInterpreter.BUTTON_SECONDARY,
                    samples = listOf(CapturedPointerSample())
                )
            )
        )
        assertEquals(
            emptyList<CapturedMouseAction>(),
            interpreter.process(
                CapturedPointerEvent(
                    actionMasked = CapturedMouseInterpreter.ACTION_BUTTON_RELEASE,
                    source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                    actionButton = CapturedMouseInterpreter.BUTTON_SECONDARY,
                    buttonState = 0,
                    samples = listOf(CapturedPointerSample())
                )
            )
        )
        assertEquals(
            emptyList<CapturedMouseAction>(),
            interpreter.process(
                CapturedPointerEvent(
                    actionMasked = CapturedMouseInterpreter.ACTION_UP,
                    source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                    actionButton = 0,
                    buttonState = 0,
                    samples = listOf(CapturedPointerSample())
                )
            )
        )
        assertFalse(interpreter.isPrimaryButtonDown)
    }

    @Test
    fun tertiaryButtonSequence_isIgnoredSafelyWithoutFiringPrimaryDown() {
        val interpreter = CapturedMouseInterpreter()

        val events = listOf(
            CapturedPointerEvent(
                actionMasked = CapturedMouseInterpreter.ACTION_DOWN,
                source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                actionButton = 0,
                buttonState = CapturedMouseInterpreter.BUTTON_TERTIARY,
                samples = listOf(CapturedPointerSample())
            ),
            CapturedPointerEvent(
                actionMasked = CapturedMouseInterpreter.ACTION_BUTTON_PRESS,
                source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                actionButton = CapturedMouseInterpreter.BUTTON_TERTIARY,
                buttonState = CapturedMouseInterpreter.BUTTON_TERTIARY,
                samples = listOf(CapturedPointerSample())
            ),
            CapturedPointerEvent(
                actionMasked = CapturedMouseInterpreter.ACTION_BUTTON_RELEASE,
                source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                actionButton = CapturedMouseInterpreter.BUTTON_TERTIARY,
                buttonState = 0,
                samples = listOf(CapturedPointerSample())
            ),
            CapturedPointerEvent(
                actionMasked = CapturedMouseInterpreter.ACTION_UP,
                source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                actionButton = 0,
                buttonState = 0,
                samples = listOf(CapturedPointerSample())
            )
        )

        for (event in events) {
            assertTrue(interpreter.process(event).isEmpty())
        }
        assertFalse(interpreter.isPrimaryButtonDown)
    }

    @Test
    fun syntheticLegacyDownAndUp_withoutButtonState_firesPrimaryDownAndUp() {
        val interpreter = CapturedMouseInterpreter()

        assertEquals(
            listOf(CapturedMouseAction.PrimaryDown),
            interpreter.process(
                CapturedPointerEvent(
                    actionMasked = CapturedMouseInterpreter.ACTION_DOWN,
                    source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                    actionButton = 0,
                    buttonState = 0,
                    samples = listOf(CapturedPointerSample())
                )
            )
        )
        assertTrue(interpreter.isPrimaryButtonDown)

        assertEquals(
            listOf(CapturedMouseAction.PrimaryUp),
            interpreter.process(
                CapturedPointerEvent(
                    actionMasked = CapturedMouseInterpreter.ACTION_UP,
                    source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                    actionButton = 0,
                    buttonState = 0,
                    samples = listOf(CapturedPointerSample())
                )
            )
        )
        assertFalse(interpreter.isPrimaryButtonDown)
    }

    @Test
    fun scrollVertical_accumulatesVScrollSamplesAndIgnoresZero() {
        val interpreter = CapturedMouseInterpreter()

        assertTrue(
            interpreter.process(
                CapturedPointerEvent(
                    actionMasked = CapturedMouseInterpreter.ACTION_SCROLL,
                    source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                    samples = listOf(CapturedPointerSample(vScroll = 0f))
                )
            ).isEmpty()
        )

        assertEquals(
            listOf(CapturedMouseAction.ScrollVertical(-2.5f)),
            interpreter.process(
                CapturedPointerEvent(
                    actionMasked = CapturedMouseInterpreter.ACTION_SCROLL,
                    source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                    samples = listOf(
                        CapturedPointerSample(vScroll = -1.0f),
                        CapturedPointerSample(vScroll = -1.5f)
                    )
                )
            )
        )
    }

    @Test
    fun reset_whenPrimaryHeld_emitsPrimaryUpAndClearsState() {
        val interpreter = CapturedMouseInterpreter()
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

    @Test
    fun nonFiniteDeltas_areSafelyIgnored() {
        val interpreter = CapturedMouseInterpreter()

        val actions = interpreter.process(
            CapturedPointerEvent(
                actionMasked = CapturedMouseInterpreter.ACTION_MOVE,
                source = CapturedMouseInterpreter.SOURCE_MOUSE_RELATIVE,
                samples = listOf(
                    CapturedPointerSample(relativeX = Float.NaN, relativeY = Float.POSITIVE_INFINITY)
                )
            )
        )

        assertTrue(actions.isEmpty())
    }
}
