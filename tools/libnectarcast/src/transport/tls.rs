use crate::error::{NectarError, Result};
use crate::identity::{DeviceIdentity, PublicIdentity};
use crate::trust::TrustStore;
use rustls::client::danger::{HandshakeSignatureValid, ServerCertVerified, ServerCertVerifier};
use rustls::pki_types::{CertificateDer, ServerName, UnixTime};
use rustls::server::danger::{ClientCertVerified, ClientCertVerifier};
use rustls::{DigitallySignedStruct, DistinguishedName, SignatureScheme};
use std::sync::Arc;

pub const ALPN_NECTARCAST_V2: &[u8] = b"nectarcast/2";
const OID_ED25519: &str = "1.3.101.112";

pub fn ensure_crypto_provider() {
    let _ = rustls::crypto::ring::default_provider().install_default();
}

/// Extract the raw 32-byte Ed25519 public key from a peer's X.509 certificate.
pub fn extract_ed25519_pubkey(cert: &CertificateDer<'_>) -> std::result::Result<[u8; 32], rustls::Error> {
    let (_, parsed) = x509_parser::parse_x509_certificate(cert.as_ref())
        .map_err(|_| rustls::Error::InvalidCertificate(rustls::CertificateError::BadEncoding))?;
    let spki = parsed.public_key();
    if spki.algorithm.algorithm.to_id_string() != OID_ED25519 {
        return Err(rustls::Error::InvalidCertificate(
            rustls::CertificateError::BadSignature,
        ));
    }
    let raw = spki.subject_public_key.data.as_ref();
    if raw.len() != 32 {
        return Err(rustls::Error::InvalidCertificate(
            rustls::CertificateError::BadEncoding,
        ));
    }
    let mut key = [0u8; 32];
    key.copy_from_slice(raw);
    Ok(key)
}

#[derive(Debug)]
struct PinnedEd25519Verifier {
    trust_store: TrustStore,
    expected_device_id: Option<String>,
}

impl std::fmt::Debug for TrustStore {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("TrustStore").finish()
    }
}

impl PinnedEd25519Verifier {
    fn verify_peer_cert(&self, end_entity: &CertificateDer<'_>) -> std::result::Result<PublicIdentity, rustls::Error> {
        let pubkey = extract_ed25519_pubkey(end_entity)?;
        let Some(peer) = self.trust_store.is_ed25519_trusted(&pubkey) else {
            return Err(rustls::Error::InvalidCertificate(
                rustls::CertificateError::UnknownIssuer,
            ));
        };
        if let Some(expected) = &self.expected_device_id {
            if &peer.device_id != expected {
                return Err(rustls::Error::InvalidCertificate(
                    rustls::CertificateError::NotValidForName,
                ));
            }
        }
        Ok(peer)
    }
}

impl ServerCertVerifier for PinnedEd25519Verifier {
    fn verify_server_cert(
        &self,
        end_entity: &CertificateDer<'_>,
        _intermediates: &[CertificateDer<'_>],
        _server_name: &ServerName<'_>,
        _ocsp_response: &[u8],
        _now: UnixTime,
    ) -> std::result::Result<ServerCertVerified, rustls::Error> {
        let _ = self.verify_peer_cert(end_entity)?;
        Ok(ServerCertVerified::assertion())
    }

    fn verify_tls12_signature(
        &self,
        _message: &[u8],
        _cert: &CertificateDer<'_>,
        _dss: &DigitallySignedStruct,
    ) -> std::result::Result<HandshakeSignatureValid, rustls::Error> {
        Err(rustls::Error::PeerIncompatible(
            rustls::PeerIncompatible::Tls12NotOffered,
        ))
    }

    fn verify_tls13_signature(
        &self,
        message: &[u8],
        cert: &CertificateDer<'_>,
        dss: &DigitallySignedStruct,
    ) -> std::result::Result<HandshakeSignatureValid, rustls::Error> {
        rustls::crypto::verify_tls13_signature(
            message,
            cert,
            dss,
            &rustls::crypto::ring::default_provider().signature_verification_algorithms,
        )
    }

    fn supported_verify_schemes(&self) -> Vec<SignatureScheme> {
        vec![SignatureScheme::ED25519]
    }
}

impl ClientCertVerifier for PinnedEd25519Verifier {
    fn root_hint_subjects(&self) -> &[DistinguishedName] {
        &[]
    }

    fn verify_client_cert(
        &self,
        end_entity: &CertificateDer<'_>,
        _intermediates: &[CertificateDer<'_>],
        _now: UnixTime,
    ) -> std::result::Result<ClientCertVerified, rustls::Error> {
        let _ = self.verify_peer_cert(end_entity)?;
        Ok(ClientCertVerified::assertion())
    }

    fn verify_tls12_signature(
        &self,
        _message: &[u8],
        _cert: &CertificateDer<'_>,
        _dss: &DigitallySignedStruct,
    ) -> std::result::Result<HandshakeSignatureValid, rustls::Error> {
        Err(rustls::Error::PeerIncompatible(
            rustls::PeerIncompatible::Tls12NotOffered,
        ))
    }

    fn verify_tls13_signature(
        &self,
        message: &[u8],
        cert: &CertificateDer<'_>,
        dss: &DigitallySignedStruct,
    ) -> std::result::Result<HandshakeSignatureValid, rustls::Error> {
        rustls::crypto::verify_tls13_signature(
            message,
            cert,
            dss,
            &rustls::crypto::ring::default_provider().signature_verification_algorithms,
        )
    }

    fn supported_verify_schemes(&self) -> Vec<SignatureScheme> {
        vec![SignatureScheme::ED25519]
    }

    fn client_auth_mandatory(&self) -> bool {
        true
    }
}

pub fn build_server_tls_config(
    local: &DeviceIdentity,
    trust_store: TrustStore,
) -> Result<rustls::ServerConfig> {
    ensure_crypto_provider();
    let (certs, key) = local.build_tls_cert_and_key()?;
    let verifier = Arc::new(PinnedEd25519Verifier {
        trust_store,
        expected_device_id: None,
    });
    let mut cfg = rustls::ServerConfig::builder_with_protocol_versions(&[&rustls::version::TLS13])
        .with_client_cert_verifier(verifier)
        .with_single_cert(certs, key)
        .map_err(|e| NectarError::Crypto(format!("server tls config: {e}")))?;
    cfg.alpn_protocols = vec![ALPN_NECTARCAST_V2.to_vec()];
    Ok(cfg)
}

pub fn build_client_tls_config(
    local: &DeviceIdentity,
    trust_store: TrustStore,
    expected_device_id: Option<String>,
) -> Result<rustls::ClientConfig> {
    ensure_crypto_provider();
    let (certs, key) = local.build_tls_cert_and_key()?;
    let verifier = Arc::new(PinnedEd25519Verifier {
        trust_store,
        expected_device_id,
    });
    let mut cfg = rustls::ClientConfig::builder_with_protocol_versions(&[&rustls::version::TLS13])
        .dangerous()
        .with_custom_certificate_verifier(verifier)
        .with_client_auth_cert(certs, key)
        .map_err(|e| NectarError::Crypto(format!("client tls config: {e}")))?;
    cfg.alpn_protocols = vec![ALPN_NECTARCAST_V2.to_vec()];
    Ok(cfg)
}
