package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.model.AppInfo
import com.example.model.HomeContextMenuState
import com.example.model.HomeItemPlacement
import com.example.ui.components.AppShortcutItem
import com.example.ui.components.HomeIconContextMenu
import com.example.ui.theme.RepixelTheme
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HomeIconContextMenuTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleApp = AppInfo(
        label = "Camera",
        packageName = "com.example.camera",
        activityName = "MainActivity",
    )

    private val samplePlacement = HomeItemPlacement(
        packageName = sampleApp.packageName,
        componentKey = sampleApp.componentKey,
        page = 0,
        column = 1,
        row = 2,
    )

    @Test
    fun homeContextMenu_showsAllThreeBlocksAndKeepsMainCardAnchoredWhenShortcutsExpand() {
        val shortcuts = listOf(
            AppShortcutItem(id = "selfie", label = "Take selfie"),
            AppShortcutItem(id = "video", label = "Record video"),
        )
        var launchedShortcut: AppShortcutItem? = null
        var dismissed = false

        composeRule.setContent {
            RepixelTheme(darkTheme = true, dynamicColor = false) {
                var visible by remember { mutableStateOf(true) }
                if (visible) {
                    HomeIconContextMenu(
                        menuState = HomeContextMenuState(
                            app = sampleApp,
                            placement = samplePlacement,
                            anchorBounds = Rect(40f, 500f, 140f, 640f),
                        ),
                        onAppInfo = {},
                        onEditShape = {},
                        onRemoveFromHome = {},
                        onUninstall = {},
                        onDismiss = {
                            dismissed = true
                            visible = false
                        },
                        shortcutsOverride = shortcuts,
                        onLaunchShortcut = { launchedShortcut = it },
                    )
                }
            }
        }

        // Secondary utility pill (Edit shape | App info) + Main card (Remove from Home)
        composeRule.onNodeWithTag("context_menu_top_capsules").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_icon_shape").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_app_info").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_main_card").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_remove_home").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_add_home").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_uninstall").assertDoesNotExist()

        // Shortcuts pill collapsed by default
        composeRule.onNodeWithTag("context_menu_shortcuts_card").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_shortcuts_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_shortcuts_list").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_caret").assertIsDisplayed()

        // Expand shortcuts -> shortcuts appear while main card stays anchored with the caret
        composeRule.onNodeWithTag("context_menu_shortcuts_toggle").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("context_menu_main_card").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_caret").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_shortcuts_list").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_shortcut_selfie").assertIsDisplayed()
        composeRule.onNodeWithText("Take selfie").assertIsDisplayed()
        composeRule.onNodeWithText("Record video").assertIsDisplayed()

        // Collapse shortcuts -> shortcuts collapse cleanly
        composeRule.onNodeWithTag("context_menu_shortcuts_toggle").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("context_menu_main_card").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_shortcuts_list").assertDoesNotExist()

        // Expand again and tap a shortcut -> launches shortcut and dismisses menu
        composeRule.onNodeWithTag("context_menu_shortcuts_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("context_menu_shortcut_video").performClick()
        composeRule.waitForIdle()

        assertEquals("video", launchedShortcut?.id)
        assertTrue(dismissed)
        composeRule.onNodeWithTag("home_icon_context_menu").assertDoesNotExist()
    }

    @Test
    fun drawerContextMenu_showsAddToHomeInMainCapsuleAndTriggersCallback() {
        var shapeEdited = false
        var infoOpened = false
        var addedApp: AppInfo? = null
        var dismissed = false

        composeRule.setContent {
            RepixelTheme(darkTheme = true, dynamicColor = false) {
                var visible by remember { mutableStateOf(true) }
                if (visible) {
                    HomeIconContextMenu(
                        menuState = HomeContextMenuState(
                            app = sampleApp,
                            placement = null,
                            anchorBounds = Rect(40f, 360f, 140f, 500f),
                        ),
                        onAppInfo = { infoOpened = true },
                        onEditShape = { shapeEdited = true },
                        onRemoveFromHome = {},
                        onAddToHome = { addedApp = it },
                        onUninstall = {},
                        onDismiss = {
                            dismissed = true
                            visible = false
                        },
                        shortcutsOverride = emptyList(),
                    )
                }
            }
        }

        composeRule.onNodeWithTag("context_menu_icon_shape").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_app_info").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_caret").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_main_card").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_add_home").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_remove_home").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_uninstall").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_shortcuts_card").assertDoesNotExist()

        composeRule.onNodeWithTag("context_menu_add_home").performClick()
        composeRule.waitForIdle()
        assertEquals(sampleApp, addedApp)
        assertTrue(dismissed)
    }

    @Test
    fun drawerContextMenu_belowTopRowIcon_displaysUpwardCaretAboveMainCapsule() {
        composeRule.setContent {
            RepixelTheme(darkTheme = true, dynamicColor = false) {
                HomeIconContextMenu(
                    menuState = HomeContextMenuState(
                        app = sampleApp,
                        placement = null,
                        // Very close to top edge -> menu must open BELOW the icon
                        anchorBounds = Rect(40f, 36f, 140f, 136f),
                    ),
                    onAppInfo = {},
                    onEditShape = {},
                    onRemoveFromHome = {},
                    onUninstall = {},
                    onDismiss = {},
                    shortcutsOverride = emptyList(),
                )
            }
        }

        val caretBounds = composeRule.onNodeWithTag("context_menu_caret").assertIsDisplayed().getBoundsInRoot()
        val mainCardBounds = composeRule.onNodeWithTag("context_menu_main_card").assertIsDisplayed().getBoundsInRoot()
        val utilityBounds = composeRule.onNodeWithTag("context_menu_top_capsules").assertIsDisplayed().getBoundsInRoot()
        assertTrue(
            "Expected upward caret above main action capsule when menu opens below icon (caretTop=${caretBounds.top}, mainTop=${mainCardBounds.top})",
            caretBounds.top < mainCardBounds.top,
        )
        assertTrue(
            "Expected main card on left and utility pill on right for left-side icon (mainRight=${mainCardBounds.right}, utilityLeft=${utilityBounds.left})",
            mainCardBounds.right <= utilityBounds.left,
        )
    }

    @Test
    fun contextMenu_positionsUtilityPillOnOppositeHorizontalSideOfIcon() {
        var isRightSide by mutableStateOf(false)

        composeRule.setContent {
            RepixelTheme(darkTheme = true, dynamicColor = false) {
                val anchor = if (isRightSide) {
                    Rect(240f, 460f, 310f, 540f)
                } else {
                    Rect(20f, 460f, 90f, 540f)
                }
                HomeIconContextMenu(
                    menuState = HomeContextMenuState(
                        app = sampleApp,
                        placement = samplePlacement,
                        anchorBounds = anchor,
                    ),
                    onAppInfo = {},
                    onEditShape = {},
                    onRemoveFromHome = {},
                    onUninstall = {},
                    onDismiss = {},
                    shortcutsOverride = emptyList(),
                )
            }
        }

        // Left-side icon -> Main capsule on LEFT, Edit/Info utility pill on RIGHT
        val leftMainBounds = composeRule.onNodeWithTag("context_menu_main_card").getBoundsInRoot()
        val leftUtilityBounds = composeRule.onNodeWithTag("context_menu_top_capsules").getBoundsInRoot()
        assertTrue(
            "Left icon should place main capsule left of utility pill (mainRight=${leftMainBounds.right}, utilityLeft=${leftUtilityBounds.left})",
            leftMainBounds.right <= leftUtilityBounds.left,
        )

        // Right-side icon -> Edit/Info utility pill on LEFT, Main capsule on RIGHT
        isRightSide = true
        composeRule.waitForIdle()

        val rightMainBounds = composeRule.onNodeWithTag("context_menu_main_card").getBoundsInRoot()
        val rightUtilityBounds = composeRule.onNodeWithTag("context_menu_top_capsules").getBoundsInRoot()
        assertTrue(
            "Right icon should place utility pill left of main capsule (utilityRight=${rightUtilityBounds.right}, mainLeft=${rightMainBounds.left})",
            rightUtilityBounds.right <= rightMainBounds.left,
        )
    }

    @Test
    fun computeCaretLocalX_clampsStrictlyInsideMainCapsuleBody() {
        val mainWidth = 176f
        val cornerRadius = 24f
        val caretWidth = 18f
        val tolerance = 2f

        // Left-side icon: main capsule starts at x = 0f
        val leftAligned = com.example.ui.components.computeCaretLocalX(
            anchorCenterXPx = 88f,
            menuLeftXPx = 0f,
            mainCapsuleLeftLocalPx = 0f,
            mainCapsuleWidthPx = mainWidth,
            cornerRadiusPx = cornerRadius,
            caretWidthPx = caretWidth,
            cornerOverlapTolerancePx = tolerance,
        )
        assertEquals(88f, leftAligned, 0.01f)

        // Anchor center pushed toward right edge past main capsule -> clamped inside main capsule, never utility pill
        val clampedRightOnLeftMain = com.example.ui.components.computeCaretLocalX(
            anchorCenterXPx = 240f,
            menuLeftXPx = 0f,
            mainCapsuleLeftLocalPx = 0f,
            mainCapsuleWidthPx = mainWidth,
            cornerRadiusPx = cornerRadius,
            caretWidthPx = caretWidth,
            cornerOverlapTolerancePx = tolerance,
        )
        assertTrue("Caret must stay strictly inside main capsule right bound (was $clampedRightOnLeftMain)", clampedRightOnLeftMain <= mainWidth)

        // Right-side icon: main capsule starts after utility pill + gap (x = 104f)
        val rightMainLeft = 104f
        val clampedLeftOnRightMain = com.example.ui.components.computeCaretLocalX(
            anchorCenterXPx = 30f,
            menuLeftXPx = 0f,
            mainCapsuleLeftLocalPx = rightMainLeft,
            mainCapsuleWidthPx = mainWidth,
            cornerRadiusPx = cornerRadius,
            caretWidthPx = caretWidth,
            cornerOverlapTolerancePx = tolerance,
        )
        assertTrue("Caret must stay strictly inside right main capsule left bound (was $clampedLeftOnRightMain)", clampedLeftOnRightMain >= rightMainLeft)
    }

    @Test
    fun drawerContextMenu_rendersExpandableShortcutsCardAndPersistsExpandedStateAcrossSurfaces() {
        val shortcuts = listOf(
            AppShortcutItem(id = "selfie", label = "Take selfie"),
            AppShortcutItem(id = "video", label = "Record video"),
        )
        var launchedShortcut: AppShortcutItem? = null
        var persistedExpanded by mutableStateOf(false)
        var isFromHome by mutableStateOf(false)

        composeRule.setContent {
            RepixelTheme(darkTheme = true, dynamicColor = false) {
                HomeIconContextMenu(
                    menuState = HomeContextMenuState(
                        app = sampleApp,
                        placement = if (isFromHome) samplePlacement else null,
                        anchorBounds = Rect(160f, 460f, 300f, 600f),
                    ),
                    onAppInfo = {},
                    onEditShape = {},
                    onRemoveFromHome = {},
                    onUninstall = {},
                    onDismiss = {},
                    shortcutsOverride = shortcuts,
                    onLaunchShortcut = { launchedShortcut = it },
                    shortcutsExpanded = persistedExpanded,
                    onShortcutsExpandedChanged = { persistedExpanded = it },
                )
            }
        }

        // App Drawer shows Add to Home + collapsible shortcuts card starting collapsed
        composeRule.onNodeWithTag("context_menu_main_card").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_add_home").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_remove_home").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_shortcuts_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_shortcuts_toggle_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_shortcuts_list").assertDoesNotExist()

        // Expand shortcuts in Drawer -> callback updates persisted state and list appears
        composeRule.onNodeWithTag("context_menu_shortcuts_toggle").performClick()
        composeRule.waitForIdle()
        assertTrue(persistedExpanded)
        composeRule.onNodeWithTag("context_menu_shortcuts_list").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_shortcut_selfie").assertIsDisplayed()
        composeRule.onNodeWithText("Take selfie").assertIsDisplayed()

        // Switch to Home Screen context menu -> remembers expanded state automatically
        isFromHome = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("context_menu_remove_home").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_shortcuts_list").assertIsDisplayed()

        // Launch shortcut still works
        composeRule.onNodeWithTag("context_menu_shortcut_selfie").performClick()
        assertEquals("selfie", launchedShortcut?.id)

        // Collapse on Home -> persistedExpanded becomes false
        composeRule.onNodeWithTag("context_menu_shortcuts_toggle").performClick()
        composeRule.waitForIdle()
        assertTrue(!persistedExpanded)
        composeRule.onNodeWithTag("context_menu_shortcuts_list").assertDoesNotExist()
    }

    @Test
    fun homeOnlyContextMenu_rendersExpandableShortcutsCardAndRespectsExpandedState() {
        val shortcuts = listOf(
            AppShortcutItem(id = "compose", label = "New message"),
        )
        var expandedState = true

        composeRule.setContent {
            RepixelTheme(darkTheme = true, dynamicColor = false) {
                HomeIconContextMenu(
                    menuState = HomeContextMenuState(
                        app = sampleApp,
                        placement = samplePlacement,
                        anchorBounds = Rect(160f, 460f, 300f, 600f),
                    ),
                    showRemoveFromHome = false,
                    onAppInfo = {},
                    onEditShape = {},
                    onRemoveFromHome = {},
                    onUninstall = {},
                    onDismiss = {},
                    shortcutsOverride = shortcuts,
                    shortcutsExpanded = expandedState,
                    onShortcutsExpandedChanged = { expandedState = it },
                )
            }
        }

        composeRule.onNodeWithTag("context_menu_main_card").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_remove_home").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_add_home").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_shortcuts_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_shortcuts_toggle_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_shortcuts_list").assertIsDisplayed()
        composeRule.onNodeWithText("New message").assertIsDisplayed()

        composeRule.onNodeWithTag("context_menu_shortcuts_toggle").performClick()
        composeRule.waitForIdle()
        assertTrue(!expandedState)
        composeRule.onNodeWithTag("context_menu_shortcuts_list").assertDoesNotExist()
    }

    @Test
    fun preferencesRepository_persistsContextMenuShortcutsExpanded() = kotlinx.coroutines.runBlocking {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val repo = com.example.data.LauncherPreferencesRepository(context)
        assertEquals(false, repo.contextMenuShortcutsExpanded.first())
        repo.setContextMenuShortcutsExpanded(true)
        assertEquals(true, repo.contextMenuShortcutsExpanded.first())
        repo.setContextMenuShortcutsExpanded(false)
        assertEquals(false, repo.contextMenuShortcutsExpanded.first())
    }

    @Test
    fun preferencesRepository_enforcesAutomaticAppearanceAndDefaultsDynamicIconsOff() = kotlinx.coroutines.runBlocking {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val repo = com.example.data.LauncherPreferencesRepository(context)

        // Hidden appearance settings stay fixed to automatic defaults even if previously persisted differently
        repo.setThemeMode(com.example.model.ThemeMode.DARK)
        repo.setDynamicColorEnabled(false)
        repo.setContextMenuHighLuminosity(false)
        assertEquals(com.example.model.ThemeMode.SYSTEM, repo.themeMode.first())
        assertEquals(true, repo.dynamicColorEnabled.first())
        assertEquals(true, repo.contextMenuHighLuminosity.first())

        // High-luminosity context menu container resolves to bright surfaceContainerLowest by default
        val lightScheme = androidx.compose.material3.lightColorScheme()
        assertEquals(
            lightScheme.surfaceContainerLowest,
            com.example.ui.components.resolveContextMenuContainerColor(lightScheme),
        )

        // Dynamic icons defaults to OFF on fresh installs and persists manual toggles
        assertEquals(false, repo.dynamicIconsEnabled.first())
        repo.setDynamicIconsEnabled(true)
        assertEquals(true, repo.dynamicIconsEnabled.first())
        repo.setDynamicIconsEnabled(false)
        assertEquals(false, repo.dynamicIconsEnabled.first())
    }

    @Test
    fun layoutEngine_addAppToHomePlacesOnPreferredFreeCell() {
        val existing = listOf(
            samplePlacement.copy(page = 0, column = 0, row = 0, id = "existing_0"),
        )
        val updated = com.example.data.LauncherLayoutEngine.addAppToHome(
            currentPlacements = existing,
            app = sampleApp,
            preferredPage = 0,
            gridSize = com.example.model.HomeGridSize.GRID_4X6,
        )
        assertEquals(2, updated.size)
        val added = updated.last()
        assertEquals(sampleApp.componentKey, added.componentKey)
        assertEquals(0, added.page)
        assertEquals(1, added.column)
        assertEquals(0, added.row)
    }
}
