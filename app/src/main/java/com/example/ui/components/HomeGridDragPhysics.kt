package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.LauncherLayoutEngine
import kotlin.math.roundToInt
import com.example.model.AppInfo
import com.example.model.DragSource
import com.example.model.DragState
import com.example.model.DropTarget
import com.example.model.HomeDropImpactEvent
import com.example.model.HomeGridSize
import com.example.model.HomeItemPlacement
import com.example.model.ResolvedHomeItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToLong

@Immutable
data class NeighborImpactImpulse(
    val delayMs: Long,
    val pushXDp: Float,
    val pushYDp: Float,
    val pulseScale: Float,
)

object HomeGridDragPhysics {
    const val DRAG_LIFT_SCALE = 1.12f
    const val DRAG_LABEL_ALPHA = 0.60f
    const val DRAG_MAX_TILT_DEGREES = 4f
    private const val DRAG_TILT_VELOCITY_DIVISOR = 380f
    const val LANDING_SQUASH_SCALE = 0.94f
    const val NEIGHBOR_PULSE_SCALE = 0.96f
    const val NEIGHBOR_DELAY_PER_CELL_MS = 25L
    const val DISTANCE_ONE_PUSH_DP = 3.5f
    const val DISTANCE_TWO_PUSH_DP = 1.5f
    const val MAX_IMPACT_GRID_DISTANCE = 2

    val DisplacementSpring = spring<Float>(
        dampingRatio = 0.68f,
        stiffness = Spring.StiffnessMediumLow,
    )

    val DragPickupLockSpec = tween<Float>(
        durationMillis = 170,
        easing = androidx.compose.animation.core.CubicBezierEasing(0.35f, 0.0f, 0.20f, 1.0f),
    )

    val DragChaseSpring = spring<Offset>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessHigh,
        visibilityThreshold = Offset(0.5f, 0.5f),
    )

    val LandingPositionOffsetSpring = spring<Offset>(
        dampingRatio = 0.84f,
        stiffness = Spring.StiffnessMedium,
        visibilityThreshold = Offset(0.5f, 0.5f),
    )

    val LandingPositionSpring = spring<Float>(
        dampingRatio = 0.84f,
        stiffness = Spring.StiffnessMedium,
        visibilityThreshold = 1f,
    )

    val LandingScaleSpring = spring<Float>(
        dampingRatio = 0.84f,
        stiffness = Spring.StiffnessMedium,
        visibilityThreshold = 0.005f,
    )

    val LandingSettleSpring = spring<Float>(
        dampingRatio = 0.68f,
        stiffness = Spring.StiffnessMedium,
    )

    val NeighborReturnSpring = spring<Float>(
        dampingRatio = 0.68f,
        stiffness = Spring.StiffnessMedium,
    )

    fun computeDragTiltDegrees(horizontalVelocityPxPerSec: Float): Float {
        if (!horizontalVelocityPxPerSec.isFinite()) return 0f
        return (horizontalVelocityPxPerSec / DRAG_TILT_VELOCITY_DIVISOR)
            .coerceIn(-DRAG_MAX_TILT_DEGREES, DRAG_MAX_TILT_DEGREES)
    }

    /**
     * Computes the exact visual icon center (in root coordinates) for a grid cell so the
     * floating landing overlay snaps pixel-perfectly onto the destination cell before handoff.
     */
    fun computeCellIconCenterInRoot(
        gridBounds: Rect,
        gridSize: HomeGridSize,
        column: Int,
        row: Int,
        columnSpacingPx: Float,
        showHomeAppLabels: Boolean,
        labelVerticalOffsetPx: Float,
    ): Offset {
        val safeCol = column.coerceIn(0, gridSize.columns - 1)
        val safeRow = row.coerceIn(0, gridSize.rows - 1)
        val totalColSpacing = columnSpacingPx * (gridSize.columns - 1)
        val cellWidthPx = ((gridBounds.width - totalColSpacing) / gridSize.columns).coerceAtLeast(1f)
        val cellHeightPx = (gridBounds.height / gridSize.rows).coerceAtLeast(1f)
        val centerX = gridBounds.left + safeCol * (cellWidthPx + columnSpacingPx) + cellWidthPx / 2f
        val rawCenterY = gridBounds.top + safeRow * cellHeightPx + cellHeightPx / 2f
        val iconCenterY = if (showHomeAppLabels) rawCenterY - labelVerticalOffsetPx else rawCenterY
        return Offset(x = centerX, y = iconCenterY)
    }

    /**
     * Computes the outward bump ripple for a cell at ([cellCol], [cellRow]) relative to the
     * dropped cell ([targetCol], [targetRow]). Returns null if this cell is the drop cell itself
     * or lies outside the 2-cell ripple radius.
     */
    fun computeNeighborImpactImpulse(
        cellCol: Int,
        cellRow: Int,
        targetCol: Int,
        targetRow: Int,
    ): NeighborImpactImpulse? {
        val dx = cellCol - targetCol
        val dy = cellRow - targetRow
        val gridDistance = max(abs(dx), abs(dy))
        if (gridDistance !in 1..MAX_IMPACT_GRID_DISTANCE) return null

        val euclidean = hypot(dx.toFloat(), dy.toFloat()).coerceAtLeast(1f)
        val nx = dx / euclidean
        val ny = dy / euclidean
        val basePushDp = when (gridDistance) {
            1 -> DISTANCE_ONE_PUSH_DP / euclidean.coerceAtMost(1.35f)
            else -> DISTANCE_TWO_PUSH_DP
        }
        val delayMs = (euclidean * NEIGHBOR_DELAY_PER_CELL_MS).roundToLong()
        return NeighborImpactImpulse(
            delayMs = delayMs,
            pushXDp = nx * basePushDp,
            pushYDp = ny * basePushDp,
            pulseScale = NEIGHBOR_PULSE_SCALE,
        )
    }

    /**
     * Unified free-grid live hover placement used in both APP_DRAWER and HOME_ONLY modes.
     *
     * - Hovering an empty cell places the dragged item directly at ([targetPage], [targetColumn], [targetRow])
     *   without moving any other icon.
     * - Hovering an occupied cell cascades icons to the right by +1 column in the same row; if an
     *   icon overflows the right edge of the grid, it safely wraps to column 0 of the next row
     *   (or page + 1 if the page is full), ensuring zero apps are ever lost or out of bounds across
     *   4x6, 4x7, and 5x6 grids.
     */
    fun applyHorizontalRightShiftHover(
        workingItems: List<ResolvedHomeItem>,
        activeDraggingItemId: String,
        draggedApp: AppInfo,
        targetPage: Int,
        targetColumn: Int,
        targetRow: Int,
        gridSize: HomeGridSize,
        isHomeOnly: Boolean = false,
        blockedCells: Set<Triple<Int, Int, Int>> = emptySet(),
    ): List<ResolvedHomeItem> {
        val safePage = targetPage.coerceAtLeast(0)
        val safeCol = targetColumn.coerceIn(0, gridSize.columns - 1)
        val safeRow = targetRow.coerceIn(0, gridSize.rows - 1)

        val existingDragged = workingItems.firstOrNull { it.id == activeDraggingItemId }
        if (existingDragged != null &&
            existingDragged.placement.page == safePage &&
            existingDragged.placement.column == safeCol &&
            existingDragged.placement.row == safeRow &&
            Triple(safePage, safeCol, safeRow) !in blockedCells
        ) {
            return workingItems
        }

        val filteredItems = if (existingDragged == null && isHomeOnly) {
            workingItems.filterNot { it.app.componentKey == draggedApp.componentKey }
        } else {
            workingItems
        }

        val appById = HashMap<String, AppInfo>(filteredItems.size + 1)
        for (item in filteredItems) {
            appById[item.id] = item.app
        }
        appById[activeDraggingItemId] = draggedApp

        val draggedPlacement = existingDragged?.placement ?: HomeItemPlacement(
            packageName = draggedApp.packageName,
            componentKey = draggedApp.componentKey,
            page = safePage,
            column = safeCol,
            row = safeRow,
            id = activeDraggingItemId,
        )

        val nextPlacements = LauncherLayoutEngine.placeWithHorizontalRightCascade(
            currentPlacements = filteredItems.map { it.placement },
            draggedPlacement = draggedPlacement,
            targetPage = safePage,
            targetColumn = safeCol,
            targetRow = safeRow,
            gridSize = gridSize,
            blockedCells = blockedCells,
        )

        return nextPlacements.mapNotNull { placement ->
            val app = appById[placement.id] ?: return@mapNotNull null
            ResolvedHomeItem(app = app, placement = placement)
        }
    }

    /**
     * Auto-arrange live hover placement used in Home-Only mode when Auto-arrange ("A") is ON.
     * Preserves the user's current reading order (never alphabetical), inserts the dragged item
     * at the hovered unblocked reading-order slot, and compacts all icons seamlessly around
     * [blockedCells] with zero empty gaps and zero widget overlap.
     */
    fun applyAutoArrangeHover(
        workingItems: List<ResolvedHomeItem>,
        activeDraggingItemId: String,
        draggedApp: AppInfo,
        targetPage: Int,
        targetColumn: Int,
        targetRow: Int,
        gridSize: HomeGridSize,
        blockedCells: Set<Triple<Int, Int, Int>> = emptySet(),
    ): List<ResolvedHomeItem> {
        val safePage = targetPage.coerceAtLeast(0)
        val safeCol = targetColumn.coerceIn(0, gridSize.columns - 1)
        val safeRow = targetRow.coerceIn(0, gridSize.rows - 1)
        val targetLinearIndex = LauncherLayoutEngine.unblockedReadingOrderIndex(
            targetPage = safePage,
            targetColumn = safeCol,
            targetRow = safeRow,
            gridSize = gridSize,
            blockedCells = blockedCells,
        )

        val ordered = workingItems.sortedWith(
            compareBy({ it.placement.page }, { it.placement.row }, { it.placement.column })
        )
        val existingDragged = ordered.firstOrNull { it.id == activeDraggingItemId }
        val remaining = if (existingDragged != null) {
            ordered.filterNot { it.id == activeDraggingItemId }
        } else {
            ordered.filterNot { it.app.componentKey == draggedApp.componentKey }
        }.toMutableList()

        val draggedItem = existingDragged ?: ResolvedHomeItem(
            app = draggedApp,
            placement = HomeItemPlacement(
                packageName = draggedApp.packageName,
                componentKey = draggedApp.componentKey,
                page = safePage,
                column = safeCol,
                row = safeRow,
                id = activeDraggingItemId,
            ),
        )
        val insertAt = targetLinearIndex.coerceIn(0, remaining.size)
        remaining.add(insertAt, draggedItem)

        val compactedPlacements = LauncherLayoutEngine.compactHomeOnlyPlacements(
            orderedPlacements = remaining.map { it.placement },
            gridSize = gridSize,
            blockedCells = blockedCells,
        )
        return remaining.mapIndexed { idx, item ->
            item.copy(placement = compactedPlacements[idx])
        }
    }

    /**
     * Single Source of Truth update applied immediately whenever the dragged icon hovers over
     * a Home grid cell. Uses widget-aware gap-free [applyAutoArrangeHover] when
     * [isHomeOnly] && [autoArrange], or free-grid rightward cascade [applyHorizontalRightShiftHover]
     * otherwise. Every coordinate in [blockedCells] is treated as an immovable widget obstacle.
     */
    fun applyDragHoverToWorkingItems(
        workingItems: List<ResolvedHomeItem>,
        activeDraggingItemId: String,
        draggedApp: AppInfo,
        targetPage: Int,
        targetColumn: Int,
        targetRow: Int,
        gridSize: HomeGridSize,
        isHomeOnly: Boolean,
        autoArrange: Boolean = false,
        blockedCells: Set<Triple<Int, Int, Int>> = emptySet(),
    ): List<ResolvedHomeItem> {
        if (isHomeOnly && autoArrange) {
            return applyAutoArrangeHover(
                workingItems = workingItems,
                activeDraggingItemId = activeDraggingItemId,
                draggedApp = draggedApp,
                targetPage = targetPage,
                targetColumn = targetColumn,
                targetRow = targetRow,
                gridSize = gridSize,
                blockedCells = blockedCells,
            )
        }
        return applyHorizontalRightShiftHover(
            workingItems = workingItems,
            activeDraggingItemId = activeDraggingItemId,
            draggedApp = draggedApp,
            targetPage = targetPage,
            targetColumn = targetColumn,
            targetRow = targetRow,
            gridSize = gridSize,
            isHomeOnly = isHomeOnly,
            blockedCells = blockedCells,
        )
    }

    /**
     * Convenience helper computing live preview grid-cell deltas `(deltaCol, deltaRow)` for items
     * on [pageIndex] in free-placement (App Drawer) mode when hovering over an occupied cell.
     */
    fun computeFreeGridPreviewDeltas(
        pageIndex: Int,
        homeItems: List<ResolvedHomeItem>,
        dragState: DragState,
        activeDropTarget: DropTarget,
        gridSize: HomeGridSize,
        blockedCells: Set<Triple<Int, Int, Int>> = emptySet(),
    ): Map<String, Pair<Int, Int>> {
        if (!dragState.isDragging) return emptyMap()
        val hoverCell = activeDropTarget as? DropTarget.HomeCell ?: return emptyMap()
        if (hoverCell.page != pageIndex) return emptyMap()
        val draggedApp = dragState.draggedApp ?: return emptyMap()
        val dragId = if (dragState.source == DragSource.HOME) {
            dragState.sourceHomeItem?.id ?: return emptyMap()
        } else {
            "__preview_drag_id__"
        }
        val next = applyDragHoverToWorkingItems(
            workingItems = homeItems,
            activeDraggingItemId = dragId,
            draggedApp = draggedApp,
            targetPage = hoverCell.page,
            targetColumn = hoverCell.column,
            targetRow = hoverCell.row,
            gridSize = gridSize,
            isHomeOnly = false,
            autoArrange = false,
            blockedCells = blockedCells,
        )
        val nextById = next.associateBy { it.id }
        val deltas = HashMap<String, Pair<Int, Int>>()
        for (item in homeItems) {
            if (item.placement.page != pageIndex || item.id == dragId) continue
            val moved = nextById[item.id] ?: continue
            if (moved.placement.page == pageIndex) {
                val dc = moved.placement.column - item.placement.column
                val dr = moved.placement.row - item.placement.row
                if (dc != 0 || dr != 0) deltas[item.id] = dc to dr
            }
        }
        return deltas
    }

    /**
     * Convenience helper computing live preview grid-cell deltas `(deltaCol, deltaRow)` for items
     * on [pageIndex] in Home-Only mode (free-grid or auto-arrange depending on [autoArrange]).
     */
    fun computeHomeOnlyPreviewDeltas(
        pageIndex: Int,
        homeOnlyItems: List<ResolvedHomeItem>,
        dragState: DragState,
        activeDropTarget: DropTarget,
        gridSize: HomeGridSize,
        autoArrange: Boolean = false,
        blockedCells: Set<Triple<Int, Int, Int>> = emptySet(),
    ): Map<String, Pair<Int, Int>> {
        if (!dragState.isDragging) return emptyMap()
        val hoverCell = activeDropTarget as? DropTarget.HomeCell ?: return emptyMap()
        val draggedApp = dragState.draggedApp ?: return emptyMap()
        val dragId = if (dragState.source == DragSource.HOME) {
            dragState.sourceHomeItem?.id ?: return emptyMap()
        } else {
            "__preview_drag_id__"
        }
        val next = applyDragHoverToWorkingItems(
            workingItems = homeOnlyItems,
            activeDraggingItemId = dragId,
            draggedApp = draggedApp,
            targetPage = hoverCell.page,
            targetColumn = hoverCell.column,
            targetRow = hoverCell.row,
            gridSize = gridSize,
            isHomeOnly = true,
            autoArrange = autoArrange,
            blockedCells = blockedCells,
        )
        val nextById = next.associateBy { it.id }
        val deltas = HashMap<String, Pair<Int, Int>>()
        for (item in homeOnlyItems) {
            if (item.placement.page != pageIndex || item.id == dragId) continue
            val moved = nextById[item.id] ?: continue
            if (moved.placement.page == pageIndex) {
                val dc = moved.placement.column - item.placement.column
                val dr = moved.placement.row - item.placement.row
                if (dc != 0 || dr != 0) deltas[item.id] = dc to dr
            }
        }
        return deltas
    }
}

private class CellPositionTracker(
    var page: Int,
    var column: Int,
    var row: Int,
    var offsetXPx: Float,
    var offsetYPx: Float,
)

/**
 * Drives each Home grid icon's position via a direct spring-animated placement offset (zero 1-frame
 * FLIP snap/flicker), strict `alpha = 0f` hiding while this item owns the active drag/landing
 * overlay, and radial neighbor drop-impact bounce ripples.
 */
@Composable
fun Modifier.homeGridItemMotion(
    itemId: String,
    page: Int,
    column: Int,
    row: Int,
    targetOffsetXPx: Float,
    targetOffsetYPx: Float,
    isHiddenForActiveDrag: Boolean,
    dropImpactEvent: HomeDropImpactEvent?,
): Modifier {
    val density = LocalDensity.current

    val animatedX = remember(itemId) { Animatable(targetOffsetXPx) }
    val animatedY = remember(itemId) { Animatable(targetOffsetYPx) }
    val tracker = remember(itemId) {
        CellPositionTracker(
            page = page,
            column = column,
            row = row,
            offsetXPx = targetOffsetXPx,
            offsetYPx = targetOffsetYPx,
        )
    }

    // Track whether a displacement spring is actively gliding so moving icons float above static siblings
    val isGlidingState = remember(itemId) { mutableStateOf(false) }

    LaunchedEffect(
        itemId,
        page,
        column,
        row,
        targetOffsetXPx,
        targetOffsetYPx,
        isHiddenForActiveDrag,
    ) {
        val prevPage = tracker.page
        val prevCol = tracker.column
        val prevRow = tracker.row

        tracker.page = page
        tracker.column = column
        tracker.row = row
        tracker.offsetXPx = targetOffsetXPx
        tracker.offsetYPx = targetOffsetYPx

        val cellChangedOnSamePage = prevPage == page && (prevCol != column || prevRow != row)
        val shouldAnimate = !isHiddenForActiveDrag &&
            (cellChangedOnSamePage || isGlidingState.value)

        if (shouldAnimate &&
            (abs(animatedX.value - targetOffsetXPx) > 0.5f ||
                abs(animatedY.value - targetOffsetYPx) > 0.5f)
        ) {
            isGlidingState.value = true
            val jobX = launch {
                animatedX.animateTo(
                    targetValue = targetOffsetXPx,
                    animationSpec = HomeGridDragPhysics.DisplacementSpring,
                )
            }
            val jobY = launch {
                animatedY.animateTo(
                    targetValue = targetOffsetYPx,
                    animationSpec = HomeGridDragPhysics.DisplacementSpring,
                )
            }
            jobX.join()
            jobY.join()
            isGlidingState.value = false
        } else {
            animatedX.snapTo(targetOffsetXPx)
            animatedY.snapTo(targetOffsetYPx)
            isGlidingState.value = false
        }
    }

    val rippleX = remember(itemId) { Animatable(0f) }
    val rippleY = remember(itemId) { Animatable(0f) }
    val impactScale = remember(itemId) { Animatable(1f) }

    LaunchedEffect(dropImpactEvent?.eventId) {
        val event = dropImpactEvent ?: return@LaunchedEffect
        if (event.page != page) return@LaunchedEffect

        // At the exact moment of post-landing atomic handoff, perform the brief touchdown squish
        // (1.0f -> 0.94f -> 1.0f) on the dropped icon itself so the outward neighbor ripple
        // visually originates from its impact.
        val isDroppedCell = (column == event.targetColumn && row == event.targetRow) ||
            (event.droppedItemId != null && event.droppedItemId == itemId)
        if (isDroppedCell) {
            impactScale.animateTo(
                targetValue = HomeGridDragPhysics.LANDING_SQUASH_SCALE,
                animationSpec = tween(durationMillis = 65, easing = FastOutSlowInEasing),
            )
            impactScale.animateTo(
                targetValue = 1f,
                animationSpec = HomeGridDragPhysics.LandingSettleSpring,
            )
            return@LaunchedEffect
        }

        val impulse = HomeGridDragPhysics.computeNeighborImpactImpulse(
            cellCol = column,
            cellRow = row,
            targetCol = event.targetColumn,
            targetRow = event.targetRow,
        ) ?: return@LaunchedEffect

        val pushXPx = with(density) { impulse.pushXDp.dp.toPx() }
        val pushYPx = with(density) { impulse.pushYDp.dp.toPx() }

        if (impulse.delayMs > 0L) {
            delay(impulse.delayMs)
        }

        launch {
            rippleX.animateTo(
                targetValue = pushXPx,
                animationSpec = tween(durationMillis = 68, easing = FastOutSlowInEasing),
            )
            rippleX.animateTo(
                targetValue = 0f,
                animationSpec = HomeGridDragPhysics.NeighborReturnSpring,
            )
        }
        launch {
            rippleY.animateTo(
                targetValue = pushYPx,
                animationSpec = tween(durationMillis = 68, easing = FastOutSlowInEasing),
            )
            rippleY.animateTo(
                targetValue = 0f,
                animationSpec = HomeGridDragPhysics.NeighborReturnSpring,
            )
        }
        launch {
            impactScale.animateTo(
                targetValue = impulse.pulseScale,
                animationSpec = tween(durationMillis = 68, easing = FastOutSlowInEasing),
            )
            impactScale.animateTo(
                targetValue = 1f,
                animationSpec = HomeGridDragPhysics.NeighborReturnSpring,
            )
        }
    }

    return this
        .zIndex(if (isGlidingState.value) 2f else 1f)
        .offset {
            IntOffset(
                x = if (isHiddenForActiveDrag) targetOffsetXPx.roundToInt() else animatedX.value.roundToInt(),
                y = if (isHiddenForActiveDrag) targetOffsetYPx.roundToInt() else animatedY.value.roundToInt(),
            )
        }
        .graphicsLayer {
            alpha = if (isHiddenForActiveDrag) 0f else 1f
            translationX = rippleX.value
            translationY = rippleY.value
            scaleX = impactScale.value
            scaleY = impactScale.value
        }
}
