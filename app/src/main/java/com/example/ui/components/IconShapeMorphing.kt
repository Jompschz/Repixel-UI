package com.example.ui.components

import android.graphics.Matrix
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp as lerpFloat
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.TransformResult
import androidx.graphics.shapes.circle
import androidx.graphics.shapes.rectangle
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import kotlin.math.cos
import kotlin.math.sin
import com.example.R
import com.example.model.AppInfo
import com.example.model.AppShapeCategory
import com.example.model.IconShape
import com.example.model.IconType
import com.example.model.LocalDebugFlags
import com.example.model.ProcessedAppIcon
import com.example.model.ReiCategoryShapesConfig
import com.example.ui.util.RepixelHaptics
import com.example.ui.util.UnclippedAppIconLoader
import com.example.ui.util.UnclippedIconLayers
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

const val DEFAULT_REI_SEED = 0x5245504958454C4CL
const val DEFAULT_REI_BASE_SHAPE_PROBABILITY = 90

val LocalGlobalIconShape = compositionLocalOf { IconShape.DEFAULT_BASE_SHAPE }

val LocalCustomIconShapes = compositionLocalOf<Map<String, IconShape>> { emptyMap() }

val LocalReiCustomIconShapes = compositionLocalOf<Map<String, IconShape>> { emptyMap() }

val LocalReiEnabled = compositionLocalOf { true }

val LocalReiSeed = compositionLocalOf { DEFAULT_REI_SEED }

val LocalReiBaseShapeProbability = compositionLocalOf { DEFAULT_REI_BASE_SHAPE_PROBABILITY }

val LocalReiBaseShape = compositionLocalOf { IconShape.DEFAULT_BASE_SHAPE }

val LocalReiEnabledAccentShapes = compositionLocalOf<Set<IconShape>> {
    IconShape.defaultReiEnabledAccentShapes(IconShape.DEFAULT_BASE_SHAPE)
}

val LocalReiCategoryShapesEnabled = compositionLocalOf { false }

val LocalReiCategoryShapesConfig = compositionLocalOf { ReiCategoryShapesConfig() }

val LocalReiShapePhysicsEnabled = compositionLocalOf { false }

val LocalThemedIconsEnabled = compositionLocalOf { false }

/**
 * Deterministically maps an app [packageName] and [reiSeed] to either [baseShape]
 * (when the deterministic `0..99` bucket is `< baseShapeProbability`) or uniformly across
 * the active [enabledAccentShapes] pool (excluding [baseShape]).
 *
 * When [categoryShapesEnabled] is true, resolves matching built-in (Games, System, Messaging)
 * or user-created custom categories from [categoryShapesConfig].
 */
fun resolveReiIconShape(
    packageName: String,
    reiSeed: Long,
    baseShapeProbability: Int = DEFAULT_REI_BASE_SHAPE_PROBABILITY,
    baseShape: IconShape = IconShape.DEFAULT_BASE_SHAPE,
    enabledAccentShapes: Set<IconShape> = IconShape.defaultReiEnabledAccentShapes(baseShape),
    appCategory: AppShapeCategory = AppShapeCategory.DEFAULT,
    categoryShapesEnabled: Boolean = false,
    componentKey: String = packageName,
    categoryShapesConfig: ReiCategoryShapesConfig = ReiCategoryShapesConfig(),
): IconShape {
    if (categoryShapesEnabled) {
        categoryShapesConfig.resolveShapeFor(
            componentKey = componentKey,
            packageName = packageName,
            autoCategory = appCategory,
        )?.let { return it }
    }

    val clampedProbability = baseShapeProbability.coerceIn(0, 100)

    var z = (packageName.hashCode().toLong() shl 32) xor
        (packageName.length.toLong() shl 16) xor
        reiSeed
    z = (z xor (z ushr 30)) * -4658895280553007687L
    z = (z xor (z ushr 27)) * -7723592293110705685L
    z = z xor (z ushr 31)

    val bucket = z.mod(100)
    if (bucket < clampedProbability) {
        return baseShape
    }

    val accentPool = IconShape.entries.filter { it in enabledAccentShapes && it != baseShape }
    if (accentPool.isEmpty()) return baseShape
    val index = (z ushr 16).mod(accentPool.size)
    return accentPool[index]
}

/**
 * Resolves the active resting [IconShape] for an app using strictly isolated exception maps per mode:
 * - When [isReiEnabled] is true: checks [reiCustomShapes] first, otherwise resolves category override
 *   (if [reiCategoryShapesEnabled]) or deterministic REI shape.
 * - When [isReiEnabled] is false: checks [customIconShapes] first, otherwise falls back to [globalIconShape].
 */
fun resolveEffectiveIconShape(
    componentKey: String,
    packageName: String,
    globalIconShape: IconShape,
    customIconShapes: Map<String, IconShape>,
    isReiEnabled: Boolean,
    reiSeed: Long,
    reiCustomShapes: Map<String, IconShape> = emptyMap(),
    reiBaseShapeProbability: Int = DEFAULT_REI_BASE_SHAPE_PROBABILITY,
    reiBaseShape: IconShape = globalIconShape,
    reiEnabledAccentShapes: Set<IconShape> = IconShape.defaultReiEnabledAccentShapes(reiBaseShape),
    appCategory: AppShapeCategory = AppShapeCategory.DEFAULT,
    reiCategoryShapesEnabled: Boolean = false,
    reiCategoryShapesConfig: ReiCategoryShapesConfig = ReiCategoryShapesConfig(),
): IconShape {
    if (isReiEnabled) {
        (reiCustomShapes[componentKey] ?: reiCustomShapes[packageName])?.let { return it }
        return resolveReiIconShape(
            packageName = packageName,
            reiSeed = reiSeed,
            baseShapeProbability = reiBaseShapeProbability,
            baseShape = reiBaseShape,
            enabledAccentShapes = reiEnabledAccentShapes,
            appCategory = appCategory,
            categoryShapesEnabled = reiCategoryShapesEnabled,
            componentKey = componentKey,
            categoryShapesConfig = reiCategoryShapesConfig,
        )
    }
    (customIconShapes[componentKey] ?: customIconShapes[packageName])?.let { return it }
    return globalIconShape
}

val DISALLOWED_DOCK_EDGE_SHAPES: Set<IconShape> = setOf(
    IconShape.SQUIRCLE,
    IconShape.ROUNDED_HEXAGON,
)

private val DOCK_EDGE_ALLOWED_SHAPES: List<IconShape> = IconShape.entries.filter {
    it !in DISALLOWED_DOCK_EDGE_SHAPES
}

fun isDockEdgeIndex(index: Int, slotCount: Int): Boolean =
    slotCount > 0 && (index == 0 || index == slotCount - 1)

/**
 * Temporarily substitutes [IconShape.SQUIRCLE] or [IconShape.ROUNDED_HEXAGON] when rendering on a
 * dock outer edge with the dock background enabled:
 * - When [isReiEnabled] is true: picks deterministically from allowed shapes using [packageName].
 * - When [isReiEnabled] is false: falls back directly to [IconShape.CIRCLE].
 * Never mutates persisted overrides or REI Engine mappings.
 */
fun resolveDockEdgeConstrainedShape(
    shape: IconShape,
    packageName: String,
    isReiEnabled: Boolean = true,
): IconShape {
    if (shape !in DISALLOWED_DOCK_EDGE_SHAPES) return shape
    if (!isReiEnabled) return IconShape.CIRCLE
    val pool = DOCK_EDGE_ALLOWED_SHAPES
    if (pool.isEmpty()) return IconShape.CIRCLE
    val index = packageName.hashCode().mod(pool.size)
    return pool[index]
}

fun resolveDockSlotRenderedIconShape(
    resolvedShape: IconShape,
    packageName: String,
    slotIndex: Int,
    totalDockSlots: Int,
    isDockBackgroundEnabled: Boolean,
    isReiEnabled: Boolean = true,
): IconShape {
    if (!isDockBackgroundEnabled || !isDockEdgeIndex(slotIndex, totalDockSlots)) {
        return resolvedShape
    }
    return resolveDockEdgeConstrainedShape(
        shape = resolvedShape,
        packageName = packageName,
        isReiEnabled = isReiEnabled,
    )
}

/**
 * Gentle Pixel-style desaturation filter used as a fallback when Material You themed icons are
 * enabled for an app that does not ship a monochrome adaptive layer (e.g., games or legacy apps).
 */
internal val ThemedIconFallbackSaturationFilter: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix().apply {
        setToSaturation(0.20f)
    }
)

/**
 * Material 3 Expressive spring used to drive continuous contour morphing between icon shapes.
 */
val IconShapeMorphSpringSpec = spring<Float>(
    dampingRatio = 0.72f,
    stiffness = Spring.StiffnessMediumLow,
)

private val IconShapeRotationSpringSpec = spring<Float>(
    dampingRatio = 0.62f,
    stiffness = Spring.StiffnessMediumLow,
)

private val IconShapeScaleSpringSpec = spring<Float>(
    dampingRatio = 0.68f,
    stiffness = Spring.StiffnessMediumLow,
)

private val CachedIconPolygons: Map<IconShape, RoundedPolygon> = mapOf(
    IconShape.CIRCLE to buildNormalizedCirclePolygon(),
    IconShape.SQUIRCLE to buildNormalizedSquirclePolygon(),
    IconShape.COOKIE_6_SIDED to buildNormalizedCookie6Polygon(),
    IconShape.COOKIE_12_SIDED to buildNormalizedCookie12Polygon(),
    IconShape.ROUNDED_HEXAGON to buildNormalizedRoundedHexagonPolygon(),
    IconShape.SLANTED_PILL to buildNormalizedSlantedPillPolygon(),
)

private val CachedIconComposeShapes: Map<IconShape, Shape> =
    IconShape.entries.associateWith { shape ->
        RoundedPolygonShape(polygon = CachedIconPolygons.getValue(shape))
    }

private val CachedIconMorphs = ConcurrentHashMap<Pair<IconShape, IconShape>, Morph>()

/**
 * Returns a globally cached [Morph] for the `(startShape, endShape)` pair so scrolling lists
 * never reconstruct polygon feature-mappings per item on the Main thread.
 */
fun getCachedIconMorph(startShape: IconShape, endShape: IconShape): Morph? {
    if (startShape == endShape) return null
    val key = startShape to endShape
    CachedIconMorphs[key]?.let { return it }
    val created = runCatching {
        Morph(
            start = startShape.toRoundedPolygon(),
            end = endShape.toRoundedPolygon(),
        )
    }.getOrNull() ?: return null
    return CachedIconMorphs.putIfAbsent(key, created) ?: created
}

/**
 * Returns a cached, normalized [RoundedPolygon] fitted into `[0f, 1f]` centered at `(0.5f, 0.5f)`.
 * Reusing these instances avoids recreating geometry on every frame and guarantees smooth,
 * distortion-free [Morph] transitions between any two icon shapes.
 */
fun IconShape.toRoundedPolygon(): RoundedPolygon = CachedIconPolygons.getValue(this)

/**
 * Returns a cached static Compose [Shape] for lightweight `.clip(shape)` rendering on
 * the Home screen, Dock, and App Drawer without running active [Morph] animations.
 */
fun IconShape.toComposeShape(): Shape = CachedIconComposeShapes.getValue(this)

@StringRes
fun IconShape.labelResId(): Int = when (this) {
    IconShape.CIRCLE -> R.string.icon_shape_circle
    IconShape.SQUIRCLE -> R.string.icon_shape_squircle
    IconShape.COOKIE_6_SIDED -> R.string.icon_shape_cookie_6_sided
    IconShape.COOKIE_12_SIDED -> R.string.icon_shape_cookie_12_sided
    IconShape.ROUNDED_HEXAGON -> R.string.icon_shape_rounded_hexagon
    IconShape.SLANTED_PILL -> R.string.icon_shape_slanted_pill
}

internal fun IconShape.morphRotationImpulseDegrees(): Float = when (this) {
    IconShape.COOKIE_6_SIDED -> -60f
    IconShape.COOKIE_12_SIDED -> -30f
    IconShape.ROUNDED_HEXAGON -> -30f
    IconShape.SQUIRCLE -> -30f
    IconShape.SLANTED_PILL -> -45f
    IconShape.CIRCLE -> 36f
}

private fun buildNormalizedCirclePolygon(): RoundedPolygon {
    return RoundedPolygon.circle(numVertices = 12).normalized()
}

private fun buildNormalizedSquirclePolygon(): RoundedPolygon {
    return RoundedPolygon.rectangle(
        width = 2f,
        height = 2f,
        rounding = CornerRounding(radius = 0.64f, smoothing = 0.85f),
    ).normalized()
}

private fun buildNormalizedCookie6Polygon(): RoundedPolygon {
    return RoundedPolygon.star(
        numVerticesPerRadius = 6,
        radius = 1f,
        innerRadius = 0.76f,
        rounding = CornerRounding(radius = 0.30f, smoothing = 0.55f),
        innerRounding = CornerRounding(radius = 0.24f, smoothing = 0.45f),
    ).normalized()
}

private fun buildNormalizedCookie12Polygon(): RoundedPolygon {
    return RoundedPolygon.star(
        numVerticesPerRadius = 12,
        radius = 1f,
        innerRadius = 0.84f,
        rounding = CornerRounding(radius = 0.12f, smoothing = 0.25f),
        innerRounding = CornerRounding(radius = 0.10f, smoothing = 0.25f),
    ).normalized()
}

private fun buildNormalizedRoundedHexagonPolygon(): RoundedPolygon {
    return RoundedPolygon(
        numVertices = 6,
        radius = 1f,
        centerX = 0f,
        centerY = 0f,
        rounding = CornerRounding(radius = 0.28f, smoothing = 0.45f),
    ).normalized()
}

private fun buildNormalizedSlantedPillPolygon(): RoundedPolygon {
    return RoundedPolygon.rectangle(
        width = 2f,
        height = 1.76f,
        rounding = CornerRounding(radius = 0.86f, smoothing = 0.0f),
    ).rotatedAndScaledNormalized(
        degrees = -45f,
        insetScale = 1.00f,
    )
}

private fun RoundedPolygon.rotatedAndScaledNormalized(
    degrees: Float,
    insetScale: Float,
): RoundedPolygon {
    val normalizedBeforeRotate = normalized()
    val radians = Math.toRadians(degrees.toDouble())
    val cosAngle = cos(radians).toFloat()
    val sinAngle = sin(radians).toFloat()
    val rotated = normalizedBeforeRotate.transformed { x, y ->
        val dx = x - 0.5f
        val dy = y - 0.5f
        TransformResult(
            0.5f + dx * cosAngle - dy * sinAngle,
            0.5f + dx * sinAngle + dy * cosAngle,
        )
    }
    val exactBounds = FloatArray(4)
    rotated.calculateBounds(exactBounds, approximate = false)
    val exactWidth = (exactBounds[2] - exactBounds[0]).coerceAtLeast(0.001f)
    val exactHeight = (exactBounds[3] - exactBounds[1]).coerceAtLeast(0.001f)
    val exactCenterX = (exactBounds[0] + exactBounds[2]) / 2f
    val exactCenterY = (exactBounds[1] + exactBounds[3]) / 2f
    val scale = insetScale / maxOf(exactWidth, exactHeight)
    return rotated.transformed { x, y ->
        TransformResult(
            0.5f + (x - exactCenterX) * scale,
            0.5f + (y - exactCenterY) * scale,
        )
    }
}

/**
 * Static Compose [Shape] backed by a normalized `[0f, 1f]` [RoundedPolygon].
 */
class RoundedPolygonShape(
    private val polygon: RoundedPolygon,
) : Shape {
    private val outlineCache = ConcurrentHashMap<Long, Outline>()

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val sizeKey = size.packedValue
        outlineCache[sizeKey]?.let { return it }
        val androidPath = polygon.toPath()
        scaleNormalizedPathToSize(androidPath, size)
        val outline = Outline.Generic(androidPath.asComposePath())
        if (outlineCache.size < 16) {
            outlineCache.putIfAbsent(sizeKey, outline)
        }
        return outline
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        return other is RoundedPolygonShape && polygon === other.polygon
    }

    override fun hashCode(): Int = System.identityHashCode(polygon)
}

/**
 * Animatable Compose [Shape] that renders a continuous [Morph] contour at [percentage] (`0f..1f`),
 * scaling and centering the normalized `[0f, 1f]` geometry to the exact composable bounds.
 */
class MorphPolygonShape(
    private val morph: Morph,
    private val percentage: Float,
    private val reusablePath: android.graphics.Path? = null,
    private val reusableMatrix: Matrix? = null,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val clamped = percentage.coerceIn(0f, 1f)
        val androidPath = reusablePath?.apply { rewind() } ?: android.graphics.Path()
        morph.toPath(progress = clamped, path = androidPath)
        scaleNormalizedPathToSize(androidPath, size, reusableMatrix)
        return Outline.Generic(androidPath.asComposePath())
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        return other is MorphPolygonShape &&
            morph === other.morph &&
            percentage == other.percentage
    }

    override fun hashCode(): Int {
        var result = System.identityHashCode(morph)
        result = 31 * result + percentage.hashCode()
        return result
    }
}

private fun scaleNormalizedPathToSize(
    androidPath: android.graphics.Path,
    size: Size,
    reusableMatrix: Matrix? = null,
) {
    val minDim = size.minDimension.coerceAtLeast(1f)
    val matrix = (reusableMatrix?.apply { reset() } ?: Matrix()).apply {
        setScale(minDim, minDim)
        postTranslate(
            (size.width - minDim) / 2f,
            (size.height - minDim) / 2f,
        )
    }
    androidPath.transform(matrix)
}

/**
 * Renders unclipped [UnclippedIconLayers] (Android 13+ Material You monochrome layer, separate
 * adaptive background + foreground layers, or legacy full-bleed / dominant-color backdrop +
 * centered glyph) with zero circular pre-clipping and no extra gray backdrop. The parent
 * container applies a single clip for the target shape.
 */
@Composable
internal fun UnclippedIconLayerStack(
    app: AppInfo,
    layers: UnclippedIconLayers?,
    fallbackIcon: ProcessedAppIcon?,
    themedIconsEnabled: Boolean = false,
    isDarkTheme: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val monetBackground = if (isDarkTheme) {
        MaterialTheme.colorScheme.surfaceContainerHighest
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val monetForeground = if (isDarkTheme) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }
    val softFallbackColorFilter = if (themedIconsEnabled) ThemedIconFallbackSaturationFilter else null
    val softFallbackOverlayColor = if (themedIconsEnabled) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDarkTheme) 0.20f else 0.24f)
    } else {
        null
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        when (layers) {
            is UnclippedIconLayers.ThemedMonochrome -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.12f
                            scaleY = 1.12f
                        }
                        .background(monetBackground),
                )
                Image(
                    bitmap = layers.monochrome,
                    contentDescription = stringResource(R.string.cd_app_icon, app.label),
                    contentScale = ContentScale.Crop,
                    colorFilter = ColorFilter.tint(monetForeground, BlendMode.SrcIn),
                    modifier = Modifier.fillMaxSize(),
                )
            }

            is UnclippedIconLayers.Adaptive -> {
                if (layers.background != null) {
                    Image(
                        bitmap = layers.background,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        colorFilter = softFallbackColorFilter,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.12f
                                scaleY = 1.12f
                            },
                    )
                } else {
                    val resolvedBg = if (themedIconsEnabled) {
                        lerp(layers.fallbackBackgroundColor, monetBackground, 0.55f)
                    } else {
                        layers.fallbackBackgroundColor
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.12f
                                scaleY = 1.12f
                            }
                            .background(resolvedBg),
                    )
                }

                if (layers.foreground != null) {
                    Image(
                        bitmap = layers.foreground,
                        contentDescription = stringResource(R.string.cd_app_icon, app.label),
                        contentScale = ContentScale.Crop,
                        colorFilter = softFallbackColorFilter,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                if (softFallbackOverlayColor != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.12f
                                scaleY = 1.12f
                            }
                            .background(softFallbackOverlayColor),
                    )
                }
            }

            is UnclippedIconLayers.LegacySolid -> {
                Image(
                    bitmap = layers.bitmap,
                    contentDescription = stringResource(R.string.cd_app_icon, app.label),
                    contentScale = ContentScale.Crop,
                    colorFilter = softFallbackColorFilter,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.10f
                            scaleY = 1.10f
                        },
                )
                if (softFallbackOverlayColor != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.12f
                                scaleY = 1.12f
                            }
                            .background(softFallbackOverlayColor),
                    )
                }
            }

            is UnclippedIconLayers.LegacyTransparent -> {
                val resolvedBackdrop = if (themedIconsEnabled) {
                    lerp(layers.backgroundColor, monetBackground, 0.65f)
                } else {
                    layers.backgroundColor
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.12f
                            scaleY = 1.12f
                        }
                        .background(resolvedBackdrop),
                )
                Image(
                    bitmap = layers.bitmap,
                    contentDescription = stringResource(R.string.cd_app_icon, app.label),
                    contentScale = ContentScale.Fit,
                    colorFilter = softFallbackColorFilter,
                    modifier = Modifier.fillMaxSize(0.70f),
                )
                if (softFallbackOverlayColor != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.12f
                                scaleY = 1.12f
                            }
                            .background(softFallbackOverlayColor),
                    )
                }
            }

            null -> {
                if (fallbackIcon != null) {
                    when (fallbackIcon.iconType) {
                        IconType.LEGACY_SOLID -> {
                            Image(
                                bitmap = fallbackIcon.bitmap,
                                contentDescription = stringResource(R.string.cd_app_icon, app.label),
                                contentScale = ContentScale.Crop,
                                colorFilter = softFallbackColorFilter,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = 1.12f
                                        scaleY = 1.12f
                                    },
                            )
                        }

                        IconType.LEGACY_TRANSPARENT -> {
                            val baseColor = fallbackIcon.averageColor ?: monetBackground
                            val resolvedBackdrop = if (themedIconsEnabled) {
                                lerp(baseColor, monetBackground, 0.65f)
                            } else {
                                baseColor
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = 1.12f
                                        scaleY = 1.12f
                                    }
                                    .background(resolvedBackdrop),
                            )
                            Image(
                                bitmap = fallbackIcon.bitmap,
                                contentDescription = stringResource(R.string.cd_app_icon, app.label),
                                contentScale = ContentScale.Fit,
                                colorFilter = softFallbackColorFilter,
                                modifier = Modifier.fillMaxSize(0.70f),
                            )
                        }

                        IconType.ADAPTIVE -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = 1.12f
                                        scaleY = 1.12f
                                    }
                                    .background(
                                        if (themedIconsEnabled) {
                                            monetBackground
                                        } else {
                                            fallbackIcon.averageColor
                                                ?: MaterialTheme.colorScheme.primaryContainer
                                        }
                                    ),
                            )
                            Image(
                                bitmap = fallbackIcon.bitmap,
                                contentDescription = stringResource(R.string.cd_app_icon, app.label),
                                contentScale = ContentScale.Crop,
                                colorFilter = softFallbackColorFilter,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    if (softFallbackOverlayColor != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = 1.12f
                                    scaleY = 1.12f
                                }
                                .background(softFallbackOverlayColor),
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.12f
                                scaleY = 1.12f
                            }
                            .background(monetBackground),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IconShapePickerBottomSheet(
    app: AppInfo,
    currentShape: IconShape,
    globalIconShape: IconShape,
    hasCustomOverride: Boolean,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    onSelectShape: (IconShape) -> Unit,
    onResetShape: () -> Unit,
    onDismiss: () -> Unit,
    isDockEdgeWithBackgroundActive: Boolean = false,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val density = LocalDensity.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val enhancedIcons = LocalEnhancedIconsEnabled.current
    val iconBevelEnabled = LocalIconBevelEnabled.current
    val themedIconsEnabled = LocalThemedIconsEnabled.current
    val isDarkTheme = LocalIconBevelDarkTheme.current
    val bevelStrength = LocalIconBevelStrength.current
    val bevelSoftGlowEnabled = LocalIconBevelSoftGlowEnabled.current
    val monetAccentColor = MaterialTheme.colorScheme.primary
    val scrimColor = MaterialTheme.colorScheme.scrim

    // Load raw unclipped AdaptiveIconDrawable / monochrome / legacy layers keyed by
    // (componentKey, themedIconsEnabled, isDarkTheme) so morphing clips the real icon directly.
    var unclippedLayers by remember(app.componentKey, themedIconsEnabled, isDarkTheme) {
        mutableStateOf(
            UnclippedAppIconLoader.getCached(
                componentKey = app.componentKey,
                isThemed = themedIconsEnabled,
                isDarkTheme = isDarkTheme,
            )
        )
    }
    var fallbackIcon by remember(app.componentKey) {
        mutableStateOf(getCachedIcon(app))
    }
    LaunchedEffect(app.componentKey, themedIconsEnabled, isDarkTheme) {
        if (unclippedLayers == null) {
            unclippedLayers = UnclippedAppIconLoader.load(
                context = context,
                app = app,
                isThemed = themedIconsEnabled,
                isDarkTheme = isDarkTheme,
            )
        }
        if (unclippedLayers == null && fallbackIcon == null) {
            fallbackIcon = getCachedIcon(app) ?: loadIcon(app)
        }
    }

    var startShape by remember(app.componentKey) { mutableStateOf(currentShape) }
    var selectedShape by remember(app.componentKey) { mutableStateOf(currentShape) }
    var activeMorph by remember(app.componentKey) {
        val initialPolygon = currentShape.toRoundedPolygon()
        mutableStateOf(Morph(start = initialPolygon, end = initialPolygon))
    }
    val morphProgress = remember(app.componentKey) { Animatable(1f) }
    val rotationZAnim = remember(app.componentKey) { Animatable(0f) }
    val scalePulseAnim = remember(app.componentKey) { Animatable(1f) }
    var activeMorphJob by remember(app.componentKey) { mutableStateOf<Job?>(null) }

    fun triggerMorphTo(nextShape: IconShape) {
        if (nextShape == selectedShape) return
        val previousShape = selectedShape
        val previousPolygon = previousShape.toRoundedPolygon()
        val targetPolygon = nextShape.toRoundedPolygon()
        val rotationImpulse = nextShape.morphRotationImpulseDegrees()

        activeMorphJob?.cancel()
        startShape = previousShape
        activeMorph = Morph(start = previousPolygon, end = targetPolygon)
        selectedShape = nextShape

        // Use UNDISPATCHED so snapTo(0f) executes synchronously before the next draw frame,
        // preventing any 1-frame flash at progress=1f before the morph spring begins.
        activeMorphJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            morphProgress.snapTo(0f)
            rotationZAnim.snapTo(rotationImpulse)
            scalePulseAnim.snapTo(0.92f)

            coroutineScope {
                launch {
                    morphProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = IconShapeMorphSpringSpec,
                    )
                }
                launch {
                    rotationZAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = IconShapeRotationSpringSpec,
                    )
                }
                launch {
                    scalePulseAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = IconShapeScaleSpringSpec,
                    )
                }
            }
        }
    }

    val previewShadowPx = with(density) { 8.dp.toPx() }
    val selectedShapeLabel = stringResource(selectedShape.labelResId())
    val previewDescription = stringResource(
        R.string.cd_icon_shape_preview,
        app.label,
        selectedShapeLabel,
    )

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
        modifier = Modifier.testTag("icon_shape_picker_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header row with title, app subtitle, and Reset button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.icon_shape_sheet_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.icon_shape_sheet_subtitle, app.label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                TextButton(
                    onClick = {
                        RepixelHaptics.performSubtleTick(view, haptic)
                        triggerMorphTo(globalIconShape)
                        onResetShape()
                    },
                    enabled = hasCustomOverride || selectedShape != globalIconShape,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("icon_shape_reset_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = stringResource(R.string.icon_shape_reset),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            // Large live morphing icon preview stage with synchronized Expressive rotation
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("icon_shape_preview_stage"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp, horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    val previewBevelBaseColor = if (themedIconsEnabled) {
                        monetAccentColor
                    } else {
                        unclippedLayers?.bevelDominantColor ?: fallbackIcon?.dominantColor
                    }
                    val previewIsWhiteBorder = !themedIconsEnabled &&
                        (unclippedLayers?.isWhiteBorder ?: fallbackIcon?.isWhiteBorder ?: false)
                    val previewWhiteGlyphColor = if (previewIsWhiteBorder) {
                        unclippedLayers?.bevelWhiteGlyphColor ?: fallbackIcon?.whiteBorderGlyphColor
                    } else {
                        null
                    }
                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .graphicsLayer {
                                val frameProgress = morphProgress.value.coerceIn(0f, 1f)
                                val currentOpticalScale = lerpFloat(
                                    start = startShape.visualScale,
                                    stop = selectedShape.visualScale,
                                    fraction = frameProgress,
                                )
                                val frameScale = scalePulseAnim.value * currentOpticalScale
                                rotationZ = rotationZAnim.value
                                scaleX = frameScale
                                scaleY = frameScale
                                shadowElevation = if (enhancedIcons && (frameProgress <= 0.001f || frameProgress >= 0.999f)) {
                                    previewShadowPx
                                } else {
                                    0f
                                }
                                ambientShadowColor = scrimColor.copy(alpha = 0.22f)
                                spotShadowColor = scrimColor.copy(alpha = 0.28f)
                                shape = when {
                                    frameProgress <= 0.001f -> startShape.toComposeShape()
                                    frameProgress >= 0.999f -> selectedShape.toComposeShape()
                                    else -> MorphPolygonShape(
                                        morph = activeMorph,
                                        percentage = frameProgress,
                                    )
                                }
                                clip = true
                            }
                            .morphingIconBevelOverlay(
                                enabled = iconBevelEnabled && (unclippedLayers != null || fallbackIcon != null),
                                startShape = startShape,
                                endShape = selectedShape,
                                activeMorph = activeMorph,
                                progressProvider = { morphProgress.value },
                                isDarkTheme = isDarkTheme,
                                strength = bevelStrength,
                                softGlowEnabled = bevelSoftGlowEnabled,
                                baseColor = previewBevelBaseColor,
                                monetAccentColor = monetAccentColor,
                                isThemed = themedIconsEnabled,
                                darkBevelOpacity = LocalDebugFlags.current.iconDarkBevelOpacity,
                                isWhiteBorder = previewIsWhiteBorder,
                                whiteBorderGlyphColor = previewWhiteGlyphColor,
                            )
                            .semantics {
                                contentDescription = previewDescription
                            }
                            .testTag("icon_shape_live_preview"),
                        contentAlignment = Alignment.Center,
                    ) {
                        UnclippedIconLayerStack(
                            app = app,
                            layers = unclippedLayers,
                            fallbackIcon = fallbackIcon,
                            themedIconsEnabled = themedIconsEnabled,
                            isDarkTheme = isDarkTheme,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        AnimatedContent(
                            targetState = selectedShapeLabel,
                            transitionSpec = {
                                fadeIn(animationSpec = tween(160)) togetherWith
                                    fadeOut(animationSpec = tween(120))
                            },
                            label = "selected_shape_label",
                        ) { label ->
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                                    .testTag("icon_shape_preview_label"),
                            )
                        }
                    }
                }
            }

            // 2x3 grid of selectable shapes
            val shapeRows = remember { IconShape.entries.chunked(3) }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                shapeRows.forEach { rowShapes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowShapes.forEach { shape ->
                            val isShapeDisabled = isDockEdgeWithBackgroundActive &&
                                shape in DISALLOWED_DOCK_EDGE_SHAPES
                            val isSelected = !isShapeDisabled && shape == selectedShape
                            IconShapeGridOption(
                                shape = shape,
                                selected = isSelected,
                                enabled = !isShapeDisabled,
                                onClick = {
                                    if (!isShapeDisabled) {
                                        RepixelHaptics.performSubtleTick(view, haptic)
                                        triggerMorphTo(shape)
                                        onSelectShape(shape)
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(3 - rowShapes.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            if (isDockEdgeWithBackgroundActive) {
                Text(
                    text = stringResource(R.string.icon_shape_dock_edge_restriction_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .testTag("icon_shape_dock_edge_hint"),
                )
            }
        }
    }
}

@Composable
private fun IconShapeGridOption(
    shape: IconShape,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(shape.labelResId())
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        animationSpec = tween(180),
        label = "shape_option_container",
    )
    val glyphColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
        },
        animationSpec = tween(180),
        label = "shape_option_glyph",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(180),
        label = "shape_option_text",
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        modifier = modifier
            .defaultMinSize(minHeight = 88.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .semantics {
                this.selected = selected
                this.role = Role.RadioButton
            }
            .testTag("icon_shape_option_${shape.name.lowercase()}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .graphicsLayer {
                        scaleX = shape.visualScale
                        scaleY = shape.visualScale
                        clip = false
                    }
                    .clip(shape.toComposeShape())
                    .background(glyphColor),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
