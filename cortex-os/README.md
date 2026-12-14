# Cortex OS Preview

Cortex OS Preview is a full desktop system based on **Kubuntu 26.04 LTS** and KDE Plasma. It keeps Kubuntu’s regular Linux desktop, system settings, file manager, software center, browser, terminal, and update tools, then adds Cortex branding and the Cortex desktop app.

This is a safe first version for VirtualBox. It runs as a separate guest machine and does not change your Windows installation. The preview needs an internet connection for sign-in, chat, and system package updates.

## Make the VirtualBox preview

1. Download the official [Kubuntu 26.04.1 LTS desktop ISO](https://cdimage.ubuntu.com/kubuntu/releases/26.04.1/release/kubuntu-26.04.1-desktop-amd64.iso).
2. Create a VirtualBox machine named **Cortex OS Preview** with **Ubuntu (64-bit)**, 4 GB or more of memory, 2 CPUs, and a 40 GB virtual disk.
3. Attach the ISO, start the VM, and install Kubuntu into the virtual disk. Choose your own account name and password.
4. Download the `cortex-linux-deb` artifact from the latest successful **Build Cortex Linux app** run in this repository’s GitHub Actions.
5. Copy this `cortex-os` folder and the downloaded `.deb` into the VM. Open a terminal in the folder and run:

   ```bash
   chmod +x install-cortex-os.sh
   ./install-cortex-os.sh ~/Downloads/cortex-desktop_1.0.0_amd64.deb
   ```

6. Restart the VM to see the Cortex OS wallpaper and hostname. Cortex will be in the app menu and on the desktop.

## What the setup changes

- Installs the Linux Cortex app as a desktop window connected to the existing Cortex service
- Adds the Cortex wallpaper and app icon
- Adds a Cortex launcher to the desktop and app menu
- Sets the VM hostname to `cortex-os`
- Applies KDE’s dark color scheme when available

The VM’s full desktop and installer come from Kubuntu. Cortex OS Preview uses the normal Ubuntu software sources and keeps standard system updates.
