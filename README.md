# SHUNYX OS

**"CONTROL YOUR DIGITAL WORLD."**

SHUNYX OS (`com.shunyx.os`) is a native Android, cyber-themed, command-driven launcher, system telemetry HUD, and app-level security environment built with Kotlin and Jetpack Compose.

## Features
- **Cyber Core Dashboard**: Lifecycle-aware digital clock, real Battery, Network/IP, Wi-Fi, Device, Memory, and Storage cards, plus Imported Apps quick launch.
- **Terminal Command Engine**: Controlled local command parser (zero OS shell execution) supporting `help`, `status`, `apps`, `import`, `launch`/`open`, `lock`/`unlock`, `remove`, `pin`, `alias`, `hud`, `control`, `brightness`, `volume`, `flashlight`, `dnd`, `airplane`, `security`, `recovery`, `perf`, and `audit`.
- **Apps Manager & Custom Aliases**: `PackageManager` launchable app discovery, single & bulk (`import all apps`) importing, custom aliases (`wa`, `insta`), and external-uninstall detection.
- **App-Level Security Engine**: `AndroidKeyStore` AES-256-GCM vault + `PBKDF2WithHmacSHA256` per-app PINs, Master Security PIN, monotonic `SessionManager`, progressive brute-force cooldowns, `IntegrityCheckManager`, `PermissionAuditManager`, sanitized local event logs, and `Recovery Center` + Safe Mode.
- **Cyber HUD, Control Center & Notifications**: Live system monitor, hardware Flashlight, Media Volume, Brightness (`WRITE_SETTINGS` vs window-only), DND, OEM-safe Android Settings panels, and optional `NotificationListenerService` stream.
- **Battery & Performance**: `OFF`/`LOW`/`ACTIVE` Matrix power modes, SHUNYX Battery Saver Profile, zero permanent background services, and bounded history/event logs.

## Tech Stack
- Kotlin, Jetpack Compose, Material 3, MVVM, Coroutines & StateFlow, Navigation Compose, DataStore Preferences, Android Keystore, PackageManager, ConnectivityManager, CameraManager.

## Requirements & Compatibility
- **Minimum SDK**: Android 8.0 (API 26)
- **Target / Compile SDK**: Android 16 (API 36)
- **Build Tools**: JDK 17/21, Gradle 9.5.1, AGP 9.2.1

## Build & Installation
See [BUILD_GUIDE.md](BUILD_GUIDE.md) for SDK setup, debug/release build commands, and production signing instructions.

## Documentation
- [BUILD_GUIDE.md](BUILD_GUIDE.md) — Environment, Gradle commands, and signing
- [SECURITY_ARCHITECTURE.md](SECURITY_ARCHITECTURE.md) — Threat model, auth levels, cryptography, and Device Owner feasibility
- [TESTING_REPORT.md](TESTING_REPORT.md) — Verified unit tests, static audits, and unverified Android SDK targets
- [RELEASE_NOTES.md](RELEASE_NOTES.md) — Version `1.0.0` summary and known limitations

## Current Status & Limitations
- Pure-Kotlin domain, command, security, session, integrity, and app-management logic has **31/31 unit tests passing**.
- **Not yet built on this host**: Android SDK Platform 36 is not installed on the current machine, so `:app:assembleDebug`, `:app:assembleRelease`, `:app:lintDebug`, and on-device QA must be run on a machine with Android SDK installed.
- SHUNYX PIN protection secures launches initiated inside SHUNYX and does not block external Android entry points without Device Owner provisioning.
