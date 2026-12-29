package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.util.HapticsHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive

enum class DragEdgeZone {
    NONE,
    LEFT,
    RIGHT,
}

const val EDGE_DROP_ZONE_HOVER_DELAY_MS = 450L
val EDGE_DROP_ZONE_WIDTH = 28.dp

/**
 * Pure hit-test helper for left/right edge drop zones during icon dragging.
 */
fun detectHoveredEdgeZone(
    fingerPosition: Offset,
    containerBounds: Rect,
    edgeWidthPx: Float,
    canNavigateLeft: Boolean,
    canNavigateRight: Boolean,
): DragEdgeZone {
    if (containerBounds.width <= 0f || containerBounds.height <= 0f || edgeWidthPx <= 0f) {
        return DragEdgeZone.NONE
    }
    if (fingerPosition.y < containerBounds.top || fingerPosition.y > containerBounds.bottom) {
        return DragEdgeZone.NONE
    }
    val leftLimit = containerBounds.left + edgeWidthPx
    val rightStart = containerBounds.right - edgeWidthPx
    return when {
        canNavigateLeft && fingerPosition.x <= leftLimit -> DragEdgeZone.LEFT
        canNavigateRight && fingerPosition.x >= rightStart -> DragEdgeZone.RIGHT
        else -> DragEdgeZone.NONE
    }
}

/**
 * Subtle left/right vertical guides shown exclusively while dragging a Home or Dock icon.
 * Holding the dragged icon inside a side strip for [EDGE_DROP_ZONE_HOVER_DELAY_MS] smoothly
 * advances the [pagerState] (creating at most one trailing empty page per drag session) and
 * emits a subtle haptic tick.
 */
@Composable
fun EdgeDropZonesOverlay(
    isDragging: Boolean,
    fingerPosition: Offset = Offset.Zero,
    pagerState: PagerState,
    displayPageCount: Int,
    hasCreatedNewPageThisDrag: Boolean,
    rootCoordinates: () -> LayoutCoordinates?,
    onRequestCreateNewPage: () -> Unit,
    fingerPositionProvider: (() -> Offset)? = null,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val edgeWidthPx = with(density) { EDGE_DROP_ZONE_WIDTH.toPx() }
    var containerBounds by remember { mutableStateOf(Rect.Zero) }

    val canNavigateLeft = isDragging && pagerState.currentPage > 0
    val canCreateNewPage = !hasCreatedNewPageThisDrag
    val canNavigateRight = isDragging && (
        pagerState.currentPage < displayPageCount - 1 || canCreateNewPage
    )

    val currentFingerPosition by rememberUpdatedState(fingerPosition)
    val currentFingerPositionProvider by rememberUpdatedState(fingerPositionProvider)
    val hoveredEdge by remember(
        isDragging,
        containerBounds,
        edgeWidthPx,
        canNavigateLeft,
        canNavigateRight,
    ) {
        derivedStateOf {
            if (!isDragging) {
                DragEdgeZone.NONE
            } else {
                val activeFinger = currentFingerPositionProvider?.invoke() ?: currentFingerPosition
                detectHoveredEdgeZone(
                    fingerPosition = activeFinger,
                    containerBounds = containerBounds,
                    edgeWidthPx = edgeWidthPx,
                    canNavigateLeft = canNavigateLeft,
                    canNavigateRight = canNavigateRight,
                )
            }
        }
    }

    val currentPageState by rememberUpdatedState(pagerState.currentPage)
    val currentPageCountState by rememberUpdatedState(displayPageCount)
    val currentCanCreateNewPage by rememberUpdatedState(canCreateNewPage)
    val currentOnRequestCreateNewPage by rememberUpdatedState(onRequestCreateNewPage)

    LaunchedEffect(isDragging, hoveredEdge) {
        if (!isDragging || hoveredEdge == DragEdgeZone.NONE) return@LaunchedEffect
        while (isActive) {
            delay(EDGE_DROP_ZONE_HOVER_DELAY_MS)
            val current = currentPageState
            val count = currentPageCountState
            when (hoveredEdge) {
                DragEdgeZone.LEFT -> {
                    if (current > 0) {
                        HapticsHelper.playSubtleTick(view, haptic)
                        pagerState.animateScrollToPage(current - 1)
                    } else {
                        break
                    }
                }

                DragEdgeZone.RIGHT -> {
                    if (current < count - 1) {
                        HapticsHelper.playSubtleTick(view, haptic)
                        pagerState.animateScrollToPage(current + 1)
                    } else if (currentCanCreateNewPage) {
                        val targetNewPage = count
                        currentOnRequestCreateNewPage()
                        snapshotFlow { pagerState.pageCount }
                            .first { it > targetNewPage }
                        HapticsHelper.playSubtleTick(view, haptic)
                        pagerState.animateScrollToPage(targetNewPage)
                        break
                    } else {
                        break
                    }
                }

                DragEdgeZone.NONE -> break
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                containerBounds = coords.relativeBoundsTo(rootCoordinates())
            },
    ) {
        EdgeDropZoneStrip(
            side = DragEdgeZone.LEFT,
            visible = canNavigateLeft,
            isHovered = hoveredEdge == DragEdgeZone.LEFT,
        )
        EdgeDropZoneStrip(
            side = DragEdgeZone.RIGHT,
            visible = canNavigateRight,
            isHovered = hoveredEdge == DragEdgeZone.RIGHT,
        )
    }
}

@Composable
private fun BoxScope.EdgeDropZoneStrip(
    side: DragEdgeZone,
    visible: Boolean,
    isHovered: Boolean,
) {
    val isLeft = side == DragEdgeZone.LEFT
    val primary = MaterialTheme.colorScheme.primary
    val backgroundColor by animateColorAsState(
        targetValue = if (isHovered) primary.copy(alpha = 0.24f) else primary.copy(alpha = 0.10f),
        animationSpec = tween(150),
        label = "edge_zone_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isHovered) primary.copy(alpha = 0.85f) else primary.copy(alpha = 0.35f),
        animationSpec = tween(150),
        label = "edge_zone_border",
    )
    val handleColor by animateColorAsState(
        targetValue = if (isHovered) primary.copy(alpha = 0.95f) else primary.copy(alpha = 0.55f),
        animationSpec = tween(150),
        label = "edge_zone_handle",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isHovered) 1.5.dp else 1.dp,
        animationSpec = tween(150),
        label = "edge_zone_border_width",
    )
    val shape = if (isLeft) {
        RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp)
    } else {
        RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp)
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(140)),
        exit = fadeOut(animationSpec = tween(120)),
        modifier = Modifier
            .align(if (isLeft) Alignment.CenterStart else Alignment.CenterEnd)
            .fillMaxHeight(),
    ) {
        Box(
            modifier = Modifier
                .width(EDGE_DROP_ZONE_WIDTH)
                .fillMaxHeight()
                .padding(vertical = 12.dp)
                .clip(shape)
                .background(backgroundColor)
                .border(width = borderWidth, color = borderColor, shape = shape)
                .testTag(if (isLeft) "edge_drop_zone_left" else "edge_drop_zone_right"),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight(if (isHovered) 0.42f else 0.24f)
                    .clip(CircleShape)
                    .background(handleColor),
            )
        }
    }
}
