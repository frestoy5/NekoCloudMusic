package top.aryun.cloudmusic.core.net

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.model.LyricLine
import top.aryun.cloudmusic.core.model.Paged
import top.aryun.cloudmusic.core.model.ResolveResult
import top.aryun.cloudmusic.core.model.Song
import top.aryun.cloudmusic.core.model.Source
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * 汽水音乐直连接入（移植自 NeriPlayer-Xposed / QishuiClient）。
 *
 * 网关只对汽水客户端自身的签名请求开放；本实现使用当前账号的 Cookie 直接请求公开接口，
 * 能取回的数据取决于服务端是否接受，加密音频（spade_a）不解密。
 */
object QishuiApi {
    private const val HOST = "https://api.qishui.com"
    private const val UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Mobile Safari/537.36"
    private val JSON = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .build()
    private val cursors = ConcurrentHashMap<String, String>()
    private val lyrics = ConcurrentHashMap<String, String>()

    private fun cookieHeader(): String =
        AppGraph.store.cookieMap(Source.QISHUI).entries.joinToString("; ") { "${it.key}=${it.value}" }

    private fun call(method: String, path: String, body: JSONObject? = null): JSONObject {
        val builder = Request.Builder()
            .url(HOST + path)
            .header("User-Agent", UA)
            .header("Cookie", cookieHeader())
            .header("Referer", "https://music.qishui.com/")
        val payload = if (method == "POST") {
            (body ?: JSONObject()).toString().toRequestBody(JSON)
        } else null
        if (payload != null) builder.post(payload) else builder.get()
        client.newCall(builder.build()).execute().use { response ->
            val text = response.body?.string().orEmpty().trim()
            if (!response.isSuccessful) throw java.io.IOException("汽水音乐 HTTP ${response.code}")
            if (text.isEmpty() || text == "null") return JSONObject()
            return JSONObject(text)
        }
    }

    suspend fun searchSongs(keyword: String, page: Int = 1, pageSize: Int = 30): Paged<Song> =
        withContext(Dispatchers.IO) {
            val body = JSONObject()
                .put("q", keyword)
                .put("search_id", System.currentTimeMillis().toString())
                .put("search_method", "input")
                .put("search_type", "track")
            cursors["$keyword|$page"]?.let { body.put("cursor", it) }
            val root = call("POST", "/luna/search/track", body)
            val tracks = ArrayList<JSONObject>()
            collectTracks(root, tracks, 0)
            val out = tracks.mapNotNull { toSong(it) }.distinctBy { it.id }
            val next = findString(root, "next_cursor", "nextCursor", 0)
            if (next.isNotEmpty()) cursors["$keyword|${page + 1}"] = next
            val total = if (next.isNotEmpty()) page * pageSize + out.size + 1 else (page - 1) * pageSize + out.size
            Paged(out, total, page, next.isNotEmpty())
        }

    suspend fun recommendedPlaylists(limit: Int = 12): List<top.aryun.cloudmusic.core.model.Playlist> =
        withContext(Dispatchers.IO) {
            runCatching {
                val root = call("GET", "/luna/explore/playlist/recommend?count=$limit")
                val lists = ArrayList<JSONObject>()
                collectKeyed(root, "playlists", lists, 0)
                lists.mapNotNull { obj ->
                    val id = text(obj, "id").ifBlank { text(obj, "playlist_id") }
                    val name = text(obj, "name").ifBlank { text(obj, "title") }
                    if (id.isBlank() || name.isBlank()) return@mapNotNull null
                    top.aryun.cloudmusic.core.model.Playlist(
                        id = id,
                        name = name,
                        cover = coverOf(obj),
                        author = text(obj, "author"),
                        songCount = obj.optInt("song_count", obj.optInt("track_count", 0)),
                        source = Source.QISHUI,
                    )
                }
            }.getOrDefault(emptyList())
        }

    suspend fun lyric(song: Song): List<LyricLine> = withContext(Dispatchers.IO) {
        val raw = lyrics[song.playId.ifBlank { song.id }].orEmpty()
        if (raw.isBlank()) return@withContext emptyList<LyricLine>()
        parseLrc(raw)
    }

    suspend fun songUrl(song: Song): ResolveResult = withContext(Dispatchers.IO) {
        val id = song.playId.ifBlank { song.id }
        val root = call("POST", "/luna/media_v2", JSONObject()
            .put("media", JSONArray().put(JSONObject().put("id", id).put("type", "track")))
            .put("scene", "search").put("scene_name", "search_result"))
        val tracks = ArrayList<JSONObject>()
        collectTracks(root, tracks, 0)
        val track = tracks.firstOrNull { id == idOf(it) } ?: return@withContext ResolveResult("", "汽水音乐没有返回播放信息", source = Source.QISHUI)
        val modelText = track.optJSONObject("player_info")?.optString("video_model", "")
            ?.ifBlank { track.optJSONObject("playerInfo")?.optString("videoModel", "") }.orEmpty()
        if (modelText.isEmpty()) return@withContext ResolveResult("", "汽水音乐播放链接已加密", source = Source.QISHUI)
        val renditions = ArrayList<JSONObject>()
        collectRenditions(if (modelText.trim().startsWith("[")) JSONArray(modelText) else JSONObject(modelText), renditions, 0)
        val want = 320_000L
        val best = renditions.filter {
            it.optString("spade_a", "").isEmpty() && it.optString("play_auth", "").isEmpty()
        }.minByOrNull { kotlin.math.abs(it.optLong("bitrate", 0L) - want) }
            ?: return@withContext ResolveResult("", "汽水音乐没有可播放的音频（加密内容不解密）", source = Source.QISHUI)
        val url = https(decodeUrl(best.optString("main_url", best.optString("backup_url_1", ""))))
        if (!url.startsWith("http")) return@withContext ResolveResult("", "汽水音乐没有返回直链", source = Source.QISHUI)
        ResolveResult(url = url, source = Source.QISHUI)
    }

    private fun toSong(t: JSONObject): Song? {
        val id = idOf(t)
        val name = text(t, "name")
        if (id.isEmpty() || name.isEmpty()) return null
        val album = t.optJSONObject("album")
        rememberLyric(t, id)
        return Song(
            id = id,
            name = name,
            artist = names(t.opt("artists")),
            albumId = album?.let { idOf(it) }.orEmpty(),
            albumName = album?.let { text(it, "name") }.orEmpty(),
            cover = coverOf(album ?: t),
            durationMs = durationMs(t.opt("duration")),
            source = Source.QISHUI,
            playId = id,
        )
    }

    private fun rememberLyric(t: JSONObject, id: String) {
        val content = t.optJSONObject("lyric")?.optString("content", "").orEmpty()
        if (content.isNotEmpty()) lyrics[id] = content
    }

    private fun parseLrc(raw: String): List<LyricLine> = raw.lineSequence().mapNotNull { line ->
        val match = Regex("\\[(\\d+):(\\d+(?:\\.\\d+)?)]\\s*(.*)").find(line) ?: return@mapNotNull null
        val min = match.groupValues[1].toLongOrNull() ?: return@mapNotNull null
        val sec = match.groupValues[2].toDoubleOrNull() ?: return@mapNotNull null
        LyricLine((min * 60_000 + sec * 1000).toLong(), match.groupValues[3])
    }.toList()

    private fun isTrack(o: JSONObject): Boolean =
        idOf(o).isNotEmpty() && text(o, "name").isNotEmpty() &&
            (o.has("artists") || o.has("album") || o.has("duration") || o.has("player_info") || o.has("playerInfo"))

    private fun collectTracks(node: Any?, out: MutableList<JSONObject>, depth: Int = 0) {
        if (depth > 14) return
        when (node) {
            is JSONObject -> {
                if (isTrack(node)) out.add(node)
                else node.keys().forEach { collectTracks(node.opt(it), out, depth + 1) }
            }
            is JSONArray -> for (i in 0 until node.length()) collectTracks(node.opt(i), out, depth + 1)
        }
    }

    private fun collectKeyed(node: Any?, key: String, out: MutableList<JSONObject>, depth: Int = 0) {
        if (depth > 10) return
        when (node) {
            is JSONObject -> {
                val arr = node.optJSONArray(key)
                if (arr != null) {
                    for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { out.add(it) }
                    return
                }
                node.keys().forEach { collectKeyed(node.opt(it), key, out, depth + 1) }
            }
            is JSONArray -> for (i in 0 until node.length()) collectKeyed(node.opt(i), key, out, depth + 1)
        }
    }

    private fun collectRenditions(node: Any?, out: MutableList<JSONObject>, depth: Int = 0) {
        if (depth > 8) return
        when (node) {
            is JSONObject -> {
                if (node.has("main_url") || node.has("backup_url_1")) out.add(node)
                else node.keys().forEach { collectRenditions(node.opt(it), out, depth + 1) }
            }
            is JSONArray -> for (i in 0 until node.length()) collectRenditions(node.opt(i), out, depth + 1)
        }
    }

    private fun findString(node: Any?, a: String, b: String, depth: Int = 0): String {
        if (depth > 6) return ""
        when (node) {
            is JSONObject -> {
                val v = node.optString(a, node.optString(b, ""))
                if (v.isNotEmpty() && v != "null") return v
                node.keys().forEach {
                    val r = findString(node.opt(it), a, b, depth + 1)
                    if (r.isNotEmpty()) return r
                }
            }
            is JSONArray -> for (i in 0 until node.length()) {
                val r = findString(node.opt(i), a, b, depth + 1)
                if (r.isNotEmpty()) return r
            }
        }
        return ""
    }

    private fun idOf(o: JSONObject): String =
        o.opt("id")?.takeIf { it != JSONObject.NULL }?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() && it != "0" }.orEmpty()

    private fun text(o: JSONObject, key: String): String =
        o.optString(key, "").trim().takeIf { it != "null" }.orEmpty()

    private fun names(artists: Any?): String {
        if (artists !is JSONArray) return ""
        return (0 until artists.length()).mapNotNull { artists.optJSONObject(it) }
            .mapNotNull { text(it, "name").takeIf { n -> n.isNotEmpty() } }
            .joinToString(" / ")
    }

    private fun durationMs(v: Any?): Long {
        val n = v?.toString()?.trim()?.toLongOrNull() ?: return 0L
        return if (n in 1L until 10_000L) n * 1000L else n
    }

    private fun coverOf(o: JSONObject): String {
        for (key in arrayOf("cover_model", "coverModel", "cover", "url_cover", "urlCover")) {
            val url = urlInfo(o.optJSONObject(key)) ?: continue
            if (url.isNotEmpty()) return url
        }
        return ""
    }

    private fun urlInfo(info: JSONObject?): String? {
        val urls = info?.optJSONArray("urls") ?: return null
        for (i in 0 until urls.length()) {
            val u = https(urls.optString(i, ""))
            if (u.startsWith("http")) return u
        }
        return null
    }

    private fun https(url: String): String = when {
        url.startsWith("http://") -> "https://" + url.substring(7)
        url.isEmpty() -> ""
        else -> url
    }

    private fun decodeUrl(value: String): String {
        if (value.isEmpty() || value.startsWith("http")) return value
        return runCatching {
            String(Base64.decode(value, Base64.DEFAULT), Charsets.UTF_8).trim()
        }.getOrDefault("")
    }

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
    private fun locale(): Locale = Locale.ROOT
}
