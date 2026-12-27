package com.example.data

import com.example.model.AppInfo
import com.example.model.DragSource
import com.example.model.HomeGridSize
import com.example.model.HomeItemPlacement
import com.example.model.ResolvedHomeItem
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
    ): List<ResolvedHomeItem> {
        if (allApps.isEmpty() || placements.isEmpty()) return emptyList()
        val occupied = mutableSetOf<Triple<Int, Int, Int>>()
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

    fun compactHomeOnlyPlacements(
        orderedPlacements: List<HomeItemPlacement>,
        gridSize: HomeGridSize,
    ): List<HomeItemPlacement> {
        val perPage = gridSize.itemsPerPage
        val seenIds = mutableSetOf<String>()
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

    /**
     * Alphabetically sorts all Home-Only apps (case-insensitive, locale-aware) and compacts
     * them seamlessly from (page = 0, col = 0, row = 0), removing all empty gaps across pages.
     */
    fun sortHomeOnlyAlphabetically(
        currentPlacements: List<HomeItemPlacement>,
        allApps: List<AppInfo>,
        gridSize: HomeGridSize,
        dockComponentKeys: Set<String> = emptySet(),
    ): List<HomeItemPlacement> {
        if (allApps.isEmpty()) return emptyList()
        val resolved = resolveHomeOnlyItems(
            savedPlacements = currentPlacements,
            allApps = allApps,
            gridSize = gridSize,
            dockComponentKeys = dockComponentKeys,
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
        )
    }

    /**
     * Compacts all Home-Only apps sequentially from (page = 0, col = 0, row = 0) while preserving
     * their current reading order (page, row, column) — never sorting alphabetically — so every
     * empty space between icons is eliminated.
     */
    fun compactPreservingOrder(
        currentPlacements: List<HomeItemPlacement>,
        allApps: List<AppInfo>,
        gridSize: HomeGridSize,
        dockComponentKeys: Set<String> = emptySet(),
    ): List<HomeItemPlacement> {
        if (allApps.isEmpty()) return emptyList()
        return resolveHomeOnlyItems(
            savedPlacements = currentPlacements,
            allApps = allApps,
            gridSize = gridSize,
            dockComponentKeys = dockComponentKeys,
            autoArrange = true,
        ).map { it.placement }
    }

    /**
     * Resolves Home-Only apps:
     * - When [autoArrange] is false (default): preserves each saved app's exact free (page, col, row)
     *   coordinates with zero-loss migration. Out-of-bounds items after a grid reduction relocate to
     *   the nearest free cell, and newly installed/unpinned apps fill the first free slot from the
     *   last occupied page.
     * - When [autoArrange] is true: preserves the apps' current reading order (page, row, column)
     *   without alphabetical sorting, appending any newly installed/unpinned apps at the end, and
     *   compacts them seamlessly across pages leaving zero empty gaps.
     */
    fun resolveHomeOnlyItems(
        savedPlacements: List<HomeItemPlacement>?,
        allApps: List<AppInfo>,
        gridSize: HomeGridSize,
        dockComponentKeys: Set<String> = emptySet(),
        autoArrange: Boolean = false,
    ): List<ResolvedHomeItem> {
        if (allApps.isEmpty()) return emptyList()
        val nonDockApps = if (dockComponentKeys.isEmpty()) {
            allApps
        } else {
            allApps.filterNot { it.componentKey in dockComponentKeys }
        }
        val nonDockByKey = nonDockApps.associateBy { it.componentKey }

        if (savedPlacements == null) {
            return buildDefaultHomeOnlyPlacements(nonDockApps, gridSize).mapIndexed { index, placement ->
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
            )
            return orderedPairs.mapIndexed { index, (app, _) ->
                ResolvedHomeItem(app = app, placement = compacted[index])
            }
        }

        val resolved = mutableListOf<ResolvedHomeItem>()
        val occupied = mutableSetOf<Triple<Int, Int, Int>>()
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
    ): List<HomeItemPlacement> {
        val safePage = targetPage.coerceAtLeast(0)
        val safeCol = targetColumn.coerceIn(0, gridSize.columns - 1)
        val safeRow = targetRow.coerceIn(0, gridSize.rows - 1)
        val targetCell = Triple(safePage, safeCol, safeRow)

        val remaining = currentPlacements.filterNot { it.id == draggedPlacement.id }
        val cellMap = LinkedHashMap<Triple<Int, Int, Int>, HomeItemPlacement>(remaining.size + 1)
        for (item in remaining) {
            val cell = Triple(
                item.page.coerceAtLeast(0),
                item.column.coerceIn(0, gridSize.columns - 1),
                item.row.coerceIn(0, gridSize.rows - 1),
            )
            if (cell !in cellMap) {
                cellMap[cell] = item
            } else {
                val fallback = findNearestFreeCell(
                    occupied = cellMap.keys,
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
                val nextCell = nextReadingOrderCell(
                    page = curPage,
                    column = curCol,
                    row = curRow,
                    gridSize = gridSize,
                )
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
    ): List<HomeItemPlacement> {
        val safePage = targetPage.coerceAtLeast(0)
        val safeCol = targetColumn.coerceIn(0, gridSize.columns - 1)
        val safeRow = targetRow.coerceIn(0, gridSize.rows - 1)

        if (autoArrange) {
            val ordered = currentPlacements
                .sortedWith(compareBy({ it.page }, { it.row }, { it.column }))
                .toMutableList()
            val targetLinearIndex = safePage * gridSize.itemsPerPage + safeRow * gridSize.columns + safeCol

            if (source == DragSource.HOME && sourceHomeItem != null) {
                val existingIdx = ordered.indexOfFirst { it.id == sourceHomeItem.id }.takeIf { it >= 0 }
                    ?: ordered.indexOfFirst {
                        it.componentKey == sourceHomeItem.componentKey || it.packageName == sourceHomeItem.packageName
                    }
                if (existingIdx < 0) return compactHomeOnlyPlacements(ordered, gridSize)
                val moving = ordered.removeAt(existingIdx)
                val insertAt = targetLinearIndex.coerceIn(0, ordered.size)
                ordered.add(insertAt, moving)
                return compactHomeOnlyPlacements(ordered, gridSize)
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
            return compactHomeOnlyPlacements(deduped, gridSize)
        }

        if (source == DragSource.HOME && sourceHomeItem != null) {
            val draggedItem = currentPlacements.firstOrNull { it.id == sourceHomeItem.id }
                ?: currentPlacements.firstOrNull {
                    it.componentKey == sourceHomeItem.componentKey || it.packageName == sourceHomeItem.packageName
                }
                ?: return currentPlacements

            if (draggedItem.page == safePage &&
                draggedItem.column == safeCol &&
                draggedItem.row == safeRow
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
        )
    }

    /**
     * Replaces a Home-only item in-place (used when swapping a Home app with a docked app).
     * When [autoArrange] is true, compacts all remaining items gap-free while preserving order.
     */
    fun replaceInHomeOnly(
        currentPlacements: List<HomeItemPlacement>,
        sourceHomeItem: HomeItemPlacement,
        replacementApp: AppInfo,
        gridSize: HomeGridSize,
        autoArrange: Boolean = false,
    ): List<HomeItemPlacement> {
        val mutable = currentPlacements.toMutableList()
        val idx = mutable.indexOfFirst { it.id == sourceHomeItem.id }.takeIf { it >= 0 }
            ?: mutable.indexOfFirst {
                it.componentKey == sourceHomeItem.componentKey || it.packageName == sourceHomeItem.packageName
            }
        val existingIds = mutable.map { it.id }.toMutableSet()
        val safePage = sourceHomeItem.page.coerceAtLeast(0)
        val safeCol = sourceHomeItem.column.coerceIn(0, gridSize.columns - 1)
        val safeRow = sourceHomeItem.row.coerceIn(0, gridSize.rows - 1)
        val replacement = HomeItemPlacement(
            packageName = replacementApp.packageName,
            componentKey = replacementApp.componentKey,
            page = safePage,
            column = safeCol,
            row = safeRow,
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
                draggedItem.row == safeRow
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
        )
    }

    fun addAppToHome(
        currentPlacements: List<HomeItemPlacement>,
        app: AppInfo,
        preferredPage: Int,
        gridSize: HomeGridSize,
    ): List<HomeItemPlacement> {
        val safePage = preferredPage.coerceAtLeast(0)
        val occupied = currentPlacements.map { Triple(it.page, it.column, it.row) }.toSet()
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
}
