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
import androidx.compose.material.icons.rounded.AddToHomeScreen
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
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

private val MAX_MENU_WIDTH = 280.dp
private val SECONDARY_PILL_WIDTH = 98.dp
private val ACTION_CAPSULE_HEIGHT = 52.dp
private val BLOCK_CORNER_RADIUS = 24.dp
private val ROW_CORNER_RADIUS = 18.dp
private val BLOCK_VERTICAL_GAP = 5.dp
private val TOP_CAPSULES_GAP = 6.dp
private val CARET_WIDTH = 18.dp
private val CARET_HEIGHT = 9.dp
private const val MAX_DISPLAYED_SHORTCUTS = 4

/**
 * Computes the horizontal center (in local menu coordinates) for the caret pointer so that it
 * aligns with the pressed icon center while always staying strictly anchored on the main action
 * capsule body (never over rounded corners or onto the secondary utility pill).
 */
internal fun computeCaretLocalX(
    anchorCenterXPx: Float,
    menuLeftXPx: Float,
    mainCapsuleLeftLocalPx: Float,
    mainCapsuleWidthPx: Float,
    cornerRadiusPx: Float,
    caretWidthPx: Float,
    cornerOverlapTolerancePx: Float = 0f,
): Float {
    val rawLocalX = anchorCenterXPx - menuLeftXPx
    val edgeInsetPx = (cornerRadiusPx + caretWidthPx / 2f - cornerOverlapTolerancePx)
        .coerceAtLeast(caretWidthPx / 2f)
    val minLocalX = (mainCapsuleLeftLocalPx + edgeInsetPx)
        .coerceAtMost(mainCapsuleLeftLocalPx + mainCapsuleWidthPx / 2f)
    val maxLocalX = (mainCapsuleLeftLocalPx + mainCapsuleWidthPx - edgeInsetPx)
        .coerceAtLeast(minLocalX)
    return rawLocalX.coerceIn(minLocalX, maxLocalX)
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
    onAddToHome: (AppInfo) -> Unit = {},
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
    shortcutsExpanded: Boolean = false,
    onShortcutsExpandedChanged: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val canShowRemoveFromHome = menuState.placement != null && showRemoveFromHome
    val canShowAddToHome = !menuState.isFromHome
    val hasMainActionCard = canShowRemoveFromHome || canShowAddToHome
    val showNotificationPreview = auraEnabled && auraRecord != null && auraRecord.notificationCount > 0

    var loadedShortcuts by remember(menuState.app.packageName, shortcutsOverride) {
        mutableStateOf(shortcutsOverride ?: emptyList())
    }
    LaunchedEffect(menuState.app.packageName, shortcutsOverride) {
        loadedShortcuts = shortcutsOverride ?: loadAppShortcuts(context, menuState.app.packageName)
    }

    var isShortcutsExpanded by remember(menuState, shortcutsExpanded) {
        mutableStateOf(shortcutsExpanded)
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
        val edgeMarginPx = with(density) { 12.dp.toPx() }
        val menuWidthDp = minOf(MAX_MENU_WIDTH, (maxWidth - 24.dp).coerceAtLeast(220.dp))
        val menuWidthPx = with(density) { menuWidthDp.toPx() }
        val secondaryPillWidthPx = with(density) { SECONDARY_PILL_WIDTH.toPx() }
        val rowGapPx = with(density) { TOP_CAPSULES_GAP.toPx() }
        val mainCapsuleWidthPx = (menuWidthPx - secondaryPillWidthPx - rowGapPx)
            .coerceAtLeast(with(density) { 110.dp.toPx() })
        val anchorGapPx = with(density) { 6.dp.toPx() }
        val topSafeY = maxOf(statusBarTopPx + with(density) { 12.dp.toPx() }, with(density) { 24.dp.toPx() })
        val defaultBottomReservePx = navBarBottomPx + with(density) { 96.dp.toPx() }
        val bottomSafeY = if (bottomSafeClearancePx != null && bottomSafeClearancePx > 0f) {
            (containerHeightPx - bottomSafeClearancePx).coerceAtLeast(topSafeY + 120f)
        } else {
            (containerHeightPx - defaultBottomReservePx).coerceAtLeast(topSafeY + 120f)
        }

        val initialEstimatedHeightPx = with(density) {
            val baseHeight = ACTION_CAPSULE_HEIGHT
            val auraPreviewExtra = if (showNotificationPreview) 92.dp else 0.dp
            val shortcutsExtra = when {
                loadedShortcuts.isEmpty() -> 0.dp
                isShortcutsExpanded -> 44.dp + (50.dp * loadedShortcuts.size) + 14.dp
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

        // Icon horizontal side determines placement:
        // - Left side icon -> Main action capsule on Left, Edit/Info utility pill on Right.
        // - Right side icon -> Edit/Info utility pill on Left, Main action capsule on Right.
        val isIconOnLeft = menuState.anchorBounds.center.x <= containerWidthPx / 2f
        val mainCapsuleLeftLocalPx = if (isIconOnLeft) 0f else (secondaryPillWidthPx + rowGapPx)

        val desiredTargetX = if (hasMainActionCard) {
            menuState.anchorBounds.center.x - (mainCapsuleLeftLocalPx + mainCapsuleWidthPx / 2f)
        } else {
            menuState.anchorBounds.center.x - menuWidthPx / 2f
        }
        val targetX = desiredTargetX.coerceIn(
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

        val caretLocalX = computeCaretLocalX(
            anchorCenterXPx = menuState.anchorBounds.center.x,
            menuLeftXPx = targetX,
            mainCapsuleLeftLocalPx = mainCapsuleLeftLocalPx,
            mainCapsuleWidthPx = mainCapsuleWidthPx,
            cornerRadiusPx = with(density) { BLOCK_CORNER_RADIUS.toPx() },
            caretWidthPx = with(density) { CARET_WIDTH.toPx() },
            cornerOverlapTolerancePx = with(density) { 2.dp.toPx() },
        )

        val pivotX = (
            (if (hasMainActionCard) caretLocalX else (menuState.anchorBounds.center.x - targetX)) /
                menuWidthPx
            ).coerceIn(0.12f, 0.88f)
        val pivotY = if (placeAbove) 1f else 0f

        val blockContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        val placement = menuState.placement

        @Composable
        fun ActionAndUtilityRow() {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (hasMainActionCard) {
                    Arrangement.spacedBy(TOP_CAPSULES_GAP)
                } else if (isIconOnLeft) {
                    Arrangement.End
                } else {
                    Arrangement.Start
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val mainCapsuleContent: @Composable (Modifier) -> Unit = { capsuleModifier ->
                    Surface(
                        shape = RoundedCornerShape(BLOCK_CORNER_RADIUS),
                        color = blockContainerColor,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        modifier = capsuleModifier
                            .heightIn(min = ACTION_CAPSULE_HEIGHT)
                            .testTag("context_menu_main_card"),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (canShowRemoveFromHome && placement != null) {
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
                            } else if (canShowAddToHome) {
                                ExpressiveMenuActionRow(
                                    icon = Icons.Rounded.AddToHomeScreen,
                                    label = stringResource(R.string.context_menu_add_home),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    testTag = "context_menu_add_home",
                                    onClick = {
                                        RepixelHaptics.performSubtleTick(view, haptic)
                                        onDismiss()
                                        onAddToHome(menuState.app)
                                    },
                                )
                            }
                        }
                    }
                }

                val secondaryPillContent: @Composable (Modifier) -> Unit = { pillModifier ->
                    SecondaryUtilityPill(
                        containerColor = blockContainerColor,
                        onEditShape = {
                            RepixelHaptics.performSubtleTick(view, haptic)
                            onDismiss()
                            onEditShape(menuState.app)
                        },
                        onAppInfo = {
                            RepixelHaptics.performSubtleTick(view, haptic)
                            onDismiss()
                            onAppInfo(menuState.app)
                        },
                        modifier = pillModifier,
                    )
                }

                if (hasMainActionCard) {
                    if (isIconOnLeft) {
                        mainCapsuleContent(Modifier.weight(1f))
                        secondaryPillContent(Modifier.width(SECONDARY_PILL_WIDTH))
                    } else {
                        secondaryPillContent(Modifier.width(SECONDARY_PILL_WIDTH))
                        mainCapsuleContent(Modifier.weight(1f))
                    }
                } else {
                    secondaryPillContent(Modifier.width(SECONDARY_PILL_WIDTH))
                }
            }
        }

        Column(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = targetX.roundToInt(),
                        y = targetY.roundToInt(),
                    )
                }
                .width(menuWidthDp)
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
            if (!placeAbove && hasMainActionCard) {
                MenuCaretPointer(
                    pointingUp = true,
                    caretCenterXPx = caretLocalX,
                    color = blockContainerColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CARET_HEIGHT)
                        .offset(y = 1.5.dp)
                        .zIndex(2f)
                        .testTag("context_menu_caret"),
                )
            }

            if (placeAbove) {
                if (showNotificationPreview && auraRecord != null) {
                    AuraNotificationPreviewCard(
                        record = auraRecord,
                        containerColor = blockContainerColor,
                        onClear = {
                            RepixelHaptics.performSubtleTick(view, haptic)
                            onClearAppNotifications(menuState.app)
                            onDismiss()
                        },
                    )
                    Spacer(modifier = Modifier.height(BLOCK_VERTICAL_GAP))
                }

                if (loadedShortcuts.isNotEmpty()) {
                    ShortcutsExpandableBlock(
                        shortcuts = loadedShortcuts,
                        expanded = isShortcutsExpanded,
                        collapsible = true,
                        containerColor = blockContainerColor,
                        onToggleExpand = {
                            RepixelHaptics.performSubtleTick(view, haptic)
                            val nextExpanded = !isShortcutsExpanded
                            isShortcutsExpanded = nextExpanded
                            onShortcutsExpandedChanged(nextExpanded)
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
                    Spacer(modifier = Modifier.height(BLOCK_VERTICAL_GAP))
                }

                ActionAndUtilityRow()
            } else {
                ActionAndUtilityRow()

                if (showNotificationPreview && auraRecord != null) {
                    Spacer(modifier = Modifier.height(BLOCK_VERTICAL_GAP))
                    AuraNotificationPreviewCard(
                        record = auraRecord,
                        containerColor = blockContainerColor,
                        onClear = {
                            RepixelHaptics.performSubtleTick(view, haptic)
                            onClearAppNotifications(menuState.app)
                            onDismiss()
                        },
                    )
                }

                if (loadedShortcuts.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(BLOCK_VERTICAL_GAP))
                    ShortcutsExpandableBlock(
                        shortcuts = loadedShortcuts,
                        expanded = isShortcutsExpanded,
                        collapsible = true,
                        containerColor = blockContainerColor,
                        onToggleExpand = {
                            RepixelHaptics.performSubtleTick(view, haptic)
                            val nextExpanded = !isShortcutsExpanded
                            isShortcutsExpanded = nextExpanded
                            onShortcutsExpandedChanged(nextExpanded)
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
            }

            if (placeAbove && hasMainActionCard) {
                MenuCaretPointer(
                    pointingUp = false,
                    caretCenterXPx = caretLocalX,
                    color = blockContainerColor,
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
private fun SecondaryUtilityPill(
    containerColor: Color,
    onEditShape: () -> Unit,
    onAppInfo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(BLOCK_CORNER_RADIUS),
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .heightIn(min = ACTION_CAPSULE_HEIGHT)
            .testTag("context_menu_top_capsules"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 1.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            UtilityPillIconButton(
                icon = Icons.Rounded.Category,
                contentDescription = stringResource(R.string.context_menu_icon_shape),
                testTag = "context_menu_icon_shape",
                onClick = onEditShape,
            )
            UtilityPillIconButton(
                icon = Icons.Rounded.Info,
                contentDescription = stringResource(R.string.context_menu_app_info),
                testTag = "context_menu_app_info",
                onClick = onAppInfo,
            )
        }
    }
}

@Composable
private fun UtilityPillIconButton(
    icon: ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(width = 48.dp, height = ACTION_CAPSULE_HEIGHT)
            .clip(CircleShape)
            .clickable(
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                this.contentDescription = contentDescription
                this.role = Role.Button
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(21.dp),
        )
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
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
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
    }
}
