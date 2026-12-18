package com.fogona.linuxlauncher.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.BatteryManager
import android.provider.Settings
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WebAsset
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.fogona.linuxlauncher.data.PrefsStore
import com.fogona.linuxlauncher.model.AppCategory
import com.fogona.linuxlauncher.model.AppEntry
import com.fogona.linuxlauncher.model.DesktopPrefs
import com.fogona.linuxlauncher.model.DesktopShortcut
import com.fogona.linuxlauncher.model.LaunchMode
import com.fogona.linuxlauncher.model.PanelPosition
import com.fogona.linuxlauncher.model.SnapPosition
import com.fogona.linuxlauncher.model.LinuxEnvConfig
import com.fogona.linuxlauncher.model.WindowSession
import com.fogona.linuxlauncher.util.AppRepository
import com.fogona.linuxlauncher.util.TermuxHelper
import com.fogona.linuxlauncher.util.WindowManagerHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private enum class Overlay { NONE, APP_MENU, SETTINGS, APP_INFO, WINDOW_MANAGER, WORKSPACE_OVERVIEW, LINUX_ENV }

@Composable
fun LinuxLauncherApp() {
    val context = LocalContext.current
    val store = remember { PrefsStore(context) }
    val repo = remember { AppRepository(context) }
    val scope = rememberCoroutineScope()

    val prefs by store.prefs.collectAsState(initial = DesktopPrefs())
    val shortcuts by store.shortcuts.collectAsState(initial = emptyList())
    val favorites by store.favorites.collectAsState(initial = emptySet())
    val recents by store.recents.collectAsState(initial = emptyList())
    val pinned by store.pinned.collectAsState(initial = emptyList())
    val sessions by store.sessions.collectAsState(initial = emptyList())
    val launchMode by store.launchMode.collectAsState(initial = LaunchMode.NORMAL)
    val linuxEnv by store.linuxEnv.collectAsState(initial = LinuxEnvConfig())
    val linuxLog by store.linuxLog.collectAsState(initial = emptyList())

    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var overlay by remember { mutableStateOf(Overlay.NONE) }
    var selectedApp by remember { mutableStateOf<AppEntry?>(null) }
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(AppCategory.ALL) }
    var now by remember { mutableStateOf(Date()) }
    var battery by remember { mutableStateOf("BAT --%") }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    val wm = remember { WindowManagerHelper(context) }
    val termux = remember { TermuxHelper(context) }
    val focusRequester = remember { FocusRequester() }


    LaunchedEffect(Unit) { apps = repo.loadApps() }
    LaunchedEffect(overlay) { if (overlay == Overlay.APP_MENU) { query = ""; category = AppCategory.ALL } }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(30_000) } } // minute-level clock; low battery use

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
                val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
                val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else -1
                val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
                battery = if (pct >= 0) "BAT $pct%${if (charging) " CHG" else ""}" else "BAT --%"
            }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { try { context.unregisterReceiver(receiver) } catch (_: Exception) {} }
    }

    val accent = Color(prefs.accentColor.toInt())
    val bg = Color(prefs.wallpaperColor.toInt())
    val panelBg = Color(0xFF121814)
    val panelFg = Color(0xFFDCEFE2)
    val dim = Color(0xFF9AB7A3)

    fun launchApp(app: AppEntry, mode: LaunchMode = launchMode, snap: SnapPosition = SnapPosition.CENTER) {
        val result = wm.launch(app.packageName, app.activityName, mode, snap)
        statusMsg = result.message
        scope.launch {
            store.addRecent(app.packageName)
            store.upsertSession(
                WindowSession(
                    id = app.packageName + ":" + (app.activityName ?: "main") + ":" + prefs.currentWorkspace,
                    label = app.label,
                    packageName = app.packageName,
                    activityName = app.activityName,
                    workspace = prefs.currentWorkspace,
                    mode = mode,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
        overlay = Overlay.NONE
    }
    fun showAppInfo(app: AppEntry) { selectedApp = app; overlay = Overlay.APP_INFO }

    fun switchWorkspace(n: Int) {
        val target = n.coerceIn(1, prefs.workspaceCount)
        scope.launch { store.setCurrentWorkspace(target) }
        statusMsg = "Workspace $target"
    }
    fun nextWorkspace() { val n = if (prefs.currentWorkspace >= prefs.workspaceCount) 1 else prefs.currentWorkspace + 1; switchWorkspace(n) }
    fun prevWorkspace() { val n = if (prefs.currentWorkspace <= 1) prefs.workspaceCount else prefs.currentWorkspace - 1; switchWorkspace(n) }
    fun closeOverlay() { overlay = Overlay.NONE; query = ""; category = AppCategory.ALL }
    fun refreshApps() { apps = repo.loadApps(); statusMsg = "Apps refreshed (${apps.size})" }

    fun handleShortcut(event: androidx.compose.ui.input.key.KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown) return false
        val mod = event.isMetaPressed || event.isAltPressed || event.isCtrlPressed
        if (event.key == Key.Escape) { if (overlay != Overlay.NONE) { closeOverlay(); return true }; return false }
        if (!mod) return false
        val consumed = when (event.key) {
            Key.A -> { overlay = Overlay.APP_MENU; true }
            Key.S -> { overlay = Overlay.SETTINGS; true }
            Key.W -> { overlay = Overlay.WINDOW_MANAGER; true }
            Key.L -> { overlay = Overlay.LINUX_ENV; true }
            Key.O, Key.Tab -> { overlay = Overlay.WORKSPACE_OVERVIEW; true }
            Key.R -> { refreshApps(); true }
            Key.DirectionRight -> { nextWorkspace(); true }
            Key.DirectionLeft -> { prevWorkspace(); true }
            Key.Enter -> {
                val termuxApp = apps.find { it.packageName == "com.termux" } ?: apps.find { it.packageName.contains("termux") }
                if (termuxApp != null) launchApp(termuxApp) else statusMsg = "Termux not installed"
                true
            }
            Key.One, Key.NumPad1 -> { switchWorkspace(1); true }
            Key.Two, Key.NumPad2 -> { switchWorkspace(2); true }
            Key.Three, Key.NumPad3 -> { switchWorkspace(3); true }
            Key.Four, Key.NumPad4 -> { switchWorkspace(4); true }
            Key.Five, Key.NumPad5 -> { switchWorkspace(5); true }
            Key.Six, Key.NumPad6 -> { switchWorkspace(6); true }
            Key.Seven, Key.NumPad7 -> { switchWorkspace(7); true }
            Key.Eight, Key.NumPad8 -> { switchWorkspace(8); true }
            else -> false
        }
        if (consumed) focusRequester.requestFocus()
        return consumed
    }

    LaunchedEffect(overlay) { runCatching { focusRequester.requestFocus() } }


    Surface(modifier = Modifier.fillMaxSize().focusRequester(focusRequester).focusable().onKeyEvent { handleShortcut(it) }, color = bg) {
        when (prefs.panelPosition) {
            PanelPosition.BOTTOM -> Column(Modifier.fillMaxSize()) {
                DesktopArea(Modifier.weight(1f).fillMaxWidth(), apps, shortcuts, accent, panelFg, dim,
                    onLaunch = { launchApp(it) }, onMove = { id, x, y -> scope.launch { store.updateShortcutPosition(id, x, y) } },
                    onRemove = { id -> scope.launch { store.removeShortcut(id) } }, onOpenMenu = { overlay = Overlay.APP_MENU }, onOpenSettings = { overlay = Overlay.SETTINGS }, onRefresh = { refreshApps() }, onLinuxEnv = { overlay = Overlay.LINUX_ENV })
                PanelBar(prefs, panelFg, panelBg, accent, dim, now, battery, apps, recents, pinned,
                    onApps = { overlay = Overlay.APP_MENU }, onSettings = { overlay = Overlay.SETTINGS },
                    onLaunch = { launchApp(it) }, onWorkspace = { scope.launch { store.setCurrentWorkspace(it) } },
                    onWindows = { overlay = Overlay.WINDOW_MANAGER })
            }
            PanelPosition.TOP -> Column(Modifier.fillMaxSize()) {
                PanelBar(prefs, panelFg, panelBg, accent, dim, now, battery, apps, recents, pinned,
                    onApps = { overlay = Overlay.APP_MENU }, onSettings = { overlay = Overlay.SETTINGS },
                    onLaunch = { launchApp(it) }, onWorkspace = { scope.launch { store.setCurrentWorkspace(it) } },
                    onWindows = { overlay = Overlay.WINDOW_MANAGER })
                DesktopArea(Modifier.weight(1f).fillMaxWidth(), apps, shortcuts, accent, panelFg, dim,
                    onLaunch = { launchApp(it) }, onMove = { id, x, y -> scope.launch { store.updateShortcutPosition(id, x, y) } },
                    onRemove = { id -> scope.launch { store.removeShortcut(id) } }, onOpenMenu = { overlay = Overlay.APP_MENU }, onOpenSettings = { overlay = Overlay.SETTINGS }, onRefresh = { refreshApps() }, onLinuxEnv = { overlay = Overlay.LINUX_ENV })
            }
            PanelPosition.LEFT -> Row(Modifier.fillMaxSize()) {
                PanelBarVertical(prefs, panelFg, panelBg, accent, dim, now, battery, apps, pinned,
                    onApps = { overlay = Overlay.APP_MENU }, onSettings = { overlay = Overlay.SETTINGS },
                    onLaunch = { launchApp(it) }, onWorkspace = { scope.launch { store.setCurrentWorkspace(it) } },
                    onWindows = { overlay = Overlay.WINDOW_MANAGER })
                DesktopArea(Modifier.weight(1f).fillMaxHeight(), apps, shortcuts, accent, panelFg, dim,
                    onLaunch = { launchApp(it) }, onMove = { id, x, y -> scope.launch { store.updateShortcutPosition(id, x, y) } },
                    onRemove = { id -> scope.launch { store.removeShortcut(id) } }, onOpenMenu = { overlay = Overlay.APP_MENU }, onOpenSettings = { overlay = Overlay.SETTINGS }, onRefresh = { refreshApps() }, onLinuxEnv = { overlay = Overlay.LINUX_ENV })
            }
            PanelPosition.RIGHT -> Row(Modifier.fillMaxSize()) {
                DesktopArea(Modifier.weight(1f).fillMaxHeight(), apps, shortcuts, accent, panelFg, dim,
                    onLaunch = { launchApp(it) }, onMove = { id, x, y -> scope.launch { store.updateShortcutPosition(id, x, y) } },
                    onRemove = { id -> scope.launch { store.removeShortcut(id) } }, onOpenMenu = { overlay = Overlay.APP_MENU }, onOpenSettings = { overlay = Overlay.SETTINGS }, onRefresh = { refreshApps() }, onLinuxEnv = { overlay = Overlay.LINUX_ENV })
                PanelBarVertical(prefs, panelFg, panelBg, accent, dim, now, battery, apps, pinned,
                    onApps = { overlay = Overlay.APP_MENU }, onSettings = { overlay = Overlay.SETTINGS },
                    onLaunch = { launchApp(it) }, onWorkspace = { scope.launch { store.setCurrentWorkspace(it) } },
                    onWindows = { overlay = Overlay.WINDOW_MANAGER })
            }
        }

        if (overlay == Overlay.APP_MENU) {
            AppMenuOverlay(
                apps = apps, favorites = favorites, recents = recents, pinned = pinned.toSet(), query = query, category = category, accent = accent,
                launchMode = launchMode,
                onQuery = { query = it }, onCategory = { category = it },
                onDismiss = { overlay = Overlay.NONE; query = ""; category = AppCategory.ALL },
                onLaunch = { launchApp(it) }, onInfo = { showAppInfo(it) },
                onToggleFavorite = { scope.launch { store.toggleFavorite(it.packageName) } },
                onTogglePinned = { scope.launch { store.togglePinned(it.packageName) } },
                onAddShortcut = { app -> scope.launch { store.addShortcut(DesktopShortcut(id = app.packageName + ":" + System.currentTimeMillis(), label = app.label, packageName = app.packageName, x = 0.08f + (shortcuts.size % 5) * 0.1f, y = 0.08f + (shortcuts.size / 5) * 0.14f)) } },
                onLaunchMode = { scope.launch { store.setLaunchMode(it) } },
                onLaunchWindowed = { app, mode, snap -> launchApp(app, mode, snap) }
            )
        }

        if (overlay == Overlay.WINDOW_MANAGER) {
            WindowManagerOverlay(
                sessions = sessions.filter { it.workspace == prefs.currentWorkspace },
                allSessions = sessions,
                workspace = prefs.currentWorkspace,
                accent = accent,
                launchMode = launchMode,
                onDismiss = { overlay = Overlay.NONE },
                onLaunch = { s -> launchApp(AppEntry(s.label, s.packageName, s.activityName, null, AppCategory.OTHER), s.mode) },
                onClose = { scope.launch { store.removeSession(it.id) } },
                onMoveWorkspace = { s, ws -> scope.launch { store.moveSessionToWorkspace(s.id, ws) } },
                onClearWorkspace = { scope.launch { store.clearWorkspaceSessions(prefs.currentWorkspace) } },
                onLaunchMode = { scope.launch { store.setLaunchMode(it) } }
            )
        }

        if (overlay == Overlay.WORKSPACE_OVERVIEW) {
            WorkspaceOverviewOverlay(
                prefs = prefs,
                sessions = sessions,
                accent = accent,
                onDismiss = { overlay = Overlay.NONE },
                onSwitch = { switchWorkspace(it); overlay = Overlay.NONE },
                onMoveSession = { s, ws -> scope.launch { store.moveSessionToWorkspace(s.id, ws) } }
            )
        }

        if (overlay == Overlay.LINUX_ENV) {
            fun runLinux(name: String, script: String, markInstalled: Boolean? = null) {
                val r = termux.runBash(script, background = false)
                scope.launch {
                    if (r.isSuccess) {
                        if (markInstalled != null) store.setLinuxInstalled(markInstalled, "$name sent to Termux") else store.setLinuxStatus("$name sent to Termux")
                        store.appendLinuxLog("$name: ${r.getOrNull() ?: "sent"}")
                        statusMsg = "$name sent to Termux"
                    } else {
                        val msg = r.exceptionOrNull()?.message ?: "Failed"
                        store.setLinuxStatus("$name failed: $msg")
                        store.appendLinuxLog("ERROR $name: $msg")
                        statusMsg = msg
                    }
                }
            }
            LinuxEnvOverlay(
                env = linuxEnv,
                log = linuxLog,
                accent = accent,
                termuxInstalled = termux.isTermuxInstalled(),
                termuxX11Installed = termux.isTermuxX11Installed(),
                runCommandPermission = termux.hasRunCommandPermission(),
                onDismiss = { overlay = Overlay.NONE },
                onSetPrefix = { scope.launch { store.setLinuxPrefix(it); store.appendLinuxLog("Set Gentoo prefix: $it") } },
                onOpenTermux = { if (!termux.launchTermux()) statusMsg = "Termux not installed" else scope.launch { store.appendLinuxLog("Launched Termux") } },
                onOpenTermuxX11 = { if (!termux.launchTermuxX11()) statusMsg = "Termux:X11 not installed" else scope.launch { store.appendLinuxLog("Launched Termux:X11") } },
                onOpenTermuxSettings = { termux.openTermuxAppInfo() },
                onPrepareBootstrap = { runLinux("Bootstrap", termux.bootstrapScript(linuxEnv.prefixDir)) },
                onInstallGentoo = { runLinux("Gentoo install", termux.installGentooScript(linuxEnv.prefixDir), markInstalled = true) },
                onStartShell = { runLinux("Start shell", termux.startShellScript(linuxEnv.prefixDir)) },
                onStop = { runLinux("Stop", termux.stopScript(linuxEnv.prefixDir)) },
                onStatus = { runLinux("Status", termux.statusScript(linuxEnv.prefixDir)) },
                onBackup = { runLinux("Backup", termux.backupScript(linuxEnv.prefixDir)) },
                onRestore = { runLinux("Restore", termux.restoreScript(linuxEnv.prefixDir)) },
                onPortageSync = { runLinux("Portage sync", termux.portageSyncScript()) },
                onInstallX11 = { runLinux("Install X11 deps", termux.installGuiDepsScript()) },
                onStartX11 = { runLinux("Start X11 GUI session", termux.startX11GuiScript(linuxEnv.prefixDir)) },
                onMarkInstalled = { scope.launch { store.setLinuxInstalled(true, "Marked installed (manual)"); store.appendLinuxLog("Marked Gentoo environment as installed") } },
                onMarkNotInstalled = { scope.launch { store.setLinuxInstalled(false, "Marked not installed"); store.appendLinuxLog("Marked Gentoo environment as not installed") } },
                onClearLog = { scope.launch { store.clearLinuxLog() } }
            )
        }

        statusMsg?.let { msg ->
            Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.TopCenter) {
                Box(Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xEE1A2A20)).border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(8.dp)).padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Text(msg, color = Color(0xFFDCEFE2), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }
            }
            LaunchedEffect(msg) { delay(2600); if (statusMsg == msg) statusMsg = null }
        }

        if (overlay == Overlay.SETTINGS) {
            SettingsOverlay(prefs = prefs, accent = accent, onDismiss = { overlay = Overlay.NONE },
                onWallpaper = { scope.launch { store.setWallpaper(it) } }, onAccent = { scope.launch { store.setAccent(it) } },
                onPanelPos = { scope.launch { store.setPanelPosition(it) } }, onPanelSize = { scope.launch { store.setPanelSize(it) } },
                onClock = { scope.launch { store.setShowClock(it) } }, onBattery = { scope.launch { store.setShowBattery(it) } },
                onWorkspaceCount = { scope.launch { store.setWorkspaceCount(it) } },
                onOpenLinuxEnv = { overlay = Overlay.LINUX_ENV })
        }

        if (overlay == Overlay.APP_INFO && selectedApp != null) {
            val app = selectedApp!!
            AlertDialog(onDismissRequest = { overlay = Overlay.NONE },
                confirmButton = { TextButton(onClick = { overlay = Overlay.NONE }) { Text("Close", color = accent) } },
                title = { Text(app.label, color = Color(0xFFE8F3EA)) },
                text = {
                    Column {
                        Text("Package: ${app.packageName}", color = Color(0xFFB9CCBF), fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                        if (app.activityName != null) Text("Activity: ${app.activityName}", color = Color(0xFF9AB7A3), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        Text("Category: ${app.category.label}", color = Color(0xFF9AB7A3), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply { data = Uri.parse("package:${app.packageName}"); addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }) }, colors = ButtonDefaults.buttonColors(containerColor = accent.copy(alpha = 0.2f))) { Text("Open Android App Info", color = accent) }
                    }
                }, containerColor = Color(0xFF17201A))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DesktopArea(
    modifier: Modifier,
    apps: List<AppEntry>,
    shortcuts: List<DesktopShortcut>,
    accent: Color,
    fg: Color,
    dim: Color,
    onLaunch: (AppEntry) -> Unit,
    onMove: (String, Float, Float) -> Unit,
    onRemove: (String) -> Unit,
    onOpenMenu: () -> Unit,
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit,
    onLinuxEnv: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    BoxWithConstraints(modifier = modifier.background(Color.Transparent).combinedClickable(onClick = { menuExpanded = false }, onLongClick = { menuExpanded = true })) {
        val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val h = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
            DropdownMenuItem(text = { Text("Open Applications") }, onClick = { menuExpanded = false; onOpenMenu() })
            DropdownMenuItem(text = { Text("Linux Environment") }, onClick = { menuExpanded = false; onLinuxEnv() })
            DropdownMenuItem(text = { Text("Refresh apps") }, onClick = { menuExpanded = false; onRefresh() })
            DropdownMenuItem(text = { Text("Desktop Settings") }, onClick = { menuExpanded = false; onOpenSettings() })
        }
        if (shortcuts.isEmpty()) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("FOGONA LINUX DESKTOP", color = fg.copy(alpha = 0.25f), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                Spacer(Modifier.height(8.dp))
                Text("Desktop ready  •  Super+A apps  S settings  W windows  L Linux  O overview  R refresh  1-8 workspaces", color = dim.copy(alpha = 0.6f), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            }
        }
        shortcuts.forEach { sc ->
            val app = apps.find { it.packageName == sc.packageName }
            var offsetX by remember(sc.id, sc.x) { mutableStateOf(sc.x * w) }
            var offsetY by remember(sc.id, sc.y) { mutableStateOf(sc.y * h) }
            var iconMenu by remember { mutableStateOf(false) }
            Box(Modifier.offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }.size(84.dp)
                .pointerInput(sc.id) { detectDragGestures(onDragEnd = { onMove(sc.id, offsetX / w, offsetY / h) }) { change, drag -> change.consume(); offsetX = (offsetX + drag.x).coerceIn(0f, w - 120f); offsetY = (offsetY + drag.y).coerceIn(0f, h - 120f) } }
                .combinedClickable(onClick = { if (app != null) onLaunch(app) }, onLongClick = { iconMenu = true }),
                contentAlignment = Alignment.TopCenter) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(4.dp)) {
                    AppIcon(app?.icon, sc.label, 44.dp)
                    Spacer(Modifier.height(4.dp))
                    Text(sc.label, color = fg, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, fontFamily = FontFamily.Monospace, lineHeight = 12.sp)
                }
                DropdownMenu(expanded = iconMenu, onDismissRequest = { iconMenu = false }) {
                    DropdownMenuItem(text = { Text("Open") }, onClick = { iconMenu = false; if (app != null) onLaunch(app) })
                    DropdownMenuItem(text = { Text("Remove shortcut") }, onClick = { iconMenu = false; onRemove(sc.id) })
                }
            }
        }
    }
}

@Composable
private fun AppIcon(drawable: Drawable?, label: String, size: androidx.compose.ui.unit.Dp) {
    if (drawable != null) {
        val bmp = remember(drawable) { runCatching { drawable.toBitmap(96, 96).asImageBitmap() }.getOrNull() }
        if (bmp != null) {
            Image(bitmap = bmp, contentDescription = label, modifier = Modifier.size(size).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Fit)
        } else FallbackIcon(label, size)
    } else FallbackIcon(label, size)
}

@Composable
private fun FallbackIcon(label: String, size: androidx.compose.ui.unit.Dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(10.dp)).background(Color(0xFF2A3A30)), contentAlignment = Alignment.Center) {
        Text(label.take(1).uppercase(), color = Color(0xFF9AD9A8), fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PanelBar(
    prefs: DesktopPrefs, fg: Color, panelBg: Color, accent: Color, dim: Color, now: Date, battery: String,
    apps: List<AppEntry>, recents: List<String>, pinned: List<String>,
    onApps: () -> Unit, onSettings: () -> Unit, onLaunch: (AppEntry) -> Unit, onWorkspace: (Int) -> Unit,
    onWindows: () -> Unit,
) {
    val ctx = LocalContext.current
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dateFmt = remember { SimpleDateFormat("EEE MMM d", Locale.getDefault()) }
    Row(Modifier.fillMaxWidth().height(prefs.panelSizeDp.dp).background(panelBg).border(1.dp, Color(0xFF243128)).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.clip(RoundedCornerShape(8.dp)).background(accent.copy(alpha = 0.15f)).clickable { onApps() }.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Apps, contentDescription = "Apps", tint = accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Applications", color = accent, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.width(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            for (i in 1..prefs.workspaceCount) {
                val active = i == prefs.currentWorkspace
                Box(Modifier.padding(horizontal = 2.dp).size(24.dp).clip(RoundedCornerShape(4.dp))
                    .background(if (active) accent.copy(alpha = 0.25f) else Color.Transparent)
                    .border(1.dp, if (active) accent else Color(0xFF3A4A3F), RoundedCornerShape(4.dp))
                    .clickable { onWorkspace(i) }, contentAlignment = Alignment.Center) {
                    Text("$i", color = if (active) accent else dim, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                }
            }
            Spacer(Modifier.width(4.dp))
            Box(Modifier.padding(horizontal = 2.dp).clip(RoundedCornerShape(4.dp)).border(1.dp, Color(0xFF3A4A3F), RoundedCornerShape(4.dp)).clickable { onWindows() }.padding(horizontal = 6.dp, vertical = 4.dp)) {
                Text("WS", color = dim, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
            }
        }
        Spacer(Modifier.width(8.dp))
        // Pinned quick-launch
        Row(verticalAlignment = Alignment.CenterVertically) {
            pinned.mapNotNull { pkg -> apps.find { it.packageName == pkg } }.take(6).forEach { app ->
                Box(Modifier.padding(horizontal = 2.dp).clip(RoundedCornerShape(6.dp)).clickable { onLaunch(app) }.padding(3.dp)) {
                    AppIcon(app.icon, app.label, 24.dp)
                }
            }
        }
        Spacer(Modifier.width(6.dp))
        Box(Modifier.width(1.dp).height(20.dp).background(Color(0xFF34483C)))
        Spacer(Modifier.width(6.dp))
        // Recent/running indicators
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            recents.filter { it !in pinned }.take(5).mapNotNull { pkg -> apps.find { it.packageName == pkg } }.forEach { app ->
                Box(Modifier.padding(horizontal = 2.dp).clip(RoundedCornerShape(6.dp)).clickable { onLaunch(app) }.padding(3.dp)) {
                    AppIcon(app.icon, app.label, 22.dp)
                }
            }
            if (recents.isEmpty() && pinned.isEmpty()) Text("No recent apps", color = dim.copy(alpha = 0.5f), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }
        if (prefs.showBattery) { Text(battery, color = dim, fontFamily = FontFamily.Monospace, fontSize = 11.sp); Spacer(Modifier.width(10.dp)) }
        IconButton(onClick = { runCatching { val sb = ctx.statusBarService(); sb?.let { @Suppress("DEPRECATION") it.javaClass.getMethod("expandNotificationsPanel").invoke(it) } } }, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.Notifications, contentDescription = "Notifications", tint = dim, modifier = Modifier.size(18.dp)) }
        IconButton(onClick = { runCatching { ctx.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.Wifi, contentDescription = "Network", tint = dim, modifier = Modifier.size(18.dp)) }
        IconButton(onClick = onWindows, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.WebAsset, contentDescription = "Windows", tint = dim, modifier = Modifier.size(18.dp)) }
        IconButton(onClick = onSettings, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.Settings, contentDescription = "Settings", tint = dim, modifier = Modifier.size(18.dp)) }
        Spacer(Modifier.width(6.dp))
        if (prefs.showClock) {
            Column(horizontalAlignment = Alignment.End) {
                Text(timeFmt.format(now), color = fg, fontFamily = FontFamily.Monospace, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(dateFmt.format(now), color = dim, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
            }
        }
    }
}

private fun Context.statusBarService(): Any? = try { getSystemService("statusbar") } catch (_: Exception) { null }

@Composable
private fun PanelBarVertical(
    prefs: DesktopPrefs, fg: Color, panelBg: Color, accent: Color, dim: Color, now: Date, battery: String,
    apps: List<AppEntry>, pinned: List<String>,
    onApps: () -> Unit, onSettings: () -> Unit, onLaunch: (AppEntry) -> Unit, onWorkspace: (Int) -> Unit,
    onWindows: () -> Unit,
) {
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    Column(Modifier.fillMaxHeight().width(prefs.panelSizeDp.dp).background(panelBg).border(1.dp, Color(0xFF243128)).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.clip(RoundedCornerShape(8.dp)).background(accent.copy(alpha = 0.15f)).clickable { onApps() }.padding(8.dp)) { Icon(Icons.Default.Apps, contentDescription = "Apps", tint = accent) }
        Spacer(Modifier.height(12.dp))
        for (i in 1..prefs.workspaceCount) {
            val active = i == prefs.currentWorkspace
            Box(Modifier.padding(vertical = 2.dp).size(24.dp).clip(RoundedCornerShape(4.dp)).background(if (active) accent.copy(alpha = 0.25f) else Color.Transparent).border(1.dp, if (active) accent else Color(0xFF3A4A3F), RoundedCornerShape(4.dp)).clickable { onWorkspace(i) }, contentAlignment = Alignment.Center) { Text("$i", color = if (active) accent else dim, fontSize = 10.sp) }
        }
        Spacer(Modifier.height(8.dp))
        pinned.mapNotNull { pkg -> apps.find { it.packageName == pkg } }.take(5).forEach { app ->
            Box(Modifier.padding(vertical = 3.dp).clip(RoundedCornerShape(6.dp)).clickable { onLaunch(app) }.padding(3.dp)) { AppIcon(app.icon, app.label, 24.dp) }
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onWindows) { Icon(Icons.Default.WebAsset, contentDescription = "Windows", tint = dim) }
        IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, contentDescription = "Settings", tint = dim) }
        if (prefs.showBattery) Text(battery.replace("BAT ", "").replace(" CHG", "⚡"), color = dim, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
        if (prefs.showClock) Text(timeFmt.format(now), color = fg, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppMenuOverlay(
    apps: List<AppEntry>,
    favorites: Set<String>,
    recents: List<String>,
    pinned: Set<String>,
    query: String,
    category: AppCategory,
    accent: Color,
    launchMode: LaunchMode,
    onQuery: (String) -> Unit,
    onCategory: (AppCategory) -> Unit,
    onDismiss: () -> Unit,
    onLaunch: (AppEntry) -> Unit,
    onInfo: (AppEntry) -> Unit,
    onToggleFavorite: (AppEntry) -> Unit,
    onTogglePinned: (AppEntry) -> Unit,
    onAddShortcut: (AppEntry) -> Unit,
    onLaunchMode: (LaunchMode) -> Unit,
    onLaunchWindowed: (AppEntry, LaunchMode, SnapPosition) -> Unit,
) {
    val favApps = remember(apps, favorites) { apps.filter { favorites.contains(it.packageName) } }
    val recentApps = remember(apps, recents) { recents.mapNotNull { pkg -> apps.find { it.packageName == pkg } } }
    val filtered = remember(apps, query, category, favorites, recents) {
        val q = query.trim().lowercase()
        val base = when (category) {
            AppCategory.FAVORITES -> favApps
            AppCategory.RECENT -> recentApps
            AppCategory.ALL -> apps
            else -> apps.filter { it.category == category }
        }
        if (q.isEmpty()) base else base.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
    }
    var menuFor by remember { mutableStateOf<AppEntry?>(null) }
    val categories = listOf(AppCategory.FAVORITES, AppCategory.RECENT, AppCategory.ALL, AppCategory.INTERNET, AppCategory.MEDIA, AppCategory.GAMES, AppCategory.TOOLS, AppCategory.SYSTEM, AppCategory.OTHER)

    Box(Modifier.fillMaxSize().background(Color(0xCC0E1411)).clickable { onDismiss() }, contentAlignment = Alignment.CenterStart) {
        Row(Modifier.fillMaxHeight().fillMaxWidth(0.92f).background(Color(0xFF141C17)).border(1.dp, Color(0xFF294033)).clickable(enabled = false) {}) {
            // Category rail (Linux launcher style)
            Column(Modifier.width(150.dp).fillMaxHeight().background(Color(0xFF101713)).padding(vertical = 10.dp)) {
                Text("CATEGORIES", color = accent, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                categories.forEach { cat ->
                    val selected = category == cat
                    val count = when (cat) {
                        AppCategory.FAVORITES -> favApps.size
                        AppCategory.RECENT -> recentApps.size
                        AppCategory.ALL -> apps.size
                        else -> apps.count { it.category == cat }
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp).clip(RoundedCornerShape(6.dp))
                        .background(if (selected) accent.copy(alpha = 0.18f) else Color.Transparent)
                        .clickable { onCategory(cat) }.padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(cat.label, color = if (selected) accent else Color(0xFFDCEFE2), fontFamily = FontFamily.Monospace, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Text("$count", color = if (selected) accent.copy(alpha = 0.8f) else Color(0xFF70877A), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    }
                }
                Spacer(Modifier.weight(1f))
                Text("Phase 2", color = Color(0xFF60756A), fontFamily = FontFamily.Monospace, fontSize = 10.sp, modifier = Modifier.padding(12.dp))
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(Color(0xFF294033)))
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Apps, contentDescription = null, tint = accent)
                    Spacer(Modifier.width(8.dp))
                    Text("Applications", color = Color(0xFFE8F3EA), fontFamily = FontFamily.Monospace, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(10.dp))
                    Text("${filtered.size}", color = Color(0xFF8AA596), fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF9AB7A3)) }
                }
                OutlinedTextField(value = query, onValueChange = onQuery, modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                    placeholder = { Text("Search applications...", fontFamily = FontFamily.Monospace) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = accent) }, singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color(0xFFE8F3EA), unfocusedTextColor = Color(0xFFE8F3EA), focusedBorderColor = accent, unfocusedBorderColor = Color(0xFF355243), cursorColor = accent, focusedContainerColor = Color(0xFF101713), unfocusedContainerColor = Color(0xFF101713)))
                Spacer(Modifier.height(8.dp))
                Row(Modifier.padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Launch:", color = Color(0xFF9AB7A3), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    listOf(LaunchMode.NORMAL, LaunchMode.FREEFORM, LaunchMode.SPLIT_ADJACENT).forEach { m ->
                        val sel = launchMode == m
                        Box(Modifier.clip(RoundedCornerShape(6.dp)).background(if (sel) accent.copy(alpha = 0.2f) else Color(0xFF1A241F)).border(1.dp, if (sel) accent else Color(0xFF355243), RoundedCornerShape(6.dp)).clickable { onLaunchMode(m) }.padding(horizontal = 8.dp, vertical = 6.dp)) {
                            Text(m.label, color = if (sel) accent else Color(0xFFDCEFE2), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
                    if (query.isBlank() && category == AppCategory.ALL && favApps.isNotEmpty()) {
                        item { SectionLabel("FAVORITES", accent) }
                        item { AppGridRow(favApps, favorites, onLaunch = onLaunch, onLong = { menuFor = it }) }
                    }
                    if (query.isBlank() && category == AppCategory.ALL && recentApps.isNotEmpty()) {
                        item { SectionLabel("RECENT", accent) }
                        item { AppGridRow(recentApps.take(8), favorites, onLaunch = onLaunch, onLong = { menuFor = it }) }
                    }
                    item { SectionLabel(if (query.isBlank()) category.label.uppercase() else "SEARCH RESULTS", accent) }
                    items(filtered, key = { it.packageName + ":" + (it.activityName ?: "") }) { app ->
                        AppRow(app = app, favorite = favorites.contains(app.packageName), pinned = pinned.contains(app.packageName), accent = accent,
                            onLaunch = { onLaunch(app) }, onLong = { menuFor = app })
                    }
                    item { Spacer(Modifier.height(20.dp)) }
                }
            }
        }

        val app = menuFor
        if (app != null) {
            AlertDialog(onDismissRequest = { menuFor = null },
                confirmButton = { TextButton(onClick = { menuFor = null }) { Text("Close", color = accent) } },
                title = { Text(app.label, color = Color(0xFFE8F3EA)) },
                text = {
                    Column {
                        MenuAction("Launch (default mode)", accent) { onLaunch(app); menuFor = null }
                        MenuAction("Launch normal", accent) { onLaunchWindowed(app, LaunchMode.NORMAL, SnapPosition.CENTER); menuFor = null }
                        MenuAction("Launch freeform (center)", accent) { onLaunchWindowed(app, LaunchMode.FREEFORM, SnapPosition.CENTER); menuFor = null }
                        MenuAction("Launch freeform (left)", accent) { onLaunchWindowed(app, LaunchMode.FREEFORM, SnapPosition.LEFT); menuFor = null }
                        MenuAction("Launch freeform (right)", accent) { onLaunchWindowed(app, LaunchMode.FREEFORM, SnapPosition.RIGHT); menuFor = null }
                        MenuAction("Launch freeform (maximized)", accent) { onLaunchWindowed(app, LaunchMode.FREEFORM, SnapPosition.MAXIMIZE); menuFor = null }
                        MenuAction("Launch split/adjacent", accent) { onLaunchWindowed(app, LaunchMode.SPLIT_ADJACENT, SnapPosition.CENTER); menuFor = null }
                        HorizontalDivider(color = Color(0xFF294033))
                        MenuAction(if (favorites.contains(app.packageName)) "Remove favorite" else "Add favorite", accent) { onToggleFavorite(app); menuFor = null }
                        MenuAction(if (pinned.contains(app.packageName)) "Unpin from panel" else "Pin to panel", accent) { onTogglePinned(app); menuFor = null }
                        MenuAction("Add desktop shortcut", accent) { onAddShortcut(app); menuFor = null }
                        MenuAction("App info", accent) { onInfo(app); menuFor = null }
                    }
                }, containerColor = Color(0xFF17201A))
        }
    }
}

@Composable
private fun SectionLabel(text: String, accent: Color) {
    Text(text, color = accent, fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp, top = 10.dp, bottom = 6.dp))
}

@Composable
private fun MenuAction(label: String, accent: Color, onClick: () -> Unit) {
    Text(label, color = Color(0xFFDCEFE2), modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 10.dp), fontFamily = FontFamily.Monospace)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppGridRow(apps: List<AppEntry>, favorites: Set<String>, onLaunch: (AppEntry) -> Unit, onLong: (AppEntry) -> Unit) {
    Column {
        apps.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { app ->
                    Column(Modifier.weight(1f).padding(6.dp).clip(RoundedCornerShape(8.dp)).combinedClickable(onClick = { onLaunch(app) }, onLongClick = { onLong(app) }).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        AppIcon(app.icon, app.label, 40.dp)
                        Spacer(Modifier.height(4.dp))
                        Text(app.label, color = Color(0xFFDCEFE2), fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, fontFamily = FontFamily.Monospace)
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppRow(app: AppEntry, favorite: Boolean, pinned: Boolean, accent: Color, onLaunch: () -> Unit, onLong: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).combinedClickable(onClick = onLaunch, onLongClick = onLong).padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        AppIcon(app.icon, app.label, 34.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(app.label, color = Color(0xFFE8F3EA), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(app.packageName, color = Color(0xFF8AA596), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontFamily = FontFamily.Monospace)
        }
        if (pinned) Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = Color(0xFF9AB7A3), modifier = Modifier.size(14.dp))
        if (favorite) { Spacer(Modifier.width(6.dp)); Icon(Icons.Default.Star, contentDescription = "Favorite", tint = accent, modifier = Modifier.size(16.dp)) }
    }
}

@Composable
private fun SettingsOverlay(
    prefs: DesktopPrefs,
    accent: Color,
    onDismiss: () -> Unit,
    onWallpaper: (Long) -> Unit,
    onAccent: (Long) -> Unit,
    onPanelPos: (PanelPosition) -> Unit,
    onPanelSize: (Int) -> Unit,
    onClock: (Boolean) -> Unit,
    onBattery: (Boolean) -> Unit,
    onWorkspaceCount: (Int) -> Unit,
    onOpenLinuxEnv: () -> Unit,
) {
    val wallpapers = listOf(0xFF1B2A22, 0xFF101820, 0xFF1E1E2E, 0xFF1A2230, 0xFF2A1F1F, 0xFF202820)
    val accents = listOf(0xFF7CDA8A, 0xFF7DD3FC, 0xFFF6C177, 0xFFE0A3FF, 0xFFFF8A80)
    Box(Modifier.fillMaxSize().background(Color(0xCC0E1411)).clickable { onDismiss() }, contentAlignment = Alignment.Center) {
        Column(Modifier.width(760.dp).fillMaxHeight(0.92f).background(Color(0xFF141C17)).border(1.dp, Color(0xFF294033)).clickable(enabled = false) {}.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Settings, contentDescription = null, tint = accent)
                Spacer(Modifier.width(8.dp))
                Text("Desktop Settings", color = Color(0xFFE8F3EA), fontFamily = FontFamily.Monospace, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF9AB7A3)) }
            }
            HorizontalDivider(color = Color(0xFF294033))
            LazyColumn(Modifier.fillMaxSize().padding(top = 10.dp)) {
                item { SettingHeader("Appearance", accent) }
                item { Text("Wallpaper color", color = Color(0xFFDCEFE2), fontFamily = FontFamily.Monospace, fontSize = 13.sp) }
                item { Row(Modifier.padding(vertical = 8.dp)) { wallpapers.forEach { c -> Box(Modifier.padding(end = 8.dp).size(34.dp).clip(RoundedCornerShape(6.dp)).background(Color(c.toInt())).border(if (prefs.wallpaperColor == c) 2.dp else 1.dp, if (prefs.wallpaperColor == c) accent else Color(0xFF44584B), RoundedCornerShape(6.dp)).clickable { onWallpaper(c) }) } } }
                item { Text("Accent color", color = Color(0xFFDCEFE2), fontFamily = FontFamily.Monospace, fontSize = 13.sp) }
                item { Row(Modifier.padding(vertical = 8.dp)) { accents.forEach { c -> Box(Modifier.padding(end = 8.dp).size(34.dp).clip(RoundedCornerShape(6.dp)).background(Color(c.toInt())).border(if (prefs.accentColor == c) 2.dp else 1.dp, if (prefs.accentColor == c) Color.White else Color(0xFF44584B), RoundedCornerShape(6.dp)).clickable { onAccent(c) }) } } }

                item { SettingHeader("Panel", accent) }
                item { Text("Position", color = Color(0xFFDCEFE2), fontFamily = FontFamily.Monospace, fontSize = 13.sp) }
                item { Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { PanelPosition.values().forEach { pos -> val selected = prefs.panelPosition == pos; Box(Modifier.clip(RoundedCornerShape(6.dp)).background(if (selected) accent.copy(alpha = 0.2f) else Color(0xFF1A241F)).border(1.dp, if (selected) accent else Color(0xFF355243), RoundedCornerShape(6.dp)).clickable { onPanelPos(pos) }.padding(horizontal = 12.dp, vertical = 8.dp)) { Text(pos.name.lowercase().replaceFirstChar { it.uppercase() }, color = if (selected) accent else Color(0xFFDCEFE2), fontFamily = FontFamily.Monospace, fontSize = 12.sp) } } } }
                item { SettingRow("Show clock", prefs.showClock, accent, onClock) }
                item { SettingRow("Show battery/network indicators", prefs.showBattery, accent, onBattery) }
                item { Text("Panel size: ${prefs.panelSizeDp} dp", color = Color(0xFFDCEFE2), fontFamily = FontFamily.Monospace, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
                item { Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(48, 56, 64, 72).forEach { s -> val selected = prefs.panelSizeDp == s; Box(Modifier.clip(RoundedCornerShape(6.dp)).background(if (selected) accent.copy(alpha = 0.2f) else Color(0xFF1A241F)).border(1.dp, if (selected) accent else Color(0xFF355243), RoundedCornerShape(6.dp)).clickable { onPanelSize(s) }.padding(horizontal = 12.dp, vertical = 8.dp)) { Text("$s", color = if (selected) accent else Color(0xFFDCEFE2), fontFamily = FontFamily.Monospace) } } } }

                item { SettingHeader("Workspaces", accent) }
                item { Text("Workspace count: ${prefs.workspaceCount} (current: ${prefs.currentWorkspace})", color = Color(0xFFDCEFE2), fontFamily = FontFamily.Monospace, fontSize = 13.sp) }
                item { Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { (1..8).forEach { n -> val selected = prefs.workspaceCount == n; Box(Modifier.clip(RoundedCornerShape(6.dp)).background(if (selected) accent.copy(alpha = 0.2f) else Color(0xFF1A241F)).border(1.dp, if (selected) accent else Color(0xFF355243), RoundedCornerShape(6.dp)).clickable { onWorkspaceCount(n) }.padding(horizontal = 12.dp, vertical = 8.dp)) { Text("$n", color = if (selected) accent else Color(0xFFDCEFE2), fontFamily = FontFamily.Monospace) } } } }
                item { Text("Keyboard shortcuts (physical keyboard): Super/Alt/Ctrl + A (apps), S (settings), W (window manager), L (Linux environment), O/Tab (workspace overview), R (refresh apps), Left/Right (switch workspace), 1-8 (jump workspace), Enter (launch Termux if installed), Esc (close overlay).", color = Color(0xFF9AB7A3), fontSize = 12.sp, lineHeight = 17.sp) }

                item { SettingHeader("Linux Environment (Optional)", accent) }
                item {
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0xFF101713)).border(1.dp, Color(0xFF2D4036), RoundedCornerShape(8.dp)).padding(14.dp)) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Terminal, contentDescription = null, tint = accent); Spacer(Modifier.width(8.dp)); Text("Gentoo Linux (PRoot) — optional", color = Color(0xFFE8F3EA), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold) }
                            Spacer(Modifier.height(8.dp))
                            Text("Open the Linux Environment manager to install/manage Gentoo (rootless PRoot via Termux): bootstrap deps, install Gentoo, start/stop shell, status, backup/restore, Portage sync, and Termux:X11 GUI. No root, no bootloader unlock, no VM/kernel.", color = Color(0xFF9AB7A3), fontSize = 12.sp, lineHeight = 17.sp)
                            Spacer(Modifier.height(10.dp))
                            SmallAction("Open Linux Environment / Install Gentoo", accent) { onOpenLinuxEnv() }
                            Spacer(Modifier.height(8.dp))
                            Text("Shortcut: Super/Alt/Ctrl + L", color = Color(0xFFB9CCBF), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        }
                    }
                }

                item { SettingHeader("About", accent) }
                item { Text("Linux Launcher v1.0. Desktop-environment style Android launcher. Real Android app launches, optional windowed/freeform modes with fallback, workspaces/shortcuts, and optional rootless Termux/PRoot Gentoo environment (no root/bootloader unlock/VM).", color = Color(0xFF9AB7A3), fontSize = 12.sp, lineHeight = 17.sp, fontFamily = FontFamily.Monospace) }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun SettingHeader(text: String, accent: Color) {
    Text(text, color = accent, fontFamily = FontFamily.Monospace, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))
}

@Composable
private fun SettingRow(label: String, value: Boolean, accent: Color, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color(0xFFDCEFE2), fontFamily = FontFamily.Monospace, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Switch(checked = value, onCheckedChange = onChange)
    }
}

@Composable
private fun WindowManagerOverlay(
    sessions: List<WindowSession>,
    allSessions: List<WindowSession>,
    workspace: Int,
    accent: Color,
    launchMode: LaunchMode,
    onDismiss: () -> Unit,
    onLaunch: (WindowSession) -> Unit,
    onClose: (WindowSession) -> Unit,
    onMoveWorkspace: (WindowSession, Int) -> Unit,
    onClearWorkspace: () -> Unit,
    onLaunchMode: (LaunchMode) -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Color(0xCC0E1411)).clickable { onDismiss() }, contentAlignment = Alignment.Center) {
        Column(Modifier.width(760.dp).fillMaxHeight(0.86f).background(Color(0xFF141C17)).border(1.dp, Color(0xFF294033)).clickable(enabled = false) {}.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.WebAsset, contentDescription = null, tint = accent)
                Spacer(Modifier.width(8.dp))
                Text("Window Manager / Sessions", color = Color(0xFFE8F3EA), fontFamily = FontFamily.Monospace, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF9AB7A3)) }
            }
            Text("Workspace $workspace  •  real Android activity launches (freeform/split where supported).", color = Color(0xFF9AB7A3), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Default mode:", color = Color(0xFF9AB7A3), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                listOf(LaunchMode.NORMAL, LaunchMode.FREEFORM, LaunchMode.SPLIT_ADJACENT).forEach { m ->
                    val sel = launchMode == m
                    Box(Modifier.clip(RoundedCornerShape(6.dp)).background(if (sel) accent.copy(alpha = 0.2f) else Color(0xFF1A241F)).border(1.dp, if (sel) accent else Color(0xFF355243), RoundedCornerShape(6.dp)).clickable { onLaunchMode(m) }.padding(horizontal = 10.dp, vertical = 7.dp)) {
                        Text(m.label, color = if (sel) accent else Color(0xFFDCEFE2), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("Note: Freeform/split depends on Android/device support. Unsupported modes fall back to normal launch (no fake windows).", color = Color(0xFF7F9788), fontSize = 11.sp, lineHeight = 15.sp)
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = Color(0xFF294033))
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Workspace sessions (${sessions.size})", color = accent, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onClearWorkspace) { Text("Clear workspace list", color = Color(0xFFFFA8A0)) }
            }
            LazyColumn(Modifier.weight(1f)) {
                if (sessions.isEmpty()) {
                    item { Text("No window sessions in this workspace yet. Launch apps from the menu.", color = Color(0xFF9AB7A3), fontFamily = FontFamily.Monospace, fontSize = 12.sp, modifier = Modifier.padding(12.dp)) }
                }
                items(sessions, key = { it.id }) { s ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF101713)).border(1.dp, Color(0xFF2A3C33), RoundedCornerShape(8.dp)).padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(s.label, color = Color(0xFFE8F3EA), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                                Text("${s.packageName}  •  ${s.mode.label}", color = Color(0xFF8AA596), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                            }
                            TextButton(onClick = { onLaunch(s) }) { Text("Open", color = accent) }
                            TextButton(onClick = { onClose(s) }) { Text("Remove", color = Color(0xFFFFA8A0)) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Move to:", color = Color(0xFF9AB7A3), fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(top = 8.dp))
                            (1..4).forEach { ws ->
                                Box(Modifier.clip(RoundedCornerShape(4.dp)).background(if (ws == s.workspace) accent.copy(alpha = 0.2f) else Color(0xFF1A241F)).clickable { onMoveWorkspace(s, ws) }.padding(horizontal = 8.dp, vertical = 4.dp)) {
                                    Text("WS$ws", color = if (ws == s.workspace) accent else Color(0xFFDCEFE2), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                    }
                }
                if (allSessions.any { it.workspace != workspace }) {
                    item { Spacer(Modifier.height(8.dp)); Text("Other workspaces have ${allSessions.count { it.workspace != workspace }} session(s). Switch workspace from panel.", color = Color(0xFF7F9788), fontSize = 11.sp, fontFamily = FontFamily.Monospace) }
                }
            }
        }
    }
}

@Composable
private fun WorkspaceOverviewOverlay(
    prefs: DesktopPrefs,
    sessions: List<WindowSession>,
    accent: Color,
    onDismiss: () -> Unit,
    onSwitch: (Int) -> Unit,
    onMoveSession: (WindowSession, Int) -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Color(0xDD0E1411)).clickable { onDismiss() }, contentAlignment = Alignment.Center) {
        Column(Modifier.fillMaxWidth(0.9f).fillMaxHeight(0.82f).background(Color(0xFF141C17)).border(1.dp, Color(0xFF294033)).clickable(enabled = false) {}.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Workspace Overview", color = Color(0xFFE8F3EA), fontFamily = FontFamily.Monospace, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("Super+1..8 switch  •  Super+Left/Right cycle  •  Esc close", color = Color(0xFF8AA596), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF9AB7A3)) }
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(Modifier.fillMaxSize()) {
                items((1..prefs.workspaceCount).toList()) { ws ->
                    val wsSessions = sessions.filter { it.workspace == ws }
                    val current = ws == prefs.currentWorkspace
                    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(10.dp)).background(if (current) accent.copy(alpha = 0.10f) else Color(0xFF101713)).border(1.dp, if (current) accent else Color(0xFF2A3C33), RoundedCornerShape(10.dp)).clickable { onSwitch(ws) }.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Workspace $ws", color = if (current) accent else Color(0xFFE8F3EA), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(8.dp))
                            if (current) Text("(current)", color = accent, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                            Spacer(Modifier.weight(1f))
                            Text("${wsSessions.size} session(s)", color = Color(0xFF8AA596), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                        if (wsSessions.isEmpty()) {
                            Text("Empty workspace", color = Color(0xFF70877A), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        } else {
                            wsSessions.take(6).forEach { s ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("• ${s.label}", color = Color(0xFFDCEFE2), fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = Modifier.weight(1f))
                                    Text(s.mode.label, color = Color(0xFF8AA596), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                    if (!current) {
                                        Spacer(Modifier.width(8.dp))
                                        Text("move here", color = accent, fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.clickable { onMoveSession(s, ws) }.padding(4.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LinuxEnvOverlay(
    env: LinuxEnvConfig,
    log: List<String>,
    accent: Color,
    termuxInstalled: Boolean,
    termuxX11Installed: Boolean,
    runCommandPermission: Boolean,
    onDismiss: () -> Unit,
    onSetPrefix: (String) -> Unit,
    onOpenTermux: () -> Unit,
    onOpenTermuxX11: () -> Unit,
    onOpenTermuxSettings: () -> Unit,
    onPrepareBootstrap: () -> Unit,
    onInstallGentoo: () -> Unit,
    onStartShell: () -> Unit,
    onStop: () -> Unit,
    onStatus: () -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onPortageSync: () -> Unit,
    onInstallX11: () -> Unit,
    onStartX11: () -> Unit,
    onMarkInstalled: () -> Unit,
    onMarkNotInstalled: () -> Unit,
    onClearLog: () -> Unit,
) {
    var prefix by remember(env.prefixDir) { mutableStateOf(env.prefixDir) }
    val ctx = LocalContext.current
    val sharedBackup = "/storage/emulated/0/LinuxLauncher/gentoo-backup.tar.gz"
    Box(Modifier.fillMaxSize().background(Color(0xCC0E1411)).clickable { onDismiss() }, contentAlignment = Alignment.Center) {
        Column(Modifier.width(860.dp).fillMaxHeight(0.92f).background(Color(0xFF141C17)).border(1.dp, Color(0xFF294033)).clickable(enabled = false) {}.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Terminal, contentDescription = null, tint = accent)
                Spacer(Modifier.width(8.dp))
                Text("Linux Environment (PRoot / Termux)", color = Color(0xFFE8F3EA), fontFamily = FontFamily.Monospace, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF9AB7A3)) }
            }
            Text("Optional rootless Gentoo userspace via Termux + PRoot. No root, no bootloader unlock, no VM/kernel.", color = Color(0xFF9AB7A3), fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
            LazyColumn(Modifier.fillMaxSize()) {
                item { SettingHeader("Status", accent) }
                item { StatusLine("Termux installed", if (termuxInstalled) "Yes" else "No (required)", termuxInstalled, accent) }
                item { StatusLine("Termux:X11 installed", if (termuxX11Installed) "Yes" else "No (optional, GUI)", termuxX11Installed, accent) }
                item { StatusLine("RUN_COMMAND permission", if (runCommandPermission) "Granted" else "Not granted (needed for one-tap commands)", runCommandPermission, accent) }
                item { StatusLine("Gentoo environment", if (env.installed) "Marked installed" else "Not installed", env.installed, accent) }
                item { Text("Last status: ${env.lastStatus}", color = Color(0xFFDCEFE2), fontFamily = FontFamily.Monospace, fontSize = 12.sp, modifier = Modifier.padding(vertical = 4.dp)) }

                item { SettingHeader("Configuration", accent) }
                item { Text("Prefix directory (inside Termux home)", color = Color(0xFFDCEFE2), fontFamily = FontFamily.Monospace, fontSize = 12.sp) }
                item {
                    OutlinedTextField(value = prefix, onValueChange = { prefix = it }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color(0xFFE8F3EA), unfocusedTextColor = Color(0xFFE8F3EA), focusedBorderColor = accent, unfocusedBorderColor = Color(0xFF355243), cursorColor = accent, focusedContainerColor = Color(0xFF101713), unfocusedContainerColor = Color(0xFF101713)))
                }
                item { Text("Rootfs dir: ${prefix.trimEnd('/')}/rootfs", color = Color(0xFF8AA596), fontFamily = FontFamily.Monospace, fontSize = 11.sp) }
                item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                    SmallAction("Save prefix", accent) { onSetPrefix(prefix.trim()) }
                    SmallAction("Open Termux", accent, enabled = termuxInstalled) { onOpenTermux() }
                    SmallAction("Open Termux:X11", accent, enabled = termuxX11Installed) { onOpenTermuxX11() }
                    SmallAction("Termux app info", accent, enabled = termuxInstalled) { onOpenTermuxSettings() }
                } }

                item { SettingHeader("Install / Start / Stop (real Termux commands)", accent) }
                item { Text("Sends real commands to Termux via RUN_COMMAND. Termux must allow external apps ( ~/.termux/termux.properties: allow-external-apps=true ). Runs rootless PRoot/proot-distro; no root/bootloader unlock/VM.", color = Color(0xFF9AB7A3), fontSize = 11.sp, lineHeight = 16.sp) }
                item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                    SmallAction("1. Bootstrap deps", accent, enabled = termuxInstalled) { onPrepareBootstrap() }
                    SmallAction("2. Install Gentoo", accent, enabled = termuxInstalled) { onInstallGentoo() }
                    SmallAction("Start shell", accent, enabled = termuxInstalled) { onStartShell() }
                    SmallAction("Stop", accent, enabled = termuxInstalled) { onStop() }
                } }
                item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                    SmallAction("Status/check", accent, enabled = termuxInstalled) { onStatus() }
                    SmallAction("Portage sync", accent, enabled = termuxInstalled) { onPortageSync() }
                    SmallAction("Mark installed", accent) { onMarkInstalled() }
                    SmallAction("Mark not installed", accent) { onMarkNotInstalled() }
                } }

                item { SettingHeader("Backup / Restore (via Termux)", accent) }
                item { Text("Backup/restore runs real Termux tar commands to/from shared storage. Launcher cannot read Termux private files directly without root.", color = Color(0xFF9AB7A3), fontSize = 11.sp, lineHeight = 16.sp) }
                item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                    SmallAction("Run backup", accent, enabled = termuxInstalled) { onBackup() }
                    SmallAction("Run restore", accent, enabled = termuxInstalled) { onRestore() }
                    SmallAction("Copy backup cmd", accent) { copyText(ctx, "mkdir -p /storage/emulated/0/LinuxLauncher && tar -czf '$sharedBackup' -C '${env.prefixDir.trimEnd('/')}' .") }
                    SmallAction("Copy restore cmd", accent) { copyText(ctx, "mkdir -p '${env.prefixDir.trimEnd('/')}' && tar -xzf '$sharedBackup' -C '${env.prefixDir.trimEnd('/')}'") }
                } }
                item { Text("Backup file: $sharedBackup", color = Color(0xFF8AA596), fontFamily = FontFamily.Monospace, fontSize = 10.sp) }

                item { SettingHeader("Storage info", accent) }
                item {
                    val stat = runCatching { android.os.StatFs(android.os.Environment.getDataDirectory().path) }.getOrNull()
                    val avail = stat?.let { it.availableBlocksLong * it.blockSizeLong / (1024L * 1024L * 1024L) } ?: -1L
                    val total = stat?.let { it.blockCountLong * it.blockSizeLong / (1024L * 1024L * 1024L) } ?: -1L
                    Text("Internal storage: ${avail}GB free / ${total}GB total. Gentoo rootfs is large; ensure enough free space before bootstrap.", color = Color(0xFFDCEFE2), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }

                item { SettingHeader("GUI / X11 (Phase 7)", accent) }
                item { Text("For Linux GUI apps: install Termux:X11 app + packages, then start GUI session. Launcher can send real Termux commands to install X11 deps and start termux-x11 + Gentoo login with DISPLAY=:0. Desktop/WM packages inside Gentoo (Xfce/Plasma/etc.) are installed by the user via Portage.", color = Color(0xFF9AB7A3), fontSize = 11.sp, lineHeight = 16.sp) }
                item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                    SmallAction("Install X11 deps", accent, enabled = termuxInstalled) { onInstallX11() }
                    SmallAction("Start X11 GUI session", accent, enabled = termuxInstalled) { onStartX11() }
                    SmallAction("Open Termux:X11 app", accent, enabled = termuxX11Installed) { onOpenTermuxX11() }
                } }

                item { SettingHeader("Logs", accent) }
                item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { SmallAction("Clear log", accent) { onClearLog() } } }
                item {
                    Box(Modifier.fillMaxWidth().height(180.dp).padding(top = 8.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF0D1210)).border(1.dp, Color(0xFF294033), RoundedCornerShape(8.dp)).padding(8.dp)) {
                        LazyColumn {
                            if (log.isEmpty()) item { Text("No log entries yet.", color = Color(0xFF70877A), fontFamily = FontFamily.Monospace, fontSize = 10.sp) }
                            items(log.takeLast(120)) { line -> Text(line, color = Color(0xFFB9CCBF), fontFamily = FontFamily.Monospace, fontSize = 10.sp, lineHeight = 14.sp) }
                        }
                    }
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }
}

@Composable
private fun StatusLine(label: String, value: String, ok: Boolean, accent: Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("$label:", color = Color(0xFF9AB7A3), fontFamily = FontFamily.Monospace, fontSize = 12.sp, modifier = Modifier.width(220.dp))
        Text(value, color = if (ok) accent else Color(0xFFFFC48A), fontFamily = FontFamily.Monospace, fontSize = 12.sp)
    }
}

@Composable
private fun SmallAction(label: String, accent: Color, enabled: Boolean = true, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(6.dp)).background(if (enabled) accent.copy(alpha = 0.16f) else Color(0xFF1A241F)).border(1.dp, if (enabled) accent.copy(alpha = 0.5f) else Color(0xFF355243), RoundedCornerShape(6.dp)).clickable(enabled = enabled) { onClick() }.padding(horizontal = 10.dp, vertical = 8.dp)) {
        Text(label, color = if (enabled) accent else Color(0xFF70877A), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
    }
}

private fun copyText(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    cm.setPrimaryClip(android.content.ClipData.newPlainText("linux-launcher", text))
    android.widget.Toast.makeText(context, "Copied command to clipboard", android.widget.Toast.LENGTH_SHORT).show()
}
