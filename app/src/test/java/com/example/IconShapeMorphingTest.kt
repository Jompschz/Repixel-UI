package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.test.core.app.ApplicationProvider
import com.example.data.LauncherPreferencesRepository
import com.example.model.AppIconSizeOption
import com.example.model.AppInfo
import com.example.model.DragSource
import com.example.model.HomeContextMenuState
import com.example.model.HomeGridSize
import com.example.model.HomeItemPlacement
import com.example.model.HomeLandingOverlayState
import com.example.model.IconBevelStrength
import com.example.model.IconShape
import com.example.model.ThemeMode
import com.example.ui.components.ActiveDragIconOverlay
import com.example.ui.components.HomeIconContextMenu
import com.example.ui.components.IconShapePickerBottomSheet
import com.example.ui.components.LocalCustomIconShapes
import com.example.ui.components.MorphPolygonShape
import com.example.ui.components.toComposeShape
import com.example.ui.components.toRoundedPolygon
import com.example.ui.screens.AppDrawerOverlay
import com.example.ui.screens.IconsAppearanceSettingsContent
import com.example.ui.theme.RepixelTheme
import com.example.ui.util.IconLayerCacheKey
import com.example.ui.util.UnclippedAppIconLoader
import com.example.ui.util.UnclippedIconLayers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class IconShapeMorphingTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testApp = AppInfo(
        label = "Camera",
        packageName = "com.example.camera",
        activityName = "com.example.camera.MainActivity",
    )

    @Test
    fun allSixIconShapes_areNormalizedAndCached() {
        assertEquals(6, IconShape.entries.size)
        val bounds = FloatArray(4)

        IconShape.entries.forEach { shape ->
            val firstPolygon = shape.toRoundedPolygon()
            val secondPolygon = shape.toRoundedPolygon()
            assertSame("Expected cached RoundedPolygon instance for $shape", firstPolygon, secondPolygon)
            assertSame("Expected cached Compose Shape instance for $shape", shape.toComposeShape(), shape.toComposeShape())

            firstPolygon.calculateBounds(bounds, approximate = false)
            val left = bounds[0]
            val top = bounds[1]
            val right = bounds[2]
            val bottom = bounds[3]

            assertTrue("$shape left=$left out of [0,1]", left >= -0.02f && left <= 1.02f)
            assertTrue("$shape top=$top out of [0,1]", top >= -0.02f && top <= 1.02f)
            assertTrue("$shape right=$right out of [0,1]", right >= -0.02f && right <= 1.02f)
            assertTrue("$shape bottom=$bottom out of [0,1]", bottom >= -0.02f && bottom <= 1.02f)

            val centerX = (left + right) / 2f
            val centerY = (top + bottom) / 2f
            assertEquals("$shape centerX should be near 0.5", 0.5f, centerX, 0.05f)
            assertEquals("$shape centerY should be near 0.5", 0.5f, centerY, 0.05f)
        }
    }

    @Test
    fun morphPolygonShape_generatesValidScaledOutlinesAndEqualityPerFrame() {
        val density = Density(2f)
        val targetSize = Size(192f, 192f)
        val samples = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)

        IconShape.entries.forEach { start ->
            IconShape.entries.forEach { end ->
                val morph = Morph(start.toRoundedPolygon(), end.toRoundedPolygon())
                val startShape = MorphPolygonShape(morph = morph, percentage = 0f)
                val midShape = MorphPolygonShape(morph = morph, percentage = 0.5f)
                val endShape = MorphPolygonShape(morph = morph, percentage = 1f)
                assertEquals(startShape, MorphPolygonShape(morph = morph, percentage = 0f))
                assertNotEquals(startShape, midShape)
                assertNotEquals(midShape, endShape)

                samples.forEach { progress ->
                    val shape = MorphPolygonShape(morph = morph, percentage = progress)
                    val outline = shape.createOutline(targetSize, LayoutDirection.Ltr, density)
                    assertTrue("Expected Outline.Generic for $start -> $end at $progress", outline is Outline.Generic)
                    val pathBounds = (outline as Outline.Generic).path.getBounds()
                    assertFalse("Path bounds should not be empty for $start -> $end at $progress", pathBounds.isEmpty)
                    assertTrue("Path left=${pathBounds.left} exceeded bounds", pathBounds.left >= -4f)
                    assertTrue("Path top=${pathBounds.top} exceeded bounds", pathBounds.top >= -4f)
                    assertTrue("Path right=${pathBounds.right} exceeded bounds", pathBounds.right <= targetSize.width + 4f)
                    assertTrue("Path bottom=${pathBounds.bottom} exceeded bounds", pathBounds.bottom <= targetSize.height + 4f)
                }
            }
        }
    }

    @Test
    fun unclippedIconLoader_extractsFullBleedAdaptiveBackgroundWithoutCircularMask() {
        val bgColor = AndroidColor.rgb(26, 115, 232)
        val fgColor = AndroidColor.rgb(255, 255, 255)
        val adaptive = AdaptiveIconDrawable(ColorDrawable(bgColor), ColorDrawable(fgColor))

        val layers = UnclippedAppIconLoader.extractUnclippedLayers(adaptive, sizePx = 128)
        assertTrue("Expected Adaptive layers", layers is UnclippedIconLayers.Adaptive)
        val adaptiveLayers = layers as UnclippedIconLayers.Adaptive
        assertNotNull(adaptiveLayers.background)
        assertNotNull(adaptiveLayers.foreground)

        // All 4 corners of the adaptive background must be 100% opaque blue (no circular pre-clip!)
        val bgBitmap = adaptiveLayers.background!!.asAndroidBitmap()
        val corners = listOf(
            bgBitmap.getPixel(0, 0),
            bgBitmap.getPixel(bgBitmap.width - 1, 0),
            bgBitmap.getPixel(0, bgBitmap.height - 1),
            bgBitmap.getPixel(bgBitmap.width - 1, bgBitmap.height - 1),
        )
        corners.forEach { pixel ->
            assertEquals("Corner alpha must be fully opaque (255)", 255, AndroidColor.alpha(pixel))
            assertEquals("Corner color must match adaptive background", bgColor, pixel)
        }
    }

    @Test
    fun unclippedIconLoader_extractsDominantColorBackdropForLegacyTransparentIcon() {
        val resources = ApplicationProvider.getApplicationContext<android.content.Context>().resources
        val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val teal = AndroidColor.rgb(0, 168, 132)
        val white = AndroidColor.rgb(255, 255, 255)
        for (y in 0 until 128) {
            for (x in 0 until 128) {
                val dx = x - 64
                val dy = y - 64
                val distSq = dx * dx + dy * dy
                when {
                    distSq <= 18 * 18 -> bmp.setPixel(x, y, white)
                    distSq <= 44 * 44 -> bmp.setPixel(x, y, teal)
                }
            }
        }

        val legacyDrawable = BitmapDrawable(resources, bmp)
        val layers = UnclippedAppIconLoader.extractUnclippedLayers(legacyDrawable, sizePx = 128)

        assertTrue("Expected LegacyTransparent layers", layers is UnclippedIconLayers.LegacyTransparent)
        val transparentLayers = layers as UnclippedIconLayers.LegacyTransparent
        assertEquals(1f, transparentLayers.backgroundColor.alpha, 0.01f)
        // Dominant teal hue has stronger green/blue than red
        assertTrue(
            "Expected teal dominant backdrop, got ${transparentLayers.backgroundColor}",
            transparentLayers.backgroundColor.green > transparentLayers.backgroundColor.red + 0.25f,
        )
    }

    @Test
    fun homeContextMenu_shapeOptionOpensMorphingBottomSheetAndSupportsReset() {
        var customShapes by mutableStateOf<Map<String, IconShape>>(emptyMap())

        composeRule.setContent {
            RepixelTheme {
                var showMenu by remember { mutableStateOf(true) }
                var shapePickerApp by remember { mutableStateOf<AppInfo?>(null) }

                if (showMenu) {
                    HomeIconContextMenu(
                        menuState = HomeContextMenuState(
                            app = testApp,
                            placement = HomeItemPlacement(
                                packageName = testApp.packageName,
                                componentKey = testApp.componentKey,
                                page = 0,
                                column = 0,
                                row = 0,
                            ),
                            anchorBounds = Rect(120f, 260f, 260f, 400f),
                        ),
                        onAppInfo = {},
                        onEditShape = { shapePickerApp = it },
                        onRemoveFromHome = {},
                        onUninstall = {},
                        onDismiss = { showMenu = false },
                    )
                }

                val activeApp = shapePickerApp
                if (activeApp != null) {
                    val override = customShapes[activeApp.componentKey]
                    IconShapePickerBottomSheet(
                        app = activeApp,
                        currentShape = override ?: IconShape.CIRCLE,
                        globalIconShape = IconShape.CIRCLE,
                        hasCustomOverride = override != null,
                        loadIcon = { null },
                        getCachedIcon = { null },
                        onSelectShape = { selected ->
                            customShapes = if (selected == IconShape.CIRCLE) {
                                customShapes - activeApp.componentKey
                            } else {
                                customShapes + (activeApp.componentKey to selected)
                            }
                        },
                        onResetShape = {
                            customShapes = customShapes - activeApp.componentKey
                        },
                        onDismiss = { shapePickerApp = null },
                    )
                }
            }
        }

        // Open Shape picker from long-press context menu
        composeRule.onNodeWithTag("context_menu_icon_shape").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Bottom sheet, large live preview, and all 6 shapes are displayed
        composeRule.onNodeWithTag("icon_shape_picker_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("icon_shape_live_preview").assertIsDisplayed()
        composeRule.onNodeWithTag("icon_shape_preview_label").assertTextEquals("Circle")
        composeRule.onNodeWithTag("icon_shape_reset_button").assertIsNotEnabled()

        IconShape.entries.forEach { shape ->
            composeRule.onNodeWithTag("icon_shape_option_${shape.name.lowercase()}")
                .performScrollTo()
                .assertIsDisplayed()
        }

        // Select Cookie 6-Sided -> morphs preview with rotation & updates customIconShapes
        composeRule.onNodeWithTag("icon_shape_option_cookie_6_sided").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(IconShape.COOKIE_6_SIDED, customShapes[testApp.componentKey])
        composeRule.onNodeWithTag("icon_shape_option_cookie_6_sided").assertIsSelected()
        composeRule.onNodeWithTag("icon_shape_preview_label").performScrollTo().assertTextEquals("Cookie")
        composeRule.onNodeWithTag("icon_shape_reset_button").performScrollTo().assertIsEnabled()

        // Select Cookie 4-Sided -> morphs from Cookie to Cookie 4 with Expressive rotation & scale lerp
        composeRule.onNodeWithTag("icon_shape_option_cookie_4_sided").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(IconShape.COOKIE_4_SIDED, customShapes[testApp.componentKey])
        composeRule.onNodeWithTag("icon_shape_preview_label").performScrollTo().assertTextEquals("Cookie 4")

        // Select Rounded Hexagon -> morphs to Hexagon with Expressive rotation & scale lerp
        composeRule.onNodeWithTag("icon_shape_option_rounded_hexagon").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(IconShape.ROUNDED_HEXAGON, customShapes[testApp.componentKey])
        composeRule.onNodeWithTag("icon_shape_preview_label").performScrollTo().assertTextEquals("Hexagon")

        // Tap Reset -> morphs back to globalIconShape (Circle) and clears custom override
        composeRule.onNodeWithTag("icon_shape_reset_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(customShapes.containsKey(testApp.componentKey))
        composeRule.onNodeWithTag("icon_shape_option_circle").performScrollTo().assertIsSelected()
        composeRule.onNodeWithTag("icon_shape_preview_label").performScrollTo().assertTextEquals("Circle")
        composeRule.onNodeWithTag("icon_shape_reset_button").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun iconShape_visualScaleMatchesExpectedOpticalCompensation() {
        assertEquals(1.00f, IconShape.CIRCLE.visualScale, 0.0001f)
        assertEquals(0.99f, IconShape.SQUIRCLE.visualScale, 0.0001f)
        assertEquals(1.02f, IconShape.TEARDROP.visualScale, 0.0001f)
        assertEquals(1.04f, IconShape.ROUNDED_HEXAGON.visualScale, 0.0001f)
        assertEquals(1.05f, IconShape.COOKIE_4_SIDED.visualScale, 0.0001f)
        assertEquals(1.09f, IconShape.COOKIE_6_SIDED.visualScale, 0.0001f)
    }

    @Test
    fun iconShape_fromPersistedNameMigratesLegacyShapesSafely() {
        assertEquals(IconShape.ROUNDED_HEXAGON, IconShape.fromPersistedName("PILL_ARCH"))
        assertEquals(IconShape.COOKIE_4_SIDED, IconShape.fromPersistedName("CLOVER_4_LEAF"))
        assertEquals(IconShape.CIRCLE, IconShape.fromPersistedName("UNKNOWN_REMOVED_SHAPE"))
        assertEquals(IconShape.CIRCLE, IconShape.fromPersistedName(null))

        IconShape.entries.forEach { shape ->
            assertEquals(shape, IconShape.fromPersistedName(shape.name))
        }
    }

    @Test
    fun unclippedIconLoader_extractsMonochromeLayerWhenThemedEnabledOnApi33Plus() {
        val bg = ColorDrawable(AndroidColor.rgb(32, 96, 220))
        val fg = ColorDrawable(AndroidColor.WHITE)
        val mono = ColorDrawable(AndroidColor.BLACK)
        val adaptiveWithMonochrome = AdaptiveIconDrawable(bg, fg, mono)

        val themedLayers = UnclippedAppIconLoader.extractUnclippedLayers(
            drawable = adaptiveWithMonochrome,
            sizePx = 128,
            isThemed = true,
        )
        assertTrue(
            "Expected ThemedMonochrome when themed icons enabled and monochrome layer exists",
            themedLayers is UnclippedIconLayers.ThemedMonochrome,
        )
        val monoBitmap = (themedLayers as UnclippedIconLayers.ThemedMonochrome).monochrome.asAndroidBitmap()
        assertEquals(128, monoBitmap.width)
        assertEquals(128, monoBitmap.height)
        assertEquals(255, AndroidColor.alpha(monoBitmap.getPixel(64, 64)))

        val standardLayers = UnclippedAppIconLoader.extractUnclippedLayers(
            drawable = adaptiveWithMonochrome,
            sizePx = 128,
            isThemed = false,
        )
        assertTrue(
            "Expected full-color Adaptive layers when themed icons are disabled",
            standardLayers is UnclippedIconLayers.Adaptive,
        )
    }

    @Test
    fun unclippedIconLoader_fallsBackToAdaptiveLayersWhenMonochromeIsMissing() {
        val adaptiveWithoutMonochrome = AdaptiveIconDrawable(
            ColorDrawable(AndroidColor.rgb(220, 68, 55)),
            ColorDrawable(AndroidColor.WHITE),
        )

        val layers = UnclippedAppIconLoader.extractUnclippedLayers(
            drawable = adaptiveWithoutMonochrome,
            sizePx = 128,
            isThemed = true,
        )
        assertTrue(
            "Expected Adaptive layers fallback when monochrome layer is absent",
            layers is UnclippedIconLayers.Adaptive,
        )
    }

    @Test
    fun iconLayerCacheKey_separatesThemedAndThemePolarity() {
        val lightStandard = IconLayerCacheKey(testApp.componentKey, isThemed = false, isDarkTheme = false)
        val lightThemed = IconLayerCacheKey(testApp.componentKey, isThemed = true, isDarkTheme = false)
        val darkThemed = IconLayerCacheKey(testApp.componentKey, isThemed = true, isDarkTheme = true)

        assertNotEquals(lightStandard, lightThemed)
        assertNotEquals(lightThemed, darkThemed)
        assertEquals(
            IconLayerCacheKey(testApp.componentKey, isThemed = true, isDarkTheme = true),
            darkThemed,
        )
    }

    @Test
    fun iconsAppearanceSettings_rendersThemedIconsToggleDefaultOffAndToggles() {
        var themedEnabled by mutableStateOf(false)

        composeRule.setContent {
            RepixelTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    IconsAppearanceSettingsContent(
                        currentIconSizeOption = AppIconSizeOption.MEDIUM,
                        showHomeAppLabels = true,
                        enhancedIconsEnabled = true,
                        themedIconsEnabled = themedEnabled,
                        currentBevelStrength = IconBevelStrength.LOW,
                        bevelSoftGlowEnabled = true,
                        currentThemeMode = ThemeMode.SYSTEM,
                        dynamicColorEnabled = true,
                        onSelectIconSize = {},
                        onToggleShowHomeLabels = {},
                        onToggleEnhancedIcons = {},
                        onToggleThemedIcons = { themedEnabled = it },
                        onSelectBevelStrength = {},
                        onToggleBevelSoftGlow = {},
                        onSelectThemeMode = {},
                        onToggleDynamicColor = {},
                    )
                }
            }
        }

        composeRule.onNodeWithTag("themed_icons_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Themed icons").assertIsDisplayed()
        composeRule.onNodeWithText("Adapt app icons to match your wallpaper colors").assertIsDisplayed()
        composeRule.onNodeWithTag("themed_icons_switch").assertIsOff()

        composeRule.onNodeWithTag("themed_icons_switch").performClick()
        composeRule.waitForIdle()
        assertTrue(themedEnabled)
        composeRule.onNodeWithTag("themed_icons_switch").assertIsOn()
    }

    @Test
    fun preferencesRepository_themedIconsEnabledDefaultsFalseAndPersists() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val repo = LauncherPreferencesRepository(context)

        // Reset to baseline and verify false -> true -> false persistence
        repo.setThemedIconsEnabled(false)
        assertFalse(repo.themedIconsEnabled.first())

        repo.setThemedIconsEnabled(true)
        assertTrue(repo.themedIconsEnabled.first())

        repo.setThemedIconsEnabled(false)
        assertFalse(repo.themedIconsEnabled.first())
    }

    @Test
    fun activeDragIconOverlay_morphsCustomShapeToCircleAndBackOnDrop() {
        var landingState by mutableStateOf<HomeLandingOverlayState?>(null)
        var touchdownFired = false
        var landingCompleted = false

        composeRule.setContent {
            RepixelTheme {
                CompositionLocalProvider(
                    LocalCustomIconShapes provides mapOf(testApp.componentKey to IconShape.COOKIE_6_SIDED),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        ActiveDragIconOverlay(
                            app = testApp,
                            fingerPosition = Offset(140f, 180f),
                            horizontalVelocityPxPerSec = 0f,
                            landingState = landingState,
                            iconSize = 60.dp,
                            showLabel = true,
                            loadIcon = { null },
                            getCachedIcon = { null },
                            onImpactTouchdown = { touchdownFired = true },
                            onLandingComplete = { landingCompleted = true },
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("floating_drag_ghost").assertIsDisplayed()

        // Release icon into destination cell -> morphs smoothly back from Circle to COOKIE_6_SIDED
        landingState = HomeLandingOverlayState(
            itemId = "drag-item-1",
            app = testApp,
            source = DragSource.HOME,
            sourceHomeItem = HomeItemPlacement(
                packageName = testApp.packageName,
                componentKey = testApp.componentKey,
                page = 0,
                column = 0,
                row = 0,
            ),
            sourceDockIndex = null,
            startPosition = Offset(180f, 320f),
            targetPosition = Offset(220f, 400f),
            startVelocityX = 0f,
            committedItems = emptyList(),
            targetPage = 0,
            targetColumn = 1,
            targetRow = 1,
        )

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("landing_drag_overlay").assertIsDisplayed()
        assertTrue("Expected impact touchdown callback after landing morph", touchdownFired)
        assertTrue("Expected landing complete callback after landing morph", landingCompleted)
    }

    @Test
    fun activeDragIconOverlay_hiddenLabels_chasesFingerSmoothlyAndLandsOnExactMeasuredIconTarget() {
        var fingerPos by mutableStateOf(Offset(180f, 220f))
        var landingState by mutableStateOf<HomeLandingOverlayState?>(null)
        var measuredTargetTopLeft by mutableStateOf<Offset?>(null)
        var touchdownFired = false
        var landingCompleted = false

        val initialRestingTopLeft = Offset(48f, 72f)
        val exactDestinationTopLeft = Offset(156f, 218f)

        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            RepixelTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    ActiveDragIconOverlay(
                        app = testApp,
                        fingerPosition = fingerPos,
                        horizontalVelocityPxPerSec = 0f,
                        landingState = landingState,
                        iconSize = 60.dp,
                        showLabel = false,
                        loadIcon = { null },
                        getCachedIcon = { null },
                        initialIconTopLeft = initialRestingTopLeft,
                        targetIconTopLeft = measuredTargetTopLeft,
                        onImpactTouchdown = { touchdownFired = true },
                        onLandingComplete = { landingCompleted = true },
                    )
                }
            }
        }

        // Frame 0: floating overlay starts at the icon's exact resting position (no sudden snap)
        composeRule.mainClock.advanceTimeByFrame()
        val startBounds = composeRule.onNodeWithTag("floating_drag_ghost")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .positionInRoot
        assertEquals(initialRestingTopLeft.x, startBounds.x, 8f)
        assertEquals(initialRestingTopLeft.y, startBounds.y, 8f)

        // Move finger smoothly during pickup -> finishes initial acceleration lock (~170ms)
        fingerPos = Offset(180f, 210f)
        composeRule.mainClock.advanceTimeBy(220L)
        val lockedPos = composeRule.onNodeWithTag("floating_drag_ghost")
            .fetchSemanticsNode()
            .positionInRoot
        assertTrue("Expected icon to move rightward onto finger", lockedPos.x > startBounds.x + 20f)
        assertTrue("Expected icon to move downward onto finger", lockedPos.y > startBounds.y + 20f)

        // Subsequent finger movement after initial pickup must track 1:1 immediately with zero lag
        composeRule.runOnUiThread {
            fingerPos = Offset(230f, 250f)
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeByFrame()
        val immediateTrackedPos = composeRule.onNodeWithTag("floating_drag_ghost")
            .fetchSemanticsNode()
            .positionInRoot
        assertEquals(lockedPos.x + 50f, immediateTrackedPos.x, 1.5f)
        assertEquals(lockedPos.y + 40f, immediateTrackedPos.y, 1.5f)

        // Release onto destination cell with exact onGloballyPositioned targetIconTopLeft (labels hidden)
        measuredTargetTopLeft = exactDestinationTopLeft
        landingState = HomeLandingOverlayState(
            itemId = "drag-item-hidden-label",
            app = testApp,
            source = DragSource.HOME,
            sourceHomeItem = HomeItemPlacement(
                packageName = testApp.packageName,
                componentKey = testApp.componentKey,
                page = 0,
                column = 0,
                row = 0,
            ),
            sourceDockIndex = null,
            startPosition = fingerPos,
            // Intentionally pass an inaccurate fallback targetPosition to prove exact measured targetIconTopLeft wins
            targetPosition = Offset(50f, 50f),
            startVelocityX = 0f,
            committedItems = emptyList(),
            targetPage = 0,
            targetColumn = 2,
            targetRow = 3,
        )

        // Mid-flight: floating state must NOT be reset / completed prematurely
        composeRule.mainClock.advanceTimeBy(32L)
        assertFalse("Landing should not complete before settling finishes", landingCompleted)
        assertFalse("Touchdown should not fire mid-flight", touchdownFired)

        // After settling completes: floating icon aligns 1:1 with exactDestinationTopLeft and invokes completion
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        val landedPos = composeRule.onNodeWithTag("landing_drag_overlay")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .positionInRoot
        assertEquals(exactDestinationTopLeft.x, landedPos.x, 1.5f)
        assertEquals(exactDestinationTopLeft.y, landedPos.y, 1.5f)
        assertTrue("Expected touchdown callback after full landing", touchdownFired)
        assertTrue("Expected landing complete callback after full landing", landingCompleted)
    }

    @Test
    fun appDrawerOverlay_bottomFadeTouchShieldConsumesTapsWithoutLaunchingHiddenApps() {
        val sampleApps = List(40) { index ->
            AppInfo(
                label = "App $index",
                packageName = "com.example.app$index",
                activityName = "com.example.app$index.MainActivity",
            )
        }
        val clickedApps = mutableListOf<AppInfo>()

        composeRule.setContent {
            RepixelTheme {
                val drawerProgress = remember { Animatable(1f) }
                AppDrawerOverlay(
                    apps = sampleApps,
                    gridSize = HomeGridSize.GRID_4X6,
                    iconSizeOption = AppIconSizeOption.MEDIUM,
                    isLoading = false,
                    searchQuery = "",
                    isDrawerOpen = true,
                    drawerProgress = drawerProgress,
                    containerHeightPx = 800f,
                    loadIcon = { null },
                    getCachedIcon = { null },
                    rootCoordinates = { null },
                    onAppClick = { clickedApps += it },
                    onAppLongClick = {},
                    onStartAppDrag = { _, _ -> },
                    onInteractiveDrawerDraggingChanged = {},
                    onCloseDrawer = {},
                )
            }
        }

        composeRule.waitForIdle()
        // Tapping multiple points across the bottom fade/search-bar padding zone must NOT open hidden apps
        composeRule.onNodeWithTag("drawer_bottom_touch_shield")
            .assertIsDisplayed()
            .performTouchInput {
                click(Offset(width * 0.2f, height * 0.5f))
                click(Offset(width * 0.5f, height * 0.25f))
                click(Offset(width * 0.8f, height * 0.8f))
            }
        composeRule.waitForIdle()
        assertTrue("No hidden app underneath bottom fade should be launched", clickedApps.isEmpty())

        // Tapping a visible app at the top of the drawer grid still works normally
        composeRule.onNodeWithText("App 0").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(1, clickedApps.size)
        assertEquals("com.example.app0", clickedApps.first().packageName)
    }
}
