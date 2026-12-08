package com.example.domain.model

data class FlaggedApp(
    val appName: String,
    val packageName: String,
    val detail: String? = null,
    val fixLabel: String = "Fix",
    val fixSettingsAction: String? = null,
    val fixUsesPackageUri: Boolean = false,
    val manualSettingsPath: String = "Settings → Apps",
    val allowUninstall: Boolean = false
)
