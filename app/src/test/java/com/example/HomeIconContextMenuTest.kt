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
    fun homeContextMenu_showsAllThreeBlocksAndTogglesShortcutsWithMainCardCollapse() {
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
                            anchorBounds = Rect(200f, 500f, 340f, 640f),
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

        // Level 1: Top 2 icon capsules
        composeRule.onNodeWithTag("context_menu_top_capsules").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_icon_shape").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_app_info").assertIsDisplayed()

        // Level 2: Main card expanded by default with Remove from Home only (no Uninstall)
        composeRule.onNodeWithTag("context_menu_main_card").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_remove_home").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_uninstall").assertDoesNotExist()

        // Level 3: Shortcuts pill collapsed by default
        composeRule.onNodeWithTag("context_menu_shortcuts_card").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_shortcuts_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_shortcuts_list").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_caret").assertIsDisplayed()

        // Expand shortcuts -> main card collapses and shortcuts appear
        composeRule.onNodeWithTag("context_menu_shortcuts_toggle").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("context_menu_main_card").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_shortcuts_list").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_shortcut_selfie").assertIsDisplayed()
        composeRule.onNodeWithText("Take selfie").assertIsDisplayed()
        composeRule.onNodeWithText("Record video").assertIsDisplayed()

        // Collapse shortcuts -> main card returns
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
    fun drawerContextMenu_hidesMainCardAndHidesShortcutsPillWhenEmpty() {
        var shapeEdited = false
        var infoOpened = false

        composeRule.setContent {
            RepixelTheme(darkTheme = true, dynamicColor = false) {
                HomeIconContextMenu(
                    menuState = HomeContextMenuState(
                        app = sampleApp,
                        placement = null,
                        anchorBounds = Rect(120f, 360f, 260f, 500f),
                    ),
                    onAppInfo = { infoOpened = true },
                    onEditShape = { shapeEdited = true },
                    onRemoveFromHome = {},
                    onUninstall = {},
                    onDismiss = {},
                    shortcutsOverride = emptyList(),
                )
            }
        }

        composeRule.onNodeWithTag("context_menu_icon_shape").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_app_info").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_caret").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_main_card").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_remove_home").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_uninstall").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_shortcuts_card").assertDoesNotExist()

        composeRule.onNodeWithTag("context_menu_icon_shape").performClick()
        assertTrue(shapeEdited)

        composeRule.onNodeWithTag("context_menu_app_info").performClick()
        assertTrue(infoOpened)
    }

    @Test
    fun drawerContextMenu_belowTopRowIcon_displaysUpwardCaretAboveTopCapsules() {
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
        val capsulesBounds = composeRule.onNodeWithTag("context_menu_top_capsules").assertIsDisplayed().getBoundsInRoot()
        assertTrue(
            "Expected upward caret above top capsules when menu opens below icon (caretTop=${caretBounds.top}, capsulesTop=${capsulesBounds.top})",
            caretBounds.top < capsulesBounds.top,
        )
    }

    @Test
    fun computeCaretLocalX_clampsOntoCapsuleBodyAndNeverFloatsInCenterGap() {
        val menuWidth = 236f
        val gap = 6f
        val cornerRadius = 24f
        val caretWidth = 18f
        val tolerance = 2f
        val leftCapsuleEnd = (menuWidth - gap) / 2f // 115f
        val rightCapsuleStart = leftCapsuleEnd + gap // 121f

        // Center of icon aligned with left capsule (Category)
        val leftX = com.example.ui.components.computeCaretLocalX(
            anchorCenterXPx = 60f,
            menuLeftXPx = 0f,
            menuWidthPx = menuWidth,
            topCapsulesGapPx = gap,
            cornerRadiusPx = cornerRadius,
            caretWidthPx = caretWidth,
            attachesToTwoCapsules = true,
            cornerOverlapTolerancePx = tolerance,
        )
        assertEquals(60f, leftX, 0.01f)

        // Center of icon aligned with right capsule (Info)
        val rightX = com.example.ui.components.computeCaretLocalX(
            anchorCenterXPx = 180f,
            menuLeftXPx = 0f,
            menuWidthPx = menuWidth,
            topCapsulesGapPx = gap,
            cornerRadiusPx = cornerRadius,
            caretWidthPx = caretWidth,
            attachesToTwoCapsules = true,
            cornerOverlapTolerancePx = tolerance,
        )
        assertEquals(180f, rightX, 0.01f)

        // Center of icon lands directly inside the center gap -> shifts cleanly onto left capsule body
        val gapLeftX = com.example.ui.components.computeCaretLocalX(
            anchorCenterXPx = 118f,
            menuLeftXPx = 0f,
            menuWidthPx = menuWidth,
            topCapsulesGapPx = gap,
            cornerRadiusPx = cornerRadius,
            caretWidthPx = caretWidth,
            attachesToTwoCapsules = true,
            cornerOverlapTolerancePx = tolerance,
        )
        assertTrue("Expected caret to anchor cleanly inside left capsule body (was $gapLeftX)", gapLeftX + caretWidth / 2f < leftCapsuleEnd)

        // Center of icon slightly right of midpoint inside gap -> shifts cleanly onto right capsule body
        val gapRightX = com.example.ui.components.computeCaretLocalX(
            anchorCenterXPx = 119f,
            menuLeftXPx = 0f,
            menuWidthPx = menuWidth,
            topCapsulesGapPx = gap,
            cornerRadiusPx = cornerRadius,
            caretWidthPx = caretWidth,
            attachesToTwoCapsules = true,
            cornerOverlapTolerancePx = tolerance,
        )
        assertTrue("Expected caret to anchor cleanly inside right capsule body (was $gapRightX)", gapRightX - caretWidth / 2f > rightCapsuleStart)

        // Full-width bottom card allows exact center alignment across the midpoint
        val fullCenterX = com.example.ui.components.computeCaretLocalX(
            anchorCenterXPx = 118f,
            menuLeftXPx = 0f,
            menuWidthPx = menuWidth,
            topCapsulesGapPx = gap,
            cornerRadiusPx = cornerRadius,
            caretWidthPx = caretWidth,
            attachesToTwoCapsules = false,
            cornerOverlapTolerancePx = tolerance,
        )
        assertEquals(118f, fullCenterX, 0.01f)
    }

    @Test
    fun drawerContextMenu_expandsShortcutsByDefaultAndHidesToggleBadge() {
        val shortcuts = listOf(
            AppShortcutItem(id = "selfie", label = "Take selfie"),
            AppShortcutItem(id = "video", label = "Record video"),
        )
        var launchedShortcut: AppShortcutItem? = null

        composeRule.setContent {
            RepixelTheme(darkTheme = true, dynamicColor = false) {
                HomeIconContextMenu(
                    menuState = HomeContextMenuState(
                        app = sampleApp,
                        placement = null,
                        anchorBounds = Rect(160f, 460f, 300f, 600f),
                    ),
                    onAppInfo = {},
                    onEditShape = {},
                    onRemoveFromHome = {},
                    onUninstall = {},
                    onDismiss = {},
                    shortcutsOverride = shortcuts,
                    onLaunchShortcut = { launchedShortcut = it },
                )
            }
        }

        // Main card is hidden in App Drawer -> shortcuts start expanded without toggle badge
        composeRule.onNodeWithTag("context_menu_main_card").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_shortcuts_toggle").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_shortcuts_toggle_badge").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_shortcuts_list").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_shortcut_selfie").assertIsDisplayed()
        composeRule.onNodeWithText("Take selfie").assertIsDisplayed()
        composeRule.onNodeWithText("Record video").assertIsDisplayed()

        composeRule.onNodeWithTag("context_menu_shortcut_selfie").performClick()
        assertEquals("selfie", launchedShortcut?.id)
    }

    @Test
    fun homeOnlyContextMenu_expandsShortcutsByDefaultAndHidesToggleBadge() {
        val shortcuts = listOf(
            AppShortcutItem(id = "compose", label = "New message"),
        )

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
                )
            }
        }

        composeRule.onNodeWithTag("context_menu_main_card").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_remove_home").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_shortcuts_toggle").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_shortcuts_toggle_badge").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_shortcuts_list").assertIsDisplayed()
        composeRule.onNodeWithText("New message").assertIsDisplayed()
    }
}
