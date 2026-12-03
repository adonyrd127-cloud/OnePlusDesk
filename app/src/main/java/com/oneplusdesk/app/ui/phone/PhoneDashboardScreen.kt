package com.oneplusdesk.app.ui.phone

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mouse
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.oneplusdesk.app.data.DesktopWebApp
import androidx.compose.ui.input.pointer.pointerInput
import com.oneplusdesk.app.display.ExternalCursorController
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oneplusdesk.app.data.AppIconCache
import com.oneplusdesk.app.data.BlockedLaunchBehavior
import com.oneplusdesk.app.data.WallpaperPreset
import com.oneplusdesk.app.data.WallpaperSelection
import com.oneplusdesk.app.display.ExternalDisplayInfo
import com.oneplusdesk.app.display.WindowSizeProfile
import com.oneplusdesk.app.ui.desktop.DesktopAppBadgeIcon
import com.oneplusdesk.app.ui.theme.DeskBackground
import com.oneplusdesk.app.ui.theme.DeskBorderSubtle
import com.oneplusdesk.app.ui.theme.DeskSuccessGreen
import com.oneplusdesk.app.ui.theme.DeskSurface
import com.oneplusdesk.app.ui.theme.DeskSurfaceElevated
import com.oneplusdesk.app.ui.theme.DeskTextPrimary
import com.oneplusdesk.app.ui.theme.DeskTextSecondary
import com.oneplusdesk.app.ui.theme.DeskWarningAmber
import com.oneplusdesk.app.ui.theme.OnePlusRed
import com.oneplusdesk.app.ui.theme.OnePlusRedSoft
import com.oneplusdesk.app.viewmodel.DesktopOverlay
import com.oneplusdesk.app.viewmodel.PhoneViewModel

@Composable
fun PhoneDashboardScreen(
    viewModel: PhoneViewModel,
    onLaunchDesktop: () -> Unit,
    onStopDesktop: () -> Unit,
    onRemoteToggleOverlay: (DesktopOverlay) -> Unit,
    onTogglePointerCapture: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenOverlayPermission: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onOpenHomeSettings: () -> Unit = {},
    onOpenDisplaySettings: () -> Unit = {},
    onPickGalleryWallpaper: () -> Unit,
    onPickFilesFolder: () -> Unit = {}
) {
    val externalDisplays by viewModel.externalDisplays.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val notificationGranted by viewModel.isNotificationAccessGranted.collectAsStateWithLifecycle()
    val overlayGranted by viewModel.isOverlayPermissionGranted.collectAsStateWithLifecycle()
    val isHomeBridgeEnabled by viewModel.isHomeBridgeEnabled.collectAsStateWithLifecycle()
    val isDefaultHomeRoleHeld by viewModel.isDefaultHomeRoleHeld.collectAsStateWithLifecycle()
    val activeExternalCount by viewModel.activeExternalCount.collectAsStateWithLifecycle()
    val isPersistentRunning by viewModel.isPersistentServiceRunning.collectAsStateWithLifecycle()
    val nativeDesktopBlockedReason by viewModel.nativeDesktopBlockedReason.collectAsStateWithLifecycle()
    val isPointerCaptured by viewModel.isPointerCaptured.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        containerColor = DeskBackground,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            HeaderSection(onRefresh = viewModel::refreshStatus)

            ExternalDisplayCard(
                displays = externalDisplays,
                activeExternalCount = activeExternalCount,
                isPersistentRunning = isPersistentRunning,
                nativeDesktopBlockedReason = nativeDesktopBlockedReason,
                overlayGranted = overlayGranted,
                autoLaunchEnabled = prefs.autoLaunchOnConnect,
                onLaunchDesktop = onLaunchDesktop,
                onStopDesktop = onStopDesktop,
                onRemoteToggleOverlay = onRemoteToggleOverlay,
                onOpenOverlayPermission = onOpenOverlayPermission,
                onToggleAutoLaunch = viewModel::setAutoLaunchOnConnect
            )

            if (activeExternalCount > 0 && externalDisplays.isNotEmpty()) {
                MouseAndTouchpadCard(
                    isPointerCaptured = isPointerCaptured,
                    hasMultipleMonitors = externalDisplays.size > 1,
                    onTogglePointerCapture = onTogglePointerCapture
                )
            }

            WindowProfileCard(
                selectedProfile = prefs.defaultWindowProfile,
                onSelectProfile = viewModel::setDefaultWindowProfile
            )

            BlockedLaunchPolicyCard(
                selectedBehavior = prefs.blockedLaunchBehavior,
                onSelectBehavior = viewModel::setBlockedLaunchBehavior
            )

            DesktopWebAppsAndFilesCard(
                customWebApps = prefs.customWebApps,
                iconCache = viewModel.iconCache,
                hasLinkedFolder = !prefs.linkedFilesTreeUri.isNullOrBlank(),
                onAddWebApp = viewModel::addCustomWebApp,
                onRemoveWebApp = viewModel::removeCustomWebApp,
                onPickFilesFolder = onPickFilesFolder,
                onClearFilesFolder = { viewModel.setLinkedFilesTreeUri(null) }
            )

            SecondaryLauncherBridgeCard(
                isBridgeEnabled = isHomeBridgeEnabled,
                isDefaultHomeRoleHeld = isDefaultHomeRoleHeld,
                onToggleBridge = viewModel::setHomeBridgeEnabled,
                onOpenHomeSettings = onOpenHomeSettings,
                onOpenDisplaySettings = onOpenDisplaySettings
            )

            OnePlusSetupGuideCard(
                notificationGranted = notificationGranted,
                overlayGranted = overlayGranted,
                onOpenAppInfo = onOpenAppInfo,
                onOpenOverlayPermission = onOpenOverlayPermission,
                onOpenDeveloperOptions = onOpenDeveloperOptions,
                onOpenNotificationAccess = onOpenNotificationAccess
            )

            WallpaperSelectorCard(
                wallpaper = prefs.wallpaper,
                iconCache = viewModel.iconCache,
                onSelectPreset = viewModel::selectWallpaperPreset,
                onPickGallery = onPickGalleryWallpaper
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun HeaderSection(onRefresh: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "ONEPLUS",
                    style = MaterialTheme.typography.headlineMedium,
                    color = DeskTextPrimary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp
                )
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    color = OnePlusRed,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "DESK",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 1.2.sp
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Modo Escritorio USB-C a HDMI · Tu teléfono siempre libre",
                style = MaterialTheme.typography.bodySmall,
                color = DeskTextSecondary
            )
        }

        IconButton(
            onClick = onRefresh,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(DeskSurfaceElevated)
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Actualizar estado",
                tint = DeskTextPrimary
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExternalDisplayCard(
    displays: List<ExternalDisplayInfo>,
    activeExternalCount: Int,
    isPersistentRunning: Boolean,
    nativeDesktopBlockedReason: String?,
    overlayGranted: Boolean,
    autoLaunchEnabled: Boolean,
    onLaunchDesktop: () -> Unit,
    onStopDesktop: () -> Unit,
    onRemoteToggleOverlay: (DesktopOverlay) -> Unit,
    onOpenOverlayPermission: () -> Unit,
    onToggleAutoLaunch: (Boolean) -> Unit
) {
    val isConnected = displays.isNotEmpty()
    val anyNativeReady = displays.any { it.supportsNativeActivities }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = DeskSurface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isConnected) OnePlusRed.copy(alpha = 0.55f) else DeskBorderSubtle
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isConnected) OnePlusRedSoft else DeskSurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isConnected) Icons.Rounded.DesktopWindows else Icons.Rounded.Usb,
                        contentDescription = null,
                        tint = if (isConnected) OnePlusRed else DeskTextSecondary,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(if (isConnected) DeskSuccessGreen else DeskWarningAmber)
                        )
                        Text(
                            text = when {
                                displays.size > 1 -> "${displays.size} monitores externos conectados"
                                displays.size == 1 -> "Monitor externo conectado"
                                else -> "Esperando conexión USB-C a HDMI"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = DeskTextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    if (isConnected) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            displays.forEachIndexed { idx, info ->
                                val roleLabel = if (idx == 0) "Principal" else "Extendido"
                                val modeTag = if (info.supportsNativeActivities) "Nativo ✓" else "Presentación"
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "[$roleLabel · $modeTag] ${info.name} · ${info.resolutionLabel} @ ${info.refreshRateLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DeskTextSecondary
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        info.capabilityBadges.forEach { badge ->
                                            val positive = badge.endsWith("✓")
                                            val negative = badge.endsWith("✗")
                                            val badgeColor = when {
                                                positive -> DeskSuccessGreen.copy(alpha = 0.16f)
                                                negative -> OnePlusRed.copy(alpha = 0.15f)
                                                else -> DeskSurfaceElevated
                                            }
                                            val textColor = when {
                                                positive -> DeskSuccessGreen
                                                negative -> OnePlusRed
                                                else -> DeskTextSecondary
                                            }
                                            Surface(
                                                color = badgeColor,
                                                shape = RoundedCornerShape(6.dp),
                                                border = BorderStroke(1.dp, DeskBorderSubtle)
                                            ) {
                                                Text(
                                                    text = badge,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 10.sp,
                                                    color = textColor
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Conecta tu OnePlus 15 a uno o más monitores externos por USB-C a HDMI. Tu celular seguirá siendo 100% independiente.",
                            style = MaterialTheme.typography.bodySmall,
                            color = DeskTextSecondary
                        )
                    }
                }
            }

            if (isConnected && !nativeDesktopBlockedReason.isNullOrBlank()) {
                Surface(
                    color = DeskSurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, OnePlusRed.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Diagnóstico de escritorio nativo / ventanas externas",
                            style = MaterialTheme.typography.labelMedium,
                            color = OnePlusRed,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = nativeDesktopBlockedReason,
                            style = MaterialTheme.typography.bodySmall,
                            color = DeskTextSecondary
                        )
                    }
                }
            }

            if (isConnected && !anyNativeReady && !overlayGranted) {
                Surface(
                    color = DeskWarningAmber.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Para minimizar esta app y usar WhatsApp u otras apps en tu celular mientras los monitores siguen mostrando el escritorio, activa 'Mostrar sobre otras apps'.",
                            style = MaterialTheme.typography.bodySmall,
                            color = DeskWarningAmber
                        )
                        OutlinedButton(
                            onClick = onOpenOverlayPermission,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, DeskWarningAmber.copy(alpha = 0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DeskWarningAmber)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Activar uso libre del celular", fontSize = 12.sp)
                        }
                    }
                }
            }

            if (activeExternalCount > 0 && isConnected) {
                Surface(
                    color = DeskSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, DeskSuccessGreen.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Escritorio activo en $activeExternalCount monitor(es)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = DeskSuccessGreen,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (isPersistentRunning) {
                                        "Modo segundo plano activo · Ya puedes usar tu celular normalmente"
                                    } else {
                                        "Mantén esta pantalla o activa 'Mostrar sobre otras apps'"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DeskTextSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = onStopDesktop,
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                border = BorderStroke(1.dp, OnePlusRed.copy(alpha = 0.6f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = OnePlusRed)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Detener", fontSize = 12.sp)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onRemoteToggleOverlay(DesktopOverlay.START_MENU) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                border = BorderStroke(1.dp, DeskBorderSubtle),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = DeskTextPrimary)
                            ) {
                                Icon(Icons.Rounded.Apps, contentDescription = null, tint = OnePlusRed, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Inicio", fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = { onRemoteToggleOverlay(DesktopOverlay.NOTIFICATIONS) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                border = BorderStroke(1.dp, DeskBorderSubtle),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = DeskTextPrimary)
                            ) {
                                Icon(Icons.Rounded.Notifications, contentDescription = null, tint = DeskTextPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Alertas", fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = { onRemoteToggleOverlay(DesktopOverlay.VOLUME) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                border = BorderStroke(1.dp, DeskBorderSubtle),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = DeskTextPrimary)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, tint = DeskTextPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Audio", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onLaunchDesktop,
                enabled = isConnected,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = OnePlusRed,
                    contentColor = Color.White,
                    disabledContainerColor = DeskSurfaceElevated,
                    disabledContentColor = DeskTextSecondary
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (displays.size > 1) {
                        "Iniciar Escritorio en Monitores"
                    } else {
                        "Iniciar Escritorio en Monitor"
                    },
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
            }

            HorizontalDivider(color = DeskBorderSubtle)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Inicio automático al conectar monitor",
                        style = MaterialTheme.typography.titleMedium,
                        color = DeskTextPrimary
                    )
                    Text(
                        text = "Inicia OnePlusDesk solo en los monitores externos sin interrumpir tu celular",
                        style = MaterialTheme.typography.bodySmall,
                        color = DeskTextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = autoLaunchEnabled,
                    onCheckedChange = onToggleAutoLaunch,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = OnePlusRed,
                        uncheckedThumbColor = DeskTextSecondary,
                        uncheckedTrackColor = DeskSurfaceElevated
                    )
                )
            }
        }
    }
}

@Composable
private fun MouseAndTouchpadCard(
    isPointerCaptured: Boolean,
    hasMultipleMonitors: Boolean,
    onTogglePointerCapture: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = DeskSurface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isPointerCaptured) OnePlusRed else DeskBorderSubtle
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mouse,
                    contentDescription = null,
                    tint = OnePlusRed,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mouse y Teclado en Monitores",
                        style = MaterialTheme.typography.titleMedium,
                        color = DeskTextPrimary
                    )
                    Text(
                        text = if (isPointerCaptured) {
                            "Mouse USB capturado · Mueve el cursor por los monitores (ESC para liberar)"
                        } else {
                            "Captura tu mouse USB y teclado físico o usa el trackpad táctil abajo"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isPointerCaptured) DeskSuccessGreen else DeskTextSecondary
                    )
                }
            }

            Button(
                onClick = onTogglePointerCapture,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isPointerCaptured) DeskSurfaceElevated else OnePlusRed,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mouse,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isPointerCaptured) {
                        "Liberar Mouse USB (o pulsa ESC)"
                    } else {
                        "Usar Mouse USB y Teclado en Monitores"
                    },
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
            }

            // Built-in touch trackpad surface
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(DeskSurfaceElevated)
                    .border(1.dp, DeskBorderSubtle, RoundedCornerShape(14.dp))
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { ExternalCursorController.primaryClick() },
                            onLongPress = { ExternalCursorController.secondaryClick() }
                        )
                    }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { ExternalCursorController.setVisible(true) },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                ExternalCursorController.moveBy(
                                    dragAmount.x * 2.4f,
                                    dragAmount.y * 2.4f
                                )
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = DeskTextSecondary.copy(alpha = 0.6f),
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "Trackpad táctil · Desliza para mover cursor",
                        style = MaterialTheme.typography.labelMedium,
                        color = DeskTextSecondary
                    )
                    Text(
                        text = "Toque = clic izquierdo · Mantener = clic derecho",
                        style = MaterialTheme.typography.labelSmall,
                        color = DeskTextSecondary.copy(alpha = 0.7f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { ExternalCursorController.primaryClick() },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    border = BorderStroke(1.dp, DeskBorderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DeskTextPrimary)
                ) {
                    Text("Clic Izq.", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = { ExternalCursorController.secondaryClick() },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    border = BorderStroke(1.dp, DeskBorderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DeskTextPrimary)
                ) {
                    Text("Clic Der.", fontSize = 12.sp)
                }
                if (hasMultipleMonitors) {
                    OutlinedButton(
                        onClick = { ExternalCursorController.toggleSwapMonitors() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        border = BorderStroke(1.dp, DeskBorderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DeskTextPrimary)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            tint = OnePlusRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Orden", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopWebAppsAndFilesCard(
    customWebApps: List<DesktopWebApp>,
    iconCache: AppIconCache,
    hasLinkedFolder: Boolean,
    onAddWebApp: (String, String) -> Boolean,
    onRemoveWebApp: (String) -> Unit,
    onPickFilesFolder: () -> Unit,
    onClearFilesFolder: () -> Unit
) {
    var appName by remember { mutableStateOf("") }
    var appUrl by remember { mutableStateOf("") }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = DeskSurface),
        border = BorderStroke(1.dp, DeskBorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = null,
                    tint = OnePlusRed,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "Web Apps y Archivos del Monitor",
                        style = MaterialTheme.typography.titleMedium,
                        color = DeskTextPrimary
                    )
                    Text(
                        text = "YouTube, WhatsApp Web, Gmail, Drive, ChatGPT, Spotify y tus sitios propios en ventanas flotantes",
                        style = MaterialTheme.typography.bodySmall,
                        color = DeskTextSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = appName,
                    onValueChange = { appName = it.take(32) },
                    label = { Text("Nombre", fontSize = 12.sp) },
                    placeholder = { Text("Ej. Notion", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(0.42f),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = OnePlusRed,
                        unfocusedBorderColor = DeskBorderSubtle,
                        focusedTextColor = DeskTextPrimary,
                        unfocusedTextColor = DeskTextPrimary
                    )
                )
                OutlinedTextField(
                    value = appUrl,
                    onValueChange = { appUrl = it.take(256) },
                    label = { Text("Sitio web", fontSize = 12.sp) },
                    placeholder = { Text("notion.so", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(0.58f),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = OnePlusRed,
                        unfocusedBorderColor = DeskBorderSubtle,
                        focusedTextColor = DeskTextPrimary,
                        unfocusedTextColor = DeskTextPrimary
                    )
                )
            }

            Button(
                onClick = {
                    if (onAddWebApp(appName, appUrl)) {
                        appName = ""
                        appUrl = ""
                    }
                },
                enabled = appName.isNotBlank() && appUrl.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = OnePlusRed,
                    contentColor = Color.White,
                    disabledContainerColor = DeskSurfaceElevated,
                    disabledContentColor = DeskTextSecondary
                )
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Añadir Web App al Escritorio", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }

            if (customWebApps.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    customWebApps.forEach { webApp ->
                        Surface(
                            color = DeskSurfaceElevated,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                DesktopAppBadgeIcon(
                                    webApp = webApp,
                                    builtInKind = null,
                                    iconCache = iconCache,
                                    size = 28.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = webApp.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = DeskTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = webApp.url,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = DeskTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveWebApp(webApp.id) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Eliminar Web App",
                                        tint = DeskTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = DeskBorderSubtle)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = if (hasLinkedFolder) DeskSuccessGreen else OnePlusRed,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Carpeta de archivos del escritorio",
                            style = MaterialTheme.typography.titleMedium,
                            color = DeskTextPrimary
                        )
                        Text(
                            text = if (hasLinkedFolder) {
                                "Carpeta vinculada · Explora fotos y textos en el monitor"
                            } else {
                                "Vincula Descargas, Documentos o Fotos (SAF oficial)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = DeskTextSecondary
                        )
                    }
                }
                if (hasLinkedFolder) {
                    IconButton(onClick = onClearFilesFolder, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Desvincular carpeta",
                            tint = DeskTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onPickFilesFolder,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, DeskBorderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = DeskTextPrimary)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    tint = OnePlusRed,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (hasLinkedFolder) "Cambiar carpeta vinculada" else "Vincular carpeta de archivos")
            }
        }
    }
}

@Composable
private fun WindowProfileCard(
    selectedProfile: WindowSizeProfile,
    onSelectProfile: (WindowSizeProfile) -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = DeskSurface),
        border = BorderStroke(1.dp, DeskBorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AspectRatio,
                    contentDescription = null,
                    tint = OnePlusRed,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "Tamaño inicial de ventanas",
                        style = MaterialTheme.typography.titleMedium,
                        color = DeskTextPrimary
                    )
                    Text(
                        text = "Con apertura en cascada automática para evitar superposición",
                        style = MaterialTheme.typography.bodySmall,
                        color = DeskTextSecondary
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(WindowSizeProfile.entries) { profile ->
                    val selected = profile == selectedProfile
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectProfile(profile) },
                        label = {
                            Text(
                                text = profile.label,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = OnePlusRed,
                            selectedLabelColor = Color.White,
                            containerColor = DeskSurfaceElevated,
                            labelColor = DeskTextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = DeskBorderSubtle,
                            selectedBorderColor = OnePlusRed
                        )
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlockedLaunchPolicyCard(
    selectedBehavior: BlockedLaunchBehavior,
    onSelectBehavior: (BlockedLaunchBehavior) -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = DeskSurface),
        border = BorderStroke(1.dp, DeskBorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = null,
                    tint = OnePlusRed,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "Si ColorOS bloquea una app externa",
                        style = MaterialTheme.typography.titleMedium,
                        color = DeskTextPrimary
                    )
                    Text(
                        text = selectedBehavior.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = DeskTextSecondary
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BlockedLaunchBehavior.entries.forEach { behavior ->
                    val selected = behavior == selectedBehavior
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectBehavior(behavior) },
                        label = {
                            Text(
                                text = behavior.label,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = OnePlusRed,
                            selectedLabelColor = Color.White,
                            containerColor = DeskSurfaceElevated,
                            labelColor = DeskTextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = DeskBorderSubtle,
                            selectedBorderColor = OnePlusRed
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun SecondaryLauncherBridgeCard(
    isBridgeEnabled: Boolean,
    isDefaultHomeRoleHeld: Boolean,
    onToggleBridge: (Boolean) -> Unit,
    onOpenHomeSettings: () -> Unit,
    onOpenDisplaySettings: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = DeskSurface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isDefaultHomeRoleHeld) DeskSuccessGreen.copy(alpha = 0.55f) else DeskBorderSubtle
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Home,
                        contentDescription = null,
                        tint = if (isDefaultHomeRoleHeld) DeskSuccessGreen else OnePlusRed,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Launcher Secundario (estilo Taskbar)",
                            style = MaterialTheme.typography.titleMedium,
                            color = DeskTextPrimary
                        )
                        Text(
                            text = if (isDefaultHomeRoleHeld) {
                                "ROLE_HOME activo · Tu celular sigue usando tu launcher normal"
                            } else {
                                "Método oficial Android Nivel 1 (sin root ni Shizuku)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = DeskTextSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = if (isDefaultHomeRoleHeld) {
                        DeskSuccessGreen.copy(alpha = 0.16f)
                    } else {
                        DeskSurfaceElevated
                    },
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = if (isDefaultHomeRoleHeld) "Home activo" else "Opcional",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isDefaultHomeRoleHeld) DeskSuccessGreen else DeskTextSecondary
                    )
                }
            }

            Surface(
                color = DeskSurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Así funcionan apps como Taskbar o Smart Dock: activan un puente Home transparente que mantiene tu launcher original de OnePlus en el teléfono, pero autoriza a Android a abrir OnePlusDesk como SECONDARY_HOME en el monitor externo si tu versión de ColorOS 17 permite ventanas externas.",
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = DeskTextSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Habilitar puente de App de inicio",
                        style = MaterialTheme.typography.titleMedium,
                        color = DeskTextPrimary
                    )
                    Text(
                        text = "Desactivado por defecto para no alterar tu launcher hasta que quieras probarlo",
                        style = MaterialTheme.typography.bodySmall,
                        color = DeskTextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = isBridgeEnabled,
                    onCheckedChange = onToggleBridge,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = OnePlusRed,
                        uncheckedThumbColor = DeskTextSecondary,
                        uncheckedTrackColor = DeskSurfaceElevated
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenHomeSettings,
                    enabled = isBridgeEnabled || isDefaultHomeRoleHeld,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    border = BorderStroke(1.dp, if (isBridgeEnabled) OnePlusRed.copy(alpha = 0.65f) else DeskBorderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DeskTextPrimary)
                ) {
                    Text("App de Inicio", fontSize = 12.sp, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenDisplaySettings,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    border = BorderStroke(1.dp, DeskBorderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DeskTextPrimary)
                ) {
                    Text("Ajustes Pantalla", fontSize = 12.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun OnePlusSetupGuideCard(
    notificationGranted: Boolean,
    overlayGranted: Boolean,
    onOpenAppInfo: () -> Unit,
    onOpenOverlayPermission: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    onOpenNotificationAccess: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = DeskSurface),
        border = BorderStroke(1.dp, DeskBorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeveloperMode,
                    contentDescription = null,
                    tint = OnePlusRed,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = "Guía rápida OnePlus 15 (ColorOS 17)",
                        style = MaterialTheme.typography.titleMedium,
                        color = DeskTextPrimary
                    )
                    Text(
                        text = "Ajustes clave de ColorOS 17 para escritorio y permisos",
                        style = MaterialTheme.typography.bodySmall,
                        color = DeskTextSecondary
                    )
                }
            }

            Surface(
                color = DeskSurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "1) En Info de la app (si un permiso sale gris):",
                        style = MaterialTheme.typography.labelMedium,
                        color = OnePlusRed
                    )
                    GuideBullet("• Menú ⋮ (arriba derecha) → Permitir ajustes restringidos")
                    GuideBullet("• Uso de batería → Permitir actividad en segundo plano")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "2) En Opciones de desarrollador activa:",
                        style = MaterialTheme.typography.labelMedium,
                        color = DeskTextPrimary
                    )
                    GuideBullet("• Activar funciones de experiencia de escritorio / Modo escritorio")
                    GuideBullet("• Habilitar ventanas de forma libre en la pantalla secundaria")
                    GuideBullet("• Forzar que las actividades cambien de tamaño")
                    GuideBullet("• Desactivar supervisión de permisos (ColorOS)")
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Reinicia el OnePlus 15 tras cambiar Opciones de desarrollador. Mientras los monitores estén en modo Presentación, usa la tarjeta 'Mouse y Teclado en Monitores' arriba.",
                        style = MaterialTheme.typography.bodySmall,
                        color = DeskTextSecondary
                    )
                }
            }

            OutlinedButton(
                onClick = onOpenAppInfo,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, DeskBorderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = DeskTextPrimary)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Layers,
                    contentDescription = null,
                    tint = OnePlusRed,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Abrir Info de OnePlusDesk (Ajustes restringidos / Batería)")
            }

            OutlinedButton(
                onClick = onOpenDeveloperOptions,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, DeskBorderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = DeskTextPrimary)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeveloperMode,
                    contentDescription = null,
                    tint = OnePlusRed,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Abrir Opciones de desarrollador")
            }

            HorizontalDivider(color = DeskBorderSubtle)

            // Overlay permission row (keeps monitors alive while using phone freely)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = if (overlayGranted) DeskSuccessGreen else DeskWarningAmber,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Mostrar sobre otras apps",
                            style = MaterialTheme.typography.titleMedium,
                            color = DeskTextPrimary
                        )
                        Text(
                            text = if (overlayGranted) {
                                "Concedido · Los monitores siguen activos al usar tu celular"
                            } else {
                                "Permite minimizar OnePlusDesk y seguir usando tu celular"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = DeskTextSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = if (overlayGranted) {
                        DeskSuccessGreen.copy(alpha = 0.16f)
                    } else {
                        DeskWarningAmber.copy(alpha = 0.16f)
                    },
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = if (overlayGranted) "Activo" else "Pendiente",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (overlayGranted) DeskSuccessGreen else DeskWarningAmber
                    )
                }
            }

            OutlinedButton(
                onClick = onOpenOverlayPermission,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, DeskBorderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = DeskTextPrimary)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Layers,
                    contentDescription = null,
                    tint = if (overlayGranted) DeskSuccessGreen else OnePlusRed,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (overlayGranted) "Gestionar permiso de superposición" else "Conceder permiso 'Mostrar sobre otras apps'"
                )
            }

            HorizontalDivider(color = DeskBorderSubtle)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (notificationGranted) {
                            Icons.Rounded.NotificationsActive
                        } else {
                            Icons.Rounded.NotificationsOff
                        },
                        contentDescription = null,
                        tint = if (notificationGranted) DeskSuccessGreen else DeskWarningAmber,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Acceso a notificaciones",
                            style = MaterialTheme.typography.titleMedium,
                            color = DeskTextPrimary
                        )
                        Text(
                            text = if (notificationGranted) {
                                "Permiso concedido · Notificaciones activas en la barra"
                            } else {
                                "Permiso pendiente · Actívalo para ver notificaciones en el monitor"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = DeskTextSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = if (notificationGranted) {
                        DeskSuccessGreen.copy(alpha = 0.16f)
                    } else {
                        DeskWarningAmber.copy(alpha = 0.16f)
                    },
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = if (notificationGranted) "Activo" else "Pendiente",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (notificationGranted) DeskSuccessGreen else DeskWarningAmber
                    )
                }
            }

            OutlinedButton(
                onClick = onOpenNotificationAccess,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, DeskBorderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = DeskTextPrimary)
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = if (notificationGranted) DeskSuccessGreen else OnePlusRed,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (notificationGranted) "Gestionar acceso a notificaciones" else "Conceder acceso a notificaciones"
                )
            }
        }
    }
}

@Composable
private fun GuideBullet(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = DeskTextPrimary,
        fontWeight = FontWeight.Medium
    )
}

@Composable
private fun WallpaperSelectorCard(
    wallpaper: WallpaperSelection,
    iconCache: AppIconCache,
    onSelectPreset: (WallpaperPreset) -> Unit,
    onPickGallery: () -> Unit
) {
    val customBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = wallpaper.customImageUri
    ) {
        val uri = wallpaper.customImageUri
        value = if (uri != null) iconCache.loadWallpaper(uri, 480, 270) else null
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = DeskSurface),
        border = BorderStroke(1.dp, DeskBorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Wallpaper,
                        contentDescription = null,
                        tint = OnePlusRed,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Fondo de pantalla",
                            style = MaterialTheme.typography.titleMedium,
                            color = DeskTextPrimary
                        )
                        Text(
                            text = if (wallpaper.customImageUri != null) {
                                "Imagen personalizada de la galería"
                            } else {
                                wallpaper.preset.title
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = DeskTextSecondary
                        )
                    }
                }

                OutlinedButton(
                    onClick = onPickGallery,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    border = BorderStroke(
                        1.dp,
                        if (wallpaper.customImageUri != null) OnePlusRed else DeskBorderSubtle
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DeskTextPrimary)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Image,
                        contentDescription = null,
                        tint = OnePlusRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Galería", fontSize = 12.sp)
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (customBitmap != null) {
                    item(key = "custom_wallpaper") {
                        Box(
                            modifier = Modifier
                                .size(width = 124.dp, height = 74.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(2.dp, OnePlusRed, RoundedCornerShape(12.dp))
                                .clickable(onClick = onPickGallery)
                        ) {
                            Image(
                                bitmap = customBitmap!!,
                                contentDescription = "Fondo personalizado",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.25f))
                            )
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = OnePlusRed,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(18.dp)
                            )
                            Text(
                                text = "Galería",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp)
                            )
                        }
                    }
                }

                items(WallpaperPreset.entries, key = { it.id }) { preset ->
                    val isSelected = wallpaper.customImageUri == null && wallpaper.preset == preset
                    Box(
                        modifier = Modifier
                            .size(width = 124.dp, height = 74.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.linearGradient(preset.colors))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) OnePlusRed else DeskBorderSubtle,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onSelectPreset(preset) }
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = OnePlusRed,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(18.dp)
                            )
                        }
                        Text(
                            text = preset.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(8.dp)
                        )
                    }
                }
            }
        }
    }
}
