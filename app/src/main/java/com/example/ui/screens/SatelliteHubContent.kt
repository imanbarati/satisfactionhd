package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PlayableTrack
import com.example.data.model.RadioHardwareStatus
import com.example.data.model.SatelliteAudioFeed
import com.example.data.model.SatelliteGroup
import com.example.data.model.SatelliteObject
import com.example.data.network.OPEN_SATELLITE_AUDIO_FEEDS
import com.example.ui.AsyncState
import com.example.ui.components.AnimatedSpectrumBars
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErrorStatePanel
import com.example.ui.components.MetadataPill
import com.example.ui.components.VoiceSearchIconButton
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val SATNOGS_URL = "https://network.satnogs.org/"
private const val WEBSDR_URL = "http://www.websdr.org/"

fun LazyListScope.satelliteHubItems(
    selectedGroup: SatelliteGroup,
    satelliteFilterQuery: String,
    satellitesState: AsyncState<List<SatelliteObject>>,
    hardwareStatus: RadioHardwareStatus,
    currentTrackId: String?,
    isPlaying: Boolean,
    context: Context,
    onSelectGroup: (SatelliteGroup) -> Unit,
    onFilterQueryChange: (String) -> Unit,
    onRetrySatellites: () -> Unit,
    onPlaySatAudio: (List<PlayableTrack>, Int) -> Unit,
) {
    // Animated Orbital Radar Hero Card (Starlink, SmallSats, CubeSats, ISS)
    item(key = "sat_radar_hero") {
        val loadedCount = (satellitesState as? AsyncState.Success)?.data?.size ?: 0
        val satPoints = (satellitesState as? AsyncState.Success)?.data.orEmpty().take(28)

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(22.dp)
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF0E1722),
                                Color(0xFF13222A),
                                Color(0xFF12161E)
                            )
                        )
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MetadataPill(
                        text = stringResource(R.string.sat_hub_eyebrow),
                        containerColor = Color(0xFF123531),
                        contentColor = Color(0xFF9BF2E4)
                    )
                    MetadataPill(
                        text = hardwareStatus.networkTransportLabel,
                        containerColor = if (hardwareStatus.isSatelliteTransport) {
                            Color(0xFFE89B3C)
                        } else {
                            Color(0xCC1C222D)
                        },
                        contentColor = if (hardwareStatus.isSatelliteTransport) {
                            Color(0xFF0E1014)
                        } else {
                            Color(0xFFF2EFE9)
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SatelliteOrbitalRadarCanvas(
                        satellites = satPoints,
                        modifier = Modifier.size(96.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedGroup.label,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color(0xFFF2EFE9)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = selectedGroup.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFC5CFD8)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (loadedCount > 0) {
                                "Live CelesTrak GP feed · $loadedCount active orbiters tracked"
                            } else {
                                "Live NORAD/CelesTrak orbital telemetry & space audio"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFE89B3C)
                        )
                    }
                }

                // Open Ground Station & WebSDR Quick Launchers
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(SATNOGS_URL))
                                .apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("open_satnogs_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("SatNOGS", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(WEBSDR_URL))
                                .apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("open_websdr_button")
                    ) {
                        Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("WebSDR", maxLines = 1)
                    }
                }
            }
        }
    }

    // Playable Live Space, NASA & Satellite Comms Audio Feeds
    item(key = "sat_audio_feeds_header") {
        Text(
            text = stringResource(R.string.sat_live_audio_header),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }

    val playableSatFeeds = OPEN_SATELLITE_AUDIO_FEEDS.map { it.toPlayableTrack() }
    items(OPEN_SATELLITE_AUDIO_FEEDS.indices.toList(), key = { idx -> OPEN_SATELLITE_AUDIO_FEEDS[idx].id }) { idx ->
        val feed = OPEN_SATELLITE_AUDIO_FEEDS[idx]
        val isCurrent = currentTrackId == playableSatFeeds[idx].id
        SatelliteAudioCard(
            feed = feed,
            isCurrent = isCurrent,
            isPlaying = isPlaying && isCurrent,
            onPlay = { onPlaySatAudio(playableSatFeeds, idx) },
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }

    // Constellation Selector Chips: Starlink | SmallSats | Space Stations | Ham Sats | Weather Sats
    item(key = "sat_group_chips") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.sat_constellations_header),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(SatelliteGroup.entries, key = { it.id }) { group ->
                    val selected = group == selectedGroup
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectGroup(group) },
                        label = { Text(group.label, style = MaterialTheme.typography.labelLarge) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("sat_group_${group.id}")
                    )
                }
            }
        }
    }

    // Live Filter Box for Satellite Name or NORAD ID
    item(key = "sat_filter_input") {
        OutlinedTextField(
            value = satelliteFilterQuery,
            onValueChange = onFilterQueryChange,
            placeholder = {
                Text(
                    text = "Filter Starlink, ISS, CubeSat, or NORAD ID…",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            leadingIcon = {
                Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (satelliteFilterQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onFilterQueryChange("") },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear_search))
                        }
                    }
                    VoiceSearchIconButton(
                        prompt = "Speak a satellite name or NORAD ID",
                        onResult = onFilterQueryChange
                    )
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.secondary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("sat_filter_box")
        )
    }

    when (satellitesState) {
        is AsyncState.Idle, is AsyncState.Loading -> {
            item(key = "sat_loading") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
                    Text(
                        text = "Fetching live NORAD / CelesTrak orbital elements…",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        is AsyncState.Error -> {
            item(key = "sat_error") {
                ErrorStatePanel(message = satellitesState.message, onRetry = onRetrySatellites)
            }
        }

        is AsyncState.Success -> {
            val filtered = satellitesState.data.filter { sat ->
                satelliteFilterQuery.isBlank() ||
                    sat.name.contains(satelliteFilterQuery, ignoreCase = true) ||
                    sat.noradId.toString().contains(satelliteFilterQuery.trim())
            }
            if (filtered.isEmpty()) {
                item(key = "sat_empty") {
                    EmptyStatePanel(
                        icon = Icons.Filled.SatelliteAlt,
                        title = "No satellites matched your filter",
                        subtitle = "Clear the filter or switch between Starlink, SmallSats, ISS, Ham Sats, and Weather Sats."
                    )
                }
            } else {
                items(filtered, key = { "sat_${it.noradId}" }) { sat ->
                    SatelliteTelemetryCard(
                        satellite = sat,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SatelliteAudioCard(
    feed: SatelliteAudioFeed,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spoken = "${feed.title}, ${feed.subtitle}, ${feed.category}. Tap to stream live."
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isCurrent) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(
                width = 1.dp,
                color = if (isCurrent) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                },
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onPlay)
            .semantics(mergeDescendants = true) {
                contentDescription = spoken
            }
            .testTag("sat_audio_${feed.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.SatelliteAlt,
                contentDescription = null,
                tint = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = feed.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = feed.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetadataPill(
                        text = feed.category,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    feed.frequencyMhz?.let { freq ->
                        MetadataPill(text = freq)
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (isCurrent) {
                AnimatedSpectrumBars(
                    isPlaying = isPlaying,
                    barCount = 4,
                    modifier = Modifier.size(width = 22.dp, height = 20.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun SatelliteTelemetryCard(
    satellite: SatelliteObject,
    modifier: Modifier = Modifier,
) {
    val incStr = String.format(Locale.US, "%.1f°", satellite.inclinationDeg)
    val periodStr = String.format(Locale.US, "%.1f min", satellite.orbitalPeriodMinutes)
    val revsStr = String.format(Locale.US, "%.2f rev/d", satellite.meanMotionRevPerDay)

    val spoken = "${satellite.name}, NORAD ${satellite.noradId}, altitude ${satellite.altitudeKm} kilometers, inclination $incStr, orbital period $periodStr."

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                shape = RoundedCornerShape(16.dp)
            )
            .semantics(mergeDescendants = true) {
                contentDescription = spoken
            }
            .testTag("sat_card_${satellite.noradId}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = satellite.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                MetadataPill(
                    text = "NORAD ${satellite.noradId}",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetadataPill(
                    text = "ALT ${satellite.altitudeKm} km",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
                MetadataPill(text = "INC $incStr")
                MetadataPill(text = periodStr)
                MetadataPill(text = revsStr)
            }
            if (satellite.epoch.isNotBlank()) {
                Text(
                    text = "Epoch UTC: ${satellite.epoch} · ID ${satellite.objectId}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SatelliteOrbitalRadarCanvas(
    satellites: List<SatelliteObject>,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "sat_orbital_radar")
    val sweepAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radar_sweep"
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f - 4.dp.toPx()

            // Concentric orbital shell rings (LEO / Starlink 550km / MEO)
            listOf(0.35f, 0.68f, 1f).forEach { ratio ->
                drawCircle(
                    color = Color(0xFF3CC8B4).copy(alpha = 0.28f),
                    radius = maxR * ratio,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // Crosshairs
            drawLine(
                color = Color(0xFF3CC8B4).copy(alpha = 0.2f),
                start = Offset(center.x - maxR, center.y),
                end = Offset(center.x + maxR, center.y),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = Color(0xFF3CC8B4).copy(alpha = 0.2f),
                start = Offset(center.x, center.y - maxR),
                end = Offset(center.x, center.y + maxR),
                strokeWidth = 1.dp.toPx()
            )

            // Rotating radar sweep line
            val sweepRad = sweepAngle * PI / 180.0
            drawLine(
                color = Color(0xFF3CC8B4).copy(alpha = 0.85f),
                start = center,
                end = Offset(
                    center.x + (maxR * cos(sweepRad)).toFloat(),
                    center.y + (maxR * sin(sweepRad)).toFloat()
                ),
                strokeWidth = 2.dp.toPx()
            )

            // Plot live tracked satellites by inclination & NORAD phase
            satellites.forEachIndexed { idx, sat ->
                val radiusFrac = (sat.altitudeKm / 1400f).coerceIn(0.28f, 0.94f)
                val angleRad = ((sat.noradId % 360) + sweepAngle * 0.12f + idx * 13f) * PI / 180.0
                val x = center.x + (maxR * radiusFrac * cos(angleRad)).toFloat()
                val y = center.y + (maxR * radiusFrac * sin(angleRad)).toFloat()
                drawCircle(
                    color = if (idx % 3 == 0) Color(0xFFE89B3C) else Color(0xFF9BF2E4),
                    radius = 2.6.dp.toPx(),
                    center = Offset(x, y)
                )
            }

            // Earth center dot
            drawCircle(
                color = Color(0xFF3CC8B4),
                radius = 4.dp.toPx(),
                center = center
            )
        }
    }
}
