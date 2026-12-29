package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.example.data.LauncherLayoutEngine
import com.example.data.LauncherPreferencesRepository
import com.example.model.AppIconSizeOption
import com.example.model.AppInfo
import com.example.model.CellItem
import com.example.model.DebugFlags
import com.example.model.HomeContextMenuState
import com.example.model.HomeGridSize
import com.example.model.HomeItemPlacement
import com.example.model.HomeNavigationState
import com.example.model.LauncherMode
import com.example.model.LauncherUiState
import com.example.model.ResolvedHomeItem
import com.example.model.SearchSpherePosition
import com.example.model.ThemeMode
import com.example.model.WidgetContextMenuState
import com.example.model.WidgetPlacement
import com.example.ui.components.AllAppsWidgetsSheet
import com.example.ui.components.BecomeWidgetPickerSheet
import com.example.ui.components.HomeGridDragPhysics
import com.example.ui.components.HomeIconContextMenu
import com.example.ui.components.HomePageSnapshotCache
import com.example.ui.components.PageOverviewCarousel
import com.example.ui.components.WidgetAppGroup
import com.example.ui.components.WidgetContextMenu
import com.example.ui.components.WidgetPickerOption
import com.example.ui.components.loadWidgetPickerOptions
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.RepixelUITheme
import com.example.widgets.RepixelWidgetHost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExperimentalWidgetsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleApp(index: Int): AppInfo = AppInfo(
        packageName = "com.example.app$index",
        activityName = "com.example.app$index.MainActivity",
        label = "App $index",
    )

    private fun testApp(packageName: String, label: String): AppInfo = AppInfo(
        packageName = packageName,
        activityName = "$packageName.MainActivity",
        label = label,
    )

    @Test
    fun debugFlagsDefaultEnablesExperimentalWidgetsAndSettingsToggleWorks() {
        assertTrue(DebugFlags.DEFAULT_EXPERIMENTAL_WIDGETS_ENABLED)
        assertTrue(DebugFlags().experimentalWidgetsEnabled)

        var toggledValue: Boolean? = null
        composeRule.setContent {
            var flags by remember { mutableStateOf(DebugFlags()) }
            RepixelUITheme(darkTheme = false, dynamicColor = false) {
                SettingsScreen(
                    currentMode = LauncherMode.APP_DRAWER,
                    currentGridSize = HomeGridSize.GRID_4X6,
                    currentIconSizeOption = AppIconSizeOption.MEDIUM,
                    showHomeAppLabels = true,
                    showDockBackground = true,
                    currentSearchSpherePosition = SearchSpherePosition.LEFT,
                    hapticsEnabled = true,
                    pixelEdgeEnabled = false,
                    currentThemeMode = ThemeMode.LIGHT,
                    dynamicColorEnabled = false,
                    isDefaultLauncher = true,
                    dockCount = 4,
                    onSelectMode = {},
                    onSelectGridSize = {},
                    onSelectIconSize = {},
                    onToggleShowHomeLabels = {},
                    onToggleShowDockBackground = {},
                    onSelectSearchSpherePosition = {},
                    onToggleHaptics = {},
                    onTogglePixelEdge = {},
                    onSelectThemeMode = {},
                    onToggleDynamicColor = {},
                    onOpenDefaultLauncherSettings = {},
                    onResetDock = {},
                    onBack = {},
                    debugFlags = flags,
                    onToggleExperimentalWidgets = { enabled ->
                        toggledValue = enabled
                        flags = flags.copy(experimentalWidgetsEnabled = enabled)
                    },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("debug_experimental_widgets_switch")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsOn()
            .performClick()

        composeRule.waitForIdle()
        assertEquals(false, toggledValue)
        composeRule.onNodeWithTag("debug_experimental_widgets_switch")
            .assertIsOff()
            .performClick()

        composeRule.waitForIdle()
        assertEquals(true, toggledValue)
        composeRule.onNodeWithTag("debug_experimental_widgets_switch")
            .assertIsOn()
    }

    @Test
    fun homeIconContextMenuHidesBecomeWidgetAndSkipsQueryWhenFlagDisabled() {
        val app = sampleApp(1)
        val placement = HomeItemPlacement(
            packageName = app.packageName,
            componentKey = app.componentKey,
            page = 0,
            column = 1,
            row = 1,
            id = "p1",
        )
        var queryInvoked = false

        composeRule.setContent {
            RepixelUITheme(darkTheme = false, dynamicColor = false) {
                HomeIconContextMenu(
                    menuState = HomeContextMenuState(
                        app = app,
                        placement = placement,
                        anchorBounds = Rect(120f, 300f, 240f, 420f),
                    ),
                    showRemoveFromHome = true,
                    onAppInfo = {},
                    onEditShape = {},
                    onRemoveFromHome = {},
                    onAddToHome = {},
                    onUninstall = {},
                    onDismiss = {},
                    experimentalWidgetsEnabled = false,
                    queryAppHasWidgets = {
                        queryInvoked = true
                        true
                    },
                )
            }
        }
        composeRule.waitForIdle()

        assertFalse("Provider query must never execute when experimentalWidgetsEnabled is false", queryInvoked)
        composeRule.onNodeWithTag("context_menu_widgets").assertDoesNotExist()
    }

    @Test
    fun homeIconContextMenuShowsWidgetsOnHomeAndDrawerAndPickerSelectsOption() {
        val app = sampleApp(2)
        val placement = HomeItemPlacement(
            packageName = app.packageName,
            componentKey = app.componentKey,
            page = 0,
            column = 0,
            row = 0,
            id = "p2",
        )
        val option = WidgetPickerOption(
            label = "Quick Clock",
            providerComponentKey = "com.example.app2/.ClockWidgetProvider",
            spanX = 2,
            spanY = 2,
        )
        var widgetsMenuTriggered = false
        var openedPlacement: HomeItemPlacement? = placement
        var pickedOption: WidgetPickerOption? = null

        composeRule.setContent {
            var showPicker by remember { mutableStateOf(false) }
            var useDrawerMenu by remember { mutableStateOf(false) }
            RepixelUITheme(darkTheme = false, dynamicColor = false) {
                if (!showPicker) {
                    HomeIconContextMenu(
                        menuState = HomeContextMenuState(
                            app = app,
                            placement = if (useDrawerMenu) null else placement,
                            anchorBounds = Rect(120f, 300f, 240f, 420f),
                        ),
                        showRemoveFromHome = !useDrawerMenu,
                        onAppInfo = {},
                        onEditShape = {},
                        onRemoveFromHome = {},
                        onAddToHome = {},
                        onUninstall = {},
                        onDismiss = {},
                        experimentalWidgetsEnabled = true,
                        hasAppWidgetsOverride = true,
                        onOpenAppWidgets = { _, srcPlacement ->
                            widgetsMenuTriggered = true
                            openedPlacement = srcPlacement
                            showPicker = true
                        },
                    )
                } else {
                    BecomeWidgetPickerSheet(
                        app = app,
                        options = listOf(option),
                        getCachedIcon = { null },
                        onSelectOption = {
                            pickedOption = it
                            showPicker = false
                            useDrawerMenu = true
                        },
                        onDismiss = { showPicker = false },
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("context_menu_widgets")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        assertTrue(widgetsMenuTriggered)
        assertEquals(placement, openedPlacement)
        composeRule.onNodeWithTag("become_widget_picker_sheet").assertIsDisplayed()
        composeRule.onNodeWithText("Quick Clock").assertIsDisplayed()
        composeRule.onNodeWithText("2×2").assertIsDisplayed()
        composeRule.onNodeWithTag("widget_picker_option_0").performClick()
        composeRule.waitForIdle()

        assertEquals(option, pickedOption)
        // Now verify Drawer context menu (placement == null) also exposes "Widgets"
        widgetsMenuTriggered = false
        composeRule.onNodeWithTag("context_menu_widgets")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        assertTrue(widgetsMenuTriggered)
        assertEquals(null, openedPlacement)
    }

    @Test
    fun placeWidgetWithHorizontalCascadeShiftsLeftOnRightEdgeAndCascadesApps() {
        val grid = HomeGridSize.GRID_4X6
        val source = HomeItemPlacement("com.example.src", "com.example.src/.Main", page = 0, column = 3, row = 0, id = "src")
        val neighborLeft = HomeItemPlacement("com.example.a", "com.example.a/.Main", page = 0, column = 2, row = 0, id = "a")
        val belowLeft = HomeItemPlacement("com.example.b", "com.example.b/.Main", page = 0, column = 2, row = 1, id = "b")
        val belowRight = HomeItemPlacement("com.example.c", "com.example.c/.Main", page = 0, column = 3, row = 1, id = "c")
        val nextRowLead = HomeItemPlacement("com.example.d", "com.example.d/.Main", page = 0, column = 0, row = 2, id = "d")

        val outcome = LauncherLayoutEngine.placeWidgetWithHorizontalCascade(
            currentPlacements = listOf(source, neighborLeft, belowLeft, belowRight, nextRowLead),
            currentWidgets = emptyList(),
            sourcePlacement = source,
            newWidget = WidgetPlacement(
                appWidgetId = 101,
                providerComponentKey = "com.example.src/.Widget",
                sourcePackageName = source.packageName,
                sourceComponentKey = source.componentKey,
                page = 0,
                column = 3,
                row = 0,
                spanX = 2,
                spanY = 2,
                id = "w1",
            ),
            gridSize = grid,
        )

        // 2x2 placed at col=3 on 4-col grid shifts left to col=2 (gridCols - spanX), keeping all 5 apps intact
        assertEquals(2, outcome.placedWidget.column)
        assertEquals(0, outcome.placedWidget.row)
        assertEquals(0, outcome.placedWidget.page)
        assertTrue(outcome.updatedPlacements.any { it.id == "src" })
        assertEquals(5, outcome.updatedPlacements.size)

        val widgetFootprint = LauncherLayoutEngine.widgetOccupiedCells(outcome.updatedWidgets, grid)
        val appCells = outcome.updatedPlacements.map { Triple(it.page, it.column, it.row) }
        assertEquals(appCells.size, appCells.toSet().size)
        assertTrue(appCells.none { it in widgetFootprint })
    }

    @Test
    fun placeWidgetWithHorizontalCascadeShiftsUpOnBottomEdge() {
        val grid = HomeGridSize.GRID_4X6
        val source = HomeItemPlacement("com.example.src", "com.example.src/.Main", page = 0, column = 1, row = 5, id = "src")

        val outcome = LauncherLayoutEngine.placeWidgetWithHorizontalCascade(
            currentPlacements = listOf(source),
            currentWidgets = emptyList(),
            sourcePlacement = source,
            newWidget = WidgetPlacement(
                appWidgetId = 202,
                providerComponentKey = "com.example.src/.TallWidget",
                sourcePackageName = source.packageName,
                sourceComponentKey = source.componentKey,
                page = 0,
                column = 1,
                row = 5,
                spanX = 2,
                spanY = 2,
                id = "w2",
            ),
            gridSize = grid,
        )

        // Bottom-edge overflow shifts upward to row = gridRows - spanY = 4 on same page 0
        assertEquals(0, outcome.placedWidget.page)
        assertEquals(1, outcome.placedWidget.column)
        assertEquals(4, outcome.placedWidget.row)
    }

    @Test
    fun placeWidgetPreservesAllAppsAcrossAllGridSizes() {
        for (grid in HomeGridSize.entries) {
            val placements = buildList {
                var idx = 0
                for (r in 0 until grid.rows) {
                    for (c in 0 until grid.columns) {
                        add(
                            HomeItemPlacement(
                                packageName = "com.example.app$idx",
                                componentKey = "com.example.app$idx/.Main",
                                page = 0,
                                column = c,
                                row = r,
                                id = "id_$idx",
                            )
                        )
                        idx++
                    }
                }
            }
            val anchor = placements.last()
            val outcome = LauncherLayoutEngine.placeWidgetWithHorizontalCascade(
                currentPlacements = placements,
                currentWidgets = emptyList(),
                sourcePlacement = anchor,
                newWidget = WidgetPlacement(
                    appWidgetId = 300 + grid.ordinal,
                    providerComponentKey = "${anchor.packageName}/.W",
                    sourcePackageName = anchor.packageName,
                    sourceComponentKey = anchor.componentKey,
                    page = 0,
                    column = anchor.column,
                    row = anchor.row,
                    spanX = 2,
                    spanY = 2,
                    id = "w_${grid.name}",
                ),
                gridSize = grid,
            )

            assertEquals(placements.size, outcome.updatedPlacements.size)
            assertEquals(grid.columns - 2, outcome.placedWidget.column)
            assertEquals(grid.rows - 2, outcome.placedWidget.row)
            val blocked = LauncherLayoutEngine.widgetOccupiedCells(outcome.updatedWidgets, grid)
            val appCells = outcome.updatedPlacements.map { Triple(it.page, it.column, it.row) }
            assertEquals(appCells.size, appCells.toSet().size)
            assertTrue(appCells.none { it in blocked })
            assertTrue(appCells.all { it.second in 0 until grid.columns && it.third in 0 until grid.rows })
        }
    }

    @Test
    fun revertWidgetToAppRestoresSourceAppAtAnchorCell() {
        val grid = HomeGridSize.GRID_4X6
        val app = sampleApp(7)
        val widget = WidgetPlacement(
            appWidgetId = 404,
            providerComponentKey = "com.example.app7/.Widget",
            sourcePackageName = app.packageName,
            sourceComponentKey = app.componentKey,
            page = 0,
            column = 2,
            row = 1,
            spanX = 2,
            spanY = 2,
            id = "w_revert",
        )
        val (updatedPlacements, updatedWidgets) = LauncherLayoutEngine.revertWidgetToApp(
            currentPlacements = emptyList(),
            currentWidgets = listOf(widget),
            targetWidget = widget,
            restoredApp = app,
            gridSize = grid,
        )

        assertTrue(updatedWidgets.isEmpty())
        assertEquals(1, updatedPlacements.size)
        val restored = updatedPlacements.first()
        assertEquals(app.packageName, restored.packageName)
        assertEquals(0, restored.page)
        assertEquals(2, restored.column)
        assertEquals(1, restored.row)
    }

    @Test
    fun dragHoverSkipsWidgetBlockedCells() {
        val grid = HomeGridSize.GRID_4X6
        val app1 = sampleApp(1)
        val app2 = sampleApp(2)
        val item1 = ResolvedHomeItem(
            placement = HomeItemPlacement(app1.packageName, app1.componentKey, page = 0, column = 0, row = 0, id = "i1"),
            app = app1,
        )
        val item2 = ResolvedHomeItem(
            placement = HomeItemPlacement(app2.packageName, app2.componentKey, page = 0, column = 1, row = 0, id = "i2"),
            app = app2,
        )
        // Widget occupies (page=0, col=2..3, row=0..1)
        val blocked = setOf(
            Triple(0, 2, 0),
            Triple(0, 3, 0),
            Triple(0, 2, 1),
            Triple(0, 3, 1),
        )

        val hovered = HomeGridDragPhysics.applyDragHoverToWorkingItems(
            workingItems = listOf(item1, item2),
            activeDraggingItemId = "i1",
            draggedApp = app1,
            targetPage = 0,
            targetColumn = 1,
            targetRow = 0,
            gridSize = grid,
            isHomeOnly = false,
            autoArrange = false,
            blockedCells = blocked,
        )

        val resultingCells = hovered.map { Triple(it.placement.page, it.placement.column, it.placement.row) }
        assertEquals(2, resultingCells.toSet().size)
        assertTrue("Dragged/cascaded apps must skip blocked widget cells", resultingCells.none { it in blocked })
        // Displaced item2 should skip (2,0) and (3,0) and land at (0,1)
        val movedItem2 = hovered.first { it.id == "i2" }
        assertEquals(0, movedItem2.placement.column)
        assertEquals(1, movedItem2.placement.row)
    }

    @Test
    fun widgetContextMenuTriggersBecomeIconAndRemove() {
        val app = sampleApp(5)
        val widget = CellItem.Widget(
            id = "w5",
            appWidgetId = 55,
            providerInfo = null,
            providerComponentKey = "com.example.app5/.Widget",
            sourcePackageName = app.packageName,
            sourceComponentKey = app.componentKey,
            sourceApp = app,
            page = 0,
            row = 0,
            col = 0,
            spanX = 2,
            spanY = 2,
        )
        var revertedWidget: CellItem.Widget? = null
        var removedWidget: CellItem.Widget? = null

        composeRule.setContent {
            RepixelUITheme(darkTheme = false, dynamicColor = false) {
                WidgetContextMenu(
                    menuState = WidgetContextMenuState(
                        widget = widget,
                        anchorBounds = Rect(80f, 180f, 360f, 440f),
                    ),
                    showRemoveAction = true,
                    onBecomeIcon = { revertedWidget = it },
                    onRemoveWidget = { removedWidget = it },
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("widget_context_menu").assertIsDisplayed()
        composeRule.onNodeWithTag("widget_context_menu_become_icon")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        assertEquals(widget, revertedWidget)

        composeRule.onNodeWithTag("widget_context_menu_remove")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        assertEquals(widget, removedWidget)
    }

    @Test
    fun pageOverviewCarouselRendersLightweightWidgetPreviewAndSnapshotKeyChanges() {
        val app = sampleApp(9)
        val widget = CellItem.Widget(
            id = "w_overview",
            appWidgetId = 99,
            providerInfo = null,
            providerComponentKey = "com.example.app9/.Clock",
            sourcePackageName = app.packageName,
            sourceComponentKey = app.componentKey,
            sourceApp = app,
            page = 0,
            row = 1,
            col = 1,
            spanX = 2,
            spanY = 2,
        )
        val snapshotCache = HomePageSnapshotCache()
        val keyWithoutWidget = snapshotCache.buildCacheKey(
            pageIndex = 0,
            items = emptyList(),
            gridSize = HomeGridSize.GRID_4X6,
            showLabels = true,
            isDefaultHomePage = true,
            surfaceTint = Color.White,
            accentColor = Color.Blue,
            labelColor = Color.Black,
            iconReadyCount = 1,
            widgets = emptyList(),
        )
        val keyWithWidget = snapshotCache.buildCacheKey(
            pageIndex = 0,
            items = emptyList(),
            gridSize = HomeGridSize.GRID_4X6,
            showLabels = true,
            isDefaultHomePage = true,
            surfaceTint = Color.White,
            accentColor = Color.Blue,
            labelColor = Color.Black,
            iconReadyCount = 1,
            widgets = listOf(widget),
        )
        assertNotEquals(keyWithoutWidget, keyWithWidget)

        composeRule.setContent {
            RepixelUITheme(darkTheme = false, dynamicColor = false) {
                PageOverviewCarousel(
                    items = emptyList(),
                    pageCount = 1,
                    initialPage = 0,
                    defaultHomePage = 0,
                    gridSize = HomeGridSize.GRID_4X6,
                    showHomeAppLabels = true,
                    snapshotCache = snapshotCache,
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onSelectPage = {},
                    onSetDefaultHomePage = {},
                    onReorderPages = { _, _ -> },
                    onDeleteEmptyPage = {},
                    onOpenSettings = {},
                    onDismissToEditGrid = {},
                    onDismissToHome = {},
                    widgets = listOf(widget),
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("overview_widget_preview_w_overview", useUnmergedTree = true)
            .assertExists()
        composeRule.onNodeWithText("Empty page").assertDoesNotExist()
    }

    @Test
    fun widgetJsonRoundTripAndSpanCalculation() {
        val original = listOf(
            WidgetPlacement(
                appWidgetId = 777,
                providerComponentKey = "com.example.weather/.ForecastWidget",
                sourcePackageName = "com.example.weather",
                sourceComponentKey = "com.example.weather/.MainActivity",
                page = 1,
                column = 0,
                row = 2,
                spanX = 4,
                spanY = 2,
                id = "widget_777",
            )
        )
        val encoded = LauncherPreferencesRepository.encodeWidgetsJson(original)
        val decoded = LauncherPreferencesRepository.decodeWidgetsJson(encoded)
        assertEquals(original, decoded)

        // Target cell dimensions take precedence and clamp to grid bounds
        val (clampedX, clampedY) = RepixelWidgetHost.computeWidgetSpanFromMetrics(
            targetCellWidth = 6,
            targetCellHeight = 8,
            minWidthDp = 110,
            minHeightDp = 110,
            gridSize = HomeGridSize.GRID_4X6,
        )
        assertEquals(4, clampedX)
        assertEquals(6, clampedY)

        // Fallback dp formula (ceil((dp + 30) / 70))
        val (dpSpanX, dpSpanY) = RepixelWidgetHost.computeWidgetSpanFromMetrics(
            targetCellWidth = 0,
            targetCellHeight = 0,
            minWidthDp = 110,
            minHeightDp = 180,
            gridSize = HomeGridSize.GRID_4X6,
        )
        assertEquals(2, dpSpanX)
        assertEquals(3, dpSpanY)
    }

    @Test
    fun pageReorderAndDeleteRemapWidgetsSafely() {
        val wPage0 = WidgetPlacement(
            id = "w0",
            appWidgetId = 10,
            providerComponentKey = "a/.W",
            sourcePackageName = "a",
            sourceComponentKey = "a/.M",
            page = 0,
            column = 0,
            row = 0,
            spanX = 2,
            spanY = 1,
        )
        val wPage2 = WidgetPlacement(
            id = "w2",
            appWidgetId = 20,
            providerComponentKey = "b/.W",
            sourcePackageName = "b",
            sourceComponentKey = "b/.M",
            page = 2,
            column = 1,
            row = 1,
            spanX = 2,
            spanY = 2,
        )

        val reordered = LauncherLayoutEngine.remapWidgetsForPageReorder(
            widgets = listOf(wPage0, wPage2),
            fromPage = 0,
            toPage = 2,
            totalPageCount = 3,
        )
        assertEquals(2, reordered.first { it.id == "w0" }.page)
        assertEquals(1, reordered.first { it.id == "w2" }.page)

        val (afterDelete, removedIds) = LauncherLayoutEngine.deleteWidgetsOnPage(
            widgets = listOf(wPage0, wPage2),
            targetPage = 0,
        )
        assertEquals(listOf(10), removedIds)
        assertEquals(1, afterDelete.size)
        assertEquals(1, afterDelete.first().page)
    }

    @Test
    fun hostViewHasMatchParentLayoutParamsAndWidgetCellRendersOnHomeGrid() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val hostView = com.example.widgets.RepixelAppWidgetHostView(context)
        assertEquals(android.view.ViewGroup.LayoutParams.MATCH_PARENT, hostView.layoutParams.width)
        assertEquals(android.view.ViewGroup.LayoutParams.MATCH_PARENT, hostView.layoutParams.height)

        val app = sampleApp(11)
        val widget = CellItem.Widget(
            id = "w_live_grid",
            appWidgetId = 111,
            providerInfo = null,
            providerComponentKey = "com.example.app11/.Widget",
            sourcePackageName = app.packageName,
            sourceComponentKey = app.componentKey,
            sourceApp = app,
            page = 0,
            row = 0,
            col = 0,
            spanX = 2,
            spanY = 2,
        )
        composeRule.setContent {
            RepixelUITheme(darkTheme = false, dynamicColor = false) {
                com.example.ui.screens.HomeWithDrawerScreen(
                    homeItems = emptyList(),
                    dockSlots = listOf(null, null, null, null),
                    gridSize = HomeGridSize.GRID_4X6,
                    iconSizeOption = AppIconSizeOption.MEDIUM,
                    showHomeAppLabels = true,
                    showDockBackground = true,
                    drawerProgress = { 0f },
                    dragState = com.example.model.DragState(),
                    activeDropTarget = com.example.model.DropTarget.None,
                    activeDraggingItemId = null,
                    dropImpactEvent = null,
                    pagerResetTrigger = 0,
                    loadIcon = { null },
                    getCachedIcon = { null },
                    rootCoordinates = { null },
                    onRegisterHomeGrid = { _, _ -> },
                    onRegisterDockBounds = {},
                    onRegisterDockSlotBounds = { _, _ -> },
                    onStartHomeItemDrag = { _, _ -> },
                    onStartDockSlotDrag = { _, _, _ -> },
                    onAppClick = {},
                    onAppLongClick = {},
                    onInteractiveDrawerDrag = { _, _ -> },
                    onInteractiveDrawerRelease = {},
                    onInteractiveDrawerCancel = {},
                    onShowHomeContextMenu = { _, _ -> },
                    onDismissHomeContextMenu = {},
                    onOpenSettings = {},
                    widgets = listOf(widget),
                    widgetHost = null,
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_widget_w_live_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("home_widget_fallback_w_live_grid").assertIsDisplayed()
    }

    @Test
    fun unboundWidgetIdReturnsNullFromHostAndFallbackCardTriggersRebind() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val host = RepixelWidgetHost(context)
        val dummyProviderInfo = android.appwidget.AppWidgetProviderInfo().apply {
            provider = android.content.ComponentName("com.example.app12", "com.example.app12.Widget")
        }

        // Unallocated/unbound appWidgetId=2 must return null and refuse createOrReuseHostView
        assertEquals(null, host.getBoundProviderInfo(2))
        assertEquals(null, host.createOrReuseHostView(context, 2, dummyProviderInfo))

        val app = sampleApp(12)
        val unboundWidget = CellItem.Widget(
            id = "w_stale_2",
            appWidgetId = 2,
            providerInfo = null,
            providerComponentKey = "com.example.app12/.Widget",
            sourcePackageName = app.packageName,
            sourceComponentKey = app.componentKey,
            sourceApp = app,
            page = 0,
            row = 0,
            col = 0,
            spanX = 2,
            spanY = 2,
        )
        var rebindRequestedFor: CellItem.Widget? = null

        composeRule.setContent {
            RepixelUITheme(darkTheme = false, dynamicColor = false) {
                com.example.ui.screens.HomeWithDrawerScreen(
                    homeItems = emptyList(),
                    dockSlots = listOf(null, null, null, null),
                    gridSize = HomeGridSize.GRID_4X6,
                    iconSizeOption = AppIconSizeOption.MEDIUM,
                    showHomeAppLabels = true,
                    showDockBackground = true,
                    drawerProgress = { 0f },
                    dragState = com.example.model.DragState(),
                    activeDropTarget = com.example.model.DropTarget.None,
                    activeDraggingItemId = null,
                    dropImpactEvent = null,
                    pagerResetTrigger = 0,
                    loadIcon = { null },
                    getCachedIcon = { null },
                    rootCoordinates = { null },
                    onRegisterHomeGrid = { _, _ -> },
                    onRegisterDockBounds = {},
                    onRegisterDockSlotBounds = { _, _ -> },
                    onStartHomeItemDrag = { _, _ -> },
                    onStartDockSlotDrag = { _, _, _ -> },
                    onAppClick = {},
                    onAppLongClick = {},
                    onInteractiveDrawerDrag = { _, _ -> },
                    onInteractiveDrawerRelease = {},
                    onInteractiveDrawerCancel = {},
                    onShowHomeContextMenu = { _, _ -> },
                    onDismissHomeContextMenu = {},
                    onOpenSettings = {},
                    widgets = listOf(unboundWidget),
                    widgetHost = host,
                    onRebindWidget = { rebindRequestedFor = it },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_widget_fallback_w_stale_2")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        assertEquals(unboundWidget, rebindRequestedFor)
    }

    @Test
    fun widgetResizeBoundsRespectProviderResizeModeAndGridLimits() {
        val grid = HomeGridSize.GRID_4X6

        val none = RepixelWidgetHost.computeWidgetResizeBoundsFromMetrics(
            resizeMode = android.appwidget.AppWidgetProviderInfo.RESIZE_NONE,
            minResizeWidthDp = 40,
            minResizeHeightDp = 40,
            maxResizeWidthDp = 400,
            maxResizeHeightDp = 400,
            currentSpanX = 2,
            currentSpanY = 2,
            gridSize = grid,
        )
        assertFalse(none.isResizable)
        assertFalse(none.canResizeHorizontal)
        assertFalse(none.canResizeVertical)
        assertEquals(2, none.minSpanX)
        assertEquals(2, none.maxSpanX)
        assertEquals(2, none.minSpanY)
        assertEquals(2, none.maxSpanY)

        val horiz = RepixelWidgetHost.computeWidgetResizeBoundsFromMetrics(
            resizeMode = android.appwidget.AppWidgetProviderInfo.RESIZE_HORIZONTAL,
            minResizeWidthDp = 110, // 2 cells
            minResizeHeightDp = 40,
            maxResizeWidthDp = 180, // 3 cells
            maxResizeHeightDp = 400,
            currentSpanX = 2,
            currentSpanY = 2,
            gridSize = grid,
        )
        assertTrue(horiz.canResizeHorizontal)
        assertFalse(horiz.canResizeVertical)
        assertEquals(2, horiz.minSpanX)
        assertEquals(3, horiz.maxSpanX)
        assertEquals(2, horiz.minSpanY)
        assertEquals(2, horiz.maxSpanY)

        val bothClamped = RepixelWidgetHost.computeWidgetResizeBoundsFromMetrics(
            resizeMode = android.appwidget.AppWidgetProviderInfo.RESIZE_BOTH,
            minResizeWidthDp = 40, // 1 cell
            minResizeHeightDp = 110, // 2 cells
            maxResizeWidthDp = 900, // exceeds grid -> clamp to 4
            maxResizeHeightDp = 900, // exceeds grid -> clamp to 6
            currentSpanX = 2,
            currentSpanY = 2,
            gridSize = grid,
        )
        assertTrue(bothClamped.canResizeHorizontal)
        assertTrue(bothClamped.canResizeVertical)
        assertEquals(1, bothClamped.minSpanX)
        assertEquals(4, bothClamped.maxSpanX)
        assertEquals(2, bothClamped.minSpanY)
        assertEquals(6, bothClamped.maxSpanY)
    }

    @Test
    fun resizeWidgetCascadesOverlappingAppsAndRejectsWidgetOverlap() {
        val grid = HomeGridSize.GRID_4X6
        val widgetA = WidgetPlacement(
            id = "wA",
            appWidgetId = 10,
            providerComponentKey = "com.example.a/.W",
            sourcePackageName = "com.example.a",
            page = 0,
            column = 0,
            row = 0,
            spanX = 2,
            spanY = 2,
        )
        val widgetB = WidgetPlacement(
            id = "wB",
            appWidgetId = 11,
            providerComponentKey = "com.example.b/.W",
            sourcePackageName = "com.example.b",
            page = 0,
            column = 3,
            row = 0,
            spanX = 1,
            spanY = 2,
        )
        val appInPath = HomeItemPlacement(
            packageName = "com.example.app1",
            componentKey = "com.example.app1/.Main",
            page = 0,
            column = 2,
            row = 0,
            id = "app1",
        )
        val bounds = com.example.model.WidgetResizeBounds(
            canResizeHorizontal = true,
            canResizeVertical = true,
            minSpanX = 1,
            minSpanY = 1,
            maxSpanX = 4,
            maxSpanY = 4,
        )

        // Expanding widgetA from 2x2 to 3x2 overlaps appInPath at (2,0) -> cascades appInPath safely
        val expanded = LauncherLayoutEngine.resizeWidgetWithHorizontalCascade(
            currentPlacements = listOf(appInPath),
            currentWidgets = listOf(widgetA, widgetB),
            targetWidgetId = "wA",
            newCol = 0,
            newRow = 0,
            newSpanX = 3,
            newSpanY = 2,
            gridSize = grid,
            resizeBounds = bounds,
        )
        assertTrue(expanded != null)
        assertEquals(3, expanded!!.placedWidget.spanX)
        val blocked = LauncherLayoutEngine.widgetOccupiedCells(expanded.updatedWidgets, grid)
        val movedApp = expanded.updatedPlacements.single()
        assertFalse(Triple(movedApp.page, movedApp.column, movedApp.row) in blocked)

        // Expanding widgetA to 4x2 would overlap widgetB at col=3 -> must be rejected (null)
        val overlapRejected = LauncherLayoutEngine.resizeWidgetWithHorizontalCascade(
            currentPlacements = listOf(appInPath),
            currentWidgets = listOf(widgetA, widgetB),
            targetWidgetId = "wA",
            newCol = 0,
            newRow = 0,
            newSpanX = 4,
            newSpanY = 2,
            gridSize = grid,
            resizeBounds = bounds,
        )
        assertEquals(null, overlapRejected)

        // Snapped resize rect stops cleanly before widgetB when dragging right handle past col 3
        val otherCells = LauncherLayoutEngine.widgetOccupiedCells(listOf(widgetB), grid)
        val snapped = com.example.ui.components.computeSnappedResizeRect(
            edge = com.example.model.WidgetResizeEdge.RIGHT,
            startCol = 0,
            startRow = 0,
            startSpanX = 2,
            startSpanY = 2,
            page = 0,
            dragDeltaXPx = 300f,
            dragDeltaYPx = 0f,
            cellStepXPx = 100f,
            cellStepYPx = 100f,
            gridSize = grid,
            bounds = bounds,
            otherWidgetCells = otherCells,
        )
        assertEquals(3, snapped.spanX)
        assertEquals(0, snapped.col)
    }

    @Test
    fun moveWidgetClampsAnchorToGridBoundsAndCascadesAppsAcrossPages() {
        val grid = HomeGridSize.GRID_4X6
        val metrics = com.example.model.HomeGridLayoutMetrics(
            gridBoundsInRoot = Rect(0f, 0f, 400f, 600f),
            page = 1,
            cellWidthPx = 100f,
            columnSpacingPx = 0f,
            rowHeightPx = 100f,
        )
        // Drop near bottom-right corner for 2x2 widget clamps to (col=2, row=4)
        val (clampedCol, clampedRow) = com.example.ui.components.computeWidgetDropAnchor(
            widgetTopLeftInRoot = androidx.compose.ui.geometry.Offset(380f, 580f),
            metrics = metrics,
            spanX = 2,
            spanY = 2,
            gridSize = grid,
        )
        assertEquals(2, clampedCol)
        assertEquals(4, clampedRow)

        val widget = WidgetPlacement(
            id = "wMove",
            appWidgetId = 20,
            providerComponentKey = "com.example.m/.W",
            sourcePackageName = "com.example.m",
            page = 0,
            column = 0,
            row = 0,
            spanX = 2,
            spanY = 2,
        )
        val targetPageApp = HomeItemPlacement(
            packageName = "com.example.app2",
            componentKey = "com.example.app2/.Main",
            page = 1,
            column = 2,
            row = 4,
            id = "app2",
        )
        val moved = LauncherLayoutEngine.moveWidgetWithHorizontalCascade(
            currentPlacements = listOf(targetPageApp),
            currentWidgets = listOf(widget),
            targetWidgetId = "wMove",
            targetPage = 1,
            targetCol = 3, // overflows -> clamped to 2
            targetRow = 5, // overflows -> clamped to 4
            gridSize = grid,
        )
        assertTrue(moved != null)
        assertEquals(1, moved!!.placedWidget.page)
        assertEquals(2, moved.placedWidget.column)
        assertEquals(4, moved.placedWidget.row)
        val blocked = LauncherLayoutEngine.widgetOccupiedCells(moved.updatedWidgets, grid)
        val shiftedApp = moved.updatedPlacements.single()
        assertFalse(Triple(shiftedApp.page, shiftedApp.column, shiftedApp.row) in blocked)
    }

    @Test
    fun widgetResizeFrameShowsHandlesMatchingResizeModeAndDismissesOnOutsideTap() {
        val app = sampleApp(15)
        val widget = CellItem.Widget(
            id = "w_frame",
            appWidgetId = 150,
            providerInfo = null,
            providerComponentKey = "com.example.app15/.Widget",
            sourcePackageName = app.packageName,
            sourceComponentKey = app.componentKey,
            sourceApp = app,
            page = 0,
            row = 1,
            col = 1,
            spanX = 2,
            spanY = 2,
        )
        val metrics = com.example.model.HomeGridLayoutMetrics(
            gridBoundsInRoot = Rect(0f, 0f, 400f, 600f),
            page = 0,
            cellWidthPx = 96f,
            columnSpacingPx = 4f,
            rowHeightPx = 100f,
        )
        var dismissed = false
        var currentBounds by mutableStateOf(
            com.example.model.WidgetResizeBounds(
                canResizeHorizontal = true,
                canResizeVertical = false,
                minSpanX = 1,
                minSpanY = 2,
                maxSpanX = 4,
                maxSpanY = 2,
            )
        )

        composeRule.setContent {
            RepixelUITheme(darkTheme = false, dynamicColor = false) {
                com.example.ui.components.WidgetResizeFrameOverlay(
                    widget = widget,
                    gridMetrics = metrics,
                    gridSize = HomeGridSize.GRID_4X6,
                    resizeBounds = currentBounds,
                    otherWidgetCells = emptySet(),
                    onHandleDragStart = {},
                    onPreviewResize = { _, _, _, _ -> },
                    onCommitResize = { _, _, _, _ -> },
                    onCancelResize = {},
                    onStartWidgetDrag = { _, _, _ -> },
                    onDismiss = { dismissed = true },
                )
            }
        }
        composeRule.waitForIdle()

        // Horizontal-only mode shows left/right handles and hides top/bottom handles
        composeRule.onNodeWithTag("widget_resize_frame").assertIsDisplayed()
        composeRule.onNodeWithTag("widget_resize_handle_left").assertIsDisplayed()
        composeRule.onNodeWithTag("widget_resize_handle_right").assertIsDisplayed()
        composeRule.onNodeWithTag("widget_resize_handle_top").assertDoesNotExist()
        composeRule.onNodeWithTag("widget_resize_handle_bottom").assertDoesNotExist()

        // Switch to RESIZE_NONE -> all 4 handles hidden
        currentBounds = com.example.model.WidgetResizeBounds(
            canResizeHorizontal = false,
            canResizeVertical = false,
            minSpanX = 2,
            minSpanY = 2,
            maxSpanX = 2,
            maxSpanY = 2,
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("widget_resize_handle_left").assertDoesNotExist()
        composeRule.onNodeWithTag("widget_resize_handle_right").assertDoesNotExist()
        composeRule.onNodeWithTag("widget_resize_handle_top").assertDoesNotExist()
        composeRule.onNodeWithTag("widget_resize_handle_bottom").assertDoesNotExist()

        // Tapping inside the widget frame keeps resize mode open
        composeRule.onNodeWithTag("widget_resize_frame").performClick()
        composeRule.waitForIdle()
        assertFalse(dismissed)

        // Tapping outside the widget frame (top-left outside col 1..2, row 1..2) dismisses resize mode cleanly
        composeRule.onNodeWithTag("widget_resize_dismiss_backdrop").performTouchInput {
            click(Offset(10f, 10f))
        }
        composeRule.waitForIdle()
        assertTrue(dismissed)
    }

    @Test
    fun autoSortAndCompactionFlowAroundWidgetsWithoutOverlap() {
        val grid = HomeGridSize.GRID_4X6
        val widget = WidgetPlacement(
            id = "w_center",
            appWidgetId = 501,
            providerComponentKey = "com.example.clock/.ClockProvider",
            sourcePackageName = "com.example.clock",
            sourceComponentKey = "com.example.clock/.MainActivity",
            page = 0,
            column = 1,
            row = 0,
            spanX = 2,
            spanY = 2,
        )
        val blocked = LauncherLayoutEngine.widgetOccupiedCells(listOf(widget), grid)
        assertEquals(
            setOf(
                Triple(0, 1, 0),
                Triple(0, 2, 0),
                Triple(0, 1, 1),
                Triple(0, 2, 1),
            ),
            blocked,
        )

        val labels = listOf("Delta", "Alpha", "Hotel", "Charlie", "Golf", "Bravo", "Foxtrot", "Echo")
        val apps = labels.mapIndexed { idx, label ->
            testApp("com.example.app$idx", label)
        }
        // Intentionally start with placements colliding directly with the widget footprint
        val initialPlacements = apps.mapIndexed { idx, app ->
            HomeItemPlacement(
                packageName = app.packageName,
                componentKey = app.componentKey,
                page = 0,
                column = idx % 4,
                row = idx / 4,
                id = "p_$idx",
            )
        }

        val expectedSlots = listOf(
            Triple(0, 0, 0),
            Triple(0, 3, 0),
            Triple(0, 0, 1),
            Triple(0, 3, 1),
            Triple(0, 0, 2),
            Triple(0, 1, 2),
            Triple(0, 2, 2),
            Triple(0, 3, 2),
        )

        val compacted = LauncherLayoutEngine.compactPreservingOrder(
            currentPlacements = initialPlacements,
            allApps = apps,
            gridSize = grid,
            blockedCells = blocked,
        )
        assertEquals(expectedSlots, compacted.map { Triple(it.page, it.column, it.row) })
        assertTrue(compacted.none { Triple(it.page, it.column, it.row) in blocked })

        val sorted = LauncherLayoutEngine.sortHomeOnlyAlphabetically(
            currentPlacements = initialPlacements,
            allApps = apps,
            gridSize = grid,
            blockedCells = blocked,
        )
        assertEquals(expectedSlots, sorted.map { Triple(it.page, it.column, it.row) })
        assertTrue(sorted.none { Triple(it.page, it.column, it.row) in blocked })
        // First slot (0,0,0) must be Alpha, second slot (0,3,0) must be Bravo
        val appByKey = apps.associateBy { it.componentKey }
        assertEquals("Alpha", appByKey[sorted[0].componentKey]?.label)
        assertEquals("Bravo", appByKey[sorted[1].componentKey]?.label)

        // resolveHomeItems also honors blockedCells when experimental widgets are enabled
        val resolvedDrawerHome = LauncherLayoutEngine.resolveHomeItems(
            placements = initialPlacements,
            allApps = apps,
            gridSize = grid,
            blockedCells = blocked,
        )
        assertEquals(apps.size, resolvedDrawerHome.size)
        assertTrue(
            resolvedDrawerHome.none {
                Triple(it.placement.page, it.placement.column, it.placement.row) in blocked
            }
        )
    }

    @Test
    fun widgetPlaceMoveResizeAndRevertAutoCompactAroundWidgetsWhenAutoArrangeOn() {
        val grid = HomeGridSize.GRID_4X6
        val apps = (0 until 7).map { idx -> testApp("com.example.auto$idx", "App $idx") }
        val initialPlacements = apps.mapIndexed { idx, app ->
            HomeItemPlacement(
                packageName = app.packageName,
                componentKey = app.componentKey,
                page = 0,
                column = idx % 4,
                row = idx / 4,
                id = "a_$idx",
            )
        }

        // 1. Place widget (2x2) from App 0 at (0,0) with autoArrange = true
        val newWidget = WidgetPlacement(
            id = "w_auto",
            appWidgetId = 601,
            providerComponentKey = "com.example.auto0/.WidgetProvider",
            sourcePackageName = apps[0].packageName,
            sourceComponentKey = apps[0].componentKey,
            page = 0,
            column = 0,
            row = 0,
            spanX = 2,
            spanY = 2,
        )
        val placed = LauncherLayoutEngine.placeWidgetWithHorizontalCascade(
            currentPlacements = initialPlacements,
            currentWidgets = emptyList(),
            sourcePlacement = initialPlacements[0],
            newWidget = newWidget,
            gridSize = grid,
            autoArrange = true,
            removeSourcePlacement = true,
        )
        val placedBlocked = LauncherLayoutEngine.widgetOccupiedCells(placed.updatedWidgets, grid)
        assertEquals(6, placed.updatedPlacements.size)
        assertTrue(placed.updatedPlacements.none { Triple(it.page, it.column, it.row) in placedBlocked })
        assertEquals(
            listOf(
                Triple(0, 2, 0),
                Triple(0, 3, 0),
                Triple(0, 2, 1),
                Triple(0, 3, 1),
                Triple(0, 0, 2),
                Triple(0, 1, 2),
            ),
            placed.updatedPlacements.map { Triple(it.page, it.column, it.row) },
        )

        // 2. Move widget to (col=2, row=1) with autoArrange = true -> icons backfill (0,0..3) and flow around widget
        val moved = LauncherLayoutEngine.moveWidgetWithHorizontalCascade(
            currentPlacements = placed.updatedPlacements,
            currentWidgets = placed.updatedWidgets,
            targetWidgetId = "w_auto",
            targetPage = 0,
            targetCol = 2,
            targetRow = 1,
            gridSize = grid,
            autoArrange = true,
        )!!
        val movedBlocked = LauncherLayoutEngine.widgetOccupiedCells(moved.updatedWidgets, grid)
        assertEquals(6, moved.updatedPlacements.size)
        assertTrue(moved.updatedPlacements.none { Triple(it.page, it.column, it.row) in movedBlocked })
        assertEquals(
            listOf(
                Triple(0, 0, 0),
                Triple(0, 1, 0),
                Triple(0, 2, 0),
                Triple(0, 3, 0),
                Triple(0, 0, 1),
                Triple(0, 1, 1),
            ),
            moved.updatedPlacements.map { Triple(it.page, it.column, it.row) },
        )

        // 3. Resize widget to (col=1, row=0, spanX=3, spanY=2) with autoArrange = true
        val resized = LauncherLayoutEngine.resizeWidgetWithHorizontalCascade(
            currentPlacements = moved.updatedPlacements,
            currentWidgets = moved.updatedWidgets,
            targetWidgetId = "w_auto",
            newCol = 1,
            newRow = 0,
            newSpanX = 3,
            newSpanY = 2,
            gridSize = grid,
            autoArrange = true,
        )!!
        val resizedBlocked = LauncherLayoutEngine.widgetOccupiedCells(resized.updatedWidgets, grid)
        assertEquals(6, resized.updatedPlacements.size)
        assertTrue(resized.updatedPlacements.none { Triple(it.page, it.column, it.row) in resizedBlocked })
        assertEquals(
            listOf(
                Triple(0, 0, 0),
                Triple(0, 0, 1),
                Triple(0, 0, 2),
                Triple(0, 1, 2),
                Triple(0, 2, 2),
                Triple(0, 3, 2),
            ),
            resized.updatedPlacements.map { Triple(it.page, it.column, it.row) },
        )

        // 4. Revert widget back to icon with autoArrange = true -> all 7 icons compact cleanly from (0,0)
        val (revertedPlacements, remainingWidgets) = LauncherLayoutEngine.revertWidgetToApp(
            currentPlacements = resized.updatedPlacements,
            currentWidgets = resized.updatedWidgets,
            targetWidget = resized.placedWidget,
            restoredApp = apps[0],
            gridSize = grid,
            autoArrange = true,
        )
        assertTrue(remainingWidgets.isEmpty())
        assertEquals(7, revertedPlacements.size)
        assertEquals(
            listOf(
                Triple(0, 0, 0),
                Triple(0, 1, 0),
                Triple(0, 2, 0),
                Triple(0, 3, 0),
                Triple(0, 0, 1),
                Triple(0, 1, 1),
                Triple(0, 2, 1),
            ),
            revertedPlacements.map { Triple(it.page, it.column, it.row) },
        )
    }

    @Test
    fun appDragInAutoArrangeAndFreeGridNeverOverlapsOrDisplacesWidgets() {
        val grid = HomeGridSize.GRID_4X6
        val widget = WidgetPlacement(
            id = "w_block",
            appWidgetId = 701,
            providerComponentKey = "com.example.weather/.Provider",
            sourcePackageName = "com.example.weather",
            sourceComponentKey = "com.example.weather/.MainActivity",
            page = 0,
            column = 1,
            row = 0,
            spanX = 2,
            spanY = 2,
        )
        val blocked = LauncherLayoutEngine.widgetOccupiedCells(listOf(widget), grid)

        val apps = (0 until 4).map { idx -> testApp("com.example.drag$idx", "Drag $idx") }
        val slots = listOf(
            Triple(0, 0, 0),
            Triple(0, 3, 0),
            Triple(0, 0, 1),
            Triple(0, 3, 1),
        )
        val workingItems = apps.mapIndexed { idx, app ->
            val (p, c, r) = slots[idx]
            ResolvedHomeItem(
                app = app,
                placement = HomeItemPlacement(
                    packageName = app.packageName,
                    componentKey = app.componentKey,
                    page = p,
                    column = c,
                    row = r,
                    id = "d_$idx",
                ),
            )
        }

        // Auto-arrange ON: drag app 0 directly over widget cell (0, 2, 0) -> snaps around widget to (0, 3, 0)
        val autoAfterHover = HomeGridDragPhysics.applyDragHoverToWorkingItems(
            workingItems = workingItems,
            activeDraggingItemId = "d_0",
            draggedApp = apps[0],
            targetPage = 0,
            targetColumn = 2,
            targetRow = 0,
            gridSize = grid,
            isHomeOnly = true,
            autoArrange = true,
            blockedCells = blocked,
        )
        assertEquals(4, autoAfterHover.size)
        assertTrue(
            autoAfterHover.none {
                Triple(it.placement.page, it.placement.column, it.placement.row) in blocked
            }
        )
        assertEquals(
            slots.toSet(),
            autoAfterHover.map { Triple(it.placement.page, it.placement.column, it.placement.row) }.toSet(),
        )
        val movedDrag0 = autoAfterHover.first { it.id == "d_0" }
        assertEquals(Triple(0, 3, 0), Triple(movedDrag0.placement.page, movedDrag0.placement.column, movedDrag0.placement.row))

        // Free-grid mode (autoArrange = false): drag app 0 onto widget cell (0, 1, 0) -> never overlaps widget
        val freeAfterHover = HomeGridDragPhysics.applyDragHoverToWorkingItems(
            workingItems = workingItems,
            activeDraggingItemId = "d_0",
            draggedApp = apps[0],
            targetPage = 0,
            targetColumn = 1,
            targetRow = 0,
            gridSize = grid,
            isHomeOnly = false,
            autoArrange = false,
            blockedCells = blocked,
        )
        assertEquals(4, freeAfterHover.size)
        assertTrue(
            freeAfterHover.none {
                Triple(it.placement.page, it.placement.column, it.placement.row) in blocked
            }
        )
        assertEquals(
            4,
            freeAfterHover.map { Triple(it.placement.page, it.placement.column, it.placement.row) }.toSet().size,
        )
    }

    @Test
    fun providerPixelDimensionsConvertWithDensityAndAllowTwoByOneAndTwoByTwoResize() {
        val grid = HomeGridSize.GRID_4X6
        val density = 3.0f
        // Realistic phone grid metrics at 3.0x density (~384dp grid width, ~600dp height)
        val phoneMetrics = com.example.model.HomeGridLayoutMetrics(
            gridBoundsInRoot = Rect(0f, 0f, 1152f, 1800f),
            page = 0,
            cellWidthPx = 279f,
            columnSpacingPx = 12f,
            rowHeightPx = 300f,
        )
        // Android AppWidgetProviderInfo stores minWidth/minResizeWidth/maxResizeWidth in px!
        val info2x1Min = android.appwidget.AppWidgetProviderInfo().apply {
            resizeMode = android.appwidget.AppWidgetProviderInfo.RESIZE_BOTH
            minWidth = (110 * density).toInt() // 330px -> 110dp
            minHeight = (110 * density).toInt() // 330px -> 110dp (2x2 default)
            minResizeWidth = (110 * density).toInt() // 330px -> 110dp (2 cols)
            minResizeHeight = (40 * density).toInt() // 120px -> 40dp (1 row)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                targetCellWidth = 2
                targetCellHeight = 2
                maxResizeWidth = (320 * density).toInt() // 4 cols
                maxResizeHeight = (320 * density).toInt() // 4+ rows
            }
        }

        val (spanX, spanY) = RepixelWidgetHost.computeWidgetSpan(
            providerInfo = info2x1Min,
            gridSize = grid,
            density = density,
            gridMetrics = phoneMetrics,
        )
        assertEquals(2, spanX)
        assertEquals(2, spanY)

        val bounds = RepixelWidgetHost.computeWidgetResizeBounds(
            providerInfo = info2x1Min,
            currentSpanX = spanX,
            currentSpanY = spanY,
            gridSize = grid,
            density = density,
            gridMetrics = phoneMetrics,
        )
        assertTrue(bounds.canResizeHorizontal)
        assertTrue(bounds.canResizeVertical)
        assertEquals(2, bounds.minSpanX)
        assertEquals(1, bounds.minSpanY)
        assertEquals(4, bounds.maxSpanX)
        assertTrue("2x2 -> 2x1 resize must be permitted without clamping to 3x4", bounds.maxSpanY >= 4)

        // Even a 130dp minResizeWidth fits comfortably inside 2 real columns (~182dp inner)
        val infoActualFit = android.appwidget.AppWidgetProviderInfo().apply {
            resizeMode = android.appwidget.AppWidgetProviderInfo.RESIZE_BOTH
            minWidth = (130 * density).toInt()
            minHeight = (110 * density).toInt()
            minResizeWidth = (130 * density).toInt()
            minResizeHeight = (80 * density).toInt()
        }
        val actualFitBounds = RepixelWidgetHost.computeWidgetResizeBounds(
            providerInfo = infoActualFit,
            currentSpanX = 2,
            currentSpanY = 2,
            gridSize = grid,
            density = density,
            gridMetrics = phoneMetrics,
        )
        assertEquals(2, actualFitBounds.minSpanX)
        assertEquals(1, actualFitBounds.minSpanY)
    }

    @Test
    fun widgetResizeFrameSequentialHandleDragsCommitAndAllowReResizingWithoutJump() {
        val app = sampleApp(21)
        val metrics = com.example.model.HomeGridLayoutMetrics(
            gridBoundsInRoot = Rect(0f, 0f, 400f, 600f),
            page = 0,
            cellWidthPx = 100f,
            columnSpacingPx = 0f,
            rowHeightPx = 100f,
        )
        val bounds = com.example.model.WidgetResizeBounds(
            canResizeHorizontal = true,
            canResizeVertical = true,
            minSpanX = 1,
            minSpanY = 1,
            maxSpanX = 4,
            maxSpanY = 6,
        )
        var committedWidget by mutableStateOf(
            CellItem.Widget(
                id = "w_seq",
                appWidgetId = 210,
                providerInfo = null,
                providerComponentKey = "com.example.app21/.Widget",
                sourcePackageName = app.packageName,
                sourceComponentKey = app.componentKey,
                sourceApp = app,
                page = 0,
                row = 1,
                col = 0,
                spanX = 2,
                spanY = 2,
            )
        )
        val commits = mutableListOf<List<Int>>()
        var dragStartedFromFrame = false

        composeRule.setContent {
            RepixelUITheme(darkTheme = false, dynamicColor = false) {
                com.example.ui.components.WidgetResizeFrameOverlay(
                    widget = committedWidget,
                    gridMetrics = metrics,
                    gridSize = HomeGridSize.GRID_4X6,
                    resizeBounds = bounds,
                    otherWidgetCells = emptySet(),
                    onHandleDragStart = {},
                    onPreviewResize = { _, _, _, _ -> },
                    onCommitResize = { c, r, sx, sy ->
                        commits.add(listOf(c, r, sx, sy))
                        committedWidget = committedWidget.copy(col = c, row = r, spanX = sx, spanY = sy)
                    },
                    onCancelResize = {},
                    onStartWidgetDrag = { _, _, _ -> dragStartedFromFrame = true },
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Expand right handle by +100px -> 3x2 (must not overshoot to 3x4/maxSpan!)
        composeRule.onNodeWithTag("widget_resize_handle_right").performTouchInput {
            down(center)
            moveBy(Offset(105f, 0f))
            up()
        }
        composeRule.waitForIdle()
        assertEquals(listOf(0, 1, 3, 2), commits.last())

        // 2. Immediately shrink bottom handle by -100px -> 3x1 (verifies re-resize works without dismissing)
        composeRule.onNodeWithTag("widget_resize_handle_bottom").performTouchInput {
            down(center)
            moveBy(Offset(0f, -105f))
            up()
        }
        composeRule.waitForIdle()
        assertEquals(listOf(0, 1, 3, 1), commits.last())

        // 3. Shrink right handle back to 2x1 -> 2x1
        composeRule.onNodeWithTag("widget_resize_handle_right").performTouchInput {
            down(center)
            moveBy(Offset(-105f, 0f))
            up()
        }
        composeRule.waitForIdle()
        assertEquals(listOf(0, 1, 2, 1), commits.last())

        // 4. Drag frame interior -> initiates widget drag-and-drop
        composeRule.onNodeWithTag("widget_resize_frame").performTouchInput {
            down(center)
            moveBy(Offset(40f, 60f))
            up()
        }
        composeRule.waitForIdle()
        assertTrue(dragStartedFromFrame)
    }

    @Test
    fun autoSortAllowsMovingWidgetAnywhereIncludingBottomAndNewPage() {
        val grid = HomeGridSize.GRID_4X6
        val apps = (0 until 8).map { idx -> testApp("com.example.free$idx", "Free $idx") }
        val placements = apps.mapIndexed { idx, app ->
            HomeItemPlacement(
                packageName = app.packageName,
                componentKey = app.componentKey,
                page = 0,
                column = idx % 4,
                row = 2 + (idx / 4),
                id = "f_$idx",
            )
        }
        val widget = WidgetPlacement(
            id = "w_free_move",
            appWidgetId = 808,
            providerComponentKey = "com.example.clock/.ClockProvider",
            sourcePackageName = "com.example.clock",
            page = 0,
            column = 0,
            row = 0,
            spanX = 2,
            spanY = 2,
        )

        // Move widget to bottom-right of page 0 with autoArrange = true
        val bottomMove = LauncherLayoutEngine.moveWidgetWithHorizontalCascade(
            currentPlacements = placements,
            currentWidgets = listOf(widget),
            targetWidgetId = "w_free_move",
            targetPage = 0,
            targetCol = 2,
            targetRow = 4,
            gridSize = grid,
            autoArrange = true,
        )!!
        assertEquals(Triple(0, 2, 4), Triple(bottomMove.placedWidget.page, bottomMove.placedWidget.column, bottomMove.placedWidget.row))
        assertEquals(8, bottomMove.updatedPlacements.size)
        val bottomBlocked = LauncherLayoutEngine.widgetOccupiedCells(bottomMove.updatedWidgets, grid)
        assertTrue(bottomMove.updatedPlacements.none { Triple(it.page, it.column, it.row) in bottomBlocked })

        // Move widget to middle (col=1, row=2) with autoArrange = true
        val middleMove = LauncherLayoutEngine.moveWidgetWithHorizontalCascade(
            currentPlacements = bottomMove.updatedPlacements,
            currentWidgets = bottomMove.updatedWidgets,
            targetWidgetId = "w_free_move",
            targetPage = 0,
            targetCol = 1,
            targetRow = 2,
            gridSize = grid,
            autoArrange = true,
        )!!
        assertEquals(Triple(0, 1, 2), Triple(middleMove.placedWidget.page, middleMove.placedWidget.column, middleMove.placedWidget.row))
        val middleBlocked = LauncherLayoutEngine.widgetOccupiedCells(middleMove.updatedWidgets, grid)
        assertTrue(middleMove.updatedPlacements.none { Triple(it.page, it.column, it.row) in middleBlocked })

        // Move widget onto new trailing page 1 with autoArrange = true -> widget stays on page 1, icons compact on page 0
        val page1Move = LauncherLayoutEngine.moveWidgetWithHorizontalCascade(
            currentPlacements = middleMove.updatedPlacements,
            currentWidgets = middleMove.updatedWidgets,
            targetWidgetId = "w_free_move",
            targetPage = 1,
            targetCol = 1,
            targetRow = 3,
            gridSize = grid,
            autoArrange = true,
        )!!
        assertEquals(Triple(1, 1, 3), Triple(page1Move.placedWidget.page, page1Move.placedWidget.column, page1Move.placedWidget.row))
        assertTrue(page1Move.updatedPlacements.all { it.page == 0 })
        assertEquals(
            2,
            LauncherLayoutEngine.resolveTotalPageCountWithWidgets(
                placements = page1Move.updatedPlacements,
                widgets = page1Move.updatedWidgets,
                explicitEmptyPages = emptySet(),
            ),
        )
    }

    @Test
    fun addingWidgetFromOverviewOrDrawerFindsCleanSlotAndKeepsAllIcons() {
        val grid = HomeGridSize.GRID_4X6
        val apps = (0 until 4).map { idx ->
            HomeItemPlacement(
                packageName = "com.example.keep$idx",
                componentKey = "com.example.keep$idx/.Main",
                page = 0,
                column = idx,
                row = 0,
                id = "keep_$idx",
            )
        }
        val outcome = LauncherLayoutEngine.placeWidgetWithHorizontalCascade(
            currentPlacements = apps,
            currentWidgets = emptyList(),
            sourcePlacement = null,
            newWidget = WidgetPlacement(
                appWidgetId = 909,
                providerComponentKey = "com.example.weather/.ForecastWidget",
                sourcePackageName = "com.example.weather",
                page = 0,
                column = 0,
                row = 0,
                spanX = 2,
                spanY = 2,
                id = "w_add_clean",
            ),
            gridSize = grid,
            preferredPage = 0,
            removeSourcePlacement = false,
        )

        // Clean empty space exists starting at row 1, so existing row-0 icons aren't unnecessarily disturbed
        assertEquals(0, outcome.placedWidget.page)
        assertEquals(1, outcome.placedWidget.row)
        assertEquals(4, outcome.updatedPlacements.size)
        val blocked = LauncherLayoutEngine.widgetOccupiedCells(outcome.updatedWidgets, grid)
        assertTrue(outcome.updatedPlacements.none { Triple(it.page, it.column, it.row) in blocked })
    }

    @Test
    fun allAppsWidgetsSheetSearchesFiltersAndSelectsWidget() {
        val clockApp = testApp("com.example.clock", "Clock")
        val weatherApp = testApp("com.example.weather", "Weather")
        val groups = listOf(
            WidgetAppGroup(
                appLabel = "Clock",
                packageName = clockApp.packageName,
                appInfo = clockApp,
                options = listOf(
                    WidgetPickerOption(
                        label = "Analog Clock",
                        providerComponentKey = "com.example.clock/.AnalogWidget",
                        spanX = 2,
                        spanY = 2,
                    ),
                ),
            ),
            WidgetAppGroup(
                appLabel = "Weather",
                packageName = weatherApp.packageName,
                appInfo = weatherApp,
                options = listOf(
                    WidgetPickerOption(
                        label = "Weekly Forecast",
                        providerComponentKey = "com.example.weather/.ForecastWidget",
                        spanX = 4,
                        spanY = 2,
                    ),
                ),
            ),
        )
        var pickedGroup: WidgetAppGroup? = null
        var pickedOption: WidgetPickerOption? = null

        composeRule.setContent {
            RepixelUITheme(darkTheme = false, dynamicColor = false) {
                AllAppsWidgetsSheet(
                    targetPage = 1,
                    groups = groups,
                    isLoading = false,
                    getCachedIcon = { null },
                    onSelectWidget = { grp, opt ->
                        pickedGroup = grp
                        pickedOption = opt
                    },
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("all_apps_widgets_sheet").assertIsDisplayed()
        composeRule.onNodeWithText("Analog Clock").assertIsDisplayed()
        composeRule.onNodeWithText("Weekly Forecast").assertIsDisplayed()

        // Filter by widget name
        composeRule.onNodeWithTag("all_widgets_search_input").performTextInput("Forecast")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Weekly Forecast").assertIsDisplayed()
        composeRule.onNodeWithText("Analog Clock").assertDoesNotExist()

        composeRule.onNodeWithTag("all_widgets_option_${weatherApp.packageName}_0").performClick()
        composeRule.waitForIdle()

        assertEquals(weatherApp.packageName, pickedGroup?.packageName)
        assertEquals("Weekly Forecast", pickedOption?.label)
    }

    @Test
    fun repixelLauncherRootOverviewWidgetsActionOpensAllAppsSheetAndAddsWidgetToTargetPage() {
        val weatherApp = testApp("com.example.weather", "Weather")
        val dockApps = (1..4).map { sampleApp(it) }
        val homeItems = listOf(
            ResolvedHomeItem(
                app = dockApps[0],
                placement = HomeItemPlacement(dockApps[0].packageName, dockApps[0].componentKey, page = 0, column = 0, row = 0, id = "h0"),
            ),
        )
        val group = WidgetAppGroup(
            appLabel = "Weather",
            packageName = weatherApp.packageName,
            appInfo = weatherApp,
            options = listOf(
                WidgetPickerOption(
                    label = "Daily Weather",
                    providerComponentKey = "com.example.weather/.DailyWidget",
                    spanX = 2,
                    spanY = 2,
                ),
            ),
        )
        var navState by mutableStateOf(HomeNavigationState.PageOverviewCarousel)
        var addedPackage: String? = null
        var addedTargetPage: Int? = null
        var addedOption: WidgetPickerOption? = null

        composeRule.setContent {
            RepixelUITheme(darkTheme = false, dynamicColor = false) {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = dockApps + weatherApp,
                        filteredApps = dockApps + weatherApp,
                        homeItems = homeItems,
                        dockSlots = dockApps,
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        homeNavigationState = navState,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = {},
                    onCloseDrawer = {},
                    onSearchQueryChanged = {},
                    onOpenSettings = {},
                    onCloseSettings = {},
                    onSelectMode = {},
                    onSelectGridSize = {},
                    onSelectIconSize = {},
                    onToggleShowHomeLabels = {},
                    onOpenDefaultLauncherSettings = { true },
                    onToggleDockPin = { true },
                    onOpenAppInfo = { true },
                    onDismissAppActions = {},
                    onResetDock = {},
                    onHomeNavigationStateChanged = { navState = it },
                    debugFlags = DebugFlags(experimentalWidgetsEnabled = true),
                    allAppsWidgetGroupsOverride = listOf(group),
                    onRequestAddWidget = { _, pkg, _, targetPage, option ->
                        addedPackage = pkg
                        addedTargetPage = targetPage
                        addedOption = option
                    },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("overview_action_widgets").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("all_apps_widgets_sheet").assertIsDisplayed()

        composeRule.onNodeWithTag("all_widgets_option_${weatherApp.packageName}_0").performClick()
        composeRule.waitForIdle()

        assertEquals(weatherApp.packageName, addedPackage)
        assertEquals(0, addedTargetPage)
        assertEquals("Daily Weather", addedOption?.label)
        assertEquals(HomeNavigationState.Home, navState)
    }

    @Test
    fun repixelLauncherRootDirectTouchDragMovesWidgetAndDisplacesAppIcons() {
        val widgetApp = testApp("com.example.clock", "Clock")
        val blockerApp = sampleApp(5)
        val dockApps = (1..4).map { sampleApp(it) }
        val startWidget = CellItem.Widget(
            id = "w_drag",
            appWidgetId = 515,
            providerInfo = null,
            providerComponentKey = "com.example.clock/.ClockWidget",
            sourcePackageName = widgetApp.packageName,
            sourceComponentKey = widgetApp.componentKey,
            sourceApp = widgetApp,
            page = 0,
            row = 0,
            col = 0,
            spanX = 2,
            spanY = 2,
        )
        val startItems = listOf(
            ResolvedHomeItem(
                app = blockerApp,
                placement = HomeItemPlacement(
                    packageName = blockerApp.packageName,
                    componentKey = blockerApp.componentKey,
                    page = 0,
                    column = 2,
                    row = 2,
                    id = "blocker_item",
                ),
            ),
        )
        var currentWidgets by mutableStateOf(listOf(startWidget))
        var currentHomeOnlyItems by mutableStateOf(startItems)
        var committedMove: Triple<Int, Int, Int>? = null

        composeRule.setContent {
            RepixelUITheme(darkTheme = false, dynamicColor = false) {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = dockApps + widgetApp + blockerApp,
                        filteredApps = dockApps + widgetApp + blockerApp,
                        homeOnlyItems = currentHomeOnlyItems,
                        homeOnlyWidgets = currentWidgets,
                        dockSlots = dockApps,
                        launcherMode = LauncherMode.HOME_ONLY,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        autoArrangeHomeOnly = true,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = {},
                    onCloseDrawer = {},
                    onSearchQueryChanged = {},
                    onOpenSettings = {},
                    onCloseSettings = {},
                    onSelectMode = {},
                    onSelectGridSize = {},
                    onSelectIconSize = {},
                    onToggleShowHomeLabels = {},
                    onOpenDefaultLauncherSettings = { true },
                    onToggleDockPin = { true },
                    onOpenAppInfo = { true },
                    onDismissAppActions = {},
                    onResetDock = {},
                    debugFlags = DebugFlags(experimentalWidgetsEnabled = true),
                    onCommitWidgetMove = { widgetId, targetPage, targetCol, targetRow ->
                        committedMove = Triple(targetPage, targetCol, targetRow)
                        val outcome = LauncherLayoutEngine.moveWidgetWithHorizontalCascade(
                            currentPlacements = currentHomeOnlyItems.map { it.placement },
                            currentWidgets = currentWidgets.map { it.toPlacement() },
                            targetWidgetId = widgetId,
                            targetPage = targetPage,
                            targetCol = targetCol,
                            targetRow = targetRow,
                            gridSize = HomeGridSize.GRID_4X6,
                            autoArrange = true,
                        ) ?: return@RepixelLauncherRoot false
                        currentWidgets = currentWidgets.map { w ->
                            if (w.id == widgetId) {
                                w.copy(
                                    page = outcome.placedWidget.page,
                                    col = outcome.placedWidget.column,
                                    row = outcome.placedWidget.row,
                                )
                            } else {
                                w
                            }
                        }
                        val byId = currentHomeOnlyItems.associateBy { it.id }
                        currentHomeOnlyItems = outcome.updatedPlacements.mapNotNull { p ->
                            byId[p.id]?.copy(placement = p)
                        }
                        true
                    },
                )
            }
        }
        composeRule.waitForIdle()

        // Long-press on the fallback widget card and drag downward & rightward directly to (col=2, row=2)
        composeRule.onNodeWithTag("home_widget_fallback_w_drag")
            .assertIsDisplayed()
            .performTouchInput {
                down(center)
            }
        composeRule.mainClock.advanceTimeBy(650L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("widget_resize_frame").assertIsDisplayed()

        composeRule.onNodeWithTag("home_widget_fallback_w_drag")
            .performTouchInput {
                moveBy(Offset(200f, 320f), delayMillis = 120L)
            }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("widget_drag_footprint_preview").assertIsDisplayed()
        composeRule.onNodeWithTag("home_widget_w_drag").assertIsDisplayed()

        composeRule.onNodeWithTag("repixel_root_surface")
            .performTouchInput {
                up()
            }
        composeRule.waitForIdle()

        val move = committedMove
        assertTrue("Widget direct touch drag must commit a moved position, got $move", move != null && (move.second != 0 || move.third != 0))
        val updatedBlocked = LauncherLayoutEngine.cellItemWidgetsOccupiedCells(currentWidgets, HomeGridSize.GRID_4X6)
        assertTrue(
            "All home icons must be displaced cleanly away from moved widget cells",
            currentHomeOnlyItems.none { Triple(it.placement.page, it.placement.column, it.placement.row) in updatedBlocked },
        )
    }

    @Test
    fun decodeWidgetsJsonGeneratesDeterministicIdsAcrossRepeatedReadsWhenMissingId() {
        val rawWithoutId = """
            [
              {
                "appWidgetId": 42,
                "providerComponentKey": "com.example.clock/.ClockWidget",
                "sourcePackageName": "com.example.clock",
                "sourceComponentKey": "com.example.clock/.ClockActivity",
                "page": 0,
                "column": 1,
                "row": 2,
                "spanX": 2,
                "spanY": 2
              }
            ]
        """.trimIndent()
        val firstDecode = LauncherPreferencesRepository.decodeWidgetsJson(rawWithoutId)
        val secondDecode = LauncherPreferencesRepository.decodeWidgetsJson(rawWithoutId)
        assertEquals(1, firstDecode.size)
        assertTrue(firstDecode.first().id.isNotBlank())
        assertEquals(firstDecode.first().id, secondDecode.first().id)
    }

    @Test
    fun moveWidgetWithHorizontalCascadeDoesNotSelfBlockOnDuplicateAppWidgetIdOrFallbackTarget() {
        val grid = HomeGridSize.GRID_4X6
        val primary = WidgetPlacement(
            id = "w_primary",
            appWidgetId = 77,
            providerComponentKey = "com.example.clock/.ClockWidget",
            sourcePackageName = "com.example.clock",
            page = 0,
            column = 0,
            row = 0,
            spanX = 2,
            spanY = 2,
        )
        val duplicateRecord = primary.copy(id = "w_stale_dup")
        val movedAdjacent = LauncherLayoutEngine.moveWidgetWithHorizontalCascade(
            currentPlacements = emptyList(),
            currentWidgets = listOf(primary, duplicateRecord),
            targetWidgetId = "w_primary",
            targetPage = 0,
            targetCol = 1,
            targetRow = 0,
            gridSize = grid,
        )
        assertTrue("Duplicate appWidgetId entry must not block adjacent move", movedAdjacent != null)
        assertEquals(1, movedAdjacent!!.updatedWidgets.size)
        assertEquals(1, movedAdjacent.placedWidget.column)

        val movedViaFallback = LauncherLayoutEngine.moveWidgetWithHorizontalCascade(
            currentPlacements = emptyList(),
            currentWidgets = listOf(primary),
            targetWidgetId = "w_transient_stale_id",
            targetPage = 0,
            targetCol = 2,
            targetRow = 3,
            gridSize = grid,
            fallbackTarget = primary.copy(id = "w_transient_stale_id"),
        )
        assertTrue("Fallback target by appWidgetId must allow valid move", movedViaFallback != null)
        assertEquals(2, movedViaFallback!!.placedWidget.column)
        assertEquals(3, movedViaFallback.placedWidget.row)
    }

    @Test
    fun repixelLauncherRootResizeFrameInteriorDragMovesWidgetValidlyWithoutRedError() {
        val dockApps = listOf(sampleApp(1), sampleApp(2), sampleApp(3), sampleApp(4))
        val widgetApp = sampleApp(10)
        val appInPath = sampleApp(11)
        val startWidget = CellItem.Widget(
            id = "w_frame_drag",
            appWidgetId = 612,
            providerInfo = null,
            providerComponentKey = "com.example.clock/.ClockWidget",
            sourcePackageName = widgetApp.packageName,
            sourceComponentKey = widgetApp.componentKey,
            sourceApp = widgetApp,
            page = 0,
            row = 0,
            col = 0,
            spanX = 2,
            spanY = 2,
        )
        // Simulate a duplicate appWidgetId leftover record that previously made every move red
        val duplicatePhantom = startWidget.copy(id = "w_frame_drag_dup")
        val startItems = listOf(
            ResolvedHomeItem(
                app = appInPath,
                placement = HomeItemPlacement(
                    packageName = appInPath.packageName,
                    componentKey = appInPath.componentKey,
                    page = 0,
                    column = 2,
                    row = 2,
                    id = "app_in_path",
                ),
            ),
        )
        var currentWidgets by mutableStateOf(listOf(startWidget, duplicatePhantom))
        var currentHomeItems by mutableStateOf(startItems)
        var committedMove: Triple<Int, Int, Int>? = null

        composeRule.setContent {
            RepixelUITheme(darkTheme = false, dynamicColor = false) {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = dockApps + widgetApp + appInPath,
                        filteredApps = dockApps + widgetApp + appInPath,
                        homeItems = currentHomeItems,
                        homeWidgets = currentWidgets,
                        dockSlots = dockApps,
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = {},
                    onCloseDrawer = {},
                    onSearchQueryChanged = {},
                    onOpenSettings = {},
                    onCloseSettings = {},
                    onSelectMode = {},
                    onSelectGridSize = {},
                    onSelectIconSize = {},
                    onToggleShowHomeLabels = {},
                    onOpenDefaultLauncherSettings = { true },
                    onToggleDockPin = { true },
                    onOpenAppInfo = { true },
                    onDismissAppActions = {},
                    onResetDock = {},
                    debugFlags = DebugFlags(experimentalWidgetsEnabled = true),
                    onCommitWidgetMove = { widgetId, targetPage, targetCol, targetRow ->
                        committedMove = Triple(targetPage, targetCol, targetRow)
                        val outcome = LauncherLayoutEngine.moveWidgetWithHorizontalCascade(
                            currentPlacements = currentHomeItems.map { it.placement },
                            currentWidgets = currentWidgets.map { it.toPlacement() },
                            targetWidgetId = widgetId,
                            targetPage = targetPage,
                            targetCol = targetCol,
                            targetRow = targetRow,
                            gridSize = HomeGridSize.GRID_4X6,
                            autoArrange = false,
                        ) ?: return@RepixelLauncherRoot false
                        currentWidgets = listOf(
                            startWidget.copy(
                                page = outcome.placedWidget.page,
                                col = outcome.placedWidget.column,
                                row = outcome.placedWidget.row,
                            )
                        )
                        val byId = currentHomeItems.associateBy { it.id }
                        currentHomeItems = outcome.updatedPlacements.mapNotNull { p ->
                            byId[p.id]?.copy(placement = p)
                        }
                        true
                    },
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Long-press widget and lift finger so WidgetResizeFrameOverlay remains active
        composeRule.onNodeWithTag("home_widget_fallback_w_frame_drag")
            .assertIsDisplayed()
            .performTouchInput {
                down(center)
            }
        composeRule.mainClock.advanceTimeBy(650L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_widget_fallback_w_frame_drag")
            .performTouchInput {
                up()
            }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("widget_resize_frame").assertIsDisplayed()

        // 2. Drag the interior of widget_resize_frame onto (col=2, row=2) and check preview is valid (not red)
        composeRule.onNodeWithTag("widget_resize_frame")
            .performTouchInput {
                down(center)
                moveBy(Offset(200f, 320f), delayMillis = 120L)
            }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("widget_drag_footprint_preview")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "valid"))

        // 3. Release on root and verify widget committed at moved anchor & displaced icon cleanly
        composeRule.onNodeWithTag("repixel_root_surface")
            .performTouchInput {
                up()
            }
        composeRule.waitForIdle()

        val move = committedMove
        assertTrue("Resize-frame interior drag must commit moved position, got $move", move != null && (move.second != 0 || move.third != 0))
        val updatedBlocked = LauncherLayoutEngine.cellItemWidgetsOccupiedCells(currentWidgets, HomeGridSize.GRID_4X6)
        assertTrue(
            "App icon in drop path must cascade away from moved widget cells",
            currentHomeItems.none { Triple(it.placement.page, it.placement.column, it.placement.row) in updatedBlocked },
        )
    }

    @Test
    fun repixelLauncherRootLiveHostWidgetDragStaysValidAndCommitsMovedPosition() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val host = RepixelWidgetHost(context)
        host.startListening()
        val providerInfo = android.appwidget.AppWidgetProviderInfo().apply {
            provider = android.content.ComponentName(context.packageName, "com.example.TestClockProvider")
            minWidth = 110
            minHeight = 110
            resizeMode = android.appwidget.AppWidgetProviderInfo.RESIZE_BOTH
        }
        val dockApps = listOf(sampleApp(1), sampleApp(2), sampleApp(3), sampleApp(4))
        val widgetApp = sampleApp(12)
        val appInPath = sampleApp(13)
        val startWidget = CellItem.Widget(
            id = "w_live_drag",
            appWidgetId = 808,
            providerInfo = providerInfo,
            providerComponentKey = providerInfo.provider.flattenToShortString(),
            sourcePackageName = widgetApp.packageName,
            sourceComponentKey = widgetApp.componentKey,
            sourceApp = widgetApp,
            page = 0,
            row = 0,
            col = 0,
            spanX = 2,
            spanY = 2,
        )
        val startItems = listOf(
            ResolvedHomeItem(
                app = appInPath,
                placement = HomeItemPlacement(
                    packageName = appInPath.packageName,
                    componentKey = appInPath.componentKey,
                    page = 0,
                    column = 2,
                    row = 2,
                    id = "live_app_in_path",
                ),
            ),
        )
        var currentWidgets by mutableStateOf(listOf(startWidget))
        var currentHomeItems by mutableStateOf(startItems)
        var committedMove: Triple<Int, Int, Int>? = null

        composeRule.setContent {
            RepixelUITheme(darkTheme = false, dynamicColor = false) {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = dockApps + widgetApp + appInPath,
                        filteredApps = dockApps + widgetApp + appInPath,
                        homeItems = currentHomeItems,
                        homeWidgets = currentWidgets,
                        dockSlots = dockApps,
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = {},
                    onCloseDrawer = {},
                    onSearchQueryChanged = {},
                    onOpenSettings = {},
                    onCloseSettings = {},
                    onSelectMode = {},
                    onSelectGridSize = {},
                    onSelectIconSize = {},
                    onToggleShowHomeLabels = {},
                    onOpenDefaultLauncherSettings = { true },
                    onToggleDockPin = { true },
                    onOpenAppInfo = { true },
                    onDismissAppActions = {},
                    onResetDock = {},
                    debugFlags = DebugFlags(experimentalWidgetsEnabled = true),
                    widgetHost = host,
                    onCommitWidgetMove = { widgetId, targetPage, targetCol, targetRow ->
                        committedMove = Triple(targetPage, targetCol, targetRow)
                        val outcome = LauncherLayoutEngine.moveWidgetWithHorizontalCascade(
                            currentPlacements = currentHomeItems.map { it.placement },
                            currentWidgets = currentWidgets.map { it.toPlacement() },
                            targetWidgetId = widgetId,
                            targetPage = targetPage,
                            targetCol = targetCol,
                            targetRow = targetRow,
                            gridSize = HomeGridSize.GRID_4X6,
                            autoArrange = false,
                            fallbackTarget = currentWidgets.first().toPlacement(),
                        ) ?: return@RepixelLauncherRoot false
                        currentWidgets = listOf(
                            startWidget.copy(
                                page = outcome.placedWidget.page,
                                col = outcome.placedWidget.column,
                                row = outcome.placedWidget.row,
                            )
                        )
                        val byId = currentHomeItems.associateBy { it.id }
                        currentHomeItems = outcome.updatedPlacements.mapNotNull { p ->
                            byId[p.id]?.copy(placement = p)
                        }
                        true
                    },
                )
            }
        }
        composeRule.waitForIdle()

        try {
            // Long-press live widget cell, lift to show resize frame, then drag interior
            composeRule.onNodeWithTag("home_widget_w_live_drag")
                .assertIsDisplayed()
                .performTouchInput {
                    down(center)
                }
            composeRule.mainClock.advanceTimeBy(650L)
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("home_widget_w_live_drag")
                .performTouchInput {
                    up()
                }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("widget_resize_frame").assertIsDisplayed()

            composeRule.onNodeWithTag("widget_resize_frame")
                .performTouchInput {
                    down(center)
                    moveBy(Offset(200f, 320f), delayMillis = 120L)
                }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("widget_drag_footprint_preview")
                .assertIsDisplayed()
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "valid"))

            composeRule.onNodeWithTag("repixel_root_surface")
                .performTouchInput {
                    up()
                }
            composeRule.waitForIdle()

            val move = committedMove
            assertTrue("Live host widget drag must commit moved position, got $move", move != null && (move.second != 0 || move.third != 0))
        } finally {
            host.stopListening()
            host.clearViewCache()
        }
    }

    @Test
    fun repixelLauncherRootWidgetDragKeepsAllHomeIconsVisibleAndFootprintBounded() {
        val dockApps = listOf(sampleApp(1), sampleApp(2), sampleApp(3), sampleApp(4))
        val widgetApp = sampleApp(14)
        val stationaryApp = sampleApp(15)
        val cascadedApp = sampleApp(16)
        val startWidget = CellItem.Widget(
            id = "w_vis_drag",
            appWidgetId = 909,
            providerInfo = null,
            providerComponentKey = "com.example.clock/.ClockWidget",
            sourcePackageName = widgetApp.packageName,
            sourceComponentKey = widgetApp.componentKey,
            sourceApp = widgetApp,
            page = 0,
            row = 0,
            col = 0,
            spanX = 2,
            spanY = 2,
        )
        val startItems = listOf(
            ResolvedHomeItem(
                app = stationaryApp,
                placement = HomeItemPlacement(
                    packageName = stationaryApp.packageName,
                    componentKey = stationaryApp.componentKey,
                    page = 0,
                    column = 0,
                    row = 4,
                    id = "vis_stationary",
                ),
            ),
            ResolvedHomeItem(
                app = cascadedApp,
                placement = HomeItemPlacement(
                    packageName = cascadedApp.packageName,
                    componentKey = cascadedApp.componentKey,
                    page = 0,
                    column = 2,
                    row = 2,
                    id = "vis_cascaded",
                ),
            ),
        )

        composeRule.setContent {
            RepixelUITheme(darkTheme = false, dynamicColor = false) {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = dockApps + widgetApp + stationaryApp + cascadedApp,
                        filteredApps = dockApps + widgetApp + stationaryApp + cascadedApp,
                        homeOnlyItems = startItems,
                        homeOnlyWidgets = listOf(startWidget),
                        dockSlots = dockApps,
                        launcherMode = LauncherMode.HOME_ONLY,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        autoArrangeHomeOnly = false,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = {},
                    onCloseDrawer = {},
                    onSearchQueryChanged = {},
                    onOpenSettings = {},
                    onCloseSettings = {},
                    onSelectMode = {},
                    onSelectGridSize = {},
                    onSelectIconSize = {},
                    onToggleShowHomeLabels = {},
                    onOpenDefaultLauncherSettings = { true },
                    onToggleDockPin = { true },
                    onOpenAppInfo = { true },
                    onDismissAppActions = {},
                    onResetDock = {},
                    debugFlags = DebugFlags(experimentalWidgetsEnabled = true),
                )
            }
        }
        composeRule.waitForIdle()

        // Both Home icons are initially displayed
        composeRule.onNodeWithTag("home_cell_0_0_4", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("home_cell_0_2_2", useUnmergedTree = true).assertIsDisplayed()

        // Long-press widget, lift to open resize frame, then drag its interior onto (2, 2)
        composeRule.onNodeWithTag("home_widget_fallback_w_vis_drag")
            .assertIsDisplayed()
            .performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(650L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_widget_fallback_w_vis_drag")
            .performTouchInput { up() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("widget_resize_frame")
            .assertIsDisplayed()
            .performTouchInput {
                down(center)
                moveBy(Offset(200f, 320f), delayMillis = 120L)
            }
        composeRule.waitForIdle()

        // Footprint preview and live dragged widget are active, and app icons remain visible (never hidden)
        val footprintBounds = composeRule.onNodeWithTag("widget_drag_footprint_preview")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        val liveWidgetBounds = composeRule.onNodeWithTag("home_widget_w_vis_drag")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot

        val rootBounds = composeRule.onNodeWithTag("repixel_root_surface")
            .fetchSemanticsNode()
            .boundsInRoot
        assertTrue(
            "Target footprint must occupy only widget spanX x spanY rather than covering the full screen",
            footprintBounds.width < rootBounds.width * 0.75f &&
                footprintBounds.height < rootBounds.height * 0.55f,
        )
        assertTrue(
            "Live dragged widget must occupy strictly its spanX x spanY bounds",
            liveWidgetBounds.width < rootBounds.width * 0.75f &&
                liveWidgetBounds.height < rootBounds.height * 0.55f,
        )

        // Stationary icon AND the other Home icon must both remain displayed while dragging
        composeRule.onNodeWithTag("home_cell_0_0_4", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("home_cell_0_2_2", useUnmergedTree = true).assertIsDisplayed()

        composeRule.onNodeWithTag("repixel_root_surface")
            .performTouchInput { up() }
        composeRule.waitForIdle()
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun liveHostWidgetDragKeepsHomeIconsVisibleAndHidesHostViewCleanly() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val host = RepixelWidgetHost(context)
        host.startListening()
        val providerInfo = android.appwidget.AppWidgetProviderInfo().apply {
            provider = android.content.ComponentName(context.packageName, "com.example.TestClockProvider")
            minWidth = 110
            minHeight = 110
            resizeMode = android.appwidget.AppWidgetProviderInfo.RESIZE_BOTH
        }
        val dockApps = listOf(sampleApp(1), sampleApp(2), sampleApp(3), sampleApp(4))
        val widgetApp = sampleApp(12)
        val appA = sampleApp(21)
        val appB = sampleApp(22)
        val appC = sampleApp(23)
        val startWidget = CellItem.Widget(
            id = "w_live_drag",
            appWidgetId = 991,
            providerInfo = providerInfo,
            providerComponentKey = providerInfo.provider.flattenToShortString(),
            sourcePackageName = widgetApp.packageName,
            sourceComponentKey = widgetApp.componentKey,
            sourceApp = widgetApp,
            page = 0,
            row = 0,
            col = 0,
            spanX = 2,
            spanY = 2,
        )
        val startItems = listOf(
            ResolvedHomeItem(
                app = appA,
                placement = HomeItemPlacement(appA.packageName, appA.componentKey, 0, 2, 0, "live_a"),
            ),
            ResolvedHomeItem(
                app = appB,
                placement = HomeItemPlacement(appB.packageName, appB.componentKey, 0, 0, 3, "live_b"),
            ),
            ResolvedHomeItem(
                app = appC,
                placement = HomeItemPlacement(appC.packageName, appC.componentKey, 0, 2, 2, "live_c"),
            ),
        )
        var committedMove: Triple<Int, Int, Int>? = null

        composeRule.setContent {
            RepixelUITheme(darkTheme = false, dynamicColor = false) {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = dockApps + widgetApp + appA + appB + appC,
                        filteredApps = dockApps + widgetApp + appA + appB + appC,
                        homeItems = startItems,
                        homeWidgets = listOf(startWidget),
                        dockSlots = dockApps,
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        showHomeAppLabels = true,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = {},
                    onCloseDrawer = {},
                    onSearchQueryChanged = {},
                    onOpenSettings = {},
                    onCloseSettings = {},
                    onSelectMode = {},
                    onSelectGridSize = {},
                    onSelectIconSize = {},
                    onToggleShowHomeLabels = {},
                    onOpenDefaultLauncherSettings = { true },
                    onToggleDockPin = { true },
                    onOpenAppInfo = { true },
                    onDismissAppActions = {},
                    onResetDock = {},
                    onCommitWidgetMove = { _, page, col, row ->
                        committedMove = Triple(page, col, row)
                        true
                    },
                    debugFlags = DebugFlags(experimentalWidgetsEnabled = true),
                    widgetHost = host,
                )
            }
        }
        composeRule.waitForIdle()

        try {
            val gridBounds = composeRule.onNodeWithTag("home_drawer_grid_area").fetchSemanticsNode().boundsInRoot
            composeRule.onNodeWithTag("home_cell_0_2_0", useUnmergedTree = true).assertIsDisplayed()
            composeRule.onNodeWithTag("home_cell_0_0_3", useUnmergedTree = true).assertIsDisplayed()
            composeRule.onNodeWithTag("home_cell_0_2_2", useUnmergedTree = true).assertIsDisplayed()

            val initialWidgetBounds = composeRule.onNodeWithTag("home_widget_w_live_drag")
                .assertIsDisplayed()
                .fetchSemanticsNode()
                .boundsInRoot
            composeRule.onNodeWithTag("home_widget_w_live_drag")
                .performTouchInput { down(center) }
            composeRule.mainClock.advanceTimeBy(650L)
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("widget_resize_frame").assertIsDisplayed()

            composeRule.onNodeWithTag("home_widget_w_live_drag")
                .performTouchInput { moveBy(Offset(220f, 350f), delayMillis = 120L) }
            composeRule.waitForIdle()

            val footprintBounds = composeRule.onNodeWithTag("widget_drag_footprint_preview")
                .assertIsDisplayed()
                .fetchSemanticsNode()
                .boundsInRoot
            val draggedWidgetBounds = composeRule.onNodeWithTag("home_widget_w_live_drag")
                .assertIsDisplayed()
                .fetchSemanticsNode()
                .boundsInRoot
            // Footprint & live dragged widget occupy strictly the widget span area, never the full grid
            assertTrue(footprintBounds.width < gridBounds.width * 0.7f)
            assertTrue(footprintBounds.height < gridBounds.height * 0.6f)
            assertTrue(draggedWidgetBounds.width < gridBounds.width * 0.7f)
            assertTrue(draggedWidgetBounds.height < gridBounds.height * 0.6f)
            assertTrue(
                "Live widget must visibly track the drag gesture",
                draggedWidgetBounds.top > initialWidgetBounds.top + 40f ||
                    draggedWidgetBounds.left > initialWidgetBounds.left + 40f,
            )

            // Every app icon remains visible during active widget drag (appC may displace cleanly)
            composeRule.onNodeWithTag("home_cell_0_2_0", useUnmergedTree = true).assertIsDisplayed()
            composeRule.onNodeWithTag("home_cell_0_0_3", useUnmergedTree = true).assertIsDisplayed()
            composeRule.onAllNodesWithText(appC.label, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .let { nodes ->
                    assertTrue("Displaced Home icon ${appC.label} must remain rendered", nodes.isNotEmpty())
                }
            composeRule.onAllNodesWithText(appC.label, useUnmergedTree = true)[0].assertIsDisplayed()

            composeRule.onNodeWithTag("repixel_root_surface").performTouchInput { up() }
            composeRule.waitForIdle()
            assertNotNull(committedMove)
        } finally {
            host.stopListening()
            host.clearViewCache()
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun homeOnlyAutoSortWidgetDragKeepsAllIconsVisibleDuringMove() {
        val dockApps = listOf(sampleApp(1), sampleApp(2), sampleApp(3), sampleApp(4))
        val widgetApp = sampleApp(99)
        val apps = (10..15).map { sampleApp(it) }
        val startWidget = CellItem.Widget(
            id = "w_ho_drag",
            appWidgetId = 992,
            providerInfo = null,
            providerComponentKey = "com.example/.AutoSortWidget",
            sourcePackageName = widgetApp.packageName,
            sourceComponentKey = widgetApp.componentKey,
            sourceApp = widgetApp,
            page = 0,
            row = 0,
            col = 0,
            spanX = 2,
            spanY = 2,
        )
        val blocked = LauncherLayoutEngine.cellItemWidgetsOccupiedCells(
            listOf(startWidget),
            HomeGridSize.GRID_4X6,
        )
        val startItems = LauncherLayoutEngine.resolveHomeOnlyItems(
            savedPlacements = null,
            allApps = apps,
            gridSize = HomeGridSize.GRID_4X6,
            dockComponentKeys = dockApps.map { it.componentKey }.toSet(),
            blockedCells = blocked,
        )
        var committedAnchor: Triple<Int, Int, Int>? = null

        composeRule.setContent {
            RepixelUITheme(darkTheme = false, dynamicColor = false) {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = dockApps + apps,
                        filteredApps = dockApps + apps,
                        homeOnlyItems = startItems,
                        homeOnlyWidgets = listOf(startWidget),
                        dockSlots = dockApps,
                        launcherMode = LauncherMode.HOME_ONLY,
                        autoArrangeHomeOnly = true,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        showHomeAppLabels = true,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = {},
                    onCloseDrawer = {},
                    onSearchQueryChanged = {},
                    onOpenSettings = {},
                    onCloseSettings = {},
                    onSelectMode = {},
                    onSelectGridSize = {},
                    onSelectIconSize = {},
                    onToggleShowHomeLabels = {},
                    onOpenDefaultLauncherSettings = { true },
                    onToggleDockPin = { true },
                    onOpenAppInfo = { true },
                    onDismissAppActions = {},
                    onResetDock = {},
                    onCommitWidgetMove = { _, page, col, row ->
                        committedAnchor = Triple(page, col, row)
                        true
                    },
                    debugFlags = DebugFlags(experimentalWidgetsEnabled = true),
                )
            }
        }
        composeRule.waitForIdle()

        // Long-press widget to open resize frame, lift, then drag the resize frame body
        composeRule.onNodeWithTag("home_widget_w_ho_drag")
            .assertIsDisplayed()
            .performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(650L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_widget_w_ho_drag").performTouchInput { up() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("widget_resize_frame").assertIsDisplayed()

        composeRule.onNodeWithTag("widget_resize_frame")
            .performTouchInput {
                down(center)
                moveBy(Offset(220f, 360f), delayMillis = 120L)
            }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("widget_drag_footprint_preview").assertIsDisplayed()
        composeRule.onNodeWithTag("home_widget_w_ho_drag").assertIsDisplayed()
        // All 6 home-only apps must remain visible (re-flowed cleanly around dragged footprint)
        for (app in apps) {
            composeRule.onNodeWithText(app.label, useUnmergedTree = true).assertIsDisplayed()
        }

        composeRule.onNodeWithTag("repixel_root_surface").performTouchInput { up() }
        composeRule.waitForIdle()
        assertNotNull(committedAnchor)
    }

    @Test
    fun computePreferredAddWidgetSpanPrioritizesTwoByTwoWhenAllowed() {
        val grid = HomeGridSize.GRID_4X6
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()

        // 1. Small 1x1 widget with RESIZE_BOTH -> promoted to 2x2
        val smallResizable = android.appwidget.AppWidgetProviderInfo().apply {
            provider = android.content.ComponentName("com.example.clock", "com.example.clock.SmallProvider")
            minWidth = 40
            minHeight = 40
            minResizeWidth = 40
            minResizeHeight = 40
            resizeMode = android.appwidget.AppWidgetProviderInfo.RESIZE_BOTH
        }
        assertEquals(
            2 to 2,
            RepixelWidgetHost.computePreferredAddWidgetSpan(smallResizable, grid, density = 1f),
        )

        // 2. Wide 4x2 widget with RESIZE_BOTH shrinkable down to 2x2 -> prioritized to 2x2
        val wideShrinkable = android.appwidget.AppWidgetProviderInfo().apply {
            provider = android.content.ComponentName("com.example.weather", "com.example.weather.WideProvider")
            minWidth = 250
            minHeight = 110
            minResizeWidth = 110
            minResizeHeight = 110
            resizeMode = android.appwidget.AppWidgetProviderInfo.RESIZE_BOTH
        }
        assertEquals(
            2 to 2,
            RepixelWidgetHost.computePreferredAddWidgetSpan(wideShrinkable, grid, density = 1f),
        )

        // 3. Horizontal-only 4x1 bar (fixed height 1) -> cannot be 2x2, stays 4x1
        val searchBar = android.appwidget.AppWidgetProviderInfo().apply {
            provider = android.content.ComponentName("com.example.search", "com.example.search.BarProvider")
            minWidth = 250
            minHeight = 40
            minResizeWidth = 110
            minResizeHeight = 40
            resizeMode = android.appwidget.AppWidgetProviderInfo.RESIZE_HORIZONTAL
        }
        assertEquals(
            4 to 1,
            RepixelWidgetHost.computePreferredAddWidgetSpan(searchBar, grid, density = 1f),
        )

        // 4. Vertical-only 1x3 strip (fixed width 1) -> cannot be 2x2, stays 1x3
        val verticalStrip = android.appwidget.AppWidgetProviderInfo().apply {
            provider = android.content.ComponentName("com.example.strip", "com.example.strip.StripProvider")
            minWidth = 40
            minHeight = 180
            minResizeWidth = 40
            minResizeHeight = 110
            resizeMode = android.appwidget.AppWidgetProviderInfo.RESIZE_VERTICAL
        }
        assertEquals(
            1 to 3,
            RepixelWidgetHost.computePreferredAddWidgetSpan(verticalStrip, grid, density = 1f),
        )

        // 5. Non-resizable 3x1 widget -> cannot be 2x2, stays 3x1
        val fixedWide = android.appwidget.AppWidgetProviderInfo().apply {
            provider = android.content.ComponentName("com.example.fixed", "com.example.fixed.FixedProvider")
            minWidth = 180
            minHeight = 40
            resizeMode = android.appwidget.AppWidgetProviderInfo.RESIZE_NONE
        }
        assertEquals(
            3 to 1,
            RepixelWidgetHost.computePreferredAddWidgetSpan(fixedWide, grid, density = 1f),
        )

        // 6. Resizable widget whose minimum width requires 3 columns -> cannot fit 2x2, stays 4x2
        val minThreeCols = android.appwidget.AppWidgetProviderInfo().apply {
            provider = android.content.ComponentName("com.example.calendar", "com.example.calendar.WideMinProvider")
            minWidth = 250
            minHeight = 110
            minResizeWidth = 200
            minResizeHeight = 110
            resizeMode = android.appwidget.AppWidgetProviderInfo.RESIZE_BOTH
        }
        assertEquals(
            4 to 2,
            RepixelWidgetHost.computePreferredAddWidgetSpan(minThreeCols, grid, density = 1f),
        )

        // 7. Picker loader (shared by icon "Widgets" sheet and Overview "Widgets" sheet) honors 2x2 priority
        val density = context.resources.displayMetrics.density
        val pickerShrinkable = android.appwidget.AppWidgetProviderInfo().apply {
            provider = android.content.ComponentName(context.packageName, "com.example.PickerResizable")
            minWidth = (250f * density).toInt()
            minHeight = (110f * density).toInt()
            minResizeWidth = (110f * density).toInt()
            minResizeHeight = (110f * density).toInt()
            resizeMode = android.appwidget.AppWidgetProviderInfo.RESIZE_BOTH
        }
        val pickerBar = android.appwidget.AppWidgetProviderInfo().apply {
            provider = android.content.ComponentName(context.packageName, "com.example.PickerBar")
            minWidth = (250f * density).toInt()
            minHeight = (40f * density).toInt()
            minResizeWidth = (110f * density).toInt()
            minResizeHeight = (40f * density).toInt()
            resizeMode = android.appwidget.AppWidgetProviderInfo.RESIZE_HORIZONTAL
        }
        val loaded = kotlinx.coroutines.runBlocking {
            loadWidgetPickerOptions(
                context = context,
                providers = listOf(pickerShrinkable, pickerBar),
                gridSize = grid,
            )
        }
        assertEquals(2, loaded.size)
        assertEquals(2 to 2, loaded[0].spanX to loaded[0].spanY)
        assertEquals(4 to 1, loaded[1].spanX to loaded[1].spanY)
    }
}
