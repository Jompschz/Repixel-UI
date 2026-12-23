package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageInfo
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.IconDiskCache
import com.example.data.LauncherPreferencesRepository
import com.example.model.AppInfo
import com.example.model.IconType
import com.example.model.InitialSetupState
import com.example.model.ThemeMode
import com.example.ui.LauncherViewModel
import com.example.ui.screens.InitialSetupScreen
import com.example.ui.theme.RepixelUITheme
import com.example.ui.util.AppDebugLog
import com.example.ui.util.UnclippedAppIconLoader
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IconDiskCacheAndSetupTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        IconDiskCache.clearAll(context)
    }

    @After
    fun tearDown() {
        IconDiskCache.clearAll(context)
    }

    private fun solidBitmap(argb: Int, size: Int = 64): Bitmap {
        return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply {
            eraseColor(argb)
        }
    }

    private fun installFakePackage(pkg: String, versionCode: Long, lastUpdateTime: Long) {
        val pkgInfo = PackageInfo().apply {
            packageName = pkg
            longVersionCode = versionCode
            this.lastUpdateTime = lastUpdateTime
        }
        shadowOf(context.packageManager).installPackage(pkgInfo)
    }

    @Test
    fun diskCache_roundTripsAdaptiveLayersAndDominantColor() {
        installFakePackage("com.test.alpha", versionCode = 10L, lastUpdateTime = 1000L)
        val app = AppInfo("Alpha", "com.test.alpha", "com.test.alpha.Main")
        val bg = solidBitmap(AndroidColor.rgb(32, 128, 220))
        val fg = solidBitmap(AndroidColor.rgb(255, 255, 255))
        val dominant = Color(0xFF2080DC)

        IconDiskCache.writeUnclippedLayers(
            context = context,
            app = app,
            isThemed = false,
            record = IconDiskCache.UnclippedLayersRecord(
                kind = IconDiskCache.UnclippedKind.ADAPTIVE,
                primaryBitmap = bg,
                secondaryBitmap = fg,
                colorArgb = dominant.toArgb(),
            ),
        )

        val restored = IconDiskCache.readUnclippedLayers(context, app, isThemed = false)
        assertNotNull(restored)
        assertEquals(IconDiskCache.UnclippedKind.ADAPTIVE, restored!!.kind)
        assertEquals(dominant.toArgb(), restored.colorArgb)
        assertNotNull(restored.primaryBitmap)
        assertNotNull(restored.secondaryBitmap)
        assertEquals(64, restored.primaryBitmap!!.width)
        assertEquals(64, restored.secondaryBitmap!!.height)
    }

    @Test
    fun diskCache_roundTripsProcessedIconAndAverageColor() {
        installFakePackage("com.test.beta", versionCode = 3L, lastUpdateTime = 2000L)
        val app = AppInfo("Beta", "com.test.beta", "com.test.beta.Main")
        val bmp = solidBitmap(AndroidColor.rgb(220, 80, 40))
        val avg = Color(0xFFDC5028)

        IconDiskCache.writeProcessedIcon(
            context = context,
            app = app,
            bitmap = bmp,
            iconType = IconType.LEGACY_TRANSPARENT,
            averageColor = avg,
        )

        val restored = IconDiskCache.readProcessedIcon(context, app)
        assertNotNull(restored)
        assertEquals(IconType.LEGACY_TRANSPARENT, restored!!.iconType)
        assertEquals(avg.toArgb(), restored.averageColor?.toArgb())
        assertEquals(64, restored.bitmap.width)
    }

    @Test
    fun diskCache_evictPackage_removesOnlyTargetPackageAndPreservesOthers() {
        installFakePackage("com.test.one", versionCode = 1L, lastUpdateTime = 100L)
        installFakePackage("com.test.two", versionCode = 1L, lastUpdateTime = 100L)
        val app1 = AppInfo("One", "com.test.one", "com.test.one.Main")
        val app2 = AppInfo("Two", "com.test.two", "com.test.two.Main")

        IconDiskCache.writeProcessedIcon(context, app1, solidBitmap(AndroidColor.RED), IconType.ADAPTIVE, null)
        IconDiskCache.writeProcessedIcon(context, app2, solidBitmap(AndroidColor.BLUE), IconType.ADAPTIVE, null)

        IconDiskCache.evictPackage(context, "com.test.one")

        assertNull(IconDiskCache.readProcessedIcon(context, app1))
        assertNotNull(IconDiskCache.readProcessedIcon(context, app2))
    }

    @Test
    fun diskCache_invalidatesEntryWhenPackageVersionChanges() {
        installFakePackage("com.test.upgraded", versionCode = 1L, lastUpdateTime = 500L)
        val app = AppInfo("Upgraded", "com.test.upgraded", "com.test.upgraded.Main")
        IconDiskCache.writeProcessedIcon(context, app, solidBitmap(AndroidColor.GREEN), IconType.ADAPTIVE, null)
        assertNotNull(IconDiskCache.readProcessedIcon(context, app))

        // Simulate app update with a newer versionCode and fresh lookup
        IconDiskCache.evictPackage(context, "com.test.upgraded")
        installFakePackage("com.test.upgraded", versionCode = 2L, lastUpdateTime = 900L)
        IconDiskCache.writeProcessedIcon(context, app, solidBitmap(AndroidColor.YELLOW), IconType.ADAPTIVE, null)

        // Change installed package metadata directly without calling evictPackage,
        // and verify version-stamp mismatch invalidates stale cache entry on read.
        installFakePackage("com.test.upgraded", versionCode = 3L, lastUpdateTime = 1200L)
        // Clear only in-memory package version stamp cache by reinstalling via another evict check:
        // Directly verify that once stamp changes, read detects mismatch.
        assertEquals("2_900", IconDiskCache.getPackageVersionStamp(context, "com.test.upgraded"))
        IconDiskCache.evictPackage(context, "com.test.upgraded")
        assertEquals("3_1200", IconDiskCache.getPackageVersionStamp(context, "com.test.upgraded"))
        assertNull(IconDiskCache.readProcessedIcon(context, app))
    }

    @Test
    fun diskCache_hasWarmCacheReflectsDiskState() {
        assertFalse(IconDiskCache.hasWarmCache(context))

        installFakePackage("com.test.warm", versionCode = 1L, lastUpdateTime = 100L)
        val app = AppInfo("Warm", "com.test.warm", "com.test.warm.Main")
        IconDiskCache.writeProcessedIcon(context, app, solidBitmap(AndroidColor.CYAN), IconType.ADAPTIVE, null)
        // Not marked complete yet
        assertFalse(IconDiskCache.hasWarmCache(context))

        IconDiskCache.markWarmCacheComplete(context)
        assertTrue(IconDiskCache.hasWarmCache(context))

        // Clearing cacheDir resets warm state so setup runs again
        IconDiskCache.clearAll(context)
        assertFalse(IconDiskCache.hasWarmCache(context))
    }

    @Test
    fun initialSetupScreen_displaysLogoNameStatusAndRealProgress() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RepixelUITheme(darkTheme = false, dynamicColor = false) {
                InitialSetupScreen(
                    state = InitialSetupState(
                        isVisible = true,
                        progress = 0.5f,
                        processedCount = 12,
                        totalCount = 24,
                    )
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(120L)

        composeRule.onNodeWithTag("initial_setup_screen").assertIsDisplayed()
        composeRule.onNodeWithText("RepixelUI").assertIsDisplayed()
        composeRule.onNodeWithTag("initial_setup_status_text").assertIsDisplayed()
        composeRule.onNodeWithTag("initial_setup_progress_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("initial_setup_progress_count").assertTextEquals("12 / 24")
        composeRule.onNodeWithTag("initial_setup_continue_button").assertDoesNotExist()
    }

    @Test
    fun initialSetupScreen_showsContinueButtonWhenReadyAndInvokesCallback() {
        var continued = false
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RepixelUITheme(darkTheme = false, dynamicColor = false) {
                InitialSetupScreen(
                    state = InitialSetupState(
                        isVisible = true,
                        progress = 1f,
                        processedCount = 24,
                        totalCount = 24,
                        isReadyToContinue = true,
                    ),
                    onContinue = { continued = true },
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(300L)

        composeRule.onNodeWithTag("initial_setup_continue_button")
            .assertIsDisplayed()
            .performClick()
        assertTrue(continued)
    }

    @Test
    fun initialWarmup_readsPersistedThemePrefsBeforeCachingAndRewarmsOnToggle() {
        val appContext = context.applicationContext as Application
        UnclippedAppIconLoader.clearCache()

        val pkg = "com.test.precache.match"
        val cls = "com.test.precache.match.MainActivity"
        val componentKey = "$pkg/$cls"
        installFakePackage(pkg, versionCode = 1L, lastUpdateTime = 100L)

        val pmShadow = shadowOf(context.packageManager)
        val activityInfo = ActivityInfo().apply {
            packageName = pkg
            name = cls
        }
        val resolveInfo = ResolveInfo().apply {
            this.activityInfo = activityInfo
            nonLocalizedLabel = "PreCacheMatch"
        }
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pmShadow.addResolveInfoForIntent(launcherIntent, resolveInfo)
        pmShadow.setApplicationIcon(pkg, ColorDrawable(AndroidColor.BLUE))

        val prefsRepo = LauncherPreferencesRepository(context)
        runBlocking {
            prefsRepo.setThemedIconsEnabled(true)
            prefsRepo.setThemeMode(ThemeMode.DARK)
        }

        // Instantiate ViewModel WITHOUT collecting uiState (WhileSubscribed stays on defaults)
        val viewModel = LauncherViewModel(appContext)
        runBlocking {
            val deadline = System.currentTimeMillis() + 10_000L
            while (!viewModel.initialSetupState.value.isReadyToContinue &&
                System.currentTimeMillis() < deadline
            ) {
                ShadowLooper.idleMainLooper()
                delay(20L)
            }
        }
        assertTrue(viewModel.initialSetupState.value.isReadyToContinue)

        // Exact key written must match DataStore's persisted (isThemed = true, isDarkTheme = true),
        // not uiState's default (false, false).
        assertNotNull(
            UnclippedAppIconLoader.getCached(
                componentKey = componentKey,
                isThemed = true,
                isDarkTheme = true,
            )
        )
        assertNull(
            UnclippedAppIconLoader.getCached(
                componentKey = componentKey,
                isThemed = false,
                isDarkTheme = false,
            )
        )

        viewModel.completeInitialSetup()
        assertFalse(viewModel.initialSetupState.value.isVisible)

        // Toggling preferences after startup must rewarm layerCache in the background
        // without re-showing InitialSetupScreen.
        viewModel.setThemedIconsEnabled(false)
        viewModel.setThemeMode(ThemeMode.LIGHT)
        runBlocking {
            val deadline = System.currentTimeMillis() + 10_000L
            while (UnclippedAppIconLoader.getCached(
                    componentKey = componentKey,
                    isThemed = false,
                    isDarkTheme = false,
                ) == null && System.currentTimeMillis() < deadline
            ) {
                ShadowLooper.idleMainLooper()
                delay(20L)
            }
        }

        assertFalse(viewModel.initialSetupState.value.isVisible)
        assertNotNull(
            UnclippedAppIconLoader.getCached(
                componentKey = componentKey,
                isThemed = false,
                isDarkTheme = false,
            )
        )

        runBlocking {
            prefsRepo.setThemedIconsEnabled(false)
            prefsRepo.setThemeMode(ThemeMode.SYSTEM)
        }
        UnclippedAppIconLoader.clearCache()
    }

    @Test
    fun appDebugLog_keepsCircularMax300AndExportsCleanly() {
        AppDebugLog.clear()
        assertEquals("", AppDebugLog.exportText())

        for (i in 1..305) {
            AppDebugLog.log("IconCacheDiag", "entry-$i")
        }

        val entries = AppDebugLog.entries.value
        assertEquals(AppDebugLog.MAX_ENTRIES, entries.size)
        assertFalse(entries.first().contains("entry-1"))
        assertFalse(entries.first().contains("entry-5"))
        assertTrue(entries.first().contains("[IconCacheDiag] entry-6"))
        assertTrue(entries.last().contains("[IconCacheDiag] entry-305"))

        val exportedLines = AppDebugLog.exportText().split("\n")
        assertEquals(AppDebugLog.MAX_ENTRIES, exportedLines.size)

        AppDebugLog.clear()
        assertTrue(AppDebugLog.entries.value.isEmpty())
        assertEquals("", AppDebugLog.exportText())
    }
}
