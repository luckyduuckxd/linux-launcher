package com.fogona.linuxlauncher.model

enum class LinuxDistro(val label: String, val id: String) {
    GENTOO("Gentoo (PRoot, rootless)", "gentoo")
}

data class LinuxEnvConfig(
    val distro: LinuxDistro = LinuxDistro.GENTOO,
    val prefixDir: String = "/data/data/com.termux/files/home/gentoo-linux",
    val rootfsDir: String = "/data/data/com.termux/files/home/gentoo-linux/rootfs",
    val installed: Boolean = false,
    val lastStatus: String = "Not installed",
    val lastActionAt: Long = 0L
)

data class LinuxActionLog(
    val time: Long = System.currentTimeMillis(),
    val message: String
)
