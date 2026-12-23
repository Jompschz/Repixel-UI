package com.example.ui.components.rei

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.util.RepixelHaptics

/**
 * Stateless Material 3 Expressive settings row + confirmation dialog to clear per-app custom icon
 * shapes. Always visible regardless of [isReiEnabled], and disabled solely when
 * [customShapesCount] == 0.
 */
@Composable
fun ResetCustomShapesRow(
    customShapesCount: Int,
    isReiEnabled: Boolean,
    onResetCustomShapes: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeCount = customShapesCount.coerceAtLeast(0)
    val isEnabled = safeCount > 0
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    var showConfirmDialog by rememberSaveable { mutableStateOf(false) }

    val title = stringResource(R.string.settings_reset_custom_shapes_title)
    val subtitle = if (safeCount == 0) {
        stringResource(R.string.settings_reset_custom_shapes_empty)
    } else {
        pluralStringResource(
            R.plurals.settings_reset_custom_shapes_count,
            safeCount,
            safeCount,
        )
    }

    val containerColor = if (isEnabled) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f)
    }
    val badgeBgColor = if (isEnabled) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f)
    }
    val badgeTintColor = if (isEnabled) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    }
    val titleColor = if (isEnabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
    }
    val subtitleColor = if (isEnabled) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    }

    Surface(
        onClick = {
            RepixelHaptics.performSubtleTick(view, haptic)
            showConfirmDialog = true
        },
        enabled = isEnabled,
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .semantics {
                role = Role.Button
                contentDescription = "$title. $subtitle"
            }
            .testTag("reset_custom_shapes_row"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(badgeBgColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    tint = badgeTintColor,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = titleColor,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = subtitleColor,
                    modifier = Modifier.testTag("reset_custom_shapes_subtitle"),
                )
            }
            if (isEnabled) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = safeCount.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }

    if (showConfirmDialog && isEnabled) {
        val dialogMessage = if (isReiEnabled) {
            pluralStringResource(
                R.plurals.dialog_reset_custom_shapes_message_rei,
                safeCount,
                safeCount,
            )
        } else {
            pluralStringResource(
                R.plurals.dialog_reset_custom_shapes_message_base,
                safeCount,
                safeCount,
            )
        }

        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.testTag("reset_custom_shapes_dialog"),
            icon = {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp),
                    )
                }
            },
            title = {
                Text(
                    text = stringResource(R.string.dialog_reset_custom_shapes_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.testTag("reset_custom_shapes_dialog_title"),
                )
            },
            text = {
                Text(
                    text = dialogMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("reset_custom_shapes_dialog_message"),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        RepixelHaptics.performModeSwitch(view, haptic)
                        showConfirmDialog = false
                        onResetCustomShapes()
                    },
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("reset_custom_shapes_confirm_button"),
                ) {
                    Text(
                        text = stringResource(R.string.dialog_reset_custom_shapes_confirm),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        RepixelHaptics.performSubtleTick(view, haptic)
                        showConfirmDialog = false
                    },
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("reset_custom_shapes_cancel_button"),
                ) {
                    Text(
                        text = stringResource(R.string.dialog_reset_custom_shapes_cancel),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            },
        )
    }
}
