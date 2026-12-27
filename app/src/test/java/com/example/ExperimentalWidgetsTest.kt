package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.LauncherLayoutEngine
import com.example.data.LauncherPreferencesRepository
import com.example.model.AppIconSizeOption
import com.example.model.AppInfo
import com.example.model.CellItem
import com.example.model.DebugFlags
import com.example.model.HomeContextMenuState
import com.example.model.HomeGridSize
import com.example.model.HomeItemPlacement
import com.example.model.LauncherMode
import com.example.model.ResolvedHomeItem
import com.example.model.SearchSpherePosition
import com.example.model.ThemeMode
import com.example.model.WidgetContextMenuState
import com.example.model.WidgetPlacement
import com.example.ui.components.BecomeWidgetPickerSheet
import com.example.ui.components.HomeGridDragPhysics
import com.example.ui.components.HomeIconContextMenu
import com.example.ui.components.HomePageSnapshotCache
import com.example.ui.components.PageOverviewCarousel
import com.example.ui.components.WidgetContextMenu
import com.example.ui.components.WidgetPickerOption
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.RepixelUITheme
import com.example.widgets.RepixelWidgetHost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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

    @Test
    fun debugFlagsDefaultDisablesExperimentalWidgetsAndSettingsToggleWorks() {
        assertFalse(DebugFlags.DEFAULT_EXPERIMENTAL_WIDGETS_ENABLED)
        assertFalse(DebugFlags().experimentalWidgetsEnabled)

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
        composeRule.onNodeWithTag("context_menu_become_widget").assertDoesNotExist()
    }

    @Test
    fun homeIconContextMenuShowsBecomeWidgetAndPickerSelectsOption() {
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
        var becomeTriggered = false
        var pickedOption: WidgetPickerOption? = null

        composeRule.setContent {
            var showPicker by remember { mutableStateOf(false) }
            RepixelUITheme(darkTheme = false, dynamicColor = false) {
                if (!showPicker) {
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
                        experimentalWidgetsEnabled = true,
                        hasAppWidgetsOverride = true,
                        onBecomeWidget = { _, _ ->
                            becomeTriggered = true
                            showPicker = true
                        },
                    )
                } else {
                    BecomeWidgetPickerSheet(
                        app = app,
                        options = listOf(option),
                        getCachedIcon = { null },
                        onSelectOption = { pickedOption = it },
                        onDismiss = { showPicker = false },
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("context_menu_become_widget")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        assertTrue(becomeTriggered)
        composeRule.onNodeWithTag("become_widget_picker_sheet").assertIsDisplayed()
        composeRule.onNodeWithText("Quick Clock").assertIsDisplayed()
        composeRule.onNodeWithText("2×2").assertIsDisplayed()
        composeRule.onNodeWithTag("widget_picker_option_0").performClick()
        composeRule.waitForIdle()

        assertEquals(option, pickedOption)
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

        // 2x2 placed at col=3 on 4-col grid shifts left to col=2 (gridCols - spanX)
        assertEquals(2, outcome.placedWidget.column)
        assertEquals(0, outcome.placedWidget.row)
        assertEquals(0, outcome.placedWidget.page)
        assertTrue(outcome.updatedPlacements.none { it.id == "src" })
        // All 4 non-source apps are preserved without overlap
        assertEquals(4, outcome.updatedPlacements.size)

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

            assertEquals(placements.size - 1, outcome.updatedPlacements.size)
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
}
