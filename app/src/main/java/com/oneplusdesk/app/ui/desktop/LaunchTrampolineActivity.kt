package com.oneplusdesk.app.ui.desktop

import android.app.Activity
import android.app.ActivityOptions
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.Display
import com.oneplusdesk.app.display.StepOutcome
import java.util.concurrent.ConcurrentHashMap

/**
 * Ephemeral translucent Activity used solely as a last-resort Nivel 1 Activity-context bridge
 * when a background Service/Application caller is blocked by BAL/OEM restrictions on external displays.
 * Never stays on screen (noHistory + excludeFromRecents + immediate finish() in finally).
 */
class LaunchTrampolineActivity : Activity() {

    private var requestId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        suppressTransition(isOpening = true)

        val id = intent.getStringExtra(EXTRA_REQUEST_ID)
        requestId = id
        val targetIntent = extractIntentExtra(intent, EXTRA_TARGET_INTENT)
        val targetDisplayId = intent.getIntExtra(EXTRA_TARGET_DISPLAY_ID, Display.DEFAULT_DISPLAY)
        val targetBounds = extractRectExtra(intent, EXTRA_TARGET_BOUNDS)

        var outcome: StepOutcome = StepOutcome.Failed("LaunchTrampolineActivity no completó el lanzamiento")
        try {
            outcome = if (targetIntent == null) {
                StepOutcome.Failed("Target intent missing in LaunchTrampolineActivity")
            } else {
                val options = ActivityOptions.makeBasic().apply {
                    launchDisplayId = targetDisplayId
                    if (targetBounds != null) {
                        launchBounds = targetBounds
                    }
                }
                startActivity(targetIntent, options.toBundle())
                StepOutcome.Launched
            }
        } catch (e: SecurityException) {
            outcome = StepOutcome.SecurityBlocked(e.javaClass.simpleName, e.message)
        } catch (e: ActivityNotFoundException) {
            outcome = StepOutcome.NotFound(e.message)
        } catch (e: IllegalArgumentException) {
            outcome = StepOutcome.InvalidTarget(e.message)
        } catch (e: Exception) {
            outcome = StepOutcome.Failed("${e.javaClass.simpleName}: ${e.localizedMessage ?: "Error"}")
        } finally {
            try {
                finish()
            } catch (_: Exception) {
            }
            try {
                suppressTransition(isOpening = false)
            } catch (_: Exception) {
            }
            if (id != null) {
                pendingCallbacks.remove(id)?.invoke(outcome)
            }
        }
    }

    override fun onDestroy() {
        val id = requestId
        if (id != null) {
            pendingCallbacks.remove(id)?.invoke(
                StepOutcome.SecurityBlocked(
                    exceptionClass = "TrampolineCancelled",
                    exceptionMessage = "LaunchTrampolineActivity finalizó antes de completar el inicio."
                )
            )
        }
        super.onDestroy()
    }

    private fun suppressTransition(isOpening: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val type = if (isOpening) OVERRIDE_TRANSITION_OPEN else OVERRIDE_TRANSITION_CLOSE
            overrideActivityTransition(type, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    private fun extractIntentExtra(source: Intent, key: String): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            source.getParcelableExtra(key, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            source.getParcelableExtra(key)
        }
    }

    private fun extractRectExtra(source: Intent, key: String): Rect? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            source.getParcelableExtra(key, Rect::class.java)
        } else {
            @Suppress("DEPRECATION")
            source.getParcelableExtra(key)
        }
    }

    companion object {
        private const val EXTRA_REQUEST_ID = "extra_trampoline_request_id"
        private const val EXTRA_TARGET_INTENT = "extra_trampoline_target_intent"
        private const val EXTRA_TARGET_DISPLAY_ID = "extra_trampoline_target_display_id"
        private const val EXTRA_TARGET_BOUNDS = "extra_trampoline_target_bounds"

        private val pendingCallbacks = ConcurrentHashMap<String, (StepOutcome) -> Unit>()

        fun registerCallback(requestId: String, callback: (StepOutcome) -> Unit) {
            pendingCallbacks[requestId] = callback
        }

        fun unregisterCallback(requestId: String) {
            pendingCallbacks.remove(requestId)
        }

        fun createIntent(
            context: Context,
            requestId: String,
            targetIntent: Intent,
            targetDisplayId: Int,
            targetBounds: Rect? = null
        ): Intent {
            return Intent(context, LaunchTrampolineActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                putExtra(EXTRA_REQUEST_ID, requestId)
                putExtra(EXTRA_TARGET_INTENT, targetIntent)
                putExtra(EXTRA_TARGET_DISPLAY_ID, targetDisplayId)
                if (targetBounds != null) {
                    putExtra(EXTRA_TARGET_BOUNDS, targetBounds)
                }
            }
        }
    }
}
