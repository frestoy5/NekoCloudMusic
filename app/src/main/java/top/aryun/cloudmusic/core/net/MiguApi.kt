package top.aryun.cloudmusic.core.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.model.Album
import top.aryun.cloudmusic.core.model.Artist
import top.aryun.cloudmusic.core.model.Paged
import top.aryun.cloudmusic.core.model.Playlist
import top.aryun.cloudmusic.core.model.ResolveResult
import top.aryun.cloudmusic.core.model.Song
import top.aryun.cloudmusic.core.model.Source
import top.aryun.cloudmusic.util.NPLogger
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * 咪咕音乐公开接口（参考 cooaer/second_music 的 MiguMusic）。
 *
 * 搜索接口带 appId/deviceId/timestamp/sign 签名；歌曲取链走
 * `app.u.nf.migu.cn/pc/strategy/pc/listen/v2.0`，返回 JSON，不需要网页 SDK 的
 * 加密响应。账号登录采用 WebView 捕获 pacmtoken 等 Cookie，用户资料按
 * mg_auth_uid 读取；VIP 歌曲是否可播仍由咪咕接口决定。
 */
object MiguApi {

    private const val TAG = "MiguApi"
    private const val UA =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36"
    private const val SID =
        "USSc798b291d73849c78b6c9dc4b7ef046b51d4f04b92e84174b4c9094c19b1bdd7"
    private const val SIGNATURE_MD5 = "6cdc72a439cef99a3418d2a78aa28c73"
    private const val APP_ID = "yyapp2"
    private const val SIGN_CONST = "d16148780a1dcc7408e06336b98cfd50"
    private const val SEARCH_HOST = "https://jadeite.migu.cn"
    private const val RESOURCE_HOST = "https://app.c.nf.migu.cn"
    private const val PC_HOST = "https://app.u.nf.migu.cn"
    private const val PLAY_REFERER = "https://music.migu.cn/v5/"

    private val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    private val deviceId: String by lazy { md5(SID).uppercase() }

    private fun md5(value: String): String =
        MessageDigest.getInstance("MD5")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun enc(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

    private fun decodeHtml(value: String): String = value
        .replace("&nbsp;", " ")
        .replace("&apos;", "'")
        .replace("&#39;", "'")
        .replace("&quot;", "\"")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")
        .trim()

    private fun cookieHeader(): String =
        AppGraph.store.cookieMap(Source.MIGU).entries.joinToString("; ") { "${it.key}=${it.value}" }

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
        return cookieValue(cookie, "pacmtoken").isNotBlank() ||
            cookieValue(cookie, "mg_auth_pacmtoken").isNotBlank() ||
            cookieValue(cookie, "mg_auth_utoken").isNotBlank() ||
            cookieValue(cookie, "migu_music_token").isNotBlank()
    }

    private fun getJson(
        url: String,
        headers: Map<String, String> = emptyMap(),
        cookie: String = cookieHeader(),
        referer: String = PLAY_REFERER,
    ): JSONObject {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .header("Referer", referer)
            .header("Accept", "application/json, text/plain, */*")
        headers.forEach { (k, v) -> if (v.isNotBlank()) builder.header(k, v) }
        if (cookie.isNotBlank()) builder.header("Cookie", cookie)
        http.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) error("咪咕音乐 HTTP ${response.code}")
            val text = response.body?.string().orEmpty()
            return if (text.trimStart().startsWith("{")) {
                JSONObject(text)
            } else {
                error("咪咕音乐返回了非 JSON 数据")
            }
        }
    }

    private fun searchHeaders(keyword: String, timestamp: Long): Map<String, String> {
        val text = keyword + SIGNATURE_MD5 + APP_ID + SIGN_CONST + deviceId + timestamp
        return mapOf(
            "appId" to APP_ID,
            "deviceId" to deviceId,
            "sign" to md5(text),
            "timestamp" to timestamp.toString(),
            "uiVersion" to "A_music_3.3.0",
            "version" to "7.0.4",
        )
    }

    private fun searchInternal(
        keyword: String,
        searchSwitch: String,
        page: Int,
        pageSize: Int,
    ): JSONObject {
        val p = page.coerceAtLeast(1)
        val n = pageSize.coerceIn(1, 50)
        val timestamp = System.currentTimeMillis() % 1000L
        val url = "$SEARCH_HOST/music_search/v2/search/searchAll" +
            "?pageNo=$p&pageSize=$n&sort=1&text=${enc(keyword)}" +
            "&searchSwitch=${enc(searchSwitch)}&sid=$SID&isCopyright=1&isCorrect=1"
        return getJson(url, headers = searchHeaders(keyword, timestamp))
    }

    private fun longValue(o: JSONObject, key: String): Long =
        o.optString(key).trim().toLongOrNull() ?: o.optLong(key, 0L)

    private fun intValue(o: JSONObject, key: String, fallback: Int = 0): Int =
        o.optString(key).trim().toIntOrNull() ?: o.optInt(key, fallback)

    private fun parseLengthMs(length: String): Long {
        if (length.isBlank()) return 0L
        if (length.contains(':')) {
            var total = 0L
            length.split(':').forEach { part ->
                total = total * 60L + (part.trim().toLongOrNull() ?: 0L)
            }
            return total * 1000L
        }
        return (length.toLongOrNull() ?: 0L) * 1000L
    }

    private fun bestImg(array: JSONArray?): String {
        if (array == null) return ""
        var fallback = ""
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            val url = o.optString("img").ifBlank {
                o.optString("webpImg").ifBlank { o.optString("imgOri") }
            }
            if (url.isBlank()) continue
            if (fallback.isBlank()) fallback = url
            val type = o.optString("imgSizeType")
            if (type == "02" || type == "2") return url
        }
        return fallback
    }

    private fun normalizeImage(raw: String): String {
        val url = raw.trim()
        return when {
            url.startsWith("//") -> "https:$url"
            url.startsWith("/") -> "https://d.musicapp.migu.cn$url"
            else -> url
        }
    }

    private fun parseDurationMs(o: JSONObject): Long {
        val raw = o.optString("duration").trim()
        if (raw.isNotEmpty()) {
            val number = raw.toLongOrNull()
            if (number != null && number > 0L) {
                return if (number < 10_000L) number * 1000L else number
            }
            parseLengthMs(raw).takeIf { it > 0L }?.let { return it }
        }
        return parseLengthMs(o.optString("length"))
    }

    private fun parseSong(o: JSONObject): Song? {
        val songId = o.optString("songId").ifBlank {
            o.optString("id").ifBlank { o.optString("contentId") }
        }
        val name = decodeHtml(o.optString("songName").ifBlank { o.optString("name") })
        if (songId.isBlank() || name.isBlank()) return null
        val singerArray = o.optJSONArray("singers") ?: o.optJSONArray("singerList")
        val artistRaw = o.optString("singer").ifBlank {
            singerArray?.let { arr ->
                (0 until arr.length()).mapNotNull { i ->
                    arr.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }
                }.joinToString(" / ")
            }.orEmpty()
        }
        val artistIds = o.optString("singerId").split('|')
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .ifEmpty {
                singerArray?.let { arr ->
                    (0 until arr.length()).mapNotNull { i ->
                        arr.optJSONObject(i)?.optString("id")?.takeIf { it.isNotBlank() }
                    }
                }.orEmpty()
            }
        val tags = o.optJSONArray("showTags")
        val vip = o.optString("vipFlag") == "1" ||
            o.optString("vipType") == "1" ||
            (tags != null && (0 until tags.length()).any {
                tags.optString(it).contains("vip", ignoreCase = true)
            })
        return Song(
            id = songId,
            name = name,
            artist = artistRaw.replace("|", " / "),
            artistIds = artistIds,
            albumId = o.optString("albumId"),
            albumName = decodeHtml(o.optString("album")),
            cover = normalizeImage(
                bestImg(o.optJSONArray("albumImgs")).ifBlank {
                    bestImg(o.optJSONArray("imgItems"))
                }.ifBlank {
                    o.optString("img3").ifBlank {
                        o.optString("img2").ifBlank { o.optString("img1") }
                    }
                },
            ),
            durationMs = parseDurationMs(o),
            vip = vip,
            source = Source.MIGU,
            // songId 只用于资源标识；咪咕取链真正要的是 contentId + copyrightId
            playId = o.optString("contentId"),
            playSubId = o.optString("copyrightId"),
        )
    }

    private fun songsFrom(array: JSONArray?): List<Song> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull { i ->
            array.optJSONObject(i)?.let { parseSong(it) }
        }
    }

    private fun playlistsFrom(array: JSONArray?): List<Playlist> {
        if (array == null) return emptyList()
        val out = ArrayList<Playlist>(array.length())
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            val action = o.optString("actionUrl").ifBlank { o.optString("action") }
            val actionId = Regex("[?&](?:id|playlistId|musicListId)=([\\w-]+)")
                .find(action)?.groupValues?.getOrNull(1).orEmpty()
            val id = o.optString("musicListId").ifBlank { o.optString("playlistId") }
                .ifBlank { actionId }
                .ifBlank { o.optString("id") }
            val name = decodeHtml(
                o.optString("name").ifBlank { o.optString("title") }.ifBlank { o.optString("musicListName") },
            )
            if (id.isBlank() || name.isBlank()) continue
            val countText = o.optString("musicNum").ifBlank { o.optString("musicListNum") }
                .ifBlank { o.optString("subTitle") }
            val count = countText.trim().toIntOrNull()
                ?: Regex("\\d+").find(countText)?.value?.toIntOrNull()
                ?: 0
            val cover = normalizeImage(
                o.optString("musicListPicUrl").ifBlank {
                    o.optString("img").ifBlank {
                        o.optString("imgUrl").ifBlank {
                            o.optJSONObject("imgItem")?.optString("img")
                                ?.ifBlank { o.optJSONObject("imgItem")?.optString("webpImg").orEmpty() }
                                .orEmpty()
                        }
                    }
                },
            )
            out.add(
                Playlist(
                    id = id,
                    name = name,
                    cover = cover,
                    intro = decodeHtml(o.optString("intro").ifBlank { o.optString("summary") }),
                    author = o.optString("userName").ifBlank { o.optString("ownerName") },
                    playCount = longValue(o, "playNum"),
                    songCount = count,
                    source = Source.MIGU,
                ),
            )
        }
        return out
    }

    suspend fun searchSongs(
        keyword: String,
        page: Int = 1,
        pageSize: Int = 30,
    ): Paged<Song> = withContext(Dispatchers.IO) {
        val root = searchInternal(keyword, "{\"song\":1}", page, pageSize)
        val data = root.optJSONObject("songResultData") ?: error("咪咕搜索没有返回歌曲数据")
        val items = songsFrom(data.optJSONArray("result"))
        val total = data.optString("totalCount").toIntOrNull() ?: items.size
        Paged(items, total, page, page * pageSize < total)
    }

    suspend fun searchPlaylists(
        keyword: String,
        page: Int = 1,
        pageSize: Int = 20,
    ): Paged<Playlist> = withContext(Dispatchers.IO) {
        val root = searchInternal(keyword, "{\"songlist\":1}", page, pageSize)
        val data = root.optJSONObject("songListResultData")
            ?: root.optJSONObject("songlistResultData")
            ?: error("咪咕搜索没有返回歌单数据")
        val items = playlistsFrom(data.optJSONArray("result"))
        val total = data.optString("totalCount").toIntOrNull() ?: items.size
        Paged(items, total, page, page * pageSize < total)
    }

    suspend fun searchAlbums(
        keyword: String,
        page: Int = 1,
        pageSize: Int = 20,
    ): Paged<Album> = withContext(Dispatchers.IO) {
        val root = searchInternal(keyword, "{\"album\":1}", page, pageSize)
        val data = root.optJSONObject("albumResultData") ?: error("咪咕搜索没有返回专辑数据")
        val result = data.optJSONArray("result")
        val items = ArrayList<Album>()
        if (result != null) {
            for (i in 0 until result.length()) {
                val o = result.optJSONObject(i) ?: continue
                val id = o.optString("id")
                val name = decodeHtml(o.optString("name"))
                if (id.isBlank() || name.isBlank()) continue
                items.add(
                    Album(
                        id = id,
                        name = name,
                        cover = bestImg(o.optJSONArray("imgItems")),
                        artist = o.optString("singer"),
                        publishDate = o.optString("publishTime"),
                        songCount = o.optInt("songNum", -1),
                    ),
                )
            }
        }
        val total = data.optString("totalCount").toIntOrNull() ?: items.size
        Paged(items, total, page, page * pageSize < total)
    }

    suspend fun searchArtists(
        keyword: String,
        page: Int = 1,
        pageSize: Int = 20,
    ): Paged<Artist> = withContext(Dispatchers.IO) {
        val root = searchInternal(keyword, "{\"singer\":1}", page, pageSize)
        val data = root.optJSONObject("singerResultData") ?: error("咪咕搜索没有返回歌手数据")
        val result = data.optJSONArray("result")
        val items = ArrayList<Artist>()
        if (result != null) {
            for (i in 0 until result.length()) {
                val o = result.optJSONObject(i) ?: continue
                val id = o.optString("id")
                val name = decodeHtml(o.optString("name"))
                if (id.isBlank() || name.isBlank()) continue
                val pic = o.optJSONArray("singerPicUrl")?.let { bestImg(it) }.orEmpty()
                items.add(
                    Artist(
                        id = id,
                        name = name,
                        avatar = pic,
                        songCount = o.optInt("songCount", 0),
                        albumCount = o.optInt("albumCount", 0),
                    ),
                )
            }
        }
        val total = data.optString("totalCount").toIntOrNull() ?: items.size
        Paged(items, total, page, page * pageSize < total)
    }

    private fun parseCount(text: String?): Long {
        val value = text?.trim().orEmpty()
        val number = Regex("\\d+(?:\\.\\d+)?").find(value)?.value?.toDoubleOrNull() ?: return 0L
        return when {
            value.endsWith("亿") -> (number * 100_000_000).toLong()
            value.endsWith("万") -> (number * 10_000).toLong()
            else -> number.toLong()
        }
    }

    /** 咪咕公开热门/推荐歌单（getMusicData 的 group1）。 */
    suspend fun recommendedPlaylists(limit: Int = 10): List<Playlist> =
        withContext(Dispatchers.IO) {
            val count = limit.coerceIn(1, 30)
            val root = getJson(
                "$RESOURCE_HOST/MIGUM2.0/v2.0/content/getMusicData.do" +
                    "?count=$count&start=1&templateVersion=5&type=1",
            )
            val content = root.optJSONObject("data")
                ?.optJSONArray("contentItemList")
                ?: return@withContext emptyList()
            val first = content.optJSONObject(0) ?: return@withContext emptyList()
            val itemList = first.optJSONArray("itemList") ?: return@withContext emptyList()
            val out = ArrayList<Playlist>(itemList.length())
            for (i in 0 until itemList.length()) {
                val o = itemList.optJSONObject(i) ?: continue
                val action = o.optString("actionUrl")
                val id = Regex("[?&]id=(\\d+)").find(action)?.groupValues?.getOrNull(1) ?: continue
                val title = decodeHtml(o.optString("title"))
                if (title.isBlank()) continue
                val bar = o.optJSONArray("barList")?.optJSONObject(0)
                out.add(
                    Playlist(
                        id = id,
                        name = title,
                        cover = o.optString("imageUrl"),
                        author = o.optString("subTitle"),
                        playCount = parseCount(bar?.optString("title")),
                        source = Source.MIGU,
                    ),
                )
            }
            out
        }

    private data class Credentials(
        val cookie: String,
        val token: String,
        val uid: String,
        val msisdn: String,
    )

    private fun tokenCandidates(cookie: String): List<String> = listOf(
        "pacmtoken",
        "mg_auth_pacmtoken",
        "mg_auth_utoken",
        "migu_music_token",
    ).mapNotNull { cookieValue(cookie, it).takeIf(String::isNotBlank) }.distinct()

    /** WebView 登录可能先落 pacmtoken、后落 mg_auth_uid；uid 缺失时用 token 换用户信息。 */
    private fun resolveUid(token: String, cookie: String): String {
        if (token.isBlank()) return ""
        val endpoints = listOf(
            "https://c.musicapp.migu.cn/user/h5/user-info/v1.0",
            "$PC_HOST/user/h5/user-info/v1.0",
        )
        for (url in endpoints) {
            val root = runCatching {
                getJson(
                    url,
                    headers = mapOf(
                        "channel" to "014000D",
                        "pacmtoken" to token,
                        "appId" to "h5",
                        "platform" to "H5",
                    ),
                    cookie = cookie,
                )
            }.getOrNull()
            if (root?.optString("code") != "000000") continue
            val data = root.optJSONObject("data")
            val info = data?.optJSONObject("userInfo")
                ?: data?.optJSONObject("userInfoItem")
                ?: data
            val uid = info?.optString("userId").orEmpty()
                .ifBlank { info?.optString("id").orEmpty() }
                .ifBlank { info?.optString("uid").orEmpty() }
                .ifBlank { data?.optString("userId").orEmpty() }
            if (uid.isNotBlank()) {
                AppGraph.store.saveResolvedMiguUid(uid)
                return uid
            }
        }
        return ""
    }

    private fun withCookieValue(cookie: String, name: String, value: String): String {
        val cleaned = cookie.split(';')
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("$name=") }
            .joinToString("; ")
        return if (cleaned.isBlank()) "$name=$value" else "$cleaned; $name=$value"
    }

    private fun credentialsFor(token: String): Credentials {
        val cookie = cookieHeader()
        val uidFromCookie = cookieValue(cookie, "mg_auth_uid").ifBlank { cookieValue(cookie, "uid") }
        val uid = uidFromCookie.ifBlank { resolveUid(token, cookie) }
        // 有些登录流程先落 token、后落 uid；请求时把没有持久化进 Cookie 的 uid 补上。
        val requestCookie = if (uidFromCookie.isBlank() && uid.isNotBlank()) {
            withCookieValue(cookie, "mg_auth_uid", uid)
        } else {
            cookie
        }
        return Credentials(
            cookie = requestCookie,
            token = token,
            uid = uid,
            msisdn = cookieValue(cookie, "mg_auth_msisdn"),
        )
    }

    /** 参考咪咕桌面端的用户态请求头；用户接口主要认 pacmtoken + uid。 */
    private fun userApiHeaders(c: Credentials): Map<String, String> = buildMap {
        put("channel", "014000D")
        if (c.token.isNotBlank()) put("pacmtoken", c.token)
        if (c.uid.isNotBlank()) put("uid", c.uid)
        if (c.msisdn.isNotBlank()) put("msisdn", c.msisdn)
    }

    /** 网页 SDK 默认头，作为用户主页接口的第二套请求头。 */
    private fun webHeaders(c: Credentials): Map<String, String> = buildMap {
        put("test", "00")
        put("channel", "014X031")
        put("subchannel", "014X031")
        put("appId", "h5")
        put("platform", "H5")
        put("deviceId", deviceId)
        put("ua", "Android_migu")
        put("version", "6.8.8")
        put("IMEI", "h5page")
        put("IMSI", "h5page")
        put("timestamp", System.currentTimeMillis().toString())
        if (c.token.isNotBlank()) put("pacmtoken", c.token)
        if (c.uid.isNotBlank()) put("uid", c.uid)
        if (c.msisdn.isNotBlank()) put("msisdn", c.msisdn)
    }

    private fun parseUserPlaylists(root: JSONObject): List<Playlist> {
        if (root.optString("code") != "000000") return emptyList()
        val data = root.optJSONObject("data") ?: return emptyList()
        val arrays = listOfNotNull(
            data.optJSONArray("userPrivateItems"),
            data.optJSONArray("musicListItems"),
            data.optJSONArray("selfMusicLists"),
            data.optJSONArray("collectMusicLists"),
            data.optJSONObject("myCreatedMusicLists")?.optJSONArray("createdMusicLists"),
            data.optJSONObject("myCollectedMusicLists")?.optJSONArray("collectMusicLists"),
        )
        val out = LinkedHashMap<String, Playlist>()
        arrays.forEach { array ->
            playlistsFrom(array).forEach { playlist ->
                if (!out.containsKey(playlist.id)) out[playlist.id] = playlist
            }
        }
        return out.values.toList()
    }

    /** 当前咪咕账号的「我喜欢的」、自建歌单与收藏歌单。未登录或登录失效时抛错。 */
    suspend fun userPlaylists(limit: Int = 500): List<Playlist> = withContext(Dispatchers.IO) {
        if (!isLoggedIn()) throw IllegalStateException("请先登录咪咕音乐")
        val cookie = cookieHeader()
        val tokens = tokenCandidates(cookie)
        if (tokens.isEmpty()) throw IllegalStateException("请先登录咪咕音乐")
        var lastMessage = "获取咪咕歌单失败"

        // 登录页可能只先写入某一类 token；逐个尝试，避免拿到 utoken 时误判登录失效。
        for (token in tokens) {
            val creds = credentialsFor(token)
            var sawSuccess = false
            val primaryAttempts = listOf(
                // 网页版 SDK 的默认路径优先：带完整网页头和登录 Cookie。
                Triple("$RESOURCE_HOST/pc/user/home-page/v2.0", webHeaders(creds), creds.cookie),
                Triple("$PC_HOST/pc/user/home-page/trust-uid/v1.0", userApiHeaders(creds), creds.cookie),
                Triple("$PC_HOST/pc/user/home-page/trust-uid/v1.0", userApiHeaders(creds), ""),
                Triple("$PC_HOST/pc/user/home-page/trust-uid/v1.0", webHeaders(creds), creds.cookie),
            )
            for ((url, headers, cookieHeader) in primaryAttempts) {
                val root = runCatching { getJson(url, headers = headers, cookie = cookieHeader) }.getOrNull()
                if (root?.optString("code") == "000000") {
                    sawSuccess = true
                    val list = parseUserPlaylists(root)
                    if (list.isNotEmpty()) return@withContext list.take(limit)
                } else {
                    lastMessage = root?.optString("info").orEmpty().ifBlank { lastMessage }
                }
            }
            // 再用网页域名、无 Cookie 的请求兜底一次。
            val secondaryAttempts = listOf(
                Triple("$RESOURCE_HOST/pc/user/home-page/v2.0", webHeaders(creds), ""),
            )
            for ((url, headers, cookieHeader) in secondaryAttempts) {
                val root = runCatching { getJson(url, headers = headers, cookie = cookieHeader) }.getOrNull()
                if (root?.optString("code") == "000000") {
                    sawSuccess = true
                    val list = parseUserPlaylists(root)
                    if (list.isNotEmpty()) return@withContext list.take(limit)
                } else {
                    lastMessage = root?.optString("info").orEmpty().ifBlank { lastMessage }
                }
            }
            if (sawSuccess) return@withContext emptyList()
        }
        NPLogger.w(TAG, "咪咕歌单读取失败：$lastMessage")
        throw IllegalStateException(lastMessage)
    }

    suspend fun playlistDetail(id: String): Playlist? = withContext(Dispatchers.IO) {
        val root = getJson(
            "$RESOURCE_HOST/MIGUM2.0/v1.0/content/resourceinfo.do" +
                "?needSimple=00&resourceType=2021&resourceId=$id",
        )
        val o = root.optJSONArray("resource")?.optJSONObject(0) ?: return@withContext null
        val title = decodeHtml(o.optString("title"))
        if (title.isBlank()) return@withContext null
        Playlist(
            id = id,
            name = title,
            cover = o.optJSONObject("imgItem")?.optString("img").orEmpty(),
            intro = decodeHtml(o.optString("summary")),
            author = o.optString("ownerName"),
            playCount = o.optJSONObject("opNumItem")?.let { longValue(it, "playNum") } ?: 0L,
            songCount = intValue(o, "musicNum", 0),
            source = Source.MIGU,
        )
    }

    suspend fun playlistTracks(
        id: String,
        page: Int = 1,
        pageSize: Int = 50,
    ): Paged<Song> = withContext(Dispatchers.IO) {
        val p = page.coerceAtLeast(1)
        val n = pageSize.coerceIn(1, 50)
        // 新接口是 MIGUM3.0，歌单详情（含用户歌单）优先走它，旧接口作兜底。
        val newRoot = runCatching {
            getJson("$RESOURCE_HOST/MIGUM3.0/resource/playlist/song/v2.0?playlistId=$id&pageNo=$p&pageSize=$n")
        }.getOrNull()
        val newData = newRoot?.optJSONObject("data")
        if (newRoot?.optString("code") == "000000" && newData != null) {
            val items = songsFrom(newData.optJSONArray("songList"))
            val total = intValue(newData, "totalCount", items.size)
            if (items.isNotEmpty() || total == 0) {
                return@withContext Paged(items, total, p, p * n < total)
            }
        }
        val root = getJson(
            "$RESOURCE_HOST/MIGUM2.0/v1.0/user/queryMusicListSongs.do" +
                "?musicListId=$id&pageNo=$p&pageSize=$n",
        )
        val items = songsFrom(root.optJSONArray("list"))
        val total = root.optString("totalCount").toIntOrNull() ?: items.size
        Paged(items, total, p, p * n < total)
    }

    /**
     * 取咪咕播放地址。VIP/版权受限时接口返回 cannotCode 与 dialogInfo，
     * 把其文案交给播放器显示；当前音源不可播时由跨源兜底继续找。
     */
    suspend fun songUrl(song: Song): ResolveResult = withContext(Dispatchers.IO) {
        val contentId = song.playId.ifBlank { return@withContext ResolveResult("", "咪咕歌曲缺少 contentId", source = Source.MIGU) }
        val copyrightId = song.playSubId.ifBlank { return@withContext ResolveResult("", "咪咕歌曲缺少 copyrightId", source = Source.MIGU) }
        val url = "$PC_HOST/pc/strategy/pc/listen/v2.0?" +
            "contentId=${enc(contentId)}&copyrightId=${enc(copyrightId)}" +
            "&resourceType=2&netType=01&toneFlag=PQ&scene="
        runCatching {
            val root = getJson(
                url,
                headers = mapOf(
                    "channel" to "0146951",
                    "uid" to "111111",
                    "AppId" to "yyapp2",
                    "Version" to "7.0.4",
                ),
            )
            val data = root.optJSONObject("data")
            val direct = data?.optString("url").orEmpty()
            if (direct.isNotBlank()) {
                ResolveResult(
                    url = if (direct.startsWith("//")) "https:$direct" else direct,
                    source = Source.MIGU,
                )
            } else {
                val message = data?.optJSONObject("dialogInfo")?.optString("text")
                    ?.takeIf { it.isNotBlank() }
                    ?: data?.optString("auditionsTooltips").orEmpty().takeIf { it.isNotBlank() }
                    ?: "咪咕音乐暂不可播放（${data?.optString("cannotCode").orEmpty().ifBlank { "未知原因" }}）"
                ResolveResult("", message, source = Source.MIGU)
            }
        }.getOrElse {
            NPLogger.w(TAG, "咪咕取链失败：${it.message}")
            ResolveResult("", "咪咕取链失败：${it.message.orEmpty()}", source = Source.MIGU)
        }
    }

    /** 用 WebView 登录后保存的 userId 拉取昵称/头像；失败不影响登录态。 */
    suspend fun refreshProfile(): Boolean = withContext(Dispatchers.IO) {
        val cookies = AppGraph.store.cookieMap(Source.MIGU)
        val token = tokenCandidates(cookieHeader()).firstOrNull().orEmpty()
        val creds = credentialsFor(token)
        val uid = creds.uid.ifBlank { cookies["mg_auth_msisdn"].orEmpty() }
        if (uid.isBlank()) return@withContext false
        runCatching {
            val root = getJson(
                "$PC_HOST/pc/user/user-info/v1.0?userId=${enc(uid)}",
                headers = mapOf(
                    "pacmtoken" to creds.token,
                    "AppId" to "yyapp2",
                    "Version" to "7.0.4",
                ),
                cookie = creds.cookie,
            )
            if (root.optString("code") != "000000") return@runCatching false
            val data = root.optJSONObject("data") ?: return@runCatching false
            val info = data.optJSONObject("userInfoItem") ?: data
            val name = info.optString("nickName").ifBlank {
                info.optString("userName").ifBlank {
                    info.optString("nickname").ifBlank { info.optString("userNickName") }
                }
            }
            val avatar = info.optString("avatar").ifBlank {
                info.optString("img").ifBlank { info.optString("headImg") }
            }
            if (name.isNotBlank()) AppGraph.store.saveDisplayName(Source.MIGU, name)
            if (avatar.isNotBlank()) AppGraph.store.saveAvatar(Source.MIGU, avatar)
            name.isNotBlank()
        }.onFailure {
            NPLogger.w(TAG, "咪咕资料读取失败：${it.message}")
        }.getOrDefault(false)
    }
}
