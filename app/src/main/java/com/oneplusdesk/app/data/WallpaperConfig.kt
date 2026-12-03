package com.oneplusdesk.app.data

import androidx.compose.ui.graphics.Color

enum class WallpaperPreset(
    val id: String,
    val title: String,
    val colors: List<Color>
) {
    OBSIDIAN_RED(
        id = "obsidian_red",
        title = "Obsidian Red",
        colors = listOf(Color(0xFF0A0A0E), Color(0xFF1A090E), Color(0xFF3A0713), Color(0xFF0B0B10))
    ),
    CARBON_MIDNIGHT(
        id = "carbon_midnight",
        title = "Carbon Midnight",
        colors = listOf(Color(0xFF07090F), Color(0xFF111827), Color(0xFF1E293B), Color(0xFF090D16))
    ),
    OXYGEN_AURORA(
        id = "oxygen_aurora",
        title = "Oxygen Aurora",
        colors = listOf(Color(0xFF080A12), Color(0xFF1C1028), Color(0xFF2B0F1E), Color(0xFF0B1520))
    ),
    TITANIUM_SLATE(
        id = "titanium_slate",
        title = "Titanium Slate",
        colors = listOf(Color(0xFF0C0D10), Color(0xFF1E2028), Color(0xFF2B2E38), Color(0xFF101116))
    ),
    DEEP_EMERALD(
        id = "deep_emerald",
        title = "Deep Emerald",
        colors = listOf(Color(0xFF060E0D), Color(0xFF0A2220), Color(0xFF10312E), Color(0xFF070D0E))
    ),
    MONOCHROME_VOID(
        id = "monochrome_void",
        title = "Monochrome Void",
        colors = listOf(Color(0xFF050507), Color(0xFF121216), Color(0xFF1C1C22), Color(0xFF060608))
    );

    companion object {
        fun fromId(id: String?): WallpaperPreset {
            return entries.firstOrNull { it.id == id } ?: OBSIDIAN_RED
        }
    }
}

data class WallpaperSelection(
    val preset: WallpaperPreset = WallpaperPreset.OBSIDIAN_RED,
    val customImageUri: String? = null
)
