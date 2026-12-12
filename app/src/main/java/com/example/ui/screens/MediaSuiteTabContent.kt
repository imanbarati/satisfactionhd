package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AdBlockStatus
import com.example.data.model.DnsProvider
import com.example.data.model.NasDiscoveredHost
import com.example.data.model.NasServerKind
import com.example.data.model.PlayableTrack
import com.example.data.model.StremioAddonManifest
import com.example.data.model.StremioCatalogItem
import com.example.ui.AsyncState
import com.example.ui.components.ArchiveArtwork
import com.example.ui.components.ErrorStatePanel
import com.example.ui.components.LoadingPanel
import com.example.ui.components.MetadataPill
import com.example.ui.components.StudioCard
import com.example.ui.components.TrackListRow

/**
 * Universal Media Suite Tab:
 * 1. Built-in uBlock-Style Ad/Tracker Blocker & Encrypted DoH DNS Shield
 * 2. Home-Made NAS Browser (WebDAV, HTTP Auto-Index, Jellyfin, Subsonic + LAN NSD Scanner)
 * 3. PotPlayer Local Video + Persian/SoftSub (.srt/.ass) Quick Launcher & Smart TV Box Ready Banner
 * 4. Open Stremio Add-On Protocol Catalog Loader (Legal / Self-Hosted Manifests)
 */
@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.mediaSuiteTabContent(
    adBlockStatus: AdBlockStatus,
    nasUrlInput: String,
    nasKind: NasServerKind,
    nasUserInput: String,
    nasPassInput: String,
    isScanningNas: Boolean,
    discoveredNasHosts: List<NasDiscoveredHost>,
    nasTracksState: AsyncState<List<PlayableTrack>>,
    stremioUrlInput: String,
    stremioManifest: StremioAddonManifest?,
    stremioItemsState: AsyncState<List<StremioCatalogItem>>,
    resolvingStremioId: String?,
    bookmarkedIds: Set<String>,
    currentTrackId: String?,
    isPlaying: Boolean,
    onSetAdBlockEnabled: (Boolean) -> Unit,
    onSetDnsProvider: (DnsProvider) -> Unit,
    onAddBlockedDomain: (String) -> Unit,
    onRemoveBlockedDomain: (String) -> Unit,
    onNasUrlChange: (String) -> Unit,
    onSelectNasKind: (NasServerKind) -> Unit,
    onNasUserChange: (String) -> Unit,
    onNasPassChange: (String) -> Unit,
    onScanLanNas: () -> Unit,
    onConnectNas: (String?) -> Unit,
    onOpenLocalVideo: (Uri?) -> Unit,
    onImportSoftSub: (Uri?) -> Unit,
    onStremioUrlChange: (String) -> Unit,
    onLoadStremioAddon: (String?) -> Unit,
    onPlayStremioItem: (StremioCatalogItem) -> Unit,
    onPlayTracks: (List<PlayableTrack>, Int) -> Unit,
    onPlayNext: (PlayableTrack) -> Unit,
    onAddToQueue: (PlayableTrack) -> Unit,
    onAddToPlaylist: (PlayableTrack) -> Unit,
    onToggleBookmark: (PlayableTrack) -> Unit,
) {
    // 1. uBlock-Style AdBlock + Encrypted DoH DNS Shield
    item(key = "ublock_dns_card") {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            UBlockDnsShieldCard(adBlockStatus, onSetAdBlockEnabled, onSetDnsProvider, onAddBlockedDomain, onRemoveBlockedDomain)
        }
    }

    // 2. Smart TV Box (Xiaomi Mi Box / Android TV) + PotPlayer Local Video & SoftSub Quick Deck
    item(key = "potplayer_tv_card") {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            PotPlayerAndTvCard(onOpenLocalVideo, onImportSoftSub)
        }
    }

    // 3. Home-Made NAS Server Browser + LAN NSD Scanner
    item(key = "home_nas_card") {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            HomeNasCard(
                nasUrlInput, nasKind, nasUserInput, nasPassInput, isScanningNas, discoveredNasHosts,
                onNasUrlChange, onSelectNasKind, onNasUserChange, onNasPassChange, onScanLanNas, onConnectNas
            )
        }
    }

    when (nasTracksState) {
        AsyncState.Idle -> Unit
        AsyncState.Loading -> item(key = "nas_loading") { LoadingPanel("Connecting to Home NAS…") }
        is AsyncState.Error -> item(key = "nas_err") { ErrorStatePanel(nasTracksState.message, onRetry = { onConnectNas(null) }) }
        is AsyncState.Success -> {
            if (nasTracksState.data.isNotEmpty()) {
                item(key = "nas_hdr") {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Home NAS Media (${nasTracksState.data.size})", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = { onPlayTracks(nasTracksState.data, 0) }) { Text("Play All") }
                    }
                }
                items(nasTracksState.data.take(40), key = { it.id }) { track ->
                    TrackListRow(
                        track = track, indexNumber = null, isCurrent = currentTrackId == track.id, isPlaying = isPlaying,
                        isBookmarked = bookmarkedIds.contains(track.id), onPlay = { onPlayTracks(nasTracksState.data, nasTracksState.data.indexOf(track)) },
                        onToggleBookmark = { onToggleBookmark(track) }, onPlayNext = { onPlayNext(track) },
                        onAddToQueue = { onAddToQueue(track) }, onAddToPlaylist = { onAddToPlaylist(track) }
                    )
                }
            }
        }
    }

    // 4. Open Stremio Add-On Manifest Loader
    item(key = "stremio_card") {
        OpenStremioAddonCard(stremioUrlInput, stremioManifest, onStremioUrlChange, onLoadStremioAddon)
    }

    when (stremioItemsState) {
        AsyncState.Idle -> Unit
        AsyncState.Loading -> item(key = "stremio_loading") { LoadingPanel("Fetching Open Stremio Add-On catalog…") }
        is AsyncState.Error -> item(key = "stremio_err") { ErrorStatePanel(stremioItemsState.message, onRetry = { onLoadStremioAddon(null) }) }
        is AsyncState.Success -> {
            items(stremioItemsState.data, key = { "stremio_${it.id}" }) { item ->
                val loading = resolvingStremioId == item.id
                StudioCard(padding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ArchiveArtwork(item.posterUrl, item.name, cornerRadius = 10.dp, modifier = Modifier.size(56.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            item.description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                            Spacer(Modifier.height(4.dp))
                            MetadataPill(item.type.uppercase())
                        }
                        IconButton(onClick = { onPlayStremioItem(item) }, enabled = !loading, modifier = Modifier.minimumInteractiveComponentSize()) {
                            if (loading) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                            else Icon(Icons.Filled.PlayArrow, "Stream ${item.name}", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UBlockDnsShieldCard(
    status: AdBlockStatus,
    onSetEnabled: (Boolean) -> Unit,
    onSetProvider: (DnsProvider) -> Unit,
    onAddDomain: (String) -> Unit,
    onRemoveDomain: (String) -> Unit,
) {
    var domainInput by remember { mutableStateOf("") }
    StudioCard(
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Shield, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("uBlock Ad-Filter & DoH DNS Shield", style = MaterialTheme.typography.titleMedium)
                Text("Blocked ${status.blockedCount} ad/tracker requests · ${status.provider.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = status.enabled, onCheckedChange = onSetEnabled, modifier = Modifier.testTag("ublock_shield_switch"))
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            DnsProvider.entries.forEach { p ->
                FilterChip(
                    selected = status.provider == p,
                    onClick = { onSetProvider(p) },
                    label = { Text(p.label, style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = { Icon(Icons.Filled.Dns, null, modifier = Modifier.size(14.dp)) },
                    modifier = Modifier.testTag("dns_${p.name.lowercase()}")
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = domainInput, onValueChange = { domainInput = it },
                placeholder = { Text("Add custom block domain (e.g. ads.example.com)") },
                singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { if (domainInput.isNotBlank()) { onAddDomain(domainInput); domainInput = "" } },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("ublock_add_rule")
            ) { Icon(Icons.Filled.Add, "Add block rule", tint = MaterialTheme.colorScheme.primary) }
        }
        if (status.customBlockedDomains.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                status.customBlockedDomains.forEach { d ->
                    FilterChip(selected = true, onClick = { onRemoveDomain(d) }, label = { Text(d) }, trailingIcon = { Icon(Icons.Filled.Close, "Remove $d", modifier = Modifier.size(14.dp)) })
                }
            }
        }
    }
}

@Composable
private fun PotPlayerAndTvCard(onOpenLocalVideo: (Uri?) -> Unit, onImportSoftSub: (Uri?) -> Unit) {
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), onOpenLocalVideo)
    val subPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), onImportSoftSub)

    StudioCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Tv, null, tint = MaterialTheme.colorScheme.secondary)
            Text("PotPlayer Video, SoftSub & Smart TV Ready", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Leanback Android TV / Xiaomi Mi Box launcher & D-Pad remote keys enabled. Open local MKV/MP4/WebM videos and attach Persian/English .srt or .ass SoftSubs with RTL + ZWNJ normalization.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { videoPicker.launch(arrayOf("video/*", "audio/*")) },
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("open_local_video_button")
            ) {
                Icon(Icons.Filled.Movie, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Open Video")
            }
            OutlinedButton(
                onClick = { subPicker.launch(arrayOf("*/*")) },
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("open_softsub_button")
            ) {
                Icon(Icons.Filled.Subtitles, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Load .SRT/.ASS")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeNasCard(
    nasUrl: String, nasKind: NasServerKind, nasUser: String, nasPass: String, isScanning: Boolean,
    discovered: List<NasDiscoveredHost>,
    onUrlChange: (String) -> Unit, onKindSelect: (NasServerKind) -> Unit,
    onUserChange: (String) -> Unit, onPassChange: (String) -> Unit,
    onScanLan: () -> Unit, onConnect: (String?) -> Unit,
) {
    StudioCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Lan, null, tint = MaterialTheme.colorScheme.primary)
                Text("Home-Made NAS Server", style = MaterialTheme.typography.titleMedium)
            }
            OutlinedButton(onClick = onScanLan, enabled = !isScanning, modifier = Modifier.testTag("nas_scan_lan_button")) {
                Icon(Icons.Filled.Radar, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp))
                Text(if (isScanning) "Scanning…" else "Scan LAN")
            }
        }
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NasServerKind.entries.forEach { k ->
                FilterChip(selected = nasKind == k, onClick = { onKindSelect(k) }, label = { Text(k.label, style = MaterialTheme.typography.labelSmall) })
            }
        }
        if (discovered.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                discovered.forEach { host ->
                    FilterChip(selected = nasUrl == host.baseUrl, onClick = { onConnect(host.baseUrl) }, label = { Text("${host.name} (${host.host}:${host.port})") })
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = nasUrl, onValueChange = onUrlChange, label = { Text("NAS Address (HTTP / WebDAV / Jellyfin / Subsonic)") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().testTag("nas_url_input"))
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = nasUser, onValueChange = onUserChange, label = { Text("User (Optional)") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f))
            OutlinedTextField(value = nasPass, onValueChange = onPassChange, label = { Text("Pass / API Key") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = { onConnect(null) }, modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("nas_connect_button")) {
            Text("Connect & Browse Home NAS")
        }
    }
}

@Composable
private fun OpenStremioAddonCard(
    url: String, manifest: StremioAddonManifest?,
    onUrlChange: (String) -> Unit, onLoad: (String?) -> Unit,
) {
    StudioCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Extension, null, tint = MaterialTheme.colorScheme.secondary)
            Text("Open Stremio Add-On Loader", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            manifest?.let { "Connected: ${it.name} — ${it.description}" }
                ?: "Load any legal, public-domain, or self-hosted Stremio add-on manifest.json URL. Protected by the built-in uBlock DNS shield.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = url, onValueChange = onUrlChange,
            placeholder = { Text("https://your-open-addon.example/manifest.json") },
            singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().testTag("stremio_url_input")
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onLoad(null) }, modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("stremio_load_button")) {
                Text("Load Manifest")
            }
            OutlinedButton(
                onClick = { onLoad("https://v3-cinemeta.strem.io/manifest.json") },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("stremio_cinemeta_button")
            ) { Text("Cinemeta") }
        }
    }
}
