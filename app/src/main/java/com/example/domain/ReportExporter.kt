package com.example.domain

import android.os.Build
import com.example.BuildConfig
import com.example.domain.model.BankProfile
import com.example.domain.model.ScanReport
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Exports a clean, human-readable text diagnostic report without any sensitive personal data,
 * device identifiers, IP addresses, accounts, or full installed package inventories.
 */
object ReportExporter {

    fun formatSanitizedText(
        report: ScanReport,
        bankProfile: BankProfile? = null
    ): String {
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            .format(Date(report.timestamp))

        return buildString {
            appendLine("Banking Doctor Diagnostic Report")
            appendLine("================================")
            appendLine("App Version: ${BuildConfig.VERSION_NAME}")
            appendLine("Scanned: $dateStr")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Security Patch: ${Build.VERSION.SECURITY_PATCH.ifBlank { "Unavailable" }}")
            appendLine()
            appendLine("Summary")
            appendLine("-------")
            appendLine("Overall Status: ${report.overallStatus.name}")
            appendLine(
                "Counts: ${report.failCount} Fail | ${report.warningCount} Warning | " +
                    "${report.passCount} Pass | ${report.unknownCount} Unknown"
            )
            report.mostLikelyCause?.let { cause ->
                val causeLabel = if (cause.failedDeviceIntegrity) {
                    "Play Integrity: Device integrity failed"
                } else {
                    cause.title
                }
                appendLine("Most Likely Cause: $causeLabel (${cause.riskLevel.name} risk)")
            }

            if (bankProfile != null) {
                appendLine()
                appendLine("Selected Banking App")
                appendLine("--------------------")
                appendLine("App: ${bankProfile.appName} (v${bankProfile.versionName})")
                appendLine("Google Play Install: ${if (bankProfile.installedFromGooglePlay) "Yes" else "No"}")
                appendLine("Last Updated: ${bankProfile.daysSinceLastUpdate} day(s) ago")
            }

            appendLine()
            appendLine("Check Results (${report.results.size})")
            appendLine("-----------------")
            for (result in report.results) {
                appendLine("[${result.status.name}] ${result.title} (${result.riskLevel.name} risk)")
                if (result.subResults.isNotEmpty()) {
                    result.subResults.forEach { sub ->
                        appendLine("   - ${sub.label}: ${sub.value}")
                    }
                }
                if (result.flaggedApps.isNotEmpty()) {
                    appendLine("   - Flagged apps count: ${result.flaggedApps.size} (app list redacted for privacy)")
                }
            }
            appendLine()
            appendLine("Generated locally on-device by Banking Doctor. No personal identifiers included.")
        }
    }
}
