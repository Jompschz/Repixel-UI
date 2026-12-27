package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.model.AppInfo
import com.example.model.CellItem
import com.example.model.ProcessedAppIcon
import com.example.ui.util.RepixelHaptics
import com.example.widgets.RepixelAppWidgetHostView
import com.example.widgets.RepixelWidgetHost
import kotlin.math.roundToInt

private val WIDGET_CORNER_RADIUS = 24.dp
private val WIDGET_OUTER_PADDING = 4.dp

/**
 * Renders a placed [CellItem.Widget] inside the Home grid using an [AndroidView] backed by
 * [RepixelWidgetHost]. Falls back gracefully to a lightweight Material 3 Expressive surface
 * when the provider is unavailable (or in headless tests) so long-press "Become icon" remains
 * accessible at all times.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WidgetGridHostCell(
    widget: CellItem.Widget,
    widthDp: Dp,
    heightDp: Dp,
    widgetHost: RepixelWidgetHost?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    rootCoordinates: () -> LayoutCoordinates?,
    onShowWidgetContextMenu: (CellItem.Widget, Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val currentWidget by rememberUpdatedState(widget)
    val currentOnShowMenu by rememberUpdatedState(onShowWidgetContextMenu)
    var cellBoundsInRoot by remember(widget.id) { mutableStateOf(Rect.Zero) }

    val innerWidthDp = (widthDp - WIDGET_OUTER_PADDING * 2).coerceAtLeast(1.dp)
    val innerHeightDp = (heightDp - WIDGET_OUTER_PADDING * 2).coerceAtLeast(1.dp)
    val displayLabel = widget.label.ifBlank {
        widget.sourceApp?.label ?: widget.sourcePackageName.substringAfterLast('.')
    }
    val widgetCd = stringResource(R.string.cd_widget_container, displayLabel)

    val providerInfo = widget.providerInfo
    val hostView: RepixelAppWidgetHostView? = remember(widget.appWidgetId, providerInfo, widgetHost) {
        if (widgetHost != null && providerInfo != null) {
            widgetHost.createOrReuseHostView(context, widget.appWidgetId, providerInfo)
        } else {
            null
        }
    }

    LaunchedEffect(hostView, innerWidthDp, innerHeightDp) {
        if (hostView != null && widgetHost != null) {
            widgetHost.updateWidgetSize(
                hostView = hostView,
                widthDp = innerWidthDp.value.roundToInt(),
                heightDp = innerHeightDp.value.roundToInt(),
            )
        }
    }

    Box(
        modifier = modifier
            .padding(WIDGET_OUTER_PADDING)
            .onGloballyPositioned { coords ->
                cellBoundsInRoot = coords.relativeBoundsTo(rootCoordinates())
            }
            .clip(RoundedCornerShape(WIDGET_CORNER_RADIUS))
            .semantics { contentDescription = widgetCd }
            .testTag("home_widget_${widget.id}"),
    ) {
        if (hostView != null) {
            AndroidView(
                factory = {
                    hostView.apply {
                        onWidgetLongPress = { _, _ ->
                            val anchor = if (cellBoundsInRoot != Rect.Zero) {
                                cellBoundsInRoot
                            } else {
                                Rect(0f, 0f, width.toFloat(), height.toFloat())
                            }
                            currentOnShowMenu(currentWidget, anchor)
                        }
                    }
                },
                update = { activeView ->
                    activeView.onWidgetLongPress = { _, _ ->
                        val anchor = if (cellBoundsInRoot != Rect.Zero) {
                            cellBoundsInRoot
                        } else {
                            Rect(0f, 0f, activeView.width.toFloat(), activeView.height.toFloat())
                        }
                        currentOnShowMenu(currentWidget, anchor)
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val cachedIcon = widget.sourceApp?.let { getCachedIcon(it) }
            Surface(
                shape = RoundedCornerShape(WIDGET_CORNER_RADIUS),
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.92f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxSize()
                    .combinedClickable(
                        onClick = {},
                        onLongClick = {
                            RepixelHaptics.performLongPress(view, haptic)
                            currentOnShowMenu(currentWidget, cellBoundsInRoot)
                        },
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
    }
}
