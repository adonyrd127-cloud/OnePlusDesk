package com.oneplusdesk.app.ui.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.DesktopWindows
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oneplusdesk.app.display.ExternalDisplayInfo
import com.oneplusdesk.app.service.NetworkType
import com.oneplusdesk.app.ui.theme.DeskBorderHighlight
import com.oneplusdesk.app.ui.theme.DeskBorderSubtle
import com.oneplusdesk.app.ui.theme.DeskGlassSurface
import com.oneplusdesk.app.ui.theme.DeskGlassSurfaceLight
import com.oneplusdesk.app.ui.theme.DeskSuccessGreen
import com.oneplusdesk.app.ui.theme.DeskTaskbarSurface
import com.oneplusdesk.app.ui.theme.DeskTextPrimary
import com.oneplusdesk.app.ui.theme.DeskTextSecondary
import com.oneplusdesk.app.ui.theme.OnePlusRed
import com.oneplusdesk.app.viewmodel.DesktopViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Clean companion OnePlusDesk desktop surface rendered on secondary external monitors
 * while the user actively works on the primary interactive desktop monitor.
 */
@Composable
fun SecondaryMonitorDesktopScreen(
    viewModel: DesktopViewModel,
    monitorInfo: ExternalDisplayInfo
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val notifTimeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    Box(modifier = Modifier.fillMaxSize()) {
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
                    .padding(32.dp)
            ) {
                // Top-left brand + monitor info pill
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = DeskGlassSurface,
                    border = BorderStroke(1.dp, DeskBorderSubtle),
                    modifier = Modifier.align(Alignment.TopStart)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DesktopWindows,
                            contentDescription = null,
                            tint = OnePlusRed,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "ONEPLUS DESK",
                            style = MaterialTheme.typography.labelMedium,
                            color = DeskTextPrimary,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "·  ${monitorInfo.name} (${monitorInfo.resolutionLabel} @ ${monitorInfo.refreshRateLabel})",
                            style = MaterialTheme.typography.labelSmall,
                            color = DeskTextSecondary
                        )
                    }
                }

                // Center-left ambient clock & date widget (isolated scope to avoid recomposing wallpaper/notifications)
                SecondaryAmbientClock(modifier = Modifier.align(Alignment.CenterStart))

                // Right-side live notifications feed widget
                Surface(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(360.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = DeskGlassSurface,
                    border = BorderStroke(1.dp, DeskBorderHighlight)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Notifications,
                                    contentDescription = null,
                                    tint = OnePlusRed,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Notificaciones en vivo",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = DeskTextPrimary
                                )
                            }
                            if (state.notifications.isNotEmpty()) {
                                Surface(color = OnePlusRed, shape = CircleShape) {
                                    Text(
                                        text = state.notifications.size.toString(),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = DeskBorderSubtle)

                        if (state.notifications.isEmpty()) {
                            Text(
                                text = "Sin notificaciones pendientes",
                                style = MaterialTheme.typography.bodySmall,
                                color = DeskTextSecondary,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        } else {
                            state.notifications.take(5).forEach { item ->
                                Surface(
                                    color = DeskGlassSurfaceLight,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, DeskBorderSubtle),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CachedAppIcon(
                                            packageName = item.packageName,
                                            iconCache = viewModel.iconCache,
                                            size = 28.dp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = item.appName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = OnePlusRed,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = notifTimeFormat.format(Date(item.postTime)),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = DeskTextSecondary
                                                )
                                            }
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = DeskTextPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (item.text.isNotEmpty()) {
                                                Text(
                                                    text = item.text,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = DeskTextSecondary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Matching 52dp translucent bottom taskbar strip
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .background(DeskTaskbarSurface)
            ) {
                HorizontalDivider(thickness = 1.dp, color = DeskBorderSubtle)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(OnePlusRed)
                        )
                        Text(
                            text = "Escritorio extendido · ${monitorInfo.name}",
                            style = MaterialTheme.typography.labelMedium,
                            color = DeskTextPrimary
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val netIcon = when (state.systemStatus.networkType) {
                            NetworkType.WIFI -> Icons.Rounded.Wifi
                            NetworkType.ETHERNET -> Icons.Rounded.SettingsEthernet
                            NetworkType.CELLULAR -> Icons.Rounded.SignalCellularAlt
                            NetworkType.OFFLINE -> Icons.Rounded.WifiOff
                        }
                        Icon(
                            imageVector = netIcon,
                            contentDescription = null,
                            tint = DeskTextPrimary,
                            modifier = Modifier.size(18.dp)
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (state.systemStatus.isCharging) {
                                    Icons.Rounded.BatteryChargingFull
                                } else {
                                    Icons.Rounded.BatteryStd
                                },
                                contentDescription = null,
                                tint = if (state.systemStatus.isCharging) DeskSuccessGreen else DeskTextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${state.systemStatus.batteryLevel}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = DeskTextPrimary
                            )
                        }

                        Spacer(modifier = Modifier.width(4.dp))
                        SecondaryCompactClock()
                    }
                }
            }
        }

        VirtualCursorOverlay(displayId = monitorInfo.displayId)
    }
}

@Composable
private fun SecondaryAmbientClock(modifier: Modifier = Modifier) {
    val nowMillis = rememberMinuteAlignedMillis()
    val bigTimeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val fullDateFormat = remember { SimpleDateFormat("EEEE, d 'de' MMMM", Locale.getDefault()) }
    val nowDate = remember(nowMillis / 60_000L) { Date(nowMillis) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = bigTimeFormat.format(nowDate),
            color = Color.White,
            fontSize = 84.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = (-2).sp
        )
        Text(
            text = fullDateFormat.format(nowDate).replaceFirstChar { it.uppercase() },
            color = DeskTextPrimary.copy(alpha = 0.85f),
            fontSize = 20.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun SecondaryCompactClock() {
    val nowMillis = rememberMinuteAlignedMillis()
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val nowDate = remember(nowMillis / 60_000L) { Date(nowMillis) }

    Text(
        text = timeFormat.format(nowDate),
        style = MaterialTheme.typography.labelMedium,
        color = DeskTextPrimary,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun rememberMinuteAlignedMillis(): Long {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            nowMillis = now
            val msUntilNextMinute = (60_000L - (now % 60_000L)) + 25L
            delay(msUntilNextMinute)
        }
    }
    return nowMillis
}
