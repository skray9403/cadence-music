pub mod audio;
pub mod clock;
pub mod discovery;
pub mod error;
pub mod ffi;
pub mod identity;
pub mod noise_transport;
pub mod pairing;
pub mod quic_transport;
pub mod wire;

pub use audio::{AudioFrame, JitterBuffer, PlayoutDecision};
pub use clock::{now_monotonic_us, ClockSample, ClockSyncFilter};
pub use error::{NectarError, Result};
pub use identity::{DeviceIdentity, IdentityBundle, TrustStore, TrustedPeer};
pub use noise_transport::NoiseSession;
pub use pairing::{PairingOutcome, PairingRole, Spake2Pairing};
pub use quic_transport::{race_quic_paths, CandidatePath, QuicNode, QuicSession};
pub use wire::{
    AudioCodec, FramePayload, NectarFrame, PlaybackCommand, QueueTrack, RemotePlaybackState,
    ReplayGuard, MAX_FRAME_BYTES, PROTOCOL_VERSION,
};
