package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.PlayableTrack
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

fun formatDurationMs(ms: Long): String {
    val s = (ms / 1000L).coerceAtLeast(0L)
    val h = s / 3600L; val m = (s % 3600L) / 60L; val sec = s % 60L
    return if (h > 0L) String.format(Locale.US, "%d:%02d:%02d", h, m, sec) else String.format(Locale.US, "%02d:%02d", m, sec)
}

fun formatDurationSeconds(seconds: Double?): String = if (seconds == null || seconds <= 0.0) "--:--" else formatDurationMs((seconds * 1000.0).toLong())

fun formatBytes(bytes: Long?): String? = when {
    bytes == null || bytes <= 0L -> null
    bytes >= 1_073_741_824L -> String.format(Locale.US, "%.2f GB", bytes / 1_073_741_824.0)
    bytes >= 1_048_576L -> String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)
    bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

fun formatCompactCount(count: Long): String = when {
    count >= 1_000_000L -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
    count >= 1_000L -> String.format(Locale.US, "%.1fK", count / 1_000.0)
    else -> count.toString()
}

// Reusable high-craft Studio Card primitive (eliminates hundreds of lines of duplicate Surface/border boilerplate)
@Composable
fun StudioCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
    cornerRadius: Dp = 16.dp,
    padding: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier.fillMaxWidth().clip(shape).border(1.dp, borderColor, shape),
        shape = shape,
        color = containerColor,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(padding), content = content)
    }
}

// Reusable accessible SearchBar with Voice Search + Clear button
@Composable
fun StudioSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSearch: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    onClear: (() -> Unit)? = null,
    enableVoice: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (enableVoice) VoiceSearchIconButton(prompt = placeholder, onResult = { onValueChange(it); onSearch() })
                if (value.isNotEmpty()) {
                    IconButton(onClick = { onValueChange(""); onClear?.invoke() }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                    }
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
        ),
        modifier = modifier.fillMaxWidth().testTag(testTag)
    )
}

@Composable
fun LoadingPanel(label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(12.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ArchiveArtwork(url: String?, contentDescription: String?, modifier: Modifier = Modifier, cornerRadius: Dp = 12.dp) {
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val placeholder = painterResource(R.drawable.img_vinyl_placeholder_1796898557058)
    Box(modifier = modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        if (url.isNullOrBlank()) {
            Image(placeholder, contentDescription, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            val ctx = LocalContext.current
            val request = remember(url, ctx) {
                ImageRequest.Builder(ctx)
                    .data(url)
                    .memoryCacheKey(url)
                    .diskCacheKey(url)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                placeholder = placeholder,
                error = placeholder,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun MetadataPill(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Surface(modifier = modifier, shape = RoundedCornerShape(6.dp), color = containerColor, contentColor = contentColor) {
        Text(text, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp))
    }
}

@Composable
fun AnimatedSpectrumBars(
    isPlaying: Boolean,
    barColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.secondary,
    barCount: Int = 5,
    modifier: Modifier = Modifier,
) {
    val phase = if (isPlaying) {
        rememberInfiniteTransition(label = "spectrum").animateFloat(
            0f, (2.0 * PI).toFloat(),
            infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
            label = "spectrum_phase"
        ).value
    } else 0f

    Canvas(modifier = modifier) {
        val gap = size.width * 0.08f
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2f)
        for (i in 0 until barCount) {
            val amp = if (isPlaying) (0.22f + 0.78f * ((abs(sin(phase + i * 0.85f)) + abs(sin(phase * 1.6f + i * 1.3f))) * 0.5f)).coerceIn(0.18f, 1f)
            else 0.22f + (i % 3) * 0.08f
            val h = size.height * amp
            drawRoundRect(if (i % 3 == 2) secondaryColor else barColor, Offset(i * (barWidth + gap), size.height - h), Size(barWidth, h), CornerRadius(barWidth / 2f))
        }
    }
}

@Composable
fun TrackListRow(
    track: PlayableTrack,
    indexNumber: Int?,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isBookmarked: Boolean,
    isOfflineCached: Boolean = false,
    downloadProgress: Float? = null,
    onPlay: () -> Unit,
    onToggleBookmark: () -> Unit,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onDownloadOffline: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val container = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface
    val border = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)

    val spoken = buildString {
        if (indexNumber != null) append("Track $indexNumber, ")
        append("${track.title} by ${track.artist}, ${track.format}")
        if (isOfflineCached) append(", saved offline")
        if (track.durationSeconds != null && track.durationSeconds > 0.0) append(", duration ${formatDurationSeconds(track.durationSeconds)}")
        if (isCurrent) append(if (isPlaying) ", currently playing" else ", paused")
    }

    val actions = buildList {
        onPlayNext?.let { a -> add(CustomAccessibilityAction("Play next") { a(); true }) }
        onAddToQueue?.let { a -> add(CustomAccessibilityAction("Add to queue") { a(); true }) }
        onAddToPlaylist?.let { a -> add(CustomAccessibilityAction("Add to playlist") { a(); true }) }
        if (!track.isLocal && !track.isLiveStream) {
            add(CustomAccessibilityAction(if (isBookmarked) "Remove bookmark" else "Bookmark track") { onToggleBookmark(); true })
            if (!isOfflineCached && onDownloadOffline != null) add(CustomAccessibilityAction("Save offline copy") { onDownloadOffline(); true })
        }
        onDelete?.let { a -> add(CustomAccessibilityAction("Remove track") { a(); true }) }
    }

    Surface(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, border, RoundedCornerShape(14.dp))
            .clickable(onClick = onPlay).semantics { contentDescription = spoken; customActions = actions }
            .testTag("track_row_${track.id.hashCode()}"),
        color = container, shape = RoundedCornerShape(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (indexNumber != null) {
                Box(modifier = Modifier.width(30.dp), contentAlignment = Alignment.Center) {
                    if (isCurrent) AnimatedSpectrumBars(isPlaying, barCount = 3, modifier = Modifier.size(16.dp))
                    else Text(String.format(Locale.US, "%02d", indexNumber), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(8.dp))
            } else {
                Box(modifier = Modifier.size(46.dp)) {
                    ArchiveArtwork(track.coverArtUrl, null, cornerRadius = 10.dp, modifier = Modifier.fillMaxSize())
                    if (isCurrent) {
                        Box(modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.GraphicEq, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                        }
                    }
                }
                Spacer(Modifier.width(12.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(track.title, style = MaterialTheme.typography.titleMedium, color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    val hiRes = track.format.contains("FLAC", true) || track.format.contains("WAV", true) || track.supportsVideoSurface
                    MetadataPill(
                        text = track.format,
                        containerColor = if (hiRes) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (hiRes) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isOfflineCached) MetadataPill("OFFLINE", containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer)
                    track.bitrate?.let { MetadataPill(it) }
                }
            }

            Spacer(Modifier.width(6.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(if (track.isLiveStream) "LIVE" else formatDurationSeconds(track.durationSeconds), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (downloadProgress != null) {
                        CircularProgressIndicator(progress = { downloadProgress }, strokeWidth = 2.5.dp, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(horizontal = 8.dp).size(20.dp))
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }, modifier = Modifier.minimumInteractiveComponentSize().testTag("track_more_${track.id.hashCode()}")) {
                            Icon(Icons.Filled.MoreVert, "More options for ${track.title}", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            onPlayNext?.let { a -> DropdownMenuItem({ Text("Play Next") }, { menuExpanded = false; a() }, leadingIcon = { Icon(Icons.Filled.PlayArrow, null) }) }
                            onAddToQueue?.let { a -> DropdownMenuItem({ Text("Add to Queue") }, { menuExpanded = false; a() }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, null) }) }
                            onAddToPlaylist?.let { a -> DropdownMenuItem({ Text("Add to Playlist") }, { menuExpanded = false; a() }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null) }) }
                            if (!track.isLocal && !track.isLiveStream) {
                                DropdownMenuItem({ Text(if (isBookmarked) "Remove Bookmark" else "Bookmark Track") }, { menuExpanded = false; onToggleBookmark() }, leadingIcon = { Icon(if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, null) })
                                if (!isOfflineCached && onDownloadOffline != null) DropdownMenuItem({ Text("Save Offline Copy") }, { menuExpanded = false; onDownloadOffline() }, leadingIcon = { Icon(Icons.Filled.DownloadForOffline, null) })
                                else if (isOfflineCached) DropdownMenuItem({ Text("Saved Offline") }, {}, enabled = false, leadingIcon = { Icon(Icons.Filled.DownloadDone, null) })
                            }
                            onDelete?.let { a -> DropdownMenuItem({ Text("Remove") }, { menuExpanded = false; a() }, leadingIcon = { Icon(Icons.Filled.DeleteOutline, null) }) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyStatePanel(icon: ImageVector, title: String, subtitle: String, actionLabel: String? = null, onAction: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.size(60.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp)) }
        }
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            Button(onClick = onAction, modifier = Modifier.minimumInteractiveComponentSize().testTag("empty_state_action")) { Text(actionLabel) }
        }
    }
}

@Composable
fun ErrorStatePanel(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    StudioCard(
        modifier = modifier.padding(vertical = 16.dp),
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f),
        padding = 18.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onTertiaryContainer, textAlign = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            Button(onClick = onRetry, modifier = Modifier.minimumInteractiveComponentSize().testTag("retry_button")) {
                Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.retry_action))
            }
        }
    }
}
