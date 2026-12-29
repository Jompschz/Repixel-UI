package com.example.ui.components

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppInfo
import com.example.model.HomeGridLayoutMetrics
import com.example.model.HomeGridSize
import com.example.model.ProcessedAppIcon
import com.example.ui.util.RepixelHaptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class WidgetAppGroup(
    val appLabel: String,
    val packageName: String,
    val appInfo: AppInfo?,
    val options: List<WidgetPickerOption>,
)

suspend fun loadAllAppsWidgetGroups(
    context: Context,
    providers: List<AppWidgetProviderInfo>,
    allApps: List<AppInfo>,
    gridSize: HomeGridSize,
    gridMetrics: HomeGridLayoutMetrics? = null,
): List<WidgetAppGroup> = withContext(Dispatchers.IO) {
    if (providers.isEmpty()) return@withContext emptyList()
    val pm = context.packageManager
    val appsByPackage = allApps.groupBy { it.packageName }
    val groupedProviders = providers
        .mapNotNull { info ->
            val pkg = info.provider?.packageName?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            pkg to info
        }
        .groupBy(keySelector = { it.first }, valueTransform = { it.second })

    groupedProviders.entries
        .mapNotNull { (pkg, pkgProviders) ->
            val matchingApp = appsByPackage[pkg]?.firstOrNull()
            val appLabel = matchingApp?.label
                ?: runCatching {
                    val appMeta = pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
                    pm.getApplicationLabel(appMeta).toString().trim()
                }.getOrNull()?.takeIf { it.isNotEmpty() }
                ?: runCatching {
                    @Suppress("DEPRECATION")
                    val appMeta = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(appMeta).toString().trim()
                }.getOrNull()?.takeIf { it.isNotEmpty() }
                ?: pkg
            val options = loadWidgetPickerOptions(
                context = context,
                providers = pkgProviders,
                gridSize = gridSize,
                gridMetrics = gridMetrics,
            ).sortedBy { it.label.lowercase() }
            if (options.isEmpty()) {
                null
            } else {
                WidgetAppGroup(
                    appLabel = appLabel,
                    packageName = pkg,
                    appInfo = matchingApp,
                    options = options,
                )
            }
        }
        .sortedBy { it.appLabel.lowercase() }
}

/**
 * Full-device Material 3 Expressive widget picker bottom sheet invoked from Home Edit / Overview.
 * Displays available widgets grouped by installed app with live search filtering and zero borders.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllAppsWidgetsSheet(
    targetPage: Int,
    groups: List<WidgetAppGroup>,
    isLoading: Boolean,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    onSelectWidget: (WidgetAppGroup, WidgetPickerOption) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    var searchQuery by remember { mutableStateOf("") }

    val filteredGroups = remember(groups, searchQuery) {
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) {
            groups
        } else {
            groups.mapNotNull { group ->
                if (group.appLabel.contains(trimmed, ignoreCase = true)) {
                    group
                } else {
                    val matchingOptions = group.options.filter {
                        it.label.contains(trimmed, ignoreCase = true)
                    }
                    if (matchingOptions.isEmpty()) {
                        null
                    } else {
                        group.copy(options = matchingOptions)
                    }
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f),
            )
        },
        modifier = Modifier.testTag("all_apps_widgets_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Widgets,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.all_widgets_picker_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(
                            R.string.all_widgets_picker_subtitle,
                            targetPage + 1,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            TextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = stringResource(R.string.all_widgets_picker_search_hint),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.testTag("all_widgets_clear_search"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_clear_search),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("all_widgets_search_input"),
            )

            Spacer(modifier = Modifier.height(14.dp))

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 3.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                groups.isEmpty() -> {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("all_widgets_empty"),
                    ) {
                        Text(
                            text = stringResource(R.string.all_widgets_picker_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
                        )
                    }
                }

                filteredGroups.isEmpty() -> {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("all_widgets_no_results"),
                    ) {
                        Text(
                            text = stringResource(R.string.all_widgets_picker_no_results),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 460.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        filteredGroups.forEach { group ->
                            val cachedIcon = group.appInfo?.let { getCachedIcon(it) }
                            item(key = "header_${group.packageName}") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp, bottom = 2.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (cachedIcon != null) {
                                            Image(
                                                bitmap = cachedIcon.bitmap,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape),
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Widgets,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = group.appLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            itemsIndexed(
                                items = group.options,
                                key = { idx, opt -> "opt_${group.packageName}_${opt.providerComponentKey}_$idx" },
                            ) { idx, option ->
                                WidgetPickerOptionCard(
                                    option = option,
                                    fallbackAppIcon = cachedIcon,
                                    testTag = "all_widgets_option_${group.packageName}_$idx",
                                    onClick = {
                                        RepixelHaptics.performSubtleTick(view, haptic)
                                        onSelectWidget(group, option)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
