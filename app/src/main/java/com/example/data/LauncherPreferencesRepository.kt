package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppIconSizeOption
import com.example.model.AppInfo
import com.example.model.AuraSettings
import com.example.model.HomeGridSize
import com.example.model.HomeItemPlacement
import com.example.model.IconBevelStrength
import com.example.model.InvocationHaloStyle
import com.example.model.LauncherMode
import com.example.model.SearchSpherePosition
import com.example.model.ThemeMode
import com.example.model.WidgetPlacement
import com.example.search.IndexedAppShortcut
import com.example.search.LocalSearchResult
import com.example.search.RecentShortcutEntry
import com.example.search.SearchHistoryDestinationType
import com.example.search.SearchHistoryEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.repixelDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "repixel_launcher_prefs"
)

class LauncherPreferencesRepository(private val context: Context) {

    private object Keys {
        val LAUNCHER_MODE = stringPreferencesKey("launcher_mode")
        val HOME_GRID_SIZE = stringPreferencesKey("home_grid_size")
        val APP_ICON_SIZE = stringPreferencesKey("app_icon_size")
        val SHOW_HOME_LABELS = booleanPreferencesKey("show_home_labels")
        val SHOW_DRAWER_LABELS = booleanPreferencesKey("show_drawer_labels")
        val ENHANCED_ICONS_ENABLED = booleanPreferencesKey("enhanced_icons_enabled")
        val THEMED_ICONS_ENABLED = booleanPreferencesKey("themed_icons_enabled")
        val ICON_BEVEL_ENABLED = booleanPreferencesKey("icon_bevel_enabled")
        val ICON_BEVEL_STRENGTH = stringPreferencesKey("icon_bevel_strength")
        val ICON_BEVEL_SOFT_GLOW = booleanPreferencesKey("icon_bevel_soft_glow")
        val SHOW_DOCK_BACKGROUND = booleanPreferencesKey("show_dock_background")
        val SEARCH_SPHERE_POSITION = stringPreferencesKey("search_sphere_position")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val PIXEL_EDGE_ENABLED = booleanPreferencesKey("pixel_edge_enabled")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR_ENABLED = booleanPreferencesKey("dynamic_color_enabled")
        val DOCK_COMPONENTS = stringPreferencesKey("dock_components")
        val DOCK_ITEMS_JSON = stringPreferencesKey("dock_items_json")
        val DOCK_CUSTOMIZED = booleanPreferencesKey("dock_customized")
        val HOME_ITEMS_JSON = stringPreferencesKey("home_items_json")
        val HAS_SEEDED_DEFAULT_HOME = booleanPreferencesKey("has_seeded_default_home")
        val HOME_ONLY_ITEMS_JSON = stringPreferencesKey("home_only_items_json")
        val DEFAULT_HOME_PAGE = intPreferencesKey("default_home_page")
        val INVOCATION_HALO_ENABLED = booleanPreferencesKey("invocation_halo_enabled")
        val INVOCATION_HALO_STYLE = stringPreferencesKey("invocation_halo_style")
        val REAL_BLUR_ENABLED = booleanPreferencesKey("real_blur_enabled")
        val IS_BLUR_WALLPAPER_OUTDATED = booleanPreferencesKey("is_blur_wallpaper_outdated")
        val SHOW_HOME_BLUR_PROMPT = booleanPreferencesKey("show_home_blur_prompt")
        val BLUR_WALLPAPER_COLOR_SIGNATURE = stringPreferencesKey("blur_wallpaper_color_signature")
        val AURA_ENABLED = booleanPreferencesKey("aura_enabled")
        val AURA_SMART_TIME_SUGGESTIONS = booleanPreferencesKey("aura_smart_time_suggestions")
        val AURA_ENHANCED_ACCURACY = booleanPreferencesKey("aura_enhanced_accuracy")
        val CONTEXT_MENU_SHORTCUTS_EXPANDED = booleanPreferencesKey("context_menu_shortcuts_expanded")
        val CONTEXT_MENU_HIGH_LUMINOSITY = booleanPreferencesKey("context_menu_high_luminosity")
        val DYNAMIC_ICONS_ENABLED = booleanPreferencesKey("dynamic_icons_enabled")
        val EXPLICIT_EMPTY_PAGES_JSON = stringPreferencesKey("explicit_empty_pages_json")
        val HOME_ONLY_AUTO_ARRANGE = booleanPreferencesKey("home_only_auto_arrange")
        val HOME_WIDGETS_JSON = stringPreferencesKey("home_widgets_json")
        val HOME_ONLY_WIDGETS_JSON = stringPreferencesKey("home_only_widgets_json")
        val RECENT_SEARCH_APPS_JSON = stringPreferencesKey("recent_search_apps_json")
        val SEARCH_HISTORY_JSON = stringPreferencesKey("search_history_json")
        val RECENT_SEARCH_SHORTCUTS_JSON = stringPreferencesKey("recent_search_shortcuts_json")
    }

    val launcherMode: Flow<LauncherMode> = context.repixelDataStore.data.map { prefs ->
        val raw = prefs[Keys.LAUNCHER_MODE]
        LauncherMode.entries.firstOrNull { it.name == raw } ?: LauncherMode.APP_DRAWER
    }

    val homeGridSize: Flow<HomeGridSize> = context.repixelDataStore.data.map { prefs ->
        val raw = prefs[Keys.HOME_GRID_SIZE]
        HomeGridSize.entries.firstOrNull { it.name == raw } ?: HomeGridSize.GRID_4X6
    }

    val appIconSizeOption: Flow<AppIconSizeOption> = context.repixelDataStore.data.map { prefs ->
        val raw = prefs[Keys.APP_ICON_SIZE]
        AppIconSizeOption.entries.firstOrNull { it.name == raw } ?: AppIconSizeOption.MEDIUM
    }

    val showHomeAppLabels: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.SHOW_HOME_LABELS] ?: false
    }

    val showDrawerAppLabels: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.SHOW_DRAWER_LABELS] ?: true
    }

    val enhancedIconsEnabled: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.ENHANCED_ICONS_ENABLED] ?: true
    }

    val themedIconsEnabled: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.THEMED_ICONS_ENABLED] ?: false
    }

    val dynamicIconsEnabled: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.DYNAMIC_ICONS_ENABLED] ?: false
    }

    val iconBevelEnabled: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.ICON_BEVEL_ENABLED] ?: false
    }

    val iconBevelStrength: Flow<IconBevelStrength> = context.repixelDataStore.data.map { prefs ->
        IconBevelStrength.fromPersistedName(prefs[Keys.ICON_BEVEL_STRENGTH])
    }

    val iconBevelSoftGlowEnabled: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.ICON_BEVEL_SOFT_GLOW] ?: false
    }

    val showDockBackground: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.SHOW_DOCK_BACKGROUND] ?: false
    }

    val searchSpherePosition: Flow<SearchSpherePosition> = context.repixelDataStore.data.map { prefs ->
        val raw = prefs[Keys.SEARCH_SPHERE_POSITION]
        SearchSpherePosition.entries.firstOrNull { it.name == raw } ?: SearchSpherePosition.LEFT
    }

    val hapticsEnabled: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.HAPTICS_ENABLED] ?: true
    }

    val pixelEdgeEnabled: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.PIXEL_EDGE_ENABLED] ?: false
    }

    val themeMode: Flow<ThemeMode> = context.repixelDataStore.data.map {
        ThemeMode.SYSTEM
    }

    val dynamicColorEnabled: Flow<Boolean> = context.repixelDataStore.data.map {
        true
    }

    val dockSlots: Flow<List<String?>?> = context.repixelDataStore.data.map { prefs ->
        val customized = prefs[Keys.DOCK_CUSTOMIZED] ?: false
        if (!customized) {
            null
        } else {
            val jsonRaw = prefs[Keys.DOCK_ITEMS_JSON]
            if (!jsonRaw.isNullOrBlank()) {
                decodeDockSlotsJson(jsonRaw)
            } else {
                val legacyRaw = prefs[Keys.DOCK_COMPONENTS].orEmpty()
                val legacyList = if (legacyRaw.isBlank()) {
                    emptyList()
                } else {
                    legacyRaw.split(DELIMITER).filter { it.isNotBlank() }.take(MAX_DOCK_APPS)
                }
                List(MAX_DOCK_APPS) { index -> legacyList.getOrNull(index) }
            }
        }
    }

    val homeItems: Flow<List<HomeItemPlacement>> = context.repixelDataStore.data.map { prefs ->
        val raw = prefs[Keys.HOME_ITEMS_JSON]
        if (raw.isNullOrBlank()) emptyList() else decodeHomeItemsJson(raw)
    }

    val hasSeededDefaultHome: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.HAS_SEEDED_DEFAULT_HOME] ?: false
    }

    val homeOnlyItems: Flow<List<HomeItemPlacement>?> = context.repixelDataStore.data.map { prefs ->
        val raw = prefs[Keys.HOME_ONLY_ITEMS_JSON]
        if (raw == null) null else decodeHomeItemsJson(raw)
    }

    val defaultHomePage: Flow<Int> = context.repixelDataStore.data.map { prefs ->
        (prefs[Keys.DEFAULT_HOME_PAGE] ?: 0).coerceAtLeast(0)
    }

    val explicitEmptyPages: Flow<Set<Int>> = context.repixelDataStore.data.map { prefs ->
        val raw = prefs[Keys.EXPLICIT_EMPTY_PAGES_JSON]
        if (raw.isNullOrBlank()) emptySet() else decodeIntSetJson(raw)
    }

    val autoArrangeHomeOnly: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.HOME_ONLY_AUTO_ARRANGE] ?: false
    }

    val homeWidgets: Flow<List<WidgetPlacement>> = context.repixelDataStore.data.map { prefs ->
        val raw = prefs[Keys.HOME_WIDGETS_JSON]
        if (raw.isNullOrBlank()) emptyList() else decodeWidgetsJson(raw)
    }

    val homeOnlyWidgets: Flow<List<WidgetPlacement>> = context.repixelDataStore.data.map { prefs ->
        val raw = prefs[Keys.HOME_ONLY_WIDGETS_JSON]
        if (raw.isNullOrBlank()) emptyList() else decodeWidgetsJson(raw)
    }

    val invocationHaloEnabled: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.INVOCATION_HALO_ENABLED] ?: false
    }

    val invocationHaloStyle: Flow<InvocationHaloStyle> = context.repixelDataStore.data.map { prefs ->
        val raw = prefs[Keys.INVOCATION_HALO_STYLE]
        InvocationHaloStyle.entries.firstOrNull { it.name == raw } ?: InvocationHaloStyle.MONET
    }

    val realBlurEnabled: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.REAL_BLUR_ENABLED] ?: false
    }

    val isBlurWallpaperOutdated: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.IS_BLUR_WALLPAPER_OUTDATED] ?: false
    }

    val showHomeBlurPrompt: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.SHOW_HOME_BLUR_PROMPT] ?: false
    }

    val blurWallpaperColorSignature: Flow<String?> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.BLUR_WALLPAPER_COLOR_SIGNATURE]
    }

    val auraSettings: Flow<AuraSettings> = context.repixelDataStore.data.map { prefs ->
        AuraSettings(
            enabled = prefs[Keys.AURA_ENABLED] ?: false,
            smartTimeSuggestionsEnabled = prefs[Keys.AURA_SMART_TIME_SUGGESTIONS] ?: true,
            enhancedAccuracyEnabled = prefs[Keys.AURA_ENHANCED_ACCURACY] ?: false,
        )
    }

    val contextMenuShortcutsExpanded: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.CONTEXT_MENU_SHORTCUTS_EXPANDED] ?: false
    }

    val contextMenuHighLuminosity: Flow<Boolean> = context.repixelDataStore.data.map {
        true
    }

    val recentSearchAppKeys: Flow<List<String>> = context.repixelDataStore.data.map { prefs ->
        val raw = prefs[Keys.RECENT_SEARCH_APPS_JSON]
        if (raw.isNullOrBlank()) {
            emptyList()
        } else {
            decodeRecentSearchAppsJson(raw)
        }
    }

    val searchHistory: Flow<List<SearchHistoryEntry>> = context.repixelDataStore.data.map { prefs ->
        val raw = prefs[Keys.SEARCH_HISTORY_JSON]
        if (raw.isNullOrBlank()) {
            emptyList()
        } else {
            decodeSearchHistoryJson(raw)
        }
    }

    val recentSearchShortcuts: Flow<List<RecentShortcutEntry>> = context.repixelDataStore.data.map { prefs ->
        val raw = prefs[Keys.RECENT_SEARCH_SHORTCUTS_JSON]
        if (raw.isNullOrBlank()) {
            emptyList()
        } else {
            decodeRecentSearchShortcutsJson(raw)
        }
    }

    suspend fun setLauncherMode(mode: LauncherMode) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.LAUNCHER_MODE] = mode.name
        }
    }

    suspend fun setHomeGridSize(gridSize: HomeGridSize) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.HOME_GRID_SIZE] = gridSize.name
        }
    }

    suspend fun setAppIconSizeOption(sizeOption: AppIconSizeOption) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.APP_ICON_SIZE] = sizeOption.name
        }
    }

    suspend fun setShowHomeAppLabels(show: Boolean) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.SHOW_HOME_LABELS] = show
        }
    }

    suspend fun setShowDrawerAppLabels(show: Boolean) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.SHOW_DRAWER_LABELS] = show
        }
    }

    suspend fun setEnhancedIconsEnabled(enabled: Boolean) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.ENHANCED_ICONS_ENABLED] = enabled
        }
    }

    suspend fun setThemedIconsEnabled(enabled: Boolean) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.THEMED_ICONS_ENABLED] = enabled
        }
    }

    suspend fun setDynamicIconsEnabled(enabled: Boolean) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.DYNAMIC_ICONS_ENABLED] = enabled
        }
    }

    suspend fun setIconBevelEnabled(enabled: Boolean) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.ICON_BEVEL_ENABLED] = enabled
        }
    }

    suspend fun setIconBevelStrength(strength: IconBevelStrength) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.ICON_BEVEL_STRENGTH] = strength.name
        }
    }

    suspend fun setIconBevelSoftGlowEnabled(enabled: Boolean) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.ICON_BEVEL_SOFT_GLOW] = enabled
        }
    }

    suspend fun setShowDockBackground(show: Boolean) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.SHOW_DOCK_BACKGROUND] = show
        }
    }

    suspend fun setSearchSpherePosition(position: SearchSpherePosition) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.SEARCH_SPHERE_POSITION] = position.name
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.HAPTICS_ENABLED] = enabled
        }
    }

    suspend fun setPixelEdgeEnabled(enabled: Boolean) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.PIXEL_EDGE_ENABLED] = enabled
        }
    }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = themeMode.name
        }
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.DYNAMIC_COLOR_ENABLED] = enabled
        }
    }

    suspend fun setDockSlots(slots: List<String?>) {
        val normalized = List(MAX_DOCK_APPS) { index ->
            slots.getOrNull(index)?.takeIf { it.isNotBlank() }
        }
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.DOCK_CUSTOMIZED] = true
            prefs[Keys.DOCK_ITEMS_JSON] = encodeDockSlotsJson(normalized)
            prefs[Keys.DOCK_COMPONENTS] = normalized.filterNotNull().joinToString(DELIMITER)
        }
    }

    suspend fun resetDock() {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.DOCK_CUSTOMIZED] = false
            prefs.remove(Keys.DOCK_ITEMS_JSON)
            prefs.remove(Keys.DOCK_COMPONENTS)
        }
    }

    suspend fun setHomeItems(items: List<HomeItemPlacement>) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.HOME_ITEMS_JSON] = encodeHomeItemsJson(items)
            prefs[Keys.HAS_SEEDED_DEFAULT_HOME] = true
        }
    }

    /**
     * Seeds the 4 default Home screen apps (Play Store, Gmail, Google Photos, YouTube) on a clean
     * install once real launchable apps have been loaded.
     *
     * Atomically checks [Keys.HAS_SEEDED_DEFAULT_HOME] and existing [Keys.HOME_ITEMS_JSON] inside
     * DataStore so concurrent refreshes cannot duplicate placements or overwrite user edits.
     * Never sets [Keys.HAS_SEEDED_DEFAULT_HOME] when [allApps] is empty or zero default apps match.
     */
    suspend fun seedDefaultHomeAppsIfNeeded(allApps: List<AppInfo>): List<HomeItemPlacement>? {
        if (allApps.isEmpty()) return null
        var seededPlacements: List<HomeItemPlacement>? = null
        context.repixelDataStore.edit { prefs ->
            if (prefs[Keys.HAS_SEEDED_DEFAULT_HOME] == true) {
                return@edit
            }
            val existingRaw = prefs[Keys.HOME_ITEMS_JSON]
            if (!existingRaw.isNullOrBlank() && decodeHomeItemsJson(existingRaw).isNotEmpty()) {
                prefs[Keys.HAS_SEEDED_DEFAULT_HOME] = true
                return@edit
            }
            val gridSize = HomeGridSize.entries.firstOrNull {
                it.name == prefs[Keys.HOME_GRID_SIZE]
            } ?: HomeGridSize.GRID_4X6
            val candidates = LauncherLayoutEngine.buildDefaultHomePlacements(
                allApps = allApps,
                gridSize = gridSize,
            )
            if (candidates.isEmpty()) {
                return@edit
            }
            prefs[Keys.HOME_ITEMS_JSON] = encodeHomeItemsJson(candidates)
            prefs[Keys.HAS_SEEDED_DEFAULT_HOME] = true
            seededPlacements = candidates
        }
        return seededPlacements
    }

    suspend fun setHomeOnlyItems(items: List<HomeItemPlacement>) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.HOME_ONLY_ITEMS_JSON] = encodeHomeItemsJson(items)
        }
    }

    suspend fun setDefaultHomePage(page: Int) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_HOME_PAGE] = page.coerceAtLeast(0)
        }
    }

    suspend fun setInvocationHaloEnabled(enabled: Boolean) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.INVOCATION_HALO_ENABLED] = enabled
        }
    }

    suspend fun setInvocationHaloStyle(style: InvocationHaloStyle) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.INVOCATION_HALO_STYLE] = style.name
        }
    }

    suspend fun setRealBlurEnabled(enabled: Boolean) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.REAL_BLUR_ENABLED] = enabled
        }
    }

    suspend fun setBlurWallpaperOutdated(outdated: Boolean) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.IS_BLUR_WALLPAPER_OUTDATED] = outdated
        }
    }

    suspend fun setShowHomeBlurPrompt(show: Boolean) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.SHOW_HOME_BLUR_PROMPT] = show
        }
    }

    suspend fun setBlurWallpaperColorSignature(signature: String) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.BLUR_WALLPAPER_COLOR_SIGNATURE] = signature
        }
    }

    suspend fun markBlurWallpaperOutdated() {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.IS_BLUR_WALLPAPER_OUTDATED] = true
            prefs[Keys.SHOW_HOME_BLUR_PROMPT] = true
        }
    }

    suspend fun postponeHomeBlurPrompt() {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.SHOW_HOME_BLUR_PROMPT] = false
            prefs[Keys.IS_BLUR_WALLPAPER_OUTDATED] = true
        }
    }

    suspend fun dismissBlurWallpaperOutdated(validColorSignature: String?) {
        context.repixelDataStore.edit { prefs ->
            if (validColorSignature != null) {
                prefs[Keys.BLUR_WALLPAPER_COLOR_SIGNATURE] = validColorSignature
            }
            prefs[Keys.IS_BLUR_WALLPAPER_OUTDATED] = false
            prefs[Keys.SHOW_HOME_BLUR_PROMPT] = false
        }
    }

    suspend fun recordSuccessfulBlurCapture(colorSignature: String?) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.REAL_BLUR_ENABLED] = true
            prefs[Keys.IS_BLUR_WALLPAPER_OUTDATED] = false
            prefs[Keys.SHOW_HOME_BLUR_PROMPT] = false
            if (colorSignature != null) {
                prefs[Keys.BLUR_WALLPAPER_COLOR_SIGNATURE] = colorSignature
            }
        }
    }

    suspend fun setAuraEnabled(enabled: Boolean) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.AURA_ENABLED] = enabled
        }
    }

    suspend fun setAuraSmartTimeSuggestionsEnabled(enabled: Boolean) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.AURA_SMART_TIME_SUGGESTIONS] = enabled
        }
    }

    suspend fun setAuraEnhancedAccuracyEnabled(enabled: Boolean) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.AURA_ENHANCED_ACCURACY] = enabled
        }
    }

    suspend fun setContextMenuShortcutsExpanded(expanded: Boolean) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.CONTEXT_MENU_SHORTCUTS_EXPANDED] = expanded
        }
    }

    suspend fun setContextMenuHighLuminosity(enabled: Boolean) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.CONTEXT_MENU_HIGH_LUMINOSITY] = enabled
        }
    }

    suspend fun setExplicitEmptyPages(pages: Set<Int>) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.EXPLICIT_EMPTY_PAGES_JSON] = encodeIntSetJson(pages)
        }
    }

    suspend fun setAutoArrangeHomeOnly(enabled: Boolean) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.HOME_ONLY_AUTO_ARRANGE] = enabled
        }
    }

    suspend fun setHomeWidgets(widgets: List<WidgetPlacement>) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.HOME_WIDGETS_JSON] = encodeWidgetsJson(widgets)
        }
    }

    suspend fun setHomeOnlyWidgets(widgets: List<WidgetPlacement>) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.HOME_ONLY_WIDGETS_JSON] = encodeWidgetsJson(widgets)
        }
    }

    suspend fun recordRecentSearchApp(appKey: String) {
        val normalizedKey = appKey.trim()
        if (normalizedKey.isEmpty()) return
        context.repixelDataStore.edit { prefs ->
            val existing = prefs[Keys.RECENT_SEARCH_APPS_JSON]
                ?.takeIf { it.isNotBlank() }
                ?.let(::decodeRecentSearchAppsJson)
                .orEmpty()
            val updated = updateRecentSearchAppKeys(existing, normalizedKey)
            prefs[Keys.RECENT_SEARCH_APPS_JSON] = encodeRecentSearchAppsJson(updated)
        }
    }

    suspend fun recordSearchHistory(entry: SearchHistoryEntry) {
        val normalizedLabel = entry.label.trim()
        val normalizedTarget = entry.target.trim()
        if (normalizedLabel.isEmpty() || normalizedTarget.isEmpty()) return
        val sanitized = entry.copy(
            label = normalizedLabel,
            target = normalizedTarget,
            fallbackTarget = entry.fallbackTarget?.trim()?.takeIf { it.isNotEmpty() },
            packageName = entry.packageName?.trim()?.takeIf { it.isNotEmpty() },
        )
        context.repixelDataStore.edit { prefs ->
            val existing = prefs[Keys.SEARCH_HISTORY_JSON]
                ?.takeIf { it.isNotBlank() }
                ?.let(::decodeSearchHistoryJson)
                .orEmpty()
            val updated = updateSearchHistory(existing, sanitized)
            prefs[Keys.SEARCH_HISTORY_JSON] = encodeSearchHistoryJson(updated)
        }
    }

    suspend fun recordRecentSearchShortcut(entry: RecentShortcutEntry) {
        val pkg = entry.packageName.trim()
        val id = entry.shortcutId.trim()
        val label = entry.label.trim()
        val appLabel = entry.appLabel.trim()
        if (pkg.isEmpty() || id.isEmpty() || label.isEmpty()) return
        val sanitized = RecentShortcutEntry(
            packageName = pkg,
            shortcutId = id,
            label = label,
            appLabel = appLabel,
        )
        context.repixelDataStore.edit { prefs ->
            val existing = prefs[Keys.RECENT_SEARCH_SHORTCUTS_JSON]
                ?.takeIf { it.isNotBlank() }
                ?.let(::decodeRecentSearchShortcutsJson)
                .orEmpty()
            val updated = updateRecentSearchShortcuts(existing, sanitized)
            prefs[Keys.RECENT_SEARCH_SHORTCUTS_JSON] = encodeRecentSearchShortcutsJson(updated)
        }
    }

    companion object {
        const val MAX_DOCK_APPS = 4
        const val MAX_RECENT_SEARCH_APPS = 4
        const val MAX_SEARCH_HISTORY_ITEMS = 7
        const val MAX_RECENT_SEARCH_SHORTCUTS = 7
        private const val DELIMITER = "|"

        fun updateRecentSearchAppKeys(
            current: List<String>,
            openedKey: String,
            maxSize: Int = MAX_RECENT_SEARCH_APPS,
        ): List<String> {
            val trimmed = openedKey.trim()
            if (trimmed.isEmpty()) return current.take(maxSize)
            return buildList(maxSize) {
                add(trimmed)
                for (entry in current) {
                    val normalized = entry.trim()
                    if (normalized.isNotEmpty() && normalized != trimmed && size < maxSize) {
                        add(normalized)
                    }
                }
            }
        }

        fun resolveRecentSearchApps(
            savedKeys: List<String>,
            installedApps: List<AppInfo>,
            maxSize: Int = MAX_RECENT_SEARCH_APPS,
        ): List<AppInfo> {
            if (savedKeys.isEmpty() || installedApps.isEmpty()) return emptyList()
            val byComponentKey = installedApps.associateBy { it.componentKey }
            val byPackageName = installedApps.associateBy { it.packageName }
            val seenComponentKeys = HashSet<String>(maxSize)
            return buildList(maxSize) {
                for (rawKey in savedKeys) {
                    val key = rawKey.trim()
                    if (key.isEmpty()) continue
                    val resolved = byComponentKey[key] ?: byPackageName[key] ?: continue
                    if (seenComponentKeys.add(resolved.componentKey)) {
                        add(resolved)
                        if (size >= maxSize) break
                    }
                }
            }
        }

        fun encodeRecentSearchAppsJson(keys: List<String>): String {
            val array = JSONArray()
            keys.asSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(MAX_RECENT_SEARCH_APPS)
                .forEach { array.put(it) }
            return array.toString()
        }

        fun decodeRecentSearchAppsJson(raw: String): List<String> {
            return runCatching {
                val array = JSONArray(raw)
                val seen = LinkedHashSet<String>(MAX_RECENT_SEARCH_APPS)
                for (i in 0 until array.length()) {
                    val key = array.optString(i, "").trim()
                    if (key.isNotEmpty()) {
                        seen.add(key)
                        if (seen.size >= MAX_RECENT_SEARCH_APPS) break
                    }
                }
                seen.toList()
            }.getOrDefault(emptyList())
        }

        fun updateSearchHistory(
            current: List<SearchHistoryEntry>,
            opened: SearchHistoryEntry,
            maxSize: Int = MAX_SEARCH_HISTORY_ITEMS,
        ): List<SearchHistoryEntry> {
            val trimmedLabel = opened.label.trim()
            val trimmedTarget = opened.target.trim()
            if (trimmedLabel.isEmpty() || trimmedTarget.isEmpty()) return current.take(maxSize)
            val normalizedOpened = opened.copy(
                label = trimmedLabel,
                target = trimmedTarget,
                fallbackTarget = opened.fallbackTarget?.trim()?.takeIf { it.isNotEmpty() },
                packageName = opened.packageName?.trim()?.takeIf { it.isNotEmpty() },
            )
            val openedKey = normalizedOpened.dedupeKey
            return buildList(maxSize) {
                add(normalizedOpened)
                for (entry in current) {
                    if (entry.dedupeKey != openedKey && size < maxSize) {
                        add(entry)
                    }
                }
            }
        }

        fun resolveSearchHistory(
            savedEntries: List<SearchHistoryEntry>,
            installedApps: List<AppInfo>,
            maxSize: Int = MAX_SEARCH_HISTORY_ITEMS,
        ): List<SearchHistoryEntry> {
            if (savedEntries.isEmpty()) return emptyList()
            val byComponentKey = installedApps.associateBy { it.componentKey }
            val byPackageName = installedApps.associateBy { it.packageName }
            val seenKeys = HashSet<String>(maxSize)
            return buildList(maxSize) {
                for (entry in savedEntries) {
                    val resolved = when (entry.type) {
                        SearchHistoryDestinationType.APP -> {
                            val app = byComponentKey[entry.target]
                                ?: entry.packageName?.let { byPackageName[it] }
                                ?: byPackageName[entry.target]
                                ?: continue
                            entry.copy(
                                label = app.label,
                                target = app.componentKey,
                                packageName = app.packageName,
                            )
                        }
                        SearchHistoryDestinationType.SETTING -> {
                            if (entry.target.isBlank() || entry.label.isBlank()) continue
                            entry
                        }
                    }
                    if (seenKeys.add(resolved.dedupeKey)) {
                        add(resolved)
                        if (size >= maxSize) break
                    }
                }
            }
        }

        fun encodeSearchHistoryJson(entries: List<SearchHistoryEntry>): String {
            val array = JSONArray()
            val seen = HashSet<String>(MAX_SEARCH_HISTORY_ITEMS)
            for (entry in entries) {
                val label = entry.label.trim()
                val target = entry.target.trim()
                if (label.isEmpty() || target.isEmpty()) continue
                if (!seen.add(entry.dedupeKey)) continue
                val obj = JSONObject()
                    .put("type", entry.type.name)
                    .put("label", label)
                    .put("target", target)
                if (!entry.fallbackTarget.isNullOrBlank()) {
                    obj.put("fallbackTarget", entry.fallbackTarget.trim())
                }
                if (!entry.packageName.isNullOrBlank()) {
                    obj.put("packageName", entry.packageName.trim())
                }
                array.put(obj)
                if (array.length() >= MAX_SEARCH_HISTORY_ITEMS) break
            }
            return array.toString()
        }

        fun decodeSearchHistoryJson(raw: String): List<SearchHistoryEntry> {
            return runCatching {
                val array = JSONArray(raw)
                val seen = HashSet<String>(MAX_SEARCH_HISTORY_ITEMS)
                buildList(MAX_SEARCH_HISTORY_ITEMS) {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val typeName = obj.optString("type", "")
                        val type = SearchHistoryDestinationType.entries.firstOrNull { it.name == typeName }
                            ?: continue
                        val label = obj.optString("label", "").trim()
                        val target = obj.optString("target", "").trim()
                        if (label.isEmpty() || target.isEmpty()) continue
                        val fallbackTarget = obj.optString("fallbackTarget", "").trim().takeIf { it.isNotEmpty() }
                        val packageName = obj.optString("packageName", "").trim().takeIf { it.isNotEmpty() }
                        val entry = SearchHistoryEntry(
                            type = type,
                            label = label,
                            target = target,
                            fallbackTarget = fallbackTarget,
                            packageName = packageName,
                        )
                        if (seen.add(entry.dedupeKey)) {
                            add(entry)
                            if (size >= MAX_SEARCH_HISTORY_ITEMS) break
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }

        fun updateRecentSearchShortcuts(
            current: List<RecentShortcutEntry>,
            opened: RecentShortcutEntry,
            maxSize: Int = MAX_RECENT_SEARCH_SHORTCUTS,
        ): List<RecentShortcutEntry> {
            val pkg = opened.packageName.trim()
            val id = opened.shortcutId.trim()
            val label = opened.label.trim()
            val appLabel = opened.appLabel.trim()
            if (pkg.isEmpty() || id.isEmpty() || label.isEmpty()) return current.take(maxSize)
            val normalizedOpened = RecentShortcutEntry(
                packageName = pkg,
                shortcutId = id,
                label = label,
                appLabel = appLabel,
            )
            val openedKey = normalizedOpened.uniqueKey
            return buildList(maxSize) {
                add(normalizedOpened)
                for (entry in current) {
                    if (entry.uniqueKey != openedKey && size < maxSize) {
                        add(entry)
                    }
                }
            }
        }

        fun resolveRecentSearchShortcuts(
            savedEntries: List<RecentShortcutEntry>,
            installedApps: List<AppInfo>,
            availableShortcuts: List<IndexedAppShortcut>? = null,
            maxSize: Int = MAX_RECENT_SEARCH_SHORTCUTS,
        ): List<LocalSearchResult.Shortcut> {
            if (savedEntries.isEmpty() || installedApps.isEmpty()) return emptyList()
            val installedByPackage = installedApps.associateBy { it.packageName }
            val liveByKey = availableShortcuts?.associateBy { it.uniqueKey }
            val seenKeys = HashSet<String>(maxSize)
            return buildList(maxSize) {
                for (entry in savedEntries) {
                    val pkg = entry.packageName.trim()
                    val shortcutId = entry.shortcutId.trim()
                    if (pkg.isEmpty() || shortcutId.isEmpty()) continue
                    val installedApp = installedByPackage[pkg] ?: continue
                    val key = "$pkg:$shortcutId"
                    if (!seenKeys.add(key)) continue
                    if (liveByKey != null) {
                        val live = liveByKey[key] ?: continue
                        val resolvedResult = live.toSearchResult()
                        add(
                            if (resolvedResult.app != null) {
                                resolvedResult
                            } else {
                                resolvedResult.copy(app = installedApp)
                            },
                        )
                    } else {
                        val resolvedLabel = entry.label.trim()
                        if (resolvedLabel.isEmpty()) continue
                        add(
                            LocalSearchResult.Shortcut(
                                shortcutId = shortcutId,
                                packageName = pkg,
                                appLabel = installedApp.label,
                                label = resolvedLabel,
                                app = installedApp,
                            ),
                        )
                    }
                    if (size >= maxSize) break
                }
            }
        }

        fun encodeRecentSearchShortcutsJson(entries: List<RecentShortcutEntry>): String {
            val array = JSONArray()
            val seen = HashSet<String>(MAX_RECENT_SEARCH_SHORTCUTS)
            for (entry in entries) {
                val pkg = entry.packageName.trim()
                val id = entry.shortcutId.trim()
                val label = entry.label.trim()
                val appLabel = entry.appLabel.trim()
                if (pkg.isEmpty() || id.isEmpty() || label.isEmpty()) continue
                if (!seen.add("$pkg:$id")) continue
                val obj = JSONObject()
                    .put("packageName", pkg)
                    .put("shortcutId", id)
                    .put("label", label)
                    .put("appLabel", appLabel)
                array.put(obj)
                if (array.length() >= MAX_RECENT_SEARCH_SHORTCUTS) break
            }
            return array.toString()
        }

        fun decodeRecentSearchShortcutsJson(raw: String): List<RecentShortcutEntry> {
            return runCatching {
                val array = JSONArray(raw)
                val seen = HashSet<String>(MAX_RECENT_SEARCH_SHORTCUTS)
                buildList(MAX_RECENT_SEARCH_SHORTCUTS) {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val pkg = obj.optString("packageName", "").trim()
                        val id = obj.optString("shortcutId", "").trim()
                        val label = obj.optString("label", "").trim()
                        val appLabel = obj.optString("appLabel", "").trim()
                        if (pkg.isEmpty() || id.isEmpty() || label.isEmpty()) continue
                        val entry = RecentShortcutEntry(
                            packageName = pkg,
                            shortcutId = id,
                            label = label,
                            appLabel = appLabel,
                        )
                        if (seen.add(entry.uniqueKey)) {
                            add(entry)
                            if (size >= MAX_RECENT_SEARCH_SHORTCUTS) break
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }

        fun encodeHomeItemsJson(items: List<HomeItemPlacement>): String {
            val array = JSONArray()
            items.forEach { item ->
                val obj = JSONObject()
                    .put("id", item.id)
                    .put("packageName", item.packageName)
                    .put("componentKey", item.componentKey)
                    .put("page", item.page)
                    .put("column", item.column)
                    .put("row", item.row)
                array.put(obj)
            }
            return array.toString()
        }

        fun decodeHomeItemsJson(raw: String): List<HomeItemPlacement> {
            return runCatching {
                val array = JSONArray(raw)
                val seenIds = mutableSetOf<String>()
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val packageName = obj.optString("packageName", "")
                        if (packageName.isBlank()) continue
                        val componentKey = obj.optString("componentKey", "")
                        val rawId = obj.optString("id", "").trim()
                        val itemId = if (rawId.isNotEmpty() && seenIds.add(rawId)) {
                            rawId
                        } else {
                            var generated = UUID.randomUUID().toString()
                            while (!seenIds.add(generated)) {
                                generated = UUID.randomUUID().toString()
                            }
                            generated
                        }
                        add(
                            HomeItemPlacement(
                                packageName = packageName,
                                componentKey = componentKey,
                                page = obj.optInt("page", 0).coerceAtLeast(0),
                                column = obj.optInt("column", 0).coerceAtLeast(0),
                                row = obj.optInt("row", 0).coerceAtLeast(0),
                                id = itemId,
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }

        fun encodeDockSlotsJson(slots: List<String?>): String {
            val array = JSONArray()
            for (i in 0 until MAX_DOCK_APPS) {
                val value = slots.getOrNull(i)
                if (value.isNullOrBlank()) {
                    array.put(JSONObject.NULL)
                } else {
                    array.put(value)
                }
            }
            return array.toString()
        }

        fun decodeDockSlotsJson(raw: String): List<String?> {
            return runCatching {
                val array = JSONArray(raw)
                List(MAX_DOCK_APPS) { index ->
                    if (index >= array.length() || array.isNull(index)) {
                        null
                    } else {
                        array.optString(index, "").takeIf { it.isNotBlank() }
                    }
                }
            }.getOrDefault(List(MAX_DOCK_APPS) { null })
        }

        fun encodeIntSetJson(values: Set<Int>): String {
            val array = JSONArray()
            values.map { it.coerceAtLeast(0) }.distinct().sorted().forEach { array.put(it) }
            return array.toString()
        }

        fun decodeIntSetJson(raw: String): Set<Int> {
            return runCatching {
                val array = JSONArray(raw)
                buildSet {
                    for (i in 0 until array.length()) {
                        val value = array.optInt(i, -1)
                        if (value >= 0) add(value)
                    }
                }
            }.getOrDefault(emptySet())
        }

        fun encodeWidgetsJson(widgets: List<WidgetPlacement>): String {
            val array = JSONArray()
            widgets.forEach { widget ->
                val obj = JSONObject()
                    .put("id", widget.id)
                    .put("appWidgetId", widget.appWidgetId)
                    .put("providerComponentKey", widget.providerComponentKey)
                    .put("sourcePackageName", widget.sourcePackageName)
                    .put("sourceComponentKey", widget.sourceComponentKey)
                    .put("page", widget.page)
                    .put("column", widget.column)
                    .put("row", widget.row)
                    .put("spanX", widget.spanX)
                    .put("spanY", widget.spanY)
                array.put(obj)
            }
            return array.toString()
        }

        fun decodeWidgetsJson(raw: String): List<WidgetPlacement> {
            return runCatching {
                val array = JSONArray(raw)
                val seenIds = mutableSetOf<String>()
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val appWidgetId = obj.optInt("appWidgetId", -1)
                        val sourcePackageName = obj.optString("sourcePackageName", "")
                        val providerComponentKey = obj.optString("providerComponentKey", "")
                        if (appWidgetId < 0 || sourcePackageName.isBlank()) continue
                        val rawId = obj.optString("id", "").trim()
                        val widgetId = if (rawId.isNotEmpty() && seenIds.add(rawId)) {
                            rawId
                        } else {
                            val baseId = "widget_${appWidgetId}_${providerComponentKey.hashCode()}"
                            var candidate = baseId
                            var suffix = 1
                            while (!seenIds.add(candidate)) {
                                candidate = "${baseId}_${suffix++}"
                            }
                            candidate
                        }
                        add(
                            WidgetPlacement(
                                id = widgetId,
                                appWidgetId = appWidgetId,
                                providerComponentKey = providerComponentKey,
                                sourcePackageName = sourcePackageName,
                                sourceComponentKey = obj.optString("sourceComponentKey", ""),
                                page = obj.optInt("page", 0).coerceAtLeast(0),
                                column = obj.optInt("column", 0).coerceAtLeast(0),
                                row = obj.optInt("row", 0).coerceAtLeast(0),
                                spanX = obj.optInt("spanX", 2).coerceAtLeast(1),
                                spanY = obj.optInt("spanY", 2).coerceAtLeast(1),
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
