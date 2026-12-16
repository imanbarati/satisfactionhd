why is windows version apk too i want both windows version files release and apk android release on actions https://github.com/imanbarati/satisfactionhd
i want windows release like android
There is no separate “Windows app” in this repo.
satisfactionhd / med34 is an Android project (Kotlin + Gradle). Both workflows only build Android APKs.

What the two workflows actually do
Workflow	Runner	What it builds	What it publishes
Auto-Version & Release Unsigned Android APK (release.yml)	ubuntu-latest	Unsigned release APK	Automatically creates a GitHub Release + attaches the APK + SHA256SUMS on every push to main
Windows GitHub Build CI (windows-ci.yml)	windows-latest	Same Android APKs (debug + unsigned release) + unit tests	Uploads artifacts only. Creates a GitHub Release only when you manually run the workflow and set publish_release = true
So the Windows workflow is mainly a cross-platform CI check (does the project build cleanly on Windows?) plus optional packaging. It does not produce .exe, .msi, or any native Windows binary.

Why you only see APKs from the Windows run
Because that is all the project can produce. The latest successful Windows run already uploaded:

med34-windows-v1.0.3-apks (the APKs + checksums)
test reports
You can download those from the Actions run page under Artifacts.

If you want the Windows-built APK to also auto-release (like the Ubuntu one)
You need to change windows-ci.yml so the release step is no longer gated behind the manual publish_release flag.

Current condition (lines ~256–257):

YAML
- name: Publish GitHub Release from Windows build (manual opt-in)
  if: github.event_name == 'workflow_dispatch' && inputs.publish_release == true
To make it behave like the Android workflow, change it to something like:

YAML
- name: Publish GitHub Release from Windows build
  if: github.ref == 'refs/heads/main' && github.event_name == 'push'
  uses: softprops/action-gh-release@v2
  with:
    tag_name: ${{ steps.version.outputs.tag }}
    name: med34 ${{ steps.version.outputs.tag }} (Windows CI)
    # ... rest of the same settings
    files: |
      release-apks/*-unsigned.apk
      release-apks/SHA256SUMS.txt
Warning: Both workflows currently compute the next version the same way. If both auto-publish on every push they will fight over the same tag / version numbers. You would need to either:

Make only one of them the “official” releaser, or
Give the Windows build a different tag suffix (e.g. v1.0.3-windows), or
Disable auto-versioning on one of them.
Summary
Windows CI = Android APK built on Windows (for CI verification + artifacts).
Android release workflow = the one that automatically publishes the release you see on the Releases page.
There is currently no Windows desktop binary.
If you tell me exactly what you want (auto-release the Windows-built APK too, different naming, keep both releases separate, etc.), I can give you the exact YAML changes.

keep release spearate
Got it — keep the releases separate.

Current (already separate) setup
Workflow	When it creates a GitHub Release
Android (release.yml)	Automatically on every push to main
Windows (windows-ci.yml)	Only when you manually run the workflow and set publish_release = true
This already keeps them separate:

Android workflow owns the normal version tags (v1.0.3, v1.0.4…) and the main Releases page.
Windows workflow only publishes when you explicitly ask it to, and it re-uses the same version calculation (so you can choose to publish a Windows-built APK under the same or a new tag).
Recommended way to keep them cleanly separate
Leave the Windows release step as-is (manual only). That is the safest and cleanest separation.

You already have:

Automatic Android unsigned APK releases (Obtainium / F-Droid friendly)
Windows CI that always builds + uploads artifacts
Optional Windows release only when you want it
If you still want Windows to publish automatically but stay separate
Change the Windows release step to use a distinct tag, for example:

YAML
- name: Publish GitHub Release from Windows build
  if: github.ref == 'refs/heads/main' && github.event_name == 'push'
  uses: softprops/action-gh-release@v2
  with:
    tag_name: ${{ steps.version.outputs.tag }}-windows   # e.g. v1.0.3-windows
    name: med34 ${{ steps.version.outputs.tag }} (Windows CI build)
    target_commitish: ${{ github.sha }}
    draft: false
    prerelease: true          # optional: mark Windows builds as pre-release
    generate_release_notes: true
    files: |
      release-apks/*-unsigned.apk
      release-apks/SHA256SUMS.txt
    fail_on_unmatched_files: true
This way:

Android keeps clean tags: v1.0.3
Windows gets its own tags: v1.0.3-windows
Releases stay completely separate
Which do you prefer?

Keep current behavior (Windows release only on manual trigger) — simplest & already separate
Make Windows auto-publish with a -windows tag suffix
Just say 1 or 2 and I’ll give you the exact final YAML.

Make Windows auto-publish with a -windows tag suffix

and check if windows version is exe and not apk
Confirmed: Windows version is still APK (not EXE)

This project is Android-only. There is:

No Windows desktop target
No .exe / .msi / Compose Multiplatform desktop
No Electron or any native Windows binary
The “Windows CI” just builds the same Android APK on a Windows runner. So the release will still be an APK, just tagged separately.

Change for auto-publish with -windows tag
Replace the last step in .github/workflows/windows-ci.yml with this:

YAML
      - name: Publish GitHub Release from Windows build
        if: github.ref == 'refs/heads/main' && (github.event_name == 'push' || github.event_name == 'workflow_dispatch')
        uses: softprops/action-gh-release@v2
        with:
          tag_name: ${{ steps.version.outputs.tag }}-windows
          name: med34 ${{ steps.version.outputs.tag }} (Windows CI)
          target_commitish: ${{ github.sha }}
          draft: false
          prerelease: true
          generate_release_notes: true
          body: |
            ## med34 ${{ steps.version.outputs.tag }} — Windows CI build

            - **Version Name:** `${{ steps.version.outputs.version_name }}`
            - **Version Code:** `${{ steps.version.outputs.version_code }}`
            - **Built on:** Windows runner
            - **Artifact:** `med34-${{ steps.version.outputs.tag }}-unsigned.apk`
            - **Note:** This is the same Android APK, built on Windows for verification. Not a native Windows executable.
          files: |
            release-apks/*-unsigned.apk
            release-apks/SHA256SUMS.txt
          fail_on_unmatched_files: true
What this does
Item	Result
Tag	v1.0.3-windows (separate from normal v1.0.3)
Release name	med34 v1.0.3 (Windows CI)
Auto-publish	Yes, on every push to main
File	Still the unsigned Android APK
Conflict with Android release	None (different tags)
You can also remove the old publish_release input from the workflow_dispatch section if you no longer need the manual opt-in.

Important reminder
Even after this change, the “Windows release” will still be an APK, not an EXE. If you actually want a real Windows desktop app, that would require adding a desktop target (e.g. Compose Multiplatform) — which does not exist in this repo yet.

Want me to also show the full updated windows-ci.yml or just the single step above?

Explore Compose Multiplatform desktop
Compose Multiplatform desktop for med34 — realistic exploration

Current state of the project
med34 is a pure Android Jetpack Compose app:

Single module :app
Uses Media3 / ExoPlayer (HLS + session) heavily for IPTV, radio, podcasts, video
Room, DataStore, Coil 2, Retrofit/OkHttp, TalkBack-first accessibility, Android TV / D-pad
Application ID com.aistudio.archivesound.k7m2rx
No KMP structure, no commonMain, no desktop target
So there is currently zero Windows/EXE output. The existing “Windows CI” only builds the Android APK on a Windows runner.

Feasibility of adding Desktop (JVM) via Compose Multiplatform
Area	Difficulty	Notes
Project structure	Medium	Need to split into shared (KMP library) + androidApp + desktopApp (new recommended structure)
UI (Compose)	Medium–Hard	Most screens can move to commonMain, but TalkBack, Android TV, system bars, permissions need expect/actual or stay Android-only
Media playback	Hardest	Media3/ExoPlayer has no official desktop equivalent. Must replace or abstract
Database / network	Medium	Room has multiplatform support; Retrofit → Ktor; Coil → Coil 3
Accessibility	Hard	TalkBack-first design is Android-specific; desktop has different a11y APIs
CI / packaging	Medium	Can produce .msi / .exe / .dmg / .deb with compose.desktop native distributions
Bottom line: Possible, but this is a significant migration, not a config change. Media is the main blocker because the app’s core value is streaming (IPTV, radio, archives, video).

Media player options for Desktop
You cannot keep pure Media3 on desktop. Realistic paths:

Abstraction + platform backends (recommended long-term)

Android → Media3 / ExoPlayer
Desktop → VLC (via VLCJ / mediamp) or FFmpeg-based players
Examples: [mediamp](https://github.com/openani/mediamp), [cmp-videoplayer](https://github.com/aryapreetam/cmp-videoplayer), [Compose Desktop Media Player](https://github.com/numq/compose-desktop-media-player), [KitePlayer](https://github.com/yuroyami/KitePlayer)
Desktop-only player first

Keep full Android app as-is
Add a thinner desktopApp that reuses shared UI + network/logic but uses a desktop media backend
Full rewrite of player layer

Highest effort, best long-term sharing
HLS / live TV streams will need careful testing on the desktop backend (VLC is usually the most reliable for IPTV).

Recommended modern structure (2026)
Text
med34/
├── shared/                 # Kotlin Multiplatform library (common + android + desktop source sets)
├── androidApp/             # Android entry point (current :app moved here)
├── desktopApp/             # Compose Multiplatform desktop (produces .exe / .msi)
├── gradle/
└── settings.gradle.kts
This matches the current JetBrains recommended layout and works with AGP 9+.

High-level migration steps
Prepare

Upgrade Coil → Coil 3
Replace Android-only bits where possible (or isolate them)
Modularize if the codebase is still monolithic
Create KMP structure

Add shared module with android + desktop (jvm) targets
Move pure Kotlin + Compose UI into commonMain
Keep Android-specific code in androidMain
Add desktopApp

Simple main() + Window entry point
Depends on shared + compose.desktop.currentOs
Abstract media

Introduce a common Player / MediaController interface
Android: wrap Media3
Desktop: wrap VLCJ / mediamp / Klarity / etc.
CI

New job (or extend Windows CI) that runs:
Bash
./gradlew :desktopApp:packageMsi   # or packageExe / packageRelease
Publish the .msi / .exe under a separate tag (e.g. v1.0.3-windows) as you planned earlier
Ship

Desktop users get a real Windows installer
Android continues with the existing unsigned APK release flow
Effort estimate (rough)
Scope	Effort
Minimal desktop shell (UI + network, no real player)	1–2 weeks
Usable player (VLC backend + basic controls)	+2–4 weeks
Feature parity (equalizer, subtitles, IPTV grid, TalkBack-like a11y, etc.)	several months
Practical recommendation
Short term (keep releases separate, as you asked):
Keep the current Android auto-release + make Windows CI auto-publish the APK under -windows tags (still APK, but separate).

Medium term if you want real Windows EXE:
Start a parallel desktopApp + shared migration, focusing first on:

Project structure + shared UI/network
Media abstraction with a VLC-based desktop backend
Would you like me to:

Give the exact Gradle changes + minimal desktopApp skeleton for this repo, or
Focus first on the media player abstraction design, or
Just update the existing Windows CI to auto-publish the APK with -windows tags (no desktop migration yet)?


---

## Selected options and repository changes — 2026-12-16

The selected work is **option 2 (media-player abstraction design)** and **option 3 (separate Windows-runner APK release)**.

### Option 2 — Media-player abstraction

Added [docs/desktop-media-architecture.md](docs/desktop-media-architecture.md). It documents the current ExoPlayer coupling, the shared playback contract to extract, Android and desktop adapter responsibilities, the MediaSession single-player constraint, backend evaluation, migration stages, and desktop acceptance tests.

This is an architecture/design step, not a claim that the desktop app or a Windows executable has already been implemented.

### Option 3 — Independent Windows release stream

The Windows workflow now publishes automatically after successful pushes to main or master, using its own vX.Y.Z-windows prerelease tags. It increments from its own Windows tags after the first Windows release, so it does not consume Android stable version tags. Manual publishing remains available through the existing workflow-dispatch input.

The Windows release contains an unsigned **Android APK built on a Windows runner**, not an .exe or .msi. Its SHA256SUMS.txt covers the APK attached to the release; the CI artifact also contains a separate complete checksum manifest for both debug and release APKs.


---

## Native Windows desktop implementation — 2026-12-16

A separate Rust/egui desktop application has been added under the desktop directory. It is a real native Windows target, not a Windows-hosted APK build.

### UI and media backend

- **egui/eframe 0.38.1** provides the native desktop UI.
- **mpv** is launched as a separate player process. The app controls it through JSON IPC over a local Windows named pipe using the Rust interprocess crate.
- The portable Windows package places mpv.exe and its runtime files in the mpv subdirectory next to med34-desktop.exe.

### First-preview functionality

Local audio/video files, direct HTTP(S)/HLS/RTSP/RTMP/UDP/TCP URLs, M3U/M3U8 playlists, drag-and-drop, queue management, play/pause/stop, previous/next, relative and absolute seeking, volume, fullscreen, and external subtitles.

The current media picture opens in a dedicated mpv window. Integrating a video render surface inside egui is a later milestone. This first desktop edition is not yet a complete port of the Android archive browser, JamSync, downloads, Android TV support, or Android-specific DSP features.

### Build and release

- Source: [desktop](https://github.com/imanbarati/satisfactionhd/tree/main/desktop)
- Workflow: [.github/workflows/windows-desktop.yml](https://github.com/imanbarati/satisfactionhd/blob/main/.github/workflows/windows-desktop.yml)
- Desktop releases use the separate desktop-vX.Y.Z-windows tag namespace.
- The release contains the real Windows EXE, portable runtime ZIP, and SHA-256 checksums. Android APK releases remain unchanged.
