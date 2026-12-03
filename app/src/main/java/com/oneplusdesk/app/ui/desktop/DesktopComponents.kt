package com.oneplusdesk.app.ui.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.CropLandscape
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oneplusdesk.app.data.AppIconCache
import com.oneplusdesk.app.data.AppInfo
import com.oneplusdesk.app.data.WallpaperSelection
import com.oneplusdesk.app.display.ExternalCursorController
import com.oneplusdesk.app.display.WindowSizeProfile
import com.oneplusdesk.app.ui.theme.DeskBorderHighlight
import com.oneplusdesk.app.ui.theme.DeskBorderSubtle
import com.oneplusdesk.app.ui.theme.DeskGlassSurface
import com.oneplusdesk.app.ui.theme.DeskSurfaceElevated
import com.oneplusdesk.app.ui.theme.DeskTextPrimary
import com.oneplusdesk.app.ui.theme.DeskTextSecondary
import com.oneplusdesk.app.ui.theme.OnePlusRed

sealed class DesktopContextMenuState {
    data object DesktopBackground : DesktopContextMenuState()
    data class AppTarget(
        val app: AppInfo,
        val isPinnedToTaskbar: Boolean,
        val isOnDesktop: Boolean
    ) : DesktopContextMenuState()
}

@OptIn(ExperimentalFoundationApi::class)
fun Modifier.desktopPointerActions(
    onClick: () -> Unit,
    onContextMenu: () -> Unit
): Modifier = composed {
    val currentContextMenu by rememberUpdatedState(onContextMenu)
    this
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                        event.changes.forEach { it.consume() }
                        currentContextMenu()
                    }
                }
            }
        }
        .combinedClickable(
            onClick = onClick,
            onLongClick = onContextMenu
        )
}

@Composable
fun CachedAppIcon(
    packageName: String,
    iconCache: AppIconCache,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val cached = iconCache.getCachedIcon(packageName)
    val bitmap by produceState<ImageBitmap?>(
        initialValue = cached,
        key1 = packageName
    ) {
        if (value == null) {
            value = iconCache.loadIcon(packageName)
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
                .background(DeskSurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = null,
                tint = DeskTextSecondary,
                modifier = Modifier.size(size * 0.55f)
            )
        }
    }
}

@Composable
fun DesktopWallpaperLayer(
    wallpaper: WallpaperSelection,
    iconCache: AppIconCache,
    modifier: Modifier = Modifier
) {
    val customBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = wallpaper.customImageUri
    ) {
        val uri = wallpaper.customImageUri
        value = if (uri != null) iconCache.loadWallpaper(uri, 1920, 1080) else null
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (customBitmap != null) {
            Image(
                bitmap = customBitmap!!,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.22f),
                                Color.Black.copy(alpha = 0.14f),
                                Color.Black.copy(alpha = 0.40f)
                            )
                        )
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = wallpaper.preset.colors,
                            start = Offset(0f, 0f),
                            end = Offset(1920f, 1080f)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                OnePlusRed.copy(alpha = 0.10f),
                                Color.Transparent
                            ),
                            center = Offset(1550f, 240f),
                            radius = 900f
                        )
                    )
            )
        }
    }
}

/**
 * In-tree Compose context menu (no separate PopupWindow sub-panel), guaranteeing 100% reliability
 * inside TYPE_APPLICATION_OVERLAY on ColorOS 17 and full clickability with our virtual cursor.
 */
@Composable
fun InTreeContextMenuOverlay(
    menuState: DesktopContextMenuState,
    defaultWindowProfile: WindowSizeProfile,
    onDismiss: () -> Unit,
    onOpenStartMenu: () -> Unit,
    onOpenWallpaperPicker: () -> Unit,
    onRefreshApps: () -> Unit,
    onSelectDefaultProfile: (WindowSizeProfile) -> Unit,
    onLaunchApp: (String, WindowSizeProfile?) -> Unit,
    onTogglePinTaskbar: (String) -> Unit,
    onToggleDesktopShortcut: (String) -> Unit,
    onExitDesktop: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.28f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .width(290.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(16.dp),
            color = DeskGlassSurface,
            border = BorderStroke(1.dp, DeskBorderHighlight),
            shadowElevation = 24.dp
        ) {
            Column(
                modifier = Modifier.padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                when (menuState) {
                    is DesktopContextMenuState.DesktopBackground -> {
                        Text(
                            text = "Escritorio OnePlusDesk",
                            style = MaterialTheme.typography.labelMedium,
                            color = OnePlusRed,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                        HorizontalDivider(color = DeskBorderSubtle)
                        InTreeMenuItem(
                            label = "Abrir Menú Inicio",
                            icon = Icons.Rounded.Apps,
                            iconTint = OnePlusRed
                        ) {
                            onDismiss()
                            onOpenStartMenu()
                        }
                        InTreeMenuItem(
                            label = "Cambiar fondo de pantalla",
                            icon = Icons.Rounded.Wallpaper
                        ) {
                            onDismiss()
                            onOpenWallpaperPicker()
                        }
                        InTreeMenuItem(
                            label = "Actualizar aplicaciones",
                            icon = Icons.Rounded.Refresh
                        ) {
                            onDismiss()
                            onRefreshApps()
                        }
                        HorizontalDivider(color = DeskBorderSubtle)
                        WindowSizeProfile.entries.forEach { profile ->
                            val selected = profile == defaultWindowProfile
                            InTreeMenuItem(
                                label = "Ventana: ${profile.label}" + if (selected) " ✓" else "",
                                icon = Icons.Rounded.AspectRatio,
                                iconTint = if (selected) OnePlusRed else DeskTextSecondary,
                                textColor = if (selected) OnePlusRed else DeskTextPrimary
                            ) {
                                onDismiss()
                                onSelectDefaultProfile(profile)
                            }
                        }
                        if (onExitDesktop != null) {
                            HorizontalDivider(color = DeskBorderSubtle)
                            InTreeMenuItem(
                                label = "Salir al panel del teléfono",
                                icon = Icons.AutoMirrored.Rounded.ExitToApp,
                                iconTint = OnePlusRed,
                                textColor = OnePlusRed
                            ) {
                                onDismiss()
                                onExitDesktop()
                            }
                        }
                    }

                    is DesktopContextMenuState.AppTarget -> {
                        Text(
                            text = menuState.app.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = OnePlusRed,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                        HorizontalDivider(color = DeskBorderSubtle)
                        InTreeMenuItem(
                            label = "Abrir en ventana",
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            iconTint = OnePlusRed
                        ) {
                            onDismiss()
                            onLaunchApp(menuState.app.packageName, null)
                        }
                        InTreeMenuItem(
                            label = "Abrir a la izquierda",
                            icon = Icons.AutoMirrored.Rounded.ViewSidebar
                        ) {
                            onDismiss()
                            onLaunchApp(menuState.app.packageName, WindowSizeProfile.LEFT_HALF)
                        }
                        InTreeMenuItem(
                            label = "Abrir a la derecha",
                            icon = Icons.AutoMirrored.Rounded.ViewSidebar
                        ) {
                            onDismiss()
                            onLaunchApp(menuState.app.packageName, WindowSizeProfile.RIGHT_HALF)
                        }
                        InTreeMenuItem(
                            label = "Abrir en pantalla grande",
                            icon = Icons.Rounded.CropLandscape
                        ) {
                            onDismiss()
                            onLaunchApp(menuState.app.packageName, WindowSizeProfile.LARGE_SCREEN)
                        }
                        HorizontalDivider(color = DeskBorderSubtle)
                        InTreeMenuItem(
                            label = if (menuState.isPinnedToTaskbar) {
                                "Desanclar de la barra de tareas"
                            } else {
                                "Fijar en barra de tareas"
                            },
                            icon = Icons.Rounded.PushPin,
                            iconTint = if (menuState.isPinnedToTaskbar) OnePlusRed else DeskTextSecondary
                        ) {
                            onDismiss()
                            onTogglePinTaskbar(menuState.app.packageName)
                        }
                        InTreeMenuItem(
                            label = if (menuState.isOnDesktop) {
                                "Quitar del escritorio"
                            } else {
                                "Añadir al escritorio"
                            },
                            icon = if (menuState.isOnDesktop) {
                                Icons.Rounded.DeleteOutline
                            } else {
                                Icons.Rounded.DesktopWindows
                            }
                        ) {
                            onDismiss()
                            onToggleDesktopShortcut(menuState.app.packageName)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InTreeMenuItem(
    label: String,
    icon: ImageVector,
    iconTint: Color = DeskTextSecondary,
    textColor: Color = DeskTextPrimary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun VirtualCursorOverlay(
    displayId: Int,
    modifier: Modifier = Modifier
) {
    val cursor by ExternalCursorController.cursorState.collectAsStateWithLifecycle()
    if (!cursor.visible || cursor.activeDisplayId != displayId) return

    Box(modifier = modifier.fillMaxSize()) {
        // GPU graphicsLayer translation skips Compose layout phase on every 60-120Hz mouse tick
        Canvas(
            modifier = Modifier
                .graphicsLayer {
                    translationX = cursor.x
                    translationY = cursor.y
                }
                .size(26.dp)
        ) {
            val w = size.width
            val h = size.height
            val arrow = Path().apply {
                moveTo(0f, 0f)
                lineTo(0f, h * 0.86f)
                lineTo(w * 0.28f, h * 0.65f)
                lineTo(w * 0.48f, h * 0.96f)
                lineTo(w * 0.62f, h * 0.89f)
                lineTo(w * 0.43f, h * 0.58f)
                lineTo(w * 0.78f, h * 0.55f)
                close()
            }
            drawPath(
                path = arrow,
                color = Color.Black.copy(alpha = 0.85f),
                style = Stroke(width = 3.5f, join = StrokeJoin.Round)
            )
            drawPath(
                path = arrow,
                color = if (cursor.isPrimaryPressed) OnePlusRed else Color.White
            )
        }
    }
}
