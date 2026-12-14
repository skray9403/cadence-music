use crate::protocol::QueueTrack;
use crate::{SharedState, UiEvent};
use nectarcast::discovery::MdnsDiscovery;
use nectarcast::wire::{
    FramePayload, NectarFrame, PlaybackCommand, RemotePlaybackState as V2RemoteState,
};
use nectarcast::{now_monotonic_us, DeviceIdentity, QuicNode, QuicSession, TrustStore};
use std::path::PathBuf;
use std::sync::{mpsc, Arc, Mutex};

fn v2_config_dir() -> PathBuf {
    let base = std::env::var("XDG_CONFIG_HOME")
        .ok()
        .filter(|s| !s.trim().is_empty())
        .map(PathBuf::from)
        .or_else(|| {
            std::env::var("HOME")
                .ok()
                .map(|h| PathBuf::from(h).join(".config"))
        })
        .unwrap_or_else(|| PathBuf::from("."));
    base.join("cadence-desktop")
}

fn load_or_create_v2_identity(display_name: &str) -> (DeviceIdentity, TrustStore) {
    let dir = v2_config_dir();
    let _ = std::fs::create_dir_all(&dir);
    let id_path = dir.join("v2_identity.json");
    let trust_path = dir.join("v2_trust.json");

    let identity = DeviceIdentity::load_or_create(&id_path, display_name)
        .unwrap_or_else(|_| DeviceIdentity::generate(display_name));
    let trust_store =
        TrustStore::load_or_create(trust_path).unwrap_or_else(|_| TrustStore::in_memory());
    (identity, trust_store)
}

fn snapshot_to_v2(state: &Arc<Mutex<SharedState>>) -> V2RemoteState {
    let snap = state
        .lock()
        .unwrap_or_else(|e| e.into_inner())
        .player
        .snapshot();
    V2RemoteState {
        active_video_id: snap.active_video_id,
        position_ms: snap.position_ms,
        duration_ms: snap.duration_ms,
        is_playing: snap.is_playing,
        volume: snap.volume,
        title: snap.title,
        artist: snap.artist,
    }
}

/// Starts the NectarCast v2 QUIC mTLS + pure-Rust mDNS (`_nectarcast._udp.local.`) listener
/// in a background Tokio runtime alongside the legacy v1 TCP listener.
pub fn spawn_v2_listener(
    device_name: String,
    state: Arc<Mutex<SharedState>>,
    tx: mpsc::Sender<UiEvent>,
) {
    std::thread::spawn(move || {
        let rt = match tokio::runtime::Builder::new_multi_thread()
            .enable_all()
            .thread_name("cadence-v2")
            .build()
        {
            Ok(rt) => rt,
            Err(e) => {
                eprintln!("[v2] failed to start tokio runtime: {e}");
                return;
            }
        };

        rt.block_on(async move {
            let (identity, trust_store) = load_or_create_v2_identity(&device_name);
            let node = match QuicNode::bind("0.0.0.0:0".parse().unwrap(), identity.clone(), trust_store)
            {
                Ok(n) => n,
                Err(e) => {
                    eprintln!("[v2] QUIC bind failed: {e}");
                    return;
                }
            };
            let quic_port = match node.local_addr() {
                Ok(a) => a.port(),
                Err(_) => return,
            };

            let mut mdns = MdnsDiscovery::new().ok();
            if let Some(ref mut d) = mdns {
                let _ = d.advertise(
                    &identity.device_id(),
                    &device_name,
                    quic_port,
                    &["quic", "push", "clock", "opus48k"],
                );
            }
            println!(
                "[v2] Cadence Desktop QUIC mTLS ready on UDP :{quic_port} (id={})",
                identity.device_id()
            );

            loop {
                match node.accept().await {
                    Ok(session) => {
                        let st = Arc::clone(&state);
                        let ev_tx = tx.clone();
                        tokio::spawn(async move {
                            handle_v2_session(session, st, ev_tx).await;
                        });
                    }
                    Err(e) => eprintln!("[v2] QUIC accept error: {e}"),
                }
            }
        });
    });
}

async fn handle_v2_session(
    mut session: QuicSession,
    state: Arc<Mutex<SharedState>>,
    tx: mpsc::Sender<UiEvent>,
) {
    let peer_id = session.peer().device_id.clone();
    let peer_name = session.peer().display_name.clone();
    let _ = tx.send(UiEvent::Toast(format!("NectarCast v2 paired: {peer_name}")));

    let dgram_conn = session.connection();
    let dgram_task = tokio::spawn(async move {
        let mut dgram_seq: u64 = 1;
        while let Ok(bytes) = dgram_conn.read_datagram().await {
            if let Ok(pkt) = NectarFrame::decode_cbor(&bytes) {
                if let FramePayload::ClockPing { t1_us } = pkt.payload {
                    let t2_us = now_monotonic_us();
                    let t3_us = now_monotonic_us();
                    let pong = NectarFrame::new(
                        1,
                        dgram_seq,
                        FramePayload::ClockPong { t1_us, t2_us, t3_us },
                    );
                    dgram_seq += 1;
                    if let Ok(encoded) = pong.encode_cbor() {
                        let _ = dgram_conn.send_datagram(encoded.into());
                    }
                }
            }
        }
    });

    let mut out_seq: u64 = 1;
    while let Ok(frame) = session.recv_frame().await {
        match frame.payload {
            FramePayload::Hello { .. } => {
                let snap = snapshot_to_v2(&state);
                let _ = session
                    .send_frame(&NectarFrame::new(1, out_seq, FramePayload::StatePush(snap)))
                    .await;
                out_seq += 1;
            }
            FramePayload::Command(cmd) => {
                apply_v2_command(&state, &peer_id, &peer_name, cmd, &tx);
                let snap = snapshot_to_v2(&state);
                let _ = session
                    .send_frame(&NectarFrame::new(1, out_seq, FramePayload::StatePush(snap)))
                    .await;
                out_seq += 1;
            }
            _ => {}
        }
    }

    dgram_task.abort();
}

fn apply_v2_command(
    state: &Arc<Mutex<SharedState>>,
    peer_id: &str,
    peer_name: &str,
    cmd: PlaybackCommand,
    tx: &mpsc::Sender<UiEvent>,
) {
    let mut st = state.lock().unwrap_or_else(|e| e.into_inner());
    match cmd {
        PlaybackCommand::Handoff {
            tracks,
            start_index,
            position_ms,
            auto_play,
        } => {
            if let Some(active) = tracks.get(start_index).or_else(|| tracks.first()) {
                let active_vid = active.video_id.clone();
                let title = active.title.clone();
                let artist = if active.artists.is_empty() {
                    "YouTube Music".to_string()
                } else {
                    active.artists.join(", ")
                };
                let art_url = active.thumbnail_url.clone();
                let queue: Vec<QueueTrack> = tracks
                    .into_iter()
                    .filter_map(|t| t.sanitized())
                    .map(|t| QueueTrack {
                        video_id: t.video_id,
                        title: t.title,
                        artists: t.artists,
                        duration_sec: t.duration_sec,
                        thumbnail_url: t.thumbnail_url,
                    })
                    .collect();
                st.active_controller_id = Some(peer_id.to_string());
                st.controller_name = Some(peer_name.to_string());
                st.player
                    .load_handoff(&active_vid, queue, position_ms, auto_play, peer_name);
                let _ = tx.send(UiEvent::TrackChanged {
                    video_id: active_vid,
                    title,
                    artist,
                    art_url,
                });
            }
        }
        PlaybackCommand::Play => st.player.handle_command("play", None, None),
        PlaybackCommand::Pause => st.player.handle_command("pause", None, None),
        PlaybackCommand::Stop => {
            let _ = st.player.release();
            st.active_controller_id = None;
            st.controller_name = None;
        }
        PlaybackCommand::Next => st.player.handle_command("next", None, None),
        PlaybackCommand::Prev => st.player.handle_command("previous", None, None),
        PlaybackCommand::Seek { position_ms } => {
            st.player.handle_command("seek", Some(position_ms), None)
        }
        PlaybackCommand::SetVolume { volume } => {
            st.player.handle_command("set_volume", None, Some(volume))
        }
        PlaybackCommand::SyncQueue { .. } => {}
    }
}
