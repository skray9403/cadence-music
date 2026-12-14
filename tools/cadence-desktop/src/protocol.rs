use serde::{Deserialize, Serialize};
use std::io::{self, Read, Write};
use std::net::{IpAddr, TcpStream, UdpSocket};
use std::process::{Child, Command, Stdio};
use std::time::Duration;

pub const MAX_FRAME_BYTES: usize = 512 * 1024;

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct QueueTrack {
    #[serde(rename = "videoId")]
    pub video_id: String,
    #[serde(default)]
    pub title: String,
    #[serde(default)]
    pub artists: Vec<String>,
    #[serde(rename = "durationSec", default)]
    pub duration_sec: u64,
    #[serde(rename = "thumbnailUrl", default)]
    pub thumbnail_url: Option<String>,
}

impl QueueTrack {
    pub fn artist_display(&self) -> String {
        if self.artists.is_empty() {
            "YouTube Music".to_string()
        } else {
            self.artists.join(", ")
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct RemotePlaybackState {
    #[serde(rename = "activeVideoId", skip_serializing_if = "Option::is_none")]
    pub active_video_id: Option<String>,
    #[serde(rename = "positionMs")]
    pub position_ms: u64,
    #[serde(rename = "durationMs")]
    pub duration_ms: u64,
    #[serde(rename = "isPlaying")]
    pub is_playing: bool,
    pub volume: f64,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub title: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub artist: Option<String>,
}

#[derive(Debug, Clone)]
pub struct DiscoveredPeer {
    pub device_id: String,
    pub name: String,
    pub host: String,
    pub port: u16,
    pub platform: String,
}

pub struct AvahiGuard(Option<Child>);
impl Drop for AvahiGuard {
    fn drop(&mut self) {
        if let Some(mut c) = self.0.take() {
            let _ = c.kill();
            let _ = c.wait();
        }
    }
}

pub fn is_valid_video_id(id: &str) -> bool {
    let len = id.len();
    (6..=16).contains(&len)
        && id
            .bytes()
            .all(|b| b.is_ascii_alphanumeric() || b == b'_' || b == b'-')
}

pub fn is_lan_or_loopback(ip: IpAddr) -> bool {
    match ip {
        IpAddr::V4(v4) => {
            let oct = v4.octets();
            let is_cgnat = oct[0] == 100 && (oct[1] & 0xc0) == 64; // Tailscale 100.64.0.0/10
            v4.is_loopback() || v4.is_private() || v4.is_link_local() || is_cgnat
        }
        IpAddr::V6(v6) => {
            v6.is_loopback()
                || ((v6.segments()[0] & 0xfe00) == 0xfc00)
                || ((v6.segments()[0] & 0xffc0) == 0xfe80)
        }
    }
}

pub fn read_frame(stream: &mut TcpStream) -> io::Result<serde_json::Value> {
    let mut len_buf = [0u8; 4];
    stream.read_exact(&mut len_buf)?;
    let len = u32::from_be_bytes(len_buf) as usize;
    if len == 0 || len > MAX_FRAME_BYTES {
        return Err(io::Error::new(
            io::ErrorKind::InvalidData,
            format!("frame length out of bounds: {len}"),
        ));
    }
    let mut payload = vec![0u8; len];
    stream.read_exact(&mut payload)?;
    serde_json::from_slice(&payload).map_err(|e| io::Error::new(io::ErrorKind::InvalidData, e))
}

pub fn write_frame(stream: &mut TcpStream, value: &serde_json::Value) -> io::Result<()> {
    let body = serde_json::to_vec(value)
        .map_err(|e| io::Error::new(io::ErrorKind::InvalidData, e))?;
    if body.len() > MAX_FRAME_BYTES {
        return Err(io::Error::new(
            io::ErrorKind::InvalidData,
            "outgoing frame exceeds MAX_FRAME_BYTES",
        ));
    }
    let len = (body.len() as u32).to_be_bytes();
    stream.write_all(&len)?;
    stream.write_all(&body)?;
    stream.flush()
}

pub fn send_frame(
    host: &str,
    port: u16,
    value: &serde_json::Value,
) -> io::Result<serde_json::Value> {
    let addr = format!("{host}:{port}");
    let mut stream = TcpStream::connect(&addr)?;
    stream.set_read_timeout(Some(Duration::from_secs(4)))?;
    stream.set_write_timeout(Some(Duration::from_secs(4)))?;
    write_frame(&mut stream, value)?;
    read_frame(&mut stream)
}

pub fn spawn_avahi_publisher(
    device_id: &str,
    device_name: &str,
    port: u16,
    bt_mac: Option<&str>,
) -> AvahiGuard {
    let svc_name = format!("Nectar-{}", &device_id[..device_id.len().min(6)]);
    let mut cmd = Command::new("avahi-publish-service");
    cmd.args([
        "--",
        &svc_name,
        "_nectarcast._udp",
        &port.to_string(),
        &format!("id={device_id}"),
        &format!("name={device_name}"),
        "plat=2",
        "t=tcp",
    ]);
    if let Some(mac) = bt_mac {
        cmd.arg(format!("bt={mac}"));
    }
    let child = cmd
        .stdin(Stdio::null())
        .stdout(Stdio::null())
        .stderr(Stdio::null())
        .spawn()
        .ok();
    AvahiGuard(child)
}

pub fn browse_avahi_peers(self_device_id: &str) -> Vec<DiscoveredPeer> {
    let Ok(out) = Command::new("avahi-browse")
        .args(["-r", "-p", "-t", "_nectarcast._udp"])
        .output()
    else {
        return Vec::new();
    };
    let text = String::from_utf8_lossy(&out.stdout);
    let mut seen = std::collections::HashSet::new();
    let mut peers = Vec::new();
    for line in text.lines() {
        if !line.starts_with('=') {
            continue;
        }
        let cols: Vec<&str> = line.split(';').collect();
        if cols.len() < 10 {
            continue;
        }
        let host = cols[7].trim().to_string();
        let Ok(port) = cols[8].trim().parse::<u16>() else {
            continue;
        };
        if host.is_empty() || host.contains(':') || port == 0 {
            continue;
        }
        let txt = cols[9];
        let mut id = cols[3].to_string();
        let mut name = cols[3].to_string();
        let mut plat = "Device".to_string();
        for token in txt.split('"') {
            if let Some(v) = token.strip_prefix("id=") {
                if !v.is_empty() {
                    id = v.to_string();
                }
            } else if let Some(v) = token.strip_prefix("name=") {
                if !v.is_empty() {
                    name = v.to_string();
                }
            } else if let Some(v) = token.strip_prefix("plat=") {
                plat = match v {
                    "0" => "Android".to_string(),
                    "1" => "Windows".to_string(),
                    "2" => "Linux".to_string(),
                    "3" => "TV".to_string(),
                    _ => "Device".to_string(),
                };
            }
        }
        if id == self_device_id || !seen.insert(id.clone()) {
            continue;
        }
        peers.push(DiscoveredPeer {
            device_id: id,
            name,
            host,
            port,
            platform: plat,
        });
    }
    peers
}

pub fn default_hostname() -> String {
    std::fs::read_to_string("/etc/hostname")
        .ok()
        .map(|s| s.trim().to_string())
        .filter(|s| !s.is_empty())
        .unwrap_or_else(|| "Fedora GNOME".to_string())
}


pub fn detect_lan_ipv4() -> String {
    UdpSocket::bind("0.0.0.0:0")
        .ok()
        .and_then(|s| {
            s.connect("8.8.8.8:80").ok()?;
            Some(s.local_addr().ok()?.ip().to_string())
        })
        .unwrap_or_else(|| "127.0.0.1".to_string())
}

pub fn detect_bluetooth_mac() -> Option<String> {
    std::fs::read_to_string("/sys/class/bluetooth/hci0/address")
        .ok()
        .map(|s| s.trim().to_uppercase())
        .filter(|s| s.len() == 17 && s.contains(':'))
}


pub fn constant_time_eq(a: &[u8], b: &[u8]) -> bool {
    if a.is_empty() || a.len() != b.len() {
        return false;
    }
    let mut diff: u8 = 0;
    for (&x, &y) in a.iter().zip(b.iter()) {
        diff |= x ^ y;
    }
    diff == 0
}

pub fn random_hex(num_bytes: usize) -> String {
    let mut buf = vec![0u8; num_bytes];
    if let Ok(mut f) = std::fs::File::open("/dev/urandom") {
        let _ = f.read_exact(&mut buf);
    } else {
        // Fallback seeded from time + pid if /dev/urandom is unavailable
        let seed = std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap_or_default()
            .as_nanos() as u64
            ^ (std::process::id() as u64).rotate_left(17);
        let mut x = seed;
        for b in &mut buf {
            x = x.wrapping_mul(6364136223846793005).wrapping_add(1442695040888963407);
            *b = (x >> 56) as u8;
        }
    }
    buf.iter().map(|b| format!("{b:02x}")).collect()
}

pub fn load_or_create_identity(app_dir: &str) -> (String, String) {
    use std::os::unix::fs::PermissionsExt;
    let base = std::env::var("XDG_CONFIG_HOME")
        .ok()
        .filter(|s| !s.trim().is_empty())
        .map(std::path::PathBuf::from)
        .or_else(|| std::env::var("HOME").ok().map(|h| std::path::PathBuf::from(h).join(".config")))
        .unwrap_or_else(|| std::path::PathBuf::from("."));
    let dir = base.join(app_dir);
    let _ = std::fs::create_dir_all(&dir);
    let _ = std::fs::set_permissions(&dir, std::fs::Permissions::from_mode(0o700));
    let file_path = dir.join("identity.json");

    if let Ok(raw) = std::fs::read_to_string(&file_path) {
        if let Ok(val) = serde_json::from_str::<serde_json::Value>(&raw) {
            let id = val.get("deviceId").and_then(|v| v.as_str()).unwrap_or("").trim();
            let tok = val.get("pairingToken").and_then(|v| v.as_str()).unwrap_or("").trim();
            if id.len() >= 16 && tok.len() >= 16 {
                return (id.to_string(), tok.to_string());
            }
        }
    }

    let id = random_hex(16);
    let tok = random_hex(16);
    let payload = serde_json::json!({ "deviceId": id, "pairingToken": tok });
    if let Ok(text) = serde_json::to_string_pretty(&payload) {
        if std::fs::write(&file_path, text).is_ok() {
            let _ = std::fs::set_permissions(&file_path, std::fs::Permissions::from_mode(0o600));
        }
    }
    (id, tok)
}

pub fn url_encode_component(input: &str) -> String {
    let mut out = String::with_capacity(input.len());
    for b in input.bytes() {
        match b {
            b'A'..=b'Z' | b'a'..=b'z' | b'0'..=b'9' | b'-' | b'_' | b'.' | b'~' => {
                out.push(b as char);
            }
            _ => out.push_str(&format!("%{b:02X}")),
        }
    }
    out
}

pub fn private_runtime_socket_path(app_dir: &str, filename: &str) -> std::path::PathBuf {
    use std::os::unix::fs::PermissionsExt;
    let base = std::env::var("XDG_RUNTIME_DIR")
        .ok()
        .filter(|s| !s.trim().is_empty())
        .map(std::path::PathBuf::from)
        .or_else(|| std::env::var("HOME").ok().map(|h| std::path::PathBuf::from(h).join(".cache")))
        .unwrap_or_else(|| std::path::PathBuf::from("."));
    let dir = base.join(app_dir);
    let _ = std::fs::create_dir_all(&dir);
    let _ = std::fs::set_permissions(&dir, std::fs::Permissions::from_mode(0o700));
    dir.join(filename)
}

pub fn sanitize_art_url(raw: Option<&str>) -> Option<String> {
    let trimmed = raw?.trim();
    if trimmed.is_empty() || !trimmed.starts_with("https://") {
        return None;
    }
    let rest = &trimmed["https://".len()..];
    let host_port = rest.split('/').next()?;
    let host = host_port.split(':').next()?.to_ascii_lowercase();
    let trusted = ["ytimg.com", "ggpht.com", "googleusercontent.com", "mzstatic.com"];
    if trusted.iter().any(|t| host == *t || host.ends_with(&format!(".{t}"))) {
        Some(trimmed.to_string())
    } else {
        None
    }
}
