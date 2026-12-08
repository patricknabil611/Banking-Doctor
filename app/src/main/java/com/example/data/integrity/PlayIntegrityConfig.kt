package com.example.data.integrity

/**
 * Default configuration constants for the Google Play Integrity API check.
 * Values saved in the in-app Play Integrity Settings screen override these defaults.
 */
object PlayIntegrityConfig {
    // TODO: set Google Cloud project number (numeric ID from Google Cloud Console / Play Console, e.g. 123456789012L)
    const val DEFAULT_CLOUD_PROJECT_NUMBER: Long = 0L

    // TODO: set your backend endpoint URL that calls playintegrity.googleapis.com/v1/{packageName}:decodeIntegrityToken
    // Your endpoint should accept POST JSON {"integrity_token": "...", "package_name": "...", "request_hash": "..."}
    // and return Google's tokenPayloadExternal JSON (either top-level or wrapped in {"tokenPayloadExternal": {...}}).
    const val DEFAULT_VERDICT_DECODER_URL: String = ""
}
