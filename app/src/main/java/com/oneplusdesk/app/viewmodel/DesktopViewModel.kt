package com.oneplusdesk.app.viewmodel

import android.app.Application
import android.content.Context
import android.view.Display
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.oneplusdesk.app.OnePlusDeskApp
import com.oneplusdesk.app.data.AppInfo
import com.oneplusdesk.app.data.BlockedLaunchBehavior
import com.oneplusdesk.app.data.DesktopWebApp
import com.oneplusdesk.app.data.DesktopWebAppCatalog
import com.oneplusdesk.app.data.WallpaperPreset
import com.oneplusdesk.app.data.WallpaperSelection
import com.oneplusdesk.app.display.BlockedLaunchAction
import com.oneplusdesk.app.display.BuiltInAppKind
import com.oneplusdesk.app.display.DesktopKeyAction
import com.oneplusdesk.app.display.DesktopKeyRouter
import com.oneplusdesk.app.display.DesktopWindowKeyListener
import com.oneplusdesk.app.display.ExternalDisplayInfo
import com.oneplusdesk.app.display.KeyRouteDecision
import com.oneplusdesk.app.display.KeyRouteOverlayMode
import com.oneplusdesk.app.display.LaunchResult
import com.oneplusdesk.app.display.OverlayFocusCoordinator
import com.oneplusdesk.app.display.WindowSizeProfile
import com.oneplusdesk.app.display.resolveBlockedLaunchAction
import com.oneplusdesk.app.service.DesktopNotificationItem
import com.oneplusdesk.app.service.NotificationRepository
import com.oneplusdesk.app.service.SystemStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class DesktopOverlay {
    NONE,
    START_MENU,
    NOTIFICATIONS,
    VOLUME,
    WALLPAPER_PICKER
}

data class DesktopFeedbackBanner(
    val message: String,
    val diagnosticDetail: String? = null,
    val failedPackageName: String? = null,
    val canFallbackToPhoneDisplay: Boolean = false,
    val alternateDisplay: ExternalDisplayInfo? = null,
    val isError: Boolean = false,
    val equivalentBuiltInApp: BuiltInAppKind? = null,
    val retryDisplay: ExternalDisplayInfo? = null,
    val colorOsExplanation: String? = null
)

data class DesktopUiState(
    val installedApps: List<AppInfo> = emptyList(),
    val filteredApps: List<AppInfo> = emptyList(),
    val pinnedTaskbarApps: List<AppInfo> = emptyList(),
    val desktopShortcutApps: List<AppInfo> = emptyList(),
    val pinnedPackageSet: Set<String> = emptySet(),
    val desktopShortcutPackageSet: Set<String> = emptySet(),
    val searchQuery: String = "",
    val wallpaper: WallpaperSelection = WallpaperSelection(),
    val defaultWindowProfile: WindowSizeProfile = WindowSizeProfile.CENTERED,
    val blockedLaunchBehavior: BlockedLaunchBehavior = BlockedLaunchBehavior.PREFER_BUILTIN_APP,
    val webApps: List<DesktopWebApp> = DesktopWebAppCatalog.DEFAULT_WEB_APPS,
    val linkedFilesTreeUri: String? = null,
    val notifications: List<DesktopNotificationItem> = emptyList(),
    val isNotificationAccessGranted: Boolean = false,
    val systemStatus: SystemStatus = SystemStatus(),
    val externalDisplay: ExternalDisplayInfo? = null,
    val activeOverlay: DesktopOverlay = DesktopOverlay.NONE,
    val feedbackBanner: DesktopFeedbackBanner? = null,
    val lastLaunchDiagnostic: String? = null
)

class DesktopViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as OnePlusDeskApp
    private val preferencesRepository = app.preferencesRepository
    private val appRepository = app.appRepository
    private val displayMonitor = app.displayMonitor
    private val appLauncher = app.appLauncher
    private val systemStatusMonitor = app.systemStatusMonitor

    val iconCache = app.iconCache

    private val _searchQuery = MutableStateFlow("")
    private val _activeOverlay = MutableStateFlow(DesktopOverlay.NONE)
    private val _feedbackBanner = MutableStateFlow<DesktopFeedbackBanner?>(null)
    private val _lastLaunchDiagnostic = MutableStateFlow<String?>(null)
    private val _notificationAccessGranted = MutableStateFlow(
        NotificationRepository.isNotificationAccessGranted(application)
    )
    private val _hostDisplayId = MutableStateFlow(Display.INVALID_DISPLAY)
    val hostDisplayId: StateFlow<Int> = _hostDisplayId.asStateFlow()

    private val _builtInAppRequests = MutableSharedFlow<BuiltInAppKind>(extraBufferCapacity = 8)
    val builtInAppRequests: SharedFlow<BuiltInAppKind> = _builtInAppRequests.asSharedFlow()
    var builtInAppHandler: ((BuiltInAppKind) -> Boolean)? = null
    var webAppHandler: ((DesktopWebApp) -> Boolean)? = null

    private val focusCoordinator = OverlayFocusCoordinator()
    private val _hasFocusTokens = MutableStateFlow(false)
    val overlayWindowFocusable: StateFlow<Boolean> = combine(
        _hasFocusTokens,
        app.isPointerCaptureActive
    ) { hasTokens, pointerCaptured ->
        hasTokens && !pointerCaptured
    }.distinctUntilChanged().stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = false
    )

    private var activeKeyListenerOwnerId: String? = null
    private var activeWindowKeyListener: DesktopWindowKeyListener? = null
    private var bannerAutoDismissJob: Job? = null

    // Pre-computed on Dispatchers.Default so battery/volume/notification updates never re-index apps
    private val computedCoreFlow = combine(
        appRepository.installedApps,
        preferencesRepository.preferencesFlow,
        _searchQuery,
        displayMonitor.externalDisplay
    ) { apps, prefs, query, extDisplay ->
        val appByPkg = apps.associateBy { it.packageName }
        val pinnedApps = prefs.pinnedTaskbarPackages.mapNotNull { appByPkg[it] }
        val desktopShortcuts = prefs.desktopShortcutPackages.mapNotNull { appByPkg[it] }
        val trimmedQuery = query.trim()
        val filtered = if (trimmedQuery.isEmpty()) {
            apps
        } else {
            apps.filter {
                it.label.contains(trimmedQuery, ignoreCase = true) ||
                    it.packageName.contains(trimmedQuery, ignoreCase = true)
            }
        }
        ComputedCoreData(
            installedApps = apps,
            filteredApps = filtered,
            pinnedTaskbarApps = pinnedApps,
            desktopShortcutApps = desktopShortcuts,
            pinnedPackageSet = prefs.pinnedTaskbarPackages.toSet(),
            desktopShortcutPackageSet = prefs.desktopShortcutPackages.toSet(),
            searchQuery = query,
            wallpaper = prefs.wallpaper,
            defaultWindowProfile = prefs.defaultWindowProfile,
            blockedLaunchBehavior = prefs.blockedLaunchBehavior,
            webApps = DesktopWebAppCatalog.DEFAULT_WEB_APPS + prefs.customWebApps,
            linkedFilesTreeUri = prefs.linkedFilesTreeUri,
            externalDisplay = extDisplay
        )
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

    private val bannerStateFlow = combine(
        _feedbackBanner,
        _lastLaunchDiagnostic
    ) { banner, diagnostic ->
        banner to diagnostic
    }.distinctUntilChanged()

    private val systemDataFlow = combine(
        NotificationRepository.notifications,
        _notificationAccessGranted,
        systemStatusMonitor.status,
        _activeOverlay,
        bannerStateFlow
    ) { notifications, accessGranted, sysStatus, overlay, (banner, diagnostic) ->
        SystemDesktopData(notifications, accessGranted, sysStatus, overlay, banner, diagnostic)
    }.distinctUntilChanged()

    val uiState: StateFlow<DesktopUiState> = combine(computedCoreFlow, systemDataFlow) { core, sys ->
        DesktopUiState(
            installedApps = core.installedApps,
            filteredApps = core.filteredApps,
            pinnedTaskbarApps = core.pinnedTaskbarApps,
            desktopShortcutApps = core.desktopShortcutApps,
            pinnedPackageSet = core.pinnedPackageSet,
            desktopShortcutPackageSet = core.desktopShortcutPackageSet,
            searchQuery = core.searchQuery,
            wallpaper = core.wallpaper,
            defaultWindowProfile = core.defaultWindowProfile,
            blockedLaunchBehavior = core.blockedLaunchBehavior,
            webApps = core.webApps,
            linkedFilesTreeUri = core.linkedFilesTreeUri,
            notifications = sys.notifications,
            isNotificationAccessGranted = sys.accessGranted,
            systemStatus = sys.systemStatus,
            externalDisplay = core.externalDisplay,
            activeOverlay = sys.overlay,
            feedbackBanner = sys.banner,
            lastLaunchDiagnostic = sys.lastLaunchDiagnostic
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DesktopUiState()
    )

    fun bindHostDisplay(displayId: Int) {
        _hostDisplayId.value = displayId
        systemStatusMonitor.start()
        refreshDesktopState()
    }

    fun updateHostDisplayId(displayId: Int?) {
        _hostDisplayId.value = displayId ?: Display.INVALID_DISPLAY
    }

    fun onDesktopPaused() {
        systemStatusMonitor.stop()
    }

    fun refreshDesktopState() {
        displayMonitor.refreshDisplays()
        systemStatusMonitor.refreshAll()
        _notificationAccessGranted.value =
            NotificationRepository.isNotificationAccessGranted(getApplication())
        NotificationRepository.requestSync()
    }

    fun refreshApps() {
        appRepository.refreshApps()
        showBanner("Lista de aplicaciones actualizada.")
    }

    fun toggleOverlay(target: DesktopOverlay) {
        if (_activeOverlay.value == target) {
            closeOverlays()
        } else {
            if (target == DesktopOverlay.VOLUME) {
                systemStatusMonitor.refreshVolume()
            } else if (target == DesktopOverlay.NOTIFICATIONS) {
                _notificationAccessGranted.value =
                    NotificationRepository.isNotificationAccessGranted(getApplication())
                NotificationRepository.requestSync()
            } else if (target == DesktopOverlay.START_MENU) {
                _searchQuery.value = ""
            }
            if (target != DesktopOverlay.START_MENU) {
                setOverlayInputFocused(START_MENU_SEARCH_FOCUS_TOKEN, false)
            }
            _activeOverlay.value = target
        }
    }

    fun closeOverlays() {
        _activeOverlay.value = DesktopOverlay.NONE
        _searchQuery.value = ""
        setOverlayInputFocused(START_MENU_SEARCH_FOCUS_TOKEN, false)
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setOverlayInputFocused(token: String, focused: Boolean) {
        focusCoordinator.setTokenFocused(token, focused)
        _hasFocusTokens.value = focusCoordinator.hasFocusedTokens
    }

    fun setPointerCaptureActive(active: Boolean) {
        focusCoordinator.setPointerCaptureActive(active)
        app.setPointerCaptureActive(active)
    }

    fun registerWindowKeyListener(ownerId: String, listener: DesktopWindowKeyListener) {
        activeKeyListenerOwnerId = ownerId
        activeWindowKeyListener = listener
    }

    fun unregisterWindowKeyListener(ownerId: String) {
        if (activeKeyListenerOwnerId == ownerId) {
            activeKeyListenerOwnerId = null
            activeWindowKeyListener = null
        }
    }

    fun dispatchOverlayKeyChar(text: String): Boolean {
        return dispatchOverlayKeyAction(DesktopKeyAction.TextChar(text), callerContext = null)
    }

    fun dispatchOverlayKeyBackspace(): Boolean {
        return dispatchOverlayKeyAction(DesktopKeyAction.Backspace, callerContext = null)
    }

    fun dispatchOverlayKeyEnter(callerContext: Context? = null): Boolean {
        return dispatchOverlayKeyAction(DesktopKeyAction.Enter, callerContext = callerContext)
    }

    fun dispatchOverlayKeyEscape(): Boolean {
        return dispatchOverlayKeyAction(DesktopKeyAction.Escape, callerContext = null)
    }

    private fun dispatchOverlayKeyAction(
        action: DesktopKeyAction,
        callerContext: Context?
    ): Boolean {
        val overlayMode = when (_activeOverlay.value) {
            DesktopOverlay.START_MENU -> KeyRouteOverlayMode.START_MENU
            DesktopOverlay.NONE -> KeyRouteOverlayMode.NONE
            DesktopOverlay.NOTIFICATIONS,
            DesktopOverlay.VOLUME,
            DesktopOverlay.WALLPAPER_PICKER -> KeyRouteOverlayMode.OTHER
        }
        return when (val decision = DesktopKeyRouter.route(action, overlayMode, activeWindowKeyListener)) {
            is KeyRouteDecision.AppendStartMenuSearch -> {
                _searchQuery.value = _searchQuery.value + decision.text
                true
            }

            KeyRouteDecision.BackspaceStartMenuSearch -> {
                val cur = _searchQuery.value
                if (cur.isNotEmpty()) {
                    _searchQuery.value = cur.dropLast(1)
                }
                true
            }

            KeyRouteDecision.LaunchFirstStartMenuMatch -> {
                launchFirstFilteredApp(callerContext = callerContext)
                true
            }

            is KeyRouteDecision.OpenStartMenuWithText -> {
                _searchQuery.value = decision.text
                _activeOverlay.value = DesktopOverlay.START_MENU
                true
            }

            KeyRouteDecision.CloseOverlays -> {
                closeOverlays()
                true
            }

            KeyRouteDecision.DelegatedToWindow -> true
            KeyRouteDecision.Ignored -> false
        }
    }

    fun launchFirstFilteredApp(callerContext: Context? = null) {
        val firstApp = uiState.value.filteredApps.firstOrNull() ?: return
        launchApp(firstApp.packageName, callerContext = callerContext)
    }

    fun launchApp(
        packageName: String,
        profileOverride: WindowSizeProfile? = null,
        callerContext: Context? = null,
        bypassBlockedPolicy: Boolean = false
    ) {
        val targetDisplay = resolveTargetDisplay()
        if (targetDisplay == null) {
            showBanner("Monitor externo no detectado. Reconecta el cable USB-C a HDMI.", isError = true)
            return
        }
        launchAppOnDisplay(
            packageName = packageName,
            targetDisplay = targetDisplay,
            profileOverride = profileOverride,
            callerContext = callerContext,
            bypassBlockedPolicy = bypassBlockedPolicy
        )
    }

    fun retryLaunchOnExternalDisplay(
        packageName: String,
        targetDisplay: ExternalDisplayInfo? = null,
        callerContext: Context? = null
    ) {
        val display = targetDisplay ?: resolveTargetDisplay()
        if (display == null) {
            showBanner("Monitor externo no detectado. Reconecta el cable USB-C a HDMI.", isError = true)
            return
        }
        launchAppOnDisplay(
            packageName = packageName,
            targetDisplay = display,
            callerContext = callerContext,
            bypassBlockedPolicy = true
        )
    }

    fun launchAppOnDisplay(
        packageName: String,
        targetDisplay: ExternalDisplayInfo,
        profileOverride: WindowSizeProfile? = null,
        callerContext: Context? = null,
        bypassBlockedPolicy: Boolean = false
    ) {
        val profile = profileOverride ?: uiState.value.defaultWindowProfile
        val fallbackCaller = callerContext ?: getApplication()
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                val effectiveCaller = app.resolveBestLaunchContext(targetDisplay.displayId, fallbackCaller)
                val allDisplays = displayMonitor.externalDisplays.value
                appLauncher.launchAppAsync(
                    packageName = packageName,
                    displayInfo = targetDisplay,
                    profile = profile,
                    callerContext = effectiveCaller,
                    allExternalDisplays = allDisplays
                )
            }
            handleLaunchResult(
                result = result,
                bypassBlockedPolicy = bypassBlockedPolicy,
                callerContext = fallbackCaller
            )
        }
    }

    fun launchOnPhoneDisplay(
        packageName: String,
        callerContext: Context? = null
    ) {
        val fallbackCaller = callerContext ?: getApplication()
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                val effectiveCaller = app.resolveBestLaunchContext(Display.DEFAULT_DISPLAY, fallbackCaller)
                appLauncher.launchOnDefaultDisplay(
                    packageName = packageName,
                    callerContext = effectiveCaller
                )
            }
            handleLaunchResult(
                result = result,
                bypassBlockedPolicy = true,
                callerContext = fallbackCaller
            )
        }
    }

    fun openWebApp(webApp: DesktopWebApp) {
        closeOverlays()
        if (webAppHandler?.invoke(webApp) == true) {
            clearBanner()
        } else {
            showBanner("Web App \"${webApp.name}\" lista en el monitor.")
        }
    }

    fun hasBuiltInAppHost(): Boolean = builtInAppHandler != null

    fun openBuiltInApp(kind: BuiltInAppKind) {
        closeOverlays()
        _builtInAppRequests.tryEmit(kind)
        val handled = builtInAppHandler?.invoke(kind) == true
        if (!handled) {
            if (kind == BuiltInAppKind.DIAGNOSTICS) {
                val display = resolveTargetDisplay()
                val explanation = display?.colorOsModeExplanation()
                    ?: "No hay monitor externo activo para inspeccionar flags."
                val detail = _lastLaunchDiagnostic.value ?: display?.diagnosticSummary
                showFeedbackBanner(
                    banner = DesktopFeedbackBanner(
                        message = explanation,
                        diagnosticDetail = detail,
                        isError = false,
                        colorOsExplanation = explanation
                    ),
                    autoDismiss = false
                )
            } else {
                showBanner("Herramienta integrada \"${kind.label}\" preparada para el escritorio.")
            }
        }
    }

    private fun handleLaunchResult(
        result: LaunchResult,
        bypassBlockedPolicy: Boolean = false,
        callerContext: Context? = null
    ) {
        when (result) {
            is LaunchResult.Success -> {
                closeOverlays()
                _lastLaunchDiagnostic.value = null
                when {
                    result.usedDefaultDisplayFallback -> {
                        showBanner("Aplicación abierta en la pantalla del teléfono.")
                    }

                    result.usedAlternateDisplay -> {
                        showBanner(
                            "Abierta en monitor alternativo: ${result.launchedDisplayName} (ID ${result.launchedDisplayId})."
                        )
                    }

                    else -> clearBanner()
                }
            }

            is LaunchResult.PermissionBlocked -> {
                _lastLaunchDiagnostic.value = result.diagnosticDetail
                if (!bypassBlockedPolicy) {
                    when (val action = resolveBlockedLaunchAction(result, uiState.value.blockedLaunchBehavior)) {
                        is BlockedLaunchAction.OpenBuiltInApp -> {
                            closeOverlays()
                            _builtInAppRequests.tryEmit(action.kind)
                            if (builtInAppHandler?.invoke(action.kind) == true) {
                                showBanner("ColorOS bloqueó la app externa; se abrió ${action.kind.label} integrada.")
                                return
                            }
                        }

                        is BlockedLaunchAction.OpenOnPhone -> {
                            launchOnPhoneDisplay(action.packageName, callerContext)
                            return
                        }

                        is BlockedLaunchAction.ShowBanner -> {
                            if (uiState.value.blockedLaunchBehavior == BlockedLaunchBehavior.PREFER_BUILTIN_APP) {
                                val mappedWebApp = DesktopWebAppCatalog.resolveForPackage(result.failedPackageName)
                                if (mappedWebApp != null && webAppHandler?.invoke(mappedWebApp) == true) {
                                    closeOverlays()
                                    showBanner("Abierto ${mappedWebApp.name} en ventana de escritorio.")
                                    return
                                }
                            }
                        }
                    }
                }
                showFeedbackBanner(
                    banner = DesktopFeedbackBanner(
                        message = result.message,
                        diagnosticDetail = result.diagnosticDetail,
                        failedPackageName = result.failedPackageName,
                        canFallbackToPhoneDisplay = result.canFallbackToPhoneDisplay,
                        alternateDisplay = result.alternateDisplay,
                        isError = true,
                        equivalentBuiltInApp = result.equivalentBuiltInApp,
                        retryDisplay = result.blockedDisplay,
                        colorOsExplanation = result.colorOsExplanation.takeIf { it.isNotBlank() }
                    ),
                    autoDismiss = false
                )
            }

            is LaunchResult.Error -> {
                _lastLaunchDiagnostic.value = result.diagnosticDetail
                showFeedbackBanner(
                    banner = DesktopFeedbackBanner(
                        message = result.message,
                        diagnosticDetail = result.diagnosticDetail,
                        isError = true
                    ),
                    autoDismiss = true
                )
            }
        }
    }

    fun setBlockedLaunchBehavior(behavior: BlockedLaunchBehavior) {
        viewModelScope.launch {
            preferencesRepository.setBlockedLaunchBehavior(behavior)
            showBanner("Política de bloqueo: ${behavior.label}")
        }
    }

    fun togglePinTaskbar(packageName: String) {
        viewModelScope.launch {
            preferencesRepository.togglePinnedTaskbarApp(packageName)
        }
    }

    fun unpinTaskbar(packageName: String) {
        viewModelScope.launch {
            preferencesRepository.unpinTaskbarApp(packageName)
        }
    }

    fun toggleDesktopShortcut(packageName: String) {
        viewModelScope.launch {
            preferencesRepository.toggleDesktopShortcut(packageName)
        }
    }

    fun removeDesktopShortcut(packageName: String) {
        viewModelScope.launch {
            preferencesRepository.removeDesktopShortcut(packageName)
        }
    }

    fun setDefaultWindowProfile(profile: WindowSizeProfile) {
        viewModelScope.launch {
            preferencesRepository.setDefaultWindowProfile(profile)
            showBanner("Perfil de ventana: ${profile.label}")
        }
    }

    fun selectWallpaperPreset(preset: WallpaperPreset) {
        viewModelScope.launch {
            preferencesRepository.setWallpaperPreset(preset)
        }
    }

    fun dismissNotification(key: String) {
        NotificationRepository.dismissNotification(key)
    }

    fun dismissAllNotifications() {
        NotificationRepository.dismissAllNotifications()
    }

    fun setMediaVolume(volume: Int) {
        systemStatusMonitor.setMediaVolume(volume)
    }

    fun toggleMute() {
        systemStatusMonitor.toggleMute()
    }

    fun clearBanner() {
        bannerAutoDismissJob?.cancel()
        bannerAutoDismissJob = null
        _feedbackBanner.value = null
    }

    private fun resolveTargetDisplay(): ExternalDisplayInfo? {
        val hostId = _hostDisplayId.value
        if (hostId != Display.INVALID_DISPLAY && hostId != Display.DEFAULT_DISPLAY) {
            displayMonitor.getDisplayInfoById(hostId)?.let { return it }
        }
        return displayMonitor.refreshDisplays()
    }

    private fun showBanner(message: String, isError: Boolean = false) {
        showFeedbackBanner(
            banner = DesktopFeedbackBanner(message = message, isError = isError),
            autoDismiss = true
        )
    }

    private fun showFeedbackBanner(banner: DesktopFeedbackBanner, autoDismiss: Boolean) {
        bannerAutoDismissJob?.cancel()
        _feedbackBanner.value = banner
        if (autoDismiss) {
            bannerAutoDismissJob = viewModelScope.launch {
                delay(3_600)
                if (_feedbackBanner.value == banner) {
                    _feedbackBanner.value = null
                }
            }
        }
    }

    private data class ComputedCoreData(
        val installedApps: List<AppInfo>,
        val filteredApps: List<AppInfo>,
        val pinnedTaskbarApps: List<AppInfo>,
        val desktopShortcutApps: List<AppInfo>,
        val pinnedPackageSet: Set<String>,
        val desktopShortcutPackageSet: Set<String>,
        val searchQuery: String,
        val wallpaper: WallpaperSelection,
        val defaultWindowProfile: WindowSizeProfile,
        val blockedLaunchBehavior: BlockedLaunchBehavior,
        val webApps: List<DesktopWebApp>,
        val linkedFilesTreeUri: String?,
        val externalDisplay: ExternalDisplayInfo?
    )

    private data class SystemDesktopData(
        val notifications: List<DesktopNotificationItem>,
        val accessGranted: Boolean,
        val systemStatus: SystemStatus,
        val overlay: DesktopOverlay,
        val banner: DesktopFeedbackBanner?,
        val lastLaunchDiagnostic: String?
    )

    companion object {
        const val START_MENU_SEARCH_FOCUS_TOKEN = "start_menu_search"
    }
}
