package com.example.domain

import com.example.domain.model.BankProfile
import com.example.domain.model.CheckResult
import com.example.domain.model.CheckStatus
import com.example.domain.model.ScanReport

data class ChecklistStep(
    val order: Int,
    val title: String,
    val checkId: String? = null
)

object QuickFixChecklistGenerator {

    fun generate(
        report: ScanReport,
        bankProfile: BankProfile?
    ): List<ChecklistStep> {
        val rawSteps = mutableListOf<Pair<String, String?>>()

        val actionableChecks = report.results.filter {
            it.status == CheckStatus.FAIL || it.status == CheckStatus.WARNING
        }

        for (check in actionableChecks) {
            val stepText = toChecklistAction(check) ?: continue
            rawSteps.add(stepText to check.id)
        }

        if (bankProfile != null) {
            if (!bankProfile.installedFromGooglePlay) {
                rawSteps.add("Reinstall ${bankProfile.appName} directly from Google Play" to null)
            } else if (bankProfile.isLikelyOutdated) {
                rawSteps.add("Update ${bankProfile.appName} on Google Play" to null)
            }
        }

        if (actionableChecks.isNotEmpty()) {
            rawSteps.add("Tap Re-scan to verify fixes cleared" to null)
        }

        val bankLabel = bankProfile?.appName ?: "your banking app"
        rawSteps.add("Open $bankLabel" to null)

        return rawSteps.mapIndexed { index, (title, checkId) ->
            ChecklistStep(
                order = index + 1,
                title = title,
                checkId = checkId
            )
        }
    }

    private fun toChecklistAction(check: CheckResult): String? = when (check.id) {
        "play_integrity" -> if (check.failedDeviceIntegrity) {
            "Restore stock unmodified OS (Device integrity failed)"
        } else {
            "Install latest Android & Google Play system updates"
        }
        "developer_options" -> "Turn off Developer options"
        "usb_debugging" -> "Turn off USB & Wireless debugging"
        "mock_location" -> "Set Mock location app to Nothing"
        "root_access" -> "Remove root / restore official stock firmware"
        "remote_control_apps" -> {
            val names = check.flaggedApps.take(2).joinToString(", ") { it.appName }
            if (names.isNotBlank()) "Uninstall $names" else "Uninstall remote-access apps"
        }
        "accessibility_services" -> {
            val names = check.flaggedApps.take(2).joinToString(", ") { it.appName }
            if (names.isNotBlank()) {
                "Disable accessibility service $names"
            } else {
                "Disable third-party accessibility services"
            }
        }
        "overlay_apps" -> {
            val names = check.flaggedApps.take(2).joinToString(", ") { it.appName }
            if (names.isNotBlank()) {
                "Turn off screen overlay for $names"
            } else {
                "Turn off unnecessary 'Display over other apps' permissions"
            }
        }
        "vpn_active" -> "Disconnect active VPN (or bypass banking app)"
        "sideloaded_apps" -> {
            val count = check.flaggedApps.size
            if (count > 0) "Review $count sideloaded app(s) outside Play Store"
            else "Review sideloaded apps"
        }
        "system_update" -> "Install pending Android & Play Services updates"
        "screen_recording" -> "Stop active screen recording or casting"
        else -> "Resolve ${check.title}"
    }
}
