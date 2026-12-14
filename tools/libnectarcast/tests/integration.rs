use nectarcast::quic_transport::{race_quic_paths, CandidatePath, QuicNode};
use nectarcast::wire::{
    AudioCodec, FramePayload, NectarFrame, PlaybackCommand, QueueTrack, RemotePlaybackState,
};
use nectarcast::{DeviceIdentity, NoiseSession, Spake2Pairing, TrustStore, TrustedPeer};
use std::net::SocketAddr;
use std::time::{Duration, Instant};

fn pair_in_memory(a: &DeviceIdentity, b: &DeviceIdentity) -> (TrustStore, TrustStore) {
    let store_a = TrustStore::in_memory();
    let store_b = TrustStore::in_memory();
    store_a.insert(TrustedPeer::from(b.public_bundle())).unwrap();
    store_b.insert(TrustedPeer::from(a.public_bundle())).unwrap();
    (store_a, store_b)
}

#[test]
fn spake2_pairing_succeeds_and_rejects_wrong_pin() {
    let phone = DeviceIdentity::generate("Pixel 9 Pro");
    let laptop = DeviceIdentity::generate("Fedora Workstation");

    let (init_state, msg_a) = Spake2Pairing::start_initiator("749201");
    let (resp_state, msg_b) = Spake2Pairing::start_responder("749201");

    let out_a = init_state.finish(&msg_b).expect("initiator finish");
    let out_b = resp_state.finish(&msg_a).expect("responder finish");

    assert_eq!(out_a.sas_code, out_b.sas_code);
    assert_eq!(out_a.sas_code.len(), 7); // "NNN-NNN"

    let sealed_phone = out_a.seal_identity(&phone.public_bundle()).unwrap();
    let sealed_laptop = out_b.seal_identity(&laptop.public_bundle()).unwrap();

    // Reflection attack must fail (initiator cannot decrypt its own bundle as peer's).
    assert!(out_a.open_peer_identity(&sealed_phone).is_err());

    let got_laptop = out_a.open_peer_identity(&sealed_laptop).unwrap();
    let got_phone = out_b.open_peer_identity(&sealed_phone).unwrap();
    assert_eq!(got_laptop, laptop.public_bundle());
    assert_eq!(got_phone, phone.public_bundle());

    // Wrong PIN must fail AEAD decryption.
    let (bad_init, bad_msg_a) = Spake2Pairing::start_initiator("000000");
    let (good_resp, good_msg_b) = Spake2Pairing::start_responder("749201");
    let bad_out = bad_init.finish(&good_msg_b).unwrap();
    let good_out = good_resp.finish(&bad_msg_a).unwrap();
    let sealed = good_out.seal_identity(&laptop.public_bundle()).unwrap();
    assert!(bad_out.open_peer_identity(&sealed).is_err());
}

#[tokio::test]
async fn quic_mutual_tls_push_replay_and_datagram_roundtrip() {
    let server_id = DeviceIdentity::generate("Fedora Desktop");
    let client_id = DeviceIdentity::generate("Cadence Android");
    let (server_trust, client_trust) = pair_in_memory(&server_id, &client_id);

    let server_node =
        QuicNode::bind("127.0.0.1:0".parse().unwrap(), server_id.clone(), server_trust).unwrap();
    let server_addr = server_node.local_addr().unwrap();

    let client_node =
        QuicNode::bind("127.0.0.1:0".parse().unwrap(), client_id.clone(), client_trust).unwrap();
    let expected_server = TrustedPeer::from(server_id.public_bundle());

    let expected_client_id = client_id.device_id();
    let server_task = tokio::spawn(async move {
        let mut session = server_node.accept().await.expect("accept paired peer");
        assert_eq!(session.peer().device_id, expected_client_id);

        let hello = session.recv_frame().await.expect("recv hello");
        assert!(matches!(hello.payload, FramePayload::Hello { .. }));

        let cmd = session.recv_frame().await.expect("recv handoff");
        assert!(matches!(cmd.payload, FramePayload::Command(PlaybackCommand::Handoff { .. })));

        // Replayed seq=2 must be rejected by ReplayGuard.
        let replay_res = session.recv_frame().await;
        assert!(replay_res.is_err(), "replayed frame should be rejected");

        // Push state update back to controller (zero polling).
        let state = RemotePlaybackState {
            active_video_id: Some("dQw4w9WgXcQ".into()),
            position_ms: 12_340,
            duration_ms: 213_000,
            is_playing: true,
            volume: 0.85,
            title: Some("Track".into()),
            artist: Some("Artist".into()),
        };
        session
            .send_frame(&NectarFrame::new(1, 1, FramePayload::StatePush(state)))
            .await
            .expect("push state");

        // Echo ClockPing -> ClockPong over unreliable QUIC datagram.
        let ping = session.recv_datagram().await.expect("recv clock ping");
        if let FramePayload::ClockPing { t1_us } = ping.payload {
            let pong = NectarFrame::new(
                1,
                2,
                FramePayload::ClockPong {
                    t1_us,
                    t2_us: t1_us + 50,
                    t3_us: t1_us + 60,
                },
            );
            session.send_datagram(&pong).expect("send clock pong");
        } else {
            panic!("expected ClockPing datagram");
        }

        // Keep session alive briefly until client reads pong.
        tokio::time::sleep(Duration::from_millis(100)).await;
    });

    let mut client = client_node
        .connect(server_addr, &expected_server)
        .await
        .expect("client connect");

    client
        .send_frame(&NectarFrame::new(
            1,
            1,
            FramePayload::Hello {
                device_id: client_id.device_id(),
                name: client_id.display_name.clone(),
                capabilities: vec!["quic".into(), "push".into()],
            },
        ))
        .await
        .unwrap();

    let handoff = NectarFrame::new(
        1,
        2,
        FramePayload::Command(PlaybackCommand::Handoff {
            tracks: vec![QueueTrack {
                video_id: "dQw4w9WgXcQ".into(),
                title: "Track".into(),
                artists: vec!["Artist".into()],
                duration_sec: 213,
                thumbnail_url: Some("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg".into()),
            }],
            start_index: 0,
            position_ms: 0,
            auto_play: true,
        }),
    );
    client.send_frame(&handoff).await.unwrap();
    // Send exact replay (same epoch=1, seq=2).
    client.send_frame(&handoff).await.unwrap();

    let pushed = client.recv_frame().await.expect("recv state push");
    assert!(matches!(pushed.payload, FramePayload::StatePush(_)));

    client
        .send_datagram(&NectarFrame::new(1, 3, FramePayload::ClockPing { t1_us: 1000 }))
        .unwrap();
    let pong = client.recv_datagram().await.expect("recv clock pong");
    assert!(matches!(
        pong.payload,
        FramePayload::ClockPong {
            t1_us: 1000,
            t2_us: 1050,
            t3_us: 1060
        }
    ));

    server_task.await.unwrap();
}

#[tokio::test]
async fn quic_rejects_untrusted_peer_at_tls_handshake() {
    let server_id = DeviceIdentity::generate("Fedora Desktop");
    let rogue_id = DeviceIdentity::generate("Rogue Attacker");

    // Server has empty TrustStore; rogue knows server's public key and tries to dial.
    let server_node = QuicNode::bind(
        "127.0.0.1:0".parse().unwrap(),
        server_id.clone(),
        TrustStore::in_memory(),
    )
    .unwrap();
    let server_addr = server_node.local_addr().unwrap();

    let rogue_node = QuicNode::bind(
        "127.0.0.1:0".parse().unwrap(),
        rogue_id,
        TrustStore::in_memory(),
    )
    .unwrap();
    let server_peer = TrustedPeer::from(server_id.public_bundle());

    let accept_task = tokio::spawn(async move { server_node.accept().await });

    let connect_res = rogue_node.connect(server_addr, &server_peer).await;
    assert!(connect_res.is_err(), "untrusted client must fail TLS handshake");

    let accept_res = accept_task.await.unwrap();
    assert!(accept_res.is_err(), "server must reject untrusted client");
}

#[tokio::test]
async fn noise_ik_chunked_transfer_and_untrusted_rejection() {
    let a = DeviceIdentity::generate("Android BT");
    let b = DeviceIdentity::generate("Linux BlueZ");
    let (trust_a, trust_b) = pair_in_memory(&a, &b);
    let _ = trust_a;

    // 1. Paired transfer with >70 KiB frame spanning multiple Noise AEAD chunks.
    let (s1, s2) = tokio::io::duplex(128 * 1024);
    let a_clone = a.clone();
    let b_peer = TrustedPeer::from(b.public_bundle());

    let large_payload = vec![0xABu8; 72_000];
    let expected_payload = large_payload.clone();

    let client_task = tokio::spawn(async move {
        let mut sess = NoiseSession::connect_initiator(s1, &a_clone, b_peer)
            .await
            .expect("noise initiator");
        let frame = NectarFrame::new(
            1,
            1,
            FramePayload::AudioChunk {
                stream_seq: 42,
                pts_us: 99_000,
                codec: AudioCodec::Opus48k,
                data: large_payload,
            },
        );
        sess.send_frame(&frame).await.expect("send large frame");
    });

    let mut server_sess = NoiseSession::accept_responder(s2, &b, &trust_b)
        .await
        .expect("noise responder");
    assert_eq!(server_sess.peer().device_id, a.device_id());
    let received = server_sess.recv_frame().await.expect("recv large frame");
    client_task.await.unwrap();

    match received.payload {
        FramePayload::AudioChunk {
            stream_seq,
            codec,
            data,
            ..
        } => {
            assert_eq!(stream_seq, 42);
            assert_eq!(codec, AudioCodec::Opus48k);
            assert_eq!(data, expected_payload);
        }
        other => panic!("unexpected payload: {other:?}"),
    }

    // 2. Untrusted Noise initiator must be rejected before handshake completes.
    let rogue = DeviceIdentity::generate("Rogue BT");
    let (r1, r2) = tokio::io::duplex(16 * 1024);
    let b_peer2 = TrustedPeer::from(b.public_bundle());
    let rogue_task = tokio::spawn(async move {
        NoiseSession::connect_initiator(r1, &rogue, b_peer2).await
    });
    let resp_res = NoiseSession::accept_responder(r2, &b, &trust_b).await;
    assert!(resp_res.is_err(), "responder must reject unknown X25519 key");
    assert!(rogue_task.await.unwrap().is_err());
}

#[tokio::test]
async fn happy_eyeballs_races_dead_and_live_paths_without_blocking() {
    let server_id = DeviceIdentity::generate("Fedora Desktop");
    let client_id = DeviceIdentity::generate("Cadence Android");
    let (server_trust, client_trust) = pair_in_memory(&server_id, &client_id);

    let server_node =
        QuicNode::bind("127.0.0.1:0".parse().unwrap(), server_id.clone(), server_trust).unwrap();
    let live_addr = server_node.local_addr().unwrap();
    let client_node =
        QuicNode::bind("127.0.0.1:0".parse().unwrap(), client_id, client_trust).unwrap();
    let expected_server = TrustedPeer::from(server_id.public_bundle());

    let accept_task = tokio::spawn(async move {
        let _sess = server_node.accept().await.expect("accept winner");
        tokio::time::sleep(Duration::from_millis(100)).await;
    });

    // Dead path gets 0ms stagger; live path gets 20ms stagger.
    let dead_addr: SocketAddr = "127.0.0.1:1".parse().unwrap();
    let candidates = vec![
        CandidatePath {
            label: "usb-dead".into(),
            addr: dead_addr,
            stagger: Duration::ZERO,
        },
        CandidatePath {
            label: "wifi-lan".into(),
            addr: live_addr,
            stagger: Duration::from_millis(20),
        },
    ];

    let started = Instant::now();
    let (winner_label, session) =
        race_quic_paths(&client_node, candidates, &expected_server, Duration::from_secs(2))
            .await
            .expect("live path should win");
    let elapsed = started.elapsed();

    assert_eq!(winner_label, "wifi-lan");
    assert_eq!(session.remote_addr(), live_addr);
    assert!(
        elapsed < Duration::from_secs(1),
        "Happy Eyeballs should not wait for dead path timeout (took {elapsed:?})"
    );
    accept_task.await.unwrap();
}

#[tokio::test]
async fn quic_clock_sync_and_audio_jitter_buffer_e2e() {
    use nectarcast::{now_monotonic_us, AudioFrame, ClockSample, ClockSyncFilter, JitterBuffer, PlayoutDecision};

    let server_id = DeviceIdentity::generate("Receiver");
    let client_id = DeviceIdentity::generate("Sender");
    let (server_trust, client_trust) = pair_in_memory(&server_id, &client_id);

    let server_node =
        QuicNode::bind("127.0.0.1:0".parse().unwrap(), server_id.clone(), server_trust).unwrap();
    let server_addr = server_node.local_addr().unwrap();
    let client_node =
        QuicNode::bind("127.0.0.1:0".parse().unwrap(), client_id.clone(), client_trust).unwrap();
    let expected_server = TrustedPeer::from(server_id.public_bundle());

    let server_task = tokio::spawn(async move {
        let session = server_node.accept().await.unwrap();
        let mut clock = ClockSyncFilter::new(8);
        let mut jb = JitterBuffer::new(10_000, 2, 32);

        for seq in 1..=2u64 {
            let ping = session.recv_datagram().await.unwrap();
            if let FramePayload::ClockPing { t1_us } = ping.payload {
                let t2_us = now_monotonic_us();
                let t3_us = now_monotonic_us();
                session
                    .send_datagram(&NectarFrame::new(
                        1,
                        seq,
                        FramePayload::ClockPong { t1_us, t2_us, t3_us },
                    ))
                    .unwrap();
            }
        }

        for _ in 0..2 {
            let pkt = session.recv_datagram().await.unwrap();
            if let FramePayload::AudioChunk {
                stream_seq,
                pts_us,
                codec,
                data,
            } = pkt.payload
            {
                jb.push(AudioFrame {
                    stream_seq,
                    pts_us,
                    codec,
                    data,
                });
            }
        }

        clock.record(ClockSample::from_timestamps(1000, 1050, 1060, 1110));
        let now = now_monotonic_us() + 50_000;
        assert!(matches!(jb.pop_ready(now, &clock), PlayoutDecision::Play(_)));
        assert!(matches!(jb.pop_ready(now, &clock), PlayoutDecision::Play(_)));
    });

    let client = client_node.connect(server_addr, &expected_server).await.unwrap();
    let mut client_clock = ClockSyncFilter::new(8);

    for seq in 1..=2u64 {
        let t1 = now_monotonic_us();
        client
            .send_datagram(&NectarFrame::new(1, seq, FramePayload::ClockPing { t1_us: t1 }))
            .unwrap();
        let pong = client.recv_datagram().await.unwrap();
        let t4 = now_monotonic_us();
        if let FramePayload::ClockPong { t1_us, t2_us, t3_us } = pong.payload {
            client_clock.record(ClockSample::from_timestamps(t1_us, t2_us, t3_us, t4));
        }
    }
    assert_eq!(client_clock.sample_count(), 2);

    let base_pts = now_monotonic_us();
    for s in 1..=2u32 {
        client
            .send_datagram(&NectarFrame::new(
                1,
                10 + u64::from(s),
                FramePayload::AudioChunk {
                    stream_seq: s,
                    pts_us: base_pts + u64::from(s) * 20_000,
                    codec: AudioCodec::Opus48k,
                    data: vec![0x55; 160],
                },
            ))
            .unwrap();
    }

    server_task.await.unwrap();
}
