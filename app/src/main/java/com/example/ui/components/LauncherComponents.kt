package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppIconSizeOption
import com.example.model.AppInfo
import com.example.model.HomeGridSize
import com.example.model.IconType
import com.example.model.ProcessedAppIcon
import com.example.ui.util.RepixelHaptics
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private const val LEGACY_SOLID_BLEED_SCALE = 1.42f
private const val LEGACY_TRANSPARENT_ICON_FRACTION = 0.68f
private val LARGE_5X6_SAFE_MAX_DP = 56.dp
private val MIN_SAFE_ICON_SIZE_DP = 36.dp

fun resolveGridIconSize(
    gridSize: HomeGridSize,
    iconSizeOption: AppIconSizeOption,
    cellWidth: Dp,
    maxCellHeight: Dp? = null,
): Dp {
    val requested = iconSizeOption.sizeDp.dp
    val gridSafeMax = if (gridSize == HomeGridSize.GRID_5X6 && iconSizeOption == AppIconSizeOption.LARGE) {
        LARGE_5X6_SAFE_MAX_DP
    } else {
        requested
    }
    val widthSafeMax = (cellWidth - 12.dp).coerceAtLeast(MIN_SAFE_ICON_SIZE_DP)
    val heightSafeMax = maxCellHeight?.coerceAtLeast(MIN_SAFE_ICON_SIZE_DP) ?: requested
    return minOf(requested, gridSafeMax, widthSafeMax, heightSafeMax)
}

fun LayoutCoordinates.relativeBoundsTo(rootCoords: LayoutCoordinates?): Rect {
    return if (rootCoords != null && rootCoords.isAttached && this.isAttached) {
        rootCoords.localBoundingBoxOf(this, clipBounds = false)
    } else {
        this.boundsInRoot()
    }
}

fun LayoutCoordinates.relativeOffsetTo(rootCoords: LayoutCoordinates?, localOffset: Offset): Offset {
    return if (rootCoords != null && rootCoords.isAttached && this.isAttached) {
        rootCoords.localPositionOf(this, localOffset)
    } else {
        localToRoot(localOffset)
    }
}

@Composable
fun AppIconGraphic(
    app: AppInfo,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
) {
    val processedIcon by produceState<ProcessedAppIcon?>(
        initialValue = getCachedIcon(app),
        key1 = app.componentKey,
    ) {
        if (value == null) {
            value = loadIcon(app)
        }
    }

    val iconAlpha by animateFloatAsState(
        targetValue = if (processedIcon != null) 1f else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "icon_fade",
    )

    val loaded = processedIcon
    val baseTonalContainer = MaterialTheme.colorScheme.surfaceContainer
    val containerColor = remember(loaded?.iconType, loaded?.averageColor, baseTonalContainer) {
        when (loaded?.iconType) {
            IconType.LEGACY_TRANSPARENT -> {
                val avg = loaded.averageColor
                if (avg != null) lerp(baseTonalContainer, avg, 0.16f) else baseTonalContainer
            }
            else -> baseTonalContainer
        }
    }

    val bevelBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.30f),
                Color.Transparent,
                Color.Black.copy(alpha = 0.16f),
            ),
        )
    }

    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = 3.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = 0.16f),
                spotColor = Color.Black.copy(alpha = 0.22f),
            )
            .clip(CircleShape)
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        if (loaded != null) {
            when (loaded.iconType) {
                IconType.ADAPTIVE -> {
                    Image(
                        bitmap = loaded.bitmap,
                        contentDescription = stringResource(R.string.cd_app_icon, app.label),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .alpha(iconAlpha),
                    )
                }

                IconType.LEGACY_SOLID -> {
                    Image(
                        bitmap = loaded.bitmap,
                        contentDescription = stringResource(R.string.cd_app_icon, app.label),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = LEGACY_SOLID_BLEED_SCALE
                                scaleY = LEGACY_SOLID_BLEED_SCALE
                            }
                            .clip(CircleShape)
                            .alpha(iconAlpha),
                    )
                }

                IconType.LEGACY_TRANSPARENT -> {
                    Image(
                        bitmap = loaded.bitmap,
                        contentDescription = stringResource(R.string.cd_app_icon, app.label),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize(LEGACY_TRANSPARENT_ICON_FRACTION)
                            .alpha(iconAlpha),
                    )
                }
            }
        } else {
            Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.size(22.dp),
            )
        }

        // One UI-style subtle beveled rim on top of the circular icon
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = 1.dp,
                    brush = bevelBrush,
                    shape = CircleShape,
                ),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppGridItem(
    app: AppInfo,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 54.dp,
    showLabel: Boolean = true,
    verticalPadding: Dp = 8.dp,
    labelSpacing: Dp = 6.dp,
    isDraggedSource: Boolean = false,
    isDropTargetHighlighted: Boolean = false,
    requireDragMovement: Boolean = false,
    rootCoordinates: (() -> LayoutCoordinates?)? = null,
    onDragStart: ((Offset) -> Unit)? = null,
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    var itemCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    val currentRootCoordinates by rememberUpdatedState(rootCoordinates)

    val interactionModifier = if (onDragStart != null) {
        Modifier
            .pointerInput(app.componentKey, requireDragMovement) {
                var started = false
                var accumulated = Offset.Zero
                detectDragGesturesAfterLongPress(
                    onDragStart = { localOffset ->
                        started = false
                        accumulated = Offset.Zero
                        RepixelHaptics.performLongPress(haptic)
                        if (!requireDragMovement) {
                            started = true
                            val rootOffset = itemCoords?.relativeOffsetTo(
                                currentRootCoordinates?.invoke(),
                                localOffset,
                            ) ?: localOffset
                            currentOnDragStart?.invoke(rootOffset)
                        }
                    },
                    onDragEnd = {
                        if (requireDragMovement && !started) {
                            currentOnLongClick()
                        }
                        started = false
                        accumulated = Offset.Zero
                    },
                    onDragCancel = {
                        started = false
                        accumulated = Offset.Zero
                    },
                    onDrag = { change, dragAmount ->
                        if (requireDragMovement && !started) {
                            accumulated += dragAmount
                            if (accumulated.getDistance() > 3f) {
                                started = true
                                change.consume()
                                val rootOffset = itemCoords?.relativeOffsetTo(
                                    currentRootCoordinates?.invoke(),
                                    change.position,
                                ) ?: change.position
                                currentOnDragStart?.invoke(rootOffset)
                            }
                        } else if (started) {
                            change.consume()
                        }
                    },
                )
            }
            .clickable(
                onClickLabel = app.label,
                role = Role.Button,
                onClick = {
                    RepixelHaptics.performAppLaunch(view, haptic)
                    onClick()
                },
            )
    } else {
        Modifier.combinedClickable(
            onClickLabel = app.label,
            role = Role.Button,
            onClick = {
                RepixelHaptics.performAppLaunch(view, haptic)
                onClick()
            },
            onLongClick = {
                RepixelHaptics.performLongPress(haptic)
                onLongClick()
            },
        )
    }

    val highlightBackground = if (isDropTargetHighlighted) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    } else {
        Color.Transparent
    }
    val highlightModifier = if (isDropTargetHighlighted) {
        Modifier.border(
            width = 1.5.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
            shape = RoundedCornerShape(22.dp),
        )
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .onGloballyPositioned { itemCoords = it }
            .clip(RoundedCornerShape(22.dp))
            .background(highlightBackground)
            .then(highlightModifier)
            .then(interactionModifier)
            .alpha(if (isDraggedSource) 0.18f else 1f)
            .padding(horizontal = 4.dp, vertical = verticalPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AppIconGraphic(
            app = app,
            loadIcon = loadIcon,
            getCachedIcon = getCachedIcon,
            size = iconSize,
            modifier = Modifier.testTag("grid_icon_${app.packageName}"),
        )
        if (showLabel) {
            Spacer(modifier = Modifier.height(labelSpacing))
            Text(
                text = app.label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun DockBar(
    dockSlots: List<AppInfo?>,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    onAppClick: (AppInfo) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 54.dp,
    isDragging: Boolean = false,
    draggedSlotIndex: Int? = null,
    highlightedSlotIndex: Int? = null,
    rootCoordinates: (() -> LayoutCoordinates?)? = null,
    onRegisterDockBounds: ((Rect) -> Unit)? = null,
    onRegisterSlotBounds: ((Int, Rect) -> Unit)? = null,
    onStartSlotDrag: ((Int, AppInfo, Offset) -> Unit)? = null,
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val slotHeight = (iconSize + 8.dp).coerceAtLeast(56.dp)
    val normalizedSlots = remember(dockSlots) {
        List(4) { idx -> dockSlots.getOrNull(idx) }
    }
    val hasAnyApp = normalizedSlots.any { it != null }
    val currentRootCoordinates by rememberUpdatedState(rootCoordinates)
    val currentOnStartSlotDrag by rememberUpdatedState(onStartSlotDrag)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .onGloballyPositioned { coords ->
                onRegisterDockBounds?.invoke(coords.relativeBoundsTo(currentRootCoordinates?.invoke()))
            }
            .testTag("dock_container"),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp,
    ) {
        if (!hasAnyApp && !isDragging) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.dock_empty_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                normalizedSlots.forEachIndexed { index, app ->
                    var slotCoords by remember(index) { mutableStateOf<LayoutCoordinates?>(null) }
                    val isHighlighted = isDragging && highlightedSlotIndex == index
                    val isDragged = isDragging && draggedSlotIndex == index

                    val slotBg = if (isHighlighted) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    } else {
                        Color.Transparent
                    }
                    val slotBorder = if (isHighlighted) {
                        Modifier.border(
                            width = 1.5.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(20.dp),
                        )
                    } else {
                        Modifier
                    }

                    val slotInteraction = if (app != null && onStartSlotDrag != null) {
                        Modifier
                            .pointerInput(app.componentKey, index) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { localOffset ->
                                        RepixelHaptics.performLongPress(haptic)
                                        val rootOffset = slotCoords?.relativeOffsetTo(
                                            currentRootCoordinates?.invoke(),
                                            localOffset,
                                        ) ?: localOffset
                                        currentOnStartSlotDrag?.invoke(index, app, rootOffset)
                                    },
                                    onDrag = { change, _ -> change.consume() },
                                )
                            }
                            .clickable(
                                onClickLabel = app.label,
                                role = Role.Button,
                                onClick = {
                                    RepixelHaptics.performAppLaunch(view, haptic)
                                    onAppClick(app)
                                },
                            )
                    } else if (app != null) {
                        Modifier.combinedClickable(
                            onClickLabel = app.label,
                            role = Role.Button,
                            onClick = {
                                RepixelHaptics.performAppLaunch(view, haptic)
                                onAppClick(app)
                            },
                            onLongClick = {
                                RepixelHaptics.performLongPress(haptic)
                                onAppLongClick(app)
                            },
                        )
                    } else {
                        Modifier
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(slotHeight)
                            .onGloballyPositioned { coords ->
                                slotCoords = coords
                                onRegisterSlotBounds?.invoke(
                                    index,
                                    coords.relativeBoundsTo(currentRootCoordinates?.invoke()),
                                )
                            }
                            .clip(RoundedCornerShape(20.dp))
                            .background(slotBg)
                            .then(slotBorder)
                            .then(slotInteraction)
                            .testTag("dock_slot_$index"),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (app != null) {
                            AppIconGraphic(
                                app = app,
                                loadIcon = loadIcon,
                                getCachedIcon = getCachedIcon,
                                size = iconSize,
                                modifier = Modifier
                                    .alpha(if (isDragged) 0.18f else 1f)
                                    .testTag("dock_icon_${app.packageName}"),
                            )
                        } else if (isDragging) {
                            Box(
                                modifier = Modifier
                                    .size(iconSize)
                                    .clip(CircleShape)
                                    .background(
                                        MaterialTheme.colorScheme.surfaceContainerHighest.copy(
                                            alpha = if (isHighlighted) 0.75f else 0.45f
                                        )
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                                        shape = CircleShape,
                                    ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FloatingDragGhost(
    app: AppInfo,
    fingerPosition: Offset,
    iconSize: Dp,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val iconSizePx = with(density) { iconSize.toPx() }
    val liftOffsetPx = with(density) { 10.dp.toPx() }

    Box(
        modifier = modifier
            .offset {
                IntOffset(
                    x = (fingerPosition.x - iconSizePx / 2f).roundToInt(),
                    y = (fingerPosition.y - iconSizePx / 2f - liftOffsetPx).roundToInt(),
                )
            }
            .graphicsLayer {
                scaleX = 1.15f
                scaleY = 1.15f
            }
            .shadow(
                elevation = 14.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = 0.25f),
                spotColor = Color.Black.copy(alpha = 0.30f),
            )
            .testTag("floating_drag_ghost"),
    ) {
        AppIconGraphic(
            app = app,
            loadIcon = loadIcon,
            getCachedIcon = getCachedIcon,
            size = iconSize,
        )
    }
}

@Composable
fun RemoveFromHomeDropZone(
    isHighlighted: Boolean,
    rootCoordinates: (() -> LayoutCoordinates?)?,
    onRegisterBounds: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale by animateFloatAsState(
        targetValue = if (isHighlighted) 1.06f else 1.0f,
        animationSpec = tween(durationMillis = 120),
        label = "remove_zone_scale",
    )
    val containerColor = if (isHighlighted) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = if (isHighlighted) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 10.dp, start = 20.dp, end = 20.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = containerColor,
            tonalElevation = 0.dp,
            modifier = Modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .onGloballyPositioned { coords ->
                    onRegisterBounds(coords.relativeBoundsTo(rootCoordinates?.invoke()))
                }
                .testTag("remove_from_home_zone"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.RemoveCircleOutline,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.remove_from_home_zone),
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor,
                )
            }
        }
    }
}

@Composable
fun PixelClockHeader(
    compact: Boolean,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var currentTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            currentTimeMillis = System.currentTimeMillis()
            val millisUntilNextMinute = 60_000L - (currentTimeMillis % 60_000L)
            delay(millisUntilNextMinute.coerceIn(1_000L, 60_000L))
        }
    }

    val locale = remember { Locale.getDefault() }
    val timeFormat = remember(locale) { SimpleDateFormat("HH:mm", locale) }
    val dateFormat = remember(locale) { SimpleDateFormat("EEEE, d 'de' MMMM", locale) }

    val formattedTime = remember(currentTimeMillis) {
        timeFormat.format(Date(currentTimeMillis))
    }
    val formattedDate = remember(currentTimeMillis) {
        dateFormat.format(Date(currentTimeMillis)).replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(locale) else ch.toString()
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = formattedTime,
                style = if (compact) {
                    MaterialTheme.typography.displayMedium
                } else {
                    MaterialTheme.typography.displayLarge
                },
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = formattedDate,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier.testTag("settings_button"),
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        ) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = stringResource(R.string.cd_open_settings),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppActionsSheet(
    app: AppInfo,
    isPinnedToDock: Boolean,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    onToggleDockPin: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outlineVariant),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                AppIconGraphic(
                    app = app,
                    loadIcon = loadIcon,
                    getCachedIcon = getCachedIcon,
                    size = 48.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            SheetActionButton(
                icon = Icons.Rounded.PushPin,
                label = stringResource(
                    if (isPinnedToDock) R.string.action_unpin_from_dock else R.string.action_pin_to_dock
                ),
                onClick = onToggleDockPin,
                testTag = "sheet_pin_dock_button",
            )

            SheetActionButton(
                icon = Icons.Rounded.Info,
                label = stringResource(R.string.action_app_info),
                onClick = onOpenAppInfo,
                testTag = "sheet_app_info_button",
            )
        }
    }
}

@Composable
private fun SheetActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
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
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
