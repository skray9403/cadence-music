use crate::error::{NectarError, Result};
use serde::{Deserialize, Serialize};
use tokio::io::{AsyncRead, AsyncReadExt, AsyncWrite, AsyncWriteExt};

pub const PROTOCOL_VERSION: u16 = 2;
pub const MAX_CONTROL_FRAME_BYTES: usize = 512 * 1024;
pub const MAX_QUEUE_LEN: usize = 50;

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Capabilities {
    pub cloud_handoff: bool,
    pub direct_audio: bool,
    pub codecs: Vec<String>,
    pub clock_sync: bool,
}

impl Default for Capabilities {
    fn default() -> Self {
        Self {
            cloud_handoff: true,
            direct_audio: false,
            codecs: vec!["opus".to_string(), "flac".to_string(), "pcm".to_string()],
            clock_sync: true,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct QueueTrack {
    pub video_id: String,
    #[serde(default)]
    pub title: String,
    #[serde(default)]
    pub artists: Vec<String>,
    #[serde(default)]
    pub duration_sec: u64,
    #[serde(default)]
    pub thumbnail_url: Option<String>,
}

impl QueueTrack {
    pub fn validate(&self) -> Result<()> {
        if !is_valid_video_id(&self.video_id) {
            return Err(NectarError::Protocol(format!(
                "invalid video_id: {}",
                self.video_id
            )));
        }
        Ok(())
    }

    pub fn sanitized_thumbnail(&self) -> Option<String> {
        sanitize_art_url(self.thumbnail_url.as_deref())
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct PlaybackState {
    pub active_video_id: Option<String>,
    pub position_ms: u64,
    pub duration_ms: u64,
    pub is_playing: bool,
    pub volume: f32,
    pub title: Option<String>,
    pub artist: Option<String>,
    pub updated_unix_ms: u64,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub enum PlaybackCommand {
    Play,
    Pause,
    Toggle,
    Stop,
    Next,
    Prev,
    Seek { position_ms: u64 },
    SetVolume { volume: f32 },
    QueueAppend { tracks: Vec<QueueTrack> },
    QueueReplace { tracks: Vec<QueueTrack>, start_index: usize },
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub enum WireMessage {
    Hello {
        device_id: String,
        device_name: String,
        capabilities: Capabilities,
    },
    Handoff {
        track: QueueTrack,
        queue: Vec<QueueTrack>,
        position_ms: u64,
        autoplay: bool,
    },
    Control(PlaybackCommand),
    /// Event-driven state push from receiver to subscribed controllers (replaces 2.5s polling).
    StatePush(PlaybackState),
    /// Lightweight 4-timestamp PTP/NTP clock sync for multi-room & Phase 3 direct audio.
    ClockPing {
        t1_us: u64,
    },
    ClockPong {
        t1_us: u64,
        t2_us: u64,
        t3_us: u64,
    },
    Ack {
        for_seq: u64,
        ok: bool,
        error: Option<String>,
    },
    Goodbye,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct WireEnvelope {
    pub version: u16,
    pub epoch: u64,
    pub seq: u64,
    pub message: WireMessage,
}

/// Strictly monotonic anti-replay guard for a session's ordered control stream.
#[derive(Debug, Default, Clone)]
pub struct ReplayGuard {
    last_epoch: u64,
    last_seq: u64,
    initialized: bool,
}

impl ReplayGuard {
    pub fn check_and_advance(&mut self, epoch: u64, seq: u64) -> Result<()> {
        if !self.initialized {
            self.initialized = true;
            self.last_epoch = epoch;
            self.last_seq = seq;
            return Ok(());
        }
        if epoch < self.last_epoch || (epoch == self.last_epoch && seq <= self.last_seq) {
            return Err(NectarError::Replay { epoch, seq });
        }
        self.last_epoch = epoch;
        self.last_seq = seq;
        Ok(())
    }
}

pub fn encode_envelope(env: &WireEnvelope) -> Result<Vec<u8>> {
    let mut buf = Vec::with_capacity(256);
    ciborium::into_writer(env, &mut buf).map_err(|e| NectarError::Codec(e.to_string()))?;
    if buf.len() > MAX_CONTROL_FRAME_BYTES {
        return Err(NectarError::Protocol(format!(
            "encoded frame exceeds max size: {}",
            buf.len()
        )));
    }
    Ok(buf)
}

pub fn decode_envelope(bytes: &[u8]) -> Result<WireEnvelope> {
    if bytes.is_empty() || bytes.len() > MAX_CONTROL_FRAME_BYTES {
        return Err(NectarError::Protocol(format!(
            "frame size out of bounds: {}",
            bytes.len()
        )));
    }
    let env: WireEnvelope =
        ciborium::from_reader(bytes).map_err(|e| NectarError::Codec(e.to_string()))?;
    if env.version != PROTOCOL_VERSION {
        return Err(NectarError::Protocol(format!(
            "unsupported protocol version: {}",
            env.version
        )));
    }
    validate_message(&env.message)?;
    Ok(env)
}

fn validate_message(msg: &WireMessage) -> Result<()> {
    match msg {
        WireMessage::Handoff { track, queue, .. } => {
            track.validate()?;
            if queue.len() > MAX_QUEUE_LEN {
                return Err(NectarError::Protocol(format!(
                    "queue exceeds max length {}",
                    MAX_QUEUE_LEN
                )));
            }
            for item in queue {
                item.validate()?;
            }
        }
        WireMessage::Control(PlaybackCommand::SetVolume { volume }) => {
            if !volume.is_finite() || !(0.0..=1.0).contains(volume) {
                return Err(NectarError::Protocol("volume must be within 0.0..=1.0".into()));
            }
        }
        WireMessage::Control(PlaybackCommand::QueueAppend { tracks })
        | WireMessage::Control(PlaybackCommand::QueueReplace { tracks, .. }) => {
            if tracks.len() > MAX_QUEUE_LEN {
                return Err(NectarError::Protocol("queue exceeds max length".into()));
            }
            for item in tracks {
                item.validate()?;
            }
        }
        _ => {}
    }
    Ok(())
}

pub async fn write_cbor_frame<W: AsyncWrite + Unpin>(
    writer: &mut W,
    env: &WireEnvelope,
) -> Result<()> {
    let body = encode_envelope(env)?;
    let len = (body.len() as u32).to_be_bytes();
    writer.write_all(&len).await?;
    writer.write_all(&body).await?;
    writer.flush().await?;
    Ok(())
}

pub async fn read_cbor_frame<R: AsyncRead + Unpin>(reader: &mut R) -> Result<WireEnvelope> {
    let mut len_buf = [0u8; 4];
    reader.read_exact(&mut len_buf).await?;
    let len = u32::from_be_bytes(len_buf) as usize;
    if len == 0 || len > MAX_CONTROL_FRAME_BYTES {
        return Err(NectarError::Protocol(format!(
            "incoming frame length out of bounds: {len}"
        )));
    }
    let mut payload = vec![0u8; len];
    reader.read_exact(&mut payload).await?;
    decode_envelope(&payload)
}

pub fn is_valid_video_id(id: &str) -> bool {
    let len = id.len();
    (6..=16).contains(&len)
        && id
            .bytes()
            .all(|b| b.is_ascii_alphanumeric() || b == b'_' || b == b'-')
}

pub fn sanitize_art_url(raw: Option<&str>) -> Option<String> {
    let trimmed = raw?.trim();
    if trimmed.is_empty() || !trimmed.starts_with("https://") {
        return None;
    }
    let rest = &trimmed["https://".len()..];
    let host_port = rest.split('/').next()?;
    let host = host_port.split(':').next()?.to_ascii_lowercase();
    let trusted = [
        "ytimg.com",
        "ggpht.com",
        "googleusercontent.com",
        "mzstatic.com",
    ];
    if trusted
        .iter()
        .any(|t| host == *t || host.ends_with(&format!(".{t}")))
    {
        Some(trimmed.to_string())
    } else {
        None
    }
}
