package top.aryun.cloudmusic.core.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.model.LyricLine
import top.aryun.cloudmusic.core.model.Paged
import top.aryun.cloudmusic.core.model.ResolveResult
import top.aryun.cloudmusic.core.model.Song
import top.aryun.cloudmusic.core.model.Source
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Spotify 官方 Web API 接入（移植自 NeriPlayer-Xposed / SpotifyClient + SpotifyAuth）。
 *
 * 使用官方 OAuth PKCE 登录；不解密受保护音频，只播放 Spotify 公开的 30 秒预览。
 * 歌词来自公开的 LRCLIB 服务。
 */
object SpotifyApi {
    private const val API = "https://api.spotify.com/v1"
    private const val TOKEN_URL = "https://accounts.spotify.com/api/token"
    private const val UA = "NekoMusicA (Spotify Web API)"
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .build()

    const val REDIRECT_URI = "http://127.0.0.1:8080/callback"
    const val SCOPE = "user-read-private playlist-read-private playlist-read-collaborative"

    private fun token(): String = AppGraph.store.spotifyAccessToken().orEmpty()

    fun isLoggedIn(): Boolean = token().isNotEmpty() &&
        !AppGraph.store.spotifyRefreshToken().isNullOrBlank()

    fun loginUrl(clientId: String, state: String, codeChallenge: String): String =
        "https://accounts.spotify.com/authorize?" +
            "client_id=${enc(clientId)}&response_type=code" +
            "&redirect_uri=${enc(REDIRECT_URI)}&scope=${enc(SCOPE)}" +
            "&state=${enc(state)}&code_challenge_method=S256&code_challenge=${enc(codeChallenge)}"

    suspend fun exchangeCode(code: String, verifier: String, clientId: String): Boolean =
        withContext(Dispatchers.IO) {
            val form = FormBody.Builder()
                .add("grant_type", "authorization_code")
                .add("code", code)
                .add("redirect_uri", REDIRECT_URI)
                .add("client_id", clientId)
                .add("code_verifier", verifier)
                .build()
            saveTokens(postToken(form))
        }

    suspend fun refresh(): Boolean = withContext(Dispatchers.IO) {
        val refresh = AppGraph.store.spotifyRefreshToken().orEmpty()
        val clientId = AppGraph.store.spotifyClientId
        if (refresh.isEmpty() || clientId.isEmpty()) return@withContext false
        val form = FormBody.Builder()
            .add("grant_type", "refresh_token")
            .add("refresh_token", refresh)
            .add("client_id", clientId)
            .build()
        saveTokens(postToken(form))
    }

    private fun postToken(form: FormBody): JSONObject {
        client.newCall(Request.Builder().url(TOKEN_URL).post(form).header("User-Agent", UA).build())
            .execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) throw java.io.IOException("Spotify 登录失败：HTTP ${response.code}")
                return JSONObject(body)
            }
    }

    private fun saveTokens(root: JSONObject): Boolean {
        val access = root.optString("access_token", "")
        if (access.isBlank()) return false
        val refresh = root.optString("refresh_token", "").ifBlank { AppGraph.store.spotifyRefreshToken().orEmpty() }
        AppGraph.store.saveSpotifyAuth(access, refresh, root.optLong("expires_in", 3600L))
        return true
    }

    private suspend fun api(url: String): JSONObject {
        if (token().isEmpty()) throw java.io.IOException("Spotify 未登录")
        client.newCall(Request.Builder().url(url)
            .header("Authorization", "Bearer ${token()}")
            .header("User-Agent", UA).build()).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (response.code == 401 && refresh() && token().isNotEmpty()) {
                return api(url)
            }
            if (!response.isSuccessful) throw java.io.IOException("Spotify HTTP ${response.code}")
            return JSONObject(body.ifBlank { "{}" })
        }
    }

    suspend fun searchSongs(keyword: String, page: Int = 1, pageSize: Int = 30): Paged<Song> =
        withContext(Dispatchers.IO) {
            val want = pageSize.coerceIn(1, 50)
            val offset = (page - 1) * want
            val found = api("$API/search?type=track&limit=$want&offset=$offset&q=${enc(keyword)}")
                .optJSONObject("tracks")
            val items = found?.optJSONArray("items")
            val out = ArrayList<Song>()
            for (i in 0 until (items?.length() ?: 0)) {
                val t = items?.optJSONObject(i) ?: continue
                val id = t.optString("id", "")
                if (id.isEmpty()) continue
                val album = t.optJSONObject("album")
                val images = album?.optJSONArray("images")
                val cover = imageAt(images, if ((images?.length() ?: 0) > 1) 1 else 0)
                out.add(Song(
                    id = id,
                    name = t.optString("name", ""),
                    artist = artists(t.optJSONArray("artists")),
                    albumId = album?.optString("id", "").orEmpty(),
                    albumName = album?.optString("name", "").orEmpty(),
                    cover = cover,
                    durationMs = t.optLong("duration_ms", 0L),
                    source = Source.SPOTIFY,
                    playId = id,
                ))
            }
            Paged(out, found?.optInt("total", out.size) ?: out.size, page, offset + out.size < (found?.optInt("total", 0) ?: 0))
        }

    suspend fun recommendedPlaylists(limit: Int = 12): List<top.aryun.cloudmusic.core.model.Playlist> =
        withContext(Dispatchers.IO) {
            runCatching {
                val items = api("$API/browse/categories/party/playlists?limit=$limit")
                    .optJSONObject("playlists")?.optJSONArray("items")
                (0 until (items?.length() ?: 0)).mapNotNull { items?.optJSONObject(it) }.mapNotNull { p ->
                    val id = p.optString("id", "")
                    val name = p.optString("name", "")
                    if (id.isBlank() || name.isBlank()) return@mapNotNull null
                    top.aryun.cloudmusic.core.model.Playlist(
                        id = id,
                        name = name,
                        cover = imageAt(p.optJSONArray("images"), 0),
                        author = p.optJSONObject("owner")?.optString("display_name", "").orEmpty(),
                        songCount = p.optJSONObject("tracks")?.optInt("total", 0) ?: 0,
                        source = Source.SPOTIFY,
                    )
                }
            }.getOrDefault(emptyList())
        }

    suspend fun songUrl(song: Song): ResolveResult = withContext(Dispatchers.IO) {
        val id = song.playId.ifBlank { song.id }
        if (!Regex("[A-Za-z0-9]{10,32}").matches(id)) {
            return@withContext ResolveResult("", "Spotify 曲目 ID 无效", source = Source.SPOTIFY)
        }
        runCatching {
            client.newCall(Request.Builder()
                .url("https://open.spotify.com/embed/track/$id")
                .header("User-Agent", UA).build()).execute().use { response ->
                if (response.code != 200) return@withContext ResolveResult("", "Spotify 没有公开预览", source = Source.SPOTIFY)
                val html = response.body?.string().orEmpty()
                val match = Regex("\"audioPreview\":\\{\"url\":\"([^\"]+)\"").find(html)
                    ?: return@withContext ResolveResult("", "Spotify 没有公开预览", source = Source.SPOTIFY)
                val url = match.groupValues[1].replace("\\u002F", "/")
                if (!url.startsWith("https://")) return@withContext ResolveResult("", "Spotify 预览地址无效", source = Source.SPOTIFY)
                ResolveResult(url = url, source = Source.SPOTIFY)
            }
        }.getOrElse { ResolveResult("", it.message.orEmpty(), source = Source.SPOTIFY) }
    }

    suspend fun lyric(song: Song): List<LyricLine> = withContext(Dispatchers.IO) {
        runCatching {
            val query = "track_name=${enc(song.name)}&artist_name=${enc(song.artist)}" +
                song.albumName.takeIf { it.isNotBlank() }?.let { "&album_name=${enc(it)}" }.orEmpty() +
                song.durationMs.takeIf { it > 0 }?.let { "&duration=${Math.round(it / 1000.0)}" }.orEmpty()
            val body = get("https://lrclib.net/api/get?$query")
            if (body.startsWith("{")) {
                val synced = JSONObject(body).optString("syncedLyrics", "")
                if (synced.isNotBlank()) return@withContext parseLrc(synced)
            }
            val hits = get("https://lrclib.net/api/search?track_name=${enc(song.name)}&artist_name=${enc(song.artist)}")
            if (!hits.startsWith("[")) return@withContext emptyList<LyricLine>()
            val arr = JSONArray(hits)
            for (i in 0 until arr.length()) {
                val synced = arr.optJSONObject(i)?.optString("syncedLyrics", "").orEmpty()
                if (synced.isNotBlank()) return@withContext parseLrc(synced)
            }
            emptyList<LyricLine>()
        }.getOrDefault(emptyList())
    }

    private fun get(url: String): String {
        client.newCall(Request.Builder().url(url).header("User-Agent", UA).build()).execute().use { response ->
            if (!response.isSuccessful) return ""
            return response.body?.string().orEmpty()
        }
    }

    private fun parseLrc(raw: String): List<LyricLine> = raw.lineSequence().mapNotNull { line ->
        val match = Regex("\\[(\\d+):(\\d+(?:\\.\\d+)?)]\\s*(.*)").find(line) ?: return@mapNotNull null
        val min = match.groupValues[1].toLongOrNull() ?: return@mapNotNull null
        val sec = match.groupValues[2].toDoubleOrNull() ?: return@mapNotNull null
        LyricLine((min * 60_000 + sec * 1000).toLong(), match.groupValues[3])
    }.toList()

    private fun artists(a: JSONArray?): String =
        (0 until (a?.length() ?: 0)).mapNotNull { a?.optJSONObject(it)?.optString("name", "") }
            .filter { it.isNotBlank() }.joinToString(" / ")

    private fun imageAt(images: JSONArray?, index: Int): String =
        images?.optJSONObject(index)?.optString("url", "").orEmpty()

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
}
