package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.LauncherLayoutEngine
import com.example.model.AppIconSizeOption
import com.example.model.AppInfo
import com.example.model.DragSource
import com.example.model.DragState
import com.example.model.DropTarget
import com.example.model.HomeGridSize
import com.example.model.HomeItemPlacement
import com.example.model.LauncherMode
import com.example.model.LauncherUiState
import com.example.model.ProcessedAppIcon
import com.example.ui.LauncherViewModel
import com.example.ui.components.AppActionsSheet
import com.example.ui.components.FloatingDragGhost
import com.example.ui.components.RemoveFromHomeDropZone
import com.example.ui.screens.AppDrawerOverlay
import com.example.ui.screens.HomeOnlyScreen
import com.example.ui.screens.HomeWithDrawerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.RepixelTheme
import com.example.ui.util.RepixelHaptics
import kotlinx.coroutines.launch
import kotlin.math.abs

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            RepixelTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                RepixelLauncherRoot(
                    uiState = uiState,
                    loadIcon = viewModel::loadIcon,
                    getCachedIcon = viewModel::getCachedIcon,
                    onAppClick = viewModel::launchApp,
                    onAppLongClick = viewModel::showAppActions,
                    onOpenDrawer = viewModel::openDrawer,
                    onCloseDrawer = viewModel::closeDrawer,
                    onSearchQueryChanged = viewModel::onSearchQueryChanged,
                    onOpenSettings = viewModel::openSettings,
                    onCloseSettings = viewModel::closeSettings,
                    onSelectMode = viewModel::setLauncherMode,
                    onSelectGridSize = viewModel::setHomeGridSize,
                    onSelectIconSize = viewModel::setAppIconSizeOption,
                    onToggleShowHomeLabels = viewModel::setShowHomeAppLabels,
                    onOpenDefaultLauncherSettings = viewModel::openDefaultHomeSettings,
                    onToggleDockPin = viewModel::toggleDockPin,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onDismissAppActions = viewModel::dismissAppActions,
                    onResetDock = viewModel::resetDock,
                    onDropOnHomeCell = viewModel::dropOnHomeCell,
                    onDropOnDockSlot = viewModel::dropOnDockSlot,
                    onRemoveFromHome = viewModel::removeFromHome,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            viewModel.onHomePressed()
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshDefaultLauncherStatus()
    }
}

@Composable
fun RepixelLauncherRoot(
    uiState: LauncherUiState,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    onAppClick: (AppInfo) -> Boolean,
    onAppLongClick: (AppInfo) -> Unit,
    onOpenDrawer: () -> Unit,
    onCloseDrawer: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onCloseSettings: () -> Unit,
    onSelectMode: (LauncherMode) -> Unit,
    onSelectGridSize: (HomeGridSize) -> Unit,
    onSelectIconSize: (AppIconSizeOption) -> Unit,
    onToggleShowHomeLabels: (Boolean) -> Unit,
    onOpenDefaultLauncherSettings: () -> Boolean,
    onToggleDockPin: (AppInfo) -> Boolean,
    onOpenAppInfo: (AppInfo) -> Boolean,
    onDismissAppActions: () -> Unit,
    onResetDock: () -> Unit,
    onDropOnHomeCell: (AppInfo, DragSource, HomeItemPlacement?, Int?, Int, Int, Int) -> Unit = { _, _, _, _, _, _, _ -> },
    onDropOnDockSlot: (AppInfo, DragSource, HomeItemPlacement?, Int?, Int) -> Unit = { _, _, _, _, _ -> },
    onRemoveFromHome: (HomeItemPlacement) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val effectiveDockSlots = remember(uiState.dockSlots, uiState.dockApps) {
        if (uiState.dockSlots.any { it != null } || uiState.dockApps.isEmpty()) {
            List(4) { idx -> uiState.dockSlots.getOrNull(idx) }
        } else {
            List(4) { idx -> uiState.dockApps.getOrNull(idx) }
        }
    }
    val effectiveHomeOnlyItems = remember(uiState.homeOnlyItems, uiState.allApps, uiState.homeGridSize) {
        if (uiState.homeOnlyItems.isNotEmpty() || uiState.allApps.isEmpty()) {
            uiState.homeOnlyItems
        } else {
            LauncherLayoutEngine.resolveHomeOnlyItems(
                savedPlacements = null,
                allApps = uiState.allApps,
                gridSize = uiState.homeGridSize,
            )
        }
    }

    var dragState by remember { mutableStateOf(DragState()) }
    var rootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var removeZoneBounds by remember { mutableStateOf<Rect?>(null) }
    var homeGridBounds by remember { mutableStateOf<Rect?>(null) }
    var currentHomePage by remember { mutableIntStateOf(0) }
    var dockBounds by remember { mutableStateOf<Rect?>(null) }
    val dockSlotBounds = remember { mutableStateMapOf<Int, Rect>() }

    val homeDropPaddingPx = with(density) { 16.dp.toPx() }
    val removeDropPaddingPx = with(density) { 12.dp.toPx() }

    fun computeDropTarget(position: Offset, activeDrag: DragState): DropTarget {
        if (!activeDrag.isDragging) return DropTarget.None

        if (activeDrag.source == DragSource.HOME) {
            removeZoneBounds?.let { bounds ->
                val expanded = bounds.inflate(removeDropPaddingPx)
                if (expanded.contains(position)) {
                    return DropTarget.RemoveFromHome
                }
            }
        }

        for (slotIndex in 0 until 4) {
            val slotRect = dockSlotBounds[slotIndex]
            if (slotRect != null && slotRect.contains(position)) {
                return DropTarget.DockSlot(slotIndex)
            }
        }
        dockBounds?.let { bounds ->
            if (bounds.inflate(removeDropPaddingPx).contains(position) && dockSlotBounds.isNotEmpty()) {
                val nearestSlot = dockSlotBounds.entries.minByOrNull { (_, rect) ->
                    abs(rect.center.x - position.x)
                }?.key
                if (nearestSlot != null) {
                    return DropTarget.DockSlot(nearestSlot)
                }
            }
        }

        homeGridBounds?.let { bounds ->
            if (bounds.width > 0f && bounds.height > 0f &&
                bounds.inflate(homeDropPaddingPx).contains(position)
            ) {
                val relX = ((position.x - bounds.left) / bounds.width).coerceIn(0f, 0.9999f)
                val relY = ((position.y - bounds.top) / bounds.height).coerceIn(0f, 0.9999f)
                val col = (relX * uiState.homeGridSize.columns).toInt()
                    .coerceIn(0, uiState.homeGridSize.columns - 1)
                val row = (relY * uiState.homeGridSize.rows).toInt()
                    .coerceIn(0, uiState.homeGridSize.rows - 1)
                return DropTarget.HomeCell(page = currentHomePage, column = col, row = row)
            }
        }

        return DropTarget.None
    }

    fun commitDrop(releasePosition: Offset) {
        val snapshot = dragState
        if (!snapshot.isDragging) return
        val app = snapshot.draggedApp
        val source = snapshot.source
        dragState = DragState()

        if (app == null || source == null) return

        val target = computeDropTarget(releasePosition, snapshot)
        when (target) {
            DropTarget.RemoveFromHome -> {
                snapshot.sourceHomeItem?.let { item ->
                    RepixelHaptics.performSubtleTick(view, haptic)
                    onRemoveFromHome(item)
                }
            }

            is DropTarget.DockSlot -> {
                RepixelHaptics.performSubtleTick(view, haptic)
                onDropOnDockSlot(
                    app,
                    source,
                    snapshot.sourceHomeItem,
                    snapshot.sourceDockIndex,
                    target.index,
                )
            }

            is DropTarget.HomeCell -> {
                RepixelHaptics.performSubtleTick(view, haptic)
                onDropOnHomeCell(
                    app,
                    source,
                    snapshot.sourceHomeItem,
                    snapshot.sourceDockIndex,
                    target.page,
                    target.column,
                    target.row,
                )
            }

            DropTarget.None -> Unit
        }
    }

    val activeDropTarget = remember(
        dragState,
        removeZoneBounds,
        homeGridBounds,
        currentHomePage,
        dockBounds,
        dockSlotBounds.toMap(),
        uiState.homeGridSize,
    ) {
        computeDropTarget(dragState.fingerPosition, dragState)
    }

    val currentDragState by rememberUpdatedState(dragState)
    val currentCommitDrop by rememberUpdatedState(::commitDrop)

    val launchWithFeedback: (AppInfo) -> Unit = { app ->
        if (!onAppClick(app)) {
            scope.launch {
                snackbarHostState.showSnackbar(
                    context.getString(R.string.launch_error_message, app.label)
                )
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { rootCoords = it }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val activeDrag = currentDragState
                        if (!activeDrag.isDragging) continue

                        val pressedPointer = event.changes.firstOrNull { it.pressed }
                        if (pressedPointer != null) {
                            dragState = activeDrag.copy(fingerPosition = pressedPointer.position)
                            pressedPointer.consume()
                        } else {
                            val releasePos = event.changes.firstOrNull()?.position
                                ?: activeDrag.fingerPosition
                            event.changes.forEach { it.consume() }
                            currentCommitDrop(releasePos)
                        }
                    }
                }
            },
    ) {
        AnimatedContent(
            targetState = uiState.isSettingsOpen to uiState.launcherMode,
            transitionSpec = {
                (fadeIn(animationSpec = tween(220)) + scaleIn(
                    initialScale = 0.96f,
                    animationSpec = tween(220),
                )) togetherWith fadeOut(animationSpec = tween(160))
            },
            label = "launcher_root_transition",
        ) { (settingsOpen, mode) ->
            if (settingsOpen) {
                SettingsScreen(
                    currentMode = mode,
                    currentGridSize = uiState.homeGridSize,
                    currentIconSizeOption = uiState.appIconSizeOption,
                    showHomeAppLabels = uiState.showHomeAppLabels,
                    isDefaultLauncher = uiState.isDefaultLauncher,
                    dockCount = effectiveDockSlots.count { it != null },
                    onSelectMode = onSelectMode,
                    onSelectGridSize = onSelectGridSize,
                    onSelectIconSize = onSelectIconSize,
                    onToggleShowHomeLabels = onToggleShowHomeLabels,
                    onOpenDefaultLauncherSettings = { onOpenDefaultLauncherSettings() },
                    onResetDock = onResetDock,
                    onBack = onCloseSettings,
                )
            } else {
                when (mode) {
                    LauncherMode.APP_DRAWER -> {
                        HomeWithDrawerScreen(
                            homeItems = uiState.homeItems,
                            dockSlots = effectiveDockSlots,
                            gridSize = uiState.homeGridSize,
                            iconSizeOption = uiState.appIconSizeOption,
                            showHomeAppLabels = uiState.showHomeAppLabels,
                            dragState = dragState,
                            activeDropTarget = activeDropTarget,
                            pagerResetTrigger = uiState.pagerResetTrigger,
                            loadIcon = loadIcon,
                            getCachedIcon = getCachedIcon,
                            rootCoordinates = { rootCoords },
                            onRegisterHomeGrid = { bounds, page ->
                                homeGridBounds = bounds
                                currentHomePage = page
                            },
                            onRegisterDockBounds = { bounds -> dockBounds = bounds },
                            onRegisterDockSlotBounds = { index, bounds -> dockSlotBounds[index] = bounds },
                            onStartHomeItemDrag = { item, rootPos ->
                                dragState = DragState(
                                    isDragging = true,
                                    draggedApp = item.app,
                                    source = DragSource.HOME,
                                    sourceHomeItem = item.placement,
                                    fingerPosition = rootPos,
                                )
                            },
                            onStartDockSlotDrag = { slotIdx, app, rootPos ->
                                dragState = DragState(
                                    isDragging = true,
                                    draggedApp = app,
                                    source = DragSource.DOCK,
                                    sourceDockIndex = slotIdx,
                                    fingerPosition = rootPos,
                                )
                            },
                            onAppClick = launchWithFeedback,
                            onAppLongClick = onAppLongClick,
                            onOpenDrawer = onOpenDrawer,
                            onOpenSettings = onOpenSettings,
                        )
                    }

                    LauncherMode.HOME_ONLY -> {
                        HomeOnlyScreen(
                            homeOnlyItems = effectiveHomeOnlyItems,
                            dockSlots = effectiveDockSlots,
                            gridSize = uiState.homeGridSize,
                            iconSizeOption = uiState.appIconSizeOption,
                            showHomeAppLabels = uiState.showHomeAppLabels,
                            dragState = dragState,
                            activeDropTarget = activeDropTarget,
                            isLoading = uiState.isLoading,
                            pagerResetTrigger = uiState.pagerResetTrigger,
                            loadIcon = loadIcon,
                            getCachedIcon = getCachedIcon,
                            rootCoordinates = { rootCoords },
                            onRegisterHomeGrid = { bounds, page ->
                                homeGridBounds = bounds
                                currentHomePage = page
                            },
                            onRegisterDockBounds = { bounds -> dockBounds = bounds },
                            onRegisterDockSlotBounds = { index, bounds -> dockSlotBounds[index] = bounds },
                            onStartHomeItemDrag = { item, rootPos ->
                                dragState = DragState(
                                    isDragging = true,
                                    draggedApp = item.app,
                                    source = DragSource.HOME,
                                    sourceHomeItem = item.placement,
                                    fingerPosition = rootPos,
                                )
                            },
                            onStartDockSlotDrag = { slotIdx, app, rootPos ->
                                dragState = DragState(
                                    isDragging = true,
                                    draggedApp = app,
                                    source = DragSource.DOCK,
                                    sourceDockIndex = slotIdx,
                                    fingerPosition = rootPos,
                                )
                            },
                            onAppClick = launchWithFeedback,
                            onAppLongClick = onAppLongClick,
                            onOpenSettings = onOpenSettings,
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = uiState.isDrawerOpen &&
                !uiState.isSettingsOpen &&
                uiState.launcherMode == LauncherMode.APP_DRAWER,
            enter = slideInVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
                initialOffsetY = { fullHeight -> fullHeight / 3 },
            ) + fadeIn(animationSpec = tween(180)),
            exit = slideOutVertically(
                animationSpec = tween(180),
                targetOffsetY = { fullHeight -> fullHeight / 3 },
            ) + fadeOut(animationSpec = tween(140)),
        ) {
            AppDrawerOverlay(
                apps = uiState.filteredApps,
                gridSize = uiState.homeGridSize,
                iconSizeOption = uiState.appIconSizeOption,
                isLoading = uiState.isLoading,
                searchQuery = uiState.searchQuery,
                loadIcon = loadIcon,
                getCachedIcon = getCachedIcon,
                rootCoordinates = { rootCoords },
                onSearchQueryChanged = onSearchQueryChanged,
                onAppClick = launchWithFeedback,
                onAppLongClick = onAppLongClick,
                onStartAppDrag = { app, rootPos ->
                    dragState = DragState(
                        isDragging = true,
                        draggedApp = app,
                        source = DragSource.DRAWER,
                        fingerPosition = rootPos,
                    )
                    onCloseDrawer()
                },
                onCloseDrawer = onCloseDrawer,
            )
        }

        AnimatedVisibility(
            visible = dragState.isDragging &&
                dragState.source == DragSource.HOME &&
                !uiState.isSettingsOpen,
            enter = fadeIn(animationSpec = tween(140)) + slideInVertically(
                animationSpec = tween(160),
                initialOffsetY = { -it / 2 },
            ),
            exit = fadeOut(animationSpec = tween(120)),
        ) {
            RemoveFromHomeDropZone(
                isHighlighted = activeDropTarget == DropTarget.RemoveFromHome,
                rootCoordinates = { rootCoords },
                onRegisterBounds = { removeZoneBounds = it },
            )
        }

        val draggedApp = dragState.draggedApp
        if (dragState.isDragging && draggedApp != null) {
            val ghostSize = if (uiState.homeGridSize == HomeGridSize.GRID_5X6 &&
                uiState.appIconSizeOption == AppIconSizeOption.LARGE
            ) {
                56.dp
            } else {
                uiState.appIconSizeOption.sizeDp.dp
            }
            FloatingDragGhost(
                app = draggedApp,
                fingerPosition = dragState.fingerPosition,
                iconSize = ghostSize,
                loadIcon = loadIcon,
                getCachedIcon = getCachedIcon,
            )
        }

        val selectedApp = uiState.selectedAppForMenu
        if (selectedApp != null) {
            val isPinned = effectiveDockSlots.any { it?.componentKey == selectedApp.componentKey }
            AppActionsSheet(
                app = selectedApp,
                isPinnedToDock = isPinned,
                loadIcon = loadIcon,
                getCachedIcon = getCachedIcon,
                onToggleDockPin = {
                    val updated = onToggleDockPin(selectedApp)
                    if (!updated) {
                        onDismissAppActions()
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                context.getString(R.string.dock_full_message)
                            )
                        }
                    }
                },
                onOpenAppInfo = { onOpenAppInfo(selectedApp) },
                onDismiss = onDismissAppActions,
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(24.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}
