package com.example.data.checks

import android.content.Context
import android.os.Build
import android.provider.Settings
import com.example.domain.CheckRunner
import com.example.domain.model.CheckResult
import com.example.domain.model.CheckStatus
import com.example.domain.model.FixAction
import com.example.domain.model.RiskLevel
import kotlinx.coroutines.CancellationException

class UsbDebuggingCheck : CheckRunner {
    override suspend fun run(context: Context): CheckResult = try {
        val resolver = context.contentResolver
        val adbEnabled = Settings.Global.getInt(resolver, Settings.Global.ADB_ENABLED, 0) == 1

        val wirelessResult: Pair<Boolean?, String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val raw = Settings.Global.getInt(resolver, "adb_wifi_enabled", -1)
                when (raw) {
                    1 -> true to "ON"
                    0 -> false to "OFF"
                    else -> null to "unavailable"
                }
            } catch (e: Exception) {
                null to "unreadable"
            }
        } else {
            null to "not supported on this Android version"
        }

        val wirelessEnabled = wirelessResult.first == true
        val rawSummary = "USB debugging: ${if (adbEnabled) "ON" else "OFF"} · Wireless debugging: ${wirelessResult.second}."

        if (adbEnabled || wirelessEnabled) {
            CheckResult(
                id = CHECK_ID,
                title = CHECK_TITLE,
                description = "$rawSummary Banking apps strongly block active ADB debugging because a connected computer or wireless host could read app memory, capture screens, or tamper with transactions.",
                status = CheckStatus.FAIL,
                riskLevel = RiskLevel.HIGH,
                fixAction = FixAction.OpenSettings(
                    label = "Fix",
                    settingsAction = Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,
                    manualPath = MANUAL_PATH
                ),
                fixInstructions = "1. Open Developer options.\n2. Under Debugging, switch OFF both 'USB debugging' and 'Wireless debugging'.\n3. Tap 'Revoke USB debugging authorizations' if shown, then return here to re-check."
            )
        } else {
            CheckResult(
                id = CHECK_ID,
                title = CHECK_TITLE,
                description = "$rawSummary Neither USB debugging nor wireless debugging is active.",
                status = CheckStatus.PASS,
                riskLevel = RiskLevel.LOW,
                fixAction = null,
                fixInstructions = "No action needed. Keep USB and wireless debugging switched off."
            )
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (e: Exception) {
        CheckResult(
            id = CHECK_ID,
            title = CHECK_TITLE,
            description = "Could not inspect ADB debugging settings: ${e.message ?: e::class.java.simpleName}.",
            status = CheckStatus.UNKNOWN,
            riskLevel = RiskLevel.MEDIUM,
            fixAction = FixAction.OpenSettings(
                label = "Fix",
                settingsAction = Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,
                manualPath = MANUAL_PATH
            ),
            fixInstructions = "1. Open Settings → System → Developer options.\n2. Confirm USB debugging and Wireless debugging are switched OFF."
        )
    }

    private companion object {
        const val CHECK_ID = "usb_debugging"
        const val CHECK_TITLE = "USB & Wireless Debugging"
        const val MANUAL_PATH = "Settings → System → Developer options → Debugging"
    }
}
