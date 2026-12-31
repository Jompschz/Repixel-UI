package com.example

import android.content.ActivityNotFoundException
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import com.example.data.LauncherPreferencesRepository
import com.example.model.AppInfo
import com.example.model.DebugFlags
import com.example.model.HomeGridSize
import com.example.model.LauncherMode
import com.example.model.LauncherUiState
import com.example.search.AppShortcutsSearchProvider
import com.example.search.ContactsSearchProvider
import com.example.search.FilesSearchProvider
import com.example.search.FuzzySearchConfig
import com.example.search.FuzzySearchScores
import com.example.search.IndexedAppShortcut
import com.example.search.InstalledAppsSearchProvider
import com.example.search.LocalSearchEngine
import com.example.search.LocalSearchProvider
import com.example.search.LocalSearchResult
import com.example.search.LocalSearchSource
import com.example.search.RecentShortcutEntry
import com.example.search.SearchHistoryDestinationType
import com.example.search.SearchHistoryEntry
import com.example.search.SystemSettingsSearchProvider
import com.example.search.computeFuzzyScore
import com.example.search.launchSystemSetting
import com.example.ui.theme.RepixelTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp")
class LocalSearchEngineTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val sampleApps = listOf(
        AppInfo("Camera", "com.example.camera", "MainActivity"),
        AppInfo("CamScanner", "com.example.camscanner", "MainActivity"),
        AppInfo("Open Camera", "com.example.opencamera", "MainActivity"),
        AppInfo("Álbumes", "com.example.albums", "MainActivity"),
        AppInfo("Notes", "com.example.notes", "MainActivity"),
    )

    @Test
    fun installedAppsSearchProvider_ranksExactPrefixWordAndSubstringMatchesAndIgnoresDiacritics() {
        val provider = InstalledAppsSearchProvider(appsProvider = { sampleApps })

        val camHits = provider.searchSync("cam")
        assertEquals(
            listOf("Camera", "CamScanner", "Open Camera"),
            camHits.map { it.title },
        )

        val exactHits = provider.searchSync("camera")
        assertEquals("Camera", exactHits.first().title)

        val diacriticHits = provider.searchSync("album")
        assertEquals(listOf("Álbumes"), diacriticHits.map { it.title })
    }

    @Test
    fun localSearchEngine_debouncesAndCancelsSupersededQueriesWithoutFlicker() = runBlocking {
        val executedQueries = mutableListOf<String>()
        val slowProvider = object : LocalSearchProvider {
            override val source: LocalSearchSource = LocalSearchSource.APPS
            override val isEnabled: Boolean = true

            override suspend fun search(query: String): List<LocalSearchResult> {
                executedQueries += query
                delay(25L)
                return listOf(
                    LocalSearchResult.App(
                        app = AppInfo("Match $query", "com.example.$query", "MainActivity"),
                        score = 100,
                    ),
                )
            }
        }
        val engine = LocalSearchEngine(
            providers = listOf(slowProvider),
            debounceMs = 90L,
        )

        val queryFlow = MutableStateFlow("")
        val emissions = mutableListOf<String>()
        val collectJob = launch {
            engine.observe(queryFlow).take(2).toList().forEach { state ->
                emissions += state.query
            }
        }

        delay(40L)
        queryFlow.value = "c"
        delay(30L)
        queryFlow.value = "ca"
        delay(30L)
        queryFlow.value = "cam"

        collectJob.join()

        assertEquals(listOf("", "cam"), emissions)
        assertFalse("Intermediate rapid query 'c' should have been debounced away", "c" in executedQueries)
        assertFalse("Intermediate rapid query 'ca' should have been debounced away", "ca" in executedQueries)
        assertTrue("Final query 'cam' must execute", "cam" in executedQueries)
    }

    @Test
    fun localSearchEngine_skipsDisabledAndUnpermittedProvidersAndOrdersSources() = runBlocking {
        val enabledSettingProvider = object : LocalSearchProvider {
            override val source: LocalSearchSource = LocalSearchSource.SETTINGS
            override val isEnabled: Boolean = true

            override suspend fun search(query: String): List<LocalSearchResult> = listOf(
                LocalSearchResult.Setting(
                    action = "android.settings.WIFI_SETTINGS",
                    title = "Wi-Fi",
                    score = 90,
                ),
            )
        }
        val engine = LocalSearchEngine(
            providers = listOf(
                enabledSettingProvider,
                ContactsSearchProvider(isEnabled = true, permissionChecker = { false }),
                FilesSearchProvider(isEnabled = false, permissionChecker = { true }),
                SystemSettingsSearchProvider(context = composeRule.activity, isEnabled = false),
                InstalledAppsSearchProvider(appsProvider = { sampleApps }),
            ),
            debounceMs = 0L,
        )

        val state = engine.searchNow("cam")
        assertEquals(listOf(LocalSearchSource.APPS, LocalSearchSource.SETTINGS), state.activeSources)
        assertEquals(listOf(LocalSearchSource.APPS, LocalSearchSource.SETTINGS), state.sections.map { it.source })
    }

    @Test
    fun appDrawerMode_searchToDrawerMorphAndThreeStateBackHandler() {
        var isDrawerOpen by mutableStateOf(false)
        var searchQuery by mutableStateOf("")
        var imeVisible by mutableStateOf(true)
        var hideKeyboardCount = 0

        val fakeKeyboardController = object : SoftwareKeyboardController {
            override fun show() = Unit

            override fun hide() {
                hideKeyboardCount += 1
                imeVisible = false
            }
        }

        composeRule.setContent {
            CompositionLocalProvider(LocalSoftwareKeyboardController provides fakeKeyboardController) {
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
                            searchQuery = searchQuery,
                        ),
                        loadIcon = { null },
                        getCachedIcon = { null },
                        onAppClick = { true },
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
                        onOpenAppInfo = { true },
                        onDismissAppActions = {},
                        onResetDock = {},
                        isImeVisibleOverride = { imeVisible },
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // 1. Tap search pill from Home -> opens SEARCH mode with input focused
        composeRule.onNodeWithTag("open_drawer_button").performClick()
        composeRule.waitForIdle()
        assertTrue(isDrawerOpen)
        composeRule.onNodeWithTag("local_search_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_search_input").assertIsFocused()

        // 2. Back while IME is visible -> hides IME and STAYS in SEARCH mode
        composeRule.runOnIdle {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        assertTrue("Expected IME hide() on first Back", hideKeyboardCount >= 1)
        assertTrue("Drawer surface must remain open after closing keyboard", isDrawerOpen)
        composeRule.onNodeWithTag("local_search_screen").assertIsDisplayed()

        // 3. Back in SEARCH mode with IME closed -> morphs to DRAWER and clears focus (stays open)
        composeRule.runOnIdle {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        assertTrue("Back from SEARCH must transition to DRAWER without closing", isDrawerOpen)
        composeRule.onNodeWithTag("drawer_apps_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_search_input").assertIsNotFocused()

        // 4. Second Back from DRAWER -> closes drawer back to Home
        composeRule.runOnIdle {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        assertFalse("Second Back from DRAWER must close to Home", isDrawerOpen)
    }

    @Test
    fun homeOnlyMode_backHidesKeyboardFirstThenClosesSearchToHome() {
        var searchQuery by mutableStateOf("")
        var imeVisible by mutableStateOf(true)
        var hideKeyboardCount = 0

        val fakeKeyboardController = object : SoftwareKeyboardController {
            override fun show() = Unit

            override fun hide() {
                hideKeyboardCount += 1
                imeVisible = false
            }
        }

        composeRule.setContent {
            CompositionLocalProvider(LocalSoftwareKeyboardController provides fakeKeyboardController) {
                RepixelTheme {
                    RepixelLauncherRoot(
                        uiState = LauncherUiState(
                            isLoading = false,
                            allApps = sampleApps,
                            filteredApps = sampleApps,
                            dockApps = sampleApps.take(4),
                            launcherMode = LauncherMode.HOME_ONLY,
                            homeGridSize = HomeGridSize.GRID_4X6,
                            searchQuery = searchQuery,
                        ),
                        loadIcon = { null },
                        getCachedIcon = { null },
                        onAppClick = { true },
                        onAppLongClick = {},
                        onOpenDrawer = {},
                        onCloseDrawer = {},
                        onSearchQueryChanged = { searchQuery = it },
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
                        isImeVisibleOverride = { imeVisible },
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("open_drawer_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_only_search_results").assertIsDisplayed()

        // Back #1 with IME visible -> hides keyboard and stays in search results
        composeRule.runOnIdle {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        assertTrue(hideKeyboardCount >= 1)
        composeRule.onNodeWithTag("home_only_search_results").assertIsDisplayed()

        // Back #2 with IME hidden -> closes directly back to Home in HOME_ONLY mode
        composeRule.runOnIdle {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_only_search_results").assertDoesNotExist()
    }

    @Test
    fun searchMode_verticalScrollHidesKeyboardWithoutTriggeringDrawerDismiss() {
        val manyApps = (1..48).map { index ->
            AppInfo("SearchApp $index", "com.example.search$index", "MainActivity")
        }
        var isDrawerOpen by mutableStateOf(false)
        var hideKeyboardCount = 0

        val fakeKeyboardController = object : SoftwareKeyboardController {
            override fun show() = Unit

            override fun hide() {
                hideKeyboardCount += 1
            }
        }

        composeRule.setContent {
            CompositionLocalProvider(LocalSoftwareKeyboardController provides fakeKeyboardController) {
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

        composeRule.onNodeWithTag("open_drawer_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_search_results_list").assertIsDisplayed()

        // Downward swipe at top of search results must NOT trigger drawer drag-to-dismiss
        composeRule.onNodeWithTag("local_search_results_list").performTouchInput {
            swipeDown(startY = 250f, endY = 900f, durationMillis = 220)
        }
        composeRule.waitForIdle()
        assertTrue("Downward drag inside SEARCH must not dismiss drawer", isDrawerOpen)
        composeRule.onNodeWithTag("local_search_screen").assertIsDisplayed()

        // Upward scroll hides keyboard while staying in SEARCH mode
        val hidesBeforeScroll = hideKeyboardCount
        composeRule.onNodeWithTag("local_search_results_list").performTouchInput {
            swipeUp(startY = 900f, endY = 250f, durationMillis = 220)
        }
        composeRule.waitForIdle()
        assertTrue(isDrawerOpen)
        composeRule.onNodeWithTag("local_search_screen").assertIsDisplayed()
        assertTrue("Scrolling search results should hide keyboard", hideKeyboardCount >= hidesBeforeScroll)
    }

    @Test
    fun recentSearchApps_lruDeduplicatesCapsAtFourAndFiltersUninstalled() {
        var keys = emptyList<String>()
        keys = LauncherPreferencesRepository.updateRecentSearchAppKeys(keys, sampleApps[0].componentKey)
        keys = LauncherPreferencesRepository.updateRecentSearchAppKeys(keys, sampleApps[1].componentKey)
        keys = LauncherPreferencesRepository.updateRecentSearchAppKeys(keys, sampleApps[2].componentKey)
        keys = LauncherPreferencesRepository.updateRecentSearchAppKeys(keys, sampleApps[3].componentKey)
        keys = LauncherPreferencesRepository.updateRecentSearchAppKeys(keys, sampleApps[4].componentKey)

        // Capped at 4 in most-recent-first order
        assertEquals(
            listOf(
                sampleApps[4].componentKey,
                sampleApps[3].componentKey,
                sampleApps[2].componentKey,
                sampleApps[1].componentKey,
            ),
            keys,
        )

        // Re-opening an already-present app moves it to index 0 with zero duplicates
        keys = LauncherPreferencesRepository.updateRecentSearchAppKeys(keys, sampleApps[2].componentKey)
        assertEquals(
            listOf(
                sampleApps[2].componentKey,
                sampleApps[4].componentKey,
                sampleApps[3].componentKey,
                sampleApps[1].componentKey,
            ),
            keys,
        )

        // JSON persistence roundtrip
        val encoded = LauncherPreferencesRepository.encodeRecentSearchAppsJson(keys)
        assertEquals(keys, LauncherPreferencesRepository.decodeRecentSearchAppsJson(encoded))

        // Uninstalled apps are automatically excluded when resolving against installed apps
        val remainingInstalled = sampleApps.filterNot { it.packageName == sampleApps[3].packageName }
        val resolved = LauncherPreferencesRepository.resolveRecentSearchApps(
            savedKeys = keys,
            installedApps = remainingInstalled,
        )
        assertEquals(
            listOf(sampleApps[2], sampleApps[4], sampleApps[1]),
            resolved,
        )
    }

    @Test
    fun searchMode_blankFallsBackToDock_activeReusesTopFourRow_andNoClearPill() {
        val searchSampleApps = sampleApps + listOf(
            AppInfo("Camera Pro", "com.example.camerapro", "MainActivity"),
            AppInfo("Camcorder", "com.example.camcorder", "MainActivity"),
        )
        // Dock has 3 apps and 1 empty slot (null) to verify empty slots are filtered out
        val dockWithEmptySlot = listOf(
            searchSampleApps[0],
            null,
            searchSampleApps[3],
            searchSampleApps[4],
        )
        var isDrawerOpen by mutableStateOf(false)
        var searchQuery by mutableStateOf("")
        var recentKeys by mutableStateOf<List<String>>(emptyList())

        composeRule.setContent {
            val resolvedRecents = LauncherPreferencesRepository.resolveRecentSearchApps(
                savedKeys = recentKeys,
                installedApps = searchSampleApps,
            )
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = searchSampleApps,
                        filteredApps = searchSampleApps,
                        dockSlots = dockWithEmptySlot,
                        dockApps = dockWithEmptySlot.filterNotNull(),
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        isDrawerOpen = isDrawerOpen,
                        searchQuery = searchQuery,
                        recentSearchApps = resolvedRecents,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = { isDrawerOpen = true },
                    onCloseDrawer = { isDrawerOpen = false },
                    onSearchQueryChanged = { searchQuery = it },
                    onRecordRecentSearchApp = { app ->
                        recentKeys = LauncherPreferencesRepository.updateRecentSearchAppKeys(
                            current = recentKeys,
                            openedKey = app.componentKey,
                        )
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

        // 1. Open SEARCH with blank query & empty recents -> falls back to non-null dock apps; full app list & Clear pill are absent
        composeRule.onNodeWithTag("open_drawer_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_search_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_recent_section").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_recent_row").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_recent_item_${searchSampleApps[0].packageName}").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_recent_item_${searchSampleApps[3].packageName}").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_recent_item_${searchSampleApps[4].packageName}").assertIsDisplayed()
        // Non-dock app is NOT shown in blank state
        composeRule.onNodeWithTag("local_search_recent_item_${searchSampleApps[1].packageName}").assertDoesNotExist()
        composeRule.onNodeWithTag("grid_icon_${searchSampleApps[1].packageName}").assertDoesNotExist()
        composeRule.onNodeWithTag("local_search_clear_recent_button").assertDoesNotExist()

        // 2. Type "cam" (5 matching apps) -> same top 4-slot row shows up to 4 best matches; Clear pill stays absent
        composeRule.onNodeWithTag("drawer_search_input").performTextInput("cam")
        composeRule.waitUntil(timeoutMillis = 2_000L) {
            runCatching {
                composeRule.onNodeWithTag("local_search_matched_apps_row").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag("local_search_clear_recent_button").assertDoesNotExist()
        composeRule.onNodeWithTag("grid_icon_${searchSampleApps[0].packageName}").assertIsDisplayed()
        composeRule.onNodeWithTag("grid_icon_com.example.camerapro").assertIsDisplayed()
        // 5th match ("Open Camera") must be trimmed because the top app row is capped at 4 slots
        composeRule.onNodeWithTag("grid_icon_com.example.opencamera").assertDoesNotExist()

        // 3. Tap a non-dock matched app -> recorded in recents; blank state slides recent to slot 1 and backfills remaining slots with dock apps without duplicates
        composeRule.onNodeWithTag("grid_icon_com.example.camerapro").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_search_recent_section").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_recent_row").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_recent_item_com.example.camerapro").assertIsDisplayed()
        // Dock apps backfill remaining slots (0, 3, 4 fit since dock only had 3 non-null apps + 1 recent = 4 total)
        composeRule.onNodeWithTag("local_search_recent_item_${searchSampleApps[0].packageName}").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_recent_item_${searchSampleApps[3].packageName}").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_recent_item_${searchSampleApps[4].packageName}").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_clear_recent_button").assertDoesNotExist()
        composeRule.onNodeWithTag("grid_icon_${searchSampleApps[4].packageName}").assertDoesNotExist()

        // 4. Open a second non-dock app -> 2 recents + first 2 dock apps fill the 4 slots (last dock app pushed out)
        composeRule.onNodeWithTag("drawer_search_input").performTextInput("cam")
        composeRule.waitUntil(timeoutMillis = 2_000L) {
            runCatching {
                composeRule.onNodeWithTag("grid_icon_com.example.camcorder").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag("grid_icon_com.example.camcorder").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_search_recent_item_com.example.camcorder").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_recent_item_com.example.camerapro").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_recent_item_${searchSampleApps[0].packageName}").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_recent_item_${searchSampleApps[3].packageName}").assertIsDisplayed()
        // 3rd dock app (sampleApps[4]) is now pushed out because 4 slots are full
        composeRule.onNodeWithTag("local_search_recent_item_${searchSampleApps[4].packageName}").assertDoesNotExist()

        // 5. Typing a non-matching query hides the top row and shows discrete empty state (not all apps)
        composeRule.onNodeWithTag("drawer_search_input").performTextInput("zzzzzz")
        composeRule.waitUntil(timeoutMillis = 2_000L) {
            runCatching {
                composeRule.onNodeWithTag("local_search_empty_state").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag("local_search_clear_recent_button").assertDoesNotExist()
        composeRule.onNodeWithTag("local_search_recent_section").assertDoesNotExist()
        composeRule.onNodeWithTag("grid_icon_${searchSampleApps[0].packageName}").assertDoesNotExist()

        // 6. Clearing query restores the recent + dock-backfilled row with no Clear pill
        searchQuery = ""
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_search_recent_section").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_recent_item_com.example.camcorder").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_recent_item_com.example.camerapro").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_clear_recent_button").assertDoesNotExist()
    }

    @Test
    fun systemSettingsSearchProvider_ranksTitleOverKeywordsNormalizesDiacriticsAndCapsResults() = runBlocking {
        val provider = SystemSettingsSearchProvider(context = composeRule.activity)
        assertTrue(provider.isAvailable)
        assertFalse(provider.requiresPermission)
        assertTrue("Blank query must return emptyList", provider.search("").isEmpty())
        assertTrue("Whitespace query must return emptyList", provider.search("   ").isEmpty())

        // Title match ("Wi-Fi") ranks strictly ahead of keyword match ("Network & internet" has "zona wifi")
        val wifiResults = provider.search("wifi").filterIsInstance<LocalSearchResult.Setting>()
        assertTrue(wifiResults.isNotEmpty())
        assertEquals(Settings.ACTION_WIFI_SETTINGS, wifiResults.first().action)
        assertTrue(wifiResults.size <= SystemSettingsSearchProvider.DEFAULT_MAX_RESULTS)

        // Diacritic-insensitive Spanish keyword searches work seamlessly
        val batteryResults = provider.search("Batería").filterIsInstance<LocalSearchResult.Setting>()
        assertEquals("setting:battery", batteryResults.first().id)

        val brightnessResults = provider.search("brillo").filterIsInstance<LocalSearchResult.Setting>()
        assertEquals(Settings.ACTION_DISPLAY_SETTINGS, brightnessResults.first().action)

        val devResults = provider.search("desarrollador").filterIsInstance<LocalSearchResult.Setting>()
        assertEquals(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, devResults.first().action)

        val infoResults = provider.search("información del teléfono").filterIsInstance<LocalSearchResult.Setting>()
        assertEquals(Settings.ACTION_DEVICE_INFO_SETTINGS, infoResults.first().action)

        // Broad query is capped at 4 results
        val broadResults = provider.search("a")
        assertTrue("Results should be capped at 4", broadResults.size in 1..4)

        // Spanish locale resolves localized titles & subtitles from res/values-es/strings.xml
        val esConfig = android.content.res.Configuration(composeRule.activity.resources.configuration).apply {
            setLocale(java.util.Locale("es"))
        }
        val esContext = composeRule.activity.createConfigurationContext(esConfig)
        val esProvider = SystemSettingsSearchProvider(context = esContext)
        val esDisplay = esProvider.search("pantalla").filterIsInstance<LocalSearchResult.Setting>().first()
        assertEquals("Pantalla y brillo", esDisplay.title)
        assertEquals("Brillo, tema oscuro y tamaño de fuente", esDisplay.subtitle)
        val esAbout = esProvider.search("about phone").filterIsInstance<LocalSearchResult.Setting>().first()
        assertEquals("Información del teléfono", esAbout.title)

        // When PackageManager resolves a real system Settings activity label (e.g. Pixel "Pantalla y toque"),
        // it becomes the primary title and is directly searchable alongside bilingual keywords, while
        // unresolved actions fall back cleanly to @StringRes titleRes.
        val shadowPm = Shadows.shadowOf(composeRule.activity.packageManager)
        val displayActivityInfo = android.content.pm.ActivityInfo().apply {
            packageName = "com.android.settings"
            name = "com.android.settings.DisplaySettings"
            nonLocalizedLabel = "Pantalla y toque"
        }
        val displayResolveInfo = android.content.pm.ResolveInfo().apply {
            activityInfo = displayActivityInfo
            nonLocalizedLabel = "Pantalla y toque"
        }
        shadowPm.addResolveInfoForIntent(Intent(Settings.ACTION_DISPLAY_SETTINGS), displayResolveInfo)

        val pmProvider = SystemSettingsSearchProvider(context = esContext)
        val pmBySystemTitle = pmProvider.search("toque").filterIsInstance<LocalSearchResult.Setting>()
        assertTrue("Expected search to match PackageManager-resolved system label", pmBySystemTitle.isNotEmpty())
        assertEquals(Settings.ACTION_DISPLAY_SETTINGS, pmBySystemTitle.first().action)
        assertEquals("Pantalla y toque", pmBySystemTitle.first().title)

        val pmByBilingualKeyword = pmProvider.search("brightness").filterIsInstance<LocalSearchResult.Setting>().first()
        assertEquals("Pantalla y toque", pmByBilingualKeyword.title)

        val pmFallback = pmProvider.search("bluetooth").filterIsInstance<LocalSearchResult.Setting>().first()
        assertEquals("Bluetooth", pmFallback.title)
    }

    @Test
    fun launchSystemSetting_fallsBackToMainSettingsOnActivityNotFoundOrSecurityException() {
        val attemptedActions = mutableListOf<String>()
        val fakeContext = object : ContextWrapper(composeRule.activity) {
            override fun startActivity(intent: Intent) {
                val action = intent.action.orEmpty()
                attemptedActions += action
                assertTrue(
                    "Settings intent must include FLAG_ACTIVITY_NEW_TASK",
                    (intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0,
                )
                if (action == Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS) {
                    throw SecurityException("Restricted on OEM")
                }
                if (action == Intent.ACTION_POWER_USAGE_SUMMARY) {
                    throw ActivityNotFoundException("Unsupported power usage")
                }
            }
        }

        assertTrue(launchSystemSetting(fakeContext, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
        assertEquals(
            listOf(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, Settings.ACTION_SETTINGS),
            attemptedActions,
        )

        attemptedActions.clear()
        assertTrue(
            launchSystemSetting(
                context = fakeContext,
                action = Intent.ACTION_POWER_USAGE_SUMMARY,
                fallbackAction = Settings.ACTION_BATTERY_SAVER_SETTINGS,
            ),
        )
        assertEquals(
            listOf(Intent.ACTION_POWER_USAGE_SUMMARY, Settings.ACTION_BATTERY_SAVER_SETTINGS),
            attemptedActions,
        )
    }

    @Test
    fun searchMode_displaysSettingsCardBelowTopRowAndLaunchesSettingIntentOnTap() {
        var isDrawerOpen by mutableStateOf(false)
        var searchQuery by mutableStateOf("")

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
                        searchQuery = searchQuery,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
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
                    onOpenAppInfo = { true },
                    onDismissAppActions = {},
                    onResetDock = {},
                )
            }
        }
        composeRule.waitForIdle()

        // Blank search must NOT show the Settings section
        composeRule.onNodeWithTag("open_drawer_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_search_section_settings").assertDoesNotExist()

        // Typing "wifi" shows the Settings card with the Wi-Fi entry
        composeRule.onNodeWithTag("drawer_search_input").performTextInput("wifi")
        composeRule.waitUntil(timeoutMillis = 2_000L) {
            runCatching {
                composeRule.onNodeWithTag("local_search_section_settings").assertIsDisplayed()
                composeRule.onNodeWithTag("local_search_item_setting:wifi").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }

        // Tapping Wi-Fi launches Settings.ACTION_WIFI_SETTINGS with FLAG_ACTIVITY_NEW_TASK and clears focus
        composeRule.onNodeWithTag("local_search_item_setting:wifi").performClick()
        composeRule.waitForIdle()

        val startedIntent = Shadows.shadowOf(composeRule.activity).nextStartedActivity
        assertNotNull("Expected settings activity intent to be launched", startedIntent)
        assertEquals(Settings.ACTION_WIFI_SETTINGS, startedIntent.action)
        assertTrue((startedIntent.flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
        composeRule.onNodeWithTag("drawer_search_input").assertIsNotFocused()
    }

    @Test
    fun searchHistory_persistsUpToSevenDeduplicatesLruAndFiltersUninstalledApps() {
        var history = emptyList<SearchHistoryEntry>()
        val entries = listOf(
            SearchHistoryEntry(SearchHistoryDestinationType.APP, "Camera", sampleApps[0].componentKey, packageName = sampleApps[0].packageName),
            SearchHistoryEntry(SearchHistoryDestinationType.SETTING, "Wi-Fi", Settings.ACTION_WIFI_SETTINGS),
            SearchHistoryEntry(SearchHistoryDestinationType.APP, "CamScanner", sampleApps[1].componentKey, packageName = sampleApps[1].packageName),
            SearchHistoryEntry(SearchHistoryDestinationType.SETTING, "Display & brightness", Settings.ACTION_DISPLAY_SETTINGS),
            SearchHistoryEntry(SearchHistoryDestinationType.APP, "Open Camera", sampleApps[2].componentKey, packageName = sampleApps[2].packageName),
            SearchHistoryEntry(SearchHistoryDestinationType.SETTING, "Battery", Intent.ACTION_POWER_USAGE_SUMMARY, fallbackTarget = Settings.ACTION_BATTERY_SAVER_SETTINGS),
            SearchHistoryEntry(SearchHistoryDestinationType.APP, "Álbumes", sampleApps[3].componentKey, packageName = sampleApps[3].packageName),
            SearchHistoryEntry(SearchHistoryDestinationType.APP, "Notes", sampleApps[4].componentKey, packageName = sampleApps[4].packageName),
        )
        entries.forEach { entry ->
            history = LauncherPreferencesRepository.updateSearchHistory(history, entry)
        }

        // Capped at 7 in most-recent-first order (entries[0] evicted)
        assertEquals(7, history.size)
        assertEquals(entries[7].dedupeKey, history[0].dedupeKey)
        assertEquals(entries[1].dedupeKey, history[6].dedupeKey)

        // Re-opening an already-present destination moves it to index 0 with zero duplicates
        history = LauncherPreferencesRepository.updateSearchHistory(history, entries[3])
        assertEquals(7, history.size)
        assertEquals(entries[3].dedupeKey, history[0].dedupeKey)
        assertEquals(1, history.count { it.dedupeKey == entries[3].dedupeKey })

        // JSON roundtrip preserves type, label, target, fallbackTarget, and packageName
        val encoded = LauncherPreferencesRepository.encodeSearchHistoryJson(history)
        assertEquals(history, LauncherPreferencesRepository.decodeSearchHistoryJson(encoded))

        // Uninstalled apps are automatically excluded while settings remain
        val installedWithoutAlbums = sampleApps.filterNot { it.packageName == sampleApps[3].packageName }
        val resolved = LauncherPreferencesRepository.resolveSearchHistory(
            savedEntries = history,
            installedApps = installedWithoutAlbums,
        )
        assertEquals(6, resolved.size)
        assertFalse(resolved.any { it.packageName == sampleApps[3].packageName })
        assertTrue(resolved.any { it.type == SearchHistoryDestinationType.SETTING && it.target == Settings.ACTION_DISPLAY_SETTINGS })
    }

    @Test
    fun searchMode_historyCardShowsThreeExpandableToSevenHidesOnQueryAndLaunchesDestinations() {
        val historySeed = listOf(
            SearchHistoryEntry(SearchHistoryDestinationType.APP, sampleApps[0].label, sampleApps[0].componentKey, packageName = sampleApps[0].packageName),
            SearchHistoryEntry(SearchHistoryDestinationType.SETTING, "Wi-Fi", Settings.ACTION_WIFI_SETTINGS),
            SearchHistoryEntry(SearchHistoryDestinationType.APP, sampleApps[1].label, sampleApps[1].componentKey, packageName = sampleApps[1].packageName),
            SearchHistoryEntry(SearchHistoryDestinationType.SETTING, "Bluetooth", Settings.ACTION_BLUETOOTH_SETTINGS),
            SearchHistoryEntry(SearchHistoryDestinationType.APP, sampleApps[2].label, sampleApps[2].componentKey, packageName = sampleApps[2].packageName),
            SearchHistoryEntry(SearchHistoryDestinationType.APP, sampleApps[4].label, sampleApps[4].componentKey, packageName = sampleApps[4].packageName),
            SearchHistoryEntry(SearchHistoryDestinationType.SETTING, "Display", Settings.ACTION_DISPLAY_SETTINGS),
        )
        var isDrawerOpen by mutableStateOf(false)
        var searchQuery by mutableStateOf("")
        var savedHistory by mutableStateOf<List<SearchHistoryEntry>>(emptyList())
        val launchedApps = mutableListOf<String>()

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
                        searchQuery = searchQuery,
                        searchHistory = savedHistory,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { app ->
                        launchedApps += app.packageName
                        true
                    },
                    onAppLongClick = {},
                    onOpenDrawer = { isDrawerOpen = true },
                    onCloseDrawer = { isDrawerOpen = false },
                    onSearchQueryChanged = { searchQuery = it },
                    onRecordSearchHistory = { entry ->
                        savedHistory = LauncherPreferencesRepository.updateSearchHistory(savedHistory, entry)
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

        // 1. Empty history -> section is completely hidden
        composeRule.onNodeWithTag("open_drawer_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_search_history_section").assertDoesNotExist()

        // 2. Populate 7 history entries -> shows first 3 by default (4 hidden) and displays "See more" toggle
        savedHistory = historySeed
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_search_history_section").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_history_item_${historySeed[0].dedupeKey}").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_history_item_${historySeed[2].dedupeKey}").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_history_item_${historySeed[3].dedupeKey}").assertDoesNotExist()
        composeRule.onNodeWithTag("local_search_history_item_${historySeed[4].dedupeKey}").assertDoesNotExist()
        composeRule.onNodeWithTag("local_search_history_item_${historySeed[5].dedupeKey}").assertDoesNotExist()
        composeRule.onNodeWithTag("local_search_history_item_${historySeed[6].dedupeKey}").assertDoesNotExist()
        composeRule.onNodeWithTag("local_search_history_toggle_button").performScrollTo().assertIsDisplayed()

        // 3. Tap "See more" -> expands to show all 7 entries; tap "Show less" -> collapses back to 3
        composeRule.onNodeWithTag("local_search_history_toggle_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_search_history_item_${historySeed[3].dedupeKey}").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_history_item_${historySeed[4].dedupeKey}").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_history_item_${historySeed[5].dedupeKey}").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_history_item_${historySeed[6].dedupeKey}").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("local_search_history_toggle_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_search_history_item_${historySeed[3].dedupeKey}").assertDoesNotExist()
        composeRule.onNodeWithTag("local_search_history_item_${historySeed[6].dedupeKey}").assertDoesNotExist()

        // 4. Typing a query hides history card so search results have full focus
        composeRule.onNodeWithTag("drawer_search_input").performTextInput("wifi")
        composeRule.waitUntil(timeoutMillis = 2_000L) {
            runCatching {
                composeRule.onNodeWithTag("local_search_section_settings").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag("local_search_history_section").assertDoesNotExist()

        // 5. Clearing query restores history; tapping Wi-Fi entry launches its Intent and moves it to index 0
        searchQuery = ""
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_search_history_section").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_history_item_${historySeed[1].dedupeKey}").performClick()
        composeRule.waitForIdle()

        val startedIntent = Shadows.shadowOf(composeRule.activity).nextStartedActivity
        assertNotNull("Expected setting Intent from history tap", startedIntent)
        assertEquals(Settings.ACTION_WIFI_SETTINGS, startedIntent.action)
        assertEquals(historySeed[1].dedupeKey, savedHistory.first().dedupeKey)

        // 6. Tapping an App entry in history launches that app and moves it to index 0
        composeRule.onNodeWithTag("local_search_history_item_${historySeed[2].dedupeKey}").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(sampleApps[1].packageName), launchedApps)
        assertEquals(historySeed[2].dedupeKey, savedHistory.first().dedupeKey)
    }

    @Test
    fun searchMode_recordsRecentAppsLaunchedFromDockWithoutModifyingSearchHistory() {
        val dockApps = sampleApps.take(4)
        var isDrawerOpen by mutableStateOf(false)
        var searchQuery by mutableStateOf("")
        var recentKeys by mutableStateOf<List<String>>(emptyList())
        var savedHistory by mutableStateOf<List<SearchHistoryEntry>>(emptyList())

        composeRule.setContent {
            val resolvedRecents = LauncherPreferencesRepository.resolveRecentSearchApps(
                savedKeys = recentKeys,
                installedApps = sampleApps,
            )
            RepixelTheme {
                RepixelLauncherRoot(
                    uiState = LauncherUiState(
                        isLoading = false,
                        allApps = sampleApps,
                        filteredApps = sampleApps,
                        dockSlots = dockApps,
                        dockApps = dockApps,
                        launcherMode = LauncherMode.APP_DRAWER,
                        homeGridSize = HomeGridSize.GRID_4X6,
                        isDrawerOpen = isDrawerOpen,
                        searchQuery = searchQuery,
                        recentSearchApps = resolvedRecents,
                        searchHistory = savedHistory,
                    ),
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = { isDrawerOpen = true },
                    onCloseDrawer = { isDrawerOpen = false },
                    onSearchQueryChanged = { searchQuery = it },
                    onRecordRecentSearchApp = { app ->
                        recentKeys = LauncherPreferencesRepository.updateRecentSearchAppKeys(
                            current = recentKeys,
                            openedKey = app.componentKey,
                        )
                    },
                    onRecordSearchHistory = { entry ->
                        savedHistory = LauncherPreferencesRepository.updateSearchHistory(savedHistory, entry)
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

        // Launch the 3rd dock app directly from the Dock (outside Search)
        val dockThirdApp = dockApps[2]
        composeRule.onNodeWithTag("dock_icon_${dockThirdApp.packageName}").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(dockThirdApp.componentKey), recentKeys)
        assertTrue("Launching outside Search must not modify search history", savedHistory.isEmpty())

        // Open Search with blank query -> launched dock app is first, followed by remaining dock apps without duplicates
        composeRule.onNodeWithTag("open_drawer_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("local_search_recent_item_${dockThirdApp.packageName}").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_recent_item_${dockApps[0].packageName}").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_recent_item_${dockApps[1].packageName}").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_recent_item_${dockApps[3].packageName}").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_history_section").assertDoesNotExist()
    }

    @Test
    fun appShortcutsSearchProvider_cachesIndexPrioritizesLabelOverAppLabelAndNormalizesDiacritics() = runBlocking {
        var loadCalls = 0
        val seededShortcuts = listOf(
            IndexedAppShortcut(
                shortcutId = "new_note",
                packageName = sampleApps[4].packageName,
                appLabel = "Notes",
                label = "Nueva nóta",
                isDynamic = true,
                rank = 0,
            ),
            IndexedAppShortcut(
                shortcutId = "checklist",
                packageName = sampleApps[4].packageName,
                appLabel = "Notas",
                label = "Checklist",
                isDynamic = true,
                rank = 1,
            ),
            IndexedAppShortcut(
                shortcutId = "selfie",
                packageName = sampleApps[0].packageName,
                appLabel = "Camera",
                label = "Take selfie",
                isDynamic = true,
                rank = 0,
            ),
            IndexedAppShortcut(
                shortcutId = "video",
                packageName = sampleApps[0].packageName,
                appLabel = "Camera",
                label = "Record video",
                isDynamic = false,
                rank = 1,
            ),
        )
        val provider = AppShortcutsSearchProvider(
            appsProvider = { sampleApps },
            shortcutsLoader = {
                loadCalls += 1
                AppShortcutsSearchProvider.ShortcutIndexLoadResult(
                    hasHostPermission = true,
                    shortcuts = seededShortcuts,
                )
            },
        )

        // Blank query returns emptyList without hitting loader
        assertTrue(provider.search("").isEmpty())
        assertEquals(0, loadCalls)

        // First non-blank query populates cache; subsequent keystrokes hit memory cache only
        val noteHits = provider.search("nota").filterIsInstance<LocalSearchResult.Shortcut>()
        assertEquals(1, loadCalls)
        assertEquals(listOf("new_note", "checklist"), noteHits.map { it.shortcutId })

        val cameraHits = provider.search("cam").filterIsInstance<LocalSearchResult.Shortcut>()
        assertEquals(1, loadCalls)
        assertEquals(listOf("selfie", "video"), cameraHits.map { it.shortcutId })

        // Explicit force refresh reloads index
        provider.refreshIndex(force = true)
        assertEquals(2, loadCalls)

        // Provider without host permission safely returns emptyList
        val noPermProvider = AppShortcutsSearchProvider(
            appsProvider = { sampleApps },
            shortcutsLoader = {
                AppShortcutsSearchProvider.ShortcutIndexLoadResult(
                    hasHostPermission = false,
                    shortcuts = emptyList(),
                )
            },
        )
        assertTrue(noPermProvider.search("selfie").isEmpty())
    }

    @Test
    fun recentSearchShortcuts_persistsUpToSevenDeduplicatesLruAndFiltersRemovedOrUninstalled() {
        val entries = (1..8).map { i ->
            RecentShortcutEntry(
                packageName = sampleApps[i % sampleApps.size].packageName,
                shortcutId = "sc_$i",
                label = "Action $i",
                appLabel = sampleApps[i % sampleApps.size].label,
            )
        }
        var saved = emptyList<RecentShortcutEntry>()
        entries.forEach { entry ->
            saved = LauncherPreferencesRepository.updateRecentSearchShortcuts(saved, entry)
        }

        // Capped at 7 in most-recent-first order
        assertEquals(7, saved.size)
        assertEquals("sc_8", saved[0].shortcutId)
        assertEquals("sc_2", saved[6].shortcutId)

        // Re-opening moves to index 0 with zero duplicates
        saved = LauncherPreferencesRepository.updateRecentSearchShortcuts(saved, entries[3])
        assertEquals(7, saved.size)
        assertEquals("sc_4", saved[0].shortcutId)
        assertEquals(1, saved.count { it.shortcutId == "sc_4" })

        // JSON roundtrip
        val encoded = LauncherPreferencesRepository.encodeRecentSearchShortcutsJson(saved)
        assertEquals(saved, LauncherPreferencesRepository.decodeRecentSearchShortcutsJson(encoded))

        // Uninstalled apps and removed shortcuts are filtered out automatically
        val installedWithoutNotes = sampleApps.filterNot { it.packageName == sampleApps[4].packageName }
        val liveShortcuts = saved
            .filterNot { it.shortcutId == "sc_6" } // simulate removed shortcut
            .map {
                IndexedAppShortcut(
                    shortcutId = it.shortcutId,
                    packageName = it.packageName,
                    appLabel = it.appLabel,
                    label = it.label,
                )
            }
        val resolved = LauncherPreferencesRepository.resolveRecentSearchShortcuts(
            savedEntries = saved,
            installedApps = installedWithoutNotes,
            availableShortcuts = liveShortcuts,
        )
        assertFalse(resolved.any { it.shortcutId == "sc_6" })
        assertFalse(resolved.any { it.packageName == sampleApps[4].packageName })
    }

    @Test
    fun searchMode_shortcutsLazyRowShowsOnBlankHidesOnQueryAndLaunchesFromSearchOrRecents() {
        val seededShortcuts = listOf(
            IndexedAppShortcut(
                shortcutId = "selfie",
                packageName = sampleApps[0].packageName,
                appLabel = sampleApps[0].label,
                label = "Take selfie",
                isDynamic = true,
                rank = 0,
            ),
            IndexedAppShortcut(
                shortcutId = "scan_doc",
                packageName = sampleApps[1].packageName,
                appLabel = sampleApps[1].label,
                label = "Scan document",
                isDynamic = true,
                rank = 0,
            ),
        )
        val fakeShortcutProvider = AppShortcutsSearchProvider(
            appsProvider = { sampleApps },
            shortcutsLoader = {
                AppShortcutsSearchProvider.ShortcutIndexLoadResult(
                    hasHostPermission = true,
                    shortcuts = seededShortcuts,
                )
            },
        )
        var isDrawerOpen by mutableStateOf(false)
        var searchQuery by mutableStateOf("")
        var savedRecentShortcuts by mutableStateOf<List<RecentShortcutEntry>>(emptyList())
        val launchedShortcutIds = mutableListOf<String>()
        val requestedIconPackages = mutableSetOf<String>()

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
                        searchQuery = searchQuery,
                        recentSearchShortcuts = savedRecentShortcuts,
                    ),
                    loadIcon = { app ->
                        requestedIconPackages += app.packageName
                        null
                    },
                    getCachedIcon = { app ->
                        requestedIconPackages += app.packageName
                        null
                    },
                    onAppClick = { true },
                    onAppLongClick = {},
                    onOpenDrawer = { isDrawerOpen = true },
                    onCloseDrawer = { isDrawerOpen = false },
                    onSearchQueryChanged = { searchQuery = it },
                    onRecordRecentSearchShortcut = { entry ->
                        savedRecentShortcuts = LauncherPreferencesRepository.updateRecentSearchShortcuts(
                            current = savedRecentShortcuts,
                            opened = entry,
                        )
                    },
                    appShortcutsSearchProviderOverride = fakeShortcutProvider,
                    onLaunchShortcutOverride = { shortcut ->
                        launchedShortcutIds += shortcut.shortcutId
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

        // 1. Open SEARCH with blank query and empty recent shortcuts -> shortcuts LazyRow is hidden
        composeRule.onNodeWithTag("open_drawer_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_search_recent_shortcuts_section").assertDoesNotExist()

        // 2. Type "selfie" -> Shortcuts search section appears below top row; recent shortcuts hidden
        composeRule.onNodeWithTag("drawer_search_input").performTextInput("selfie")
        composeRule.waitUntil(timeoutMillis = 2_000L) {
            runCatching {
                composeRule.onNodeWithTag("local_search_section_shortcuts").assertIsDisplayed()
                composeRule.onNodeWithTag("local_search_item_shortcut:${sampleApps[0].packageName}:selfie")
                    .assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag("local_search_recent_shortcuts_section").assertDoesNotExist()

        // 3. Tap matched shortcut -> launches it, clears focus, and persists into recent shortcuts
        composeRule.onNodeWithTag("local_search_item_shortcut:${sampleApps[0].packageName}:selfie").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("selfie"), launchedShortcutIds)
        assertEquals(listOf("selfie"), savedRecentShortcuts.map { it.shortcutId })
        composeRule.onNodeWithTag("drawer_search_input").assertIsNotFocused()

        // 4. Clear query -> recent shortcuts LazyRow appears with the opened shortcut card
        searchQuery = ""
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_search_recent_shortcuts_section").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_recent_shortcuts_row").assertIsDisplayed()
        composeRule.onNodeWithTag("local_search_recent_shortcut_${sampleApps[0].packageName}_selfie")
            .assertIsDisplayed()

        // 5. Add a second recent shortcut and tap the first one in the LazyRow -> launches and moves to index 0
        savedRecentShortcuts = LauncherPreferencesRepository.updateRecentSearchShortcuts(
            current = savedRecentShortcuts,
            opened = RecentShortcutEntry(
                packageName = sampleApps[1].packageName,
                shortcutId = "scan_doc",
                label = "Scan document",
                appLabel = sampleApps[1].label,
            ),
        )
        composeRule.waitForIdle()
        assertEquals(listOf("scan_doc", "selfie"), savedRecentShortcuts.map { it.shortcutId })

        composeRule.onNodeWithTag("local_search_recent_shortcut_${sampleApps[0].packageName}_selfie").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("selfie", "selfie"), launchedShortcutIds)
        assertEquals(listOf("selfie", "scan_doc"), savedRecentShortcuts.map { it.shortcutId })
        assertTrue(
            "Expected parent app icon to be requested via launcher cache/loader",
            sampleApps[0].packageName in requestedIconPackages,
        )
    }

    @Test
    fun computeFuzzyScore_enforcesTierPriorityNormalizationSubsequenceAndDamerauLevenshtein() {
        // Normalization: case, accents/diacritics, and extra spaces
        assertEquals(FuzzySearchScores.EXACT, computeFuzzyScore("  BATERÍA  ", "bateria"))
        assertEquals(FuzzySearchScores.EXACT, computeFuzzyScore("modo   oscuro", "Modo oscuro"))

        // Strict tier ordering: exact > prefix > contains > subsequence > fuzzy
        val exact = computeFuzzyScore("chrome", "Chrome")!!
        val prefix = computeFuzzyScore("chr", "Chrome")!!
        val contains = computeFuzzyScore("hro", "Chrome")!!
        val subsequence = computeFuzzyScore("wtsp", "WhatsApp")!!
        val fuzzyTransposition = computeFuzzyScore("chorme", "Chrome")!!

        assertEquals(FuzzySearchScores.EXACT, exact)
        assertEquals(FuzzySearchScores.PREFIX, prefix)
        assertEquals(FuzzySearchScores.CONTAINS, contains)
        assertTrue("Expected exact > prefix > contains > subsequence > fuzzy", exact > prefix)
        assertTrue(prefix > contains)
        assertTrue(contains > subsequence)
        assertTrue(subsequence > fuzzyTransposition)
        assertTrue(fuzzyTransposition in 100..FuzzySearchScores.FUZZY)

        // Subsequence abbreviations
        assertNotNull("Expected 'cfg' subsequence to match 'Configuración'", computeFuzzyScore("cfg", "Configuración"))
        assertNotNull("Expected 'wtsp' subsequence to match 'WhatsApp'", computeFuzzyScore("wtsp", "WhatsApp"))

        // Damerau-Levenshtein: adjacent transposition counts as 1 error even when maxEdits = 1
        val singleEditConfig = FuzzySearchConfig(enabled = true, minQueryLength = 3, maxEdits = 1)
        assertNotNull(
            "Adjacent transposition 'chorme' -> 'Chrome' must count as 1 edit",
            computeFuzzyScore("chorme", "Chrome", singleEditConfig),
        )
        // 2-edit typo fails under maxEdits = 1, succeeds on 6+ letter word under maxEdits = 2
        assertNull(computeFuzzyScore("cxromz", "Chrome", singleEditConfig))
        val twoEditConfig = FuzzySearchConfig(enabled = true, minQueryLength = 3, maxEdits = 2)
        assertNotNull(computeFuzzyScore("cxromz", "Chrome", twoEditConfig))

        // Word length cap: 3–5 letter words allow at most 1 error even when maxEdits = 2
        assertNotNull("1 edit on 5-letter word 'Notes' allowed", computeFuzzyScore("notse", "Notes", twoEditConfig))
        assertNull("2 edits on 5-letter word 'Notes' must be rejected", computeFuzzyScore("nxtxs", "Notes", twoEditConfig))

        // Min query length gate
        val strictMinLenConfig = FuzzySearchConfig(enabled = true, minQueryLength = 5, maxEdits = 2)
        assertNull("4-char typo query blocked when minQueryLength = 5", computeFuzzyScore("wiif", "Wi-Fi", strictMinLenConfig))
        assertNotNull("4-char typo query allowed when minQueryLength = 3", computeFuzzyScore("wiif", "Wi-Fi", twoEditConfig))

        // maxEdits = 0 disables edit-distance matches while keeping subsequence & direct matches
        val zeroEditConfig = FuzzySearchConfig(enabled = true, minQueryLength = 3, maxEdits = 0)
        assertNull(computeFuzzyScore("chorme", "Chrome", zeroEditConfig))
        assertNotNull(computeFuzzyScore("wtsp", "WhatsApp", zeroEditConfig))

        // Disabling fuzzy search turns off subsequence & Damerau-Levenshtein while keeping exact/prefix/contains
        val disabledConfig = FuzzySearchConfig(enabled = false)
        assertNull(computeFuzzyScore("wtsp", "WhatsApp", disabledConfig))
        assertNull(computeFuzzyScore("chorme", "Chrome", disabledConfig))
        assertEquals(FuzzySearchScores.EXACT, computeFuzzyScore("chrome", "Chrome", disabledConfig))
        assertEquals(FuzzySearchScores.PREFIX, computeFuzzyScore("chr", "Chrome", disabledConfig))
        assertEquals(FuzzySearchScores.CONTAINS, computeFuzzyScore("hro", "Chrome", disabledConfig))
    }

    @Test
    fun allThreeProviders_shareFuzzyMatcherWithPerWordMultiWordScoringAndLiveDebugConfig() = runBlocking {
        var liveConfig = FuzzySearchConfig(enabled = true, minQueryLength = 3, maxEdits = 2)

        // 1. InstalledAppsSearchProvider: abbreviations + typos without breaking exact priority
        val apps = listOf(
            AppInfo("Chrome", "com.android.chrome", "MainActivity"),
            AppInfo("Chorme Tool", "com.example.chormetool", "MainActivity"),
            AppInfo("WhatsApp", "com.whatsapp", "MainActivity"),
            AppInfo("Configuración", "com.android.settings", "MainActivity"),
        )
        val appsProvider = InstalledAppsSearchProvider(
            appsProvider = { apps },
            fuzzyConfigProvider = { liveConfig },
        )
        val chormeHits = appsProvider.searchSync("chorme")
        assertEquals("Direct prefix 'Chorme Tool' must rank ahead of fuzzy 'Chrome'", "Chorme Tool", chormeHits.first().title)
        assertTrue("Fuzzy transposition must still find 'Chrome'", chormeHits.any { it.title == "Chrome" })
        assertEquals(listOf("WhatsApp"), appsProvider.searchSync("wtsp").map { it.title })
        assertEquals(listOf("Configuración"), appsProvider.searchSync("cfg").map { it.title })

        // Live toggle off immediately disables fuzzy results
        liveConfig = FuzzySearchConfig(enabled = false)
        assertTrue(appsProvider.searchSync("wtsp").isEmpty())
        assertEquals(listOf("Chorme Tool"), appsProvider.searchSync("chorme").map { it.title })
        liveConfig = FuzzySearchConfig(enabled = true, minQueryLength = 3, maxEdits = 2)

        // 2. SystemSettingsSearchProvider: per-word fuzzy matching on long multi-word labels & keywords
        val settingsProvider = SystemSettingsSearchProvider(
            context = composeRule.activity,
            fuzzyConfigProvider = { liveConfig },
        )
        val typoDisplay = settingsProvider.searchSync("displya")
        assertEquals(Settings.ACTION_DISPLAY_SETTINGS, typoDisplay.first().action)

        val typoBluetooth = settingsProvider.searchSync("bluetoth")
        assertEquals(Settings.ACTION_BLUETOOTH_SETTINGS, typoBluetooth.first().action)

        val typoDeveloper = settingsProvider.searchSync("desarollador")
        assertEquals(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, typoDeveloper.first().action)

        // 3. AppShortcutsSearchProvider: per-word fuzzy matching on multi-word shortcut labels
        val shortcutsProvider = AppShortcutsSearchProvider(
            appsProvider = { sampleApps },
            shortcutsLoader = {
                AppShortcutsSearchProvider.ShortcutIndexLoadResult(
                    hasHostPermission = true,
                    shortcuts = listOf(
                        IndexedAppShortcut(
                            shortcutId = "selfie",
                            packageName = sampleApps[0].packageName,
                            appLabel = "Camera",
                            label = "Take selfie portrait",
                            isDynamic = true,
                            rank = 0,
                        ),
                        IndexedAppShortcut(
                            shortcutId = "scan",
                            packageName = sampleApps[1].packageName,
                            appLabel = "CamScanner",
                            label = "Scan PDF document",
                            isDynamic = true,
                            rank = 1,
                        ),
                    ),
                )
            },
            fuzzyConfigProvider = { liveConfig },
        )
        val typoShortcutHits = shortcutsProvider.search("slefie").filterIsInstance<LocalSearchResult.Shortcut>()
        assertEquals(listOf("selfie"), typoShortcutHits.map { it.shortcutId })

        val docTypoHits = shortcutsProvider.search("documnet").filterIsInstance<LocalSearchResult.Shortcut>()
        assertEquals(listOf("scan"), docTypoHits.map { it.shortcutId })

        // DebugFlags clamping verification
        assertEquals(2, DebugFlags.normalizeFuzzyMinQueryLength(1))
        assertEquals(5, DebugFlags.normalizeFuzzyMinQueryLength(9))
        assertEquals(0, DebugFlags.normalizeFuzzyMaxEdits(-1))
        assertEquals(2, DebugFlags.normalizeFuzzyMaxEdits(4))
    }
}
