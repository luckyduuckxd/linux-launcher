package com.fogona.linuxlauncher.util

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.provider.Settings
import com.fogona.linuxlauncher.model.LaunchMode
import com.fogona.linuxlauncher.model.SnapPosition

class WindowManagerHelper(private val context: Context) {

    fun supportsFreeform(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false
        return try {
            val freeform = Settings.Global.getInt(context.contentResolver, "enable_freeform_support", 0) == 1
            val devOpt = Settings.Global.getInt(context.contentResolver, "development_settings_enabled", 0) == 1
            // Many devices expose freeform capability partially; we still try when requested and report fallback.
            freeform || devOpt || Build.VERSION.SDK_INT >= Build.VERSION_CODES.N
        } catch (_: Exception) {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.N
        }
    }

    fun launch(
        packageName: String,
        activityName: String? = null,
        mode: LaunchMode = LaunchMode.NORMAL,
        snap: SnapPosition = SnapPosition.CENTER,
    ): LaunchResult {
        val intent = buildIntent(packageName, activityName) ?: return LaunchResult(false, "No launchable activity")
        return try {
            when (mode) {
                LaunchMode.NORMAL -> {
                    context.startActivity(intent)
                    LaunchResult(true, "Launched normally")
                }
                LaunchMode.FREEFORM -> launchFreeform(intent, snap)
                LaunchMode.SPLIT_ADJACENT -> launchAdjacent(intent)
            }
        } catch (e: Exception) {
            runCatching { context.startActivity(intent) }
            LaunchResult(false, "Windowed launch failed (${e.javaClass.simpleName}); launched normal fallback")
        }
    }

    private fun launchFreeform(intent: Intent, snap: SnapPosition): LaunchResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            context.startActivity(intent)
            return LaunchResult(false, "Freeform not supported on this Android version; launched normally")
        }
        return try {
            val opts = ActivityOptions.makeBasic()
            val b = opts.toBundle() ?: android.os.Bundle()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                try { ActivityOptions::class.java.getMethod("setLaunchWindowingMode", Int::class.javaPrimitiveType).invoke(opts, 5) } catch (_: Exception) {}
            }
            b.putAll(opts.toBundle() ?: android.os.Bundle())
            b.putInt("android.activity.windowingMode", 5) // WINDOWING_MODE_FREEFORM
            b.putInt("android.activity.launchWindowingMode", 5)
            b.putParcelable("android:activity.launchBounds", boundsFor(snap))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
            context.startActivity(intent, b)
            LaunchResult(true, "Launched in freeform (${snap.label.lowercase()})")
        } catch (e: Exception) {
            // Fallback: normal launch
            context.startActivity(intent)
            LaunchResult(false, "Device blocked freeform (${e.javaClass.simpleName}); launched normally")
        }
    }

    private fun launchAdjacent(intent: Intent): LaunchResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            context.startActivity(intent)
            return LaunchResult(false, "Split/adjacent not supported; launched normally")
        }
        return try {
            val opts = ActivityOptions.makeBasic()
            val b = opts.toBundle() ?: android.os.Bundle()
            b.putInt("android.activity.launchWindowingMode", 6) // WINDOWING_MODE_MULTI_WINDOW
            b.putInt("android.activity.windowingMode", 6)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
            context.startActivity(intent, b)
            LaunchResult(true, "Requested adjacent/multi-window launch")
        } catch (e: Exception) {
            context.startActivity(intent)
            LaunchResult(false, "Adjacent launch unavailable (${e.javaClass.simpleName}); launched normally")
        }
    }

    private fun buildIntent(packageName: String, activityName: String?): Intent? {
        val pm = context.packageManager
        return if (activityName != null) {
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setClassName(packageName, activityName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            pm.getLaunchIntentForPackage(packageName)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun boundsFor(snap: SnapPosition): Rect {
        val dm = context.resources.displayMetrics
        val w = dm.widthPixels
        val h = dm.heightPixels
        val insetX = (w * 0.04f).toInt()
        val insetY = (h * 0.08f).toInt()
        return when (snap) {
            SnapPosition.LEFT -> Rect(insetX, insetY, (w * 0.5f).toInt(), h - insetY)
            SnapPosition.RIGHT -> Rect((w * 0.5f).toInt(), insetY, w - insetX, h - insetY)
            SnapPosition.TOP -> Rect(insetX, insetY, w - insetX, (h * 0.5f).toInt())
            SnapPosition.BOTTOM -> Rect(insetX, (h * 0.5f).toInt(), w - insetX, h - insetY)
            SnapPosition.MAXIMIZE -> Rect(insetX / 2, insetY / 2, w - insetX / 2, h - insetY / 2)
            SnapPosition.CENTER -> Rect((w * 0.12f).toInt(), (h * 0.15f).toInt(), (w * 0.88f).toInt(), (h * 0.85f).toInt())
        }
    }
}

data class LaunchResult(val ok: Boolean, val message: String)
