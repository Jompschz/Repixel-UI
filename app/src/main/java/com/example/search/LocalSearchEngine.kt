package com.example.search

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext

/**
 * Coordinates modular [LocalSearchProvider] instances with lightweight debouncing and automatic
 * cancellation of in-flight searches when the query changes.
 */
class LocalSearchEngine(
    private val providers: List<LocalSearchProvider>,
    val debounceMs: Long = DEFAULT_DEBOUNCE_MS,
    private val searchDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    /**
     * Sources that are currently enabled and have their required permissions satisfied.
     */
    val activeSources: List<LocalSearchSource>
        get() = providers
            .asSequence()
            .filter { it.isEnabled && it.hasPermission() }
            .map { it.source }
            .distinct()
            .sortedBy { it.displayOrder }
            .toList()

    /**
     * Executes all active providers concurrently off the Main thread and groups non-empty hits by
     * [LocalSearchSource] priority order.
     */
    suspend fun searchNow(query: String): LocalSearchUiState {
        val eligibleProviders = providers
            .filter { it.isEnabled && it.hasPermission() }
            .sortedBy { it.source.displayOrder }
        val sources = eligibleProviders.map { it.source }.distinct()
        if (eligibleProviders.isEmpty()) {
            return LocalSearchUiState(
                query = query,
                sections = emptyList(),
                activeSources = emptyList(),
                isSearching = false,
            )
        }

        val groupedResults = withContext(searchDispatcher) {
            coroutineScope {
                eligibleProviders
                    .map { provider ->
                        async {
                            provider.source to provider.search(query)
                        }
                    }
                    .awaitAll()
            }
        }

        val sections = groupedResults
            .groupBy(keySelector = { it.first }, valueTransform = { it.second })
            .entries
            .sortedBy { it.key.displayOrder }
            .mapNotNull { (source, lists) ->
                val merged = lists.flatten()
                if (merged.isEmpty()) null else LocalSearchSection(source = source, results = merged)
            }

        return LocalSearchUiState(
            query = query,
            sections = sections,
            activeSources = sources,
            isSearching = false,
        )
    }

    /**
     * Observes query updates with lightweight debouncing ([debounceMs], default 100 ms) and
     * cancels any previous pending debounce or in-flight provider execution whenever [queryFlow]
     * emits a new query.
     *
     * Blank queries resolve immediately without debounce so opening search or clearing text feels
     * instantaneous without blank-frame flicker.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(queryFlow: Flow<String>): Flow<LocalSearchUiState> =
        queryFlow
            .distinctUntilChanged()
            .flatMapLatest { rawQuery ->
                flow {
                    if (rawQuery.isNotBlank() && debounceMs > 0L) {
                        delay(debounceMs)
                    }
                    emit(searchNow(rawQuery))
                }
            }

    companion object {
        const val DEFAULT_DEBOUNCE_MS = 100L
    }
}
