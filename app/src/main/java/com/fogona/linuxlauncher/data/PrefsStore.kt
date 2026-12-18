package com.fogona.linuxlauncher.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.fogona.linuxlauncher.model.DesktopPrefs
import com.fogona.linuxlauncher.model.DesktopShortcut
import com.fogona.linuxlauncher.model.LaunchMode
import com.fogona.linuxlauncher.model.LinuxDistro
import com.fogona.linuxlauncher.model.LinuxEnvConfig
import com.fogona.linuxlauncher.model.PanelPosition
import com.fogona.linuxlauncher.model.WindowSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore by preferencesDataStore(name = "desktop_prefs")

class PrefsStore(private val context: Context) {
    private object K {
        val WALLPAPER = longPreferencesKey("wallpaper_color")
        val ACCENT = longPreferencesKey("accent_color")
        val PANEL_POS = stringPreferencesKey("panel_position")
        val PANEL_SIZE = intPreferencesKey("panel_size")
        val SHOW_CLOCK = booleanPreferencesKey("show_clock")
        val SHOW_BATTERY = booleanPreferencesKey("show_battery")
        val WORKSPACE_COUNT = intPreferencesKey("workspace_count")
        val WORKSPACE = intPreferencesKey("workspace_current")
        val SHORTCUTS = stringPreferencesKey("desktop_shortcuts_json")
        val FAVORITES = stringPreferencesKey("favorites_csv")
        val RECENTS = stringPreferencesKey("recents_csv")
        val PINNED = stringPreferencesKey("pinned_csv")
        val SESSIONS = stringPreferencesKey("window_sessions_json")
        val LAUNCH_MODE = stringPreferencesKey("launch_mode")
        val LINUX_PREFIX = stringPreferencesKey("linux_prefix")
        val LINUX_ROOTFS = stringPreferencesKey("linux_rootfs")
        val LINUX_INSTALLED = booleanPreferencesKey("linux_installed")
        val LINUX_STATUS = stringPreferencesKey("linux_status")
        val LINUX_LAST_ACTION = longPreferencesKey("linux_last_action")
        val LINUX_LOG = stringPreferencesKey("linux_log")
    }

    val prefs: Flow<DesktopPrefs> = context.dataStore.data.map { p ->
        DesktopPrefs(
            wallpaperColor = p[K.WALLPAPER] ?: 0xFF1B2A22,
            accentColor = p[K.ACCENT] ?: 0xFF7CDA8A,
            panelPosition = runCatching { PanelPosition.valueOf(p[K.PANEL_POS] ?: "BOTTOM") }.getOrDefault(PanelPosition.BOTTOM),
            panelSizeDp = p[K.PANEL_SIZE] ?: 56,
            showClock = p[K.SHOW_CLOCK] ?: true,
            showBattery = p[K.SHOW_BATTERY] ?: true,
            workspaceCount = (p[K.WORKSPACE_COUNT] ?: 4).coerceIn(1, 8),
            currentWorkspace = (p[K.WORKSPACE] ?: 1).coerceIn(1, 8),
            pinnedPackages = p[K.PINNED] ?: ""
        )
    }

    val shortcuts: Flow<List<DesktopShortcut>> = context.dataStore.data.map { p -> parseShortcuts(p[K.SHORTCUTS] ?: "[]") }
    val favorites: Flow<Set<String>> = context.dataStore.data.map { p -> (p[K.FAVORITES] ?: "").split("|").filter { it.isNotBlank() }.toSet() }
    val recents: Flow<List<String>> = context.dataStore.data.map { p -> (p[K.RECENTS] ?: "").split("|").filter { it.isNotBlank() } }
    val pinned: Flow<List<String>> = context.dataStore.data.map { p -> (p[K.PINNED] ?: "").split("|").filter { it.isNotBlank() } }
    val sessions: Flow<List<WindowSession>> = context.dataStore.data.map { p -> parseSessions(p[K.SESSIONS] ?: "[]") }
    val launchMode: Flow<LaunchMode> = context.dataStore.data.map { p -> runCatching { LaunchMode.valueOf(p[K.LAUNCH_MODE] ?: "NORMAL") }.getOrDefault(LaunchMode.NORMAL) }
    val linuxEnv: Flow<LinuxEnvConfig> = context.dataStore.data.map { p ->
        LinuxEnvConfig(
            distro = LinuxDistro.GENTOO,
            prefixDir = p[K.LINUX_PREFIX] ?: "/data/data/com.termux/files/home/gentoo-linux",
            rootfsDir = p[K.LINUX_ROOTFS] ?: "/data/data/com.termux/files/home/gentoo-linux/rootfs",
            installed = p[K.LINUX_INSTALLED] ?: false,
            lastStatus = p[K.LINUX_STATUS] ?: "Not installed",
            lastActionAt = p[K.LINUX_LAST_ACTION] ?: 0L
        )
    }
    val linuxLog: Flow<List<String>> = context.dataStore.data.map { p ->
        (p[K.LINUX_LOG] ?: "").split("\n").filter { it.isNotBlank() }.takeLast(200)
    }

    suspend fun setWallpaper(color: Long) = context.dataStore.edit { it[K.WALLPAPER] = color }
    suspend fun setAccent(color: Long) = context.dataStore.edit { it[K.ACCENT] = color }
    suspend fun setPanelPosition(pos: PanelPosition) = context.dataStore.edit { it[K.PANEL_POS] = pos.name }
    suspend fun setPanelSize(size: Int) = context.dataStore.edit { it[K.PANEL_SIZE] = size.coerceIn(44, 84) }
    suspend fun setShowClock(v: Boolean) = context.dataStore.edit { it[K.SHOW_CLOCK] = v }
    suspend fun setShowBattery(v: Boolean) = context.dataStore.edit { it[K.SHOW_BATTERY] = v }
    suspend fun setWorkspaceCount(n: Int) = context.dataStore.edit { it[K.WORKSPACE_COUNT] = n.coerceIn(1, 8) }
    suspend fun setCurrentWorkspace(n: Int) = context.dataStore.edit { it[K.WORKSPACE] = n.coerceIn(1, 8) }
    suspend fun setLaunchMode(mode: LaunchMode) = context.dataStore.edit { it[K.LAUNCH_MODE] = mode.name }

    suspend fun addShortcut(s: DesktopShortcut) = context.dataStore.edit { p ->
        val list = parseShortcuts(p[K.SHORTCUTS] ?: "[]").toMutableList()
        list.removeAll { it.id == s.id }; list.add(s); p[K.SHORTCUTS] = toJsonShortcuts(list)
    }
    suspend fun updateShortcutPosition(id: String, x: Float, y: Float) = context.dataStore.edit { p ->
        val list = parseShortcuts(p[K.SHORTCUTS] ?: "[]").map { if (it.id == id) it.copy(x = x.coerceIn(0.02f, 0.92f), y = y.coerceIn(0.02f, 0.92f)) else it }
        p[K.SHORTCUTS] = toJsonShortcuts(list)
    }
    suspend fun removeShortcut(id: String) = context.dataStore.edit { p ->
        p[K.SHORTCUTS] = toJsonShortcuts(parseShortcuts(p[K.SHORTCUTS] ?: "[]").filterNot { it.id == id })
    }
    suspend fun toggleFavorite(pkg: String) = context.dataStore.edit { p ->
        val set = (p[K.FAVORITES] ?: "").split("|").filter { it.isNotBlank() }.toMutableSet()
        if (!set.add(pkg)) set.remove(pkg); p[K.FAVORITES] = set.joinToString("|")
    }
    suspend fun togglePinned(pkg: String) = context.dataStore.edit { p ->
        val list = (p[K.PINNED] ?: "").split("|").filter { it.isNotBlank() }.toMutableList()
        if (list.contains(pkg)) list.remove(pkg) else if (list.size < 8) list.add(pkg); p[K.PINNED] = list.joinToString("|")
    }
    suspend fun addRecent(pkg: String) = context.dataStore.edit { p ->
        val list = (p[K.RECENTS] ?: "").split("|").filter { it.isNotBlank() && it != pkg }.toMutableList()
        list.add(0, pkg); p[K.RECENTS] = list.take(12).joinToString("|")
    }

    suspend fun upsertSession(s: WindowSession) = context.dataStore.edit { p ->
        val list = parseSessions(p[K.SESSIONS] ?: "[]").toMutableList()
        list.removeAll { it.id == s.id }
        list.add(0, s)
        p[K.SESSIONS] = toJsonSessions(list.take(40))
    }
    suspend fun removeSession(id: String) = context.dataStore.edit { p ->
        p[K.SESSIONS] = toJsonSessions(parseSessions(p[K.SESSIONS] ?: "[]").filterNot { it.id == id })
    }
    suspend fun moveSessionToWorkspace(id: String, workspace: Int) = context.dataStore.edit { p ->
        val list = parseSessions(p[K.SESSIONS] ?: "[]").map { if (it.id == id) it.copy(workspace = workspace, updatedAt = System.currentTimeMillis()) else it }
        p[K.SESSIONS] = toJsonSessions(list)
    }
    suspend fun clearWorkspaceSessions(workspace: Int) = context.dataStore.edit { p ->
        p[K.SESSIONS] = toJsonSessions(parseSessions(p[K.SESSIONS] ?: "[]").filterNot { it.workspace == workspace })
    }

    suspend fun setLinuxPrefix(prefix: String) = context.dataStore.edit { p ->
        p[K.LINUX_PREFIX] = prefix
        p[K.LINUX_ROOTFS] = prefix.trimEnd('/') + "/rootfs"
    }
    suspend fun setLinuxInstalled(installed: Boolean, status: String) = context.dataStore.edit { p ->
        p[K.LINUX_INSTALLED] = installed
        p[K.LINUX_STATUS] = status
        p[K.LINUX_LAST_ACTION] = System.currentTimeMillis()
    }
    suspend fun setLinuxStatus(status: String) = context.dataStore.edit { p ->
        p[K.LINUX_STATUS] = status
        p[K.LINUX_LAST_ACTION] = System.currentTimeMillis()
    }
    suspend fun appendLinuxLog(line: String) = context.dataStore.edit { p ->
        val old = (p[K.LINUX_LOG] ?: "").split("\n").filter { it.isNotBlank() }.toMutableList()
        val ts = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date())
        old.add("[$ts] $line")
        p[K.LINUX_LOG] = old.takeLast(200).joinToString("\n")
    }
    suspend fun clearLinuxLog() = context.dataStore.edit { p -> p[K.LINUX_LOG] = "" }

    private fun parseShortcuts(json: String): List<DesktopShortcut> = try {
        val arr = JSONArray(json)
        (0 until arr.length()).map { i -> val o = arr.getJSONObject(i); DesktopShortcut(o.getString("id"), o.optString("label"), o.getString("packageName"), o.optDouble("x", 0.2).toFloat(), o.optDouble("y", 0.2).toFloat()) }
    } catch (_: Exception) { emptyList() }
    private fun toJsonShortcuts(list: List<DesktopShortcut>): String {
        val arr = JSONArray(); list.forEach { s -> arr.put(JSONObject().apply { put("id", s.id); put("label", s.label); put("packageName", s.packageName); put("x", s.x.toDouble()); put("y", s.y.toDouble()) }) }; return arr.toString()
    }
    private fun parseSessions(json: String): List<WindowSession> = try {
        val arr = JSONArray(json)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            WindowSession(
                id = o.getString("id"), label = o.optString("label"), packageName = o.getString("packageName"),
                activityName = o.optString("activityName").ifBlank { null },
                workspace = o.optInt("workspace", 1),
                mode = runCatching { LaunchMode.valueOf(o.optString("mode", "NORMAL")) }.getOrDefault(LaunchMode.NORMAL),
                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
            )
        }
    } catch (_: Exception) { emptyList() }
    private fun toJsonSessions(list: List<WindowSession>): String {
        val arr = JSONArray()
        list.forEach { s -> arr.put(JSONObject().apply { put("id", s.id); put("label", s.label); put("packageName", s.packageName); put("activityName", s.activityName ?: ""); put("workspace", s.workspace); put("mode", s.mode.name); put("updatedAt", s.updatedAt) }) }
        return arr.toString()
    }
}
