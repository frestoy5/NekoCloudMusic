package top.aryun.cloudmusic.core.anime

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.webkit.CookieManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import top.aryun.cloudmusic.core.AppGraph
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.math.abs

/**
 * 番剧剧集下载：支持直链 mp4 和 HLS（m3u8；按最高码率变体下载，支持不加密
 * 与 AES-128 分段）。下载文件放在 App 私有目录，记录持久化后出现在「历史 → 番剧下载」。
 */
data class AnimeDownloadRecord(
    val id: String,
    val subjectId: Int,
    val subjectTitle: String,
    val episodeName: String,
    val url: String,
    val mimeType: String?,
    val referer: String,
    val filePath: String?,
    val status: String,
    val progress: Float,
    val sizeBytes: Long,
    val error: String?,
    val createdAt: Long,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("subjectId", subjectId)
        put("subjectTitle", subjectTitle)
        put("episodeName", episodeName)
        put("url", url)
        put("mimeType", mimeType ?: JSONObject.NULL)
        put("referer", referer)
        put("filePath", filePath ?: JSONObject.NULL)
        put("status", status)
        put("progress", progress.toDouble())
        put("sizeBytes", sizeBytes)
        put("error", error ?: JSONObject.NULL)
        put("createdAt", createdAt)
    }

    companion object {
        fun fromJson(o: JSONObject) = AnimeDownloadRecord(
            id = o.optString("id"),
            subjectId = o.optInt("subjectId"),
            subjectTitle = o.optString("subjectTitle"),
            episodeName = o.optString("episodeName"),
            url = o.optString("url"),
            mimeType = o.optString("mimeType").takeIf { it.isNotBlank() && it != "null" },
            referer = o.optString("referer"),
            filePath = o.optString("filePath").takeIf { it.isNotBlank() && it != "null" },
            status = o.optString("status", AnimeDownloadManager.STATUS_QUEUED),
            progress = o.optDouble("progress", 0.0).toFloat().coerceIn(0f, 1f),
            sizeBytes = o.optLong("sizeBytes", 0L),
            error = o.optString("error").takeIf { it.isNotBlank() && it != "null" },
            createdAt = o.optLong("createdAt", 0L),
        )
    }
}

object AnimeDownloadManager {
    const val STATUS_QUEUED = "queued"
    const val STATUS_DOWNLOADING = "downloading"
    const val STATUS_DONE = "done"
    const val STATUS_FAILED = "failed"

    private const val PREF_NAME = "yuefan_anime_downloads"
    private const val KEY_RECORDS = "records"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _records = MutableStateFlow<List<AnimeDownloadRecord>>(emptyList())
    val records: StateFlow<List<AnimeDownloadRecord>> = _records

    private var prefs: SharedPreferences? = null
    private var gate = Semaphore(3)
    private val jobs = ConcurrentHashMap<String, Job>()

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    fun init(context: Context) {
        if (prefs != null) return
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        runCatching { gate = Semaphore(AppGraph.bangumiStore.downloadThreads.coerceIn(1, 5)) }
        val loaded = runCatching {
            val raw = prefs?.getString(KEY_RECORDS, "").orEmpty()
            if (raw.isBlank()) emptyList() else {
                val array = JSONArray(raw)
                buildList {
                    for (i in 0 until array.length()) {
                        val o = array.optJSONObject(i) ?: continue
                        add(AnimeDownloadRecord.fromJson(o))
                    }
                }
            }
        }.getOrDefault(emptyList())
        _records.value = loaded.map { record ->
            if (record.status == STATUS_DOWNLOADING || record.status == STATUS_QUEUED) {
                record.copy(status = STATUS_FAILED, error = "下载中断")
            } else {
                record
            }
        }
        save()
    }

    /** 加入下载队列；已经下载/排队的同一集不重复加入。 */
    fun enqueue(
        subjectId: Int,
        subjectTitle: String,
        episodeName: String,
        url: String,
        mimeType: String? = null,
        referer: String = "",
    ): Boolean {
        if (url.isBlank()) return false
        val id = stableId(subjectId, episodeName, url)
        val existing = _records.value.firstOrNull { it.id == id }
        if (existing != null) {
            if (existing.status == STATUS_DONE || existing.status == STATUS_QUEUED ||
                existing.status == STATUS_DOWNLOADING
            ) return false
            val updated = existing.copy(
                subjectTitle = subjectTitle,
                url = url,
                mimeType = mimeType,
                referer = referer,
                status = STATUS_QUEUED,
                progress = 0f,
                sizeBytes = 0L,
                error = null,
                createdAt = System.currentTimeMillis(),
            )
            _records.value = _records.value.map { if (it.id == id) updated else it }
            save()
            launch(updated)
            return true
        }
        val record = AnimeDownloadRecord(
            id = id,
            subjectId = subjectId,
            subjectTitle = subjectTitle,
            episodeName = episodeName,
            url = url,
            mimeType = mimeType,
            referer = referer,
            filePath = null,
            status = STATUS_QUEUED,
            progress = 0f,
            sizeBytes = 0L,
            error = null,
            createdAt = System.currentTimeMillis(),
        )
        _records.value = _records.value + record
        save()
        launch(record)
        return true
    }

    fun retry(id: String) {
        val current = _records.value.firstOrNull { it.id == id } ?: return
        if (current.status == STATUS_DOWNLOADING || current.status == STATUS_QUEUED) return
        val next = current.copy(
            status = STATUS_QUEUED,
            progress = 0f,
            sizeBytes = 0L,
            error = null,
        )
        _records.value = _records.value.map { if (it.id == id) next else it }
        save()
        launch(next)
    }

    fun delete(id: String) {
        val target = _records.value.firstOrNull { it.id == id }
        jobs.remove(id)?.cancel()
        target?.filePath?.let { runCatching { File(it).delete() } }
        _records.value = _records.value.filterNot { it.id == id }
        save()
    }

    fun clearCompleted() {
        val done = _records.value.filter { it.status == STATUS_DONE }
        done.forEach { record ->
            record.filePath?.let { runCatching { File(it).delete() } }
        }
        _records.value = _records.value.filterNot { it.status == STATUS_DONE }
        save()
    }

    private fun launch(record: AnimeDownloadRecord) {
        val job = scope.launch {
            gate.withPermit {
                try {
                    download(record.id)
                } finally {
                    jobs.remove(record.id)
                }
            }
        }
        jobs[record.id] = job
    }

    private suspend fun download(id: String) {
        val initial = find(id) ?: return
        if (AppGraph.bangumiStore.wifiOnlyDownload && !isWifi()) {
            update(id) {
                it.copy(status = STATUS_FAILED, error = "仅 Wi-Fi 下载：当前不是 Wi-Fi")
            }
            return
        }
        val hls = initial.url.lowercase().contains(".m3u8") ||
            initial.mimeType?.contains("mpegurl", ignoreCase = true) == true
        val target = targetFile(initial, hls)
        val part = File(target.absolutePath + ".part")
        part.parentFile?.mkdirs()
        update(id) {
            it.copy(status = STATUS_DOWNLOADING, progress = 0f, error = null, filePath = null)
        }
        try {
            if (hls) {
                downloadHls(initial, part) { updateProgress(id, it) }
            } else {
                downloadProgressive(initial, part) { updateProgress(id, it) }
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            update(id) {
                it.copy(
                    status = STATUS_DONE,
                    progress = 1f,
                    sizeBytes = target.length(),
                    filePath = target.absolutePath,
                    error = null,
                )
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            part.delete()
            throw e
        } catch (e: Exception) {
            part.delete()
            update(id) {
                it.copy(
                    status = STATUS_FAILED,
                    error = e.message ?: "下载失败",
                    sizeBytes = 0L,
                )
            }
        }
    }

    private fun downloadProgressive(
        record: AnimeDownloadRecord,
        part: File,
        onProgress: (Float) -> Unit,
    ) {
        val response = client.newCall(request(record.url, record.referer)).execute()
        response.use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            val body = r.body ?: throw IOException("响应为空")
            val total = body.contentLength()
            var written = 0L
            body.byteStream().use { input ->
                FileOutputStream(part).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n <= 0) break
                        output.write(buffer, 0, n)
                        written += n
                        if (total > 0) onProgress((written.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        }
    }

    private suspend fun downloadHls(
        record: AnimeDownloadRecord,
        part: File,
        onProgress: (Float) -> Unit,
    ) {
        val playlistUrl = record.url
        val playlist = fetchText(playlistUrl, record.referer)
        val variant = chooseVariant(playlist, playlistUrl)
        val mediaUrl = variant ?: playlistUrl
        val media = if (variant != null) fetchText(variant, record.referer) else playlist
        val parsed = parseMedia(media, mediaUrl)
        if (parsed.segments.isEmpty()) throw IOException("m3u8 没有视频分段")
        FileOutputStream(part).use { output ->
            parsed.mapUri?.let { map ->
                output.write(fetchBytes(map, record.referer))
            }
            var keyBytes: ByteArray? = null
            var keyUri: String? = null
            val total = parsed.segments.size
            for ((index, segment) in parsed.segments.withIndex()) {
                val bytes = fetchBytes(segment.url, record.referer)
                val data = if (segment.keyMethod == "AES-128") {
                    val uri = segment.keyUri ?: throw IOException("m3u8 缺少密钥地址")
                    val key = if (keyUri == uri && keyBytes != null) {
                        keyBytes!!
                    } else {
                        fetchBytes(uri, record.referer).also {
                            keyUri = uri
                            keyBytes = it
                        }
                    }
                    val iv = segment.iv ?: sequenceIv(segment.sequence)
                    val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
                    cipher.init(
                        Cipher.DECRYPT_MODE,
                        SecretKeySpec(key, "AES"),
                        IvParameterSpec(iv),
                    )
                    cipher.doFinal(bytes)
                } else {
                    bytes
                }
                output.write(data)
                onProgress((index + 1f) / total)
            }
        }
    }

    private fun chooseVariant(text: String, base: String): String? {
        if (!text.contains("#EXT-X-STREAM-INF")) return null
        var bestBandwidth = -1L
        var best: String? = null
        var pendingBandwidth = -1L
        for (line in text.lines()) {
            val trimmed = line.trim()
            if (trimmed.startsWith("#EXT-X-STREAM-INF")) {
                pendingBandwidth = Regex("BANDWIDTH=(\\d+)")
                    .find(trimmed)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: -1L
            } else if (trimmed.isNotEmpty() && !trimmed.startsWith("#") && pendingBandwidth >= 0) {
                if (pendingBandwidth > bestBandwidth) {
                    bestBandwidth = pendingBandwidth
                    best = resolve(base, trimmed)
                }
                pendingBandwidth = -1L
            }
        }
        return best
    }

    private data class HlsSegment(
        val url: String,
        val sequence: Long,
        val keyMethod: String?,
        val keyUri: String?,
        val iv: ByteArray?,
    )

    private data class HlsMedia(
        val segments: List<HlsSegment>,
        val mapUri: String?,
    )

    private fun parseMedia(text: String, base: String): HlsMedia {
        var mediaSequence = 0L
        var mapUri: String? = null
        var keyMethod: String? = null
        var keyUri: String? = null
        var iv: ByteArray? = null
        val segments = ArrayList<HlsSegment>()
        var index = 0
        for (line in text.lines()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            when {
                trimmed.startsWith("#EXT-X-MEDIA-SEQUENCE:") -> {
                    mediaSequence = trimmed.substringAfter(':').toLongOrNull() ?: 0L
                }
                trimmed.startsWith("#EXT-X-MAP:") -> {
                    val attributes = parseAttributes(trimmed.substringAfter(':'))
                    attributes["URI"]?.let { mapUri = resolve(base, it) }
                }
                trimmed.startsWith("#EXT-X-KEY:") -> {
                    val attributes = parseAttributes(trimmed.substringAfter(':'))
                    keyMethod = attributes["METHOD"]
                    if (keyMethod == "NONE") {
                        keyMethod = null
                        keyUri = null
                        iv = null
                    } else {
                        keyUri = attributes["URI"]?.let { resolve(base, it) }
                        iv = attributes["IV"]?.let { parseIv(it) }
                    }
                }
                trimmed.startsWith("#") -> Unit
                else -> {
                    segments.add(
                        HlsSegment(
                            url = resolve(base, trimmed),
                            sequence = mediaSequence + index,
                            keyMethod = keyMethod,
                            keyUri = keyUri,
                            iv = iv,
                        ),
                    )
                    index++
                }
            }
        }
        return HlsMedia(segments, mapUri)
    }

    private fun parseAttributes(text: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        var i = 0
        while (i < text.length) {
            while (i < text.length && (text[i] == ',' || text[i].isWhitespace())) i++
            val start = i
            while (i < text.length && text[i] != '=') i++
            if (i >= text.length) break
            val key = text.substring(start, i).trim()
            i++
            val value = if (i < text.length && text[i] == '"') {
                i++
                val begin = i
                while (i < text.length && text[i] != '"') i++
                val v = text.substring(begin, i)
                if (i < text.length) i++
                v
            } else {
                val begin = i
                while (i < text.length && text[i] != ',') i++
                text.substring(begin, i).trim()
            }
            out[key] = value
        }
        return out
    }

    private fun parseIv(text: String): ByteArray? {
        val hex = text.removePrefix("0x").removePrefix("0X")
        if (hex.length < 32) return null
        return runCatching {
            ByteArray(16) { idx ->
                hex.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
            }
        }.getOrNull()
    }

    private fun sequenceIv(sequence: Long): ByteArray =
        ByteArray(16).also { iv ->
            var value = sequence
            for (i in 15 downTo 8) {
                iv[i] = (value and 0xFF).toByte()
                value = value ushr 8
            }
        }

    private fun fetchText(url: String, referer: String): String {
        if (url.startsWith("file:")) return File(URI(url)).readText()
        val request = request(url, referer)
        client.newCall(request).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            return r.body?.string().orEmpty()
        }
    }

    private fun fetchBytes(url: String, referer: String): ByteArray {
        if (url.startsWith("file:")) return File(URI(url)).readBytes()
        val request = request(url, referer)
        client.newCall(request).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            return r.body?.bytes() ?: throw IOException("响应为空")
        }
    }

    private fun request(url: String, referer: String): Request {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", AnimeRuleEngine.DEFAULT_UA)
            .header("Accept", "*/*")
        if (referer.isNotBlank()) builder.header("Referer", referer)
        runCatching { CookieManager.getInstance().getCookie(url) }
            .getOrNull()?.takeIf { it.isNotBlank() }?.let { builder.header("Cookie", it) }
        return builder.build()
    }

    private fun resolve(base: String, path: String): String {
        if (path.startsWith("http://") || path.startsWith("https://")) return path
        return runCatching { URI(base).resolve(path).toString() }.getOrDefault(path)
    }

    private fun targetFile(record: AnimeDownloadRecord, hls: Boolean): File {
        val context = AppGraph.applicationContext
        val dir = File(context.filesDir, "anime_downloads").apply { mkdirs() }
        val safe = buildString {
            append(record.subjectTitle.take(28))
            append('_')
            append(record.episodeName.take(28))
            append('_')
            append(record.id.takeLast(8))
        }.replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_").ifBlank { record.id.take(24) }
        return File(dir, "$safe.${if (hls) "ts" else "mp4"}")
    }

    private fun find(id: String): AnimeDownloadRecord? = _records.value.firstOrNull { it.id == id }

    private fun update(id: String, transform: (AnimeDownloadRecord) -> AnimeDownloadRecord) {
        _records.value = _records.value.map { if (it.id == id) transform(it) else it }
        save()
    }

    private fun updateProgress(id: String, progress: Float) {
        val current = find(id) ?: return
        if (abs(current.progress - progress) < 0.01f && progress < 1f) return
        _records.value = _records.value.map {
            if (it.id == id) it.copy(progress = progress.coerceIn(0f, 1f)) else it
        }
    }

    private fun save() {
        val pref = prefs ?: return
        val array = JSONArray()
        _records.value.forEach { array.put(it.toJson()) }
        pref.edit().putString(KEY_RECORDS, array.toString()).apply()
    }

    private fun stableId(subjectId: Int, episodeName: String, url: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$subjectId|$episodeName|$url".toByteArray())
            .joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }
        return digest.take(24)
    }

    private fun isWifi(): Boolean {
        val context = AppGraph.applicationContext
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }
}
