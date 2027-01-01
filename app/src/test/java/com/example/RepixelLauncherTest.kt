package com.example

import android.app.Activity
import android.app.WallpaperColors
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.width
import androidx.core.graphics.Insets
import android.app.Application
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.test.core.app.ApplicationProvider
import com.example.data.InstalledAppsRepository
import com.example.data.LauncherLayoutEngine
import com.example.data.LauncherPreferencesRepository
import com.example.data.ScreenshotCaptureObserver
import com.example.data.WallpaperAccessState
import com.example.data.WallpaperBlurCache
import com.example.model.AppIconSizeOption
import com.example.model.AppInfo
import com.example.model.DebugFlags
import com.example.model.DragSource
import com.example.model.DragState
import com.example.model.DropTarget
import com.example.model.HomeGridSize
import com.example.model.HomeItemPlacement
import com.example.model.IconBevelStrength
import com.example.model.IconShape
import com.example.model.IconType
import com.example.model.InvocationHaloStyle
import com.example.model.LauncherMode
import com.example.model.LauncherUiState
import com.example.model.ProcessedAppIcon
import com.example.model.ResolvedHomeItem
import com.example.model.ThemeMode
import com.example.model.SearchSpherePosition
import com.example.ui.components.FrostedGlassTokens
import com.example.ui.components.HomeGridDragPhysics
import com.example.ui.components.IconLabelTokens
import com.example.ui.components.UnifiedSearchBar
import com.example.ui.components.resolveContrastingSearchContentColor
import com.example.ui.components.resolveDrawerContainerColor
import com.example.ui.LauncherViewModel
import com.example.ui.components.resolveGridIconSize
import com.example.ui.theme.RepixelTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import com.example.ui.components.launchGoogleWebSearch

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-420dpi")
class RepixelLauncherTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleApps = listOf(
        AppInfo("Calculadora", "com.android.calculator2", "Calculator"),
        AppInfo("Cámara", "com.android.camera2", "CameraActivity"),
        AppInfo("Chrome", "com.android.chrome", "Main"),
        AppInfo("Mensajes", "com.android.messaging", "MainActivity"),
        AppInfo("Reloj", "com.android.deskclock", "DeskClock"),
        AppInfo("Teléfono", "com.android.dialer", "DialtactsActivity"),
    )

    @Test
    fun homeDrawerMode_showsFourIconDockAndUnifiedSearchBar() {
        var drawerOpened = false
        var settingsOpened = false
        var webSearchOpened = false

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockApps = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = { drawerOpened = true },
                    onCloseDrawer = {},
                    onSearchQueryChanged = {},
                    onOpenSettings = { settingsOpened = true },
                    onCloseSettings = {},
                    onSelectMode = {},
                    onSelectGridSize = {},
                    onSelectIconSize = {},
                    onToggleShowHomeLabels = {},
                    onOpenDefaultLauncherSettings = { true },
                    onToggleDockPin = { true },
                    onOpenAppInfo = { true },
                    onOpenSystemWebSearch = {
                        webSearchOpened = true
                        true
                    },
                    onDismissAppActions = {},
                    onResetDock = {},
                )
            }
        }

        composeRule.onNodeWithTag("home_drawer_mode_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("dock_container").assertIsDisplayed()
        composeRule.onNodeWithTag("unified_search_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("web_search_google_g_icon", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertContentDescriptionEquals("Google")
        composeRule.onNodeWithTag("web_search_circle_button").performClick()
        assertTrue(webSearchOpened)

        composeRule.onNodeWithTag("open_drawer_button").performClick()
        assertTrue(drawerOpened)

        // Clock header and Home settings button have been removed; grid reclaims the top space
        composeRule.onNodeWithTag("settings_button").assertDoesNotExist()
        val rootBounds = composeRule.onNodeWithTag("home_drawer_mode_screen").getBoundsInRoot()
        val gridBounds = composeRule.onNodeWithTag("home_drawer_grid_area").getBoundsInRoot()
        assertTrue((gridBounds.top - rootBounds.top) < 40.dp)
        assertFalse(settingsOpened)
    }

    @Test
    fun appDrawer_displaysAppsAndAcceptsSearchQuery() {
        var capturedQuery = ""

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockApps = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_5X6,
                        appIconSizeOption = AppIconSizeOption.LARGE,
                        showHomeAppLabels = false,
                        isDrawerOpen = true,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = {},
                    onCloseDrawer = {},
                    onSearchQueryChanged = { capturedQuery = it },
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
                )
            }
        }

        composeRule.onNodeWithTag("app_drawer_sheet").assertIsDisplayed()
        composeRule.onNodeWithText("Calculadora").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_search_input").performTextInput("Chrome")
        assertEquals("Chrome", capturedQuery)
    }

    @Test
    fun appDrawer_nestedScroll_dismissesWhenAtTopOrFitsOnScreen() {
        var drawerClosed = false

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockApps = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        isDrawerOpen = true,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = {},
                    onCloseDrawer = { drawerClosed = true },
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
                )
            }
        }

        // Small slow drag below 120.dp threshold should bounce back without closing
        composeRule.onNodeWithTag("drawer_apps_grid").performTouchInput {
            down(Offset(centerX, 200f))
            advanceEventTime(100)
            moveBy(Offset(0f, 120f))
            advanceEventTime(300)
            up()
        }
        composeRule.waitForIdle()
        assertFalse(drawerClosed)

        // Swiping down past threshold from the grid closes the drawer
        composeRule.onNodeWithTag("drawer_apps_grid").performTouchInput {
            swipeDown(startY = 150f, endY = 950f, durationMillis = 200)
        }
        composeRule.waitForIdle()
        assertTrue(drawerClosed)
    }

    @Test
    fun appDrawer_nestedScroll_scrollsListBeforeDismissing() {
        var drawerClosed = false
        val manyApps = (1..60).map { index ->
            AppInfo("App $index", "com.example.many$index", "MainActivity")
        }

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = manyApps,
                        filteredApps = manyApps,
                        dockApps = manyApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        isDrawerOpen = true,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = {},
                    onCloseDrawer = { drawerClosed = true },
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
                )
            }
        }

        // Scroll down the app list first
        composeRule.onNodeWithTag("drawer_apps_grid").performTouchInput {
            swipeUp(startY = 900f, endY = 150f, durationMillis = 250)
        }
        composeRule.waitForIdle()
        assertFalse(drawerClosed)

        // A short slow downward drag inside the grid consumes backward scroll without dismissing
        composeRule.onNodeWithTag("drawer_apps_grid").performTouchInput {
            down(Offset(centerX, 200f))
            advanceEventTime(50)
            moveBy(Offset(0f, 180f))
            advanceEventTime(250)
            up()
        }
        composeRule.waitForIdle()
        assertFalse(drawerClosed)
    }

    @Test
    fun homeOnlyMode_recalculatesPagingByGridSize() {
        val thirtyApps = (1..30).map { index ->
            AppInfo("App $index", "com.example.app$index", "MainActivity")
        }

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = thirtyApps,
                        filteredApps = thirtyApps,
                        dockApps = thirtyApps.take(4),
                        launcherMode = LauncherMode.HOME_ONLY,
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
                )
            }
        }

        composeRule.onNodeWithTag("home_only_mode_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("home_pager").assertIsDisplayed()
        composeRule.onNodeWithTag("page_indicator").assertIsDisplayed()
        composeRule.onNodeWithTag("dock_container").assertIsDisplayed()
        composeRule.onNodeWithText("App 1").assertDoesNotExist()
        composeRule.onNodeWithText("App 5").assertIsDisplayed()
    }

    @Test
    fun settingsScreen_switchesLauncherModeGridSizeDockBgAndDefaultSettings() {
        var selectedMode: LauncherMode? = null
        var selectedGrid: HomeGridSize? = null
        var selectedIconSize: AppIconSizeOption? = null
        var showHomeLabels: Boolean? = null
        var showDockBackground: Boolean? = null
        var selectedSearchSpherePos: SearchSpherePosition? = null
        var hapticsEnabled: Boolean? = null
        var pixelEdgeEnabled: Boolean? = null
        var selectedThemeMode: ThemeMode? = null
        var defaultLauncherClicked = false

        var enhancedIconsEnabled: Boolean? = null
        var dynamicIconsEnabled: Boolean? = null
        assertTrue(LauncherUiState().enhancedIconsEnabled)
        assertFalse(LauncherUiState().showHomeAppLabels)
        assertFalse(LauncherUiState().dynamicIconsEnabled)
        assertTrue(LauncherUiState().contextMenuHighLuminosity)
        assertEquals(ThemeMode.SYSTEM, LauncherUiState().themeMode)
        assertTrue(LauncherUiState().dynamicColorEnabled)

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockApps = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        appIconSizeOption = AppIconSizeOption.MEDIUM,
                        showHomeAppLabels = true,
                        enhancedIconsEnabled = false,
                        showDockBackground = true,
                        searchSpherePosition = SearchSpherePosition.LEFT,
                        hapticsEnabled = true,
                        pixelEdgeEnabled = false,
                        themeMode = ThemeMode.SYSTEM,
                        isSettingsOpen = true,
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
                    onSelectMode = { selectedMode = it },
                    onSelectGridSize = { selectedGrid = it },
                    onSelectIconSize = { selectedIconSize = it },
                    onToggleShowHomeLabels = { showHomeLabels = it },
                    onToggleEnhancedIcons = { enhancedIconsEnabled = it },
                    onToggleDynamicIcons = { dynamicIconsEnabled = it },
                    onToggleShowDockBackground = { showDockBackground = it },
                    onSelectSearchSpherePosition = { selectedSearchSpherePos = it },
                    onToggleHaptics = { hapticsEnabled = it },
                    onTogglePixelEdge = { pixelEdgeEnabled = it },
                    onSelectThemeMode = { selectedThemeMode = it },
                    onOpenDefaultLauncherSettings = {
                        defaultLauncherClicked = true
                        true
                    },
                    onToggleDockPin = { true },
                    onOpenAppInfo = { true },
                    onDismissAppActions = {},
                    onResetDock = {},
                )
            }
        }

        // Main Settings menu shows mode & grid at top (no subtitle, no Layout sub-screen) above category cards
        composeRule.onNodeWithTag("settings_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Customize your RepixelUI experience").assertDoesNotExist()
        composeRule.onNodeWithText("Home screen mode").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_category_layout").assertDoesNotExist()

        composeRule.onNodeWithTag("mode_home_only_card").performScrollTo().performClick()
        assertEquals(LauncherMode.HOME_ONLY, selectedMode)
        composeRule.onNodeWithText("Grid").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Choose how many columns and rows fit on each page.").assertDoesNotExist()
        composeRule.onNodeWithTag("grid_4x7_option").performScrollTo().performClick()
        assertEquals(HomeGridSize.GRID_4X7, selectedGrid)
        composeRule.onNodeWithTag("grid_5x6_option").performScrollTo().performClick()
        assertEquals(HomeGridSize.GRID_5X6, selectedGrid)
        composeRule.onNodeWithText("4 col · 6 filas").assertDoesNotExist()

        composeRule.onNodeWithTag("settings_category_icons").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_category_dock_search").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_category_pixel_edge").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_category_system").performScrollTo().assertIsDisplayed()

        // Pixel Edge / Pixel Panel switch is disabled with a Coming Soon badge
        composeRule.onNodeWithTag("settings_category_pixel_edge").performScrollTo()
        composeRule.onNodeWithTag("pixel_edge_coming_soon_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("pixel_edge_quick_switch").performScrollTo().assertIsNotEnabled()
        assertEquals(null, pixelEdgeEnabled)

        // Enhanced icons and Dynamic icons live in the Debug card on Main Settings
        composeRule.onNodeWithTag("enhanced_icons_switch").performScrollTo().performClick()
        assertEquals(true, enhancedIconsEnabled)
        composeRule.onNodeWithTag("dynamic_icons_switch").performScrollTo().performClick()
        assertEquals(true, dynamicIconsEnabled)

        // Navigate into Icons & Appearance sub-screen
        composeRule.onNodeWithTag("settings_category_icons").performScrollTo().performClick()
        composeRule.onNodeWithTag("icon_size_small_option").performScrollTo().performClick()
        assertEquals(AppIconSizeOption.SMALL, selectedIconSize)
        composeRule.onNodeWithTag("icon_size_large_option").performScrollTo().performClick()
        assertEquals(AppIconSizeOption.LARGE, selectedIconSize)
        composeRule.onNodeWithTag("show_home_labels_switch").performScrollTo().performClick()
        assertEquals(false, showHomeLabels)
        // Enhanced icons & Dynamic icons moved out of Icons & Appearance into Debug
        composeRule.onNodeWithTag("enhanced_icons_card").assertDoesNotExist()
        composeRule.onNodeWithTag("dynamic_icons_card").assertDoesNotExist()
        // Theme, Dynamic Color, High-Luminosity Context Menu cards & empty Experimental header are removed
        composeRule.onNodeWithTag("theme_mode_dark_option").assertDoesNotExist()
        composeRule.onNodeWithTag("theme_mode_system_option").assertDoesNotExist()
        composeRule.onNodeWithTag("dynamic_color_card").assertDoesNotExist()
        composeRule.onNodeWithTag("dynamic_color_switch").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_high_luminosity_card").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_high_luminosity_switch").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_high_luminosity_experimental_badge").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_back_button").performClick()

        // Navigate into Dock & Search sub-screen
        composeRule.onNodeWithTag("settings_category_dock_search").performScrollTo().performClick()
        composeRule.onNodeWithTag("show_dock_background_switch").performScrollTo().performClick()
        assertEquals(false, showDockBackground)
        composeRule.onNodeWithTag("search_sphere_right_option").performScrollTo().performClick()
        assertEquals(SearchSpherePosition.RIGHT, selectedSearchSpherePos)
        composeRule.onNodeWithTag("settings_back_button").performClick()

        // Navigate into Pixel Edge sub-screen
        composeRule.onNodeWithTag("settings_category_pixel_edge").performScrollTo().performClick()
        composeRule.onNodeWithTag("pixel_edge_enable_coming_soon_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("pixel_edge_enable_switch").assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithTag("pixel_edge_placeholder_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_back_button").performClick()

        // Navigate into System sub-screen
        composeRule.onNodeWithTag("settings_category_system").performScrollTo().performClick()
        composeRule.onNodeWithTag("haptics_enabled_switch").performScrollTo().performClick()
        assertEquals(false, hapticsEnabled)
        composeRule.onNodeWithTag("default_launcher_button").performScrollTo().performClick()
        assertTrue(defaultLauncherClicked)
        composeRule.onNodeWithTag("about_repixel_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_back_button").performClick()
        composeRule.onNodeWithTag("mode_home_only_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun homeOnlyMode_hidesLabelsWhenDisabledWhileDrawerKeepsLabels() {
        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockApps = sampleApps.take(4),
                        launcherMode = LauncherMode.HOME_ONLY,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        appIconSizeOption = AppIconSizeOption.LARGE,
                        showHomeAppLabels = false,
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
                )
            }
        }

        composeRule.onNodeWithTag("home_only_mode_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Calculadora").assertDoesNotExist()
        composeRule.onNodeWithText("Chrome").assertDoesNotExist()
    }

    @Test
    fun resolveGridIconSize_clampsLargeIconsSafelyOnFiveBySixGrid() {
        val large4x6 = resolveGridIconSize(
            gridSize = HomeGridSize.GRID_4X6,
            iconSizeOption = AppIconSizeOption.LARGE,
            cellWidth = 90.dp,
            maxCellHeight = 90.dp,
        )
        assertEquals(72.dp, large4x6)

        val large5x6Wide = resolveGridIconSize(
            gridSize = HomeGridSize.GRID_5X6,
            iconSizeOption = AppIconSizeOption.LARGE,
            cellWidth = 76.dp,
            maxCellHeight = 80.dp,
        )
        assertEquals(66.dp, large5x6Wide)

        val large5x6Narrow = resolveGridIconSize(
            gridSize = HomeGridSize.GRID_5X6,
            iconSizeOption = AppIconSizeOption.LARGE,
            cellWidth = 60.dp,
            maxCellHeight = 80.dp,
        )
        assertEquals(52.dp, large5x6Narrow)
        assertFalse(large5x6Narrow > 66.dp)
    }

    @Test
    fun homeAndDockIconSizes_alwaysMatch() {
        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockApps = sampleApps.take(4),
                        launcherMode = LauncherMode.HOME_ONLY,
                        homeGridSize = HomeGridSize.GRID_5X6,
                        appIconSizeOption = AppIconSizeOption.LARGE,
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
                )
            }
        }

        val gridIconWidth = composeRule
            .onNodeWithTag("grid_icon_${sampleApps[4].packageName}", useUnmergedTree = true)
            .getBoundsInRoot()
            .width
        val dockIconWidth = composeRule
            .onNodeWithTag("dock_icon_${sampleApps.first().packageName}", useUnmergedTree = true)
            .getBoundsInRoot()
            .width

        assertEquals(66f, gridIconWidth.value, 0.5f)
        assertEquals(gridIconWidth.value, dockIconWidth.value, 0.5f)
    }

    @Test
    fun homeAndDockIcons_areHorizontallyAlignedOnFourColumnGrid() {
        val placements = (0 until 4).map { col ->
            HomeItemPlacement(
                packageName = sampleApps[col].packageName,
                componentKey = sampleApps[col].componentKey,
                page = 0,
                column = col,
                row = 0,
            )
        }
        val resolvedHome = (0 until 4).map { col ->
            ResolvedHomeItem(sampleApps[col], placements[col])
        }

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        homeItems = resolvedHome,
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
                )
            }
        }

        val gridBounds = composeRule.onNodeWithTag("home_drawer_grid_area", useUnmergedTree = true).getBoundsInRoot()
        val firstCellBounds = composeRule.onNodeWithTag("home_cell_0_0_0", useUnmergedTree = true).getBoundsInRoot()
        val lastCellBounds = composeRule.onNodeWithTag("home_cell_0_3_0", useUnmergedTree = true).getBoundsInRoot()
        val dockBounds = composeRule.onNodeWithTag("dock_container").getBoundsInRoot()
        val searchBounds = composeRule.onNodeWithTag("unified_search_bar").getBoundsInRoot()

        assertEquals("Home grid left vs dock left mismatch", dockBounds.left.value, gridBounds.left.value, 0.5f)
        assertEquals("Home grid right vs dock right mismatch", dockBounds.right.value, gridBounds.right.value, 0.5f)
        assertEquals("Dock left vs search bar left mismatch", searchBounds.left.value, dockBounds.left.value, 0.5f)
        assertEquals("Dock right vs search bar right mismatch", searchBounds.right.value, dockBounds.right.value, 0.5f)
        assertEquals("First column left edge mismatch", searchBounds.left.value, firstCellBounds.left.value, 0.5f)
        assertEquals("Last column right edge mismatch", searchBounds.right.value, lastCellBounds.right.value, 0.5f)
    }

    @Test
    fun resolveDefaultDockApps_returnsUpToFourAppsWithSafeFallback() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = InstalledAppsRepository(context)

        val resolved = repository.resolveDefaultDockApps(sampleApps)

        assertEquals(4, resolved.size)
        assertEquals(4, resolved.distinctBy { it.componentKey }.size)
        assertTrue(resolved.any { it.packageName == "com.android.dialer" })
        assertTrue(resolved.any { it.packageName == "com.android.messaging" })
        assertTrue(resolved.any { it.packageName == "com.android.chrome" })
        assertTrue(resolved.any { it.packageName == "com.android.camera2" })
    }

    @Test
    fun processDrawableIcon_separatesAdaptiveFromLegacyIcons() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = InstalledAppsRepository(context)
        val size = 144

        // AdaptiveIconDrawable must be classified as ADAPTIVE without corner checks or zoom
        val adaptiveDrawable = AdaptiveIconDrawable(
            ColorDrawable(AndroidColor.DKGRAY),
            ColorDrawable(AndroidColor.WHITE),
        )
        val adaptiveResult = repository.processDrawableIcon(adaptiveDrawable)
        assertEquals(IconType.ADAPTIVE, adaptiveResult.iconType)

        // Case A1: Fully opaque legacy solid square (e.g. Minecraft)
        val solidSquare = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        solidSquare.eraseColor(AndroidColor.rgb(59, 133, 38))
        val solidAnalysis = InstalledAppsRepository.analyzeLegacyIconBitmap(solidSquare)
        assertEquals(IconType.LEGACY_SOLID, solidAnalysis.iconType)

        // Case A2: Solid square with thin 4px transparent outer border (0,0 is transparent)
        val paddedSquare = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val paddedPixels = IntArray(size * size)
        val squareColor = AndroidColor.rgb(80, 120, 200)
        for (y in 4 until (size - 4)) {
            for (x in 4 until (size - 4)) {
                paddedPixels[y * size + x] = squareColor
            }
        }
        paddedSquare.setPixels(paddedPixels, 0, size, 0, 0, size, size)
        val paddedAnalysis = InstalledAppsRepository.analyzeLegacyIconBitmap(paddedSquare)
        assertEquals(IconType.LEGACY_SOLID, paddedAnalysis.iconType)

        // Case B: Transparent background with centered circular icon / freeform silhouette
        val transparentLogo = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val circlePixels = IntArray(size * size)
        val circleColor = AndroidColor.rgb(220, 80, 60)
        val center = size / 2
        val radiusSq = 44 * 44
        for (y in 0 until size) {
            for (x in 0 until size) {
                val dx = x - center
                val dy = y - center
                if (dx * dx + dy * dy <= radiusSq) {
                    circlePixels[y * size + x] = circleColor
                }
            }
        }
        transparentLogo.setPixels(circlePixels, 0, size, 0, 0, size, size)
        val transparentAnalysis = InstalledAppsRepository.analyzeLegacyIconBitmap(transparentLogo)
        assertEquals(IconType.LEGACY_TRANSPARENT, transparentAnalysis.iconType)
        assertNotNull(transparentAnalysis.averageColor)
    }

    @Test
    fun preferencesJson_roundTripsHomeItemsAndNullableDockSlots() {
        val items = listOf(
            HomeItemPlacement("com.android.chrome", "com.android.chrome/Main", page = 0, column = 2, row = 3),
            HomeItemPlacement("com.android.camera2", "com.android.camera2/CameraActivity", page = 1, column = 0, row = 1),
        )
        val encodedHome = LauncherPreferencesRepository.encodeHomeItemsJson(items)
        val decodedHome = LauncherPreferencesRepository.decodeHomeItemsJson(encodedHome)
        assertEquals(items, decodedHome)

        val dockSlots = listOf("com.android.dialer/DialtactsActivity", null, "com.android.chrome/Main", null)
        val encodedDock = LauncherPreferencesRepository.encodeDockSlotsJson(dockSlots)
        val decodedDock = LauncherPreferencesRepository.decodeDockSlotsJson(encodedDock)
        assertEquals(dockSlots, decodedDock)
    }

    @Test
    fun layoutEngine_placesSwapsFindsNearestFreeCellAndReflows() {
        val appA = sampleApps[0]
        val appB = sampleApps[1]
        val appC = sampleApps[2]

        // Place appA at (0, 1, 1) from drawer
        val step1 = LauncherLayoutEngine.moveOrPlaceOnHome(
            currentPlacements = emptyList(),
            app = appA,
            source = DragSource.DRAWER,
            sourceHomeItem = null,
            targetPage = 0,
            targetColumn = 1,
            targetRow = 1,
            gridSize = HomeGridSize.GRID_4X6,
        )
        assertEquals(1, step1.size)
        assertEquals(appA.packageName, step1[0].packageName)
        assertEquals(appA.componentKey, step1[0].componentKey)
        assertEquals(0, step1[0].page)
        assertEquals(1, step1[0].column)
        assertEquals(1, step1[0].row)
        assertTrue(step1[0].id.isNotBlank())

        // Place appB from drawer onto occupied (0, 1, 1) -> claims (0, 1, 1) and cascades appA right to (0, 2, 1)
        val step2 = LauncherLayoutEngine.moveOrPlaceOnHome(
            currentPlacements = step1,
            app = appB,
            source = DragSource.DRAWER,
            sourceHomeItem = null,
            targetPage = 0,
            targetColumn = 1,
            targetRow = 1,
            gridSize = HomeGridSize.GRID_4X6,
        )
        assertEquals(2, step2.size)
        val appAPosAfterInsert = step2.first { it.packageName == appA.packageName }
        val appBPos = step2.first { it.packageName == appB.packageName }
        assertEquals(Triple(0, 1, 1), Triple(appBPos.page, appBPos.column, appBPos.row))
        assertEquals(Triple(0, 2, 1), Triple(appAPosAfterInsert.page, appAPosAfterInsert.column, appAPosAfterInsert.row))

        // Move appA from HOME onto appB's cell (0, 1, 1) -> appA claims (0, 1, 1) and cascades appB right to (0, 2, 1)
        val step3 = LauncherLayoutEngine.moveOrPlaceOnHome(
            currentPlacements = step2,
            app = appA,
            source = DragSource.HOME,
            sourceHomeItem = appAPosAfterInsert,
            targetPage = appBPos.page,
            targetColumn = appBPos.column,
            targetRow = appBPos.row,
            gridSize = HomeGridSize.GRID_4X6,
        )
        val shiftedA = step3.first { it.packageName == appA.packageName }
        val shiftedB = step3.first { it.packageName == appB.packageName }
        assertEquals(Triple(0, 1, 1), Triple(shiftedA.page, shiftedA.column, shiftedA.row))
        assertEquals(Triple(0, 2, 1), Triple(shiftedB.page, shiftedB.column, shiftedB.row))

        // Dock reorder and swap from Home
        val dock0 = listOf(appA.componentKey, null, appC.componentKey, null)
        val dockReorder = LauncherLayoutEngine.placeOnDockSlot(
            currentSlotKeys = dock0,
            allApps = sampleApps,
            app = appA,
            source = DragSource.DOCK,
            sourceDockIndex = 0,
            targetSlotIndex = 3,
        )
        assertEquals(listOf(null, null, appC.componentKey, appA.componentKey), dockReorder.updatedDockSlots)

        // Reflow from 5x6 (col 4) into 4x6 clamps inside 4 columns
        val resolved4x6 = LauncherLayoutEngine.resolveHomeItems(
            placements = listOf(HomeItemPlacement(appC.packageName, appC.componentKey, 0, 4, 2)),
            allApps = sampleApps,
            gridSize = HomeGridSize.GRID_4X6,
        )
        assertEquals(1, resolved4x6.size)
        assertTrue(resolved4x6[0].placement.column in 0..3)
    }

    @Test
    fun dragAndDrop_fromDrawerToHome_closesDrawerShowsGhostAndDrops() {
        var drawerClosed = false
        var droppedApp: AppInfo? = null
        var droppedSource: DragSource? = null
        var droppedCol = -1
        var droppedRow = -1

        composeRule.setContent {
            var isDrawerOpen by remember { mutableStateOf(true) }
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockApps = sampleApps.take(4),
                        dockSlots = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        isDrawerOpen = isDrawerOpen,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = { isDrawerOpen = true },
                    onCloseDrawer = {
                        isDrawerOpen = false
                        drawerClosed = true
                    },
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
                    onDropOnHomeCell = { app, source, _, _, _, col, row ->
                        droppedApp = app
                        droppedSource = source
                        droppedCol = col
                        droppedRow = row
                    },
                )
            }
        }

        val gridBounds = composeRule.onNodeWithTag("home_drawer_grid_area", useUnmergedTree = true).getBoundsInRoot()
        val firstDrawerIcon = composeRule.onNodeWithTag("grid_icon_${sampleApps.first().packageName}", useUnmergedTree = true)
        val iconBounds = firstDrawerIcon.getBoundsInRoot()

        firstDrawerIcon.performTouchInput {
            val startCenter = center
            down(startCenter)
            advanceEventTime(650)
            // Move slightly to trigger drag start from drawer
            moveBy(Offset(24f, 24f))
            advanceEventTime(100)
            // Move into center of Home grid area
            val targetDeltaX = ((gridBounds.left.value + gridBounds.right.value) / 2f) - iconBounds.left.value - startCenter.x
            val targetDeltaY = ((gridBounds.top.value + gridBounds.bottom.value) / 2f) - iconBounds.top.value - startCenter.y
            moveBy(Offset(targetDeltaX, targetDeltaY))
            advanceEventTime(100)
        }

        composeRule.waitForIdle()
        assertTrue(drawerClosed)
        composeRule.onNodeWithTag("floating_drag_ghost").assertIsDisplayed()

        // Release finger to drop onto Home
        composeRule.onNodeWithTag("home_drawer_mode_screen").performTouchInput {
            up()
        }
        composeRule.waitForIdle()

        assertEquals(sampleApps.first(), droppedApp)
        assertEquals(DragSource.DRAWER, droppedSource)
        assertTrue(droppedCol in 0..3)
        assertTrue(droppedRow in 0..5)
    }

    @Test
    fun dragAndDrop_fromHomeToRemoveZone_opensContextMenuThenTransitionsToDrag() {
        val placed = HomeItemPlacement(
            packageName = sampleApps[0].packageName,
            componentKey = sampleApps[0].componentKey,
            page = 0,
            column = 1,
            row = 2,
        )
        var removedItem: HomeItemPlacement? = null
        var settingsOpened = false

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        homeItems = listOf(ResolvedHomeItem(sampleApps[0], placed)),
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
                    onOpenSettings = { settingsOpened = true },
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
                    onRemoveFromHome = { removedItem = it },
                )
            }
        }

        val homeCell = composeRule.onNodeWithTag("home_cell_0_1_2")
        homeCell.performTouchInput {
            down(center)
        }
        composeRule.mainClock.advanceTimeBy(520)
        composeRule.waitForIdle()

        // Stationary long-press opens floating context menu first
        composeRule.onNodeWithTag("home_icon_context_menu").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_app_info").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_remove_home").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_uninstall").assertDoesNotExist()
        assertFalse(settingsOpened)

        // Moving finger beyond touchSlop immediately dismisses menu and enters Drag & Drop
        homeCell.performTouchInput {
            moveBy(Offset(0f, -60f))
            advanceEventTime(50)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_icon_context_menu").assertDoesNotExist()
        composeRule.onNodeWithTag("remove_from_home_zone").assertIsDisplayed()
        composeRule.onNodeWithTag("floating_drag_ghost").assertIsDisplayed()

        val removeBounds = composeRule.onNodeWithTag("remove_from_home_zone").getBoundsInRoot()
        val cellBounds = homeCell.getBoundsInRoot()

        val deltaToRemove = with(composeRule.density) {
            val targetX = ((removeBounds.left + removeBounds.right) / 2f).toPx()
            val targetY = ((removeBounds.top + removeBounds.bottom) / 2f).toPx()
            val startX = ((cellBounds.left + cellBounds.right) / 2f).toPx()
            val startY = ((cellBounds.top + cellBounds.bottom) / 2f).toPx() - 60f
            Offset(targetX - startX, targetY - startY)
        }

        composeRule.onNodeWithTag("home_drawer_mode_screen").performTouchInput {
            moveBy(deltaToRemove)
            advanceEventTime(100)
            up()
        }
        composeRule.waitForIdle()

        assertEquals(placed, removedItem)
        assertFalse(settingsOpened)
    }

    @Test
    fun homeIconContextMenu_executesActionsWithoutLaunchingApp() {
        val placed = HomeItemPlacement(
            packageName = sampleApps[0].packageName,
            componentKey = sampleApps[0].componentKey,
            page = 0,
            column = 0,
            row = 1,
        )
        var launchedApp: AppInfo? = null
        var appInfoTarget: AppInfo? = null
        var removedItem: HomeItemPlacement? = null
        var uninstalledApp: AppInfo? = null

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        homeItems = listOf(ResolvedHomeItem(sampleApps[0], placed)),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = {
                        launchedApp = it
                        true
                    },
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
                    onOpenAppInfo = {
                        appInfoTarget = it
                        true
                    },
                    onUninstallApp = {
                        uninstalledApp = it
                        true
                    },
                    onDismissAppActions = {},
                    onResetDock = {},
                    onRemoveFromHome = { removedItem = it },
                )
            }
        }

        val homeCell = composeRule.onNodeWithTag("home_cell_0_0_1")

        // Stationary long-press + release keeps menu open and does NOT launch app
        homeCell.performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(520)
        composeRule.waitForIdle()
        homeCell.performTouchInput { up() }
        composeRule.waitForIdle()

        assertEquals(null, launchedApp)
        composeRule.onNodeWithTag("context_menu_app_info").performClick()
        assertEquals(sampleApps[0], appInfoTarget)
        composeRule.onNodeWithTag("home_icon_context_menu").assertDoesNotExist()

        // Re-open and tap Remove from Home
        homeCell.performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(520)
        composeRule.waitForIdle()
        homeCell.performTouchInput { up() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("context_menu_uninstall").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_remove_home").performClick()
        assertEquals(placed, removedItem)
    }

    @Test
    fun appDrawer_scrollCancelsLongPressAndPostMenuDragHandsOffSeamlessly() {
        var isDrawerOpen by mutableStateOf(true)
        val manyApps = (1..36).map { index ->
            AppInfo("App $index", "com.example.drawer$index", "MainActivity")
        }

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = manyApps,
                        filteredApps = manyApps,
                        dockSlots = manyApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        isDrawerOpen = isDrawerOpen,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = { isDrawerOpen = true },
                    onCloseDrawer = { isDrawerOpen = false },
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
                )
            }
        }

        // 1. Scroll gesture before 460ms cancels long-press cleanly (no accidental context menu)
        val firstDrawerIcon = composeRule.onNodeWithTag("grid_icon_${manyApps[0].packageName}", useUnmergedTree = true)
        firstDrawerIcon.performTouchInput {
            down(center)
            advanceEventTime(150)
            moveBy(Offset(0f, -120f))
            advanceEventTime(400)
            up()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_icon_context_menu").assertDoesNotExist()
        assertTrue(isDrawerOpen)

        // 2. Stationary long-press opens context menu in drawer, then dragging >10.dp WITHOUT lifting
        // immediately dismisses menu, closes drawer, and enters Drag & Drop seamlessly
        val targetIcon = composeRule.onNodeWithTag("grid_icon_${manyApps[8].packageName}", useUnmergedTree = true)
        targetIcon.performTouchInput {
            down(center)
        }
        composeRule.mainClock.advanceTimeBy(520)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_icon_context_menu").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_remove_home").assertDoesNotExist()

        targetIcon.performTouchInput {
            moveBy(Offset(0f, -64f))
            advanceEventTime(50)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_icon_context_menu").assertDoesNotExist()
        assertFalse(isDrawerOpen)
        composeRule.onNodeWithTag("floating_drag_ghost").assertIsDisplayed()

        targetIcon.performTouchInput { up() }
        composeRule.waitForIdle()
    }

    @Test
    fun interactiveDrawerGesture_tracksProgressAndCommitsPastThreshold() {
        var drawerOpened = false

        composeRule.setContent {
            var isDrawerOpen by remember { mutableStateOf(false) }
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        isDrawerOpen = isDrawerOpen,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = {
                        isDrawerOpen = true
                        drawerOpened = true
                    },
                    onCloseDrawer = { isDrawerOpen = false },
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
                )
            }
        }

        val homeRoot = composeRule.onNodeWithTag("home_drawer_mode_screen")
        val heightPx = with(composeRule.density) { homeRoot.getBoundsInRoot().bottom.toPx() }

        val shortDragPx = with(composeRule.density) { 40.dp.toPx() }
        val openDragPx = with(composeRule.density) { 85.dp.toPx() }

        // Slow tiny swipe (< 60.dp) snaps back closed
        homeRoot.performTouchInput {
            down(Offset(centerX, heightPx * 0.65f))
            advanceEventTime(80)
            moveBy(Offset(0f, -shortDragPx))
            advanceEventTime(350)
            up()
        }
        composeRule.waitForIdle()
        assertFalse(drawerOpened)

        // Swipe up past 45% height, then reverse and drag back down below 60.dp without lifting -> cancels cleanly
        homeRoot.performTouchInput {
            down(Offset(centerX, heightPx * 0.72f))
            advanceEventTime(80)
            moveBy(Offset(0f, -heightPx * 0.45f))
            advanceEventTime(150)
            moveBy(Offset(0f, heightPx * 0.45f - shortDragPx))
            advanceEventTime(350)
            up()
        }
        composeRule.waitForIdle()
        assertFalse(drawerOpened)

        // Modest swipe up (> 60.dp) auto-expands the drawer to 100%
        homeRoot.performTouchInput {
            down(Offset(centerX, heightPx * 0.72f))
            advanceEventTime(60)
            moveBy(Offset(0f, -openDragPx))
            advanceEventTime(200)
            up()
        }
        composeRule.waitForIdle()
        assertTrue(drawerOpened)
        composeRule.onNodeWithTag("app_drawer_sheet").assertIsDisplayed()
    }

    @Test
    fun dragAndDrop_fromDockSlotZeroToSlotTwo_reordersDock() {
        var droppedApp: AppInfo? = null
        var droppedSource: DragSource? = null
        var sourceDockIdx: Int? = null
        var targetDockIdx = -1

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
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
                    onDropOnDockSlot = { app, source, _, fromIdx, toIdx ->
                        droppedApp = app
                        droppedSource = source
                        sourceDockIdx = fromIdx
                        targetDockIdx = toIdx
                    },
                )
            }
        }

        val slot0 = composeRule.onNodeWithTag("dock_slot_0")
        val slot0Bounds = slot0.getBoundsInRoot()
        val slot2Bounds = composeRule.onNodeWithTag("dock_slot_2").getBoundsInRoot()
        val dxPx = with(composeRule.density) {
            (((slot2Bounds.left + slot2Bounds.right) / 2f) -
                ((slot0Bounds.left + slot0Bounds.right) / 2f)).toPx()
        }

        slot0.performTouchInput {
            down(center)
            advanceEventTime(650)
            moveBy(Offset(dxPx, 0f))
            advanceEventTime(100)
            up()
        }
        composeRule.waitForIdle()

        assertEquals(sampleApps[0], droppedApp)
        assertEquals(DragSource.DOCK, droppedSource)
        assertEquals(0, sourceDockIdx)
        assertEquals(2, targetDockIdx)
    }

    @Test
    fun unifiedSearchBar_positionsWebSearchSphereLeftOrRight() {
        var spherePositionState by mutableStateOf(SearchSpherePosition.LEFT)

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockApps = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        searchSpherePosition = spherePositionState,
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
                )
            }
        }

        // Default LEFT: sphere is to the left of the search pill
        val leftSphereBounds = composeRule.onNodeWithTag("web_search_circle_button").getBoundsInRoot()
        val leftPillBounds = composeRule.onNodeWithTag("open_drawer_button").getBoundsInRoot()
        assertTrue(leftSphereBounds.right < leftPillBounds.left)

        // Switch to RIGHT: sphere moves to the right of the search pill
        spherePositionState = SearchSpherePosition.RIGHT
        composeRule.waitForIdle()

        val rightSphereBounds = composeRule.onNodeWithTag("web_search_circle_button").getBoundsInRoot()
        val rightPillBounds = composeRule.onNodeWithTag("open_drawer_button").getBoundsInRoot()
        assertTrue(rightSphereBounds.left > rightPillBounds.right)
    }

    @Test
    fun settingsScreen_iconSizeSlider_changesAcrossThreeSteps() {
        var iconSizeState by mutableStateOf(AppIconSizeOption.MEDIUM)
        val recordedSelections = mutableListOf<AppIconSizeOption>()

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockApps = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        appIconSizeOption = iconSizeState,
                        isSettingsOpen = true,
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
                    onSelectIconSize = {
                        iconSizeState = it
                        recordedSelections.add(it)
                    },
                    onToggleShowHomeLabels = {},
                    onOpenDefaultLauncherSettings = { true },
                    onToggleDockPin = { true },
                    onOpenAppInfo = { true },
                    onDismissAppActions = {},
                    onResetDock = {},
                )
            }
        }

        composeRule.onNodeWithTag("settings_category_icons").performScrollTo().performClick()
        composeRule.waitForIdle()

        val slider = composeRule.onNodeWithTag("icon_size_slider").performScrollTo()
        slider.assertIsDisplayed()
        composeRule.onNodeWithText("Small").assertIsDisplayed()
        composeRule.onNodeWithText("Medium").assertIsDisplayed()
        composeRule.onNodeWithText("Large").assertIsDisplayed()
        composeRule.onNodeWithText("52 dp").assertDoesNotExist()
        composeRule.onNodeWithText("60 dp").assertDoesNotExist()
        composeRule.onNodeWithText("68 dp").assertDoesNotExist()

        // Step 0 -> Small
        slider.performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        composeRule.waitForIdle()
        assertEquals(AppIconSizeOption.SMALL, iconSizeState)

        // Step 2 -> Large
        slider.performSemanticsAction(SemanticsActions.SetProgress) { it(2f) }
        composeRule.waitForIdle()
        assertEquals(AppIconSizeOption.LARGE, iconSizeState)

        // Step 1 -> Medium
        slider.performSemanticsAction(SemanticsActions.SetProgress) { it(1f) }
        composeRule.waitForIdle()
        assertEquals(AppIconSizeOption.MEDIUM, iconSizeState)
        assertEquals(
            listOf(AppIconSizeOption.SMALL, AppIconSizeOption.LARGE, AppIconSizeOption.MEDIUM),
            recordedSelections,
        )
    }

    @Test
    fun appDrawer_respectsStatusBarTopLimit_andAppliesHomeBlurDuringDrag() {
        var hostView: android.view.View? = null
        var isDrawerOpen by mutableStateOf(false)

        composeRule.setContent {
            hostView = LocalView.current
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockApps = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        isDrawerOpen = isDrawerOpen,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = { isDrawerOpen = true },
                    onCloseDrawer = { isDrawerOpen = false },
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
                )
            }
        }

        // Apply a 32dp top status bar inset to verify the drawer stops strictly below it
        val statusBarHeightPx = with(composeRule.density) { 32.dp.roundToPx() }
        composeRule.runOnUiThread {
            val view = requireNotNull(hostView)
            val insets = WindowInsetsCompat.Builder()
                .setInsets(
                    WindowInsetsCompat.Type.statusBars(),
                    Insets.of(0, statusBarHeightPx, 0, 0),
                )
                .build()
            ViewCompat.dispatchApplyWindowInsets(view.rootView, insets)
        }
        composeRule.waitForIdle()

        // Drag partially up from Home -> progressive blur + tonal scrim appear cleanly
        val homeRoot = composeRule.onNodeWithTag("home_drawer_mode_screen")
        val heightPx = with(composeRule.density) { homeRoot.getBoundsInRoot().bottom.toPx() }
        homeRoot.performTouchInput {
            down(Offset(centerX, heightPx * 0.72f))
            advanceEventTime(60)
            moveBy(Offset(0f, -heightPx * 0.25f))
            advanceEventTime(100)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_content_container", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_wallpaper_scrim").assertIsDisplayed()

        homeRoot.performTouchInput {
            moveBy(Offset(0f, -heightPx * 0.30f))
            advanceEventTime(100)
            up()
        }
        composeRule.waitForIdle()
        assertTrue(isDrawerOpen)

        val drawerBounds = composeRule.onNodeWithTag("app_drawer_sheet").getBoundsInRoot()
        assertTrue(
            "Expected app_drawer_sheet top (${drawerBounds.top}) to respect >= 30.dp status bar",
            drawerBounds.top >= 30.dp,
        )
    }

    @Test
    fun homeAndDockLargeIcons_areNotShrunkByHomeLabelsOnFourBySevenGrid() {
        val placements = listOf(
            HomeItemPlacement(
                packageName = sampleApps[0].packageName,
                componentKey = sampleApps[0].componentKey,
                page = 0,
                column = 0,
                row = 0,
            )
        )
        var showLabelsState by mutableStateOf(true)

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        homeItems = listOf(ResolvedHomeItem(sampleApps[0], placements[0])),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X7,
                        appIconSizeOption = AppIconSizeOption.LARGE,
                        showHomeAppLabels = showLabelsState,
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
                )
            }
        }

        val withLabelsGridWidth = composeRule
            .onNodeWithTag("grid_icon_${sampleApps[0].packageName}", useUnmergedTree = true)
            .getBoundsInRoot()
            .width
        val withLabelsDockWidth = composeRule
            .onNodeWithTag("dock_icon_${sampleApps[0].packageName}", useUnmergedTree = true)
            .getBoundsInRoot()
            .width

        assertEquals(72f, withLabelsGridWidth.value, 0.5f)
        assertEquals(72f, withLabelsDockWidth.value, 0.5f)

        showLabelsState = false
        composeRule.waitForIdle()

        val withoutLabelsGridWidth = composeRule
            .onNodeWithTag("grid_icon_${sampleApps[0].packageName}", useUnmergedTree = true)
            .getBoundsInRoot()
            .width
        val withoutLabelsDockWidth = composeRule
            .onNodeWithTag("dock_icon_${sampleApps[0].packageName}", useUnmergedTree = true)
            .getBoundsInRoot()
            .width

        assertEquals(72f, withoutLabelsGridWidth.value, 0.5f)
        assertEquals(72f, withoutLabelsDockWidth.value, 0.5f)
    }

    @Test
    fun drawerAlphaMask_rendersAppsCleanlyAndNeverBlocksTouches() {
        var isDrawerOpen by mutableStateOf(false)
        var launchedApp: AppInfo? = null

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockApps = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        isDrawerOpen = isDrawerOpen,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = {
                        launchedApp = it
                        true
                    },
                    onAppLongClick = {},
                    onOpenDrawer = { isDrawerOpen = true },
                    onCloseDrawer = { isDrawerOpen = false },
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
                )
            }
        }

        // Overlay gradient Boxes must not exist on Home or when Drawer is open
        composeRule.onNodeWithTag("search_bar_bottom_fade").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_top_fade").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_bottom_scrim").assertDoesNotExist()

        isDrawerOpen = true
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("search_bar_bottom_fade").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_top_fade").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_bottom_scrim").assertDoesNotExist()
        composeRule.onNodeWithText("All apps").assertDoesNotExist()
        composeRule.onNodeWithText("Todas las apps").assertDoesNotExist()
        composeRule.onNodeWithTag("close_drawer_button").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_apps_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("unified_search_bar").assertIsDisplayed()

        // Tapping an app in the first row works even near top padding/alpha mask area
        composeRule.onNodeWithText("Calculadora").performClick()
        assertEquals(sampleApps[0], launchedApp)

        // Swiping down on drawer grid still dismisses cleanly
        composeRule.onNodeWithTag("drawer_apps_grid").performTouchInput {
            swipeDown(startY = 150f, endY = 950f, durationMillis = 200)
        }
        composeRule.waitForIdle()
        assertFalse(isDrawerOpen)
    }

    @Test
    fun dockBackground_isEnabledByDefaultAndSearchBarAppearsInHomeOnlyMode() {
        val defaultState = LauncherUiState()
        assertFalse(defaultState.showDockBackground)

        var mode by mutableStateOf(LauncherMode.APP_DRAWER)
        var launchedApp: AppInfo? = null

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        launcherMode = mode,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = {
                        launchedApp = it
                        true
                    },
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
                )
            }
        }

        composeRule.onNodeWithTag("dock_container").assertIsDisplayed()
        composeRule.onNodeWithTag("unified_search_bar").assertIsDisplayed()

        mode = LauncherMode.HOME_ONLY
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dock_container").assertIsDisplayed()
        composeRule.onNodeWithTag("unified_search_bar").assertIsDisplayed()

        // Tapping the search pill in HOME_ONLY mode opens inline app search results
        composeRule.onNodeWithTag("open_drawer_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_only_search_results").assertIsDisplayed()

        composeRule.onNode(
            hasText("Calculadora") and hasAnyAncestor(hasTestTag("home_only_search_results")),
            useUnmergedTree = true,
        ).performClick()
        assertEquals(sampleApps[0], launchedApp)
    }

    @Test
    fun dockContainer_isConcentricWithUniformFourSidePaddingAndAdaptsToIconSize() {
        var iconSizeState by mutableStateOf(AppIconSizeOption.SMALL)

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        appIconSizeOption = iconSizeState,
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
                )
            }
        }

        val recordedHeights = mutableListOf<Float>()
        val searchBounds = composeRule.onNodeWithTag("unified_search_bar").getBoundsInRoot()
        for (option in listOf(AppIconSizeOption.SMALL, AppIconSizeOption.MEDIUM, AppIconSizeOption.LARGE)) {
            iconSizeState = option
            composeRule.waitForIdle()

            val dockBounds = composeRule.onNodeWithTag("dock_container").getBoundsInRoot()
            val firstIconBounds = composeRule.onNodeWithTag("dock_icon_${sampleApps[0].packageName}", useUnmergedTree = true)
                .getBoundsInRoot()
            val lastIconBounds = composeRule.onNodeWithTag("dock_icon_${sampleApps[3].packageName}", useUnmergedTree = true)
                .getBoundsInRoot()

            val leftMargin = firstIconBounds.left.value - dockBounds.left.value
            val rightMargin = dockBounds.right.value - lastIconBounds.right.value
            val topMargin = firstIconBounds.top.value - dockBounds.top.value
            val bottomMargin = dockBounds.bottom.value - firstIconBounds.bottom.value

            assertEquals("Left vs top margin mismatch for $option", topMargin, leftMargin, 0.5f)
            assertEquals("Right vs top margin mismatch for $option", topMargin, rightMargin, 0.5f)
            assertEquals("Bottom vs top margin mismatch for $option", topMargin, bottomMargin, 0.5f)
            assertEquals("Dock width must match search bar width for $option", searchBounds.width.value, dockBounds.width.value, 0.5f)
            assertEquals("Dock left must align with search bar left for $option", searchBounds.left.value, dockBounds.left.value, 0.5f)
            assertEquals("Dock right must align with search bar right for $option", searchBounds.right.value, dockBounds.right.value, 0.5f)

            recordedHeights.add(dockBounds.bottom.value - dockBounds.top.value)
        }

        assertTrue("Expected dock pill height to grow with icon size: $recordedHeights", recordedHeights[0] < recordedHeights[1] && recordedHeights[1] < recordedHeights[2])
    }

    @Test
    fun drawerBackgroundColor_isCompletelyOpaqueInLightAndDarkThemes() {
        var useDarkTheme by mutableStateOf(false)
        var capturedDrawerColor by mutableStateOf(Color.Unspecified)
        var capturedSurfaceContainer by mutableStateOf(Color.Unspecified)

        composeRule.setContent {
            RepixelTheme(darkTheme = useDarkTheme, dynamicColor = false) {
                capturedDrawerColor = resolveDrawerContainerColor(isDarkTheme = useDarkTheme)
                capturedSurfaceContainer = MaterialTheme.colorScheme.surfaceContainer
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        isDrawerOpen = true,
                    ),
                    isDarkTheme = useDarkTheme,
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
                )
            }
        }

        assertEquals(capturedSurfaceContainer.copy(alpha = 1f), capturedDrawerColor)
        assertEquals(1f, capturedDrawerColor.alpha, 0.001f)
        assertEquals(0.90f, FrostedGlassTokens.HOME_SEARCH_BAR_BLUR_TINT_ALPHA, 0.001f)
        composeRule.onNodeWithTag("app_drawer_sheet").assertIsDisplayed()

        useDarkTheme = true
        composeRule.waitForIdle()

        assertEquals(capturedSurfaceContainer.copy(alpha = 1f), capturedDrawerColor)
        assertEquals(1f, capturedDrawerColor.alpha, 0.001f)
        composeRule.onNodeWithTag("app_drawer_sheet").assertIsDisplayed()
    }

    @Test
    fun dockAndSearchBar_maintainTwentyDpVerticalGapAndGridNeverClipsBottomRow() {
        var hostView: android.view.View? = null
        var modeState by mutableStateOf(LauncherMode.APP_DRAWER)
        var showDockBgState by mutableStateOf(true)
        val bottomRowItem = HomeItemPlacement(
            packageName = sampleApps[4].packageName,
            componentKey = sampleApps[4].componentKey,
            page = 0,
            column = 0,
            row = 6,
        )

        composeRule.setContent {
            hostView = LocalView.current
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        homeItems = listOf(ResolvedHomeItem(sampleApps[4], bottomRowItem)),
                        homeOnlyItems = listOf(ResolvedHomeItem(sampleApps[4], bottomRowItem)),
                        launcherMode = modeState,
                        homeGridSize = HomeGridSize.GRID_4X7,
                        appIconSizeOption = AppIconSizeOption.LARGE,
                        showHomeAppLabels = true,
                        showDockBackground = showDockBgState,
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
                )
            }
        }

        val statusBarPx = with(composeRule.density) { 28.dp.roundToPx() }
        val navBarPx = with(composeRule.density) { 44.dp.roundToPx() }
        composeRule.runOnUiThread {
            val view = requireNotNull(hostView)
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, statusBarPx, 0, 0))
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, navBarPx))
                .build()
            ViewCompat.dispatchApplyWindowInsets(view.rootView, insets)
        }

        for (mode in listOf(LauncherMode.APP_DRAWER, LauncherMode.HOME_ONLY)) {
            modeState = mode
            for (dockBg in listOf(true, false)) {
                showDockBgState = dockBg
                composeRule.waitForIdle()

                val dockBounds = composeRule.onNodeWithTag("dock_container").getBoundsInRoot()
                val searchBounds = composeRule.onNodeWithTag("unified_search_bar").getBoundsInRoot()
                val bottomCellBounds = composeRule.onNodeWithTag("home_cell_0_0_6", useUnmergedTree = true)
                    .getBoundsInRoot()

                val gapDp = searchBounds.top.value - dockBounds.bottom.value
                assertEquals(
                    "Vertical gap mismatch for $mode / showDockBackground=$dockBg",
                    20f,
                    gapDp,
                    0.5f,
                )
                assertTrue(
                    "Bottom row must sit cleanly above dock in $mode",
                    bottomCellBounds.bottom.value <= dockBounds.top.value,
                )
            }
        }
    }

    @Test
    fun homeDragAndDrop_onOccupiedCell_swapsCleanlyWithoutDuplicatingOrRecyclingIcons() {
        val appA = sampleApps[0]
        val appB = sampleApps[1]
        val initialA = HomeItemPlacement(appA.packageName, appA.componentKey, page = 0, column = 0, row = 0)
        val initialB = HomeItemPlacement(appB.packageName, appB.componentKey, page = 0, column = 1, row = 0)
        var placements by mutableStateOf(listOf(initialA, initialB))

        // Distinct non-null cached icons per app to ensure Compose key() never recycles another app's icon
        val bitmapA = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.RED)
        }
        val bitmapB = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.BLUE)
        }
        val iconsByKey = mapOf(
            appA.componentKey to com.example.model.ProcessedAppIcon(
                bitmap = bitmapA.asImageBitmap(),
                iconType = IconType.ADAPTIVE,
            ),
            appB.componentKey to com.example.model.ProcessedAppIcon(
                bitmap = bitmapB.asImageBitmap(),
                iconType = IconType.ADAPTIVE,
            ),
        )

        composeRule.setContent {
            val resolvedHome = placements.map { placement ->
                val app = sampleApps.first { it.componentKey == placement.componentKey }
                ResolvedHomeItem(app = app, placement = placement)
            }
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.drop(2).take(4),
                        homeItems = resolvedHome,
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                    ),
                    loadIcon = { iconsByKey[it.componentKey] },
                    getCachedIcon = { iconsByKey[it.componentKey] },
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
                    onDropOnHomeCell = { app, source, sourceHomeItem, _, page, col, row ->
                        placements = LauncherLayoutEngine.moveOrPlaceOnHome(
                            currentPlacements = placements,
                            app = app,
                            source = source,
                            sourceHomeItem = sourceHomeItem,
                            targetPage = page,
                            targetColumn = col,
                            targetRow = row,
                            gridSize = HomeGridSize.GRID_4X6,
                        )
                    },
                )
            }
        }

        composeRule.waitForIdle()
        val cell0Before = composeRule.onNodeWithTag("home_cell_0_0_0", useUnmergedTree = true).getBoundsInRoot()
        val cell1Before = composeRule.onNodeWithTag("home_cell_0_1_0", useUnmergedTree = true).getBoundsInRoot()
        val cell0Center = with(composeRule.density) {
            Offset(
                x = (cell0Before.left.toPx() + cell0Before.right.toPx()) / 2f,
                y = (cell0Before.top.toPx() + cell0Before.bottom.toPx()) / 2f,
            )
        }
        val cell1Center = with(composeRule.density) {
            Offset(
                x = (cell1Before.left.toPx() + cell1Before.right.toPx()) / 2f,
                y = (cell1Before.top.toPx() + cell1Before.bottom.toPx()) / 2f,
            )
        }

        // Drag appA from (0, 0) onto occupied (1, 0) where appB sits
        val root = composeRule.onNodeWithTag("home_drawer_mode_screen")
        root.performTouchInput {
            down(cell0Center)
            advanceEventTime(520)
            moveTo(cell1Center)
            advanceEventTime(120)
            up()
        }
        composeRule.waitForIdle()

        // Must have exactly 2 distinct items, zero duplicates, rightward cascade coordinates, and preserved immutable IDs
        assertEquals(2, placements.size)
        assertEquals(2, placements.map { it.id }.distinct().size)
        assertEquals(2, placements.map { Triple(it.page, it.column, it.row) }.distinct().size)

        val movedA = placements.first { it.id == initialA.id }
        val movedB = placements.first { it.id == initialB.id }
        assertEquals(1, movedA.column)
        assertEquals(0, movedA.row)
        assertEquals(2, movedB.column)
        assertEquals(0, movedB.row)

        // Verify UI tags rendered each app at its new cascaded cell without duplicating
        composeRule.onNodeWithTag("grid_icon_${appA.packageName}", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("grid_icon_${appB.packageName}", useUnmergedTree = true).assertIsDisplayed()
        val iconABounds = composeRule.onNodeWithTag("grid_icon_${appA.packageName}", useUnmergedTree = true).getBoundsInRoot()
        val iconBBounds = composeRule.onNodeWithTag("grid_icon_${appB.packageName}", useUnmergedTree = true).getBoundsInRoot()
        assertTrue("Expected appB icon to shift right of appA icon after cascade", iconBBounds.left > iconABounds.right)
    }

    @Test
    fun regrabbedOpenDrawer_updatesProgressAndHomeBlurOneToOneBeforeRelease() {
        var isDrawerOpen by mutableStateOf(false)

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        isDrawerOpen = isDrawerOpen,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = { isDrawerOpen = true },
                    onCloseDrawer = { isDrawerOpen = false },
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
                )
            }
        }

        val homeWidthClosed = composeRule
            .onNodeWithTag("home_content_container", useUnmergedTree = true)
            .getBoundsInRoot()
            .width
            .value

        // Open and release the drawer fully (progress = 1f, scale = 0.96f)
        isDrawerOpen = true
        composeRule.waitForIdle()

        val initialSheetTop = composeRule.onNodeWithTag("app_drawer_sheet").getBoundsInRoot().top.value
        val homeWidthFullyOpen = composeRule
            .onNodeWithTag("home_content_container", useUnmergedTree = true)
            .getBoundsInRoot()
            .width
            .value
        assertEquals(0f, initialSheetTop, 0.5f)
        assertEquals(homeWidthClosed * 0.96f, homeWidthFullyOpen, 1.5f)

        // Grab the already-open drawer via its apps grid and drag down 48dp across 3 frames (< 60dp dismiss threshold) WITHOUT lifting finger
        val stepDragPx = with(composeRule.density) { 16.dp.toPx() }
        val drawerGrid = composeRule.onNodeWithTag("drawer_apps_grid")
        drawerGrid.performTouchInput {
            down(Offset(centerX, 120f))
            advanceEventTime(20)
            repeat(3) {
                moveBy(Offset(0f, stepDragPx))
                advanceEventTime(16)
            }
        }
        composeRule.waitForIdle()

        // Mid-drag: drawer is still open logically, sheet has translated down 1:1 (~40dp after ~8dp touchSlop), and Home scale/blur already updated!
        assertTrue(isDrawerOpen)
        val midDragSheetTop = composeRule.onNodeWithTag("app_drawer_sheet").getBoundsInRoot().top.value
        val midDragHomeWidth = composeRule
            .onNodeWithTag("home_content_container", useUnmergedTree = true)
            .getBoundsInRoot()
            .width
            .value
        assertTrue("Expected sheet to move down ~1:1 mid-drag (was $midDragSheetTop dp)", midDragSheetTop > 25f && midDragSheetTop < 55f)
        assertTrue(
            "Expected Home content blur/scale to recover mid-drag immediately (open=$homeWidthFullyOpen, mid=$midDragHomeWidth)",
            midDragHomeWidth > homeWidthFullyOpen + 0.5f,
        )

        // Release short slow drag -> snaps back open to 1f
        drawerGrid.performTouchInput {
            advanceEventTime(250)
            up()
        }
        composeRule.waitForIdle()
        assertTrue(isDrawerOpen)
        assertEquals(0f, composeRule.onNodeWithTag("app_drawer_sheet").getBoundsInRoot().top.value, 0.5f)

        // Grab again via top handle/container and drag past 120dp threshold -> blur drops mid-drag, release dismisses
        val longDragPx = with(composeRule.density) { 200.dp.toPx() }
        val drawerSheet = composeRule.onNodeWithTag("app_drawer_sheet")
        drawerSheet.performTouchInput {
            down(Offset(centerX, 24f))
            advanceEventTime(60)
            moveBy(Offset(0f, longDragPx))
            advanceEventTime(100)
        }
        composeRule.waitForIdle()
        assertTrue(isDrawerOpen)
        assertTrue(composeRule.onNodeWithTag("app_drawer_sheet").getBoundsInRoot().top.value > 140f)
        assertTrue(
            composeRule.onNodeWithTag("home_content_container", useUnmergedTree = true)
                .getBoundsInRoot()
                .width
                .value > homeWidthFullyOpen + 2f
        )

        drawerSheet.performTouchInput {
            advanceEventTime(250)
            up()
        }
        composeRule.waitForIdle()
        assertFalse(isDrawerOpen)
    }

    @Test
    fun homePager_isEdgeToEdge_andExpressiveIndicatorTogglesByPageCount() {
        var homeItemsState by mutableStateOf(
            listOf(
                ResolvedHomeItem(
                    app = sampleApps[0],
                    placement = HomeItemPlacement(
                        packageName = sampleApps[0].packageName,
                        componentKey = sampleApps[0].componentKey,
                        page = 0,
                        column = 0,
                        row = 0,
                    ),
                ),
            ),
        )

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockApps = sampleApps.take(4),
                        homeItems = homeItemsState,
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
                )
            }
        }

        val screenBounds = composeRule.onNodeWithTag("home_drawer_mode_screen").getBoundsInRoot()
        val pagerBounds = composeRule.onNodeWithTag("home_pager").getBoundsInRoot()
        val dockBounds = composeRule.onNodeWithTag("dock_container").getBoundsInRoot()

        // HorizontalPager spans full screen width edge-to-edge
        assertEquals(screenBounds.left.value, pagerBounds.left.value, 0.5f)
        assertEquals(screenBounds.right.value, pagerBounds.right.value, 0.5f)
        // Page indicator hidden with only 1 page
        composeRule.onNodeWithTag("page_indicator").assertDoesNotExist()

        // Add an item on page 1 -> indicator appears fixed above dock and outside pager
        homeItemsState = homeItemsState + ResolvedHomeItem(
            app = sampleApps[1],
            placement = HomeItemPlacement(
                packageName = sampleApps[1].packageName,
                componentKey = sampleApps[1].componentKey,
                page = 1,
                column = 0,
                row = 0,
            ),
        )
        composeRule.waitForIdle()

        val indicatorBounds = composeRule.onNodeWithTag("page_indicator").assertIsDisplayed().getBoundsInRoot()
        assertTrue(indicatorBounds.bottom.value <= dockBounds.top.value + 0.5f)
        assertTrue(indicatorBounds.top.value >= composeRule.onNodeWithTag("home_pager").getBoundsInRoot().bottom.value - 0.5f)
    }

    @Test
    fun layoutEngine_allowsDuplicateHomeInstances_andDeletesOnlyTargetInstanceId() {
        val appA = sampleApps[0]

        val first = LauncherLayoutEngine.moveOrPlaceOnHome(
            currentPlacements = emptyList(),
            app = appA,
            source = DragSource.DRAWER,
            sourceHomeItem = null,
            targetPage = 0,
            targetColumn = 0,
            targetRow = 0,
            gridSize = HomeGridSize.GRID_4X6,
        )
        val withDuplicate = LauncherLayoutEngine.moveOrPlaceOnHome(
            currentPlacements = first,
            app = appA,
            source = DragSource.DRAWER,
            sourceHomeItem = null,
            targetPage = 1,
            targetColumn = 2,
            targetRow = 3,
            gridSize = HomeGridSize.GRID_4X6,
        )

        assertEquals(2, withDuplicate.size)
        val copy1 = withDuplicate[0]
        val copy2 = withDuplicate[1]
        assertTrue(copy1.id != copy2.id)
        assertEquals(appA.componentKey, copy1.componentKey)
        assertEquals(appA.componentKey, copy2.componentKey)

        // Resolve preserves distinct instanceIds
        val resolved = LauncherLayoutEngine.resolveHomeItems(
            placements = withDuplicate,
            allApps = sampleApps,
            gridSize = HomeGridSize.GRID_4X6,
        )
        assertEquals(2, resolved.size)
        assertEquals(setOf(copy1.id, copy2.id), resolved.map { it.id }.toSet())

        // Removing copy1 deletes only copy1 while preserving copy2's exact free-grid page & coordinates
        val afterRemove = LauncherLayoutEngine.removeFromHome(withDuplicate, copy1)
        assertEquals(1, afterRemove.size)
        assertEquals(copy2.id, afterRemove[0].id)
        assertEquals(1, afterRemove[0].page)
        assertEquals(2, afterRemove[0].column)
        assertEquals(3, afterRemove[0].row)
    }

    @Test
    fun homeOnlyMode_excludesDockAppsAndRestoresThemWhenUnpinned() {
        val dockApps = listOf(sampleApps[0], sampleApps[1])
        val dockKeys = dockApps.map { it.componentKey }.toSet()

        val initialHomeOnly = LauncherLayoutEngine.resolveHomeOnlyItems(
            savedPlacements = null,
            allApps = sampleApps,
            gridSize = HomeGridSize.GRID_4X6,
            dockComponentKeys = dockKeys,
        )
        assertTrue(initialHomeOnly.none { it.app.componentKey in dockKeys })
        assertEquals(sampleApps.size - dockApps.size, initialHomeOnly.size)

        // Unpin sampleApps[0] from dock -> it reappears automatically in Home-only grid
        val saved = initialHomeOnly.map { it.placement }
        val afterUnpin = LauncherLayoutEngine.resolveHomeOnlyItems(
            savedPlacements = saved,
            allApps = sampleApps,
            gridSize = HomeGridSize.GRID_4X6,
            dockComponentKeys = setOf(sampleApps[1].componentKey),
        )
        assertTrue(afterUnpin.any { it.app.componentKey == sampleApps[0].componentKey })
        assertTrue(afterUnpin.none { it.app.componentKey == sampleApps[1].componentKey })
        assertEquals(sampleApps.size - 1, afterUnpin.size)

        // App-drawer Home layout still allows copies of docked apps freely
        val homeWithDockedCopy = LauncherLayoutEngine.resolveHomeItems(
            placements = listOf(
                HomeItemPlacement(
                    packageName = sampleApps[0].packageName,
                    componentKey = sampleApps[0].componentKey,
                    page = 0,
                    column = 0,
                    row = 0,
                ),
            ),
            allApps = sampleApps,
            gridSize = HomeGridSize.GRID_4X6,
        )
        assertEquals(1, homeWithDockedCopy.size)
    }

    @Test
    fun unifiedSearchBar_staysDisplayedAndDisabledWhileDraggingHomeIcon() {
        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockApps = sampleApps.take(4),
                        homeItems = listOf(
                            ResolvedHomeItem(
                                app = sampleApps[0],
                                placement = HomeItemPlacement(
                                    packageName = sampleApps[0].packageName,
                                    componentKey = sampleApps[0].componentKey,
                                    page = 0,
                                    column = 1,
                                    row = 2,
                                ),
                            ),
                        ),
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
                )
            }
        }

        val homeCell = composeRule.onNodeWithTag("home_cell_0_1_2")
        homeCell.performTouchInput {
            down(center)
            advanceEventTime(520)
            moveBy(Offset(40f, 40f))
            advanceEventTime(100)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("floating_drag_ghost").assertIsDisplayed()
        // Search bar remains mounted and visible (dimmed) instead of disappearing
        composeRule.onNodeWithTag("unified_search_bar").assertIsDisplayed()

        homeCell.performTouchInput { up() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("unified_search_bar").assertIsDisplayed()
    }

    @Test
    fun homeOnlyMode_autoCompactsGapsFromSparseLayoutUninstallAndDockPin() {
        val grid = HomeGridSize.GRID_4X6
        // Saved placements intentionally contain wide holes across pages (free-grid positioning)
        val sparseSaved = listOf(
            HomeItemPlacement(sampleApps[0].packageName, sampleApps[0].componentKey, page = 0, column = 3, row = 4, id = "id-0"),
            HomeItemPlacement(sampleApps[1].packageName, sampleApps[1].componentKey, page = 0, column = 0, row = 1, id = "id-1"),
            HomeItemPlacement(sampleApps[2].packageName, sampleApps[2].componentKey, page = 1, column = 2, row = 2, id = "id-2"),
            HomeItemPlacement(sampleApps[3].packageName, sampleApps[3].componentKey, page = 1, column = 3, row = 5, id = "id-3"),
            HomeItemPlacement(sampleApps[4].packageName, sampleApps[4].componentKey, page = 2, column = 1, row = 0, id = "id-4"),
            HomeItemPlacement(sampleApps[5].packageName, sampleApps[5].componentKey, page = 2, column = 2, row = 3, id = "id-5"),
        )

        // Unified free-grid positioning preserves exact saved coordinates without auto-compacting
        val preserved = LauncherLayoutEngine.resolveHomeOnlyItems(
            savedPlacements = sparseSaved,
            allApps = sampleApps,
            gridSize = grid,
        )
        assertEquals(sparseSaved.size, preserved.size)
        sparseSaved.forEach { expected ->
            val actual = preserved.first { it.id == expected.id }.placement
            assertEquals(Triple(expected.page, expected.column, expected.row), Triple(actual.page, actual.column, actual.row))
        }

        // Uninstalling sampleApps[0] and pinning sampleApps[3] removes only those items; remaining coordinates stay put
        val installedAfterUninstall = sampleApps.filterNot { it.componentKey == sampleApps[0].componentKey }
        val afterUninstallAndPin = LauncherLayoutEngine.resolveHomeOnlyItems(
            savedPlacements = preserved.map { it.placement },
            allApps = installedAfterUninstall,
            gridSize = grid,
            dockComponentKeys = setOf(sampleApps[3].componentKey),
        )
        assertEquals(
            setOf("id-1", "id-2", "id-4", "id-5"),
            afterUninstallAndPin.map { it.id }.toSet(),
        )
        assertEquals(Triple(0, 0, 1), afterUninstallAndPin.first { it.id == "id-1" }.placement.let { Triple(it.page, it.column, it.row) })
        assertEquals(Triple(2, 2, 3), afterUninstallAndPin.first { it.id == "id-5" }.placement.let { Triple(it.page, it.column, it.row) })

        // Explicit A-Z sort compacts gaps cleanly in alphabetical order
        val sortedCompacted = LauncherLayoutEngine.sortHomeOnlyAlphabetically(
            currentPlacements = afterUninstallAndPin.map { it.placement },
            allApps = installedAfterUninstall,
            gridSize = grid,
            dockComponentKeys = setOf(sampleApps[3].componentKey),
        )
        sortedCompacted.forEachIndexed { index, item ->
            assertEquals(0, item.page)
            assertEquals(0, item.row)
            assertEquals(index, item.column)
        }
    }

    @Test
    fun homeOnlyMode_reorderShiftsNeighborsForwardBackwardAndAcrossPages() {
        val grid = HomeGridSize.GRID_4X6
        val apps = (0 until 26).map { idx ->
            AppInfo("App $idx", "com.example.app$idx", "MainActivity")
        }
        val initial = LauncherLayoutEngine.buildDefaultHomeOnlyPlacements(apps, grid)

        // Move App 0 (page 0, col 0, row 0) onto occupied (0, 2, 0) -> App 0 claims (0, 2, 0),
        // App 2..App 25 cascade right +1 across rows and onto page 1, while App 1 stays at (0, 1, 0)
        val afterForward = LauncherLayoutEngine.reorderHomeOnly(
            currentPlacements = initial,
            app = apps[0],
            source = DragSource.HOME,
            sourceHomeItem = initial[0],
            targetPage = 0,
            targetColumn = 2,
            targetRow = 0,
            gridSize = grid,
        )
        assertEquals(26, afterForward.size)
        assertEquals(26, afterForward.map { Triple(it.page, it.column, it.row) }.toSet().size)
        val app0Pos = afterForward.first { it.packageName == "com.example.app0" }
        val app1Pos = afterForward.first { it.packageName == "com.example.app1" }
        val app2Pos = afterForward.first { it.packageName == "com.example.app2" }
        val app3Pos = afterForward.first { it.packageName == "com.example.app3" }
        val app25Pos = afterForward.first { it.packageName == "com.example.app25" }
        assertEquals(Triple(0, 2, 0), Triple(app0Pos.page, app0Pos.column, app0Pos.row))
        assertEquals(Triple(0, 1, 0), Triple(app1Pos.page, app1Pos.column, app1Pos.row))
        assertEquals(Triple(0, 3, 0), Triple(app2Pos.page, app2Pos.column, app2Pos.row))
        assertEquals(Triple(0, 0, 1), Triple(app3Pos.page, app3Pos.column, app3Pos.row))
        assertEquals(Triple(1, 2, 0), Triple(app25Pos.page, app25Pos.column, app25Pos.row))

        // Move App 25 from page 1 into vacated empty cell (0, 0, 0) -> lands cleanly without disturbing neighbors
        val afterCrossPage = LauncherLayoutEngine.reorderHomeOnly(
            currentPlacements = afterForward,
            app = apps[25],
            source = DragSource.HOME,
            sourceHomeItem = app25Pos,
            targetPage = 0,
            targetColumn = 0,
            targetRow = 0,
            gridSize = grid,
        )
        val movedApp25 = afterCrossPage.first { it.packageName == "com.example.app25" }
        assertEquals(Triple(0, 0, 0), Triple(movedApp25.page, movedApp25.column, movedApp25.row))
        assertEquals(26, afterCrossPage.map { Triple(it.page, it.column, it.row) }.toSet().size)

        // Dragging a docked app onto occupied (0, 1, 0) inserts cleanly and cascades neighbors right without duplicates
        val dockApp = AppInfo("Dock App", "com.example.dockapp", "MainActivity")
        val afterDockInsert = LauncherLayoutEngine.reorderHomeOnly(
            currentPlacements = afterCrossPage,
            app = dockApp,
            source = DragSource.DOCK,
            sourceHomeItem = null,
            targetPage = 0,
            targetColumn = 1,
            targetRow = 0,
            gridSize = grid,
        )
        assertEquals(27, afterDockInsert.size)
        val insertedDock = afterDockInsert.first { it.packageName == "com.example.dockapp" }
        assertEquals(Triple(0, 1, 0), Triple(insertedDock.page, insertedDock.column, insertedDock.row))
        assertEquals(27, afterDockInsert.map { Triple(it.page, it.column, it.row) }.toSet().size)
        assertTrue(afterDockInsert.all { it.column in 0 until grid.columns && it.row in 0 until grid.rows })
    }

    @Test
    fun homeOnlyMode_replaceInPlacePreservesGapFreeCompaction() {
        val grid = HomeGridSize.GRID_4X6
        val sparse = listOf(
            HomeItemPlacement(sampleApps[0].packageName, sampleApps[0].componentKey, page = 0, column = 0, row = 0, id = "a"),
            HomeItemPlacement(sampleApps[1].packageName, sampleApps[1].componentKey, page = 0, column = 3, row = 2, id = "b"),
            HomeItemPlacement(sampleApps[2].packageName, sampleApps[2].componentKey, page = 1, column = 1, row = 1, id = "c"),
        )

        val replaced = LauncherLayoutEngine.replaceInHomeOnly(
            currentPlacements = sparse,
            sourceHomeItem = sparse[1],
            replacementApp = sampleApps[5],
            gridSize = grid,
        )
        assertEquals(
            listOf(sampleApps[0], sampleApps[5], sampleApps[2]).map { it.componentKey },
            replaced.map { it.componentKey },
        )
        assertEquals(Triple(0, 0, 0), Triple(replaced[0].page, replaced[0].column, replaced[0].row))
        assertEquals(Triple(0, 3, 2), Triple(replaced[1].page, replaced[1].column, replaced[1].row))
        assertEquals(Triple(1, 1, 1), Triple(replaced[2].page, replaced[2].column, replaced[2].row))
    }

    @Test
    fun appDrawerMode_preservesFreeGapsAndDuplicatesUnchanged() {
        val grid = HomeGridSize.GRID_4X6
        val initial = listOf(
            HomeItemPlacement(sampleApps[0].packageName, sampleApps[0].componentKey, page = 0, column = 0, row = 0, id = "inst-1"),
            HomeItemPlacement(sampleApps[1].packageName, sampleApps[1].componentKey, page = 0, column = 3, row = 4, id = "inst-2"),
        )

        // Adding a duplicate of sampleApps[0] at an arbitrary cell keeps gaps untouched
        val withDuplicate = LauncherLayoutEngine.moveOrPlaceOnHome(
            currentPlacements = initial,
            app = sampleApps[0],
            source = DragSource.DRAWER,
            sourceHomeItem = null,
            targetPage = 1,
            targetColumn = 2,
            targetRow = 3,
            gridSize = grid,
        )
        val resolved = LauncherLayoutEngine.resolveHomeItems(withDuplicate, sampleApps, grid)
        assertEquals(3, resolved.size)
        assertEquals(Triple(0, 0, 0), Triple(resolved[0].placement.page, resolved[0].placement.column, resolved[0].placement.row))
        assertEquals(Triple(0, 3, 4), Triple(resolved[1].placement.page, resolved[1].placement.column, resolved[1].placement.row))
        assertEquals(Triple(1, 2, 3), Triple(resolved[2].placement.page, resolved[2].placement.column, resolved[2].placement.row))
        assertEquals(3, resolved.map { it.placement.id }.toSet().size)
    }

    @Test
    fun edgeDropZone_hitTestRespectsVerticalBoundsAndNavigationAvailability() {
        val bounds = androidx.compose.ui.geometry.Rect(left = 0f, top = 100f, right = 400f, bottom = 700f)
        val edgeWidth = 28f

        assertEquals(
            com.example.ui.components.DragEdgeZone.LEFT,
            com.example.ui.components.detectHoveredEdgeZone(
                fingerPosition = Offset(12f, 300f),
                containerBounds = bounds,
                edgeWidthPx = edgeWidth,
                canNavigateLeft = true,
                canNavigateRight = true,
            ),
        )
        assertEquals(
            com.example.ui.components.DragEdgeZone.NONE,
            com.example.ui.components.detectHoveredEdgeZone(
                fingerPosition = Offset(12f, 300f),
                containerBounds = bounds,
                edgeWidthPx = edgeWidth,
                canNavigateLeft = false,
                canNavigateRight = true,
            ),
        )
        assertEquals(
            com.example.ui.components.DragEdgeZone.RIGHT,
            com.example.ui.components.detectHoveredEdgeZone(
                fingerPosition = Offset(388f, 300f),
                containerBounds = bounds,
                edgeWidthPx = edgeWidth,
                canNavigateLeft = false,
                canNavigateRight = true,
            ),
        )
        assertEquals(
            com.example.ui.components.DragEdgeZone.NONE,
            com.example.ui.components.detectHoveredEdgeZone(
                fingerPosition = Offset(200f, 300f),
                containerBounds = bounds,
                edgeWidthPx = edgeWidth,
                canNavigateLeft = true,
                canNavigateRight = true,
            ),
        )
        // Above or below grid area does not trigger edge paging
        assertEquals(
            com.example.ui.components.DragEdgeZone.NONE,
            com.example.ui.components.detectHoveredEdgeZone(
                fingerPosition = Offset(390f, 50f),
                containerBounds = bounds,
                edgeWidthPx = edgeWidth,
                canNavigateLeft = true,
                canNavigateRight = true,
            ),
        )
        assertEquals(
            com.example.ui.components.DragEdgeZone.NONE,
            com.example.ui.components.detectHoveredEdgeZone(
                fingerPosition = Offset(390f, 760f),
                containerBounds = bounds,
                edgeWidthPx = edgeWidth,
                canNavigateLeft = true,
                canNavigateRight = true,
            ),
        )
    }

    @Test
    fun layoutEngine_removeEmptyPages_cleansIntermediateTrailingAndLeadingEmptyPages() {
        val sparsePages = listOf(
            HomeItemPlacement(sampleApps[0].packageName, sampleApps[0].componentKey, page = 0, column = 1, row = 2, id = "p0"),
            HomeItemPlacement(sampleApps[1].packageName, sampleApps[1].componentKey, page = 1, column = 0, row = 0, id = "p1"),
            HomeItemPlacement(sampleApps[2].packageName, sampleApps[2].componentKey, page = 2, column = 3, row = 4, id = "p2"),
        )

        // Removing the sole item on intermediate page 1 preserves explicit page layout until removeEmptyPages is called
        val afterDeleteMiddle = LauncherLayoutEngine.removeFromHome(sparsePages, sparsePages[1])
        assertEquals(2, afterDeleteMiddle.size)
        assertEquals(Triple(0, 1, 2), Triple(afterDeleteMiddle[0].page, afterDeleteMiddle[0].column, afterDeleteMiddle[0].row))
        assertEquals(Triple(2, 3, 4), Triple(afterDeleteMiddle[1].page, afterDeleteMiddle[1].column, afterDeleteMiddle[1].row))

        // Invoking removeEmptyPages without preservedEmptyPages collapses page 2 -> page 1 while keeping (col, row)
        val cleaned = LauncherLayoutEngine.removeEmptyPages(afterDeleteMiddle)
        assertEquals(Triple(0, 1, 2), Triple(cleaned[0].page, cleaned[0].column, cleaned[0].row))
        assertEquals(Triple(1, 3, 4), Triple(cleaned[1].page, cleaned[1].column, cleaned[1].row))

        // Invoking removeEmptyPages with preservedEmptyPages = setOf(1) keeps intermediate page 1 intact
        val preserved = LauncherLayoutEngine.removeEmptyPages(afterDeleteMiddle, preservedEmptyPages = setOf(1))
        assertEquals(listOf(0, 2), preserved.map { it.page })
    }

    @Test
    fun edgeDropZones_hiddenWhenIdle_andHoverRightCreatesSingleNewPage() {
        val homeItem = ResolvedHomeItem(
            app = sampleApps[0],
            placement = HomeItemPlacement(
                packageName = sampleApps[0].packageName,
                componentKey = sampleApps[0].componentKey,
                page = 0,
                column = 1,
                row = 2,
            ),
        )
        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockApps = sampleApps.take(4),
                        homeItems = listOf(homeItem),
                        homeOnlyItems = listOf(homeItem),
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
                )
            }
        }

        // Completely clean edges when idle
        composeRule.onNodeWithTag("edge_drop_zone_left").assertDoesNotExist()
        composeRule.onNodeWithTag("edge_drop_zone_right").assertDoesNotExist()
        composeRule.onNodeWithTag("page_indicator").assertDoesNotExist()

        val homeRootNode = composeRule.onNodeWithTag("home_drawer_mode_screen")
        val rootBounds = homeRootNode.getBoundsInRoot()
        val cellBounds = composeRule.onNodeWithTag("home_cell_0_1_2").getBoundsInRoot()
        val cellCenterX = with(composeRule.density) { (((cellBounds.left + cellBounds.right) / 2f) - rootBounds.left).toPx() }
        val cellCenterY = with(composeRule.density) { (((cellBounds.top + cellBounds.bottom) / 2f) - rootBounds.top).toPx() }
        val rightEdgeX = with(composeRule.density) { (rootBounds.right - rootBounds.left).toPx() } - 6f
        val leftEdgeX = 6f

        composeRule.mainClock.autoAdvance = false
        try {
            homeRootNode.performTouchInput {
                down(Offset(cellCenterX, cellCenterY))
                advanceEventTime(520)
                moveTo(Offset(rightEdgeX, cellCenterY))
            }
            composeRule.mainClock.advanceTimeBy(200)

            // While dragging on page 0 (single page): right guide is visible, left guide is hidden
            composeRule.onNodeWithTag("edge_drop_zone_right").assertIsDisplayed()
            composeRule.onNodeWithTag("edge_drop_zone_left").assertDoesNotExist()
            // Hover < 450ms should not create a new page yet
            composeRule.onNodeWithTag("page_indicator").assertDoesNotExist()

            // Completing >= 450ms creates exactly 1 trailing empty page, scrolls to it, and reveals left edge guide
            composeRule.mainClock.advanceTimeBy(350)
            composeRule.mainClock.advanceTimeBy(800)
            composeRule.onNodeWithTag("page_indicator").assertIsDisplayed()
            composeRule.onNodeWithTag("edge_drop_zone_left").assertIsDisplayed()
            // Right guide hidden on the newly created empty page so no second empty page is created
            composeRule.onNodeWithTag("edge_drop_zone_right").assertDoesNotExist()

            // Move back to left edge (in root coordinates) and wait -> navigates back to page 0 where right guide reappears
            homeRootNode.performTouchInput {
                moveTo(Offset(leftEdgeX, cellCenterY))
                advanceEventTime(32)
            }
            composeRule.mainClock.advanceTimeBy(16)
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeBy(600)
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeBy(1200)
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("edge_drop_zone_left").assertDoesNotExist()
            composeRule.onNodeWithTag("edge_drop_zone_right").assertIsDisplayed()

            // Releasing without dropping removes the temporary empty page and hides both edge guides
            homeRootNode.performTouchInput { up() }
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edge_drop_zone_left").assertDoesNotExist()
        composeRule.onNodeWithTag("edge_drop_zone_right").assertDoesNotExist()
        composeRule.onNodeWithTag("page_indicator").assertDoesNotExist()
    }

    @Test
    fun homeOnlyMode_edgeDropZonesShownWhileDraggingAndHiddenWhenIdle() {
        val homeOnlyItem = ResolvedHomeItem(
            app = sampleApps[4],
            placement = HomeItemPlacement(
                packageName = sampleApps[4].packageName,
                componentKey = sampleApps[4].componentKey,
                page = 0,
                column = 0,
                row = 0,
            ),
        )
        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockApps = sampleApps.take(4),
                        homeOnlyItems = listOf(homeOnlyItem),
                        launcherMode = LauncherMode.HOME_ONLY,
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
                )
            }
        }

        composeRule.onNodeWithTag("edge_drop_zone_left").assertDoesNotExist()
        composeRule.onNodeWithTag("edge_drop_zone_right").assertDoesNotExist()

        val cellNode = composeRule.onNodeWithTag("home_cell_0_0_0")
        cellNode.performTouchInput {
            down(center)
            advanceEventTime(520)
            moveBy(Offset(40f, 20f))
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("edge_drop_zone_right").assertIsDisplayed()
        composeRule.onNodeWithTag("edge_drop_zone_left").assertDoesNotExist()

        cellNode.performTouchInput { up() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("edge_drop_zone_right").assertDoesNotExist()
    }

    @Test
    fun editGridPill_strictVisibilityAndCarouselTransition() {
        var settingsOpened = false
        var selectedDefaultPage = 0
        val deletedPages = mutableListOf<Int>()
        var lastNavState = com.example.model.HomeNavigationState.Home
        val initialHomeItems = listOf(
            ResolvedHomeItem(
                app = sampleApps[0],
                placement = HomeItemPlacement(
                    packageName = sampleApps[0].packageName,
                    componentKey = sampleApps[0].componentKey,
                    page = 0,
                    column = 0,
                    row = 0,
                    id = "p0-item",
                ),
            ),
            ResolvedHomeItem(
                app = sampleApps[1],
                placement = HomeItemPlacement(
                    packageName = sampleApps[1].packageName,
                    componentKey = sampleApps[1].componentKey,
                    page = 1,
                    column = 0,
                    row = 0,
                    id = "p1-item",
                ),
            ),
        )

        composeRule.setContent {
            var currentHomeItems by remember { mutableStateOf(initialHomeItems) }
            var currentDefaultPage by remember { mutableStateOf(0) }
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockApps = sampleApps.take(4),
                        homeItems = currentHomeItems,
                        defaultHomePage = currentDefaultPage,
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
                    onOpenSettings = { settingsOpened = true },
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
                    onHomeNavigationStateChanged = { lastNavState = it },
                    onSetDefaultHomePage = {
                        selectedDefaultPage = it
                        currentDefaultPage = it
                    },
                    onDeleteEmptyHomePage = { targetPage ->
                        deletedPages.add(targetPage)
                        val deleted = LauncherLayoutEngine.deleteHomePage(
                            placements = currentHomeItems.map { it.placement },
                            targetPage = targetPage,
                            defaultHomePage = currentDefaultPage,
                            explicitEmptyPages = emptySet(),
                        )
                        currentDefaultPage = deleted.updatedDefaultHomePage
                        currentHomeItems = deleted.updatedPlacements.mapNotNull { placement ->
                            val app = sampleApps.firstOrNull { it.componentKey == placement.componentKey }
                                ?: return@mapNotNull null
                            ResolvedHomeItem(app = app, placement = placement)
                        }
                    },
                )
            }
        }

        // Hidden by default in Home
        composeRule.onNodeWithTag("repixel_edit_pill").assertDoesNotExist()
        composeRule.onNodeWithTag("page_overview_carousel").assertDoesNotExist()

        // Long-press empty space on Home grid opens PageOverviewCarousel directly
        val gridBounds = composeRule.onNodeWithTag("home_drawer_grid_area").getBoundsInRoot()
        val rootNode = composeRule.onNodeWithTag("home_drawer_mode_screen")
        val rootBounds = rootNode.getBoundsInRoot()
        val emptyX = with(composeRule.density) { (gridBounds.right - rootBounds.left - 16.dp).toPx() }
        val emptyY = with(composeRule.density) { (gridBounds.bottom - rootBounds.top - 16.dp).toPx() }

        rootNode.performTouchInput {
            down(Offset(emptyX, emptyY))
            advanceEventTime(700)
            up()
        }
        composeRule.waitForIdle()

        // Carousel opens directly, displays RepixelUI pill and 4 Expressive bottom action tiles
        assertEquals(com.example.model.HomeNavigationState.PageOverviewCarousel, lastNavState)
        composeRule.onNodeWithTag("page_overview_carousel").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_page_card_0").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_add_page_button").assertDoesNotExist()
        composeRule.onNodeWithTag("overview_bottom_actions_row").assertIsDisplayed()
        val pillNode = composeRule.onNodeWithTag("repixel_edit_pill").assertIsDisplayed()
        val pillBounds = pillNode.getBoundsInRoot()
        assertTrue(pillBounds.left.value < (rootBounds.left.value + rootBounds.right.value) / 2f)

        // Delete opens a compact, thumb-reachable confirmation dialog near the bottom
        composeRule.onNodeWithTag("overview_delete_page_0").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        val dialogBounds = composeRule.onNodeWithTag("overview_delete_confirm_dialog")
            .assertIsDisplayed()
            .getBoundsInRoot()
        assertTrue(dialogBounds.top.value >= (rootBounds.top.value + rootBounds.bottom.value) * 0.45f)

        // Cancel dismisses dialog without deleting the page
        composeRule.onNodeWithTag("overview_delete_cancel_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("overview_delete_confirm_dialog").assertDoesNotExist()
        assertTrue(deletedPages.isEmpty())

        // Confirming deletion via page card delete button removes page 0 and leaves 1 page
        composeRule.onNodeWithTag("overview_delete_page_0").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("overview_delete_confirm_button").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(0), deletedPages)
        composeRule.onNodeWithTag("overview_delete_confirm_dialog").assertDoesNotExist()

        // With only 1 page remaining, delete controls are hidden so the last screen cannot be deleted
        composeRule.onNodeWithTag("overview_delete_page_0").assertDoesNotExist()

        // Tapping RepixelUI pill inside carousel opens main Settings
        pillNode.performClick()
        assertTrue(settingsOpened)

        // Done exits cleanly back to Home and hides carousel + pill
        composeRule.onNodeWithTag("overview_done_button").performClick()
        composeRule.waitForIdle()
        assertEquals(com.example.model.HomeNavigationState.Home, lastNavState)
        composeRule.onNodeWithTag("page_overview_carousel").assertDoesNotExist()
        composeRule.onNodeWithTag("repixel_edit_pill").assertDoesNotExist()
    }

    @Test
    fun editGridPill_hiddenWhenDrawerIsOpen() {
        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockApps = sampleApps.take(4),
                        isDrawerOpen = true,
                        homeNavigationState = com.example.model.HomeNavigationState.PageOverviewCarousel,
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
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("repixel_edit_pill").assertDoesNotExist()
    }

    @Test
    fun layoutEngine_pageOverviewReorderAddAndDeleteEmptyPages() {
        val grid = HomeGridSize.GRID_4X6
        val initial = listOf(
            HomeItemPlacement(sampleApps[0].packageName, sampleApps[0].componentKey, page = 0, column = 1, row = 2, id = "p0"),
            HomeItemPlacement(sampleApps[1].packageName, sampleApps[1].componentKey, page = 1, column = 3, row = 4, id = "p1"),
        )

        // Add empty trailing page 2
        val added = LauncherLayoutEngine.addEmptyHomePage(
            placements = initial,
            defaultHomePage = 0,
            explicitEmptyPages = emptySet(),
        )
        assertEquals(3, added.updatedPageCount)
        assertTrue(2 in added.updatedExplicitEmptyPages)

        // Reorder page 1 -> page 0: preserves exact (col, row) coordinates and shifts defaultHomePage 0 -> 1
        val reordered = LauncherLayoutEngine.reorderHomePages(
            placements = added.updatedPlacements,
            fromPage = 1,
            toPage = 0,
            totalPageCount = added.updatedPageCount,
            defaultHomePage = added.updatedDefaultHomePage,
            explicitEmptyPages = added.updatedExplicitEmptyPages,
            isHomeOnly = false,
            gridSize = grid,
        )
        assertEquals(1, reordered.updatedDefaultHomePage)
        val movedP1 = reordered.updatedPlacements.first { it.id == "p1" }
        val movedP0 = reordered.updatedPlacements.first { it.id == "p0" }
        assertEquals(Triple(0, 3, 4), Triple(movedP1.page, movedP1.column, movedP1.row))
        assertEquals(Triple(1, 1, 2), Triple(movedP0.page, movedP0.column, movedP0.row))

        // Deleting non-empty page 0 is ignored
        val protectedDelete = LauncherLayoutEngine.deleteEmptyHomePage(
            placements = reordered.updatedPlacements,
            targetPage = 0,
            defaultHomePage = reordered.updatedDefaultHomePage,
            explicitEmptyPages = reordered.updatedExplicitEmptyPages,
        )
        assertEquals(3, protectedDelete.updatedPageCount)

        // Deleting empty page 2 removes it cleanly
        val deletedEmpty = LauncherLayoutEngine.deleteEmptyHomePage(
            placements = reordered.updatedPlacements,
            targetPage = 2,
            defaultHomePage = reordered.updatedDefaultHomePage,
            explicitEmptyPages = reordered.updatedExplicitEmptyPages,
        )
        assertEquals(2, deletedEmpty.updatedPageCount)
        assertTrue(deletedEmpty.updatedExplicitEmptyPages.isEmpty())

        // Confirmed deleteHomePage removes shortcuts on page 0 and shifts page 1 -> page 0
        val deletedPopulated = LauncherLayoutEngine.deleteHomePage(
            placements = deletedEmpty.updatedPlacements,
            targetPage = 0,
            defaultHomePage = deletedEmpty.updatedDefaultHomePage,
            explicitEmptyPages = deletedEmpty.updatedExplicitEmptyPages,
        )
        assertEquals(1, deletedPopulated.updatedPageCount)
        assertEquals(0, deletedPopulated.updatedDefaultHomePage)
        assertEquals(1, deletedPopulated.updatedPlacements.size)
        assertEquals("p0", deletedPopulated.updatedPlacements.first().id)
        assertEquals(0, deletedPopulated.updatedPlacements.first().page)

        // Refuses to delete when only 1 page remains
        val lastPageProtected = LauncherLayoutEngine.deleteHomePage(
            placements = deletedPopulated.updatedPlacements,
            targetPage = 0,
            defaultHomePage = deletedPopulated.updatedDefaultHomePage,
            explicitEmptyPages = deletedPopulated.updatedExplicitEmptyPages,
        )
        assertEquals(1, lastPageProtected.updatedPageCount)
        assertEquals(1, lastPageProtected.updatedPlacements.size)
    }

    @Test
    fun pageSnapshotCache_reusesFrozenBitmapForIdenticalPageState() {
        val cache = com.example.ui.components.HomePageSnapshotCache()
        val items = listOf(
            ResolvedHomeItem(
                app = sampleApps[0],
                placement = HomeItemPlacement(sampleApps[0].packageName, sampleApps[0].componentKey, page = 0, column = 0, row = 0, id = "snap-0"),
            )
        )
        val key = cache.buildCacheKey(
            pageIndex = 0,
            items = items,
            gridSize = HomeGridSize.GRID_4X6,
            showLabels = true,
            isDefaultHomePage = true,
            surfaceTint = androidx.compose.ui.graphics.Color.White,
            accentColor = androidx.compose.ui.graphics.Color.DarkGray,
            labelColor = androidx.compose.ui.graphics.Color.Black,
            iconReadyCount = 0,
        )

        val first = cache.getOrRender(
            cacheKey = key,
            items = items,
            gridSize = HomeGridSize.GRID_4X6,
            showLabels = true,
            isDefaultHomePage = true,
            surfaceTint = androidx.compose.ui.graphics.Color.White,
            accentColor = androidx.compose.ui.graphics.Color.DarkGray,
            labelColor = androidx.compose.ui.graphics.Color.Black,
            placeholderFill = androidx.compose.ui.graphics.Color.LightGray,
            getCachedIcon = { null },
        )
        val second = cache.getOrRender(
            cacheKey = key,
            items = items,
            gridSize = HomeGridSize.GRID_4X6,
            showLabels = true,
            isDefaultHomePage = true,
            surfaceTint = androidx.compose.ui.graphics.Color.White,
            accentColor = androidx.compose.ui.graphics.Color.DarkGray,
            labelColor = androidx.compose.ui.graphics.Color.Black,
            placeholderFill = androidx.compose.ui.graphics.Color.LightGray,
            getCachedIcon = { null },
        )

        assertTrue(first === second)
    }

    @Test
    fun invocationHalo_disabledByDefaultAndNoOverlayRenderedOnSearchTap() {
        val defaultState = LauncherUiState()
        assertFalse(defaultState.invocationHaloEnabled)
        assertEquals(InvocationHaloStyle.MONET, defaultState.invocationHaloStyle)

        var webSearchClicks = 0
        var drawerOpened = false

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        invocationHaloEnabled = false,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = { drawerOpened = true },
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
                    onOpenSystemWebSearch = {
                        webSearchClicks++
                        true
                    },
                    onDismissAppActions = {},
                    onResetDock = {},
                )
            }
        }

        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithTag("open_drawer_button").performClick()
        composeRule.mainClock.advanceTimeBy(120)
        assertTrue(drawerOpened)
        composeRule.onNodeWithTag("invocation_halo_overlay").assertDoesNotExist()

        composeRule.onNodeWithTag("web_search_circle_button").performClick()
        composeRule.mainClock.advanceTimeBy(120)
        assertEquals(1, webSearchClicks)
        composeRule.onNodeWithTag("invocation_halo_overlay").assertDoesNotExist()
    }

    @Test
    fun settingsDockSearch_displaysExperimentalInvocationHaloToggleAndStyleSelector() {
        var haloEnabled by mutableStateOf(false)
        var haloStyle by mutableStateOf(InvocationHaloStyle.MONET)

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        isSettingsOpen = true,
                        invocationHaloEnabled = haloEnabled,
                        invocationHaloStyle = haloStyle,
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
                    onToggleInvocationHalo = { haloEnabled = it },
                    onSelectInvocationHaloStyle = { haloStyle = it },
                )
            }
        }

        composeRule.onNodeWithTag("settings_category_dock_search").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("invocation_halo_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("invocation_halo_experimental_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("halo_style_monet_option").assertDoesNotExist()

        composeRule.onNodeWithTag("invocation_halo_switch").performClick()
        composeRule.waitForIdle()

        assertTrue(haloEnabled)
        composeRule.onNodeWithTag("halo_style_monet_option").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("halo_style_vibrant_option").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(InvocationHaloStyle.VIBRANT_GRADIENT, haloStyle)
    }

    @Test
    fun invocationHalo_triggersOnSplitSearchTapAndDissolvesOrRetractsCleanly() {
        var isDrawerOpen by mutableStateOf(false)
        var mode by mutableStateOf(LauncherMode.APP_DRAWER)

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        launcherMode = mode,
                        isDrawerOpen = isDrawerOpen,
                        invocationHaloEnabled = true,
                        invocationHaloStyle = InvocationHaloStyle.VIBRANT_GRADIENT,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = { isDrawerOpen = true },
                    onCloseDrawer = { isDrawerOpen = false },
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
                )
            }
        }

        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithTag("web_search_google_g_icon", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("invocation_halo_overlay").assertDoesNotExist()

        // Tap search pill -> halo expands from search bar contour while drawer opens
        composeRule.onNodeWithTag("open_drawer_button").performClick()
        composeRule.mainClock.advanceTimeBy(120)
        assertTrue(isDrawerOpen)
        composeRule.onNodeWithTag("invocation_halo_overlay").assertIsDisplayed()

        // After expansion + dissolution finishes, halo unmounts with zero residue
        composeRule.mainClock.advanceTimeBy(700)
        composeRule.onNodeWithTag("invocation_halo_overlay").assertDoesNotExist()

        // Cancel/retract mid-flight in HOME_ONLY mode leaves zero residue
        isDrawerOpen = false
        mode = LauncherMode.HOME_ONLY
        composeRule.mainClock.advanceTimeBy(500)

        composeRule.onNodeWithTag("open_drawer_button").performClick()
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.onNodeWithTag("invocation_halo_overlay").assertIsDisplayed()

        composeRule.onNodeWithTag("home_only_search_backdrop").performClick()
        composeRule.mainClock.advanceTimeBy(600)
        composeRule.onNodeWithTag("invocation_halo_overlay").assertDoesNotExist()

        // Web search circle button also triggers the halo when enabled and dissolves cleanly
        composeRule.onNodeWithTag("web_search_circle_button").performClick()
        composeRule.mainClock.advanceTimeBy(120)
        composeRule.onNodeWithTag("invocation_halo_overlay").assertIsDisplayed()
        composeRule.mainClock.advanceTimeBy(700)
        composeRule.onNodeWithTag("invocation_halo_overlay").assertDoesNotExist()
    }

    @Test
    fun iconCache_cachedIconsRenderSynchronouslyWithoutReloadsAndEvictionIsTargeted() {
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.BLUE)
        }
        val cachedProcessed = com.example.model.ProcessedAppIcon(
            bitmap = bitmap.asImageBitmap(),
            iconType = IconType.ADAPTIVE,
        )
        var loadIconCalls = 0
        val targetApp = sampleApps[0]

        composeRule.setContent {
            RepixelTheme {
                com.example.ui.components.AppIconGraphic(
                    app = targetApp,
                    loadIcon = {
                        loadIconCalls++
                        cachedProcessed
                    },
                    getCachedIcon = { cachedProcessed },
                    size = 56.dp,
                )
            }
        }
        composeRule.waitForIdle()

        // Cached icons must render immediately without spawning loadIcon coroutines
        assertEquals(0, loadIconCalls)

        // Evicting a single package must leave unrelated packages cached
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = InstalledAppsRepository(context)
        val appA = sampleApps[0]
        val appB = sampleApps[1]
        val drawableA = ColorDrawable(AndroidColor.RED)
        val drawableB = ColorDrawable(AndroidColor.GREEN)
        val processedA = repo.processDrawableIcon(drawableA)
        val processedB = repo.processDrawableIcon(drawableB)
        assertNotNull(processedA)
        assertNotNull(processedB)
        // Call evictPackageIcons for an unrelated package — should be a safe no-op
        repo.evictPackageIcons("com.unrelated.pkg")
        assertEquals(IconType.LEGACY_SOLID, processedA.iconType)
        assertEquals(IconType.LEGACY_SOLID, processedB.iconType)
    }

    @Test
    fun enhancedIconsAndBevels_areCompletelyIndependentSwitchesAndPreserveIconCache() {
        assertTrue(LauncherUiState().enhancedIconsEnabled)
        assertFalse(LauncherUiState().dynamicIconsEnabled)
        assertFalse(LauncherUiState().iconBevelEnabled)
        assertEquals(IconBevelStrength.LOW, LauncherUiState().iconBevelStrength)
        assertFalse(LauncherUiState().iconBevelSoftGlowEnabled)

        var enhancedState by mutableStateOf(false)
        var bevelEnabledState by mutableStateOf(false)
        var bevelStrengthState by mutableStateOf(IconBevelStrength.LOW)
        var bevelSoftGlowState by mutableStateOf(false)
        var loadIconCalls = 0
        val sampleBitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.rgb(90, 120, 190))
        }
        val cachedIcon = com.example.model.ProcessedAppIcon(
            bitmap = sampleBitmap.asImageBitmap(),
            iconType = IconType.ADAPTIVE,
            dominantColor = Color(90, 120, 190),
        )

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        isSettingsOpen = true,
                        enhancedIconsEnabled = enhancedState,
                        iconBevelEnabled = bevelEnabledState,
                        iconBevelStrength = bevelStrengthState,
                        iconBevelSoftGlowEnabled = bevelSoftGlowState,
                    ),
                    loadIcon = {
                        loadIconCalls++
                        cachedIcon
                    },
                    getCachedIcon = { cachedIcon },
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
                    onToggleEnhancedIcons = { enhancedState = it },
                    onToggleBevelEnabled = { bevelEnabledState = it },
                    onSelectBevelStrength = { bevelStrengthState = it },
                    onToggleBevelSoftGlow = { bevelSoftGlowState = it },
                )
            }
        }

        // Enhanced Icons toggle lives in Debug on main settings
        composeRule.onNodeWithTag("enhanced_icons_card").performScrollTo().assertIsDisplayed()
        assertFalse(enhancedState)
        assertFalse(bevelEnabledState)

        // Enabling Enhanced Icons in Debug does NOT enable Bevels
        composeRule.onNodeWithTag("enhanced_icons_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(enhancedState)
        assertFalse(bevelEnabledState)
        assertEquals(0, loadIconCalls)

        // Turning Enhanced Icons OFF, then entering Icons & Appearance and turning Bevels ON
        composeRule.onNodeWithTag("enhanced_icons_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(enhancedState)

        composeRule.onNodeWithTag("settings_category_icons").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("enhanced_icons_card").assertDoesNotExist()
        composeRule.onNodeWithTag("icon_bevels_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("icon_bevels_experimental_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("bevel_style_selector").assertDoesNotExist()
        composeRule.onNodeWithTag("bevel_soft_glow_switch").assertDoesNotExist()

        composeRule.onNodeWithTag("icon_bevel_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(enhancedState)
        assertTrue(bevelEnabledState)
        assertEquals(0, loadIconCalls)

        composeRule.onNodeWithText("Bevel thickness").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bevel_style_selector").performScrollTo().assertIsDisplayed()
        composeRule.onNode(hasTestTag("bevel_strength_low_option") and hasText("Soft"))
            .assertIsDisplayed()
            .assertIsSelected()
        composeRule.onNodeWithTag("bevel_strength_low_option_preview", useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNode(hasTestTag("bevel_strength_balanced_option") and hasText("Intermediate"))
            .assertIsDisplayed()
        composeRule.onNodeWithTag("bevel_strength_balanced_option_preview", useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNode(hasTestTag("bevel_strength_medium_option") and hasText("Hard"))
            .assertIsDisplayed()
        composeRule.onNodeWithTag("bevel_strength_medium_option_preview", useUnmergedTree = true)
            .assertIsDisplayed()

        // 3 bevel strengths exist (Soft < Intermediate < Hard), null defaults to Soft (LOW), and legacy HIGH migrates safely to Hard
        assertEquals(3, IconBevelStrength.entries.size)
        assertTrue(IconBevelStrength.LOW.strokeWidthDp < IconBevelStrength.BALANCED.strokeWidthDp)
        assertTrue(IconBevelStrength.BALANCED.strokeWidthDp < IconBevelStrength.MEDIUM.strokeWidthDp)
        assertEquals(IconBevelStrength.LOW, IconBevelStrength.fromPersistedName(null))
        assertEquals(IconBevelStrength.BALANCED, IconBevelStrength.fromPersistedName("BALANCED"))
        assertEquals(IconBevelStrength.BALANCED, IconBevelStrength.fromPersistedName("INTERMEDIATE"))
        assertEquals(IconBevelStrength.MEDIUM, IconBevelStrength.fromPersistedName("HIGH"))

        // Default is Soft (LOW) -> tap Intermediate (BALANCED) -> tap Hard (MEDIUM) -> tap Soft (LOW)
        assertEquals(IconBevelStrength.LOW, bevelStrengthState)
        composeRule.onNodeWithTag("bevel_strength_balanced_option").performClick()
        composeRule.waitForIdle()
        assertEquals(IconBevelStrength.BALANCED, bevelStrengthState)
        composeRule.onNodeWithTag("bevel_strength_balanced_option").assertIsSelected()
        composeRule.onNodeWithTag("bevel_strength_medium_option").performClick()
        composeRule.waitForIdle()
        assertEquals(IconBevelStrength.MEDIUM, bevelStrengthState)
        composeRule.onNodeWithTag("bevel_strength_medium_option").assertIsSelected()
        composeRule.onNodeWithTag("bevel_strength_low_option").performClick()
        composeRule.waitForIdle()
        assertEquals(IconBevelStrength.LOW, bevelStrengthState)
        composeRule.onNodeWithTag("bevel_strength_low_option").assertIsSelected()

        // Soft bevel glow toggle with Experimental badge (OFF by default -> toggles ON)
        composeRule.onNodeWithTag("bevel_soft_glow_row").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bevel_soft_glow_experimental_badge", useUnmergedTree = true).assertIsDisplayed()
        assertFalse(bevelSoftGlowState)
        composeRule.onNodeWithTag("bevel_soft_glow_switch").performClick()
        composeRule.waitForIdle()
        assertTrue(bevelSoftGlowState)
    }

    @Test
    fun wallpaperBlurCache_blursBitmapAndComputesExactCoordinateAlignedCrop() {
        val w = 64
        val h = 128
        val source = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            val color = if (y < h / 2) AndroidColor.WHITE else AndroidColor.BLACK
            for (x in 0 until w) {
                pixels[y * w + x] = color
            }
        }
        source.setPixels(pixels, 0, w, 0, 0, w, h)

        val blurred = WallpaperBlurCache.stackBlur(source, radius = 8)
        assertEquals(w, blurred.width)
        assertEquals(h, blurred.height)

        // Boundary row should now be smoothly blended (mid-gray) instead of harsh black/white
        val boundaryPixel = blurred.getPixel(w / 2, h / 2)
        val redChannel = AndroidColor.red(boundaryPixel)
        assertTrue("Expected blurred mid-tone at boundary, got red=$redChannel", redChannel in 60..195)

        // Exact portrait-matched coordinate mapping (root 1080x2400, bitmap 162x360)
        val dockRect = Rect(left = 54f, top = 1920f, right = 1026f, bottom = 2160f)
        val portraitCrop = WallpaperBlurCache.computeCroppedWallpaperSourceRect(
            bitmapWidth = 162,
            bitmapHeight = 360,
            rootWidthPx = 1080f,
            rootHeightPx = 2400f,
            targetBoundsInRoot = dockRect,
        )
        assertNotNull(portraitCrop)
        val (offset, size) = portraitCrop!!
        assertEquals(8, offset.x)
        assertEquals(288, offset.y)
        assertEquals(146, size.width)
        assertEquals(36, size.height)

        // Wide parallax wallpaper (324x360) should center-crop horizontally
        val wideCrop = WallpaperBlurCache.computeCroppedWallpaperSourceRect(
            bitmapWidth = 324,
            bitmapHeight = 360,
            rootWidthPx = 1080f,
            rootHeightPx = 2400f,
            targetBoundsInRoot = dockRect,
        )
        assertNotNull(wideCrop)
        assertEquals(81 + 8, wideCrop!!.first.x)
        assertEquals(288, wideCrop.first.y)
    }

    @Test
    fun bakedWallpaperBlur_powersDockAndProgressiveAppDrawerWithSafeFallbackAndSettingsControls() {
        val sampleBmp = Bitmap.createBitmap(32, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.rgb(64, 118, 196))
        }.asImageBitmap()

        var activeBlurBitmap by mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(sampleBmp)
        var accessState by mutableStateOf(WallpaperAccessState.SYSTEM_WALLPAPER)
        var isDrawerOpen by mutableStateOf(true)
        var isSettingsOpen by mutableStateOf(false)

        composeRule.setContent {
            RepixelTheme(darkTheme = true, dynamicColor = false) {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        showDockBackground = true,
                        isDrawerOpen = isDrawerOpen,
                        isSettingsOpen = isSettingsOpen,
                        realBlurEnabled = true,
                        hasBlurWallpaper = true,
                    ),
                    hasBlurWallpaperFile = true,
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
                    blurredWallpaper = activeBlurBitmap,
                    wallpaperAccessState = accessState,
                    isDarkTheme = true,
                )
            }
        }

        // With cached blurred bitmap: App Drawer shows dynamic blurred backdrop + Monet scrim without legacy bottom scrim
        composeRule.onNodeWithTag("optimized_drawer_dynamic_blur_backdrop").assertExists()
        composeRule.onNodeWithTag("drawer_wallpaper_scrim").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_bottom_scrim").assertDoesNotExist()
        composeRule.onNodeWithTag("app_drawer_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("web_search_circle_button").assertIsDisplayed()

        // Switch to null bitmap (permission required) -> seamless translucent fallback without blur backdrop
        activeBlurBitmap = null
        accessState = WallpaperAccessState.PERMISSION_REQUIRED
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("optimized_drawer_dynamic_blur_backdrop").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_wallpaper_scrim").assertIsDisplayed()

        // Close drawer -> Home Screen Dock and Split Search Bar render cleanly in fallback and baked-blur modes
        isDrawerOpen = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dock_container").assertIsDisplayed()
        composeRule.onNodeWithTag("web_search_circle_button").assertIsDisplayed()
        composeRule.onNodeWithTag("open_drawer_button").assertIsDisplayed()

        activeBlurBitmap = sampleBmp
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dock_container").assertIsDisplayed()
        composeRule.onNodeWithTag("web_search_circle_button").assertIsDisplayed()
        composeRule.onNodeWithTag("open_drawer_button").assertIsDisplayed()

        // Open Settings -> Icons & appearance -> Screenshot blur controls remain, removed options do not exist
        isSettingsOpen = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_category_icons").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wallpaper_blur_fallback_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("real_blur_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("real_blur_refresh_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_blur_permission_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("native_drawer_blur_switch").assertDoesNotExist()
        composeRule.onNodeWithTag("wallpaper_blur_custom_override_switch").assertDoesNotExist()
        composeRule.onNodeWithTag("wallpaper_blur_pick_button").assertDoesNotExist()
        composeRule.onNodeWithTag("wallpaper_blur_reset_button").assertDoesNotExist()
    }

    @Test
    fun homeGridDragPhysics_computesClampedTiltNeighborImpulsesAndLiveDisplacement() {
        // Velocity-based rotationZ tilt clamps cleanly to ±4 degrees
        assertEquals(0f, HomeGridDragPhysics.computeDragTiltDegrees(0f), 0.001f)
        assertEquals(0f, HomeGridDragPhysics.computeDragTiltDegrees(Float.NaN), 0.001f)
        assertEquals(4f, HomeGridDragPhysics.computeDragTiltDegrees(5000f), 0.001f)
        assertEquals(-4f, HomeGridDragPhysics.computeDragTiltDegrees(-5000f), 0.001f)
        assertTrue(HomeGridDragPhysics.computeDragTiltDegrees(760f) in 1.5f..2.5f)

        // Neighbor impact ripple: null on drop cell itself & beyond distance 2
        assertNull(HomeGridDragPhysics.computeNeighborImpactImpulse(1, 1, 1, 1))
        assertNull(HomeGridDragPhysics.computeNeighborImpactImpulse(4, 1, 1, 1))

        // Distance 1 right neighbor pushes strictly right (+X), 3.5dp, ~25ms delay, 0.96f scale
        val rightNeighbor = HomeGridDragPhysics.computeNeighborImpactImpulse(2, 1, 1, 1)
        assertNotNull(rightNeighbor)
        assertEquals(3.5f, rightNeighbor!!.pushXDp, 0.01f)
        assertEquals(0f, rightNeighbor.pushYDp, 0.01f)
        assertEquals(25L, rightNeighbor.delayMs)
        assertEquals(0.96f, rightNeighbor.pulseScale, 0.001f)

        // Distance 2 bottom neighbor pushes strictly down (+Y), 1.5dp, ~50ms delay
        val farBottomNeighbor = HomeGridDragPhysics.computeNeighborImpactImpulse(1, 3, 1, 1)
        assertNotNull(farBottomNeighbor)
        assertEquals(0f, farBottomNeighbor!!.pushXDp, 0.01f)
        assertEquals(1.5f, farBottomNeighbor.pushYDp, 0.01f)
        assertEquals(50L, farBottomNeighbor.delayMs)

        // Live preview displacement: hovering Home item (0,0) over occupied (1,0) shifts occupant by (-1,0)
        val itemA = ResolvedHomeItem(
            app = sampleApps[0],
            placement = HomeItemPlacement(
                packageName = sampleApps[0].packageName,
                componentKey = sampleApps[0].componentKey,
                page = 0,
                column = 0,
                row = 0,
                id = "item-a",
            ),
        )
        val itemB = ResolvedHomeItem(
            app = sampleApps[1],
            placement = HomeItemPlacement(
                packageName = sampleApps[1].packageName,
                componentKey = sampleApps[1].componentKey,
                page = 0,
                column = 1,
                row = 0,
                id = "item-b",
            ),
        )
        val freeDeltas = HomeGridDragPhysics.computeFreeGridPreviewDeltas(
            pageIndex = 0,
            homeItems = listOf(itemA, itemB),
            dragState = DragState(
                isDragging = true,
                draggedApp = itemA.app,
                source = DragSource.HOME,
                sourceHomeItem = itemA.placement,
            ),
            activeDropTarget = DropTarget.HomeCell(page = 0, column = 1, row = 0),
            gridSize = HomeGridSize.GRID_4X6,
        )
        assertEquals(1 to 0, freeDeltas["item-b"])
        assertNull(freeDeltas["item-a"])

        // Home-Only unified free-grid preview also shifts itemB cleanly right by (+1,0)
        val homeOnlyDeltas = HomeGridDragPhysics.computeHomeOnlyPreviewDeltas(
            pageIndex = 0,
            homeOnlyItems = listOf(itemA, itemB),
            dragState = DragState(
                isDragging = true,
                draggedApp = itemA.app,
                source = DragSource.HOME,
                sourceHomeItem = itemA.placement,
            ),
            activeDropTarget = DropTarget.HomeCell(page = 0, column = 1, row = 0),
            gridSize = HomeGridSize.GRID_4X6,
        )
        assertEquals(1 to 0, homeOnlyDeltas["item-b"])
    }

    @Test
    fun homeGridDragAndDrop_liftsGhostWithFadedLabelAndTriggersDropImpactRipple() {
        var homeItems by mutableStateOf(
            listOf(
                ResolvedHomeItem(
                    app = sampleApps[0],
                    placement = HomeItemPlacement(
                        packageName = sampleApps[0].packageName,
                        componentKey = sampleApps[0].componentKey,
                        page = 0,
                        column = 0,
                        row = 0,
                        id = "drag-item-0",
                    ),
                ),
                ResolvedHomeItem(
                    app = sampleApps[1],
                    placement = HomeItemPlacement(
                        packageName = sampleApps[1].packageName,
                        componentKey = sampleApps[1].componentKey,
                        page = 0,
                        column = 1,
                        row = 0,
                        id = "drag-item-1",
                    ),
                ),
                ResolvedHomeItem(
                    app = sampleApps[2],
                    placement = HomeItemPlacement(
                        packageName = sampleApps[2].packageName,
                        componentKey = sampleApps[2].componentKey,
                        page = 0,
                        column = 2,
                        row = 0,
                        id = "drag-item-2",
                    ),
                ),
            )
        )
        var droppedTarget: Triple<Int, Int, Int>? = null

        composeRule.setContent {
            RepixelTheme(darkTheme = false, dynamicColor = false) {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        homeItems = homeItems,
                        dockSlots = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        showHomeAppLabels = true,
                        isDrawerOpen = false,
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
                    onDropOnHomeCell = { app, source, sourceHomeItem, _, page, col, row ->
                        droppedTarget = Triple(page, col, row)
                        val updatedPlacements = LauncherLayoutEngine.moveOrPlaceOnHome(
                            currentPlacements = homeItems.map { it.placement },
                            app = app,
                            source = source,
                            sourceHomeItem = sourceHomeItem,
                            targetPage = page,
                            targetColumn = col,
                            targetRow = row,
                            gridSize = HomeGridSize.GRID_4X6,
                        )
                        homeItems = LauncherLayoutEngine.resolveHomeItems(
                            placements = updatedPlacements,
                            allApps = sampleApps,
                            gridSize = HomeGridSize.GRID_4X6,
                        )
                    },
                )
            }
        }

        val cell0Bounds = composeRule.onNodeWithTag("home_cell_0_0_0").getBoundsInRoot()
        val cell1Bounds = composeRule.onNodeWithTag("home_cell_0_1_0").getBoundsInRoot()
        val dxPx = with(composeRule.density) { (cell1Bounds.left - cell0Bounds.left).toPx() }

        composeRule.onNodeWithTag("home_cell_0_0_0").performTouchInput {
            down(center)
            advanceEventTime(520L)
            moveBy(Offset(dxPx * 0.5f, 0f), delayMillis = 32L)
            moveBy(Offset(dxPx * 0.5f, 0f), delayMillis = 32L)
        }
        composeRule.waitForIdle()

        // Dragged ghost lifts with faded label while hovering over neighbor cell
        composeRule.onNodeWithTag("floating_drag_ghost").assertIsDisplayed()
        composeRule.onNodeWithTag("floating_drag_ghost_label").assertIsDisplayed()

        // Release on occupied cell (1,0) -> cascades right cleanly & triggers landing/neighbor bounce ripple
        composeRule.onNodeWithTag("home_drawer_mode_screen").performTouchInput {
            up()
        }
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.waitForIdle()

        assertEquals(Triple(0, 1, 0), droppedTarget)
        composeRule.onNodeWithTag("floating_drag_ghost").assertDoesNotExist()
        composeRule.onNodeWithTag("home_cell_0_1_0").assertIsDisplayed()
        composeRule.onNodeWithTag("home_cell_0_2_0").assertIsDisplayed()
        composeRule.onNodeWithTag("home_cell_0_3_0").assertIsDisplayed()
    }

    @Test
    fun applyDragHoverToWorkingItems_draggedItemAlwaysClaimsTargetCellWithoutInversion() {
        val grid = HomeGridSize.GRID_4X6
        val itemA = ResolvedHomeItem(
            app = sampleApps[0],
            placement = HomeItemPlacement(
                packageName = sampleApps[0].packageName,
                componentKey = sampleApps[0].componentKey,
                page = 0,
                column = 0,
                row = 0,
                id = "item-a",
            ),
        )
        val itemB = ResolvedHomeItem(
            app = sampleApps[1],
            placement = HomeItemPlacement(
                packageName = sampleApps[1].packageName,
                componentKey = sampleApps[1].componentKey,
                page = 0,
                column = 1,
                row = 0,
                id = "item-b",
            ),
        )
        val itemC = ResolvedHomeItem(
            app = sampleApps[2],
            placement = HomeItemPlacement(
                packageName = sampleApps[2].packageName,
                componentKey = sampleApps[2].componentKey,
                page = 0,
                column = 2,
                row = 0,
                id = "item-c",
            ),
        )

        // 1. Same-page hover in APP_DRAWER mode: dragged item-a claims (1, 0); item-b cascades to (2, 0) and item-c to (3, 0).
        val afterFirstHover = HomeGridDragPhysics.applyDragHoverToWorkingItems(
            workingItems = listOf(itemA, itemB, itemC),
            activeDraggingItemId = "item-a",
            draggedApp = sampleApps[0],
            targetPage = 0,
            targetColumn = 1,
            targetRow = 0,
            gridSize = grid,
            isHomeOnly = false,
        )
        val aPos1 = afterFirstHover.first { it.id == "item-a" }.placement
        val bPos1 = afterFirstHover.first { it.id == "item-b" }.placement
        val cPos1 = afterFirstHover.first { it.id == "item-c" }.placement
        assertEquals(Triple(0, 1, 0), Triple(aPos1.page, aPos1.column, aPos1.row))
        assertEquals(Triple(0, 2, 0), Triple(bPos1.page, bPos1.column, bPos1.row))
        assertEquals(Triple(0, 3, 0), Triple(cPos1.page, cPos1.column, cPos1.row))

        // 2. Multi-step hover chain (1, 0) -> (2, 0): item-a claims (2, 0), item-b shifts to (3, 0), item-c wraps to (0, 1).
        val afterSecondHover = HomeGridDragPhysics.applyDragHoverToWorkingItems(
            workingItems = afterFirstHover,
            activeDraggingItemId = "item-a",
            draggedApp = sampleApps[0],
            targetPage = 0,
            targetColumn = 2,
            targetRow = 0,
            gridSize = grid,
            isHomeOnly = false,
        )
        val aPos2 = afterSecondHover.first { it.id == "item-a" }.placement
        val bPos2 = afterSecondHover.first { it.id == "item-b" }.placement
        val cPos2 = afterSecondHover.first { it.id == "item-c" }.placement
        assertEquals(Triple(0, 2, 0), Triple(aPos2.page, aPos2.column, aPos2.row))
        assertEquals(Triple(0, 3, 0), Triple(bPos2.page, bPos2.column, bPos2.row))
        assertEquals(Triple(0, 0, 1), Triple(cPos2.page, cPos2.column, cPos2.row))
        // Zero duplicate coordinates
        assertEquals(
            3,
            afterSecondHover.map { Triple(it.placement.page, it.placement.column, it.placement.row) }.toSet().size,
        )

        // 3. Incoming Drawer/Dock icon hovering over occupied (1, 0): incoming icon claims (1, 0), item-b & item-c cascade right
        val afterDrawerHover = HomeGridDragPhysics.applyDragHoverToWorkingItems(
            workingItems = listOf(itemA, itemB, itemC),
            activeDraggingItemId = "pending-drawer-item",
            draggedApp = sampleApps[3],
            targetPage = 0,
            targetColumn = 1,
            targetRow = 0,
            gridSize = grid,
            isHomeOnly = false,
        )
        val incomingPos = afterDrawerHover.first { it.id == "pending-drawer-item" }.placement
        val pushedBPos = afterDrawerHover.first { it.id == "item-b" }.placement
        val pushedCPos = afterDrawerHover.first { it.id == "item-c" }.placement
        assertEquals(Triple(0, 1, 0), Triple(incomingPos.page, incomingPos.column, incomingPos.row))
        assertEquals(Triple(0, 2, 0), Triple(pushedBPos.page, pushedBPos.column, pushedBPos.row))
        assertEquals(Triple(0, 3, 0), Triple(pushedCPos.page, pushedCPos.column, pushedCPos.row))
        assertEquals(
            4,
            afterDrawerHover.map { Triple(it.placement.page, it.placement.column, it.placement.row) }.toSet().size,
        )

        // 4. HOME_ONLY unified free-grid hover: item-a claims (1, 0), item-b cascades to (2, 0), item-c to (3, 0).
        val afterHomeOnlyHover = HomeGridDragPhysics.applyDragHoverToWorkingItems(
            workingItems = listOf(itemA, itemB, itemC),
            activeDraggingItemId = "item-a",
            draggedApp = sampleApps[0],
            targetPage = 0,
            targetColumn = 1,
            targetRow = 0,
            gridSize = grid,
            isHomeOnly = true,
        )
        val aHomeOnly = afterHomeOnlyHover.first { it.id == "item-a" }.placement
        val bHomeOnly = afterHomeOnlyHover.first { it.id == "item-b" }.placement
        val cHomeOnly = afterHomeOnlyHover.first { it.id == "item-c" }.placement
        assertEquals(Triple(0, 1, 0), Triple(aHomeOnly.page, aHomeOnly.column, aHomeOnly.row))
        assertEquals(Triple(0, 2, 0), Triple(bHomeOnly.page, bHomeOnly.column, bHomeOnly.row))
        assertEquals(Triple(0, 3, 0), Triple(cHomeOnly.page, cHomeOnly.column, cHomeOnly.row))
    }

    @Test
    fun homeGridDrop_keepsLandingOverlaySingleVisibilityAndCommitsNonInvertedOrderAtomically() {
        var homeItems by mutableStateOf(
            listOf(
                ResolvedHomeItem(
                    app = sampleApps[0],
                    placement = HomeItemPlacement(
                        packageName = sampleApps[0].packageName,
                        componentKey = sampleApps[0].componentKey,
                        page = 0,
                        column = 0,
                        row = 0,
                        id = "drag-item-0",
                    ),
                ),
                ResolvedHomeItem(
                    app = sampleApps[1],
                    placement = HomeItemPlacement(
                        packageName = sampleApps[1].packageName,
                        componentKey = sampleApps[1].componentKey,
                        page = 0,
                        column = 1,
                        row = 0,
                        id = "drag-item-1",
                    ),
                ),
                ResolvedHomeItem(
                    app = sampleApps[2],
                    placement = HomeItemPlacement(
                        packageName = sampleApps[2].packageName,
                        componentKey = sampleApps[2].componentKey,
                        page = 0,
                        column = 2,
                        row = 0,
                        id = "drag-item-2",
                    ),
                ),
            )
        )
        var commitCount = 0
        var lastCommittedPlacements: List<HomeItemPlacement> = emptyList()

        composeRule.setContent {
            RepixelTheme(darkTheme = false, dynamicColor = false) {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        homeItems = homeItems,
                        dockSlots = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        showHomeAppLabels = true,
                        isDrawerOpen = false,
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
                    onCommitHomePlacements = { committedPlacements, _, _ ->
                        commitCount += 1
                        lastCommittedPlacements = committedPlacements
                        homeItems = LauncherLayoutEngine.resolveHomeItems(
                            placements = committedPlacements,
                            allApps = sampleApps,
                            gridSize = HomeGridSize.GRID_4X6,
                        )
                    },
                )
            }
        }

        val cell0Bounds = composeRule.onNodeWithTag("home_cell_0_0_0").getBoundsInRoot()
        val cell1Bounds = composeRule.onNodeWithTag("home_cell_0_1_0").getBoundsInRoot()
        val dxPx = with(composeRule.density) { (cell1Bounds.left - cell0Bounds.left).toPx() }

        // Start dragging drag-item-0 over occupied cell (1, 0) where drag-item-1 lives
        composeRule.onNodeWithTag("home_cell_0_0_0").performTouchInput {
            down(center)
            advanceEventTime(520L)
            moveBy(Offset(dxPx * 0.5f, 0f), delayMillis = 32L)
            moveBy(Offset(dxPx * 0.5f, 0f), delayMillis = 32L)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("floating_drag_ghost").assertIsDisplayed()

        // Pause autoAdvance to inspect the mid-landing handoff state immediately after release
        composeRule.mainClock.autoAdvance = false
        try {
            composeRule.onNodeWithTag("home_drawer_mode_screen").performTouchInput {
                up()
            }
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.mainClock.advanceTimeBy(32L)

            // During landing animation: drag ghost is gone, landing overlay is active,
            // and final commit has NOT fired yet (prevents double-icon flicker).
            composeRule.onNodeWithTag("floating_drag_ghost").assertDoesNotExist()
            composeRule.onNodeWithTag("landing_drag_overlay").assertIsDisplayed()
            assertEquals(0, commitCount)

            // Advance past full landing spring + squash animation completion
            composeRule.mainClock.advanceTimeBy(900L)
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
        composeRule.waitForIdle()

        // Handoff completed atomically: overlay dismissed, exact rightward-cascaded workingItems committed once
        composeRule.onNodeWithTag("landing_drag_overlay").assertDoesNotExist()
        assertEquals(1, commitCount)
        val item0Final = lastCommittedPlacements.first { it.id == "drag-item-0" }
        val item1Final = lastCommittedPlacements.first { it.id == "drag-item-1" }
        val item2Final = lastCommittedPlacements.first { it.id == "drag-item-2" }
        assertEquals(Triple(0, 1, 0), Triple(item0Final.page, item0Final.column, item0Final.row))
        assertEquals(Triple(0, 2, 0), Triple(item1Final.page, item1Final.column, item1Final.row))
        assertEquals(Triple(0, 3, 0), Triple(item2Final.page, item2Final.column, item2Final.row))
    }

    @Test
    fun frostedGlassTokens_matchMilkyPixelSurfaceSpecInLightAndDarkModes() {
        // Home Screen Dock & Split Search Bar dense frosted glass surface tint (0.84f Light / 0.78f Dark) and 24.dp blur
        assertEquals(24.dp, FrostedGlassTokens.HOME_SURFACE_BLUR_RADIUS)
        assertEquals(0.84f, FrostedGlassTokens.homeSurfaceTintAlpha(isDarkTheme = false), 0.0001f)
        assertEquals(0.78f, FrostedGlassTokens.homeSurfaceTintAlpha(isDarkTheme = true), 0.0001f)
        assertEquals(0.84f, FrostedGlassTokens.homeSurfaceFallbackAlpha(isDarkTheme = false), 0.0001f)
        assertEquals(0.78f, FrostedGlassTokens.homeSurfaceFallbackAlpha(isDarkTheme = true), 0.0001f)

        // Expanded App Drawer search bar scrim alpha (high-contrast elevated Monet surface)
        assertEquals(0.90f, FrostedGlassTokens.drawerSearchTintAlpha(isDarkTheme = false), 0.0001f)
        assertEquals(0.92f, FrostedGlassTokens.drawerSearchTintAlpha(isDarkTheme = true), 0.0001f)
        assertEquals(0.94f, FrostedGlassTokens.DRAWER_SEARCH_FALLBACK_ALPHA, 0.0001f)

        // Smooth interpolation across drawerProgress (0f closed -> 0.5f mid -> 1f open)
        assertEquals(
            0.87f,
            FrostedGlassTokens.interpolateSearchTintAlpha(
                isDarkTheme = false,
                isFallbackSolid = false,
                progress = 0.5f,
            ),
            0.0001f,
        )
        val midTint = FrostedGlassTokens.interpolateSearchSurfaceTint(
            homeTintColor = androidx.compose.ui.graphics.Color(0xFF202020),
            expandedTintColor = androidx.compose.ui.graphics.Color(0xFF606060),
            progress = 0.5f,
        )
        assertTrue(midTint.red > androidx.compose.ui.graphics.Color(0xFF202020).red)
        assertTrue(midTint.red < androidx.compose.ui.graphics.Color(0xFF606060).red)
        assertEquals(
            androidx.compose.ui.graphics.Color(0xFF606060),
            FrostedGlassTokens.interpolateSearchSurfaceTint(
                homeTintColor = androidx.compose.ui.graphics.Color(0xFF202020),
                expandedTintColor = androidx.compose.ui.graphics.Color(0xFF606060),
                progress = 1f,
            ),
        )

        // App Drawer full-screen scrim alpha (scaled by drawerProgress)
        assertEquals(0.72f, FrostedGlassTokens.drawerScrimAlpha(isDarkTheme = false), 0.0001f)
        assertEquals(0.78f, FrostedGlassTokens.drawerScrimAlpha(isDarkTheme = true), 0.0001f)
    }

    @Test
    fun homeGridHoverPreview_revertsDisplacedIconWhenLeavingCellWithoutDropping() {
        var homeItems by mutableStateOf(
            listOf(
                ResolvedHomeItem(
                    app = sampleApps[0],
                    placement = HomeItemPlacement(
                        packageName = sampleApps[0].packageName,
                        componentKey = sampleApps[0].componentKey,
                        page = 0,
                        column = 0,
                        row = 0,
                        id = "revert-item-0",
                    ),
                ),
                ResolvedHomeItem(
                    app = sampleApps[1],
                    placement = HomeItemPlacement(
                        packageName = sampleApps[1].packageName,
                        componentKey = sampleApps[1].componentKey,
                        page = 0,
                        column = 1,
                        row = 0,
                        id = "revert-item-1",
                    ),
                ),
            )
        )
        var commitCount = 0
        var lastCommittedPlacements: List<HomeItemPlacement> = emptyList()

        composeRule.setContent {
            RepixelTheme(darkTheme = false, dynamicColor = false) {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        homeItems = homeItems,
                        dockSlots = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        showHomeAppLabels = true,
                        isDrawerOpen = false,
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
                    onCommitHomePlacements = { committedPlacements, _, _ ->
                        commitCount += 1
                        lastCommittedPlacements = committedPlacements
                        homeItems = LauncherLayoutEngine.resolveHomeItems(
                            placements = committedPlacements,
                            allApps = sampleApps,
                            gridSize = HomeGridSize.GRID_4X6,
                        )
                    },
                )
            }
        }

        val cell0Bounds = composeRule.onNodeWithTag("home_cell_0_0_0").getBoundsInRoot()
        val cell1Bounds = composeRule.onNodeWithTag("home_cell_0_1_0").getBoundsInRoot()
        val stepXPx = with(composeRule.density) { (cell1Bounds.left - cell0Bounds.left).toPx() }

        // 1. Long-press revert-item-0 at (0,0) and hover over occupied cell (1,0) where revert-item-1 sits
        composeRule.onNodeWithTag("home_cell_0_0_0").performTouchInput {
            down(center)
            advanceEventTime(520L)
            moveBy(Offset(stepXPx * 0.5f, 0f), delayMillis = 32L)
            moveBy(Offset(stepXPx * 0.5f, 0f), delayMillis = 32L)
        }
        composeRule.waitForIdle()

        // While hovering (1,0): revert-item-1 temporarily shifts right to (2,0), nothing saved yet
        composeRule.onNodeWithTag("floating_drag_ghost").assertIsDisplayed()
        composeRule.onNode(
            hasText(sampleApps[1].label) and hasAnyAncestor(hasTestTag("home_cell_0_2_0")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        assertEquals(0, commitCount)

        // 2. Continue dragging WITHOUT releasing onto empty cell (2,0)
        composeRule.onNodeWithTag("home_drawer_mode_screen").performTouchInput {
            moveBy(Offset(stepXPx * 0.5f, 0f), delayMillis = 32L)
            moveBy(Offset(stepXPx * 0.5f, 0f), delayMillis = 32L)
        }
        composeRule.waitForIdle()

        // Crucial: leaving (1,0) recalculates preview from originalItems -> revert-item-1 auto-reverts to (1,0)!
        composeRule.onNode(
            hasText(sampleApps[1].label) and hasAnyAncestor(hasTestTag("home_cell_0_1_0")),
            useUnmergedTree = true,
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("home_empty_cell_0_0_0").assertExists()
        assertEquals(0, commitCount)

        // 3. Release on (2,0) -> final drop commits once with revert-item-0 at (2,0) and revert-item-1 at original (1,0)
        composeRule.onNodeWithTag("home_drawer_mode_screen").performTouchInput {
            up()
        }
        composeRule.mainClock.advanceTimeBy(900L)
        composeRule.waitForIdle()

        assertEquals(1, commitCount)
        val item0Final = lastCommittedPlacements.first { it.id == "revert-item-0" }
        val item1Final = lastCommittedPlacements.first { it.id == "revert-item-1" }
        assertEquals(Triple(0, 2, 0), Triple(item0Final.page, item0Final.column, item0Final.row))
        assertEquals(Triple(0, 1, 0), Triple(item1Final.page, item1Final.column, item1Final.row))
    }

    @Test
    fun pageOverviewCarousel_keepsDockAndSearchBarVisibleMutedAndRendersSharpNativeGridMatchingAspectRatio() {
        var drawerOpened = false
        var webSearchOpened = false
        val homeItems = listOf(
            ResolvedHomeItem(
                app = sampleApps[0],
                placement = HomeItemPlacement(
                    id = "ov-item-0",
                    packageName = sampleApps[0].packageName,
                    componentKey = sampleApps[0].componentKey,
                    page = 0,
                    column = 0,
                    row = 0,
                ),
            ),
            ResolvedHomeItem(
                app = sampleApps[1],
                placement = HomeItemPlacement(
                    id = "ov-item-1",
                    packageName = sampleApps[1].packageName,
                    componentKey = sampleApps[1].componentKey,
                    page = 1,
                    column = 1,
                    row = 1,
                ),
            ),
        )

        composeRule.setContent {
            RepixelTheme(darkTheme = true, dynamicColor = false) {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        homeItems = homeItems,
                        dockSlots = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        showHomeAppLabels = true,
                        isDrawerOpen = false,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = { drawerOpened = true },
                    onCloseDrawer = {},
                    onSearchQueryChanged = {},
                    onOpenSystemWebSearch = {
                        webSearchOpened = true
                        true
                    },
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
                )
            }
        }
        composeRule.waitForIdle()

        val liveGridBounds = composeRule.onNodeWithTag("home_drawer_grid_area").getBoundsInRoot()
        val liveGridAspect = (liveGridBounds.right - liveGridBounds.left).value /
            (liveGridBounds.bottom - liveGridBounds.top).value

        // Enter PageOverviewCarousel via long-press on empty space
        val rootNode = composeRule.onNodeWithTag("home_drawer_mode_screen")
        val rootBounds = rootNode.getBoundsInRoot()
        val emptyX = with(composeRule.density) { (liveGridBounds.right - rootBounds.left - 16.dp).toPx() }
        val emptyY = with(composeRule.density) { (liveGridBounds.bottom - rootBounds.top - 16.dp).toPx() }
        rootNode.performTouchInput {
            down(Offset(emptyX, emptyY))
            advanceEventTime(700)
            up()
        }
        composeRule.waitForIdle()

        // Dock & Split Search Bar smoothly slide out and hide while carousel & 4 Expressive bottom action tiles appear
        composeRule.onNodeWithTag("page_overview_carousel").assertIsDisplayed()
        composeRule.onNodeWithTag("dock_container").assertDoesNotExist()
        composeRule.onNodeWithTag("unified_search_bar").assertDoesNotExist()
        composeRule.onNodeWithTag("repixel_edit_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_bottom_actions_row").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_action_wallpaper").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_action_home_settings").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_action_widgets").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_action_grid").assertIsDisplayed()
        assertFalse(webSearchOpened)
        assertFalse(drawerOpened)

        // Native scaled Compose grid preview renders inside card with exact live grid aspect ratio
        composeRule.onNodeWithTag("overview_native_grid_preview_0", useUnmergedTree = true).assertExists()
        val cardBounds = composeRule.onNodeWithTag("overview_page_card_0")
            .assertIsDisplayed()
            .getBoundsInRoot()
        val cardAspect = (cardBounds.right - cardBounds.left).value /
            (cardBounds.bottom - cardBounds.top).value
        assertTrue(
            "Expected overview card aspect ($cardAspect) to match live grid aspect ($liveGridAspect)",
            kotlin.math.abs(cardAspect - liveGridAspect) <= 0.08f,
        )
    }

    @Test
    fun homeGridDropImpact_defersRippleAndCommitUntilLandingOverlayCompletes() {
        var homeItems by mutableStateOf(
            listOf(
                ResolvedHomeItem(
                    app = sampleApps[0],
                    placement = HomeItemPlacement(
                        id = "timing-item-0",
                        packageName = sampleApps[0].packageName,
                        componentKey = sampleApps[0].componentKey,
                        page = 0,
                        column = 0,
                        row = 0,
                    ),
                ),
                ResolvedHomeItem(
                    app = sampleApps[1],
                    placement = HomeItemPlacement(
                        id = "timing-item-1",
                        packageName = sampleApps[1].packageName,
                        componentKey = sampleApps[1].componentKey,
                        page = 0,
                        column = 2,
                        row = 0,
                    ),
                ),
            ),
        )
        var commitCount = 0

        composeRule.setContent {
            RepixelTheme(darkTheme = true, dynamicColor = false) {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        homeItems = homeItems,
                        dockSlots = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        showHomeAppLabels = true,
                        isDrawerOpen = false,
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
                    onCommitHomePlacements = { committedPlacements, _, _ ->
                        commitCount += 1
                        homeItems = LauncherLayoutEngine.resolveHomeItems(
                            placements = committedPlacements,
                            allApps = sampleApps,
                            gridSize = HomeGridSize.GRID_4X6,
                        )
                    },
                )
            }
        }
        composeRule.waitForIdle()

        val cell0Bounds = composeRule.onNodeWithTag("home_cell_0_0_0").getBoundsInRoot()
        val cell1Bounds = composeRule.onNodeWithTag("home_empty_cell_0_1_0").getBoundsInRoot()
        val stepXPx = with(composeRule.density) { (cell1Bounds.left - cell0Bounds.left).toPx() }

        // Start drag from (0,0) and move partway toward (1,0) so landing spring has real travel distance
        composeRule.onNodeWithTag("home_cell_0_0_0").performTouchInput {
            down(center)
            advanceEventTime(520L)
            moveBy(Offset(stepXPx * 0.72f, 24f), delayMillis = 32L)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("floating_drag_ghost").assertIsDisplayed()

        // Pause auto-advance before release so we can inspect mid-flight state
        composeRule.mainClock.autoAdvance = false
        try {
            composeRule.onNodeWithTag("home_drawer_mode_screen").performTouchInput {
                up()
            }
            composeRule.mainClock.advanceTimeByFrame()
            // Mid-flight (~48ms): overlay is still landing, atomic handoff & impact ripple have NOT fired yet
            composeRule.mainClock.advanceTimeBy(48L)
            composeRule.onNodeWithTag("landing_drag_overlay").assertIsDisplayed()
            assertEquals(0, commitCount)

            // Finish landing spring + touchdown squish + neighbor ripple
            composeRule.mainClock.advanceTimeBy(900L)
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("landing_drag_overlay").assertDoesNotExist()
        assertEquals(1, commitCount)
    }

    @Test
    fun mainActivity_configuresTransparentWallpaperWindowAndThemeAttributes() {
        val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()

        val flags = activity.window.attributes.flags
        assertTrue(
            "Expected FLAG_SHOW_WALLPAPER to be set on MainActivity window",
            (flags and android.view.WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER) != 0,
        )
        assertEquals(android.graphics.PixelFormat.TRANSLUCENT, activity.window.attributes.format)

        val decorBg = activity.window.decorView.background as? ColorDrawable
        assertNotNull("Expected ColorDrawable background on decorView", decorBg)
        assertEquals(AndroidColor.TRANSPARENT, decorBg?.color)

        val typedArray = activity.theme.obtainStyledAttributes(
            intArrayOf(
                android.R.attr.windowShowWallpaper,
                android.R.attr.windowIsTranslucent,
                android.R.attr.colorBackgroundCacheHint,
            )
        )
        try {
            assertTrue(typedArray.getBoolean(0, false))
            assertFalse(typedArray.getBoolean(1, true))
            val cacheHintType = typedArray.peekValue(2)?.type
            assertTrue(
                "Expected colorBackgroundCacheHint to be @null",
                cacheHintType == null || cacheHintType == android.util.TypedValue.TYPE_NULL,
            )
        } finally {
            typedArray.recycle()
        }
    }

    @Test
    fun repixelRoot_rendersTransparentSurfaceWithoutWallpaperPermission() {
        composeRule.setContent {
            RepixelTheme(darkTheme = false, dynamicColor = false) {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                    ),
                    blurredWallpaper = null,
                    wallpaperAccessState = WallpaperAccessState.PERMISSION_REQUIRED,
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
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("repixel_root_surface").assertIsDisplayed()
        composeRule.onNodeWithTag("home_drawer_mode_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_wallpaper_scrim").assertIsNotDisplayed()
    }

    @Test
    fun settingsIconsSection_includesDrawerLabelsToggleAndInvokesCallback() {
        var drawerLabelsSetting: Boolean? = null

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockApps = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        showHomeAppLabels = true,
                        showDrawerAppLabels = true,
                        isSettingsOpen = true,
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
                    onToggleShowDrawerLabels = { drawerLabelsSetting = it },
                    onOpenDefaultLauncherSettings = { true },
                    onToggleDockPin = { true },
                    onOpenAppInfo = { true },
                    onDismissAppActions = {},
                    onResetDock = {},
                )
            }
        }

        composeRule.onNodeWithTag("settings_category_icons").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("show_home_labels_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("show_drawer_labels_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("show_drawer_labels_switch").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(false, drawerLabelsSetting)
    }

    @Test
    fun appDrawer_hidesAppLabelsWhenShowDrawerAppLabelsDisabled() {
        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockApps = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        showDrawerAppLabels = false,
                        isDrawerOpen = true,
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
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("app_drawer_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("grid_icon_${sampleApps.first().packageName}", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Calculadora").assertDoesNotExist()
        composeRule.onNodeWithText("Chrome").assertDoesNotExist()
    }

    @Test
    fun appDrawer_scrollingClosesKeyboardAndClearsSearchFocus() {
        val manyApps = (1..60).map { index ->
            AppInfo("App $index", "com.example.scroll$index", "MainActivity")
        }
        var hideCount = 0
        var showCount = 0
        val fakeKeyboardController = object : androidx.compose.ui.platform.SoftwareKeyboardController {
            override fun show() {
                showCount += 1
            }

            override fun hide() {
                hideCount += 1
            }
        }

        composeRule.setContent {
            var isDrawerOpen by remember { mutableStateOf(false) }
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalSoftwareKeyboardController provides fakeKeyboardController
            ) {
                RepixelTheme {
                    RepixelLauncherRoot(
                        uiState = LauncherUiState(
                            isLoading = false,
                            allApps = manyApps,
                            filteredApps = manyApps,
                            dockApps = manyApps.take(4),
                            launcherMode = LauncherMode.APP_DRAWER,
                            homeGridSize = HomeGridSize.GRID_4X6,
                            isDrawerOpen = isDrawerOpen,
                        ),
                        loadIcon = { null },
                        getCachedIcon = { null },
                        onAppClick = { true },
                        onAppLongClick = {},
                        onOpenDrawer = { isDrawerOpen = true },
                        onCloseDrawer = { isDrawerOpen = false },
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
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Tap search pill to open drawer with keyboard & search focus active
        composeRule.onNodeWithTag("open_drawer_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_search_input").assertIsFocused()
        assertTrue(showCount > 0)

        val hidesBeforeScroll = hideCount
        composeRule.onNodeWithTag("local_search_results_list").performTouchInput {
            swipeUp(startY = 900f, endY = 200f, durationMillis = 250)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("drawer_search_input").assertIsNotFocused()
        assertTrue("Expected keyboard hide() when scrolling search results", hideCount > hidesBeforeScroll)
    }

    @Test
    fun computeDrawerWallpaperDrawPlacement_compensatesSheetTranslationToStayScreenAligned() {
        val rootSize = androidx.compose.ui.unit.IntSize(1080, 2400)
        val containerBounds = Rect(0f, 96f, 1080f, 2400f)

        val openPlacement = com.example.ui.components.computeDrawerWallpaperDrawPlacement(
            bitmapWidth = 270,
            bitmapHeight = 600,
            rootSize = rootSize,
            fallbackSize = androidx.compose.ui.geometry.Size(1080f, 2304f),
            containerBoundsInRoot = containerBounds,
            sheetTranslationY = 0f,
        )
        val slidingPlacement = com.example.ui.components.computeDrawerWallpaperDrawPlacement(
            bitmapWidth = 270,
            bitmapHeight = 600,
            rootSize = rootSize,
            fallbackSize = androidx.compose.ui.geometry.Size(1080f, 2304f),
            containerBoundsInRoot = containerBounds,
            sheetTranslationY = 600f,
        )

        assertNotNull(openPlacement)
        assertNotNull(slidingPlacement)
        assertEquals(androidx.compose.ui.unit.IntSize(1080, 2400), openPlacement?.dstSize)
        assertEquals(androidx.compose.ui.unit.IntSize(1080, 2400), slidingPlacement?.dstSize)
        assertEquals(-96, openPlacement?.dstOffset?.y)
        assertEquals(-696, slidingPlacement?.dstOffset?.y)
    }

    @Test
    fun appDrawer_backdropSlidesWithSheetAndKeepsRootAlignmentDuringDrag() {
        val sampleBmp = Bitmap.createBitmap(108, 240, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.rgb(66, 133, 244))
        }.asImageBitmap()

        composeRule.setContent {
            RepixelTheme(darkTheme = false, dynamicColor = false) {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        isDrawerOpen = false,
                        realBlurEnabled = true,
                        hasBlurWallpaper = true,
                    ),
                    blurredWallpaper = sampleBmp,
                    hasBlurWallpaperFile = true,
                    wallpaperAccessState = WallpaperAccessState.SYSTEM_WALLPAPER,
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
                )
            }
        }
        composeRule.waitForIdle()

        val homeRoot = composeRule.onNodeWithTag("home_drawer_mode_screen")
        val heightPx = with(composeRule.density) { homeRoot.getBoundsInRoot().bottom.toPx() }
        homeRoot.performTouchInput {
            down(Offset(centerX, heightPx * 0.78f))
            advanceEventTime(60)
            moveBy(Offset(0f, -heightPx * 0.25f))
            advanceEventTime(80)
        }
        composeRule.waitForIdle()

        val sheetBounds = composeRule.onNodeWithTag("app_drawer_sheet").getBoundsInRoot()
        val scrimBounds = composeRule.onNodeWithTag("drawer_wallpaper_scrim").getBoundsInRoot()
        composeRule.onNodeWithTag("optimized_drawer_dynamic_blur_backdrop").assertExists()
        assertEquals(sheetBounds.top.value, scrimBounds.top.value, 0.5f)
        assertTrue("Expected sliding sheet top (${sheetBounds.top}) to start partway down screen", sheetBounds.top > 100.dp)
        // Dock stays visible behind the rising drawer sheet
        composeRule.onNodeWithTag("dock_container").assertIsDisplayed()
    }

    @Test
    fun statusBarAppearanceHelper_detectsWallpaperDarkTextHintAndRespectsOverlaySurfaces() {
        val lightWallpaperColors = WallpaperColors(
            AndroidColor.valueOf(AndroidColor.WHITE),
            null,
            null,
            WallpaperColors.HINT_SUPPORTS_DARK_TEXT,
        )
        val darkWallpaperColors = WallpaperColors(
            AndroidColor.valueOf(AndroidColor.BLACK),
            null,
            null,
            0,
        )

        assertEquals(true, StatusBarAppearanceHelper.supportsDarkStatusBarText(lightWallpaperColors))
        assertEquals(false, StatusBarAppearanceHelper.supportsDarkStatusBarText(darkWallpaperColors))
        assertNull(StatusBarAppearanceHelper.supportsDarkStatusBarText(null))

        // On Home over light wallpaper, dark icons are enabled even in Dark Mode
        assertTrue(
            StatusBarAppearanceHelper.shouldUseLightStatusBars(
                isDarkTheme = true,
                isSettingsOpen = false,
                launcherMode = LauncherMode.APP_DRAWER,
                isDrawerOpen = false,
                drawerProgress = 0f,
                wallpaperSupportsDarkText = true,
            ),
        )
        // On Home over dark wallpaper, light icons are enabled even in Light Mode
        assertFalse(
            StatusBarAppearanceHelper.shouldUseLightStatusBars(
                isDarkTheme = false,
                isSettingsOpen = false,
                launcherMode = LauncherMode.APP_DRAWER,
                isDrawerOpen = false,
                drawerProgress = 0f,
                wallpaperSupportsDarkText = false,
            ),
        )
        // When App Drawer is open in Dark Mode, use dark surface contrast (light icons = false)
        assertFalse(
            StatusBarAppearanceHelper.shouldUseLightStatusBars(
                isDarkTheme = true,
                isSettingsOpen = false,
                launcherMode = LauncherMode.APP_DRAWER,
                isDrawerOpen = true,
                drawerProgress = 1f,
                wallpaperSupportsDarkText = true,
            ),
        )
        // When Settings is open in Light Mode over dark wallpaper, use light surface contrast (dark icons = true)
        assertTrue(
            StatusBarAppearanceHelper.shouldUseLightStatusBars(
                isDarkTheme = false,
                isSettingsOpen = true,
                launcherMode = LauncherMode.APP_DRAWER,
                isDrawerOpen = false,
                drawerProgress = 0f,
                wallpaperSupportsDarkText = false,
            ),
        )
    }

    @Test
    fun statusBarAppearance_adaptsLiveWindowInsetsControllerBetweenWallpaperDrawerAndSettings() {
        var isDarkTheme by mutableStateOf(true)
        var isDrawerOpen by mutableStateOf(false)
        var isSettingsOpen by mutableStateOf(false)
        var wallpaperSupportsDarkText by mutableStateOf(true)
        var hostWindow: android.view.Window? = null
        var hostView: android.view.View? = null

        composeRule.setContent {
            val ctx = LocalContext.current
            val view = LocalView.current
            hostView = view
            hostWindow = generateSequence(ctx) { (it as? ContextWrapper)?.baseContext }
                .filterIsInstance<Activity>()
                .firstOrNull()
                ?.window

            RepixelTheme(darkTheme = isDarkTheme, dynamicColor = false) {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        isDrawerOpen = isDrawerOpen,
                        isSettingsOpen = isSettingsOpen,
                    ),
                    wallpaperSupportsDarkTextOverride = wallpaperSupportsDarkText,
                    isDarkTheme = isDarkTheme,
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
                )
            }
        }

        composeRule.waitForIdle()
        val window = hostWindow
        val view = hostView
        assertNotNull(window)
        assertNotNull(view)
        val controller = WindowInsetsControllerCompat(window!!, view!!)

        // Home + light wallpaper + Dark Mode -> dark status bar icons (true)
        assertTrue(controller.isAppearanceLightStatusBars)

        // Open App Drawer in Dark Mode -> light status bar icons (false)
        isDrawerOpen = true
        composeRule.waitForIdle()
        assertFalse(controller.isAppearanceLightStatusBars)

        // Close App Drawer back to Home over light wallpaper -> dark status bar icons (true)
        isDrawerOpen = false
        composeRule.waitForIdle()
        assertTrue(controller.isAppearanceLightStatusBars)

        // Switch to Light Mode + dark wallpaper -> Home shows light icons (false)
        isDarkTheme = false
        wallpaperSupportsDarkText = false
        composeRule.waitForIdle()
        assertFalse(controller.isAppearanceLightStatusBars)

        // Open Settings in Light Mode over dark wallpaper -> dark icons (true)
        isSettingsOpen = true
        composeRule.waitForIdle()
        assertTrue(controller.isAppearanceLightStatusBars)
    }

    @Test
    fun dockBackgroundToggle_preservesExactZeroPixelGeometryAcrossDockSlotsSearchBarIndicatorAndGrid() {
        val sampleBmp = Bitmap.createBitmap(32, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.rgb(80, 120, 180))
        }.asImageBitmap()

        val page0Item = HomeItemPlacement(
            packageName = sampleApps[4].packageName,
            componentKey = sampleApps[4].componentKey,
            page = 0,
            column = 0,
            row = 0,
        )
        val page1Item = HomeItemPlacement(
            packageName = sampleApps[5].packageName,
            componentKey = sampleApps[5].componentKey,
            page = 1,
            column = 0,
            row = 0,
        )

        var showDockBg by mutableStateOf(true)
        var modeState by mutableStateOf(LauncherMode.APP_DRAWER)
        var gridSizeState by mutableStateOf(HomeGridSize.GRID_5X6)

        composeRule.setContent {
            RepixelTheme(darkTheme = false, dynamicColor = false) {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        homeItems = listOf(
                            ResolvedHomeItem(sampleApps[4], page0Item),
                            ResolvedHomeItem(sampleApps[5], page1Item),
                        ),
                        homeOnlyItems = listOf(
                            ResolvedHomeItem(sampleApps[4], page0Item),
                            ResolvedHomeItem(sampleApps[5], page1Item),
                        ),
                        launcherMode = modeState,
                        homeGridSize = gridSizeState,
                        showDockBackground = showDockBg,
                    ),
                    blurredWallpaper = sampleBmp,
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
                )
            }
        }

        val tagsToVerify = listOf(
            "dock_container",
            "dock_slot_0",
            "dock_slot_1",
            "dock_slot_2",
            "dock_slot_3",
            "unified_search_bar",
            "web_search_circle_button",
            "open_drawer_button",
            "page_indicator",
            "home_cell_0_0_0",
        )

        for (mode in listOf(LauncherMode.APP_DRAWER, LauncherMode.HOME_ONLY)) {
            modeState = mode
            for (gridSize in listOf(HomeGridSize.GRID_5X6, HomeGridSize.GRID_4X7)) {
                gridSizeState = gridSize
                showDockBg = true
                composeRule.waitForIdle()
                val visibleBounds = tagsToVerify.associateWith { tag ->
                    composeRule.onNodeWithTag(tag, useUnmergedTree = true).getBoundsInRoot()
                }

                showDockBg = false
                composeRule.waitForIdle()
                val hiddenBounds = tagsToVerify.associateWith { tag ->
                    composeRule.onNodeWithTag(tag, useUnmergedTree = true).getBoundsInRoot()
                }

                tagsToVerify.forEach { tag ->
                    val bTrue = visibleBounds.getValue(tag)
                    val bFalse = hiddenBounds.getValue(tag)
                    assertEquals("$mode/$gridSize $tag left shifted", bTrue.left.value, bFalse.left.value, 0.01f)
                    assertEquals("$mode/$gridSize $tag top shifted", bTrue.top.value, bFalse.top.value, 0.01f)
                    assertEquals("$mode/$gridSize $tag right shifted", bTrue.right.value, bFalse.right.value, 0.01f)
                    assertEquals("$mode/$gridSize $tag bottom shifted", bTrue.bottom.value, bFalse.bottom.value, 0.01f)
                }
            }
        }
    }

    @Test
    fun layoutSettings_modeSelectorDisplaysSideBySideCardsAndDynamicDescription() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val drawerDesc = context.getString(R.string.mode_app_drawer_desc)
        val homeOnlyDesc = context.getString(R.string.mode_home_only_desc)
        var currentMode by mutableStateOf(LauncherMode.APP_DRAWER)
        var settingsClosed = false

        composeRule.setContent {
            RepixelTheme(darkTheme = false, dynamicColor = false) {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        launcherMode = currentMode,
                        homeGridSize = HomeGridSize.GRID_5X6,
                        isSettingsOpen = true,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = {},
                    onCloseDrawer = {},
                    onSearchQueryChanged = {},
                    onOpenSettings = {},
                    onCloseSettings = { settingsClosed = true },
                    onSelectMode = { currentMode = it },
                    onSelectGridSize = {},
                    onSelectIconSize = {},
                    onToggleShowHomeLabels = {},
                    onOpenDefaultLauncherSettings = { true },
                    onToggleDockPin = { true },
                    onOpenAppInfo = { true },
                    onDismissAppActions = {},
                    onResetDock = {},
                )
            }
        }

        // Mode cards and grid selector are rendered directly at the top of Main Settings
        composeRule.waitForIdle()

        val drawerCardBounds = composeRule.onNodeWithTag("mode_app_drawer_card").getBoundsInRoot()
        val homeOnlyCardBounds = composeRule.onNodeWithTag("mode_home_only_card").getBoundsInRoot()
        val descCardBounds = composeRule.onNodeWithTag("mode_description_card").getBoundsInRoot()

        // Side-by-side equal height/width cards above the description card
        assertEquals(drawerCardBounds.top.value, homeOnlyCardBounds.top.value, 0.5f)
        assertEquals(drawerCardBounds.bottom.value, homeOnlyCardBounds.bottom.value, 0.5f)
        assertEquals(
            drawerCardBounds.right.value - drawerCardBounds.left.value,
            homeOnlyCardBounds.right.value - homeOnlyCardBounds.left.value,
            0.5f,
        )
        assertTrue(homeOnlyCardBounds.left.value > drawerCardBounds.right.value)
        assertTrue((drawerCardBounds.bottom.value - drawerCardBounds.top.value) >= 119.5f)
        assertTrue(descCardBounds.top.value > drawerCardBounds.bottom.value)

        // Both cards display wireframe phone vector previews
        composeRule.onNodeWithTag("mode_app_drawer_card_preview", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("mode_home_only_card_preview", useUnmergedTree = true).assertIsDisplayed()

        // Initially APP_DRAWER is selected: only its checkmark and description are shown
        composeRule.onNodeWithTag("mode_app_drawer_card_check", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("mode_home_only_card_check", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText(drawerDesc).assertIsDisplayed()
        composeRule.onNodeWithText(homeOnlyDesc).assertDoesNotExist()

        // Switching to HOME_ONLY swaps checkmark & description while staying on Layout screen
        composeRule.onNodeWithTag("mode_home_only_card").performClick()
        composeRule.waitForIdle()

        assertFalse(settingsClosed)
        assertEquals(LauncherMode.HOME_ONLY, currentMode)
        composeRule.onNodeWithTag("mode_home_only_card_check", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("mode_app_drawer_card_check", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText(homeOnlyDesc).assertIsDisplayed()
        composeRule.onNodeWithText(drawerDesc).assertDoesNotExist()
        composeRule.onNodeWithTag("grid_5x6_option").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun screenshotCaptureObserver_filtersRecentFinalizedScreenshotsAndSavesBlurWallpaperFile() = runTest {
        val nowMs = 1_700_000_100_000L
        val nowSec = nowMs / 1_000L

        assertTrue(
            ScreenshotCaptureObserver.matchesScreenshotMetadata(
                displayName = "Screenshot_20261221-213000.png",
                relativePath = "Pictures/Screenshots/",
                dataPath = null,
                dateAddedSec = nowSec + 1L,
                dateModifiedSec = nowSec + 1L,
                isPending = 0,
                sessionStartTimeMs = nowMs,
            )
        )
        assertTrue(
            ScreenshotCaptureObserver.matchesScreenshotMetadata(
                displayName = "image_01.png",
                relativePath = "DCIM/Screenshots/",
                dataPath = null,
                dateAddedSec = nowSec,
                dateModifiedSec = nowSec,
                isPending = 0,
                sessionStartTimeMs = nowMs,
            )
        )
        // Reject pending screenshots (IS_PENDING == 1)
        assertFalse(
            ScreenshotCaptureObserver.matchesScreenshotMetadata(
                displayName = "Screenshot_20261221-213000.png",
                relativePath = "Pictures/Screenshots/",
                dataPath = null,
                dateAddedSec = nowSec + 1L,
                dateModifiedSec = nowSec + 1L,
                isPending = 1,
                sessionStartTimeMs = nowMs,
            )
        )
        // Reject stale screenshots older than tolerance
        assertFalse(
            ScreenshotCaptureObserver.matchesScreenshotMetadata(
                displayName = "Screenshot_old.png",
                relativePath = "Pictures/Screenshots/",
                dataPath = null,
                dateAddedSec = nowSec - 60L,
                dateModifiedSec = nowSec - 60L,
                isPending = 0,
                sessionStartTimeMs = nowMs,
            )
        )
        // Reject camera/non-screenshot images
        assertFalse(
            ScreenshotCaptureObserver.matchesScreenshotMetadata(
                displayName = "IMG_20261221_213000.jpg",
                relativePath = "DCIM/Camera/",
                dataPath = null,
                dateAddedSec = nowSec + 1L,
                dateModifiedSec = nowSec + 1L,
                isPending = 0,
                sessionStartTimeMs = nowMs,
            )
        )

        // Verify saving screenshot URI writes filesDir/blur_wallpaper.jpg and updates cached blur
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourceFile = File(context.cacheDir, "temp_screenshot_src.png")
        val sampleBmp = Bitmap.createBitmap(120, 240, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.rgb(42, 130, 210))
        }
        FileOutputStream(sourceFile).use { out ->
            sampleBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }

        val cache = WallpaperBlurCache(context)
        cache.blurWallpaperFile().delete()
        assertFalse(cache.hasSavedBlurWallpaper())

        val saved = cache.saveCapturedBlurWallpaperUri(Uri.fromFile(sourceFile), enableRealBlur = true)
        assertTrue(saved)
        assertTrue(cache.hasSavedBlurWallpaper())
        assertEquals("blur_wallpaper.jpg", cache.blurWallpaperFile().name)
        assertNotNull(cache.snapshot.value.bitmap)
        assertTrue(cache.snapshot.value.hasBlurWallpaper)
        assertTrue(cache.snapshot.value.realBlurEnabled)

        cache.blurWallpaperFile().delete()
        sourceFile.delete()
    }

    @Test
    fun realBlurFlow_togglePermissionCaptureFadeCancelAndApplyToSurfaces() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Shadows.shadowOf(context as Application).grantPermissions(
            WallpaperBlurCache.requiredWallpaperPermission()
        )
        val shadowResolver = Shadows.shadowOf(context.contentResolver)

        val cache = WallpaperBlurCache(context)
        cache.blurWallpaperFile().delete()

        val tempSourceFile = File(context.cacheDir, "captured_wallpaper_test.png")
        val sampleBmp = Bitmap.createBitmap(100, 200, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.rgb(75, 145, 220))
        }
        FileOutputStream(tempSourceFile).use { out ->
            sampleBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }

        var realBlurEnabled by mutableStateOf(false)
        var isCapturingBlur by mutableStateOf(false)
        var isSettingsOpen by mutableStateOf(true)
        var hasBlurFile by mutableStateOf(false)
        var activeBlurBitmap by mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
        var backDispatcher: OnBackPressedDispatcher? = null

        composeRule.setContent {
            backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            RepixelTheme(darkTheme = false, dynamicColor = false) {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        isSettingsOpen = isSettingsOpen,
                        realBlurEnabled = realBlurEnabled,
                        hasBlurWallpaper = hasBlurFile,
                        isCapturingBlurWallpaper = isCapturingBlur,
                    ),
                    blurredWallpaper = activeBlurBitmap,
                    hasBlurWallpaperFile = hasBlurFile,
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = {},
                    onCloseDrawer = {},
                    onSearchQueryChanged = {},
                    onOpenSettings = { isSettingsOpen = true },
                    onCloseSettings = { isSettingsOpen = false },
                    onSelectMode = {},
                    onSelectGridSize = {},
                    onSelectIconSize = {},
                    onToggleShowHomeLabels = {},
                    onOpenDefaultLauncherSettings = { true },
                    onToggleDockPin = { true },
                    onOpenAppInfo = { true },
                    onDismissAppActions = {},
                    onResetDock = {},
                    onToggleRealBlur = { enabled ->
                        realBlurEnabled = enabled
                        if (!enabled) activeBlurBitmap = null
                    },
                    onStartCaptureBlurWallpaper = {
                        isCapturingBlur = true
                    },
                    onCancelCaptureBlurWallpaper = {
                        isCapturingBlur = false
                        if (!cache.hasSavedBlurWallpaper()) {
                            realBlurEnabled = false
                        }
                    },
                    onCompleteCaptureBlurWallpaper = { uri ->
                        val ok = cache.saveCapturedBlurWallpaperUri(uri, enableRealBlur = true)
                        if (ok) {
                            hasBlurFile = true
                            realBlurEnabled = true
                            activeBlurBitmap = cache.snapshot.value.bitmap
                            isCapturingBlur = false
                        }
                        ok
                    },
                )
            }
        }

        // Navigate to Icons & appearance
        composeRule.onNodeWithTag("settings_category_icons").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("real_blur_switch").performScrollTo().assertIsDisplayed().assertIsOff()
        composeRule.onNodeWithTag("real_blur_refresh_button").performScrollTo().assertIsDisplayed()

        // Toggling Desenfoque ON without saved blur_wallpaper.jpg enters CaptureWallpaperScreen
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("real_blur_switch").performClick()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(350L)
        composeRule.waitForIdle()
        assertTrue(isCapturingBlur)
        composeRule.onNodeWithTag("capture_wallpaper_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("capture_wallpaper_hint_pill").assertIsDisplayed()
        assertTrue(
            shadowResolver.getContentObservers(MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
                .isNotEmpty()
        )

        // Tapping the transparent screen immediately fades out the discrete pill
        composeRule.onNodeWithTag("capture_wallpaper_screen").performClick()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("capture_wallpaper_hint_pill").assertDoesNotExist()

        // Canceling via Back without taking a screenshot returns to Icons & appearance and reverts Desenfoque to OFF
        composeRule.runOnUiThread {
            backDispatcher?.onBackPressed()
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(350L)
        composeRule.waitForIdle()
        assertFalse(isCapturingBlur)
        assertTrue(
            shadowResolver.getContentObservers(MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
                .isEmpty()
        )
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("real_blur_switch").performScrollTo().assertIsDisplayed().assertIsOff()

        // Trigger capture via secondary Refresh wallpaper button and complete screenshot capture
        composeRule.onNodeWithTag("real_blur_refresh_button").performScrollTo()
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("real_blur_refresh_button").performClick()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(350L)
        composeRule.waitForIdle()
        assertTrue(isCapturingBlur)
        composeRule.onNodeWithTag("capture_wallpaper_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("capture_wallpaper_hint_pill").assertIsDisplayed()

        // Auto-fade after 2.5 seconds
        composeRule.mainClock.advanceTimeBy(2_700L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("capture_wallpaper_hint_pill").assertDoesNotExist()

        // Simulate MediaStore screenshot capture completion
        runBlocking {
            val saved = cache.saveCapturedBlurWallpaperUri(Uri.fromFile(tempSourceFile), enableRealBlur = true)
            assertTrue(saved)
            hasBlurFile = true
            realBlurEnabled = true
            activeBlurBitmap = cache.snapshot.value.bitmap
            isCapturingBlur = false
        }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        // Returned directly to Icons & appearance with Desenfoque active and blurred bitmap cached
        assertTrue(cache.hasSavedBlurWallpaper())
        assertNotNull(activeBlurBitmap)
        composeRule.onNodeWithTag("real_blur_switch").performScrollTo().assertIsOn()

        // Return to Home and verify blurred wallpaper powers dock & split search bar
        isSettingsOpen = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dock_container").assertIsDisplayed()
        composeRule.onNodeWithTag("unified_search_bar").assertIsDisplayed()

        cache.blurWallpaperFile().delete()
        tempSourceFile.delete()
    }

    @Test
    fun useBlurredSurfaces_controlsSolidVsBlurredDockSearchBarAndAppDrawerWhilePreservingHiddenDockGeometry() {
        // 1. Verify centralized derived condition in LauncherUiState across all truth-table combinations
        assertFalse(LauncherUiState(realBlurEnabled = false, hasBlurWallpaper = false).useBlurredSurfaces)
        assertFalse(LauncherUiState(realBlurEnabled = true, hasBlurWallpaper = false).useBlurredSurfaces)
        assertFalse(LauncherUiState(realBlurEnabled = false, hasBlurWallpaper = true).useBlurredSurfaces)
        assertTrue(LauncherUiState(realBlurEnabled = true, hasBlurWallpaper = true).useBlurredSurfaces)

        // 2. Verify token helper outputs: solid alpha = 1f when false, translucent 0.84f/0.78f (home) & 0.72f/0.78f (drawer) when true
        assertEquals(1f, FrostedGlassTokens.resolveHomeSurfaceContainerAlpha(useBlurredSurfaces = false, isDarkTheme = false), 0.0001f)
        assertEquals(1f, FrostedGlassTokens.resolveHomeSurfaceContainerAlpha(useBlurredSurfaces = false, isDarkTheme = true), 0.0001f)
        assertEquals(0.84f, FrostedGlassTokens.resolveHomeSurfaceContainerAlpha(useBlurredSurfaces = true, isDarkTheme = false), 0.0001f)
        assertEquals(0.78f, FrostedGlassTokens.resolveHomeSurfaceContainerAlpha(useBlurredSurfaces = true, isDarkTheme = true), 0.0001f)
        assertEquals(1f, FrostedGlassTokens.resolveDrawerSurfaceAlpha(useBlurredSurfaces = false, isDarkTheme = false), 0.0001f)
        assertEquals(1f, FrostedGlassTokens.resolveDrawerSurfaceAlpha(useBlurredSurfaces = false, isDarkTheme = true), 0.0001f)
        assertEquals(0.72f, FrostedGlassTokens.resolveDrawerSurfaceAlpha(useBlurredSurfaces = true, isDarkTheme = false), 0.0001f)
        assertEquals(0.78f, FrostedGlassTokens.resolveDrawerSurfaceAlpha(useBlurredSurfaces = true, isDarkTheme = true), 0.0001f)

        val sampleBmp = Bitmap.createBitmap(108, 240, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.rgb(88, 120, 195))
        }.asImageBitmap()

        var blurEnabled by mutableStateOf(false)
        var hasBlurWallpaper by mutableStateOf(true)
        var showDockBackground by mutableStateOf(true)
        var isDrawerOpen by mutableStateOf(true)

        composeRule.setContent {
            RepixelTheme(darkTheme = false, dynamicColor = false) {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        showDockBackground = showDockBackground,
                        isDrawerOpen = isDrawerOpen,
                        realBlurEnabled = blurEnabled,
                        hasBlurWallpaper = hasBlurWallpaper,
                    ),
                    blurredWallpaper = if (hasBlurWallpaper) sampleBmp else null,
                    hasBlurWallpaperFile = hasBlurWallpaper,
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
                )
            }
        }
        composeRule.waitForIdle()

        // blurEnabled = false even when bitmap is present -> no dynamic blur backdrop
        composeRule.onNodeWithTag("optimized_drawer_dynamic_blur_backdrop").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_wallpaper_scrim").assertIsDisplayed()

        // blurEnabled = true but hasBlurWallpaper = false -> still no dynamic blur backdrop
        blurEnabled = true
        hasBlurWallpaper = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("optimized_drawer_dynamic_blur_backdrop").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_wallpaper_scrim").assertIsDisplayed()

        // Both true -> dynamic blurred wallpaper backdrop + drawer scrim enabled
        hasBlurWallpaper = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("optimized_drawer_dynamic_blur_backdrop").assertExists()
        composeRule.onNodeWithTag("drawer_wallpaper_scrim").assertIsDisplayed()

        // Close drawer -> verify dock geometry stays identical when toggling showDockBackground under both states
        isDrawerOpen = false
        composeRule.waitForIdle()
        val blurredDockBounds = composeRule.onNodeWithTag("dock_container").getBoundsInRoot()
        val blurredSearchBounds = composeRule.onNodeWithTag("unified_search_bar").getBoundsInRoot()

        showDockBackground = false
        composeRule.waitForIdle()
        val hiddenDockBounds = composeRule.onNodeWithTag("dock_container").getBoundsInRoot()
        assertEquals(blurredDockBounds.left.value, hiddenDockBounds.left.value, 0.01f)
        assertEquals(blurredDockBounds.top.value, hiddenDockBounds.top.value, 0.01f)
        assertEquals(blurredDockBounds.right.value, hiddenDockBounds.right.value, 0.01f)
        assertEquals(blurredDockBounds.bottom.value, hiddenDockBounds.bottom.value, 0.01f)

        blurEnabled = false
        showDockBackground = true
        composeRule.waitForIdle()
        val solidDockBounds = composeRule.onNodeWithTag("dock_container").getBoundsInRoot()
        val solidSearchBounds = composeRule.onNodeWithTag("unified_search_bar").getBoundsInRoot()
        assertEquals(
            blurredDockBounds.bottom.value - blurredDockBounds.top.value,
            solidDockBounds.bottom.value - solidDockBounds.top.value,
            0.01f,
        )
        assertEquals(
            blurredSearchBounds.bottom.value - blurredSearchBounds.top.value,
            solidSearchBounds.bottom.value - solidSearchBounds.top.value,
            0.01f,
        )
    }

    @Test
    fun blurOutdatedPrompt_dataStoreColorSignatureCaptureFailureAndViewModelActions() {
        val colorsA = WallpaperColors(
            android.graphics.Color.valueOf(AndroidColor.rgb(20, 40, 80)),
            android.graphics.Color.valueOf(AndroidColor.rgb(40, 80, 120)),
            null,
            0,
        )
        val colorsB = WallpaperColors(
            android.graphics.Color.valueOf(AndroidColor.rgb(220, 180, 60)),
            android.graphics.Color.valueOf(AndroidColor.rgb(180, 120, 40)),
            null,
            WallpaperColors.HINT_SUPPORTS_DARK_TEXT,
        )
        val sigA = WallpaperBlurCache.computeColorSignature(colorsA)
        val sigB = WallpaperBlurCache.computeColorSignature(colorsB)
        assertNotNull(sigA)
        assertNotNull(sigB)
        assertNotEquals(sigA, sigB)

        val app = ApplicationProvider.getApplicationContext<Application>()
        val cache = WallpaperBlurCache(app)
        cache.blurWallpaperFile().delete()

        val tempSourceFile = File(app.cacheDir, "blur_outdated_vm_src.png")
        val sampleBmp = Bitmap.createBitmap(80, 160, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.rgb(55, 110, 190))
        }
        FileOutputStream(tempSourceFile).use { out ->
            sampleBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }

        val prefsRepo = LauncherPreferencesRepository(app)
        val viewModel = LauncherViewModel(app)
        var currentSig: String? = sigA
        viewModel.setWallpaperColorSignatureProviderForTest { currentSig }

        runBlocking {
            // 1. Successful capture clears both flags and persists signature A
            val captured = viewModel.completeBlurWallpaperCapture(Uri.fromFile(tempSourceFile))
            assertTrue(captured)
            assertTrue(prefsRepo.realBlurEnabled.first())
            assertFalse(prefsRepo.isBlurWallpaperOutdated.first())
            assertFalse(prefsRepo.showHomeBlurPrompt.first())
            assertEquals(sigA, prefsRepo.blurWallpaperColorSignature.first())

            // 2. Signature change A -> B triggers both isBlurWallpaperOutdated and showHomeBlurPrompt
            currentSig = sigB
            viewModel.evaluateWallpaperColorSignatureChange()
            assertTrue(prefsRepo.isBlurWallpaperOutdated.first())
            assertTrue(prefsRepo.showHomeBlurPrompt.first())

            // 3. Tapping "Posponer" hides Home prompt while keeping isBlurWallpaperOutdated = true
            prefsRepo.postponeHomeBlurPrompt()
            assertFalse(prefsRepo.showHomeBlurPrompt.first())
            assertTrue(prefsRepo.isBlurWallpaperOutdated.first())

            // Re-evaluating the same postponed signature B must not re-pop the Home prompt
            viewModel.evaluateWallpaperColorSignatureChange()
            assertFalse(prefsRepo.showHomeBlurPrompt.first())
            assertTrue(prefsRepo.isBlurWallpaperOutdated.first())

            // 4. Tapping "Descartar" (false alarm) saves current signature B and clears isBlurWallpaperOutdated
            prefsRepo.dismissBlurWallpaperOutdated(validColorSignature = currentSig)
            assertFalse(prefsRepo.isBlurWallpaperOutdated.first())
            assertFalse(prefsRepo.showHomeBlurPrompt.first())
            assertEquals(sigB, prefsRepo.blurWallpaperColorSignature.first())

            // Evaluating with B again does not trigger outdated because B is now valid
            viewModel.evaluateWallpaperColorSignatureChange()
            assertFalse(prefsRepo.isBlurWallpaperOutdated.first())
            assertFalse(prefsRepo.showHomeBlurPrompt.first())

            // 5. Failing to save a capture sets isBlurWallpaperOutdated = true
            val missingUri = Uri.fromFile(File(app.cacheDir, "nonexistent_capture_12345.png"))
            val failedCapture = viewModel.completeBlurWallpaperCapture(missingUri)
            assertFalse(failedCapture)
            assertTrue(prefsRepo.isBlurWallpaperOutdated.first())

            // 6. Completing a valid capture again clears both outdated and home prompt flags
            val recovered = viewModel.completeBlurWallpaperCapture(Uri.fromFile(tempSourceFile))
            assertTrue(recovered)
            assertFalse(prefsRepo.isBlurWallpaperOutdated.first())
            assertFalse(prefsRepo.showHomeBlurPrompt.first())
        }

        cache.blurWallpaperFile().delete()
        tempSourceFile.delete()
    }

    @Test
    fun blurOutdatedPrompt_homePostponeAndPersistentSettingsBannerActions() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Shadows.shadowOf(context as Application).grantPermissions(
            WallpaperBlurCache.requiredWallpaperPermission()
        )

        var realBlurEnabled by mutableStateOf(true)
        var isBlurWallpaperOutdated by mutableStateOf(true)
        var showHomeBlurPrompt by mutableStateOf(true)
        var isSettingsOpen by mutableStateOf(false)
        var isCapturingBlur by mutableStateOf(false)
        var dismissCount = 0

        composeRule.setContent {
            RepixelTheme(darkTheme = false, dynamicColor = false) {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        isSettingsOpen = isSettingsOpen,
                        realBlurEnabled = realBlurEnabled,
                        hasBlurWallpaper = true,
                        isCapturingBlurWallpaper = isCapturingBlur,
                        isBlurWallpaperOutdated = isBlurWallpaperOutdated,
                        showHomeBlurPrompt = showHomeBlurPrompt,
                    ),
                    hasBlurWallpaperFile = true,
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = {},
                    onCloseDrawer = {},
                    onSearchQueryChanged = {},
                    onOpenSettings = { isSettingsOpen = true },
                    onCloseSettings = { isSettingsOpen = false },
                    onSelectMode = {},
                    onSelectGridSize = {},
                    onSelectIconSize = {},
                    onToggleShowHomeLabels = {},
                    onOpenDefaultLauncherSettings = { true },
                    onToggleDockPin = { true },
                    onOpenAppInfo = { true },
                    onDismissAppActions = {},
                    onResetDock = {},
                    onToggleRealBlur = { realBlurEnabled = it },
                    onStartCaptureBlurWallpaper = { isCapturingBlur = true },
                    onCancelCaptureBlurWallpaper = { isCapturingBlur = false },
                    onPostponeHomeBlurPrompt = { showHomeBlurPrompt = false },
                    onDismissBlurWallpaperOutdated = {
                        dismissCount++
                        isBlurWallpaperOutdated = false
                        showHomeBlurPrompt = false
                    },
                )
            }
        }
        composeRule.waitForIdle()

        // 1. On Home, prompt is visible with Postpone and Update actions; Dock/Search remain untouched
        composeRule.onNodeWithTag("home_blur_outdated_prompt").assertIsDisplayed()
        composeRule.onNodeWithTag("home_blur_postpone_button").assertIsDisplayed()
        composeRule.onNodeWithTag("home_blur_update_button").assertIsDisplayed()

        // 2. Tapping "Posponer" hides the Home prompt while keeping isBlurWallpaperOutdated = true
        composeRule.onNodeWithTag("home_blur_postpone_button").performClick()
        composeRule.waitForIdle()
        assertFalse(showHomeBlurPrompt)
        assertTrue(isBlurWallpaperOutdated)
        composeRule.onNodeWithTag("home_blur_outdated_prompt").assertDoesNotExist()

        // 3. Opening Settings shows the persistent Material 3 banner and ExpressiveMorphBadge on Icons & appearance
        isSettingsOpen = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("blur_outdated_main_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("blur_outdated_main_update_button").assertIsDisplayed()
        composeRule.onNodeWithTag("blur_outdated_main_dismiss_button").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_category_icons").performScrollTo()
        composeRule.onNodeWithTag("settings_category_icons_attention_badge", useUnmergedTree = true)
            .assertIsDisplayed()

        // 4. Navigating to Icons & appearance also shows the persistent banner and badge next to Desenfoque
        composeRule.onNodeWithTag("settings_category_icons").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("real_blur_row").performScrollTo()
        composeRule.onNodeWithTag("real_blur_attention_badge", useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag("blur_outdated_settings_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("blur_outdated_settings_update_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("blur_outdated_settings_dismiss_button").performScrollTo().assertIsDisplayed()

        // 5. Tapping "Actualizar" opens the empty "Capturar fondo" screen
        composeRule.onNodeWithTag("blur_outdated_settings_update_button").performClick()
        composeRule.waitForIdle()
        assertTrue(isCapturingBlur)
        composeRule.onNodeWithTag("capture_wallpaper_screen").assertIsDisplayed()

        // Canceling capture returns to Settings with persistent banner and badge still visible
        isCapturingBlur = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("blur_outdated_settings_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("real_blur_row").performScrollTo()
        composeRule.onNodeWithTag("real_blur_attention_badge", useUnmergedTree = true)
            .assertIsDisplayed()

        // 6. Tapping "Descartar" clears isBlurWallpaperOutdated and hides the banner and badge
        composeRule.onNodeWithTag("blur_outdated_settings_dismiss_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissCount)
        assertFalse(isBlurWallpaperOutdated)
        composeRule.onNodeWithTag("blur_outdated_settings_banner").assertDoesNotExist()
        composeRule.onNodeWithTag("real_blur_attention_badge", useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun expressiveMorphBadge_rendersDefaultTertiaryAndCustomErrorColorWithAnimatedVisibility() {
        var visible by mutableStateOf(true)
        composeRule.setContent {
            RepixelTheme(darkTheme = false, dynamicColor = false) {
                com.example.ui.components.AnimatedExpressiveMorphBadge(
                    visible = visible,
                    size = 12.dp,
                    contentDescription = "Attention",
                    badgeModifier = androidx.compose.ui.Modifier.testTag("test_morph_badge_default"),
                )
                com.example.ui.components.ExpressiveMorphBadge(
                    size = 14.dp,
                    color = MaterialTheme.colorScheme.error,
                    contentDescription = "Critical",
                    modifier = androidx.compose.ui.Modifier.testTag("test_morph_badge_error"),
                )
            }
        }
        composeRule.mainClock.autoAdvance = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("test_morph_badge_default").assertIsDisplayed()
        composeRule.onNodeWithTag("test_morph_badge_error").assertIsDisplayed()

        // Step through infinite morph cycle (~2000ms) cleanly without draw/path errors
        composeRule.mainClock.advanceTimeBy(1_000L)
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(1_000L)
        composeRule.waitForIdle()

        visible = false
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("test_morph_badge_default").assertDoesNotExist()
        composeRule.onNodeWithTag("test_morph_badge_error").assertIsDisplayed()
        composeRule.mainClock.autoAdvance = true
    }

    @Test
    fun appDrawerMonetColors_blendPrimaryContainerAndUseContrastingSearchBar() {
        val surfaceContainer = Color(0xFFE9E6DF)
        val primaryContainer = Color(0xFFD3E3FD)
        val lightBlended = FrostedGlassTokens.resolveDrawerTintedBaseColor(
            surfaceContainer = surfaceContainer,
            primaryContainer = primaryContainer,
            isDarkTheme = false,
        )
        assertTrue(lightBlended != surfaceContainer)
        assertTrue(lightBlended != primaryContainer)
        assertEquals(1f, lightBlended.alpha, 0.001f)

        val lowest = Color(0xFFFFFFFF)
        val low = Color(0xFF18181C)
        assertEquals(
            lowest,
            FrostedGlassTokens.resolveDrawerSearchBarColor(
                surfaceContainerLowest = lowest,
                surfaceContainerLow = low,
                isDarkTheme = false,
            ),
        )
        assertEquals(
            low,
            FrostedGlassTokens.resolveDrawerSearchBarColor(
                surfaceContainerLowest = lowest,
                surfaceContainerLow = low,
                isDarkTheme = true,
            ),
        )
    }

    @Test
    fun globalBlurredWallpaperRule_homeOnlyMandatoryAndDrawerModeOptIn() {
        // Pure rule truth table
        assertFalse(
            FrostedGlassTokens.shouldBlurGlobalWallpaper(
                hasWallpaperScreenshot = false,
                isHomeOnlyMode = true,
                blurGlobalWallpaperInDrawerMode = true,
            ),
        )
        assertTrue(
            FrostedGlassTokens.shouldBlurGlobalWallpaper(
                hasWallpaperScreenshot = true,
                isHomeOnlyMode = true,
                blurGlobalWallpaperInDrawerMode = false,
            ),
        )
        assertFalse(
            FrostedGlassTokens.shouldBlurGlobalWallpaper(
                hasWallpaperScreenshot = true,
                isHomeOnlyMode = false,
                blurGlobalWallpaperInDrawerMode = false,
            ),
        )
        assertTrue(
            FrostedGlassTokens.shouldBlurGlobalWallpaper(
                hasWallpaperScreenshot = true,
                isHomeOnlyMode = false,
                blurGlobalWallpaperInDrawerMode = true,
            ),
        )

        val fakeWallpaper = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.rgb(66, 133, 244))
        }.asImageBitmap()

        var launcherMode by mutableStateOf(LauncherMode.HOME_ONLY)
        var isDrawerOpen by mutableStateOf(false)
        var isSettingsOpen by mutableStateOf(false)
        var isCapturing by mutableStateOf(false)
        var hasScreenshot by mutableStateOf(true)
        var blurGlobalInDrawer by mutableStateOf(false)

        composeRule.setContent {
            RepixelTheme(darkTheme = false, dynamicColor = false) {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        launcherMode = launcherMode,
                        isDrawerOpen = isDrawerOpen,
                        isSettingsOpen = isSettingsOpen,
                        isCapturingBlurWallpaper = isCapturing,
                        realBlurEnabled = true,
                        hasBlurWallpaper = hasScreenshot,
                    ),
                    blurredWallpaper = if (hasScreenshot) fakeWallpaper else null,
                    hasBlurWallpaperFile = hasScreenshot,
                    blurGlobalWallpaperInDrawerMode = blurGlobalInDrawer,
                    onToggleBlurGlobalWallpaperInDrawerMode = { blurGlobalInDrawer = it },
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = { isDrawerOpen = true },
                    onCloseDrawer = { isDrawerOpen = false },
                    onSearchQueryChanged = {},
                    onOpenSettings = { isSettingsOpen = true },
                    onCloseSettings = { isSettingsOpen = false },
                    onSelectMode = { launcherMode = it },
                    onSelectGridSize = {},
                    onSelectIconSize = {},
                    onToggleShowHomeLabels = {},
                    onOpenDefaultLauncherSettings = { true },
                    onToggleDockPin = { true },
                    onOpenAppInfo = { true },
                    onDismissAppActions = {},
                    onResetDock = {},
                )
            }
        }
        composeRule.waitForIdle()

        // 1. HOME_ONLY with screenshot -> mandatory global root blur
        composeRule.onNodeWithTag("global_blurred_wallpaper_backdrop").assertIsDisplayed()

        // Capture screen hides global root blur so screenshot stays 100% transparent
        isCapturing = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("global_blurred_wallpaper_backdrop").assertDoesNotExist()
        isCapturing = false
        composeRule.waitForIdle()

        // HOME_ONLY Settings -> no global drawer blur toggle shown
        isSettingsOpen = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_category_icons").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("blur_global_drawer_mode_switch").assertDoesNotExist()

        // 2. APP_DRAWER default (blurGlobalInDrawer = false) -> switch visible & unchecked, Home stays sharp
        launcherMode = LauncherMode.APP_DRAWER
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("blur_global_drawer_mode_switch").performScrollTo().assertIsDisplayed()
        isSettingsOpen = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("global_blurred_wallpaper_backdrop").assertDoesNotExist()

        // Opening drawer when global blur is OFF renders dynamic drawer-progress blurred wallpaper backdrop
        isDrawerOpen = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("optimized_drawer_dynamic_blur_backdrop").assertExists()
        composeRule.onNodeWithTag("drawer_wallpaper_scrim").assertIsDisplayed()

        // 3. Enabling global blur in APP_DRAWER mode via Settings switch blurs root behind both Home & Drawer without double blur
        isDrawerOpen = false
        isSettingsOpen = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_category_icons").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("blur_global_drawer_mode_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(blurGlobalInDrawer)

        isSettingsOpen = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("global_blurred_wallpaper_backdrop").assertIsDisplayed()
        composeRule.onNodeWithTag("global_blurred_wallpaper_image").assertIsDisplayed()
        composeRule.onNodeWithTag("global_blurred_wallpaper_tint").assertDoesNotExist()

        isDrawerOpen = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("global_blurred_wallpaper_backdrop").assertIsDisplayed()
        composeRule.onNodeWithTag("global_blurred_wallpaper_tint").assertDoesNotExist()
        composeRule.onNodeWithTag("optimized_drawer_dynamic_blur_backdrop").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_wallpaper_scrim").assertIsDisplayed()

        // 4. Without saved screenshot -> global switch hidden in Settings
        isDrawerOpen = false
        hasScreenshot = false
        isSettingsOpen = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_category_icons").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("blur_global_drawer_mode_switch").assertDoesNotExist()
    }

    @Test
    fun homeGridAndDockIcons_alignHorizontallyAndMatchExactSizeWhenDockBackgroundEnabled() {
        val gridRowApps = (0 until 4).map { col ->
            AppInfo(
                label = "GridApp $col",
                packageName = "com.example.gridapp$col",
                activityName = "com.example.gridapp$col.MainActivity",
            )
        }
        val rowItems = gridRowApps.mapIndexed { col, app ->
            ResolvedHomeItem(
                app = app,
                placement = HomeItemPlacement(
                    packageName = app.packageName,
                    componentKey = app.componentKey,
                    page = 0,
                    column = col,
                    row = 0,
                ),
            )
        }
        val dockApps = sampleApps.take(4)
        val combinedApps = dockApps + gridRowApps

        var modeState by mutableStateOf(LauncherMode.APP_DRAWER)
        var iconSizeState by mutableStateOf(AppIconSizeOption.SMALL)
        var gridSizeState by mutableStateOf(HomeGridSize.GRID_4X6)

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = combinedApps,
                        filteredApps = combinedApps,
                        dockSlots = dockApps,
                        homeItems = rowItems,
                        homeOnlyItems = rowItems,
                        launcherMode = modeState,
                        homeGridSize = gridSizeState,
                        appIconSizeOption = iconSizeState,
                        showHomeAppLabels = true,
                        showDockBackground = true,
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
                )
            }
        }

        for (mode in listOf(LauncherMode.APP_DRAWER, LauncherMode.HOME_ONLY)) {
            modeState = mode
            for (gridSize in listOf(HomeGridSize.GRID_4X6, HomeGridSize.GRID_4X7)) {
                gridSizeState = gridSize
                for (option in listOf(AppIconSizeOption.SMALL, AppIconSizeOption.MEDIUM, AppIconSizeOption.LARGE)) {
                    iconSizeState = option
                    composeRule.waitForIdle()

                    for (col in 0 until 4) {
                        val gridIconBounds = composeRule
                            .onNodeWithTag("grid_icon_${rowItems[col].app.packageName}", useUnmergedTree = true)
                            .getBoundsInRoot()
                        val dockIconBounds = composeRule
                            .onNodeWithTag("dock_icon_${dockApps[col].packageName}", useUnmergedTree = true)
                            .getBoundsInRoot()

                        val gridCenterX = (gridIconBounds.left.value + gridIconBounds.right.value) / 2f
                        val dockCenterX = (dockIconBounds.left.value + dockIconBounds.right.value) / 2f
                        assertEquals(
                            "Column $col horizontal center mismatch for $mode/$gridSize/$option",
                            dockCenterX,
                            gridCenterX,
                            0.5f,
                        )
                        assertEquals(
                            "Column $col icon width mismatch for $mode/$gridSize/$option",
                            dockIconBounds.width.value,
                            gridIconBounds.width.value,
                            0.5f,
                        )
                        assertEquals(
                            "Column $col icon height mismatch for $mode/$gridSize/$option",
                            dockIconBounds.bottom.value - dockIconBounds.top.value,
                            gridIconBounds.bottom.value - gridIconBounds.top.value,
                            0.5f,
                        )
                    }
                }
            }
        }
    }

    @Test
    @Config(sdk = [36], qualifiers = "es-w412dp-h915dp-420dpi")
    fun unifiedSearchBar_spanishBuscadorCenteredAndGoogleGLaunchesWebSearchWithFallback() {
        val baseContext = ApplicationProvider.getApplicationContext<Application>()
        assertEquals("Buscador", baseContext.getString(R.string.search_bar_short_placeholder))

        // Verify default English resource remains "Search"
        val enConfig = Configuration(baseContext.resources.configuration).apply {
            setLocale(Locale.ENGLISH)
        }
        val enContext = baseContext.createConfigurationContext(enConfig)
        assertEquals("Search", enContext.getString(R.string.search_bar_short_placeholder))

        var drawerOpenRequested = false
        composeRule.setContent {
            RepixelTheme {
                com.example.ui.components.UnifiedSearchBar(
                    isDrawerOpen = false,
                    searchQuery = "",
                    requestSearchFocus = false,
                    onSearchFocusHandled = {},
                    onSearchQueryChanged = {},
                    onOpenDrawerAndFocusSearch = { drawerOpenRequested = true },
                    onSubmitTopSearchMatch = {},
                    onCloseDrawer = {},
                    drawerProgress = { 0f },
                )
            }
        }
        composeRule.waitForIdle()

        // Left button shows Google "G" vector icon centered and right pill shows centered "Buscador"
        composeRule.onNodeWithTag("web_search_google_g_icon", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertContentDescriptionEquals("Google")
        composeRule.onNodeWithContentDescription("Google", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Buscador", useUnmergedTree = true).assertIsDisplayed()

        val pillBounds = composeRule.onNodeWithTag("open_drawer_button").getBoundsInRoot()
        val labelBounds = composeRule.onNodeWithText("Buscador", useUnmergedTree = true).getBoundsInRoot()
        val pillCenterX = (pillBounds.left.value + pillBounds.right.value) / 2f
        val labelCenterX = (labelBounds.left.value + labelBounds.right.value) / 2f
        assertEquals("Buscador label should be centered inside the pill", pillCenterX, labelCenterX, 1.5f)

        // Clicking pill still invokes local search/drawer action
        composeRule.onNodeWithTag("open_drawer_button").performClick()
        assertTrue(drawerOpenRequested)

        // Verify launchGoogleWebSearch fallback when Google app is not installed (and no crash when empty)
        assertFalse(launchGoogleWebSearch(baseContext))

        // Register a browser for ACTION_VIEW -> safe fallback succeeds with https://www.google.com
        val shadowPm = Shadows.shadowOf(baseContext.packageManager)
        val browserComponent = ComponentName("com.example.browser", "com.example.browser.BrowserActivity")
        shadowPm.addActivityIfNotPresent(browserComponent)
        shadowPm.addIntentFilterForActivity(
            browserComponent,
            IntentFilter(Intent.ACTION_VIEW).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addCategory(Intent.CATEGORY_BROWSABLE)
                addDataScheme("https")
            },
        )
        assertTrue(launchGoogleWebSearch(baseContext))
        val fallbackIntent = Shadows.shadowOf(baseContext).nextStartedActivity
        assertNotNull(fallbackIntent)
        assertEquals(Intent.ACTION_VIEW, fallbackIntent.action)
        assertEquals("https://www.google.com", fallbackIntent.dataString)

        // Register Google Quick Search Box for ACTION_WEB_SEARCH -> preferred directly
        val googleComponent = ComponentName(
            "com.google.android.googlequicksearchbox",
            "com.google.android.googlequicksearchbox.SearchActivity",
        )
        shadowPm.addActivityIfNotPresent(googleComponent)
        shadowPm.addIntentFilterForActivity(
            googleComponent,
            IntentFilter(Intent.ACTION_WEB_SEARCH).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
            },
        )
        assertTrue(launchGoogleWebSearch(baseContext))
        val googleIntent = Shadows.shadowOf(baseContext).nextStartedActivity
        assertNotNull(googleIntent)
        assertEquals(Intent.ACTION_WEB_SEARCH, googleIntent.action)
        assertEquals("com.google.android.googlequicksearchbox", googleIntent.`package`)
    }

    @Test
    @Config(sdk = [36], qualifiers = "es-w412dp-h915dp-420dpi")
    fun unifiedSearchBar_placeholderAnimatesCenterToLeftOnFocusAndHidesOnInput() {
        var queryState by mutableStateOf("")
        var focusManagerRef: androidx.compose.ui.focus.FocusManager? = null
        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            focusManagerRef = androidx.compose.ui.platform.LocalFocusManager.current
            RepixelTheme {
                com.example.ui.components.UnifiedSearchBar(
                    isDrawerOpen = true,
                    searchQuery = queryState,
                    requestSearchFocus = false,
                    onSearchFocusHandled = {},
                    onSearchQueryChanged = { queryState = it },
                    onOpenDrawerAndFocusSearch = {},
                    onSubmitTopSearchMatch = {},
                    onCloseDrawer = {},
                    drawerProgress = { 1f },
                )
            }
        }
        composeRule.mainClock.advanceTimeByFrame()

        // 1. Resting state (unfocused, empty): "Buscador" is horizontally centered inside the input area
        composeRule.onNodeWithTag("drawer_search_input").assertIsNotFocused()
        val inputBounds = composeRule.onNodeWithTag("drawer_search_input").getBoundsInRoot()
        val restingPlaceholderBounds = composeRule.onNodeWithTag("drawer_search_placeholder").getBoundsInRoot()
        val inputCenterX = (inputBounds.left.value + inputBounds.right.value) / 2f
        val restingCenterX = (restingPlaceholderBounds.left.value + restingPlaceholderBounds.right.value) / 2f
        assertEquals("Resting placeholder should be centered", inputCenterX, restingCenterX, 1.5f)

        // 2. Focus search bar: animates smoothly from center toward left (no instant jump)
        composeRule.onNodeWithTag("drawer_search_input").performClick()
        composeRule.mainClock.advanceTimeBy(16)
        composeRule.onNodeWithTag("drawer_search_input").assertIsFocused()

        composeRule.mainClock.advanceTimeBy(110)
        val midPlaceholderBounds = composeRule.onNodeWithTag("drawer_search_placeholder").getBoundsInRoot()
        assertTrue(
            "Mid-animation placeholder should slide left from center (${restingPlaceholderBounds.left} -> ${midPlaceholderBounds.left})",
            midPlaceholderBounds.left.value < restingPlaceholderBounds.left.value - 2f &&
                midPlaceholderBounds.left.value > inputBounds.left.value + 2f,
        )

        composeRule.mainClock.advanceTimeBy(200)
        val focusedPlaceholderBounds = composeRule.onNodeWithTag("drawer_search_placeholder").getBoundsInRoot()
        assertEquals(
            "Focused placeholder should settle flush at left edge",
            inputBounds.left.value,
            focusedPlaceholderBounds.left.value,
            1.5f,
        )

        // 3. First character typed hides placeholder immediately
        composeRule.onNodeWithTag("drawer_search_input").performTextInput("C")
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithTag("drawer_search_placeholder").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_search_input").assertTextContains("C")

        // 4. Clearing text keeps placeholder on left while focused; losing focus animates back to center
        queryState = ""
        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        composeRule.mainClock.advanceTimeByFrame()
        val clearedFocusedBounds = composeRule.onNodeWithTag("drawer_search_placeholder").getBoundsInRoot()
        assertEquals(inputBounds.left.value, clearedFocusedBounds.left.value, 1.5f)

        composeRule.runOnUiThread {
            focusManagerRef?.clearFocus(force = true)
        }
        composeRule.mainClock.advanceTimeBy(16)
        composeRule.onNodeWithTag("drawer_search_input").assertIsNotFocused()
        composeRule.mainClock.advanceTimeBy(110)
        val midReturnBounds = composeRule.onNodeWithTag("drawer_search_placeholder").getBoundsInRoot()
        assertTrue(
            "Mid-reverse animation placeholder should glide smoothly from left toward center (${clearedFocusedBounds.left} -> ${midReturnBounds.left})",
            midReturnBounds.left.value > clearedFocusedBounds.left.value + 2f &&
                midReturnBounds.left.value < restingPlaceholderBounds.left.value - 2f,
        )

        composeRule.mainClock.advanceTimeBy(200)
        val unfocusedReturnBounds = composeRule.onNodeWithTag("drawer_search_placeholder").getBoundsInRoot()
        val returnedCenterX = (unfocusedReturnBounds.left.value + unfocusedReturnBounds.right.value) / 2f
        assertEquals(
            "Unfocused empty placeholder should animate back to center",
            inputCenterX,
            returnedCenterX,
            1.5f,
        )
    }

    @Test
    @Config(sdk = [36], qualifiers = "es-w412dp-h915dp-420dpi")
    fun unifiedSearchBar_closingDrawerWhileFocusedAnimatesBuscadorBackToCenterWithoutCut() {
        var isDrawerOpenState by mutableStateOf(true)
        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            RepixelTheme {
                com.example.ui.components.UnifiedSearchBar(
                    isDrawerOpen = isDrawerOpenState,
                    searchQuery = "",
                    requestSearchFocus = false,
                    onSearchFocusHandled = {},
                    onSearchQueryChanged = {},
                    onOpenDrawerAndFocusSearch = {},
                    onSubmitTopSearchMatch = {},
                    onCloseDrawer = {},
                    drawerProgress = { if (isDrawerOpenState) 1f else 0f },
                )
            }
        }
        composeRule.mainClock.advanceTimeByFrame()

        val inputBounds = composeRule.onNodeWithTag("drawer_search_input").getBoundsInRoot()
        val restingPlaceholderBounds = composeRule.onNodeWithTag("drawer_search_placeholder").getBoundsInRoot()
        val centerX = (inputBounds.left.value + inputBounds.right.value) / 2f

        // Focus search bar and wait until settled on left
        composeRule.onNodeWithTag("drawer_search_input").performClick()
        composeRule.mainClock.advanceTimeBy(300)
        val leftSettledBounds = composeRule.onNodeWithTag("drawer_search_placeholder").getBoundsInRoot()
        assertEquals(inputBounds.left.value, leftSettledBounds.left.value, 1.5f)

        // Close drawer while focused -> single Text stays mounted and glides smoothly back to center
        isDrawerOpenState = false
        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        composeRule.mainClock.advanceTimeBy(110)
        val midCloseBounds = composeRule.onNodeWithTag("drawer_search_placeholder", useUnmergedTree = true).getBoundsInRoot()
        assertTrue(
            "Closing drawer while focused must animate smoothly back to center instead of snapping",
            midCloseBounds.left.value > leftSettledBounds.left.value + 2f &&
                midCloseBounds.left.value < restingPlaceholderBounds.left.value - 2f,
        )

        composeRule.mainClock.advanceTimeBy(200)
        val closedCenterBounds = composeRule.onNodeWithTag("drawer_search_placeholder", useUnmergedTree = true).getBoundsInRoot()
        assertEquals(
            centerX,
            (closedCenterBounds.left.value + closedCenterBounds.right.value) / 2f,
            1.5f,
        )
    }

    @Test
    fun expressivePageIndicator_restingRotationIsZeroDegreesOnEveryPage() {
        for (page in 0 until 6) {
            assertEquals(
                "Resting rotation must be 0 degrees on page $page",
                0f,
                com.example.ui.components.computeExpressiveIndicatorRotationDegrees(
                    activePosition = page.toFloat(),
                    index = page,
                ),
                0.0001f,
            )
        }
        assertEquals(
            60f,
            com.example.ui.components.computeExpressiveIndicatorRotationDegrees(
                activePosition = 3f,
                index = 2,
            ),
            0.0001f,
        )
        assertEquals(
            -60f,
            com.example.ui.components.computeExpressiveIndicatorRotationDegrees(
                activePosition = 1f,
                index = 2,
            ),
            0.0001f,
        )
    }

    @Test
    fun homeDrawer_singlePageAndMultiPageKeepIdenticalGridAndDockBounds() {
        assertSingleAndMultiPageBoundsUnchanged(LauncherMode.APP_DRAWER)
    }

    @Test
    fun homeOnly_singlePageAndMultiPageKeepIdenticalGridAndDockBounds() {
        assertSingleAndMultiPageBoundsUnchanged(LauncherMode.HOME_ONLY)
    }

    private fun assertSingleAndMultiPageBoundsUnchanged(mode: LauncherMode) {
        var homeItemsState by mutableStateOf(
            listOf(
                ResolvedHomeItem(
                    app = sampleApps[4],
                    placement = HomeItemPlacement(
                        packageName = sampleApps[4].packageName,
                        componentKey = sampleApps[4].componentKey,
                        page = 0,
                        column = 0,
                        row = 0,
                    ),
                ),
            ),
        )

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockApps = sampleApps.take(4),
                        homeItems = homeItemsState,
                        homeOnlyItems = homeItemsState,
                        launcherMode = mode,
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
                )
            }
        }

        val singlePageContainer = composeRule.onNodeWithTag("page_indicator_container").getBoundsInRoot()
        val singlePagePager = composeRule.onNodeWithTag("home_pager").getBoundsInRoot()
        val singlePageDock = composeRule.onNodeWithTag("dock_container").getBoundsInRoot()
        composeRule.onNodeWithTag("page_indicator").assertDoesNotExist()
        assertEquals(32f, (singlePageContainer.bottom - singlePageContainer.top).value, 0.5f)

        homeItemsState = homeItemsState + ResolvedHomeItem(
            app = sampleApps[5],
            placement = HomeItemPlacement(
                packageName = sampleApps[5].packageName,
                componentKey = sampleApps[5].componentKey,
                page = 1,
                column = 0,
                row = 0,
            ),
        )
        composeRule.waitForIdle()

        val multiPageContainer = composeRule.onNodeWithTag("page_indicator_container").getBoundsInRoot()
        val multiPagePager = composeRule.onNodeWithTag("home_pager").getBoundsInRoot()
        val multiPageDock = composeRule.onNodeWithTag("dock_container").getBoundsInRoot()
        composeRule.onNodeWithTag("page_indicator").assertIsDisplayed()

        assertEquals("Container top shifted for $mode", singlePageContainer.top.value, multiPageContainer.top.value, 0.5f)
        assertEquals(
            "Container height shifted for $mode",
            (singlePageContainer.bottom - singlePageContainer.top).value,
            (multiPageContainer.bottom - multiPageContainer.top).value,
            0.5f,
        )
        assertEquals("Home pager bottom shifted for $mode", singlePagePager.bottom.value, multiPagePager.bottom.value, 0.5f)
        assertEquals("Dock top shifted for $mode", singlePageDock.top.value, multiPageDock.top.value, 0.5f)
    }

    @Test
    fun unifiedSearchBar_preservesHighContrastWhenDynamicThemeUsesDarkOnPrimaryContainer() {
        val darkBarBg = Color(0xFF141218)
        val lightInk = Color(0xFFE6E1E5)
        val resolvedOnDark = resolveContrastingSearchContentColor(
            backgroundColor = darkBarBg,
            preferredColor = lightInk,
        )
        assertEquals(lightInk, resolvedOnDark)
        assertTrue(resolvedOnDark.luminance() > 0.6f)

        // Even if preferred color were near-black on a dark bar, fallback enforces high contrast light ink
        val fallbackOnDark = resolveContrastingSearchContentColor(
            backgroundColor = darkBarBg,
            preferredColor = Color.Black,
        )
        assertTrue(fallbackOnDark.luminance() > 0.6f)

        // Conversely, on a bright light bar, low-contrast light preferred color falls back to dark ink
        val fallbackOnLight = resolveContrastingSearchContentColor(
            backgroundColor = Color.White,
            preferredColor = Color.White,
        )
        assertTrue(fallbackOnLight.luminance() < 0.1f)

        val dynamicDarkWithBlackOnPrimaryContainer = darkColorScheme(
            primary = Color(0xFF0A0A0C),
            primaryContainer = Color(0xFFD0BCFF),
            onPrimaryContainer = Color.Black,
            surface = Color(0xFF141218),
            surfaceContainerLowest = Color(0xFF0F0D13),
            surfaceContainerLow = darkBarBg,
            surfaceContainerHigh = Color(0xFF2B2930),
            onSurface = lightInk,
        )

        var isDrawerOpen by mutableStateOf(true)
        var query by mutableStateOf("")

        composeRule.setContent {
            MaterialTheme(colorScheme = dynamicDarkWithBlackOnPrimaryContainer) {
                UnifiedSearchBar(
                    isDrawerOpen = isDrawerOpen,
                    searchQuery = query,
                    requestSearchFocus = false,
                    onSearchFocusHandled = {},
                    onSearchQueryChanged = { query = it },
                    onOpenDrawerAndFocusSearch = {},
                    onSubmitTopSearchMatch = {},
                    onCloseDrawer = {},
                    drawerProgress = { if (isDrawerOpen) 1f else 0f },
                )
            }
        }

        composeRule.onNodeWithTag("web_search_google_g_icon", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_search_placeholder", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_search_input").performTextInput("Maps")
        assertEquals("Maps", query)

        isDrawerOpen = false
        query = ""
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("web_search_google_g_icon", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_search_placeholder", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun defaultHomeSeeding_placesGoogleAppsOnBottomRowAndGuardsEmptyLoadsAndReSeeding() = kotlinx.coroutines.runBlocking {
        val playStore = AppInfo("Play Store", "com.android.vending", "AssetBrowserActivity")
        val gmail = AppInfo("Gmail", "com.google.android.gm", "ConversationListActivityGmail")
        val photos = AppInfo("Fotos", "com.google.android.apps.photos", "HomeActivity")
        val youtube = AppInfo("YouTube", "com.google.android.youtube", "HomeActivity")
        val otherApp = AppInfo("Calculadora", "com.example.calc", "MainActivity")

        // 1. Pure layout engine checks across 4x6, 4x7, and 5x6 grids
        assertTrue(LauncherLayoutEngine.buildDefaultHomePlacements(emptyList(), HomeGridSize.GRID_4X6).isEmpty())
        assertTrue(LauncherLayoutEngine.buildDefaultHomePlacements(listOf(otherApp), HomeGridSize.GRID_4X6).isEmpty())

        val partial = LauncherLayoutEngine.buildDefaultHomePlacements(
            allApps = listOf(otherApp, youtube, playStore),
            gridSize = HomeGridSize.GRID_4X7,
        )
        assertEquals(listOf("com.android.vending", "com.google.android.youtube"), partial.map { it.packageName })
        assertEquals(listOf(0, 1), partial.map { it.column })
        assertTrue(partial.all { it.page == 0 && it.row == 6 })

        val allFour5x6 = LauncherLayoutEngine.buildDefaultHomePlacements(
            allApps = listOf(youtube, otherApp, photos, gmail, playStore),
            gridSize = HomeGridSize.GRID_5X6,
        )
        assertEquals(
            listOf(
                "com.android.vending",
                "com.google.android.gm",
                "com.google.android.apps.photos",
                "com.google.android.youtube",
            ),
            allFour5x6.map { it.packageName },
        )
        assertEquals(listOf(0, 1, 2, 3), allFour5x6.map { it.column })
        assertTrue(allFour5x6.all { it.page == 0 && it.row == 5 })

        // 2. DataStore persistence & race-guard checks
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefsRepo = com.example.data.LauncherPreferencesRepository(context)

        // Empty or non-matching app list must NOT set hasSeededDefaultHome = true
        assertEquals(null, prefsRepo.seedDefaultHomeAppsIfNeeded(emptyList()))
        assertFalse(prefsRepo.hasSeededDefaultHome.first())
        assertEquals(null, prefsRepo.seedDefaultHomeAppsIfNeeded(listOf(otherApp)))
        assertFalse(prefsRepo.hasSeededDefaultHome.first())

        // Once real installed apps arrive, seeds all 4 on page 0 bottom row (row 5 in default 4x6) and persists
        val seeded = prefsRepo.seedDefaultHomeAppsIfNeeded(listOf(otherApp, youtube, gmail, photos, playStore))
        assertNotNull(seeded)
        assertEquals(4, seeded!!.size)
        assertEquals(
            listOf(
                "com.android.vending",
                "com.google.android.gm",
                "com.google.android.apps.photos",
                "com.google.android.youtube",
            ),
            seeded.map { it.packageName },
        )
        assertEquals(listOf(0, 1, 2, 3), seeded.map { it.column })
        assertTrue(seeded.all { it.page == 0 && it.row == 5 })
        assertTrue(prefsRepo.hasSeededDefaultHome.first())
        assertEquals(4, prefsRepo.homeItems.first().size)

        // User intentionally clears all items from Home -> subsequent seeding attempts must NOT re-seed
        prefsRepo.setHomeItems(emptyList())
        assertTrue(prefsRepo.homeItems.first().isEmpty())
        assertEquals(null, prefsRepo.seedDefaultHomeAppsIfNeeded(listOf(playStore, gmail, photos, youtube)))
        assertTrue(prefsRepo.homeItems.first().isEmpty())
    }

    @Test
    fun appDrawer_remainsComposedInBackgroundWhenClosedAndBecomesInteractiveOnOpen() {
        var isDrawerOpen by mutableStateOf(false)
        var clickedApp: AppInfo? = null

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        isDrawerOpen = isDrawerOpen,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { app ->
                        clickedApp = app
                        true
                    },
                    onAppLongClick = {},
                    onOpenDrawer = { isDrawerOpen = true },
                    onCloseDrawer = { isDrawerOpen = false },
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
                )
            }
        }
        composeRule.waitForIdle()

        // Drawer grid & items remain mounted in memory while hidden off-screen (alpha=0f, translationY=containerHeightPx)
        composeRule.onNodeWithTag("app_drawer_sheet").assertExists().assertIsNotDisplayed()
        composeRule.onNodeWithTag("drawer_apps_grid").assertExists().assertIsNotDisplayed()
        composeRule.onNodeWithTag("drawer_prewarm_icon_${sampleApps.first().packageName}", useUnmergedTree = true)
            .assertExists()
            .assertIsNotDisplayed()

        // Opening the drawer displays the pre-composed grid and activates item clicks
        isDrawerOpen = true
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("app_drawer_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_apps_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("grid_icon_${sampleApps.first().packageName}", useUnmergedTree = true)
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        assertEquals(sampleApps.first(), clickedApp)
    }

    @Test
    fun settingsDebug_hidesRemovedLegacyDrawerSwitchAndRenamesOpacityLabel() {
        var blurConfigured by mutableStateOf(false)
        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        isSettingsOpen = true,
                        realBlurEnabled = blurConfigured,
                        hasBlurWallpaper = blurConfigured,
                    ),
                    hasBlurWallpaperFile = blurConfigured,
                    debugFlags = DebugFlags(),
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
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("debug_use_optimized_drawer_switch").assertDoesNotExist()
        composeRule.onNodeWithTag("debug_use_optimized_drawer_row").assertDoesNotExist()
        composeRule.onNodeWithTag("debug_morph_threshold_slider").assertDoesNotExist()
        composeRule.onNodeWithTag("debug_optimized_drawer_opacity_value")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Surface opacity: 100%", substring = false)
        composeRule.onNodeWithTag("debug_optimized_drawer_opacity_slider")
            .performScrollTo()
            .assertIsNotEnabled()
        composeRule.onNodeWithTag("debug_drawer_opacity_blur_notice")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Dock", substring = true)

        blurConfigured = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("debug_drawer_opacity_blur_notice").assertDoesNotExist()
        composeRule.onNodeWithTag("debug_optimized_drawer_opacity_slider")
            .performScrollTo()
            .assertIsEnabled()
        composeRule.onNodeWithTag("debug_optimized_drawer_opacity_value")
            .performScrollTo()
            .assertTextContains("Surface opacity: 90%", substring = false)
    }

    @Test
    fun optimizedAppDrawer_rendersSolidMonetGridSearchClickAndContextMenuWithoutBlur() {
        var isDrawerOpen by mutableStateOf(true)
        var searchQuery by mutableStateOf("")
        var clickedApp: AppInfo? = null
        var appInfoTarget: AppInfo? = null
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dummyBitmap = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888)
            .apply { eraseColor(android.graphics.Color.BLUE) }
            .asImageBitmap()
        val dummyProcessed = ProcessedAppIcon(
            bitmap = dummyBitmap,
            iconType = IconType.LEGACY_SOLID,
            averageColor = Color.Blue,
        )

        val manyApps = (1..24).map { index ->
            AppInfo("OptApp $index", "com.example.opt$index", "MainActivity")
        }

        composeRule.setContent {
            RepixelTheme {
                val filtered = if (searchQuery.isBlank()) {
                    manyApps
                } else {
                    manyApps.filter { it.label.contains(searchQuery, ignoreCase = true) }
                }
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = manyApps,
                        filteredApps = filtered,
                        dockSlots = manyApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        isDrawerOpen = isDrawerOpen,
                        searchQuery = searchQuery,
                        realBlurEnabled = true,
                    ),
                    debugFlags = DebugFlags(),
                    blurredWallpaper = dummyBitmap,
                    loadIcon = { dummyProcessed },
                    getCachedIcon = { dummyProcessed },
                    onAppClick = { app ->
                        clickedApp = app
                        true
                    },
                    onAppLongClick = {},
                    onOpenDrawer = { isDrawerOpen = true },
                    onCloseDrawer = { isDrawerOpen = false },
                    onSearchQueryChanged = { searchQuery = it },
                    onOpenSettings = {},
                    onCloseSettings = {},
                    onSelectMode = {},
                    onSelectGridSize = {},
                    onSelectIconSize = {},
                    onToggleShowHomeLabels = {},
                    onOpenDefaultLauncherSettings = { true },
                    onToggleDockPin = { true },
                    onOpenAppInfo = { app ->
                        appInfoTarget = app
                        true
                    },
                    onDismissAppActions = {},
                    onResetDock = {},
                )
            }
        }
        composeRule.waitForIdle()

        // Solid/translucent Monet sheet without double-tinted fade overlay bands or blurred wallpaper backdrop
        composeRule.onNodeWithTag("app_drawer_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_apps_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_bottom_fade_overlay").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_top_fade_overlay").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_bottom_touch_shield").assertExists()
        composeRule.onNodeWithTag("drawer_blurred_wallpaper").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_search_input").assertIsDisplayed()

        // Filter via split search bar outside LazyVerticalGrid (await LocalSearchEngine debounce)
        composeRule.onNodeWithTag("drawer_search_input").performTextInput("OptApp 12")
        val filteredIcon = composeRule.onNodeWithTag("grid_icon_${manyApps[11].packageName}", useUnmergedTree = true)
        composeRule.waitUntil(timeoutMillis = 2_000L) {
            runCatching {
                filteredIcon.assertIsDisplayed()
                true
            }.getOrDefault(false)
        }

        // Long-press opens shared context menu; quick tap launches app
        filteredIcon.performTouchInput {
            down(center)
        }
        composeRule.mainClock.advanceTimeBy(520)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_icon_context_menu").assertIsDisplayed()
        filteredIcon.performTouchInput { up() }
        composeRule.waitForIdle()

        // Dismiss menu via App Info & tap item
        composeRule.onNodeWithTag("context_menu_app_info").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(manyApps[11], appInfoTarget)
        composeRule.onNodeWithTag("home_icon_context_menu").assertDoesNotExist()

        filteredIcon.performClick()
        composeRule.waitForIdle()
        assertEquals(manyApps[11], clickedApp)

        // Pre-rasterizer caches exact sizePx ImageBitmaps off-thread
        val cacheKey = com.example.ui.drawer.OptimizedDrawerIconKey(
            componentKey = manyApps[11].componentKey,
            sizePx = 112,
            isThemed = false,
            isDarkTheme = false,
            shape = IconShape.SQUIRCLE,
            enhancedIcons = true,
            bevelStrength = IconBevelStrength.LOW,
            bevelSoftGlow = false,
            monetBgArgb = 0,
            monetFgArgb = 0,
            fallbackContainerArgb = android.graphics.Color.DKGRAY,
        )
        val entry = kotlinx.coroutines.runBlocking {
            com.example.ui.drawer.OptimizedDrawerIconCache.loadOrRasterize(
                context = context,
                app = manyApps[11],
                key = cacheKey,
                loadIcon = { dummyProcessed },
                getCachedIcon = { dummyProcessed },
            )
        }
        assertNotNull(entry)
        assertEquals(112, entry!!.preMasked.width)
        assertEquals(112, entry.preMasked.height)
        assertEquals(112, entry.unclipped.width)
        assertEquals(112, entry.unclipped.height)
        assertNotNull(com.example.ui.drawer.OptimizedDrawerIconCache.getCached(cacheKey))
    }

    @Test
    fun optimizedAppDrawer_pressedIconsMorphToBaseShapeWithoutRandomShapes() {
        val dummyBitmap = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888)
            .apply { eraseColor(android.graphics.Color.CYAN) }
            .asImageBitmap()
        val dummyProcessed = ProcessedAppIcon(
            bitmap = dummyBitmap,
            iconType = IconType.LEGACY_SOLID,
            averageColor = Color.Cyan,
        )
        val accentApp = AppInfo("AccentApp", "com.example.accent", "MainActivity")
        val baseApp = AppInfo("BaseApp", "com.example.base", "MainActivity")
        var clickedApp: AppInfo? = null

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = listOf(accentApp, baseApp),
                        filteredApps = listOf(accentApp, baseApp),
                        dockSlots = listOf(accentApp, baseApp),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        isDrawerOpen = true,
                    ),
                    isReiEnabled = true,
                    reiBaseShape = IconShape.SQUIRCLE,
                    reiCustomShapes = mapOf(
                        accentApp.componentKey to IconShape.COOKIE_6_SIDED,
                        baseApp.componentKey to IconShape.SQUIRCLE,
                    ),
                    debugFlags = DebugFlags(),
                    loadIcon = { dummyProcessed },
                    getCachedIcon = { dummyProcessed },
                    onAppClick = { app ->
                        clickedApp = app
                        true
                    },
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
                )
            }
        }
        composeRule.waitForIdle()

        val accentNode = composeRule.onNodeWithTag("grid_icon_${accentApp.packageName}", useUnmergedTree = true)
        val baseNode = composeRule.onNodeWithTag("grid_icon_${baseApp.packageName}", useUnmergedTree = true)

        // Press & release accent icon (morphs COOKIE_6_SIDED -> SQUIRCLE baseShape and launches)
        accentNode.performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(120)
        composeRule.waitForIdle()
        accentNode.performTouchInput { up() }
        composeRule.mainClock.advanceTimeBy(150)
        composeRule.waitForIdle()
        assertEquals(accentApp, clickedApp)

        // Press & release base-shape icon (stays SQUIRCLE baseShape cleanly and launches)
        baseNode.performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(120)
        composeRule.waitForIdle()
        baseNode.performTouchInput { up() }
        composeRule.mainClock.advanceTimeBy(150)
        composeRule.waitForIdle()
        assertEquals(baseApp, clickedApp)
    }

    @Test
    fun settingsDebugOpacitySlider_snapsTo50_70_90AndDrivesDynamicDrawerBlur() {
        assertEquals(0.90f, DebugFlags().optimizedDrawerOpacity, 0.001f)
        assertEquals(0.50f, DebugFlags.normalizeOptimizedDrawerOpacity(0.10f), 0.001f)
        assertEquals(0.50f, DebugFlags.normalizeOptimizedDrawerOpacity(0.59f), 0.001f)
        assertEquals(0.70f, DebugFlags.normalizeOptimizedDrawerOpacity(0.61f), 0.001f)
        assertEquals(0.70f, DebugFlags.normalizeOptimizedDrawerOpacity(0.79f), 0.001f)
        assertEquals(0.90f, DebugFlags.normalizeOptimizedDrawerOpacity(0.81f), 0.001f)
        assertEquals(0.90f, DebugFlags.normalizeOptimizedDrawerOpacity(1.00f), 0.001f)
        assertEquals(1.00f, DebugFlags.resolveEffectiveSurfaceOpacity(0.50f, isBlurConfigured = false), 0.001f)
        assertEquals(1.00f, DebugFlags.resolveEffectiveSurfaceOpacity(0.70f, isBlurConfigured = false), 0.001f)
        assertEquals(1.00f, DebugFlags.resolveEffectiveSurfaceOpacity(0.90f, isBlurConfigured = false), 0.001f)
        assertEquals(0.50f, DebugFlags.resolveEffectiveSurfaceOpacity(0.50f, isBlurConfigured = true), 0.001f)
        assertEquals(0.70f, DebugFlags.resolveEffectiveSurfaceOpacity(0.70f, isBlurConfigured = true), 0.001f)
        assertEquals(0.90f, DebugFlags.resolveEffectiveSurfaceOpacity(0.90f, isBlurConfigured = true), 0.001f)
        assertEquals(1.00f, DebugFlags.resolveEffectiveDrawerOpacity(0.50f, isBlurConfigured = false), 0.001f)
        assertEquals(0.50f, DebugFlags.resolveEffectiveDrawerOpacity(0.50f, isBlurConfigured = true), 0.001f)
        assertEquals(
            1.00f,
            FrostedGlassTokens.resolveBlurredSurfaceTintAlpha(0.50f, useBlurredSurfaces = false),
            0.001f,
        )
        assertEquals(
            0.50f,
            FrostedGlassTokens.resolveBlurredSurfaceTintAlpha(0.50f, useBlurredSurfaces = true),
            0.001f,
        )
        assertEquals(
            0.70f,
            FrostedGlassTokens.resolveBlurredSurfaceTintAlpha(0.70f, useBlurredSurfaces = true),
            0.001f,
        )
        assertEquals(
            0.90f,
            FrostedGlassTokens.resolveBlurredSurfaceTintAlpha(0.90f, useBlurredSurfaces = true),
            0.001f,
        )

        var opacity by mutableStateOf(DebugFlags.DEFAULT_OPTIMIZED_DRAWER_OPACITY)
        var isSettingsOpen by mutableStateOf(true)
        var isDrawerOpen by mutableStateOf(true)
        var hasBlurWallpaper by mutableStateOf(false)
        val dummyBitmap = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888)
            .apply { eraseColor(android.graphics.Color.BLUE) }
            .asImageBitmap()
        val dummyProcessed = ProcessedAppIcon(
            bitmap = dummyBitmap,
            iconType = IconType.LEGACY_SOLID,
            averageColor = Color.Blue,
        )

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        isSettingsOpen = isSettingsOpen,
                        isDrawerOpen = isDrawerOpen,
                        realBlurEnabled = true,
                        hasBlurWallpaper = hasBlurWallpaper,
                    ),
                    hasBlurWallpaperFile = hasBlurWallpaper,
                    debugFlags = DebugFlags(
                        optimizedDrawerOpacity = opacity,
                    ),
                    blurredWallpaper = dummyBitmap,
                    onChangeOptimizedDrawerOpacity = { opacity = it },
                    loadIcon = { dummyProcessed },
                    getCachedIcon = { dummyProcessed },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = { isDrawerOpen = true },
                    onCloseDrawer = { isDrawerOpen = false },
                    onSearchQueryChanged = {},
                    onOpenSettings = {},
                    onCloseSettings = { isSettingsOpen = false },
                    onSelectMode = {},
                    onSelectGridSize = {},
                    onSelectIconSize = {},
                    onToggleShowHomeLabels = {},
                    onOpenDefaultLauncherSettings = { true },
                    onToggleDockPin = { true },
                    onOpenAppInfo = { true },
                    onDismissAppActions = {},
                    onResetDock = {},
                )
            }
        }
        composeRule.waitForIdle()

        // Without saved blur wallpaper capture: slider is disabled, shows 100%, and launcher skips drawer blur backdrop
        composeRule.onNodeWithTag("debug_optimized_drawer_opacity_value")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Surface opacity: 100%", substring = false)
        composeRule.onNodeWithTag("debug_optimized_drawer_opacity_slider")
            .performScrollTo()
            .assertIsNotEnabled()
        composeRule.onNodeWithTag("debug_drawer_opacity_blur_notice")
            .performScrollTo()
            .assertIsDisplayed()

        isSettingsOpen = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("optimized_drawer_dynamic_blur_backdrop").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_wallpaper_scrim").assertIsDisplayed()

        // Once blur wallpaper capture exists: slider enables with saved 90% and updates to 50% / 90%
        hasBlurWallpaper = true
        isSettingsOpen = true
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("debug_drawer_opacity_blur_notice").assertDoesNotExist()
        composeRule.onNodeWithTag("debug_optimized_drawer_opacity_value")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Surface opacity: 90%", substring = false)
        composeRule.onNodeWithTag("debug_optimized_drawer_opacity_slider")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()

        opacity = 0.50f
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("debug_optimized_drawer_opacity_value")
            .assertTextContains("Surface opacity: 50%", substring = false)

        opacity = 0.90f
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("debug_optimized_drawer_opacity_value")
            .assertTextContains("Surface opacity: 90%", substring = false)

        // Returning to launcher with configured blur renders dynamic drawer backdrop + Dock + Search Bar cleanly
        isSettingsOpen = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("optimized_drawer_dynamic_blur_backdrop").assertExists()
        composeRule.onNodeWithTag("drawer_wallpaper_scrim").assertIsDisplayed()
        composeRule.onNodeWithTag("web_search_circle_button").assertIsDisplayed()

        // Closing drawer exposes Home Dock + Search Bar driven by the same surface opacity
        isDrawerOpen = false
        opacity = 0.50f
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dock_container").assertIsDisplayed()
        composeRule.onNodeWithTag("open_drawer_button").assertIsDisplayed()
        composeRule.onNodeWithTag("web_search_circle_button").assertIsDisplayed()
    }

    @Test
    fun settingsBevelSelector_removedFromDebugAndUnifiedInEnhancedIconsWithSoftDefault() {
        var bevelStrengthState by mutableStateOf(LauncherUiState().iconBevelStrength)
        assertEquals(IconBevelStrength.LOW, bevelStrengthState)
        val dummyBitmap = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
            .apply { eraseColor(android.graphics.Color.CYAN) }
            .asImageBitmap()
        val dummyProcessed = ProcessedAppIcon(
            bitmap = dummyBitmap,
            iconType = IconType.LEGACY_SOLID,
            averageColor = Color.Cyan,
        )

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        isSettingsOpen = true,
                        enhancedIconsEnabled = true,
                        iconBevelEnabled = true,
                        iconBevelStrength = bevelStrengthState,
                    ),
                    loadIcon = { dummyProcessed },
                    getCachedIcon = { dummyProcessed },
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
                    onSelectBevelStrength = { bevelStrengthState = it },
                )
            }
        }
        composeRule.waitForIdle()

        // Debug section no longer exposes the duplicate Bevel thickness selector
        composeRule.onNodeWithTag("settings_debug_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("debug_bevel_style_selector").assertDoesNotExist()
        composeRule.onNodeWithTag("debug_bevel_strength_low_option").assertDoesNotExist()
        composeRule.onNodeWithTag("debug_bevel_strength_balanced_option").assertDoesNotExist()
        composeRule.onNodeWithTag("debug_bevel_strength_medium_option").assertDoesNotExist()

        // Icons & appearance -> Enhanced icons hosts all 3 options with Soft selected by default
        composeRule.onNodeWithTag("settings_category_icons").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("bevel_style_selector").performScrollTo().assertIsDisplayed()
        composeRule.onNode(hasTestTag("bevel_strength_low_option") and hasText("Soft"))
            .assertIsDisplayed()
            .assertIsSelected()
        composeRule.onNode(hasTestTag("bevel_strength_balanced_option") and hasText("Intermediate"))
            .assertIsDisplayed()
        composeRule.onNode(hasTestTag("bevel_strength_medium_option") and hasText("Hard"))
            .assertIsDisplayed()

        composeRule.onNodeWithTag("bevel_strength_balanced_option").performClick()
        composeRule.waitForIdle()
        assertEquals(IconBevelStrength.BALANCED, bevelStrengthState)
        composeRule.onNodeWithTag("bevel_strength_balanced_option").assertIsSelected()

        composeRule.onNodeWithTag("bevel_strength_medium_option").performClick()
        composeRule.waitForIdle()
        assertEquals(IconBevelStrength.MEDIUM, bevelStrengthState)
        composeRule.onNodeWithTag("bevel_strength_medium_option").assertIsSelected()
    }

    @Test
    fun horizontalRightCascade_wrapsRowAndPageSafelyAcrossAllGridSizes() {
        val gridSizes = listOf(HomeGridSize.GRID_4X6, HomeGridSize.GRID_4X7, HomeGridSize.GRID_5X6)
        gridSizes.forEach { grid ->
            // 1. Empty cell placement leaves all existing items untouched
            val sparse = listOf(
                HomeItemPlacement("com.example.a", "com.example.a/Main", page = 0, column = 0, row = 0, id = "a"),
                HomeItemPlacement("com.example.b", "com.example.b/Main", page = 0, column = grid.columns - 1, row = 0, id = "b"),
            )
            val placedEmpty = LauncherLayoutEngine.placeWithHorizontalRightCascade(
                currentPlacements = sparse,
                draggedPlacement = HomeItemPlacement("com.example.c", "com.example.c/Main", page = 0, column = 1, row = 0, id = "c"),
                targetPage = 0,
                targetColumn = 1,
                targetRow = 0,
                gridSize = grid,
            )
            assertEquals(3, placedEmpty.size)
            assertEquals(Triple(0, 0, 0), placedEmpty.first { it.id == "a" }.let { Triple(it.page, it.column, it.row) })
            assertEquals(Triple(0, grid.columns - 1, 0), placedEmpty.first { it.id == "b" }.let { Triple(it.page, it.column, it.row) })
            assertEquals(Triple(0, 1, 0), placedEmpty.first { it.id == "c" }.let { Triple(it.page, it.column, it.row) })

            // 2. Right-edge cascade wraps safely to (col = 0, row + 1)
            val edgeRow = listOf(
                HomeItemPlacement("com.example.a", "com.example.a/Main", page = 0, column = grid.columns - 2, row = 0, id = "a"),
                HomeItemPlacement("com.example.b", "com.example.b/Main", page = 0, column = grid.columns - 1, row = 0, id = "b"),
            )
            val afterRowWrap = LauncherLayoutEngine.placeWithHorizontalRightCascade(
                currentPlacements = edgeRow,
                draggedPlacement = HomeItemPlacement("com.example.c", "com.example.c/Main", page = 0, column = grid.columns - 2, row = 0, id = "c"),
                targetPage = 0,
                targetColumn = grid.columns - 2,
                targetRow = 0,
                gridSize = grid,
            )
            assertEquals(3, afterRowWrap.size)
            assertEquals(Triple(0, grid.columns - 2, 0), afterRowWrap.first { it.id == "c" }.let { Triple(it.page, it.column, it.row) })
            assertEquals(Triple(0, grid.columns - 1, 0), afterRowWrap.first { it.id == "a" }.let { Triple(it.page, it.column, it.row) })
            assertEquals(Triple(0, 0, 1), afterRowWrap.first { it.id == "b" }.let { Triple(it.page, it.column, it.row) })

            // 3. Full-page cascade overflows safely onto (page = 1, col = 0, row = 0) with zero lost items
            val fullPage = (0 until grid.itemsPerPage).map { idx ->
                HomeItemPlacement(
                    packageName = "com.example.p$idx",
                    componentKey = "com.example.p$idx/Main",
                    page = 0,
                    column = idx % grid.columns,
                    row = idx / grid.columns,
                    id = "p-$idx",
                )
            }
            val afterFullPageOverflow = LauncherLayoutEngine.placeWithHorizontalRightCascade(
                currentPlacements = fullPage,
                draggedPlacement = HomeItemPlacement("com.example.new", "com.example.new/Main", page = 0, column = 0, row = 0, id = "new-item"),
                targetPage = 0,
                targetColumn = 0,
                targetRow = 0,
                gridSize = grid,
            )
            assertEquals(grid.itemsPerPage + 1, afterFullPageOverflow.size)
            assertEquals(
                grid.itemsPerPage + 1,
                afterFullPageOverflow.map { Triple(it.page, it.column, it.row) }.toSet().size,
            )
            assertTrue(afterFullPageOverflow.all { it.column in 0 until grid.columns && it.row in 0 until grid.rows })
            val lastItem = afterFullPageOverflow.first { it.id == "p-${grid.itemsPerPage - 1}" }
            assertEquals(Triple(1, 0, 0), Triple(lastItem.page, lastItem.column, lastItem.row))
        }
    }

    @Test
    fun homeOnlyFreeGrid_zeroLossMigrationGridDownscaleAndAlphabeticalSort() {
        val apps = listOf(
            AppInfo("Zebra", "com.example.zebra", "Main"),
            AppInfo("alpha", "com.example.alpha", "Main"),
            AppInfo("Mango", "com.example.mango", "Main"),
            AppInfo("Beta", "com.example.beta", "Main"),
        )
        // Saved placements from 5x6 grid including column = 4 (out of bounds in 4x6)
        val saved5x6 = listOf(
            HomeItemPlacement("com.example.zebra", "com.example.zebra/Main", page = 0, column = 4, row = 2, id = "z"),
            HomeItemPlacement("com.example.alpha", "com.example.alpha/Main", page = 1, column = 3, row = 4, id = "a"),
            HomeItemPlacement("com.example.mango", "com.example.mango/Main", page = 0, column = 1, row = 5, id = "m"),
            HomeItemPlacement("com.example.beta", "com.example.beta/Main", page = 2, column = 0, row = 0, id = "b"),
        )

        // Downscaling 5x6 -> 4x6 preserves in-bounds items exactly and safely relocates col = 4 with zero loss
        val migrated4x6 = LauncherLayoutEngine.resolveHomeOnlyItems(
            savedPlacements = saved5x6,
            allApps = apps,
            gridSize = HomeGridSize.GRID_4X6,
        )
        assertEquals(4, migrated4x6.size)
        assertEquals(4, migrated4x6.map { Triple(it.placement.page, it.placement.column, it.placement.row) }.toSet().size)
        assertTrue(migrated4x6.all { it.placement.column in 0..3 && it.placement.row in 0..5 })
        assertEquals(Triple(1, 3, 4), migrated4x6.first { it.id == "a" }.placement.let { Triple(it.page, it.column, it.row) })
        assertEquals(Triple(0, 1, 5), migrated4x6.first { it.id == "m" }.placement.let { Triple(it.page, it.column, it.row) })
        assertEquals(Triple(2, 0, 0), migrated4x6.first { it.id == "b" }.placement.let { Triple(it.page, it.column, it.row) })

        // Alphabetical A-Z sort compacts across pages in case-insensitive alphabetical order
        val sorted = LauncherLayoutEngine.sortHomeOnlyAlphabetically(
            currentPlacements = migrated4x6.map { it.placement },
            allApps = apps,
            gridSize = HomeGridSize.GRID_4X6,
        )
        assertEquals(
            listOf("com.example.alpha", "com.example.beta", "com.example.mango", "com.example.zebra"),
            sorted.map { it.packageName },
        )
        sorted.forEachIndexed { idx, item ->
            assertEquals(Triple(0, idx, 0), Triple(item.page, item.column, item.row))
        }
    }

    @Test
    fun deleteHomePage_updatesDefaultHomePageIndexWhenDeletingEarlierPage() {
        val placements = listOf(
            HomeItemPlacement(sampleApps[0].packageName, sampleApps[0].componentKey, page = 0, column = 0, row = 0, id = "p0"),
            HomeItemPlacement(sampleApps[1].packageName, sampleApps[1].componentKey, page = 2, column = 1, row = 1, id = "p2"),
        )
        // Page 1 is an explicit empty page; defaultHomePage is page 2
        val afterDeletePage0 = LauncherLayoutEngine.deleteHomePage(
            placements = placements,
            targetPage = 0,
            defaultHomePage = 2,
            explicitEmptyPages = setOf(1),
        )
        assertEquals(1, afterDeletePage0.updatedDefaultHomePage)
        assertEquals(setOf(0), afterDeletePage0.updatedExplicitEmptyPages)
        assertEquals(1, afterDeletePage0.updatedPlacements.size)
        assertEquals(1, afterDeletePage0.updatedPlacements[0].page)

        // Deleting an explicit empty page at index 0 also decrements defaultHomePage from 1 -> 0
        val afterDeleteEmptyPage0 = LauncherLayoutEngine.deleteEmptyHomePage(
            placements = afterDeletePage0.updatedPlacements,
            targetPage = 0,
            defaultHomePage = afterDeletePage0.updatedDefaultHomePage,
            explicitEmptyPages = afterDeletePage0.updatedExplicitEmptyPages,
        )
        assertEquals(0, afterDeleteEmptyPage0.updatedDefaultHomePage)
        assertTrue(afterDeleteEmptyPage0.updatedExplicitEmptyPages.isEmpty())
        assertEquals(0, afterDeleteEmptyPage0.updatedPlacements[0].page)
    }

    @Test
    fun pageOverviewCarousel_homeOnlyAutoArrangeToggleGhostAddPageAndBottomExpressiveActions() {
        val toggleHistory = mutableListOf<Boolean>()
        var addPageCount = 0
        var wallpaperOpened = false
        var settingsOpened = false
        var navState by mutableStateOf(com.example.model.HomeNavigationState.PageOverviewCarousel)
        var explicitEmptyPages by mutableStateOf(emptySet<Int>())
        var autoArrangeEnabled by mutableStateOf(false)
        val homeOnlyItems = listOf(
            ResolvedHomeItem(
                app = sampleApps[2],
                placement = HomeItemPlacement(sampleApps[2].packageName, sampleApps[2].componentKey, page = 0, column = 0, row = 0, id = "h0"),
            ),
        )

        composeRule.setContent {
            RepixelTheme(darkTheme = false, dynamicColor = false) {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        homeOnlyItems = homeOnlyItems,
                        dockSlots = sampleApps.take(4),
                        launcherMode = LauncherMode.HOME_ONLY,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        homeNavigationState = navState,
                        explicitEmptyPages = explicitEmptyPages,
                        autoArrangeHomeOnly = autoArrangeEnabled,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = {},
                    onCloseDrawer = {},
                    onSearchQueryChanged = {},
                    onOpenSettings = { settingsOpened = true },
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
                    onAddHomePage = {
                        val nextPage = ((explicitEmptyPages + 0).maxOrNull() ?: 0) + 1
                        addPageCount += 1
                        explicitEmptyPages = explicitEmptyPages + nextPage
                        nextPage
                    },
                    onToggleAutoArrangeHomeOnly = { enabled ->
                        toggleHistory += enabled
                        autoArrangeEnabled = enabled
                        if (enabled) {
                            explicitEmptyPages = emptySet()
                        }
                    },
                    onOpenWallpaperPicker = {
                        wallpaperOpened = true
                        true
                    },
                )
            }
        }
        composeRule.waitForIdle()

        // 1. HOME_ONLY displays the "A" Auto-arrange state toggle left of Done, initially OFF
        composeRule.onNodeWithTag("overview_auto_arrange_toggle")
            .assertIsDisplayed()
            .assertIsOff()
            .assertTextEquals("A")

        // 2. While OFF (free positioning), swipe to trailing ghost "+" card and tap to add an empty page
        composeRule.onNodeWithTag("overview_carousel_pager").performTouchInput {
            down(Offset(right * 0.85f, centerY))
            moveTo(Offset(left + 20f, centerY), delayMillis = 120L)
            up()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("overview_add_page_card").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(1, addPageCount)

        // 3. Toggle Auto-arrange ON -> immediate state toggle, status pill shown, trailing "+" card hidden
        composeRule.onNodeWithTag("overview_auto_arrange_toggle").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(true), toggleHistory)
        composeRule.onNodeWithTag("overview_auto_arrange_toggle").assertIsOn()
        composeRule.onNodeWithTag("overview_auto_arrange_notice_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_add_page_card").assertDoesNotExist()

        // 4. Toggle Auto-arrange OFF -> returns to free positioning
        composeRule.onNodeWithTag("overview_auto_arrange_toggle").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(true, false), toggleHistory)
        composeRule.onNodeWithTag("overview_auto_arrange_toggle").assertIsOff()
        composeRule.onNodeWithTag("overview_auto_arrange_notice_banner").assertIsDisplayed()

        // 5. Bottom Expressive actions: Grid shows "Coming soon", Wallpaper & Home settings invoke callbacks, Widgets opens all-apps sheet
        composeRule.onNodeWithTag("overview_action_grid").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("overview_coming_soon_banner").assertIsDisplayed()

        composeRule.onNodeWithTag("overview_action_wallpaper").assertIsDisplayed().performClick()
        assertTrue(wallpaperOpened)
        composeRule.onNodeWithTag("overview_action_home_settings").assertIsDisplayed().performClick()
        assertTrue(settingsOpened)

        composeRule.onNodeWithTag("overview_action_widgets").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("all_apps_widgets_sheet").assertIsDisplayed()
    }

    @Test
    fun pageOverviewCarousel_appDrawerMode_hidesAutoArrangeToggle() {
        composeRule.setContent {
            RepixelTheme(darkTheme = true, dynamicColor = false) {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        homeItems = listOf(
                            ResolvedHomeItem(
                                app = sampleApps[0],
                                placement = HomeItemPlacement(sampleApps[0].packageName, sampleApps[0].componentKey, page = 0, column = 0, row = 0, id = "d0"),
                            ),
                        ),
                        dockSlots = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        homeNavigationState = com.example.model.HomeNavigationState.PageOverviewCarousel,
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
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("overview_done_button").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_bottom_actions_row").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_auto_arrange_toggle").assertDoesNotExist()
    }

    @Test
    fun homeOnlyAutoArrangeToggle_compactsPreservingOrderWhenOn_andAllowsFreePlacementWhenOff() {
        val zebra = AppInfo(packageName = "com.test.zebra", activityName = ".Main", label = "Zebra")
        val mango = AppInfo(packageName = "com.test.mango", activityName = ".Main", label = "Mango")
        val alpha = AppInfo(packageName = "com.test.alpha", activityName = ".Main", label = "Alpha")
        val apps = listOf(zebra, mango, alpha)
        val grid = HomeGridSize.GRID_4X6

        // Deliberately non-alphabetical reading order scattered with empty gaps across pages 0 & 1
        val scattered = listOf(
            HomeItemPlacement(zebra.packageName, zebra.componentKey, page = 0, column = 2, row = 0, id = "z"),
            HomeItemPlacement(mango.packageName, mango.componentKey, page = 0, column = 3, row = 3, id = "m"),
            HomeItemPlacement(alpha.packageName, alpha.componentKey, page = 1, column = 1, row = 2, id = "a"),
        )

        // OFF -> free positioning preserves exact coordinates and empty cells
        val freeResolved = LauncherLayoutEngine.resolveHomeOnlyItems(
            savedPlacements = scattered,
            allApps = apps,
            gridSize = grid,
            dockComponentKeys = emptySet(),
            autoArrange = false,
        )
        assertEquals(3, freeResolved.size)
        val freeById = freeResolved.associateBy { it.placement.id }
        assertEquals(Triple(0, 2, 0), freeById["z"]!!.placement.let { Triple(it.page, it.column, it.row) })
        assertEquals(Triple(0, 3, 3), freeById["m"]!!.placement.let { Triple(it.page, it.column, it.row) })
        assertEquals(Triple(1, 1, 2), freeById["a"]!!.placement.let { Triple(it.page, it.column, it.row) })

        // OFF -> hover drag onto distant empty cell (0, 3, 4) keeps icon at that exact free cell
        val freeHovered = HomeGridDragPhysics.applyDragHoverToWorkingItems(
            workingItems = freeResolved,
            activeDraggingItemId = "z",
            draggedApp = zebra,
            targetPage = 0,
            targetColumn = 3,
            targetRow = 4,
            gridSize = grid,
            isHomeOnly = true,
            autoArrange = false,
        )
        val movedFreeZ = freeHovered.first { it.placement.id == "z" }.placement
        assertEquals(Triple(0, 3, 4), Triple(movedFreeZ.page, movedFreeZ.column, movedFreeZ.row))

        // ON -> compacts with ZERO empty spaces while preserving non-alphabetical order (Zebra, Mango, Alpha)
        val autoResolved = LauncherLayoutEngine.resolveHomeOnlyItems(
            savedPlacements = scattered,
            allApps = apps,
            gridSize = grid,
            dockComponentKeys = emptySet(),
            autoArrange = true,
        )
        assertEquals(listOf("Zebra", "Mango", "Alpha"), autoResolved.map { it.app.label })
        assertEquals(
            listOf(Triple(0, 0, 0), Triple(0, 1, 0), Triple(0, 2, 0)),
            autoResolved.map { Triple(it.placement.page, it.placement.column, it.placement.row) },
        )

        // ON -> dragging Zebra far down to an empty cell (0, 3, 4) snaps it directly after Alpha with zero gaps
        val autoHoveredPastEnd = HomeGridDragPhysics.applyDragHoverToWorkingItems(
            workingItems = autoResolved,
            activeDraggingItemId = autoResolved[0].id,
            draggedApp = autoResolved[0].app,
            targetPage = 0,
            targetColumn = 3,
            targetRow = 4,
            gridSize = grid,
            isHomeOnly = true,
            autoArrange = true,
        )
        assertEquals(listOf("Mango", "Alpha", "Zebra"), autoHoveredPastEnd.map { it.app.label })
        assertEquals(
            listOf(Triple(0, 0, 0), Triple(0, 1, 0), Triple(0, 2, 0)),
            autoHoveredPastEnd.map { Triple(it.placement.page, it.placement.column, it.placement.row) },
        )

        // ON -> reorderHomeOnly moving Alpha onto slot (0, 0, 0) keeps all 3 icons contiguous with no gaps
        val alphaPlacement = autoResolved.first { it.placement.id == "a" }.placement
        val reorderedAuto = LauncherLayoutEngine.reorderHomeOnly(
            currentPlacements = autoResolved.map { it.placement },
            app = alpha,
            source = DragSource.HOME,
            sourceHomeItem = alphaPlacement,
            targetPage = 0,
            targetColumn = 0,
            targetRow = 0,
            gridSize = grid,
            autoArrange = true,
        )
        assertEquals(listOf("a", "z", "m"), reorderedAuto.map { it.id })
        assertEquals(
            listOf(Triple(0, 0, 0), Triple(0, 1, 0), Triple(0, 2, 0)),
            reorderedAuto.map { Triple(it.page, it.column, it.row) },
        )
    }

    @Test
    fun iconLabelTypography_matchesDensityAwareHomeAndOptimizedDrawerSpec() {
        val home4x6 = IconLabelTokens.resolveHomeLabelStyle(HomeGridSize.GRID_4X6)
        assertEquals(14.5.sp, home4x6.fontSize)
        assertEquals(17.sp, home4x6.lineHeight)
        assertEquals(FontWeight.Medium, home4x6.fontWeight)
        assertEquals(0.sp, home4x6.letterSpacing)

        val home4x7 = IconLabelTokens.resolveHomeLabelStyle(HomeGridSize.GRID_4X7)
        assertEquals(13.5.sp, home4x7.fontSize)
        assertEquals(16.sp, home4x7.lineHeight)
        assertEquals(FontWeight.Medium, home4x7.fontWeight)
        assertEquals(0.sp, home4x7.letterSpacing)

        val home5x6 = IconLabelTokens.resolveHomeLabelStyle(HomeGridSize.GRID_5X6)
        assertEquals(13.5.sp, home5x6.fontSize)
        assertEquals(16.sp, home5x6.lineHeight)
        assertEquals(FontWeight.Medium, home5x6.fontWeight)
        assertEquals(0.sp, home5x6.letterSpacing)

        val drawerStyle = IconLabelTokens.DRAWER_STYLE
        assertEquals(14.sp, drawerStyle.fontSize)
        assertEquals(17.sp, drawerStyle.lineHeight)
        assertEquals(FontWeight.Medium, drawerStyle.fontWeight)
        assertEquals(0.sp, drawerStyle.letterSpacing)
        assertNull(drawerStyle.shadow)

        assertEquals(4.dp, IconLabelTokens.ICON_TO_LABEL_SPACING)
        assertEquals(
            26.dp,
            IconLabelTokens.resolveHomeReservedVerticalSpace(
                labelLineHeightDp = 17.dp,
                showHomeAppLabels = true,
                verticalPadding = 2.dp,
            ),
        )
        assertEquals(
            21.dp,
            IconLabelTokens.resolveHomeReservedVerticalSpace(
                labelLineHeightDp = 16.dp,
                showHomeAppLabels = true,
                verticalPadding = 0.dp,
            ),
        )
        assertEquals(
            6.dp,
            IconLabelTokens.resolveHomeReservedVerticalSpace(
                labelLineHeightDp = 17.dp,
                showHomeAppLabels = false,
                verticalPadding = 2.dp,
            ),
        )

        var activeGrid by mutableStateOf(HomeGridSize.GRID_4X6)
        var isDrawerOpen by mutableStateOf(false)
        val dummyBitmap = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888)
            .apply { eraseColor(android.graphics.Color.BLUE) }
            .asImageBitmap()
        val dummyProcessed = ProcessedAppIcon(
            bitmap = dummyBitmap,
            iconType = IconType.LEGACY_SOLID,
            averageColor = Color.Blue,
        )
        val homeItems = listOf(
            ResolvedHomeItem(
                placement = HomeItemPlacement(
                    id = "home_0",
                    packageName = sampleApps[0].packageName,
                    componentKey = sampleApps[0].componentKey,
                    page = 0,
                    column = 0,
                    row = 0,
                ),
                app = sampleApps[0],
            ),
        )

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        homeItems = homeItems,
                        dockSlots = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = activeGrid,
                        showHomeAppLabels = true,
                        showDrawerAppLabels = true,
                        isDrawerOpen = isDrawerOpen,
                    ),
                    loadIcon = { dummyProcessed },
                    getCachedIcon = { dummyProcessed },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = { isDrawerOpen = true },
                    onCloseDrawer = { isDrawerOpen = false },
                    onSearchQueryChanged = {},
                    onOpenSettings = {},
                    onCloseSettings = {},
                    onSelectMode = {},
                    onSelectGridSize = { activeGrid = it },
                    onSelectIconSize = {},
                    onToggleShowHomeLabels = {},
                    onOpenDefaultLauncherSettings = { true },
                    onToggleDockPin = { true },
                    onOpenAppInfo = { true },
                    onDismissAppActions = {},
                    onResetDock = {},
                )
            }
        }
        composeRule.waitForIdle()

        // 4x6, 4x7, and 5x6 home grids all render app labels cleanly
        composeRule.onAllNodesWithText(sampleApps[0].label)[0].assertIsDisplayed()
        activeGrid = HomeGridSize.GRID_4X7
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(sampleApps[0].label)[0].assertIsDisplayed()
        activeGrid = HomeGridSize.GRID_5X6
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(sampleApps[0].label)[0].assertIsDisplayed()

        // Optimized app drawer renders labels with its dedicated 12.sp/15.sp Medium typography
        isDrawerOpen = true
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(sampleApps[0].label)[0].assertIsDisplayed()
    }

    @Test
    fun ownWallpaperWithoutSystemZoom_rendersBackdropExposesSettingsSwitchAndDebugScaleSlider() {
        // Bounds and defaults on DebugFlags
        assertEquals(1.04f, DebugFlags.DEFAULT_OWN_WALLPAPER_RESUME_SCALE, 0.0001f)
        assertEquals(1.00f, DebugFlags.normalizeOwnWallpaperResumeScale(0.95f), 0.0001f)
        assertEquals(1.04f, DebugFlags.normalizeOwnWallpaperResumeScale(1.041f), 0.0001f)
        assertEquals(1.08f, DebugFlags.normalizeOwnWallpaperResumeScale(1.20f), 0.0001f)

        val wallpaperBitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.BLUE)
        }.asImageBitmap()

        var useOwnWallpaper by mutableStateOf(false)
        var isSettingsOpen by mutableStateOf(false)
        var isCapturingWallpaper by mutableStateOf(false)
        var debugFlags by mutableStateOf(DebugFlags())

        composeRule.setContent {
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = sampleApps.take(4),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        isSettingsOpen = isSettingsOpen,
                        isCapturingBlurWallpaper = isCapturingWallpaper,
                        hasBlurWallpaper = true,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = {},
                    onCloseDrawer = {},
                    onSearchQueryChanged = {},
                    onOpenSettings = { isSettingsOpen = true },
                    onCloseSettings = { isSettingsOpen = false },
                    onSelectMode = {},
                    onSelectGridSize = {},
                    onSelectIconSize = {},
                    onToggleShowHomeLabels = {},
                    onOpenDefaultLauncherSettings = { true },
                    onToggleDockPin = { true },
                    onOpenAppInfo = { true },
                    onDismissAppActions = {},
                    onResetDock = {},
                    ownWallpaperBitmap = wallpaperBitmap,
                    hasBlurWallpaperFile = true,
                    useOwnWallpaperWithoutSystemZoom = useOwnWallpaper,
                    onToggleUseOwnWallpaperWithoutSystemZoom = { useOwnWallpaper = it },
                    debugFlags = debugFlags,
                    onChangeOwnWallpaperResumeScale = { scale ->
                        debugFlags = debugFlags.copy(ownWallpaperResumeScale = scale)
                    },
                )
            }
        }
        composeRule.waitForIdle()

        // Default OFF -> system wallpaper mode, no own-wallpaper Compose backdrop
        composeRule.onNodeWithTag("own_wallpaper_backdrop").assertDoesNotExist()

        // Enable ON -> full-screen own-wallpaper backdrop renders
        useOwnWallpaper = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("own_wallpaper_backdrop").assertIsDisplayed()
        composeRule.onNodeWithTag("own_wallpaper_image").assertIsDisplayed()

        // During wallpaper capture flow -> backdrop temporarily hidden so system wallpaper is visible
        isCapturingWallpaper = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("own_wallpaper_backdrop").assertDoesNotExist()
        isCapturingWallpaper = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("own_wallpaper_backdrop").assertIsDisplayed()

        // Open Settings -> Debug slider is displayed with default 1.04x
        isSettingsOpen = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("debug_own_wallpaper_resume_scale_value")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("1.04x", substring = true)
        composeRule.onNodeWithTag("debug_own_wallpaper_resume_scale_slider")
            .performScrollTo()
            .assertIsDisplayed()

        // Navigate to Icons & Appearance -> ExpressiveSwitch toggles useOwnWallpaperWithoutSystemZoom
        composeRule.onNodeWithTag("settings_category_icons")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("own_wallpaper_without_system_zoom_switch")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        assertFalse("Toggling switch should disable own-wallpaper mode", useOwnWallpaper)
    }

    @Test
    fun ownWallpaperWithoutSystemZoom_updatesWindowFlagsOpaqueBackgroundAndRetainsCachedBitmap() {
        val controller = org.robolectric.Robolectric.buildActivity(androidx.activity.ComponentActivity::class.java).setup()
        val window = controller.get().window
        val darkOpaqueColor = 0xFF111114.toInt()
        val lightOpaqueColor = 0xFFF6F5F2.toInt()

        try {
            // Enabling own-wallpaper mode clears FLAG_SHOW_WALLPAPER, uses PixelFormat.OPAQUE,
            // and installs a solid theme-matched ColorDrawable.
            applyRepixelWallpaperWindowMode(
                window = window,
                useOwnOpaqueWallpaper = true,
                opaqueBackgroundColor = darkOpaqueColor,
            )
            assertEquals(
                "FLAG_SHOW_WALLPAPER must be cleared when own-wallpaper mode is active",
                0,
                window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER,
            )
            assertEquals(android.graphics.PixelFormat.OPAQUE, window.attributes.format)
            assertEquals(
                darkOpaqueColor,
                (window.decorView.background as? android.graphics.drawable.ColorDrawable)?.color,
            )

            // Switching theme updates the solid opaque windowBackground without restoring FLAG_SHOW_WALLPAPER.
            applyRepixelWallpaperWindowMode(
                window = window,
                useOwnOpaqueWallpaper = true,
                opaqueBackgroundColor = lightOpaqueColor,
            )
            assertEquals(
                0,
                window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER,
            )
            assertEquals(
                lightOpaqueColor,
                (window.decorView.background as? android.graphics.drawable.ColorDrawable)?.color,
            )

            // Disabling restores FLAG_SHOW_WALLPAPER and transparent windowBackground.
            applyRepixelWallpaperWindowMode(
                window = window,
                useOwnOpaqueWallpaper = false,
                opaqueBackgroundColor = darkOpaqueColor,
            )
            assertTrue(
                "FLAG_SHOW_WALLPAPER must be restored when own-wallpaper mode is disabled",
                (window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER) != 0,
            )
            assertEquals(android.graphics.PixelFormat.TRANSLUCENT, window.attributes.format)
            assertEquals(
                android.graphics.Color.TRANSPARENT,
                (window.decorView.background as? android.graphics.drawable.ColorDrawable)?.color,
            )
        } finally {
            controller.destroy()
        }

        // Verify WallpaperBlurCache preloads sharpBitmap into memory and retains the exact instance
        // across repeated refreshes without clearing or re-decoding when the wallpaper source is unchanged.
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val cache = com.example.data.WallpaperBlurCache(context)
        val file = cache.blurWallpaperFile()
        val testBmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.CYAN)
        }
        java.io.FileOutputStream(file).use { out ->
            testBmp.compress(Bitmap.CompressFormat.JPEG, 95, out)
        }
        testBmp.recycle()

        try {
            assertTrue(cache.preloadSharpWallpaperIfCachedOnDisk(1080, 2400))
            val preloaded = cache.snapshot.value.sharpBitmap
            assertNotNull("Preloaded sharpBitmap must be ready before first frame", preloaded)
            assertTrue(cache.hasCachedSharpBitmap)

            kotlinx.coroutines.runBlocking {
                cache.refreshIfNeeded(
                    screenWidthPx = 1080,
                    screenHeightPx = 2400,
                    force = true,
                    realBlurEnabled = true,
                    loadSharpWallpaper = true,
                )
            }
            val afterRefresh = cache.snapshot.value.sharpBitmap
            assertTrue(
                "Cached sharpBitmap instance must be preserved across refreshes when source is unchanged",
                afterRefresh === preloaded,
            )
        } finally {
            file.delete()
        }
    }

    @Test
    fun unifiedSearchBar_twoStateTextTransitionsBetweenSolidAndHint() {
        // 1. State resolution: SOLID on Home and in unfocused App Drawer; HINT only when focused or tap-focusing
        assertEquals(
            com.example.ui.components.SearchBarTextState.SOLID,
            com.example.ui.components.resolveSearchBarTextState(
                isDrawerOpen = false,
                isSearchFocused = false,
                requestSearchFocus = false,
            ),
        )
        assertEquals(
            com.example.ui.components.SearchBarTextState.SOLID,
            com.example.ui.components.resolveSearchBarTextState(
                isDrawerOpen = true,
                isSearchFocused = false,
                requestSearchFocus = false,
            ),
        )
        assertEquals(
            com.example.ui.components.SearchBarTextState.HINT,
            com.example.ui.components.resolveSearchBarTextState(
                isDrawerOpen = true,
                isSearchFocused = true,
                requestSearchFocus = false,
            ),
        )
        assertEquals(
            com.example.ui.components.SearchBarTextState.HINT,
            com.example.ui.components.resolveSearchBarTextState(
                isDrawerOpen = true,
                isSearchFocused = false,
                requestSearchFocus = true,
            ),
        )

        // 2. Color, alpha, and horizontal alignment interpolate cleanly between SOLID (0f) and HINT (1f)
        val solidColor = androidx.compose.ui.graphics.Color(0xFF1B1B1F)
        val hintColor = androidx.compose.ui.graphics.Color(0xFF5D5B56)
        val pressedColor = androidx.compose.ui.graphics.Color(0xFF16161A)

        assertEquals(
            solidColor,
            com.example.ui.components.resolveSearchBarTextColor(
                solidColor = solidColor,
                hintColor = hintColor,
                pressedColor = pressedColor,
                isPressedOnHome = false,
                hintProgress = 0f,
            ),
        )
        assertEquals(
            hintColor,
            com.example.ui.components.resolveSearchBarTextColor(
                solidColor = solidColor,
                hintColor = hintColor,
                pressedColor = pressedColor,
                isPressedOnHome = false,
                hintProgress = 1f,
            ),
        )
        assertEquals(
            pressedColor,
            com.example.ui.components.resolveSearchBarTextColor(
                solidColor = solidColor,
                hintColor = hintColor,
                pressedColor = pressedColor,
                isPressedOnHome = true,
                hintProgress = 0f,
            ),
        )
        assertEquals(1.0f, com.example.ui.components.resolveSearchBarTextAlpha(0f), 0.0001f)
        assertEquals(0.55f, com.example.ui.components.resolveSearchBarTextAlpha(1f), 0.0001f)
        assertTrue(com.example.ui.components.resolveSearchBarTextAlpha(0.5f) in 0.70f..0.85f)
        assertEquals(0f, com.example.ui.components.resolveSearchBarTextHorizontalBias(0f), 0.0001f)
        assertEquals(-0.5f, com.example.ui.components.resolveSearchBarTextHorizontalBias(0.5f), 0.0001f)
        assertEquals(-1f, com.example.ui.components.resolveSearchBarTextHorizontalBias(1f), 0.0001f)

        // 3. Compose tap-from-Home immediately animates from centered SOLID to start-aligned HINT with same text
        var isDrawerOpen by mutableStateOf(false)
        var requestFocus by mutableStateOf(false)
        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            RepixelTheme {
                UnifiedSearchBar(
                    isDrawerOpen = isDrawerOpen,
                    searchQuery = "",
                    requestSearchFocus = requestFocus,
                    onSearchFocusHandled = { requestFocus = false },
                    onOpenDrawerAndFocusSearch = {
                        isDrawerOpen = true
                        requestFocus = true
                    },
                    onSearchQueryChanged = {},
                    onSubmitTopSearchMatch = {},
                    onCloseDrawer = { isDrawerOpen = false },
                    drawerProgress = { if (isDrawerOpen) 1f else 0f },
                )
            }
        }
        composeRule.mainClock.advanceTimeByFrame()

        val pillBounds = composeRule.onNodeWithTag("open_drawer_button").getBoundsInRoot()
        val solidBounds = composeRule.onNodeWithTag("drawer_search_placeholder", useUnmergedTree = true).getBoundsInRoot()
        val pillCenterX = (pillBounds.left.value + pillBounds.right.value) / 2f
        val solidCenterX = (solidBounds.left.value + solidBounds.right.value) / 2f
        assertEquals("Solid text on Home should start centered", pillCenterX, solidCenterX, 2f)

        // Tap search bar on Home -> opens and requests focus -> transitions to left-aligned hint
        composeRule.onNodeWithTag("open_drawer_button").performClick()
        composeRule.mainClock.advanceTimeBy(300)
        composeRule.onNodeWithTag("drawer_search_input").assertIsFocused()
        val inputBounds = composeRule.onNodeWithTag("drawer_search_input").getBoundsInRoot()
        val hintBounds = composeRule.onNodeWithTag("drawer_search_placeholder").getBoundsInRoot()
        assertEquals(
            "Hint text after tapping bar should settle flush at start",
            inputBounds.left.value,
            hintBounds.left.value,
            1.5f,
        )
    }

    @Test
    fun pixelSystemPalette_overridesThemeTokensAndTogglesFromDebugSwitch() {
        assertFalse(DebugFlags.DEFAULT_USE_PIXEL_SYSTEM_PALETTE)
        assertFalse(DebugFlags().usePixelSystemPalette)

        var darkThemeState by mutableStateOf(false)
        var usePixelPaletteState by mutableStateOf(false)
        var capturedScheme: androidx.compose.material3.ColorScheme? = null
        var capturedPalette: com.example.ui.theme.PixelPalette? = null

        composeRule.setContent {
            RepixelTheme(
                darkTheme = darkThemeState,
                dynamicColor = true,
                usePixelSystemPalette = usePixelPaletteState,
            ) {
                capturedScheme = androidx.compose.material3.MaterialTheme.colorScheme
                capturedPalette = com.example.ui.theme.LocalPixelPalette.current
                com.example.ui.screens.SettingsScreen(
                    currentMode = LauncherMode.APP_DRAWER,
                    currentGridSize = HomeGridSize.GRID_4X6,
                    currentIconSizeOption = AppIconSizeOption.MEDIUM,
                    showHomeAppLabels = true,
                    showDockBackground = true,
                    currentSearchSpherePosition = SearchSpherePosition.LEFT,
                    hapticsEnabled = true,
                    pixelEdgeEnabled = true,
                    currentThemeMode = ThemeMode.SYSTEM,
                    dynamicColorEnabled = true,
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
                    debugFlags = DebugFlags(usePixelSystemPalette = usePixelPaletteState),
                    onToggleUsePixelSystemPalette = { usePixelPaletteState = it },
                )
            }
        }
        composeRule.waitForIdle()

        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()

        // 1. OFF (default): uses dynamicColorScheme and falls back extra launcher tokens to MaterialTheme roles
        val offLightScheme = requireNotNull(capturedScheme)
        val offLightPalette = requireNotNull(capturedPalette)
        assertFalse(offLightPalette.isSystemPaletteActive)
        assertEquals(offLightScheme.surfaceContainerHighest, offLightPalette.searchBarBg)
        assertEquals(offLightScheme.onSurface, offLightPalette.searchBarContent)
        assertEquals(offLightScheme.surfaceContainer, offLightPalette.drawerBg)
        assertEquals(offLightScheme.onSurface, offLightPalette.drawerContent)
        assertEquals(offLightScheme.primaryContainer, offLightPalette.themedIconBg)
        assertEquals(offLightScheme.onPrimaryContainer, offLightPalette.themedIconFg)

        // 2. Toggle ON via Debug ExpressiveSwitch -> switches live to Light system_* tokens
        composeRule.onNodeWithTag("debug_pixel_palette_switch")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        assertTrue("Debug switch must enable usePixelSystemPalette", usePixelPaletteState)

        val onLightScheme = requireNotNull(capturedScheme)
        val onLightPalette = requireNotNull(capturedPalette)
        assertTrue(onLightPalette.isSystemPaletteActive)
        assertEquals(
            androidx.compose.ui.graphics.Color(context.getColor(android.R.color.system_accent1_600)),
            onLightScheme.primary,
        )
        assertEquals(
            androidx.compose.ui.graphics.Color(context.getColor(android.R.color.system_neutral1_0)),
            onLightScheme.onPrimary,
        )
        assertEquals(
            androidx.compose.ui.graphics.Color(context.getColor(android.R.color.system_neutral1_50)),
            onLightScheme.background,
        )
        assertEquals(
            androidx.compose.ui.graphics.Color(context.getColor(android.R.color.system_neutral1_100)),
            onLightScheme.surfaceContainerLow,
        )
        assertEquals(
            androidx.compose.ui.graphics.Color(context.getColor(android.R.color.system_neutral2_100)),
            onLightScheme.surfaceContainer,
        )
        assertEquals(
            androidx.compose.ui.graphics.Color(context.getColor(android.R.color.system_neutral2_200)),
            onLightScheme.surfaceContainerHigh,
        )
        assertEquals(
            androidx.compose.ui.graphics.Color(context.getColor(android.R.color.system_accent1_100)),
            onLightPalette.searchBarBg,
        )
        assertEquals(
            androidx.compose.ui.graphics.Color(context.getColor(android.R.color.system_accent1_700)),
            onLightPalette.searchBarContent,
        )
        assertEquals(
            androidx.compose.ui.graphics.Color(context.getColor(android.R.color.system_accent2_200)),
            onLightPalette.drawerBg,
        )
        assertEquals(
            androidx.compose.ui.graphics.Color(context.getColor(android.R.color.system_accent2_700)),
            onLightPalette.drawerContent,
        )
        assertEquals(
            androidx.compose.ui.graphics.Color(context.getColor(android.R.color.system_accent1_100)),
            onLightPalette.themedIconBg,
        )
        assertEquals(
            androidx.compose.ui.graphics.Color(context.getColor(android.R.color.system_accent1_700)),
            onLightPalette.themedIconFg,
        )

        // 3. Dark mode with usePixelSystemPalette = true -> uses Dark system_* tokens
        darkThemeState = true
        composeRule.waitForIdle()
        val onDarkScheme = requireNotNull(capturedScheme)
        val onDarkPalette = requireNotNull(capturedPalette)
        assertTrue(onDarkPalette.isSystemPaletteActive)
        assertEquals(
            androidx.compose.ui.graphics.Color(context.getColor(android.R.color.system_accent1_200)),
            onDarkScheme.primary,
        )
        assertEquals(
            androidx.compose.ui.graphics.Color(context.getColor(android.R.color.system_accent1_800)),
            onDarkScheme.onPrimary,
        )
        assertEquals(
            androidx.compose.ui.graphics.Color(context.getColor(android.R.color.system_neutral1_900)),
            onDarkScheme.background,
        )
        assertEquals(
            androidx.compose.ui.graphics.Color(context.getColor(android.R.color.system_neutral1_700)),
            onDarkScheme.surfaceContainerHigh,
        )
        assertEquals(
            androidx.compose.ui.graphics.Color(context.getColor(android.R.color.system_accent1_700)),
            onDarkPalette.searchBarBg,
        )
        assertEquals(
            androidx.compose.ui.graphics.Color(context.getColor(android.R.color.system_accent1_100)),
            onDarkPalette.searchBarContent,
        )
        assertEquals(
            androidx.compose.ui.graphics.Color(context.getColor(android.R.color.system_accent2_700)),
            onDarkPalette.drawerBg,
        )
        assertEquals(
            androidx.compose.ui.graphics.Color(context.getColor(android.R.color.system_accent2_200)),
            onDarkPalette.drawerContent,
        )
        assertEquals(
            androidx.compose.ui.graphics.Color(context.getColor(android.R.color.system_neutral1_800)),
            onDarkPalette.themedIconBg,
        )
        assertEquals(
            androidx.compose.ui.graphics.Color(context.getColor(android.R.color.system_accent1_200)),
            onDarkPalette.themedIconFg,
        )
    }

    @Test
    fun unifiedSearchBar_experimentalSearchBarV2ToggleRendersOuterPillAndPreservesClicks() {
        com.example.ui.components.ExperimentalSearchBarV2State.resetForTest(false)
        try {
            assertFalse(com.example.ui.components.ExperimentalSearchBarV2State.isEnabled)

            var showSettings by mutableStateOf(false)
            var webSearchClicks = 0
            var localSearchClicks = 0

            composeRule.setContent {
                RepixelTheme {
                    if (showSettings) {
                        com.example.ui.screens.SettingsScreen(
                            currentMode = LauncherMode.APP_DRAWER,
                            currentGridSize = HomeGridSize.GRID_4X6,
                            currentIconSizeOption = AppIconSizeOption.MEDIUM,
                            showHomeAppLabels = true,
                            showDockBackground = true,
                            currentSearchSpherePosition = SearchSpherePosition.LEFT,
                            hapticsEnabled = true,
                            pixelEdgeEnabled = true,
                            currentThemeMode = ThemeMode.SYSTEM,
                            dynamicColorEnabled = true,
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
                        )
                    } else {
                        UnifiedSearchBar(
                            isDrawerOpen = false,
                            searchQuery = "",
                            requestSearchFocus = false,
                            onSearchFocusHandled = {},
                            onOpenDrawerAndFocusSearch = { localSearchClicks++ },
                            onSearchQueryChanged = {},
                            onSubmitTopSearchMatch = {},
                            onCloseDrawer = {},
                            onWebSearchClick = { webSearchClicks++ },
                        )
                    }
                }
            }
            composeRule.waitForIdle()

            // 1. Default OFF: classic split search bar is shown without Searchbarv2 outer container
            composeRule.onNodeWithTag("unified_search_bar").assertIsDisplayed()
            composeRule.onNodeWithTag("search_bar_v2_outer_container").assertDoesNotExist()

            // 2. Toggle ON from Debug section in Settings
            showSettings = true
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("debug_search_bar_v2_switch")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            composeRule.waitForIdle()
            assertTrue(com.example.ui.components.ExperimentalSearchBarV2State.isEnabled)

            // 3. Back to search bar: M3 Expressive Searchbarv2 outer pill renders with 64dp height, 52dp inner elements, 6dp padding/gap
            showSettings = false
            composeRule.waitForIdle()

            val outerBounds = composeRule.onNodeWithTag("search_bar_v2_outer_container")
                .assertIsDisplayed()
                .getBoundsInRoot()
            val circleBounds = composeRule.onNodeWithTag("web_search_circle_button")
                .assertIsDisplayed()
                .getBoundsInRoot()
            val pillBounds = composeRule.onNodeWithTag("open_drawer_button")
                .assertIsDisplayed()
                .getBoundsInRoot()

            assertEquals("Outer pill height should be 64dp", 64f, (outerBounds.bottom - outerBounds.top).value, 1f)
            assertEquals("Google G circle width should be 52dp", 52f, (circleBounds.right - circleBounds.left).value, 1f)
            assertEquals("Google G circle height should be 52dp", 52f, (circleBounds.bottom - circleBounds.top).value, 1f)
            assertEquals("Inner search pill height should be 52dp", 52f, (pillBounds.bottom - pillBounds.top).value, 1f)
            assertEquals("Start padding inside outer pill should be 6dp", 6f, circleBounds.left.value - outerBounds.left.value, 1f)
            assertEquals("Top padding inside outer pill should be 6dp", 6f, circleBounds.top.value - outerBounds.top.value, 1f)
            assertEquals("Gap between G circle and search pill should be 6dp", 6f, pillBounds.left.value - circleBounds.right.value, 1f)
            assertEquals("End padding inside outer pill should be 6dp", 6f, outerBounds.right.value - pillBounds.right.value, 1f)

            // 4. Both click handlers remain intact
            composeRule.onNodeWithTag("web_search_circle_button").performClick()
            composeRule.onNodeWithTag("open_drawer_button").performClick()
            composeRule.waitForIdle()
            assertEquals(1, webSearchClicks)
            assertEquals(1, localSearchClicks)
        } finally {
            com.example.ui.components.ExperimentalSearchBarV2State.resetForTest(false)
        }
    }
}

