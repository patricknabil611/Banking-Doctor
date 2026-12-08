package com.example.domain.model

sealed interface FixAction {
    val label: String

    data class OpenSettings(
        override val label: String,
        val settingsAction: String,
        val manualPath: String,
        val packageName: String? = null
    ) : FixAction

    data class OpenPlayIntegritySettings(
        override val label: String
    ) : FixAction
}
