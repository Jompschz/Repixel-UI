package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.LauncherLayoutEngine
import com.example.model.AppInfo
import com.example.model.CellItem
import com.example.model.HomeGridLayoutMetrics
import com.example.model.HomeGridSize
import com.example.model.ProcessedAppIcon
import com.example.model.WidgetDragState
import kotlinx.coroutines.launch
import com.example.model.WidgetResizeBounds
import com.example.model.WidgetResizeEdge
import com.example.ui.util.RepixelHaptics
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

private val RESIZE_FRAME_CORNER = 26.dp
private val RESIZE_HANDLE_HIT_SIZE = 48.dp

/**
 * Discrete grid cell rectangle `(col, row, spanX, spanY)` computed during a resize handle drag.
 */
data class SnappedWidgetGridRect(
    val col: Int,
    val row: Int,
    val spanX: Int,
    val spanY: Int,
)

/**
 * Pure discrete cell-snapping calculator for dragging a widget resize handle.
 * Enforces provider [bounds] (`minSpanX/Y`, `maxSpanX/Y`, allowed axes), grid boundaries,
 * and prevents overlapping any cell in [otherWidgetCells] by stepping safely to the furthest
 * non-overlapping discrete cell along the drag direction.
 */
fun computeSnappedResizeRect(
    edge: WidgetResizeEdge,
    startCol: Int,
    startRow: Int,
    startSpanX: Int,
    startSpanY: Int,
    page: Int,
    dragDeltaXPx: Float,
    dragDeltaYPx: Float,
    cellStepXPx: Float,
    cellStepYPx: Float,
    gridSize: HomeGridSize,
    bounds: WidgetResizeBounds,
    otherWidgetCells: Set<Triple<Int, Int, Int>>,
): SnappedWidgetGridRect {
    val safeStart = SnappedWidgetGridRect(
        col = startCol.coerceIn(0, (gridSize.columns - 1).coerceAtLeast(0)),
        row = startRow.coerceIn(0, (gridSize.rows - 1).coerceAtLeast(0)),
        spanX = startSpanX.coerceIn(1, gridSize.columns),
        spanY = startSpanY.coerceIn(1, gridSize.rows),
    )
    if (cellStepXPx <= 0f || cellStepYPx <= 0f) return safeStart

    val deltaCols = (dragDeltaXPx / cellStepXPx).roundToInt()
    val deltaRows = (dragDeltaYPx / cellStepYPx).roundToInt()

    fun fitsWithoutWidgetOverlap(candidate: SnappedWidgetGridRect): Boolean {
        val cells = LauncherLayoutEngine.widgetFootprintCells(
            page = page,
            column = candidate.col,
            row = candidate.row,
            spanX = candidate.spanX,
            spanY = candidate.spanY,
            gridSize = gridSize,
        )
        return cells.none { it in otherWidgetCells }
    }

    val targetCandidate = when (edge) {
        WidgetResizeEdge.RIGHT -> {
            if (!bounds.canResizeHorizontal) return safeStart
            val maxSpan = minOf(bounds.maxSpanX, gridSize.columns - safeStart.col).coerceAtLeast(1)
            val minSpan = bounds.minSpanX.coerceIn(1, maxSpan)
            val desiredSpan = (safeStart.spanX + deltaCols).coerceIn(minSpan, maxSpan)
            safeStart.copy(spanX = desiredSpan)
        }

        WidgetResizeEdge.LEFT -> {
            if (!bounds.canResizeHorizontal) return safeStart
            val rightEdge = (safeStart.col + safeStart.spanX).coerceAtMost(gridSize.columns)
            val maxSpan = minOf(bounds.maxSpanX, rightEdge).coerceAtLeast(1)
            val minSpan = bounds.minSpanX.coerceIn(1, maxSpan)
            val desiredSpan = (safeStart.spanX - deltaCols).coerceIn(minSpan, maxSpan)
            safeStart.copy(col = rightEdge - desiredSpan, spanX = desiredSpan)
        }

        WidgetResizeEdge.BOTTOM -> {
            if (!bounds.canResizeVertical) return safeStart
            val maxSpan = minOf(bounds.maxSpanY, gridSize.rows - safeStart.row).coerceAtLeast(1)
            val minSpan = bounds.minSpanY.coerceIn(1, maxSpan)
            val desiredSpan = (safeStart.spanY + deltaRows).coerceIn(minSpan, maxSpan)
            safeStart.copy(spanY = desiredSpan)
        }

        WidgetResizeEdge.TOP -> {
            if (!bounds.canResizeVertical) return safeStart
            val bottomEdge = (safeStart.row + safeStart.spanY).coerceAtMost(gridSize.rows)
            val maxSpan = minOf(bounds.maxSpanY, bottomEdge).coerceAtLeast(1)
            val minSpan = bounds.minSpanY.coerceIn(1, maxSpan)
            val desiredSpan = (safeStart.spanY - deltaRows).coerceIn(minSpan, maxSpan)
            safeStart.copy(row = bottomEdge - desiredSpan, spanY = desiredSpan)
        }
    }

    if (targetCandidate == safeStart) return safeStart
    if (fitsWithoutWidgetOverlap(targetCandidate)) return targetCandidate

    // Step cell-by-cell from start toward target so expanding stops cleanly at a neighboring widget
    var bestValid = safeStart
    val spanDelta = when (edge) {
        WidgetResizeEdge.LEFT, WidgetResizeEdge.RIGHT -> targetCandidate.spanX - safeStart.spanX
        WidgetResizeEdge.TOP, WidgetResizeEdge.BOTTOM -> targetCandidate.spanY - safeStart.spanY
    }
    val stepDir = spanDelta.sign
    val steps = abs(spanDelta)
    val rightEdge = (safeStart.col + safeStart.spanX).coerceAtMost(gridSize.columns)
    val bottomEdge = (safeStart.row + safeStart.spanY).coerceAtMost(gridSize.rows)
    for (i in 1..steps) {
        val candidate = when (edge) {
            WidgetResizeEdge.RIGHT -> safeStart.copy(spanX = safeStart.spanX + stepDir * i)
            WidgetResizeEdge.LEFT -> {
                val s = safeStart.spanX + stepDir * i
                safeStart.copy(col = rightEdge - s, spanX = s)
            }
            WidgetResizeEdge.BOTTOM -> safeStart.copy(spanY = safeStart.spanY + stepDir * i)
            WidgetResizeEdge.TOP -> {
                val s = safeStart.spanY + stepDir * i
                safeStart.copy(row = bottomEdge - s, spanY = s)
            }
        }
        if (fitsWithoutWidgetOverlap(candidate)) {
            bestValid = candidate
        } else {
            break
        }
    }
    return bestValid
}

/**
 * Pure anchor-clamping helper for widget drag-and-drop over a Home grid page.
 * Ensures `col + spanX <= gridCols` and `row + spanY <= gridRows`.
 */
fun computeWidgetDropAnchor(
    widgetTopLeftInRoot: Offset,
    metrics: HomeGridLayoutMetrics,
    spanX: Int,
    spanY: Int,
    gridSize: HomeGridSize,
): Pair<Int, Int> {
    if (!metrics.isValid) return 0 to 0
    val safeSpanX = spanX.coerceIn(1, gridSize.columns)
    val safeSpanY = spanY.coerceIn(1, gridSize.rows)
    val relX = widgetTopLeftInRoot.x - metrics.gridBoundsInRoot.left
    val relY = widgetTopLeftInRoot.y - metrics.gridBoundsInRoot.top
    val rawCol = (relX / metrics.cellStepXPx).roundToInt()
    val rawRow = (relY / metrics.cellStepYPx).roundToInt()
    val clampedCol = rawCol.coerceIn(0, (gridSize.columns - safeSpanX).coerceAtLeast(0))
    val clampedRow = rawRow.coerceIn(0, (gridSize.rows - safeSpanY).coerceAtLeast(0))
    return clampedCol to clampedRow
}

/**
 * Material 3 Expressive resize frame overlay rendered around a long-pressed [CellItem.Widget].
 *
 * - Displays Monet `primary` / `primaryContainer` outline and tonal pill handles (>= 48.dp touch
 *   targets) ONLY on sides permitted by [resizeBounds] (`RESIZE_HORIZONTAL`, `RESIZE_VERTICAL`,
 *   `RESIZE_BOTH`; zero handles when `RESIZE_NONE`).
 * - Snaps handle drags to discrete grid cells with spring physics while cascading overlapping
 *   app icons via [onPreviewResize] and persisting via [onCommitResize].
 * - Dragging the interior of the frame lifts the widget into drag-and-drop mode via
 *   [onStartWidgetDrag].
 * - Tapping outside the frame or pressing Back cleanly exits resize mode via [onDismiss].
 */
@Composable
fun WidgetResizeFrameOverlay(
    widget: CellItem.Widget,
    gridMetrics: HomeGridLayoutMetrics,
    gridSize: HomeGridSize,
    resizeBounds: WidgetResizeBounds,
    otherWidgetCells: Set<Triple<Int, Int, Int>>,
    onHandleDragStart: () -> Unit,
    onPreviewResize: (col: Int, row: Int, spanX: Int, spanY: Int) -> Unit,
    onCommitResize: (col: Int, row: Int, spanX: Int, spanY: Int) -> Unit,
    onCancelResize: () -> Unit,
    onStartWidgetDrag: (widget: CellItem.Widget, fingerRootPos: Offset, grabOffsetInWidget: Offset) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!gridMetrics.isValid) return

    val density = LocalDensity.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val dismissCd = stringResource(R.string.cd_widget_resize_dismiss)
    val displayLabel = widget.label.ifBlank {
        widget.sourceApp?.label ?: widget.sourcePackageName.substringAfterLast('.')
    }
    val frameCd = stringResource(R.string.cd_widget_resize_frame, displayLabel)

    val currentWidget by rememberUpdatedState(widget)
    val currentBounds by rememberUpdatedState(resizeBounds)
    val currentMetrics by rememberUpdatedState(gridMetrics)
    val currentOtherWidgetCells by rememberUpdatedState(otherWidgetCells)
    val currentOnHandleDragStart by rememberUpdatedState(onHandleDragStart)
    val currentOnPreview by rememberUpdatedState(onPreviewResize)
    val currentOnCommit by rememberUpdatedState(onCommitResize)
    val currentOnCancel by rememberUpdatedState(onCancelResize)
    val currentOnStartDrag by rememberUpdatedState(onStartWidgetDrag)
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    var activeHandle by remember(widget.id) { mutableStateOf<WidgetResizeEdge?>(null) }
    var previewCol by remember(widget.id) { mutableIntStateOf(widget.col) }
    var previewRow by remember(widget.id) { mutableIntStateOf(widget.row) }
    var previewSpanX by remember(widget.id) { mutableIntStateOf(widget.spanX) }
    var previewSpanY by remember(widget.id) { mutableIntStateOf(widget.spanY) }
    var overlayCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    LaunchedEffect(widget.id, widget.col, widget.row, widget.spanX, widget.spanY, activeHandle) {
        if (activeHandle == null) {
            previewCol = widget.col
            previewRow = widget.row
            previewSpanX = widget.spanX
            previewSpanY = widget.spanY
        }
    }

    BackHandler(enabled = true) {
        currentOnDismiss()
    }

    val targetLeftPx = gridMetrics.gridBoundsInRoot.left + gridMetrics.cellStepXPx * previewCol
    val targetTopPx = gridMetrics.gridBoundsInRoot.top + gridMetrics.cellStepYPx * previewRow
    val targetWidthPx = gridMetrics.cellWidthPx * previewSpanX +
        gridMetrics.columnSpacingPx * (previewSpanX - 1).coerceAtLeast(0)
    val targetHeightPx = gridMetrics.rowHeightPx * previewSpanY

    val springSpec = remember {
        spring<Float>(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow,
        )
    }
    val animLeftPx by animateFloatAsState(targetLeftPx, springSpec, label = "resize_left")
    val animTopPx by animateFloatAsState(targetTopPx, springSpec, label = "resize_top")
    val animWidthPx by animateFloatAsState(targetWidthPx, springSpec, label = "resize_width")
    val animHeightPx by animateFloatAsState(targetHeightPx, springSpec, label = "resize_height")

    val frameWidthDp = with(density) { animWidthPx.coerceAtLeast(1f).toDp() }
    val frameHeightDp = with(density) { animHeightPx.coerceAtLeast(1f).toDp() }
    val hitHalfPx = with(density) { (RESIZE_HANDLE_HIT_SIZE / 2).toPx() }
    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer
    val isActivelyResizing = activeHandle != null

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { overlayCoords = it }
            .zIndex(14f),
    ) {
        // Unified tap-outside dismiss layer (sits beneath the frame, handles, and context menu)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = dismissCd }
                .pointerInput(widget.id) {
                    detectTapGestures(onTap = { currentOnDismiss() })
                }
                .testTag("widget_resize_dismiss_backdrop"),
        )

        // Subtle snapped cell preview outline while actively dragging a handle
        if (isActivelyResizing) {
            val snappedWidthDp = with(density) { targetWidthPx.coerceAtLeast(1f).toDp() }
            val snappedHeightDp = with(density) { targetHeightPx.coerceAtLeast(1f).toDp() }
            Box(
                modifier = Modifier
                    .offset { IntOffset(targetLeftPx.roundToInt(), targetTopPx.roundToInt()) }
                    .size(width = snappedWidthDp, height = snappedHeightDp)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(RESIZE_FRAME_CORNER))
                    .background(primaryContainerColor.copy(alpha = 0.22f))
                    .border(
                        width = 1.5.dp,
                        color = primaryColor.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(RESIZE_FRAME_CORNER),
                    )
                    .testTag("widget_resize_preview_outline"),
            )
        }

        // Main Material 3 Expressive resize frame (body drag initiates widget drag-and-drop)
        var frameCoords by remember(widget.id) { mutableStateOf<LayoutCoordinates?>(null) }
        Box(
            modifier = Modifier
                .zIndex(15f)
                .offset { IntOffset(animLeftPx.roundToInt(), animTopPx.roundToInt()) }
                .size(width = frameWidthDp, height = frameHeightDp)
                .onGloballyPositioned { frameCoords = it }
                .padding(2.dp)
                .clip(RoundedCornerShape(RESIZE_FRAME_CORNER))
                .background(
                    if (isActivelyResizing) {
                        primaryContainerColor.copy(alpha = 0.14f)
                    } else {
                        primaryContainerColor.copy(alpha = 0.08f)
                    }
                )
                .border(
                    width = 2.5.dp,
                    color = primaryColor,
                    shape = RoundedCornerShape(RESIZE_FRAME_CORNER),
                )
                .semantics { contentDescription = frameCd }
                .pointerInput(widget.id) {
                    val dragStartThresholdPx = minOf(
                        viewConfiguration.touchSlop,
                        10.dp.toPx(),
                    ).coerceAtLeast(6.dp.toPx())
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (down.isConsumed) return@awaitEachGesture
                        val startLocal = down.position
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break
                            if (change.isConsumed || !change.pressed || change.changedToUpIgnoreConsumed()) {
                                // Consume stationary tap so dismiss backdrop beneath does not receive it
                                if (!change.pressed && !change.isConsumed) {
                                    change.consume()
                                }
                                break
                            }
                            if ((change.position - startLocal).getDistance() >= dragStartThresholdPx) {
                                change.consume()
                                val overlayPos = overlayCoords?.let { root ->
                                    frameCoords?.takeIf { root.isAttached && it.isAttached }?.let { fc ->
                                        root.localPositionOf(fc, change.position)
                                    }
                                } ?: Offset(
                                    x = animLeftPx + change.position.x,
                                    y = animTopPx + change.position.y,
                                )
                                val grabOffset = Offset(
                                    x = (overlayPos.x - animLeftPx).coerceIn(0f, animWidthPx.coerceAtLeast(1f)),
                                    y = (overlayPos.y - animTopPx).coerceIn(0f, animHeightPx.coerceAtLeast(1f)),
                                )
                                currentOnStartDrag(
                                    currentWidget.copy(
                                        col = previewCol,
                                        row = previewRow,
                                        spanX = previewSpanX,
                                        spanY = previewSpanY,
                                    ),
                                    overlayPos,
                                    grabOffset,
                                )
                                break
                            }
                        }
                    }
                }
                .testTag("widget_resize_frame"),
        )

        // Render tonal pill handles ONLY for sides enabled by AppWidgetProviderInfo.resizeMode
        val handles = buildList {
            if (resizeBounds.canResizeHorizontal) {
                add(WidgetResizeEdge.LEFT)
                add(WidgetResizeEdge.RIGHT)
            }
            if (resizeBounds.canResizeVertical) {
                add(WidgetResizeEdge.TOP)
                add(WidgetResizeEdge.BOTTOM)
            }
        }

        handles.forEach { edge ->
            val handleCenterX = when (edge) {
                WidgetResizeEdge.LEFT -> animLeftPx
                WidgetResizeEdge.RIGHT -> animLeftPx + animWidthPx
                WidgetResizeEdge.TOP, WidgetResizeEdge.BOTTOM -> animLeftPx + animWidthPx / 2f
            }
            val handleCenterY = when (edge) {
                WidgetResizeEdge.TOP -> animTopPx
                WidgetResizeEdge.BOTTOM -> animTopPx + animHeightPx
                WidgetResizeEdge.LEFT, WidgetResizeEdge.RIGHT -> animTopPx + animHeightPx / 2f
            }
            val isHorizontalPill = edge == WidgetResizeEdge.TOP || edge == WidgetResizeEdge.BOTTOM
            val isPressed = activeHandle == edge
            val pillScale by animateFloatAsState(
                targetValue = if (isPressed) 1.22f else 1f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                label = "handle_scale_${edge.name}",
            )
            val handleCd = when (edge) {
                WidgetResizeEdge.LEFT -> stringResource(R.string.cd_widget_resize_handle_left)
                WidgetResizeEdge.RIGHT -> stringResource(R.string.cd_widget_resize_handle_right)
                WidgetResizeEdge.TOP -> stringResource(R.string.cd_widget_resize_handle_top)
                WidgetResizeEdge.BOTTOM -> stringResource(R.string.cd_widget_resize_handle_bottom)
            }
            val handleTag = when (edge) {
                WidgetResizeEdge.LEFT -> "widget_resize_handle_left"
                WidgetResizeEdge.RIGHT -> "widget_resize_handle_right"
                WidgetResizeEdge.TOP -> "widget_resize_handle_top"
                WidgetResizeEdge.BOTTOM -> "widget_resize_handle_bottom"
            }

            var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

            Box(
                modifier = Modifier
                    .zIndex(15.5f)
                    .offset {
                        IntOffset(
                            x = (handleCenterX - hitHalfPx).roundToInt(),
                            y = (handleCenterY - hitHalfPx).roundToInt(),
                        )
                    }
                    .size(RESIZE_HANDLE_HIT_SIZE)
                    .onGloballyPositioned { handleCoords = it }
                    .semantics { contentDescription = handleCd }
                    .pointerInput(widget.id, edge, gridSize) {
                        fun pointerInOverlay(localPos: Offset): Offset? {
                            val root = overlayCoords ?: return null
                            val child = handleCoords ?: return null
                            if (!root.isAttached || !child.isAttached) return null
                            return root.localPositionOf(child, localPos)
                        }

                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startCol = previewCol
                            val startRow = previewRow
                            val startSpanX = previewSpanX
                            val startSpanY = previewSpanY
                            val startPointerInOverlay = pointerInOverlay(down.position)
                            val startLocalPos = down.position
                            var accumDx = 0f
                            var accumDy = 0f
                            var dragStarted = false
                            var lastSnapped = SnappedWidgetGridRect(startCol, startRow, startSpanX, startSpanY)
                            var completed = false

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                        ?: break

                                    if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                                        if (dragStarted) {
                                            change.consume()
                                            val committedRect = lastSnapped
                                            previewCol = committedRect.col
                                            previewRow = committedRect.row
                                            previewSpanX = committedRect.spanX
                                            previewSpanY = committedRect.spanY
                                            activeHandle = null
                                            currentOnCommit(
                                                committedRect.col,
                                                committedRect.row,
                                                committedRect.spanX,
                                                committedRect.spanY,
                                            )
                                        }
                                        completed = true
                                        break
                                    }

                                    val currentOverlay = if (startPointerInOverlay != null) {
                                        pointerInOverlay(change.position)
                                    } else {
                                        null
                                    }
                                    val totalDx: Float
                                    val totalDy: Float
                                    if (startPointerInOverlay != null && currentOverlay != null) {
                                        totalDx = currentOverlay.x - startPointerInOverlay.x
                                        totalDy = currentOverlay.y - startPointerInOverlay.y
                                    } else {
                                        val delta = change.positionChange()
                                        accumDx += delta.x
                                        accumDy += delta.y
                                        totalDx = accumDx
                                        totalDy = accumDy
                                    }

                                    if (!dragStarted) {
                                        val dist = if (startPointerInOverlay != null && currentOverlay != null) {
                                            Offset(totalDx, totalDy).getDistance()
                                        } else {
                                            (change.position - startLocalPos).getDistance()
                                        }
                                        if (dist >= viewConfiguration.touchSlop) {
                                            dragStarted = true
                                            activeHandle = edge
                                            RepixelHaptics.performSubtleTick(view, haptic)
                                            currentOnHandleDragStart()
                                        }
                                    }

                                    if (dragStarted) {
                                        change.consume()
                                        val snapped = computeSnappedResizeRect(
                                            edge = edge,
                                            startCol = startCol,
                                            startRow = startRow,
                                            startSpanX = startSpanX,
                                            startSpanY = startSpanY,
                                            page = currentWidget.page,
                                            dragDeltaXPx = totalDx,
                                            dragDeltaYPx = totalDy,
                                            cellStepXPx = currentMetrics.cellStepXPx,
                                            cellStepYPx = currentMetrics.cellStepYPx,
                                            gridSize = gridSize,
                                            bounds = currentBounds,
                                            otherWidgetCells = currentOtherWidgetCells,
                                        )
                                        if (snapped != lastSnapped) {
                                            lastSnapped = snapped
                                            previewCol = snapped.col
                                            previewRow = snapped.row
                                            previewSpanX = snapped.spanX
                                            previewSpanY = snapped.spanY
                                            RepixelHaptics.performSubtleTick(view, haptic)
                                            currentOnPreview(snapped.col, snapped.row, snapped.spanX, snapped.spanY)
                                        }
                                    }
                                }
                            } finally {
                                if (!completed && dragStarted) {
                                    activeHandle = null
                                    previewCol = currentWidget.col
                                    previewRow = currentWidget.row
                                    previewSpanX = currentWidget.spanX
                                    previewSpanY = currentWidget.spanY
                                    currentOnCancel()
                                }
                            }
                        }
                    }
                    .testTag(handleTag),
                contentAlignment = Alignment.Center,
            ) {
                // Material 3 Expressive tonal pill drag handle inside 48.dp hit target
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = pillScale
                            scaleY = pillScale
                        }
                        .size(
                            width = if (isHorizontalPill) 30.dp else 8.dp,
                            height = if (isHorizontalPill) 8.dp else 30.dp,
                        )
                        .clip(CircleShape)
                        .background(if (isPressed) primaryColor else primaryContainerColor)
                        .border(
                            width = 2.dp,
                            color = primaryColor,
                            shape = CircleShape,
                        ),
                )
            }
        }
    }
}

/**
 * Translucent, grid-bound target footprint indicator rendered strictly beneath app icons inside
 * the active Home page grid during widget drag-and-drop.
 */
@Composable
fun WidgetGridTargetFootprint(
    spanX: Int,
    spanY: Int,
    previewCol: Int,
    previewRow: Int,
    isDropValid: Boolean,
    cellWidth: Dp,
    columnSpacing: Dp,
    rowHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val safeSpanX = spanX.coerceAtLeast(1)
    val safeSpanY = spanY.coerceAtLeast(1)
    val widthDp = (cellWidth * safeSpanX + columnSpacing * (safeSpanX - 1)).coerceAtLeast(48.dp)
    val heightDp = (rowHeight * safeSpanY).coerceAtLeast(48.dp)
    val cellStepXPx = with(density) { (cellWidth + columnSpacing).toPx() }
    val cellStepYPx = with(density) { rowHeight.toPx() }
    val targetLeftPx = cellStepXPx * previewCol
    val targetTopPx = cellStepYPx * previewRow

    val springSpec = remember {
        spring<Float>(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium)
    }
    val animSnapLeftPx by animateFloatAsState(targetLeftPx, springSpec, label = "widget_grid_snap_x")
    val animSnapTopPx by animateFloatAsState(targetTopPx, springSpec, label = "widget_grid_snap_y")

    val outlineFill = if (isDropValid) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f)
    } else {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.24f)
    }

    Box(
        modifier = modifier
            .offset { IntOffset(animSnapLeftPx.roundToInt(), animSnapTopPx.roundToInt()) }
            .size(width = widthDp, height = heightDp)
            .padding(4.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(outlineFill)
            .semantics {
                stateDescription = if (isDropValid) "valid" else "invalid"
            }
            .testTag("widget_drag_footprint_preview"),
    )
}

/**
 * Transient spring-landing state used after releasing a dragged [CellItem.Widget] so the floating
 * overlay settles smoothly from its release coordinates into the snapped destination grid cell.
 */
data class WidgetLandingOverlayState(
    val widget: CellItem.Widget,
    val startTopLeftPx: Offset,
    val targetTopLeftPx: Offset,
    val snapshotBitmap: ImageBitmap? = null,
)

/**
 * Floating drag & spring-landing preview rendered in the root container while dragging a
 * [CellItem.Widget]. Tracks [fingerPositionProvider] strictly inside `.offset { ... }` at 120Hz
 * with zero grid recomposition, lifts subtly on grab (`scale = 1.03f`, `alpha = 0.92f`, soft
 * elevation shadow, zero borders), and springs cleanly into the destination cell upon release.
 */
@Composable
fun WidgetDragPreviewOverlay(
    dragState: WidgetDragState,
    gridMetrics: HomeGridLayoutMetrics,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    fingerPositionProvider: (() -> Offset)? = null,
    snapshotBitmap: ImageBitmap? = null,
    landingState: WidgetLandingOverlayState? = null,
    onLandingComplete: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isActivelyDragging = dragState.isDragging && dragState.draggedWidget != null
    val widget = if (isActivelyDragging) dragState.draggedWidget else landingState?.widget
    if (widget == null || !gridMetrics.isValid) return

    val density = LocalDensity.current
    val currentOnLandingComplete by rememberUpdatedState(onLandingComplete)
    val widthPx = gridMetrics.cellWidthPx * widget.spanX +
        gridMetrics.columnSpacingPx * (widget.spanX - 1).coerceAtLeast(0)
    val heightPx = gridMetrics.rowHeightPx * widget.spanY
    val widthDp = with(density) { widthPx.coerceAtLeast(48f).toDp() }
    val heightDp = with(density) { heightPx.coerceAtLeast(48f).toDp() }

    val grabOffset = dragState.pointerGrabOffsetInWidget
    val fallbackFingerPos = dragState.fingerPosition
    val activeSnapshot = if (isActivelyDragging) snapshotBitmap else landingState?.snapshotBitmap

    val landingX = remember(landingState) {
        Animatable(landingState?.startTopLeftPx?.x ?: 0f)
    }
    val landingY = remember(landingState) {
        Animatable(landingState?.startTopLeftPx?.y ?: 0f)
    }
    LaunchedEffect(landingState) {
        val landing = landingState ?: return@LaunchedEffect
        landingX.snapTo(landing.startTopLeftPx.x)
        landingY.snapTo(landing.startTopLeftPx.y)
        val landingSpring = spring<Float>(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow,
        )
        val jobX = launch { landingX.animateTo(landing.targetTopLeftPx.x, landingSpring) }
        val jobY = launch { landingY.animateTo(landing.targetTopLeftPx.y, landingSpring) }
        jobX.join()
        jobY.join()
        currentOnLandingComplete()
    }

    var hasLifted by remember(widget.id) { mutableStateOf(false) }
    LaunchedEffect(widget.id) {
        hasLifted = true
    }
    val liftActive = isActivelyDragging && hasLifted
    val animScale by animateFloatAsState(
        targetValue = if (liftActive) 1.03f else 1.0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "widget_drag_scale",
    )
    val animAlpha by animateFloatAsState(
        targetValue = if (liftActive) 0.92f else 1.0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
        label = "widget_drag_alpha",
    )
    val maxShadowPx = with(density) { 14.dp.toPx() }
    val animShadowPx by animateFloatAsState(
        targetValue = if (liftActive) maxShadowPx else 0f,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium),
        label = "widget_drag_shadow",
    )

    val displayLabel = widget.label.ifBlank {
        widget.sourceApp?.label ?: widget.sourcePackageName.substringAfterLast('.')
    }
    val cachedIcon = widget.sourceApp?.let { getCachedIcon(it) }
    val isDropValid = if (isActivelyDragging) dragState.isDropValid else true
    val ghostContainerColor = if (isDropValid) {
        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.86f)
    } else {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.78f)
    }
    val contentColor = MaterialTheme.colorScheme.onSurface
    val cardShape = RoundedCornerShape(24.dp)

    // Occupy strictly the dragged widget footprint without a fullscreen backdrop wrapper.
    // Reading fingerPositionProvider strictly inside offset { ... } keeps 120Hz motion
    // completely in the placement phase with zero recomposition of the Home grid.
    Box(
        modifier = modifier
            .zIndex(22f)
            .offset {
                if (isActivelyDragging) {
                    val fingerPos = fingerPositionProvider?.invoke() ?: fallbackFingerPos
                    IntOffset(
                        x = (fingerPos.x - grabOffset.x).roundToInt(),
                        y = (fingerPos.y - grabOffset.y).roundToInt(),
                    )
                } else {
                    IntOffset(
                        x = landingX.value.roundToInt(),
                        y = landingY.value.roundToInt(),
                    )
                }
            }
            .size(width = widthDp, height = heightDp)
            .padding(4.dp)
            .graphicsLayer {
                scaleX = animScale
                scaleY = animScale
                alpha = animAlpha
                shadowElevation = animShadowPx
                shape = cardShape
                clip = true
            }
            .background(if (activeSnapshot != null) MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.16f) else ghostContainerColor)
            .testTag("widget_drag_ghost"),
    ) {
        if (activeSnapshot != null) {
            Image(
                bitmap = activeSnapshot,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
            if (!isDropValid) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f)),
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.Start,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (cachedIcon != null) {
                        Image(
                            bitmap = cachedIcon.bitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Widgets,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Text(
                        text = displayLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = stringResource(
                            R.string.widget_picker_span_badge,
                            widget.spanX,
                            widget.spanY,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}
