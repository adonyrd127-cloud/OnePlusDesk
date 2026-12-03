package com.oneplusdesk.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.oneplusdesk.app.display.WindowSizeProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "oneplusdesk_preferences"
)

enum class BlockedLaunchBehavior(
    val id: String,
    val label: String,
    val description: String
) {
    ASK_WITH_BANNER(
        id = "ask_with_banner",
        label = "Preguntar en banner",
        description = "Muestra opciones para abrir herramienta integrada, teléfono o reintentar."
    ),
    PREFER_BUILTIN_APP(
        id = "prefer_builtin_app",
        label = "App integrada primero",
        description = "Si la app tiene equivalente integrado (navegador, notas, calculadora o archivos), lo abre automáticamente."
    ),
    OPEN_ON_PHONE(
        id = "open_on_phone",
        label = "Abrir en teléfono",
        description = "Si ColorOS bloquea el monitor, abre automáticamente la app en la pantalla del teléfono."
    );

    companion object {
        fun fromId(id: String?): BlockedLaunchBehavior {
            return entries.firstOrNull { it.id == id } ?: ASK_WITH_BANNER
        }
    }
}

data class DeskPreferences(
    val autoLaunchOnConnect: Boolean = false,
    val defaultWindowProfile: WindowSizeProfile = WindowSizeProfile.CENTERED,
    val wallpaper: WallpaperSelection = WallpaperSelection(),
    val pinnedTaskbarPackages: List<String> = emptyList(),
    val desktopShortcutPackages: List<String> = emptyList(),
    val defaultsSeeded: Boolean = false,
    val blockedLaunchBehavior: BlockedLaunchBehavior = BlockedLaunchBehavior.PREFER_BUILTIN_APP,
    val customWebApps: List<DesktopWebApp> = emptyList(),
    val linkedFilesTreeUri: String? = null
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val AUTO_LAUNCH = booleanPreferencesKey("auto_launch_on_connect")
        val DEFAULT_WINDOW_PROFILE = stringPreferencesKey("default_window_profile")
        val WALLPAPER_PRESET = stringPreferencesKey("wallpaper_preset")
        val CUSTOM_WALLPAPER_URI = stringPreferencesKey("custom_wallpaper_uri")
        val PINNED_TASKBAR = stringPreferencesKey("pinned_taskbar_packages")
        val DESKTOP_SHORTCUTS = stringPreferencesKey("desktop_shortcut_packages")
        val DEFAULTS_SEEDED = booleanPreferencesKey("defaults_seeded")
        val BLOCKED_LAUNCH_BEHAVIOR = stringPreferencesKey("blocked_launch_behavior")
        val CUSTOM_WEB_APPS = stringPreferencesKey("custom_web_apps")
        val LINKED_FILES_TREE_URI = stringPreferencesKey("linked_files_tree_uri")
    }

    val preferencesFlow: Flow<DeskPreferences> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            DeskPreferences(
                autoLaunchOnConnect = prefs[Keys.AUTO_LAUNCH] ?: false,
                defaultWindowProfile = WindowSizeProfile.fromId(prefs[Keys.DEFAULT_WINDOW_PROFILE]),
                wallpaper = WallpaperSelection(
                    preset = WallpaperPreset.fromId(prefs[Keys.WALLPAPER_PRESET]),
                    customImageUri = prefs[Keys.CUSTOM_WALLPAPER_URI]?.takeIf { it.isNotBlank() }
                ),
                pinnedTaskbarPackages = decodeList(prefs[Keys.PINNED_TASKBAR]),
                desktopShortcutPackages = decodeList(prefs[Keys.DESKTOP_SHORTCUTS]),
                defaultsSeeded = prefs[Keys.DEFAULTS_SEEDED] ?: false,
                blockedLaunchBehavior = prefs[Keys.BLOCKED_LAUNCH_BEHAVIOR]
                    ?.let { BlockedLaunchBehavior.fromId(it) }
                    ?: BlockedLaunchBehavior.PREFER_BUILTIN_APP,
                customWebApps = DesktopWebAppCatalog.decodeCustomList(prefs[Keys.CUSTOM_WEB_APPS]),
                linkedFilesTreeUri = prefs[Keys.LINKED_FILES_TREE_URI]?.takeIf { it.isNotBlank() }
            )
        }

    val blockedLaunchBehavior: Flow<BlockedLaunchBehavior> = preferencesFlow
        .map { it.blockedLaunchBehavior }
        .distinctUntilChanged()

    suspend fun setBlockedLaunchBehavior(behavior: BlockedLaunchBehavior) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BLOCKED_LAUNCH_BEHAVIOR] = behavior.id
        }
    }

    suspend fun setAutoLaunchOnConnect(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_LAUNCH] = enabled
        }
    }

    suspend fun setDefaultWindowProfile(profile: WindowSizeProfile) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_WINDOW_PROFILE] = profile.id
        }
    }

    suspend fun setWallpaperPreset(preset: WallpaperPreset) {
        context.dataStore.edit { prefs ->
            prefs[Keys.WALLPAPER_PRESET] = preset.id
            prefs.remove(Keys.CUSTOM_WALLPAPER_URI)
        }
    }

    suspend fun setCustomWallpaperUri(uri: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CUSTOM_WALLPAPER_URI] = uri
        }
    }

    suspend fun addCustomWebApp(webApp: DesktopWebApp) {
        context.dataStore.edit { prefs ->
            val current = DesktopWebAppCatalog.decodeCustomList(prefs[Keys.CUSTOM_WEB_APPS]).toMutableList()
            current.removeAll { it.url.equals(webApp.url, ignoreCase = true) || it.id == webApp.id }
            current.add(webApp.copy(isCustom = true))
            prefs[Keys.CUSTOM_WEB_APPS] = DesktopWebAppCatalog.encodeCustomList(current)
        }
    }

    suspend fun removeCustomWebApp(id: String) {
        context.dataStore.edit { prefs ->
            val current = DesktopWebAppCatalog.decodeCustomList(prefs[Keys.CUSTOM_WEB_APPS]).toMutableList()
            if (current.removeAll { it.id == id }) {
                prefs[Keys.CUSTOM_WEB_APPS] = DesktopWebAppCatalog.encodeCustomList(current)
            }
        }
    }

    suspend fun setLinkedFilesTreeUri(uri: String?) {
        context.dataStore.edit { prefs ->
            if (uri.isNullOrBlank()) {
                prefs.remove(Keys.LINKED_FILES_TREE_URI)
            } else {
                prefs[Keys.LINKED_FILES_TREE_URI] = uri
            }
        }
    }

    suspend fun togglePinnedTaskbarApp(packageName: String) {
        context.dataStore.edit { prefs ->
            val current = decodeList(prefs[Keys.PINNED_TASKBAR]).toMutableList()
            if (current.contains(packageName)) {
                current.remove(packageName)
            } else {
                current.add(packageName)
            }
            prefs[Keys.PINNED_TASKBAR] = encodeList(current)
        }
    }

    suspend fun unpinTaskbarApp(packageName: String) {
        context.dataStore.edit { prefs ->
            val current = decodeList(prefs[Keys.PINNED_TASKBAR]).toMutableList()
            if (current.remove(packageName)) {
                prefs[Keys.PINNED_TASKBAR] = encodeList(current)
            }
        }
    }

    suspend fun toggleDesktopShortcut(packageName: String) {
        context.dataStore.edit { prefs ->
            val current = decodeList(prefs[Keys.DESKTOP_SHORTCUTS]).toMutableList()
            if (current.contains(packageName)) {
                current.remove(packageName)
            } else {
                current.add(packageName)
            }
            prefs[Keys.DESKTOP_SHORTCUTS] = encodeList(current)
        }
    }

    suspend fun removeDesktopShortcut(packageName: String) {
        context.dataStore.edit { prefs ->
            val current = decodeList(prefs[Keys.DESKTOP_SHORTCUTS]).toMutableList()
            if (current.remove(packageName)) {
                prefs[Keys.DESKTOP_SHORTCUTS] = encodeList(current)
            }
        }
    }

    suspend fun seedInitialShortcutsIfNeeded(installedApps: List<AppInfo>) {
        if (installedApps.isEmpty()) return
        context.dataStore.edit { prefs ->
            if (prefs[Keys.DEFAULTS_SEEDED] == true) return@edit
            val preferredPackages = listOf(
                "com.android.chrome",
                "com.oneplus.filemanager",
                "com.google.android.apps.nbu.files",
                "com.google.android.youtube",
                "com.android.settings",
                "com.oneplus.note",
                "com.google.android.gm"
            )
            val installedMap = installedApps.associateBy { it.packageName }
            val seeded = preferredPackages.mapNotNull { installedMap[it]?.packageName }.toMutableList()
            for (app in installedApps) {
                if (seeded.size >= 4) break
                if (app.packageName !in seeded) {
                    seeded.add(app.packageName)
                }
            }
            if (decodeList(prefs[Keys.PINNED_TASKBAR]).isEmpty()) {
                prefs[Keys.PINNED_TASKBAR] = encodeList(seeded.take(4))
            }
            if (decodeList(prefs[Keys.DESKTOP_SHORTCUTS]).isEmpty()) {
                prefs[Keys.DESKTOP_SHORTCUTS] = encodeList(seeded.take(4))
            }
            prefs[Keys.DEFAULTS_SEEDED] = true
        }
    }

    private fun encodeList(items: List<String>): String = items.distinct().joinToString("\n")

    private fun decodeList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }
}
