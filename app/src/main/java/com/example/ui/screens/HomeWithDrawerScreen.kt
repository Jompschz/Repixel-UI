package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppIconSizeOption
import com.example.model.AppInfo
import com.example.model.DragSource
import com.example.model.DragState
import com.example.model.DropTarget
import com.example.model.HomeGridSize
import com.example.model.ProcessedAppIcon
import com.example.model.ResolvedHomeItem
import com.example.ui.components.AppGridItem
import com.example.ui.components.DockBar
import com.example.ui.components.PixelClockHeader
import com.example.ui.components.relativeBoundsTo
import com.example.ui.components.relativeOffsetTo
import com.example.ui.components.resolveGridIconSize
import com.example.ui.util.RepixelHaptics

@Composable
fun HomeWithDrawerScreen(
    homeItems: List<ResolvedHomeItem>,
    dockSlots: List<AppInfo?>,
    gridSize: HomeGridSize,
    iconSizeOption: AppIconSizeOption,
    showHomeAppLabels: Boolean,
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
    onAppClick: (AppInfo) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    var dragAccumulator by remember { mutableFloatStateOf(0f) }
    var screenCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var localHomeGridBounds by remember { mutableStateOf<Rect?>(null) }
    var localDockBounds by remember { mutableStateOf<Rect?>(null) }
    var currentPage by remember { mutableIntStateOf(0) }

    val horizontalPadding = when (gridSize) {
        HomeGridSize.GRID_5X6 -> 16.dp
        HomeGridSize.GRID_4X7 -> 20.dp
        HomeGridSize.GRID_4X6 -> 20.dp
    }
    val bottomGap = when (gridSize) {
        HomeGridSize.GRID_4X7 -> 10.dp
        HomeGridSize.GRID_5X6 -> 12.dp
        HomeGridSize.GRID_4X6 -> 14.dp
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .onGloballyPositioned { screenCoords = it }
            .pointerInput(gridSize, itemsByCellLookup) {
                detectTapGestures(
                    onLongPress = { localOffset ->
                        if (!dragState.isDragging && !isPointOnInteractiveApp(localOffset)) {
                            RepixelHaptics.performLongPress(haptic)
                            onOpenSettings()
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { dragAccumulator = 0f },
                    onDragEnd = { dragAccumulator = 0f },
                    onDragCancel = { dragAccumulator = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        if (dragState.isDragging) return@detectVerticalDragGestures
                        dragAccumulator += dragAmount
                        if (dragAccumulator < -90f) {
                            dragAccumulator = 0f
                            RepixelHaptics.performSubtleTick(view, haptic)
                            onOpenDrawer()
                        }
                    },
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = horizontalPadding, vertical = 16.dp)
            .testTag("home_drawer_mode_screen"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PixelClockHeader(
                compact = false,
                onOpenSettings = {
                    RepixelHaptics.performSubtleTick(view, haptic)
                    onOpenSettings()
                },
                modifier = Modifier
                    .padding(top = 12.dp, start = 4.dp, end = 4.dp)
                    .alpha(if (showRemoveZone) 0.18f else 1f),
            )

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
            ) {
                val columns = gridSize.columns
                val rows = gridSize.rows
                val columnSpacing = if (columns >= 5) 2.dp else 4.dp
                val cellWidth = (maxWidth - columnSpacing * (columns - 1)) / columns
                val rowSlotHeight = (maxHeight / rows).coerceAtLeast(48.dp)

                val adaptedVerticalPadding = when {
                    !showHomeAppLabels -> if (rowSlotHeight < 78.dp) 4.dp else 6.dp
                    rowSlotHeight < 78.dp -> 2.dp
                    else -> 4.dp
                }
                val adaptedLabelSpacing = if (rowSlotHeight < 78.dp) 3.dp else 5.dp
                val reservedVerticalSpace = if (showHomeAppLabels) {
                    24.dp + adaptedVerticalPadding * 2 + adaptedLabelSpacing
                } else {
                    adaptedVerticalPadding * 2 + 4.dp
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
                                userScrollEnabled = !dragState.isDragging,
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
                                                    val isDragged = dragState.isDragging &&
                                                        dragState.source == DragSource.HOME &&
                                                        dragState.sourceHomeItem == item.placement
                                                    AppGridItem(
                                                        app = item.app,
                                                        loadIcon = loadIcon,
                                                        getCachedIcon = getCachedIcon,
                                                        onClick = { onAppClick(item.app) },
                                                        onLongClick = { onAppLongClick(item.app) },
                                                        iconSize = resolvedIconSize,
                                                        showLabel = showHomeAppLabels,
                                                        verticalPadding = adaptedVerticalPadding,
                                                        labelSpacing = adaptedLabelSpacing,
                                                        isDraggedSource = isDragged,
                                                        isDropTargetHighlighted = isHighlighted,
                                                        requireDragMovement = false,
                                                        rootCoordinates = rootCoordinates,
                                                        onDragStart = { rootPos ->
                                                            onStartHomeItemDrag(item, rootPos)
                                                        },
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .fillMaxHeight()
                                                            .testTag("home_cell_${pageIndex}_${colIndex}_$rowIndex"),
                                                    )
                                                } else {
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

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(bottomGap),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.open_drawer_hint),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Surface(
                            onClick = {
                                RepixelHaptics.performSubtleTick(view, haptic)
                                onOpenDrawer()
                            },
                            shape = RoundedCornerShape(28.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 520.dp)
                                .testTag("open_drawer_button"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = stringResource(R.string.cd_open_app_drawer),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = stringResource(R.string.search_apps_placeholder),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        DockBar(
                            dockSlots = dockSlots,
                            loadIcon = loadIcon,
                            getCachedIcon = getCachedIcon,
                            onAppClick = onAppClick,
                            onAppLongClick = onAppLongClick,
                            iconSize = resolvedIconSize,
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
                    }
                }
            }
        }
    }
}
