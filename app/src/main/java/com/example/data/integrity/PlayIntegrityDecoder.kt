package com.example.data.integrity

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class PlayIntegrityVerdict(
    val meetsBasicIntegrity: Boolean,
    val meetsDeviceIntegrity: Boolean,
    val meetsStrongIntegrity: Boolean,
    val appRecognitionVerdict: String? = null,
    val appLicensingVerdict: String? = null
)

sealed interface PlayIntegrityDecodeOutcome {
    data class Decoded(val verdict: PlayIntegrityVerdict) : PlayIntegrityDecodeOutcome

    /**
     * A real encrypted integrity token was obtained from Google Play,
     * but no backend decoder URL is configured to decrypt it via Google's server API.
     */
    data class TokenObtainedNeedsServerDecode(val tokenLength: Int) : PlayIntegrityDecodeOutcome

    data class DecodeError(val reason: String) : PlayIntegrityDecodeOutcome
}

interface PlayIntegrityVerdictDecoder {
    suspend fun decode(
        token: String,
        packageName: String,
        requestHash: String,
        decoderEndpointUrl: String
    ): PlayIntegrityDecodeOutcome
}

class HttpPlayIntegrityVerdictDecoder : PlayIntegrityVerdictDecoder {

    override suspend fun decode(
        token: String,
        packageName: String,
        requestHash: String,
        decoderEndpointUrl: String
    ): PlayIntegrityDecodeOutcome = withContext(Dispatchers.IO) {
        if (decoderEndpointUrl.isBlank()) {
            return@withContext PlayIntegrityDecodeOutcome.TokenObtainedNeedsServerDecode(
                tokenLength = token.length
            )
        }

        val parsedUrl = runCatching { URL(decoderEndpointUrl) }.getOrNull()
            ?: return@withContext PlayIntegrityDecodeOutcome.DecodeError(
                "Invalid decoder server URL: \"$decoderEndpointUrl\"."
            )

        if (parsedUrl.protocol != "https" && parsedUrl.protocol != "http") {
            return@withContext PlayIntegrityDecodeOutcome.DecodeError(
                "Decoder server URL must start with https:// or http://."
            )
        }

        var connection: HttpURLConnection? = null
        try {
            connection = (parsedUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 10_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "application/json")
            }

            val bodyJson = JSONObject().apply {
                put("integrity_token", token)
                put("package_name", packageName)
                put("request_hash", requestHash)
            }.toString()

            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(bodyJson)
                writer.flush()
            }

            val statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val responseText = stream?.bufferedReader(Charsets.UTF_8)
                ?.use(BufferedReader::readText)
                .orEmpty()

            if (statusCode !in 200..299) {
                return@withContext PlayIntegrityDecodeOutcome.DecodeError(
                    "Decoder server returned HTTP $statusCode${if (responseText.isNotBlank()) ": ${responseText.take(140)}" else "."}"
                )
            }

            val verdict = parseVerdictJson(responseText)
                ?: return@withContext PlayIntegrityDecodeOutcome.DecodeError(
                    "Decoder server response did not contain a valid Play Integrity payload."
                )

            PlayIntegrityDecodeOutcome.Decoded(verdict)
        } catch (e: Exception) {
            PlayIntegrityDecodeOutcome.DecodeError(
                "Could not reach decoder server: ${e.message ?: e::class.java.simpleName}."
            )
        } finally {
            connection?.disconnect()
        }
    }

    companion object {
        /**
         * Parses a Play Integrity verdict payload JSON.
         * Supports both Google's wrapped `{"tokenPayloadExternal": {...}}` response and
         * an unwrapped `tokenPayloadExternal` JSON object.
         */
        fun parseVerdictJson(rawJson: String): PlayIntegrityVerdict? {
            if (rawJson.isBlank()) return null
            return runCatching {
                val root = JSONObject(rawJson)
                val payload = root.optJSONObject("tokenPayloadExternal") ?: root

                val deviceIntegrity = payload.optJSONObject("deviceIntegrity")
                val recognitionArray = deviceIntegrity?.optJSONArray("deviceRecognitionVerdict")
                val deviceVerdicts = buildSet {
                    if (recognitionArray != null) {
                        for (i in 0 until recognitionArray.length()) {
                            val label = recognitionArray.optString(i)
                            if (label.isNotBlank()) add(label)
                        }
                    }
                }

                val appIntegrity = payload.optJSONObject("appIntegrity")
                val appRecognition = appIntegrity?.optString("appRecognitionVerdict")
                    ?.takeIf { it.isNotBlank() }

                val accountDetails = payload.optJSONObject("accountDetails")
                val appLicensing = accountDetails?.optString("appLicensingVerdict")
                    ?.takeIf { it.isNotBlank() }

                // Require at least one recognized section so arbitrary JSON isn't treated as a valid verdict
                if (deviceIntegrity == null && appIntegrity == null && accountDetails == null) {
                    return null
                }

                PlayIntegrityVerdict(
                    meetsBasicIntegrity = "MEETS_BASIC_INTEGRITY" in deviceVerdicts,
                    meetsDeviceIntegrity = "MEETS_DEVICE_INTEGRITY" in deviceVerdicts,
                    meetsStrongIntegrity = "MEETS_STRONG_INTEGRITY" in deviceVerdicts,
                    appRecognitionVerdict = appRecognition,
                    appLicensingVerdict = appLicensing
                )
            }.getOrNull()
        }
    }
}
