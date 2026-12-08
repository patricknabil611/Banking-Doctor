package com.example.data.checks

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
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class SystemUpdateCheck : CheckRunner {
    override suspend fun run(context: Context): CheckResult = try {
        val pm = context.packageManager
        val securityPatchRaw = Build.VERSION.SECURITY_PATCH.orEmpty()
        val patchDate = runCatching { LocalDate.parse(securityPatchRaw) }.getOrNull()
        val today = LocalDate.now()
        val cutoffDate = today.minusMonths(12)

        val patchAgeMonths = patchDate?.let { ChronoUnit.MONTHS.between(it, today) }
        val isPatchOutdated = patchDate != null && patchDate.isBefore(cutoffDate)

        val playServicesVersion = getPackageVersion(pm, "com.google.android.gms")
        val playStoreVersion = getPackageVersion(pm, "com.android.vending")

        val issues = mutableListOf<String>()
        if (patchDate == null) {
            issues.add("Security patch date could not be parsed")
        } else if (isPatchOutdated) {
            issues.add("Security patch $securityPatchRaw is $patchAgeMonths months old (>12 months)")
        }
        if (playServicesVersion == null) {
            issues.add("Google Play Services is not installed")
        }
        if (playStoreVersion == null) {
            issues.add("Google Play Store is not installed")
        }

        val summaryLines = buildString {
            append("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ")
            append("Security patch: ${securityPatchRaw.ifBlank { "Unavailable" }}")
            if (patchAgeMonths != null) {
                append(" ($patchAgeMonths mo ago)")
            }
            append("\nGoogle Play Services: ${playServicesVersion ?: "Not installed"}")
            append("\nGoogle Play Store: ${playStoreVersion ?: "Not installed"}")
        }

        if (issues.isNotEmpty()) {
            CheckResult(
                id = CHECK_ID,
                title = CHECK_TITLE,
                description = "$summaryLines\n\nFlagged: ${issues.joinToString("; ")}. Banking apps rely on recent OS security patches and up-to-date Google Play Services for Play Integrity verification.",
                status = CheckStatus.WARNING,
                riskLevel = RiskLevel.MEDIUM,
                fixAction = FixAction.OpenSettings(
                    label = "Fix",
                    settingsAction = Settings.ACTION_DEVICE_INFO_SETTINGS,
                    manualPath = MANUAL_PATH
                ),
                fixInstructions = "1. Open Settings → System → System update (or Software update) and install pending Android updates.\n2. Open Settings → Security & privacy → Updates → Google Play system update.\n3. Open Google Play Store → Settings → About to update Play Store and Play Services."
            )
        } else {
            CheckResult(
                id = CHECK_ID,
                title = CHECK_TITLE,
                description = "$summaryLines\n\nAndroid security patch is within the last 12 months and Google Play components are present.",
                status = CheckStatus.PASS,
                riskLevel = RiskLevel.LOW,
                fixAction = null,
                fixInstructions = "No action needed. Keep automatic OS and Google Play system updates enabled."
            )
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (e: Exception) {
        CheckResult(
            id = CHECK_ID,
            title = CHECK_TITLE,
            description = "Could not inspect system update and Google Play versions: ${e.message ?: e::class.java.simpleName}.",
            status = CheckStatus.UNKNOWN,
            riskLevel = RiskLevel.LOW,
            fixAction = FixAction.OpenSettings(
                label = "Fix",
                settingsAction = Settings.ACTION_DEVICE_INFO_SETTINGS,
                manualPath = MANUAL_PATH
            ),
            fixInstructions = "1. Open Settings → About phone → Android version.\n2. Verify your Android security update date and install available updates."
        )
    }

    private fun getPackageVersion(pm: PackageManager, packageName: String): String? {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
            val name = info.versionName ?: "unknown"
            "$name ($code)"
        } catch (_: PackageManager.NameNotFoundException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private companion object {
        const val CHECK_ID = "system_update"
        const val CHECK_TITLE = "System & Play Services Updates"
        const val MANUAL_PATH = "Settings → About phone → Android version / System update"
    }
}
