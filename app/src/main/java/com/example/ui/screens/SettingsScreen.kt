package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.checks.CheckDescriptor
import com.example.data.integrity.PlayIntegritySettings
import com.example.ui.ThemeMode
import com.example.ui.theme.LocalDiagnosticColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    checkDescriptors: List<CheckDescriptor>,
    disabledCheckIds: Set<String>,
    playIntegritySettings: PlayIntegritySettings,
    onThemeModeChange: (ThemeMode) -> Unit,
    onCheckToggle: (checkId: String, enabled: Boolean) -> Unit,
    onEnableAllChecks: () -> Unit,
    onSavePlayIntegrity: (cloudProjectNumber: String, decoderUrl: String) -> Unit,
    onClearPlayIntegrity: () -> Unit,
    modifier: Modifier = Modifier
) {
    var projectNumberInput by rememberSaveable {
        mutableStateOf(playIntegritySettings.cloudProjectNumberRaw)
    }
    var decoderUrlInput by rememberSaveable {
        mutableStateOf(playIntegritySettings.decoderEndpointUrl)
    }

    LaunchedEffect(
        playIntegritySettings.cloudProjectNumberRaw,
        playIntegritySettings.decoderEndpointUrl
    ) {
        projectNumberInput = playIntegritySettings.cloudProjectNumberRaw
        decoderUrlInput = playIntegritySettings.decoderEndpointUrl
    }

    val diagnosticColors = LocalDiagnosticColors.current
    val effectiveProjectNumber = playIntegritySettings.effectiveProjectNumber
    val enabledCount = checkDescriptors.count { it.id !in disabledCheckIds }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("settings_screen_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Theme selector
            item(key = "theme_section") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.about_appearance_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        val options = listOf(
                            Triple(ThemeMode.SYSTEM, R.string.about_theme_system, Icons.Rounded.PhoneAndroid),
                            Triple(ThemeMode.LIGHT, R.string.about_theme_light, Icons.Rounded.LightMode),
                            Triple(ThemeMode.DARK, R.string.about_theme_dark, Icons.Rounded.DarkMode)
                        )

                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            options.forEachIndexed { index, (mode, labelRes, icon) ->
                                SegmentedButton(
                                    selected = themeMode == mode,
                                    onClick = { onThemeModeChange(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = options.size
                                    ),
                                    icon = {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    modifier = Modifier.testTag(
                                        "settings_theme_${mode.name.lowercase()}"
                                    )
                                ) {
                                    Text(
                                        text = stringResource(labelRes),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Play Integrity Cloud Project Number & Decoder URL
            item(key = "play_integrity_section") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    border = BorderStroke(
                        1.dp,
                        if (effectiveProjectNumber != null) {
                            diagnosticColors.pass.copy(alpha = 0.4f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (effectiveProjectNumber != null) diagnosticColors.passContainer
                                        else diagnosticColors.unknownContainer
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (effectiveProjectNumber != null) {
                                        Icons.Rounded.CheckCircle
                                    } else {
                                        Icons.Rounded.HelpOutline
                                    },
                                    contentDescription = null,
                                    tint = if (effectiveProjectNumber != null) {
                                        diagnosticColors.pass
                                    } else {
                                        diagnosticColors.unknown
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.pi_settings_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (effectiveProjectNumber != null) {
                                        stringResource(
                                            R.string.pi_settings_status_configured,
                                            effectiveProjectNumber
                                        )
                                    } else {
                                        stringResource(R.string.pi_settings_status_not_configured)
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (effectiveProjectNumber != null) {
                                        diagnosticColors.pass
                                    } else {
                                        diagnosticColors.unknown
                                    }
                                )
                            }
                        }

                        Text(
                            text = stringResource(R.string.pi_settings_intro),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = projectNumberInput,
                            onValueChange = { input ->
                                projectNumberInput = input.filter { it.isDigit() }
                            },
                            label = {
                                Text(text = stringResource(R.string.pi_settings_project_number_label))
                            },
                            placeholder = {
                                Text(text = stringResource(R.string.pi_settings_project_number_placeholder))
                            },
                            supportingText = {
                                Text(text = stringResource(R.string.pi_settings_project_number_helper))
                            },
                            leadingIcon = {
                                Icon(imageVector = Icons.Rounded.Cloud, contentDescription = null)
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pi_project_number_input")
                        )

                        OutlinedTextField(
                            value = decoderUrlInput,
                            onValueChange = { decoderUrlInput = it },
                            label = {
                                Text(text = stringResource(R.string.pi_settings_decoder_url_label))
                            },
                            placeholder = {
                                Text(text = stringResource(R.string.pi_settings_decoder_url_placeholder))
                            },
                            supportingText = {
                                Text(text = stringResource(R.string.pi_settings_decoder_url_helper))
                            },
                            leadingIcon = {
                                Icon(imageVector = Icons.Rounded.Link, contentDescription = null)
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pi_decoder_url_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onSavePlayIntegrity(projectNumberInput, decoderUrlInput) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("pi_save_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Save,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.pi_settings_save_button))
                            }

                            OutlinedButton(
                                onClick = {
                                    projectNumberInput = ""
                                    decoderUrlInput = ""
                                    onClearPlayIntegrity()
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("pi_clear_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = stringResource(R.string.pi_settings_clear_button))
                            }
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.pi_settings_guide_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        val steps = listOf(
                            stringResource(R.string.pi_settings_guide_step_1),
                            stringResource(R.string.pi_settings_guide_step_2),
                            stringResource(R.string.pi_settings_guide_step_3),
                            stringResource(R.string.pi_settings_guide_step_4)
                        )
                        steps.forEachIndexed { idx, text ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 1.dp)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = (idx + 1).toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Text(
                                    text = text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // 3. Toggle individual diagnostic checks on/off
            item(key = "checks_toggle_section") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_checks_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(
                                        R.string.settings_checks_subtitle,
                                        enabledCount,
                                        checkDescriptors.size
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (disabledCheckIds.isNotEmpty()) {
                                TextButton(
                                    onClick = onEnableAllChecks,
                                    modifier = Modifier.testTag("enable_all_checks_button")
                                ) {
                                    Text(text = stringResource(R.string.settings_checks_enable_all))
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        checkDescriptors.forEachIndexed { index, descriptor ->
                            val enabled = descriptor.id !in disabledCheckIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = descriptor.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = descriptor.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Switch(
                                    checked = enabled,
                                    onCheckedChange = { isChecked ->
                                        onCheckToggle(descriptor.id, isChecked)
                                    },
                                    modifier = Modifier
                                        .semantics {
                                            contentDescription = "Toggle ${descriptor.title}"
                                        }
                                        .testTag("check_toggle_${descriptor.id}")
                                )
                            }
                            if (index < checkDescriptors.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                )
                            }
                        }
                    }
                }
            }

            item(key = "settings_bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}
