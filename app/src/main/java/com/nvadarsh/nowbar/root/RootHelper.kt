package com.nvadarsh.nowbar.root

import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object RootHelper {

    fun isRootGranted(): Boolean {
        return try {
            Shell.getShell().isRoot
        } catch (_: Exception) {
            false
        }
    }

    suspend fun grantInitialPermissions(packageName: String) = withContext(Dispatchers.IO) {
        Shell.cmd(
            "appops set $packageName SYSTEM_ALERT_WINDOW allow",
            "cmd notification allow_listener $packageName/com.nvadarsh.nowbar.service.NowBarNotificationListener",
            "pm grant $packageName android.permission.POST_NOTIFICATIONS",
            "dumpsys deviceidle whitelist +$packageName"
        ).exec()
    }

    suspend fun setHeadsUpEnabled(enabled: Boolean) = withContext(Dispatchers.IO) {
        val value = if (enabled) "1" else "0"
        Shell.cmd("settings put global heads_up_notifications_enabled $value").exec()
    }

    suspend fun setIconBlacklist(icons: String) = withContext(Dispatchers.IO) {
        if (icons.isBlank()) {
            Shell.cmd("settings delete secure icon_blacklist").exec()
        } else {
            Shell.cmd("settings put secure icon_blacklist $icons").exec()
        }
    }

    suspend fun getForegroundPackage(): String = withContext(Dispatchers.IO) {
        val result = Shell.cmd(
            "dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity' | head -n 1"
        ).exec()
        val line = result.out.firstOrNull().orEmpty()
        Regex("([a-zA-Z0-9_\\.]+)/").find(line)?.groupValues?.getOrNull(1).orEmpty()
    }

    suspend fun readChargingWattage(): String = withContext(Dispatchers.IO) {
        val result = Shell.cmd(
            "cat /sys/class/power_supply/battery/current_now; echo '---'; cat /sys/class/power_supply/battery/voltage_now"
        ).exec()
        val lines = result.out
        if (lines.size >= 3) {
            val currentUa = lines[0].trim().toLongOrNull() ?: 0L
            val voltageUv = lines[2].trim().toLongOrNull() ?: 0L
            val watts = kotlin.math.abs((currentUa / 1_000_000.0) * (voltageUv / 1_000_000.0))
            if (watts > 0.5) String.format("%.1fW", watts) else ""
        } else ""
    }
}
