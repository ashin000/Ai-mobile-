package dev.aura.launcher

import android.app.Activity
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings

class HomeControl(private val activity: Activity) {
    fun isDefault(): Boolean {
        if (Build.VERSION.SDK_INT >= 29) {
            val roles = activity.getSystemService(RoleManager::class.java)
            if (roles?.isRoleAvailable(RoleManager.ROLE_HOME) == true)
                return roles.isRoleHeld(RoleManager.ROLE_HOME)
        }
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return activity.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName == activity.packageName
    }

    fun requestDefault(): String {
        if (isDefault()) return "AURA is already your home app."
        if (Build.VERSION.SDK_INT >= 29) {
            val roles = activity.getSystemService(RoleManager::class.java)
            if (roles?.isRoleAvailable(RoleManager.ROLE_HOME) == true &&
                openSafely { activity.startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_HOME), 42) })
                return "Choose Project AURA in the Android prompt."
        }
        return switchHome()
    }

    fun switchHome(): String {
        val actions = listOf(Settings.ACTION_HOME_SETTINGS, Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS, Settings.ACTION_SETTINGS)
        for (action in actions) {
            if (openSafely { activity.startActivity(Intent(action)) }) return manual
        }
        return "Android settings could not open. $manual"
    }

    fun reset(): String {
        val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + activity.packageName))
        if (openSafely { activity.startActivity(details) })
            return "In App info, use Open by default → Clear defaults if available. Otherwise use Switch Home Launcher."
        return switchHome()
    }

    private inline fun openSafely(open: () -> Unit): Boolean = try {
        open()
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    companion object {
        const val manual = "Open Android Settings → Apps → Default apps → Home app. Select your previous launcher, then press Home."
    }
}
