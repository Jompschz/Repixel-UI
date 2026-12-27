package com.example

import android.app.Application
import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.AuraSignalStore
import com.example.data.LauncherPreferencesRepository
import com.example.model.AppAuraRecord
import com.example.model.AppIconSizeOption
import com.example.model.AppInfo
import com.example.model.AuraColorMode
import com.example.model.AuraSettings
import com.example.model.AuraStyle
import com.example.model.AuraSurface
import com.example.model.AuraVisualState
import com.example.model.HomeContextMenuState
import com.example.model.HomeGridSize
import com.example.model.HomeItemPlacement
import com.example.model.IconShape
import com.example.model.LauncherMode
import com.example.model.SearchSpherePosition
import com.example.model.ThemeMode
import com.example.ui.components.AppIconGraphic
import com.example.ui.components.HomeIconContextMenu
import com.example.ui.components.LocalAppAuraMap
import com.example.ui.components.LocalAuraSettings
import com.example.ui.components.resolveAuraColor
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-420dpi")
class AuraFeatureTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val messagingApp = AppInfo(
        label = "Messages",
        packageName = "com.example.messages",
        activityName = "MainActivity",
    )

    private val musicApp = AppInfo(
        label = "Music",
        packageName = "com.example.music",
        activityName = "PlayerActivity",
    )

    private val samplePlacement = HomeItemPlacement(
        packageName = messagingApp.packageName,
        componentKey = messagingApp.componentKey,
        page = 0,
        column = 0,
        row = 0,
    )

    @Before
    fun setUp() {
        AuraSignalStore.clearAll()
    }

    @After
    fun tearDown() {
        AuraSignalStore.clearAll()
    }

    @Test
    fun auraSignalStore_updatesAndClearsNotificationsWhilePreservingActiveMedia() {
        AuraSignalStore.updateRecord(
            packageName = musicApp.packageName,
            record = AppAuraRecord(
                notificationCount = 2,
                isPriority = false,
                isMediaPlaying = true,
                latestTitle = "Now Playing",
                latestText = "Track 01",
            ),
        )

        var stored = AuraSignalStore.records.value[musicApp.packageName]
        assertEquals(2, stored?.notificationCount)
        assertEquals(AuraVisualState.NOTIFICATION, stored?.resolveVisualState(mediaPlaybackEnabled = true))

        // Clearing notifications removes notification metadata/count while keeping active media playback
        AuraSignalStore.clearNotifications(musicApp.packageName)
        stored = AuraSignalStore.records.value[musicApp.packageName]
        assertEquals(0, stored?.notificationCount)
        assertTrue(stored?.isMediaPlaying == true)
        assertNull(stored?.latestTitle)
        assertEquals(AuraVisualState.MEDIA, stored?.resolveVisualState(mediaPlaybackEnabled = true))
        assertEquals(AuraVisualState.NONE, stored?.resolveVisualState(mediaPlaybackEnabled = false))

        AuraSignalStore.clearAppAura(musicApp.packageName)
        assertNull(AuraSignalStore.records.value[musicApp.packageName])
    }

    @Test
    fun resolveAuraColor_matchesMonetAppIconAndPriorityModes() {
        val primary = Color(0xFF6750A4)
        val secondary = Color(0xFF625B71)
        val tertiary = Color(0xFF7D5260)
        val appDominant = Color(0xFF00AAFF)

        assertEquals(
            primary,
            resolveAuraColor(
                auraState = AuraVisualState.NOTIFICATION,
                colorMode = AuraColorMode.MONET,
                primaryColor = primary,
                secondaryColor = secondary,
                tertiaryColor = tertiary,
                appIconDominantColor = appDominant,
            ),
        )
        assertEquals(
            appDominant,
            resolveAuraColor(
                auraState = AuraVisualState.PRIORITY,
                colorMode = AuraColorMode.APP_ICON,
                primaryColor = primary,
                secondaryColor = secondary,
                tertiaryColor = tertiary,
                appIconDominantColor = appDominant,
            ),
        )
        assertEquals(
            tertiary,
            resolveAuraColor(
                auraState = AuraVisualState.PRIORITY,
                colorMode = AuraColorMode.PRIORITY,
                primaryColor = primary,
                secondaryColor = secondary,
                tertiaryColor = tertiary,
                priorityAccentColor = tertiary,
                appIconDominantColor = appDominant,
            ),
        )
        assertEquals(
            secondary,
            resolveAuraColor(
                auraState = AuraVisualState.MEDIA,
                colorMode = AuraColorMode.PRIORITY,
                primaryColor = primary,
                secondaryColor = secondary,
                tertiaryColor = tertiary,
                appIconDominantColor = appDominant,
            ),
        )
    }

    @Test
    fun preferencesRepository_persistsAllAuraSettingsWithExpectedDefaults() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val repo = LauncherPreferencesRepository(context)

        val initial = repo.auraSettings.first()
        assertEquals(false, initial.enabled)
        assertEquals(AuraStyle.SOFT, initial.style)
        assertEquals(AuraColorMode.MONET, initial.colorMode)
        assertEquals(true, initial.mediaPlaybackEnabled)
        assertEquals(true, initial.showInDrawer)
        assertEquals(true, initial.pulseEnabled)

        repo.setNotificationAuraEnabled(true)
        repo.setAuraStyle(AuraStyle.CRISP)
        repo.setAuraColorMode(AuraColorMode.PRIORITY)
        repo.setAuraMediaPlayback(false)
        repo.setAuraShowInDrawer(false)
        repo.setAuraPulseEnabled(false)

        val updated = repo.auraSettings.first()
        assertEquals(true, updated.enabled)
        assertEquals(AuraStyle.CRISP, updated.style)
        assertEquals(AuraColorMode.PRIORITY, updated.colorMode)
        assertEquals(false, updated.mediaPlaybackEnabled)
        assertEquals(false, updated.showInDrawer)
        assertEquals(false, updated.pulseEnabled)

        // Reset to defaults so other tests in the process see clean defaults
        repo.setNotificationAuraEnabled(false)
        repo.setAuraStyle(AuraStyle.SOFT)
        repo.setAuraColorMode(AuraColorMode.MONET)
        repo.setAuraMediaPlayback(true)
        repo.setAuraShowInDrawer(true)
        repo.setAuraPulseEnabled(true)
    }

    @Test
    fun settingsMainMenu_displaysDedicatedAuraCategoryOutsideDebugAndNavigatesToAuraSettings() {
        composeRule.setContent {
            var route by remember { mutableStateOf(SettingsRoute.MAIN) }
            var auraSettings by remember { mutableStateOf(AuraSettings()) }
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
                    onToggleAuraEnabled = { auraSettings = auraSettings.copy(enabled = it) },
                    onSelectAuraStyle = { auraSettings = auraSettings.copy(style = it) },
                    onSelectAuraColorMode = { auraSettings = auraSettings.copy(colorMode = it) },
                    onToggleAuraMediaPlayback = { auraSettings = auraSettings.copy(mediaPlaybackEnabled = it) },
                    onToggleAuraShowInDrawer = { auraSettings = auraSettings.copy(showInDrawer = it) },
                    onToggleAuraPulseEnabled = { auraSettings = auraSettings.copy(pulseEnabled = it) },
                    currentRouteOverride = route,
                    onRouteChange = { route = it },
                )
            }
        }

        val auraCard = composeRule.onNodeWithTag("settings_category_aura").assertIsDisplayed()
        composeRule.onNodeWithTag("aura_experimental_badge", useUnmergedTree = true).assertIsDisplayed()
        val debugHeader = composeRule.onNodeWithTag("settings_debug_header").performScrollTo()
        // Aura category appears in main menu above Debug section
        assertTrue(auraCard.getBoundsInRoot().bottom < debugHeader.getBoundsInRoot().top)

        composeRule.onNodeWithTag("settings_category_aura").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("aura_enable_card").assertIsDisplayed()
        composeRule.onNodeWithTag("aura_enable_switch").assertIsOff().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("aura_enable_switch").assertIsOn()

        composeRule.onNodeWithTag("aura_live_preview_card").assertIsDisplayed()
        composeRule.onNodeWithTag("aura_preview_chip_priority").performClick()
        composeRule.onNodeWithTag("aura_preview_chip_media").performClick()

        composeRule.onNodeWithTag("aura_style_crisp_option").performScrollTo().performClick()
        composeRule.onNodeWithTag("aura_color_priority_option").performScrollTo().performClick()
        composeRule.onNodeWithTag("aura_media_playback_switch").performScrollTo().assertIsOn().performClick()
        composeRule.onNodeWithTag("aura_media_playback_switch").assertIsOff()
        composeRule.onNodeWithTag("aura_show_in_drawer_switch").performScrollTo().assertIsOn().performClick()
        composeRule.onNodeWithTag("aura_show_in_drawer_switch").assertIsOff()
        composeRule.onNodeWithTag("aura_pulse_enabled_switch").performScrollTo().assertIsOn().performClick()
        composeRule.onNodeWithTag("aura_pulse_enabled_switch").assertIsOff()
        composeRule.onNodeWithTag("aura_compliance_notice_card").assertDoesNotExist()
        composeRule.onNodeWithTag("aura_notification_access_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("aura_notification_access_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun contextMenu_showsQuickPreviewAndClearsNotificationsOnlyWhenAuraEnabled() {
        var clearedApp: AppInfo? = null
        var dismissed = false

        // When Aura is disabled, preview card does not exist
        composeRule.setContent {
            var auraOn by remember { mutableStateOf(true) }
            RepixelTheme(darkTheme = true, dynamicColor = false) {
                HomeIconContextMenu(
                    menuState = HomeContextMenuState(
                        app = messagingApp,
                        placement = samplePlacement,
                        anchorBounds = Rect(200f, 520f, 340f, 660f),
                    ),
                    onAppInfo = {},
                    onEditShape = {},
                    onRemoveFromHome = {},
                    onUninstall = {},
                    onDismiss = { dismissed = true },
                    shortcutsOverride = emptyList(),
                    auraEnabled = auraOn,
                    auraRecord = AppAuraRecord(
                        notificationCount = 3,
                        isPriority = true,
                        isMediaPlaying = false,
                        latestTitle = "Alex",
                        latestText = "Are we still on for coffee?",
                    ),
                    onClearAppNotifications = { app ->
                        clearedApp = app
                        auraOn = false
                    },
                )
            }
        }

        composeRule.onNodeWithTag("context_menu_aura_preview_card").assertIsDisplayed()
        composeRule.onNodeWithText("Alex").assertIsDisplayed()
        composeRule.onNodeWithText("Are we still on for coffee?").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_clear_aura").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(messagingApp.packageName, clearedApp?.packageName)
        assertTrue(dismissed)
    }

    @Test
    fun contextMenu_hidesAuraPreviewCardWhenAuraDisabled() {
        composeRule.setContent {
            RepixelTheme(darkTheme = true, dynamicColor = false) {
                HomeIconContextMenu(
                    menuState = HomeContextMenuState(
                        app = messagingApp,
                        placement = samplePlacement,
                        anchorBounds = Rect(200f, 520f, 340f, 660f),
                    ),
                    onAppInfo = {},
                    onEditShape = {},
                    onRemoveFromHome = {},
                    onUninstall = {},
                    onDismiss = {},
                    shortcutsOverride = emptyList(),
                    auraEnabled = false,
                    auraRecord = AppAuraRecord(
                        notificationCount = 2,
                        isPriority = false,
                        latestTitle = "Alex",
                        latestText = "Ping",
                    ),
                )
            }
        }

        composeRule.onNodeWithTag("context_menu_top_capsules").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_aura_preview_card").assertDoesNotExist()
    }

    @Test
    fun homeAndDrawers_renderSafelyWithActiveMediaAndPriorityAuraWithoutCrash() {
        val auraMap = mapOf(
            messagingApp.packageName to AppAuraRecord(
                notificationCount = 2,
                isPriority = true,
                latestTitle = "Alex",
                latestText = "Hello",
            ),
            musicApp.packageName to AppAuraRecord(
                notificationCount = 0,
                isMediaPlaying = true,
            ),
        )
        val settings = AuraSettings(
            enabled = true,
            style = AuraStyle.SOFT,
            colorMode = AuraColorMode.PRIORITY,
            mediaPlaybackEnabled = true,
            showInDrawer = true,
            pulseEnabled = true,
        )

        composeRule.setContent {
            RepixelTheme(darkTheme = true, dynamicColor = false) {
                CompositionLocalProvider(
                    LocalAuraSettings provides settings,
                    LocalAppAuraMap provides auraMap,
                ) {
                    AppIconGraphic(
                        app = musicApp,
                        loadIcon = { null },
                        getCachedIcon = { null },
                        size = 56.dp,
                        auraSurface = AuraSurface.HOME_OR_DOCK,
                    )
                    OptimizedAppDrawer(
                        apps = OptimizedAppList(listOf(messagingApp, musicApp)),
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
                    )
                }
            }
        }

        composeRule.onNodeWithTag("grid_icon_${messagingApp.packageName}").assertIsDisplayed()
        composeRule.onNodeWithTag("grid_icon_${musicApp.packageName}").assertIsDisplayed()
    }

    @Test
    fun classicDrawerOverlay_rendersCleanlyWithAuraSettingsEnabledAndShowInDrawerFalse() {
        val auraMap = mapOf(
            messagingApp.packageName to AppAuraRecord(notificationCount = 1, isPriority = true),
        )
        val settings = AuraSettings(
            enabled = true,
            style = AuraStyle.CRISP,
            colorMode = AuraColorMode.MONET,
            showInDrawer = false,
        )

        composeRule.setContent {
            RepixelTheme(darkTheme = false, dynamicColor = false) {
                CompositionLocalProvider(
                    LocalAuraSettings provides settings,
                    LocalAppAuraMap provides auraMap,
                ) {
                    AppDrawerOverlay(
                        apps = listOf(messagingApp, musicApp),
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
                    )
                }
            }
        }

        composeRule.onNodeWithTag("grid_icon_${messagingApp.packageName}", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("grid_icon_${musicApp.packageName}", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun notificationListener_detectsPriorityMessagesAndActiveMediaPlayback() {
        val context = ApplicationProvider.getApplicationContext<Application>()

        val chatNotification = android.app.Notification.Builder(context)
            .setContentTitle("Sam")
            .setContentText("Meet at 6?")
            .setCategory(android.app.Notification.CATEGORY_MESSAGE)
            .build()
        val summaryNotification = android.app.Notification.Builder(context)
            .setContentTitle("2 messages")
            .setGroupSummary(true)
            .setGroup("chats")
            .build()
        val transportNotification = android.app.Notification.Builder(context)
            .setContentTitle("Lofi Mix")
            .setCategory(android.app.Notification.CATEGORY_TRANSPORT)
            .build()

        val msgSbn = android.service.notification.StatusBarNotification(
            messagingApp.packageName,
            messagingApp.packageName,
            1,
            null,
            0,
            0,
            0,
            chatNotification,
            android.os.Process.myUserHandle(),
            1000L,
        )
        val summarySbn = android.service.notification.StatusBarNotification(
            messagingApp.packageName,
            messagingApp.packageName,
            2,
            null,
            0,
            0,
            0,
            summaryNotification,
            android.os.Process.myUserHandle(),
            1100L,
        )
        val mediaSbn = android.service.notification.StatusBarNotification(
            musicApp.packageName,
            musicApp.packageName,
            3,
            null,
            0,
            0,
            0,
            transportNotification,
            android.os.Process.myUserHandle(),
            1200L,
        )

        val records = com.example.service.AuraNotificationListenerService.computeAuraRecords(
            selfPackageName = context.packageName,
            notifications = listOf(msgSbn, summarySbn, mediaSbn),
            mediaControllerStatesByPackage = mapOf(
                musicApp.packageName to android.media.session.PlaybackState.STATE_PLAYING,
            ),
        )

        val msgRecord = records[messagingApp.packageName]
        assertEquals(1, msgRecord?.notificationCount)
        assertTrue(msgRecord?.isPriority == true)
        assertEquals("Sam", msgRecord?.latestTitle)
        assertEquals("Meet at 6?", msgRecord?.latestText)

        val mediaRecord = records[musicApp.packageName]
        assertEquals(0, mediaRecord?.notificationCount)
        assertTrue(mediaRecord?.isMediaPlaying == true)
        assertEquals(AuraVisualState.MEDIA, mediaRecord?.resolveVisualState(mediaPlaybackEnabled = true))
    }
}
