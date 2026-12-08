package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "banking_doctor_prefs"
)

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val selectedBankPackage: String? = null,
    val disabledCheckIds: Set<String> = emptySet()
)

class AppPreferences(context: Context) {
    private val appContext = context.applicationContext

    val settingsFlow: Flow<AppSettings> = appContext.appPreferencesDataStore.data.map { prefs ->
        val themeName = prefs[KEY_THEME_MODE]
        val theme = ThemeMode.entries.firstOrNull { it.name == themeName } ?: ThemeMode.SYSTEM
        AppSettings(
            themeMode = theme,
            selectedBankPackage = prefs[KEY_SELECTED_BANK_PACKAGE]?.takeIf { it.isNotBlank() },
            disabledCheckIds = prefs[KEY_DISABLED_CHECK_IDS].orEmpty()
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        appContext.appPreferencesDataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.name
        }
    }

    suspend fun setSelectedBankPackage(packageName: String?) {
        appContext.appPreferencesDataStore.edit { prefs ->
            if (packageName.isNullOrBlank()) {
                prefs.remove(KEY_SELECTED_BANK_PACKAGE)
            } else {
                prefs[KEY_SELECTED_BANK_PACKAGE] = packageName
            }
        }
    }

    suspend fun setCheckEnabled(checkId: String, enabled: Boolean) {
        appContext.appPreferencesDataStore.edit { prefs ->
            val current = prefs[KEY_DISABLED_CHECK_IDS].orEmpty().toMutableSet()
            if (enabled) {
                current.remove(checkId)
            } else {
                current.add(checkId)
            }
            prefs[KEY_DISABLED_CHECK_IDS] = current
        }
    }

    suspend fun enableAllChecks() {
        appContext.appPreferencesDataStore.edit { prefs ->
            prefs.remove(KEY_DISABLED_CHECK_IDS)
        }
    }

    private companion object {
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_SELECTED_BANK_PACKAGE = stringPreferencesKey("selected_bank_package")
        val KEY_DISABLED_CHECK_IDS = stringSetPreferencesKey("disabled_check_ids")
    }
}
