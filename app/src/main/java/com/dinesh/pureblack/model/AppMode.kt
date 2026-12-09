package com.dinesh.pureblack.model

enum class AppMode(val id: Int, val label: String) {
    OFF(0, "Off"),
    PURE_BLACK(1, "Pure"),
    PURE_BLACK_HAIRLINE(2, "Hairline");

    companion object {
        fun fromId(id: Int): AppMode = entries.firstOrNull { it.id == id } ?: OFF
    }
}
