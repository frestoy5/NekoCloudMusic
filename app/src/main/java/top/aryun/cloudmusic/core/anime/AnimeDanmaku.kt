package top.aryun.cloudmusic.core.anime

import androidx.core.text.HtmlCompat
import top.aryun.cloudmusic.core.net.BiliApi
import top.aryun.cloudmusic.core.net.BiliBangumiSearchItem
import top.aryun.cloudmusic.util.NPLogger
import java.util.concurrent.ConcurrentHashMap

/** 一条番剧弹幕；[timeMs] 相对播放开始，[mode] 保留 B 站模式（4/5 为顶部/底部）。 */
data class AnimeDanmakuItem(
    val timeMs: Long,
    val text: String,
    val color: Int = 0xFFFFFF,
    val mode: Int = 1,
)

/**
 * 番剧播放页的弹幕来源：按 Bangumi 标题匹配 B 站番剧，再按集数找 cid，
 * 最后读取 `x/v1/dm/list.so` 的旧版 XML 弹幕池。
 *
 * 这是“能匿名拿到的最稳来源”的折中：B 站没有收录的番剧、或搜索风控时返回空，
 * 页面仍能正常播放。没有引入 DanDanPlay AppId/Key，因此不伪装成 DanDanPlay 弹幕。
 */
object AnimeDanmakuRepository {

    private const val TAG = "AnimeDanmaku"
    private val cache = ConcurrentHashMap<String, List<AnimeDanmakuItem>>()
    private val dmRegex = Regex("<d p=\"([^\"]+)\"[^>]*>(.*?)</d>", RegexOption.DOT_MATCHES_ALL)
    private val punctuation = Regex("[\\s\\p{Punct}，。、！？：；（）【】《》·～~]+")

    private fun normalizeTitle(value: String): String {
        var text = value.lowercase()
        text = text.replace(Regex("第[一二三四五六七八九十0-9]+季"), "")
        text = text.replace(Regex("season\\s*[0-9]+"), "")
        return punctuation.replace(text, "")
    }

    private fun titleScore(wanted: String, candidate: String): Int {
        val a = normalizeTitle(wanted)
        val b = normalizeTitle(candidate)
        if (a.isBlank() || b.isBlank()) return 0
        return when {
            a == b -> 100
            b.contains(a) || a.contains(b) -> 80
            else -> 0
        }
    }

    private fun choose(
        subjectTitle: String,
        candidates: List<BiliBangumiSearchItem>,
    ): BiliBangumiSearchItem? =
        candidates.map { it to titleScore(subjectTitle, it.title) }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }
            ?.first
            ?: candidates.firstOrNull()

    private fun unescape(value: String): String =
        HtmlCompat.fromHtml(value, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()

    private fun episodeNumber(name: String): Int? =
        Regex("(?:第\\s*)?(\\d+)\\s*(?:话|集|期|回)?").find(name)
            ?.groupValues?.getOrNull(1)?.toIntOrNull()

    private fun parseXml(xml: String): List<AnimeDanmakuItem> =
        dmRegex.findAll(xml).mapNotNull { match ->
            val parts = match.groupValues[1].split(',')
            val timeSec = parts.getOrNull(0)?.toDoubleOrNull() ?: return@mapNotNull null
            val mode = parts.getOrNull(1)?.toIntOrNull() ?: 1
            val rawColor = parts.getOrNull(2)?.toLongOrNull()?.toInt() ?: 0xFFFFFF
            val text = unescape(match.groupValues[2]).trim()
            if (text.isBlank()) return@mapNotNull null
            AnimeDanmakuItem(
                timeMs = (timeSec * 1000.0).toLong().coerceAtLeast(0L),
                text = text,
                color = if (rawColor == 0) 0xFFFFFF else rawColor,
                mode = mode,
            )
        }.sortedBy { it.timeMs }.toList()

    /**
     * 读取某集弹幕。失败返回空列表，不抛异常；调用方仍可播放视频。
     * [episodeName] 形如“第 1 话 / 01 / EP01”。
     */
    suspend fun load(subjectTitle: String, episodeName: String): List<AnimeDanmakuItem> {
        if (subjectTitle.isBlank()) return emptyList()
        val key = "$subjectTitle|$episodeName"
        cache[key]?.let { return it }
        val result = runCatching {
            val candidates = BiliApi.searchBangumi(subjectTitle)
            val best = choose(subjectTitle, candidates) ?: return@runCatching emptyList()
            val episodes = BiliApi.bangumiEpisodes(best.seasonId)
            if (episodes.isEmpty()) return@runCatching emptyList()
            val number = episodeNumber(episodeName)
            val episode = if (number != null) {
                episodes.firstOrNull { it.ep == number }
                    ?: episodes.getOrNull(number - 1)
                    ?: episodes.firstOrNull()
            } else {
                episodes.firstOrNull()
            } ?: return@runCatching emptyList()
            val xml = BiliApi.danmakuXml(episode.cid)
            parseXml(xml)
        }.onFailure {
            NPLogger.w(TAG, "番剧弹幕加载失败 $subjectTitle/$episodeName：${it.message}")
        }.getOrDefault(emptyList())
        if (result.isNotEmpty()) {
            if (cache.size > 32) cache.clear()
            cache[key] = result
        }
        return result
    }
}
