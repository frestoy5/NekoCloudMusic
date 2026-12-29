package top.aryun.cloudmusic.core.lyric

import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import top.aryun.cloudmusic.core.model.LyricLine
import top.aryun.cloudmusic.core.model.Song
import top.aryun.cloudmusic.core.model.Source
import top.aryun.cloudmusic.core.net.BiliClient
import top.aryun.cloudmusic.util.NPLogger
import kotlin.math.roundToLong

/** CC 字幕轨道的自动选择取值；具体轨道由视频提供的字幕列表决定。 */
const val BILI_SUBTITLE_LANGUAGE_AUTO = ""

/** 设置页与播放页面板可选的字幕语种。 */
val BILI_SUBTITLE_LANGUAGES = listOf(
    BILI_SUBTITLE_LANGUAGE_AUTO,
    "zh-Hans",
    "zh-Hant",
    "ai-zh",
    "en-US",
    "ja",
    "ko",
)

/**
 * B 站 CC 字幕轨道。
 *
 * [url] 已补全协议头，可以直接请求；[isAiGenerated] 标记自动生成的字幕。
 */
data class BiliSubtitleTrack(
    val id: Long,
    val lan: String,
    val lanDoc: String,
    val url: String,
    val isAiGenerated: Boolean,
)

/** CC 字幕条目，时间单位为毫秒。 */
data class BiliSubtitleCue(
    val startTimeMs: Long,
    val endTimeMs: Long,
    val content: String,
)

/** 视频提供的 CC 字幕轨道列表，供播放页的选择面板展示。 */
data class BiliSubtitleTracks(
    val tracks: List<BiliSubtitleTrack> = emptyList(),
    val loginRequired: Boolean = false,
)

/** B 站 CC 字幕转换出的歌词结果。 */
data class BiliSubtitleLyrics(
    val lyrics: List<LyricLine> = emptyList(),
    val track: BiliSubtitleTrack? = null,
    val translatedTrack: BiliSubtitleTrack? = null,
    /** 首选轨道是否命中；未命中时结果是后备轨道。 */
    val preferredTrackMatched: Boolean = true,
    /** 翻译轨是否读取完整；读取失败时不应缓存缺翻译的结果。 */
    val translationComplete: Boolean = true,
)

private const val TAG = "BiliSubtitle"
private const val SUBTITLE_AI_LANGUAGE_PREFIX = "ai-"
private const val SECONDS_TO_MS = 1000.0
private const val TRACK_CACHE_TTL_MS = 10 * 60 * 1000L

// AI 字幕会给每句首尾加音符表示“正在唱”，这些符号不是歌词内容；
// 变体选择符只随前面的音符一起删，其它表情（如 ❤️）保留。
private const val SubtitleEdgeNoteToken = """(?:[♩♪♫♬🎵🎶][\uFE0E\uFE0F]?|\s)"""
private val SubtitleEdgeMusicNotesRegex = Regex("""^$SubtitleEdgeNoteToken+|$SubtitleEdgeNoteToken+$""")

/**
 * 用视频分 P 的 CC 字幕充当歌词。
 *
 * 移植自 NeriPlayer 的 BiliSubtitleLyricsLoader：支持人工/自动字幕轨选择、
 * AI 字幕后备与另一语种轨道的翻译行。字幕列表接口依赖登录态，未登录时返回空结果。
 */
object BiliSubtitleLyricsLoader {
    private data class CachedTracks(
        val tracks: List<BiliSubtitleTrack>,
        val fetchedAtMs: Long,
    )

    private data class ResolvedVideo(
        val aid: Long,
        val cid: Long,
        val bvid: String,
    )

    // 同一分 P 的字幕轨道在一次播放期间很少变化，缓存起来避免面板与歌词加载重复请求
    private val trackCache = object : LinkedHashMap<String, CachedTracks>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedTracks>?): Boolean =
            size > 16
    }
    private val trackCacheLock = Any()

    fun clearCachedTracks() {
        synchronized(trackCacheLock) { trackCache.clear() }
    }

    suspend fun load(
        song: Song,
        client: BiliClient,
        preferredLanguage: String = BILI_SUBTITLE_LANGUAGE_AUTO,
        aiSubtitleAllowed: Boolean = true,
    ): BiliSubtitleLyrics {
        val video = resolveVideo(song, client) ?: return BiliSubtitleLyrics()
        // 未登录时字幕列表为空，提前返回可以省掉整轮元数据请求
        if (!client.hasLoginSession()) {
            NPLogger.d(TAG, "未登录，跳过 CC 字幕歌词: aid=${video.aid}")
            return BiliSubtitleLyrics()
        }
        val tracks = tracksFor(video.aid, video.cid, client)
        val referer = "https://www.bilibili.com/video/${video.bvid}"
        val candidates = biliSubtitleTrackCandidates(
            tracks = tracks,
            preferredLanguage = preferredLanguage,
            aiSubtitleAllowed = aiSubtitleAllowed,
        )
        // 逐条轨道尝试，人工字幕读取失败时仍有机会使用后备轨道
        val firstCandidate = candidates.firstOrNull()
        var primary: BiliSubtitleTrack? = null
        var primaryEntries: List<LyricLine> = emptyList()
        for (candidate in candidates) {
            val cues = loadSubtitleCues(client, candidate, referer) ?: continue
            val entries = toBiliSubtitleEntries(cues)
            if (entries.isEmpty()) continue
            primary = candidate
            primaryEntries = entries
            break
        }
        primary ?: run {
            NPLogger.d(
                TAG,
                "没有可用的 CC 字幕: aid=${video.aid}, cid=${video.cid}, " +
                    "tracks=${tracks.size}, candidates=${candidates.size}, aiAllowed=$aiSubtitleAllowed",
            )
            // 全部候选失败时丢弃轨道缓存，下次重新拉取签名地址
            evictCachedTracks(video.aid, video.cid)
            return BiliSubtitleLyrics()
        }
        val translatedTrack = selectBiliTranslatedSubtitleTrack(
            primary = primary,
            tracks = tracks,
            aiSubtitleAllowed = aiSubtitleAllowed,
        )
        val translatedEntries = translatedTrack?.let { track ->
            loadTranslatedEntries(client, track, referer)
        }.orEmpty()
        NPLogger.d(
            TAG,
            "CC 字幕歌词已加载: aid=${video.aid}, cid=${video.cid}, lan=${primary.lan}, " +
                "lines=${primaryEntries.size}, translated=${translatedEntries.size}",
        )
        return BiliSubtitleLyrics(
            lyrics = pairTranslations(primaryEntries, translatedEntries),
            track = primary,
            translatedTrack = translatedTrack?.takeIf { translatedEntries.isNotEmpty() },
            preferredTrackMatched = if (preferredLanguage.isBlank()) {
                primary == firstCandidate
            } else {
                matchesBiliSubtitleLanguage(primary.lan, preferredLanguage)
            },
            translationComplete = translatedTrack == null || translatedEntries.isNotEmpty(),
        )
    }

    /**
     * 读取当前视频的全部 CC 字幕轨道，包含自动生成的字幕。
     */
    suspend fun loadTracks(song: Song, client: BiliClient): BiliSubtitleTracks {
        val video = resolveVideo(song, client) ?: return BiliSubtitleTracks()
        if (!client.hasLoginSession()) return BiliSubtitleTracks(loginRequired = true)
        return BiliSubtitleTracks(tracks = tracksFor(video.aid, video.cid, client))
    }

    suspend fun loadTracksFor(aid: Long, cid: Long, client: BiliClient): List<BiliSubtitleTrack> =
        parseBiliSubtitleTracks(client.getPlayerSubtitlePayload(aid, cid))

    suspend fun loadCuesFor(url: String, referer: String?, client: BiliClient): List<BiliSubtitleCue> =
        parseBiliSubtitleCues(client.getSubtitlePayload(url, referer))

    private suspend fun resolveVideo(song: Song, client: BiliClient): ResolvedVideo? {
        if (song.source != Source.BILIBILI) return null
        val bvid = song.playId.ifBlank { song.id }
        if (bvid.isBlank()) return null
        var aid = song.videoAid
        var cid = song.playSubId.toLongOrNull() ?: 0L
        if (aid <= 0L) {
            aid = runCatching { client.videoInfo(bvid).aid }
                .onFailure { NPLogger.w(TAG, "解析 aid 失败 $bvid：${it.message}") }
                .getOrDefault(0L)
        }
        if (cid <= 0L) {
            cid = runCatching { client.videoPages(bvid).firstOrNull()?.cid ?: 0L }
                .onFailure { NPLogger.w(TAG, "解析 cid 失败 $bvid：${it.message}") }
                .getOrDefault(0L)
        }
        if (aid <= 0L || cid <= 0L) return null
        return ResolvedVideo(aid, cid, bvid)
    }

    private suspend fun tracksFor(
        avid: Long,
        cid: Long,
        client: BiliClient,
    ): List<BiliSubtitleTrack> {
        val key = "$avid:$cid"
        val now = System.currentTimeMillis()
        synchronized(trackCacheLock) {
            trackCache[key]
                ?.takeIf { now - it.fetchedAtMs < TRACK_CACHE_TTL_MS }
                ?.let { return it.tracks }
        }
        val tracks = parseBiliSubtitleTracks(client.getPlayerSubtitlePayload(avid, cid))
        if (tracks.isNotEmpty()) {
            synchronized(trackCacheLock) {
                trackCache[key] = CachedTracks(tracks, now)
            }
        }
        return tracks
    }

    private fun evictCachedTracks(avid: Long, cid: Long) {
        synchronized(trackCacheLock) { trackCache.remove("$avid:$cid") }
    }

    private suspend fun loadSubtitleCues(
        client: BiliClient,
        track: BiliSubtitleTrack,
        referer: String?,
    ): List<BiliSubtitleCue>? = try {
        parseBiliSubtitleCues(client.getSubtitlePayload(track.url, referer)).takeIf { it.isNotEmpty() }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        // 单条轨道读取失败时继续尝试后备轨道
        NPLogger.w(TAG, "CC 字幕轨道读取失败: lan=${track.lan}, ${error.message}", error)
        null
    }

    private suspend fun loadTranslatedEntries(
        client: BiliClient,
        track: BiliSubtitleTrack,
        referer: String?,
    ): List<LyricLine> = try {
        toBiliSubtitleEntries(parseBiliSubtitleCues(client.getSubtitlePayload(track.url, referer)))
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        NPLogger.w(TAG, "CC 翻译字幕读取失败: lan=${track.lan}, ${error.message}", error)
        emptyList()
    }

    /** 把另一语种轨道的行按开始时间配对到原文行上，时间差过大就不硬塞。 */
    private fun pairTranslations(primary: List<LyricLine>, translated: List<LyricLine>): List<LyricLine> {
        if (translated.isEmpty()) return primary
        val used = BooleanArray(translated.size)
        return primary.map { line ->
            var bestIndex = -1
            var bestDelta = TRANSLATION_PAIR_TOLERANCE_MS
            translated.forEachIndexed { index, candidate ->
                if (used[index]) return@forEachIndexed
                val delta = kotlin.math.abs(candidate.timeMs - line.timeMs)
                if (delta <= bestDelta) {
                    bestDelta = delta
                    bestIndex = index
                }
            }
            if (bestIndex >= 0) {
                used[bestIndex] = true
                line.copy(translation = translated[bestIndex].text)
            } else {
                line
            }
        }
    }

    private const val TRANSLATION_PAIR_TOLERANCE_MS = 1600L
}

/** 把 `subtitle_url` 补全为可直接请求的地址。 */
fun normalizeBiliSubtitleUrl(rawUrl: String?): String {
    val trimmed = rawUrl?.trim().orEmpty()
    if (trimmed.isEmpty()) return ""
    return when {
        trimmed.startsWith("//") -> "https:$trimmed"
        trimmed.startsWith("http://", ignoreCase = true) -> "https://${trimmed.substring(7)}"
        trimmed.startsWith("https://", ignoreCase = true) -> trimmed
        else -> "https://$trimmed"
    }
}

/** 解析播放器信息里的 `data.subtitle`，只保留可以直接播放的字幕轨道。 */
fun parseBiliSubtitleTracks(subtitle: JSONObject?): List<BiliSubtitleTrack> {
    val items = subtitle?.optJSONArray("subtitles") ?: return emptyList()
    val tracks = ArrayList<BiliSubtitleTrack>(items.length())
    for (index in 0 until items.length()) {
        val item = items.optJSONObject(index) ?: continue
        val url = normalizeBiliSubtitleUrl(item.optString("subtitle_url"))
        if (url.isEmpty()) continue
        val lan = item.optString("lan").trim()
        val lanDoc = item.optString("lan_doc").trim()
        tracks += BiliSubtitleTrack(
            id = item.optLong("id", item.optString("id_str").toLongOrNull() ?: 0L),
            lan = lan,
            lanDoc = lanDoc.ifEmpty { lan },
            url = url,
            isAiGenerated = isAiBiliSubtitleTrack(item, lan),
        )
    }
    return tracks
}

private fun isAiBiliSubtitleTrack(item: JSONObject, lan: String): Boolean =
    item.optInt("type", 0) == 1 ||
        lan.startsWith(SUBTITLE_AI_LANGUAGE_PREFIX, ignoreCase = true)

/**
 * 轨道候选顺序：显式选择优先，其次中文人工、中文自动、其他人工、其他自动。
 *
 * [aiSubtitleAllowed] 为 false 时只保留人工上传的字幕；显式选中的自动生成轨道仍然生效。
 */
fun biliSubtitleTrackCandidates(
    tracks: List<BiliSubtitleTrack>,
    preferredLanguage: String = "",
    aiSubtitleAllowed: Boolean = true,
): List<BiliSubtitleTrack> {
    val usable = tracks.filter { it.url.isNotBlank() }
    if (usable.isEmpty()) return emptyList()
    val preferred = preferredLanguage.trim()
    val explicit = if (preferred.isEmpty()) {
        emptyList()
    } else {
        usable.filter { matchesBiliSubtitleLanguage(it.lan, preferred) }
            .sortedWith(
                compareBy<BiliSubtitleTrack> { !it.lan.equals(preferred, ignoreCase = true) }
                    .thenBy { it.isAiGenerated }
                    .thenBy { it.lan },
            )
    }
    val automatic = usable
        .filter { track -> explicit.none { it === track } }
        .filter { aiSubtitleAllowed || !it.isAiGenerated }
        .sortedWith(
            compareBy<BiliSubtitleTrack> { if (isChineseBiliSubtitleLanguage(it.lan)) 0 else 1 }
                .thenBy { it.isAiGenerated }
                .thenBy { it.lan },
        )
    return explicit + automatic
}

/** 自动选择规则下的第一条轨道。 */
fun selectBiliSubtitleTrack(
    tracks: List<BiliSubtitleTrack>,
    preferredLanguage: String = "",
    aiSubtitleAllowed: Boolean = true,
): BiliSubtitleTrack? = biliSubtitleTrackCandidates(
    tracks = tracks,
    preferredLanguage = preferredLanguage,
    aiSubtitleAllowed = aiSubtitleAllowed,
).firstOrNull()

/**
 * 判断轨道是否命中偏好语种。
 *
 * 人工轨道按主语言比较，`zh-CN`、`zh-Hans` 这类写法差异不会导致选不中；
 * 自动生成轨道只做精确匹配，避免与同语言的人工字幕混淆。
 */
fun matchesBiliSubtitleLanguage(trackLan: String, preferredLanguage: String): Boolean {
    val track = trackLan.trim().lowercase()
    val preferred = preferredLanguage.trim().lowercase()
    if (track.isEmpty() || preferred.isEmpty()) return false
    if (track == preferred) return true
    val trackIsAi = track.startsWith(SUBTITLE_AI_LANGUAGE_PREFIX)
    val preferredIsAi = preferred.startsWith(SUBTITLE_AI_LANGUAGE_PREFIX)
    if (trackIsAi != preferredIsAi) return false
    if (preferredIsAi) return false
    if (track.primarySubtitleLanguage() != preferred.primarySubtitleLanguage()) return false
    // 同为中文时区分简繁，同时把 zh-CN/zh-SG 与 zh-Hans、zh-TW/zh-HK 与 zh-Hant 视为同一种写法
    val trackScript = track.subtitleScript()
    val preferredScript = preferred.subtitleScript()
    return preferredScript == BiliSubtitleScript.UNKNOWN ||
        trackScript == BiliSubtitleScript.UNKNOWN ||
        trackScript == preferredScript
}

private enum class BiliSubtitleScript { HANS, HANT, UNKNOWN }

private fun String.subtitleScript(): BiliSubtitleScript = when {
    contains("hant") || contains("tw") || contains("hk") || contains("mo") ->
        BiliSubtitleScript.HANT
    contains("hans") || contains("cn") || contains("sg") -> BiliSubtitleScript.HANS
    else -> BiliSubtitleScript.UNKNOWN
}

private fun String.primarySubtitleLanguage(): String =
    removePrefix(SUBTITLE_AI_LANGUAGE_PREFIX).substringBefore('-').substringBefore('_')

/**
 * 选择用于翻译行的轨道：必须是另一种语言，同语种的自动生成字幕视为重复内容。
 */
fun selectBiliTranslatedSubtitleTrack(
    primary: BiliSubtitleTrack,
    tracks: List<BiliSubtitleTrack>,
    aiSubtitleAllowed: Boolean = true,
): BiliSubtitleTrack? {
    val primaryBase = primary.lan.primarySubtitleLanguage()
    return tracks
        .filter { it.url.isNotBlank() }
        .filter { !it.lan.equals(primary.lan, ignoreCase = true) }
        .filter { it.lan.primarySubtitleLanguage() != primaryBase }
        .filter { aiSubtitleAllowed || !it.isAiGenerated }
        .sortedWith(compareBy<BiliSubtitleTrack> { it.isAiGenerated }.thenBy { it.lan })
        .firstOrNull()
}

fun isChineseBiliSubtitleLanguage(lan: String): Boolean {
    val normalized = lan.trim().lowercase()
    if (normalized.isEmpty()) return false
    val base = normalized.removePrefix(SUBTITLE_AI_LANGUAGE_PREFIX)
    return base == "zh" || base.startsWith("zh-") || base.startsWith("zh_")
}

/** 解析字幕文件的 `body` 数组，`from` / `to` 的单位是秒。 */
fun parseBiliSubtitleCues(payload: JSONObject): List<BiliSubtitleCue> {
    val body = payload.optJSONArray("body") ?: return emptyList()
    val cues = ArrayList<BiliSubtitleCue>(body.length())
    for (index in 0 until body.length()) {
        val item = body.optJSONObject(index) ?: continue
        val content = item.optString("content").trim()
        if (content.isEmpty()) continue
        val startMs = subtitleSecondsToMs(item.optDouble("from")) ?: continue
        val endMs = subtitleSecondsToMs(item.optDouble("to")) ?: startMs
        cues += BiliSubtitleCue(
            startTimeMs = startMs,
            endTimeMs = endMs.coerceAtLeast(startMs),
            content = content,
        )
    }
    return cues.sortedBy { it.startTimeMs }
}

private fun subtitleSecondsToMs(seconds: Double): Long? {
    if (!seconds.isFinite() || seconds < 0.0) return null
    return (seconds * SECONDS_TO_MS).roundToLong()
}

/**
 * 把字幕条目映射为歌词行，过滤空行、纯音符行与重复行。
 */
fun toBiliSubtitleEntries(cues: List<BiliSubtitleCue>): List<LyricLine> {
    if (cues.isEmpty()) return emptyList()
    val entries = ArrayList<LyricLine>(cues.size)
    var previousStartMs: Long? = null
    var previousText: String? = null
    for (cue in cues.sortedBy { it.startTimeMs }) {
        val text = cue.content.withoutEdgeMusicNotes()
        if (text.isEmpty()) continue
        if (cue.startTimeMs == previousStartMs && text == previousText) continue
        entries += LyricLine(timeMs = cue.startTimeMs, text = text)
        previousStartMs = cue.startTimeMs
        previousText = text
    }
    return entries
}

private fun String.withoutEdgeMusicNotes(): String {
    return lineSequence()
        .map { it.replace(SubtitleEdgeMusicNotesRegex, "") }
        .filter { it.isNotEmpty() }
        .joinToString("\n")
}
