package com.fogona.linuxlauncher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Scheme = darkColorScheme(
    primary = Color(0xFF7CDA8A),
    secondary = Color(0xFF9AB7A3),
    background = Color(0xFF111815),
    surface = Color(0xFF17201A),
    onPrimary = Color(0xFF07210F),
    onBackground = Color(0xFFE8F3EA),
    onSurface = Color(0xFFE8F3EA)
)

@Composable
fun LinuxLauncherTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Scheme,
        content = content
    )
}
