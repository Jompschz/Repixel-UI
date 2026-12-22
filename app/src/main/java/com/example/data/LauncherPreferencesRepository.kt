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
import com.example.model.HomeGridSize
import com.example.model.HomeItemPlacement
import com.example.model.IconBevelStrength
import com.example.model.InvocationHaloStyle
import com.example.model.LauncherMode
import com.example.model.SearchSpherePosition
import com.example.model.ThemeMode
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
        val HOME_ONLY_ITEMS_JSON = stringPreferencesKey("home_only_items_json")
        val DEFAULT_HOME_PAGE = intPreferencesKey("default_home_page")
        val INVOCATION_HALO_ENABLED = booleanPreferencesKey("invocation_halo_enabled")
        val INVOCATION_HALO_STYLE = stringPreferencesKey("invocation_halo_style")
        val CUSTOM_WALLPAPER_BLUR_OVERRIDE = booleanPreferencesKey("custom_wallpaper_blur_override")
        val NATIVE_DRAWER_BLUR_ENABLED = booleanPreferencesKey("native_drawer_blur_enabled")
        val REAL_BLUR_ENABLED = booleanPreferencesKey("real_blur_enabled")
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
        prefs[Keys.SHOW_HOME_LABELS] ?: true
    }

    val showDrawerAppLabels: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.SHOW_DRAWER_LABELS] ?: true
    }

    val enhancedIconsEnabled: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.ENHANCED_ICONS_ENABLED] ?: false
    }

    val iconBevelStrength: Flow<IconBevelStrength> = context.repixelDataStore.data.map { prefs ->
        val raw = prefs[Keys.ICON_BEVEL_STRENGTH]
        IconBevelStrength.entries.firstOrNull { it.name == raw } ?: IconBevelStrength.LOW
    }

    val iconBevelSoftGlowEnabled: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.ICON_BEVEL_SOFT_GLOW] ?: false
    }

    val showDockBackground: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.SHOW_DOCK_BACKGROUND] ?: true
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

    val themeMode: Flow<ThemeMode> = context.repixelDataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE]
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }

    val dynamicColorEnabled: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.DYNAMIC_COLOR_ENABLED] ?: true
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

    val homeOnlyItems: Flow<List<HomeItemPlacement>?> = context.repixelDataStore.data.map { prefs ->
        val raw = prefs[Keys.HOME_ONLY_ITEMS_JSON]
        if (raw == null) null else decodeHomeItemsJson(raw)
    }

    val defaultHomePage: Flow<Int> = context.repixelDataStore.data.map { prefs ->
        (prefs[Keys.DEFAULT_HOME_PAGE] ?: 0).coerceAtLeast(0)
    }

    val invocationHaloEnabled: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.INVOCATION_HALO_ENABLED] ?: false
    }

    val invocationHaloStyle: Flow<InvocationHaloStyle> = context.repixelDataStore.data.map { prefs ->
        val raw = prefs[Keys.INVOCATION_HALO_STYLE]
        InvocationHaloStyle.entries.firstOrNull { it.name == raw } ?: InvocationHaloStyle.MONET
    }

    val customWallpaperBlurOverride: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.CUSTOM_WALLPAPER_BLUR_OVERRIDE] ?: false
    }

    val nativeDrawerBlurEnabled: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.NATIVE_DRAWER_BLUR_ENABLED] ?: false
    }

    val realBlurEnabled: Flow<Boolean> = context.repixelDataStore.data.map { prefs ->
        prefs[Keys.REAL_BLUR_ENABLED] ?: false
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
        }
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

    suspend fun setCustomWallpaperBlurOverride(enabled: Boolean) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_WALLPAPER_BLUR_OVERRIDE] = enabled
        }
    }

    suspend fun setNativeDrawerBlurEnabled(enabled: Boolean) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.NATIVE_DRAWER_BLUR_ENABLED] = enabled
        }
    }

    suspend fun setRealBlurEnabled(enabled: Boolean) {
        context.repixelDataStore.edit { prefs ->
            prefs[Keys.REAL_BLUR_ENABLED] = enabled
        }
    }

    companion object {
        const val MAX_DOCK_APPS = 4
        private const val DELIMITER = "|"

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
    }
}
