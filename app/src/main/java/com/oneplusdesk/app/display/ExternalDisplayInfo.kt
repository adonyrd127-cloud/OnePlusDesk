package com.oneplusdesk.app.display

import kotlin.math.roundToInt

data class ExternalDisplayInfo(
    val displayId: Int,
    val name: String,
    val widthPx: Int,
    val heightPx: Int,
    val refreshRate: Float,
    val densityDpi: Int,
    val isPresentation: Boolean,
    val supportsNativeActivities: Boolean = false,
    val displayFlags: Int = 0,
    val displayState: Int = DISPLAY_STATE_ON,
    val isPrivate: Boolean = false,
    val isSecure: Boolean = false,
    val supportsThirdPartyLaunch: Boolean = false
) {
    val resolutionLabel: String
        get() = "$widthPx × $heightPx"

    val refreshRateLabel: String
        get() = "${refreshRate.roundToInt()} Hz"

    val hasSystemDecorations: Boolean
        get() = (displayFlags and FLAG_SHOULD_SHOW_SYSTEM_DECORATIONS) != 0

    val isTrustedDisplay: Boolean
        get() = (displayFlags and FLAG_TRUSTED) != 0

    val allowsContentModeSwitch: Boolean
        get() = (displayFlags and FLAG_ALLOWS_CONTENT_MODE_SWITCH) != 0

    val flagsSummary: String
        get() {
            val active = buildList {
                if (isPresentation || (displayFlags and FLAG_PRESENTATION) != 0) add("PRESENTATION")
                if (isPrivate || (displayFlags and FLAG_PRIVATE) != 0) add("PRIVATE")
                if (isSecure || (displayFlags and FLAG_SECURE) != 0) add("SECURE")
                if ((displayFlags and FLAG_SUPPORTS_PROTECTED_BUFFERS) != 0) add("PROTECTED_BUFFERS")
                if ((displayFlags and FLAG_ROUND) != 0) add("ROUND")
                if ((displayFlags and FLAG_CAN_SHOW_WITH_INSECURE_KEYGUARD) != 0) add("INSECURE_KEYGUARD")
                if (hasSystemDecorations) add("SYSTEM_DECORATIONS")
                if (isTrustedDisplay) add("TRUSTED")
                if ((displayFlags and FLAG_OWN_DISPLAY_GROUP) != 0) add("OWN_DISPLAY_GROUP")
                if ((displayFlags and FLAG_ROTATES_WITH_CONTENT) != 0) add("ROTATES_WITH_CONTENT")
                if (allowsContentModeSwitch) add("CONTENT_MODE_SWITCH")
                val remainingBits = displayFlags and KNOWN_FLAGS_MASK.inv()
                if (remainingBits != 0) {
                    add("UNKNOWN_0x${remainingBits.toUInt().toString(16)}")
                }
            }
            val hex = "0x" + displayFlags.toUInt().toString(16)
            return if (active.isEmpty()) "NONE($hex)" else "${active.joinToString("|")}($hex)"
        }

    val stateLabel: String
        get() = when (displayState) {
            DISPLAY_STATE_UNKNOWN -> "UNKNOWN"
            DISPLAY_STATE_OFF -> "OFF"
            DISPLAY_STATE_ON -> "ON"
            DISPLAY_STATE_DOZE -> "DOZE"
            DISPLAY_STATE_DOZE_SUSPEND -> "DOZE_SUSPEND"
            DISPLAY_STATE_VR -> "VR"
            DISPLAY_STATE_ON_SUSPEND -> "ON_SUSPEND"
            else -> "STATE_$displayState"
        }

    val capabilityBadges: List<String>
        get() = buildList {
            add("ID $displayId")
            add(if (isPresentation || (displayFlags and FLAG_PRESENTATION) != 0) "Presentation" else "No-Pres")
            add(if (isPrivate || (displayFlags and FLAG_PRIVATE) != 0) "Private" else "Public")
            if (isSecure || (displayFlags and FLAG_SECURE) != 0) add("Secure")
            add(if (supportsNativeActivities) "NativeDesktop ✓" else "NativeDesktop ✗")
            add(if (supportsThirdPartyLaunch) "3rdPartyApps ✓" else "3rdPartyApps ✗")
            if (hasSystemDecorations) add("SysDecor ✓")
            if (isTrustedDisplay) add("Trusted")
            if (allowsContentModeSwitch) add("ModeSwitch")
        }

    val diagnosticSummary: String
        get() = "ID=$displayId name=\"$name\" res=$resolutionLabel@$refreshRateLabel state=$stateLabel flags=$flagsSummary native=$supportsNativeActivities thirdParty=$supportsThirdPartyLaunch sysDecor=$hasSystemDecorations trusted=$isTrustedDisplay modeSwitch=$allowsContentModeSwitch"

    fun colorOsModeExplanation(): String {
        return when {
            supportsThirdPartyLaunch -> {
                "La pantalla \"$name\" (ID $displayId) reporta soporte para ventanas externas de apps de terceros (flags=$flagsSummary, sysDecor=$hasSystemDecorations)."
            }

            supportsNativeActivities && !supportsThirdPartyLaunch -> {
                "La pantalla \"$name\" (ID $displayId) permite la actividad nativa de escritorio de OnePlusDesk (native=true), pero ColorOS/Android bloquea apps de terceros con launchDisplayId=$displayId (thirdParty=false, flags=$flagsSummary)."
            }

            !supportsThirdPartyLaunch && !supportsNativeActivities && allowsContentModeSwitch && !hasSystemDecorations -> {
                "Diagnóstico ColorOS 17 ($flagsSummary): el monitor \"$name\" (ID $displayId) está adjunto como pantalla de presentación/espejo con cambio de modo de contenido (TRUSTED + CONTENT_MODE_SWITCH + PRESENTATION, pero SYSTEM_DECORATIONS 0x0040 = false, canHostTasks = false). Por eso ActivityTaskSupervisor.isActivityStartAllowedOnDisplay devuelve false y bloquea cualquier launchDisplayId=$displayId incluso desde una Activity en primer plano. Bajo el SDK público oficial Nivel 1 (sin root, Shizuku ni ADB), abrir APKs de terceros en ventanas del sistema sobre este monitor es imposible mientras el sistema mantenga esta política; usa las herramientas integradas de OnePlusDesk o abre la app Android en el teléfono."
            }

            else -> {
                "La pantalla \"$name\" (ID $displayId) no es elegible para alojar tareas externas (flags=$flagsSummary, native=$supportsNativeActivities, thirdParty=$supportsThirdPartyLaunch, sysDecor=$hasSystemDecorations). Bajo Nivel 1 (SDK público oficial), ColorOS/Android deniega launchDisplayId=$displayId."
            }
        }
    }

    companion object {
        const val FLAG_SUPPORTS_PROTECTED_BUFFERS = 1 shl 0
        const val FLAG_SECURE = 1 shl 1
        const val FLAG_PRIVATE = 1 shl 2
        const val FLAG_PRESENTATION = 1 shl 3
        const val FLAG_ROUND = 1 shl 4
        const val FLAG_CAN_SHOW_WITH_INSECURE_KEYGUARD = 1 shl 5
        const val FLAG_SHOULD_SHOW_SYSTEM_DECORATIONS = 1 shl 6
        const val FLAG_TRUSTED = 1 shl 7
        const val FLAG_OWN_DISPLAY_GROUP = 1 shl 8
        const val FLAG_ROTATES_WITH_CONTENT = 1 shl 14
        const val FLAG_ALLOWS_CONTENT_MODE_SWITCH = 1 shl 15

        const val KNOWN_FLAGS_MASK =
            FLAG_SUPPORTS_PROTECTED_BUFFERS or
                FLAG_SECURE or
                FLAG_PRIVATE or
                FLAG_PRESENTATION or
                FLAG_ROUND or
                FLAG_CAN_SHOW_WITH_INSECURE_KEYGUARD or
                FLAG_SHOULD_SHOW_SYSTEM_DECORATIONS or
                FLAG_TRUSTED or
                FLAG_OWN_DISPLAY_GROUP or
                FLAG_ROTATES_WITH_CONTENT or
                FLAG_ALLOWS_CONTENT_MODE_SWITCH

        const val DISPLAY_STATE_UNKNOWN = 0
        const val DISPLAY_STATE_OFF = 1
        const val DISPLAY_STATE_ON = 2
        const val DISPLAY_STATE_DOZE = 3
        const val DISPLAY_STATE_DOZE_SUSPEND = 4
        const val DISPLAY_STATE_VR = 5
        const val DISPLAY_STATE_ON_SUSPEND = 6
    }
}

object DisplayRanking {

    val comparator: Comparator<ExternalDisplayInfo> =
        compareByDescending<ExternalDisplayInfo> { it.supportsThirdPartyLaunch }
            .thenByDescending { it.supportsNativeActivities }
            .thenByDescending { !it.isPrivate }
            .thenByDescending { it.isPresentation }
            .thenBy { it.displayId }

    fun rankExternalDisplays(displays: List<ExternalDisplayInfo>): List<ExternalDisplayInfo> {
        return displays.sortedWith(comparator)
    }

    fun selectPreferredExternalDisplay(displays: List<ExternalDisplayInfo>): ExternalDisplayInfo? {
        return rankExternalDisplays(displays).firstOrNull()
    }
}
