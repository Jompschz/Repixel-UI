package com.example.search

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.model.AppInfo

/**
 * Active presentation mode of the unified Drawer/Search surface in [com.example.model.LauncherMode.APP_DRAWER].
 *
 * - [DRAWER]: Full app drawer grid with Aura suggestions, icon drag-and-drop, and drag-to-dismiss.
 * - [SEARCH]: Dedicated modular local search experience with vertical result scrolling isolated
 *   from drawer drag-to-dismiss.
 */
enum class DrawerSurfaceMode {
    DRAWER,
    SEARCH,
}

/**
 * Modular local search data sources ordered by display priority.
 */
enum class LocalSearchSource(val displayOrder: Int) {
    APPS(displayOrder = 0),
    SETTINGS(displayOrder = 1),
    CONTACTS(displayOrder = 2),
    FILES(displayOrder = 3),
}

/**
 * Polymorphic local search hit emitted by a [LocalSearchProvider].
 */
@Immutable
sealed interface LocalSearchResult {
    val id: String
    val title: String
    val subtitle: String?
    val source: LocalSearchSource
    val score: Int

    @Immutable
    data class App(
        val app: AppInfo,
        override val score: Int = 0,
        override val id: String = "app:${app.componentKey}",
        override val title: String = app.label,
        override val subtitle: String? = null,
    ) : LocalSearchResult {
        override val source: LocalSearchSource = LocalSearchSource.APPS
    }

    @Immutable
    data class Setting(
        val action: String,
        override val title: String,
        override val subtitle: String? = null,
        val icon: ImageVector = Icons.Rounded.Settings,
        val fallbackAction: String? = null,
        override val score: Int = 0,
        override val id: String = "setting:$action",
    ) : LocalSearchResult {
        override val source: LocalSearchSource = LocalSearchSource.SETTINGS
    }

    @Immutable
    data class Contact(
        val lookupKey: String,
        override val title: String,
        override val subtitle: String? = null,
        override val score: Int = 0,
        override val id: String = "contact:$lookupKey",
    ) : LocalSearchResult {
        override val source: LocalSearchSource = LocalSearchSource.CONTACTS
    }

    @Immutable
    data class File(
        val uriString: String,
        val mimeType: String? = null,
        override val title: String,
        override val subtitle: String? = null,
        override val score: Int = 0,
        override val id: String = "file:$uriString",
    ) : LocalSearchResult {
        override val source: LocalSearchSource = LocalSearchSource.FILES
    }
}

/**
 * Grouped results for a single [LocalSearchSource].
 */
@Immutable
data class LocalSearchSection(
    val source: LocalSearchSource,
    val results: List<LocalSearchResult>,
)

/**
 * Immutable snapshot produced by [LocalSearchEngine] for rendering local search results.
 */
@Immutable
data class LocalSearchUiState(
    val query: String = "",
    val sections: List<LocalSearchSection> = emptyList(),
    val activeSources: List<LocalSearchSource> = emptyList(),
    val isSearching: Boolean = false,
) {
    val isEmpty: Boolean
        get() = sections.isEmpty()

    val topAppResult: AppInfo?
        get() = sections
            .asSequence()
            .flatMap { it.results.asSequence() }
            .filterIsInstance<LocalSearchResult.App>()
            .firstOrNull()
            ?.app
}
