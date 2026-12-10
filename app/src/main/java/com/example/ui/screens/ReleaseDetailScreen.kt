package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ArchiveRelease
import com.example.data.model.ArchiveReleaseDetail
import com.example.data.model.PlayableTrack
import com.example.ui.AsyncState
import com.example.ui.components.ArchiveArtwork
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErrorStatePanel
import com.example.ui.components.MetadataPill
import com.example.ui.components.TrackListRow
import com.example.ui.components.formatBytes

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReleaseDetailScreen(
    release: ArchiveRelease,
    detailState: AsyncState<ArchiveReleaseDetail>,
    currentTrackId: String?,
    isPlaying: Boolean,
    bookmarkedIds: Set<String>,
    offlineIds: Set<String>,
    downloadingProgress: Map<String, Float>,
    preferLossless: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onToggleLossless: () -> Unit,
    onPlayTracks: (List<PlayableTrack>, Int) -> Unit,
    onPlayNext: (PlayableTrack) -> Unit,
    onAddToQueue: (PlayableTrack) -> Unit,
    onAddToPlaylist: (PlayableTrack) -> Unit,
    onDownloadOffline: (PlayableTrack) -> Unit,
    onToggleBookmark: (PlayableTrack) -> Unit,
    bottomContentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val glowColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
    val tealGlow = MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)
    val bgColor = MaterialTheme.colorScheme.background

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor),
        contentPadding = PaddingValues(
            bottom = bottomContentPadding.calculateBottomPadding() + 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(glowColor, bgColor),
                                center = Offset(size.width * 0.25f, size.height * 0.35f),
                                radius = size.width * 0.9f
                            )
                        )
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(tealGlow, Color.Transparent),
                                center = Offset(size.width * 0.85f, size.height * 0.2f),
                                radius = size.width * 0.6f
                            )
                        )
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("release_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.release_back_desc),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    Surface(
                        onClick = onToggleLossless,
                        shape = RoundedCornerShape(10.dp),
                        color = if (preferLossless) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("release_quality_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (preferLossless) Icons.Filled.HighQuality else Icons.Filled.Speed,
                                contentDescription = null,
                                tint = if (preferLossless) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(
                                    if (preferLossless) R.string.quality_lossless_label
                                    else R.string.quality_stream_label
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (preferLossless) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArchiveArtwork(
                        url = release.coverArtUrl,
                        contentDescription = stringResource(R.string.cover_art_desc),
                        cornerRadius = 16.dp,
                        modifier = Modifier.size(112.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = release.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = release.creator,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            release.year?.let {
                                MetadataPill(
                                    text = it,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            MetadataPill(text = "ID: ${release.identifier.take(22)}")
                        }
                    }
                }

                if (detailState is AsyncState.Success) {
                    val detail = detailState.data
                    Spacer(modifier = Modifier.height(16.dp))
                    if (detail.availableFormats.isNotEmpty() || detail.totalSizeBytes > 0L) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            formatBytes(detail.totalSizeBytes)?.let { size ->
                                MetadataPill(
                                    text = "ARCHIVE $size",
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            detail.availableFormats.forEach { fmt ->
                                MetadataPill(text = fmt)
                            }
                        }
                    }

                    detail.sourceInfo?.let { source ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = source,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (detail.tracks.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = { onPlayTracks(detail.tracks, 0) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("play_release_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${stringResource(R.string.release_play_all)} (${detail.tracks.size})",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }

        when (detailState) {
            is AsyncState.Idle, is AsyncState.Loading -> {
                item(key = "detail_loading") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 44.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Text(
                            text = stringResource(R.string.release_loading_tracks),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            is AsyncState.Error -> {
                item(key = "detail_error") {
                    ErrorStatePanel(
                        message = detailState.message,
                        onRetry = onRetry
                    )
                }
            }

            is AsyncState.Success -> {
                val tracks = detailState.data.tracks
                if (tracks.isEmpty()) {
                    item(key = "no_tracks") {
                        EmptyStatePanel(
                            icon = Icons.Filled.AudioFile,
                            title = stringResource(R.string.release_no_audio_files),
                            subtitle = "This archive entry may contain lossless-only metadata or non-audio artifacts."
                        )
                    }
                } else {
                    item(key = "tracks_header") {
                        Text(
                            text = stringResource(R.string.release_tracks_header),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                    itemsIndexed(tracks, key = { _, track -> track.id }) { index, track ->
                        TrackListRow(
                            track = track,
                            indexNumber = index + 1,
                            isCurrent = track.id == currentTrackId,
                            isPlaying = isPlaying && track.id == currentTrackId,
                            isBookmarked = bookmarkedIds.contains(track.id),
                            isOfflineCached = offlineIds.contains(track.id),
                            downloadProgress = downloadingProgress[track.id],
                            onPlay = { onPlayTracks(tracks, index) },
                            onToggleBookmark = { onToggleBookmark(track) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) },
                            onDownloadOffline = { onDownloadOffline(track) },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }
}
