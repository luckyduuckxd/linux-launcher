# Linux Launcher (Android Desktop Environment)

Kotlin + Jetpack Compose Android launcher that turns Android into a Linux-desktop-style environment (KDE/Hyprland-inspired), for standard Android devices. No root, no bootloader unlock, no system partition modification.

## Features
- **Real Android launcher** (`HOME`/`DEFAULT`) selectable as default home app.
- **Desktop**: wallpaper/accent colors, desktop shortcuts, drag/move icons, long-press desktop context menu.
- **App launcher/menu**: real installed Android apps, search, categories (Favorites/Recent/All/Internet/Media/Games/Tools/System/Other), favorites, recents, app info, add desktop shortcut, pin to panel.
- **Panel/taskbar**: top/bottom/left/right, configurable size, app launcher button, pinned quick-launch, recent/running indicators (session-based), workspace switcher, clock, battery, notifications shortcut (best-effort), network quick settings, window manager, settings.
- **Window management (supported Android APIs)**: real Android activity launches (no fake Compose-embedded apps). Modes: Normal, Freeform, Split/Adjacent. Per-app windowed launch actions (center/left/right/maximized/split). Window/session manager per workspace. Safe fallback to normal launch when freeform/split unsupported.
- **Workspaces**: 1-8 workspaces, panel switcher, workspace overview, move sessions between workspaces.
- **Keyboard shortcuts** (physical keyboard, Super/Alt/Ctrl modifier): `A` apps, `S` settings, `W` window manager, `L` Linux environment, `O`/`Tab` overview, `R` refresh apps, `Left/Right` switch workspace, `1-8` jump workspace, `Enter` launch Termux, `Esc` close overlay.
- **Optional Linux environment (rootless, Termux/PRoot)**: detects Termux/Termux:X11 + RUN_COMMAND permission, sends real Termux commands for bootstrap deps, Gentoo install (`proot-distro`), start shell, stop, status/check, backup/restore tar, Portage sync, X11 deps/start GUI session. Configurable prefix/rootfs, logs, storage info.
- **No fake functionality**: apps launch as real Android activities; Linux actions are real Termux RUN_COMMAND scripts.

## Constraints / safety
- No root required.
- No bootloader unlock.
- No system partition/image/kernel modification.
- No VM required.
- Gentoo/Termux features are optional; launcher works without them.

## Build
```sh
gradle --no-daemon assembleDebug
```
APK: `app/build/outputs/apk/debug/app-debug.apk`

## Install
```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
Then set **Linux Launcher** as the default Home app in Android settings.

## Termux / Gentoo notes (optional)
- Install Termux (and Termux:X11 for GUI apps).
- Enable external commands in Termux: `~/.termux/termux.properties` → `allow-external-apps=true`, then restart Termux.
- Grant RUN_COMMAND permission when prompted/available.
- Use **Linux Environment** (`L`) to run bootstrap/install/start/status/backup/restore/Portage/X11 commands. Commands run in Termux.

## Freeform notes
Freeform/split depends on device/Android support. Unsupported modes fall back to normal app launch.

## Project
- Package: `com.fogona.linuxlauncher`
- Min SDK: 26 (Android 8.0)
- Target SDK: 35
