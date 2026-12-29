package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.ContentScale
import com.example.R
import com.example.model.AppIconSizeOption
import com.example.model.AppInfo
import com.example.model.CellItem
import com.example.model.HomeGridSize
import com.example.model.ProcessedAppIcon
import com.example.model.ResolvedHomeItem
import com.example.ui.util.HapticsHelper
import kotlinx.coroutines.delay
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
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.94f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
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
 *
 * Features:
 * - Top-right bar with contextual A–Z alphabetical sort button (Home-Only mode) + capsule "Done".
 * - HorizontalPager of GPU-scaled (~0.75x) native grid previews reusing [IconCache] (zero per-frame blur).
 * - Long-press + horizontal drag page reordering without conflicting with normal pager swiping.
 * - Default home page indicator & selector, page deletion confirmation, and trailing "+" ghost card.
 * - Persistent "RepixelUI" pill above a 4-tile rounded-square Expressive action row occupying the Dock footprint.
 */
@Composable
fun PageOverviewCarousel(
    items: List<ResolvedHomeItem>,
    pageCount: Int,
    initialPage: Int,
    defaultHomePage: Int,
    gridSize: HomeGridSize,
    showHomeAppLabels: Boolean,
    snapshotCache: HomePageSnapshotCache? = null,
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
    isHomeOnly: Boolean = false,
    isAutoArrangeEnabled: Boolean = false,
    onAddPage: () -> Int = { pageCount },
    onToggleAutoArrange: (Boolean) -> Unit = {},
    onOpenWallpaperPicker: () -> Unit = {},
    onOpenWidgetsPicker: ((Int) -> Unit)? = null,
    allowDeletePopulatedPages: Boolean = true,
    iconSizeOption: AppIconSizeOption = AppIconSizeOption.MEDIUM,
    homeGridSizePx: Size? = null,
    bottomChromeClearanceDp: Dp = 0.dp,
    widgets: List<CellItem.Widget> = emptyList(),
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val safePageCount = pageCount.coerceAtLeast(1)
    val showTrailingAddCard = !(isHomeOnly && isAutoArrangeEnabled)
    val totalCarouselSlots = if (showTrailingAddCard) safePageCount + 1 else safePageCount
    val clampedInitial = initialPage.coerceIn(0, safePageCount - 1)
    val pagerState = rememberPagerState(
        initialPage = clampedInitial,
        pageCount = { totalCarouselSlots },
    )

    var pendingDeletePage by remember { mutableStateOf<Int?>(null) }
    var noticeNonce by remember { mutableIntStateOf(0) }
    var noticeText by remember { mutableStateOf("") }
    var noticeTestTag by remember { mutableStateOf("overview_coming_soon_banner") }
    var showNoticeBanner by remember { mutableStateOf(false) }

    val comingSoonLabel = stringResource(R.string.overview_coming_soon)
    val autoArrangeOnNotice = stringResource(R.string.overview_auto_arrange_enabled_notice)
    val autoArrangeOffNotice = stringResource(R.string.overview_auto_arrange_disabled_notice)

    LaunchedEffect(noticeNonce) {
        if (noticeNonce > 0) {
            showNoticeBanner = true
            delay(1800L)
            showNoticeBanner = false
        }
    }

    BackHandler(onBack = onDismissToHome)

    // Pre-warm icons into the shared LRU icon cache so every native scaled preview is instant
    LaunchedEffect(items) {
        for (item in items) {
            if (getCachedIcon(item.app) == null) {
                loadIcon(item.app)
            }
        }
    }

    LaunchedEffect(safePageCount, totalCarouselSlots) {
        val maxValidSlot = (totalCarouselSlots - 1).coerceAtLeast(0)
        if (pagerState.currentPage > maxValidSlot) {
            pagerState.scrollToPage((safePageCount - 1).coerceAtLeast(0))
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

    val isOnAddPageSlot = showTrailingAddCard && pagerState.currentPage >= safePageCount
    val activeRealPage = pagerState.currentPage.coerceIn(0, safePageCount - 1)

    // Preserve the exact real Home Screen grid dimensions and aspect ratio so previews never stretch
    val referenceGridWidthDp: Dp
    val referenceGridHeightDp: Dp
    if (homeGridSizePx != null && homeGridSizePx.width > 10f && homeGridSizePx.height > 10f) {
        referenceGridWidthDp = with(density) { homeGridSizePx.width.toDp() }
        referenceGridHeightDp = with(density) { homeGridSizePx.height.toDp() }
    } else {
        referenceGridWidthDp = 340.dp
        referenceGridHeightDp = (340f * gridSize.rows.toFloat() / gridSize.columns.toFloat()).dp
    }
    val gridAspectRatio = (referenceGridWidthDp.value / referenceGridHeightDp.value)
        .coerceIn(0.42f, 1.25f)

    val scrimColor = MaterialTheme.colorScheme.scrim
    val carouselScrim = remember(scrimColor) {
        Brush.verticalGradient(
            0.0f to scrimColor.copy(alpha = 0.30f),
            0.70f to scrimColor.copy(alpha = 0.22f),
            1.0f to scrimColor.copy(alpha = 0.34f),
        )
    }

    val anyModalOpen = pendingDeletePage != null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(carouselScrim)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("page_overview_carousel"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 8.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar: page counter on left, contextual A-Z (Home-Only) + Done capsule on top-right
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
                        text = if (isOnAddPageSlot) {
                            stringResource(R.string.overview_add_page_label)
                        } else {
                            stringResource(R.string.cd_page_indicator, activeRealPage + 1, safePageCount)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isHomeOnly) {
                        val toggleCornerRadius by animateDpAsState(
                            targetValue = if (isAutoArrangeEnabled) 14.dp else 24.dp,
                            animationSpec = spring(
                                dampingRatio = 0.78f,
                                stiffness = Spring.StiffnessMedium,
                            ),
                            label = "auto_arrange_toggle_corner",
                        )
                        val autoArrangeCd = if (isAutoArrangeEnabled) {
                            stringResource(R.string.cd_overview_auto_arrange_on)
                        } else {
                            stringResource(R.string.cd_overview_auto_arrange_off)
                        }
                        FilledIconToggleButton(
                            checked = isAutoArrangeEnabled,
                            onCheckedChange = { nextChecked ->
                                HapticsHelper.playClick(view, haptic)
                                onToggleAutoArrange(nextChecked)
                                noticeText = if (nextChecked) autoArrangeOnNotice else autoArrangeOffNotice
                                noticeTestTag = "overview_auto_arrange_notice_banner"
                                noticeNonce++
                            },
                            shape = RoundedCornerShape(toggleCornerRadius),
                            colors = IconButtonDefaults.filledIconToggleButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                checkedContainerColor = MaterialTheme.colorScheme.primary,
                                checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier
                                .semantics { contentDescription = autoArrangeCd }
                                .testTag("overview_auto_arrange_toggle"),
                        ) {
                            Text(
                                text = stringResource(R.string.overview_auto_arrange_symbol),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                                maxLines = 1,
                            )
                        }
                    }

                    FilledTonalButton(
                        onClick = {
                            HapticsHelper.playSubtleTick(view, haptic)
                            onDismissToHome()
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("overview_done_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.edit_mode_done),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Horizontal carousel of ~0.75x GPU-scaled native Compose grid page previews + trailing "+" card
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val actionStripHeight = 48.dp
                val availableCardHeight = (maxHeight - actionStripHeight).coerceAtLeast(64.dp)
                val availableCardWidth = (maxWidth - 72.dp).coerceAtLeast(96.dp)

                // Target ~0.75f zoom of the live home grid while respecting container bounds
                val targetMaxWidth = (referenceGridWidthDp * 0.75f).coerceAtMost(availableCardWidth)
                val targetMaxHeight = (referenceGridHeightDp * 0.75f).coerceAtMost(availableCardHeight)

                val fittedCardWidth: Dp
                val fittedCardHeight: Dp
                if (targetMaxWidth.value / targetMaxHeight.value > gridAspectRatio) {
                    fittedCardHeight = targetMaxHeight
                    fittedCardWidth = (targetMaxHeight.value * gridAspectRatio).dp.coerceAtLeast(64.dp)
                } else {
                    fittedCardWidth = targetMaxWidth
                    fittedCardHeight = (targetMaxWidth.value / gridAspectRatio).dp.coerceAtLeast(64.dp)
                }

                val pagerSlotWidth = maxOf(fittedCardWidth, 168.dp).coerceAtMost(availableCardWidth)
                val horizontalPeek = ((maxWidth - pagerSlotWidth) / 2f)
                    .coerceIn(24.dp, maxWidth * 0.34f)
                val cardWidthPx = with(density) { pagerSlotWidth.toPx() }.coerceAtLeast(160f)
                val reorderThresholdPx = cardWidthPx * 0.42f
                val previewScale = (fittedCardWidth.value / referenceGridWidthDp.value)
                    .coerceIn(0.18f, 0.85f)

                val currentSafePageCount by rememberUpdatedState(safePageCount)
                val currentOnReorderPages by rememberUpdatedState(onReorderPages)

                HorizontalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(horizontal = horizontalPeek),
                    pageSpacing = 14.dp,
                    userScrollEnabled = draggingPageIndex == null && !anyModalOpen,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("overview_carousel_pager"),
                ) { slotIndex ->
                    val pageOffset = ((pagerState.currentPage - slotIndex) + pagerState.currentPageOffsetFraction)
                        .coerceIn(-1f, 1f)
                    val absOffset = abs(pageOffset)
                    val isAddSlot = showTrailingAddCard && slotIndex == safePageCount
                    val isBeingDragged = !isAddSlot && draggingPageIndex == slotIndex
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

                    if (isAddSlot) {
                        val addPageCd = stringResource(R.string.cd_overview_add_page)
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = carouselScale
                                    scaleY = carouselScale
                                    alpha = carouselAlpha
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Spacer(modifier = Modifier.height(actionStripHeight))

                            val ghostShape = RoundedCornerShape(28.dp)
                            Box(
                                modifier = Modifier
                                    .size(width = fittedCardWidth, height = fittedCardHeight)
                                    .clip(ghostShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.56f))
                                    .border(
                                        width = 1.5.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.82f),
                                        shape = ghostShape,
                                    )
                                    .semantics { contentDescription = addPageCd }
                                    .clickable(
                                        role = Role.Button,
                                        onClickLabel = addPageCd,
                                    ) {
                                        HapticsHelper.playClick(view, haptic)
                                        val createdPage = onAddPage().coerceAtLeast(0)
                                        scope.launch {
                                            pagerState.animateScrollToPage(createdPage)
                                        }
                                    }
                                    .testTag("overview_add_page_card"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(56.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = null,
                                                modifier = Modifier.size(28.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = stringResource(R.string.overview_add_page_button),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.Medium,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        val pageItems = itemsByPage[slotIndex].orEmpty()
                        val pageWidgets = remember(widgets, slotIndex) {
                            if (widgets.isEmpty()) emptyList() else widgets.filter { it.page == slotIndex }
                        }
                        val isDefault = slotIndex == defaultHomePage
                        val isEmpty = pageItems.isEmpty() && pageWidgets.isEmpty()
                        val canDelete = safePageCount > 1 && (allowDeletePopulatedPages || isEmpty)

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
                            // Card top action strip: Default Home toggle + Main badge + Delete page
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(actionStripHeight),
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

                            // Rounded exact-aspect-ratio page preview card with long-press-only horizontal drag reorder
                            val cardShape = RoundedCornerShape(28.dp)
                            val borderColor = when {
                                isBeingDragged -> MaterialTheme.colorScheme.primary
                                isDefault -> MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
                            }
                            val borderWidth = if (isBeingDragged || isDefault) 2.dp else 1.dp
                            val previewCardCd = stringResource(
                                R.string.cd_overview_page_preview,
                                slotIndex + 1,
                            )

                            Box(
                                modifier = Modifier
                                    .size(width = fittedCardWidth, height = fittedCardHeight)
                                    .clip(cardShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f))
                                    .border(borderWidth, borderColor, cardShape)
                                    .semantics { contentDescription = previewCardCd }
                                    .clickable {
                                        if (draggingPageIndex == null) {
                                            HapticsHelper.playSubtleTick(view, haptic)
                                            onSelectPage(slotIndex)
                                        }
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
                                NativeScaledPagePreviewGrid(
                                    pageItems = pageItems,
                                    pageWidgets = pageWidgets,
                                    gridSize = gridSize,
                                    iconSizeOption = iconSizeOption,
                                    showHomeAppLabels = showHomeAppLabels,
                                    referenceWidth = referenceGridWidthDp,
                                    referenceHeight = referenceGridHeightDp,
                                    scale = previewScale,
                                    loadIcon = loadIcon,
                                    getCachedIcon = getCachedIcon,
                                    modifier = Modifier.testTag("overview_native_grid_preview_$slotIndex"),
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
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Subtle status pill (non-blocking feedback for Coming Soon and Auto-arrange state changes)
            AnimatedVisibility(
                visible = showNoticeBanner && noticeText.isNotEmpty(),
                enter = fadeIn(tween(150)) + scaleIn(
                    initialScale = 0.90f,
                    animationSpec = spring(
                        dampingRatio = 0.82f,
                        stiffness = Spring.StiffnessMedium,
                    ),
                ),
                exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.92f, animationSpec = tween(140)),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .padding(bottom = 6.dp)
                        .testTag(noticeTestTag),
                ) {
                    Text(
                        text = noticeText,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }

            // RepixelUI pill kept visible above the bottom action zone + page indicator dots
            Box(
                modifier = Modifier
                    .widthIn(max = LAUNCHER_BAR_MAX_WIDTH)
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

            Spacer(modifier = Modifier.height(10.dp))

            // 4 Material 3 Expressive rounded-square action buttons occupying the Dock footprint
            Row(
                modifier = Modifier
                    .widthIn(max = LAUNCHER_BAR_MAX_WIDTH)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("overview_bottom_actions_row"),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OverviewActionTile(
                    icon = Icons.Rounded.Wallpaper,
                    label = stringResource(R.string.overview_action_wallpaper),
                    contentDescription = stringResource(R.string.cd_overview_action_wallpaper),
                    onClick = {
                        HapticsHelper.playClick(view, haptic)
                        onOpenWallpaperPicker()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("overview_action_wallpaper"),
                )
                OverviewActionTile(
                    icon = Icons.Rounded.Settings,
                    label = stringResource(R.string.overview_action_home_settings),
                    contentDescription = stringResource(R.string.cd_overview_action_home_settings),
                    onClick = {
                        HapticsHelper.playClick(view, haptic)
                        onOpenSettings()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("overview_action_home_settings"),
                )
                OverviewActionTile(
                    icon = Icons.Rounded.Widgets,
                    label = stringResource(R.string.overview_action_widgets),
                    contentDescription = stringResource(R.string.cd_overview_action_widgets),
                    onClick = {
                        if (onOpenWidgetsPicker != null) {
                            HapticsHelper.playClick(view, haptic)
                            onOpenWidgetsPicker(pagerState.currentPage.coerceIn(0, safePageCount - 1))
                        } else {
                            HapticsHelper.playSubtleTick(view, haptic)
                            noticeText = comingSoonLabel
                            noticeTestTag = "overview_coming_soon_banner"
                            noticeNonce++
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("overview_action_widgets"),
                )
                OverviewActionTile(
                    icon = Icons.Rounded.GridView,
                    label = stringResource(R.string.overview_action_grid),
                    contentDescription = stringResource(R.string.cd_overview_action_grid),
                    onClick = {
                        HapticsHelper.playSubtleTick(view, haptic)
                        noticeText = comingSoonLabel
                        noticeTestTag = "overview_coming_soon_banner"
                        noticeNonce++
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("overview_action_grid"),
                )
            }
        }

        // Thumb-reachable confirmation dialog before deleting a home page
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
                color = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 0.dp,
                shadowElevation = 6.dp,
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
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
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

@Composable
private fun OverviewActionTile(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tileShape = RoundedCornerShape(20.dp)
    Surface(
        onClick = onClick,
        shape = tileShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .heightIn(min = 78.dp)
            .semantics { this.contentDescription = contentDescription },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    lineHeight = 13.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Lightweight, non-interactive native Compose grid rendered at the exact full-size Home Screen
 * grid dimensions ([referenceWidth] x [referenceHeight]) and uniformly scaled via GPU
 * [graphicsLayer] ([scale]) so app icons and labels stay razor-sharp with zero stretching.
 */
@Composable
private fun NativeScaledPagePreviewGrid(
    pageItems: List<ResolvedHomeItem>,
    pageWidgets: List<CellItem.Widget> = emptyList(),
    gridSize: HomeGridSize,
    iconSizeOption: AppIconSizeOption,
    showHomeAppLabels: Boolean,
    referenceWidth: Dp,
    referenceHeight: Dp,
    scale: Float,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    modifier: Modifier = Modifier,
) {
    val rows = gridSize.rows
    val columns = gridSize.columns
    val itemsByCell = remember(pageItems) {
        pageItems.associateBy { it.placement.column to it.placement.row }
    }

    val columnSpacing = if (columns >= 5) 4.dp else 6.dp
    val innerHorizontalPadding = 8.dp
    val innerVerticalPadding = 10.dp
    val usableWidth = (referenceWidth - innerHorizontalPadding * 2).coerceAtLeast(160.dp)
    val usableHeight = (referenceHeight - innerVerticalPadding * 2).coerceAtLeast(180.dp)
    val cellWidth = ((usableWidth - columnSpacing * (columns - 1)) / columns).coerceAtLeast(44.dp)
    val rowSlotHeight = (usableHeight / rows).coerceAtLeast(48.dp)

    val adaptedVerticalPadding = when {
        !showHomeAppLabels -> if (rowSlotHeight < 82.dp) 2.dp else 4.dp
        rows >= 7 -> 0.dp
        rowSlotHeight < 92.dp -> 1.dp
        else -> 2.dp
    }
    val homeLabelStyle = IconLabelTokens.resolveHomeLabelStyle(gridSize)
    val adaptedLabelSpacing = IconLabelTokens.ICON_TO_LABEL_SPACING
    val labelLineHeightDp = with(LocalDensity.current) { homeLabelStyle.lineHeight.toDp() }
    val reservedVerticalSpace = IconLabelTokens.resolveHomeReservedVerticalSpace(
        labelLineHeightDp = labelLineHeightDp,
        showHomeAppLabels = showHomeAppLabels,
        verticalPadding = adaptedVerticalPadding,
        labelSpacing = adaptedLabelSpacing,
    )
    val iconSize = resolveGridIconSize(
        gridSize = gridSize,
        iconSizeOption = iconSizeOption,
        cellWidth = cellWidth,
        maxCellHeight = rowSlotHeight - reservedVerticalSpace,
    )

    Box(
        modifier = modifier
            .requiredSize(width = referenceWidth, height = referenceHeight)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .padding(horizontal = innerHorizontalPadding, vertical = innerVerticalPadding)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.TopStart,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            for (row in 0 until rows) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(columnSpacing),
                ) {
                    for (col in 0 until columns) {
                        val item = itemsByCell[col to row]
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (item != null) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = adaptedVerticalPadding),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    AppIconGraphic(
                                        app = item.app,
                                        loadIcon = loadIcon,
                                        getCachedIcon = getCachedIcon,
                                        size = iconSize,
                                        showDynamicClockSeconds = false,
                                    )
                                    if (showHomeAppLabels) {
                                        Spacer(modifier = Modifier.height(adaptedLabelSpacing))
                                        Text(
                                            text = item.app.label,
                                            style = homeLabelStyle,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 4.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Lightweight Material 3 Expressive preview cards for widgets (zero AppWidgetHostView overhead)
        if (pageWidgets.isNotEmpty()) {
            val cellStepX = cellWidth + columnSpacing
            val cellStepY = rowSlotHeight
            pageWidgets.forEach { widget ->
                val safeSpanX = widget.spanX.coerceIn(1, columns)
                val safeSpanY = widget.spanY.coerceIn(1, rows)
                val safeCol = widget.col.coerceIn(0, (columns - safeSpanX).coerceAtLeast(0))
                val safeRow = widget.row.coerceIn(0, (rows - safeSpanY).coerceAtLeast(0))
                val cardWidth = cellWidth * safeSpanX + columnSpacing * (safeSpanX - 1)
                val cardHeight = rowSlotHeight * safeSpanY
                val cachedSourceIcon = widget.sourceApp?.let { getCachedIcon(it) }
                val title = widget.label.ifBlank {
                    widget.sourceApp?.label ?: widget.sourcePackageName.substringAfterLast('.')
                }
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.94f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .offset(x = cellStepX * safeCol, y = cellStepY * safeRow)
                        .size(width = cardWidth, height = cardHeight)
                        .padding(4.dp)
                        .testTag("overview_widget_preview_${widget.id}"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (cachedSourceIcon != null) {
                                Image(
                                    bitmap = cachedSourceIcon.bitmap,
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
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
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
                                    safeSpanX,
                                    safeSpanY,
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
}
