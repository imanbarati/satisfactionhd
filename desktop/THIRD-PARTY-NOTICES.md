# Third-party notices

med34 Desktop uses the following separately distributed open-source components.

## egui and eframe

- Project: https://github.com/emilk/egui
- License: MIT OR Apache-2.0
- Version used by this desktop app: 0.38.1

## mpv runtime

- Project: https://github.com/mpv-player/mpv
- License: GPL-2.0-or-later
- Windows binary distribution used by CI: https://github.com/zhongfly/mpv-winbuild
- The precise codec and dependency set is determined by the selected upstream build.

mpv is a separate process, not linked into the Rust application. The mpv project and its dependencies retain their own licenses. Consult the license and notice files inside the distributed mpv/ folder.

## med34 Desktop

The med34 repository is licensed under GPL-3.0-or-later. See the repository's top-level LICENSE file.
