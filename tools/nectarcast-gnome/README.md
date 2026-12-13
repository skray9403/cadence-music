# NectarCast GNOME (`nectarcast-gnome`)

Lightweight Rust receiver & bidirectional tester for **Cadence M3E NectarCast** (`_nectarcast._udp.`) on **Fedora Workstation (GNOME)**.

## Features
- **Zero-conflict mDNS on Fedora**: Registers and browses `_nectarcast._udp` directly through Fedora's system `avahi-daemon` (`avahi-publish-service` / `avahi-browse`).
- **Real Audio Playback**: Streams YouTube Music handoffs via `mpv` + `yt-dlp` with Unix socket JSON IPC for instant `play`, `pause`, `seek`, `next`, `previous`, and live `positionMs`/`durationMs` sync back to Cadence (or `--dry-run` for clock-only testing).
- **GNOME Desktop Notifications**: Pops native `notify-send` alerts on track handoff.
- **SEC-1 Hardened**: Loopback/RFC1918 peer check, `videoId` validation, `activeControllerDeviceId` binding, and 512 KB frame cap.

## Fedora Setup
```bash
# Optional: for real audio playback & mDNS CLI tools
sudo dnf install mpv yt-dlp avahi-tools

# Allow mDNS + fixed NectarCast TCP port through firewalld
sudo firewall-cmd --add-service=mdns --permanent
sudo firewall-cmd --add-port=41234/tcp --permanent
sudo firewall-cmd --reload
```

## Run
```bash
cd tools/nectarcast-gnome
cargo run --release -- --port 41234 --name "Fedora GNOME"
```

Open **Cadence M3E** on your Pixel 8a → **Now Playing** → **NectarLink / Cast** — `Fedora GNOME` appears automatically (or connect directly with `<fedora-ip>:41234`).
