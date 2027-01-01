package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.WallpaperAccessState
import com.example.data.WallpaperBlurCache
import com.example.model.AppIconSizeOption
import com.example.model.AppInfo
import com.example.model.AuraSettings
import com.example.model.AuraTimeBlock
import com.example.model.DebugFlags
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
import com.example.ui.components.ExperimentalSearchBarV2State
import com.example.ui.components.ExpressiveSwitch
import com.example.ui.util.AppDebugLog
import com.example.ui.util.HapticsHelper
import com.example.ui.util.RepixelHaptics
import kotlin.math.abs
import kotlin.math.roundToInt

enum class SettingsRoute {
    MAIN,
    ICONS_APPEARANCE,
    DOCK_SEARCH,
    AURA,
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
    enhancedIconsEnabled: Boolean = true,
    onToggleEnhancedIcons: (Boolean) -> Unit = {},
    themedIconsEnabled: Boolean = false,
    onToggleThemedIcons: (Boolean) -> Unit = {},
    dynamicIconsEnabled: Boolean = false,
    onToggleDynamicIcons: (Boolean) -> Unit = {},
    iconBevelEnabled: Boolean = false,
    onToggleBevelEnabled: (Boolean) -> Unit = {},
    iconBevelStrength: IconBevelStrength = IconBevelStrength.LOW,
    onSelectBevelStrength: (IconBevelStrength) -> Unit = {},
    iconBevelSoftGlowEnabled: Boolean = false,
    onToggleBevelSoftGlow: (Boolean) -> Unit = {},
    wallpaperAccessState: WallpaperAccessState = WallpaperAccessState.PERMISSION_REQUIRED,
    onWallpaperPermissionGranted: () -> Unit = {},
    showDrawerAppLabels: Boolean = true,
    onToggleShowDrawerLabels: (Boolean) -> Unit = {},
    realBlurEnabled: Boolean = false,
    hasBlurWallpaperFile: Boolean = false,
    isBlurWallpaperOutdated: Boolean = false,
    blurGlobalWallpaperInDrawerMode: Boolean = false,
    useOwnWallpaperWithoutSystemZoom: Boolean = false,
    onToggleRealBlur: (Boolean) -> Unit = {},
    onToggleBlurGlobalWallpaperInDrawerMode: (Boolean) -> Unit = {},
    onToggleUseOwnWallpaperWithoutSystemZoom: (Boolean) -> Unit = {},
    onStartCaptureBlurWallpaper: () -> Unit = {},
    onBlurPermissionDenied: () -> Unit = {},
    onDismissBlurWallpaperOutdated: () -> Unit = {},
    isReiEnabled: Boolean = true,
    onToggleRei: (Boolean) -> Unit = {},
    onShuffleReiSeed: () -> Unit = {},
    reiBaseShape: IconShape = IconShape.DEFAULT_BASE_SHAPE,
    onSelectReiBaseShape: (IconShape) -> Unit = {},
    reiEnabledAccentShapes: Set<IconShape> = IconShape.defaultReiEnabledAccentShapes(reiBaseShape),
    onToggleReiAccentShape: (IconShape) -> Unit = {},
    customShapesCount: Int = 0,
    onResetCustomShapes: () -> Unit = {},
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
    reiBaseShapeProbability: Int = 90,
    onChangeReiBaseShapeProbability: (Int) -> Unit = {},
    debugFlags: DebugFlags = DebugFlags(),
    onChangeOptimizedDrawerOpacity: (Float) -> Unit = {},
    onChangeIconDarkBevelOpacity: (Float) -> Unit = {},
    onToggleFuzzySearch: (Boolean) -> Unit = {},
    onChangeFuzzyMinQueryLength: (Int) -> Unit = {},
    onChangeFuzzyMaxEdits: (Int) -> Unit = {},
    onChangeOwnWallpaperResumeScale: (Float) -> Unit = {},
    onToggleUsePixelSystemPalette: (Boolean) -> Unit = {},
    onToggleExperimentalWidgets: (Boolean) -> Unit = {},
    onToggleNewContextualMenu: (Boolean) -> Unit = {},
    auraSettings: AuraSettings = AuraSettings(),
    auraTimeBlock: AuraTimeBlock = AuraTimeBlock.MORNING,
    auraTotalTrackedLaunches: Int = 0,
    auraUsageAccessGranted: Boolean = false,
    onToggleAuraEnabled: (Boolean) -> Unit = {},
    onToggleAuraSmartTimeSuggestions: (Boolean) -> Unit = {},
    onToggleAuraEnhancedAccuracy: (Boolean) -> Unit = {},
    onResetAuraUsageHistory: () -> Unit = {},
    contextMenuHighLuminosity: Boolean = true,
    onToggleContextMenuHighLuminosity: (Boolean) -> Unit = {},
    currentRouteOverride: SettingsRoute? = null,
    onRouteChange: ((SettingsRoute) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var internalRoute by rememberSaveable { mutableStateOf(SettingsRoute.MAIN) }
    val currentRoute = currentRouteOverride ?: internalRoute
    val setRoute: (SettingsRoute) -> Unit = { next ->
        internalRoute = next
        onRouteChange?.invoke(next)
    }
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val capturePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                onWallpaperPermissionGranted()
                onStartCaptureBlurWallpaper()
            } else {
                onBlurPermissionDenied()
            }
        },
    )
    val launchBlurCaptureFlow = {
        RepixelHaptics.performSubtleTick(view, haptic)
        if (WallpaperBlurCache.hasWallpaperReadPermission(context)) {
            onStartCaptureBlurWallpaper()
        } else {
            capturePermissionLauncher.launch(WallpaperBlurCache.requiredWallpaperPermission())
        }
    }

    val handleBack: () -> Unit = {
        RepixelHaptics.performSubtleTick(view, haptic)
        if (currentRoute == SettingsRoute.MAIN) {
            onBack()
        } else {
            setRoute(SettingsRoute.MAIN)
        }
    }

    BackHandler(enabled = true) {
        handleBack()
    }

    val topBarTitle = when (currentRoute) {
        SettingsRoute.MAIN -> stringResource(R.string.settings_title)
        SettingsRoute.ICONS_APPEARANCE -> stringResource(R.string.settings_category_icons_title)
        SettingsRoute.DOCK_SEARCH -> stringResource(R.string.settings_category_dock_search_title)
        SettingsRoute.AURA -> stringResource(R.string.settings_category_aura_title)
        SettingsRoute.PIXEL_EDGE -> stringResource(R.string.settings_category_pixel_edge_title)
        SettingsRoute.SYSTEM -> stringResource(R.string.settings_category_system_title)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("settings_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SettingsTopBar(
            title = topBarTitle,
            onBack = handleBack,
        )

        AnimatedContent(
            targetState = currentRoute,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            transitionSpec = {
                val forward = targetState != SettingsRoute.MAIN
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
                                pixelEdgeEnabled = pixelEdgeEnabled,
                                showOutdatedBlurBanner = realBlurEnabled && isBlurWallpaperOutdated,
                                onUpdateOutdatedBlur = launchBlurCaptureFlow,
                                onDismissOutdatedBlur = {
                                    RepixelHaptics.performSubtleTick(view, haptic)
                                    onDismissBlurWallpaperOutdated()
                                },
                                onTogglePixelEdge = { enabled ->
                                    if (pixelEdgeEnabled != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onTogglePixelEdge(enabled)
                                    }
                                },
                                reiBaseShapeProbability = reiBaseShapeProbability,
                                onChangeReiBaseShapeProbability = { probability ->
                                    if (reiBaseShapeProbability != probability) {
                                        HapticsHelper.playSubtleTick(view, haptic)
                                        onChangeReiBaseShapeProbability(probability)
                                    }
                                },
                                debugFlags = debugFlags,
                                isDrawerBlurConfigured = realBlurEnabled && hasBlurWallpaperFile,
                                onChangeOptimizedDrawerOpacity = { opacity ->
                                    val normalized = DebugFlags.normalizeOptimizedDrawerOpacity(opacity)
                                    if (abs(debugFlags.optimizedDrawerOpacity - normalized) >= 0.001f) {
                                        HapticsHelper.playSubtleTick(view, haptic)
                                        onChangeOptimizedDrawerOpacity(normalized)
                                    }
                                },
                                onChangeIconDarkBevelOpacity = { opacity ->
                                    val normalized = DebugFlags.normalizeIconDarkBevelOpacity(opacity)
                                    if (abs(debugFlags.iconDarkBevelOpacity - normalized) >= 0.001f) {
                                        HapticsHelper.playSubtleTick(view, haptic)
                                        onChangeIconDarkBevelOpacity(normalized)
                                    }
                                },
                                onToggleFuzzySearch = { enabled ->
                                    if (debugFlags.fuzzySearchEnabled != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onToggleFuzzySearch(enabled)
                                    }
                                },
                                onChangeFuzzyMinQueryLength = { minLength ->
                                    val normalized = DebugFlags.normalizeFuzzyMinQueryLength(minLength)
                                    if (debugFlags.fuzzyMinQueryLength != normalized) {
                                        HapticsHelper.playSubtleTick(view, haptic)
                                        onChangeFuzzyMinQueryLength(normalized)
                                    }
                                },
                                onChangeFuzzyMaxEdits = { maxEdits ->
                                    val normalized = DebugFlags.normalizeFuzzyMaxEdits(maxEdits)
                                    if (debugFlags.fuzzyMaxEdits != normalized) {
                                        HapticsHelper.playSubtleTick(view, haptic)
                                        onChangeFuzzyMaxEdits(normalized)
                                    }
                                },
                                onChangeOwnWallpaperResumeScale = { scale ->
                                    val normalized = DebugFlags.normalizeOwnWallpaperResumeScale(scale)
                                    if (abs(debugFlags.ownWallpaperResumeScale - normalized) >= 0.001f) {
                                        HapticsHelper.playSubtleTick(view, haptic)
                                        onChangeOwnWallpaperResumeScale(normalized)
                                    }
                                },
                                onToggleUsePixelSystemPalette = { enabled ->
                                    if (debugFlags.usePixelSystemPalette != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onToggleUsePixelSystemPalette(enabled)
                                    }
                                },
                                onToggleExperimentalWidgets = { enabled ->
                                    if (debugFlags.experimentalWidgetsEnabled != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onToggleExperimentalWidgets(enabled)
                                    }
                                },
                                onToggleNewContextualMenu = { enabled ->
                                    if (debugFlags.newContextualMenuEnabled != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onToggleNewContextualMenu(enabled)
                                    }
                                },
                                enhancedIconsEnabled = enhancedIconsEnabled,
                                onToggleEnhancedIcons = { enabled ->
                                    if (enhancedIconsEnabled != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onToggleEnhancedIcons(enabled)
                                    }
                                },
                                dynamicIconsEnabled = dynamicIconsEnabled,
                                onToggleDynamicIcons = { enabled ->
                                    if (dynamicIconsEnabled != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onToggleDynamicIcons(enabled)
                                    }
                                },
                                onNavigate = { target ->
                                    RepixelHaptics.performSubtleTick(view, haptic)
                                    setRoute(target)
                                },
                            )
                        }

                        SettingsRoute.ICONS_APPEARANCE -> {
                            IconsAppearanceSettingsContent(
                                currentMode = currentMode,
                                currentIconSizeOption = currentIconSizeOption,
                                showHomeAppLabels = showHomeAppLabels,
                                showDrawerAppLabels = showDrawerAppLabels,
                                enhancedIconsEnabled = enhancedIconsEnabled,
                                themedIconsEnabled = themedIconsEnabled,
                                iconBevelEnabled = iconBevelEnabled,
                                currentBevelStrength = iconBevelStrength,
                                bevelSoftGlowEnabled = iconBevelSoftGlowEnabled,
                                currentThemeMode = currentThemeMode,
                                dynamicColorEnabled = dynamicColorEnabled,
                                wallpaperAccessState = wallpaperAccessState,
                                realBlurEnabled = realBlurEnabled,
                                hasBlurWallpaperFile = hasBlurWallpaperFile,
                                isBlurWallpaperOutdated = isBlurWallpaperOutdated,
                                blurGlobalWallpaperInDrawerMode = blurGlobalWallpaperInDrawerMode,
                                useOwnWallpaperWithoutSystemZoom = useOwnWallpaperWithoutSystemZoom,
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
                                onToggleShowDrawerLabels = { enabled ->
                                    if (showDrawerAppLabels != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onToggleShowDrawerLabels(enabled)
                                    }
                                },
                                onToggleThemedIcons = { enabled ->
                                    if (themedIconsEnabled != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onToggleThemedIcons(enabled)
                                    }
                                },
                                onToggleBevelEnabled = { enabled ->
                                    if (iconBevelEnabled != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onToggleBevelEnabled(enabled)
                                    }
                                },
                                onSelectBevelStrength = { strength ->
                                    if (iconBevelStrength != strength) {
                                        HapticsHelper.playSubtleTick(view, haptic)
                                        onSelectBevelStrength(strength)
                                    }
                                },
                                onToggleBevelSoftGlow = { enabled ->
                                    if (iconBevelSoftGlowEnabled != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onToggleBevelSoftGlow(enabled)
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
                                onWallpaperPermissionGranted = {
                                    RepixelHaptics.performSubtleTick(view, haptic)
                                    onWallpaperPermissionGranted()
                                },
                                onToggleRealBlur = { enabled ->
                                    if (realBlurEnabled != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onToggleRealBlur(enabled)
                                    }
                                },
                                onToggleBlurGlobalWallpaperInDrawerMode = { enabled ->
                                    if (blurGlobalWallpaperInDrawerMode != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onToggleBlurGlobalWallpaperInDrawerMode(enabled)
                                    }
                                },
                                onToggleUseOwnWallpaperWithoutSystemZoom = { enabled ->
                                    if (useOwnWallpaperWithoutSystemZoom != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onToggleUseOwnWallpaperWithoutSystemZoom(enabled)
                                    }
                                },
                                onStartCaptureBlurWallpaper = {
                                    RepixelHaptics.performSubtleTick(view, haptic)
                                    onStartCaptureBlurWallpaper()
                                },
                                onBlurPermissionDenied = onBlurPermissionDenied,
                                onDismissBlurWallpaperOutdated = {
                                    RepixelHaptics.performSubtleTick(view, haptic)
                                    onDismissBlurWallpaperOutdated()
                                },
                                isReiEnabled = isReiEnabled,
                                onToggleRei = { enabled ->
                                    if (isReiEnabled != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onToggleRei(enabled)
                                    }
                                },
                                onShuffleReiSeed = {
                                    RepixelHaptics.performSubtleTick(view, haptic)
                                    onShuffleReiSeed()
                                },
                                reiBaseShape = reiBaseShape,
                                onSelectReiBaseShape = onSelectReiBaseShape,
                                reiEnabledAccentShapes = reiEnabledAccentShapes,
                                onToggleReiAccentShape = onToggleReiAccentShape,
                                customShapesCount = customShapesCount,
                                onResetCustomShapes = onResetCustomShapes,
                                reiCategoryShapesEnabled = reiCategoryShapesEnabled,
                                onToggleReiCategoryShapes = { enabled ->
                                    if (reiCategoryShapesEnabled != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onToggleReiCategoryShapes(enabled)
                                    }
                                },
                                onToggleReiCategoryRuleEnabled = { ruleId, enabled ->
                                    RepixelHaptics.performModeSwitch(view, haptic)
                                    onToggleReiCategoryRuleEnabled(ruleId, enabled)
                                },
                                reiCategoryShapesConfig = reiCategoryShapesConfig,
                                allApps = allApps,
                                loadIcon = loadIcon,
                                getCachedIcon = getCachedIcon,
                                onSaveReiCategoryRule = onSaveReiCategoryRule,
                                onDeleteReiCategoryRule = onDeleteReiCategoryRule,
                                reiShapePhysicsEnabled = reiShapePhysicsEnabled,
                                onToggleReiShapePhysics = { enabled ->
                                    if (reiShapePhysicsEnabled != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onToggleReiShapePhysics(enabled)
                                    }
                                },
                                contextMenuHighLuminosity = contextMenuHighLuminosity,
                                onToggleContextMenuHighLuminosity = { enabled ->
                                    if (contextMenuHighLuminosity != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onToggleContextMenuHighLuminosity(enabled)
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

                        SettingsRoute.AURA -> {
                            AuraSettingsContent(
                                auraSettings = auraSettings,
                                currentTimeBlock = auraTimeBlock,
                                totalTrackedLaunches = auraTotalTrackedLaunches,
                                usageAccessGranted = auraUsageAccessGranted,
                                onToggleEnabled = { enabled ->
                                    if (auraSettings.enabled != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onToggleAuraEnabled(enabled)
                                    }
                                },
                                onToggleSmartTimeSuggestions = { enabled ->
                                    if (auraSettings.smartTimeSuggestionsEnabled != enabled) {
                                        RepixelHaptics.performModeSwitch(view, haptic)
                                        onToggleAuraSmartTimeSuggestions(enabled)
                                    }
                                },
                                onToggleEnhancedAccuracy = { enabled ->
                                    RepixelHaptics.performModeSwitch(view, haptic)
                                    onToggleAuraEnhancedAccuracy(enabled)
                                },
                                onResetUsageHistory = onResetAuraUsageHistory,
                            )
                        }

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

@Composable
private fun SettingsTopBar(
    title: String,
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
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.cd_navigate_back),
            )
        }

        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SettingsMainMenu(
    currentMode: LauncherMode,
    currentGridSize: HomeGridSize,
    onSelectMode: (LauncherMode) -> Unit,
    onSelectGridSize: (HomeGridSize) -> Unit,
    pixelEdgeEnabled: Boolean,
    showOutdatedBlurBanner: Boolean = false,
    onUpdateOutdatedBlur: () -> Unit = {},
    onDismissOutdatedBlur: () -> Unit = {},
    onTogglePixelEdge: (Boolean) -> Unit,
    reiBaseShapeProbability: Int = 90,
    onChangeReiBaseShapeProbability: (Int) -> Unit = {},
    debugFlags: DebugFlags = DebugFlags(),
    isDrawerBlurConfigured: Boolean = false,
    onChangeOptimizedDrawerOpacity: (Float) -> Unit = {},
    onChangeIconDarkBevelOpacity: (Float) -> Unit = {},
    onToggleFuzzySearch: (Boolean) -> Unit = {},
    onChangeFuzzyMinQueryLength: (Int) -> Unit = {},
    onChangeFuzzyMaxEdits: (Int) -> Unit = {},
    onChangeOwnWallpaperResumeScale: (Float) -> Unit = {},
    onToggleUsePixelSystemPalette: (Boolean) -> Unit = {},
    onToggleExperimentalWidgets: (Boolean) -> Unit = {},
    onToggleNewContextualMenu: (Boolean) -> Unit = {},
    enhancedIconsEnabled: Boolean = true,
    onToggleEnhancedIcons: (Boolean) -> Unit = {},
    dynamicIconsEnabled: Boolean = false,
    onToggleDynamicIcons: (Boolean) -> Unit = {},
    onNavigate: (SettingsRoute) -> Unit,
) {
    if (showOutdatedBlurBanner) {
        BlurWallpaperOutdatedBanner(
            onUpdateClick = onUpdateOutdatedBlur,
            onDismissClick = onDismissOutdatedBlur,
            tagPrefix = "blur_outdated_main",
        )
    }

    LauncherModeSelectorSection(
        currentMode = currentMode,
        onSelectMode = onSelectMode,
    )

    SettingsSectionLabel(stringResource(R.string.settings_section_grid))

    HomeGridSelectorCard(
        currentGridSize = currentGridSize,
        onSelectGridSize = onSelectGridSize,
    )

    Spacer(modifier = Modifier.height(2.dp))

    SettingsCategoryCard(
        title = stringResource(R.string.settings_category_icons_title),
        subtitle = stringResource(R.string.settings_category_icons_desc),
        icon = Icons.Rounded.Palette,
        onClick = { onNavigate(SettingsRoute.ICONS_APPEARANCE) },
        testTag = "settings_category_icons",
        showAttentionBadge = showOutdatedBlurBanner,
        attentionBadgeTestTag = "settings_category_icons_attention_badge",
    )

    SettingsCategoryCard(
        title = stringResource(R.string.settings_category_dock_search_title),
        subtitle = stringResource(R.string.settings_category_dock_search_desc),
        icon = Icons.Rounded.Layers,
        onClick = { onNavigate(SettingsRoute.DOCK_SEARCH) },
        testTag = "settings_category_dock_search",
    )

    SettingsCategoryCard(
        title = stringResource(R.string.settings_category_aura_title),
        subtitle = stringResource(R.string.settings_category_aura_desc),
        icon = Icons.Rounded.AutoAwesome,
        onClick = { onNavigate(SettingsRoute.AURA) },
        testTag = "settings_category_aura",
        badgeText = stringResource(R.string.experimental_badge),
        badgeTestTag = "aura_experimental_badge",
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
            ExpressiveSwitch(
                checked = false,
                onCheckedChange = {},
                enabled = false,
                modifier = Modifier
                    .semantics { contentDescription = pixelEdgeTitle }
                    .testTag("pixel_edge_quick_switch"),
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

    var showDebugLogsDialog by rememberSaveable { mutableStateOf(false) }
    val debugLogs by AppDebugLog.entries.collectAsStateWithLifecycle()

    Spacer(modifier = Modifier.height(10.dp))
    Text(
        text = stringResource(R.string.settings_section_debug),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(start = 6.dp, top = 2.dp)
            .testTag("settings_debug_header"),
    )
    ReiDebugSettingsCard(
        reiBaseShapeProbability = reiBaseShapeProbability,
        onChangeReiBaseShapeProbability = onChangeReiBaseShapeProbability,
        optimizedDrawerOpacity = debugFlags.optimizedDrawerOpacity,
        isDrawerBlurConfigured = isDrawerBlurConfigured,
        onChangeOptimizedDrawerOpacity = onChangeOptimizedDrawerOpacity,
        iconDarkBevelOpacity = debugFlags.iconDarkBevelOpacity,
        onChangeIconDarkBevelOpacity = onChangeIconDarkBevelOpacity,
        fuzzySearchEnabled = debugFlags.fuzzySearchEnabled,
        onToggleFuzzySearch = onToggleFuzzySearch,
        fuzzyMinQueryLength = debugFlags.fuzzyMinQueryLength,
        onChangeFuzzyMinQueryLength = onChangeFuzzyMinQueryLength,
        fuzzyMaxEdits = debugFlags.fuzzyMaxEdits,
        onChangeFuzzyMaxEdits = onChangeFuzzyMaxEdits,
        ownWallpaperResumeScale = debugFlags.ownWallpaperResumeScale,
        onChangeOwnWallpaperResumeScale = onChangeOwnWallpaperResumeScale,
        usePixelSystemPalette = debugFlags.usePixelSystemPalette,
        onToggleUsePixelSystemPalette = onToggleUsePixelSystemPalette,
        experimentalWidgetsEnabled = debugFlags.experimentalWidgetsEnabled,
        onToggleExperimentalWidgets = onToggleExperimentalWidgets,
        newContextualMenuEnabled = debugFlags.newContextualMenuEnabled,
        onToggleNewContextualMenu = onToggleNewContextualMenu,
        enhancedIconsEnabled = enhancedIconsEnabled,
        onToggleEnhancedIcons = onToggleEnhancedIcons,
        dynamicIconsEnabled = dynamicIconsEnabled,
        onToggleDynamicIcons = onToggleDynamicIcons,
    )
    SettingsCategoryCard(
        title = stringResource(R.string.settings_debug_logs_title),
        subtitle = stringResource(R.string.settings_debug_logs_desc, debugLogs.size),
        icon = Icons.Rounded.Terminal,
        onClick = { showDebugLogsDialog = true },
        testTag = "settings_debug_logs_button",
    )

    if (showDebugLogsDialog) {
        DebugLogsDialog(
            logs = debugLogs,
            onDismiss = { showDebugLogsDialog = false },
        )
    }
}

@Suppress("DEPRECATION")
@Composable
private fun DebugLogsDialog(
    logs: List<String>,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val clipboardManager = LocalClipboardManager.current
    val listState = rememberLazyListState()
    val copiedToastMessage = stringResource(R.string.settings_debug_logs_copied_toast)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .testTag("debug_logs_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.settings_debug_logs_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    IconButton(
                        onClick = {
                            RepixelHaptics.performSubtleTick(view, haptic)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("debug_logs_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.settings_debug_logs_close),
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 220.dp, max = 420.dp),
                ) {
                    if (logs.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.settings_debug_logs_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("debug_logs_empty_text"),
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                                .testTag("debug_logs_list"),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(logs) { entry ->
                                Text(
                                    text = entry,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(
                        onClick = {
                            RepixelHaptics.performSubtleTick(view, haptic)
                            AppDebugLog.clear()
                        },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("debug_logs_clear_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(text = stringResource(R.string.settings_debug_logs_clear))
                    }

                    Button(
                        onClick = {
                            RepixelHaptics.performSubtleTick(view, haptic)
                            clipboardManager.setText(AnnotatedString(AppDebugLog.exportText()))
                            Toast.makeText(context, copiedToastMessage, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("debug_logs_copy_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(text = stringResource(R.string.settings_debug_logs_copy))
                    }
                }
            }
        }
    }
}

@Composable
private fun ReiDebugSettingsCard(
    reiBaseShapeProbability: Int,
    onChangeReiBaseShapeProbability: (Int) -> Unit,
    optimizedDrawerOpacity: Float,
    isDrawerBlurConfigured: Boolean = false,
    onChangeOptimizedDrawerOpacity: (Float) -> Unit,
    iconDarkBevelOpacity: Float = DebugFlags.DEFAULT_ICON_DARK_BEVEL_OPACITY,
    onChangeIconDarkBevelOpacity: (Float) -> Unit = {},
    fuzzySearchEnabled: Boolean = DebugFlags.DEFAULT_FUZZY_SEARCH_ENABLED,
    onToggleFuzzySearch: (Boolean) -> Unit = {},
    fuzzyMinQueryLength: Int = DebugFlags.DEFAULT_FUZZY_MIN_QUERY_LENGTH,
    onChangeFuzzyMinQueryLength: (Int) -> Unit = {},
    fuzzyMaxEdits: Int = DebugFlags.DEFAULT_FUZZY_MAX_EDITS,
    onChangeFuzzyMaxEdits: (Int) -> Unit = {},
    ownWallpaperResumeScale: Float = DebugFlags.DEFAULT_OWN_WALLPAPER_RESUME_SCALE,
    onChangeOwnWallpaperResumeScale: (Float) -> Unit = {},
    usePixelSystemPalette: Boolean = DebugFlags.DEFAULT_USE_PIXEL_SYSTEM_PALETTE,
    onToggleUsePixelSystemPalette: (Boolean) -> Unit = {},
    experimentalWidgetsEnabled: Boolean = DebugFlags.DEFAULT_EXPERIMENTAL_WIDGETS_ENABLED,
    onToggleExperimentalWidgets: (Boolean) -> Unit = {},
    newContextualMenuEnabled: Boolean = DebugFlags.DEFAULT_NEW_CONTEXTUAL_MENU_ENABLED,
    onToggleNewContextualMenu: (Boolean) -> Unit = {},
    enhancedIconsEnabled: Boolean = true,
    onToggleEnhancedIcons: (Boolean) -> Unit = {},
    dynamicIconsEnabled: Boolean = false,
    onToggleDynamicIcons: (Boolean) -> Unit = {},
) {
    val probabilityLabel = stringResource(
        R.string.settings_debug_rei_base_prob,
        reiBaseShapeProbability,
    )
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_debug_section"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.BugReport,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_debug_rei_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_debug_rei_slider_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                text = probabilityLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("rei_base_probability_value"),
            )

            Slider(
                value = reiBaseShapeProbability.toFloat(),
                onValueChange = { rawValue ->
                    val stepped = ((rawValue / 5f).roundToInt() * 5).coerceIn(0, 100)
                    if (stepped != reiBaseShapeProbability) {
                        onChangeReiBaseShapeProbability(stepped)
                    }
                },
                valueRange = 0f..100f,
                steps = 19,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    activeTickColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f),
                    inactiveTickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = probabilityLabel }
                    .testTag("rei_base_probability_slider"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.settings_debug_percent_label, 0),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.settings_debug_percent_label, 50),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.settings_debug_percent_label, 100),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            val clampedOpacity = DebugFlags.normalizeOptimizedDrawerOpacity(optimizedDrawerOpacity)
            val displayedOpacityPercent = (
                DebugFlags.resolveEffectiveSurfaceOpacity(
                    configuredOpacity = clampedOpacity,
                    isBlurConfigured = isDrawerBlurConfigured,
                ) * 100f
                ).roundToInt()
            val opacityLabel = stringResource(
                R.string.settings_debug_optimized_drawer_opacity_label,
                displayedOpacityPercent,
            )

            Text(
                text = opacityLabel,
                style = MaterialTheme.typography.labelLarge,
                color = if (isDrawerBlurConfigured) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.testTag("debug_optimized_drawer_opacity_value"),
            )

            Slider(
                value = clampedOpacity,
                onValueChange = { rawValue ->
                    if (!isDrawerBlurConfigured) return@Slider
                    val normalized = DebugFlags.normalizeOptimizedDrawerOpacity(rawValue)
                    if (abs(normalized - clampedOpacity) >= 0.001f) {
                        onChangeOptimizedDrawerOpacity(normalized)
                    }
                },
                enabled = isDrawerBlurConfigured,
                valueRange = DebugFlags.MIN_OPTIMIZED_DRAWER_OPACITY..DebugFlags.MAX_OPTIMIZED_DRAWER_OPACITY,
                steps = 1,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    activeTickColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f),
                    inactiveTickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    disabledThumbColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                    disabledActiveTrackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f),
                    disabledInactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    disabledActiveTickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f),
                    disabledInactiveTickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = opacityLabel }
                    .testTag("debug_optimized_drawer_opacity_slider"),
            )

            val tickLabelColor = if (isDrawerBlurConfigured) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.settings_debug_percent_label, 50),
                    style = MaterialTheme.typography.labelSmall,
                    color = tickLabelColor,
                )
                Text(
                    text = stringResource(R.string.settings_debug_percent_label, 70),
                    style = MaterialTheme.typography.labelSmall,
                    color = tickLabelColor,
                )
                Text(
                    text = stringResource(R.string.settings_debug_percent_label, 90),
                    style = MaterialTheme.typography.labelSmall,
                    color = tickLabelColor,
                )
            }

            if (!isDrawerBlurConfigured) {
                Text(
                    text = stringResource(R.string.settings_debug_drawer_opacity_requires_blur),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("debug_drawer_opacity_blur_notice"),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            val clampedDarkBevelOpacity = DebugFlags.normalizeIconDarkBevelOpacity(iconDarkBevelOpacity)
            val darkBevelOpacityPercent = DebugFlags.iconDarkBevelOpacityPercent(clampedDarkBevelOpacity)
            val darkBevelOpacityLabel = stringResource(
                R.string.settings_debug_icon_dark_bevel_opacity_label,
                darkBevelOpacityPercent,
            )

            Text(
                text = darkBevelOpacityLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("debug_icon_dark_bevel_opacity_value"),
            )

            Slider(
                value = clampedDarkBevelOpacity,
                onValueChange = { rawValue ->
                    val normalized = DebugFlags.normalizeIconDarkBevelOpacity(rawValue)
                    if (abs(normalized - clampedDarkBevelOpacity) >= 0.001f) {
                        onChangeIconDarkBevelOpacity(normalized)
                    }
                },
                valueRange = DebugFlags.MIN_ICON_DARK_BEVEL_OPACITY..DebugFlags.MAX_ICON_DARK_BEVEL_OPACITY,
                steps = DebugFlags.ICON_DARK_BEVEL_OPACITY_SLIDER_STEPS,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    activeTickColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f),
                    inactiveTickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = darkBevelOpacityLabel }
                    .testTag("debug_icon_dark_bevel_opacity_slider"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.settings_debug_percent_label, 10),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.settings_debug_percent_label, 30),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.settings_debug_percent_label, 50),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            val experimentalWidgetsTitle = stringResource(R.string.settings_debug_experimental_widgets_title)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("debug_experimental_widgets_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = experimentalWidgetsTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_debug_experimental_widgets_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ExpressiveSwitch(
                    checked = experimentalWidgetsEnabled,
                    onCheckedChange = onToggleExperimentalWidgets,
                    modifier = Modifier
                        .semantics { contentDescription = experimentalWidgetsTitle }
                        .testTag("debug_experimental_widgets_switch"),
                )
            }

            val newContextualMenuTitle = stringResource(R.string.settings_debug_new_contextual_menu_title)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onToggleNewContextualMenu(!newContextualMenuEnabled) }
                    .padding(vertical = 4.dp)
                    .testTag("debug_new_contextual_menu_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = newContextualMenuTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_debug_new_contextual_menu_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ExpressiveSwitch(
                    checked = newContextualMenuEnabled,
                    onCheckedChange = onToggleNewContextualMenu,
                    modifier = Modifier
                        .semantics { contentDescription = newContextualMenuTitle }
                        .testTag("debug_new_contextual_menu_switch"),
                )
            }

            val enhancedIconsTitle = stringResource(R.string.settings_enhanced_icons_title)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onToggleEnhancedIcons(!enhancedIconsEnabled) }
                    .padding(vertical = 4.dp)
                    .testTag("enhanced_icons_card"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = enhancedIconsTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_enhanced_icons_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ExpressiveSwitch(
                    checked = enhancedIconsEnabled,
                    onCheckedChange = onToggleEnhancedIcons,
                    modifier = Modifier
                        .semantics { contentDescription = enhancedIconsTitle }
                        .testTag("enhanced_icons_switch"),
                )
            }

            val dynamicIconsTitle = stringResource(R.string.settings_dynamic_icons_title)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onToggleDynamicIcons(!dynamicIconsEnabled) }
                    .padding(vertical = 4.dp)
                    .testTag("dynamic_icons_card"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = dynamicIconsTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_dynamic_icons_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ExpressiveSwitch(
                    checked = dynamicIconsEnabled,
                    onCheckedChange = onToggleDynamicIcons,
                    modifier = Modifier
                        .semantics { contentDescription = dynamicIconsTitle }
                        .testTag("dynamic_icons_switch"),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            val fuzzySearchTitle = stringResource(R.string.settings_debug_fuzzy_search_title)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onToggleFuzzySearch(!fuzzySearchEnabled) }
                    .padding(vertical = 4.dp)
                    .testTag("debug_fuzzy_search_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = fuzzySearchTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_debug_fuzzy_search_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ExpressiveSwitch(
                    checked = fuzzySearchEnabled,
                    onCheckedChange = onToggleFuzzySearch,
                    modifier = Modifier
                        .semantics { contentDescription = fuzzySearchTitle }
                        .testTag("debug_fuzzy_search_switch"),
                )
            }

            val clampedMinQueryLength = DebugFlags.normalizeFuzzyMinQueryLength(fuzzyMinQueryLength)
            val fuzzyMinLengthLabel = stringResource(
                R.string.settings_debug_fuzzy_min_length_label,
                clampedMinQueryLength,
            )
            val fuzzySliderColors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                activeTickColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f),
                inactiveTickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                disabledThumbColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                disabledActiveTrackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f),
                disabledInactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                disabledActiveTickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f),
                disabledInactiveTickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f),
            )
            val fuzzyTickLabelColor = if (fuzzySearchEnabled) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            }

            Text(
                text = fuzzyMinLengthLabel,
                style = MaterialTheme.typography.labelLarge,
                color = if (fuzzySearchEnabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.testTag("debug_fuzzy_min_length_value"),
            )

            Slider(
                value = clampedMinQueryLength.toFloat(),
                onValueChange = { rawValue ->
                    if (!fuzzySearchEnabled) return@Slider
                    val normalized = DebugFlags.normalizeFuzzyMinQueryLength(rawValue.roundToInt())
                    if (normalized != clampedMinQueryLength) {
                        onChangeFuzzyMinQueryLength(normalized)
                    }
                },
                enabled = fuzzySearchEnabled,
                valueRange = DebugFlags.MIN_FUZZY_MIN_QUERY_LENGTH.toFloat()..DebugFlags.MAX_FUZZY_MIN_QUERY_LENGTH.toFloat(),
                steps = DebugFlags.FUZZY_MIN_QUERY_LENGTH_SLIDER_STEPS,
                colors = fuzzySliderColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = fuzzyMinLengthLabel }
                    .testTag("debug_fuzzy_min_length_slider"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.settings_debug_integer_label, 2),
                    style = MaterialTheme.typography.labelSmall,
                    color = fuzzyTickLabelColor,
                )
                Text(
                    text = stringResource(R.string.settings_debug_integer_label, 3),
                    style = MaterialTheme.typography.labelSmall,
                    color = fuzzyTickLabelColor,
                )
                Text(
                    text = stringResource(R.string.settings_debug_integer_label, 4),
                    style = MaterialTheme.typography.labelSmall,
                    color = fuzzyTickLabelColor,
                )
                Text(
                    text = stringResource(R.string.settings_debug_integer_label, 5),
                    style = MaterialTheme.typography.labelSmall,
                    color = fuzzyTickLabelColor,
                )
            }

            val clampedMaxEdits = DebugFlags.normalizeFuzzyMaxEdits(fuzzyMaxEdits)
            val fuzzyMaxEditsLabel = stringResource(
                R.string.settings_debug_fuzzy_max_edits_label,
                clampedMaxEdits,
            )

            Text(
                text = fuzzyMaxEditsLabel,
                style = MaterialTheme.typography.labelLarge,
                color = if (fuzzySearchEnabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.testTag("debug_fuzzy_max_edits_value"),
            )

            Slider(
                value = clampedMaxEdits.toFloat(),
                onValueChange = { rawValue ->
                    if (!fuzzySearchEnabled) return@Slider
                    val normalized = DebugFlags.normalizeFuzzyMaxEdits(rawValue.roundToInt())
                    if (normalized != clampedMaxEdits) {
                        onChangeFuzzyMaxEdits(normalized)
                    }
                },
                enabled = fuzzySearchEnabled,
                valueRange = DebugFlags.MIN_FUZZY_MAX_EDITS.toFloat()..DebugFlags.MAX_FUZZY_MAX_EDITS.toFloat(),
                steps = DebugFlags.FUZZY_MAX_EDITS_SLIDER_STEPS,
                colors = fuzzySliderColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = fuzzyMaxEditsLabel }
                    .testTag("debug_fuzzy_max_edits_slider"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.settings_debug_integer_label, 0),
                    style = MaterialTheme.typography.labelSmall,
                    color = fuzzyTickLabelColor,
                )
                Text(
                    text = stringResource(R.string.settings_debug_integer_label, 1),
                    style = MaterialTheme.typography.labelSmall,
                    color = fuzzyTickLabelColor,
                )
                Text(
                    text = stringResource(R.string.settings_debug_integer_label, 2),
                    style = MaterialTheme.typography.labelSmall,
                    color = fuzzyTickLabelColor,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            val clampedOwnWallpaperScale = DebugFlags.normalizeOwnWallpaperResumeScale(ownWallpaperResumeScale)
            val ownWallpaperScaleLabel = stringResource(
                R.string.settings_debug_own_wallpaper_resume_scale_label,
                clampedOwnWallpaperScale,
            )

            Text(
                text = ownWallpaperScaleLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("debug_own_wallpaper_resume_scale_value"),
            )

            Slider(
                value = clampedOwnWallpaperScale,
                onValueChange = { rawValue ->
                    val normalized = DebugFlags.normalizeOwnWallpaperResumeScale(rawValue)
                    if (abs(normalized - clampedOwnWallpaperScale) >= 0.001f) {
                        onChangeOwnWallpaperResumeScale(normalized)
                    }
                },
                valueRange = DebugFlags.MIN_OWN_WALLPAPER_RESUME_SCALE..DebugFlags.MAX_OWN_WALLPAPER_RESUME_SCALE,
                steps = DebugFlags.OWN_WALLPAPER_RESUME_SCALE_SLIDER_STEPS,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    activeTickColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f),
                    inactiveTickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = ownWallpaperScaleLabel }
                    .testTag("debug_own_wallpaper_resume_scale_slider"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.settings_debug_scale_tick_label, 1.00f),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.settings_debug_scale_tick_label, 1.04f),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.settings_debug_scale_tick_label, 1.08f),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            val pixelPaletteTitle = stringResource(R.string.settings_debug_pixel_palette_title)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onToggleUsePixelSystemPalette(!usePixelSystemPalette) }
                    .padding(vertical = 4.dp)
                    .testTag("debug_pixel_palette_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = pixelPaletteTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_debug_pixel_palette_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ExpressiveSwitch(
                    checked = usePixelSystemPalette,
                    onCheckedChange = onToggleUsePixelSystemPalette,
                    modifier = Modifier
                        .semantics { contentDescription = pixelPaletteTitle }
                        .testTag("debug_pixel_palette_switch"),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            val searchBarV2Context = LocalContext.current
            ExperimentalSearchBarV2State.ensureLoaded(searchBarV2Context)
            val searchBarV2Enabled = ExperimentalSearchBarV2State.isEnabled
            val searchBarV2Title = stringResource(R.string.settings_debug_search_bar_v2_title)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable {
                        ExperimentalSearchBarV2State.setEnabled(
                            context = searchBarV2Context,
                            enabled = !searchBarV2Enabled,
                        )
                    }
                    .padding(vertical = 4.dp)
                    .testTag("debug_search_bar_v2_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = searchBarV2Title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_debug_search_bar_v2_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ExpressiveSwitch(
                    checked = searchBarV2Enabled,
                    onCheckedChange = { enabled ->
                        ExperimentalSearchBarV2State.setEnabled(
                            context = searchBarV2Context,
                            enabled = enabled,
                        )
                    },
                    modifier = Modifier
                        .semantics { contentDescription = searchBarV2Title }
                        .testTag("debug_search_bar_v2_switch"),
                )
            }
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
    showAttentionBadge: Boolean = false,
    attentionBadgeColor: Color = MaterialTheme.colorScheme.primary,
    attentionBadgeTestTag: String? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val openCd = stringResource(R.string.cd_open_category, title)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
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
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.size(46.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = if (badgeTestTag != null) {
                                Modifier.testTag(badgeTestTag)
                            } else {
                                Modifier
                            },
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AnimatedExpressiveMorphBadge(
                    visible = showAttentionBadge,
                    size = 12.dp,
                    color = attentionBadgeColor,
                    contentDescription = stringResource(R.string.cd_attention_badge),
                    badgeModifier = if (attentionBadgeTestTag != null) {
                        Modifier.testTag(attentionBadgeTestTag)
                    } else {
                        Modifier
                    },
                )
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
}
