mod player;
mod protocol;
mod v2_server;

use player::PlayerEngine;
use protocol::{
    constant_time_eq, is_lan_or_loopback, is_valid_video_id, load_or_create_identity, read_frame,
    send_frame, url_encode_component, write_frame, QueueTrack,
};
use std::sync::atomic::{AtomicUsize, Ordering};
use serde_json::{json, Value};
use std::io::{self, BufRead, Write};
use std::net::{TcpListener, TcpStream, UdpSocket};
use std::process::{Child, Command, Stdio};
use std::sync::{Arc, Mutex};
use std::thread;
use std::time::{Duration, SystemTime, UNIX_EPOCH};

const MAX_CONCURRENT_CLIENTS: usize = 16;

struct ClientSlotGuard(Arc<AtomicUsize>);
impl Drop for ClientSlotGuard {
    fn drop(&mut self) {
        self.0.fetch_sub(1, Ordering::AcqRel);
    }
}

struct AppState {
    device_id: String,
    pairing_token: String,
    device_name: String,
    active_controller_id: Option<String>,
    controller_name: Option<String>,
    player: PlayerEngine,
}

struct AvahiGuard(Option<Child>);
impl Drop for AvahiGuard {
    fn drop(&mut self) {
        if let Some(mut c) = self.0.take() {
            let _ = c.kill();
            let _ = c.wait();
        }
    }
}

fn main() {
    let mut port: u16 = 0;
    let mut custom_name: Option<String> = None;
    let mut dry_run = false;

    let mut args = std::env::args().skip(1);
    while let Some(arg) = args.next() {
        match arg.as_str() {
            "--port" | "-p" => {
                if let Some(v) = args.next() {
                    port = v.parse().expect("invalid --port");
                }
            }
            "--name" | "-n" => {
                custom_name = args.next();
            }
            "--dry-run" => {
                dry_run = true;
            }
            "--help" | "-h" => {
                println!(
                    "nectarcast-gnome — Lightweight NectarCast receiver & tester for Fedora GNOME\n\
                     \n\
                     USAGE:\n\
                       nectarcast-gnome [--port <PORT>] [--name <NAME>] [--dry-run]\n\
                     \n\
                     OPTIONS:\n\
                       -p, --port <PORT>   TCP port to bind (0 = ephemeral)\n\
                       -n, --name <NAME>   Display name advertised over mDNS\n\
                           --dry-run       Simulate playback clock without launching mpv"
                );
                return;
            }
            other => {
                eprintln!("Unknown argument: {other} (try --help)");
                std::process::exit(2);
            }
        }
    }

    let device_name = custom_name.unwrap_or_else(default_hostname);
    let (device_id, pairing_token) = load_or_create_identity("nectarcast-gnome");

    let listener = TcpListener::bind(("0.0.0.0", port)).expect("failed to bind TCP listener");
    let local_port = listener.local_addr().unwrap().port();
    let lan_ip = detect_lan_ipv4().unwrap_or_else(|| "127.0.0.1".to_string());

    let bt_mac = detect_bluetooth_mac();
    let enc_name = url_encode_component(&device_name);
    let pairing_uri = match &bt_mac {
        Some(mac) => format!("nectar://{device_id}@{lan_ip}:{local_port}?name={enc_name}&bt={mac}&token={pairing_token}&plat=2"),
        None => format!("nectar://{device_id}@{lan_ip}:{local_port}?name={enc_name}&token={pairing_token}&plat=2"),
    };

    println!("============================================================");
    println!(" NectarCast GNOME (Linux) · {}", device_name);
    println!(" Endpoint : {lan_ip}:{local_port}");
    if let Some(mac) = &bt_mac {
        println!(" Bluetooth: {mac}");
    }
    println!(" Device ID: {device_id}");
    println!(" Pair URI : {pairing_uri}");
    println!(" Mode     : {}", if dry_run { "dry-run (no audio)" } else { "mpv + yt-dlp" });
    println!("============================================================");

    let _avahi = spawn_avahi_publisher(&device_id, &device_name, local_port, bt_mac.as_deref());

    let state = Arc::new(Mutex::new(AppState {
        device_id: device_id.clone(),
        pairing_token: pairing_token.clone(),
        device_name: device_name.clone(),
        active_controller_id: None,
        controller_name: None,
        player: PlayerEngine::new(dry_run),
    }));

    v2_server::spawn_v2_listener(device_name.clone(), Arc::clone(&state));

    let server_state = Arc::clone(&state);
    let active_clients = Arc::new(AtomicUsize::new(0));
    thread::spawn(move || {
        for incoming in listener.incoming() {
            match incoming {
                Ok(stream) => {
                    let prev = active_clients.fetch_add(1, Ordering::AcqRel);
                    if prev >= MAX_CONCURRENT_CLIENTS {
                        active_clients.fetch_sub(1, Ordering::AcqRel);
                        drop(stream);
                        continue;
                    }
                    let guard = ClientSlotGuard(Arc::clone(&active_clients));
                    let st = Arc::clone(&server_state);
                    thread::spawn(move || {
                        let _guard = guard;
                        handle_client(stream, st);
                    });
                }
                Err(e) => eprintln!("[tcp] accept error: {e}"),
            }
        }
    });

    run_repl(state, local_port);
}

fn handle_client(mut stream: TcpStream, state: Arc<Mutex<AppState>>) {
    let peer_addr = match stream.peer_addr() {
        Ok(a) => a,
        Err(_) => return,
    };
    if !is_lan_or_loopback(peer_addr.ip()) {
        eprintln!("[sec] Rejected non-LAN peer: {peer_addr}");
        return;
    }

    let _ = stream.set_read_timeout(Some(Duration::from_secs(4)));
    let _ = stream.set_write_timeout(Some(Duration::from_secs(4)));

    let json = match read_frame(&mut stream) {
        Ok(v) => v,
        Err(e) => {
            eprintln!("[tcp] read error from {peer_addr}: {e}");
            return;
        }
    };

    let msg_type = json.get("type").and_then(Value::as_str).unwrap_or("");
    let sender_id = json
        .get("senderDeviceId")
        .and_then(Value::as_str)
        .unwrap_or("")
        .trim();
    let provided_token = json
        .get("pairingToken")
        .and_then(Value::as_str)
        .unwrap_or("")
        .trim();

    let token_valid = {
        let st = state.lock().unwrap_or_else(|e| e.into_inner());
        constant_time_eq(provided_token.as_bytes(), st.pairing_token.as_bytes())
    };
    if !token_valid {
        eprintln!("[sec] Rejected unauthorized frame from {peer_addr}");
        let reject = json!({
            "accepted": false,
            "error": "Pairing required — pair using this device's NectarCast link first"
        });
        let _ = write_frame(&mut stream, &reject);
        return;
    }

    let mut include_state = false;
    let mut final_snapshot = None;

    let accepted = {
        let mut st = state.lock().unwrap_or_else(|e| e.into_inner());
        match msg_type {
            "handoff" => {
                let active_vid = json
                    .get("activeVideoId")
                    .and_then(Value::as_str)
                    .unwrap_or("")
                    .trim();
                let controller_id = json
                    .get("controllerDeviceId")
                    .and_then(Value::as_str)
                    .map(str::trim)
                    .filter(|s| !s.is_empty())
                    .unwrap_or(sender_id);

                if !is_valid_video_id(active_vid) || controller_id.is_empty() {
                    eprintln!("[sec] Rejected invalid handoff from {peer_addr}");
                    false
                } else {
                    let controller_name = json
                        .get("controllerName")
                        .and_then(Value::as_str)
                        .unwrap_or("Cadence Device")
                        .chars()
                        .take(64)
                        .collect::<String>();
                    let pos_ms = json.get("positionMs").and_then(Value::as_u64).unwrap_or(0);
                    let is_playing = json.get("isPlaying").and_then(Value::as_bool).unwrap_or(true);

                    let mut queue = Vec::new();
                    if let Some(arr) = json.get("queue").and_then(Value::as_array) {
                        for item in arr.iter().take(30) {
                            if let Ok(track) = serde_json::from_value::<QueueTrack>(item.clone()) {
                                if is_valid_video_id(&track.video_id) {
                                    queue.push(track);
                                }
                            }
                        }
                    }

                    println!(
                        "\n[handoff] From '{}' ({}) -> videoId={} pos={}ms playing={} queue={}",
                        controller_name,
                        peer_addr.ip(),
                        active_vid,
                        pos_ms,
                        is_playing,
                        queue.len()
                    );
                    st.active_controller_id = Some(controller_id.to_string());
                    st.controller_name = Some(controller_name.clone());
                    st.player
                        .load_handoff(active_vid, queue, pos_ms, is_playing, &controller_name);
                    include_state = true;
                    true
                }
            }
            "command" => {
                let expected = st.active_controller_id.as_deref();
                let action = json
                    .get("action")
                    .and_then(Value::as_str)
                    .unwrap_or("")
                    .trim();
                let allowed = matches!(
                    action,
                    "play" | "pause" | "toggle" | "next" | "previous" | "seek" | "set_volume"
                );
                if expected.is_none() || expected != Some(sender_id) || !allowed {
                    eprintln!("[sec] Rejected command '{action}' from {peer_addr}");
                    false
                } else {
                    let pos = json.get("positionMs").and_then(Value::as_u64);
                    let vol = json.get("volume").and_then(Value::as_f64);
                    println!("[command] {action} (pos={pos:?}, vol={vol:?})");
                    st.player.handle_command(action, pos, vol);
                    include_state = true;
                    true
                }
            }
            "status" => {
                let expected = st.active_controller_id.as_deref();
                if expected.is_none() || expected != Some(sender_id) {
                    false
                } else {
                    include_state = true;
                    true
                }
            }
            "release" => {
                let expected = st.active_controller_id.as_deref();
                if expected.is_none() || expected != Some(sender_id) {
                    eprintln!("[sec] Rejected release from {peer_addr}");
                    false
                } else {
                    println!("[release] Controller released playback back to phone");
                    final_snapshot = Some(st.player.release());
                    st.active_controller_id = None;
                    st.controller_name = None;
                    include_state = true;
                    true
                }
            }
            other => {
                eprintln!("[tcp] Unknown frame type '{other}' from {peer_addr}");
                false
            }
        }
    };

    let mut ack = json!({ "accepted": accepted });
    if accepted && include_state {
        let snap = final_snapshot.unwrap_or_else(|| state.lock().unwrap_or_else(|e| e.into_inner()).player.snapshot());
        if let Ok(Value::Object(map)) = serde_json::to_value(&snap) {
            if let Some(ack_obj) = ack.as_object_mut() {
                for (k, v) in map {
                    ack_obj.insert(k, v);
                }
            }
        }
    }

    if let Err(e) = write_frame(&mut stream, &ack) {
        eprintln!("[tcp] ack write error: {e}");
    }
}

fn run_repl(state: Arc<Mutex<AppState>>, local_port: u16) {
    println!("Commands: status | peers | play | pause | next | prev | seek <sec> | cast <host:port> <videoId> | quit");
    let stdin = io::stdin();
    loop {
        print!("nectar> ");
        let _ = io::stdout().flush();
        let mut line = String::new();
        if stdin.lock().read_line(&mut line).unwrap_or(0) == 0 {
            break;
        }
        let parts: Vec<&str> = line.split_whitespace().collect();
        if parts.is_empty() {
            continue;
        }
        match parts[0] {
            "status" | "s" => {
                let mut st = state.lock().unwrap_or_else(|e| e.into_inner());
                let snap = st.player.snapshot();
                println!(
                    "Controller: {:?} | Track: {:?} — {:?} | playing={} | pos={}s / {}s",
                    st.controller_name,
                    snap.title,
                    snap.artist,
                    snap.is_playing,
                    snap.position_ms / 1000,
                    snap.duration_ms / 1000
                );
            }
            "peers" | "p" => {
                browse_avahi_peers();
            }
            "play" | "pause" | "toggle" | "next" | "prev" | "previous" => {
                let act = if parts[0] == "prev" { "previous" } else { parts[0] };
                state.lock().unwrap_or_else(|e| e.into_inner()).player.handle_command(act, None, None);
            }
            "seek" => {
                if let Some(sec) = parts.get(1).and_then(|s| s.parse::<u64>().ok()) {
                    state
                        .lock()
                        .unwrap()
                        .player
                        .handle_command("seek", Some(sec * 1000), None);
                } else {
                    println!("Usage: seek <seconds>");
                }
            }
            "cast" => {
                if parts.len() < 3 {
                    println!("Usage: cast <host:port> <youtube_video_id>");
                    continue;
                }
                let Some((host, port_str)) = parts[1].split_once(':') else {
                    println!("Invalid host:port");
                    continue;
                };
                let Ok(target_port) = port_str.parse::<u16>() else {
                    println!("Invalid port");
                    continue;
                };
                let vid = parts[2];
                let (dev_id, dev_name) = {
                    let st = state.lock().unwrap_or_else(|e| e.into_inner());
                    (st.device_id.clone(), st.device_name.clone())
                };
                let now_ms = SystemTime::now()
                    .duration_since(UNIX_EPOCH)
                    .unwrap_or_default()
                    .as_millis() as u64;
                let frame = json!({
                    "type": "handoff",
                    "transferId": now_ms,
                    "stateVersion": 1,
                    "sentAtUnixMs": now_ms,
                    "senderDeviceId": dev_id,
                    "controllerDeviceId": dev_id,
                    "controllerName": dev_name,
                    "controllerPort": local_port,
                    "activeVideoId": vid,
                    "positionMs": 0,
                    "isPlaying": true,
                    "queue": [{
                        "videoId": vid,
                        "title": format!("Cast from {dev_name}"),
                        "artists": [dev_name],
                        "durationSec": 0
                    }]
                });
                match send_frame(host, target_port, &frame) {
                    Ok(ack) => println!("[cast] ACK: {ack}"),
                    Err(e) => eprintln!("[cast] Failed: {e}"),
                }
            }
            "quit" | "exit" | "q" => break,
            other => println!("Unknown command '{other}'"),
        }
    }
}

fn spawn_avahi_publisher(device_id: &str, device_name: &str, port: u16, bt_mac: Option<&str>) -> AvahiGuard {
    let svc_name = format!("Nectar-{}", &device_id[..device_id.len().min(6)]);
    let mut cmd = Command::new("avahi-publish-service");
    cmd.args([
        "--",
        &svc_name,
        "_nectarcast._udp",
        &port.to_string(),
        &format!("id={device_id}"),
        &format!("name={device_name}"),
        "plat=2",
        "t=tcp",
    ]);
    if let Some(mac) = bt_mac {
        cmd.arg(format!("bt={mac}"));
    }
    let child = cmd
        .stdin(Stdio::null())
        .stdout(Stdio::null())
        .stderr(Stdio::null())
        .spawn();

    match child {
        Ok(c) => {
            println!("[mdns] Advertising '{svc_name}' (_nectarcast._udp) via Avahi");
            AvahiGuard(Some(c))
        }
        Err(e) => {
            eprintln!("[mdns] avahi-publish-service unavailable ({e}); use Direct IP:port in Cadence.");
            AvahiGuard(None)
        }
    }
}

fn browse_avahi_peers() {
    match Command::new("avahi-browse")
        .args(["-r", "-p", "-t", "_nectarcast._udp"])
        .output()
    {
        Ok(out) => {
            let text = String::from_utf8_lossy(&out.stdout);
            let mut found = 0;
            for line in text.lines() {
                if line.starts_with('=') {
                    let cols: Vec<&str> = line.split(';').collect();
                    if cols.len() >= 10 {
                        println!(
                            "  • {}  ({}:{})  TXT={}",
                            cols[3], cols[7], cols[8], cols[9]
                        );
                        found += 1;
                    }
                }
            }
            if found == 0 {
                println!("  (no _nectarcast._udp peers found on LAN)");
            }
        }
        Err(e) => eprintln!("[mdns] avahi-browse unavailable ({e})"),
    }
}

fn default_hostname() -> String {
    std::fs::read_to_string("/etc/hostname")
        .ok()
        .map(|s| s.trim().to_string())
        .filter(|s| !s.is_empty())
        .unwrap_or_else(|| "Fedora GNOME".to_string())
}


fn detect_lan_ipv4() -> Option<String> {
    let sock = UdpSocket::bind("0.0.0.0:0").ok()?;
    sock.connect("8.8.8.8:80").ok()?;
    Some(sock.local_addr().ok()?.ip().to_string())
}

fn detect_bluetooth_mac() -> Option<String> {
    std::fs::read_to_string("/sys/class/bluetooth/hci0/address")
        .ok()
        .map(|s| s.trim().to_uppercase())
        .filter(|s| s.len() == 17 && s.contains(':'))
}
