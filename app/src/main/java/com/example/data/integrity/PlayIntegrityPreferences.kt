package com.example.data.integrity

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.playIntegrityDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "play_integrity_settings"
)

data class PlayIntegritySettings(
    val cloudProjectNumberRaw: String = "",
    val decoderEndpointUrl: String = ""
) {
    val effectiveProjectNumber: Long?
        get() {
            val saved = cloudProjectNumberRaw.trim().toLongOrNull()
            if (saved != null && saved > 0L) return saved
            return PlayIntegrityConfig.DEFAULT_CLOUD_PROJECT_NUMBER.takeIf { it > 0L }
        }

    val effectiveDecoderUrl: String
        get() = decoderEndpointUrl.trim()
            .ifBlank { PlayIntegrityConfig.DEFAULT_VERDICT_DECODER_URL.trim() }

    val isConfigured: Boolean
        get() = effectiveProjectNumber != null
}

class PlayIntegrityPreferences(private val context: Context) {

    private val appContext = context.applicationContext

    val settingsFlow: Flow<PlayIntegritySettings> = appContext.playIntegrityDataStore.data.map { prefs ->
        PlayIntegritySettings(
            cloudProjectNumberRaw = prefs[KEY_CLOUD_PROJECT_NUMBER].orEmpty(),
            decoderEndpointUrl = prefs[KEY_DECODER_ENDPOINT_URL].orEmpty()
        )
    }

    suspend fun getSettings(): PlayIntegritySettings = settingsFlow.first()

    suspend fun saveSettings(
        cloudProjectNumber: String,
        decoderEndpointUrl: String
    ) {
        val sanitizedNumber = cloudProjectNumber.filter { it.isDigit() }
        val sanitizedUrl = decoderEndpointUrl.trim()
        appContext.playIntegrityDataStore.edit { prefs ->
            prefs[KEY_CLOUD_PROJECT_NUMBER] = sanitizedNumber
            prefs[KEY_DECODER_ENDPOINT_URL] = sanitizedUrl
        }
    }

    suspend fun clearSettings() {
        appContext.playIntegrityDataStore.edit { prefs ->
            prefs.remove(KEY_CLOUD_PROJECT_NUMBER)
            prefs.remove(KEY_DECODER_ENDPOINT_URL)
        }
    }

    private companion object {
        val KEY_CLOUD_PROJECT_NUMBER = stringPreferencesKey("cloud_project_number")
        val KEY_DECODER_ENDPOINT_URL = stringPreferencesKey("decoder_endpoint_url")
    }
}
