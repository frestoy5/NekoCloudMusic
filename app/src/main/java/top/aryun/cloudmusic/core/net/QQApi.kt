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
import top.aryun.cloudmusic.core.model.Paged
import top.aryun.cloudmusic.core.model.LyricLine
import top.aryun.cloudmusic.core.model.Parsers
import top.aryun.cloudmusic.core.model.Playlist
import top.aryun.cloudmusic.core.model.ResolveResult
import top.aryun.cloudmusic.core.model.Song
import top.aryun.cloudmusic.core.model.Source
import top.aryun.cloudmusic.util.NPLogger
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * QQ 音乐公开网页接口。搜索用 [SEARCH_HOST] 的 `search_for_qq_cp`：老的
 * `client_search_cp` 已经会返回 HTTP 500，搜索页改用前者，并保留旧域名兜底。
 *
 * 登录 Cookie 可选：有 Cookie 时按账号请求音质，没有时走公开的 128k/320k 档。
 * 歌单详情、推荐歌单和搜索不需要登录；首页推荐歌单使用公开分类接口。
 */
object QQApi {

    private const val TAG = "QQApi"
    private const val SEARCH_HOST = "shc.y.qq.com"
    private const val FALLBACK_SEARCH_HOST = "c.y.qq.com"
    private const val UA =
        "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/120 Mobile Safari/537.36"
    private const val URL_TTL_MS = 5 * 60_000L
    private const val PLAYLIST_TTL_MS = 2 * 60_000L

    private val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private val guid: String by lazy {
        (1_000_000_000L + Random.nextLong(9_000_000_000L)).toString()
    }

    private val urlCache = ConcurrentHashMap<String, Pair<String, Long>>()
    private val playlistCache = ConcurrentHashMap<String, Pair<JSONObject, Long>>()

    private fun cookieHeader(): String =
        AppGraph.store.cookieMap(Source.QQ).entries.joinToString("; ") { "${it.key}=${it.value}" }

    private fun cookieValue(cookie: String, name: String): String {
        val prefix = "$name="
        return cookie.split(';').asSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith(prefix) }
            ?.substring(prefix.length)
            .orEmpty()
    }

    private fun uin(cookie: String): String {
        val raw = cookieValue(cookie, "uin").ifBlank { cookieValue(cookie, "wxuin") }
        return raw.replace("[^0-9]".toRegex(), "").ifBlank { "0" }
    }

    /** HOV 实测：musicu 搜索 / 歌词接口更认 Cookie 里的 uin 原值（可能带 o 前缀）。 */
    private fun rawUin(cookie: String): String =
        cookieValue(cookie, "uin").ifBlank { cookieValue(cookie, "wxuin") }.ifBlank { "0" }

    private fun musicKey(cookie: String): String =
        cookieValue(cookie, "qm_keyst").ifBlank { cookieValue(cookie, "qqmusic_key") }

    fun isLoggedIn(): Boolean {
        val cookie = cookieHeader()
        val hasUin = uin(cookie) != "0"
        val hasKey = cookieValue(cookie, "qm_keyst").isNotBlank() ||
            cookieValue(cookie, "qqmusic_key").isNotBlank()
        return hasUin && hasKey
    }

    private fun enc(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun normalCover(url: String): String =
        if (url.startsWith("http://")) "https://" + url.substring(7) else url

    private fun decodeHtml(value: String): String = value
        .replace("&nbsp;", " ")
        .replace("&apos;", "'")
        .replace("&#39;", "'")
        .replace("&quot;", "\"")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")
        .trim()

    private fun stripJsonp(body: String): String {
        val text = body.trim()
        if (text.startsWith("{")) return text
        val open = text.indexOf('(')
        val close = text.lastIndexOf(')')
        return if (open >= 0 && close > open) text.substring(open + 1, close) else text
    }

    private fun getJson(
        url: String,
        cookie: String = cookieHeader(),
        referer: String = "https://y.qq.com/",
    ): JSONObject {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .header("Referer", referer)
        if (cookie.isNotBlank()) builder.header("Cookie", cookie)
        http.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) error("QQ 音乐 HTTP ${response.code}")
            val body = response.body?.string().orEmpty()
            return JSONObject(stripJsonp(body))
        }
    }

    private fun postJson(
        url: String,
        body: JSONObject,
        cookie: String = cookieHeader(),
        referer: String = "https://y.qq.com/",
    ): JSONObject {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .header("Referer", referer)
            .header("Content-Type", "application/json; charset=utf-8")
            .header("Accept", "application/json, text/plain, */*")
        if (cookie.isNotBlank()) builder.header("Cookie", cookie)
        val request = builder
            .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("QQ 音乐 HTTP ${response.code}")
            val text = response.body?.string().orEmpty()
            return JSONObject(stripJsonp(text))
        }
    }

    private fun albumCover(albumMid: String): String =
        if (albumMid.isBlank()) "" else
            "https://y.qq.com/music/photo_new/T002R800x800M000$albumMid.jpg"

    private fun artistNames(song: JSONObject): String {
        val singers = song.optJSONArray("singer") ?: return ""
        val names = ArrayList<String>()
        for (i in 0 until singers.length()) {
            val name = singers.optJSONObject(i)?.optString("name").orEmpty()
            if (name.isNotBlank()) names.add(name)
        }
        return names.joinToString(" / ")
    }

    private fun mediaMid(song: JSONObject): String {
        val direct = song.optString("strMediaMid").ifBlank { song.optString("media_mid") }
        if (direct.isNotBlank()) return direct
        return song.optJSONObject("file")?.optString("media_mid").orEmpty()
    }

    private fun parseSong(song: JSONObject): Song? {
        val mid = song.optString("songmid").ifBlank { song.optString("mid") }
        val name = decodeHtml(song.optString("songname").ifBlank { song.optString("name") })
        if (mid.isBlank() || name.isBlank()) return null
        val album = song.optJSONObject("album")
        val albumMid = song.optString("albummid").ifBlank {
            album?.optString("mid").orEmpty()
        }
        val albumName = decodeHtml(
            song.optString("albumname").ifBlank { album?.optString("name").orEmpty() },
        )
        val pay = song.optJSONObject("pay")
        val vip = pay?.optInt("payplay", 0) == 1 || song.optInt("payplay", 0) == 1
        return Song(
            id = mid,
            name = name,
            artist = artistNames(song),
            albumId = albumMid,
            albumName = albumName,
            cover = albumCover(albumMid),
            durationMs = song.optLong("interval", 0L) * 1000L,
            vip = vip,
            source = Source.QQ,
            playId = mid,
            playSubId = mediaMid(song),
            sourceSongId = song.optString("songid").ifBlank {
                song.optString("songId").ifBlank { mid }
            },
        )
    }

    private fun parseSongs(array: JSONArray?): List<Song> {
        if (array == null) return emptyList()
        val out = ArrayList<Song>(array.length())
        for (i in 0 until array.length()) {
            array.optJSONObject(i)?.let { parseSong(it) }?.let { out.add(it) }
        }
        return out
    }

    private fun searchShc(
        host: String,
        keyword: String,
        page: Int,
        pageSize: Int,
        cookie: String,
    ): Paged<Song>? {
        val query = "format=json&p=$page&n=$pageSize&w=${enc(keyword)}"
        val root = getJson("https://$host/soso/fcgi-bin/search_for_qq_cp?$query", cookie)
        val data = root.optJSONObject("data") ?: return null
        val song = data.optJSONObject("song") ?: return null
        val items = parseSongs(song.optJSONArray("list"))
        val total = song.optInt("totalnum", items.size)
        return Paged(items, total, page, page * pageSize < total)
    }

    /**
     * HOV（HyperOnlineVideo）使用的 QQ 桌面搜索接口：`musicu.fcg` +
     * `DoSearchForQQMusicDesktop`。登录后可以带 Cookie / authst，翻页比旧网页接口稳。
     * 匿名请求在部分网络会被风控（code=2001），所以只作为登录态首选与失败兜底。
     */
    private fun searchMusicu(
        keyword: String,
        page: Int,
        pageSize: Int,
        cookie: String,
    ): Paged<Song> {
        val uin = if (cookie.isBlank()) "0" else rawUin(cookie)
        val comm = JSONObject()
            .put("ct", "19")
            .put("cv", "1859")
            .put("uin", uin)
        musicKey(cookie).takeIf { it.isNotBlank() }?.let { comm.put("authst", it) }
        val req = JSONObject()
            .put("module", "music.search.SearchCgiService")
            .put("method", "DoSearchForQQMusicDesktop")
            .put(
                "param",
                JSONObject()
                    .put("query", keyword)
                    .put("grp", 1)
                    .put("num_per_page", pageSize)
                    .put("page_num", page)
                    .put("search_type", 0),
            )
        val root = postJson(
            "https://u.y.qq.com/cgi-bin/musicu.fcg",
            JSONObject().put("comm", comm).put("req", req),
            cookie,
        )
        val reqObj = root.optJSONObject("req")
            ?: throw IllegalStateException("QQ 音乐搜索没有返回 req")
        val code = reqObj.optInt("code", -1)
        if (code != 0) error("QQ 音乐搜索返回 $code")
        val song = reqObj.optJSONObject("data")
            ?.optJSONObject("body")
            ?.optJSONObject("song")
            ?: throw IllegalStateException("QQ 音乐搜索没有返回歌曲列表")
        val items = parseSongs(song.optJSONArray("list"))
        val total = song.optInt("totalnum", items.size)
        return Paged(items, total, page, page * pageSize < total)
    }

    suspend fun searchSongs(
        keyword: String,
        page: Int = 1,
        pageSize: Int = 30,
    ): Paged<Song> = withContext(Dispatchers.IO) {
        val n = pageSize.coerceIn(1, 50)
        val p = page.coerceAtLeast(1)
        val cookie = cookieHeader()
        val errors = ArrayList<Throwable>()

        // 已登录优先走 HOV 的桌面搜索；失败后自动回到公开网页接口。
        if (isLoggedIn()) {
            runCatching { searchMusicu(keyword, p, n, cookie) }
                .onFailure {
                    errors.add(it)
                    NPLogger.w(TAG, "musicu 搜索失败：${it.message}")
                }
                .getOrNull()?.let { return@withContext it }
        }

        for (host in listOf(SEARCH_HOST, FALLBACK_SEARCH_HOST)) {
            runCatching { searchShc(host, keyword, p, n, cookie) }
                .onFailure {
                    errors.add(it)
                    NPLogger.w(TAG, "搜索失败 host=$host：${it.message}")
                }
                .getOrNull()?.let { return@withContext it }
        }

        // 未登录时，部分网络反而能用 musicu 匿名搜索，作为最后一档。
        if (!isLoggedIn()) {
            runCatching { searchMusicu(keyword, p, n, cookie) }
                .onFailure {
                    errors.add(it)
                    NPLogger.w(TAG, "匿名 musicu 搜索失败：${it.message}")
                }
                .getOrNull()?.let { return@withContext it }
        }
        throw errors.lastOrNull() ?: IllegalStateException("QQ 音乐搜索没有响应")
    }

    private fun decodeBase64Text(value: String): String {
        if (value.isBlank()) return ""
        return runCatching { String(Base64.decode(value, Base64.DEFAULT), Charsets.UTF_8) }
            .getOrElse { value }
    }

    /**
     * QQ 歌词（参考 HyperOnlineVideo 的 `music.musichallSong.PlayLyricInfo/GetPlayLyricInfo`）。
     * 返回的 lyric / trans 是 Base64 的 LRC；匿名也能取，登录后能覆盖更多歌曲。
     */
    suspend fun lyric(song: Song): List<LyricLine> = withContext(Dispatchers.IO) {
        val mid = song.id.ifBlank { song.playId }
        if (mid.isBlank()) return@withContext emptyList()
        runCatching {
            val cookie = cookieHeader()
            val comm = JSONObject()
                .put("uin", if (cookie.isBlank()) "0" else rawUin(cookie))
                .put("format", "json")
                .put("ct", 24)
                .put("cv", 0)
            musicKey(cookie).takeIf { it.isNotBlank() }?.let { comm.put("authst", it) }
            val req = JSONObject()
                .put("module", "music.musichallSong.PlayLyricInfo")
                .put("method", "GetPlayLyricInfo")
                .put(
                    "param",
                    JSONObject()
                        .put("songMID", mid)
                        .put("format", "json"),
                )
            val root = postJson(
                "https://u.y.qq.com/cgi-bin/musicu.fcg",
                JSONObject().put("comm", comm).put("req", req),
                cookie,
            )
            val data = root.optJSONObject("req")?.optJSONObject("data")
                ?: return@runCatching emptyList()
            val origin = Parsers.parseLrc(decodeBase64Text(data.optString("lyric")))
            if (origin.isEmpty()) return@runCatching emptyList()
            val translated = Parsers.parseLrc(decodeBase64Text(data.optString("trans")))
            if (translated.isEmpty()) origin else Parsers.mergeTranslation(origin, translated)
        }.onFailure {
            NPLogger.w(TAG, "QQ 歌词获取失败 mid=$mid：${it.message}")
        }.getOrDefault(emptyList())
    }

    /** 公开的推荐歌单；首页用它展示「QQ 音乐歌单」。 */
    suspend fun recommendedPlaylists(limit: Int = 10): List<Playlist> =
        withContext(Dispatchers.IO) {
            val count = limit.coerceIn(1, 50)
            val root = getJson(
                "https://c.y.qq.com/splcloud/fcgi-bin/fcg_get_diss_by_tag.fcg" +
                    "?picmid=1&g_tk=5381&loginUin=0&hostUin=0&format=json" +
                    "&inCharset=utf8&outCharset=utf-8&notice=0&platform=yqq.json" +
                    "&needNewCode=0&categoryId=10000000&sortId=5&sin=0&ein=${count - 1}",
            )
            val data = root.optJSONObject("data") ?: return@withContext emptyList()
            val list = data.optJSONArray("list") ?: return@withContext emptyList()
            val out = ArrayList<Playlist>(list.length())
            for (i in 0 until list.length()) {
                val o = list.optJSONObject(i) ?: continue
                val id = o.optString("dissid").takeIf { it.isNotBlank() } ?: continue
                val creator = o.optJSONObject("creator")
                out.add(
                    Playlist(
                        id = id,
                        name = decodeHtml(o.optString("dissname")),
                        cover = normalCover(o.optString("imgurl")),
                        author = creator?.optString("name").orEmpty(),
                        playCount = o.optLong("listennum", 0L),
                        songCount = o.optInt("song_count", o.optInt("songnum", 0)),
                        source = Source.QQ,
                    ),
                )
            }
            out
        }

    /**
     * 当前登录 QQ 账号创建/收藏的歌单。需要 Cookie；未登录或接口拒绝时返回空，
     * 首页会回退到公开推荐歌单。
     */
    suspend fun userPlaylists(): List<Playlist> = withContext(Dispatchers.IO) {
        val cookie = cookieHeader()
        val uin = uin(cookie)
        if (uin == "0") return@withContext emptyList()
        val out = LinkedHashMap<String, Playlist>()
        val author = AppGraph.store.displayName(Source.QQ).ifBlank { "QQ 音乐" }
        runCatching {
            val url = "https://c.y.qq.com/rsc/fcgi-bin/fcg_user_created_diss" +
                "?hostuin=$uin&sin=0&size=200&g_tk=5381&loginUin=$uin" +
                "&hostUin=0&format=json&inCharset=utf8&outCharset=utf-8" +
                "&notice=0&platform=yqq.json&needNewCode=0"
            val root = getJson(url, cookie)
            val list = root.optJSONObject("data")?.optJSONArray("disslist")
            if (list != null) {
                for (i in 0 until list.length()) {
                    val o = list.optJSONObject(i) ?: continue
                    val id = o.optString("tid").takeIf { it.isNotBlank() && it != "0" } ?: continue
                    var name = decodeHtml(o.optString("diss_name"))
                    if (o.optInt("dirid", 0) == 201 && name.isBlank()) name = "我喜欢"
                    out[id] = Playlist(
                        id = id,
                        name = name,
                        cover = normalCover(o.optString("diss_cover")),
                        author = author,
                        playCount = o.optLong("listen_num", o.optLong("listennum", 0L)),
                        songCount = o.optInt("song_cnt", 0),
                        source = Source.QQ,
                    )
                }
            }
        }.onFailure {
            NPLogger.w(TAG, "读取 QQ 创建歌单失败：${it.message}")
        }
        runCatching {
            val url = "https://c.y.qq.com/fav/fcgi-bin/fcg_get_profile_order_asset.fcg" +
                "?ct=20&cid=205360956&userid=$uin&reqtype=3&sin=0&ein=200" +
                "&format=json&g_tk=5381&loginUin=$uin"
            val root = getJson(url, cookie)
            val list = root.optJSONObject("data")?.optJSONArray("cdlist")
            if (list != null) {
                for (i in 0 until list.length()) {
                    val o = list.optJSONObject(i) ?: continue
                    val id = o.optString("dissid").takeIf { it.isNotBlank() && it != "0" } ?: continue
                    out.putIfAbsent(
                        id,
                        Playlist(
                            id = id,
                            name = decodeHtml(o.optString("dissname")),
                            cover = normalCover(o.optString("logo")),
                            author = author,
                            playCount = o.optLong("listennum", 0L),
                            songCount = o.optInt("songnum", 0),
                            source = Source.QQ,
                        ),
                    )
                }
            }
        }.onFailure {
            NPLogger.w(TAG, "读取 QQ 收藏歌单失败：${it.message}")
        }
        out.values.toList()
    }

    /**
     * QQ 的 `cdinfo` 会把歌单信息和歌曲一次返回；详情页的 loadDetail/loadPage
     * 都会调用这里，所以短时间内缓存一次响应，避免重复请求。
     */
    private fun playlistJson(id: String): JSONObject {
        val key = id.trim()
        val now = System.currentTimeMillis()
        playlistCache[key]?.let { (json, at) ->
            if (now - at < PLAYLIST_TTL_MS) return json
        }
        val root = getJson(
            "https://c.y.qq.com/qzone/fcg-bin/fcg_ucc_getcdinfo_byids_cp.fcg" +
                "?type=1&json=1&utf8=1&onlysong=0&format=json&disstid=${enc(key)}",
        )
        val cdlist = root.optJSONArray("cdlist")
        if (cdlist == null || cdlist.length() == 0) {
            throw IllegalStateException("QQ 音乐歌单不存在或无法访问")
        }
        val cd = cdlist.optJSONObject(0) ?: throw IllegalStateException("QQ 音乐歌单为空")
        playlistCache[key] = cd to now
        return cd
    }

    suspend fun playlistDetail(id: String): Playlist? = withContext(Dispatchers.IO) {
        runCatching {
            val cd = playlistJson(id)
            Playlist(
                id = id,
                name = decodeHtml(cd.optString("dissname")),
                cover = normalCover(cd.optString("logo").ifBlank { cd.optString("cover") }),
                intro = decodeHtml(cd.optString("intro")),
                author = cd.optString("nickname"),
                playCount = cd.optLong("visitnum", 0L),
                songCount = cd.optInt("songnum", 0),
                source = Source.QQ,
            )
        }.onFailure {
            NPLogger.w(TAG, "歌单信息加载失败 id=$id：${it.message}")
        }.getOrNull()
    }

    suspend fun playlistTracks(id: String): Paged<Song> = withContext(Dispatchers.IO) {
        val cd = playlistJson(id)
        val items = parseSongs(cd.optJSONArray("songlist"))
        Paged(items, items.size, 1, false)
    }

    // ---------- 播放地址 ----------

    private fun requestPurl(
        mid: String,
        filename: String?,
        cookie: String,
        uinOverride: String? = null,
    ): String? {
        // HOV 实测：CgiGetVkey 更接受 Cookie 里的 uin 原值；登录时 authst 决定会员档位。
        val uin = uinOverride ?: if (cookie.isBlank()) "0" else rawUin(cookie)
        val param = JSONObject()
            .put("guid", guid)
            .put("songmid", JSONArray().put(mid))
            .put("songtype", JSONArray().put(0))
            .put("uin", uin)
            .put("loginflag", 1)
            .put("platform", "20")
        if (filename != null) param.put("filename", JSONArray().put(filename))
        val req0 = JSONObject()
            .put("module", "vkey.GetVkeyServer")
            .put("method", "CgiGetVkey")
            .put("param", param)
        val comm = JSONObject()
            .put("uin", uin)
            .put("format", "json")
            .put("ct", 19)
            .put("cv", 0)
        val auth = musicKey(cookie)
        if (auth.isNotBlank()) comm.put("authst", auth)
        cookieValue(cookie, "login_type").toIntOrNull()?.let { type ->
            if (type == 1 || type == 2) comm.put("tmeLoginType", type)
        }
        val data = JSONObject().put("req_0", req0).put("comm", comm)
        val query = "?-=getplaysongvkey&g_tk=5381&loginUin=${enc(uin)}" +
            "&hostUin=0&format=json&inCharset=utf8&outCharset=utf-8&notice=0" +
            "&platform=yqq.json&needNewCode=0"
        val root = postJson("https://u.y.qq.com/cgi-bin/musicu.fcg$query", data, cookie)
        val r0 = root.optJSONObject("req_0") ?: return null
        val payload = r0.optJSONObject("data") ?: return null
        val infos = payload.optJSONArray("midurlinfo") ?: return null
        if (infos.length() == 0) return null
        val purl = infos.optJSONObject(0)?.optString("purl").orEmpty()
        if (purl.isBlank()) return null
        val sip = payload.optJSONArray("sip")?.optString(0).orEmpty()
        var host = sip.ifBlank { "https://dl.stream.qqmusic.qq.com/" }
        if (host.startsWith("http://")) host = "https://" + host.substring(7)
        if (host.endsWith("/") && purl.startsWith("/")) {
            return host + purl.substring(1)
        }
        return host + purl
    }

    /**
     * 取 QQ 播放地址。优先 320k/128k，再试无损；没有登录时高码率可能拿不到 purl，
     * 会自然回退到下一个档位。返回空 URL 时由 PlayerController 的跨源兜底接手。
     */
    suspend fun songUrl(song: Song): ResolveResult = withContext(Dispatchers.IO) {
        if (song.id.isBlank()) {
            return@withContext ResolveResult("", "QQ 音乐歌曲 ID 为空", source = Source.QQ)
        }
        val mid = song.id
        val mm = song.playSubId.ifBlank { mid }
        val cookie = cookieHeader()
        val quality = AppGraph.store.qqQuality
        val cacheKey = "$mid|${cookie.hashCode()}|${song.playSubId}|$quality"
        urlCache[cacheKey]?.let { (url, at) ->
            if (System.currentTimeMillis() - at < URL_TTL_MS) {
                return@withContext ResolveResult(url, source = Source.QQ)
            }
        }
        val allVariants = listOf(
            Triple("M800", "mp3", "320"),
            Triple("M500", "mp3", "128"),
            Triple("F000", "flac", "无损"),
            Triple("C400", "m4a", "128"),
            Triple("RS01", "flac", "Hi-Res"),
        )
        val order = when (quality) {
            "128" -> listOf("M500", "M800", "F000", "C400", "RS01")
            "320" -> listOf("M800", "M500", "F000", "C400", "RS01")
            "lossless" -> listOf("F000", "RS01", "M800", "M500", "C400")
            "hires" -> listOf("RS01", "F000", "M800", "M500", "C400")
            else -> listOf("M800", "M500", "F000", "C400", "RS01")
        }
        val variants = order.mapNotNull { prefix -> allVariants.firstOrNull { it.first == prefix } }
        val uins = listOf(
            if (cookie.isBlank()) "0" else rawUin(cookie),
            if (cookie.isBlank()) "0" else uin(cookie),
        ).filter { it.isNotBlank() }.distinct()
        var lastError: Throwable? = null
        for (tryUin in uins) {
            for ((prefix, ext, _) in variants) {
                runCatching {
                    requestPurl(mid, prefix + mm + mm + "." + ext, cookie, tryUin)
                }.onFailure {
                    lastError = it
                    NPLogger.w(TAG, "vkey 失败 $prefix uin=$tryUin：${it.message}")
                }.getOrNull()?.let { url ->
                    if (url.isNotBlank()) {
                        urlCache[cacheKey] = url to System.currentTimeMillis()
                        return@withContext ResolveResult(url, source = Source.QQ)
                    }
                }
            }
        }
        // 有些歌只有平台默认文件；再试一次不指定文件名。
        for (tryUin in uins) {
            val default = runCatching { requestPurl(mid, null, cookie, tryUin) }
                .onFailure { lastError = it }
                .getOrNull()
            if (!default.isNullOrBlank()) {
                urlCache[cacheKey] = default to System.currentTimeMillis()
                return@withContext ResolveResult(default, source = Source.QQ)
            }
        }
        ResolveResult(
            url = "",
            reason = lastError?.message ?: "QQ 音乐未返回可播放地址",
            source = Source.QQ,
        )
    }
}
