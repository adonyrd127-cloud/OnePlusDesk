package com.oneplusdesk.app.ui.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeRoleBridgeTest {

    @Test
    fun selectFallbackPhoneLauncher_ignoresSelfAndAndroidResolverAndPrefersColorOsLauncher() {
        val candidates = listOf(
            HomeLauncherCandidate("com.oneplusdesk.app", "com.oneplusdesk.app.ui.phone.HomeBridgeActivity", false),
            HomeLauncherCandidate("android", "com.android.internal.app.ResolverActivity", true),
            HomeLauncherCandidate("com.teslacoilsw.launcher", "com.teslacoilsw.launcher.NovaLauncher", false),
            HomeLauncherCandidate("com.android.launcher", "com.android.launcher.Launcher", true)
        )

        val selected = HomeRoleBridge.selectFallbackPhoneLauncher(
            candidates = candidates,
            selfPackageName = "com.oneplusdesk.app"
        )

        assertEquals("com.android.launcher", selected?.packageName)
    }

    @Test
    fun selectFallbackPhoneLauncher_respectsPreferredLauncherWhenPresent() {
        val candidates = listOf(
            HomeLauncherCandidate("com.oneplusdesk.app", "com.oneplusdesk.app.ui.phone.HomeBridgeActivity", false),
            HomeLauncherCandidate("com.android.launcher", "com.android.launcher.Launcher", true),
            HomeLauncherCandidate("com.teslacoilsw.launcher", "com.teslacoilsw.launcher.NovaLauncher", false)
        )

        val selected = HomeRoleBridge.selectFallbackPhoneLauncher(
            candidates = candidates,
            selfPackageName = "com.oneplusdesk.app",
            preferredPackageName = "com.teslacoilsw.launcher"
        )

        assertEquals("com.teslacoilsw.launcher", selected?.packageName)
    }

    @Test
    fun selectFallbackPhoneLauncher_fallsBackToSystemOrFirstAvailableAndReturnsNullIfOnlySelf() {
        val onlySelf = listOf(
            HomeLauncherCandidate("com.oneplusdesk.app", "com.oneplusdesk.app.ui.phone.HomeBridgeActivity", false)
        )
        assertNull(HomeRoleBridge.selectFallbackPhoneLauncher(onlySelf, "com.oneplusdesk.app"))

        val customSystem = listOf(
            HomeLauncherCandidate("com.thirdparty.home", "HomeActivity", false),
            HomeLauncherCandidate("com.oem.customhome", "MainHome", true)
        )
        assertEquals(
            "com.oem.customhome",
            HomeRoleBridge.selectFallbackPhoneLauncher(customSystem, "com.oneplusdesk.app")?.packageName
        )
    }
}
