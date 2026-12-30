package com.example.search

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.UserHandle
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.example.model.AppInfo
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Cached in-memory shortcut index entry ready for instant search and UI resolution.
 */
data class IndexedAppShortcut(
    val shortcutId: String,
    val packageName: String,
    val appLabel: String,
    val label: String,
    val icon: ImageBitmap? = null,
    val userHandle: UserHandle? = null,
    val isDynamic: Boolean = false,
    val rank: Int = 0,
) {
    val uniqueKey: String
        get() = "$packageName:$shortcutId"

    fun toSearchResult(score: Int = 0): LocalSearchResult.Shortcut =
        LocalSearchResult.Shortcut(
            shortcutId = shortcutId,
            packageName = packageName,
            appLabel = appLabel,
            label = label,
            icon = icon,
            userHandle = userHandle,
            score = score,
        )
}

/**
 * Local search provider indexing dynamic and manifest Android App Shortcuts via [LauncherApps].
 *
 * - Guards every query with [LauncherApps.hasShortcutHostPermission] so it never throws when
 *   RepixelUI is not currently the default launcher.
 * - Builds and caches the shortcut index off the Main thread and supports explicit refresh when
 *   installed packages change, keeping per-keystroke search instantaneous.
 * - Prioritizes matches in shortcut [IndexedAppShortcut.label] strictly above
 *   [IndexedAppShortcut.appLabel], and returns an empty list on blank queries.
 */
class AppShortcutsSearchProvider(
    private val appsProvider: () -> List<AppInfo>,
    private val shortcutsLoader: suspend (List<AppInfo>) -> ShortcutIndexLoadResult,
    override val isEnabled: Boolean = true,
    private val maxResults: Int = DEFAULT_MAX_RESULTS,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : LocalSearchProvider {

    constructor(
        context: Context,
        appsProvider: () -> List<AppInfo>,
        isEnabled: Boolean = true,
        maxResults: Int = DEFAULT_MAX_RESULTS,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ) : this(
        appsProvider = appsProvider,
        shortcutsLoader = { installedApps -> loadSystemAppShortcuts(context, installedApps) },
        isEnabled = isEnabled,
        maxResults = maxResults,
        ioDispatcher = ioDispatcher,
    )

    data class ShortcutIndexLoadResult(
        val hasHostPermission: Boolean,
        val shortcuts: List<IndexedAppShortcut>,
    )

    override val source: LocalSearchSource = LocalSearchSource.SHORTCUTS
    override val requiresPermission: Boolean = false
    override val isAvailable: Boolean
        get() = isEnabled

    private val refreshMutex = Mutex()
    @Volatile
    private var cachedShortcuts: List<IndexedAppShortcut> = emptyList()
    @Volatile
    private var cachedPackagesSignature: Set<String> = emptySet()
    @Volatile
    private var hasLoadedOnce: Boolean = false
    @Volatile
    private var lastLoadHadHostPermission: Boolean = false

    private val _indexVersion = MutableStateFlow(0)
    val indexVersion: StateFlow<Int> = _indexVersion.asStateFlow()

    val hasHostPermissionSnapshot: Boolean
        get() = lastLoadHadHostPermission

    fun currentCachedShortcuts(): List<IndexedAppShortcut> = cachedShortcuts

    /**
     * Refreshes the in-memory shortcut index in the background when packages change or when
     * [force] is true.
     */
    suspend fun refreshIndex(force: Boolean = false) {
        if (!isEnabled) return
        val installedApps = appsProvider()
        val currentSignature = installedApps.mapTo(HashSet(installedApps.size)) { it.packageName }
        if (!force && hasLoadedOnce && currentSignature == cachedPackagesSignature) {
            return
        }
        refreshMutex.withLock {
            val latestApps = appsProvider()
            val latestSignature = latestApps.mapTo(HashSet(latestApps.size)) { it.packageName }
            if (!force && hasLoadedOnce && latestSignature == cachedPackagesSignature) {
                return
            }
            val loaded = withContext(ioDispatcher) {
                runCatching { shortcutsLoader(latestApps) }
                    .getOrDefault(ShortcutIndexLoadResult(hasHostPermission = false, shortcuts = emptyList()))
            }
            val deduped = loaded.shortcuts
                .asSequence()
                .filter { it.shortcutId.isNotBlank() && it.packageName.isNotBlank() && it.label.isNotBlank() }
                .sortedWith(
                    compareByDescending<IndexedAppShortcut> { it.isDynamic }
                        .thenBy { it.rank }
                        .thenBy { it.label.lowercase(Locale.ROOT) },
                )
                .distinctBy { it.uniqueKey }
                .toList()
            cachedShortcuts = deduped
            cachedPackagesSignature = latestSignature
            lastLoadHadHostPermission = loaded.hasHostPermission
            hasLoadedOnce = true
            _indexVersion.value = _indexVersion.value + 1
        }
    }

    override suspend fun search(query: String): List<LocalSearchResult> {
        val normalizedQuery = normalizeSearchText(query)
        if (normalizedQuery.isEmpty()) return emptyList()
        if (!hasLoadedOnce) {
            refreshIndex(force = false)
        }
        return searchCached(normalizedQuery)
    }

    internal fun searchCached(normalizedQuery: String): List<LocalSearchResult.Shortcut> {
        if (normalizedQuery.isEmpty()) return emptyList()
        val snapshot = cachedShortcuts
        if (snapshot.isEmpty()) return emptyList()

        val scored = ArrayList<Pair<IndexedAppShortcut, Int>>()
        for (shortcut in snapshot) {
            val score = scoreShortcutMatch(shortcut, normalizedQuery)
            if (score > 0) {
                scored.add(shortcut to score)
            }
        }
        if (scored.isEmpty()) return emptyList()

        scored.sortWith(
            compareByDescending<Pair<IndexedAppShortcut, Int>> { it.second }
                .thenByDescending { it.first.isDynamic }
                .thenBy { it.first.rank }
                .thenBy { it.first.label.lowercase(Locale.ROOT) },
        )
        return scored
            .take(maxResults.coerceAtLeast(1))
            .map { (shortcut, score) -> shortcut.toSearchResult(score = score) }
    }

    private fun scoreShortcutMatch(shortcut: IndexedAppShortcut, normalizedQuery: String): Int {
        val normalizedLabel = normalizeSearchText(shortcut.label)
        if (normalizedLabel == normalizedQuery) return SCORE_EXACT_LABEL
        if (normalizedLabel.startsWith(normalizedQuery)) return SCORE_PREFIX_LABEL
        if (normalizedLabel.split(SEARCH_WORD_SPLIT_REGEX).any { word ->
                word.isNotEmpty() && word.startsWith(normalizedQuery)
            }
        ) {
            return SCORE_WORD_PREFIX_LABEL
        }
        if (normalizedLabel.contains(normalizedQuery)) return SCORE_CONTAINS_LABEL

        val normalizedAppLabel = normalizeSearchText(shortcut.appLabel)
        if (normalizedAppLabel == normalizedQuery) return SCORE_EXACT_APP_LABEL
        if (normalizedAppLabel.startsWith(normalizedQuery)) return SCORE_PREFIX_APP_LABEL
        if (normalizedAppLabel.split(SEARCH_WORD_SPLIT_REGEX).any { word ->
                word.isNotEmpty() && word.startsWith(normalizedQuery)
            }
        ) {
            return SCORE_WORD_PREFIX_APP_LABEL
        }
        if (normalizedAppLabel.contains(normalizedQuery)) return SCORE_CONTAINS_APP_LABEL

        return 0
    }

    companion object {
        const val DEFAULT_MAX_RESULTS = 6

        private const val SCORE_EXACT_LABEL = 120
        private const val SCORE_PREFIX_LABEL = 100
        private const val SCORE_WORD_PREFIX_LABEL = 85
        private const val SCORE_CONTAINS_LABEL = 70
        private const val SCORE_EXACT_APP_LABEL = 55
        private const val SCORE_PREFIX_APP_LABEL = 45
        private const val SCORE_WORD_PREFIX_APP_LABEL = 35
        private const val SCORE_CONTAINS_APP_LABEL = 25

        private fun loadSystemAppShortcuts(
            context: Context,
            installedApps: List<AppInfo>,
        ): ShortcutIndexLoadResult {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) {
                return ShortcutIndexLoadResult(hasHostPermission = false, shortcuts = emptyList())
            }
            val launcherApps = context.getSystemService(LauncherApps::class.java)
                ?: return ShortcutIndexLoadResult(hasHostPermission = false, shortcuts = emptyList())
            val hasPermission = runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)
            if (!hasPermission) {
                return ShortcutIndexLoadResult(hasHostPermission = false, shortcuts = emptyList())
            }

            val appLabelsByPackage = installedApps.associate { app -> app.packageName to app.label }
            val userHandle = Process.myUserHandle()
            val rawShortcuts = runCatching {
                val query = LauncherApps.ShortcutQuery().setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST,
                )
                launcherApps.getShortcuts(query, userHandle).orEmpty()
            }.getOrDefault(emptyList())

            val densityDpi = context.resources.displayMetrics.densityDpi
            val iconPx = (28f * context.resources.displayMetrics.density).roundToInt().coerceAtLeast(28)

            val indexed = rawShortcuts
                .asSequence()
                .filter { it.isEnabled }
                .sortedWith(compareByDescending<ShortcutInfo> { it.isDynamic }.thenBy { it.rank })
                .mapNotNull { info ->
                    val pkg = info.`package`
                    val appLabel = appLabelsByPackage[pkg] ?: return@mapNotNull null
                    val label = (info.shortLabel?.takeIf { it.isNotBlank() } ?: info.longLabel)
                        ?.toString()
                        ?.trim()
                        .orEmpty()
                    if (label.isBlank()) return@mapNotNull null
                    val iconBitmap = runCatching {
                        launcherApps.getShortcutIconDrawable(info, densityDpi)
                            ?.toBitmap(width = iconPx, height = iconPx)
                            ?.asImageBitmap()
                    }.getOrNull()
                    IndexedAppShortcut(
                        shortcutId = info.id,
                        packageName = pkg,
                        appLabel = appLabel,
                        label = label,
                        icon = iconBitmap,
                        userHandle = info.userHandle ?: userHandle,
                        isDynamic = info.isDynamic,
                        rank = info.rank,
                    )
                }
                .distinctBy { it.uniqueKey }
                .toList()

            return ShortcutIndexLoadResult(
                hasHostPermission = true,
                shortcuts = indexed,
            )
        }
    }
}

/**
 * Safely launches an Android App Shortcut using [LauncherApps.startShortcut] inside a protective
 * try/catch block so missing permissions or removed shortcuts never crash RepixelUI.
 */
fun launchAppShortcutById(
    context: Context,
    packageName: String,
    shortcutId: String,
    sourceBounds: Rect? = null,
    startActivityOptions: Bundle? = null,
    userHandle: UserHandle? = null,
): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return false
    val pkg = packageName.trim()
    val id = shortcutId.trim()
    if (pkg.isEmpty() || id.isEmpty()) return false
    val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return false
    val hasPermission = runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)
    if (!hasPermission) return false
    val targetUser = userHandle ?: Process.myUserHandle()
    return try {
        launcherApps.startShortcut(pkg, id, sourceBounds, startActivityOptions, targetUser)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: IllegalStateException) {
        false
    } catch (_: SecurityException) {
        false
    } catch (_: Exception) {
        false
    }
}
