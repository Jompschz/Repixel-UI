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
        return removeEmptyPages(resolved.map { it.placement }).mapIndexed { index, cleaned ->
            resolved[index].copy(placement = cleaned)
        }
    }

    /**
     * Removes completely empty intermediate or trailing pages by re-indexing
     * occupied pages sequentially starting from 0 while preserving each item's
     * free (column, row) coordinates inside its page.
     */
    fun removeEmptyPages(
        placements: List<HomeItemPlacement>,
    ): List<HomeItemPlacement> {
        if (placements.isEmpty()) return emptyList()
        val occupiedPages = placements
            .map { it.page.coerceAtLeast(0) }
            .distinct()
            .sorted()
        val pageRemap = occupiedPages.withIndex().associate { (newIndex, oldPage) ->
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
     * In APP_DRAWER mode, every item preserves its exact (column, row) on the moved page.
     * In HOME_ONLY mode, items follow the new page order and re-compact seamlessly without gaps.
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

        val remapped = placements.map { item ->
            val mappedPage = oldToNew[item.page.coerceAtLeast(0)] ?: item.page
            item.copy(page = mappedPage)
        }

        val finalPlacements = if (isHomeOnly) {
            val sorted = remapped.sortedWith(compareBy({ it.page }, { it.row }, { it.column }))
            compactHomeOnlyPlacements(sorted, gridSize)
        } else {
            remapped
        }

        val updatedDefault = oldToNew[defaultHomePage.coerceIn(0, safeTotal - 1)] ?: 0
        val updatedEmptyPages = explicitEmptyPages
            .mapNotNull { oldToNew[it] }
            .filter { emptyIdx -> finalPlacements.none { it.page == emptyIdx } }
            .toSet()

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
        val newTotal = maxOf(1, currentTotal - 1)
        val shiftedDefault = when {
            defaultHomePage == targetPage -> (targetPage - 1).coerceAtLeast(0)
            defaultHomePage > targetPage -> defaultHomePage - 1
            else -> defaultHomePage
        }.coerceIn(0, newTotal - 1)

        return PageManagementResult(
            updatedPlacements = shiftedPlacements,
            updatedDefaultHomePage = shiftedDefault,
            updatedExplicitEmptyPages = shiftedEmpty,
            updatedPageCount = resolveTotalPageCount(shiftedPlacements, shiftedEmpty),
        )
    }

    /**
     * Deletes [targetPage] (when more than one page exists), removes any Home shortcuts on that
     * page, shifts subsequent pages down by 1, and updates [defaultHomePage] safely.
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

    fun resolveHomeOnlyItems(
        savedPlacements: List<HomeItemPlacement>?,
        allApps: List<AppInfo>,
        gridSize: HomeGridSize,
        dockComponentKeys: Set<String> = emptySet(),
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

        // Preserve saved relative reading order (page -> row -> column), deduplicate, and exclude uninstalled/dock apps
        val ordered = mutableListOf<Pair<AppInfo, HomeItemPlacement>>()
        val presentKeys = mutableSetOf<String>()
        val sortedSaved = savedPlacements.sortedWith(
            compareBy({ it.page }, { it.row }, { it.column })
        )
        for (raw in sortedSaved) {
            val resolvedApp = findAppByKeyOrPackage(nonDockApps, raw.componentKey, raw.packageName) ?: continue
            if (presentKeys.add(resolvedApp.componentKey)) {
                val app = nonDockByKey[resolvedApp.componentKey] ?: resolvedApp
                ordered.add(
                    app to raw.copy(
                        packageName = app.packageName,
                        componentKey = app.componentKey,
                    )
                )
            }
        }

        // Append newly installed apps or apps unpinned from the dock at the end
        for (app in nonDockApps) {
            if (presentKeys.add(app.componentKey)) {
                ordered.add(
                    app to HomeItemPlacement(
                        packageName = app.packageName,
                        componentKey = app.componentKey,
                        page = 0,
                        column = 0,
                        row = 0,
                        id = UUID.randomUUID().toString(),
                    )
                )
            }
        }

        val compacted = compactHomeOnlyPlacements(
            orderedPlacements = ordered.map { it.second },
            gridSize = gridSize,
        )
        return compacted.mapIndexed { index, placement ->
            ResolvedHomeItem(app = ordered[index].first, placement = placement)
        }
    }

    /**
     * Reorders items in Home-only mode like iOS: moving an app shifts neighbors smoothly
     * and always compacts continuously with zero empty gaps across pages.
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
    ): List<HomeItemPlacement> {
        val safePage = targetPage.coerceAtLeast(0)
        val safeCol = targetColumn.coerceIn(0, gridSize.columns - 1)
        val safeRow = targetRow.coerceIn(0, gridSize.rows - 1)
        val targetLinearIndex = safePage * gridSize.itemsPerPage +
            safeRow * gridSize.columns +
            safeCol

        val ordered = currentPlacements
            .sortedWith(compareBy({ it.page }, { it.row }, { it.column }))
            .toMutableList()

        if (source == DragSource.HOME && sourceHomeItem != null) {
            val sourceIndex = ordered.indexOfFirst { it.id == sourceHomeItem.id }.takeIf { it >= 0 }
                ?: ordered.indexOfFirst {
                    it.componentKey == sourceHomeItem.componentKey || it.packageName == sourceHomeItem.packageName
                }
            if (sourceIndex == -1) {
                return compactHomeOnlyPlacements(ordered, gridSize)
            }
            val moved = ordered.removeAt(sourceIndex)
            val insertIndex = targetLinearIndex.coerceIn(0, ordered.size)
            ordered.add(insertIndex, moved)
            return compactHomeOnlyPlacements(ordered, gridSize)
        }

        // Source is DOCK (or external insert): avoid duplicate entry in Home-only auto-grid and insert at target index
        ordered.removeAll {
            it.componentKey == app.componentKey ||
                (it.componentKey.isBlank() && it.packageName == app.packageName)
        }
        val existingIds = ordered.map { it.id }.toMutableSet()
        val inserted = HomeItemPlacement(
            packageName = app.packageName,
            componentKey = app.componentKey,
            page = safePage,
            column = safeCol,
            row = safeRow,
            id = nextUniqueId(existingIds),
        )
        val insertIndex = targetLinearIndex.coerceIn(0, ordered.size)
        ordered.add(insertIndex, inserted)
        return compactHomeOnlyPlacements(ordered, gridSize)
    }

    /**
     * Replaces a Home-only item in-place (used when swapping a Home app with a docked app)
     * and preserves strict gap-free compaction.
     */
    fun replaceInHomeOnly(
        currentPlacements: List<HomeItemPlacement>,
        sourceHomeItem: HomeItemPlacement,
        replacementApp: AppInfo,
        gridSize: HomeGridSize,
    ): List<HomeItemPlacement> {
        val ordered = currentPlacements
            .sortedWith(compareBy({ it.page }, { it.row }, { it.column }))
            .toMutableList()
        val idx = ordered.indexOfFirst { it.id == sourceHomeItem.id }.takeIf { it >= 0 }
            ?: ordered.indexOfFirst {
                it.componentKey == sourceHomeItem.componentKey || it.packageName == sourceHomeItem.packageName
            }
        val existingIds = ordered.map { it.id }.toMutableSet()
        val replacement = HomeItemPlacement(
            packageName = replacementApp.packageName,
            componentKey = replacementApp.componentKey,
            page = sourceHomeItem.page,
            column = sourceHomeItem.column,
            row = sourceHomeItem.row,
            id = nextUniqueId(existingIds),
        )
        if (idx >= 0) {
            ordered[idx] = replacement
        } else {
            ordered.add(replacement)
        }
        return compactHomeOnlyPlacements(ordered, gridSize)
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

            val existingItem = currentPlacements.firstOrNull {
                it.page == safePage &&
                    it.column == safeCol &&
                    it.row == safeRow &&
                    it.id != draggedItem.id
            }

            val updated = currentPlacements.map { item ->
                when (item.id) {
                    draggedItem.id -> item.copy(
                        page = safePage,
                        column = safeCol,
                        row = safeRow,
                    )
                    existingItem?.id -> item.copy(
                        page = draggedItem.page,
                        column = draggedItem.column,
                        row = draggedItem.row,
                    )
                    else -> item
                }
            }
            return removeEmptyPages(updated)
        }

        // Source is DRAWER or DOCK: always place a new independent instance with a unique instanceId
        val occupied = currentPlacements.map { Triple(it.page, it.column, it.row) }.toSet()
        val existingIds = currentPlacements.map { it.id }.toMutableSet()
        val targetCell = Triple(safePage, safeCol, safeRow)
        val finalCell = if (targetCell !in occupied) {
            targetCell
        } else {
            findNearestFreeCell(occupied, safePage, safeCol, safeRow, gridSize)
        }
        val newItem = HomeItemPlacement(
            packageName = app.packageName,
            componentKey = app.componentKey,
            page = finalCell.first,
            column = finalCell.second,
            row = finalCell.third,
            id = nextUniqueId(existingIds),
        )
        return removeEmptyPages(currentPlacements + newItem)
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
        return removeEmptyPages(currentPlacements + newItem)
    }

    fun removeFromHome(
        currentPlacements: List<HomeItemPlacement>,
        target: HomeItemPlacement,
    ): List<HomeItemPlacement> {
        val hasExactIdMatch = target.id.isNotBlank() && currentPlacements.any { it.id == target.id }
        val filtered = if (hasExactIdMatch) {
            currentPlacements.filterNot { it.id == target.id }
        } else {
            currentPlacements.filterNot {
                it.page == target.page &&
                    it.column == target.column &&
                    it.row == target.row &&
                    (it.componentKey == target.componentKey || it.packageName == target.packageName)
            }
        }
        return removeEmptyPages(filtered)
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
