package com.example.data.checks

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import com.example.domain.CheckRunner
import com.example.domain.model.CheckResult
import com.example.domain.model.CheckStatus
import com.example.domain.model.FixAction
import com.example.domain.model.FlaggedApp
import com.example.domain.model.RiskLevel
import kotlinx.coroutines.CancellationException

class OverlayAppsCheck : CheckRunner {
    override suspend fun run(context: Context): CheckResult = try {
        val pm = context.packageManager
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
        val packages = getInstalledPackagesWithPermissions(pm)

        val grantedApps = mutableListOf<FlaggedApp>()
        val declaredApps = mutableListOf<FlaggedApp>()

        for (pkgInfo in packages) {
            val appInfo = pkgInfo.applicationInfo ?: continue
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            if (isSystem) continue

            val requested = pkgInfo.requestedPermissions ?: continue
            val permIndex = requested.indexOf(Manifest.permission.SYSTEM_ALERT_WINDOW)
            if (permIndex < 0) continue

            val appName = runCatching { pm.getApplicationLabel(appInfo).toString() }
                .getOrDefault(pkgInfo.packageName)

            val permFlagGranted = pkgInfo.requestedPermissionsFlags
                ?.getOrNull(permIndex)
                ?.let { (it and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0 }
                ?: false

            val appOpState = checkOverlayAppOp(appOps, appInfo.uid, pkgInfo.packageName)
            when (appOpState) {
                AppOpState.ALLOWED -> grantedApps.add(
                    FlaggedApp(
                        appName = appName,
                        packageName = pkgInfo.packageName,
                        detail = "Overlay permission granted",
                        fixLabel = "Fix",
                        fixSettingsAction = Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        fixUsesPackageUri = true,
                        manualSettingsPath = MANUAL_PATH,
                        allowUninstall = true
                    )
                )
                AppOpState.DENIED -> Unit
                AppOpState.UNREADABLE -> {
                    val targetList = if (permFlagGranted) grantedApps else declaredApps
                    targetList.add(
                        FlaggedApp(
                            appName = appName,
                            packageName = pkgInfo.packageName,
                            detail = if (permFlagGranted) "Overlay permission granted" else "Declares overlay permission (verify in Settings)",
                            fixLabel = "Fix",
                            fixSettingsAction = Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            fixUsesPackageUri = true,
                            manualSettingsPath = MANUAL_PATH,
                            allowUninstall = true
                        )
                    )
                }
            }
        }

        val sortedGranted = grantedApps.sortedBy { it.appName.lowercase() }
        val sortedDeclared = declaredApps.sortedBy { it.appName.lowercase() }

        when {
            sortedGranted.isNotEmpty() -> {
                CheckResult(
                    id = CHECK_ID,
                    title = CHECK_TITLE,
                    description = "Found ${sortedGranted.size} non-system app(s) allowed to draw over other apps. Banking apps guard against overlay permissions because floating windows can show fake login screens or hijack taps (tapjacking).",
                    status = CheckStatus.WARNING,
                    riskLevel = RiskLevel.MEDIUM,
                    fixAction = FixAction.OpenSettings(
                        label = "Fix",
                        settingsAction = Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        manualPath = MANUAL_PATH
                    ),
                    fixInstructions = "1. Tap Fix on an app below (or open Display over other apps).\n2. Switch OFF 'Allow display over other apps' for floating bubbles, screen dimmers, or apps you don't actively need.\n3. Return here to re-check, then reopen your banking app.",
                    flaggedApps = sortedGranted
                )
            }
            sortedDeclared.isNotEmpty() -> {
                CheckResult(
                    id = CHECK_ID,
                    title = CHECK_TITLE,
                    description = "Found ${sortedDeclared.size} non-system app(s) declaring overlay permission (Android restricted reading their live toggle state). Verify in Settings that none are actively drawing floating windows while banking.",
                    status = CheckStatus.WARNING,
                    riskLevel = RiskLevel.LOW,
                    fixAction = FixAction.OpenSettings(
                        label = "Fix",
                        settingsAction = Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        manualPath = MANUAL_PATH
                    ),
                    fixInstructions = "1. Open Display over other apps.\n2. Check the listed apps and turn OFF overlay access for any you don't need.\n3. Return here to re-check.",
                    flaggedApps = sortedDeclared
                )
            }
            else -> {
                CheckResult(
                    id = CHECK_ID,
                    title = CHECK_TITLE,
                    description = "No non-system apps holding or declaring 'Display over other apps' (SYSTEM_ALERT_WINDOW) were detected.",
                    status = CheckStatus.PASS,
                    riskLevel = RiskLevel.LOW,
                    fixAction = null,
                    fixInstructions = "No action needed."
                )
            }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (e: Exception) {
        CheckResult(
            id = CHECK_ID,
            title = CHECK_TITLE,
            description = "Could not scan overlay permissions: ${e.message ?: e::class.java.simpleName}.",
            status = CheckStatus.UNKNOWN,
            riskLevel = RiskLevel.MEDIUM,
            fixAction = FixAction.OpenSettings(
                label = "Fix",
                settingsAction = Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                manualPath = MANUAL_PATH
            ),
            fixInstructions = "1. Open Settings → Apps → Special app access → Display over other apps.\n2. Review and disable unnecessary overlay permissions."
        )
    }

    private enum class AppOpState { ALLOWED, DENIED, UNREADABLE }

    private fun checkOverlayAppOp(
        appOps: AppOpsManager?,
        uid: Int,
        packageName: String
    ): AppOpState {
        if (appOps == null) return AppOpState.UNREADABLE
        return try {
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW,
                    uid,
                    packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW,
                    uid,
                    packageName
                )
            }
            when (mode) {
                AppOpsManager.MODE_ALLOWED -> AppOpState.ALLOWED
                AppOpsManager.MODE_IGNORED, AppOpsManager.MODE_ERRORED -> AppOpState.DENIED
                else -> AppOpState.UNREADABLE
            }
        } catch (_: SecurityException) {
            AppOpState.UNREADABLE
        } catch (_: Exception) {
            AppOpState.UNREADABLE
        }
    }

    private fun getInstalledPackagesWithPermissions(pm: PackageManager): List<PackageInfo> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
        }

    private companion object {
        const val CHECK_ID = "overlay_apps"
        const val CHECK_TITLE = "Overlay Apps (Draw Over Screen)"
        const val MANUAL_PATH = "Settings → Apps → Special app access → Display over other apps"
    }
}
