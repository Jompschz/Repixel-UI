package com.example.search

import com.example.model.AppInfo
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

    val isAvailable: Boolean
        get() = isEnabled && hasPermission()

    fun hasPermission(): Boolean = !requiresPermission

    suspend fun search(query: String): List<LocalSearchResult>
}

/**
 * Active local search provider over installed launcher apps.
 *
 * Delegates label matching to the shared [computeFuzzyScore] tiered matcher
 * (exact > prefix > word prefix > substring > subsequence > Damerau-Levenshtein),
 * with package-name substring match as the lowest fallback tier.
 */
class InstalledAppsSearchProvider(
    private val appsProvider: () -> List<AppInfo>,
    override val isEnabled: Boolean = true,
    private val fuzzyConfigProvider: () -> FuzzySearchConfig = { FuzzySearchConfig() },
) : LocalSearchProvider {
    override val source: LocalSearchSource = LocalSearchSource.APPS

    override suspend fun search(query: String): List<LocalSearchResult> = searchSync(query)

    fun searchSync(query: String): List<LocalSearchResult.App> {
        val apps = appsProvider()
        val normalizedQuery = normalizeSearchText(query)
        if (normalizedQuery.isEmpty()) {
            return apps.map { app -> LocalSearchResult.App(app = app, score = 0) }
        }

        val fuzzyConfig = fuzzyConfigProvider()
        val scored = ArrayList<LocalSearchResult.App>(apps.size)
        for (app in apps) {
            val score = scoreAppMatch(app, normalizedQuery, fuzzyConfig)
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

    private fun scoreAppMatch(
        app: AppInfo,
        normalizedQuery: String,
        fuzzyConfig: FuzzySearchConfig,
    ): Int {
        val normalizedLabel = normalizeSearchText(app.label)
        val labelScore = computeFuzzyScoreNormalized(
            normalizedQuery = normalizedQuery,
            normalizedTarget = normalizedLabel,
            config = fuzzyConfig,
        )
        if (labelScore != null) return labelScore

        val normalizedPackage = app.packageName.lowercase(Locale.ROOT)
        if (normalizedPackage.contains(normalizedQuery)) return SCORE_CONTAINS_PACKAGE

        return 0
    }

    private companion object {
        // Strictly below the minimum score emitted by computeFuzzyScore (>= 100).
        const val SCORE_CONTAINS_PACKAGE = 50
    }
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
