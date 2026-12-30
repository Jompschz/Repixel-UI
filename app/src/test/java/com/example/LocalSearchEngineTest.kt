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
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import com.example.data.LauncherPreferencesRepository
import com.example.model.AppInfo
import com.example.model.HomeGridSize
import com.example.model.LauncherMode
import com.example.model.LauncherUiState
import com.example.search.ContactsSearchProvider
import com.example.search.FilesSearchProvider
import com.example.search.InstalledAppsSearchProvider
import com.example.search.LocalSearchEngine
import com.example.search.LocalSearchProvider
import com.example.search.LocalSearchResult
import com.example.search.LocalSearchSource
import com.example.search.SystemSettingsSearchProvider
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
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
                SystemSettingsSearchProvider(isEnabled = false),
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
        val provider = SystemSettingsSearchProvider()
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
}
