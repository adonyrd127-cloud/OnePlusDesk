package com.oneplusdesk.app.data

import androidx.compose.ui.unit.IntSize
import com.oneplusdesk.app.display.BuiltInAppKind
import com.oneplusdesk.app.ui.desktop.FloatingWindowManager
import com.oneplusdesk.app.ui.desktop.WindowSnapState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopWebAppCatalogTest {

    @Test
    fun resolveForPackage_mapsPopularAndroidAppsToDesktopWebApps() {
        assertEquals(DesktopWebAppCatalog.YOUTUBE, DesktopWebAppCatalog.resolveForPackage("com.google.android.youtube"))
        assertEquals(DesktopWebAppCatalog.WHATSAPP, DesktopWebAppCatalog.resolveForPackage("com.whatsapp"))
        assertEquals(DesktopWebAppCatalog.GMAIL, DesktopWebAppCatalog.resolveForPackage("com.google.android.gm"))
        assertEquals(DesktopWebAppCatalog.DRIVE, DesktopWebAppCatalog.resolveForPackage("com.google.android.apps.docs"))
        assertEquals(DesktopWebAppCatalog.CHATGPT, DesktopWebAppCatalog.resolveForPackage("com.openai.chatgpt"))
        assertEquals(DesktopWebAppCatalog.SPOTIFY, DesktopWebAppCatalog.resolveForPackage("com.spotify.music"))
        assertNull(DesktopWebAppCatalog.resolveForPackage("com.unknown.bank.app"))
    }

    @Test
    fun sanitizeCustomWebApp_enforcesHttpsAndRejectsUnsafeSchemes() {
        val valid = DesktopWebAppCatalog.sanitizeCustomWebApp("Notion", "notion.so")
        assertNotNull(valid)
        assertEquals("Notion", valid!!.name)
        assertEquals("https://notion.so", valid.url)
        assertTrue(valid.isCustom)

        val upgraded = DesktopWebAppCatalog.sanitizeCustomWebApp("Blog", "http://example.com/app")
        assertEquals("https://example.com/app", upgraded!!.url)

        assertNull(DesktopWebAppCatalog.sanitizeCustomWebApp("XSS", "javascript:alert(1)"))
        assertNull(DesktopWebAppCatalog.sanitizeCustomWebApp("Local", "file:///etc/hosts"))
        assertNull(DesktopWebAppCatalog.sanitizeCustomWebApp("Intent", "intent://foo#Intent;end"))
        assertNull(DesktopWebAppCatalog.sanitizeCustomWebApp("", "https://example.com"))
    }

    @Test
    fun encodeAndDecodeCustomWebApps_roundTripsCleanly() {
        val a = DesktopWebAppCatalog.sanitizeCustomWebApp("Notion", "https://notion.so")!!
        val b = DesktopWebAppCatalog.sanitizeCustomWebApp("Linear", "linear.app")!!
        val encoded = DesktopWebAppCatalog.encodeCustomList(listOf(a, b, DesktopWebAppCatalog.YOUTUBE))
        val decoded = DesktopWebAppCatalog.decodeCustomList(encoded)
        assertEquals(2, decoded.size)
        assertEquals("Notion", decoded[0].name)
        assertEquals("https://linear.app", decoded[1].url)
    }

    @Test
    fun floatingWindowManager_supportsMultipleWebAppsSnapMinimizeAndMaximize() {
        val manager = FloatingWindowManager().apply {
            bounds = IntSize(1920, 1028)
            density = 1f
        }
        assertTrue(manager.openWebApp(DesktopWebAppCatalog.YOUTUBE))
        assertTrue(manager.openWebApp(DesktopWebAppCatalog.WHATSAPP))
        assertTrue(manager.open(BuiltInAppKind.NOTES))
        assertEquals(3, manager.windows.size)

        val yt = manager.windows.first { it.webApp == DesktopWebAppCatalog.YOUTUBE }
        val wa = manager.windows.first { it.webApp == DesktopWebAppCatalog.WHATSAPP }

        manager.snapLeft(yt)
        assertEquals(WindowSnapState.LEFT_HALF, yt.snapState)
        assertEquals(0, yt.offset.x)
        assertEquals(960, yt.size.width)

        manager.snapRight(wa)
        assertEquals(WindowSnapState.RIGHT_HALF, wa.snapState)
        assertEquals(960, wa.offset.x)
        assertEquals(960, wa.size.width)

        manager.toggleMaximize(yt)
        assertEquals(WindowSnapState.MAXIMIZED, yt.snapState)
        assertEquals(1920, yt.size.width)

        manager.toggleMaximize(yt)
        assertEquals(WindowSnapState.NORMAL, yt.snapState)

        manager.minimize(yt)
        assertTrue(yt.isMinimized)

        manager.toggleMinimizeFromTaskbar(yt)
        assertFalse(yt.isMinimized)
    }
}
