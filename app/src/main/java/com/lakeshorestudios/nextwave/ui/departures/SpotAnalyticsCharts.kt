package com.lakeshorestudios.nextwave.ui.departures

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Sunrise
import com.composables.icons.lucide.Sunset
import com.lakeshorestudios.nextwave.data.models.Departure
import com.lakeshorestudios.nextwave.data.models.SunTimes
import com.lakeshorestudios.nextwave.data.models.SurfSession
import com.lakeshorestudios.nextwave.data.models.WaterLevelPoint
import com.lakeshorestudios.nextwave.data.models.WaterLevelStats
import com.lakeshorestudios.nextwave.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val dash = floatArrayOf(4f, 4f)

/** Line of the daily levels with the long-term average as a dashed line */
@Composable
internal fun WaterLevelChart(history: List<WaterLevelPoint>, stats: WaterLevelStats) {
    val lineColor = MaterialTheme.colorScheme.primary
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 10.sp, color = labelColor)
    val dateFormat = remember { DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH) }

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(130.dp)
            .semantics { contentDescription = "Water level of the last 40 days" }
    ) {
        val plotHeight = size.height - 16.dp.toPx()
        val range = stats.chartRange
        val first = history.first().date
        val days = ChronoUnit.DAYS.between(first, history.last().date).coerceAtLeast(1)
        fun x(point: WaterLevelPoint) = size.width * ChronoUnit.DAYS.between(first, point.date) / days
        fun y(level: Double) =
            (plotHeight * (range.endInclusive - level) / (range.endInclusive - range.start)).toFloat()

        stats.reference?.let { reference ->
            drawLine(
                color = labelColor,
                start = Offset(0f, y(reference)),
                end = Offset(size.width, y(reference)),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(dash.map { it * density }.toFloatArray())
            )
        }

        if (history.size == 1) {
            drawCircle(lineColor, 3.dp.toPx(), Offset(size.width / 2, y(history.first().levelMeters)))
        } else {
            val path = Path()
            history.forEachIndexed { index, point ->
                if (index == 0) path.moveTo(x(point), y(point.levelMeters))
                else path.lineTo(x(point), y(point.levelMeters))
            }
            drawPath(path, lineColor, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        drawText(textMeasurer, history.first().date.format(dateFormat), Offset(0f, plotHeight + 2.dp.toPx()), labelStyle)
        val last = textMeasurer.measure(history.last().date.format(dateFormat), labelStyle)
        drawText(last, topLeft = Offset(size.width - last.size.width, plotHeight + 2.dp.toPx()))
    }
}

/** Legend for the dashed average line of the chart */
@Composable
internal fun DashedLineSwatch() {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(Modifier.size(width = 12.dp, height = 1.dp)) {
        drawLine(
            color, Offset(0f, center.y), Offset(size.width, center.y), 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3 * density, 2 * density))
        )
    }
}

private const val HOUR_MS = 60 * 60 * 1000L
private val hourWidth = 120.dp
private val timelineHeight = 104.dp
private val axisHeight = 20.dp

/**
 * All waves of the day on a scrollable time axis, with night and twilight shaded and the
 * recommended session highlighted
 */
@Composable
internal fun WaveTimelineChart(departures: List<Departure>, session: SurfSession, sunTimes: SunTimes) {
    val waves = remember(departures) { departures.sortedBy { it.departureDateTime } }
    val start = startOfHour(waves.first().departureDateTime)
    val lastEvent = maxOf(waves.last().departureDateTime.time, sunTimes.civilTwilightEnd.time)
    val hours = ((lastEvent - start + HOUR_MS - 1) / HOUR_MS).toInt().coerceAtLeast(1)

    fun position(date: Date): Dp = hourWidth * ((date.time - start).toFloat() / HOUR_MS)

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            now = System.currentTimeMillis()
        }
    }

    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    LaunchedEffect(start) {
        // The width is only known after the first layout
        val viewportWidth = snapshotFlow { scrollState.viewportSize }.first { it > 0 }
        val hourWidthPx = with(density) { hourWidth.toPx() }
        scrollState.animateScrollTo(
            timelineScrollOffset(waves.first().departureDateTime, Date(), hourWidthPx, viewportWidth.toFloat())
        )
    }

    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val waveColor = MaterialTheme.colorScheme.primary
    val nightColor = Color(0xFF2196F3).copy(alpha = if (LocalIsDarkTheme.current) 0.3f else 0.12f)
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 10.sp, color = labelColor)

    Box(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .semantics {
                contentDescription = "${waves.size} waves, recommended session from " +
                    "${formatTime(session.start)} to ${formatTime(session.end)}"
            }
    ) {
        Canvas(Modifier.width(hourWidth * hours).height(timelineHeight)) {
            val plot = Size(size.width, size.height - axisHeight.toPx())
            fun x(date: Date) = position(date).toPx()

            drawNight(x(sunTimes.civilTwilightBegin), x(sunTimes.sunrise), x(sunTimes.sunset), x(sunTimes.civilTwilightEnd), plot, nightColor)

            drawRect(
                Color(0xFFFFEB3B).copy(alpha = 0.2f),
                Offset(x(session.start), 0f),
                Size(x(session.end) - x(session.start), plot.height)
            )

            repeat(hours) { hour ->
                val left = hourWidth.toPx() * hour
                drawLine(gridColor, Offset(left, 0f), Offset(left, plot.height), 1.dp.toPx())
                drawText(textMeasurer, formatTime(Date(start + hour * HOUR_MS)), Offset(left + 3.dp.toPx(), plot.height + 3.dp.toPx()), labelStyle)
            }

            val middle = plot.height * 0.4f
            waves.forEachIndexed { index, wave ->
                val center = Offset(x(wave.departureDateTime), middle)
                val isInSession = wave.departureDateTime in session.start..session.end
                drawCircle(if (isInSession) waveColor else labelColor, 4.dp.toPx(), center)
                // Alternating above and below, so close waves don't overlap
                drawCenteredText(textMeasurer, formatTime(wave.departureDateTime), center, if (index % 2 == 0) -14.dp.toPx() else 14.dp.toPx(), labelStyle)
            }

            if (now in waves.first().departureDateTime.time..lastEvent) {
                drawLine(Color.Red, Offset(x(Date(now)), 0f), Offset(x(Date(now)), plot.height), 2.dp.toPx())
            }
        }

        SunIcon(Lucide.Sunrise, "Sunrise", sunTimes.sunrise, start, position(sunTimes.sunrise))
        SunIcon(Lucide.Sunset, "Sunset", sunTimes.sunset, start, position(sunTimes.sunset))
    }
}

@Composable
private fun SunIcon(icon: ImageVector, label: String, time: Date, chartStart: Long, position: Dp) {
    if (time.time < chartStart) return
    Icon(
        imageVector = icon,
        contentDescription = "$label ${formatTime(time)}",
        tint = Color(0xFFFF9800),
        modifier = Modifier
            .offset(x = position - 8.dp, y = timelineHeight - axisHeight - 20.dp)
            .size(16.dp)
    )
}

/** Shades the night and fades over twilight; positions left of the chart are cut off */
private fun DrawScope.drawNight(dawn: Float, sunrise: Float, sunset: Float, dusk: Float, plot: Size, color: Color) {
    fun shade(from: Float, to: Float, brush: Brush) {
        val left = from.coerceIn(0f, plot.width)
        val right = to.coerceIn(0f, plot.width)
        if (right > left) drawRect(brush, Offset(left, 0f), Size(right - left, plot.height))
    }
    val clear = color.copy(alpha = 0f)
    shade(0f, dawn, Brush.horizontalGradient(listOf(color, color)))
    shade(dawn, sunrise, Brush.horizontalGradient(listOf(color, clear), dawn, sunrise))
    shade(sunset, dusk, Brush.horizontalGradient(listOf(clear, color), sunset, dusk))
    shade(dusk, plot.width, Brush.horizontalGradient(listOf(color, color)))
}

private fun DrawScope.drawCenteredText(measurer: TextMeasurer, text: String, center: Offset, dy: Float, style: TextStyle) {
    val layout = measurer.measure(text, style)
    drawText(layout, topLeft = Offset(center.x - layout.size.width / 2f, center.y + dy - layout.size.height / 2f))
}

/** Scroll offset in pixels that centres the current time; other days start at the beginning, like iOS */
internal fun timelineScrollOffset(firstWave: Date, now: Date, hourWidth: Float, viewportWidth: Float): Int {
    val zone = ZoneId.systemDefault()
    if (firstWave.toInstant().atZone(zone).toLocalDate() != now.toInstant().atZone(zone).toLocalDate()) return 0
    val position = (now.time - startOfHour(firstWave)).toFloat() / HOUR_MS * hourWidth
    return (position - viewportWidth / 2).roundToInt().coerceAtLeast(0)
}

private fun startOfHour(date: Date): Long = date.time / HOUR_MS * HOUR_MS
