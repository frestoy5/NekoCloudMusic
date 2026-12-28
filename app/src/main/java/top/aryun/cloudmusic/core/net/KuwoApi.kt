package top.aryun.cloudmusic.core.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.model.Paged
import top.aryun.cloudmusic.core.model.Playlist
import top.aryun.cloudmusic.core.model.ResolveResult
import top.aryun.cloudmusic.core.model.Song
import top.aryun.cloudmusic.core.model.Source
import top.aryun.cloudmusic.util.NPLogger
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit

/** 当前酷我账号的歌单：likes 为「我喜欢」，playlists 为其余歌单。 */
data class KuwoUserPlaylists(
    val likes: Playlist? = null,
    val playlists: List<Playlist> = emptyList(),
)

/**
 * 酷我音乐公开网页接口。搜索和普通歌曲取链不需要登录；带 Cookie 时按账号请求，
 * 会员歌曲由酷我自己的接口决定能不能放。
 *
 * 我的歌单走 PC 客户端的云同步协议（pl3_getuserlists / pl3_getlist），
 * 歌单曲目优先走网页端 playListInfo；两者都只使用登录后保存的 Cookie。
 */
object KuwoApi {

    private const val TAG = "KuwoApi"
    private const val UA =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36"
    private const val COVER_BASE = "https://img4.kuwo.cn/star/albumcover/500/"
    private const val PC_API = "http://nplserver.kuwo.cn/pl.svc"
    private const val PC_PROD = "MUSIC_9.6.0.0_UG1"

    private val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private fun cookieHeader(): String =
        AppGraph.store.cookieMap(Source.KUWO).entries.joinToString("; ") { "${it.key}=${it.value}" }

    private fun cookieValue(cookie: String, name: String): String {
        val prefix = "$name="
        return cookie.split(';').asSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith(prefix) }
            ?.substring(prefix.length)
            .orEmpty()
    }

    fun isLoggedIn(): Boolean {
        val cookie = cookieHeader()
        return cookieValue(cookie, "userid").isNotBlank() &&
            (cookieValue(cookie, "sid").isNotBlank() || cookieValue(cookie, "websid").isNotBlank())
    }

    private fun enc(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun text(value: String): String = value
        .replace("&nbsp;", " ")
        .replace("&apos;", "'")
        .replace("&#39;", "'")
        .replace("&quot;", "\"")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")
        .trim()

    private fun cover(value: String): String {
        if (value.isBlank()) return ""
        if (value.startsWith("http")) {
            return if (value.startsWith("http://")) "https://" + value.substring(7) else value
        }
        val slash = value.indexOf('/')
        return if (slash < 0) "" else COVER_BASE + value.substring(slash + 1)
    }

    private fun getJson(
        url: String,
        cookie: String = cookieHeader(),
        referer: String = "https://www.kuwo.cn/",
    ): JSONObject {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .header("Referer", referer)
        if (cookie.isNotBlank()) {
            builder.header("Cookie", cookie)
            val token = cookieValue(cookie, "kw_token")
            if (token.isNotBlank()) builder.header("csrf", token)
        }
        http.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) error("酷我音乐 HTTP ${response.code}")
            return JSONObject(response.body?.string().orEmpty())
        }
    }

    /** 酷我 PC 云同步协议请求：uid/sid 来自网页登录保存的 Cookie。 */
    private fun pcCall(op: String, extra: String = ""): JSONObject {
        val cookie = cookieHeader()
        val uid = cookieValue(cookie, "userid")
        val sids = listOf(
            cookieValue(cookie, "sid"),
            cookieValue(cookie, "websid"),
        ).filter { it.isNotBlank() }.distinct()
        if (uid.isBlank() || sids.isEmpty()) error("酷我音乐未登录")
        var lastError: Exception? = null
        for (sid in sids) {
            try {
                val url = "$PC_API?op=${enc(op)}&encode=utf-8&plat=pc&corp=kuwo" +
                    "&uid=${enc(uid)}&sid=${enc(sid)}&devid=0&prod=$PC_PROD" +
                    "&ttime=${System.currentTimeMillis() / 1000}&source=pc$extra"
                val root = getJson(url)
                val code = root.optInt("errcode", 0)
                if (code != 0) error("酷我音乐 ${root.optString("reason")}（$code）")
                return root
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("酷我音乐请求失败")
    }

    /** 酷我网页 wapi 请求：统一补 httpsStatus / reqId / plat / from。 */
    private fun webCall(path: String, query: String): JSONObject {
        val url = "https://wapi.kuwo.cn/api/www/$path?$query" +
            "&httpsStatus=1&reqId=${UUID.randomUUID()}&plat=web_www&from="
        val root = getJson(url)
        val code = root.optInt("code", 200)
        if (code != 200) error("酷我音乐 ${root.optString("msg")}（$code）")
        return root
    }

    private fun parseDurationMs(o: JSONObject): Long {
        val raw = o.opt("duration") ?: o.opt("DURATION") ?: return 0L
        fun normalize(value: Double): Long = when {
            value <= 0.0 -> 0L
            value < 10_000.0 -> (value * 1000.0).toLong()
            else -> value.toLong()
        }
        return when (raw) {
            is Number -> normalize(raw.toDouble())
            is String -> {
                val value = raw.trim()
                if (value.contains(':')) {
                    var total = 0L
                    value.split(':').forEach { part ->
                        total = total * 60L + (part.trim().toLongOrNull() ?: 0L)
                    }
                    total * 1000L
                } else {
                    normalize(value.toDoubleOrNull() ?: 0.0)
                }
            }
            else -> 0L
        }
    }

    private fun mapSong(o: JSONObject): Song? {
        val rawId = o.optString("musicrid").ifBlank {
            o.optString("MUSICRID").ifBlank {
                o.optString("rid").ifBlank { o.optString("id") }
            }
        }
        val rid = rawId.removePrefix("MUSIC_").trim()
        if (rid.isBlank()) return null
        val name = text(
            o.optString("name").ifBlank {
                o.optString("SONGNAME").ifBlank { o.optString("songname") }
            },
        )
        if (name.isBlank()) return null
        val artist = text(o.optString("artist").ifBlank { o.optString("ARTIST") })
        val album = text(
            o.optString("album").ifBlank {
                o.optString("ALBUM").ifBlank { o.optString("falbum") }
            },
        )
        val albumId = o.optString("albumid").ifBlank {
            o.optString("ALBUMID").ifBlank { o.optString("albumId") }
        }.takeIf { it != "0" }.orEmpty()
        val cover = cover(
            o.optString("web_albumpic_short").ifBlank {
                o.optString("pic").ifBlank {
                    o.optString("pic120").ifBlank { o.optString("albumpic") }
                }
            },
        )
        return Song(
            id = rid,
            name = name,
            artist = artist,
            artistId = o.optString("artistid").takeIf { it != "0" }.orEmpty(),
            albumId = albumId,
            albumName = album,
            cover = cover,
            durationMs = parseDurationMs(o),
            source = Source.KUWO,
            playId = rid,
        )
    }

    private fun mapPlaylist(o: JSONObject): Playlist? {
        val id = o.optString("id").ifBlank {
            o.optString("playlistid").ifBlank { o.optString("DC_TARGETID") }
        }.trim()
        if (id.isBlank() || id == "0") return null
        val name = text(o.optString("title").ifBlank { o.optString("name") })
        if (name.isBlank()) return null
        val cover = cover(
            o.optString("pic").ifBlank {
                o.optString("img").ifBlank { o.optString("hts_pic") }
            },
        )
        return Playlist(
            id = id,
            name = name,
            cover = cover,
            intro = text(o.optString("info").ifBlank { o.optString("intro") }),
            author = text(o.optString("nickname").ifBlank { o.optString("userName") }),
            playCount = o.optLong("playcnt", o.optLong("listencnt")),
            songCount = o.optInt(
                "songnum",
                o.optInt("musicnum", o.optInt("total", 0)),
            ),
            source = Source.KUWO,
        )
    }

    private fun isLikesName(name: String): Boolean =
        name.contains("我喜欢") || name.contains("我喜欢的音乐") ||
            name == "喜欢的音乐" || name == "我的喜欢" ||
            name == "我的收藏" || name.contains("我喜欢听")

    /** 我的歌单（PC 云同步协议）。需要已登录；失败时返回空，由曲库决定是否回退推荐。 */
    suspend fun userPlaylists(): KuwoUserPlaylists = withContext(Dispatchers.IO) {
        if (!isLoggedIn()) return@withContext KuwoUserPlaylists()
        runCatching {
            val root = pcCall("pl3_getuserlists")
            val array = root.optJSONArray("plist") ?: JSONArray()
            val all = ArrayList<Playlist>()
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                mapPlaylist(o)?.let { all.add(it) }
            }
            val likes = all.firstOrNull { isLikesName(it.name) }
            KuwoUserPlaylists(
                likes = likes,
                playlists = all.filterNot { likes != null && it.id == likes.id },
            )
        }.getOrDefault(KuwoUserPlaylists())
    }

    /** 曲库未登录或我的歌单为空时的推荐歌单兜底。 */
    suspend fun recommendedPlaylists(limit: Int = 12): List<Playlist> =
        withContext(Dispatchers.IO) {
            val cookie = cookieHeader()
            val uid = cookieValue(cookie, "userid").ifBlank { "0" }
            val sid = cookieValue(cookie, "sid").ifBlank { cookieValue(cookie, "websid") }
            runCatching {
                val root = webCall(
                    "rcm/index/playlist",
                    "loginUid=${enc(uid)}&loginSid=${enc(sid)}",
                )
                val array = root.optJSONObject("data")?.optJSONArray("list")
                val out = ArrayList<Playlist>()
                if (array != null) {
                    for (i in 0 until array.length()) {
                        val o = array.optJSONObject(i) ?: continue
                        mapPlaylist(o)?.let { out.add(it) }
                    }
                }
                out
            }.getOrDefault(emptyList()).take(limit.coerceAtLeast(0))
        }

    /** 歌单元信息：优先网页 playListInfo，失败再回退 PC pl3_getlist。 */
    suspend fun playlistDetail(id: String): Playlist? = withContext(Dispatchers.IO) {
        if (id.isBlank()) return@withContext null
        val web = runCatching {
            val root = webCall("playlist/playListInfo", "pid=${enc(id)}&pn=1&rn=1")
            val data = root.optJSONObject("data") ?: return@runCatching null
            mapPlaylist(data)?.copy(
                songCount = data.optInt(
                    "total",
                    data.optJSONArray("musicList")?.length() ?: 0,
                ),
            )
        }.getOrNull()
        if (web != null) return@withContext web
        runCatching {
            val root = pcCall("pl3_getlist", "&pid=${enc(id)}&sig=0")
            val info = root.optJSONObject("info") ?: return@runCatching null
            Playlist(
                id = info.optString("id").ifBlank { id },
                name = text(info.optString("title")),
                cover = cover(info.optString("pic")),
                songCount = info.optInt("musicnum"),
                source = Source.KUWO,
            )
        }.getOrNull()
    }

    /** 歌单曲目：网页 playListInfo 分页，失败时用 PC pl3_getlist 整单兜底。 */
    suspend fun playlistTracks(
        id: String,
        page: Int = 1,
        pageSize: Int = 100,
    ): Paged<Song> = withContext(Dispatchers.IO) {
        if (id.isBlank()) return@withContext Paged(emptyList(), 0, page, false)
        val p = page.coerceAtLeast(1)
        val n = pageSize.coerceIn(1, 100)
        val web = runCatching {
            val root = webCall("playlist/playListInfo", "pid=${enc(id)}&pn=$p&rn=$n")
            val data = root.optJSONObject("data") ?: error("缺 data")
            val array = data.optJSONArray("musicList")
            val songs = ArrayList<Song>()
            if (array != null) {
                for (i in 0 until array.length()) {
                    val o = array.optJSONObject(i) ?: continue
                    mapSong(o)?.let { songs.add(it) }
                }
            }
            val total = data.optInt("total", songs.size)
            Paged(songs, total, p, p * n < total)
        }.getOrNull()
        if (web != null && (web.items.isNotEmpty() || web.total > 0 || p > 1)) {
            return@withContext web
        }
        if (p > 1) return@withContext Paged(emptyList(), 0, p, false)
        runCatching {
            val root = pcCall("pl3_getlist", "&pid=${enc(id)}&sig=0")
            val info = root.optJSONObject("info") ?: error("缺 info")
            val array = info.optJSONArray("musiclist")
            val songs = ArrayList<Song>()
            if (array != null) {
                for (i in 0 until array.length()) {
                    val o = array.optJSONObject(i) ?: continue
                    mapSong(o)?.let { songs.add(it) }
                }
            }
            Paged(songs, songs.size, 1, false)
        }.getOrDefault(Paged(emptyList(), 0, p, false))
    }

    suspend fun searchSongs(
        keyword: String,
        page: Int = 1,
        pageSize: Int = 30,
    ): Paged<Song> = withContext(Dispatchers.IO) {
        val n = pageSize.coerceIn(1, 50)
        val p = page.coerceAtLeast(1)
        val root = getJson(
            "https://search.kuwo.cn/r.s?client=kt&cluster=0&strategy=2012&ver=mbox" +
                "&encoding=utf8&rformat=json&mobi=1&vipver=1&ft=music&newver=1" +
                "&vermerge=1&show_copyright_off=1&issubtitle=1&correct=1" +
                "&pn=${p - 1}&rn=$n&all=${enc(keyword)}",
        )
        val list = root.optJSONArray("abslist") ?: return@withContext Paged(
            emptyList(), 0, p, false,
        )
        val out = ArrayList<Song>(list.length())
        for (i in 0 until list.length()) {
            val o = list.optJSONObject(i) ?: continue
            val rid = o.optString("DC_TARGETID").trim()
            if (rid.isBlank()) continue
            val name = text(o.optString("SONGNAME")).ifBlank { text(o.optString("NAME")) }
            if (name.isBlank()) continue
            out.add(
                Song(
                    id = rid,
                    name = name,
                    artist = text(o.optString("ARTIST")),
                    albumId = o.optString("ALBUMID"),
                    albumName = text(o.optString("ALBUM")),
                    cover = cover(o.optString("web_albumpic_short")),
                    durationMs = o.optLong("DURATION", 0L) * 1000L,
                    source = Source.KUWO,
                    playId = rid,
                ),
            )
        }
        val total = root.optString("TOTAL").toIntOrNull() ?: out.size
        Paged(out, total, p, p * n < total)
    }

    suspend fun songUrl(song: Song): ResolveResult = withContext(Dispatchers.IO) {
        if (song.id.isBlank()) {
            return@withContext ResolveResult("", "酷我音乐歌曲 ID 为空", source = Source.KUWO)
        }
        val cookie = cookieHeader()
        val quality = AppGraph.store.kuwoQuality
        val br = when (quality) {
            "128" -> "128kmp3"
            "320" -> "320kmp3"
            "lossless" -> "2000kflac"
            else -> ""
        }
        val defaultUrl = "https://wapi.kuwo.cn/api/v1/www/music/playUrl" +
            "?type=music&httpsStatus=1&plat=web_www&mid=${enc(song.id)}"
        val qualityUrl = if (br.isBlank()) {
            defaultUrl
        } else {
            "https://mobi.kuwo.cn/mobi.s?f=web&source=kwplayer_ar_1.1.9_oppo_118980_320.apk" +
                "&type=convert_url_with_sign&rid=${enc(song.id)}&br=$br"
        }
        suspend fun fetchRoot(url: String): JSONObject? = runCatching {
            getJson(url, cookie)
        }.onFailure {
            NPLogger.w(TAG, "取链失败 id=${song.id} quality=$quality：${it.message}")
        }.getOrNull()

        val root = fetchRoot(qualityUrl) ?: return@withContext ResolveResult(
            "", "酷我音乐请求失败", source = Source.KUWO,
        )
        var data = root.optJSONObject("data")
        var url = data?.optString("url").orEmpty()
        // 选无损但歌曲没有 FLAC 时，mobi 接口会降级成 AAC；回退到默认取链，至少拿到可用的高码率。
        if (br.isNotBlank() && (url.isBlank() ||
                (quality == "lossless" && !data?.optString("format").orEmpty().equals("flac", true)))
        ) {
            val fallback = fetchRoot(defaultUrl)
            val fallbackData = fallback?.optJSONObject("data")
            val fallbackUrl = fallbackData?.optString("url").orEmpty()
            if (fallbackUrl.isNotBlank()) {
                data = fallbackData
                url = fallbackUrl
            }
        }
        if (url.isBlank()) {
            val message = root.optString("msg").ifBlank { "酷我音乐未返回可播放地址" }
            return@withContext ResolveResult("", message, source = Source.KUWO)
        }
        ResolveResult(url, source = Source.KUWO)
    }
}
