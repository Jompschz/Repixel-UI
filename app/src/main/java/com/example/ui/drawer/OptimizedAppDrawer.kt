package com.example.ui.drawer

import android.graphics.Matrix
import android.graphics.Path
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp as floatLerp
import androidx.compose.ui.zIndex
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.R
import com.example.data.AuraSuggestionsManager
import com.example.model.AppIconSizeOption
import com.example.model.AppInfo
import com.example.model.AuraTimeBlock
import com.example.model.DebugFlags
import com.example.model.DynamicIconType
import com.example.model.HomeGridSize
import com.example.model.IconBevelStrength
import com.example.model.IconShape
import com.example.model.LocalDebugFlags
import com.example.model.ProcessedAppIcon
import com.example.ui.components.DynamicIconLayerContent
import com.example.ui.components.IconLabelTokens
import com.example.ui.components.LocalCustomIconShapes
import com.example.ui.components.LocalDynamicIconsEnabled
import com.example.ui.components.LocalEnhancedIconsEnabled
import com.example.ui.components.LocalGlobalIconShape
import com.example.ui.components.LocalIconBevelDarkTheme
import com.example.ui.components.LocalIconBevelEnabled
import com.example.ui.components.LocalIconBevelSoftGlowEnabled
import com.example.ui.components.LocalIconBevelStrength
import com.example.ui.components.LocalReiBaseShape
import com.example.ui.components.LocalReiBaseShapeProbability
import com.example.ui.components.LocalReiCategoryShapesConfig
import com.example.ui.components.LocalReiCategoryShapesEnabled
import com.example.ui.components.LocalReiCustomIconShapes
import com.example.ui.components.LocalReiEnabled
import com.example.ui.components.LocalReiEnabledAccentShapes
import com.example.ui.components.LocalReiSeed
import com.example.ui.components.LocalReiShapePhysicsEnabled
import com.example.ui.components.LocalThemedIconsEnabled
import com.example.ui.components.MorphPolygonShape
import com.example.ui.components.getCachedIconMorph
import com.example.ui.components.iconBevelOverlay
import com.example.ui.components.rei.DrawerShapePhysicsDefaults
import com.example.ui.components.rei.rememberDrawerShapePhysicsState
import com.example.ui.components.relativeBoundsTo
import com.example.search.DrawerSurfaceMode
import com.example.ui.components.relativeOffsetTo
import com.example.ui.components.resolveActiveDynamicIconType
import com.example.ui.components.resolveDrawerContainerColor
import com.example.ui.components.resolveEffectiveIconShape
import com.example.ui.components.resolveGridIconSize
import com.example.ui.components.toComposeShape
import com.example.ui.screens.labelRes
import com.example.ui.theme.GoogleSansFlexFontFamily
import com.example.ui.theme.LocalPixelPalette
import com.example.ui.util.HapticsHelper
import com.example.ui.util.RepixelHaptics
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.abs

@Immutable
data class OptimizedAppList(
    val apps: List<AppInfo>,
)

internal val DrawerEmphasizedDecelerateEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)

internal val DrawerSpringSpec: SpringSpec<Float> = spring(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = 900f,
    visibilityThreshold = 0.002f,
)

internal val DrawerAutoOpenTweenSpec: TweenSpec<Float> = tween(
    durationMillis = 240,
    easing = DrawerEmphasizedDecelerateEasing,
)

internal val DrawerAutoCloseTweenSpec: TweenSpec<Float> = tween(
    durationMillis = 200,
    easing = DrawerEmphasizedDecelerateEasing,
)

internal const val DRAWER_MAX_INITIAL_VELOCITY = 12f

private const val OPT_LONG_PRESS_MENU_TIMEOUT_MS = 460L
private val OPT_CONTEXT_MENU_TO_DRAG_THRESHOLD_DP = 10.dp
private val OPT_TOP_FADE_HEIGHT_DP = 32.dp
private val OPT_SEARCH_BAR_TOP_DP = 60.dp + 14.dp
private val OPT_SEARCH_BAR_FADE_MARGIN_DP = 16.dp
private val OPT_BOTTOM_FADE_END_DP = OPT_SEARCH_BAR_TOP_DP + OPT_SEARCH_BAR_FADE_MARGIN_DP
private val OPT_BOTTOM_FADE_TRANSITION_DP = 32.dp
private val OPT_BOTTOM_FADE_START_DP = OPT_BOTTOM_FADE_END_DP + OPT_BOTTOM_FADE_TRANSITION_DP
private val OPT_GRID_BOTTOM_PADDING_DP = OPT_BOTTOM_FADE_START_DP + 4.dp

private val OptTouchMorphSpringSpec: SpringSpec<Float> = spring(
    dampingRatio = 0.68f,
    stiffness = Spring.StiffnessMediumLow,
)

// Single reusable label TextStyle (Google Sans Flex Medium, 14.sp/17.sp, strictly no Shadow)
private val OptimizedDrawerLabelStyle = IconLabelTokens.DRAWER_STYLE

private class OptimizedCoordsHolder(var coords: LayoutCoordinates? = null)

/**
 * Default high-FPS App Drawer for RepixelUI:
 * - `translationY` and `alpha` are read strictly inside `Modifier.graphicsLayer` on the drawer root
 *   container so swipe-to-open/close skips Composition and Layout phases completely.
 * - Tinted Monet surface with zero per-item `Modifier.blur()` and dynamic backdrop blur driven by
 *   drawer progress.
 * - Icons are pre-decoded, scaled to exact grid pixel size, and pre-masked on `Dispatchers.Default`
 *   in [OptimizedDrawerIconCache] (`LruCache`), keeping REI shape idle during scroll and reserving
 *   `Morph` / `rotationZ` in `graphicsLayer` strictly for active icon touch/interaction.
 * - Split `UnifiedSearchBar` stays hosted outside the `LazyVerticalGrid` in the parent `Box`.
 */
@Composable
fun OptimizedAppDrawer(
    apps: OptimizedAppList,
    gridSize: HomeGridSize,
    iconSizeOption: AppIconSizeOption,
    isLoading: Boolean,
    searchQuery: String,
    isDrawerOpen: Boolean,
    drawerProgress: Animatable<Float, AnimationVector1D>,
    containerHeightPx: Float,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    rootCoordinates: () -> LayoutCoordinates?,
    onAppClick: (AppInfo) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onStartAppDrag: (AppInfo, Offset) -> Unit,
    onStartAppDragWithIcon: ((AppInfo, Offset, Offset?) -> Unit)? = null,
    onShowAppContextMenu: ((AppInfo, Rect) -> Unit)? = null,
    onDismissAppContextMenu: (() -> Unit)? = null,
    onInteractiveDrawerDraggingChanged: (Boolean) -> Unit,
    onCloseDrawer: () -> Unit,
    showAppLabels: Boolean = true,
    backgroundOpacity: Float = DebugFlags.DEFAULT_OPTIMIZED_DRAWER_OPACITY,
    isSearchInputFocused: (() -> Boolean)? = null,
    auraSuggestedApps: OptimizedAppList = OptimizedAppList(emptyList()),
    auraTimeBlock: AuraTimeBlock = AuraTimeBlock.MORNING,
    showAuraSuggestions: Boolean = false,
    surfaceMode: DrawerSurfaceMode = DrawerSurfaceMode.DRAWER,
    onExitSearchToDrawer: () -> Unit = {},
    searchContent: (@Composable () -> Unit)? = null,
    isImeVisibleProvider: (() -> Boolean)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val coroutineScope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    val currentContainerHeightPx by rememberUpdatedState(containerHeightPx.coerceAtLeast(1f))
    val currentOnInteractiveDraggingChanged by rememberUpdatedState(onInteractiveDrawerDraggingChanged)
    val currentOnCloseDrawer by rememberUpdatedState(onCloseDrawer)
    val currentRootCoordinates by rememberUpdatedState(rootCoordinates)
    val currentOnAppClick by rememberUpdatedState(onAppClick)
    val currentOnAppLongClick by rememberUpdatedState(onAppLongClick)
    val currentOnStartAppDrag by rememberUpdatedState(onStartAppDrag)
    val currentOnStartAppDragWithIcon by rememberUpdatedState(onStartAppDragWithIcon)
    val currentOnShowAppContextMenu by rememberUpdatedState(onShowAppContextMenu)
    val currentOnDismissAppContextMenu by rememberUpdatedState(onDismissAppContextMenu)
    val currentIsSearchInputFocused by rememberUpdatedState(isSearchInputFocused)
    val currentSurfaceMode by rememberUpdatedState(surfaceMode)
    val currentOnExitSearchToDrawer by rememberUpdatedState(onExitSearchToDrawer)
    val currentIsImeVisibleProvider by rememberUpdatedState(isImeVisibleProvider)

    BackHandler(enabled = isDrawerOpen) {
        if (currentSurfaceMode == DrawerSurfaceMode.SEARCH) {
            val isImeVisible = currentIsImeVisibleProvider?.invoke()
                ?: (ViewCompat.getRootWindowInsets(view)
                    ?.isVisible(WindowInsetsCompat.Type.ime()) == true)
            if (isImeVisible) {
                keyboardController?.hide()
            } else {
                focusManager.clearFocus(force = true)
                keyboardController?.hide()
                currentOnExitSearchToDrawer()
            }
        } else {
            currentOnInteractiveDraggingChanged(false)
            currentOnCloseDrawer()
        }
    }

    var isDismissing by remember { mutableStateOf(false) }
    var hasFiredGestureStartHaptic by remember { mutableStateOf(false) }
    var hasDismissedKeyboardThisDrag by remember { mutableStateOf(false) }

    LaunchedEffect(isDrawerOpen) {
        if (isDrawerOpen) {
            isDismissing = false
            hasFiredGestureStartHaptic = false
            hasDismissedKeyboardThisDrag = false
        }
    }

    fun isKeyboardVisible(): Boolean {
        val isImeVisible = ViewCompat.getRootWindowInsets(view)
            ?.isVisible(WindowInsetsCompat.Type.ime()) == true
        val isSearchActive = currentIsSearchInputFocused?.invoke() ?: false
        return isImeVisible || isSearchActive
    }

    fun dismissKeyboardOnScroll() {
        if (!isKeyboardVisible()) return
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    val dismissThresholdPx = with(density) { 44.dp.toPx() }
    val dismissVelocityPxPerSec = with(density) { 300.dp.toPx() }
    val keyboardDismissDragSlopPx = with(density) { 6.dp.toPx() }

    fun snapProgressByDelta(deltaY: Float): Float {
        val current = drawerProgress.value
        val next = (current - deltaY / currentContainerHeightPx).coerceIn(0f, 1f)
        if (next != current) {
            if (!hasFiredGestureStartHaptic) {
                hasFiredGestureStartHaptic = true
                HapticsHelper.playGestureStart(view, haptic)
            }
            currentOnInteractiveDraggingChanged(true)
            coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                drawerProgress.snapTo(next)
            }
        }
        return (current - next) * currentContainerHeightPx
    }

    fun dismissWithAnimation(velocityY: Float = 0f) {
        if (isDismissing) return
        isDismissing = true
        hasFiredGestureStartHaptic = false
        currentOnInteractiveDraggingChanged(false)
        val initialVelocity = (-velocityY / currentContainerHeightPx).coerceIn(-DRAWER_MAX_INITIAL_VELOCITY, 0f)
        coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
            drawerProgress.animateTo(
                targetValue = 0f,
                animationSpec = DrawerSpringSpec,
                initialVelocity = initialVelocity,
            )
        }
        currentOnCloseDrawer()
    }

    fun snapBackToOpen(velocityY: Float = 0f) {
        if (isDismissing) return
        hasFiredGestureStartHaptic = false
        currentOnInteractiveDraggingChanged(false)
        val initialVelocity = (-velocityY / currentContainerHeightPx).coerceIn(0f, DRAWER_MAX_INITIAL_VELOCITY)
        coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
            drawerProgress.animateTo(
                targetValue = 1f,
                animationSpec = DrawerSpringSpec,
                initialVelocity = initialVelocity,
            )
        }
    }

    fun handleGestureRelease(velocityY: Float) {
        if (isDismissing) return
        hasFiredGestureStartHaptic = false
        val draggedDownPx = (1f - drawerProgress.value) * currentContainerHeightPx
        when {
            velocityY <= -dismissVelocityPxPerSec -> snapBackToOpen(velocityY)
            draggedDownPx >= dismissThresholdPx ||
                ((drawerProgress.value < 1f || !gridState.canScrollBackward) && velocityY >= dismissVelocityPxPerSec) ->
                dismissWithAnimation(velocityY)
            drawerProgress.value < 1f -> snapBackToOpen(velocityY)
            else -> currentOnInteractiveDraggingChanged(false)
        }
    }

    val drawerNestedScrollConnection = remember(
        gridState,
        drawerProgress,
        dismissThresholdPx,
        dismissVelocityPxPerSec,
        keyboardDismissDragSlopPx,
    ) {
        var releasedViaPreFling = false
        var keyboardDismissAccumulatedDy = 0f
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (isDismissing) return Offset.Zero
                if (source == NestedScrollSource.UserInput && !hasDismissedKeyboardThisDrag) {
                    if (!isKeyboardVisible()) {
                        hasDismissedKeyboardThisDrag = true
                        keyboardDismissAccumulatedDy = 0f
                    } else {
                        keyboardDismissAccumulatedDy += available.y
                        if (abs(keyboardDismissAccumulatedDy) >= keyboardDismissDragSlopPx) {
                            hasDismissedKeyboardThisDrag = true
                            dismissKeyboardOnScroll()
                        }
                    }
                }
                if (source == NestedScrollSource.UserInput && available.y < 0f && drawerProgress.value < 1f) {
                    releasedViaPreFling = false
                    val consumedY = snapProgressByDelta(available.y)
                    return Offset(x = 0f, y = consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (isDismissing) return Offset.Zero
                if (source == NestedScrollSource.UserInput &&
                    available.y > 0f &&
                    !gridState.canScrollBackward
                ) {
                    releasedViaPreFling = false
                    val consumedY = snapProgressByDelta(available.y)
                    return Offset(x = 0f, y = consumedY)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                hasDismissedKeyboardThisDrag = false
                keyboardDismissAccumulatedDy = 0f
                if (isDismissing) return available
                if (drawerProgress.value < 1f) {
                    releasedViaPreFling = true
                    handleGestureRelease(available.y)
                    return available
                }
                if (!gridState.canScrollBackward && available.y >= dismissVelocityPxPerSec) {
                    releasedViaPreFling = true
                    dismissWithAnimation(available.y)
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                hasDismissedKeyboardThisDrag = false
                keyboardDismissAccumulatedDy = 0f
                if (!isDismissing && !releasedViaPreFling && drawerProgress.value < 1f) {
                    handleGestureRelease(available.y)
                }
                releasedViaPreFling = false
                return Velocity.Zero
            }
        }
    }

    val rowSpacing = when {
        gridSize.rows >= 7 -> 4.dp
        gridSize.columns >= 5 -> 6.dp
        else -> 10.dp
    }
    val horizontalSpacing = if (gridSize.columns >= 5) 2.dp else 4.dp

    val isDarkTheme = LocalIconBevelDarkTheme.current
    val drawerSolidColor = resolveDrawerContainerColor(isDarkTheme = isDarkTheme)
    val clampedBackgroundOpacity = backgroundOpacity.coerceIn(0f, 1f)
    val drawerBackgroundColor = remember(drawerSolidColor, clampedBackgroundOpacity) {
        drawerSolidColor.copy(alpha = clampedBackgroundOpacity)
    }
    val pixelPalette = LocalPixelPalette.current
    val drawerContentColor = pixelPalette.drawerContent
    val drawerSecondaryContentColor = if (pixelPalette.isSystemPaletteActive) {
        pixelPalette.drawerContent.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    var containerBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
    var gridContainerBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
    val isDrawerInteractive by remember(drawerProgress) {
        derivedStateOf { drawerProgress.value > 0.001f }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .onGloballyPositioned { coords ->
                val bounds = coords.boundsInRoot()
                if (containerBoundsInRoot != bounds) {
                    containerBoundsInRoot = bounds
                }
            }
            .then(
                if (isDrawerInteractive && surfaceMode == DrawerSurfaceMode.DRAWER) {
                    Modifier.pointerInput(drawerProgress, keyboardDismissDragSlopPx, surfaceMode) {
                        val velocityTracker = VelocityTracker()
                        var dragAccumulatedForKeyboard = 0f
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (drawerProgress.value <= 0.001f) {
                                return@awaitEachGesture
                            }
                            val downRootPos = containerBoundsInRoot?.let { bounds ->
                                Offset(bounds.left + down.position.x, bounds.top + down.position.y)
                            }
                            val startedInsideOpenGrid = drawerProgress.value >= 0.999f &&
                                downRootPos != null &&
                                gridContainerBoundsInRoot?.contains(downRootPos) == true
                            if (startedInsideOpenGrid) {
                                return@awaitEachGesture
                            }

                            velocityTracker.resetTracking()
                            dragAccumulatedForKeyboard = 0f
                            hasDismissedKeyboardThisDrag = false

                            val dragStartChange = awaitVerticalTouchSlopOrCancellation(down.id) { change, overSlop ->
                                if (isDismissing) return@awaitVerticalTouchSlopOrCancellation
                                if (!hasDismissedKeyboardThisDrag) {
                                    if (!isKeyboardVisible()) {
                                        hasDismissedKeyboardThisDrag = true
                                    } else {
                                        dragAccumulatedForKeyboard += overSlop
                                        if (abs(dragAccumulatedForKeyboard) >= keyboardDismissDragSlopPx) {
                                            hasDismissedKeyboardThisDrag = true
                                            dismissKeyboardOnScroll()
                                        }
                                    }
                                }
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                val consumedY = snapProgressByDelta(overSlop)
                                if (consumedY != 0f) {
                                    change.consume()
                                }
                            }

                            if (dragStartChange != null) {
                                val finished = verticalDrag(dragStartChange.id) { change ->
                                    if (isDismissing) return@verticalDrag
                                    val dragAmount = change.positionChange().y
                                    if (!hasDismissedKeyboardThisDrag) {
                                        if (!isKeyboardVisible()) {
                                            hasDismissedKeyboardThisDrag = true
                                        } else {
                                            dragAccumulatedForKeyboard += dragAmount
                                            if (abs(dragAccumulatedForKeyboard) >= keyboardDismissDragSlopPx) {
                                                hasDismissedKeyboardThisDrag = true
                                                dismissKeyboardOnScroll()
                                            }
                                        }
                                    }
                                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                                    val consumedY = snapProgressByDelta(dragAmount)
                                    if (consumedY != 0f) {
                                        change.consume()
                                    }
                                }
                                dragAccumulatedForKeyboard = 0f
                                hasDismissedKeyboardThisDrag = false
                                if (finished) {
                                    val velocity = velocityTracker.calculateVelocity()
                                    handleGestureRelease(velocity.y)
                                } else {
                                    hasFiredGestureStartHaptic = false
                                    if (drawerProgress.value < 1f) {
                                        snapBackToOpen()
                                    } else {
                                        currentOnInteractiveDraggingChanged(false)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }
            ),
    ) {
        // Root visual drawer sheet: translationY & alpha read strictly inside graphicsLayer
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val progress = drawerProgress.value.coerceIn(0f, 1f)
                    translationY = (1f - progress) * currentContainerHeightPx
                    alpha = if (progress <= 0.001f) 0f else 1f
                }
                .testTag("app_drawer_sheet"),
            color = Color.Transparent,
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            tonalElevation = 0.dp,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(drawerBackgroundColor)
                    .testTag("drawer_wallpaper_scrim"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics {
                            if (!isDrawerInteractive) {
                                hideFromAccessibility()
                            }
                        }
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = if (gridSize.columns >= 5) 12.dp else 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val effectiveSurfaceMode = if (surfaceMode == DrawerSurfaceMode.SEARCH && searchContent != null) {
                        DrawerSurfaceMode.SEARCH
                    } else {
                        DrawerSurfaceMode.DRAWER
                    }
                    val dragHandleAlpha by animateFloatAsState(
                        targetValue = if (effectiveSurfaceMode == DrawerSurfaceMode.DRAWER) 1f else 0f,
                        animationSpec = tween(durationMillis = 180, easing = DrawerEmphasizedDecelerateEasing),
                        label = "drawer_drag_handle_alpha",
                    )

                    // Top drag-down handle
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .padding(top = 14.dp, bottom = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 40.dp, height = 4.dp)
                                .graphicsLayer { alpha = dragHandleAlpha }
                                .clip(CircleShape)
                                .background(drawerContentColor.copy(alpha = 0.28f)),
                        )
                    }

                    AnimatedContent(
                        targetState = effectiveSurfaceMode,
                        transitionSpec = {
                            (fadeIn(
                                animationSpec = tween(
                                    durationMillis = 190,
                                    easing = DrawerEmphasizedDecelerateEasing,
                                ),
                            ) + scaleIn(
                                initialScale = 0.975f,
                                animationSpec = tween(
                                    durationMillis = 220,
                                    easing = DrawerEmphasizedDecelerateEasing,
                                ),
                            )).togetherWith(
                                fadeOut(
                                    animationSpec = tween(
                                        durationMillis = 130,
                                        easing = DrawerEmphasizedDecelerateEasing,
                                    ),
                                ) + scaleOut(
                                    targetScale = 0.985f,
                                    animationSpec = tween(
                                        durationMillis = 150,
                                        easing = DrawerEmphasizedDecelerateEasing,
                                    ),
                                ),
                            )
                        },
                        label = "drawer_surface_mode_morph",
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(max = 600.dp)
                            .fillMaxWidth(),
                    ) { activeMode ->
                        if (activeMode == DrawerSurfaceMode.SEARCH) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                searchContent?.invoke()
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .onGloballyPositioned { coords ->
                                        val bounds = coords.boundsInRoot()
                                        if (gridContainerBoundsInRoot != bounds) {
                                            gridContainerBoundsInRoot = bounds
                                        }
                                    }
                                    .nestedScroll(drawerNestedScrollConnection),
                                contentAlignment = Alignment.Center,
                            ) {
                        val appList = apps.apps
                        when {
                            isLoading && appList.isEmpty() -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.primary,
                                        strokeWidth = 3.dp,
                                    )
                                    Text(
                                        text = stringResource(R.string.loading_apps),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = drawerSecondaryContentColor,
                                    )
                                }
                            }

                            appList.isEmpty() && searchQuery.isNotBlank() -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .padding(horizontal = 24.dp)
                                        .padding(bottom = 84.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(24.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        modifier = Modifier.size(64.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.SearchOff,
                                                contentDescription = null,
                                                tint = drawerSecondaryContentColor,
                                                modifier = Modifier.size(30.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = stringResource(R.string.empty_search_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = drawerContentColor,
                                    )
                                    Text(
                                        text = stringResource(R.string.empty_search_subtitle),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = drawerSecondaryContentColor,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }

                            appList.isEmpty() -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .padding(horizontal = 24.dp)
                                        .padding(bottom = 84.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Apps,
                                        contentDescription = null,
                                        tint = drawerSecondaryContentColor,
                                        modifier = Modifier.size(40.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.no_apps_available),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = drawerSecondaryContentColor,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }

                            else -> {
                                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                    val totalSpacing = horizontalSpacing * (gridSize.columns - 1)
                                    val cellWidth = (maxWidth - totalSpacing) / gridSize.columns
                                    val drawerIconSize = resolveGridIconSize(
                                        gridSize = gridSize,
                                        iconSizeOption = iconSizeOption,
                                        cellWidth = cellWidth,
                                    )
                                    val targetIconSizePx = with(density) {
                                        drawerIconSize.roundToPx().coerceAtLeast(1)
                                    }

                                    val enhancedIcons = LocalEnhancedIconsEnabled.current
                                    val iconBevelEnabled = LocalIconBevelEnabled.current
                                    val themedIconsEnabled = LocalThemedIconsEnabled.current
                                    val dynamicIconsEnabled = LocalDynamicIconsEnabled.current
                                    val bevelStrength = LocalIconBevelStrength.current
                                    val bevelSoftGlow = LocalIconBevelSoftGlowEnabled.current
                                    val darkBevelOpacityPercent = DebugFlags.iconDarkBevelOpacityPercent(
                                        LocalDebugFlags.current.iconDarkBevelOpacity
                                    )
                                    val customShapes = LocalCustomIconShapes.current
                                    val reiCustomShapes = LocalReiCustomIconShapes.current
                                    val globalShape = LocalGlobalIconShape.current
                                    val isReiEnabled = LocalReiEnabled.current && enhancedIcons
                                    val reiSeed = LocalReiSeed.current
                                    val reiBaseShapeProbability = LocalReiBaseShapeProbability.current
                                    val reiBaseShape = LocalReiBaseShape.current
                                    val reiEnabledAccentShapes = LocalReiEnabledAccentShapes.current
                                    val reiCategoryShapesEnabled = LocalReiCategoryShapesEnabled.current
                                    val reiCategoryShapesConfig = LocalReiCategoryShapesConfig.current
                                    val isShapePhysicsEnabled = LocalReiShapePhysicsEnabled.current && isReiEnabled
                                    val shapePhysicsState = rememberDrawerShapePhysicsState(
                                        enabled = isShapePhysicsEnabled,
                                        gridState = gridState,
                                    )
                                    val scrollPhysicsTiltProvider: (() -> Float)? = remember(
                                        isShapePhysicsEnabled,
                                        shapePhysicsState,
                                    ) {
                                        if (isShapePhysicsEnabled) {
                                            { shapePhysicsState.currentTiltDegrees }
                                        } else {
                                            null
                                        }
                                    }
                                    val baseShape = when {
                                        !enhancedIcons -> IconShape.CIRCLE
                                        isReiEnabled -> reiBaseShape
                                        else -> globalShape
                                    }

                                    val monetBgArgb = (if (isDarkTheme) {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    }).toArgb()
                                    val monetFgArgb = (if (isDarkTheme) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    }).toArgb()
                                    val monetAccentArgb = MaterialTheme.colorScheme.primary.toArgb()
                                    val fallbackContainerArgb = MaterialTheme.colorScheme.surfaceContainerHighest.toArgb()

                                    // Pre-warm exact-pixel pre-masked bitmaps off the Main thread on Dispatchers.Default
                                    LaunchedEffect(
                                        apps,
                                        targetIconSizePx,
                                        themedIconsEnabled,
                                        isDarkTheme,
                                        enhancedIcons,
                                        iconBevelEnabled,
                                        bevelStrength,
                                        bevelSoftGlow,
                                        darkBevelOpacityPercent,
                                        monetBgArgb,
                                        monetFgArgb,
                                        monetAccentArgb,
                                        globalShape,
                                        customShapes,
                                        isReiEnabled,
                                        reiSeed,
                                        reiCustomShapes,
                                        reiBaseShapeProbability,
                                        reiBaseShape,
                                        reiEnabledAccentShapes,
                                        reiCategoryShapesEnabled,
                                        reiCategoryShapesConfig,
                                    ) {
                                        OptimizedDrawerIconCache.prewarmAll(
                                            context = context,
                                            apps = appList,
                                            keyForApp = { app ->
                                                val shape = if (!enhancedIcons) {
                                                    IconShape.CIRCLE
                                                } else {
                                                    resolveEffectiveIconShape(
                                                        componentKey = app.componentKey,
                                                        packageName = app.packageName,
                                                        globalIconShape = globalShape,
                                                        customIconShapes = customShapes,
                                                        isReiEnabled = isReiEnabled,
                                                        reiSeed = reiSeed,
                                                        reiCustomShapes = reiCustomShapes,
                                                        reiBaseShapeProbability = reiBaseShapeProbability,
                                                        reiBaseShape = reiBaseShape,
                                                        reiEnabledAccentShapes = reiEnabledAccentShapes,
                                                        appCategory = app.shapeCategory,
                                                        reiCategoryShapesEnabled = reiCategoryShapesEnabled,
                                                        reiCategoryShapesConfig = reiCategoryShapesConfig,
                                                    )
                                                }
                                                OptimizedDrawerIconKey(
                                                    componentKey = app.componentKey,
                                                    sizePx = targetIconSizePx,
                                                    isThemed = themedIconsEnabled,
                                                    isDarkTheme = isDarkTheme,
                                                    shape = shape,
                                                    enhancedIcons = enhancedIcons,
                                                    bevelStrength = bevelStrength,
                                                    bevelSoftGlow = bevelSoftGlow,
                                                    monetBgArgb = monetBgArgb,
                                                    monetFgArgb = monetFgArgb,
                                                    fallbackContainerArgb = fallbackContainerArgb,
                                                    iconBevelEnabled = iconBevelEnabled,
                                                    monetAccentArgb = monetAccentArgb,
                                                    darkBevelOpacityPercent = darkBevelOpacityPercent,
                                                )
                                            },
                                            loadIcon = loadIcon,
                                            getCachedIcon = getCachedIcon,
                                        )
                                    }

                                    val isScrolledDown by remember(gridState) {
                                        derivedStateOf { gridState.canScrollBackward }
                                    }
                                    val topFadeStrengthState = animateFloatAsState(
                                        targetValue = if (isScrolledDown) 1f else 0f,
                                        animationSpec = tween(durationMillis = 160),
                                        label = "optimized_drawer_top_fade",
                                    )
                                    val stableRootCoordinates = remember {
                                        { currentRootCoordinates() }
                                    }
                                    val hasDragWithIcon = onStartAppDragWithIcon != null
                                    val hasContextMenu = onShowAppContextMenu != null
                                    val hasDismissContextMenu = onDismissAppContextMenu != null
                                    val stableDismissContextMenu = remember(hasDismissContextMenu) {
                                        if (hasDismissContextMenu) {
                                            {
                                                currentOnDismissAppContextMenu?.invoke()
                                                Unit
                                            }
                                        } else {
                                            null
                                        }
                                    }
                                    val itemVerticalPadding = if (gridSize.rows >= 7) 5.dp else 8.dp
                                    val placeholderColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f)
                                    val suggestedAppsList = auraSuggestedApps.apps
                                    val shouldShowAuraSuggestions = showAuraSuggestions &&
                                        searchQuery.isBlank() &&
                                        suggestedAppsList.size == AuraSuggestionsManager.SUGGESTIONS_LIMIT

                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(gridSize.columns),
                                        state = gridState,
                                        userScrollEnabled = isDrawerInteractive,
                                        contentPadding = PaddingValues(
                                            top = 14.dp,
                                            bottom = OPT_GRID_BOTTOM_PADDING_DP,
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
                                        verticalArrangement = Arrangement.spacedBy(rowSpacing),
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .nestedScroll(shapePhysicsState.nestedScrollConnection)
                                            .graphicsLayer {
                                                compositingStrategy = CompositingStrategy.Offscreen
                                            }
                                            .drawWithCache {
                                                val h = size.height
                                                val topFadeHeightPx = OPT_TOP_FADE_HEIGHT_DP.toPx()
                                                val bottomFadeStartPx = OPT_BOTTOM_FADE_START_DP.toPx()
                                                val bottomFadeEndPx = OPT_BOTTOM_FADE_END_DP.toPx()

                                                val topH = topFadeHeightPx.coerceAtMost(h * 0.25f)
                                                val bottomZoneHeight = bottomFadeStartPx.coerceAtMost(h * 0.45f)
                                                val bottomStartY = (h - bottomZoneHeight).coerceAtLeast(topH)
                                                val bottomEndY = (h - bottomFadeEndPx).coerceIn(
                                                    bottomStartY + 1f,
                                                    h.coerceAtLeast(bottomStartY + 1f),
                                                )

                                                val topFullFadeBrush = Brush.verticalGradient(
                                                    colors = listOf(Color.Transparent, Color.Black),
                                                    startY = 0f,
                                                    endY = topH.coerceAtLeast(1f),
                                                )
                                                val bottomFadeBrush = Brush.verticalGradient(
                                                    colors = listOf(Color.Black, Color.Transparent),
                                                    startY = bottomStartY,
                                                    endY = bottomEndY,
                                                )

                                                onDrawWithContent {
                                                    drawContent()
                                                    val topFadeStrength = topFadeStrengthState.value.coerceIn(0f, 1f)
                                                    if (topFadeStrength > 0.001f && topH > 1f) {
                                                        val topBrush = if (topFadeStrength >= 0.999f) {
                                                            topFullFadeBrush
                                                        } else {
                                                            Brush.verticalGradient(
                                                                colors = listOf(
                                                                    Color.Black.copy(alpha = 1f - topFadeStrength),
                                                                    Color.Black,
                                                                ),
                                                                startY = 0f,
                                                                endY = topH,
                                                            )
                                                        }
                                                        drawRect(
                                                            brush = topBrush,
                                                            topLeft = Offset.Zero,
                                                            size = Size(size.width, topH),
                                                            blendMode = BlendMode.DstIn,
                                                        )
                                                    }
                                                    if (h > bottomStartY + 1f) {
                                                        drawRect(
                                                            brush = bottomFadeBrush,
                                                            topLeft = Offset(0f, bottomStartY),
                                                            size = Size(size.width, h - bottomStartY),
                                                            blendMode = BlendMode.DstIn,
                                                        )
                                                    }
                                                }
                                            }
                                            .testTag("drawer_apps_grid"),
                                    ) {
                                        if (shouldShowAuraSuggestions) {
                                            item(
                                                key = "aura_suggestions_card",
                                                span = { GridItemSpan(maxLineSpan) },
                                                contentType = "aura_card",
                                            ) {
                                                val blockLabel = stringResource(auraTimeBlock.labelRes())
                                                val auraCardBaseColor = MaterialTheme.colorScheme.surfaceContainerLowest
                                                val auraCardAlpha = remember(clampedBackgroundOpacity) {
                                                    val minAlpha = 0.45f
                                                    val maxAlpha = 0.88f
                                                    (minAlpha + clampedBackgroundOpacity * (maxAlpha - minAlpha))
                                                        .coerceIn(minAlpha, maxAlpha)
                                                }
                                                val auraCardColor = remember(auraCardBaseColor, auraCardAlpha) {
                                                    auraCardBaseColor.copy(alpha = auraCardAlpha)
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(28.dp),
                                                    color = auraCardColor,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(
                                                            start = 2.dp,
                                                            end = 2.dp,
                                                            top = 2.dp,
                                                            bottom = 6.dp,
                                                        )
                                                        .testTag("aura_suggestions_card"),
                                                ) {
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(
                                                                horizontal = 6.dp,
                                                                vertical = 10.dp,
                                                            ),
                                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        Text(
                                                            text = stringResource(
                                                                R.string.aura_drawer_header_format,
                                                                blockLabel,
                                                            ),
                                                            style = MaterialTheme.typography.labelMedium.copy(
                                                                fontFamily = GoogleSansFlexFontFamily,
                                                                fontWeight = FontWeight.Medium,
                                                                letterSpacing = 0.2.sp,
                                                            ),
                                                            color = drawerSecondaryContentColor,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(horizontal = 10.dp)
                                                                .testTag("aura_suggestions_header"),
                                                        )
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .testTag("aura_suggestions_row"),
                                                            horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
                                                            verticalAlignment = Alignment.Top,
                                                        ) {
                                                    suggestedAppsList.forEach { app ->
                                                        key("aura_suggestion_${app.componentKey}") {
                                                            val manualOverride = customShapes[app.componentKey]
                                                                ?: customShapes[app.packageName]
                                                            val reiOverride = reiCustomShapes[app.componentKey]
                                                                ?: reiCustomShapes[app.packageName]
                                                            val activeOverride = if (isReiEnabled) reiOverride else manualOverride
                                                            val activeDynamicType = resolveActiveDynamicIconType(
                                                                app = app,
                                                                dynamicIconsEnabled = dynamicIconsEnabled,
                                                                hasManualOverride = activeOverride != null,
                                                            )
                                                            val effectiveShape = remember(
                                                                app.componentKey,
                                                                app.packageName,
                                                                app.shapeCategory,
                                                                enhancedIcons,
                                                                globalShape,
                                                                manualOverride,
                                                                isReiEnabled,
                                                                reiSeed,
                                                                reiOverride,
                                                                reiBaseShapeProbability,
                                                                reiBaseShape,
                                                                reiEnabledAccentShapes,
                                                                reiCategoryShapesEnabled,
                                                                reiCategoryShapesConfig,
                                                            ) {
                                                                if (!enhancedIcons) {
                                                                    IconShape.CIRCLE
                                                                } else {
                                                                    resolveEffectiveIconShape(
                                                                        componentKey = app.componentKey,
                                                                        packageName = app.packageName,
                                                                        globalIconShape = globalShape,
                                                                        customIconShapes = customShapes,
                                                                        isReiEnabled = isReiEnabled,
                                                                        reiSeed = reiSeed,
                                                                        reiCustomShapes = reiCustomShapes,
                                                                        reiBaseShapeProbability = reiBaseShapeProbability,
                                                                        reiBaseShape = reiBaseShape,
                                                                        reiEnabledAccentShapes = reiEnabledAccentShapes,
                                                                        appCategory = app.shapeCategory,
                                                                        reiCategoryShapesEnabled = reiCategoryShapesEnabled,
                                                                        reiCategoryShapesConfig = reiCategoryShapesConfig,
                                                                    )
                                                                }
                                                            }
                                                            val iconKey = remember(
                                                                app.componentKey,
                                                                targetIconSizePx,
                                                                themedIconsEnabled,
                                                                isDarkTheme,
                                                                effectiveShape,
                                                                enhancedIcons,
                                                                iconBevelEnabled,
                                                                bevelStrength,
                                                                bevelSoftGlow,
                                                                darkBevelOpacityPercent,
                                                                monetBgArgb,
                                                                monetFgArgb,
                                                                monetAccentArgb,
                                                                fallbackContainerArgb,
                                                            ) {
                                                                OptimizedDrawerIconKey(
                                                                    componentKey = app.componentKey,
                                                                    sizePx = targetIconSizePx,
                                                                    isThemed = themedIconsEnabled,
                                                                    isDarkTheme = isDarkTheme,
                                                                    shape = effectiveShape,
                                                                    enhancedIcons = enhancedIcons,
                                                                    bevelStrength = bevelStrength,
                                                                    bevelSoftGlow = bevelSoftGlow,
                                                                    monetBgArgb = monetBgArgb,
                                                                    monetFgArgb = monetFgArgb,
                                                                    fallbackContainerArgb = fallbackContainerArgb,
                                                                    iconBevelEnabled = iconBevelEnabled,
                                                                    monetAccentArgb = monetAccentArgb,
                                                                    darkBevelOpacityPercent = darkBevelOpacityPercent,
                                                                )
                                                            }
                                                            val onItemClick = remember(app) {
                                                                {
                                                                    if (drawerProgress.value > 0.001f) {
                                                                        currentOnAppClick(app)
                                                                    }
                                                                }
                                                            }
                                                            val onItemLongClick = remember(app) {
                                                                {
                                                                    if (drawerProgress.value > 0.001f) {
                                                                        currentOnAppLongClick(app)
                                                                    }
                                                                }
                                                            }
                                                            val onItemDragStart = remember(app) {
                                                                { rootPos: Offset -> currentOnStartAppDrag(app, rootPos) }
                                                            }
                                                            val onItemDragStartWithIcon = remember(app, hasDragWithIcon) {
                                                                if (hasDragWithIcon) {
                                                                    { rootPos: Offset, iconTopLeft: Offset? ->
                                                                        currentOnStartAppDragWithIcon?.invoke(app, rootPos, iconTopLeft)
                                                                        Unit
                                                                    }
                                                                } else {
                                                                    null
                                                                }
                                                            }
                                                            val onItemShowContextMenu = remember(app, hasContextMenu) {
                                                                if (hasContextMenu) {
                                                                    { anchorBounds: Rect ->
                                                                        currentOnShowAppContextMenu?.invoke(app, anchorBounds)
                                                                        Unit
                                                                    }
                                                                } else {
                                                                    null
                                                                }
                                                            }
                                                            Box(
                                                                modifier = Modifier.weight(1f),
                                                                contentAlignment = Alignment.Center,
                                                            ) {
                                                                OptimizedDrawerAppItem(
                                                                    app = app,
                                                                    iconKey = iconKey,
                                                                    effectiveShape = effectiveShape,
                                                                    baseShape = baseShape,
                                                                    iconSize = drawerIconSize,
                                                                    showLabel = showAppLabels,
                                                                    labelColor = drawerContentColor,
                                                                    placeholderColor = placeholderColor,
                                                                    verticalPadding = itemVerticalPadding,
                                                                    loadIcon = loadIcon,
                                                                    getCachedIcon = getCachedIcon,
                                                                    rootCoordinates = stableRootCoordinates,
                                                                    onClick = onItemClick,
                                                                    onLongClick = onItemLongClick,
                                                                    onDragStart = onItemDragStart,
                                                                    onDragStartWithIconPos = onItemDragStartWithIcon,
                                                                    onShowContextMenu = onItemShowContextMenu,
                                                                    onDismissContextMenu = stableDismissContextMenu,
                                                                    scrollPhysicsTiltProvider = scrollPhysicsTiltProvider,
                                                                    activeDynamicType = activeDynamicType,
                                                                    iconTestTag = if (isDrawerInteractive) {
                                                                        "aura_suggestion_icon_${app.packageName}"
                                                                    } else {
                                                                        "drawer_prewarm_aura_icon_${app.packageName}"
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

                                        items(
                                            items = appList,
                                            key = { "${it.packageName}/${it.activityName}" },
                                            contentType = { "app_item" },
                                        ) { app ->
                                            val manualOverride = customShapes[app.componentKey]
                                                ?: customShapes[app.packageName]
                                            val reiOverride = reiCustomShapes[app.componentKey]
                                                ?: reiCustomShapes[app.packageName]
                                            val activeOverride = if (isReiEnabled) reiOverride else manualOverride
                                            val activeDynamicType = resolveActiveDynamicIconType(
                                                app = app,
                                                dynamicIconsEnabled = dynamicIconsEnabled,
                                                hasManualOverride = activeOverride != null,
                                            )
                                            val effectiveShape = remember(
                                                app.componentKey,
                                                app.packageName,
                                                app.shapeCategory,
                                                enhancedIcons,
                                                globalShape,
                                                manualOverride,
                                                isReiEnabled,
                                                reiSeed,
                                                reiOverride,
                                                reiBaseShapeProbability,
                                                reiBaseShape,
                                                reiEnabledAccentShapes,
                                                reiCategoryShapesEnabled,
                                                reiCategoryShapesConfig,
                                            ) {
                                                if (!enhancedIcons) {
                                                    IconShape.CIRCLE
                                                } else {
                                                    resolveEffectiveIconShape(
                                                        componentKey = app.componentKey,
                                                        packageName = app.packageName,
                                                        globalIconShape = globalShape,
                                                        customIconShapes = customShapes,
                                                        isReiEnabled = isReiEnabled,
                                                        reiSeed = reiSeed,
                                                        reiCustomShapes = reiCustomShapes,
                                                        reiBaseShapeProbability = reiBaseShapeProbability,
                                                        reiBaseShape = reiBaseShape,
                                                        reiEnabledAccentShapes = reiEnabledAccentShapes,
                                                        appCategory = app.shapeCategory,
                                                        reiCategoryShapesEnabled = reiCategoryShapesEnabled,
                                                        reiCategoryShapesConfig = reiCategoryShapesConfig,
                                                    )
                                                }
                                            }
                                            val iconKey = remember(
                                                app.componentKey,
                                                targetIconSizePx,
                                                themedIconsEnabled,
                                                isDarkTheme,
                                                effectiveShape,
                                                enhancedIcons,
                                                iconBevelEnabled,
                                                bevelStrength,
                                                bevelSoftGlow,
                                                darkBevelOpacityPercent,
                                                monetBgArgb,
                                                monetFgArgb,
                                                monetAccentArgb,
                                                fallbackContainerArgb,
                                            ) {
                                                OptimizedDrawerIconKey(
                                                    componentKey = app.componentKey,
                                                    sizePx = targetIconSizePx,
                                                    isThemed = themedIconsEnabled,
                                                    isDarkTheme = isDarkTheme,
                                                    shape = effectiveShape,
                                                    enhancedIcons = enhancedIcons,
                                                    bevelStrength = bevelStrength,
                                                    bevelSoftGlow = bevelSoftGlow,
                                                    monetBgArgb = monetBgArgb,
                                                    monetFgArgb = monetFgArgb,
                                                    fallbackContainerArgb = fallbackContainerArgb,
                                                    iconBevelEnabled = iconBevelEnabled,
                                                    monetAccentArgb = monetAccentArgb,
                                                    darkBevelOpacityPercent = darkBevelOpacityPercent,
                                                )
                                            }

                                            val onItemClick = remember(app) {
                                                {
                                                    if (drawerProgress.value > 0.001f) {
                                                        currentOnAppClick(app)
                                                    }
                                                }
                                            }
                                            val onItemLongClick = remember(app) {
                                                {
                                                    if (drawerProgress.value > 0.001f) {
                                                        currentOnAppLongClick(app)
                                                    }
                                                }
                                            }
                                            val onItemDragStart = remember(app) {
                                                { rootPos: Offset -> currentOnStartAppDrag(app, rootPos) }
                                            }
                                            val onItemDragStartWithIcon = remember(app, hasDragWithIcon) {
                                                if (hasDragWithIcon) {
                                                    { rootPos: Offset, iconTopLeft: Offset? ->
                                                        currentOnStartAppDragWithIcon?.invoke(app, rootPos, iconTopLeft)
                                                        Unit
                                                    }
                                                } else {
                                                    null
                                                }
                                            }
                                            val onItemShowContextMenu = remember(app, hasContextMenu) {
                                                if (hasContextMenu) {
                                                    { anchorBounds: Rect ->
                                                        currentOnShowAppContextMenu?.invoke(app, anchorBounds)
                                                        Unit
                                                    }
                                                } else {
                                                    null
                                                }
                                            }

                                            OptimizedDrawerAppItem(
                                                app = app,
                                                iconKey = iconKey,
                                                effectiveShape = effectiveShape,
                                                baseShape = baseShape,
                                                iconSize = drawerIconSize,
                                                showLabel = showAppLabels,
                                                labelColor = drawerContentColor,
                                                placeholderColor = placeholderColor,
                                                verticalPadding = itemVerticalPadding,
                                                loadIcon = loadIcon,
                                                getCachedIcon = getCachedIcon,
                                                rootCoordinates = stableRootCoordinates,
                                                onClick = onItemClick,
                                                onLongClick = onItemLongClick,
                                                onDragStart = onItemDragStart,
                                                onDragStartWithIconPos = onItemDragStartWithIcon,
                                                onShowContextMenu = onItemShowContextMenu,
                                                onDismissContextMenu = stableDismissContextMenu,
                                                scrollPhysicsTiltProvider = scrollPhysicsTiltProvider,
                                                activeDynamicType = activeDynamicType,
                                                iconTestTag = if (isDrawerInteractive) {
                                                    "grid_icon_${app.packageName}"
                                                } else {
                                                    "drawer_prewarm_icon_${app.packageName}"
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
                }

                // Consume taps around the bottom fade / split search bar zone so taps near the pill
                // never fall through to faded icons underneath.
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .zIndex(1f)
                        .clickable(
                            enabled = isDrawerInteractive,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        )
                        .navigationBarsPadding()
                        .imePadding()
                        .height(OPT_BOTTOM_FADE_START_DP)
                        .testTag("drawer_bottom_touch_shield"),
                )
            }
        }
    }
}

@Composable
private fun OptimizedDrawerAppItem(
    app: AppInfo,
    iconKey: OptimizedDrawerIconKey,
    effectiveShape: IconShape,
    baseShape: IconShape,
    iconSize: Dp,
    showLabel: Boolean,
    labelColor: Color,
    placeholderColor: Color,
    verticalPadding: Dp,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    rootCoordinates: () -> LayoutCoordinates?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDragStart: (Offset) -> Unit,
    onDragStartWithIconPos: ((Offset, Offset?) -> Unit)?,
    onShowContextMenu: ((Rect) -> Unit)?,
    onDismissContextMenu: (() -> Unit)?,
    scrollPhysicsTiltProvider: (() -> Float)? = null,
    activeDynamicType: DynamicIconType = DynamicIconType.NONE,
    iconTestTag: String,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()

    val itemCoordsHolder = remember { OptimizedCoordsHolder() }
    val iconCoordsHolder = remember { OptimizedCoordsHolder() }

    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragStartWithIconPos by rememberUpdatedState(onDragStartWithIconPos)
    val currentRootCoordinates by rememberUpdatedState(rootCoordinates)
    val currentOnShowContextMenu by rememberUpdatedState(onShowContextMenu)
    val currentOnDismissContextMenu by rememberUpdatedState(onDismissContextMenu)

    var iconEntry by remember(iconKey, activeDynamicType) {
        mutableStateOf(
            if (activeDynamicType != DynamicIconType.NONE) {
                null
            } else {
                OptimizedDrawerIconCache.getCached(iconKey)
            }
        )
    }
    if (activeDynamicType == DynamicIconType.NONE && iconEntry == null) {
        LaunchedEffect(iconKey) {
            iconEntry = OptimizedDrawerIconCache.loadOrRasterize(
                context = context,
                app = app,
                key = iconKey,
                loadIcon = loadIcon,
                getCachedIcon = getCachedIcon,
            )
        }
    }

    // Touch-only REI Morph + rotationZ state: stays at 0f during scroll (zero Morph/polygon work)
    var isTouched by remember { mutableStateOf(false) }
    val touchMorphProgress = remember { Animatable(0f) }

    LaunchedEffect(isTouched) {
        if (isTouched) {
            touchMorphProgress.animateTo(1f, animationSpec = OptTouchMorphSpringSpec)
        } else if (touchMorphProgress.value > 0f) {
            touchMorphProgress.animateTo(0f, animationSpec = OptTouchMorphSpringSpec)
        }
    }

    val isMorphRenderingActive by remember(effectiveShape, baseShape) {
        derivedStateOf { isTouched || touchMorphProgress.value > 0.001f }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val gestureModifier = Modifier
        .indication(interactionSource, ripple())
        .semantics {
            role = Role.Button
            onClick(label = app.label) {
                RepixelHaptics.performAppLaunch(view, haptic)
                currentOnClick()
                true
            }
        }
        .pointerInput(app.componentKey) {
            val touchSlop = viewConfiguration.touchSlop
            val longPressTimeoutMs = maxOf(
                viewConfiguration.longPressTimeoutMillis,
                OPT_LONG_PRESS_MENU_TIMEOUT_MS,
            )
            val dragStartThresholdPx = minOf(
                touchSlop,
                OPT_CONTEXT_MENU_TO_DRAG_THRESHOLD_DP.toPx(),
            ).coerceAtLeast(6.dp.toPx())

            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (down.isConsumed) {
                    return@awaitEachGesture
                }
                val downPosition = down.position
                val downRootPosition = itemCoordsHolder.coords?.relativeOffsetTo(
                    currentRootCoordinates(),
                    downPosition,
                )
                val press = PressInteraction.Press(downPosition)
                var pressEmitted = false
                isTouched = true

                var liftedWithinTimeout = false
                var movedOrCancelledEarly = false
                var lastLocalPosition = downPosition

                val tapDelayMs = minOf(100L, longPressTimeoutMs)
                var earlyOutcome: Boolean? = null
                for (phase in 0 until 2) {
                    if (phase == 1 && !pressEmitted) {
                        interactionSource.tryEmit(press)
                        pressEmitted = true
                    }
                    val windowMs = if (phase == 0) tapDelayMs else longPressTimeoutMs - tapDelayMs
                    if (windowMs <= 0L) continue
                    earlyOutcome = withTimeoutOrNull(windowMs) {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                            if (change == null || change.isConsumed || event.changes.count { it.pressed } > 1) {
                                movedOrCancelledEarly = true
                                return@withTimeoutOrNull true
                            }
                            if (!change.pressed) {
                                liftedWithinTimeout = true
                                return@withTimeoutOrNull true
                            }
                            lastLocalPosition = change.position
                            if ((change.position - downPosition).getDistance() >= touchSlop) {
                                movedOrCancelledEarly = true
                                return@withTimeoutOrNull true
                            }
                            val currentRootPos = itemCoordsHolder.coords?.relativeOffsetTo(
                                currentRootCoordinates(),
                                change.position,
                            )
                            val rootDistance = if (downRootPosition != null && currentRootPos != null) {
                                (currentRootPos - downRootPosition).getDistance()
                            } else {
                                0f
                            }
                            if (rootDistance >= touchSlop) {
                                movedOrCancelledEarly = true
                                return@withTimeoutOrNull true
                            }
                        }
                        @Suppress("UNREACHABLE_CODE")
                        true
                    }
                    if (earlyOutcome == true) break
                }

                if (earlyOutcome == true) {
                    isTouched = false
                    if (liftedWithinTimeout && !movedOrCancelledEarly) {
                        if (!pressEmitted) {
                            interactionSource.tryEmit(press)
                        }
                        interactionSource.tryEmit(PressInteraction.Release(press))
                        RepixelHaptics.performAppLaunch(view, haptic)
                        currentOnClick()
                    } else {
                        if (pressEmitted) {
                            interactionSource.tryEmit(PressInteraction.Cancel(press))
                        }
                        coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                            touchMorphProgress.snapTo(0f)
                        }
                    }
                    return@awaitEachGesture
                }

                val settledRootPos = itemCoordsHolder.coords?.relativeOffsetTo(
                    currentRootCoordinates(),
                    lastLocalPosition,
                )
                if (downRootPosition != null &&
                    settledRootPos != null &&
                    (settledRootPos - downRootPosition).getDistance() >= touchSlop
                ) {
                    isTouched = false
                    if (pressEmitted) {
                        interactionSource.tryEmit(PressInteraction.Cancel(press))
                    }
                    coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                        touchMorphProgress.snapTo(0f)
                    }
                    return@awaitEachGesture
                }

                if (pressEmitted) {
                    interactionSource.tryEmit(PressInteraction.Cancel(press))
                }
                RepixelHaptics.performLongPress(view, haptic)
                if (currentOnShowContextMenu == null) {
                    isTouched = false
                    currentOnLongClick()
                    return@awaitEachGesture
                }

                val anchorBounds = itemCoordsHolder.coords?.relativeBoundsTo(currentRootCoordinates())
                    ?: Rect.Zero
                currentOnShowContextMenu?.invoke(anchorBounds)

                val postMenuAnchorLocal = lastLocalPosition
                val postMenuAnchorRoot = settledRootPos

                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id }
                        ?: event.changes.firstOrNull()
                    if (change == null || !change.pressed) {
                        change?.consume()
                        isTouched = false
                        break
                    }
                    change.consume()

                    val localMoved = (change.position - postMenuAnchorLocal).getDistance()
                    val currentRootPos = itemCoordsHolder.coords?.relativeOffsetTo(
                        currentRootCoordinates(),
                        change.position,
                    )
                    val rootMoved = if (postMenuAnchorRoot != null && currentRootPos != null) {
                        (currentRootPos - postMenuAnchorRoot).getDistance()
                    } else {
                        0f
                    }

                    if (maxOf(localMoved, rootMoved) > dragStartThresholdPx) {
                        isTouched = false
                        currentOnDismissContextMenu?.invoke()
                        val rootOffset = currentRootPos ?: change.position
                        val iconTopLeft = iconCoordsHolder.coords?.relativeOffsetTo(
                            currentRootCoordinates(),
                            Offset.Zero,
                        )
                        currentOnDragStartWithIconPos?.invoke(rootOffset, iconTopLeft)
                            ?: currentOnDragStart(rootOffset)
                        break
                    }
                }
            }
        }

    Column(
        modifier = Modifier
            .onPlaced { itemCoordsHolder.coords = it }
            .then(gestureModifier)
            .padding(vertical = verticalPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        OptimizedDrawerIconGraphic(
            appLabel = app.label,
            entry = iconEntry,
            effectiveShape = effectiveShape,
            baseShape = baseShape,
            iconSize = iconSize,
            placeholderColor = placeholderColor,
            isMorphRenderingActive = isMorphRenderingActive,
            touchMorphProgress = touchMorphProgress,
            scrollPhysicsTiltProvider = scrollPhysicsTiltProvider,
            activeDynamicType = activeDynamicType,
            themedIconsEnabled = iconKey.isThemed,
            isDarkTheme = iconKey.isDarkTheme,
            enhancedIcons = iconKey.enhancedIcons,
            iconBevelEnabled = iconKey.iconBevelEnabled,
            bevelStrength = iconKey.bevelStrength,
            bevelSoftGlowEnabled = iconKey.bevelSoftGlow,
            darkBevelOpacity = iconKey.darkBevelOpacityPercent / 100f,
            monetAccentColor = Color(iconKey.monetAccentArgb),
            modifier = Modifier
                .onPlaced { iconCoordsHolder.coords = it }
                .testTag(iconTestTag),
        )
        if (showLabel) {
            Spacer(modifier = Modifier.height(IconLabelTokens.ICON_TO_LABEL_SPACING))
            Text(
                text = app.label,
                style = OptimizedDrawerLabelStyle,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun OptimizedDrawerIconGraphic(
    appLabel: String,
    entry: OptimizedDrawerIconEntry?,
    effectiveShape: IconShape,
    baseShape: IconShape,
    iconSize: Dp,
    placeholderColor: Color,
    isMorphRenderingActive: Boolean,
    touchMorphProgress: Animatable<Float, AnimationVector1D>,
    scrollPhysicsTiltProvider: (() -> Float)? = null,
    activeDynamicType: DynamicIconType = DynamicIconType.NONE,
    themedIconsEnabled: Boolean = false,
    isDarkTheme: Boolean = false,
    enhancedIcons: Boolean = true,
    iconBevelEnabled: Boolean = false,
    bevelStrength: IconBevelStrength = IconBevelStrength.LOW,
    bevelSoftGlowEnabled: Boolean = false,
    darkBevelOpacity: Float = DebugFlags.DEFAULT_ICON_DARK_BEVEL_OPACITY,
    monetAccentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    if (activeDynamicType != DynamicIconType.NONE) {
        val activeMorph = remember(effectiveShape, baseShape, enhancedIcons) {
            if (enhancedIcons && effectiveShape != baseShape) {
                getCachedIconMorph(startShape = effectiveShape, endShape = baseShape)
            } else {
                null
            }
        }
        val morphPath = remember(effectiveShape, baseShape) { Path() }
        val morphMatrix = remember(effectiveShape, baseShape) { Matrix() }
        val restingShape = if (enhancedIcons) effectiveShape.toComposeShape() else IconShape.CIRCLE.toComposeShape()

        Box(
            modifier = modifier
                .size(iconSize)
                .graphicsLayer {
                    val p = if (isMorphRenderingActive) touchMorphProgress.value.coerceIn(0f, 1f) else 0f
                    val baseScale = if (activeMorph != null && p > 0.001f) {
                        floatLerp(
                            start = effectiveShape.visualScale,
                            stop = baseShape.visualScale,
                            fraction = p,
                        )
                    } else if (enhancedIcons) {
                        effectiveShape.visualScale
                    } else {
                        1f
                    }
                    val pressScale = baseScale * floatLerp(1f, 0.93f, p)
                    val physicsTilt = scrollPhysicsTiltProvider?.invoke() ?: 0f
                    val physicsNorm = if (abs(physicsTilt) > 0.005f) {
                        (abs(physicsTilt) / DrawerShapePhysicsDefaults.MAX_TILT_DEGREES).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    scaleX = pressScale * (1f - physicsNorm * DrawerShapePhysicsDefaults.MAX_SQUASH_X)
                    scaleY = pressScale * (1f + physicsNorm * DrawerShapePhysicsDefaults.MAX_STRETCH_Y)
                    rotationZ = (if (activeMorph != null) p * 10f else 0f) + physicsTilt
                    shape = if (activeMorph != null && p > 0.001f) {
                        MorphPolygonShape(
                            morph = activeMorph,
                            percentage = p,
                            reusablePath = morphPath,
                            reusableMatrix = morphMatrix,
                        )
                    } else {
                        restingShape
                    }
                    clip = true
                }
                .iconBevelOverlay(
                    enabled = iconBevelEnabled && !isMorphRenderingActive,
                    shape = restingShape,
                    isDarkTheme = isDarkTheme,
                    strength = bevelStrength,
                    softGlowEnabled = bevelSoftGlowEnabled,
                    baseColor = monetAccentColor,
                    monetAccentColor = monetAccentColor,
                    isThemed = themedIconsEnabled,
                    darkBevelOpacity = darkBevelOpacity,
                ),
            contentAlignment = Alignment.Center,
        ) {
            DynamicIconLayerContent(
                appLabel = appLabel,
                dynamicType = activeDynamicType,
                iconSize = iconSize,
                themedIconsEnabled = themedIconsEnabled,
                isDarkTheme = isDarkTheme,
                showSeconds = false,
                modifier = Modifier.fillMaxSize(),
            )
        }
        return
    }

    val contentDescriptionText = stringResource(R.string.cd_app_icon, appLabel)

    if (entry == null) {
        val opticalScale = if (enhancedIcons) effectiveShape.visualScale else 1f
        val placeholderShape = if (enhancedIcons) effectiveShape.toComposeShape() else IconShape.CIRCLE.toComposeShape()
        Box(
            modifier = modifier
                .size(iconSize)
                .graphicsLayer {
                    val physicsTilt = scrollPhysicsTiltProvider?.invoke() ?: 0f
                    val physicsNorm = if (abs(physicsTilt) > 0.005f) {
                        (abs(physicsTilt) / DrawerShapePhysicsDefaults.MAX_TILT_DEGREES).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    scaleX = opticalScale * (1f - physicsNorm * DrawerShapePhysicsDefaults.MAX_SQUASH_X)
                    scaleY = opticalScale * (1f + physicsNorm * DrawerShapePhysicsDefaults.MAX_STRETCH_Y)
                    rotationZ = physicsTilt
                    clip = false
                }
                .clip(placeholderShape)
                .background(placeholderColor),
        )
        return
    }

    if (!isMorphRenderingActive || effectiveShape == baseShape || !enhancedIcons) {
        // Resting / scrolling path, raw unenhanced mode, or icon already in baseShape
        val opticalScale = if (enhancedIcons) effectiveShape.visualScale else 1f
        val restingModifier = if (isMorphRenderingActive || opticalScale != 1f || scrollPhysicsTiltProvider != null) {
            modifier
                .size(iconSize)
                .graphicsLayer {
                    val p = if (isMorphRenderingActive) touchMorphProgress.value.coerceIn(0f, 1f) else 0f
                    val pressScale = opticalScale * floatLerp(1f, 0.93f, p)
                    val physicsTilt = scrollPhysicsTiltProvider?.invoke() ?: 0f
                    val physicsNorm = if (abs(physicsTilt) > 0.005f) {
                        (abs(physicsTilt) / DrawerShapePhysicsDefaults.MAX_TILT_DEGREES).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    scaleX = pressScale * (1f - physicsNorm * DrawerShapePhysicsDefaults.MAX_SQUASH_X)
                    scaleY = pressScale * (1f + physicsNorm * DrawerShapePhysicsDefaults.MAX_STRETCH_Y)
                    rotationZ = physicsTilt
                    clip = false
                }
        } else {
            modifier.size(iconSize)
        }
        Image(
            bitmap = entry.preMasked,
            contentDescription = contentDescriptionText,
            contentScale = ContentScale.Fit,
            modifier = restingModifier,
        )
    } else {
        // Touch / interaction path for non-base shapes: morph smoothly toward baseShape + rotationZ
        val activeMorph = remember(effectiveShape, baseShape) {
            getCachedIconMorph(startShape = effectiveShape, endShape = baseShape)
        }
        val morphPath = remember(effectiveShape, baseShape) { Path() }
        val morphMatrix = remember(effectiveShape, baseShape) { Matrix() }

        Image(
            bitmap = entry.unclipped,
            contentDescription = contentDescriptionText,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(iconSize)
                .graphicsLayer {
                    val p = touchMorphProgress.value.coerceIn(0f, 1f)
                    val baseScale = floatLerp(
                        start = effectiveShape.visualScale,
                        stop = baseShape.visualScale,
                        fraction = p,
                    )
                    val pressScale = baseScale * floatLerp(1f, 0.93f, p)
                    val physicsTilt = scrollPhysicsTiltProvider?.invoke() ?: 0f
                    val physicsNorm = if (abs(physicsTilt) > 0.005f) {
                        (abs(physicsTilt) / DrawerShapePhysicsDefaults.MAX_TILT_DEGREES).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    scaleX = pressScale * (1f - physicsNorm * DrawerShapePhysicsDefaults.MAX_SQUASH_X)
                    scaleY = pressScale * (1f + physicsNorm * DrawerShapePhysicsDefaults.MAX_STRETCH_Y)
                    rotationZ = p * 10f + physicsTilt
                    shape = if (activeMorph != null && p > 0.001f) {
                        MorphPolygonShape(
                            morph = activeMorph,
                            percentage = p,
                            reusablePath = morphPath,
                            reusableMatrix = morphMatrix,
                        )
                    } else {
                        effectiveShape.toComposeShape()
                    }
                    clip = true
                },
        )
    }
}
