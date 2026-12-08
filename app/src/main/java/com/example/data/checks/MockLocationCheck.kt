package com.example.data.checks

import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import com.example.domain.CheckRunner
import com.example.domain.model.CheckResult
import com.example.domain.model.CheckStatus
import com.example.domain.model.FixAction
import com.example.domain.model.RiskLevel
import kotlinx.coroutines.CancellationException

class MockLocationCheck : CheckRunner {
    override suspend fun run(context: Context): CheckResult = try {
        val resolver = context.contentResolver
        val findings = mutableListOf<String>()

        val legacyMockRaw = runCatching {
            @Suppress("DEPRECATION")
            Settings.Secure.getString(resolver, Settings.Secure.ALLOW_MOCK_LOCATION)
        }.getOrNull()
        if (legacyMockRaw == "1") {
            findings.add("Legacy allow_mock_location is enabled")
        }

        val mockLocationAppSetting = runCatching {
            Settings.Secure.getString(resolver, "mock_location_app")
        }.getOrNull()?.takeIf { it.isNotBlank() }
        if (mockLocationAppSetting != null) {
            findings.add("Selected mock location app: $mockLocationAppSetting")
        }

        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
        val pm = context.packageManager
        val installedPackages = getInstalledPackagesWithPermissions(pm)
        val allowedMockApps = mutableListOf<String>()

        for (pkgInfo in installedPackages) {
            val requested = pkgInfo.requestedPermissions ?: continue
            if ("android.permission.ACCESS_MOCK_LOCATION" !in requested) continue
            val appInfo = pkgInfo.applicationInfo ?: continue
            val appName = runCatching { pm.getApplicationLabel(appInfo).toString() }
                .getOrDefault(pkgInfo.packageName)

            if (appOps != null) {
                runCatching {
                    val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        appOps.unsafeCheckOpNoThrow(
                            AppOpsManager.OPSTR_MOCK_LOCATION,
                            appInfo.uid,
                            pkgInfo.packageName
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        appOps.checkOpNoThrow(
                            AppOpsManager.OPSTR_MOCK_LOCATION,
                            appInfo.uid,
                            pkgInfo.packageName
                        )
                    }
                    if (mode == AppOpsManager.MODE_ALLOWED) {
                        allowedMockApps.add("$appName (${pkgInfo.packageName})")
                    }
                }
            }
        }

        if (allowedMockApps.isNotEmpty()) {
            findings.add("Active mock location app(s): ${allowedMockApps.joinToString(", ")}")
        }

        if (findings.isNotEmpty()) {
            CheckResult(
                id = CHECK_ID,
                title = CHECK_TITLE,
                description = "Mock location spoofing is active (${findings.joinToString("; ")}). Banking apps verify real device location to prevent fraudulent transactions and regional bypasses.",
                status = CheckStatus.FAIL,
                riskLevel = RiskLevel.MEDIUM,
                fixAction = FixAction.OpenSettings(
                    label = "Fix",
                    settingsAction = Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,
                    manualPath = MANUAL_PATH
                ),
                fixInstructions = "1. Open Developer options.\n2. Scroll down to 'Select mock location app' and tap it.\n3. Choose 'Nothing' (or 'None'), then return here to re-check."
            )
        } else {
            CheckResult(
                id = CHECK_ID,
                title = CHECK_TITLE,
                description = "No active mock location setting or selected mock location app was detected.",
                status = CheckStatus.PASS,
                riskLevel = RiskLevel.LOW,
                fixAction = null,
                fixInstructions = "No action needed. Keep 'Select mock location app' set to Nothing."
            )
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (e: Exception) {
        CheckResult(
            id = CHECK_ID,
            title = CHECK_TITLE,
            description = "Could not inspect mock location state: ${e.message ?: e::class.java.simpleName}.",
            status = CheckStatus.UNKNOWN,
            riskLevel = RiskLevel.MEDIUM,
            fixAction = FixAction.OpenSettings(
                label = "Fix",
                settingsAction = Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,
                manualPath = MANUAL_PATH
            ),
            fixInstructions = "1. Open Settings → System → Developer options.\n2. Confirm 'Select mock location app' is set to Nothing."
        )
    }

    private fun getInstalledPackagesWithPermissions(pm: PackageManager) =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
        }

    private companion object {
        const val CHECK_ID = "mock_location"
        const val CHECK_TITLE = "Mock Location"
        const val MANUAL_PATH = "Settings → System → Developer options → Select mock location app"
    }
}
