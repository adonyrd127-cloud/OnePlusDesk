package com.oneplusdesk.app.viewmodel

import android.app.Activity
import android.app.Application
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.oneplusdesk.app.OnePlusDeskApp
import com.oneplusdesk.app.data.BlockedLaunchBehavior
import com.oneplusdesk.app.data.DeskPreferences
import com.oneplusdesk.app.data.DesktopWebAppCatalog
import com.oneplusdesk.app.data.WallpaperPreset
import com.oneplusdesk.app.display.ExternalDisplayInfo
import com.oneplusdesk.app.display.LaunchResult
import com.oneplusdesk.app.display.WindowSizeProfile
import com.oneplusdesk.app.service.DesktopOverlayService
import com.oneplusdesk.app.service.NotificationRepository
import com.oneplusdesk.app.ui.phone.HomeRoleBridge
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PhoneViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as OnePlusDeskApp
    private val preferencesRepository = app.preferencesRepository
    private val displayMonitor = app.displayMonitor
    private val appLauncher = app.appLauncher

    val iconCache = app.iconCache

    val externalDisplays: StateFlow<List<ExternalDisplayInfo>> = displayMonitor.externalDisplays
    val externalDisplay: StateFlow<ExternalDisplayInfo?> = displayMonitor.externalDisplay

    val preferences: StateFlow<DeskPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DeskPreferences()
        )

    private val _isNotificationAccessGranted = MutableStateFlow(
        NotificationRepository.isNotificationAccessGranted(application)
    )
    val isNotificationAccessGranted: StateFlow<Boolean> =
        _isNotificationAccessGranted.asStateFlow()

    private val _isOverlayPermissionGranted = MutableStateFlow(
        Settings.canDrawOverlays(application)
    )
    val isOverlayPermissionGranted: StateFlow<Boolean> =
        _isOverlayPermissionGranted.asStateFlow()

    private val _isHomeBridgeEnabled = MutableStateFlow(
        HomeRoleBridge.isHomeBridgeEnabled(application)
    )
    val isHomeBridgeEnabled: StateFlow<Boolean> = _isHomeBridgeEnabled.asStateFlow()

    private val _isDefaultHomeRoleHeld = MutableStateFlow(
        HomeRoleBridge.isDefaultHomeRoleHeld(application)
    )
    val isDefaultHomeRoleHeld: StateFlow<Boolean> = _isDefaultHomeRoleHeld.asStateFlow()

    private val _localPresentationCount = MutableStateFlow(0)

    val activeExternalCount: StateFlow<Int> = combine(
        DesktopOverlayService.activeMonitorCount,
        _localPresentationCount
    ) { serviceCount, localCount ->
        maxOf(serviceCount, localCount)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0
    )

    val isPersistentServiceRunning: StateFlow<Boolean> = DesktopOverlayService.isRunning
    val serviceLastError: StateFlow<String?> = DesktopOverlayService.lastError

    private val _manualDesktopBlockedReason = MutableStateFlow<String?>(null)
    val nativeDesktopBlockedReason: StateFlow<String?> = combine(
        _manualDesktopBlockedReason,
        app.lastDesktopLaunchDiagnostic
    ) { manual, auto ->
        manual ?: auto
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null
    )

    private val _isPointerCaptured = MutableStateFlow(false)
    val isPointerCaptured: StateFlow<Boolean> = _isPointerCaptured.asStateFlow()

    fun setPointerCaptured(captured: Boolean) {
        _isPointerCaptured.value = captured
    }

    fun emitMessage(message: String) {
        _events.tryEmit(message)
    }

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            displayMonitor.externalDisplays.collect { displays ->
                if (displays.isEmpty()) {
                    _manualDesktopBlockedReason.value = null
                    app.setDesktopLaunchDiagnostic(null)
                }
            }
        }
    }

    fun refreshStatus() {
        _manualDesktopBlockedReason.value = null
        val displays = displayMonitor.refreshAllDisplays()
        if (displays.isEmpty()) {
            app.setDesktopLaunchDiagnostic(null)
        }
        _isNotificationAccessGranted.value =
            NotificationRepository.isNotificationAccessGranted(getApplication())
        _isOverlayPermissionGranted.value =
            Settings.canDrawOverlays(getApplication())
        _isHomeBridgeEnabled.value =
            HomeRoleBridge.isHomeBridgeEnabled(getApplication())
        _isDefaultHomeRoleHeld.value =
            HomeRoleBridge.isDefaultHomeRoleHeld(getApplication())
    }

    fun setHomeBridgeEnabled(enabled: Boolean) {
        HomeRoleBridge.setHomeBridgeEnabled(getApplication(), enabled)
        _isHomeBridgeEnabled.value = HomeRoleBridge.isHomeBridgeEnabled(getApplication())
        _isDefaultHomeRoleHeld.value = HomeRoleBridge.isDefaultHomeRoleHeld(getApplication())
        if (enabled) {
            _events.tryEmit(
                "Puente Home activado. Ahora puedes elegir OnePlusDesk en 'App de inicio' sin perder tu launcher de OnePlus."
            )
        } else {
            _events.tryEmit("Puente Home desactivado. Tu teléfono vuelve directamente a su launcher predeterminado.")
        }
    }

    fun setLocalPresentationCount(count: Int) {
        _localPresentationCount.value = count
    }

    /**
     * Launches OnePlusDesk ONLY on external monitors — NEVER hijacks the phone screen.
     * 1. If OxygenOS allows native external display activities: launches DesktopActivity on the
     *    external monitor (and DesktopActivity extends onto any additional external monitor).
     * 2. Otherwise, if 'Display over other apps' is granted: starts DesktopOverlayService so
     *    ALL external monitors stay running OnePlusDesk even while you press Home and use your
     *    phone completely normally.
     * 3. Otherwise: projects onto all external monitors via MainActivity while keeping the phone
     *    panel normal and inviting the user to grant overlay permission for background phone use.
     */
    fun launchDesktopOnExternalMonitors(
        hostActivity: Activity,
        onLaunchActivityHostedPresentation: (List<ExternalDisplayInfo>) -> Int
    ) {
        val displays = displayMonitor.refreshAllDisplays()
        val primary = displays.firstOrNull()
        if (primary == null) {
            _events.tryEmit("No se detectó ningún monitor externo conectado por USB-C / HDMI.")
            return
        }

        // 1. Try native external-display Activity launch (completely independent from phone)
        if (primary.supportsNativeActivities) {
            when (val result = appLauncher.launchDesktop(primary, callerContext = hostActivity)) {
                is LaunchResult.Success -> {
                    _manualDesktopBlockedReason.value = null
                    app.setDesktopLaunchDiagnostic(null)
                    _events.tryEmit(
                        "OnePlusDesk iniciado en modo nativo en ${primary.name}. Tu celular sigue libre."
                    )
                    return
                }

                is LaunchResult.PermissionBlocked -> {
                    val reason = "${result.message}\n${result.diagnosticDetail}"
                    _manualDesktopBlockedReason.value = reason
                    app.setDesktopLaunchDiagnostic(reason)
                }

                is LaunchResult.Error -> {
                    val reason = result.diagnosticDetail ?: result.message
                    _manualDesktopBlockedReason.value = reason
                    app.setDesktopLaunchDiagnostic(reason)
                }
            }
        } else {
            val reason = buildString {
                append("Modo Presentación/Overlay activo porque ${primary.name} (ID ${primary.displayId}) reportó isActivityStartAllowedOnDisplay=false (flags=${primary.flagsSummary}, 3rdPartyApps=${primary.supportsThirdPartyLaunch}).")
                append("\n")
                append(primary.colorOsModeExplanation())
            }
            _manualDesktopBlockedReason.value = reason
            app.setDesktopLaunchDiagnostic(reason)
        }

        // 2. Persistent background service projection on ALL external monitors (phone stays 100% free!)
        if (Settings.canDrawOverlays(hostActivity)) {
            DesktopOverlayService.start(hostActivity)
            val label = if (displays.size == 1) primary.name else "${displays.size} monitores externos"
            _events.tryEmit(
                "OnePlusDesk activo en $label. Puedes minimizar y seguir usando tu celular normalmente."
            )
            return
        }

        // 3. Activity-hosted Presentation on ALL external monitors (without hijacking phone screen)
        val count = onLaunchActivityHostedPresentation(displays)
        if (count > 0) {
            _events.tryEmit(
                "Escritorio proyectado en $count monitor(es). Activa 'Mostrar sobre otras apps' para poder salir de esta pantalla y usar tu celular libremente."
            )
        } else {
            _events.tryEmit("No se pudo iniciar la proyección en el monitor externo.")
        }
    }

    fun setAutoLaunchOnConnect(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoLaunchOnConnect(enabled)
        }
    }

    fun setDefaultWindowProfile(profile: WindowSizeProfile) {
        viewModelScope.launch {
            preferencesRepository.setDefaultWindowProfile(profile)
        }
    }

    fun setBlockedLaunchBehavior(behavior: BlockedLaunchBehavior) {
        viewModelScope.launch {
            preferencesRepository.setBlockedLaunchBehavior(behavior)
        }
    }

    fun selectWallpaperPreset(preset: WallpaperPreset) {
        viewModelScope.launch {
            preferencesRepository.setWallpaperPreset(preset)
        }
    }

    fun selectCustomWallpaper(uriString: String) {
        viewModelScope.launch {
            preferencesRepository.setCustomWallpaperUri(uriString)
            _events.tryEmit("Fondo de pantalla personalizado guardado.")
        }
    }

    fun addCustomWebApp(name: String, rawUrl: String): Boolean {
        val sanitized = DesktopWebAppCatalog.sanitizeCustomWebApp(name, rawUrl)
        if (sanitized == null) {
            _events.tryEmit("URL o nombre no válidos. Usa un dominio como notion.so o https://...")
            return false
        }
        viewModelScope.launch {
            preferencesRepository.addCustomWebApp(sanitized)
            _events.tryEmit("Web App «${sanitized.name}» añadida al escritorio.")
        }
        return true
    }

    fun removeCustomWebApp(id: String) {
        viewModelScope.launch {
            preferencesRepository.removeCustomWebApp(id)
        }
    }

    fun setLinkedFilesTreeUri(uriString: String?) {
        viewModelScope.launch {
            preferencesRepository.setLinkedFilesTreeUri(uriString)
            if (uriString != null) {
                _events.tryEmit("Carpeta vinculada al explorador de archivos del escritorio.")
            } else {
                _events.tryEmit("Carpeta desvinculada.")
            }
        }
    }
}
