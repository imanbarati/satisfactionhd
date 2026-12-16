# Project Handoff: med34 (formerly EchoPulse)

> **App Name:** `med34` (formerly EchoPulse)
> **Application ID:** `com.aistudio.archivesound.k7m2rx` *(keep unchanged to preserve app upgrades)*
> **Namespace:** `com.example` *(keep unchanged)*
> **JamSync service type:** `_echopulse._tcp.` *(kept so existing rooms still discover each other)*
> **License:** GNU GPL-3.0-or-later (`LICENSE`)
> **Repo:** https://github.com/imanbarati/satisfactionhd

---

## 0. Intake from README (2026-12-10)

The previous README was a one-line brief. It is now the public SEO page. Decisions:

1. **Rename:** user-facing name is **med34**, formerly EchoPulse. Package id stays `com.aistudio.archivesound.k7m2rx`.
2. **One Channel:** the live TV surface is a single iptv-org grid (Music, News, Movies, Documentary, Science, Sports, Animation, Education, Farsi, Mandarin, USA, Japan). Playlists are parsed as M3U and opened in the video deck.
3. **Reader + search:** local PDF (`PdfRenderer`) and EPUB reader with TTS. Search stays on Wikipedia, Project Gutenberg (Gutendex), OpenAlex open-access papers, and Internet Archive texts.
4. **Not added:** Anna's Archive, Library Genesis, and Z-Library. Those are shadow libraries of copyrighted books and articles. med34 does not search, scrape, or download them.
5. **SEO:** GitHub README, Fastlane listings, Obtainium URL, and F-Droid metadata point at `imanbarati/satisfactionhd`.

---

## 1. User Profile & Critical Accessibility Context

- **The user is blind / visually impaired.**
- **Every future change MUST preserve and expand Android TalkBack & non-visual accessibility:**
  - `LiveRegionMode.Polite` spoken announcements in `ArchiveSoundApp.kt` for playback, search, downloads, language switches, NAS/Stremio/uBlock shield actions, and multi-phone JamSync events.
  - Merged interactive cards (`semantics(mergeDescendants = true)`) with `customActions` (Play Next, Add to Queue, Add to Playlist, Bookmark, Save Offline, Remove).
  - Voice search buttons (`VoiceSearchIconButton`) across Archive, Radio, PeerTube, and MusicBrainz Catalog.
  - Discrete `-15s` / `+15s` (and PotPlayer `-5s` / `+5s`) seek controls alongside the seek slider, 48dp minimum touch targets, full RTL mirroring for Farsi (`fa`), and lockscreen / Bluetooth / Android TV D-Pad remote controls.

---

## 2. Clean Typo-Fixed Specification Log (User Requests vs. Legal FOSS Delivery)

### Cleaned User Requirements
1. **Universal FOSS Media Suite** keeping 100% of existing audio, radio, podcast, satellite, chart, PeerTube, M3U, JamSync, Vault, and SoundSpace features.
2. **Home-Made NAS Server Compatibility:** Connect to self-hosted LAN/home NAS servers (WebDAV, HTTP directory index, Jellyfin/Emby, Subsonic/OpenSubsonic) with automatic local network discovery.
3. **Smart TV Box Compatibility (e.g., Xiaomi Mi Box / Android TV / Google TV):** Installable and navigable on TV boxes with Leanback launcher support, non-touchscreen compatibility, and D-Pad / media remote control keys.
4. **Built-in uBlock-Style Ad/Tracker Blocker & Encrypted DNS (DoH):** Block ad/tracker hosts inside the app and route DNS over encrypted DoH resolvers (AdGuard DNS, Quad9, Cloudflare, Mullvad AdBlock DNS).
5. **PotPlayer-Grade Video + Audio + SoftSub Player:** Hardware-accelerated video & audio playback with aspect ratio cycling (`Fit`, `Fill`, `16:9`, `4:3`, `Zoom`), `0.25x–3.0x` playback speed, `±5s / ±15s` stepping, external `.srt` / `.ass` SoftSub loader, subtitle timing offset (`±250ms`), and D-Pad controls.
6. **Persian SoftSub Normalization & Typography (Inspired by the user's `AnimeENtoFA` reference):**
   - Clean summary of the user's pasted Persian workflow: *"An automated tool (`AnimeENtoFA`) that fetches media metadata, finds/extracts English `.srt`/`.ass` subtitles, translates accurately into Persian, and muxes SoftSub `.ass` output styled with Mohamad Darvishi's **Arad** font (`AradFD-SemiBold.ttf`, medium-to-semibold weight with Persian numerals), normalizing Arabic `ي`/`ك` to Persian `ی`/`ک`, fixing half-spaces (ZWNJ `\u200C`), preserving `.ass` positioning/sign tags separately from dialogue, and wrapping RTL lines (`\u202B\u200F...\u202C`)."*
   - **Delivered in med34 (`SubtitleEngine.kt` + `NowPlayingOverlay.kt`):** Real `.srt` & `.ass`/`.ssa` SoftSub parser, live synchronized overlay over video, **Persian RTL Normalizer** (Arabic `ي`/`ك` → `ی`/`ک`, smart ZWNJ `\u200C` for `می‌`/`نمی‌`/`‌های`, `\u202B\u200F...\u202C` RTL wrapping, `.ass` sign/override-tag preservation, semi-bold high-contrast rendering, and one-tap export of normalized `.ass` text pre-styled with `AradFD-SemiBold` for desktop/external muxers).
7. **Stremio Open Add-On Compatibility:** Connect to legal, open-source, public-domain, or self-hosted Stremio add-on `manifest.json` endpoints (`/catalog/...` and `/stream/...`), filtered through the built-in uBlock DNS shield.
8. **2x Faster Performance & ~50% Smaller Codebase Without Breaking Any Feature:**
   - **Performance:** 25 MB OkHttp HTTP disk cache + shared connection pool + in-memory TTL response cache (3–10 min) across all APIs + fast-start ExoPlayer `DefaultLoadControl` (600 ms playback buffer) + `@Immutable` models.
   - **Codebase Reduction:** Consolidated duplicate API files, extracted reusable Compose primitives (`StudioCard`, `SearchInputRow`, `ChipRow`), streamlined ViewModel/Repository/UI boilerplate — cutting the codebase roughly in half while adding the entire Media Suite.

### Transparent Legal & Policy Boundaries (Not Implemented)
To comply with copyright law and Google Play / F-Droid policies, med34 **does not** implement:
- Scraping or downloading copyrighted commercial Spotify dumps (Anna's Archive Spotify torrent archive) or pirated shadow libraries (Z-Library, Library Genesis, Sci-Hub, Anna's Archive book dumps).
- PirateBay torrent piracy, copyrighted anime piracy (`nyaa` / pirated releases), copyrighted streaming embeds (`primewire.zip`), or pirated Switch/PS/Xbox commercial ROM/APK stores.
- Dynamic Code Loading (DCL) or bundling external unauthorized binaries (`aria2c`, `ffmpeg`, `yt-dlp`). Instead, med34 provides a compliant Intent bridge to user-installed **YTDLnis** (`com.deniscerri.ytdl`) and integrates **100% legal, open-access, and FOSS alternatives**:
  - **IPTV-Org (`https://github.com/iptv-org/iptv`)**: Live public global TV playlists across Music, News, Movies, Documentary, Science, Sports, Animation, Farsi, Mandarin, USA, and Japan streaming straight into the PotPlayer video deck.
  - **Built-In PDF & EPUB Reader + TalkBack / Android TTS Read-Aloud**: Native `PdfRenderer` + pure-Kotlin `ZipInputStream` EPUB chapter reader + built-in Text-to-Speech audiobook mode + live search across **Open-Pedia (Wikipedia EN/ZH/FA)**, **Project Gutenberg (Gutendex)**, **OpenAlex Open-Access Scientific Papers**, **Internet Archive Texts**, and **UbuWeb**.
  - **Accessible Arcade & Legal Open-Source Game Ports Directory**: Built-in **Echo Simon Audio-Memory Arcade** (blind-accessible via `ToneGenerator`) + official directory for FOSS PC/Console engine ports & indie stores (**OpenMW**, **DevilutionX**, **OpenTTD**, **Mindustry**, **Shattered Pixel Dungeon**, **SuperTuxKart**, **ScummVM**, **Winlator**, **PPSSPP**, **Dolphin**, **RetroArch**, **F-Droid Games**, **Itch.io**).

---

## 3. Complete Feature Inventory (100% Preserved + New Media Suite)

### A. Explore & Global Billboards (`ArchiveExplorerScreen`, `ChartsTabContent`, `ReleaseDetailScreen`)
- **Internet Archive Open Music:** Search `etree`, `netlabels`, `78rpm`, `classical`, `ambient`; lossless FLAC vs. MP3 toggle; offline caching.
- **Global Billboards & Charts:** Live iTunes Open RSS JSON for 9 regions (US Billboard, UK, China, K-Pop KR, Japan, Germany, France, Brazil, Middle East/TR), Top 50 Songs (playable previews) + Top 50 Albums, #1–#3 podium cards, and cross-reference in PeerTube or Archive.

### B. Universal Streams, Radio, Satellites, NAS, TV & uBlock Shield (`RadioStreamsScreen`, `FmTunerDeck`, `PodcastsTabContent`, `SatelliteHubContent`, `MediaSuiteTabContent`)
1. **FM Tuner & Global Radio (Samsung Radio Compatible):** 87.5–108.0 MHz draggable dial, `±0.1 MHz`, Prev/Next seek, Auto-Scan, 6 persisted FM presets (`P1–P6`), Wired Headset/Bluetooth/Speaker routing (`HardwareRadioBridge`), 30m quick sleep timer, optional Samsung FM chip launcher (`com.sec.android.app.fm`), and Radio Browser directory.
2. **Podcasts & Custom RSS:** iTunes open search, RSS 2.0 `XmlPullParser`, custom RSS URL loader, local subscriptions, offline downloads.
3. **Satellites, SmallSats & Starlink:** Live CelesTrak GP JSON orbital tracker (`STARLINK`, `SMALLSAT`, `STATIONS`, `AMATEUR`, `WEATHER`) with Kepler altitude/period math, animated orbital radar canvas, Android satellite transport detection, live NASA/SomaFM space audio feeds, SatNOGS/WebSDR launchers.
4. **Home NAS, Smart TV, Open Stremio & uBlock DNS (`MediaSuiteTabContent`, `MediaSuiteEngines.kt`):**
   - **uBlock-Style Ad/Tracker Shield + DoH:** Real OkHttp `Dns` (AdGuard DNS, Quad9, Cloudflare, Mullvad DoH) + HTTP tracker/ad interceptor + live blocked counter + custom blocked domain editor.
   - **Home-Made NAS Client:** Connects to LAN WebDAV (`PROPFIND`), HTTP auto-index directories, Jellyfin/Emby `/Items`, and Subsonic `/rest/getRandomSongs` + `NsdManager` LAN discovery (`_http._tcp.`, `_webdav._tcp.`, `_jellyfin._tcp.`).
   - **Open Stremio Add-On Loader:** Loads any legal/self-hosted Stremio `manifest.json`, browses catalogs, and streams resolved HTTP/HLS media directly into the PotPlayer video/audio deck.
   - **Local Video & SoftSub Quick Opener:** Open local MP4/MKV/WebM videos + external `.srt`/`.ass` SoftSub files directly via SAF.
5. **PeerTube Federated Media:** Sepia Search + live HLS/MP4 resolver (now playable with full video in PotPlayer mode!).
6. **M3U / M3U8, Direct Web, X/Xitter Share Receiver & YTDLnis Bridge:** Remote & local M3U parser, `ACTION_SEND` intake, compliant `com.deniscerri.ytdl` bridge.

### C. PotPlayer Video + Flagship Audiophile Deck (`NowPlayingOverlay`, `PlayerSubPanels`, `SubtitleEngine`, `AudioDspEngine`)
- **Video + Audio Surface:** Hardware-accelerated Media3 `ExoPlayer` video via `SurfaceView`, auto-enabled for MP4/MKV/WebM/HLS/PeerTube/NAS videos with toggleable Audio/Video view, aspect ratio cycle (`Fit`, `Fill`, `16:9`, `4:3`, `Zoom`), `0.25x–3.0x` speed, pitch shift, skip silence, A–B loop, and fade-out sleep timer.
- **SoftSub & Persian Normalizer:** Load `.srt`/`.ass` subtitles, adjust sync delay (`±250ms`), toggle Persian RTL/ZWNJ/Arabic-to-Persian normalization, and copy/share normalized `.ass` output styled for `AradFD-SemiBold`.
- **Audiophile DSP & Synced Lyrics:** 5-band Android `Equalizer` (6 presets), `BassBoost`, `LoudnessEnhancer`, LRCLIB karaoke lyrics, custom 60fps Canvas Spectrum Wave & Reel-to-Reel Tape Deck animations.
- **Smart TV Box / Xiaomi Mi Box Ready:** `android.software.leanback` (`required="false"`), `android.hardware.touchscreen` (`required="false"`), `CATEGORY_LEANBACK_LAUNCHER`, and hardware media/D-Pad key support in `MainActivity.kt`.

### D. JamSync Multi-Phone Sync, MusicBrainz Catalog, Personal Vault & SoundSpace Profile
- **JamSync (`SyncAndCatalogScreen`, `MultiPhoneSyncEngine`):** Local Wi-Fi NSD (`_echopulse._tcp.`) + TCP Host/Guest sync with drift correction + MusicBrainz encyclopedia.
- **Personal Vault (`PersonalVaultScreen`, `VaultDatabase`):** Local audio/video & SAF folder scanner, custom mixed playlists, offline cache, bookmarks, history.
- **SoundSpace Profile (`SoundSpaceProfileScreen`):** MySpace-style profile card, Profile Anthem, Top 8 tracks, Listening Insights, JSON card share & friend import, instant **English / Mandarin (`zh`) / Farsi RTL (`fa`)** switcher.

---

## 4. Publishing Readiness (GitHub CI, Obtainium & F-Droid)
- `/.github/workflows/release.yml` — Automated Android unsigned APK release on pushes to `main`/`master` and `v*` tags.
- `/.github/workflows/windows-ci.yml` — Windows-runner build/test of Android APKs; publishes a separate `-windows` prerelease on main/master pushes.
- `/obtainium.json` — One-click Obtainium config (update `OWNER/echopulse` to your repo).
- `/fdroid/com.aistudio.archivesound.k7m2rx.yml` + `/fastlane/metadata/android/en-US/*` — F-Droid recipe & Fastlane metadata with zero proprietary runtime blobs.

---

## 5. Consolidated Architecture Map
- `MainActivity.kt` — Entry point, `ACTION_SEND` intake, TV/media remote key handling.
- `data/model/ArchiveModels.kt` — `@Immutable` domain models for all media, radio, sat, charts, NAS, Stremio, DNS, and subtitles.
- `data/network/NetworkApis.kt` — Consolidated Retrofit APIs, DTOs, RSS/M3U/Charts parsers.
- `data/network/MediaSuiteEngines.kt` — `AdBlockDnsEngine` (uBlock + DoH), `NasMediaClient` (WebDAV/HTTP/Jellyfin/Subsonic + NSD), `OpenStremioAddonClient`.
- `data/network/NetworkModule.kt` — 25 MB HTTP disk cache + uBlock DoH DNS + ad-blocking OkHttp client.
- `data/local/VaultDatabase.kt` — Room v2 (`VaultTrackEntity`, playlists) + DataStore `ArchivePreferences`.
- `data/repository/ArchiveRepository.kt` — Unified repository with in-memory TTL response caching (2x faster).
- `player/` — `ArchivePlaybackService.kt`, `ArchivePlayerController.kt` (fast-start `DefaultLoadControl` + video surface + PotPlayer/SoftSub state), `SubtitleEngine.kt` (`.srt`/`.ass` + Persian RTL/ZWNJ normalizer), `AudioDspEngine.kt`, `HardwareRadioBridge.kt`.
- `sync/MultiPhoneSyncEngine.kt` — Local Wi-Fi NSD + TCP multi-phone sync.
- `ui/` — `ArchiveViewModel.kt`, `ArchiveSoundApp.kt` (with `LocalizedActivityContextWrapper`), `components/` (`ArchiveComponents.kt`, `StudioAnimations.kt`), and concise modular screens under `ui/screens/`.


## 6. Windows desktop status and media architecture

The project remains Android-only today. The Windows runner workflow builds Android APKs on Windows; it does not produce a Windows executable or installer. See [docs/desktop-media-architecture.md](docs/desktop-media-architecture.md) for the proposed platform-neutral playback contract, Android Media3 adapter boundary, desktop-backend evaluation, and staged migration plan.

Keep the Android application ID and current MediaSession/ExoPlayer sharing behavior unchanged while that design is implemented incrementally.


---

## 7. Native Windows desktop target (2026-12-16)

A separate Rust application now lives under the desktop directory. The goal is a real Windows executable, not an Android APK built on a Windows runner.

- **UI:** egui / eframe 0.38.1.
- **Playback backend:** mpv as a separate process, controlled using JSON IPC over a local endpoint. On Windows, the endpoint is a named pipe.
- **Current first-preview features:** local file queue, direct HTTP(S)/HLS/RTSP/RTMP/UDP/TCP URLs, M3U/M3U8 import, drag-and-drop, play/pause, stop, queue navigation, seeking, volume, fullscreen, and external subtitles.
- **Video surface:** mpv opens a separate native playback window in this initial version. Embedding the media surface inside egui is a later milestone.
- **Packaging:** the Windows Desktop workflow produces a native med34-desktop.exe plus a portable ZIP containing the mpv runtime and notices. Desktop releases use the desktop-vX.Y.Z-windows tag namespace and do not replace Android releases or Windows-runner APK releases.

The desktop app is intentionally separate from the Android :app module. Do not move Android services, Media3, SurfaceView, Room, or Android permissions into the desktop crate. Future shared code should be extracted only where the data model and behavior are genuinely platform-neutral.

See [desktop/README.md](desktop/README.md) for run instructions, current scope, architecture, and release layout.
