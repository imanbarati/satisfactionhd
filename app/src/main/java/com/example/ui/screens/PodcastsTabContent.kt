package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PlayableTrack
import com.example.data.model.PodcastEpisode
import com.example.data.model.PodcastShow
import com.example.ui.AsyncState
import com.example.ui.components.ArchiveArtwork
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErrorStatePanel
import com.example.ui.components.MetadataPill
import com.example.ui.components.TrackListRow
import com.example.ui.components.VoiceSearchIconButton

private val PODCAST_CATEGORIES = listOf(
    "space starlink",
    "technology",
    "music history",
    "world news",
    "science",
    "radio drama",
    "farsi podcast",
    "mandarin podcast",
)

fun LazyListScope.podcastsTabItems(
    podcastQuery: String,
    customRssInput: String,
    podcastsState: AsyncState<List<PodcastShow>>,
    subscribedPodcasts: List<PodcastShow>,
    selectedPodcast: PodcastShow?,
    episodesState: AsyncState<List<PodcastEpisode>>,
    bookmarkedIds: Set<String>,
    offlineIds: Set<String>,
    downloadingProgress: Map<String, Float>,
    currentTrackId: String?,
    isPlaying: Boolean,
    focusManager: FocusManager,
    onPodcastQueryChange: (String) -> Unit,
    onSearchPodcasts: (String?) -> Unit,
    onCustomRssChange: (String) -> Unit,
    onLoadCustomRss: () -> Unit,
    onOpenPodcast: (PodcastShow) -> Unit,
    onClosePodcast: () -> Unit,
    onToggleSubscribe: (PodcastShow) -> Unit,
    onPlayTracks: (List<PlayableTrack>, Int) -> Unit,
    onPlayNext: (PlayableTrack) -> Unit,
    onAddToQueue: (PlayableTrack) -> Unit,
    onAddToPlaylist: (PlayableTrack) -> Unit,
    onDownloadOffline: (PlayableTrack) -> Unit,
    onToggleBookmark: (PlayableTrack) -> Unit,
) {
    if (selectedPodcast != null) {
        val isSubscribed = subscribedPodcasts.any { it.feedUrl == selectedPodcast.feedUrl }

        item(key = "podcast_detail_header") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(18.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = onClosePodcast,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("podcast_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("All Podcasts")
                        }
                        Button(
                            onClick = { onToggleSubscribe(selectedPodcast) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("podcast_subscribe_button")
                        ) {
                            Icon(
                                imageVector = if (isSubscribed) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isSubscribed) "Subscribed" else "Subscribe")
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ArchiveArtwork(
                            url = selectedPodcast.artworkUrl,
                            contentDescription = selectedPodcast.title,
                            cornerRadius = 14.dp,
                            modifier = Modifier.size(72.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedPodcast.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = selectedPodcast.author,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            MetadataPill(
                                text = selectedPodcast.genre.uppercase(),
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }

        when (episodesState) {
            is AsyncState.Idle, is AsyncState.Loading -> {
                item(key = "podcast_episodes_loading") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Parsing RSS podcast feed…",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            is AsyncState.Error -> {
                item(key = "podcast_episodes_error") {
                    ErrorStatePanel(
                        message = episodesState.message,
                        onRetry = { onOpenPodcast(selectedPodcast) }
                    )
                }
            }

            is AsyncState.Success -> {
                val episodes = episodesState.data
                if (episodes.isEmpty()) {
                    item(key = "podcast_episodes_empty") {
                        EmptyStatePanel(
                            icon = Icons.Filled.Podcasts,
                            title = "No playable audio episodes found",
                            subtitle = "This RSS feed did not list direct audio enclosures."
                        )
                    }
                } else {
                    val playableList = episodes.map { it.toPlayableTrack() }
                    items(episodes.indices.toList(), key = { idx -> "pod_ep_${episodes[idx].id}_$idx" }) { idx ->
                        val track = playableList[idx]
                        TrackListRow(
                            track = track,
                            indexNumber = idx + 1,
                            isCurrent = currentTrackId == track.id,
                            isPlaying = isPlaying && currentTrackId == track.id,
                            isBookmarked = bookmarkedIds.contains(track.id),
                            isOfflineCached = offlineIds.contains(track.id),
                            downloadProgress = downloadingProgress[track.id],
                            onPlay = { onPlayTracks(playableList, idx) },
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
        return
    }

    // Podcast Search + Voice Search
    item(key = "podcast_search_bar") {
        OutlinedTextField(
            value = podcastQuery,
            onValueChange = onPodcastQueryChange,
            placeholder = {
                Text(
                    text = stringResource(R.string.podcast_search_placeholder),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (podcastQuery.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                onPodcastQueryChange("")
                                onSearchPodcasts("")
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear_search))
                        }
                    }
                    VoiceSearchIconButton(
                        prompt = "Speak a podcast show or topic",
                        onResult = { spoken ->
                            onPodcastQueryChange(spoken)
                            onSearchPodcasts(spoken)
                        }
                    )
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    focusManager.clearFocus()
                    onSearchPodcasts(null)
                }
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("podcast_search_input")
        )
    }

    item(key = "podcast_category_chips") {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(PODCAST_CATEGORIES) { topic ->
                val selected = podcastQuery.equals(topic, ignoreCase = true)
                FilterChip(
                    selected = selected,
                    onClick = { onSearchPodcasts(topic) },
                    label = { Text(topic, style = MaterialTheme.typography.labelLarge) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("podcast_cat_${topic.replace(" ", "_")}")
                )
            }
        }
    }

    // Custom RSS Feed URL loader
    item(key = "podcast_custom_rss_card") {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(16.dp)
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = customRssInput,
                    onValueChange = onCustomRssChange,
                    placeholder = { Text("Paste any RSS feed URL…", style = MaterialTheme.typography.bodySmall) },
                    leadingIcon = { Icon(Icons.Filled.RssFeed, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            focusManager.clearFocus()
                            onLoadCustomRss()
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("custom_rss_input")
                )
                Button(
                    onClick = {
                        focusManager.clearFocus()
                        onLoadCustomRss()
                    },
                    enabled = customRssInput.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("load_custom_rss_button")
                ) {
                    Text("RSS")
                }
            }
        }
    }

    // Subscribed Podcasts Shelf
    if (subscribedPodcasts.isNotEmpty()) {
        item(key = "subscribed_podcasts_shelf") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Subscribed Shows (${subscribedPodcasts.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(subscribedPodcasts, key = { "sub_${it.feedUrl}" }) { show ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .width(130.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { onOpenPodcast(show) }
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                ArchiveArtwork(
                                    url = show.artworkUrl,
                                    contentDescription = show.title,
                                    cornerRadius = 10.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(104.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = show.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    when (podcastsState) {
        is AsyncState.Idle, is AsyncState.Loading -> {
            item(key = "podcasts_loading") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "Searching global open podcasts…",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        is AsyncState.Error -> {
            item(key = "podcasts_error") {
                ErrorStatePanel(message = podcastsState.message, onRetry = { onSearchPodcasts(null) })
            }
        }

        is AsyncState.Success -> {
            val shows = podcastsState.data
            if (shows.isEmpty()) {
                item(key = "podcasts_empty") {
                    EmptyStatePanel(
                        icon = Icons.Filled.Podcasts,
                        title = "No podcasts matched",
                        subtitle = "Try another topic or paste a direct RSS feed URL above."
                    )
                }
            } else {
                items(shows, key = { "show_${it.id}_${it.feedUrl.hashCode()}" }) { show ->
                    PodcastShowCard(
                        show = show,
                        isSubscribed = subscribedPodcasts.any { it.feedUrl == show.feedUrl },
                        onOpen = { onOpenPodcast(show) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PodcastShowCard(
    show: PodcastShow,
    isSubscribed: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onOpen)
            .semantics(mergeDescendants = true) {
                contentDescription = "${show.title} podcast by ${show.author}, ${show.genre}"
            }
            .testTag("podcast_show_${show.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArchiveArtwork(
                url = show.artworkUrl,
                contentDescription = null,
                cornerRadius = 12.dp,
                modifier = Modifier.size(62.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = show.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = show.author,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetadataPill(
                        text = show.genre.uppercase(),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    if (show.trackCount > 0) {
                        MetadataPill(text = "${show.trackCount} eps")
                    }
                    if (isSubscribed) {
                        MetadataPill(
                            text = "SUBSCRIBED",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }
}
