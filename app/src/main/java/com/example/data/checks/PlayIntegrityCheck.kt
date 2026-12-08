package com.example.data.checks

import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.Settings
import android.util.Base64
import com.example.data.integrity.HttpPlayIntegrityVerdictDecoder
import com.example.data.integrity.PlayIntegrityDecodeOutcome
import com.example.data.integrity.PlayIntegrityPreferences
import com.example.data.integrity.PlayIntegrityVerdict
import com.example.data.integrity.PlayIntegrityVerdictDecoder
import com.example.domain.CheckRunner
import com.example.domain.model.CheckResult
import com.example.domain.model.CheckStatus
import com.example.domain.model.FixAction
import com.example.domain.model.RiskLevel
import com.example.domain.model.SubCheckItem
import com.google.android.gms.tasks.Task
import com.google.android.play.core.integrity.IntegrityManagerFactory
import com.google.android.play.core.integrity.StandardIntegrityException
import com.google.android.play.core.integrity.StandardIntegrityManager
import com.google.android.play.core.integrity.StandardIntegrityManager.PrepareIntegrityTokenRequest
import com.google.android.play.core.integrity.StandardIntegrityManager.StandardIntegrityTokenRequest
import com.google.android.play.core.integrity.model.StandardIntegrityErrorCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import java.security.SecureRandom
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class PlayIntegrityCheck(
    private val decoder: PlayIntegrityVerdictDecoder = HttpPlayIntegrityVerdictDecoder()
) : CheckRunner {

    override suspend fun run(context: Context): CheckResult = try {
        val preferences = PlayIntegrityPreferences(context)
        val settings = preferences.getSettings()
        val projectNumber = settings.effectiveProjectNumber

        if (projectNumber == null) {
            notConfiguredResult()
        } else if (!isPlayServicesInstalled(context.packageManager)) {
            unknownResult(
                reason = "Google Play Services (com.google.android.gms) is missing on this device. Play Integrity requires Google Play Services to verify device trustworthiness.",
                fixAction = FixAction.OpenSettings(
                    label = "Fix",
                    settingsAction = Settings.ACTION_DEVICE_INFO_SETTINGS,
                    manualPath = "Settings → Apps → Google Play services"
                ),
                instructions = "1. Banking apps rely on certified Google Play Services.\n2. Devices without Google Play Services (e.g., de-Googled ROMs) cannot pass Play Integrity checks."
            )
        } else if (!hasInternetConnection(context)) {
            unknownResult(
                reason = "No active internet connection detected. Google Play Integrity requires network access to request and verify an attestation token.",
                fixAction = FixAction.OpenSettings(
                    label = "Fix",
                    settingsAction = Settings.ACTION_WIRELESS_SETTINGS,
                    manualPath = "Settings → Network & internet"
                ),
                instructions = "1. Connect to Wi-Fi or mobile data.\n2. Return to Banking Doctor to re-check Play Integrity."
            )
        } else {
            executeStandardIntegrityCheck(
                context = context,
                cloudProjectNumber = projectNumber,
                decoderEndpointUrl = settings.effectiveDecoderUrl
            )
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (e: StandardIntegrityException) {
        mapIntegrityException(e)
    } catch (e: Exception) {
        unknownResult(
            reason = "Play Integrity check could not complete: ${e.message ?: e::class.java.simpleName}.",
            fixAction = FixAction.OpenPlayIntegritySettings(label = "Configure"),
            instructions = "1. Confirm your device has internet access and updated Google Play Services.\n2. Verify your Google Cloud project number in Play Integrity Settings."
        )
    }

    private suspend fun executeStandardIntegrityCheck(
        context: Context,
        cloudProjectNumber: Long,
        decoderEndpointUrl: String
    ): CheckResult {
        val standardManager: StandardIntegrityManager =
            IntegrityManagerFactory.createStandard(context.applicationContext)

        val tokenProvider = standardManager
            .prepareIntegrityToken(
                PrepareIntegrityTokenRequest.builder()
                    .setCloudProjectNumber(cloudProjectNumber)
                    .build()
            )
            .awaitResult()

        val randomNonce = generateRandomNonceHash()
        val tokenResponse = tokenProvider
            .request(
                StandardIntegrityTokenRequest.builder()
                    .setRequestHash(randomNonce)
                    .build()
            )
            .awaitResult()

        val encryptedToken = tokenResponse.token()

        return when (
            val outcome = decoder.decode(
                token = encryptedToken,
                packageName = context.packageName,
                requestHash = randomNonce,
                decoderEndpointUrl = decoderEndpointUrl
            )
        ) {
            is PlayIntegrityDecodeOutcome.Decoded -> buildResultFromVerdict(outcome.verdict)

            is PlayIntegrityDecodeOutcome.TokenObtainedNeedsServerDecode -> {
                CheckResult(
                    id = CHECK_ID,
                    title = CHECK_TITLE,
                    description = "Play Integrity token received from Google Play (${outcome.tokenLength} chars, Cloud project $cloudProjectNumber), but Play Integrity tokens are encrypted by Google and must be decoded by a server. Configure your verdict decoder server URL to display Basic, Device, and Strong integrity verdicts.",
                    status = CheckStatus.UNKNOWN,
                    riskLevel = RiskLevel.MEDIUM,
                    fixAction = FixAction.OpenPlayIntegritySettings(label = "Configure"),
                    fixInstructions = "1. Tap Fix to open Play Integrity Settings.\n2. Deploy a lightweight backend endpoint that calls Google's playintegrity.googleapis.com/v1/{pkg}:decodeIntegrityToken using a service account from Cloud project $cloudProjectNumber.\n3. Paste your decoder server URL and return here to see live Basic, Device, and Strong verdicts.",
                    subResults = listOf(
                        SubCheckItem("Basic integrity", "Needs server decode", CheckStatus.UNKNOWN),
                        SubCheckItem("Device integrity", "Needs server decode", CheckStatus.UNKNOWN),
                        SubCheckItem("Strong integrity", "Needs server decode", CheckStatus.UNKNOWN)
                    )
                )
            }

            is PlayIntegrityDecodeOutcome.DecodeError -> {
                unknownResult(
                    reason = "Received Play Integrity token from Google Play, but server decoding failed: ${outcome.reason}",
                    fixAction = FixAction.OpenPlayIntegritySettings(label = "Configure"),
                    instructions = "1. Open Play Integrity Settings and verify your verdict decoder server URL.\n2. Confirm your server can reach playintegrity.googleapis.com and returns Google's tokenPayloadExternal JSON."
                )
            }
        }
    }

    private fun notConfiguredResult(): CheckResult = CheckResult(
        id = CHECK_ID,
        title = CHECK_TITLE,
        description = "Play Integrity not configured. Add your Google Cloud project number in Play Integrity Settings (or set DEFAULT_CLOUD_PROJECT_NUMBER in code) to test Basic, Device, and Strong integrity verdicts.",
        status = CheckStatus.UNKNOWN,
        riskLevel = RiskLevel.MEDIUM,
        fixAction = FixAction.OpenPlayIntegritySettings(label = "Configure"),
        fixInstructions = "1. Open Google Cloud Console and enable the 'Google Play Integrity API' on a Google Cloud project.\n2. Copy the numeric Project Number (not Project ID) from Project Settings, and link that project in Google Play Console → App integrity.\n3. Tap Fix below to paste your Cloud project number (and optional backend decoder URL), then re-scan.",
        subResults = listOf(
            SubCheckItem("Basic integrity", "Not configured", CheckStatus.UNKNOWN),
            SubCheckItem("Device integrity", "Not configured", CheckStatus.UNKNOWN),
            SubCheckItem("Strong integrity", "Not configured", CheckStatus.UNKNOWN)
        )
    )

    private fun mapIntegrityException(e: StandardIntegrityException): CheckResult {
        val code = e.errorCode
        val detail = when (code) {
            StandardIntegrityErrorCode.NETWORK_ERROR ->
                "No network connection or Google servers could not be reached (NETWORK_ERROR)."
            StandardIntegrityErrorCode.PLAY_STORE_NOT_FOUND ->
                "Google Play Store is not installed or disabled on this device (PLAY_STORE_NOT_FOUND)."
            StandardIntegrityErrorCode.PLAY_STORE_VERSION_OUTDATED ->
                "Google Play Store is outdated and must be updated before Play Integrity can run (PLAY_STORE_VERSION_OUTDATED)."
            StandardIntegrityErrorCode.PLAY_SERVICES_NOT_FOUND ->
                "Google Play Services is missing or disabled (PLAY_SERVICES_NOT_FOUND)."
            StandardIntegrityErrorCode.PLAY_SERVICES_VERSION_OUTDATED ->
                "Google Play Services is outdated (PLAY_SERVICES_VERSION_OUTDATED)."
            StandardIntegrityErrorCode.CLOUD_PROJECT_NUMBER_IS_INVALID ->
                "The configured Google Cloud project number is invalid or not linked to Play Integrity API (CLOUD_PROJECT_NUMBER_IS_INVALID)."
            StandardIntegrityErrorCode.API_NOT_AVAILABLE ->
                "Play Integrity API is not available on this device or Play Store version (API_NOT_AVAILABLE)."
            StandardIntegrityErrorCode.APP_NOT_INSTALLED ->
                "App installation is not recognized by Google Play Store (APP_NOT_INSTALLED)."
            StandardIntegrityErrorCode.GOOGLE_SERVER_UNAVAILABLE ->
                "Google Play Integrity servers are temporarily unavailable (GOOGLE_SERVER_UNAVAILABLE)."
            StandardIntegrityErrorCode.TOO_MANY_REQUESTS ->
                "Too many Play Integrity requests in a short period (TOO_MANY_REQUESTS). Try again shortly."
            StandardIntegrityErrorCode.CLIENT_TRANSIENT_ERROR ->
                "Temporary Play Integrity client error (CLIENT_TRANSIENT_ERROR). Try re-scanning."
            else ->
                "Play Integrity returned error code $code (${e.message ?: "unknown error"})."
        }

        val action = when (code) {
            StandardIntegrityErrorCode.CLOUD_PROJECT_NUMBER_IS_INVALID ->
                FixAction.OpenPlayIntegritySettings(label = "Configure")
            StandardIntegrityErrorCode.NETWORK_ERROR ->
                FixAction.OpenSettings(
                    label = "Fix",
                    settingsAction = Settings.ACTION_WIRELESS_SETTINGS,
                    manualPath = "Settings → Network & internet"
                )
            else ->
                FixAction.OpenSettings(
                    label = "Fix",
                    settingsAction = Settings.ACTION_DEVICE_INFO_SETTINGS,
                    manualPath = "Settings → Apps → Google Play Store / Google Play services"
                )
        }

        return unknownResult(
            reason = detail,
            fixAction = action,
            instructions = "1. Ensure Google Play Store and Google Play Services are installed and updated.\n2. Verify your internet connection and Google Cloud project number in Play Integrity Settings.\n3. Re-scan once resolved."
        )
    }

    private fun unknownResult(
        reason: String,
        fixAction: FixAction?,
        instructions: String
    ): CheckResult = CheckResult(
        id = CHECK_ID,
        title = CHECK_TITLE,
        description = reason,
        status = CheckStatus.UNKNOWN,
        riskLevel = RiskLevel.MEDIUM,
        fixAction = fixAction,
        fixInstructions = instructions
    )

    private fun generateRandomNonceHash(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun isPlayServicesInstalled(pm: PackageManager): Boolean =
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo("com.google.android.gms", PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo("com.google.android.gms", 0)
            }
            true
        } catch (_: Exception) {
            false
        }

    private fun hasInternetConnection(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val activeNetwork = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { value ->
            if (cont.isActive) cont.resume(value)
        }
        addOnFailureListener { exception ->
            if (cont.isActive) cont.resumeWithException(exception)
        }
        addOnCanceledListener {
            cont.cancel()
        }
    }

    companion object {
        const val CHECK_ID = "play_integrity"
        const val CHECK_TITLE = "Google Play Integrity"

        /**
         * Maps a decoded PlayIntegrityVerdict to a plain-language CheckResult with
         * separate Basic, Device, and Strong integrity verdicts (plus App Recognition & Licensing).
         */
        fun buildResultFromVerdict(verdict: PlayIntegrityVerdict): CheckResult {
            val subResults = buildList {
                add(
                    SubCheckItem(
                        label = "Basic integrity",
                        value = if (verdict.meetsBasicIntegrity) "Passed" else "Failed",
                        status = if (verdict.meetsBasicIntegrity) CheckStatus.PASS else CheckStatus.FAIL
                    )
                )
                add(
                    SubCheckItem(
                        label = "Device integrity",
                        value = if (verdict.meetsDeviceIntegrity) "Passed" else "Failed",
                        status = if (verdict.meetsDeviceIntegrity) CheckStatus.PASS else CheckStatus.FAIL
                    )
                )
                add(
                    SubCheckItem(
                        label = "Strong integrity",
                        value = if (verdict.meetsStrongIntegrity) "Passed" else "Failed",
                        status = if (verdict.meetsStrongIntegrity) CheckStatus.PASS else CheckStatus.WARNING
                    )
                )

                verdict.appRecognitionVerdict?.let { appRec ->
                    val status = when (appRec) {
                        "PLAY_RECOGNIZED" -> CheckStatus.PASS
                        "UNRECOGNIZED_VERSION" -> CheckStatus.WARNING
                        else -> CheckStatus.UNKNOWN
                    }
                    add(
                        SubCheckItem(
                            label = "App recognition",
                            value = formatVerdictEnum(appRec),
                            status = status
                        )
                    )
                }

                verdict.appLicensingVerdict?.let { licensing ->
                    val status = when (licensing) {
                        "LICENSED" -> CheckStatus.PASS
                        "UNLICENSED" -> CheckStatus.WARNING
                        else -> CheckStatus.UNKNOWN
                    }
                    add(
                        SubCheckItem(
                            label = "App licensing",
                            value = formatVerdictEnum(licensing),
                            status = status
                        )
                    )
                }
            }

            return when {
                !verdict.meetsDeviceIntegrity -> CheckResult(
                    id = CHECK_ID,
                    title = CHECK_TITLE,
                    description = "The system itself is flagged (root, unlocked bootloader, custom ROM, or modified OS). Settings changes alone won't fix this. Banking apps check Device integrity to verify the phone runs certified, untampered Android firmware.",
                    status = CheckStatus.FAIL,
                    riskLevel = RiskLevel.HIGH,
                    fixAction = null,
                    fixInstructions = "1. Remove any root access (Magisk, KernelSU, SuperSU) and restore stock boot images.\n2. Flash your manufacturer's official stock firmware and re-lock the bootloader.\n3. Verify 'Device is certified' inside Google Play Store → Settings → About.",
                    subResults = subResults,
                    noQuickFixReason = "The system itself is flagged (root, unlocked bootloader, custom ROM, or modified OS). Settings changes alone won't fix this.",
                    failedDeviceIntegrity = true
                )

                !verdict.meetsStrongIntegrity -> CheckResult(
                    id = CHECK_ID,
                    title = CHECK_TITLE,
                    description = "Passes Device integrity, but fails Strong integrity. Often just a missing recent security patch or a hardware-backed attestation issue. Most banking apps work with Device integrity, though the strictest banks may require Strong integrity.",
                    status = CheckStatus.WARNING,
                    riskLevel = RiskLevel.MEDIUM,
                    fixAction = FixAction.OpenSettings(
                        label = "Fix",
                        settingsAction = Settings.ACTION_DEVICE_INFO_SETTINGS,
                        manualPath = "Settings → System → System update / Google Play system update"
                    ),
                    fixInstructions = "1. Install the latest Android security update in Settings → System → System update.\n2. Install any pending Google Play system update in Settings → Security & privacy → Updates.\n3. Restart your phone and re-scan.",
                    subResults = subResults,
                    failedDeviceIntegrity = false
                )

                else -> CheckResult(
                    id = CHECK_ID,
                    title = CHECK_TITLE,
                    description = "Your device meets Basic, Device, and Strong Play Integrity checks with hardware-backed attestation. Banking apps will recognize this phone as genuine and untampered.",
                    status = CheckStatus.PASS,
                    riskLevel = RiskLevel.LOW,
                    fixAction = null,
                    fixInstructions = "No action needed. Keep your system and Google Play updates current.",
                    subResults = subResults,
                    failedDeviceIntegrity = false
                )
            }
        }

        private fun formatVerdictEnum(raw: String): String =
            raw.lowercase()
                .split('_')
                .joinToString(" ") { part ->
                    part.replaceFirstChar { it.uppercase() }
                }
    }
}
