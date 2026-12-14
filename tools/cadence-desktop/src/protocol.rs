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
        IpAddr::V4(v4) => v4.is_loopback() || v4.is_private() || v4.is_link_local(),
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

pub fn generate_device_id(seed: &str) -> String {
    let mut hash: u64 = 0xcbf29ce484222325;
    for b in seed.as_bytes() {
        hash ^= *b as u64;
        hash = hash.wrapping_mul(0x100000001b3);
    }
    let machine_id = std::fs::read_to_string("/etc/machine-id").unwrap_or_default();
    let mut h2: u64 = 0x84222325cbf29ce4;
    for b in machine_id.trim().as_bytes() {
        h2 ^= *b as u64;
        h2 = h2.wrapping_mul(0x100000001b3);
    }
    format!("{hash:016x}{h2:016x}")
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
