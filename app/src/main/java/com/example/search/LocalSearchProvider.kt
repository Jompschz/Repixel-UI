package com.example.search

import com.example.model.AppInfo
import java.text.Normalizer
import java.util.Locale

/**
 * Pluggable local search source contract.
 *
 * New sources (Settings, Contacts, Files, etc.) can be registered into [LocalSearchEngine]
 * without modifying the search UI or drawer container.
 */
interface LocalSearchProvider {
    val source: LocalSearchSource
    val isEnabled: Boolean
    val requiresPermission: Boolean
        get() = false

    fun hasPermission(): Boolean = !requiresPermission

    suspend fun search(query: String): List<LocalSearchResult>
}

/**
 * Active local search provider over installed launcher apps.
 *
 * Performs diacritic- and case-insensitive ranking:
 * exact label > label prefix > word prefix > label substring > package substring.
 */
class InstalledAppsSearchProvider(
    private val appsProvider: () -> List<AppInfo>,
    override val isEnabled: Boolean = true,
) : LocalSearchProvider {
    override val source: LocalSearchSource = LocalSearchSource.APPS

    override suspend fun search(query: String): List<LocalSearchResult> = searchSync(query)

    fun searchSync(query: String): List<LocalSearchResult.App> {
        val apps = appsProvider()
        val normalizedQuery = normalizeSearchText(query)
        if (normalizedQuery.isEmpty()) {
            return apps.map { app -> LocalSearchResult.App(app = app, score = 0) }
        }

        val scored = ArrayList<LocalSearchResult.App>(apps.size)
        for (app in apps) {
            val score = scoreAppMatch(app, normalizedQuery)
            if (score > 0) {
                scored.add(LocalSearchResult.App(app = app, score = score))
            }
        }
        scored.sortWith(
            compareByDescending<LocalSearchResult.App> { it.score }
                .thenBy { it.app.label.lowercase(Locale.ROOT) },
        )
        return scored
    }

    private fun scoreAppMatch(app: AppInfo, normalizedQuery: String): Int {
        val normalizedLabel = normalizeSearchText(app.label)
        if (normalizedLabel == normalizedQuery) return SCORE_EXACT_LABEL
        if (normalizedLabel.startsWith(normalizedQuery)) return SCORE_PREFIX_LABEL

        val words = normalizedLabel.split(WORD_SPLIT_REGEX)
        if (words.any { word -> word.isNotEmpty() && word.startsWith(normalizedQuery) }) {
            return SCORE_WORD_PREFIX_LABEL
        }
        if (normalizedLabel.contains(normalizedQuery)) return SCORE_CONTAINS_LABEL

        val normalizedPackage = app.packageName.lowercase(Locale.ROOT)
        if (normalizedPackage.contains(normalizedQuery)) return SCORE_CONTAINS_PACKAGE

        return 0
    }

    private fun normalizeSearchText(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ""
        val decomposed = Normalizer.normalize(trimmed, Normalizer.Form.NFD)
        return DIACRITICS_REGEX.replace(decomposed, "").lowercase(Locale.ROOT)
    }

    private companion object {
        const val SCORE_EXACT_LABEL = 100
        const val SCORE_PREFIX_LABEL = 80
        const val SCORE_WORD_PREFIX_LABEL = 65
        const val SCORE_CONTAINS_LABEL = 45
        const val SCORE_CONTAINS_PACKAGE = 20

        val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
        val WORD_SPLIT_REGEX = Regex("[\\s._\\-/]+")
    }
}

/**
 * Modular provider placeholder for launcher and system settings search.
 * Disabled by default until settings indexing is enabled.
 */
class SystemSettingsSearchProvider(
    override val isEnabled: Boolean = false,
) : LocalSearchProvider {
    override val source: LocalSearchSource = LocalSearchSource.SETTINGS

    override suspend fun search(query: String): List<LocalSearchResult> = emptyList()
}

/**
 * Modular provider placeholder for local contacts search (optional, runtime-permission gated).
 * Disabled by default until contacts search is enabled by the user.
 */
class ContactsSearchProvider(
    override val isEnabled: Boolean = false,
    private val permissionChecker: () -> Boolean = { false },
) : LocalSearchProvider {
    override val source: LocalSearchSource = LocalSearchSource.CONTACTS
    override val requiresPermission: Boolean = true

    override fun hasPermission(): Boolean = permissionChecker()

    override suspend fun search(query: String): List<LocalSearchResult> = emptyList()
}

/**
 * Modular provider placeholder for local files search (optional, permission/SAF gated).
 * Disabled by default until file indexing is enabled by the user.
 */
class FilesSearchProvider(
    override val isEnabled: Boolean = false,
    private val permissionChecker: () -> Boolean = { false },
) : LocalSearchProvider {
    override val source: LocalSearchSource = LocalSearchSource.FILES
    override val requiresPermission: Boolean = true

    override fun hasPermission(): Boolean = permissionChecker()

    override suspend fun search(query: String): List<LocalSearchResult> = emptyList()
}
