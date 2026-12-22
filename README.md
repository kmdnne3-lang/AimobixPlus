# Aimobix Plus

A professional, modern Android VPN-class app inspired by Aimobix, built with **Kotlin + Jetpack Compose (Material 3) + MVVM**.

## Features (all real, no mock APIs)

### Home
- Large animated connect / disconnect button (central VPN control)
- Live connection status, service status, public IP, rough location (public `ipwho.is` lookup)
- Selected connection method, connection duration, real up/down traffic counters, blocked-request counter

### Services (connection methods)
- **DNS Shield** — a real `VpnService` implementation: routes device DNS into a TUN interface, forwards queries to the chosen upstream DNS, optionally answers ad/tracker domains with NXDOMAIN. Fully local, no account, no third-party SDK.
- Import & encrypted storage of `vless://`, `vmess://`, `trojan://`, `ss://` links and WireGuard configs (real parsers). Tunneling for these protocols requires official cores that are **not bundled** — the UI disables them and states the reason, and offers opening the config in the protocol's official client if installed (honest feature gating per policy).

### Settings (all applied for real)
- DNS presets (Cloudflare, Google, AdGuard, OpenDNS, Shecan, Radar Game) + custom IP
- DNS-based ad/tracker blocking toggle
- Per-app VPN exclusions (real `addDisallowedApplication`)
- Notification preferences, per-app language (fa/en/system), dark/light/system theme, accent colors

### Profile
- Account info, app version, about, terms of use, privacy policy, project link

### Logs
- Connection events, errors, statuses; clear and export (via system file picker). No sensitive data is ever logged.

## Privacy & security
- Imported configs and secrets stored with `EncryptedSharedPreferences` (AES-256)
- No data sent to anonymous servers; only DNS to the resolver you choose + a public IP lookup
- Logs contain no credentials or payloads and never leave the device unless exported
- Standard `VpnService` usage for lawful DNS protection only

## Build
```bash
./gradlew assembleDebug
```
APK output: `app/build/outputs/apk/debug/app-debug.apk` (also attached to the GitHub Release).
