package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppIconSizeOption
import com.example.model.AppInfo
import com.example.model.HomeGridSize
import com.example.model.InvocationHaloStyle
import com.example.model.LauncherMode
import com.example.model.ProcessedAppIcon
import com.example.model.SearchSpherePosition
import com.example.model.ThemeMode
import com.example.ui.util.HapticsHelper
import com.example.ui.util.RepixelHaptics

enum class SettingsRoute {
    MAIN,
    LAYOUT,
    ICONS_APPEARANCE,
    DOCK_SEARCH,
    FREEFORM,
    FREEFORM_APP_SELECTOR,
    PIXEL_EDGE,
    SYSTEM,
}

@Composable
fun SettingsScreen(
    currentMode: LauncherMode,
    currentGridSize: HomeGridSize,
    currentIconSizeOption: AppIconSizeOption,
    showHomeAppLabels: Boolean,
    showDockBackground: Boolean,
    currentSearchSpherePosition: SearchSpherePosition,
    hapticsEnabled: Boolean,
    pixelEdgeEnabled: Boolean,
    currentThemeMode: ThemeMode,
    dynamicColorEnabled: Boolean,
    isDefaultLauncher: Boolean,
    dockCount: Int,
    onSelectMode: (LauncherMode) -> Unit,
    onSelectGridSize: (HomeGridSize) -> Unit,
    onSelectIconSize: (AppIconSizeOption) -> Unit,
    onToggleShowHomeLabels: (Boolean) -> Unit,
    onToggleShowDockBackground: (Boolean) -> Unit,
    onSelectSearchSpherePosition: (SearchSpherePosition) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onTogglePixelEdge: (Boolean) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onOpenDefaultLauncherSettings: () -> Unit,
    onResetDock: () -> Unit,
    onBack: () -> Unit,
    invocationHaloEnabled: Boolean = false,
    invocationHaloStyle: InvocationHaloStyle = InvocationHaloStyle.MONET,
    onToggleInvocationHalo: (Boolean) -> Unit = {},
    onSelectInvocationHaloStyle: (InvocationHaloStyle) -> Unit = {},
    allApps: List<AppInfo> = emptyList(),
    freeformLaunchEnabled: Boolean = false,
    freeformFallbackToNormal: Boolean = true,
    freeformSelectedPackages: Set<String> = emptySet(),
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon? = { null },
    getCachedIcon: (AppInfo) -> ProcessedAppIcon? = { null },
    onToggleFreeformLaunch: (Boolean) -> Unit = {},
    onToggleFreeformFallback: (Boolean) -> Unit = {},
    onToggleFreeformPackage: (String) -> Unit = {},
    onClearFreeformPackages: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var currentRoute by rememberSaveable { mutableStateOf(SettingsRoute.MAIN) }
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current

    val handleBack: () -> Unit = {
        RepixelHaptics.performSubtleTick(view, haptic)
        when (currentRoute) {
            SettingsRoute.MAIN -> onBack()
            SettingsRoute.FREEFORM_APP_SELECTOR -> currentRoute = SettingsRoute.FREEFORM
            else -> currentRoute = SettingsRoute.MAIN
        }
    }

    BackHandler(enabled = true) {
        handleBack()
    }

    val topBarTitle = when (currentRoute) {
        SettingsRoute.MAIN -> stringResource(R.string.settings_title)
        SettingsRoute.LAYOUT -> stringResource(R.string.settings_category_layout_title)
        SettingsRoute.ICONS_APPEARANCE -> stringResource(R.string.settings_category_icons_title)
        SettingsRoute.DOCK_SEARCH -> stringResource(R.string.settings_category_dock_search_title)
        SettingsRoute.FREEFORM -> stringResource(R.string.settings_category_freeform_title)
        SettingsRoute.FREEFORM_APP_SELECTOR -> stringResource(R.string.freeform_selector_title)
        SettingsRoute.PIXEL_EDGE -> stringResource(R.string.settings_category_pixel_edge_title)
        SettingsRoute.SYSTEM -> stringResource(R.string.settings_category_system_title)
    }

    val topBarSubtitle = if (currentRoute == SettingsRoute.MAIN) {
        stringResource(R.string.settings_subtitle)
    } else {
        null
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("settings_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SettingsTopBar(
            title = topBarTitle,
            subtitle = topBarSubtitle,
            onBack = handleBack,
        )

        AnimatedContent(
            targetState = currentRoute,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            transitionSpec = {
                val forward = targetState != SettingsRoute.MAIN &&
                    !(initialState == SettingsRoute.FREEFORM_APP_SELECTOR && targetState == SettingsRoute.FREEFORM)
                if (forward) {
                    (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { it / 6 }) togetherWith
                        (fadeOut(tween(150)) + slideOutHorizontally(tween(180)) { -it / 10 })
                } else {
                    (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { -it / 10 }) togetherWith
                        (fadeOut(tween(150)) + slideOutHorizontally(tween(180)) { it / 6 })
                }
            },
            label = "settings_route_transition",
        ) { route ->
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                if (route == SettingsRoute.FREEFORM_APP_SELECTOR) {
                    FreeformAppSelectorContent(
                        allApps = allApps,
                        selectedPackages = freeformSelectedPackages,
                        loadIcon = loadIcon,
                        getCachedIcon = getCachedIcon,
                        onTogglePackage = { pkg ->
                            RepixelHaptics.performSubtleTick(view, haptic)
                            onToggleFreeformPackage(pkg)
                        },
                        onClearAll = {
                            RepixelHaptics.performModeSwitch(view, haptic)
                            onClearFreeformPackages()
                        },
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxSize()
                            .padding(top = 6.dp),
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp)
                            .padding(top = 6.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        when (route) {
                        SettingsRoute.MAIN -> {
                            SettingsMainMenu(
                                pixelEdgeEnabled = pixelEdgeEnabled,
                                onTogglePixelEdge = { enabled ->
                                    if (pixelEdgeEnabled != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onTogglePixelEdge(enabled)
                                    }
                                },
                                onNavigate = { target ->
                                    RepixelHaptics.performSubtleTick(view, haptic)
                                    currentRoute = target
                                },
                            )
                        }

                        SettingsRoute.LAYOUT -> {
                            LayoutSettingsContent(
                                currentMode = currentMode,
                                currentGridSize = currentGridSize,
                                onSelectMode = { mode ->
                                    if (currentMode != mode) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onSelectMode(mode)
                                    }
                                },
                                onSelectGridSize = { grid ->
                                    if (currentGridSize != grid) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onSelectGridSize(grid)
                                    }
                                },
                            )
                        }

                        SettingsRoute.ICONS_APPEARANCE -> {
                            IconsAppearanceSettingsContent(
                                currentIconSizeOption = currentIconSizeOption,
                                showHomeAppLabels = showHomeAppLabels,
                                currentThemeMode = currentThemeMode,
                                dynamicColorEnabled = dynamicColorEnabled,
                                onSelectIconSize = { size ->
                                    if (currentIconSizeOption != size) {
                                        HapticsHelper.playSubtleTick(view, haptic)
                                        onSelectIconSize(size)
                                    }
                                },
                                onToggleShowHomeLabels = { enabled ->
                                    if (showHomeAppLabels != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onToggleShowHomeLabels(enabled)
                                    }
                                },
                                onSelectThemeMode = { themeMode ->
                                    if (currentThemeMode != themeMode) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onSelectThemeMode(themeMode)
                                    }
                                },
                                onToggleDynamicColor = { enabled ->
                                    if (dynamicColorEnabled != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onToggleDynamicColor(enabled)
                                    }
                                },
                            )
                        }

                        SettingsRoute.DOCK_SEARCH -> {
                            DockSearchSettingsContent(
                                showDockBackground = showDockBackground,
                                currentSearchSpherePosition = currentSearchSpherePosition,
                                invocationHaloEnabled = invocationHaloEnabled,
                                invocationHaloStyle = invocationHaloStyle,
                                dockCount = dockCount,
                                onToggleShowDockBackground = { enabled ->
                                    if (showDockBackground != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onToggleShowDockBackground(enabled)
                                    }
                                },
                                onSelectSearchSpherePosition = { pos ->
                                    if (currentSearchSpherePosition != pos) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onSelectSearchSpherePosition(pos)
                                    }
                                },
                                onToggleInvocationHalo = { enabled ->
                                    if (invocationHaloEnabled != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onToggleInvocationHalo(enabled)
                                    }
                                },
                                onSelectInvocationHaloStyle = { style ->
                                    if (invocationHaloStyle != style) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onSelectInvocationHaloStyle(style)
                                    }
                                },
                                onResetDock = {
                                    RepixelHaptics.performModeSwitch(view, haptic)
                                    onResetDock()
                                },
                            )
                        }

                        SettingsRoute.FREEFORM -> {
                            val uniqueInstalledPackages = allApps.mapTo(mutableSetOf()) { it.packageName }
                            val selectedInstalledCount = if (uniqueInstalledPackages.isEmpty()) {
                                freeformSelectedPackages.size
                            } else {
                                freeformSelectedPackages.count { it in uniqueInstalledPackages }
                            }
                            FreeformSettingsContent(
                                freeformLaunchEnabled = freeformLaunchEnabled,
                                freeformFallbackToNormal = freeformFallbackToNormal,
                                selectedAppsCount = selectedInstalledCount,
                                onToggleFreeformLaunch = { enabled ->
                                    if (freeformLaunchEnabled != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onToggleFreeformLaunch(enabled)
                                    }
                                },
                                onToggleFreeformFallback = { enabled ->
                                    if (freeformFallbackToNormal != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onToggleFreeformFallback(enabled)
                                    }
                                },
                                onOpenAppSelector = {
                                    RepixelHaptics.performSubtleTick(view, haptic)
                                    currentRoute = SettingsRoute.FREEFORM_APP_SELECTOR
                                },
                            )
                        }

                        SettingsRoute.FREEFORM_APP_SELECTOR -> Unit

                        SettingsRoute.PIXEL_EDGE -> {
                            PixelEdgeSettingsContent(
                                pixelEdgeEnabled = pixelEdgeEnabled,
                                onTogglePixelEdge = { enabled ->
                                    if (pixelEdgeEnabled != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onTogglePixelEdge(enabled)
                                    }
                                },
                            )
                        }

                        SettingsRoute.SYSTEM -> {
                            SystemSettingsContent(
                                hapticsEnabled = hapticsEnabled,
                                isDefaultLauncher = isDefaultLauncher,
                                onToggleHaptics = { enabled ->
                                    HapticsHelper.isEnabled = enabled
                                    if (enabled) {
                                        HapticsHelper.playSubtleTick(view, haptic)
                                    }
                                    onToggleHaptics(enabled)
                                },
                                onOpenDefaultLauncherSettings = {
                                    RepixelHaptics.performSubtleTick(view, haptic)
                                    onOpenDefaultLauncherSettings()
                                },
                            )
                        }
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTopBar(
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("settings_back_button"),
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.cd_navigate_back),
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SettingsMainMenu(
    pixelEdgeEnabled: Boolean,
    onTogglePixelEdge: (Boolean) -> Unit,
    onNavigate: (SettingsRoute) -> Unit,
) {
    SettingsCategoryCard(
        title = stringResource(R.string.settings_category_layout_title),
        subtitle = stringResource(R.string.settings_category_layout_desc),
        icon = Icons.Rounded.GridView,
        onClick = { onNavigate(SettingsRoute.LAYOUT) },
        testTag = "settings_category_layout",
    )

    SettingsCategoryCard(
        title = stringResource(R.string.settings_category_icons_title),
        subtitle = stringResource(R.string.settings_category_icons_desc),
        icon = Icons.Rounded.Palette,
        onClick = { onNavigate(SettingsRoute.ICONS_APPEARANCE) },
        testTag = "settings_category_icons",
    )

    SettingsCategoryCard(
        title = stringResource(R.string.settings_category_dock_search_title),
        subtitle = stringResource(R.string.settings_category_dock_search_desc),
        icon = Icons.Rounded.Layers,
        onClick = { onNavigate(SettingsRoute.DOCK_SEARCH) },
        testTag = "settings_category_dock_search",
    )

    SettingsCategoryCard(
        title = stringResource(R.string.settings_category_freeform_title),
        subtitle = stringResource(R.string.settings_category_freeform_desc),
        icon = Icons.Rounded.PictureInPictureAlt,
        onClick = { onNavigate(SettingsRoute.FREEFORM) },
        testTag = "settings_category_freeform",
    )

    val pixelEdgeTitle = stringResource(R.string.settings_category_pixel_edge_title)
    SettingsCategoryCard(
        title = pixelEdgeTitle,
        subtitle = stringResource(R.string.settings_category_pixel_edge_desc),
        icon = Icons.AutoMirrored.Rounded.ViewSidebar,
        onClick = { onNavigate(SettingsRoute.PIXEL_EDGE) },
        testTag = "settings_category_pixel_edge",
        badgeText = stringResource(R.string.pixel_edge_preview_badge),
        badgeTestTag = "pixel_edge_coming_soon_badge",
        trailingContent = {
            Switch(
                checked = false,
                onCheckedChange = {},
                enabled = false,
                modifier = Modifier
                    .semantics { contentDescription = pixelEdgeTitle }
                    .testTag("pixel_edge_quick_switch"),
                colors = SwitchDefaults.colors(
                    disabledUncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    disabledUncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
                    disabledUncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                ),
            )
        },
    )

    SettingsCategoryCard(
        title = stringResource(R.string.settings_category_system_title),
        subtitle = stringResource(R.string.settings_category_system_desc),
        icon = Icons.Rounded.Settings,
        onClick = { onNavigate(SettingsRoute.SYSTEM) },
        testTag = "settings_category_system",
    )

    Spacer(modifier = Modifier.size(4.dp))

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.TouchApp,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = stringResource(R.string.settings_gesture_tip),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingsCategoryCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    badgeText: String? = null,
    badgeTestTag: String? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val openCd = stringResource(R.string.cd_open_category, title)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = openCd }
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(46.dp),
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

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (badgeText != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = if (badgeTestTag != null) {
                                Modifier.testTag(badgeTestTag)
                            } else {
                                Modifier
                            },
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (trailingContent != null) {
                trailingContent()
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
