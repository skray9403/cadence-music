# Cadence Desktop for Fedora GNOME

Native **Rust + GTK4 + Libadwaita** Fedora Workstation client for **Cadence M3E**.

## Features
- **Native GNOME / Wayland UI**: GTK4 + Libadwaita dark/light adaptive interface, GNOME App Grid launcher & SVG icon, desktop notifications.
- **YouTube Music Search & Playback**: Instant InnerTube song search + `mpv` / `yt-dlp` best-audio streaming with auto-advancing queue.
- **Synced Lyrics**: Live LRC lyrics via LRCLIB highlighted in real time beside the album artwork.
- **Bidirectional NectarCast**: Advertises via Fedora Avahi (`_nectarcast._udp`, `plat=2`, Bluetooth MAC), receives handoffs/commands/seek/volume from Cadence Android (`v1.0.220+`), prints a one-click copyable **Pair URI**, and casts playback back to your phone.

## Fedora Install (Prebuilt Binary)
```bash
sudo dnf install -y mpv yt-dlp avahi-tools gtk4 libadwaita
sudo firewall-cmd --add-service=mdns --permanent
sudo firewall-cmd --add-port=41234/tcp --permanent
sudo firewall-cmd --reload

mkdir -p /tmp/cadence-desktop
gh release download cadence-desktop-fedora-latest -R skray9403/cadence-music \
  -p cadence-desktop-fedora-x86_64.tar.gz -O /tmp/cadence-desktop/cadence-desktop.tar.gz --clobber
tar -xzf /tmp/cadence-desktop/cadence-desktop.tar.gz -C /tmp/cadence-desktop
/tmp/cadence-desktop/install.sh
```
