package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.domain.ReportExporter
import com.example.domain.model.CheckResult
import com.example.domain.model.FixAction
import com.example.domain.model.FlaggedApp
import com.example.domain.model.ScanReport
import com.example.ui.components.BankAppPickerBottomSheet
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.screens.SettingsScreen
import kotlinx.coroutines.launch

const val ROUTE_SCAN = "scan"
const val ROUTE_HISTORY = "history"
const val ROUTE_ABOUT = "about"
const val ROUTE_SETTINGS = "settings"

private enum class TopDestination(
    val route: String,
    val labelRes: Int,
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    SCAN(
        route = ROUTE_SCAN,
        labelRes = R.string.nav_scan,
        titleRes = R.string.scan_screen_title,
        selectedIcon = Icons.Filled.HealthAndSafety,
        unselectedIcon = Icons.Outlined.HealthAndSafety,
        testTag = "nav_tab_scan"
    ),
    HISTORY(
        route = ROUTE_HISTORY,
        labelRes = R.string.nav_history,
        titleRes = R.string.history_screen_title,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_tab_history"
    ),
    ABOUT(
        route = ROUTE_ABOUT,
        labelRes = R.string.nav_about,
        titleRes = R.string.about_screen_title,
        selectedIcon = Icons.Filled.Info,
        unselectedIcon = Icons.Outlined.Info,
        testTag = "nav_tab_about"
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BankingDoctorApp(
    viewModel: ScanViewModel
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_SCAN
    val isSettingsRoute = currentRoute == ROUTE_SETTINGS
    val currentDestination = TopDestination.entries.firstOrNull { it.route == currentRoute }
        ?: TopDestination.SCAN

    val scanState by viewModel.scanState.collectAsStateWithLifecycle()
    val scanHistory by viewModel.scanHistory.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val playIntegritySettings by viewModel.playIntegritySettings.collectAsStateWithLifecycle()
    val bankProfile by viewModel.bankProfile.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val isLoadingApps by viewModel.isLoadingApps.collectAsStateWithLifecycle()
    val recheckingCheckIds by viewModel.recheckingCheckIds.collectAsStateWithLifecycle()
    val manualFallbackPath by viewModel.manualFallbackPath.collectAsStateWithLifecycle()

    var showBankPicker by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    // Automatically re-run affected check and refresh banking app metadata on resume
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.runPendingRecheckIfNeeded()
                viewModel.refreshBankProfile()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(currentRoute) {
        if (currentRoute == ROUTE_SCAN) {
            viewModel.runPendingRecheckIfNeeded()
        }
    }

    fun showSnackbar(message: String, duration: SnackbarDuration = SnackbarDuration.Short) {
        coroutineScope.launch {
            snackbarHostState.showSnackbar(message = message, duration = duration)
        }
    }

    fun handleLaunchResult(result: SettingsLaunchResult) {
        when (result) {
            is SettingsLaunchResult.LaunchedTarget -> {
                viewModel.dismissManualFallbackPath()
            }
            is SettingsLaunchResult.OpenedGeneralFallback -> {
                viewModel.showManualFallbackPath(result.manualPath)
                showSnackbar(
                    context.getString(R.string.scan_fallback_snackbar, result.manualPath),
                    SnackbarDuration.Long
                )
            }
            is SettingsLaunchResult.Failed -> {
                viewModel.showManualFallbackPath(result.manualPath)
                showSnackbar(
                    context.getString(R.string.scan_fallback_manual_path_body, result.manualPath),
                    SnackbarDuration.Long
                )
            }
        }
    }

    fun openSettingsScreen() {
        navController.navigate(ROUTE_SETTINGS) {
            launchSingleTop = true
        }
    }

    fun onCheckFix(result: CheckResult) {
        when (val action = result.fixAction) {
            is FixAction.OpenSettings -> {
                viewModel.markPendingRecheck(result.id)
                handleLaunchResult(SettingsNavigator.launchFixAction(context, action))
            }
            is FixAction.OpenPlayIntegritySettings -> {
                openSettingsScreen()
            }
            null -> Unit
        }
    }

    fun onFlaggedAppFix(result: CheckResult, app: FlaggedApp) {
        viewModel.markPendingRecheck(result.id)
        handleLaunchResult(SettingsNavigator.launchFlaggedAppFix(context, app))
    }

    fun onFlaggedAppUninstall(result: CheckResult, app: FlaggedApp) {
        viewModel.markPendingRecheck(result.id)
        handleLaunchResult(SettingsNavigator.launchUninstall(context, app.packageName))
    }

    fun onOpenBankPicker() {
        showBankPicker = true
        viewModel.loadInstalledAppsForPicker()
    }

    fun onOpenPlayStore(packageName: String) {
        val opened = SettingsNavigator.openPlayStorePage(context, packageName)
        if (!opened) {
            showSnackbar(context.getString(R.string.bank_profile_play_store_failed))
        }
    }

    fun onLaunchBankApp(packageName: String) {
        val launched = SettingsNavigator.launchApp(context, packageName)
        if (!launched) {
            showSnackbar(context.getString(R.string.bank_profile_launch_failed))
        }
    }

    fun onShareReport(report: ScanReport) {
        val reportText = ReportExporter.formatSanitizedText(report, bankProfile)
        val subject = context.getString(R.string.scan_share_subject)
        val shared = SettingsNavigator.shareTextReport(context, reportText, subject)
        if (!shared) {
            showSnackbar(context.getString(R.string.scan_share_failed))
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 840.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = if (isSettingsRoute) {
                                stringResource(R.string.settings_screen_title)
                            } else {
                                stringResource(currentDestination.titleRes)
                            },
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    navigationIcon = {
                        if (isSettingsRoute) {
                            IconButton(
                                onClick = {
                                    navController.popBackStack()
                                    viewModel.runPendingRecheckIfNeeded()
                                },
                                modifier = Modifier.testTag("settings_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.nav_back_cd)
                                )
                            }
                        }
                    },
                    actions = {
                        if (!isSettingsRoute) {
                            IconButton(
                                onClick = ::openSettingsScreen,
                                modifier = Modifier.testTag("top_bar_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = stringResource(R.string.nav_settings_cd)
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            },
            bottomBar = {
                if (!useNavigationRail && !isSettingsRoute) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        TopDestination.entries.forEach { destination ->
                            val selected = currentDestination == destination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(destination.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) {
                                            destination.selectedIcon
                                        } else {
                                            destination.unselectedIcon
                                        },
                                        contentDescription = stringResource(destination.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(destination.labelRes),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                modifier = Modifier.testTag(destination.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail && !isSettingsRoute) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        TopDestination.entries.forEach { destination ->
                            val selected = currentDestination == destination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(destination.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) {
                                            destination.selectedIcon
                                        } else {
                                            destination.unselectedIcon
                                        },
                                        contentDescription = stringResource(destination.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(destination.labelRes),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                modifier = Modifier.testTag(destination.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_SCAN,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_SCAN) {
                        ScanScreen(
                            scanState = scanState,
                            bankProfile = bankProfile,
                            recheckingCheckIds = recheckingCheckIds,
                            manualFallbackPath = manualFallbackPath,
                            onDismissManualFallback = { viewModel.dismissManualFallbackPath() },
                            onRunScan = { viewModel.runScan() },
                            onResetScan = { viewModel.resetScan() },
                            onFixClick = ::onCheckFix,
                            onFlaggedAppFix = ::onFlaggedAppFix,
                            onFlaggedAppUninstall = ::onFlaggedAppUninstall,
                            onPickBankApp = ::onOpenBankPicker,
                            onClearBankApp = { viewModel.selectBankApp(null) },
                            onOpenPlayStore = ::onOpenPlayStore,
                            onLaunchBankApp = ::onLaunchBankApp,
                            onShareReport = ::onShareReport,
                            onOpenSettings = ::openSettingsScreen
                        )
                    }

                    composable(ROUTE_HISTORY) {
                        HistoryScreen(
                            history = scanHistory,
                            onGoToScan = { navigateToTab(ROUTE_SCAN) },
                            onDeleteReport = { viewModel.deleteHistoryItem(it) },
                            onClearHistory = { viewModel.clearHistory() },
                            onShareReport = ::onShareReport,
                            onFixClick = ::onCheckFix,
                            onFlaggedAppFix = ::onFlaggedAppFix,
                            onFlaggedAppUninstall = ::onFlaggedAppUninstall
                        )
                    }

                    composable(ROUTE_ABOUT) {
                        AboutScreen(
                            onOpenSettings = ::openSettingsScreen
                        )
                    }

                    composable(ROUTE_SETTINGS) {
                        SettingsScreen(
                            themeMode = appSettings.themeMode,
                            checkDescriptors = viewModel.checkDescriptors,
                            disabledCheckIds = appSettings.disabledCheckIds,
                            playIntegritySettings = playIntegritySettings,
                            onThemeModeChange = { viewModel.setThemeMode(it) },
                            onCheckToggle = { checkId, enabled ->
                                viewModel.setCheckEnabled(checkId, enabled)
                            },
                            onEnableAllChecks = { viewModel.enableAllChecks() },
                            onSavePlayIntegrity = { projectNum, decoderUrl ->
                                viewModel.savePlayIntegritySettings(projectNum, decoderUrl)
                                showSnackbar(context.getString(R.string.pi_settings_saved_snackbar))
                            },
                            onClearPlayIntegrity = {
                                viewModel.clearPlayIntegritySettings()
                                showSnackbar(context.getString(R.string.pi_settings_cleared_snackbar))
                            }
                        )
                    }
                }
            }
        }
    }

    if (showBankPicker) {
        BankAppPickerBottomSheet(
            apps = installedApps,
            isLoading = isLoadingApps,
            onSelectApp = { pkg -> viewModel.selectBankApp(pkg) },
            onDismiss = { showBankPicker = false }
        )
    }
}
