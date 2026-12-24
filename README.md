# Event

A personal Android event counter. Each tap records one timestamped occurrence. Events and occurrence history are stored locally in SQLite; a JSON backup can be exported and imported to move data between devices.

## Build

Open this folder in Android Studio and run the `app` configuration, or build a debug APK with `gradlew :app:assembleDebug`.

## Branch and repository model

- `origin` — GitHub `NickHu777/event`: primary source repository and international-facing distribution. Releases are published here with the APK attached for manual download.
- `gitee` — Gitee `doggy-original-licensing/event`: domestic mirror with identical code; its `main` branch is the **only in-app update source** (`updates/update.json` and `updates/event-<version>.apk` raw links).
- `main` — stable released code. Both remotes must have the same release commit and `vX.Y` tag; Gitee `main` also holds the update manifest and APK used by the app.
- `dev` — active development branch. Work lands here first and is merged into `main` on release.

Every release must exist on **both** GitHub and Gitee: GitHub Release (tag + APK asset) and Gitee `updates/` (manifest + APK raw files). The app updates itself from Gitee only. See `.agents/skills/event-release/SKILL.md` for the full release checklist.

## Package an update on Windows

From PowerShell in the repository folder, run:

```powershell
.\scripts\package-update.ps1 -VersionName "0.4" -Changelog "Describe the update"
```

The script increments `versionCode` (when the version name changes), sets `versionName`, builds a debug APK signed with the local Android debug key, copies it to both `dist/event-<version>.apk` and `updates/event-<version>.apk`, calculates its SHA-256, and writes `updates/update.json` (plus a draft copy at `dist/update.json`) with `apkUrl` pointing to the Gitee Raw APK URL. It does not push or publish anything.

## In-app updates (Gitee only)

The app reads `updates/update.json` only from Gitee:
`https://gitee.com/doggy-original-licensing/event/raw/main/updates/update.json`
It downloads the APK from the manifest's `apkUrl` (Gitee Raw; optional `apkMirrors` are tried after it), verifies its SHA-256, and opens Android's package installer. Gitee Raw may redirect to `raw.giteeusercontent.com`; the app follows that redirect. The repository must stay public so no login is needed.

GitHub Releases are still required for international users and archive history, but the app does not use GitHub for updates. Keep the signing key backed up and unchanged so Android can install updates over the current app. `.keystore` and `.jks` files are ignored by Git. Event data remains on the phone and is not uploaded.

## Update push

Update push is always on. Event checks the feed on every launch (showing the update dialog immediately when a newer `versionCode` is found) and schedules a background check every 12 hours. When `updates/update.json` advertises a newer version, the app also posts a notification under the “更新推送” channel; tapping it opens the same update dialog. Android 13+ asks for notification permission on first launch.

## Data migration

In **Settings**, export a JSON backup on the old phone, transfer it to the new phone, and import it there. Import merges by stable IDs, so importing the same backup again does not duplicate records.
