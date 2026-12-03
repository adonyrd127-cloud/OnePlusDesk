package com.oneplusdesk.app.display

enum class WindowSizeProfile(
    val id: String,
    val label: String,
    val shortLabel: String
) {
    CENTERED(
        id = "centered",
        label = "Centrada",
        shortLabel = "Centrada"
    ),
    LEFT_HALF(
        id = "left_half",
        label = "Mitad izquierda",
        shortLabel = "Izquierda"
    ),
    RIGHT_HALF(
        id = "right_half",
        label = "Mitad derecha",
        shortLabel = "Derecha"
    ),
    LARGE_SCREEN(
        id = "large_screen",
        label = "Pantalla grande",
        shortLabel = "Grande"
    );

    companion object {
        fun fromId(id: String?): WindowSizeProfile {
            return entries.firstOrNull { it.id == id } ?: CENTERED
        }
    }
}
