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
| `gitee` | Gitee `doggy-original-licensing/event` | 国内镜像仓库；`main` 与 GitHub 代码一致；**App 内更新的唯一来源**（`updates/update.json` Raw 清单 + Gitee Release 附件 APK）。 |

铁律：

- 每次发版 **两个仓库都必须有**：相同源码提交、相同 `vX.Y` tag；GitHub 和 Gitee 都有 Release 及 APK 附件；两个远端 `main` 的 `updates/update.json` 一致。
- **更新途径只支持 Gitee**：`UpdateClient.MANIFEST_URL` 固定为 Gitee Raw 清单，`updates/update.json` 的 `apkUrl` 固定为 Gitee Release 附件地址 `https://gitee.com/doggy-original-licensing/event/releases/download/v<X.Y>/event-<X.Y>.apk`。不要把 GitHub Release 链接写回清单或更新代码。GitHub Release 仅用于国外用户手动下载和归档。
- **不要把 APK 提交进仓库**：Gitee Raw 对约 1MB 以上文件提示 `large file require login for access`（匿名下载 403）；APK 必须作为 **Gitee Release 附件**（单个上限 100MB）上传。Gitee Raw 只放很小的 `updates/update.json`。
- Gitee Raw / Release 附件都会 302 跳转（`raw.giteeusercontent.com`、`attach_files/.../download/...`、`foruda.gitee.com` 带 token）；App 的 `HttpURLConnection` 会自动跟随。
- 每次 APK 下载仍做 SHA-256 校验；清单里的 `sha256` 必须与实际 APK 一致。

固定地址：

- Gitee 清单：`https://gitee.com/doggy-original-licensing/event/raw/main/updates/update.json`
- Gitee APK：`https://gitee.com/doggy-original-licensing/event/releases/download/v<X.Y>/event-<X.Y>.apk`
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
- 分支名固定 `main`、`dev`；两个仓库代码必须一致，仓库里不要新增 APK 文件（历史遗留 `updates/event-1.0.apk` 可忽略），APK 只走 Release 附件。

## 版本与签名

- 版本号采用 `0.x` 语义：例如 `0.3` → 下一版 `0.4`。用户没指定时默认升下一个小版本。
- `versionCode` 必须单调递增（`0.3` = 4，`0.4` = 5，依此类推），由 `package-update.ps1` 自动 +1；禁止手工回退或复用。
- APK 固定使用仓库内本地文件 `signing/event-debug.keystore`（已被 `.gitignore` 忽略，storePassword `android`，keyAlias `androiddebugkey`，证书 SHA-256 `0C:59:80:27:04:5A:36:01:18:0F:51:5D:9E:3D:56:FB:E4:82:64:97:E9:C5:BB:F3:67:05:05:1D:CE:78:A4:FD`）。`app/build.gradle.kts` 的 debug 与 release 都已指向它。
- **禁止重新生成或替换签名密钥**（不要让 Android Studio/AGP 自动生成新的 debug keystore）；换电脑、重装系统或清理工作区前必须备份 `signing/event-debug.keystore`。旧版 v1.x 曾用已丢失的旧 debug 密钥，v0.4 起统一使用上述稳定密钥；旧版用户需要先导出备份 → 卸载旧版 → 安装 v0.4 → 导入备份。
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
   - 复制到 `dist/event-<X.Y>.apk`；
   - 计算 SHA-256；
   - 生成 `updates/update.json` 与 `dist/update.json`，其中 `apkUrl` 为 Gitee Release 附件地址 `.../releases/download/v<X.Y>/event-<X.Y>.apk`。
3. **核对产物**
   - 打开 `updates/update.json`：`versionName`、`versionCode`、`apkUrl`（必须是 Gitee Release 附件地址）、`sha256`、`changelog` 正确。
   - 计算 `dist/event-<X.Y>.apk` 的 SHA-256，确认与清单 `sha256` 一致。
4. **提交并合并到 main**
   ```powershell
   git add app/build.gradle.kts updates/update.json
   git commit -m "Release <X.Y>"
   git checkout main
   git merge --ff-only dev
   git tag v<X.Y>
   ```
   发布提交必须在 `main` 上；不要提交 APK 到仓库。
5. **先发布 Release 附件，再推送 main 清单**
   - 先把 tag 推到两个远端（不必先推 main 清单，避免用户看到更新时附件还不可用）：
     ```powershell
     git push origin v<X.Y>
     git push gitee v<X.Y>
     ```
   - 创建 GitHub Release 并上传 `dist/event-<X.Y>.apk`（附件文件名 `event-<X.Y>.apk`）。若 `gh` 已登录且权限可用：
     ```powershell
     gh release create v<X.Y> dist/event-<X.Y>.apk --repo NickHu777/event --title "Event v<X.Y>" --notes "<Changelog>"
     ```
   - 创建 Gitee Release 并上传同一个 APK，附件名也必须为 `event-<X.Y>.apk`。可以网页操作，或复用本机已存的 Gitee 凭据（`git credential fill` 取得，**不要把 token 打印到日志或对话**）调用 OpenAPI：
     - 创建发行版：`POST https://gitee.com/api/v5/repos/doggy-original-licensing/event/releases`，表单字段 `access_token`、`tag_name=v<X.Y>`、`target_commitish=main`、`name=Event v<X.Y>`、`body=<UTF-8 changelog>`、`prerelease=false`，记下返回的 `id`。
     - 上传附件：`POST https://gitee.com/api/v5/repos/doggy-original-licensing/event/releases/<id>/attach_files`，multipart 字段 `access_token` 与 `file=@dist/event-<X.Y>.apk`。
     - 用 `curl.exe` 发送中文表单时注意 UTF-8（例如 `--data-urlencode "body@utf8文件"`），避免发行版说明乱码。
     - 返回的 `browser_download_url` 应为 `https://gitee.com/doggy-original-licensing/event/releases/download/v<X.Y>/event-<X.Y>.apk`。
   - 若使用网页创建，确保 Gitee Release 的 tag 为 `v<X.Y>` 且附件文件名、下载 URL 与清单一致；若 API/网页都不可用，明确告诉用户需要手动上传。
6. **推送 main 与 dev 到两个仓库（发布清单）**
   ```powershell
   git push origin main dev v<X.Y>
   git push gitee main dev v<X.Y>
   ```
   若某个远端因历史分叉/权限失败，不要强推 `main`；先 `git fetch <remote>` 查看差异并将发布提交快进同步，无法解决时明确告诉用户卡点和所需手动命令。推送后切回 `dev` 继续工作。
7. **发布验证（必须）**
   - Gitee 清单：请求 `https://gitee.com/doggy-original-licensing/event/raw/main/updates/update.json`，确认返回新版本 JSON 且 `apkUrl` 指向 Gitee Release 附件地址。
   - Gitee APK：匿名请求清单里的 `apkUrl`（不带任何登录），确认下载到完整 APK 字节，SHA-256 与清单 `sha256` 一致且大小一致。不要用仓库 Raw APK（大文件会 403 `large file require login`）。
   - GitHub：确认 `v<X.Y>` tag、Release 与 `event-<X.Y>.apk` 附件存在。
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

- **Gitee Raw 大文件 403 `large file require login for access`**：正常策略，不要试图把 APK 放仓库 Raw；改为 Gitee Release 附件。小型 `updates/update.json` 用 Raw 匿名访问是正常的（会 302 到 `raw.giteeusercontent.com`）。
- **Gitee Release 附件下载 403/302 链**：正常下载链是 `releases/download/vX.Y/event-X.Y.apk` → `attach_files/<id>/download/...` → `foruda.gitee.com/...?...token=...`；匿名跟随重定向应得到 200 与完整字节。仓库必须公开。
- **App 检查更新报错/下载失败**：先确认 Gitee 清单 `versionCode` 比当前大、`apkUrl` 可直连、`sha256` 与 APK 一致；再确认 `UpdateClient.MANIFEST_URL` 仍指向 Gitee 且没有改回 GitHub。
- **用户无法覆盖安装**：签名密钥与旧包不一致（换了电脑或重装系统）；只能找回原 `debug.keystore` 或让用户卸载重装（会丢本地数据，提醒先导出备份）。
- **不要**在清单或代码里写死 GitHub/第三方加速代理作为更新源；本项目已明确 Gitee 是唯一更新源。
