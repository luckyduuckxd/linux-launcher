package com.fogona.linuxlauncher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.fogona.linuxlauncher.ui.LinuxLauncherApp
import com.fogona.linuxlauncher.ui.theme.LinuxLauncherTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LinuxLauncherTheme {
                LinuxLauncherApp()
            }
        }
    }

    // Home launcher: don't leave on back press.
    @Deprecated("Launcher behavior")
    override fun onBackPressed() {
        // no-op
    }
}
