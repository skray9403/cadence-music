use crate::protocol::{QueueTrack, RemotePlaybackState};
use serde_json::{json, Value};
use std::io::{BufRead, BufReader, Write};
use std::os::unix::net::UnixStream;
use std::path::PathBuf;
use std::process::{Child, Command, Stdio};
use std::time::{Duration, Instant};

pub struct PlayerEngine {
    pub dry_run: bool,
    pub queue: Vec<QueueTrack>,
    pub queue_index: usize,
    pub is_playing: bool,
    pub position_ms: u64,
    pub duration_ms: u64,
    pub volume: f64,
    last_tick: Instant,
    mpv_child: Option<Child>,
    ipc_path: PathBuf,
}

impl PlayerEngine {
    pub fn new(dry_run: bool) -> Self {
        let ipc_path = crate::protocol::private_runtime_socket_path(
            "cadence-desktop",
            &format!("mpv-{}.sock", std::process::id()),
        );
        Self {
            dry_run,
            queue: Vec::new(),
            queue_index: 0,
            is_playing: false,
            position_ms: 0,
            duration_ms: 0,
            volume: 1.0,
            last_tick: Instant::now(),
            mpv_child: None,
            ipc_path,
        }
    }

    pub fn current_track(&self) -> Option<&QueueTrack> {
        self.queue.get(self.queue_index)
    }

    pub fn play_queue(&mut self, queue: Vec<QueueTrack>, start_index: usize, position_ms: u64, is_playing: bool) {
        if queue.is_empty() {
            return;
        }
        self.queue = queue;
        self.queue_index = start_index.min(self.queue.len() - 1);
        self.position_ms = position_ms;
        self.duration_ms = self.current_track().map(|t| t.duration_sec * 1000).unwrap_or(0);
        self.is_playing = is_playing;
        self.last_tick = Instant::now();
        self.start_current_track();
    }

    pub fn load_handoff(
        &mut self,
        active_video_id: &str,
        queue: Vec<QueueTrack>,
        position_ms: u64,
        is_playing: bool,
        controller_name: &str,
    ) {
        let q = if queue.is_empty() {
            vec![QueueTrack {
                video_id: active_video_id.to_string(),
                title: format!("YouTube Track ({active_video_id})"),
                artists: vec![controller_name.to_string()],
                duration_sec: 0,
                thumbnail_url: None,
            }]
        } else {
            queue
        };
        let idx = q.iter().position(|t| t.video_id == active_video_id).unwrap_or(0);
        self.play_queue(q, idx, position_ms, is_playing);
    }

    pub fn enqueue(&mut self, track: QueueTrack) {
        let was_empty = self.queue.is_empty();
        self.queue.push(track);
        if was_empty {
            self.queue_index = 0;
            self.position_ms = 0;
            self.is_playing = true;
            self.start_current_track();
        }
    }

    pub fn jump_to_index(&mut self, idx: usize) {
        if idx < self.queue.len() {
            self.queue_index = idx;
            self.position_ms = 0;
            self.is_playing = true;
            self.start_current_track();
        }
    }

    fn start_current_track(&mut self) {
        self.stop_mpv();
        let Some(track) = self.current_track().cloned() else {
            return;
        };
        self.duration_ms = track.duration_sec * 1000;
        self.last_tick = Instant::now();

        notify_gnome(&format!("Cadence · {}", track.title), &track.artist_display());

        if self.dry_run {
            return;
        }

        let _ = std::fs::remove_file(&self.ipc_path);
        let url = format!("https://music.youtube.com/watch?v={}", track.video_id);
        let start_arg = format!("--start={:.2}", self.position_ms as f64 / 1000.0);
        let vol_arg = format!("--volume={:.0}", (self.volume * 100.0).clamp(0.0, 100.0));
        let ipc_arg = format!("--input-ipc-server={}", self.ipc_path.display());

        let mut cmd = Command::new("mpv");
        cmd.args([
            "--no-video",
            "--really-quiet",
            "--ytdl-format=bestaudio/best",
            &start_arg,
            &vol_arg,
            &ipc_arg,
        ]);
        if !self.is_playing {
            cmd.arg("--pause");
        }
        cmd.arg(&url)
            .stdin(Stdio::null())
            .stdout(Stdio::null())
            .stderr(Stdio::null());

        match cmd.spawn() {
            Ok(child) => {
                self.mpv_child = Some(child);
            }
            Err(_) => {
                self.dry_run = true;
            }
        }
    }

    pub fn handle_command(&mut self, action: &str, position_ms: Option<u64>, volume: Option<f64>) {
        self.refresh_position();
        match action {
            "play" => {
                self.is_playing = true;
                self.last_tick = Instant::now();
                let _ = self.mpv_command(json!({"command": ["set_property", "pause", false]}));
            }
            "pause" => {
                self.is_playing = false;
                let _ = self.mpv_command(json!({"command": ["set_property", "pause", true]}));
            }
            "toggle" => {
                let next = !self.is_playing;
                self.handle_command(if next { "play" } else { "pause" }, None, None);
            }
            "seek" => {
                if let Some(pos) = position_ms {
                    self.position_ms = pos;
                    self.last_tick = Instant::now();
                    let _ = self.mpv_command(json!({
                        "command": ["seek", pos as f64 / 1000.0, "absolute"]
                    }));
                }
            }
            "set_volume" => {
                if let Some(v) = volume {
                    let clamped = v.clamp(0.0, 1.0);
                    self.volume = clamped;
                    let _ = self.mpv_command(json!({
                        "command": ["set_property", "volume", clamped * 100.0]
                    }));
                }
            }
            "next" => {
                if !self.queue.is_empty() {
                    self.queue_index = (self.queue_index + 1) % self.queue.len();
                    self.position_ms = 0;
                    self.is_playing = true;
                    self.start_current_track();
                }
            }
            "previous" => {
                if !self.queue.is_empty() {
                    if self.position_ms > 3_500 {
                        self.handle_command("seek", Some(0), None);
                    } else {
                        self.queue_index = (self.queue_index + self.queue.len() - 1) % self.queue.len();
                        self.position_ms = 0;
                        self.is_playing = true;
                        self.start_current_track();
                    }
                }
            }
            _ => {}
        }
    }

    pub fn release(&mut self) -> RemotePlaybackState {
        let snap = self.snapshot();
        self.is_playing = false;
        self.stop_mpv();
        snap
    }

    pub fn poll_and_check_eof(&mut self) -> bool {
        self.refresh_position();
        if let Some(child) = self.mpv_child.as_mut() {
            if let Ok(Some(_)) = child.try_wait() {
                self.mpv_child = None;
                if self.is_playing && self.queue.len() > 1 {
                    self.queue_index = (self.queue_index + 1) % self.queue.len();
                    self.position_ms = 0;
                    self.start_current_track();
                    return true;
                } else if self.is_playing {
                    self.is_playing = false;
                }
            }
        }
        false
    }

    pub fn snapshot(&mut self) -> RemotePlaybackState {
        self.refresh_position();
        let track = self.current_track();
        RemotePlaybackState {
            active_video_id: track.map(|t| t.video_id.clone()),
            position_ms: self.position_ms,
            duration_ms: self.duration_ms,
            is_playing: self.is_playing,
            volume: self.volume,
            title: track.map(|t| t.title.clone()),
            artist: track.map(|t| t.artist_display()),
        }
    }

    fn refresh_position(&mut self) {
        if !self.dry_run && self.mpv_child.is_some() {
            if let Some(pos_sec) = self.mpv_get_f64("time-pos") {
                self.position_ms = (pos_sec.max(0.0) * 1000.0) as u64;
                self.last_tick = Instant::now();
            }
            if let Some(dur_sec) = self.mpv_get_f64("duration") {
                if dur_sec > 0.0 {
                    self.duration_ms = (dur_sec * 1000.0) as u64;
                }
            }
            return;
        }
        if self.is_playing {
            let elapsed = self.last_tick.elapsed().as_millis() as u64;
            self.position_ms = self.position_ms.saturating_add(elapsed);
            if self.duration_ms > 0 && self.position_ms > self.duration_ms {
                self.position_ms = self.duration_ms;
            }
            self.last_tick = Instant::now();
        }
    }

    fn mpv_get_f64(&self, prop: &str) -> Option<f64> {
        let resp = self.mpv_command(json!({"command": ["get_property", prop]}))?;
        resp.get("data")?.as_f64()
    }

    fn mpv_command(&self, payload: Value) -> Option<Value> {
        let mut stream = UnixStream::connect(&self.ipc_path).ok()?;
        stream.set_read_timeout(Some(Duration::from_millis(180))).ok()?;
        stream.set_write_timeout(Some(Duration::from_millis(180))).ok()?;
        let mut line = serde_json::to_string(&payload).ok()?;
        line.push('\n');
        stream.write_all(line.as_bytes()).ok()?;
        stream.flush().ok()?;
        let mut reader = BufReader::new(stream);
        let mut resp_line = String::new();
        reader.read_line(&mut resp_line).ok()?;
        serde_json::from_str(&resp_line).ok()
    }

    pub fn stop_mpv(&mut self) {
        if let Some(mut child) = self.mpv_child.take() {
            let _ = child.kill();
            let _ = child.wait();
        }
        let _ = std::fs::remove_file(&self.ipc_path);
    }
}

impl Drop for PlayerEngine {
    fn drop(&mut self) {
        self.stop_mpv();
    }
}

fn notify_gnome(summary: &str, body: &str) {
    let _ = Command::new("notify-send")
        .args(["-a", "Cadence", "-i", "audio-x-generic-symbolic", "--", summary, body])
        .stdin(Stdio::null())
        .stdout(Stdio::null())
        .stderr(Stdio::null())
        .spawn();
}
