# ⚙️ Engines

← [Back to README](../README.md)

Camel Hook includes several ways to run Windows software. They have different strengths, so try another one if an app does not behave.

## Overview

| Engine | Runs on | Best for | Status |
|---|---|---|---|
| **Wine Hangover** | Inside the Debian 13 container | General Windows apps and games | ✅ Stable |
| **Wine glibc** | glibc environment | Games and the **Steam client** | ✅ Ready |
| **Wine bionic** | Android-native (bionic) | Best performance potential | 🧪 Experimental |

## 🍷 Wine Hangover

Wine with x86 emulation for ARM64, installed inside the Debian system. It is the most compatible choice for everyday Windows programs.

**Use it when:** you want to run an installer, a utility or a game without special setup.

## 🎮 Wine glibc

A Wine build for the glibc environment, prepared to run the **Steam client**.

**Use it when:** you want to log in to Steam and run your library.

## 🧪 Wine bionic (experimental)

A Wine build that runs natively on Android's bionic libc, with its own display server. It can reach better performance, but it is still being tuned.

**Use it when:** you want to test the newest rendering path and accept that some apps may show a black screen or crash.

> Please report what works and what does not, with your device model and the app name.

## Choosing quickly

- Windows app or utility → **Hangover**
- Steam or a game that works on glibc → **Wine glibc**
- You like experimenting → **Wine bionic**

## Graphics acceleration

Camel Hook uses a hardware GPU path when available (Adreno devices are the main target), and falls back to software rendering if the GPU path cannot start. Software rendering works but is much slower, so 3D games may need acceleration to be playable.

## Tips

- Close other heavy apps before launching a game.
- Keep your phone cool; sustained 3D load heats the device.
- If one engine shows a black screen, try another engine for the same app.
- Put your Windows programs in a folder you can reach from Wine, such as your Downloads folder, so you can find them easily.
