package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Shortcut
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RemoveCircle
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.model.AppInfo
import com.example.model.HomeContextMenuState
import com.example.model.HomeItemPlacement
import com.example.ui.util.RepixelHaptics
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val NEW_MENU_MIN_WIDTH = 180.dp
private val NEW_MENU_MAX_WIDTH = 236.dp
private val NEW_UTILITY_CIRCLE_SIZE = 48.dp
private val NEW_UTILITY_CIRCLES_GAP = 6.dp
private val NEW_ACTION_CAPSULE_HEIGHT = 52.dp
private val NEW_BLOCK_CORNER_RADIUS = 24.dp
private val NEW_ROW_CORNER_RADIUS = 18.dp
private val NEW_BLOCK_VERTICAL_GAP = 5.dp
private val NEW_CARET_WIDTH = 18.dp
private val NEW_CARET_HEIGHT = 9.dp
private val NEW_DRAG_DISMISS_THRESHOLD = 40.dp
private val NEW_DRAG_OUTSIDE_MARGIN = 24.dp
private val NEW_DRAG_FADE_DISTANCE = 110.dp
private val NEW_DRAG_SLIDE_OUT_EXTRA = 24.dp
private const val NEW_MAX_DISPLAYED_SHORTCUTS = 4

enum class ContextMenuExpandedSection {
    ACTIONS,
    SHORTCUTS,
}

@Composable
fun NewContextualMenu(
    menuState: HomeContextMenuState,
    onAppInfo: (AppInfo) -> Unit,
    onEditShape: (AppInfo) -> Unit = {},
    onRemoveFromHome: (HomeItemPlacement) -> Unit = {},
    onAddToHome: (AppInfo) -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onUninstall: (AppInfo) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    showRemoveFromHome: Boolean = menuState.isFromHome,
    bottomSafeClearancePx: Float? = null,
    shortcutsOverride: List<AppShortcutItem>? = null,
    onLaunchShortcut: ((AppShortcutItem) -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") shortcutsExpanded: Boolean = false,
    onShortcutsExpandedChanged: (Boolean) -> Unit = {},
    highLuminosity: Boolean = true,
    experimentalWidgetsEnabled: Boolean = false,
    hasAppWidgetsOverride: Boolean? = null,
    queryAppHasWidgets: (suspend (String) -> Boolean)? = null,
    onOpenAppWidgets: (AppInfo, HomeItemPlacement?) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val canShowRemoveFromHome = menuState.placement != null && showRemoveFromHome
    val canShowAddToHome = !menuState.isFromHome && !menuState.isFromDock

    var loadedShortcuts by remember(menuState.app.packageName, shortcutsOverride) {
        mutableStateOf((shortcutsOverride ?: emptyList()).take(NEW_MAX_DISPLAYED_SHORTCUTS))
    }
    LaunchedEffect(menuState.app.packageName, shortcutsOverride) {
        loadedShortcuts = (
            shortcutsOverride ?: loadAppShortcuts(
                context = context,
                packageName = menuState.app.packageName,
                maxShortcuts = NEW_MAX_DISPLAYED_SHORTCUTS,
            )
            ).take(NEW_MAX_DISPLAYED_SHORTCUTS)
    }

    var canShowAppWidgets by remember(
        menuState.app.packageName,
        experimentalWidgetsEnabled,
        hasAppWidgetsOverride,
    ) {
        mutableStateOf(
            if (experimentalWidgetsEnabled) {
                hasAppWidgetsOverride ?: false
            } else {
                false
            }
        )
    }
    LaunchedEffect(
        menuState.app.packageName,
        experimentalWidgetsEnabled,
        hasAppWidgetsOverride,
    ) {
        canShowAppWidgets = when {
            !experimentalWidgetsEnabled -> false
            hasAppWidgetsOverride != null -> hasAppWidgetsOverride
            else -> queryAppHasWidgets?.invoke(menuState.app.packageName) ?: false
        }
    }

    val showAppWidgetsAction = experimentalWidgetsEnabled && canShowAppWidgets
    val hasActionsCard = canShowRemoveFromHome || canShowAddToHome || showAppWidgetsAction
    val hasShortcutsCard = loadedShortcuts.isNotEmpty()
    val hasAnyCard = hasActionsCard || hasShortcutsCard
    val hasBothSections = hasActionsCard && hasShortcutsCard

    var expandedSection by remember(menuState) {
        mutableStateOf(ContextMenuExpandedSection.ACTIONS)
    }
    var isDismissing by remember(menuState) { mutableStateOf(false) }

    val scaleAnim = remember(menuState) { Animatable(0.86f) }
    val alphaAnim = remember(menuState) { Animatable(0f) }
    val dragOffsetY = remember(menuState) { Animatable(0f) }

    LaunchedEffect(menuState) {
        launch {
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.76f,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        }
        launch {
            alphaAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 150),
            )
        }
    }

    val slideOutExtraPx = with(density) { NEW_DRAG_SLIDE_OUT_EXTRA.toPx() }
    val dragDismissThresholdPx = with(density) { NEW_DRAG_DISMISS_THRESHOLD.toPx() }
    val dragOutsideMarginPx = with(density) { NEW_DRAG_OUTSIDE_MARGIN.toPx() }
    val dragFadeDistancePx = with(density) { NEW_DRAG_FADE_DISTANCE.toPx() }

    fun requestAnimatedDismiss(
        slideAwayDirection: Float = 0f,
    ) {
        if (isDismissing) return
        isDismissing = true
        scope.launch {
            if (slideAwayDirection != 0f) {
                launch {
                    dragOffsetY.animateTo(
                        targetValue = dragOffsetY.value + slideAwayDirection * slideOutExtraPx,
                        animationSpec = tween(durationMillis = 110),
                    )
                }
            }
            launch {
                scaleAnim.animateTo(
                    targetValue = 0.90f,
                    animationSpec = tween(durationMillis = 110),
                )
            }
            alphaAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 100),
            )
            onDismiss()
        }
    }

    BackHandler(enabled = true) {
        requestAnimatedDismiss()
    }

    val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()
    val navBarBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .zIndex(15f)
            .pointerInput(menuState) {
                detectTapGestures(onTap = { requestAnimatedDismiss() })
            }
            .testTag("home_icon_context_menu_backdrop"),
    ) {
        val containerWidthPx = with(density) { maxWidth.toPx() }
        val containerHeightPx = with(density) { maxHeight.toPx() }
        val edgeMarginPx = with(density) { 12.dp.toPx() }
        val availableWidthDp = (maxWidth - 24.dp).coerceAtLeast(120.dp)
        val maxMenuWidthDp = minOf(NEW_MENU_MAX_WIDTH, availableWidthDp)
        val minMenuWidthDp = minOf(NEW_MENU_MIN_WIDTH, maxMenuWidthDp)
        val initialEstimatedWidthPx = with(density) { minMenuWidthDp.toPx() }
        val anchorGapPx = with(density) { 6.dp.toPx() }
        val topSafeY = maxOf(
            statusBarTopPx + with(density) { 12.dp.toPx() },
            with(density) { 24.dp.toPx() },
        )
        val defaultBottomReservePx = navBarBottomPx + with(density) { 96.dp.toPx() }
        val bottomSafeY = if (bottomSafeClearancePx != null && bottomSafeClearancePx > 0f) {
            (containerHeightPx - bottomSafeClearancePx).coerceAtLeast(topSafeY + 120f)
        } else {
            (containerHeightPx - defaultBottomReservePx).coerceAtLeast(topSafeY + 120f)
        }

        val initialEstimatedHeightPx = with(density) {
            val actionsCount = (if (canShowRemoveFromHome || canShowAddToHome) 1 else 0) +
                (if (showAppWidgetsAction) 1 else 0)
            val actionsHeight = when {
                !hasActionsCard -> 0.dp
                hasBothSections -> 56.dp + (48.dp * actionsCount) + 8.dp
                else -> 12.dp + (48.dp * actionsCount.coerceAtLeast(1))
            }
            val shortcutsHeight = when {
                !hasShortcutsCard -> 0.dp
                hasActionsCard -> 60.dp + NEW_BLOCK_VERTICAL_GAP
                else -> 44.dp + (50.dp * loadedShortcuts.size) + 14.dp
            }
            val utilityRowExtra = if (hasAnyCard) {
                NEW_UTILITY_CIRCLE_SIZE + NEW_BLOCK_VERTICAL_GAP
            } else {
                NEW_UTILITY_CIRCLE_SIZE
            }
            val caretExtra = if (hasAnyCard) NEW_CARET_HEIGHT else 0.dp
            (actionsHeight + shortcutsHeight + utilityRowExtra + caretExtra).toPx()
        }

        var measuredMenuSize by remember(menuState) { mutableStateOf(IntSize.Zero) }
        val activeMenuWidthPx = if (measuredMenuSize.width > 0) {
            measuredMenuSize.width.toFloat()
        } else {
            initialEstimatedWidthPx
        }
        val activeMenuHeightPx = if (measuredMenuSize.height > 0) {
            measuredMenuSize.height.toFloat()
        } else {
            initialEstimatedHeightPx
        }

        // Lock vertical orientation (above vs below icon) per menu session so toggling
        // between Actions and Shortcuts never flips the menu across the icon.
        val placeAbove = remember(menuState, containerHeightPx, topSafeY, bottomSafeY) {
            val spaceAbove = menuState.anchorBounds.top - anchorGapPx - topSafeY
            val spaceBelow = bottomSafeY - (menuState.anchorBounds.bottom + anchorGapPx)
            spaceAbove >= initialEstimatedHeightPx || spaceAbove >= spaceBelow
        }

        // Keep the circular utility row aligned to the opposite horizontal side of the caret/icon.
        val isIconOnLeft = menuState.anchorBounds.center.x <= containerWidthPx / 2f

        val desiredTargetX = menuState.anchorBounds.center.x - activeMenuWidthPx / 2f
        val targetX = desiredTargetX.coerceIn(
            edgeMarginPx,
            (containerWidthPx - activeMenuWidthPx - edgeMarginPx).coerceAtLeast(edgeMarginPx),
        )

        val rawY = if (placeAbove) {
            menuState.anchorBounds.top - anchorGapPx - activeMenuHeightPx
        } else {
            menuState.anchorBounds.bottom + anchorGapPx
        }
        val targetY = rawY.coerceIn(
            topSafeY,
            (bottomSafeY - activeMenuHeightPx).coerceAtLeast(topSafeY),
        )

        val caretLocalX = computeCaretLocalX(
            anchorCenterXPx = menuState.anchorBounds.center.x,
            menuLeftXPx = targetX,
            mainCapsuleLeftLocalPx = 0f,
            mainCapsuleWidthPx = activeMenuWidthPx,
            cornerRadiusPx = with(density) { NEW_BLOCK_CORNER_RADIUS.toPx() },
            caretWidthPx = with(density) { NEW_CARET_WIDTH.toPx() },
            cornerOverlapTolerancePx = with(density) { 2.dp.toPx() },
        )

        val pivotX = (
            (if (hasAnyCard) caretLocalX else (menuState.anchorBounds.center.x - targetX)) /
                activeMenuWidthPx.coerceAtLeast(1f)
            ).coerceIn(0.12f, 0.88f)
        val pivotY = if (placeAbove) 1f else 0f

        val blockContainerColor = resolveContextMenuContainerColor(
            colorScheme = MaterialTheme.colorScheme,
            highLuminosity = highLuminosity,
        )
        val placement = menuState.placement

        val switchExpandedSection: (ContextMenuExpandedSection) -> Unit = { target ->
            RepixelHaptics.performSubtleTick(view, haptic)
            expandedSection = target
            onShortcutsExpandedChanged(target == ContextMenuExpandedSection.SHORTCUTS)
        }

        val isActionsExpanded = !hasBothSections || expandedSection == ContextMenuExpandedSection.ACTIONS
        val isShortcutsExpanded = !hasActionsCard || expandedSection == ContextMenuExpandedSection.SHORTCUTS

        @Composable
        fun UtilityCircleButtonsRow() {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("context_menu_utility_circles"),
                horizontalArrangement = Arrangement.spacedBy(
                    space = NEW_UTILITY_CIRCLES_GAP,
                    alignment = if (isIconOnLeft) Alignment.End else Alignment.Start,
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IndependentUtilityCircleButton(
                    icon = Icons.Rounded.Category,
                    contentDescription = stringResource(R.string.context_menu_icon_shape),
                    containerColor = blockContainerColor,
                    testTag = "context_menu_icon_shape",
                    onClick = {
                        RepixelHaptics.performSubtleTick(view, haptic)
                        onDismiss()
                        onEditShape(menuState.app)
                    },
                )
                IndependentUtilityCircleButton(
                    icon = Icons.Rounded.Info,
                    contentDescription = stringResource(R.string.context_menu_app_info),
                    containerColor = blockContainerColor,
                    testTag = "context_menu_app_info",
                    onClick = {
                        RepixelHaptics.performSubtleTick(view, haptic)
                        onDismiss()
                        onAppInfo(menuState.app)
                    },
                )
            }
        }

        @Composable
        fun ActionsCardBlock() {
            if (!hasActionsCard) return
            ActionsAccordionCard(
                expanded = isActionsExpanded,
                collapsible = hasBothSections,
                containerColor = blockContainerColor,
                onToggleExpand = {
                    val next = if (expandedSection == ContextMenuExpandedSection.ACTIONS) {
                        ContextMenuExpandedSection.SHORTCUTS
                    } else {
                        ContextMenuExpandedSection.ACTIONS
                    }
                    switchExpandedSection(next)
                },
                removePlacement = placement.takeIf { canShowRemoveFromHome },
                canShowAddToHome = canShowAddToHome,
                showAppWidgetsAction = showAppWidgetsAction,
                onRemoveFromHome = { targetPlacement ->
                    RepixelHaptics.performSubtleTick(view, haptic)
                    onDismiss()
                    onRemoveFromHome(targetPlacement)
                },
                onAddToHome = {
                    RepixelHaptics.performSubtleTick(view, haptic)
                    onDismiss()
                    onAddToHome(menuState.app)
                },
                onOpenAppWidgets = {
                    RepixelHaptics.performSubtleTick(view, haptic)
                    onDismiss()
                    onOpenAppWidgets(menuState.app, menuState.placement)
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        @Composable
        fun ShortcutsCardBlock() {
            if (!hasShortcutsCard) return
            NewShortcutsAccordionCard(
                shortcuts = loadedShortcuts,
                expanded = isShortcutsExpanded,
                collapsible = hasBothSections,
                containerColor = blockContainerColor,
                onToggleExpand = {
                    val next = if (expandedSection == ContextMenuExpandedSection.SHORTCUTS) {
                        ContextMenuExpandedSection.ACTIONS
                    } else {
                        ContextMenuExpandedSection.SHORTCUTS
                    }
                    switchExpandedSection(next)
                },
                onShortcutClick = { shortcut ->
                    RepixelHaptics.performSubtleTick(view, haptic)
                    onDismiss()
                    if (onLaunchShortcut != null) {
                        onLaunchShortcut(shortcut)
                    } else {
                        launchAppShortcut(context, shortcut)
                    }
                },
            )
        }

        Column(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = targetX.roundToInt(),
                        y = targetY.roundToInt(),
                    )
                }
                .widthIn(min = minMenuWidthDp, max = maxMenuWidthDp)
                .width(IntrinsicSize.Max)
                .onSizeChanged { measuredMenuSize = it }
                .graphicsLayer {
                    clip = false
                    val currentDragY = dragOffsetY.value
                    val dragFade = (1f - (abs(currentDragY) / dragFadeDistancePx) * 0.45f)
                        .coerceIn(0.55f, 1f)
                    transformOrigin = TransformOrigin(pivotX, pivotY)
                    translationY = currentDragY
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                    alpha = (alphaAnim.value * dragFade).coerceIn(0f, 1f)
                }
                .pointerInput(menuState, placeAbove) {
                    var totalDrag = Offset.Zero
                    var draggedOutsideBounds = false
                    detectDragGestures(
                        onDragStart = {
                            totalDrag = Offset.Zero
                            draggedOutsideBounds = false
                        },
                        onDragCancel = {
                            totalDrag = Offset.Zero
                            draggedOutsideBounds = false
                            if (!isDismissing) {
                                scope.launch {
                                    dragOffsetY.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = 0.72f,
                                            stiffness = Spring.StiffnessMedium,
                                        ),
                                    )
                                }
                            }
                        },
                        onDragEnd = {
                            val awayDistance = if (placeAbove) -totalDrag.y else totalDrag.y
                            val awayDirection = if (placeAbove) -1f else 1f
                            val shouldDismiss = awayDistance >= dragDismissThresholdPx ||
                                (draggedOutsideBounds && totalDrag.getDistance() >= dragDismissThresholdPx)
                            if (shouldDismiss) {
                                RepixelHaptics.performSubtleTick(view, haptic)
                                requestAnimatedDismiss(
                                    slideAwayDirection = if (awayDistance >= dragDismissThresholdPx) {
                                        awayDirection
                                    } else {
                                        0f
                                    },
                                )
                            } else if (!isDismissing) {
                                scope.launch {
                                    dragOffsetY.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = 0.72f,
                                            stiffness = Spring.StiffnessMedium,
                                        ),
                                    )
                                }
                            }
                            totalDrag = Offset.Zero
                            draggedOutsideBounds = false
                        },
                        onDrag = { change, dragAmount ->
                            if (isDismissing) return@detectDragGestures
                            change.consume()
                            totalDrag += dragAmount
                            val pos = change.position
                            if (pos.x < -dragOutsideMarginPx ||
                                pos.x > size.width + dragOutsideMarginPx ||
                                pos.y < -dragOutsideMarginPx ||
                                pos.y > size.height + dragOutsideMarginPx
                            ) {
                                draggedOutsideBounds = true
                            }
                            val awayDelta = if (placeAbove) -totalDrag.y else totalDrag.y
                            val visualOffsetY = if (awayDelta >= 0f) {
                                if (placeAbove) -awayDelta else awayDelta
                            } else {
                                (totalDrag.y * 0.30f).coerceIn(-24f, 24f)
                            }
                            scope.launch {
                                dragOffsetY.snapTo(visualOffsetY)
                            }
                        },
                    )
                }
                .pointerInput(Unit) {
                    // Consume stray taps on gaps inside the menu so the backdrop does not dismiss.
                    detectTapGestures { }
                }
                .testTag("home_icon_context_menu"),
        ) {
            if (!placeAbove && hasAnyCard) {
                NewContextualMenuCaretPointer(
                    pointingUp = true,
                    caretCenterXPx = caretLocalX,
                    color = blockContainerColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(NEW_CARET_HEIGHT)
                        .offset(y = 1.5.dp)
                        .zIndex(2f)
                        .testTag("context_menu_caret"),
                )
            }

            if (placeAbove) {
                UtilityCircleButtonsRow()
                if (hasShortcutsCard) {
                    Spacer(modifier = Modifier.height(NEW_BLOCK_VERTICAL_GAP))
                    ShortcutsCardBlock()
                }
                if (hasActionsCard) {
                    Spacer(modifier = Modifier.height(NEW_BLOCK_VERTICAL_GAP))
                    ActionsCardBlock()
                }
            } else {
                if (hasActionsCard) {
                    ActionsCardBlock()
                    Spacer(modifier = Modifier.height(NEW_BLOCK_VERTICAL_GAP))
                }
                if (hasShortcutsCard) {
                    ShortcutsCardBlock()
                    Spacer(modifier = Modifier.height(NEW_BLOCK_VERTICAL_GAP))
                }
                UtilityCircleButtonsRow()
            }

            if (placeAbove && hasAnyCard) {
                NewContextualMenuCaretPointer(
                    pointingUp = false,
                    caretCenterXPx = caretLocalX,
                    color = blockContainerColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(NEW_CARET_HEIGHT)
                        .offset(y = (-1.5).dp)
                        .zIndex(2f)
                        .testTag("context_menu_caret"),
                )
            }
        }
    }
}

@Composable
private fun IndependentUtilityCircleButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier
            .size(NEW_UTILITY_CIRCLE_SIZE)
            .clip(CircleShape)
            .clickable(
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                this.contentDescription = contentDescription
                this.role = Role.Button
            }
            .testTag(testTag),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(21.dp),
            )
        }
    }
}

@Composable
private fun ActionsAccordionCard(
    expanded: Boolean,
    collapsible: Boolean,
    containerColor: Color,
    onToggleExpand: () -> Unit,
    removePlacement: HomeItemPlacement?,
    canShowAddToHome: Boolean,
    showAppWidgetsAction: Boolean,
    onRemoveFromHome: (HomeItemPlacement) -> Unit,
    onAddToHome: () -> Unit,
    onOpenAppWidgets: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val toggleA11yLabel = if (expanded) {
        stringResource(R.string.cd_context_menu_collapse_actions)
    } else {
        stringResource(R.string.cd_context_menu_expand_actions)
    }

    Surface(
        shape = RoundedCornerShape(NEW_BLOCK_CORNER_RADIUS),
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .heightIn(min = NEW_ACTION_CAPSULE_HEIGHT)
            .testTag("context_menu_main_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 5.dp, vertical = if (collapsible) 6.dp else 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (collapsible) {
                AccordionHeaderRow(
                    title = stringResource(R.string.context_menu_actions),
                    expanded = expanded,
                    toggleA11yLabel = toggleA11yLabel,
                    rowTestTag = "context_menu_actions_toggle",
                    badgeTestTag = "context_menu_actions_toggle_badge",
                    onClick = onToggleExpand,
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = spring(
                        dampingRatio = 0.88f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    expandFrom = Alignment.Top,
                ) + fadeIn(animationSpec = tween(durationMillis = 180)),
                exit = shrinkVertically(
                    animationSpec = spring(
                        dampingRatio = 0.90f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    shrinkTowards = Alignment.Top,
                ) + fadeOut(animationSpec = tween(durationMillis = 120)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (collapsible) 2.dp else 0.dp)
                        .testTag("context_menu_actions_list"),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (removePlacement != null) {
                        NewContextualActionRow(
                            icon = Icons.Rounded.RemoveCircle,
                            label = stringResource(R.string.context_menu_remove_home),
                            testTag = "context_menu_remove_home",
                            onClick = { onRemoveFromHome(removePlacement) },
                        )
                    } else if (canShowAddToHome) {
                        NewContextualActionRow(
                            icon = Icons.Rounded.AddToHomeScreen,
                            label = stringResource(R.string.context_menu_add_home),
                            testTag = "context_menu_add_home",
                            onClick = onAddToHome,
                        )
                    }

                    if (showAppWidgetsAction) {
                        NewContextualActionRow(
                            icon = Icons.Rounded.Widgets,
                            label = stringResource(R.string.context_menu_widgets),
                            testTag = "context_menu_widgets",
                            onClick = onOpenAppWidgets,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NewShortcutsAccordionCard(
    shortcuts: List<AppShortcutItem>,
    expanded: Boolean,
    collapsible: Boolean,
    containerColor: Color,
    onToggleExpand: () -> Unit,
    onShortcutClick: (AppShortcutItem) -> Unit,
) {
    val toggleA11yLabel = if (expanded) {
        stringResource(R.string.cd_context_menu_collapse_shortcuts)
    } else {
        stringResource(R.string.cd_context_menu_expand_shortcuts)
    }

    Surface(
        shape = RoundedCornerShape(NEW_BLOCK_CORNER_RADIUS),
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("context_menu_shortcuts_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 5.dp, vertical = 6.dp),
        ) {
            if (collapsible) {
                AccordionHeaderRow(
                    title = stringResource(R.string.context_menu_shortcuts),
                    expanded = expanded,
                    toggleA11yLabel = toggleA11yLabel,
                    rowTestTag = "context_menu_shortcuts_toggle",
                    badgeTestTag = "context_menu_shortcuts_toggle_badge",
                    onClick = onToggleExpand,
                )
            } else {
                Text(
                    text = stringResource(R.string.context_menu_shortcuts),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 4.dp)
                        .testTag("context_menu_shortcuts_header"),
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = spring(
                        dampingRatio = 0.88f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    expandFrom = Alignment.Top,
                ) + fadeIn(animationSpec = tween(durationMillis = 180)),
                exit = shrinkVertically(
                    animationSpec = spring(
                        dampingRatio = 0.90f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    shrinkTowards = Alignment.Top,
                ) + fadeOut(animationSpec = tween(durationMillis = 120)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (collapsible) 4.dp else 2.dp)
                        .testTag("context_menu_shortcuts_list"),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    shortcuts.forEach { shortcut ->
                        NewContextualShortcutRow(
                            shortcut = shortcut,
                            onClick = { onShortcutClick(shortcut) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccordionHeaderRow(
    title: String,
    expanded: Boolean,
    toggleA11yLabel: String,
    rowTestTag: String,
    badgeTestTag: String,
    onClick: () -> Unit,
) {
    val toggleButtonColor by animateColorAsState(
        targetValue = if (expanded) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = tween(durationMillis = 180),
        label = "accordion_toggle_bg",
    )
    val toggleIconTint by animateColorAsState(
        targetValue = if (expanded) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(durationMillis = 180),
        label = "accordion_toggle_tint",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(NEW_ROW_CORNER_RADIUS))
            .clickable(
                role = Role.Button,
                onClickLabel = toggleA11yLabel,
                onClick = onClick,
            )
            .heightIn(min = 48.dp)
            .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
            .testTag(rowTestTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
        )

        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(toggleButtonColor)
                .testTag(badgeTestTag),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = expanded,
                transitionSpec = {
                    (fadeIn(tween(150)) + scaleIn(initialScale = 0.8f, animationSpec = tween(150)))
                        .togetherWith(
                            fadeOut(tween(100)) + scaleOut(targetScale = 0.8f, animationSpec = tween(100)),
                        )
                },
                label = "accordion_toggle_icon",
            ) { isExpanded ->
                Icon(
                    imageVector = if (isExpanded) {
                        Icons.Rounded.UnfoldLess
                    } else {
                        Icons.Rounded.UnfoldMore
                    },
                    contentDescription = toggleA11yLabel,
                    tint = toggleIconTint,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun NewContextualActionRow(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
) {
    val tint = MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(NEW_ROW_CORNER_RADIUS))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NewContextualShortcutRow(
    shortcut: AppShortcutItem,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(NEW_ROW_CORNER_RADIUS))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("context_menu_shortcut_${shortcut.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerLow),
            contentAlignment = Alignment.Center,
        ) {
            if (shortcut.icon != null) {
                Image(
                    bitmap = shortcut.icon,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Shortcut,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Text(
            text = shortcut.label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NewContextualMenuCaretPointer(
    pointingUp: Boolean,
    caretCenterXPx: Float,
    color: Color,
    modifier: Modifier = Modifier,
    caretWidth: Dp = NEW_CARET_WIDTH,
) {
    Canvas(modifier = modifier) {
        val halfWidth = caretWidth.toPx() / 2f
        val tipRadius = 2.5.dp.toPx()
        val baseOverlap = 1.5.dp.toPx()
        val cx = caretCenterXPx.coerceIn(halfWidth, (size.width - halfWidth).coerceAtLeast(halfWidth))
        val fillPath = Path().apply {
            if (pointingUp) {
                moveTo(cx - halfWidth, size.height + baseOverlap)
                lineTo(cx - halfWidth, size.height)
                lineTo(cx - tipRadius, tipRadius)
                quadraticTo(cx, 0f, cx + tipRadius, tipRadius)
                lineTo(cx + halfWidth, size.height)
                lineTo(cx + halfWidth, size.height + baseOverlap)
                close()
            } else {
                moveTo(cx - halfWidth, -baseOverlap)
                lineTo(cx - halfWidth, 0f)
                lineTo(cx - tipRadius, size.height - tipRadius)
                quadraticTo(cx, size.height, cx + tipRadius, size.height - tipRadius)
                lineTo(cx + halfWidth, 0f)
                lineTo(cx + halfWidth, -baseOverlap)
                close()
            }
        }
        drawPath(path = fillPath, color = color)
    }
}
