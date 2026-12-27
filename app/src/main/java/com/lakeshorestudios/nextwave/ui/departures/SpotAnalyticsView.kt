package com.lakeshorestudios.nextwave.ui.departures

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Waves
import com.lakeshorestudios.nextwave.data.api.WaterLevelHistoryApi
import com.lakeshorestudios.nextwave.data.models.AverageWaterLevels
import com.lakeshorestudios.nextwave.data.models.Departure
import com.lakeshorestudios.nextwave.data.models.SunTimes
import com.lakeshorestudios.nextwave.data.models.SurfSession
import com.lakeshorestudios.nextwave.data.models.SurfSessions
import com.lakeshorestudios.nextwave.data.models.WaterLevelPoint
import com.lakeshorestudios.nextwave.data.models.WaterLevelStats
import com.lakeshorestudios.nextwave.ui.theme.NextWaveColors
import kotlinx.coroutines.CancellationException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Water level history of the lake and the best surf sessions of the selected day,
 * like iOS WaveAnalyticsView.
 */
@Composable
fun SpotAnalyticsView(
    lakeName: String,
    departures: List<Departure>,
    sunTimes: SunTimes,
    modifier: Modifier = Modifier
) {
    var history by remember(lakeName) { mutableStateOf(emptyList<WaterLevelPoint>()) }
    LaunchedEffect(lakeName) {
        if (lakeName.isBlank()) return@LaunchedEffect
        try {
            history = WaterLevelHistoryApi.history(lakeName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The section stays hidden; surf sessions work without it
            android.util.Log.e("SpotAnalytics", "Error loading water levels of $lakeName: ${e.message}")
        }
    }
    val sessions = remember(departures, sunTimes) { SurfSessions.best(departures, sunTimes) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (history.isNotEmpty()) {
            WaterLevelSection(history, lakeName)
            Spacer(Modifier)
        }

        if (sessions.isEmpty()) {
            SectionTitle("No Good Surf Sessions")
            AnalyticsCard {
                Text(
                    text = "Not enough waves in this time period for a good surf session. " +
                        "A good session needs at least 3 waves within a reasonable time frame.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            SurfSessionsSection(departures, sessions, sunTimes)
        }
    }
}

@Composable
private fun SurfSessionsSection(departures: List<Departure>, sessions: List<SurfSession>, sunTimes: SunTimes) {
    val best = sessions.first()

    SectionTitle("Best Surf Sessions")
    Subtitle("Wave Timeline")
    AnalyticsCard(contentPadding = 0) {
        WaveTimelineChart(departures, best, sunTimes)
    }
    Text(
        text = "All waves for this spot, recommended session highlighted in yellow",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Subtitle("Recommended Session")
    AnalyticsCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Star, contentDescription = null, tint = Color(0xFFFFC107), modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text(best.timeRange(), style = MaterialTheme.typography.titleLarge)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Lucide.Waves,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${best.waves.size} waves • ${best.durationMinutes}min session",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (sessions.size > 1) {
        Subtitle("Alternative Sessions")
        sessions.drop(1).forEach { session ->
            AnalyticsCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(session.timeRange(), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = "${session.durationMinutes}min session",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "${session.waves.size} waves",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun WaterLevelSection(history: List<WaterLevelPoint>, lakeName: String) {
    val stats = remember(history, lakeName) { WaterLevelStats.of(history, AverageWaterLevels.average(lakeName)) }

    SectionTitle("Water Level")
    AnalyticsCard {
        WaterLevelChart(history, stats)
        if (history.size < 7) {
            Text(
                text = "Not enough data yet",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Current", stats.current.meters(), Modifier.weight(1f))
            StatTile("Median", stats.reference.meters(), Modifier.weight(1f), showsDashedLine = true)
            StatTile("vs. median", stats.toReference.difference(), Modifier.weight(1f))
            StatTile("24h", stats.sinceYesterday.difference(), Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatTile(title: String, value: String, modifier: Modifier, showsDashedLine: Boolean = false) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            if (showsDashedLine) DashedLineSwatch()
        }
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

private fun Double?.meters(): String = this?.let { String.format(Locale.US, "%.2f", it) } ?: "–"

private fun Double?.difference(): String = this?.let(AverageWaterLevels::formatDifference) ?: "–"

private fun SurfSession.timeRange(): String = "${formatTime(start)} - ${formatTime(end)}"

internal fun formatTime(date: Date): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)

@Composable
private fun SectionTitle(text: String) =
    Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

@Composable
private fun Subtitle(text: String) =
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

@Composable
private fun AnalyticsCard(contentPadding: Int = 16, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = NextWaveColors.cardBackground),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(contentPadding.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}
