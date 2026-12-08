package com.example.data.checks

import android.app.ActivityManager
import android.content.Context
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

class RemoteControlAppsCheck : CheckRunner {
    override suspend fun run(context: Context): CheckResult = try {
        val pm = context.packageManager
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager

        val runningProcesses = runCatching {
            activityManager?.runningAppProcesses
                ?.flatMap { proc ->
                    buildList {
                        add(proc.processName)
                        proc.pkgList?.let { addAll(it) }
                    }
                }
                ?.toSet()
                .orEmpty()
        }.getOrDefault(emptySet())

        val flaggedApps = mutableListOf<FlaggedApp>()
        for ((pkg, displayName) in KNOWN_REMOTE_CONTROL_PACKAGES) {
            val installed = isPackageInstalled(pm, pkg)
            val running = pkg in runningProcesses
            if (installed || running) {
                val resolvedName = getAppLabel(pm, pkg) ?: displayName
                val stateTag = when {
                    installed && running -> "Installed & currently running"
                    running -> "Running"
                    else -> "Installed"
                }
                flaggedApps.add(
                    FlaggedApp(
                        appName = resolvedName,
                        packageName = pkg,
                        detail = stateTag,
                        fixLabel = "Fix",
                        fixSettingsAction = Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        fixUsesPackageUri = true,
                        manualSettingsPath = MANUAL_PATH,
                        allowUninstall = true
                    )
                )
            }
        }

        if (flaggedApps.isNotEmpty()) {
            val primaryApp = flaggedApps.first()
            CheckResult(
                id = CHECK_ID,
                title = CHECK_TITLE,
                description = "Detected ${flaggedApps.size} remote-access or screen-sharing app(s). Banking apps aggressively block devices with remote control tools because scammers use them to view one-time passcodes and remotely authorize bank transfers.",
                status = CheckStatus.FAIL,
                riskLevel = RiskLevel.HIGH,
                fixAction = if (flaggedApps.size == 1) {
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
                fixInstructions = "1. Review each remote-access app listed below—especially if someone on a call asked you to install it.\n2. Tap 'Uninstall' (or open App Info via 'Fix' to force-stop and uninstall).\n3. Return here to confirm the check passes, then open your banking app.",
                flaggedApps = flaggedApps
            )
        } else {
            CheckResult(
                id = CHECK_ID,
                title = CHECK_TITLE,
                description = "Checked ${KNOWN_REMOTE_CONTROL_PACKAGES.size} known remote-access and screen-sharing apps (AnyDesk, TeamViewer, DeskIn, RustDesk, AirDroid, Chrome Remote Desktop, Vysor, etc.). None are installed or running.",
                status = CheckStatus.PASS,
                riskLevel = RiskLevel.LOW,
                fixAction = null,
                fixInstructions = "No action needed. Never install remote support apps at the request of an unsolicited caller."
            )
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (e: Exception) {
        CheckResult(
            id = CHECK_ID,
            title = CHECK_TITLE,
            description = "Could not check for remote control apps: ${e.message ?: e::class.java.simpleName}.",
            status = CheckStatus.UNKNOWN,
            riskLevel = RiskLevel.HIGH,
            fixAction = FixAction.OpenSettings(
                label = "Fix",
                settingsAction = Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS,
                manualPath = MANUAL_PATH
            ),
            fixInstructions = "1. Open Settings → Apps → See all apps.\n2. Uninstall AnyDesk, TeamViewer, RustDesk, AirDroid, DeskIn, or similar remote support tools."
        )
    }

    private fun isPackageInstalled(pm: PackageManager, packageName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    private fun getAppLabel(pm: PackageManager, packageName: String): String? =
        runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(info).toString()
        }.getOrNull()

    private companion object {
        const val CHECK_ID = "remote_control_apps"
        const val CHECK_TITLE = "Remote Control & Screen-Sharing Apps"
        const val MANUAL_PATH = "Settings → Apps → See all apps"

        val KNOWN_REMOTE_CONTROL_PACKAGES = linkedMapOf(
            "com.anydesk.anydeskandroid" to "AnyDesk",
            "com.anydesk.adcontrol.ad1" to "AnyDesk Control Plugin",
            "com.teamviewer.teamviewer.market.mobile" to "TeamViewer Remote Control",
            "com.teamviewer.quicksupport.market" to "TeamViewer QuickSupport",
            "com.teamviewer.host.market" to "TeamViewer Host",
            "com.deskin.android" to "DeskIn",
            "com.zuler.deskin" to "DeskIn Remote",
            "com.carriez.flutter_hbb" to "RustDesk",
            "com.sand.airdroid" to "AirDroid",
            "com.sand.airmirror" to "AirMirror",
            "com.sand.airdroidbizc" to "AirDroid Business",
            "com.sand.airdroidk" to "AirDroid Kids",
            "com.google.chromeremotedesktop" to "Chrome Remote Desktop",
            "com.koushikdutta.vysor" to "Vysor",
            "com.splashtop.remote.pad.v2" to "Splashtop Personal",
            "com.splashtop.sos" to "Splashtop SOS",
            "com.splashtop.streamer.csrs" to "Splashtop Streamer",
            "com.todesk.client" to "ToDesk",
            "com.zoho.assist" to "Zoho Assist",
            "com.zoho.assist.agent" to "Zoho Assist Customer",
            "com.logmein.rescue" to "LogMeIn Rescue",
            "com.logmein.ignitionpro.android" to "LogMeIn",
            "com.realvnc.viewer.android" to "RealVNC Viewer",
            "com.microsoft.rdc.androidx" to "Microsoft Remote Desktop",
            "com.microsoft.rdc.android" to "Microsoft Remote Desktop (Legacy)",
            "com.apowersoft.mirror" to "ApowerMirror",
            "com.awesun.control" to "AweSun Remote Desktop",
            "com.oray.sunlogin" to "Sunlogin Remote",
            "com.supremo.android" to "Supremo",
            "com.hopto.desk" to "HopToDesk",
            "com.hoptodesk.app" to "HopToDesk",
            "com.beyondtrust.bomgar.rep" to "BeyondTrust Remote Support",
            "com.bomgar.thinclient.android" to "BeyondTrust Support Client",
            "com.screenconnect.androidclient" to "ConnectWise ScreenConnect",
            "org.las2mile.scrcpy" to "scrcpy Android"
        )
    }
}
