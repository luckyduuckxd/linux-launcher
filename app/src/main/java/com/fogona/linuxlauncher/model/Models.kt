package com.fogona.linuxlauncher.model

import android.graphics.drawable.Drawable

data class AppEntry(
    val label: String,
    val packageName: String,
    val activityName: String? = null,
    val icon: Drawable?,
    val category: AppCategory = AppCategory.OTHER
)

data class DesktopShortcut(
    val id: String,
    val label: String,
    val packageName: String,
    val x: Float = 0.2f, // relative position 0..1
    val y: Float = 0.2f
)

enum class PanelPosition { TOP, BOTTOM, LEFT, RIGHT }

enum class AppCategory(val label: String) {
    FAVORITES("Favorites"),
    RECENT("Recent"),
    ALL("All"),
    INTERNET("Internet"),
    MEDIA("Media"),
    GAMES("Games"),
    TOOLS("Tools"),
    SYSTEM("System"),
    OTHER("Other");
}

data class DesktopPrefs(
    val wallpaperColor: Long = 0xFF1B2A22,
    val accentColor: Long = 0xFF7CDA8A,
    val panelPosition: PanelPosition = PanelPosition.BOTTOM,
    val panelSizeDp: Int = 56,
    val showClock: Boolean = true,
    val showBattery: Boolean = true,
    val workspaceCount: Int = 4,
    val currentWorkspace: Int = 1,
    val pinnedPackages: String = "" // pipe-separated package names for panel quick launch
)
