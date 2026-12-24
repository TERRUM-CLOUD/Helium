# Helium — Changelog

All notable changes are documented here. The first public stable release consolidates the work since `v0.10.12-beta`.

## [1.0.0] — 2026-12-24

### Highlights
- First stable `1.0.0` release line after `v0.10.12-beta`.
- Refined MIN/PRO experience with a restrained graphite/neumorphic visual language and animated connection feedback.
- Restored full subscription-server management and diagnostics in PRO.

### Profiles and subscriptions
- Subscription servers are displayed inside their parent subscription; collapsing a subscription hides its server list.
- Restored detailed per-server PRO information: protocol, transport, security, endpoint, encryption, TLS/Reality, Flow, SNI, fingerprint, and DNS where available.
- Restored an independent `⋮` action menu for each subscription server so it does not toggle the subscription card.
- Restored per-server ping values, in-progress animation, and long-press target selection.
- A leading emoji or regional flag in a profile name is extracted as the visual flag and removed from the visible name.

### Connection and diagnostics
- Disconnected main-screen status prompts the user to tap to connect.
- Ping control is available beside the connection status and supports target selection by long press.
- Added configurable HTTPS probe targets with Telegram, YouTube, Discord, and Cloudflare presets plus custom endpoints.
- Added batch ping target selection.
- Kept the MIN/PRO selector anchored to the main page rather than allowing it to overlay adjacent swipe pages.

### Network, DNS, and subscriptions
- HTTP connectivity checks support the configured request method and selected probe source where available.
- DNS configuration can use subscription-provided parameters and built-in/custom resolver choices.
- Improved VMess/profile parsing and emoji/flag handling for server names.

### Updater and Android integration
- APK downloads use Android DownloadManager so downloads can continue when the app process is closed, with system download notifications.
- Download validation checks expected size and SHA-256 when release metadata provides them; installation is handed to Android's package installer.
- Retained VPN foreground notification and Quick Settings tile integration.

### Compatibility and release notes
- Application ID: `cloud.terrum.helium`.
- `versionName`: `1.0.0`.
- `versionCode`: `102` (monotonically increased to allow upgrades from the previously distributed/tested `1.0.1` build with code `101`).
- Minimum Android version: Android 7.0 (API 24); target SDK: 37.
- Build and device validation must be completed by the release operator before publishing. This source package has not been certified across all devices or networks.

## Previous baseline

The previous named beta baseline was `v0.10.12-beta` (`versionCode 31`). Intermediate beta iterations and fixes are consolidated into this stable release entry; their individual draft changelog files are not retained in the root documentation.
