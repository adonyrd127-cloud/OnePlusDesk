package com.oneplusdesk.app.ui.desktop

import org.junit.Assert.assertEquals
import org.junit.Test

class BuiltInAppsTest {

    private fun calc(vararg keys: String): String {
        val model = CalculatorModel()
        keys.forEach { model.press(it) }
        return model.display
    }

    @Test
    fun calculator_basicArithmeticAndChaining() {
        assertEquals("5", calc("2", "+", "3", "="))
        assertEquals("10", calc("2", "+", "3", "×", "2", "="))
        assertEquals("20", calc("1", "0", "×", "4", "÷", "2", "="))
        assertEquals("2.5", calc("5", "÷", "2", "="))
    }

    @Test
    fun calculator_divisionByZeroShowsErrorAndRecovers() {
        assertEquals("Error", calc("8", "÷", "0", "="))
        assertEquals("7", calc("8", "÷", "0", "=", "7"))
    }

    @Test
    fun calculator_signPercentBackspaceAndClear() {
        assertEquals("-9", calc("9", "±"))
        assertEquals("0.5", calc("5", "0", "%"))
        assertEquals("12", calc("1", "2", "3", "⌫"))
        assertEquals("0", calc("1", "2", "C"))
        assertEquals("0.5", calc(".", "5"))
    }

    @Test
    fun browserUrl_normalizesSafelyAndRejectsDangerousSchemes() {
        assertEquals("https://example.com", normalizeBrowserUrl("https://example.com"))
        assertEquals("https://example.com/a", normalizeBrowserUrl("http://example.com/a"))
        assertEquals("https://example.com", normalizeBrowserUrl("  example.com "))
        assertEquals(null, normalizeBrowserUrl(""))
        assertEquals(null, normalizeBrowserUrl("javascript:alert(1)"))
        assertEquals(null, normalizeBrowserUrl("file:///sdcard/x"))
        assertEquals(null, normalizeBrowserUrl("intent://x#Intent;end"))
    }
}
