package com.example

import android.app.Application
import android.content.Context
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.test.core.app.ApplicationProvider
import android.content.pm.ApplicationInfo
import android.os.Build
import com.example.data.IconDiskCache
import com.example.data.InstalledAppsRepository
import com.example.data.LauncherPreferencesRepository
import com.example.data.ReiCategoryConfigCodec
import com.example.model.AppIconSizeOption
import com.example.model.AppInfo
import com.example.model.AppShapeCategory
import com.example.model.DebugFlags
import com.example.model.DragSource
import com.example.model.HomeContextMenuState
import com.example.model.HomeGridSize
import com.example.model.HomeItemPlacement
import com.example.model.HomeLandingOverlayState
import com.example.model.IconBevelStrength
import com.example.model.IconShape
import com.example.model.ReiCategoryRule
import com.example.model.ReiCategoryShapesConfig
import com.example.model.ThemeMode
import androidx.compose.ui.test.performTextInput
import com.example.ui.components.rei.DrawerShapePhysicsDefaults
import com.example.ui.components.rei.DrawerShapePhysicsState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import com.example.ui.LauncherViewModel
import com.example.ui.components.ActiveDragIconOverlay
import com.example.ui.components.HomeIconContextMenu
import com.example.ui.components.IconShapePickerBottomSheet
import com.example.ui.components.LocalCustomIconShapes
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import com.example.model.LauncherMode
import com.example.model.SearchSpherePosition
import com.example.ui.components.LocalEnhancedIconsEnabled
import com.example.ui.components.LocalGlobalIconShape
import com.example.ui.components.LocalIconBevelSoftGlowEnabled
import com.example.ui.components.LocalIconBevelStrength
import com.example.ui.components.LocalReiBaseShape
import com.example.ui.components.LocalReiBaseShapeProbability
import com.example.ui.components.LocalReiCustomIconShapes
import com.example.ui.components.LocalReiEnabled
import com.example.ui.components.DISALLOWED_DOCK_EDGE_SHAPES
import com.example.ui.components.LocalReiSeed
import com.example.ui.components.MorphPolygonShape
import com.example.ui.components.computeIconBevelHslPalette
import com.example.ui.components.isDockEdgeIndex
import com.example.ui.components.resolveDockEdgeConstrainedShape
import com.example.ui.components.resolveDockSlotRenderedIconShape
import com.example.ui.components.resolveEffectiveIconShape
import com.example.ui.components.resolveReiIconShape
import com.example.ui.components.rei.BaseShapePicker
import com.example.ui.components.rei.ReiAccentShapesPicker
import com.example.ui.components.rei.ResetCustomShapesRow
import com.example.ui.components.toComposeShape
import com.example.ui.components.toRoundedPolygon
import com.example.ui.drawer.OptimizedAppDrawer
import com.example.ui.drawer.OptimizedAppList
import com.example.ui.screens.IconsAppearanceSettingsContent
import com.example.ui.screens.SettingsScreen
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
import org.robolectric.annotation.GraphicsMode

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

            val minAllowed = -0.02f
            val maxAllowed = 1.02f
            assertTrue("$shape left=$left out of [$minAllowed,$maxAllowed]", left >= minAllowed && left <= maxAllowed)
            assertTrue("$shape top=$top out of [$minAllowed,$maxAllowed]", top >= minAllowed && top <= maxAllowed)
            assertTrue("$shape right=$right out of [$minAllowed,$maxAllowed]", right >= minAllowed && right <= maxAllowed)
            assertTrue("$shape bottom=$bottom out of [$minAllowed,$maxAllowed]", bottom >= minAllowed && bottom <= maxAllowed)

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
                    val allowance = 4f
                    assertTrue("Path left=${pathBounds.left} exceeded bounds", pathBounds.left >= -allowance)
                    assertTrue("Path top=${pathBounds.top} exceeded bounds", pathBounds.top >= -allowance)
                    assertTrue("Path right=${pathBounds.right} exceeded bounds", pathBounds.right <= targetSize.width + allowance)
                    assertTrue("Path bottom=${pathBounds.bottom} exceeded bounds", pathBounds.bottom <= targetSize.height + allowance)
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

        // Select Cookie 12-Sided -> morphs from Cookie 6 to Cookie 12 with Expressive rotation & scale lerp
        composeRule.onNodeWithTag("icon_shape_option_cookie_12_sided").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(IconShape.COOKIE_12_SIDED, customShapes[testApp.componentKey])
        composeRule.onNodeWithTag("icon_shape_preview_label").performScrollTo().assertTextEquals("Cookie 12-sided")

        // Select Slanted Pill -> morphs to Slanted pill with Expressive rotation & scale lerp
        composeRule.onNodeWithTag("icon_shape_option_slanted_pill").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(IconShape.SLANTED_PILL, customShapes[testApp.componentKey])
        composeRule.onNodeWithTag("icon_shape_preview_label").performScrollTo().assertTextEquals("Slanted pill")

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
        assertEquals(1.04f, IconShape.SLANTED_PILL.visualScale, 0.0001f)
        assertEquals(1.04f, IconShape.ROUNDED_HEXAGON.visualScale, 0.0001f)
        assertEquals(1.07f, IconShape.COOKIE_12_SIDED.visualScale, 0.0001f)
        assertEquals(1.09f, IconShape.COOKIE_6_SIDED.visualScale, 0.0001f)
    }

    @Test
    fun iconShape_fromPersistedNameMigratesLegacyShapesSafely() {
        assertEquals(IconShape.ROUNDED_HEXAGON, IconShape.fromPersistedName("PILL_ARCH"))
        assertEquals(IconShape.COOKIE_6_SIDED, IconShape.fromPersistedName("COOKIE_4_SIDED"))
        assertEquals(IconShape.COOKIE_12_SIDED, IconShape.fromPersistedName("CLOVER_4_LEAF"))
        assertEquals(IconShape.COOKIE_12_SIDED, IconShape.fromPersistedName("SOFT_DIAMOND"))
        assertEquals(IconShape.COOKIE_12_SIDED, IconShape.fromPersistedName("DIAMOND"))
        assertEquals(IconShape.SLANTED_PILL, IconShape.fromPersistedName("TEARDROP"))
        assertEquals(IconShape.SQUIRCLE, IconShape.fromPersistedName("UNKNOWN_REMOVED_SHAPE"))
        assertEquals(IconShape.SQUIRCLE, IconShape.fromPersistedName(null))
        assertEquals(IconShape.SQUIRCLE, IconShape.DEFAULT_BASE_SHAPE)
        val defaultSquircleAccents = IconShape.defaultReiEnabledAccentShapes()
        assertTrue(IconShape.CIRCLE in defaultSquircleAccents)
        assertFalse(IconShape.SQUIRCLE in defaultSquircleAccents)
        assertFalse(IconShape.ROUNDED_HEXAGON in defaultSquircleAccents)
        assertEquals(
            IconShape.SQUIRCLE,
            ReiCategoryShapesConfig.defaultRules()
                .first { it.id == ReiCategoryShapesConfig.ID_GAMES }
                .shape,
        )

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
    fun optimizedAppDrawer_bottomTouchShieldConsumesTapsWithoutLaunchingHiddenApps() {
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
                OptimizedAppDrawer(
                    apps = OptimizedAppList(sampleApps),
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

    @Test
    fun resolveReiIconShape_isDeterministicAndIsolatesNormalVsReiCustomMaps() {
        val seed = 123456789L
        val packages = (1..80).map { "com.example.package$it" }
        val firstRun = packages.map { resolveReiIconShape(it, seed) }
        val secondRun = packages.map { resolveReiIconShape(it, seed) }
        assertEquals(firstRun, secondRun)
        assertTrue(
            "Expected REI to assign multiple distinct shapes across 80 apps",
            firstRun.toSet().size >= 4,
        )

        val reiShape = resolveReiIconShape(testApp.packageName, seed)
        // REI disabled -> ignores reiCustomShapes and falls back to globalIconShape unless customIconShapes has entry
        assertEquals(
            IconShape.SQUIRCLE,
            resolveEffectiveIconShape(
                componentKey = testApp.componentKey,
                packageName = testApp.packageName,
                globalIconShape = IconShape.SQUIRCLE,
                customIconShapes = emptyMap(),
                isReiEnabled = false,
                reiSeed = seed,
                reiCustomShapes = mapOf(testApp.packageName to IconShape.COOKIE_12_SIDED),
            ),
        )
        assertEquals(
            IconShape.ROUNDED_HEXAGON,
            resolveEffectiveIconShape(
                componentKey = testApp.componentKey,
                packageName = testApp.packageName,
                globalIconShape = IconShape.SQUIRCLE,
                customIconShapes = mapOf(testApp.packageName to IconShape.ROUNDED_HEXAGON),
                isReiEnabled = false,
                reiSeed = seed,
                reiCustomShapes = mapOf(testApp.packageName to IconShape.COOKIE_12_SIDED),
            ),
        )

        // REI enabled -> ignores normal customIconShapes and uses deterministic REI shape unless reiCustomShapes has entry
        assertEquals(
            reiShape,
            resolveEffectiveIconShape(
                componentKey = testApp.componentKey,
                packageName = testApp.packageName,
                globalIconShape = IconShape.SQUIRCLE,
                customIconShapes = mapOf(testApp.componentKey to IconShape.ROUNDED_HEXAGON),
                isReiEnabled = true,
                reiSeed = seed,
                reiCustomShapes = emptyMap(),
            ),
        )
        // reiCustomShapes (even base SQUIRCLE, keyed by packageName or componentKey) takes precedence over REI seed
        assertEquals(
            IconShape.SQUIRCLE,
            resolveEffectiveIconShape(
                componentKey = testApp.componentKey,
                packageName = testApp.packageName,
                globalIconShape = IconShape.SQUIRCLE,
                customIconShapes = mapOf(testApp.componentKey to IconShape.ROUNDED_HEXAGON),
                isReiEnabled = true,
                reiSeed = seed,
                reiCustomShapes = mapOf(testApp.packageName to IconShape.SQUIRCLE),
            ),
        )
    }

    @Test
    fun launcherViewModel_isolatesNormalAndReiCustomMapsPersistsAndResetsPerMode() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("repixel_ui_shape_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        val initialVm = LauncherViewModel(app)
        assertTrue(initialVm.isReiEnabled.value)
        assertEquals(IconShape.SQUIRCLE, initialVm.globalIconShape.value)
        assertTrue(initialVm.customIconShapes.value.isEmpty())
        assertTrue(initialVm.reiCustomShapes.value.isEmpty())
        val initialSeed = initialVm.reiSeed.value
        assertNotEquals(0L, initialSeed)

        // Disable REI to verify Normal mode: save manual override (distinct from default SQUIRCLE) -> writes ONLY to customIconShapes, leaves reiCustomShapes empty
        initialVm.setReiEnabled(false)
        initialVm.setCustomIconShape(testApp.componentKey, IconShape.COOKIE_6_SIDED)
        assertEquals(IconShape.COOKIE_6_SIDED, initialVm.customIconShapes.value[testApp.componentKey])
        assertTrue(initialVm.reiCustomShapes.value.isEmpty())

        // Enable REI -> save manual override (base SQUIRCLE) -> writes ONLY to reiCustomShapes, keeps customIconShapes intact
        initialVm.setReiEnabled(true)
        initialVm.setCustomIconShape(testApp.componentKey, IconShape.SQUIRCLE)
        assertEquals(IconShape.SQUIRCLE, initialVm.reiCustomShapes.value[testApp.componentKey])
        assertEquals(IconShape.COOKIE_6_SIDED, initialVm.customIconShapes.value[testApp.componentKey])

        // Shuffle seed -> changes reiSeed while keeping reiCustomShapes intact
        initialVm.shuffleReiSeed()
        val shuffledSeed = initialVm.reiSeed.value
        assertNotEquals(initialSeed, shuffledSeed)
        assertEquals(IconShape.SQUIRCLE, initialVm.reiCustomShapes.value[testApp.componentKey])

        // New ViewModel instance restores all persisted values & both independent exception maps
        val reloadedVm = LauncherViewModel(app)
        assertTrue(reloadedVm.isReiEnabled.value)
        assertEquals(shuffledSeed, reloadedVm.reiSeed.value)
        assertEquals(IconShape.SQUIRCLE, reloadedVm.reiCustomShapes.value[testApp.componentKey])
        assertEquals(IconShape.COOKIE_6_SIDED, reloadedVm.customIconShapes.value[testApp.componentKey])

        // Reset in REI mode removes ONLY from reiCustomShapes (normal customIconShapes stays intact)
        reloadedVm.resetCustomIconShape(testApp.componentKey)
        assertFalse(reloadedVm.reiCustomShapes.value.containsKey(testApp.componentKey))
        assertEquals(IconShape.COOKIE_6_SIDED, reloadedVm.customIconShapes.value[testApp.componentKey])

        // Switch back to normal mode and Reset removes from customIconShapes
        reloadedVm.setReiEnabled(false)
        reloadedVm.resetCustomIconShape(testApp.componentKey)
        assertFalse(reloadedVm.customIconShapes.value.containsKey(testApp.componentKey))
    }

    @Test
    fun iconsAppearanceSettings_reiRevealsShuffleOnlyWhenEnabledAndHidesRemovedDrawerMorphCard() {
        var reiEnabled by mutableStateOf(false)
        var shuffleCount by mutableIntStateOf(0)

        composeRule.setContent {
            RepixelTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    IconsAppearanceSettingsContent(
                        currentIconSizeOption = AppIconSizeOption.MEDIUM,
                        showHomeAppLabels = true,
                        enhancedIconsEnabled = true,
                        themedIconsEnabled = false,
                        currentBevelStrength = IconBevelStrength.LOW,
                        bevelSoftGlowEnabled = true,
                        currentThemeMode = ThemeMode.SYSTEM,
                        dynamicColorEnabled = true,
                        onSelectIconSize = {},
                        onToggleShowHomeLabels = {},
                        onSelectBevelStrength = {},
                        onToggleBevelSoftGlow = {},
                        onSelectThemeMode = {},
                        onToggleDynamicColor = {},
                        isReiEnabled = reiEnabled,
                        onToggleRei = { reiEnabled = it },
                        onShuffleReiSeed = { shuffleCount++ },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("rei_enabled_switch").performScrollTo().assertIsOff()
        composeRule.onNodeWithTag("rei_shuffle_button").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_icon_morph_card").assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_icon_morph_switch").assertDoesNotExist()

        // Enable REI -> Shuffle button becomes visible & clickable
        composeRule.onNodeWithTag("rei_enabled_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(reiEnabled)
        composeRule.onNodeWithTag("rei_shuffle_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        composeRule.waitForIdle()
        assertEquals(1, shuffleCount)
    }

    @Test
    fun optimizedAppDrawer_opensSmoothlyWithoutBlockingInteraction() {
        val sampleApps = listOf(
            AppInfo("Alpha", "com.example.alpha", "AlphaActivity"),
            AppInfo("Beta", "com.example.beta", "BetaActivity"),
        )
        val clickedApps = mutableListOf<AppInfo>()
        lateinit var drawerProgressRef: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>

        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            RepixelTheme {
                CompositionLocalProvider(
                    LocalReiEnabled provides true,
                    LocalReiSeed provides 987654321L,
                ) {
                    val drawerProgress = remember { Animatable(0.1f) }
                    drawerProgressRef = drawerProgress
                    OptimizedAppDrawer(
                        apps = OptimizedAppList(sampleApps),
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
        }

        // Scrubbing through opening and spring overshoot (> 1f) stays responsive without blocking clicks
        composeRule.mainClock.advanceTimeBy(64L)
        composeRule.runOnUiThread {
            kotlinx.coroutines.runBlocking { drawerProgressRef.snapTo(1.08f) }
        }
        composeRule.mainClock.advanceTimeBy(32L)
        composeRule.onNodeWithText("Alpha").assertIsDisplayed().performClick()
        composeRule.mainClock.advanceTimeBy(32L)
        assertEquals(1, clickedApps.size)

        composeRule.runOnUiThread {
            kotlinx.coroutines.runBlocking { drawerProgressRef.snapTo(1f) }
        }
        composeRule.mainClock.advanceTimeBy(64L)
        composeRule.onNodeWithText("Beta").assertIsDisplayed().performClick()
        composeRule.mainClock.advanceTimeBy(32L)
        assertEquals(2, clickedApps.size)
    }

    @Test
    fun resolveReiIconShape_respectsBaseProbabilityBucketsAndCustomShapePriority() {
        val seed = 42424242L
        val packages = (1..200).map { "com.example.weighted$it" }

        // 100% -> every package receives baseShape
        val allCircle = packages.map {
            resolveReiIconShape(
                packageName = it,
                reiSeed = seed,
                baseShapeProbability = 100,
                baseShape = IconShape.CIRCLE,
            )
        }
        assertTrue(allCircle.all { it == IconShape.CIRCLE })

        // 0% -> zero packages receive baseShape, and remaining shapes are distributed evenly
        val noCircle = packages.map {
            resolveReiIconShape(
                packageName = it,
                reiSeed = seed,
                baseShapeProbability = 0,
                baseShape = IconShape.CIRCLE,
            )
        }
        assertTrue(noCircle.none { it == IconShape.CIRCLE })
        val defaultAccents = IconShape.defaultReiEnabledAccentShapes(IconShape.CIRCLE)
        assertFalse(IconShape.ROUNDED_HEXAGON in defaultAccents)
        assertEquals(defaultAccents, noCircle.toSet())
        defaultAccents.forEach { shape ->
            val count = noCircle.count { it == shape }
            assertTrue("Expected roughly even count for $shape, got $count", count in 30..75)
        }

        // 50% -> balanced split between baseShape and expressive shapes
        val halfWeighted = packages.map {
            resolveReiIconShape(
                packageName = it,
                reiSeed = seed,
                baseShapeProbability = 50,
                baseShape = IconShape.CIRCLE,
            )
        }
        val baseCount = halfWeighted.count { it == IconShape.CIRCLE }
        assertTrue("Expected roughly 50% circles out of 200, got $baseCount", baseCount in 75..125)

        // Manual reiCustomShapes exception always takes precedence even at 100% base probability
        assertEquals(
            IconShape.COOKIE_6_SIDED,
            resolveEffectiveIconShape(
                componentKey = testApp.componentKey,
                packageName = testApp.packageName,
                globalIconShape = IconShape.CIRCLE,
                customIconShapes = emptyMap(),
                isReiEnabled = true,
                reiSeed = seed,
                reiCustomShapes = mapOf(testApp.packageName to IconShape.COOKIE_6_SIDED),
                reiBaseShapeProbability = 100,
            ),
        )
    }

    @Test
    fun launcherViewModel_persistsReiBaseShapeProbabilityInZeroToHundredRange() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("repixel_ui_shape_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        val initialVm = LauncherViewModel(app)
        assertEquals(90, initialVm.reiBaseShapeProbability.value)

        initialVm.setReiBaseShapeProbability(75)
        assertEquals(75, initialVm.reiBaseShapeProbability.value)

        initialVm.setReiBaseShapeProbability(150)
        assertEquals(100, initialVm.reiBaseShapeProbability.value)

        initialVm.setReiBaseShapeProbability(-20)
        assertEquals(0, initialVm.reiBaseShapeProbability.value)

        initialVm.setReiBaseShapeProbability(35)
        val reloadedVm = LauncherViewModel(app)
        assertEquals(35, reloadedVm.reiBaseShapeProbability.value)
    }

    @Test
    @org.robolectric.annotation.Config(sdk = [36], qualifiers = "es-w412dp-h915dp-420dpi")
    fun settingsScreen_debugSectionSliderUpdatesProbabilityAndLiveComposition() {
        var probabilityState by mutableIntStateOf(50)
        var lastObservedEffectiveShape: IconShape? = null

        composeRule.setContent {
            RepixelTheme {
                CompositionLocalProvider(
                    LocalReiEnabled provides true,
                    LocalReiSeed provides 999L,
                    LocalGlobalIconShape provides IconShape.CIRCLE,
                    LocalReiBaseShapeProbability provides probabilityState,
                ) {
                    lastObservedEffectiveShape = resolveEffectiveIconShape(
                        componentKey = testApp.componentKey,
                        packageName = testApp.packageName,
                        globalIconShape = LocalGlobalIconShape.current,
                        customIconShapes = emptyMap(),
                        isReiEnabled = LocalReiEnabled.current,
                        reiSeed = LocalReiSeed.current,
                        reiBaseShapeProbability = LocalReiBaseShapeProbability.current,
                    )
                    SettingsScreen(
                        currentMode = LauncherMode.APP_DRAWER,
                        currentGridSize = HomeGridSize.GRID_4X6,
                        currentIconSizeOption = AppIconSizeOption.MEDIUM,
                        showHomeAppLabels = true,
                        showDockBackground = true,
                        currentSearchSpherePosition = SearchSpherePosition.LEFT,
                        hapticsEnabled = false,
                        pixelEdgeEnabled = false,
                        currentThemeMode = ThemeMode.SYSTEM,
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
                        onBack = {},
                        isReiEnabled = true,
                        reiBaseShapeProbability = probabilityState,
                        onChangeReiBaseShapeProbability = { probabilityState = it },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("settings_debug_header").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_debug_header").assertTextEquals("Debug")
        composeRule.onNodeWithTag("rei_base_probability_value")
            .performScrollTo()
            .assertTextEquals("Probabilidad forma base: 50%")

        composeRule.onNodeWithTag("rei_base_probability_slider")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(100f) }
        composeRule.waitForIdle()

        assertEquals(100, probabilityState)
        assertEquals(IconShape.CIRCLE, lastObservedEffectiveShape)
        composeRule.onNodeWithTag("rei_base_probability_value")
            .assertTextEquals("Probabilidad forma base: 100%")

        composeRule.onNodeWithTag("rei_base_probability_slider")
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        composeRule.waitForIdle()

        assertEquals(0, probabilityState)
        assertTrue(lastObservedEffectiveShape != IconShape.CIRCLE)
        composeRule.onNodeWithTag("rei_base_probability_value")
            .assertTextEquals("Probabilidad forma base: 0%")
    }

    @Test
    fun cookie12SidedAndFattenedSlantedPill_stayNormalizedAndMorphSmoothlyFromCircle() {
        val density = Density(2f)
        val canvasSize = Size(100f, 100f)

        val cookiePolygon = IconShape.COOKIE_12_SIDED.toRoundedPolygon()
        val cookieBounds = cookiePolygon.calculateBounds()
        assertTrue(cookieBounds[0] >= -0.01f && cookieBounds[1] >= -0.01f)
        assertTrue(cookieBounds[2] <= 1.01f && cookieBounds[3] <= 1.01f)
        assertTrue(
            "Expected COOKIE_12_SIDED to avoid degenerate sub-pixel micro-cubics",
            cookiePolygon.cubics.none { c ->
                kotlin.math.hypot((c.anchor1X - c.anchor0X).toDouble(), (c.anchor1Y - c.anchor0Y).toDouble()) < 0.01
            },
        )

        val pillPolygon = IconShape.SLANTED_PILL.toRoundedPolygon()
        val pillBounds = FloatArray(4).also { pillPolygon.calculateBounds(it, approximate = false) }
        val pillWidth = pillBounds[2] - pillBounds[0]
        val pillHeight = pillBounds[3] - pillBounds[1]
        assertEquals(0.5f, (pillBounds[0] + pillBounds[2]) / 2f, 0.002f)
        assertEquals(0.5f, (pillBounds[1] + pillBounds[3]) / 2f, 0.002f)
        assertTrue("Expected normalized pill left >= -0.002f, got ${pillBounds[0]}", pillBounds[0] >= -0.002f)
        assertTrue("Expected normalized pill top >= -0.002f, got ${pillBounds[1]}", pillBounds[1] >= -0.002f)
        assertTrue("Expected normalized pill right <= 1.002f, got ${pillBounds[2]}", pillBounds[2] <= 1.002f)
        assertTrue("Expected normalized pill bottom <= 1.002f, got ${pillBounds[3]}", pillBounds[3] <= 1.002f)
        assertTrue("Expected normalized pill width in [0.99, 1.005], got $pillWidth", pillWidth in 0.99f..1.005f)
        assertTrue("Expected normalized pill height in [0.99, 1.005], got $pillHeight", pillHeight in 0.99f..1.005f)
        assertEquals(1.04f, IconShape.SLANTED_PILL.visualScale, 0.0001f)

        for (shape in listOf(IconShape.COOKIE_12_SIDED, IconShape.SLANTED_PILL)) {
            val morph = Morph(IconShape.CIRCLE.toRoundedPolygon(), shape.toRoundedPolygon())
            for (fraction in listOf(0f, 0.35f, 0.7f, 1f)) {
                val outline = MorphPolygonShape(morph, fraction).createOutline(
                    size = canvasSize,
                    layoutDirection = LayoutDirection.Ltr,
                    density = density,
                )
                assertTrue(outline is Outline.Generic)
            }
        }
    }

    @Test
    fun iconShapePickerBottomSheet_switchesToCookie12AndSlantedPillWithBevelsWithoutHanging() {
        var selectedShape by mutableStateOf(IconShape.CIRCLE)

        composeRule.setContent {
            RepixelTheme {
                CompositionLocalProvider(
                    LocalEnhancedIconsEnabled provides true,
                    LocalIconBevelStrength provides IconBevelStrength.MEDIUM,
                    LocalIconBevelSoftGlowEnabled provides true,
                ) {
                    IconShapePickerBottomSheet(
                        app = testApp,
                        currentShape = selectedShape,
                        globalIconShape = IconShape.CIRCLE,
                        hasCustomOverride = selectedShape != IconShape.CIRCLE,
                        loadIcon = { null },
                        getCachedIcon = { null },
                        onSelectShape = { selectedShape = it },
                        onResetShape = { selectedShape = IconShape.CIRCLE },
                        onDismiss = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        listOf(
            IconShape.COOKIE_12_SIDED,
            IconShape.SLANTED_PILL,
            IconShape.COOKIE_6_SIDED,
            IconShape.COOKIE_12_SIDED,
            IconShape.SLANTED_PILL,
        ).forEach { target ->
            composeRule.onNodeWithTag("icon_shape_option_${target.name.lowercase()}")
                .performScrollTo()
                .performClick()
            composeRule.waitForIdle()
            assertEquals(target, selectedShape)
        }
    }

    @Test
    fun baseShapePicker_rendersAllSixShapesAndSelectsSingleBaseStatelessly() {
        var selectedBase by mutableStateOf(IconShape.CIRCLE)
        val selectedEvents = mutableListOf<IconShape>()

        composeRule.setContent {
            RepixelTheme {
                BaseShapePicker(
                    availableShapes = IconShape.entries,
                    baseShape = selectedBase,
                    onSelectBaseShape = { next ->
                        selectedEvents += next
                        selectedBase = next
                    },
                )
            }
        }

        composeRule.onNodeWithTag("rei_base_shape_picker").assertIsDisplayed()
        IconShape.entries.forEach { shape ->
            composeRule.onNodeWithTag("rei_base_shape_option_${shape.name.lowercase()}")
                .assertIsDisplayed()
        }
        composeRule.onNodeWithTag("rei_base_shape_option_circle").assertIsSelected()
        composeRule.onNodeWithTag("rei_base_shape_check_circle", useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag("rei_base_shape_check_squircle", useUnmergedTree = true)
            .assertDoesNotExist()

        composeRule.onNodeWithTag("rei_base_shape_option_squircle").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(IconShape.SQUIRCLE), selectedEvents)
        assertEquals(IconShape.SQUIRCLE, selectedBase)
        composeRule.onNodeWithTag("rei_base_shape_option_squircle").assertIsSelected()
        composeRule.onNodeWithTag("rei_base_shape_check_squircle", useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag("rei_base_shape_check_circle", useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun reiAccentShapesPicker_locksBaseAndHidesCheckOnLastRemainingAccent() {
        val baseShape = IconShape.CIRCLE
        var enabledAccents by mutableStateOf<Set<IconShape>>(
            IconShape.entries.filterTo(LinkedHashSet()) { it != baseShape }
        )
        val toggledEvents = mutableListOf<IconShape>()

        composeRule.setContent {
            RepixelTheme {
                ReiAccentShapesPicker(
                    availableShapes = IconShape.entries,
                    baseShape = baseShape,
                    enabledAccentShapes = enabledAccents,
                    onToggleAccentShape = { shape ->
                        toggledEvents += shape
                        enabledAccents = if (shape in enabledAccents) {
                            enabledAccents - shape
                        } else {
                            enabledAccents + shape
                        }
                    },
                )
            }
        }

        composeRule.onNodeWithTag("rei_accent_shapes_picker").assertIsDisplayed()
        // Base shape is shown active, locked (disabled), with Base badge and no check icon
        composeRule.onNodeWithTag("rei_accent_shape_option_circle")
            .assertIsDisplayed()
            .assertIsNotEnabled()
            .assertIsOn()
        composeRule.onNodeWithTag("rei_accent_shape_base_badge_circle", useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag("rei_accent_shape_check_circle", useUnmergedTree = true)
            .assertDoesNotExist()

        // All 5 accent shapes start checked with corner check badge visible
        IconShape.entries.filter { it != baseShape }.forEach { shape ->
            composeRule.onNodeWithTag("rei_accent_shape_option_${shape.name.lowercase()}")
                .assertIsDisplayed()
                .assertIsEnabled()
                .assertIsOn()
            composeRule.onNodeWithTag(
                "rei_accent_shape_check_${shape.name.lowercase()}",
                useUnmergedTree = true,
            ).assertIsDisplayed()
        }

        // Disable 4 accents, leaving only SQUIRCLE as the sole accent shape
        listOf(
            IconShape.COOKIE_6_SIDED,
            IconShape.COOKIE_12_SIDED,
            IconShape.ROUNDED_HEXAGON,
            IconShape.SLANTED_PILL,
        ).forEach { shape ->
            composeRule.onNodeWithTag("rei_accent_shape_option_${shape.name.lowercase()}").performClick()
        }
        composeRule.waitForIdle()
        assertEquals(setOf(IconShape.SQUIRCLE), enabledAccents)
        // Last remaining accent stays highlighted (On) while hiding its check badge via AnimatedVisibility
        composeRule.onNodeWithTag("rei_accent_shape_option_squircle").assertIsOn()
        composeRule.onNodeWithTag("rei_accent_shape_check_squircle", useUnmergedTree = true)
            .assertDoesNotExist()

        // Tapping the single remaining accent ignores unchecking
        toggledEvents.clear()
        composeRule.onNodeWithTag("rei_accent_shape_option_squircle").performClick()
        composeRule.waitForIdle()
        assertTrue(toggledEvents.isEmpty())
        assertEquals(setOf(IconShape.SQUIRCLE), enabledAccents)
        composeRule.onNodeWithTag("rei_accent_shape_option_squircle").assertIsOn()

        // Re-enabling COOKIE_6_SIDED brings back check badges on both accent shapes (base stays locked)
        composeRule.onNodeWithTag("rei_accent_shape_option_cookie_6_sided").performClick()
        composeRule.waitForIdle()
        assertEquals(setOf(IconShape.SQUIRCLE, IconShape.COOKIE_6_SIDED), enabledAccents)
        composeRule.onNodeWithTag("rei_accent_shape_check_squircle", useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag("rei_accent_shape_check_cookie_6_sided", useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag("rei_accent_shape_base_badge_circle", useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun resolveReiIconShape_usesBaseShapeAndEnabledAccentPoolAndKeepsCustomPriority() {
        val seed = 7777777L
        val packages = (1..80).map { "com.example.filtered$it" }
        val customBase = IconShape.SQUIRCLE
        val accentPool = setOf(IconShape.COOKIE_6_SIDED, IconShape.ROUNDED_HEXAGON)

        // 100% probability -> always returns custom baseShape
        val allBase = packages.map {
            resolveReiIconShape(
                packageName = it,
                reiSeed = seed,
                baseShapeProbability = 100,
                baseShape = customBase,
                enabledAccentShapes = accentPool,
            )
        }
        assertTrue(allBase.all { it == customBase })

        // 0% probability -> chooses exclusively within enabledAccentShapes (never baseShape)
        val accentsOnly = packages.map {
            resolveReiIconShape(
                packageName = it,
                reiSeed = seed,
                baseShapeProbability = 0,
                baseShape = customBase,
                enabledAccentShapes = accentPool + customBase, // defensive even if base leaked
            )
        }
        assertEquals(accentPool, accentsOnly.toSet())

        // 50% probability -> mix of customBase and accentPool only
        val mixed = packages.map {
            resolveReiIconShape(
                packageName = it,
                reiSeed = seed,
                baseShapeProbability = 50,
                baseShape = customBase,
                enabledAccentShapes = accentPool,
            )
        }
        assertTrue(mixed.all { it == customBase || it in accentPool })
        assertTrue(mixed.any { it == customBase })
        assertTrue(mixed.any { it in accentPool })

        // Empty accent set passed directly -> safe fallback to baseShape without exception
        val emptyPool = packages.map {
            resolveReiIconShape(
                packageName = it,
                reiSeed = seed,
                baseShapeProbability = 0,
                baseShape = customBase,
                enabledAccentShapes = emptySet(),
            )
        }
        assertTrue(emptyPool.all { it == customBase })

        // reiCustomShapes still wins even if that shape is neither base nor in accentPool
        assertEquals(
            IconShape.SLANTED_PILL,
            resolveEffectiveIconShape(
                componentKey = testApp.componentKey,
                packageName = testApp.packageName,
                globalIconShape = IconShape.CIRCLE,
                customIconShapes = emptyMap(),
                isReiEnabled = true,
                reiSeed = seed,
                reiCustomShapes = mapOf(testApp.packageName to IconShape.SLANTED_PILL),
                reiBaseShapeProbability = 100,
                reiBaseShape = customBase,
                reiEnabledAccentShapes = accentPool,
            ),
        )
    }

    @Test
    fun launcherViewModel_enforcesDisjointBaseAndMinOneAccentAcrossBaseSwitchesAndReload() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("repixel_ui_shape_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        val initialVm = LauncherViewModel(app)
        assertEquals(IconShape.SQUIRCLE, initialVm.globalIconShape.value)
        assertEquals(IconShape.SQUIRCLE, initialVm.reiBaseShape.value)
        assertEquals(
            IconShape.defaultReiEnabledAccentShapes(IconShape.SQUIRCLE),
            initialVm.reiEnabledAccentShapes.value,
        )
        assertTrue(IconShape.CIRCLE in initialVm.reiEnabledAccentShapes.value)
        assertFalse(IconShape.ROUNDED_HEXAGON in initialVm.reiEnabledAccentShapes.value)

        // Disable remaining 3 accents (ROUNDED_HEXAGON is already off by default), leaving only COOKIE_12_SIDED
        listOf(
            IconShape.CIRCLE,
            IconShape.COOKIE_6_SIDED,
            IconShape.SLANTED_PILL,
        ).forEach { initialVm.toggleReiAccentShape(it) }
        assertEquals(setOf(IconShape.COOKIE_12_SIDED), initialVm.reiEnabledAccentShapes.value)

        // Attempting to toggle baseShape or uncheck the last accent is ignored
        initialVm.toggleReiAccentShape(IconShape.SQUIRCLE)
        initialVm.toggleReiAccentShape(IconShape.COOKIE_12_SIDED)
        assertEquals(setOf(IconShape.COOKIE_12_SIDED), initialVm.reiEnabledAccentShapes.value)

        // Switching baseShape to COOKIE_12_SIDED (the only accent) updates BOTH globalIconShape & reiBaseShape,
        // removes it from accents, and automatically promotes the old baseShape (SQUIRCLE) into accents -> always 2 active shapes!
        initialVm.setReiBaseShape(IconShape.COOKIE_12_SIDED)
        assertEquals(IconShape.COOKIE_12_SIDED, initialVm.globalIconShape.value)
        assertEquals(IconShape.COOKIE_12_SIDED, initialVm.reiBaseShape.value)
        assertEquals(setOf(IconShape.SQUIRCLE), initialVm.reiEnabledAccentShapes.value)
        assertFalse(initialVm.reiBaseShape.value in initialVm.reiEnabledAccentShapes.value)

        // With REI OFF, resolveEffectiveIconShape uses the updated globalIconShape directly
        assertEquals(
            IconShape.COOKIE_12_SIDED,
            resolveEffectiveIconShape(
                componentKey = testApp.componentKey,
                packageName = testApp.packageName,
                globalIconShape = initialVm.globalIconShape.value,
                customIconShapes = emptyMap(),
                isReiEnabled = false,
                reiSeed = initialVm.reiSeed.value,
                reiCustomShapes = emptyMap(),
            ),
        )

        // Add CIRCLE as a second accent, then switch baseShape to CIRCLE:
        // CIRCLE is removed from accents, while old base (COOKIE_12_SIDED) returns to accents alongside SQUIRCLE
        initialVm.toggleReiAccentShape(IconShape.CIRCLE)
        assertEquals(setOf(IconShape.SQUIRCLE, IconShape.CIRCLE), initialVm.reiEnabledAccentShapes.value)
        initialVm.setReiBaseShape(IconShape.CIRCLE)
        assertEquals(IconShape.CIRCLE, initialVm.globalIconShape.value)
        assertEquals(IconShape.CIRCLE, initialVm.reiBaseShape.value)
        assertEquals(setOf(IconShape.SQUIRCLE, IconShape.COOKIE_12_SIDED), initialVm.reiEnabledAccentShapes.value)

        // Reloading ViewModel preserves explicit saved CIRCLE globalIconShape, reiBaseShape, and reiEnabledAccentShapes
        val reloadedVm = LauncherViewModel(app)
        assertEquals(IconShape.CIRCLE, reloadedVm.globalIconShape.value)
        assertEquals(IconShape.CIRCLE, reloadedVm.reiBaseShape.value)
        assertEquals(setOf(IconShape.SQUIRCLE, IconShape.COOKIE_12_SIDED), reloadedVm.reiEnabledAccentShapes.value)
    }

    @Test
    fun launcherViewModel_remembersManuallyDisabledAccentsAfterLeavingGlobalBase() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("repixel_ui_shape_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        val vm = LauncherViewModel(app)
        // ROUNDED_HEXAGON starts off by default in REI accents
        assertFalse(IconShape.ROUNDED_HEXAGON in vm.reiEnabledAccentShapes.value)

        // User selects ROUNDED_HEXAGON as global base shape
        vm.setReiBaseShape(IconShape.ROUNDED_HEXAGON)
        assertEquals(IconShape.ROUNDED_HEXAGON, vm.reiBaseShape.value)
        assertTrue(IconShape.CIRCLE in vm.reiEnabledAccentShapes.value)

        // Simulate process restart while ROUNDED_HEXAGON is still the global base shape
        val reloadedAtDisabledBase = LauncherViewModel(app)
        assertEquals(IconShape.ROUNDED_HEXAGON, reloadedAtDisabledBase.reiBaseShape.value)

        // Leaving ROUNDED_HEXAGON behind for SQUIRCLE must NOT re-enable ROUNDED_HEXAGON
        reloadedAtDisabledBase.setReiBaseShape(IconShape.SQUIRCLE)
        assertEquals(IconShape.SQUIRCLE, reloadedAtDisabledBase.reiBaseShape.value)
        assertFalse(IconShape.ROUNDED_HEXAGON in reloadedAtDisabledBase.reiEnabledAccentShapes.value)
        assertTrue(IconShape.CIRCLE in reloadedAtDisabledBase.reiEnabledAccentShapes.value)

        // Leaving SQUIRCLE (which was never disabled) for CIRCLE restores SQUIRCLE but keeps ROUNDED_HEXAGON off
        reloadedAtDisabledBase.setReiBaseShape(IconShape.CIRCLE)
        assertTrue(IconShape.SQUIRCLE in reloadedAtDisabledBase.reiEnabledAccentShapes.value)
        assertFalse(IconShape.ROUNDED_HEXAGON in reloadedAtDisabledBase.reiEnabledAccentShapes.value)

        // If user manually re-enables ROUNDED_HEXAGON, future base switches keep it active again
        reloadedAtDisabledBase.toggleReiAccentShape(IconShape.ROUNDED_HEXAGON)
        assertTrue(IconShape.ROUNDED_HEXAGON in reloadedAtDisabledBase.reiEnabledAccentShapes.value)
        reloadedAtDisabledBase.setReiBaseShape(IconShape.ROUNDED_HEXAGON)
        reloadedAtDisabledBase.setReiBaseShape(IconShape.CIRCLE)
        assertTrue(IconShape.ROUNDED_HEXAGON in reloadedAtDisabledBase.reiEnabledAccentShapes.value)
    }

    @Test
    fun iconsAppearanceSettings_baseAndAccentPickersCoordinateAndEnforceMinimumTwoShapes() {
        var reiEnabled by mutableStateOf(false)
        var baseShape by mutableStateOf(IconShape.CIRCLE)
        var accentShapes by mutableStateOf(setOf(IconShape.SQUIRCLE, IconShape.COOKIE_6_SIDED))

        composeRule.setContent {
            RepixelTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    IconsAppearanceSettingsContent(
                        currentIconSizeOption = AppIconSizeOption.MEDIUM,
                        showHomeAppLabels = true,
                        enhancedIconsEnabled = true,
                        themedIconsEnabled = false,
                        currentBevelStrength = IconBevelStrength.LOW,
                        bevelSoftGlowEnabled = true,
                        currentThemeMode = ThemeMode.SYSTEM,
                        dynamicColorEnabled = true,
                        onSelectIconSize = {},
                        onToggleShowHomeLabels = {},
                        onSelectBevelStrength = {},
                        onToggleBevelSoftGlow = {},
                        onSelectThemeMode = {},
                        onToggleDynamicColor = {},
                        isReiEnabled = reiEnabled,
                        onToggleRei = { reiEnabled = it },
                        onShuffleReiSeed = {},
                        reiBaseShape = baseShape,
                        onSelectReiBaseShape = { nextBase ->
                            val oldBase = baseShape
                            if (nextBase != oldBase) {
                                baseShape = nextBase
                                accentShapes = (accentShapes - nextBase) + oldBase
                            }
                        },
                        reiEnabledAccentShapes = accentShapes,
                        onToggleReiAccentShape = { shape ->
                            if (shape != baseShape) {
                                accentShapes = if (shape in accentShapes) {
                                    if (accentShapes.size <= 1) accentShapes else accentShapes - shape
                                } else {
                                    accentShapes + shape
                                }
                            }
                        },
                    )
                }
            }
        }

        // Even with REI OFF, BaseShapeSettingsCard is visible right at the top of the Icons section
        composeRule.onNodeWithTag("base_shape_settings_card").assertIsDisplayed()
        composeRule.onNodeWithTag("rei_base_shape_picker").assertIsDisplayed()
        composeRule.onNodeWithTag("rei_accent_shapes_picker").assertDoesNotExist()

        // Selecting ROUNDED_HEXAGON while REI is OFF updates the base shape
        composeRule.onNodeWithTag("rei_base_shape_option_rounded_hexagon").performClick()
        composeRule.waitForIdle()
        assertEquals(IconShape.ROUNDED_HEXAGON, baseShape)

        // Switch back to CIRCLE and enable REI -> accent picker appears and stays coordinated
        composeRule.onNodeWithTag("rei_base_shape_option_circle").performClick()
        composeRule.waitForIdle()
        assertEquals(IconShape.CIRCLE, baseShape)

        composeRule.onNodeWithTag("rei_enabled_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(reiEnabled)

        composeRule.onNodeWithTag("rei_accent_shapes_picker").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("rei_min_shapes_warning").assertDoesNotExist()
        assertEquals(
            setOf(IconShape.SQUIRCLE, IconShape.COOKIE_6_SIDED, IconShape.ROUNDED_HEXAGON),
            accentShapes,
        )

        // Uncheck ROUNDED_HEXAGON and COOKIE_6_SIDED -> leaves 1 accent (SQUIRCLE), hides its check, shows min-2 warning
        composeRule.onNodeWithTag("rei_accent_shape_option_rounded_hexagon").performScrollTo().performClick()
        composeRule.onNodeWithTag("rei_accent_shape_option_cookie_6_sided").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(setOf(IconShape.SQUIRCLE), accentShapes)
        composeRule.onNodeWithTag("rei_accent_shape_check_squircle", useUnmergedTree = true)
            .assertDoesNotExist()
        composeRule.onNodeWithTag("rei_min_shapes_warning").performScrollTo().assertIsDisplayed()

        // Switch Base shape to SQUIRCLE -> old Base (CIRCLE) automatically becomes the single accent!
        composeRule.onNodeWithTag("rei_base_shape_option_squircle").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(IconShape.SQUIRCLE, baseShape)
        assertEquals(setOf(IconShape.CIRCLE), accentShapes)
        composeRule.onNodeWithTag("rei_accent_shape_base_badge_squircle", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("rei_accent_shape_option_circle").performScrollTo().assertIsOn()
        composeRule.onNodeWithTag("rei_accent_shape_check_circle", useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    @Config(sdk = [34], qualifiers = "es")
    fun resetCustomShapesRow_isAlwaysVisibleDisablesAtZeroAndShowsDynamicDialogCopy() {
        var isReiEnabled by mutableStateOf(false)
        var customCount by mutableIntStateOf(0)
        var resetCalls by mutableIntStateOf(0)

        composeRule.setContent {
            RepixelTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    IconsAppearanceSettingsContent(
                        currentIconSizeOption = AppIconSizeOption.MEDIUM,
                        showHomeAppLabels = true,
                        enhancedIconsEnabled = true,
                        themedIconsEnabled = false,
                        currentBevelStrength = IconBevelStrength.LOW,
                        bevelSoftGlowEnabled = true,
                        currentThemeMode = ThemeMode.SYSTEM,
                        dynamicColorEnabled = true,
                        onSelectIconSize = {},
                        onToggleShowHomeLabels = {},
                        onSelectBevelStrength = {},
                        onToggleBevelSoftGlow = {},
                        onSelectThemeMode = {},
                        onToggleDynamicColor = {},
                        isReiEnabled = isReiEnabled,
                        onToggleRei = { isReiEnabled = it },
                        customShapesCount = customCount,
                        onResetCustomShapes = {
                            resetCalls++
                            customCount = 0
                        },
                    )
                }
            }
        }

        // Visible right under BaseShapePicker even when REI is OFF; disabled when count == 0
        composeRule.onNodeWithTag("base_shape_settings_card").assertIsDisplayed()
        composeRule.onNodeWithTag("reset_custom_shapes_row")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsNotEnabled()
        composeRule.onNodeWithTag("reset_custom_shapes_subtitle", useUnmergedTree = true)
            .assertTextEquals("Ninguna app personalizada")

        // With 2 customized apps and REI OFF -> enabled, shows base-shape confirmation message
        customCount = 2
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reset_custom_shapes_row")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
        composeRule.onNodeWithTag("reset_custom_shapes_subtitle", useUnmergedTree = true)
            .assertTextEquals("2 apps personalizadas")

        composeRule.onNodeWithTag("reset_custom_shapes_row").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reset_custom_shapes_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("reset_custom_shapes_dialog_title")
            .assertTextEquals("¿Restablecer íconos?")
        composeRule.onNodeWithTag("reset_custom_shapes_dialog_message")
            .assertTextEquals("Se quitarán las formas personalizadas de 2 apps y volverán a usar la forma base.")

        // Cancel dismisses without resetting
        composeRule.onNodeWithTag("reset_custom_shapes_cancel_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reset_custom_shapes_dialog").assertDoesNotExist()
        assertEquals(0, resetCalls)
        assertEquals(2, customCount)

        // Enable REI -> dialog message switches to Motor REI wording, and Confirm triggers reset
        isReiEnabled = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reset_custom_shapes_row").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reset_custom_shapes_dialog_message")
            .assertTextEquals("Se quitarán las formas personalizadas de 2 apps y volverán a seguir el Motor REI.")
        composeRule.onNodeWithTag("reset_custom_shapes_confirm_button").performClick()
        composeRule.waitForIdle()

        assertEquals(1, resetCalls)
        assertEquals(0, customCount)
        composeRule.onNodeWithTag("reset_custom_shapes_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("reset_custom_shapes_row").assertIsNotEnabled()
        composeRule.onNodeWithTag("reset_custom_shapes_subtitle", useUnmergedTree = true)
            .assertTextEquals("Ninguna app personalizada")
    }

    @Test
    fun launcherViewModel_resetAllCustomIconShapesClearsOnlyCustomMapsAndPreservesReiConfig() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("repixel_ui_shape_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        val vm = LauncherViewModel(app)
        vm.setReiBaseShape(IconShape.SQUIRCLE)
        vm.toggleReiAccentShape(IconShape.SLANTED_PILL)
        vm.setReiBaseShapeProbability(85)
        vm.shuffleReiSeed()

        val expectedSeed = vm.reiSeed.value
        val expectedAccents = vm.reiEnabledAccentShapes.value

        // Add normal-mode custom override and REI-mode custom overrides
        vm.setReiEnabled(false)
        vm.setCustomIconShape("com.example.a/Main", IconShape.COOKIE_6_SIDED)
        vm.setReiEnabled(true)
        vm.setCustomIconShape("com.example.a/Main", IconShape.COOKIE_12_SIDED)
        vm.setCustomIconShape("com.example.b/Main", IconShape.ROUNDED_HEXAGON)

        assertEquals(1, vm.customIconShapes.value.size)
        assertEquals(2, vm.reiCustomShapes.value.size)

        vm.resetAllCustomIconShapes()

        assertTrue(vm.reiCustomShapes.value.isEmpty())
        assertTrue(vm.customIconShapes.value.isEmpty())
        assertTrue(vm.isReiEnabled.value)
        assertEquals(IconShape.SQUIRCLE, vm.globalIconShape.value)
        assertEquals(IconShape.SQUIRCLE, vm.reiBaseShape.value)
        assertEquals(expectedAccents, vm.reiEnabledAccentShapes.value)
        assertEquals(85, vm.reiBaseShapeProbability.value)
        assertEquals(expectedSeed, vm.reiSeed.value)

        // Reloading ViewModel confirms custom shapes stay empty and all REI/base config persists
        val reloaded = LauncherViewModel(app)
        assertTrue(reloaded.reiCustomShapes.value.isEmpty())
        assertTrue(reloaded.customIconShapes.value.isEmpty())
        assertTrue(reloaded.isReiEnabled.value)
        assertEquals(IconShape.SQUIRCLE, reloaded.globalIconShape.value)
        assertEquals(IconShape.SQUIRCLE, reloaded.reiBaseShape.value)
        assertEquals(expectedAccents, reloaded.reiEnabledAccentShapes.value)
        assertEquals(85, reloaded.reiBaseShapeProbability.value)
        assertEquals(expectedSeed, reloaded.reiSeed.value)
    }

    @Test
    @Config(sdk = [34], qualifiers = "es")
    fun settingsDebug_hidesRemovedLegacyDrawerControlsAndPersistsSpanishDrawerOpacity() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("repixel_ui_shape_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        val vm = LauncherViewModel(app)
        assertEquals(0.90f, vm.debugFlags.value.optimizedDrawerOpacity, 0.0001f)

        var debugFlagsState by mutableStateOf(vm.debugFlags.value)
        var isBlurConfigured by mutableStateOf(false)

        composeRule.setContent {
            RepixelTheme {
                SettingsScreen(
                    currentMode = LauncherMode.APP_DRAWER,
                    currentGridSize = HomeGridSize.GRID_4X6,
                    currentIconSizeOption = AppIconSizeOption.MEDIUM,
                    showHomeAppLabels = true,
                    showDockBackground = true,
                    currentSearchSpherePosition = SearchSpherePosition.RIGHT,
                    hapticsEnabled = false,
                    pixelEdgeEnabled = false,
                    currentThemeMode = ThemeMode.SYSTEM,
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
                    onBack = {},
                    realBlurEnabled = isBlurConfigured,
                    hasBlurWallpaperFile = isBlurConfigured,
                    debugFlags = debugFlagsState,
                    onChangeOptimizedDrawerOpacity = { next ->
                        vm.setOptimizedDrawerOpacity(next)
                        debugFlagsState = vm.debugFlags.value
                    },
                )
            }
        }

        composeRule.onNodeWithTag("debug_morph_threshold_value").assertDoesNotExist()
        composeRule.onNodeWithTag("debug_morph_threshold_slider").assertDoesNotExist()
        composeRule.onNodeWithTag("debug_use_optimized_drawer_row").assertDoesNotExist()
        composeRule.onNodeWithTag("debug_use_optimized_drawer_switch").assertDoesNotExist()

        // Without blur configured: slider is disabled, label reflects 100% opaque surfaces, notice is shown
        composeRule.onNodeWithTag("debug_optimized_drawer_opacity_value")
            .performScrollTo()
            .assertTextEquals("Opacidad de superficies: 100%")
        composeRule.onNodeWithTag("debug_optimized_drawer_opacity_slider")
            .performScrollTo()
            .assertIsNotEnabled()
        composeRule.onNodeWithTag("debug_drawer_opacity_blur_notice")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Dock", substring = true)

        // Configure blur -> slider enables, notice disappears, saved 90% resumes and can be updated
        isBlurConfigured = true
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("debug_drawer_opacity_blur_notice").assertDoesNotExist()
        composeRule.onNodeWithTag("debug_optimized_drawer_opacity_value")
            .performScrollTo()
            .assertTextEquals("Opacidad de superficies: 90%")

        composeRule.onNodeWithTag("debug_optimized_drawer_opacity_slider")
            .performScrollTo()
            .assertIsEnabled()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.50f) }
        composeRule.waitForIdle()

        assertEquals(0.50f, debugFlagsState.optimizedDrawerOpacity, 0.001f)
        assertEquals(0.50f, vm.debugFlags.value.optimizedDrawerOpacity, 0.001f)
        composeRule.onNodeWithTag("debug_optimized_drawer_opacity_value")
            .assertTextEquals("Opacidad de superficies: 50%")

        // Disabling blur again forces 100% display while preserving saved 50%
        isBlurConfigured = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("debug_optimized_drawer_opacity_value")
            .assertTextEquals("Opacidad de superficies: 100%")
        composeRule.onNodeWithTag("debug_optimized_drawer_opacity_slider").assertIsNotEnabled()

        val reloaded = LauncherViewModel(app)
        assertEquals(0.50f, reloaded.debugFlags.value.optimizedDrawerOpacity, 0.001f)
    }

    @Test
    fun drawerMorph_startsFromDynamicBaseShapeAndReusesPathAcrossBaseChanges() {
        val density = Density(2f)
        val canvasSize = Size(128f, 128f)
        val sharedPath = android.graphics.Path()
        val sharedMatrix = android.graphics.Matrix()

        // Verify reusable Path + Matrix rewind cleanly for non-circle baseShape morphs
        val pairs = listOf(
            IconShape.SQUIRCLE to IconShape.CIRCLE,
            IconShape.COOKIE_12_SIDED to IconShape.SLANTED_PILL,
        )
        pairs.forEach { (start, end) ->
            val morph = Morph(start.toRoundedPolygon(), end.toRoundedPolygon())
            listOf(0f, 0.5f, 1f).forEach { fraction ->
                val outline = MorphPolygonShape(
                    morph = morph,
                    percentage = fraction,
                    reusablePath = sharedPath,
                    reusableMatrix = sharedMatrix,
                ).createOutline(canvasSize, LayoutDirection.Ltr, density)
                assertTrue(outline is Outline.Generic)
                assertFalse((outline as Outline.Generic).path.getBounds().isEmpty)
            }
        }

        // Verify OptimizedAppDrawer reacts cleanly when baseShape changes live (CIRCLE -> SQUIRCLE -> COOKIE_12_SIDED)
        val apps = listOf(
            AppInfo("BaseMatch", "com.example.basematch", "Main"),
            AppInfo("CustomCircle", "com.example.customcircle", "Main"),
            AppInfo("AccentApp", "com.example.accentapp", "Main"),
        )
        var currentBase by mutableStateOf(IconShape.CIRCLE)
        lateinit var drawerProgressRef: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>
        val clicked = mutableListOf<AppInfo>()

        composeRule.setContent {
            RepixelTheme {
                CompositionLocalProvider(
                    LocalGlobalIconShape provides currentBase,
                    LocalReiBaseShape provides currentBase,
                    LocalReiEnabled provides true,
                    LocalReiSeed provides 424242L,
                    LocalReiBaseShapeProbability provides 50,
                    LocalReiCustomIconShapes provides mapOf(
                        "com.example.customcircle" to IconShape.CIRCLE,
                        "com.example.basematch" to currentBase,
                    ),
                ) {
                    val drawerProgress = remember { Animatable(0.75f) }
                    drawerProgressRef = drawerProgress
                    OptimizedAppDrawer(
                        apps = OptimizedAppList(apps),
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
                        onAppClick = { clicked += it },
                        onAppLongClick = {},
                        onStartAppDrag = { _, _ -> },
                        onInteractiveDrawerDraggingChanged = {},
                        onCloseDrawer = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        listOf(IconShape.SQUIRCLE, IconShape.COOKIE_12_SIDED, IconShape.CIRCLE).forEach { nextBase ->
            currentBase = nextBase
            composeRule.waitForIdle()
            composeRule.runOnUiThread {
                kotlinx.coroutines.runBlocking {
                    drawerProgressRef.snapTo(0.50f)
                    drawerProgressRef.snapTo(0.75f)
                    drawerProgressRef.snapTo(1.0f)
                }
            }
            composeRule.waitForIdle()
        }

        composeRule.onNodeWithText("CustomCircle").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(1, clicked.size)
        assertEquals("com.example.customcircle", clicked.first().packageName)
    }

    @Test
    fun classifyAppShapeCategory_mapsGamesSystemAndDefaultCorrectly() {
        val gameByCategory = ApplicationInfo().apply {
            category = ApplicationInfo.CATEGORY_GAME
        }
        assertEquals(AppShapeCategory.GAME, InstalledAppsRepository.classifyAppShapeCategory(gameByCategory))

        @Suppress("DEPRECATION")
        val gameByLegacyFlag = ApplicationInfo().apply {
            flags = ApplicationInfo.FLAG_IS_GAME
        }
        assertEquals(AppShapeCategory.GAME, InstalledAppsRepository.classifyAppShapeCategory(gameByLegacyFlag))

        val systemApp = ApplicationInfo().apply {
            flags = ApplicationInfo.FLAG_SYSTEM
        }
        assertEquals(AppShapeCategory.SYSTEM, InstalledAppsRepository.classifyAppShapeCategory(systemApp))

        val updatedSystemApp = ApplicationInfo().apply {
            flags = ApplicationInfo.FLAG_UPDATED_SYSTEM_APP
        }
        assertEquals(AppShapeCategory.SYSTEM, InstalledAppsRepository.classifyAppShapeCategory(updatedSystemApp))

        val regularApp = ApplicationInfo()
        assertEquals(AppShapeCategory.DEFAULT, InstalledAppsRepository.classifyAppShapeCategory(regularApp))
        assertEquals(AppShapeCategory.DEFAULT, InstalledAppsRepository.classifyAppShapeCategory(null))
    }

    @Test
    fun resolveEffectiveIconShape_categoryShapesAssignFixedShapesAndRespectManualOverrides() {
        val gameApp = AppInfo("Game", "com.example.game", "Main", AppShapeCategory.GAME)
        val systemApp = AppInfo("Settings", "com.android.settings", "Main", AppShapeCategory.SYSTEM)
        val regularApp = AppInfo("Notes", "com.example.notes", "Main", AppShapeCategory.DEFAULT)

        // When category shapes toggle is enabled, games -> SQUIRCLE and system -> COOKIE_6_SIDED ("Cookie")
        assertEquals(
            IconShape.SQUIRCLE,
            resolveEffectiveIconShape(
                componentKey = gameApp.componentKey,
                packageName = gameApp.packageName,
                globalIconShape = IconShape.CIRCLE,
                customIconShapes = emptyMap(),
                isReiEnabled = true,
                reiSeed = 12345L,
                reiBaseShapeProbability = 100,
                reiBaseShape = IconShape.CIRCLE,
                appCategory = gameApp.shapeCategory,
                reiCategoryShapesEnabled = true,
            ),
        )
        assertEquals(
            IconShape.COOKIE_6_SIDED,
            resolveEffectiveIconShape(
                componentKey = systemApp.componentKey,
                packageName = systemApp.packageName,
                globalIconShape = IconShape.CIRCLE,
                customIconShapes = emptyMap(),
                isReiEnabled = true,
                reiSeed = 12345L,
                reiBaseShapeProbability = 100,
                reiBaseShape = IconShape.CIRCLE,
                appCategory = systemApp.shapeCategory,
                reiCategoryShapesEnabled = true,
            ),
        )

        // Default apps continue using standard REI distribution
        assertEquals(
            IconShape.ROUNDED_HEXAGON,
            resolveEffectiveIconShape(
                componentKey = regularApp.componentKey,
                packageName = regularApp.packageName,
                globalIconShape = IconShape.ROUNDED_HEXAGON,
                customIconShapes = emptyMap(),
                isReiEnabled = true,
                reiSeed = 12345L,
                reiBaseShapeProbability = 100,
                reiBaseShape = IconShape.ROUNDED_HEXAGON,
                appCategory = regularApp.shapeCategory,
                reiCategoryShapesEnabled = true,
            ),
        )

        // Manual per-app REI overrides MUST win over category shapes
        assertEquals(
            IconShape.SLANTED_PILL,
            resolveEffectiveIconShape(
                componentKey = gameApp.componentKey,
                packageName = gameApp.packageName,
                globalIconShape = IconShape.CIRCLE,
                customIconShapes = emptyMap(),
                isReiEnabled = true,
                reiSeed = 12345L,
                reiCustomShapes = mapOf(gameApp.componentKey to IconShape.SLANTED_PILL),
                reiBaseShapeProbability = 100,
                reiBaseShape = IconShape.CIRCLE,
                appCategory = gameApp.shapeCategory,
                reiCategoryShapesEnabled = true,
            ),
        )

        // When disabled, games & system apps follow normal REI engine
        assertEquals(
            IconShape.CIRCLE,
            resolveEffectiveIconShape(
                componentKey = systemApp.componentKey,
                packageName = systemApp.packageName,
                globalIconShape = IconShape.CIRCLE,
                customIconShapes = emptyMap(),
                isReiEnabled = true,
                reiSeed = 12345L,
                reiBaseShapeProbability = 100,
                reiBaseShape = IconShape.CIRCLE,
                appCategory = systemApp.shapeCategory,
                reiCategoryShapesEnabled = false,
            ),
        )
    }

    @Test
    fun reiCategoryShapesAndPhysicsSettings_defaultFalseAndPersistAcrossViewModels() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("repixel_ui_shape_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        val initialVm = LauncherViewModel(app)
        assertFalse(initialVm.reiCategoryShapesEnabled.value)
        assertFalse(initialVm.reiShapePhysicsEnabled.value)

        initialVm.setReiCategoryShapesEnabled(true)
        initialVm.setReiShapePhysicsEnabled(true)
        assertTrue(initialVm.reiCategoryShapesEnabled.value)
        assertTrue(initialVm.reiShapePhysicsEnabled.value)

        val reloadedVm = LauncherViewModel(app)
        assertTrue(reloadedVm.reiCategoryShapesEnabled.value)
        assertTrue(reloadedVm.reiShapePhysicsEnabled.value)

        reloadedVm.setReiCategoryShapesEnabled(false)
        assertFalse(LauncherViewModel(app).reiCategoryShapesEnabled.value)
        assertTrue(LauncherViewModel(app).reiShapePhysicsEnabled.value)
    }

    @Test
    fun reiSettingsUi_togglesCategoryShapesAndShapePhysicsSwitches() {
        var categoryShapes by mutableStateOf(false)
        var shapePhysics by mutableStateOf(false)

        composeRule.setContent {
            RepixelTheme {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    IconsAppearanceSettingsContent(
                        currentIconSizeOption = AppIconSizeOption.MEDIUM,
                        showHomeAppLabels = false,
                        enhancedIconsEnabled = true,
                        currentBevelStrength = IconBevelStrength.BALANCED,
                        bevelSoftGlowEnabled = false,
                        currentThemeMode = ThemeMode.SYSTEM,
                        dynamicColorEnabled = false,
                        onSelectIconSize = {},
                        onToggleShowHomeLabels = {},
                        onSelectBevelStrength = {},
                        onToggleBevelSoftGlow = {},
                        onSelectThemeMode = {},
                        onToggleDynamicColor = {},
                        isReiEnabled = true,
                        reiCategoryShapesEnabled = categoryShapes,
                        onToggleReiCategoryShapes = { categoryShapes = it },
                        reiShapePhysicsEnabled = shapePhysics,
                        onToggleReiShapePhysics = { shapePhysics = it },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("rei_category_shapes_switch")
            .performScrollTo()
            .assertIsOff()
            .performClick()
        composeRule.onNodeWithTag("rei_shape_physics_switch")
            .performScrollTo()
            .assertIsOff()
            .performClick()
        composeRule.waitForIdle()

        assertTrue(categoryShapes)
        assertTrue(shapePhysics)
        composeRule.onNodeWithTag("rei_category_shapes_switch").assertIsOn()
        composeRule.onNodeWithTag("rei_shape_physics_switch").assertIsOn()
    }

    @Test
    fun drawerShapePhysicsState_appliesClampedTiltOnScrollAndResetsWhenDisabled() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val state = DrawerShapePhysicsState(scope = scope, densityScale = 2f)

        // Disabled -> stays at zero
        state.onScrollDelta(deltaY = 120f, nowNanos = 1_000_000_000L)
        assertEquals(0f, state.currentTiltDegrees, 0.0001f)

        // Enabled -> fast vertical scroll produces smoothed tilt clamped within +-MAX_TILT_DEGREES
        state.isEnabled = true
        repeat(6) { step ->
            state.onScrollDelta(deltaY = 200f, nowNanos = 1_000_000_000L + step * 16_000_000L)
        }
        val activeTilt = state.currentTiltDegrees
        assertTrue("Expected positive tilt for downward delta, got $activeTilt", activeTilt > 0.5f)
        assertTrue(
            "Expected tilt clamped within +-MAX_TILT_DEGREES, got $activeTilt",
            activeTilt <= DrawerShapePhysicsDefaults.MAX_TILT_DEGREES,
        )

        // Immediate settle resets cleanly to 0f
        state.triggerSpringSettle(immediate = true)
        assertEquals(0f, state.currentTiltDegrees, 0.0001f)
    }

    @Test
    fun classifyAppShapeCategory_detectsMessagingAppsIncludingSystemSms() {
        val whatsappInfo = ApplicationInfo().apply {
            packageName = "com.whatsapp"
        }
        assertEquals(
            AppShapeCategory.MESSAGING,
            InstalledAppsRepository.classifyAppShapeCategory(whatsappInfo, "com.whatsapp"),
        )

        // System SMS app (e.g. Google Messages) classifies as MESSAGING even with FLAG_SYSTEM
        val googleMessagesInfo = ApplicationInfo().apply {
            packageName = "com.google.android.apps.messaging"
            flags = ApplicationInfo.FLAG_SYSTEM
        }
        assertEquals(
            AppShapeCategory.MESSAGING,
            InstalledAppsRepository.classifyAppShapeCategory(
                googleMessagesInfo,
                "com.google.android.apps.messaging",
            ),
        )

        val socialAppInfo = ApplicationInfo().apply {
            packageName = "com.example.chatapp"
            category = ApplicationInfo.CATEGORY_SOCIAL
        }
        assertEquals(
            AppShapeCategory.MESSAGING,
            InstalledAppsRepository.classifyAppShapeCategory(socialAppInfo, "com.example.chatapp"),
        )
    }

    @Test
    fun reiCategoryShapesConfig_persistsBuiltInAndCustomCategoriesAndResolvesPrecedence() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("repixel_ui_shape_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        val vm = LauncherViewModel(app)
        assertEquals(3, vm.reiCategoryShapesConfig.value.rules.size)

        val notesApp = AppInfo("Notes", "com.example.notes", "Main", AppShapeCategory.DEFAULT)
        val chatApp = AppInfo("WhatsApp", "com.whatsapp", "Main", AppShapeCategory.MESSAGING)

        // Default Messaging shape is SLANTED_PILL
        assertEquals(
            IconShape.SLANTED_PILL,
            resolveEffectiveIconShape(
                componentKey = chatApp.componentKey,
                packageName = chatApp.packageName,
                globalIconShape = IconShape.CIRCLE,
                customIconShapes = emptyMap(),
                isReiEnabled = true,
                reiSeed = 123L,
                reiBaseShapeProbability = 100,
                reiBaseShape = IconShape.CIRCLE,
                appCategory = chatApp.shapeCategory,
                reiCategoryShapesEnabled = true,
                reiCategoryShapesConfig = vm.reiCategoryShapesConfig.value,
            ),
        )

        // Create custom category "Work" with ROUNDED_HEXAGON for notesApp and chatApp
        val customRule = ReiCategoryRule(
            id = "custom_work",
            name = "Work",
            builtInCategory = null,
            shape = IconShape.ROUNDED_HEXAGON,
            includedComponentKeys = setOf(notesApp.componentKey, chatApp.componentKey),
        )
        vm.saveReiCategoryRule(customRule)

        // Persist & reload in a new ViewModel
        val reloaded = LauncherViewModel(app)
        val reloadedConfig = reloaded.reiCategoryShapesConfig.value
        assertEquals(4, reloadedConfig.rules.size)
        assertEquals("Work", reloadedConfig.rules.last().name)

        // Custom category overrides both default and built-in auto-detected category
        assertEquals(
            IconShape.ROUNDED_HEXAGON,
            resolveEffectiveIconShape(
                componentKey = notesApp.componentKey,
                packageName = notesApp.packageName,
                globalIconShape = IconShape.CIRCLE,
                customIconShapes = emptyMap(),
                isReiEnabled = true,
                reiSeed = 123L,
                reiBaseShapeProbability = 100,
                reiBaseShape = IconShape.CIRCLE,
                appCategory = notesApp.shapeCategory,
                reiCategoryShapesEnabled = true,
                reiCategoryShapesConfig = reloadedConfig,
            ),
        )
        assertEquals(
            IconShape.ROUNDED_HEXAGON,
            resolveEffectiveIconShape(
                componentKey = chatApp.componentKey,
                packageName = chatApp.packageName,
                globalIconShape = IconShape.CIRCLE,
                customIconShapes = emptyMap(),
                isReiEnabled = true,
                reiSeed = 123L,
                reiBaseShapeProbability = 100,
                reiBaseShape = IconShape.CIRCLE,
                appCategory = chatApp.shapeCategory,
                reiCategoryShapesEnabled = true,
                reiCategoryShapesConfig = reloadedConfig,
            ),
        )

        // Manual per-app override still wins over custom category
        assertEquals(
            IconShape.COOKIE_12_SIDED,
            resolveEffectiveIconShape(
                componentKey = notesApp.componentKey,
                packageName = notesApp.packageName,
                globalIconShape = IconShape.CIRCLE,
                customIconShapes = emptyMap(),
                isReiEnabled = true,
                reiSeed = 123L,
                reiCustomShapes = mapOf(notesApp.componentKey to IconShape.COOKIE_12_SIDED),
                reiBaseShapeProbability = 100,
                reiBaseShape = IconShape.CIRCLE,
                appCategory = notesApp.shapeCategory,
                reiCategoryShapesEnabled = true,
                reiCategoryShapesConfig = reloadedConfig,
            ),
        )

        // Deleting custom category succeeds, while built-in categories cannot be deleted
        reloaded.deleteReiCategoryRule(ReiCategoryShapesConfig.ID_GAMES)
        assertEquals(4, reloaded.reiCategoryShapesConfig.value.rules.size)
        reloaded.deleteReiCategoryRule("custom_work")
        assertEquals(3, LauncherViewModel(app).reiCategoryShapesConfig.value.rules.size)
        assertEquals(3, ReiCategoryConfigCodec.decode("corrupt_json").rules.size)
    }

    @Test
    fun reiCategoryShapesUi_expandsCategoriesAndCreatesCustomCategoryWithSelectedApps() {
        val sampleApps = listOf(
            AppInfo("Chess", "com.example.chess", "Main", AppShapeCategory.GAME),
            AppInfo("Settings", "com.android.settings", "Main", AppShapeCategory.SYSTEM),
            AppInfo("WhatsApp", "com.whatsapp", "Main", AppShapeCategory.MESSAGING),
            AppInfo("Notes", "com.example.notes", "Main", AppShapeCategory.DEFAULT),
        )
        var categoryShapesEnabled by mutableStateOf(false)
        var categoryConfig by mutableStateOf(ReiCategoryShapesConfig())

        composeRule.setContent {
            RepixelTheme {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    IconsAppearanceSettingsContent(
                        currentIconSizeOption = AppIconSizeOption.MEDIUM,
                        showHomeAppLabels = false,
                        enhancedIconsEnabled = true,
                        currentBevelStrength = IconBevelStrength.BALANCED,
                        bevelSoftGlowEnabled = false,
                        currentThemeMode = ThemeMode.SYSTEM,
                        dynamicColorEnabled = false,
                        onSelectIconSize = {},
                        onToggleShowHomeLabels = {},
                        onSelectBevelStrength = {},
                        onToggleBevelSoftGlow = {},
                        onSelectThemeMode = {},
                        onToggleDynamicColor = {},
                        isReiEnabled = true,
                        reiCategoryShapesEnabled = categoryShapesEnabled,
                        onToggleReiCategoryShapes = { categoryShapesEnabled = it },
                        reiCategoryShapesConfig = categoryConfig,
                        allApps = sampleApps,
                        onSaveReiCategoryRule = { updated ->
                            val existing = categoryConfig.rules.indexOfFirst { it.id == updated.id }
                            categoryConfig = ReiCategoryShapesConfig(
                                rules = if (existing >= 0) {
                                    categoryConfig.rules.map { if (it.id == updated.id) updated else it }
                                } else {
                                    categoryConfig.rules + updated
                                },
                            )
                        },
                        onDeleteReiCategoryRule = { id ->
                            categoryConfig = ReiCategoryShapesConfig(
                                rules = categoryConfig.rules.filterNot { it.id == id },
                            )
                        },
                    )
                }
            }
        }

        // Initially collapsed
        composeRule.onNodeWithTag("rei_categories_list").assertDoesNotExist()

        // Tapping the category card header expands Games, System, Messaging, and Create custom card
        composeRule.onNodeWithTag("rei_category_shapes_row").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rei_category_card_builtin_games").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("rei_category_card_builtin_system").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("rei_category_card_builtin_messaging").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("rei_category_create_card").performScrollTo().assertIsDisplayed()

        // Tap the blank card to create a custom category, name it, pick shape, choose Notes, and save
        composeRule.onNodeWithTag("rei_category_create_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rei_category_editor_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("rei_category_editor_save").assertIsNotEnabled()

        composeRule.onNodeWithTag("rei_category_name_input").performTextInput("Work")
        composeRule.onNodeWithTag("rei_category_apps_picker_list")
            .performScrollToNode(hasTestTag("rei_category_shape_option_cookie_12_sided"))
        composeRule.onNodeWithTag("rei_category_shape_option_cookie_12_sided").performClick()
        composeRule.onNodeWithTag("rei_category_apps_picker_list")
            .performScrollToNode(hasTestTag("rei_category_app_row_com.example.notes"))
        composeRule.onNodeWithTag("rei_category_app_row_com.example.notes").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("rei_category_editor_save").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        // Custom rule saved and displayed in the expanded category list
        assertEquals(4, categoryConfig.rules.size)
        val created = categoryConfig.rules.last()
        assertEquals("Work", created.name)
        assertEquals(IconShape.COOKIE_12_SIDED, created.shape)
        assertTrue("com.example.notes/Main" in created.includedComponentKeys)
        composeRule.onNodeWithTag("rei_category_card_${created.id}").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun reiCategoryRuleSwitches_autoDisableMasterWhenAllOffAndPersistSelection() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("repixel_ui_shape_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        val vm = LauncherViewModel(app)
        vm.setReiCategoryShapesEnabled(true)
        assertTrue(vm.reiCategoryShapesEnabled.value)

        // Disable System & Messaging -> only Games remains active, master stays ON
        vm.setReiCategoryRuleEnabled(ReiCategoryShapesConfig.ID_SYSTEM, false)
        vm.setReiCategoryRuleEnabled(ReiCategoryShapesConfig.ID_MESSAGING, false)
        assertTrue(vm.reiCategoryShapesEnabled.value)

        val partialConfig = vm.reiCategoryShapesConfig.value
        assertEquals(
            IconShape.SQUIRCLE,
            partialConfig.resolveShapeFor("com.game/Main", "com.game", AppShapeCategory.GAME),
        )
        assertEquals(
            null,
            partialConfig.resolveShapeFor("com.android.settings/Main", "com.android.settings", AppShapeCategory.SYSTEM),
        )
        assertEquals(
            null,
            partialConfig.resolveShapeFor("com.whatsapp/Main", "com.whatsapp", AppShapeCategory.MESSAGING),
        )

        // Turning master OFF and back ON preserves only Games enabled
        vm.setReiCategoryShapesEnabled(false)
        assertFalse(vm.reiCategoryShapesEnabled.value)
        vm.setReiCategoryShapesEnabled(true)
        assertTrue(vm.reiCategoryShapesEnabled.value)
        assertTrue(vm.reiCategoryShapesConfig.value.rules.first { it.id == ReiCategoryShapesConfig.ID_GAMES }.enabled)
        assertFalse(vm.reiCategoryShapesConfig.value.rules.first { it.id == ReiCategoryShapesConfig.ID_SYSTEM }.enabled)
        assertFalse(vm.reiCategoryShapesConfig.value.rules.first { it.id == ReiCategoryShapesConfig.ID_MESSAGING }.enabled)

        // Turning off the LAST enabled category (Games) automatically turns master OFF
        vm.setReiCategoryRuleEnabled(ReiCategoryShapesConfig.ID_GAMES, false)
        assertFalse(vm.reiCategoryShapesEnabled.value)
        assertFalse(vm.reiCategoryShapesConfig.value.hasAnyEnabledRule)

        // Persists across ViewModel reload
        val reloaded = LauncherViewModel(app)
        assertFalse(reloaded.reiCategoryShapesEnabled.value)
        assertFalse(reloaded.reiCategoryShapesConfig.value.hasAnyEnabledRule)

        // Turning on a single category while master is OFF enables only that category AND master
        reloaded.setReiCategoryRuleEnabled(ReiCategoryShapesConfig.ID_MESSAGING, true)
        assertTrue(reloaded.reiCategoryShapesEnabled.value)
        assertTrue(reloaded.reiCategoryShapesConfig.value.rules.first { it.id == ReiCategoryShapesConfig.ID_MESSAGING }.enabled)
        assertFalse(reloaded.reiCategoryShapesConfig.value.rules.first { it.id == ReiCategoryShapesConfig.ID_GAMES }.enabled)
        assertFalse(reloaded.reiCategoryShapesConfig.value.rules.first { it.id == ReiCategoryShapesConfig.ID_SYSTEM }.enabled)

        // Turning all off, then flipping master ON restores all categories so master isn't empty
        reloaded.setReiCategoryRuleEnabled(ReiCategoryShapesConfig.ID_MESSAGING, false)
        assertFalse(reloaded.reiCategoryShapesEnabled.value)
        reloaded.setReiCategoryShapesEnabled(true)
        assertTrue(reloaded.reiCategoryShapesEnabled.value)
        assertTrue(reloaded.reiCategoryShapesConfig.value.rules.all { it.enabled })

        // Deleting the only enabled custom category when built-ins are off also turns master OFF
        reloaded.setReiCategoryRuleEnabled(ReiCategoryShapesConfig.ID_GAMES, false)
        reloaded.setReiCategoryRuleEnabled(ReiCategoryShapesConfig.ID_SYSTEM, false)
        reloaded.setReiCategoryRuleEnabled(ReiCategoryShapesConfig.ID_MESSAGING, false)
        reloaded.saveReiCategoryRule(
            ReiCategoryRule(
                id = "custom_focus",
                name = "Focus",
                builtInCategory = null,
                shape = IconShape.ROUNDED_HEXAGON,
                enabled = true,
            )
        )
        reloaded.setReiCategoryRuleEnabled("custom_focus", true)
        assertTrue(reloaded.reiCategoryShapesEnabled.value)
        reloaded.deleteReiCategoryRule("custom_focus")
        assertFalse(reloaded.reiCategoryShapesEnabled.value)
    }

    @Test
    fun reiCategoryShapesUi_togglesIndividualCategoriesAndAutoTurnsOffMasterSwitch() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("repixel_ui_shape_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        val vm = LauncherViewModel(app)
        vm.setReiCategoryShapesEnabled(true)

        val sampleApps = listOf(
            AppInfo("Chess", "com.example.chess", "Main", AppShapeCategory.GAME),
            AppInfo("Settings", "com.android.settings", "Main", AppShapeCategory.SYSTEM),
            AppInfo("WhatsApp", "com.whatsapp", "Main", AppShapeCategory.MESSAGING),
        )

        composeRule.setContent {
            val masterEnabled by vm.reiCategoryShapesEnabled.collectAsState()
            val config by vm.reiCategoryShapesConfig.collectAsState()
            RepixelTheme {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    IconsAppearanceSettingsContent(
                        currentIconSizeOption = AppIconSizeOption.MEDIUM,
                        showHomeAppLabels = false,
                        enhancedIconsEnabled = true,
                        currentBevelStrength = IconBevelStrength.BALANCED,
                        bevelSoftGlowEnabled = false,
                        currentThemeMode = ThemeMode.SYSTEM,
                        dynamicColorEnabled = false,
                        onSelectIconSize = {},
                        onToggleShowHomeLabels = {},
                        onSelectBevelStrength = {},
                        onToggleBevelSoftGlow = {},
                        onSelectThemeMode = {},
                        onToggleDynamicColor = {},
                        isReiEnabled = true,
                        reiCategoryShapesEnabled = masterEnabled,
                        onToggleReiCategoryShapes = vm::setReiCategoryShapesEnabled,
                        onToggleReiCategoryRuleEnabled = vm::setReiCategoryRuleEnabled,
                        reiCategoryShapesConfig = config,
                        allApps = sampleApps,
                        onSaveReiCategoryRule = vm::saveReiCategoryRule,
                        onDeleteReiCategoryRule = vm::deleteReiCategoryRule,
                    )
                }
            }
        }

        // Expand categories list
        composeRule.onNodeWithTag("rei_category_shapes_row").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("rei_category_shapes_switch").assertIsOn()
        composeRule.onNodeWithTag("rei_category_switch_builtin_games").performScrollTo().assertIsOn().performClick()
        composeRule.onNodeWithTag("rei_category_switch_builtin_system").performScrollTo().assertIsOn().performClick()
        composeRule.waitForIdle()

        // Master still ON while Messaging is still ON
        composeRule.onNodeWithTag("rei_category_shapes_switch").performScrollTo().assertIsOn()

        // Turning off the last category (Messaging) automatically turns OFF the master switch
        composeRule.onNodeWithTag("rei_category_switch_builtin_messaging").performScrollTo().assertIsOn().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rei_category_switch_builtin_messaging").assertIsOff()
        composeRule.onNodeWithTag("rei_category_shapes_switch").performScrollTo().assertIsOff()

        // Turning ON only Games turns both Games and Master ON
        composeRule.onNodeWithTag("rei_category_switch_builtin_games").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rei_category_switch_builtin_games").assertIsOn()
        composeRule.onNodeWithTag("rei_category_shapes_switch").performScrollTo().assertIsOn()

        // Inside the category editor, toggling off the last enabled category and saving also turns Master OFF
        composeRule.onNodeWithTag("rei_category_card_builtin_games").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rei_category_editor_enabled_switch").assertIsOn().performClick()
        composeRule.onNodeWithTag("rei_category_editor_save").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rei_category_switch_builtin_games").performScrollTo().assertIsOff()
        composeRule.onNodeWithTag("rei_category_shapes_switch").performScrollTo().assertIsOff()
    }

    @Test
    fun iconBevelHslPalette_derivesHarmonicColorTheoryTonesWithoutFlatWhiteOrBlack() {
        val brandGreen = Color(0xFF1DB954)
        val monetBlue = Color(0xFF3A6EA5)

        // 1. Full-color icon: preserves icon hue, raises top luminance, lowers bottom luminance with richer saturation
        val fullColorPalette = computeIconBevelHslPalette(
            baseColor = brandGreen,
            monetAccentColor = monetBlue,
            isThemed = false,
            isDarkTheme = false,
        )
        val baseHsl = FloatArray(3).also { ColorUtils.colorToHSL(brandGreen.toArgb(), it) }
        val topHsl = FloatArray(3).also { ColorUtils.colorToHSL(fullColorPalette.topHighlight.toArgb(), it) }
        val bottomHsl = FloatArray(3).also { ColorUtils.colorToHSL(fullColorPalette.bottomShadow.toArgb(), it) }

        assertNotEquals(Color.White, fullColorPalette.topHighlight)
        assertNotEquals(Color.Black, fullColorPalette.bottomShadow)
        assertTrue("Top highlight luminance should exceed base", topHsl[2] > baseHsl[2])
        assertTrue("Bottom shadow luminance should sit below base", bottomHsl[2] < baseHsl[2])
        assertTrue("Highlight should retain green brand hue", kotlin.math.abs(topHsl[0] - baseHsl[0]) < 8f)
        assertTrue("Shadow should retain green brand hue", kotlin.math.abs(bottomHsl[0] - baseHsl[0]) < 8f)
        assertTrue("Highlight should stay chromatic", topHsl[1] >= 0.15f)
        assertTrue("Shadow should stay chromatic", bottomHsl[1] >= 0.20f)

        // 2. White / very-light icon: uses cool slate-blue preview bevel (not invisible flat white)
        val previewReferencePalette = computeIconBevelHslPalette(
            baseColor = null,
            isThemed = false,
            isDarkTheme = false,
        )
        val whiteIconPalette = computeIconBevelHslPalette(
            baseColor = Color.White,
            monetAccentColor = Color(0xFFD93025), // even with a warm Monet accent, white icons keep cool preview bevel
            isThemed = false,
            isDarkTheme = false,
        )
        val neutralTopHsl = FloatArray(3).also { ColorUtils.colorToHSL(whiteIconPalette.topHighlight.toArgb(), it) }
        val neutralBottomHsl = FloatArray(3).also { ColorUtils.colorToHSL(whiteIconPalette.bottomShadow.toArgb(), it) }
        assertEquals(previewReferencePalette.topHighlight, whiteIconPalette.topHighlight)
        assertEquals(previewReferencePalette.bottomShadow, whiteIconPalette.bottomShadow)
        assertNotEquals(Color.White, whiteIconPalette.topHighlight)
        assertNotEquals(Color.Black, whiteIconPalette.bottomShadow)
        assertTrue("Cool blue top highlight hue should be in blue range, got ${neutralTopHsl[0]}", neutralTopHsl[0] in 200f..235f)
        assertTrue("Cool blue top highlight should remain visibly saturated on white", neutralTopHsl[1] >= 0.20f)
        assertTrue("Cool blue top highlight luminance should stay below near-white", neutralTopHsl[2] <= 0.78f)
        assertTrue("Cool blue bottom shadow should carry chromatic slate tint", neutralBottomHsl[1] >= 0.20f)

        // 3. Themed / Monet mode: ignores icon brand hue and derives highlight/shadow strictly from Monet accent
        val themedPalette = computeIconBevelHslPalette(
            baseColor = brandGreen,
            monetAccentColor = monetBlue,
            isThemed = true,
            isDarkTheme = false,
        )
        val monetHsl = FloatArray(3).also { ColorUtils.colorToHSL(monetBlue.toArgb(), it) }
        val themedTopHsl = FloatArray(3).also { ColorUtils.colorToHSL(themedPalette.topHighlight.toArgb(), it) }
        val themedBottomHsl = FloatArray(3).also { ColorUtils.colorToHSL(themedPalette.bottomShadow.toArgb(), it) }
        assertTrue("Themed highlight must match Monet hue", kotlin.math.abs(themedTopHsl[0] - monetHsl[0]) < 8f)
        assertTrue("Themed shadow must match Monet hue", kotlin.math.abs(themedBottomHsl[0] - monetHsl[0]) < 8f)
        assertTrue(themedTopHsl[2] > themedBottomHsl[2])
    }

    @Test
    fun iconCaches_extractAndPersistDominantColorOnceForAdaptiveAndLegacyIcons() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        IconDiskCache.clearAll(context)
        UnclippedAppIconLoader.clearCache()

        // 1. Adaptive icon with white background preserves outer white edge so bevel uses cool-blue curve
        val whiteBg = ColorDrawable(AndroidColor.WHITE)
        val orangeFg = ColorDrawable(AndroidColor.rgb(245, 110, 20))
        val adaptiveWhiteBg = AdaptiveIconDrawable(whiteBg, orangeFg)
        val adaptiveLayers = UnclippedAppIconLoader.extractUnclippedLayers(
            drawable = adaptiveWhiteBg,
            sizePx = 96,
            isThemed = false,
        ) as UnclippedIconLayers.Adaptive
        val adaptiveHsl = FloatArray(3).also {
            ColorUtils.colorToHSL(adaptiveLayers.bevelDominantColor.toArgb(), it)
        }
        assertTrue(
            "Expected white-bg adaptive icon to retain outer white background edge, got L=${adaptiveHsl[2]} S=${adaptiveHsl[1]}",
            adaptiveHsl[1] < 0.08f && adaptiveHsl[2] > 0.90f,
        )
        val whiteBevelPalette = computeIconBevelHslPalette(
            baseColor = adaptiveLayers.bevelDominantColor,
            isThemed = false,
            isDarkTheme = false,
        )
        val whiteBevelTopHsl = FloatArray(3).also { ColorUtils.colorToHSL(whiteBevelPalette.topHighlight.toArgb(), it) }
        assertTrue("White-bg adaptive icon should yield cool bluish top bevel", whiteBevelTopHsl[0] in 200f..235f)

        // 2. InstalledAppsRepository.processDrawableIcon caches adaptive background edge color & legacy dominantColor
        val repo = InstalledAppsRepository(context)
        val coloredAdaptive = AdaptiveIconDrawable(
            ColorDrawable(AndroidColor.rgb(30, 120, 230)),
            ColorDrawable(AndroidColor.WHITE),
        )
        val processedAdaptive = repo.processDrawableIcon(coloredAdaptive)
        assertNotNull("Expected cached dominantColor on ProcessedAppIcon for ADAPTIVE", processedAdaptive.dominantColor)

        val solidPurpleBitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.rgb(138, 43, 226))
        }
        val processedSolid = repo.processDrawableIcon(BitmapDrawable(context.resources, solidPurpleBitmap))
        assertNotNull("Expected cached dominantColor on ProcessedAppIcon for LEGACY_SOLID", processedSolid.dominantColor)

        // 3. IconDiskCache persists and restores dominantColor for ProcessedAppIcon without re-decoding PackageManager
        val dummyApp = AppInfo(
            label = "Purple App",
            packageName = "com.example.purple",
            activityName = "com.example.purple.MainActivity",
        )
        IconDiskCache.writeProcessedIcon(
            context = context,
            app = dummyApp,
            bitmap = solidPurpleBitmap,
            iconType = processedSolid.iconType,
            averageColor = processedSolid.averageColor,
            dominantColor = processedSolid.dominantColor,
        )
        val restored = IconDiskCache.readProcessedIcon(context, dummyApp)
        assertNotNull(restored)
        assertEquals(processedSolid.dominantColor, restored?.dominantColor)
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun optimizedDrawerIconCache_decouplesEnhancedIconsAndBevelsWithCoolBlueWhiteBevel() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.example.ui.drawer.OptimizedDrawerIconCache.clear()
        UnclippedAppIconLoader.clearCache()

        val whiteBitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.WHITE)
        }
        val whiteProcessed = com.example.model.ProcessedAppIcon(
            bitmap = whiteBitmap.asImageBitmap(),
            iconType = com.example.model.IconType.LEGACY_SOLID,
            averageColor = Color.White,
            dominantColor = Color.White,
        )
        val testApp = AppInfo(
            label = "White App",
            packageName = "com.example.whiteapp",
            activityName = "com.example.whiteapp.MainActivity",
        )

        fun buildKey(enhanced: Boolean, bevel: Boolean) = com.example.ui.drawer.OptimizedDrawerIconKey(
            componentKey = testApp.componentKey,
            sizePx = 96,
            isThemed = false,
            isDarkTheme = false,
            shape = IconShape.SQUIRCLE,
            enhancedIcons = enhanced,
            bevelStrength = IconBevelStrength.MEDIUM,
            bevelSoftGlow = false,
            monetBgArgb = AndroidColor.LTGRAY,
            monetFgArgb = AndroidColor.DKGRAY,
            fallbackContainerArgb = AndroidColor.LTGRAY,
            iconBevelEnabled = bevel,
        )

        fun topEdgeOpaquePixel(bmp: Bitmap): Int {
            for (y in 0 until bmp.height / 2) {
                val p = bmp.getPixel(bmp.width / 2, y)
                if (AndroidColor.alpha(p) >= 240) {
                    return bmp.getPixel(bmp.width / 2, (y + 1).coerceAtMost(bmp.height / 2))
                }
            }
            return 0
        }

        // Enhanced ON + Bevel OFF -> top center edge stays pure white (no bevel baked)
        val enhancedNoBevel = com.example.ui.drawer.OptimizedDrawerIconCache.loadOrRasterize(
            context = context,
            app = testApp,
            key = buildKey(enhanced = true, bevel = false),
            loadIcon = { whiteProcessed },
            getCachedIcon = { whiteProcessed },
        )!!
        val topNoBevelPixel = topEdgeOpaquePixel(enhancedNoBevel.preMasked.asAndroidBitmap())
        assertEquals("Bevel OFF should keep top white pixel untouched", AndroidColor.WHITE, topNoBevelPixel)

        // Enhanced ON + Bevel ON -> top center edge gets cool-blue bevel (B > R, not flat white)
        val enhancedWithBevel = com.example.ui.drawer.OptimizedDrawerIconCache.loadOrRasterize(
            context = context,
            app = testApp,
            key = buildKey(enhanced = true, bevel = true),
            loadIcon = { whiteProcessed },
            getCachedIcon = { whiteProcessed },
        )!!
        val topWithBevelPixel = topEdgeOpaquePixel(enhancedWithBevel.preMasked.asAndroidBitmap())
        assertNotEquals("Bevel ON must tint white top edge", AndroidColor.WHITE, topWithBevelPixel)
        assertTrue(
            "White icon top bevel in drawer must be cool bluish (blue > red)",
            AndroidColor.blue(topWithBevelPixel) > AndroidColor.red(topWithBevelPixel),
        )

        // Enhanced OFF + Bevel ON -> bevel still renders in drawer independently
        val rawWithBevel = com.example.ui.drawer.OptimizedDrawerIconCache.loadOrRasterize(
            context = context,
            app = testApp,
            key = buildKey(enhanced = false, bevel = true),
            loadIcon = { whiteProcessed },
            getCachedIcon = { whiteProcessed },
        )!!
        val rawBevelTopPixel = topEdgeOpaquePixel(rawWithBevel.preMasked.asAndroidBitmap())
        assertNotEquals("Enhanced OFF + Bevel ON must still render bevel in drawer", AndroidColor.WHITE, rawBevelTopPixel)
        assertTrue(
            "Enhanced OFF + Bevel ON on white icon should also tint bluish",
            AndroidColor.blue(rawBevelTopPixel) > AndroidColor.red(rawBevelTopPixel),
        )

        // Enhanced OFF + Bevel OFF -> completely clean raw icon with no bevel
        val rawNoBevel = com.example.ui.drawer.OptimizedDrawerIconCache.loadOrRasterize(
            context = context,
            app = testApp,
            key = buildKey(enhanced = false, bevel = false),
            loadIcon = { whiteProcessed },
            getCachedIcon = { whiteProcessed },
        )!!
        assertEquals(
            "Enhanced OFF + Bevel OFF must leave raw top pixel completely unmodified",
            AndroidColor.WHITE,
            topEdgeOpaquePixel(rawNoBevel.preMasked.asAndroidBitmap()),
        )
    }

    @Test
    fun settingsReiCard_lockedAndDisabledWhenEnhancedIconsOff_whileBevelsStayIndependent() {
        var enhancedIconsState by mutableStateOf(false)
        var iconBevelState by mutableStateOf(true)
        var reiEnabledState by mutableStateOf(true)

        composeRule.setContent {
            RepixelTheme(darkTheme = false, dynamicColor = false) {
                SettingsScreen(
                    currentMode = LauncherMode.APP_DRAWER,
                    currentGridSize = HomeGridSize.GRID_4X6,
                    currentIconSizeOption = AppIconSizeOption.MEDIUM,
                    showHomeAppLabels = true,
                    showDockBackground = true,
                    currentSearchSpherePosition = SearchSpherePosition.LEFT,
                    hapticsEnabled = false,
                    pixelEdgeEnabled = false,
                    currentThemeMode = ThemeMode.SYSTEM,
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
                    onBack = {},
                    enhancedIconsEnabled = enhancedIconsState,
                    onToggleEnhancedIcons = { enhancedIconsState = it },
                    iconBevelEnabled = iconBevelState,
                    onToggleBevelEnabled = { iconBevelState = it },
                    isReiEnabled = reiEnabledState,
                    onToggleRei = { reiEnabledState = it },
                )
            }
        }

        composeRule.waitForIdle()
        // Enhanced Icons toggle now lives in Debug on main settings
        composeRule.onNodeWithTag("enhanced_icons_switch").performScrollTo().assertIsOff()

        // Navigate to Icons & Appearance: Biseles switch remains enabled & ON, while REI switch is disabled & visually OFF
        composeRule.onNodeWithTag("settings_category_icons").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("enhanced_icons_card").assertDoesNotExist()
        composeRule.onNodeWithTag("dynamic_icons_card").assertDoesNotExist()
        composeRule.onNodeWithTag("icon_bevel_switch").performScrollTo().assertIsEnabled().assertIsOn()
        composeRule.onNodeWithTag("rei_enabled_switch").performScrollTo().assertIsNotEnabled().assertIsOff()
        composeRule.onNodeWithTag("rei_shuffle_button").assertDoesNotExist()

        // Toggling Biseles OFF while Enhanced Icons is OFF works independently
        composeRule.onNodeWithTag("icon_bevel_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(iconBevelState)
        composeRule.onNodeWithTag("icon_bevel_switch").performScrollTo().assertIsOff()

        // Return to Debug, turn Enhanced Icons ON, then verify REI unlocks in Icons & Appearance
        composeRule.onNodeWithTag("settings_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("enhanced_icons_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(enhancedIconsState)

        composeRule.onNodeWithTag("settings_category_icons").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rei_enabled_switch").performScrollTo().assertIsEnabled().assertIsOn()
    }

    @Test
    fun iconDiskCache_migratesV1MetadataSilentlyWhileKeepingWarmMarker() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        IconDiskCache.clearAll(context)
        val app = AppInfo(
            label = "Legacy Cached",
            packageName = "com.example.v1app",
            activityName = "com.example.v1app.MainActivity",
        )
        val bmp = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.WHITE)
        }
        IconDiskCache.writeProcessedIcon(
            context = context,
            app = app,
            bitmap = bmp,
            iconType = com.example.model.IconType.ADAPTIVE,
            averageColor = Color.White,
            dominantColor = Color.White,
        )
        IconDiskCache.markWarmCacheComplete(context)
        assertTrue(IconDiskCache.hasWarmCache(context))
        assertNotNull(IconDiskCache.readProcessedIcon(context, app))

        // Downgrade metadata to v=1 on disk to simulate pre-fix user cache
        val cacheDir = java.io.File(context.cacheDir, "repixel_icon_cache_v1")
        cacheDir.listFiles()?.filter { it.name.endsWith(".meta") }?.forEach { metaFile ->
            val downgraded = metaFile.readText().replace("v=2", "v=1")
            metaFile.writeText(downgraded)
        }

        // Reading v1 entry expires it automatically so it refreshes in background, while warm marker remains intact
        org.junit.Assert.assertNull(IconDiskCache.readProcessedIcon(context, app))
        assertTrue(java.io.File(cacheDir, ".precache_complete").isFile)
    }

    @Test
    fun dockEdgeShapeRestriction_substitutesSquircleAndHexagonDeterministicallyOnlyWhenBackgroundEnabled() {
        assertTrue(isDockEdgeIndex(index = 0, slotCount = 4))
        assertFalse(isDockEdgeIndex(index = 1, slotCount = 4))
        assertFalse(isDockEdgeIndex(index = 2, slotCount = 4))
        assertTrue(isDockEdgeIndex(index = 3, slotCount = 4))

        val pkgA = "com.example.alpha"
        val pkgB = "com.example.beta"

        listOf(IconShape.SQUIRCLE, IconShape.ROUNDED_HEXAGON).forEach { restricted ->
            // Edge slots with dock background ON -> deterministic valid substitute
            val leftRendered1 = resolveDockSlotRenderedIconShape(
                resolvedShape = restricted,
                packageName = pkgA,
                slotIndex = 0,
                totalDockSlots = 4,
                isDockBackgroundEnabled = true,
            )
            val leftRendered2 = resolveDockSlotRenderedIconShape(
                resolvedShape = restricted,
                packageName = pkgA,
                slotIndex = 0,
                totalDockSlots = 4,
                isDockBackgroundEnabled = true,
            )
            val rightRendered = resolveDockSlotRenderedIconShape(
                resolvedShape = restricted,
                packageName = pkgB,
                slotIndex = 3,
                totalDockSlots = 4,
                isDockBackgroundEnabled = true,
            )
            assertEquals("Substitution must be deterministic across recompositions", leftRendered1, leftRendered2)
            assertFalse("Substituted left shape must not be Squircle or Hexagon", leftRendered1 in DISALLOWED_DOCK_EDGE_SHAPES)
            assertFalse("Substituted right shape must not be Squircle or Hexagon", rightRendered in DISALLOWED_DOCK_EDGE_SHAPES)

            // Middle slots with dock background ON -> keep original restricted shape
            assertEquals(
                restricted,
                resolveDockSlotRenderedIconShape(
                    resolvedShape = restricted,
                    packageName = pkgA,
                    slotIndex = 1,
                    totalDockSlots = 4,
                    isDockBackgroundEnabled = true,
                ),
            )
            assertEquals(
                restricted,
                resolveDockSlotRenderedIconShape(
                    resolvedShape = restricted,
                    packageName = pkgB,
                    slotIndex = 2,
                    totalDockSlots = 4,
                    isDockBackgroundEnabled = true,
                ),
            )

            // Edge slots with dock background OFF -> keep original restricted shape
            assertEquals(
                restricted,
                resolveDockSlotRenderedIconShape(
                    resolvedShape = restricted,
                    packageName = pkgA,
                    slotIndex = 0,
                    totalDockSlots = 4,
                    isDockBackgroundEnabled = false,
                ),
            )
            assertEquals(
                restricted,
                resolveDockSlotRenderedIconShape(
                    resolvedShape = restricted,
                    packageName = pkgB,
                    slotIndex = 3,
                    totalDockSlots = 4,
                    isDockBackgroundEnabled = false,
                ),
            )
        }

        // Allowed shapes remain unchanged even on dock edges with background ON
        listOf(
            IconShape.CIRCLE,
            IconShape.COOKIE_6_SIDED,
            IconShape.COOKIE_12_SIDED,
            IconShape.SLANTED_PILL,
        ).forEach { allowed ->
            assertEquals(
                allowed,
                resolveDockSlotRenderedIconShape(
                    resolvedShape = allowed,
                    packageName = pkgA,
                    slotIndex = 0,
                    totalDockSlots = 4,
                    isDockBackgroundEnabled = true,
                ),
            )
        }

        // When REI is disabled and dock background is active, edge apps with Squircle/Hexagon get CIRCLE
        listOf(pkgA, pkgB, "com.example.gamma", "com.example.delta").forEach { pkg ->
            listOf(IconShape.SQUIRCLE, IconShape.ROUNDED_HEXAGON).forEach { restricted ->
                assertEquals(
                    IconShape.CIRCLE,
                    resolveDockSlotRenderedIconShape(
                        resolvedShape = restricted,
                        packageName = pkg,
                        slotIndex = 0,
                        totalDockSlots = 4,
                        isDockBackgroundEnabled = true,
                        isReiEnabled = false,
                    ),
                )
                assertEquals(
                    IconShape.CIRCLE,
                    resolveDockSlotRenderedIconShape(
                        resolvedShape = restricted,
                        packageName = pkg,
                        slotIndex = 3,
                        totalDockSlots = 4,
                        isDockBackgroundEnabled = true,
                        isReiEnabled = false,
                    ),
                )
                // Dock background OFF keeps original shape even when REI is disabled
                assertEquals(
                    restricted,
                    resolveDockSlotRenderedIconShape(
                        resolvedShape = restricted,
                        packageName = pkg,
                        slotIndex = 0,
                        totalDockSlots = 4,
                        isDockBackgroundEnabled = false,
                        isReiEnabled = false,
                    ),
                )
            }
        }
    }

    @Test
    fun iconShapePickerBottomSheet_disablesSquircleAndHexagonOnlyOnDockEdgeWithBackground() {
        var restrictDockEdge by mutableStateOf(true)
        val selectedShapes = mutableListOf<IconShape>()
        val substitutedInitial = resolveDockEdgeConstrainedShape(
            shape = IconShape.SQUIRCLE,
            packageName = testApp.packageName,
        )

        composeRule.setContent {
            RepixelTheme(darkTheme = false, dynamicColor = false) {
                IconShapePickerBottomSheet(
                    app = testApp,
                    currentShape = if (restrictDockEdge) substitutedInitial else IconShape.SQUIRCLE,
                    globalIconShape = if (restrictDockEdge) substitutedInitial else IconShape.SQUIRCLE,
                    hasCustomOverride = false,
                    isDockEdgeWithBackgroundActive = restrictDockEdge,
                    loadIcon = { null },
                    getCachedIcon = { null },
                    onSelectShape = { selectedShapes += it },
                    onResetShape = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("icon_shape_option_squircle").assertIsNotEnabled()
        composeRule.onNodeWithTag("icon_shape_option_rounded_hexagon").assertIsNotEnabled()
        composeRule.onNodeWithTag("icon_shape_option_circle").assertIsEnabled()
        composeRule.onNodeWithTag("icon_shape_option_cookie_6_sided").assertIsEnabled()
        composeRule.onNodeWithTag("icon_shape_option_cookie_12_sided").assertIsEnabled()
        composeRule.onNodeWithTag("icon_shape_option_slanted_pill").assertIsEnabled()
        composeRule.onNodeWithTag("icon_shape_dock_edge_hint").performScrollTo().assertIsDisplayed()

        // Selecting an enabled shape triggers callback
        composeRule.onNodeWithTag("icon_shape_option_cookie_6_sided").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(IconShape.COOKIE_6_SIDED), selectedShapes)

        // Switching to Home/Drawer context (unrestricted) enables all 6 shapes and hides hint
        restrictDockEdge = false
        composeRule.waitForIdle()
        IconShape.entries.forEach { shape ->
            composeRule.onNodeWithTag("icon_shape_option_${shape.name.lowercase()}").assertIsEnabled()
        }
        composeRule.onNodeWithTag("icon_shape_dock_edge_hint").assertDoesNotExist()

        composeRule.onNodeWithTag("icon_shape_option_squircle").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(IconShape.COOKIE_6_SIDED, IconShape.SQUIRCLE), selectedShapes)
    }

    @Test
    fun iconBevelHslPalette_defaultsDarkBottomBevelTo20PercentAndHonorsCustomOpacity() {
        val brandGreen = Color(0xFF1DB954)
        val monetBlue = Color(0xFF3A6EA5)

        // Default DebugFlags normalization & 5% snapping across 10%..50%
        assertEquals(0.20f, DebugFlags().iconDarkBevelOpacity, 0.0001f)
        assertEquals(20, DebugFlags.iconDarkBevelOpacityPercent(DebugFlags().iconDarkBevelOpacity))
        assertEquals(0.10f, DebugFlags.normalizeIconDarkBevelOpacity(0.00f), 0.0001f)
        assertEquals(0.10f, DebugFlags.normalizeIconDarkBevelOpacity(0.12f), 0.0001f)
        assertEquals(0.15f, DebugFlags.normalizeIconDarkBevelOpacity(0.13f), 0.0001f)
        assertEquals(0.20f, DebugFlags.normalizeIconDarkBevelOpacity(0.22f), 0.0001f)
        assertEquals(0.25f, DebugFlags.normalizeIconDarkBevelOpacity(0.23f), 0.0001f)
        assertEquals(0.35f, DebugFlags.normalizeIconDarkBevelOpacity(0.36f), 0.0001f)
        assertEquals(0.50f, DebugFlags.normalizeIconDarkBevelOpacity(0.85f), 0.0001f)

        // Default bottomShadowAlpha is 0.20f in both light and dark themes (full-color & themed),
        // while topHighlightAlpha remains unchanged.
        val lightFull = computeIconBevelHslPalette(
            baseColor = brandGreen,
            monetAccentColor = monetBlue,
            isThemed = false,
            isDarkTheme = false,
        )
        val darkFull = computeIconBevelHslPalette(
            baseColor = brandGreen,
            monetAccentColor = monetBlue,
            isThemed = false,
            isDarkTheme = true,
        )
        val lightThemed = computeIconBevelHslPalette(
            baseColor = brandGreen,
            monetAccentColor = monetBlue,
            isThemed = true,
            isDarkTheme = false,
        )
        val darkThemed = computeIconBevelHslPalette(
            baseColor = brandGreen,
            monetAccentColor = monetBlue,
            isThemed = true,
            isDarkTheme = true,
        )

        assertEquals(0.20f, lightFull.bottomShadowAlpha, 0.0001f)
        assertEquals(0.20f, darkFull.bottomShadowAlpha, 0.0001f)
        assertEquals(0.20f, lightThemed.bottomShadowAlpha, 0.0001f)
        assertEquals(0.20f, darkThemed.bottomShadowAlpha, 0.0001f)
        assertEquals(0.50f, lightFull.topHighlightAlpha, 0.0001f)
        assertEquals(0.46f, darkFull.topHighlightAlpha, 0.0001f)
        assertEquals(0.46f, lightThemed.topHighlightAlpha, 0.0001f)
        assertEquals(0.46f, darkThemed.topHighlightAlpha, 0.0001f)

        // Custom opacity overrides ONLY bottomShadowAlpha
        val customFull = computeIconBevelHslPalette(
            baseColor = brandGreen,
            monetAccentColor = monetBlue,
            isThemed = false,
            isDarkTheme = true,
            darkBevelOpacity = 0.35f,
        )
        val customThemed = computeIconBevelHslPalette(
            baseColor = brandGreen,
            monetAccentColor = monetBlue,
            isThemed = true,
            isDarkTheme = false,
            darkBevelOpacity = 0.45f,
        )
        assertEquals(0.35f, customFull.bottomShadowAlpha, 0.0001f)
        assertEquals(0.46f, customFull.topHighlightAlpha, 0.0001f)
        assertEquals(0.45f, customThemed.bottomShadowAlpha, 0.0001f)
        assertEquals(0.46f, customThemed.topHighlightAlpha, 0.0001f)
    }

    @Test
    fun settingsDebug_iconDarkBevelOpacitySliderSteps5PercentAndPersists() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("repixel_ui_shape_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        val vm = LauncherViewModel(app)
        assertEquals(0.20f, vm.debugFlags.value.iconDarkBevelOpacity, 0.0001f)

        var debugFlagsState by mutableStateOf(vm.debugFlags.value)

        composeRule.setContent {
            RepixelTheme {
                SettingsScreen(
                    currentMode = LauncherMode.APP_DRAWER,
                    currentGridSize = HomeGridSize.GRID_4X6,
                    currentIconSizeOption = AppIconSizeOption.MEDIUM,
                    showHomeAppLabels = true,
                    showDockBackground = true,
                    currentSearchSpherePosition = SearchSpherePosition.RIGHT,
                    hapticsEnabled = false,
                    pixelEdgeEnabled = false,
                    currentThemeMode = ThemeMode.SYSTEM,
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
                    onBack = {},
                    debugFlags = debugFlagsState,
                    onChangeIconDarkBevelOpacity = { next ->
                        vm.setIconDarkBevelOpacity(next)
                        debugFlagsState = vm.debugFlags.value
                    },
                )
            }
        }

        composeRule.onNodeWithTag("debug_icon_dark_bevel_opacity_value")
            .performScrollTo()
            .assertTextEquals("Dark icon bevel opacity: 20%")
        composeRule.onNodeWithTag("debug_icon_dark_bevel_opacity_slider")
            .performScrollTo()
            .assertIsEnabled()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.36f) }
        composeRule.waitForIdle()

        assertEquals(0.35f, debugFlagsState.iconDarkBevelOpacity, 0.001f)
        assertEquals(0.35f, vm.debugFlags.value.iconDarkBevelOpacity, 0.001f)
        composeRule.onNodeWithTag("debug_icon_dark_bevel_opacity_value")
            .assertTextEquals("Dark icon bevel opacity: 35%")

        val reloaded = LauncherViewModel(app)
        assertEquals(0.35f, reloaded.debugFlags.value.iconDarkBevelOpacity, 0.001f)
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun whiteBorderBevelAnalysis_detectsWhitePerimeterExtractsGlyphAndIsolatesNonWhiteIcons() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        IconDiskCache.clearAll(context)
        UnclippedAppIconLoader.clearCache()

        // 1. Legacy solid bitmap: white outer perimeter + vibrant orange center logo
        val whiteWithOrangeBmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.WHITE)
            val c = Canvas(this)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.rgb(245, 110, 20) }
            c.drawCircle(48f, 48f, 22f, p)
        }
        val orangeAnalysis = UnclippedAppIconLoader.analyzeBitmapWhiteBorder(whiteWithOrangeBmp)
        assertTrue("Pure white perimeter must be detected", orangeAnalysis.isWhiteBorder)
        assertNotNull("Vibrant orange center logo must yield a glyph color", orangeAnalysis.glyphColor)
        val orangeHsl = FloatArray(3).also { ColorUtils.colorToHSL(orangeAnalysis.glyphColor!!.toArgb(), it) }
        assertTrue("Extracted glyph hue should be orange (~15..40°), got ${orangeHsl[0]}", orangeHsl[0] in 12f..42f)

        // 2. Near-white perimeter (#F2F2F2, lum > 0.80, sat < 0.15) + black monochrome center logo -> neutral fallback (null glyph)
        val nearWhiteWithBlackBmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.rgb(242, 242, 242))
            val c = Canvas(this)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.rgb(24, 24, 24) }
            c.drawCircle(48f, 48f, 22f, p)
        }
        val monochromeAnalysis = UnclippedAppIconLoader.analyzeBitmapWhiteBorder(nearWhiteWithBlackBmp)
        assertTrue("Near-white perimeter (#F2F2F2) must be detected", monochromeAnalysis.isWhiteBorder)
        org.junit.Assert.assertNull("Black/gray center logo must return null for neutral gray fallback", monochromeAnalysis.glyphColor)

        // 3. Non-white colored perimeter (saturated green) -> isWhiteBorder == false
        val greenBorderBmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.rgb(29, 185, 84))
            val c = Canvas(this)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.WHITE }
            c.drawCircle(48f, 48f, 22f, p)
        }
        val greenAnalysis = UnclippedAppIconLoader.analyzeBitmapWhiteBorder(greenBorderBmp)
        assertFalse("Colored perimeter must NOT trigger white-border mode", greenAnalysis.isWhiteBorder)
        org.junit.Assert.assertNull(greenAnalysis.glyphColor)

        // 4. Adaptive icon: white bg + centered red fg -> isWhiteBorder == true, red glyph extracted
        val whiteBgBmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.WHITE)
        }
        val centeredRedFgBmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.TRANSPARENT)
            val c = Canvas(this)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.rgb(230, 45, 45) }
            c.drawCircle(48f, 48f, 24f, p)
        }
        val adaptiveWhiteAnalysis = UnclippedAppIconLoader.analyzeAdaptiveWhiteBorder(
            bgBitmap = whiteBgBmp,
            fgBitmap = centeredRedFgBmp,
            fallbackBg = Color.White,
        )
        assertTrue(adaptiveWhiteAnalysis.isWhiteBorder)
        assertNotNull(adaptiveWhiteAnalysis.glyphColor)
        val redHsl = FloatArray(3).also { ColorUtils.colorToHSL(adaptiveWhiteAnalysis.glyphColor!!.toArgb(), it) }
        assertTrue("Extracted adaptive glyph should be red, got hue=${redHsl[0]}", redHsl[0] <= 15f || redHsl[0] >= 345f)

        // 5. Adaptive icon: white bg covered edge-to-edge by full-bleed blue fg -> perimeter is BLUE, NOT white
        val fullBleedBlueFgBmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.rgb(30, 120, 230))
        }
        val fullBleedAnalysis = UnclippedAppIconLoader.analyzeAdaptiveWhiteBorder(
            bgBitmap = whiteBgBmp,
            fgBitmap = fullBleedBlueFgBmp,
            fallbackBg = Color.White,
        )
        assertFalse("Full-bleed colored foreground must NOT be treated as white border", fullBleedAnalysis.isWhiteBorder)

        // 6. Palette math & Debug slider behavior:
        //    - White border + colored glyph: top uses glyph hue, bottom uses complementary dark near-gray, BOTH alphas == debug slider
        val whiteColoredPalette = computeIconBevelHslPalette(
            baseColor = Color.White,
            isThemed = false,
            isDarkTheme = false,
            darkBevelOpacity = 0.35f,
            isWhiteBorder = true,
            whiteBorderGlyphColor = orangeAnalysis.glyphColor,
        )
        val whiteTopHsl = FloatArray(3).also { ColorUtils.colorToHSL(whiteColoredPalette.topHighlight.toArgb(), it) }
        val whiteBottomHsl = FloatArray(3).also { ColorUtils.colorToHSL(whiteColoredPalette.bottomShadow.toArgb(), it) }
        val expectedCompHue = (orangeHsl[0] + 180f) % 360f
        val compHueDiff = kotlin.math.min(
            kotlin.math.abs(whiteBottomHsl[0] - expectedCompHue),
            360f - kotlin.math.abs(whiteBottomHsl[0] - expectedCompHue),
        )
        assertTrue("Top bevel must match orange glyph hue", kotlin.math.abs(whiteTopHsl[0] - orangeHsl[0]) < 8f)
        assertTrue("Bottom bevel must use complementary hue (~$expectedCompHue°), got ${whiteBottomHsl[0]}°", compHueDiff < 12f)
        assertTrue("Bottom bevel should stay desaturated near dark gray (S <= 0.24), got ${whiteBottomHsl[1]}", whiteBottomHsl[1] in 0.06f..0.24f)
        assertTrue("Bottom bevel must be dark and clearly darker than top bevel", whiteBottomHsl[2] <= 0.26f && whiteBottomHsl[2] < whiteTopHsl[2] - 0.15f)
        assertEquals(0.35f, whiteColoredPalette.topHighlightAlpha, 0.0001f)
        assertEquals(0.35f, whiteColoredPalette.bottomShadowAlpha, 0.0001f)

        //    - White border + monochrome glyph (null): neutral gray fallback (sat == 0), BOTH alphas == debug slider
        val whiteNeutralPalette = computeIconBevelHslPalette(
            baseColor = Color.White,
            isThemed = false,
            isDarkTheme = true,
            darkBevelOpacity = 0.40f,
            isWhiteBorder = true,
            whiteBorderGlyphColor = null,
        )
        val neutralTopHsl = FloatArray(3).also { ColorUtils.colorToHSL(whiteNeutralPalette.topHighlight.toArgb(), it) }
        val neutralBottomHsl = FloatArray(3).also { ColorUtils.colorToHSL(whiteNeutralPalette.bottomShadow.toArgb(), it) }
        assertEquals(0f, neutralTopHsl[1], 0.001f)
        assertEquals(0f, neutralBottomHsl[1], 0.001f)
        assertTrue(neutralBottomHsl[2] < neutralTopHsl[2])
        assertEquals(0.40f, whiteNeutralPalette.topHighlightAlpha, 0.0001f)
        assertEquals(0.40f, whiteNeutralPalette.bottomShadowAlpha, 0.0001f)

        //    - Non-white icon & Themed icon: topHighlightAlpha MUST stay fixed regardless of debug slider
        val nonWhitePalette = computeIconBevelHslPalette(
            baseColor = Color(0xFF1DB954),
            isThemed = false,
            isDarkTheme = false,
            darkBevelOpacity = 0.45f,
            isWhiteBorder = false,
        )
        assertEquals(0.50f, nonWhitePalette.topHighlightAlpha, 0.0001f)
        assertEquals(0.45f, nonWhitePalette.bottomShadowAlpha, 0.0001f)

        val themedPalette = computeIconBevelHslPalette(
            baseColor = Color.White,
            monetAccentColor = Color(0xFF3A6EA5),
            isThemed = true,
            isDarkTheme = false,
            darkBevelOpacity = 0.45f,
            isWhiteBorder = true,
            whiteBorderGlyphColor = orangeAnalysis.glyphColor,
        )
        assertEquals(0.46f, themedPalette.topHighlightAlpha, 0.0001f)
        assertEquals(0.45f, themedPalette.bottomShadowAlpha, 0.0001f)

        // 7. Disk cache persistence for white-border metadata (both processed & unclipped records)
        val dummyApp = AppInfo(
            label = "White Orange App",
            packageName = "com.example.whiteorange",
            activityName = "com.example.whiteorange.MainActivity",
        )
        IconDiskCache.writeProcessedIcon(
            context = context,
            app = dummyApp,
            bitmap = whiteWithOrangeBmp,
            iconType = com.example.model.IconType.LEGACY_SOLID,
            averageColor = Color.White,
            dominantColor = Color.White,
            isWhiteBorder = true,
            whiteBorderGlyphColor = orangeAnalysis.glyphColor,
        )
        val restoredProcessed = IconDiskCache.readProcessedIcon(context, dummyApp)
        assertNotNull(restoredProcessed)
        assertTrue(restoredProcessed!!.isWhiteBorder)
        assertEquals(orangeAnalysis.glyphColor, restoredProcessed.whiteBorderGlyphColor)

        IconDiskCache.writeUnclippedLayers(
            context = context,
            app = dummyApp,
            isThemed = false,
            record = IconDiskCache.UnclippedLayersRecord(
                kind = IconDiskCache.UnclippedKind.ADAPTIVE,
                primaryBitmap = whiteBgBmp,
                secondaryBitmap = centeredRedFgBmp,
                colorArgb = Color.White.toArgb(),
                bevelColorArgb = Color.White.toArgb(),
                isWhiteBorder = true,
                whiteGlyphColorArgb = adaptiveWhiteAnalysis.glyphColor?.toArgb(),
            ),
        )
        val restoredUnclipped = IconDiskCache.readUnclippedLayers(context, dummyApp, isThemed = false)
        assertNotNull(restoredUnclipped)
        assertTrue(restoredUnclipped!!.isWhiteBorder)
        assertEquals(adaptiveWhiteAnalysis.glyphColor?.toArgb(), restoredUnclipped.whiteGlyphColorArgb)
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun optimizedDrawerIconCache_bakesGlyphColorOrNeutralGrayBevelForWhiteBorderIcons() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.example.ui.drawer.OptimizedDrawerIconCache.clear()
        UnclippedAppIconLoader.clearCache()

        fun topEdgeOpaquePixel(bmp: Bitmap): Int {
            for (y in 0 until bmp.height / 2) {
                val p = bmp.getPixel(bmp.width / 2, y)
                if (AndroidColor.alpha(p) >= 240) {
                    return bmp.getPixel(bmp.width / 2, (y + 1).coerceAtMost(bmp.height / 2))
                }
            }
            return 0
        }

        val whiteBmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.WHITE)
        }

        // 1. White-border icon with orange center glyph -> warm orange-tinted top edge (R > B)
        val orangeApp = AppInfo("White Orange", "com.example.drawerorange", "com.example.drawerorange.Main")
        val orangeProcessed = com.example.model.ProcessedAppIcon(
            bitmap = whiteBmp.asImageBitmap(),
            iconType = com.example.model.IconType.LEGACY_SOLID,
            averageColor = Color.White,
            dominantColor = Color.White,
            isWhiteBorder = true,
            whiteBorderGlyphColor = Color(0xFFF56E14),
        )
        val orangeEntry = com.example.ui.drawer.OptimizedDrawerIconCache.loadOrRasterize(
            context = context,
            app = orangeApp,
            key = com.example.ui.drawer.OptimizedDrawerIconKey(
                componentKey = orangeApp.componentKey,
                sizePx = 96,
                isThemed = false,
                isDarkTheme = false,
                shape = IconShape.SQUIRCLE,
                enhancedIcons = true,
                bevelStrength = IconBevelStrength.MEDIUM,
                bevelSoftGlow = false,
                monetBgArgb = AndroidColor.LTGRAY,
                monetFgArgb = AndroidColor.DKGRAY,
                fallbackContainerArgb = AndroidColor.LTGRAY,
                iconBevelEnabled = true,
                darkBevelOpacityPercent = 40,
            ),
            loadIcon = { orangeProcessed },
            getCachedIcon = { orangeProcessed },
        )!!
        val orangeTopPixel = topEdgeOpaquePixel(orangeEntry.preMasked.asAndroidBitmap())
        assertTrue(
            "White-border icon with orange logo must tint top bevel warm (R > B)",
            AndroidColor.red(orangeTopPixel) > AndroidColor.blue(orangeTopPixel),
        )

        // 2. White-border icon with monochrome black logo (glyph == null) -> neutral gray top edge (R == G == B < 255)
        val monoApp = AppInfo("White Mono", "com.example.drawermono", "com.example.drawermono.Main")
        val monoProcessed = com.example.model.ProcessedAppIcon(
            bitmap = whiteBmp.asImageBitmap(),
            iconType = com.example.model.IconType.LEGACY_SOLID,
            averageColor = Color.White,
            dominantColor = Color.White,
            isWhiteBorder = true,
            whiteBorderGlyphColor = null,
        )
        val monoEntry = com.example.ui.drawer.OptimizedDrawerIconCache.loadOrRasterize(
            context = context,
            app = monoApp,
            key = com.example.ui.drawer.OptimizedDrawerIconKey(
                componentKey = monoApp.componentKey,
                sizePx = 96,
                isThemed = false,
                isDarkTheme = false,
                shape = IconShape.SQUIRCLE,
                enhancedIcons = true,
                bevelStrength = IconBevelStrength.MEDIUM,
                bevelSoftGlow = false,
                monetBgArgb = AndroidColor.LTGRAY,
                monetFgArgb = AndroidColor.DKGRAY,
                fallbackContainerArgb = AndroidColor.LTGRAY,
                iconBevelEnabled = true,
                darkBevelOpacityPercent = 40,
            ),
            loadIcon = { monoProcessed },
            getCachedIcon = { monoProcessed },
        )!!
        val monoTopPixel = topEdgeOpaquePixel(monoEntry.preMasked.asAndroidBitmap())
        assertTrue("Neutral gray bevel must visibly darken pure white edge", AndroidColor.red(monoTopPixel) < 250)
        assertTrue(
            "Neutral gray bevel must stay achromatic (|R-G| <= 2 and |G-B| <= 2)",
            kotlin.math.abs(AndroidColor.red(monoTopPixel) - AndroidColor.green(monoTopPixel)) <= 2 &&
                kotlin.math.abs(AndroidColor.green(monoTopPixel) - AndroidColor.blue(monoTopPixel)) <= 2,
        )
    }
}


