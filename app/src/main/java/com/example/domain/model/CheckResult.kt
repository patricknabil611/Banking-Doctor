package com.example.domain.model

data class CheckResult(
    val id: String,
    val title: String,
    val description: String,
    val status: CheckStatus,
    val riskLevel: RiskLevel,
    val fixAction: FixAction? = null,
    val fixInstructions: String,
    val flaggedApps: List<FlaggedApp> = emptyList(),
    val subResults: List<SubCheckItem> = emptyList(),
    val noQuickFixReason: String? = null,
    val failedDeviceIntegrity: Boolean = false
)
