package com.example

import android.app.Application
import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.AuraSuggestionsManager
import com.example.data.LauncherPreferencesRepository
import com.example.model.AppIconSizeOption
import com.example.model.AppInfo
import com.example.model.AuraSettings
import com.example.model.AuraTimeBlock
import com.example.model.HomeGridSize
import com.example.model.LauncherMode
import com.example.model.SearchSpherePosition
import com.example.model.ThemeMode
import com.example.ui.drawer.OptimizedAppDrawer
import com.example.ui.drawer.OptimizedAppList
import com.example.ui.screens.AppDrawerOverlay
import com.example.ui.screens.SettingsRoute
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.RepixelTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-420dpi")
class AuraFeatureTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val appMail = AppInfo(
        label = "Mail",
        packageName = "com.example.mail",
        activityName = "MainActivity",
    )
    private val appMessages = AppInfo(
        label = "Messages",
        packageName = "com.example.messages",
        activityName = "MainActivity",
    )
    private val appMusic = AppInfo(
        label = "Music",
        packageName = "com.example.music",
        activityName = "PlayerActivity",
    )
    private val appCalendar = AppInfo(
        label = "Calendar",
        packageName = "com.example.calendar",
        activityName = "MainActivity",
    )
    private val appNotes = AppInfo(
        label = "Notes",
        packageName = "com.example.notes",
        activityName = "MainActivity",
    )
    private val appCamera = AppInfo(
        label = "Camera",
        packageName = "com.example.camera",
        activityName = "MainActivity",
    )

    private val installedApps = listOf(
        appMail,
        appMessages,
        appMusic,
        appCalendar,
        appNotes,
        appCamera,
    )

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        context.getSharedPreferences(AuraSuggestionsManager.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @After
    fun tearDown() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        context.getSharedPreferences(AuraSuggestionsManager.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun auraTimeBlock_mapsAll24HoursToExpectedBlocks() {
        for (hour in 0..5) {
            assertEquals("Hour $hour", AuraTimeBlock.LATE_NIGHT, AuraTimeBlock.fromHour(hour))
        }
        for (hour in 6..10) {
            assertEquals("Hour $hour", AuraTimeBlock.MORNING, AuraTimeBlock.fromHour(hour))
        }
        for (hour in 11..14) {
            assertEquals("Hour $hour", AuraTimeBlock.MIDDAY, AuraTimeBlock.fromHour(hour))
        }
        for (hour in 15..19) {
            assertEquals("Hour $hour", AuraTimeBlock.AFTERNOON, AuraTimeBlock.fromHour(hour))
        }
        for (hour in 20..23) {
            assertEquals("Hour $hour", AuraTimeBlock.NIGHT, AuraTimeBlock.fromHour(hour))
        }
        assertEquals(AuraTimeBlock.NIGHT, AuraTimeBlock.fromHour(-1))
        assertEquals(AuraTimeBlock.LATE_NIGHT, AuraTimeBlock.fromHour(24))
    }

    @Test
    fun auraSuggestionsManager_ranksTop4ByTimeBlockFillsFromOverallPersistsAndResets() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val manager = AuraSuggestionsManager(context, hourProvider = { 8 }) // MORNING

        assertEquals(AuraTimeBlock.MORNING, manager.currentTimeBlock())

        // Fewer than 4 tracked installed apps -> returns empty list so the 4-icon row never looks broken
        manager.recordAppLaunch(appMail.packageName, hourOfDay = 8)
        manager.recordAppLaunch(appMessages.packageName, hourOfDay = 8)
        manager.recordAppLaunch(appMusic.packageName, hourOfDay = 21)
        assertTrue(manager.computeSuggestedApps(installedApps, AuraTimeBlock.MORNING).isEmpty())

        // Record launches in MORNING (2 apps) and NIGHT (3 apps, plus an uninstalled package)
        repeat(4) { manager.recordAppLaunch(appMail.packageName, hourOfDay = 7) }     // Mail: 5 morning, 5 total
        repeat(2) { manager.recordAppLaunch(appMessages.packageName, hourOfDay = 9) } // Messages: 3 morning, 3 total
        repeat(6) { manager.recordAppLaunch(appMusic.packageName, hourOfDay = 22) }   // Music: 0 morning, 7 total
        repeat(4) { manager.recordAppLaunch(appCalendar.packageName, hourOfDay = 12) } // Calendar: 0 morning, 4 total
        repeat(2) { manager.recordAppLaunch(appNotes.packageName, hourOfDay = 16) }   // Notes: 0 morning, 2 total
        repeat(10) { manager.recordAppLaunch("com.example.uninstalled", hourOfDay = 8) }

        assertEquals(5, manager.getLaunchCount(appMail.packageName, AuraTimeBlock.MORNING))
        assertEquals(7, manager.getLaunchCount(appMusic.packageName))
        assertEquals(31, manager.totalTrackedLaunches.value)

        // MORNING suggestions: Mail (5 in block), Messages (3 in block), then overall fill Music (7), Calendar (4)
        // Uninstalled package is ignored; duplicate activity entry for Mail is deduplicated.
        val appsWithDuplicateActivity = installedApps + appMail.copy(activityName = "ComposeActivity")
        val morningSuggestions = manager.computeSuggestedApps(
            installedApps = appsWithDuplicateActivity,
            timeBlock = AuraTimeBlock.MORNING,
        )
        assertEquals(
            listOf(
                appMail.packageName,
                appMessages.packageName,
                appMusic.packageName,
                appCalendar.packageName,
            ),
            morningSuggestions.map { it.packageName },
        )

        // NIGHT suggestions: Music (7 in block), then overall fill Mail (5), Calendar (4), Messages (3)
        val nightSuggestions = manager.computeSuggestedApps(
            installedApps = installedApps,
            timeBlock = AuraTimeBlock.NIGHT,
        )
        assertEquals(
            listOf(
                appMusic.packageName,
                appMail.packageName,
                appCalendar.packageName,
                appMessages.packageName,
            ),
            nightSuggestions.map { it.packageName },
        )

        // Persistence across instances
        val reloadedManager = AuraSuggestionsManager(context, hourProvider = { 8 })
        assertEquals(5, reloadedManager.getLaunchCount(appMail.packageName, AuraTimeBlock.MORNING))
        assertEquals(31, reloadedManager.totalTrackedLaunches.value)

        // Reset clears all history and persisted state
        reloadedManager.resetUsageHistory()
        assertEquals(0, reloadedManager.totalTrackedLaunches.value)
        assertEquals(0, reloadedManager.getLaunchCount(appMail.packageName))
        assertTrue(reloadedManager.computeSuggestedApps(installedApps, AuraTimeBlock.MORNING).isEmpty())

        val afterResetManager = AuraSuggestionsManager(context, hourProvider = { 8 })
        assertEquals(0, afterResetManager.totalTrackedLaunches.value)
    }

    @Test
    fun preferencesRepository_persistsAuraSettingsWithExpectedDefaults() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val repo = LauncherPreferencesRepository(context)

        val initial = repo.auraSettings.first()
        assertFalse(initial.enabled)
        assertTrue(initial.smartTimeSuggestionsEnabled)
        assertFalse(initial.enhancedAccuracyEnabled)
        assertFalse(initial.isSmartTimeSuggestionsActive)

        repo.setAuraEnabled(true)
        val enabledState = repo.auraSettings.first()
        assertTrue(enabledState.enabled)
        assertTrue(enabledState.smartTimeSuggestionsEnabled)
        assertFalse(enabledState.enhancedAccuracyEnabled)
        assertTrue(enabledState.isSmartTimeSuggestionsActive)

        repo.setAuraEnhancedAccuracyEnabled(true)
        assertTrue(repo.auraSettings.first().enhancedAccuracyEnabled)

        repo.setAuraSmartTimeSuggestionsEnabled(false)
        val moduleOffState = repo.auraSettings.first()
        assertTrue(moduleOffState.enabled)
        assertFalse(moduleOffState.smartTimeSuggestionsEnabled)
        assertFalse(moduleOffState.isSmartTimeSuggestionsActive)

        // Restore defaults so other tests in the process see clean defaults
        repo.setAuraEnabled(false)
        repo.setAuraSmartTimeSuggestionsEnabled(true)
        repo.setAuraEnhancedAccuracyEnabled(false)
    }

    @Test
    fun auraSuggestionsManager_hybridUsageComplementsLocalExcludesSelfAndFallsBackWhenRevoked() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        var permissionGranted = true
        var systemQueryCount = 0

        val manager = AuraSuggestionsManager(
            context = context,
            hourProvider = { 8 }, // MORNING
            ioDispatcher = kotlinx.coroutines.Dispatchers.Unconfined,
            usageAccessChecker = { permissionGranted },
            systemUsageQueryProvider = {
                systemQueryCount += 1
                mapOf(
                    // Self launcher package & non-launchable background package must be filtered out
                    context.packageName to mapOf(AuraTimeBlock.MORNING to 99),
                    "com.android.systemui" to mapOf(AuraTimeBlock.MORNING to 88),
                    // Apps opened outside the launcher (notifications / recents)
                    appNotes.packageName to mapOf(AuraTimeBlock.MORNING to 9),
                    appCamera.packageName to mapOf(AuraTimeBlock.MORNING to 6),
                    appCalendar.packageName to mapOf(AuraTimeBlock.MORNING to 4),
                    appMail.packageName to mapOf(AuraTimeBlock.MORNING to 2),
                )
            },
        )

        // Local counts alone have only 2 apps + launcher itself (which recordAppLaunch ignores)
        manager.recordAppLaunch(context.packageName, hourOfDay = 8)
        repeat(5) { manager.recordAppLaunch(appMessages.packageName, hourOfDay = 8) }
        repeat(3) { manager.recordAppLaunch(appMusic.packageName, hourOfDay = 8) }
        assertEquals(0, manager.getLaunchCount(context.packageName))
        assertTrue(manager.computeSuggestedApps(installedApps, AuraTimeBlock.MORNING, includeSystemUsage = false).isEmpty())

        // Refreshing with Enhanced Accuracy enabled + permission granted queries system usage and merges cleanly
        assertTrue(manager.refreshSystemUsageCache(enhancedAccuracyEnabled = true))
        assertEquals(1, systemQueryCount)

        val selfApp = AppInfo(label = "RepixelUI", packageName = context.packageName, activityName = "MainActivity")
        val hybridSuggestions = manager.computeSuggestedApps(
            installedApps = installedApps + selfApp,
            timeBlock = AuraTimeBlock.MORNING,
            includeSystemUsage = true,
        )
        // Top 4 in MORNING: Notes (9 sys), Camera (6 sys), Messages (5 local), Calendar (4 sys)
        assertEquals(
            listOf(
                appNotes.packageName,
                appCamera.packageName,
                appMessages.packageName,
                appCalendar.packageName,
            ),
            hybridSuggestions.map { it.packageName },
        )

        // Revoking Usage Access silently falls back to local counts without error
        permissionGranted = false
        assertFalse(manager.refreshSystemUsageCache(enhancedAccuracyEnabled = true))
        assertFalse(manager.usageAccessGranted.value)
        // Local counts still work (only 2 tracked locally -> empty; add 2 more locally -> pure local top 4)
        assertTrue(manager.computeSuggestedApps(installedApps, AuraTimeBlock.MORNING, includeSystemUsage = true).isEmpty())
        manager.recordAppLaunch(appMail.packageName, hourOfDay = 8)
        manager.recordAppLaunch(appCalendar.packageName, hourOfDay = 8)
        val fallbackLocal = manager.computeSuggestedApps(
            installedApps = installedApps,
            timeBlock = AuraTimeBlock.MORNING,
            includeSystemUsage = true,
        )
        assertEquals(
            listOf(
                appMessages.packageName,
                appMusic.packageName,
                appCalendar.packageName,
                appMail.packageName,
            ),
            fallbackLocal.map { it.packageName },
        )
    }

    @Test
    fun settingsMainMenu_displaysDedicatedAuraCategoryAndAllowsTogglingAndResettingHistory() {
        var resetCalledCount = 0
        var enhancedAccuracyToggleCalls = 0
        val usageAccessGrantedState = mutableStateOf(false)

        composeRule.setContent {
            var route by remember { mutableStateOf(SettingsRoute.MAIN) }
            var auraSettings by remember { mutableStateOf(AuraSettings()) }
            var trackedLaunches by remember { mutableIntStateOf(14) }
            RepixelTheme(darkTheme = true, dynamicColor = false) {
                SettingsScreen(
                    currentMode = LauncherMode.APP_DRAWER,
                    currentGridSize = HomeGridSize.GRID_4X6,
                    currentIconSizeOption = AppIconSizeOption.MEDIUM,
                    showHomeAppLabels = true,
                    showDockBackground = true,
                    currentSearchSpherePosition = SearchSpherePosition.LEFT,
                    hapticsEnabled = true,
                    pixelEdgeEnabled = false,
                    currentThemeMode = ThemeMode.DARK,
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
                    onBack = { route = SettingsRoute.MAIN },
                    auraSettings = auraSettings,
                    auraTimeBlock = AuraTimeBlock.AFTERNOON,
                    auraTotalTrackedLaunches = trackedLaunches,
                    auraUsageAccessGranted = usageAccessGrantedState.value,
                    onToggleAuraEnabled = { auraSettings = auraSettings.copy(enabled = it) },
                    onToggleAuraSmartTimeSuggestions = {
                        auraSettings = auraSettings.copy(smartTimeSuggestionsEnabled = it)
                    },
                    onToggleAuraEnhancedAccuracy = { next ->
                        enhancedAccuracyToggleCalls += 1
                        auraSettings = auraSettings.copy(enhancedAccuracyEnabled = next)
                    },
                    onResetAuraUsageHistory = {
                        resetCalledCount += 1
                        trackedLaunches = 0
                    },
                    currentRouteOverride = route,
                    onRouteChange = { route = it },
                )
            }
        }

        val auraCard = composeRule.onNodeWithTag("settings_category_aura").assertIsDisplayed()
        composeRule.onNodeWithTag("aura_experimental_badge", useUnmergedTree = true).assertIsDisplayed()
        val debugHeader = composeRule.onNodeWithTag("settings_debug_header").performScrollTo()
        assertTrue(auraCard.getBoundsInRoot().bottom < debugHeader.getBoundsInRoot().top)

        composeRule.onNodeWithTag("settings_category_aura").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("aura_enable_card").assertIsDisplayed()
        composeRule.onNodeWithTag("aura_enable_switch").assertIsOff().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("aura_enable_switch").assertIsOn()

        composeRule.onNodeWithTag("aura_smart_time_card").assertIsDisplayed()
        composeRule.onNodeWithTag("aura_smart_time_switch").assertIsOn().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("aura_smart_time_switch").assertIsOff()

        // Enhanced Accuracy switch stays off without Usage Access permission, and turns on once granted
        composeRule.onNodeWithTag("aura_enhanced_accuracy_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("aura_enhanced_accuracy_switch").assertIsOff().performClick()
        composeRule.waitForIdle()
        assertEquals(1, enhancedAccuracyToggleCalls)
        composeRule.onNodeWithTag("aura_enhanced_accuracy_switch").assertIsOff()

        composeRule.runOnUiThread { usageAccessGrantedState.value = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("aura_enhanced_accuracy_switch").assertIsOn()

        // Revoking Usage Access turns the switch back off automatically
        composeRule.runOnUiThread { usageAccessGrantedState.value = false }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("aura_enhanced_accuracy_switch").assertIsOff()

        // Legacy notification listener UI is completely gone
        composeRule.onNodeWithTag("aura_notification_access_card").assertDoesNotExist()
        composeRule.onNodeWithTag("aura_notification_access_button").assertDoesNotExist()
        composeRule.onNodeWithTag("aura_live_preview_card").assertDoesNotExist()

        // Local privacy card shows current Aura time block and supports resetting history
        composeRule.onNodeWithTag("aura_local_data_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("aura_settings_time_block_badge")
            .assertIsDisplayed()
            .assertTextEquals("Aura • Afternoon")
        composeRule.onNodeWithTag("aura_tracked_launches_summary")
            .assertIsDisplayed()
            .assertTextEquals("14 local launches recorded")

        composeRule.onNodeWithTag("aura_reset_history_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("aura_reset_history_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("aura_reset_history_confirm_button").performClick()
        composeRule.waitForIdle()

        assertEquals(1, resetCalledCount)
        composeRule.onNodeWithTag("aura_reset_history_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("aura_tracked_launches_summary")
            .assertTextEquals("No launches recorded yet. Open apps to start learning your routine.")
    }

    @Test
    fun optimizedAppDrawer_showsSmartTimeSuggestionsOnlyWhenActiveAnd4AppsAvailable() {
        val suggested = listOf(appMail, appMessages, appMusic, appCalendar)
        var clickedPackage: String? = null
        val showAuraState = mutableStateOf(true)
        val searchQueryState = mutableStateOf("")
        val suggestedAppsState = mutableStateOf(suggested)

        composeRule.setContent {
            RepixelTheme(darkTheme = true, dynamicColor = false) {
                OptimizedAppDrawer(
                    apps = OptimizedAppList(installedApps),
                    gridSize = HomeGridSize.GRID_4X6,
                    iconSizeOption = AppIconSizeOption.MEDIUM,
                    isLoading = false,
                    searchQuery = searchQueryState.value,
                    isDrawerOpen = true,
                    drawerProgress = remember { Animatable(1f) },
                    containerHeightPx = 1800f,
                    loadIcon = { null },
                    getCachedIcon = { null },
                    rootCoordinates = { null },
                    onAppClick = { clickedPackage = it.packageName },
                    onAppLongClick = {},
                    onStartAppDrag = { _, _ -> },
                    onInteractiveDrawerDraggingChanged = {},
                    onCloseDrawer = {},
                    auraSuggestedApps = OptimizedAppList(suggestedAppsState.value),
                    auraTimeBlock = AuraTimeBlock.MORNING,
                    showAuraSuggestions = showAuraState.value,
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("aura_suggestions_card").assertIsDisplayed()
        composeRule.onNodeWithTag("aura_suggestions_header")
            .assertIsDisplayed()
            .assertTextEquals("Aura • Morning")
        composeRule.onNodeWithTag("aura_suggestions_row").assertIsDisplayed()
        suggested.forEach { app ->
            composeRule.onNodeWithTag("aura_suggestion_icon_${app.packageName}").assertIsDisplayed()
        }

        // Tapping a suggested icon launches that app
        composeRule.onNodeWithTag("aura_suggestion_icon_${appMessages.packageName}").performClick()
        composeRule.waitForIdle()
        assertEquals(appMessages.packageName, clickedPackage)

        // Turning Aura off hides the card completely
        composeRule.runOnUiThread { showAuraState.value = false }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("aura_suggestions_card").assertDoesNotExist()
        composeRule.onNodeWithTag("aura_suggestions_header").assertDoesNotExist()
        composeRule.onNodeWithTag("aura_suggestions_row").assertDoesNotExist()

        // Active search query hides the suggestions card
        composeRule.runOnUiThread {
            showAuraState.value = true
            searchQueryState.value = "Mail"
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("aura_suggestions_card").assertDoesNotExist()
        composeRule.onNodeWithTag("aura_suggestions_header").assertDoesNotExist()
        composeRule.onNodeWithTag("aura_suggestions_row").assertDoesNotExist()

        // Fewer than 4 suggested apps hides the card so it never looks broken
        composeRule.runOnUiThread {
            searchQueryState.value = ""
            suggestedAppsState.value = listOf(appMail, appMessages)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("aura_suggestions_card").assertDoesNotExist()
        composeRule.onNodeWithTag("aura_suggestions_header").assertDoesNotExist()
        composeRule.onNodeWithTag("aura_suggestions_row").assertDoesNotExist()
    }

    @Test
    fun classicDrawerOverlay_showsSmartTimeSuggestionsWhenActiveAndHidesWhenDisabled() {
        val suggested = listOf(appMusic, appMail, appCalendar, appMessages)
        val showAuraState = mutableStateOf(true)

        composeRule.setContent {
            RepixelTheme(darkTheme = false, dynamicColor = false) {
                AppDrawerOverlay(
                    apps = installedApps,
                    gridSize = HomeGridSize.GRID_4X6,
                    iconSizeOption = AppIconSizeOption.MEDIUM,
                    isLoading = false,
                    searchQuery = "",
                    isDrawerOpen = true,
                    drawerProgress = remember { Animatable(1f) },
                    containerHeightPx = 1800f,
                    loadIcon = { null },
                    getCachedIcon = { null },
                    rootCoordinates = { null },
                    onAppClick = {},
                    onAppLongClick = {},
                    onStartAppDrag = { _, _ -> },
                    onInteractiveDrawerDraggingChanged = {},
                    onCloseDrawer = {},
                    auraSuggestedApps = suggested,
                    auraTimeBlock = AuraTimeBlock.NIGHT,
                    showAuraSuggestions = showAuraState.value,
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("aura_suggestions_card").assertIsDisplayed()
        composeRule.onNodeWithTag("aura_suggestions_header")
            .assertIsDisplayed()
            .assertTextEquals("Aura • Night")
        composeRule.onNodeWithTag("aura_suggestions_row").assertIsDisplayed()
        suggested.forEach { app ->
            composeRule.onNodeWithTag("aura_suggestion_icon_${app.packageName}", useUnmergedTree = true)
                .assertIsDisplayed()
        }

        composeRule.runOnUiThread { showAuraState.value = false }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("aura_suggestions_card").assertDoesNotExist()
        composeRule.onNodeWithTag("aura_suggestions_header").assertDoesNotExist()
        composeRule.onNodeWithTag("aura_suggestions_row").assertDoesNotExist()
    }
}
