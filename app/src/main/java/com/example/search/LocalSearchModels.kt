package com.example.search

import android.os.UserHandle
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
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
    SHORTCUTS(displayOrder = 1),
    SETTINGS(displayOrder = 2),
    CONTACTS(displayOrder = 3),
    FILES(displayOrder = 4),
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
    data class Shortcut(
        val shortcutId: String,
        val packageName: String,
        val appLabel: String,
        val label: String,
        val icon: ImageBitmap? = null,
        val userHandle: UserHandle? = null,
        override val score: Int = 0,
        override val id: String = "shortcut:$packageName:$shortcutId",
        override val title: String = label,
        override val subtitle: String? = appLabel,
    ) : LocalSearchResult {
        override val source: LocalSearchSource = LocalSearchSource.SHORTCUTS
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

/**
 * Destination category for an entry persisted in the local search opened-destination history.
 */
enum class SearchHistoryDestinationType {
    APP,
    SETTING,
}

/**
 * Represents a real destination previously opened from local search (never raw typed query text).
 */
@Immutable
data class SearchHistoryEntry(
    val type: SearchHistoryDestinationType,
    val label: String,
    val target: String,
    val fallbackTarget: String? = null,
    val packageName: String? = null,
) {
    val dedupeKey: String
        get() = when (type) {
            SearchHistoryDestinationType.APP -> {
                val appId = packageName?.trim()?.takeIf { it.isNotEmpty() } ?: target.trim()
                "APP:$appId"
            }
            SearchHistoryDestinationType.SETTING -> "SETTING:${target.trim()}"
        }
}

/**
 * Persisted reference to a recently launched app shortcut from local search.
 */
@Immutable
data class RecentShortcutEntry(
    val packageName: String,
    val shortcutId: String,
    val label: String,
    val appLabel: String,
) {
    val uniqueKey: String
        get() = "${packageName.trim()}:${shortcutId.trim()}"
}
