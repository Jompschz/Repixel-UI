package com.example.data

import com.example.model.AppInfo
import com.example.model.DragSource
import com.example.model.HomeGridSize
import com.example.model.HomeItemPlacement
import com.example.model.ResolvedHomeItem

data class DockDropOutcome(
    val updatedDockSlots: List<String?>,
    val swappedOutAppKey: String? = null,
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
                    ),
                )
            )
        }
        return resolved
    }

    fun resolveHomeOnlyItems(
        savedPlacements: List<HomeItemPlacement>?,
        allApps: List<AppInfo>,
        gridSize: HomeGridSize,
    ): List<ResolvedHomeItem> {
        if (allApps.isEmpty()) return emptyList()
        if (savedPlacements == null) {
            return buildDefaultHomeOnlyPlacements(allApps, gridSize).mapIndexed { index, placement ->
                ResolvedHomeItem(app = allApps[index], placement = placement)
            }
        }

        val baseResolved = resolveHomeItems(savedPlacements, allApps, gridSize).toMutableList()
        val presentKeys = baseResolved.map { it.app.componentKey }.toMutableSet()
        val occupied = baseResolved
            .map { Triple(it.placement.page, it.placement.column, it.placement.row) }
            .toMutableSet()

        // Append any newly installed apps that are not yet in the saved Home-only layout
        for (app in allApps) {
            if (app.componentKey !in presentKeys) {
                val cell = findFirstFreeCell(occupied, gridSize)
                occupied.add(cell)
                presentKeys.add(app.componentKey)
                baseResolved.add(
                    ResolvedHomeItem(
                        app = app,
                        placement = HomeItemPlacement(
                            packageName = app.packageName,
                            componentKey = app.componentKey,
                            page = cell.first,
                            column = cell.second,
                            row = cell.third,
                        ),
                    )
                )
            }
        }
        return baseResolved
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
        val mutable = currentPlacements.toMutableList()

        if (source == DragSource.HOME && sourceHomeItem != null) {
            val sourceIndex = mutable.indexOfFirst {
                it.page == sourceHomeItem.page &&
                    it.column == sourceHomeItem.column &&
                    it.row == sourceHomeItem.row &&
                    (it.componentKey == sourceHomeItem.componentKey || it.packageName == sourceHomeItem.packageName)
            }
            if (sourceIndex == -1) return currentPlacements

            if (sourceHomeItem.page == safePage &&
                sourceHomeItem.column == safeCol &&
                sourceHomeItem.row == safeRow
            ) {
                return currentPlacements
            }

            val occupantIndex = mutable.indexOfFirst {
                it.page == safePage && it.column == safeCol && it.row == safeRow
            }
            if (occupantIndex != -1) {
                val occupant = mutable[occupantIndex]
                mutable[occupantIndex] = occupant.copy(
                    page = sourceHomeItem.page,
                    column = sourceHomeItem.column,
                    row = sourceHomeItem.row,
                )
            }
            mutable[sourceIndex] = mutable[sourceIndex].copy(
                page = safePage,
                column = safeCol,
                row = safeRow,
            )
            return mutable
        }

        // Source is DRAWER or DOCK
        val existingSelfIndex = mutable.indexOfFirst {
            it.componentKey == app.componentKey ||
                (it.componentKey.isBlank() && it.packageName == app.packageName)
        }
        val occupantIndex = mutable.indexOfFirst {
            it.page == safePage && it.column == safeCol && it.row == safeRow
        }

        if (existingSelfIndex != -1) {
            val existingSelf = mutable[existingSelfIndex]
            if (existingSelf.page == safePage &&
                existingSelf.column == safeCol &&
                existingSelf.row == safeRow
            ) {
                return currentPlacements
            }
            if (occupantIndex != -1) {
                // Move self to nearest free cell if target is occupied by another app
                val occupied = mutable
                    .filterIndexed { idx, _ -> idx != existingSelfIndex }
                    .map { Triple(it.page, it.column, it.row) }
                    .toSet()
                val freeCell = findNearestFreeCell(occupied, safePage, safeCol, safeRow, gridSize)
                mutable[existingSelfIndex] = existingSelf.copy(
                    page = freeCell.first,
                    column = freeCell.second,
                    row = freeCell.third,
                )
            } else {
                mutable[existingSelfIndex] = existingSelf.copy(
                    page = safePage,
                    column = safeCol,
                    row = safeRow,
                )
            }
            return mutable
        }

        val occupied = mutable.map { Triple(it.page, it.column, it.row) }.toSet()
        val targetCell = Triple(safePage, safeCol, safeRow)
        val finalCell = if (targetCell !in occupied) {
            targetCell
        } else {
            findNearestFreeCell(occupied, safePage, safeCol, safeRow, gridSize)
        }
        mutable.add(
            HomeItemPlacement(
                packageName = app.packageName,
                componentKey = app.componentKey,
                page = finalCell.first,
                column = finalCell.second,
                row = finalCell.third,
            )
        )
        return mutable
    }

    fun removeFromHome(
        currentPlacements: List<HomeItemPlacement>,
        target: HomeItemPlacement,
    ): List<HomeItemPlacement> {
        return currentPlacements.filterNot {
            it.page == target.page &&
                it.column == target.column &&
                it.row == target.row &&
                (it.componentKey == target.componentKey || it.packageName == target.packageName)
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

    private fun findFirstFreeCell(
        occupied: Set<Triple<Int, Int, Int>>,
        gridSize: HomeGridSize,
    ): Triple<Int, Int, Int> {
        var page = 0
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
}
