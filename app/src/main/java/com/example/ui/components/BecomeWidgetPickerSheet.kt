package com.example.ui.components

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.example.R
import com.example.model.AppInfo
import com.example.model.HomeGridLayoutMetrics
import com.example.model.HomeGridSize
import com.example.model.ProcessedAppIcon
import com.example.ui.util.RepixelHaptics
import com.example.widgets.RepixelWidgetHost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class WidgetPickerOption(
    val label: String,
    val providerComponentKey: String,
    val spanX: Int,
    val spanY: Int,
    val providerInfo: AppWidgetProviderInfo? = null,
    val previewImage: ImageBitmap? = null,
)

suspend fun loadWidgetPickerOptions(
    context: Context,
    providers: List<AppWidgetProviderInfo>,
    gridSize: HomeGridSize,
    gridMetrics: HomeGridLayoutMetrics? = null,
): List<WidgetPickerOption> = withContext(Dispatchers.IO) {
    val pm = context.packageManager
    val displayMetrics = context.resources.displayMetrics
    val densityDpi = displayMetrics.densityDpi
    val density = displayMetrics.density
    providers.mapNotNull { info ->
        val component = info.provider ?: return@mapNotNull null
        val label = runCatching { info.loadLabel(pm) }
            .getOrNull()
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: component.shortClassName.substringAfterLast('.')
        val (spanX, spanY) = RepixelWidgetHost.computePreferredAddWidgetSpan(
            providerInfo = info,
            gridSize = gridSize,
            density = density,
            gridMetrics = gridMetrics,
        )
        val previewBitmap = runCatching {
            info.loadPreviewImage(context, densityDpi)?.let { drawable ->
                val rawW = drawable.intrinsicWidth.takeIf { it > 0 } ?: 180
                val rawH = drawable.intrinsicHeight.takeIf { it > 0 } ?: 120
                val maxEdge = 240
                val scale = minOf(1f, maxEdge.toFloat() / maxOf(rawW, rawH).toFloat())
                val dstW = (rawW * scale).toInt().coerceAtLeast(32)
                val dstH = (rawH * scale).toInt().coerceAtLeast(32)
                drawable.toBitmap(width = dstW, height = dstH).asImageBitmap()
            }
        }.getOrNull()
        WidgetPickerOption(
            label = label,
            providerComponentKey = component.flattenToShortString(),
            spanX = spanX,
            spanY = spanY,
            providerInfo = info,
            previewImage = previewBitmap,
        )
    }
}

/**
 * Compact Material 3 Expressive modal bottom sheet allowing the user to pick one of an app's
 * available widgets and add it to Home. Uses surfaceContainerLow / surfaceContainerHighest
 * Monet hierarchy with zero borders.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BecomeWidgetPickerSheet(
    app: AppInfo,
    options: List<WidgetPickerOption>,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    onSelectOption: (WidgetPickerOption) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val cachedAppIcon = getCachedIcon(app)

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
        modifier = Modifier.testTag("become_widget_picker_sheet"),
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
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    if (cachedAppIcon != null) {
                        Image(
                            bitmap = cachedAppIcon.bitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Widgets,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.widget_picker_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.widget_picker_subtitle, app.label),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (options.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("become_widget_picker_empty"),
                ) {
                    Text(
                        text = stringResource(R.string.widget_picker_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    itemsIndexed(
                        items = options,
                        key = { idx, opt -> "${opt.providerComponentKey}_$idx" },
                    ) { index, option ->
                        WidgetPickerOptionCard(
                            option = option,
                            fallbackAppIcon = cachedAppIcon,
                            testTag = "widget_picker_option_$index",
                            onClick = {
                                RepixelHaptics.performSubtleTick(view, haptic)
                                onSelectOption(option)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun WidgetPickerOptionCard(
    option: WidgetPickerOption,
    fallbackAppIcon: ProcessedAppIcon?,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(width = 72.dp, height = 54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    option.previewImage != null -> {
                        Image(
                            bitmap = option.previewImage,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                        )
                    }

                    fallbackAppIcon != null -> {
                        Image(
                            bitmap = fallbackAppIcon.bitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape),
                        )
                    }

                    else -> {
                        Icon(
                            imageVector = Icons.Rounded.Widgets,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = option.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                ) {
                    Text(
                        text = stringResource(
                            R.string.widget_picker_span_badge,
                            option.spanX,
                            option.spanY,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}
