#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
mkdir -p "$HOME/.local/bin" "$HOME/.local/share/applications" "$HOME/.local/share/icons/hicolor/scalable/apps"

install -m 755 "$SCRIPT_DIR/cadence-desktop" "$HOME/.local/bin/cadence-desktop"
install -m 644 "$SCRIPT_DIR/cadence-desktop.svg" "$HOME/.local/share/icons/hicolor/scalable/apps/cadence-desktop.svg"
sed "s|%h|$HOME|g" "$SCRIPT_DIR/cadence-desktop.desktop" > "$HOME/.local/share/applications/cadence-desktop.desktop"

command -v update-desktop-database >/dev/null && update-desktop-database "$HOME/.local/share/applications" || true
command -v gtk-update-icon-cache >/dev/null && gtk-update-icon-cache -f -t "$HOME/.local/share/icons/hicolor" 2>/dev/null || true

echo "Installed Cadence Desktop to ~/.local/bin/cadence-desktop"
echo "You can now launch 'Cadence' from the GNOME App Grid or run: cadence-desktop"
