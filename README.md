# med34

**med34** (formerly EchoPulse) is a free, open-source Android media studio for TalkBack users. One app for open music archives, live public TV, radio, podcasts, NAS libraries, and a built-in PDF/EPUB reader.

Application id: `com.aistudio.archivesound.k7m2rx` · License: GPL-3.0-or-later

## One Channel

Live TV is one grid, not a pile of separate apps. med34 downloads public [iptv-org](https://github.com/iptv-org/iptv) M3U playlists and plays them in the video deck:

- Music, news, movies, documentary, science, sports, animation, education
- Farsi, Mandarin, USA, and Japan feeds

Paste or import any other M3U/M3U8 as well. Streams that are not openly licensed stay the broadcaster's responsibility; the app only parses playlists and plays the URL.

## Read and search

- Open a local PDF or EPUB and read it aloud with Android text-to-speech
- Search open knowledge only: Wikipedia, Project Gutenberg, OpenAlex open-access papers, Internet Archive texts

Anna's Archive, Library Genesis, and Z-Library are not connected. med34 does not search or download shadow libraries.

## Also included

- Internet Archive open music, PeerTube, Radio Browser, FM tuner, podcasts, and charts
- Home NAS (WebDAV, HTTP index, Jellyfin, Emby, Subsonic) and legal/self-hosted Stremio add-ons
- PotPlayer-style video, soft subtitles, Persian RTL/ZWNJ subtitle cleanup, and a 5-band equalizer
- Android TV / D-pad, English, 中文, and فارسی
- JamSync on the same Wi-Fi (`_echopulse._tcp.`)

## Install

Unsigned release APKs are published by GitHub Actions on every push to `main`, for Obtainium or a manual sideload. You still need to sign the APK, or let F-Droid sign it, before stock Android will install it.

Obtainium URL: `https://github.com/imanbarati/satisfactionhd`

## Accessibility

The UI is built for TalkBack: spoken playback and search announcements, merged cards, voice search, 48dp targets, discrete seek buttons, and full Farsi RTL.

## Build

```bash
./gradlew :app:assembleRelease
```

If `my-upload-key.jks` is missing, the release APK is unsigned. That is what CI publishes.


## Windows Desktop (early preview)

A separate native Windows desktop player is being developed in Rust with **egui/eframe** for its interface and **mpv** for media playback.

The first desktop preview supports local files, direct network stream URLs, M3U/M3U8 playlists, playback controls, fullscreen, volume, and external subtitles. The video currently opens in a dedicated mpv window while the med34 library and controls remain in the desktop app.

- Source: [desktop](https://github.com/imanbarati/satisfactionhd/tree/main/desktop)
- Portable Windows x64 builds: [Desktop releases](https://github.com/imanbarati/satisfactionhd/releases?q=desktop-)
- The desktop release is a real Windows EXE packaged with its mpv runtime in a ZIP. It is separate from the Android APK release channel.

The desktop edition is an early companion, not yet a full port of the Android app. Android continues to own the archive/catalog screens, JamSync, Android TV integration, and Android-specific features.
