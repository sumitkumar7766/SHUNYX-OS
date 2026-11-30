# SHUNYX OS — Release Notes (`v1.0.0`)

## Version Information
- **Version Name**: `1.0.0`
- **Version Code**: `1`
- **Package / Application ID**: `com.shunyx.os`
- **Min SDK**: 26 (Android 8.0) | **Target / Compile SDK**: 36

## Highlights (Phases 1–5)
- **Cyber Core UI**: Pure dark (`#050705`) & neon green (`#00FF41`) Jetpack Compose interface with monospace typography, lifecycle-gated Matrix canvas (`OFF` / `LOW` / `ACTIVE`), and SHUNYX Battery Saver Profile.
- **Command-Driven Launcher**: Local non-shell `CommandEngine` supporting system telemetry, app discovery/import (`import <app>`, `import all apps`), custom command aliases, hardware/system controls, and navigation.
- **App-Level Security Engine**: AndroidKeyStore AES-256-GCM encrypted credential vault with PBKDF2-HMAC-SHA256 per-app PINs, Master Security PIN, progressive brute-force cooldowns, monotonic `SessionManager`, `IntegrityCheckManager`, `PermissionAuditManager`, sanitized local `SecurityEvent` logs, and `Recovery Center` + Safe Mode.
- **Cyber HUD & Control Center**: Real-time Battery, Network/IP, Memory, Storage, and Device HUD; Control Center with Wi-Fi/Bluetooth/Airplane/Battery Saver system panels, Flashlight toggle, Brightness (`WRITE_SETTINGS` vs window-only), Media Volume, DND, and optional `NotificationListenerService` stream.

## Known Limitations
- As a standard user-space Android launcher, SHUNYX PIN gates protect launches initiated inside SHUNYX; they do not block launching apps via other launchers, Android Settings, Recents, or deep links.
- Direct Wi-Fi/Airplane/Bluetooth toggling is restricted by modern Android OS versions; SHUNYX opens the native Android settings/panel with OEM fallbacks.
- Build and on-device QA require installing Android SDK Platform 36 (unavailable on the authoring host).
