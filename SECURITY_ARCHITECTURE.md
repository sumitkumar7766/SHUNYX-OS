# SHUNYX OS — Security Architecture (Phase 4)

## 1. Threat Model

### Threats SHUNYX Defends Against
- Unauthorized launching of protected applications **through the SHUNYX launcher or Terminal**.
- Unauthorized modification of SHUNYX security policies, Master PIN, or protected app configurations.
- Plaintext PIN exposure in DataStore preferences, terminal history, saved UI state, or logs.
- Brute-force PIN guessing via progressive cooldowns and rapid-submission rate limiting.
- Stale or permanent Master PIN sessions across backgrounding or process restarts.
- Silent security bypass if the encrypted security vault is corrupted or has an unsupported version.
- Command injection or OS shell execution (`Runtime.exec()` / `ProcessBuilder` are never used).

### Threats Outside Scope (Ordinary Android App Limitations)
- As a standard user-space Android launcher, SHUNYX **cannot** prevent launching apps via another launcher, Android Settings, Recents, notifications, or external deep links.
- SHUNYX does not protect against root access, physical hardware extraction, or an active Device Owner / MDM profile.

---

## 2. Authentication Levels
- **Level 0 — Public**: Viewing Home dashboard, Cyber HUD, non-sensitive telemetry, and public navigation.
- **Level 1 — App PIN**: Launching a protected app through SHUNYX (`LaunchAppUseCase` -> `CyberPinGateDialog`).
- **Level 2 — Master PIN**: Disabling app protection, removing protected apps from SHUNYX, resetting app PINs, clearing security event logs, and clearing managed app lists.
- **Level 3 — Fresh Master Auth**: Changing Master PIN and critical security actions where cached sessions are ignored (`SessionManager.canSatisfyMasterAuth(requireFresh = true)`).

---

## 3. Credential Storage & PIN Hashing
- **Algorithm**: `PBKDF2WithHmacSHA256`, `120,000` iterations, `256`-bit derived key, unique `16`-byte `SecureRandom` salt per credential, verified with constant-time `MessageDigest.isEqual`.
- **Vault Encryption**: Verification hashes, salts, and lockout metadata are serialized in `shunyx_security_vault.enc` inside app-private `filesDir` and encrypted with an `AndroidKeyStore` AES-256-GCM key (`shunyx_vault_master_key`).
- **Backup Exclusion**: `android:allowBackup="false"` in `AndroidManifest.xml` prevents cloud/ADB backup of credentials and preferences.
- **Integrity Validation**: `IntegrityCheckManager` validates vault version, Base64 salt/hash integrity, iteration floor, and cross-checks protected `ManagedApp` entries against stored credentials. Corrupted vaults enter `CORRUPTED_VAULT` rather than silently resetting security.

---

## 4. Lockout, Session & Recovery Policy
- **Brute-Force Lockout**: 5 consecutive failed attempts trigger a 30-second cooldown, doubling progressively up to 900 seconds. Remaining lockout duration is clamped against `maxCooldownSeconds` to prevent permanent lockout on backwards wall-clock changes.
- **Session Management**: `SessionManager` uses monotonic elapsed time (`System.nanoTime()`), clears sessions when backgrounded (`lockOnBackground`), and never stores PINs in memory.
- **Recovery & Emergency Access**:
  - App PINs can be reset or removed via Master PIN authentication.
  - Forgotten Master PINs or damaged vaults can be reset in **Recovery Center** (`performSecurityRecoveryReset`) after explicit confirmation, preserving the imported app list and aliases.
  - **Safe Mode** disables Matrix animations and immersive mode without bypassing app PIN gates.

---

## 5. Device Owner / Kiosk Feasibility
- Evaluated via `DeviceOwnerFeasibilityEvaluator` using `DevicePolicyManager.isDeviceOwnerApp(...)`.
- Standard installations are **not** Device Owner. Full Lock Task Mode / system-wide app blocking requires explicit enterprise/ADB provisioning (`dpm set-device-owner`) on an unprovisioned device with user consent.

---

## 6. Battery & Performance Optimization
- Zero permanent background services, zero wake locks, zero continuous polling.
- Event-driven OS callbacks (`ACTION_BATTERY_CHANGED`, `ConnectivityManager.NetworkCallback`, `CameraManager.TorchCallback`) auto-unregister when UI is unsubscribed (`WhileSubscribed(5_000L)`).
- Matrix background supports `OFF`, `LOW` (default), and `ACTIVE` power modes, pauses on `ON_STOP`, and disables automatically in `SHUNYX Battery Saver Profile` or OS reduced-motion mode.
- Bounded in-memory/persisted collections: Terminal (`150` entries), Security Events (`100` entries), Notifications (`50` items), App Icon `LruCache` (`128` entries).

---

## 7. Permissions Used
- `ACCESS_NETWORK_STATE` (connectivity & local IP)
- `ACCESS_WIFI_STATE` (Wi-Fi enabled state, no GPS/location)
- `BLUETOOTH` (API <= 30) / `BLUETOOTH_CONNECT` (API 31+ Bluetooth adapter state)
- `WRITE_SETTINGS` (optional, system-wide brightness slider)
- `ACCESS_NOTIFICATION_POLICY` (optional, Do Not Disturb toggle)
- `BIND_NOTIFICATION_LISTENER_SERVICE` (optional user-enabled Notification Center stream)
