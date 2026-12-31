package top.aryun.cloudmusic.core.customsource

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.*
import okhttp3.OkHttpClient
import okhttp3.Request
import top.aryun.cloudmusic.BuildConfig
import top.aryun.cloudmusic.core.model.ResolveResult
import top.aryun.cloudmusic.core.model.Song
import top.aryun.cloudmusic.core.model.Source
import top.aryun.cloudmusic.util.NPLogger
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Imports LX / MusicFree scripts and resolves playback URLs through enabled sources.
 * Scripts are untrusted input and always run in a private QuickJS context without app cookies.
 */
class CustomSourceManager(context: Context) {
    private val context = context.applicationContext
    val store = CustomSourceStore(this.context)
    val sources: StateFlow<List<CustomSource>> = store.sources

    private val lxPreload by lazy { asset("customsource/lx_preload.js") }
    private val mfModules by lazy { asset("customsource/musicfree_modules.js") }
    private val mfPreload by lazy { asset("customsource/musicfree_preload.js") }

    private val lxRuntime by lazy { LxRuntime(lxPreload) }
    private val mfRuntime by lazy {
        MusicFreeRuntime(
            utilities = lxPreload,
            modules = mfModules,
            preload = mfPreload,
            appVersion = BuildConfig.VERSION_NAME,
        )
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .build()

    fun preferCustom(): Boolean = store.preferCustom()
    fun setPreferCustom(value: Boolean) = store.setPreferCustom(value)

    suspend fun importFromText(text: String, filename: String = "粘贴的音源.js"): CustomSource {
        val value = text.trim()
        if (value.startsWith("http://") || value.startsWith("https://")) return importFromUrl(value)
        val bytes = value.toByteArray(Charsets.UTF_8)
        return importBytes(bytes, filename)
    }

    suspend fun importFromUrl(url: String): CustomSource = withContext(Dispatchers.IO) {
        val filename = Uri.parse(url).lastPathSegment?.take(80)?.ifBlank { "网络音源.js" } ?: "网络音源.js"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0")
            .build()
        val bytes = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("下载失败：HTTP ${response.code}")
            val body = response.body ?: throw IOException("下载失败：响应为空")
            val length = body.contentLength()
            if (length > MAX_CUSTOM_SOURCE_BYTES) throw IOException("脚本超过 1 MB")
            body.byteStream().use { it.readLimited(MAX_CUSTOM_SOURCE_BYTES + 1) }
        }
        if (bytes.isEmpty()) throw IOException("下载失败：响应为空")
        importBytes(bytes, filename)
    }

    suspend fun importFromUri(uri: Uri, filename: String? = null): CustomSource = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(uri)?.use {
            it.readLimited(MAX_CUSTOM_SOURCE_BYTES + 1)
        } ?: throw IOException("无法打开文件")
        val name = filename ?: context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: "本地音源.js"
        importBytes(bytes, name)
    }

    suspend fun importBytes(bytes: ByteArray, filename: String = "音源.js"): CustomSource = withContext(Dispatchers.IO) {
        if (bytes.size !in 1..MAX_CUSTOM_SOURCE_BYTES) {
            throw IOException("脚本必须为 1 MB 以内的 UTF-8 文件")
        }
        val code = try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
                .removePrefix("\uFEFF")
        } catch (_: java.nio.charset.CharacterCodingException) {
            throw IOException("脚本不是有效的 UTF-8 文本")
        }
        val id = MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it.toInt() and 255) }
        val looksMf = Regex("""\bmodule\.exports\b|\bexports\.""").containsMatchIn(code)
        val looksLx = Regex("""\blx\.(?:on|send|request|setup)\b""").containsMatchIn(code)
        val preferred = if (looksMf) "mf" else "lx"
        val imported = runCatching {
            if (preferred == "mf") importMusicFree(id, code, filename)
            else importLx(id, code, filename)
        }.getOrElse { firstError ->
            // Avoid guessing wrong on scripts that use a wrapper. In particular, some
            // LX bundles contain `module.exports` inside helper libraries; if the LX probe
            // is needed, it is tried when the script clearly uses lx APIs.
            val alternate = if (preferred == "mf") "lx" else "mf"
            val shouldRetry = if (alternate == "lx") looksLx else !looksLx
            if (!shouldRetry) throw firstError
            runCatching {
                if (alternate == "mf") importMusicFree(id, code, filename)
                else importLx(id, code, filename)
            }.getOrElse { throw firstError }
        }
        store.add(imported, code)
        imported
    }

    private suspend fun importLx(id: String, code: String, filename: String): CustomSource {
        val tags = lxHeaderTags(code)
        val name = tags["name"]?.takeIf { it.isNotBlank() }
            ?: filename.removeSuffix(".js").take(128).ifBlank { "LX 音源" }
        val script = LxScriptInfo(
            id = id,
            name = name,
            version = tags["version"].orEmpty(),
            author = tags["author"].orEmpty(),
            description = tags["description"].orEmpty(),
            homepage = tags["homepage"].orEmpty(),
        )
        val capabilities = lxRuntime.use(script, code) { sources }
        return CustomSource(
            id = id,
            name = name,
            type = "lx",
            version = script.version,
            author = script.author,
            description = script.description,
            homepage = script.homepage,
            sources = capabilities,
            canResolve = true,
        )
    }

    private suspend fun importMusicFree(id: String, code: String, filename: String): CustomSource {
        val inspected = mfRuntime.use(code) { inspect() }
        val platform = (inspected["name"] as? JsonPrimitive)?.contentOrNull.orEmpty().take(128)
        val name = platform.takeIf { it.isNotBlank() }
            ?: filename.removeSuffix(".js").take(128).ifBlank { "MusicFree 插件" }
        val canSearch = (inspected["canSearch"] as? JsonPrimitive)?.booleanOrNull ?: false
        val canResolve = (inspected["canResolve"] as? JsonPrimitive)?.booleanOrNull ?: false
        if (!canSearch && !canResolve) throw IOException("插件没有可用的搜索或播放能力")
        val variables = (inspected["userVariables"] as? JsonArray)?.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val key = (obj["key"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
            if (key.isBlank()) return@mapNotNull null
            CustomSourceVariable(key.take(128), (obj["name"] as? JsonPrimitive)?.contentOrNull?.take(128) ?: key)
        }.orEmpty()
        return CustomSource(
            id = id,
            name = name,
            type = "mf",
            platform = platform,
            version = (inspected["version"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            author = (inspected["author"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            canSearch = canSearch,
            canResolve = canResolve,
            userVariables = variables,
        )
    }

    private fun lxHeaderTags(code: String): Map<String, String> {
        val header = code.take(16_384).trimStart().takeIf { it.startsWith("/*") }
            ?.substringBefore("*/") ?: return emptyMap()
        return buildMap {
            for (name in listOf("name", "version", "author", "description", "homepage")) {
                val value = Regex("(?m)^\\s*\\*?\\s*@$name\\s+([^\\r\\n]+)")
                    .find(header)?.groupValues?.getOrNull(1)?.trim()?.take(512).orEmpty()
                if (value.isNotBlank()) put(name, value)
            }
        }
    }

    /**
     * Resolve through enabled sources in import order. Returns null when none produced a URL.
     * [quality] follows the app's playQuality values (standard/higher/exhigh/lossless/hires).
     */
    suspend fun resolve(song: Song, quality: String = "exhigh"): ResolveResult? {
        val enabled = store.snapshot().filter { it.enabled }.let { list ->
            if (song.customSourceId.isBlank()) list
            else list.sortedBy { if (it.id == song.customSourceId) 0 else 1 }
        }
        if (enabled.isEmpty()) return null
        for (source in enabled) {
            val url = try {
                withTimeoutOrNull(20_000) {
                    if (source.isLx) resolveLx(source, song, quality) else resolveMusicFree(source, song, quality)
                }
            } catch (e: Exception) {
                NPLogger.w(TAG, "自定义音源 ${source.name} 解析失败：${e.message}")
                null
            }
            if (!url.isNullOrBlank() && (url.startsWith("http://") || url.startsWith("https://"))) {
                return ResolveResult(url = url, source = song.source)
            }
        }
        return null
    }

    /**
     * Runs a MusicFree plugin's own search. LX sources intentionally have no search
     * capability; the search UI discovers their declared platforms and uses the
     * corresponding built-in search instead.
     */
    suspend fun searchMusicFree(query: String, source: CustomSource): List<Song> {
        if (query.isBlank() || !source.isMusicFree || !source.canSearch) return emptyList()
        val code = store.code(source.id)
        return mfRuntime.use(code, source.variables) {
            val result = call(
                "search",
                buildJsonArray {
                    add(JsonPrimitive(query))
                    add(JsonPrimitive(1))
                    add(JsonPrimitive("music"))
                },
            )
            val data = when (result) {
                is JsonObject -> result["data"] as? JsonArray
                is JsonArray -> result
                else -> null
            } ?: return@use emptyList()
            data.mapNotNull { element ->
                (element as? JsonObject)?.let { parseMusicFreeSong(it, source) }
            }
        }
    }

    private suspend fun resolveLx(source: CustomSource, song: Song, quality: String): String? {
        val lxSource = when (song.source) {
            Source.NETEASE -> "wy"
            Source.QQ -> "tx"
            Source.KUGOU -> "kg"
            Source.KUWO -> "kw"
            Source.MIGU -> "mg"
            else -> return null
        }
        val capability = source.sources[lxSource] ?: return null
        if ("musicUrl" !in capability.actions) return null
        val musicInfo = lxMusicInfo(song, lxSource, capability.qualitys)
        val qualities = lxQualities(quality).filter { it in capability.qualitys }
            .ifEmpty { capability.qualitys }
        if (qualities.isEmpty()) return null
        val script = LxScriptInfo(
            id = source.id,
            name = source.name,
            version = source.version,
            author = source.author,
            description = source.description,
            homepage = source.homepage,
        )
        val code = store.code(source.id)
        return lxRuntime.use(script, code) {
            for (type in qualities) {
                val url = runCatching { musicUrl(lxSource, musicInfo, type) }.getOrNull()
                if (!url.isNullOrBlank()) return@use url
            }
            null
        }
    }

    private suspend fun resolveMusicFree(source: CustomSource, song: Song, quality: String): String? {
        if (!source.canResolve && !source.canSearch) return null
        val code = store.code(source.id)
        return mfRuntime.use(code, source.variables) {
            var item: JsonObject? = null
            if (source.canSearch) {
                val query = listOf(song.name, song.artist).filter { it.isNotBlank() }.joinToString(" ")
                val result = runCatching {
                    call("search", buildJsonArray {
                        add(JsonPrimitive(query))
                        add(JsonPrimitive(1))
                        add(JsonPrimitive("music"))
                    })
                }.getOrNull()
                val data = (result as? JsonObject)?.get("data") as? JsonArray
                item = pickMusicFreeItem(data, song)
            }
            if (item == null && !source.canSearch) {
                item = buildJsonObject {
                    put("id", song.id)
                    put("platform", song.source.id)
                    put("title", song.name)
                    put("artist", song.artist)
                    put("album", song.albumName)
                    put("duration", song.durationMs)
                    put("artwork", song.cover)
                }
            }
            if (item == null) return@use null
            if (!source.canResolve) {
                return@use (item["url"] as? JsonPrimitive)?.contentOrNull
            }
            val result = call("getMediaSource", buildJsonArray {
                add(item)
                add(JsonPrimitive(musicFreeQuality(quality)))
            })
            val url = when (result) {
                is JsonPrimitive -> result.contentOrNull
                is JsonObject -> (result["url"] as? JsonPrimitive)?.contentOrNull
                else -> null
            }
            if (!url.isNullOrBlank() && result is JsonObject) {
                val headers = LinkedHashMap<String, String>()
                (result["headers"] as? JsonObject)?.forEach { (key, value) ->
                    val text = (value as? JsonPrimitive)?.contentOrNull
                    if (!text.isNullOrBlank()) headers[key] = text
                }
                val ua = (result["userAgent"] as? JsonPrimitive)?.contentOrNull
                if (!ua.isNullOrBlank() && headers.keys.none { it.equals("User-Agent", true) }) {
                    headers["User-Agent"] = ua
                }
                if (headers.isNotEmpty()) CustomSourceHeaders.register(url, headers)
            }
            url
        }
    }

    private fun pickMusicFreeItem(data: JsonArray?, song: Song): JsonObject? {
        if (data == null) return null
        val items = data.mapNotNull { it as? JsonObject }
        if (items.isEmpty()) return null
        val wantedTitle = normalize(song.name)
        val wantedArtist = normalize(song.artist)
        val scored = items.mapIndexed { index, item ->
            val title = normalize((item["title"] as? JsonPrimitive)?.contentOrNull.orEmpty())
            val artist = normalize((item["artist"] as? JsonPrimitive)?.contentOrNull.orEmpty())
            val score = when {
                title == wantedTitle && (wantedArtist.isBlank() || artist.contains(wantedArtist)) -> 100
                title == wantedTitle -> 80
                title.contains(wantedTitle) && wantedTitle.isNotBlank() -> 60
                wantedTitle.contains(title) && title.isNotBlank() -> 50
                artist.contains(wantedArtist) && wantedArtist.isNotBlank() -> 30
                else -> 0
            }
            index to (item to score)
        }
        return scored.maxByOrNull { it.second.second }?.second?.first ?: items.firstOrNull()
    }

    private fun normalize(value: String): String =
        value.lowercase(Locale.ROOT).replace(Regex("[\\s\\p{Punct}，。！？、：；（）【】《》]+"), "")

    private fun lxMusicInfo(song: Song, lxSource: String, qualities: List<String>): JsonObject = buildJsonObject {
        val songmid = song.playId.ifBlank { song.id }
        val mediaMid = song.playSubId.ifBlank { songmid }
        val hash = song.playId.ifBlank { song.id.removePrefix("cloud:") }
        val interval = formatInterval(song.durationMs)
        put("songmid", songmid)
        put("strMediaMid", mediaMid)
        put("media_mid", mediaMid)
        put("img", song.cover)
        put("typeUrl", buildJsonObject {})
        put("types", buildJsonArray {
            for (quality in qualities.distinct()) {
                add(buildJsonObject {
                    put("type", quality)
                    if (lxSource == "kg") put("hash", hash)
                    put("size", JsonNull)
                })
            }
        })
        put("_types", buildJsonObject {
            for (quality in qualities.distinct()) {
                put(quality, buildJsonObject {
                    if (lxSource == "kg") put("hash", hash)
                    put("size", JsonNull)
                })
            }
        })
        put("rid", song.id)
        put("musicrid", song.id)
        put("id", song.id)
        put("contentId", song.playId.ifBlank { song.id })
        put("copyrightId", song.playSubId)
        put("name", song.name)
        put("singer", song.artist)
        put("albumName", song.albumName)
        put("albumId", song.albumId)
        put("interval", interval)
        put("duration", song.durationMs)
        put("source", lxSource)
        // Netease LX sources often read the numeric id directly as songmid.
        when (lxSource) {
            "wy" -> put("songmid", song.id)
            "kw" -> put("rid", song.id)
            "kg" -> put("hash", hash)
            "tx" -> {
                put("albumMid", song.albumId)
                put("songId", song.sourceSongId.ifBlank { song.id })
            }
        }
    }

    private fun formatInterval(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "%02d:%02d".format(Locale.ROOT, minutes, seconds)
    }

    private fun lxQualities(quality: String): List<String> = when (quality.lowercase(Locale.ROOT)) {
        "standard" -> listOf("128k")
        "higher" -> listOf("320k", "128k")
        "lossless" -> listOf("flac", "flac24bit", "320k", "128k")
        "hires" -> listOf("flac24bit", "hires", "flac", "320k", "128k")
        else -> listOf("exhigh", "320k", "128k")
    }

    private fun musicFreeQuality(quality: String): String = when (quality.lowercase(Locale.ROOT)) {
        "standard" -> "standard"
        "higher", "exhigh" -> "high"
        "lossless", "hires" -> "super"
        else -> "high"
    }

    private fun asset(path: String): String =
        context.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }

    private companion object {
        const val TAG = "CustomSource"
    }
}

/** Converts a MusicFree search item into the app's playback model. */
internal fun parseMusicFreeSong(item: JsonObject, source: CustomSource): Song? {
    fun text(key: String): String = when (val value = item[key]) {
        is JsonPrimitive -> value.contentOrNull.orEmpty()
        is JsonArray -> value.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.joinToString("/")
        else -> ""
    }

    val title = text("title").ifBlank { text("name") }
    if (title.isBlank()) return null
    val rawId = text("id").ifBlank { text("url") }
    val artist = text("artist").ifBlank { text("singer") }.ifBlank { "未知艺人" }
    val cover = text("artwork").ifBlank { text("cover") }.ifBlank { text("pic") }
    val duration = text("duration").toLongOrNull() ?: 0L
    val durationMs = if (duration in 1L..9_999L) duration * 1000L else duration
    val detected = source.platformSource()
    val resultSource = when (detected) {
        Source.NETEASE, Source.QQ, Source.KUGOU, Source.KUWO, Source.MIGU -> detected
        else -> Source.NETEASE
    }
    return Song(
        id = "mf:${source.id.take(12)}:${rawId.ifBlank { "$title|$artist" }}",
        name = title,
        artist = artist,
        albumName = text("album").ifBlank { text("albumName") },
        cover = cover,
        durationMs = durationMs,
        source = resultSource,
        playId = rawId,
        sourceSongId = rawId,
        customSourceId = source.id,
    )
}
