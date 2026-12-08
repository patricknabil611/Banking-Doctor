package com.example.domain.model

data class InstalledAppSummary(
    val appName: String,
    val packageName: String,
    val isLikelyBankingApp: Boolean = false
)

data class BankProfile(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val installerPackage: String?,
    val installedFromGooglePlay: Boolean,
    val lastUpdatedMillis: Long,
    val daysSinceLastUpdate: Long,
    val isLikelyOutdated: Boolean
)
