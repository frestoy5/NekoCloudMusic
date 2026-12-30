package top.aryun.cloudmusic.core.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import top.aryun.cloudmusic.BuildConfig
import top.aryun.cloudmusic.core.AppGraph
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/** 从 GitHub Releases 或镜像 update.json 解析出的更新信息。 */
data class UpdateRelease(
    val tagName: String,
    val version: String,
    val name: String,
    val body: String,
    val htmlUrl: String,
    val apkUrl: String?,
    val apkName: String?,
    val apkSize: Long,
    val apkMirrorUrl: String? = null,
    val apkDigest: String? = null,
)

/** 更新 APK 的下载来源；由更新弹窗让用户选择。 */
enum class UpdateDownloadSource {
    MIRROR,
    GITHUB,
}

/** 一次检查的结果，供自动检查静默处理、手动检查给出提示。 */
sealed interface UpdateCheckOutcome {
    data class Available(val release: UpdateRelease) : UpdateCheckOutcome
    data object UpToDate : UpdateCheckOutcome
    data object Failed : UpdateCheckOutcome
    data object Skipped : UpdateCheckOutcome
}

/**
 * 新版本检查，参考 Kazumi：
 * - 每次启动自动检查（可在设置里关闭）；
 * - 先读 release-assets/update.json 镜像，再并行查询 GitHub Releases API；
 * - 镜像和 API 都失败时，用 GitHub Releases 页面 302 兜底；
 * - 版本按段比较，只提示比当前版本更高的 Release；
 * - 下载支持镜像/ GitHub 回退，并校验 GitHub 提供的 SHA-256 digest；
 * - 手动检查在「关于」和「番剧设置 → 更新设置」中提供。
 */
object UpdateChecker {
    private const val OWNER = "frestoy5"
    private const val REPO = "NekoCloudMusic"
    private const val API_URL = "https://api.github.com/repos/$OWNER/$REPO/releases/latest"
    private const val LATEST_PAGE_URL = "https://github.com/$OWNER/$REPO/releases/latest"
    private val MIRROR_JSON_URLS = listOf(
        "https://gh-proxy.org/https://raw.githubusercontent.com/$OWNER/$REPO/release-assets/update.json",
        "https://raw.githubusercontent.com/$OWNER/$REPO/release-assets/update.json",
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val _available = MutableStateFlow<UpdateRelease?>(null)

    /** 当前已检测到的新版本；首页/关于页据此显示红字提示。 */
    val available: StateFlow<UpdateRelease?> = _available.asStateFlow()

    private val redirectClient = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    /**
     * 检查最新版本。
     * @param manual 手动检查时忽略「自动检查」开关，并返回可提示的结果。
     */
    suspend fun check(manual: Boolean = false): UpdateCheckOutcome = withContext(Dispatchers.IO) {
        val store = AppGraph.store
        if (!manual && !store.updateReminderEnabled) return@withContext UpdateCheckOutcome.Skipped

        val release = runCatching { fetchLatest() }.getOrNull()
        store.updateLastCheckMs = System.currentTimeMillis()
        if (release == null) return@withContext UpdateCheckOutcome.Failed
        if (isNewer(release.version, BuildConfig.VERSION_NAME)) {
            _available.value = release
            UpdateCheckOutcome.Available(release)
        } else {
            _available.value = null
            UpdateCheckOutcome.UpToDate
        }
    }

    /** 镜像和 GitHub API 并行请求，取版本更高的那个；都失败再用 302 兜底。 */
    private suspend fun fetchLatest(): UpdateRelease? = coroutineScope {
        val mirror = async { runCatching { fetchFromMirror() }.getOrNull() }
        val api = async { runCatching { fetchFromApi() }.getOrNull() }
        val candidates = listOfNotNull(mirror.await(), api.await())
        candidates.reduceOrNull { best, next ->
            if (isNewer(next.version, best.version)) next else best
        } ?: runCatching { fetchFromRedirect() }.getOrNull()
    }

    private fun fetchFromMirror(): UpdateRelease? {
        for (url in MIRROR_JSON_URLS) {
            val result = runCatching {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", userAgent())
                    .header("Accept", "application/json")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@runCatching null
                    val raw = response.body?.string().orEmpty()
                    if (raw.isBlank()) return@runCatching null
                    parseRelease(JSONObject(raw))
                }
            }.getOrNull()
            if (result != null) return result
        }
        return null
    }

    private fun fetchFromApi(): UpdateRelease? {
        val request = Request.Builder()
            .url(API_URL)
            .header("User-Agent", userAgent())
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val raw = response.body?.string().orEmpty()
            if (raw.isBlank()) return null
            return parseRelease(JSONObject(raw))
        }
    }

    /** GitHub 网页 302 只给 tag，资源名按发布约定拼。 */
    private fun fetchFromRedirect(): UpdateRelease? {
        val request = Request.Builder()
            .url(LATEST_PAGE_URL)
            .header("User-Agent", userAgent())
            .build()
        redirectClient.newCall(request).execute().use { response ->
            val location = response.header("Location").orEmpty()
            if (location.isBlank()) return null
            val tag = location.trimEnd('/').substringAfterLast('/')
            if (tag.isBlank()) return null
            val apkName = "NekoMusicA-$tag-release.apk"
            val apkUrl = "https://github.com/$OWNER/$REPO/releases/download/$tag/$apkName"
            return UpdateRelease(
                tagName = tag,
                version = versionFromTag(tag),
                name = tag,
                body = "",
                htmlUrl = "https://github.com/$OWNER/$REPO/releases/tag/$tag",
                apkUrl = apkUrl,
                apkName = apkName,
                apkSize = 0L,
                apkMirrorUrl = "https://gh-proxy.org/$apkUrl",
                apkDigest = null,
            )
        }
    }

    private fun parseRelease(json: JSONObject): UpdateRelease? {
        val tagName = json.optString("tag_name").trim()
        if (tagName.isEmpty()) return null
        val assets = json.optJSONArray("assets")
        var apk: JSONObject? = null
        var fallback: JSONObject? = null
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val item = assets.optJSONObject(i) ?: continue
                val name = item.optString("name")
                if (!name.endsWith(".apk", ignoreCase = true)) continue
                fallback = fallback ?: item
                if (name.contains("nekomusica", ignoreCase = true) ||
                    name.contains("yuefanbox", ignoreCase = true) ||
                    name.contains("cloudmusic", ignoreCase = true)
                ) {
                    apk = item
                    break
                }
            }
        }
        val asset = apk ?: fallback
        val apkUrl = asset?.optString("browser_download_url")
            ?.takeIf { it.startsWith("http") }
        val mirrorFromJson = asset?.optString("mirror_download_url").orEmpty()
        val mirrorUrl = mirrorFromJson.ifBlank {
            apkUrl?.let { "https://gh-proxy.org/$it" }.orEmpty()
        }.takeIf { it.startsWith("http") }
        val digest = asset?.optString("digest").orEmpty()
            .removePrefix("sha256:")
            .takeIf { it.length == 64 }
        return UpdateRelease(
            tagName = tagName,
            version = versionFromTag(tagName),
            name = json.optString("name").ifBlank { tagName },
            body = json.optString("body"),
            htmlUrl = json.optString("html_url"),
            apkUrl = apkUrl,
            apkName = asset?.optString("name")?.takeIf { it.isNotBlank() },
            apkSize = asset?.optLong("size") ?: 0L,
            apkMirrorUrl = mirrorUrl,
            apkDigest = digest,
        )
    }

    private fun userAgent() = "NekoMusicA/${BuildConfig.VERSION_NAME}"

    /** 解析版本号并比较，忽略 -beta 之类的后缀。 */
    fun isNewer(remote: String, local: String): Boolean {
        val a = parseVersion(remote) ?: return false
        val b = parseVersion(local) ?: return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val left = a.getOrNull(i) ?: 0
            val right = b.getOrNull(i) ?: 0
            if (left != right) return left > right
        }
        return false
    }

    private fun versionFromTag(tag: String): String =
        tag.trim().removePrefix("v").removePrefix("V").removePrefix("A").removePrefix("a")

    private fun parseVersion(text: String): List<Int>? {
        val cleaned = versionFromTag(text)
        val head = cleaned.substringBefore('-').substringBefore('+')
        val parts = head.split('.').mapNotNull { it.toIntOrNull() }
        return parts.takeIf { it.isNotEmpty() }
    }

    /** 下载 APK 到应用私有目录，支持镜像失败后回退 GitHub，并校验 SHA-256。 */
    suspend fun downloadApk(
        context: Context,
        release: UpdateRelease,
        onProgress: (Float) -> Unit,
        source: UpdateDownloadSource = UpdateDownloadSource.MIRROR,
    ): File = withContext(Dispatchers.IO) {
        val urls = when (source) {
            UpdateDownloadSource.MIRROR ->
                listOfNotNull(release.apkMirrorUrl?.takeIf { it.startsWith("http") })
            UpdateDownloadSource.GITHUB ->
                listOfNotNull(release.apkUrl?.takeIf { it.startsWith("http") })
        }.distinct()
        if (urls.isEmpty()) throw IOException("release has no apk asset")

        val safeName = (release.apkName ?: "NekoMusicA-${release.version}.apk")
            .substringAfterLast('/')
            .ifBlank { "NekoMusicA-${release.version}.apk" }
        val dir = File(context.filesDir, "updates").apply { mkdirs() }
        val file = File(dir, safeName)
        val part = File(dir, "$safeName.part")
        var lastError: Exception? = null
        for (url in urls) {
            try {
                part.delete()
                downloadToFile(url, part, release, onProgress)
                verifyDigest(part, release.apkDigest)
                if (file.exists()) file.delete()
                if (!part.renameTo(file)) {
                    part.copyTo(file, overwrite = true)
                    part.delete()
                }
                return@withContext file
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                part.delete()
            }
        }
        throw lastError ?: IOException("download failed")
    }

    private suspend fun downloadToFile(
        url: String,
        target: File,
        release: UpdateRelease,
        onProgress: (Float) -> Unit,
    ) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent())
            .header("Accept", "application/octet-stream")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body ?: throw IOException("empty response")
            val total = body.contentLength().takeIf { it > 0 } ?: release.apkSize
            var done = 0L
            var lastReported = -1
            body.byteStream().use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        if (total > 0) {
                            val progress = (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                            val percent = (progress * 100f).toInt()
                            if (percent != lastReported) {
                                lastReported = percent
                                withContext(Dispatchers.Main) { onProgress(progress) }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun verifyDigest(file: File, expected: String?) {
        if (expected.isNullOrBlank()) return
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
        if (!actual.equals(expected, ignoreCase = true)) {
            throw IOException("SHA-256 mismatch: expected $expected, got $actual")
        }
    }

    /**
     * 拉起系统安装器。Android 8+ 需要「安装未知应用」权限；没有权限时跳到授权页并返回 false。
     */
    fun installApk(context: Context, file: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
            return false
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return true
    }
}
