package com.example

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.example.model.AppInfo
import com.example.model.HomeContextMenuState
import com.example.model.HomeItemPlacement
import com.example.ui.components.AppShortcutItem
import com.example.ui.components.NewContextualMenu
import com.example.ui.theme.RepixelTheme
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
class NewContextualMenuTest {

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
        column = 0,
        row = 3,
    )

    @Test
    fun newContextualMenu_usesCompactIntrinsicWidthAndMutuallyExclusiveAccordion() {
        val shortcuts = listOf(
            AppShortcutItem(id = "short", label = "Selfie"),
            AppShortcutItem(id = "long", label = "Open a super extraordinarily long shortcut label for camera mode"),
        )

        composeRule.setContent {
            RepixelTheme(darkTheme = true, dynamicColor = false) {
                NewContextualMenu(
                    menuState = HomeContextMenuState(
                        app = sampleApp,
                        placement = samplePlacement,
                        anchorBounds = Rect(40f, 600f, 140f, 740f),
                    ),
                    onAppInfo = {},
                    onEditShape = {},
                    onRemoveFromHome = {},
                    onUninstall = {},
                    onDismiss = {},
                    shortcutsOverride = shortcuts,
                    experimentalWidgetsEnabled = true,
                    hasAppWidgetsOverride = true,
                )
            }
        }

        composeRule.waitForIdle()

        // Actions expanded by default (no title, no expand button), Shortcuts collapsed (title + expand button)
        composeRule.onNodeWithTag("home_icon_context_menu").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_actions_list").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_actions_toggle").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_actions_toggle_badge", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("Actions").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_remove_home").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_widgets").assertIsDisplayed()

        composeRule.onNodeWithTag("context_menu_shortcuts_list").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_shortcuts_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_shortcuts_toggle_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Shortcuts").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_caret").assertIsDisplayed()

        val menuBoundsActions = composeRule.onNodeWithTag("home_icon_context_menu").getBoundsInRoot()
        val actionsWidthDp = menuBoundsActions.right - menuBoundsActions.left
        assertTrue(
            "Expected menu width >= 180.dp and <= 236.dp, got $actionsWidthDp",
            actionsWidthDp >= 179.5.dp && actionsWidthDp <= 236.5.dp,
        )

        // Utility circles row is opposite caret (top), Actions sits above Shortcuts, and Shortcuts sits above caret
        val mainCardBounds = composeRule.onNodeWithTag("context_menu_main_card").getBoundsInRoot()
        val shortcutsCardBounds = composeRule.onNodeWithTag("context_menu_shortcuts_card").getBoundsInRoot()
        val editCircleBounds = composeRule.onNodeWithTag("context_menu_icon_shape").getBoundsInRoot()
        val infoCircleBounds = composeRule.onNodeWithTag("context_menu_app_info").getBoundsInRoot()
        val caretBounds = composeRule.onNodeWithTag("context_menu_caret").getBoundsInRoot()
        assertTrue("Circles should sit above Actions card when menu is above icon", editCircleBounds.bottom <= mainCardBounds.top)
        assertTrue("Actions card should sit above Shortcuts card", mainCardBounds.bottom <= shortcutsCardBounds.top)
        assertTrue("Caret should sit below Shortcuts card", caretBounds.top >= shortcutsCardBounds.bottom - 4.dp)
        assertTrue("Info circle should align to right edge of menu column", infoCircleBounds.right <= menuBoundsActions.right + 1.dp)

        // Tap collapsed Shortcuts card -> Shortcuts expands (no title/button), Actions collapses (title + button)
        composeRule.onNodeWithTag("context_menu_shortcuts_toggle").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("context_menu_shortcuts_list").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_shortcuts_toggle").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_shortcuts_toggle_badge", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("Shortcuts").assertDoesNotExist()

        composeRule.onNodeWithTag("context_menu_actions_list").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_actions_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_actions_toggle_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Actions").assertIsDisplayed()

        val menuBoundsShortcuts = composeRule.onNodeWithTag("home_icon_context_menu").getBoundsInRoot()
        val shortcutsWidthDp = menuBoundsShortcuts.right - menuBoundsShortcuts.left
        assertTrue(
            "Expected menu width capped at <= 236.dp with long shortcut, got $shortcutsWidthDp",
            shortcutsWidthDp >= 179.5.dp && shortcutsWidthDp <= 236.5.dp,
        )

        // Tap collapsed Actions card -> returns to Actions expanded (no title/button) and Shortcuts collapsed
        composeRule.onNodeWithTag("context_menu_actions_toggle").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("context_menu_actions_list").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_actions_toggle").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_actions_toggle_badge", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("Actions").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_shortcuts_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_shortcuts_toggle_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Shortcuts").assertIsDisplayed()
    }

    @Test
    fun newContextualMenu_singleShortcutsCardHidesTitleAndExpandButton() {
        val shortcuts = listOf(
            AppShortcutItem(id = "short", label = "Selfie"),
            AppShortcutItem(id = "video", label = "Record Video"),
        )

        composeRule.setContent {
            RepixelTheme(darkTheme = true, dynamicColor = false) {
                NewContextualMenu(
                    menuState = HomeContextMenuState(
                        app = sampleApp,
                        placement = null,
                        anchorBounds = Rect(40f, 600f, 140f, 740f),
                        dockSlotIndex = 0,
                    ),
                    onAppInfo = {},
                    onEditShape = {},
                    onRemoveFromHome = {},
                    onUninstall = {},
                    onDismiss = {},
                    showRemoveFromHome = false,
                    shortcutsOverride = shortcuts,
                    experimentalWidgetsEnabled = false,
                )
            }
        }

        composeRule.waitForIdle()

        composeRule.onNodeWithTag("context_menu_main_card").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_shortcuts_card").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_shortcuts_list").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_shortcut_short").assertIsDisplayed()
        composeRule.onNodeWithTag("context_menu_shortcuts_toggle").assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_shortcuts_toggle_badge", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("context_menu_shortcuts_header").assertDoesNotExist()
        composeRule.onNodeWithText("Shortcuts").assertDoesNotExist()
    }

    @Test
    fun newContextualMenu_staysStaticOnUpwardDrag() {
        var dismissed = false
        val shortcuts = listOf(
            AppShortcutItem(id = "short", label = "Selfie"),
        )

        composeRule.setContent {
            RepixelTheme(darkTheme = true, dynamicColor = false) {
                NewContextualMenu(
                    menuState = HomeContextMenuState(
                        app = sampleApp,
                        placement = samplePlacement,
                        anchorBounds = Rect(40f, 600f, 140f, 740f),
                    ),
                    onAppInfo = {},
                    onEditShape = {},
                    onRemoveFromHome = {},
                    onUninstall = {},
                    onDismiss = { dismissed = true },
                    shortcutsOverride = shortcuts,
                )
            }
        }

        composeRule.waitForIdle()
        val initialBounds = composeRule.onNodeWithTag("home_icon_context_menu").getBoundsInRoot()

        composeRule.onNodeWithTag("home_icon_context_menu").performTouchInput {
            swipeUp()
        }
        composeRule.waitForIdle()

        assertFalse("Swiping upward should not dismiss the contextual menu", dismissed)
        composeRule.onNodeWithTag("home_icon_context_menu").assertIsDisplayed()
        val afterBounds = composeRule.onNodeWithTag("home_icon_context_menu").getBoundsInRoot()
        assertEquals(initialBounds.top, afterBounds.top)
    }
}
