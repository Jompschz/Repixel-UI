package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.InstalledAppsRepository
import com.example.data.LauncherLayoutEngine
import com.example.data.LauncherPreferencesRepository
import com.example.data.WallpaperBlurCache
import com.example.data.WallpaperBlurSnapshot
import com.example.model.AppIconSizeOption
import com.example.model.AppInfo
import com.example.model.DragSource
import com.example.model.HomeGridSize
import com.example.model.HomeItemPlacement
import com.example.model.HomeNavigationState
import com.example.model.IconBevelStrength
import com.example.model.InvocationHaloStyle
import com.example.model.LauncherMode
import com.example.model.LauncherUiState
import com.example.model.ProcessedAppIcon
import com.example.model.SearchSpherePosition
import com.example.model.ThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LauncherViewModel(
    application: Application,
) : AndroidViewModel(application) {

    private val appsRepository = InstalledAppsRepository(application)
    private val preferencesRepository = LauncherPreferencesRepository(application)
    private val wallpaperBlurCache = WallpaperBlurCache(application)

    private val customWallpaperOverrideFlow = MutableStateFlow(false)
    private val realBlurEnabledFlow = MutableStateFlow(false)

    val wallpaperBlurState: StateFlow<WallpaperBlurSnapshot> = wallpaperBlurCache.snapshot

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

    private data class NavigationFlags(
        val isDrawerOpen: Boolean,
        val isSettingsOpen: Boolean,
        val isCapturingBlurWallpaper: Boolean,
        val isDefaultLauncher: Boolean,
        val selectedAppForMenu: AppInfo?,
        val pagerResetTrigger: Int,
        val homeNavigationState: HomeNavigationState,
        val explicitEmptyPages: Set<Int>,
    )

    private data class PreferencesSnapshot(
        val mode: LauncherMode,
        val gridSize: HomeGridSize,
        val iconSizeOption: AppIconSizeOption,
        val showHomeAppLabels: Boolean,
        val showDrawerAppLabels: Boolean,
        val enhancedIconsEnabled: Boolean,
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
        val invocationHaloEnabled: Boolean,
        val invocationHaloStyle: InvocationHaloStyle,
        val nativeDrawerBlurEnabled: Boolean,
        val realBlurEnabled: Boolean,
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
        ) { selectedApp, pagerReset, navState, emptyPages ->
            listOf(selectedApp, pagerReset, navState, emptyPages)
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
        )
    }

    private val extraPrefsFlow = combine(
        preferencesRepository.pixelEdgeEnabled,
        preferencesRepository.themeMode,
        preferencesRepository.dynamicColorEnabled,
        preferencesRepository.invocationHaloEnabled,
        combine(
            preferencesRepository.invocationHaloStyle,
            preferencesRepository.nativeDrawerBlurEnabled,
            preferencesRepository.realBlurEnabled,
        ) { haloStyle, nativeDrawerBlur, realBlurEnabled ->
            Triple(haloStyle, nativeDrawerBlur, realBlurEnabled)
        },
    ) { pixelEdgeEnabled, themeMode, dynamicColorEnabled, haloEnabled, haloAndBlur ->
        listOf(
            pixelEdgeEnabled,
            themeMode,
            dynamicColorEnabled,
            haloEnabled,
            haloAndBlur.first,
            haloAndBlur.second,
            haloAndBlur.third,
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
            ) { enhancedIconsEnabled, iconBevelStrength, iconBevelSoftGlowEnabled ->
                Triple(enhancedIconsEnabled, iconBevelStrength, iconBevelSoftGlowEnabled)
            },
        ) { showDockBackground, searchSpherePosition, hapticsEnabled, iconStyle ->
            listOf(
                showDockBackground,
                searchSpherePosition,
                hapticsEnabled,
                iconStyle.first,
                iconStyle.second,
                iconStyle.third,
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
        )
    }

    private val layoutPrefsFlow = combine(
        preferencesRepository.dockSlots,
        preferencesRepository.homeItems,
        preferencesRepository.homeOnlyItems,
        preferencesRepository.defaultHomePage,
    ) { savedDockSlots, homeItems, homeOnlyItems, defaultHomePage ->
        listOf(savedDockSlots, homeItems, homeOnlyItems, defaultHomePage)
    }

    @Suppress("UNCHECKED_CAST")
    private val preferencesSnapshotFlow = combine(
        displayPrefsFlow,
        extraPrefsFlow,
        layoutPrefsFlow,
    ) { display, extra, layout ->
        PreferencesSnapshot(
            mode = display[0] as LauncherMode,
            gridSize = display[1] as HomeGridSize,
            iconSizeOption = display[2] as AppIconSizeOption,
            showHomeAppLabels = display[3] as Boolean,
            showDrawerAppLabels = display[10] as Boolean,
            enhancedIconsEnabled = display[7] as Boolean,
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
            invocationHaloEnabled = extra[3] as Boolean,
            invocationHaloStyle = extra[4] as InvocationHaloStyle,
            nativeDrawerBlurEnabled = extra[5] as Boolean,
            realBlurEnabled = extra[6] as Boolean,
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
        val resolvedHomeItems = LauncherLayoutEngine.resolveHomeItems(
            placements = effectiveRawHomeItems,
            allApps = allApps,
            gridSize = prefs.gridSize,
        )
        val resolvedHomeOnlyItems = LauncherLayoutEngine.resolveHomeOnlyItems(
            savedPlacements = effectiveRawHomeOnlyItems,
            allApps = allApps,
            gridSize = prefs.gridSize,
            dockComponentKeys = dockComponentKeys,
        )

        val activePlacements = if (prefs.mode == LauncherMode.HOME_ONLY) {
            resolvedHomeOnlyItems.map { it.placement }
        } else {
            resolvedHomeItems.map { it.placement }
        }
        val activePageCount = LauncherLayoutEngine.resolveTotalPageCount(
            placements = activePlacements,
            explicitEmptyPages = nav.explicitEmptyPages,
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
            searchQuery = query,
            launcherMode = prefs.mode,
            homeGridSize = prefs.gridSize,
            appIconSizeOption = prefs.iconSizeOption,
            showHomeAppLabels = prefs.showHomeAppLabels,
            showDrawerAppLabels = prefs.showDrawerAppLabels,
            enhancedIconsEnabled = prefs.enhancedIconsEnabled,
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
            explicitEmptyPages = nav.explicitEmptyPages,
            invocationHaloEnabled = prefs.invocationHaloEnabled,
            invocationHaloStyle = prefs.invocationHaloStyle,
            nativeDrawerBlurEnabled = prefs.nativeDrawerBlurEnabled,
            realBlurEnabled = prefs.realBlurEnabled,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LauncherUiState(),
    )

    init {
        refreshInstalledApps()
        refreshDefaultLauncherStatus()
        viewModelScope.launch {
            preferencesRepository.customWallpaperBlurOverride.collect { overrideEnabled ->
                customWallpaperOverrideFlow.value = overrideEnabled
                wallpaperBlurCache.refreshIfNeeded(
                    useCustomOverride = overrideEnabled,
                    realBlurEnabled = realBlurEnabledFlow.value,
                    force = true,
                )
            }
        }
        viewModelScope.launch {
            preferencesRepository.realBlurEnabled.collect { enabled ->
                realBlurEnabledFlow.value = enabled
                wallpaperBlurCache.refreshIfNeeded(
                    useCustomOverride = customWallpaperOverrideFlow.value,
                    realBlurEnabled = enabled,
                    force = true,
                )
            }
        }
        viewModelScope.launch {
            appsRepository.observePackageChanges().collect {
                refreshInstalledApps()
                refreshDefaultLauncherStatus()
            }
        }
        viewModelScope.launch {
            wallpaperBlurCache.observeWallpaperChanges().collect {
                wallpaperBlurCache.refreshIfNeeded(
                    useCustomOverride = customWallpaperOverrideFlow.value,
                    realBlurEnabled = realBlurEnabledFlow.value,
                    force = true,
                )
            }
        }
    }

    private var iconPreloadJob: Job? = null

    fun refreshInstalledApps() {
        viewModelScope.launch {
            val apps = appsRepository.loadLaunchableApps()
            val resolvedDefaultDock = appsRepository.resolveDefaultDockApps(apps)
            val appsChanged = allAppsFlow.value != apps ||
                defaultDockAppsFlow.value != resolvedDefaultDock ||
                isLoadingFlow.value
            if (appsChanged) {
                allAppsFlow.value = apps
                defaultDockAppsFlow.value = resolvedDefaultDock
                isLoadingFlow.value = false
            }
            if (apps.isNotEmpty()) {
                scheduleIconPreload(apps, resolvedDefaultDock)
            }
        }
    }

    private fun scheduleIconPreload(apps: List<AppInfo>, defaultDock: List<AppInfo>) {
        if (apps.isEmpty()) return
        val state = uiState.value
        val priorityKeys = buildSet {
            state.dockSlots.forEach { if (it != null) add(it.componentKey) }
            defaultDock.forEach { add(it.componentKey) }
            state.homeItems.forEach { add(it.app.componentKey) }
        }
        val prioritizedApps = buildList(apps.size) {
            apps.forEach { if (it.componentKey in priorityKeys) add(it) }
            apps.forEach { if (it.componentKey !in priorityKeys) add(it) }
        }
        iconPreloadJob?.cancel()
        iconPreloadJob = viewModelScope.launch {
            appsRepository.preloadIcons(prioritizedApps)
        }
    }

    fun refreshDefaultLauncherStatus() {
        isDefaultLauncherFlow.value = appsRepository.isDefaultLauncher()
    }

    fun refreshWallpaperBlur(
        screenWidthPx: Int = 0,
        screenHeightPx: Int = 0,
        force: Boolean = false,
    ) {
        viewModelScope.launch {
            wallpaperBlurCache.refreshIfNeeded(
                useCustomOverride = customWallpaperOverrideFlow.value,
                screenWidthPx = screenWidthPx,
                screenHeightPx = screenHeightPx,
                force = force,
                realBlurEnabled = realBlurEnabledFlow.value,
            )
        }
    }

    fun onWallpaperPermissionGranted() {
        refreshWallpaperBlur(force = true)
    }

    fun setRealBlurEnabled(enabled: Boolean) {
        realBlurEnabledFlow.value = enabled
        viewModelScope.launch {
            preferencesRepository.setRealBlurEnabled(enabled)
            wallpaperBlurCache.refreshIfNeeded(
                useCustomOverride = customWallpaperOverrideFlow.value,
                force = true,
                realBlurEnabled = enabled,
            )
        }
    }

    fun startBlurWallpaperCapture() {
        selectedAppForMenuFlow.value = null
        isDrawerOpenFlow.value = false
        isCapturingBlurWallpaperFlow.value = true
    }

    fun cancelBlurWallpaperCapture() {
        isCapturingBlurWallpaperFlow.value = false
        if (!wallpaperBlurCache.hasSavedBlurWallpaper()) {
            setRealBlurEnabled(false)
        }
    }

    fun onBlurPermissionDenied() {
        isCapturingBlurWallpaperFlow.value = false
        if (!wallpaperBlurCache.hasSavedBlurWallpaper()) {
            setRealBlurEnabled(false)
        }
    }

    suspend fun completeBlurWallpaperCapture(screenshotUri: Uri): Boolean {
        val saved = wallpaperBlurCache.saveCapturedBlurWallpaperUri(
            uri = screenshotUri,
            enableRealBlur = true,
        )
        if (saved) {
            realBlurEnabledFlow.value = true
            preferencesRepository.setRealBlurEnabled(true)
            isCapturingBlurWallpaperFlow.value = false
        }
        return saved
    }

    fun setCustomWallpaperBlurOverride(enabled: Boolean) {
        customWallpaperOverrideFlow.value = enabled
        viewModelScope.launch {
            preferencesRepository.setCustomWallpaperBlurOverride(enabled)
            wallpaperBlurCache.refreshIfNeeded(
                useCustomOverride = enabled,
                force = true,
                realBlurEnabled = realBlurEnabledFlow.value,
            )
        }
    }

    fun setCustomBlurWallpaper(uri: Uri) {
        customWallpaperOverrideFlow.value = true
        viewModelScope.launch {
            preferencesRepository.setCustomWallpaperBlurOverride(true)
            wallpaperBlurCache.setCustomWallpaperUri(uri, enableOverride = true)
        }
    }

    fun clearCustomBlurWallpaper() {
        customWallpaperOverrideFlow.value = false
        viewModelScope.launch {
            preferencesRepository.setCustomWallpaperBlurOverride(false)
            wallpaperBlurCache.clearCustomWallpaper()
        }
    }

    suspend fun loadIcon(app: AppInfo): ProcessedAppIcon? = appsRepository.loadAppIcon(app)

    fun getCachedIcon(app: AppInfo): ProcessedAppIcon? = appsRepository.getCachedIcon(app.componentKey)

    fun launchApp(app: AppInfo): Boolean {
        val launched = appsRepository.launchApp(app)
        if (launched) {
            selectedAppForMenuFlow.value = null
            isDrawerOpenFlow.value = false
            searchQueryFlow.value = ""
        }
        return launched
    }

    fun onSearchQueryChanged(query: String) {
        searchQueryFlow.value = query
    }

    fun openDrawer() {
        if (!isSettingsOpenFlow.value) {
            homeNavigationStateFlow.value = HomeNavigationState.Home
            explicitEmptyPagesFlow.value = emptySet()
            isDrawerOpenFlow.value = true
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
        } else {
            explicitEmptyPagesFlow.value = emptySet()
        }
        homeNavigationStateFlow.value = nextState
    }

    fun setDefaultHomePage(page: Int) {
        val state = uiState.value
        val activePlacements = activeHomePlacements(state)
        val totalPages = LauncherLayoutEngine.resolveTotalPageCount(
            placements = activePlacements,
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
        val totalPages = LauncherLayoutEngine.resolveTotalPageCount(
            placements = activePlacements,
            explicitEmptyPages = state.explicitEmptyPages,
        )
        val result = LauncherLayoutEngine.reorderHomePages(
            placements = activePlacements,
            fromPage = fromPage,
            toPage = toPage,
            totalPageCount = totalPages,
            defaultHomePage = state.defaultHomePage,
            explicitEmptyPages = state.explicitEmptyPages,
            isHomeOnly = state.launcherMode == LauncherMode.HOME_ONLY,
            gridSize = state.homeGridSize,
        )
        explicitEmptyPagesFlow.value = result.updatedExplicitEmptyPages
        viewModelScope.launch {
            saveActiveHomePlacements(state.launcherMode, result.updatedPlacements)
            preferencesRepository.setDefaultHomePage(result.updatedDefaultHomePage)
        }
    }

    fun addEmptyHomePage(): Int {
        val state = uiState.value
        val activePlacements = activeHomePlacements(state)
        val result = LauncherLayoutEngine.addEmptyHomePage(
            placements = activePlacements,
            defaultHomePage = state.defaultHomePage,
            explicitEmptyPages = state.explicitEmptyPages,
        )
        explicitEmptyPagesFlow.value = result.updatedExplicitEmptyPages
        return result.updatedPageCount - 1
    }

    fun deleteEmptyHomePage(targetPage: Int) {
        val state = uiState.value
        val activePlacements = activeHomePlacements(state)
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
        explicitEmptyPagesFlow.value = result.updatedExplicitEmptyPages
        viewModelScope.launch {
            saveActiveHomePlacements(state.launcherMode, result.updatedPlacements)
            preferencesRepository.setDefaultHomePage(result.updatedDefaultHomePage)
        }
    }

    fun openSettings() {
        selectedAppForMenuFlow.value = null
        isDrawerOpenFlow.value = false
        refreshDefaultLauncherStatus()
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
        viewModelScope.launch {
            preferencesRepository.setThemeMode(themeMode)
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

    fun setNativeDrawerBlurEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setNativeDrawerBlurEnabled(enabled)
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
        val finalizedPlacements = if (mode == LauncherMode.HOME_ONLY) {
            LauncherLayoutEngine.compactHomeOnlyPlacements(committedPlacements, state.homeGridSize)
        } else {
            LauncherLayoutEngine.removeEmptyPages(committedPlacements)
        }

        // Apply immediately so the atomic drag->grid handoff never flashes stale DataStore positions
        pendingHomePlacementsFlow.value = mode to finalizedPlacements

        viewModelScope.launch {
            explicitEmptyPagesFlow.update { emptySet ->
                emptySet.filter { pageIdx -> finalizedPlacements.none { it.page == pageIdx } }.toSet()
            }
            saveActiveHomePlacements(mode, finalizedPlacements)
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
            )
        }

        viewModelScope.launch {
            explicitEmptyPagesFlow.update { emptySet ->
                emptySet.filter { pageIdx -> updatedPlacements.none { it.page == pageIdx } }.toSet()
            }
            saveActiveHomePlacements(state.launcherMode, updatedPlacements)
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
                            )
                        } else {
                            LauncherLayoutEngine.compactHomeOnlyPlacements(
                                orderedPlacements = LauncherLayoutEngine.removeFromHome(activePlacements, sourceHomeItem),
                                gridSize = state.homeGridSize,
                            )
                        }
                    } else {
                        LauncherLayoutEngine.compactHomeOnlyPlacements(
                            orderedPlacements = LauncherLayoutEngine.removeFromHome(activePlacements, sourceHomeItem),
                            gridSize = state.homeGridSize,
                        )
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
        val removed = LauncherLayoutEngine.removeFromHome(activePlacements, homeItem)
        val updated = if (state.launcherMode == LauncherMode.HOME_ONLY) {
            LauncherLayoutEngine.compactHomeOnlyPlacements(removed, state.homeGridSize)
        } else {
            removed
        }
        viewModelScope.launch {
            saveActiveHomePlacements(state.launcherMode, updated)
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
        explicitEmptyPagesFlow.value = emptySet()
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

    private suspend fun saveActiveHomePlacements(
        mode: LauncherMode,
        placements: List<HomeItemPlacement>,
    ) {
        when (mode) {
            LauncherMode.APP_DRAWER -> preferencesRepository.setHomeItems(placements)
            LauncherMode.HOME_ONLY -> preferencesRepository.setHomeOnlyItems(placements)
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
}
