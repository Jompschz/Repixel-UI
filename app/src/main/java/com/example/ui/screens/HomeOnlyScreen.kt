package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.example.R
import com.example.model.AppIconSizeOption
import com.example.model.AppInfo
import com.example.model.CellItem
import com.example.model.DragSource
import com.example.model.DragState
import com.example.model.DropTarget
import com.example.model.HomeDropImpactEvent
import com.example.model.HomeGridLayoutMetrics
import com.example.model.HomeGridSize
import com.example.model.HomeNavigationState
import com.example.model.ProcessedAppIcon
import com.example.model.ResolvedHomeItem
import com.example.model.WidgetDragState
import com.example.ui.components.AppGridItem
import com.example.ui.components.WidgetGridHostCell
import com.example.ui.components.WidgetGridTargetFootprint
import com.example.widgets.RepixelWidgetHost
import com.example.ui.components.DOCK_INNER_HORIZONTAL_PADDING
import com.example.ui.components.DOCK_PILL_UNIFORM_PADDING
import com.example.ui.components.DockBar
import com.example.ui.components.EDGE_DROP_ZONE_WIDTH
import com.example.ui.components.EdgeDropZonesOverlay
import com.example.ui.components.ExpressivePageIndicator
import com.example.ui.components.HomeGridDragPhysics
import com.example.ui.components.IconLabelTokens
import com.example.ui.components.LAUNCHER_BAR_MAX_WIDTH
import com.example.ui.components.SEARCH_BAR_DOCK_VERTICAL_GAP
import com.example.ui.components.SEARCH_BAR_RESERVED_HEIGHT
import com.example.ui.components.homeGridItemMotion
import com.example.ui.components.relativeBoundsTo
import com.example.ui.components.relativeOffsetTo
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.example.ui.components.overviewMutedChrome
import com.example.ui.components.resolveConcentricDockPadding
import com.example.ui.components.resolveDockIconSize
import com.example.ui.components.resolveDockIconSpacing
import com.example.ui.util.AppDebugLog
import com.example.ui.components.resolveGridColumnSpacingForDock
import com.example.ui.components.resolveGridIconSize
import com.example.ui.components.resolveLauncherOuterHorizontalPadding
import com.example.ui.util.RepixelHaptics

@Composable
fun HomeOnlyScreen(
    homeOnlyItems: List<ResolvedHomeItem>,
    dockSlots: List<AppInfo?>,
    gridSize: HomeGridSize,
    iconSizeOption: AppIconSizeOption,
    showHomeAppLabels: Boolean,
    showDockBackground: Boolean,
    dragState: DragState,
    activeDropTarget: DropTarget,
    isLoading: Boolean,
    pagerResetTrigger: Int,
    activeDraggingItemId: String? = null,
    dropImpactEvent: HomeDropImpactEvent? = null,
    homeNavigationState: HomeNavigationState = HomeNavigationState.Home,
    overviewProgress: Float = 0f,
    isOverviewActive: Boolean = false,
    defaultHomePage: Int = 0,
    explicitEmptyPages: Set<Int> = emptySet(),
    requestedPageJump: Pair<Int, Int>? = null,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    rootCoordinates: () -> LayoutCoordinates?,
    onRegisterHomeGrid: (Rect, Int) -> Unit,
    onRegisterDockBounds: (Rect) -> Unit,
    onRegisterDockSlotBounds: (Int, Rect) -> Unit,
    onStartHomeItemDrag: (ResolvedHomeItem, Offset) -> Unit,
    onStartDockSlotDrag: (Int, AppInfo, Offset) -> Unit,
    onShowHomeContextMenu: (ResolvedHomeItem, Rect) -> Unit,
    onDismissHomeContextMenu: () -> Unit,
    onAppClick: (AppInfo) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onShowDockContextMenu: ((Int, AppInfo, Rect) -> Unit)? = null,
    onEnterEditGrid: () -> Unit = {},
    onExitEditGrid: () -> Unit = {},
    onOpenPageOverview: () -> Unit = {},
    onRegisterResolvedGridIconSize: (Dp) -> Unit = {},
    onStartHomeItemDragWithIcon: ((ResolvedHomeItem, Offset, Offset?) -> Unit)? = null,
    onRegisterDraggedIconPosition: (page: Int, column: Int, row: Int, iconTopLeft: Offset) -> Unit = { _, _, _, _ -> },
    onOpenSettings: () -> Unit,
    widgets: List<CellItem.Widget> = emptyList(),
    widgetHost: RepixelWidgetHost? = null,
    onShowWidgetContextMenu: (CellItem.Widget, Rect) -> Unit = { _, _ -> },
    onRebindWidget: (CellItem.Widget) -> Unit = {},
    isWidgetDragging: Boolean = false,
    isWidgetInteractionActive: Boolean = false,
    widgetDragFingerPosition: Offset = Offset.Zero,
    widgetDragFingerPositionProvider: (() -> Offset)? = null,
    activeDraggingWidgetId: String? = null,
    landingWidgetId: String? = null,
    widgetDragState: WidgetDragState = WidgetDragState(),
    onRegisterHomeGridMetrics: (HomeGridLayoutMetrics) -> Unit = {},
    onStartWidgetDrag: (CellItem.Widget, Offset, Offset) -> Unit = { _, _, _ -> },
    onMoveWidgetDrag: (Offset) -> Unit = {},
    onEndWidgetDrag: (Offset) -> Unit = {},
    onCancelWidgetDrag: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    var screenCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var localHomeGridBounds by remember { mutableStateOf<Rect?>(null) }
    var localDockBounds by remember { mutableStateOf<Rect?>(null) }
    var currentPage by remember { mutableIntStateOf(0) }
    var hasCreatedNewPageThisDrag by remember { mutableStateOf(false) }

    val anyDragActive = dragState.isDragging || isWidgetDragging
    LaunchedEffect(anyDragActive) {
        if (!anyDragActive) {
            hasCreatedNewPageThisDrag = false
        }
    }

    val screenOuterHorizontalPadding = resolveLauncherOuterHorizontalPadding(gridSize)
    val dockInnerHorizontalPadding = DOCK_INNER_HORIZONTAL_PADDING
    val showRemoveZone = dragState.isDragging && dragState.source == DragSource.HOME
    val itemsByCellLookup = remember(homeOnlyItems) {
        homeOnlyItems.associateBy {
            Triple(it.placement.page, it.placement.column, it.placement.row)
        }
    }
    val widgetCellsLookup = remember(widgets, gridSize) {
        if (widgets.isEmpty()) {
            emptySet()
        } else {
            com.example.data.LauncherLayoutEngine.cellItemWidgetsOccupiedCells(widgets, gridSize)
        }
    }

    fun isPointOnInteractiveApp(localOffset: Offset): Boolean {
        val rootPos = screenCoords?.relativeOffsetTo(rootCoordinates(), localOffset) ?: localOffset
        if (localDockBounds?.contains(rootPos) == true) return true
        val gridRect = localHomeGridBounds
        if (gridRect != null && gridRect.width > 0f && gridRect.height > 0f && gridRect.contains(rootPos)) {
            val relX = ((rootPos.x - gridRect.left) / gridRect.width).coerceIn(0f, 0.9999f)
            val relY = ((rootPos.y - gridRect.top) / gridRect.height).coerceIn(0f, 0.9999f)
            val col = (relX * gridSize.columns).toInt().coerceIn(0, gridSize.columns - 1)
            val row = (relY * gridSize.rows).toInt().coerceIn(0, gridSize.rows - 1)
            val cellKey = Triple(currentPage, col, row)
            if (itemsByCellLookup.containsKey(cellKey) || cellKey in widgetCellsLookup) return true
        }
        return false
    }

    val currentDragState by rememberUpdatedState(dragState)
    val currentIsWidgetDragging by rememberUpdatedState(isWidgetDragging)
    val currentIsWidgetInteractionActive by rememberUpdatedState(isWidgetInteractionActive)
    val currentHomeNavState by rememberUpdatedState(homeNavigationState)
    val currentOnDismissHomeContextMenu by rememberUpdatedState(onDismissHomeContextMenu)
    val currentOnEnterEditGrid by rememberUpdatedState(onEnterEditGrid)
    val currentOnExitEditGrid by rememberUpdatedState(onExitEditGrid)
    val currentOnOpenPageOverview by rememberUpdatedState(onOpenPageOverview)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .onGloballyPositioned { screenCoords = it }
            .pointerInput(gridSize, itemsByCellLookup, widgetCellsLookup) {
                detectTapGestures(
                    onTap = { localOffset ->
                        if (currentHomeNavState == HomeNavigationState.EditGrid &&
                            !currentDragState.isDragging &&
                            !currentIsWidgetDragging &&
                            !currentIsWidgetInteractionActive &&
                            !isPointOnInteractiveApp(localOffset)
                        ) {
                            currentOnExitEditGrid()
                        }
                    },
                    onLongPress = { localOffset ->
                        if (!currentDragState.isDragging &&
                            !currentIsWidgetDragging &&
                            !currentIsWidgetInteractionActive &&
                            !isPointOnInteractiveApp(localOffset)
                        ) {
                            currentOnDismissHomeContextMenu()
                            RepixelHaptics.performLongPress(view, haptic)
                            if (currentHomeNavState == HomeNavigationState.Home) {
                                currentOnOpenPageOverview()
                            } else if (currentHomeNavState == HomeNavigationState.EditGrid) {
                                currentOnExitEditGrid()
                            }
                        }
                    },
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(vertical = 14.dp)
            .testTag("home_only_mode_screen"),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                val columns = gridSize.columns
                val rows = gridSize.rows

                // Reference dock size for bottom chrome height reservation
                val defaultColumnSpacing = if (columns >= 5) 2.dp else 4.dp
                val barContainerWidth = (maxWidth - screenOuterHorizontalPadding * 2)
                    .coerceAtMost(LAUNCHER_BAR_MAX_WIDTH)
                    .coerceAtLeast(180.dp)
                val gridContentWidth = (barContainerWidth - dockInnerHorizontalPadding * 2).coerceAtLeast(180.dp)
                val referenceCellWidth = (gridContentWidth - defaultColumnSpacing * (columns - 1)) / columns
                val referenceDockIconSize = resolveDockIconSize(
                    gridSize = gridSize,
                    iconSizeOption = iconSizeOption,
                    referenceCellWidth = referenceCellWidth,
                )

                val computedBasePageCount = remember(homeOnlyItems, widgets, explicitEmptyPages) {
                    val maxOccupied = homeOnlyItems.maxOfOrNull { it.placement.page }
                    val maxWidgetPage = widgets.maxOfOrNull { it.page }
                    val maxExplicit = explicitEmptyPages.maxOfOrNull { it } ?: -1
                    if (maxOccupied == null && maxWidgetPage == null && maxExplicit < 0) {
                        0
                    } else {
                        maxOf((maxOccupied ?: 0) + 1, (maxWidgetPage ?: 0) + 1, maxExplicit + 1)
                    }
                }
                var minPageCountDuringDrag by remember { mutableIntStateOf(computedBasePageCount) }
                LaunchedEffect(anyDragActive, computedBasePageCount) {
                    if (!anyDragActive) {
                        minPageCountDuringDrag = computedBasePageCount
                    } else if (computedBasePageCount > minPageCountDuringDrag) {
                        minPageCountDuringDrag = computedBasePageCount
                    }
                }
                val basePageCount = if (anyDragActive) {
                    maxOf(computedBasePageCount, minPageCountDuringDrag)
                } else {
                    computedBasePageCount
                }
                val pageCount = if (basePageCount == 0) {
                    0
                } else {
                    basePageCount + if (anyDragActive && hasCreatedNewPageThisDrag) 1 else 0
                }
                val isEditGrid = homeNavigationState == HomeNavigationState.EditGrid
                val bottomGap = if (gridSize == HomeGridSize.GRID_4X7) 6.dp else 8.dp
                val reservedBottomUiDp = SEARCH_BAR_RESERVED_HEIGHT +
                    (referenceDockIconSize + DOCK_PILL_UNIFORM_PADDING * 2).coerceAtLeast(68.dp) +
                    bottomGap
                val indicatorSpace = 32.dp
                val gridVerticalPadding = if (showHomeAppLabels) 4.dp else 8.dp
                val availableGridHeight = (maxHeight - reservedBottomUiDp - indicatorSpace - gridVerticalPadding * 2)
                    .coerceAtLeast(180.dp)
                val rowSlotHeight = availableGridHeight / rows

                val adaptedVerticalPadding = when {
                    !showHomeAppLabels -> if (rowSlotHeight < 82.dp) 2.dp else 4.dp
                    gridSize.rows >= 7 -> 0.dp
                    rowSlotHeight < 92.dp -> 1.dp
                    else -> 2.dp
                }
                val homeLabelStyle = IconLabelTokens.resolveHomeLabelStyle(gridSize)
                val adaptedLabelSpacing = IconLabelTokens.ICON_TO_LABEL_SPACING
                val labelLineHeightDp = with(LocalDensity.current) { homeLabelStyle.lineHeight.toDp() }
                val reservedVerticalSpace = IconLabelTokens.resolveHomeReservedVerticalSpace(
                    labelLineHeightDp = labelLineHeightDp,
                    showHomeAppLabels = showHomeAppLabels,
                    verticalPadding = adaptedVerticalPadding,
                    labelSpacing = adaptedLabelSpacing,
                )
                // Single unified icon size for BOTH Home grid and Dock so they never differ in size
                val adaptedIconSize = resolveGridIconSize(
                    gridSize = gridSize,
                    iconSizeOption = iconSizeOption,
                    cellWidth = referenceCellWidth,
                    maxCellHeight = rowSlotHeight - reservedVerticalSpace,
                )
                val dockPadding = resolveConcentricDockPadding(
                    barContainerWidth = barContainerWidth,
                    iconSize = adaptedIconSize,
                )
                val alignedColumnSpacing = resolveGridColumnSpacingForDock(
                    columns = columns,
                    barContainerWidth = barContainerWidth,
                    iconSize = adaptedIconSize,
                    dockPadding = dockPadding,
                )
                val dockIconSpacing = resolveDockIconSpacing(
                    columns = columns,
                    availableWidth = barContainerWidth,
                    dockIconSize = adaptedIconSize,
                    gridInnerHorizontalPadding = dockInnerHorizontalPadding,
                    columnSpacing = alignedColumnSpacing,
                )
                LaunchedEffect(adaptedIconSize) {
                    onRegisterResolvedGridIconSize(adaptedIconSize)
                }

                val itemsByCell = remember(homeOnlyItems) {
                    homeOnlyItems.associateBy {
                        Triple(it.placement.page, it.placement.column, it.placement.row)
                    }
                }
                val highlightedCell = activeDropTarget as? DropTarget.HomeCell

                val clampedOverview = overviewProgress.coerceIn(0f, 1f)
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .graphicsLayer {
                                if (clampedOverview > 0.001f) {
                                    val gridScale = lerp(1f, 0.90f, clampedOverview)
                                    scaleX = gridScale
                                    scaleY = gridScale
                                    alpha = (1f - clampedOverview * 1.4f).coerceIn(0f, 1f)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            isLoading && homeOnlyItems.isEmpty() -> {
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
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            pageCount == 0 -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(24.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Apps,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(40.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.no_apps_available),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }

                            else -> {
                                val pagerState = rememberPagerState(
                                    initialPage = defaultHomePage.coerceIn(0, (pageCount - 1).coerceAtLeast(0)),
                                    pageCount = { pageCount },
                                )

                                LaunchedEffect(pageCount) {
                                    val maxPage = (pageCount - 1).coerceAtLeast(0)
                                    if (pagerState.currentPage > maxPage) {
                                        pagerState.scrollToPage(maxPage)
                                    }
                                }

                                LaunchedEffect(pagerState.currentPage, localHomeGridBounds) {
                                    currentPage = pagerState.currentPage
                                    localHomeGridBounds?.let { bounds ->
                                        onRegisterHomeGrid(bounds, pagerState.currentPage)
                                    }
                                }

                                LaunchedEffect(pagerResetTrigger) {
                                    if (pagerResetTrigger > 0) {
                                        val targetDefault = defaultHomePage.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
                                        if (pagerState.currentPage != targetDefault) {
                                            pagerState.animateScrollToPage(targetDefault)
                                        }
                                    }
                                }

                                LaunchedEffect(requestedPageJump) {
                                    val targetPage = requestedPageJump?.second ?: return@LaunchedEffect
                                    val safeTarget = targetPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
                                    if (pagerState.currentPage != safeTarget) {
                                        pagerState.scrollToPage(safeTarget)
                                    }
                                }

                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        // Non-clipping bounds anchor aligned with Dock & Search bar for drag-and-drop hit testing
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .padding(
                                                    horizontal = screenOuterHorizontalPadding + dockInnerHorizontalPadding,
                                                    vertical = gridVerticalPadding,
                                                )
                                                .widthIn(max = LAUNCHER_BAR_MAX_WIDTH)
                                                .fillMaxWidth()
                                                .onGloballyPositioned { coords ->
                                                    val bounds = coords.relativeBoundsTo(rootCoordinates())
                                                    localHomeGridBounds = bounds
                                                    currentPage = pagerState.currentPage
                                                    onRegisterHomeGrid(bounds, pagerState.currentPage)
                                                },
                                        )

                                        HorizontalPager(
                                            state = pagerState,
                                            key = { it },
                                            beyondViewportPageCount = 1,
                                            contentPadding = PaddingValues(0.dp),
                                            pageSpacing = 0.dp,
                                            userScrollEnabled = !anyDragActive && !isWidgetInteractionActive,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .testTag("home_pager"),
                                        ) { pageIndex ->
                                            val pageItems = remember(homeOnlyItems, pageIndex) {
                                                homeOnlyItems.filter { it.placement.page == pageIndex }
                                            }
                                            val pageWidgets = remember(widgets, pageIndex) {
                                                if (widgets.isEmpty()) emptyList() else widgets.filter { it.page == pageIndex }
                                            }
                                            val occupiedOnPage = remember(pageItems, pageWidgets, activeDraggingItemId, activeDraggingWidgetId, gridSize) {
                                                buildSet {
                                                    pageItems.forEach { item ->
                                                        if (item.id != activeDraggingItemId) {
                                                            add(item.placement.column to item.placement.row)
                                                        }
                                                    }
                                                    pageWidgets.forEach { w ->
                                                        if (w.id == activeDraggingWidgetId) return@forEach
                                                        val sx = w.spanX.coerceIn(1, gridSize.columns)
                                                        val sy = w.spanY.coerceIn(1, gridSize.rows)
                                                        val sc = w.col.coerceIn(0, (gridSize.columns - sx).coerceAtLeast(0))
                                                        val sr = w.row.coerceIn(0, (gridSize.rows - sy).coerceAtLeast(0))
                                                        for (r in sr until (sr + sy)) {
                                                            for (c in sc until (sc + sx)) {
                                                                add(c to r)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            val density = LocalDensity.current
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                val editGridOutlineModifier = if (isEditGrid && !dragState.isDragging) {
                                                    Modifier
                                                        .clip(RoundedCornerShape(28.dp))
                                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.14f))
                                                        .border(
                                                            width = 1.dp,
                                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.32f),
                                                            shape = RoundedCornerShape(28.dp),
                                                        )
                                                } else {
                                                    Modifier
                                                }
                                                BoxWithConstraints(
                                                    modifier = Modifier
                                                        .fillMaxHeight()
                                                        .padding(
                                                            horizontal = screenOuterHorizontalPadding + dockInnerHorizontalPadding,
                                                            vertical = gridVerticalPadding,
                                                        )
                                                        .widthIn(max = LAUNCHER_BAR_MAX_WIDTH)
                                                        .fillMaxWidth()
                                                        .then(editGridOutlineModifier),
                                                ) {
                                                    val gridMaxWidth = maxWidth
                                                    val gridMaxHeight = maxHeight
                                                    val actualColumnSpacing = alignedColumnSpacing
                                                    val actualCellWidth = ((gridMaxWidth - actualColumnSpacing * (columns - 1)) / columns)
                                                        .coerceAtLeast(1.dp)
                                                    val actualRowHeight = (gridMaxHeight / rows).coerceAtLeast(1.dp)
                                                    val cellStepX = actualCellWidth + actualColumnSpacing
                                                    val cellStepY = actualRowHeight

                                                    val cellWidthPx = with(density) { actualCellWidth.toPx() }
                                                    val colSpacingPx = with(density) { actualColumnSpacing.toPx() }
                                                    val rowHeightPx = with(density) { actualRowHeight.toPx() }
                                                    LaunchedEffect(
                                                        pageIndex,
                                                        pagerState.currentPage,
                                                        localHomeGridBounds,
                                                        cellWidthPx,
                                                        colSpacingPx,
                                                        rowHeightPx,
                                                    ) {
                                                        val bounds = localHomeGridBounds
                                                        if (pageIndex == pagerState.currentPage && bounds != null && bounds.width > 0f && bounds.height > 0f) {
                                                            onRegisterHomeGridMetrics(
                                                                HomeGridLayoutMetrics(
                                                                    gridBoundsInRoot = bounds,
                                                                    page = pageIndex,
                                                                    cellWidthPx = cellWidthPx,
                                                                    columnSpacingPx = colSpacingPx,
                                                                    rowHeightPx = rowHeightPx,
                                                                )
                                                            )
                                                        }
                                                    }

                                                    // Layer 0 (Underlay): empty cell anchors, drop highlight, and translucent widget target footprint
                                                    Box(modifier = Modifier.fillMaxSize()) {
                                                        Column(
                                                            modifier = Modifier.fillMaxSize(),
                                                            verticalArrangement = Arrangement.Center,
                                                        ) {
                                                            for (rowIndex in 0 until rows) {
                                                                Row(
                                                                    modifier = Modifier
                                                                        .fillMaxWidth()
                                                                        .weight(1f),
                                                                    horizontalArrangement = Arrangement.spacedBy(actualColumnSpacing),
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                ) {
                                                                    for (colIndex in 0 until columns) {
                                                                        val isOccupiedByVisible = (colIndex to rowIndex) in occupiedOnPage
                                                                        val isHighlighted = dragState.isDragging &&
                                                                            highlightedCell?.page == pageIndex &&
                                                                            highlightedCell.column == colIndex &&
                                                                            highlightedCell.row == rowIndex
                                                                        val emptyHighlightMod = if (isHighlighted) {
                                                                            Modifier
                                                                                .clip(RoundedCornerShape(22.dp))
                                                                                .background(
                                                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                                                                )
                                                                                .border(
                                                                                    width = 1.5.dp,
                                                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                                                                    shape = RoundedCornerShape(22.dp),
                                                                                )
                                                                        } else {
                                                                            Modifier
                                                                        }
                                                                        val cellTagMod = if (!isOccupiedByVisible && itemsByCell[Triple(pageIndex, colIndex, rowIndex)] == null) {
                                                                            Modifier.testTag("home_empty_cell_${pageIndex}_${colIndex}_$rowIndex")
                                                                        } else {
                                                                            Modifier
                                                                        }
                                                                        Box(
                                                                            modifier = Modifier
                                                                                .weight(1f)
                                                                                .fillMaxHeight()
                                                                                .then(emptyHighlightMod)
                                                                                .then(cellTagMod),
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }

                                                        val draggedPreviewWidget = widgetDragState.draggedWidget
                                                        if (isWidgetDragging &&
                                                            draggedPreviewWidget != null &&
                                                            widgetDragState.previewPage == pageIndex &&
                                                            gridMaxWidth > 0.dp &&
                                                            gridMaxHeight > 0.dp
                                                        ) {
                                                            val previewSpanX = draggedPreviewWidget.spanX.coerceIn(1, columns)
                                                            val previewSpanY = draggedPreviewWidget.spanY.coerceIn(1, rows)
                                                            val previewCol = widgetDragState.previewCol
                                                                .coerceIn(0, (columns - previewSpanX).coerceAtLeast(0))
                                                            val previewRow = widgetDragState.previewRow
                                                                .coerceIn(0, (rows - previewSpanY).coerceAtLeast(0))
                                                            WidgetGridTargetFootprint(
                                                                spanX = previewSpanX,
                                                                spanY = previewSpanY,
                                                                previewCol = previewCol,
                                                                previewRow = previewRow,
                                                                isDropValid = widgetDragState.isDropValid,
                                                                cellWidth = actualCellWidth,
                                                                columnSpacing = actualColumnSpacing,
                                                                rowHeight = actualRowHeight,
                                                            )
                                                        }
                                                    }

                                                    // Layer 1 (Widgets): keep every AndroidView widget strictly snapped to its
                                                    // discrete grid cell (identical to resize) beneath app icons so native
                                                    // AppWidgetHostView draws can never occlude or invalidate Compose icons.
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .zIndex(1f),
                                                    ) {
                                                        if (pageWidgets.isNotEmpty() && gridMaxWidth > 0.dp && gridMaxHeight > 0.dp) {
                                                            val cellStepXPx = cellWidthPx + colSpacingPx
                                                            val cellStepYPx = rowHeightPx
                                                            pageWidgets.forEach { widget ->
                                                                key(widget.id) {
                                                                    val safeSpanX = widget.spanX.coerceIn(1, columns)
                                                                    val safeSpanY = widget.spanY.coerceIn(1, rows)
                                                                    val safeCol = widget.col.coerceIn(0, (columns - safeSpanX).coerceAtLeast(0))
                                                                    val safeRow = widget.row.coerceIn(0, (rows - safeSpanY).coerceAtLeast(0))
                                                                    val widgetWidth = actualCellWidth * safeSpanX +
                                                                        actualColumnSpacing * (safeSpanX - 1)
                                                                    val widgetHeight = actualRowHeight * safeSpanY
                                                                    val isBeingDragged = isWidgetDragging && widget.id == activeDraggingWidgetId
                                                                    val isAttenuatedForDrag = isBeingDragged ||
                                                                        (landingWidgetId != null && widget.id == landingWidgetId)
                                                                    val widgetCellAlpha by animateFloatAsState(
                                                                        targetValue = if (isAttenuatedForDrag) 0.18f else 1f,
                                                                        animationSpec = spring(
                                                                            dampingRatio = 0.85f,
                                                                            stiffness = Spring.StiffnessMedium,
                                                                        ),
                                                                        label = "home_only_widget_drag_alpha",
                                                                    )
                                                                    WidgetGridHostCell(
                                                                        widget = widget,
                                                                        widthDp = widgetWidth,
                                                                        heightDp = widgetHeight,
                                                                        widgetHost = widgetHost,
                                                                        getCachedIcon = getCachedIcon,
                                                                        rootCoordinates = rootCoordinates,
                                                                        onShowWidgetContextMenu = onShowWidgetContextMenu,
                                                                        onRebindWidget = onRebindWidget,
                                                                        isDragging = isBeingDragged,
                                                                        isDropValid = if (isBeingDragged) widgetDragState.isDropValid else true,
                                                                        onStartWidgetDrag = onStartWidgetDrag,
                                                                        onMoveWidgetDrag = onMoveWidgetDrag,
                                                                        onEndWidgetDrag = onEndWidgetDrag,
                                                                        onCancelWidgetDrag = onCancelWidgetDrag,
                                                                        modifier = Modifier
                                                                            .offset {
                                                                                IntOffset(
                                                                                    x = (cellStepXPx * safeCol).roundToInt(),
                                                                                    y = (cellStepYPx * safeRow).roundToInt(),
                                                                                )
                                                                            }
                                                                            .size(width = widgetWidth, height = widgetHeight)
                                                                            .graphicsLayer { alpha = widgetCellAlpha },
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }

                                                    val widgetDiagPrevState = remember(pageIndex) {
                                                        arrayOf<Any>(isWidgetDragging, pageItems.size)
                                                    }
                                                    LaunchedEffect(isWidgetDragging, pageItems.size, pagerState.currentPage, pageCount) {
                                                        val prevDragging = widgetDiagPrevState[0] as Boolean
                                                        val prevSize = widgetDiagPrevState[1] as Int
                                                        val draggingChanged = isWidgetDragging != prevDragging
                                                        val sizeChangedDuringDrag = isWidgetDragging &&
                                                            pageIndex == pagerState.currentPage &&
                                                            pageItems.size != prevSize
                                                        widgetDiagPrevState[0] = isWidgetDragging
                                                        widgetDiagPrevState[1] = pageItems.size
                                                        if (draggingChanged || sizeChangedDuringDrag) {
                                                            AppDebugLog.log(
                                                                "WIDGET_DRAG_DIAG",
                                                                "screen=HomeOnly pageIndex=$pageIndex " +
                                                                    "pagerPage=${pagerState.currentPage} " +
                                                                    "pageItems=${pageItems.size} " +
                                                                    "anyDragActive=$anyDragActive " +
                                                                    "pageCount=$pageCount " +
                                                                    "isWidgetDragging=$isWidgetDragging",
                                                            )
                                                        }
                                                    }

                                                    // Layer 2 (App icons): rendered strictly above footprint and AndroidView widgets
                                                    // so icons remain 100% visible and glide smoothly aside during widget drag & resize.
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .zIndex(2f),
                                                    ) {
                                                        pageItems.forEach { item ->
                                                            key(item.id) {
                                                                val col = item.placement.column
                                                                val row = item.placement.row
                                                                val targetOffsetXPx = with(density) { (cellStepX * col).toPx() }
                                                                val targetOffsetYPx = with(density) { (cellStepY * row).toPx() }
                                                                val isHiddenForActiveDrag = activeDraggingItemId != null &&
                                                                    item.id == activeDraggingItemId
                                                                AppGridItem(
                                                                    app = item.app,
                                                                    loadIcon = loadIcon,
                                                                    getCachedIcon = getCachedIcon,
                                                                    onClick = { onAppClick(item.app) },
                                                                    onLongClick = { onAppLongClick(item.app) },
                                                                    iconSize = adaptedIconSize,
                                                                    showLabel = showHomeAppLabels,
                                                                    useWallpaperTextShadow = true,
                                                                    verticalPadding = adaptedVerticalPadding,
                                                                    labelSpacing = adaptedLabelSpacing,
                                                                    labelStyle = homeLabelStyle,
                                                                    isDraggedSource = false,
                                                                    isDropTargetHighlighted = false,
                                                                    requireDragMovement = true,
                                                                    rootCoordinates = rootCoordinates,
                                                                    onDragStart = { rootPos ->
                                                                        onStartHomeItemDrag(item, rootPos)
                                                                    },
                                                                    onDragStartWithIconPos = onStartHomeItemDragWithIcon?.let { handler ->
                                                                        { rootPos, iconTopLeft ->
                                                                            handler(item, rootPos, iconTopLeft)
                                                                        }
                                                                    },
                                                                    onIconPositioned = { iconTopLeft ->
                                                                        if (isHiddenForActiveDrag) {
                                                                            onRegisterDraggedIconPosition(pageIndex, col, row, iconTopLeft)
                                                                        }
                                                                    },
                                                                    onShowContextMenu = { anchorBounds ->
                                                                        onShowHomeContextMenu(item, anchorBounds)
                                                                    },
                                                                    onDismissContextMenu = onDismissHomeContextMenu,
                                                                    modifier = Modifier
                                                                        .homeGridItemMotion(
                                                                            itemId = item.id,
                                                                            page = pageIndex,
                                                                            column = col,
                                                                            row = row,
                                                                            targetOffsetXPx = targetOffsetXPx,
                                                                            targetOffsetYPx = targetOffsetYPx,
                                                                            isHiddenForActiveDrag = isHiddenForActiveDrag,
                                                                            dropImpactEvent = dropImpactEvent,
                                                                        )
                                                                        .size(width = actualCellWidth, height = actualRowHeight)
                                                                        .testTag("home_cell_${pageIndex}_${col}_$row"),
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        EdgeDropZonesOverlay(
                                            isDragging = anyDragActive,
                                            fingerPosition = if (isWidgetDragging) widgetDragFingerPosition else dragState.fingerPosition,
                                            fingerPositionProvider = if (isWidgetDragging) widgetDragFingerPositionProvider else null,
                                            pagerState = pagerState,
                                            displayPageCount = pageCount,
                                            hasCreatedNewPageThisDrag = hasCreatedNewPageThisDrag,
                                            rootCoordinates = rootCoordinates,
                                            onRequestCreateNewPage = { hasCreatedNewPageThisDrag = true },
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(32.dp)
                                            .testTag("page_indicator_container")
                                            .padding(top = 6.dp, bottom = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (pageCount > 1) {
                                            ExpressivePageIndicator(
                                                pagerState = pagerState,
                                                pageCount = pageCount,
                                                modifier = Modifier.testTag("page_indicator"),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val stableDockMinHeight = (adaptedIconSize + 16.dp).coerceAtLeast(68.dp)
                    Box(
                        modifier = Modifier
                            .padding(horizontal = screenOuterHorizontalPadding)
                            .widthIn(max = LAUNCHER_BAR_MAX_WIDTH)
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = stableDockMinHeight),
                        contentAlignment = Alignment.Center,
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !isOverviewActive,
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
                        ) {
                            DockBar(
                                dockSlots = dockSlots,
                                loadIcon = loadIcon,
                                getCachedIcon = getCachedIcon,
                                onAppClick = onAppClick,
                                onAppLongClick = onAppLongClick,
                                iconSize = adaptedIconSize,
                                horizontalIconSpacing = dockIconSpacing,
                                dockPadding = dockPadding,
                                showDockBackground = showDockBackground,
                                isDragging = dragState.isDragging,
                                isInteractionEnabled = !isOverviewActive,
                                overviewProgress = clampedOverview,
                                draggedSlotIndex = if (dragState.source == DragSource.DOCK) dragState.sourceDockIndex else null,
                                highlightedSlotIndex = (activeDropTarget as? DropTarget.DockSlot)?.index,
                                rootCoordinates = rootCoordinates,
                                onRegisterDockBounds = { bounds ->
                                    localDockBounds = bounds
                                    onRegisterDockBounds(bounds)
                                },
                                onRegisterSlotBounds = onRegisterDockSlotBounds,
                                onStartSlotDrag = onStartDockSlotDrag,
                                onShowSlotContextMenu = onShowDockContextMenu,
                                onDismissContextMenu = onDismissHomeContextMenu,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    // 20.dp vertical gap above the shared fixed UnifiedSearchBar (60.dp) pinned at bottom of root
                    Spacer(modifier = Modifier.height(SEARCH_BAR_DOCK_VERTICAL_GAP))
                    Spacer(modifier = Modifier.height(60.dp))
                }
            }
        }
    }
}
