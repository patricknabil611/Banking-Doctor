package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.CheckResult
import com.example.domain.model.FlaggedApp
import com.example.domain.model.SavedScanReport
import com.example.domain.model.ScanComparison
import com.example.domain.model.ScanReport
import com.example.ui.components.CheckResultCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatScanTimestamp
import com.example.ui.components.statusVisuals
import com.example.ui.theme.LocalDiagnosticColors

@Composable
fun HistoryScreen(
    history: List<SavedScanReport>,
    onGoToScan: () -> Unit,
    onDeleteReport: (Long) -> Unit,
    onClearHistory: () -> Unit,
    onShareReport: (ScanReport) -> Unit,
    onFixClick: (CheckResult) -> Unit,
    onFlaggedAppFix: (CheckResult, FlaggedApp) -> Unit,
    onFlaggedAppUninstall: (CheckResult, FlaggedApp) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedEntry by remember { mutableStateOf<Pair<SavedScanReport, ScanComparison?>?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        if (history.isEmpty()) {
            HistoryEmptyState(
                onGoToScan = onGoToScan,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 520.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .testTag("history_list"),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "history_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${history.size} recorded",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = onClearHistory,
                            modifier = Modifier.testTag("clear_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = stringResource(R.string.history_clear_all))
                        }
                    }
                }

                itemsIndexed(
                    items = history,
                    key = { _, saved -> saved.id }
                ) { index, saved ->
                    val previousReport = history.getOrNull(index + 1)?.report
                    val comparison = remember(saved.report, previousReport) {
                        ScanComparison.compare(saved.report, previousReport)
                    }

                    HistoryReportCard(
                        saved = saved,
                        comparison = comparison,
                        onClick = { selectedEntry = saved to comparison }
                    )
                }
            }
        }
    }

    selectedEntry?.let { (saved, comparison) ->
        ReportDetailBottomSheet(
            saved = saved,
            comparison = comparison,
            onDismiss = { selectedEntry = null },
            onShareReport = { onShareReport(saved.report) },
            onDeleteReport = {
                selectedEntry = null
                onDeleteReport(saved.id)
            },
            onFixClick = { check ->
                selectedEntry = null
                onFixClick(check)
            },
            onFlaggedAppFix = { check, app ->
                selectedEntry = null
                onFlaggedAppFix(check, app)
            },
            onFlaggedAppUninstall = { check, app ->
                selectedEntry = null
                onFlaggedAppUninstall(check, app)
            }
        )
    }
}

@Composable
private fun HistoryEmptyState(
    onGoToScan: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(38.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = stringResource(R.string.history_empty_headline),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.history_empty_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        FilledTonalButton(
            onClick = onGoToScan,
            modifier = Modifier
                .height(48.dp)
                .testTag("history_go_to_scan_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = stringResource(R.string.history_go_to_scan))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryReportCard(
    saved: SavedScanReport,
    comparison: ScanComparison?,
    onClick: () -> Unit
) {
    val report = saved.report
    val visuals = statusVisuals(report.overallStatus)
    val diagnosticColors = LocalDiagnosticColors.current

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_report_card_${saved.id}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(visuals.container),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = visuals.icon,
                    contentDescription = stringResource(visuals.labelRes),
                    tint = visuals.accent,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = formatScanTimestamp(report.timestamp),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    StatusPill(status = report.overallStatus)
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = stringResource(
                        R.string.history_report_checks_summary,
                        report.failCount,
                        report.warningCount,
                        report.passCount
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (comparison != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (comparison.fixedChecks.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = diagnosticColors.passContainer
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.history_fixed_badge,
                                        comparison.fixedChecks.size
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = diagnosticColors.onPassContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        if (comparison.newIssues.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = diagnosticColors.warningContainer
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.history_new_issues_badge,
                                        comparison.newIssues.size
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = diagnosticColors.onWarningContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        if (comparison.fixedChecks.isEmpty() && comparison.newIssues.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = stringResource(R.string.history_no_change_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportDetailBottomSheet(
    saved: SavedScanReport,
    comparison: ScanComparison?,
    onDismiss: () -> Unit,
    onShareReport: () -> Unit,
    onDeleteReport: () -> Unit,
    onFixClick: (CheckResult) -> Unit,
    onFlaggedAppFix: (CheckResult, FlaggedApp) -> Unit,
    onFlaggedAppUninstall: (CheckResult, FlaggedApp) -> Unit
) {
    val report = saved.report
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "sheet_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.history_report_detail_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = formatScanTimestamp(report.timestamp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(status = report.overallStatus)
                        IconButton(
                            onClick = onShareReport,
                            modifier = Modifier.testTag("history_share_report_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = stringResource(R.string.history_share_report_cd),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onDeleteReport,
                            modifier = Modifier.testTag("history_delete_report_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.history_delete_report_cd),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (comparison != null &&
                (comparison.fixedChecks.isNotEmpty() || comparison.newIssues.isNotEmpty())
            ) {
                item(key = "comparison_card") {
                    ScanComparisonCard(comparison = comparison)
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
                    initiallyExpanded = false
                )
            }

            item(key = "sheet_footer_space") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ScanComparisonCard(comparison: ScanComparison) {
    val diagnosticColors = LocalDiagnosticColors.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (comparison.fixedChecks.isNotEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = diagnosticColors.passContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, diagnosticColors.pass.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_fixed_comparison_card")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = diagnosticColors.pass,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.history_comparison_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = diagnosticColors.onPassContainer
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    comparison.fixedChecks.forEach { check ->
                        Text(
                            text = "• ${check.title}",
                            style = MaterialTheme.typography.bodySmall,
                            color = diagnosticColors.onPassContainer
                        )
                    }
                }
            }
        }

        if (comparison.newIssues.isNotEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = diagnosticColors.warningContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, diagnosticColors.warning.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_new_issues_comparison_card")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = diagnosticColors.warning,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.history_comparison_new_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = diagnosticColors.onWarningContainer
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    comparison.newIssues.forEach { check ->
                        Text(
                            text = "• ${check.title} (${check.status.name})",
                            style = MaterialTheme.typography.bodySmall,
                            color = diagnosticColors.onWarningContainer
                        )
                    }
                }
            }
        }
    }
}
