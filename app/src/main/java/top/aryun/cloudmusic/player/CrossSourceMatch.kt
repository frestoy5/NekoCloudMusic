package top.aryun.cloudmusic.player

import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.data.SessionStore
import top.aryun.cloudmusic.core.model.FollowMeta
import top.aryun.cloudmusic.core.model.LyricLine
import top.aryun.cloudmusic.core.model.Source
import top.aryun.cloudmusic.core.model.Song
import top.aryun.cloudmusic.core.net.BiliApi
import top.aryun.cloudmusic.core.net.KugouApi
import top.aryun.cloudmusic.core.net.KuwoApi
import top.aryun.cloudmusic.core.net.NeteaseApi
import top.aryun.cloudmusic.core.net.QishuiApi
import top.aryun.cloudmusic.core.net.SpotifyApi
import top.aryun.cloudmusic.core.net.QQApi
import top.aryun.cloudmusic.core.net.YouTubeApi
import top.aryun.cloudmusic.util.NPLogger
import java.util.concurrent.ConcurrentHashMap

/**
 * 跨源取元数据：把「跟随源」的封面 / 歌手 / 歌词挂到当前正在播的这首歌上。
 *
 * 匹配复用 [SourceFallback] 那套打分（歌名 + 歌手 + 时长），并额外要求**标题真正命中**；
 * 匹配不上就回落当前源，绝不因为跨源没找到就显示张冠李戴的封面或歌词。
 *
 * 歌词取用顺序（见 [lyrics]）：设置里指定的平台 → 当前源 → QQ → 网易云 → 酷狗 →
 * 哔哩哔哩 → YouTube；自动模式则先当前源再按这条顺序找。
 */
internal object CrossSourceMatch {

    private const val TAG = "CrossSourceMatch"

    /**
     * 匹配分下限。[SourceFallback.score] 里标题命中 55 + 歌手 25 = 80 是正常命中，
     * 歌手字段为空或时长对不上时仍能到 70；再低就容易匹配到翻唱、现场这些同名版本。
     */
    private const val MIN_MATCH_SCORE = 70

    /** 结果缓存上限（防长期播放无限增长）。 */
    private const val MATCH_CACHE_LIMIT = 200

    /** 有歌词接口的源：QQ/网易云/酷狗 LRC、B站 CC 字幕、YouTube Music 歌词。 */
    private val LYRIC_SOURCES = listOf(
        Source.NETEASE,
        Source.KUGOU,
        Source.QQ,
        Source.BILIBILI,
        Source.YOUTUBE,
    )

    /** 「自动寻找歌词」的兜底顺序（用户指定：QQ→网易云→酷狗→B站→YouTube）。 */
    private val AUTO_LYRIC_ORDER = listOf(
        Source.QQ,
        Source.NETEASE,
        Source.KUGOU,
        Source.BILIBILI,
        Source.YOUTUBE,
    )

    /** 跨源跟随自动模式顺序：网易云→酷狗→B站→QQ，然后回到网易云。 */
    private val AUTO_FOLLOW_ORDER = listOf(
        Source.NETEASE,
        Source.KUGOU,
        Source.BILIBILI,
        Source.QQ,
    )

    /** `曲目 key + 目标源` → 匹配结果；只缓存命中，没命中的下次换歌再试。 */
    private val matchCache = ConcurrentHashMap<String, Song>()

    /** 设置里选的跟随源列表：关闭为空，自动为固定循环链，单源为一项。 */
    fun followSources(): List<Source> {
        val id = AppGraph.store.metadataFollow
        return when (id) {
            SessionStore.FOLLOW_OFF -> emptyList()
            SessionStore.FOLLOW_AUTO -> AUTO_FOLLOW_ORDER
            else -> listOf(Source.fromId(id)).filter { it != Source.LOCAL }
        }
    }

    /**
     * 在 [target] 源里按歌名 + 歌手 + 时长找同一首歌；找不到返回 null。
     * 结果按 `曲目 key + 目标源` 缓存。
     */
    suspend fun match(original: Song, target: Source): Song? {
        if (target == original.source) return original
        val cacheKey = "${original.key}|${target.id}"
        matchCache[cacheKey]?.let { return it }

        for (query in SourceFallback.buildQueries(original)) {
            val candidates = runCatching { search(target, query) }
                .onFailure { NPLogger.w(TAG, "检索失败 $target：${it.message}") }
                .getOrNull()
                .orEmpty()
            val best = candidates
                .filter { titleMatches(original, it) && durationPlausible(original, it) }
                .map { it to SourceFallback.score(original, it, target) }
                .maxByOrNull { it.second }
                ?.takeIf { it.second >= MIN_MATCH_SCORE }
                ?.first
                ?: continue
            if (matchCache.size >= MATCH_CACHE_LIMIT) matchCache.clear()
            matchCache[cacheKey] = best
            NPLogger.i(TAG, "匹配命中 $target：${best.name} - ${best.artist}")
            return best
        }
        return null
    }

    /**
     * 标题算不算命中：正向（候选标题里含原曲名）与反向（原曲名里含候选标题）都认。
     * B 站视频标题常带「【MV】」「歌词版」这类前后缀，只认正向会漏掉绝大多数 B 站歌曲。
     */
    private fun titleMatches(original: Song, candidate: Song): Boolean =
        SourceFallback.titleHit(original, candidate) || SourceFallback.titleHit(candidate, original)

    /**
     * 时长合理性：候选比原曲短一半以上基本不是同一首（合集、串烧会踩中
     * 「原曲名包含候选标题」这条反向命中）；B 站 MV / 现场普遍更长，更长一律放行。
     */
    private fun durationPlausible(original: Song, candidate: Song): Boolean {
        val own = original.durationMs
        val other = candidate.durationMs
        if (own <= 0L || other <= 0L) return true
        return other >= own / 2
    }

    /**
     * 取当前曲目的歌词，按优先级逐级尝试，全空返回空列表：
     *  1. 「自动寻找歌词」里指定的平台（auto 时跳过）
     *  2. 当前源（如果它有歌词接口）
     *  3. QQ → 网易云 → 酷狗 → B站 → YouTube
     *
     * 用户手工编辑过的歌词在播放页就短路了，走不到这里。
     */
    suspend fun lyrics(song: Song): List<LyricLine> {
        val mode = AppGraph.store.lyricFind
        val order = buildList {
            if (mode != SessionStore.LYRIC_FIND_AUTO) {
                Source.fromId(mode).takeIf { it in LYRIC_SOURCES }?.let { add(it) }
            }
            if (song.source in LYRIC_SOURCES) add(song.source)
            addAll(AUTO_LYRIC_ORDER)
        }.distinct()

        for (source in order) {
            val lines = runCatching { lyricFrom(source, song) }
                .onFailure { NPLogger.w(TAG, "取词失败 $source：${it.message}") }
                .getOrNull()
                .orEmpty()
            if (lines.isNotEmpty()) return lines
        }
        return emptyList()
    }

    /**
     * 跟随源开着时，后台把这首歌在跟随源里匹配到的封面 / 歌手落库；
     * 展示侧在播放状态刷新时读 [SessionStore.applyFollowMeta]，正在播的界面立刻生效。
     */
    suspend fun refreshFollow(song: Song) {
        // 这一首已经匹配过（跟随源切换时旧记录会被自动忽略，这里自然会重取）
        if (AppGraph.store.followMeta(song.key) != null) return
        val targets = followSources()
        if (targets.isEmpty()) return
        for (target in targets) {
            // 自动链里恰好轮到当前源：当前源自己有封面就直接采用，不切去后面的源。
            if (target == song.source) {
                if (song.cover.isNotBlank()) return
                continue
            }
            val matched = match(song, target) ?: continue
            // 「显示不出来」首先表现为没有封面；有封面才值得把这一源落库。
            if (matched.cover.isBlank()) continue
            AppGraph.store.saveFollowMeta(
                song.key,
                FollowMeta(cover = matched.cover, artist = matched.artist, source = target.id),
            )
            return
        }
    }

    private suspend fun lyricFrom(source: Source, song: Song): List<LyricLine> = when (source) {
        // 酷狗取词是「歌名 + 歌手 + 时长」检索：本源不是酷狗时别把 bvid / 网易 id 当 hash 传过去
        Source.KUGOU -> KugouApi.lyric(
            if (song.source == Source.KUGOU) song else song.copy(playId = "", id = ""),
        )

        // 网易云要歌曲 id：非网易云的曲子先去网易云搜一首匹配的，再用它的 id 取词
        Source.NETEASE -> {
            val id = if (song.source == Source.NETEASE) {
                song.id
            } else {
                match(song, Source.NETEASE)?.id.orEmpty()
            }
            if (id.isEmpty()) emptyList() else NeteaseApi.lyric(id)
        }

        Source.QQ -> {
            val target = if (song.source == Source.QQ) song else match(song, Source.QQ) ?: return emptyList()
            QQApi.lyric(target)
        }

        Source.BILIBILI -> {
            val target = if (song.source == Source.BILIBILI) {
                song
            } else {
                match(song, Source.BILIBILI) ?: return emptyList()
            }
            BiliApi.lyric(target)
        }

        Source.YOUTUBE -> {
            val target = if (song.source == Source.YOUTUBE) {
                song
            } else {
                match(song, Source.YOUTUBE) ?: return emptyList()
            }
            YouTubeApi.lyric(target)
        }

        Source.KUWO, Source.QISHUI -> emptyList()
        Source.SPOTIFY -> runCatching { SpotifyApi.lyric(song) }.getOrDefault(emptyList())

        Source.LOCAL -> emptyList()
    }

    /**
     * 在指定源搜歌：所有在线源统一分发，跨源匹配内部用，播放页「更换音频」也复用它。
     * 读取类接口失败会抛出，调用方自行兜底。
     */
    suspend fun search(source: Source, query: String): List<Song> = when (source) {
        Source.NETEASE -> NeteaseApi.searchSongs(query).items
        Source.KUGOU -> KugouApi.searchSongs(query).items
        Source.BILIBILI -> BiliApi.searchSongs(query).items
        Source.YOUTUBE -> YouTubeApi.searchSongs(query).items
        Source.QQ -> QQApi.searchSongs(query).items
        Source.KUWO -> KuwoApi.searchSongs(query).items
        Source.QISHUI -> QishuiApi.searchSongs(query).items
        Source.SPOTIFY -> if (SpotifyApi.isLoggedIn()) SpotifyApi.searchSongs(query).items else emptyList()
        Source.LOCAL -> emptyList()
    }
}
