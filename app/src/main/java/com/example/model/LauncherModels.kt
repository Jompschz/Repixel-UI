package com.example.model

import android.appwidget.AppWidgetProviderInfo
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import com.example.search.RecentShortcutEntry
import com.example.search.SearchHistoryEntry
import java.util.UUID

enum class LauncherMode {
    APP_DRAWER,
    HOME_ONLY,
}

enum class HomeNavigationState {
    Home,
    EditGrid,
    PageOverviewCarousel,
}

enum class SearchSpherePosition {
    LEFT,
    RIGHT,
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class InvocationHaloStyle {
    MONET,
    VIBRANT_GRADIENT,
}

enum class HomeGridSize(
    val columns: Int,
    val rows: Int,
    val label: String,
) {
    GRID_4X6(columns = 4, rows = 6, label = "4x6"),
    GRID_4X7(columns = 4, rows = 7, label = "4x7"),
    GRID_5X6(columns = 5, rows = 6, label = "5x6");

    val itemsPerPage: Int
        get() = columns * rows
}

enum class AppIconSizeOption(val sizeDp: Int) {
    SMALL(56),
    MEDIUM(64),
    LARGE(72),
}

enum class IconBevelStrength(val strokeWidthDp: Float) {
    LOW(0.95f),
    BALANCED(1.35f),
    MEDIUM(1.75f),
    ;

    companion object {
        fun fromPersistedName(rawName: String?): IconBevelStrength = when (rawName) {
            "BALANCED", "INTERMEDIATE" -> BALANCED
            "MEDIUM", "HIGH", "HARD" -> MEDIUM
            "LOW", "SOFT" -> LOW
            else -> LOW
        }
    }
}

enum class IconShape(val visualScale: Float) {
    CIRCLE(visualScale = 1.00f),
    SQUIRCLE(visualScale = 0.99f),
    COOKIE_6_SIDED(visualScale = 1.09f),
    COOKIE_12_SIDED(visualScale = 1.07f),
    ROUNDED_HEXAGON(visualScale = 1.04f),
    SLANTED_PILL(visualScale = 1.04f),
    ;

    companion object {
        val DEFAULT_BASE_SHAPE: IconShape = SQUIRCLE

        /**
         * Safely resolves a persisted [IconShape] name, migrating legacy shape identifiers
         * (`PILL_ARCH` -> [ROUNDED_HEXAGON], `COOKIE_4_SIDED` -> [COOKIE_6_SIDED],
         * `CLOVER_4_LEAF` / `SOFT_DIAMOND` / `DIAMOND` -> [COOKIE_12_SIDED],
         * `TEARDROP` -> [SLANTED_PILL]) and falling back to [DEFAULT_BASE_SHAPE] ([SQUIRCLE])
         * on first launch or unknown values instead of throwing.
         */
        fun fromPersistedName(rawName: String?): IconShape = when (rawName) {
            "PILL_ARCH" -> ROUNDED_HEXAGON
            "COOKIE_4_SIDED" -> COOKIE_6_SIDED
            "CLOVER_4_LEAF", "SOFT_DIAMOND", "DIAMOND" -> COOKIE_12_SIDED
            "TEARDROP" -> SLANTED_PILL
            null -> DEFAULT_BASE_SHAPE
            else -> entries.firstOrNull { it.name == rawName } ?: DEFAULT_BASE_SHAPE
        }
        val DEFAULT_REI_DISABLED_ACCENT_SHAPES: Set<IconShape> = setOf(ROUNDED_HEXAGON)

        fun defaultReiEnabledAccentShapes(baseShape: IconShape = DEFAULT_BASE_SHAPE): Set<IconShape> =
            entries.filterTo(LinkedHashSet()) { shape ->
                shape != baseShape && shape !in DEFAULT_REI_DISABLED_ACCENT_SHAPES
            }
    }
}

enum class AppShapeCategory {
    DEFAULT,
    GAME,
    SYSTEM,
    MESSAGING,
}

enum class DynamicIconType {
    NONE,
    CLOCK,
    CALENDAR,
    ;

    companion object {
        val CLOCK_PACKAGES: Set<String> = setOf(
            "com.google.android.deskclock",
            "com.android.deskclock",
            "com.sec.android.app.clockpackage",
            "com.oneplus.deskclock",
            "com.coloros.alarmclock",
            "com.huawei.deskclock",
        )

        val CALENDAR_PACKAGES: Set<String> = setOf(
            "com.google.android.calendar",
            "com.android.calendar",
            "com.samsung.android.calendar",
            "com.xiaomi.calendar",
            "com.oneplus.calendar",
            "com.coloros.calendar",
            "com.huawei.calendar",
            "ws.xsoh.etar",
            "org.fossify.calendar",
            "com.simplemobiletools.calendar",
            "com.simplemobiletools.calendar.pro",
            "com.appgenix.bizcal",
        )

        fun fromPackageName(packageName: String): DynamicIconType = when (packageName) {
            in CLOCK_PACKAGES -> CLOCK
            in CALENDAR_PACKAGES -> CALENDAR
            else -> NONE
        }
    }
}

@Immutable
data class ReiCategoryRule(
    val id: String,
    val name: String = "",
    val builtInCategory: AppShapeCategory? = null,
    val shape: IconShape,
    val enabled: Boolean = true,
    val includedComponentKeys: Set<String> = emptySet(),
    val excludedComponentKeys: Set<String> = emptySet(),
) {
    val isBuiltIn: Boolean get() = builtInCategory != null

    fun matches(
        componentKey: String,
        packageName: String,
        autoCategory: AppShapeCategory,
    ): Boolean {
        val explicitlyExcluded = componentKey in excludedComponentKeys ||
            packageName in excludedComponentKeys
        if (explicitlyExcluded) return false
        val explicitlyIncluded = componentKey in includedComponentKeys ||
            packageName in includedComponentKeys
        if (explicitlyIncluded) return true
        return builtInCategory != null && autoCategory == builtInCategory
    }

    fun matches(app: AppInfo): Boolean = matches(
        componentKey = app.componentKey,
        packageName = app.packageName,
        autoCategory = app.shapeCategory,
    )
}

@Immutable
data class ReiCategoryShapesConfig(
    val rules: List<ReiCategoryRule> = defaultRules(),
) {
    val hasAnyEnabledRule: Boolean
        get() = rules.any { it.enabled }

    fun resolveShapeFor(
        componentKey: String,
        packageName: String,
        autoCategory: AppShapeCategory,
    ): IconShape? {
        for (rule in rules) {
            if (rule.enabled && !rule.isBuiltIn && rule.matches(componentKey, packageName, autoCategory)) {
                return rule.shape
            }
        }
        for (rule in rules) {
            if (rule.enabled &&
                rule.isBuiltIn &&
                (componentKey in rule.includedComponentKeys || packageName in rule.includedComponentKeys) &&
                componentKey !in rule.excludedComponentKeys &&
                packageName !in rule.excludedComponentKeys
            ) {
                return rule.shape
            }
        }
        for (rule in rules) {
            if (rule.enabled && rule.isBuiltIn && rule.matches(componentKey, packageName, autoCategory)) {
                return rule.shape
            }
        }
        return null
    }

    companion object {
        const val ID_GAMES = "builtin_games"
        const val ID_SYSTEM = "builtin_system"
        const val ID_MESSAGING = "builtin_messaging"

        fun defaultRules(): List<ReiCategoryRule> = listOf(
            ReiCategoryRule(
                id = ID_GAMES,
                builtInCategory = AppShapeCategory.GAME,
                shape = IconShape.SQUIRCLE,
            ),
            ReiCategoryRule(
                id = ID_SYSTEM,
                builtInCategory = AppShapeCategory.SYSTEM,
                shape = IconShape.COOKIE_6_SIDED,
            ),
            ReiCategoryRule(
                id = ID_MESSAGING,
                builtInCategory = AppShapeCategory.MESSAGING,
                shape = IconShape.SLANTED_PILL,
            ),
        )
    }
}

enum class IconType {
    ADAPTIVE,
    LEGACY_SOLID,
    LEGACY_TRANSPARENT,
}

@Immutable
data class ProcessedAppIcon(
    val bitmap: ImageBitmap,
    val iconType: IconType,
    val averageColor: Color? = null,
    val dominantColor: Color? = averageColor,
    val isWhiteBorder: Boolean = false,
    val whiteBorderGlyphColor: Color? = null,
)

@Immutable
data class AppInfo(
    val label: String,
    val packageName: String,
    val activityName: String,
    val shapeCategory: AppShapeCategory = AppShapeCategory.DEFAULT,
    val dynamicIconType: DynamicIconType = DynamicIconType.fromPackageName(packageName),
) {
    val componentKey: String
        get() = "$packageName/$activityName"
}

@Immutable
data class HomeItemPlacement(
    val packageName: String,
    val componentKey: String = "",
    val page: Int,
    val column: Int,
    val row: Int,
    val id: String = UUID.randomUUID().toString(),
)

@Immutable
data class ResolvedHomeItem(
    val app: AppInfo,
    val placement: HomeItemPlacement,
) {
    val id: String
        get() = placement.id
}

@Immutable
data class WidgetPlacement(
    val id: String = UUID.randomUUID().toString(),
    val appWidgetId: Int,
    val providerComponentKey: String,
    val sourcePackageName: String,
    val sourceComponentKey: String = "",
    val page: Int,
    val column: Int,
    val row: Int,
    val spanX: Int = 2,
    val spanY: Int = 2,
)

sealed interface CellItem {
    val id: String
    val page: Int
    val row: Int
    val col: Int
    val spanX: Int
    val spanY: Int

    @Immutable
    data class App(
        val resolvedItem: ResolvedHomeItem,
    ) : CellItem {
        override val id: String get() = resolvedItem.id
        override val page: Int get() = resolvedItem.placement.page
        override val row: Int get() = resolvedItem.placement.row
        override val col: Int get() = resolvedItem.placement.column
        override val spanX: Int get() = 1
        override val spanY: Int get() = 1
    }

    @Immutable
    data class Widget(
        override val id: String,
        val appWidgetId: Int,
        val providerInfo: AppWidgetProviderInfo?,
        val providerComponentKey: String,
        val sourcePackageName: String,
        val sourceComponentKey: String = "",
        val label: String = "",
        val sourceApp: AppInfo? = null,
        override val page: Int,
        override val row: Int,
        override val col: Int,
        override val spanX: Int,
        override val spanY: Int,
    ) : CellItem {
        fun toPlacement(): WidgetPlacement = WidgetPlacement(
            id = id,
            appWidgetId = appWidgetId,
            providerComponentKey = providerComponentKey,
            sourcePackageName = sourcePackageName,
            sourceComponentKey = sourceComponentKey,
            page = page,
            column = col,
            row = row,
            spanX = spanX,
            spanY = spanY,
        )
    }
}

@Immutable
data class WidgetResizeBounds(
    val canResizeHorizontal: Boolean,
    val canResizeVertical: Boolean,
    val minSpanX: Int,
    val minSpanY: Int,
    val maxSpanX: Int,
    val maxSpanY: Int,
) {
    val isResizable: Boolean
        get() = canResizeHorizontal || canResizeVertical
}

enum class WidgetResizeEdge {
    LEFT,
    RIGHT,
    TOP,
    BOTTOM,
}

@Immutable
data class WidgetDragState(
    val isDragging: Boolean = false,
    val draggedWidget: CellItem.Widget? = null,
    val fingerPosition: Offset = Offset.Zero,
    val pointerGrabOffsetInWidget: Offset = Offset.Zero,
    val previewPage: Int = 0,
    val previewCol: Int = 0,
    val previewRow: Int = 0,
    val isDropValid: Boolean = true,
)

@Immutable
data class HomeGridLayoutMetrics(
    val gridBoundsInRoot: Rect = Rect.Zero,
    val page: Int = 0,
    val cellWidthPx: Float = 0f,
    val columnSpacingPx: Float = 0f,
    val rowHeightPx: Float = 0f,
) {
    val cellStepXPx: Float get() = cellWidthPx + columnSpacingPx
    val cellStepYPx: Float get() = rowHeightPx
    val isValid: Boolean
        get() = gridBoundsInRoot.width > 0f &&
            gridBoundsInRoot.height > 0f &&
            cellWidthPx > 0f &&
            rowHeightPx > 0f
}

@Immutable
data class WidgetContextMenuState(
    val widget: CellItem.Widget,
    val anchorBounds: Rect,
)

@Immutable
data class HomeContextMenuState(
    val app: AppInfo,
    val placement: HomeItemPlacement? = null,
    val anchorBounds: Rect,
    val dockSlotIndex: Int? = null,
) {
    val isFromHome: Boolean
        get() = placement != null

    val isFromDock: Boolean
        get() = dockSlotIndex != null
}

enum class DragSource {
    DRAWER,
    DOCK,
    HOME,
}

@Immutable
data class DragState(
    val isDragging: Boolean = false,
    val draggedApp: AppInfo? = null,
    val source: DragSource? = null,
    val sourceDockIndex: Int? = null,
    val sourceHomeItem: HomeItemPlacement? = null,
    val fingerPosition: Offset = Offset.Zero,
    val horizontalVelocityPxPerSec: Float = 0f,
)

@Immutable
data class HomeDropImpactEvent(
    val eventId: Long,
    val droppedItemId: String?,
    val droppedAppComponentKey: String,
    val page: Int,
    val targetColumn: Int,
    val targetRow: Int,
)

@Immutable
data class HomeLandingOverlayState(
    val itemId: String,
    val app: AppInfo,
    val source: DragSource,
    val sourceHomeItem: HomeItemPlacement?,
    val sourceDockIndex: Int?,
    val startPosition: Offset,
    val targetPosition: Offset,
    val startVelocityX: Float,
    val committedItems: List<ResolvedHomeItem>,
    val targetPage: Int,
    val targetColumn: Int,
    val targetRow: Int,
)

sealed interface DropTarget {
    data object None : DropTarget
    data object RemoveFromHome : DropTarget
    data class DockSlot(val index: Int) : DropTarget
    data class HomeCell(val page: Int, val column: Int, val row: Int) : DropTarget
}

@Immutable
data class LauncherUiState(
    val isLoading: Boolean = true,
    val allApps: List<AppInfo> = emptyList(),
    val filteredApps: List<AppInfo> = emptyList(),
    val dockApps: List<AppInfo> = emptyList(),
    val dockSlots: List<AppInfo?> = List(4) { null },
    val homeItems: List<ResolvedHomeItem> = emptyList(),
    val homeOnlyItems: List<ResolvedHomeItem> = emptyList(),
    val homeWidgets: List<CellItem.Widget> = emptyList(),
    val homeOnlyWidgets: List<CellItem.Widget> = emptyList(),
    val searchQuery: String = "",
    val launcherMode: LauncherMode = LauncherMode.APP_DRAWER,
    val homeGridSize: HomeGridSize = HomeGridSize.GRID_4X6,
    val appIconSizeOption: AppIconSizeOption = AppIconSizeOption.MEDIUM,
    val showHomeAppLabels: Boolean = false,
    val showDrawerAppLabels: Boolean = true,
    val enhancedIconsEnabled: Boolean = true,
    val themedIconsEnabled: Boolean = false,
    val dynamicIconsEnabled: Boolean = false,
    val iconBevelEnabled: Boolean = false,
    val iconBevelStrength: IconBevelStrength = IconBevelStrength.LOW,
    val iconBevelSoftGlowEnabled: Boolean = false,
    val showDockBackground: Boolean = false,
    val searchSpherePosition: SearchSpherePosition = SearchSpherePosition.LEFT,
    val hapticsEnabled: Boolean = true,
    val pixelEdgeEnabled: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColorEnabled: Boolean = true,
    val isDrawerOpen: Boolean = false,
    val isSettingsOpen: Boolean = false,
    val isDefaultLauncher: Boolean = false,
    val selectedAppForMenu: AppInfo? = null,
    val pagerResetTrigger: Int = 0,
    val homeNavigationState: HomeNavigationState = HomeNavigationState.Home,
    val defaultHomePage: Int = 0,
    val explicitEmptyPages: Set<Int> = emptySet(),
    val autoArrangeHomeOnly: Boolean = false,
    val invocationHaloEnabled: Boolean = false,
    val invocationHaloStyle: InvocationHaloStyle = InvocationHaloStyle.MONET,
    val realBlurEnabled: Boolean = false,
    val hasBlurWallpaper: Boolean = false,
    val isCapturingBlurWallpaper: Boolean = false,
    val isBlurWallpaperOutdated: Boolean = false,
    val showHomeBlurPrompt: Boolean = false,
    val auraSettings: AuraSettings = AuraSettings(),
    val auraSuggestedApps: List<AppInfo> = emptyList(),
    val auraTimeBlock: AuraTimeBlock = AuraTimeBlock.MORNING,
    val auraTotalTrackedLaunches: Int = 0,
    val auraUsageAccessGranted: Boolean = false,
    val contextMenuShortcutsExpanded: Boolean = false,
    val contextMenuHighLuminosity: Boolean = true,
    val recentSearchApps: List<AppInfo> = emptyList(),
    val searchHistory: List<SearchHistoryEntry> = emptyList(),
    val recentSearchShortcuts: List<RecentShortcutEntry> = emptyList(),
) {
    val blurEnabled: Boolean
        get() = realBlurEnabled

    val useBlurredSurfaces: Boolean
        get() = realBlurEnabled && hasBlurWallpaper
}

@Immutable
data class InitialSetupState(
    val isVisible: Boolean = false,
    val progress: Float = 0f,
    val processedCount: Int = 0,
    val totalCount: Int = 0,
    val isReadyToContinue: Boolean = false,
) {
    companion object {
        val Completed = InitialSetupState(
            isVisible = false,
            progress = 1f,
            processedCount = 0,
            totalCount = 0,
            isReadyToContinue = true,
        )
    }
}

