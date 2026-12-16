#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

mod app;
mod backend;

fn main() -> eframe::Result<()> {
    let options = eframe::NativeOptions {
        viewport: egui::ViewportBuilder::default()
            .with_title("med34 | Desktop")
            .with_inner_size([1280.0, 820.0])
            .with_min_inner_size([920.0, 640.0]),
        ..Default::default()
    };

    eframe::run_native(
        "med34 | Desktop",
        options,
        Box::new(|creation_context| Ok(Box::new(app::Med34App::new(creation_context)))),
    )
}
