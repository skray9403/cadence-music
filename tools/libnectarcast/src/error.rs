use thiserror::Error;

#[derive(Debug, Error)]
pub enum NectarError {
    #[error("I/O error: {0}")]
    Io(#[from] std::io::Error),

    #[error("frame size {0} exceeds maximum allowed ({1} bytes)")]
    FrameTooLarge(usize, usize),

    #[error("empty frame rejected")]
    EmptyFrame,

    #[error("serialization error: {0}")]
    Serialization(String),

    #[error("replay or out-of-order frame rejected (epoch={epoch}, seq={seq})")]
    ReplayRejected { epoch: u64, seq: u64 },

    #[error("peer not trusted: {0}")]
    UntrustedPeer(String),

    #[error("cryptographic error: {0}")]
    Crypto(String),

    #[error("pairing failed: {0}")]
    Pairing(String),

    #[error("QUIC transport error: {0}")]
    Quic(String),

    #[error("Noise transport error: {0}")]
    Noise(String),

    #[error("all candidate transport paths failed: {0}")]
    AllPathsFailed(String),

    #[error("discovery error: {0}")]
    Discovery(String),
}

pub type Result<T> = std::result::Result<T, NectarError>;
