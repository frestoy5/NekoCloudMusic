package top.aryun.cloudmusic.core.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.model.Comment
import top.aryun.cloudmusic.util.AppLocale
import top.aryun.cloudmusic.util.NPLogger
import top.aryun.cloudmusic.util.readBytesLimited
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * B 站接口异常。
 *
 * [isBan] 标记这是不是风控拉黑（HTTP 412 / code -412 "request was banned"）：
 * 这类错误换套匿名指纹后重试一次通常能恢复，与普通的参数/权限错误区分开。
 */
class BiliException(message: String, val isBan: Boolean = false) : IOException(message)

data class BiliVideoPage(val cid: Long, val page: Int, val part: String, val durationSec: Int)

data class BiliVideoInfo(
    val bvid: String,
    val aid: Long,
    val title: String,
    val cover: String,
    val durationSec: Int,
    val ownerName: String,
    val ownerMid: Long,
    /** 动态 id（`x/web-interface/view` 的 `data.dynamic`），一键四连「转发到动态」要用。 */
    val dynamicId: Long = 0L,
)

data class BiliFavFolder(
    val mediaId: Long,
    val fid: Long,
    val mid: Long,
    val title: String,
    val cover: String,
    val intro: String,
    val count: Int,
    /** attr 的最低位为 1 表示这是账号的默认收藏夹。 */
    val attr: Int,
) {
    val isDefault: Boolean get() = attr and 1 != 0
}

data class BiliFavItem(
    val type: Int,
    val id: Long,
    val bvid: String,
    val title: String,
    val cover: String,
    val durationSec: Int,
    val upperName: String,
    /** UP 主 mid：点歌手名进「UP 主主页」用，0 表示这条没带（老缓存）。 */
    val upperMid: Long = 0L,
    /** 投稿播放量（空间投稿接口顶层 `play`，收藏夹 `cnt_info.play`）。 */
    val playCount: Long = 0L,
    /** 发布时间文本（接口原样给的兜底显示）。 */
    val publishTimeText: String = "",
    /** 发布时间 Unix 秒；没有则为 0。 */
    val pubTs: Long = 0L,
    val danmakuCount: Long = 0L,
    val firstCid: Long = 0L,
    val badgeText: String = "",
)

data class BiliFavPage(
    val folder: BiliFavFolder?,
    val items: List<BiliFavItem>,
    val hasMore: Boolean,
)

/** 视频当前互动状态（PiliPlus 的 videoRelation）：点赞 / 投币数 / 收藏。 */
data class BiliVideoRelation(
    val like: Boolean = false,
    val coin: Int = 0,
    val favorite: Boolean = false,
    val dislike: Boolean = false,
)

/**
 * UP 主空间投稿一页。
 * [nextCursor] 是下一页的游标，取上一页最后一条的 aid；[hasMore] 为 false 时忽略。
 */
data class BiliUpPage(
    val items: List<BiliFavItem>,
    val hasMore: Boolean,
    val nextCursor: String = "",
    val nextOffset: Int = 0,
    val totalCount: Int = 0,
)

/**
 * UP 主资料卡（`x/web-interface/card` + `x/relation/stat`）。
 * 关注 / 粉丝来自 relation/stat，获赞来自 card 接口；ipLocation 为空表示接口没给。
 */
data class BiliUpCard(
    val mid: Long,
    val name: String,
    val face: String,
    val sign: String,
    val following: Long,
    val follower: Long,
    /** 获赞总数。 */
    val likeNum: Long,
    /** 是否大会员（vip.type > 0）。 */
    val vip: Boolean,
    val ipLocation: String,
    /** 账号等级 LV（`card.level_info.current_level`）。 */
    val level: Int = 0,
    /** 认证类型：-1 未认证，0 个人认证，1 机构认证。 */
    val officialType: Int = -1,
    /** 认证说明（`official_verify.desc`）。 */
    val officialDesc: String = "",
    /** 认证全称（`official_verify.splice_title`，没有时为空）。 */
    val officialTitle: String = "",
    /** 为 TA 充电的人数（`/x/v2/space` 的 `elec.total`）。 */
    val chargingCount: Long = 0L,
    /** 加入大航海的人数（`guard.desc` 里的数字）。 */
    val guardCount: Long = 0L,
    /** 投稿数（`archive.count`）。 */
    val archiveCount: Int = 0,
)

/** UP 主空间的合集 / 系列。 */
data class BiliUpCollection(
    val id: Long,
    val mid: Long,
    val isSeries: Boolean,
    val title: String,
    val cover: String = "",
    val description: String = "",
    val total: Int = 0,
)

/** UP 主合集与系列列表（已合并，[isSeries] 区分）。 */
data class BiliUpContentPage(
    val items: List<BiliUpCollection>,
    val hasMore: Boolean,
)

data class BiliSpaceTag(
    val type: String,
    val title: String,
    val uri: String,
)

data class BiliSpaceLive(
    val roomId: Long,
    val roomStatus: Int,
    val liveStatus: Int,
    val title: String,
    val cover: String,
    val online: Int,
)

data class BiliSpaceTabItem(
    val title: String,
    val param: String,
    val seasonId: Long = 0L,
    val seriesId: Long = 0L,
)

data class BiliSpaceTab(
    val title: String,
    val param: String,
    val items: List<BiliSpaceTabItem> = emptyList(),
)

data class BiliSpaceInfo(
    val card: BiliUpCard,
    val pendant: String = "",
    val vipStatus: Int = 0,
    val vipType: Int = 0,
    val vipLabel: String = "",
    val silence: Int = 0,
    val relation: Int = 0,
    val topImage: String = "",
    val nightTopImage: String = "",
    val live: BiliSpaceLive? = null,
    val spaceTags: List<BiliSpaceTag> = emptyList(),
    val chargeFaces: List<String> = emptyList(),
    val guardFaces: List<String> = emptyList(),
    val followUpNames: List<String> = emptyList(),
    val followUpFaces: List<String> = emptyList(),
    val followUpTotal: Int = 0,
    val prInfoContent: String = "",
    val prInfoUrl: String = "",
    val prInfoIcon: String = "",
    val prInfoBg: String = "",
    val prInfoBgNight: String = "",
    val prInfoText: String = "",
    val prInfoTextNight: String = "",
    val tabs: List<BiliSpaceTab> = emptyList(),
    val defaultTab: String = "",
    val hasSeasonOrSeries: Boolean = false,
    val homeArchivesCount: Int = 0,
    val homeArchives: List<BiliFavItem> = emptyList(),
    val homeFavFolders: List<BiliFavFolder> = emptyList(),
)
data class BiliRelationUser(
    val mid: Long,
    val name: String,
    val face: String,
    val sign: String = "",
)

/** 一页关注 / 粉丝列表。 */
data class BiliRelationPage(
    val items: List<BiliRelationUser>,
    val total: Int,
    val hasMore: Boolean,
)
data class BiliVideoStreams(
    val videoUrl: String,
    val videoMime: String,
    val audioUrl: String,
)

data class BiliQrSession(val key: String, val url: String)

data class BiliQrCheck(val code: Int, val message: String, val cookies: Map<String, String>)

data class BiliProfile(val name: String, val avatar: String, val mid: Long)
class BiliClient {

    private companion object {
        const val TAG = "BiliClient"
        const val BASE_PLAY_URL = "https://api.bilibili.com/x/player/wbi/playurl"
        const val NAV_URL = "https://api.bilibili.com/x/web-interface/nav"
        const val FINGERPRINT_URL = "https://api.bilibili.com/x/frontend/finger/spi"
        const val WEB_TICKET_URL =
            "https://api.bilibili.com/bapis/bilibili.api.ticket.v1.Ticket/GenWebTicket"
        const val VIEW_URL = "https://api.bilibili.com/x/web-interface/wbi/view"
        const val SEARCH_TYPE_URL = "https://api.bilibili.com/x/web-interface/wbi/search/type"
        const val PGC_SEASON_URL = "https://api.bilibili.com/pgc/view/web/season"
        const val DANMAKU_URL = "https://api.bilibili.com/x/v1/dm/list.so"
        const val SPACE_ARCHIVE_CURSOR_URL = "https://app.bilibili.com/x/v2/space/archive/cursor"
        const val PAGELIST_URL = "https://api.bilibili.com/x/player/pagelist"
        const val PLAYER_V2_URL = "https://api.bilibili.com/x/player/v2"
        const val PLAYER_WBI_V2_URL = "https://api.bilibili.com/x/player/wbi/v2"
        const val FAV_CREATED_LIST_ALL = "https://api.bilibili.com/x/v3/fav/folder/created/list-all"
        const val FAV_CREATED_LIST = "https://api.bilibili.com/x/v3/fav/folder/created/list"
        const val FAV_COLLECTED_LIST = "https://api.bilibili.com/x/v3/fav/folder/collected/list"
        const val FAV_FOLDER_INFO = "https://api.bilibili.com/x/v3/fav/folder/info"
        const val FAV_RESOURCE_LIST = "https://api.bilibili.com/x/v3/fav/resource/list"
        const val QR_GENERATE_URL =
            "https://passport.bilibili.com/x/passport-login/web/qrcode/generate"
        const val QR_POLL_URL = "https://passport.bilibili.com/x/passport-login/web/qrcode/poll"

        // ---------- 直播 ----------
        /** 直播间列表（App 端，appkey 加签 + 必须带 buvid 头，实测匿名可用）。 */
        const val LIVE_APP_SECOND_LIST =
            "https://api.live.bilibili.com/xlive/app-interface/v2/second/getList"
        /** 直播间列表（网页端，Wbi 加签，作为上者的兜底）。 */
        const val LIVE_WEB_SECOND_LIST =
            "https://api.live.bilibili.com/xlive/web-interface/v1/second/getList"
        /** 直播间详情：标题/封面/分区/主播昵称头像/看过人数。 */
        const val LIVE_ROOM_H5 =
            "https://api.live.bilibili.com/xlive/web-room/v1/index/getH5InfoByRoom"
        /** 取直播流地址（http_stream=FLV / http_hls=m3u8，ExoPlayer 播不了 FLV，优先 HLS）。 */
        const val LIVE_ROOM_PLAY_INFO =
            "https://api.live.bilibili.com/xlive/web-room/v2/index/getRoomPlayInfo"
        /** 弹幕弹道：token + 弹幕服务器列表（要 Wbi 加签，不签会被 -352 拦下）。 */
        const val LIVE_DM_INFO =
            "https://api.live.bilibili.com/xlive/web-room/v1/index/getDanmuInfo"
        /** 进房先拉最近弹幕，免得弹幕区要等主播下次发言才有内容。 */
        const val LIVE_DM_HISTORY =
            "https://api.live.bilibili.com/xlive/web-room/v1/dM/gethistory"
        /** 直播间发言（POST 表单，要 csrf）。 */
        const val LIVE_MSG_SEND = "https://api.live.bilibili.com/msg/send"
        /** SuperChat 当前有效列表。 */
        const val LIVE_SUPER_CHAT_LIST =
            "https://api.live.bilibili.com/av/v1/SuperChat/getMessageList"
        /** 直播间点赞上报（Wbi 表单）。 */
        const val LIVE_LIKE_REPORT =
            "https://api.live.bilibili.com/xlive/app-ucenter/v1/like_info_v3/like/likeReportV3"
        /** 房间表情包。 */
        const val LIVE_EMOTICONS =
            "https://api.live.bilibili.com/xlive/web-ucenter/v2/emoticon/GetEmoticons"
        /** 当前用户的屏蔽规则 + 本房间粉丝牌状态（需要 Wbi）。 */
        const val LIVE_INFO_BY_USER =
            "https://api.live.bilibili.com/xlive/web-room/v1/index/getInfoByUser"
        const val LIVE_ADD_SHIELD_KEYWORD =
            "https://api.live.bilibili.com/xlive/web-ucenter/v1/banned/AddShieldKeyword"
        const val LIVE_DEL_SHIELD_KEYWORD =
            "https://api.live.bilibili.com/xlive/web-ucenter/v1/banned/DelShieldKeyword"
        const val LIVE_SHIELD_USER = "https://api.live.bilibili.com/liveact/shield_user"
        /** 贡献榜 / 高能榜（Wbi）。 */
        const val LIVE_CONTRIBUTION_RANK =
            "https://api.live.bilibili.com/xlive/general-interface/v1/rank/queryContributionRank"
        const val LIVE_FANS_MEDAL_PANEL =
            "https://api.live.bilibili.com/xlive/app-ucenter/v1/fansMedal/panel"
        const val LIVE_USER_MEDAL_INFO =
            "https://api.live.bilibili.com/xlive/app-ucenter/v1/fansMedal/user_medal_info"
        const val LIVE_WEAR_FANS_MEDAL =
            "https://api.live.bilibili.com/xlive/app-ucenter/v1/fansMedal/wear"
        const val LIVE_TAKE_OFF_FANS_MEDAL =
            "https://api.live.bilibili.com/xlive/app-ucenter/v1/fansMedal/take_off"
        const val LIVE_ROOM_ENTRY =
            "https://api.live.bilibili.com/xlive/web-room/v1/index/roomEntryAction"
        const val LIVE_DM_REPORT =
            "https://api.live.bilibili.com/xlive/web-ucenter/v1/dMReport/Report"
        const val LIVE_SC_REPORT =
            "https://api.live.bilibili.com/av/v1/SuperChat/report"
        /** 按主播 mid 批量查直播间状态（免登录免签名）；单个 mid 一样走它。 */
        const val LIVE_STATUS_BY_UIDS =
            "https://api.live.bilibili.com/room/v1/Room/get_status_info_by_uids"
        /** 关注状态：`data.attribute` 为 0 表示未关注。 */
        const val RELATION_INFO = "https://api.bilibili.com/x/relation"
        /** 改关注：act 1 关注 / 2 取关。 */
        const val RELATION_MODIFY = "https://api.bilibili.com/x/relation/modify"

        /** 直播接口要的设备指纹头，64 位占位值（B 站只校验格式）。 */
        const val FP_MASK =
            "1111111111111111111111111111111111111111111111111111111111111111"

        const val CARD_URL = "https://api.bilibili.com/x/web-interface/card"
        const val RELATION_STAT_URL = "https://api.bilibili.com/x/relation/stat"
        const val RELATION_FOLLOWINGS_URL = "https://api.bilibili.com/x/relation/followings"
        const val RELATION_FOLLOWERS_URL = "https://api.bilibili.com/x/relation/followers"
        const val RELATION_FANS_URL = "https://api.bilibili.com/x/relation/fans"
        const val LIVE_FOLLOWING_URL = "https://api.live.bilibili.com/xlive/web-ucenter/v1/xfetter/GetWebList"
        const val SPACE_URL = "https://app.bilibili.com/x/v2/space"
        const val UP_CONTENTS_URL =
            "https://api.bilibili.com/x/polymer/web-space/seasons_series_list"
        const val UP_COLLECTION_VIDEOS_URL =
            "https://api.bilibili.com/x/polymer/web-space/seasons_archives_list"
        const val UP_SERIES_VIDEOS_URL = "https://api.bilibili.com/x/series/archives"
        const val DYNAMIC_FEED_SPACE_URL =
            "https://api.bilibili.com/x/polymer/web-dynamic/v1/feed/space"
        const val DYNAMIC_FEED_ALL_URL =
            "https://api.bilibili.com/x/polymer/web-dynamic/v1/feed/all"
        const val DYNAMIC_FEED_CREATE_URL = "https://api.bilibili.com/x/dynamic/feed/create"
        const val REPLY_URL = "https://api.bilibili.com/x/v2/reply"
        const val REPLY_ADD_URL = "https://api.bilibili.com/x/v2/reply/add"
        const val REPLY_ACTION_URL = "https://api.bilibili.com/x/v2/reply/action"
        const val ARCHIVE_LIKE_URL = "https://api.bilibili.com/x/web-interface/archive/like"
        const val HAS_LIKE_URL = "https://api.bilibili.com/x/web-interface/archive/has/like"
        const val VIDEO_RELATION_URL = "https://api.bilibili.com/x/web-interface/archive/relation"
        const val COIN_ADD_URL = "https://api.bilibili.com/x/web-interface/coin/add"
        const val FAV_RESOURCE_DEAL_URL = "https://api.bilibili.com/x/v3/fav/resource/deal"

        const val WEB_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
        const val WEB_TICKET_UA =
            "Mozilla/5.0 (X11; Linux x86_64; rv:109.0) Gecko/20100101 Firefox/115.0"

        /** App 端接口（`app.bilibili.com`）的 UA、加签密钥与统计参数，与 PiliPlus 一致。 */
        const val APP_UA =
            "Mozilla/5.0 BiliDroid/8.43.0 (bbcallen@gmail.com) os/android model/android " +
                "mobi_app/android build/8430300 channel/master innerVer/8430300 osVer/15 network/2"
        const val APP_KEY = "dfca71928277209b"
        const val APP_SEC = "b5475a8825547a4fc26c7d518eaaa02e"
        const val APP_STATISTICS = """{"appId":1,"platform":3,"version":"8.43.0","abtest":""}"""
        const val APP_VERSION = "8.43.0"
        const val APP_BUILD = "8430300"

        const val REFERER = "https://www.bilibili.com"
        const val QR_REFERER = "https://passport.bilibili.com/login"

        const val DASH_DOLBY = 1 shl 8
        const val WBI_CACHE_MS = 10 * 60 * 1000L
        const val ANON_CACHE_MS = 60 * 60 * 1000L
        const val MAX_RESPONSE_BYTES = 8L * 1024L * 1024L

        /** 风控拉黑（-412）后重试前的等待时长，给风控一点冷却时间。 */
        const val BAN_RETRY_DELAY_MS = 1500L

        /** 首页首跳：真实浏览器加载 B 站第一件事就是 GET 首页拿 Set-Cookie。 */
        const val HOME_URL = "https://www.bilibili.com/"

        /**
         * 相邻两次 API 请求的最小间隔（毫秒）+ 随机抖动上限。
         * B 站 412 是按 IP 的速率限制，同一帧并发好几个请求最容易触发；
         * 真实用户浏览是逐个串行的，这里复刻那种节奏。
         */
        const val MIN_REQUEST_GAP_MS = 250L
        const val REQUEST_JITTER_MS = 200L

        /**
         * 匿名设备指纹 cookie 键。登出（[clearLogin]）或被 -412 拉黑时要一并作废：
         * 这些值由 B 站按会话签发，过期/作废后继续携带会被判成异常客户端。
         */
        val FINGERPRINT_KEYS = setOf(
            "buvid3", "buvid4", "buvid_fp", "buvid_fp_plain", "b_lsid", "_uuid", "uuid_tt_10",
        )
    }

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jar = linkedMapOf<String, String>()
    private val jarLock = Any()

    private val mixinLock = Mutex()

    @Volatile
    private var cachedMixinKey: String? = null

    @Volatile
    private var mixinCachedAt = 0L

    @Volatile
    private var anonCookies: Map<String, String>? = null

    @Volatile
    private var anonCachedAt = 0L

    /**
     * 节流锁：同时只能有一个请求在等待放行，避免并发协程把间隔"叠"到同一时刻。
     * 配合 [lastRequestAt] 保证相邻两次请求至少隔 [MIN_REQUEST_GAP_MS] + 抖动。
     */
    private val throttleLock = Mutex()

    @Volatile
    private var lastRequestAt = 0L

    /**
     * 请求节流：强制相邻两次 API 请求间隔 [MIN_REQUEST_GAP_MS] + 一段随机抖动。
     *
     * B 站 412 是**按 IP** 的速率限制（yt-dlp #5083），同一帧并发 card/stat/arc/dynamics
     * 几个请求最容易被判定成脚本。真实用户浏览是逐个串行且间隔不齐的，
     * 这里复刻那种节奏：既限最小间隔，又加抖动让间隔看起来不机械。
     */
    private suspend fun throttle() {
        throttleLock.withLock {
            val now = System.currentTimeMillis()
            val jitter = java.util.concurrent.ThreadLocalRandom.current()
                .nextLong(0L, REQUEST_JITTER_MS + 1)
            val wait = (lastRequestAt + MIN_REQUEST_GAP_MS + jitter) - now
            if (wait > 0) delay(wait)
            lastRequestAt = System.currentTimeMillis()
        }
    }

    // ---------- 凭证 ----------

    fun seed(cookies: Map<String, String>) {
        synchronized(jarLock) {
            jar.clear()
            jar.putAll(cookies)
        }
        anonCookies = null
    }

    fun cookies(): Map<String, String> = synchronized(jarLock) { LinkedHashMap(jar) }

    fun isLoggedIn(): Boolean = !cookies()["SESSDATA"].isNullOrBlank()

    /** 当前登录用户的 mid（未登录时 0）。 */
    fun userId(): Long = cookies()["DedeUserID"].orEmpty().toLongOrNull() ?: 0L

    fun saveLogin(cookies: Map<String, String>) {
        synchronized(jarLock) {
            cookies.forEach { (k, v) -> if (k.isNotBlank() && v.isNotBlank()) jar[k] = v }
        }
    }

    /**
     * 作废当前匿名指纹并清空缓存：被风控（-412）拉黑后调用，
     * 让下一次 [cookieHeader] 重新去换一套新指纹，而不是继续带"烧掉"的旧值。
     */
    private fun invalidateFingerprint() {
        anonCookies = null
        anonCachedAt = 0L
        synchronized(jarLock) { jar.keys.removeAll(FINGERPRINT_KEYS) }
    }

    private fun mergeSetCookies(headers: List<String>) {
        if (headers.isEmpty()) return
        synchronized(jarLock) {
            headers.forEach { header ->
                val pair = header.split(';').firstOrNull().orEmpty()
                val idx = pair.indexOf('=')
                if (idx <= 0) return@forEach
                val name = pair.substring(0, idx).trim()
                val value = pair.substring(idx + 1).trim()
                if (name.isBlank()) return@forEach
                val expired = value.isBlank() || header.split(';').any {
                    it.trim().equals("Max-Age=0", ignoreCase = true)
                }
                if (expired) jar.remove(name) else jar[name] = value
            }
        }
    }

    // ---------- 请求 ----------

    /**
     * 组装 Cookie 头。
     *
     * `buvid3` 是 B 站风控的设备指纹：空间投稿（`x/space/wbi/arc/search`）等接口缺它就判成
     * 异常客户端、返回 -403。登录态只存了 SESSDATA/bili_jct/DedeUserID，指纹接口的 buvid3
     * 在 JSON body 里返回、不进 jar，所以**登录用户反而常年缺 buvid3**。这里只要 buvid3 缺失
     * 就换一次匿名指纹补齐，登录 cookie 优先级更高，不会被匿名值覆盖。
     */
    private suspend fun cookieHeader(): String {
        val stored = cookies()
        if (!stored["buvid3"].isNullOrBlank()) {
            return stored.entries.joinToString("; ") { "${it.key}=${it.value}" }
        }
        val now = System.currentTimeMillis()
        val cached = anonCookies
        val anon = if (cached != null && now - anonCachedAt < ANON_CACHE_MS) {
            cached
        } else {
            fetchAnonCookies().also {
                anonCookies = it
                anonCachedAt = now
            }
        }
        // 匿名指纹在前、登录态在后：同名 key 以登录值为准
        return (anon + stored).entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    /**
     * 真实浏览器首跳：GET B 站首页，从 `Set-Cookie` 里拿 `buvid3` / `b_lsid` / `_uuid` 等。
     *
     * 这是第三方客户端与"直接调指纹 SPI 接口"的核心差别：真实用户打开 B 站时浏览器
     * 第一个请求就是首页，服务端据此下发一整套互相咬合的指纹 cookie。匿名 cookie
     * 过期极快（yt-dlp #17605），所以每次都重新首跳拿最新的，而不是复用旧值。
     */
    private suspend fun fetchHomeCookies() {
        runCatching {
            http.newCall(
                Request.Builder()
                    .url(HOME_URL.toHttpUrl())
                    .header("User-Agent", WEB_UA)
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .header("Accept-Language", "zh-CN,zh-Hans;q=0.9")
                    .get()
                    .build(),
            ).execute().use { response ->
                mergeSetCookies(response.headers("Set-Cookie"))
                // 只需要 Set-Cookie，body 读一点就够（不读完也得让连接收尾）
                response.body?.byteStream()?.readBytesLimited(64L * 1024L)
            }
        }.onFailure {
            NPLogger.w(TAG, "首页首跳取 cookie 失败（忽略，后续用 SPI 兜底）：${it.message}")
        }
    }

    /**
     * 取一套匿名设备指纹：先首页首跳拿 `Set-Cookie`，再用指纹 SPI 接口补齐
     * `buvid4` / `buvid_fp` 这些首页不给的字段。两步都失败时返回空表。
     */
    private suspend fun fetchAnonCookies(): Map<String, String> {
        fetchHomeCookies()

        val text = http.newCall(
            Request.Builder()
                .url(FINGERPRINT_URL.toHttpUrl())
                // 与首页首跳、以及所有 API 调用统一用桌面 WEB_UA：
                // 指纹 cookie（b_lsid/_uuid/buvid3）必须来自同一个 UA 的会话，
                // 混用桌面/手机 UA 会让这套值互相咬不上，反而像脚本。
                .header("User-Agent", WEB_UA)
                .header("Referer", REFERER)
                .get()
                .build(),
        ).execute().use { response ->
            mergeSetCookies(response.headers("Set-Cookie"))
            String(response.body?.byteStream()?.readBytesLimited(MAX_RESPONSE_BYTES) ?: ByteArray(0))
        }
        val data = runCatching { JSONObject(text) }.getOrNull()?.optJSONObject("data") ?: JSONObject()
        val map = linkedMapOf<String, String>()
        fun put(key: String, vararg names: String) {
            names.forEach { name ->
                val value = data.optString(name)
                if (value.isNotBlank()) {
                    map[key] = value
                    return
                }
            }
        }
        put("buvid3", "b_3", "buvid3")
        put("buvid4", "b_4", "buvid4")
        put("buvid_fp", "buvid_fp")
        put("buvid_fp_plain", "buvid_fp_plain")
        put("b_lsid", "b_lsid")

        // SPI body 的字段（buvid3/buvid4/buvid_fp…）是当前会话的权威值，直接覆盖 jar 里
        // 首页首跳可能给的同名 cookie；首页独有的（b_lsid/_uuid/uuid_tt_10）已被
        // mergeSetCookies 并入 jar，这里不动它们。
        if (map.isNotEmpty()) {
            synchronized(jarLock) {
                map.forEach { (k, v) -> if (v.isNotBlank()) jar[k] = v }
            }
        }
        // 返回值与 jar 里的指纹保持一致，cookieHeader 拼接时才不会出现两套值
        return cookies().filterKeys { it in FINGERPRINT_KEYS }
    }

    private suspend fun executeJson(
        url: HttpUrl,
        headers: Map<String, String> = emptyMap(),
        userAgent: String = WEB_UA,
        referer: String = REFERER,
    ): JSONObject {
        var attempt = 0
        while (true) {
            val builder = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .header("Referer", referer)
                .header("Accept", "application/json, text/plain, */*")
                .header("Accept-Language", "zh-CN,zh-Hans;q=0.9")
            cookieHeader().takeIf { it.isNotBlank() }?.let { builder.header("Cookie", it) }
            headers.forEach { (k, v) -> builder.header(k, v) }

            throttle()

            val (text, httpCode) = http.newCall(builder.get().build()).execute().use { response ->
                mergeSetCookies(response.headers("Set-Cookie"))
                val bytes = response.body?.byteStream()?.readBytesLimited(MAX_RESPONSE_BYTES) ?: ByteArray(0)
                String(bytes, Charsets.UTF_8) to response.code
            }

            // 风控拉黑（-412）：作废当前指纹，稍等后换新指纹重试一次
            if (isBanned(httpCode, text)) {
                if (attempt == 0) {
                    attempt++
                    NPLogger.w(TAG, "请求被风控(-412)，刷新指纹后重试：${url.encodedPath}")
                    invalidateFingerprint()
                    delay(BAN_RETRY_DELAY_MS)
                    continue
                }
                throw BiliException(AppLocale.string(R.string.net_risk_blocked_request), isBan = true)
            }

            if (httpCode !in 200..299) {
                throw BiliException("HTTP $httpCode: ${text.take(200)}")
            }
            if (text.isBlank()) throw BiliException(AppLocale.string(R.string.net_bili_empty_response))
            return runCatching { JSONObject(text) }
                .getOrElse { throw BiliException(AppLocale.string(R.string.net_bili_invalid_json)) }
        }
    }

    /** 是否被风控拉黑：HTTP 412，或响应体 code 为 -412（message 含 request was banned）。 */
    private fun isBanned(httpCode: Int, text: String): Boolean {
        if (httpCode == 412) return true
        val trimmed = text.trim()
        if (!trimmed.startsWith("{")) return false
        val code = runCatching { JSONObject(trimmed).optInt("code", 0) }.getOrDefault(0)
        return code == -412
    }

    private suspend fun getJson(url: String, params: Map<String, String>): JSONObject {
        val builder = url.toHttpUrl().newBuilder()
        params.forEach { (k, v) -> builder.addQueryParameter(k, v) }
        return executeJson(builder.build())
    }

    private suspend fun getJsonWbi(url: String, params: Map<String, String>): JSONObject {
        val signed = BiliWbi.sign(params, mixinKey())
        return getJson(url, signed)
    }

    /**
     * App 端接口请求：`app.bilibili.com` 不吃网页那套 Wbi 风控，改用 `appkey` + `ts` + `sign`。
     *
     * 网页的 `x/space/wbi/arc/search` 对未登录 / 第三方客户端常年回 -352 风控，
     * 空间投稿列表因此整页空掉；App 端接口匿名就能正常翻页，所以这类接口走这里。
     */
    private suspend fun getJsonApp(
        url: String,
        params: Map<String, String>,
        extraHeaders: Map<String, String> = emptyMap(),
    ): JSONObject {
        val query = appQuery(appSign(params).toSortedMap())
        return executeJson(
            "$url?$query".toHttpUrl(),
            headers = buildMap {
                put("bili-http-engine", "cronet")
                putAll(extraHeaders)
            },
            userAgent = APP_UA,
            referer = "",
        )
    }

    /**
     * App 端加签：`sign` = MD5(按 key 升序的 `k=v` 串 + appsec)。
     * 与 PiliPlus 的 AppSign 对齐：空值只写 key 不写 `=`，键与值都按百分号编码。
     */
    private fun appSign(params: Map<String, String>): Map<String, String> {
        val signed = LinkedHashMap(params)
        signed["appkey"] = APP_KEY
        signed["ts"] = (System.currentTimeMillis() / 1000L).toString()
        signed["sign"] = BiliWbi.md5(appQuery(signed.toSortedMap()) + APP_SEC)
        return signed
    }

    /** 自己拼 query：值统一百分号编码，顺序由调用方给的 Map 决定（签名要求 key 升序）。 */
    private fun appQuery(params: Map<String, String>): String =
        params.entries.joinToString("&") { (k, v) ->
            if (v.isEmpty()) appEncode(k) else "${appEncode(k)}=${appEncode(v)}"
        }

    private fun appEncode(value: String): String =
        java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    /**
     * 发起 POST 表单请求（B 站写操作统一用这个）。
     *
     * 写操作要求带 csrf（= bili_jct cookie）且 form 里也要传同名字段；
     * 部分接口还要求 Wbi 加签，这里一律按 Wbi 组装（多加签名无副作用）。
     */
    private suspend fun postForm(url: String, params: Map<String, String>): JSONObject {
        var attempt = 0
        while (true) {
            val csrf = cookies()["bili_jct"].orEmpty()
            val signed = if (csrf.isBlank()) {
                params
            } else {
                BiliWbi.sign(params + ("csrf" to csrf), mixinKey())
            }
            val builder = Request.Builder()
                .url(url.toHttpUrl())
                .header("User-Agent", WEB_UA)
                .header("Referer", REFERER)
                .header("Accept", "application/json, text/plain, */*")
                .header("Accept-Language", "zh-CN,zh-Hans;q=0.9")
            cookieHeader().takeIf { it.isNotBlank() }?.let { builder.header("Cookie", it) }

            val form = FormBody.Builder()
            signed.forEach { (k, v) -> form.add(k, v) }
            if (csrf.isBlank()) form.add("csrf", "")

            throttle()

            val (text, httpCode) = http.newCall(builder.post(form.build()).build()).execute().use { response ->
                mergeSetCookies(response.headers("Set-Cookie"))
                val bytes = response.body?.byteStream()?.readBytesLimited(MAX_RESPONSE_BYTES) ?: ByteArray(0)
                String(bytes, Charsets.UTF_8) to response.code
            }

            if (isBanned(httpCode, text)) {
                if (attempt == 0) {
                    attempt++
                    NPLogger.w(TAG, "写操作被风控(-412)，刷新指纹后重试：${url.toHttpUrl().encodedPath}")
                    invalidateFingerprint()
                    delay(BAN_RETRY_DELAY_MS)
                    continue
                }
                throw BiliException(AppLocale.string(R.string.net_risk_blocked_action), isBan = true)
            }

            if (httpCode !in 200..299) {
                throw BiliException("HTTP $httpCode: ${text.take(200)}")
            }
            if (text.isBlank()) throw BiliException(AppLocale.string(R.string.net_bili_empty_response))
            return runCatching { JSONObject(text) }
                .getOrElse { throw BiliException(AppLocale.string(R.string.net_bili_invalid_json)) }
        }
    }

    private fun JSONObject.requireData(endpoint: String): JSONObject {
        val code = optInt("code", -1)
        if (code != 0) {
            val message = optString("message").ifBlank { optString("msg") }
            throw BiliException(AppLocale.string(R.string.net_bili_endpoint_failed, endpoint, code, message))
        }
        return optJSONObject("data") ?: JSONObject()
    }

    // ---------- Wbi mixinKey ----------

    private suspend fun mixinKey(): String {
        val now = System.currentTimeMillis()
        cachedMixinKey?.let { if (now - mixinCachedAt < WBI_CACHE_MS) return it }
        return mixinLock.withLock {
            val again = System.currentTimeMillis()
            cachedMixinKey?.let { if (again - mixinCachedAt < WBI_CACHE_MS) return it }
            val key = runCatching { fetchMixinKeyFromNav() }
                .getOrElse { error ->
                    NPLogger.w(TAG, "nav 取 mixinKey 失败，回退 WebTicket：${error.message}")
                    fetchMixinKeyFromTicket()
                }
            cachedMixinKey = key
            mixinCachedAt = again
            key
        }
    }

    private suspend fun fetchMixinKeyFromNav(): String {
        val json = executeJson(NAV_URL.toHttpUrl())
        val wbi = json.optJSONObject("data")?.optJSONObject("wbi_img") ?: JSONObject()
        val key = BiliWbi.mixinKeyFrom(imgUrl = wbi.optString("img_url"), subUrl = wbi.optString("sub_url"))
        if (key.isBlank()) throw BiliException(AppLocale.string(R.string.net_bili_nav_missing_wbi))
        return key
    }

    private suspend fun fetchMixinKeyFromTicket(): String {
        val ts = System.currentTimeMillis() / 1000L
        val builder = WEB_TICKET_URL.toHttpUrl().newBuilder()
            .addQueryParameter("key_id", "ec02")
            .addQueryParameter("hexsign", BiliWbi.hmacSha256Hex("XgwSnGZ1p", "ts$ts"))
            .addQueryParameter("context[ts]", ts.toString())
        cookies()["bili_jct"]?.takeIf { it.isNotBlank() }
            ?.let { builder.addQueryParameter("csrf", it) }

        val builderReq = Request.Builder()
            .url(builder.build())
            .header("User-Agent", WEB_TICKET_UA)
            .header("Referer", REFERER)
            .get()
        http.newCall(builderReq.build()).execute().use { response ->
            mergeSetCookies(response.headers("Set-Cookie"))
            val text = String(response.body?.byteStream()?.readBytesLimited(MAX_RESPONSE_BYTES) ?: ByteArray(0))
            val nav = JSONObject(text).optJSONObject("data")?.optJSONObject("nav") ?: JSONObject()
            val key = BiliWbi.mixinKeyFrom(imgUrl = nav.optString("img"), subUrl = nav.optString("sub"))
            if (key.isBlank()) throw BiliException(AppLocale.string(R.string.net_bili_webticket_missing_nav))
            return key
        }
    }

    // ---------- 登录态 ----------

    /** 当前账号的昵称与头像（`nav` 接口顺带返回，未登录返回 null）。 */
    suspend fun userProfile(): BiliProfile? = withContext(Dispatchers.IO) {
        if (!isLoggedIn()) return@withContext null
        runCatching {
            val data = executeJson(NAV_URL.toHttpUrl()).optJSONObject("data")
                ?: return@runCatching null
            if (!data.optBoolean("isLogin", false)) return@runCatching null
            BiliProfile(
                name = data.optString("uname"),
                avatar = httpsUrl(data.optString("face")),
                mid = data.optLong("mid"),
            )
        }.getOrElse {
            NPLogger.w(TAG, "获取用户信息失败：${it.message}")
            null
        }
    }

    suspend fun qrGenerate(): BiliQrSession = withContext(Dispatchers.IO) {
        val data = executeJson(QR_GENERATE_URL.toHttpUrl(), referer = QR_REFERER).requireData("qrcode/generate")
        val key = data.optString("qrcode_key").trim()
        val url = data.optString("url").trim()
        if (key.isBlank() || url.isBlank()) throw BiliException(AppLocale.string(R.string.net_bili_qr_missing))
        BiliQrSession(key, url)
    }

    /**
     * 轮询扫码状态。data.code：0 成功、86101 未扫码、86090 已扫码待确认、86038 已过期。
     * 成功后 Set-Cookie 里的 SESSDATA 等已并入本地。
     */
    suspend fun qrPoll(key: String): BiliQrCheck = withContext(Dispatchers.IO) {
        val url = QR_POLL_URL.toHttpUrl().newBuilder().addQueryParameter("qrcode_key", key).build()
        val json = executeJson(url, referer = QR_REFERER)
        val data = json.optJSONObject("data") ?: JSONObject()
        val code = data.optInt("code", json.optInt("code", -1))
        BiliQrCheck(
            code = code,
            message = data.optString("message").ifBlank { json.optString("message") },
            cookies = if (code == 0) cookies() else emptyMap(),
        )
    }

    // ---------- 视频 ----------

    suspend fun videoPages(bvid: String): List<BiliVideoPage> = withContext(Dispatchers.IO) {
        val arr = getJson(PAGELIST_URL, mapOf("bvid" to bvid)).optJSONArray("data") ?: JSONArray()
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            BiliVideoPage(
                cid = o.optLong("cid"),
                page = o.optInt("page"),
                part = o.optString("part"),
                durationSec = o.optInt("duration"),
            )
        }
    }

    suspend fun videoInfo(bvid: String): BiliVideoInfo = withContext(Dispatchers.IO) {
        val data = getJsonWbi(VIEW_URL, mapOf("bvid" to bvid)).requireData("view")
        val owner = data.optJSONObject("owner") ?: JSONObject()
        BiliVideoInfo(
            bvid = data.optString("bvid", bvid),
            aid = data.optLong("aid"),
            title = data.optString("title"),
            cover = httpsUrl(data.optString("pic")),
            durationSec = data.optInt("duration"),
            ownerName = owner.optString("name"),
            ownerMid = owner.optLong("mid"),
            dynamicId = data.optLong("dynamic"),
        )
    }

    // ---------- CC 字幕 ----------

    /** 是否带 B 站登录态：CC 字幕列表只有登录后才会下发。 */
    fun hasLoginSession(): Boolean = isLoggedIn()

    /**
     * 读取视频分 P 的 CC 字幕轨道（`x/player/wbi/v2` 的 data.subtitle）。
     *
     * 移植自 NeriPlayer：从旧版 `player/v2` 换成 WBI 版本，未登录时返回空数组。
     */
    suspend fun getPlayerSubtitlePayload(aid: Long, cid: Long): JSONObject = withContext(Dispatchers.IO) {
        require(aid > 0L) { "aid must be positive" }
        require(cid > 0L) { "cid must be positive" }
        val response = getJsonWbi(
            PLAYER_WBI_V2_URL,
            mapOf("aid" to aid.toString(), "cid" to cid.toString()),
        )
        val code = response.optInt("code", 0)
        if (code != 0) {
            throw BiliException("CC 字幕列表失败 code=$code ${response.optString("message")}")
        }
        response.optJSONObject("data")?.optJSONObject("subtitle") ?: JSONObject()
    }

    /**
     * 下载 CC 字幕文件并返回原始 JSON。
     *
     * 字幕地址来自服务端响应，只允许 B 站 CDN 域名，避免把登录 Cookie 带到第三方主机；
     * 人工上传的字幕按视频页判断防盗链，所以由调用方传入当前视频页作为 Referer。
     */
    suspend fun getSubtitlePayload(url: String, referer: String? = null): JSONObject = withContext(Dispatchers.IO) {
        val normalized = normalizeBiliSubtitleUrl(url)
        if (normalized.isEmpty()) return@withContext JSONObject()
        val httpUrl = normalized.toHttpUrlOrNull()
            ?: throw BiliException("invalid subtitle url: $normalized")
        require(isTrustedSubtitleHost(httpUrl.host)) {
            "untrusted subtitle host: ${httpUrl.host}"
        }
        JSONObject(fetchSubtitleText(httpUrl, referer))
    }

    private fun normalizeBiliSubtitleUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        return when {
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("http://", ignoreCase = true) -> "https://${trimmed.substring(7)}"
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            else -> "https://$trimmed"
        }
    }

    private fun isTrustedSubtitleHost(host: String): Boolean {
        val normalized = host.lowercase()
        return normalized == "hdslb.com" || normalized.endsWith(".hdslb.com") ||
            normalized == "bilibili.com" || normalized.endsWith(".bilibili.com")
    }

    private suspend fun fetchSubtitleText(url: HttpUrl, referer: String?): String = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", WEB_UA)
            .header("Referer", referer?.takeIf { it.isNotBlank() } ?: REFERER)
            .header("Accept", "*/*")
        cookieHeader().takeIf { it.isNotBlank() }?.let { builder.header("Cookie", it) }
        throttle()
        http.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) throw BiliException("字幕 HTTP ${response.code}")
            response.body?.string().orEmpty()
        }
    }

    suspend fun searchVideos(
        keyword: String,
        page: Int,
        pageSize: Int = 30,
        mid: Long? = null,
    ): Pair<List<BiliFavItem>, Boolean> =
        withContext(Dispatchers.IO) {
            val params = mutableMapOf(
                "search_type" to "video",
                "keyword" to keyword,
                "order" to "totalrank",
                "duration" to "0",
                "tids" to "0",
                "page" to page.toString(),
            )
            if (mid != null && mid > 0L) params["mid"] = mid.toString()
            val data = getJsonWbi(SEARCH_TYPE_URL, params)
                .requireData("search/type")
            val arr = data.optJSONArray("result") ?: JSONArray()
            val items = (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                if (o.optString("type") != "video") return@mapNotNull null
                val bvid = o.optString("bvid").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                BiliFavItem(
                    type = 2,
                    id = o.optLong("aid"),
                    bvid = bvid,
                    title = stripHtml(o.optString("title")),
                    cover = httpsUrl(o.optString("pic")),
                    durationSec = parseDuration(o.optString("duration")),
                    upperName = o.optString("author"),
                    upperMid = o.optLong("mid"),
                    playCount = o.optLong("play", o.optLong("view", 0L)),
                    publishTimeText = o.optString("pubdate_text"),
                    pubTs = o.optLong("pubdate", 0L),
                    danmakuCount = o.optLong("video_review", 0L),
                )
            }
            val numPages = data.optInt("numPages", 1)
            items to (page < numPages)
        }

    /**
     * UP 主空间投稿（App 端 `x/v2/space/archive/cursor`）。
     *
     * 不走网页的 `x/space/wbi/arc/search`：那个接口对未登录 / 第三方客户端常年回
     * -352 风控，投稿列表会整页空掉。App 端接口匿名可用，翻页靠 [cursor]：
     * 传上一页最后一条的 aid（条目里的 `param`），首页传空串。
     * 返回的条目复用 [BiliFavItem]，`upper*` 一律填这位 UP 主自己。
     */
    suspend fun upVideos(
        mid: Long,
        cursor: String = "",
        pageSize: Int = 20,
        order: String = "pubdate",
        next: Int = 0,
        keyword: String = "",
        page: Int? = null,
        path: String = SPACE_ARCHIVE_CURSOR_URL,
    ): BiliUpPage =
        withContext(Dispatchers.IO) {
            val params = mutableMapOf(
                "vmid" to mid.toString(),
                "ps" to pageSize.toString(),
                "qn" to "80",
                "order" to order,
                "sort" to "desc",
                "mobi_app" to "android",
                "platform" to "android",
                "channel" to "master",
                "build" to APP_BUILD,
                "version" to APP_VERSION,
                "c_locale" to "zh_CN",
                "s_locale" to "zh_CN",
                "statistics" to APP_STATISTICS,
            )
            if (cursor.isNotBlank()) params["aid"] = cursor
            if (next > 0) params["next"] = next.toString()
            if (keyword.isNotBlank()) params["keyword"] = keyword
            if (page != null) params["pn"] = page.toString()
            val data = getJsonApp(path, params)
                .requireData("space/archive/cursor")

            val arr = data.optJSONArray("item") ?: JSONArray()
            val items = (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val bvid = o.optString("bvid").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val stat = o.optJSONObject("stat")
                BiliFavItem(
                    type = 2,
                    id = o.optLong("param", o.optLong("aid")),
                    bvid = bvid,
                    title = o.optString("title"),
                    cover = httpsUrl(o.optString("cover")),
                    durationSec = o.optInt("duration").coerceAtLeast(0),
                    upperName = o.optString("author"),
                    upperMid = mid,
                    playCount = o.optLong("play", stat?.optLong("view", 0L) ?: 0L),
                    publishTimeText = o.optString("publish_time_text"),
                    pubTs = o.optLong("ctime", o.optLong("pubdate", o.optLong("pubtime", 0L))),
                    danmakuCount = if (!o.isNull("danmaku") && o.has("danmaku")) {
                        o.optLong("danmaku")
                    } else {
                        stat?.optLong("danmaku", o.optLong("video_review", 0L)) ?: o.optLong("video_review", 0L)
                    },
                    firstCid = o.optLong("first_cid", 0L),
                    badgeText = o.optJSONArray("badges")?.optJSONObject(0)?.optString("text").orEmpty(),
                )
            }
            val nextCursor = items.lastOrNull()?.id?.takeIf { it > 0L }?.toString().orEmpty()
            val nextOffset = data.optInt("next", 0)
            BiliUpPage(
                items = items,
                hasMore = (data.optBoolean("has_next", false) || nextOffset != 0) && items.isNotEmpty(),
                nextCursor = nextCursor,
                nextOffset = nextOffset,
                totalCount = data.optInt("count", 0),
            )
        }

    suspend fun upChargingVideos(mid: Long, page: Int, order: String = "pubdate"): BiliUpPage {
        return upVideos(
            mid = mid,
            pageSize = 20,
            order = order,
            page = page,
            path = "https://app.bilibili.com/x/v2/space/archive/charging",
        )
    }

    suspend fun upSpace(mid: Long): BiliSpaceInfo = withContext(Dispatchers.IO) {
        val data = getJsonApp(
            SPACE_URL,
            mapOf(
                "build" to APP_BUILD,
                "version" to APP_VERSION,
                "c_locale" to "zh_CN",
                "channel" to "master",
                "mobi_app" to "android",
                "platform" to "android",
                "s_locale" to "zh_CN",
                "statistics" to APP_STATISTICS,
                "vmid" to mid.toString(),
            ),
        ).requireData("space")
        parseSpaceInfo(mid, data)
    }

    private fun parseSpaceInfo(mid: Long, data: JSONObject): BiliSpaceInfo {
        val cardObj = data.optJSONObject("card") ?: throw BiliException("缺少 card")
        val baseCard = parseSpaceCard(mid, data)
        val vip = cardObj.optJSONObject("vip") ?: JSONObject()
        val vipType = vip.optInt("vipType", vip.optInt("type", 0))
        val vipStatus = vip.optInt("vipStatus", vip.optInt("status", if (vipType > 0) 1 else 0))
        val vipLabel = vip.optJSONObject("label")?.optString("text").orEmpty()
        val relationObj = cardObj.optJSONObject("relation")
        val relSpecial = data.optInt("relSpecial", 0)
        val relationRaw = data.optInt("relation", 0)
        val relation = when (relationRaw) {
            -1 -> 128
            -999 -> if (data.optInt("guest_relation", 0) == -1) -1 else 0
            else -> if (relationObj?.optInt("is_follow", 0) == 1) {
                if (relSpecial == 1) -10 else relationObj.optInt("status", 2)
            } else {
                relationRaw
            }
        }

        val tags = mutableListOf<BiliSpaceTag>()
        cardObj.optJSONArray("space_tag")?.let { arr ->
            for (i in 0 until arr.length()) {
                val t = arr.optJSONObject(i) ?: continue
                val title = t.optString("title").ifBlank { t.optString("text") }
                if (title.isNotBlank()) {
                    tags += BiliSpaceTag(
                        type = t.optString("type"),
                        title = title,
                        uri = t.optString("uri"),
                    )
                }
            }
        }
        val location = tags.firstOrNull { it.type == "location" }?.title
            ?.removePrefix("IP属地")
            ?.trim()
            .orEmpty()
            .ifBlank { baseCard.ipLocation }

        val images = data.optJSONObject("images")
        val liveObj = data.optJSONObject("live")
        val live = if (liveObj != null && liveObj.optLong("roomid", 0L) > 0L) {
            BiliSpaceLive(
                roomId = liveObj.optLong("roomid"),
                roomStatus = liveObj.optInt("roomStatus", liveObj.optInt("room_status", 1)),
                liveStatus = liveObj.optInt("liveStatus", liveObj.optInt("live_status", 0)),
                title = liveObj.optString("title"),
                cover = httpsUrl(liveObj.optString("cover")),
                online = liveObj.optInt("online", 0),
            )
        } else {
            null
        }

        val tabs = mutableListOf<BiliSpaceTab>()
        data.optJSONArray("tab2")?.let { arr ->
            for (i in 0 until arr.length()) {
                val t = arr.optJSONObject(i) ?: continue
                val param = t.optString("param")
                if (param.isBlank()) continue
                val subItems = mutableListOf<BiliSpaceTabItem>()
                t.optJSONArray("items")?.let { ia ->
                    for (j in 0 until ia.length()) {
                        val it = ia.optJSONObject(j) ?: continue
                        subItems += BiliSpaceTabItem(
                            title = it.optString("title"),
                            param = it.optString("param"),
                            seasonId = it.optLong("season_id", 0L),
                            seriesId = it.optLong("series_id", 0L),
                        )
                    }
                }
                tabs += BiliSpaceTab(
                    title = t.optString("title"),
                    param = param,
                    items = subItems,
                )
            }
        }

        fun parseItemArray(container: JSONObject?): List<BiliFavItem> {
            val arr = container?.optJSONArray("item") ?: return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val bvid = o.optString("bvid").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val stat = o.optJSONObject("stat")
                BiliFavItem(
                    type = 2,
                    id = o.optLong("param", o.optLong("aid", o.optLong("id", 0L))),
                    bvid = bvid,
                    title = o.optString("title"),
                    cover = httpsUrl(o.optString("cover")),
                    durationSec = o.optInt("duration", 0).coerceAtLeast(0),
                    upperName = o.optString("author").ifBlank { baseCard.name },
                    upperMid = mid,
                    playCount = o.optLong("play", stat?.optLong("view", 0L) ?: 0L),
                    publishTimeText = o.optString("publish_time_text"),
                    pubTs = o.optLong("ctime", o.optLong("pubdate", 0L)),
                    danmakuCount = o.optLong("video_review", stat?.optLong("danmaku", 0L) ?: 0L),
                    firstCid = o.optLong("first_cid", 0L),
                    badgeText = o.optJSONArray("badges")?.optJSONObject(0)?.optString("text").orEmpty(),
                )
            }
        }

        val favArr = data.optJSONObject("favourite2")?.optJSONArray("item")
        val favFolders = mutableListOf<BiliFavFolder>()
        if (favArr != null) {
            for (i in 0 until favArr.length()) {
                val f = favArr.optJSONObject(i) ?: continue
                val mediaId = f.optLong("media_id", f.optLong("id", 0L))
                if (mediaId <= 0L) continue
                favFolders += BiliFavFolder(
                    mediaId = mediaId,
                    fid = f.optLong("fid", 0L),
                    mid = f.optLong("mid", mid),
                    title = f.optString("title"),
                    cover = httpsUrl(f.optString("cover")),
                    intro = f.optString("intro"),
                    count = f.optInt("count", f.optInt("media_count", 0)),
                    attr = f.optInt("attr", 0),
                )
            }
        }

        val elecList = data.optJSONObject("elec")?.optJSONArray("list")
        val chargeFaces = mutableListOf<String>()
        if (elecList != null) {
            for (i in 0 until minOf(elecList.length(), 3)) {
                val face = elecList.optJSONObject(i)?.optString("avatar")
                    ?: elecList.optJSONObject(i)?.optString("face") ?: ""
                if (face.isNotBlank()) chargeFaces += httpsUrl(face)
            }
        }

        val followUpper = cardObj.optJSONObject("followings_followed_upper")
        val followNames = mutableListOf<String>()
        val followFaces = mutableListOf<String>()
        var followTotal = 0
        followUpper?.optJSONArray("items")?.let { arr ->
            followTotal = arr.length()
            for (i in 0 until minOf(arr.length(), 3)) {
                val it = arr.optJSONObject(i) ?: continue
                followNames += it.optString("name")
                it.optString("face").takeIf { f -> f.isNotBlank() }?.let { f -> followFaces += httpsUrl(f) }
            }
        }

        val ugcCount = data.optJSONObject("ugc_season")?.optInt("count", 0) ?: 0
        val seriesCount = data.optJSONObject("series")?.optJSONArray("item")?.length() ?: 0
        val archiveObj = data.optJSONObject("archive")

        val prInfo = cardObj.optJSONObject("pr_info")
        return BiliSpaceInfo(
            card = baseCard.copy(
                ipLocation = location,
                chargingCount = data.optJSONObject("elec")?.optLong("total", baseCard.chargingCount)
                    ?: baseCard.chargingCount,
            ),
            pendant = httpsUrl(cardObj.optJSONObject("pendant")?.optString("image").orEmpty()),
            vipStatus = vipStatus,
            vipType = vipType,
            vipLabel = vipLabel,
            silence = cardObj.optInt("silence", 0),
            relation = relation,
            topImage = httpsUrl(images?.optString("imgUrl").orEmpty()),
            nightTopImage = httpsUrl(images?.optString("night_imgurl").orEmpty()),
            live = live,
            spaceTags = tags,
            chargeFaces = chargeFaces,
            followUpNames = followNames,
            followUpFaces = followFaces,
            followUpTotal = followTotal,
            prInfoContent = prInfo?.optString("content").orEmpty(),
            prInfoUrl = prInfo?.optString("url").orEmpty(),
            prInfoIcon = httpsUrl(prInfo?.optString("icon").orEmpty()),
            prInfoBg = prInfo?.optString("bg_color", "#E7E7E7") ?: "#E7E7E7",
            prInfoBgNight = prInfo?.optString("bg_color_night", "#2A2A2A") ?: "#2A2A2A",
            prInfoText = prInfo?.optString("text_color", "#666666") ?: "#666666",
            prInfoTextNight = prInfo?.optString("text_color_night", "#A0A0A0") ?: "#A0A0A0",
            tabs = tabs,
            defaultTab = data.optString("default_tab"),
            hasSeasonOrSeries = ugcCount > 0 || seriesCount > 0,
            homeArchivesCount = archiveObj?.optInt("count", 0) ?: 0,
            homeArchives = parseItemArray(archiveObj),
            homeFavFolders = favFolders,
        )
    }

    // ---------- UP 主资料卡 ----------

    /**
     * UP 主资料卡：关注 / 粉丝来自 `x/relation/stat`，获赞与大会员来自 `x/web-interface/card`。
     * 两个接口都不强制 Wbi；风控或未登录时由 [requireData] 抛错，调用方兜底。
     * ipLocation 只有 card 接口在部分账号上会给，拿不到时为空串。
     */
    suspend fun upCard(mid: Long): BiliUpCard = withContext(Dispatchers.IO) {
        // PiliPlus 走 `app /x/v2/space`，一次拿到认证、充电人数、大航海、投稿数等主页资料。
        runCatching {
            parseSpaceCard(
                mid,
                getJsonApp(
                    SPACE_URL,
                    mapOf(
                        "build" to APP_BUILD,
                        "version" to APP_VERSION,
                        "c_locale" to "zh_CN",
                        "channel" to "master",
                        "mobi_app" to "android",
                        "platform" to "android",
                        "s_locale" to "zh_CN",
                        "statistics" to APP_STATISTICS,
                        "vmid" to mid.toString(),
                    ),
                ).requireData("space"),
            )
        }.getOrElse { error ->
            NPLogger.w(TAG, "space 主页接口失败，回退 web 卡片：${error.message}")
            legacyUpCard(mid)
        }
    }

    /** 解析 `/x/v2/space` 的 `data`。 */
    private fun parseSpaceCard(mid: Long, data: JSONObject): BiliUpCard {
        val card = data.optJSONObject("card") ?: throw BiliException("缺少 card")
        val cardName = card.optString("name").ifBlank { card.optString("uname") }
        val official = card.optJSONObject("official_verify")
        val officialType = official?.optInt("type", -1) ?: -1
        val officialDesc = official?.optString("desc").orEmpty()
        val officialTitle = official?.optString("splice_title").orEmpty()
            .ifBlank { official?.optString("title").orEmpty() }
        val vip = card.optJSONObject("vip") ?: JSONObject()
        val level = card.optJSONObject("level_info")?.optInt("current_level", 0) ?: 0
        val likes = card.optJSONObject("likes")?.optLong("like_num", 0L)
            ?: card.optLong("like_num", card.optLong("likes", 0L))
        val elec = data.optJSONObject("elec")
        val guard = data.optJSONObject("guard")
        val guardCount = Regex("(\\d+)")
            .find(guard?.optString("desc").orEmpty())?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        val location = card.optJSONArray("space_tag")?.let { arr ->
            (0 until arr.length()).firstNotNullOfOrNull { i ->
                val tag = arr.optJSONObject(i) ?: return@firstNotNullOfOrNull null
                if (tag.optString("type") == "location") tag.optString("text").takeIf { it.isNotBlank() } else null
            }
        }.orEmpty()
        return BiliUpCard(
            mid = mid,
            name = cardName,
            face = httpsUrl(card.optString("face")),
            sign = card.optString("sign"),
            following = card.optLong("attention", data.optLong("attention", 0L)),
            follower = card.optLong("fans", data.optLong("follower", 0L)),
            likeNum = likes,
            vip = vip.optInt("type", vip.optInt("vipType", 0)) > 0,
            ipLocation = location,
            level = level,
            officialType = officialType,
            officialDesc = officialDesc,
            officialTitle = officialTitle,
            chargingCount = elec?.optLong("total", elec.optLong("count", 0L)) ?: 0L,
            guardCount = guardCount,
            archiveCount = data.optJSONObject("archive")?.optInt("count", 0) ?: 0,
        )
    }

    /** 旧资料卡接口兜底：`x/relation/stat` + `x/web-interface/card`。 */
    private suspend fun legacyUpCard(mid: Long): BiliUpCard {
        val stat = getJson(RELATION_STAT_URL, mapOf("vmid" to mid.toString()))
            .requireData("relation/stat")
        val cardData = getJson(CARD_URL, mapOf("mid" to mid.toString(), "photo" to "false"))
            .optJSONObject("data") ?: JSONObject()
        val card = cardData.optJSONObject("card") ?: JSONObject()
        val vip = cardData.optJSONObject("vip") ?: JSONObject()
        val name = card.optString("uname").ifBlank { card.optString("name") }
        val likeNum = cardData.optLong("like_num", cardData.optLong("likes", 0L))
        val vipType = vip.optInt("type", 0).takeIf { it > 0 }
            ?: card.optJSONObject("VipInfo")?.optInt("type", 0) ?: 0
        val official = card.optJSONObject("official_verify") ?: card.optJSONObject("Official")
        return BiliUpCard(
            mid = mid,
            name = name,
            face = httpsUrl(card.optString("face")),
            sign = card.optString("sign"),
            following = stat.optLong("following"),
            follower = stat.optLong("follower"),
            likeNum = likeNum,
            vip = vipType > 0,
            ipLocation = cardData.optString("ip_location").ifBlank { card.optString("ip_location") },
            level = card.optJSONObject("level_info")?.optInt("current_level", 0)
                ?: cardData.optJSONObject("level_info")?.optInt("current_level", 0) ?: 0,
            officialType = official?.optInt("type", -1) ?: -1,
            officialDesc = official?.optString("desc").orEmpty(),
            officialTitle = official?.optString("title").orEmpty(),
        )
    }

    // ---------- UP 主合集 / 系列 ----------

    /**
     * UP 主合集与系列列表（`seasons_series_list`，Wbi 签名）。
     * 返回里把 seasons 与 series 合并，`isSeries` 区分；暂时没有“合集”入口的旧页面可直接不用。
     */
    suspend fun upContents(mid: Long, page: Int = 1, pageSize: Int = 20): BiliUpContentPage =
        withContext(Dispatchers.IO) {
            val root = getJsonWbi(
                UP_CONTENTS_URL,
                mapOf(
                    "mid" to mid.toString(),
                    "page_num" to page.toString(),
                    "page_size" to pageSize.toString(),
                ),
            )
            val data = root.optJSONObject("data") ?: JSONObject()
            val lists = data.optJSONObject("items_lists") ?: JSONObject()
            val pageObj = lists.optJSONObject("page") ?: JSONObject()
            val total = pageObj.optInt("total", 0)
            val items = ArrayList<BiliUpCollection>()
            val seasons = lists.optJSONArray("seasons_list")
            if (seasons != null) {
                for (i in 0 until seasons.length()) {
                    val meta = seasons.optJSONObject(i)?.optJSONObject("meta") ?: continue
                    val id = meta.optLong("season_id")
                    val title = meta.optString("name").ifBlank { meta.optString("title") }
                    if (id <= 0L || title.isBlank()) continue
                    items += BiliUpCollection(
                        id = id,
                        mid = meta.optLong("mid", mid).takeIf { it > 0L } ?: mid,
                        isSeries = false,
                        title = title,
                        cover = httpsUrl(meta.optString("cover")),
                        description = meta.optString("description"),
                        total = meta.optInt("total"),
                    )
                }
            }
            val series = lists.optJSONArray("series_list")
            if (series != null) {
                for (i in 0 until series.length()) {
                    val meta = series.optJSONObject(i)?.optJSONObject("meta") ?: continue
                    val id = meta.optLong("series_id")
                    val title = meta.optString("name").ifBlank { meta.optString("title") }
                    if (id <= 0L || title.isBlank()) continue
                    items += BiliUpCollection(
                        id = id,
                        mid = meta.optLong("mid", mid).takeIf { it > 0L } ?: mid,
                        isSeries = true,
                        title = title,
                        cover = httpsUrl(meta.optString("cover")),
                        description = meta.optString("description"),
                        total = meta.optInt("total"),
                    )
                }
            }
            val p = pageObj.optInt("page_num", page).coerceAtLeast(1)
            val ps = pageObj.optInt("page_size", pageSize).coerceAtLeast(1)
            BiliUpContentPage(
                items = items.distinctBy { (if (it.isSeries) "s" else "c") + it.id },
                hasMore = p * ps < total,
            )
        }

    /** 某个合集 / 系列里的视频（单页 30 条，分页游标是页码）。 */
    suspend fun upCollectionVideos(
        mid: Long,
        collection: BiliUpCollection,
        page: Int = 1,
    ): BiliUpPage = withContext(Dispatchers.IO) {
        val pageSize = 30
        val root = if (collection.isSeries) {
            getJson(
                UP_SERIES_VIDEOS_URL,
                mapOf(
                    "mid" to mid.toString(),
                    "series_id" to collection.id.toString(),
                    "only_normal" to "true",
                    "sort" to "desc",
                    "pn" to page.toString(),
                    "ps" to pageSize.toString(),
                ),
            )
        } else {
            getJsonWbi(
                UP_COLLECTION_VIDEOS_URL,
                mapOf(
                    "mid" to mid.toString(),
                    "season_id" to collection.id.toString(),
                    "sort_reverse" to "false",
                    "page_num" to page.toString(),
                    "page_size" to pageSize.toString(),
                    "web_location" to "333.999",
                ),
            )
        }
        val data = root.optJSONObject("data") ?: JSONObject()
        val archives = data.optJSONArray("archives") ?: JSONArray()
        val items = ArrayList<BiliFavItem>(archives.length())
        for (i in 0 until archives.length()) {
            val a = archives.optJSONObject(i) ?: continue
            val bvid = a.optString("bvid")
            val title = stripHtml(a.optString("title"))
            val aid = a.optLong("aid")
            if (bvid.isBlank() || aid <= 0L || title.isBlank()) continue
            items += BiliFavItem(
                type = 2,
                id = aid,
                bvid = bvid,
                title = title,
                cover = httpsUrl(a.optString("pic")),
                durationSec = a.optInt("duration"),
                upperName = "",
                upperMid = mid,
                playCount = a.optLong("play", a.optJSONObject("stat")?.optLong("view", 0L) ?: 0L),
                publishTimeText = a.optString("publish_time_text"),
                pubTs = a.optLong("ctime", a.optLong("pubdate", a.optLong("pubtime", 0L))),
            )
        }
        val pageObj = data.optJSONObject("page") ?: JSONObject()
        val total = pageObj.optInt(
            "total",
            data.optJSONObject("meta")?.optInt("total", items.size) ?: items.size,
        )
        BiliUpPage(
            items = items,
            hasMore = page * pageSize < total,
            nextCursor = (page + 1).toString(),
        )
    }

    // ---------- 动态流 ----------

    /**
     * 视频评论区一页（`x/v2/reply`，type=1 表示稿件）。
     * [root] > 0 时取该楼中楼的回复列表，否则取主楼。
     */
    suspend fun videoComments(
        aid: Long,
        page: Int = 1,
        pageSize: Int = 20,
        root: Long = 0L,
    ): Pair<List<Comment>, Boolean> = withContext(Dispatchers.IO) {
        val params = mutableMapOf(
            "type" to "1",
            "oid" to aid.toString(),
            "ps" to pageSize.toString(),
            "sort" to "0",
        )
        if (root > 0L) {
            params["root"] = root.toString()
            params["pn"] = page.toString()
        } else {
            params["pn"] = page.toString()
        }
        val data = getJson(REPLY_URL, params).requireData("reply")
        val arr = data.optJSONArray("replies")
            ?: data.optJSONArray("root_replies")
            ?: JSONArray()
        val items = (0 until arr.length()).mapNotNull { i -> parseReply(arr.optJSONObject(i)) }
        val pageInfo = data.optJSONObject("page") ?: JSONObject()
        val count = pageInfo.optInt("count", 0)
        val hasMore = if (root > 0L) {
            data.optBoolean("has_more", false)
        } else {
            page * pageSize < count
        }
        items to hasMore
    }

    /** 解析一条评论；`replies` 是楼中楼预览，只取前几条塞进 [Comment.reply]。 */
    private fun parseReply(o: JSONObject?): Comment? {
        val r = o ?: return null
        val member = r.optJSONObject("member") ?: JSONObject()
        val content = r.optJSONObject("content") ?: JSONObject()
        val rpid = r.optLong("rpid")
        if (rpid <= 0L) return null
        val sub = r.optJSONArray("replies") ?: JSONArray()
        val subPreview = (0 until sub.length()).mapNotNull { i ->
            val s = sub.optJSONObject(i) ?: return@mapNotNull null
            val sm = s.optJSONObject("member") ?: JSONObject()
            val sc = s.optJSONObject("content") ?: JSONObject()
            "${sm.optString("uname")}：${sc.optString("message")}"
        }.joinToString("；")
        val control = r.optJSONObject("reply_control") ?: JSONObject()
        val likeAction = r.optInt("like_action", r.optInt("action", 0))
        return Comment(
            id = rpid.toString(),
            user = member.optString("uname"),
            avatar = httpsUrl(member.optString("avatar")),
            userId = member.optString("mid"),
            content = content.optString("message"),
            time = control.optString("subs").ifBlank { formatEpochSeconds(r.optLong("ctime")) },
            likeCount = r.optInt("like"),
            isHot = r.optLong("like", 0L) >= 1000L,
            reply = subPreview,
            userLevel = member.optJSONObject("level_info")?.optInt("current_level", 0) ?: 0,
            liked = likeAction == 1,
            rootId = r.optString("root").takeIf { it.isNotBlank() && it != "0" }.orEmpty(),
            likeAction = likeAction,
            dislikeCount = r.optInt("hate", 0),
            replyCount = r.optInt("rcount", 0),
        )
    }

    /** 秒级时间戳 → 「MM-dd HH:mm」。跨年再带上年份，够评论区辨认先后。 */
    private fun formatEpochSeconds(seconds: Long): String {
        if (seconds <= 0L) return ""
        val fmt = java.text.SimpleDateFormat(
            if (System.currentTimeMillis() / 1000L - seconds > 365L * 24 * 3600) "yyyy-MM-dd HH:mm"
            else "MM-dd HH:mm",
            java.util.Locale.CHINA,
        )
        return runCatching { fmt.format(java.util.Date(seconds * 1000L)) }.getOrDefault("")
    }

    /**
     * 发表 / 回复评论（`x/v2/reply/add`）。
     * [root] 是楼中楼根评论 rpid，[parent] 是被回复的那条 rpid，直接发主楼时两者都传 0。
     */
    suspend fun sendReply(aid: Long, message: String, root: Long = 0L, parent: Long = 0L): Boolean =
        withContext(Dispatchers.IO) {
            val params = mutableMapOf(
                "type" to "1",
                "oid" to aid.toString(),
                "message" to message,
                "plat" to "1",
            )
            if (root > 0L) params["root"] = root.toString()
            if (parent > 0L) params["parent"] = parent.toString()
            val json = postForm(REPLY_ADD_URL, params)
            json.requireData("reply/add")
            true
        }

    /**
     * 评论点赞 / 点踩（`x/v2/reply/action`）。
     * [action]：1=点赞、0=取消赞、2=踩、-2=取消踩。
     */
    suspend fun replyAction(aid: Long, rpid: Long, action: Int): Boolean =
        withContext(Dispatchers.IO) {
            val json = postForm(
                REPLY_ACTION_URL,
                mapOf(
                    "type" to "1",
                    "oid" to aid.toString(),
                    "rpid" to rpid.toString(),
                    "action" to action.toString(),
                ),
            )
            json.requireData("reply/action")
            true
        }

    // ---------- 一键四连 ----------

    /** 稿件点赞 / 取消点赞（`like=1` 点赞，`like=2` 取消）。 */
    suspend fun archiveLike(aid: Long, like: Boolean = true): Boolean = withContext(Dispatchers.IO) {
        postForm(
            ARCHIVE_LIKE_URL,
            mapOf(
                "aid" to aid.toString(),
                "like" to if (like) "1" else "2",
                "eab_x" to "2",
                "ramval" to "0",
            ),
        ).requireData("archive/like")
        true
    }

    /** 当前账号对该稿件的点赞 / 投币 / 收藏状态（PiliPlus 的 videoRelation）。 */
    suspend fun videoRelation(aid: Long, bvid: String): BiliVideoRelation = withContext(Dispatchers.IO) {
        val data = getJson(
            VIDEO_RELATION_URL,
            buildMap {
                put("aid", aid.toString())
                if (bvid.isNotBlank()) put("bvid", bvid)
            },
        ).requireData("archive/relation")
        BiliVideoRelation(
            like = data.optBoolean("like", false),
            coin = data.optInt("coin", 0),
            favorite = data.optBoolean("favorite", false),
            dislike = data.optBoolean("dislike", false),
        )
    }

    /** 投币（`x/web-interface/coin/add`），[multiply] 只能是 1 或 2（1 币 / 2 币）。 */
    suspend fun coinAdd(aid: Long, multiply: Int = 1): Boolean = withContext(Dispatchers.IO) {
        val mult = multiply.coerceIn(1, 2)
        postForm(
            COIN_ADD_URL,
            mapOf(
                "aid" to aid.toString(),
                "multiply" to mult.toString(),
                "select_like" to "0",
                "cross_domain" to "true",
            ),
        ).requireData("coin/add")
        true
    }

    /**
     * 收藏 / 取消收藏到指定收藏夹（`x/v3/fav/resource/deal`）。
     * [addMediaIds] 加入，[delMediaIds] 移出；两者都可为空列表。
     */
    suspend fun favDeal(
        aid: Long,
        addMediaIds: List<Long> = emptyList(),
        delMediaIds: List<Long> = emptyList(),
    ): Boolean = withContext(Dispatchers.IO) {
        postForm(
            FAV_RESOURCE_DEAL_URL,
            mapOf(
                "rid" to aid.toString(),
                "type" to "2",
                "add_media_ids" to addMediaIds.joinToString(","),
                "del_media_ids" to delMediaIds.joinToString(","),
                "platform" to "web",
            ),
        ).requireData("fav/resource/deal")
        true
    }

    /**
     * 该稿件当前在哪些收藏夹里：给 `created/list-all` 带 rid/type 后，
     * 每个收藏夹会带 `fav_state`（1 = 已收藏）。
     */
    suspend fun favoriteFolderIds(upMid: Long, aid: Long): List<Long> =
        withContext(Dispatchers.IO) {
            val data = getJson(
                FAV_CREATED_LIST_ALL,
                mapOf(
                    "up_mid" to upMid.toString(),
                    "rid" to aid.toString(),
                    "type" to "2",
                    "web_location" to "333.1387",
                ),
            ).requireData("fav/created/list-all")
            val arr = data.optJSONArray("list") ?: return@withContext emptyList()
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                if (o.optInt("fav_state", 0) == 1) o.optLong("id").takeIf { it > 0L } else null
            }
        }

    /**
     * 取音频直链。[audioQualityId] > 0 时优先匹配该 DASH 音质（30216/30232/30280），
     * 匹配不到回退最高带宽；无 DASH 时回退 `durl` 的渐进式 MP4。
     */
    suspend fun audioUrl(bvid: String, cid: String, audioQualityId: Int = 0): String = withContext(Dispatchers.IO) {
        val resolvedCid = cid.ifBlank { videoPages(bvid).firstOrNull()?.cid?.toString().orEmpty() }
        if (resolvedCid.isBlank()) return@withContext ""
        val data = getJsonWbi(
            BASE_PLAY_URL,
            mapOf(
                "bvid" to bvid,
                "cid" to resolvedCid,
                "fnval" to ((1 shl 4) or DASH_DOLBY).toString(),
                "fnver" to "0",
                "fourk" to "0",
                "otype" to "json",
                "platform" to "pc",
            ),
        ).requireData("playurl")

        val dashAudio = data.optJSONObject("dash")?.optJSONArray("audio")
        val items = (0 until (dashAudio?.length() ?: 0))
            .mapNotNull { dashAudio?.optJSONObject(it) }
            .filter { it.optString("baseUrl", it.optString("base_url")).isNotBlank() }
        val best = items.firstOrNull { audioQualityId > 0 && it.optInt("id", 0) == audioQualityId }
            ?: items.maxByOrNull { it.optLong("bandwidth", 0L) }
        best?.let { return@withContext it.optString("baseUrl", it.optString("base_url")) }

        data.optJSONArray("durl")?.optJSONObject(0)?.optString("url").orEmpty()
    }

    /**
     * 取整条视频的画面 + 声音直链（应用内观看投稿用）。
     * 画面取 DASH 里 id 最高的一档（未登录一般给到 360P / 480P，属正常），
     * 声音取最高带宽；完全没有 DASH 时回退 durl 的整条 MP4（自带音轨）。
     * 拿不到（大会员专属画质、地区限制等）返回 null。
     */
    suspend fun videoStreams(
        bvid: String,
        cid: String,
        preferProgressive: Boolean = false,
    ): BiliVideoStreams? = withContext(Dispatchers.IO) {
        val resolvedCid = cid.ifBlank { videoPages(bvid).firstOrNull()?.cid?.toString().orEmpty() }
        if (resolvedCid.isBlank()) return@withContext null
        val data = getJsonWbi(
            BASE_PLAY_URL,
            mapOf(
                "bvid" to bvid,
                "cid" to resolvedCid,
                // fnval=1 只取 durl 渐进 MP4：音画一体、兼容性最高，作为 DASH 解码失败后的兜底。
                "fnval" to if (preferProgressive) "1" else ((1 shl 4) or DASH_DOLBY).toString(),
                "fnver" to "0",
                "fourk" to "0",
                "otype" to "json",
                "platform" to "pc",
            ),
        ).requireData("playurl")

        val dash = data.optJSONObject("dash")
        // 优先 H.264/AVC：部分手机硬解不了 B 站默认返回的 AV1/HEVC 轨，
        // 会表现为「有进度/有声音但视频黑屏」。AVC 不保证最高画质但兼容性最好。
        val videos = dash?.videoList("video").orEmpty()
        val avc = videos.filter { v ->
            v.optInt("codecid", 0) == 7 ||
                v.optString("codecs").startsWith("avc1", true) ||
                v.optString("codecs").startsWith("avc3", true)
        }
        val bestVideo = (avc.ifEmpty { videos })
            .filter { it.optInt("id", 0) <= 80 }
            .maxByOrNull { it.optLong("bandwidth", 0L) }
            ?: (avc.ifEmpty { videos }).minByOrNull { it.optInt("id", 0) }
        if (bestVideo != null) {
            val bestAudio = dash?.videoList("audio")?.maxByOrNull { it.optLong("bandwidth", 0L) }
            return@withContext BiliVideoStreams(
                videoUrl = bestVideo.baseUrl(),
                videoMime = bestVideo.optString("mimeType", bestVideo.optString("mime_type")),
                audioUrl = bestAudio?.baseUrl().orEmpty(),
            )
        }

        data.optJSONArray("durl")?.optJSONObject(0)?.optString("url")
            ?.takeIf { it.isNotBlank() }
            ?.let { BiliVideoStreams(videoUrl = it, videoMime = "video/mp4", audioUrl = "") }
    }

    private fun JSONObject.videoList(key: String): List<JSONObject> {
        val arr = optJSONArray(key) ?: return emptyList()
        return (0 until arr.length())
            .mapNotNull { arr.optJSONObject(it) }
            .filter { it.baseUrl().isNotBlank() }
    }

    private fun JSONObject.baseUrl(): String = optString("baseUrl", optString("base_url"))

    // ---------- 收藏夹 ----------

    /** 该账号创建的收藏夹；`attr & 1` 的那个即默认收藏夹（B 站没有官方「我喜欢」列表）。 */
    suspend fun createdFavFolders(mid: Long): List<BiliFavFolder> = withContext(Dispatchers.IO) {
        val data = getJson(
            FAV_CREATED_LIST_ALL,
            mapOf("up_mid" to mid.toString(), "web_location" to "333.1387"),
        ).requireData("fav/created/list-all")
        val folders = parseFolderList(data.optJSONArray("list"))
        val expected = data.optInt("count", folders.size)
        if (folders.size >= expected) return@withContext folders

        // list-all 偶尔只返回部分，回退分页接口补齐
        val out = folders.toMutableList()
        var page = 1
        while (out.size < expected) {
            val paged = runCatching {
                getJson(
                    FAV_CREATED_LIST,
                    mapOf(
                        "up_mid" to mid.toString(),
                        "pn" to page.toString(),
                        "ps" to "20",
                        "web_location" to "333.1387",
                    ),
                ).requireData("fav/created/list")
            }.getOrNull() ?: break
            val batch = parseFolderList(paged.optJSONArray("list"))
            if (batch.isEmpty()) break
            out += batch
            page += 1
        }
        out.distinctBy { it.mediaId }
    }

    suspend fun collectedFavFolders(mid: Long): List<BiliFavFolder> = withContext(Dispatchers.IO) {
        val out = mutableListOf<BiliFavFolder>()
        var page = 1
        var expected = Int.MAX_VALUE
        while (out.size < expected) {
            val data = runCatching {
                getJson(
                    FAV_COLLECTED_LIST,
                    mapOf(
                        "up_mid" to mid.toString(),
                        "pn" to page.toString(),
                        "ps" to "20",
                        "platform" to "web",
                    ),
                ).requireData("fav/collected/list")
            }.getOrNull() ?: break
            val batch = parseFolderList(data.optJSONArray("list"))
            expected = data.optInt("count", 0).takeIf { it > 0 } ?: out.size + batch.size
            if (batch.isEmpty()) break
            out += batch
            page += 1
        }
        out.distinctBy { it.mediaId }
    }

    private fun parseFolderList(arr: JSONArray?): List<BiliFavFolder> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            BiliFavFolder(
                mediaId = o.optLong("id"),
                fid = o.optLong("fid"),
                mid = o.optLong("mid"),
                title = o.optString("title"),
                cover = httpsUrl(o.optString("cover")),
                intro = o.optString("intro"),
                count = o.optInt("media_count"),
                attr = o.optInt("attr"),
            )
        }
    }

    suspend fun favFolder(mediaId: Long): BiliFavFolder? = withContext(Dispatchers.IO) {
        runCatching {
            val data = getJson(FAV_FOLDER_INFO, mapOf("media_id" to mediaId.toString()))
                .requireData("fav/folder/info")
            val cnt = data.optJSONObject("cnt_info")
            BiliFavFolder(
                mediaId = data.optLong("id"),
                fid = data.optLong("fid"),
                mid = data.optLong("mid"),
                title = data.optString("title"),
                cover = httpsUrl(data.optString("cover")),
                intro = data.optString("intro"),
                count = data.optInt("media_count"),
                attr = data.optInt("attr"),
            )
        }.getOrNull()
    }

    /** 收藏夹内容。音视频混合时只保留视频（`type == 2`），音频条目 B 站接口不给可播流。 */
    suspend fun favFolderContents(mediaId: Long, page: Int, pageSize: Int): BiliFavPage =
        withContext(Dispatchers.IO) {
            val data = getJson(
                FAV_RESOURCE_LIST,
                mapOf(
                    "media_id" to mediaId.toString(),
                    "pn" to page.toString(),
                    "ps" to pageSize.toString(),
                    "order" to "mtime",
                    "platform" to "web",
                ),
            ).requireData("fav/resource/list")

            val info = data.optJSONObject("info")
            val folder = info?.let {
                BiliFavFolder(
                    mediaId = it.optLong("id"),
                    fid = it.optLong("fid"),
                    mid = it.optLong("mid"),
                    title = it.optString("title"),
                    cover = httpsUrl(it.optString("cover")),
                    intro = it.optString("intro"),
                    count = it.optInt("media_count"),
                    attr = it.optInt("attr"),
                )
            }
            val arr = data.optJSONArray("medias") ?: JSONArray()
            val items = (0 until arr.length()).mapNotNull { i ->
                val m = arr.optJSONObject(i) ?: return@mapNotNull null
                if (m.optInt("type") != 2) return@mapNotNull null
                val bvid = m.optString("bvid").ifBlank { m.optString("bv_id") }
                if (bvid.isBlank()) return@mapNotNull null
                BiliFavItem(
                    type = 2,
                    id = m.optLong("id"),
                    bvid = bvid,
                    title = m.optString("title"),
                    cover = httpsUrl(m.optString("cover")),
                    durationSec = m.optInt("duration"),
                    upperName = m.optJSONObject("upper")?.optString("name").orEmpty(),
                    upperMid = m.optJSONObject("upper")?.optLong("mid") ?: 0L,
                    playCount = m.optJSONObject("cnt_info")?.optLong("play", 0L) ?: 0L,
                    pubTs = m.optLong("pubtime", 0L),
                )
            }
            BiliFavPage(folder, items, data.optBoolean("has_more", false))
        }

    /**
     * 主播 mid → 他自己的直播间（房间号 + 开播状态）。
     *
     * 常见的 `xlive/web-room/v1/index/getInfoByUser` 要登录（实测回 -101 账号未登录），
     * 这个批量接口免登录也免签名，单个 mid 一样能查；该用户没有直播间时返回 null。
     */

    /**
     * 用户关系列表：关注 / 粉丝。
     * 粉丝优先走新接口 `x/relation/fans`，旧接口 `/followers` 作为兜底。
     */
    suspend fun relationUsers(vmid: Long, followers: Boolean, page: Int = 1): BiliRelationPage =
        withContext(Dispatchers.IO) {
            if (!isLoggedIn()) throw BiliException(AppLocale.string(R.string.bili_up_login_needed))
            val params = mapOf(
                "vmid" to vmid.toString(),
                "pn" to page.toString(),
                "ps" to "50",
            )
            val data = if (followers) {
                runCatching {
                    getJson(RELATION_FANS_URL, params).requireData("relation/fans")
                }.getOrElse {
                    getJson(RELATION_FOLLOWERS_URL, params).requireData("relation/followers")
                }
            } else {
                getJson(RELATION_FOLLOWINGS_URL, params).requireData("relation/followings")
            }
            val arr = data.optJSONArray("list") ?: JSONArray()
            val items = (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val userMid = o.optLong("mid")
                if (userMid <= 0L) null else BiliRelationUser(
                    mid = userMid,
                    name = o.optString("uname").ifBlank { o.optString("name") },
                    face = httpsUrl(o.optString("face")),
                    sign = o.optString("sign"),
                )
            }
            val total = data.optInt("total", items.size)
            BiliRelationPage(
                items = items,
                total = total,
                hasMore = items.isNotEmpty() && page * 50 < total,
            )
        }

    /** 改关注：[follow] 为真则关注（act=1），否则取关（act=2）。 */
    suspend fun liveRelationModify(fid: Long, follow: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            postForm(
                RELATION_MODIFY,
                mapOf(
                    "fid" to fid.toString(),
                    "act" to if (follow) "1" else "2",
                    "re_src" to "11",
                ),
            ).requireData("relation/modify")
            follow
        }

    // ---------- 工具 ----------

    private fun httpsUrl(url: String): String = when {
        url.isBlank() -> ""
        url.startsWith("//") -> "https:$url"
        url.startsWith("http://") -> "https://" + url.removePrefix("http://")
        else -> url
    }

    private fun stripHtml(html: String): String =
        html.replace(Regex("<.*?>"), "").replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'")

    private fun parseDuration(text: String): Int {
        if (text.isBlank()) return 0
        return text.split(':').mapNotNull { it.toIntOrNull() }
            .fold(0) { acc, part -> acc * 60 + part }
    }
}
