package com.oneplusdesk.app.display

import com.oneplusdesk.app.data.BlockedLaunchBehavior

enum class CallerContextType(val label: String) {
    ACTIVITY("Activity"),
    SERVICE("Service"),
    APPLICATION("Application"),
    OTHER("Context")
}

enum class LaunchMechanism(val label: String) {
    DIRECT_START_ACTIVITY("Direct"),
    PENDING_INTENT_BAL("PendingIntent+BAL"),
    TRANSLUCENT_TRAMPOLINE("TrampolineActivity")
}

enum class BuiltInAppKind(val id: String, val label: String) {
    BROWSER("browser", "Navegador Web"),
    NOTES("notes", "Bloc de Notas"),
    CALCULATOR("calculator", "Calculadora"),
    FILES("files", "Archivos"),
    DIAGNOSTICS("diagnostics", "Diagnóstico 0x808b")
}

private val NOTES_PACKAGES = setOf(
    "com.oneplus.note",
    "com.coloros.note",
    "com.heytap.note",
    "com.oplus.note",
    "com.google.android.keep",
    "com.microsoft.office.onenote",
    "com.evernote",
    "com.samsung.android.app.notes",
    "com.miui.notes",
    "md.obsidian",
    "com.automattic.simplenote",
    "notion.id"
)

private val BROWSER_PACKAGES = setOf(
    "com.android.chrome",
    "com.chrome.beta",
    "com.chrome.dev",
    "com.chrome.canary",
    "com.heytap.browser",
    "com.coloros.browser",
    "com.oplus.browser",
    "com.oneplus.browser",
    "org.mozilla.firefox",
    "org.mozilla.fenix",
    "org.mozilla.firefox_beta",
    "org.mozilla.focus",
    "com.microsoft.emmx",
    "com.opera.browser",
    "com.opera.mini.native",
    "com.opera.gx",
    "com.brave.browser",
    "com.vivaldi.browser",
    "com.duckduckgo.mobile.android",
    "com.sec.android.app.sbrowser",
    "com.kiwibrowser.browser"
)

private val CALCULATOR_PACKAGES = setOf(
    "com.oneplus.calculator",
    "com.coloros.calculator",
    "com.oplus.calculator",
    "com.google.android.calculator",
    "com.android.calculator2",
    "com.sec.android.app.popupcalculator",
    "com.miui.calculator"
)

private val FILES_PACKAGES = setOf(
    "com.oneplus.filemanager",
    "com.coloros.filemanager",
    "com.oplus.filemanager",
    "com.google.android.apps.nbu.files",
    "com.google.android.documentsui",
    "com.android.documentsui",
    "com.sec.android.app.myfiles",
    "com.mi.android.globalfileexplorer",
    "pl.solidexplorer2",
    "com.alphainventor.filemanager"
)

fun resolveEquivalentBuiltInApp(packageName: String): BuiltInAppKind? {
    val normalized = packageName.trim().lowercase()
    if (normalized.isEmpty()) return null
    return when (normalized) {
        in NOTES_PACKAGES -> BuiltInAppKind.NOTES
        in BROWSER_PACKAGES -> BuiltInAppKind.BROWSER
        in CALCULATOR_PACKAGES -> BuiltInAppKind.CALCULATOR
        in FILES_PACKAGES -> BuiltInAppKind.FILES
        else -> null
    }
}

data class LaunchAttemptSpec(
    val stepIndex: Int,
    val targetDisplayId: Int,
    val targetDisplayName: String,
    val withBounds: Boolean,
    val mechanism: LaunchMechanism,
    val isAlternateDisplay: Boolean = false
) {
    fun describe(): String {
        val altTag = if (isAlternateDisplay) " [alt]" else ""
        return "#$stepIndex ${mechanism.label}(display=$targetDisplayId, bounds=$withBounds)$altTag"
    }
}

data class LaunchPlanRequest(
    val packageName: String,
    val primaryDisplay: ExternalDisplayInfo,
    val allExternalDisplays: List<ExternalDisplayInfo>,
    val callerType: CallerContextType,
    val hasBounds: Boolean,
    val allowedOnPrimaryForApp: Boolean,
    val allowedDisplayIdsForApp: Set<Int>,
    val trampolineEnabled: Boolean = true
)

sealed class StepOutcome {
    data object Launched : StepOutcome()
    data class SecurityBlocked(
        val exceptionClass: String,
        val exceptionMessage: String?
    ) : StepOutcome()
    data class NotFound(val detail: String? = null) : StepOutcome()
    data class InvalidTarget(val detail: String? = null) : StepOutcome()
    data class Failed(val detail: String? = null) : StepOutcome()
}

sealed class LaunchResult {
    data class Success(
        val launchedDisplayId: Int = 0,
        val launchedDisplayName: String = "",
        val usedAlternateDisplay: Boolean = false,
        val usedDefaultDisplayFallback: Boolean = false,
        val mechanismUsed: LaunchMechanism = LaunchMechanism.DIRECT_START_ACTIVITY
    ) : LaunchResult()

    data class PermissionBlocked(
        val message: String,
        val diagnosticDetail: String = "",
        val failedPackageName: String = "",
        val canFallbackToPhoneDisplay: Boolean = true,
        val alternateDisplay: ExternalDisplayInfo? = null,
        val equivalentBuiltInApp: BuiltInAppKind? = resolveEquivalentBuiltInApp(failedPackageName),
        val blockedDisplay: ExternalDisplayInfo? = null,
        val colorOsExplanation: String = ""
    ) : LaunchResult()

    data class Error(
        val message: String,
        val diagnosticDetail: String? = null
    ) : LaunchResult()
}

sealed class BlockedLaunchAction {
    data class OpenBuiltInApp(
        val kind: BuiltInAppKind,
        val blocked: LaunchResult.PermissionBlocked
    ) : BlockedLaunchAction()

    data class OpenOnPhone(
        val packageName: String,
        val blocked: LaunchResult.PermissionBlocked
    ) : BlockedLaunchAction()

    data class ShowBanner(
        val blocked: LaunchResult.PermissionBlocked
    ) : BlockedLaunchAction()
}

fun resolveBlockedLaunchAction(
    blocked: LaunchResult.PermissionBlocked,
    behavior: BlockedLaunchBehavior
): BlockedLaunchAction {
    return when (behavior) {
        BlockedLaunchBehavior.ASK_WITH_BANNER -> BlockedLaunchAction.ShowBanner(blocked)

        BlockedLaunchBehavior.PREFER_BUILTIN_APP -> {
            val equivalent = blocked.equivalentBuiltInApp
            if (equivalent != null) {
                BlockedLaunchAction.OpenBuiltInApp(equivalent, blocked)
            } else {
                BlockedLaunchAction.ShowBanner(blocked)
            }
        }

        BlockedLaunchBehavior.OPEN_ON_PHONE -> {
            if (blocked.canFallbackToPhoneDisplay && blocked.failedPackageName.isNotBlank()) {
                BlockedLaunchAction.OpenOnPhone(blocked.failedPackageName, blocked)
            } else {
                BlockedLaunchAction.ShowBanner(blocked)
            }
        }
    }
}

data class AttemptFailureRecord(
    val spec: LaunchAttemptSpec,
    val exceptionClass: String,
    val exceptionMessage: String?
) {
    fun format(): String {
        val msg = exceptionMessage?.takeIf { it.isNotBlank() } ?: "<sin mensaje>"
        return "${spec.describe()} -> $exceptionClass: $msg"
    }
}

/**
 * Pure-Kotlin mirror of Android Intent flag bit operations used for external-display app launches,
 * enabling strict JUnit 4 verification without Robolectric.
 */
object LaunchIntentPolicy {
    const val FLAG_GRANT_READ_URI_PERMISSION = 0x00000001
    const val FLAG_GRANT_WRITE_URI_PERMISSION = 0x00000002
    const val FLAG_ACTIVITY_MULTIPLE_TASK = 0x08000000
    const val FLAG_ACTIVITY_NEW_TASK = 0x10000000

    fun computeExternalLaunchFlags(existingFlags: Int): Int {
        val stripped = existingFlags and
            (FLAG_GRANT_READ_URI_PERMISSION or FLAG_GRANT_WRITE_URI_PERMISSION).inv()
        return stripped or FLAG_ACTIVITY_NEW_TASK or FLAG_ACTIVITY_MULTIPLE_TASK
    }
}

object LaunchAttemptPlanner {

    fun buildPlan(request: LaunchPlanRequest): List<LaunchAttemptSpec> {
        val attempts = mutableListOf<LaunchAttemptSpec>()
        var step = 1
        val primary = request.primaryDisplay

        // 1. Direct startActivity with launchBounds (when bounds provided)
        if (request.hasBounds) {
            attempts.add(
                LaunchAttemptSpec(
                    stepIndex = step++,
                    targetDisplayId = primary.displayId,
                    targetDisplayName = primary.name,
                    withBounds = true,
                    mechanism = LaunchMechanism.DIRECT_START_ACTIVITY
                )
            )
        }

        // 2. Direct startActivity without launchBounds
        attempts.add(
            LaunchAttemptSpec(
                stepIndex = step++,
                targetDisplayId = primary.displayId,
                targetDisplayName = primary.name,
                withBounds = false,
                mechanism = LaunchMechanism.DIRECT_START_ACTIVITY
            )
        )

        // 3 & 4. Non-Activity caller BAL opt-in PendingIntent + translucent trampoline Activity
        if (request.callerType != CallerContextType.ACTIVITY) {
            if (request.callerType == CallerContextType.SERVICE) {
                // Service overlay callers (e.g. DesktopOverlayService with TYPE_APPLICATION_OVERLAY)
                // hold an active BAL exemption, so try PendingIntent+BAL before trampoline.
                if (request.hasBounds) {
                    attempts.add(
                        LaunchAttemptSpec(
                            stepIndex = step++,
                            targetDisplayId = primary.displayId,
                            targetDisplayName = primary.name,
                            withBounds = true,
                            mechanism = LaunchMechanism.PENDING_INTENT_BAL
                        )
                    )
                }
                attempts.add(
                    LaunchAttemptSpec(
                        stepIndex = step++,
                        targetDisplayId = primary.displayId,
                        targetDisplayName = primary.name,
                        withBounds = false,
                        mechanism = LaunchMechanism.PENDING_INTENT_BAL
                    )
                )
                if (request.trampolineEnabled) {
                    attempts.add(
                        LaunchAttemptSpec(
                            stepIndex = step++,
                            targetDisplayId = primary.displayId,
                            targetDisplayName = primary.name,
                            withBounds = false,
                            mechanism = LaunchMechanism.TRANSLUCENT_TRAMPOLINE
                        )
                    )
                }
            } else {
                // Application / generic Context callers lack a Service overlay BAL exemption;
                // PendingIntent.send(...) can silently abort (START_ABORTED) without throwing
                // SecurityException, so try the verifiable translucent trampoline first when enabled.
                if (request.trampolineEnabled) {
                    attempts.add(
                        LaunchAttemptSpec(
                            stepIndex = step++,
                            targetDisplayId = primary.displayId,
                            targetDisplayName = primary.name,
                            withBounds = false,
                            mechanism = LaunchMechanism.TRANSLUCENT_TRAMPOLINE
                        )
                    )
                }
                if (request.hasBounds) {
                    attempts.add(
                        LaunchAttemptSpec(
                            stepIndex = step++,
                            targetDisplayId = primary.displayId,
                            targetDisplayName = primary.name,
                            withBounds = true,
                            mechanism = LaunchMechanism.PENDING_INTENT_BAL
                        )
                    )
                }
                attempts.add(
                    LaunchAttemptSpec(
                        stepIndex = step++,
                        targetDisplayId = primary.displayId,
                        targetDisplayName = primary.name,
                        withBounds = false,
                        mechanism = LaunchMechanism.PENDING_INTENT_BAL
                    )
                )
            }
        }

        // 5. Alternate connected external display(s) that report launch eligibility
        val eligibleAlternates = DisplayRanking.rankExternalDisplays(
            request.allExternalDisplays.filter {
                it.displayId != primary.displayId && it.displayId in request.allowedDisplayIdsForApp
            }
        )
        for (alt in eligibleAlternates) {
            attempts.add(
                LaunchAttemptSpec(
                    stepIndex = step++,
                    targetDisplayId = alt.displayId,
                    targetDisplayName = alt.name,
                    withBounds = false,
                    mechanism = LaunchMechanism.DIRECT_START_ACTIVITY,
                    isAlternateDisplay = true
                )
            )
            if (request.callerType != CallerContextType.ACTIVITY) {
                attempts.add(
                    LaunchAttemptSpec(
                        stepIndex = step++,
                        targetDisplayId = alt.displayId,
                        targetDisplayName = alt.name,
                        withBounds = false,
                        mechanism = LaunchMechanism.PENDING_INTENT_BAL,
                        isAlternateDisplay = true
                    )
                )
            }
        }

        return attempts
    }

    fun selectAlternateDisplay(
        primaryDisplayId: Int,
        allExternalDisplays: List<ExternalDisplayInfo>,
        allowedDisplayIdsForApp: Set<Int>
    ): ExternalDisplayInfo? {
        val others = DisplayRanking.rankExternalDisplays(
            allExternalDisplays.filter { it.displayId != primaryDisplayId }
        )
        return others.firstOrNull { it.displayId in allowedDisplayIdsForApp }
            ?: others.firstOrNull()
    }

    fun buildPermissionBlockedResult(
        request: LaunchPlanRequest,
        failures: List<AttemptFailureRecord>
    ): LaunchResult.PermissionBlocked {
        val primary = request.primaryDisplay
        val lastFailure = failures.lastOrNull()
        val conciseOsReason = lastFailure?.exceptionMessage
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: lastFailure?.exceptionClass
            ?: "SecurityException"

        val message = buildString {
            append("ColorOS/Android bloqueó abrir ventanas en ${primary.name} (ID ${primary.displayId}).")
            if (!request.allowedOnPrimaryForApp) {
                append(" El sistema reportó pantalla no elegible para apps externas.")
            }
            append(" Motivo: $conciseOsReason")
        }

        val trace = failures.joinToString(separator = " ; ") { it.format() }
        val diagnosticDetail = buildString {
            append("pkg=${request.packageName}")
            append(" | caller=${request.callerType.label}")
            append(" | allowedForApp=${request.allowedOnPrimaryForApp}")
            append(" | display={${primary.diagnosticSummary}}")
            append(" | attempts=[$trace]")
        }

        val alternateDisplay = selectAlternateDisplay(
            primaryDisplayId = primary.displayId,
            allExternalDisplays = request.allExternalDisplays,
            allowedDisplayIdsForApp = request.allowedDisplayIdsForApp
        )

        return LaunchResult.PermissionBlocked(
            message = message,
            diagnosticDetail = diagnosticDetail,
            failedPackageName = request.packageName,
            canFallbackToPhoneDisplay = true,
            alternateDisplay = alternateDisplay,
            equivalentBuiltInApp = resolveEquivalentBuiltInApp(request.packageName),
            blockedDisplay = primary,
            colorOsExplanation = primary.colorOsModeExplanation()
        )
    }
}

object LaunchPlanExecutor {

    inline fun executePlan(
        request: LaunchPlanRequest,
        runStep: (LaunchAttemptSpec) -> StepOutcome
    ): LaunchResult {
        val plan = LaunchAttemptPlanner.buildPlan(request)
        val failures = mutableListOf<AttemptFailureRecord>()
        var sawSecurityBlock = false
        var sawFailed = false
        var lastFailedDetail: String? = null

        for (spec in plan) {
            when (val outcome = runStep(spec)) {
                is StepOutcome.Launched -> {
                    return LaunchResult.Success(
                        launchedDisplayId = spec.targetDisplayId,
                        launchedDisplayName = spec.targetDisplayName,
                        usedAlternateDisplay = spec.isAlternateDisplay,
                        usedDefaultDisplayFallback = false,
                        mechanismUsed = spec.mechanism
                    )
                }

                is StepOutcome.SecurityBlocked -> {
                    sawSecurityBlock = true
                    failures.add(
                        AttemptFailureRecord(
                            spec = spec,
                            exceptionClass = outcome.exceptionClass,
                            exceptionMessage = outcome.exceptionMessage
                        )
                    )
                }

                is StepOutcome.NotFound -> {
                    return LaunchResult.Error(
                        message = "La aplicación ya no está disponible o fue desinstalada.",
                        diagnosticDetail = outcome.detail
                    )
                }

                is StepOutcome.InvalidTarget -> {
                    if (!spec.isAlternateDisplay) {
                        return LaunchResult.Error(
                            message = "La pantalla externa ya no está disponible (ID ${spec.targetDisplayId}).",
                            diagnosticDetail = outcome.detail
                        )
                    }
                    failures.add(
                        AttemptFailureRecord(
                            spec = spec,
                            exceptionClass = "IllegalArgumentException",
                            exceptionMessage = outcome.detail
                        )
                    )
                }

                is StepOutcome.Failed -> {
                    sawFailed = true
                    lastFailedDetail = outcome.detail
                    failures.add(
                        AttemptFailureRecord(
                            spec = spec,
                            exceptionClass = "Failed",
                            exceptionMessage = outcome.detail
                        )
                    )
                }
            }
        }

        if (!sawSecurityBlock && sawFailed) {
            val trace = failures.joinToString(separator = " ; ") { it.format() }
            return LaunchResult.Error(
                message = "No se pudo abrir la aplicación: ${lastFailedDetail ?: "Error inesperado"}",
                diagnosticDetail = "pkg=${request.packageName} | caller=${request.callerType.label} | attempts=[$trace]"
            )
        }

        return LaunchAttemptPlanner.buildPermissionBlockedResult(request, failures)
    }
}
