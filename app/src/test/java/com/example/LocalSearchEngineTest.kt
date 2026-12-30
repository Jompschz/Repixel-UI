package com.example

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
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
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
import com.example.ui.theme.RepixelTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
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
}
