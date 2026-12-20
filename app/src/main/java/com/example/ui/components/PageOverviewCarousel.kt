package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.example.R
import com.example.model.AppInfo
import com.example.model.HomeGridSize
import com.example.model.ProcessedAppIcon
import com.example.model.ResolvedHomeItem
import com.example.ui.util.HapticsHelper
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Contextual Material 3 Expressive "RepixelUI" pill shown inside [PageOverviewCarousel],
 * providing clean access to RepixelUI's main Settings screen.
 */
@Composable
fun RepixelEditPill(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val openSettingsCd = stringResource(R.string.cd_overview_settings)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(160)) + scaleIn(
            initialScale = 0.86f,
            animationSpec = spring(
                dampingRatio = 0.82f,
                stiffness = Spring.StiffnessMedium,
            ),
        ),
        exit = fadeOut(animationSpec = tween(120)) + scaleOut(
            targetScale = 0.90f,
            animationSpec = tween(120),
        ),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .clickable(
                    role = Role.Button,
                    onClickLabel = openSettingsCd,
                    onClick = {
                        HapticsHelper.playSubtleTick(view, haptic)
                        onClick()
                    },
                )
                .semantics { contentDescription = openSettingsCd }
                .testTag("repixel_edit_pill"),
            contentAlignment = Alignment.CenterStart,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                border = BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                ),
                modifier = Modifier.height(32.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.2.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Animated Material 3 Expressive home screen carousel manager.
 * Reuses frozen per-page bitmaps via [snapshotCache], supports drag & drop page reordering,
 * default home page selection, deleting pages when more than one exists (with a compact
 * thumb-reachable confirmation dialog), and discrete access to RepixelUI Settings.
 */
@Composable
fun PageOverviewCarousel(
    items: List<ResolvedHomeItem>,
    pageCount: Int,
    initialPage: Int,
    defaultHomePage: Int,
    gridSize: HomeGridSize,
    showHomeAppLabels: Boolean,
    snapshotCache: HomePageSnapshotCache,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    onSelectPage: (Int) -> Unit,
    onSetDefaultHomePage: (Int) -> Unit,
    onReorderPages: (fromPage: Int, toPage: Int) -> Unit,
    onDeleteEmptyPage: (Int) -> Unit,
    onOpenSettings: () -> Unit,
    onDismissToEditGrid: () -> Unit,
    onDismissToHome: () -> Unit,
    modifier: Modifier = Modifier,
    allowDeletePopulatedPages: Boolean = true,
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val safePageCount = pageCount.coerceAtLeast(1)
    val clampedInitial = initialPage.coerceIn(0, safePageCount - 1)
    val pagerState = rememberPagerState(
        initialPage = clampedInitial,
        pageCount = { safePageCount },
    )

    var pendingDeletePage by remember { mutableStateOf<Int?>(null) }

    BackHandler(onBack = onDismissToHome)

    // Ensure icons on visible pages are loaded once into the existing icon cache so frozen bitmaps stay sharp
    var iconWarmupVersion by remember { mutableIntStateOf(0) }
    LaunchedEffect(items) {
        var loadedAny = false
        for (item in items) {
            if (getCachedIcon(item.app) == null) {
                if (loadIcon(item.app) != null) {
                    loadedAny = true
                }
            }
        }
        if (loadedAny) {
            iconWarmupVersion++
        }
    }

    LaunchedEffect(safePageCount) {
        val maxValidSlot = (safePageCount - 1).coerceAtLeast(0)
        if (pagerState.currentPage > maxValidSlot) {
            pagerState.scrollToPage(maxValidSlot)
        }
        val pending = pendingDeletePage
        if (pending != null && (safePageCount <= 1 || pending >= safePageCount)) {
            pendingDeletePage = null
        }
    }

    val itemsByPage = remember(items) {
        items.groupBy { it.placement.page }
    }

    var draggingPageIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffsetXPx by remember { mutableFloatStateOf(0f) }

    val activeRealPage = pagerState.currentPage.coerceIn(0, safePageCount - 1)
    val activePageIsEmpty = itemsByPage[activeRealPage].isNullOrEmpty()
    val canDeleteActivePage = safePageCount > 1 && (allowDeletePopulatedPages || activePageIsEmpty)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.34f))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.24f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("page_overview_carousel"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar with title, page count, and Done pill
            Row(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.overview_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.cd_page_indicator, activeRealPage + 1, safePageCount),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }

                FilledTonalButton(
                    onClick = {
                        HapticsHelper.playSubtleTick(view, haptic)
                        onDismissToHome()
                    },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("overview_done_button"),
                ) {
                    Text(
                        text = stringResource(R.string.edit_mode_done),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Horizontal carousel of rounded frozen-snapshot desktop pages
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val horizontalPeek = (maxWidth * 0.14f).coerceIn(32.dp, 84.dp)
                val cardWidthPx = with(density) { (maxWidth - horizontalPeek * 2).toPx() }.coerceAtLeast(180f)
                val reorderThresholdPx = cardWidthPx * 0.42f

                val currentSafePageCount by rememberUpdatedState(safePageCount)
                val currentOnReorderPages by rememberUpdatedState(onReorderPages)

                HorizontalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(horizontal = horizontalPeek),
                    pageSpacing = 16.dp,
                    userScrollEnabled = draggingPageIndex == null && pendingDeletePage == null,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("overview_carousel_pager"),
                ) { slotIndex ->
                    val pageOffset = ((pagerState.currentPage - slotIndex) + pagerState.currentPageOffsetFraction)
                        .coerceIn(-1f, 1f)
                    val absOffset = abs(pageOffset)
                    val isBeingDragged = draggingPageIndex == slotIndex
                    val dragScale by animateFloatAsState(
                        targetValue = if (isBeingDragged) 1.04f else 1f,
                        animationSpec = spring(
                            dampingRatio = 0.82f,
                            stiffness = Spring.StiffnessMedium,
                        ),
                        label = "overview_card_drag_scale",
                    )
                    val carouselScale = lerp(1f, 0.90f, absOffset) * dragScale
                    val carouselAlpha = lerp(1f, 0.78f, absOffset)

                    val pageItems = itemsByPage[slotIndex].orEmpty()
                    val isDefault = slotIndex == defaultHomePage
                    val isEmpty = pageItems.isEmpty()
                    val canDelete = safePageCount > 1 && (allowDeletePopulatedPages || isEmpty)

                    val surfaceTint = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.90f)
                    val accentColor = MaterialTheme.colorScheme.primary
                    val labelColor = MaterialTheme.colorScheme.onSurface
                    val placeholderFill = MaterialTheme.colorScheme.surfaceContainerHighest

                    val iconReadyCount = remember(pageItems, iconWarmupVersion) {
                        pageItems.count { getCachedIcon(it.app) != null }
                    }
                    val cacheKey = remember(
                        slotIndex,
                        pageItems,
                        gridSize,
                        showHomeAppLabels,
                        isDefault,
                        surfaceTint,
                        accentColor,
                        labelColor,
                        iconReadyCount,
                    ) {
                        snapshotCache.buildCacheKey(
                            pageIndex = slotIndex,
                            items = pageItems,
                            gridSize = gridSize,
                            showLabels = showHomeAppLabels,
                            isDefaultHomePage = isDefault,
                            surfaceTint = surfaceTint,
                            accentColor = accentColor,
                            labelColor = labelColor,
                            iconReadyCount = iconReadyCount,
                        )
                    }
                    val frozenBitmap = remember(cacheKey) {
                        snapshotCache.getOrRender(
                            cacheKey = cacheKey,
                            items = pageItems,
                            gridSize = gridSize,
                            showLabels = showHomeAppLabels,
                            isDefaultHomePage = isDefault,
                            surfaceTint = surfaceTint,
                            accentColor = accentColor,
                            labelColor = labelColor,
                            placeholderFill = placeholderFill,
                            getCachedIcon = getCachedIcon,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = carouselScale
                                scaleY = carouselScale
                                alpha = carouselAlpha
                                translationX = if (isBeingDragged) dragOffsetXPx else 0f
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        // Card top action strip: Default Home toggle + page badge + Delete page
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            val homeToggleCd = if (isDefault) {
                                stringResource(R.string.cd_is_default_home_page, slotIndex + 1)
                            } else {
                                stringResource(R.string.cd_set_default_home_page, slotIndex + 1)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                IconButton(
                                    onClick = {
                                        HapticsHelper.playClick(view, haptic)
                                        onSetDefaultHomePage(slotIndex)
                                    },
                                    modifier = Modifier.testTag("overview_home_toggle_$slotIndex"),
                                ) {
                                    Icon(
                                        imageVector = if (isDefault) Icons.Rounded.Home else Icons.Outlined.Home,
                                        contentDescription = homeToggleCd,
                                        tint = if (isDefault) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(22.dp),
                                    )
                                }

                                if (isDefault) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.overview_main_page_badge),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }

                            if (canDelete) {
                                IconButton(
                                    onClick = {
                                        HapticsHelper.playSubtleTick(view, haptic)
                                        pendingDeletePage = slotIndex
                                    },
                                    modifier = Modifier.testTag("overview_delete_page_$slotIndex"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(
                                            R.string.cd_delete_home_page,
                                            slotIndex + 1,
                                        ),
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.width(48.dp))
                            }
                        }

                        // Rounded frozen-snapshot page card with tap-to-open & long-press drag reorder
                        val cardShape = RoundedCornerShape(32.dp)
                        val borderColor = when {
                            isBeingDragged -> MaterialTheme.colorScheme.primary
                            isDefault -> MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
                            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
                        }
                        val borderWidth = if (isBeingDragged || isDefault) 2.dp else 1.dp

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(cardShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.92f))
                                .border(borderWidth, borderColor, cardShape)
                                .clickable {
                                    HapticsHelper.playSubtleTick(view, haptic)
                                    onSelectPage(slotIndex)
                                }
                                .pointerInput(slotIndex, safePageCount) {
                                    if (safePageCount <= 1) return@pointerInput
                                    var activeDraggedPage = slotIndex
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            activeDraggedPage = slotIndex
                                            draggingPageIndex = slotIndex
                                            dragOffsetXPx = 0f
                                            HapticsHelper.playLongPress(view, haptic)
                                        },
                                        onDragEnd = {
                                            draggingPageIndex = null
                                            dragOffsetXPx = 0f
                                        },
                                        onDragCancel = {
                                            draggingPageIndex = null
                                            dragOffsetXPx = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffsetXPx += dragAmount.x
                                            val total = currentSafePageCount
                                            if (dragOffsetXPx > reorderThresholdPx && activeDraggedPage < total - 1) {
                                                val nextIdx = activeDraggedPage + 1
                                                currentOnReorderPages(activeDraggedPage, nextIdx)
                                                activeDraggedPage = nextIdx
                                                draggingPageIndex = nextIdx
                                                dragOffsetXPx = 0f
                                                HapticsHelper.playSubtleTick(view, haptic)
                                                scope.launch {
                                                    pagerState.animateScrollToPage(nextIdx)
                                                }
                                            } else if (dragOffsetXPx < -reorderThresholdPx && activeDraggedPage > 0) {
                                                val prevIdx = activeDraggedPage - 1
                                                currentOnReorderPages(activeDraggedPage, prevIdx)
                                                activeDraggedPage = prevIdx
                                                draggingPageIndex = prevIdx
                                                dragOffsetXPx = 0f
                                                HapticsHelper.playSubtleTick(view, haptic)
                                                scope.launch {
                                                    pagerState.animateScrollToPage(prevIdx)
                                                }
                                            }
                                        },
                                    )
                                }
                                .testTag("overview_page_card_$slotIndex"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                bitmap = frozenBitmap,
                                contentDescription = stringResource(
                                    R.string.cd_overview_page_preview,
                                    slotIndex + 1,
                                ),
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.fillMaxSize(),
                            )

                            if (isEmpty) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.88f),
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ) {
                                    Text(
                                        text = stringResource(R.string.overview_empty_page_label),
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // RepixelUI Settings pill (left-aligned) + page indicator dots (centered) inside the carousel space
            Box(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                RepixelEditPill(
                    visible = true,
                    onClick = onOpenSettings,
                    modifier = Modifier.align(Alignment.CenterStart),
                )

                if (safePageCount > 1) {
                    ExpressivePageIndicator(
                        pagerState = pagerState,
                        pageCount = safePageCount,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .testTag("overview_page_indicator"),
                    )
                }
            }

            // Bottom thumb-reachable action bar (only shown when > 1 page exists: reorder + delete)
            if (safePageCount > 1) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            if (activeRealPage > 0) {
                                val target = activeRealPage - 1
                                HapticsHelper.playSubtleTick(view, haptic)
                                onReorderPages(activeRealPage, target)
                                scope.launch { pagerState.animateScrollToPage(target) }
                            }
                        },
                        enabled = activeRealPage > 0,
                        modifier = Modifier.testTag("overview_move_left_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_move_page_left),
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    if (canDeleteActivePage) {
                        Spacer(modifier = Modifier.width(10.dp))
                        FilledTonalButton(
                            onClick = {
                                HapticsHelper.playSubtleTick(view, haptic)
                                pendingDeletePage = activeRealPage
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("overview_delete_active_page_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.overview_delete_confirm_action),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))
                    FilledTonalIconButton(
                        onClick = {
                            if (activeRealPage < safePageCount - 1) {
                                val target = activeRealPage + 1
                                HapticsHelper.playSubtleTick(view, haptic)
                                onReorderPages(activeRealPage, target)
                                scope.launch { pagerState.animateScrollToPage(target) }
                            }
                        },
                        enabled = activeRealPage < safePageCount - 1,
                        modifier = Modifier.testTag("overview_move_right_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = stringResource(R.string.cd_move_page_right),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.overview_reorder_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }

        // Compact, thumb-reachable bottom confirmation dialog before deleting a home page
        val pageToDelete = pendingDeletePage
        if (pageToDelete != null && safePageCount > 1) {
            BackHandler { pendingDeletePage = null }
        }

        AnimatedVisibility(
            visible = pageToDelete != null && safePageCount > 1,
            enter = fadeIn(animationSpec = tween(160)),
            exit = fadeOut(animationSpec = tween(130)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.28f))
                    .pointerInput(Unit) {
                        detectTapGestures { pendingDeletePage = null }
                    }
                    .testTag("overview_delete_dialog_scrim"),
            )
        }

        AnimatedVisibility(
            visible = pageToDelete != null && safePageCount > 1,
            enter = fadeIn(animationSpec = tween(160)) + slideInVertically(
                initialOffsetY = { it / 2 },
                animationSpec = spring(
                    dampingRatio = 0.86f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ),
            exit = fadeOut(animationSpec = tween(120)) + slideOutVertically(
                targetOffsetY = { it / 2 },
                animationSpec = tween(120),
            ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            val confirmPageIdx = (pageToDelete ?: 0).coerceIn(0, (safePageCount - 1).coerceAtLeast(0))
            val confirmPageHasItems = itemsByPage[confirmPageIdx]?.isNotEmpty() == true

            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 2.dp,
                shadowElevation = 6.dp,
                border = BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("overview_delete_confirm_dialog"),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    R.string.overview_delete_confirm_title,
                                    confirmPageIdx + 1,
                                ),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (confirmPageHasItems) {
                                    stringResource(R.string.overview_delete_confirm_message_populated)
                                } else {
                                    stringResource(R.string.overview_delete_confirm_message_empty)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalButton(
                            onClick = {
                                HapticsHelper.playSubtleTick(view, haptic)
                                pendingDeletePage = null
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("overview_delete_cancel_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.overview_delete_cancel_action),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Medium,
                                ),
                            )
                        }

                        Button(
                            onClick = {
                                HapticsHelper.playClick(view, haptic)
                                pendingDeletePage = null
                                onDeleteEmptyPage(confirmPageIdx)
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("overview_delete_confirm_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.overview_delete_confirm_action),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}
