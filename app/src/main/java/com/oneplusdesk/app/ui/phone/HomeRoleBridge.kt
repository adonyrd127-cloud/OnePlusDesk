package com.oneplusdesk.app.ui.phone

import android.app.ActivityOptions
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.view.Display

data class HomeLauncherCandidate(
    val packageName: String,
    val activityName: String,
    val isSystemApp: Boolean
)

/**
 * Pure Nivel 1 helper implementing the official Android ROLE_HOME + CATEGORY_SECONDARY_HOME
 * bridge pattern used by desktop launchers like Taskbar and Smart Dock.
 *
 * When opted in by the user:
 * - HomeBridgeActivity registers for CATEGORY_HOME while remaining completely transparent on Display 0
 *   (immediately delegating to the real OnePlus/ColorOS system launcher).
 * - Because OnePlusDesk holds ROLE_HOME, Android's RootWindowContainer is permitted to auto-launch
 *   DesktopActivity (CATEGORY_SECONDARY_HOME) on external displays whenever the ROM supports it.
 */
object HomeRoleBridge {

    private val KNOWN_ONEPLUS_LAUNCHERS = listOf(
        "com.android.launcher",
        "com.oppo.launcher",
        "com.oneplus.launcher",
        "net.oneplus.launcher",
        "com.google.android.apps.nexuslauncher"
    )

    fun selectFallbackPhoneLauncher(
        candidates: List<HomeLauncherCandidate>,
        selfPackageName: String,
        preferredPackageName: String? = null
    ): HomeLauncherCandidate? {
        val usable = candidates.filter {
            it.packageName != selfPackageName &&
                it.packageName != "android" &&
                it.packageName.isNotBlank() &&
                it.activityName.isNotBlank()
        }
        if (usable.isEmpty()) return null

        if (!preferredPackageName.isNullOrBlank()) {
            usable.firstOrNull { it.packageName == preferredPackageName }?.let { return it }
        }
        for (knownPkg in KNOWN_ONEPLUS_LAUNCHERS) {
            usable.firstOrNull { it.packageName == knownPkg }?.let { return it }
        }
        usable.firstOrNull { it.isSystemApp }?.let { return it }
        return usable.first()
    }

    fun bridgeComponentName(context: Context): ComponentName =
        ComponentName(context.packageName, HomeBridgeActivity::class.java.name)

    fun isHomeBridgeEnabled(context: Context): Boolean {
        val state = context.packageManager.getComponentEnabledSetting(bridgeComponentName(context))
        return state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    }

    fun setHomeBridgeEnabled(context: Context, enabled: Boolean) {
        val targetState = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        context.packageManager.setComponentEnabledSetting(
            bridgeComponentName(context),
            targetState,
            PackageManager.DONT_KILL_APP
        )
    }

    fun isDefaultHomeRoleHeld(context: Context): Boolean {
        val roleManager = context.getSystemService(RoleManager::class.java)
        if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
            if (roleManager.isRoleHeld(RoleManager.ROLE_HOME)) {
                return true
            }
        }
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.resolveActivity(
                homeIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return resolved?.activityInfo?.packageName == context.packageName
    }

    fun queryOtherHomeLaunchers(context: Context): List<HomeLauncherCandidate> {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val matches = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.queryIntentActivities(
                homeIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.queryIntentActivities(homeIntent, PackageManager.MATCH_ALL)
        }
        return matches.mapNotNull { info ->
            val activityInfo = info.activityInfo ?: return@mapNotNull null
            val appFlags = activityInfo.applicationInfo?.flags ?: 0
            HomeLauncherCandidate(
                packageName = activityInfo.packageName,
                activityName = activityInfo.name,
                isSystemApp = (appFlags and ApplicationInfo.FLAG_SYSTEM) != 0
            )
        }
    }

    fun launchFallbackPhoneLauncher(context: Context): Boolean {
        val candidate = selectFallbackPhoneLauncher(
            candidates = queryOtherHomeLaunchers(context),
            selfPackageName = context.packageName
        ) ?: return false

        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            component = ComponentName(candidate.packageName, candidate.activityName)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
            )
        }
        return try {
            val options = ActivityOptions.makeBasic().apply {
                launchDisplayId = Display.DEFAULT_DISPLAY
            }
            context.startActivity(intent, options.toBundle())
            true
        } catch (_: Exception) {
            try {
                context.startActivity(intent)
                true
            } catch (_: Exception) {
                false
            }
        }
    }
}
