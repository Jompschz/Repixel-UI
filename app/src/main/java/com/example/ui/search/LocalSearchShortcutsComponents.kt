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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Shortcut
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AppInfo
import com.example.model.ProcessedAppIcon
import com.example.search.LocalSearchResult
import com.example.ui.components.AppIconGraphic
import com.example.ui.theme.GoogleSansFlexFontFamily
import com.example.ui.util.RepixelHaptics

private const val MAX_RECENT_SHORTCUTS_DISPLAYED = 7

/**
 * Single horizontally scrollable row of recently opened App Shortcuts rendered inside
 * `DrawerSurfaceMode.SEARCH` when `searchQuery.isBlank()`.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LocalSearchRecentShortcutsBlock(
    shortcuts: List<LocalSearchResult.Shortcut>,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    cardColor: Color,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    onShortcutClick: (LocalSearchResult.Shortcut) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val displayed = shortcuts.take(MAX_RECENT_SHORTCUTS_DISPLAYED)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("local_search_recent_shortcuts_section"),
    ) {
        Text(
            text = stringResource(R.string.local_search_section_shortcuts),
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

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("local_search_recent_shortcuts_row"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 8.dp),
        ) {
            items(
                items = displayed,
                key = { item -> item.id },
            ) { shortcut ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cardColor,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .widthIn(min = 128.dp, max = 160.dp)
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .combinedClickable(
                            onClickLabel = shortcut.label,
                            role = Role.Button,
                            onClick = {
                                RepixelHaptics.performSubtleTick(view, haptic)
                                onShortcutClick(shortcut)
                            },
                        )
                        .testTag("local_search_recent_shortcut_${shortcut.packageName}_${shortcut.shortcutId}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LocalSearchShortcutIconBadge(
                            app = shortcut.app,
                            loadIcon = loadIcon,
                            getCachedIcon = getCachedIcon,
                            size = 26.dp,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            Text(
                                text = shortcut.label,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = GoogleSansFlexFontFamily,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = primaryTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (shortcut.appLabel.isNotBlank()) {
                                Text(
                                    text = shortcut.appLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = GoogleSansFlexFontFamily,
                                    ),
                                    color = secondaryTextColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Displays the parent app's icon from the launcher's existing icon cache/loader inside a compact
 * circular tonal surface, falling back to a subtle shortcut glyph if the app info is unavailable.
 */
@Composable
internal fun LocalSearchShortcutIconBadge(
    app: AppInfo?,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    size: Dp,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier
            .size(size)
            .clip(CircleShape),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            if (app != null) {
                AppIconGraphic(
                    app = app,
                    loadIcon = loadIcon,
                    getCachedIcon = getCachedIcon,
                    size = size,
                    shapeOverride = CircleShape,
                    showDynamicClockSeconds = false,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Shortcut,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(size * 0.56f),
                )
            }
        }
    }
}
