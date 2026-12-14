use crate::error::{NectarError, Result};
use crate::identity::PublicIdentity;
use serde::{Deserialize, Serialize};
use std::collections::HashMap;
use std::path::{Path, PathBuf};
use std::sync::{Arc, RwLock};
use subtle::ConstantTimeEq;

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct TrustedPeer {
    pub identity: PublicIdentity,
    pub added_unix_sec: u64,
}

#[derive(Default, Serialize, Deserialize)]
struct PersistedTrustStore {
    version: u8,
    peers: Vec<TrustedPeer>,
}

/// Thread-safe pinned public key store for paired NectarCast devices.
#[derive(Clone, Default)]
pub struct TrustStore {
    inner: Arc<RwLock<HashMap<String, TrustedPeer>>>,
    path: Option<PathBuf>,
}

impl TrustStore {
    pub fn in_memory() -> Self {
        Self::default()
    }

    pub fn load_or_create(path: &Path) -> Result<Self> {
        let mut map = HashMap::new();
        if path.exists() {
            let raw = std::fs::read_to_string(path)?;
            let persisted: PersistedTrustStore =
                serde_json::from_str(&raw).map_err(|e| NectarError::Codec(e.to_string()))?;
            for peer in persisted.peers {
                if peer.identity.verify_consistency().is_ok() {
                    map.insert(peer.identity.device_id.clone(), peer);
                }
            }
        }
        Ok(Self {
            inner: Arc::new(RwLock::new(map)),
            path: Some(path.to_path_buf()),
        })
    }

    pub fn add_peer(&self, identity: PublicIdentity) -> Result<()> {
        identity.verify_consistency()?;
        let now = std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap_or_default()
            .as_secs();
        {
            let mut guard = self
                .inner
                .write()
                .unwrap_or_else(|e| e.into_inner());
            guard.insert(
                identity.device_id.clone(),
                TrustedPeer {
                    identity,
                    added_unix_sec: now,
                },
            );
        }
        self.persist()
    }

    pub fn remove_peer(&self, device_id: &str) -> Result<bool> {
        let removed = {
            let mut guard = self
                .inner
                .write()
                .unwrap_or_else(|e| e.into_inner());
            guard.remove(device_id).is_some()
        };
        if removed {
            self.persist()?;
        }
        Ok(removed)
    }

    pub fn is_ed25519_trusted(&self, ed25519_pub: &[u8; 32]) -> Option<PublicIdentity> {
        let guard = self.inner.read().unwrap_or_else(|e| e.into_inner());
        for peer in guard.values() {
            if bool::from(peer.identity.ed25519_pub.ct_eq(ed25519_pub)) {
                return Some(peer.identity.clone());
            }
        }
        None
    }

    pub fn is_x25519_trusted(&self, x25519_pub: &[u8; 32]) -> Option<PublicIdentity> {
        let guard = self.inner.read().unwrap_or_else(|e| e.into_inner());
        for peer in guard.values() {
            if bool::from(peer.identity.x25519_pub.ct_eq(x25519_pub)) {
                return Some(peer.identity.clone());
            }
        }
        None
    }

    pub fn get(&self, device_id: &str) -> Option<TrustedPeer> {
        let guard = self.inner.read().unwrap_or_else(|e| e.into_inner());
        guard.get(device_id).cloned()
    }

    pub fn list(&self) -> Vec<TrustedPeer> {
        let guard = self.inner.read().unwrap_or_else(|e| e.into_inner());
        guard.values().cloned().collect()
    }

    fn persist(&self) -> Result<()> {
        let Some(path) = &self.path else {
            return Ok(());
        };
        if let Some(parent) = path.parent() {
            std::fs::create_dir_all(parent)?;
            #[cfg(unix)]
            {
                use std::os::unix::fs::PermissionsExt;
                let _ = std::fs::set_permissions(parent, std::fs::Permissions::from_mode(0o700));
            }
        }
        let peers = self.list();
        let data = PersistedTrustStore { version: 2, peers };
        let body =
            serde_json::to_string_pretty(&data).map_err(|e| NectarError::Codec(e.to_string()))?;
        std::fs::write(path, body)?;
        #[cfg(unix)]
        {
            use std::os::unix::fs::PermissionsExt;
            let _ = std::fs::set_permissions(path, std::fs::Permissions::from_mode(0o600));
        }
        Ok(())
    }
}
