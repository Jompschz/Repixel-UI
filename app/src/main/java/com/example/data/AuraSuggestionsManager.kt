package com.example.data

import android.Manifest
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import com.example.model.AppInfo
import com.example.model.AuraTimeBlock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Calendar

/**
 * On-device Aura engine manager for Smart Time Suggestions (and future local Aura modules).
 *
 * Uses private local launch counting ([android.content.SharedPreferences]) as the default
 * zero-permission data source so Aura works immediately out of the box. When the user opts into
 * "Enhanced Accuracy" and grants system Usage Access, this manager asynchronously queries
 * [UsageStatsManager] on [Dispatchers.IO] (only on drawer open / time-block change / resume,
 * never during scroll) to complement local counts with apps launched outside RepixelUI
 * (notifications, recents, etc.) and automatically falls back to local counts if revoked.
 */
class AuraSuggestionsManager(
    context: Context,
    private val hourProvider: () -> Int = { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) },
    private val nowMillisProvider: () -> Long = { System.currentTimeMillis() },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val usageAccessChecker: (() -> Boolean)? = null,
    private val systemUsageQueryProvider: ((nowMillis: Long) -> Map<String, Map<AuraTimeBlock, Int>>)? = null,
) {
    private val appContext = context.applicationContext
    private val selfPackageName: String = appContext.packageName
    private val prefs = appContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )

    private val lock = Any()
    private val usageByPackage: MutableMap<String, MutableMap<AuraTimeBlock, Int>> =
        decodeUsageMap(prefs.getString(KEY_USAGE_JSON, null))
    private var systemUsageByPackage: Map<String, Map<AuraTimeBlock, Int>> = emptyMap()

    private val _usageVersion = MutableStateFlow(0L)
    val usageVersion: StateFlow<Long> = _usageVersion.asStateFlow()

    private val _totalTrackedLaunches = MutableStateFlow(computeTotalLaunchesLocked())
    val totalTrackedLaunches: StateFlow<Int> = _totalTrackedLaunches.asStateFlow()

    private val _usageAccessGranted = MutableStateFlow(checkUsageAccessSafe())
    val usageAccessGranted: StateFlow<Boolean> = _usageAccessGranted.asStateFlow()

    fun currentTimeBlock(): AuraTimeBlock = AuraTimeBlock.fromHour(hourProvider())

    fun hasUsageAccessPermission(): Boolean {
        val granted = checkUsageAccessSafe()
        if (_usageAccessGranted.value != granted) {
            _usageAccessGranted.value = granted
        }
        return granted
    }

    fun openUsageAccessSettings(launcherContext: Context = appContext): Boolean {
        val packageIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.fromParts("package", selfPackageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openedScoped = runCatching {
            launcherContext.startActivity(packageIntent)
            true
        }.getOrDefault(false)
        if (openedScoped) return true

        val genericIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            launcherContext.startActivity(genericIntent)
            true
        }.getOrDefault(false)
    }

    /**
     * Asynchronously refreshes the cached [UsageStatsManager] snapshot on [ioDispatcher].
     *
     * Call only on discrete triggers (drawer open, time block change, settings toggle, or resume)
     * — never during list/grid scrolling. If Enhanced Accuracy is disabled or the user revoked
     * Usage Access, clears cached system stats and silently falls back to local counts.
     */
    suspend fun refreshSystemUsageCache(enhancedAccuracyEnabled: Boolean): Boolean {
        val granted = hasUsageAccessPermission()
        if (!enhancedAccuracyEnabled || !granted) {
            val hadCachedSystemStats = synchronized(lock) {
                val nonEmpty = systemUsageByPackage.isNotEmpty()
                if (nonEmpty) {
                    systemUsageByPackage = emptyMap()
                }
                nonEmpty
            }
            if (hadCachedSystemStats) {
                _usageVersion.value = _usageVersion.value + 1L
            }
            return granted
        }

        val queried = withContext(ioDispatcher) {
            runCatching {
                querySystemUsageSnapshot(nowMillisProvider())
            }.getOrDefault(emptyMap())
        }

        // Re-check permission in case it was revoked while querying
        val stillGranted = hasUsageAccessPermission()
        val finalSnapshot = if (stillGranted) queried else emptyMap()
        val changed = synchronized(lock) {
            val diff = systemUsageByPackage != finalSnapshot
            if (diff) {
                systemUsageByPackage = finalSnapshot
            }
            diff
        }
        if (changed) {
            _usageVersion.value = _usageVersion.value + 1L
        }
        return stillGranted
    }

    fun recordAppLaunch(
        packageName: String,
        hourOfDay: Int = hourProvider(),
    ) {
        val cleanPackage = packageName.trim()
        if (cleanPackage.isEmpty() || cleanPackage == selfPackageName) return
        val block = AuraTimeBlock.fromHour(hourOfDay)
        val encoded: String
        val nextTotal: Int
        synchronized(lock) {
            val blockCounts = usageByPackage.getOrPut(cleanPackage) { mutableMapOf() }
            blockCounts[block] = (blockCounts[block] ?: 0) + 1
            encoded = encodeUsageMap(usageByPackage)
            nextTotal = computeTotalLaunchesLocked()
        }
        prefs.edit().putString(KEY_USAGE_JSON, encoded).apply()
        _totalTrackedLaunches.value = nextTotal
        _usageVersion.value = _usageVersion.value + 1L
    }

    fun getLaunchCount(
        packageName: String,
        timeBlock: AuraTimeBlock? = null,
    ): Int = synchronized(lock) {
        val counts = usageByPackage[packageName] ?: return 0
        if (timeBlock == null) {
            counts.values.sum()
        } else {
            counts[timeBlock] ?: 0
        }
    }

    /**
     * Computes up to [limit] suggested apps for [timeBlock] from the launchable [installedApps].
     *
     * Always excludes [selfPackageName] and any non-launchable package not present in
     * [installedApps]. When [includeSystemUsage] is true and Usage Access is granted with cached
     * system stats, merges per-time-block counts via `maxOf(local, system)` so apps opened from
     * notifications/recents are included without double-counting launcher opens.
     *
     * Ranking order:
     * 1. Apps opened in [timeBlock], ordered by launches in [timeBlock] descending, then overall
     *    launches descending, then label ascending.
     * 2. If fewer than [limit] apps exist in [timeBlock], fills remaining slots with the user's
     *    most-opened installed apps overall (excluding duplicates).
     * 3. If fewer than [limit] distinct tracked installed apps exist in total, returns an empty
     *    list so the 4-icon drawer row never looks partially empty or broken.
     */
    fun computeSuggestedApps(
        installedApps: List<AppInfo>,
        timeBlock: AuraTimeBlock = currentTimeBlock(),
        includeSystemUsage: Boolean = false,
        limit: Int = SUGGESTIONS_LIMIT,
    ): List<AppInfo> {
        if (installedApps.isEmpty() || limit <= 0) return emptyList()

        // Deduplicate multi-activity packages deterministically and exclude this launcher itself
        val primaryAppByPackage = LinkedHashMap<String, AppInfo>(installedApps.size)
        for (app in installedApps) {
            if (app.packageName == selfPackageName) continue
            if (app.packageName !in primaryAppByPackage) {
                primaryAppByPackage[app.packageName] = app
            }
        }
        if (primaryAppByPackage.size < limit) return emptyList()

        data class RankedApp(
            val app: AppInfo,
            val blockCount: Int,
            val totalCount: Int,
        )

        val rankedInstalled: List<RankedApp> = synchronized(lock) {
            val useSystem = includeSystemUsage &&
                _usageAccessGranted.value &&
                systemUsageByPackage.isNotEmpty()
            if (usageByPackage.isEmpty() && !useSystem) return emptyList()

            val candidatePackages = if (!useSystem) {
                usageByPackage.keys
            } else {
                LinkedHashSet<String>(usageByPackage.size + systemUsageByPackage.size).apply {
                    addAll(usageByPackage.keys)
                    addAll(systemUsageByPackage.keys)
                }
            }

            buildList {
                for (pkg in candidatePackages) {
                    if (pkg == selfPackageName) continue
                    val app = primaryAppByPackage[pkg] ?: continue
                    val localCounts = usageByPackage[pkg]
                    val systemCounts = if (useSystem) systemUsageByPackage[pkg] else null

                    val inBlock: Int
                    val total: Int
                    if (systemCounts == null) {
                        if (localCounts == null) continue
                        total = localCounts.values.sum()
                        if (total <= 0) continue
                        inBlock = localCounts[timeBlock] ?: 0
                    } else if (localCounts == null) {
                        total = systemCounts.values.sum()
                        if (total <= 0) continue
                        inBlock = systemCounts[timeBlock] ?: 0
                    } else {
                        var sum = 0
                        var currentBlockCount = 0
                        for (block in AuraTimeBlock.entries) {
                            val merged = maxOf(localCounts[block] ?: 0, systemCounts[block] ?: 0)
                            sum += merged
                            if (block == timeBlock) {
                                currentBlockCount = merged
                            }
                        }
                        if (sum <= 0) continue
                        inBlock = currentBlockCount
                        total = sum
                    }
                    add(RankedApp(app = app, blockCount = inBlock, totalCount = total))
                }
            }
        }

        if (rankedInstalled.size < limit) {
            return emptyList()
        }

        val blockCandidates = rankedInstalled
            .filter { it.blockCount > 0 }
            .sortedWith(
                compareByDescending<RankedApp> { it.blockCount }
                    .thenByDescending { it.totalCount }
                    .thenBy { it.app.label.lowercase() }
                    .thenBy { it.app.packageName }
            )

        val result = ArrayList<AppInfo>(limit)
        val pickedPackages = HashSet<String>(limit)

        for (candidate in blockCandidates) {
            if (result.size >= limit) break
            if (pickedPackages.add(candidate.app.packageName)) {
                result.add(candidate.app)
            }
        }

        if (result.size < limit) {
            val overallCandidates = rankedInstalled
                .asSequence()
                .filter { it.app.packageName !in pickedPackages }
                .sortedWith(
                    compareByDescending<RankedApp> { it.totalCount }
                        .thenBy { it.app.label.lowercase() }
                        .thenBy { it.app.packageName }
                )
            for (candidate in overallCandidates) {
                if (result.size >= limit) break
                if (pickedPackages.add(candidate.app.packageName)) {
                    result.add(candidate.app)
                }
            }
        }

        return if (result.size == limit) result.toList() else emptyList()
    }

    fun resetUsageHistory() {
        synchronized(lock) {
            usageByPackage.clear()
        }
        prefs.edit().remove(KEY_USAGE_JSON).apply()
        _totalTrackedLaunches.value = 0
        _usageVersion.value = _usageVersion.value + 1L
    }

    private fun computeTotalLaunchesLocked(): Int =
        usageByPackage.values.sumOf { blockMap -> blockMap.values.sum() }

    private fun checkUsageAccessSafe(): Boolean = runCatching {
        usageAccessChecker?.invoke() ?: checkSystemUsageAccessPermission(appContext)
    }.getOrDefault(false)

    private fun querySystemUsageSnapshot(nowMillis: Long): Map<String, Map<AuraTimeBlock, Int>> {
        systemUsageQueryProvider?.let { provider ->
            return provider(nowMillis)
        }
        val usageStatsManager = appContext.getSystemService(Context.USAGE_STATS_SERVICE)
            as? UsageStatsManager ?: return emptyMap()
        val startMillis = (nowMillis - SYSTEM_USAGE_LOOKBACK_MILLIS).coerceAtLeast(0L)
        if (nowMillis <= startMillis) return emptyMap()

        val counts = mutableMapOf<String, MutableMap<AuraTimeBlock, Int>>()
        val calendar = Calendar.getInstance()

        val events = runCatching {
            usageStatsManager.queryEvents(startMillis, nowMillis)
        }.getOrNull()

        if (events != null) {
            val event = UsageEvents.Event()
            var lastPkg: String? = null
            var lastEventTime = 0L
            while (events.hasNextEvent()) {
                if (!events.getNextEvent(event)) break
                val isForegroundEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
                } else {
                    @Suppress("DEPRECATION")
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                }
                if (!isForegroundEvent) continue
                val pkg = event.packageName?.trim().orEmpty()
                if (pkg.isEmpty() || pkg == selfPackageName) continue
                val ts = event.timeStamp
                if (pkg == lastPkg && (ts - lastEventTime) in 0L..DUPLICATE_EVENT_DEBOUNCE_MS) {
                    continue
                }
                lastPkg = pkg
                lastEventTime = ts
                calendar.timeInMillis = ts
                val block = AuraTimeBlock.fromHour(calendar.get(Calendar.HOUR_OF_DAY))
                val blockMap = counts.getOrPut(pkg) { mutableMapOf() }
                blockMap[block] = (blockMap[block] ?: 0) + 1
            }
        }

        if (counts.isEmpty()) {
            val dailyStats = runCatching {
                usageStatsManager.queryUsageStats(
                    UsageStatsManager.INTERVAL_DAILY,
                    startMillis,
                    nowMillis,
                )
            }.getOrNull().orEmpty()
            for (stats in dailyStats) {
                val pkg = stats.packageName?.trim().orEmpty()
                if (pkg.isEmpty() || pkg == selfPackageName) continue
                if (stats.totalTimeInForeground <= 0L) continue
                val ts = stats.lastTimeUsed
                if (ts !in startMillis..nowMillis) continue
                calendar.timeInMillis = ts
                val block = AuraTimeBlock.fromHour(calendar.get(Calendar.HOUR_OF_DAY))
                val blockMap = counts.getOrPut(pkg) { mutableMapOf() }
                blockMap[block] = (blockMap[block] ?: 0) + 1
            }
        }

        return counts.mapValues { (_, blockMap) -> blockMap.toMap() }
    }

    companion object {
        const val SUGGESTIONS_LIMIT = 4
        internal const val PREFS_NAME = "repixel_aura_usage_prefs"
        private const val KEY_USAGE_JSON = "aura_usage_counts_v1"
        private const val SYSTEM_USAGE_LOOKBACK_MILLIS = 14L * 24L * 60L * 60L * 1000L
        private const val DUPLICATE_EVENT_DEBOUNCE_MS = 2_000L

        internal fun checkSystemUsageAccessPermission(context: Context): Boolean {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                ?: return false
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName,
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName,
                )
            }
            return when (mode) {
                AppOpsManager.MODE_ALLOWED -> true
                AppOpsManager.MODE_DEFAULT ->
                    context.checkCallingOrSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) ==
                        PackageManager.PERMISSION_GRANTED
                else -> false
            }
        }

        internal fun encodeUsageMap(
            usage: Map<String, Map<AuraTimeBlock, Int>>,
        ): String {
            val root = JSONObject()
            for ((pkg, blockCounts) in usage) {
                if (pkg.isBlank() || blockCounts.isEmpty()) continue
                val pkgObj = JSONObject()
                for ((block, count) in blockCounts) {
                    if (count > 0) {
                        pkgObj.put(block.name, count)
                    }
                }
                if (pkgObj.length() > 0) {
                    root.put(pkg, pkgObj)
                }
            }
            return root.toString()
        }

        internal fun decodeUsageMap(
            raw: String?,
        ): MutableMap<String, MutableMap<AuraTimeBlock, Int>> {
            val result = mutableMapOf<String, MutableMap<AuraTimeBlock, Int>>()
            if (raw.isNullOrBlank()) return result
            runCatching {
                val root = JSONObject(raw)
                val pkgKeys = root.keys()
                while (pkgKeys.hasNext()) {
                    val pkg = pkgKeys.next()
                    if (pkg.isBlank()) continue
                    val pkgObj = root.optJSONObject(pkg) ?: continue
                    val blockMap = mutableMapOf<AuraTimeBlock, Int>()
                    for (block in AuraTimeBlock.entries) {
                        val count = pkgObj.optInt(block.name, 0)
                        if (count > 0) {
                            blockMap[block] = count
                        }
                    }
                    if (blockMap.isNotEmpty()) {
                        result[pkg] = blockMap
                    }
                }
            }
            return result
        }
    }
}
