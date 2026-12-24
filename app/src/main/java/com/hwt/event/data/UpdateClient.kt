package com.hwt.event.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.ExecutorCompletionService
import java.util.concurrent.Executors

data class UpdateInfo(
    val versionCode: Long,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val changelog: String,
    /** Optional domestic direct-download mirrors, tried before the GitHub URL. */
    val apkMirrors: List<String> = emptyList()
)

/**
 * GitHub-hosted update feed. The repository must stay public so the app can fetch it without login.
 * The feed and APK must use HTTPS. APK bytes are checked against the SHA-256 in the feed before install.
 */
object UpdateClient {
    const val MANIFEST_URL = "https://raw.githubusercontent.com/NickHu777/event/main/updates/update.json"
    /**
     * Optional domestic mirror of update.json (for example a Gitee raw URL such as
     * `https://gitee.com/your-name/event/raw/main/update.json`). Leave blank to skip.
     */
    const val MANIFEST_MIRROR_URL =
        "https://gitee.com/doggy-original-licensing/event/raw/main/updates/update.json"
    private const val JSDELIVR_MANIFEST_URL =
        "https://cdn.jsdelivr.net/gh/NickHu777/event@main/updates/update.json"
    private val GITHUB_PROXIES = listOf("https://ghfast.top/", "https://gh-proxy.com/")
    private const val MAX_APK_BYTES = 150L * 1024L * 1024L

    private fun manifestUrls(): List<String> = buildList {
        add(MANIFEST_URL)
        if (MANIFEST_MIRROR_URL.isNotBlank()) add(MANIFEST_MIRROR_URL)
        add(JSDELIVR_MANIFEST_URL)
        GITHUB_PROXIES.forEach { proxy -> add(proxy + MANIFEST_URL) }
    }.distinct()

    fun fetchUpdateInfo(): UpdateInfo {
        val urls = manifestUrls()
        val executor = Executors.newFixedThreadPool(urls.size) { runnable ->
            Thread(runnable, "update-manifest").apply { isDaemon = true }
        }
        try {
            val completion = ExecutorCompletionService<UpdateInfo>(executor)
            urls.forEach { url ->
                completion.submit(Callable { fetchUpdateInfoFrom(url) })
            }
            var lastError: Exception? = null
            var remaining = urls.size
            while (remaining > 0) {
                try {
                    return completion.take().get()
                } catch (error: ExecutionException) {
                    lastError = error.cause as? Exception
                        ?: IOException(error.message ?: "检查更新失败")
                } catch (error: InterruptedException) {
                    Thread.currentThread().interrupt()
                    throw IOException("检查更新已取消", error)
                } finally {
                    remaining--
                }
            }
            throw lastError ?: IOException("没有可用的更新清单地址")
        } finally {
            executor.shutdownNow()
        }
    }

    private fun fetchUpdateInfoFrom(manifestUrl: String): UpdateInfo {
        require(manifestUrl.startsWith("https://")) { "更新清单地址必须使用 HTTPS" }
        val connection = (URL(manifestUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6_000
            readTimeout = 10_000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
            instanceFollowRedirects = true
        }
        try {
            connection.connect()
            check(connection.responseCode in 200..299) { "更新服务器返回 ${connection.responseCode}" }
            val manifest = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONObject(manifest)
            val versionCode = json.getLong("versionCode")
            val versionName = json.getString("versionName").trim()
            val apkUrl = json.getString("apkUrl").trim()
            val sha256 = json.getString("sha256").trim().lowercase()
            require(versionCode > 0 && versionName.isNotBlank()) { "更新清单中的版本信息无效" }
            require(URL(apkUrl).protocol == "https") { "APK 下载链接必须使用 HTTPS" }
            require(sha256.matches(Regex("[0-9a-f]{64}"))) { "更新清单中的 SHA-256 无效" }
            val mirrorArray = json.optJSONArray("apkMirrors")
            val apkMirrors = buildList {
                if (mirrorArray != null) {
                    for (index in 0 until mirrorArray.length()) {
                        val mirror = mirrorArray.optString(index).trim()
                        if (mirror.startsWith("https://")) add(mirror)
                    }
                }
            }.distinct()
            return UpdateInfo(
                versionCode = versionCode,
                versionName = versionName,
                apkUrl = apkUrl,
                sha256 = sha256,
                changelog = json.optString("changelog").trim(),
                apkMirrors = apkMirrors
            )
        } finally {
            connection.disconnect()
        }
    }

    fun currentVersionCode(context: Context): Long {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return if (android.os.Build.VERSION.SDK_INT >= 28) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
    }

    fun downloadAndVerify(context: Context, update: UpdateInfo): File {
        val updateDirectory = File(context.cacheDir, "updates").apply { mkdirs() }
        val apkFile = File(updateDirectory, "event-${update.versionCode}.apk")
        var lastError: Exception? = null
        for (url in apkDownloadUrls(update)) {
            try {
                return downloadFromUrl(url, update, apkFile)
            } catch (error: Exception) {
                lastError = error
            }
        }
        throw IOException("所有下载源均失败：${lastError?.message ?: "请稍后重试"}")
    }

    private fun apkDownloadUrls(update: UpdateInfo): List<String> {
        val explicit = buildList {
            addAll(update.apkMirrors)
            add(update.apkUrl)
        }.filter { it.startsWith("https://") }.distinct()
        val proxyFallbacks = explicit
            .filter { url ->
                url.startsWith("https://github.com/") ||
                    url.startsWith("https://raw.githubusercontent.com/") ||
                    url.startsWith("https://objects.githubusercontent.com/")
            }
            .flatMap { url -> GITHUB_PROXIES.map { proxy -> proxy + url } }
        return (explicit + proxyFallbacks).distinct()
    }

    private fun downloadFromUrl(url: String, update: UpdateInfo, apkFile: File): File {
        require(url.startsWith("https://")) { "APK 下载链接必须使用 HTTPS" }
        apkFile.delete()
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 20_000
            requestMethod = "GET"
            instanceFollowRedirects = true
        }
        try {
            connection.connect()
            check(connection.responseCode in 200..299) { "APK 下载失败：HTTP ${connection.responseCode}" }
            val expectedLength = connection.contentLengthLong
            require(expectedLength <= MAX_APK_BYTES) { "APK 文件超过 150 MB" }

            val digest = MessageDigest.getInstance("SHA-256")
            var written = 0L
            connection.inputStream.buffered().use { input ->
                FileOutputStream(apkFile).buffered().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        written += count
                        require(written <= MAX_APK_BYTES) { "APK 文件超过 150 MB" }
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                    }
                }
            }
            val actualHash = digest.digest().joinToString("") {
                (it.toInt() and 0xff).toString(16).padStart(2, '0')
            }
            require(actualHash == update.sha256) { "APK 校验失败，文件可能已损坏" }
            return apkFile
        } catch (error: Exception) {
            apkFile.delete()
            throw error
        } finally {
            connection.disconnect()
        }
    }

    fun createInstallIntent(context: Context, apkFile: File): Intent {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
