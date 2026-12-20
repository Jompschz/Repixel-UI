package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import com.example.model.AppInfo
import com.example.model.HomeGridSize
import com.example.model.ProcessedAppIcon
import com.example.model.ResolvedHomeItem

/**
 * Frozen bitmap cache for Home screen page previews rendered in [PageOverviewCarousel].
 * Pre-renders each page grid into an [ImageBitmap] using already-cached app icons so
 * HorizontalPager scrolling and zoom transitions never trigger heavy per-cell Compose
 * re-measurements, maintaining smooth FPS even on high display-zoom screens.
 */
class HomePageSnapshotCache(
    private val maxEntries: Int = 24,
) {
    private val cache = LinkedHashMap<String, ImageBitmap>(16, 0.75f, true)

    fun buildCacheKey(
        pageIndex: Int,
        items: List<ResolvedHomeItem>,
        gridSize: HomeGridSize,
        showLabels: Boolean,
        isDefaultHomePage: Boolean,
        surfaceTint: Color,
        accentColor: Color,
        labelColor: Color,
        iconReadyCount: Int,
    ): String {
        val signature = buildString {
            append(pageIndex).append('|')
            append(gridSize.name).append('|')
            append(showLabels).append('|')
            append(isDefaultHomePage).append('|')
            append(surfaceTint.toArgb()).append('|')
            append(accentColor.toArgb()).append('|')
            append(labelColor.toArgb()).append('|')
            append(iconReadyCount).append('|')
            items.forEach { item ->
                append(item.id)
                    .append(':')
                    .append(item.placement.column)
                    .append(',')
                    .append(item.placement.row)
                    .append(';')
            }
        }
        return signature
    }

    fun getOrRender(
        cacheKey: String,
        items: List<ResolvedHomeItem>,
        gridSize: HomeGridSize,
        showLabels: Boolean,
        isDefaultHomePage: Boolean,
        surfaceTint: Color,
        accentColor: Color,
        labelColor: Color,
        placeholderFill: Color,
        getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    ): ImageBitmap {
        cache[cacheKey]?.let { return it }
        val rendered = renderPageSnapshotBitmap(
            items = items,
            gridSize = gridSize,
            showLabels = showLabels,
            isDefaultHomePage = isDefaultHomePage,
            surfaceTint = surfaceTint,
            accentColor = accentColor,
            labelColor = labelColor,
            placeholderFill = placeholderFill,
            getCachedIcon = getCachedIcon,
        )
        cache[cacheKey] = rendered
        if (cache.size > maxEntries) {
            val eldestKey = cache.entries.firstOrNull()?.key
            if (eldestKey != null && eldestKey != cacheKey) {
                cache.remove(eldestKey)
            }
        }
        return rendered
    }

    fun clear() {
        cache.clear()
    }
}

private fun renderPageSnapshotBitmap(
    items: List<ResolvedHomeItem>,
    gridSize: HomeGridSize,
    showLabels: Boolean,
    isDefaultHomePage: Boolean,
    surfaceTint: Color,
    accentColor: Color,
    labelColor: Color,
    placeholderFill: Color,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
): ImageBitmap {
    // Compact fixed-aspect offscreen canvas (~360x600px) avoids expensive high-DPI overdraw while staying crisp
    val widthPx = 360
    val heightPx = 600
    val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = surfaceTint.toArgb()
        style = Paint.Style.FILL
    }
    canvas.drawRoundRect(
        RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat()),
        42f,
        42f,
        bgPaint,
    )

    // Subtle miniature clock/date header silhouette matching the desktop layout
    val headerTop = 28f
    val headerPillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isDefaultHomePage) accentColor.copy(alpha = 0.24f).toArgb() else placeholderFill.toArgb()
        style = Paint.Style.FILL
    }
    canvas.drawRoundRect(
        RectF(28f, headerTop, 134f, headerTop + 20f),
        10f,
        10f,
        headerPillPaint,
    )
    canvas.drawRoundRect(
        RectF(28f, headerTop + 28f, 186f, headerTop + 40f),
        6f,
        6f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = placeholderFill.copy(alpha = 0.65f).toArgb()
        },
    )

    val gridLeft = 22f
    val gridRight = widthPx - 22f
    val gridTop = 94f
    val gridBottom = heightPx - 28f
    val cellWidth = (gridRight - gridLeft) / gridSize.columns
    val cellHeight = (gridBottom - gridTop) / gridSize.rows

    val iconDiameter = (minOf(cellWidth, cellHeight) * if (showLabels) 0.56f else 0.64f)
        .coerceIn(28f, 54f)
    val iconRadius = iconDiameter / 2f

    val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val fallbackCirclePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = placeholderFill.toArgb()
        style = Paint.Style.FILL
    }
    val fallbackInitialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = labelColor.toArgb()
        textAlign = Paint.Align.CENTER
        textSize = iconDiameter * 0.44f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val labelTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = labelColor.toArgb()
        textSize = 11.5f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }

    for (item in items) {
        val col = item.placement.column.coerceIn(0, gridSize.columns - 1)
        val row = item.placement.row.coerceIn(0, gridSize.rows - 1)
        val cellCenterX = gridLeft + col * cellWidth + cellWidth / 2f
        val cellTopY = gridTop + row * cellHeight
        val iconCenterY = if (showLabels) {
            cellTopY + cellHeight * 0.40f
        } else {
            cellTopY + cellHeight * 0.50f
        }
        val dst = RectF(
            cellCenterX - iconRadius,
            iconCenterY - iconRadius,
            cellCenterX + iconRadius,
            iconCenterY + iconRadius,
        )

        val cached = getCachedIcon(item.app)
        if (cached != null) {
            runCatching {
                canvas.drawBitmap(cached.bitmap.asAndroidBitmap(), null, dst, bitmapPaint)
            }.onFailure {
                canvas.drawCircle(cellCenterX, iconCenterY, iconRadius, fallbackCirclePaint)
            }
        } else {
            canvas.drawCircle(cellCenterX, iconCenterY, iconRadius, fallbackCirclePaint)
            val initial = item.app.label.firstOrNull()?.uppercaseChar()?.toString().orEmpty()
            if (initial.isNotEmpty()) {
                val baseline = iconCenterY - (fallbackInitialPaint.descent() + fallbackInitialPaint.ascent()) / 2f
                canvas.drawText(initial, cellCenterX, baseline, fallbackInitialPaint)
            }
        }

        if (showLabels) {
            val ellipsized = TextUtils.ellipsize(
                item.app.label,
                labelTextPaint,
                (cellWidth - 6f).coerceAtLeast(16f),
                TextUtils.TruncateAt.END,
            ).toString()
            val textWidth = labelTextPaint.measureText(ellipsized)
            val labelBaseline = (dst.bottom + 14f).coerceAtMost(cellTopY + cellHeight - 4f)
            canvas.drawText(
                ellipsized,
                cellCenterX - textWidth / 2f,
                labelBaseline,
                labelTextPaint,
            )
        }
    }

    return bitmap.asImageBitmap()
}
