# Event

A personal Android event counter. Each tap records one timestamped occurrence. Events and occurrence history are stored locally in SQLite; a JSON backup can be exported and imported to move data between devices.

## Build

Open this folder in Android Studio and run the `app` configuration, or build a debug APK with `gradlew :app:assembleDebug`.

## Branch and repository model

- `origin` — GitHub `NickHu777/event`: primary source repository and international-facing distribution. Releases are published here with the APK attached for manual download.
- `gitee` — Gitee `doggy-original-licensing/event`: domestic mirror with identical code; its `main` branch is the **only in-app update source** (`updates/update.json` raw manifest + APK attached to Gitee Release `vX.Y`).
- `main` — stable released code. Both remotes must have the same release commit and `vX.Y` tag; Gitee `main` also holds the update manifest.
- `dev` — active development branch. Work lands here first and is merged into `main` on release.

Every release must exist on **both** GitHub and Gitee: same tag and source, with the APK attached to both GitHub Release and Gitee Release (asset URL `https://gitee.com/doggy-original-licensing/event/releases/download/v<version>/event-<version>.apk`). Large APKs are not served from Gitee Raw (raw files over ~1 MB require login); only the small `updates/update.json` lives in the repository. The app updates itself from Gitee only. See `.agents/skills/event-release/SKILL.md` for the full release checklist.

## Package an update on Windows

From PowerShell in the repository folder, run:

```powershell
.\scripts\package-update.ps1 -VersionName "0.4" -Changelog "Describe the update"
```

The script increments `versionCode` (when the version name changes), sets `versionName`, builds a debug APK signed with the local Android debug key, copies it to `dist/event-<version>.apk`, calculates its SHA-256, and writes `updates/update.json` (plus a draft copy at `dist/update.json`) with `apkUrl` pointing to the Gitee Release asset URL for tag `v<version>`. It does not push or publish anything.

## In-app updates (Gitee only)

The app reads `updates/update.json` only from Gitee:
`https://gitee.com/doggy-original-licensing/event/raw/main/updates/update.json`
It downloads the APK from the manifest's `apkUrl` (Gitee Release attachment; optional `apkMirrors` are tried after it), verifies its SHA-256, and opens Android's package installer. The manifest Raw URL may redirect to `raw.giteeusercontent.com` and the Release asset URL redirects through `attach_files/.../download/...` to Foruda; the app follows those redirects. Both repositories must stay public so no login is needed.

GitHub Releases are still required for international users and archive history, but the app does not use GitHub for updates. Keep the signing key backed up and unchanged so Android can install updates over the current app. `.keystore` and `.jks` files are ignored by Git. Event data remains on the phone and is not uploaded.

## Signing

Both debug and release builds are signed with the project-local keystore `signing/event-debug.keystore` (ignored by Git; store password `android`, key alias `androiddebugkey`). Certificate SHA-256: `0C:59:80:27:04:5A:36:01:18:0F:51:5D:9E:3D:56:FB:E4:82:64:97:E9:C5:BB:F3:67:05:05:1D:CE:78:A4:FD`.

Back up `signing/event-debug.keystore` together with the release notes. Never let Android Studio regenerate the debug keystore and never replace this file: an APK with a different signature can only be installed after uninstalling the old app. Releases before v0.4 were signed with an older, lost debug key from October; users on v1.x must export a backup in the old app, uninstall it, install v0.4, then import the backup once. From v0.4 onward the stable key above is used.

## Update push

Update push is always on. Event checks the feed on every launch (showing the update dialog immediately when a newer `versionCode` is found) and schedules a background check every 12 hours. When `updates/update.json` advertises a newer version, the app also posts a notification under the “更新推送” channel; tapping it opens the same update dialog. Android 13+ asks for notification permission on first launch.

## Data migration

In **Settings**, export a JSON backup on the old phone, transfer it to the new phone, and import it there. Import merges by stable IDs, so importing the same backup again does not duplicate records.
