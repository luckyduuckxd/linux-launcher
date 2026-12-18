package com.fogona.linuxlauncher.util

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import com.fogona.linuxlauncher.model.AppCategory
import com.fogona.linuxlauncher.model.AppEntry

class AppRepository(private val context: Context) {
    fun loadApps(): List<AppEntry> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(intent, 0)
        val seen = HashSet<String>()
        val list = mutableListOf<AppEntry>()
        for (ri in resolved) {
            val ai = ri.activityInfo ?: continue
            val pkg = ai.packageName ?: continue
            if (pkg == context.packageName) continue
            val key = pkg + "/" + (ai.name ?: "")
            if (!seen.add(key)) continue
            val label = ri.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
            val icon = try { ri.loadIcon(pm) } catch (_: Exception) { null }
            val category = categorize(pkg, label, pm)
            list += AppEntry(label = label, packageName = pkg, activityName = ai.name, icon = icon, category = category)
        }
        return list.sortedBy { it.label.lowercase() }
    }

    fun launch(pkg: String, activity: String? = null) {
        val pm = context.packageManager
        val intent = if (activity != null) {
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setClassName(pkg, activity).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            pm.getLaunchIntentForPackage(pkg)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (intent != null) context.startActivity(intent)
    }

    fun isInstalled(pkg: String): Boolean = try {
        context.packageManager.getPackageInfo(pkg, 0); true
    } catch (_: Exception) { false }

    private fun categorize(pkg: String, label: String, pm: PackageManager): AppCategory {
        val p = pkg.lowercase()
        val l = label.lowercase()
        val appInfo = try { pm.getApplicationInfo(pkg, 0) } catch (_: Exception) { null }
        val cat = if (android.os.Build.VERSION.SDK_INT >= 26) appInfo?.category ?: -1 else -1
        return when {
            cat == ApplicationInfo.CATEGORY_GAME -> AppCategory.GAMES
            cat == ApplicationInfo.CATEGORY_AUDIO || cat == ApplicationInfo.CATEGORY_VIDEO || cat == ApplicationInfo.CATEGORY_IMAGE -> AppCategory.MEDIA
            cat == ApplicationInfo.CATEGORY_SOCIAL || cat == ApplicationInfo.CATEGORY_NEWS -> AppCategory.INTERNET
            cat == ApplicationInfo.CATEGORY_MAPS -> AppCategory.INTERNET
            cat == ApplicationInfo.CATEGORY_PRODUCTIVITY -> AppCategory.TOOLS
            listOf("browser", "chrome", "firefox", "mail", "gmail", "outlook", "telegram", "whatsapp", "discord", "slack", "reddit", "twitter", "x ", "mastodon").any { p.contains(it) || l.contains(it) } -> AppCategory.INTERNET
            listOf("music", "video", "youtube", "spotify", "vlc", "photo", "gallery", "camera", "podcast", "netflix").any { p.contains(it) || l.contains(it) } -> AppCategory.MEDIA
            listOf("game", "play.games", "steam", "xbox", "chess").any { p.contains(it) || l.contains(it) } -> AppCategory.GAMES
            listOf("termux", "terminal", "ssh", "vnc", "file", "files", "editor", "code", "github", "calculator", "clock", "calendar", "note", "office", "document", "pdf").any { p.contains(it) || l.contains(it) } -> AppCategory.TOOLS
            listOf("settings", "system", "permission", "launcher", "android.", "com.google.android.gms", "com.android.").any { p.startsWith(it) || p.contains(it) } -> AppCategory.SYSTEM
            else -> AppCategory.OTHER
        }
    }
}
