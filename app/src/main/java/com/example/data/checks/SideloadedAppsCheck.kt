package com.example.data.checks

import android.content.Context
import android.content.pm.ApplicationInfo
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

class SideloadedAppsCheck : CheckRunner {
    override suspend fun run(context: Context): CheckResult = try {
        val pm = context.packageManager
        val installedApps = getInstalledApplications(pm)

        val flaggedApps = mutableListOf<FlaggedApp>()
        var totalUserApps = 0

        for (appInfo in installedApps) {
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            if (isSystem) continue

            totalUserApps++
            val pkg = appInfo.packageName
            val installer = getInstallerPackage(pm, pkg)

            if (installer == null || installer !in TRUSTED_STORES) {
                val appName = runCatching { pm.getApplicationLabel(appInfo).toString() }
                    .getOrDefault(pkg)
                val isSelf = pkg == context.packageName
                val sourceLabel = installer ?: "unknown / ADB"
                flaggedApps.add(
                    FlaggedApp(
                        appName = if (isSelf) "$appName (this app)" else appName,
                        packageName = pkg,
                        detail = "Installed via: $sourceLabel",
                        fixLabel = "Fix",
                        fixSettingsAction = Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        fixUsesPackageUri = true,
                        manualSettingsPath = MANUAL_PATH,
                        allowUninstall = !isSelf
                    )
                )
            }
        }

        val sortedApps = flaggedApps.sortedBy { it.appName.lowercase() }

        if (sortedApps.isNotEmpty()) {
            val primaryApp = sortedApps.first()
            CheckResult(
                id = CHECK_ID,
                title = CHECK_TITLE,
                description = "Found ${sortedApps.size} of $totalUserApps user-installed app(s) installed outside Google Play or your manufacturer's app store. Some banking apps flag sideloaded APKs because they bypass Play Protect distribution checks.",
                status = CheckStatus.WARNING,
                riskLevel = RiskLevel.MEDIUM,
                fixAction = if (sortedApps.size == 1) {
                    FixAction.OpenSettings(
                        label = "Fix",
                        settingsAction = Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        manualPath = MANUAL_PATH,
                        packageName = primaryApp.packageName
                    )
                } else {
                    FixAction.OpenSettings(
                        label = "Fix",
                        settingsAction = Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS,
                        manualPath = MANUAL_PATH
                    )
                },
                fixInstructions = "1. Review each sideloaded app listed below.\n2. Tap 'Uninstall' for any APK you don't trust, or tap 'Fix' to inspect its App Info and permissions.\n3. Reinstall important apps directly from Google Play Store and ensure Play Protect is enabled.",
                flaggedApps = sortedApps
            )
        } else {
            CheckResult(
                id = CHECK_ID,
                title = CHECK_TITLE,
                description = "Scanned $totalUserApps user-installed app(s). All were installed from Google Play or a trusted OEM app store.",
                status = CheckStatus.PASS,
                riskLevel = RiskLevel.LOW,
                fixAction = null,
                fixInstructions = "No action needed. Continue installing apps from Google Play or your manufacturer's official store."
            )
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (e: Exception) {
        CheckResult(
            id = CHECK_ID,
            title = CHECK_TITLE,
            description = "Could not inspect app install sources: ${e.message ?: e::class.java.simpleName}.",
            status = CheckStatus.UNKNOWN,
            riskLevel = RiskLevel.MEDIUM,
            fixAction = FixAction.OpenSettings(
                label = "Fix",
                settingsAction = Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS,
                manualPath = MANUAL_PATH
            ),
            fixInstructions = "1. Open Settings → Apps → See all apps.\n2. Review recently installed apps and remove any untrusted APKs."
        )
    }

    private fun getInstalledApplications(pm: PackageManager): List<ApplicationInfo> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledApplications(0)
        }

    private fun getInstallerPackage(pm: PackageManager, packageName: String): String? =
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val source = pm.getInstallSourceInfo(packageName)
                source.installingPackageName ?: source.initiatingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(packageName)
            }
        }.getOrNull()

    private companion object {
        const val CHECK_ID = "sideloaded_apps"
        const val CHECK_TITLE = "Sideloaded Apps"
        const val MANUAL_PATH = "Settings → Apps → See all apps"

        val TRUSTED_STORES = setOf(
            "com.android.vending",
            "com.sec.android.app.samsungapps",
            "com.xiaomi.mipicks",
            "com.xiaomi.discover",
            "com.huawei.appmarket",
            "com.hihonor.appmarket",
            "com.heytap.market",
            "com.oppo.market",
            "com.bbk.appstore",
            "com.vivo.appstore",
            "com.amazon.venezia",
            "com.oneplus.backuprestore"
        )
    }
}
