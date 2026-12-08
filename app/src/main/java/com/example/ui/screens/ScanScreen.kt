package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.QuickFixChecklistGenerator
import com.example.domain.model.BankProfile
import com.example.domain.model.CheckResult
import com.example.domain.model.CheckStatus
import com.example.domain.model.FlaggedApp
import com.example.domain.model.ScanReport
import com.example.ui.ScanUiState
import com.example.ui.components.BankProfileCard
import com.example.ui.components.CheckResultCard
import com.example.ui.components.QuickFixChecklistCard
import com.example.ui.components.RiskLevelBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.formatScanTimestamp
import com.example.ui.components.statusVisuals
import com.example.ui.theme.LocalDiagnosticColors

@Composable
fun ScanScreen(
    scanState: ScanUiState,
    bankProfile: BankProfile?,
    recheckingCheckIds: Set<String>,
    manualFallbackPath: String?,
    onDismissManualFallback: () -> Unit,
    onRunScan: () -> Unit,
    onResetScan: () -> Unit,
    onFixClick: (CheckResult) -> Unit,
    onFlaggedAppFix: (CheckResult, FlaggedApp) -> Unit,
    onFlaggedAppUninstall: (CheckResult, FlaggedApp) -> Unit,
    onPickBankApp: () -> Unit,
    onClearBankApp: () -> Unit,
    onOpenPlayStore: (String) -> Unit,
    onLaunchBankApp: (String) -> Unit,
    onShareReport: (ScanReport) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val diagnosticColors = LocalDiagnosticColors.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            diagnosticColors.heroGradientStart,
                            diagnosticColors.heroGradientEnd
                        ),
                        startY = 0f,
                        endY = size.height * 0.45f
                    )
                )
            },
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedContent(
            targetState = scanState,
            transitionSpec = {
                fadeIn(tween(240)) togetherWith fadeOut(tween(180))
            },
            label = "scan_state_transition",
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
        ) { state ->
            when (state) {
                is ScanUiState.Idle -> ScanIdleContent(
                    bankProfile = bankProfile,
                    onRunScan = onRunScan,
                    onPickBankApp = onPickBankApp,
                    onClearBankApp = onClearBankApp,
                    onOpenPlayStore = onOpenPlayStore,
                    modifier = Modifier.fillMaxSize()
                )
                is ScanUiState.Scanning -> ScanRunningContent(
                    checkCount = state.checkCount,
                    modifier = Modifier.fillMaxSize()
                )
                is ScanUiState.Error -> ScanErrorContent(
                    message = state.message,
                    onRetry = onRunScan,
                    onOpenSettings = onOpenSettings,
                    modifier = Modifier.fillMaxSize()
                )
                is ScanUiState.Done -> ScanResultsContent(
                    report = state.report,
                    bankProfile = bankProfile,
                    recheckingCheckIds = recheckingCheckIds,
                    manualFallbackPath = manualFallbackPath,
                    onDismissManualFallback = onDismissManualFallback,
                    onRunScan = onRunScan,
                    onResetScan = onResetScan,
                    onFixClick = onFixClick,
                    onFlaggedAppFix = onFlaggedAppFix,
                    onFlaggedAppUninstall = onFlaggedAppUninstall,
                    onPickBankApp = onPickBankApp,
                    onClearBankApp = onClearBankApp,
                    onOpenPlayStore = onOpenPlayStore,
                    onLaunchBankApp = onLaunchBankApp,
                    onShareReport = onShareReport,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun ScanIdleContent(
    bankProfile: BankProfile?,
    onRunScan: () -> Unit,
    onPickBankApp: () -> Unit,
    onClearBankApp: () -> Unit,
    onOpenPlayStore: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 340.dp)
                .aspectRatio(4f / 3f),
            shape = MaterialTheme.shapes.extraLarge,
            tonalElevation = 2.dp,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_scan_hero_1796739619700),
                contentDescription = stringResource(R.string.scan_hero_cd),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = stringResource(R.string.scan_empty_headline),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.scan_empty_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 420.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onRunScan,
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(horizontal = 32.dp, vertical = 18.dp),
            elevation = ButtonDefaults.buttonElevation(
                defaultElevation = 4.dp,
                pressedElevation = 1.dp
            ),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .height(60.dp)
                .testTag("run_scan_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.scan_run_button),
                style = MaterialTheme.typography.titleMedium
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        BankProfileCard(
            bankProfile = bankProfile,
            onPickBankApp = onPickBankApp,
            onClearBankApp = onClearBankApp,
            onOpenPlayStore = onOpenPlayStore,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun ScanErrorContent(
    message: String,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val diagnosticColors = LocalDiagnosticColors.current

    Column(
        modifier = modifier
            .padding(horizontal = 28.dp)
            .testTag("scan_error_state"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(diagnosticColors.failContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = diagnosticColors.fail,
                modifier = Modifier.size(40.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = stringResource(R.string.scan_error_headline),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 400.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("error_open_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.scan_error_open_settings))
            }

            Button(
                onClick = onRetry,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("error_retry_scan_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.scan_error_retry))
            }
        }
    }
}

@Composable
private fun ScanRunningContent(
    checkCount: Int,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "radar_pulse")
    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_ring"
    )
    val secondaryPulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, delayMillis = 550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "secondary_pulse_ring"
    )
    val sweepAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep_angle"
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer

    Column(
        modifier = modifier
            .padding(horizontal = 24.dp)
            .testTag("scanning_indicator"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(188.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxRadius = size.minDimension / 2f

                drawCircle(
                    color = primaryColor.copy(alpha = (1f - pulseProgress) * 0.35f),
                    radius = maxRadius * (0.45f + 0.55f * pulseProgress),
                    center = center,
                    style = Stroke(width = 3.dp.toPx())
                )

                drawCircle(
                    color = primaryColor.copy(alpha = (1f - secondaryPulse) * 0.22f),
                    radius = maxRadius * (0.45f + 0.55f * secondaryPulse),
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )

                drawCircle(
                    color = primaryColor.copy(alpha = 0.16f),
                    radius = maxRadius * 0.68f,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )

                drawArc(
                    color = primaryColor,
                    startAngle = sweepAngle,
                    sweepAngle = 88f,
                    useCenter = false,
                    topLeft = Offset(
                        center.x - maxRadius * 0.68f,
                        center.y - maxRadius * 0.68f
                    ),
                    size = Size(
                        maxRadius * 1.36f,
                        maxRadius * 1.36f
                    ),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.HealthAndSafety,
                    contentDescription = null,
                    tint = primaryColor,
                    modifier = Modifier.size(40.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = stringResource(R.string.scan_running_headline),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.scan_running_subtitle, checkCount),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ScanResultsContent(
    report: ScanReport,
    bankProfile: BankProfile?,
    recheckingCheckIds: Set<String>,
    manualFallbackPath: String?,
    onDismissManualFallback: () -> Unit,
    onRunScan: () -> Unit,
    onResetScan: () -> Unit,
    onFixClick: (CheckResult) -> Unit,
    onFlaggedAppFix: (CheckResult, FlaggedApp) -> Unit,
    onFlaggedAppUninstall: (CheckResult, FlaggedApp) -> Unit,
    onPickBankApp: () -> Unit,
    onClearBankApp: () -> Unit,
    onOpenPlayStore: (String) -> Unit,
    onLaunchBankApp: (String) -> Unit,
    onShareReport: (ScanReport) -> Unit,
    modifier: Modifier = Modifier
) {
    val checklistSteps = remember(report, bankProfile) {
        QuickFixChecklistGenerator.generate(report, bankProfile)
    }

    LazyColumn(
        modifier = modifier.testTag("scan_results_list"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "summary_card") {
            ScanSummaryCard(
                report = report,
                onRunScan = onRunScan,
                onShareReport = { onShareReport(report) },
                onResetScan = onResetScan
            )
        }

        if (!manualFallbackPath.isNullOrBlank()) {
            item(key = "manual_fallback_banner") {
                ManualFallbackBanner(
                    manualPath = manualFallbackPath,
                    onDismiss = onDismissManualFallback
                )
            }
        }

        item(key = "bank_profile_card") {
            BankProfileCard(
                bankProfile = bankProfile,
                onPickBankApp = onPickBankApp,
                onClearBankApp = onClearBankApp,
                onOpenPlayStore = onOpenPlayStore
            )
        }

        item(key = "quick_fix_checklist") {
            QuickFixChecklistCard(
                steps = checklistSteps,
                bankProfile = bankProfile,
                onLaunchBankApp = onLaunchBankApp,
                onPickBankApp = onPickBankApp
            )
        }

        item(key = "user_control_note") {
            UserControlNoticeBanner()
        }

        item(key = "section_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.scan_results_section_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${report.results.size} checks",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(
            items = report.results,
            key = { it.id }
        ) { result ->
            CheckResultCard(
                result = result,
                onFixClick = onFixClick,
                onFlaggedAppFix = onFlaggedAppFix,
                onFlaggedAppUninstall = onFlaggedAppUninstall,
                isRechecking = result.id in recheckingCheckIds
            )
        }

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ScanSummaryCard(
    report: ScanReport,
    onRunScan: () -> Unit,
    onShareReport: () -> Unit,
    onResetScan: () -> Unit
) {
    val visuals = statusVisuals(report.overallStatus)
    val diagnosticColors = LocalDiagnosticColors.current
    val (headlineRes, descRes) = when (report.overallStatus) {
        CheckStatus.PASS -> R.string.overall_pass_title to R.string.overall_pass_desc
        CheckStatus.WARNING -> R.string.overall_warning_title to R.string.overall_warning_desc
        CheckStatus.FAIL -> R.string.overall_fail_title to R.string.overall_fail_desc
        CheckStatus.UNKNOWN -> R.string.overall_unknown_title to R.string.overall_unknown_desc
    }
    val mostLikelyCause = report.mostLikelyCause

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scan_summary_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, visuals.accent.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.scan_overall_summary_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                StatusPill(status = report.overallStatus)
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(visuals.container),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = visuals.icon,
                        contentDescription = null,
                        tint = visuals.accent,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(headlineRes),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(
                            R.string.scan_last_checked,
                            formatScanTimestamp(report.timestamp)
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = stringResource(descRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // "Most likely cause" callout (Device integrity failure prioritized first)
            if (mostLikelyCause != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = diagnosticColors.failContainer.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, diagnosticColors.fail.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("most_likely_cause_card")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GppMaybe,
                            contentDescription = null,
                            tint = diagnosticColors.fail,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(24.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.scan_most_likely_cause_label).uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = diagnosticColors.onFailContainer
                                )
                                RiskLevelBadge(riskLevel = mostLikelyCause.riskLevel)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (mostLikelyCause.failedDeviceIntegrity) {
                                    stringResource(R.string.scan_most_likely_device_integrity_title)
                                } else {
                                    mostLikelyCause.title
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = diagnosticColors.onFailContainer
                            )
                            if (mostLikelyCause.failedDeviceIntegrity) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.scan_most_likely_device_integrity_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = diagnosticColors.onFailContainer.copy(alpha = 0.9f)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Counts of Fail / Warning / Pass
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryCountTile(
                    count = report.failCount,
                    label = stringResource(R.string.status_fail),
                    accentColor = diagnosticColors.fail,
                    containerColor = diagnosticColors.failContainer,
                    modifier = Modifier.weight(1f)
                )
                SummaryCountTile(
                    count = report.warningCount,
                    label = stringResource(R.string.status_warning),
                    accentColor = diagnosticColors.warning,
                    containerColor = diagnosticColors.warningContainer,
                    modifier = Modifier.weight(1f)
                )
                SummaryCountTile(
                    count = report.passCount,
                    label = stringResource(R.string.status_pass),
                    accentColor = diagnosticColors.pass,
                    containerColor = diagnosticColors.passContainer,
                    modifier = Modifier.weight(1f)
                )
            }

            if (report.unknownCount > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.scan_unknown_count_pill, report.unknownCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = diagnosticColors.unknown
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRunScan,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("rescan_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.scan_rescan_button))
                }

                FilledTonalButton(
                    onClick = onShareReport,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("share_report_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = stringResource(R.string.scan_share_button))
                }

                OutlinedButton(
                    onClick = onResetScan,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("reset_scan_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = stringResource(R.string.scan_reset_button),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryCountTile(
    count: Int,
    label: String,
    accentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(containerColor.copy(alpha = 0.65f))
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.headlineSmall,
            color = accentColor
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun UserControlNoticeBanner(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("user_control_note"),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Security,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(18.dp)
            )
            Text(
                text = stringResource(R.string.scan_user_control_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
private fun ManualFallbackBanner(
    manualPath: String,
    onDismiss: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("manual_fallback_banner")
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.scan_fallback_manual_path_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Text(
                    text = stringResource(R.string.scan_fallback_manual_path_body, manualPath),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.scan_fallback_dismiss_cd),
                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }
    }
}
