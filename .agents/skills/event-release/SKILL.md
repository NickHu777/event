---
name: event-release
description: 发布 Event 安卓应用并同步 GitHub 与 Gitee。用于用户说“发版/决定发版/发布新版本/上传更新/打 tag”、需要升级版本号、打包 APK、生成 Gitee 更新清单、同步双仓库与 GitHub Release、或确认 main/dev 分支用途时。
---

# Event 发版流程与分支约定

本 skill 定义 Event 的双仓库结构、分支职责，以及每次“决定发版”时必须执行的完整流程。

## 仓库与远端

| 远端 | 仓库 | 角色 |
|---|---|---|
| `origin` | GitHub `NickHu777/event` | 主代码仓库，面向国外用户；保存源码、tag 和 GitHub Release（APK 供手动下载/存档）。**App 内自动更新不读取 GitHub。** |
| `gitee` | Gitee `doggy-original-licensing/event` | 国内镜像仓库；`main` 与 GitHub 代码一致；**App 内更新的唯一来源**（`updates/update.json` + `updates/event-X.Y.apk` 的 Raw 直链）。 |

铁律：

- 每次发版 **两个仓库都必须有**：相同源码提交、相同 `vX.Y` tag；GitHub 有 Release 附件，Gitee `main` 的 `updates/` 有清单和 APK。
- **更新途径只支持 Gitee**：`UpdateClient.MANIFEST_URL` 固定为 Gitee Raw 清单，`updates/update.json` 的 `apkUrl` 固定为 Gitee Raw APK。不要把 GitHub Release 链接写回清单或更新代码。GitHub Release 仅用于国外用户手动下载和归档。
- Gitee Raw URL 会 302 到 `raw.giteeusercontent.com`，这是正常的；App 的 `HttpURLConnection` 会自动跟随。
- 每次 APK 下载仍做 SHA-256 校验；清单里的 `sha256` 必须与实际 APK 一致。

固定地址：

- Gitee 清单：`https://gitee.com/doggy-original-licensing/event/raw/main/updates/update.json`
- Gitee APK：`https://gitee.com/doggy-original-licensing/event/raw/main/updates/event-<version>.apk`
- GitHub 仓库：`https://github.com/NickHu777/event`

## 分支与标签

| 名称 | 目的 | 规则 |
|---|---|---|
| `dev` | 日常开发分支 | 所有功能/修复先提交到这里；允许存在未发布代码；发版前在此完成构建与验证。可同步到两个远端。 |
| `main` | 稳定发布分支 | 只包含已发布代码；`app/build.gradle.kts` 版本、`updates/update.json`、APK 与 tag 必须互相一致；两个远端的 `main` 必须同步。Gitee `main` 就是线上更新源。 |
| `vX.Y` | 发布标签 | 打在 `main` 的发布提交上，两个远端都要推；名称与 `versionName` 一致，如 `v0.4`。 |

约定：

- 不在 `main` 上直接写功能；发布时把 `dev` 合并/快进到 `main`。
- 禁止对已发布的 `main` 强推或重写历史；修复线上问题发布更高 `versionCode` 的新版本。
- 分支名固定 `main`、`dev`；`gitee` 仓库可能额外包含 `updates/event-*.apk` 文件，但代码内容必须与 GitHub 一致。

## 版本与签名

- 版本号采用 `0.x` 语义：例如 `0.3` → 下一版 `0.4`。用户没指定时默认升下一个小版本。
- `versionCode` 必须单调递增（`0.3` = 4，`0.4` = 5，依此类推），由 `package-update.ps1` 自动 +1；禁止手工回退或复用。
- APK 使用本机 Android debug 签名（`%USERPROFILE%\.android\debug.keystore`）。必须保留同一签名密钥；换电脑/重装系统前先备份，否则用户无法覆盖安装。
- 构建需要 JDK：
  ```powershell
  $env:JAVA_HOME = "D:\1HWT\SoftWare\Android Studio\jbr"
  $env:Path = "$env:JAVA_HOME\bin;$env:Path"
  ```

## 用户说“决定发版”时的执行流程

默认视为授权完成整套发布准备与本地提交/推送；若缺少目标版本号或 changelog，可以根据本次提交内容生成 changelog，版本默认下一小版本。任何一步失败都要停下来如实报告，不能声称已发布。

1. **检查工作区**
   - 确认当前在 `dev`，`git status` 无意外未提交改动。
   - 运行 `.\gradlew.bat :app:assembleDebug --console=plain` 确认构建通过（至少无编译错误）。
2. **打包新版本**
   ```powershell
   .\scripts\package-update.ps1 -VersionName "<X.Y>" -Changelog "<本次更新说明>"
   ```
   脚本会：
   - 修改 `app/build.gradle.kts` 的 `versionName` 并把 `versionCode` +1（若传入的 `VersionName` 与当前不同）；
   - 构建 debug APK；
   - 复制到 `dist/event-<X.Y>.apk` 和 `updates/event-<X.Y>.apk`；
   - 计算 SHA-256；
   - 生成 `updates/update.json` 与 `dist/update.json`，其中 `apkUrl` 为 Gitee Raw APK 地址。
3. **核对产物**
   - 打开 `updates/update.json`：`versionName`、`versionCode`、`apkUrl`（必须是 Gitee Raw）、`sha256`、`changelog` 正确。
   - 确认 `dist/event-<X.Y>.apk` 与 `updates/event-<X.Y>.apk` 是同一文件（SHA-256 与清单一致）。
4. **提交并合并到 main**
   ```powershell
   git add app/build.gradle.kts updates/update.json updates/event-<X.Y>.apk
   git commit -m "Release <X.Y>"
   git checkout main
   git merge --ff-only dev
   git tag v<X.Y>
   ```
   如果旧版本号 APK 还留在 `updates/`，只在确认不再被旧清单引用时清理；当前新版本的 APK 必须保留。发布提交必须在 `main` 上。
5. **推送到两个仓库（代码 + 标签）**
   ```powershell
   git push origin main dev v<X.Y>
   git push gitee main dev v<X.Y>
   ```
   若某个远端因历史分叉/权限失败，不要强推 `main`；先 `git fetch <remote>` 查看差异并将发布提交快进同步，无法解决时明确告诉用户卡点和所需手动命令。推送后切回 `dev` 继续工作。
6. **GitHub Release（国外/归档）**
   - 创建 Release：tag `v<X.Y>`，标题 `Event v<X.Y>`，上传 `dist/event-<X.Y>.apk`，保持附件文件名 `event-<X.Y>.apk`。
   - 若本机有已登录的 GitHub CLI，可用：
     ```powershell
     gh release create v<X.Y> dist/event-<X.Y>.apk --title "Event v<X.Y>" --notes "<Changelog>"
     ```
     否则提示用户在 GitHub 页面手动创建 Release 并上传附件；不要用 GitHub 链接替换 Gitee 更新清单。
7. **Gitee 更新源核对**
   - Gitee `main` 的 `updates/event-<X.Y>.apk` 和 `updates/update.json` 已随 `git push gitee main` 上传。
   - 若无法直接通过 git 上传大文件，可在 Gitee 网页 `updates/` 上传这两个文件，确保它们出现在 `main` 分支，且 `update.json` 与本地一致。
   - Gitee tag `v<X.Y>` 应已推送（`git push gitee v<X.Y>`）。
8. **发布验证（必须）**
   - Gitee 清单：请求 `https://gitee.com/doggy-original-licensing/event/raw/main/updates/update.json`，确认返回新版本 JSON 且 `apkUrl` 指向 Gitee Raw。
   - Gitee APK：请求清单里的 `apkUrl`，确认是 APK 字节，SHA-256 与清单 `sha256` 一致。
   - GitHub：确认 `v<X.Y>` tag 与 Release 附件存在。
   - 可选真机/模拟器验证：旧版进入应用应自动弹更新窗并从 Gitee 下载；已安装新版不应再弹窗。
   - 顺序要求：APK 必须先于或同时与清单可用，避免用户看到更新提示但下载失败。

## 发布完成后的汇报格式

向用户汇报以下内容：

- 版本号 `X.Y` 与 `versionCode`
- APK 大小与 SHA-256
- 本次发布 commit 与 tag
- Gitee 清单 URL、APK URL
- GitHub Release URL
- 任何未自动完成、需要用户手动操作的步骤（例如 GitHub Release 上传、令牌/权限问题）

## 常见问题

- **Gitee Raw 链接打不开/跳到下载页**：Gitee Raw 会 302 到 `raw.giteeusercontent.com`；只要最终返回原始 JSON/APK 字节即可。必须保持仓库公开，否则需要登录。
- **App 检查更新报错/下载失败**：先确认 Gitee 清单 `versionCode` 比当前大、`apkUrl` 可直连、`sha256` 与 APK 一致；再确认 `UpdateClient.MANIFEST_URL` 仍指向 Gitee 且没有改回 GitHub。
- **用户无法覆盖安装**：签名密钥与旧包不一致（换了电脑或重装系统）；只能找回原 `debug.keystore` 或让用户卸载重装（会丢本地数据，提醒先导出备份）。
- **不要**在清单或代码里写死 GitHub/第三方加速代理作为更新源；本项目已明确 Gitee 是唯一更新源。
