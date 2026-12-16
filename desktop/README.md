# med34 Desktop (Windows)

med34 Desktop is the first native Windows companion for the med34 Android project. It is a separate Rust application and does not change the Android application module or its release workflow.

## What this preview includes

- Native Windows desktop UI built with Rust, egui and eframe.
- Local audio/video file queue.
- Direct HTTP(S), HLS, RTSP, RTMP, UDP and TCP stream URLs (format support depends on the bundled mpv build).
- M3U/M3U8 playlist import, including relative local paths and EXTINF display names.
- Playback controls: play/pause, stop, previous/next, relative seek, absolute seek, volume and fullscreen.
- External SRT, ASS, SSA and VTT subtitle selection.
- Drag and drop media files into the app.
- A separate mpv video window controlled through local JSON IPC.
- Saved queue and mpv executable path using eframe persistence.

This is an early desktop player, not yet a full port of the Android app. Android TV, JamSync, archive/catalog browsing, Room database, downloads, Android DSP effects and the existing Android UI remain Android-side features.

## Playback architecture

- egui / eframe owns the native desktop interface.
- MpvBackend is a replaceable desktop playback adapter.
- mpv runs as a separate local process. The app controls it over a per-process local IPC endpoint. On Windows, interprocess maps this endpoint to a named pipe.
- Video is rendered in mpv's own playback window in this initial version. The library and controls remain in the med34 window.
- The mpv runtime is not linked into the Rust executable. The portable ZIP places mpv.exe and its runtime files in mpv/ beside med34-desktop.exe.

The mpv IPC endpoint is local-only. It must not be exposed over TCP or forwarded to another machine.

## Run locally

Install Rust stable and mpv. Then:

~~~powershell
cd desktop
cargo run
~~~

When mpv is installed and available on PATH, the app detects mpv.exe. Otherwise select the executable in Settings.

## Portable release

The Windows Actions workflow builds the app and assembles:

~~~text
med34-desktop-windows-x64/
├── med34-desktop.exe
├── README.md
├── THIRD-PARTY-NOTICES.md
└── mpv/
    ├── mpv.exe
    └── runtime DLLs and media resources
~~~

Download the ZIP asset from the desktop-vX.Y.Z-windows prerelease. Extract the full folder before running the executable; do not copy the EXE out of the folder by itself.

## Third-party components

- egui / eframe: MIT OR Apache-2.0. https://github.com/emilk/egui
- mpv: GPL-2.0-or-later. https://github.com/mpv-player/mpv
- mpv Windows runtime is obtained from the upstream Windows build project during CI: https://github.com/zhongfly/mpv-winbuild

The release includes upstream license and notice files from the mpv runtime archive when those files are present, as well as a project notice with source links. Review the upstream package's license files before redistributing modified runtime packages.

## Development status

The app is deliberately a separate desktop target. It does not treat an Android APK built on a Windows runner as a Windows executable. The dedicated workflow publishes a real Windows EXE inside a portable ZIP under tags separate from Android releases.
