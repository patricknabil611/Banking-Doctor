package com.example.data.checks

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.provider.Settings
import com.example.domain.CheckRunner
import com.example.domain.model.CheckResult
import com.example.domain.model.CheckStatus
import com.example.domain.model.FixAction
import com.example.domain.model.RiskLevel
import kotlinx.coroutines.CancellationException

class VpnCheck : CheckRunner {
    override suspend fun run(context: Context): CheckResult = try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return CheckResult(
                id = CHECK_ID,
                title = CHECK_TITLE,
                description = "ConnectivityManager service is unavailable on this device.",
                status = CheckStatus.UNKNOWN,
                riskLevel = RiskLevel.LOW,
                fixAction = FixAction.OpenSettings(
                    label = "Fix",
                    settingsAction = Settings.ACTION_VPN_SETTINGS,
                    manualPath = MANUAL_PATH
                ),
                fixInstructions = "1. Open Settings → Network & internet → VPN.\n2. Confirm no VPN is actively connected."
            )

        val activeNetwork = cm.activeNetwork
        val activeHasVpn = activeNetwork?.let { network ->
            cm.getNetworkCapabilities(network)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        } == true

        @Suppress("DEPRECATION")
        val anyNetworkHasVpn = cm.allNetworks.any { network ->
            cm.getNetworkCapabilities(network)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        }

        if (activeHasVpn || anyNetworkHasVpn) {
            CheckResult(
                id = CHECK_ID,
                title = CHECK_TITLE,
                description = "An active VPN tunnel (TRANSPORT_VPN) is currently running. Many banking apps block login or flag transfers over VPNs—including local ad-blocker VPNs—because they hide your real IP address and country.",
                status = CheckStatus.WARNING,
                riskLevel = RiskLevel.MEDIUM,
                fixAction = FixAction.OpenSettings(
                    label = "Fix",
                    settingsAction = Settings.ACTION_VPN_SETTINGS,
                    manualPath = MANUAL_PATH
                ),
                fixInstructions = "1. Open VPN settings (or your VPN / ad-blocker app).\n2. Disconnect the active VPN or add your banking app to its bypass / split-tunneling list.\n3. Return here to confirm it clears, then open your banking app."
            )
        } else {
            CheckResult(
                id = CHECK_ID,
                title = CHECK_TITLE,
                description = "No active VPN connection was detected on current device networks.",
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
            description = "Could not inspect VPN network state: ${e.message ?: e::class.java.simpleName}.",
            status = CheckStatus.UNKNOWN,
            riskLevel = RiskLevel.LOW,
            fixAction = FixAction.OpenSettings(
                label = "Fix",
                settingsAction = Settings.ACTION_VPN_SETTINGS,
                manualPath = MANUAL_PATH
            ),
            fixInstructions = "1. Open Settings → Network & internet → VPN.\n2. Disconnect any active VPN and retry your banking app."
        )
    }

    private companion object {
        const val CHECK_ID = "vpn_active"
        const val CHECK_TITLE = "Active VPN Connection"
        const val MANUAL_PATH = "Settings → Network & internet → VPN"
    }
}
