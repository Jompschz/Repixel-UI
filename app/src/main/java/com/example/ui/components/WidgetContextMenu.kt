package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.RemoveCircle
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.model.CellItem
import com.example.model.WidgetContextMenuState
import com.example.ui.util.RepixelHaptics
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val WIDGET_MENU_WIDTH = 212.dp
private val WIDGET_MENU_CORNER = 24.dp
private val WIDGET_MENU_ROW_CORNER = 18.dp

/**
 * Anchored Material 3 Expressive floating contextual menu for placed [CellItem.Widget] tiles.
 * Exposes "Become icon" (restoring the source app at the anchor cell) and "Remove".
 */
@Composable
fun WidgetContextMenu(
    menuState: WidgetContextMenuState,
    showRemoveAction: Boolean,
    onBecomeIcon: (CellItem.Widget) -> Unit,
    onRemoveWidget: (CellItem.Widget) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    highLuminosity: Boolean = false,
    showBackdrop: Boolean = true,
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var isDismissing by remember(menuState) { mutableStateOf(false) }
    val scaleAnim = remember(menuState) { Animatable(0.88f) }
    val alphaAnim = remember(menuState) { Animatable(0f) }

    LaunchedEffect(menuState) {
        launch {
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        }
        launch {
            alphaAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 140),
            )
        }
    }

    fun requestAnimatedDismiss() {
        if (isDismissing) return
        isDismissing = true
        scope.launch {
            launch { scaleAnim.animateTo(0.92f, animationSpec = tween(100)) }
            alphaAnim.animateTo(0f, animationSpec = tween(100))
            onDismiss()
        }
    }

    BackHandler(enabled = showBackdrop) {
        requestAnimatedDismiss()
    }

    val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()
    val navBarBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val containerColor = resolveContextMenuContainerColor(
        colorScheme = MaterialTheme.colorScheme,
        highLuminosity = highLuminosity,
    )
    val canBecomeIcon = menuState.widget.sourcePackageName.isNotBlank()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .zIndex(16f)
            .then(
                if (showBackdrop) {
                    Modifier.pointerInput(menuState) {
                        detectTapGestures(onTap = { requestAnimatedDismiss() })
                    }
                } else {
                    Modifier
                }
            )
            .testTag("widget_context_menu_backdrop"),
    ) {
        val containerWidthPx = with(density) { maxWidth.toPx() }
        val containerHeightPx = with(density) { maxHeight.toPx() }
        val edgeMarginPx = with(density) { 12.dp.toPx() }
        val menuWidthPx = with(density) { WIDGET_MENU_WIDTH.toPx() }
        val gapPx = with(density) { 8.dp.toPx() }
        val topSafeY = maxOf(statusBarTopPx + with(density) { 12.dp.toPx() }, with(density) { 24.dp.toPx() })
        val bottomSafeY = (containerHeightPx - navBarBottomPx - with(density) { 96.dp.toPx() })
            .coerceAtLeast(topSafeY + 120f)

        var measuredSize by remember(menuState) { mutableStateOf(IntSize.Zero) }
        val menuHeightPx = if (measuredSize.height > 0) {
            measuredSize.height.toFloat()
        } else {
            with(density) { if (canBecomeIcon && showRemoveAction) 112.dp.toPx() else 60.dp.toPx() }
        }

        val placeAbove = remember(menuState, containerHeightPx, topSafeY, bottomSafeY) {
            val spaceAbove = menuState.anchorBounds.top - gapPx - topSafeY
            val spaceBelow = bottomSafeY - (menuState.anchorBounds.bottom + gapPx)
            spaceAbove >= menuHeightPx || spaceAbove >= spaceBelow
        }

        val targetX = (menuState.anchorBounds.center.x - menuWidthPx / 2f).coerceIn(
            edgeMarginPx,
            (containerWidthPx - menuWidthPx - edgeMarginPx).coerceAtLeast(edgeMarginPx),
        )
        val rawY = if (placeAbove) {
            menuState.anchorBounds.top - gapPx - menuHeightPx
        } else {
            menuState.anchorBounds.bottom + gapPx
        }
        val targetY = rawY.coerceIn(
            topSafeY,
            (bottomSafeY - menuHeightPx).coerceAtLeast(topSafeY),
        )

        Surface(
            shape = RoundedCornerShape(WIDGET_MENU_CORNER),
            color = containerColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier
                .offset { IntOffset(targetX.roundToInt(), targetY.roundToInt()) }
                .width(WIDGET_MENU_WIDTH)
                .onSizeChanged { measuredSize = it }
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, if (placeAbove) 1f else 0f)
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                    alpha = alphaAnim.value
                }
                .pointerInput(Unit) { detectTapGestures { } }
                .testTag("widget_context_menu"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (canBecomeIcon) {
                    WidgetMenuActionRow(
                        icon = Icons.Rounded.Apps,
                        label = stringResource(R.string.context_menu_become_icon),
                        testTag = "widget_context_menu_become_icon",
                        onClick = {
                            RepixelHaptics.performSubtleTick(view, haptic)
                            onDismiss()
                            onBecomeIcon(menuState.widget)
                        },
                    )
                }
                if (showRemoveAction || !canBecomeIcon) {
                    WidgetMenuActionRow(
                        icon = Icons.Rounded.RemoveCircle,
                        label = stringResource(R.string.context_menu_remove_widget),
                        testTag = "widget_context_menu_remove",
                        onClick = {
                            RepixelHaptics.performSubtleTick(view, haptic)
                            onDismiss()
                            onRemoveWidget(menuState.widget)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetMenuActionRow(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(WIDGET_MENU_ROW_CORNER))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
