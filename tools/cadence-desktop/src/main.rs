mod player;
mod protocol;
mod v2_server;
mod ytmusic;

use adw::prelude::*;
use gtk::{gdk, glib};
use gtk4 as gtk;
use libadwaita as adw;
use player::PlayerEngine;
use protocol::{
    browse_avahi_peers, constant_time_eq, default_hostname, detect_bluetooth_mac, detect_lan_ipv4,
    is_lan_or_loopback, is_valid_video_id, load_or_create_identity, read_frame, sanitize_art_url,
    send_frame, spawn_avahi_publisher, url_encode_component, write_frame, DiscoveredPeer,
    QueueTrack,
};
use std::sync::atomic::{AtomicUsize, Ordering};
use serde_json::{json, Value};
use std::cell::{Cell, RefCell};
use std::net::{TcpListener, TcpStream};
use std::rc::Rc;
use std::sync::{mpsc, Arc, Mutex};
use std::thread;
use std::time::{Duration, SystemTime, UNIX_EPOCH};
use ytmusic::{fetch_image_bytes, fetch_synced_lyrics, search_songs, LyricLine};

const MAX_CONCURRENT_CLIENTS: usize = 16;

struct ClientSlotGuard(Arc<AtomicUsize>);
impl Drop for ClientSlotGuard {
    fn drop(&mut self) {
        self.0.fetch_sub(1, Ordering::AcqRel);
    }
}

struct SharedState {
    device_id: String,
    pairing_token: String,
    device_name: String,
    local_port: u16,
    lan_ip: String,
    bt_mac: Option<String>,
    pairing_uri: String,
    active_controller_id: Option<String>,
    controller_name: Option<String>,
    casting_to_peer: Option<DiscoveredPeer>,
    player: PlayerEngine,
}

enum UiEvent {
    TrackChanged {
        video_id: String,
        title: String,
        artist: String,
        art_url: Option<String>,
    },
    ArtLoaded {
        video_id: String,
        bytes: Vec<u8>,
    },
    LyricsLoaded {
        video_id: String,
        lines: Vec<LyricLine>,
    },
    SearchResults(Vec<QueueTrack>),
    PeersDiscovered(Vec<DiscoveredPeer>),
    Toast(String),
}

const APP_CSS: &str = r#"
.cadence-art {
    border-radius: 16px;
    background-color: alpha(@window_fg_color, 0.08);
}
.cadence-mini-art {
    border-radius: 8px;
    background-color: alpha(@window_fg_color, 0.08);
}
.cadence-player-bar {
    background-color: alpha(@headerbar_bg_color, 0.92);
    border-top: 1px solid alpha(@window_fg_color, 0.10);
    padding: 10px 18px;
}
.cadence-pill {
    border-radius: 999px;
    padding: 4px 12px;
    background-color: alpha(@accent_bg_color, 0.16);
    color: @accent_color;
    font-weight: 600;
    font-size: 12px;
}
.cadence-lyric-active {
    font-weight: 700;
    font-size: 16px;
    color: @window_fg_color;
}
.cadence-lyric-dim {
    font-size: 14px;
    color: alpha(@window_fg_color, 0.45);
}
"#;

fn main() {
    let mut port: u16 = 41234;
    let mut custom_name: Option<String> = None;
    let mut dry_run = false;

    let mut args = std::env::args().skip(1);
    while let Some(arg) = args.next() {
        match arg.as_str() {
            "--port" | "-p" => {
                if let Some(v) = args.next() {
                    if let Ok(p) = v.parse::<u16>() {
                        port = p;
                    }
                }
            }
            "--name" | "-n" => custom_name = args.next(),
            "--dry-run" => dry_run = true,
            _ => {}
        }
    }

    let device_name = custom_name.unwrap_or_else(default_hostname);
    let (device_id, pairing_token) = load_or_create_identity("cadence-desktop");
    let listener = TcpListener::bind(("0.0.0.0", port))
        .or_else(|_| TcpListener::bind(("0.0.0.0", 0)))
        .expect("failed to bind NectarCast TCP listener");
    let local_port = listener.local_addr().unwrap().port();
    let lan_ip = detect_lan_ipv4();
    let bt_mac = detect_bluetooth_mac();
    let enc_name = url_encode_component(&device_name);
    let pairing_uri = match &bt_mac {
        Some(mac) => format!("nectar://{device_id}@{lan_ip}:{local_port}?name={enc_name}&bt={mac}&token={pairing_token}&plat=2"),
        None => format!("nectar://{device_id}@{lan_ip}:{local_port}?name={enc_name}&token={pairing_token}&plat=2"),
    };

    let _avahi = spawn_avahi_publisher(&device_id, &device_name, local_port, bt_mac.as_deref());

    let shared = Arc::new(Mutex::new(SharedState {
        device_id,
        pairing_token,
        device_name,
        local_port,
        lan_ip,
        bt_mac,
        pairing_uri,
        active_controller_id: None,
        controller_name: None,
        casting_to_peer: None,
        player: PlayerEngine::new(dry_run),
    }));

    let (tx, rx) = mpsc::channel::<UiEvent>();
    let rx_shared = Arc::new(Mutex::new(rx));

    v2_server::spawn_v2_listener(shared.lock().unwrap().device_name.clone(), Arc::clone(&shared), tx.clone());

    // Background NectarCast TCP listener
    let tcp_state = Arc::clone(&shared);
    let tcp_tx = tx.clone();
    let active_clients = Arc::new(AtomicUsize::new(0));
    thread::spawn(move || {
        for incoming in listener.incoming() {
            if let Ok(stream) = incoming {
                let prev = active_clients.fetch_add(1, Ordering::AcqRel);
                if prev >= MAX_CONCURRENT_CLIENTS {
                    active_clients.fetch_sub(1, Ordering::AcqRel);
                    drop(stream);
                    continue;
                }
                let guard = ClientSlotGuard(Arc::clone(&active_clients));
                let st = Arc::clone(&tcp_state);
                let ev_tx = tcp_tx.clone();
                thread::spawn(move || {
                    let _guard = guard;
                    handle_nectar_client(stream, st, ev_tx);
                });
            }
        }
    });

    let app = adw::Application::builder()
        .application_id("com.cadence.music.desktop")
        .build();

    app.connect_activate(move |app| {
        load_css();
        build_ui(app, Arc::clone(&shared), tx.clone(), Arc::clone(&rx_shared));
    });

    app.run_with_args::<&str>(&[]);
}

fn load_css() {
    let provider = gtk::CssProvider::new();
    provider.load_from_data(APP_CSS);
    if let Some(display) = gdk::Display::default() {
        gtk::style_context_add_provider_for_display(
            &display,
            &provider,
            gtk::STYLE_PROVIDER_PRIORITY_APPLICATION,
        );
    }
}

fn handle_nectar_client(mut stream: TcpStream, state: Arc<Mutex<SharedState>>, tx: mpsc::Sender<UiEvent>) {
    let Ok(peer_addr) = stream.peer_addr() else { return };
    if !is_lan_or_loopback(peer_addr.ip()) {
        return;
    }
    let _ = stream.set_read_timeout(Some(Duration::from_secs(4)));
    let _ = stream.set_write_timeout(Some(Duration::from_secs(4)));
    let Ok(json) = read_frame(&mut stream) else { return };

    let msg_type = json.get("type").and_then(Value::as_str).unwrap_or("");
    let sender_id = json.get("senderDeviceId").and_then(Value::as_str).unwrap_or("").trim();
    let provided_token = json.get("pairingToken").and_then(Value::as_str).unwrap_or("").trim();

    let token_valid = {
        let st = state.lock().unwrap_or_else(|e| e.into_inner());
        constant_time_eq(provided_token.as_bytes(), st.pairing_token.as_bytes())
    };
    if !token_valid {
        let reject = json!({
            "accepted": false,
            "error": "Pairing required — pair using this device's NectarCast link first"
        });
        let _ = write_frame(&mut stream, &reject);
        return;
    }

    let mut include_state = false;
    let mut final_snap = None;

    let accepted = {
        let mut st = state.lock().unwrap_or_else(|e| e.into_inner());
        match msg_type {
            "handoff" => {
                let active_vid = json.get("activeVideoId").and_then(Value::as_str).unwrap_or("").trim();
                let controller_id = json
                    .get("controllerDeviceId")
                    .and_then(Value::as_str)
                    .map(str::trim)
                    .filter(|s| !s.is_empty())
                    .unwrap_or(sender_id);
                if !is_valid_video_id(active_vid) || controller_id.is_empty() {
                    false
                } else {
                    let controller_name = json
                        .get("controllerName")
                        .and_then(Value::as_str)
                        .unwrap_or("Cadence Phone")
                        .chars()
                        .take(64)
                        .collect::<String>();
                    let pos_ms = json.get("positionMs").and_then(Value::as_u64).unwrap_or(0);
                    let is_playing = json.get("isPlaying").and_then(Value::as_bool).unwrap_or(true);
                    let mut queue = Vec::new();
                    if let Some(arr) = json.get("queue").and_then(Value::as_array) {
                        for item in arr.iter().take(30) {
                            if let Ok(mut t) = serde_json::from_value::<QueueTrack>(item.clone()) {
                                if is_valid_video_id(&t.video_id) {
                                    t.thumbnail_url = sanitize_art_url(t.thumbnail_url.as_deref());
                                    queue.push(t);
                                }
                            }
                        }
                    }
                    st.active_controller_id = Some(controller_id.to_string());
                    st.controller_name = Some(controller_name.clone());
                    st.casting_to_peer = None;
                    st.player.load_handoff(active_vid, queue, pos_ms, is_playing, &controller_name);
                    if let Some(cur) = st.player.current_track().cloned() {
                        let _ = tx.send(UiEvent::TrackChanged {
                            video_id: cur.video_id.clone(),
                            title: cur.title.clone(),
                            artist: cur.artist_display(),
                            art_url: cur.thumbnail_url.clone(),
                        });
                    }
                    let _ = tx.send(UiEvent::Toast(format!("Handoff from {controller_name}")));
                    include_state = true;
                    true
                }
            }
            "command" => {
                let expected = st.active_controller_id.as_deref();
                let action = json.get("action").and_then(Value::as_str).unwrap_or("").trim();
                let allowed = matches!(
                    action,
                    "play" | "pause" | "toggle" | "next" | "previous" | "seek" | "set_volume"
                );
                if expected.is_none() || expected != Some(sender_id) || !allowed {
                    false
                } else {
                    let prev_vid = st.player.current_track().map(|t| t.video_id.clone());
                    let pos = json.get("positionMs").and_then(Value::as_u64);
                    let vol = json.get("volume").and_then(Value::as_f64);
                    st.player.handle_command(action, pos, vol);
                    if let Some(cur) = st.player.current_track().cloned() {
                        if prev_vid.as_deref() != Some(cur.video_id.as_str()) {
                            let _ = tx.send(UiEvent::TrackChanged {
                                video_id: cur.video_id.clone(),
                                title: cur.title.clone(),
                                artist: cur.artist_display(),
                                art_url: cur.thumbnail_url.clone(),
                            });
                        }
                    }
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
                    false
                } else {
                    final_snap = Some(st.player.release());
                    st.active_controller_id = None;
                    st.controller_name = None;
                    let _ = tx.send(UiEvent::Toast("Playback returned to phone".to_string()));
                    include_state = true;
                    true
                }
            }
            _ => false,
        }
    };

    let mut ack = json!({ "accepted": accepted });
    if accepted && include_state {
        let snap = final_snap.unwrap_or_else(|| state.lock().unwrap_or_else(|e| e.into_inner()).player.snapshot());
        if let Ok(Value::Object(map)) = serde_json::to_value(&snap) {
            if let Some(obj) = ack.as_object_mut() {
                for (k, v) in map {
                    obj.insert(k, v);
                }
            }
        }
    }
    let _ = write_frame(&mut stream, &ack);
}

fn spawn_track_assets(video_id: String, title: String, artist: String, art_url: Option<String>, tx: mpsc::Sender<UiEvent>) {
    let vid_art = video_id.clone();
    let tx_art = tx.clone();
    thread::spawn(move || {
        let url = art_url.unwrap_or_else(|| format!("https://i.ytimg.com/vi/{vid_art}/hqdefault.jpg"));
        if let Some(bytes) = fetch_image_bytes(&url) {
            let _ = tx_art.send(UiEvent::ArtLoaded { video_id: vid_art, bytes });
        }
    });
    thread::spawn(move || {
        let lines = fetch_synced_lyrics(&title, &artist);
        let _ = tx.send(UiEvent::LyricsLoaded { video_id, lines });
    });
}

fn format_ms(ms: u64) -> String {
    let total_sec = ms / 1000;
    format!("{}:{:02}", total_sec / 60, total_sec % 60)
}

fn build_ui(
    app: &adw::Application,
    shared: Arc<Mutex<SharedState>>,
    tx: mpsc::Sender<UiEvent>,
    rx_shared: Arc<Mutex<mpsc::Receiver<UiEvent>>>,
) {
    let toast_overlay = adw::ToastOverlay::new();
    let main_vbox = gtk::Box::new(gtk::Orientation::Vertical, 0);

    // Header bar
    let header = adw::HeaderBar::new();
    let title_widget = adw::WindowTitle::new("Cadence", "Fedora GNOME · NectarCast");
    header.set_title_widget(Some(&title_widget));

    let status_pill = gtk::Label::new(Some("Ready · NectarCast"));
    status_pill.add_css_class("cadence-pill");
    header.pack_end(&status_pill);

    // Main content stack + sidebar
    let stack = gtk::Stack::new();
    stack.set_transition_type(gtk::StackTransitionType::Crossfade);
    stack.set_hexpand(true);
    stack.set_vexpand(true);

    // ── 1. NOW PLAYING PAGE ──────────────────────────────────────────────
    let np_hbox = gtk::Box::new(gtk::Orientation::Horizontal, 28);
    np_hbox.set_margin_top(28);
    np_hbox.set_margin_bottom(24);
    np_hbox.set_margin_start(32);
    np_hbox.set_margin_end(32);
    np_hbox.set_vexpand(true);

    let np_left = gtk::Box::new(gtk::Orientation::Vertical, 14);
    np_left.set_valign(gtk::Align::Center);
    np_left.set_halign(gtk::Align::Center);
    np_left.set_hexpand(true);

    let hero_art = gtk::Picture::new();
    hero_art.set_size_request(260, 260);
    hero_art.set_content_fit(gtk::ContentFit::Cover);
    hero_art.add_css_class("cadence-art");

    let hero_title = gtk::Label::new(Some("Nothing Playing"));
    hero_title.add_css_class("title-1");
    hero_title.set_ellipsize(gtk::pango::EllipsizeMode::End);
    hero_title.set_max_width_chars(32);

    let hero_artist = gtk::Label::new(Some("Search YouTube Music or cast from your Pixel 8a"));
    hero_artist.add_css_class("dim-label");
    hero_artist.set_ellipsize(gtk::pango::EllipsizeMode::End);
    hero_artist.set_max_width_chars(38);

    let hero_controls = gtk::Box::new(gtk::Orientation::Horizontal, 14);
    hero_controls.set_halign(gtk::Align::Center);
    let hero_prev_btn = gtk::Button::from_icon_name("media-skip-backward-symbolic");
    hero_prev_btn.add_css_class("circular");
    let hero_play_btn = gtk::Button::from_icon_name("media-playback-start-symbolic");
    hero_play_btn.add_css_class("circular");
    hero_play_btn.add_css_class("suggested-action");
    let hero_next_btn = gtk::Button::from_icon_name("media-skip-forward-symbolic");
    hero_next_btn.add_css_class("circular");
    hero_controls.append(&hero_prev_btn);
    hero_controls.append(&hero_play_btn);
    hero_controls.append(&hero_next_btn);

    np_left.append(&hero_art);
    np_left.append(&hero_title);
    np_left.append(&hero_artist);
    np_left.append(&hero_controls);

    // Synced Lyrics panel
    let lyrics_box_outer = gtk::Box::new(gtk::Orientation::Vertical, 8);
    lyrics_box_outer.set_hexpand(true);
    lyrics_box_outer.set_vexpand(true);
    let lyrics_hdr = gtk::Label::new(Some("Synced Lyrics"));
    lyrics_hdr.add_css_class("title-3");
    lyrics_hdr.set_halign(gtk::Align::Start);
    let lyrics_list = gtk::Box::new(gtk::Orientation::Vertical, 8);
    lyrics_list.set_margin_top(8);
    lyrics_list.set_margin_bottom(24);
    let lyrics_placeholder = gtk::Label::new(Some("Play a track to load synced lyrics"));
    lyrics_placeholder.add_css_class("dim-label");
    lyrics_placeholder.set_halign(gtk::Align::Start);
    lyrics_list.append(&lyrics_placeholder);
    let lyrics_scroll = gtk::ScrolledWindow::builder()
        .hscrollbar_policy(gtk::PolicyType::Never)
        .vexpand(true)
        .child(&lyrics_list)
        .build();
    lyrics_box_outer.append(&lyrics_hdr);
    lyrics_box_outer.append(&lyrics_scroll);

    np_hbox.append(&np_left);
    np_hbox.append(&lyrics_box_outer);
    stack.add_titled(&np_hbox, Some("now_playing"), "Now Playing");

    // ── 2. SEARCH PAGE (YouTube Music) ───────────────────────────────────
    let search_vbox = gtk::Box::new(gtk::Orientation::Vertical, 12);
    search_vbox.set_margin_top(18);
    search_vbox.set_margin_bottom(12);
    search_vbox.set_margin_start(24);
    search_vbox.set_margin_end(24);

    let search_entry = gtk::SearchEntry::new();
    search_entry.set_placeholder_text(Some("Search YouTube Music songs, artists, albums..."));
    search_entry.set_hexpand(true);

    let search_list = gtk::ListBox::new();
    search_list.set_selection_mode(gtk::SelectionMode::None);
    search_list.add_css_class("boxed-list");
    let search_scroll = gtk::ScrolledWindow::builder()
        .hscrollbar_policy(gtk::PolicyType::Never)
        .vexpand(true)
        .child(&search_list)
        .build();

    search_vbox.append(&search_entry);
    search_vbox.append(&search_scroll);
    stack.add_titled(&search_vbox, Some("search"), "Search");

    // ── 3. QUEUE PAGE ────────────────────────────────────────────────────
    let queue_vbox = gtk::Box::new(gtk::Orientation::Vertical, 12);
    queue_vbox.set_margin_top(18);
    queue_vbox.set_margin_bottom(12);
    queue_vbox.set_margin_start(24);
    queue_vbox.set_margin_end(24);
    let queue_hdr = gtk::Label::new(Some("Up Next Queue"));
    queue_hdr.add_css_class("title-2");
    queue_hdr.set_halign(gtk::Align::Start);
    let queue_list = gtk::ListBox::new();
    queue_list.set_selection_mode(gtk::SelectionMode::None);
    queue_list.add_css_class("boxed-list");
    let queue_scroll = gtk::ScrolledWindow::builder()
        .hscrollbar_policy(gtk::PolicyType::Never)
        .vexpand(true)
        .child(&queue_list)
        .build();
    queue_vbox.append(&queue_hdr);
    queue_vbox.append(&queue_scroll);
    stack.add_titled(&queue_vbox, Some("queue"), "Queue");

    // ── 4. DEVICES & NECTARCAST PAGE ─────────────────────────────────────
    let dev_vbox = gtk::Box::new(gtk::Orientation::Vertical, 16);
    dev_vbox.set_margin_top(18);
    dev_vbox.set_margin_bottom(18);
    dev_vbox.set_margin_start(24);
    dev_vbox.set_margin_end(24);

    let (dev_name, endpoint_str, bt_str, pair_uri) = {
        let st = shared.lock().unwrap_or_else(|e| e.into_inner());
        (
            st.device_name.clone(),
            format!("{}:{}", st.lan_ip, st.local_port),
            st.bt_mac.clone().unwrap_or_else(|| "Not detected".to_string()),
            st.pairing_uri.clone(),
        )
    };

    let info_group = adw::PreferencesGroup::builder()
        .title("This Fedora Device")
        .description("Paste the Pair URI into Cadence Android → Settings → NectarCast Pairing")
        .build();
    let row_name = adw::ActionRow::builder().title("Device Name").subtitle(&dev_name).build();
    let row_lan = adw::ActionRow::builder().title("LAN Endpoint").subtitle(&endpoint_str).build();
    let row_bt = adw::ActionRow::builder().title("Bluetooth MAC").subtitle(&bt_str).build();
    let row_uri = adw::ActionRow::builder().title("Pair URI").subtitle(&pair_uri).build();
    let copy_uri_btn = gtk::Button::with_label("Copy");
    copy_uri_btn.set_valign(gtk::Align::Center);
    row_uri.add_suffix(&copy_uri_btn);

    info_group.add(&row_name);
    info_group.add(&row_lan);
    info_group.add(&row_bt);
    info_group.add(&row_uri);

    let peers_hdr_row = gtk::Box::new(gtk::Orientation::Horizontal, 10);
    let peers_lbl = gtk::Label::new(Some("Nearby NectarCast Devices"));
    peers_lbl.add_css_class("title-3");
    peers_lbl.set_hexpand(true);
    peers_lbl.set_halign(gtk::Align::Start);
    let scan_btn = gtk::Button::with_label("Scan LAN");
    peers_hdr_row.append(&peers_lbl);
    peers_hdr_row.append(&scan_btn);

    let peers_list = gtk::ListBox::new();
    peers_list.set_selection_mode(gtk::SelectionMode::None);
    peers_list.add_css_class("boxed-list");

    dev_vbox.append(&info_group);
    dev_vbox.append(&peers_hdr_row);
    dev_vbox.append(&peers_list);
    let dev_scroll = gtk::ScrolledWindow::builder()
        .hscrollbar_policy(gtk::PolicyType::Never)
        .vexpand(true)
        .child(&dev_vbox)
        .build();
    stack.add_titled(&dev_scroll, Some("devices"), "Devices & Cast");

    // Sidebar + content split
    let sidebar = gtk::StackSidebar::new();
    sidebar.set_stack(&stack);
    sidebar.set_size_request(200, -1);

    let split_hbox = gtk::Box::new(gtk::Orientation::Horizontal, 0);
    split_hbox.set_vexpand(true);
    split_hbox.append(&sidebar);
    split_hbox.append(&gtk::Separator::new(gtk::Orientation::Vertical));
    split_hbox.append(&stack);

    // ── PERSISTENT BOTTOM PLAYER BAR ─────────────────────────────────────
    let bar = gtk::Box::new(gtk::Orientation::Horizontal, 16);
    bar.add_css_class("cadence-player-bar");

    let mini_art = gtk::Picture::new();
    mini_art.set_size_request(46, 46);
    mini_art.set_content_fit(gtk::ContentFit::Cover);
    mini_art.add_css_class("cadence-mini-art");

    let mini_meta = gtk::Box::new(gtk::Orientation::Vertical, 2);
    mini_meta.set_valign(gtk::Align::Center);
    mini_meta.set_size_request(180, -1);
    let mini_title = gtk::Label::new(Some("Not Playing"));
    mini_title.set_halign(gtk::Align::Start);
    mini_title.set_ellipsize(gtk::pango::EllipsizeMode::End);
    mini_title.set_max_width_chars(24);
    mini_title.add_css_class("heading");
    let mini_artist = gtk::Label::new(Some("Cadence Fedora"));
    mini_artist.set_halign(gtk::Align::Start);
    mini_artist.set_ellipsize(gtk::pango::EllipsizeMode::End);
    mini_artist.set_max_width_chars(24);
    mini_artist.add_css_class("dim-label");
    mini_meta.append(&mini_title);
    mini_meta.append(&mini_artist);

    let bar_prev = gtk::Button::from_icon_name("media-skip-backward-symbolic");
    bar_prev.add_css_class("flat");
    let bar_play = gtk::Button::from_icon_name("media-playback-start-symbolic");
    bar_play.add_css_class("circular");
    let bar_next = gtk::Button::from_icon_name("media-skip-forward-symbolic");
    bar_next.add_css_class("flat");

    let pos_lbl = gtk::Label::new(Some("0:00"));
    pos_lbl.add_css_class("dim-label");
    let scrubber = gtk::Scale::with_range(gtk::Orientation::Horizontal, 0.0, 100.0, 1.0);
    scrubber.set_hexpand(true);
    scrubber.set_draw_value(false);
    let dur_lbl = gtk::Label::new(Some("0:00"));
    dur_lbl.add_css_class("dim-label");

    let vol_icon = gtk::Image::from_icon_name("audio-volume-high-symbolic");
    let vol_scale = gtk::Scale::with_range(gtk::Orientation::Horizontal, 0.0, 100.0, 1.0);
    vol_scale.set_size_request(110, -1);
    vol_scale.set_draw_value(false);
    vol_scale.set_value(100.0);

    bar.append(&mini_art);
    bar.append(&mini_meta);
    bar.append(&bar_prev);
    bar.append(&bar_play);
    bar.append(&bar_next);
    bar.append(&pos_lbl);
    bar.append(&scrubber);
    bar.append(&dur_lbl);
    bar.append(&vol_icon);
    bar.append(&vol_scale);

    main_vbox.append(&header);
    main_vbox.append(&split_hbox);
    main_vbox.append(&bar);
    toast_overlay.set_child(Some(&main_vbox));

    let window = adw::ApplicationWindow::builder()
        .application(app)
        .title("Cadence")
        .default_width(1060)
        .default_height(700)
        .content(&toast_overlay)
        .build();

    // ── WIRE CONTROLS ────────────────────────────────────────────────────
    let updating_ui = Rc::new(Cell::new(false));
    let current_lyrics: Rc<RefCell<Vec<LyricLine>>> = Rc::new(RefCell::new(Vec::new()));
    let last_rendered_vid: Rc<RefCell<Option<String>>> = Rc::new(RefCell::new(None));
    let last_rendered_queue_len: Rc<Cell<usize>> = Rc::new(Cell::new(0));
    let last_active_lyric_idx: Rc<Cell<Option<usize>>> = Rc::new(Cell::new(None));

    // Copy Pair URI
    {
        let win_c = window.clone();
        let to_c = toast_overlay.clone();
        let uri_c = pair_uri.clone();
        copy_uri_btn.connect_clicked(move |_| {
            win_c.clipboard().set_text(&uri_c);
            to_c.add_toast(adw::Toast::new("Copied Pair URI to clipboard"));
        });
    }

    // Play/Pause/Prev/Next helper
    let wire_action = |btn: &gtk::Button, action: &'static str| {
        let st_c = Arc::clone(&shared);
        let tx_c = tx.clone();
        btn.connect_clicked(move |_| {
            let mut st = st_c.lock().unwrap_or_else(|e| e.into_inner());
            let prev_vid = st.player.current_track().map(|t| t.video_id.clone());
            st.player.handle_command(action, None, None);
            if let Some(cur) = st.player.current_track().cloned() {
                if prev_vid.as_deref() != Some(cur.video_id.as_str()) {
                    let _ = tx_c.send(UiEvent::TrackChanged {
                        video_id: cur.video_id.clone(),
                        title: cur.title.clone(),
                        artist: cur.artist_display(),
                        art_url: cur.thumbnail_url.clone(),
                    });
                }
            }
        });
    };
    wire_action(&bar_play, "toggle");
    wire_action(&hero_play_btn, "toggle");
    wire_action(&bar_prev, "previous");
    wire_action(&hero_prev_btn, "previous");
    wire_action(&bar_next, "next");
    wire_action(&hero_next_btn, "next");

    // Scrubber seek
    {
        let st_c = Arc::clone(&shared);
        let guard = Rc::clone(&updating_ui);
        scrubber.connect_value_changed(move |s| {
            if guard.get() {
                return;
            }
            let val = s.value().max(0.0) as u64;
            st_c.lock().unwrap_or_else(|e| e.into_inner()).player.handle_command("seek", Some(val), None);
        });
    }

    // Volume slider
    {
        let st_c = Arc::clone(&shared);
        let guard = Rc::clone(&updating_ui);
        vol_scale.connect_value_changed(move |s| {
            if guard.get() {
                return;
            }
            let vol = (s.value() / 100.0).clamp(0.0, 1.0);
            st_c.lock().unwrap_or_else(|e| e.into_inner()).player.handle_command("set_volume", None, Some(vol));
        });
    }

    // YouTube Music Search
    {
        let tx_c = tx.clone();
        search_entry.connect_activate(move |entry| {
            let q = entry.text().trim().to_string();
            if q.is_empty() {
                return;
            }
            let tx_bg = tx_c.clone();
            thread::spawn(move || {
                let songs = search_songs(&q);
                let _ = tx_bg.send(UiEvent::SearchResults(songs));
            });
        });
    }

    // Scan LAN Peers
    {
        let st_c = Arc::clone(&shared);
        let tx_c = tx.clone();
        scan_btn.connect_clicked(move |_| {
            let self_id = st_c.lock().unwrap_or_else(|e| e.into_inner()).device_id.clone();
            let tx_bg = tx_c.clone();
            thread::spawn(move || {
                let peers = browse_avahi_peers(&self_id);
                let _ = tx_bg.send(UiEvent::PeersDiscovered(peers));
            });
        });
    }

    // Initial background peer scan
    {
        let self_id = shared.lock().unwrap_or_else(|e| e.into_inner()).device_id.clone();
        let tx_bg = tx.clone();
        thread::spawn(move || {
            let peers = browse_avahi_peers(&self_id);
            let _ = tx_bg.send(UiEvent::PeersDiscovered(peers));
        });
    }

    // ── 150ms UI SYNC LOOP (events + mpv progress + queue + lyrics) ──────
    let tick_shared = Arc::clone(&shared);
    let tick_tx = tx.clone();
    let tick_rx = Arc::clone(&rx_shared);
    let tick_guard = Rc::clone(&updating_ui);
    glib::timeout_add_local(Duration::from_millis(150), move || {
        // 1. Drain UI events from background threads
        while let Ok(ev) = tick_rx.lock().unwrap_or_else(|e| e.into_inner()).try_recv() {
            match ev {
                UiEvent::TrackChanged { video_id, title, artist, art_url } => {
                    hero_title.set_text(&title);
                    hero_artist.set_text(&artist);
                    mini_title.set_text(&title);
                    mini_artist.set_text(&artist);
                    *last_rendered_vid.borrow_mut() = Some(video_id.clone());
                    last_active_lyric_idx.set(None);
                    spawn_track_assets(video_id, title, artist, art_url, tick_tx.clone());
                }
                UiEvent::ArtLoaded { video_id, bytes } => {
                    if last_rendered_vid.borrow().as_deref() == Some(video_id.as_str()) {
                        if let Ok(tex) = gdk::Texture::from_bytes(&glib::Bytes::from(&bytes)) {
                            hero_art.set_paintable(Some(&tex));
                            mini_art.set_paintable(Some(&tex));
                        }
                    }
                }
                UiEvent::LyricsLoaded { video_id, lines } => {
                    if last_rendered_vid.borrow().as_deref() == Some(video_id.as_str()) {
                        while let Some(c) = lyrics_list.first_child() {
                            lyrics_list.remove(&c);
                        }
                        if lines.is_empty() {
                            let lbl = gtk::Label::new(Some("No synced lyrics found for this track"));
                            lbl.add_css_class("dim-label");
                            lbl.set_halign(gtk::Align::Start);
                            lyrics_list.append(&lbl);
                        } else {
                            for line in &lines {
                                let lbl = gtk::Label::new(Some(&line.text));
                                lbl.set_halign(gtk::Align::Start);
                                lbl.set_wrap(true);
                                lbl.add_css_class("cadence-lyric-dim");
                                lyrics_list.append(&lbl);
                            }
                        }
                        *current_lyrics.borrow_mut() = lines;
                    }
                }
                UiEvent::SearchResults(songs) => {
                    while let Some(c) = search_list.first_child() {
                        search_list.remove(&c);
                    }
                    if songs.is_empty() {
                        let row = adw::ActionRow::builder().title("No results found").build();
                        search_list.append(&row);
                    } else {
                        for (idx, track) in songs.iter().enumerate() {
                            let subtitle = format!("{} · {}", track.artist_display(), format_ms(track.duration_sec * 1000));
                            let row = adw::ActionRow::builder()
                                .title(&track.title)
                                .subtitle(&subtitle)
                                .activatable(true)
                                .build();
                            let play_btn = gtk::Button::from_icon_name("media-playback-start-symbolic");
                            play_btn.set_valign(gtk::Align::Center);
                            let q_btn = gtk::Button::from_icon_name("list-add-symbolic");
                            q_btn.set_valign(gtk::Align::Center);
                            row.add_suffix(&q_btn);
                            row.add_suffix(&play_btn);

                            let all_songs = songs.clone();
                            let st_play = Arc::clone(&tick_shared);
                            let tx_play = tick_tx.clone();
                            play_btn.connect_clicked(move |_| {
                                let mut st = st_play.lock().unwrap_or_else(|e| e.into_inner());
                                st.player.play_queue(all_songs.clone(), idx, 0, true);
                                if let Some(cur) = st.player.current_track().cloned() {
                                    let _ = tx_play.send(UiEvent::TrackChanged {
                                        video_id: cur.video_id.clone(),
                                        title: cur.title.clone(),
                                        artist: cur.artist_display(),
                                        art_url: cur.thumbnail_url.clone(),
                                    });
                                }
                            });

                            let t_add = track.clone();
                            let st_add = Arc::clone(&tick_shared);
                            let to_add = toast_overlay.clone();
                            q_btn.connect_clicked(move |_| {
                                st_add.lock().unwrap_or_else(|e| e.into_inner()).player.enqueue(t_add.clone());
                                to_add.add_toast(adw::Toast::new(&format!("Queued {}", t_add.title)));
                            });

                            search_list.append(&row);
                        }
                    }
                }
                UiEvent::PeersDiscovered(peers) => {
                    while let Some(c) = peers_list.first_child() {
                        peers_list.remove(&c);
                    }
                    if peers.is_empty() {
                        let row = adw::ActionRow::builder()
                            .title("No nearby NectarCast devices found")
                            .subtitle("Open Cast on your Pixel 8a, then click Scan LAN")
                            .build();
                        peers_list.append(&row);
                    } else {
                        for peer in peers {
                            let sub = format!("{} · {}:{}", peer.platform, peer.host, peer.port);
                            let row = adw::ActionRow::builder()
                                .title(&peer.name)
                                .subtitle(&sub)
                                .build();
                            let cast_btn = gtk::Button::with_label("Cast to Device");
                            cast_btn.set_valign(gtk::Align::Center);
                            let p_c = peer.clone();
                            let st_c = Arc::clone(&tick_shared);
                            let tx_c = tick_tx.clone();
                            cast_btn.connect_clicked(move |_| {
                                let (dev_id, dev_name, local_port, cur, queue, pos, playing) = {
                                    let mut st = st_c.lock().unwrap_or_else(|e| e.into_inner());
                                    let snap = st.player.snapshot();
                                    (
                                        st.device_id.clone(),
                                        st.device_name.clone(),
                                        st.local_port,
                                        st.player.current_track().cloned(),
                                        st.player.queue.clone(),
                                        snap.position_ms,
                                        snap.is_playing,
                                    )
                                };
                                let Some(track) = cur else {
                                    let _ = tx_c.send(UiEvent::Toast("Play a track first to cast".to_string()));
                                    return;
                                };
                                let now_ms = SystemTime::now().duration_since(UNIX_EPOCH).unwrap_or_default().as_millis() as u64;
                                let frame = json!({
                                    "type": "handoff",
                                    "transferId": now_ms,
                                    "stateVersion": 1,
                                    "sentAtUnixMs": now_ms,
                                    "senderDeviceId": dev_id,
                                    "controllerDeviceId": dev_id,
                                    "controllerName": dev_name,
                                    "controllerPort": local_port,
                                    "activeVideoId": track.video_id,
                                    "positionMs": pos,
                                    "isPlaying": playing,
                                    "queue": queue,
                                    "queueIndex": 0
                                });
                                let peer_send = p_c.clone();
                                let st_bg = Arc::clone(&st_c);
                                let tx_bg = tx_c.clone();
                                thread::spawn(move || {
                                    match send_frame(&peer_send.host, peer_send.port, &frame) {
                                        Ok(_) => {
                                            let mut st = st_bg.lock().unwrap_or_else(|e| e.into_inner());
                                            st.player.handle_command("pause", None, None);
                                            st.casting_to_peer = Some(peer_send.clone());
                                            let _ = tx_bg.send(UiEvent::Toast(format!("Cast to {}", peer_send.name)));
                                        }
                                        Err(e) => {
                                            let _ = tx_bg.send(UiEvent::Toast(format!("Cast failed: {e}")));
                                        }
                                    }
                                });
                            });
                            row.add_suffix(&cast_btn);
                            peers_list.append(&row);
                        }
                    }
                }
                UiEvent::Toast(msg) => {
                    toast_overlay.add_toast(adw::Toast::new(&msg));
                }
            }
        }

        // 2. Poll player state + auto-advance
        let (snap, ctrl_name, queue_snapshot, q_idx, advanced_track) = {
            let mut st = tick_shared.lock().unwrap_or_else(|e| e.into_inner());
            let advanced = st.player.poll_and_check_eof();
            let adv_track = if advanced { st.player.current_track().cloned() } else { None };
            let snap = st.player.snapshot();
            (
                snap,
                st.controller_name.clone(),
                st.player.queue.clone(),
                st.player.queue_index,
                adv_track,
            )
        };

        if let Some(cur) = advanced_track {
            let _ = tick_tx.send(UiEvent::TrackChanged {
                video_id: cur.video_id.clone(),
                title: cur.title.clone(),
                artist: cur.artist_display(),
                art_url: cur.thumbnail_url.clone(),
            });
        }

        tick_guard.set(true);
        let icon = if snap.is_playing {
            "media-playback-pause-symbolic"
        } else {
            "media-playback-start-symbolic"
        };
        bar_play.set_icon_name(icon);
        hero_play_btn.set_icon_name(icon);

        let dur = snap.duration_ms.max(1);
        scrubber.set_range(0.0, dur as f64);
        scrubber.set_value(snap.position_ms.min(dur) as f64);
        pos_lbl.set_text(&format_ms(snap.position_ms));
        dur_lbl.set_text(&format_ms(snap.duration_ms));
        vol_scale.set_value((snap.volume * 100.0).clamp(0.0, 100.0));
        tick_guard.set(false);

        if let Some(c) = ctrl_name {
            status_pill.set_text(&format!("Controlled by {c}"));
        } else {
            status_pill.set_text("Ready · NectarCast");
        }

        // 3. Highlight active synced lyric line
        let lines_ref = current_lyrics.borrow();
        if !lines_ref.is_empty() {
            let active_idx = lines_ref
                .iter()
                .rposition(|l| l.time_ms <= snap.position_ms);
            if active_idx != last_active_lyric_idx.get() {
                last_active_lyric_idx.set(active_idx);
                let mut child = lyrics_list.first_child();
                let mut i = 0usize;
                while let Some(w) = child {
                    if Some(i) == active_idx {
                        w.remove_css_class("cadence-lyric-dim");
                        w.add_css_class("cadence-lyric-active");
                    } else {
                        w.remove_css_class("cadence-lyric-active");
                        w.add_css_class("cadence-lyric-dim");
                    }
                    child = w.next_sibling();
                    i += 1;
                }
            }
        }

        // 4. Refresh Queue list when queue changes
        if queue_snapshot.len() != last_rendered_queue_len.get() {
            last_rendered_queue_len.set(queue_snapshot.len());
            while let Some(c) = queue_list.first_child() {
                queue_list.remove(&c);
            }
            for (i, t) in queue_snapshot.iter().enumerate() {
                let prefix = if i == q_idx { "▶ " } else { "" };
                let row = adw::ActionRow::builder()
                    .title(&format!("{prefix}{}", t.title))
                    .subtitle(&t.artist_display())
                    .activatable(true)
                    .build();
                let st_j = Arc::clone(&tick_shared);
                let tx_j = tick_tx.clone();
                row.connect_activated(move |_| {
                    let mut st = st_j.lock().unwrap_or_else(|e| e.into_inner());
                    st.player.jump_to_index(i);
                    if let Some(cur) = st.player.current_track().cloned() {
                        let _ = tx_j.send(UiEvent::TrackChanged {
                            video_id: cur.video_id.clone(),
                            title: cur.title.clone(),
                            artist: cur.artist_display(),
                            art_url: cur.thumbnail_url.clone(),
                        });
                    }
                });
                queue_list.append(&row);
            }
        }

        glib::ControlFlow::Continue
    });

    window.present();
}
