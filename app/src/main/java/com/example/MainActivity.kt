package com.example

import android.app.Activity
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.data.LauncherLayoutEngine
import com.example.data.LauncherPreferencesRepository
import com.example.data.WallpaperAccessState
import com.example.data.WallpaperBlurCache
import com.example.model.AppIconSizeOption
import com.example.model.AppInfo
import com.example.model.CellItem
import com.example.model.DebugFlags
import com.example.model.DragSource
import com.example.model.DragState
import com.example.model.DropTarget
import com.example.model.HomeContextMenuState
import com.example.model.HomeDropImpactEvent
import com.example.model.HomeGridLayoutMetrics
import com.example.model.HomeGridSize
import com.example.model.HomeItemPlacement
import com.example.model.HomeLandingOverlayState
import com.example.model.HomeNavigationState
import com.example.model.IconBevelStrength
import com.example.model.IconShape
import com.example.model.InitialSetupState
import com.example.model.InvocationHaloStyle
import com.example.model.LauncherMode
import com.example.model.LauncherUiState
import com.example.model.LocalDebugFlags
import com.example.model.ProcessedAppIcon
import com.example.model.ReiCategoryRule
import com.example.model.ReiCategoryShapesConfig
import com.example.model.ResolvedHomeItem
import com.example.model.SearchSpherePosition
import com.example.model.ThemeMode
import com.example.model.WidgetContextMenuState
import com.example.model.WidgetDragState
import com.example.model.WidgetResizeBounds
import com.example.search.AppShortcutsSearchProvider
import com.example.search.ContactsSearchProvider
import com.example.search.DrawerSurfaceMode
import com.example.search.FilesSearchProvider
import com.example.search.FuzzySearchConfig
import com.example.search.InstalledAppsSearchProvider
import com.example.search.LocalSearchEngine
import com.example.search.LocalSearchResult
import com.example.search.LocalSearchSection
import com.example.search.LocalSearchSource
import com.example.search.LocalSearchUiState
import com.example.search.RecentShortcutEntry
import com.example.search.SearchHistoryDestinationType
import com.example.search.SearchHistoryEntry
import com.example.search.SystemSettingsSearchProvider
import com.example.search.launchAppShortcutById
import com.example.search.launchSystemSetting
import com.example.search.resolveSystemSettingTitle
import com.example.ui.LauncherViewModel
import com.example.ui.components.ActiveDragIconOverlay
import com.example.ui.components.AllAppsWidgetsSheet
import com.example.ui.components.AppActionsSheet
import com.example.ui.components.BecomeWidgetPickerSheet
import com.example.ui.search.LocalSearchScreen
import com.example.ui.components.WidgetAppGroup
import com.example.ui.components.loadAllAppsWidgetGroups
import com.example.ui.components.DEFAULT_REI_SEED
import com.example.ui.components.FrostedGlassTokens
import com.example.ui.components.GlobalBlurredWallpaperBackdrop
import com.example.ui.components.OwnWallpaperBackdrop
import com.example.ui.components.HomeGridDragPhysics
import com.example.ui.components.HomeIconContextMenu
import com.example.ui.components.HomePageSnapshotCache
import com.example.ui.components.IconLabelTokens
import com.example.ui.components.IconShapePickerBottomSheet
import com.example.ui.components.InvocationHaloOverlay
import com.example.ui.components.LAUNCHER_BAR_MAX_WIDTH
import com.example.ui.components.LocalBlurredWallpaper
import com.example.ui.components.LocalCustomIconShapes
import com.example.ui.components.LocalEnhancedIconsEnabled
import com.example.ui.components.LocalGlobalIconShape
import com.example.ui.components.LocalGlobalWallpaperBlurActive
import com.example.ui.components.LocalIconBevelDarkTheme
import com.example.ui.components.LocalIconBevelEnabled
import com.example.ui.components.LocalIconBevelSoftGlowEnabled
import com.example.ui.components.LocalIconBevelStrength
import com.example.ui.components.DEFAULT_REI_BASE_SHAPE_PROBABILITY
import com.example.ui.components.LocalReiBaseShape
import com.example.ui.components.LocalReiBaseShapeProbability
import com.example.ui.components.LocalReiCategoryShapesConfig
import com.example.ui.components.LocalReiCategoryShapesEnabled
import com.example.ui.components.LocalReiCustomIconShapes
import com.example.ui.components.LocalReiEnabled
import com.example.ui.components.LocalReiEnabledAccentShapes
import com.example.ui.components.LocalReiSeed
import com.example.ui.components.LocalReiShapePhysicsEnabled
import com.example.ui.components.LocalRootLayoutSize
import com.example.ui.components.LocalDynamicIconsEnabled
import com.example.ui.components.LocalThemedIconsEnabled
import com.example.ui.components.LocalUseBlurredSurfaces
import com.example.ui.components.NewContextualMenu
import com.example.ui.components.PageOverviewCarousel
import com.example.ui.components.RemoveFromHomeDropZone
import com.example.ui.components.SEARCH_BAR_RESERVED_HEIGHT
import com.example.ui.components.UnifiedSearchBar
import com.example.ui.components.WidgetContextMenu
import com.example.ui.components.WidgetDragPreviewOverlay
import com.example.ui.components.WidgetLandingOverlayState
import com.example.ui.components.WidgetPickerOption
import com.example.ui.components.WidgetResizeFrameOverlay
import com.example.ui.components.computeWidgetDropAnchor
import com.example.ui.components.isDockEdgeIndex
import com.example.ui.components.launchGoogleWebSearch
import com.example.ui.components.loadWidgetPickerOptions
import com.example.ui.components.overviewMutedChrome
import com.example.ui.components.relativeBoundsTo
import com.example.ui.components.rememberInvocationHaloController
import com.example.ui.components.resolveDockEdgeConstrainedShape
import com.example.ui.components.resolveDrawerContainerColor
import com.example.ui.components.resolveLauncherOuterHorizontalPadding
import com.example.ui.components.resolveReiIconShape
import com.example.ui.drawer.DRAWER_MAX_INITIAL_VELOCITY
import com.example.ui.drawer.DrawerAutoCloseTweenSpec
import com.example.ui.drawer.DrawerAutoOpenTweenSpec
import com.example.ui.drawer.DrawerSpringSpec
import com.example.ui.drawer.OptimizedAppDrawer
import com.example.ui.drawer.OptimizedAppList
import com.example.ui.screens.CaptureWallpaperScreen
import com.example.ui.screens.HomeOnlyScreen
import com.example.ui.screens.HomeWithDrawerScreen
import com.example.ui.screens.InitialSetupScreen
import com.example.ui.screens.SettingsRoute
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.LightBackground
import com.example.ui.theme.RepixelUITheme
import com.example.ui.util.AppDebugLog
import com.example.ui.util.HapticsHelper
import com.example.ui.util.RepixelHaptics
import com.example.widgets.RepixelWidgetHost
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

private data class PendingWidgetTransform(
    val sourceApp: AppInfo?,
    val sourcePackageName: String,
    val sourcePlacement: HomeItemPlacement?,
    val targetPage: Int,
    val option: WidgetPickerOption,
    val appWidgetId: Int,
    val rebindingWidgetId: String? = null,
    val oldAppWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
)

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    // Strictly lazy: remains null unless DebugFlags.experimentalWidgetsEnabled is true.
    private var widgetHostState by mutableStateOf<RepixelWidgetHost?>(null)
    private var isActivityStarted: Boolean = false
    private var pendingWidgetTransform: PendingWidgetTransform? = null
    private var widgetReconcileJob: Job? = null
    private val attemptedAutoRebindKeys = mutableSetOf<String>()
    private var widgetSnackbarNotice by mutableStateOf<Pair<Long, Int>?>(null)
    private var widgetNoticeNonce: Long = 0L

    private val bindWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val pending = pendingWidgetTransform ?: return@registerForActivityResult
        if (result.resultCode == Activity.RESULT_OK) {
            val returnedId = result.data?.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                pending.appWidgetId,
            )?.takeIf { it != AppWidgetManager.INVALID_APPWIDGET_ID } ?: pending.appWidgetId
            widgetHostState?.invalidateProviderCache(returnedId)
            viewModel.syncAllocatedWidgetIds(widgetHostState?.getAllocatedAppWidgetIds())
            continueAfterWidgetBound(pending.copy(appWidgetId = returnedId))
        } else {
            cancelPendingWidgetTransform(showFailureNotice = true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        applyWallpaperWindowMode(
            useOwnOpaqueWallpaper = viewModel.useOwnWallpaperWithoutSystemZoom.value,
            opaqueBackgroundColor = resolveInitialOpaqueWindowBackgroundColor(),
        )

        // If Experimental Widgets is already enabled on cold start, initialize the host and sync
        // allocated appWidgetIds synchronously BEFORE setContent collects uiState so stale IDs
        // never trigger AppWidgetManager.getAppWidgetInfo() errors.
        if (viewModel.debugFlags.value.experimentalWidgetsEnabled) {
            ensureWidgetHostStarted(reason = "onCreateEnabled")
        }

        lifecycleScope.launch {
            viewModel.debugFlags
                .map { it.experimentalWidgetsEnabled }
                .distinctUntilChanged()
                .collect { enabled ->
                    if (enabled) {
                        ensureWidgetHostStarted(reason = "flagTransitionTrue")
                    } else {
                        teardownWidgetHost()
                    }
                }
        }
        lifecycleScope.launch {
            viewModel.orphanedWidgetIds.collect { widgetId ->
                widgetHostState?.deleteAppWidgetId(widgetId)
                viewModel.syncAllocatedWidgetIds(widgetHostState?.getAllocatedAppWidgetIds())
            }
        }

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val initialSetupState by viewModel.initialSetupState.collectAsStateWithLifecycle()
            val wallpaperBlurState by viewModel.wallpaperBlurState.collectAsStateWithLifecycle()
            val blurGlobalWallpaperInDrawerMode by viewModel.blurGlobalWallpaperInDrawerMode.collectAsStateWithLifecycle()
            val useOwnWallpaperWithoutSystemZoom by viewModel.useOwnWallpaperWithoutSystemZoom.collectAsStateWithLifecycle()
            val globalIconShape by viewModel.globalIconShape.collectAsStateWithLifecycle()
            val customIconShapes by viewModel.customIconShapes.collectAsStateWithLifecycle()
            val reiCustomShapes by viewModel.reiCustomShapes.collectAsStateWithLifecycle()
            val isReiEnabled by viewModel.isReiEnabled.collectAsStateWithLifecycle()
            val reiSeed by viewModel.reiSeed.collectAsStateWithLifecycle()
            val reiBaseShapeProbability by viewModel.reiBaseShapeProbability.collectAsStateWithLifecycle()
            val reiBaseShape by viewModel.reiBaseShape.collectAsStateWithLifecycle()
            val reiEnabledAccentShapes by viewModel.reiEnabledAccentShapes.collectAsStateWithLifecycle()
            val reiCategoryShapesEnabled by viewModel.reiCategoryShapesEnabled.collectAsStateWithLifecycle()
            val reiCategoryShapesConfig by viewModel.reiCategoryShapesConfig.collectAsStateWithLifecycle()
            val reiShapePhysicsEnabled by viewModel.reiShapePhysicsEnabled.collectAsStateWithLifecycle()
            val debugFlags by viewModel.debugFlags.collectAsStateWithLifecycle()
            val darkTheme = when (uiState.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            RepixelUITheme(
                darkTheme = darkTheme,
                dynamicColor = uiState.dynamicColorEnabled,
                usePixelSystemPalette = debugFlags.usePixelSystemPalette,
            ) {
                val shouldUseOwnWallpaperWindow = useOwnWallpaperWithoutSystemZoom &&
                    !uiState.isCapturingBlurWallpaper
                val opaqueWindowBackgroundColor = MaterialTheme.colorScheme.background.toArgb()
                LaunchedEffect(shouldUseOwnWallpaperWindow, opaqueWindowBackgroundColor) {
                    applyWallpaperWindowMode(
                        useOwnOpaqueWallpaper = shouldUseOwnWallpaperWindow,
                        opaqueBackgroundColor = opaqueWindowBackgroundColor,
                    )
                }
                RepixelLauncherRoot(
                    uiState = uiState,
                    loadIcon = viewModel::loadIcon,
                    getCachedIcon = viewModel::getCachedIcon,
                    onAppClick = viewModel::launchApp,
                    onAppLongClick = viewModel::showAppActions,
                    onOpenDrawer = viewModel::openDrawer,
                    onCloseDrawer = viewModel::closeDrawer,
                    onSearchQueryChanged = viewModel::onSearchQueryChanged,
                    onOpenSettings = viewModel::openSettings,
                    onCloseSettings = viewModel::closeSettings,
                    onSelectMode = viewModel::setLauncherMode,
                    onSelectGridSize = viewModel::setHomeGridSize,
                    onSelectIconSize = viewModel::setAppIconSizeOption,
                    onToggleShowHomeLabels = viewModel::setShowHomeAppLabels,
                    onToggleShowDrawerLabels = viewModel::setShowDrawerAppLabels,
                    onToggleShowDockBackground = viewModel::setShowDockBackground,
                    onSelectSearchSpherePosition = viewModel::setSearchSpherePosition,
                    onToggleHaptics = viewModel::setHapticsEnabled,
                    onTogglePixelEdge = viewModel::setPixelEdgeEnabled,
                    onSelectThemeMode = viewModel::setThemeMode,
                    onToggleDynamicColor = viewModel::setDynamicColorEnabled,
                    onOpenDefaultLauncherSettings = viewModel::openDefaultHomeSettings,
                    onToggleDockPin = viewModel::toggleDockPin,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::uninstallApp,
                    onOpenSystemWebSearch = { launchGoogleWebSearch(this@MainActivity) },
                    onDismissAppActions = viewModel::dismissAppActions,
                    onResetDock = viewModel::resetDock,
                    onDropOnHomeCell = viewModel::dropOnHomeCell,
                    onCommitHomePlacements = viewModel::commitWorkingHomePlacements,
                    onDropOnDockSlot = viewModel::dropOnDockSlot,
                    onRemoveFromHome = viewModel::removeFromHome,
                    onAddAppToHome = viewModel::addAppToHome,
                    onHomeNavigationStateChanged = viewModel::setHomeNavigationState,
                    onSetDefaultHomePage = viewModel::setDefaultHomePage,
                    onReorderHomePages = viewModel::reorderHomePages,
                    onAddHomePage = viewModel::addEmptyHomePage,
                    onDeleteEmptyHomePage = viewModel::deleteEmptyHomePage,
                    onToggleAutoArrangeHomeOnly = viewModel::setAutoArrangeHomeOnly,
                    onOpenWallpaperPicker = { launchSystemWallpaperPicker(this@MainActivity) },
                    onToggleInvocationHalo = viewModel::setInvocationHaloEnabled,
                    onSelectInvocationHaloStyle = viewModel::setInvocationHaloStyle,
                    onToggleEnhancedIcons = viewModel::setEnhancedIconsEnabled,
                    onToggleThemedIcons = viewModel::setThemedIconsEnabled,
                    onToggleDynamicIcons = viewModel::setDynamicIconsEnabled,
                    onToggleBevelEnabled = viewModel::setIconBevelEnabled,
                    onSelectBevelStrength = viewModel::setIconBevelStrength,
                    onToggleBevelSoftGlow = viewModel::setIconBevelSoftGlowEnabled,
                    blurredWallpaper = wallpaperBlurState.bitmap,
                    ownWallpaperBitmap = wallpaperBlurState.sharpBitmap,
                    wallpaperAccessState = wallpaperBlurState.accessState,
                    hasBlurWallpaperFile = wallpaperBlurState.hasBlurWallpaper,
                    onWallpaperPermissionGranted = viewModel::onWallpaperPermissionGranted,
                    onToggleRealBlur = viewModel::setRealBlurEnabled,
                    onStartCaptureBlurWallpaper = viewModel::startBlurWallpaperCapture,
                    onBlurPermissionDenied = viewModel::onBlurPermissionDenied,
                    onCompleteCaptureBlurWallpaper = viewModel::completeBlurWallpaperCapture,
                    onCancelCaptureBlurWallpaper = viewModel::cancelBlurWallpaperCapture,
                    onPostponeHomeBlurPrompt = viewModel::postponeHomeBlurPrompt,
                    onDismissBlurWallpaperOutdated = viewModel::dismissBlurWallpaperOutdated,
                    blurGlobalWallpaperInDrawerMode = blurGlobalWallpaperInDrawerMode,
                    onToggleBlurGlobalWallpaperInDrawerMode = viewModel::setBlurGlobalWallpaperInDrawerMode,
                    useOwnWallpaperWithoutSystemZoom = useOwnWallpaperWithoutSystemZoom,
                    onToggleUseOwnWallpaperWithoutSystemZoom = { enabled ->
                        applyWallpaperWindowMode(
                            useOwnOpaqueWallpaper = enabled && !uiState.isCapturingBlurWallpaper,
                            opaqueBackgroundColor = opaqueWindowBackgroundColor,
                        )
                        viewModel.setUseOwnWallpaperWithoutSystemZoom(enabled)
                    },
                    globalIconShape = globalIconShape,
                    customIconShapes = customIconShapes,
                    reiCustomShapes = reiCustomShapes,
                    onSelectCustomIconShape = viewModel::setCustomIconShape,
                    onResetCustomIconShape = viewModel::resetCustomIconShape,
                    onResetAllCustomIconShapes = viewModel::resetAllCustomIconShapes,
                    isReiEnabled = isReiEnabled,
                    reiSeed = reiSeed,
                    reiBaseShapeProbability = reiBaseShapeProbability,
                    reiBaseShape = reiBaseShape,
                    reiEnabledAccentShapes = reiEnabledAccentShapes,
                    reiCategoryShapesEnabled = reiCategoryShapesEnabled,
                    reiCategoryShapesConfig = reiCategoryShapesConfig,
                    reiShapePhysicsEnabled = reiShapePhysicsEnabled,
                    onToggleRei = viewModel::setReiEnabled,
                    onShuffleReiSeed = viewModel::shuffleReiSeed,
                    onChangeReiBaseShapeProbability = viewModel::setReiBaseShapeProbability,
                    onSelectReiBaseShape = viewModel::setReiBaseShape,
                    onToggleReiAccentShape = viewModel::toggleReiAccentShape,
                    onToggleReiCategoryShapes = viewModel::setReiCategoryShapesEnabled,
                    onToggleReiCategoryRuleEnabled = viewModel::setReiCategoryRuleEnabled,
                    onSaveReiCategoryRule = viewModel::saveReiCategoryRule,
                    onDeleteReiCategoryRule = viewModel::deleteReiCategoryRule,
                    onToggleReiShapePhysics = viewModel::setReiShapePhysicsEnabled,
                    debugFlags = debugFlags,
                    onChangeOptimizedDrawerOpacity = viewModel::setOptimizedDrawerOpacity,
                    onChangeIconDarkBevelOpacity = viewModel::setIconDarkBevelOpacity,
                    onToggleFuzzySearch = viewModel::setFuzzySearchEnabled,
                    onChangeFuzzyMinQueryLength = viewModel::setFuzzyMinQueryLength,
                    onChangeFuzzyMaxEdits = viewModel::setFuzzyMaxEdits,
                    onChangeOwnWallpaperResumeScale = viewModel::setOwnWallpaperResumeScale,
                    onToggleUsePixelSystemPalette = viewModel::setUsePixelSystemPalette,
                    onToggleExperimentalWidgets = { enabled ->
                        viewModel.setExperimentalWidgetsEnabled(enabled)
                        if (enabled) {
                            ensureWidgetHostStarted(reason = "settingsToggleOn")
                        } else {
                            teardownWidgetHost()
                        }
                    },
                    onToggleNewContextualMenu = viewModel::setNewContextualMenuEnabled,
                    widgetHost = if (debugFlags.experimentalWidgetsEnabled) widgetHostState else null,
                    onRequestAddWidget = ::beginAddWidgetFlow,
                    onRebindWidget = ::beginRebindWidgetFlow,
                    onRevertWidgetToIcon = ::handleRevertWidgetToIcon,
                    onRemoveWidget = ::handleRemoveWidget,
                    onCommitWidgetResize = viewModel::commitWidgetResize,
                    onCommitWidgetMove = viewModel::commitWidgetMove,
                    widgetSnackbarNotice = widgetSnackbarNotice,
                    onToggleAuraEnabled = viewModel::setAuraEnabled,
                    onToggleAuraSmartTimeSuggestions = viewModel::setAuraSmartTimeSuggestionsEnabled,
                    onToggleAuraEnhancedAccuracy = viewModel::setAuraEnhancedAccuracyEnabled,
                    onResetAuraUsageHistory = viewModel::resetAuraUsageHistory,
                    onSetContextMenuShortcutsExpanded = viewModel::setContextMenuShortcutsExpanded,
                    onToggleContextMenuHighLuminosity = viewModel::setContextMenuHighLuminosity,
                    onRecordRecentSearchApp = viewModel::recordRecentSearchApp,
                    onRecordSearchHistory = viewModel::recordSearchHistory,
                    onRecordRecentSearchShortcut = viewModel::recordRecentSearchShortcut,
                    isDarkTheme = darkTheme,
                    initialSetupState = initialSetupState,
                    onCompleteInitialSetup = viewModel::completeInitialSetup,
                )
            }
        }
    }

    private fun resolveInitialOpaqueWindowBackgroundColor(): Int {
        val isSystemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val initialDarkTheme = when (viewModel.uiState.value.themeMode) {
            ThemeMode.SYSTEM -> isSystemDark
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
        return (if (initialDarkTheme) DarkBackground else LightBackground).toArgb()
    }

    private fun applyWallpaperWindowMode(
        useOwnOpaqueWallpaper: Boolean,
        opaqueBackgroundColor: Int,
    ) {
        applyRepixelWallpaperWindowMode(
            window = window,
            useOwnOpaqueWallpaper = useOwnOpaqueWallpaper,
            opaqueBackgroundColor = opaqueBackgroundColor,
        )
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            viewModel.onHomePressed()
        }
    }

    override fun onStart() {
        super.onStart()
        isActivityStarted = true
        if (viewModel.debugFlags.value.experimentalWidgetsEnabled) {
            ensureWidgetHostStarted(reason = "onStart")
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshDefaultLauncherStatus()
        viewModel.refreshWallpaperBlur(fromResume = true)
        viewModel.refreshAuraTimeBlock()
    }

    override fun onStop() {
        isActivityStarted = false
        widgetHostState?.stopListening()
        val msg = "onStop hostNonNull=${widgetHostState != null} isListening=${widgetHostState?.isListening == true}"
        Log.d(RepixelWidgetHost.LOG_TAG, msg)
        AppDebugLog.log(RepixelWidgetHost.LOG_TAG, msg)
        super.onStop()
    }

    override fun onDestroy() {
        widgetReconcileJob?.cancel()
        widgetReconcileJob = null
        widgetHostState?.stopListening()
        widgetHostState?.clearViewCache()
        widgetHostState = null
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == RepixelWidgetHost.REQUEST_CODE_CONFIGURE_WIDGET) {
            val pending = pendingWidgetTransform ?: return
            if (resultCode == Activity.RESULT_OK) {
                finalizeWidgetPlacement(pending)
            } else {
                cancelPendingWidgetTransform(showFailureNotice = false)
            }
        }
    }

    private fun ensureWidgetHostStarted(reason: String = "unspecified"): RepixelWidgetHost? {
        if (!viewModel.debugFlags.value.experimentalWidgetsEnabled) {
            val msg = "ensureWidgetHostStarted($reason) skipped: experimentalWidgetsEnabled=false"
            Log.d(RepixelWidgetHost.LOG_TAG, msg)
            AppDebugLog.log(RepixelWidgetHost.LOG_TAG, msg)
            return null
        }
        val host = widgetHostState ?: RepixelWidgetHost(applicationContext).also {
            widgetHostState = it
        }
        val wasAlreadyListening = host.isListening
        // Start listening immediately whenever the feature is enabled (including on direct flag
        // transition and during ACTION_APPWIDGET_BIND/CONFIGURE ActivityResult before onStart).
        if (!wasAlreadyListening) {
            host.startListening()
            viewModel.syncAllocatedWidgetIds(host.getAllocatedAppWidgetIds())
        }
        scheduleUnboundWidgetReconciliation(host)
        val msg = "ensureWidgetHostStarted($reason) hostNonNull=true isListening=${host.isListening} isActivityStarted=$isActivityStarted"
        Log.d(RepixelWidgetHost.LOG_TAG, msg)
        AppDebugLog.log(RepixelWidgetHost.LOG_TAG, msg)
        return host
    }

    private fun scheduleUnboundWidgetReconciliation(host: RepixelWidgetHost) {
        if (widgetReconcileJob?.isActive == true) return
        widgetReconcileJob = lifecycleScope.launch {
            viewModel.uiState
                .map { state ->
                    (state.homeWidgets + state.homeOnlyWidgets).filter { it.providerInfo == null }
                }
                .distinctUntilChanged()
                .collect { unboundWidgets ->
                    if (!viewModel.debugFlags.value.experimentalWidgetsEnabled) return@collect
                    for (widget in unboundWidgets) {
                        val attemptKey = "${widget.id}:${widget.appWidgetId}"
                        if (!attemptedAutoRebindKeys.add(attemptKey)) continue
                        val installed = withContext(Dispatchers.IO) {
                            host.findInstalledProvider(widget.providerComponentKey)
                        } ?: continue
                        if (host.requiresConfiguration(installed)) continue
                        val newId = host.allocateAppWidgetId()
                        if (newId == AppWidgetManager.INVALID_APPWIDGET_ID) continue
                        val bound = host.bindAppWidgetIdIfAllowed(
                            appWidgetId = newId,
                            provider = installed.provider,
                            profile = installed.profile,
                        )
                        if (bound) {
                            host.invalidateProviderCache(newId)
                            val boundInfo = host.getBoundProviderInfo(newId)
                            if (boundInfo != null) {
                                if (widget.appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID &&
                                    widget.appWidgetId != newId
                                ) {
                                    host.deleteAppWidgetId(widget.appWidgetId)
                                }
                                viewModel.replaceWidgetAppWidgetId(
                                    widgetId = widget.id,
                                    newAppWidgetId = newId,
                                    boundProviderInfo = boundInfo,
                                )
                                viewModel.syncAllocatedWidgetIds(host.getAllocatedAppWidgetIds())
                                val msg = "Auto-rebound stale widget ${widget.id}: oldId=${widget.appWidgetId} -> newId=$newId"
                                Log.d(RepixelWidgetHost.LOG_TAG, msg)
                                AppDebugLog.log(RepixelWidgetHost.LOG_TAG, msg)
                            } else {
                                host.deleteAppWidgetId(newId)
                            }
                        } else {
                            host.deleteAppWidgetId(newId)
                        }
                    }
                }
        }
    }

    private fun teardownWidgetHost() {
        widgetReconcileJob?.cancel()
        widgetReconcileJob = null
        attemptedAutoRebindKeys.clear()
        cancelPendingWidgetTransform(showFailureNotice = false)
        widgetHostState?.stopListening()
        widgetHostState?.clearViewCache()
        widgetHostState = null
        viewModel.syncAllocatedWidgetIds(null)
        val msg = "teardownWidgetHost completed (hostNonNull=false isListening=false)"
        Log.d(RepixelWidgetHost.LOG_TAG, msg)
        AppDebugLog.log(RepixelWidgetHost.LOG_TAG, msg)
    }

    private fun beginAddWidgetFlow(
        sourceApp: AppInfo?,
        sourcePackageName: String,
        sourcePlacement: HomeItemPlacement?,
        targetPage: Int,
        option: WidgetPickerOption,
    ) {
        if (!viewModel.debugFlags.value.experimentalWidgetsEnabled) return
        val host = ensureWidgetHostStarted(reason = "beginAddWidgetFlow") ?: return
        val providerComponent = option.providerInfo?.provider
            ?: ComponentName.unflattenFromString(option.providerComponentKey)
        if (providerComponent == null) {
            emitWidgetNotice(R.string.widget_bind_failed_notice)
            return
        }
        val profile = option.providerInfo?.profile

        cancelPendingWidgetTransform(showFailureNotice = false)

        val appWidgetId = host.allocateAppWidgetId()
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            emitWidgetNotice(R.string.widget_bind_failed_notice)
            return
        }

        val pending = PendingWidgetTransform(
            sourceApp = sourceApp,
            sourcePackageName = sourceApp?.packageName ?: sourcePackageName,
            sourcePlacement = sourcePlacement,
            targetPage = targetPage,
            option = option,
            appWidgetId = appWidgetId,
        )
        val boundImmediately = host.bindAppWidgetIdIfAllowed(
            appWidgetId = appWidgetId,
            provider = providerComponent,
            profile = profile,
        )
        viewModel.syncAllocatedWidgetIds(host.getAllocatedAppWidgetIds())
        if (boundImmediately) {
            continueAfterWidgetBound(pending)
        } else {
            pendingWidgetTransform = pending
            runCatching {
                bindWidgetLauncher.launch(
                    host.createBindIntent(
                        appWidgetId = appWidgetId,
                        provider = providerComponent,
                        profile = profile,
                    )
                )
            }.onFailure {
                cancelPendingWidgetTransform(showFailureNotice = true)
            }
        }
    }

    private fun beginRebindWidgetFlow(widget: CellItem.Widget) {
        if (!viewModel.debugFlags.value.experimentalWidgetsEnabled) return
        val host = ensureWidgetHostStarted(reason = "beginRebindWidgetFlow") ?: return
        val installed = host.findInstalledProvider(widget.providerComponentKey)
        val providerComponent = installed?.provider
            ?: ComponentName.unflattenFromString(widget.providerComponentKey)
        if (providerComponent == null) {
            emitWidgetNotice(R.string.widget_bind_failed_notice)
            return
        }
        val profile = installed?.profile

        cancelPendingWidgetTransform(showFailureNotice = false)

        val newAppWidgetId = host.allocateAppWidgetId()
        if (newAppWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            emitWidgetNotice(R.string.widget_bind_failed_notice)
            return
        }

        val pending = PendingWidgetTransform(
            sourceApp = widget.sourceApp,
            sourcePackageName = widget.sourcePackageName,
            sourcePlacement = null,
            targetPage = widget.page,
            option = WidgetPickerOption(
                label = widget.label,
                providerComponentKey = widget.providerComponentKey,
                spanX = widget.spanX,
                spanY = widget.spanY,
                providerInfo = installed,
            ),
            appWidgetId = newAppWidgetId,
            rebindingWidgetId = widget.id,
            oldAppWidgetId = widget.appWidgetId,
        )
        val boundImmediately = host.bindAppWidgetIdIfAllowed(
            appWidgetId = newAppWidgetId,
            provider = providerComponent,
            profile = profile,
        )
        viewModel.syncAllocatedWidgetIds(host.getAllocatedAppWidgetIds())
        if (boundImmediately) {
            continueAfterWidgetBound(pending)
        } else {
            pendingWidgetTransform = pending
            runCatching {
                bindWidgetLauncher.launch(
                    host.createBindIntent(
                        appWidgetId = newAppWidgetId,
                        provider = providerComponent,
                        profile = profile,
                    )
                )
            }.onFailure {
                cancelPendingWidgetTransform(showFailureNotice = true)
            }
        }
    }

    private fun continueAfterWidgetBound(pending: PendingWidgetTransform) {
        val host = ensureWidgetHostStarted(reason = "continueAfterWidgetBound")
        if (host == null) {
            pendingWidgetTransform = pending
            cancelPendingWidgetTransform(showFailureNotice = true)
            return
        }
        host.invalidateProviderCache(pending.appWidgetId)
        val boundProviderInfo = host.getBoundProviderInfo(pending.appWidgetId)
        if (boundProviderInfo == null) {
            val msg = "continueAfterWidgetBound aborted: id=${pending.appWidgetId} is not bound in AppWidgetManager"
            Log.w(RepixelWidgetHost.LOG_TAG, msg)
            AppDebugLog.log(RepixelWidgetHost.LOG_TAG, msg)
            pendingWidgetTransform = pending
            cancelPendingWidgetTransform(showFailureNotice = true)
            return
        }
        if (host.requiresConfiguration(boundProviderInfo)) {
            pendingWidgetTransform = pending
            val launched = host.startConfigureActivity(
                activity = this,
                appWidgetId = pending.appWidgetId,
                requestCode = RepixelWidgetHost.REQUEST_CODE_CONFIGURE_WIDGET,
            )
            if (!launched) {
                cancelPendingWidgetTransform(showFailureNotice = true)
            }
            return
        }
        finalizeWidgetPlacement(pending)
    }

    private fun finalizeWidgetPlacement(pending: PendingWidgetTransform) {
        pendingWidgetTransform = null
        val host = ensureWidgetHostStarted(reason = "finalizeWidgetPlacement")
        host?.invalidateProviderCache(pending.appWidgetId)
        val boundInfo = host?.getBoundProviderInfo(pending.appWidgetId)
        if (host == null || boundInfo == null) {
            host?.deleteAppWidgetId(pending.appWidgetId)
            viewModel.syncAllocatedWidgetIds(host?.getAllocatedAppWidgetIds())
            emitWidgetNotice(R.string.widget_bind_failed_notice)
            return
        }
        val rebindingId = pending.rebindingWidgetId
        if (rebindingId != null) {
            if (pending.oldAppWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID &&
                pending.oldAppWidgetId != pending.appWidgetId
            ) {
                host.deleteAppWidgetId(pending.oldAppWidgetId)
            }
            viewModel.replaceWidgetAppWidgetId(
                widgetId = rebindingId,
                newAppWidgetId = pending.appWidgetId,
                boundProviderInfo = boundInfo,
            )
            viewModel.syncAllocatedWidgetIds(host.getAllocatedAppWidgetIds())
            return
        }
        val sourceApp = pending.sourceApp
        val sourcePkg = sourceApp?.packageName ?: pending.sourcePackageName
        if (sourcePkg.isBlank()) {
            host.deleteAppWidgetId(pending.appWidgetId)
            viewModel.syncAllocatedWidgetIds(host.getAllocatedAppWidgetIds())
            emitWidgetNotice(R.string.widget_bind_failed_notice)
            return
        }
        val pausedAutoArrange = viewModel.commitAddWidget(
            sourceApp = sourceApp,
            sourcePackageName = sourcePkg,
            sourcePlacement = pending.sourcePlacement,
            targetPage = pending.targetPage,
            appWidgetId = pending.appWidgetId,
            providerComponentKey = pending.option.providerComponentKey,
            spanX = pending.option.spanX,
            spanY = pending.option.spanY,
        )
        viewModel.syncAllocatedWidgetIds(host.getAllocatedAppWidgetIds())
        if (pausedAutoArrange) {
            emitWidgetNotice(R.string.widget_auto_arrange_paused_notice)
        }
    }

    private fun cancelPendingWidgetTransform(showFailureNotice: Boolean) {
        val pending = pendingWidgetTransform
        pendingWidgetTransform = null
        if (pending != null) {
            widgetHostState?.deleteAppWidgetId(pending.appWidgetId)
            viewModel.syncAllocatedWidgetIds(widgetHostState?.getAllocatedAppWidgetIds())
        }
        if (showFailureNotice) {
            emitWidgetNotice(R.string.widget_bind_failed_notice)
        }
    }

    private fun handleRevertWidgetToIcon(widget: CellItem.Widget) {
        widgetHostState?.deleteAppWidgetId(widget.appWidgetId)
        viewModel.syncAllocatedWidgetIds(widgetHostState?.getAllocatedAppWidgetIds())
        viewModel.revertWidgetToIcon(widget)
    }

    private fun handleRemoveWidget(widget: CellItem.Widget) {
        widgetHostState?.deleteAppWidgetId(widget.appWidgetId)
        viewModel.syncAllocatedWidgetIds(widgetHostState?.getAllocatedAppWidgetIds())
        viewModel.removeWidget(widget)
    }

    private fun emitWidgetNotice(messageResId: Int) {
        widgetNoticeNonce++
        widgetSnackbarNotice = widgetNoticeNonce to messageResId
    }

}

internal object StatusBarAppearanceHelper {
    fun supportsDarkStatusBarText(colors: WallpaperColors?): Boolean? {
        if (colors == null) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (colors.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            colors.primaryColor.luminance() >= 0.55f
        } else {
            null
        }
    }

    fun shouldUseLightStatusBars(
        isDarkTheme: Boolean,
        isSettingsOpen: Boolean,
        launcherMode: LauncherMode,
        isDrawerOpen: Boolean,
        drawerProgress: Float,
        wallpaperSupportsDarkText: Boolean?,
        isInitialSetupVisible: Boolean = false,
    ): Boolean {
        val useThemeSurfaceContrast = isInitialSetupVisible || isSettingsOpen || (
            launcherMode == LauncherMode.APP_DRAWER &&
                (isDrawerOpen || drawerProgress >= 0.5f)
            )
        return if (useThemeSurfaceContrast) {
            !isDarkTheme
        } else {
            wallpaperSupportsDarkText ?: !isDarkTheme
        }
    }

    fun applyLightStatusBars(window: Window?, view: View, isLightStatusBars: Boolean) {
        if (window == null) return
        WindowInsetsControllerCompat(window, view).isAppearanceLightStatusBars = isLightStatusBars
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

internal fun applyRepixelWallpaperWindowMode(
    window: Window,
    useOwnOpaqueWallpaper: Boolean,
    opaqueBackgroundColor: Int,
) {
    if (useOwnOpaqueWallpaper) {
        val solidColor = opaqueBackgroundColor or Color.BLACK
        // Set the opaque window background first so PhoneWindow.installDecor()/generateLayout()
        // applies the XML theme attributes before we clear FLAG_SHOW_WALLPAPER.
        if ((window.decorView.background as? ColorDrawable)?.color != solidColor) {
            window.setBackgroundDrawable(ColorDrawable(solidColor))
        }
        window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.setFormat(PixelFormat.OPAQUE)
    } else {
        if ((window.decorView.background as? ColorDrawable)?.color != Color.TRANSPARENT) {
            window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.setFormat(PixelFormat.TRANSLUCENT)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        window.isStatusBarContrastEnforced = false
        window.isNavigationBarContrastEnforced = false
    }
}

private data class ShapePickerTarget(
    val app: AppInfo,
    val dockSlotIndex: Int? = null,
)

@Composable
fun RepixelLauncherRoot(
    uiState: LauncherUiState,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    onAppClick: (AppInfo) -> Boolean,
    onAppLongClick: (AppInfo) -> Unit,
    onOpenDrawer: () -> Unit,
    onCloseDrawer: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onCloseSettings: () -> Unit,
    onSelectMode: (LauncherMode) -> Unit,
    onSelectGridSize: (HomeGridSize) -> Unit,
    onSelectIconSize: (AppIconSizeOption) -> Unit,
    onToggleShowHomeLabels: (Boolean) -> Unit,
    onToggleShowDrawerLabels: (Boolean) -> Unit = {},
    onToggleShowDockBackground: (Boolean) -> Unit = {},
    onSelectSearchSpherePosition: (SearchSpherePosition) -> Unit = {},
    onToggleHaptics: (Boolean) -> Unit = {},
    onTogglePixelEdge: (Boolean) -> Unit = {},
    onSelectThemeMode: (ThemeMode) -> Unit = {},
    onToggleDynamicColor: (Boolean) -> Unit = {},
    onOpenDefaultLauncherSettings: () -> Boolean,
    onToggleDockPin: (AppInfo) -> Boolean,
    onOpenAppInfo: (AppInfo) -> Boolean,
    onUninstallApp: (AppInfo) -> Boolean = { false },
    onOpenSystemWebSearch: () -> Boolean = { false },
    onDismissAppActions: () -> Unit,
    onResetDock: () -> Unit,
    onDropOnHomeCell: (AppInfo, DragSource, HomeItemPlacement?, Int?, Int, Int, Int) -> Unit = { _, _, _, _, _, _, _ -> },
    onCommitHomePlacements: ((List<HomeItemPlacement>, DragSource, Int?) -> Unit)? = null,
    onDropOnDockSlot: (AppInfo, DragSource, HomeItemPlacement?, Int?, Int) -> Unit = { _, _, _, _, _ -> },
    onRemoveFromHome: (HomeItemPlacement) -> Unit = {},
    onAddAppToHome: (AppInfo, Int) -> Unit = { _, _ -> },
    onHomeNavigationStateChanged: (HomeNavigationState) -> Unit = {},
    onSetDefaultHomePage: (Int) -> Unit = {},
    onReorderHomePages: (fromPage: Int, toPage: Int) -> Unit = { _, _ -> },
    onAddHomePage: (() -> Int)? = null,
    onDeleteEmptyHomePage: (Int) -> Unit = {},
    onToggleAutoArrangeHomeOnly: (Boolean) -> Unit = {},
    onOpenWallpaperPicker: (() -> Boolean)? = null,
    onToggleInvocationHalo: (Boolean) -> Unit = {},
    onSelectInvocationHaloStyle: (InvocationHaloStyle) -> Unit = {},
    onToggleEnhancedIcons: (Boolean) -> Unit = {},
    onToggleThemedIcons: (Boolean) -> Unit = {},
    onToggleDynamicIcons: (Boolean) -> Unit = {},
    onToggleBevelEnabled: (Boolean) -> Unit = {},
    onSelectBevelStrength: (IconBevelStrength) -> Unit = {},
    onToggleBevelSoftGlow: (Boolean) -> Unit = {},
    blurredWallpaper: ImageBitmap? = null,
    ownWallpaperBitmap: ImageBitmap? = null,
    wallpaperAccessState: WallpaperAccessState = WallpaperAccessState.PERMISSION_REQUIRED,
    hasBlurWallpaperFile: Boolean = false,
    onWallpaperPermissionGranted: () -> Unit = {},
    onToggleRealBlur: (Boolean) -> Unit = {},
    onStartCaptureBlurWallpaper: () -> Unit = {},
    onBlurPermissionDenied: () -> Unit = {},
    onCompleteCaptureBlurWallpaper: suspend (Uri) -> Boolean = { false },
    onCancelCaptureBlurWallpaper: () -> Unit = {},
    onPostponeHomeBlurPrompt: () -> Unit = {},
    onDismissBlurWallpaperOutdated: () -> Unit = {},
    blurGlobalWallpaperInDrawerMode: Boolean = false,
    onToggleBlurGlobalWallpaperInDrawerMode: (Boolean) -> Unit = {},
    useOwnWallpaperWithoutSystemZoom: Boolean = false,
    onToggleUseOwnWallpaperWithoutSystemZoom: (Boolean) -> Unit = {},
    globalIconShape: IconShape = IconShape.DEFAULT_BASE_SHAPE,
    customIconShapes: Map<String, IconShape> = emptyMap(),
    reiCustomShapes: Map<String, IconShape> = emptyMap(),
    onSelectCustomIconShape: (String, IconShape) -> Unit = { _, _ -> },
    onResetCustomIconShape: (String) -> Unit = {},
    onResetAllCustomIconShapes: () -> Unit = {},
    isReiEnabled: Boolean = true,
    reiSeed: Long = DEFAULT_REI_SEED,
    reiBaseShapeProbability: Int = DEFAULT_REI_BASE_SHAPE_PROBABILITY,
    reiBaseShape: IconShape = IconShape.DEFAULT_BASE_SHAPE,
    reiEnabledAccentShapes: Set<IconShape> = IconShape.defaultReiEnabledAccentShapes(reiBaseShape),
    reiCategoryShapesEnabled: Boolean = false,
    reiCategoryShapesConfig: ReiCategoryShapesConfig = ReiCategoryShapesConfig(),
    reiShapePhysicsEnabled: Boolean = false,
    onToggleRei: (Boolean) -> Unit = {},
    onShuffleReiSeed: () -> Unit = {},
    onChangeReiBaseShapeProbability: (Int) -> Unit = {},
    onSelectReiBaseShape: (IconShape) -> Unit = {},
    onToggleReiAccentShape: (IconShape) -> Unit = {},
    onToggleReiCategoryShapes: (Boolean) -> Unit = {},
    onToggleReiCategoryRuleEnabled: (String, Boolean) -> Unit = { _, _ -> },
    onSaveReiCategoryRule: (ReiCategoryRule) -> Unit = {},
    onDeleteReiCategoryRule: (String) -> Unit = {},
    onToggleReiShapePhysics: (Boolean) -> Unit = {},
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
    widgetHost: RepixelWidgetHost? = null,
    onRequestAddWidget: (AppInfo?, String, HomeItemPlacement?, Int, WidgetPickerOption) -> Unit = { _, _, _, _, _ -> },
    onRebindWidget: (CellItem.Widget) -> Unit = {},
    onRevertWidgetToIcon: (CellItem.Widget) -> Unit = {},
    onRemoveWidget: (CellItem.Widget) -> Unit = {},
    onCommitWidgetResize: (widgetId: String, newCol: Int, newRow: Int, newSpanX: Int, newSpanY: Int, resizeBounds: WidgetResizeBounds?) -> Boolean = { _, _, _, _, _, _ -> false },
    onCommitWidgetMove: (widgetId: String, targetPage: Int, targetCol: Int, targetRow: Int) -> Boolean = { _, _, _, _ -> false },
    widgetSnackbarNotice: Pair<Long, Int>? = null,
    hasAppWidgetsOverride: Boolean? = null,
    widgetPickerOptionsOverride: List<WidgetPickerOption>? = null,
    allAppsWidgetGroupsOverride: List<WidgetAppGroup>? = null,
    onToggleAuraEnabled: (Boolean) -> Unit = {},
    onToggleAuraSmartTimeSuggestions: (Boolean) -> Unit = {},
    onToggleAuraEnhancedAccuracy: (Boolean) -> Unit = {},
    onResetAuraUsageHistory: () -> Unit = {},
    onSetContextMenuShortcutsExpanded: (Boolean) -> Unit = {},
    onToggleContextMenuHighLuminosity: (Boolean) -> Unit = {},
    onRecordRecentSearchApp: (AppInfo) -> Unit = {},
    onRecordSearchHistory: (SearchHistoryEntry) -> Unit = {},
    onRecordRecentSearchShortcut: (RecentShortcutEntry) -> Unit = {},
    appShortcutsSearchProviderOverride: AppShortcutsSearchProvider? = null,
    onLaunchShortcutOverride: ((LocalSearchResult.Shortcut) -> Boolean)? = null,
    wallpaperSupportsDarkTextOverride: Boolean? = null,
    isImeVisibleOverride: (() -> Boolean)? = null,
    isDarkTheme: Boolean = false,
    initialSetupState: InitialSetupState = InitialSetupState.Completed,
    onCompleteInitialSetup: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val effectiveDockSlots = remember(uiState.dockSlots, uiState.dockApps) {
        if (uiState.dockSlots.any { it != null } || uiState.dockApps.isEmpty()) {
            List(4) { idx -> uiState.dockSlots.getOrNull(idx) }
        } else {
            List(4) { idx -> uiState.dockApps.getOrNull(idx) }
        }
    }
    val effectiveHomeOnlyItems = remember(
        uiState.homeOnlyItems,
        uiState.homeOnlyWidgets,
        uiState.allApps,
        uiState.homeGridSize,
        effectiveDockSlots,
        debugFlags.experimentalWidgetsEnabled,
    ) {
        val dockKeys = effectiveDockSlots.mapNotNull { it?.componentKey }.toSet()
        if (uiState.homeOnlyItems.isNotEmpty() || uiState.allApps.isEmpty()) {
            if (dockKeys.isEmpty()) {
                uiState.homeOnlyItems
            } else {
                uiState.homeOnlyItems.filterNot { it.app.componentKey in dockKeys }
            }
        } else {
            val blocked = if (debugFlags.experimentalWidgetsEnabled && uiState.homeOnlyWidgets.isNotEmpty()) {
                LauncherLayoutEngine.cellItemWidgetsOccupiedCells(uiState.homeOnlyWidgets, uiState.homeGridSize)
            } else {
                emptySet()
            }
            LauncherLayoutEngine.resolveHomeOnlyItems(
                savedPlacements = null,
                allApps = uiState.allApps,
                gridSize = uiState.homeGridSize,
                dockComponentKeys = dockKeys,
                blockedCells = blocked,
            )
        }
    }

    var dragState by remember { mutableStateOf(DragState()) }
    var activeDraggingItemId by remember { mutableStateOf<String?>(null) }
    // Ephemeral preview layout recomputed strictly from originalItems on every hover change
    var previewItems by remember { mutableStateOf<List<ResolvedHomeItem>?>(null) }
    // Immutable saved layout captured at drag start so moving away auto-reverts displaced icons
    var originalItems by remember { mutableStateOf<List<ResolvedHomeItem>?>(null) }
    // Synchronous post-landing bridge keeping exact committed order until uiState catches up
    var committedOverrideItems by remember { mutableStateOf<List<ResolvedHomeItem>?>(null) }
    // Synchronous post-landing bridge keeping exact committed widget order/positions until uiState catches up
    var committedOverrideWidgets by remember { mutableStateOf<List<CellItem.Widget>?>(null) }
    var lastAppliedHoverCell by remember { mutableStateOf<DropTarget.HomeCell?>(null) }
    var landingOverlayState by remember { mutableStateOf<HomeLandingOverlayState?>(null) }
    var dragInitialIconTopLeft by remember { mutableStateOf<Offset?>(null) }
    var activeDraggedIconAnchor by remember { mutableStateOf<Pair<Triple<Int, Int, Int>, Offset>?>(null) }
    var dropImpactEvent by remember { mutableStateOf<HomeDropImpactEvent?>(null) }
    var dropImpactNonce by remember { mutableLongStateOf(0L) }
    var homeContextMenuState by remember { mutableStateOf<HomeContextMenuState?>(null) }
    var widgetContextMenuState by remember { mutableStateOf<WidgetContextMenuState?>(null) }
    var activeResizeWidgetId by remember { mutableStateOf<String?>(null) }
    var previewWidgetOverride by remember { mutableStateOf<CellItem.Widget?>(null) }
    var previewItemsForWidget by remember { mutableStateOf<List<ResolvedHomeItem>?>(null) }
    var widgetDragState by remember { mutableStateOf(WidgetDragState()) }
    var widgetDragFingerPosition by remember { mutableStateOf(Offset.Zero) }
    var widgetDragSnapshot by remember { mutableStateOf<ImageBitmap?>(null) }
    var widgetLandingState by remember { mutableStateOf<WidgetLandingOverlayState?>(null) }
    var lastValidWidgetDragAnchor by remember { mutableStateOf<Triple<Int, Int, Int>?>(null) }
    var homeGridMetrics by remember { mutableStateOf(HomeGridLayoutMetrics()) }
    var becomeWidgetPickerTarget by remember { mutableStateOf<Pair<AppInfo, HomeItemPlacement?>?>(null) }
    var becomeWidgetPickerOptions by remember { mutableStateOf<List<WidgetPickerOption>?>(null) }
    var allAppsWidgetsTargetPage by remember { mutableStateOf<Int?>(null) }
    var allAppsWidgetGroups by remember { mutableStateOf<List<WidgetAppGroup>?>(null) }
    var isAllAppsWidgetsLoading by remember { mutableStateOf(false) }
    var shapePickerTarget by remember { mutableStateOf<ShapePickerTarget?>(null) }

    val activeHomeWidgets = if (debugFlags.experimentalWidgetsEnabled) {
        uiState.homeWidgets
    } else {
        emptyList()
    }
    val activeHomeOnlyWidgets = if (debugFlags.experimentalWidgetsEnabled) {
        uiState.homeOnlyWidgets
    } else {
        emptyList()
    }
    val rawActiveModeWidgets = if (uiState.launcherMode == LauncherMode.HOME_ONLY) {
        activeHomeOnlyWidgets
    } else {
        activeHomeWidgets
    }
    val activeModeWidgets = if (debugFlags.experimentalWidgetsEnabled && committedOverrideWidgets != null) {
        committedOverrideWidgets!!
    } else {
        rawActiveModeWidgets
    }
    val liveUiStateRef = rememberUpdatedState(uiState)
    val liveHomeOnlyItemsRef = rememberUpdatedState(effectiveHomeOnlyItems)
    val liveActiveModeWidgetsRef = rememberUpdatedState(activeModeWidgets)
    val activeWidgetBlockedCells = remember(activeModeWidgets, uiState.homeGridSize) {
        LauncherLayoutEngine.cellItemWidgetsOccupiedCells(activeModeWidgets, uiState.homeGridSize)
    }

    LaunchedEffect(
        debugFlags.experimentalWidgetsEnabled,
        uiState.isDrawerOpen,
        uiState.isSettingsOpen,
        uiState.homeNavigationState,
    ) {
        if (!debugFlags.experimentalWidgetsEnabled ||
            uiState.isDrawerOpen ||
            uiState.isSettingsOpen ||
            uiState.homeNavigationState != HomeNavigationState.Home
        ) {
            widgetContextMenuState = null
            activeResizeWidgetId = null
            previewWidgetOverride = null
            previewItemsForWidget = null
            if (!debugFlags.experimentalWidgetsEnabled) {
                committedOverrideWidgets = null
            }
            widgetDragState = WidgetDragState()
            widgetDragFingerPosition = Offset.Zero
            widgetDragSnapshot = null
            widgetLandingState = null
            lastValidWidgetDragAnchor = null
        }
        if (!debugFlags.experimentalWidgetsEnabled ||
            uiState.isSettingsOpen ||
            uiState.homeNavigationState != HomeNavigationState.Home
        ) {
            becomeWidgetPickerTarget = null
            becomeWidgetPickerOptions = null
        }
        if (!debugFlags.experimentalWidgetsEnabled ||
            uiState.isSettingsOpen ||
            uiState.homeNavigationState != HomeNavigationState.PageOverviewCarousel
        ) {
            allAppsWidgetsTargetPage = null
            allAppsWidgetGroups = null
            isAllAppsWidgetsLoading = false
        }
    }

    LaunchedEffect(
        becomeWidgetPickerTarget,
        widgetHost,
        uiState.homeGridSize,
        widgetPickerOptionsOverride,
    ) {
        val target = becomeWidgetPickerTarget
        if (target == null) {
            becomeWidgetPickerOptions = null
            return@LaunchedEffect
        }
        if (widgetPickerOptionsOverride != null) {
            becomeWidgetPickerOptions = widgetPickerOptionsOverride
            return@LaunchedEffect
        }
        val providers = withContext(Dispatchers.IO) {
            widgetHost?.getInstalledProvidersForPackage(target.first.packageName).orEmpty()
        }
        becomeWidgetPickerOptions = loadWidgetPickerOptions(
            context = context,
            providers = providers,
            gridSize = uiState.homeGridSize,
            gridMetrics = homeGridMetrics.takeIf { it.isValid },
        )
    }

    LaunchedEffect(
        allAppsWidgetsTargetPage,
        widgetHost,
        uiState.allApps,
        uiState.homeGridSize,
        allAppsWidgetGroupsOverride,
    ) {
        val targetPage = allAppsWidgetsTargetPage
        if (targetPage == null) {
            allAppsWidgetGroups = null
            isAllAppsWidgetsLoading = false
            return@LaunchedEffect
        }
        if (allAppsWidgetGroupsOverride != null) {
            allAppsWidgetGroups = allAppsWidgetGroupsOverride
            isAllAppsWidgetsLoading = false
            return@LaunchedEffect
        }
        isAllAppsWidgetsLoading = true
        val providers = withContext(Dispatchers.IO) {
            widgetHost?.getAllInstalledProviders().orEmpty()
        }
        allAppsWidgetGroups = loadAllAppsWidgetGroups(
            context = context,
            providers = providers,
            allApps = uiState.allApps,
            gridSize = uiState.homeGridSize,
            gridMetrics = homeGridMetrics.takeIf { it.isValid },
        )
        isAllAppsWidgetsLoading = false
    }

    LaunchedEffect(widgetSnackbarNotice) {
        val notice = widgetSnackbarNotice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(context.getString(notice.second))
    }
    var rootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var rootLayoutSize by remember { mutableStateOf(IntSize.Zero) }
    var removeZoneBounds by remember { mutableStateOf<Rect?>(null) }
    var homeGridBounds by remember { mutableStateOf<Rect?>(null) }
    var resolvedHomeGridIconSize by remember { mutableStateOf<Dp?>(null) }
    var currentHomePage by remember { mutableIntStateOf(0) }
    var dockBounds by remember { mutableStateOf<Rect?>(null) }
    var searchBarBounds by remember { mutableStateOf<Rect?>(null) }
    var searchPillBounds by remember { mutableStateOf<Rect?>(null) }
    val dockSlotBounds = remember { mutableStateMapOf<Int, Rect>() }
    val invocationHaloController = rememberInvocationHaloController(scope)

    // Launcher Home navigation state (Home / EditGrid / PageOverviewCarousel) synced with ViewModel
    var localNavState by remember { mutableStateOf(uiState.homeNavigationState) }
    var localDefaultHomePage by remember { mutableIntStateOf(uiState.defaultHomePage) }
    var localExplicitEmptyPages by remember { mutableStateOf(uiState.explicitEmptyPages) }
    var requestedPageJump by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var pageJumpNonce by remember { mutableIntStateOf(0) }
    val pageSnapshotCache = remember { HomePageSnapshotCache() }

    LaunchedEffect(activeModeWidgets) {
        pageSnapshotCache.clear()
    }

    LaunchedEffect(uiState.homeNavigationState) {
        localNavState = uiState.homeNavigationState
    }
    LaunchedEffect(uiState.defaultHomePage) {
        localDefaultHomePage = uiState.defaultHomePage
    }
    LaunchedEffect(uiState.explicitEmptyPages) {
        localExplicitEmptyPages = uiState.explicitEmptyPages
    }

    fun updateHomeNavigationState(next: HomeNavigationState) {
        localNavState = next
        onHomeNavigationStateChanged(next)
    }

    // 1:1 interactive drawer state (0f = closed, 1f = fully open)
    val drawerProgress = remember { Animatable(if (uiState.isDrawerOpen) 1f else 0f) }
    var isDrawerInteractivelyDragging by remember { mutableStateOf(false) }
    var shouldFocusDrawerSearch by remember { mutableStateOf(false) }
    var isDrawerSearchFocused by remember { mutableStateOf(false) }
    var drawerSurfaceMode by remember { mutableStateOf(DrawerSurfaceMode.DRAWER) }
    var isHomeOnlySearchOpen by remember { mutableStateOf(false) }

    val hostActivity = remember(context) { context.findActivity() }
    var wallpaperSupportsDarkText by remember(context, wallpaperSupportsDarkTextOverride) {
        mutableStateOf(
            wallpaperSupportsDarkTextOverride ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                val wm = runCatching { WallpaperManager.getInstance(context) }.getOrNull()
                val initialColors = runCatching {
                    wm?.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                }.getOrNull()
                StatusBarAppearanceHelper.supportsDarkStatusBarText(initialColors)
            } else {
                null
            }
        )
    }

    val latestUiState by rememberUpdatedState(uiState)
    val latestDebugFlags by rememberUpdatedState(debugFlags)
    val fuzzyConfigProvider = remember {
        { FuzzySearchConfig.from(latestDebugFlags) }
    }

    val installedAppsSearchProvider = remember {
        InstalledAppsSearchProvider(
            appsProvider = { latestUiState.allApps },
            fuzzyConfigProvider = fuzzyConfigProvider,
        )
    }
    val appShortcutsSearchProvider = remember(context, appShortcutsSearchProviderOverride) {
        appShortcutsSearchProviderOverride ?: AppShortcutsSearchProvider(
            context = context,
            appsProvider = { latestUiState.allApps },
            isEnabled = true,
            fuzzyConfigProvider = fuzzyConfigProvider,
        )
    }
    val systemSettingsSearchProvider = remember(context) {
        SystemSettingsSearchProvider(
            context = context,
            isEnabled = true,
            fuzzyConfigProvider = fuzzyConfigProvider,
        )
    }
    val localSearchEngine = remember(
        installedAppsSearchProvider,
        appShortcutsSearchProvider,
        systemSettingsSearchProvider,
    ) {
        LocalSearchEngine(
            providers = listOf(
                installedAppsSearchProvider,
                appShortcutsSearchProvider,
                systemSettingsSearchProvider,
                ContactsSearchProvider(isEnabled = false),
                FilesSearchProvider(isEnabled = false),
            ),
            debounceMs = LocalSearchEngine.DEFAULT_DEBOUNCE_MS,
        )
    }
    val shortcutIndexVersion by appShortcutsSearchProvider.indexVersion.collectAsStateWithLifecycle()
    LaunchedEffect(appShortcutsSearchProvider, uiState.allApps, uiState.isDefaultLauncher) {
        if (uiState.allApps.isNotEmpty()) {
            appShortcutsSearchProvider.refreshIndex(
                force = uiState.isDefaultLauncher && !appShortcutsSearchProvider.hasHostPermissionSnapshot,
            )
        }
    }
    var localSearchState by remember {
        mutableStateOf(
            LocalSearchUiState(
                query = uiState.searchQuery,
                sections = installedAppsSearchProvider.searchSync(uiState.searchQuery)
                    .takeIf { it.isNotEmpty() }
                    ?.let { listOf(LocalSearchSection(LocalSearchSource.APPS, it)) }
                    .orEmpty(),
                activeSources = localSearchEngine.activeSources,
                isSearching = false,
            ),
        )
    }
    LaunchedEffect(
        localSearchEngine,
        uiState.allApps,
        shortcutIndexVersion,
        debugFlags.fuzzySearchEnabled,
        debugFlags.fuzzyMinQueryLength,
        debugFlags.fuzzyMaxEdits,
    ) {
        localSearchEngine
            .observe(snapshotFlow { latestUiState.searchQuery })
            .collect { updatedState ->
                localSearchState = updatedState
            }
    }

    if (wallpaperSupportsDarkTextOverride == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        DisposableEffect(context) {
            val wm = runCatching { WallpaperManager.getInstance(context) }.getOrNull()
            fun refreshWallpaperColors(explicitColors: WallpaperColors? = null) {
                val resolvedColors = explicitColors ?: runCatching {
                    wm?.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                }.getOrNull()
                wallpaperSupportsDarkText = StatusBarAppearanceHelper.supportsDarkStatusBarText(resolvedColors)
            }

            refreshWallpaperColors()

            val colorsListener = if (wm != null) {
                WallpaperManager.OnColorsChangedListener { colors: WallpaperColors?, which: Int ->
                    if ((which and WallpaperManager.FLAG_SYSTEM) != 0) {
                        refreshWallpaperColors(colors)
                    }
                }.also { listener ->
                    runCatching {
                        wm.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
                    }
                }
            } else {
                null
            }

            onDispose {
                if (wm != null && colorsListener != null) {
                    runCatching { wm.removeOnColorsChangedListener(colorsListener) }
                }
            }
        }
    } else {
        LaunchedEffect(wallpaperSupportsDarkTextOverride) {
            if (wallpaperSupportsDarkTextOverride != null) {
                wallpaperSupportsDarkText = wallpaperSupportsDarkTextOverride
            }
        }
    }

    LaunchedEffect(
        hostActivity,
        view,
        isDarkTheme,
        uiState.isSettingsOpen,
        uiState.launcherMode,
        uiState.isDrawerOpen,
        drawerProgress,
        wallpaperSupportsDarkText,
        initialSetupState.isVisible,
    ) {
        snapshotFlow {
            StatusBarAppearanceHelper.shouldUseLightStatusBars(
                isDarkTheme = isDarkTheme,
                isSettingsOpen = uiState.isSettingsOpen,
                launcherMode = uiState.launcherMode,
                isDrawerOpen = uiState.isDrawerOpen,
                drawerProgress = drawerProgress.value,
                wallpaperSupportsDarkText = wallpaperSupportsDarkText,
                isInitialSetupVisible = initialSetupState.isVisible,
            )
        }
            .distinctUntilChanged()
            .collect { isLightStatusBars ->
                StatusBarAppearanceHelper.applyLightStatusBars(
                    window = hostActivity?.window,
                    view = view,
                    isLightStatusBars = isLightStatusBars,
                )
            }
    }

    val hasSavedBlurWallpaper = uiState.hasBlurWallpaper || hasBlurWallpaperFile
    val useBlurredSurfaces = uiState.blurEnabled && hasSavedBlurWallpaper && blurredWallpaper != null
    val effectiveBlurredWallpaper = if (useBlurredSurfaces) blurredWallpaper else null
    val isHomeOnlyMode = uiState.launcherMode == LauncherMode.HOME_ONLY
    val shouldBlurGlobalWallpaper = FrostedGlassTokens.shouldBlurGlobalWallpaper(
        hasWallpaperScreenshot = useBlurredSurfaces,
        isHomeOnlyMode = isHomeOnlyMode,
        blurGlobalWallpaperInDrawerMode = blurGlobalWallpaperInDrawerMode,
    )

    val maxWindowBlurPx = with(density) { 24.dp.toPx().roundToInt() }.coerceAtLeast(0)
    val shouldApplyDynamicWindowBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        useBlurredSurfaces &&
        !uiState.isSettingsOpen &&
        !uiState.isCapturingBlurWallpaper &&
        uiState.launcherMode == LauncherMode.APP_DRAWER

    var appliedWindowBlurRadius by remember(hostActivity) { mutableIntStateOf(0) }
    if (shouldApplyDynamicWindowBlur && hostActivity != null) {
        LaunchedEffect(hostActivity, drawerProgress, maxWindowBlurPx) {
            snapshotFlow {
                val p = drawerProgress.value.coerceIn(0f, 1f)
                if (p <= 0.005f) {
                    0
                } else {
                    ((p * maxWindowBlurPx).roundToInt() / 2) * 2
                }
            }
                .distinctUntilChanged()
                .collect { radiusPx ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && radiusPx != appliedWindowBlurRadius) {
                        runCatching {
                            val wm = hostActivity.windowManager
                            if (wm != null && wm.isCrossWindowBlurEnabled) {
                                hostActivity.window.setBackgroundBlurRadius(radiusPx)
                                appliedWindowBlurRadius = radiusPx
                            }
                        }
                    }
                }
        }
        DisposableEffect(hostActivity) {
            onDispose {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && appliedWindowBlurRadius != 0) {
                    runCatching { hostActivity.window.setBackgroundBlurRadius(0) }
                    appliedWindowBlurRadius = 0
                }
            }
        }
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && hostActivity != null && appliedWindowBlurRadius != 0) {
        LaunchedEffect(hostActivity, shouldApplyDynamicWindowBlur) {
            runCatching { hostActivity.window.setBackgroundBlurRadius(0) }
            appliedWindowBlurRadius = 0
        }
    }

    val isOverviewVisible = !uiState.isSettingsOpen &&
        !uiState.isCapturingBlurWallpaper &&
        !uiState.isDrawerOpen &&
        localNavState == HomeNavigationState.PageOverviewCarousel
    val overviewProgress by animateFloatAsState(
        targetValue = if (isOverviewVisible) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.86f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "home_overview_zoom_progress",
    )

    BackHandler(
        enabled = !uiState.isSettingsOpen &&
            !uiState.isDrawerOpen &&
            localNavState == HomeNavigationState.EditGrid,
    ) {
        updateHomeNavigationState(HomeNavigationState.Home)
    }

    LaunchedEffect(uiState.hapticsEnabled) {
        HapticsHelper.isEnabled = uiState.hapticsEnabled
    }

    LaunchedEffect(uiState.invocationHaloEnabled) {
        if (!uiState.invocationHaloEnabled) {
            invocationHaloController.resetImmediate()
        }
    }

    LaunchedEffect(uiState.isSettingsOpen, uiState.launcherMode, dragState.isDragging) {
        if (uiState.isSettingsOpen || uiState.launcherMode != LauncherMode.HOME_ONLY || dragState.isDragging) {
            isHomeOnlySearchOpen = false
        }
        if (uiState.isSettingsOpen || dragState.isDragging) {
            invocationHaloController.retractAndCancel()
        }
    }

    var wasDrawerOpenForHalo by remember { mutableStateOf(uiState.isDrawerOpen) }
    LaunchedEffect(uiState.isDrawerOpen) {
        if (wasDrawerOpenForHalo && !uiState.isDrawerOpen) {
            invocationHaloController.retractAndCancel()
        }
        wasDrawerOpenForHalo = uiState.isDrawerOpen
    }

    LaunchedEffect(uiState.isDrawerOpen, uiState.isSettingsOpen, uiState.launcherMode) {
        if (uiState.isSettingsOpen || uiState.launcherMode != LauncherMode.APP_DRAWER) {
            isDrawerInteractivelyDragging = false
            shouldFocusDrawerSearch = false
            drawerSurfaceMode = DrawerSurfaceMode.DRAWER
            drawerProgress.snapTo(0f)
        } else if (!isDrawerInteractivelyDragging) {
            val target = if (uiState.isDrawerOpen) 1f else 0f
            if (!uiState.isDrawerOpen) {
                shouldFocusDrawerSearch = false
                drawerSurfaceMode = DrawerSurfaceMode.DRAWER
            }
            if (drawerProgress.targetValue != target || (!drawerProgress.isRunning && drawerProgress.value != target)) {
                drawerProgress.animateTo(
                    targetValue = target,
                    animationSpec = if (uiState.isDrawerOpen) {
                        DrawerAutoOpenTweenSpec
                    } else {
                        DrawerAutoCloseTweenSpec
                    },
                )
            }
        }
    }

    var lastSettledDrawerState by remember { mutableIntStateOf(if (uiState.isDrawerOpen) 1 else 0) }
    LaunchedEffect(drawerProgress, uiState.isSettingsOpen, uiState.launcherMode) {
        snapshotFlow {
            val p = drawerProgress.value
            when {
                p >= 0.995f -> 1
                p <= 0.005f -> 0
                else -> -1
            }
        }
            .distinctUntilChanged()
            .collect { settled ->
                if (settled == 0 || settled == 1) {
                    if (settled != lastSettledDrawerState &&
                        !uiState.isSettingsOpen &&
                        uiState.launcherMode == LauncherMode.APP_DRAWER
                    ) {
                        HapticsHelper.playGestureEnd(
                            view = view,
                            haptic = haptic,
                            isOpening = settled == 1,
                        )
                    }
                    lastSettledDrawerState = settled
                }
            }
    }

    LaunchedEffect(uiState.isSettingsOpen, uiState.isDrawerOpen) {
        if (uiState.isSettingsOpen || uiState.isDrawerOpen) {
            homeContextMenuState = null
        }
        if (uiState.isDrawerOpen && localNavState != HomeNavigationState.Home) {
            updateHomeNavigationState(HomeNavigationState.Home)
        }
    }


    val homeDropPaddingPx = with(density) { 16.dp.toPx() }
    val removeDropPaddingPx = with(density) { 12.dp.toPx() }
    val drawerOpenThresholdPx = with(density) { 42.dp.toPx() }
    val drawerFlingVelocityThresholdPx = with(density) { -220.dp.toPx() }
    val drawerCancelVelocityThresholdPx = with(density) { 280.dp.toPx() }

    fun computeDropTarget(position: Offset, activeDrag: DragState): DropTarget {
        if (!activeDrag.isDragging) return DropTarget.None

        if (activeDrag.source == DragSource.HOME) {
            removeZoneBounds?.let { bounds ->
                val expanded = bounds.inflate(removeDropPaddingPx)
                if (expanded.contains(position)) {
                    return DropTarget.RemoveFromHome
                }
            }
        }

        for (slotIndex in 0 until 4) {
            val slotRect = dockSlotBounds[slotIndex]
            if (slotRect != null && slotRect.contains(position)) {
                return DropTarget.DockSlot(slotIndex)
            }
        }
        dockBounds?.let { bounds ->
            if (bounds.inflate(removeDropPaddingPx).contains(position) && dockSlotBounds.isNotEmpty()) {
                val nearestSlot = dockSlotBounds.entries.minByOrNull { (_, rect) ->
                    abs(rect.center.x - position.x)
                }?.key
                if (nearestSlot != null) {
                    return DropTarget.DockSlot(nearestSlot)
                }
            }
        }

        homeGridBounds?.let { bounds ->
            if (bounds.width > 0f && bounds.height > 0f &&
                bounds.inflate(homeDropPaddingPx).contains(position)
            ) {
                val relX = ((position.x - bounds.left) / bounds.width).coerceIn(0f, 0.9999f)
                val relY = ((position.y - bounds.top) / bounds.height).coerceIn(0f, 0.9999f)
                val col = (relX * uiState.homeGridSize.columns).toInt()
                    .coerceIn(0, uiState.homeGridSize.columns - 1)
                val row = (relY * uiState.homeGridSize.rows).toInt()
                    .coerceIn(0, uiState.homeGridSize.rows - 1)
                return DropTarget.HomeCell(page = currentHomePage, column = col, row = row)
            }
        }

        return DropTarget.None
    }

    fun commitDrop(releasePosition: Offset) {
        val snapshot = dragState
        if (!snapshot.isDragging) return
        val app = snapshot.draggedApp
        val source = snapshot.source

        if (app == null || source == null) {
            Snapshot.withMutableSnapshot {
                dragState = DragState()
                activeDraggingItemId = null
                previewItems = null
                originalItems = null
                lastAppliedHoverCell = null
                landingOverlayState = null
                dragInitialIconTopLeft = null
                activeDraggedIconAnchor = null
            }
            return
        }

        val target = computeDropTarget(releasePosition, snapshot)
        when (target) {
            DropTarget.RemoveFromHome -> {
                Snapshot.withMutableSnapshot {
                    dragState = DragState()
                    activeDraggingItemId = null
                    previewItems = null
                    originalItems = null
                    lastAppliedHoverCell = null
                    landingOverlayState = null
                    dragInitialIconTopLeft = null
                    activeDraggedIconAnchor = null
                }
                snapshot.sourceHomeItem?.let { item ->
                    RepixelHaptics.performSubtleTick(view, haptic)
                    onRemoveFromHome(item)
                }
            }

            is DropTarget.DockSlot -> {
                Snapshot.withMutableSnapshot {
                    dragState = DragState()
                    activeDraggingItemId = null
                    previewItems = null
                    originalItems = null
                    lastAppliedHoverCell = null
                    landingOverlayState = null
                    dragInitialIconTopLeft = null
                    activeDraggedIconAnchor = null
                }
                RepixelHaptics.performSubtleTick(view, haptic)
                onDropOnDockSlot(
                    app,
                    source,
                    snapshot.sourceHomeItem,
                    snapshot.sourceDockIndex,
                    target.index,
                )
            }

            is DropTarget.HomeCell -> {
                val isHomeOnly = uiState.launcherMode == LauncherMode.HOME_ONLY
                val dragId = activeDraggingItemId ?: snapshot.sourceHomeItem?.id
                    ?: java.util.UUID.randomUUID().toString()
                val baseOriginal = originalItems
                    ?: committedOverrideItems
                    ?: if (isHomeOnly) effectiveHomeOnlyItems else uiState.homeItems

                // Recompute final layout authoritatively from originalItems for the release cell
                val finalCommitted = HomeGridDragPhysics.applyDragHoverToWorkingItems(
                    workingItems = baseOriginal,
                    activeDraggingItemId = dragId,
                    draggedApp = app,
                    targetPage = target.page,
                    targetColumn = target.column,
                    targetRow = target.row,
                    gridSize = uiState.homeGridSize,
                    isHomeOnly = isHomeOnly,
                    autoArrange = isHomeOnly && uiState.autoArrangeHomeOnly,
                    blockedCells = activeWidgetBlockedCells,
                )
                val committedItem = finalCommitted.firstOrNull { it.id == dragId }
                val committedPage = committedItem?.placement?.page ?: target.page
                val committedCol = committedItem?.placement?.column ?: target.column
                val committedRow = committedItem?.placement?.row ?: target.row

                val columnSpacingPx = with(density) {
                    (if (uiState.homeGridSize.columns >= 5) 2.dp else 4.dp).toPx()
                }
                val homeLabelLineHeightSp = IconLabelTokens.resolveHomeLabelStyle(uiState.homeGridSize).lineHeight
                val labelHalfOffsetPx = with(density) {
                    (IconLabelTokens.ICON_TO_LABEL_SPACING.toPx() + homeLabelLineHeightSp.toPx()) / 2f
                }
                val destinationCenter = homeGridBounds?.let { bounds ->
                    if (bounds.width > 0f && bounds.height > 0f) {
                        HomeGridDragPhysics.computeCellIconCenterInRoot(
                            gridBounds = bounds,
                            gridSize = uiState.homeGridSize,
                            column = committedCol,
                            row = committedRow,
                            columnSpacingPx = columnSpacingPx,
                            showHomeAppLabels = uiState.showHomeAppLabels,
                            labelVerticalOffsetPx = labelHalfOffsetPx,
                        )
                    } else {
                        null
                    }
                } ?: releasePosition

                // Keep activeDraggingItemId set and previewItems locked until ActiveDragIconOverlay
                // completes its spring landing animation, ensuring strict single-visibility handoff.
                Snapshot.withMutableSnapshot {
                    dragState = DragState()
                    activeDraggingItemId = dragId
                    previewItems = finalCommitted
                    lastAppliedHoverCell = DropTarget.HomeCell(committedPage, committedCol, committedRow)
                    landingOverlayState = HomeLandingOverlayState(
                        itemId = dragId,
                        app = app,
                        source = source,
                        sourceHomeItem = snapshot.sourceHomeItem,
                        sourceDockIndex = snapshot.sourceDockIndex,
                        startPosition = releasePosition,
                        targetPosition = destinationCenter,
                        startVelocityX = snapshot.horizontalVelocityPxPerSec,
                        committedItems = finalCommitted,
                        targetPage = committedPage,
                        targetColumn = committedCol,
                        targetRow = committedRow,
                    )
                }
            }

            DropTarget.None -> {
                Snapshot.withMutableSnapshot {
                    dragState = DragState()
                    activeDraggingItemId = null
                    previewItems = null
                    originalItems = null
                    lastAppliedHoverCell = null
                    landingOverlayState = null
                    dragInitialIconTopLeft = null
                    activeDraggedIconAnchor = null
                }
            }
        }
    }

    val activeDropTarget = remember(
        dragState,
        removeZoneBounds,
        homeGridBounds,
        currentHomePage,
        dockBounds,
        dockSlotBounds.toMap(),
        uiState.homeGridSize,
    ) {
        computeDropTarget(dragState.fingerPosition, dragState)
    }

    // Clear synchronous post-landing bridge silently once ViewModel uiState catches up
    LaunchedEffect(
        committedOverrideItems,
        uiState.homeItems,
        effectiveHomeOnlyItems,
        uiState.launcherMode,
    ) {
        val override = committedOverrideItems ?: return@LaunchedEffect
        val liveItems = if (uiState.launcherMode == LauncherMode.HOME_ONLY) {
            effectiveHomeOnlyItems
        } else {
            uiState.homeItems
        }
        val overrideSig = override.map {
            Triple(it.id, it.placement.page, it.placement.column to it.placement.row)
        }.toSet()
        val liveSig = liveItems.map {
            Triple(it.id, it.placement.page, it.placement.column to it.placement.row)
        }.toSet()
        if (overrideSig == liveSig) {
            committedOverrideItems = null
        } else {
            kotlinx.coroutines.delay(600L)
            if (committedOverrideItems === override) {
                committedOverrideItems = null
            }
        }
    }

    LaunchedEffect(
        committedOverrideWidgets,
        rawActiveModeWidgets,
        uiState.launcherMode,
    ) {
        val override = committedOverrideWidgets ?: return@LaunchedEffect
        val overrideSig = override.map { w ->
            listOf(w.id, w.appWidgetId, w.page, w.col, w.row, w.spanX, w.spanY)
        }.toSet()
        val liveSig = rawActiveModeWidgets.map { w ->
            listOf(w.id, w.appWidgetId, w.page, w.col, w.row, w.spanX, w.spanY)
        }.toSet()
        if (overrideSig == liveSig) {
            committedOverrideWidgets = null
        } else {
            kotlinx.coroutines.delay(600L)
            if (committedOverrideWidgets === override) {
                committedOverrideWidgets = null
            }
        }
    }

    var lastHapticDropTarget by remember { mutableStateOf<DropTarget?>(null) }
    LaunchedEffect(dragState.isDragging, activeDropTarget) {
        if (!dragState.isDragging) {
            lastHapticDropTarget = null
            return@LaunchedEffect
        }
        val previous = lastHapticDropTarget
        if (previous == null) {
            RepixelHaptics.performSubtleTick(view, haptic)
            lastHapticDropTarget = activeDropTarget
        } else if (activeDropTarget != previous) {
            if (activeDropTarget != DropTarget.None) {
                RepixelHaptics.performSubtleTick(view, haptic)
            }
            lastHapticDropTarget = activeDropTarget
        }

        val dragId = activeDraggingItemId ?: return@LaunchedEffect
        val draggedApp = dragState.draggedApp ?: return@LaunchedEffect
        val isHomeOnly = uiState.launcherMode == LauncherMode.HOME_ONLY
        val baseOriginal = originalItems
            ?: committedOverrideItems
            ?: if (isHomeOnly) effectiveHomeOnlyItems else uiState.homeItems

        when (activeDropTarget) {
            is DropTarget.HomeCell -> {
                if (activeDropTarget != lastAppliedHoverCell) {
                    // Crucial: always recompute preview from immutable originalItems so leaving
                    // a previously hovered cell immediately and smoothly returns displaced icons!
                    val updated = HomeGridDragPhysics.applyDragHoverToWorkingItems(
                        workingItems = baseOriginal,
                        activeDraggingItemId = dragId,
                        draggedApp = draggedApp,
                        targetPage = activeDropTarget.page,
                        targetColumn = activeDropTarget.column,
                        targetRow = activeDropTarget.row,
                        gridSize = uiState.homeGridSize,
                        isHomeOnly = isHomeOnly,
                        autoArrange = isHomeOnly && uiState.autoArrangeHomeOnly,
                        blockedCells = activeWidgetBlockedCells,
                    )
                    previewItems = updated
                    lastAppliedHoverCell = activeDropTarget
                }
            }

            else -> {
                // Moving off the Home grid immediately reverts all displaced preview icons back
                // to their original saved positions smoothly.
                if (lastAppliedHoverCell != null || previewItems !== baseOriginal) {
                    previewItems = baseOriginal
                    lastAppliedHoverCell = null
                }
            }
        }
    }

    LaunchedEffect(dragState.isDragging, dragState.fingerPosition) {
        if (dragState.isDragging && dragState.horizontalVelocityPxPerSec != 0f) {
            kotlinx.coroutines.delay(64L)
            if (dragState.isDragging) {
                dragState = dragState.copy(horizontalVelocityPxPerSec = 0f)
            }
        }
    }

    fun resolveWidgetCascadePreviewItems(
        updatedPlacements: List<HomeItemPlacement>,
        baselineItems: List<ResolvedHomeItem>,
    ): List<ResolvedHomeItem> {
        val liveAllApps = liveUiStateRef.value.allApps
        val byId = baselineItems.associateBy { it.id }
        val byComponent = liveAllApps.associateBy { it.componentKey }
        val byPackage = liveAllApps.groupBy { it.packageName }
        return updatedPlacements.mapNotNull { placement ->
            val app = byId[placement.id]?.app
                ?: byComponent[placement.componentKey]
                ?: byPackage[placement.packageName]?.firstOrNull()
                ?: return@mapNotNull null
            ResolvedHomeItem(app = app, placement = placement)
        }
    }

    val lastWidgetDragDiagLogMs = remember { longArrayOf(0L) }

    fun resolveNonEmptyOverride(
        baseItems: List<ResolvedHomeItem>,
        vararg candidates: List<ResolvedHomeItem>?,
    ): List<ResolvedHomeItem>? {
        for (candidate in candidates) {
            if (candidate != null) {
                if (candidate.isNotEmpty() || baseItems.isEmpty()) {
                    return candidate
                }
            }
        }
        return null
    }

    fun currentLiveBaseItems(): List<ResolvedHomeItem> {
        val liveUiState = liveUiStateRef.value
        return if (liveUiState.launcherMode == LauncherMode.HOME_ONLY) {
            liveHomeOnlyItemsRef.value
        } else {
            liveUiState.homeItems
        }
    }

    fun currentDisplayedItemsSize(): Int {
        val baseItems = currentLiveBaseItems()
        val activeOverride = resolveNonEmptyOverride(
            baseItems,
            previewItems,
            previewItemsForWidget,
            committedOverrideItems,
        )
        return (activeOverride ?: baseItems).size
    }

    fun logWidgetDragDiag(phase: String, fingerRootPos: Offset) {
        val displayedLabel = if (liveUiStateRef.value.launcherMode == LauncherMode.HOME_ONLY) {
            "displayedHomeOnlyItems"
        } else {
            "displayedHomeItems"
        }
        AppDebugLog.log(
            "WIDGET_DRAG_DIAG",
            "phase=$phase isDragging=${widgetDragState.isDragging} " +
                "activeDraggingItemId=$activeDraggingItemId " +
                "currentHomePage=$currentHomePage pagerPage=${homeGridMetrics.page} " +
                "preview=(${previewWidgetOverride?.page},${previewWidgetOverride?.col},${previewWidgetOverride?.row}) " +
                "previewItemsForWidget=${previewItemsForWidget?.size} " +
                "$displayedLabel=${currentDisplayedItemsSize()} " +
                "finger=(${fingerRootPos.x.roundToInt()},${fingerRootPos.y.roundToInt()})",
        )
    }

    fun updateWidgetDrag(fingerRootPos: Offset) {
        val current = widgetDragState
        val dragged = current.draggedWidget
        if (!current.isDragging || dragged == null) return
        val liveUiState = liveUiStateRef.value
        widgetDragFingerPosition = fingerRootPos
        val metrics = homeGridMetrics
        val targetPage = currentHomePage
        val (col, row) = if (metrics.isValid) {
            computeWidgetDropAnchor(
                widgetTopLeftInRoot = fingerRootPos - current.pointerGrabOffsetInWidget,
                metrics = metrics,
                spanX = dragged.spanX,
                spanY = dragged.spanY,
                gridSize = liveUiState.homeGridSize,
            )
        } else {
            current.previewCol to current.previewRow
        }

        val anchorChanged = targetPage != current.previewPage ||
            col != current.previewCol ||
            row != current.previewRow
        var isValid = current.isDropValid
        if (anchorChanged) {
            val isHomeOnly = liveUiState.launcherMode == LauncherMode.HOME_ONLY
            val liveBaseItems = if (isHomeOnly) liveHomeOnlyItemsRef.value else liveUiState.homeItems
            val baseline = committedOverrideItems?.takeIf { it.isNotEmpty() || liveBaseItems.isEmpty() }
                ?: liveBaseItems
            val currentPlacements = liveActiveModeWidgetsRef.value.map { it.toPlacement() }
            val outcome = LauncherLayoutEngine.moveWidgetWithHorizontalCascade(
                currentPlacements = baseline.map { it.placement },
                currentWidgets = currentPlacements,
                targetWidgetId = dragged.id,
                targetPage = targetPage,
                targetCol = col,
                targetRow = row,
                gridSize = liveUiState.homeGridSize,
                autoArrange = isHomeOnly && liveUiState.autoArrangeHomeOnly,
                fallbackTarget = dragged.toPlacement(),
            )
            if (outcome != null) {
                isValid = true
                lastValidWidgetDragAnchor = Triple(
                    outcome.placedWidget.page,
                    outcome.placedWidget.column,
                    outcome.placedWidget.row,
                )
                previewWidgetOverride = dragged.copy(
                    page = outcome.placedWidget.page,
                    col = outcome.placedWidget.column,
                    row = outcome.placedWidget.row,
                )
                val resolvedPreview = resolveWidgetCascadePreviewItems(
                    updatedPlacements = outcome.updatedPlacements,
                    baselineItems = baseline,
                )
                if (resolvedPreview.isNotEmpty() || baseline.isEmpty()) {
                    previewItemsForWidget = resolvedPreview
                }
            } else {
                isValid = false
                val fallbackAnchor = lastValidWidgetDragAnchor
                if (fallbackAnchor != null) {
                    previewWidgetOverride = dragged.copy(
                        page = fallbackAnchor.first,
                        col = fallbackAnchor.second,
                        row = fallbackAnchor.third,
                    )
                }
                val msg = "Widget drag rejected for id=${dragged.id} appWidgetId=${dragged.appWidgetId} " +
                    "target=($targetPage,$col,$row span=${dragged.spanX}x${dragged.spanY}) " +
                    "others=${currentPlacements.filterNot { it.id == dragged.id }.joinToString { "(${it.id},aw=${it.appWidgetId},p=${it.page},c=${it.column},r=${it.row},s=${it.spanX}x${it.spanY})" }}"
                Log.w(RepixelWidgetHost.LOG_TAG, msg)
                AppDebugLog.log(RepixelWidgetHost.LOG_TAG, msg)
            }
            RepixelHaptics.performSubtleTick(view, haptic)
        }

        if (anchorChanged || isValid != current.isDropValid) {
            widgetDragState = current.copy(
                previewPage = targetPage,
                previewCol = col,
                previewRow = row,
                isDropValid = isValid,
            )
        }

        val nowMs = android.os.SystemClock.uptimeMillis()
        if (anchorChanged || (nowMs - lastWidgetDragDiagLogMs[0]) >= 120L) {
            lastWidgetDragDiagLogMs[0] = nowMs
            logWidgetDragDiag(phase = "update", fingerRootPos = fingerRootPos)
        }
    }

    fun startWidgetDrag(
        widget: CellItem.Widget,
        fingerRootPos: Offset,
        grabOffsetInWidget: Offset,
    ) {
        val liveUiState = liveUiStateRef.value
        if (!debugFlags.experimentalWidgetsEnabled ||
            dragState.isDragging ||
            widgetDragState.isDragging ||
            liveUiState.isDrawerOpen ||
            liveUiState.isSettingsOpen
        ) {
            return
        }
        val capturedSnapshot = widgetHost?.captureWidgetSnapshot(widget.appWidgetId)?.asImageBitmap()
        Snapshot.withMutableSnapshot {
            homeContextMenuState = null
            widgetContextMenuState = null
            activeResizeWidgetId = null
            activeDraggingItemId = null
            landingOverlayState = null
            widgetLandingState = null
            widgetDragSnapshot = capturedSnapshot
            previewWidgetOverride = widget
            previewItemsForWidget = null
            lastValidWidgetDragAnchor = Triple(widget.page, widget.col, widget.row)
            widgetDragFingerPosition = fingerRootPos
            widgetDragState = WidgetDragState(
                isDragging = true,
                draggedWidget = widget,
                fingerPosition = fingerRootPos,
                pointerGrabOffsetInWidget = grabOffsetInWidget,
                previewPage = widget.page,
                previewCol = widget.col,
                previewRow = widget.row,
                isDropValid = true,
            )
        }
        lastWidgetDragDiagLogMs[0] = android.os.SystemClock.uptimeMillis()
        logWidgetDragDiag(phase = "start", fingerRootPos = fingerRootPos)
        RepixelHaptics.performSubtleTick(view, haptic)
        updateWidgetDrag(fingerRootPos)
    }

    fun commitWidgetDrag(releaseRootPos: Offset) {
        if (!widgetDragState.isDragging) return
        updateWidgetDrag(releaseRootPos)
        val snapshot = widgetDragState
        val dragged = snapshot.draggedWidget
        val finalAnchor = if (snapshot.isDropValid) {
            Triple(snapshot.previewPage, snapshot.previewCol, snapshot.previewRow)
        } else {
            lastValidWidgetDragAnchor ?: dragged?.let { Triple(it.page, it.col, it.row) }
        }
        val cascadedPreview = previewItemsForWidget
        val liveBaseItems = currentLiveBaseItems()
        val liveWidgets = liveActiveModeWidgetsRef.value
        val committedWidgetsSnapshot = if (dragged != null && finalAnchor != null && liveWidgets.isNotEmpty()) {
            liveWidgets.map { w ->
                if (w.id == dragged.id) {
                    w.copy(
                        page = finalAnchor.first,
                        col = finalAnchor.second,
                        row = finalAnchor.third,
                    )
                } else {
                    w
                }
            }
        } else {
            null
        }
        val metrics = homeGridMetrics
        val landingOverlay = if (dragged != null &&
            finalAnchor != null &&
            metrics.isValid &&
            finalAnchor.first == currentHomePage
        ) {
            val startTopLeft = releaseRootPos - snapshot.pointerGrabOffsetInWidget
            val cellStepXPx = metrics.cellWidthPx + metrics.columnSpacingPx
            val targetTopLeft = Offset(
                x = metrics.gridBoundsInRoot.left + cellStepXPx * finalAnchor.second,
                y = metrics.gridBoundsInRoot.top + metrics.rowHeightPx * finalAnchor.third,
            )
            if ((startTopLeft - targetTopLeft).getDistance() > 2f) {
                WidgetLandingOverlayState(
                    widget = dragged.copy(
                        page = finalAnchor.first,
                        col = finalAnchor.second,
                        row = finalAnchor.third,
                    ),
                    startTopLeftPx = startTopLeft,
                    targetTopLeftPx = targetTopLeft,
                    snapshotBitmap = widgetDragSnapshot,
                )
            } else {
                null
            }
        } else {
            null
        }
        Snapshot.withMutableSnapshot {
            if (cascadedPreview != null &&
                snapshot.isDropValid &&
                (cascadedPreview.isNotEmpty() || liveBaseItems.isEmpty())
            ) {
                committedOverrideItems = cascadedPreview
            }
            if (committedWidgetsSnapshot != null) {
                committedOverrideWidgets = committedWidgetsSnapshot
            }
            widgetLandingState = landingOverlay
            if (landingOverlay == null) {
                widgetDragSnapshot = null
            }
            widgetDragState = WidgetDragState()
            widgetDragFingerPosition = Offset.Zero
            previewWidgetOverride = null
            previewItemsForWidget = null
            lastValidWidgetDragAnchor = null
        }
        logWidgetDragDiag(phase = "commit", fingerRootPos = releaseRootPos)
        if (dragged != null && finalAnchor != null) {
            val committed = onCommitWidgetMove(
                dragged.id,
                finalAnchor.first,
                finalAnchor.second,
                finalAnchor.third,
            )
            if (!committed) {
                committedOverrideWidgets = null
            } else {
                pageSnapshotCache.clear()
                RepixelHaptics.performSubtleTick(view, haptic)
            }
        }
    }

    fun cancelWidgetDrag() {
        if (!widgetDragState.isDragging) return
        Snapshot.withMutableSnapshot {
            widgetDragState = WidgetDragState()
            widgetDragFingerPosition = Offset.Zero
            widgetDragSnapshot = null
            widgetLandingState = null
            previewWidgetOverride = null
            previewItemsForWidget = null
            lastValidWidgetDragAnchor = null
        }
    }

    LaunchedEffect(currentHomePage, widgetDragState.isDragging) {
        if (widgetDragState.isDragging) {
            updateWidgetDrag(widgetDragFingerPosition)
        }
    }

    // Use a non-state callback holder updated on every composition instead of
    // rememberUpdatedState(::localFunction): Kotlin FunctionReference.equals() ignores captured
    // locals of local functions, which previously froze ::updateWidgetDrag/::commitWidgetDrag
    // onto Frame 0's empty uiState/effectiveHomeOnlyItems.
    val rootDragCallbacks = remember {
        object {
            var commitDrop: (Offset) -> Unit = {}
            var updateWidgetDrag: (Offset) -> Unit = {}
            var commitWidgetDrag: (Offset) -> Unit = {}
        }
    }
    rootDragCallbacks.commitDrop = { pos -> commitDrop(pos) }
    rootDragCallbacks.updateWidgetDrag = { pos -> updateWidgetDrag(pos) }
    rootDragCallbacks.commitWidgetDrag = { pos -> commitWidgetDrag(pos) }

    val launchWithFeedback: (AppInfo) -> Unit = { app ->
        homeContextMenuState = null
        if (onAppClick(app)) {
            onRecordRecentSearchApp(app)
        } else {
            scope.launch {
                snackbarHostState.showSnackbar(
                    context.getString(R.string.launch_error_message, app.label)
                )
            }
        }
    }

    CompositionLocalProvider(
        LocalEnhancedIconsEnabled provides uiState.enhancedIconsEnabled,
        LocalThemedIconsEnabled provides uiState.themedIconsEnabled,
        LocalDynamicIconsEnabled provides uiState.dynamicIconsEnabled,
        LocalIconBevelDarkTheme provides isDarkTheme,
        LocalIconBevelEnabled provides uiState.iconBevelEnabled,
        LocalIconBevelStrength provides uiState.iconBevelStrength,
        LocalIconBevelSoftGlowEnabled provides uiState.iconBevelSoftGlowEnabled,
        LocalGlobalIconShape provides globalIconShape,
        LocalCustomIconShapes provides customIconShapes,
        LocalReiCustomIconShapes provides reiCustomShapes,
        LocalReiEnabled provides (isReiEnabled && uiState.enhancedIconsEnabled),
        LocalReiSeed provides reiSeed,
        LocalReiBaseShapeProbability provides reiBaseShapeProbability,
        LocalReiBaseShape provides reiBaseShape,
        LocalReiEnabledAccentShapes provides reiEnabledAccentShapes,
        LocalReiCategoryShapesEnabled provides reiCategoryShapesEnabled,
        LocalReiCategoryShapesConfig provides reiCategoryShapesConfig,
        LocalReiShapePhysicsEnabled provides reiShapePhysicsEnabled,
        LocalDebugFlags provides debugFlags,
        LocalBlurredWallpaper provides effectiveBlurredWallpaper,
        LocalUseBlurredSurfaces provides useBlurredSurfaces,
        LocalGlobalWallpaperBlurActive provides shouldBlurGlobalWallpaper,
        LocalRootLayoutSize provides rootLayoutSize,
    ) {
    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("repixel_root_surface"),
        color = ComposeColor.Transparent,
    ) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ComposeColor.Transparent)
            .onGloballyPositioned { coords ->
                rootCoords = coords
                if (rootLayoutSize != coords.size) {
                    rootLayoutSize = coords.size
                }
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    var lastPointerTimeMs = 0L
                    var lastPointerX = Float.NaN
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val activeWidgetDrag = widgetDragState
                        if (activeWidgetDrag.isDragging) {
                            val pressedPointer = event.changes.firstOrNull { it.pressed }
                            if (pressedPointer != null) {
                                rootDragCallbacks.updateWidgetDrag(pressedPointer.position)
                                pressedPointer.consume()
                            } else {
                                val releasePos = event.changes.firstOrNull()?.position
                                    ?: widgetDragFingerPosition
                                event.changes.forEach { it.consume() }
                                rootDragCallbacks.commitWidgetDrag(releasePos)
                            }
                            continue
                        }

                        val activeDrag = dragState
                        if (!activeDrag.isDragging) {
                            lastPointerTimeMs = 0L
                            lastPointerX = Float.NaN
                            continue
                        }

                        val pressedPointer = event.changes.firstOrNull { it.pressed }
                        if (pressedPointer != null) {
                            val nowMs = pressedPointer.uptimeMillis
                            val posX = pressedPointer.position.x
                            val smoothedVelX = if (lastPointerTimeMs > 0L && !lastPointerX.isNaN()) {
                                val dtMs = (nowMs - lastPointerTimeMs).coerceAtLeast(1L)
                                val rawVelX = ((posX - lastPointerX) * 1000f / dtMs)
                                    .coerceIn(-2400f, 2400f)
                                activeDrag.horizontalVelocityPxPerSec * 0.65f + rawVelX * 0.35f
                            } else {
                                0f
                            }
                            lastPointerTimeMs = nowMs
                            lastPointerX = posX
                            dragState = activeDrag.copy(
                                fingerPosition = pressedPointer.position,
                                horizontalVelocityPxPerSec = smoothedVelX,
                            )
                            pressedPointer.consume()
                        } else {
                            val releasePos = event.changes.firstOrNull()?.position
                                ?: activeDrag.fingerPosition
                            event.changes.forEach { it.consume() }
                            lastPointerTimeMs = 0L
                            lastPointerX = Float.NaN
                            rootDragCallbacks.commitDrop(releasePos)
                        }
                    }
                }
            },
    ) {
        val rootHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        var activeSettingsRoute by rememberSaveable { mutableStateOf(SettingsRoute.MAIN) }
        LaunchedEffect(uiState.isSettingsOpen, uiState.isCapturingBlurWallpaper) {
            if (!uiState.isSettingsOpen && !uiState.isCapturingBlurWallpaper) {
                activeSettingsRoute = SettingsRoute.MAIN
            }
        }

        val activeRootLayer = when {
            uiState.isCapturingBlurWallpaper -> 2
            uiState.isSettingsOpen -> 1
            else -> 0
        }
        val dynamicDrawerBackdropWallpaper = if (
            !uiState.isCapturingBlurWallpaper &&
            !uiState.isSettingsOpen &&
            uiState.launcherMode == LauncherMode.APP_DRAWER &&
            !shouldBlurGlobalWallpaper
        ) {
            effectiveBlurredWallpaper
        } else {
            null
        }
        if (!uiState.isCapturingBlurWallpaper) {
            if (useOwnWallpaperWithoutSystemZoom) {
                if (ownWallpaperBitmap != null) {
                    OwnWallpaperBackdrop(
                        wallpaper = ownWallpaperBitmap,
                        resumeScale = debugFlags.ownWallpaperResumeScale,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                            .testTag("own_wallpaper_backdrop"),
                    )
                }
            }
            GlobalBlurredWallpaperBackdrop(
                blurredWallpaper = effectiveBlurredWallpaper,
                shouldBlurGlobalWallpaper = shouldBlurGlobalWallpaper,
            )
            if (dynamicDrawerBackdropWallpaper != null) {
                DrawerProgressBlurredWallpaperBackdrop(
                    blurredWallpaper = dynamicDrawerBackdropWallpaper,
                    drawerProgress = { drawerProgress.value },
                )
            }
        }
        AnimatedContent(
            targetState = activeRootLayer,
            transitionSpec = {
                if (targetState == 2 || initialState == 2) {
                    fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(150))
                } else {
                    (fadeIn(animationSpec = tween(220)) + scaleIn(
                        initialScale = 0.96f,
                        animationSpec = tween(220),
                    )) togetherWith fadeOut(animationSpec = tween(160))
                }
            },
            label = "launcher_root_transition",
        ) { rootLayer ->
            when (rootLayer) {
                2 -> {
                    CaptureWallpaperScreen(
                        onScreenshotCaptured = onCompleteCaptureBlurWallpaper,
                        onCancel = onCancelCaptureBlurWallpaper,
                    )
                }

                1 -> {
                    SettingsScreen(
                        currentMode = uiState.launcherMode,
                        currentGridSize = uiState.homeGridSize,
                        currentIconSizeOption = uiState.appIconSizeOption,
                        showHomeAppLabels = uiState.showHomeAppLabels,
                        showDrawerAppLabels = uiState.showDrawerAppLabels,
                        showDockBackground = uiState.showDockBackground,
                        currentSearchSpherePosition = uiState.searchSpherePosition,
                        hapticsEnabled = uiState.hapticsEnabled,
                        pixelEdgeEnabled = uiState.pixelEdgeEnabled,
                        currentThemeMode = uiState.themeMode,
                        dynamicColorEnabled = uiState.dynamicColorEnabled,
                        isDefaultLauncher = uiState.isDefaultLauncher,
                        dockCount = effectiveDockSlots.count { it != null },
                        onSelectMode = onSelectMode,
                        onSelectGridSize = onSelectGridSize,
                        onSelectIconSize = onSelectIconSize,
                        onToggleShowHomeLabels = onToggleShowHomeLabels,
                        onToggleShowDrawerLabels = onToggleShowDrawerLabels,
                        onToggleShowDockBackground = onToggleShowDockBackground,
                        onSelectSearchSpherePosition = onSelectSearchSpherePosition,
                        onToggleHaptics = onToggleHaptics,
                        onTogglePixelEdge = onTogglePixelEdge,
                        onSelectThemeMode = onSelectThemeMode,
                        onToggleDynamicColor = onToggleDynamicColor,
                        onOpenDefaultLauncherSettings = { onOpenDefaultLauncherSettings() },
                        onResetDock = onResetDock,
                        onBack = {
                            activeSettingsRoute = SettingsRoute.MAIN
                            onCloseSettings()
                        },
                        invocationHaloEnabled = uiState.invocationHaloEnabled,
                        invocationHaloStyle = uiState.invocationHaloStyle,
                        onToggleInvocationHalo = onToggleInvocationHalo,
                        onSelectInvocationHaloStyle = onSelectInvocationHaloStyle,
                        enhancedIconsEnabled = uiState.enhancedIconsEnabled,
                        onToggleEnhancedIcons = onToggleEnhancedIcons,
                        themedIconsEnabled = uiState.themedIconsEnabled,
                        onToggleThemedIcons = onToggleThemedIcons,
                        dynamicIconsEnabled = uiState.dynamicIconsEnabled,
                        onToggleDynamicIcons = onToggleDynamicIcons,
                        iconBevelEnabled = uiState.iconBevelEnabled,
                        onToggleBevelEnabled = onToggleBevelEnabled,
                        iconBevelStrength = uiState.iconBevelStrength,
                        onSelectBevelStrength = onSelectBevelStrength,
                        iconBevelSoftGlowEnabled = uiState.iconBevelSoftGlowEnabled,
                        onToggleBevelSoftGlow = onToggleBevelSoftGlow,
                        wallpaperAccessState = wallpaperAccessState,
                        onWallpaperPermissionGranted = onWallpaperPermissionGranted,
                        realBlurEnabled = uiState.realBlurEnabled,
                        hasBlurWallpaperFile = hasSavedBlurWallpaper,
                        isBlurWallpaperOutdated = uiState.isBlurWallpaperOutdated,
                        onToggleRealBlur = onToggleRealBlur,
                        onStartCaptureBlurWallpaper = onStartCaptureBlurWallpaper,
                        onBlurPermissionDenied = onBlurPermissionDenied,
                        onDismissBlurWallpaperOutdated = onDismissBlurWallpaperOutdated,
                        blurGlobalWallpaperInDrawerMode = blurGlobalWallpaperInDrawerMode,
                        onToggleBlurGlobalWallpaperInDrawerMode = onToggleBlurGlobalWallpaperInDrawerMode,
                        useOwnWallpaperWithoutSystemZoom = useOwnWallpaperWithoutSystemZoom,
                        onToggleUseOwnWallpaperWithoutSystemZoom = onToggleUseOwnWallpaperWithoutSystemZoom,
                        isReiEnabled = isReiEnabled,
                        onToggleRei = onToggleRei,
                        onShuffleReiSeed = onShuffleReiSeed,
                        reiBaseShape = reiBaseShape,
                        onSelectReiBaseShape = onSelectReiBaseShape,
                        reiEnabledAccentShapes = reiEnabledAccentShapes,
                        onToggleReiAccentShape = onToggleReiAccentShape,
                        customShapesCount = remember(reiCustomShapes, customIconShapes) {
                            (reiCustomShapes.keys + customIconShapes.keys).size
                        },
                        onResetCustomShapes = onResetAllCustomIconShapes,
                        reiCategoryShapesEnabled = reiCategoryShapesEnabled,
                        onToggleReiCategoryShapes = onToggleReiCategoryShapes,
                        onToggleReiCategoryRuleEnabled = onToggleReiCategoryRuleEnabled,
                        reiCategoryShapesConfig = reiCategoryShapesConfig,
                        allApps = uiState.allApps,
                        loadIcon = loadIcon,
                        getCachedIcon = getCachedIcon,
                        onSaveReiCategoryRule = onSaveReiCategoryRule,
                        onDeleteReiCategoryRule = onDeleteReiCategoryRule,
                        reiShapePhysicsEnabled = reiShapePhysicsEnabled,
                        onToggleReiShapePhysics = onToggleReiShapePhysics,
                        reiBaseShapeProbability = reiBaseShapeProbability,
                        onChangeReiBaseShapeProbability = onChangeReiBaseShapeProbability,
                        debugFlags = debugFlags,
                        onChangeOptimizedDrawerOpacity = onChangeOptimizedDrawerOpacity,
                        onChangeIconDarkBevelOpacity = onChangeIconDarkBevelOpacity,
                        onToggleFuzzySearch = onToggleFuzzySearch,
                        onChangeFuzzyMinQueryLength = onChangeFuzzyMinQueryLength,
                        onChangeFuzzyMaxEdits = onChangeFuzzyMaxEdits,
                        onChangeOwnWallpaperResumeScale = onChangeOwnWallpaperResumeScale,
                        onToggleUsePixelSystemPalette = onToggleUsePixelSystemPalette,
                        onToggleExperimentalWidgets = onToggleExperimentalWidgets,
                        onToggleNewContextualMenu = onToggleNewContextualMenu,
                        auraSettings = uiState.auraSettings,
                        auraTimeBlock = uiState.auraTimeBlock,
                        auraTotalTrackedLaunches = uiState.auraTotalTrackedLaunches,
                        auraUsageAccessGranted = uiState.auraUsageAccessGranted,
                        onToggleAuraEnabled = onToggleAuraEnabled,
                        onToggleAuraSmartTimeSuggestions = onToggleAuraSmartTimeSuggestions,
                        onToggleAuraEnhancedAccuracy = onToggleAuraEnhancedAccuracy,
                        onResetAuraUsageHistory = onResetAuraUsageHistory,
                        contextMenuHighLuminosity = uiState.contextMenuHighLuminosity,
                        onToggleContextMenuHighLuminosity = onToggleContextMenuHighLuminosity,
                        currentRouteOverride = activeSettingsRoute,
                        onRouteChange = { activeSettingsRoute = it },
                    )
                }

                else -> {
                val clampedOverview = overviewProgress.coerceIn(0f, 1f)

                val activeBaseItems = if (uiState.launcherMode == LauncherMode.HOME_ONLY) {
                    effectiveHomeOnlyItems
                } else {
                    uiState.homeItems
                }
                val activeOverride = resolveNonEmptyOverride(
                    activeBaseItems,
                    previewItems,
                    previewItemsForWidget,
                    committedOverrideItems,
                )
                val displayedHomeItems = if (uiState.launcherMode == LauncherMode.APP_DRAWER && activeOverride != null) {
                    activeOverride
                } else {
                    uiState.homeItems
                }
                val displayedHomeOnlyItems = if (uiState.launcherMode == LauncherMode.HOME_ONLY && activeOverride != null) {
                    activeOverride
                } else {
                    effectiveHomeOnlyItems
                }
                val baseHomeWidgets = if (uiState.launcherMode == LauncherMode.APP_DRAWER && committedOverrideWidgets != null) {
                    committedOverrideWidgets!!.takeIf { it.isNotEmpty() || activeHomeWidgets.isEmpty() } ?: activeHomeWidgets
                } else {
                    activeHomeWidgets
                }
                val baseHomeOnlyWidgets = if (uiState.launcherMode == LauncherMode.HOME_ONLY && committedOverrideWidgets != null) {
                    committedOverrideWidgets!!.takeIf { it.isNotEmpty() || activeHomeOnlyWidgets.isEmpty() } ?: activeHomeOnlyWidgets
                } else {
                    activeHomeOnlyWidgets
                }
                val displayedHomeWidgets = remember(baseHomeWidgets, previewWidgetOverride, uiState.launcherMode) {
                    val override = previewWidgetOverride
                    if (uiState.launcherMode == LauncherMode.APP_DRAWER && override != null) {
                        baseHomeWidgets.map { if (it.id == override.id) override else it }
                    } else {
                        baseHomeWidgets
                    }
                }
                val displayedHomeOnlyWidgets = remember(baseHomeOnlyWidgets, previewWidgetOverride, uiState.launcherMode) {
                    val override = previewWidgetOverride
                    if (uiState.launcherMode == LauncherMode.HOME_ONLY && override != null) {
                        baseHomeOnlyWidgets.map { if (it.id == override.id) override else it }
                    } else {
                        baseHomeOnlyWidgets
                    }
                }

                when (uiState.launcherMode) {
                    LauncherMode.APP_DRAWER -> {
                        HomeWithDrawerScreen(
                            homeItems = displayedHomeItems,
                            dockSlots = effectiveDockSlots,
                            gridSize = uiState.homeGridSize,
                            iconSizeOption = uiState.appIconSizeOption,
                            showHomeAppLabels = uiState.showHomeAppLabels,
                            showDockBackground = uiState.showDockBackground,
                            drawerProgress = { drawerProgress.value },
                            dragState = dragState,
                            activeDropTarget = activeDropTarget,
                            activeDraggingItemId = activeDraggingItemId,
                            dropImpactEvent = dropImpactEvent,
                            pagerResetTrigger = uiState.pagerResetTrigger,
                            homeNavigationState = localNavState,
                            defaultHomePage = localDefaultHomePage,
                            explicitEmptyPages = localExplicitEmptyPages,
                            requestedPageJump = requestedPageJump,
                            loadIcon = loadIcon,
                            getCachedIcon = getCachedIcon,
                            rootCoordinates = { rootCoords },
                            onRegisterHomeGrid = { bounds, page ->
                                homeGridBounds = bounds
                                currentHomePage = page
                            },
                            onRegisterDockBounds = { bounds -> dockBounds = bounds },
                            onRegisterDockSlotBounds = { index, bounds -> dockSlotBounds[index] = bounds },
                            onStartHomeItemDrag = { item, rootPos ->
                                Snapshot.withMutableSnapshot {
                                    val baseline = committedOverrideItems ?: uiState.homeItems
                                    homeContextMenuState = null
                                    landingOverlayState = null
                                    committedOverrideItems = null
                                    dragInitialIconTopLeft = null
                                    activeDraggedIconAnchor = null
                                    activeDraggingItemId = item.id
                                    originalItems = baseline
                                    previewItems = baseline
                                    lastAppliedHoverCell = DropTarget.HomeCell(
                                        page = item.placement.page,
                                        column = item.placement.column,
                                        row = item.placement.row,
                                    )
                                    dragState = DragState(
                                        isDragging = true,
                                        draggedApp = item.app,
                                        source = DragSource.HOME,
                                        sourceHomeItem = item.placement,
                                        fingerPosition = rootPos,
                                    )
                                }
                            },
                            onStartHomeItemDragWithIcon = { item, rootPos, iconTopLeft ->
                                Snapshot.withMutableSnapshot {
                                    val baseline = committedOverrideItems ?: uiState.homeItems
                                    homeContextMenuState = null
                                    landingOverlayState = null
                                    committedOverrideItems = null
                                    dragInitialIconTopLeft = iconTopLeft
                                    activeDraggedIconAnchor = iconTopLeft?.let {
                                        Triple(item.placement.page, item.placement.column, item.placement.row) to it
                                    }
                                    activeDraggingItemId = item.id
                                    originalItems = baseline
                                    previewItems = baseline
                                    lastAppliedHoverCell = DropTarget.HomeCell(
                                        page = item.placement.page,
                                        column = item.placement.column,
                                        row = item.placement.row,
                                    )
                                    dragState = DragState(
                                        isDragging = true,
                                        draggedApp = item.app,
                                        source = DragSource.HOME,
                                        sourceHomeItem = item.placement,
                                        fingerPosition = rootPos,
                                    )
                                }
                            },
                            onRegisterDraggedIconPosition = { page, col, row, iconTopLeft ->
                                val key = Triple(page, col, row)
                                val current = activeDraggedIconAnchor
                                if (current == null || current.first != key || (current.second - iconTopLeft).getDistance() > 0.5f) {
                                    activeDraggedIconAnchor = key to iconTopLeft
                                }
                            },
                            onStartDockSlotDrag = { slotIdx, app, rootPos ->
                                Snapshot.withMutableSnapshot {
                                    val baseline = committedOverrideItems ?: uiState.homeItems
                                    homeContextMenuState = null
                                    landingOverlayState = null
                                    committedOverrideItems = null
                                    dragInitialIconTopLeft = dockSlotBounds[slotIdx]?.topLeft
                                    activeDraggedIconAnchor = null
                                    activeDraggingItemId = java.util.UUID.randomUUID().toString()
                                    originalItems = baseline
                                    previewItems = baseline
                                    lastAppliedHoverCell = null
                                    dragState = DragState(
                                        isDragging = true,
                                        draggedApp = app,
                                        source = DragSource.DOCK,
                                        sourceDockIndex = slotIdx,
                                        fingerPosition = rootPos,
                                    )
                                }
                            },
                            onShowHomeContextMenu = { item, anchorBounds ->
                                if (!dragState.isDragging && landingOverlayState == null) {
                                    homeContextMenuState = HomeContextMenuState(
                                        app = item.app,
                                        placement = item.placement,
                                        anchorBounds = anchorBounds,
                                    )
                                }
                            },
                            onDismissHomeContextMenu = { homeContextMenuState = null },
                            onShowDockContextMenu = { slotIdx, app, anchorBounds ->
                                if (!dragState.isDragging && landingOverlayState == null) {
                                    homeContextMenuState = HomeContextMenuState(
                                        app = app,
                                        placement = null,
                                        anchorBounds = anchorBounds,
                                        dockSlotIndex = slotIdx,
                                    )
                                }
                            },
                            onAppClick = launchWithFeedback,
                            onAppLongClick = onAppLongClick,
                            onInteractiveDrawerDrag = { deltaY, containerHeight ->
                                if (!isDrawerInteractivelyDragging) {
                                    isDrawerInteractivelyDragging = true
                                    HapticsHelper.playGestureStart(view, haptic)
                                }
                                val effectiveHeight = containerHeight.coerceAtLeast(rootHeightPx)
                                val deltaProgress = -deltaY / effectiveHeight
                                val newProgress = (drawerProgress.value + deltaProgress).coerceIn(0f, 1f)
                                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                    drawerProgress.snapTo(newProgress)
                                }
                            },
                            onInteractiveDrawerRelease = { velocityY ->
                                isDrawerInteractivelyDragging = false
                                val draggedUpPx = drawerProgress.value * rootHeightPx
                                val shouldOpen = when {
                                    velocityY >= drawerCancelVelocityThresholdPx -> false
                                    velocityY <= drawerFlingVelocityThresholdPx -> true
                                    else -> draggedUpPx >= drawerOpenThresholdPx
                                }
                                val velocityProgressPerSec =
                                    (-velocityY / rootHeightPx.coerceAtLeast(1f)).coerceIn(
                                        -DRAWER_MAX_INITIAL_VELOCITY,
                                        DRAWER_MAX_INITIAL_VELOCITY,
                                    )
                                if (shouldOpen) {
                                    drawerSurfaceMode = DrawerSurfaceMode.DRAWER
                                    shouldFocusDrawerSearch = false
                                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                        drawerProgress.animateTo(
                                            targetValue = 1f,
                                            animationSpec = DrawerSpringSpec,
                                            initialVelocity = velocityProgressPerSec.coerceAtLeast(0f),
                                        )
                                    }
                                    onOpenDrawer()
                                } else {
                                    drawerSurfaceMode = DrawerSurfaceMode.DRAWER
                                    shouldFocusDrawerSearch = false
                                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                        drawerProgress.animateTo(
                                            targetValue = 0f,
                                            animationSpec = DrawerSpringSpec,
                                            initialVelocity = velocityProgressPerSec.coerceAtMost(0f),
                                        )
                                    }
                                    onCloseDrawer()
                                }
                            },
                            onInteractiveDrawerCancel = {
                                isDrawerInteractivelyDragging = false
                                if (!uiState.isDrawerOpen) {
                                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                        drawerProgress.animateTo(
                                            targetValue = 0f,
                                            animationSpec = DrawerAutoCloseTweenSpec,
                                        )
                                    }
                                }
                            },
                            onEnterEditGrid = {
                                updateHomeNavigationState(HomeNavigationState.PageOverviewCarousel)
                            },
                            onExitEditGrid = {
                                updateHomeNavigationState(HomeNavigationState.Home)
                            },
                            onOpenPageOverview = {
                                updateHomeNavigationState(HomeNavigationState.PageOverviewCarousel)
                            },
                            onRegisterResolvedGridIconSize = { size -> resolvedHomeGridIconSize = size },
                            onOpenSettings = onOpenSettings,
                            blurWithDrawerProgress = useBlurredSurfaces,
                            overviewProgress = clampedOverview,
                            isOverviewActive = isOverviewVisible,
                            widgets = displayedHomeWidgets,
                            widgetHost = widgetHost,
                            onShowWidgetContextMenu = { widget, anchorBounds ->
                                if (debugFlags.experimentalWidgetsEnabled &&
                                    !dragState.isDragging &&
                                    !widgetDragState.isDragging &&
                                    landingOverlayState == null
                                ) {
                                    homeContextMenuState = null
                                    activeResizeWidgetId = widget.id
                                    widgetContextMenuState = WidgetContextMenuState(
                                        widget = widget,
                                        anchorBounds = anchorBounds,
                                    )
                                }
                            },
                            onRebindWidget = onRebindWidget,
                            isWidgetDragging = debugFlags.experimentalWidgetsEnabled && widgetDragState.isDragging,
                            isWidgetInteractionActive = debugFlags.experimentalWidgetsEnabled &&
                                (activeResizeWidgetId != null || widgetContextMenuState != null),
                            widgetDragFingerPositionProvider = { widgetDragFingerPosition },
                            activeDraggingWidgetId = if (debugFlags.experimentalWidgetsEnabled && widgetDragState.isDragging) {
                                widgetDragState.draggedWidget?.id
                            } else {
                                null
                            },
                            landingWidgetId = if (debugFlags.experimentalWidgetsEnabled) {
                                widgetLandingState?.widget?.id
                            } else {
                                null
                            },
                            widgetDragState = if (debugFlags.experimentalWidgetsEnabled) {
                                widgetDragState
                            } else {
                                WidgetDragState()
                            },
                            onRegisterHomeGridMetrics = { metrics -> homeGridMetrics = metrics },
                            onStartWidgetDrag = { widget, fingerPos, grabOffset ->
                                startWidgetDrag(widget, fingerPos, grabOffset)
                            },
                            onMoveWidgetDrag = { pos ->
                                if (!widgetDragState.isDragging) {
                                    updateWidgetDrag(pos)
                                }
                            },
                            onEndWidgetDrag = { pos -> commitWidgetDrag(pos) },
                            onCancelWidgetDrag = { cancelWidgetDrag() },
                        )
                    }

                    LauncherMode.HOME_ONLY -> {
                        HomeOnlyScreen(
                            homeOnlyItems = displayedHomeOnlyItems,
                            dockSlots = effectiveDockSlots,
                            gridSize = uiState.homeGridSize,
                            iconSizeOption = uiState.appIconSizeOption,
                            showHomeAppLabels = uiState.showHomeAppLabels,
                            showDockBackground = uiState.showDockBackground,
                            dragState = dragState,
                            activeDropTarget = activeDropTarget,
                            activeDraggingItemId = activeDraggingItemId,
                            dropImpactEvent = dropImpactEvent,
                            isLoading = uiState.isLoading,
                            pagerResetTrigger = uiState.pagerResetTrigger,
                            homeNavigationState = localNavState,
                            defaultHomePage = localDefaultHomePage,
                            explicitEmptyPages = localExplicitEmptyPages,
                            requestedPageJump = requestedPageJump,
                            loadIcon = loadIcon,
                            getCachedIcon = getCachedIcon,
                            rootCoordinates = { rootCoords },
                            onRegisterHomeGrid = { bounds, page ->
                                homeGridBounds = bounds
                                currentHomePage = page
                            },
                            onRegisterDockBounds = { bounds -> dockBounds = bounds },
                            onRegisterDockSlotBounds = { index, bounds -> dockSlotBounds[index] = bounds },
                            onStartHomeItemDrag = { item, rootPos ->
                                Snapshot.withMutableSnapshot {
                                    val baseline = committedOverrideItems ?: effectiveHomeOnlyItems
                                    homeContextMenuState = null
                                    landingOverlayState = null
                                    committedOverrideItems = null
                                    dragInitialIconTopLeft = null
                                    activeDraggedIconAnchor = null
                                    activeDraggingItemId = item.id
                                    originalItems = baseline
                                    previewItems = baseline
                                    lastAppliedHoverCell = DropTarget.HomeCell(
                                        page = item.placement.page,
                                        column = item.placement.column,
                                        row = item.placement.row,
                                    )
                                    dragState = DragState(
                                        isDragging = true,
                                        draggedApp = item.app,
                                        source = DragSource.HOME,
                                        sourceHomeItem = item.placement,
                                        fingerPosition = rootPos,
                                    )
                                }
                            },
                            onStartHomeItemDragWithIcon = { item, rootPos, iconTopLeft ->
                                Snapshot.withMutableSnapshot {
                                    val baseline = committedOverrideItems ?: effectiveHomeOnlyItems
                                    homeContextMenuState = null
                                    landingOverlayState = null
                                    committedOverrideItems = null
                                    dragInitialIconTopLeft = iconTopLeft
                                    activeDraggedIconAnchor = iconTopLeft?.let {
                                        Triple(item.placement.page, item.placement.column, item.placement.row) to it
                                    }
                                    activeDraggingItemId = item.id
                                    originalItems = baseline
                                    previewItems = baseline
                                    lastAppliedHoverCell = DropTarget.HomeCell(
                                        page = item.placement.page,
                                        column = item.placement.column,
                                        row = item.placement.row,
                                    )
                                    dragState = DragState(
                                        isDragging = true,
                                        draggedApp = item.app,
                                        source = DragSource.HOME,
                                        sourceHomeItem = item.placement,
                                        fingerPosition = rootPos,
                                    )
                                }
                            },
                            onRegisterDraggedIconPosition = { page, col, row, iconTopLeft ->
                                val key = Triple(page, col, row)
                                val current = activeDraggedIconAnchor
                                if (current == null || current.first != key || (current.second - iconTopLeft).getDistance() > 0.5f) {
                                    activeDraggedIconAnchor = key to iconTopLeft
                                }
                            },
                            onStartDockSlotDrag = { slotIdx, app, rootPos ->
                                Snapshot.withMutableSnapshot {
                                    val baseline = committedOverrideItems ?: effectiveHomeOnlyItems
                                    homeContextMenuState = null
                                    landingOverlayState = null
                                    committedOverrideItems = null
                                    dragInitialIconTopLeft = dockSlotBounds[slotIdx]?.topLeft
                                    activeDraggedIconAnchor = null
                                    activeDraggingItemId = java.util.UUID.randomUUID().toString()
                                    originalItems = baseline
                                    previewItems = baseline
                                    lastAppliedHoverCell = null
                                    dragState = DragState(
                                        isDragging = true,
                                        draggedApp = app,
                                        source = DragSource.DOCK,
                                        sourceDockIndex = slotIdx,
                                        fingerPosition = rootPos,
                                    )
                                }
                            },
                            onShowHomeContextMenu = { item, anchorBounds ->
                                if (!dragState.isDragging && landingOverlayState == null) {
                                    homeContextMenuState = HomeContextMenuState(
                                        app = item.app,
                                        placement = item.placement,
                                        anchorBounds = anchorBounds,
                                    )
                                }
                            },
                            onDismissHomeContextMenu = { homeContextMenuState = null },
                            onShowDockContextMenu = { slotIdx, app, anchorBounds ->
                                if (!dragState.isDragging && landingOverlayState == null) {
                                    homeContextMenuState = HomeContextMenuState(
                                        app = app,
                                        placement = null,
                                        anchorBounds = anchorBounds,
                                        dockSlotIndex = slotIdx,
                                    )
                                }
                            },
                            onAppClick = launchWithFeedback,
                            onAppLongClick = onAppLongClick,
                            onEnterEditGrid = {
                                updateHomeNavigationState(HomeNavigationState.PageOverviewCarousel)
                            },
                            onExitEditGrid = {
                                updateHomeNavigationState(HomeNavigationState.Home)
                            },
                            onOpenPageOverview = {
                                updateHomeNavigationState(HomeNavigationState.PageOverviewCarousel)
                            },
                            onRegisterResolvedGridIconSize = { size -> resolvedHomeGridIconSize = size },
                            onOpenSettings = onOpenSettings,
                            overviewProgress = clampedOverview,
                            isOverviewActive = isOverviewVisible,
                            widgets = displayedHomeOnlyWidgets,
                            widgetHost = widgetHost,
                            onShowWidgetContextMenu = { widget, anchorBounds ->
                                if (debugFlags.experimentalWidgetsEnabled &&
                                    !dragState.isDragging &&
                                    !widgetDragState.isDragging &&
                                    landingOverlayState == null
                                ) {
                                    homeContextMenuState = null
                                    activeResizeWidgetId = widget.id
                                    widgetContextMenuState = WidgetContextMenuState(
                                        widget = widget,
                                        anchorBounds = anchorBounds,
                                    )
                                }
                            },
                            onRebindWidget = onRebindWidget,
                            isWidgetDragging = debugFlags.experimentalWidgetsEnabled && widgetDragState.isDragging,
                            isWidgetInteractionActive = debugFlags.experimentalWidgetsEnabled &&
                                (activeResizeWidgetId != null || widgetContextMenuState != null),
                            widgetDragFingerPositionProvider = { widgetDragFingerPosition },
                            activeDraggingWidgetId = if (debugFlags.experimentalWidgetsEnabled && widgetDragState.isDragging) {
                                widgetDragState.draggedWidget?.id
                            } else {
                                null
                            },
                            landingWidgetId = if (debugFlags.experimentalWidgetsEnabled) {
                                widgetLandingState?.widget?.id
                            } else {
                                null
                            },
                            widgetDragState = if (debugFlags.experimentalWidgetsEnabled) {
                                widgetDragState
                            } else {
                                WidgetDragState()
                            },
                            onRegisterHomeGridMetrics = { metrics -> homeGridMetrics = metrics },
                            onStartWidgetDrag = { widget, fingerPos, grabOffset ->
                                startWidgetDrag(widget, fingerPos, grabOffset)
                            },
                            onMoveWidgetDrag = { pos ->
                                if (!widgetDragState.isDragging) {
                                    updateWidgetDrag(pos)
                                }
                            },
                            onEndWidgetDrag = { pos -> commitWidgetDrag(pos) },
                            onCancelWidgetDrag = { cancelWidgetDrag() },
                        )
                    }
                }
            }
            }
        }

        val isDrawerProgressVisible by remember {
            derivedStateOf { drawerProgress.value > 0.001f }
        }
        val keepDrawerOverlayMounted = !uiState.isSettingsOpen &&
            !uiState.isCapturingBlurWallpaper &&
            uiState.launcherMode == LauncherMode.APP_DRAWER

        if (keepDrawerOverlayMounted) {
            val immutableFilteredApps = remember(uiState.filteredApps) {
                OptimizedAppList(uiState.filteredApps)
            }
            val immutableAuraSuggestedApps = remember(uiState.auraSuggestedApps) {
                OptimizedAppList(uiState.auraSuggestedApps)
            }
            OptimizedAppDrawer(
                apps = immutableFilteredApps,
                gridSize = uiState.homeGridSize,
                iconSizeOption = uiState.appIconSizeOption,
                isLoading = uiState.isLoading,
                searchQuery = uiState.searchQuery,
                isDrawerOpen = uiState.isDrawerOpen,
                showAppLabels = uiState.showDrawerAppLabels,
                backgroundOpacity = DebugFlags.resolveEffectiveSurfaceOpacity(
                    configuredOpacity = debugFlags.optimizedDrawerOpacity,
                    isBlurConfigured = useBlurredSurfaces,
                ),
                drawerProgress = drawerProgress,
                containerHeightPx = rootHeightPx,
                loadIcon = loadIcon,
                getCachedIcon = getCachedIcon,
                rootCoordinates = { rootCoords },
                isSearchInputFocused = { isDrawerSearchFocused },
                auraSuggestedApps = immutableAuraSuggestedApps,
                auraTimeBlock = uiState.auraTimeBlock,
                showAuraSuggestions = uiState.auraSettings.isSmartTimeSuggestionsActive,
                onAppClick = launchWithFeedback,
                onAppLongClick = onAppLongClick,
                onShowAppContextMenu = { app, anchorBounds ->
                    if (!dragState.isDragging && landingOverlayState == null) {
                        homeContextMenuState = HomeContextMenuState(
                            app = app,
                            placement = null,
                            anchorBounds = anchorBounds,
                        )
                    }
                },
                onDismissAppContextMenu = { homeContextMenuState = null },
                onStartAppDrag = { app, rootPos ->
                    Snapshot.withMutableSnapshot {
                        val baseline = committedOverrideItems ?: uiState.homeItems
                        homeContextMenuState = null
                        landingOverlayState = null
                        committedOverrideItems = null
                        dragInitialIconTopLeft = null
                        activeDraggedIconAnchor = null
                        activeDraggingItemId = java.util.UUID.randomUUID().toString()
                        originalItems = baseline
                        previewItems = baseline
                        lastAppliedHoverCell = null
                        dragState = DragState(
                            isDragging = true,
                            draggedApp = app,
                            source = DragSource.DRAWER,
                            fingerPosition = rootPos,
                        )
                        isDrawerInteractivelyDragging = false
                    }
                    onCloseDrawer()
                },
                onStartAppDragWithIcon = { app, rootPos, iconTopLeft ->
                    Snapshot.withMutableSnapshot {
                        val baseline = committedOverrideItems ?: uiState.homeItems
                        homeContextMenuState = null
                        landingOverlayState = null
                        committedOverrideItems = null
                        dragInitialIconTopLeft = iconTopLeft
                        activeDraggedIconAnchor = null
                        activeDraggingItemId = java.util.UUID.randomUUID().toString()
                        originalItems = baseline
                        previewItems = baseline
                        lastAppliedHoverCell = null
                        dragState = DragState(
                            isDragging = true,
                            draggedApp = app,
                            source = DragSource.DRAWER,
                            fingerPosition = rootPos,
                        )
                        isDrawerInteractivelyDragging = false
                    }
                    onCloseDrawer()
                },
                onInteractiveDrawerDraggingChanged = { isDragging ->
                    isDrawerInteractivelyDragging = isDragging
                },
                surfaceMode = drawerSurfaceMode,
                onExitSearchToDrawer = {
                    shouldFocusDrawerSearch = false
                    onSearchQueryChanged("")
                    drawerSurfaceMode = DrawerSurfaceMode.DRAWER
                },
                isImeVisibleProvider = isImeVisibleOverride,
                searchContent = {
                    val effectiveRecentSearchApps = remember(uiState.recentSearchApps, uiState.allApps) {
                        LauncherPreferencesRepository.resolveRecentSearchApps(
                            savedKeys = uiState.recentSearchApps.map { it.componentKey },
                            installedApps = uiState.allApps,
                        )
                    }
                    val dockFallbackApps = remember(effectiveDockSlots) {
                        effectiveDockSlots.filterNotNull().take(4)
                    }
                    val effectiveRecentSearchShortcuts = remember(
                        uiState.recentSearchShortcuts,
                        uiState.allApps,
                        shortcutIndexVersion,
                        appShortcutsSearchProvider,
                    ) {
                        val liveShortcuts = if (appShortcutsSearchProvider.hasHostPermissionSnapshot) {
                            appShortcutsSearchProvider.currentCachedShortcuts()
                        } else {
                            null
                        }
                        LauncherPreferencesRepository.resolveRecentSearchShortcuts(
                            savedEntries = uiState.recentSearchShortcuts,
                            installedApps = uiState.allApps,
                            availableShortcuts = liveShortcuts,
                        )
                    }
                    val handleShortcutLaunch: (LocalSearchResult.Shortcut) -> Unit = { shortcut ->
                        onRecordRecentSearchShortcut(
                            RecentShortcutEntry(
                                packageName = shortcut.packageName,
                                shortcutId = shortcut.shortcutId,
                                label = shortcut.label,
                                appLabel = shortcut.appLabel,
                            ),
                        )
                        focusManager.clearFocus(force = true)
                        keyboardController?.hide()
                        if (onLaunchShortcutOverride != null) {
                            onLaunchShortcutOverride(shortcut)
                        } else {
                            launchAppShortcutById(
                                context = context,
                                packageName = shortcut.packageName,
                                shortcutId = shortcut.shortcutId,
                                userHandle = shortcut.userHandle,
                            )
                        }
                    }
                    val effectiveSearchHistory = remember(uiState.searchHistory, uiState.allApps, context) {
                        val settingEntryByAction = SystemSettingsSearchProvider.DEFAULT_ENTRIES
                            .associateBy { entry -> entry.intentAction }
                        LauncherPreferencesRepository.resolveSearchHistory(
                            savedEntries = uiState.searchHistory,
                            installedApps = uiState.allApps,
                        ).map { entry ->
                            if (entry.type == SearchHistoryDestinationType.SETTING) {
                                val resolved = settingEntryByAction[entry.target]?.let { settingEntry ->
                                    resolveSystemSettingTitle(context, settingEntry)
                                }
                                if (!resolved.isNullOrBlank()) entry.copy(label = resolved) else entry
                            } else {
                                entry
                            }
                        }
                    }
                    LocalSearchScreen(
                        searchState = localSearchState,
                        gridSize = uiState.homeGridSize,
                        loadIcon = loadIcon,
                        getCachedIcon = getCachedIcon,
                        rootCoordinates = { rootCoords },
                        onAppClick = { app ->
                            onRecordSearchHistory(
                                SearchHistoryEntry(
                                    type = SearchHistoryDestinationType.APP,
                                    label = app.label,
                                    target = app.componentKey,
                                    packageName = app.packageName,
                                ),
                            )
                            onSearchQueryChanged("")
                            launchWithFeedback(app)
                        },
                        onAppLongClick = onAppLongClick,
                        onShowAppContextMenu = { app, anchorBounds ->
                            if (!dragState.isDragging && landingOverlayState == null) {
                                homeContextMenuState = HomeContextMenuState(
                                    app = app,
                                    placement = null,
                                    anchorBounds = anchorBounds,
                                )
                            }
                        },
                        onResultClick = { result ->
                            when (result) {
                                is LocalSearchResult.Setting -> {
                                    onRecordSearchHistory(
                                        SearchHistoryEntry(
                                            type = SearchHistoryDestinationType.SETTING,
                                            label = result.title,
                                            target = result.action,
                                            fallbackTarget = result.fallbackAction,
                                        ),
                                    )
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                    launchSystemSetting(
                                        context = context,
                                        action = result.action,
                                        fallbackAction = result.fallbackAction,
                                    )
                                }
                                is LocalSearchResult.Shortcut -> handleShortcutLaunch(result)
                                else -> Unit
                            }
                        },
                        isSearchInputFocused = { isDrawerSearchFocused },
                        searchQuery = uiState.searchQuery,
                        iconSizeOption = uiState.appIconSizeOption,
                        recentApps = effectiveRecentSearchApps,
                        dockFallbackApps = dockFallbackApps,
                        recentShortcuts = effectiveRecentSearchShortcuts,
                        onShortcutClick = handleShortcutLaunch,
                        searchHistory = effectiveSearchHistory,
                        onHistoryEntryClick = { entry ->
                            onRecordSearchHistory(entry)
                            when (entry.type) {
                                SearchHistoryDestinationType.APP -> {
                                    val targetApp = uiState.allApps.firstOrNull {
                                        it.componentKey == entry.target ||
                                            (entry.packageName != null && it.packageName == entry.packageName) ||
                                            it.packageName == entry.target
                                    }
                                    if (targetApp != null) {
                                        onSearchQueryChanged("")
                                        launchWithFeedback(targetApp)
                                    }
                                }
                                SearchHistoryDestinationType.SETTING -> {
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                    launchSystemSetting(
                                        context = context,
                                        action = entry.target,
                                        fallbackAction = entry.fallbackTarget,
                                    )
                                }
                            }
                        },
                        showAppLabels = uiState.showDrawerAppLabels,
                    )
                },
                onCloseDrawer = {
                    invocationHaloController.retractAndCancel()
                    drawerSurfaceMode = DrawerSurfaceMode.DRAWER
                    onCloseDrawer()
                },
            )
        }

        val showUnifiedSearchBar = !uiState.isSettingsOpen && !uiState.isCapturingBlurWallpaper
        val horizontalBarPad = resolveLauncherOuterHorizontalPadding(uiState.homeGridSize)

        if (showUnifiedSearchBar &&
            !isOverviewVisible &&
            !dragState.isDragging &&
            uiState.launcherMode == LauncherMode.HOME_ONLY &&
            isHomeOnlySearchOpen
        ) {
            BackHandler {
                val isImeVisible = isImeVisibleOverride?.invoke()
                    ?: (ViewCompat.getRootWindowInsets(view)
                        ?.isVisible(WindowInsetsCompat.Type.ime()) == true)
                if (isImeVisible) {
                    keyboardController?.hide()
                } else {
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                    invocationHaloController.retractAndCancel()
                    isHomeOnlySearchOpen = false
                    shouldFocusDrawerSearch = false
                    onSearchQueryChanged("")
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = {
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                            invocationHaloController.retractAndCancel()
                            isHomeOnlySearchOpen = false
                            shouldFocusDrawerSearch = false
                            onSearchQueryChanged("")
                        })
                    }
                    .testTag("home_only_search_backdrop"),
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = resolveDrawerContainerColor(),
                    tonalElevation = 0.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = horizontalBarPad)
                        .padding(bottom = 84.dp)
                        .fillMaxWidth()
                        .widthIn(max = LAUNCHER_BAR_MAX_WIDTH)
                        .heightIn(min = 180.dp, max = 320.dp)
                        .pointerInput(Unit) { detectTapGestures { } }
                        .testTag("home_only_search_results"),
                ) {
                    val effectiveRecentSearchApps = remember(uiState.recentSearchApps, uiState.allApps) {
                        LauncherPreferencesRepository.resolveRecentSearchApps(
                            savedKeys = uiState.recentSearchApps.map { it.componentKey },
                            installedApps = uiState.allApps,
                        )
                    }
                    LocalSearchScreen(
                        searchState = localSearchState,
                        gridSize = uiState.homeGridSize,
                        loadIcon = loadIcon,
                        getCachedIcon = getCachedIcon,
                        rootCoordinates = { rootCoords },
                        onAppClick = { app ->
                            onRecordSearchHistory(
                                SearchHistoryEntry(
                                    type = SearchHistoryDestinationType.APP,
                                    label = app.label,
                                    target = app.componentKey,
                                    packageName = app.packageName,
                                ),
                            )
                            isHomeOnlySearchOpen = false
                            shouldFocusDrawerSearch = false
                            onSearchQueryChanged("")
                            launchWithFeedback(app)
                        },
                        onAppLongClick = onAppLongClick,
                        onShowAppContextMenu = { app, anchorBounds ->
                            if (!dragState.isDragging && landingOverlayState == null) {
                                homeContextMenuState = HomeContextMenuState(
                                    app = app,
                                    placement = null,
                                    anchorBounds = anchorBounds,
                                )
                            }
                        },
                        onResultClick = { result ->
                            when (result) {
                                is LocalSearchResult.Setting -> {
                                    onRecordSearchHistory(
                                        SearchHistoryEntry(
                                            type = SearchHistoryDestinationType.SETTING,
                                            label = result.title,
                                            target = result.action,
                                            fallbackTarget = result.fallbackAction,
                                        ),
                                    )
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                    isHomeOnlySearchOpen = false
                                    shouldFocusDrawerSearch = false
                                    onSearchQueryChanged("")
                                    launchSystemSetting(
                                        context = context,
                                        action = result.action,
                                        fallbackAction = result.fallbackAction,
                                    )
                                }
                                is LocalSearchResult.Shortcut -> {
                                    onRecordRecentSearchShortcut(
                                        RecentShortcutEntry(
                                            packageName = result.packageName,
                                            shortcutId = result.shortcutId,
                                            label = result.label,
                                            appLabel = result.appLabel,
                                        ),
                                    )
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                    isHomeOnlySearchOpen = false
                                    shouldFocusDrawerSearch = false
                                    onSearchQueryChanged("")
                                    if (onLaunchShortcutOverride != null) {
                                        onLaunchShortcutOverride(result)
                                    } else {
                                        launchAppShortcutById(
                                            context = context,
                                            packageName = result.packageName,
                                            shortcutId = result.shortcutId,
                                            userHandle = result.userHandle,
                                        )
                                    }
                                }
                                else -> Unit
                            }
                        },
                        isSearchInputFocused = { isDrawerSearchFocused },
                        searchQuery = uiState.searchQuery,
                        iconSizeOption = uiState.appIconSizeOption,
                        recentApps = effectiveRecentSearchApps,
                        showAllAppsWhenBlank = true,
                        showAppLabels = true,
                        contentBottomPadding = 12.dp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }
        }

        val isDrawerMostlyOpen by remember {
            derivedStateOf { drawerProgress.value >= 0.85f }
        }
        val barActiveMode = if (uiState.launcherMode == LauncherMode.APP_DRAWER) {
            uiState.isDrawerOpen || isDrawerMostlyOpen
        } else {
            isHomeOnlySearchOpen
        }
        AnimatedVisibility(
            visible = showUnifiedSearchBar && !isOverviewVisible,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(
                    dampingRatio = 0.84f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) + fadeIn(
                animationSpec = spring(
                    dampingRatio = 0.90f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = spring(
                    dampingRatio = 0.84f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) + fadeOut(
                animationSpec = spring(
                    dampingRatio = 0.90f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .testTag("bottom_search_bar_container"),
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                if (barActiveMode && !isOverviewVisible) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                            )
                            .testTag("bottom_search_bar_padding_shield"),
                    )
                }
                UnifiedSearchBar(
                    isDrawerOpen = barActiveMode,
                    isDragging = dragState.isDragging,
                    searchQuery = uiState.searchQuery,
                    requestSearchFocus = shouldFocusDrawerSearch,
                    searchSpherePosition = uiState.searchSpherePosition,
                    drawerProgress = { drawerProgress.value },
                    onSearchFocusHandled = { shouldFocusDrawerSearch = false },
                    onSearchFocusChanged = { focused ->
                        isDrawerSearchFocused = focused
                        if (focused && uiState.isDrawerOpen && uiState.launcherMode == LauncherMode.APP_DRAWER) {
                            drawerSurfaceMode = DrawerSurfaceMode.SEARCH
                        }
                    },
                    onWebSearchClick = {
                        if (uiState.invocationHaloEnabled) {
                            HapticsHelper.playGestureStart(view, haptic)
                            invocationHaloController.trigger(searchPillBounds ?: searchBarBounds)
                        }
                        onOpenSystemWebSearch()
                    },
                    onOpenDrawerAndFocusSearch = {
                        homeContextMenuState = null
                        shouldFocusDrawerSearch = true
                        if (uiState.invocationHaloEnabled) {
                            HapticsHelper.playGestureStart(view, haptic)
                            invocationHaloController.trigger(searchPillBounds ?: searchBarBounds)
                        }
                        if (uiState.launcherMode == LauncherMode.APP_DRAWER) {
                            drawerSurfaceMode = DrawerSurfaceMode.SEARCH
                            onOpenDrawer()
                        } else {
                            isHomeOnlySearchOpen = true
                        }
                    },
                    onSearchQueryChanged = onSearchQueryChanged,
                    onSubmitTopSearchMatch = {
                        (localSearchState.topAppResult ?: uiState.filteredApps.firstOrNull())?.let { topMatch ->
                            onRecordSearchHistory(
                                SearchHistoryEntry(
                                    type = SearchHistoryDestinationType.APP,
                                    label = topMatch.label,
                                    target = topMatch.componentKey,
                                    packageName = topMatch.packageName,
                                ),
                            )
                            isHomeOnlySearchOpen = false
                            shouldFocusDrawerSearch = false
                            onSearchQueryChanged("")
                            launchWithFeedback(topMatch)
                        }
                    },
                    onCloseDrawer = {
                        invocationHaloController.retractAndCancel()
                        if (uiState.launcherMode == LauncherMode.APP_DRAWER) {
                            drawerSurfaceMode = DrawerSurfaceMode.DRAWER
                            onCloseDrawer()
                        } else {
                            isHomeOnlySearchOpen = false
                            shouldFocusDrawerSearch = false
                            onSearchQueryChanged("")
                        }
                    },
                    onPillPositioned = { coords ->
                        searchPillBounds = coords.relativeBoundsTo(rootCoords)
                    },
                    isInteractionEnabled = !isOverviewVisible,
                    overviewProgress = 0f,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = horizontalBarPad, vertical = 14.dp)
                        .onGloballyPositioned { coords ->
                            searchBarBounds = coords.relativeBoundsTo(rootCoords)
                        },
                )
            }
        }

        if (isOverviewVisible || overviewProgress > 0.01f) {
            val activeOverviewItems = committedOverrideItems ?: if (uiState.launcherMode == LauncherMode.HOME_ONLY) {
                effectiveHomeOnlyItems
            } else {
                uiState.homeItems
            }
            val overviewPageCount = LauncherLayoutEngine.resolveTotalPageCountWithWidgets(
                placements = activeOverviewItems.map { it.placement },
                widgets = activeModeWidgets.map { it.toPlacement() },
                explicitEmptyPages = localExplicitEmptyPages,
            )
            PageOverviewCarousel(
                items = activeOverviewItems,
                pageCount = overviewPageCount,
                initialPage = currentHomePage.coerceIn(0, (overviewPageCount - 1).coerceAtLeast(0)),
                defaultHomePage = localDefaultHomePage.coerceIn(0, (overviewPageCount - 1).coerceAtLeast(0)),
                gridSize = uiState.homeGridSize,
                showHomeAppLabels = uiState.showHomeAppLabels,
                snapshotCache = pageSnapshotCache,
                loadIcon = loadIcon,
                getCachedIcon = getCachedIcon,
                onSelectPage = { selectedPage ->
                    pageJumpNonce++
                    requestedPageJump = pageJumpNonce to selectedPage
                    currentHomePage = selectedPage
                    updateHomeNavigationState(HomeNavigationState.Home)
                },
                onSetDefaultHomePage = { page ->
                    localDefaultHomePage = page.coerceIn(0, (overviewPageCount - 1).coerceAtLeast(0))
                    onSetDefaultHomePage(localDefaultHomePage)
                },
                onReorderPages = { fromPage, toPage ->
                    val remappedWidgets = LauncherLayoutEngine.remapWidgetsForPageReorder(
                        widgets = activeModeWidgets.map { it.toPlacement() },
                        fromPage = fromPage,
                        toPage = toPage,
                        totalPageCount = overviewPageCount,
                    )
                    val remappedBlockedCells = if (debugFlags.experimentalWidgetsEnabled && remappedWidgets.isNotEmpty()) {
                        LauncherLayoutEngine.widgetOccupiedCells(remappedWidgets, uiState.homeGridSize)
                    } else {
                        emptySet()
                    }
                    val preview = LauncherLayoutEngine.reorderHomePages(
                        placements = activeOverviewItems.map { it.placement },
                        fromPage = fromPage,
                        toPage = toPage,
                        totalPageCount = overviewPageCount,
                        defaultHomePage = localDefaultHomePage,
                        explicitEmptyPages = localExplicitEmptyPages,
                        isHomeOnly = uiState.launcherMode == LauncherMode.HOME_ONLY,
                        gridSize = uiState.homeGridSize,
                        autoArrange = uiState.autoArrangeHomeOnly,
                        blockedCells = remappedBlockedCells,
                    )
                    localDefaultHomePage = preview.updatedDefaultHomePage
                    localExplicitEmptyPages = preview.updatedExplicitEmptyPages
                    onReorderHomePages(fromPage, toPage)
                },
                onDeleteEmptyPage = { targetPage ->
                    val deleted = if (uiState.launcherMode == LauncherMode.HOME_ONLY) {
                        LauncherLayoutEngine.deleteEmptyHomePage(
                            placements = activeOverviewItems.map { it.placement },
                            targetPage = targetPage,
                            defaultHomePage = localDefaultHomePage,
                            explicitEmptyPages = localExplicitEmptyPages,
                        )
                    } else {
                        LauncherLayoutEngine.deleteHomePage(
                            placements = activeOverviewItems.map { it.placement },
                            targetPage = targetPage,
                            defaultHomePage = localDefaultHomePage,
                            explicitEmptyPages = localExplicitEmptyPages,
                        )
                    }
                    localDefaultHomePage = deleted.updatedDefaultHomePage
                    localExplicitEmptyPages = deleted.updatedExplicitEmptyPages
                    onDeleteEmptyHomePage(targetPage)
                },
                onOpenSettings = onOpenSettings,
                onDismissToEditGrid = {
                    updateHomeNavigationState(HomeNavigationState.Home)
                },
                onDismissToHome = {
                    updateHomeNavigationState(HomeNavigationState.Home)
                },
                isHomeOnly = uiState.launcherMode == LauncherMode.HOME_ONLY,
                isAutoArrangeEnabled = uiState.autoArrangeHomeOnly,
                onAddPage = {
                    val added = LauncherLayoutEngine.addEmptyHomePage(
                        placements = activeOverviewItems.map { it.placement },
                        defaultHomePage = localDefaultHomePage,
                        explicitEmptyPages = localExplicitEmptyPages,
                    )
                    localExplicitEmptyPages = added.updatedExplicitEmptyPages
                    localDefaultHomePage = added.updatedDefaultHomePage
                    onAddHomePage?.invoke() ?: (added.updatedPageCount - 1)
                },
                onToggleAutoArrange = { enabled ->
                    if (enabled) {
                        localExplicitEmptyPages = emptySet()
                    }
                    onToggleAutoArrangeHomeOnly(enabled)
                },
                onOpenWallpaperPicker = {
                    if (onOpenWallpaperPicker != null) {
                        onOpenWallpaperPicker.invoke()
                    } else {
                        launchSystemWallpaperPicker(context)
                    }
                },
                onOpenWidgetsPicker = if (debugFlags.experimentalWidgetsEnabled) {
                    { targetPage -> allAppsWidgetsTargetPage = targetPage }
                } else {
                    null
                },
                allowDeletePopulatedPages = uiState.launcherMode != LauncherMode.HOME_ONLY,
                iconSizeOption = uiState.appIconSizeOption,
                homeGridSizePx = homeGridBounds?.size,
                widgets = activeModeWidgets,
                modifier = Modifier.graphicsLayer {
                    val safeProgress = overviewProgress.coerceIn(0f, 1f)
                    val entryScale = lerp(1.06f, 1f, safeProgress)
                    scaleX = entryScale
                    scaleY = entryScale
                    alpha = safeProgress
                },
            )
        }

        LaunchedEffect(uiState.isDrawerOpen) {
            homeContextMenuState = null
        }

        val activeContextMenu = homeContextMenuState
        val menuMatchesSurface = activeContextMenu != null &&
            if (uiState.isDrawerOpen) {
                !activeContextMenu.isFromHome && !activeContextMenu.isFromDock
            } else {
                activeContextMenu.isFromHome || activeContextMenu.isFromDock
            }
        val menuBottomSafeClearancePx = remember(searchBarBounds, rootHeightPx, density) {
            val barTop = searchBarBounds?.top
            if (barTop != null && barTop > 0f && rootHeightPx > barTop) {
                (rootHeightPx - barTop) + with(density) { 10.dp.toPx() }
            } else {
                null
            }
        }
        if (activeContextMenu != null && menuMatchesSurface && !dragState.isDragging && !uiState.isSettingsOpen) {
            val showRemoveFromHome = activeContextMenu.isFromHome && uiState.launcherMode != LauncherMode.HOME_ONLY
            val handleEditShape: (AppInfo) -> Unit = { app ->
                shapePickerTarget = ShapePickerTarget(
                    app = app,
                    dockSlotIndex = activeContextMenu.dockSlotIndex,
                )
            }
            val handleAddToHome: (AppInfo) -> Unit = { app ->
                onAddAppToHome(app, currentHomePage)
                invocationHaloController.retractAndCancel()
                onCloseDrawer()
            }
            val handleQueryAppWidgets: suspend (String) -> Boolean = { packageName ->
                withContext(Dispatchers.IO) {
                    widgetHost?.getInstalledProvidersForPackage(packageName)?.isNotEmpty() == true
                }
            }
            val handleOpenAppWidgets: (AppInfo, HomeItemPlacement?) -> Unit = { app, placement ->
                homeContextMenuState = null
                widgetContextMenuState = null
                becomeWidgetPickerTarget = app to placement
            }

            if (debugFlags.newContextualMenuEnabled) {
                NewContextualMenu(
                    menuState = activeContextMenu,
                    showRemoveFromHome = showRemoveFromHome,
                    onAppInfo = { app -> onOpenAppInfo(app) },
                    onEditShape = handleEditShape,
                    onRemoveFromHome = { placement -> onRemoveFromHome(placement) },
                    onAddToHome = handleAddToHome,
                    onUninstall = { app -> onUninstallApp(app) },
                    onDismiss = { homeContextMenuState = null },
                    bottomSafeClearancePx = menuBottomSafeClearancePx,
                    shortcutsExpanded = uiState.contextMenuShortcutsExpanded,
                    onShortcutsExpandedChanged = onSetContextMenuShortcutsExpanded,
                    highLuminosity = uiState.contextMenuHighLuminosity,
                    experimentalWidgetsEnabled = debugFlags.experimentalWidgetsEnabled,
                    hasAppWidgetsOverride = hasAppWidgetsOverride,
                    queryAppHasWidgets = handleQueryAppWidgets,
                    onOpenAppWidgets = handleOpenAppWidgets,
                )
            } else {
                HomeIconContextMenu(
                    menuState = activeContextMenu,
                    showRemoveFromHome = showRemoveFromHome,
                    onAppInfo = { app -> onOpenAppInfo(app) },
                    onEditShape = handleEditShape,
                    onRemoveFromHome = { placement -> onRemoveFromHome(placement) },
                    onAddToHome = handleAddToHome,
                    onUninstall = { app -> onUninstallApp(app) },
                    onDismiss = { homeContextMenuState = null },
                    bottomSafeClearancePx = menuBottomSafeClearancePx,
                    shortcutsExpanded = uiState.contextMenuShortcutsExpanded,
                    onShortcutsExpandedChanged = onSetContextMenuShortcutsExpanded,
                    highLuminosity = uiState.contextMenuHighLuminosity,
                    experimentalWidgetsEnabled = debugFlags.experimentalWidgetsEnabled,
                    hasAppWidgetsOverride = hasAppWidgetsOverride,
                    queryAppHasWidgets = handleQueryAppWidgets,
                    onOpenAppWidgets = handleOpenAppWidgets,
                )
            }
        }

        val activeResizeWidget = remember(
            activeResizeWidgetId,
            activeModeWidgets,
            previewWidgetOverride,
            debugFlags.experimentalWidgetsEnabled,
        ) {
            if (!debugFlags.experimentalWidgetsEnabled) {
                null
            } else {
                val id = activeResizeWidgetId ?: return@remember null
                previewWidgetOverride?.takeIf { it.id == id }
                    ?: activeModeWidgets.firstOrNull { it.id == id }
            }
        }
        val showResizeFrame = activeResizeWidget != null &&
            debugFlags.experimentalWidgetsEnabled &&
            !dragState.isDragging &&
            !widgetDragState.isDragging &&
            !uiState.isSettingsOpen &&
            !uiState.isDrawerOpen &&
            localNavState == HomeNavigationState.Home &&
            homeGridMetrics.isValid &&
            activeResizeWidget.page == currentHomePage

        if (showResizeFrame) {
            val baseResizeWidget = activeModeWidgets.firstOrNull { it.id == activeResizeWidget.id }
                ?: activeResizeWidget
            val resolvedProvider = activeResizeWidget.providerInfo
                ?: widgetHost?.getProviderInfo(
                    appWidgetId = activeResizeWidget.appWidgetId,
                    fallbackProviderComponentKey = activeResizeWidget.providerComponentKey,
                )
            val resizeBounds = remember(
                resolvedProvider,
                baseResizeWidget.spanX,
                baseResizeWidget.spanY,
                uiState.homeGridSize,
                density.density,
                homeGridMetrics,
            ) {
                RepixelWidgetHost.computeWidgetResizeBounds(
                    providerInfo = resolvedProvider,
                    currentSpanX = baseResizeWidget.spanX,
                    currentSpanY = baseResizeWidget.spanY,
                    gridSize = uiState.homeGridSize,
                    density = density.density,
                    gridMetrics = homeGridMetrics,
                )
            }
            val otherWidgetCells = remember(activeModeWidgets, activeResizeWidget.id, uiState.homeGridSize) {
                LauncherLayoutEngine.cellItemWidgetsOccupiedCells(
                    widgets = activeModeWidgets.filterNot { it.id == activeResizeWidget.id },
                    gridSize = uiState.homeGridSize,
                )
            }
            WidgetResizeFrameOverlay(
                widget = activeResizeWidget,
                gridMetrics = homeGridMetrics,
                gridSize = uiState.homeGridSize,
                resizeBounds = resizeBounds,
                otherWidgetCells = otherWidgetCells,
                onHandleDragStart = {
                    widgetContextMenuState = null
                },
                onPreviewResize = { newCol, newRow, newSpanX, newSpanY ->
                    val isHomeOnly = uiState.launcherMode == LauncherMode.HOME_ONLY
                    val baseline = committedOverrideItems
                        ?: if (isHomeOnly) effectiveHomeOnlyItems else uiState.homeItems
                    val outcome = LauncherLayoutEngine.resizeWidgetWithHorizontalCascade(
                        currentPlacements = baseline.map { it.placement },
                        currentWidgets = activeModeWidgets.map { it.toPlacement() },
                        targetWidgetId = activeResizeWidget.id,
                        newCol = newCol,
                        newRow = newRow,
                        newSpanX = newSpanX,
                        newSpanY = newSpanY,
                        gridSize = uiState.homeGridSize,
                        resizeBounds = resizeBounds,
                        autoArrange = isHomeOnly && uiState.autoArrangeHomeOnly,
                    )
                    if (outcome != null) {
                        previewWidgetOverride = baseResizeWidget.copy(
                            col = outcome.placedWidget.column,
                            row = outcome.placedWidget.row,
                            spanX = outcome.placedWidget.spanX,
                            spanY = outcome.placedWidget.spanY,
                        )
                        previewItemsForWidget = resolveWidgetCascadePreviewItems(
                            updatedPlacements = outcome.updatedPlacements,
                            baselineItems = baseline,
                        )
                    }
                },
                onCommitResize = { newCol, newRow, newSpanX, newSpanY ->
                    val committed = onCommitWidgetResize(
                        activeResizeWidget.id,
                        newCol,
                        newRow,
                        newSpanX,
                        newSpanY,
                        resizeBounds,
                    )
                    val cascadedPreview = previewItemsForWidget
                    val committedWidgetsSnapshot = if (committed) {
                        activeModeWidgets.map { w ->
                            if (w.id == activeResizeWidget.id) {
                                w.copy(
                                    col = newCol,
                                    row = newRow,
                                    spanX = newSpanX,
                                    spanY = newSpanY,
                                )
                            } else {
                                w
                            }
                        }
                    } else {
                        null
                    }
                    Snapshot.withMutableSnapshot {
                        if (committed && cascadedPreview != null) {
                            committedOverrideItems = cascadedPreview
                        }
                        if (committedWidgetsSnapshot != null) {
                            committedOverrideWidgets = committedWidgetsSnapshot
                        }
                        previewWidgetOverride = null
                        previewItemsForWidget = null
                    }
                    if (committed) {
                        val metrics = homeGridMetrics
                        if (metrics.isValid) {
                            val newWidthPx = metrics.cellWidthPx * newSpanX +
                                metrics.columnSpacingPx * (newSpanX - 1).coerceAtLeast(0)
                            val newHeightPx = metrics.rowHeightPx * newSpanY
                            val innerWidthDp = (with(density) { newWidthPx.toDp() } - 8.dp).value.roundToInt()
                            val innerHeightDp = (with(density) { newHeightPx.toDp() } - 8.dp).value.roundToInt()
                            if (innerWidthDp > 0 && innerHeightDp > 0) {
                                widgetHost?.updateWidgetSizeForId(
                                    appWidgetId = activeResizeWidget.appWidgetId,
                                    widthDp = innerWidthDp,
                                    heightDp = innerHeightDp,
                                )
                            }
                        }
                        pageSnapshotCache.clear()
                    }
                },
                onCancelResize = {
                    previewWidgetOverride = null
                    previewItemsForWidget = null
                },
                onStartWidgetDrag = { widget, fingerPos, grabOffset ->
                    startWidgetDrag(widget, fingerPos, grabOffset)
                },
                onDismiss = {
                    activeResizeWidgetId = null
                    widgetContextMenuState = null
                    previewWidgetOverride = null
                    previewItemsForWidget = null
                },
            )
        }

        val activeWidgetContextMenu = widgetContextMenuState
        if (activeWidgetContextMenu != null &&
            debugFlags.experimentalWidgetsEnabled &&
            !dragState.isDragging &&
            !widgetDragState.isDragging &&
            !uiState.isSettingsOpen &&
            !uiState.isDrawerOpen
        ) {
            WidgetContextMenu(
                menuState = activeWidgetContextMenu,
                showRemoveAction = uiState.launcherMode != LauncherMode.HOME_ONLY,
                onBecomeIcon = { widget ->
                    widgetContextMenuState = null
                    activeResizeWidgetId = null
                    previewWidgetOverride = null
                    previewItemsForWidget = null
                    committedOverrideWidgets = activeModeWidgets.filterNot {
                        it.id == widget.id || it.appWidgetId == widget.appWidgetId
                    }
                    onRevertWidgetToIcon(widget)
                    pageSnapshotCache.clear()
                },
                onRemoveWidget = { widget ->
                    widgetContextMenuState = null
                    activeResizeWidgetId = null
                    previewWidgetOverride = null
                    previewItemsForWidget = null
                    committedOverrideWidgets = activeModeWidgets.filterNot {
                        it.id == widget.id || it.appWidgetId == widget.appWidgetId
                    }
                    onRemoveWidget(widget)
                    pageSnapshotCache.clear()
                },
                onDismiss = {
                    widgetContextMenuState = null
                    activeResizeWidgetId = null
                    previewWidgetOverride = null
                    previewItemsForWidget = null
                },
                highLuminosity = uiState.contextMenuHighLuminosity,
                showBackdrop = !showResizeFrame,
            )
        }

        AnimatedVisibility(
            visible = dragState.isDragging &&
                dragState.source == DragSource.HOME &&
                !uiState.isSettingsOpen,
            enter = fadeIn(animationSpec = tween(140)) + slideInVertically(
                animationSpec = tween(160),
                initialOffsetY = { -it / 2 },
            ),
            exit = fadeOut(animationSpec = tween(120)),
        ) {
            RemoveFromHomeDropZone(
                isHighlighted = activeDropTarget == DropTarget.RemoveFromHome,
                rootCoordinates = { rootCoords },
                onRegisterBounds = { removeZoneBounds = it },
            )
        }

        val fallbackGhostSize = if (uiState.homeGridSize == HomeGridSize.GRID_5X6 &&
            uiState.appIconSizeOption == AppIconSizeOption.LARGE
        ) {
            66.dp
        } else {
            uiState.appIconSizeOption.sizeDp.dp
        }
        val ghostSize = resolvedHomeGridIconSize ?: fallbackGhostSize

        val activeLanding = landingOverlayState
        val overlayApp = if (dragState.isDragging) dragState.draggedApp else activeLanding?.app
        val overlayKey = activeDraggingItemId ?: activeLanding?.itemId ?: overlayApp?.componentKey
        val measuredLandingTargetTopLeft = activeLanding?.let { landing ->
            activeDraggedIconAnchor
                ?.takeIf { it.first == Triple(landing.targetPage, landing.targetColumn, landing.targetRow) }
                ?.second
        }
        val overlayLabelStyle = IconLabelTokens.resolveHomeLabelStyle(uiState.homeGridSize)
        val overlayLabelSpacing = IconLabelTokens.ICON_TO_LABEL_SPACING
        if (overlayApp != null && overlayKey != null && (dragState.isDragging || activeLanding != null)) {
            key(overlayKey) {
                ActiveDragIconOverlay(
                    app = overlayApp,
                    fingerPosition = dragState.fingerPosition,
                    horizontalVelocityPxPerSec = dragState.horizontalVelocityPxPerSec,
                    landingState = activeLanding,
                    iconSize = ghostSize,
                    showLabel = uiState.showHomeAppLabels,
                    loadIcon = loadIcon,
                    getCachedIcon = getCachedIcon,
                    initialIconTopLeft = dragInitialIconTopLeft,
                    targetIconTopLeft = measuredLandingTargetTopLeft,
                    labelSpacing = overlayLabelSpacing,
                    labelStyle = overlayLabelStyle,
                    onLandingComplete = {
                        val landing = landingOverlayState ?: return@ActiveDragIconOverlay
                        Snapshot.withMutableSnapshot {
                            val finalItems = landing.committedItems
                            // Lock exact committed layout synchronously so the grid NEVER flashes back
                            // to stale pre-drop uiState.homeItems while DataStore/StateFlow emits.
                            committedOverrideItems = finalItems
                            activeDraggingItemId = null
                            landingOverlayState = null
                            dragInitialIconTopLeft = null
                            activeDraggedIconAnchor = null
                            previewItems = null
                            originalItems = null
                            lastAppliedHoverCell = null
                            // Trigger the dropped-icon squish + staggered outward neighbor ripple
                            // on the exact touchdown frame after the overlay finishes landing.
                            dropImpactNonce += 1L
                            dropImpactEvent = HomeDropImpactEvent(
                                eventId = dropImpactNonce,
                                droppedItemId = landing.itemId,
                                droppedAppComponentKey = landing.app.componentKey,
                                page = landing.targetPage,
                                targetColumn = landing.targetColumn,
                                targetRow = landing.targetRow,
                            )
                            if (onCommitHomePlacements != null) {
                                onCommitHomePlacements(
                                    finalItems.map { it.placement },
                                    landing.source,
                                    landing.sourceDockIndex,
                                )
                            } else {
                                onDropOnHomeCell(
                                    landing.app,
                                    landing.source,
                                    landing.sourceHomeItem,
                                    landing.sourceDockIndex,
                                    landing.targetPage,
                                    landing.targetColumn,
                                    landing.targetRow,
                                )
                            }
                        }
                        RepixelHaptics.performSubtleTick(view, haptic)
                    },
                )
            }
        }

        val activeWidgetLanding = widgetLandingState
        val showWidgetDragOverlay = debugFlags.experimentalWidgetsEnabled &&
            !uiState.isSettingsOpen &&
            !uiState.isDrawerOpen &&
            homeGridMetrics.isValid &&
            ((widgetDragState.isDragging && widgetDragState.draggedWidget != null) || activeWidgetLanding != null)
        if (showWidgetDragOverlay) {
            val widgetOverlayKey = widgetDragState.draggedWidget?.id ?: activeWidgetLanding?.widget?.id
            if (widgetOverlayKey != null) {
                key(widgetOverlayKey) {
                    WidgetDragPreviewOverlay(
                        dragState = widgetDragState,
                        gridMetrics = homeGridMetrics,
                        getCachedIcon = getCachedIcon,
                        fingerPositionProvider = { widgetDragFingerPosition },
                        snapshotBitmap = widgetDragSnapshot,
                        landingState = activeWidgetLanding,
                        onLandingComplete = {
                            widgetLandingState = null
                            widgetDragSnapshot = null
                        },
                    )
                }
            }
        }

        val selectedApp = uiState.selectedAppForMenu
        if (selectedApp != null && !uiState.isCapturingBlurWallpaper) {
            val isPinned = effectiveDockSlots.any { it?.componentKey == selectedApp.componentKey }
            AppActionsSheet(
                app = selectedApp,
                isPinnedToDock = isPinned,
                loadIcon = loadIcon,
                getCachedIcon = getCachedIcon,
                onToggleDockPin = {
                    val updated = onToggleDockPin(selectedApp)
                    if (!updated) {
                        onDismissAppActions()
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                context.getString(R.string.dock_full_message)
                            )
                        }
                    }
                },
                onEditShape = {
                    onDismissAppActions()
                    shapePickerTarget = ShapePickerTarget(app = selectedApp, dockSlotIndex = null)
                },
                onOpenAppInfo = { onOpenAppInfo(selectedApp) },
                onDismiss = onDismissAppActions,
            )
        }

        val activeShapePickerTarget = shapePickerTarget
        if (activeShapePickerTarget != null && !uiState.isCapturingBlurWallpaper && !uiState.isSettingsOpen) {
            val activeShapePickerApp = activeShapePickerTarget.app
            val activeDockSlotIndex = activeShapePickerTarget.dockSlotIndex
            val isDockEdgeWithBackgroundActive = uiState.showDockBackground &&
                activeDockSlotIndex != null &&
                isDockEdgeIndex(activeDockSlotIndex, effectiveDockSlots.size)
            val activeCustomShapes = if (isReiEnabled) reiCustomShapes else customIconShapes
            val existingOverride = activeCustomShapes[activeShapePickerApp.componentKey]
                ?: activeCustomShapes[activeShapePickerApp.packageName]
            val baseShape = if (isReiEnabled) {
                resolveReiIconShape(
                    packageName = activeShapePickerApp.packageName,
                    reiSeed = reiSeed,
                    baseShapeProbability = reiBaseShapeProbability,
                    baseShape = reiBaseShape,
                    enabledAccentShapes = reiEnabledAccentShapes,
                    appCategory = activeShapePickerApp.shapeCategory,
                    categoryShapesEnabled = reiCategoryShapesEnabled,
                    componentKey = activeShapePickerApp.componentKey,
                    categoryShapesConfig = reiCategoryShapesConfig,
                )
            } else {
                globalIconShape
            }
            val effectiveReiEnabled = isReiEnabled && uiState.enhancedIconsEnabled
            val effectiveInitialShape = if (isDockEdgeWithBackgroundActive) {
                resolveDockEdgeConstrainedShape(
                    shape = existingOverride ?: baseShape,
                    packageName = activeShapePickerApp.packageName,
                    isReiEnabled = effectiveReiEnabled,
                )
            } else {
                existingOverride ?: baseShape
            }
            val effectiveResetTargetShape = if (isDockEdgeWithBackgroundActive) {
                resolveDockEdgeConstrainedShape(
                    shape = baseShape,
                    packageName = activeShapePickerApp.packageName,
                    isReiEnabled = effectiveReiEnabled,
                )
            } else {
                baseShape
            }
            IconShapePickerBottomSheet(
                app = activeShapePickerApp,
                currentShape = effectiveInitialShape,
                globalIconShape = effectiveResetTargetShape,
                hasCustomOverride = existingOverride != null,
                isDockEdgeWithBackgroundActive = isDockEdgeWithBackgroundActive,
                loadIcon = loadIcon,
                getCachedIcon = getCachedIcon,
                onSelectShape = { selected ->
                    onSelectCustomIconShape(activeShapePickerApp.componentKey, selected)
                },
                onResetShape = {
                    onResetCustomIconShape(activeShapePickerApp.componentKey)
                },
                onDismiss = { shapePickerTarget = null },
            )
        }

        val activeWidgetPickerTarget = becomeWidgetPickerTarget
        val activeWidgetPickerOptions = becomeWidgetPickerOptions
        if (activeWidgetPickerTarget != null &&
            activeWidgetPickerOptions != null &&
            debugFlags.experimentalWidgetsEnabled &&
            !uiState.isCapturingBlurWallpaper &&
            !uiState.isSettingsOpen
        ) {
            BecomeWidgetPickerSheet(
                app = activeWidgetPickerTarget.first,
                options = activeWidgetPickerOptions,
                getCachedIcon = getCachedIcon,
                onSelectOption = { selectedOption ->
                    val target = becomeWidgetPickerTarget
                    becomeWidgetPickerTarget = null
                    becomeWidgetPickerOptions = null
                    if (target != null) {
                        val resolvedPage = target.second?.page ?: currentHomePage
                        onRequestAddWidget(
                            target.first,
                            target.first.packageName,
                            target.second,
                            resolvedPage,
                            selectedOption,
                        )
                        if (target.second == null) {
                            onCloseDrawer()
                        }
                    }
                },
                onDismiss = {
                    becomeWidgetPickerTarget = null
                    becomeWidgetPickerOptions = null
                },
            )
        }

        val activeAllAppsWidgetsPage = allAppsWidgetsTargetPage
        if (activeAllAppsWidgetsPage != null &&
            debugFlags.experimentalWidgetsEnabled &&
            !uiState.isCapturingBlurWallpaper &&
            !uiState.isSettingsOpen
        ) {
            AllAppsWidgetsSheet(
                targetPage = activeAllAppsWidgetsPage,
                groups = allAppsWidgetGroups.orEmpty(),
                isLoading = isAllAppsWidgetsLoading && allAppsWidgetGroups == null,
                getCachedIcon = getCachedIcon,
                onSelectWidget = { group, option ->
                    val targetPage = activeAllAppsWidgetsPage
                    allAppsWidgetsTargetPage = null
                    allAppsWidgetGroups = null
                    onRequestAddWidget(
                        group.appInfo,
                        group.packageName,
                        null,
                        targetPage,
                        option,
                    )
                    pageJumpNonce++
                    requestedPageJump = pageJumpNonce to targetPage
                    currentHomePage = targetPage
                    updateHomeNavigationState(HomeNavigationState.Home)
                },
                onDismiss = {
                    allAppsWidgetsTargetPage = null
                },
            )
        }

        if (uiState.invocationHaloEnabled && invocationHaloController.isVisible && !uiState.isCapturingBlurWallpaper) {
            InvocationHaloOverlay(
                controller = invocationHaloController,
                style = uiState.invocationHaloStyle,
                liveOriginBounds = searchPillBounds,
            )
        }

        val homeBlurPermissionLauncher = rememberLauncherForActivityResult(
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
        val showHomeBlurPromptOverlay = !uiState.isSettingsOpen &&
            !uiState.isCapturingBlurWallpaper &&
            !uiState.isDrawerOpen &&
            !isDrawerProgressVisible &&
            !isOverviewVisible &&
            localNavState == HomeNavigationState.Home &&
            !dragState.isDragging &&
            !widgetDragState.isDragging &&
            uiState.selectedAppForMenu == null &&
            homeContextMenuState == null &&
            widgetContextMenuState == null &&
            activeResizeWidgetId == null &&
            becomeWidgetPickerTarget == null &&
            allAppsWidgetsTargetPage == null &&
            !isHomeOnlySearchOpen &&
            uiState.realBlurEnabled &&
            uiState.showHomeBlurPrompt

        AnimatedVisibility(
            visible = showHomeBlurPromptOverlay,
            enter = fadeIn(animationSpec = tween(180)) + slideInVertically(
                animationSpec = tween(220),
                initialOffsetY = { -it / 2 },
            ),
            exit = fadeOut(animationSpec = tween(150)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            HomeBlurOutdatedPromptCard(
                onPostpone = {
                    RepixelHaptics.performSubtleTick(view, haptic)
                    onPostponeHomeBlurPrompt()
                },
                onUpdate = {
                    RepixelHaptics.performSubtleTick(view, haptic)
                    if (WallpaperBlurCache.hasWallpaperReadPermission(context)) {
                        onStartCaptureBlurWallpaper()
                    } else {
                        homeBlurPermissionLauncher.launch(
                            WallpaperBlurCache.requiredWallpaperPermission()
                        )
                    }
                },
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 78.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(24.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        }

        AnimatedVisibility(
            visible = initialSetupState.isVisible,
            enter = EnterTransition.None,
            exit = fadeOut(
                animationSpec = tween(
                    durationMillis = 360,
                    easing = FastOutSlowInEasing,
                )
            ),
            modifier = Modifier.fillMaxSize(),
        ) {
            InitialSetupScreen(
                state = initialSetupState,
                onContinue = onCompleteInitialSetup,
            )
        }
    }
    }
    }
}

@Composable
private fun HomeBlurOutdatedPromptCard(
    onPostpone: () -> Unit,
    onUpdate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        tonalElevation = 2.dp,
        shadowElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .testTag("home_blur_outdated_prompt"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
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
                        text = stringResource(R.string.blur_outdated_home_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Text(
                        text = stringResource(R.string.blur_outdated_home_message),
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
                    onClick = onPostpone,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("home_blur_postpone_button"),
                ) {
                    Text(
                        text = stringResource(R.string.blur_outdated_postpone_action),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }

                Button(
                    onClick = onUpdate,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("home_blur_update_button"),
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
private fun DrawerProgressBlurredWallpaperBackdrop(
    blurredWallpaper: ImageBitmap,
    drawerProgress: () -> Float,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = drawerProgress().coerceIn(0f, 1f)
            }
            .testTag("optimized_drawer_dynamic_blur_backdrop"),
    ) {
        Image(
            bitmap = blurredWallpaper,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.Medium,
            modifier = Modifier
                .fillMaxSize()
                .blur(
                    radius = FrostedGlassTokens.GLOBAL_WALLPAPER_BLUR_RADIUS,
                    edgeTreatment = BlurredEdgeTreatment.Rectangle,
                ),
        )
    }
}

internal fun launchSystemWallpaperPicker(context: Context): Boolean {
    val directIntent = Intent(Intent.ACTION_SET_WALLPAPER).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return runCatching {
        context.startActivity(directIntent)
        true
    }.getOrElse {
        runCatching {
            val chooser = Intent.createChooser(
                Intent(Intent.ACTION_SET_WALLPAPER),
                context.getString(R.string.overview_action_wallpaper),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }
}

