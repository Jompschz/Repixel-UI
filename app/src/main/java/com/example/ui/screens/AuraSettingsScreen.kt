package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.model.AuraColorMode
import com.example.model.AuraSettings
import com.example.model.AuraStyle
import com.example.model.AuraVisualState
import com.example.model.IconShape
import com.example.service.AuraNotificationListenerService
import com.example.ui.components.notificationAura
import com.example.ui.components.resolveAuraColor
import com.example.ui.components.toComposeShape
import com.example.ui.util.RepixelHaptics

@Composable
internal fun AuraSettingsContent(
    auraSettings: AuraSettings,
    previewShape: IconShape = IconShape.SQUIRCLE,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectStyle: (AuraStyle) -> Unit,
    onSelectColorMode: (AuraColorMode) -> Unit,
    onToggleMediaPlayback: (Boolean) -> Unit,
    onToggleShowInDrawer: (Boolean) -> Unit,
    onTogglePulseEnabled: (Boolean) -> Unit,
) {
    SettingsToggleCard(
        title = stringResource(R.string.aura_enable_title),
        description = stringResource(R.string.aura_enable_desc),
        icon = Icons.Rounded.NotificationsActive,
        checked = auraSettings.enabled,
        onCheckedChange = onToggleEnabled,
        cardTestTag = "aura_enable_card",
        switchTestTag = "aura_enable_switch",
        badgeText = stringResource(R.string.experimental_badge),
        badgeTestTag = "aura_screen_experimental_badge",
    )

    AuraLivePreviewCard(
        auraSettings = auraSettings,
        previewShape = previewShape.toComposeShape(),
    )

    SettingsSectionLabel(stringResource(R.string.aura_section_style))
    AuraStyleSelectorCard(
        currentStyle = auraSettings.style,
        onSelectStyle = onSelectStyle,
    )

    SettingsSectionLabel(stringResource(R.string.aura_section_color_mode))
    AuraColorModeSelectorCard(
        currentColorMode = auraSettings.colorMode,
        onSelectColorMode = onSelectColorMode,
    )

    SettingsSectionLabel(stringResource(R.string.aura_section_behavior))
    SettingsToggleCard(
        title = stringResource(R.string.aura_media_playback_title),
        description = stringResource(R.string.aura_media_playback_desc),
        icon = Icons.Rounded.MusicNote,
        checked = auraSettings.mediaPlaybackEnabled,
        onCheckedChange = onToggleMediaPlayback,
        cardTestTag = "aura_media_playback_card",
        switchTestTag = "aura_media_playback_switch",
    )

    SettingsToggleCard(
        title = stringResource(R.string.aura_drawer_behavior_title),
        description = stringResource(R.string.aura_drawer_behavior_desc),
        icon = Icons.Rounded.Apps,
        checked = auraSettings.showInDrawer,
        onCheckedChange = onToggleShowInDrawer,
        cardTestTag = "aura_show_in_drawer_card",
        switchTestTag = "aura_show_in_drawer_switch",
    )

    SettingsToggleCard(
        title = stringResource(R.string.aura_pulse_title),
        description = stringResource(R.string.aura_pulse_desc),
        icon = Icons.Rounded.Animation,
        checked = auraSettings.pulseEnabled,
        onCheckedChange = onTogglePulseEnabled,
        cardTestTag = "aura_pulse_enabled_card",
        switchTestTag = "aura_pulse_enabled_switch",
    )

    AuraNotificationAccessCard()
}

@Composable
private fun AuraLivePreviewCard(
    auraSettings: AuraSettings,
    previewShape: Shape,
) {
    var previewState by remember { mutableStateOf(AuraVisualState.NOTIFICATION) }
    val simulatedIconColor = Color(0xFF4285F4)
    val effectiveVisualState = if (auraSettings.enabled) previewState else AuraVisualState.NONE
    val resolvedColor = resolveAuraColor(
        auraState = effectiveVisualState,
        colorMode = auraSettings.colorMode,
        primaryColor = MaterialTheme.colorScheme.primary,
        secondaryColor = MaterialTheme.colorScheme.secondary,
        tertiaryColor = MaterialTheme.colorScheme.tertiary,
        priorityAccentColor = MaterialTheme.colorScheme.tertiary,
        appIconDominantColor = simulatedIconColor,
    )

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("aura_live_preview_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SettingsIconBadge(Icons.Rounded.AutoAwesome)
                Text(
                    text = stringResource(R.string.aura_preview_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .notificationAura(
                        auraState = effectiveVisualState,
                        notificationCount = if (previewState == AuraVisualState.PRIORITY) 3 else 1,
                        shape = previewShape,
                        color = resolvedColor,
                        style = auraSettings.style,
                        animatePulse = auraSettings.pulseEnabled,
                    )
                    .clip(previewShape)
                    .background(simulatedIconColor)
                    .testTag("aura_preview_icon_sample"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (previewState == AuraVisualState.MEDIA) {
                        Icons.Rounded.MusicNote
                    } else {
                        Icons.Rounded.NotificationsActive
                    },
                    contentDescription = stringResource(R.string.aura_preview_title),
                    tint = Color.White,
                    modifier = Modifier.size(30.dp),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val previewChips = listOf(
                    Triple(
                        AuraVisualState.NOTIFICATION,
                        stringResource(R.string.aura_preview_state_notification),
                        "aura_preview_chip_notification",
                    ),
                    Triple(
                        AuraVisualState.PRIORITY,
                        stringResource(R.string.aura_preview_state_priority),
                        "aura_preview_chip_priority",
                    ),
                    Triple(
                        AuraVisualState.MEDIA,
                        stringResource(R.string.aura_preview_state_media),
                        "aura_preview_chip_media",
                    ),
                )
                previewChips.forEach { (state, label, tag) ->
                    val isSelected = previewState == state
                    Surface(
                        onClick = { previewState = state },
                        shape = RoundedCornerShape(18.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .semantics {
                                selected = isSelected
                                role = Role.RadioButton
                            }
                            .testTag(tag),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuraStyleSelectorCard(
    currentStyle: AuraStyle,
    onSelectStyle: (AuraStyle) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("aura_style_card"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val options = listOf(
                Triple(
                    AuraStyle.SOFT,
                    stringResource(R.string.aura_style_soft_title),
                    stringResource(R.string.aura_style_soft_desc),
                ),
                Triple(
                    AuraStyle.CRISP,
                    stringResource(R.string.aura_style_crisp_title),
                    stringResource(R.string.aura_style_crisp_desc),
                ),
            )
            options.forEach { (style, title, desc) ->
                val isSelected = currentStyle == style
                val tag = if (style == AuraStyle.SOFT) "aura_style_soft_option" else "aura_style_crisp_option"
                Surface(
                    onClick = { onSelectStyle(style) },
                    shape = RoundedCornerShape(20.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    border = if (isSelected) {
                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    } else {
                        null
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .heightIn(min = 96.dp)
                        .semantics {
                            selected = isSelected
                            role = Role.RadioButton
                        }
                        .testTag(tag),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = stringResource(R.string.mode_active_badge),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(18.dp),
                            )
                        }
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(end = 20.dp),
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuraColorModeSelectorCard(
    currentColorMode: AuraColorMode,
    onSelectColorMode: (AuraColorMode) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("aura_color_mode_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val options = listOf(
                Triple(
                    AuraColorMode.MONET,
                    stringResource(R.string.aura_color_monet_title),
                    stringResource(R.string.aura_color_monet_desc),
                ),
                Triple(
                    AuraColorMode.APP_ICON,
                    stringResource(R.string.aura_color_app_icon_title),
                    stringResource(R.string.aura_color_app_icon_desc),
                ),
                Triple(
                    AuraColorMode.PRIORITY,
                    stringResource(R.string.aura_color_priority_title),
                    stringResource(R.string.aura_color_priority_desc),
                ),
            )
            options.forEachIndexed { idx, (mode, title, desc) ->
                val isSelected = currentColorMode == mode
                val tag = when (mode) {
                    AuraColorMode.MONET -> "aura_color_monet_option"
                    AuraColorMode.APP_ICON -> "aura_color_app_icon_option"
                    AuraColorMode.PRIORITY -> "aura_color_priority_option"
                }
                val swatchColor = when (mode) {
                    AuraColorMode.MONET -> MaterialTheme.colorScheme.primary
                    AuraColorMode.APP_ICON -> Color(0xFF4285F4)
                    AuraColorMode.PRIORITY -> MaterialTheme.colorScheme.tertiary
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                        )
                        .clickable { onSelectColorMode(mode) }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .semantics {
                            selected = isSelected
                            role = Role.RadioButton
                        }
                        .testTag(tag),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(swatchColor),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = stringResource(R.string.mode_active_badge),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.ColorLens,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                if (idx < options.lastIndex) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                    )
                }
            }
        }
    }
}

@Composable
private fun AuraNotificationAccessCard() {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasNotificationAccess by remember(context) {
        mutableStateOf(AuraNotificationListenerService.isNotificationAccessEnabled(context))
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationAccess = AuraNotificationListenerService.isNotificationAccessEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("aura_notification_access_card"),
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
                SettingsIconBadge(
                    icon = if (hasNotificationAccess) {
                        Icons.Rounded.CheckCircle
                    } else {
                        Icons.Rounded.NotificationsActive
                    },
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.aura_notification_access_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(
                            if (hasNotificationAccess) {
                                R.string.aura_notification_access_status_granted
                            } else {
                                R.string.aura_notification_access_status_required
                            },
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (hasNotificationAccess) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.tertiary
                        },
                    )
                }
            }

            Text(
                text = stringResource(
                    if (hasNotificationAccess) {
                        R.string.aura_notification_access_desc_granted
                    } else {
                        R.string.aura_notification_access_desc_required
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            val onOpenSettingsClick = {
                RepixelHaptics.performSubtleTick(view, haptic)
                AuraNotificationListenerService.openNotificationAccessSettings(context)
                Unit
            }

            if (hasNotificationAccess) {
                FilledTonalButton(
                    onClick = onOpenSettingsClick,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("aura_notification_access_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.aura_notification_access_button_manage),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Button(
                    onClick = onOpenSettingsClick,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("aura_notification_access_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.aura_notification_access_button_grant),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
