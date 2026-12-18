# 🛠️ Build from source

← [Back to README](../README.md)

## Requirements

- JDK 21
- Android SDK and Gradle (the project builds with Gradle, including directly inside **Termux**)
- About 5 GB of free space for the build output

## 1. Clone

```bash
git clone https://github.com/Gass-OS/Camel-Hook.git
cd Camel-Hook
```

## 2. Add the large library

`libLLVM.so` is too big for the Git repository, so it is published in the Releases page.

1. Download `libLLVM.so` from the [latest release](https://github.com/Gass-OS/Camel-Hook/releases/latest).
2. Put it here:

```
app/src/main/assets/wine_libs/libLLVM.so
```

## 3. Build

```bash
./gradlew assembleDebug
```

The APK is created at:

```
app/build/outputs/apk/debug/app-debug.apk
```

## Building in Termux

Termux needs its own AAPT2. Put the override in your **user** Gradle file so the project stays portable:

```
~/.gradle/gradle.properties
```

## Project layout

| Folder | Purpose |
|---|---|
| `app/` | Main Android app (launcher, engines, UI) |
| `winehub/` | Wine bionic display and engine module |
| `gpu-libs/` | GPU acceleration libraries |
| `assets/` | README images |
| `docs/` | Documentation |

## Signing

Never commit your keystore (`*.jks`, `*.keystore`). They are ignored by `.gitignore`.
