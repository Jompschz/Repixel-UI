package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppInfo
import kotlin.math.roundToInt

/**
 * Lightweight, zero-blur draggable controller pill displayed after a freeform launch so the user
 * can re-focus the window, switch to normal fullscreen, or dismiss the helper cleanly.
 *
 * Touch events outside the pill bounds pass directly through to underlying launcher surfaces.
 */
@Composable
fun FreeformControllerPill(
    app: AppInfo,
    onFocus: () -> Unit,
    onOpenNormal: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val edgeMarginPx = with(density) { 12.dp.toPx() }
    val topMarginPx = with(density) { 52.dp.toPx() }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
    ) {
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val maxHeightPx = with(density) { maxHeight.toPx() }

        var pillSize by remember { mutableStateOf(IntSize.Zero) }
        var hasPositioned by remember { mutableStateOf(false) }
        var offsetX by remember { mutableFloatStateOf(edgeMarginPx) }
        var offsetY by remember { mutableFloatStateOf(topMarginPx) }

        LaunchedEffect(maxWidthPx, maxHeightPx, pillSize) {
            if (pillSize.width > 0 && pillSize.height > 0) {
                val maxX = (maxWidthPx - pillSize.width - edgeMarginPx).coerceAtLeast(edgeMarginPx)
                val maxY = (maxHeightPx - pillSize.height - edgeMarginPx).coerceAtLeast(topMarginPx)
                if (!hasPositioned) {
                    // Anchor neatly near top-right so it stays clear of centered freeform windows
                    offsetX = maxX
                    offsetY = topMarginPx.coerceAtMost(maxY)
                    hasPositioned = true
                } else {
                    offsetX = offsetX.coerceIn(edgeMarginPx, maxX)
                    offsetY = offsetY.coerceIn(edgeMarginPx, maxY)
                }
            }
        }

        val dragCd = stringResource(R.string.cd_freeform_pill_drag)
        val focusCd = stringResource(R.string.cd_freeform_pill_focus, app.label)
        val normalCd = stringResource(R.string.cd_freeform_pill_normal, app.label)
        val dismissCd = stringResource(R.string.cd_freeform_pill_dismiss)

        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 4.dp,
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .onSizeChanged { pillSize = it }
                .pointerInput(maxWidthPx, maxHeightPx, pillSize) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val maxX = (maxWidthPx - pillSize.width - edgeMarginPx)
                            .coerceAtLeast(edgeMarginPx)
                        val maxY = (maxHeightPx - pillSize.height - edgeMarginPx)
                            .coerceAtLeast(edgeMarginPx)
                        offsetX = (offsetX + dragAmount.x).coerceIn(edgeMarginPx, maxX)
                        offsetY = (offsetY + dragAmount.y).coerceIn(edgeMarginPx, maxY)
                    }
                }
                .semantics { contentDescription = dragCd }
                .testTag("freeform_controller_pill"),
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DragIndicator,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )

                Text(
                    text = app.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .widthIn(max = 96.dp)
                        .padding(horizontal = 4.dp)
                        .testTag("freeform_pill_app_label"),
                )

                Surface(
                    onClick = onFocus,
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = focusCd }
                        .testTag("freeform_pill_focus"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CenterFocusStrong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.freeform_pill_focus),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                            maxLines = 1,
                        )
                    }
                }

                Surface(
                    onClick = onOpenNormal,
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = normalCd }
                        .testTag("freeform_pill_normal"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.freeform_pill_normal),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("freeform_pill_dismiss"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = dismissCd,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
