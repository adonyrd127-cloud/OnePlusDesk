package com.oneplusdesk.app.display

import android.app.Activity
import android.app.ActivityManager
import android.app.ActivityOptions
import android.app.Application
import android.app.PendingIntent
import android.app.Service
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.util.DisplayMetrics
import android.view.Display
import com.oneplusdesk.app.OnePlusDeskApp
import com.oneplusdesk.app.ui.desktop.DesktopActivity
import com.oneplusdesk.app.ui.desktop.LaunchTrampolineActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume
import kotlin.math.roundToInt

class AppLauncher(private val appContext: Context) {

    private val cascadeCounter = AtomicInteger(0)
    private val pendingIntentCounter = AtomicInteger(1000)

    fun isActivityStartAllowedOnDisplay(
        callerContext: Context,
        displayId: Int,
        intent: Intent? = null
    ): Boolean {
        return try {
            val am = callerContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val probe = intent ?: Intent(callerContext, DesktopActivity::class.java)
            am.isActivityStartAllowedOnDisplay(callerContext, displayId, probe)
        } catch (_: Exception) {
            false
        }
    }

    fun resolveCallerType(context: Context): CallerContextType {
        var current: Context? = context
        while (current != null) {
            when (current) {
                is Activity -> return CallerContextType.ACTIVITY
                is Service -> return CallerContextType.SERVICE
                is Application -> return CallerContextType.APPLICATION
            }
            current = (current as? ContextWrapper)?.baseContext
        }
        return CallerContextType.OTHER
    }

    fun launchDesktop(
        displayInfo: ExternalDisplayInfo,
        callerContext: Context = appContext
    ): LaunchResult {
        val effectiveCaller = (appContext as? OnePlusDeskApp)
            ?.resolveBestLaunchContext(displayInfo.displayId, callerContext)
            ?: callerContext
        val callerType = resolveCallerType(effectiveCaller)
        val intent = Intent(effectiveCaller, DesktopActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(EXTRA_EXTERNAL_DISPLAY_ID, displayInfo.displayId)
        }
        val allowedForDesktop = isActivityStartAllowedOnDisplay(
            callerContext = effectiveCaller,
            displayId = displayInfo.displayId,
            intent = intent
        )

        val failures = mutableListOf<String>()
        try {
            val options = ActivityOptions.makeBasic().apply {
                launchDisplayId = displayInfo.displayId
            }
            effectiveCaller.startActivity(intent, options.toBundle())
            return LaunchResult.Success(
                launchedDisplayId = displayInfo.displayId,
                launchedDisplayName = displayInfo.name,
                mechanismUsed = LaunchMechanism.DIRECT_START_ACTIVITY
            )
        } catch (e: SecurityException) {
            failures.add("Direct(${callerType.label}) -> ${e.javaClass.simpleName}: ${e.message ?: "<sin mensaje>"}")
        } catch (_: ActivityNotFoundException) {
            return LaunchResult.Error("No se pudo encontrar la actividad de escritorio.")
        } catch (e: Exception) {
            return LaunchResult.Error(
                message = "No se pudo iniciar el escritorio nativo: ${e.localizedMessage ?: "Error desconocido"}",
                diagnosticDetail = "${e.javaClass.simpleName}: ${e.message}"
            )
        }

        if (callerType != CallerContextType.ACTIVITY) {
            try {
                sendWithBalPendingIntent(
                    callerContext = effectiveCaller,
                    launchIntent = intent,
                    targetDisplayId = displayInfo.displayId,
                    bounds = null
                )
                return LaunchResult.Success(
                    launchedDisplayId = displayInfo.displayId,
                    launchedDisplayName = displayInfo.name,
                    mechanismUsed = LaunchMechanism.PENDING_INTENT_BAL
                )
            } catch (e: SecurityException) {
                failures.add("PendingIntent+BAL(${callerType.label}) -> ${e.javaClass.simpleName}: ${e.message ?: "<sin mensaje>"}")
            } catch (e: Exception) {
                failures.add("PendingIntent+BAL(${callerType.label}) -> ${e.javaClass.simpleName}: ${e.message ?: "<sin mensaje>"}")
            }
        }

        val detail = "caller=${callerType.label} | allowedForDesktop=$allowedForDesktop | display={${displayInfo.diagnosticSummary}} | attempts=[${failures.joinToString(" ; ")}]"
        val conciseReason = failures.lastOrNull() ?: "SecurityException"
        return LaunchResult.PermissionBlocked(
            message = "ColorOS/Android bloqueó DesktopActivity en ${displayInfo.name} (ID ${displayInfo.displayId}); se usa modo Presentación/Overlay. Motivo: $conciseReason",
            diagnosticDetail = detail,
            failedPackageName = appContext.packageName,
            canFallbackToPhoneDisplay = false,
            blockedDisplay = displayInfo,
            colorOsExplanation = displayInfo.colorOsModeExplanation()
        )
    }

    fun launchApp(
        packageName: String,
        displayInfo: ExternalDisplayInfo,
        profile: WindowSizeProfile,
        callerContext: Context = appContext,
        allExternalDisplays: List<ExternalDisplayInfo> = listOf(displayInfo)
    ): LaunchResult {
        val prepared = prepareLaunchContext(
            packageName = packageName,
            displayInfo = displayInfo,
            profile = profile,
            callerContext = callerContext,
            allExternalDisplays = allExternalDisplays,
            trampolineEnabled = false
        ) ?: return LaunchResult.Error(resolvePreparationError(packageName))

        return LaunchPlanExecutor.executePlan(prepared.request) { spec ->
            when (spec.mechanism) {
                LaunchMechanism.TRANSLUCENT_TRAMPOLINE -> {
                    StepOutcome.SecurityBlocked(
                        exceptionClass = "TrampolineSyncSkipped",
                        exceptionMessage = "Trampoline requiere invocación asíncrona"
                    )
                }

                else -> executeSyncStep(
                    spec = spec,
                    effectiveCaller = prepared.effectiveCaller,
                    launchIntent = prepared.launchIntent,
                    bounds = prepared.bounds
                )
            }
        }
    }

    suspend fun launchAppAsync(
        packageName: String,
        displayInfo: ExternalDisplayInfo,
        profile: WindowSizeProfile,
        callerContext: Context = appContext,
        allExternalDisplays: List<ExternalDisplayInfo> = listOf(displayInfo)
    ): LaunchResult {
        val prepared = withContext(Dispatchers.Default) {
            prepareLaunchContext(
                packageName = packageName,
                displayInfo = displayInfo,
                profile = profile,
                callerContext = callerContext,
                allExternalDisplays = allExternalDisplays,
                trampolineEnabled = true
            )
        } ?: return LaunchResult.Error(resolvePreparationError(packageName))

        return LaunchPlanExecutor.executePlan(prepared.request) { spec ->
            when (spec.mechanism) {
                LaunchMechanism.TRANSLUCENT_TRAMPOLINE -> executeTrampolineStep(
                    spec = spec,
                    effectiveCaller = prepared.effectiveCaller,
                    launchIntent = prepared.launchIntent,
                    targetBounds = prepared.bounds
                )

                else -> executeSyncStep(
                    spec = spec,
                    effectiveCaller = prepared.effectiveCaller,
                    launchIntent = prepared.launchIntent,
                    bounds = prepared.bounds
                )
            }
        }
    }

    fun launchOnDefaultDisplay(
        packageName: String,
        callerContext: Context = appContext
    ): LaunchResult {
        if (packageName.isBlank() || packageName == appContext.packageName) {
            return LaunchResult.Error("Paquete de aplicación no válido.")
        }
        val launchIntent = appContext.packageManager.getLaunchIntentForPackage(packageName)
            ?: return LaunchResult.Error("Esta aplicación no expone una actividad iniciable.")

        launchIntent.flags = LaunchIntentPolicy.computeExternalLaunchFlags(launchIntent.flags)

        val effectiveCaller = (appContext as? OnePlusDeskApp)
            ?.resolveBestLaunchContext(Display.DEFAULT_DISPLAY, callerContext)
            ?: callerContext
        val callerType = resolveCallerType(effectiveCaller)

        return try {
            val options = ActivityOptions.makeBasic().apply {
                launchDisplayId = Display.DEFAULT_DISPLAY
            }
            effectiveCaller.startActivity(launchIntent, options.toBundle())
            LaunchResult.Success(
                launchedDisplayId = Display.DEFAULT_DISPLAY,
                launchedDisplayName = "Teléfono",
                usedDefaultDisplayFallback = true,
                mechanismUsed = LaunchMechanism.DIRECT_START_ACTIVITY
            )
        } catch (e: SecurityException) {
            if (callerType != CallerContextType.ACTIVITY) {
                try {
                    sendWithBalPendingIntent(
                        callerContext = effectiveCaller,
                        launchIntent = launchIntent,
                        targetDisplayId = Display.DEFAULT_DISPLAY,
                        bounds = null
                    )
                    return LaunchResult.Success(
                        launchedDisplayId = Display.DEFAULT_DISPLAY,
                        launchedDisplayName = "Teléfono",
                        usedDefaultDisplayFallback = true,
                        mechanismUsed = LaunchMechanism.PENDING_INTENT_BAL
                    )
                } catch (balError: SecurityException) {
                    return LaunchResult.PermissionBlocked(
                        message = "No se pudo abrir en la pantalla del teléfono: ${balError.message ?: balError.javaClass.simpleName}",
                        diagnosticDetail = "pkg=$packageName | display=DEFAULT_DISPLAY | caller=${callerType.label} | Direct=${e.javaClass.simpleName}: ${e.message} | BAL=${balError.javaClass.simpleName}: ${balError.message}",
                        failedPackageName = packageName,
                        canFallbackToPhoneDisplay = false
                    )
                } catch (balOther: Exception) {
                    return LaunchResult.Error(
                        message = "No se pudo abrir en la pantalla del teléfono: ${balOther.localizedMessage ?: "Error"}",
                        diagnosticDetail = "${balOther.javaClass.simpleName}: ${balOther.message}"
                    )
                }
            }
            LaunchResult.PermissionBlocked(
                message = "No se pudo abrir en la pantalla del teléfono: ${e.message ?: e.javaClass.simpleName}",
                diagnosticDetail = "pkg=$packageName | display=DEFAULT_DISPLAY | caller=${callerType.label} | Direct=${e.javaClass.simpleName}: ${e.message}",
                failedPackageName = packageName,
                canFallbackToPhoneDisplay = false
            )
        } catch (_: ActivityNotFoundException) {
            LaunchResult.Error("La aplicación ya no está disponible o fue desinstalada.")
        } catch (e: Exception) {
            LaunchResult.Error(
                message = "Error al abrir en el teléfono: ${e.localizedMessage ?: "Error inesperado"}",
                diagnosticDetail = "${e.javaClass.simpleName}: ${e.message}"
            )
        }
    }

    private fun resolvePreparationError(packageName: String): String {
        return if (packageName.isBlank() || packageName == appContext.packageName) {
            "Paquete de aplicación no válido."
        } else {
            "Esta aplicación no expone una actividad iniciable."
        }
    }

    private fun prepareLaunchContext(
        packageName: String,
        displayInfo: ExternalDisplayInfo,
        profile: WindowSizeProfile,
        callerContext: Context,
        allExternalDisplays: List<ExternalDisplayInfo>,
        trampolineEnabled: Boolean
    ): PreparedLaunch? {
        if (packageName.isBlank() || packageName == appContext.packageName) {
            return null
        }
        val launchIntent = appContext.packageManager.getLaunchIntentForPackage(packageName)
            ?: return null

        launchIntent.flags = LaunchIntentPolicy.computeExternalLaunchFlags(launchIntent.flags)

        val effectiveCaller = (appContext as? OnePlusDeskApp)
            ?.resolveBestLaunchContext(displayInfo.displayId, callerContext)
            ?: callerContext
        val callerType = resolveCallerType(effectiveCaller)
        val bounds = computeWindowBounds(displayInfo, profile)

        val allowedOnPrimary = isActivityStartAllowedOnDisplay(
            callerContext = effectiveCaller,
            displayId = displayInfo.displayId,
            intent = launchIntent
        )
        val normalizedDisplays = if (allExternalDisplays.any { it.displayId == displayInfo.displayId }) {
            allExternalDisplays
        } else {
            listOf(displayInfo) + allExternalDisplays
        }
        val allowedIds = normalizedDisplays
            .mapNotNull { info ->
                val allowed = if (info.displayId == displayInfo.displayId) {
                    allowedOnPrimary
                } else {
                    isActivityStartAllowedOnDisplay(
                        callerContext = effectiveCaller,
                        displayId = info.displayId,
                        intent = launchIntent
                    )
                }
                if (allowed) info.displayId else null
            }
            .toSet()

        val request = LaunchPlanRequest(
            packageName = packageName,
            primaryDisplay = displayInfo,
            allExternalDisplays = normalizedDisplays,
            callerType = callerType,
            hasBounds = true,
            allowedOnPrimaryForApp = allowedOnPrimary,
            allowedDisplayIdsForApp = allowedIds,
            trampolineEnabled = trampolineEnabled
        )
        return PreparedLaunch(
            request = request,
            effectiveCaller = effectiveCaller,
            launchIntent = launchIntent,
            bounds = bounds
        )
    }

    private fun executeSyncStep(
        spec: LaunchAttemptSpec,
        effectiveCaller: Context,
        launchIntent: Intent,
        bounds: Rect
    ): StepOutcome {
        return try {
            when (spec.mechanism) {
                LaunchMechanism.DIRECT_START_ACTIVITY -> {
                    val options = ActivityOptions.makeBasic().apply {
                        launchDisplayId = spec.targetDisplayId
                        if (spec.withBounds) {
                            launchBounds = bounds
                        }
                    }
                    effectiveCaller.startActivity(launchIntent, options.toBundle())
                    StepOutcome.Launched
                }

                LaunchMechanism.PENDING_INTENT_BAL -> {
                    sendWithBalPendingIntent(
                        callerContext = effectiveCaller,
                        launchIntent = launchIntent,
                        targetDisplayId = spec.targetDisplayId,
                        bounds = if (spec.withBounds) bounds else null
                    )
                    StepOutcome.Launched
                }

                LaunchMechanism.TRANSLUCENT_TRAMPOLINE -> {
                    StepOutcome.SecurityBlocked("TrampolineSyncSkipped", "Requiere flujo asíncrono")
                }
            }
        } catch (e: SecurityException) {
            StepOutcome.SecurityBlocked(e.javaClass.simpleName, e.message)
        } catch (e: ActivityNotFoundException) {
            StepOutcome.NotFound(e.message)
        } catch (e: IllegalArgumentException) {
            StepOutcome.InvalidTarget(e.message)
        } catch (e: PendingIntent.CanceledException) {
            StepOutcome.SecurityBlocked(e.javaClass.simpleName, e.message ?: "PendingIntent cancelado por BAL/OS")
        } catch (e: Exception) {
            StepOutcome.Failed("${e.javaClass.simpleName}: ${e.localizedMessage ?: "Error"}")
        }
    }

    private suspend fun executeTrampolineStep(
        spec: LaunchAttemptSpec,
        effectiveCaller: Context,
        launchIntent: Intent,
        targetBounds: Rect?
    ): StepOutcome {
        val requestId = UUID.randomUUID().toString()
        val trampolineIntent = LaunchTrampolineActivity.createIntent(
            context = effectiveCaller,
            requestId = requestId,
            targetIntent = launchIntent,
            targetDisplayId = spec.targetDisplayId,
            targetBounds = targetBounds
        )

        val result = withTimeoutOrNull(TRAMPOLINE_TIMEOUT_MS) {
            suspendCancellableCoroutine<StepOutcome> { continuation ->
                LaunchTrampolineActivity.registerCallback(requestId) { outcome ->
                    if (continuation.isActive) {
                        continuation.resume(outcome)
                    }
                }
                continuation.invokeOnCancellation {
                    LaunchTrampolineActivity.unregisterCallback(requestId)
                }

                val startTrampolineDirectly = {
                    try {
                        val opts = ActivityOptions.makeBasic().apply {
                            launchDisplayId = Display.DEFAULT_DISPLAY
                        }
                        effectiveCaller.startActivity(trampolineIntent, opts.toBundle())
                    } catch (se: SecurityException) {
                        LaunchTrampolineActivity.unregisterCallback(requestId)
                        if (continuation.isActive) {
                            continuation.resume(
                                StepOutcome.SecurityBlocked(se.javaClass.simpleName, se.message)
                            )
                        }
                    } catch (e: Exception) {
                        LaunchTrampolineActivity.unregisterCallback(requestId)
                        if (continuation.isActive) {
                            continuation.resume(
                                StepOutcome.SecurityBlocked(e.javaClass.simpleName, e.message)
                            )
                        }
                    }
                }

                if (resolveCallerType(effectiveCaller) == CallerContextType.SERVICE) {
                    try {
                        sendWithBalPendingIntent(
                            callerContext = effectiveCaller,
                            launchIntent = trampolineIntent,
                            targetDisplayId = Display.DEFAULT_DISPLAY,
                            bounds = null
                        )
                    } catch (_: Exception) {
                        startTrampolineDirectly()
                    }
                } else {
                    startTrampolineDirectly()
                }
            }
        }

        if (result == null) {
            LaunchTrampolineActivity.unregisterCallback(requestId)
            return StepOutcome.SecurityBlocked(
                exceptionClass = "TrampolineTimeout",
                exceptionMessage = "El sistema bloqueó o retrasó LaunchTrampolineActivity (>${TRAMPOLINE_TIMEOUT_MS}ms)"
            )
        }
        return result
    }

    private fun sendWithBalPendingIntent(
        callerContext: Context,
        launchIntent: Intent,
        targetDisplayId: Int,
        bounds: Rect?
    ) {
        val requestCode = pendingIntentCounter.incrementAndGet()
        val creatorOptions = ActivityOptions.makeBasic().apply {
            launchDisplayId = targetDisplayId
            if (bounds != null) {
                launchBounds = bounds
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                setPendingIntentCreatorBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                )
            }
        }
        val senderOptions = ActivityOptions.makeBasic().apply {
            launchDisplayId = targetDisplayId
            if (bounds != null) {
                launchBounds = bounds
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                )
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            callerContext,
            requestCode,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            creatorOptions.toBundle()
        )
        pendingIntent.send(
            callerContext,
            0,
            null,
            null,
            null,
            null,
            senderOptions.toBundle()
        )
    }

    fun computeWindowBounds(
        displayInfo: ExternalDisplayInfo,
        profile: WindowSizeProfile
    ): Rect {
        val density = displayInfo.densityDpi.toFloat() / DisplayMetrics.DENSITY_DEFAULT
        val taskbarHeightPx = (TASKBAR_HEIGHT_DP * density).roundToInt()
        val marginPx = (OUTER_MARGIN_DP * density).roundToInt()
        val splitGapPx = (SPLIT_GAP_DP * density).roundToInt()
        val cascadeStepPx = (CASCADE_STEP_DP * density).roundToInt()

        val screenW = displayInfo.widthPx
        val screenH = displayInfo.heightPx
        val workW = (screenW - marginPx * 2).coerceAtLeast(600)
        val workH = (screenH - taskbarHeightPx - marginPx * 2).coerceAtLeast(400)

        return when (profile) {
            WindowSizeProfile.LEFT_HALF -> {
                val halfW = (workW - splitGapPx) / 2
                Rect(
                    marginPx,
                    marginPx,
                    marginPx + halfW,
                    marginPx + workH
                )
            }

            WindowSizeProfile.RIGHT_HALF -> {
                val halfW = (workW - splitGapPx) / 2
                val left = marginPx + halfW + splitGapPx
                Rect(
                    left,
                    marginPx,
                    (left + halfW).coerceAtMost(screenW - marginPx),
                    marginPx + workH
                )
            }

            WindowSizeProfile.LARGE_SCREEN -> {
                val step = cascadeCounter.getAndIncrement() % CASCADE_STEPS
                val winW = (workW * 0.88f).roundToInt().coerceAtLeast(640)
                val winH = (workH * 0.90f).roundToInt().coerceAtLeast(480)
                val baseLeft = marginPx + ((workW - winW) / 2)
                val baseTop = marginPx + ((workH - winH) / 2)
                val offset = ((step - 2) * (cascadeStepPx * 0.65f)).roundToInt()
                val clampedLeft = (baseLeft + offset)
                    .coerceIn(marginPx, (screenW - marginPx - winW).coerceAtLeast(marginPx))
                val clampedTop = (baseTop + offset)
                    .coerceIn(marginPx, (screenH - taskbarHeightPx - marginPx - winH).coerceAtLeast(marginPx))
                Rect(clampedLeft, clampedTop, clampedLeft + winW, clampedTop + winH)
            }

            WindowSizeProfile.CENTERED -> {
                val step = cascadeCounter.getAndIncrement() % CASCADE_STEPS
                val winW = (workW * 0.64f).roundToInt().coerceAtLeast(560)
                val winH = (workH * 0.76f).roundToInt().coerceAtLeast(440)
                val baseLeft = marginPx + ((workW - winW) / 2) - (cascadeStepPx * 2)
                val baseTop = marginPx + ((workH - winH) / 2) - (cascadeStepPx * 2)
                val targetLeft = baseLeft + (step * cascadeStepPx)
                val targetTop = baseTop + (step * cascadeStepPx)
                val clampedLeft = targetLeft
                    .coerceIn(marginPx, (screenW - marginPx - winW).coerceAtLeast(marginPx))
                val clampedTop = targetTop
                    .coerceIn(marginPx, (screenH - taskbarHeightPx - marginPx - winH).coerceAtLeast(marginPx))
                Rect(clampedLeft, clampedTop, clampedLeft + winW, clampedTop + winH)
            }
        }
    }

    private data class PreparedLaunch(
        val request: LaunchPlanRequest,
        val effectiveCaller: Context,
        val launchIntent: Intent,
        val bounds: Rect
    )

    companion object {
        const val EXTRA_EXTERNAL_DISPLAY_ID = "extra_external_display_id"
        private const val TASKBAR_HEIGHT_DP = 52
        private const val OUTER_MARGIN_DP = 16
        private const val SPLIT_GAP_DP = 10
        private const val CASCADE_STEP_DP = 28
        private const val CASCADE_STEPS = 7
        private const val TRAMPOLINE_TIMEOUT_MS = 1_200L
    }
}
