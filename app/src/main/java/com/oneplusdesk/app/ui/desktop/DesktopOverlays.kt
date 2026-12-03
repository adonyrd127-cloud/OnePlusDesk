package com.oneplusdesk.app.ui.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oneplusdesk.app.data.AppIconCache
import com.oneplusdesk.app.data.AppInfo
import com.oneplusdesk.app.data.DesktopWebApp
import com.oneplusdesk.app.data.WallpaperPreset
import com.oneplusdesk.app.data.WallpaperSelection
import com.oneplusdesk.app.display.WindowSizeProfile
import com.oneplusdesk.app.service.DesktopNotificationItem
import com.oneplusdesk.app.service.SystemStatus
import com.oneplusdesk.app.ui.theme.DeskBorderHighlight
import com.oneplusdesk.app.ui.theme.DeskBorderSubtle
import com.oneplusdesk.app.ui.theme.DeskGlassSurface
import com.oneplusdesk.app.ui.theme.DeskGlassSurfaceLight
import com.oneplusdesk.app.ui.theme.DeskSurfaceElevated
import com.oneplusdesk.app.ui.theme.DeskTextPrimary
import com.oneplusdesk.app.ui.theme.DeskTextSecondary
import com.oneplusdesk.app.ui.theme.OnePlusRed
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun StartMenuOverlay(
    searchQuery: String,
    filteredApps: List<AppInfo>,
    webApps: List<DesktopWebApp> = emptyList(),
    pinnedPackageSet: Set<String>,
    desktopShortcutPackageSet: Set<String>,
    defaultWindowProfile: WindowSizeProfile,
    iconCache: AppIconCache,
    onSearchQueryChange: (String) -> Unit,
    onLaunchFirstResult: () -> Unit,
    onDismiss: () -> Unit,
    onLaunchApp: (String, WindowSizeProfile?) -> Unit,
    onOpenWebApp: (DesktopWebApp) -> Unit = {},
    onOpenAppContextMenu: (AppInfo, Boolean, Boolean) -> Unit,
    onSelectDefaultProfile: (WindowSizeProfile) -> Unit,
    onExitDesktop: (() -> Unit)? = null,
    onSearchFieldFocusChanged: (Boolean) -> Unit = {},
    isOverlayWindowFocusable: Boolean = false,
    modifier: Modifier = Modifier
) {
    val searchFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        searchFocusRequester.requestFocus()
    }

    LaunchedEffect(isOverlayWindowFocusable) {
        if (isOverlayWindowFocusable) {
            searchFocusRequester.requestFocus()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onSearchFieldFocusChanged(false)
        }
    }

    Surface(
        modifier = modifier
            .width(560.dp)
            .heightIn(min = 380.dp, max = 560.dp),
        shape = RoundedCornerShape(18.dp),
        color = DeskGlassSurface,
        border = BorderStroke(1.dp, DeskBorderHighlight),
        shadowElevation = 20.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(searchFocusRequester)
                    .onFocusChanged { onSearchFieldFocusChanged(it.isFocused) }
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown) {
                            when (event.key) {
                                Key.Enter, Key.NumPadEnter -> {
                                    onLaunchFirstResult()
                                    true
                                }

                                Key.Escape -> {
                                    onDismiss()
                                    true
                                }

                                else -> false
                            }
                        } else {
                            false
                        }
                    },
                placeholder = {
                    Text(
                        text = "Buscar aplicaciones… (Enter para abrir, Esc para cerrar)",
                        color = DeskTextSecondary,
                        fontSize = 13.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = OnePlusRed
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Limpiar búsqueda",
                                tint = DeskTextSecondary
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { onLaunchFirstResult() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = DeskGlassSurfaceLight,
                    unfocusedContainerColor = DeskGlassSurfaceLight,
                    focusedBorderColor = OnePlusRed,
                    unfocusedBorderColor = DeskBorderSubtle,
                    focusedTextColor = DeskTextPrimary,
                    unfocusedTextColor = DeskTextPrimary,
                    cursorColor = OnePlusRed
                )
            )

            if (webApps.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Web Apps de escritorio (abren directo en el monitor):",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnePlusRed,
                        fontWeight = FontWeight.SemiBold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(webApps, key = { it.id }) { webApp ->
                            Surface(
                                color = DeskSurfaceElevated,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, DeskBorderSubtle),
                                modifier = Modifier.clickable { onOpenWebApp(webApp) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = webApp.icon(),
                                        contentDescription = null,
                                        tint = OnePlusRed,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = webApp.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = DeskTextPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Ventana por defecto:",
                    style = MaterialTheme.typography.labelSmall,
                    color = DeskTextSecondary
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(WindowSizeProfile.entries) { profile ->
                        val selected = profile == defaultWindowProfile
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectDefaultProfile(profile) },
                            label = {
                                Text(
                                    text = profile.shortLabel,
                                    fontSize = 11.sp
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

            HorizontalDivider(color = DeskBorderSubtle)

            if (filteredApps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (searchQuery.isBlank()) {
                            "Cargando aplicaciones instaladas…"
                        } else {
                            "No se encontraron aplicaciones para \"$searchQuery\""
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = DeskTextSecondary
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 96.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(filteredApps, key = { it.packageName }) { app ->
                        val isPinned = app.packageName in pinnedPackageSet
                        val isOnDesktop = app.packageName in desktopShortcutPackageSet
                        StartMenuAppTile(
                            app = app,
                            iconCache = iconCache,
                            onLaunchDefault = { onLaunchApp(app.packageName, null) },
                            onOpenContextMenu = { onOpenAppContextMenu(app, isPinned, isOnDesktop) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${filteredApps.size} aplicaciones · Clic derecho para opciones",
                    style = MaterialTheme.typography.labelSmall,
                    color = DeskTextSecondary
                )
                if (onExitDesktop != null) {
                    TextButton(
                        onClick = onExitDesktop,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                            contentDescription = null,
                            tint = OnePlusRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Salir al panel",
                            color = OnePlusRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StartMenuAppTile(
    app: AppInfo,
    iconCache: AppIconCache,
    onLaunchDefault: () -> Unit,
    onOpenContextMenu: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.04f))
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
            size = 44.dp
        )
        Text(
            text = app.label,
            style = MaterialTheme.typography.labelSmall,
            color = DeskTextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun NotificationPanelOverlay(
    notifications: List<DesktopNotificationItem>,
    isAccessGranted: Boolean,
    iconCache: AppIconCache,
    onDismissNotification: (String) -> Unit,
    onDismissAll: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    Surface(
        modifier = modifier
            .width(380.dp)
            .heightIn(min = 240.dp, max = 520.dp),
        shape = RoundedCornerShape(18.dp),
        color = DeskGlassSurface,
        border = BorderStroke(1.dp, DeskBorderHighlight),
        shadowElevation = 20.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    Text(
                        text = "Notificaciones",
                        style = MaterialTheme.typography.titleMedium,
                        color = DeskTextPrimary
                    )
                    if (notifications.isNotEmpty()) {
                        Surface(
                            color = OnePlusRed,
                            shape = CircleShape
                        ) {
                            Text(
                                text = notifications.size.toString(),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (notifications.isNotEmpty()) {
                        TextButton(onClick = onDismissAll) {
                            Icon(
                                imageVector = Icons.Rounded.ClearAll,
                                contentDescription = null,
                                tint = OnePlusRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Limpiar", color = OnePlusRed, fontSize = 12.sp)
                        }
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar panel",
                            tint = DeskTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = DeskBorderSubtle)

            if (!isAccessGranted) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsOff,
                        contentDescription = null,
                        tint = OnePlusRed,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "Permiso de acceso a notificaciones desactivado",
                        style = MaterialTheme.typography.titleMedium,
                        color = DeskTextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Activa OnePlusDesk en Acceso a notificaciones para leer y descartar alertas en tiempo real.",
                        style = MaterialTheme.typography.bodySmall,
                        color = DeskTextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onOpenNotificationSettings,
                        colors = ButtonDefaults.buttonColors(containerColor = OnePlusRed),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Abrir ajustes")
                    }
                }
            } else if (notifications.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Sin notificaciones activas",
                        style = MaterialTheme.typography.bodyMedium,
                        color = DeskTextSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(notifications, key = { it.key }) { item ->
                        Surface(
                            color = DeskGlassSurfaceLight,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, DeskBorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                CachedAppIcon(
                                    packageName = item.packageName,
                                    iconCache = iconCache,
                                    size = 32.dp
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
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
                                            text = timeFormatter.format(Date(item.postTime)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = DeskTextSecondary
                                        )
                                    }
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = DeskTextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (item.text.isNotEmpty()) {
                                        Text(
                                            text = item.text,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = DeskTextSecondary,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (item.isClearable) {
                                    IconButton(
                                        onClick = { onDismissNotification(item.key) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Descartar notificación",
                                            tint = DeskTextSecondary,
                                            modifier = Modifier.size(16.dp)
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
}

@Composable
fun VolumePopupOverlay(
    systemStatus: SystemStatus,
    onVolumeChange: (Int) -> Unit,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier
) {
    val maxVol = systemStatus.maxMediaVolume.coerceAtLeast(1)
    val percent = ((systemStatus.mediaVolume.toFloat() / maxVol) * 100f).roundToInt()

    Surface(
        modifier = modifier.width(300.dp),
        shape = RoundedCornerShape(16.dp),
        color = DeskGlassSurface,
        border = BorderStroke(1.dp, DeskBorderHighlight),
        shadowElevation = 20.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Volumen multimedia",
                    style = MaterialTheme.typography.titleMedium,
                    color = DeskTextPrimary
                )
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.labelMedium,
                    color = OnePlusRed,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(DeskSurfaceElevated)
                ) {
                    Icon(
                        imageVector = if (systemStatus.isMuted || systemStatus.mediaVolume == 0) {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = "Silenciar o activar audio",
                        tint = if (systemStatus.isMuted) OnePlusRed else DeskTextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Slider(
                    value = systemStatus.mediaVolume.toFloat(),
                    onValueChange = { onVolumeChange(it.roundToInt()) },
                    valueRange = 0f..maxVol.toFloat(),
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = OnePlusRed,
                        activeTrackColor = OnePlusRed,
                        inactiveTrackColor = DeskSurfaceElevated
                    )
                )
            }
        }
    }
}

@Composable
fun QuickWallpaperOverlay(
    currentWallpaper: WallpaperSelection,
    onSelectPreset: (WallpaperPreset) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.width(420.dp),
        shape = RoundedCornerShape(18.dp),
        color = DeskGlassSurface,
        border = BorderStroke(1.dp, DeskBorderHighlight),
        shadowElevation = 20.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Fondo de escritorio",
                    style = MaterialTheme.typography.titleMedium,
                    color = DeskTextPrimary
                )
                IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cerrar",
                        tint = DeskTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.height(176.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(WallpaperPreset.entries, key = { it.id }) { preset ->
                    val selected = currentWallpaper.customImageUri == null && currentWallpaper.preset == preset
                    Box(
                        modifier = Modifier
                            .height(78.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Brush.linearGradient(preset.colors))
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) OnePlusRed else DeskBorderSubtle,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectPreset(preset) }
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = OnePlusRed,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(16.dp)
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
                                .padding(6.dp)
                        )
                    }
                }
            }
        }
    }
}
