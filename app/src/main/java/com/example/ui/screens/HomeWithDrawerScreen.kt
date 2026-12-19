package com.example.ui.screens

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.AppIconSizeOption
import com.example.model.AppInfo
import com.example.model.DragSource
import com.example.model.DragState
import com.example.model.DropTarget
import com.example.model.HomeGridSize
import com.example.model.ProcessedAppIcon
import com.example.model.ResolvedHomeItem
import com.example.ui.components.AppGridItem
import com.example.ui.components.DOCK_INNER_HORIZONTAL_PADDING
import com.example.ui.components.DockBar
import com.example.ui.components.LAUNCHER_BAR_MAX_WIDTH
import com.example.ui.components.PixelClockHeader
import com.example.ui.components.SEARCH_BAR_DOCK_VERTICAL_GAP
import com.example.ui.components.SEARCH_BAR_RESERVED_HEIGHT
import com.example.ui.components.relativeBoundsTo
import com.example.ui.components.relativeOffsetTo
import com.example.ui.components.resolveDockIconSize
import com.example.ui.components.resolveDockIconSpacing
import com.example.ui.components.resolveGridIconSize
import com.example.ui.components.resolveLauncherOuterHorizontalPadding
import com.example.ui.util.RepixelHaptics
import kotlin.math.roundToInt

@Composable
fun HomeWithDrawerScreen(
    homeItems: List<ResolvedHomeItem>,
    dockSlots: List<AppInfo?>,
    gridSize: HomeGridSize,
    iconSizeOption: AppIconSizeOption,
    showHomeAppLabels: Boolean,
    showDockBackground: Boolean,
    drawerProgress: () -> Float,
    dragState: DragState,
    activeDropTarget: DropTarget,
    pagerResetTrigger: Int,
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
    onInteractiveDrawerDrag: (deltaY: Float, containerHeightPx: Float) -> Unit,
    onInteractiveDrawerRelease: (velocityY: Float) -> Unit,
    onInteractiveDrawerCancel: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    var screenCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var localHomeGridBounds by remember { mutableStateOf<Rect?>(null) }
    var localDockBounds by remember { mutableStateOf<Rect?>(null) }
    var currentPage by remember { mutableIntStateOf(0) }

    val screenOuterHorizontalPadding = resolveLauncherOuterHorizontalPadding(gridSize)
    val dockInnerHorizontalPadding = DOCK_INNER_HORIZONTAL_PADDING
    val bottomGap = when (gridSize) {
        HomeGridSize.GRID_4X7 -> 6.dp
        HomeGridSize.GRID_5X6 -> 8.dp
        HomeGridSize.GRID_4X6 -> 8.dp
    }
    val showRemoveZone = dragState.isDragging && dragState.source == DragSource.HOME
    val itemsByCellLookup = remember(homeItems) {
        homeItems.associateBy {
            Triple(it.placement.page, it.placement.column, it.placement.row)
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
            if (itemsByCellLookup.containsKey(Triple(currentPage, col, row))) return true
        }
        return false
    }

    val currentDrawerProgress by rememberUpdatedState(drawerProgress)
    val currentDragState by rememberUpdatedState(dragState)
    val currentOnInteractiveDrawerDrag by rememberUpdatedState(onInteractiveDrawerDrag)
    val currentOnInteractiveDrawerRelease by rememberUpdatedState(onInteractiveDrawerRelease)
    val currentOnInteractiveDrawerCancel by rememberUpdatedState(onInteractiveDrawerCancel)
    val currentOnDismissHomeContextMenu by rememberUpdatedState(onDismissHomeContextMenu)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .onGloballyPositioned { screenCoords = it }
            .pointerInput(gridSize, itemsByCellLookup) {
                detectTapGestures(
                    onLongPress = { localOffset ->
                        if (!currentDragState.isDragging && !isPointOnInteractiveApp(localOffset)) {
                            currentOnDismissHomeContextMenu()
                            RepixelHaptics.performLongPress(haptic)
                            onOpenSettings()
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                val velocityTracker = VelocityTracker()
                var isTrackingDrawerSwipe = false
                detectVerticalDragGestures(
                    onDragStart = {
                        velocityTracker.resetTracking()
                        isTrackingDrawerSwipe = false
                    },
                    onDragEnd = {
                        if (!currentDragState.isDragging && isTrackingDrawerSwipe) {
                            val velocityY = velocityTracker.calculateVelocity().y
                            currentOnInteractiveDrawerRelease(velocityY)
                        }
                        isTrackingDrawerSwipe = false
                    },
                    onDragCancel = {
                        if (isTrackingDrawerSwipe) {
                            currentOnInteractiveDrawerCancel()
                        }
                        isTrackingDrawerSwipe = false
                    },
                    onVerticalDrag = { change, dragAmount ->
                        if (currentDragState.isDragging) return@detectVerticalDragGestures
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        if (isTrackingDrawerSwipe || dragAmount < 0f || currentDrawerProgress() > 0f) {
                            isTrackingDrawerSwipe = true
                            currentOnDismissHomeContextMenu()
                            change.consume()
                            currentOnInteractiveDrawerDrag(dragAmount, size.height.toFloat())
                        }
                    },
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = screenOuterHorizontalPadding, vertical = 14.dp)
            .testTag("home_drawer_mode_screen"),
    ) {
        val blurCache = remember {
            object {
                var lastRadiusPx: Int = 0
                var effect: ComposeRenderEffect? = null
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = LAUNCHER_BAR_MAX_WIDTH)
                .align(Alignment.Center)
                .graphicsLayer {
                    val currentP = drawerProgress().coerceIn(0f, 1f)
                    alpha = (1f - currentP).coerceIn(0f, 1f)
                    scaleX = 1f - (currentP * 0.04f)
                    scaleY = 1f - (currentP * 0.04f)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val targetRadiusPx = if (currentP <= 0.001f) {
                            0
                        } else {
                            (currentP * 24.dp.toPx()).roundToInt()
                        }
                        if (targetRadiusPx != blurCache.lastRadiusPx) {
                            blurCache.lastRadiusPx = targetRadiusPx
                            blurCache.effect = if (targetRadiusPx <= 0) {
                                null
                            } else {
                                val r = targetRadiusPx.toFloat()
                                AndroidRenderEffect.createBlurEffect(
                                    r,
                                    r,
                                    Shader.TileMode.DECAL,
                                ).asComposeRenderEffect()
                            }
                        }
                        renderEffect = blurCache.effect
                    }
                }
                .testTag("home_content_container"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PixelClockHeader(
                compact = gridSize == HomeGridSize.GRID_4X7,
                useWallpaperTextShadow = true,
                onOpenSettings = {
                    RepixelHaptics.performSubtleTick(view, haptic)
                    onOpenSettings()
                },
                modifier = Modifier
                    .padding(
                        top = 4.dp,
                        start = dockInnerHorizontalPadding + 4.dp,
                        end = dockInnerHorizontalPadding + 4.dp,
                    )
                    .alpha(if (showRemoveZone) 0.18f else 1f),
            )

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            ) {
                val columns = gridSize.columns
                val rows = gridSize.rows
                val columnSpacing = if (columns >= 5) 2.dp else 4.dp
                val gridContentWidth = (maxWidth - dockInnerHorizontalPadding * 2).coerceAtLeast(180.dp)
                val cellWidth = (gridContentWidth - columnSpacing * (columns - 1)) / columns

                // Dock always keeps its full chosen icon scale regardless of Home label setting
                val dockIconSize = resolveDockIconSize(
                    gridSize = gridSize,
                    iconSizeOption = iconSizeOption,
                    referenceCellWidth = cellWidth,
                )
                val dockIconSpacing = resolveDockIconSpacing(
                    columns = columns,
                    availableWidth = maxWidth,
                    dockIconSize = dockIconSize,
                    gridInnerHorizontalPadding = dockInnerHorizontalPadding,
                    columnSpacing = columnSpacing,
                )

                // Reserve space at bottom for Dock + 20.dp vertical gap + shared UnifiedSearchBar (56.dp)
                val reservedBottomUiDp = SEARCH_BAR_RESERVED_HEIGHT +
                    (dockIconSize + 20.dp).coerceAtLeast(68.dp) +
                    bottomGap
                val availableGridHeight = (maxHeight - reservedBottomUiDp).coerceAtLeast(180.dp)
                val rowSlotHeight = (availableGridHeight / rows).coerceAtLeast(48.dp)

                val adaptedVerticalPadding = when {
                    !showHomeAppLabels -> if (rowSlotHeight < 82.dp) 2.dp else 4.dp
                    gridSize.rows >= 7 -> 0.dp
                    rowSlotHeight < 92.dp -> 1.dp
                    else -> 2.dp
                }
                val adaptedLabelSpacing = 2.dp
                val reservedVerticalSpace = if (showHomeAppLabels) {
                    15.dp + adaptedVerticalPadding * 2 + adaptedLabelSpacing
                } else {
                    adaptedVerticalPadding * 2 + 2.dp
                }

                val resolvedIconSize = resolveGridIconSize(
                    gridSize = gridSize,
                    iconSizeOption = iconSizeOption,
                    cellWidth = cellWidth,
                    maxCellHeight = rowSlotHeight - reservedVerticalSpace,
                )

                val pageCount = remember(homeItems) {
                    maxOf(1, (homeItems.maxOfOrNull { it.placement.page } ?: 0) + 1)
                }
                val pagerState = rememberPagerState(pageCount = { pageCount })

                LaunchedEffect(pagerResetTrigger) {
                    if (pagerResetTrigger > 0 && pagerState.currentPage != 0) {
                        pagerState.animateScrollToPage(0)
                    }
                }

                val itemsByCell = remember(homeItems) {
                    homeItems.associateBy {
                        Triple(it.placement.page, it.placement.column, it.placement.row)
                    }
                }
                val highlightedCell = activeDropTarget as? DropTarget.HomeCell

                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = dockInnerHorizontalPadding)
                            .onGloballyPositioned { coords ->
                                val bounds = coords.relativeBoundsTo(rootCoordinates())
                                localHomeGridBounds = bounds
                                currentPage = pagerState.currentPage
                                onRegisterHomeGrid(bounds, pagerState.currentPage)
                            }
                            .testTag("home_drawer_grid_area"),
                    ) {
                        if (homeItems.isNotEmpty() || dragState.isDragging) {
                            HorizontalPager(
                                state = pagerState,
                                userScrollEnabled = !dragState.isDragging && drawerProgress() <= 0.02f,
                                modifier = Modifier.fillMaxSize(),
                            ) { pageIndex ->
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    for (rowIndex in 0 until rows) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(1f),
                                            horizontalArrangement = Arrangement.spacedBy(columnSpacing),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            for (colIndex in 0 until columns) {
                                                val item = itemsByCell[Triple(pageIndex, colIndex, rowIndex)]
                                                val isHighlighted = dragState.isDragging &&
                                                    highlightedCell?.page == pageIndex &&
                                                    highlightedCell.column == colIndex &&
                                                    highlightedCell.row == rowIndex

                                                if (item != null) {
                                                    key(item.id) {
                                                        val isDragged = dragState.isDragging &&
                                                            dragState.source == DragSource.HOME &&
                                                            dragState.sourceHomeItem?.id == item.id
                                                        AppGridItem(
                                                            app = item.app,
                                                            loadIcon = loadIcon,
                                                            getCachedIcon = getCachedIcon,
                                                            onClick = { onAppClick(item.app) },
                                                            onLongClick = { onAppLongClick(item.app) },
                                                            iconSize = resolvedIconSize,
                                                            showLabel = showHomeAppLabels,
                                                            useWallpaperTextShadow = true,
                                                            verticalPadding = adaptedVerticalPadding,
                                                            labelSpacing = adaptedLabelSpacing,
                                                            isDraggedSource = isDragged,
                                                            isDropTargetHighlighted = isHighlighted,
                                                            requireDragMovement = true,
                                                            rootCoordinates = rootCoordinates,
                                                            onDragStart = { rootPos ->
                                                                onStartHomeItemDrag(item, rootPos)
                                                            },
                                                            onShowContextMenu = { anchorBounds ->
                                                                onShowHomeContextMenu(item, anchorBounds)
                                                            },
                                                            onDismissContextMenu = onDismissHomeContextMenu,
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .fillMaxHeight()
                                                                .testTag("home_cell_${pageIndex}_${colIndex}_$rowIndex"),
                                                        )
                                                    }
                                                } else {
                                                    val emptyHighlightMod = if (isHighlighted) {
                                                        Modifier
                                                            .clip(RoundedCornerShape(22.dp))
                                                            .background(
                                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                                            )
                                                            .border(
                                                                width = 1.5.dp,
                                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                                                shape = RoundedCornerShape(22.dp),
                                                            )
                                                    } else {
                                                        Modifier
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .fillMaxHeight()
                                                            .then(emptyHighlightMod)
                                                            .testTag("home_empty_cell_${pageIndex}_${colIndex}_$rowIndex"),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(bottomGap))

                    DockBar(
                        dockSlots = dockSlots,
                        loadIcon = loadIcon,
                        getCachedIcon = getCachedIcon,
                        onAppClick = onAppClick,
                        onAppLongClick = onAppLongClick,
                        iconSize = dockIconSize,
                        horizontalIconSpacing = dockIconSpacing,
                        showDockBackground = showDockBackground,
                        isDragging = dragState.isDragging,
                        draggedSlotIndex = if (dragState.source == DragSource.DOCK) dragState.sourceDockIndex else null,
                        highlightedSlotIndex = (activeDropTarget as? DropTarget.DockSlot)?.index,
                        rootCoordinates = rootCoordinates,
                        onRegisterDockBounds = { bounds ->
                            localDockBounds = bounds
                            onRegisterDockBounds(bounds)
                        },
                        onRegisterSlotBounds = onRegisterDockSlotBounds,
                        onStartSlotDrag = onStartDockSlotDrag,
                    )

                    // 20.dp vertical gap above the shared fixed UnifiedSearchBar (60.dp) pinned at bottom of root
                    Spacer(modifier = Modifier.height(SEARCH_BAR_DOCK_VERTICAL_GAP))
                    Spacer(modifier = Modifier.height(60.dp))
                }
            }
        }
    }
}
