use crate::error::{NectarError, Result};
use crate::identity::{
    extract_ed25519_pubkey_from_cert, DeviceIdentity, TrustStore, TrustedPeer,
};
use crate::wire::{NectarFrame, ReplayGuard, MAX_FRAME_BYTES};
use bytes::Bytes;
use quinn::crypto::rustls::{QuicClientConfig, QuicServerConfig};
use quinn::{ClientConfig, Connection, Endpoint, RecvStream, SendStream, ServerConfig, TransportConfig};
use rustls::client::danger::{HandshakeSignatureValid, ServerCertVerified, ServerCertVerifier};
use rustls::crypto::{ring, verify_tls12_signature, verify_tls13_signature, WebPkiSupportedAlgorithms};
use rustls::server::danger::{ClientCertVerified, ClientCertVerifier};
use rustls::{CertificateError, DigitallySignedStruct, DistinguishedName, SignatureScheme};
use rustls_pki_types::{CertificateDer, ServerName, UnixTime};
use std::net::SocketAddr;
use std::sync::Arc;
use std::time::Duration;
use tokio::io::AsyncWriteExt;
use tokio::task::JoinSet;

const ALPN_NECTARCAST_V2: &[u8] = b"nectarcast/2";

#[derive(Debug)]
struct PinnedServerVerifier {
    expected_pub: [u8; 32],
    algs: WebPkiSupportedAlgorithms,
}

impl ServerCertVerifier for PinnedServerVerifier {
    fn verify_server_cert(
        &self,
        end_entity: &CertificateDer<'_>,
        _intermediates: &[CertificateDer<'_>],
        _server_name: &ServerName<'_>,
        _ocsp_response: &[u8],
        _now: UnixTime,
    ) -> std::result::Result<ServerCertVerified, rustls::Error> {
        let pubkey = extract_ed25519_pubkey_from_cert(end_entity)
            .map_err(|_| rustls::Error::InvalidCertificate(CertificateError::BadEncoding))?;
        if pubkey == self.expected_pub {
            Ok(ServerCertVerified::assertion())
        } else {
            Err(rustls::Error::InvalidCertificate(
                CertificateError::UnknownIssuer,
            ))
        }
    }

    fn verify_tls12_signature(
        &self,
        message: &[u8],
        cert: &CertificateDer<'_>,
        dss: &DigitallySignedStruct,
    ) -> std::result::Result<HandshakeSignatureValid, rustls::Error> {
        verify_tls12_signature(message, cert, dss, &self.algs)
    }

    fn verify_tls13_signature(
        &self,
        message: &[u8],
        cert: &CertificateDer<'_>,
        dss: &DigitallySignedStruct,
    ) -> std::result::Result<HandshakeSignatureValid, rustls::Error> {
        verify_tls13_signature(message, cert, dss, &self.algs)
    }

    fn supported_verify_schemes(&self) -> Vec<SignatureScheme> {
        vec![SignatureScheme::ED25519]
    }
}

#[derive(Debug)]
struct PinnedClientVerifier {
    trust_store: TrustStore,
    algs: WebPkiSupportedAlgorithms,
}

impl ClientCertVerifier for PinnedClientVerifier {
    fn root_hint_subjects(&self) -> &[DistinguishedName] {
        &[]
    }

    fn verify_client_cert(
        &self,
        end_entity: &CertificateDer<'_>,
        _intermediates: &[CertificateDer<'_>],
        _now: UnixTime,
    ) -> std::result::Result<ClientCertVerified, rustls::Error> {
        let pubkey = extract_ed25519_pubkey_from_cert(end_entity)
            .map_err(|_| rustls::Error::InvalidCertificate(CertificateError::BadEncoding))?;
        if self.trust_store.get_by_ed25519(&pubkey).is_some() {
            Ok(ClientCertVerified::assertion())
        } else {
            Err(rustls::Error::InvalidCertificate(
                CertificateError::UnknownIssuer,
            ))
        }
    }

    fn verify_tls12_signature(
        &self,
        message: &[u8],
        cert: &CertificateDer<'_>,
        dss: &DigitallySignedStruct,
    ) -> std::result::Result<HandshakeSignatureValid, rustls::Error> {
        verify_tls12_signature(message, cert, dss, &self.algs)
    }

    fn verify_tls13_signature(
        &self,
        message: &[u8],
        cert: &CertificateDer<'_>,
        dss: &DigitallySignedStruct,
    ) -> std::result::Result<HandshakeSignatureValid, rustls::Error> {
        verify_tls13_signature(message, cert, dss, &self.algs)
    }

    fn supported_verify_schemes(&self) -> Vec<SignatureScheme> {
        vec![SignatureScheme::ED25519]
    }

    fn client_auth_mandatory(&self) -> bool {
        true
    }
}

fn default_transport_config() -> Arc<TransportConfig> {
    let mut transport = TransportConfig::default();
    transport.keep_alive_interval(Some(Duration::from_secs(5)));
    if let Ok(idle) = Duration::from_secs(20).try_into() {
        transport.max_idle_timeout(Some(idle));
    }
    transport.datagram_receive_buffer_size(Some(65_536));
    transport.datagram_send_buffer_size(65_536);
    Arc::new(transport)
}

/// Dual-role QUIC node capable of accepting paired receivers/controllers and dialing peers.
#[derive(Clone)]
pub struct QuicNode {
    endpoint: Endpoint,
    identity: DeviceIdentity,
    trust_store: TrustStore,
}

impl QuicNode {
    pub fn bind(
        bind_addr: SocketAddr,
        identity: DeviceIdentity,
        trust_store: TrustStore,
    ) -> Result<Self> {
        #[allow(deprecated)]
        let provider = Arc::new(ring::default_provider());
        let (cert, key) = identity.to_tls_cert_and_key()?;

        let verifier = Arc::new(PinnedClientVerifier {
            trust_store: trust_store.clone(),
            algs: provider.signature_verification_algorithms,
        });

        let mut server_tls = rustls::ServerConfig::builder_with_provider(provider)
            .with_protocol_versions(&[&rustls::version::TLS13])
            .map_err(|e| NectarError::Quic(format!("TLS 1.3 server config failed: {e}")))?
            .with_client_cert_verifier(verifier)
            .with_single_cert(vec![cert], key)
            .map_err(|e| NectarError::Quic(format!("server cert config failed: {e}")))?;
        server_tls.alpn_protocols = vec![ALPN_NECTARCAST_V2.to_vec()];

        let quic_server = QuicServerConfig::try_from(server_tls)
            .map_err(|e| NectarError::Quic(format!("quinn server config failed: {e}")))?;
        let mut server_config = ServerConfig::with_crypto(Arc::new(quic_server));
        server_config.transport_config(default_transport_config());

        let endpoint = Endpoint::server(server_config, bind_addr)
            .map_err(|e| NectarError::Quic(format!("endpoint bind failed: {e}")))?;

        Ok(Self {
            endpoint,
            identity,
            trust_store,
        })
    }

    pub fn local_addr(&self) -> Result<SocketAddr> {
        self.endpoint
            .local_addr()
            .map_err(|e| NectarError::Quic(e.to_string()))
    }

    /// Accept the next mutually-authenticated QUIC session from a trusted peer.
    pub async fn accept(&self) -> Result<QuicSession> {
        let incoming = self
            .endpoint
            .accept()
            .await
            .ok_or_else(|| NectarError::Quic("endpoint closed".into()))?;
        let conn = incoming
            .await
            .map_err(|e| NectarError::Quic(format!("incoming handshake rejected: {e}")))?;

        let peer = extract_trusted_peer(&conn, &self.trust_store)?;
        let (mut send, mut recv) = conn
            .accept_bi()
            .await
            .map_err(|e| NectarError::Quic(format!("accept control stream failed: {e}")))?;
        let mut magic = [0u8; 4];
        recv.read_exact(&mut magic)
            .await
            .map_err(|e| NectarError::Quic(format!("control stream preface read failed: {e}")))?;
        if &magic != b"NC2\0" {
            return Err(NectarError::Quic("invalid control stream preface".into()));
        }
        // Echo preface so the client confirms server-side mTLS/TrustStore acceptance inside connect().
        send.write_all(b"NC2\0")
            .await
            .map_err(|e| NectarError::Quic(format!("control stream preface ack failed: {e}")))?;
        send.flush()
            .await
            .map_err(|e| NectarError::Quic(format!("control stream preface ack flush failed: {e}")))?;

        Ok(QuicSession {
            conn,
            send,
            recv,
            peer,
            replay_guard: ReplayGuard::new(),
        })
    }

    /// Dial a specific trusted peer over QUIC with pinned Ed25519 mutual TLS 1.3.
    pub async fn connect(&self, addr: SocketAddr, expected_peer: &TrustedPeer) -> Result<QuicSession> {
        #[allow(deprecated)]
        let provider = Arc::new(ring::default_provider());
        let (cert, key) = self.identity.to_tls_cert_and_key()?;

        let verifier = Arc::new(PinnedServerVerifier {
            expected_pub: expected_peer.ed25519_pub,
            algs: provider.signature_verification_algorithms,
        });

        let mut client_tls = rustls::ClientConfig::builder_with_provider(provider)
            .with_protocol_versions(&[&rustls::version::TLS13])
            .map_err(|e| NectarError::Quic(format!("TLS 1.3 client config failed: {e}")))?
            .dangerous()
            .with_custom_certificate_verifier(verifier)
            .with_client_auth_cert(vec![cert], key)
            .map_err(|e| NectarError::Quic(format!("client cert config failed: {e}")))?;
        client_tls.alpn_protocols = vec![ALPN_NECTARCAST_V2.to_vec()];

        let quic_client = QuicClientConfig::try_from(client_tls)
            .map_err(|e| NectarError::Quic(format!("quinn client config failed: {e}")))?;
        let mut client_config = ClientConfig::new(Arc::new(quic_client));
        client_config.transport_config(default_transport_config());

        let server_name = format!("{}.nectarcast.local", expected_peer.device_id);
        let connecting = self
            .endpoint
            .connect_with(client_config, addr, &server_name)
            .map_err(|e| NectarError::Quic(format!("connect init failed: {e}")))?;
        let conn = connecting
            .await
            .map_err(|e| NectarError::Quic(format!("QUIC connect failed: {e}")))?;

        let (mut send, mut recv) = conn
            .open_bi()
            .await
            .map_err(|e| NectarError::Quic(format!("open control stream failed: {e}")))?;
        // Write 4-byte preface and await server echo so TLS 1.3 client-cert rejection surfaces in connect().
        send.write_all(b"NC2\0")
            .await
            .map_err(|e| NectarError::Quic(format!("control stream preface write failed: {e}")))?;
        send.flush()
            .await
            .map_err(|e| NectarError::Quic(format!("control stream preface flush failed: {e}")))?;
        let mut ack_magic = [0u8; 4];
        recv.read_exact(&mut ack_magic)
            .await
            .map_err(|e| NectarError::UntrustedPeer(format!("server rejected session: {e}")))?;
        if &ack_magic != b"NC2\0" {
            return Err(NectarError::Quic("invalid server control stream preface".into()));
        }

        Ok(QuicSession {
            conn,
            send,
            recv,
            peer: expected_peer.clone(),
            replay_guard: ReplayGuard::new(),
        })
    }

    pub fn close(&self) {
        self.endpoint.close(0u32.into(), b"shutdown");
    }
}

fn extract_trusted_peer(conn: &Connection, trust_store: &TrustStore) -> Result<TrustedPeer> {
    let any = conn
        .peer_identity()
        .ok_or_else(|| NectarError::UntrustedPeer("missing peer TLS certificate".into()))?;
    let certs = any
        .downcast::<Vec<CertificateDer<'static>>>()
        .map_err(|_| NectarError::UntrustedPeer("unexpected peer identity type".into()))?;
    let leaf = certs
        .first()
        .ok_or_else(|| NectarError::UntrustedPeer("empty peer certificate chain".into()))?;
    let pubkey = extract_ed25519_pubkey_from_cert(leaf)?;
    trust_store
        .get_by_ed25519(&pubkey)
        .ok_or_else(|| NectarError::UntrustedPeer(hex::encode(pubkey)))
}

/// Persistent bidirectional QUIC control/push session with unreliable datagram support.
pub struct QuicSession {
    conn: Connection,
    send: SendStream,
    recv: RecvStream,
    peer: TrustedPeer,
    replay_guard: ReplayGuard,
}

impl QuicSession {
    pub fn peer(&self) -> &TrustedPeer {
        &self.peer
    }

    pub fn remote_addr(&self) -> SocketAddr {
        self.conn.remote_address()
    }

    pub fn rtt(&self) -> Duration {
        self.conn.rtt()
    }

    /// Clone the underlying QUIC connection handle for concurrent datagram I/O.
    pub fn connection(&self) -> Connection {
        self.conn.clone()
    }

    /// Send a reliable, ordered NectarFrame over Stream 0 (control / state push).
    pub async fn send_frame(&mut self, frame: &NectarFrame) -> Result<()> {
        let body = frame.encode_cbor()?;
        let len = (body.len() as u32).to_be_bytes();
        self.send
            .write_all(&len)
            .await
            .map_err(|e| NectarError::Quic(format!("stream len write failed: {e}")))?;
        self.send
            .write_all(&body)
            .await
            .map_err(|e| NectarError::Quic(format!("stream body write failed: {e}")))?;
        self.send
            .flush()
            .await
            .map_err(|e| NectarError::Quic(format!("stream flush failed: {e}")))?;
        Ok(())
    }

    /// Receive the next reliable NectarFrame from Stream 0 with strict replay protection.
    pub async fn recv_frame(&mut self) -> Result<NectarFrame> {
        let mut len_buf = [0u8; 4];
        self.recv
            .read_exact(&mut len_buf)
            .await
            .map_err(|e| NectarError::Quic(format!("stream len read failed: {e}")))?;
        let len = u32::from_be_bytes(len_buf) as usize;
        if len == 0 {
            return Err(NectarError::EmptyFrame);
        }
        if len > MAX_FRAME_BYTES {
            return Err(NectarError::FrameTooLarge(len, MAX_FRAME_BYTES));
        }
        let mut body = vec![0u8; len];
        self.recv
            .read_exact(&mut body)
            .await
            .map_err(|e| NectarError::Quic(format!("stream body read failed: {e}")))?;
        let frame = NectarFrame::decode_cbor(&body)?;
        self.replay_guard.check_and_advance(frame.epoch, frame.seq)?;
        Ok(frame)
    }

    /// Send an unreliable QUIC datagram (ideal for ClockPing/ClockPong & real-time audio chunks).
    pub fn send_datagram(&self, frame: &NectarFrame) -> Result<()> {
        let body = frame.encode_cbor()?;
        self.conn
            .send_datagram(Bytes::from(body))
            .map_err(|e| NectarError::Quic(format!("datagram send failed: {e}")))
    }

    /// Receive an unreliable QUIC datagram.
    pub async fn recv_datagram(&self) -> Result<NectarFrame> {
        let bytes = self
            .conn
            .read_datagram()
            .await
            .map_err(|e| NectarError::Quic(format!("datagram read failed: {e}")))?;
        NectarFrame::decode_cbor(&bytes)
    }

    pub fn close(&self, reason: &[u8]) {
        self.conn.close(0u32.into(), reason);
    }
}

#[derive(Debug, Clone)]
pub struct CandidatePath {
    pub label: String,
    pub addr: SocketAddr,
    /// Stagger delay before attempting this path (e.g. 0ms for USB/LAN, 25ms for Tailscale/WAN).
    pub stagger: Duration,
}

/// Happy Eyeballs path racer: probes candidate QUIC paths concurrently and returns the first
/// mutually-authenticated session while cancelling all losing attempts immediately.
pub async fn race_quic_paths(
    node: &QuicNode,
    candidates: Vec<CandidatePath>,
    expected_peer: &TrustedPeer,
    per_path_timeout: Duration,
) -> Result<(String, QuicSession)> {
    if candidates.is_empty() {
        return Err(NectarError::AllPathsFailed("no candidate paths provided".into()));
    }

    let mut set: JoinSet<std::result::Result<(String, QuicSession), String>> = JoinSet::new();
    for path in candidates {
        let node = node.clone();
        let peer = expected_peer.clone();
        set.spawn(async move {
            if !path.stagger.is_zero() {
                tokio::time::sleep(path.stagger).await;
            }
            match tokio::time::timeout(per_path_timeout, node.connect(path.addr, &peer)).await {
                Ok(Ok(session)) => Ok((path.label, session)),
                Ok(Err(e)) => Err(format!("{} ({}): {e}", path.label, path.addr)),
                Err(_) => Err(format!("{} ({}): timed out", path.label, path.addr)),
            }
        });
    }

    let mut errors = Vec::new();
    while let Some(joined) = set.join_next().await {
        match joined {
            Ok(Ok(winner)) => {
                set.abort_all();
                return Ok(winner);
            }
            Ok(Err(e)) => errors.push(e),
            Err(e) => errors.push(format!("task join error: {e}")),
        }
    }

    Err(NectarError::AllPathsFailed(errors.join("; ")))
}
