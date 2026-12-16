use interprocess::local_socket::{prelude::*, GenericNamespaced, Stream};
use serde_json::{json, Value};
use std::{
    env,
    io::{BufRead, BufReader, Write},
    path::{Path, PathBuf},
    process::{Child, Command, Stdio},
    sync::mpsc::Sender,
    thread,
    time::Duration,
};

#[derive(Clone, Debug, Default)]
pub struct PlaybackSnapshot {
    pub connected: bool,
    pub paused: bool,
    pub position_seconds: f64,
    pub duration_seconds: f64,
    pub volume: f32,
}

pub struct MpvBackend {
    executable: Option<PathBuf>,
    pipe_name: String,
    child: Option<Child>,
}

impl MpvBackend {
    pub fn new(saved_executable: Option<PathBuf>) -> Self {
        let executable = saved_executable
            .filter(|path| path.is_file())
            .or_else(discover_mpv_executable);

        Self {
            executable,
            pipe_name: format!("med34-mpv-{}", std::process::id()),
            child: None,
        }
    }

    pub fn executable(&self) -> Option<&Path> {
        self.executable.as_deref()
    }

    pub fn set_executable(&mut self, path: PathBuf) {
        self.stop_process();
        self.executable = Some(path);
    }

    pub fn is_configured(&self) -> bool {
        self.executable
            .as_ref()
            .map(|path| path.is_file() || path == Path::new("mpv.exe"))
            .unwrap_or(false)
    }

    pub fn is_running(&mut self) -> bool {
        let state = match self.child.as_mut() {
            Some(child) => child.try_wait(),
            None => return false,
        };

        match state {
            Ok(None) => true,
            Ok(Some(_)) => {
                self.child.take();
                false
            }
            Err(_) => false,
        }
    }

    pub fn version(&self) -> Result<String, String> {
        let executable = self
            .executable
            .as_ref()
            .ok_or_else(|| "mpv.exe was not found. Select it in Settings.".to_owned())?;

        let mut command = Command::new(executable);
        command.arg("--version").stdout(Stdio::piped()).stderr(Stdio::piped());
        hide_console(&mut command);

        let output = command
            .output()
            .map_err(|error| format!("Could not start mpv: {error}"))?;

        if !output.status.success() {
            return Err(String::from_utf8_lossy(&output.stderr).trim().to_owned());
        }

        Ok(String::from_utf8_lossy(&output.stdout)
            .lines()
            .next()
            .unwrap_or("mpv version information unavailable")
            .to_owned())
    }

    pub fn open(&mut self, source: &str) -> Result<(), String> {
        self.ensure_started()?;
        self.send(json!({
            "command": ["loadfile", source, "replace"]
        }))
    }

    pub fn toggle_pause(&mut self) -> Result<(), String> {
        self.send(json!({"command": ["cycle", "pause"]}))
    }

    pub fn stop(&mut self) -> Result<(), String> {
        self.send(json!({"command": ["stop"]}))
    }

    pub fn seek(&mut self, seconds: f64) -> Result<(), String> {
        self.send(json!({"command": ["seek", seconds.max(0.0), "absolute"]}))
    }

    pub fn seek_relative(&mut self, seconds: f64) -> Result<(), String> {
        self.send(json!({"command": ["seek", seconds, "relative"]}))
    }

    pub fn set_volume(&mut self, volume: f32) -> Result<(), String> {
        self.send(json!({"command": ["set_property", "volume", volume.clamp(0.0, 100.0)]}))
    }

    pub fn set_speed(&mut self, speed: f32) -> Result<(), String> {
        self.send(json!({"command": ["set_property", "speed", speed.clamp(0.25, 3.0)]}))
    }

    pub fn toggle_fullscreen(&mut self) -> Result<(), String> {
        self.send(json!({"command": ["cycle", "fullscreen"]}))
    }

    pub fn load_subtitle(&mut self, path: &Path) -> Result<(), String> {
        self.send(json!({
            "command": ["sub-add", path.to_string_lossy(), "select"]
        }))
    }

    pub fn request_status(&self, sender: Sender<Result<PlaybackSnapshot, String>>) {
        let endpoint = self.pipe_name.clone();
        thread::spawn(move || {
            let result = query_status(&endpoint);
            let _ = sender.send(result);
        });
    }

    fn ensure_started(&mut self) -> Result<(), String> {
        if self.child.is_some() {
            let state = self.child.as_mut().expect("child checked above").try_wait();
            match state {
                Ok(None) => return Ok(()),
                Ok(Some(_)) => {
                    self.child.take();
                }
                Err(error) => return Err(format!("Could not inspect mpv process: {error}")),
            }
        }

        let executable = self
            .executable
            .clone()
            .or_else(discover_mpv_executable)
            .ok_or_else(|| {
                "mpv.exe is missing. Install mpv or use Settings to select mpv.exe.".to_owned()
            })?;

        if !executable.is_file() && executable != Path::new("mpv.exe") {
            return Err(format!("mpv executable not found: {}", executable.display()));
        }

        let mut command = Command::new(&executable);
        command
            .arg("--idle=yes")
            .arg("--no-terminal")
            .arg("--no-config")
            .arg("--keep-open=yes")
            .arg(format!("--input-ipc-server={}", self.pipe_name))
            .stdin(Stdio::null())
            .stdout(Stdio::null())
            .stderr(Stdio::null());
        hide_console(&mut command);

        let child = command
            .spawn()
            .map_err(|error| format!("Could not launch {}: {error}", executable.display()))?;
        self.child = Some(child);

        for _ in 0..40 {
            if connect_endpoint(&self.pipe_name).is_ok() {
                return Ok(());
            }

            let process_exit = self.child.as_mut().and_then(|child| {
                child.try_wait().ok().flatten()
            });
            if let Some(status) = process_exit {
                self.child = None;
                return Err(format!("mpv exited before becoming ready ({status})."));
            }

            thread::sleep(Duration::from_millis(75));
        }

        self.stop_process();
        Err("mpv started but its local control pipe did not become ready.".to_owned())
    }

    fn send(&mut self, message: Value) -> Result<(), String> {
        if !self.is_running() {
            self.ensure_started()?;
        }

        let mut stream = connect_endpoint(&self.pipe_name)
            .map_err(|error| format!("Could not connect to mpv: {error}"))?;

        let mut payload = serde_json::to_vec(&message)
            .map_err(|error| format!("Could not encode mpv command: {error}"))?;
        payload.push(b'\n');

        stream
            .write_all(&payload)
            .and_then(|()| stream.flush())
            .map_err(|error| format!("Could not send command to mpv: {error}"))?;

        Ok(())
    }

    fn stop_process(&mut self) {
        if let Some(mut child) = self.child.take() {
            let _ = child.kill();
            let _ = child.wait();
        }
    }
}

impl Drop for MpvBackend {
    fn drop(&mut self) {
        self.stop_process();
    }
}

fn connect_endpoint(endpoint: &str) -> Result<Stream, String> {
    let name = endpoint
        .to_ns_name::<GenericNamespaced>()
        .map_err(|error| format!("Invalid mpv IPC endpoint: {error}"))?;

    Stream::connect(name).map_err(|error| error.to_string())
}

fn query_status(endpoint: &str) -> Result<PlaybackSnapshot, String> {
    let mut stream = connect_endpoint(endpoint)
        .map_err(|error| format!("mpv is not responding: {error}"))?;

    stream
        .set_recv_timeout(Some(Duration::from_millis(350)))
        .map_err(|error| format!("Could not set mpv IPC timeout: {error}"))?;

    let properties = [
        (1_u64, "time-pos"),
        (2_u64, "duration"),
        (3_u64, "pause"),
        (4_u64, "volume"),
    ];

    for (request_id, property) in properties {
        let mut message = serde_json::to_vec(&json!({
            "command": ["get_property", property],
            "request_id": request_id
        }))
        .map_err(|error| error.to_string())?;
        message.push(b'\n');
        stream
            .write_all(&message)
            .map_err(|error| format!("Could not query mpv: {error}"))?;
    }

    let mut reader = BufReader::new(stream);
    let mut snapshot = PlaybackSnapshot {
        connected: true,
        ..Default::default()
    };
    let mut responses = 0;

    while responses < properties.len() {
        let mut line = String::new();
        match reader.read_line(&mut line) {
            Ok(0) => break,
            Ok(_) => {
                let Ok(response) = serde_json::from_str::<Value>(&line) else {
                    continue;
                };
                let Some(request_id) = response.get("request_id").and_then(Value::as_u64) else {
                    continue;
                };
                let Some(data) = response.get("data") else {
                    continue;
                };

                match request_id {
                    1 => snapshot.position_seconds = data.as_f64().unwrap_or(0.0).max(0.0),
                    2 => snapshot.duration_seconds = data.as_f64().unwrap_or(0.0).max(0.0),
                    3 => snapshot.paused = data.as_bool().unwrap_or(false),
                    4 => snapshot.volume = data.as_f64().unwrap_or(100.0) as f32,
                    _ => continue,
                }
                responses += 1;
            }
            Err(error)
                if error.kind() == std::io::ErrorKind::TimedOut
                    || error.kind() == std::io::ErrorKind::WouldBlock =>
            {
                break;
            }
            Err(error) => return Err(format!("Could not read mpv status: {error}")),
        }
    }

    Ok(snapshot)
}

fn discover_mpv_executable() -> Option<PathBuf> {
    let mut candidates = Vec::new();

    if let Ok(current_exe) = env::current_exe() {
        if let Some(directory) = current_exe.parent() {
            candidates.push(directory.join("mpv").join("mpv.exe"));
            candidates.push(directory.join("runtime").join("mpv").join("mpv.exe"));
            candidates.push(directory.join("mpv.exe"));
        }
    }

    if let Ok(current_directory) = env::current_dir() {
        candidates.push(current_directory.join("mpv").join("mpv.exe"));
    }

    candidates
        .into_iter()
        .find(|candidate| candidate.is_file())
        .or_else(|| {
            // Command::new resolves this through PATH when the application is launched.
            Some(PathBuf::from("mpv.exe"))
        })
}

#[cfg(windows)]
fn hide_console(command: &mut Command) {
    use std::os::windows::process::CommandExt;
    const CREATE_NO_WINDOW: u32 = 0x0800_0000;
    command.creation_flags(CREATE_NO_WINDOW);
}

#[cfg(not(windows))]
fn hide_console(_command: &mut Command) {}
