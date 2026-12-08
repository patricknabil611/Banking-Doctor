package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.bank.BankAppInspector
import com.example.data.checks.CheckDescriptor
import com.example.data.checks.CheckRegistry
import com.example.data.checks.PlayIntegrityCheck
import com.example.data.integrity.PlayIntegrityPreferences
import com.example.data.integrity.PlayIntegritySettings
import com.example.data.local.BankingDoctorDatabase
import com.example.data.local.ScanHistoryRepository
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.AppSettings
import com.example.domain.ScanEngine
import com.example.domain.model.BankProfile
import com.example.domain.model.InstalledAppSummary
import com.example.domain.model.SavedScanReport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ScanViewModel(
    private val appContext: Context,
    private val scanEngine: ScanEngine,
    private val historyRepository: ScanHistoryRepository,
    private val appPreferences: AppPreferences,
    private val playIntegrityPreferences: PlayIntegrityPreferences,
    val checkDescriptors: List<CheckDescriptor>
) : ViewModel() {

    private val _scanState = MutableStateFlow<ScanUiState>(ScanUiState.Idle)
    val scanState: StateFlow<ScanUiState> = _scanState.asStateFlow()

    val scanHistory: StateFlow<List<SavedScanReport>> = historyRepository.allReportsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val appSettings: StateFlow<AppSettings> = appPreferences.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AppSettings()
        )

    val playIntegritySettings: StateFlow<PlayIntegritySettings> =
        playIntegrityPreferences.settingsFlow
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = PlayIntegritySettings()
            )

    private val _bankProfile = MutableStateFlow<BankProfile?>(null)
    val bankProfile: StateFlow<BankProfile?> = _bankProfile.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppSummary>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppSummary>> = _installedApps.asStateFlow()

    private val _isLoadingApps = MutableStateFlow(false)
    val isLoadingApps: StateFlow<Boolean> = _isLoadingApps.asStateFlow()

    private val _recheckingCheckIds = MutableStateFlow<Set<String>>(emptySet())
    val recheckingCheckIds: StateFlow<Set<String>> = _recheckingCheckIds.asStateFlow()

    private val _manualFallbackPath = MutableStateFlow<String?>(null)
    val manualFallbackPath: StateFlow<String?> = _manualFallbackPath.asStateFlow()

    private var pendingRecheckId: String? = null
    private var activeSavedReportId: Long? = null

    init {
        viewModelScope.launch {
            appPreferences.settingsFlow.collectLatest { settings ->
                val pkg = settings.selectedBankPackage
                _bankProfile.value = if (pkg != null) {
                    BankAppInspector.inspectBankApp(appContext, pkg)
                } else {
                    null
                }
            }
        }
    }

    fun runScan() {
        if (_scanState.value is ScanUiState.Scanning) return

        val disabledIds = appSettings.value.disabledCheckIds
        val enabledCount = scanEngine.enabledCheckCount(disabledIds)
        if (enabledCount == 0) {
            _scanState.value = ScanUiState.Error(
                "All diagnostic checks are turned off in Settings. Enable at least one check to run a scan."
            )
            return
        }

        pendingRecheckId = null
        _manualFallbackPath.value = null
        _scanState.value = ScanUiState.Scanning(checkCount = enabledCount)

        viewModelScope.launch {
            try {
                // Refresh bank profile too in case user updated their banking app
                appSettings.value.selectedBankPackage?.let { pkg ->
                    _bankProfile.value = BankAppInspector.inspectBankApp(appContext, pkg)
                }

                val report = scanEngine.runScan(
                    context = appContext,
                    disabledCheckIds = disabledIds
                )
                activeSavedReportId = historyRepository.saveReport(report)
                _scanState.value = ScanUiState.Done(report = report)
            } catch (e: Exception) {
                _scanState.value = ScanUiState.Error(
                    "Scan could not complete: ${e.message ?: "unexpected error"}."
                )
            }
        }
    }

    fun loadInstalledAppsForPicker() {
        if (_isLoadingApps.value) return
        _isLoadingApps.value = true
        viewModelScope.launch {
            try {
                _installedApps.value = BankAppInspector.getLaunchableApps(appContext)
            } finally {
                _isLoadingApps.value = false
            }
        }
    }

    fun selectBankApp(packageName: String?) {
        viewModelScope.launch {
            appPreferences.setSelectedBankPackage(packageName)
        }
    }

    fun refreshBankProfile() {
        val pkg = appSettings.value.selectedBankPackage ?: return
        viewModelScope.launch {
            _bankProfile.value = BankAppInspector.inspectBankApp(appContext, pkg)
        }
    }

    fun markPendingRecheck(checkId: String) {
        pendingRecheckId = checkId
    }

    fun showManualFallbackPath(manualPath: String) {
        _manualFallbackPath.value = manualPath
    }

    fun dismissManualFallbackPath() {
        _manualFallbackPath.value = null
    }

    fun runPendingRecheckIfNeeded() {
        val checkId = pendingRecheckId ?: return
        if (_scanState.value !is ScanUiState.Done) return

        pendingRecheckId = null
        if (checkId in _recheckingCheckIds.value) return

        _recheckingCheckIds.update { it + checkId }

        viewModelScope.launch {
            try {
                val updatedResult = scanEngine.runSingleCheck(appContext, checkId) ?: return@launch
                val latestState = _scanState.value as? ScanUiState.Done ?: return@launch
                val updatedResults = latestState.report.results.map { existing ->
                    if (existing.id == checkId) updatedResult else existing
                }
                val updatedReport = scanEngine.buildReport(updatedResults)
                _scanState.value = ScanUiState.Done(report = updatedReport)
                activeSavedReportId?.let { savedId ->
                    historyRepository.updateReport(savedId, updatedReport)
                }
            } finally {
                _recheckingCheckIds.update { it - checkId }
            }
        }
    }

    fun resetScan() {
        if (_scanState.value is ScanUiState.Scanning) return
        pendingRecheckId = null
        activeSavedReportId = null
        _manualFallbackPath.value = null
        _scanState.value = ScanUiState.Idle
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch {
            historyRepository.deleteReport(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            historyRepository.clearAll()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            appPreferences.setThemeMode(mode)
        }
    }

    fun setCheckEnabled(checkId: String, enabled: Boolean) {
        viewModelScope.launch {
            appPreferences.setCheckEnabled(checkId, enabled)
        }
    }

    fun enableAllChecks() {
        viewModelScope.launch {
            appPreferences.enableAllChecks()
        }
    }

    fun savePlayIntegritySettings(projectNumber: String, decoderUrl: String) {
        viewModelScope.launch {
            playIntegrityPreferences.saveSettings(projectNumber, decoderUrl)
            markPendingRecheck(PlayIntegrityCheck.CHECK_ID)
        }
    }

    fun clearPlayIntegritySettings() {
        viewModelScope.launch {
            playIntegrityPreferences.clearSettings()
            markPendingRecheck(PlayIntegrityCheck.CHECK_ID)
        }
    }

    companion object {
        fun provideFactory(context: Context): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(ScanViewModel::class.java)) {
                        val appCtx = context.applicationContext
                        val descriptors = CheckRegistry.createDefaultDescriptors()
                        val engine = ScanEngine.fromDescriptors(descriptors)
                        val db = BankingDoctorDatabase.getInstance(appCtx)
                        val repo = ScanHistoryRepository(db.scanReportDao())
                        val appPrefs = AppPreferences(appCtx)
                        val piPrefs = PlayIntegrityPreferences(appCtx)
                        return ScanViewModel(
                            appContext = appCtx,
                            scanEngine = engine,
                            historyRepository = repo,
                            appPreferences = appPrefs,
                            playIntegrityPreferences = piPrefs,
                            checkDescriptors = descriptors
                        ) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
    }
}
