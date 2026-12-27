package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.automirrored.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.WallpaperAccessState
import com.example.data.WallpaperBlurCache
import com.example.model.AppIconSizeOption
import com.example.model.AppInfo
import com.example.model.HomeGridSize
import com.example.model.IconBevelStrength
import com.example.model.IconShape
import com.example.model.InvocationHaloStyle
import com.example.model.LauncherMode
import com.example.model.ProcessedAppIcon
import com.example.model.ReiCategoryRule
import com.example.model.ReiCategoryShapesConfig
import com.example.model.SearchSpherePosition
import com.example.model.ThemeMode
import com.example.ui.components.AnimatedExpressiveMorphBadge
import com.example.ui.components.LocalIconBevelDarkTheme
import com.example.ui.components.iconBevelOverlay
import com.example.ui.components.rei.BaseShapePicker
import com.example.ui.components.rei.ReiAccentShapesPicker
import com.example.ui.components.rei.ReiCategoryShapesExpandableSection
import com.example.ui.components.rei.ResetCustomShapesRow
import com.example.ui.theme.HaloVibrantAzure
import com.example.ui.theme.HaloVibrantCyan
import com.example.ui.theme.HaloVibrantLavender
import com.example.ui.theme.HaloVibrantPeriwinkle
import kotlin.math.roundToInt

@Composable
internal fun LayoutSettingsContent(
    currentMode: LauncherMode,
    currentGridSize: HomeGridSize,
    onSelectMode: (LauncherMode) -> Unit,
    onSelectGridSize: (HomeGridSize) -> Unit,
) {
    SettingsSectionLabel(stringResource(R.string.settings_section_home_mode))

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LauncherModeCard(
                title = stringResource(R.string.mode_app_drawer_title),
                icon = Icons.Rounded.Apps,
                selected = currentMode == LauncherMode.APP_DRAWER,
                onClick = { onSelectMode(LauncherMode.APP_DRAWER) },
                testTag = "mode_app_drawer_card",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )

            LauncherModeCard(
                title = stringResource(R.string.mode_home_only_title),
                icon = Icons.Rounded.ViewCarousel,
                selected = currentMode == LauncherMode.HOME_ONLY,
                onClick = { onSelectMode(LauncherMode.HOME_ONLY) },
                testTag = "mode_home_only_card",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        LauncherModeDescriptionCard(currentMode = currentMode)
    }

    Spacer(modifier = Modifier.height(4.dp))
    SettingsSectionLabel(stringResource(R.string.settings_section_grid))

    HomeGridSelectorCard(
        currentGridSize = currentGridSize,
        onSelectGridSize = onSelectGridSize,
    )
}

@Composable
internal fun IconsAppearanceSettingsContent(
    currentMode: LauncherMode = LauncherMode.APP_DRAWER,
    currentIconSizeOption: AppIconSizeOption,
    showHomeAppLabels: Boolean,
    showDrawerAppLabels: Boolean = true,
    enhancedIconsEnabled: Boolean,
    themedIconsEnabled: Boolean = false,
    currentBevelStrength: IconBevelStrength,
    bevelSoftGlowEnabled: Boolean,
    currentThemeMode: ThemeMode,
    dynamicColorEnabled: Boolean,
    wallpaperAccessState: WallpaperAccessState = WallpaperAccessState.PERMISSION_REQUIRED,
    realBlurEnabled: Boolean = false,
    hasBlurWallpaperFile: Boolean = false,
    isBlurWallpaperOutdated: Boolean = false,
    blurGlobalWallpaperInDrawerMode: Boolean = false,
    onSelectIconSize: (AppIconSizeOption) -> Unit,
    onToggleShowHomeLabels: (Boolean) -> Unit,
    onToggleShowDrawerLabels: (Boolean) -> Unit = {},
    onToggleEnhancedIcons: (Boolean) -> Unit,
    onToggleThemedIcons: (Boolean) -> Unit = {},
    onSelectBevelStrength: (IconBevelStrength) -> Unit,
    onToggleBevelSoftGlow: (Boolean) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onWallpaperPermissionGranted: () -> Unit = {},
    onToggleRealBlur: (Boolean) -> Unit = {},
    onToggleBlurGlobalWallpaperInDrawerMode: (Boolean) -> Unit = {},
    onStartCaptureBlurWallpaper: () -> Unit = {},
    onBlurPermissionDenied: () -> Unit = {},
    onDismissBlurWallpaperOutdated: () -> Unit = {},
    isReiEnabled: Boolean = true,
    onToggleRei: (Boolean) -> Unit = {},
    onShuffleReiSeed: () -> Unit = {},
    reiBaseShape: IconShape = IconShape.CIRCLE,
    onSelectReiBaseShape: (IconShape) -> Unit = {},
    reiEnabledAccentShapes: Set<IconShape> = IconShape.entries.filterTo(LinkedHashSet()) { it != reiBaseShape },
    onToggleReiAccentShape: (IconShape) -> Unit = {},
    customShapesCount: Int = 0,
    onResetCustomShapes: () -> Unit = {},
    isDrawerIconMorphEnabled: Boolean = true,
    onToggleDrawerIconMorph: (Boolean) -> Unit = {},
    reiCategoryShapesEnabled: Boolean = false,
    onToggleReiCategoryShapes: (Boolean) -> Unit = {},
    onToggleReiCategoryRuleEnabled: (String, Boolean) -> Unit = { _, _ -> },
    reiCategoryShapesConfig: ReiCategoryShapesConfig = ReiCategoryShapesConfig(),
    allApps: List<AppInfo> = emptyList(),
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon? = { null },
    getCachedIcon: (AppInfo) -> ProcessedAppIcon? = { null },
    onSaveReiCategoryRule: (ReiCategoryRule) -> Unit = {},
    onDeleteReiCategoryRule: (String) -> Unit = {},
    reiShapePhysicsEnabled: Boolean = false,
    onToggleReiShapePhysics: (Boolean) -> Unit = {},
) {
    SettingsSectionLabel(stringResource(R.string.settings_section_icons))

    BaseShapeSettingsCard(
        baseShape = reiBaseShape,
        onSelectBaseShape = onSelectReiBaseShape,
        customShapesCount = customShapesCount,
        isReiEnabled = isReiEnabled,
        onResetCustomShapes = onResetCustomShapes,
    )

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

    SettingsToggleCard(
        title = stringResource(R.string.settings_show_drawer_labels_title),
        description = stringResource(R.string.settings_show_drawer_labels_desc),
        icon = Icons.AutoMirrored.Rounded.Label,
        checked = showDrawerAppLabels,
        onCheckedChange = onToggleShowDrawerLabels,
        cardTestTag = "show_drawer_labels_card",
        switchTestTag = "show_drawer_labels_switch",
    )

    EnhancedIconsCard(
        enabled = enhancedIconsEnabled,
        currentBevelStrength = currentBevelStrength,
        bevelSoftGlowEnabled = bevelSoftGlowEnabled,
        onToggleEnabled = onToggleEnhancedIcons,
        onSelectBevelStrength = onSelectBevelStrength,
        onToggleBevelSoftGlow = onToggleBevelSoftGlow,
    )

    SettingsToggleCard(
        title = stringResource(R.string.settings_themed_icons_title),
        description = stringResource(R.string.settings_themed_icons_desc),
        icon = Icons.Rounded.ColorLens,
        checked = themedIconsEnabled,
        onCheckedChange = onToggleThemedIcons,
        cardTestTag = "themed_icons_card",
        switchTestTag = "themed_icons_switch",
    )

    Spacer(modifier = Modifier.height(4.dp))
    SettingsSectionLabel(stringResource(R.string.settings_section_icon_shapes))

    ReiSettingsCard(
        isReiEnabled = isReiEnabled,
        onToggleRei = onToggleRei,
        onShuffleReiSeed = onShuffleReiSeed,
        reiBaseShape = reiBaseShape,
        reiEnabledAccentShapes = reiEnabledAccentShapes,
        onToggleReiAccentShape = onToggleReiAccentShape,
        reiCategoryShapesEnabled = reiCategoryShapesEnabled,
        onToggleReiCategoryShapes = onToggleReiCategoryShapes,
        onToggleReiCategoryRuleEnabled = onToggleReiCategoryRuleEnabled,
        reiCategoryShapesConfig = reiCategoryShapesConfig,
        allApps = allApps,
        loadIcon = loadIcon,
        getCachedIcon = getCachedIcon,
        onSaveReiCategoryRule = onSaveReiCategoryRule,
        onDeleteReiCategoryRule = onDeleteReiCategoryRule,
        reiShapePhysicsEnabled = reiShapePhysicsEnabled,
        onToggleReiShapePhysics = onToggleReiShapePhysics,
    )

    SettingsToggleCard(
        title = stringResource(R.string.settings_drawer_icon_morph_title),
        description = stringResource(R.string.settings_drawer_icon_morph_desc),
        icon = Icons.Rounded.Animation,
        checked = isDrawerIconMorphEnabled,
        onCheckedChange = onToggleDrawerIconMorph,
        cardTestTag = "drawer_icon_morph_card",
        switchTestTag = "drawer_icon_morph_switch",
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

    WallpaperBlurFallbackCard(
        currentMode = currentMode,
        accessState = wallpaperAccessState,
        realBlurEnabled = realBlurEnabled,
        hasBlurWallpaperFile = hasBlurWallpaperFile,
        isBlurWallpaperOutdated = isBlurWallpaperOutdated,
        blurGlobalWallpaperInDrawerMode = blurGlobalWallpaperInDrawerMode,
        onPermissionGranted = onWallpaperPermissionGranted,
        onToggleRealBlur = onToggleRealBlur,
        onToggleBlurGlobalWallpaperInDrawerMode = onToggleBlurGlobalWallpaperInDrawerMode,
        onStartCaptureBlurWallpaper = onStartCaptureBlurWallpaper,
        onBlurPermissionDenied = onBlurPermissionDenied,
        onDismissBlurWallpaperOutdated = onDismissBlurWallpaperOutdated,
    )
}

@Composable
internal fun BlurWallpaperOutdatedBanner(
    onUpdateClick: () -> Unit,
    onDismissClick: () -> Unit,
    tagPrefix: String = "blur_outdated_settings",
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("${tagPrefix}_banner"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Wallpaper,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.blur_outdated_settings_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Text(
                        text = stringResource(R.string.blur_outdated_settings_message),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onDismissClick,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}_dismiss_button"),
                ) {
                    Text(
                        text = stringResource(R.string.blur_outdated_dismiss_action),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }

                Button(
                    onClick = onUpdateClick,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}_update_button"),
                ) {
                    Text(
                        text = stringResource(R.string.blur_outdated_update_action),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun WallpaperBlurFallbackCard(
    currentMode: LauncherMode = LauncherMode.APP_DRAWER,
    accessState: WallpaperAccessState,
    realBlurEnabled: Boolean = false,
    hasBlurWallpaperFile: Boolean = false,
    isBlurWallpaperOutdated: Boolean = false,
    blurGlobalWallpaperInDrawerMode: Boolean = false,
    onPermissionGranted: () -> Unit,
    onToggleRealBlur: (Boolean) -> Unit = {},
    onToggleBlurGlobalWallpaperInDrawerMode: (Boolean) -> Unit = {},
    onStartCaptureBlurWallpaper: () -> Unit = {},
    onBlurPermissionDenied: () -> Unit = {},
    onDismissBlurWallpaperOutdated: () -> Unit = {},
) {
    val context = LocalContext.current
    val capturePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                onPermissionGranted()
                onStartCaptureBlurWallpaper()
            } else {
                onBlurPermissionDenied()
            }
        },
    )
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                onPermissionGranted()
            }
        },
    )

    val needsPermission = accessState == WallpaperAccessState.PERMISSION_REQUIRED ||
        (accessState != WallpaperAccessState.SYSTEM_WALLPAPER &&
            accessState != WallpaperAccessState.LIVE_WALLPAPER &&
            !WallpaperBlurCache.hasWallpaperReadPermission(context))

    val statusDescription = when (accessState) {
        WallpaperAccessState.SYSTEM_WALLPAPER -> stringResource(R.string.settings_wallpaper_blur_status_system)
        WallpaperAccessState.LIVE_WALLPAPER -> stringResource(R.string.settings_wallpaper_blur_status_live)
        WallpaperAccessState.PERMISSION_REQUIRED -> stringResource(R.string.settings_wallpaper_blur_status_permission)
        WallpaperAccessState.UNAVAILABLE -> stringResource(R.string.settings_wallpaper_blur_status_unavailable)
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wallpaper_blur_fallback_card"),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SettingsIconBadge(Icons.Rounded.Wallpaper)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_wallpaper_blur_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = statusDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            val launchCaptureFlow = {
                if (WallpaperBlurCache.hasWallpaperReadPermission(context)) {
                    onStartCaptureBlurWallpaper()
                } else {
                    capturePermissionLauncher.launch(WallpaperBlurCache.requiredWallpaperPermission())
                }
            }
            val handleRealBlurToggle: (Boolean) -> Unit = { enabled ->
                if (enabled) {
                    onToggleRealBlur(true)
                    val fileReady = hasBlurWallpaperFile ||
                        WallpaperBlurCache(context).hasSavedBlurWallpaper()
                    if (!fileReady) {
                        launchCaptureFlow()
                    }
                } else {
                    onToggleRealBlur(false)
                }
            }

            val realBlurTitle = stringResource(R.string.settings_real_blur_title)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { handleRealBlurToggle(!realBlurEnabled) }
                    .padding(vertical = 2.dp)
                    .testTag("real_blur_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = realBlurTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        AnimatedExpressiveMorphBadge(
                            visible = realBlurEnabled && isBlurWallpaperOutdated,
                            size = 11.dp,
                            contentDescription = stringResource(R.string.cd_attention_badge),
                            badgeModifier = Modifier.testTag("real_blur_attention_badge"),
                        )
                    }
                    Text(
                        text = stringResource(R.string.settings_real_blur_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = realBlurEnabled,
                    onCheckedChange = handleRealBlurToggle,
                    modifier = Modifier
                        .semantics { contentDescription = realBlurTitle }
                        .testTag("real_blur_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        uncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                )
            }

            if (realBlurEnabled && isBlurWallpaperOutdated) {
                BlurWallpaperOutdatedBanner(
                    onUpdateClick = launchCaptureFlow,
                    onDismissClick = onDismissBlurWallpaperOutdated,
                    tagPrefix = "blur_outdated_settings",
                )
            }

            val showGlobalDrawerBlurOption =
                currentMode == LauncherMode.APP_DRAWER && hasBlurWallpaperFile
            AnimatedVisibility(
                visible = showGlobalDrawerBlurOption,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    )
                    val globalDrawerBlurTitle = stringResource(R.string.settings_blur_global_drawer_title)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(enabled = realBlurEnabled) {
                                onToggleBlurGlobalWallpaperInDrawerMode(!blurGlobalWallpaperInDrawerMode)
                            }
                            .padding(vertical = 2.dp)
                            .testTag("blur_global_drawer_mode_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = globalDrawerBlurTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (realBlurEnabled) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                },
                            )
                            Text(
                                text = stringResource(R.string.settings_blur_global_drawer_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = blurGlobalWallpaperInDrawerMode,
                            onCheckedChange = onToggleBlurGlobalWallpaperInDrawerMode,
                            enabled = realBlurEnabled,
                            modifier = Modifier
                                .semantics { contentDescription = globalDrawerBlurTitle }
                                .testTag("blur_global_drawer_mode_switch"),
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

            OutlinedButton(
                onClick = launchCaptureFlow,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("real_blur_refresh_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = stringResource(R.string.settings_real_blur_refresh_button),
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            if (needsPermission) {
                Button(
                    onClick = {
                        permissionLauncher.launch(WallpaperBlurCache.requiredWallpaperPermission())
                    },
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("wallpaper_blur_permission_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.settings_wallpaper_blur_allow_button),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

        }
    }
}

@Composable
private fun EnhancedIconsCard(
    enabled: Boolean,
    currentBevelStrength: IconBevelStrength,
    bevelSoftGlowEnabled: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectBevelStrength: (IconBevelStrength) -> Unit,
    onToggleBevelSoftGlow: (Boolean) -> Unit,
) {
    val toggleTitle = stringResource(R.string.settings_enhanced_icons_title)
    val options = listOf(
        Triple(IconBevelStrength.LOW, stringResource(R.string.bevel_strength_low_label), "bevel_strength_low_option"),
        Triple(IconBevelStrength.MEDIUM, stringResource(R.string.bevel_strength_medium_label), "bevel_strength_medium_option"),
    )

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("enhanced_icons_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onToggleEnabled(!enabled) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SettingsIconBadge(Icons.Rounded.AutoAwesome)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = toggleTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.testTag("enhanced_icons_experimental_badge"),
                        ) {
                            Text(
                                text = stringResource(R.string.experimental_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.settings_enhanced_icons_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier
                        .semantics { contentDescription = toggleTitle }
                        .testTag("enhanced_icons_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        uncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                )
            }

            AnimatedVisibility(
                visible = enabled,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.settings_bevel_strength_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max)
                            .testTag("bevel_style_selector"),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        options.forEach { (strength, label, tag) ->
                            val isSelected = currentBevelStrength == strength
                            BevelStyleOptionCard(
                                label = label,
                                strength = strength,
                                bevelSoftGlowEnabled = bevelSoftGlowEnabled,
                                selected = isSelected,
                                onClick = { onSelectBevelStrength(strength) },
                                testTag = tag,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val softGlowTitle = stringResource(R.string.settings_bevel_soft_glow_title)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onToggleBevelSoftGlow(!bevelSoftGlowEnabled) }
                            .padding(vertical = 4.dp)
                            .testTag("bevel_soft_glow_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = softGlowTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier.testTag("bevel_soft_glow_experimental_badge"),
                                ) {
                                    Text(
                                        text = stringResource(R.string.experimental_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.settings_bevel_soft_glow_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = bevelSoftGlowEnabled,
                            onCheckedChange = onToggleBevelSoftGlow,
                            modifier = Modifier
                                .semantics { contentDescription = softGlowTitle }
                                .testTag("bevel_soft_glow_switch"),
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
        }
    }
}

@Composable
private fun BaseShapeSettingsCard(
    baseShape: IconShape,
    onSelectBaseShape: (IconShape) -> Unit,
    customShapesCount: Int,
    isReiEnabled: Boolean,
    onResetCustomShapes: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("base_shape_settings_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SettingsIconBadge(Icons.Rounded.Category)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_rei_base_shape_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_rei_base_shape_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            BaseShapePicker(
                availableShapes = IconShape.entries,
                baseShape = baseShape,
                onSelectBaseShape = onSelectBaseShape,
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            )
            ResetCustomShapesRow(
                customShapesCount = customShapesCount,
                isReiEnabled = isReiEnabled,
                onResetCustomShapes = onResetCustomShapes,
            )
        }
    }
}

@Composable
private fun ReiSettingsCard(
    isReiEnabled: Boolean,
    onToggleRei: (Boolean) -> Unit,
    onShuffleReiSeed: () -> Unit,
    reiBaseShape: IconShape,
    reiEnabledAccentShapes: Set<IconShape>,
    onToggleReiAccentShape: (IconShape) -> Unit,
    reiCategoryShapesEnabled: Boolean = false,
    onToggleReiCategoryShapes: (Boolean) -> Unit = {},
    onToggleReiCategoryRuleEnabled: (String, Boolean) -> Unit = { _, _ -> },
    reiCategoryShapesConfig: ReiCategoryShapesConfig = ReiCategoryShapesConfig(),
    allApps: List<AppInfo> = emptyList(),
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon? = { null },
    getCachedIcon: (AppInfo) -> ProcessedAppIcon? = { null },
    onSaveReiCategoryRule: (ReiCategoryRule) -> Unit = {},
    onDeleteReiCategoryRule: (String) -> Unit = {},
    reiShapePhysicsEnabled: Boolean = false,
    onToggleReiShapePhysics: (Boolean) -> Unit = {},
) {
    val reiTitle = stringResource(R.string.settings_rei_title)
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rei_settings_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onToggleRei(!isReiEnabled) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SettingsIconBadge(Icons.Rounded.Category)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = reiTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_rei_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = isReiEnabled,
                    onCheckedChange = onToggleRei,
                    modifier = Modifier
                        .semantics { contentDescription = reiTitle }
                        .testTag("rei_enabled_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        uncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                )
            }

            AnimatedVisibility(
                visible = isReiEnabled,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    )
                    Text(
                        text = stringResource(R.string.settings_rei_shuffle_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FilledTonalButton(
                        onClick = onShuffleReiSeed,
                        enabled = isReiEnabled,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("rei_shuffle_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.settings_rei_shuffle_button),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_rei_accent_shapes_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.settings_rei_accent_shapes_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    ReiAccentShapesPicker(
                        availableShapes = IconShape.entries,
                        baseShape = reiBaseShape,
                        enabledAccentShapes = reiEnabledAccentShapes,
                        onToggleAccentShape = onToggleReiAccentShape,
                    )
                    AnimatedVisibility(
                        visible = (reiEnabledAccentShapes - reiBaseShape).size <= 1,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("rei_min_shapes_warning"),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_rei_min_one_shape_warning),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    )
                    ReiCategoryShapesExpandableSection(
                        enabled = reiCategoryShapesEnabled,
                        onToggleEnabled = onToggleReiCategoryShapes,
                        onToggleCategoryRuleEnabled = onToggleReiCategoryRuleEnabled,
                        config = reiCategoryShapesConfig,
                        allApps = allApps,
                        loadIcon = loadIcon,
                        getCachedIcon = getCachedIcon,
                        onSaveCategoryRule = onSaveReiCategoryRule,
                        onDeleteCategoryRule = onDeleteReiCategoryRule,
                    )

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    )
                    ReiFeatureSwitchRow(
                        title = stringResource(R.string.settings_rei_shape_physics_title),
                        description = stringResource(R.string.settings_rei_shape_physics_desc),
                        icon = Icons.Rounded.TouchApp,
                        checked = reiShapePhysicsEnabled,
                        onCheckedChange = onToggleReiShapePhysics,
                        rowTestTag = "rei_shape_physics_row",
                        switchTestTag = "rei_shape_physics_switch",
                        badgeTestTag = "rei_shape_physics_experimental_badge",
                    )
                }
            }
        }
    }
}

@Composable
private fun ReiFeatureSwitchRow(
    title: String,
    description: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    rowTestTag: String,
    switchTestTag: String,
    badgeTestTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp)
            .testTag(rowTestTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsIconBadge(icon)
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
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.testTag(badgeTestTag),
                ) {
                    Text(
                        text = stringResource(R.string.experimental_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier
                .semantics { contentDescription = title }
                .testTag(switchTestTag),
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

@Composable
private fun BevelStyleOptionCard(
    label: String,
    strength: IconBevelStrength,
    bevelSoftGlowEnabled: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val isDarkTheme = LocalIconBevelDarkTheme.current
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val iconBackdropColor = MaterialTheme.colorScheme.primary
    val iconGlyphTint = MaterialTheme.colorScheme.onPrimary
    val scrimColor = MaterialTheme.colorScheme.scrim

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = if (selected) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
        modifier = modifier
            .heightIn(min = 98.dp)
            .semantics { this.selected = selected }
            .testTag(testTag),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 14.dp),
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = stringResource(R.string.mode_active_badge),
                    tint = contentColor,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(18.dp)
                        .testTag("${testTag}_check"),
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .shadow(
                            elevation = 3.dp,
                            shape = CircleShape,
                            ambientColor = scrimColor.copy(alpha = 0.18f),
                            spotColor = scrimColor.copy(alpha = 0.24f),
                        )
                        .clip(CircleShape)
                        .background(iconBackdropColor)
                        .iconBevelOverlay(
                            enabled = true,
                            shape = CircleShape,
                            isDarkTheme = isDarkTheme,
                            strength = strength,
                            softGlowEnabled = bevelSoftGlowEnabled,
                        )
                        .testTag("${testTag}_preview"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Android,
                        contentDescription = null,
                        tint = iconGlyphTint,
                        modifier = Modifier.size(26.dp),
                    )
                }

                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = contentColor,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun DockSearchSettingsContent(
    showDockBackground: Boolean,
    currentSearchSpherePosition: SearchSpherePosition,
    invocationHaloEnabled: Boolean,
    invocationHaloStyle: InvocationHaloStyle,
    dockCount: Int,
    onToggleShowDockBackground: (Boolean) -> Unit,
    onSelectSearchSpherePosition: (SearchSpherePosition) -> Unit,
    onToggleInvocationHalo: (Boolean) -> Unit,
    onSelectInvocationHaloStyle: (InvocationHaloStyle) -> Unit,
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

    Spacer(modifier = Modifier.height(4.dp))
    SettingsSectionLabel(stringResource(R.string.settings_section_experimental))

    InvocationHaloExperimentalCard(
        enabled = invocationHaloEnabled,
        currentStyle = invocationHaloStyle,
        onToggleEnabled = onToggleInvocationHalo,
        onSelectStyle = onSelectInvocationHaloStyle,
    )

    Spacer(modifier = Modifier.height(4.dp))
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
        checked = false,
        onCheckedChange = {},
        cardTestTag = "pixel_edge_enable_card",
        switchTestTag = "pixel_edge_enable_switch",
        enabled = false,
        badgeText = stringResource(R.string.pixel_edge_preview_badge),
        badgeTestTag = "pixel_edge_enable_coming_soon_badge",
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
internal fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 6.dp, top = 2.dp),
    )
}

@Composable
internal fun SettingsIconBadge(icon: ImageVector) {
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
internal fun SettingsToggleCard(
    title: String,
    description: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    cardTestTag: String,
    switchTestTag: String,
    enabled: Boolean = true,
    badgeText: String? = null,
    badgeTestTag: String? = null,
    showAttentionBadge: Boolean = false,
    attentionBadgeColor: Color = MaterialTheme.colorScheme.tertiary,
    attentionBadgeTestTag: String? = null,
) {
    Surface(
        onClick = { if (enabled) onCheckedChange(!checked) },
        enabled = enabled,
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
                        style = MaterialTheme.typography.titleSmall,
                        color = if (enabled) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        },
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    AnimatedExpressiveMorphBadge(
                        visible = showAttentionBadge,
                        size = 11.dp,
                        color = attentionBadgeColor,
                        contentDescription = stringResource(R.string.cd_attention_badge),
                        badgeModifier = if (attentionBadgeTestTag != null) {
                            Modifier.testTag(attentionBadgeTestTag)
                        } else {
                            Modifier
                        },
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
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = { if (enabled) onCheckedChange(it) },
                enabled = enabled,
                modifier = Modifier.testTag(switchTestTag),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    uncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    disabledUncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    disabledUncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
                    disabledUncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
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
private fun InvocationHaloExperimentalCard(
    enabled: Boolean,
    currentStyle: InvocationHaloStyle,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectStyle: (InvocationHaloStyle) -> Unit,
) {
    val toggleTitle = stringResource(R.string.settings_invocation_halo_title)
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("invocation_halo_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onToggleEnabled(!enabled) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SettingsIconBadge(Icons.Rounded.AutoAwesome)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = toggleTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.testTag("invocation_halo_experimental_badge"),
                        ) {
                            Text(
                                text = stringResource(R.string.experimental_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.settings_invocation_halo_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier
                        .semantics { contentDescription = toggleTitle }
                        .testTag("invocation_halo_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        uncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                )
            }

            AnimatedVisibility(
                visible = enabled,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    )
                    Text(
                        text = stringResource(R.string.settings_invocation_halo_style_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val options = listOf(
                            Triple(
                                InvocationHaloStyle.MONET,
                                stringResource(R.string.halo_style_monet),
                                "halo_style_monet_option",
                            ),
                            Triple(
                                InvocationHaloStyle.VIBRANT_GRADIENT,
                                stringResource(R.string.halo_style_vibrant),
                                "halo_style_vibrant_option",
                            ),
                        )
                        options.forEach { (style, label, tag) ->
                            val selected = currentStyle == style
                            Surface(
                                onClick = { onSelectStyle(style) },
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
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(
                                        space = 8.dp,
                                        alignment = Alignment.CenterHorizontally,
                                    ),
                                ) {
                                    val swatchBrush = if (style == InvocationHaloStyle.MONET) {
                                        Brush.linearGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primaryContainer,
                                                MaterialTheme.colorScheme.secondary,
                                                MaterialTheme.colorScheme.tertiary,
                                            )
                                        )
                                    } else {
                                        Brush.linearGradient(
                                            listOf(
                                                HaloVibrantAzure,
                                                HaloVibrantCyan,
                                                HaloVibrantPeriwinkle,
                                                HaloVibrantLavender,
                                            )
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(swatchBrush),
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                    )
                                }
                            }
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
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val iconBadgeColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        modifier = modifier
            .heightIn(min = 120.dp)
            .testTag(testTag),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 16.dp),
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = stringResource(R.string.mode_active_badge),
                    tint = contentColor,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(20.dp)
                        .testTag("${testTag}_check"),
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = iconBadgeColor,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = contentColor,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun LauncherModeDescriptionCard(
    currentMode: LauncherMode,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mode_description_card"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            AnimatedContent(
                targetState = currentMode,
                transitionSpec = {
                    (fadeIn(animationSpec = tween(200)) togetherWith
                        fadeOut(animationSpec = tween(150)))
                        .using(SizeTransform(clip = false))
                },
                label = "launcher_mode_description_fade",
            ) { mode ->
                val descriptionRes = if (mode == LauncherMode.APP_DRAWER) {
                    R.string.mode_app_drawer_desc
                } else {
                    R.string.mode_home_only_desc
                }
                Text(
                    text = stringResource(descriptionRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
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
