package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.automirrored.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.model.AppIconSizeOption
import com.example.model.HomeGridSize
import com.example.model.LauncherMode
import com.example.model.SearchSpherePosition
import com.example.model.ThemeMode
import kotlin.math.roundToInt

@Composable
internal fun LayoutSettingsContent(
    currentMode: LauncherMode,
    currentGridSize: HomeGridSize,
    onSelectMode: (LauncherMode) -> Unit,
    onSelectGridSize: (HomeGridSize) -> Unit,
) {
    SettingsSectionLabel(stringResource(R.string.settings_section_home_mode))

    LauncherModeCard(
        title = stringResource(R.string.mode_app_drawer_title),
        description = stringResource(R.string.mode_app_drawer_desc),
        icon = Icons.Rounded.Apps,
        selected = currentMode == LauncherMode.APP_DRAWER,
        onClick = { onSelectMode(LauncherMode.APP_DRAWER) },
        testTag = "mode_app_drawer_card",
    )

    LauncherModeCard(
        title = stringResource(R.string.mode_home_only_title),
        description = stringResource(R.string.mode_home_only_desc),
        icon = Icons.Rounded.ViewCarousel,
        selected = currentMode == LauncherMode.HOME_ONLY,
        onClick = { onSelectMode(LauncherMode.HOME_ONLY) },
        testTag = "mode_home_only_card",
    )

    Spacer(modifier = Modifier.height(4.dp))
    SettingsSectionLabel(stringResource(R.string.settings_section_grid))

    HomeGridSelectorCard(
        currentGridSize = currentGridSize,
        onSelectGridSize = onSelectGridSize,
    )
}

@Composable
internal fun IconsAppearanceSettingsContent(
    currentIconSizeOption: AppIconSizeOption,
    showHomeAppLabels: Boolean,
    currentThemeMode: ThemeMode,
    dynamicColorEnabled: Boolean,
    onSelectIconSize: (AppIconSizeOption) -> Unit,
    onToggleShowHomeLabels: (Boolean) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
) {
    SettingsSectionLabel(stringResource(R.string.settings_section_icons))

    IconSizeSelectorCard(
        currentIconSizeOption = currentIconSizeOption,
        onSelectIconSize = onSelectIconSize,
    )

    SettingsToggleCard(
        title = stringResource(R.string.settings_show_home_labels_title),
        description = stringResource(R.string.settings_show_home_labels_desc),
        icon = Icons.AutoMirrored.Rounded.Label,
        checked = showHomeAppLabels,
        onCheckedChange = onToggleShowHomeLabels,
        cardTestTag = "show_home_labels_card",
        switchTestTag = "show_home_labels_switch",
    )

    Spacer(modifier = Modifier.height(4.dp))
    SettingsSectionLabel(stringResource(R.string.settings_section_appearance))

    ThemeModeSelectorCard(
        currentThemeMode = currentThemeMode,
        onSelectThemeMode = onSelectThemeMode,
    )

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        SettingsToggleCard(
            title = stringResource(R.string.settings_dynamic_color_title),
            description = stringResource(R.string.settings_dynamic_color_desc),
            icon = Icons.Rounded.ColorLens,
            checked = dynamicColorEnabled,
            onCheckedChange = onToggleDynamicColor,
            cardTestTag = "dynamic_color_card",
            switchTestTag = "dynamic_color_switch",
        )
    }
}

@Composable
internal fun DockSearchSettingsContent(
    showDockBackground: Boolean,
    currentSearchSpherePosition: SearchSpherePosition,
    dockCount: Int,
    onToggleShowDockBackground: (Boolean) -> Unit,
    onSelectSearchSpherePosition: (SearchSpherePosition) -> Unit,
    onResetDock: () -> Unit,
) {
    SettingsSectionLabel(stringResource(R.string.settings_section_dock))

    SettingsToggleCard(
        title = stringResource(R.string.settings_show_dock_background_title),
        description = stringResource(R.string.settings_show_dock_background_desc),
        icon = Icons.Rounded.Layers,
        checked = showDockBackground,
        onCheckedChange = onToggleShowDockBackground,
        cardTestTag = "show_dock_background_card",
        switchTestTag = "show_dock_background_switch",
    )

    SearchSpherePositionSelectorCard(
        currentPosition = currentSearchSpherePosition,
        onSelectPosition = onSelectSearchSpherePosition,
    )

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_dock_desc, dockCount),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = onResetDock,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("reset_dock_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = stringResource(R.string.reset_dock_button),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
internal fun PixelEdgeSettingsContent(
    pixelEdgeEnabled: Boolean,
    onTogglePixelEdge: (Boolean) -> Unit,
) {
    SettingsToggleCard(
        title = stringResource(R.string.pixel_edge_enable_title),
        description = stringResource(R.string.pixel_edge_enable_desc),
        icon = Icons.AutoMirrored.Rounded.ViewSidebar,
        checked = pixelEdgeEnabled,
        onCheckedChange = onTogglePixelEdge,
        cardTestTag = "pixel_edge_enable_card",
        switchTestTag = "pixel_edge_enable_switch",
    )

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pixel_edge_placeholder_card"),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = stringResource(R.string.pixel_edge_preview_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.pixel_edge_placeholder_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.pixel_edge_placeholder_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            PlaceholderInfoRow(
                icon = Icons.Rounded.Tune,
                title = stringResource(R.string.pixel_edge_position_title),
                description = stringResource(R.string.pixel_edge_position_desc),
            )
            PlaceholderInfoRow(
                icon = Icons.Rounded.Apps,
                title = stringResource(R.string.pixel_edge_apps_title),
                description = stringResource(R.string.pixel_edge_apps_desc),
            )
            PlaceholderInfoRow(
                icon = Icons.Rounded.Security,
                title = stringResource(R.string.pixel_edge_permissions_title),
                description = stringResource(R.string.pixel_edge_permissions_desc),
            )
        }
    }
}

@Composable
internal fun SystemSettingsContent(
    hapticsEnabled: Boolean,
    isDefaultLauncher: Boolean,
    onToggleHaptics: (Boolean) -> Unit,
    onOpenDefaultLauncherSettings: () -> Unit,
) {
    SettingsSectionLabel(stringResource(R.string.settings_section_system))

    SettingsToggleCard(
        title = stringResource(R.string.settings_haptics_title),
        description = stringResource(R.string.settings_haptics_desc),
        icon = Icons.Rounded.Vibration,
        checked = hapticsEnabled,
        onCheckedChange = onToggleHaptics,
        cardTestTag = "haptics_enabled_card",
        switchTestTag = "haptics_enabled_switch",
    )

    DefaultLauncherCard(
        isDefaultLauncher = isDefaultLauncher,
        onOpenDefaultLauncherSettings = onOpenDefaultLauncherSettings,
    )

    Spacer(modifier = Modifier.height(4.dp))
    SettingsSectionLabel(stringResource(R.string.settings_section_about))

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("about_repixel_card"),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SettingsIconBadge(Icons.Rounded.Info)
                Column {
                    Text(
                        text = stringResource(R.string.about_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.about_version_label, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = stringResource(R.string.about_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 6.dp, top = 2.dp),
    )
}

@Composable
private fun SettingsIconBadge(icon: ImageVector) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.size(44.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun SettingsToggleCard(
    title: String,
    description: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    cardTestTag: String,
    switchTestTag: String,
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(cardTestTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SettingsIconBadge(icon)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(switchTestTag),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    uncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
            )
        }
    }
}

@Composable
private fun HomeGridSelectorCard(
    currentGridSize: HomeGridSize,
    onSelectGridSize: (HomeGridSize) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SettingsIconBadge(Icons.Rounded.GridView)
                Text(
                    text = stringResource(R.string.settings_grid_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val options = listOf(
                    Triple(HomeGridSize.GRID_4X6, stringResource(R.string.grid_4x6_label), "grid_4x6_option"),
                    Triple(HomeGridSize.GRID_4X7, stringResource(R.string.grid_4x7_label), "grid_4x7_option"),
                    Triple(HomeGridSize.GRID_5X6, stringResource(R.string.grid_5x6_label), "grid_5x6_option"),
                )

                options.forEach { (grid, label, tag) ->
                    val selected = currentGridSize == grid
                    Surface(
                        onClick = { onSelectGridSize(grid) },
                        shape = RoundedCornerShape(22.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag(tag),
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IconSizeSelectorCard(
    currentIconSizeOption: AppIconSizeOption,
    onSelectIconSize: (AppIconSizeOption) -> Unit,
) {
    val options = listOf(
        Triple(AppIconSizeOption.SMALL, stringResource(R.string.icon_size_small_label), "icon_size_small_option"),
        Triple(AppIconSizeOption.MEDIUM, stringResource(R.string.icon_size_medium_label), "icon_size_medium_option"),
        Triple(AppIconSizeOption.LARGE, stringResource(R.string.icon_size_large_label), "icon_size_large_option"),
    )
    val currentLabel = options.first { it.first == currentIconSizeOption }.second
    val sliderCd = "${stringResource(R.string.settings_icon_size_title)}: $currentLabel"

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SettingsIconBadge(Icons.Rounded.PhotoSizeSelectLarge)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_icon_size_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_icon_size_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Slider(
                value = currentIconSizeOption.ordinal.toFloat(),
                onValueChange = { rawValue ->
                    val stepIndex = rawValue.roundToInt().coerceIn(0, AppIconSizeOption.entries.lastIndex)
                    val newOption = AppIconSizeOption.entries[stepIndex]
                    if (newOption != currentIconSizeOption) {
                        onSelectIconSize(newOption)
                    }
                },
                valueRange = 0f..2f,
                steps = 1,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    activeTickColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                    inactiveTickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = sliderCd }
                    .testTag("icon_size_slider"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                options.forEachIndexed { index, (option, label, tag) ->
                    val selected = currentIconSizeOption == option
                    val stepAlignment = when (index) {
                        0 -> Alignment.CenterStart
                        1 -> Alignment.Center
                        else -> Alignment.CenterEnd
                    }
                    val textAlign = when (index) {
                        0 -> TextAlign.Start
                        1 -> TextAlign.Center
                        else -> TextAlign.End
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectIconSize(option) }
                            .padding(horizontal = 8.dp)
                            .testTag(tag),
                        contentAlignment = stepAlignment,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            textAlign = textAlign,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeModeSelectorCard(
    currentThemeMode: ThemeMode,
    onSelectThemeMode: (ThemeMode) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SettingsIconBadge(Icons.Rounded.DarkMode)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_theme_mode_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_theme_mode_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val options = listOf(
                    Triple(ThemeMode.SYSTEM, stringResource(R.string.theme_mode_system), "theme_mode_system_option"),
                    Triple(ThemeMode.LIGHT, stringResource(R.string.theme_mode_light), "theme_mode_light_option"),
                    Triple(ThemeMode.DARK, stringResource(R.string.theme_mode_dark), "theme_mode_dark_option"),
                )
                options.forEach { (mode, label, tag) ->
                    val selected = currentThemeMode == mode
                    Surface(
                        onClick = { onSelectThemeMode(mode) },
                        shape = RoundedCornerShape(22.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag(tag),
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSpherePositionSelectorCard(
    currentPosition: SearchSpherePosition,
    onSelectPosition: (SearchSpherePosition) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SettingsIconBadge(Icons.Rounded.Search)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_search_sphere_position_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_search_sphere_position_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val options = listOf(
                    Triple(SearchSpherePosition.LEFT, stringResource(R.string.search_sphere_left), "search_sphere_left_option"),
                    Triple(SearchSpherePosition.RIGHT, stringResource(R.string.search_sphere_right), "search_sphere_right_option"),
                )
                options.forEach { (position, label, tag) ->
                    val selected = currentPosition == position
                    Surface(
                        onClick = { onSelectPosition(position) },
                        shape = RoundedCornerShape(22.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag(tag),
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DefaultLauncherCard(
    isDefaultLauncher: Boolean,
    onOpenDefaultLauncherSettings: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    SettingsIconBadge(Icons.Rounded.Home)
                    Text(
                        text = stringResource(R.string.default_launcher_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isDefaultLauncher) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                ) {
                    Text(
                        text = stringResource(
                            if (isDefaultLauncher) {
                                R.string.default_launcher_badge_active
                            } else {
                                R.string.default_launcher_badge_inactive
                            }
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isDefaultLauncher) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            Text(
                text = stringResource(
                    if (isDefaultLauncher) {
                        R.string.default_launcher_is_default
                    } else {
                        R.string.default_launcher_not_default
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Button(
                onClick = onOpenDefaultLauncherSettings,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("default_launcher_button"),
            ) {
                Text(
                    text = stringResource(R.string.default_launcher_button),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun LauncherModeCard(
    title: String,
    description: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val secondaryColor = if (selected) {
        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(28.dp),
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = contentColor,
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = stringResource(R.string.mode_active_badge),
                            tint = contentColor,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondaryColor,
                )
            }
        }
    }
}

@Composable
private fun PlaceholderInfoRow(
    icon: ImageVector,
    title: String,
    description: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsIconBadge(icon)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
