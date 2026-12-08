package com.example.data.checks

import android.content.Context
import android.provider.Settings
import com.example.domain.CheckRunner
import com.example.domain.model.CheckResult
import com.example.domain.model.CheckStatus
import com.example.domain.model.FixAction
import com.example.domain.model.RiskLevel
import kotlinx.coroutines.CancellationException

class DeveloperOptionsCheck : CheckRunner {
    override suspend fun run(context: Context): CheckResult = try {
        val devEnabled = Settings.Global.getInt(
            context.contentResolver,
            Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
            0
        ) == 1

        if (devEnabled) {
            CheckResult(
                id = CHECK_ID,
                title = CHECK_TITLE,
                description = "Developer options are currently enabled. Many banking apps refuse to open when Developer options are on because this menu unlocks debugging and spoofing tools that attackers can abuse.",
                status = CheckStatus.FAIL,
                riskLevel = RiskLevel.HIGH,
                fixAction = FixAction.OpenSettings(
                    label = "Fix",
                    settingsAction = Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,
                    manualPath = MANUAL_PATH
                ),
                fixInstructions = "1. Open Developer options.\n2. Switch 'Use developer options' OFF at the top of the screen.\n3. Return to Banking Doctor to confirm it passes, then reopen your banking app."
            )
        } else {
            CheckResult(
                id = CHECK_ID,
                title = CHECK_TITLE,
                description = "Developer options are switched off. Banking apps will not block access for this setting.",
                status = CheckStatus.PASS,
                riskLevel = RiskLevel.LOW,
                fixAction = null,
                fixInstructions = "No action needed. Keep Developer options turned off for everyday banking."
            )
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (e: Exception) {
        CheckResult(
            id = CHECK_ID,
            title = CHECK_TITLE,
            description = "Could not read Developer options state: ${e.message ?: e::class.java.simpleName}.",
            status = CheckStatus.UNKNOWN,
            riskLevel = RiskLevel.MEDIUM,
            fixAction = FixAction.OpenSettings(
                label = "Fix",
                settingsAction = Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,
                manualPath = MANUAL_PATH
            ),
            fixInstructions = "1. Open Settings → System → Developer options.\n2. Verify the top Developer options switch is turned OFF."
        )
    }

    private companion object {
        const val CHECK_ID = "developer_options"
        const val CHECK_TITLE = "Developer Options"
        const val MANUAL_PATH = "Settings → System → Developer options"
    }
}
