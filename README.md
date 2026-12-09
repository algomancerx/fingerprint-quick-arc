# Fingerprint Quick-Arc

Open-source Android LSPosed module for devices with **under-display (optical or ultrasonic) fingerprint sensors**, bringing **Xiaomi's (MIUI / HyperOS) fingerprint unlock quick-shortcut gesture** to AOSP and other Android ROMs.

When you unlock your phone and keep your thumb pressed on the scanner for an extra beat (~350 ms), a blurred Material 3 Expressive overlay and a radial arc of 2–5 shortcuts appear directly above your thumb. Slide toward an icon and release to launch an app, direct app shortcut, or built-in quick action.

## Features

- **Material 3 Expressive UI & Overlay:** Spring-based arc animations, dynamic shape morphing, and Material You dynamic colors.
- **Two-Tick Haptics:** Soft tick when the hold threshold is met, and a crisp confirmation tick when snapping onto a slot.
- **3 Shortcut Categories:** Installed Apps, Direct App Shortcuts (`LauncherApps`), and Built-In Quick Actions (Web Search, Flashlight, Silent / Ringer Toggle).
- **Live Practice Pad:** Built into the companion app using the exact same `GestureEngine` and `ArcOverlayCanvas` as SystemUI.
- **Auto-Safe Mode:** 2-strike anti-bootloop guard automatically bypasses hooks if SystemUI crashes twice before stabilizing for 15 seconds.
- **ROM Adapter Layer:** Clean `RomHookAdapter` interface with AOSP/Pixel Android 13–15+ support out of the box. See [docs/ADDING_ROM_ADAPTER.md](docs/ADDING_ROM_ADAPTER.md).

## Requirements

- Android 13 (API 33) or higher
- Under-display fingerprint sensor
- Root + LSPosed

## License

Licensed under the [GNU General Public License v3.0](LICENSE).
