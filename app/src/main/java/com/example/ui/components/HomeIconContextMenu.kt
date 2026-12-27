package com.example.ui.components

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.os.Build
import android.os.Process
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Shortcut
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RemoveCircle
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.graphics.drawable.toBitmap
import com.example.R
import com.example.model.AppAuraRecord
import com.example.model.AppInfo
import com.example.model.HomeContextMenuState
import com.example.model.HomeItemPlacement
import com.example.ui.util.RepixelHaptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val MENU_WIDTH = 236.dp
private val BLOCK_CORNER_RADIUS = 24.dp
private val ROW_CORNER_RADIUS = 18.dp
private val BLOCK_VERTICAL_GAP = 5.dp
private val TOP_CAPSULES_GAP = 6.dp
private val CARET_WIDTH = 18.dp
private val CARET_HEIGHT = 9.dp
private const val MAX_DISPLAYED_SHORTCUTS = 4

/**
 * Computes the horizontal center (in local menu coordinates) for the caret pointer so that it
 * aligns with the pressed icon center while always staying anchored on a flat solid surface:
 * - On full-width cards, clamped inside the outer rounded corners.
 * - On the 2-capsule top row (used when the menu sits below the icon, or above the icon in the
 *   App Drawer when no lower cards are visible), clamped strictly inside either the left capsule
 *   (Category) or the right capsule (Info) so it never floats over the center gap or curved corners.
 */
internal fun computeCaretLocalX(
    anchorCenterXPx: Float,
    menuLeftXPx: Float,
    menuWidthPx: Float,
    topCapsulesGapPx: Float,
    cornerRadiusPx: Float,
    caretWidthPx: Float,
    attachesToTwoCapsules: Boolean,
    cornerOverlapTolerancePx: Float = 0f,
): Float {
    val rawLocalX = anchorCenterXPx - menuLeftXPx
    val edgeInsetPx = (cornerRadiusPx + caretWidthPx / 2f - cornerOverlapTolerancePx)
        .coerceAtLeast(caretWidthPx / 2f)

    if (!attachesToTwoCapsules) {
        val fullMin = edgeInsetPx
        val fullMax = (menuWidthPx - edgeInsetPx).coerceAtLeast(fullMin)
        return rawLocalX.coerceIn(fullMin, fullMax)
    }

    val halfMenuPx = menuWidthPx / 2f
    val capsuleWidthPx = ((menuWidthPx - topCapsulesGapPx) / 2f).coerceAtLeast(caretWidthPx)
    val leftMin = edgeInsetPx.coerceAtMost(capsuleWidthPx / 2f)
    val leftMax = (capsuleWidthPx - edgeInsetPx).coerceAtLeast(leftMin)
    val rightCapsuleStartPx = capsuleWidthPx + topCapsulesGapPx
    val rightMin = (rightCapsuleStartPx + edgeInsetPx).coerceAtMost(rightCapsuleStartPx + capsuleWidthPx / 2f)
    val rightMax = (menuWidthPx - edgeInsetPx).coerceAtLeast(rightMin)

    return if (rawLocalX <= halfMenuPx) {
        rawLocalX.coerceIn(leftMin, leftMax)
    } else {
        rawLocalX.coerceIn(rightMin, rightMax)
    }
}

@Immutable
data class AppShortcutItem(
    val id: String,
    val label: String,
    val icon: ImageBitmap? = null,
    val shortcutInfo: ShortcutInfo? = null,
)

internal suspend fun loadAppShortcuts(
    context: Context,
    packageName: String,
    maxShortcuts: Int = MAX_DISPLAYED_SHORTCUTS,
): List<AppShortcutItem> = withContext(Dispatchers.IO) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) {
        return@withContext emptyList()
    }
    val launcherApps = context.getSystemService(LauncherApps::class.java)
        ?: return@withContext emptyList()
    val hasPermission = runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)
    if (!hasPermission) {
        return@withContext emptyList()
    }
    val rawShortcuts = runCatching {
        val query = LauncherApps.ShortcutQuery()
            .setPackage(packageName)
            .setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED,
            )
        launcherApps.getShortcuts(query, Process.myUserHandle()).orEmpty()
    }.getOrDefault(emptyList())

    val densityDpi = context.resources.displayMetrics.densityDpi
    val iconPx = (24f * context.resources.displayMetrics.density).roundToInt().coerceAtLeast(24)

    rawShortcuts
        .asSequence()
        .filter { it.isEnabled }
        .sortedWith(compareByDescending<ShortcutInfo> { it.isDynamic }.thenBy { it.rank })
        .distinctBy { it.id }
        .mapNotNull { info ->
            val label = (info.shortLabel?.takeIf { it.isNotBlank() } ?: info.longLabel)
                ?.toString()
                ?.trim()
                .orEmpty()
            if (label.isBlank()) {
                null
            } else {
                val bitmap = runCatching {
                    launcherApps.getShortcutIconDrawable(info, densityDpi)
                        ?.toBitmap(width = iconPx, height = iconPx)
                        ?.asImageBitmap()
                }.getOrNull()
                AppShortcutItem(
                    id = info.id,
                    label = label,
                    icon = bitmap,
                    shortcutInfo = info,
                )
            }
        }
        .take(maxShortcuts)
        .toList()
}

internal fun launchAppShortcut(
    context: Context,
    shortcut: AppShortcutItem,
): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return false
    val info = shortcut.shortcutInfo ?: return false
    val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return false
    return runCatching {
        launcherApps.startShortcut(info, null, null)
        true
    }.getOrDefault(false)
}

@Composable
fun HomeIconContextMenu(
    menuState: HomeContextMenuState,
    onAppInfo: (AppInfo) -> Unit,
    onEditShape: (AppInfo) -> Unit = {},
    onRemoveFromHome: (HomeItemPlacement) -> Unit = {},
    onUninstall: (AppInfo) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    showRemoveFromHome: Boolean = menuState.isFromHome,
    bottomSafeClearancePx: Float? = null,
    shortcutsOverride: List<AppShortcutItem>? = null,
    onLaunchShortcut: ((AppShortcutItem) -> Unit)? = null,
    auraEnabled: Boolean = false,
    auraRecord: AppAuraRecord? = null,
    onClearAppNotifications: (AppInfo) -> Unit = {},
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val canShowRemoveFromHome = menuState.placement != null && showRemoveFromHome
    val showNotificationPreview = auraEnabled && auraRecord != null && auraRecord.notificationCount > 0

    var loadedShortcuts by remember(menuState.app.packageName, shortcutsOverride) {
        mutableStateOf(shortcutsOverride ?: emptyList())
    }
    LaunchedEffect(menuState.app.packageName, shortcutsOverride) {
        loadedShortcuts = shortcutsOverride ?: loadAppShortcuts(context, menuState.app.packageName)
    }

    var isShortcutsExpanded by remember(menuState, canShowRemoveFromHome) {
        mutableStateOf(!canShowRemoveFromHome)
    }
    var isDismissing by remember(menuState) { mutableStateOf(false) }

    val scaleAnim = remember(menuState) { Animatable(0.86f) }
    val alphaAnim = remember(menuState) { Animatable(0f) }

    LaunchedEffect(menuState) {
        launch {
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.76f,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        }
        launch {
            alphaAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 150),
            )
        }
    }

    fun requestAnimatedDismiss() {
        if (isDismissing) return
        isDismissing = true
        scope.launch {
            launch {
                scaleAnim.animateTo(
                    targetValue = 0.90f,
                    animationSpec = tween(durationMillis = 110),
                )
            }
            alphaAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 100),
            )
            onDismiss()
        }
    }

    BackHandler(enabled = true) {
        requestAnimatedDismiss()
    }

    val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()
    val navBarBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .zIndex(15f)
            .pointerInput(menuState) {
                detectTapGestures(onTap = { requestAnimatedDismiss() })
            }
            .testTag("home_icon_context_menu_backdrop"),
    ) {
        val containerWidthPx = with(density) { maxWidth.toPx() }
        val containerHeightPx = with(density) { maxHeight.toPx() }
        val menuWidthPx = with(density) { MENU_WIDTH.toPx() }
        val edgeMarginPx = with(density) { 12.dp.toPx() }
        val anchorGapPx = with(density) { 6.dp.toPx() }
        val topSafeY = maxOf(statusBarTopPx + with(density) { 12.dp.toPx() }, with(density) { 24.dp.toPx() })
        val defaultBottomReservePx = navBarBottomPx + with(density) { 96.dp.toPx() }
        val bottomSafeY = if (bottomSafeClearancePx != null && bottomSafeClearancePx > 0f) {
            (containerHeightPx - bottomSafeClearancePx).coerceAtLeast(topSafeY + 120f)
        } else {
            (containerHeightPx - defaultBottomReservePx).coerceAtLeast(topSafeY + 120f)
        }

        val initialEstimatedHeightPx = with(density) {
            val baseHeight = if (canShowRemoveFromHome) 114.dp else 52.dp
            val auraPreviewExtra = if (showNotificationPreview) 92.dp else 0.dp
            val shortcutsExtra = when {
                loadedShortcuts.isEmpty() -> 0.dp
                !canShowRemoveFromHome -> 44.dp + (50.dp * loadedShortcuts.size) + 14.dp
                else -> 64.dp
            }
            (baseHeight + auraPreviewExtra + shortcutsExtra + CARET_HEIGHT).toPx()
        }

        var measuredMenuSize by remember(menuState) { mutableStateOf(IntSize.Zero) }
        val activeMenuHeightPx = if (measuredMenuSize.height > 0) {
            measuredMenuSize.height.toFloat()
        } else {
            initialEstimatedHeightPx
        }

        // Lock vertical orientation (above vs below icon) per menu session so expanding
        // shortcuts does not flip the menu across the icon mid-interaction.
        val placeAbove = remember(menuState, containerHeightPx, topSafeY, bottomSafeY) {
            val spaceAbove = menuState.anchorBounds.top - anchorGapPx - topSafeY
            val spaceBelow = bottomSafeY - (menuState.anchorBounds.bottom + anchorGapPx)
            spaceAbove >= initialEstimatedHeightPx || spaceAbove >= spaceBelow
        }

        val targetX = (menuState.anchorBounds.center.x - menuWidthPx / 2f).coerceIn(
            edgeMarginPx,
            (containerWidthPx - menuWidthPx - edgeMarginPx).coerceAtLeast(edgeMarginPx),
        )

        val rawY = if (placeAbove) {
            menuState.anchorBounds.top - anchorGapPx - activeMenuHeightPx
        } else {
            menuState.anchorBounds.bottom + anchorGapPx
        }
        val targetY = rawY.coerceIn(
            topSafeY,
            (bottomSafeY - activeMenuHeightPx).coerceAtLeast(topSafeY),
        )

        val hasBottomFullWidthBlock = canShowRemoveFromHome || loadedShortcuts.isNotEmpty()
        val attachesToTwoCapsules = (!placeAbove && !showNotificationPreview) ||
            (placeAbove && !hasBottomFullWidthBlock)

        val caretLocalX = computeCaretLocalX(
            anchorCenterXPx = menuState.anchorBounds.center.x,
            menuLeftXPx = targetX,
            menuWidthPx = menuWidthPx,
            topCapsulesGapPx = with(density) { TOP_CAPSULES_GAP.toPx() },
            cornerRadiusPx = with(density) { BLOCK_CORNER_RADIUS.toPx() },
            caretWidthPx = with(density) { CARET_WIDTH.toPx() },
            attachesToTwoCapsules = attachesToTwoCapsules,
            cornerOverlapTolerancePx = with(density) { 2.dp.toPx() },
        )

        val pivotX = (caretLocalX / menuWidthPx).coerceIn(0.12f, 0.88f)
        val pivotY = if (placeAbove) 1f else 0f

        val blockContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        val blockBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
        val blockBorder = BorderStroke(
            width = 0.5.dp,
            color = blockBorderColor,
        )

        Column(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = targetX.roundToInt(),
                        y = targetY.roundToInt(),
                    )
                }
                .width(MENU_WIDTH)
                .onSizeChanged { measuredMenuSize = it }
                .graphicsLayer {
                    clip = false
                    transformOrigin = TransformOrigin(pivotX, pivotY)
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                    alpha = alphaAnim.value
                }
                .pointerInput(Unit) {
                    // Consume taps on the menu container so the backdrop does not dismiss
                    detectTapGestures { }
                }
                .testTag("home_icon_context_menu"),
        ) {
            if (!placeAbove) {
                MenuCaretPointer(
                    pointingUp = true,
                    caretCenterXPx = caretLocalX,
                    color = blockContainerColor,
                    borderColor = blockBorderColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CARET_HEIGHT)
                        .offset(y = 1.5.dp)
                        .zIndex(2f)
                        .testTag("context_menu_caret"),
                )
            }

            if (showNotificationPreview && auraRecord != null) {
                AuraNotificationPreviewCard(
                    record = auraRecord,
                    containerColor = blockContainerColor,
                    border = blockBorder,
                    onClear = {
                        RepixelHaptics.performSubtleTick(view, haptic)
                        onClearAppNotifications(menuState.app)
                        onDismiss()
                    },
                )
                Spacer(modifier = Modifier.height(BLOCK_VERTICAL_GAP))
            }

            // Level 1: Top row of 2 equal-width icon-only capsules (Edit shape | App info)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("context_menu_top_capsules"),
                horizontalArrangement = Arrangement.spacedBy(TOP_CAPSULES_GAP),
            ) {
                TopCapsuleAction(
                    icon = Icons.Rounded.Category,
                    contentDescription = stringResource(R.string.context_menu_icon_shape),
                    containerColor = blockContainerColor,
                    border = blockBorder,
                    testTag = "context_menu_icon_shape",
                    onClick = {
                        RepixelHaptics.performSubtleTick(view, haptic)
                        onDismiss()
                        onEditShape(menuState.app)
                    },
                    modifier = Modifier.weight(1f),
                )
                TopCapsuleAction(
                    icon = Icons.Rounded.Info,
                    contentDescription = stringResource(R.string.context_menu_app_info),
                    containerColor = blockContainerColor,
                    border = blockBorder,
                    testTag = "context_menu_app_info",
                    onClick = {
                        RepixelHaptics.performSubtleTick(view, haptic)
                        onDismiss()
                        onAppInfo(menuState.app)
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            // Level 2: Main action card (Remove from Home only; hidden in drawer/Home-Only and collapses when shortcuts expand)
            val placement = menuState.placement
            AnimatedVisibility(
                visible = !isShortcutsExpanded && canShowRemoveFromHome,
                enter = expandVertically(
                    animationSpec = spring(
                        dampingRatio = 0.88f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    expandFrom = Alignment.Top,
                ) + fadeIn(animationSpec = tween(durationMillis = 170)),
                exit = shrinkVertically(
                    animationSpec = spring(
                        dampingRatio = 0.90f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    shrinkTowards = Alignment.Top,
                ) + fadeOut(animationSpec = tween(durationMillis = 120)),
            ) {
                if (placement != null) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Spacer(modifier = Modifier.height(BLOCK_VERTICAL_GAP))
                        Surface(
                            shape = RoundedCornerShape(BLOCK_CORNER_RADIUS),
                            color = blockContainerColor,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            border = blockBorder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("context_menu_main_card"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                            ) {
                                ExpressiveMenuActionRow(
                                    icon = Icons.Rounded.RemoveCircle,
                                    label = stringResource(R.string.context_menu_remove_home),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    testTag = "context_menu_remove_home",
                                    onClick = {
                                        RepixelHaptics.performSubtleTick(view, haptic)
                                        onDismiss()
                                        onRemoveFromHome(placement)
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Level 3: Bottom "Shortcuts" pill (only visible if real app shortcuts exist)
            if (loadedShortcuts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(BLOCK_VERTICAL_GAP))
                ShortcutsExpandableBlock(
                    shortcuts = loadedShortcuts,
                    expanded = if (canShowRemoveFromHome) isShortcutsExpanded else true,
                    collapsible = canShowRemoveFromHome,
                    containerColor = blockContainerColor,
                    border = blockBorder,
                    onToggleExpand = {
                        if (canShowRemoveFromHome) {
                            RepixelHaptics.performSubtleTick(view, haptic)
                            isShortcutsExpanded = !isShortcutsExpanded
                        }
                    },
                    onShortcutClick = { shortcut ->
                        RepixelHaptics.performSubtleTick(view, haptic)
                        onDismiss()
                        if (onLaunchShortcut != null) {
                            onLaunchShortcut(shortcut)
                        } else {
                            launchAppShortcut(context, shortcut)
                        }
                    },
                )
            }

            if (placeAbove) {
                MenuCaretPointer(
                    pointingUp = false,
                    caretCenterXPx = caretLocalX,
                    color = blockContainerColor,
                    borderColor = blockBorderColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CARET_HEIGHT)
                        .offset(y = (-1.5).dp)
                        .zIndex(2f)
                        .testTag("context_menu_caret"),
                )
            }
        }
    }
}

@Composable
private fun AuraNotificationPreviewCard(
    record: AppAuraRecord,
    containerColor: Color,
    border: BorderStroke,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val badgeBg = if (record.isPriority) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val badgeTint = if (record.isPriority) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }
    val countLabel = pluralStringResource(
        R.plurals.context_menu_aura_count,
        record.notificationCount,
        record.notificationCount,
    )
    val previewTitle = record.latestTitle?.takeIf { it.isNotBlank() }
    val previewBody = record.latestText?.takeIf { it.isNotBlank() }

    Surface(
        shape = RoundedCornerShape(BLOCK_CORNER_RADIUS),
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = border,
        modifier = modifier
            .fillMaxWidth()
            .testTag("context_menu_aura_preview_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = badgeBg,
                    modifier = Modifier.size(28.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Notifications,
                            contentDescription = null,
                            tint = badgeTint,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = countLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (record.isPriority) {
                        Text(
                            text = stringResource(R.string.context_menu_aura_priority_badge),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.tertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .clickable(
                            role = Role.Button,
                            onClick = onClear,
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("context_menu_clear_aura"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.context_menu_aura_clear),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }

            if (previewTitle != null || previewBody != null) {
                if (previewTitle != null) {
                    Text(
                        text = previewTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (previewBody != null) {
                    Text(
                        text = previewBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.context_menu_aura_notification_fallback),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TopCapsuleAction(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    border: BorderStroke,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(BLOCK_CORNER_RADIUS),
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = border,
        modifier = modifier
            .heightIn(min = 50.dp)
            .semantics {
                this.contentDescription = contentDescription
                this.role = Role.Button
            }
            .testTag(testTag),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun ExpressiveMenuActionRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ROW_CORNER_RADIUS))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(21.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ShortcutsExpandableBlock(
    shortcuts: List<AppShortcutItem>,
    expanded: Boolean,
    collapsible: Boolean,
    containerColor: Color,
    border: BorderStroke,
    onToggleExpand: () -> Unit,
    onShortcutClick: (AppShortcutItem) -> Unit,
) {
    val toggleButtonColor by animateColorAsState(
        targetValue = if (expanded) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
        animationSpec = tween(durationMillis = 180),
        label = "shortcuts_toggle_bg",
    )
    val toggleIconTint by animateColorAsState(
        targetValue = if (expanded) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSecondaryContainer
        },
        animationSpec = tween(durationMillis = 180),
        label = "shortcuts_toggle_tint",
    )
    val toggleA11yLabel = if (expanded) {
        stringResource(R.string.cd_context_menu_collapse_shortcuts)
    } else {
        stringResource(R.string.cd_context_menu_expand_shortcuts)
    }

    // Do NOT stack animateContentSize on top of AnimatedVisibility(expandVertically/shrinkVertically):
    // Surface already follows the animated height of AnimatedVisibility 1:1 on every frame without
    // double-spring lag or mid-flight clipToBounds slicing.
    Surface(
        shape = RoundedCornerShape(BLOCK_CORNER_RADIUS),
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = border,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("context_menu_shortcuts_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
        ) {
            if (collapsible) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(ROW_CORNER_RADIUS))
                        .clickable(
                            role = Role.Button,
                            onClickLabel = toggleA11yLabel,
                            onClick = onToggleExpand,
                        )
                        .heightIn(min = 48.dp)
                        .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
                        .testTag("context_menu_shortcuts_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.context_menu_shortcuts),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                    )

                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(toggleButtonColor)
                            .testTag("context_menu_shortcuts_toggle_badge"),
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedContent(
                            targetState = expanded,
                            transitionSpec = {
                                (fadeIn(tween(150)) + scaleIn(initialScale = 0.8f, animationSpec = tween(150)))
                                    .togetherWith(
                                        fadeOut(tween(100)) + scaleOut(targetScale = 0.8f, animationSpec = tween(100)),
                                    )
                            },
                            label = "shortcuts_toggle_icon",
                        ) { isExpanded ->
                            Icon(
                                imageVector = if (isExpanded) {
                                    Icons.Rounded.UnfoldLess
                                } else {
                                    Icons.Rounded.UnfoldMore
                                },
                                contentDescription = toggleA11yLabel,
                                tint = toggleIconTint,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.context_menu_shortcuts),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 4.dp)
                        .testTag("context_menu_shortcuts_header"),
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = spring(
                        dampingRatio = 0.88f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    expandFrom = Alignment.Top,
                ) + fadeIn(animationSpec = tween(durationMillis = 180)),
                exit = shrinkVertically(
                    animationSpec = spring(
                        dampingRatio = 0.90f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    shrinkTowards = Alignment.Top,
                ) + fadeOut(animationSpec = tween(durationMillis = 120)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (collapsible) 4.dp else 2.dp)
                        .testTag("context_menu_shortcuts_list"),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    shortcuts.forEach { shortcut ->
                        ShortcutItemRow(
                            shortcut = shortcut,
                            onClick = { onShortcutClick(shortcut) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortcutItemRow(
    shortcut: AppShortcutItem,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ROW_CORNER_RADIUS))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("context_menu_shortcut_${shortcut.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)),
            contentAlignment = Alignment.Center,
        ) {
            if (shortcut.icon != null) {
                Image(
                    bitmap = shortcut.icon,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Shortcut,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Text(
            text = shortcut.label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MenuCaretPointer(
    pointingUp: Boolean,
    caretCenterXPx: Float,
    color: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
    caretWidth: Dp = CARET_WIDTH,
) {
    Canvas(modifier = modifier) {
        val halfWidth = caretWidth.toPx() / 2f
        val tipRadius = 2.5.dp.toPx()
        val baseOverlap = 1.5.dp.toPx()
        val cx = caretCenterXPx.coerceIn(halfWidth, (size.width - halfWidth).coerceAtLeast(halfWidth))
        val fillPath = Path().apply {
            if (pointingUp) {
                moveTo(cx - halfWidth, size.height + baseOverlap)
                lineTo(cx - halfWidth, size.height)
                lineTo(cx - tipRadius, tipRadius)
                quadraticTo(cx, 0f, cx + tipRadius, tipRadius)
                lineTo(cx + halfWidth, size.height)
                lineTo(cx + halfWidth, size.height + baseOverlap)
                close()
            } else {
                moveTo(cx - halfWidth, -baseOverlap)
                lineTo(cx - halfWidth, 0f)
                lineTo(cx - tipRadius, size.height - tipRadius)
                quadraticTo(cx, size.height, cx + tipRadius, size.height - tipRadius)
                lineTo(cx + halfWidth, 0f)
                lineTo(cx + halfWidth, -baseOverlap)
                close()
            }
        }
        drawPath(path = fillPath, color = color)

        val outlinePath = Path().apply {
            if (pointingUp) {
                moveTo(cx - halfWidth, size.height)
                lineTo(cx - tipRadius, tipRadius)
                quadraticTo(cx, 0f, cx + tipRadius, tipRadius)
                lineTo(cx + halfWidth, size.height)
            } else {
                moveTo(cx - halfWidth, 0f)
                lineTo(cx - tipRadius, size.height - tipRadius)
                quadraticTo(cx, size.height, cx + tipRadius, size.height - tipRadius)
                lineTo(cx + halfWidth, 0f)
            }
        }
        drawPath(
            path = outlinePath,
            color = borderColor,
            style = Stroke(
                width = 0.5.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}
