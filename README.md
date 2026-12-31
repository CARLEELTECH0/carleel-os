# THE CARLEEL OS

> **An agent-first Operating System for the physical world.**  
> Built by transforming a Samsung Galaxy S7 Edge (`SM-G935F`) + an embedded `ESP32-S3` co-processor + a `1S2P 18650` power core into a handheld hardware OS.

## Vision

Normal smartphone OSes were designed for human fingers tapping glass icons. **THE CARLEEL OS** is built around three core ideas:

1. **Apps Leave the Screen and Become Physical Hardware**  
   Plug any bare microcontroller (`ESP32`, `ESP32-S3`, `STM32`, `RP2040`) into the USB-OTG port, pick a Hardware App from the **Carleel Store**, flash it directly from the handheld (Zephyr DeviceTree portability model), and control it immediately—no laptop required.
2. **Pluggable AI Brain Hub with Explicit Physical Safety (`needs`)**  
   Swap between **Claude Code**, **Antigravity / Gemini**, **OpenCode**, or local edge LLMs. Every physical capability (`CAMERA_CV`, `SERIAL_READ`, `USB_FLASH`, `ROBOT_ACTUATE`, `HIGH_POWER_RELAY`) is explicitly declared and policy-gated (`ALLOW` / `ASK` / `LOCKED`) plus backed by a physical 5V Kill Switch.
3. **Familiar First-Try Mobile UX**  
   Boots through a 3-stage AMOLED startup sequence straight into a clean, smartphone-familiar Home Screen with live connected devices & robots up top and native single-purpose OS apps (`Devices`, `Store`, `Vision`, `AI Hub`, `Flasher`, `Serial`, `S3 Lab`, `Settings`).

## v0.1.0 — Day 1 Release (New Year 2027 Edition)

- Pure `#000000` AMOLED-black Android Launcher (`minSdk 24`, Android 8.0+ / `SM-G935F` ready)
- 3-stage unskippable boot sequence (`THE / CARLEEL / OS` + Linux service log → `CARLEEL` → New Year 2027 welcome)
- Real live **12MP rear camera** in the **Vision** app with HUD overlay
- Real native **battery % & voltage telemetry**, **Android USB-OTG chip detection**, and haptic feedback
- 100% self-contained & offline

### Install on Android (S7 Edge / Android 7.0+)

1. Download **`THE_CARLEEL_OS.apk`** from [Releases](https://github.com/CARLEELTECH0/carleel-os/releases).
2. Enable **Install unknown apps** if prompted and install.
3. Open **THE CARLEEL OS** (or set it as your **Default Home App** in Android Settings).

## Building from Source

Requires Android SDK Build-Tools 35 and JDK 11+:

```bash
./build.sh
```

## License

MIT
