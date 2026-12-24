# Event

A personal Android event counter. Each tap records one timestamped occurrence. Events and occurrence history are stored locally in SQLite; a JSON backup can be exported and imported to move data between devices.

## Build

Open this folder in Android Studio and run the `app` configuration, or build a debug APK with `gradlew :app:assembleDebug`.

## Package a manual update on Windows

From PowerShell in the repository folder, run:

```powershell
.\scripts\package-update.ps1 -VersionName "1.1" -Changelog "Describe the update"
```

The script increments `versionCode`, sets `versionName`, builds a debug APK with the local Android debug signing key, copies it to `dist/`, calculates its SHA-256, and writes a draft manifest to `dist/update.json`. It does not upload or publish anything.

## GitHub in-app updates

The app reads `updates/update.json` from the public `main` branch at `raw.githubusercontent.com`, downloads the APK from a GitHub Release, verifies its SHA-256, and then opens Android's package installer. The repository must be public so the app can download updates without a GitHub login.

When publishing an update:

1. Run the local packaging script above.
2. Create a public GitHub Release with a tag such as `v1.1` and upload `dist/event-<version>.apk` as its attachment.
3. Put the Release attachment's HTTPS download URL into the `apkUrl` field in `dist/update.json`.
4. Copy the completed draft to `updates/update.json`, then merge/push that manifest to `main`.
5. On the phone, open **Settings → App updates → Check for updates**.

Do not put future APKs in the repository; use Release attachments. Keep the signing key backed up and unchanged so Android can install updates over the current app. `.keystore` and `.jks` files are ignored by Git. Event data remains on the phone and is not uploaded.

## Update push

Update push is always on. Event checks the feed on every launch (showing the update dialog immediately when a newer `versionCode` is found) and schedules a background check every 12 hours. When `updates/update.json` advertises a newer version, the app also posts a notification under the “更新推送” channel; tapping it opens the same update dialog. Android 13+ asks for notification permission on first launch.

## 国内镜像 / 国内更新

主体代码和默认更新清单仍然放在 GitHub，同时支持手动把安装包上传到国内可直连的免费位置（例如 Gitee Release / Gitee Raw 文件）：

- 国内镜像仓库：`https://gitee.com/doggy-original-licensing/event`
- 国内镜像清单：`https://gitee.com/doggy-original-licensing/event/raw/main/updates/update.json`

- 清单支持可选字段 `apkMirrors`（HTTPS 直链数组）。应用下载 APK 时会**先试国内镜像**，全部失败后再回退 `apkUrl`（GitHub Release）和 GitHub 加速代理，且每个来源都必须通过 SHA-256 校验。
- 打包草稿时可以直接写入镜像地址：
  ```powershell
  .\scripts\package-update.ps1 -VersionName "0.4" -Changelog "..." -MirrorApkUrl "https://gitee.com/your-name/event/raw/main/event-0.4.apk"
  ```
  也可以发布前手动编辑 `updates/update.json` 的 `apkMirrors`。
- 更新清单本身也会从多个来源并发获取：GitHub Raw、`UpdateClient.MANIFEST_MIRROR_URL`（可选国内镜像，把 `update.json` 也上传到国内后填这里）、jsDelivr、以及 GitHub 加速代理；哪个先成功用哪个。
- 当前可用的公共 GitHub 加速代理只是兜底便利项，如失效可在 `UpdateClient.kt` 的 `GITHUB_PROXIES` 中替换；正式长期方案建议把 `update.json` 和 APK 都放一份到自己的国内直链位置。

## Data migration

In **Settings**, export a JSON backup on the old phone, transfer it to the new phone, and import it there. Import merges by stable IDs, so importing the same backup again does not duplicate records.
