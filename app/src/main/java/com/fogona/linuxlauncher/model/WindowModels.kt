package com.fogona.linuxlauncher.model

enum class LaunchMode(val label: String) {
    NORMAL("Normal"),
    FREEFORM("Freeform window"),
    SPLIT_ADJACENT("Split / adjacent")
}

enum class SnapPosition(val label: String) {
    LEFT("Snap left"),
    RIGHT("Snap right"),
    TOP("Snap top"),
    BOTTOM("Snap bottom"),
    MAXIMIZE("Maximize"),
    CENTER("Center / float")
}

data class WindowSession(
    val id: String,
    val label: String,
    val packageName: String,
    val activityName: String?,
    val workspace: Int,
    val mode: LaunchMode = LaunchMode.NORMAL,
    val updatedAt: Long = System.currentTimeMillis()
)
