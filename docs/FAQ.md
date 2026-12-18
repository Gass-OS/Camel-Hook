# ❓ FAQ

← [Back to README](../README.md)

### Is Camel Hook free?
Yes. The app is free to download from the Releases page.

### Why is the APK so big (about 500 MB)?
It bundles a full Linux system base, Wine engines and GPU libraries so that setup is easy.

### Does it need root?
No. Camel Hook runs as a normal Android app.

### Which phones work best?
ARM64 Android devices, with Adreno GPUs as the main target for hardware acceleration.

### An app shows a black screen. What can I do?
Try another engine (Hangover, Wine glibc or Wine bionic) for the same app. Wine bionic is experimental, so black screens there are expected for some titles.

### A game is slow.
Check that GPU acceleration is active, close other apps and let the phone cool down. Software rendering is much slower than the GPU path.

### Can I run Steam?
Use the **Wine glibc** engine, which is prepared for the Steam client.

### Where are my files?
Android storage can be reached from Linux and Wine once you have granted the storage permission.

### Does every Windows game work?
No. Compatibility depends on the game, the engine and your device.

### I updated and my Linux data is gone.
This can happen if Android forces an uninstall because of a different signature. Back up important files before updating.

### How do I report a bug?
Open an [issue](https://github.com/Gass-OS/Camel-Hook/issues) with your device model, Android version, engine and the app you tried to run.
