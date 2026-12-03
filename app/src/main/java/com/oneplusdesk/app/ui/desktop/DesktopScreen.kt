package com.oneplusdesk.app.ui.desktop

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowColumn
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oneplusdesk.app.data.AppIconCache
import com.oneplusdesk.app.data.AppInfo
import com.oneplusdesk.app.display.BuiltInAppKind
import com.oneplusdesk.app.ui.theme.DeskGlassSurface
import com.oneplusdesk.app.ui.theme.DeskTextPrimary
import com.oneplusdesk.app.ui.theme.DeskTextSecondary
import com.oneplusdesk.app.ui.theme.OnePlusRed
import com.oneplusdesk.app.viewmodel.DesktopOverlay
import com.oneplusdesk.app.viewmodel.DesktopViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopScreen(
    viewModel: DesktopViewModel,
    onOpenNotificationSettings: () -> Unit,
    callerContext: android.content.Context? = null,
    onExitDesktop: (() -> Unit)? = null,
    hostDisplayId: Int = -1
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isOverlayWindowFocusable by viewModel.overlayWindowFocusable.collectAsStateWithLifecycle()
    var activeContextMenu by remember { mutableStateOf<DesktopContextMenuState?>(null) }
    val windowManager = remember { FloatingWindowManager() }

    // Register this desktop as the host for built-in apps & Desktop Web Apps.
    DisposableEffect(viewModel, windowManager) {
        val builtInHandler: (BuiltInAppKind) -> Boolean = { kind -> windowManager.open(kind) }
        val webHandler: (com.oneplusdesk.app.data.DesktopWebApp) -> Boolean = { app ->
            windowManager.openWebApp(app)
        }
        viewModel.builtInAppHandler = builtInHandler
        viewModel.webAppHandler = webHandler
        onDispose {
            if (viewModel.builtInAppHandler === builtInHandler) {
                viewModel.builtInAppHandler = null
            }
            if (viewModel.webAppHandler === webHandler) {
                viewModel.webAppHandler = null
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.Escape) {
                    if (activeContextMenu != null) {
                        activeContextMenu = null
                        true
                    } else if (state.activeOverlay != DesktopOverlay.NONE) {
                        viewModel.closeOverlays()
                        true
                    } else {
                        false
                    }
                } else {
                    false
                }
            }
    ) {
        DesktopWallpaperLayer(
            wallpaper = state.wallpaper,
            iconCache = viewModel.iconCache,
            modifier = Modifier.fillMaxSize()
        )

        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .desktopPointerActions(
                        onClick = {
                            activeContextMenu = null
                            if (state.activeOverlay != DesktopOverlay.NONE) {
                                viewModel.closeOverlays()
                            }
                        },
                        onContextMenu = {
                            viewModel.closeOverlays()
                            activeContextMenu = DesktopContextMenuState.DesktopBackground
                        }
                    )
            ) {
                FlowColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    state.desktopShortcutApps.forEach { app ->
                        val isPinned = app.packageName in state.pinnedPackageSet
                        DesktopShortcutItem(
                            app = app,
                            iconCache = viewModel.iconCache,
                            onLaunchDefault = {
                                viewModel.launchApp(app.packageName, callerContext = callerContext)
                            },
                            onOpenContextMenu = {
                                activeContextMenu = DesktopContextMenuState.AppTarget(
                                    app = app,
                                    isPinnedToTaskbar = isPinned,
                                    isOnDesktop = true
                                )
                            }
                        )
                    }
                }

                FloatingWindowLayer(
                    manager = windowManager,
                    linkedFilesTreeUri = state.linkedFilesTreeUri,
                    iconCache = viewModel.iconCache
                )

                if (state.activeOverlay != DesktopOverlay.NONE) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = viewModel::closeOverlays
                            )
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = state.activeOverlay == DesktopOverlay.START_MENU,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 12.dp, bottom = 10.dp)
                ) {
                    StartMenuOverlay(
                        searchQuery = state.searchQuery,
                        filteredApps = state.filteredApps,
                        webApps = state.webApps,
                        pinnedPackageSet = state.pinnedPackageSet,
                        desktopShortcutPackageSet = state.desktopShortcutPackageSet,
                        defaultWindowProfile = state.defaultWindowProfile,
                        iconCache = viewModel.iconCache,
                        onSearchQueryChange = viewModel::updateSearchQuery,
                        onLaunchFirstResult = { viewModel.launchFirstFilteredApp(callerContext) },
                        onDismiss = viewModel::closeOverlays,
                        onLaunchApp = { pkg, profile ->
                            viewModel.launchApp(pkg, profile, callerContext = callerContext)
                        },
                        onOpenWebApp = viewModel::openWebApp,
                        onOpenAppContextMenu = { app, isPinned, isOnDesktop ->
                            activeContextMenu = DesktopContextMenuState.AppTarget(
                                app = app,
                                isPinnedToTaskbar = isPinned,
                                isOnDesktop = isOnDesktop
                            )
                        },
                        onSelectDefaultProfile = viewModel::setDefaultWindowProfile,
                        onExitDesktop = onExitDesktop,
                        onSearchFieldFocusChanged = { focused ->
                            viewModel.setOverlayInputFocused(
                                DesktopViewModel.START_MENU_SEARCH_FOCUS_TOKEN,
                                focused
                            )
                        },
                        isOverlayWindowFocusable = isOverlayWindowFocusable
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = state.activeOverlay == DesktopOverlay.NOTIFICATIONS,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 12.dp, bottom = 10.dp)
                ) {
                    NotificationPanelOverlay(
                        notifications = state.notifications,
                        isAccessGranted = state.isNotificationAccessGranted,
                        iconCache = viewModel.iconCache,
                        onDismissNotification = viewModel::dismissNotification,
                        onDismissAll = viewModel::dismissAllNotifications,
                        onOpenNotificationSettings = onOpenNotificationSettings,
                        onClose = viewModel::closeOverlays
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = state.activeOverlay == DesktopOverlay.VOLUME,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 96.dp, bottom = 10.dp)
                ) {
                    VolumePopupOverlay(
                        systemStatus = state.systemStatus,
                        onVolumeChange = viewModel::setMediaVolume,
                        onToggleMute = viewModel::toggleMute
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = state.activeOverlay == DesktopOverlay.WALLPAPER_PICKER,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.Center)
                ) {
                    QuickWallpaperOverlay(
                        currentWallpaper = state.wallpaper,
                        onSelectPreset = viewModel::selectWallpaperPreset,
                        onClose = viewModel::closeOverlays
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = state.feedbackBanner != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 18.dp, start = 24.dp, end = 24.dp)
                ) {
                    state.feedbackBanner?.let { banner ->
                        var showTechnicalDetail by remember(banner) { mutableStateOf(false) }
                        Surface(
                            modifier = Modifier.widthIn(max = 680.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = DeskGlassSurface,
                            border = BorderStroke(
                                1.dp,
                                if (banner.isError) OnePlusRed.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.2f)
                            ),
                            shadowElevation = 12.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Info,
                                        contentDescription = null,
                                        tint = OnePlusRed,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(18.dp)
                                    )
                                    Text(
                                        text = banner.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DeskTextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = viewModel::clearBanner,
                                        modifier = Modifier.size(22.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Cerrar aviso",
                                            tint = DeskTextSecondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }

                                val detail = banner.diagnosticDetail
                                val explanation = banner.colorOsExplanation
                                val hasDetailOrExplanation = !detail.isNullOrBlank() || !explanation.isNullOrBlank()
                                if (showTechnicalDetail && hasDetailOrExplanation) {
                                    if (!explanation.isNullOrBlank()) {
                                        Text(
                                            text = explanation,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = DeskTextPrimary
                                        )
                                    }
                                    if (!detail.isNullOrBlank()) {
                                        Text(
                                            text = detail,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = DeskTextSecondary
                                        )
                                    }
                                }

                                val failedPkg = banner.failedPackageName
                                val altDisplay = banner.alternateDisplay
                                val equivalentApp = banner.equivalentBuiltInApp
                                val hasActions = equivalentApp != null ||
                                    (banner.canFallbackToPhoneDisplay && !failedPkg.isNullOrBlank()) ||
                                    (altDisplay != null && !failedPkg.isNullOrBlank()) ||
                                    !failedPkg.isNullOrBlank() ||
                                    hasDetailOrExplanation
                                if (hasActions) {
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (equivalentApp != null) {
                                            Button(
                                                onClick = {
                                                    viewModel.openBuiltInApp(equivalentApp)
                                                },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                shape = RoundedCornerShape(8.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = OnePlusRed,
                                                    contentColor = Color.White
                                                )
                                            ) {
                                                Text("Abrir app integrada", fontSize = 11.sp)
                                            }
                                        }
                                        if (banner.canFallbackToPhoneDisplay && !failedPkg.isNullOrBlank()) {
                                            OutlinedButton(
                                                onClick = {
                                                    viewModel.launchOnPhoneDisplay(failedPkg, callerContext)
                                                },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                shape = RoundedCornerShape(8.dp),
                                                border = BorderStroke(1.dp, OnePlusRed.copy(alpha = 0.65f)),
                                                colors = ButtonDefaults.outlinedButtonColors(
                                                    contentColor = DeskTextPrimary
                                                )
                                            ) {
                                                Text("Abrir en teléfono", fontSize = 11.sp)
                                            }
                                        }
                                        if (altDisplay != null && !failedPkg.isNullOrBlank()) {
                                            OutlinedButton(
                                                onClick = {
                                                    viewModel.launchAppOnDisplay(
                                                        packageName = failedPkg,
                                                        targetDisplay = altDisplay,
                                                        callerContext = callerContext,
                                                        bypassBlockedPolicy = true
                                                    )
                                                },
                                                modifier = Modifier.widthIn(max = 220.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                shape = RoundedCornerShape(8.dp),
                                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                                colors = ButtonDefaults.outlinedButtonColors(
                                                    contentColor = DeskTextPrimary
                                                )
                                            ) {
                                                Text(
                                                    text = "Probar en ${altDisplay.name}",
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (!failedPkg.isNullOrBlank()) {
                                            OutlinedButton(
                                                onClick = {
                                                    viewModel.retryLaunchOnExternalDisplay(
                                                        packageName = failedPkg,
                                                        targetDisplay = banner.retryDisplay,
                                                        callerContext = callerContext
                                                    )
                                                },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                shape = RoundedCornerShape(8.dp),
                                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                                colors = ButtonDefaults.outlinedButtonColors(
                                                    contentColor = DeskTextPrimary
                                                )
                                            ) {
                                                Text("Reintentar en monitor", fontSize = 11.sp)
                                            }
                                        }
                                        if (hasDetailOrExplanation) {
                                            TextButton(
                                                onClick = {
                                                    if (viewModel.hasBuiltInAppHost()) {
                                                        viewModel.openBuiltInApp(BuiltInAppKind.DIAGNOSTICS)
                                                    } else {
                                                        showTechnicalDetail = !showTechnicalDetail
                                                    }
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = if (showTechnicalDetail) {
                                                        "Ocultar diagnóstico 0x808b"
                                                    } else {
                                                        "Ver diagnóstico 0x808b"
                                                    },
                                                    color = DeskTextSecondary,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }
                                        TextButton(
                                            onClick = viewModel::clearBanner,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "Cerrar",
                                                color = DeskTextSecondary,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            DesktopTaskbar(
                pinnedApps = state.pinnedTaskbarApps,
                openWindows = windowManager.windows,
                desktopShortcutPackageSet = state.desktopShortcutPackageSet,
                notificationCount = state.notifications.size,
                systemStatus = state.systemStatus,
                externalDisplay = state.externalDisplay,
                activeOverlay = state.activeOverlay,
                iconCache = viewModel.iconCache,
                onToggleStartMenu = {
                    activeContextMenu = null
                    viewModel.toggleOverlay(DesktopOverlay.START_MENU)
                },
                onToggleNotifications = {
                    activeContextMenu = null
                    viewModel.toggleOverlay(DesktopOverlay.NOTIFICATIONS)
                },
                onToggleVolume = {
                    activeContextMenu = null
                    viewModel.toggleOverlay(DesktopOverlay.VOLUME)
                },
                onLaunchApp = { pkg, profile ->
                    viewModel.launchApp(pkg, profile, callerContext = callerContext)
                },
                onOpenAppContextMenu = { app, isPinned, isOnDesktop ->
                    activeContextMenu = DesktopContextMenuState.AppTarget(
                        app = app,
                        isPinnedToTaskbar = isPinned,
                        isOnDesktop = isOnDesktop
                    )
                },
                onToggleWindow = windowManager::toggleMinimizeFromTaskbar,
                onCloseWindow = windowManager::close
            )
        }

        // In-tree glass context menu (rendered above taskbar and overlays, below virtual cursor)
        activeContextMenu?.let { menu ->
            InTreeContextMenuOverlay(
                menuState = menu,
                defaultWindowProfile = state.defaultWindowProfile,
                onDismiss = { activeContextMenu = null },
                onOpenStartMenu = { viewModel.toggleOverlay(DesktopOverlay.START_MENU) },
                onOpenWallpaperPicker = { viewModel.toggleOverlay(DesktopOverlay.WALLPAPER_PICKER) },
                onRefreshApps = viewModel::refreshApps,
                onSelectDefaultProfile = viewModel::setDefaultWindowProfile,
                onLaunchApp = { pkg, profile ->
                    viewModel.launchApp(pkg, profile, callerContext = callerContext)
                },
                onTogglePinTaskbar = viewModel::togglePinTaskbar,
                onToggleDesktopShortcut = viewModel::toggleDesktopShortcut,
                onExitDesktop = onExitDesktop
            )
        }

        val resolvedDisplayId = if (hostDisplayId != -1) {
            hostDisplayId
        } else {
            state.externalDisplay?.displayId ?: -1
        }
        if (resolvedDisplayId != -1) {
            VirtualCursorOverlay(displayId = resolvedDisplayId)
        }
    }
}

@Composable
private fun DesktopShortcutItem(
    app: AppInfo,
    iconCache: AppIconCache,
    onLaunchDefault: () -> Unit,
    onOpenContextMenu: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(86.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black.copy(alpha = 0.22f))
            .desktopPointerActions(
                onClick = onLaunchDefault,
                onContextMenu = onOpenContextMenu
            )
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CachedAppIcon(
            packageName = app.packageName,
            iconCache = iconCache,
            size = 46.dp
        )
        Text(
            text = app.label,
            style = TextStyle(
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                shadow = Shadow(
                    color = Color.Black.copy(alpha = 0.85f),
                    offset = Offset(0f, 1.5f),
                    blurRadius = 4f
                )
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
