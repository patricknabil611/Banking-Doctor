package com.example.ui

import com.example.domain.model.ScanReport

sealed interface ScanUiState {
    data object Idle : ScanUiState
    data class Scanning(val checkCount: Int) : ScanUiState
    data class Done(val report: ScanReport) : ScanUiState
    data class Error(val message: String) : ScanUiState
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}
