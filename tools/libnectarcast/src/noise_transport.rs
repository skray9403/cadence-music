use crate::error::{NectarError, Result};
use crate::identity::{DeviceIdentity, TrustStore, TrustedPeer};
use crate::wire::{NectarFrame, ReplayGuard, MAX_FRAME_BYTES};
use tokio::io::{AsyncRead, AsyncReadExt, AsyncWrite, AsyncWriteExt};

const NOISE_PATTERN: &str = "Noise_IK_25519_ChaChaPoly_BLAKE2s";
const NOISE_MAX_MSG: usize = 65535;
const NOISE_CHUNK_PLAINTEXT: usize = 60_000;

/// Authenticated, encrypted Noise_IK stream for Bluetooth RFCOMM/L2CAP, USB serial, or raw TCP.
pub struct NoiseSession<S> {
    stream: S,
    transport: snow::TransportState,
    peer: TrustedPeer,
    replay_guard: ReplayGuard,
}

impl<S: AsyncRead + AsyncWrite + Unpin> NoiseSession<S> {
    /// Initiator handshake: authenticates to responder using our X25519 static key
    /// and verifies responder owns `expected_peer.x25519_pub`.
    pub async fn connect_initiator(
        mut stream: S,
        identity: &DeviceIdentity,
        expected_peer: TrustedPeer,
    ) -> Result<Self> {
        let params: snow::params::NoiseParams = NOISE_PATTERN
            .parse()
            .map_err(|e| NectarError::Noise(format!("invalid noise params: {e}")))?;
        let mut hs = snow::Builder::new(params)
            .local_private_key(&identity.x25519_secret_bytes())
            .remote_public_key(&expected_peer.x25519_pub)
            .build_initiator()
            .map_err(|e| NectarError::Noise(format!("initiator build failed: {e}")))?;

        let mut buf = vec![0u8; NOISE_MAX_MSG];
        let len = hs
            .write_message(&[], &mut buf)
            .map_err(|e| NectarError::Noise(format!("handshake msg1 write failed: {e}")))?;
        write_u16_packet(&mut stream, &buf[..len]).await?;

        let msg2 = read_u16_packet(&mut stream).await?;
        let mut payload = vec![0u8; msg2.len()];
        hs.read_message(&msg2, &mut payload)
            .map_err(|e| NectarError::Noise(format!("handshake msg2 read failed: {e}")))?;

        let transport = hs
            .into_transport_mode()
            .map_err(|e| NectarError::Noise(format!("transport transition failed: {e}")))?;

        Ok(Self {
            stream,
            transport,
            peer: expected_peer,
            replay_guard: ReplayGuard::new(),
        })
    }

    /// Responder handshake: verifies initiator's static X25519 key against `TrustStore`
    /// BEFORE completing the handshake.
    pub async fn accept_responder(
        mut stream: S,
        identity: &DeviceIdentity,
        trust_store: &TrustStore,
    ) -> Result<Self> {
        let params: snow::params::NoiseParams = NOISE_PATTERN
            .parse()
            .map_err(|e| NectarError::Noise(format!("invalid noise params: {e}")))?;
        let mut hs = snow::Builder::new(params)
            .local_private_key(&identity.x25519_secret_bytes())
            .build_responder()
            .map_err(|e| NectarError::Noise(format!("responder build failed: {e}")))?;

        let msg1 = read_u16_packet(&mut stream).await?;
        let mut payload = vec![0u8; msg1.len()];
        hs.read_message(&msg1, &mut payload)
            .map_err(|e| NectarError::Noise(format!("handshake msg1 read failed: {e}")))?;

        let remote_raw = hs
            .get_remote_static()
            .ok_or_else(|| NectarError::UntrustedPeer("missing initiator static key".into()))?;
        if remote_raw.len() != 32 {
            return Err(NectarError::UntrustedPeer("invalid initiator static key length".into()));
        }
        let mut remote_pub = [0u8; 32];
        remote_pub.copy_from_slice(remote_raw);

        let peer = trust_store
            .get_by_x25519(&remote_pub)
            .ok_or_else(|| NectarError::UntrustedPeer(hex::encode(remote_pub)))?;

        let mut buf = vec![0u8; NOISE_MAX_MSG];
        let len = hs
            .write_message(&[], &mut buf)
            .map_err(|e| NectarError::Noise(format!("handshake msg2 write failed: {e}")))?;
        write_u16_packet(&mut stream, &buf[..len]).await?;

        let transport = hs
            .into_transport_mode()
            .map_err(|e| NectarError::Noise(format!("transport transition failed: {e}")))?;

        Ok(Self {
            stream,
            transport,
            peer,
            replay_guard: ReplayGuard::new(),
        })
    }

    pub fn peer(&self) -> &TrustedPeer {
        &self.peer
    }

    /// Encrypt and transmit a NectarFrame across one or more Noise AEAD chunks.
    pub async fn send_frame(&mut self, frame: &NectarFrame) -> Result<()> {
        let encoded = frame.encode_cbor()?;
        let mut framed = Vec::with_capacity(4 + encoded.len());
        framed.extend_from_slice(&(encoded.len() as u32).to_be_bytes());
        framed.extend_from_slice(&encoded);

        let mut cipher_buf = vec![0u8; NOISE_MAX_MSG];
        for chunk in framed.chunks(NOISE_CHUNK_PLAINTEXT) {
            let n = self
                .transport
                .write_message(chunk, &mut cipher_buf)
                .map_err(|e| NectarError::Noise(format!("encrypt chunk failed: {e}")))?;
            write_u16_packet(&mut self.stream, &cipher_buf[..n]).await?;
        }
        self.stream.flush().await?;
        Ok(())
    }

    /// Receive, decrypt, reassemble, and replay-check a NectarFrame.
    pub async fn recv_frame(&mut self) -> Result<NectarFrame> {
        let first_ct = read_u16_packet(&mut self.stream).await?;
        let mut plain_buf = vec![0u8; NOISE_MAX_MSG];
        let n = self
            .transport
            .read_message(&first_ct, &mut plain_buf)
            .map_err(|e| NectarError::Noise(format!("decrypt chunk failed: {e}")))?;
        if n < 4 {
            return Err(NectarError::EmptyFrame);
        }
        let total_len = u32::from_be_bytes([plain_buf[0], plain_buf[1], plain_buf[2], plain_buf[3]])
            as usize;
        if total_len == 0 {
            return Err(NectarError::EmptyFrame);
        }
        if total_len > MAX_FRAME_BYTES {
            return Err(NectarError::FrameTooLarge(total_len, MAX_FRAME_BYTES));
        }

        let mut assembled = Vec::with_capacity(total_len);
        assembled.extend_from_slice(&plain_buf[4..n]);
        while assembled.len() < total_len {
            let next_ct = read_u16_packet(&mut self.stream).await?;
            let m = self
                .transport
                .read_message(&next_ct, &mut plain_buf)
                .map_err(|e| NectarError::Noise(format!("decrypt continuation failed: {e}")))?;
            assembled.extend_from_slice(&plain_buf[..m]);
            if assembled.len() > total_len {
                return Err(NectarError::Noise("frame overflow across chunks".into()));
            }
        }

        let frame = NectarFrame::decode_cbor(&assembled)?;
        self.replay_guard.check_and_advance(frame.epoch, frame.seq)?;
        Ok(frame)
    }
}

async fn write_u16_packet<S: AsyncWrite + Unpin>(stream: &mut S, data: &[u8]) -> Result<()> {
    if data.len() > NOISE_MAX_MSG {
        return Err(NectarError::FrameTooLarge(data.len(), NOISE_MAX_MSG));
    }
    let len = (data.len() as u16).to_be_bytes();
    stream.write_all(&len).await?;
    stream.write_all(data).await?;
    Ok(())
}

async fn read_u16_packet<S: AsyncRead + Unpin>(stream: &mut S) -> Result<Vec<u8>> {
    let mut len_buf = [0u8; 2];
    stream.read_exact(&mut len_buf).await?;
    let len = u16::from_be_bytes(len_buf) as usize;
    if len == 0 {
        return Err(NectarError::EmptyFrame);
    }
    let mut buf = vec![0u8; len];
    stream.read_exact(&mut buf).await?;
    Ok(buf)
}
