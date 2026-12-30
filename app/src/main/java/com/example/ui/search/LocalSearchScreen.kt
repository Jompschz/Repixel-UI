package com.example.ui.search

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Settings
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
import com.example.model.AppInfo
import com.example.model.HomeGridSize
import com.example.model.ProcessedAppIcon
import com.example.search.LocalSearchResult
import com.example.search.LocalSearchSection
import com.example.search.LocalSearchSource
import com.example.search.LocalSearchUiState
import com.example.ui.components.AppIconGraphic
import com.example.ui.components.IconLabelTokens
import com.example.ui.components.relativeBoundsTo
import com.example.ui.theme.GoogleSansFlexFontFamily
import com.example.ui.util.RepixelHaptics
import kotlin.math.abs

private val SEARCH_RESULTS_BOTTOM_PADDING_DP = 128.dp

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

    val primaryTextColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val sectionCardColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f)
    val columns = gridSize.columns.coerceIn(4, 5)

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("local_search_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        when {
            searchState.isEmpty && searchState.query.isNotBlank() && !searchState.isSearching -> {
                LocalSearchEmptyState(
                    primaryTextColor = primaryTextColor,
                    secondaryTextColor = secondaryTextColor,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 84.dp),
                )
            }

            searchState.isEmpty -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 84.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = null,
                        tint = secondaryTextColor,
                        modifier = Modifier.size(36.dp),
                    )
                    Text(
                        text = stringResource(R.string.no_apps_available),
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryTextColor,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            else -> {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(
                        top = 4.dp,
                        bottom = contentBottomPadding,
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(searchKeyboardDismissConnection)
                        .testTag("local_search_results_list"),
                ) {
                    items(
                        items = searchState.sections,
                        key = { section -> "search_section_${section.source.name}" },
                        contentType = { section -> section.source },
                    ) { section ->
                        LocalSearchSectionBlock(
                            section = section,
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
) {
    val sectionTitle = when (section.source) {
        LocalSearchSource.APPS -> stringResource(R.string.local_search_section_apps)
        LocalSearchSource.SETTINGS -> stringResource(R.string.local_search_section_settings)
        LocalSearchSource.CONTACTS -> stringResource(R.string.local_search_section_contacts)
        LocalSearchSource.FILES -> stringResource(R.string.local_search_section_files)
    }

    Column(
        modifier = Modifier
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            rowItems.forEach { item ->
                                LocalSearchAppTile(
                                    app = item.app,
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
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            repeat(columns - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                ) {
                    section.results.forEach { result ->
                        LocalSearchGenericRow(
                            result = result,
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
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    rootCoordinates: () -> LayoutCoordinates?,
    showLabel: Boolean,
    labelColor: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onShowContextMenu: ((Rect) -> Unit)?,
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
            .testTag("grid_icon_${app.packageName}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(IconLabelTokens.ICON_TO_LABEL_SPACING),
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .onGloballyPositioned { coords ->
                    iconCoords = coords
                },
            contentAlignment = Alignment.Center,
        ) {
            AppIconGraphic(
                app = app,
                loadIcon = loadIcon,
                getCachedIcon = getCachedIcon,
                size = 54.dp,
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
    primaryTextColor: Color,
    secondaryTextColor: Color,
    onClick: () -> Unit,
) {
    val leadingIcon: ImageVector = when (result.source) {
        LocalSearchSource.SETTINGS -> Icons.Rounded.Settings
        LocalSearchSource.CONTACTS -> Icons.Rounded.Person
        LocalSearchSource.FILES -> Icons.Rounded.Description
        LocalSearchSource.APPS -> Icons.Rounded.Apps
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(
                onClickLabel = result.title,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("local_search_item_${result.id}"),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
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
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
