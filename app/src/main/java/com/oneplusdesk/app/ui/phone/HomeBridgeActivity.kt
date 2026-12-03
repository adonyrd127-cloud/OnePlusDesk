package com.oneplusdesk.app.ui.phone

import android.content.Intent
import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import com.oneplusdesk.app.ui.desktop.DesktopActivity

/**
 * Opt-in transparent HOME trampoline (disabled by default in AndroidManifest.xml).
 *
 * - On the phone's primary screen (Display.DEFAULT_DISPLAY), immediately passes through to
 *   the user's real OnePlus/ColorOS system launcher so the phone home screen feels unchanged.
 * - If Android starts this activity on an external monitor (displayId != DEFAULT_DISPLAY),
 *   forwards straight into DesktopActivity.
 */
class HomeBridgeActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dispatchHomeTarget()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        dispatchHomeTarget()
    }

    private fun dispatchHomeTarget() {
        val currentDisplayId = display?.displayId ?: Display.DEFAULT_DISPLAY
        if (currentDisplayId != Display.DEFAULT_DISPLAY) {
            val desktopIntent = Intent(this, DesktopActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            }
            try {
                startActivity(desktopIntent)
            } catch (_: Exception) {
                // Fall through to finish
            }
            finish()
            return
        }

        val launchedStockHome = HomeRoleBridge.launchFallbackPhoneLauncher(this)
        if (!launchedStockHome) {
            // Never trap the user on an empty transparent activity
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
            )
        }
        finish()
    }
}
