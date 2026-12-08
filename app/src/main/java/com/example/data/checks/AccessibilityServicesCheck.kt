package com.example.data.checks

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import com.example.domain.CheckRunner
import com.example.domain.model.CheckResult
import com.example.domain.model.CheckStatus
import com.example.domain.model.FixAction
import com.example.domain.model.FlaggedApp
import com.example.domain.model.RiskLevel
import kotlinx.coroutines.CancellationException

class AccessibilityServicesCheck : CheckRunner {
    override suspend fun run(context: Context): CheckResult = try {
        val pm = context.packageManager
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager

        data class ServiceEntry(
            val appName: String,
            val packageName: String,
            val isTrusted: Boolean,
            val highPrivilege: Boolean
        )

        val discovered = linkedMapOf<String, ServiceEntry>()

        val enabledInfos = am?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .orEmpty()
        for (info in enabledInfos) {
            val serviceInfo = info.resolveInfo?.serviceInfo ?: continue
            val pkg = serviceInfo.packageName ?: continue
            val appInfo = serviceInfo.applicationInfo
            val appName = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg)
            val trusted = isTrustedPackage(pkg, appInfo)
            val highPriv = (info.capabilities and AccessibilityServiceInfo.CAPABILITY_CAN_RETRIEVE_WINDOW_CONTENT) != 0 ||
                (info.capabilities and AccessibilityServiceInfo.CAPABILITY_CAN_PERFORM_GESTURES) != 0

            val existing = discovered[pkg]
            discovered[pkg] = ServiceEntry(
                appName = appName,
                packageName = pkg,
                isTrusted = trusted,
                highPrivilege = highPriv || (existing?.highPrivilege == true)
            )
        }

        val secureSetting = runCatching {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )
        }.getOrNull().orEmpty()

        if (secureSetting.isNotBlank()) {
            secureSetting.split(':').forEach { flattened ->
                val component = ComponentName.unflattenFromString(flattened.trim()) ?: return@forEach
                val pkg = component.packageName
                if (pkg !in discovered) {
                    val appInfo = getApplicationInfoOrNull(pm, pkg)
                    val appName = if (appInfo != null) {
                        runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg)
                    } else {
                        pkg
                    }
                    discovered[pkg] = ServiceEntry(
                        appName = appName,
                        packageName = pkg,
                        isTrusted = isTrustedPackage(pkg, appInfo),
                        highPrivilege = false
                    )
                }
            }
        }

        val suspicious = discovered.values.filter { !it.isTrusted }
        val trusted = discovered.values.filter { it.isTrusted }

        if (suspicious.isNotEmpty()) {
            val anyHighPrivilege = suspicious.any { it.highPrivilege }
            val status = if (anyHighPrivilege) CheckStatus.FAIL else CheckStatus.WARNING
            val riskLevel = if (anyHighPrivilege) RiskLevel.HIGH else RiskLevel.MEDIUM

            val flaggedApps = suspicious.map { entry ->
                FlaggedApp(
                    appName = entry.appName,
                    packageName = entry.packageName,
                    detail = if (entry.highPrivilege) "Can read screen content / perform gestures" else "Third-party accessibility service",
                    fixLabel = "Fix",
                    fixSettingsAction = Settings.ACTION_ACCESSIBILITY_SETTINGS,
                    fixUsesPackageUri = false,
                    manualSettingsPath = MANUAL_PATH,
                    allowUninstall = true
                )
            }

            CheckResult(
                id = CHECK_ID,
                title = CHECK_TITLE,
                description = "Found ${suspicious.size} third-party accessibility service(s) enabled. Banking apps heavily restrict non-system accessibility services because they can read PINs or one-time codes on screen and tap buttons automatically.",
                status = status,
                riskLevel = riskLevel,
                fixAction = FixAction.OpenSettings(
                    label = "Fix",
                    settingsAction = Settings.ACTION_ACCESSIBILITY_SETTINGS,
                    manualPath = MANUAL_PATH
                ),
                fixInstructions = "1. Open Accessibility settings.\n2. Find the listed app(s) under 'Downloaded apps'.\n3. Turn OFF their accessibility service switch, then return here to confirm.",
                flaggedApps = flaggedApps
            )
        } else {
            val trustedSummary = if (trusted.isEmpty()) {
                "No accessibility services are currently enabled."
            } else {
                "Only trusted system/OEM accessibility service(s) are enabled (${trusted.joinToString(", ") { it.appName }})."
            }
            CheckResult(
                id = CHECK_ID,
                title = CHECK_TITLE,
                description = "$trustedSummary No suspicious third-party accessibility services detected.",
                status = CheckStatus.PASS,
                riskLevel = RiskLevel.LOW,
                fixAction = null,
                fixInstructions = "No action needed."
            )
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (e: Exception) {
        CheckResult(
            id = CHECK_ID,
            title = CHECK_TITLE,
            description = "Could not inspect enabled accessibility services: ${e.message ?: e::class.java.simpleName}.",
            status = CheckStatus.UNKNOWN,
            riskLevel = RiskLevel.MEDIUM,
            fixAction = FixAction.OpenSettings(
                label = "Fix",
                settingsAction = Settings.ACTION_ACCESSIBILITY_SETTINGS,
                manualPath = MANUAL_PATH
            ),
            fixInstructions = "1. Open Settings → Accessibility.\n2. Review 'Downloaded apps' and turn OFF any third-party services you do not need."
        )
    }

    private fun isTrustedPackage(packageName: String, appInfo: ApplicationInfo?): Boolean {
        val isSystemFlag = appInfo != null && (
            (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            )
        if (isSystemFlag) return true
        return TRUSTED_PREFIXES.any { prefix -> packageName.startsWith(prefix) }
    }

    private fun getApplicationInfoOrNull(pm: PackageManager, packageName: String): ApplicationInfo? =
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
        } catch (_: Exception) {
            null
        }

    private companion object {
        const val CHECK_ID = "accessibility_services"
        const val CHECK_TITLE = "Accessibility Services"
        const val MANUAL_PATH = "Settings → Accessibility → Downloaded apps"

        val TRUSTED_PREFIXES = listOf(
            "com.google.android.",
            "com.android.",
            "android",
            "com.samsung.",
            "com.sec.",
            "com.oneplus.",
            "com.oppo.",
            "com.coloros.",
            "com.oplus.",
            "com.vivo.",
            "com.xiaomi.",
            "com.miui.",
            "com.huawei.",
            "com.motorola.",
            "com.sonyericsson.",
            "com.sonymobile.",
            "com.lge.",
            "com.asus.",
            "com.nothing."
        )
    }
}
