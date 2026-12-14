use crate::error::{NectarError, Result};
use crate::identity::{DeviceIdentity, PublicIdentity};
use crate::protocol::{decode_envelope, encode_envelope, WireEnvelope, MAX_CONTROL_FRAME_BYTES};
use crate::trust::TrustStore;
use snow::{Builder, TransportState};
use tokio::io::{AsyncRead, AsyncReadExt, AsyncWrite, AsyncWriteExt};

pub const NOISE_PATTERN: &str = "Noise_IK_25519_ChaChaPoly_BLAKE2s";
const MAX_NOISE_PACKET: usize = 65_535;
const AEAD_TAG_LEN: usize = 16;
const MAX_NOISE_CHUNK: usize = MAX_NOISE_PACKET - AEAD_TAG_LEN - 16;

/// Authenticated, encrypted Noise_IK channel over any byte stream (Bluetooth L2CAP/RFCOMM, USB, etc.).
pub struct NoiseStream<S> {
    stream: S,
    transport: TransportState,
    peer_identity: PublicIdentity,
}

impl<S: AsyncRead + AsyncWrite + Unpin> NoiseStream<S> {
    /// Perform a Noise_IK initiator handshake against a known trusted responder.
    pub async fn connect(
        mut stream: S,
        local: &DeviceIdentity,
        expected_peer: PublicIdentity,
    ) -> Result<Self> {
        let params: snow::params::NoiseParams = NOISE_PATTERN
            .parse()
            .map_err(|e| NectarError::Crypto(format!("invalid noise params: {e}")))?;

        let mut hs = Builder::new(params)
            .local_private_key(&local.x25519_secret_bytes())
            .remote_public_key(&expected_peer.x25519_pub)
            .build_initiator()
            .map_err(|e| NectarError::Crypto(format!("noise initiator build: {e}")))?;

        let mut out_buf = vec![0u8; MAX_NOISE_PACKET];
        // -> e, es, s, ss
        let len = hs
            .write_message(&[], &mut out_buf)
            .map_err(|e| NectarError::Crypto(format!("noise msg1 write: {e}")))?;
        write_u16_frame(&mut stream, &out_buf[..len]).await?;

        // <- e, ee, se
        let msg2 = read_u16_frame(&mut stream).await?;
        let mut payload_buf = vec![0u8; MAX_NOISE_PACKET];
        hs.read_message(&msg2, &mut payload_buf)
            .map_err(|e| NectarError::Auth(format!("noise msg2 verify failed: {e}")))?;

        let transport = hs
            .into_transport_mode()
            .map_err(|e| NectarError::Crypto(format!("noise transport transition: {e}")))?;

        Ok(Self {
            stream,
            transport,
            peer_identity: expected_peer,
        })
    }

    /// Accept a Noise_IK handshake and verify the initiator's static X25519 key against `TrustStore`.
    pub async fn accept(
        mut stream: S,
        local: &DeviceIdentity,
        trust_store: &TrustStore,
    ) -> Result<Self> {
        let params: snow::params::NoiseParams = NOISE_PATTERN
            .parse()
            .map_err(|e| NectarError::Crypto(format!("invalid noise params: {e}")))?;

        let mut hs = Builder::new(params)
            .local_private_key(&local.x25519_secret_bytes())
            .build_responder()
            .map_err(|e| NectarError::Crypto(format!("noise responder build: {e}")))?;

        // <- e, es, s, ss
        let msg1 = read_u16_frame(&mut stream).await?;
        let mut payload_buf = vec![0u8; MAX_NOISE_PACKET];
        hs.read_message(&msg1, &mut payload_buf)
            .map_err(|e| NectarError::Auth(format!("noise msg1 decrypt failed: {e}")))?;

        let remote_static = hs
            .get_remote_static()
            .ok_or_else(|| NectarError::Auth("missing initiator static key".into()))?;
        if remote_static.len() != 32 {
            return Err(NectarError::Auth("invalid initiator static key length".into()));
        }
        let mut key_arr = [0u8; 32];
        key_arr.copy_from_slice(remote_static);

        let peer_identity = trust_store
            .is_x25519_trusted(&key_arr)
            .ok_or_else(|| NectarError::UntrustedPeer(hex::encode(key_arr)))?;

        // -> e, ee, se
        let mut out_buf = vec![0u8; MAX_NOISE_PACKET];
        let len = hs
            .write_message(&[], &mut out_buf)
            .map_err(|e| NectarError::Crypto(format!("noise msg2 write: {e}")))?;
        write_u16_frame(&mut stream, &out_buf[..len]).await?;

        let transport = hs
            .into_transport_mode()
            .map_err(|e| NectarError::Crypto(format!("noise transport transition: {e}")))?;

        Ok(Self {
            stream,
            transport,
            peer_identity,
        })
    }

    pub fn peer_identity(&self) -> &PublicIdentity {
        &self.peer_identity
    }

    pub async fn send_envelope(&mut self, env: &WireEnvelope) -> Result<()> {
        let encoded = encode_envelope(env)?;
        let mut framed = Vec::with_capacity(4 + encoded.len());
        framed.extend_from_slice(&(encoded.len() as u32).to_be_bytes());
        framed.extend_from_slice(&encoded);

        let mut cipher_buf = vec![0u8; MAX_NOISE_PACKET];
        for chunk in framed.chunks(MAX_NOISE_CHUNK) {
            let n = self
                .transport
                .write_message(chunk, &mut cipher_buf)
                .map_err(|e| NectarError::Crypto(format!("noise encrypt: {e}")))?;
            write_u16_frame(&mut self.stream, &cipher_buf[..n]).await?;
        }
        self.stream.flush().await?;
        Ok(())
    }

    pub async fn recv_envelope(&mut self) -> Result<WireEnvelope> {
        let mut plain_buf = vec![0u8; MAX_NOISE_PACKET];
        let mut acc = Vec::new();
        let mut expected_len: Option<usize> = None;

        loop {
            let ct = read_u16_frame(&mut self.stream).await?;
            let n = self
                .transport
                .read_message(&ct, &mut plain_buf)
                .map_err(|e| NectarError::Auth(format!("noise decrypt: {e}")))?;
            acc.extend_from_slice(&plain_buf[..n]);

            if expected_len.is_none() && acc.len() >= 4 {
                let total = u32::from_be_bytes([acc[0], acc[1], acc[2], acc[3]]) as usize;
                if total == 0 || total > MAX_CONTROL_FRAME_BYTES {
                    return Err(NectarError::Protocol(format!(
                        "noise payload length out of bounds: {total}"
                    )));
                }
                expected_len = Some(total);
            }

            if let Some(total) = expected_len {
                if acc.len() >= 4 + total {
                    if acc.len() > 4 + total {
                        return Err(NectarError::Protocol("trailing bytes in noise frame".into()));
                    }
                    return decode_envelope(&acc[4..4 + total]);
                }
            }
        }
    }
}

async fn write_u16_frame<W: AsyncWrite + Unpin>(w: &mut W, data: &[u8]) -> Result<()> {
    if data.len() > MAX_NOISE_PACKET {
        return Err(NectarError::Protocol("noise frame too large".into()));
    }
    w.write_all(&(data.len() as u16).to_be_bytes()).await?;
    w.write_all(data).await?;
    Ok(())
}

async fn read_u16_frame<R: AsyncRead + Unpin>(r: &mut R) -> Result<Vec<u8>> {
    let mut len_buf = [0u8; 2];
    r.read_exact(&mut len_buf).await?;
    let len = u16::from_be_bytes(len_buf) as usize;
    if len == 0 {
        return Err(NectarError::Protocol("empty noise frame".into()));
    }
    let mut buf = vec![0u8; len];
    r.read_exact(&mut buf).await?;
    Ok(buf)
}
