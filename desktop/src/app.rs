use crate::backend::{MpvBackend, PlaybackSnapshot};
use eframe::egui::{self, Align, Color32, FontId, Layout, RichText, Stroke, TextEdit};
use serde::{Deserialize, Serialize};
use std::{
    fs,
    path::{Path, PathBuf},
    sync::mpsc::{self, Receiver, Sender, TryRecvError},
    time::{Duration, Instant},
};

const STORAGE_KEY: &str = "med34.desktop.state";
const ACCENT: Color32 = Color32::from_rgb(89, 205, 184);

#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
enum Page {
    #[default]
    Home,
    Library,
    Streams,
    Settings,
}

#[derive(Clone, Debug, Serialize, Deserialize)]
struct MediaItem {
    title: String,
    source: String,
    is_stream: bool,
}

#[derive(Clone, Debug, Default, Serialize, Deserialize)]
struct PersistedState {
    queue: Vec<MediaItem>,
    mpv_executable: Option<PathBuf>,
}

pub struct Med34App {
    backend: MpvBackend,
    queue: Vec<MediaItem>,
    selected_index: Option<usize>,
    now_playing_index: Option<usize>,
    page: Page,
    url_input: String,
    filter_input: String,
    notice: String,
    last_error: Option<String>,
    playback: PlaybackSnapshot,
    volume: f32,
    seek_value: f64,
    is_seeking: bool,
    status_tx: Sender<Result<PlaybackSnapshot, String>>,
    status_rx: Receiver<Result<PlaybackSnapshot, String>>,
    status_request_in_flight: bool,
    last_status_request: Instant,
    last_notice_change: Instant,
    show_about: bool,
}

impl Med34App {
    pub fn new(creation_context: &eframe::CreationContext<'_>) -> Self {
        configure_style(&creation_context.egui_ctx);

        let persisted = creation_context
            .storage
            .and_then(|storage| eframe::get_value::<PersistedState>(storage, STORAGE_KEY))
            .unwrap_or_default();

        let (status_tx, status_rx) = mpsc::channel();

        Self {
            backend: MpvBackend::new(persisted.mpv_executable),
            queue: persisted.queue,
            selected_index: None,
            now_playing_index: None,
            page: Page::Home,
            url_input: String::new(),
            filter_input: String::new(),
            notice: "Ready. Open media or paste a stream URL to get started.".to_owned(),
            last_error: None,
            playback: PlaybackSnapshot::default(),
            volume: 80.0,
            seek_value: 0.0,
            is_seeking: false,
            status_tx,
            status_rx,
            status_request_in_flight: false,
            last_status_request: Instant::now(),
            last_notice_change: Instant::now(),
            show_about: false,
        }
    }

    fn set_notice(&mut self, message: impl Into<String>) {
        self.notice = message.into();
        self.last_notice_change = Instant::now();
        self.last_error = None;
    }

    fn set_error(&mut self, message: impl Into<String>) {
        self.last_error = Some(message.into());
        self.last_notice_change = Instant::now();
    }

    fn open_files(&mut self) {
        let files = rfd::FileDialog::new()
            .set_title("Add media to med34")
            .add_filter(
                "Audio and video",
                &[
                    "mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "mp4", "mkv", "webm",
                    "avi", "mov", "m4v", "ts", "m3u", "m3u8",
                ],
            )
            .pick_files();

        if let Some(files) = files {
            self.add_paths(files);
        }
    }

    fn open_playlist(&mut self) {
        let playlist = rfd::FileDialog::new()
            .set_title("Import an M3U playlist")
            .add_filter("M3U playlists", &["m3u", "m3u8"])
            .pick_file();

        if let Some(path) = playlist {
            match import_m3u(&path) {
                Ok(items) => {
                    let count = items.len();
                    self.queue.extend(items);
                    self.set_notice(format!("Imported {count} entries from {}.", path.display()));
                }
                Err(error) => self.set_error(error),
            }
        }
    }

    fn add_paths(&mut self, paths: Vec<PathBuf>) {
        let mut added = 0_usize;

        for path in paths {
            if !path.is_file() {
                continue;
            }

            let extension = path
                .extension()
                .and_then(|value| value.to_str())
                .unwrap_or("")
                .to_ascii_lowercase();

            if extension == "m3u" || extension == "m3u8" {
                match import_m3u(&path) {
                    Ok(items) => {
                        added += items.len();
                        self.queue.extend(items);
                    }
                    Err(error) => self.set_error(error),
                }
                continue;
            }

            let source = path.to_string_lossy().to_string();
            let title = path
                .file_stem()
                .and_then(|value| value.to_str())
                .unwrap_or("Untitled media")
                .to_owned();

            self.queue.push(MediaItem {
                title,
                source,
                is_stream: false,
            });
            added += 1;
        }

        if added > 0 {
            self.selected_index = Some(self.queue.len() - added);
            self.set_notice(format!("Added {added} item(s) to your library."));
        } else if self.last_error.is_none() {
            self.set_notice("No supported media files were added.");
        }
    }

    fn add_stream(&mut self) -> bool {
        let source = self.url_input.trim().to_owned();
        if !is_supported_stream_url(&source) {
            self.set_error(
                "Enter a full stream URL beginning with http://, https://, rtsp://, rtmp://, udp:// or tcp://.",
            );
            return false;
        }

        self.queue.push(MediaItem {
            title: title_from_source(&source),
            source,
            is_stream: true,
        });
        self.selected_index = Some(self.queue.len() - 1);
        self.url_input.clear();
        self.set_notice("Stream added to the queue.");
        true
    }

    fn play_index(&mut self, index: usize) {
        let Some(item) = self.queue.get(index).cloned() else {
            return;
        };

        match self.backend.open(&item.source) {
            Ok(()) => {
                self.selected_index = Some(index);
                self.now_playing_index = Some(index);
                self.seek_value = 0.0;
                self.set_notice(format!("Playing {}.", item.title));
            }
            Err(error) => self.set_error(error),
        }
    }

    fn play_selected(&mut self) {
        let index = self
            .selected_index
            .or(self.now_playing_index)
            .or_else(|| (!self.queue.is_empty()).then_some(0));

        if let Some(index) = index {
            self.play_index(index);
        }
    }

    fn play_next(&mut self) {
        if self.queue.is_empty() {
            return;
        }

        let next = self
            .now_playing_index
            .map(|index| (index + 1) % self.queue.len())
            .unwrap_or(0);
        self.play_index(next);
    }

    fn play_previous(&mut self) {
        if self.queue.is_empty() {
            return;
        }

        let previous = self
            .now_playing_index
            .map(|index| index.saturating_sub(1))
            .unwrap_or(0);
        self.play_index(previous);
    }

    fn remove_item(&mut self, index: usize) {
        if index >= self.queue.len() {
            return;
        }

        let removed_playing_item = self.now_playing_index == Some(index);
        if removed_playing_item {
            let _ = self.backend.stop();
            self.playback = PlaybackSnapshot::default();
        }

        self.queue.remove(index);
        self.selected_index = adjust_index_after_remove(self.selected_index, index);
        self.now_playing_index = adjust_index_after_remove(self.now_playing_index, index);
        self.set_notice("Removed item from the queue.");
    }

    fn handle_drop_files(&mut self, context: &egui::Context) {
        let dropped = context.input(|input| {
            input
                .raw
                .dropped_files
                .iter()
                .filter_map(|file| file.path.clone())
                .collect::<Vec<_>>()
        });

        if !dropped.is_empty() {
            self.add_paths(dropped);
        }
    }

    fn poll_playback_status(&mut self) {
        loop {
            match self.status_rx.try_recv() {
                Ok(Ok(snapshot)) => {
                    self.volume = snapshot.volume;
                    if !self.is_seeking {
                        self.seek_value = snapshot.position_seconds;
                    }
                    self.playback = snapshot;
                    self.status_request_in_flight = false;
                    self.last_error = None;
                }
                Ok(Err(error)) => {
                    self.status_request_in_flight = false;
                    self.last_error = Some(error);
                }
                Err(TryRecvError::Empty) => break,
                Err(TryRecvError::Disconnected) => {
                    self.status_request_in_flight = false;
                    break;
                }
            }
        }

        if self.backend.is_running()
            && !self.status_request_in_flight
            && self.last_status_request.elapsed() >= Duration::from_millis(900)
        {
            self.status_request_in_flight = true;
            self.last_status_request = Instant::now();
            self.backend.request_status(self.status_tx.clone());
        }
    }

    fn render_header(&mut self, context: &egui::Context) {
        let mut add_stream = false;
        let mut open_files = false;
        let mut open_playlist = false;

        egui::TopBottomPanel::top("med34_header")
            .exact_height(76.0)
            .show(context, |ui| {
                ui.add_space(10.0);
                ui.horizontal(|ui| {
                    ui.add_space(12.0);
                    ui.heading(RichText::new("med34").size(25.0).strong().color(Color32::WHITE));
                    ui.label(
                        RichText::new("DESKTOP")
                            .size(10.0)
                            .strong()
                            .color(ACCENT),
                    );
                    ui.add_space(12.0);
                    ui.separator();
                    ui.add(
                        TextEdit::singleline(&mut self.url_input)
                            .desired_width(390.0)
                            .hint_text("Paste a radio, IPTV, HLS or media URL…"),
                    );
                    if ui.button("Play link").clicked() {
                        add_stream = true;
                    }
                    ui.add_space(4.0);
                    if ui.button("＋ Open files").clicked() {
                        open_files = true;
                    }
                    if ui.button("Import M3U").clicked() {
                        open_playlist = true;
                    }
                    ui.with_layout(Layout::right_to_left(Align::Center), |ui| {
                        if ui.button("About").clicked() {
                            self.show_about = true;
                        }
                    });
                    ui.add_space(10.0);
                });
            });

        if add_stream && self.add_stream() {
            self.play_selected();
        }
        if open_files {
            self.open_files();
        }
        if open_playlist {
            self.open_playlist();
        }
    }

    fn render_sidebar(&mut self, context: &egui::Context) {
        egui::SidePanel::left("med34_sidebar")
            .exact_width(196.0)
            .resizable(false)
            .show(context, |ui| {
                ui.add_space(22.0);
                ui.label(RichText::new("YOUR SPACE").size(10.0).strong().color(Color32::GRAY));
                ui.add_space(10.0);

                sidebar_button(ui, &mut self.page, Page::Home, "⌂", "Home");
                sidebar_button(ui, &mut self.page, Page::Library, "▤", "Library");
                sidebar_button(ui, &mut self.page, Page::Streams, "◉", "Streams & radio");

                ui.add_space(22.0);
                ui.label(RichText::new("PREFERENCES").size(10.0).strong().color(Color32::GRAY));
                ui.add_space(10.0);
                sidebar_button(ui, &mut self.page, Page::Settings, "⚙", "Settings");

                ui.with_layout(Layout::bottom_up(Align::LEFT), |ui| {
                    ui.add_space(12.0);
                    ui.label(RichText::new("med34 desktop preview").size(10.0).color(Color32::GRAY));
                    ui.label(
                        RichText::new(if self.backend.is_configured() {
                            "Media engine detected"
                        } else {
                            "mpv setup required"
                        })
                        .size(11.0)
                        .color(if self.backend.is_configured() {
                            ACCENT
                        } else {
                            Color32::LIGHT_RED
                        }),
                    );
                    ui.add_space(8.0);
                });
            });
    }

    fn render_home(&mut self, ui: &mut egui::Ui) {
        ui.add_space(22.0);
        ui.label(RichText::new("YOUR MEDIA, YOUR DESKTOP").size(10.0).strong().color(ACCENT));
        ui.add_space(7.0);
        ui.heading(RichText::new("A space for everything you listen to.").size(29.0).strong());
        ui.label(
            RichText::new("Local files, internet radio and live streams — in one desktop companion.")
                .size(14.0)
                .color(Color32::GRAY),
        );
        ui.add_space(22.0);

        egui::Frame::group(ui.style())
            .fill(Color32::from_rgb(30, 42, 48))
            .stroke(Stroke::new(1.0, Color32::from_rgb(50, 77, 78)))
            .show(ui, |ui| {
                ui.set_min_height(155.0);
                ui.vertical(|ui| {
                    ui.add_space(10.0);
                    ui.label(RichText::new("THE DESKTOP PLAYER").size(11.0).strong().color(ACCENT));
                    ui.add_space(6.0);
                    ui.label(RichText::new("Bring your library to life.").size(24.0).strong());
                    ui.label("Open a folder of media, paste an HLS stream, or import an M3U playlist.");
                    ui.add_space(12.0);
                    ui.horizontal(|ui| {
                        if ui.button("＋ Open media").clicked() {
                            self.open_files();
                        }
                        if ui.button("Import playlist").clicked() {
                            self.open_playlist();
                        }
                        if ui.button("Configure player").clicked() {
                            self.page = Page::Settings;
                        }
                    });
                });
            });

        ui.add_space(24.0);
        ui.horizontal(|ui| {
            ui.heading("Your queue");
            ui.with_layout(Layout::right_to_left(Align::Center), |ui| {
                if ui.button("View library →").clicked() {
                    self.page = Page::Library;
                }
            });
        });
        ui.add_space(8.0);

        if self.queue.is_empty() {
            empty_state(
                ui,
                "Nothing in the queue yet",
                "Choose Open media or paste a network URL above to add your first item.",
            );
        } else {
            self.render_queue_rows(ui, 5);
        }
    }

    fn render_library(&mut self, ui: &mut egui::Ui) {
        ui.add_space(18.0);
        ui.horizontal(|ui| {
            ui.heading(RichText::new("Library").size(27.0).strong());
            ui.with_layout(Layout::right_to_left(Align::Center), |ui| {
                if ui.button("＋ Add media").clicked() {
                    self.open_files();
                }
                if ui.button("Import M3U").clicked() {
                    self.open_playlist();
                }
            });
        });
        ui.label(RichText::new(format!("{} items in your current queue", self.queue.len())).color(Color32::GRAY));
        ui.add_space(12.0);
        ui.add(
            TextEdit::singleline(&mut self.filter_input)
                .desired_width(280.0)
                .hint_text("Filter by title or source…"),
        );
        ui.add_space(8.0);

        if self.queue.is_empty() {
            empty_state(ui, "Your library is empty", "Add local audio/video files or import an M3U playlist.");
        } else {
            self.render_queue_rows(ui, usize::MAX);
        }
    }

    fn render_queue_rows(&mut self, ui: &mut egui::Ui, limit: usize) {
        let mut play = None;
        let mut remove = None;
        let filter = self.filter_input.trim().to_lowercase();
        let indices = self
            .queue
            .iter()
            .enumerate()
            .filter(|(_, item)| {
                filter.is_empty()
                    || item.title.to_lowercase().contains(&filter)
                    || item.source.to_lowercase().contains(&filter)
            })
            .map(|(index, _)| index)
            .take(limit)
            .collect::<Vec<_>>();

        egui::ScrollArea::vertical()
            .max_height(420.0)
            .show(ui, |ui| {
                for index in indices {
                    let item = self.queue[index].clone();
                    let selected = self.selected_index == Some(index);
                    let is_playing = self.now_playing_index == Some(index);

                    egui::Frame::group(ui.style())
                        .fill(if selected {
                            Color32::from_rgb(31, 48, 52)
                        } else {
                            Color32::from_rgb(27, 31, 38)
                        })
                        .show(ui, |ui| {
                            ui.horizontal(|ui| {
                                ui.label(
                                    RichText::new(if item.is_stream { "◉" } else { "♫" })
                                        .size(18.0)
                                        .color(ACCENT),
                                );
                                let text = if is_playing {
                                    format!("{}  ·  NOW PLAYING", item.title)
                                } else {
                                    item.title.clone()
                                };
                                if ui
                                    .selectable_label(selected, RichText::new(text).color(Color32::WHITE))
                                    .clicked()
                                {
                                    self.selected_index = Some(index);
                                }
                                ui.with_layout(Layout::right_to_left(Align::Center), |ui| {
                                    if ui.small_button("Remove").clicked() {
                                        remove = Some(index);
                                    }
                                    if ui.small_button("Play").clicked() {
                                        play = Some(index);
                                    }
                                });
                            });
                            ui.label(
                                RichText::new(truncate_middle(&item.source, 84))
                                    .size(10.0)
                                    .color(Color32::GRAY),
                            );
                        });
                    ui.add_space(5.0);
                }
            });

        if let Some(index) = play {
            self.play_index(index);
        }
        if let Some(index) = remove {
            self.remove_item(index);
        }
    }

    fn render_streams(&mut self, ui: &mut egui::Ui) {
        ui.add_space(22.0);
        ui.label(RichText::new("NETWORK PLAYBACK").size(10.0).strong().color(ACCENT));
        ui.heading(RichText::new("Streams & radio").size(28.0));
        ui.label("Use a direct stream URL or import an M3U/M3U8 playlist.");
        ui.add_space(20.0);

        egui::Frame::group(ui.style()).show(ui, |ui| {
            ui.heading("Play a network stream");
            ui.label("Supported source types depend on the bundled mpv build and the remote service.");
            ui.add_space(7.0);
            ui.horizontal(|ui| {
                ui.add(
                    TextEdit::singleline(&mut self.url_input)
                        .desired_width(510.0)
                        .hint_text("https://example.com/live.m3u8"),
                );
                if ui.button("Add stream").clicked() {
                    self.add_stream();
                }
                if ui.button("Play now").clicked() && self.add_stream() {
                    self.play_selected();
                }
            });
            ui.add_space(4.0);
            ui.label(
                RichText::new("HTTP(S) · HLS · RTSP · RTMP · UDP · TCP")
                    .size(11.0)
                    .color(Color32::GRAY),
            );
        });

        ui.add_space(18.0);
        egui::Frame::group(ui.style()).show(ui, |ui| {
            ui.heading("Import an IPTV or radio playlist");
            ui.label("M3U and M3U8 entries are imported into the same queue.");
            ui.add_space(8.0);
            if ui.button("Choose playlist file…").clicked() {
                self.open_playlist();
            }
        });

        ui.add_space(20.0);
        ui.heading("Queued streams");
        let streams = self.queue.iter().filter(|item| item.is_stream).count();
        ui.label(RichText::new(format!("{streams} network item(s)")).color(Color32::GRAY));
        self.render_queue_rows(ui, usize::MAX);
    }

    fn render_settings(&mut self, ui: &mut egui::Ui) {
        ui.add_space(20.0);
        ui.heading(RichText::new("Settings").size(28.0));
        ui.label(RichText::new("Configure the desktop playback engine.").color(Color32::GRAY));
        ui.add_space(18.0);

        egui::Frame::group(ui.style()).show(ui, |ui| {
            ui.heading("Media engine");
            ui.label("med34 uses mpv for audio/video decoding, HLS and network playback.");
            ui.add_space(8.0);

            let executable = self
                .backend
                .executable()
                .map(|path| path.display().to_string())
                .unwrap_or_else(|| "Not detected".to_owned());

            ui.label("mpv executable");
            ui.monospace(executable);
            ui.horizontal(|ui| {
                if ui.button("Locate mpv.exe…").clicked() {
                    if let Some(path) = rfd::FileDialog::new()
                        .set_title("Select mpv.exe")
                        .add_filter("Windows executable", &["exe"])
                        .pick_file()
                    {
                        self.backend.set_executable(path);
                        self.set_notice("mpv executable path updated.");
                    }
                }
                if ui.button("Check version").clicked() {
                    match self.backend.version() {
                        Ok(version) => self.set_notice(version),
                        Err(error) => self.set_error(error),
                    }
                }
            });
            ui.add_space(6.0);
            ui.label(
                RichText::new("The portable Windows release includes mpv in its mpv/ folder. You can also use an existing mpv installation.")
                    .size(11.0)
                    .color(Color32::GRAY),
            );
        });

        ui.add_space(14.0);
        egui::Frame::group(ui.style()).show(ui, |ui| {
            ui.heading("Playback window");
            ui.label("Video opens in a dedicated mpv window. The med34 window remains available for the library and playback controls.");
            ui.label("Keyboard and screen-reader accessibility are provided by the native egui/eframe interface.");
        });

        ui.add_space(14.0);
        egui::Frame::group(ui.style()).show(ui, |ui| {
            ui.heading("Open source components");
            ui.hyperlink_to("egui / eframe", "https://github.com/emilk/egui");
            ui.hyperlink_to("mpv media player", "https://github.com/mpv-player/mpv");
            ui.hyperlink_to("med34 source code", "https://github.com/imanbarati/satisfactionhd");
        });
    }

    fn render_player_bar(&mut self, context: &egui::Context) {
        egui::TopBottomPanel::bottom("med34_player_bar")
            .min_height(112.0)
            .show(context, |ui| {
                ui.separator();
                ui.add_space(6.0);
                ui.horizontal(|ui| {
                    let title = self
                        .now_playing_index
                        .and_then(|index| self.queue.get(index))
                        .map(|item| item.title.clone())
                        .unwrap_or_else(|| "Nothing playing".to_owned());

                    ui.vertical(|ui| {
                        ui.label(RichText::new(title).strong().size(14.0));
                        ui.label(
                            RichText::new(if self.playback.connected {
                                "mpv connected"
                            } else if self.now_playing_index.is_some() {
                                "Waiting for playback status…"
                            } else {
                                "Ready when you are"
                            })
                            .size(10.0)
                            .color(if self.playback.connected { ACCENT } else { Color32::GRAY }),
                        );
                    });

                    ui.with_layout(Layout::right_to_left(Align::Center), |ui| {
                        let mut volume = self.volume;
                        let response = ui.add(
                            egui::Slider::new(&mut volume, 0.0..=100.0)
                                .show_value(false)
                                .text("Volume"),
                        );
                        if response.changed() {
                            self.volume = volume;
                            if let Err(error) = self.backend.set_volume(volume) {
                                self.set_error(error);
                            }
                        }
                    });
                });

                ui.add_space(4.0);
                ui.horizontal(|ui| {
                    if ui.button("Previous").clicked() {
                        self.play_previous();
                    }
                    if ui.button("−15s").clicked() {
                        if let Err(error) = self.backend.seek_relative(-15.0) {
                            self.set_error(error);
                        }
                    }
                    let play_label = if self.playback.connected && !self.playback.paused {
                        "Pause"
                    } else {
                        "Play"
                    };
                    if ui.button(RichText::new(play_label).strong().color(ACCENT)).clicked() {
                        if self.now_playing_index.is_none() {
                            self.play_selected();
                        } else if let Err(error) = self.backend.toggle_pause() {
                            self.set_error(error);
                        }
                    }
                    if ui.button("Stop").clicked() {
                        match self.backend.stop() {
                            Ok(()) => {
                                self.playback = PlaybackSnapshot::default();
                                self.now_playing_index = None;
                                self.set_notice("Playback stopped.");
                            }
                            Err(error) => self.set_error(error),
                        }
                    }
                    if ui.button("+15s").clicked() {
                        if let Err(error) = self.backend.seek_relative(15.0) {
                            self.set_error(error);
                        }
                    }
                    if ui.button("Next").clicked() {
                        self.play_next();
                    }
                    ui.add_space(8.0);

                    let duration = self.playback.duration_seconds.max(0.0);
                    if duration > 0.0 {
                        let mut position = self.seek_value.clamp(0.0, duration);
                        let response = ui.add_sized(
                            [300.0, 18.0],
                            egui::Slider::new(&mut position, 0.0..=duration).show_value(false),
                        );
                        if response.dragged() {
                            self.is_seeking = true;
                            self.seek_value = position;
                        }
                        if response.drag_stopped() || response.clicked() {
                            self.is_seeking = false;
                            self.seek_value = position;
                            if let Err(error) = self.backend.seek(position) {
                                self.set_error(error);
                            }
                        }
                        ui.label(format_time(position));
                        ui.label("/");
                        ui.label(format_time(duration));
                    } else {
                        ui.label("—:— / —:—");
                    }

                    ui.with_layout(Layout::right_to_left(Align::Center), |ui| {
                        if ui.button("Fullscreen").clicked() {
                            if let Err(error) = self.backend.toggle_fullscreen() {
                                self.set_error(error);
                            }
                        }
                        if ui.button("Subtitle").clicked() {
                            if let Some(path) = rfd::FileDialog::new()
                                .set_title("Load subtitles")
                                .add_filter("Subtitle files", &["srt", "ass", "ssa", "vtt"])
                                .pick_file()
                            {
                                if let Err(error) = self.backend.load_subtitle(&path) {
                                    self.set_error(error);
                                }
                            }
                        }
                    });
                });
                ui.add_space(5.0);
            });
    }

    fn render_notice(&mut self, context: &egui::Context) {
        if self.last_notice_change.elapsed() > Duration::from_secs(8) && self.last_error.is_none() {
            return;
        }

        egui::TopBottomPanel::bottom("med34_notice")
            .exact_height(29.0)
            .show(context, |ui| {
                ui.horizontal(|ui| {
                    let (message, color) = if let Some(error) = &self.last_error {
                        (error.as_str(), Color32::LIGHT_RED)
                    } else {
                        (self.notice.as_str(), Color32::GRAY)
                    };
                    ui.label(RichText::new(message).size(10.5).color(color));
                });
            });
    }
}

impl eframe::App for Med34App {
    fn update(&mut self, context: &egui::Context, _frame: &mut eframe::Frame) {
        self.handle_drop_files(context);
        self.poll_playback_status();

        self.render_header(context);
        self.render_sidebar(context);
        self.render_notice(context);
        self.render_player_bar(context);

        egui::CentralPanel::default().show(context, |ui| {
            egui::ScrollArea::vertical().show(ui, |ui| match self.page {
                Page::Home => self.render_home(ui),
                Page::Library => self.render_library(ui),
                Page::Streams => self.render_streams(ui),
                Page::Settings => self.render_settings(ui),
            });
        });

        if self.show_about {
            egui::Window::new("About med34 Desktop")
                .open(&mut self.show_about)
                .collapsible(false)
                .resizable(false)
                .show(context, |ui| {
                    ui.heading("med34 Desktop");
                    ui.label("A native Windows media companion built with Rust and egui.");
                    ui.label("Playback is provided by mpv as a separate media process.");
                    ui.label("This is an early desktop edition; Android remains the full-featured app.");
                    ui.hyperlink_to("Project repository", "https://github.com/imanbarati/satisfactionhd");
                });
        }

        context.request_repaint_after(Duration::from_millis(120));
    }

    fn save(&mut self, storage: &mut dyn eframe::Storage) {
        let persisted = PersistedState {
            queue: self.queue.clone(),
            mpv_executable: self.backend.executable().map(Path::to_path_buf),
        };
        eframe::set_value(storage, STORAGE_KEY, &persisted);
    }
}

fn configure_style(context: &egui::Context) {
    let mut visuals = egui::Visuals::dark();
    visuals.panel_fill = Color32::from_rgb(18, 21, 27);
    visuals.window_fill = Color32::from_rgb(25, 29, 37);
    visuals.extreme_bg_color = Color32::from_rgb(12, 14, 19);
    visuals.faint_bg_color = Color32::from_rgb(31, 36, 44);
    visuals.selection.bg_fill = ACCENT;
    visuals.selection.stroke = Stroke::new(1.0, Color32::from_rgb(16, 29, 31));
    visuals.widgets.noninteractive.bg_fill = Color32::from_rgb(27, 31, 39);
    visuals.widgets.inactive.bg_fill = Color32::from_rgb(34, 41, 49);
    visuals.widgets.hovered.bg_fill = Color32::from_rgb(45, 59, 66);
    visuals.widgets.active.bg_fill = Color32::from_rgb(47, 103, 95);
    context.set_visuals(visuals);

    let mut style = (*context.style()).clone();
    style.spacing.item_spacing = egui::vec2(10.0, 8.0);
    style.spacing.button_padding = egui::vec2(12.0, 8.0);
    style.text_styles.insert(
        egui::TextStyle::Heading,
        FontId::proportional(23.0),
    );
    context.set_style(style);
}

fn sidebar_button(ui: &mut egui::Ui, page: &mut Page, target: Page, glyph: &str, label: &str) {
    let selected = *page == target;
    let color = if selected { ACCENT } else { Color32::LIGHT_GRAY };
    let response = ui.add_sized(
        [170.0, 38.0],
        egui::Button::new(RichText::new(format!("{glyph}   {label}")).size(13.0).color(color))
            .selected(selected),
    );
    if response.clicked() {
        *page = target;
    }
}

fn empty_state(ui: &mut egui::Ui, title: &str, description: &str) {
    egui::Frame::group(ui.style())
        .fill(Color32::from_rgb(26, 30, 37))
        .show(ui, |ui| {
            ui.vertical_centered(|ui| {
                ui.add_space(20.0);
                ui.label(RichText::new(title).size(17.0).strong());
                ui.label(RichText::new(description).size(12.0).color(Color32::GRAY));
                ui.add_space(20.0);
            });
        });
}

fn is_supported_stream_url(source: &str) -> bool {
    let lower = source.trim().to_ascii_lowercase();
    [
        "http://", "https://", "rtsp://", "rtmp://", "udp://", "tcp://",
    ]
    .iter()
    .any(|prefix| lower.starts_with(prefix))
}

fn title_from_source(source: &str) -> String {
    let without_query = source.split(|character| character == '?' || character == '#').next().unwrap_or(source);
    let candidate = without_query
        .trim_end_matches('/')
        .rsplit('/')
        .next()
        .unwrap_or("Network stream");

    if candidate.is_empty() {
        "Network stream".to_owned()
    } else {
        candidate.to_owned()
    }
}

fn import_m3u(path: &Path) -> Result<Vec<MediaItem>, String> {
    let content = fs::read_to_string(path)
        .map_err(|error| format!("Could not read playlist {}: {error}", path.display()))?;
    Ok(parse_m3u_text(&content, path.parent().unwrap_or(Path::new("."))))
}

fn parse_m3u_text(content: &str, base_directory: &Path) -> Vec<MediaItem> {
    let mut items = Vec::new();
    let mut pending_title: Option<String> = None;

    for raw_line in content.lines() {
        let line = raw_line.trim().trim_start_matches('\u{feff}');
        if line.is_empty() {
            continue;
        }

        if let Some(metadata) = line.strip_prefix("#EXTINF:") {
            pending_title = metadata
                .split_once(',')
                .map(|(_, title)| title.trim().to_owned())
                .filter(|title| !title.is_empty());
            continue;
        }

        if line.starts_with('#') {
            continue;
        }

        let is_stream = is_supported_stream_url(line);
        let source = if is_stream {
            line.to_owned()
        } else {
            let relative = Path::new(line);
            if relative.is_absolute() {
                relative.to_string_lossy().to_string()
            } else {
                base_directory.join(relative).to_string_lossy().to_string()
            }
        };

        let title = pending_title.take().unwrap_or_else(|| {
            if is_stream {
                title_from_source(&source)
            } else {
                Path::new(&source)
                    .file_stem()
                    .and_then(|stem| stem.to_str())
                    .unwrap_or("Untitled media")
                    .to_owned()
            }
        });

        items.push(MediaItem {
            title,
            source,
            is_stream,
        });
    }

    items
}

fn adjust_index_after_remove(index: Option<usize>, removed: usize) -> Option<usize> {
    match index {
        Some(current) if current == removed => None,
        Some(current) if current > removed => Some(current - 1),
        other => other,
    }
}

fn truncate_middle(value: &str, max_chars: usize) -> String {
    let count = value.chars().count();
    if count <= max_chars {
        return value.to_owned();
    }

    let side = max_chars.saturating_sub(3) / 2;
    let start = value.chars().take(side).collect::<String>();
    let end = value.chars().skip(count - side).collect::<String>();
    format!("{start}...{end}")
}

fn format_time(seconds: f64) -> String {
    let total = seconds.max(0.0) as u64;
    let hours = total / 3600;
    let minutes = (total % 3600) / 60;
    let remaining = total % 60;

    if hours > 0 {
        format!("{hours}:{minutes:02}:{remaining:02}")
    } else {
        format!("{minutes:02}:{remaining:02}")
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn stream_url_validation_accepts_supported_schemes() {
        for url in [
            "https://example.com/live.m3u8",
            "http://example.com/stream",
            "rtsp://example.com/live",
            "rtmp://example.com/app/stream",
            "udp://239.1.1.1:1234",
            "tcp://example.com:1234",
        ] {
            assert!(is_supported_stream_url(url), "{url}");
        }
    }

    #[test]
    fn stream_url_validation_rejects_plain_paths() {
        assert!(!is_supported_stream_url("C:\\media\\song.mp3"));
        assert!(!is_supported_stream_url("example.com/stream"));
        assert!(!is_supported_stream_url(""));
    }

    #[test]
    fn m3u_import_keeps_titles_and_resolves_relative_files() {
        let content = "#EXTM3U\n#EXTINF:-1,Radio One\nhttps://radio.example/live\n#EXTINF:120,Local Song\nmusic/song.mp3\n";
        let items = parse_m3u_text(content, Path::new("C:/Media"));

        assert_eq!(items.len(), 2);
        assert_eq!(items[0].title, "Radio One");
        assert_eq!(items[0].source, "https://radio.example/live");
        assert!(items[0].is_stream);
        assert_eq!(items[1].title, "Local Song");
        assert!(items[1].source.contains("music"));
        assert!(!items[1].is_stream);
    }

    #[test]
    fn m3u_import_ignores_comments_and_blank_lines() {
        let content = "#EXTM3U\n\n#EXTVLCOPT:http-user-agent=med34\n# comment\nsong.mp3\n";
        let items = parse_m3u_text(content, Path::new("."));

        assert_eq!(items.len(), 1);
        assert_eq!(items[0].title, "song");
    }

    #[test]
    fn title_uses_last_url_path_component() {
        assert_eq!(
            title_from_source("https://example.com/live/stream.m3u8?token=abc"),
            "stream.m3u8"
        );
        assert_eq!(title_from_source("https://radio.example/"), "radio.example");
    }

    #[test]
    fn format_time_switches_to_hours_when_needed() {
        assert_eq!(format_time(65.0), "01:05");
        assert_eq!(format_time(3661.0), "1:01:01");
    }
}
