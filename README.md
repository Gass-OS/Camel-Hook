<div align="center">

<img src="assets/banner.svg" alt="Camel Hook — Linux, Wine and Games in one APK" width="100%"/>

<br/>

[![Release](https://img.shields.io/github/v/release/Gass-OS/Camel-Hook?style=for-the-badge&color=e0c068&labelColor=0d1220&logo=github&logoColor=e0c068)](https://github.com/Gass-OS/Camel-Hook/releases)
[![Platform](https://img.shields.io/badge/Android-ARM64-e0c068?style=for-the-badge&labelColor=0d1220&logo=android&logoColor=e0c068)](#requirements)
[![Debian](https://img.shields.io/badge/Debian-13%20Trixie-e0c068?style=for-the-badge&labelColor=0d1220&logo=debian&logoColor=e0c068)](docs/ENGINES.md)
[![Wine](https://img.shields.io/badge/Wine-Hangover-e0c068?style=for-the-badge&labelColor=0d1220&logo=wine&logoColor=e0c068)](docs/ENGINES.md)
[![Stars](https://img.shields.io/github/stars/Gass-OS/Camel-Hook?style=for-the-badge&color=e0c068&labelColor=0d1220&logo=starship&logoColor=e0c068)](https://github.com/Gass-OS/Camel-Hook/stargazers)

### A full Linux desktop and a Windows compatibility layer, running natively on your Android phone.

[**🌐 Official Website**](https://gass-os.github.io/Camel-Hook/) &nbsp;•&nbsp;
[**⬇️ Download**](https://github.com/Gass-OS/Camel-Hook/releases/latest) &nbsp;•&nbsp;
[**📖 Install guide**](docs/INSTALL.md) &nbsp;•&nbsp;
[**⚙️ Engines**](docs/ENGINES.md) &nbsp;•&nbsp;
[**🛠️ Build**](docs/BUILD.md) &nbsp;•&nbsp;
[**❓ FAQ**](docs/FAQ.md)

</div>

---

## ✨ What is Camel Hook?

**Camel Hook™ OS** is an Android app that turns your phone into a pocket workstation. It runs a complete **Debian 13 (Trixie)** Linux distribution with **hardware-accelerated graphics**, and ships with **Wine Hangover** so you can launch Windows software and games, all from one polished launcher.

No PC, no dual boot. Install the APK, tap a tile, and go.

<div align="center">
<img src="assets/screenshot-home.jpg" alt="Camel Hook home screen" width="320"/>
</div>

---

## 🚀 Features

| | Feature | Description |
|---|---|---|
| 🐧 | **Linux Distro Desktop** | Full Debian 13 Trixie desktop environment with GPU acceleration. |
| 💻 | **Linux Terminal Shell** | A real shell inside the Linux container: `apt`, scripts, dev tools. |
| 🧩 | **GUI Tools Installer** | One-tap installer with **50+ desktop apps**. |
| 🍷 | **Wine Hangover** | Run Windows `.exe` software and games on ARM64. |
| ⚙️ | **Wine Config (glibc / bionic)** | Choose and configure the Wine engine that fits your game. |
| 🎮 | **Steam client (glibc engine)** | Wine glibc engine prepared for the Steam client. |
| 🕹️ | **Camel Hook Games** | A built-in collection of **7 games**. |
| 🎵 | **Music Player (MP3)** | Local MP3 player built into the launcher. |
| 📺 | **Streaming & Live TV** | Watch live TV and streams without leaving the app. |
| 📻 | **Radio** | Listen to online radio stations. |
| 🛠️ | **Linux Container Config** | Manage and tune your Linux container. |
| 🎛️ | **Settings & Config** | Central place for all options. |

---

## 🧠 Engines

Camel Hook gives you three ways to run Windows software. Pick the one that works best for each app.

| Engine | Best for | Status |
|---|---|---|
| **Wine Hangover** (inside Debian) | General Windows apps and games | ✅ Stable |
| **Wine glibc** | Games and the **Steam client** | ✅ Ready |
| **Wine bionic** | Native Android-side rendering, best performance potential | 🧪 **Experimental** |

> Details, tips and troubleshooting are in [`docs/ENGINES.md`](docs/ENGINES.md).

---

## 📲 Quick start

1. **Download** the latest APK from the [Releases page](https://github.com/Gass-OS/Camel-Hook/releases/latest).
2. **Install** it (allow *Install unknown apps* for your browser or file manager if Android asks).
3. **Open Camel Hook**, wait for the first-launch setup to finish, then tap **Linux Distro Desktop** or **Wine Config**.

Full walkthrough with screenshots: [`docs/INSTALL.md`](docs/INSTALL.md).

---

## 📋 Requirements

- Android device with an **ARM64 (arm64-v8a)** processor
- A **GPU supported by the acceleration layer** (Adreno devices are the main target)
- **Several GB of free storage**: the APK itself is about **500 MB**, and the Linux system and Wine files are set up on first launch
- A stable internet connection for the first-launch setup

---

## 🗂️ Documentation

| Guide | What's inside |
|---|---|
| [Install guide](docs/INSTALL.md) | Installing the APK and first launch |
| [Engines](docs/ENGINES.md) | Hangover vs Wine glibc vs Wine bionic |
| [Build from source](docs/BUILD.md) | Compile the APK yourself (Termux or PC) |
| [FAQ](docs/FAQ.md) | Common questions and fixes |

---

## 🗺️ Roadmap

- [x] Debian 13 Trixie desktop with GPU acceleration
- [x] Wine Hangover integration
- [x] Wine glibc engine with Steam client
- [x] Radio, Live TV, Music Player and built-in games
- [ ] Wine bionic: move from *experimental* to stable
- [ ] More one-tap apps in the GUI Tools Installer
- [ ] Per-game profiles

---

## 🙏 Credits

Camel Hook stands on the shoulders of great open-source projects:
**Debian**, **Wine** and **Hangover**, **Mesa** (Freedreno / Turnip), **DXVK**, **Termux:X11** and **Winlator**.
Thank you to all their maintainers and contributors.

---

## ⚠️ Disclaimer

Camel Hook is an independent project. It is **not affiliated with** Microsoft, Valve, Google or the Wine project.
Windows application and game compatibility varies; some titles may not run or may run slowly.
You are responsible for owning a valid license for any software you run.

---

## 🤝 Contributing

Issues and pull requests are welcome. When reporting a bug, please include your **device model**, **Android version**, the **engine** you used, and the **app you tried to run**.

---

## 📄 License

The license for the original Camel Hook code will be added in a `LICENSE` file. Third-party components keep their own licenses.

<div align="center">

<sub>Made with ❤️ in Tunisia 🇹🇳 by <b>Aymen Gharsalli</b></sub>

</div>
