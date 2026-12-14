use crate::error::{NectarError, Result};
use ed25519_dalek::{SigningKey, VerifyingKey};
use rand::rngs::OsRng;
use rand::RngCore;
use rcgen::{CertificateParams, DistinguishedName, DnType, KeyPair, PKCS_ED25519};
use rustls_pki_types::{CertificateDer, PrivateKeyDer, PrivatePkcs8KeyDer};
use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};
use std::collections::HashMap;
use std::path::{Path, PathBuf};
use std::sync::{Arc, RwLock};
use x25519_dalek::{PublicKey as X25519PublicKey, StaticSecret as X25519StaticSecret};
use x509_parser::prelude::FromDer;

/// RFC 8410 Ed25519 PKCS#8 v1 PrivateKeyInfo prefix (16 bytes) before 32-byte seed.
const ED25519_PKCS8_V1_PREFIX: [u8; 16] = [
    0x30, 0x2e, 0x02, 0x01, 0x00, 0x30, 0x05, 0x06, 0x03, 0x2b, 0x65, 0x70, 0x04, 0x22, 0x04, 0x20,
];

/// OID 1.3.101.112 (id-Ed25519)
const OID_ED25519: &str = "1.3.101.112";

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct IdentityBundle {
    pub device_id: String,
    pub display_name: String,
    pub ed25519_pub: [u8; 32],
    pub x25519_pub: [u8; 32],
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct TrustedPeer {
    pub device_id: String,
    pub display_name: String,
    pub ed25519_pub: [u8; 32],
    pub x25519_pub: [u8; 32],
    pub paired_at_unix: u64,
}

impl From<IdentityBundle> for TrustedPeer {
    fn from(bundle: IdentityBundle) -> Self {
        let now = std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap_or_default()
            .as_secs();
        Self {
            device_id: bundle.device_id,
            display_name: bundle.display_name,
            ed25519_pub: bundle.ed25519_pub,
            x25519_pub: bundle.x25519_pub,
            paired_at_unix: now,
        }
    }
}

#[derive(Serialize, Deserialize)]
struct PersistedIdentity {
    display_name: String,
    ed25519_seed_hex: String,
    x25519_secret_hex: String,
}

#[derive(Clone)]
pub struct DeviceIdentity {
    pub display_name: String,
    ed25519_seed: [u8; 32],
    x25519_secret: [u8; 32],
}

impl std::fmt::Debug for DeviceIdentity {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("DeviceIdentity")
            .field("device_id", &self.device_id())
            .field("display_name", &self.display_name)
            .finish()
    }
}

impl DeviceIdentity {
    pub fn generate(display_name: impl Into<String>) -> Self {
        let mut ed25519_seed = [0u8; 32];
        let mut x25519_secret = [0u8; 32];
        OsRng.fill_bytes(&mut ed25519_seed);
        OsRng.fill_bytes(&mut x25519_secret);
        Self {
            display_name: display_name.into(),
            ed25519_seed,
            x25519_secret,
        }
    }

    pub fn load_or_create(path: &Path, default_name: &str) -> Result<Self> {
        if let Ok(raw) = std::fs::read_to_string(path) {
            if let Ok(stored) = serde_json::from_str::<PersistedIdentity>(&raw) {
                let ed = decode_hex_32(&stored.ed25519_seed_hex)?;
                let x = decode_hex_32(&stored.x25519_secret_hex)?;
                return Ok(Self {
                    display_name: stored.display_name,
                    ed25519_seed: ed,
                    x25519_secret: x,
                });
            }
        }
        let identity = Self::generate(default_name);
        identity.save(path)?;
        Ok(identity)
    }

    pub fn save(&self, path: &Path) -> Result<()> {
        if let Some(parent) = path.parent() {
            std::fs::create_dir_all(parent)?;
            set_private_dir_perms(parent);
        }
        let stored = PersistedIdentity {
            display_name: self.display_name.clone(),
            ed25519_seed_hex: hex::encode(self.ed25519_seed),
            x25519_secret_hex: hex::encode(self.x25519_secret),
        };
        let body = serde_json::to_string_pretty(&stored)
            .map_err(|e| NectarError::Serialization(e.to_string()))?;
        std::fs::write(path, body)?;
        set_private_file_perms(path);
        Ok(())
    }

    pub fn signing_key(&self) -> SigningKey {
        SigningKey::from_bytes(&self.ed25519_seed)
    }

    pub fn verifying_key(&self) -> VerifyingKey {
        self.signing_key().verifying_key()
    }

    pub fn ed25519_pub_bytes(&self) -> [u8; 32] {
        self.verifying_key().to_bytes()
    }

    pub fn x25519_secret_bytes(&self) -> [u8; 32] {
        self.x25519_secret
    }

    pub fn x25519_pub_bytes(&self) -> [u8; 32] {
        let secret = X25519StaticSecret::from(self.x25519_secret);
        X25519PublicKey::from(&secret).to_bytes()
    }

    /// Deterministic 128-bit hex Device ID derived from SHA-256(Ed25519 public key).
    pub fn device_id(&self) -> String {
        derive_device_id(&self.ed25519_pub_bytes())
    }

    pub fn public_bundle(&self) -> IdentityBundle {
        IdentityBundle {
            device_id: self.device_id(),
            display_name: self.display_name.clone(),
            ed25519_pub: self.ed25519_pub_bytes(),
            x25519_pub: self.x25519_pub_bytes(),
        }
    }

    /// Generate a self-signed Ed25519 X.509 certificate + PKCS#8 DER key bound to this identity.
    pub fn to_tls_cert_and_key(&self) -> Result<(CertificateDer<'static>, PrivateKeyDer<'static>)> {
        let mut pkcs8 = Vec::with_capacity(48);
        pkcs8.extend_from_slice(&ED25519_PKCS8_V1_PREFIX);
        pkcs8.extend_from_slice(&self.ed25519_seed);

        let key_der = PrivateKeyDer::Pkcs8(PrivatePkcs8KeyDer::from(pkcs8.clone()));
        let key_pair = KeyPair::from_der_and_sign_algo(&key_der, &PKCS_ED25519)
            .map_err(|e| NectarError::Crypto(format!("rcgen keypair failed: {e}")))?;

        let mut params = CertificateParams::new(vec![
            format!("{}.nectarcast.local", self.device_id()),
            "localhost".to_string(),
        ])
        .map_err(|e| NectarError::Crypto(format!("rcgen params failed: {e}")))?;
        let mut dn = DistinguishedName::new();
        dn.push(DnType::CommonName, self.device_id());
        params.distinguished_name = dn;

        let cert = params
            .self_signed(&key_pair)
            .map_err(|e| NectarError::Crypto(format!("rcgen self-sign failed: {e}")))?;

        Ok((
            CertificateDer::from(cert.der().to_vec()),
            PrivateKeyDer::Pkcs8(PrivatePkcs8KeyDer::from(pkcs8)),
        ))
    }
}

pub fn derive_device_id(ed25519_pub: &[u8; 32]) -> String {
    let digest = Sha256::digest(ed25519_pub);
    hex::encode(&digest[..16])
}

/// Extract the exact 32-byte Ed25519 public key from a peer X.509 DER certificate.
pub fn extract_ed25519_pubkey_from_cert(cert: &CertificateDer<'_>) -> Result<[u8; 32]> {
    let (_, parsed) = x509_parser::certificate::X509Certificate::from_der(cert.as_ref())
        .map_err(|e| NectarError::Crypto(format!("invalid peer X.509 certificate: {e}")))?;
    let spki = parsed.public_key();
    let oid = spki.algorithm.algorithm.to_id_string();
    if oid != OID_ED25519 {
        return Err(NectarError::Crypto(format!(
            "unsupported peer key OID {oid} (expected Ed25519 {OID_ED25519})"
        )));
    }
    let raw = spki.subject_public_key.data.as_ref();
    if raw.len() != 32 {
        return Err(NectarError::Crypto(format!(
            "invalid Ed25519 public key length: {}",
            raw.len()
        )));
    }
    let mut out = [0u8; 32];
    out.copy_from_slice(raw);
    Ok(out)
}

#[derive(Debug, Default, Clone)]
pub struct TrustStore {
    peers: Arc<RwLock<HashMap<String, TrustedPeer>>>,
    backing_path: Option<PathBuf>,
}

impl TrustStore {
    pub fn in_memory() -> Self {
        Self::default()
    }

    pub fn load_or_create(path: PathBuf) -> Result<Self> {
        let mut map = HashMap::new();
        if let Ok(raw) = std::fs::read_to_string(&path) {
            if let Ok(list) = serde_json::from_str::<Vec<TrustedPeer>>(&raw) {
                for peer in list {
                    if derive_device_id(&peer.ed25519_pub) == peer.device_id {
                        map.insert(peer.device_id.clone(), peer);
                    }
                }
            }
        }
        Ok(Self {
            peers: Arc::new(RwLock::new(map)),
            backing_path: Some(path),
        })
    }

    pub fn insert(&self, peer: TrustedPeer) -> Result<()> {
        if derive_device_id(&peer.ed25519_pub) != peer.device_id {
            return Err(NectarError::Crypto(
                "trusted peer device_id does not match Ed25519 public key".into(),
            ));
        }
        {
            let mut guard = self.peers.write().unwrap_or_else(|e| e.into_inner());
            guard.insert(peer.device_id.clone(), peer);
        }
        self.persist()
    }

    pub fn remove(&self, device_id: &str) -> Result<bool> {
        let removed = {
            let mut guard = self.peers.write().unwrap_or_else(|e| e.into_inner());
            guard.remove(device_id).is_some()
        };
        if removed {
            self.persist()?;
        }
        Ok(removed)
    }

    pub fn get_by_ed25519(&self, pubkey: &[u8; 32]) -> Option<TrustedPeer> {
        let id = derive_device_id(pubkey);
        let guard = self.peers.read().unwrap_or_else(|e| e.into_inner());
        guard
            .get(&id)
            .filter(|p| p.ed25519_pub == *pubkey)
            .cloned()
    }

    pub fn get_by_x25519(&self, pubkey: &[u8; 32]) -> Option<TrustedPeer> {
        let guard = self.peers.read().unwrap_or_else(|e| e.into_inner());
        guard.values().find(|p| p.x25519_pub == *pubkey).cloned()
    }

    pub fn list(&self) -> Vec<TrustedPeer> {
        let guard = self.peers.read().unwrap_or_else(|e| e.into_inner());
        guard.values().cloned().collect()
    }

    fn persist(&self) -> Result<()> {
        let Some(path) = &self.backing_path else {
            return Ok(());
        };
        if let Some(parent) = path.parent() {
            std::fs::create_dir_all(parent)?;
            set_private_dir_perms(parent);
        }
        let list = self.list();
        let body = serde_json::to_string_pretty(&list)
            .map_err(|e| NectarError::Serialization(e.to_string()))?;
        std::fs::write(path, body)?;
        set_private_file_perms(path);
        Ok(())
    }
}

fn decode_hex_32(input: &str) -> Result<[u8; 32]> {
    let bytes = hex::decode(input.trim())
        .map_err(|e| NectarError::Crypto(format!("invalid hex key: {e}")))?;
    if bytes.len() != 32 {
        return Err(NectarError::Crypto(format!(
            "expected 32-byte key, got {}",
            bytes.len()
        )));
    }
    let mut out = [0u8; 32];
    out.copy_from_slice(&bytes);
    Ok(out)
}

#[cfg(unix)]
fn set_private_dir_perms(path: &Path) {
    use std::os::unix::fs::PermissionsExt;
    let _ = std::fs::set_permissions(path, std::fs::Permissions::from_mode(0o700));
}

#[cfg(not(unix))]
fn set_private_dir_perms(_path: &Path) {}

#[cfg(unix)]
fn set_private_file_perms(path: &Path) {
    use std::os::unix::fs::PermissionsExt;
    let _ = std::fs::set_permissions(path, std::fs::Permissions::from_mode(0o600));
}

#[cfg(not(unix))]
fn set_private_file_perms(_path: &Path) {}
