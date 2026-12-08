package com.example.data.checks

import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaRouter
import android.provider.Settings
import android.view.Display
import com.example.domain.CheckRunner
import com.example.domain.model.CheckResult
import com.example.domain.model.CheckStatus
import com.example.domain.model.FixAction
import com.example.domain.model.RiskLevel
import kotlinx.coroutines.CancellationException

class ScreenRecordingCheck : CheckRunner {
    override suspend fun run(context: Context): CheckResult = try {
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            ?: return CheckResult(
                id = CHECK_ID,
                title = CHECK_TITLE,
                description = "DisplayManager service is unavailable on this device.",
                status = CheckStatus.UNKNOWN,
                riskLevel = RiskLevel.LOW,
                fixAction = FixAction.OpenSettings(
                    label = "Fix",
                    settingsAction = Settings.ACTION_CAST_SETTINGS,
                    manualPath = MANUAL_PATH
                ),
                fixInstructions = "1. Swipe down your notification shade.\n2. Stop any active Screen Record or Cast session."
            )

        val allDisplays = displayManager.displays.orEmpty()
        val suspiciousDisplays = mutableListOf<String>()

        for (display in allDisplays) {
            if (display.displayId == Display.DEFAULT_DISPLAY) continue
            if (display.state == Display.STATE_OFF) continue

            val flags = buildList {
                if ((display.flags and Display.FLAG_PRESENTATION) != 0) add("PRESENTATION")
                if ((display.flags and Display.FLAG_PRIVATE) != 0) add("PRIVATE")
                if ((display.flags and Display.FLAG_SECURE) != 0) add("SECURE")
                if ((display.flags and Display.FLAG_SUPPORTS_PROTECTED_BUFFERS) != 0) add("PROTECTED")
            }
            val flagText = if (flags.isEmpty()) "VIRTUAL/EXTERNAL" else flags.joinToString(",")
            val displayName = display.name?.takeIf { it.isNotBlank() } ?: "Unnamed Display"
            suspiciousDisplays.add("Display #${display.displayId}: \"$displayName\" [$flagText]")
        }

        val activeCastRoute = runCatching {
            val router = context.getSystemService(Context.MEDIA_ROUTER_SERVICE) as? MediaRouter
            val route = router?.getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_VIDEO)
            val defaultRoute = router?.defaultRoute
            if (route != null && route != defaultRoute) {
                route.name?.toString()?.takeIf { it.isNotBlank() } ?: "Active Cast / Wireless Display"
            } else {
                null
            }
        }.getOrNull()

        val signals = buildList {
            addAll(suspiciousDisplays)
            if (activeCastRoute != null) {
                add("Active live-video Cast route: \"$activeCastRoute\"")
            }
        }

        if (signals.isNotEmpty()) {
            CheckResult(
                id = CHECK_ID,
                title = CHECK_TITLE,
                description = "Likely active screen recording, MediaProjection virtual display, or screen mirroring session detected (${signals.joinToString("; ")}). Banking apps blank out screens or block access when screen capture is active to protect PINs and OTP codes.",
                status = CheckStatus.WARNING,
                riskLevel = RiskLevel.MEDIUM,
                fixAction = FixAction.OpenSettings(
                    label = "Fix",
                    settingsAction = Settings.ACTION_CAST_SETTINGS,
                    manualPath = MANUAL_PATH
                ),
                fixInstructions = "1. Swipe down from the top of your screen and stop any active Screen Record, Cast, Smart View, or screen-sharing notification.\n2. Open Cast settings and disconnect any wireless or external display.\n3. Return here to confirm it clears, then open your banking app."
            )
        } else {
            CheckResult(
                id = CHECK_ID,
                title = CHECK_TITLE,
                description = "Active displays: ${allDisplays.size} (default display only). No virtual MediaProjection recording displays or active Cast mirroring sessions detected.",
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
            description = "Could not inspect display or screen-mirroring state: ${e.message ?: e::class.java.simpleName}.",
            status = CheckStatus.UNKNOWN,
            riskLevel = RiskLevel.LOW,
            fixAction = FixAction.OpenSettings(
                label = "Fix",
                settingsAction = Settings.ACTION_CAST_SETTINGS,
                manualPath = MANUAL_PATH
            ),
            fixInstructions = "1. Open Quick Settings or Settings → Connected devices → Cast.\n2. Verify no screen recording or casting session is active."
        )
    }

    private companion object {
        const val CHECK_ID = "screen_recording"
        const val CHECK_TITLE = "Screen Recording & Mirroring"
        const val MANUAL_PATH = "Settings → Connected devices → Connection preferences → Cast"
    }
}
