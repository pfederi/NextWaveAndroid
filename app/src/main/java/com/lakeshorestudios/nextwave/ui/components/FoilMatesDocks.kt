package com.lakeshorestudios.nextwave.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.ArrowUpRight
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Lucide
import com.lakeshorestudios.nextwave.R
import com.lakeshorestudios.nextwave.data.api.FoilDocksApiClient
import com.lakeshorestudios.nextwave.data.models.FoilDock
import com.lakeshorestudios.nextwave.data.models.Station
import com.lakeshorestudios.nextwave.ui.theme.NextWaveColors
import kotlinx.coroutines.CancellationException

private sealed interface DocksState {
    data object Loading : DocksState
    data class Loaded(val docks: List<FoilDock>) : DocksState
    data object Unavailable : DocksState
}

/**
 * The Foil Mates entry of a station, as on iOS: a row when there are docks nearby, a plain
 * Foil Mates banner when their data isn't available, otherwise nothing.
 */
@Composable
fun FoilMatesStationEntry(station: Station, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var state by remember(station.id) { mutableStateOf<DocksState>(DocksState.Loading) }
    var showSheet by remember(station.id) { mutableStateOf(false) }

    LaunchedEffect(station.id) {
        state = try {
            DocksState.Loaded(
                FoilDocksApiClient.getInstance().getNearbyDocks(station.latitude, station.longitude)
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("FoilMatesDocks", "Error loading docks for ${station.name}: ${e.message}")
            DocksState.Unavailable
        }
    }

    when (val current = state) {
        DocksState.Loading -> Unit
        DocksState.Unavailable -> FoilMatesRow(
            title = "Find nearby docks",
            detail = "Foil Mates",
            trailingIcon = Lucide.ArrowUpRight,
            onClick = { openFoilMates(context) },
            modifier = modifier
        )
        is DocksState.Loaded -> {
            val docks = current.docks
            if (docks.isNotEmpty()) {
                FoilMatesRow(
                    title = if (docks.size == 1) "1 foil dock nearby" else "${docks.size} foil docks nearby",
                    detail = "closest ${docks.first().formattedDistance}",
                    trailingIcon = Lucide.ChevronRight,
                    onClick = { showSheet = true },
                    modifier = modifier
                )
                if (showSheet) {
                    FoilMatesDocksSheet(docks, station.name, onDismiss = { showSheet = false })
                }
            }
        }
    }
}

/** One compact line: small Foil Mates icon, a short label and a trailing glyph */
@Composable
private fun FoilMatesRow(
    title: String,
    detail: String,
    trailingIcon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(textColor.copy(alpha = 0.06f))
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FoilMatesIcon(24)
        Spacer(Modifier.width(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1
        )
        Text(
            text = " · $detail",
            style = MaterialTheme.typography.bodyMedium,
            color = textColor.copy(alpha = 0.7f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(trailingIcon, contentDescription = null, tint = textColor.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FoilMatesDocksSheet(docks: List<FoilDock>, stationName: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val secondaryTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = NextWaveColors.mainBackground) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FoilMatesIcon(40)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Foil docks nearby",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Near $stationName · from the Foil Mates community",
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryTextColor
                    )
                }
            }

            docks.forEach { dock ->
                FoilDockCard(dock, onOpen = dock.spotUrl?.let { url -> { openUrl(context, url) } })
            }

            Text(
                text = "You can hide this in Settings › Display Options",
                style = MaterialTheme.typography.bodySmall,
                color = secondaryTextColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FoilDockCard(dock: FoilDock, onOpen: (() -> Unit)?) {
    val accentColor = MaterialTheme.colorScheme.primary
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = onOpen != null) { onOpen?.invoke() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = NextWaveColors.cardBackground)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row {
                Text(
                    text = dock.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = dock.formattedDistance,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accentColor
                )
            }

            if (dock.featureLabels.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    dock.featureLabels.forEach { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(accentColor.copy(alpha = 0.1f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (onOpen != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Open in Foil Mates", style = MaterialTheme.typography.bodyMedium, color = accentColor)
                    Spacer(Modifier.width(5.dp))
                    Icon(Lucide.ArrowUpRight, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun FoilMatesIcon(size: Int) {
    Image(
        painter = painterResource(R.drawable.foilmates_icon),
        contentDescription = null,
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape((size / 4).dp))
    )
}

/** Opens the Foil Mates app, or its Play Store page when it isn't installed */
private fun openFoilMates(context: Context) {
    if (!openUrl(context, "foilmates://")) {
        openUrl(context, "https://play.google.com/store/apps/details?id=com.rixxsol.foilup.foilup")
    }
}

private fun openUrl(context: Context, url: String): Boolean = try {
    // Own task, so returning to NextWave shows NextWave and not Foil Mates on top of it
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (e: ActivityNotFoundException) {
    false
}
