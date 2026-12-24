# Release package — Helium 1.0.0

## Release metadata

- **Tag:** `v1.0.0`
- **Display version:** `1.0.0`
- **Android versionCode:** `102`
- **Previous named baseline:** `v0.10.12-beta` (`versionCode 31`)
- **Application ID:** `cloud.terrum.helium`
- **Minimum Android:** API 24 (Android 7.0)
- **Target SDK:** 37

`versionCode` is intentionally `102`, not `100`: an earlier test package labelled `1.0.1` used code `101`. Android requires a higher code for an in-place update. The user-facing version remains `1.0.0` as requested.

## GitHub Release title

`Helium v1.0.0 — First Stable Release`

## GitHub Release description (copy/paste)

```markdown
## Helium 1.0.0 — First Stable Release

The first stable Helium release consolidates the work since `v0.10.12-beta` and brings back the full subscription-server experience in PRO mode.

### Highlights
- Refined MIN/PRO interface with a restrained graphite visual style and connection animations.
- Subscription servers are grouped under their subscription.
- Restored detailed PRO server information and per-server `⋮` action menus.
- Restored ping values, animated ping checks, batch checks, and long-press target selection.
- Leading emoji/flag is extracted from the server name and shown as its flag.
- Configurable ping endpoints: Telegram, YouTube, Discord, Cloudflare, and custom HTTPS targets.
- DNS and HTTP connectivity-check improvements.
- APK updates use Android DownloadManager and system notifications; installation remains user-confirmed.

### Compatibility
- Android 7.0 (API 24) and newer.
- Application ID: `cloud.terrum.helium`.

### Upgrade note
This release uses `versionName` `1.0.0` and Android `versionCode` `102` to support upgrades from the previously tested `1.0.1` package (`versionCode 101`).

### Important
Review the README for build instructions and verify the APK on target devices and networks before broad distribution. The release source archive is not a substitute for device-level QA.
```

## Commit message

### Subject

```text
release: prepare Helium 1.0.0 stable release
```

### Extended commit body

```text
Consolidate changes since v0.10.12-beta into the first stable release.

- restore subscription server details and per-profile action menus
- restore ping values, progress animations and target selection
- extract leading emoji and flag prefixes from profile names
- improve configurable HTTP ping targets and DNS handling
- use DownloadManager for resilient APK downloads
- refresh bilingual README and consolidate release documentation

Set versionName to 1.0.0 and keep versionCode monotonic at 102
for compatibility with previously distributed test builds.
```

## Pre-publish checklist

- [ ] Run Gradle Sync with the required JDK, Android SDK Platform 37, and Gradle 9.5.0.
- [ ] Build both debug and signed release APK/AAB.
- [ ] Install over the previous beta and over the test build with `versionCode 101`.
- [ ] Test VPN connect/disconnect, reboot behavior, notification, and Quick Settings tile.
- [ ] Test subscription import, refresh, collapse/expand, per-server `⋮`, PRO details, and profile deletion.
- [ ] Test ping display, animation, batch checks, long-press target selection, and custom HTTPS targets.
- [ ] Test DNS modes and per-app routing.
- [ ] Test update download with the app closed, download notification, SHA-256 validation (when published), and system installer handoff.
- [ ] Verify supported protocols against real servers and networks.
- [ ] Generate SHA-256 for the release APK and attach it to the GitHub Release.
- [ ] Confirm signing configuration and ensure no keystore, passwords, tokens, or private subscription links are included.

## Verification status of this source package

The ZIP archive is integrity-checked. A Gradle build and real-device QA have not been completed as part of preparing this documentation package. Do not mark the release checklist complete until those checks pass.
