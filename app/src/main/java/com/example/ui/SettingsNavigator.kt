package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.example.domain.model.FixAction
import com.example.domain.model.FlaggedApp

sealed interface SettingsLaunchResult {
    data object LaunchedTarget : SettingsLaunchResult
    data class OpenedGeneralFallback(val manualPath: String) : SettingsLaunchResult
    data class Failed(val manualPath: String) : SettingsLaunchResult
}

object SettingsNavigator {

    fun launchFixAction(context: Context, action: FixAction.OpenSettings): SettingsLaunchResult {
        return launchSettingsIntent(
            context = context,
            settingsAction = action.settingsAction,
            packageName = action.packageName,
            manualPath = action.manualPath
        )
    }

    fun launchFlaggedAppFix(context: Context, app: FlaggedApp): SettingsLaunchResult {
        val action = app.fixSettingsAction ?: Settings.ACTION_APPLICATION_DETAILS_SETTINGS
        val pkg = if (app.fixUsesPackageUri) app.packageName else null
        return launchSettingsIntent(
            context = context,
            settingsAction = action,
            packageName = pkg,
            manualPath = app.manualSettingsPath
        )
    }

    fun launchUninstall(context: Context, packageName: String): SettingsLaunchResult {
        val deleteIntent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (tryStartActivity(context, deleteIntent)) {
            return SettingsLaunchResult.LaunchedTarget
        }
        return launchSettingsIntent(
            context = context,
            settingsAction = Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            packageName = packageName,
            manualPath = "Settings → Apps → Select app → Uninstall"
        )
    }

    fun openPlayStorePage(context: Context, packageName: String): Boolean {
        val marketIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://details?id=$packageName")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (tryStartActivity(context, marketIntent)) return true

        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id=$packageName")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return tryStartActivity(context, webIntent)
    }

    fun launchApp(context: Context, packageName: String): Boolean {
        return try {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
                ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                ?: return false
            context.startActivity(launchIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun shareTextReport(context: Context, reportText: String, subject: String): Boolean {
        return try {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, reportText)
            }
            val chooser = Intent.createChooser(sendIntent, subject).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun launchSettingsIntent(
        context: Context,
        settingsAction: String,
        packageName: String?,
        manualPath: String
    ): SettingsLaunchResult {
        val primaryIntent = Intent(settingsAction).apply {
            if (!packageName.isNullOrBlank()) {
                data = Uri.fromParts("package", packageName, null)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (tryStartActivity(context, primaryIntent)) {
            return SettingsLaunchResult.LaunchedTarget
        }

        if (!packageName.isNullOrBlank()) {
            val genericActionIntent = Intent(settingsAction).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (tryStartActivity(context, genericActionIntent)) {
                return SettingsLaunchResult.LaunchedTarget
            }
        }

        val generalSettings = Intent(Settings.ACTION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (tryStartActivity(context, generalSettings)) {
            SettingsLaunchResult.OpenedGeneralFallback(manualPath)
        } else {
            SettingsLaunchResult.Failed(manualPath)
        }
    }

    private fun tryStartActivity(context: Context, intent: Intent): Boolean {
        return try {
            val resolvable = intent.resolveActivity(context.packageManager) != null
            if (!resolvable) return false
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
