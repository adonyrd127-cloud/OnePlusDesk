package com.oneplusdesk.app.ui.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oneplusdesk.app.data.AppIconCache
import com.oneplusdesk.app.data.AppInfo
import com.oneplusdesk.app.display.ExternalDisplayInfo
import com.oneplusdesk.app.display.WindowSizeProfile
import com.oneplusdesk.app.service.NetworkType
import com.oneplusdesk.app.service.SystemStatus
import com.oneplusdesk.app.ui.theme.DeskBorderSubtle
import com.oneplusdesk.app.ui.theme.DeskSuccessGreen
import com.oneplusdesk.app.ui.theme.DeskTaskbarSurface
import com.oneplusdesk.app.ui.theme.DeskTextPrimary
import com.oneplusdesk.app.ui.theme.DeskTextSecondary
import com.oneplusdesk.app.ui.theme.OnePlusRed
import com.oneplusdesk.app.viewmodel.DesktopOverlay
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DesktopTaskbar(
    pinnedApps: List<AppInfo>,
    openWindows: List<FloatingWindow> = emptyList(),
    desktopShortcutPackageSet: Set<String>,
    notificationCount: Int,
    systemStatus: SystemStatus,
    externalDisplay: ExternalDisplayInfo?,
    activeOverlay: DesktopOverlay,
    iconCache: AppIconCache,
    onToggleStartMenu: () -> Unit,
    onToggleNotifications: () -> Unit,
    onToggleVolume: () -> Unit,
    onLaunchApp: (String, WindowSizeProfile?) -> Unit,
    onOpenAppContextMenu: (AppInfo, Boolean, Boolean) -> Unit,
    onToggleWindow: (FloatingWindow) -> Unit = {},
    onCloseWindow: (FloatingWindow) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(DeskTaskbarSurface)
    ) {
        HorizontalDivider(thickness = 1.dp, color = DeskBorderSubtle)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left section: Start Menu button + Pinned apps bar
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val startActive = activeOverlay == DesktopOverlay.START_MENU
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (startActive) OnePlusRed else Color.White.copy(alpha = 0.08f))
                        .clickable(onClick = onToggleStartMenu),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = "Menú Inicio",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .width(1.dp)
                        .height(24.dp)
                        .background(DeskBorderSubtle)
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    pinnedApps.forEach { app ->
                        val isOnDesktop = app.packageName in desktopShortcutPackageSet
                        TaskbarPinnedAppItem(
                            app = app,
                            iconCache = iconCache,
                            onLaunchDefault = { onLaunchApp(app.packageName, null) },
                            onOpenContextMenu = { onOpenAppContextMenu(app, true, isOnDesktop) }
                        )
                    }

                    if (openWindows.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .width(1.dp)
                                .height(22.dp)
                                .background(DeskBorderSubtle)
                        )
                        val activeTop = openWindows.lastOrNull { !it.isMinimized }
                        openWindows.forEach { win ->
                            val isActive = win === activeTop
                            Surface(
                                color = when {
                                    isActive -> OnePlusRed.copy(alpha = 0.24f)
                                    win.isMinimized -> Color.White.copy(alpha = 0.04f)
                                    else -> Color.White.copy(alpha = 0.10f)
                                },
                                shape = RoundedCornerShape(9.dp),
                                modifier = Modifier
                                    .height(34.dp)
                                    .desktopPointerActions(
                                        onClick = { onToggleWindow(win) },
                                        onContextMenu = { onCloseWindow(win) }
                                    )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = win.icon(),
                                        contentDescription = null,
                                        tint = if (isActive) OnePlusRed else DeskTextPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = win.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (win.isMinimized) DeskTextSecondary else DeskTextPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Right section: System Tray
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (externalDisplay != null) {
                    Surface(
                        color = Color.White.copy(alpha = 0.06f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${externalDisplay.resolutionLabel} · ${externalDisplay.refreshRateLabel}",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = DeskTextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(2.dp))
                }

                // Volume button
                val volumeActive = activeOverlay == DesktopOverlay.VOLUME
                val volumeIcon = when {
                    systemStatus.isMuted || systemStatus.mediaVolume == 0 -> Icons.AutoMirrored.Rounded.VolumeOff
                    systemStatus.mediaVolume < systemStatus.maxMediaVolume / 2 -> Icons.AutoMirrored.Rounded.VolumeDown
                    else -> Icons.AutoMirrored.Rounded.VolumeUp
                }
                TrayIconButton(
                    active = volumeActive,
                    onClick = onToggleVolume
                ) {
                    Icon(
                        imageVector = volumeIcon,
                        contentDescription = "Volumen",
                        tint = if (volumeActive) OnePlusRed else DeskTextPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }

                // Network indicator
                val networkIcon = when (systemStatus.networkType) {
                    NetworkType.WIFI -> Icons.Rounded.Wifi
                    NetworkType.ETHERNET -> Icons.Rounded.SettingsEthernet
                    NetworkType.CELLULAR -> Icons.Rounded.SignalCellularAlt
                    NetworkType.OFFLINE -> Icons.Rounded.WifiOff
                }
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = networkIcon,
                        contentDescription = "Estado de red",
                        tint = if (systemStatus.networkType == NetworkType.OFFLINE) {
                            DeskTextSecondary
                        } else {
                            DeskTextPrimary
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Battery indicator
                Row(
                    modifier = Modifier
                        .height(34.dp)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = if (systemStatus.isCharging) {
                            Icons.Rounded.BatteryChargingFull
                        } else {
                            Icons.Rounded.BatteryStd
                        },
                        contentDescription = "Batería",
                        tint = if (systemStatus.isCharging) {
                            DeskSuccessGreen
                        } else if (systemStatus.batteryLevel <= 15) {
                            OnePlusRed
                        } else {
                            DeskTextPrimary
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "${systemStatus.batteryLevel}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = DeskTextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                }

                // Notifications button with badge
                val notifActive = activeOverlay == DesktopOverlay.NOTIFICATIONS
                TrayIconButton(
                    active = notifActive,
                    onClick = onToggleNotifications
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Notifications,
                            contentDescription = "Notificaciones",
                            tint = if (notifActive) OnePlusRed else DeskTextPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                        if (notificationCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 6.dp, y = (-5).dp)
                                    .clip(CircleShape)
                                    .background(OnePlusRed)
                                    .padding(horizontal = 4.dp, vertical = 1.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (notificationCount > 99) "99+" else notificationCount.toString(),
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 10.sp
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .padding(horizontal = 2.dp)
                        .width(1.dp)
                        .height(22.dp)
                        .background(DeskBorderSubtle)
                )

                // Live Clock & Date
                LiveClockSection(onClick = onToggleNotifications)
            }
        }
    }
}

@Composable
private fun TaskbarPinnedAppItem(
    app: AppInfo,
    iconCache: AppIconCache,
    onLaunchDefault: () -> Unit,
    onOpenContextMenu: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .desktopPointerActions(
                onClick = onLaunchDefault,
                onContextMenu = onOpenContextMenu
            ),
        contentAlignment = Alignment.Center
    ) {
        CachedAppIcon(
            packageName = app.packageName,
            iconCache = iconCache,
            size = 28.dp
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 2.dp)
                .size(width = 8.dp, height = 2.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.45f))
        )
    }
}

@Composable
private fun TrayIconButton(
    active: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) Color.White.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun LiveClockSection(onClick: () -> Unit) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Align wakeups strictly to minute boundaries (60x fewer CPU wakeups than 1s polling)
    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            nowMillis = now
            val msUntilNextMinute = (60_000L - (now % 60_000L)) + 25L
            delay(msUntilNextMinute)
        }
    }

    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dateFormat = remember { SimpleDateFormat("dd MMM", Locale.getDefault()) }
    val currentDate = remember(nowMillis / 60_000L) { Date(nowMillis) }

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = timeFormat.format(currentDate),
            style = MaterialTheme.typography.labelMedium,
            color = DeskTextPrimary,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 14.sp
        )
        Text(
            text = dateFormat.format(currentDate),
            style = MaterialTheme.typography.labelSmall,
            color = DeskTextSecondary,
            fontSize = 10.sp,
            lineHeight = 12.sp
        )
    }
}
