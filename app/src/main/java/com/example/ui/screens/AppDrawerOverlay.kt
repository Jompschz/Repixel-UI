package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppIconSizeOption
import com.example.model.AppInfo
import com.example.model.HomeGridSize
import com.example.model.ProcessedAppIcon
import com.example.ui.components.AppGridItem
import com.example.ui.components.resolveDrawerContainerColor
import com.example.ui.components.resolveGridIconSize
import com.example.ui.util.HapticsHelper
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

internal val DrawerSpringSpec: SpringSpec<Float> = spring(
    dampingRatio = 0.90f,
    stiffness = 350f,
    visibilityThreshold = 0.001f,
)

@Composable
fun AppDrawerOverlay(
    apps: List<AppInfo>,
    gridSize: HomeGridSize,
    iconSizeOption: AppIconSizeOption,
    isLoading: Boolean,
    searchQuery: String,
    isDrawerOpen: Boolean,
    drawerProgress: Animatable<Float, AnimationVector1D>,
    containerHeightPx: Float,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    rootCoordinates: () -> LayoutCoordinates?,
    onAppClick: (AppInfo) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onStartAppDrag: (AppInfo, Offset) -> Unit,
    onInteractiveDrawerDraggingChanged: (Boolean) -> Unit,
    onCloseDrawer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = isDrawerOpen) {
        onInteractiveDrawerDraggingChanged(false)
        onCloseDrawer()
    }

    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    val currentContainerHeightPx by rememberUpdatedState(containerHeightPx.coerceAtLeast(1f))
    val currentOnInteractiveDraggingChanged by rememberUpdatedState(onInteractiveDrawerDraggingChanged)
    val currentOnCloseDrawer by rememberUpdatedState(onCloseDrawer)
    var isDismissing by remember { mutableStateOf(false) }
    var hasFiredGestureStartHaptic by remember { mutableStateOf(false) }

    LaunchedEffect(isDrawerOpen) {
        if (isDrawerOpen) {
            isDismissing = false
            hasFiredGestureStartHaptic = false
        }
    }

    val dismissThresholdPx = with(density) { 60.dp.toPx() }
    val dismissVelocityPxPerSec = with(density) { 450.dp.toPx() }

    fun snapProgressByDelta(deltaY: Float): Float {
        val current = drawerProgress.value
        val next = (current - deltaY / currentContainerHeightPx).coerceIn(0f, 1f)
        if (next != current) {
            if (!hasFiredGestureStartHaptic) {
                hasFiredGestureStartHaptic = true
                HapticsHelper.playGestureStart(view, haptic)
            }
            currentOnInteractiveDraggingChanged(true)
            coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                drawerProgress.snapTo(next)
            }
        }
        return (current - next) * currentContainerHeightPx
    }

    fun dismissWithAnimation(velocityY: Float = 0f) {
        if (isDismissing) return
        isDismissing = true
        hasFiredGestureStartHaptic = false
        currentOnInteractiveDraggingChanged(false)
        val initialVelocity = (-velocityY / currentContainerHeightPx).coerceIn(-4f, 0f)
        coroutineScope.launch {
            drawerProgress.animateTo(
                targetValue = 0f,
                animationSpec = DrawerSpringSpec,
                initialVelocity = initialVelocity,
            )
        }
        currentOnCloseDrawer()
    }

    fun snapBackToOpen(velocityY: Float = 0f) {
        if (isDismissing) return
        hasFiredGestureStartHaptic = false
        currentOnInteractiveDraggingChanged(false)
        val initialVelocity = (-velocityY / currentContainerHeightPx).coerceIn(0f, 4f)
        coroutineScope.launch {
            drawerProgress.animateTo(
                targetValue = 1f,
                animationSpec = DrawerSpringSpec,
                initialVelocity = initialVelocity,
            )
        }
    }

    fun handleGestureRelease(velocityY: Float) {
        if (isDismissing) return
        hasFiredGestureStartHaptic = false
        val draggedDownPx = (1f - drawerProgress.value) * currentContainerHeightPx
        when {
            velocityY <= -dismissVelocityPxPerSec -> snapBackToOpen(velocityY)
            draggedDownPx >= dismissThresholdPx ||
                ((drawerProgress.value < 1f || !gridState.canScrollBackward) && velocityY >= dismissVelocityPxPerSec) ->
                dismissWithAnimation(velocityY)
            drawerProgress.value < 1f -> snapBackToOpen(velocityY)
            else -> currentOnInteractiveDraggingChanged(false)
        }
    }

    val drawerNestedScrollConnection = remember(gridState, drawerProgress, dismissThresholdPx, dismissVelocityPxPerSec) {
        var releasedViaPreFling = false
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (isDismissing) return Offset.Zero
                if (source == NestedScrollSource.UserInput && available.y < 0f && drawerProgress.value < 1f) {
                    releasedViaPreFling = false
                    val consumedY = snapProgressByDelta(available.y)
                    return Offset(x = 0f, y = consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (isDismissing) return Offset.Zero
                if (source == NestedScrollSource.UserInput &&
                    available.y > 0f &&
                    !gridState.canScrollBackward
                ) {
                    releasedViaPreFling = false
                    val consumedY = snapProgressByDelta(available.y)
                    return Offset(x = 0f, y = consumedY)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (isDismissing) return available
                if (drawerProgress.value < 1f) {
                    releasedViaPreFling = true
                    handleGestureRelease(available.y)
                    return available
                }
                if (!gridState.canScrollBackward && available.y >= dismissVelocityPxPerSec) {
                    releasedViaPreFling = true
                    dismissWithAnimation(available.y)
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (!isDismissing && !releasedViaPreFling && drawerProgress.value < 1f) {
                    handleGestureRelease(available.y)
                }
                releasedViaPreFling = false
                return Velocity.Zero
            }
        }
    }

    val rowSpacing = when {
        gridSize.rows >= 7 -> 4.dp
        gridSize.columns >= 5 -> 6.dp
        else -> 10.dp
    }
    val horizontalSpacing = if (gridSize.columns >= 5) 2.dp else 4.dp

    val drawerBgColor = resolveDrawerContainerColor()

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .pointerInput(drawerProgress) {
                val velocityTracker = VelocityTracker()
                detectVerticalDragGestures(
                    onDragStart = {
                        velocityTracker.resetTracking()
                    },
                    onDragEnd = {
                        val velocity = velocityTracker.calculateVelocity()
                        handleGestureRelease(velocity.y)
                    },
                    onDragCancel = {
                        hasFiredGestureStartHaptic = false
                        if (drawerProgress.value < 1f) {
                            snapBackToOpen()
                        } else {
                            currentOnInteractiveDraggingChanged(false)
                        }
                    },
                    onVerticalDrag = { change, dragAmount ->
                        if (isDismissing) return@detectVerticalDragGestures
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        val consumedY = snapProgressByDelta(dragAmount)
                        if (consumedY != 0f) {
                            change.consume()
                        }
                    },
                )
            },
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val progress = drawerProgress.value.coerceIn(0f, 1f)
                    translationY = (1f - progress) * currentContainerHeightPx
                    alpha = (progress * 2.5f).coerceIn(0f, 1f)
                }
                .testTag("app_drawer_sheet"),
            color = drawerBgColor,
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            tonalElevation = 0.dp,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = if (gridSize.columns >= 5) 12.dp else 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Top handle for drag-down dismiss
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .padding(top = 14.dp, bottom = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 40.dp, height = 4.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.outlineVariant),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .nestedScroll(drawerNestedScrollConnection),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    isLoading && apps.isEmpty() -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 3.dp,
                            )
                            Text(
                                text = stringResource(R.string.loading_apps),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    apps.isEmpty() && searchQuery.isNotBlank() -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .padding(horizontal = 24.dp)
                                .padding(bottom = 84.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.size(64.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.SearchOff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.empty_search_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.empty_search_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    apps.isEmpty() -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .padding(horizontal = 24.dp)
                                .padding(bottom = 84.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Apps,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(40.dp),
                            )
                            Text(
                                text = stringResource(R.string.no_apps_available),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    else -> {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val totalSpacing = horizontalSpacing * (gridSize.columns - 1)
                            val cellWidth = (maxWidth - totalSpacing) / gridSize.columns
                            val drawerIconSize = resolveGridIconSize(
                                gridSize = gridSize,
                                iconSizeOption = iconSizeOption,
                                cellWidth = cellWidth,
                            )

                            // Keep 0% alpha strictly above UnifiedSearchBar (60.dp) + vertical margins (14.dp * 2) + 16.dp clearance
                            val searchBarClearanceDp = 60.dp + 14.dp * 2 + 16.dp // 104.dp
                            val bottomFadeTransitionDp = 40.dp
                            val bottomFadeStartDp = searchBarClearanceDp + bottomFadeTransitionDp // 144.dp
                            val gridBottomPaddingDp = bottomFadeStartDp + 4.dp // 148.dp

                            LazyVerticalGrid(
                                columns = GridCells.Fixed(gridSize.columns),
                                state = gridState,
                                // Top padding sits cleanly below drag handle; bottom keeps last row fully above fade start
                                contentPadding = PaddingValues(top = 14.dp, bottom = gridBottomPaddingDp),
                                horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
                                verticalArrangement = Arrangement.spacedBy(rowSpacing),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                    .drawWithCache {
                                        val maskBrush = if (size.height > 0f) {
                                            val topFadePx = 18.dp.toPx()
                                            val bottomFadeEndPx = searchBarClearanceDp.toPx()
                                            val bottomFadeStartPx = bottomFadeStartDp.toPx()
                                            val topStop = (topFadePx / size.height).coerceIn(0.01f, 0.18f)
                                            val bottomClearStop = (1f - bottomFadeEndPx / size.height)
                                                .coerceIn(topStop + 0.02f, 0.99f)
                                            val bottomSolidStop = (1f - bottomFadeStartPx / size.height)
                                                .coerceIn(topStop + 0.01f, bottomClearStop - 0.01f)
                                            Brush.verticalGradient(
                                                0f to Color.Transparent,
                                                topStop to Color.Black,
                                                bottomSolidStop to Color.Black,
                                                bottomClearStop to Color.Transparent,
                                                1f to Color.Transparent,
                                            )
                                        } else {
                                            null
                                        }
                                        onDrawWithContent {
                                            drawContent()
                                            if (maskBrush != null) {
                                                drawRect(
                                                    brush = maskBrush,
                                                    blendMode = BlendMode.DstIn,
                                                )
                                            }
                                        }
                                    }
                                    .testTag("drawer_apps_grid"),
                            ) {
                                items(
                                    items = apps,
                                    key = { it.componentKey },
                                    contentType = { "app_item" },
                                ) { app ->
                                    AppGridItem(
                                        app = app,
                                        loadIcon = loadIcon,
                                        getCachedIcon = getCachedIcon,
                                        onClick = { onAppClick(app) },
                                        onLongClick = { onAppLongClick(app) },
                                        iconSize = drawerIconSize,
                                        showLabel = true,
                                        verticalPadding = if (gridSize.rows >= 7) 5.dp else 8.dp,
                                        requireDragMovement = true,
                                        rootCoordinates = rootCoordinates,
                                        onDragStart = { rootPos -> onStartAppDrag(app, rootPos) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
                }

                // Seamless bottom gradient scrim aligned to the exact same 104.dp–144.dp band above nav bar / IME
                val bottomFadeBaseColor = MaterialTheme.colorScheme.surfaceContainer
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .testTag("drawer_bottom_scrim"),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(144.dp)
                            .background(
                                brush = Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.14f to bottomFadeBaseColor.copy(alpha = 0.45f),
                                    0.28f to bottomFadeBaseColor,
                                    1f to bottomFadeBaseColor,
                                ),
                            ),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(bottomFadeBaseColor)
                            .navigationBarsPadding()
                            .imePadding(),
                    )
                }
            }
        }
    }
}
