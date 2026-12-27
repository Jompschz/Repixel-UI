package com.example.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AuraSettings
import com.example.model.AuraTimeBlock
import com.example.ui.theme.GoogleSansFlexFontFamily
import com.example.ui.util.RepixelHaptics

@StringRes
fun AuraTimeBlock.labelRes(): Int = when (this) {
    AuraTimeBlock.LATE_NIGHT -> R.string.aura_time_block_late_night
    AuraTimeBlock.MORNING -> R.string.aura_time_block_morning
    AuraTimeBlock.MIDDAY -> R.string.aura_time_block_midday
    AuraTimeBlock.AFTERNOON -> R.string.aura_time_block_afternoon
    AuraTimeBlock.NIGHT -> R.string.aura_time_block_night
}

@Composable
internal fun AuraSettingsContent(
    auraSettings: AuraSettings,
    currentTimeBlock: AuraTimeBlock = AuraTimeBlock.MORNING,
    totalTrackedLaunches: Int = 0,
    usageAccessGranted: Boolean = false,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleSmartTimeSuggestions: (Boolean) -> Unit,
    onToggleEnhancedAccuracy: (Boolean) -> Unit = {},
    onResetUsageHistory: () -> Unit,
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    var showResetDialog by remember { mutableStateOf(false) }
    val enhancedAccuracyActive = auraSettings.enhancedAccuracyEnabled && usageAccessGranted

    SettingsToggleCard(
        title = stringResource(R.string.aura_enable_title),
        description = stringResource(R.string.aura_enable_desc),
        icon = Icons.Rounded.AutoAwesome,
        checked = auraSettings.enabled,
        onCheckedChange = onToggleEnabled,
        cardTestTag = "aura_enable_card",
        switchTestTag = "aura_enable_switch",
        badgeText = stringResource(R.string.experimental_badge),
        badgeTestTag = "aura_screen_experimental_badge",
    )

    SettingsSectionLabel(stringResource(R.string.aura_section_modules))

    SettingsToggleCard(
        title = stringResource(R.string.aura_smart_time_title),
        description = stringResource(R.string.aura_smart_time_desc),
        icon = Icons.Rounded.Schedule,
        checked = auraSettings.smartTimeSuggestionsEnabled,
        onCheckedChange = onToggleSmartTimeSuggestions,
        cardTestTag = "aura_smart_time_card",
        switchTestTag = "aura_smart_time_switch",
    )

    SettingsToggleCard(
        title = stringResource(R.string.aura_enhanced_accuracy_title),
        description = stringResource(R.string.aura_enhanced_accuracy_desc),
        icon = Icons.Rounded.QueryStats,
        checked = enhancedAccuracyActive,
        onCheckedChange = onToggleEnhancedAccuracy,
        cardTestTag = "aura_enhanced_accuracy_card",
        switchTestTag = "aura_enhanced_accuracy_switch",
        badgeText = stringResource(
            if (enhancedAccuracyActive) {
                R.string.aura_enhanced_accuracy_active_badge
            } else {
                R.string.aura_enhanced_accuracy_optional_badge
            }
        ),
        badgeTestTag = "aura_enhanced_accuracy_badge",
    )

    SettingsSectionLabel(stringResource(R.string.aura_section_data))

    AuraLocalDataCard(
        currentTimeBlock = currentTimeBlock,
        totalTrackedLaunches = totalTrackedLaunches,
        enhancedAccuracyActive = enhancedAccuracyActive,
        onRequestReset = {
            RepixelHaptics.performSubtleTick(view, haptic)
            showResetDialog = true
        },
    )

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.aura_reset_history_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.aura_reset_history_dialog_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        RepixelHaptics.performModeSwitch(view, haptic)
                        onResetUsageHistory()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("aura_reset_history_confirm_button"),
                ) {
                    Text(text = stringResource(R.string.aura_reset_history_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetDialog = false },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("aura_reset_history_cancel_button"),
                ) {
                    Text(text = stringResource(R.string.aura_reset_history_cancel))
                }
            },
            modifier = Modifier.testTag("aura_reset_history_dialog"),
        )
    }
}

@Composable
private fun AuraLocalDataCard(
    currentTimeBlock: AuraTimeBlock,
    totalTrackedLaunches: Int,
    enhancedAccuracyActive: Boolean,
    onRequestReset: () -> Unit,
) {
    val blockName = stringResource(currentTimeBlock.labelRes())
    val blockBadgeLabel = stringResource(R.string.aura_drawer_header_format, blockName)
    val trackedSummary = if (totalTrackedLaunches <= 0) {
        stringResource(R.string.aura_tracked_launches_empty)
    } else {
        pluralStringResource(
            R.plurals.aura_tracked_launches_count,
            totalTrackedLaunches,
            totalTrackedLaunches,
        )
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("aura_local_data_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SettingsIconBadge(icon = Icons.Rounded.Shield)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.aura_local_privacy_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = blockBadgeLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = GoogleSansFlexFontFamily,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("aura_settings_time_block_badge"),
                    )
                }
            }

            Text(
                text = stringResource(
                    if (enhancedAccuracyActive) {
                        R.string.aura_enhanced_privacy_desc
                    } else {
                        R.string.aura_local_privacy_desc
                    }
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("aura_privacy_description"),
            )

            Text(
                text = trackedSummary,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("aura_tracked_launches_summary"),
            )

            FilledTonalButton(
                onClick = onRequestReset,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("aura_reset_history_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .size(18.dp),
                )
                Text(
                    text = stringResource(R.string.aura_reset_history_button),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
