use crate::error::{NectarError, Result};
use crate::identity::{DeviceIdentity, PublicIdentity};
use chacha20poly1305::{
    aead::{Aead, KeyInit, Payload},
    ChaCha20Poly1305, Nonce,
};
use hkdf::Hkdf;
use sha2::Sha256;
use spake2::{Ed25519Group, Identity, Password, Spake2};

const ID_INITIATOR: &[u8] = b"nectarcast-v2-initiator";
const ID_RESPONDER: &[u8] = b"nectarcast-v2-responder";
const HKDF_SALT: &[u8] = b"nectarcast-v2-spake2-pairing";
const NONCE_INITIATOR: [u8; 12] = *b"nc2-pair-i2r";
const NONCE_RESPONDER: [u8; 12] = *b"nc2-pair-r2i";

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum PairingRole {
    Initiator,
    Responder,
}

/// Active SPAKE2 pairing state before the peer's PAKE message is received.
pub struct PairingSession {
    role: PairingRole,
    spake: Spake2<Ed25519Group>,
    outbound_pake_msg: Vec<u8>,
}

/// Derived symmetric keys and 6-digit Short Authentication String (SAS) after SPAKE2 completes.
pub struct PairingChannel {
    role: PairingRole,
    key_i2r: [u8; 32],
    key_r2i: [u8; 32],
    sas_code: String,
}

impl PairingSession {
    pub fn start(role: PairingRole, pin_or_secret: &str) -> Result<Self> {
        let trimmed = pin_or_secret.trim();
        if trimmed.len() < 6 {
            return Err(NectarError::Pairing(
                "pairing PIN/secret must be at least 6 characters".into(),
            ));
        }
        let pw = Password::new(trimmed);
        let id_a = Identity::new(ID_INITIATOR);
        let id_b = Identity::new(ID_RESPONDER);

        let (spake, outbound_pake_msg) = match role {
            PairingRole::Initiator => Spake2::<Ed25519Group>::start_a(&pw, &id_a, &id_b),
            PairingRole::Responder => Spake2::<Ed25519Group>::start_b(&pw, &id_a, &id_b),
        };

        Ok(Self {
            role,
            spake,
            outbound_pake_msg,
        })
    }

    /// Bytes to send to the peer in step 1 of SPAKE2.
    pub fn outbound_message(&self) -> &[u8] {
        &self.outbound_pake_msg
    }

    /// Consume the peer's SPAKE2 message and derive the encrypted identity-exchange channel.
    pub fn finish(self, peer_pake_msg: &[u8]) -> Result<PairingChannel> {
        let shared = self
            .spake
            .finish(peer_pake_msg)
            .map_err(|e| NectarError::Pairing(format!("SPAKE2 finish failed: {e:?}")))?;

        let hk = Hkdf::<Sha256>::new(Some(HKDF_SALT), &shared);
        let mut key_i2r = [0u8; 32];
        let mut key_r2i = [0u8; 32];
        let mut sas_raw = [0u8; 4];

        hk.expand(b"key-i2r", &mut key_i2r)
            .map_err(|_| NectarError::Crypto("hkdf expand i2r failed".into()))?;
        hk.expand(b"key-r2i", &mut key_r2i)
            .map_err(|_| NectarError::Crypto("hkdf expand r2i failed".into()))?;
        hk.expand(b"sas-6digit", &mut sas_raw)
            .map_err(|_| NectarError::Crypto("hkdf expand sas failed".into()))?;

        let sas_num = u32::from_be_bytes(sas_raw) % 1_000_000;
        let sas_code = format!("{sas_num:06}");

        Ok(PairingChannel {
            role: self.role,
            key_i2r,
            key_r2i,
            sas_code,
        })
    }
}

impl PairingChannel {
    /// 6-digit Short Authentication String both devices can optionally display to confirm MITM-free pairing.
    pub fn sas_code(&self) -> &str {
        &self.sas_code
    }

    /// Encrypt our `PublicIdentity` bundle to send to the peer.
    pub fn seal_identity(&self, local: &DeviceIdentity) -> Result<Vec<u8>> {
        let (key, nonce, aad) = match self.role {
            PairingRole::Initiator => (&self.key_i2r, &NONCE_INITIATOR, ID_INITIATOR),
            PairingRole::Responder => (&self.key_r2i, &NONCE_RESPONDER, ID_RESPONDER),
        };
        let mut plain = Vec::with_capacity(160);
        ciborium::into_writer(&local.public_identity(), &mut plain)
            .map_err(|e| NectarError::Codec(e.to_string()))?;

        let cipher = ChaCha20Poly1305::new_from_slice(key)
            .map_err(|e| NectarError::Crypto(e.to_string()))?;
        cipher
            .encrypt(
                Nonce::from_slice(nonce),
                Payload {
                    msg: &plain,
                    aad,
                },
            )
            .map_err(|_| NectarError::Pairing("failed to seal identity bundle".into()))
    }

    /// Decrypt and verify the peer's `PublicIdentity` bundle.
    /// Fails cleanly if the peer entered a wrong PIN (AEAD tag mismatch).
    pub fn open_peer_identity(&self, ciphertext: &[u8]) -> Result<PublicIdentity> {
        let (key, nonce, aad) = match self.role {
            PairingRole::Initiator => (&self.key_r2i, &NONCE_RESPONDER, ID_RESPONDER),
            PairingRole::Responder => (&self.key_i2r, &NONCE_INITIATOR, ID_INITIATOR),
        };
        let cipher = ChaCha20Poly1305::new_from_slice(key)
            .map_err(|e| NectarError::Crypto(e.to_string()))?;
        let plain = cipher
            .decrypt(
                Nonce::from_slice(nonce),
                Payload {
                    msg: ciphertext,
                    aad,
                },
            )
            .map_err(|_| NectarError::Pairing("invalid PIN or tampered pairing payload".into()))?;

        let peer: PublicIdentity =
            ciborium::from_reader(plain.as_slice()).map_err(|e| NectarError::Codec(e.to_string()))?;
        peer.verify_consistency()?;
        Ok(peer)
    }
}
