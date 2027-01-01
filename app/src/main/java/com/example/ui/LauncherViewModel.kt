package com.example.ui

import android.app.Application
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AuraSuggestionsManager
import com.example.data.IconDiskCache
import com.example.data.InstalledAppsRepository
import com.example.data.LauncherLayoutEngine
import com.example.data.LauncherPreferencesRepository
import com.example.data.ReiCategoryConfigCodec
import com.example.data.WallpaperBlurCache
import com.example.data.WallpaperBlurSnapshot
import com.example.model.AppIconSizeOption
import com.example.model.AppInfo
import com.example.model.AuraSettings
import com.example.model.AuraTimeBlock
import com.example.model.CellItem
import com.example.model.DebugFlags
import com.example.model.DragSource
import com.example.model.HomeGridSize
import com.example.model.HomeItemPlacement
import com.example.model.HomeNavigationState
import com.example.model.IconBevelStrength
import com.example.model.IconShape
import com.example.model.InitialSetupState
import com.example.model.InvocationHaloStyle
import com.example.model.LauncherMode
import com.example.model.LauncherUiState
import com.example.model.ProcessedAppIcon
import com.example.model.ReiCategoryRule
import com.example.model.ReiCategoryShapesConfig
import com.example.model.SearchSpherePosition
import com.example.model.ThemeMode
import com.example.model.WidgetPlacement
import com.example.model.WidgetResizeBounds
import com.example.search.RecentShortcutEntry
import com.example.search.SearchHistoryEntry
import com.example.ui.util.AppDebugLog
import com.example.ui.util.UnclippedAppIconLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger

class LauncherViewModel(
    application: Application,
) : AndroidViewModel(application) {

    private val appsRepository = InstalledAppsRepository(application)
    private val preferencesRepository = LauncherPreferencesRepository(application)
    private val wallpaperBlurCache = WallpaperBlurCache(application)
    internal val auraSuggestionsManager = AuraSuggestionsManager(application)
    private val auraTimeBlockFlow = MutableStateFlow(auraSuggestionsManager.currentTimeBlock())

    private val _initialSetupState = MutableStateFlow(
        if (IconDiskCache.hasWarmCache(application)) {
            InitialSetupState.Completed
        } else {
            InitialSetupState(
                isVisible = true,
                progress = 0f,
                processedCount = 0,
                totalCount = 0,
            )
        }
    )
    val initialSetupState: StateFlow<InitialSetupState> = _initialSetupState.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val initialWarmupDispatcher = Dispatchers.Default.limitedParallelism(4)

    private val realBlurEnabledFlow = MutableStateFlow(false)
    private val hasBlurWallpaperFlow = MutableStateFlow(wallpaperBlurCache.hasSavedBlurWallpaper())
    private var colorSignatureProvider: () -> String? = {
        WallpaperBlurCache.computeWallpaperColorSignature(application)
    }
    private var lastPromptedSignature: String? = null

    val useBlurredSurfaces: StateFlow<Boolean> = combine(
        realBlurEnabledFlow,
        hasBlurWallpaperFlow,
    ) { enabled, hasFile ->
        enabled && hasFile
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = false,
    )

    private val uiBlurPrefs = application.getSharedPreferences(UI_BLUR_PREFS_NAME, Context.MODE_PRIVATE)
    private val _blurGlobalWallpaperInDrawerMode = MutableStateFlow(
        uiBlurPrefs.getBoolean(KEY_BLUR_GLOBAL_WALLPAPER_IN_DRAWER_MODE, false)
    )
    val blurGlobalWallpaperInDrawerMode: StateFlow<Boolean> =
        _blurGlobalWallpaperInDrawerMode.asStateFlow()

    private val _useOwnWallpaperWithoutSystemZoom = MutableStateFlow(
        uiBlurPrefs.getBoolean(KEY_USE_OWN_WALLPAPER_WITHOUT_SYSTEM_ZOOM, false)
    )
    val useOwnWallpaperWithoutSystemZoom: StateFlow<Boolean> =
        _useOwnWallpaperWithoutSystemZoom.asStateFlow()

    val wallpaperBlurState: StateFlow<WallpaperBlurSnapshot> = wallpaperBlurCache.snapshot

    fun setBlurGlobalWallpaperInDrawerMode(enabled: Boolean) {
        if (_blurGlobalWallpaperInDrawerMode.value == enabled) return
        _blurGlobalWallpaperInDrawerMode.value = enabled
        uiBlurPrefs.edit()
            .putBoolean(KEY_BLUR_GLOBAL_WALLPAPER_IN_DRAWER_MODE, enabled)
            .apply()
    }

    fun hasCachedOwnWallpaper(): Boolean = wallpaperBlurCache.hasCachedSharpBitmap

    fun setUseOwnWallpaperWithoutSystemZoom(enabled: Boolean) {
        if (_useOwnWallpaperWithoutSystemZoom.value == enabled) return
        _useOwnWallpaperWithoutSystemZoom.value = enabled
        uiBlurPrefs.edit()
            .putBoolean(KEY_USE_OWN_WALLPAPER_WITHOUT_SYSTEM_ZOOM, enabled)
            .apply()
        if (enabled) {
            wallpaperBlurCache.preloadSharpWallpaperIfCachedOnDisk()
        }
        viewModelScope.launch {
            wallpaperBlurCache.refreshIfNeeded(
                realBlurEnabled = realBlurEnabledFlow.value,
                loadSharpWallpaper = enabled,
                force = !enabled,
            )
        }
    }

    private val uiShapePrefs = application.getSharedPreferences(UI_SHAPE_PREFS_NAME, Context.MODE_PRIVATE)
    private val _globalIconShape = MutableStateFlow(loadSavedReiBaseShape())
    val globalIconShape: StateFlow<IconShape> = _globalIconShape.asStateFlow()

    private val _isReiEnabled = MutableStateFlow(
        uiShapePrefs.getBoolean(KEY_REI_ENABLED, true)
    )
    val isReiEnabled: StateFlow<Boolean> = _isReiEnabled.asStateFlow()

    private val _reiSeed = MutableStateFlow(loadOrInitReiSeed())
    val reiSeed: StateFlow<Long> = _reiSeed.asStateFlow()

    private val _reiBaseShapeProbability = MutableStateFlow(
        uiShapePrefs.getInt(KEY_REI_BASE_SHAPE_PROBABILITY, DEFAULT_REI_BASE_SHAPE_PROBABILITY)
            .coerceIn(0, 100)
    )
    val reiBaseShapeProbability: StateFlow<Int> = _reiBaseShapeProbability.asStateFlow()

    val reiBaseShape: StateFlow<IconShape> = _globalIconShape.asStateFlow()

    private val _reiManuallyDisabledAccentShapes = MutableStateFlow(
        loadSavedReiManuallyDisabledAccentShapes(baseShape = _globalIconShape.value)
    )

    private val _reiEnabledAccentShapes = MutableStateFlow(
        resolveReiEnabledAccentShapes(
            baseShape = _globalIconShape.value,
            manuallyDisabled = _reiManuallyDisabledAccentShapes.value,
        )
    )
    val reiEnabledAccentShapes: StateFlow<Set<IconShape>> = _reiEnabledAccentShapes.asStateFlow()

    private val _reiCategoryShapesConfig = MutableStateFlow(
        ReiCategoryConfigCodec.decode(
            uiShapePrefs.getString(KEY_REI_CATEGORY_SHAPES_CONFIG, null)
        )
    )
    val reiCategoryShapesConfig: StateFlow<ReiCategoryShapesConfig> =
        _reiCategoryShapesConfig.asStateFlow()

    private val _reiCategoryShapesEnabled = MutableStateFlow(
        uiShapePrefs.getBoolean(KEY_REI_CATEGORY_SHAPES_ENABLED, false) &&
            _reiCategoryShapesConfig.value.hasAnyEnabledRule
    )
    val reiCategoryShapesEnabled: StateFlow<Boolean> = _reiCategoryShapesEnabled.asStateFlow()

    private val _reiShapePhysicsEnabled = MutableStateFlow(
        uiShapePrefs.getBoolean(KEY_REI_SHAPE_PHYSICS_ENABLED, false)
    )
    val reiShapePhysicsEnabled: StateFlow<Boolean> = _reiShapePhysicsEnabled.asStateFlow()

    private val _debugFlags = MutableStateFlow(
        DebugFlags(
            optimizedDrawerOpacity = DebugFlags.normalizeOptimizedDrawerOpacity(
                uiShapePrefs.getFloat(
                    KEY_DEBUG_OPTIMIZED_DRAWER_OPACITY,
                    DebugFlags.DEFAULT_OPTIMIZED_DRAWER_OPACITY,
                )
            ),
            experimentalWidgetsEnabled = uiShapePrefs.getBoolean(
                KEY_DEBUG_EXPERIMENTAL_WIDGETS,
                DebugFlags.DEFAULT_EXPERIMENTAL_WIDGETS_ENABLED,
            ),
            newContextualMenuEnabled = uiShapePrefs.getBoolean(
                KEY_DEBUG_NEW_CONTEXTUAL_MENU,
                DebugFlags.DEFAULT_NEW_CONTEXTUAL_MENU_ENABLED,
            ),
            iconDarkBevelOpacity = DebugFlags.normalizeIconDarkBevelOpacity(
                uiShapePrefs.getFloat(
                    KEY_DEBUG_ICON_DARK_BEVEL_OPACITY,
                    DebugFlags.DEFAULT_ICON_DARK_BEVEL_OPACITY,
                )
            ),
            fuzzySearchEnabled = uiShapePrefs.getBoolean(
                KEY_DEBUG_FUZZY_SEARCH_ENABLED,
                DebugFlags.DEFAULT_FUZZY_SEARCH_ENABLED,
            ),
            fuzzyMinQueryLength = DebugFlags.normalizeFuzzyMinQueryLength(
                uiShapePrefs.getInt(
                    KEY_DEBUG_FUZZY_MIN_QUERY_LENGTH,
                    DebugFlags.DEFAULT_FUZZY_MIN_QUERY_LENGTH,
                )
            ),
            fuzzyMaxEdits = DebugFlags.normalizeFuzzyMaxEdits(
                uiShapePrefs.getInt(
                    KEY_DEBUG_FUZZY_MAX_EDITS,
                    DebugFlags.DEFAULT_FUZZY_MAX_EDITS,
                )
            ),
            ownWallpaperResumeScale = DebugFlags.normalizeOwnWallpaperResumeScale(
                uiShapePrefs.getFloat(
                    KEY_DEBUG_OWN_WALLPAPER_RESUME_SCALE,
                    DebugFlags.DEFAULT_OWN_WALLPAPER_RESUME_SCALE,
                )
            ),
            usePixelSystemPalette = uiShapePrefs.getBoolean(
                KEY_DEBUG_USE_PIXEL_SYSTEM_PALETTE,
                DebugFlags.DEFAULT_USE_PIXEL_SYSTEM_PALETTE,
            ),
        )
    )
    val debugFlags: StateFlow<DebugFlags> = _debugFlags.asStateFlow()

    private val _orphanedWidgetIds = MutableSharedFlow<Int>(extraBufferCapacity = 32)
    val orphanedWidgetIds: SharedFlow<Int> = _orphanedWidgetIds.asSharedFlow()

    // Tracks host-allocated appWidgetIds reported by RepixelWidgetHost (null before host init or API < 26)
    private val allocatedWidgetIdsFlow = MutableStateFlow<Set<Int>?>(null)
    private val boundProviderCache = ConcurrentHashMap<Int, AppWidgetProviderInfo>()
    private val knownUnboundWidgetIds: MutableSet<Int> = ConcurrentHashMap.newKeySet()

    fun syncAllocatedWidgetIds(allocatedIds: Set<Int>?) {
        if (allocatedIds != null) {
            boundProviderCache.keys.removeAll { it !in allocatedIds }
            knownUnboundWidgetIds.removeAll { it in allocatedIds }
        }
        allocatedWidgetIdsFlow.value = allocatedIds
    }

    private val _customIconShapes = MutableStateFlow(loadSavedCustomIconShapes())
    val customIconShapes: StateFlow<Map<String, IconShape>> = _customIconShapes.asStateFlow()

    private val _reiCustomShapes = MutableStateFlow(loadSavedReiCustomIconShapes())
    val reiCustomShapes: StateFlow<Map<String, IconShape>> = _reiCustomShapes.asStateFlow()

    fun setReiEnabled(enabled: Boolean) {
        if (enabled && !uiState.value.enhancedIconsEnabled) return
        if (_isReiEnabled.value == enabled) return
        _isReiEnabled.value = enabled
        uiShapePrefs.edit()
            .putBoolean(KEY_REI_ENABLED, enabled)
            .apply()
    }

    fun shuffleReiSeed() {
        val previous = _reiSeed.value
        var next = kotlin.random.Random.nextLong()
        while (next == 0L || next == previous) {
            next = kotlin.random.Random.nextLong()
        }
        _reiSeed.value = next
        uiShapePrefs.edit()
            .putLong(KEY_REI_SEED, next)
            .apply()
    }

    fun setReiCategoryShapesEnabled(enabled: Boolean) {
        val currentConfig = _reiCategoryShapesConfig.value
        val needsRuleRestore = enabled && !currentConfig.hasAnyEnabledRule
        if (_reiCategoryShapesEnabled.value == enabled && !needsRuleRestore) return
        val editor = uiShapePrefs.edit()
        if (needsRuleRestore) {
            val restoredConfig = ReiCategoryShapesConfig(
                rules = currentConfig.rules.map { it.copy(enabled = true) },
            )
            _reiCategoryShapesConfig.value = restoredConfig
            editor.putString(
                KEY_REI_CATEGORY_SHAPES_CONFIG,
                ReiCategoryConfigCodec.encode(restoredConfig),
            )
        }
        _reiCategoryShapesEnabled.value = enabled
        editor.putBoolean(KEY_REI_CATEGORY_SHAPES_ENABLED, enabled).apply()
    }

    fun setReiCategoryRuleEnabled(ruleId: String, enabled: Boolean) {
        val currentRules = _reiCategoryShapesConfig.value.rules
        val target = currentRules.firstOrNull { it.id == ruleId } ?: return
        if (target.enabled == enabled && (!enabled || _reiCategoryShapesEnabled.value)) return
        val nextConfig = ReiCategoryShapesConfig(
            rules = currentRules.map { rule ->
                if (rule.id == ruleId) rule.copy(enabled = enabled) else rule
            },
        )
        _reiCategoryShapesConfig.value = nextConfig
        val editor = uiShapePrefs.edit()
            .putString(KEY_REI_CATEGORY_SHAPES_CONFIG, ReiCategoryConfigCodec.encode(nextConfig))
        val nextMasterEnabled = when {
            !nextConfig.hasAnyEnabledRule -> false
            enabled && !_reiCategoryShapesEnabled.value -> true
            else -> _reiCategoryShapesEnabled.value
        }
        if (_reiCategoryShapesEnabled.value != nextMasterEnabled) {
            _reiCategoryShapesEnabled.value = nextMasterEnabled
            editor.putBoolean(KEY_REI_CATEGORY_SHAPES_ENABLED, nextMasterEnabled)
        }
        editor.apply()
    }

    fun saveReiCategoryRule(rule: ReiCategoryRule) {
        val sanitizedName = rule.name.trim()
        if (!rule.isBuiltIn && sanitizedName.isEmpty()) return
        val normalizedRule = rule.copy(
            name = if (rule.isBuiltIn) "" else sanitizedName,
            includedComponentKeys = rule.includedComponentKeys.filterTo(LinkedHashSet()) { it.isNotBlank() },
            excludedComponentKeys = rule.excludedComponentKeys.filterTo(LinkedHashSet()) {
                it.isNotBlank() && it !in rule.includedComponentKeys
            },
        )
        val currentRules = _reiCategoryShapesConfig.value.rules
        val existingIndex = currentRules.indexOfFirst { it.id == normalizedRule.id }
        val previousRule = if (existingIndex >= 0) currentRules[existingIndex] else null
        val newlyIncluded = normalizedRule.includedComponentKeys
        val updatedRules = currentRules.map { existing ->
            if (existing.id == normalizedRule.id) {
                normalizedRule
            } else if (newlyIncluded.isNotEmpty()) {
                existing.copy(
                    includedComponentKeys = existing.includedComponentKeys - newlyIncluded,
                )
            } else {
                existing
            }
        }.let { list ->
            if (existingIndex >= 0) list else list + normalizedRule
        }
        val nextConfig = ReiCategoryShapesConfig(rules = updatedRules)
        _reiCategoryShapesConfig.value = nextConfig
        val editor = uiShapePrefs.edit()
            .putString(KEY_REI_CATEGORY_SHAPES_CONFIG, ReiCategoryConfigCodec.encode(nextConfig))
        val nextMasterEnabled = when {
            !nextConfig.hasAnyEnabledRule -> false
            normalizedRule.enabled && previousRule?.enabled == false && !_reiCategoryShapesEnabled.value -> true
            else -> _reiCategoryShapesEnabled.value
        }
        if (_reiCategoryShapesEnabled.value != nextMasterEnabled) {
            _reiCategoryShapesEnabled.value = nextMasterEnabled
            editor.putBoolean(KEY_REI_CATEGORY_SHAPES_ENABLED, nextMasterEnabled)
        }
        editor.apply()
    }

    fun deleteReiCategoryRule(ruleId: String) {
        val currentRules = _reiCategoryShapesConfig.value.rules
        val target = currentRules.firstOrNull { it.id == ruleId } ?: return
        if (target.isBuiltIn) return
        val nextConfig = ReiCategoryShapesConfig(
            rules = currentRules.filterNot { it.id == ruleId },
        )
        _reiCategoryShapesConfig.value = nextConfig
        val editor = uiShapePrefs.edit()
            .putString(KEY_REI_CATEGORY_SHAPES_CONFIG, ReiCategoryConfigCodec.encode(nextConfig))
        if (!nextConfig.hasAnyEnabledRule && _reiCategoryShapesEnabled.value) {
            _reiCategoryShapesEnabled.value = false
            editor.putBoolean(KEY_REI_CATEGORY_SHAPES_ENABLED, false)
        }
        editor.apply()
    }

    fun setReiShapePhysicsEnabled(enabled: Boolean) {
        if (_reiShapePhysicsEnabled.value == enabled) return
        _reiShapePhysicsEnabled.value = enabled
        uiShapePrefs.edit()
            .putBoolean(KEY_REI_SHAPE_PHYSICS_ENABLED, enabled)
            .apply()
    }

    fun setReiBaseShapeProbability(probability: Int) {
        val clamped = probability.coerceIn(0, 100)
        if (_reiBaseShapeProbability.value == clamped) return
        _reiBaseShapeProbability.value = clamped
        uiShapePrefs.edit()
            .putInt(KEY_REI_BASE_SHAPE_PROBABILITY, clamped)
            .apply()
    }

    fun setOptimizedDrawerOpacity(opacity: Float) {
        val normalized = DebugFlags.normalizeOptimizedDrawerOpacity(opacity)
        if (_debugFlags.value.optimizedDrawerOpacity == normalized) return
        _debugFlags.value = _debugFlags.value.copy(optimizedDrawerOpacity = normalized)
        uiShapePrefs.edit()
            .putFloat(KEY_DEBUG_OPTIMIZED_DRAWER_OPACITY, normalized)
            .apply()
    }

    fun setExperimentalWidgetsEnabled(enabled: Boolean) {
        if (_debugFlags.value.experimentalWidgetsEnabled == enabled) return
        _debugFlags.value = _debugFlags.value.copy(experimentalWidgetsEnabled = enabled)
        uiShapePrefs.edit()
            .putBoolean(KEY_DEBUG_EXPERIMENTAL_WIDGETS, enabled)
            .apply()
    }

    fun setNewContextualMenuEnabled(enabled: Boolean) {
        if (_debugFlags.value.newContextualMenuEnabled == enabled) return
        _debugFlags.value = _debugFlags.value.copy(newContextualMenuEnabled = enabled)
        uiShapePrefs.edit()
            .putBoolean(KEY_DEBUG_NEW_CONTEXTUAL_MENU, enabled)
            .apply()
    }

    fun setIconDarkBevelOpacity(opacity: Float) {
        val normalized = DebugFlags.normalizeIconDarkBevelOpacity(opacity)
        if (_debugFlags.value.iconDarkBevelOpacity == normalized) return
        _debugFlags.value = _debugFlags.value.copy(iconDarkBevelOpacity = normalized)
        uiShapePrefs.edit()
            .putFloat(KEY_DEBUG_ICON_DARK_BEVEL_OPACITY, normalized)
            .apply()
    }

    fun setFuzzySearchEnabled(enabled: Boolean) {
        if (_debugFlags.value.fuzzySearchEnabled == enabled) return
        _debugFlags.value = _debugFlags.value.copy(fuzzySearchEnabled = enabled)
        uiShapePrefs.edit()
            .putBoolean(KEY_DEBUG_FUZZY_SEARCH_ENABLED, enabled)
            .apply()
    }

    fun setFuzzyMinQueryLength(minLength: Int) {
        val normalized = DebugFlags.normalizeFuzzyMinQueryLength(minLength)
        if (_debugFlags.value.fuzzyMinQueryLength == normalized) return
        _debugFlags.value = _debugFlags.value.copy(fuzzyMinQueryLength = normalized)
        uiShapePrefs.edit()
            .putInt(KEY_DEBUG_FUZZY_MIN_QUERY_LENGTH, normalized)
            .apply()
    }

    fun setFuzzyMaxEdits(maxEdits: Int) {
        val normalized = DebugFlags.normalizeFuzzyMaxEdits(maxEdits)
        if (_debugFlags.value.fuzzyMaxEdits == normalized) return
        _debugFlags.value = _debugFlags.value.copy(fuzzyMaxEdits = normalized)
        uiShapePrefs.edit()
            .putInt(KEY_DEBUG_FUZZY_MAX_EDITS, normalized)
            .apply()
    }

    fun setOwnWallpaperResumeScale(scale: Float) {
        val normalized = DebugFlags.normalizeOwnWallpaperResumeScale(scale)
        if (_debugFlags.value.ownWallpaperResumeScale == normalized) return
        _debugFlags.value = _debugFlags.value.copy(ownWallpaperResumeScale = normalized)
        uiShapePrefs.edit()
            .putFloat(KEY_DEBUG_OWN_WALLPAPER_RESUME_SCALE, normalized)
            .apply()
    }

    fun setUsePixelSystemPalette(enabled: Boolean) {
        if (_debugFlags.value.usePixelSystemPalette == enabled) return
        _debugFlags.value = _debugFlags.value.copy(usePixelSystemPalette = enabled)
        uiShapePrefs.edit()
            .putBoolean(KEY_DEBUG_USE_PIXEL_SYSTEM_PALETTE, enabled)
            .apply()
    }

    fun setReiBaseShape(newBaseShape: IconShape) {
        val oldBaseShape = _globalIconShape.value
        if (oldBaseShape == newBaseShape) return

        val currentDisabled = _reiManuallyDisabledAccentShapes.value
        val candidateAccents = IconShape.entries.filterTo(LinkedHashSet()) { shape ->
            shape != newBaseShape && shape !in currentDisabled
        }
        val (updatedDisabled, updatedAccents) = if (candidateAccents.isEmpty()) {
            // Preserve the invariant of at least 1 active accent shape (2 total shapes)
            // when every non-base shape was previously disabled.
            (currentDisabled - oldBaseShape) to linkedSetOf(oldBaseShape)
        } else {
            currentDisabled to candidateAccents
        }
        _globalIconShape.value = newBaseShape
        _reiManuallyDisabledAccentShapes.value = updatedDisabled
        _reiEnabledAccentShapes.value = updatedAccents
        uiShapePrefs.edit()
            .putString(KEY_REI_BASE_SHAPE, newBaseShape.name)
            .putStringSet(KEY_REI_ENABLED_ACCENT_SHAPES, updatedAccents.map { it.name }.toSet())
            .putStringSet(
                KEY_REI_MANUALLY_DISABLED_ACCENT_SHAPES,
                updatedDisabled.map { it.name }.toSet(),
            )
            .apply()
    }

    fun toggleReiAccentShape(shape: IconShape) {
        val currentBase = _globalIconShape.value
        if (shape == currentBase) return
        val currentAccents = _reiEnabledAccentShapes.value - currentBase
        val updatedDisabled = if (shape in currentAccents) {
            // Always keep at least 1 accent shape (2 total shapes: base + >=1 accent).
            if (currentAccents.size <= 1) return
            _reiManuallyDisabledAccentShapes.value + shape
        } else {
            _reiManuallyDisabledAccentShapes.value - shape
        }
        val updatedAccents = resolveReiEnabledAccentShapes(
            baseShape = currentBase,
            manuallyDisabled = updatedDisabled,
        )
        _reiManuallyDisabledAccentShapes.value = updatedDisabled
        _reiEnabledAccentShapes.value = updatedAccents
        uiShapePrefs.edit()
            .putStringSet(KEY_REI_ENABLED_ACCENT_SHAPES, updatedAccents.map { it.name }.toSet())
            .putStringSet(
                KEY_REI_MANUALLY_DISABLED_ACCENT_SHAPES,
                updatedDisabled.map { it.name }.toSet(),
            )
            .apply()
    }

    fun setCustomIconShape(componentKey: String, shape: IconShape) {
        if (componentKey.isBlank()) return
        if (_isReiEnabled.value) {
            setReiCustomIconShape(componentKey, shape)
            return
        }
        if (shape == _globalIconShape.value) {
            resetNormalCustomIconShape(componentKey)
            return
        }
        val current = _customIconShapes.value
        if (current[componentKey] == shape) return
        val updated = current.toMutableMap().apply {
            put(componentKey, shape)
        }
        _customIconShapes.value = updated
        uiShapePrefs.edit()
            .putString(KEY_CUSTOM_SHAPE_PREFIX + componentKey, shape.name)
            .apply()
    }

    fun resetCustomIconShape(componentKey: String) {
        if (componentKey.isBlank()) return
        if (_isReiEnabled.value) {
            resetReiCustomIconShape(componentKey)
        } else {
            resetNormalCustomIconShape(componentKey)
        }
    }

    fun resetAllCustomIconShapes() {
        val hasReiCustom = _reiCustomShapes.value.isNotEmpty()
        val hasNormalCustom = _customIconShapes.value.isNotEmpty()
        if (!hasReiCustom && !hasNormalCustom) return

        if (hasReiCustom) {
            _reiCustomShapes.value = emptyMap()
        }
        if (hasNormalCustom) {
            _customIconShapes.value = emptyMap()
        }
        uiShapePrefs.edit().apply {
            uiShapePrefs.all.keys.forEach { key ->
                if (key.startsWith(KEY_REI_CUSTOM_SHAPE_PREFIX) ||
                    key.startsWith(KEY_CUSTOM_SHAPE_PREFIX)
                ) {
                    remove(key)
                }
            }
        }.apply()
    }

    private fun setReiCustomIconShape(key: String, shape: IconShape) {
        val current = _reiCustomShapes.value
        if (current[key] == shape) return
        val updated = current.toMutableMap().apply {
            put(key, shape)
        }
        _reiCustomShapes.value = updated
        uiShapePrefs.edit()
            .putString(KEY_REI_CUSTOM_SHAPE_PREFIX + key, shape.name)
            .apply()
    }

    private fun resetReiCustomIconShape(key: String) {
        val current = _reiCustomShapes.value
        val packagePrefix = key.substringBefore('/', missingDelimiterValue = "")
        val removedKeys = buildList {
            if (current.containsKey(key)) add(key)
            if (packagePrefix.isNotEmpty() && current.containsKey(packagePrefix)) add(packagePrefix)
        }
        if (removedKeys.isEmpty()) return
        val updated = current.toMutableMap().apply {
            removedKeys.forEach { remove(it) }
        }
        _reiCustomShapes.value = updated
        uiShapePrefs.edit().apply {
            removedKeys.forEach { remove(KEY_REI_CUSTOM_SHAPE_PREFIX + it) }
        }.apply()
    }

    private fun resetNormalCustomIconShape(key: String) {
        val current = _customIconShapes.value
        val packagePrefix = key.substringBefore('/', missingDelimiterValue = "")
        val removedKeys = buildList {
            if (current.containsKey(key)) add(key)
            if (packagePrefix.isNotEmpty() && current.containsKey(packagePrefix)) add(packagePrefix)
        }
        if (removedKeys.isEmpty()) return
        val updated = current.toMutableMap().apply {
            removedKeys.forEach { remove(it) }
        }
        _customIconShapes.value = updated
        uiShapePrefs.edit().apply {
            removedKeys.forEach { remove(KEY_CUSTOM_SHAPE_PREFIX + it) }
        }.apply()
    }

    private fun loadOrInitReiSeed(): Long {
        if (uiShapePrefs.contains(KEY_REI_SEED)) {
            val saved = uiShapePrefs.getLong(KEY_REI_SEED, 0L)
            if (saved != 0L) return saved
        }
        val generated = kotlin.random.Random.nextLong().let { seed ->
            if (seed == 0L) DEFAULT_REI_SEED else seed
        }
        uiShapePrefs.edit()
            .putLong(KEY_REI_SEED, generated)
            .apply()
        return generated
    }

    private fun loadSavedCustomIconShapes(): Map<String, IconShape> {
        val result = LinkedHashMap<String, IconShape>()
        uiShapePrefs.all.forEach { (key, value) ->
            if (key.startsWith(KEY_CUSTOM_SHAPE_PREFIX) && value is String) {
                val componentKey = key.removePrefix(KEY_CUSTOM_SHAPE_PREFIX)
                val parsed = IconShape.fromPersistedName(value)
                if (componentKey.isNotEmpty() && parsed != _globalIconShape.value) {
                    result[componentKey] = parsed
                }
            }
        }
        return result
    }

    private fun loadSavedReiCustomIconShapes(): Map<String, IconShape> {
        val result = LinkedHashMap<String, IconShape>()
        uiShapePrefs.all.forEach { (key, value) ->
            if (key.startsWith(KEY_REI_CUSTOM_SHAPE_PREFIX) && value is String) {
                val componentKey = key.removePrefix(KEY_REI_CUSTOM_SHAPE_PREFIX)
                val parsed = IconShape.fromPersistedName(value)
                if (componentKey.isNotEmpty()) {
                    result[componentKey] = parsed
                }
            }
        }
        return result
    }

    private fun loadSavedReiBaseShape(): IconShape {
        val savedName = uiShapePrefs.getString(KEY_REI_BASE_SHAPE, null)
        return IconShape.fromPersistedName(savedName)
    }

    private fun loadSavedReiManuallyDisabledAccentShapes(baseShape: IconShape): Set<IconShape> {
        if (uiShapePrefs.contains(KEY_REI_MANUALLY_DISABLED_ACCENT_SHAPES)) {
            val savedNames = uiShapePrefs
                .getStringSet(KEY_REI_MANUALLY_DISABLED_ACCENT_SHAPES, null)
                .orEmpty()
            return savedNames
                .mapNotNull { raw -> IconShape.entries.firstOrNull { it.name == raw } }
                .toCollection(LinkedHashSet())
        }
        val legacyEnabledNames = when {
            uiShapePrefs.contains(KEY_REI_ENABLED_ACCENT_SHAPES) ->
                uiShapePrefs.getStringSet(KEY_REI_ENABLED_ACCENT_SHAPES, null).orEmpty()
            uiShapePrefs.contains(KEY_REI_ENABLED_SHAPES) ->
                uiShapePrefs.getStringSet(KEY_REI_ENABLED_SHAPES, null).orEmpty()
            else -> return IconShape.DEFAULT_REI_DISABLED_ACCENT_SHAPES
        }
        val parsedEnabled = legacyEnabledNames
            .mapNotNull { raw -> IconShape.entries.firstOrNull { it.name == raw } }
            .filterTo(LinkedHashSet()) { it != baseShape }
        if (parsedEnabled.isEmpty()) return IconShape.DEFAULT_REI_DISABLED_ACCENT_SHAPES
        return IconShape.entries.filterTo(LinkedHashSet()) { shape ->
            shape != baseShape && shape !in parsedEnabled
        }
    }

    private fun resolveReiEnabledAccentShapes(
        baseShape: IconShape,
        manuallyDisabled: Set<IconShape>,
    ): Set<IconShape> {
        val enabled = IconShape.entries.filterTo(LinkedHashSet()) { shape ->
            shape != baseShape && shape !in manuallyDisabled
        }
        return enabled.ifEmpty {
            IconShape.entries.filterTo(LinkedHashSet()) { it != baseShape }
        }
    }

    private val allAppsFlow = MutableStateFlow<List<AppInfo>>(emptyList())
    private val defaultDockAppsFlow = MutableStateFlow<List<AppInfo>>(emptyList())
    private val isLoadingFlow = MutableStateFlow(true)
    private val searchQueryFlow = MutableStateFlow("")
    private val isDrawerOpenFlow = MutableStateFlow(false)
    private val isSettingsOpenFlow = MutableStateFlow(false)
    private val isCapturingBlurWallpaperFlow = MutableStateFlow(false)
    private val isDefaultLauncherFlow = MutableStateFlow(false)
    private val selectedAppForMenuFlow = MutableStateFlow<AppInfo?>(null)
    private val pagerResetTriggerFlow = MutableStateFlow(0)
    private val homeNavigationStateFlow = MutableStateFlow(HomeNavigationState.Home)
    private val explicitEmptyPagesFlow = MutableStateFlow<Set<Int>>(emptySet())
    private val pendingHomePlacementsFlow =
        MutableStateFlow<Pair<LauncherMode, List<HomeItemPlacement>>?>(null)
    private val pendingWidgetPlacementsFlow =
        MutableStateFlow<Pair<LauncherMode, List<WidgetPlacement>>?>(null)

    private data class NavigationFlags(
        val isDrawerOpen: Boolean,
        val isSettingsOpen: Boolean,
        val isCapturingBlurWallpaper: Boolean,
        val isDefaultLauncher: Boolean,
        val selectedAppForMenu: AppInfo?,
        val pagerResetTrigger: Int,
        val homeNavigationState: HomeNavigationState,
        val explicitEmptyPages: Set<Int>,
        val hasBlurWallpaper: Boolean,
    )

    private data class PreferencesSnapshot(
        val mode: LauncherMode,
        val gridSize: HomeGridSize,
        val iconSizeOption: AppIconSizeOption,
        val showHomeAppLabels: Boolean,
        val showDrawerAppLabels: Boolean,
        val enhancedIconsEnabled: Boolean,
        val themedIconsEnabled: Boolean,
        val iconBevelEnabled: Boolean,
        val iconBevelStrength: IconBevelStrength,
        val iconBevelSoftGlowEnabled: Boolean,
        val showDockBackground: Boolean,
        val searchSpherePosition: SearchSpherePosition,
        val hapticsEnabled: Boolean,
        val pixelEdgeEnabled: Boolean,
        val themeMode: ThemeMode,
        val dynamicColorEnabled: Boolean,
        val savedDockSlots: List<String?>?,
        val homeItems: List<HomeItemPlacement>,
        val homeOnlyItems: List<HomeItemPlacement>?,
        val defaultHomePage: Int,
        val autoArrangeHomeOnly: Boolean,
        val invocationHaloEnabled: Boolean,
        val invocationHaloStyle: InvocationHaloStyle,
        val realBlurEnabled: Boolean,
        val isBlurWallpaperOutdated: Boolean,
        val showHomeBlurPrompt: Boolean,
        val auraSettings: AuraSettings,
        val contextMenuShortcutsExpanded: Boolean,
        val contextMenuHighLuminosity: Boolean,
        val dynamicIconsEnabled: Boolean,
    )

    private data class MiscUiPrefs(
        val isBlurWallpaperOutdated: Boolean,
        val showHomeBlurPrompt: Boolean,
        val contextMenuShortcutsExpanded: Boolean,
        val contextMenuHighLuminosity: Boolean,
        val dynamicIconsEnabled: Boolean,
    )

    private val navigationFlagsFlow = combine(
        isDrawerOpenFlow,
        isSettingsOpenFlow,
        isCapturingBlurWallpaperFlow,
        isDefaultLauncherFlow,
        combine(
            selectedAppForMenuFlow,
            pagerResetTriggerFlow,
            homeNavigationStateFlow,
            explicitEmptyPagesFlow,
            hasBlurWallpaperFlow,
        ) { selectedApp, pagerReset, navState, emptyPages, hasBlurFile ->
            listOf(selectedApp, pagerReset, navState, emptyPages, hasBlurFile)
        },
    ) { drawerOpen, settingsOpen, capturingBlur, defaultLauncher, extras ->
        @Suppress("UNCHECKED_CAST")
        NavigationFlags(
            isDrawerOpen = drawerOpen,
            isSettingsOpen = settingsOpen,
            isCapturingBlurWallpaper = capturingBlur,
            isDefaultLauncher = defaultLauncher,
            selectedAppForMenu = extras[0] as AppInfo?,
            pagerResetTrigger = extras[1] as Int,
            homeNavigationState = extras[2] as HomeNavigationState,
            explicitEmptyPages = extras[3] as Set<Int>,
            hasBlurWallpaper = extras[4] as Boolean,
        )
    }

    private val extraPrefsFlow = combine(
        preferencesRepository.pixelEdgeEnabled,
        preferencesRepository.themeMode,
        preferencesRepository.dynamicColorEnabled,
        preferencesRepository.invocationHaloEnabled,
        combine(
            preferencesRepository.invocationHaloStyle,
            preferencesRepository.realBlurEnabled,
        ) { haloStyle, realBlurEnabled ->
            haloStyle to realBlurEnabled
        },
    ) { pixelEdgeEnabled, themeMode, dynamicColorEnabled, haloEnabled, haloAndBlur ->
        listOf(
            pixelEdgeEnabled,
            themeMode,
            dynamicColorEnabled,
            haloEnabled,
            haloAndBlur.first,
            haloAndBlur.second,
        )
    }

    private val displayPrefsFlow = combine(
        preferencesRepository.launcherMode,
        preferencesRepository.homeGridSize,
        preferencesRepository.appIconSizeOption,
        combine(
            preferencesRepository.showHomeAppLabels,
            preferencesRepository.showDrawerAppLabels,
        ) { showHome, showDrawer ->
            showHome to showDrawer
        },
        combine(
            preferencesRepository.showDockBackground,
            preferencesRepository.searchSpherePosition,
            preferencesRepository.hapticsEnabled,
            combine(
                preferencesRepository.enhancedIconsEnabled,
                preferencesRepository.iconBevelStrength,
                preferencesRepository.iconBevelSoftGlowEnabled,
                preferencesRepository.themedIconsEnabled,
                preferencesRepository.iconBevelEnabled,
            ) { enhancedIconsEnabled, iconBevelStrength, iconBevelSoftGlowEnabled, themedIconsEnabled, iconBevelEnabled ->
                listOf(
                    enhancedIconsEnabled,
                    iconBevelStrength,
                    iconBevelSoftGlowEnabled,
                    themedIconsEnabled,
                    iconBevelEnabled,
                )
            },
        ) { showDockBackground, searchSpherePosition, hapticsEnabled, iconStyle ->
            listOf(
                showDockBackground,
                searchSpherePosition,
                hapticsEnabled,
                iconStyle[0],
                iconStyle[1],
                iconStyle[2],
                iconStyle[3],
                iconStyle[4],
            )
        },
    ) { mode, gridSize, iconSizeOption, labelPair, dockAndSearch ->
        listOf(
            mode,
            gridSize,
            iconSizeOption,
            labelPair.first,
            dockAndSearch[0],
            dockAndSearch[1],
            dockAndSearch[2],
            dockAndSearch[3],
            dockAndSearch[4],
            dockAndSearch[5],
            labelPair.second,
            dockAndSearch[6],
            dockAndSearch[7],
        )
    }

    private val layoutPrefsFlow = combine(
        preferencesRepository.dockSlots,
        preferencesRepository.homeItems,
        preferencesRepository.homeOnlyItems,
        preferencesRepository.defaultHomePage,
        preferencesRepository.autoArrangeHomeOnly,
    ) { savedDockSlots, homeItems, homeOnlyItems, defaultHomePage, autoArrangeHomeOnly ->
        listOf(savedDockSlots, homeItems, homeOnlyItems, defaultHomePage, autoArrangeHomeOnly)
    }

    private val blurStatusPrefsFlow = combine(
        preferencesRepository.isBlurWallpaperOutdated,
        preferencesRepository.showHomeBlurPrompt,
        preferencesRepository.contextMenuShortcutsExpanded,
        preferencesRepository.contextMenuHighLuminosity,
        preferencesRepository.dynamicIconsEnabled,
    ) { outdated, showPrompt, shortcutsExpanded, highLuminosity, dynamicIconsEnabled ->
        MiscUiPrefs(
            isBlurWallpaperOutdated = outdated,
            showHomeBlurPrompt = showPrompt,
            contextMenuShortcutsExpanded = shortcutsExpanded,
            contextMenuHighLuminosity = highLuminosity,
            dynamicIconsEnabled = dynamicIconsEnabled,
        )
    }

    @Suppress("UNCHECKED_CAST")
    private val preferencesSnapshotFlow = combine(
        displayPrefsFlow,
        extraPrefsFlow,
        layoutPrefsFlow,
        blurStatusPrefsFlow,
        preferencesRepository.auraSettings,
    ) { display, extra, layout, blurStatus, auraSettings ->
        PreferencesSnapshot(
            mode = display[0] as LauncherMode,
            gridSize = display[1] as HomeGridSize,
            iconSizeOption = display[2] as AppIconSizeOption,
            showHomeAppLabels = display[3] as Boolean,
            showDrawerAppLabels = display[10] as Boolean,
            enhancedIconsEnabled = display[7] as Boolean,
            themedIconsEnabled = display[11] as Boolean,
            iconBevelEnabled = display[12] as Boolean,
            iconBevelStrength = display[8] as IconBevelStrength,
            iconBevelSoftGlowEnabled = display[9] as Boolean,
            showDockBackground = display[4] as Boolean,
            searchSpherePosition = display[5] as SearchSpherePosition,
            hapticsEnabled = display[6] as Boolean,
            pixelEdgeEnabled = extra[0] as Boolean,
            themeMode = extra[1] as ThemeMode,
            dynamicColorEnabled = extra[2] as Boolean,
            savedDockSlots = layout[0] as List<String?>?,
            homeItems = layout[1] as List<HomeItemPlacement>,
            homeOnlyItems = layout[2] as List<HomeItemPlacement>?,
            defaultHomePage = layout[3] as Int,
            autoArrangeHomeOnly = layout[4] as Boolean,
            invocationHaloEnabled = extra[3] as Boolean,
            invocationHaloStyle = extra[4] as InvocationHaloStyle,
            realBlurEnabled = extra[5] as Boolean,
            isBlurWallpaperOutdated = blurStatus.isBlurWallpaperOutdated,
            showHomeBlurPrompt = blurStatus.showHomeBlurPrompt,
            auraSettings = auraSettings,
            contextMenuShortcutsExpanded = blurStatus.contextMenuShortcutsExpanded,
            contextMenuHighLuminosity = blurStatus.contextMenuHighLuminosity,
            dynamicIconsEnabled = blurStatus.dynamicIconsEnabled,
        )
    }

    private data class AuraRuntimeState(
        val usageVersion: Long,
        val totalTrackedLaunches: Int,
        val timeBlock: AuraTimeBlock,
        val usageAccessGranted: Boolean,
    )

    @Volatile
    private var latestAuraSettings: AuraSettings = AuraSettings()
    private var auraSystemUsageRefreshJob: Job? = null

    private val auraRuntimeStateFlow = combine(
        auraSuggestionsManager.usageVersion,
        auraSuggestionsManager.totalTrackedLaunches,
        auraTimeBlockFlow,
        auraSuggestionsManager.usageAccessGranted,
    ) { version, totalLaunches, timeBlock, usageAccessGranted ->
        AuraRuntimeState(
            usageVersion = version,
            totalTrackedLaunches = totalLaunches,
            timeBlock = timeBlock,
            usageAccessGranted = usageAccessGranted,
        )
    }

    private data class WidgetPrefsBundle(
        val homeWidgets: List<WidgetPlacement>,
        val homeOnlyWidgets: List<WidgetPlacement>,
        val experimentalWidgetsEnabled: Boolean,
        val allocatedWidgetIds: Set<Int>?,
    )

    private val widgetPrefsFlow = combine(
        preferencesRepository.homeWidgets,
        preferencesRepository.homeOnlyWidgets,
        pendingWidgetPlacementsFlow,
        _debugFlags,
        allocatedWidgetIdsFlow,
    ) { homeWidgets, homeOnlyWidgets, pendingWidgets, flags, allocatedIds ->
        val effectiveHomeWidgets = if (pendingWidgets?.first == LauncherMode.APP_DRAWER) {
            pendingWidgets.second
        } else {
            homeWidgets
        }
        val effectiveHomeOnlyWidgets = if (pendingWidgets?.first == LauncherMode.HOME_ONLY) {
            pendingWidgets.second
        } else {
            homeOnlyWidgets
        }
        WidgetPrefsBundle(
            homeWidgets = effectiveHomeWidgets,
            homeOnlyWidgets = effectiveHomeOnlyWidgets,
            experimentalWidgetsEnabled = flags.experimentalWidgetsEnabled,
            allocatedWidgetIds = allocatedIds,
        )
    }

    val uiState: StateFlow<LauncherUiState> = combine(
        allAppsFlow,
        defaultDockAppsFlow,
        isLoadingFlow,
        searchQueryFlow,
        preferencesSnapshotFlow,
        navigationFlagsFlow,
        pendingHomePlacementsFlow,
        auraRuntimeStateFlow,
        widgetPrefsFlow,
        preferencesRepository.recentSearchAppKeys,
        preferencesRepository.searchHistory,
        preferencesRepository.recentSearchShortcuts,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val allApps = values[0] as List<AppInfo>
        @Suppress("UNCHECKED_CAST")
        val defaultDockApps = values[1] as List<AppInfo>
        val isLoading = values[2] as Boolean
        val query = values[3] as String
        val prefs = values[4] as PreferencesSnapshot
        val nav = values[5] as NavigationFlags
        @Suppress("UNCHECKED_CAST")
        val pendingPlacements = values[6] as Pair<LauncherMode, List<HomeItemPlacement>>?
        val auraRuntime = values[7] as AuraRuntimeState
        val widgetPrefs = values[8] as WidgetPrefsBundle
        @Suppress("UNCHECKED_CAST")
        val recentSearchKeys = values[9] as List<String>
        @Suppress("UNCHECKED_CAST")
        val rawSearchHistory = values[10] as List<SearchHistoryEntry>
        @Suppress("UNCHECKED_CAST")
        val rawRecentShortcuts = values[11] as List<RecentShortcutEntry>
        val recentSearchApps = LauncherPreferencesRepository.resolveRecentSearchApps(
            savedKeys = recentSearchKeys,
            installedApps = allApps,
        )
        val searchHistory = LauncherPreferencesRepository.resolveSearchHistory(
            savedEntries = rawSearchHistory,
            installedApps = allApps,
        )
        val installedPackages = allApps.mapTo(HashSet(allApps.size)) { it.packageName }
        val recentSearchShortcuts = rawRecentShortcuts
            .filter { it.packageName in installedPackages }
            .take(LauncherPreferencesRepository.MAX_RECENT_SEARCH_SHORTCUTS)
        val auraTotalTrackedLaunches = auraRuntime.totalTrackedLaunches
        val auraTimeBlock = auraRuntime.timeBlock
        val auraUsageAccessGranted = auraRuntime.usageAccessGranted
        val auraSuggestedApps = if (prefs.auraSettings.isSmartTimeSuggestionsActive) {
            auraSuggestionsManager.computeSuggestedApps(
                installedApps = allApps,
                timeBlock = auraTimeBlock,
                includeSystemUsage = prefs.auraSettings.enhancedAccuracyEnabled && auraUsageAccessGranted,
            )
        } else {
            emptyList()
        }

        val filtered = if (query.isBlank()) {
            allApps
        } else {
            val trimmed = query.trim()
            allApps.filter { app ->
                app.label.contains(trimmed, ignoreCase = true)
            }
        }

        val dockSlots = resolveDockSlots(allApps, defaultDockApps, prefs.savedDockSlots)
        val dockApps = dockSlots.filterNotNull()
        val dockComponentKeys = dockApps.mapTo(mutableSetOf()) { it.componentKey }
        val effectiveRawHomeItems = if (pendingPlacements?.first == LauncherMode.APP_DRAWER) {
            pendingPlacements.second
        } else {
            prefs.homeItems
        }
        val effectiveRawHomeOnlyItems = if (pendingPlacements?.first == LauncherMode.HOME_ONLY) {
            pendingPlacements.second
        } else {
            prefs.homeOnlyItems
        }
        val experimentalWidgetsEnabled = widgetPrefs.experimentalWidgetsEnabled
        val resolvedHomeWidgets = if (experimentalWidgetsEnabled && widgetPrefs.homeWidgets.isNotEmpty()) {
            resolveWidgetCells(
                placements = widgetPrefs.homeWidgets,
                allApps = allApps,
                gridSize = prefs.gridSize,
                allocatedWidgetIds = widgetPrefs.allocatedWidgetIds,
            )
        } else {
            emptyList()
        }
        val resolvedHomeOnlyWidgets = if (experimentalWidgetsEnabled && widgetPrefs.homeOnlyWidgets.isNotEmpty()) {
            resolveWidgetCells(
                placements = widgetPrefs.homeOnlyWidgets,
                allApps = allApps,
                gridSize = prefs.gridSize,
                allocatedWidgetIds = widgetPrefs.allocatedWidgetIds,
            )
        } else {
            emptyList()
        }
        val homeWidgetBlockedCells = if (experimentalWidgetsEnabled && resolvedHomeWidgets.isNotEmpty()) {
            LauncherLayoutEngine.cellItemWidgetsOccupiedCells(resolvedHomeWidgets, prefs.gridSize)
        } else {
            emptySet()
        }
        val homeOnlyWidgetBlockedCells = if (experimentalWidgetsEnabled && resolvedHomeOnlyWidgets.isNotEmpty()) {
            LauncherLayoutEngine.cellItemWidgetsOccupiedCells(resolvedHomeOnlyWidgets, prefs.gridSize)
        } else {
            emptySet()
        }
        val resolvedHomeItems = LauncherLayoutEngine.resolveHomeItems(
            placements = effectiveRawHomeItems,
            allApps = allApps,
            gridSize = prefs.gridSize,
            blockedCells = homeWidgetBlockedCells,
        )
        val resolvedHomeOnlyItems = LauncherLayoutEngine.resolveHomeOnlyItems(
            savedPlacements = effectiveRawHomeOnlyItems,
            allApps = allApps,
            gridSize = prefs.gridSize,
            dockComponentKeys = dockComponentKeys,
            autoArrange = prefs.autoArrangeHomeOnly,
            blockedCells = homeOnlyWidgetBlockedCells,
        )

        val activePlacements = if (prefs.mode == LauncherMode.HOME_ONLY) {
            resolvedHomeOnlyItems.map { it.placement }
        } else {
            resolvedHomeItems.map { it.placement }
        }
        val activeWidgetPlacements = if (prefs.mode == LauncherMode.HOME_ONLY) {
            resolvedHomeOnlyWidgets.map { it.toPlacement() }
        } else {
            resolvedHomeWidgets.map { it.toPlacement() }
        }
        val effectiveEmptyPages = if (prefs.mode == LauncherMode.HOME_ONLY && prefs.autoArrangeHomeOnly) {
            emptySet()
        } else {
            nav.explicitEmptyPages
        }
        val activePageCount = LauncherLayoutEngine.resolveTotalPageCountWithWidgets(
            placements = activePlacements,
            widgets = activeWidgetPlacements,
            explicitEmptyPages = effectiveEmptyPages,
        )
        val clampedDefaultPage = prefs.defaultHomePage.coerceIn(0, activePageCount - 1)

        LauncherUiState(
            isLoading = isLoading,
            allApps = allApps,
            filteredApps = filtered,
            dockApps = dockApps,
            dockSlots = dockSlots,
            homeItems = resolvedHomeItems,
            homeOnlyItems = resolvedHomeOnlyItems,
            homeWidgets = resolvedHomeWidgets,
            homeOnlyWidgets = resolvedHomeOnlyWidgets,
            searchQuery = query,
            launcherMode = prefs.mode,
            homeGridSize = prefs.gridSize,
            appIconSizeOption = prefs.iconSizeOption,
            showHomeAppLabels = prefs.showHomeAppLabels,
            showDrawerAppLabels = prefs.showDrawerAppLabels,
            enhancedIconsEnabled = prefs.enhancedIconsEnabled,
            themedIconsEnabled = prefs.themedIconsEnabled,
            dynamicIconsEnabled = prefs.dynamicIconsEnabled,
            iconBevelEnabled = prefs.iconBevelEnabled,
            iconBevelStrength = prefs.iconBevelStrength,
            iconBevelSoftGlowEnabled = prefs.iconBevelSoftGlowEnabled,
            showDockBackground = prefs.showDockBackground,
            searchSpherePosition = prefs.searchSpherePosition,
            hapticsEnabled = prefs.hapticsEnabled,
            pixelEdgeEnabled = prefs.pixelEdgeEnabled,
            themeMode = prefs.themeMode,
            dynamicColorEnabled = prefs.dynamicColorEnabled,
            isDrawerOpen = nav.isDrawerOpen,
            isSettingsOpen = nav.isSettingsOpen,
            isCapturingBlurWallpaper = nav.isCapturingBlurWallpaper,
            isDefaultLauncher = nav.isDefaultLauncher,
            selectedAppForMenu = nav.selectedAppForMenu,
            pagerResetTrigger = nav.pagerResetTrigger,
            homeNavigationState = nav.homeNavigationState,
            defaultHomePage = clampedDefaultPage,
            explicitEmptyPages = effectiveEmptyPages,
            autoArrangeHomeOnly = prefs.autoArrangeHomeOnly,
            invocationHaloEnabled = prefs.invocationHaloEnabled,
            invocationHaloStyle = prefs.invocationHaloStyle,
            realBlurEnabled = prefs.realBlurEnabled,
            hasBlurWallpaper = nav.hasBlurWallpaper,
            isBlurWallpaperOutdated = prefs.isBlurWallpaperOutdated,
            showHomeBlurPrompt = prefs.showHomeBlurPrompt,
            auraSettings = prefs.auraSettings,
            auraSuggestedApps = auraSuggestedApps,
            auraTimeBlock = auraTimeBlock,
            auraTotalTrackedLaunches = auraTotalTrackedLaunches,
            auraUsageAccessGranted = auraUsageAccessGranted,
            contextMenuShortcutsExpanded = prefs.contextMenuShortcutsExpanded,
            contextMenuHighLuminosity = prefs.contextMenuHighLuminosity,
            recentSearchApps = recentSearchApps,
            searchHistory = searchHistory,
            recentSearchShortcuts = recentSearchShortcuts,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LauncherUiState(),
    )

    init {
        if (_useOwnWallpaperWithoutSystemZoom.value) {
            wallpaperBlurCache.preloadSharpWallpaperIfCachedOnDisk()
        }
        refreshInstalledApps()
        refreshDefaultLauncherStatus()
        viewModelScope.launch {
            preferencesRepository.auraSettings.collect { settings ->
                val previous = latestAuraSettings
                latestAuraSettings = settings
                val shouldUseSystem = settings.isSmartTimeSuggestionsActive && settings.enhancedAccuracyEnabled
                val wasUsingSystem = previous.isSmartTimeSuggestionsActive && previous.enhancedAccuracyEnabled
                if (shouldUseSystem || wasUsingSystem) {
                    refreshAuraSystemUsageAsync(settings)
                }
            }
        }
        viewModelScope.launch {
            preferencesRepository.realBlurEnabled.collect { enabled ->
                realBlurEnabledFlow.value = enabled
                wallpaperBlurCache.refreshIfNeeded(
                    realBlurEnabled = enabled,
                    loadSharpWallpaper = _useOwnWallpaperWithoutSystemZoom.value,
                    force = true,
                )
                if (enabled) {
                    evaluateWallpaperColorSignatureChange()
                }
            }
        }
        viewModelScope.launch {
            appsRepository.observePackageChangeEvents().collect { event ->
                refreshInstalledApps(changedPackageName = event.packageName)
                refreshDefaultLauncherStatus()
            }
        }
        viewModelScope.launch {
            wallpaperBlurCache.snapshot.collect { snap ->
                hasBlurWallpaperFlow.value = snap.hasBlurWallpaper
            }
        }
        viewModelScope.launch {
            preferencesRepository.explicitEmptyPages.collect { savedEmptyPages ->
                explicitEmptyPagesFlow.value = savedEmptyPages
            }
        }
        viewModelScope.launch {
            wallpaperBlurCache.observeWallpaperChanges().collect {
                wallpaperBlurCache.refreshIfNeeded(
                    realBlurEnabled = realBlurEnabledFlow.value,
                    loadSharpWallpaper = _useOwnWallpaperWithoutSystemZoom.value,
                    force = true,
                    forceReloadSharp = !wallpaperBlurCache.hasSavedBlurWallpaper(),
                )
                evaluateWallpaperColorSignatureChange()
            }
        }
    }

    private var iconPreloadJob: Job? = null
    private var initialWarmupJob: Job? = null
    private var unclippedRewarmJob: Job? = null
    private var unclippedRewarmRequestSeq: Long = 0L

    fun refreshInstalledApps(changedPackageName: String? = null) {
        viewModelScope.launch {
            val shouldPreloadPrefsForWarmup = _initialSetupState.value.isVisible && initialWarmupJob == null
            val prefsDeferred = if (shouldPreloadPrefsForWarmup) {
                async { preferencesSnapshotFlow.first() }
            } else {
                null
            }
            val apps = appsRepository.loadLaunchableApps()
            val resolvedDefaultDock = appsRepository.resolveDefaultDockApps(apps)
            val seededHomePlacements = if (apps.isNotEmpty()) {
                preferencesRepository.seedDefaultHomeAppsIfNeeded(apps).orEmpty()
            } else {
                emptyList()
            }
            val preloadedPrefs = prefsDeferred?.await()
            val appsChanged = allAppsFlow.value != apps ||
                defaultDockAppsFlow.value != resolvedDefaultDock ||
                isLoadingFlow.value
            if (appsChanged) {
                allAppsFlow.value = apps
                defaultDockAppsFlow.value = resolvedDefaultDock
                isLoadingFlow.value = false
            }

            if (_initialSetupState.value.isVisible && initialWarmupJob == null) {
                if (apps.isEmpty()) {
                    _initialSetupState.value = InitialSetupState.Completed
                } else {
                    startInitialIconWarmup(
                        apps = apps,
                        defaultDock = resolvedDefaultDock,
                        extraHomePlacements = seededHomePlacements,
                        preloadedPrefs = preloadedPrefs,
                    )
                }
            } else if (!changedPackageName.isNullOrBlank()) {
                val affectedApps = apps.filter { it.packageName == changedPackageName }
                if (affectedApps.isNotEmpty()) {
                    preloadSpecificApps(affectedApps)
                } else {
                    pruneWidgetsForUninstalledPackage(changedPackageName)
                }
            } else if (apps.isNotEmpty() && !_initialSetupState.value.isVisible) {
                scheduleIconPreload(apps, resolvedDefaultDock, seededHomePlacements)
            }
        }
    }

    private suspend fun pruneWidgetsForUninstalledPackage(uninstalledPackage: String) {
        val currentHome = preferencesRepository.homeWidgets.first()
        val removedHome = currentHome.filter { it.sourcePackageName == uninstalledPackage }
        if (removedHome.isNotEmpty()) {
            preferencesRepository.setHomeWidgets(
                currentHome.filterNot { it.sourcePackageName == uninstalledPackage }
            )
            removedHome.forEach { _orphanedWidgetIds.tryEmit(it.appWidgetId) }
        }
        val currentHomeOnly = preferencesRepository.homeOnlyWidgets.first()
        val removedHomeOnly = currentHomeOnly.filter { it.sourcePackageName == uninstalledPackage }
        if (removedHomeOnly.isNotEmpty()) {
            preferencesRepository.setHomeOnlyWidgets(
                currentHomeOnly.filterNot { it.sourcePackageName == uninstalledPackage }
            )
            removedHomeOnly.forEach { _orphanedWidgetIds.tryEmit(it.appWidgetId) }
        }
    }

    private fun resolveWidgetCells(
        placements: List<WidgetPlacement>,
        allApps: List<AppInfo>,
        gridSize: HomeGridSize,
        allocatedWidgetIds: Set<Int>?,
    ): List<CellItem.Widget> {
        val appContext = getApplication<Application>()
        val manager = runCatching { AppWidgetManager.getInstance(appContext) }.getOrNull()
        val appByComponent = allApps.associateBy { it.componentKey }
        val appByPackage = allApps.groupBy { it.packageName }

        val rawResolved = placements.map { raw ->
            val clamped = LauncherLayoutEngine.clampWidgetToGrid(raw, gridSize)
            val id = clamped.appWidgetId
            val waitingForHostAllocation = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                allocatedWidgetIds == null
            val isKnownUnallocated = (allocatedWidgetIds != null && id !in allocatedWidgetIds) ||
                id in knownUnboundWidgetIds
            val providerInfo: AppWidgetProviderInfo? = when {
                id == AppWidgetManager.INVALID_APPWIDGET_ID || isKnownUnallocated -> null
                boundProviderCache.containsKey(id) -> boundProviderCache[id]
                waitingForHostAllocation -> null
                manager != null -> {
                    val bound = runCatching { manager.getAppWidgetInfo(id) }.getOrNull()
                    if (bound != null) {
                        boundProviderCache[id] = bound
                    } else {
                        knownUnboundWidgetIds.add(id)
                    }
                    bound
                }
                else -> null
            }
            val sourceApp = appByComponent[clamped.sourceComponentKey]
                ?: appByPackage[clamped.sourcePackageName]?.firstOrNull()
            CellItem.Widget(
                id = clamped.id,
                appWidgetId = clamped.appWidgetId,
                providerInfo = providerInfo,
                providerComponentKey = clamped.providerComponentKey,
                sourcePackageName = clamped.sourcePackageName,
                sourceComponentKey = clamped.sourceComponentKey,
                sourceApp = sourceApp,
                page = clamped.page,
                row = clamped.row,
                col = clamped.column,
                spanX = clamped.spanX,
                spanY = clamped.spanY,
            )
        }

        // Deduplicate identical appWidgetIds (preferring bound entries) so duplicate records
        // never self-block drag-and-drop or resize.
        val dedupedByAppWidgetId = LinkedHashMap<String, CellItem.Widget>(rawResolved.size)
        rawResolved.forEach { widget ->
            val key = if (widget.appWidgetId >= 0) "aw:${widget.appWidgetId}" else "id:${widget.id}"
            val existing = dedupedByAppWidgetId[key]
            if (existing == null || (existing.providerInfo == null && widget.providerInfo != null)) {
                dedupedByAppWidgetId[key] = widget
            }
        }
        val uniqueWidgets = dedupedByAppWidgetId.values.toList()
        if (allocatedWidgetIds == null || uniqueWidgets.size <= 1) {
            return uniqueWidgets
        }

        val boundFootprintCells = LauncherLayoutEngine.cellItemWidgetsOccupiedCells(
            widgets = uniqueWidgets.filter { it.providerInfo != null },
            gridSize = gridSize,
        )
        if (boundFootprintCells.isEmpty()) {
            return uniqueWidgets
        }

        // Drop unallocated/dead fallback entries that overlap an active bound widget so invisible
        // leftover records from earlier sessions cannot trap live widgets in place.
        return uniqueWidgets.filter { widget ->
            val isUnallocated = widget.appWidgetId !in allocatedWidgetIds || widget.appWidgetId in knownUnboundWidgetIds
            if (widget.providerInfo != null || !isUnallocated) {
                true
            } else {
                val footprint = LauncherLayoutEngine.widgetFootprintCells(
                    page = widget.page,
                    column = widget.col,
                    row = widget.row,
                    spanX = widget.spanX,
                    spanY = widget.spanY,
                    gridSize = gridSize,
                )
                footprint.none { it in boundFootprintCells }
            }
        }
    }

    private fun resolveDarkThemeForIconCache(themeMode: ThemeMode = uiState.value.themeMode): Boolean {
        val appContext = getApplication<Application>()
        return when (themeMode) {
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
            ThemeMode.SYSTEM -> {
                (appContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                    Configuration.UI_MODE_NIGHT_YES
            }
        }
    }

    private fun prioritizeAppsForPreload(
        apps: List<AppInfo>,
        defaultDock: List<AppInfo>,
        extraHomePlacements: List<HomeItemPlacement>,
        prefs: PreferencesSnapshot? = null,
    ): List<AppInfo> {
        val priorityKeys = buildSet {
            if (prefs != null) {
                resolveDockSlots(apps, defaultDock, prefs.savedDockSlots)
                    .forEach { if (it != null) add(it.componentKey) }
                prefs.homeItems.forEach { add(it.componentKey) }
                prefs.homeOnlyItems?.forEach { add(it.componentKey) }
            } else {
                val state = uiState.value
                state.dockSlots.forEach { if (it != null) add(it.componentKey) }
                state.homeItems.forEach { add(it.app.componentKey) }
            }
            defaultDock.forEach { add(it.componentKey) }
            extraHomePlacements.forEach { add(it.componentKey) }
        }
        return buildList(apps.size) {
            apps.forEach { if (it.componentKey in priorityKeys) add(it) }
            apps.forEach { if (it.componentKey !in priorityKeys) add(it) }
        }
    }

    private fun startInitialIconWarmup(
        apps: List<AppInfo>,
        defaultDock: List<AppInfo>,
        extraHomePlacements: List<HomeItemPlacement> = emptyList(),
        preloadedPrefs: PreferencesSnapshot? = null,
    ) {
        val totalCount = apps.size
        if (totalCount == 0) {
            _initialSetupState.value = InitialSetupState.Completed
            return
        }

        val appContext = getApplication<Application>()

        _initialSetupState.value = InitialSetupState(
            isVisible = true,
            progress = 0f,
            processedCount = 0,
            totalCount = totalCount,
        )

        initialWarmupJob = viewModelScope.launch {
            try {
                // Wait for real DataStore preferences before resolving (isThemed, isDarkTheme)
                // so IconLayerCacheKey matches what AppIconGraphic queries on first drawer open.
                val prefs = preloadedPrefs ?: preferencesSnapshotFlow.first()
                val prioritizedApps = prioritizeAppsForPreload(
                    apps = apps,
                    defaultDock = defaultDock,
                    extraHomePlacements = extraHomePlacements,
                    prefs = prefs,
                )
                val isThemed = prefs.themedIconsEnabled
                val isDarkTheme = resolveDarkThemeForIconCache(prefs.themeMode)
                val warmupStartMs = SystemClock.elapsedRealtime()
                AppDebugLog.log(
                    "IconCacheDiag",
                    "Warmup start: total=$totalCount, isThemed=$isThemed, isDarkTheme=$isDarkTheme",
                )

                withContext(initialWarmupDispatcher) {
                    val queue = ConcurrentLinkedQueue(prioritizedApps)
                    val completedCounter = AtomicInteger(0)
                    val workerCount = prioritizedApps.size.coerceAtMost(INITIAL_WARMUP_CONCURRENCY)

                    coroutineScope {
                        repeat(workerCount) {
                            launch {
                                while (true) {
                                    val app = queue.poll() ?: break
                                    runCatching {
                                        appsRepository.loadAppIcon(app)
                                    }
                                    runCatching {
                                        UnclippedAppIconLoader.load(
                                            context = appContext,
                                            app = app,
                                            isThemed = isThemed,
                                            isDarkTheme = isDarkTheme,
                                        )
                                    }
                                    val done = completedCounter.incrementAndGet()
                                    val progress = (done.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
                                    _initialSetupState.update { current ->
                                        if (!current.isVisible || done <= current.processedCount) {
                                            current
                                        } else {
                                            current.copy(
                                                progress = progress,
                                                processedCount = done,
                                                totalCount = totalCount,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    IconDiskCache.markWarmCacheComplete(appContext)
                    val elapsedMs = (SystemClock.elapsedRealtime() - warmupStartMs).coerceAtLeast(0L)
                    val finishSummary =
                        "Warmup complete: total=$totalCount, completed=${completedCounter.get()}, isThemed=$isThemed, isDarkTheme=$isDarkTheme, durationMs=$elapsedMs"
                    Log.d("IconCacheDiag", finishSummary)
                    AppDebugLog.log("IconCacheDiag", finishSummary)
                }

                _initialSetupState.value = InitialSetupState(
                    isVisible = true,
                    progress = 1f,
                    processedCount = totalCount,
                    totalCount = totalCount,
                    isReadyToContinue = true,
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Throwable) {
                _initialSetupState.update { current ->
                    current.copy(
                        isVisible = true,
                        progress = 1f,
                        isReadyToContinue = true,
                    )
                }
            }
        }
    }

    fun completeInitialSetup() {
        if (!_initialSetupState.value.isReadyToContinue) return
        _initialSetupState.value = InitialSetupState.Completed
    }

    private fun launchUnclippedLayerCacheRewarm(
        isThemed: Boolean,
        isDarkTheme: Boolean,
        prefs: PreferencesSnapshot? = null,
    ) {
        if (_initialSetupState.value.isVisible) return
        val apps = allAppsFlow.value
        if (apps.isEmpty()) return

        val appContext = getApplication<Application>()
        val prioritizedApps = prioritizeAppsForPreload(
            apps = apps,
            defaultDock = defaultDockAppsFlow.value,
            extraHomePlacements = emptyList(),
            prefs = prefs,
        )

        unclippedRewarmJob?.cancel()
        unclippedRewarmJob = viewModelScope.launch(initialWarmupDispatcher) {
            val queue = ConcurrentLinkedQueue(prioritizedApps)
            val workerCount = prioritizedApps.size.coerceAtMost(INITIAL_WARMUP_CONCURRENCY)
            coroutineScope {
                repeat(workerCount) {
                    launch {
                        while (true) {
                            val app = queue.poll() ?: break
                            if (UnclippedAppIconLoader.getCached(
                                    componentKey = app.componentKey,
                                    isThemed = isThemed,
                                    isDarkTheme = isDarkTheme,
                                ) != null
                            ) {
                                continue
                            }
                            runCatching {
                                UnclippedAppIconLoader.load(
                                    context = appContext,
                                    app = app,
                                    isThemed = isThemed,
                                    isDarkTheme = isDarkTheme,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun preloadSpecificApps(apps: List<AppInfo>) {
        if (apps.isEmpty()) return
        val appContext = getApplication<Application>()
        viewModelScope.launch(initialWarmupDispatcher) {
            val prefs = preferencesSnapshotFlow.first()
            val isThemed = prefs.themedIconsEnabled
            val isDarkTheme = resolveDarkThemeForIconCache(prefs.themeMode)
            for (app in apps) {
                runCatching { appsRepository.loadAppIcon(app) }
                runCatching {
                    UnclippedAppIconLoader.load(
                        context = appContext,
                        app = app,
                        isThemed = isThemed,
                        isDarkTheme = isDarkTheme,
                    )
                }
            }
        }
    }

    private fun scheduleIconPreload(
        apps: List<AppInfo>,
        defaultDock: List<AppInfo>,
        extraHomePlacements: List<HomeItemPlacement> = emptyList(),
    ) {
        if (apps.isEmpty()) return
        val appContext = getApplication<Application>()
        iconPreloadJob?.cancel()
        iconPreloadJob = viewModelScope.launch {
            val prefs = preferencesSnapshotFlow.first()
            val prioritizedApps = prioritizeAppsForPreload(
                apps = apps,
                defaultDock = defaultDock,
                extraHomePlacements = extraHomePlacements,
                prefs = prefs,
            )
            val isDarkTheme = resolveDarkThemeForIconCache(prefs.themeMode)
            val shouldPreloadUnclipped = _isReiEnabled.value ||
                _globalIconShape.value != IconShape.CIRCLE ||
                prefs.themedIconsEnabled ||
                _customIconShapes.value.isNotEmpty() ||
                _reiCustomShapes.value.isNotEmpty()
            appsRepository.preloadIcons(prioritizedApps)
            if (shouldPreloadUnclipped) {
                UnclippedAppIconLoader.preload(
                    context = appContext,
                    apps = prioritizedApps,
                    isThemed = prefs.themedIconsEnabled,
                    isDarkTheme = isDarkTheme,
                )
            }
        }
    }

    fun refreshDefaultLauncherStatus() {
        viewModelScope.launch {
            val isDefault = withContext(Dispatchers.IO) {
                appsRepository.isDefaultLauncher()
            }
            isDefaultLauncherFlow.value = isDefault
        }
    }

    fun refreshWallpaperBlur(
        screenWidthPx: Int = 0,
        screenHeightPx: Int = 0,
        force: Boolean = false,
        fromResume: Boolean = false,
    ) {
        viewModelScope.launch {
            if (fromResume && _useOwnWallpaperWithoutSystemZoom.value && wallpaperBlurCache.hasCachedSharpBitmap) {
                evaluateWallpaperColorSignatureChange()
                return@launch
            }
            wallpaperBlurCache.refreshIfNeeded(
                screenWidthPx = screenWidthPx,
                screenHeightPx = screenHeightPx,
                force = force,
                realBlurEnabled = realBlurEnabledFlow.value,
                loadSharpWallpaper = _useOwnWallpaperWithoutSystemZoom.value,
            )
            evaluateWallpaperColorSignatureChange()
        }
    }

    fun onWallpaperPermissionGranted() {
        refreshWallpaperBlur(force = true)
    }

    fun setRealBlurEnabled(enabled: Boolean) {
        realBlurEnabledFlow.value = enabled
        hasBlurWallpaperFlow.value = wallpaperBlurCache.hasSavedBlurWallpaper()
        viewModelScope.launch {
            preferencesRepository.setRealBlurEnabled(enabled)
            wallpaperBlurCache.refreshIfNeeded(
                force = true,
                realBlurEnabled = enabled,
                loadSharpWallpaper = _useOwnWallpaperWithoutSystemZoom.value,
            )
            hasBlurWallpaperFlow.value = wallpaperBlurCache.hasSavedBlurWallpaper()
        }
    }

    fun startBlurWallpaperCapture() {
        selectedAppForMenuFlow.value = null
        isDrawerOpenFlow.value = false
        isCapturingBlurWallpaperFlow.value = true
    }

    fun cancelBlurWallpaperCapture() {
        isCapturingBlurWallpaperFlow.value = false
        val hasSavedFile = wallpaperBlurCache.hasSavedBlurWallpaper()
        hasBlurWallpaperFlow.value = hasSavedFile
        if (!hasSavedFile) {
            setRealBlurEnabled(false)
        }
    }

    fun onBlurPermissionDenied() {
        isCapturingBlurWallpaperFlow.value = false
        val hasSavedFile = wallpaperBlurCache.hasSavedBlurWallpaper()
        hasBlurWallpaperFlow.value = hasSavedFile
        if (!hasSavedFile) {
            setRealBlurEnabled(false)
        }
    }

    suspend fun completeBlurWallpaperCapture(screenshotUri: Uri): Boolean {
        val saved = wallpaperBlurCache.saveCapturedBlurWallpaperUri(
            uri = screenshotUri,
            enableRealBlur = true,
            loadSharpWallpaper = _useOwnWallpaperWithoutSystemZoom.value,
        )
        if (saved) {
            hasBlurWallpaperFlow.value = true
            realBlurEnabledFlow.value = true
            lastPromptedSignature = null
            preferencesRepository.recordSuccessfulBlurCapture(
                colorSignature = colorSignatureProvider(),
            )
            isCapturingBlurWallpaperFlow.value = false
        } else {
            preferencesRepository.setBlurWallpaperOutdated(true)
        }
        return saved
    }

    fun postponeHomeBlurPrompt() {
        viewModelScope.launch {
            preferencesRepository.postponeHomeBlurPrompt()
        }
    }

    fun dismissBlurWallpaperOutdated() {
        lastPromptedSignature = null
        val currentSignature = colorSignatureProvider()
        viewModelScope.launch {
            preferencesRepository.dismissBlurWallpaperOutdated(validColorSignature = currentSignature)
        }
    }

    internal fun setWallpaperColorSignatureProviderForTest(provider: () -> String?) {
        colorSignatureProvider = provider
    }

    internal suspend fun evaluateWallpaperColorSignatureChange(
        currentSignature: String? = null,
    ) {
        if (isCapturingBlurWallpaperFlow.value) return
        val realBlurEnabled = preferencesRepository.realBlurEnabled.first()
        val hasBlurFile = withContext(Dispatchers.IO) {
            wallpaperBlurCache.hasSavedBlurWallpaper()
        }
        hasBlurWallpaperFlow.value = hasBlurFile
        if (!realBlurEnabled || !hasBlurFile) return
        val resolvedSignature = currentSignature ?: withContext(Dispatchers.IO) {
            colorSignatureProvider()
        } ?: return

        val savedSignature = preferencesRepository.blurWallpaperColorSignature.first()
        if (savedSignature == null) {
            preferencesRepository.setBlurWallpaperColorSignature(resolvedSignature)
        } else if (savedSignature != resolvedSignature) {
            val alreadyOutdated = preferencesRepository.isBlurWallpaperOutdated.first()
            if (!alreadyOutdated || (lastPromptedSignature != null && lastPromptedSignature != resolvedSignature)) {
                lastPromptedSignature = resolvedSignature
                preferencesRepository.markBlurWallpaperOutdated()
            } else if (lastPromptedSignature == null) {
                lastPromptedSignature = resolvedSignature
            }
        }
    }

    suspend fun loadIcon(app: AppInfo): ProcessedAppIcon? = appsRepository.loadAppIcon(app)

    fun getCachedIcon(app: AppInfo): ProcessedAppIcon? = appsRepository.getCachedIcon(app.componentKey)

    fun launchApp(app: AppInfo): Boolean {
        val launched = appsRepository.launchApp(app)
        if (launched) {
            auraTimeBlockFlow.value = auraSuggestionsManager.currentTimeBlock()
            auraSuggestionsManager.recordAppLaunch(app.packageName)
            selectedAppForMenuFlow.value = null
            isDrawerOpenFlow.value = false
            searchQueryFlow.value = ""
        }
        return launched
    }

    fun onSearchQueryChanged(query: String) {
        searchQueryFlow.value = query
    }

    fun recordRecentSearchApp(app: AppInfo) {
        viewModelScope.launch {
            preferencesRepository.recordRecentSearchApp(app.componentKey)
        }
    }

    fun recordSearchHistory(entry: SearchHistoryEntry) {
        viewModelScope.launch {
            preferencesRepository.recordSearchHistory(entry)
        }
    }

    fun recordRecentSearchShortcut(entry: RecentShortcutEntry) {
        viewModelScope.launch {
            preferencesRepository.recordRecentSearchShortcut(entry)
        }
    }

    fun openDrawer() {
        if (!isSettingsOpenFlow.value) {
            refreshAuraTimeBlock(forceSystemUsageRefresh = true)
            homeNavigationStateFlow.value = HomeNavigationState.Home
            isDrawerOpenFlow.value = true
        }
    }

    fun refreshAuraTimeBlock(forceSystemUsageRefresh: Boolean = false) {
        val latestBlock = auraSuggestionsManager.currentTimeBlock()
        val blockChanged = auraTimeBlockFlow.value != latestBlock
        if (blockChanged) {
            auraTimeBlockFlow.value = latestBlock
        }
        val previousGranted = auraSuggestionsManager.usageAccessGranted.value
        val currentGranted = auraSuggestionsManager.hasUsageAccessPermission()
        val permissionChanged = previousGranted != currentGranted
        val settings = latestAuraSettings
        val enhancedActive = settings.isSmartTimeSuggestionsActive && settings.enhancedAccuracyEnabled
        if (permissionChanged || (enhancedActive && (forceSystemUsageRefresh || blockChanged))) {
            refreshAuraSystemUsageAsync(settings)
        }
    }

    private fun refreshAuraSystemUsageAsync(settings: AuraSettings = latestAuraSettings) {
        val shouldUseSystem = settings.isSmartTimeSuggestionsActive && settings.enhancedAccuracyEnabled
        auraSystemUsageRefreshJob?.cancel()
        auraSystemUsageRefreshJob = viewModelScope.launch {
            auraSuggestionsManager.refreshSystemUsageCache(
                enhancedAccuracyEnabled = shouldUseSystem,
            )
        }
    }

    fun closeDrawer() {
        isDrawerOpenFlow.value = false
        searchQueryFlow.value = ""
    }

    fun setHomeNavigationState(nextState: HomeNavigationState) {
        if (nextState != HomeNavigationState.Home) {
            selectedAppForMenuFlow.value = null
            isDrawerOpenFlow.value = false
            searchQueryFlow.value = ""
        }
        homeNavigationStateFlow.value = nextState
    }

    fun setDefaultHomePage(page: Int) {
        val state = uiState.value
        val activePlacements = activeHomePlacements(state)
        val activeWidgets = activeWidgetPlacements(state)
        val totalPages = LauncherLayoutEngine.resolveTotalPageCountWithWidgets(
            placements = activePlacements,
            widgets = activeWidgets,
            explicitEmptyPages = state.explicitEmptyPages,
        )
        val clamped = page.coerceIn(0, totalPages - 1)
        viewModelScope.launch {
            preferencesRepository.setDefaultHomePage(clamped)
        }
    }

    fun reorderHomePages(fromPage: Int, toPage: Int) {
        val state = uiState.value
        val activePlacements = activeHomePlacements(state)
        val activeWidgets = activeWidgetPlacements(state)
        val totalPages = LauncherLayoutEngine.resolveTotalPageCountWithWidgets(
            placements = activePlacements,
            widgets = activeWidgets,
            explicitEmptyPages = state.explicitEmptyPages,
        )
        val remappedWidgets = LauncherLayoutEngine.remapWidgetsForPageReorder(
            widgets = activeWidgets,
            fromPage = fromPage,
            toPage = toPage,
            totalPageCount = totalPages,
        )
        val remappedBlockedCells = if (debugFlags.value.experimentalWidgetsEnabled && remappedWidgets.isNotEmpty()) {
            LauncherLayoutEngine.widgetOccupiedCells(remappedWidgets, state.homeGridSize)
        } else {
            emptySet()
        }
        val result = LauncherLayoutEngine.reorderHomePages(
            placements = activePlacements,
            fromPage = fromPage,
            toPage = toPage,
            totalPageCount = totalPages,
            defaultHomePage = state.defaultHomePage,
            explicitEmptyPages = state.explicitEmptyPages,
            isHomeOnly = state.launcherMode == LauncherMode.HOME_ONLY,
            gridSize = state.homeGridSize,
            autoArrange = state.autoArrangeHomeOnly,
            blockedCells = remappedBlockedCells,
        )
        explicitEmptyPagesFlow.value = result.updatedExplicitEmptyPages
        pendingHomePlacementsFlow.value = state.launcherMode to result.updatedPlacements
        if (activeWidgets.isNotEmpty()) {
            pendingWidgetPlacementsFlow.value = state.launcherMode to remappedWidgets
        }
        viewModelScope.launch {
            saveActiveHomePlacements(state.launcherMode, result.updatedPlacements)
            if (activeWidgets.isNotEmpty()) {
                saveActiveWidgetPlacements(state.launcherMode, remappedWidgets)
            }
            preferencesRepository.setDefaultHomePage(result.updatedDefaultHomePage)
            preferencesRepository.setExplicitEmptyPages(result.updatedExplicitEmptyPages)
            pendingHomePlacementsFlow.update { current ->
                if (current?.second === result.updatedPlacements) null else current
            }
            pendingWidgetPlacementsFlow.update { current ->
                if (current?.second === remappedWidgets) null else current
            }
        }
    }

    fun addEmptyHomePage(): Int {
        val state = uiState.value
        val activePlacements = activeHomePlacements(state)
        val activeWidgets = activeWidgetPlacements(state)
        val currentTotal = LauncherLayoutEngine.resolveTotalPageCountWithWidgets(
            placements = activePlacements,
            widgets = activeWidgets,
            explicitEmptyPages = state.explicitEmptyPages,
        )
        val newPageIndex = currentTotal
        val nextEmptyPages = state.explicitEmptyPages + newPageIndex
        explicitEmptyPagesFlow.value = nextEmptyPages
        viewModelScope.launch {
            preferencesRepository.setExplicitEmptyPages(nextEmptyPages)
        }
        return newPageIndex
    }

    fun deleteEmptyHomePage(targetPage: Int) {
        val state = uiState.value
        val activePlacements = activeHomePlacements(state)
        val activeWidgets = activeWidgetPlacements(state)
        if (state.launcherMode == LauncherMode.HOME_ONLY && activeWidgets.any { it.page == targetPage }) {
            return
        }
        val result = if (state.launcherMode == LauncherMode.HOME_ONLY) {
            LauncherLayoutEngine.deleteEmptyHomePage(
                placements = activePlacements,
                targetPage = targetPage,
                defaultHomePage = state.defaultHomePage,
                explicitEmptyPages = state.explicitEmptyPages,
            )
        } else {
            LauncherLayoutEngine.deleteHomePage(
                placements = activePlacements,
                targetPage = targetPage,
                defaultHomePage = state.defaultHomePage,
                explicitEmptyPages = state.explicitEmptyPages,
            )
        }
        val (remainingWidgets, removedWidgetIds) = LauncherLayoutEngine.deleteWidgetsOnPage(
            widgets = activeWidgets,
            targetPage = targetPage,
        )
        removedWidgetIds.forEach { _orphanedWidgetIds.tryEmit(it) }
        explicitEmptyPagesFlow.value = result.updatedExplicitEmptyPages
        viewModelScope.launch {
            saveActiveHomePlacements(state.launcherMode, result.updatedPlacements)
            if (activeWidgets.isNotEmpty()) {
                saveActiveWidgetPlacements(state.launcherMode, remainingWidgets)
            }
            preferencesRepository.setDefaultHomePage(result.updatedDefaultHomePage)
            preferencesRepository.setExplicitEmptyPages(result.updatedExplicitEmptyPages)
        }
    }

    /**
     * Commits a bound widget onto the active Home grid without deleting existing app icons.
     * When [sourcePlacement] is provided, anchors near it and shifts displaced icons rightward (`col + 1`);
     * when null (Drawer or Home Overview picker), picks the cleanest open space on [targetPage].
     * When Home-Only auto-arrange is enabled, icons automatically re-compact around widgets.
     */
    fun commitAddWidget(
        sourceApp: AppInfo?,
        sourcePackageName: String,
        sourcePlacement: HomeItemPlacement?,
        targetPage: Int,
        appWidgetId: Int,
        providerComponentKey: String,
        spanX: Int,
        spanY: Int,
    ): Boolean {
        val state = uiState.value
        val activePlacements = activeHomePlacements(state)
        val activeWidgets = activeWidgetPlacements(state)
        val shouldAutoArrange = state.launcherMode == LauncherMode.HOME_ONLY && state.autoArrangeHomeOnly
        knownUnboundWidgetIds.remove(appWidgetId)
        boundProviderCache.remove(appWidgetId)
        val safePage = (sourcePlacement?.page ?: targetPage).coerceAtLeast(0)
        val newWidget = WidgetPlacement(
            appWidgetId = appWidgetId,
            providerComponentKey = providerComponentKey,
            sourcePackageName = sourceApp?.packageName ?: sourcePackageName,
            sourceComponentKey = sourceApp?.componentKey.orEmpty(),
            page = safePage,
            column = sourcePlacement?.column ?: 0,
            row = sourcePlacement?.row ?: 0,
            spanX = spanX,
            spanY = spanY,
        )
        val outcome = LauncherLayoutEngine.placeWidgetWithHorizontalCascade(
            currentPlacements = activePlacements,
            currentWidgets = activeWidgets,
            sourcePlacement = sourcePlacement,
            newWidget = newWidget,
            gridSize = state.homeGridSize,
            autoArrange = shouldAutoArrange,
            preferredPage = safePage,
            removeSourcePlacement = false,
        )
        val nextEmptyPages = if (shouldAutoArrange) {
            emptySet()
        } else {
            explicitEmptyPagesFlow.value - outcome.placedWidget.page
        }
        explicitEmptyPagesFlow.value = nextEmptyPages
        pendingHomePlacementsFlow.value = state.launcherMode to outcome.updatedPlacements
        pendingWidgetPlacementsFlow.value = state.launcherMode to outcome.updatedWidgets
        viewModelScope.launch {
            saveActiveHomePlacements(state.launcherMode, outcome.updatedPlacements)
            saveActiveWidgetPlacements(state.launcherMode, outcome.updatedWidgets)
            preferencesRepository.setExplicitEmptyPages(nextEmptyPages)
            pendingHomePlacementsFlow.update { current ->
                if (current?.second === outcome.updatedPlacements) null else current
            }
            pendingWidgetPlacementsFlow.update { current ->
                if (current?.second === outcome.updatedWidgets) null else current
            }
        }
        return false
    }

    fun commitBecomeWidget(
        sourceApp: AppInfo,
        sourcePlacement: HomeItemPlacement,
        appWidgetId: Int,
        providerComponentKey: String,
        spanX: Int,
        spanY: Int,
    ): Boolean = commitAddWidget(
        sourceApp = sourceApp,
        sourcePackageName = sourceApp.packageName,
        sourcePlacement = sourcePlacement,
        targetPage = sourcePlacement.page,
        appWidgetId = appWidgetId,
        providerComponentKey = providerComponentKey,
        spanX = spanX,
        spanY = spanY,
    )

    /**
     * Reverts a placed widget back to its source 1x1 app icon at `(page, col, row)`.
     * When Home-Only auto-arrange is enabled, re-runs widget-aware compaction around remaining widgets.
     * The caller is responsible for calling `RepixelWidgetHost.deleteAppWidgetId(widget.appWidgetId)`.
     */
    fun revertWidgetToIcon(widget: CellItem.Widget) {
        val state = uiState.value
        val activePlacements = activeHomePlacements(state)
        val activeWidgets = activeWidgetPlacements(state)
        val shouldAutoArrange = state.launcherMode == LauncherMode.HOME_ONLY && state.autoArrangeHomeOnly
        val restoredApp = widget.sourceApp
            ?: LauncherLayoutEngine.findAppByKeyOrPackage(
                allApps = state.allApps,
                componentKey = widget.sourceComponentKey,
                packageName = widget.sourcePackageName,
            )
        val (updatedPlacements, updatedWidgets) = LauncherLayoutEngine.revertWidgetToApp(
            currentPlacements = activePlacements,
            currentWidgets = activeWidgets,
            targetWidget = widget.toPlacement(),
            restoredApp = restoredApp,
            gridSize = state.homeGridSize,
            autoArrange = shouldAutoArrange,
        )
        pendingHomePlacementsFlow.value = state.launcherMode to updatedPlacements
        pendingWidgetPlacementsFlow.value = state.launcherMode to updatedWidgets
        viewModelScope.launch {
            saveActiveHomePlacements(state.launcherMode, updatedPlacements)
            saveActiveWidgetPlacements(state.launcherMode, updatedWidgets)
            pendingHomePlacementsFlow.update { current ->
                if (current?.second === updatedPlacements) null else current
            }
            pendingWidgetPlacementsFlow.update { current ->
                if (current?.second === updatedWidgets) null else current
            }
        }
    }

    /**
     * Replaces a stale/unbound widget's `appWidgetId` in place with a freshly bound ID, preserving
     * its grid coordinates and span without disturbing surrounding app icons.
     */
    fun replaceWidgetAppWidgetId(
        widgetId: String,
        newAppWidgetId: Int,
        boundProviderInfo: AppWidgetProviderInfo? = null,
    ) {
        knownUnboundWidgetIds.remove(newAppWidgetId)
        if (boundProviderInfo != null) {
            boundProviderCache[newAppWidgetId] = boundProviderInfo
        } else {
            boundProviderCache.remove(newAppWidgetId)
        }
        viewModelScope.launch {
            val currentHome = preferencesRepository.homeWidgets.first()
            if (currentHome.any { it.id == widgetId }) {
                preferencesRepository.setHomeWidgets(
                    currentHome.map { w ->
                        if (w.id == widgetId) w.copy(appWidgetId = newAppWidgetId) else w
                    }
                )
            }
            val currentHomeOnly = preferencesRepository.homeOnlyWidgets.first()
            if (currentHomeOnly.any { it.id == widgetId }) {
                preferencesRepository.setHomeOnlyWidgets(
                    currentHomeOnly.map { w ->
                        if (w.id == widgetId) w.copy(appWidgetId = newAppWidgetId) else w
                    }
                )
            }
        }
    }

    /**
     * Persists a widget resize `(newCol, newRow, newSpanX, newSpanY)` along with any
     * horizontally cascaded (or widget-aware auto-compacted) app placements in
     * `HOME_WIDGETS_JSON` / `HOME_ONLY_WIDGETS_JSON`.
     */
    fun commitWidgetResize(
        widgetId: String,
        newCol: Int,
        newRow: Int,
        newSpanX: Int,
        newSpanY: Int,
        resizeBounds: WidgetResizeBounds? = null,
    ): Boolean {
        val state = uiState.value
        val activePlacements = activeHomePlacements(state)
        val activeWidgets = activeWidgetPlacements(state)
        val shouldAutoArrange = state.launcherMode == LauncherMode.HOME_ONLY && state.autoArrangeHomeOnly
        val outcome = LauncherLayoutEngine.resizeWidgetWithHorizontalCascade(
            currentPlacements = activePlacements,
            currentWidgets = activeWidgets,
            targetWidgetId = widgetId,
            newCol = newCol,
            newRow = newRow,
            newSpanX = newSpanX,
            newSpanY = newSpanY,
            gridSize = state.homeGridSize,
            resizeBounds = resizeBounds,
            autoArrange = shouldAutoArrange,
        ) ?: return false

        pendingHomePlacementsFlow.value = state.launcherMode to outcome.updatedPlacements
        pendingWidgetPlacementsFlow.value = state.launcherMode to outcome.updatedWidgets
        viewModelScope.launch {
            saveActiveHomePlacements(state.launcherMode, outcome.updatedPlacements)
            saveActiveWidgetPlacements(state.launcherMode, outcome.updatedWidgets)
            pendingHomePlacementsFlow.update { current ->
                if (current?.second === outcome.updatedPlacements) null else current
            }
            pendingWidgetPlacementsFlow.update { current ->
                if (current?.second === outcome.updatedWidgets) null else current
            }
        }
        return true
    }

    /**
     * Persists a widget drag-and-drop move to `(targetPage, targetCol, targetRow)` along with
     * any horizontally cascaded (or widget-aware auto-compacted) app placements in
     * `HOME_WIDGETS_JSON` / `HOME_ONLY_WIDGETS_JSON`.
     */
    fun commitWidgetMove(
        widgetId: String,
        targetPage: Int,
        targetCol: Int,
        targetRow: Int,
    ): Boolean {
        val state = uiState.value
        val activePlacements = activeHomePlacements(state)
        val activeWidgets = activeWidgetPlacements(state)
        val shouldAutoArrange = state.launcherMode == LauncherMode.HOME_ONLY && state.autoArrangeHomeOnly
        val outcome = LauncherLayoutEngine.moveWidgetWithHorizontalCascade(
            currentPlacements = activePlacements,
            currentWidgets = activeWidgets,
            targetWidgetId = widgetId,
            targetPage = targetPage,
            targetCol = targetCol,
            targetRow = targetRow,
            gridSize = state.homeGridSize,
            autoArrange = shouldAutoArrange,
        ) ?: return false

        val nextEmptyPages = if (shouldAutoArrange) {
            emptySet()
        } else {
            explicitEmptyPagesFlow.value - outcome.placedWidget.page
        }
        explicitEmptyPagesFlow.value = nextEmptyPages
        pendingHomePlacementsFlow.value = state.launcherMode to outcome.updatedPlacements
        pendingWidgetPlacementsFlow.value = state.launcherMode to outcome.updatedWidgets
        viewModelScope.launch {
            saveActiveHomePlacements(state.launcherMode, outcome.updatedPlacements)
            saveActiveWidgetPlacements(state.launcherMode, outcome.updatedWidgets)
            preferencesRepository.setExplicitEmptyPages(nextEmptyPages)
            pendingHomePlacementsFlow.update { current ->
                if (current?.second === outcome.updatedPlacements) null else current
            }
            pendingWidgetPlacementsFlow.update { current ->
                if (current?.second === outcome.updatedWidgets) null else current
            }
        }
        return true
    }

    /**
     * Removes a placed widget from the Home grid without restoring an app icon.
     * When Home-Only auto-arrange is enabled, re-compacts icons around remaining widgets.
     * The caller is responsible for calling `RepixelWidgetHost.deleteAppWidgetId(widget.appWidgetId)`.
     */
    fun removeWidget(widget: CellItem.Widget) {
        val state = uiState.value
        val activeWidgets = activeWidgetPlacements(state)
        val shouldAutoArrange = state.launcherMode == LauncherMode.HOME_ONLY && state.autoArrangeHomeOnly
        knownUnboundWidgetIds.remove(widget.appWidgetId)
        boundProviderCache.remove(widget.appWidgetId)
        val remaining = activeWidgets.filterNot {
            it.id == widget.id || it.appWidgetId == widget.appWidgetId
        }
        val compactedPlacements = if (shouldAutoArrange) {
            val remainingBlocked = LauncherLayoutEngine.widgetOccupiedCells(remaining, state.homeGridSize)
            LauncherLayoutEngine.compactHomeOnlyPlacements(
                orderedPlacements = activeHomePlacements(state).sortedWith(
                    compareBy({ it.page }, { it.row }, { it.column })
                ),
                gridSize = state.homeGridSize,
                blockedCells = remainingBlocked,
            )
        } else {
            null
        }
        if (compactedPlacements != null) {
            pendingHomePlacementsFlow.value = state.launcherMode to compactedPlacements
        }
        pendingWidgetPlacementsFlow.value = state.launcherMode to remaining
        viewModelScope.launch {
            saveActiveWidgetPlacements(state.launcherMode, remaining)
            if (compactedPlacements != null) {
                saveActiveHomePlacements(state.launcherMode, compactedPlacements)
                pendingHomePlacementsFlow.update { current ->
                    if (current?.second === compactedPlacements) null else current
                }
            }
            pendingWidgetPlacementsFlow.update { current ->
                if (current?.second === remaining) null else current
            }
        }
    }

    fun setAutoArrangeHomeOnly(enabled: Boolean) {
        val state = uiState.value
        if (!enabled) {
            viewModelScope.launch {
                preferencesRepository.setAutoArrangeHomeOnly(false)
            }
            return
        }

        val dockComponentKeys = state.dockApps.mapTo(mutableSetOf()) { it.componentKey }
        val homeOnlyWidgets = if (debugFlags.value.experimentalWidgetsEnabled) {
            state.homeOnlyWidgets.map { it.toPlacement() }
        } else {
            emptyList()
        }
        val homeOnlyBlockedCells = if (homeOnlyWidgets.isNotEmpty()) {
            LauncherLayoutEngine.widgetOccupiedCells(homeOnlyWidgets, state.homeGridSize)
        } else {
            emptySet()
        }
        val compactedPlacements = LauncherLayoutEngine.compactPreservingOrder(
            currentPlacements = state.homeOnlyItems.map { it.placement },
            allApps = state.allApps,
            gridSize = state.homeGridSize,
            dockComponentKeys = dockComponentKeys,
            blockedCells = homeOnlyBlockedCells,
        )
        val newPageCount = LauncherLayoutEngine.resolveTotalPageCountWithWidgets(
            placements = compactedPlacements,
            widgets = homeOnlyWidgets,
            explicitEmptyPages = emptySet(),
        )
        val clampedDefault = state.defaultHomePage.coerceIn(0, (newPageCount - 1).coerceAtLeast(0))
        explicitEmptyPagesFlow.value = emptySet()
        pendingHomePlacementsFlow.value = LauncherMode.HOME_ONLY to compactedPlacements
        viewModelScope.launch {
            preferencesRepository.setAutoArrangeHomeOnly(true)
            saveActiveHomePlacements(LauncherMode.HOME_ONLY, compactedPlacements)
            preferencesRepository.setDefaultHomePage(clampedDefault)
            preferencesRepository.setExplicitEmptyPages(emptySet())
            pendingHomePlacementsFlow.update { current ->
                if (current?.second === compactedPlacements) null else current
            }
        }
    }

    fun openSettings() {
        selectedAppForMenuFlow.value = null
        isDrawerOpenFlow.value = false
        refreshDefaultLauncherStatus()
        refreshAuraTimeBlock()
        isSettingsOpenFlow.value = true
    }

    fun closeSettings() {
        isSettingsOpenFlow.value = false
    }

    fun setLauncherMode(mode: LauncherMode) {
        viewModelScope.launch {
            preferencesRepository.setLauncherMode(mode)
            if (mode == LauncherMode.HOME_ONLY) {
                isDrawerOpenFlow.value = false
                searchQueryFlow.value = ""
            }
        }
    }

    fun setHomeGridSize(gridSize: HomeGridSize) {
        viewModelScope.launch {
            preferencesRepository.setHomeGridSize(gridSize)
        }
    }

    fun setAppIconSizeOption(sizeOption: AppIconSizeOption) {
        viewModelScope.launch {
            preferencesRepository.setAppIconSizeOption(sizeOption)
        }
    }

    fun setShowHomeAppLabels(show: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setShowHomeAppLabels(show)
        }
    }

    fun setShowDrawerAppLabels(show: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setShowDrawerAppLabels(show)
        }
    }

    fun setEnhancedIconsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setEnhancedIconsEnabled(enabled)
        }
    }

    fun setThemedIconsEnabled(enabled: Boolean) {
        val requestSeq = ++unclippedRewarmRequestSeq
        viewModelScope.launch {
            preferencesRepository.setThemedIconsEnabled(enabled)
            val prefs = preferencesSnapshotFlow.first()
            if (requestSeq == unclippedRewarmRequestSeq) {
                launchUnclippedLayerCacheRewarm(
                    isThemed = enabled,
                    isDarkTheme = resolveDarkThemeForIconCache(prefs.themeMode),
                    prefs = prefs,
                )
            }
        }
    }

    fun setIconBevelEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setIconBevelEnabled(enabled)
        }
    }

    fun setIconBevelStrength(strength: IconBevelStrength) {
        viewModelScope.launch {
            preferencesRepository.setIconBevelStrength(strength)
        }
    }

    fun setIconBevelSoftGlowEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setIconBevelSoftGlowEnabled(enabled)
        }
    }

    fun setShowDockBackground(show: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setShowDockBackground(show)
        }
    }

    fun setSearchSpherePosition(position: SearchSpherePosition) {
        viewModelScope.launch {
            preferencesRepository.setSearchSpherePosition(position)
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setHapticsEnabled(enabled)
        }
    }

    fun setPixelEdgeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setPixelEdgeEnabled(enabled)
        }
    }

    fun setThemeMode(themeMode: ThemeMode) {
        val requestSeq = ++unclippedRewarmRequestSeq
        viewModelScope.launch {
            preferencesRepository.setThemeMode(themeMode)
            val prefs = preferencesSnapshotFlow.first()
            if (requestSeq == unclippedRewarmRequestSeq) {
                launchUnclippedLayerCacheRewarm(
                    isThemed = prefs.themedIconsEnabled,
                    isDarkTheme = resolveDarkThemeForIconCache(themeMode),
                    prefs = prefs,
                )
            }
        }
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setDynamicColorEnabled(enabled)
        }
    }

    fun setInvocationHaloEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setInvocationHaloEnabled(enabled)
        }
    }

    fun setInvocationHaloStyle(style: InvocationHaloStyle) {
        viewModelScope.launch {
            preferencesRepository.setInvocationHaloStyle(style)
        }
    }

    fun setAuraEnabled(enabled: Boolean) {
        if (enabled) {
            refreshAuraTimeBlock()
        }
        viewModelScope.launch {
            preferencesRepository.setAuraEnabled(enabled)
        }
    }

    fun setAuraSmartTimeSuggestionsEnabled(enabled: Boolean) {
        if (enabled) {
            refreshAuraTimeBlock(forceSystemUsageRefresh = true)
        }
        viewModelScope.launch {
            preferencesRepository.setAuraSmartTimeSuggestionsEnabled(enabled)
        }
    }

    fun setAuraEnhancedAccuracyEnabled(enabled: Boolean) {
        if (!enabled) {
            viewModelScope.launch {
                preferencesRepository.setAuraEnhancedAccuracyEnabled(false)
            }
            refreshAuraSystemUsageAsync(latestAuraSettings.copy(enhancedAccuracyEnabled = false))
            return
        }

        val hasPermission = auraSuggestionsManager.hasUsageAccessPermission()
        viewModelScope.launch {
            preferencesRepository.setAuraEnhancedAccuracyEnabled(true)
        }
        if (hasPermission) {
            refreshAuraSystemUsageAsync(latestAuraSettings.copy(enhancedAccuracyEnabled = true))
        } else {
            auraSuggestionsManager.openUsageAccessSettings()
        }
    }

    fun resetAuraUsageHistory() {
        auraSuggestionsManager.resetUsageHistory()
    }

    fun setContextMenuShortcutsExpanded(expanded: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setContextMenuShortcutsExpanded(expanded)
        }
    }

    fun setContextMenuHighLuminosity(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setContextMenuHighLuminosity(enabled)
        }
    }

    fun setDynamicIconsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setDynamicIconsEnabled(enabled)
        }
    }

    fun openDefaultHomeSettings(): Boolean = appsRepository.openDefaultHomeSettings()

    fun openAppInfo(app: AppInfo): Boolean {
        selectedAppForMenuFlow.value = null
        return appsRepository.openAppInfo(app.packageName)
    }

    fun uninstallApp(app: AppInfo): Boolean {
        selectedAppForMenuFlow.value = null
        return appsRepository.uninstallApp(app.packageName)
    }

    fun openSystemWebSearch(): Boolean = appsRepository.openSystemWebSearch()

    fun showAppActions(app: AppInfo) {
        selectedAppForMenuFlow.value = app
    }

    fun dismissAppActions() {
        selectedAppForMenuFlow.value = null
    }

    fun toggleDockPin(app: AppInfo): Boolean {
        val currentSlots = currentDockSlotKeys()
        val existingIdx = currentSlots.indexOfFirst { it == app.componentKey }
        if (existingIdx == -1 && currentSlots.none { it == null }) {
            return false
        }
        val updated = currentSlots.toMutableList()
        if (existingIdx != -1) {
            updated[existingIdx] = null
        } else {
            val firstEmpty = updated.indexOfFirst { it == null }
            if (firstEmpty != -1) {
                updated[firstEmpty] = app.componentKey
            }
        }
        viewModelScope.launch {
            preferencesRepository.setDockSlots(updated)
        }
        selectedAppForMenuFlow.value = null
        return true
    }

    fun resetDock() {
        viewModelScope.launch {
            preferencesRepository.resetDock()
        }
    }

    fun commitWorkingHomePlacements(
        committedPlacements: List<HomeItemPlacement>,
        source: DragSource,
        sourceDockIndex: Int?,
    ) {
        val state = uiState.value
        val mode = state.launcherMode
        val blockedCells = activeWidgetBlockedCells(state)
        val finalizedPlacements = if (mode == LauncherMode.HOME_ONLY && state.autoArrangeHomeOnly) {
            LauncherLayoutEngine.compactHomeOnlyPlacements(
                orderedPlacements = committedPlacements.sortedWith(
                    compareBy({ it.page }, { it.row }, { it.column })
                ),
                gridSize = state.homeGridSize,
                blockedCells = blockedCells,
            )
        } else {
            committedPlacements
        }

        // Apply immediately so the atomic drag->grid handoff never flashes stale DataStore positions
        pendingHomePlacementsFlow.value = mode to finalizedPlacements

        val nextEmptyPages = if (mode == LauncherMode.HOME_ONLY && state.autoArrangeHomeOnly) {
            emptySet()
        } else {
            explicitEmptyPagesFlow.value
                .filter { pageIdx -> finalizedPlacements.none { it.page == pageIdx } }
                .toSet()
        }
        explicitEmptyPagesFlow.value = nextEmptyPages

        viewModelScope.launch {
            saveActiveHomePlacements(mode, finalizedPlacements)
            preferencesRepository.setExplicitEmptyPages(nextEmptyPages)
            if (source == DragSource.DOCK && sourceDockIndex != null) {
                val updatedDock = currentDockSlotKeys().toMutableList()
                val safeIdx = sourceDockIndex.coerceIn(0, LauncherPreferencesRepository.MAX_DOCK_APPS - 1)
                updatedDock[safeIdx] = null
                preferencesRepository.setDockSlots(updatedDock)
            }
            pendingHomePlacementsFlow.update { current ->
                if (current?.second === finalizedPlacements) null else current
            }
        }
    }

    fun dropOnHomeCell(
        app: AppInfo,
        source: DragSource,
        sourceHomeItem: HomeItemPlacement?,
        sourceDockIndex: Int?,
        targetPage: Int,
        targetColumn: Int,
        targetRow: Int,
    ) {
        val state = uiState.value
        val activePlacements = activeHomePlacements(state)
        val blockedCells = activeWidgetBlockedCells(state)
        val updatedPlacements = if (state.launcherMode == LauncherMode.HOME_ONLY) {
            LauncherLayoutEngine.reorderHomeOnly(
                currentPlacements = activePlacements,
                app = app,
                source = source,
                sourceHomeItem = sourceHomeItem,
                targetPage = targetPage,
                targetColumn = targetColumn,
                targetRow = targetRow,
                gridSize = state.homeGridSize,
                autoArrange = state.autoArrangeHomeOnly,
                blockedCells = blockedCells,
            )
        } else {
            LauncherLayoutEngine.moveOrPlaceOnHome(
                currentPlacements = activePlacements,
                app = app,
                source = source,
                sourceHomeItem = sourceHomeItem,
                targetPage = targetPage,
                targetColumn = targetColumn,
                targetRow = targetRow,
                gridSize = state.homeGridSize,
                blockedCells = blockedCells,
            )
        }

        val nextEmptyPages = if (state.launcherMode == LauncherMode.HOME_ONLY && state.autoArrangeHomeOnly) {
            emptySet()
        } else {
            explicitEmptyPagesFlow.value
                .filter { pageIdx -> updatedPlacements.none { it.page == pageIdx } }
                .toSet()
        }
        explicitEmptyPagesFlow.value = nextEmptyPages

        viewModelScope.launch {
            saveActiveHomePlacements(state.launcherMode, updatedPlacements)
            preferencesRepository.setExplicitEmptyPages(nextEmptyPages)
            if (source == DragSource.DOCK && sourceDockIndex != null) {
                val updatedDock = currentDockSlotKeys().toMutableList()
                val safeIdx = sourceDockIndex.coerceIn(0, LauncherPreferencesRepository.MAX_DOCK_APPS - 1)
                updatedDock[safeIdx] = null
                preferencesRepository.setDockSlots(updatedDock)
            }
        }
    }

    fun dropOnDockSlot(
        app: AppInfo,
        source: DragSource,
        sourceHomeItem: HomeItemPlacement?,
        sourceDockIndex: Int?,
        targetSlotIndex: Int,
    ) {
        val state = uiState.value
        val currentSlots = currentDockSlotKeys()
        val blockedCells = activeWidgetBlockedCells(state)
        val outcome = LauncherLayoutEngine.placeOnDockSlot(
            currentSlotKeys = currentSlots,
            allApps = state.allApps,
            app = app,
            source = source,
            sourceDockIndex = sourceDockIndex,
            targetSlotIndex = targetSlotIndex,
        )

        viewModelScope.launch {
            preferencesRepository.setDockSlots(outcome.updatedDockSlots)
            if (source == DragSource.HOME && sourceHomeItem != null) {
                val activePlacements = activeHomePlacements(state)
                val updatedHome = if (state.launcherMode == LauncherMode.HOME_ONLY) {
                    if (outcome.swappedOutAppKey != null) {
                        val swappedApp = LauncherLayoutEngine.findAppByKeyOrPackage(
                            allApps = state.allApps,
                            componentKey = outcome.swappedOutAppKey,
                            packageName = outcome.swappedOutAppKey,
                        )
                        if (swappedApp != null) {
                            LauncherLayoutEngine.replaceInHomeOnly(
                                currentPlacements = activePlacements,
                                sourceHomeItem = sourceHomeItem,
                                replacementApp = swappedApp,
                                gridSize = state.homeGridSize,
                                autoArrange = state.autoArrangeHomeOnly,
                                blockedCells = blockedCells,
                            )
                        } else {
                            val removed = LauncherLayoutEngine.removeFromHome(activePlacements, sourceHomeItem)
                            if (state.autoArrangeHomeOnly) {
                                LauncherLayoutEngine.compactHomeOnlyPlacements(
                                    orderedPlacements = removed.sortedWith(
                                        compareBy({ it.page }, { it.row }, { it.column })
                                    ),
                                    gridSize = state.homeGridSize,
                                    blockedCells = blockedCells,
                                )
                            } else {
                                removed
                            }
                        }
                    } else {
                        val removed = LauncherLayoutEngine.removeFromHome(activePlacements, sourceHomeItem)
                        if (state.autoArrangeHomeOnly) {
                            LauncherLayoutEngine.compactHomeOnlyPlacements(
                                orderedPlacements = removed.sortedWith(
                                    compareBy({ it.page }, { it.row }, { it.column })
                                ),
                                gridSize = state.homeGridSize,
                                blockedCells = blockedCells,
                            )
                        } else {
                            removed
                        }
                    }
                } else if (outcome.swappedOutAppKey != null) {
                    val swappedApp = LauncherLayoutEngine.findAppByKeyOrPackage(
                        allApps = state.allApps,
                        componentKey = outcome.swappedOutAppKey,
                        packageName = outcome.swappedOutAppKey,
                    )
                    val withoutSource = LauncherLayoutEngine.removeFromHome(activePlacements, sourceHomeItem)
                    if (swappedApp != null) {
                        LauncherLayoutEngine.moveOrPlaceOnHome(
                            currentPlacements = withoutSource,
                            app = swappedApp,
                            source = DragSource.DOCK,
                            sourceHomeItem = null,
                            targetPage = sourceHomeItem.page,
                            targetColumn = sourceHomeItem.column,
                            targetRow = sourceHomeItem.row,
                            gridSize = state.homeGridSize,
                            blockedCells = blockedCells,
                        )
                    } else {
                        withoutSource
                    }
                } else {
                    LauncherLayoutEngine.removeFromHome(activePlacements, sourceHomeItem)
                }
                saveActiveHomePlacements(state.launcherMode, updatedHome)
            }
        }
    }

    fun removeFromHome(homeItem: HomeItemPlacement) {
        val state = uiState.value
        val activePlacements = activeHomePlacements(state)
        val blockedCells = activeWidgetBlockedCells(state)
        val removed = LauncherLayoutEngine.removeFromHome(activePlacements, homeItem)
        val updated = if (state.launcherMode == LauncherMode.HOME_ONLY && state.autoArrangeHomeOnly) {
            LauncherLayoutEngine.compactHomeOnlyPlacements(
                orderedPlacements = removed.sortedWith(
                    compareBy({ it.page }, { it.row }, { it.column })
                ),
                gridSize = state.homeGridSize,
                blockedCells = blockedCells,
            )
        } else {
            removed
        }
        viewModelScope.launch {
            saveActiveHomePlacements(state.launcherMode, updated)
        }
    }

    fun addAppToHome(
        app: AppInfo,
        preferredPage: Int = 0,
    ) {
        val state = uiState.value
        if (state.launcherMode == LauncherMode.HOME_ONLY) return
        val activePlacements = activeHomePlacements(state)
        val blockedCells = activeWidgetBlockedCells(state)
        val updated = LauncherLayoutEngine.addAppToHome(
            currentPlacements = activePlacements,
            app = app,
            preferredPage = preferredPage,
            gridSize = state.homeGridSize,
            blockedCells = blockedCells,
        )
        val nextEmptyPages = explicitEmptyPagesFlow.value
            .filter { pageIdx -> updated.none { it.page == pageIdx } }
            .toSet()
        explicitEmptyPagesFlow.value = nextEmptyPages
        viewModelScope.launch {
            saveActiveHomePlacements(state.launcherMode, updated)
            preferencesRepository.setExplicitEmptyPages(nextEmptyPages)
        }
    }

    fun onHomePressed() {
        if (isCapturingBlurWallpaperFlow.value) {
            cancelBlurWallpaperCapture()
        }
        selectedAppForMenuFlow.value = null
        isSettingsOpenFlow.value = false
        isDrawerOpenFlow.value = false
        homeNavigationStateFlow.value = HomeNavigationState.Home
        searchQueryFlow.value = ""
        pagerResetTriggerFlow.update { it + 1 }
    }

    private fun currentDockSlotKeys(): List<String?> {
        return uiState.value.dockSlots.map { it?.componentKey }
    }

    private fun activeHomePlacements(state: LauncherUiState): List<HomeItemPlacement> {
        return when (state.launcherMode) {
            LauncherMode.APP_DRAWER -> state.homeItems.map { it.placement }
            LauncherMode.HOME_ONLY -> state.homeOnlyItems.map { it.placement }
        }
    }

    private fun activeWidgetPlacements(state: LauncherUiState): List<WidgetPlacement> {
        return when (state.launcherMode) {
            LauncherMode.APP_DRAWER -> state.homeWidgets.map { it.toPlacement() }
            LauncherMode.HOME_ONLY -> state.homeOnlyWidgets.map { it.toPlacement() }
        }
    }

    private fun activeWidgetBlockedCells(state: LauncherUiState): Set<Triple<Int, Int, Int>> {
        if (!debugFlags.value.experimentalWidgetsEnabled) return emptySet()
        val widgets = activeWidgetPlacements(state)
        if (widgets.isEmpty()) return emptySet()
        return LauncherLayoutEngine.widgetOccupiedCells(widgets, state.homeGridSize)
    }

    private suspend fun saveActiveHomePlacements(
        mode: LauncherMode,
        placements: List<HomeItemPlacement>,
    ) {
        when (mode) {
            LauncherMode.APP_DRAWER -> preferencesRepository.setHomeItems(placements)
            LauncherMode.HOME_ONLY -> preferencesRepository.setHomeOnlyItems(placements)
        }
    }

    private suspend fun saveActiveWidgetPlacements(
        mode: LauncherMode,
        widgets: List<WidgetPlacement>,
    ) {
        when (mode) {
            LauncherMode.APP_DRAWER -> preferencesRepository.setHomeWidgets(widgets)
            LauncherMode.HOME_ONLY -> preferencesRepository.setHomeOnlyWidgets(widgets)
        }
    }

    private fun resolveDockSlots(
        allApps: List<AppInfo>,
        defaultDockApps: List<AppInfo>,
        savedDockSlots: List<String?>?,
    ): List<AppInfo?> {
        if (allApps.isEmpty()) return List(LauncherPreferencesRepository.MAX_DOCK_APPS) { null }

        if (savedDockSlots != null) {
            return List(LauncherPreferencesRepository.MAX_DOCK_APPS) { index ->
                val key = savedDockSlots.getOrNull(index) ?: return@List null
                LauncherLayoutEngine.findAppByKeyOrPackage(allApps, key, key)
            }
        }

        val defaults = defaultDockApps.take(LauncherPreferencesRepository.MAX_DOCK_APPS)
        return List(LauncherPreferencesRepository.MAX_DOCK_APPS) { index ->
            defaults.getOrNull(index)
        }
    }

    private companion object {
        const val UI_BLUR_PREFS_NAME = "repixel_ui_blur_prefs"
        const val KEY_BLUR_GLOBAL_WALLPAPER_IN_DRAWER_MODE = "blur_global_wallpaper_in_drawer_mode"
        const val KEY_USE_OWN_WALLPAPER_WITHOUT_SYSTEM_ZOOM = "use_own_wallpaper_without_system_zoom"
        const val UI_SHAPE_PREFS_NAME = "repixel_ui_shape_prefs"
        const val KEY_CUSTOM_SHAPE_PREFIX = "custom_shape_"
        const val KEY_REI_CUSTOM_SHAPE_PREFIX = "rei_custom_shape_"
        const val KEY_REI_ENABLED = "rei_enabled"
        const val KEY_REI_SEED = "rei_seed"
        const val KEY_REI_BASE_SHAPE_PROBABILITY = "rei_base_shape_probability"
        const val KEY_REI_BASE_SHAPE = "rei_base_shape"
        const val KEY_REI_ENABLED_ACCENT_SHAPES = "rei_enabled_accent_shapes"
        const val KEY_REI_MANUALLY_DISABLED_ACCENT_SHAPES = "rei_manually_disabled_accent_shapes"
        const val KEY_REI_ENABLED_SHAPES = "rei_enabled_shapes"
        const val KEY_REI_CATEGORY_SHAPES_ENABLED = "rei_category_shapes_enabled"
        const val KEY_REI_CATEGORY_SHAPES_CONFIG = "rei_category_shapes_config"
        const val KEY_REI_SHAPE_PHYSICS_ENABLED = "rei_shape_physics_enabled"
        const val KEY_DEBUG_OPTIMIZED_DRAWER_OPACITY = "debug_optimized_drawer_opacity"
        const val KEY_DEBUG_EXPERIMENTAL_WIDGETS = "debug_experimental_widgets_enabled"
        const val KEY_DEBUG_NEW_CONTEXTUAL_MENU = "debug_new_contextual_menu_enabled"
        const val KEY_DEBUG_ICON_DARK_BEVEL_OPACITY = "debug_icon_dark_bevel_opacity"
        const val KEY_DEBUG_FUZZY_SEARCH_ENABLED = "debug_fuzzy_search_enabled"
        const val KEY_DEBUG_FUZZY_MIN_QUERY_LENGTH = "debug_fuzzy_min_query_length"
        const val KEY_DEBUG_FUZZY_MAX_EDITS = "debug_fuzzy_max_edits"
        const val KEY_DEBUG_OWN_WALLPAPER_RESUME_SCALE = "debug_own_wallpaper_resume_scale"
        const val KEY_DEBUG_USE_PIXEL_SYSTEM_PALETTE = "debug_use_pixel_system_palette"
        const val DEFAULT_REI_SEED = 0x5245504958454C4CL
        const val DEFAULT_REI_BASE_SHAPE_PROBABILITY = 90
        const val INITIAL_WARMUP_CONCURRENCY = 4
    }
}
