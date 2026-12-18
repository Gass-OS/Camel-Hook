# 📲 Install guide

← [Back to README](../README.md)

## Before you start

- ARM64 Android device (see [Requirements](../README.md#-requirements))
- Several GB of free storage (the APK is about 500 MB)
- Internet connection for the first-launch setup

## 1. Download

Get the latest APK from the [Releases page](https://github.com/Gass-OS/Camel-Hook/releases/latest).
Download the file named `Camel-Hook-vX.Y.apk`.

## 2. Install

1. Open the downloaded APK.
2. If Android blocks it, open **Settings** and allow **Install unknown apps** for the app you used to download it (browser or file manager).
3. Tap **Install**.

> The release APK is currently a **debug build**. Android may show a warning, which is normal for apps installed outside the Play Store.

## 3. First launch

1. Open **Camel Hook**.
2. Accept the permissions the app asks for (storage access is used to reach your files from Linux and Wine).
3. Wait for the first-launch setup to finish. The Linux system is prepared on first run, so keep the app open and stay on Wi-Fi.
4. When the status bar at the bottom shows **STATUS: READY — LINUX & WINE ENGINES**, you are good to go.

## 4. Your first steps

| I want to... | Tap |
|---|---|
| Use a Linux desktop | **Linux Distro Desktop** |
| Type Linux commands | **Linux Terminal Shell** |
| Install apps like a browser or editor | **GUI Tools Installer** |
| Run a Windows program | **Wine Config (glibc/bionic)**, pick an engine, then launch your `.exe` |
| Play something quick | **Camel Hook Games** |

> **Tip:** long-press a tile for extra options (the header shows *LONG-PRESS ANY*).

## Updating

Install the new APK over the old one. If Android refuses because of a different signature, uninstall the old version first. Your Linux data stored inside the app will be removed in that case, so copy important files out first.

## Uninstalling

Uninstall like any Android app. This deletes the Linux system and Wine files stored by Camel Hook.
