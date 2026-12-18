package com.fogona.linuxlauncher.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast

class TermuxHelper(private val context: Context) {
    companion object {
        const val TERMUX_PKG = "com.termux"
        const val TERMUX_X11_PKG = "com.termux.x11"
        const val TERMUX_RUN_COMMAND = "com.termux.RUN_COMMAND"
        const val TERMUX_RUN_COMMAND_PERMISSION = "com.termux.permission.RUN_COMMAND"
        const val TERMUX_SERVICE = "com.termux.app.RunCommandService"
        const val EXTRA_COMMAND_PATH = "com.termux.RUN_COMMAND_PATH"
        const val EXTRA_ARGUMENTS = "com.termux.RUN_COMMAND_ARGUMENTS"
        const val EXTRA_WORKDIR = "com.termux.RUN_COMMAND_WORKDIR"
        const val EXTRA_BACKGROUND = "com.termux.RUN_COMMAND_BACKGROUND"
        const val EXTRA_SESSION_ACTION = "com.termux.RUN_COMMAND_SESSION_ACTION"
    }

    fun isTermuxInstalled(): Boolean = installed(TERMUX_PKG)
    fun isTermuxX11Installed(): Boolean = installed(TERMUX_X11_PKG)
    fun launchTermux(): Boolean = launchPackage(TERMUX_PKG)
    fun launchTermuxX11(): Boolean = launchPackage(TERMUX_X11_PKG)
    fun openTermuxAppInfo() = openAppInfo(TERMUX_PKG)

    fun hasRunCommandPermission(): Boolean =
        context.checkSelfPermission(TERMUX_RUN_COMMAND_PERMISSION) == PackageManager.PERMISSION_GRANTED

    fun runBash(script: String, background: Boolean = false): Result<String> {
        return runCommand("/data/data/com.termux/files/usr/bin/bash", arrayOf("-lc", script), background = background)
    }

    fun runCommand(commandPath: String, args: Array<String> = emptyArray(), workdir: String? = null, background: Boolean = false): Result<String> {
        if (!isTermuxInstalled()) return Result.failure(IllegalStateException("Termux is not installed"))
        return try {
            val intent = Intent(TERMUX_RUN_COMMAND).apply {
                setClassName(TERMUX_PKG, TERMUX_SERVICE)
                putExtra(EXTRA_COMMAND_PATH, commandPath)
                putExtra(EXTRA_ARGUMENTS, args)
                if (!workdir.isNullOrBlank()) putExtra(EXTRA_WORKDIR, workdir)
                putExtra(EXTRA_BACKGROUND, background)
                putExtra(EXTRA_SESSION_ACTION, "0")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent) else context.startService(intent)
            Result.success("Sent to Termux: $commandPath ${args.joinToString(" ")}")
        } catch (e: SecurityException) {
            Result.failure(SecurityException("Termux RUN_COMMAND permission/allow-external-apps not enabled.", e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun bootstrapScript(prefixDir: String): String {
        val p = sh(prefixDir)
        return """
            set -e
            export PREFIX_DIR='$p'
            mkdir -p "${'$'}PREFIX_DIR" "${'$'}PREFIX_DIR/logs"
            LOG="${'$'}PREFIX_DIR/logs/bootstrap.log"
            {
              echo "=== Linux Launcher Gentoo/PRoot bootstrap ==="
              date
              echo "Prefix: ${'$'}PREFIX_DIR"
              pkg update -y || true
              pkg install -y proot proot-distro tar wget curl git openssh || pkg install -y proot proot-distro tar wget curl
              echo "Installed Termux packages (proot/proot-distro)."
              echo "To install Gentoo rootfs via proot-distro (recommended, rootless):"
              echo "  proot-distro install gentoo"
              echo "If proot-distro gentoo alias is unavailable, use custom rootfs extraction in ${'$'}PREFIX_DIR/rootfs."
              echo "BOOTSTRAP_OK"
            } 2>&1 | tee "${'$'}LOG"
        """.trimIndent()
    }

    fun installGentooScript(prefixDir: String): String {
        val p = sh(prefixDir)
        return """
            set -e
            export PREFIX_DIR='$p'
            mkdir -p "${'$'}PREFIX_DIR" "${'$'}PREFIX_DIR/logs"
            LOG="${'$'}PREFIX_DIR/logs/install.log"
            {
              echo "=== Gentoo install (proot-distro, rootless) ==="
              date
              pkg install -y proot-distro || true
              if proot-distro help >/dev/null 2>&1; then
                proot-distro install gentoo || proot-distro install gentoo || echo "proot-distro gentoo install failed; see log."
              else
                echo "proot-distro not available. Install Termux packages first."
                exit 1
              fi
              echo "INSTALL_DONE"
            } 2>&1 | tee "${'$'}LOG"
        """.trimIndent()
    }

    fun startShellScript(prefixDir: String): String {
        val p = sh(prefixDir)
        return """
            export PREFIX_DIR='$p'
            if command -v proot-distro >/dev/null 2>&1 && proot-distro list 2>/dev/null | grep -q gentoo; then
              exec proot-distro login gentoo
            fi
            if [ -d "${'$'}PREFIX_DIR/rootfs" ]; then
              echo "Starting custom PRoot rootfs at ${'$'}PREFIX_DIR/rootfs"
              exec proot -0 -r "${'$'}PREFIX_DIR/rootfs" -b /dev -b /proc -b /sys -b /storage -w /root /bin/sh
            fi
            echo "Gentoo/PRoot environment not installed. Run bootstrap/install first."
            echo "Prefix: ${'$'}PREFIX_DIR"
        """.trimIndent()
    }

    fun stopScript(prefixDir: String): String {
        val p = sh(prefixDir)
        return """
            echo "Stopping PRoot/Gentoo sessions (best-effort, rootless)..."
            pkill -f "proot.*${p}" || true
            pkill -f "proot-distro.*gentoo" || true
            echo "Stop signal sent. (Android/Termux cannot force-kill all child processes without root.)"
        """.trimIndent()
    }

    fun statusScript(prefixDir: String): String {
        val p = sh(prefixDir)
        return """
            export PREFIX_DIR='$p'
            echo "=== Linux Launcher status ==="
            echo "Prefix: ${'$'}PREFIX_DIR"
            echo "Rootfs exists: $( [ -d "${'$'}PREFIX_DIR/rootfs" ] && echo yes || echo no )"
            echo "proot-distro: $(command -v proot-distro >/dev/null 2>&1 && echo yes || echo no)"
            echo "proot: $(command -v proot >/dev/null 2>&1 && echo yes || echo no)"
            if command -v proot-distro >/dev/null 2>&1; then proot-distro list 2>/dev/null | sed -n '1,20p' || true; fi
            echo "Disk:"
            df -h "${'$'}HOME" 2>/dev/null | tail -n 2 || true
            echo "Processes:"
            ps -ef 2>/dev/null | grep -E "proot|gentoo" | grep -v grep || echo "No proot/gentoo process found."
        """.trimIndent()
    }

    fun backupScript(prefixDir: String): String {
        val p = sh(prefixDir)
        return """
            set -e
            mkdir -p /storage/emulated/0/LinuxLauncher
            echo "Backing up $p ..."
            tar -czf /storage/emulated/0/LinuxLauncher/gentoo-backup.tar.gz -C '$p' .
            echo "BACKUP_OK /storage/emulated/0/LinuxLauncher/gentoo-backup.tar.gz"
        """.trimIndent()
    }

    fun restoreScript(prefixDir: String): String {
        val p = sh(prefixDir)
        return """
            set -e
            mkdir -p '$p'
            echo "Restoring into $p ..."
            tar -xzf /storage/emulated/0/LinuxLauncher/gentoo-backup.tar.gz -C '$p'
            echo "RESTORE_OK"
        """.trimIndent()
    }

    fun portageSyncScript(): String = "proot-distro login gentoo -- bash -lc 'command -v emaint >/dev/null 2>&1 && emaint -a sync || (command -v emerge >/dev/null 2>&1 && emerge --sync) || echo Portage-not-found'"
    fun startX11GuiScript(prefixDir: String): String {
        val p = sh(prefixDir)
        return """
            set -e
            export PREFIX_DIR='$p'
            echo "Starting Termux:X11 + Gentoo GUI session (rootless)..."
            if ! command -v termux-x11 >/dev/null 2>&1; then
              echo "termux-x11 command not found. Install Termux:X11 package in Termux (pkg install x11-repo && pkg install termux-x11-nightly) and the Termux:X11 app."
            fi
            (termux-x11 :0 >/dev/null 2>&1 & ) || true
            sleep 1
            if command -v proot-distro >/dev/null 2>&1 && proot-distro list 2>/dev/null | grep -q gentoo; then
              exec proot-distro login gentoo --shared-tmp -- bash -lc 'export DISPLAY=:0; export XDG_RUNTIME_DIR=${'$'}TMPDIR; echo "DISPLAY=${'$'}DISPLAY"; echo "Start a GUI app/desktop inside Gentoo (if installed)."; exec bash'
            fi
            if [ -d "${'$'}PREFIX_DIR/rootfs" ]; then
              exec proot -0 -r "${'$'}PREFIX_DIR/rootfs" -b /dev -b /proc -b /sys -b /storage -b /data/data/com.termux/files/usr/tmp:/tmp -w /root /bin/sh -lc 'export DISPLAY=:0; exec /bin/sh'
            fi
            echo "No Gentoo rootfs found."
        """.trimIndent()
    }

    fun installGuiDepsScript(): String {
        return """
            set -e
            echo "Installing Termux X11 packages (rootless)..."
            pkg install -y x11-repo || true
            pkg install -y termux-x11-nightly pulseaudio || pkg install -y termux-x11-nightly || true
            echo "Termux X11 packages install attempted."
            echo "Inside Gentoo, install a desktop/WM (e.g. emerge --ask xfce-base/xfce4-meta) as needed."
        """.trimIndent()
    }


    private fun sh(s: String): String = s.replace("'", "'\\''")

    private fun installed(pkg: String): Boolean = try { context.packageManager.getPackageInfo(pkg, 0); true } catch (_: Exception) { false }
    private fun launchPackage(pkg: String): Boolean = try {
        val intent = context.packageManager.getLaunchIntentForPackage(pkg)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent != null) { context.startActivity(intent); true } else false
    } catch (_: Exception) { false }
    private fun openAppInfo(pkg: String) {
        try {
            context.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$pkg"); addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (e: Exception) { Toast.makeText(context, "Unable to open app info: ${e.message}", Toast.LENGTH_SHORT).show() }
    }
}
