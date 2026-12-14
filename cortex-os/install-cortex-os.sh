#!/usr/bin/env bash
set -euo pipefail

if [[ $EUID -eq 0 ]]; then
  echo "Run this from your normal desktop account, without sudo."
  exit 1
fi
if [[ $# -ne 1 || ! -f "$1" ]]; then
  echo "Usage: $0 /path/to/cortex-desktop_1.0.0_amd64.deb"
  exit 1
fi

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
REPO_DIR="$(cd -- "$SCRIPT_DIR/.." && pwd)"
APP_DEB="$(realpath "$1")"
WALLPAPER="$SCRIPT_DIR/assets/cortex-wallpaper.png"
ICON="$REPO_DIR/windows-app/assets/cortex.png"

if ! command -v apt-get >/dev/null 2>&1; then
  echo "This preview setup is for Kubuntu or another Ubuntu-based KDE Plasma desktop."
  exit 1
fi
if [[ ! -f "$WALLPAPER" || ! -f "$ICON" ]]; then
  echo "The Cortex OS wallpaper or app icon is missing from the repository."
  exit 1
fi

echo "Installing the Cortex desktop app..."
sudo apt-get update
sudo apt-get install -y "$APP_DEB"

echo "Adding Cortex desktop branding..."
sudo install -D -m 0644 "$WALLPAPER" /usr/share/backgrounds/cortex-os.png
sudo install -D -m 0644 "$WALLPAPER" /usr/share/wallpapers/Cortex/contents/images/1920x1080.png
sudo install -D -m 0644 "$ICON" /usr/share/icons/hicolor/512x512/apps/cortex.png

sudo tee /usr/share/applications/cortex.desktop >/dev/null <<'DESKTOP'
[Desktop Entry]
Type=Application
Name=Cortex
GenericName=AI Assistant
Comment=Chat with Cortex
Exec=cortex
Icon=cortex
Terminal=false
Categories=Network;Utility;
StartupNotify=true
DESKTOP

DESKTOP_DIR="$(xdg-user-dir DESKTOP 2>/dev/null || true)"
if [[ -z "$DESKTOP_DIR" || "$DESKTOP_DIR" == "$HOME" ]]; then
  DESKTOP_DIR="$HOME/Desktop"
fi
mkdir -p "$DESKTOP_DIR"
cp /usr/share/applications/cortex.desktop "$DESKTOP_DIR/Cortex.desktop"
chmod +x "$DESKTOP_DIR/Cortex.desktop"
if command -v gio >/dev/null 2>&1; then
  gio set "$DESKTOP_DIR/Cortex.desktop" metadata::trusted true 2>/dev/null || true
fi

if command -v plasma-apply-wallpaperimage >/dev/null 2>&1; then
  plasma-apply-wallpaperimage /usr/share/backgrounds/cortex-os.png || true
fi
if command -v plasma-apply-colorscheme >/dev/null 2>&1; then
  plasma-apply-colorscheme BreezeDark || true
fi
if command -v update-desktop-database >/dev/null 2>&1; then
  sudo update-desktop-database /usr/share/applications
fi
if command -v hostnamectl >/dev/null 2>&1; then
  sudo hostnamectl set-hostname cortex-os
fi

echo "Cortex OS Preview is ready. Cortex is available from the app menu and desktop."
