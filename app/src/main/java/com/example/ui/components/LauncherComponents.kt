package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.compose.ui.util.lerp as floatLerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.graphics.shapes.Morph
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.WallpaperBlurCache
import com.example.model.AppIconSizeOption
import com.example.model.AppInfo
import com.example.model.DebugFlags
import com.example.model.DynamicIconType
import com.example.model.HomeContextMenuState
import com.example.model.HomeGridSize
import com.example.model.HomeItemPlacement
import com.example.model.HomeLandingOverlayState
import com.example.model.IconBevelStrength
import com.example.model.IconShape
import com.example.model.IconType
import com.example.model.LocalDebugFlags
import com.example.model.ProcessedAppIcon
import com.example.model.SearchSpherePosition
import com.example.ui.components.rei.DrawerShapePhysicsDefaults
import com.example.ui.theme.GoogleSansFlexFontFamily
import com.example.ui.theme.LocalPixelPalette
import com.example.ui.util.AppDebugLog
import com.example.ui.util.RepixelHaptics
import com.example.ui.util.UnclippedAppIconLoader
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val LEGACY_SOLID_BLEED_SCALE = 1.42f
private const val LEGACY_TRANSPARENT_ICON_FRACTION = 0.68f
private const val LONG_PRESS_MENU_TIMEOUT_MS = 460L
private val CONTEXT_MENU_TO_DRAG_THRESHOLD_DP = 10.dp
private val LARGE_5X6_SAFE_MAX_DP = 66.dp
private val MIN_SAFE_ICON_SIZE_DP = 36.dp
val LAUNCHER_BAR_MAX_WIDTH = 520.dp
val LAUNCHER_OUTER_HORIZONTAL_PADDING = 20.dp
val DOCK_INNER_HORIZONTAL_PADDING = 0.dp
val DOCK_PILL_UNIFORM_PADDING = 8.dp
val SEARCH_BAR_DOCK_VERTICAL_GAP = 20.dp
val SEARCH_BAR_RESERVED_HEIGHT = 60.dp + SEARCH_BAR_DOCK_VERTICAL_GAP

fun resolveLauncherOuterHorizontalPadding(gridSize: HomeGridSize): Dp = when (gridSize) {
    HomeGridSize.GRID_5X6 -> 16.dp
    HomeGridSize.GRID_4X7 -> LAUNCHER_OUTER_HORIZONTAL_PADDING
    HomeGridSize.GRID_4X6 -> LAUNCHER_OUTER_HORIZONTAL_PADDING
}

@Composable
fun resolveDrawerContainerColor(
    isDarkTheme: Boolean = LocalIconBevelDarkTheme.current,
): Color {
    return LocalPixelPalette.current.drawerBg.copy(alpha = FrostedGlassTokens.SOLID_SURFACE_ALPHA)
}

@Composable
fun resolveDockIconSpacing(
    columns: Int,
    availableWidth: Dp,
    dockIconSize: Dp,
    gridInnerHorizontalPadding: Dp,
    columnSpacing: Dp,
): Dp {
    val density = LocalDensity.current
    return with(density) {
        val availablePx = availableWidth.roundToPx()
        val gridInnerPadPx = gridInnerHorizontalPadding.roundToPx()
        val pillPadPx = DOCK_PILL_UNIFORM_PADDING.roundToPx()
        val iconPx = dockIconSize.roundToPx()
        val colSpacingPx = columnSpacing.roundToPx()
        val maxFitGapPx = ((availablePx - pillPadPx * 2 - iconPx * 4) / 3)
            .coerceAtLeast(8.dp.roundToPx())
        val desiredGapPx = if (columns == 4) {
            val gridWidthPx = (availablePx - gridInnerPadPx * 2).coerceAtLeast(180.dp.roundToPx())
            val exactStepPx = (gridWidthPx - colSpacingPx * (columns - 1)).toFloat() / columns + colSpacingPx
            kotlin.math.floor((exactStepPx - iconPx).toDouble()).toInt()
        } else {
            18.dp.roundToPx()
        }
        desiredGapPx.coerceIn(8.dp.roundToPx(), maxFitGapPx).toDp()
    }
}

fun resolveGridIconSize(
    gridSize: HomeGridSize,
    iconSizeOption: AppIconSizeOption,
    cellWidth: Dp,
    maxCellHeight: Dp? = null,
): Dp {
    val requested = iconSizeOption.sizeDp.dp
    val gridSafeMax = if (gridSize == HomeGridSize.GRID_5X6 && iconSizeOption == AppIconSizeOption.LARGE) {
        LARGE_5X6_SAFE_MAX_DP
    } else {
        requested
    }
    val widthSafeMax = (cellWidth - 8.dp).coerceAtLeast(MIN_SAFE_ICON_SIZE_DP)
    val heightSafeMax = maxCellHeight?.coerceAtLeast(MIN_SAFE_ICON_SIZE_DP) ?: requested
    return minOf(requested, gridSafeMax, widthSafeMax, heightSafeMax)
}

fun resolveDockIconSize(
    gridSize: HomeGridSize,
    iconSizeOption: AppIconSizeOption,
    referenceCellWidth: Dp,
): Dp {
    val requested = iconSizeOption.sizeDp.dp
    val gridSafeMax = if (gridSize == HomeGridSize.GRID_5X6 && iconSizeOption == AppIconSizeOption.LARGE) {
        LARGE_5X6_SAFE_MAX_DP
    } else {
        requested
    }
    val widthSafeMax = (referenceCellWidth - 8.dp).coerceAtLeast(MIN_SAFE_ICON_SIZE_DP)
    return minOf(requested, gridSafeMax, widthSafeMax)
}

/**
 * Returns a uniform 4-side padding for the concentric Dock pill (`top == bottom == left == right`)
 * that stays proportional to the pill endcaps and never forces 4-column grid cells to overlap.
 */
fun resolveConcentricDockPadding(
    barContainerWidth: Dp,
    iconSize: Dp,
): Dp {
    val maxNonOverlappingPad = ((barContainerWidth - iconSize * 4) / 8f).coerceAtLeast(4.dp)
    return minOf(DOCK_PILL_UNIFORM_PADDING, maxNonOverlappingPad)
}

/**
 * Computes the horizontal spacing between columns in the Home grid so that in 4-column layouts
 * each column cell has width `iconSize + dockPadding * 2`, placing all 4 grid icon centers at the
 * exact same X coordinates as the 4 concentric Dock icons inside [barContainerWidth].
 */
fun resolveGridColumnSpacingForDock(
    columns: Int,
    barContainerWidth: Dp,
    iconSize: Dp,
    dockPadding: Dp,
): Dp {
    if (columns != 4) return if (columns >= 5) 2.dp else 4.dp
    val cellWidth = iconSize + dockPadding * 2
    return ((barContainerWidth - cellWidth * 4) / 3f).coerceAtLeast(0.dp)
}

fun LayoutCoordinates.relativeBoundsTo(rootCoords: LayoutCoordinates?): Rect {
    return if (rootCoords != null && rootCoords.isAttached && this.isAttached) {
        rootCoords.localBoundingBoxOf(this, clipBounds = false)
    } else {
        this.boundsInRoot()
    }
}

fun LayoutCoordinates.relativeOffsetTo(rootCoords: LayoutCoordinates?, localOffset: Offset): Offset {
    return if (rootCoords != null && rootCoords.isAttached && this.isAttached) {
        rootCoords.localPositionOf(this, localOffset)
    } else {
        localToRoot(localOffset)
    }
}

private class CoordsHolder(var coords: LayoutCoordinates? = null)

val LocalEnhancedIconsEnabled = compositionLocalOf { true }
val LocalIconBevelDarkTheme = compositionLocalOf { false }
val LocalIconBevelEnabled = compositionLocalOf { false }
val LocalIconBevelStrength = compositionLocalOf { IconBevelStrength.LOW }
val LocalIconBevelSoftGlowEnabled = compositionLocalOf { false }
val LocalBlurredWallpaper = compositionLocalOf<ImageBitmap?> { null }
val LocalUseBlurredSurfaces = compositionLocalOf { false }
val LocalGlobalWallpaperBlurActive = compositionLocalOf { false }
val LocalRootLayoutSize = compositionLocalOf { IntSize.Zero }

internal object IconLabelTokens {
    val ICON_TO_LABEL_SPACING = 4.dp

    val HOME_4X6_STYLE = TextStyle(
        fontFamily = GoogleSansFlexFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.5.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.sp,
    )

    val HOME_DENSE_STYLE = TextStyle(
        fontFamily = GoogleSansFlexFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.5.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
    )

    val DRAWER_STYLE = TextStyle(
        fontFamily = GoogleSansFlexFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.sp,
        shadow = null,
    )

    fun resolveHomeLabelStyle(gridSize: HomeGridSize): TextStyle = when (gridSize) {
        HomeGridSize.GRID_4X6 -> HOME_4X6_STYLE
        HomeGridSize.GRID_4X7, HomeGridSize.GRID_5X6 -> HOME_DENSE_STYLE
    }

    fun resolveHomeReservedVerticalSpace(
        labelLineHeightDp: Dp,
        showHomeAppLabels: Boolean,
        verticalPadding: Dp,
        labelSpacing: Dp = ICON_TO_LABEL_SPACING,
    ): Dp = if (showHomeAppLabels) {
        (labelLineHeightDp + 1.dp) + verticalPadding * 2 + labelSpacing
    } else {
        verticalPadding * 2 + 2.dp
    }
}

internal object FrostedGlassTokens {
    val HOME_SURFACE_BLUR_RADIUS = 24.dp
    val GLOBAL_WALLPAPER_BLUR_RADIUS = 18.dp

    const val SOLID_SURFACE_ALPHA = 1f

    const val GLOBAL_WALLPAPER_SURFACE_TINT_ALPHA_LIGHT = 0f
    const val GLOBAL_WALLPAPER_SURFACE_TINT_ALPHA_DARK = 0f
    const val DRAWER_GLOBAL_BLUR_OVERLAY_ALPHA_LIGHT = 0.72f
    const val DRAWER_GLOBAL_BLUR_OVERLAY_ALPHA_DARK = 0.78f

    const val HOME_SURFACE_TINT_ALPHA_LIGHT = 0.84f
    const val HOME_SURFACE_TINT_ALPHA_DARK = 0.78f
    const val HOME_SURFACE_FALLBACK_ALPHA_LIGHT = 0.84f
    const val HOME_SURFACE_FALLBACK_ALPHA_DARK = 0.78f
    const val HOME_SEARCH_BAR_BLUR_TINT_ALPHA = 0.90f

    const val DRAWER_SEARCH_TINT_ALPHA_LIGHT = 0.90f
    const val DRAWER_SEARCH_TINT_ALPHA_DARK = 0.92f
    const val DRAWER_SEARCH_FALLBACK_ALPHA = 0.94f

    const val DRAWER_PRIMARY_CONTAINER_BLEND_LIGHT = 0.45f
    const val DRAWER_PRIMARY_CONTAINER_BLEND_DARK = 0.38f

    const val DRAWER_SCRIM_ALPHA_LIGHT = 0.72f
    const val DRAWER_SCRIM_ALPHA_DARK = 0.78f
    const val DRAWER_FALLBACK_SCRIM_ALPHA_LIGHT = 0.90f
    const val DRAWER_FALLBACK_SCRIM_ALPHA_DARK = 0.92f

    fun resolveHomeSurfaceContainerAlpha(
        useBlurredSurfaces: Boolean,
        isDarkTheme: Boolean,
    ): Float = if (useBlurredSurfaces) {
        homeSurfaceTintAlpha(isDarkTheme)
    } else {
        SOLID_SURFACE_ALPHA
    }

    fun resolveBlurredSurfaceTintAlpha(
        configuredSurfaceOpacity: Float,
        useBlurredSurfaces: Boolean,
    ): Float = DebugFlags.resolveEffectiveSurfaceOpacity(
        configuredOpacity = configuredSurfaceOpacity,
        isBlurConfigured = useBlurredSurfaces,
    )

    fun resolveDrawerSurfaceAlpha(
        useBlurredSurfaces: Boolean,
        isDarkTheme: Boolean,
    ): Float = if (useBlurredSurfaces) {
        drawerScrimAlpha(isDarkTheme)
    } else {
        SOLID_SURFACE_ALPHA
    }

    fun homeSurfaceTintAlpha(isDarkTheme: Boolean): Float =
        if (isDarkTheme) HOME_SURFACE_TINT_ALPHA_DARK else HOME_SURFACE_TINT_ALPHA_LIGHT

    fun homeSurfaceFallbackAlpha(isDarkTheme: Boolean): Float =
        if (isDarkTheme) HOME_SURFACE_FALLBACK_ALPHA_DARK else HOME_SURFACE_FALLBACK_ALPHA_LIGHT

    fun drawerSearchTintAlpha(isDarkTheme: Boolean): Float =
        if (isDarkTheme) DRAWER_SEARCH_TINT_ALPHA_DARK else DRAWER_SEARCH_TINT_ALPHA_LIGHT

    fun drawerScrimAlpha(isDarkTheme: Boolean): Float =
        if (isDarkTheme) DRAWER_SCRIM_ALPHA_DARK else DRAWER_SCRIM_ALPHA_LIGHT

    fun drawerFallbackScrimAlpha(isDarkTheme: Boolean): Float =
        if (isDarkTheme) DRAWER_FALLBACK_SCRIM_ALPHA_DARK else DRAWER_FALLBACK_SCRIM_ALPHA_LIGHT

    fun globalWallpaperSurfaceTintAlpha(isDarkTheme: Boolean): Float =
        if (isDarkTheme) GLOBAL_WALLPAPER_SURFACE_TINT_ALPHA_DARK else GLOBAL_WALLPAPER_SURFACE_TINT_ALPHA_LIGHT

    fun drawerGlobalBlurOverlayAlpha(isDarkTheme: Boolean): Float =
        if (isDarkTheme) DRAWER_GLOBAL_BLUR_OVERLAY_ALPHA_DARK else DRAWER_GLOBAL_BLUR_OVERLAY_ALPHA_LIGHT

    fun shouldBlurGlobalWallpaper(
        hasWallpaperScreenshot: Boolean,
        isHomeOnlyMode: Boolean,
        blurGlobalWallpaperInDrawerMode: Boolean,
    ): Boolean = hasWallpaperScreenshot && (isHomeOnlyMode || blurGlobalWallpaperInDrawerMode)

    fun resolveDrawerTintedBaseColor(
        surfaceContainer: Color,
        primaryContainer: Color,
        isDarkTheme: Boolean,
    ): Color {
        val blendFraction = if (isDarkTheme) {
            DRAWER_PRIMARY_CONTAINER_BLEND_DARK
        } else {
            DRAWER_PRIMARY_CONTAINER_BLEND_LIGHT
        }
        return lerp(surfaceContainer, primaryContainer, blendFraction)
    }

    fun resolveDrawerSearchBarColor(
        surfaceContainerLowest: Color,
        surfaceContainerLow: Color,
        isDarkTheme: Boolean,
    ): Color = if (isDarkTheme) surfaceContainerLow else surfaceContainerLowest

    fun interpolateSearchSurfaceTint(
        homeTintColor: Color,
        expandedTintColor: Color,
        progress: Float,
    ): Color = lerp(homeTintColor, expandedTintColor, progress.coerceIn(0f, 1f))

    fun interpolateSearchTintAlpha(
        isDarkTheme: Boolean,
        isFallbackSolid: Boolean,
        progress: Float,
    ): Float {
        val p = progress.coerceIn(0f, 1f)
        val start = if (isFallbackSolid) homeSurfaceFallbackAlpha(isDarkTheme) else homeSurfaceTintAlpha(isDarkTheme)
        val end = if (isFallbackSolid) DRAWER_SEARCH_FALLBACK_ALPHA else drawerSearchTintAlpha(isDarkTheme)
        return floatLerp(start, end, p)
    }
}

internal const val OVERVIEW_MUTED_CHROME_SCALE = 0.85f
internal const val OVERVIEW_MUTED_CHROME_ALPHA = 0.45f

/**
 * Animates background launcher chrome (Home Screen Dock & Split Search Bar) into a shrunken,
 * dimmed state while [PageOverviewCarousel] is active so it clearly reads as inactive background
 * chrome beneath the page manager, without drawing any unclipped background over containers.
 */
@Composable
fun Modifier.overviewMutedChrome(
    overviewProgress: Float,
    extraAlpha: () -> Float = { 1f },
): Modifier {
    val p = overviewProgress.coerceIn(0f, 1f)
    return this.graphicsLayer {
        val scale = floatLerp(1f, OVERVIEW_MUTED_CHROME_SCALE, p)
        val baseAlpha = floatLerp(1f, OVERVIEW_MUTED_CHROME_ALPHA, p)
        scaleX = scale
        scaleY = scale
        alpha = (baseAlpha * extraAlpha().coerceIn(0f, 1f)).coerceIn(0f, 1f)
    }
}

/**
 * Applies a subtle muted gray wash strictly *inside* an already-clipped shape ([CircleShape])
 * using PorterDuff [BlendMode.SrcAtop] so transparent corners and gaps stay 100% transparent.
 */
@Composable
private fun Modifier.mutedShapeWash(
    overviewProgress: Float,
    shape: androidx.compose.ui.graphics.Shape = CircleShape,
): Modifier {
    val p = overviewProgress.coerceIn(0f, 1f)
    if (p <= 0.001f) return this
    val isDarkTheme = LocalIconBevelDarkTheme.current
    val mutedWash = MaterialTheme.colorScheme.surfaceVariant.copy(
        alpha = (if (isDarkTheme) 0.44f else 0.38f) * p,
    )
    return this
        .clip(shape)
        .graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
        }
        .drawWithContent {
            drawContent()
            drawRect(
                color = mutedWash,
                blendMode = BlendMode.SrcAtop,
            )
        }
}

internal data class DrawerWallpaperDrawPlacement(
    val dstOffset: IntOffset,
    val dstSize: IntSize,
)

internal fun computeDrawerWallpaperDrawPlacement(
    bitmapWidth: Int,
    bitmapHeight: Int,
    rootSize: IntSize,
    fallbackSize: Size,
    containerBoundsInRoot: Rect?,
    sheetTranslationY: Float,
): DrawerWallpaperDrawPlacement? {
    val rootW = if (rootSize.width > 0) rootSize.width.toFloat() else fallbackSize.width
    val rootH = if (rootSize.height > 0) rootSize.height.toFloat() else fallbackSize.height
    val bmpW = bitmapWidth.toFloat()
    val bmpH = bitmapHeight.toFloat()
    if (rootW <= 0f || rootH <= 0f || bmpW <= 0f || bmpH <= 0f) return null

    val scale = kotlin.math.max(rootW / bmpW, rootH / bmpH)
    val drawnW = bmpW * scale
    val drawnH = bmpH * scale
    val rootOffsetX = (rootW - drawnW) / 2f
    val rootOffsetY = (rootH - drawnH) / 2f
    val sheetLeftInRoot = containerBoundsInRoot?.left ?: 0f
    val sheetTopInRoot = (containerBoundsInRoot?.top ?: 0f) + sheetTranslationY
    val dstLeft = (rootOffsetX - sheetLeftInRoot).roundToInt()
    val dstTop = (rootOffsetY - sheetTopInRoot).roundToInt()
    return DrawerWallpaperDrawPlacement(
        dstOffset = IntOffset(dstLeft, dstTop),
        dstSize = IntSize(
            width = drawnW.roundToInt().coerceAtLeast(1),
            height = drawnH.roundToInt().coerceAtLeast(1),
        ),
    )
}

/**
 * Renders RepixelUI's own full-screen sharp wallpaper bitmap in Compose so the launcher window
 * does not depend on SystemUI's wallpaper zoom-out/zoom-in transition when returning to Home.
 *
 * On each [Lifecycle.Event.ON_RESUME], plays a light, draw-phase-only `graphicsLayer` spring
 * from [resumeScale] down to `1.0f` (with `1.00f` keeping the wallpaper completely static).
 */
@Composable
fun OwnWallpaperBackdrop(
    wallpaper: ImageBitmap,
    resumeScale: Float,
    modifier: Modifier = Modifier,
) {
    val normalizedResumeScale = DebugFlags.normalizeOwnWallpaperResumeScale(resumeScale)
    val latestResumeScale by rememberUpdatedState(normalizedResumeScale)
    val scaleAnim = remember { Animatable(1f) }
    var resumeTrigger by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumeTrigger += 1
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(normalizedResumeScale) {
        if (normalizedResumeScale <= 1.0005f) {
            scaleAnim.snapTo(1f)
        }
    }

    LaunchedEffect(resumeTrigger) {
        if (resumeTrigger == 0) return@LaunchedEffect
        val startScale = latestResumeScale
        if (startScale <= 1.0005f) {
            scaleAnim.snapTo(1f)
            return@LaunchedEffect
        }
        scaleAnim.snapTo(startScale)
        scaleAnim.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = OWN_WALLPAPER_RESUME_SPRING_STIFFNESS,
            ),
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .clipToBounds()
            .testTag("own_wallpaper_backdrop"),
    ) {
        Image(
            bitmap = wallpaper,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.Medium,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val scale = scaleAnim.value
                    scaleX = scale
                    scaleY = scale
                }
                .testTag("own_wallpaper_image"),
        )
    }
}

private const val OWN_WALLPAPER_RESUME_SPRING_STIFFNESS = 220f

@Composable
fun GlobalBlurredWallpaperBackdrop(
    blurredWallpaper: ImageBitmap?,
    shouldBlurGlobalWallpaper: Boolean,
    modifier: Modifier = Modifier,
) {
    val animatedBlurRadius by animateDpAsState(
        targetValue = if (shouldBlurGlobalWallpaper) {
            FrostedGlassTokens.GLOBAL_WALLPAPER_BLUR_RADIUS
        } else {
            0.dp
        },
        animationSpec = tween(durationMillis = 280),
        label = "global_wallpaper_blur_radius",
    )
    val animatedBackdropAlpha by animateFloatAsState(
        targetValue = if (shouldBlurGlobalWallpaper && blurredWallpaper != null) 1f else 0f,
        animationSpec = tween(durationMillis = 280),
        label = "global_wallpaper_backdrop_alpha",
    )

    if (blurredWallpaper != null && animatedBackdropAlpha > 0.001f) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .graphicsLayer { alpha = animatedBackdropAlpha }
                .testTag("global_blurred_wallpaper_backdrop"),
        ) {
            Image(
                bitmap = blurredWallpaper,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.Medium,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (animatedBlurRadius > 0.dp) {
                            Modifier.blur(
                                radius = animatedBlurRadius,
                                edgeTreatment = BlurredEdgeTreatment.Rectangle,
                            )
                        } else {
                            Modifier
                        }
                    )
                    .testTag("global_blurred_wallpaper_image"),
            )
        }
    }
}

@Composable
private fun FrostedWallpaperGlassBackdrop(
    enabled: Boolean,
    useBlurLayer: Boolean = LocalUseBlurredSurfaces.current,
    blurredWallpaper: ImageBitmap?,
    boundsInRoot: Rect?,
    rootSize: IntSize,
    tintColor: Color,
    tintAlphaWhenBlurred: Float,
    tintAlphaFallback: Float,
    expandedTintColor: Color = tintColor,
    expandedTintAlphaWhenBlurred: Float = tintAlphaWhenBlurred,
    expandedTintAlphaFallback: Float = tintAlphaFallback,
    surfaceProgress: (() -> Float)? = null,
    isPressed: Boolean = false,
    pressedColor: Color = Color.Transparent,
    blurRadius: Dp = FrostedGlassTokens.HOME_SURFACE_BLUR_RADIUS,
    modifier: Modifier = Modifier,
) {
    val cropRegion = remember(enabled, useBlurLayer, blurredWallpaper, boundsInRoot, rootSize) {
        if (enabled &&
            useBlurLayer &&
            blurredWallpaper != null &&
            boundsInRoot != null &&
            rootSize.width > 0 &&
            rootSize.height > 0
        ) {
            WallpaperBlurCache.computeCroppedWallpaperSourceRect(
                bitmapWidth = blurredWallpaper.width,
                bitmapHeight = blurredWallpaper.height,
                rootWidthPx = rootSize.width.toFloat(),
                rootHeightPx = rootSize.height.toFloat(),
                targetBoundsInRoot = boundsInRoot,
            )
        } else {
            null
        }
    }

    Box(modifier = modifier) {
        val activeBlurRadius = if (enabled && useBlurLayer && !isPressed && blurredWallpaper != null && cropRegion != null) {
            blurRadius
        } else {
            0.dp
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (activeBlurRadius > 0.dp) {
                        Modifier.blur(
                            radius = activeBlurRadius,
                            edgeTreatment = BlurredEdgeTreatment.Rectangle,
                        )
                    } else {
                        Modifier
                    }
                )
                .drawBehind {
                    if (enabled && useBlurLayer && !isPressed && blurredWallpaper != null && cropRegion != null) {
                        val (srcOffset, srcSize) = cropRegion
                        drawImage(
                            image = blurredWallpaper,
                            srcOffset = srcOffset,
                            srcSize = srcSize,
                            dstOffset = IntOffset.Zero,
                            dstSize = IntSize(
                                width = size.width.roundToInt().coerceAtLeast(1),
                                height = size.height.roundToInt().coerceAtLeast(1),
                            ),
                            filterQuality = FilterQuality.Medium,
                        )
                    }
                },
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    if (!enabled) return@drawBehind
                    val p = surfaceProgress?.invoke()?.coerceIn(0f, 1f) ?: 0f
                    val resolvedTintColor = if (p > 0.001f) {
                        lerp(tintColor, expandedTintColor, p)
                    } else {
                        tintColor
                    }
                    val resolvedBlurAlpha = floatLerp(tintAlphaWhenBlurred, expandedTintAlphaWhenBlurred, p)
                    val resolvedFallbackAlpha = floatLerp(tintAlphaFallback, expandedTintAlphaFallback, p)

                    if (isPressed) {
                        drawRect(color = pressedColor)
                    } else if (useBlurLayer && blurredWallpaper != null && cropRegion != null) {
                        drawRect(color = resolvedTintColor.copy(alpha = resolvedBlurAlpha))
                    } else {
                        drawRect(color = resolvedTintColor.copy(alpha = resolvedFallbackAlpha))
                    }
                },
        )
    }
}

internal data class IconBevelHslPalette(
    val topHighlight: Color,
    val bottomShadow: Color,
    val topHighlightAlpha: Float,
    val bottomShadowAlpha: Float,
    val sheenTopAlpha: Float,
    val sheenBottomAlpha: Float,
    val softBloomAlpha: Float,
)

private const val ACHROMATIC_SATURATION_THRESHOLD = 0.08f
private const val VERY_LIGHT_BEVEL_LUMINANCE_THRESHOLD = 0.84f
private const val VERY_LIGHT_BEVEL_SATURATION_THRESHOLD = 0.22f
internal val DEFAULT_BEVEL_MONET_FALLBACK = Color(0xFF4F6B95)
private val WHITE_BORDER_NEUTRAL_TOP = Color(0xFFA0A0A0)
private val WHITE_BORDER_NEUTRAL_BOTTOM = Color(0xFF686868)

/**
 * Derives color-theory HSL highlight and shadow tones for the icon bevel overlay:
 * - Themed / Monet icons: derives both highlight and shadow directly from [monetAccentColor].
 * - White-border icons ([isWhiteBorder] == true): ignores the white perimeter and tints both top
 *   and bottom bevels from [whiteBorderGlyphColor] (with a darker bottom variant), or falls back
 *   to subtle translucent neutral gray when the center logo is white, black, or gray. Both top and
 *   bottom opacities follow [darkBevelOpacity] (the Debug slider).
 * - All other icons ([isWhiteBorder] == false): preserves the exact existing HSL highlight/shadow
 *   behavior untouched.
 */
internal fun computeIconBevelHslPalette(
    baseColor: Color?,
    monetAccentColor: Color = DEFAULT_BEVEL_MONET_FALLBACK,
    isThemed: Boolean = false,
    isDarkTheme: Boolean = false,
    darkBevelOpacity: Float = DebugFlags.DEFAULT_ICON_DARK_BEVEL_OPACITY,
    isWhiteBorder: Boolean = false,
    whiteBorderGlyphColor: Color? = null,
): IconBevelHslPalette {
    val resolvedBottomShadowAlpha = darkBevelOpacity.coerceIn(0f, 1f)
    val hsl = FloatArray(3)
    if (isThemed) {
        ColorUtils.colorToHSL(monetAccentColor.toArgb(), hsl)
        val hue = hsl[0]
        val sat = hsl[1]
        val light = hsl[2]
        val topHighlight = Color(
            ColorUtils.HSLToColor(
                floatArrayOf(
                    hue,
                    (sat * 0.80f).coerceIn(0.18f, 0.88f),
                    (light + 0.24f).coerceIn(0.68f, 0.94f),
                )
            )
        )
        val bottomShadow = Color(
            ColorUtils.HSLToColor(
                floatArrayOf(
                    hue,
                    (sat * 1.10f).coerceIn(0.22f, 0.95f),
                    (light - 0.28f).coerceIn(0.08f, 0.32f),
                )
            )
        )
        return IconBevelHslPalette(
            topHighlight = topHighlight,
            bottomShadow = bottomShadow,
            topHighlightAlpha = 0.46f,
            bottomShadowAlpha = resolvedBottomShadowAlpha,
            sheenTopAlpha = if (isDarkTheme) 0.13f else 0.16f,
            sheenBottomAlpha = if (isDarkTheme) 0.14f else 0.10f,
            softBloomAlpha = 0.20f,
        )
    }

    if (isWhiteBorder) {
        val whiteBorderAlpha = resolvedBottomShadowAlpha
        if (whiteBorderGlyphColor != null) {
            ColorUtils.colorToHSL(whiteBorderGlyphColor.toArgb(), hsl)
            val hue = hsl[0]
            val sat = hsl[1]
            val light = hsl[2]
            val topHighlight = Color(
                ColorUtils.HSLToColor(
                    floatArrayOf(
                        hue,
                        (sat * 0.95f).coerceIn(0.30f, 0.94f),
                        (light + 0.08f).coerceIn(0.42f, 0.68f),
                    )
                )
            )
            val complementaryHue = (hue + 180f) % 360f
            val bottomShadow = Color(
                ColorUtils.HSLToColor(
                    floatArrayOf(
                        complementaryHue,
                        (sat * 0.22f).coerceIn(0.08f, 0.20f),
                        (light - 0.34f).coerceIn(0.14f, 0.24f),
                    )
                )
            )
            return IconBevelHslPalette(
                topHighlight = topHighlight,
                bottomShadow = bottomShadow,
                topHighlightAlpha = whiteBorderAlpha,
                bottomShadowAlpha = whiteBorderAlpha,
                sheenTopAlpha = if (isDarkTheme) 0.10f else 0.12f,
                sheenBottomAlpha = if (isDarkTheme) 0.10f else 0.08f,
                softBloomAlpha = (whiteBorderAlpha * 0.70f).coerceIn(0.08f, 0.24f),
            )
        }
        return IconBevelHslPalette(
            topHighlight = WHITE_BORDER_NEUTRAL_TOP,
            bottomShadow = WHITE_BORDER_NEUTRAL_BOTTOM,
            topHighlightAlpha = whiteBorderAlpha,
            bottomShadowAlpha = whiteBorderAlpha,
            sheenTopAlpha = 0.08f,
            sheenBottomAlpha = 0.08f,
            softBloomAlpha = (whiteBorderAlpha * 0.60f).coerceIn(0.06f, 0.20f),
        )
    }

    val effectiveBase = baseColor ?: DEFAULT_BEVEL_MONET_FALLBACK
    ColorUtils.colorToHSL(effectiveBase.toArgb(), hsl)
    var hue = hsl[0]
    var sat = hsl[1]
    var light = hsl[2]

    val isAchromaticOrVeryLight = sat < ACHROMATIC_SATURATION_THRESHOLD ||
        (light >= VERY_LIGHT_BEVEL_LUMINANCE_THRESHOLD && sat < VERY_LIGHT_BEVEL_SATURATION_THRESHOLD)

    if (isAchromaticOrVeryLight) {
        ColorUtils.colorToHSL(DEFAULT_BEVEL_MONET_FALLBACK.toArgb(), hsl)
        hue = hsl[0]
        sat = hsl[1]
        light = hsl[2]
    }

    val topLight = when {
        !isAchromaticOrVeryLight && light >= 0.82f -> 0.74f
        isDarkTheme -> (light + 0.28f).coerceIn(0.58f, 0.90f)
        else -> (light + 0.28f).coerceIn(0.62f, 0.94f)
    }
    val topSat = if (!isAchromaticOrVeryLight && light >= 0.82f) {
        (sat * 0.90f).coerceIn(0.28f, 0.88f)
    } else {
        (sat * 0.85f).coerceIn(0.15f, 0.88f)
    }
    val bottomLight = if (isDarkTheme) {
        (light - 0.30f).coerceIn(0.06f, 0.30f)
    } else {
        (light - 0.30f).coerceIn(0.08f, 0.36f)
    }
    val topHighlight = Color(
        ColorUtils.HSLToColor(
            floatArrayOf(
                hue,
                topSat,
                topLight,
            )
        )
    )
    val bottomShadow = Color(
        ColorUtils.HSLToColor(
            floatArrayOf(
                hue,
                (sat * 1.12f).coerceIn(0.20f, 0.95f),
                bottomLight,
            )
        )
    )
    return IconBevelHslPalette(
        topHighlight = topHighlight,
        bottomShadow = bottomShadow,
        topHighlightAlpha = if (isDarkTheme) 0.46f else 0.50f,
        bottomShadowAlpha = resolvedBottomShadowAlpha,
        sheenTopAlpha = if (isDarkTheme) 0.13f else 0.16f,
        sheenBottomAlpha = if (isDarkTheme) 0.14f else 0.10f,
        softBloomAlpha = 0.20f,
    )
}

private fun quantizeBevelColorArgb(color: Color?): Int {
    if (color == null) return 0
    val argb = color.toArgb()
    // 5-bit per channel quantization preserves visual fidelity while maximizing brush cache hits
    return (argb and 0xFF000000.toInt()) or
        (argb and 0x00F8F8F8)
}

private data class IconBevelBrushCacheKey(
    val widthBits: Int,
    val heightBits: Int,
    val density: Float,
    val isDarkTheme: Boolean,
    val isThemed: Boolean,
    val strength: IconBevelStrength,
    val softGlowEnabled: Boolean,
    val baseColorQuantized: Int,
    val monetColorQuantized: Int,
    val darkBevelOpacityPercent: Int,
    val isWhiteBorder: Boolean,
    val whiteGlyphColorQuantized: Int,
)

private data class IconBevelOutlineCacheKey(
    val widthBits: Int,
    val heightBits: Int,
    val layoutDirection: LayoutDirection,
    val density: Float,
    val shape: Shape,
)

private class CachedIconBevelBrushes(
    val bevelBrush: Brush,
    val bevelStroke: Stroke,
    val softSheenBrush: Brush?,
    val softBloomBrush: Brush?,
    val softBloomStroke: Stroke?,
)

private val IconBevelBrushCache = LruCache<IconBevelBrushCacheKey, CachedIconBevelBrushes>(256)
private val IconBevelOutlineCache = LruCache<IconBevelOutlineCacheKey, Outline>(64)

private fun getOrCreateIconBevelBrushes(
    width: Float,
    height: Float,
    density: Float,
    strokeWidthPx: Float,
    softBloomMinWidthPx: Float,
    isDarkTheme: Boolean,
    isThemed: Boolean,
    strength: IconBevelStrength,
    softGlowEnabled: Boolean,
    baseColor: Color?,
    monetAccentColor: Color,
    darkBevelOpacity: Float = DebugFlags.DEFAULT_ICON_DARK_BEVEL_OPACITY,
    isWhiteBorder: Boolean = false,
    whiteBorderGlyphColor: Color? = null,
): CachedIconBevelBrushes {
    val effectiveWhiteBorder = isWhiteBorder && !isThemed
    val brushKey = IconBevelBrushCacheKey(
        widthBits = width.toBits(),
        heightBits = height.toBits(),
        density = density,
        isDarkTheme = isDarkTheme,
        isThemed = isThemed,
        strength = strength,
        softGlowEnabled = softGlowEnabled,
        baseColorQuantized = if (isThemed || effectiveWhiteBorder) 0 else quantizeBevelColorArgb(baseColor),
        monetColorQuantized = quantizeBevelColorArgb(monetAccentColor),
        darkBevelOpacityPercent = DebugFlags.iconDarkBevelOpacityPercent(darkBevelOpacity),
        isWhiteBorder = effectiveWhiteBorder,
        whiteGlyphColorQuantized = if (effectiveWhiteBorder) quantizeBevelColorArgb(whiteBorderGlyphColor) else 0,
    )
    return IconBevelBrushCache.get(brushKey) ?: run {
        val centerX = width / 2f
        val topPoint = Offset(centerX, 0f)
        val bottomPoint = Offset(centerX, height)
        val palette = computeIconBevelHslPalette(
            baseColor = baseColor,
            monetAccentColor = monetAccentColor,
            isThemed = isThemed,
            isDarkTheme = isDarkTheme,
            darkBevelOpacity = darkBevelOpacity,
            isWhiteBorder = effectiveWhiteBorder,
            whiteBorderGlyphColor = whiteBorderGlyphColor,
        )

        val bevelBrush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to palette.topHighlight.copy(alpha = palette.topHighlightAlpha),
                0.24f to palette.topHighlight.copy(alpha = palette.topHighlightAlpha * 0.70f),
                0.47f to Color.Transparent,
                0.53f to Color.Transparent,
                0.76f to palette.bottomShadow.copy(alpha = palette.bottomShadowAlpha * 0.70f),
                1.00f to palette.bottomShadow.copy(alpha = palette.bottomShadowAlpha),
            ),
            start = topPoint,
            end = bottomPoint,
        )

        // Outer half of the stroke is clipped by the parent .clip(shape), leaving an exact
        // inner bevel stroke of width `strokeWidthPx` conforming to any polygon outline.
        val bevelStroke = Stroke(
            width = strokeWidthPx * 2f,
            join = StrokeJoin.Round,
            cap = StrokeCap.Round,
        )

        val created = if (!softGlowEnabled) {
            CachedIconBevelBrushes(
                bevelBrush = bevelBrush,
                bevelStroke = bevelStroke,
                softSheenBrush = null,
                softBloomBrush = null,
                softBloomStroke = null,
            )
        } else {
            val softSheenBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to palette.topHighlight.copy(alpha = palette.sheenTopAlpha),
                    0.18f to palette.topHighlight.copy(alpha = palette.sheenTopAlpha * 0.44f),
                    0.48f to Color.Transparent,
                    0.72f to Color.Transparent,
                    1.00f to palette.bottomShadow.copy(alpha = palette.sheenBottomAlpha),
                ),
                start = topPoint,
                end = bottomPoint,
            )
            val softBloomBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to palette.topHighlight.copy(alpha = palette.softBloomAlpha),
                    0.34f to Color.Transparent,
                ),
                start = topPoint,
                end = bottomPoint,
            )
            val softBloomWidth = (strokeWidthPx * 2.2f).coerceAtLeast(softBloomMinWidthPx)
            val softBloomStroke = Stroke(
                width = softBloomWidth * 2f,
                join = StrokeJoin.Round,
                cap = StrokeCap.Round,
            )
            CachedIconBevelBrushes(
                bevelBrush = bevelBrush,
                bevelStroke = bevelStroke,
                softSheenBrush = softSheenBrush,
                softBloomBrush = softBloomBrush,
                softBloomStroke = softBloomStroke,
            )
        }
        IconBevelBrushCache.put(brushKey, created)
        created
    }
}

internal fun Modifier.iconBevelOverlay(
    enabled: Boolean,
    shape: Shape,
    isDarkTheme: Boolean,
    strength: IconBevelStrength,
    softGlowEnabled: Boolean,
    baseColor: Color? = null,
    monetAccentColor: Color = DEFAULT_BEVEL_MONET_FALLBACK,
    isThemed: Boolean = false,
    darkBevelOpacity: Float = DebugFlags.DEFAULT_ICON_DARK_BEVEL_OPACITY,
    isWhiteBorder: Boolean = false,
    whiteBorderGlyphColor: Color? = null,
): Modifier {
    if (!enabled) return this
    return this.drawWithCache {
        val widthBits = size.width.toBits()
        val heightBits = size.height.toBits()
        val outlineKey = IconBevelOutlineCacheKey(
            widthBits = widthBits,
            heightBits = heightBits,
            layoutDirection = layoutDirection,
            density = density,
            shape = shape,
        )
        val outline = IconBevelOutlineCache.get(outlineKey) ?: shape.createOutline(
            size = size,
            layoutDirection = layoutDirection,
            density = this,
        ).also { IconBevelOutlineCache.put(outlineKey, it) }

        val cachedBrushes = getOrCreateIconBevelBrushes(
            width = size.width,
            height = size.height,
            density = density,
            strokeWidthPx = strength.strokeWidthDp.dp.toPx().coerceAtLeast(1.25f),
            softBloomMinWidthPx = 2.6.dp.toPx(),
            isDarkTheme = isDarkTheme,
            isThemed = isThemed,
            strength = strength,
            softGlowEnabled = softGlowEnabled,
            baseColor = baseColor,
            monetAccentColor = monetAccentColor,
            darkBevelOpacity = darkBevelOpacity,
            isWhiteBorder = isWhiteBorder,
            whiteBorderGlyphColor = whiteBorderGlyphColor,
        )

        val softSheen = cachedBrushes.softSheenBrush
        val softBloom = cachedBrushes.softBloomBrush
        val softBloomStroke = cachedBrushes.softBloomStroke
        if (softSheen == null || softBloom == null || softBloomStroke == null) {
            onDrawWithContent {
                drawContent()
                drawOutline(
                    outline = outline,
                    brush = cachedBrushes.bevelBrush,
                    style = cachedBrushes.bevelStroke,
                )
            }
        } else {
            onDrawWithContent {
                drawContent()
                drawOutline(
                    outline = outline,
                    brush = softSheen,
                )
                drawOutline(
                    outline = outline,
                    brush = softBloom,
                    style = softBloomStroke,
                )
                drawOutline(
                    outline = outline,
                    brush = cachedBrushes.bevelBrush,
                    style = cachedBrushes.bevelStroke,
                )
            }
        }
    }
}

internal fun Modifier.morphingIconBevelOverlay(
    enabled: Boolean,
    startShape: IconShape,
    endShape: IconShape,
    activeMorph: Morph,
    progressProvider: () -> Float,
    isDarkTheme: Boolean,
    strength: IconBevelStrength,
    softGlowEnabled: Boolean,
    baseColor: Color? = null,
    monetAccentColor: Color = DEFAULT_BEVEL_MONET_FALLBACK,
    isThemed: Boolean = false,
    darkBevelOpacity: Float = DebugFlags.DEFAULT_ICON_DARK_BEVEL_OPACITY,
    isWhiteBorder: Boolean = false,
    whiteBorderGlyphColor: Color? = null,
): Modifier {
    if (!enabled) return this
    val startComposeShape = startShape.toComposeShape()
    val endComposeShape = endShape.toComposeShape()
    return this.drawWithCache {
        val startOutline = startComposeShape.createOutline(
            size = size,
            layoutDirection = layoutDirection,
            density = this,
        )
        val endOutline = endComposeShape.createOutline(
            size = size,
            layoutDirection = layoutDirection,
            density = this,
        )
        val cachedBrushes = getOrCreateIconBevelBrushes(
            width = size.width,
            height = size.height,
            density = density,
            strokeWidthPx = strength.strokeWidthDp.dp.toPx().coerceAtLeast(1.25f),
            softBloomMinWidthPx = 2.6.dp.toPx(),
            isDarkTheme = isDarkTheme,
            isThemed = isThemed,
            strength = strength,
            softGlowEnabled = softGlowEnabled,
            baseColor = baseColor,
            monetAccentColor = monetAccentColor,
            darkBevelOpacity = darkBevelOpacity,
            isWhiteBorder = isWhiteBorder,
            whiteBorderGlyphColor = whiteBorderGlyphColor,
        )

        val bevelMorphPath = android.graphics.Path()
        val bevelMorphMatrix = android.graphics.Matrix()

        val softSheen = cachedBrushes.softSheenBrush
        val softBloom = cachedBrushes.softBloomBrush
        val softBloomStroke = cachedBrushes.softBloomStroke
        if (softSheen == null || softBloom == null || softBloomStroke == null) {
            onDrawWithContent {
                val p = progressProvider().coerceIn(0f, 1f)
                val outline = when {
                    p <= 0.001f -> startOutline
                    p >= 0.999f -> endOutline
                    else -> MorphPolygonShape(
                        morph = activeMorph,
                        percentage = p,
                        reusablePath = bevelMorphPath,
                        reusableMatrix = bevelMorphMatrix,
                    ).createOutline(
                        size = size,
                        layoutDirection = layoutDirection,
                        density = this,
                    )
                }
                drawContent()
                drawOutline(
                    outline = outline,
                    brush = cachedBrushes.bevelBrush,
                    style = cachedBrushes.bevelStroke,
                )
            }
        } else {
            onDrawWithContent {
                val p = progressProvider().coerceIn(0f, 1f)
                val outline = when {
                    p <= 0.001f -> startOutline
                    p >= 0.999f -> endOutline
                    else -> MorphPolygonShape(
                        morph = activeMorph,
                        percentage = p,
                        reusablePath = bevelMorphPath,
                        reusableMatrix = bevelMorphMatrix,
                    ).createOutline(
                        size = size,
                        layoutDirection = layoutDirection,
                        density = this,
                    )
                }
                drawContent()
                drawOutline(
                    outline = outline,
                    brush = softSheen,
                )
                drawOutline(
                    outline = outline,
                    brush = softBloom,
                    style = softBloomStroke,
                )
                drawOutline(
                    outline = outline,
                    brush = cachedBrushes.bevelBrush,
                    style = cachedBrushes.bevelStroke,
                )
            }
        }
    }
}

@Composable
fun AppIconGraphic(
    app: AppInfo,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    enhancedIcons: Boolean = LocalEnhancedIconsEnabled.current,
    themedIconsEnabled: Boolean = LocalThemedIconsEnabled.current,
    isDarkTheme: Boolean = LocalIconBevelDarkTheme.current,
    iconBevelEnabled: Boolean = LocalIconBevelEnabled.current,
    bevelStrength: IconBevelStrength = LocalIconBevelStrength.current,
    bevelSoftGlowEnabled: Boolean = LocalIconBevelSoftGlowEnabled.current,
    dynamicIconsEnabled: Boolean = LocalDynamicIconsEnabled.current,
    showDynamicClockSeconds: Boolean = true,
    shapeOverride: Shape? = null,
    restrictDockEdgeShapes: Boolean = false,
    morphFromCircleProgress: (() -> Float)? = null,
    scrollPhysicsTiltProvider: (() -> Float)? = null,
) {
    val darkBevelOpacity = LocalDebugFlags.current.iconDarkBevelOpacity
    val customShapes = LocalCustomIconShapes.current
    val reiCustomShapes = LocalReiCustomIconShapes.current
    val globalShape = LocalGlobalIconShape.current
    val isReiEnabled = LocalReiEnabled.current && enhancedIcons
    val reiSeed = LocalReiSeed.current
    val reiBaseShapeProbability = LocalReiBaseShapeProbability.current
    val reiBaseShape = LocalReiBaseShape.current
    val reiEnabledAccentShapes = LocalReiEnabledAccentShapes.current
    val reiCategoryShapesEnabled = LocalReiCategoryShapesEnabled.current
    val reiCategoryShapesConfig = LocalReiCategoryShapesConfig.current
    val manualOverride = customShapes[app.componentKey] ?: customShapes[app.packageName]
    val reiOverride = reiCustomShapes[app.componentKey] ?: reiCustomShapes[app.packageName]
    val activeOverride = if (isReiEnabled) reiOverride else manualOverride
    val activeDynamicType = resolveActiveDynamicIconType(
        app = app,
        dynamicIconsEnabled = dynamicIconsEnabled,
        hasManualOverride = activeOverride != null,
    )
    val resolvedBaseIconShape = remember(
        app.componentKey,
        app.packageName,
        app.shapeCategory,
        globalShape,
        manualOverride,
        isReiEnabled,
        reiSeed,
        reiOverride,
        reiBaseShapeProbability,
        reiBaseShape,
        reiEnabledAccentShapes,
        reiCategoryShapesEnabled,
        reiCategoryShapesConfig,
    ) {
        resolveEffectiveIconShape(
            componentKey = app.componentKey,
            packageName = app.packageName,
            globalIconShape = globalShape,
            customIconShapes = customShapes,
            isReiEnabled = isReiEnabled,
            reiSeed = reiSeed,
            reiCustomShapes = reiCustomShapes,
            reiBaseShapeProbability = reiBaseShapeProbability,
            reiBaseShape = reiBaseShape,
            reiEnabledAccentShapes = reiEnabledAccentShapes,
            appCategory = app.shapeCategory,
            reiCategoryShapesEnabled = reiCategoryShapesEnabled,
            reiCategoryShapesConfig = reiCategoryShapesConfig,
        )
    }
    val effectiveIconShape = remember(
        resolvedBaseIconShape,
        app.packageName,
        restrictDockEdgeShapes,
        isReiEnabled,
    ) {
        if (restrictDockEdgeShapes) {
            resolveDockEdgeConstrainedShape(
                shape = resolvedBaseIconShape,
                packageName = app.packageName,
                isReiEnabled = isReiEnabled,
            )
        } else {
            resolvedBaseIconShape
        }
    }
    val startShape = if (isReiEnabled) reiBaseShape else globalShape
    val endShape = effectiveIconShape
    val isMorphRequested = morphFromCircleProgress != null
    val liveMorph = remember(isMorphRequested, shapeOverride, startShape, endShape) {
        if (isMorphRequested && shapeOverride == null && startShape != endShape) {
            getCachedIconMorph(startShape = startShape, endShape = endShape)
        } else {
            null
        }
    }
    val resolvedShape: Shape = shapeOverride ?: endShape.toComposeShape()

    // Fast synchronous cache read for static icons (skipped when live dynamic overlay is active)
    val initialCached = remember(app.componentKey, activeDynamicType) {
        if (activeDynamicType != DynamicIconType.NONE) {
            null
        } else {
            getCachedIcon(app).also { cached ->
                if (cached == null) {
                    val msg = "MISS cache=processed componentKey=${app.componentKey} isThemed=$themedIconsEnabled isDarkTheme=$isDarkTheme"
                    Log.d("IconCacheDiag", msg)
                    AppDebugLog.log("IconCacheDiag", msg)
                }
            }
        }
    }
    var loadedIcon by remember(app.componentKey, activeDynamicType) { mutableStateOf(initialCached) }
    if (activeDynamicType == DynamicIconType.NONE && loadedIcon == null) {
        LaunchedEffect(app.componentKey) {
            loadedIcon = getCachedIcon(app) ?: loadIcon(app)
        }
    }
    val loaded = loadedIcon

    val useUnclippedOrThemedLayer = activeDynamicType != DynamicIconType.NONE ||
        themedIconsEnabled ||
        (enhancedIcons && (
            shapeOverride != null ||
                activeOverride != null ||
                endShape != IconShape.CIRCLE ||
                liveMorph != null
        ))

    if (useUnclippedOrThemedLayer) {
        val context = LocalContext.current
        var unclippedLayers by remember(app.componentKey, themedIconsEnabled, isDarkTheme, activeDynamicType) {
            mutableStateOf(
                if (activeDynamicType != DynamicIconType.NONE) {
                    null
                } else {
                    UnclippedAppIconLoader.getCached(
                        componentKey = app.componentKey,
                        isThemed = themedIconsEnabled,
                        isDarkTheme = isDarkTheme,
                    ).also { cached ->
                        if (cached == null) {
                            val msg = "MISS cache=unclipped componentKey=${app.componentKey} isThemed=$themedIconsEnabled isDarkTheme=$isDarkTheme"
                            Log.d("IconCacheDiag", msg)
                            AppDebugLog.log("IconCacheDiag", msg)
                        }
                    }
                }
            )
        }
        if (activeDynamicType == DynamicIconType.NONE && unclippedLayers == null) {
            LaunchedEffect(app.componentKey, themedIconsEnabled, isDarkTheme) {
                unclippedLayers = UnclippedAppIconLoader.load(
                    context = context,
                    app = app,
                    isThemed = themedIconsEnabled,
                    isDarkTheme = isDarkTheme,
                )
            }
        }

        val scrimColor = MaterialTheme.colorScheme.scrim
        val monetAccentColor = MaterialTheme.colorScheme.primary
        val bevelEnabled = iconBevelEnabled &&
            (activeDynamicType != DynamicIconType.NONE || unclippedLayers != null || loaded != null)
        val bevelBaseColor = when {
            themedIconsEnabled -> monetAccentColor
            activeDynamicType != DynamicIconType.NONE -> monetAccentColor
            else -> unclippedLayers?.bevelDominantColor ?: loaded?.dominantColor
        }
        val bevelIsWhiteBorder = !themedIconsEnabled &&
            activeDynamicType == DynamicIconType.NONE &&
            (unclippedLayers?.isWhiteBorder ?: loaded?.isWhiteBorder ?: false)
        val bevelWhiteGlyphColor = if (bevelIsWhiteBorder) {
            unclippedLayers?.bevelWhiteGlyphColor ?: loaded?.whiteBorderGlyphColor
        } else {
            null
        }
        if (liveMorph != null && morphFromCircleProgress != null) {
            val iconShadowPx = with(LocalDensity.current) { 3.dp.toPx() }
            val morphClipPath = remember(startShape, endShape) { android.graphics.Path() }
            val morphClipMatrix = remember(startShape, endShape) { android.graphics.Matrix() }
            val morphContainerModifier = modifier
                .size(size)
                .graphicsLayer {
                    val frameProgress = morphFromCircleProgress().coerceIn(0f, 1f)
                    val currentOpticalScale = floatLerp(
                        start = startShape.visualScale,
                        stop = endShape.visualScale,
                        fraction = frameProgress,
                    )
                    val physicsTilt = scrollPhysicsTiltProvider?.invoke() ?: 0f
                    val physicsNorm = if (abs(physicsTilt) > 0.005f) {
                        (abs(physicsTilt) / DrawerShapePhysicsDefaults.MAX_TILT_DEGREES).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    scaleX = currentOpticalScale * (1f - physicsNorm * DrawerShapePhysicsDefaults.MAX_SQUASH_X)
                    scaleY = currentOpticalScale * (1f + physicsNorm * DrawerShapePhysicsDefaults.MAX_STRETCH_Y)
                    val morphRotation = if (frameProgress >= 0.999f) {
                        0f
                    } else {
                        floatLerp(
                            start = endShape.morphRotationImpulseDegrees(),
                            stop = 0f,
                            fraction = frameProgress,
                        )
                    }
                    rotationZ = morphRotation + physicsTilt
                    shadowElevation = if (enhancedIcons && (frameProgress <= 0.001f || frameProgress >= 0.999f)) {
                        iconShadowPx
                    } else {
                        0f
                    }
                    ambientShadowColor = scrimColor.copy(alpha = 0.18f)
                    spotShadowColor = scrimColor.copy(alpha = 0.24f)
                    shape = when {
                        frameProgress <= 0.001f -> startShape.toComposeShape()
                        frameProgress >= 0.999f -> endShape.toComposeShape()
                        else -> MorphPolygonShape(
                            morph = liveMorph,
                            percentage = frameProgress,
                            reusablePath = morphClipPath,
                            reusableMatrix = morphClipMatrix,
                        )
                    }
                    clip = true
                }
                .morphingIconBevelOverlay(
                    enabled = bevelEnabled,
                    startShape = startShape,
                    endShape = endShape,
                    activeMorph = liveMorph,
                    progressProvider = morphFromCircleProgress,
                    isDarkTheme = isDarkTheme,
                    strength = bevelStrength,
                    softGlowEnabled = bevelSoftGlowEnabled,
                    baseColor = bevelBaseColor,
                    monetAccentColor = monetAccentColor,
                    isThemed = themedIconsEnabled,
                    darkBevelOpacity = darkBevelOpacity,
                    isWhiteBorder = bevelIsWhiteBorder,
                    whiteBorderGlyphColor = bevelWhiteGlyphColor,
                )
            Box(
                modifier = morphContainerModifier,
                contentAlignment = Alignment.Center,
            ) {
                if (activeDynamicType != DynamicIconType.NONE) {
                    DynamicIconLayerContent(
                        appLabel = app.label,
                        dynamicType = activeDynamicType,
                        iconSize = size,
                        themedIconsEnabled = themedIconsEnabled,
                        isDarkTheme = isDarkTheme,
                        showSeconds = showDynamicClockSeconds,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    UnclippedIconLayerStack(
                        app = app,
                        layers = unclippedLayers,
                        fallbackIcon = loaded,
                        themedIconsEnabled = themedIconsEnabled,
                        isDarkTheme = isDarkTheme,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            return
        }

        val opticalScale = if (shapeOverride != null) 1f else effectiveIconShape.visualScale
        val shadowModifier = if (enhancedIcons) {
            Modifier.shadow(
                elevation = 3.dp,
                shape = resolvedShape,
                ambientColor = scrimColor.copy(alpha = 0.18f),
                spotColor = scrimColor.copy(alpha = 0.24f),
            )
        } else {
            Modifier
        }
        val containerModifier = modifier
            .size(size)
            .graphicsLayer {
                val physicsTilt = scrollPhysicsTiltProvider?.invoke() ?: 0f
                val physicsNorm = if (abs(physicsTilt) > 0.005f) {
                    (abs(physicsTilt) / DrawerShapePhysicsDefaults.MAX_TILT_DEGREES).coerceIn(0f, 1f)
                } else {
                    0f
                }
                scaleX = opticalScale * (1f - physicsNorm * DrawerShapePhysicsDefaults.MAX_SQUASH_X)
                scaleY = opticalScale * (1f + physicsNorm * DrawerShapePhysicsDefaults.MAX_STRETCH_Y)
                rotationZ = physicsTilt
                clip = false
            }
            .then(shadowModifier)
            .clip(resolvedShape)
            .iconBevelOverlay(
                enabled = bevelEnabled,
                shape = resolvedShape,
                isDarkTheme = isDarkTheme,
                strength = bevelStrength,
                softGlowEnabled = bevelSoftGlowEnabled,
                baseColor = bevelBaseColor,
                monetAccentColor = monetAccentColor,
                isThemed = themedIconsEnabled,
                darkBevelOpacity = darkBevelOpacity,
                isWhiteBorder = bevelIsWhiteBorder,
                whiteBorderGlyphColor = bevelWhiteGlyphColor,
            )

        Box(
            modifier = containerModifier,
            contentAlignment = Alignment.Center,
        ) {
            if (activeDynamicType != DynamicIconType.NONE) {
                DynamicIconLayerContent(
                    appLabel = app.label,
                    dynamicType = activeDynamicType,
                    iconSize = size,
                    themedIconsEnabled = themedIconsEnabled,
                    isDarkTheme = isDarkTheme,
                    showSeconds = showDynamicClockSeconds,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                UnclippedIconLayerStack(
                    app = app,
                    layers = unclippedLayers,
                    fallbackIcon = loaded,
                    themedIconsEnabled = themedIconsEnabled,
                    isDarkTheme = isDarkTheme,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        return
    }

    val baseTonalContainer = MaterialTheme.colorScheme.surfaceContainerHighest
    val monetAccentColor = MaterialTheme.colorScheme.primary
    val containerColor = remember(loaded?.iconType, loaded?.averageColor, baseTonalContainer) {
        when (loaded?.iconType) {
            IconType.LEGACY_TRANSPARENT -> {
                val avg = loaded.averageColor
                if (avg != null) lerp(baseTonalContainer, avg, 0.22f) else baseTonalContainer
            }
            else -> baseTonalContainer
        }
    }

    val scrollPhysicsModifier = if (scrollPhysicsTiltProvider != null) {
        Modifier.graphicsLayer {
            val physicsTilt = scrollPhysicsTiltProvider()
            if (abs(physicsTilt) > 0.005f) {
                val physicsNorm = (abs(physicsTilt) / DrawerShapePhysicsDefaults.MAX_TILT_DEGREES).coerceIn(0f, 1f)
                rotationZ = physicsTilt
                scaleX = 1f - physicsNorm * DrawerShapePhysicsDefaults.MAX_SQUASH_X
                scaleY = 1f + physicsNorm * DrawerShapePhysicsDefaults.MAX_STRETCH_Y
            }
            clip = false
        }
    } else {
        Modifier
    }

    if (!enhancedIcons) {
        val rawBevelModifier = if (iconBevelEnabled && loaded != null) {
            Modifier
                .clip(CircleShape)
                .iconBevelOverlay(
                    enabled = true,
                    shape = CircleShape,
                    isDarkTheme = isDarkTheme,
                    strength = bevelStrength,
                    softGlowEnabled = bevelSoftGlowEnabled,
                    baseColor = loaded.dominantColor,
                    monetAccentColor = monetAccentColor,
                    isThemed = themedIconsEnabled,
                    darkBevelOpacity = darkBevelOpacity,
                    isWhiteBorder = !themedIconsEnabled && loaded.isWhiteBorder,
                    whiteBorderGlyphColor = if (!themedIconsEnabled && loaded.isWhiteBorder) {
                        loaded.whiteBorderGlyphColor
                    } else {
                        null
                    },
                )
        } else {
            Modifier
        }
        Box(
            modifier = modifier
                .size(size)
                .then(scrollPhysicsModifier)
                .then(rawBevelModifier),
            contentAlignment = Alignment.Center,
        ) {
            if (loaded != null) {
                Image(
                    bitmap = loaded.bitmap,
                    contentDescription = stringResource(R.string.cd_app_icon, app.label),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize(0.76f)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f)),
                )
            }
        }
        return
    }

    val scrimColor = MaterialTheme.colorScheme.scrim
    val needsContainerBackdrop = loaded == null || loaded.iconType == IconType.LEGACY_TRANSPARENT

    Box(
        modifier = modifier
            .size(size)
            .then(scrollPhysicsModifier)
            .shadow(
                elevation = 3.dp,
                shape = CircleShape,
                ambientColor = scrimColor.copy(alpha = 0.18f),
                spotColor = scrimColor.copy(alpha = 0.24f),
            )
            .clip(CircleShape)
            .then(
                if (needsContainerBackdrop) {
                    Modifier.background(containerColor)
                } else {
                    Modifier
                }
            )
            .iconBevelOverlay(
                enabled = iconBevelEnabled && loaded != null,
                shape = CircleShape,
                isDarkTheme = isDarkTheme,
                strength = bevelStrength,
                softGlowEnabled = bevelSoftGlowEnabled,
                baseColor = loaded?.dominantColor,
                monetAccentColor = monetAccentColor,
                isThemed = themedIconsEnabled,
                darkBevelOpacity = darkBevelOpacity,
                isWhiteBorder = !themedIconsEnabled && (loaded?.isWhiteBorder == true),
                whiteBorderGlyphColor = if (!themedIconsEnabled && loaded?.isWhiteBorder == true) {
                    loaded.whiteBorderGlyphColor
                } else {
                    null
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (loaded != null) {
            when (loaded.iconType) {
                IconType.ADAPTIVE -> {
                    Image(
                        bitmap = loaded.bitmap,
                        contentDescription = stringResource(R.string.cd_app_icon, app.label),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.03f
                                scaleY = 1.03f
                            }
                            .clip(CircleShape),
                    )
                }

                IconType.LEGACY_SOLID -> {
                    Image(
                        bitmap = loaded.bitmap,
                        contentDescription = stringResource(R.string.cd_app_icon, app.label),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = LEGACY_SOLID_BLEED_SCALE
                                scaleY = LEGACY_SOLID_BLEED_SCALE
                            }
                            .clip(CircleShape),
                    )
                }

                IconType.LEGACY_TRANSPARENT -> {
                    Image(
                        bitmap = loaded.bitmap,
                        contentDescription = stringResource(R.string.cd_app_icon, app.label),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(LEGACY_TRANSPARENT_ICON_FRACTION),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppGridItem(
    app: AppInfo,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 60.dp,
    showLabel: Boolean = true,
    labelColor: Color = MaterialTheme.colorScheme.onSurface,
    useWallpaperTextShadow: Boolean = false,
    verticalPadding: Dp = 2.dp,
    labelSpacing: Dp = IconLabelTokens.ICON_TO_LABEL_SPACING,
    labelStyle: TextStyle = IconLabelTokens.HOME_4X6_STYLE,
    isDraggedSource: Boolean = false,
    isDropTargetHighlighted: Boolean = false,
    requireDragMovement: Boolean = false,
    rootCoordinates: (() -> LayoutCoordinates?)? = null,
    onDragStart: ((Offset) -> Unit)? = null,
    onDragStartWithIconPos: ((fingerPos: Offset, iconTopLeft: Offset?) -> Unit)? = null,
    onIconPositioned: ((Offset) -> Unit)? = null,
    onShowContextMenu: ((Rect) -> Unit)? = null,
    onDismissContextMenu: (() -> Unit)? = null,
    morphFromCircleProgress: (() -> Float)? = null,
    scrollPhysicsTiltProvider: (() -> Float)? = null,
    showDynamicClockSeconds: Boolean = true,
    iconTestTag: String = "grid_icon_${app.packageName}",
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val itemCoordsHolder = remember { CoordsHolder() }
    val iconCoordsHolder = remember { CoordsHolder() }

    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragStartWithIconPos by rememberUpdatedState(onDragStartWithIconPos)
    val currentOnIconPositioned by rememberUpdatedState(onIconPositioned)
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    val currentRootCoordinates by rememberUpdatedState(rootCoordinates)
    val currentOnShowContextMenu by rememberUpdatedState(onShowContextMenu)
    val currentOnDismissContextMenu by rememberUpdatedState(onDismissContextMenu)

    val hasDragHandler = onDragStart != null || onDragStartWithIconPos != null
    val interactionModifier = when {
        onShowContextMenu != null && hasDragHandler -> {
            // Single atomic gesture handler (shared by Home grid and App Drawer):
            // - Quick tap (< longPressTimeout): launches app
            // - Move > touchSlop (local or root) or consumed before longPressTimeout: cancels cleanly so
            //   LazyVerticalGrid scroll / AppDrawer swipe / HorizontalPager always win
            // - Stationary >= longPressTimeout (460ms+ / system longPressTimeoutMillis): opens Context Menu
            // - Post-menu: consumes pointer on PointerEventPass.Initial so parents cannot steal it;
            //   moving > ~10.dp (or touchSlop) immediately dismisses the menu and hands off straight into Drag & Drop
            val homeInteractionSource = remember { MutableInteractionSource() }
            Modifier
                .indication(homeInteractionSource, ripple())
                .semantics {
                    role = Role.Button
                    onClick(label = app.label) {
                        RepixelHaptics.performAppLaunch(view, haptic)
                        currentOnClick()
                        true
                    }
                }
                .pointerInput(app.componentKey) {
                    val touchSlop = viewConfiguration.touchSlop
                    val longPressTimeoutMs = maxOf(
                        viewConfiguration.longPressTimeoutMillis,
                        LONG_PRESS_MENU_TIMEOUT_MS,
                    )
                    val dragStartThresholdPx = minOf(
                        touchSlop,
                        CONTEXT_MENU_TO_DRAG_THRESHOLD_DP.toPx(),
                    ).coerceAtLeast(6.dp.toPx())

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (down.isConsumed) {
                            return@awaitEachGesture
                        }
                        val downPosition = down.position
                        val downRootPosition = itemCoordsHolder.coords?.relativeOffsetTo(
                            currentRootCoordinates?.invoke(),
                            downPosition,
                        )
                        val press = PressInteraction.Press(downPosition)
                        var pressEmitted = false
                        if (!requireDragMovement) {
                            homeInteractionSource.tryEmit(press)
                            pressEmitted = true
                        }

                        var liftedWithinTimeout = false
                        var movedOrCancelledEarly = false
                        var lastLocalPosition = downPosition

                        val tapDelayMs = if (requireDragMovement) minOf(100L, longPressTimeoutMs) else 0L
                        val phases = if (tapDelayMs > 0L) 2 else 1
                        var earlyOutcome: Boolean? = null
                        for (phase in 0 until phases) {
                            if (phase == 1 && !pressEmitted) {
                                homeInteractionSource.tryEmit(press)
                                pressEmitted = true
                            }
                            val windowMs = when {
                                tapDelayMs <= 0L -> longPressTimeoutMs
                                phase == 0 -> tapDelayMs
                                else -> longPressTimeoutMs - tapDelayMs
                            }
                            if (windowMs <= 0L) continue
                            earlyOutcome = withTimeoutOrNull(windowMs) {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                    if (change == null || change.isConsumed || event.changes.count { it.pressed } > 1) {
                                        movedOrCancelledEarly = true
                                        return@withTimeoutOrNull true
                                    }
                                    if (!change.pressed) {
                                        liftedWithinTimeout = true
                                        return@withTimeoutOrNull true
                                    }
                                    lastLocalPosition = change.position
                                    val localDistance = (change.position - downPosition).getDistance()
                                    if (localDistance >= touchSlop) {
                                        movedOrCancelledEarly = true
                                        return@withTimeoutOrNull true
                                    }
                                    val currentRootPos = itemCoordsHolder.coords?.relativeOffsetTo(
                                        currentRootCoordinates?.invoke(),
                                        change.position,
                                    )
                                    val rootDistance = if (downRootPosition != null && currentRootPos != null) {
                                        (currentRootPos - downRootPosition).getDistance()
                                    } else {
                                        0f
                                    }
                                    if (rootDistance >= touchSlop) {
                                        movedOrCancelledEarly = true
                                        return@withTimeoutOrNull true
                                    }
                                }
                                @Suppress("UNREACHABLE_CODE")
                                true
                            }
                            if (earlyOutcome == true) break
                        }

                        if (earlyOutcome == true) {
                            if (liftedWithinTimeout && !movedOrCancelledEarly) {
                                if (!pressEmitted) {
                                    homeInteractionSource.tryEmit(press)
                                }
                                homeInteractionSource.tryEmit(PressInteraction.Release(press))
                                RepixelHaptics.performAppLaunch(view, haptic)
                                currentOnClick()
                            } else if (pressEmitted) {
                                homeInteractionSource.tryEmit(PressInteraction.Cancel(press))
                            }
                            return@awaitEachGesture
                        }

                        // Guard against an underlying scroll/fling coasting the item past touchSlop
                        // while the finger rested on screen before the long-press timeout fired.
                        val settledRootPos = itemCoordsHolder.coords?.relativeOffsetTo(
                            currentRootCoordinates?.invoke(),
                            lastLocalPosition,
                        )
                        if (downRootPosition != null &&
                            settledRootPos != null &&
                            (settledRootPos - downRootPosition).getDistance() >= touchSlop
                        ) {
                            if (pressEmitted) {
                                homeInteractionSource.tryEmit(PressInteraction.Cancel(press))
                            }
                            return@awaitEachGesture
                        }

                        if (pressEmitted) {
                            homeInteractionSource.tryEmit(PressInteraction.Cancel(press))
                        }
                        RepixelHaptics.performLongPress(view, haptic)
                        val anchorBounds = itemCoordsHolder.coords?.relativeBoundsTo(currentRootCoordinates?.invoke())
                            ?: Rect.Zero
                        currentOnShowContextMenu?.invoke(anchorBounds)

                        val postMenuAnchorLocal = lastLocalPosition
                        val postMenuAnchorRoot = settledRootPos

                        // Lock this pointer on Initial pass so LazyVerticalGrid / AppDrawerOverlay /
                        // HorizontalPager never steal movement after the context menu opens.
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) {
                                change?.consume()
                                break
                            }
                            change.consume()

                            val localMoved = (change.position - postMenuAnchorLocal).getDistance()
                            val currentRootPos = itemCoordsHolder.coords?.relativeOffsetTo(
                                currentRootCoordinates?.invoke(),
                                change.position,
                            )
                            val rootMoved = if (postMenuAnchorRoot != null && currentRootPos != null) {
                                (currentRootPos - postMenuAnchorRoot).getDistance()
                            } else {
                                0f
                            }

                            if (maxOf(localMoved, rootMoved) > dragStartThresholdPx) {
                                currentOnDismissContextMenu?.invoke()
                                val rootOffset = currentRootPos ?: change.position
                                val iconTopLeft = iconCoordsHolder.coords?.relativeOffsetTo(
                                    currentRootCoordinates?.invoke(),
                                    Offset.Zero,
                                )
                                currentOnDragStartWithIconPos?.invoke(rootOffset, iconTopLeft)
                                    ?: currentOnDragStart?.invoke(rootOffset)
                                break
                            }
                        }
                    }
                }
        }

        hasDragHandler -> {
            Modifier
                .pointerInput(app.componentKey, requireDragMovement) {
                    var started = false
                    var accumulated = Offset.Zero
                    detectDragGesturesAfterLongPress(
                        onDragStart = { localOffset ->
                            started = false
                            accumulated = Offset.Zero
                            RepixelHaptics.performLongPress(view, haptic)
                            if (!requireDragMovement) {
                                started = true
                                val rootOffset = itemCoordsHolder.coords?.relativeOffsetTo(
                                    currentRootCoordinates?.invoke(),
                                    localOffset,
                                ) ?: localOffset
                                val iconTopLeft = iconCoordsHolder.coords?.relativeOffsetTo(
                                    currentRootCoordinates?.invoke(),
                                    Offset.Zero,
                                )
                                currentOnDragStartWithIconPos?.invoke(rootOffset, iconTopLeft)
                                    ?: currentOnDragStart?.invoke(rootOffset)
                            }
                        },
                        onDragEnd = {
                            if (requireDragMovement && !started) {
                                currentOnLongClick()
                            }
                            started = false
                            accumulated = Offset.Zero
                        },
                        onDragCancel = {
                            started = false
                            accumulated = Offset.Zero
                        },
                        onDrag = { change, dragAmount ->
                            if (requireDragMovement && !started) {
                                accumulated += dragAmount
                                if (accumulated.getDistance() > 3f) {
                                    started = true
                                    change.consume()
                                    val rootOffset = itemCoordsHolder.coords?.relativeOffsetTo(
                                        currentRootCoordinates?.invoke(),
                                        change.position,
                                    ) ?: change.position
                                    val iconTopLeft = iconCoordsHolder.coords?.relativeOffsetTo(
                                        currentRootCoordinates?.invoke(),
                                        Offset.Zero,
                                    )
                                    currentOnDragStartWithIconPos?.invoke(rootOffset, iconTopLeft)
                                        ?: currentOnDragStart?.invoke(rootOffset)
                                }
                            } else if (started) {
                                change.consume()
                            }
                        },
                    )
                }
                .clickable(
                    onClickLabel = app.label,
                    role = Role.Button,
                    onClick = {
                        RepixelHaptics.performAppLaunch(view, haptic)
                        onClick()
                    },
                )
        }

        else -> {
            Modifier.combinedClickable(
                onClickLabel = app.label,
                role = Role.Button,
                onClick = {
                    RepixelHaptics.performAppLaunch(view, haptic)
                    onClick()
                },
                onLongClick = {
                    RepixelHaptics.performLongPress(view, haptic)
                    onLongClick()
                },
            )
        }
    }

    val highlightBackground = if (isDropTargetHighlighted) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    } else {
        Color.Transparent
    }
    val highlightModifier = if (isDropTargetHighlighted) {
        Modifier.border(
            width = 1.5.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
            shape = RoundedCornerShape(22.dp),
        )
    } else {
        Modifier
    }

    val itemPositionedModifier = if (onIconPositioned != null) {
        Modifier.onGloballyPositioned { itemCoordsHolder.coords = it }
    } else {
        Modifier.onPlaced { itemCoordsHolder.coords = it }
    }
    val iconPositionedModifier = when {
        onIconPositioned != null -> Modifier.onGloballyPositioned { coords ->
            iconCoordsHolder.coords = coords
            val iconTopLeft = coords.relativeOffsetTo(currentRootCoordinates?.invoke(), Offset.Zero)
            currentOnIconPositioned?.invoke(iconTopLeft)
        }
        onDragStartWithIconPos != null -> Modifier.onPlaced { coords ->
            iconCoordsHolder.coords = coords
        }
        else -> Modifier
    }
    Column(
        modifier = modifier
            .then(itemPositionedModifier)
            .clip(RoundedCornerShape(22.dp))
            .background(highlightBackground)
            .then(highlightModifier)
            .then(interactionModifier)
            .alpha(if (isDraggedSource) 0.18f else 1f)
            .padding(vertical = verticalPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AppIconGraphic(
            app = app,
            loadIcon = loadIcon,
            getCachedIcon = getCachedIcon,
            size = iconSize,
            showDynamicClockSeconds = showDynamicClockSeconds,
            morphFromCircleProgress = morphFromCircleProgress,
            scrollPhysicsTiltProvider = scrollPhysicsTiltProvider,
            modifier = Modifier
                .then(iconPositionedModifier)
                .testTag(iconTestTag),
        )
        if (showLabel) {
            Spacer(modifier = Modifier.height(labelSpacing))
            Text(
                text = app.label,
                style = labelStyle,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
fun DockBar(
    dockSlots: List<AppInfo?>,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    onAppClick: (AppInfo) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 60.dp,
    horizontalIconSpacing: Dp = 16.dp,
    dockPadding: Dp = DOCK_PILL_UNIFORM_PADDING,
    showDockBackground: Boolean = true,
    isDragging: Boolean = false,
    isInteractionEnabled: Boolean = true,
    overviewProgress: Float = 0f,
    draggedSlotIndex: Int? = null,
    highlightedSlotIndex: Int? = null,
    rootCoordinates: (() -> LayoutCoordinates?)? = null,
    onRegisterDockBounds: ((Rect) -> Unit)? = null,
    onRegisterSlotBounds: ((Int, Rect) -> Unit)? = null,
    onStartSlotDrag: ((Int, AppInfo, Offset) -> Unit)? = null,
    onShowSlotContextMenu: ((Int, AppInfo, Rect) -> Unit)? = null,
    onDismissContextMenu: (() -> Unit)? = null,
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val normalizedSlots = remember(dockSlots) {
        List(4) { idx -> dockSlots.getOrNull(idx) }
    }
    val hasAnyApp = normalizedSlots.any { it != null }
    val currentRootCoordinates by rememberUpdatedState(rootCoordinates)
    val currentOnStartSlotDrag by rememberUpdatedState(onStartSlotDrag)
    val currentOnShowSlotContextMenu by rememberUpdatedState(onShowSlotContextMenu)
    val currentOnDismissContextMenu by rememberUpdatedState(onDismissContextMenu)
    val currentOnAppClick by rememberUpdatedState(onAppClick)

    val showSolidPill = showDockBackground || (isDragging && !hasAnyApp)
    val useBlurredSurfaces = LocalUseBlurredSurfaces.current
    val debugFlags = LocalDebugFlags.current
    val dockSurfaceAlpha = FrostedGlassTokens.resolveBlurredSurfaceTintAlpha(
        configuredSurfaceOpacity = debugFlags.optimizedDrawerOpacity,
        useBlurredSurfaces = useBlurredSurfaces,
    )
    val blurredWallpaper = if (useBlurredSurfaces) LocalBlurredWallpaper.current else null
    val rootLayoutSize = LocalRootLayoutSize.current
    val fallbackTintColor = MaterialTheme.colorScheme.surfaceContainerHighest
    var dockBoundsInRoot by remember { mutableStateOf<Rect?>(null) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                val bounds = coords.relativeBoundsTo(currentRootCoordinates?.invoke())
                if (dockBoundsInRoot != bounds) {
                    dockBoundsInRoot = bounds
                }
                onRegisterDockBounds?.invoke(bounds)
            }
            .clip(CircleShape)
            .mutedShapeWash(overviewProgress = overviewProgress, shape = CircleShape)
            .testTag("dock_container"),
        shape = CircleShape,
        color = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = null,
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            FrostedWallpaperGlassBackdrop(
                enabled = showSolidPill,
                useBlurLayer = useBlurredSurfaces,
                blurredWallpaper = blurredWallpaper,
                boundsInRoot = dockBoundsInRoot,
                rootSize = rootLayoutSize,
                tintColor = fallbackTintColor,
                tintAlphaWhenBlurred = dockSurfaceAlpha,
                tintAlphaFallback = dockSurfaceAlpha,
                blurRadius = if (showSolidPill && useBlurredSurfaces) FrostedGlassTokens.HOME_SURFACE_BLUR_RADIUS else 0.dp,
                modifier = Modifier.matchParentSize(),
            )
            if (!hasAnyApp && !isDragging) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.dock_empty_hint),
                    style = MaterialTheme.typography.bodySmall.copy(
                        shadow = Shadow(
                            color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f),
                            offset = Offset(0f, 1.5f),
                            blurRadius = 4f,
                        ),
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(dockPadding),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                normalizedSlots.forEachIndexed { index, app ->
                    val slotCoordsHolder = remember(index) { CoordsHolder() }
                    val isHighlighted = isDragging && highlightedSlotIndex == index
                    val isDragged = isDragging && draggedSlotIndex == index

                    val slotBg = if (isHighlighted) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    } else {
                        Color.Transparent
                    }
                    val slotBorder = if (isHighlighted) {
                        Modifier.border(
                            width = 1.5.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                            shape = CircleShape,
                        )
                    } else {
                        Modifier
                    }

                    val slotInteraction = if (!isInteractionEnabled) {
                        Modifier
                    } else if (app != null && onShowSlotContextMenu != null && onStartSlotDrag != null) {
                        val slotInteractionSource = remember(index, app.componentKey) {
                            MutableInteractionSource()
                        }
                        Modifier
                            .indication(slotInteractionSource, ripple(bounded = false))
                            .semantics {
                                role = Role.Button
                                onClick(label = app.label) {
                                    RepixelHaptics.performAppLaunch(view, haptic)
                                    currentOnAppClick(app)
                                    true
                                }
                            }
                            .pointerInput(app.componentKey, index) {
                                val touchSlop = viewConfiguration.touchSlop
                                val longPressTimeoutMs = maxOf(
                                    viewConfiguration.longPressTimeoutMillis,
                                    LONG_PRESS_MENU_TIMEOUT_MS,
                                )
                                val dragStartThresholdPx = minOf(
                                    touchSlop,
                                    CONTEXT_MENU_TO_DRAG_THRESHOLD_DP.toPx(),
                                ).coerceAtLeast(6.dp.toPx())

                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    if (down.isConsumed) {
                                        return@awaitEachGesture
                                    }
                                    val downPosition = down.position
                                    val press = PressInteraction.Press(downPosition)
                                    slotInteractionSource.tryEmit(press)

                                    var liftedWithinTimeout = false
                                    var movedOrCancelledEarly = false
                                    var lastLocalPosition = downPosition

                                    val earlyOutcome = withTimeoutOrNull(longPressTimeoutMs) {
                                        while (true) {
                                            val event = awaitPointerEvent(PointerEventPass.Main)
                                            val change = event.changes.firstOrNull { it.id == down.id }
                                                ?: event.changes.firstOrNull()
                                            if (change == null || change.isConsumed || event.changes.count { it.pressed } > 1) {
                                                movedOrCancelledEarly = true
                                                return@withTimeoutOrNull true
                                            }
                                            if (!change.pressed) {
                                                liftedWithinTimeout = true
                                                return@withTimeoutOrNull true
                                            }
                                            lastLocalPosition = change.position
                                            if ((change.position - downPosition).getDistance() >= touchSlop) {
                                                movedOrCancelledEarly = true
                                                return@withTimeoutOrNull true
                                            }
                                        }
                                        @Suppress("UNREACHABLE_CODE")
                                        true
                                    }

                                    if (earlyOutcome == true) {
                                        if (liftedWithinTimeout && !movedOrCancelledEarly) {
                                            slotInteractionSource.tryEmit(PressInteraction.Release(press))
                                            RepixelHaptics.performAppLaunch(view, haptic)
                                            currentOnAppClick(app)
                                        } else {
                                            slotInteractionSource.tryEmit(PressInteraction.Cancel(press))
                                        }
                                        return@awaitEachGesture
                                    }

                                    slotInteractionSource.tryEmit(PressInteraction.Cancel(press))
                                    RepixelHaptics.performLongPress(view, haptic)
                                    val anchorBounds = slotCoordsHolder.coords?.relativeBoundsTo(
                                        currentRootCoordinates?.invoke(),
                                    ) ?: Rect.Zero
                                    currentOnShowSlotContextMenu?.invoke(index, app, anchorBounds)

                                    val postMenuAnchorLocal = lastLocalPosition
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                            ?: event.changes.firstOrNull()
                                        if (change == null || !change.pressed) {
                                            change?.consume()
                                            break
                                        }
                                        change.consume()
                                        if ((change.position - postMenuAnchorLocal).getDistance() > dragStartThresholdPx) {
                                            currentOnDismissContextMenu?.invoke()
                                            val rootOffset = slotCoordsHolder.coords?.relativeOffsetTo(
                                                currentRootCoordinates?.invoke(),
                                                change.position,
                                            ) ?: change.position
                                            currentOnStartSlotDrag?.invoke(index, app, rootOffset)
                                            break
                                        }
                                    }
                                }
                            }
                    } else if (app != null && onStartSlotDrag != null) {
                        Modifier
                            .pointerInput(app.componentKey, index) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { localOffset ->
                                        RepixelHaptics.performLongPress(view, haptic)
                                        val rootOffset = slotCoordsHolder.coords?.relativeOffsetTo(
                                            currentRootCoordinates?.invoke(),
                                            localOffset,
                                        ) ?: localOffset
                                        currentOnStartSlotDrag?.invoke(index, app, rootOffset)
                                    },
                                    onDrag = { change, _ -> change.consume() },
                                )
                            }
                            .clickable(
                                onClickLabel = app.label,
                                role = Role.Button,
                                onClick = {
                                    RepixelHaptics.performAppLaunch(view, haptic)
                                    onAppClick(app)
                                },
                            )
                    } else if (app != null) {
                        Modifier.combinedClickable(
                            onClickLabel = app.label,
                            role = Role.Button,
                            onClick = {
                                RepixelHaptics.performAppLaunch(view, haptic)
                                onAppClick(app)
                            },
                            onLongClick = {
                                RepixelHaptics.performLongPress(view, haptic)
                                onAppLongClick(app)
                            },
                        )
                    } else {
                        Modifier
                    }

                    Box(
                        modifier = Modifier
                            .size(iconSize)
                            .graphicsLayer { clip = false }
                            .onGloballyPositioned { coords ->
                                slotCoordsHolder.coords = coords
                                onRegisterSlotBounds?.invoke(
                                    index,
                                    coords.relativeBoundsTo(currentRootCoordinates?.invoke()),
                                )
                            }
                            .background(slotBg, CircleShape)
                            .then(slotBorder)
                            .then(slotInteraction)
                            .testTag("dock_slot_$index"),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (app != null) {
                            key(app.componentKey) {
                                val isDockEdge = isDockEdgeIndex(
                                    index = index,
                                    slotCount = normalizedSlots.size,
                                )
                                AppIconGraphic(
                                    app = app,
                                    loadIcon = loadIcon,
                                    getCachedIcon = getCachedIcon,
                                    size = iconSize,
                                    restrictDockEdgeShapes = showDockBackground && isDockEdge,
                                    modifier = Modifier
                                        .alpha(if (isDragged) 0.18f else 1f)
                                        .testTag("dock_icon_${app.packageName}"),
                                )
                            }
                        } else if (isDragging) {
                            Box(
                                modifier = Modifier
                                    .size(iconSize)
                                    .clip(CircleShape)
                                    .background(
                                        MaterialTheme.colorScheme.surfaceContainerHighest.copy(
                                            alpha = if (isHighlighted) 0.78f else 0.48f
                                        )
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                                        shape = CircleShape,
                                    ),
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

internal fun resolveContrastingSearchContentColor(
    backgroundColor: Color,
    preferredColor: Color,
    minContrastRatio: Float = 4.5f,
    lightFallback: Color = Color(0xFFF2F0EC),
    darkFallback: Color = Color(0xFF1B1B1F),
): Color {
    fun contrastRatio(a: Color, b: Color): Float {
        val la = a.luminance()
        val lb = b.luminance()
        val lighter = maxOf(la, lb)
        val darker = minOf(la, lb)
        return (lighter + 0.05f) / (darker + 0.05f)
    }
    if (preferredColor != Color.Unspecified &&
        contrastRatio(preferredColor, backgroundColor) >= minContrastRatio
    ) {
        return preferredColor
    }
    val lightContrast = contrastRatio(lightFallback, backgroundColor)
    val darkContrast = contrastRatio(darkFallback, backgroundColor)
    return if (lightContrast >= darkContrast) lightFallback else darkFallback
}

/**
 * UI-layer experimental toggle for Searchbarv2 (Material 3 Expressive outer-pill container).
 * Persisted directly in SharedPreferences so ViewModels and repositories stay untouched.
 */
object ExperimentalSearchBarV2State {
    private const val PREFS_NAME = "repixel_ui_shape_prefs"
    private const val KEY_SEARCH_BAR_V2 = "debug_experimental_search_bar_v2"

    private var initialized = false
    var isEnabled by mutableStateOf(false)
        private set

    fun ensureLoaded(context: Context) {
        if (initialized) return
        initialized = true
        isEnabled = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SEARCH_BAR_V2, false)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        if (isEnabled == enabled) return
        isEnabled = enabled
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SEARCH_BAR_V2, enabled)
            .apply()
    }

    internal fun resetForTest(enabled: Boolean = false) {
        initialized = true
        isEnabled = enabled
    }
}

enum class SearchBarTextState {
    SOLID,
    HINT,
}

internal const val SEARCH_BAR_TEXT_TRANSITION_DURATION_MS = 220
internal const val SEARCH_BAR_SOLID_TEXT_ALPHA = 1.0f
internal const val SEARCH_BAR_HINT_TEXT_ALPHA = 0.55f

internal fun resolveSearchBarTextState(
    isDrawerOpen: Boolean,
    isSearchFocused: Boolean,
    requestSearchFocus: Boolean,
): SearchBarTextState {
    return if (isSearchFocused || (isDrawerOpen && requestSearchFocus)) {
        SearchBarTextState.HINT
    } else {
        SearchBarTextState.SOLID
    }
}

internal fun resolveSearchBarTextHorizontalBias(hintProgress: Float): Float {
    return floatLerp(0f, -1f, hintProgress.coerceIn(0f, 1f))
}

internal fun resolveSearchBarTextAlpha(hintProgress: Float): Float {
    return floatLerp(
        SEARCH_BAR_SOLID_TEXT_ALPHA,
        SEARCH_BAR_HINT_TEXT_ALPHA,
        hintProgress.coerceIn(0f, 1f),
    )
}

internal fun resolveSearchBarTextColor(
    solidColor: Color,
    hintColor: Color,
    pressedColor: Color,
    isPressedOnHome: Boolean,
    hintProgress: Float,
): Color {
    if (isPressedOnHome) return pressedColor
    return lerp(solidColor, hintColor, hintProgress.coerceIn(0f, 1f))
}

@Composable
fun UnifiedSearchBar(
    isDrawerOpen: Boolean,
    searchQuery: String,
    requestSearchFocus: Boolean,
    searchSpherePosition: SearchSpherePosition = SearchSpherePosition.LEFT,
    isDragging: Boolean = false,
    isInteractionEnabled: Boolean = true,
    overviewProgress: Float = 0f,
    drawerProgress: () -> Float = { 0f },
    onSearchFocusHandled: () -> Unit,
    onSearchFocusChanged: (Boolean) -> Unit = {},
    onWebSearchClick: (() -> Unit)? = null,
    onOpenDrawerAndFocusSearch: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onSubmitTopSearchMatch: () -> Unit,
    onCloseDrawer: () -> Unit,
    onPillPositioned: (LayoutCoordinates) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    ExperimentalSearchBarV2State.ensureLoaded(context)
    val useSearchBarV2 = ExperimentalSearchBarV2State.isEnabled
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    var isSearchFocused by remember { mutableStateOf(false) }
    var pendingFocusFromTap by remember { mutableStateOf(false) }
    val currentOnSearchFocusChanged by rememberUpdatedState(onSearchFocusChanged)
    LaunchedEffect(isDrawerOpen) {
        if (!isDrawerOpen) {
            isSearchFocused = false
            pendingFocusFromTap = false
            currentOnSearchFocusChanged(false)
        }
    }
    val searchBarTextState = resolveSearchBarTextState(
        isDrawerOpen = isDrawerOpen,
        isSearchFocused = isSearchFocused,
        requestSearchFocus = requestSearchFocus || pendingFocusFromTap,
    )
    val hintTransitionProgress by animateFloatAsState(
        targetValue = if (searchBarTextState == SearchBarTextState.HINT) 1f else 0f,
        animationSpec = tween(
            durationMillis = SEARCH_BAR_TEXT_TRANSITION_DURATION_MS,
            easing = FastOutSlowInEasing,
        ),
        label = "search_bar_text_hint_progress",
    )
    val horizontalBias = resolveSearchBarTextHorizontalBias(hintTransitionProgress)
    val placeholderAlpha = resolveSearchBarTextAlpha(hintTransitionProgress)

    val webInteraction = remember { MutableInteractionSource() }
    val isWebPressed by webInteraction.collectIsPressedAsState()
    val webScale by animateFloatAsState(
        targetValue = if (isWebPressed) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "web_search_scale",
    )

    val pillInteraction = remember { MutableInteractionSource() }
    val isPillPressed by pillInteraction.collectIsPressedAsState()
    val pillScale by animateFloatAsState(
        targetValue = if (isPillPressed) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "search_pill_scale",
    )

    val dragAlpha by animateFloatAsState(
        targetValue = if (isDragging) 0.4f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "search_bar_drag_alpha",
    )

    LaunchedEffect(isDrawerOpen, requestSearchFocus) {
        if (isDrawerOpen && requestSearchFocus) {
            pendingFocusFromTap = !isDragging
            focusRequester.requestFocus()
            keyboardController?.show()
            onSearchFocusHandled()
        }
    }

    val webSearchCd = stringResource(R.string.cd_web_search)
    val openDrawerCd = stringResource(R.string.cd_open_app_drawer)
    val useBlurredSurfaces = LocalUseBlurredSurfaces.current
    val debugFlags = LocalDebugFlags.current
    val searchSurfaceAlpha = FrostedGlassTokens.resolveBlurredSurfaceTintAlpha(
        configuredSurfaceOpacity = debugFlags.optimizedDrawerOpacity,
        useBlurredSurfaces = useBlurredSurfaces,
    )
    val blurredWallpaper = if (useBlurredSurfaces) LocalBlurredWallpaper.current else null
    val rootLayoutSize = LocalRootLayoutSize.current
    val pixelPalette = LocalPixelPalette.current
    val webSphereTintColor = pixelPalette.searchBarBg
    val webSphereContentColor = pixelPalette.searchBarContent
    val webSpherePressedColor = MaterialTheme.colorScheme.primaryContainer
    val webSpherePressedContentColor = MaterialTheme.colorScheme.onPrimaryContainer

    val searchPillTintColor = pixelPalette.searchBarBg
    val searchPillInputColor = pixelPalette.searchBarContent
    val searchPillHintColor = if (pixelPalette.isSystemPaletteActive) {
        pixelPalette.searchBarContent
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val searchPillPressedColor = MaterialTheme.colorScheme.primaryContainer
    val searchPillPressedContentColor = MaterialTheme.colorScheme.onPrimaryContainer
    val searchCursorColor = if (pixelPalette.isSystemPaletteActive) {
        pixelPalette.searchBarContent
    } else {
        MaterialTheme.colorScheme.primary
    }
    val homeBlurTintAlpha = searchSurfaceAlpha
    val homeFallbackTintAlpha = searchSurfaceAlpha
    val expandedBlurTintAlpha = searchSurfaceAlpha
    val expandedFallbackTintAlpha = searchSurfaceAlpha
    val activeBarBlurRadius = if (useBlurredSurfaces) FrostedGlassTokens.HOME_SURFACE_BLUR_RADIUS else 0.dp
    val searchSurfaceProgress: () -> Float = {
        val live = drawerProgress().coerceIn(0f, 1f)
        if (isDrawerOpen && live <= 0.001f) 1f else live
    }

    var sphereBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
    var pillBoundsInRoot by remember { mutableStateOf<Rect?>(null) }

    val renderWebSearchSphere: @Composable () -> Unit = {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(60.dp)
                .onGloballyPositioned { coords ->
                    val bounds = coords.boundsInRoot()
                    if (sphereBoundsInRoot != bounds) {
                        sphereBoundsInRoot = bounds
                    }
                }
                .graphicsLayer {
                    scaleX = webScale
                    scaleY = webScale
                }
                .clip(CircleShape)
                .mutedShapeWash(overviewProgress = overviewProgress, shape = CircleShape)
                .clickable(
                    enabled = !isDragging && isInteractionEnabled,
                    interactionSource = webInteraction,
                    indication = ripple(),
                    role = Role.Button,
                    onClick = {
                        RepixelHaptics.performSubtleTick(view, haptic)
                        if (onWebSearchClick != null) {
                            onWebSearchClick()
                        } else {
                            launchGoogleWebSearch(context)
                        }
                    },
                )
                .semantics { contentDescription = webSearchCd }
                .testTag("web_search_circle_button"),
        ) {
            FrostedWallpaperGlassBackdrop(
                enabled = true,
                useBlurLayer = useBlurredSurfaces,
                blurredWallpaper = blurredWallpaper,
                boundsInRoot = sphereBoundsInRoot,
                rootSize = rootLayoutSize,
                tintColor = webSphereTintColor,
                tintAlphaWhenBlurred = homeBlurTintAlpha,
                tintAlphaFallback = homeFallbackTintAlpha,
                expandedTintColor = webSphereTintColor,
                expandedTintAlphaWhenBlurred = expandedBlurTintAlpha,
                expandedTintAlphaFallback = expandedFallbackTintAlpha,
                surfaceProgress = searchSurfaceProgress,
                isPressed = isWebPressed,
                pressedColor = webSpherePressedColor,
                blurRadius = activeBarBlurRadius,
                modifier = Modifier.matchParentSize(),
            )
            Icon(
                painter = painterResource(R.drawable.ic_google_g),
                contentDescription = "Google",
                tint = if (isWebPressed) {
                    webSpherePressedContentColor
                } else {
                    webSphereContentColor
                },
                modifier = Modifier
                    .size(28.dp)
                    .testTag("web_search_google_g_icon"),
            )
        }
    }

    val renderSearchPill: @Composable (Modifier) -> Unit = { pillModifier ->
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = pillModifier
                .height(60.dp)
                .onGloballyPositioned { coords ->
                    val bounds = coords.boundsInRoot()
                    if (pillBoundsInRoot != bounds) {
                        pillBoundsInRoot = bounds
                    }
                    onPillPositioned(coords)
                }
                .graphicsLayer {
                    val activeScale = if (isDrawerOpen) 1f else pillScale
                    scaleX = activeScale
                    scaleY = activeScale
                }
                .clip(CircleShape)
                .mutedShapeWash(overviewProgress = overviewProgress, shape = CircleShape)
                .then(
                    if (!isDrawerOpen) {
                        Modifier
                            .clickable(
                                enabled = !isDragging && isInteractionEnabled,
                                interactionSource = pillInteraction,
                                indication = ripple(),
                                role = Role.Button,
                                onClick = {
                                    RepixelHaptics.performSubtleTick(view, haptic)
                                    onOpenDrawerAndFocusSearch()
                                },
                            )
                            .semantics { contentDescription = openDrawerCd }
                            .testTag("open_drawer_button")
                    } else {
                        Modifier
                    }
                ),
        ) {
            FrostedWallpaperGlassBackdrop(
                enabled = true,
                useBlurLayer = useBlurredSurfaces,
                blurredWallpaper = blurredWallpaper,
                boundsInRoot = pillBoundsInRoot,
                rootSize = rootLayoutSize,
                tintColor = searchPillTintColor,
                tintAlphaWhenBlurred = homeBlurTintAlpha,
                tintAlphaFallback = homeFallbackTintAlpha,
                expandedTintColor = searchPillTintColor,
                expandedTintAlphaWhenBlurred = expandedBlurTintAlpha,
                expandedTintAlphaFallback = expandedFallbackTintAlpha,
                surfaceProgress = searchSurfaceProgress,
                isPressed = !isDrawerOpen && isPillPressed,
                pressedColor = searchPillPressedColor,
                blurRadius = activeBarBlurRadius,
                modifier = Modifier.matchParentSize(),
            )
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = 24.dp,
                        end = if (isDrawerOpen && searchQuery.isNotEmpty()) 6.dp else 24.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(
                            if (isDrawerOpen) {
                                Modifier.pointerInput(isDragging) {
                                    detectTapGestures {
                                        if (!isDragging) {
                                            focusRequester.requestFocus()
                                            keyboardController?.show()
                                        }
                                    }
                                }
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (isDrawerOpen) {
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChanged,
                            enabled = !isDragging,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = searchPillInputColor,
                                fontSize = 16.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Start,
                            ),
                            cursorBrush = SolidColor(searchCursorColor),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    RepixelHaptics.performAppLaunch(view, haptic)
                                    onSubmitTopSearchMatch()
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.CenterStart)
                                .onFocusChanged { focusState ->
                                    isSearchFocused = focusState.isFocused
                                    if (focusState.isFocused) {
                                        pendingFocusFromTap = false
                                    }
                                    currentOnSearchFocusChanged(focusState.isFocused)
                                }
                                .focusRequester(focusRequester)
                                .testTag("drawer_search_input"),
                        )
                    }

                    if (!isDrawerOpen || searchQuery.isEmpty()) {
                        val resolvedTextColor = resolveSearchBarTextColor(
                            solidColor = searchPillInputColor,
                            hintColor = searchPillHintColor,
                            pressedColor = searchPillPressedContentColor,
                            isPressedOnHome = !isDrawerOpen && isPillPressed,
                            hintProgress = hintTransitionProgress,
                        )
                        Text(
                            text = stringResource(R.string.search_bar_short_placeholder),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 16.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = resolvedTextColor,
                            maxLines = 1,
                            modifier = Modifier
                                .align(BiasAlignment(horizontalBias, 0f))
                                .graphicsLayer {
                                    alpha = placeholderAlpha
                                }
                                .testTag("drawer_search_placeholder"),
                        )
                    }
                }

                if (isDrawerOpen && searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChanged("") },
                        enabled = !isDragging,
                        modifier = Modifier.testTag("clear_search_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_clear_search),
                            tint = searchPillHintColor,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }

    if (useSearchBarV2) {
        var outerBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
        val outerShellTintColor = if (pixelPalette.isSystemPaletteActive) {
            pixelPalette.searchBarBg
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        }
        val v2CircleColor = if (isWebPressed) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.primaryContainer
        }
        val v2CircleIconTint = if (isWebPressed) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onPrimaryContainer
        }
        val v2InnerPillColor = if (!isDrawerOpen && isPillPressed) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        }
        val v2InputTextColor = MaterialTheme.colorScheme.onSurface
        val v2HintTextColor = MaterialTheme.colorScheme.onSurfaceVariant
        val v2PressedTextColor = MaterialTheme.colorScheme.onPrimaryContainer
        val v2CursorColor = MaterialTheme.colorScheme.primary

        val renderV2GoogleCircle: @Composable () -> Unit = {
            Surface(
                shape = CircleShape,
                color = v2CircleColor,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .size(52.dp)
                    .graphicsLayer {
                        scaleX = webScale
                        scaleY = webScale
                    }
                    .clip(CircleShape)
                    .mutedShapeWash(overviewProgress = overviewProgress, shape = CircleShape)
                    .clickable(
                        enabled = !isDragging && isInteractionEnabled,
                        interactionSource = webInteraction,
                        indication = ripple(),
                        role = Role.Button,
                        onClick = {
                            RepixelHaptics.performSubtleTick(view, haptic)
                            if (onWebSearchClick != null) {
                                onWebSearchClick()
                            } else {
                                launchGoogleWebSearch(context)
                            }
                        },
                    )
                    .semantics { contentDescription = webSearchCd }
                    .testTag("web_search_circle_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_google_g),
                        contentDescription = "Google",
                        tint = v2CircleIconTint,
                        modifier = Modifier
                            .size(24.dp)
                            .testTag("web_search_google_g_icon"),
                    )
                }
            }
        }

        val renderV2SearchPill: @Composable (Modifier) -> Unit = { pillModifier ->
            Surface(
                shape = CircleShape,
                color = v2InnerPillColor,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = pillModifier
                    .fillMaxHeight()
                    .onGloballyPositioned { coords ->
                        onPillPositioned(coords)
                    }
                    .graphicsLayer {
                        val activeScale = if (isDrawerOpen) 1f else pillScale
                        scaleX = activeScale
                        scaleY = activeScale
                    }
                    .clip(CircleShape)
                    .mutedShapeWash(overviewProgress = overviewProgress, shape = CircleShape)
                    .then(
                        if (!isDrawerOpen) {
                            Modifier
                                .clickable(
                                    enabled = !isDragging && isInteractionEnabled,
                                    interactionSource = pillInteraction,
                                    indication = ripple(),
                                    role = Role.Button,
                                    onClick = {
                                        RepixelHaptics.performSubtleTick(view, haptic)
                                        onOpenDrawerAndFocusSearch()
                                    },
                                )
                                .semantics { contentDescription = openDrawerCd }
                                .testTag("open_drawer_button")
                        } else {
                            Modifier
                        }
                    ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = 20.dp,
                            end = if (isDrawerOpen && searchQuery.isNotEmpty()) 4.dp else 20.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .then(
                                if (isDrawerOpen) {
                                    Modifier.pointerInput(isDragging) {
                                        detectTapGestures {
                                            if (!isDragging) {
                                                focusRequester.requestFocus()
                                                keyboardController?.show()
                                            }
                                        }
                                    }
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (isDrawerOpen) {
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChanged,
                                enabled = !isDragging,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = v2InputTextColor,
                                    fontSize = 16.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Start,
                                ),
                                cursorBrush = SolidColor(v2CursorColor),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        RepixelHaptics.performAppLaunch(view, haptic)
                                        onSubmitTopSearchMatch()
                                    },
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.CenterStart)
                                    .onFocusChanged { focusState ->
                                        isSearchFocused = focusState.isFocused
                                        if (focusState.isFocused) {
                                            pendingFocusFromTap = false
                                        }
                                        currentOnSearchFocusChanged(focusState.isFocused)
                                    }
                                    .focusRequester(focusRequester)
                                    .testTag("drawer_search_input"),
                            )
                        }

                        if (!isDrawerOpen || searchQuery.isEmpty()) {
                            val resolvedV2TextColor = resolveSearchBarTextColor(
                                solidColor = v2InputTextColor,
                                hintColor = v2HintTextColor,
                                pressedColor = v2PressedTextColor,
                                isPressedOnHome = !isDrawerOpen && isPillPressed,
                                hintProgress = hintTransitionProgress,
                            )
                            Text(
                                text = stringResource(R.string.search_bar_short_placeholder),
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 16.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = resolvedV2TextColor,
                                maxLines = 1,
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .graphicsLayer {
                                        alpha = placeholderAlpha
                                    }
                                    .testTag("drawer_search_placeholder"),
                            )
                        }
                    }

                    if (isDrawerOpen && searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchQueryChanged("") },
                            enabled = !isDragging,
                            modifier = Modifier.testTag("clear_search_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_clear_search),
                                tint = v2HintTextColor,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }

        Surface(
            shape = CircleShape,
            color = if (useBlurredSurfaces) Color.Transparent else outerShellTintColor,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = modifier
                .fillMaxWidth()
                .widthIn(max = LAUNCHER_BAR_MAX_WIDTH)
                .height(64.dp)
                .onGloballyPositioned { coords ->
                    val bounds = coords.boundsInRoot()
                    if (outerBoundsInRoot != bounds) {
                        outerBoundsInRoot = bounds
                    }
                }
                .graphicsLayer {
                    val p = drawerProgress()
                    val bounce = kotlin.math.sin(p * kotlin.math.PI).toFloat()
                    scaleX = 1f - (bounce * 0.03f)
                    scaleY = 1f - (bounce * 0.06f)
                    translationY = bounce * 8.dp.toPx()
                    alpha = dragAlpha
                }
                .clip(CircleShape)
                .testTag("unified_search_bar"),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("search_bar_v2_outer_container"),
            ) {
                if (useBlurredSurfaces) {
                    FrostedWallpaperGlassBackdrop(
                        enabled = true,
                        useBlurLayer = true,
                        blurredWallpaper = blurredWallpaper,
                        boundsInRoot = outerBoundsInRoot,
                        rootSize = rootLayoutSize,
                        tintColor = outerShellTintColor,
                        tintAlphaWhenBlurred = homeBlurTintAlpha,
                        tintAlphaFallback = homeFallbackTintAlpha,
                        expandedTintColor = outerShellTintColor,
                        expandedTintAlphaWhenBlurred = expandedBlurTintAlpha,
                        expandedTintAlphaFallback = expandedFallbackTintAlpha,
                        surfaceProgress = searchSurfaceProgress,
                        isPressed = false,
                        pressedColor = outerShellTintColor,
                        blurRadius = activeBarBlurRadius,
                        modifier = Modifier.matchParentSize(),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (searchSpherePosition == SearchSpherePosition.LEFT) {
                        renderV2GoogleCircle()
                        renderV2SearchPill(Modifier.weight(1f))
                    } else {
                        renderV2SearchPill(Modifier.weight(1f))
                        renderV2GoogleCircle()
                    }
                }
            }
        }
        return
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = LAUNCHER_BAR_MAX_WIDTH)
            .graphicsLayer {
                val p = drawerProgress()
                val bounce = kotlin.math.sin(p * kotlin.math.PI).toFloat()
                scaleX = 1f - (bounce * 0.03f)
                scaleY = 1f - (bounce * 0.06f)
                translationY = bounce * 8.dp.toPx()
                alpha = dragAlpha
            }
            .testTag("unified_search_bar"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (searchSpherePosition == SearchSpherePosition.LEFT) {
            renderWebSearchSphere()
            renderSearchPill(Modifier.weight(1f))
        } else {
            renderSearchPill(Modifier.weight(1f))
            renderWebSearchSphere()
        }
    }
}

private const val GOOGLE_SEARCH_PACKAGE = "com.google.android.googlequicksearchbox"

/**
 * Launches Google Search directly via [Intent.ACTION_WEB_SEARCH] / Google Quick Search Box,
 * with a safe `try/catch` fallback to generic web search or browser [Intent.ACTION_VIEW]
 * if the Google app is not installed or cannot handle the intent.
 */
internal fun launchGoogleWebSearch(context: Context): Boolean {
    val packageManager = context.packageManager

    // 1. Direct Google App Web Search intent
    try {
        val googleWebSearchIntent = Intent(Intent.ACTION_WEB_SEARCH).apply {
            setPackage(GOOGLE_SEARCH_PACKAGE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (googleWebSearchIntent.resolveActivity(packageManager) != null) {
            context.startActivity(googleWebSearchIntent)
            return true
        }
    } catch (_: Exception) {
        // Fall through to launch intent / fallback
    }

    // 2. Direct launch of Google App search screen
    try {
        val googleAppIntent = packageManager.getLaunchIntentForPackage(GOOGLE_SEARCH_PACKAGE)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (googleAppIntent != null) {
            context.startActivity(googleAppIntent)
            return true
        }
    } catch (_: Exception) {
        // Fall through to generic web search / browser fallback
    }

    // 3. Generic ACTION_WEB_SEARCH
    try {
        val genericWebSearch = Intent(Intent.ACTION_WEB_SEARCH).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (genericWebSearch.resolveActivity(packageManager) != null) {
            context.startActivity(genericWebSearch)
            return true
        }
    } catch (_: Exception) {
        // Fall through to browser ACTION_VIEW fallback
    }

    // 4. Safe fallback to default browser with ACTION_VIEW
    return try {
        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (browserIntent.resolveActivity(packageManager) != null) {
            context.startActivity(browserIntent)
            true
        } else {
            false
        }
    } catch (_: Exception) {
        false
    }
}

@Composable
fun FloatingDragGhost(
    app: AppInfo,
    fingerPosition: Offset,
    iconSize: Dp,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    modifier: Modifier = Modifier,
    horizontalVelocityPxPerSec: Float = 0f,
    showLabel: Boolean = true,
    labelSpacing: Dp = IconLabelTokens.ICON_TO_LABEL_SPACING,
    labelStyle: TextStyle = IconLabelTokens.HOME_4X6_STYLE,
) {
    val density = LocalDensity.current
    val iconSizePx = with(density) { iconSize.toPx() }
    val liftOffsetPx = with(density) { 10.dp.toPx() }
    val scrimColor = MaterialTheme.colorScheme.scrim

    val liftScale = remember(app.componentKey) { Animatable(1f) }
    val labelAlpha = remember(app.componentKey) { Animatable(1f) }
    LaunchedEffect(app.componentKey) {
        liftScale.animateTo(
            targetValue = HomeGridDragPhysics.DRAG_LIFT_SCALE,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
        )
    }
    LaunchedEffect(app.componentKey) {
        labelAlpha.animateTo(
            targetValue = HomeGridDragPhysics.DRAG_LABEL_ALPHA,
            animationSpec = tween(durationMillis = 140),
        )
    }

    val targetTilt = HomeGridDragPhysics.computeDragTiltDegrees(horizontalVelocityPxPerSec)
    val animatedTilt by animateFloatAsState(
        targetValue = targetTilt,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "drag_ghost_tilt",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .zIndex(10f)
            .offset {
                IntOffset(
                    x = (fingerPosition.x - iconSizePx / 2f).roundToInt(),
                    y = (fingerPosition.y - iconSizePx / 2f - liftOffsetPx).roundToInt(),
                )
            }
            .graphicsLayer {
                scaleX = liftScale.value
                scaleY = liftScale.value
                rotationZ = animatedTilt
            }
            .testTag("floating_drag_ghost"),
    ) {
        Box(
            modifier = Modifier
                .shadow(
                    elevation = 14.dp,
                    shape = CircleShape,
                    ambientColor = scrimColor.copy(alpha = 0.25f),
                    spotColor = scrimColor.copy(alpha = 0.30f),
                ),
        ) {
            AppIconGraphic(
                app = app,
                loadIcon = loadIcon,
                getCachedIcon = getCachedIcon,
                size = iconSize,
            )
        }
        if (showLabel) {
            Spacer(modifier = Modifier.height(labelSpacing))
            Text(
                text = app.label,
                style = labelStyle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .widthIn(max = iconSize + 24.dp)
                    .graphicsLayer { alpha = labelAlpha.value }
                    .testTag("floating_drag_ghost_label"),
            )
        }
    }
}

@Composable
fun LandingDragOverlay(
    landingState: HomeLandingOverlayState,
    iconSize: Dp,
    showLabel: Boolean,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    onImpactTouchdown: () -> Unit = {},
    onLandingComplete: () -> Unit,
    labelSpacing: Dp = IconLabelTokens.ICON_TO_LABEL_SPACING,
    labelStyle: TextStyle = IconLabelTokens.HOME_4X6_STYLE,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val iconSizePx = with(density) { iconSize.toPx() }
    val liftOffsetPx = with(density) { 10.dp.toPx() }
    val scrimColor = MaterialTheme.colorScheme.scrim

    val startX = landingState.startPosition.x - iconSizePx / 2f
    val startY = landingState.startPosition.y - iconSizePx / 2f - liftOffsetPx
    val targetX = landingState.targetPosition.x - iconSizePx / 2f
    val targetY = landingState.targetPosition.y - iconSizePx / 2f

    val posX = remember(landingState) { Animatable(startX) }
    val posY = remember(landingState) { Animatable(startY) }
    val scale = remember(landingState) { Animatable(HomeGridDragPhysics.DRAG_LIFT_SCALE) }
    val tilt = remember(landingState) {
        Animatable(HomeGridDragPhysics.computeDragTiltDegrees(landingState.startVelocityX))
    }
    val labelAlpha = remember(landingState) { Animatable(HomeGridDragPhysics.DRAG_LABEL_ALPHA) }
    val currentOnImpactTouchdown by rememberUpdatedState(onImpactTouchdown)
    val currentOnLandingComplete by rememberUpdatedState(onLandingComplete)

    LaunchedEffect(landingState) {
        val moveXJob = launch {
            posX.animateTo(
                targetValue = targetX,
                animationSpec = HomeGridDragPhysics.LandingPositionSpring,
            )
        }
        val moveYJob = launch {
            posY.animateTo(
                targetValue = targetY,
                animationSpec = HomeGridDragPhysics.LandingPositionSpring,
            )
        }
        val tiltJob = launch {
            tilt.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 100),
            )
        }
        val labelJob = launch {
            labelAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 120),
            )
        }
        val scaleJob = launch {
            scale.animateTo(
                targetValue = 1f,
                animationSpec = HomeGridDragPhysics.LandingScaleSpring,
            )
        }
        joinAll(moveXJob, moveYJob, tiltJob, labelJob, scaleJob)
        currentOnImpactTouchdown()
        currentOnLandingComplete()
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .zIndex(10f)
            .offset {
                IntOffset(
                    x = posX.value.roundToInt(),
                    y = posY.value.roundToInt(),
                )
            }
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                rotationZ = tilt.value
            }
            .testTag("landing_drag_overlay"),
    ) {
        Box(
            modifier = Modifier
                .shadow(
                    elevation = 10.dp,
                    shape = CircleShape,
                    ambientColor = scrimColor.copy(alpha = 0.20f),
                    spotColor = scrimColor.copy(alpha = 0.24f),
                ),
        ) {
            AppIconGraphic(
                app = landingState.app,
                loadIcon = loadIcon,
                getCachedIcon = getCachedIcon,
                size = iconSize,
            )
        }
        if (showLabel) {
            Spacer(modifier = Modifier.height(labelSpacing))
            Text(
                text = landingState.app.label,
                style = labelStyle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .widthIn(max = iconSize + 24.dp)
                    .graphicsLayer { alpha = labelAlpha.value },
            )
        }
    }
}

private class DragPositionRef(var offset: Offset)

/**
 * Single persistent overlay shared seamlessly across both the active drag gesture (`landingState == null`)
 * and the post-drop spring landing settle (`landingState != null`). Because this composable stays mounted
 * under `key(activeDraggingItemId)` across release, its icon, scale, tilt, label alpha, shadow, and pixel
 * coordinates transition continuously into the destination cell with zero reset or flicker.
 */
@Composable
fun ActiveDragIconOverlay(
    app: AppInfo,
    fingerPosition: Offset,
    horizontalVelocityPxPerSec: Float,
    landingState: HomeLandingOverlayState?,
    iconSize: Dp,
    showLabel: Boolean,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    initialIconTopLeft: Offset? = null,
    targetIconTopLeft: Offset? = null,
    labelSpacing: Dp = IconLabelTokens.ICON_TO_LABEL_SPACING,
    labelStyle: TextStyle = IconLabelTokens.HOME_4X6_STYLE,
    onImpactTouchdown: () -> Unit = {},
    onLandingComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val iconSizePx = with(density) { iconSize.toPx() }
    val liftOffsetPx = with(density) { 10.dp.toPx() }
    val scrimColor = MaterialTheme.colorScheme.scrim

    val enhancedIcons = LocalEnhancedIconsEnabled.current
    val customShapes = LocalCustomIconShapes.current
    val reiCustomShapes = LocalReiCustomIconShapes.current
    val globalShape = LocalGlobalIconShape.current
    val isReiEnabled = LocalReiEnabled.current && enhancedIcons
    val reiSeed = LocalReiSeed.current
    val reiBaseShapeProbability = LocalReiBaseShapeProbability.current
    val reiBaseShape = LocalReiBaseShape.current
    val reiEnabledAccentShapes = LocalReiEnabledAccentShapes.current
    val reiCategoryShapesEnabled = LocalReiCategoryShapesEnabled.current
    val reiCategoryShapesConfig = LocalReiCategoryShapesConfig.current
    val themedIconsEnabled = LocalThemedIconsEnabled.current
    val isDarkTheme = LocalIconBevelDarkTheme.current
    val dynamicIconsEnabled = LocalDynamicIconsEnabled.current
    val activeDragOverride = if (isReiEnabled) {
        reiCustomShapes[app.componentKey] ?: reiCustomShapes[app.packageName]
    } else {
        customShapes[app.componentKey] ?: customShapes[app.packageName]
    }
    val activeDynamicType = resolveActiveDynamicIconType(
        app = app,
        dynamicIconsEnabled = dynamicIconsEnabled,
        hasManualOverride = activeDragOverride != null,
    )

    val restingIconShape = remember(
        app.componentKey,
        app.packageName,
        app.shapeCategory,
        customShapes,
        reiCustomShapes,
        globalShape,
        isReiEnabled,
        reiSeed,
        reiBaseShapeProbability,
        reiBaseShape,
        reiEnabledAccentShapes,
        reiCategoryShapesEnabled,
        reiCategoryShapesConfig,
    ) {
        resolveEffectiveIconShape(
            componentKey = app.componentKey,
            packageName = app.packageName,
            globalIconShape = globalShape,
            customIconShapes = customShapes,
            isReiEnabled = isReiEnabled,
            reiSeed = reiSeed,
            reiCustomShapes = reiCustomShapes,
            reiBaseShapeProbability = reiBaseShapeProbability,
            reiBaseShape = reiBaseShape,
            reiEnabledAccentShapes = reiEnabledAccentShapes,
            appCategory = app.shapeCategory,
            reiCategoryShapesEnabled = reiCategoryShapesEnabled,
            reiCategoryShapesConfig = reiCategoryShapesConfig,
        )
    }
    val hasCustomDragMorph = enhancedIcons && restingIconShape != IconShape.CIRCLE
    val dragMorph = remember(restingIconShape) {
        if (hasCustomDragMorph) {
            runCatching {
                Morph(
                    start = restingIconShape.toRoundedPolygon(),
                    end = IconShape.CIRCLE.toRoundedPolygon(),
                )
            }.getOrNull()
        } else {
            null
        }
    }
    val canMorphShape = hasCustomDragMorph && dragMorph != null

    var unclippedLayers by remember(app.componentKey, themedIconsEnabled, isDarkTheme) {
        mutableStateOf(
            if (canMorphShape) {
                UnclippedAppIconLoader.getCached(
                    componentKey = app.componentKey,
                    isThemed = themedIconsEnabled,
                    isDarkTheme = isDarkTheme,
                )
            } else {
                null
            }
        )
    }
    var fallbackIcon by remember(app.componentKey) {
        mutableStateOf(if (canMorphShape) getCachedIcon(app) else null)
    }
    if (canMorphShape && unclippedLayers == null) {
        LaunchedEffect(app.componentKey, themedIconsEnabled, isDarkTheme) {
            unclippedLayers = UnclippedAppIconLoader.load(
                context = context,
                app = app,
                isThemed = themedIconsEnabled,
                isDarkTheme = isDarkTheme,
            )
            if (unclippedLayers == null && fallbackIcon == null) {
                fallbackIcon = getCachedIcon(app) ?: loadIcon(app)
            }
        }
    }

    val fingerTargetTopLeft = Offset(
        x = fingerPosition.x - iconSizePx / 2f,
        y = fingerPosition.y - iconSizePx / 2f - liftOffsetPx,
    )
    // Initialize at the icon's exact resting position on screen so pickup has zero sudden jump.
    val startTopLeft = remember {
        initialIconTopLeft ?: Offset(
            x = fingerPosition.x - iconSizePx / 2f,
            y = fingerPosition.y - iconSizePx / 2f,
        )
    }
    val pickupLockProgress = remember { Animatable(0f) }
    val lastActivePos = remember { DragPositionRef(startTopLeft) }
    val landingPosition = remember {
        Animatable(
            initialValue = startTopLeft,
            typeConverter = Offset.VectorConverter,
        )
    }
    var isLandingPositionSynced by remember(landingState) { mutableStateOf(false) }

    val scale = remember { Animatable(1f) }
    val tilt = remember { Animatable(0f) }
    val labelAlpha = remember { Animatable(1f) }
    val shadowDp = remember { Animatable(14f) }
    val shapeToCircleProgress = remember { Animatable(0f) }

    val latestFingerTarget by rememberUpdatedState(fingerTargetTopLeft)
    val latestMeasuredTarget by rememberUpdatedState(targetIconTopLeft)
    val currentOnImpactTouchdown by rememberUpdatedState(onImpactTouchdown)
    val currentOnLandingComplete by rememberUpdatedState(onLandingComplete)

    // Initial lift-up & gentle pickup acceleration onto the finger (0 -> 1 lock, then 1:1 finger tracking)
    LaunchedEffect(Unit) {
        launch {
            pickupLockProgress.animateTo(
                targetValue = 1f,
                animationSpec = HomeGridDragPhysics.DragPickupLockSpec,
            )
        }
        launch {
            scale.animateTo(
                targetValue = HomeGridDragPhysics.DRAG_LIFT_SCALE,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        }
        launch {
            labelAlpha.animateTo(
                targetValue = HomeGridDragPhysics.DRAG_LABEL_ALPHA,
                animationSpec = tween(durationMillis = 140),
            )
        }
        if (canMorphShape && landingState == null) {
            launch {
                shapeToCircleProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.78f,
                        stiffness = Spring.StiffnessMedium,
                    ),
                )
            }
        }
    }

    val isActivelyDragging = landingState == null

    // Live velocity-based tilt while dragging
    LaunchedEffect(horizontalVelocityPxPerSec, isActivelyDragging) {
        if (isActivelyDragging) {
            tilt.animateTo(
                targetValue = HomeGridDragPhysics.computeDragTiltDegrees(horizontalVelocityPxPerSec),
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
    }

    // Seamless landing flight directly onto the destination AppIconGraphic's exact positionInRoot().
    // Floating state is NEVER reset until all settling animations finish completely.
    LaunchedEffect(landingState) {
        val active = landingState ?: return@LaunchedEffect
        landingPosition.snapTo(lastActivePos.offset)
        isLandingPositionSynced = true
        if (latestMeasuredTarget == null) {
            withFrameNanos { }
        }
        val initialDestTopLeft = latestMeasuredTarget
            ?: Offset(
                x = active.targetPosition.x - iconSizePx / 2f,
                y = active.targetPosition.y - iconSizePx / 2f,
            )

        val moveJob = launch {
            landingPosition.animateTo(
                targetValue = initialDestTopLeft,
                animationSpec = HomeGridDragPhysics.LandingPositionOffsetSpring,
            )
            val refinedTarget = latestMeasuredTarget
            if (refinedTarget != null && (refinedTarget - landingPosition.value).getDistance() > 0.5f) {
                landingPosition.animateTo(
                    targetValue = refinedTarget,
                    animationSpec = HomeGridDragPhysics.LandingPositionOffsetSpring,
                )
            }
            landingPosition.snapTo(latestMeasuredTarget ?: initialDestTopLeft)
        }
        val tiltJob = launch {
            tilt.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 100),
            )
        }
        val labelJob = launch {
            labelAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 120),
            )
        }
        val shadowJob = launch {
            shadowDp.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 140),
            )
        }
        val scaleJob = launch {
            scale.animateTo(
                targetValue = 1f,
                animationSpec = HomeGridDragPhysics.LandingScaleSpring,
            )
        }
        val shapeMorphJob = if (canMorphShape) {
            launch {
                shapeToCircleProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.74f,
                        stiffness = Spring.StiffnessMedium,
                    ),
                )
            }
        } else {
            null
        }
        if (shapeMorphJob != null) {
            joinAll(moveJob, tiltJob, labelJob, shadowJob, scaleJob, shapeMorphJob)
        } else {
            joinAll(moveJob, tiltJob, labelJob, shadowJob, scaleJob)
        }
        currentOnImpactTouchdown()
        currentOnLandingComplete()
    }

    // Root Box is sized strictly to `iconSize` so its top-left (0, 0) always coincides 1:1 with the
    // real AppIconGraphic node's positionInRoot() regardless of whether labels are shown or hidden.
    Box(
        modifier = modifier
            .zIndex(10f)
            .offset {
                val pos = if (landingState == null) {
                    val lock = pickupLockProgress.value.coerceIn(0f, 1f)
                    val live = Offset(
                        x = floatLerp(startTopLeft.x, latestFingerTarget.x, lock),
                        y = floatLerp(startTopLeft.y, latestFingerTarget.y, lock),
                    )
                    lastActivePos.offset = live
                    live
                } else if (!isLandingPositionSynced) {
                    lastActivePos.offset
                } else {
                    landingPosition.value
                }
                IntOffset(
                    x = pos.x.roundToInt(),
                    y = pos.y.roundToInt(),
                )
            }
            .size(iconSize)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                rotationZ = tilt.value
                clip = false
            }
            .testTag(if (landingState != null) "landing_drag_overlay" else "floating_drag_ghost"),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer {
                    val progress = if (canMorphShape) {
                        shapeToCircleProgress.value.coerceIn(0f, 1f)
                    } else {
                        1f
                    }
                    val opticalScale = if (canMorphShape) {
                        floatLerp(
                            start = restingIconShape.visualScale,
                            stop = IconShape.CIRCLE.visualScale,
                            fraction = progress,
                        )
                    } else {
                        1f
                    }
                    scaleX = opticalScale
                    scaleY = opticalScale
                    shadowElevation = shadowDp.value.dp.toPx()
                    ambientShadowColor = scrimColor.copy(alpha = 0.22f)
                    spotShadowColor = scrimColor.copy(alpha = 0.26f)
                    shape = CircleShape
                    clip = false
                },
            contentAlignment = Alignment.Center,
        ) {
            if (canMorphShape && dragMorph != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val progress = shapeToCircleProgress.value.coerceIn(0f, 1f)
                            shape = when {
                                progress >= 0.995f -> CircleShape
                                progress <= 0.005f -> restingIconShape.toComposeShape()
                                else -> MorphPolygonShape(
                                    morph = dragMorph,
                                    percentage = progress,
                                )
                            }
                            clip = true
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (activeDynamicType != DynamicIconType.NONE) {
                        DynamicIconLayerContent(
                            appLabel = app.label,
                            dynamicType = activeDynamicType,
                            iconSize = iconSize,
                            themedIconsEnabled = themedIconsEnabled,
                            isDarkTheme = isDarkTheme,
                            showSeconds = false,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        UnclippedIconLayerStack(
                            app = app,
                            layers = unclippedLayers,
                            fallbackIcon = fallbackIcon,
                            themedIconsEnabled = themedIconsEnabled,
                            isDarkTheme = isDarkTheme,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            } else {
                AppIconGraphic(
                    app = app,
                    loadIcon = loadIcon,
                    getCachedIcon = getCachedIcon,
                    size = iconSize,
                    showDynamicClockSeconds = false,
                )
            }
        }
        if (showLabel) {
            Text(
                text = app.label,
                style = labelStyle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = iconSize + labelSpacing)
                    .wrapContentWidth(unbounded = true)
                    .widthIn(max = iconSize + 24.dp)
                    .graphicsLayer { alpha = labelAlpha.value }
                    .testTag(
                        if (landingState != null) {
                            "landing_drag_overlay_label"
                        } else {
                            "floating_drag_ghost_label"
                        },
                    ),
            )
        }
    }
}

@Composable
fun RemoveFromHomeDropZone(
    isHighlighted: Boolean,
    rootCoordinates: (() -> LayoutCoordinates?)?,
    onRegisterBounds: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale by animateFloatAsState(
        targetValue = if (isHighlighted) 1.06f else 1.0f,
        animationSpec = tween(durationMillis = 120),
        label = "remove_zone_scale",
    )
    val containerColor = if (isHighlighted) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val contentColor = if (isHighlighted) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 10.dp, start = 20.dp, end = 20.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = containerColor,
            tonalElevation = 0.dp,
            modifier = Modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .onGloballyPositioned { coords ->
                    onRegisterBounds(coords.relativeBoundsTo(rootCoordinates?.invoke()))
                }
                .testTag("remove_from_home_zone"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.RemoveCircleOutline,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.remove_from_home_zone),
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor,
                )
            }
        }
    }
}

@Composable
fun PixelClockHeader(
    compact: Boolean,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    useWallpaperTextShadow: Boolean = false,
) {
    var currentTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            currentTimeMillis = System.currentTimeMillis()
            val millisUntilNextMinute = 60_000L - (currentTimeMillis % 60_000L)
            delay(millisUntilNextMinute.coerceIn(1_000L, 60_000L))
        }
    }

    val locale = remember { Locale.getDefault() }
    val datePattern = stringResource(R.string.clock_date_format)
    val timeFormat = remember(locale) { SimpleDateFormat("HH:mm", locale) }
    val dateFormat = remember(locale, datePattern) { SimpleDateFormat(datePattern, locale) }

    val formattedTime = remember(currentTimeMillis, timeFormat) {
        timeFormat.format(Date(currentTimeMillis))
    }
    val formattedDate = remember(currentTimeMillis, dateFormat, locale) {
        dateFormat.format(Date(currentTimeMillis)).replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(locale) else ch.toString()
        }
    }

    val textShadow = if (useWallpaperTextShadow) {
        Shadow(
            color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f),
            offset = Offset(0f, 2f),
            blurRadius = 6f,
        )
    } else {
        null
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = formattedTime,
                style = (if (compact) {
                    MaterialTheme.typography.displayMedium
                } else {
                    MaterialTheme.typography.displayLarge
                }).copy(shadow = textShadow),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = formattedDate,
                style = MaterialTheme.typography.titleMedium.copy(shadow = textShadow),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier.testTag("settings_button"),
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        ) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = stringResource(R.string.cd_open_settings),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppActionsSheet(
    app: AppInfo,
    isPinnedToDock: Boolean,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    onToggleDockPin: () -> Unit,
    onEditShape: () -> Unit = {},
    onOpenAppInfo: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                AppIconGraphic(
                    app = app,
                    loadIcon = loadIcon,
                    getCachedIcon = getCachedIcon,
                    size = 48.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            SheetActionButton(
                icon = Icons.Rounded.Category,
                label = stringResource(R.string.context_menu_icon_shape),
                onClick = onEditShape,
                testTag = "sheet_icon_shape_button",
            )

            SheetActionButton(
                icon = Icons.Rounded.PushPin,
                label = stringResource(
                    if (isPinnedToDock) R.string.action_unpin_from_dock else R.string.action_pin_to_dock
                ),
                onClick = onToggleDockPin,
                testTag = "sheet_pin_dock_button",
            )

            SheetActionButton(
                icon = Icons.Rounded.Info,
                label = stringResource(R.string.action_app_info),
                onClick = onOpenAppInfo,
                testTag = "sheet_app_info_button",
            )
        }
    }
}

@Composable
private fun SheetActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
