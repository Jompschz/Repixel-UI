package com.example.data

import com.example.model.AppInfo
import com.example.model.CellItem
import com.example.model.DragSource
import com.example.model.HomeGridSize
import com.example.model.HomeItemPlacement
import com.example.model.ResolvedHomeItem
import com.example.model.WidgetPlacement
import com.example.model.WidgetResizeBounds
import java.util.UUID

data class DockDropOutcome(
    val updatedDockSlots: List<String?>,
    val swappedOutAppKey: String? = null,
)

data class PageManagementResult(
    val updatedPlacements: List<HomeItemPlacement>,
    val updatedDefaultHomePage: Int,
    val updatedExplicitEmptyPages: Set<Int>,
    val updatedPageCount: Int,
)

data class BecomeWidgetResult(
    val updatedPlacements: List<HomeItemPlacement>,
    val updatedWidgets: List<WidgetPlacement>,
    val placedWidget: WidgetPlacement,
)

object LauncherLayoutEngine {

    fun findAppByKeyOrPackage(
        allApps: List<AppInfo>,
        componentKey: String,
        packageName: String,
    ): AppInfo? {
        if (componentKey.isNotBlank()) {
            allApps.firstOrNull { it.componentKey == componentKey }?.let { return it }
        }
        if (packageName.isNotBlank()) {
            allApps.firstOrNull { it.packageName == packageName }?.let { return it }
        }
        return null
    }

    val DEFAULT_HOME_APP_PACKAGES: List<String> = listOf(
        "com.android.vending",
        "com.google.android.gm",
        "com.google.android.apps.photos",
        "com.google.android.youtube",
    )

    fun buildDefaultHomePlacements(
        allApps: List<AppInfo>,
        gridSize: HomeGridSize,
    ): List<HomeItemPlacement> {
        if (allApps.isEmpty()) return emptyList()
        val matchedApps = DEFAULT_HOME_APP_PACKAGES
            .mapNotNull { pkg -> allApps.firstOrNull { it.packageName == pkg } }
            .distinctBy { it.componentKey }
            .take(gridSize.columns)
        if (matchedApps.isEmpty()) return emptyList()

        val bottomRow = (gridSize.rows - 1).coerceAtLeast(0)
        return matchedApps.mapIndexed { colIndex, app ->
            HomeItemPlacement(
                packageName = app.packageName,
                componentKey = app.componentKey,
                page = 0,
                column = colIndex,
                row = bottomRow,
                id = "default_home_${app.packageName}",
            )
        }
    }

    fun buildDefaultHomeOnlyPlacements(
        allApps: List<AppInfo>,
        gridSize: HomeGridSize,
    ): List<HomeItemPlacement> {
        val perPage = gridSize.itemsPerPage
        return allApps.mapIndexed { index, app ->
            val page = index / perPage
            val inPageIndex = index % perPage
            val row = inPageIndex / gridSize.columns
            val column = inPageIndex % gridSize.columns
            HomeItemPlacement(
                packageName = app.packageName,
                componentKey = app.componentKey,
                page = page,
                column = column,
                row = row,
                id = UUID.randomUUID().toString(),
            )
        }
    }

    fun resolveHomeItems(
        placements: List<HomeItemPlacement>,
        allApps: List<AppInfo>,
        gridSize: HomeGridSize,
        blockedCells: Set<Triple<Int, Int, Int>> = emptySet(),
    ): List<ResolvedHomeItem> {
        if (allApps.isEmpty() || placements.isEmpty()) return emptyList()
        val occupied = blockedCells.toMutableSet()
        val seenIds = mutableSetOf<String>()
        val resolved = mutableListOf<ResolvedHomeItem>()

        for (raw in placements) {
            val app = findAppByKeyOrPackage(allApps, raw.componentKey, raw.packageName) ?: continue
            val fitsGrid = raw.page >= 0 &&
                raw.column in 0 until gridSize.columns &&
                raw.row in 0 until gridSize.rows
            val coord = Triple(raw.page, raw.column, raw.row)
            val finalCoord = if (fitsGrid && coord !in occupied) {
                coord
            } else {
                findNearestFreeCell(
                    occupied = occupied,
                    preferredPage = raw.page.coerceAtLeast(0),
                    preferredCol = raw.column.coerceIn(0, gridSize.columns - 1),
                    preferredRow = raw.row.coerceIn(0, gridSize.rows - 1),
                    gridSize = gridSize,
                )
            }
            val instanceId = if (raw.id.isNotBlank() && seenIds.add(raw.id)) {
                raw.id
            } else {
                nextUniqueId(seenIds)
            }
            occupied.add(finalCoord)
            resolved.add(
                ResolvedHomeItem(
                    app = app,
                    placement = HomeItemPlacement(
                        packageName = app.packageName,
                        componentKey = app.componentKey,
                        page = finalCoord.first,
                        column = finalCoord.second,
                        row = finalCoord.third,
                        id = instanceId,
                    ),
                )
            )
        }
        return resolved
    }

    /**
     * Removes completely empty intermediate or trailing pages by re-indexing
     * occupied pages sequentially starting from 0 while preserving each item's
     * free (column, row) coordinates inside its page. Pages listed in
     * [preservedEmptyPages] remain intact.
     */
    fun removeEmptyPages(
        placements: List<HomeItemPlacement>,
        preservedEmptyPages: Set<Int> = emptySet(),
    ): List<HomeItemPlacement> {
        if (placements.isEmpty()) return emptyList()
        val keptPages = (
            placements.map { it.page.coerceAtLeast(0) } +
                preservedEmptyPages.map { it.coerceAtLeast(0) }
            )
            .distinct()
            .sorted()
        val pageRemap = keptPages.withIndex().associate { (newIndex, oldPage) ->
            oldPage to newIndex
        }
        return placements.map { item ->
            val safeOldPage = item.page.coerceAtLeast(0)
            val remappedPage = pageRemap[safeOldPage] ?: 0
            if (remappedPage == item.page) item else item.copy(page = remappedPage)
        }
    }

    fun resolveTotalPageCount(
        placements: List<HomeItemPlacement>,
        explicitEmptyPages: Set<Int> = emptySet(),
    ): Int {
        val maxOccupied = placements.maxOfOrNull { it.page.coerceAtLeast(0) } ?: 0
        val maxExplicit = explicitEmptyPages.maxOfOrNull { it.coerceAtLeast(0) } ?: -1
        return maxOf(1, maxOccupied + 1, maxExplicit + 1)
    }

    /**
     * Reorders entire desktop pages in the PageOverviewCarousel.
     * In both APP_DRAWER and HOME_ONLY modes, every item preserves its exact free (column, row)
     * coordinates on the moved page while updating [defaultHomePage] and [explicitEmptyPages].
     */
    fun reorderHomePages(
        placements: List<HomeItemPlacement>,
        fromPage: Int,
        toPage: Int,
        totalPageCount: Int,
        defaultHomePage: Int,
        explicitEmptyPages: Set<Int>,
        isHomeOnly: Boolean,
        gridSize: HomeGridSize,
        autoArrange: Boolean = false,
        blockedCells: Set<Triple<Int, Int, Int>> = emptySet(),
    ): PageManagementResult {
        val safeTotal = totalPageCount.coerceAtLeast(1)
        val safeFrom = fromPage.coerceIn(0, safeTotal - 1)
        val safeTo = toPage.coerceIn(0, safeTotal - 1)
        if (safeFrom == safeTo) {
            return PageManagementResult(
                updatedPlacements = placements,
                updatedDefaultHomePage = defaultHomePage.coerceIn(0, safeTotal - 1),
                updatedExplicitEmptyPages = explicitEmptyPages,
                updatedPageCount = safeTotal,
            )
        }

        val order = (0 until safeTotal).toMutableList()
        val moved = order.removeAt(safeFrom)
        order.add(safeTo, moved)
        val oldToNew = order.withIndex().associate { (newIdx, oldIdx) -> oldIdx to newIdx }

        val remappedPlacements = placements.map { item ->
            val mappedPage = oldToNew[item.page.coerceAtLeast(0)] ?: item.page
            item.copy(page = mappedPage)
        }
        val finalPlacements = if (isHomeOnly && autoArrange) {
            compactHomeOnlyPlacements(
                orderedPlacements = remappedPlacements.sortedWith(
                    compareBy({ it.page }, { it.row }, { it.column })
                ),
                gridSize = gridSize,
                blockedCells = blockedCells,
            )
        } else {
            remappedPlacements
        }

        val updatedDefault = oldToNew[defaultHomePage.coerceIn(0, safeTotal - 1)] ?: 0
        val emptyBefore = (0 until safeTotal).filter { idx ->
            idx in explicitEmptyPages || placements.none { it.page == idx }
        }
        val updatedEmptyPages = if (isHomeOnly && autoArrange) {
            emptySet()
        } else {
            emptyBefore
                .mapNotNull { oldToNew[it] }
                .filter { emptyIdx -> finalPlacements.none { it.page == emptyIdx } }
                .toSet()
        }

        val newCount = resolveTotalPageCount(finalPlacements, updatedEmptyPages)
        return PageManagementResult(
            updatedPlacements = finalPlacements,
            updatedDefaultHomePage = updatedDefault.coerceIn(0, newCount - 1),
            updatedExplicitEmptyPages = updatedEmptyPages,
            updatedPageCount = newCount,
        )
    }

    /**
     * Appends one new empty desktop page at the end of the carousel.
     */
    fun addEmptyHomePage(
        placements: List<HomeItemPlacement>,
        defaultHomePage: Int,
        explicitEmptyPages: Set<Int>,
    ): PageManagementResult {
        val currentTotal = resolveTotalPageCount(placements, explicitEmptyPages)
        val updatedEmpty = explicitEmptyPages + currentTotal
        val newTotal = currentTotal + 1
        return PageManagementResult(
            updatedPlacements = placements,
            updatedDefaultHomePage = defaultHomePage.coerceIn(0, newTotal - 1),
            updatedExplicitEmptyPages = updatedEmpty,
            updatedPageCount = newTotal,
        )
    }

    /**
     * Deletes an empty page (when more than one page exists) and shifts subsequent pages down by 1.
     * If the deleted page lies before [defaultHomePage], [defaultHomePage] is decremented by 1 so
     * the user's main Home page stays pinned to the exact same page.
     */
    fun deleteEmptyHomePage(
        placements: List<HomeItemPlacement>,
        targetPage: Int,
        defaultHomePage: Int,
        explicitEmptyPages: Set<Int>,
    ): PageManagementResult {
        val currentTotal = resolveTotalPageCount(placements, explicitEmptyPages)
        if (currentTotal <= 1 || targetPage !in 0 until currentTotal) {
            return PageManagementResult(
                updatedPlacements = placements,
                updatedDefaultHomePage = defaultHomePage.coerceIn(0, currentTotal - 1),
                updatedExplicitEmptyPages = explicitEmptyPages,
                updatedPageCount = currentTotal,
            )
        }
        val isPageEmpty = placements.none { it.page == targetPage }
        if (!isPageEmpty) {
            return PageManagementResult(
                updatedPlacements = placements,
                updatedDefaultHomePage = defaultHomePage.coerceIn(0, currentTotal - 1),
                updatedExplicitEmptyPages = explicitEmptyPages,
                updatedPageCount = currentTotal,
            )
        }

        val shiftedPlacements = placements.map { item ->
            if (item.page > targetPage) item.copy(page = item.page - 1) else item
        }
        val shiftedEmpty = explicitEmptyPages
            .filter { it != targetPage }
            .map { if (it > targetPage) it - 1 else it }
            .filter { idx -> shiftedPlacements.none { it.page == idx } }
            .toSet()
        val newTotal = maxOf(1, resolveTotalPageCount(shiftedPlacements, shiftedEmpty))
        val shiftedDefault = when {
            defaultHomePage == targetPage -> (targetPage - 1).coerceAtLeast(0)
            defaultHomePage > targetPage -> defaultHomePage - 1
            else -> defaultHomePage
        }.coerceIn(0, newTotal - 1)

        return PageManagementResult(
            updatedPlacements = shiftedPlacements,
            updatedDefaultHomePage = shiftedDefault,
            updatedExplicitEmptyPages = shiftedEmpty,
            updatedPageCount = newTotal,
        )
    }

    /**
     * Deletes [targetPage] (when more than one page exists), removes any Home shortcuts on that
     * page, shifts subsequent pages down by 1, and updates [defaultHomePage] safely (decrementing
     * it whenever [targetPage] < [defaultHomePage]).
     */
    fun deleteHomePage(
        placements: List<HomeItemPlacement>,
        targetPage: Int,
        defaultHomePage: Int,
        explicitEmptyPages: Set<Int>,
    ): PageManagementResult {
        val currentTotal = resolveTotalPageCount(placements, explicitEmptyPages)
        if (currentTotal <= 1 || targetPage !in 0 until currentTotal) {
            return PageManagementResult(
                updatedPlacements = placements,
                updatedDefaultHomePage = defaultHomePage.coerceIn(0, currentTotal - 1),
                updatedExplicitEmptyPages = explicitEmptyPages,
                updatedPageCount = currentTotal,
            )
        }

        val shiftedPlacements = placements
            .filterNot { it.page == targetPage }
            .map { item ->
                if (item.page > targetPage) item.copy(page = item.page - 1) else item
            }
        val shiftedEmpty = explicitEmptyPages
            .filter { it != targetPage }
            .map { if (it > targetPage) it - 1 else it }
            .filter { idx -> shiftedPlacements.none { it.page == idx } }
            .toSet()
        val newTotal = maxOf(1, resolveTotalPageCount(shiftedPlacements, shiftedEmpty))
        val shiftedDefault = when {
            defaultHomePage == targetPage -> (targetPage - 1).coerceAtLeast(0)
            defaultHomePage > targetPage -> defaultHomePage - 1
            else -> defaultHomePage
        }.coerceIn(0, newTotal - 1)

        return PageManagementResult(
            updatedPlacements = shiftedPlacements,
            updatedDefaultHomePage = shiftedDefault,
            updatedExplicitEmptyPages = shiftedEmpty,
            updatedPageCount = newTotal,
        )
    }

    /**
     * Compacts [orderedPlacements] sequentially from `(page = 0, col = 0, row = 0)` in reading
     * order while treating every coordinate in [blockedCells] (e.g. placed widget footprints) as
     * a fixed obstacle that icons flow around cleanly.
     */
    fun compactHomeOnlyPlacements(
        orderedPlacements: List<HomeItemPlacement>,
        gridSize: HomeGridSize,
        blockedCells: Set<Triple<Int, Int, Int>> = emptySet(),
    ): List<HomeItemPlacement> {
        val seenIds = mutableSetOf<String>()
        if (blockedCells.isEmpty()) {
            val perPage = gridSize.itemsPerPage
            return orderedPlacements.mapIndexed { index, item ->
                val page = index / perPage
                val inPageIndex = index % perPage
                val row = inPageIndex / gridSize.columns
                val column = inPageIndex % gridSize.columns
                val uniqueId = if (item.id.isNotBlank() && seenIds.add(item.id)) {
                    item.id
                } else {
                    nextUniqueId(seenIds)
                }
                item.copy(
                    page = page,
                    column = column,
                    row = row,
                    id = uniqueId,
                )
            }
        }

        var cursor = Triple(0, 0, 0)
        return orderedPlacements.map { item ->
            while (cursor in blockedCells) {
                cursor = nextReadingOrderCell(
                    page = cursor.first,
                    column = cursor.second,
                    row = cursor.third,
                    gridSize = gridSize,
                )
            }
            val assigned = cursor
            cursor = nextReadingOrderCell(
                page = assigned.first,
                column = assigned.second,
                row = assigned.third,
                gridSize = gridSize,
            )
            val uniqueId = if (item.id.isNotBlank() && seenIds.add(item.id)) {
                item.id
            } else {
                nextUniqueId(seenIds)
            }
            item.copy(
                page = assigned.first,
                column = assigned.second,
                row = assigned.third,
                id = uniqueId,
            )
        }
    }

    /**
     * Returns the 0-based count of unblocked reading-order cells strictly before
     * `(targetPage, targetColumn, targetRow)`. If the target cell itself is in [blockedCells],
     * it first snaps to the nearest unblocked cell so dragged icons flow smoothly around widgets.
     */
    fun unblockedReadingOrderIndex(
        targetPage: Int,
        targetColumn: Int,
        targetRow: Int,
        gridSize: HomeGridSize,
        blockedCells: Set<Triple<Int, Int, Int>> = emptySet(),
    ): Int {
        val rawPage = targetPage.coerceAtLeast(0)
        val rawCol = targetColumn.coerceIn(0, gridSize.columns - 1)
        val rawRow = targetRow.coerceIn(0, gridSize.rows - 1)
        val rawTarget = Triple(rawPage, rawCol, rawRow)
        val resolvedTarget = if (rawTarget !in blockedCells) {
            rawTarget
        } else {
            findNearestFreeCell(
                occupied = blockedCells,
                preferredPage = rawPage,
                preferredCol = rawCol,
                preferredRow = rawRow,
                gridSize = gridSize,
            )
        }
        val linear = resolvedTarget.first * gridSize.itemsPerPage +
            resolvedTarget.third * gridSize.columns +
            resolvedTarget.second
        if (blockedCells.isEmpty()) return linear
        val blockedBefore = blockedCells.count { (p, c, r) ->
            p >= 0 &&
                c in 0 until gridSize.columns &&
                r in 0 until gridSize.rows &&
                (p * gridSize.itemsPerPage + r * gridSize.columns + c) < linear
        }
        return (linear - blockedBefore).coerceAtLeast(0)
    }

    /**
     * Alphabetically sorts all Home-Only apps (case-insensitive, locale-aware) and compacts
     * them seamlessly from (page = 0, col = 0, row = 0), skipping every cell in [blockedCells]
     * so icons cleanly flow around widgets while eliminating empty gaps across pages.
     */
    fun sortHomeOnlyAlphabetically(
        currentPlacements: List<HomeItemPlacement>,
        allApps: List<AppInfo>,
        gridSize: HomeGridSize,
        dockComponentKeys: Set<String> = emptySet(),
        blockedCells: Set<Triple<Int, Int, Int>> = emptySet(),
    ): List<HomeItemPlacement> {
        if (allApps.isEmpty()) return emptyList()
        val resolved = resolveHomeOnlyItems(
            savedPlacements = currentPlacements,
            allApps = allApps,
            gridSize = gridSize,
            dockComponentKeys = dockComponentKeys,
            blockedCells = blockedCells,
        )
        val collator = java.text.Collator.getInstance().apply {
            strength = java.text.Collator.PRIMARY
        }
        val sortedPlacements = resolved
            .sortedWith(
                Comparator<ResolvedHomeItem> { a, b ->
                    val labelCmp = collator.compare(a.app.label, b.app.label)
                    if (labelCmp != 0) labelCmp else a.app.componentKey.compareTo(b.app.componentKey)
                }
            )
            .map { it.placement }
        return compactHomeOnlyPlacements(
            orderedPlacements = sortedPlacements,
            gridSize = gridSize,
            blockedCells = blockedCells,
        )
    }

    /**
     * Compacts all Home-Only apps sequentially from (page = 0, col = 0, row = 0) while preserving
     * their current reading order (page, row, column) — never sorting alphabetically — skipping
     * every coordinate in [blockedCells] so icons flow cleanly around widgets with zero gaps.
     */
    fun compactPreservingOrder(
        currentPlacements: List<HomeItemPlacement>,
        allApps: List<AppInfo>,
        gridSize: HomeGridSize,
        dockComponentKeys: Set<String> = emptySet(),
        blockedCells: Set<Triple<Int, Int, Int>> = emptySet(),
    ): List<HomeItemPlacement> {
        if (allApps.isEmpty()) return emptyList()
        return resolveHomeOnlyItems(
            savedPlacements = currentPlacements,
            allApps = allApps,
            gridSize = gridSize,
            dockComponentKeys = dockComponentKeys,
            autoArrange = true,
            blockedCells = blockedCells,
        ).map { it.placement }
    }

    /**
     * Resolves Home-Only apps:
     * - When [autoArrange] is false (default): preserves each saved app's exact free (page, col, row)
     *   coordinates with zero-loss migration while keeping every cell in [blockedCells] clear.
     *   Out-of-bounds or widget-blocked items relocate to the nearest free cell, and newly
     *   installed/unpinned apps fill the first free slot from the last occupied page.
     * - When [autoArrange] is true: preserves the apps' current reading order (page, row, column)
     *   without alphabetical sorting, appending any newly installed/unpinned apps at the end, and
     *   compacts them seamlessly across pages around [blockedCells] leaving zero empty gaps.
     */
    fun resolveHomeOnlyItems(
        savedPlacements: List<HomeItemPlacement>?,
        allApps: List<AppInfo>,
        gridSize: HomeGridSize,
        dockComponentKeys: Set<String> = emptySet(),
        autoArrange: Boolean = false,
        blockedCells: Set<Triple<Int, Int, Int>> = emptySet(),
    ): List<ResolvedHomeItem> {
        if (allApps.isEmpty()) return emptyList()
        val nonDockApps = if (dockComponentKeys.isEmpty()) {
            allApps
        } else {
            allApps.filterNot { it.componentKey in dockComponentKeys }
        }
        val nonDockByKey = nonDockApps.associateBy { it.componentKey }

        if (savedPlacements == null) {
            val defaults = buildDefaultHomeOnlyPlacements(nonDockApps, gridSize)
            val placements = if (blockedCells.isEmpty()) {
                defaults
            } else {
                compactHomeOnlyPlacements(defaults, gridSize, blockedCells)
            }
            return placements.mapIndexed { index, placement ->
                ResolvedHomeItem(app = nonDockApps[index], placement = placement)
            }
        }

        if (autoArrange) {
            val orderedPairs = mutableListOf<Pair<AppInfo, HomeItemPlacement>>()
            val presentKeys = mutableSetOf<String>()
            val seenIds = mutableSetOf<String>()
            val sortedSaved = savedPlacements.sortedWith(
                compareBy({ it.page }, { it.row }, { it.column })
            )
            for (raw in sortedSaved) {
                val matchedApp = findAppByKeyOrPackage(nonDockApps, raw.componentKey, raw.packageName) ?: continue
                if (!presentKeys.add(matchedApp.componentKey)) continue
                val app = nonDockByKey[matchedApp.componentKey] ?: matchedApp
                val instanceId = if (raw.id.isNotBlank() && seenIds.add(raw.id)) {
                    raw.id
                } else {
                    nextUniqueId(seenIds)
                }
                orderedPairs.add(
                    app to raw.copy(
                        packageName = app.packageName,
                        componentKey = app.componentKey,
                        id = instanceId,
                    )
                )
            }
            for (app in nonDockApps) {
                if (!presentKeys.add(app.componentKey)) continue
                orderedPairs.add(
                    app to HomeItemPlacement(
                        packageName = app.packageName,
                        componentKey = app.componentKey,
                        page = 0,
                        column = 0,
                        row = 0,
                        id = nextUniqueId(seenIds),
                    )
                )
            }
            val compacted = compactHomeOnlyPlacements(
                orderedPlacements = orderedPairs.map { it.second },
                gridSize = gridSize,
                blockedCells = blockedCells,
            )
            return orderedPairs.mapIndexed { index, (app, _) ->
                ResolvedHomeItem(app = app, placement = compacted[index])
            }
        }

        val resolved = mutableListOf<ResolvedHomeItem>()
        val occupied = blockedCells.toMutableSet()
        val presentKeys = mutableSetOf<String>()
        val seenIds = mutableSetOf<String>()

        val sortedSaved = savedPlacements.sortedWith(
            compareBy({ it.page }, { it.row }, { it.column })
        )
        for (raw in sortedSaved) {
            val matchedApp = findAppByKeyOrPackage(nonDockApps, raw.componentKey, raw.packageName) ?: continue
            if (!presentKeys.add(matchedApp.componentKey)) continue
            val app = nonDockByKey[matchedApp.componentKey] ?: matchedApp
            val fitsGrid = raw.page >= 0 &&
                raw.column in 0 until gridSize.columns &&
                raw.row in 0 until gridSize.rows
            val coord = Triple(raw.page, raw.column, raw.row)
            val finalCoord = if (fitsGrid && coord !in occupied) {
                coord
            } else {
                findNearestFreeCell(
                    occupied = occupied,
                    preferredPage = raw.page.coerceAtLeast(0),
                    preferredCol = raw.column.coerceIn(0, gridSize.columns - 1),
                    preferredRow = raw.row.coerceIn(0, gridSize.rows - 1),
                    gridSize = gridSize,
                )
            }
            val instanceId = if (raw.id.isNotBlank() && seenIds.add(raw.id)) {
                raw.id
            } else {
                nextUniqueId(seenIds)
            }
            occupied.add(finalCoord)
            resolved.add(
                ResolvedHomeItem(
                    app = app,
                    placement = HomeItemPlacement(
                        packageName = app.packageName,
                        componentKey = app.componentKey,
                        page = finalCoord.first,
                        column = finalCoord.second,
                        row = finalCoord.third,
                        id = instanceId,
                    ),
                )
            )
        }

        // Place newly installed apps or apps unpinned from the dock into the first free slot
        // starting from the last occupied page so existing free coordinates stay untouched.
        val appendStartPage = occupied.maxOfOrNull { it.first } ?: 0
        for (app in nonDockApps) {
            if (!presentKeys.add(app.componentKey)) continue
            val cell = findFirstFreeCellFromPage(
                occupied = occupied,
                preferredPage = appendStartPage,
                gridSize = gridSize,
            )
            occupied.add(cell)
            resolved.add(
                ResolvedHomeItem(
                    app = app,
                    placement = HomeItemPlacement(
                        packageName = app.packageName,
                        componentKey = app.componentKey,
                        page = cell.first,
                        column = cell.second,
                        row = cell.third,
                        id = nextUniqueId(seenIds),
                    ),
                )
            )
        }

        return resolved
    }

    /**
     * Places [draggedPlacement] at ([targetPage], [targetColumn], [targetRow]) using free-grid
     * coordinates. If the destination cell is empty, no other item moves. If occupied, items to
     * the right cascade +1 column rightward; if the rightmost cell of a row overflows the grid
     * width, it wraps safely to column 0 of the next row (and onto page + 1 if the page is full)
     * so no app is ever lost or placed out of bounds for 4x6, 4x7, or 5x6 grids.
     */
    fun placeWithHorizontalRightCascade(
        currentPlacements: List<HomeItemPlacement>,
        draggedPlacement: HomeItemPlacement,
        targetPage: Int,
        targetColumn: Int,
        targetRow: Int,
        gridSize: HomeGridSize,
        blockedCells: Set<Triple<Int, Int, Int>> = emptySet(),
    ): List<HomeItemPlacement> {
        val rawPage = targetPage.coerceAtLeast(0)
        val rawCol = targetColumn.coerceIn(0, gridSize.columns - 1)
        val rawRow = targetRow.coerceIn(0, gridSize.rows - 1)
        val rawTarget = Triple(rawPage, rawCol, rawRow)
        val targetCell = if (rawTarget !in blockedCells) {
            rawTarget
        } else {
            findNearestFreeCell(
                occupied = blockedCells,
                preferredPage = rawPage,
                preferredCol = rawCol,
                preferredRow = rawRow,
                gridSize = gridSize,
            )
        }
        val safePage = targetCell.first
        val safeCol = targetCell.second
        val safeRow = targetCell.third

        val remaining = currentPlacements.filterNot { it.id == draggedPlacement.id }
        val cellMap = LinkedHashMap<Triple<Int, Int, Int>, HomeItemPlacement>(remaining.size + 1)
        for (item in remaining) {
            val cell = Triple(
                item.page.coerceAtLeast(0),
                item.column.coerceIn(0, gridSize.columns - 1),
                item.row.coerceIn(0, gridSize.rows - 1),
            )
            if (cell !in cellMap && cell !in blockedCells) {
                cellMap[cell] = item
            } else {
                val fallback = findNearestFreeCell(
                    occupied = cellMap.keys + blockedCells,
                    preferredPage = cell.first,
                    preferredCol = cell.second,
                    preferredRow = cell.third,
                    gridSize = gridSize,
                )
                cellMap[fallback] = item.copy(
                    page = fallback.first,
                    column = fallback.second,
                    row = fallback.third,
                )
            }
        }

        val placedDragged = draggedPlacement.copy(
            page = safePage,
            column = safeCol,
            row = safeRow,
        )

        val initialOccupant = cellMap.remove(targetCell)
        cellMap[targetCell] = placedDragged

        if (initialOccupant != null) {
            var carry: HomeItemPlacement = initialOccupant
            var curPage = safePage
            var curCol = safeCol
            var curRow = safeRow

            while (true) {
                var nextCell = nextReadingOrderCell(
                    page = curPage,
                    column = curCol,
                    row = curRow,
                    gridSize = gridSize,
                )
                while (nextCell in blockedCells) {
                    nextCell = nextReadingOrderCell(
                        page = nextCell.first,
                        column = nextCell.second,
                        row = nextCell.third,
                        gridSize = gridSize,
                    )
                }
                val movedCarry = carry.copy(
                    page = nextCell.first,
                    column = nextCell.second,
                    row = nextCell.third,
                )
                val displaced = cellMap.remove(nextCell)
                cellMap[nextCell] = movedCarry
                if (displaced == null) break
                carry = displaced
                curPage = nextCell.first
                curCol = nextCell.second
                curRow = nextCell.third
            }
        }

        return cellMap.values.toList()
    }

    private fun nextReadingOrderCell(
        page: Int,
        column: Int,
        row: Int,
        gridSize: HomeGridSize,
    ): Triple<Int, Int, Int> {
        return when {
            column + 1 < gridSize.columns -> Triple(page, column + 1, row)
            row + 1 < gridSize.rows -> Triple(page, 0, row + 1)
            else -> Triple(page + 1, 0, 0)
        }
    }

    /**
     * Moves or places an item in Home-Only mode.
     * - When [autoArrange] is false: uses free-grid coordinates + rightward cascade displacement.
     * - When [autoArrange] is true: inserts at the target reading-order index and compacts all
     *   icons seamlessly with zero empty spaces between them.
     */
    fun reorderHomeOnly(
        currentPlacements: List<HomeItemPlacement>,
        app: AppInfo,
        source: DragSource,
        sourceHomeItem: HomeItemPlacement?,
        targetPage: Int,
        targetColumn: Int,
        targetRow: Int,
        gridSize: HomeGridSize,
        autoArrange: Boolean = false,
        blockedCells: Set<Triple<Int, Int, Int>> = emptySet(),
    ): List<HomeItemPlacement> {
        val safePage = targetPage.coerceAtLeast(0)
        val safeCol = targetColumn.coerceIn(0, gridSize.columns - 1)
        val safeRow = targetRow.coerceIn(0, gridSize.rows - 1)

        if (autoArrange) {
            val ordered = currentPlacements
                .sortedWith(compareBy({ it.page }, { it.row }, { it.column }))
                .toMutableList()
            val targetLinearIndex = unblockedReadingOrderIndex(
                targetPage = safePage,
                targetColumn = safeCol,
                targetRow = safeRow,
                gridSize = gridSize,
                blockedCells = blockedCells,
            )

            if (source == DragSource.HOME && sourceHomeItem != null) {
                val existingIdx = ordered.indexOfFirst { it.id == sourceHomeItem.id }.takeIf { it >= 0 }
                    ?: ordered.indexOfFirst {
                        it.componentKey == sourceHomeItem.componentKey || it.packageName == sourceHomeItem.packageName
                    }
                if (existingIdx < 0) return compactHomeOnlyPlacements(ordered, gridSize, blockedCells)
                val moving = ordered.removeAt(existingIdx)
                val insertAt = targetLinearIndex.coerceIn(0, ordered.size)
                ordered.add(insertAt, moving)
                return compactHomeOnlyPlacements(ordered, gridSize, blockedCells)
            }

            // Source is DOCK or external insert
            val deduped = ordered.filterNot {
                it.componentKey == app.componentKey ||
                    (it.componentKey.isBlank() && it.packageName == app.packageName)
            }.toMutableList()
            val existingIds = deduped.map { it.id }.toMutableSet()
            val inserted = HomeItemPlacement(
                packageName = app.packageName,
                componentKey = app.componentKey,
                page = safePage,
                column = safeCol,
                row = safeRow,
                id = nextUniqueId(existingIds),
            )
            val insertAt = targetLinearIndex.coerceIn(0, deduped.size)
            deduped.add(insertAt, inserted)
            return compactHomeOnlyPlacements(deduped, gridSize, blockedCells)
        }

        if (source == DragSource.HOME && sourceHomeItem != null) {
            val draggedItem = currentPlacements.firstOrNull { it.id == sourceHomeItem.id }
                ?: currentPlacements.firstOrNull {
                    it.componentKey == sourceHomeItem.componentKey || it.packageName == sourceHomeItem.packageName
                }
                ?: return currentPlacements

            if (draggedItem.page == safePage &&
                draggedItem.column == safeCol &&
                draggedItem.row == safeRow &&
                Triple(safePage, safeCol, safeRow) !in blockedCells
            ) {
                return currentPlacements
            }
            return placeWithHorizontalRightCascade(
                currentPlacements = currentPlacements,
                draggedPlacement = draggedItem,
                targetPage = safePage,
                targetColumn = safeCol,
                targetRow = safeRow,
                gridSize = gridSize,
                blockedCells = blockedCells,
            )
        }

        // Source is DOCK (or external insert): deduplicate in Home-Only and insert at exact target cell
        val deduped = currentPlacements.filterNot {
            it.componentKey == app.componentKey ||
                (it.componentKey.isBlank() && it.packageName == app.packageName)
        }
        val existingIds = deduped.map { it.id }.toMutableSet()
        val inserted = HomeItemPlacement(
            packageName = app.packageName,
            componentKey = app.componentKey,
            page = safePage,
            column = safeCol,
            row = safeRow,
            id = nextUniqueId(existingIds),
        )
        return placeWithHorizontalRightCascade(
            currentPlacements = deduped,
            draggedPlacement = inserted,
            targetPage = safePage,
            targetColumn = safeCol,
            targetRow = safeRow,
            gridSize = gridSize,
            blockedCells = blockedCells,
        )
    }

    /**
     * Replaces a Home-only item in-place (used when swapping a Home app with a docked app).
     * When [autoArrange] is true, compacts all remaining items gap-free around [blockedCells]
     * while preserving order.
     */
    fun replaceInHomeOnly(
        currentPlacements: List<HomeItemPlacement>,
        sourceHomeItem: HomeItemPlacement,
        replacementApp: AppInfo,
        gridSize: HomeGridSize,
        autoArrange: Boolean = false,
        blockedCells: Set<Triple<Int, Int, Int>> = emptySet(),
    ): List<HomeItemPlacement> {
        val mutable = currentPlacements.toMutableList()
        val idx = mutable.indexOfFirst { it.id == sourceHomeItem.id }.takeIf { it >= 0 }
            ?: mutable.indexOfFirst {
                it.componentKey == sourceHomeItem.componentKey || it.packageName == sourceHomeItem.packageName
            }
        val existingIds = mutable.map { it.id }.toMutableSet()
        val rawPage = sourceHomeItem.page.coerceAtLeast(0)
        val rawCol = sourceHomeItem.column.coerceIn(0, gridSize.columns - 1)
        val rawRow = sourceHomeItem.row.coerceIn(0, gridSize.rows - 1)
        val rawCoord = Triple(rawPage, rawCol, rawRow)
        val finalCoord = if (rawCoord !in blockedCells) {
            rawCoord
        } else {
            val occupied = blockedCells + mutable.mapIndexedNotNull { i, item ->
                if (i == idx) null else Triple(item.page, item.column, item.row)
            }
            findNearestFreeCell(
                occupied = occupied,
                preferredPage = rawPage,
                preferredCol = rawCol,
                preferredRow = rawRow,
                gridSize = gridSize,
            )
        }
        val replacement = HomeItemPlacement(
            packageName = replacementApp.packageName,
            componentKey = replacementApp.componentKey,
            page = finalCoord.first,
            column = finalCoord.second,
            row = finalCoord.third,
            id = nextUniqueId(existingIds),
        )
        if (idx >= 0) {
            mutable[idx] = replacement
        } else {
            mutable.add(replacement)
        }
        return if (autoArrange) {
            compactHomeOnlyPlacements(
                orderedPlacements = mutable.sortedWith(
                    compareBy({ it.page }, { it.row }, { it.column })
                ),
                gridSize = gridSize,
                blockedCells = blockedCells,
            )
        } else {
            mutable
        }
    }

    fun moveOrPlaceOnHome(
        currentPlacements: List<HomeItemPlacement>,
        app: AppInfo,
        source: DragSource,
        sourceHomeItem: HomeItemPlacement?,
        targetPage: Int,
        targetColumn: Int,
        targetRow: Int,
        gridSize: HomeGridSize,
        blockedCells: Set<Triple<Int, Int, Int>> = emptySet(),
    ): List<HomeItemPlacement> {
        val safePage = targetPage.coerceAtLeast(0)
        val safeCol = targetColumn.coerceIn(0, gridSize.columns - 1)
        val safeRow = targetRow.coerceIn(0, gridSize.rows - 1)

        if (source == DragSource.HOME && sourceHomeItem != null) {
            val draggedItem = currentPlacements.firstOrNull {
                it.id == sourceHomeItem.id
            } ?: currentPlacements.firstOrNull {
                it.page == sourceHomeItem.page &&
                    it.column == sourceHomeItem.column &&
                    it.row == sourceHomeItem.row &&
                    (it.componentKey == sourceHomeItem.componentKey || it.packageName == sourceHomeItem.packageName)
            } ?: return currentPlacements

            if (draggedItem.page == safePage &&
                draggedItem.column == safeCol &&
                draggedItem.row == safeRow &&
                Triple(safePage, safeCol, safeRow) !in blockedCells
            ) {
                return currentPlacements
            }

            return placeWithHorizontalRightCascade(
                currentPlacements = currentPlacements,
                draggedPlacement = draggedItem,
                targetPage = safePage,
                targetColumn = safeCol,
                targetRow = safeRow,
                gridSize = gridSize,
                blockedCells = blockedCells,
            )
        }

        // Source is DRAWER or DOCK: place a new independent instance with a unique instanceId
        val existingIds = currentPlacements.map { it.id }.toMutableSet()
        val newItem = HomeItemPlacement(
            packageName = app.packageName,
            componentKey = app.componentKey,
            page = safePage,
            column = safeCol,
            row = safeRow,
            id = nextUniqueId(existingIds),
        )
        return placeWithHorizontalRightCascade(
            currentPlacements = currentPlacements,
            draggedPlacement = newItem,
            targetPage = safePage,
            targetColumn = safeCol,
            targetRow = safeRow,
            gridSize = gridSize,
            blockedCells = blockedCells,
        )
    }

    fun addAppToHome(
        currentPlacements: List<HomeItemPlacement>,
        app: AppInfo,
        preferredPage: Int,
        gridSize: HomeGridSize,
        blockedCells: Set<Triple<Int, Int, Int>> = emptySet(),
    ): List<HomeItemPlacement> {
        val safePage = preferredPage.coerceAtLeast(0)
        val occupied = currentPlacements.map { Triple(it.page, it.column, it.row) }.toSet() + blockedCells
        val existingIds = currentPlacements.map { it.id }.toMutableSet()
        val targetCell = findFirstFreeCellFromPage(occupied, safePage, gridSize)
        val newItem = HomeItemPlacement(
            packageName = app.packageName,
            componentKey = app.componentKey,
            page = targetCell.first,
            column = targetCell.second,
            row = targetCell.third,
            id = nextUniqueId(existingIds),
        )
        return currentPlacements + newItem
    }

    fun removeFromHome(
        currentPlacements: List<HomeItemPlacement>,
        target: HomeItemPlacement,
    ): List<HomeItemPlacement> {
        val hasExactIdMatch = target.id.isNotBlank() && currentPlacements.any { it.id == target.id }
        return if (hasExactIdMatch) {
            currentPlacements.filterNot { it.id == target.id }
        } else {
            currentPlacements.filterNot {
                it.page == target.page &&
                    it.column == target.column &&
                    it.row == target.row &&
                    (it.componentKey == target.componentKey || it.packageName == target.packageName)
            }
        }
    }

    fun placeOnDockSlot(
        currentSlotKeys: List<String?>,
        allApps: List<AppInfo>,
        app: AppInfo,
        source: DragSource,
        sourceDockIndex: Int?,
        targetSlotIndex: Int,
    ): DockDropOutcome {
        val safeTarget = targetSlotIndex.coerceIn(0, LauncherPreferencesRepository.MAX_DOCK_APPS - 1)
        val slots = MutableList(LauncherPreferencesRepository.MAX_DOCK_APPS) { idx ->
            currentSlotKeys.getOrNull(idx)
        }

        if (source == DragSource.DOCK && sourceDockIndex != null) {
            val safeSource = sourceDockIndex.coerceIn(0, LauncherPreferencesRepository.MAX_DOCK_APPS - 1)
            if (safeSource == safeTarget) {
                return DockDropOutcome(slots)
            }
            val tmp = slots[safeTarget]
            slots[safeTarget] = slots[safeSource]
            slots[safeSource] = tmp
            return DockDropOutcome(slots)
        }

        // Check if app is already in the dock (avoid duplicates by moving/swapping slots)
        val existingIdx = slots.indexOfFirst { key ->
            if (key == null) return@indexOfFirst false
            val existingApp = findAppByKeyOrPackage(allApps, key, key)
            key == app.componentKey || existingApp?.componentKey == app.componentKey
        }
        if (existingIdx != -1) {
            if (existingIdx == safeTarget) return DockDropOutcome(slots)
            val tmp = slots[safeTarget]
            slots[safeTarget] = slots[existingIdx]
            slots[existingIdx] = tmp
            return DockDropOutcome(slots)
        }

        val previousAtTarget = slots[safeTarget]
        if (previousAtTarget == null) {
            slots[safeTarget] = app.componentKey
            return DockDropOutcome(slots)
        }

        if (source == DragSource.HOME) {
            // Swap the displaced dock app back into the Home cell
            slots[safeTarget] = app.componentKey
            return DockDropOutcome(updatedDockSlots = slots, swappedOutAppKey = previousAtTarget)
        }

        // Source is DRAWER and target slot is occupied: shift displaced app to a free slot if one exists
        val emptyIdx = slots.indexOfFirst { it == null }
        if (emptyIdx != -1) {
            slots[emptyIdx] = previousAtTarget
        }
        slots[safeTarget] = app.componentKey
        return DockDropOutcome(slots)
    }

    fun findNearestFreeCell(
        occupied: Set<Triple<Int, Int, Int>>,
        preferredPage: Int,
        preferredCol: Int,
        preferredRow: Int,
        gridSize: HomeGridSize,
    ): Triple<Int, Int, Int> {
        val samePageCandidates = buildList {
            for (r in 0 until gridSize.rows) {
                for (c in 0 until gridSize.columns) {
                    val candidate = Triple(preferredPage, c, r)
                    if (candidate !in occupied) {
                        val dc = c - preferredCol
                        val dr = r - preferredRow
                        add((dc * dc + dr * dr) to candidate)
                    }
                }
            }
        }
        if (samePageCandidates.isNotEmpty()) {
            return samePageCandidates
                .sortedWith(compareBy({ it.first }, { it.second.third }, { it.second.second }))
                .first()
                .second
        }

        var page = preferredPage + 1
        while (true) {
            for (r in 0 until gridSize.rows) {
                for (c in 0 until gridSize.columns) {
                    val candidate = Triple(page, c, r)
                    if (candidate !in occupied) return candidate
                }
            }
            page++
        }
    }

    private fun findFirstFreeCellFromPage(
        occupied: Set<Triple<Int, Int, Int>>,
        preferredPage: Int,
        gridSize: HomeGridSize,
    ): Triple<Int, Int, Int> {
        var page = preferredPage.coerceAtLeast(0)
        while (true) {
            for (r in 0 until gridSize.rows) {
                for (c in 0 until gridSize.columns) {
                    val candidate = Triple(page, c, r)
                    if (candidate !in occupied) return candidate
                }
            }
            page++
        }
    }

    private fun nextUniqueId(existingIds: MutableSet<String>): String {
        var candidate = UUID.randomUUID().toString()
        while (!existingIds.add(candidate)) {
            candidate = UUID.randomUUID().toString()
        }
        return candidate
    }

    /**
     * Clamps a [WidgetPlacement] so its span and anchor cell stay strictly within [gridSize].
     */
    fun clampWidgetToGrid(
        widget: WidgetPlacement,
        gridSize: HomeGridSize,
    ): WidgetPlacement {
        val safeSpanX = widget.spanX.coerceIn(1, gridSize.columns)
        val safeSpanY = widget.spanY.coerceIn(1, gridSize.rows)
        val safeCol = widget.column.coerceIn(0, (gridSize.columns - safeSpanX).coerceAtLeast(0))
        val safeRow = widget.row.coerceIn(0, (gridSize.rows - safeSpanY).coerceAtLeast(0))
        return widget.copy(
            page = widget.page.coerceAtLeast(0),
            column = safeCol,
            row = safeRow,
            spanX = safeSpanX,
            spanY = safeSpanY,
        )
    }

    fun widgetFootprintCells(
        page: Int,
        column: Int,
        row: Int,
        spanX: Int,
        spanY: Int,
        gridSize: HomeGridSize,
    ): Set<Triple<Int, Int, Int>> {
        val safePage = page.coerceAtLeast(0)
        val safeSpanX = spanX.coerceIn(1, gridSize.columns)
        val safeSpanY = spanY.coerceIn(1, gridSize.rows)
        val safeCol = column.coerceIn(0, (gridSize.columns - safeSpanX).coerceAtLeast(0))
        val safeRow = row.coerceIn(0, (gridSize.rows - safeSpanY).coerceAtLeast(0))
        return buildSet {
            for (r in safeRow until (safeRow + safeSpanY)) {
                for (c in safeCol until (safeCol + safeSpanX)) {
                    add(Triple(safePage, c, r))
                }
            }
        }
    }

    fun widgetOccupiedCells(
        widgets: List<WidgetPlacement>,
        gridSize: HomeGridSize,
    ): Set<Triple<Int, Int, Int>> {
        if (widgets.isEmpty()) return emptySet()
        return buildSet {
            for (widget in widgets) {
                addAll(
                    widgetFootprintCells(
                        page = widget.page,
                        column = widget.column,
                        row = widget.row,
                        spanX = widget.spanX,
                        spanY = widget.spanY,
                        gridSize = gridSize,
                    )
                )
            }
        }
    }

    fun cellItemWidgetsOccupiedCells(
        widgets: List<CellItem.Widget>,
        gridSize: HomeGridSize,
    ): Set<Triple<Int, Int, Int>> {
        if (widgets.isEmpty()) return emptySet()
        return buildSet {
            for (widget in widgets) {
                addAll(
                    widgetFootprintCells(
                        page = widget.page,
                        column = widget.col,
                        row = widget.row,
                        spanX = widget.spanX,
                        spanY = widget.spanY,
                        gridSize = gridSize,
                    )
                )
            }
        }
    }

    fun resolveTotalPageCountWithWidgets(
        placements: List<HomeItemPlacement>,
        widgets: List<WidgetPlacement>,
        explicitEmptyPages: Set<Int> = emptySet(),
    ): Int {
        val maxAppPage = placements.maxOfOrNull { it.page.coerceAtLeast(0) } ?: 0
        val maxWidgetPage = widgets.maxOfOrNull { it.page.coerceAtLeast(0) } ?: 0
        val maxExplicit = explicitEmptyPages.maxOfOrNull { it.coerceAtLeast(0) } ?: -1
        return maxOf(1, maxAppPage + 1, maxWidgetPage + 1, maxExplicit + 1)
    }

    /**
     * Places [newWidget] onto the active grid while keeping existing app icons intact by default:
     * 1. Optionally removes [sourcePlacement] only when [removeSourcePlacement] is true.
     * 2. When [sourcePlacement] is provided, anchors near `(sourcePlacement.page, column, row)`
     *    (clamped inward so `col + spanX <= gridCols` and `row + spanY <= gridRows`).
     * 3. When [sourcePlacement] is null (adding from Drawer or Overview), looks for an empty
     *    non-overlapping footprint on [preferredPage] first; if none fits with zero overlap, picks
     *    the valid footprint on [preferredPage] overlapping the fewest app icons (or spills to a
     *    subsequent page if blocked by other widgets).
     * 4. Displaces every overlapping app icon rightward (`col + 1`) in cascading reading order,
     *    skipping widget footprint cells so no app is ever lost or hidden beneath a widget.
     */
    fun placeWidgetWithHorizontalCascade(
        currentPlacements: List<HomeItemPlacement>,
        currentWidgets: List<WidgetPlacement>,
        sourcePlacement: HomeItemPlacement? = null,
        newWidget: WidgetPlacement,
        gridSize: HomeGridSize,
        autoArrange: Boolean = false,
        preferredPage: Int = sourcePlacement?.page ?: newWidget.page,
        removeSourcePlacement: Boolean = false,
    ): BecomeWidgetResult {
        val remainingApps = if (removeSourcePlacement && sourcePlacement != null) {
            currentPlacements.filterNot { it.id == sourcePlacement.id }
        } else {
            currentPlacements
        }
        val existingWidgets = currentWidgets
            .filterNot { it.id == newWidget.id || it.appWidgetId == newWidget.appWidgetId }
            .map { clampWidgetToGrid(it, gridSize) }

        val existingWidgetCells = widgetOccupiedCells(existingWidgets, gridSize)
        val safeSpanX = newWidget.spanX.coerceIn(1, gridSize.columns)
        val safeSpanY = newWidget.spanY.coerceIn(1, gridSize.rows)
        val safePage = preferredPage.coerceAtLeast(0)

        val finalAnchor = if (sourcePlacement != null) {
            val clampedDesired = clampWidgetToGrid(
                widget = newWidget.copy(
                    page = sourcePlacement.page.coerceAtLeast(0),
                    column = sourcePlacement.column,
                    row = sourcePlacement.row,
                ),
                gridSize = gridSize,
            )
            findNearestNonOverlappingWidgetAnchor(
                existingWidgetCells = existingWidgetCells,
                preferredPage = clampedDesired.page,
                preferredCol = clampedDesired.column,
                preferredRow = clampedDesired.row,
                spanX = clampedDesired.spanX,
                spanY = clampedDesired.spanY,
                gridSize = gridSize,
            )
        } else {
            findBestWidgetAnchorForPage(
                existingWidgetCells = existingWidgetCells,
                occupiedAppCells = remainingApps.mapTo(HashSet()) {
                    Triple(it.page.coerceAtLeast(0), it.column, it.row)
                },
                preferredPage = safePage,
                spanX = safeSpanX,
                spanY = safeSpanY,
                gridSize = gridSize,
            )
        }
        val placedWidget = clampWidgetToGrid(
            widget = newWidget.copy(
                page = finalAnchor.first,
                column = finalAnchor.second,
                row = finalAnchor.third,
            ),
            gridSize = gridSize,
        )
        val updatedWidgets = existingWidgets + placedWidget
        val cascadedPlacements = cascadeAppsOutOfWidgetFootprint(
            remainingApps = remainingApps,
            updatedWidgets = updatedWidgets,
            targetWidget = placedWidget,
            gridSize = gridSize,
        )
        val updatedPlacements = if (autoArrange) {
            compactHomeOnlyPlacements(
                orderedPlacements = cascadedPlacements.sortedWith(
                    compareBy({ it.page }, { it.row }, { it.column })
                ),
                gridSize = gridSize,
                blockedCells = widgetOccupiedCells(updatedWidgets, gridSize),
            )
        } else {
            cascadedPlacements
        }

        return BecomeWidgetResult(
            updatedPlacements = updatedPlacements,
            updatedWidgets = updatedWidgets,
            placedWidget = placedWidget,
        )
    }

    /**
     * Resizes an existing widget to `(newCol, newRow, newSpanX, newSpanY)` on its current page.
     * Enforces [resizeBounds] (if provided) and grid bounds, rejects overlapping any other widget
     * (returning `null`), and cascades overlapping app icons rightward (`col + 1`) cleanly.
     * When [autoArrange] is true, re-runs widget-aware compaction so icons flow around all widgets.
     */
    fun resizeWidgetWithHorizontalCascade(
        currentPlacements: List<HomeItemPlacement>,
        currentWidgets: List<WidgetPlacement>,
        targetWidgetId: String,
        newCol: Int,
        newRow: Int,
        newSpanX: Int,
        newSpanY: Int,
        gridSize: HomeGridSize,
        resizeBounds: WidgetResizeBounds? = null,
        autoArrange: Boolean = false,
        fallbackTarget: WidgetPlacement? = null,
    ): BecomeWidgetResult? {
        val target = currentWidgets.firstOrNull { it.id == targetWidgetId }
            ?: fallbackTarget?.let { fb ->
                if (fb.appWidgetId >= 0) {
                    currentWidgets.firstOrNull { it.appWidgetId == fb.appWidgetId } ?: fb
                } else {
                    fb
                }
            }
            ?: return null
        val isSameWidget: (WidgetPlacement) -> Boolean = { candidate ->
            candidate.id == target.id ||
                candidate.id == targetWidgetId ||
                (target.appWidgetId >= 0 && candidate.appWidgetId == target.appWidgetId)
        }
        val otherWidgets = currentWidgets
            .filterNot(isSameWidget)
            .map { clampWidgetToGrid(it, gridSize) }

        val minX = (resizeBounds?.minSpanX ?: 1).coerceIn(1, gridSize.columns)
        val maxX = (resizeBounds?.maxSpanX ?: gridSize.columns).coerceIn(minX, gridSize.columns)
        val minY = (resizeBounds?.minSpanY ?: 1).coerceIn(1, gridSize.rows)
        val maxY = (resizeBounds?.maxSpanY ?: gridSize.rows).coerceIn(minY, gridSize.rows)

        val safeSpanX = newSpanX.coerceIn(minX, maxX)
        val safeSpanY = newSpanY.coerceIn(minY, maxY)
        val safeCol = newCol.coerceIn(0, (gridSize.columns - safeSpanX).coerceAtLeast(0))
        val safeRow = newRow.coerceIn(0, (gridSize.rows - safeSpanY).coerceAtLeast(0))
        val safePage = target.page.coerceAtLeast(0)

        val proposedFootprint = widgetFootprintCells(
            page = safePage,
            column = safeCol,
            row = safeRow,
            spanX = safeSpanX,
            spanY = safeSpanY,
            gridSize = gridSize,
        )
        val otherWidgetCells = widgetOccupiedCells(otherWidgets, gridSize)
        if (proposedFootprint.any { it in otherWidgetCells }) {
            return null
        }

        val resizedWidget = target.copy(
            page = safePage,
            column = safeCol,
            row = safeRow,
            spanX = safeSpanX,
            spanY = safeSpanY,
        )
        val updatedWidgets = otherWidgets + resizedWidget
        val cascadedPlacements = cascadeAppsOutOfWidgetFootprint(
            remainingApps = currentPlacements,
            updatedWidgets = updatedWidgets,
            targetWidget = resizedWidget,
            gridSize = gridSize,
        )
        val updatedPlacements = if (autoArrange) {
            compactHomeOnlyPlacements(
                orderedPlacements = cascadedPlacements.sortedWith(
                    compareBy({ it.page }, { it.row }, { it.column })
                ),
                gridSize = gridSize,
                blockedCells = widgetOccupiedCells(updatedWidgets, gridSize),
            )
        } else {
            cascadedPlacements
        }

        return BecomeWidgetResult(
            updatedPlacements = updatedPlacements,
            updatedWidgets = updatedWidgets,
            placedWidget = resizedWidget,
        )
    }

    /**
     * Moves an existing widget to `(targetPage, targetCol, targetRow)` while keeping its
     * `(spanX × spanY)` footprint, clamping the drop anchor so `col + spanX <= gridCols` and
     * `row + spanY <= gridRows`. Returns `null` if the footprint overlaps another widget;
     * otherwise cascades overlapping app icons rightward (`col + 1`) cleanly. When [autoArrange]
     * is true, re-runs widget-aware compaction so icons flow around all widgets.
     */
    fun moveWidgetWithHorizontalCascade(
        currentPlacements: List<HomeItemPlacement>,
        currentWidgets: List<WidgetPlacement>,
        targetWidgetId: String,
        targetPage: Int,
        targetCol: Int,
        targetRow: Int,
        gridSize: HomeGridSize,
        autoArrange: Boolean = false,
        fallbackTarget: WidgetPlacement? = null,
    ): BecomeWidgetResult? {
        val target = currentWidgets.firstOrNull { it.id == targetWidgetId }
            ?: fallbackTarget?.let { fb ->
                if (fb.appWidgetId >= 0) {
                    currentWidgets.firstOrNull { it.appWidgetId == fb.appWidgetId } ?: fb
                } else {
                    fb
                }
            }
            ?: return null
        val isSameWidget: (WidgetPlacement) -> Boolean = { candidate ->
            candidate.id == target.id ||
                candidate.id == targetWidgetId ||
                (target.appWidgetId >= 0 && candidate.appWidgetId == target.appWidgetId)
        }
        val otherWidgets = currentWidgets
            .filterNot(isSameWidget)
            .map { clampWidgetToGrid(it, gridSize) }

        val safeSpanX = target.spanX.coerceIn(1, gridSize.columns)
        val safeSpanY = target.spanY.coerceIn(1, gridSize.rows)
        val safePage = targetPage.coerceAtLeast(0)
        val safeCol = targetCol.coerceIn(0, (gridSize.columns - safeSpanX).coerceAtLeast(0))
        val safeRow = targetRow.coerceIn(0, (gridSize.rows - safeSpanY).coerceAtLeast(0))

        val proposedFootprint = widgetFootprintCells(
            page = safePage,
            column = safeCol,
            row = safeRow,
            spanX = safeSpanX,
            spanY = safeSpanY,
            gridSize = gridSize,
        )
        val otherWidgetCells = widgetOccupiedCells(otherWidgets, gridSize)
        if (proposedFootprint.any { it in otherWidgetCells }) {
            return null
        }

        val movedWidget = target.copy(
            page = safePage,
            column = safeCol,
            row = safeRow,
            spanX = safeSpanX,
            spanY = safeSpanY,
        )
        val updatedWidgets = otherWidgets + movedWidget
        val cascadedPlacements = cascadeAppsOutOfWidgetFootprint(
            remainingApps = currentPlacements,
            updatedWidgets = updatedWidgets,
            targetWidget = movedWidget,
            gridSize = gridSize,
        )
        val updatedPlacements = if (autoArrange) {
            compactHomeOnlyPlacements(
                orderedPlacements = cascadedPlacements.sortedWith(
                    compareBy({ it.page }, { it.row }, { it.column })
                ),
                gridSize = gridSize,
                blockedCells = widgetOccupiedCells(updatedWidgets, gridSize),
            )
        } else {
            cascadedPlacements
        }

        return BecomeWidgetResult(
            updatedPlacements = updatedPlacements,
            updatedWidgets = updatedWidgets,
            placedWidget = movedWidget,
        )
    }

    private fun cascadeAppsOutOfWidgetFootprint(
        remainingApps: List<HomeItemPlacement>,
        updatedWidgets: List<WidgetPlacement>,
        targetWidget: WidgetPlacement,
        gridSize: HomeGridSize,
    ): List<HomeItemPlacement> {
        val allBlockedCells = widgetOccupiedCells(updatedWidgets, gridSize)
        val targetFootprint = widgetFootprintCells(
            page = targetWidget.page,
            column = targetWidget.column,
            row = targetWidget.row,
            spanX = targetWidget.spanX,
            spanY = targetWidget.spanY,
            gridSize = gridSize,
        )

        val overlappingApps = remainingApps
            .filter { Triple(it.page, it.column, it.row) in targetFootprint }
            .sortedWith(compareBy({ it.page }, { it.row }, { it.column }))
        val stationaryApps = remainingApps.filterNot { Triple(it.page, it.column, it.row) in targetFootprint }

        val cellMap = LinkedHashMap<Triple<Int, Int, Int>, HomeItemPlacement>(remainingApps.size)
        for (app in stationaryApps) {
            val cell = Triple(
                app.page.coerceAtLeast(0),
                app.column.coerceIn(0, gridSize.columns - 1),
                app.row.coerceIn(0, gridSize.rows - 1),
            )
            if (cell !in cellMap && cell !in allBlockedCells) {
                cellMap[cell] = app
            } else {
                val fallback = findNearestFreeCell(
                    occupied = cellMap.keys + allBlockedCells,
                    preferredPage = cell.first,
                    preferredCol = cell.second,
                    preferredRow = cell.third,
                    gridSize = gridSize,
                )
                cellMap[fallback] = app.copy(
                    page = fallback.first,
                    column = fallback.second,
                    row = fallback.third,
                )
            }
        }

        // Cascade each displaced app +1 column rightward (wrapping safely and skipping widget cells)
        for (displacedApp in overlappingApps) {
            var carry = displacedApp
            var curPage = displacedApp.page
            var curCol = displacedApp.column
            var curRow = displacedApp.row

            while (true) {
                var nextCell = nextReadingOrderCell(
                    page = curPage,
                    column = curCol,
                    row = curRow,
                    gridSize = gridSize,
                )
                while (nextCell in allBlockedCells) {
                    nextCell = nextReadingOrderCell(
                        page = nextCell.first,
                        column = nextCell.second,
                        row = nextCell.third,
                        gridSize = gridSize,
                    )
                }
                val movedCarry = carry.copy(
                    page = nextCell.first,
                    column = nextCell.second,
                    row = nextCell.third,
                )
                val bumped = cellMap.remove(nextCell)
                cellMap[nextCell] = movedCarry
                if (bumped == null) break
                carry = bumped
                curPage = nextCell.first
                curCol = nextCell.second
                curRow = nextCell.third
            }
        }

        return cellMap.values.toList()
    }

    /**
     * Reverts [targetWidget] back into a 1x1 app icon at its anchor cell `(page, col, row)`.
     * When [autoArrange] is true, re-runs widget-aware compaction around remaining widgets.
     */
    fun revertWidgetToApp(
        currentPlacements: List<HomeItemPlacement>,
        currentWidgets: List<WidgetPlacement>,
        targetWidget: WidgetPlacement,
        restoredApp: AppInfo?,
        gridSize: HomeGridSize,
        autoArrange: Boolean = false,
    ): Pair<List<HomeItemPlacement>, List<WidgetPlacement>> {
        val remainingWidgets = currentWidgets.filterNot {
            it.id == targetWidget.id || it.appWidgetId == targetWidget.appWidgetId
        }
        val blocked = widgetOccupiedCells(remainingWidgets, gridSize)
        if (restoredApp == null) {
            val finalized = if (autoArrange) {
                compactHomeOnlyPlacements(
                    orderedPlacements = currentPlacements.sortedWith(
                        compareBy({ it.page }, { it.row }, { it.column })
                    ),
                    gridSize = gridSize,
                    blockedCells = blocked,
                )
            } else {
                currentPlacements
            }
            return finalized to remainingWidgets
        }
        val existingIds = currentPlacements.map { it.id }.toMutableSet()
        val restoredPlacement = HomeItemPlacement(
            packageName = restoredApp.packageName,
            componentKey = restoredApp.componentKey,
            page = targetWidget.page.coerceAtLeast(0),
            column = targetWidget.column.coerceIn(0, gridSize.columns - 1),
            row = targetWidget.row.coerceIn(0, gridSize.rows - 1),
            id = nextUniqueId(existingIds),
        )
        val cascadedPlacements = placeWithHorizontalRightCascade(
            currentPlacements = currentPlacements,
            draggedPlacement = restoredPlacement,
            targetPage = restoredPlacement.page,
            targetColumn = restoredPlacement.column,
            targetRow = restoredPlacement.row,
            gridSize = gridSize,
            blockedCells = blocked,
        )
        val updatedPlacements = if (autoArrange) {
            compactHomeOnlyPlacements(
                orderedPlacements = cascadedPlacements.sortedWith(
                    compareBy({ it.page }, { it.row }, { it.column })
                ),
                gridSize = gridSize,
                blockedCells = blocked,
            )
        } else {
            cascadedPlacements
        }
        return updatedPlacements to remainingWidgets
    }

    fun remapWidgetsForPageReorder(
        widgets: List<WidgetPlacement>,
        fromPage: Int,
        toPage: Int,
        totalPageCount: Int,
    ): List<WidgetPlacement> {
        if (widgets.isEmpty()) return emptyList()
        val safeTotal = totalPageCount.coerceAtLeast(1)
        val safeFrom = fromPage.coerceIn(0, safeTotal - 1)
        val safeTo = toPage.coerceIn(0, safeTotal - 1)
        if (safeFrom == safeTo) return widgets
        val order = (0 until safeTotal).toMutableList()
        val moved = order.removeAt(safeFrom)
        order.add(safeTo, moved)
        val oldToNew = order.withIndex().associate { (newIdx, oldIdx) -> oldIdx to newIdx }
        return widgets.map { widget ->
            val mapped = oldToNew[widget.page.coerceAtLeast(0)] ?: widget.page
            if (mapped == widget.page) widget else widget.copy(page = mapped)
        }
    }

    fun deleteWidgetsOnPage(
        widgets: List<WidgetPlacement>,
        targetPage: Int,
    ): Pair<List<WidgetPlacement>, List<Int>> {
        if (widgets.isEmpty()) return emptyList<WidgetPlacement>() to emptyList()
        val removedIds = widgets.filter { it.page == targetPage }.map { it.appWidgetId }
        val remaining = widgets
            .filterNot { it.page == targetPage }
            .map { widget ->
                if (widget.page > targetPage) widget.copy(page = widget.page - 1) else widget
            }
        return remaining to removedIds
    }

    private fun findBestWidgetAnchorForPage(
        existingWidgetCells: Set<Triple<Int, Int, Int>>,
        occupiedAppCells: Set<Triple<Int, Int, Int>>,
        preferredPage: Int,
        spanX: Int,
        spanY: Int,
        gridSize: HomeGridSize,
    ): Triple<Int, Int, Int> {
        val maxCol = (gridSize.columns - spanX).coerceAtLeast(0)
        val maxRow = (gridSize.rows - spanY).coerceAtLeast(0)
        var bestAnchor: Triple<Int, Int, Int>? = null
        var bestOverlapCount = Int.MAX_VALUE
        for (r in 0..maxRow) {
            for (c in 0..maxCol) {
                var blockedByWidget = false
                var appOverlapCount = 0
                for (ry in r until (r + spanY)) {
                    for (cx in c until (c + spanX)) {
                        val cell = Triple(preferredPage, cx, ry)
                        if (cell in existingWidgetCells) {
                            blockedByWidget = true
                            break
                        }
                        if (cell in occupiedAppCells) {
                            appOverlapCount++
                        }
                    }
                    if (blockedByWidget) break
                }
                if (!blockedByWidget) {
                    if (appOverlapCount == 0) {
                        return Triple(preferredPage, c, r)
                    }
                    if (appOverlapCount < bestOverlapCount) {
                        bestOverlapCount = appOverlapCount
                        bestAnchor = Triple(preferredPage, c, r)
                    }
                }
            }
        }
        if (bestAnchor != null) return bestAnchor
        return findNearestNonOverlappingWidgetAnchor(
            existingWidgetCells = existingWidgetCells,
            preferredPage = preferredPage,
            preferredCol = 0,
            preferredRow = 0,
            spanX = spanX,
            spanY = spanY,
            gridSize = gridSize,
        )
    }

    private fun findNearestNonOverlappingWidgetAnchor(
        existingWidgetCells: Set<Triple<Int, Int, Int>>,
        preferredPage: Int,
        preferredCol: Int,
        preferredRow: Int,
        spanX: Int,
        spanY: Int,
        gridSize: HomeGridSize,
    ): Triple<Int, Int, Int> {
        val maxCol = (gridSize.columns - spanX).coerceAtLeast(0)
        val maxRow = (gridSize.rows - spanY).coerceAtLeast(0)
        fun fitsAt(page: Int, col: Int, row: Int): Boolean {
            for (r in row until (row + spanY)) {
                for (c in col until (col + spanX)) {
                    if (Triple(page, c, r) in existingWidgetCells) return false
                }
            }
            return true
        }

        if (fitsAt(preferredPage, preferredCol, preferredRow)) {
            return Triple(preferredPage, preferredCol, preferredRow)
        }

        val samePageCandidates = buildList {
            for (r in 0..maxRow) {
                for (c in 0..maxCol) {
                    if (fitsAt(preferredPage, c, r)) {
                        val dc = c - preferredCol
                        val dr = r - preferredRow
                        add((dc * dc + dr * dr) to Triple(preferredPage, c, r))
                    }
                }
            }
        }
        if (samePageCandidates.isNotEmpty()) {
            return samePageCandidates
                .sortedWith(compareBy({ it.first }, { it.second.third }, { it.second.second }))
                .first()
                .second
        }

        var page = preferredPage + 1
        while (true) {
            for (r in 0..maxRow) {
                for (c in 0..maxCol) {
                    if (fitsAt(page, c, r)) return Triple(page, c, r)
                }
            }
            page++
        }
    }
}
