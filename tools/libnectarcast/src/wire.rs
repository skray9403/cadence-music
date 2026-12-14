use crate::error::{NectarError, Result};
use serde::{Deserialize, Serialize};
use std::net::IpAddr;

pub const PROTOCOL_VERSION: u8 = 2;
pub const MAX_FRAME_BYTES: usize = 512 * 1024;
pub const MAX_QUEUE_TRACKS: usize = 64;

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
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
    pub fn sanitized(mut self) -> Option<Self> {
        if !is_valid_video_id(&self.video_id) {
            return None;
        }
        self.thumbnail_url = sanitize_art_url(self.thumbnail_url.as_deref());
        Some(self)
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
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

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
#[serde(tag = "cmd", rename_all = "snake_case")]
pub enum PlaybackCommand {
    Handoff {
        tracks: Vec<QueueTrack>,
        start_index: usize,
        position_ms: u64,
        auto_play: bool,
    },
    Play,
    Pause,
    Stop,
    Next,
    Prev,
    Seek {
        position_ms: u64,
    },
    SetVolume {
        volume: f64,
    },
    SyncQueue {
        tracks: Vec<QueueTrack>,
        active_index: usize,
    },
}

#[derive(Debug, Clone, Copy, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "snake_case")]
pub enum AudioCodec {
    Opus48k,
    Flac,
    Pcm16Le48k,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
#[serde(tag = "type", rename_all = "snake_case")]
pub enum FramePayload {
    Hello {
        device_id: String,
        name: String,
        capabilities: Vec<String>,
    },
    StatePush(RemotePlaybackState),
    Command(PlaybackCommand),
    ClockPing {
        t1_us: u64,
    },
    ClockPong {
        t1_us: u64,
        t2_us: u64,
        t3_us: u64,
    },
    AudioChunk {
        stream_seq: u32,
        pts_us: u64,
        codec: AudioCodec,
        #[serde(with = "serde_bytes_vec")]
        data: Vec<u8>,
    },
    Ack {
        seq: u64,
    },
    Error {
        code: String,
        message: String,
    },
}

mod serde_bytes_vec {
    use serde::{Deserializer, Serializer};

    pub fn serialize<S>(bytes: &Vec<u8>, serializer: S) -> Result<S::Ok, S::Error>
    where
        S: Serializer,
    {
        serializer.serialize_bytes(bytes)
    }

    pub fn deserialize<'de, D>(deserializer: D) -> Result<Vec<u8>, D::Error>
    where
        D: Deserializer<'de>,
    {
        struct BytesVisitor;
        impl<'de> serde::de::Visitor<'de> for BytesVisitor {
            type Value = Vec<u8>;
            fn expecting(&self, f: &mut std::fmt::Formatter) -> std::fmt::Result {
                f.write_str("a byte buffer or sequence of u8")
            }
            fn visit_bytes<E: serde::de::Error>(self, v: &[u8]) -> Result<Self::Value, E> {
                Ok(v.to_vec())
            }
            fn visit_byte_buf<E: serde::de::Error>(self, v: Vec<u8>) -> Result<Self::Value, E> {
                Ok(v)
            }
            fn visit_seq<A: serde::de::SeqAccess<'de>>(
                self,
                mut seq: A,
            ) -> Result<Self::Value, A::Error> {
                let mut out = Vec::new();
                while let Some(b) = seq.next_element::<u8>()? {
                    out.push(b);
                }
                Ok(out)
            }
        }
        deserializer.deserialize_any(BytesVisitor)
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct NectarFrame {
    pub version: u8,
    pub epoch: u64,
    pub seq: u64,
    pub payload: FramePayload,
}

impl NectarFrame {
    pub fn new(epoch: u64, seq: u64, payload: FramePayload) -> Self {
        Self {
            version: PROTOCOL_VERSION,
            epoch,
            seq,
            payload,
        }
    }

    /// Encode frame to compact CBOR bytes with strict size enforcement.
    pub fn encode_cbor(&self) -> Result<Vec<u8>> {
        let mut buf = Vec::with_capacity(256);
        ciborium::into_writer(self, &mut buf)
            .map_err(|e| NectarError::Serialization(e.to_string()))?;
        if buf.len() > MAX_FRAME_BYTES {
            return Err(NectarError::FrameTooLarge(buf.len(), MAX_FRAME_BYTES));
        }
        Ok(buf)
    }

    /// Decode CBOR bytes into a NectarFrame, enforcing version and size bounds.
    pub fn decode_cbor(bytes: &[u8]) -> Result<Self> {
        if bytes.is_empty() {
            return Err(NectarError::EmptyFrame);
        }
        if bytes.len() > MAX_FRAME_BYTES {
            return Err(NectarError::FrameTooLarge(bytes.len(), MAX_FRAME_BYTES));
        }
        let frame: Self = ciborium::from_reader(bytes)
            .map_err(|e| NectarError::Serialization(e.to_string()))?;
        if frame.version != PROTOCOL_VERSION {
            return Err(NectarError::Serialization(format!(
                "unsupported protocol version: {}",
                frame.version
            )));
        }
        Ok(frame)
    }
}

/// Enforces monotonic `(epoch, seq)` ordering on reliable control streams to block replays.
#[derive(Debug, Default, Clone)]
pub struct ReplayGuard {
    last_epoch: u64,
    last_seq: u64,
    initialized: bool,
}

impl ReplayGuard {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn check_and_advance(&mut self, epoch: u64, seq: u64) -> Result<()> {
        if !self.initialized {
            self.last_epoch = epoch;
            self.last_seq = seq;
            self.initialized = true;
            return Ok(());
        }
        if epoch > self.last_epoch || (epoch == self.last_epoch && seq > self.last_seq) {
            self.last_epoch = epoch;
            self.last_seq = seq;
            Ok(())
        } else {
            Err(NectarError::ReplayRejected { epoch, seq })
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

pub fn is_lan_or_tailscale(ip: IpAddr) -> bool {
    match ip {
        IpAddr::V4(v4) => {
            let oct = v4.octets();
            let is_cgnat = oct[0] == 100 && (oct[1] & 0xc0) == 64;
            v4.is_loopback() || v4.is_private() || v4.is_link_local() || is_cgnat
        }
        IpAddr::V6(v6) => {
            v6.is_loopback()
                || ((v6.segments()[0] & 0xfe00) == 0xfc00)
                || ((v6.segments()[0] & 0xffc0) == 0xfe80)
        }
    }
}
