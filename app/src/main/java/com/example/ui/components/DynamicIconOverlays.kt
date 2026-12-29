package com.example.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AppInfo
import com.example.model.DynamicIconType
import com.example.ui.theme.GoogleSansFlexFontFamily
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val LocalDynamicIconsEnabled = compositionLocalOf { false }

/**
 * Enforces the strict priority hierarchy for dynamic icons:
 * 1. Manual per-app override from the context menu always wins -> [DynamicIconType.NONE]
 * 2. Global toggle disabled -> [DynamicIconType.NONE] (no receiver or coroutine composed)
 * 3. Automatic dynamic overlay matching [AppInfo.dynamicIconType]
 */
fun resolveActiveDynamicIconType(
    app: AppInfo,
    dynamicIconsEnabled: Boolean,
    hasManualOverride: Boolean,
): DynamicIconType {
    if (hasManualOverride) return DynamicIconType.NONE
    if (!dynamicIconsEnabled) return DynamicIconType.NONE
    return app.dynamicIconType
}

internal fun currentDayOfMonth(): Int {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        LocalDate.now().dayOfMonth
    } else {
        Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
    }
}

@Immutable
internal data class DynamicClockTime(
    val hour: Int,
    val minute: Int,
    val second: Int,
)

internal fun currentDynamicClockTime(): DynamicClockTime {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val now = LocalTime.now()
        DynamicClockTime(
            hour = now.hour,
            minute = now.minute,
            second = now.second,
        )
    } else {
        val cal = Calendar.getInstance()
        DynamicClockTime(
            hour = cal.get(Calendar.HOUR_OF_DAY),
            minute = cal.get(Calendar.MINUTE),
            second = cal.get(Calendar.SECOND),
        )
    }
}

/**
 * Renders the live Clock or Calendar surface inside the parent's REI-clipped / morphing container.
 * Must only be composed when [dynamicType] != [DynamicIconType.NONE] so that disabled or overridden
 * icons never allocate timers or broadcast receivers.
 */
@Composable
internal fun DynamicIconLayerContent(
    appLabel: String,
    dynamicType: DynamicIconType,
    iconSize: Dp,
    themedIconsEnabled: Boolean,
    isDarkTheme: Boolean,
    showSeconds: Boolean,
    modifier: Modifier = Modifier,
) {
    when (dynamicType) {
        DynamicIconType.CLOCK -> {
            ClockDynamicOverlay(
                appLabel = appLabel,
                themedIconsEnabled = themedIconsEnabled,
                isDarkTheme = isDarkTheme,
                showSeconds = showSeconds,
                modifier = modifier,
            )
        }
        DynamicIconType.CALENDAR -> {
            CalendarDynamicOverlay(
                appLabel = appLabel,
                iconSize = iconSize,
                themedIconsEnabled = themedIconsEnabled,
                isDarkTheme = isDarkTheme,
                modifier = modifier,
            )
        }
        DynamicIconType.NONE -> Unit
    }
}

/**
 * Isolated live Calendar icon face.
 * Listens for [Intent.ACTION_DATE_CHANGED], [Intent.ACTION_TIME_CHANGED], and
 * [Intent.ACTION_TIMEZONE_CHANGED] via [DisposableEffect] without touching the icon cache.
 */
@Composable
internal fun CalendarDynamicOverlay(
    appLabel: String,
    iconSize: Dp,
    themedIconsEnabled: Boolean,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var dayOfMonth by remember { mutableIntStateOf(currentDayOfMonth()) }

    DisposableEffect(context) {
        dayOfMonth = currentDayOfMonth()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val updatedDay = currentDayOfMonth()
                if (updatedDay != dayOfMonth) {
                    dayOfMonth = updatedDay
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(receiver, filter)
        }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    val bodyBackgroundColor = when {
        themedIconsEnabled && isDarkTheme -> colorScheme.surfaceContainerHighest
        themedIconsEnabled -> colorScheme.primaryContainer
        isDarkTheme -> colorScheme.surfaceContainerHigh
        else -> colorScheme.surfaceContainerLowest
    }
    val headerStripColor = when {
        themedIconsEnabled && isDarkTheme -> colorScheme.primary.copy(alpha = 0.22f)
        themedIconsEnabled -> colorScheme.onPrimaryContainer.copy(alpha = 0.14f)
        else -> colorScheme.primary
    }
    val dayTextColor = when {
        themedIconsEnabled && isDarkTheme -> colorScheme.primary
        themedIconsEnabled -> colorScheme.onPrimaryContainer
        else -> colorScheme.onSurface
    }

    val density = LocalDensity.current
    // Proportional scale tied to iconSize (SMALL 52-56dp, MEDIUM 60-64dp, LARGE 68-72dp)
    // using density-independent icon pixel height so numerals never overflow REI shapes.
    val dayFontSizeSp = remember(iconSize, density) {
        val px = with(density) { (iconSize * 0.42f).toPx() }
        (px / (density.density * density.fontScale).coerceAtLeast(0.01f)).sp
    }
    val contentDesc = stringResource(R.string.cd_app_icon, appLabel)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bodyBackgroundColor)
            .semantics { contentDescription = contentDesc }
            .testTag("dynamic_calendar_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.27f)
                    .background(headerStripColor),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.73f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = dayOfMonth.toString(),
                    style = TextStyle(
                        fontFamily = GoogleSansFlexFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = dayFontSizeSp,
                        lineHeight = dayFontSizeSp,
                        letterSpacing = (-0.5).sp,
                        textAlign = TextAlign.Center,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    color = dayTextColor,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.testTag("dynamic_calendar_day_text"),
                )
            }
        }
    }
}

/**
 * Isolated live Clock icon face.
 * Keeps its own [DynamicClockTime] state updated inside [LaunchedEffect] so only this single
 * composable recomposes on time ticks (every second on Home when [showSeconds] is true,
 * or once per minute in the App Drawer when [showSeconds] is false).
 */
@Composable
internal fun ClockDynamicOverlay(
    appLabel: String,
    themedIconsEnabled: Boolean,
    isDarkTheme: Boolean,
    showSeconds: Boolean,
    modifier: Modifier = Modifier,
) {
    var clockTime by remember { mutableStateOf(currentDynamicClockTime()) }

    LaunchedEffect(showSeconds) {
        while (true) {
            clockTime = currentDynamicClockTime()
            val nowMs = System.currentTimeMillis()
            val delayMs = if (showSeconds) {
                (1_000L - (nowMs % 1_000L)).coerceAtLeast(50L)
            } else {
                (60_000L - (nowMs % 60_000L)).coerceAtLeast(250L)
            }
            delay(delayMs)
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    val dialBackgroundColor = when {
        themedIconsEnabled && isDarkTheme -> colorScheme.surfaceContainerHighest
        themedIconsEnabled -> colorScheme.primaryContainer
        isDarkTheme -> colorScheme.surfaceContainerHigh
        else -> colorScheme.surfaceContainerLowest
    }
    val hourHandColor = when {
        themedIconsEnabled && isDarkTheme -> colorScheme.primary
        themedIconsEnabled -> colorScheme.onPrimaryContainer
        else -> colorScheme.onSurface
    }
    val minuteHandColor = when {
        themedIconsEnabled && isDarkTheme -> colorScheme.primary.copy(alpha = 0.85f)
        themedIconsEnabled -> colorScheme.onPrimaryContainer.copy(alpha = 0.84f)
        else -> colorScheme.onSurface.copy(alpha = 0.82f)
    }
    val tickColor = hourHandColor.copy(alpha = 0.24f)
    val cardinalTickColor = hourHandColor.copy(alpha = 0.42f)
    val secondHandColor: Color = colorScheme.primary
    val centerCapColor = if (showSeconds) secondHandColor else hourHandColor
    val contentDesc = stringResource(R.string.cd_app_icon, appLabel)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(dialBackgroundColor)
            .semantics { contentDescription = contentDesc }
            .testTag("dynamic_clock_overlay"),
    ) {
        val minDim = size.minDimension
        val center = Offset(size.width / 2f, size.height / 2f)

        // Subtle 12-hour dial ticks kept inside the safe REI inner radius (0.37f)
        val outerTickRadius = minDim * 0.37f
        for (index in 0 until 12) {
            val isCardinal = index % 3 == 0
            val angleRad = ((index * 30f) - 90f) * (PI / 180.0)
            val cosA = cos(angleRad).toFloat()
            val sinA = sin(angleRad).toFloat()
            val innerTickRadius = minDim * if (isCardinal) 0.315f else 0.335f
            drawLine(
                color = if (isCardinal) cardinalTickColor else tickColor,
                start = Offset(center.x + cosA * innerTickRadius, center.y + sinA * innerTickRadius),
                end = Offset(center.x + cosA * outerTickRadius, center.y + sinA * outerTickRadius),
                strokeWidth = minDim * if (isCardinal) 0.036f else 0.022f,
                cap = StrokeCap.Round,
            )
        }

        val minuteFraction = clockTime.minute + if (showSeconds) clockTime.second / 60f else 0f
        val hourAngleDeg = ((clockTime.hour % 12) + minuteFraction / 60f) * 30f - 90f
        val minuteAngleDeg = minuteFraction * 6f - 90f

        // Hour hand
        val hourRad = hourAngleDeg * (PI / 180.0)
        val hourLength = minDim * 0.21f
        drawLine(
            color = hourHandColor,
            start = center,
            end = Offset(
                x = center.x + cos(hourRad).toFloat() * hourLength,
                y = center.y + sin(hourRad).toFloat() * hourLength,
            ),
            strokeWidth = minDim * 0.088f,
            cap = StrokeCap.Round,
        )

        // Minute hand
        val minuteRad = minuteAngleDeg * (PI / 180.0)
        val minuteLength = minDim * 0.31f
        drawLine(
            color = minuteHandColor,
            start = center,
            end = Offset(
                x = center.x + cos(minuteRad).toFloat() * minuteLength,
                y = center.y + sin(minuteRad).toFloat() * minuteLength,
            ),
            strokeWidth = minDim * 0.064f,
            cap = StrokeCap.Round,
        )

        // Optional thin second hand (Home screen / Dock)
        if (showSeconds) {
            val secondAngleDeg = clockTime.second * 6f - 90f
            val secondRad = secondAngleDeg * (PI / 180.0)
            val cosS = cos(secondRad).toFloat()
            val sinS = sin(secondRad).toFloat()
            val secondLength = minDim * 0.33f
            val tailLength = minDim * 0.075f
            drawLine(
                color = secondHandColor,
                start = Offset(
                    x = center.x - cosS * tailLength,
                    y = center.y - sinS * tailLength,
                ),
                end = Offset(
                    x = center.x + cosS * secondLength,
                    y = center.y + sinS * secondLength,
                ),
                strokeWidth = minDim * 0.028f,
                cap = StrokeCap.Round,
            )
        }

        // Center pivot cap
        drawCircle(
            color = centerCapColor,
            radius = minDim * 0.052f,
            center = center,
        )
        drawCircle(
            color = dialBackgroundColor,
            radius = minDim * 0.018f,
            center = center,
        )
    }
}
