package top.aryun.cloudmusic.core.net

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.data.JsonCodecs
import top.aryun.cloudmusic.core.model.CloudDriveInfo
import top.aryun.cloudmusic.core.model.CloudDrivePage
import top.aryun.cloudmusic.core.model.LyricLine
import top.aryun.cloudmusic.core.model.Paged
import top.aryun.cloudmusic.core.model.Parsers
import top.aryun.cloudmusic.core.model.Playlist
import top.aryun.cloudmusic.core.model.QrStatus
import top.aryun.cloudmusic.core.model.ResolveResult
import top.aryun.cloudmusic.core.model.Song
import top.aryun.cloudmusic.core.model.Source
import top.aryun.cloudmusic.util.AppLocale
import top.aryun.cloudmusic.util.NPLogger
import top.aryun.cloudmusic.util.isDirectUrl
import kotlin.math.abs

/** 酷狗概念版会员状态（[productType]：svip=概念版，tvip=畅听）。 */
data class KugouVipInfo(
    val isVip: Boolean = false,
    val isConcept: Boolean = false,
    val productType: String = "",
    val endTime: String = "",
)

/** 听歌等级 / 累计时长。 */
data class KugouGradeInfo(
    val level: Int = 0,
    val listenSeconds: Long = 0L,
    val currentPoint: Int = 0,
    val nextGradePoint: Int = 0,
    val nextLevel: Int = 0,
)

/** 单个会员产品（tvip=畅听，svip=概念版）。 */
data class KugouVipProduct(
    val productType: String = "",
    val endTime: String = "",
)

/** 已登录设备。 */
data class KugouLoginDevice(
    val mid: String = "",
    val dfid: String = "",
    val model: String = "",
    val platform: String = "",
    val location: String = "",
    val lastTime: String = "",
    val version: String = "",
    val appid: String = "",
    val loginType: String = "",
    val isCurrent: Boolean = false,
)

/** 黑名单条目。 */
data class KugouBlacklistEntry(
    val label: String = "song",
    val key: String = "",
    val name: String = "",
    val mixSongId: String? = null,
    val createdAtSec: Long = 0L,
)

data class KugouBlacklistSnapshot(
    val entries: List<KugouBlacklistEntry> = emptyList(),
    val total: Int = 0,
)

/** 听歌偏好（只读展示，lang/style 的原始 JSON 也一并保留）。 */
data class KugouPreference(
    val mode: String = "",
    val gender: String = "",
    val age: String = "",
    val lang: String = "",
    val style: String = "",
    val songLang: String = "",
)

/**
 * 酷狗音乐门面，与 [NeteaseApi] 同一套约定：
 * 读取类失败返回空值，写操作返回 [Result]。
 */
object KugouApi {

    private const val TAG = "KugouApi"

    /** 取链音质回退顺序（由低到高试探，免费账号通常命中 128）。 */
    private val QUALITY_LADDER = listOf("128", "320", "flac", "high", "super")

    /** 酷狗「我喜欢」歌单在列表里的名字。 */
    private const val LIKES_NAME = "我喜欢"

    /** 用户歌单离线缓存键。 */
    private const val CACHE_USER_PLAYLISTS = "kugou_user_playlists"

    /** 风控（需要安全验证）的业务错误码。 */
    private const val SSA_ERRCODE = 20028

    /** 歌词候选最多逐条试几条（按分数从高到低，试到能下到内容为止）。 */
    private const val MAX_LYRIC_CANDIDATES = 3

    private val client: KugouClient get() = AppGraph.kugou
    private val store get() = AppGraph.store

    val isLoggedIn: Boolean get() = client.isLoggedIn()

    /**
     * 拉取当前账号的昵称与头像并落库（酷狗不公开字段名，这里按候选键容错解析）。
     * 解析不到时保留既有值，返回是否拿到了昵称。
     */
    suspend fun refreshProfile(): Boolean = withContext(Dispatchers.IO) {
        if (!client.isLoggedIn()) return@withContext false
        runCatching {
            val data = client.userDetail().body.optJSONObject("data")
                ?: return@runCatching false
            val nested = data.optJSONObject("info")
            val name = data.firstString("nickname", "nick_name", "username", "user_name", "name")
                .ifBlank { nested?.firstString("nickname", "nick_name", "name").orEmpty() }
            val avatar = normalizeCoverUrl(
                data.firstString("pic", "user_pic", "avatar", "headimg", "head_img", "img")
                    .ifBlank {
                        nested?.firstString("pic", "user_pic", "avatar", "headimg", "head_img", "img").orEmpty()
                    },
            )
            if (name.isNotBlank()) store.saveDisplayName(Source.KUGOU, name)
            if (avatar.isNotBlank()) store.saveAvatar(Source.KUGOU, avatar)
            NPLogger.d(
                TAG,
                "用户信息：name=${name.ifBlank { "(未识别)" }} avatar=${avatar.isNotBlank()} " +
                    "dataKeys=${data.keys().asSequence().toList()}",
            )
            name.isNotBlank()
        }.getOrElse {
            NPLogger.w(TAG, "获取用户信息失败：${it.message}")
            false
        }
    }

    // ---------- 概念版登录 / 会员 ----------

    /** 发送酷狗登录验证码。 */
    suspend fun sendLoginCode(mobile: String): Result<String> = runCatching {
        withContext(Dispatchers.IO) {
            val response = client.sendMobileCode(mobile)
            val body = response.body
            if (response.status != 200 || (body.has("status") && body.optInt("status") != 1)) {
                error(body.optString("error").ifBlank { body.optString("msg") }.ifBlank {
                    AppLocale.string(R.string.net_kugou_code_send_fail)
                })
            }
            AppLocale.string(R.string.net_kugou_code_sent)
        }
    }

    /** 手机号 + 验证码登录酷狗概念版。 */
    suspend fun loginByMobile(mobile: String, code: String): Result<String> = runCatching {
        withContext(Dispatchers.IO) {
            val response = client.loginByMobile(mobile, code)
            val body = response.body
            val codeValue = body.optInt("error_code", body.optInt("errcode", 0))
            if (body.optInt("status", 0) != 1 || codeValue != 0) {
                error(body.optString("error").ifBlank { body.optString("error_msg") }.ifBlank {
                    body.optString("msg").ifBlank { AppLocale.string(R.string.net_kugou_login_fail) }
                })
            }
            val loginData = body.optJSONObject("data")
            val token = body.optString("token").ifBlank { loginData?.optString("token").orEmpty() }
            val userid = body.optString("userid").ifBlank {
                loginData?.optString("userid").orEmpty()
            }
            if (token.isBlank() || userid.isBlank()) {
                if (codeValue == 34175 || body.has("accounts")) {
                    error(AppLocale.string(R.string.net_kugou_multi_account))
                }
                error(AppLocale.string(R.string.net_kugou_no_credential))
            }
            client.saveLogin(
                token = token,
                userid = userid,
                t1 = body.optString("t1"),
                vipType = body.optString("vip_type"),
                vipToken = body.optString("vip_token"),
            )
            store.saveCookies(Source.KUGOU, client.cookies())
            runCatching { refreshProfile() }
            runCatching { refreshVipInfo() }
            AppLocale.string(R.string.lgn_login_success)
        }
    }

    /** 查询概念版会员状态并落库；失败保留上次结果。 */
    suspend fun refreshVipInfo(): Boolean = withContext(Dispatchers.IO) {
        if (!client.isLoggedIn()) {
            store.kugouVipActive = false
            store.kugouVipType = ""
            store.kugouVipEndTime = ""
            return@withContext false
        }
        runCatching {
            val body = client.userVipDetail().body.unwrapData()
            val items = body.optJSONArray("busi_vip")
            val activeItems = ArrayList<JSONObject>()
            if (items != null) {
                for (i in 0 until items.length()) {
                    val item = items.optJSONObject(i) ?: continue
                    if (item.optInt("is_vip", 0) == 1) activeItems += item
                }
            }
            val active = activeItems.firstOrNull {
                it.optString("product_type") == "svip" || it.optString("busi_type") == "concept"
            } ?: activeItems.firstOrNull()
            val productType = active?.optString("product_type").orEmpty().ifBlank {
                when {
                    body.optBoolean("isSuperVip", false) -> "svip"
                    body.optBoolean("isConceptVip", false) -> "tvip"
                    else -> ""
                }
            }
            val isVip = body.optInt("is_vip", 0) == 1 ||
                body.optBoolean("isSuperVip", false) || body.optBoolean("isConceptVip", false) ||
                activeItems.isNotEmpty()
            val endTime = active?.optString("vip_end_time").orEmpty().ifBlank {
                body.optString("vip_end_time")
            }
            store.kugouVipActive = isVip
            store.kugouVipType = productType
            store.kugouVipEndTime = endTime
            NPLogger.d(TAG, "会员状态：vip=$isVip type=$productType end=$endTime")
            true
        }.getOrElse {
            NPLogger.w(TAG, "查询概念版会员失败：${it.message}")
            false
        }
    }

    /** 读取缓存的会员状态。 */
    /** 拉取当前账号的听歌等级 / 累计时长；未登录或失败返回 null。 */
    suspend fun gradeInfo(): KugouGradeInfo? = withContext(Dispatchers.IO) {
        if (!client.isLoggedIn()) return@withContext null
        runCatching {
            val body = client.userGradeInfo().body
            val data = body.optJSONObject("data") ?: body
            val current = data.optInt("p_current_point", data.optInt("pCurrentPoint", 0))
            val nextPoint = data.optInt(
                "p_next_grade_point",
                data.optInt("pNextGradePoint", 0),
            )
            KugouGradeInfo(
                level = data.optInt("p_grade", data.optInt("pGrade", 0)),
                listenSeconds = data.optLong(
                    "d_sec",
                    data.optLong("dSec", data.optLong("duration", 0L)),
                ),
                currentPoint = current,
                nextGradePoint = nextPoint,
                nextLevel = data.optInt("p_next_grade", data.optInt("pNextGrade", 0)),
            )
        }.getOrNull()
    }

    /** 当前账号的畅听 / 概念版会员状态；失败时回退到本地缓存。 */
    suspend fun vipProducts(): List<KugouVipProduct> = withContext(Dispatchers.IO) {
        if (!client.isLoggedIn()) return@withContext emptyList()
        val result = runCatching {
            val body = client.userVipDetail().body.unwrapData()
            val items = body.optJSONArray("busi_vip")
            val out = ArrayList<KugouVipProduct>()
            if (items != null) {
                for (i in 0 until items.length()) {
                    val item = items.optJSONObject(i) ?: continue
                    val isVip = item.optInt("is_vip", 0) == 1 || item.optString("is_vip") == "1"
                    if (!isVip) continue
                    val rawType = item.optString("product_type")
                        .ifBlank { item.optString("busi_type") }
                    val type = when (rawType) {
                        "concept", "svip" -> "svip"
                        "tvip" -> "tvip"
                        else -> rawType
                    }
                    if (type.isNotBlank() && out.none { it.productType == type }) {
                        out.add(
                            KugouVipProduct(
                                productType = type,
                                endTime = item.optString("vip_end_time"),
                            ),
                        )
                    }
                }
            }
            out
        }.getOrDefault(emptyList())
        if (result.isNotEmpty()) return@withContext result
        // 回退到上次 refreshVipInfo 的结果，至少能显示当前主会员
        if (store.kugouVipActive) {
            listOf(KugouVipProduct(store.kugouVipType.ifBlank { "vip" }, store.kugouVipEndTime))
        } else {
            emptyList()
        }
    }

    /** 当前账号的登录设备列表。 */
    suspend fun loginDevices(): List<KugouLoginDevice> = withContext(Dispatchers.IO) {
        if (!client.isLoggedIn()) return@withContext emptyList()
        runCatching {
            val body = client.loginDevices().body
            val data = body.optJSONObject("data") ?: body
            val list = data.optJSONArray("li")
            val cookies = client.cookies()
            val localMid = cookies["KUGOU_API_MID"].orEmpty()
            val localDfid = cookies["dfid"].orEmpty()
            val out = ArrayList<KugouLoginDevice>()
            if (list != null) {
                for (i in 0 until list.length()) {
                    val item = list.optJSONObject(i) ?: continue
                    val mid = item.optString("mid")
                    val dfid = item.optString("mt")
                    val current = when {
                        localMid.isNotBlank() && mid.isNotBlank() -> mid == localMid
                        localDfid.isNotBlank() -> dfid == localDfid
                        else -> false
                    }
                    out.add(
                        KugouLoginDevice(
                            mid = mid,
                            dfid = dfid,
                            model = item.optString("dev"),
                            platform = item.optString("app"),
                            location = item.optString("loc"),
                            lastTime = item.optString("t"),
                            version = item.optString("ver"),
                            appid = item.optString("appid"),
                            loginType = item.optString("login_type"),
                            isCurrent = current,
                        ),
                    )
                }
            }
            out.sortedByDescending { it.isCurrent }
        }.getOrDefault(emptyList())
    }

    /** 内容黑名单列表。 */
    suspend fun blacklist(label: String, page: Int = 1, pagesize: Int = 30): KugouBlacklistSnapshot =
        withContext(Dispatchers.IO) {
            if (!client.isLoggedIn()) return@withContext KugouBlacklistSnapshot()
            runCatching {
                val body = client.blacklistList(label, page, pagesize).body
                val data = body.optJSONObject("data") ?: body
                val items = data.optJSONArray("items")
                val entries = ArrayList<KugouBlacklistEntry>()
                if (items != null) {
                    for (i in 0 until items.length()) {
                        val item = items.optJSONObject(i) ?: continue
                        val songKey = item.optString("song_k")
                        val singerKey = item.optString("singer_k")
                        val isSong = songKey.isNotBlank() || !item.has("singer_k")
                        val rawValue = item.opt(if (isSong) "song_v" else "singer_v")
                        val obj = when (rawValue) {
                            is JSONObject -> rawValue
                            is String -> runCatching { JSONObject(rawValue) }.getOrNull()
                            else -> null
                        }
                        val itemTime = obj?.optString("t")?.toLongOrNull()
                            ?: item.optLong("t", 0L)
                        entries.add(
                            KugouBlacklistEntry(
                                label = if (isSong) "song" else "singer",
                                key = if (isSong) songKey else singerKey,
                                name = obj?.optString("n").orEmpty(),
                                mixSongId = obj?.optString("m")?.takeIf { it.isNotBlank() },
                                createdAtSec = itemTime,
                            ),
                        )
                    }
                }
                KugouBlacklistSnapshot(
                    entries = entries,
                    total = data.optInt("total", entries.size),
                )
            }.getOrDefault(KugouBlacklistSnapshot())
        }

    /** 听歌偏好（只读）。 */
    suspend fun preference(): KugouPreference = withContext(Dispatchers.IO) {
        if (!client.isLoggedIn()) return@withContext KugouPreference()
        runCatching {
            val body = client.userPreference().body
            val data = body.optJSONObject("data") ?: body
            KugouPreference(
                mode = data.optString("mode"),
                gender = data.optString("gender"),
                age = data.optString("age"),
                lang = data.optString("lang"),
                style = data.optString("style"),
                songLang = data.optString("song_lang"),
            )
        }.getOrDefault(KugouPreference())
    }

    fun cachedVipInfo(): KugouVipInfo = KugouVipInfo(
        isVip = store.kugouVipActive,
        isConcept = store.kugouVipType == "svip",
        productType = store.kugouVipType,
        endTime = store.kugouVipEndTime,
    )

    /** 本月领取记录（data 已解包）。 */
    suspend fun vipReceiveHistory(): JSONObject = withContext(Dispatchers.IO) {
        client.vipReceiveHistory().body.unwrapData()
    }

    /** 领取当日会员。 */
    suspend fun claimDailyVip(): Boolean = withContext(Dispatchers.IO) {
        val body = client.dailyVip().body
        val data = body.unwrapData()
        body.optInt("status", 1) == 1 &&
            (!data.has("status") || data.optInt("status") == 1) &&
            data.optInt("error_code", 0) == 0
    }

    /** 把当日会员升级为概念版 VIP。 */
    suspend fun upgradeVipReward(): Boolean = withContext(Dispatchers.IO) {
        val body = client.upgradeVipReward().body
        val data = body.unwrapData()
        body.optInt("status", 1) == 1 &&
            (!data.has("status") || data.optInt("status") == 1) &&
            data.optInt("error_code", 0) == 0
    }

    private fun JSONObject.unwrapData(): JSONObject = optJSONObject("data") ?: this

    private fun JSONObject.firstString(vararg keys: String): String =
        keys.firstNotNullOfOrNull { key -> optString(key).takeIf { it.isNotBlank() } }.orEmpty()

    // ---------- 搜索 ----------

    suspend fun searchSongs(keyword: String, page: Int = 1, pageSize: Int = 30): Paged<Song> =
        withContext(Dispatchers.IO) {
            runCatching {
                val response = client.search(keyword, page, pageSize)
                if (response.status != 200) return@runCatching Paged<Song>(emptyList(), 0, page, false)
                val data = response.body.optJSONObject("data")
                    ?: return@runCatching Paged<Song>(emptyList(), 0, page, false)
                val lists = data.optJSONArray("lists")
                    ?: return@runCatching Paged<Song>(emptyList(), 0, page, false)
                val total = data.optString("total").toIntOrNull() ?: 0
                val songs = (0 until lists.length()).mapNotNull { parseSearchItem(lists.optJSONObject(it)) }
                Paged(songs, total, page, page * pageSize < total)
            }.getOrElse {
                NPLogger.w(TAG, "搜索失败：${it.message}")
                Paged(emptyList(), 0, page, false)
            }
        }

    private fun parseSearchItem(item: JSONObject?): Song? {
        item ?: return null
        val hash = item.optString("FileHash").takeIf { it.isNotBlank() } ?: return null
        val name = item.optString("OriSongName").takeIf { it.isNotBlank() } ?: return null
        val cover = normalizeCoverUrl(item.optString("Image"))
            .ifBlank {
                normalizeCoverUrl(item.optJSONObject("trans_param")?.optString("union_cover").orEmpty())
            }
        return Song(
            id = hash,
            name = name,
            artist = item.optString("SingerName"),
            albumName = item.optString("AlbumName"),
            cover = cover,
            durationMs = normalizeDurationMs(item.optString("Duration").toLongOrNull().orZero()),
            source = Source.KUGOU,
            playId = hash,
        )
    }

    private fun Long?.orZero(): Long = this ?: 0L

    /**
     * 酷狗各接口的时长字段单位不统一：搜索接口 `Duration` 给的是**秒**，
     * 歌单接口的 `duration_128` / `timelen` 给的是**毫秒**（个别旧接口又会给秒），
     * 直接混用会让时长显示成巨大值或 0——而时长为 0 会连带
     * 歌词检索（酷狗按 duration 匹配）和跨源匹配（时长是打分项）一起失败，
     * 表现就是「时长、封面、歌词都加载不了」。
     *
     * 这里统一归一到毫秒：歌曲时长不可能短到 10 毫秒、也不可能长到 10000 秒
     * （约 2.8 小时），所以「小于 1 万视为秒、否则视为毫秒」的边界是安全的。
     */
    private fun normalizeDurationMs(raw: Long): Long = when {
        raw <= 0L -> 0L
        raw < 10_000L -> raw * 1000L
        else -> raw
    }

    /**
     * 封面模板的统一归一。
     *
     * 同一个站里两种模板写法混着返回：
     *  - `…/size/{size}/…`  → `/{size}/` 这条规则能匹配；
     *  - `…/{size}_150.jpg` → 只有裸 `{size}`，若只做 `/{size}/` 就匹配不上，
     *    `{size}_150` 会原样留在 URL 里 → Coil 请求必然失败 → 永久停在占位图。
     * 所以两条都做，且顺序不能反（先裸 `{size}` 会留下一个孤零零的 `/`）。
     * 空串原样返回，占位图交给 UI 层，绝不返回半截畸形 URL。
     */
    private fun normalizeCoverUrl(raw: String): String =
        raw.replace("/{size}/", "/").replace("{size}", "").trim()

    // ---------- 播放 ----------

    /**
     * 取播放链接。按 [QUALITY_LADDER] 逐个音质试探，返回第一个可用的直链。
     *
     * `/v5/url` 的三种结果都实测确认过：
     *  - `status=1` + `url` → 可播放；
     *  - `status=2` + `fail_process` 含 `buy`（附 60s `hash_offset`）→ 付费专辑，未购买只给试听，此时直接放弃试探；
     *  - `errcode=20028` → 触发风控，通常是设备尚未注册（dfid 无效）导致。
     *
     * [albumAudioId] 允许为空（酷狗接受 0）。
     */
    suspend fun songUrl(hash: String, albumAudioId: String): ResolveResult = withContext(Dispatchers.IO) {
        if (hash.isBlank()) return@withContext ResolveResult("", AppLocale.string(R.string.net_kugou_missing_hash))
        val albumId = albumAudioId.ifBlank { "0" }
        var challenged = false

        // 设置里指定了音质就先试它，失败再按阶梯回退
        val preferred = store.kugouQuality
        val ladder = if (preferred == "auto") QUALITY_LADDER
        else listOf(preferred) + QUALITY_LADDER.filter { it != preferred }

        for (quality in ladder) {
            val body = runCatching { client.songUrl(hash, albumId, quality).body }.getOrNull() ?: continue
            val direct = body.optJSONArray("url")?.optString(0).orEmpty().trim()
                .ifBlank { body.optJSONArray("backupUrl")?.optString(0).orEmpty().trim() }
            // 无版权/未购买时 url 可能是 JSON null，optString 给出的是字符串 "null"，
            // 只判非空会把它当有效直链传下去，下载时直接闪退
            if (isDirectUrl(direct)) return@withContext ResolveResult(direct)

            val failProcess = body.optJSONArray("fail_process")
            val needsBuy = (0 until (failProcess?.length() ?: 0))
                .any { failProcess?.optString(it) == "buy" } || body.has("hash_offset")
            if (needsBuy) {
                NPLogger.d(TAG, "取链被拒（付费专辑）：$hash")
                return@withContext ResolveResult(
                    "", AppLocale.string(R.string.net_kugou_paid)
                )
            }
            if (body.optInt("errcode") == SSA_ERRCODE) challenged = true
        }

        val reason = if (challenged) {
            AppLocale.string(R.string.net_kugou_security_check)
        } else {
            AppLocale.string(R.string.net_kugou_no_stream)
        }
        NPLogger.w(TAG, "取链失败：$hash（$reason）")
        ResolveResult("", reason)
    }

    // ---------- 歌词 ----------

    /**
     * 酷狗歌词：`krcs` 检索候选 → `lyrics/download` 下载明文 LRC（公开接口，无需登录）。
     *
     * 检索带上 hash 与时长提高匹配度；候选不止一条时按平台自报的 score 与时长差排序，
     * 从最像的开始逐条试（同名的现场版 / 翻唱常常排在前面）。
     * 中文译文随 KRC 一起取；**带中文译文的候选优先用**，否则留最靠前的一条兜底。
     * 无候选或全部下载失败时返回空列表。
     */
    suspend fun lyric(song: Song): List<LyricLine> = withContext(Dispatchers.IO) {
        runCatching {
            val keyword = listOf(song.name, song.artist)
                .filter { it.isNotBlank() }
                .joinToString(" ")
            if (keyword.isBlank()) return@runCatching emptyList()

            val search = client.lyricSearch(
                keyword = keyword,
                hash = song.playId.ifEmpty { song.id },
                durationMs = song.durationMs,
            ).body
            val candidates = search.optJSONArray("candidates")
                ?: search.optJSONObject("data")?.optJSONArray("candidates")
                ?: JSONArray()

            // 接口给的候选未必第一条就是对的（同名的现场版 / 翻唱常常排在前面）：
            // 按平台自报的 score 降序、时长差升序排，从最像的开始逐条试，
            // 试到第一条能下到且解析出内容的就用它——与 NeriPlayer 的 getBestLyricPayload 同款策略。
            val ranked = (0 until candidates.length())
                .mapNotNull { candidates.optJSONObject(it) }
                .filter { it.optString("id").isNotBlank() && it.optString("accesskey").isNotBlank() }
                .sortedWith(
                    compareByDescending<JSONObject> { it.optDouble("score", 0.0) }
                        .thenBy { candidate ->
                            // 歌词接口的 duration 单位历来有秒/毫秒两种说法，
                            // 用搜索接口那套归一化兜住，时长差只作次级排序依据
                            val durationMs = normalizeDurationMs(candidate.optLong("duration", 0L))
                            if (durationMs <= 0L || song.durationMs <= 0L) {
                                Long.MAX_VALUE
                            } else {
                                abs(durationMs - song.durationMs)
                            }
                        },
                )
                .take(MAX_LYRIC_CANDIDATES)

            // 逐条试：能下到内容的先留作兜底；一旦遇到**带中文译文**的候选就直接用它。
            // 酷狗同一首歌会挂好几份歌词（不同上传者），排最前面的常常只有音译没有中文译文
            // （KRC 的 language 标签里 type==1 才是译文，type==0 是音译），
            // 只认第一条就会白丢翻译——这正是「日文歌下面没有中文」的一大来源。
            var fallback: List<LyricLine>? = null
            for (best in ranked) {
                val id = best.optString("id")
                val accessKey = best.optString("accesskey")

                val download = runCatching { client.lyricDownload(id, accessKey).body }.getOrNull()
                val content = download?.optString("content").orEmpty()
                if (content.isBlank()) continue
                val original = runCatching {
                    Parsers.parseLrc(String(Base64.decode(content, Base64.DEFAULT), Charsets.UTF_8))
                }.getOrNull().orEmpty()
                if (original.isEmpty()) continue

                // 中文译文不在明文 LRC 里，只在 KRC 的 language 标签中，单独拉一次；
                // 拿不到就只显示原文，不影响主流程。
                val translated = runCatching {
                    val krc = client.lyricDownloadKrc(id, accessKey).body.optString("content")
                    if (krc.isBlank()) null else KugouKrc.translationLrc(krc)
                }.getOrNull()
                    ?.let { runCatching { Parsers.parseLrc(it) }.getOrNull() }
                    .orEmpty()

                if (translated.isNotEmpty()) {
                    return@runCatching Parsers.mergeTranslation(original, translated)
                }
                if (fallback == null) fallback = original
                // 整首都是汉字行，本来就不挂译文，再往下试只是白费两次请求
                if (original.none { !Parsers.isMostlyChinese(it.text) }) break
            }
            fallback.orEmpty()
        }.getOrElse {
            NPLogger.w(TAG, "获取歌词失败：${it.message}")
            emptyList()
        }
    }

    // ---------- 我的歌单 / 我喜欢 ----------

    /**
     * 用户歌单（含系统「我喜欢」）。
     * 返回值里「我喜欢」带 [Playlist.name]，调用方据 [isLikesName] 区分。
     * 取不到（离线）时回退上次缓存。
     */
    suspend fun userPlaylists(): List<Playlist> = withContext(Dispatchers.IO) {
        runCatching {
            val out = LinkedHashMap<String, Playlist>()
            var page = 1
            // 一次请求最多 100 条，但账号歌单可能更多；逐页拉到短页或重复页为止。
            while (page <= 20) {
                val response = client.userPlaylists(page = page, pageSize = 100)
                if (response.status != 200) break
                val info = response.body.optJSONObject("data")?.optJSONArray("info") ?: break
                val before = out.size
                for (index in 0 until info.length()) {
                    val obj = info.optJSONObject(index) ?: continue
                    val listId = obj.optString("listid").takeIf { it.isNotBlank() && it != "0" }
                        ?: continue
                    val globalId = obj.optString("global_collection_id").orEmpty()
                    val name = obj.optString("name").ifBlank { obj.optString("listname") }
                        .takeIf { it.isNotBlank() } ?: continue
                    // 私有/自建歌单走 listid 接口，公开歌单走 global_collection_id 接口
                    val routeId = if (globalId.isNotBlank()) globalId else listId
                    out[routeId] = Playlist(
                        id = routeId,
                        name = name,
                        cover = normalizeCoverUrl(obj.optString("pic")),
                        songCount = obj.optString("count").toIntOrNull()
                            ?: obj.optString("m_count").toIntOrNull() ?: 0,
                        source = Source.KUGOU,
                    )
                }
                if (info.length() < 100 || out.size == before) break
                page++
            }
            out.values.toList()
        }.getOrElse {
            NPLogger.w(TAG, "获取用户歌单失败：${it.message}")
            emptyList()
        }
            .takeIf { it.isNotEmpty() }
            ?.also { store.cachePut(CACHE_USER_PLAYLISTS, JsonCodecs.playlistsToJson(it)) }
            ?: JsonCodecs.playlistsFromJson(store.cacheGet(CACHE_USER_PLAYLISTS))
    }

    /** 歌单名是否为酷狗的系统「我喜欢」。 */
    fun isLikesName(name: String): Boolean = name.trim() == LIKES_NAME

    /** 定位「我喜欢」歌单；未登录或接口未返回时为空。 */
    suspend fun likesPlaylist(): Playlist? = userPlaylists().firstOrNull { isLikesName(it.name) }

    /** 按 id 在用户歌单里找元信息（详情页标题/封面用）。 */
    suspend fun findPlaylist(playlistId: String): Playlist? =
        userPlaylists().firstOrNull { it.id == playlistId }

    // ---------- 歌单曲目 ----------

    suspend fun playlistTracks(playlistId: String, page: Int = 1, pageSize: Int = 100): Paged<Song> =
        withContext(Dispatchers.IO) {
            runCatching {
                val response = if (playlistId.startsWith("collection_")) {
                    client.playlistTracks(playlistId, page, pageSize)
                } else {
                    client.playlistTracksSelf(playlistId, page, pageSize)
                }
                if (response.status != 200) return@runCatching Paged<Song>(emptyList(), 0, page, false)
                val data = response.body.optJSONObject("data")
                    ?: return@runCatching Paged<Song>(emptyList(), 0, page, false)

                val publicSongs = data.optJSONArray("songlist")
                val songs = if (publicSongs != null) {
                    (0 until publicSongs.length()).mapNotNull { parsePublicItem(publicSongs.optJSONObject(it)) }
                } else {
                    val selfSongs = data.optJSONArray("songs") ?: JSONArray()
                    (0 until selfSongs.length()).mapNotNull { parseSelfItem(selfSongs.optJSONObject(it)) }
                }
                val rawTotal = data.optString("total").toIntOrNull()
                val total = rawTotal ?: songs.size
                // 自建歌单的 /v4 接口不一定给 total；拿到整页时按「可能还有下一页」继续翻。
                // 只信 total 会在接口缺字段时把列表截死在第一页（100 首）。
                val hasMore = page * pageSize < total ||
                    songs.size >= pageSize ||
                    (rawTotal == null && songs.isNotEmpty())
                Paged(songs, total, page, hasMore)
            }.getOrElse {
                NPLogger.w(TAG, "获取歌单曲目失败：${it.message}")
                Paged(emptyList(), 0, page, false)
            }
        }

    // ---------- 云盘 ----------

    /** 当前账号的云盘列表（一页）。未登录或接口失败时返回空页。 */
    suspend fun cloudDrive(page: Int = 1, pageSize: Int = 30): CloudDrivePage =
        withContext(Dispatchers.IO) {
            if (!isLoggedIn) {
                return@withContext CloudDrivePage(CloudDriveInfo(), emptyList(), page, false)
            }
            runCatching {
                val response = client.userCloud(page, pageSize)
                if (response.status != 200) {
                    NPLogger.w(TAG, "云盘列表失败：HTTP/业务 ${response.status}")
                    return@runCatching CloudDrivePage(
                        CloudDriveInfo(), emptyList(), page, false, failed = true,
                    )
                }
                val root = response.body.optJSONObject("data") ?: response.body
                val items = root.optJSONArray("list") ?: JSONArray()
                val songs = ArrayList<Song>(items.length())
                for (i in 0 until items.length()) {
                    parseCloudItem(items.optJSONObject(i))?.let(songs::add)
                }
                val info = CloudDriveInfo(
                    totalCount = root.optInt("list_count", songs.size)
                        .takeIf { it > 0 } ?: songs.size,
                    usedBytes = root.optLong("used_size", 0L),
                    availableBytes = root.optLong(
                        "availble_size",
                        root.optLong("available_size", 0L),
                    ),
                    maxBytes = root.optLong("max_size", 0L),
                )
                val hasMore = if (info.totalCount > 0) {
                    page * pageSize < info.totalCount
                } else {
                    songs.size >= pageSize
                }
                CloudDrivePage(info, songs, page, hasMore)
            }.getOrElse {
                NPLogger.w(TAG, "读取云盘失败：${it.message}")
                CloudDrivePage(CloudDriveInfo(), emptyList(), page, false, failed = true)
            }
        }

    /**
     * 云盘曲目的播放地址。
     * `album_audio_id` 同时作为接口里的 audio_id 传入（与 E-cells-Music 的
     * `cloudSongUrl` 一致）。
     */
    suspend fun cloudSongUrl(song: Song): ResolveResult = withContext(Dispatchers.IO) {
        val hash = song.playId.ifBlank { song.id.removePrefix("cloud:") }
        if (hash.isBlank()) {
            return@withContext ResolveResult("", AppLocale.string(R.string.net_kugou_missing_hash))
        }
        val response = runCatching {
            client.cloudSongUrl(
                hash = hash,
                albumAudioId = song.playSubId.ifBlank { "0" },
                name = song.name,
            )
        }.getOrNull()
        if (response == null || response.status != 200) {
            NPLogger.w(TAG, "云盘取链失败：$hash")
            return@withContext ResolveResult("", AppLocale.string(R.string.net_kugou_no_stream))
        }
        val data = response.body.optJSONObject("data") ?: response.body
        val direct = data.optString("url").ifBlank {
            data.optJSONArray("url")?.optString(0).orEmpty()
        }.ifBlank {
            data.optJSONObject("url")?.optString("url").orEmpty()
        }.trim()
        if (isDirectUrl(direct)) {
            ResolveResult(direct)
        } else {
            NPLogger.w(TAG, "云盘取链没有有效地址：$hash")
            ResolveResult("", AppLocale.string(R.string.net_kugou_no_stream))
        }
    }

    /** 云盘列表项 → Song。元数据在 `album_info/authors`，cover 在 album_info。 */
    private fun parseCloudItem(obj: JSONObject?): Song? {
        obj ?: return null
        val hash = obj.optString("hash").ifBlank { obj.optString("hash_std") }
            .takeIf { it.isNotBlank() } ?: return null
        val album = obj.optJSONObject("album_info")
        val authors = obj.optJSONArray("authors")
        val artist = if (authors != null && authors.length() > 0) {
            (0 until authors.length())
                .mapNotNull { i ->
                    authors.optJSONObject(i)?.optString("author_name")
                        ?.takeIf { it.isNotBlank() }
                }
                .joinToString(" / ")
                .ifBlank { obj.optString("author_name") }
        } else {
            obj.optString("author_name")
        }
        val ext = obj.optString("ext")
        val rawName = obj.optString("name").ifBlank { obj.optString("audio_name") }
        val cleanName = stripCloudExtension(rawName, ext)
        val audioId = obj.optString("audio_id")
            .ifBlank { obj.optString("album_audio_id") }
        val albumAudioId = obj.optString("album_audio_id").ifBlank { audioId }
        return Song(
            // 加前缀避免和普通曲库里的同 hash 曲目撞 key；取链只认 playId/playSubId。
            id = "cloud:" + audioId.ifBlank { albumAudioId.ifBlank { hash } },
            name = cleanName.ifBlank { rawName }.ifBlank { hash },
            artist = artist.ifBlank { "未知艺人" },
            albumId = album?.optString("album_id").orEmpty(),
            albumName = album?.optString("album_name").orEmpty(),
            cover = normalizeCoverUrl(
                album?.optString("sizable_cover").orEmpty().ifBlank {
                    obj.optString("cover")
                },
            ),
            durationMs = normalizeDurationMs(obj.optString("timelen").toLongOrNull().orZero()),
            source = Source.KUGOU,
            playId = hash,
            playSubId = albumAudioId,
            isCloudDrive = true,
        )
    }

    private fun stripCloudExtension(name: String, ext: String): String {
        val suffix = when {
            ext.isBlank() -> ""
            ext.startsWith('.') -> ext
            else -> ".$ext"
        }
        if (suffix.isNotEmpty() && name.endsWith(suffix, ignoreCase = true)) {
            return name.dropLast(suffix.length)
        }
        val dot = name.lastIndexOf('.')
        if (dot > 0) {
            val known = setOf(".mp3", ".flac", ".wav", ".m4a", ".aac", ".ogg")
            val possible = name.substring(dot)
            if (possible.lowercase() in known) return name.substring(0, dot)
        }
        return name
    }

    /** `/pubsongs/v2/get_other_list_file_nofilt` 的 data.songlist 结构。 */
    private fun parsePublicItem(obj: JSONObject?): Song? {
        obj ?: return null
        val audio = obj.optJSONObject("audio_info")
        val album = obj.optJSONObject("album_info")
        val hash = audio?.optString("hash_128").orEmpty()
            .ifBlank { obj.optJSONObject("deprecated")?.optString("hash").orEmpty() }
            .takeIf { it.isNotBlank() } ?: return null
        val albumAudioId = obj.optString("album_audio_id")
        val name = obj.optString("songname").takeIf { it.isNotBlank() } ?: return null
        return Song(
            id = hash,
            name = name,
            artist = obj.optString("author_name"),
            albumId = albumAudioId,
            albumName = album?.optString("album_name").orEmpty(),
            cover = normalizeCoverUrl(album?.optString("sizable_cover").orEmpty()),
            durationMs = normalizeDurationMs(audio?.optString("duration_128")?.toLongOrNull().orZero()),
            source = Source.KUGOU,
            playId = hash,
            playSubId = albumAudioId,
        )
    }

    /** `/v4/get_list_all_file` 的 data.songs 结构。 */
    private fun parseSelfItem(obj: JSONObject?): Song? {
        obj ?: return null
        val hash = obj.optString("hash").takeIf { it.isNotBlank() } ?: return null
        val rawName = obj.optString("name")
        val singerInfo = obj.optJSONArray("singerinfo")
        val artists = if (singerInfo != null && singerInfo.length() > 0) {
            (0 until singerInfo.length())
                .mapNotNull { singerInfo.optJSONObject(it)?.optString("name")?.takeIf { it.isNotBlank() } }
                .joinToString(", ")
        } else {
            rawName.substringBefore(" - ", "")
        }
        val albumAudioId = obj.optString("mixsongid")
            .ifBlank { obj.optString("album_id") }
        return Song(
            id = hash,
            name = rawName.substringAfter(" - ", rawName),
            artist = artists,
            albumId = albumAudioId,
            albumName = obj.optJSONObject("albuminfo")?.optString("name").orEmpty(),
            cover = normalizeCoverUrl(obj.optString("cover"))
                .ifBlank {
                    normalizeCoverUrl(obj.optJSONObject("trans_param")?.optString("union_cover").orEmpty())
                },
            durationMs = normalizeDurationMs(obj.optString("timelen").toLongOrNull().orZero()),
            source = Source.KUGOU,
            playId = hash,
            playSubId = albumAudioId,
        )
    }

    // ---------- 扫码登录 ----------

    suspend fun createQrKey(): String = withContext(Dispatchers.IO) {
        runCatching {
            val response = client.createQrKey()
            response.body.optJSONObject("data")?.optString("qrcode").orEmpty()
        }.getOrElse {
            NPLogger.w(TAG, "申请二维码失败：${it.message}")
            ""
        }
    }

    /**
     * 轮询扫码状态。扫码进度在 `data.status`（顶层 `status` 是业务状态，不能拿来判断）：
     * 1 等待扫码、2 已扫码待确认、4 成功、0 已过期。
     */
    suspend fun checkQr(key: String): QrStatus = withContext(Dispatchers.IO) {
        runCatching {
            val response = client.checkQrCode(key)
            val data = response.body.optJSONObject("data") ?: return@runCatching QrStatus.Waiting
            val status = data.optString("status").toIntOrNull() ?: return@runCatching QrStatus.Waiting
            when (status) {
                4 -> {
                    val token = data.optString("token")
                    val userid = data.optString("userid")
                    if (token.isBlank() || userid.isBlank()) {
                        QrStatus.Failed(AppLocale.string(R.string.net_kugou_no_credential))
                    } else {
                        client.saveLogin(
                            token = token,
                            userid = userid,
                            t1 = data.optString("t1").ifBlank { response.body.optString("t1") },
                            vipType = data.optString("vip_type").ifBlank { response.body.optString("vip_type") },
                            vipToken = data.optString("vip_token").ifBlank { response.body.optString("vip_token") },
                        )
                        store.saveCookies(Source.KUGOU, client.cookies())
                        val nickname = data.optString("nickname")
                        if (nickname.isNotBlank()) store.saveDisplayName(Source.KUGOU, nickname)
                        runCatching { refreshVipInfo() }
                        QrStatus.Success(store.displayName(Source.KUGOU).ifBlank { AppLocale.string(R.string.net_kugou_default_name) })
                    }
                }
                2 -> QrStatus.Scanned
                1 -> QrStatus.Waiting
                0 -> QrStatus.Failed(AppLocale.string(R.string.net_qr_expired))
                else -> QrStatus.Waiting
            }
        }.getOrElse {
            NPLogger.w(TAG, "扫码状态查询失败：${it.message}")
            QrStatus.Waiting
        }
    }

    fun logout() {
        store.clearSession(Source.KUGOU)
        client.seed(store.cookieMap(Source.KUGOU))
        store.kugouVipActive = false
        store.kugouVipType = ""
        store.kugouVipEndTime = ""
    }
}
