package com.example.ui.components

import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.graphics.graphicsLayer
import com.example.R
import com.example.model.AppInfo
import com.example.model.CellItem
import com.example.model.ProcessedAppIcon
import com.example.ui.util.AppDebugLog
import com.example.ui.util.RepixelHaptics
import com.example.widgets.RepixelAppWidgetHostView
import com.example.widgets.RepixelWidgetHost
import kotlin.math.roundToInt

private val WIDGET_CORNER_RADIUS = 24.dp
private val WIDGET_OUTER_PADDING = 4.dp

private class WidgetCoordsHolder(
    var coords: LayoutCoordinates? = null,
    var boundsInRoot: Rect = Rect.Zero,
)

/**
 * Renders a placed [CellItem.Widget] inside the Home grid using an [AndroidView] backed by
 * [RepixelWidgetHost].
 *
 * Guarantees:
 * - [AndroidView] always uses `Modifier.fillMaxSize()` and its hosted [RepixelAppWidgetHostView]
 *   receives explicit `MATCH_PARENT × MATCH_PARENT` [ViewGroup.LayoutParams].
 * - `updateWidgetSize()` is ONLY invoked once real positive (`> 0 dp`) inner bounds exist.
 * - Falls back cleanly to a lightweight Material 3 Expressive card if `providerInfo` is null,
 *   `widgetHost` is null, or `createView()` fails/produces an empty view, while keeping
 *   long-press "Become icon" accessible at all times.
 */
@Composable
fun WidgetGridHostCell(
    widget: CellItem.Widget,
    widthDp: Dp,
    heightDp: Dp,
    widgetHost: RepixelWidgetHost?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    rootCoordinates: () -> LayoutCoordinates?,
    onShowWidgetContextMenu: (CellItem.Widget, Rect) -> Unit,
    onRebindWidget: (CellItem.Widget) -> Unit = {},
    isDragging: Boolean = false,
    isDropValid: Boolean = true,
    onStartWidgetDrag: (CellItem.Widget, Offset, Offset) -> Unit = { _, _, _ -> },
    onMoveWidgetDrag: (Offset) -> Unit = {},
    onEndWidgetDrag: (Offset) -> Unit = {},
    onCancelWidgetDrag: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val currentWidget by rememberUpdatedState(widget)
    val currentRootCoordinates by rememberUpdatedState(rootCoordinates)
    val currentOnShowMenu by rememberUpdatedState(onShowWidgetContextMenu)
    val currentOnRebind by rememberUpdatedState(onRebindWidget)
    val currentOnStartDrag by rememberUpdatedState(onStartWidgetDrag)
    val currentOnMoveDrag by rememberUpdatedState(onMoveWidgetDrag)
    val currentOnEndDrag by rememberUpdatedState(onEndWidgetDrag)
    val currentOnCancelDrag by rememberUpdatedState(onCancelWidgetDrag)
    val currentIsDragging by rememberUpdatedState(isDragging)
    val coordsHolder = remember(widget.id) { WidgetCoordsHolder() }
    var isLongPressLocked by remember(widget.id) { mutableStateOf(false) }

    fun rawScreenToRootOffset(rawX: Float, rawY: Float): Offset {
        val loc = IntArray(2)
        view.getLocationOnScreen(loc)
        return Offset(rawX - loc[0].toFloat(), rawY - loc[1].toFloat())
    }

    val innerWidthDpInt = (widthDp - WIDGET_OUTER_PADDING * 2).value.roundToInt()
    val innerHeightDpInt = (heightDp - WIDGET_OUTER_PADDING * 2).value.roundToInt()
    val displayLabel = widget.label.ifBlank {
        widget.sourceApp?.label ?: widget.sourcePackageName.substringAfterLast('.')
    }
    val widgetCd = stringResource(R.string.cd_widget_container, displayLabel)

    val resolvedProviderInfo = remember(
        widget.appWidgetId,
        widget.providerInfo,
        widgetHost,
    ) {
        widget.providerInfo ?: widgetHost?.getBoundProviderInfo(widget.appWidgetId)
    }

    var activeHostView by remember(widget.appWidgetId, resolvedProviderInfo, widgetHost) {
        mutableStateOf<RepixelAppWidgetHostView?>(null)
    }
    var createFailed by remember(widget.appWidgetId, resolvedProviderInfo, widgetHost) {
        mutableStateOf(false)
    }
    var liveChildCount by remember(widget.appWidgetId, resolvedProviderInfo, widgetHost) {
        mutableIntStateOf(0)
    }

    LaunchedEffect(widget.appWidgetId, resolvedProviderInfo, widgetHost, innerWidthDpInt, innerHeightDpInt) {
        val msg = "WidgetGridHostCell state id=${widget.appWidgetId} " +
            "provider=${resolvedProviderInfo?.provider?.flattenToShortString()} " +
            "hostNonNull=${widgetHost != null} isListening=${widgetHost?.isListening == true} " +
            "innerDp=${innerWidthDpInt}x${innerHeightDpInt} " +
            "hostViewChildCount=${activeHostView?.childCount ?: -1} " +
            "measured=${activeHostView?.measuredWidth ?: 0}x${activeHostView?.measuredHeight ?: 0}"
        Log.d(RepixelWidgetHost.LOG_TAG, msg)
        AppDebugLog.log(RepixelWidgetHost.LOG_TAG, msg)
    }

    LaunchedEffect(activeHostView, widgetHost, innerWidthDpInt, innerHeightDpInt) {
        val host = widgetHost ?: return@LaunchedEffect
        val hostView = activeHostView ?: return@LaunchedEffect
        if (innerWidthDpInt > 0 && innerHeightDpInt > 0) {
            host.updateWidgetSize(
                hostView = hostView,
                widthDp = innerWidthDpInt,
                heightDp = innerHeightDpInt,
            )
            liveChildCount = hostView.childCount
        }
    }

    val host = widgetHost
    val provider = resolvedProviderInfo
    val canAttemptLiveHost = host != null && provider != null && !createFailed

    Box(
        modifier = modifier
            .padding(WIDGET_OUTER_PADDING)
            .onGloballyPositioned { coords ->
                coordsHolder.coords = coords
                coordsHolder.boundsInRoot = coords.relativeBoundsTo(currentRootCoordinates())
            }
            .pointerInput(widget.id, canAttemptLiveHost) {
                val touchSlop = viewConfiguration.touchSlop
                val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis
                val dragStartThresholdPx = minOf(
                    touchSlop,
                    10.dp.toPx(),
                ).coerceAtLeast(6.dp.toPx())

                if (!canAttemptLiveHost) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (down.isConsumed) return@awaitEachGesture
                        val downPosition = down.position
                        val downRootPosition = coordsHolder.coords?.relativeOffsetTo(
                            currentRootCoordinates(),
                            downPosition,
                        )
                        var liftedWithinTimeout = false
                        var movedOrCancelledEarly = false
                        var lastLocalPosition = downPosition

                        val earlyOutcome = withTimeoutOrNull(longPressTimeoutMs) {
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
                                val localDist = (change.position - downPosition).getDistance()
                                if (localDist >= touchSlop) {
                                    movedOrCancelledEarly = true
                                    return@withTimeoutOrNull true
                                }
                                val currentRootPos = coordsHolder.coords?.relativeOffsetTo(
                                    currentRootCoordinates(),
                                    change.position,
                                )
                                val rootDist = if (downRootPosition != null && currentRootPos != null) {
                                    (currentRootPos - downRootPosition).getDistance()
                                } else {
                                    0f
                                }
                                if (rootDist >= touchSlop) {
                                    movedOrCancelledEarly = true
                                    return@withTimeoutOrNull true
                                }
                            }
                            @Suppress("UNREACHABLE_CODE")
                            true
                        }

                        if (earlyOutcome == true) {
                            if (liftedWithinTimeout && !movedOrCancelledEarly && resolvedProviderInfo == null) {
                                currentOnRebind(currentWidget)
                            }
                            return@awaitEachGesture
                        }

                        val settledRootPos = coordsHolder.coords?.relativeOffsetTo(
                            currentRootCoordinates(),
                            lastLocalPosition,
                        )
                        if (downRootPosition != null &&
                            settledRootPos != null &&
                            (settledRootPos - downRootPosition).getDistance() >= touchSlop
                        ) {
                            return@awaitEachGesture
                        }

                        RepixelHaptics.performLongPress(view, haptic)
                        val anchor = coordsHolder.coords?.relativeBoundsTo(currentRootCoordinates())
                            ?.takeIf { it != Rect.Zero }
                            ?: coordsHolder.boundsInRoot
                        currentOnShowMenu(currentWidget, anchor)

                        val postMenuAnchorLocal = lastLocalPosition
                        val postMenuAnchorRoot = settledRootPos
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) {
                                change?.consume()
                                break
                            }
                            change.consume()

                            val localMoved = (change.position - postMenuAnchorLocal).getDistance()
                            val currentRootPos = coordsHolder.coords?.relativeOffsetTo(
                                currentRootCoordinates(),
                                change.position,
                            )
                            val rootMoved = if (postMenuAnchorRoot != null && currentRootPos != null) {
                                (currentRootPos - postMenuAnchorRoot).getDistance()
                            } else {
                                0f
                            }
                            if (maxOf(localMoved, rootMoved) > dragStartThresholdPx) {
                                val rootPos = currentRootPos ?: if (anchor != Rect.Zero) {
                                    Offset(anchor.left + change.position.x, anchor.top + change.position.y)
                                } else {
                                    change.position
                                }
                                val grabOffset = when {
                                    anchor != Rect.Zero && postMenuAnchorRoot != null -> Offset(
                                        x = (postMenuAnchorRoot.x - anchor.left).coerceIn(0f, anchor.width),
                                        y = (postMenuAnchorRoot.y - anchor.top).coerceIn(0f, anchor.height),
                                    )
                                    anchor != Rect.Zero -> Offset(
                                        x = postMenuAnchorLocal.x.coerceIn(0f, anchor.width),
                                        y = postMenuAnchorLocal.y.coerceIn(0f, anchor.height),
                                    )
                                    else -> Offset(
                                        x = postMenuAnchorLocal.x.coerceAtLeast(0f),
                                        y = postMenuAnchorLocal.y.coerceAtLeast(0f),
                                    )
                                }
                                currentOnStartDrag(currentWidget, rootPos, grabOffset)
                                break
                            }
                        }
                    }
                } else {
                    awaitEachGesture {
                        val down = awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Initial,
                        )
                        var lastLocal = down.position
                        var lastRoot = coordsHolder.coords?.relativeOffsetTo(
                            currentRootCoordinates(),
                            down.position,
                        )
                        var anchorLocal: Offset? = null
                        var anchorRoot: Offset? = null
                        var dragStarted = false
                        try {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                if (change == null || !change.pressed) {
                                    if (isLongPressLocked && !dragStarted) {
                                        change?.consume()
                                    }
                                    break
                                }
                                val currentRoot = coordsHolder.coords?.relativeOffsetTo(
                                    currentRootCoordinates(),
                                    change.position,
                                )
                                if (isLongPressLocked && !dragStarted) {
                                    change.consume()
                                    val resolvedAnchorLocal = anchorLocal ?: lastLocal.also { anchorLocal = it }
                                    val resolvedAnchorRoot = anchorRoot ?: (lastRoot ?: currentRoot).also { anchorRoot = it }
                                    val localMoved = (change.position - resolvedAnchorLocal).getDistance()
                                    val rootMoved = if (resolvedAnchorRoot != null && currentRoot != null) {
                                        (currentRoot - resolvedAnchorRoot).getDistance()
                                    } else {
                                        0f
                                    }
                                    if (maxOf(localMoved, rootMoved) > dragStartThresholdPx) {
                                        dragStarted = true
                                        isLongPressLocked = false
                                        val bounds = coordsHolder.boundsInRoot
                                        val rootPos = currentRoot ?: if (bounds != Rect.Zero) {
                                            Offset(bounds.left + change.position.x, bounds.top + change.position.y)
                                        } else {
                                            change.position
                                        }
                                        val preDragRoot = resolvedAnchorRoot ?: lastRoot
                                        val grabOffset = when {
                                            bounds != Rect.Zero && preDragRoot != null -> Offset(
                                                x = (preDragRoot.x - bounds.left).coerceIn(0f, bounds.width),
                                                y = (preDragRoot.y - bounds.top).coerceIn(0f, bounds.height),
                                            )
                                            bounds != Rect.Zero -> Offset(
                                                x = resolvedAnchorLocal.x.coerceIn(0f, bounds.width),
                                                y = resolvedAnchorLocal.y.coerceIn(0f, bounds.height),
                                            )
                                            else -> Offset(
                                                x = resolvedAnchorLocal.x.coerceAtLeast(0f),
                                                y = resolvedAnchorLocal.y.coerceAtLeast(0f),
                                            )
                                        }
                                        currentOnStartDrag(currentWidget, rootPos, grabOffset)
                                        break
                                    }
                                } else {
                                    lastLocal = change.position
                                    if (currentRoot != null) {
                                        lastRoot = currentRoot
                                    }
                                }
                            }
                        } finally {
                            isLongPressLocked = false
                        }
                    }
                }
            }
            .clip(RoundedCornerShape(WIDGET_CORNER_RADIUS))
            .semantics { contentDescription = widgetCd }
            .testTag("home_widget_${widget.id}"),
    ) {
        if (host != null && provider != null && !createFailed) {
            // Render subtle fallback card underneath while RemoteViews inflates so the tile is
            // never invisible if a provider delays its first update or returns an empty view.
            if (liveChildCount == 0) {
                WidgetFallbackCard(
                    widget = widget,
                    displayLabel = displayLabel,
                    getCachedIcon = getCachedIcon,
                    attachPointerHandler = true,
                    onLongPress = {
                        isLongPressLocked = true
                        RepixelHaptics.performLongPress(view, haptic)
                        currentOnShowMenu(currentWidget, coordsHolder.boundsInRoot)
                    },
                )
            }

            key(widget.appWidgetId, provider.provider?.flattenToShortString(), host) {
                AndroidView(
                    factory = { ctx ->
                        val container = FrameLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            visibility = View.VISIBLE
                            clipChildren = true
                            clipToPadding = true
                            clipToOutline = true
                        }
                        val created = host.createOrReuseHostView(ctx, widget.appWidgetId, provider)
                        if (created == null) {
                            createFailed = true
                            val failMsg = "WidgetGridHostCell factory failed: id=${widget.appWidgetId} " +
                                "provider=${provider.provider?.flattenToShortString()}"
                            Log.w(RepixelWidgetHost.LOG_TAG, failMsg)
                            AppDebugLog.log(RepixelWidgetHost.LOG_TAG, failMsg)
                        } else {
                            created.layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            created.setPadding(0, 0, 0, 0)
                            created.visibility = View.VISIBLE
                            created.onWidgetLongPress = { _, _ ->
                                isLongPressLocked = true
                                val currentBounds = coordsHolder.boundsInRoot
                                val anchor = if (currentBounds != Rect.Zero) {
                                    currentBounds
                                } else {
                                    Rect(0f, 0f, created.width.toFloat(), created.height.toFloat())
                                }
                                currentOnShowMenu(currentWidget, anchor)
                            }
                            created.onWidgetDragStart = { rawX, rawY ->
                                isLongPressLocked = false
                                val rootPos = rawScreenToRootOffset(rawX, rawY)
                                val currentBounds = coordsHolder.boundsInRoot
                                val grabOffset = if (currentBounds != Rect.Zero) {
                                    Offset(
                                        x = (rootPos.x - currentBounds.left).coerceIn(0f, currentBounds.width),
                                        y = (rootPos.y - currentBounds.top).coerceIn(0f, currentBounds.height),
                                    )
                                } else {
                                    Offset(created.width / 2f, created.height / 2f)
                                }
                                currentOnStartDrag(currentWidget, rootPos, grabOffset)
                            }
                            created.onWidgetDragMove = { rawX, rawY ->
                                if (!currentIsDragging) {
                                    currentOnMoveDrag(rawScreenToRootOffset(rawX, rawY))
                                }
                            }
                            created.onWidgetDragEnd = { rawX, rawY ->
                                currentOnEndDrag(rawScreenToRootOffset(rawX, rawY))
                            }
                            created.onWidgetDragCancel = {
                                currentOnCancelDrag()
                            }
                            created.onContentUpdated = { updatedView ->
                                liveChildCount = updatedView.childCount
                            }
                            container.addView(created)
                            activeHostView = created
                            liveChildCount = created.childCount
                            if (innerWidthDpInt > 0 && innerHeightDpInt > 0) {
                                host.updateWidgetSize(created, innerWidthDpInt, innerHeightDpInt)
                            }
                        }
                        container
                    },
                    update = { container ->
                        if (container.visibility != View.VISIBLE) {
                            container.visibility = View.VISIBLE
                        }
                        val hostView = (container.getChildAt(0) as? RepixelAppWidgetHostView)
                            ?: activeHostView
                        if (hostView != null) {
                            if (hostView.visibility != View.VISIBLE) {
                                hostView.visibility = View.VISIBLE
                            }
                            if (hostView.layoutParams == null ||
                                hostView.layoutParams.width != ViewGroup.LayoutParams.MATCH_PARENT ||
                                hostView.layoutParams.height != ViewGroup.LayoutParams.MATCH_PARENT
                            ) {
                                hostView.layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                            }
                            hostView.onWidgetLongPress = { _, _ ->
                                isLongPressLocked = true
                                val currentBounds = coordsHolder.boundsInRoot
                                val anchor = if (currentBounds != Rect.Zero) {
                                    currentBounds
                                } else {
                                    Rect(0f, 0f, hostView.width.toFloat(), hostView.height.toFloat())
                                }
                                currentOnShowMenu(currentWidget, anchor)
                            }
                            hostView.onWidgetDragStart = { rawX, rawY ->
                                isLongPressLocked = false
                                val rootPos = rawScreenToRootOffset(rawX, rawY)
                                val currentBounds = coordsHolder.boundsInRoot
                                val grabOffset = if (currentBounds != Rect.Zero) {
                                    Offset(
                                        x = (rootPos.x - currentBounds.left).coerceIn(0f, currentBounds.width),
                                        y = (rootPos.y - currentBounds.top).coerceIn(0f, currentBounds.height),
                                    )
                                } else {
                                    Offset(hostView.width / 2f, hostView.height / 2f)
                                }
                                currentOnStartDrag(currentWidget, rootPos, grabOffset)
                            }
                            hostView.onWidgetDragMove = { rawX, rawY ->
                                if (!currentIsDragging) {
                                    currentOnMoveDrag(rawScreenToRootOffset(rawX, rawY))
                                }
                            }
                            hostView.onWidgetDragEnd = { rawX, rawY ->
                                currentOnEndDrag(rawScreenToRootOffset(rawX, rawY))
                            }
                            hostView.onWidgetDragCancel = {
                                currentOnCancelDrag()
                            }
                            hostView.onContentUpdated = { updatedView ->
                                liveChildCount = updatedView.childCount
                            }
                            liveChildCount = hostView.childCount
                        }
                    },
                    onRelease = { container ->
                        container.removeAllViews()
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { clip = true },
                )
            }
        } else {
            WidgetFallbackCard(
                widget = widget,
                displayLabel = displayLabel,
                getCachedIcon = getCachedIcon,
                attachPointerHandler = false,
                onClick = {
                    if (resolvedProviderInfo == null) {
                        currentOnRebind(currentWidget)
                    }
                },
                onLongPress = {
                    RepixelHaptics.performLongPress(view, haptic)
                    currentOnShowMenu(currentWidget, coordsHolder.boundsInRoot)
                },
            )
        }

        if (isDragging && !isDropValid) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f)),
            )
        }
    }
}

@Composable
private fun WidgetFallbackCard(
    widget: CellItem.Widget,
    displayLabel: String,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    attachPointerHandler: Boolean = false,
    onClick: () -> Unit = {},
    onLongPress: () -> Unit,
) {
    val cachedIcon = widget.sourceApp?.let { getCachedIcon(it) }
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongPress by rememberUpdatedState(onLongPress)

    Surface(
        shape = RoundedCornerShape(WIDGET_CORNER_RADIUS),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.92f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxSize()
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick {
                    currentOnClick()
                    true
                }
                onLongClick {
                    currentOnLongPress()
                    true
                }
            }
            .then(
                if (attachPointerHandler) {
                    Modifier.pointerInput(widget.id) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val touchSlop = viewConfiguration.touchSlop
                            val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis
                            var movedBeforeLongPress = false
                            var upInsideBeforeTimeout = false
                            try {
                                withTimeout(longPressTimeoutMs) {
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Main)
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                            ?: event.changes.firstOrNull()
                                            ?: break
                                        if (!change.pressed) {
                                            upInsideBeforeTimeout = !change.isConsumed
                                            break
                                        }
                                        if (change.isConsumed || (change.position - down.position).getDistance() > touchSlop) {
                                            movedBeforeLongPress = true
                                            break
                                        }
                                    }
                                }
                                if (upInsideBeforeTimeout && !movedBeforeLongPress) {
                                    currentOnClick()
                                }
                            } catch (_: PointerEventTimeoutCancellationException) {
                                currentOnLongPress()
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
            .testTag("home_widget_fallback_${widget.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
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
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
            ) {
                Text(
                    text = stringResource(
                        R.string.widget_picker_span_badge,
                        widget.spanX,
                        widget.spanY,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}
