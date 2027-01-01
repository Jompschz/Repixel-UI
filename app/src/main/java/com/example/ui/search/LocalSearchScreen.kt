package com.example.ui.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.R
import com.example.model.AppIconSizeOption
import com.example.model.AppInfo
import com.example.model.HomeGridSize
import com.example.model.ProcessedAppIcon
import com.example.search.LocalSearchResult
import com.example.search.LocalSearchSection
import com.example.search.LocalSearchSource
import com.example.search.LocalSearchUiState
import com.example.search.SearchHistoryEntry
import com.example.ui.components.AppIconGraphic
import com.example.ui.components.IconLabelTokens
import com.example.ui.components.relativeBoundsTo
import com.example.ui.components.resolveGridIconSize
import com.example.ui.theme.GoogleSansFlexFontFamily
import com.example.ui.theme.LocalPixelPalette
import com.example.ui.util.RepixelHaptics
import kotlin.math.abs

private val SEARCH_RESULTS_BOTTOM_PADDING_DP = 128.dp
private const val TOP_APPS_SLOT_COUNT = 4
private const val HISTORY_COLLAPSED_COUNT = 3
private const val HISTORY_EXPANDED_COUNT = 7

/**
 * Full-height modular local search surface rendered inside the unified Drawer/Search container
 * when [com.example.search.DrawerSurfaceMode.SEARCH] is active.
 *
 * Vertical scrolling dismisses the IME smoothly while keeping the user inside search mode, and is
 * fully isolated from the drawer's drag-to-dismiss gesture handlers.
 */
@Composable
fun LocalSearchScreen(
    searchState: LocalSearchUiState,
    gridSize: HomeGridSize,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    rootCoordinates: () -> LayoutCoordinates?,
    onAppClick: (AppInfo) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onShowAppContextMenu: ((AppInfo, Rect) -> Unit)? = null,
    onResultClick: ((LocalSearchResult) -> Unit)? = null,
    isSearchInputFocused: (() -> Boolean)? = null,
    searchQuery: String = searchState.query,
    iconSizeOption: AppIconSizeOption = AppIconSizeOption.MEDIUM,
    recentApps: List<AppInfo> = emptyList(),
    dockFallbackApps: List<AppInfo> = emptyList(),
    recentShortcuts: List<LocalSearchResult.Shortcut> = emptyList(),
    onShortcutClick: ((LocalSearchResult.Shortcut) -> Unit)? = null,
    searchHistory: List<SearchHistoryEntry> = emptyList(),
    onHistoryEntryClick: ((SearchHistoryEntry) -> Unit)? = null,
    showAllAppsWhenBlank: Boolean = false,
    showAppLabels: Boolean = true,
    contentBottomPadding: Dp = SEARCH_RESULTS_BOTTOM_PADDING_DP,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()
    val currentIsSearchInputFocused by rememberUpdatedState(isSearchInputFocused)
    val keyboardDismissSlopPx = with(density) { 6.dp.toPx() }

    // Scroll hides keyboard without closing SEARCH mode and without delegating to drawer drag-to-dismiss.
    val searchKeyboardDismissConnection = remember(view, focusManager, keyboardController, keyboardDismissSlopPx) {
        var accumulatedDy = 0f
        var dismissedDuringScroll = false
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && !dismissedDuringScroll) {
                    val isImeVisible = ViewCompat.getRootWindowInsets(view)
                        ?.isVisible(WindowInsetsCompat.Type.ime()) == true
                    val isFocused = currentIsSearchInputFocused?.invoke() == true
                    if (!isImeVisible && !isFocused) {
                        dismissedDuringScroll = true
                        accumulatedDy = 0f
                    } else {
                        accumulatedDy += available.y
                        if (abs(accumulatedDy) >= keyboardDismissSlopPx) {
                            dismissedDuringScroll = true
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                        }
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                dismissedDuringScroll = false
                accumulatedDy = 0f
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                dismissedDuringScroll = false
                accumulatedDy = 0f
                return Velocity.Zero
            }
        }
    }

    val pixelPalette = LocalPixelPalette.current
    val primaryTextColor = pixelPalette.drawerContent
    val secondaryTextColor = if (pixelPalette.isSystemPaletteActive) {
        pixelPalette.drawerContent.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val sectionCardColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f)
    val columns = gridSize.columns.coerceIn(4, 5)

    val isQueryBlank = searchQuery.isBlank()
    val hasActiveQueryResults = !isQueryBlank && searchState.query.isNotBlank()
    val matchedTopApps = remember(hasActiveQueryResults, searchState) {
        if (!hasActiveQueryResults) {
            emptyList()
        } else {
            searchState.sections
                .asSequence()
                .filter { it.source == LocalSearchSource.APPS }
                .flatMap { it.results.asSequence() }
                .filterIsInstance<LocalSearchResult.App>()
                .map { it.app }
                .take(TOP_APPS_SLOT_COUNT)
                .toList()
        }
    }
    val nonAppSections = remember(hasActiveQueryResults, searchState) {
        if (!hasActiveQueryResults) {
            emptyList()
        } else {
            searchState.sections.filter { it.source != LocalSearchSource.APPS }
        }
    }

    val blankStateApps = remember(recentApps, dockFallbackApps) {
        (recentApps + dockFallbackApps)
            .distinctBy { it.componentKey }
            .take(TOP_APPS_SLOT_COUNT)
    }
    val isShowingRecents = isQueryBlank && recentApps.isNotEmpty()
    val topSlotApps = if (isQueryBlank) blankStateApps else matchedTopApps
    val showTopSlotBlock = topSlotApps.isNotEmpty()
    val showRecentShortcuts = isQueryBlank && !showAllAppsWhenBlank && recentShortcuts.isNotEmpty()
    val showSearchHistory = isQueryBlank && !showAllAppsWhenBlank && searchHistory.isNotEmpty()
    val hasSectionsBelow = showRecentShortcuts ||
        showSearchHistory ||
        (showAllAppsWhenBlank && isQueryBlank && searchState.sections.isNotEmpty()) ||
        (!isQueryBlank && nonAppSections.isNotEmpty())
    val showDiscreteEmptyState = !isQueryBlank &&
        searchState.query == searchQuery &&
        !searchState.isSearching &&
        matchedTopApps.isEmpty() &&
        nonAppSections.isEmpty()

    var isHistoryExpanded by remember(isQueryBlank) { mutableStateOf(false) }

    var lastRenderedTopApps by remember { mutableStateOf(topSlotApps) }
    var lastRenderedTopWasBlank by remember { mutableStateOf(isQueryBlank) }
    var lastRenderedTopHasRecents by remember { mutableStateOf(isShowingRecents) }
    if (topSlotApps.isNotEmpty()) {
        lastRenderedTopApps = topSlotApps
        lastRenderedTopWasBlank = isQueryBlank
        lastRenderedTopHasRecents = isShowingRecents
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("local_search_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                top = 4.dp,
                bottom = contentBottomPadding,
            ),
            verticalArrangement = Arrangement.Top,
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(searchKeyboardDismissConnection)
                .testTag("local_search_results_list"),
        ) {
            item(
                key = "local_search_top_apps_block",
                contentType = "top_apps",
            ) {
                AnimatedVisibility(
                    visible = showTopSlotBlock,
                    enter = fadeIn(animationSpec = tween(durationMillis = 180)) +
                        expandVertically(animationSpec = tween(durationMillis = 200)),
                    exit = fadeOut(animationSpec = tween(durationMillis = 150)) +
                        shrinkVertically(animationSpec = tween(durationMillis = 180)),
                ) {
                    LocalSearchTopAppsBlock(
                        apps = lastRenderedTopApps.take(TOP_APPS_SLOT_COUNT),
                        isBlankMode = lastRenderedTopWasBlank,
                        hasRecentApps = lastRenderedTopHasRecents,
                        gridSize = gridSize,
                        iconSizeOption = iconSizeOption,
                        cardColor = sectionCardColor,
                        primaryTextColor = primaryTextColor,
                        secondaryTextColor = secondaryTextColor,
                        showAppLabels = showAppLabels,
                        loadIcon = loadIcon,
                        getCachedIcon = getCachedIcon,
                        rootCoordinates = rootCoordinates,
                        onAppClick = onAppClick,
                        onAppLongClick = onAppLongClick,
                        onShowAppContextMenu = onShowAppContextMenu,
                        modifier = Modifier.padding(bottom = if (hasSectionsBelow) 14.dp else 0.dp),
                    )
                }
            }

            if (showRecentShortcuts) {
                item(
                    key = "local_search_recent_shortcuts_section",
                    contentType = "recent_shortcuts",
                ) {
                    LocalSearchRecentShortcutsBlock(
                        shortcuts = recentShortcuts,
                        loadIcon = loadIcon,
                        getCachedIcon = getCachedIcon,
                        cardColor = sectionCardColor,
                        primaryTextColor = primaryTextColor,
                        secondaryTextColor = secondaryTextColor,
                        onShortcutClick = { shortcut ->
                            onShortcutClick?.invoke(shortcut) ?: onResultClick?.invoke(shortcut)
                        },
                        modifier = Modifier.padding(bottom = if (showSearchHistory) 14.dp else 0.dp),
                    )
                }
            }

            if (showSearchHistory) {
                item(
                    key = "local_search_history_section",
                    contentType = "search_history",
                ) {
                    LocalSearchHistoryBlock(
                        entries = searchHistory.take(HISTORY_EXPANDED_COUNT),
                        isExpanded = isHistoryExpanded,
                        onToggleExpanded = { isHistoryExpanded = !isHistoryExpanded },
                        cardColor = sectionCardColor,
                        primaryTextColor = primaryTextColor,
                        secondaryTextColor = secondaryTextColor,
                        onEntryClick = { entry -> onHistoryEntryClick?.invoke(entry) },
                    )
                }
            }

            if (showAllAppsWhenBlank && isQueryBlank) {
                items(
                    items = searchState.sections,
                    key = { section -> "search_section_${section.source.name}" },
                    contentType = { section -> section.source },
                ) { section ->
                    LocalSearchSectionBlock(
                        section = section,
                        gridSize = gridSize,
                        iconSizeOption = iconSizeOption,
                        columns = columns,
                        cardColor = sectionCardColor,
                        primaryTextColor = primaryTextColor,
                        secondaryTextColor = secondaryTextColor,
                        showAppLabels = showAppLabels,
                        loadIcon = loadIcon,
                        getCachedIcon = getCachedIcon,
                        rootCoordinates = rootCoordinates,
                        onAppClick = onAppClick,
                        onAppLongClick = onAppLongClick,
                        onShowAppContextMenu = onShowAppContextMenu,
                        onResultClick = onResultClick,
                        modifier = Modifier.padding(bottom = 14.dp),
                    )
                }
            } else if (!isQueryBlank) {
                items(
                    items = nonAppSections,
                    key = { section -> "search_section_${section.source.name}" },
                    contentType = { section -> section.source },
                ) { section ->
                    LocalSearchSectionBlock(
                        section = section,
                        gridSize = gridSize,
                        iconSizeOption = iconSizeOption,
                        columns = columns,
                        cardColor = sectionCardColor,
                        primaryTextColor = primaryTextColor,
                        secondaryTextColor = secondaryTextColor,
                        showAppLabels = showAppLabels,
                        loadIcon = loadIcon,
                        getCachedIcon = getCachedIcon,
                        rootCoordinates = rootCoordinates,
                        onAppClick = onAppClick,
                        onAppLongClick = onAppLongClick,
                        onShowAppContextMenu = onShowAppContextMenu,
                        onResultClick = onResultClick,
                        modifier = Modifier.padding(bottom = 14.dp),
                    )
                }
            }
        }

        if (showDiscreteEmptyState) {
            LocalSearchEmptyState(
                primaryTextColor = primaryTextColor,
                secondaryTextColor = secondaryTextColor,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 84.dp),
            )
        }
    }
}

@Composable
private fun LocalSearchTopAppsBlock(
    apps: List<AppInfo>,
    isBlankMode: Boolean,
    hasRecentApps: Boolean,
    gridSize: HomeGridSize,
    iconSizeOption: AppIconSizeOption,
    cardColor: Color,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    showAppLabels: Boolean,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    rootCoordinates: () -> LayoutCoordinates?,
    onAppClick: (AppInfo) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onShowAppContextMenu: ((AppInfo, Rect) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val sectionTitle = if (isBlankMode && hasRecentApps) {
        stringResource(R.string.local_search_section_recent)
    } else {
        stringResource(R.string.local_search_section_apps)
    }
    val sectionTag = if (isBlankMode) {
        "local_search_recent_section"
    } else {
        "local_search_section_apps"
    }
    val rowTag = if (isBlankMode) {
        "local_search_recent_row"
    } else {
        "local_search_matched_apps_row"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(sectionTag),
    ) {
        Text(
            text = sectionTitle,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = GoogleSansFlexFontFamily,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp,
            ),
            color = secondaryTextColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
        )

        Spacer(modifier = Modifier.height(8.dp))

        Surface(
            shape = RoundedCornerShape(26.dp),
            color = cardColor,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
            ) {
                val slotSpacing = 4.dp
                val cellWidth = (maxWidth - slotSpacing * (TOP_APPS_SLOT_COUNT - 1)) / TOP_APPS_SLOT_COUNT
                val tileIconSize = resolveGridIconSize(
                    gridSize = gridSize,
                    iconSizeOption = iconSizeOption,
                    cellWidth = cellWidth,
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(rowTag),
                    horizontalArrangement = Arrangement.spacedBy(slotSpacing),
                    verticalAlignment = Alignment.Top,
                ) {
                    apps.forEach { app ->
                        LocalSearchAppTile(
                            app = app,
                            iconSize = tileIconSize,
                            loadIcon = loadIcon,
                            getCachedIcon = getCachedIcon,
                            rootCoordinates = rootCoordinates,
                            showLabel = showAppLabels,
                            labelColor = primaryTextColor,
                            onClick = { onAppClick(app) },
                            onLongClick = { onAppLongClick(app) },
                            onShowContextMenu = onShowAppContextMenu?.let { callback ->
                                { bounds -> callback(app, bounds) }
                            },
                            itemTestTag = if (isBlankMode) {
                                "local_search_recent_item_${app.packageName}"
                            } else {
                                "grid_icon_${app.packageName}"
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat((TOP_APPS_SLOT_COUNT - apps.size).coerceAtLeast(0)) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LocalSearchHistoryBlock(
    entries: List<SearchHistoryEntry>,
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    cardColor: Color,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    onEntryClick: (SearchHistoryEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val canExpand = entries.size > HISTORY_COLLAPSED_COUNT
    val visibleEntries = if (isExpanded) {
        entries.take(HISTORY_EXPANDED_COUNT)
    } else {
        entries.take(HISTORY_COLLAPSED_COUNT)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("local_search_history_section"),
    ) {
        Text(
            text = stringResource(R.string.local_search_section_history),
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = GoogleSansFlexFontFamily,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp,
            ),
            color = secondaryTextColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
        )

        Spacer(modifier = Modifier.height(8.dp))

        Surface(
            shape = RoundedCornerShape(26.dp),
            color = cardColor,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(animationSpec = tween(durationMillis = 220))
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            ) {
                visibleEntries.forEach { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .combinedClickable(
                                onClickLabel = entry.label,
                                role = Role.Button,
                                onClick = {
                                    RepixelHaptics.performSubtleTick(view, haptic)
                                    onEntryClick(entry)
                                },
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("local_search_history_item_${entry.dedupeKey}"),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = secondaryTextColor.copy(alpha = 0.78f),
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = entry.label,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = GoogleSansFlexFontFamily,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = primaryTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                if (canExpand) {
                    val toggleLabel = stringResource(
                        if (isExpanded) {
                            R.string.local_search_history_show_less
                        } else {
                            R.string.local_search_history_see_more
                        },
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .combinedClickable(
                                onClickLabel = toggleLabel,
                                role = Role.Button,
                                onClick = {
                                    RepixelHaptics.performSubtleTick(view, haptic)
                                    onToggleExpanded()
                                },
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("local_search_history_toggle_button"),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = toggleLabel,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = GoogleSansFlexFontFamily,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Icon(
                            imageVector = if (isExpanded) {
                                Icons.Rounded.ExpandLess
                            } else {
                                Icons.Rounded.ExpandMore
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalSearchSectionBlock(
    section: LocalSearchSection,
    gridSize: HomeGridSize,
    iconSizeOption: AppIconSizeOption,
    columns: Int,
    cardColor: Color,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    showAppLabels: Boolean,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    rootCoordinates: () -> LayoutCoordinates?,
    onAppClick: (AppInfo) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onShowAppContextMenu: ((AppInfo, Rect) -> Unit)?,
    onResultClick: ((LocalSearchResult) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val sectionTitle = when (section.source) {
        LocalSearchSource.APPS -> stringResource(R.string.local_search_section_apps)
        LocalSearchSource.SHORTCUTS -> stringResource(R.string.local_search_section_shortcuts)
        LocalSearchSource.SETTINGS -> stringResource(R.string.local_search_section_settings)
        LocalSearchSource.CONTACTS -> stringResource(R.string.local_search_section_contacts)
        LocalSearchSource.FILES -> stringResource(R.string.local_search_section_files)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("local_search_section_${section.source.name.lowercase()}"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = sectionTitle,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = GoogleSansFlexFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.2.sp,
                ),
                color = secondaryTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = section.results.size.toString(),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = GoogleSansFlexFontFamily,
                    fontWeight = FontWeight.Medium,
                ),
                color = secondaryTextColor.copy(alpha = 0.8f),
                maxLines = 1,
            )
        }

        Surface(
            shape = RoundedCornerShape(26.dp),
            color = cardColor,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (section.source == LocalSearchSource.APPS) {
                val appResults = remember(section.results) {
                    section.results.filterIsInstance<LocalSearchResult.App>()
                }
                val rows = remember(appResults, columns) {
                    appResults.chunked(columns)
                }
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                ) {
                    val slotSpacing = 4.dp
                    val cellWidth = (maxWidth - slotSpacing * (columns - 1)) / columns
                    val appTileIconSize = resolveGridIconSize(
                        gridSize = gridSize,
                        iconSizeOption = iconSizeOption,
                        cellWidth = cellWidth,
                    )

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(slotSpacing),
                                verticalAlignment = Alignment.Top,
                            ) {
                                rowItems.forEach { item ->
                                    LocalSearchAppTile(
                                        app = item.app,
                                        iconSize = appTileIconSize,
                                        loadIcon = loadIcon,
                                        getCachedIcon = getCachedIcon,
                                        rootCoordinates = rootCoordinates,
                                        showLabel = showAppLabels,
                                        labelColor = primaryTextColor,
                                        onClick = { onAppClick(item.app) },
                                        onLongClick = { onAppLongClick(item.app) },
                                        onShowContextMenu = onShowAppContextMenu?.let { callback ->
                                            { bounds -> callback(item.app, bounds) }
                                        },
                                        itemTestTag = "grid_icon_${item.app.packageName}",
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(columns - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                ) {
                    section.results.forEach { result ->
                        LocalSearchGenericRow(
                            result = result,
                            loadIcon = loadIcon,
                            getCachedIcon = getCachedIcon,
                            primaryTextColor = primaryTextColor,
                            secondaryTextColor = secondaryTextColor,
                            onClick = { onResultClick?.invoke(result) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LocalSearchAppTile(
    app: AppInfo,
    iconSize: Dp,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    rootCoordinates: () -> LayoutCoordinates?,
    showLabel: Boolean,
    labelColor: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onShowContextMenu: ((Rect) -> Unit)?,
    itemTestTag: String,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val currentRootCoordinates by rememberUpdatedState(rootCoordinates)
    var iconCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .combinedClickable(
                onClickLabel = app.label,
                role = Role.Button,
                onClick = {
                    RepixelHaptics.performAppLaunch(view, haptic)
                    onClick()
                },
                onLongClick = {
                    RepixelHaptics.performLongPress(view, haptic)
                    val bounds = iconCoords?.relativeBoundsTo(currentRootCoordinates())
                    if (onShowContextMenu != null && bounds != null) {
                        onShowContextMenu(bounds)
                    } else {
                        onLongClick()
                    }
                },
            )
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .testTag(itemTestTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(IconLabelTokens.ICON_TO_LABEL_SPACING),
    ) {
        Box(
            modifier = Modifier
                .size(iconSize)
                .onGloballyPositioned { coords ->
                    iconCoords = coords
                },
            contentAlignment = Alignment.Center,
        ) {
            AppIconGraphic(
                app = app,
                loadIcon = loadIcon,
                getCachedIcon = getCachedIcon,
                size = iconSize,
            )
        }

        if (showLabel) {
            Text(
                text = app.label,
                style = IconLabelTokens.DRAWER_STYLE,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LocalSearchGenericRow(
    result: LocalSearchResult,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    onClick: () -> Unit,
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val leadingIcon: ImageVector? = when (result) {
        is LocalSearchResult.Shortcut -> null
        is LocalSearchResult.Setting -> result.icon
        is LocalSearchResult.Contact -> Icons.Rounded.Person
        is LocalSearchResult.File -> Icons.Rounded.Description
        is LocalSearchResult.App -> Icons.Rounded.Apps
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(
                onClickLabel = result.title,
                role = Role.Button,
                onClick = {
                    RepixelHaptics.performSubtleTick(view, haptic)
                    onClick()
                },
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("local_search_item_${result.id}"),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (result is LocalSearchResult.Shortcut) {
            LocalSearchShortcutIconBadge(
                app = result.app,
                loadIcon = loadIcon,
                getCachedIcon = getCachedIcon,
                size = 28.dp,
            )
        } else if (leadingIcon != null) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = result.title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = GoogleSansFlexFontFamily,
                    fontWeight = FontWeight.Medium,
                ),
                color = primaryTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = result.subtitle
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = GoogleSansFlexFontFamily,
                    ),
                    color = secondaryTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = secondaryTextColor.copy(alpha = 0.7f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun LocalSearchEmptyState(
    primaryTextColor: Color,
    secondaryTextColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.testTag("local_search_empty_state"),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.size(64.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.SearchOff,
                    contentDescription = null,
                    tint = secondaryTextColor,
                    modifier = Modifier.size(30.dp),
                )
            }
        }
        Text(
            text = stringResource(R.string.empty_search_title),
            style = MaterialTheme.typography.titleMedium,
            color = primaryTextColor,
        )
        Text(
            text = stringResource(R.string.empty_search_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = secondaryTextColor,
            textAlign = TextAlign.Center,
        )
    }
}
