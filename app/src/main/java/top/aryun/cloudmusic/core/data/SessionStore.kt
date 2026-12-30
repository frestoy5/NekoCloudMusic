package top.aryun.cloudmusic.core.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject
import top.aryun.cloudmusic.core.cache.PageCache
import top.aryun.cloudmusic.core.model.FollowMeta
import top.aryun.cloudmusic.core.model.LocalPlaylist
import top.aryun.cloudmusic.core.model.Song
import top.aryun.cloudmusic.core.model.SongInfoEdit
import top.aryun.cloudmusic.core.model.Source
import top.aryun.cloudmusic.core.net.YouTubeApi

/** 上次播放快照（队列、当前下标、进度毫秒）。 */
data class PlaybackSession(val songs: List<Song>, val index: Int, val positionMs: Long)

/**
 * 应用会话与设置的持久化存储。
 *
 * 保存内容包括：各数据源的登录 Cookie 与昵称、外观模式（跟随系统/白天/黑夜）、
 * 播放行为偏好（音质、自动连播、歌词滚动、音效）等。
 * 使用 [SharedPreferences]，避免引入额外依赖。
 */
class SessionStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    // ---------- 各源登录态 ----------
    // 每个源一组 <source.id>_cookies / _name / _avatar，值语义见 Source。

    /** 指定源的登录 Cookie（JSON 对象字符串）。 */
    private fun cookiesRaw(source: Source): String =
        prefs.getString("${source.id}_cookies", "") ?: ""

    fun cookieMap(source: Source): Map<String, String> = runCatching {
        val root = JSONObject(cookiesRaw(source).ifEmpty { "{}" })
        val out = LinkedHashMap<String, String>()
        val keys = root.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            out[k] = root.optString(k, "")
        }
        out
    }.getOrDefault(emptyMap())

    fun saveCookies(source: Source, cookies: Map<String, String>) {
        val json = JSONObject()
        cookies.forEach { (k, v) -> if (k.isNotBlank()) json.put(k, v) }
        prefs.edit { putString("${source.id}_cookies", json.toString()) }
        if (source == Source.MIGU) miguLoginRevision.value++
    }

    /** 只补写咪咕 uid，不触发菜单/曲库刷新，避免在拉歌单时造成回环。 */
    fun saveResolvedMiguUid(uid: String) {
        if (uid.isBlank()) return
        val map = cookieMap(Source.MIGU).toMutableMap()
        if (map["mg_auth_uid"] == uid) return
        map["mg_auth_uid"] = uid
        val json = JSONObject()
        map.forEach { (k, v) -> if (k.isNotBlank()) json.put(k, v) }
        prefs.edit { putString("${Source.MIGU.id}_cookies", json.toString()) }
    }

    fun displayName(source: Source): String =
        prefs.getString("${source.id}_name", "") ?: ""

    fun saveDisplayName(source: Source, name: String) =
        prefs.edit { putString("${source.id}_name", name) }

    fun avatar(source: Source): String =
        prefs.getString("${source.id}_avatar", "") ?: ""

    fun saveAvatar(source: Source, url: String) =
        prefs.edit { putString("${source.id}_avatar", url) }

    /** 清空该源的登录态（保留设备标识类 Cookie，避免下次重新注册设备）。 */
    fun clearSession(source: Source) {
        // 账号变了，之前缓存的页面数据（歌单 / 收藏 / 推荐）不能继续沿用
        PageCache.clear()
        val keep = cookieMap(source).filterKeys { it !in LOGIN_COOKIE_KEYS }
        if (keep.isEmpty()) {
            prefs.edit {
                remove("${source.id}_cookies")
                remove("${source.id}_name")
                remove("${source.id}_avatar")
            }
        } else {
            saveCookies(source, keep)
            prefs.edit {
                remove("${source.id}_name")
                remove("${source.id}_avatar")
            }
        }
        if (source == Source.MIGU) miguLoginRevision.value++
    }

    fun isLoggedIn(source: Source): Boolean = when (source) {
        Source.NETEASE -> !cookieMap(source)["MUSIC_U"].isNullOrBlank()
        Source.QQ -> {
            val c = cookieMap(source)
            val uin = (c["uin"] ?: c["wxuin"]).orEmpty().filter { it.isDigit() }
            uin.isNotEmpty() && uin != "0" &&
                (!c["qm_keyst"].isNullOrBlank() || !c["qqmusic_key"].isNullOrBlank())
        }
        Source.KUWO -> {
            val c = cookieMap(source)
            !c["userid"].isNullOrBlank() &&
                (!c["sid"].isNullOrBlank() || !c["websid"].isNullOrBlank())
        }
        Source.KUGOU -> {
            val c = cookieMap(source)
            !c["token"].isNullOrBlank() && c["userid"] != null && c["userid"] != "0"
        }
        Source.BILIBILI -> !cookieMap(source)["SESSDATA"].isNullOrBlank()
        // YouTube 登录态在 YouTubeAuthRepository 的加密存储里，不落 SessionStore cookie。
        Source.YOUTUBE -> YouTubeApi.isLoggedIn()
        Source.MIGU -> {
            val c = cookieMap(source)
            !c["pacmtoken"].isNullOrBlank() ||
                !c["mg_auth_pacmtoken"].isNullOrBlank() ||
                !c["mg_auth_utoken"].isNullOrBlank() ||
                !c["migu_music_token"].isNullOrBlank()
        }
        // 本机音乐不需要任何登录态
        Source.LOCAL -> true
    }

    // ---------- 网易云（以下为通用实现的特例，pref key 与历史版本一致） ----------
    var neteaseName: String
        get() = displayName(Source.NETEASE)
        set(value) = saveDisplayName(Source.NETEASE, value)

    var neteaseAvatar: String
        get() = avatar(Source.NETEASE)
        set(value) = saveAvatar(Source.NETEASE, value)

    /** 网易云会员（黑胶 VIP）。 */
    var neteaseVip: Boolean
        get() = prefs.getBoolean(KEY_NETEASE_VIP, false)
        set(value) = prefs.edit { putBoolean(KEY_NETEASE_VIP, value) }

    /** 网易云登录 Cookie（MUSIC_U/__csrf 等），JSON 字符串。 */
    var neteaseCookies: String
        get() = cookiesRaw(Source.NETEASE)
        set(value) = prefs.edit { putString("netease_cookies", value) }

    fun neteaseCookieMap(): Map<String, String> = cookieMap(Source.NETEASE)

    fun saveNeteaseCookies(cookies: Map<String, String>) =
        saveCookies(Source.NETEASE, cookies)

    fun clearNeteaseCookies() {
        // 退出网易云：把页面缓存一并清掉，免得下一个账号看到上一个账号的推荐/歌单
        PageCache.clear()
        neteaseCookies = ""
        neteaseName = ""
        neteaseAvatar = ""
        neteaseVip = false
    }

    val isNeteaseLoggedIn: Boolean
        get() = isLoggedIn(Source.NETEASE)

    /** 当前登录的网易云 userId（缓存，未登录为 0）。 */
    var neteaseUserId: Long
        get() = prefs.getLong(KEY_NETEASE_UID, 0L)
        set(value) = prefs.edit { putLong(KEY_NETEASE_UID, value) }

    /** 已缓存的最近播放曲目 id，离线时兜底展示。 */
    var recentSongIds: String
        get() = prefs.getString(KEY_RECENT_SONG_IDS, "") ?: ""
        set(value) = prefs.edit { putString(KEY_RECENT_SONG_IDS, value) }

    // ---------- 曲库：最近播放 / 本地音频 ----------

    /** 最近播放的**完整**曲目（JSON，最新在前，最多 [RECENT_LIMIT] 首）。 */
    fun readRecentSongs(): List<Song> = JsonCodecs.songsFromJson(recentSongsRaw).map { applySongInfoEdit(it) }

    /** 最近播放的本机标星，不改变平台收藏或播放顺序。 */
    var historyStars: Set<String>
        get() = prefs.getStringSet(KEY_HISTORY_STARS, emptySet()).orEmpty().toSet()
        set(value) = prefs.edit { putStringSet(KEY_HISTORY_STARS, value) }

    /** 记录一次播放，去重后置顶并截断到上限。 */
    fun pushRecentSong(song: Song) {
        val list = (listOf(song) + readRecentSongs().filterNot { it.key == song.key })
            .take(RECENT_LIMIT)
        // 落盘时还原成源站原始信息：读取时再套编辑，「恢复原信息」才能真正还原
        recentSongsRaw = JsonCodecs.songsToJson(list.map { stripSongInfoEdit(it) })
        // 旧的 id 列表仍写一份，保持兼容
        recentSongIds = list.joinToString(",") { it.key }
    }

    /** 已经落盘到本地的曲目（JSON），曲库「本地」页据此列出。 */
    fun readDownloadedSongs(): List<Song> = JsonCodecs.songsFromJson(downloadedRaw).map { applySongInfoEdit(it) }

    /** 追加一首本地音频对应的曲目，按 [Song.key] 去重。 */
    fun pushDownloadedSong(song: Song) {
        downloadedRaw = JsonCodecs.songsToJson(
            (listOf(song) + readDownloadedSongs().filterNot { it.key == song.key })
                .take(DOWNLOAD_LIMIT)
                .map { stripSongInfoEdit(it) },
        )
    }

    /** 移除已从缓存中删除的曲目。 */
    fun removeDownloadedSong(key: String) {
        downloadedRaw = JsonCodecs.songsToJson(readDownloadedSongs().filterNot { it.key == key })
    }

    // ---------- 曲库 → 本地收藏 / 本地歌单 ----------

    /** 本地收藏、本地歌单一有改动就自增，让曲库页面在返回时重新读盘。 */
    val localLibraryRevision = MutableStateFlow(0)

    private fun bumpLocalLibrary() {
        localLibraryRevision.value++
    }

    /** 所有音源都可以被「收藏到本地」；这里只保存曲目索引，播放时仍走在线取链或本地缓存。 */
    fun readLocalFavorites(): List<Song> =
        JsonCodecs.songsFromJson(localFavoritesRaw).map { applySongInfoEdit(it) }

    fun isLocalFavorite(key: String): Boolean = readLocalFavorites().any { it.key == key }

    fun addLocalFavorite(song: Song): Boolean {
        val current = readLocalFavorites()
        if (current.any { it.key == song.key }) return false
        localFavoritesRaw = JsonCodecs.songsToJson(listOf(song) + current)
        bumpLocalLibrary()
        return true
    }

    fun removeLocalFavorite(key: String): Boolean {
        val current = readLocalFavorites()
        val next = current.filterNot { it.key == key }
        if (next.size == current.size) return false
        localFavoritesRaw = JsonCodecs.songsToJson(next)
        bumpLocalLibrary()
        return true
    }

    /** 导入本地收藏，按 [Song.key] 去重；返回实际新增数量。 */
    fun importLocalFavorites(songs: List<Song>): Int {
        val current = readLocalFavorites().toMutableList()
        val keys = current.mapTo(HashSet()) { it.key }
        var added = 0
        songs.forEach { song ->
            if (keys.add(song.key)) {
                current.add(song)
                added++
            }
        }
        if (added > 0) {
            localFavoritesRaw = JsonCodecs.songsToJson(current)
            bumpLocalLibrary()
        }
        return added
    }

    fun readLocalPlaylists(): List<LocalPlaylist> =
        JsonCodecs.localPlaylistsFromJson(localPlaylistsRaw).map { playlist ->
            playlist.copy(songs = playlist.songs.map { applySongInfoEdit(it) })
        }

    fun createLocalPlaylist(name: String): LocalPlaylist {
        val now = System.currentTimeMillis()
        val playlist = LocalPlaylist(
            id = "lp_" + now.toString(36) + "_" + (1000..9999).random(),
            name = name.trim().ifBlank { "新建歌单" },
            createdAt = now,
            updatedAt = now,
        )
        writeLocalPlaylists(readLocalPlaylists() + playlist)
        return playlist
    }

    fun renameLocalPlaylist(id: String, name: String): LocalPlaylist? {
        val trimmed = name.trim().ifBlank { return null }
        val all = readLocalPlaylists()
        val index = all.indexOfFirst { it.id == id }
        if (index < 0) return null
        val updated = all[index].copy(name = trimmed, updatedAt = System.currentTimeMillis())
        writeLocalPlaylists(all.toMutableList().also { it[index] = updated })
        return updated
    }

    /** 把歌曲加入本地歌单，按 [Song.key] 去重；返回更新后的歌单。 */
    fun addSongsToLocalPlaylist(id: String, songs: List<Song>): LocalPlaylist? {
        val all = readLocalPlaylists()
        val index = all.indexOfFirst { it.id == id }
        if (index < 0) return null
        val playlist = all[index]
        val existing = playlist.songs.mapTo(HashSet()) { it.key }
        val merged = playlist.songs + songs.filter { existing.add(it.key) }
        val updated = playlist.copy(songs = merged, updatedAt = System.currentTimeMillis())
        writeLocalPlaylists(all.toMutableList().also { it[index] = updated })
        return updated
    }

    fun removeSongFromLocalPlaylist(id: String, key: String): LocalPlaylist? {
        val all = readLocalPlaylists()
        val index = all.indexOfFirst { it.id == id }
        if (index < 0) return null
        val playlist = all[index]
        val updated = playlist.copy(
            songs = playlist.songs.filterNot { it.key == key },
            updatedAt = System.currentTimeMillis(),
        )
        writeLocalPlaylists(all.toMutableList().also { it[index] = updated })
        return updated
    }

    fun deleteLocalPlaylist(id: String): Boolean {
        val all = readLocalPlaylists()
        val next = all.filterNot { it.id == id }
        if (next.size == all.size) return false
        writeLocalPlaylists(next)
        return true
    }

    /** 导入本地歌单：同 id 覆盖，新 id 追加；返回实际写入数量。 */
    fun importLocalPlaylists(playlists: List<LocalPlaylist>): Int {
        if (playlists.isEmpty()) return 0
        val current = readLocalPlaylists().toMutableList()
        playlists.forEach { incoming ->
            val index = current.indexOfFirst { it.id == incoming.id }
            if (index < 0) {
                current.add(incoming)
            } else {
                current[index] = incoming
            }
        }
        writeLocalPlaylists(current)
        return playlists.size
    }

    private fun writeLocalPlaylists(playlists: List<LocalPlaylist>) {
        localPlaylistsRaw = JsonCodecs.localPlaylistsToJson(playlists)
        bumpLocalLibrary()
    }

    private var localFavoritesRaw: String
        get() = prefs.getString(KEY_LOCAL_FAVORITES, "") ?: ""
        set(value) = prefs.edit { putString(KEY_LOCAL_FAVORITES, value) }

    private var localPlaylistsRaw: String
        get() = prefs.getString(KEY_LOCAL_PLAYLISTS, "") ?: ""
        set(value) = prefs.edit { putString(KEY_LOCAL_PLAYLISTS, value) }

    private var recentSongsRaw: String
        get() = prefs.getString(KEY_RECENT_SONGS, "") ?: ""
        set(value) = prefs.edit { putString(KEY_RECENT_SONGS, value) }

    private var downloadedRaw: String
        get() = prefs.getString(KEY_DOWNLOADED_SONGS, "") ?: ""
        set(value) = prefs.edit { putString(KEY_DOWNLOADED_SONGS, value) }

    // ---------- 曲库 → 本地：扫描进来的本机音乐（只存清单，文件仍在系统 MediaStore 里） ----------

    /** 「扫描歌曲」得到的本机音乐清单。文件本身不归我们管，这里只记哪些要展示。 */
    fun readScannedSongs(): List<Song> = JsonCodecs.songsFromJson(scannedRaw)

    fun writeScannedSongs(songs: List<Song>) {
        scannedRaw = JsonCodecs.songsToJson(songs)
    }

    private var scannedRaw: String
        get() = prefs.getString(KEY_SCANNED_SONGS, "") ?: ""
        set(value) = prefs.edit { putString(KEY_SCANNED_SONGS, value) }

    // ---------- 曲目信息手工编辑（播放页「编辑歌曲信息」） ----------

    /** 某曲目手工编辑过的信息；没编辑过返回 null。 */
    fun songInfoEdit(key: String): SongInfoEdit? = songInfoEdits()[key]

    /** 写入某曲目的编辑信息；传 null 表示撤销编辑、还原源站给的信息。 */
    fun saveSongInfoEdit(key: String, edit: SongInfoEdit?) {
        val map = songInfoEdits().toMutableMap()
        if (edit == null) map.remove(key) else map[key] = edit
        val root = JSONObject()
        map.forEach { (k, e) ->
            root.put(k, JSONObject().apply {
                put("name", e.name)
                put("artist", e.artist)
                put("cover", e.cover)
                put("baseName", e.baseName)
                put("baseArtist", e.baseArtist)
                put("baseCover", e.baseCover)
            })
        }
        songInfoEditsRaw = if (root.length() == 0) "" else root.toString()
        songInfoEditsCache = map
    }

    /**
     * 把手工编辑套到曲目上；没编辑过原样返回。
     * 编辑过的字段留空时回退到编辑前的原始值，避免出现空歌名。
     */
    fun applySongInfoEdit(song: Song): Song {
        val e = songInfoEdits()[song.key] ?: return song
        return song.copy(
            name = e.name.ifBlank { e.baseName.ifBlank { song.name } },
            artist = e.artist.ifBlank { e.baseArtist.ifBlank { song.artist } },
            cover = e.cover.ifBlank { e.baseCover.ifBlank { song.cover } },
        )
    }

    /**
     * 落盘前把编辑抹掉、还原成源站原始信息：存储里永远是原始值，读取时再套编辑。
     * 这样撤销编辑后列表 / 队列能真正还原，不会残留改过的字。
     */
    private fun stripSongInfoEdit(song: Song): Song {
        val e = songInfoEdits()[song.key] ?: return song
        return song.copy(
            name = e.baseName.ifBlank { song.name },
            artist = e.baseArtist.ifBlank { song.artist },
            cover = e.baseCover.ifBlank { song.cover },
        )
    }

    /** 解析一次后缓存：列表批量套用编辑时不必每首歌都读一遍 JSON。 */
    private fun songInfoEdits(): Map<String, SongInfoEdit> {
        songInfoEditsCache?.let { return it }
        val parsed = runCatching {
            val root = JSONObject(songInfoEditsRaw.ifEmpty { "{}" })
            root.keys().asSequence().mapNotNull { key ->
                val o = root.optJSONObject(key) ?: return@mapNotNull null
                key to SongInfoEdit(
                    name = o.optString("name"),
                    artist = o.optString("artist"),
                    cover = o.optString("cover"),
                    baseName = o.optString("baseName"),
                    baseArtist = o.optString("baseArtist"),
                    baseCover = o.optString("baseCover"),
                )
            }.toMap()
        }.getOrDefault(emptyMap())
        songInfoEditsCache = parsed
        return parsed
    }

    @Volatile
    private var songInfoEditsCache: Map<String, SongInfoEdit>? = null

    private var songInfoEditsRaw: String
        get() = prefs.getString(KEY_SONG_INFO_EDITS, "") ?: ""
        set(value) = prefs.edit { putString(KEY_SONG_INFO_EDITS, value) }

    // ---------- 跨源跟随取到的封面 / 歌手 ----------

    /** 某曲目在跟随源里匹配到的展示信息；没开跟随或还没匹配到则为 null。 */
    fun followMeta(key: String): FollowMeta? {
        val wanted = metadataFollow
        if (wanted == FOLLOW_OFF) return null
        val meta = followMetas()[key] ?: return null
        return when (wanted) {
            FOLLOW_AUTO -> meta.takeIf { it.source in FOLLOW_AUTO_SOURCES }
            else -> meta.takeIf { it.source == wanted }
        }
    }

    /**
     * 清掉某首歌的跟随结果。从指定源切到「自动」时用：自动模式应按
     * 网易云→酷狗→B站→QQ 的优先级重新挑，而不是沿用旧的单一来源结果。
     */
    fun clearFollowMeta(key: String) {
        val map = followMetas().toMutableMap()
        if (map.remove(key) == null) return
        val root = JSONObject()
        map.forEach { (k, m) ->
            root.put(k, JSONObject().apply {
                put("cover", m.cover)
                put("artist", m.artist)
                put("source", m.source)
            })
        }
        followMetaRaw = root.toString()
        followMetaCache = map
    }

    /** 写入跨源匹配到的封面 / 歌手（只留最近若干条，防止长期播放撑大偏好）。 */
    fun saveFollowMeta(key: String, meta: FollowMeta) {
        val map = followMetas().toMutableMap()
        map[key] = meta
        while (map.size > FOLLOW_META_LIMIT) {
            val oldest = map.entries.firstOrNull()?.key ?: break
            map.remove(oldest)
        }
        val root = JSONObject()
        map.forEach { (k, m) ->
            root.put(k, JSONObject().apply {
                put("cover", m.cover)
                put("artist", m.artist)
                put("source", m.source)
            })
        }
        followMetaRaw = root.toString()
        followMetaCache = map
    }

    /**
     * 把跟随源的封面/歌手套到曲目上；没开跟随或没匹配到就原样返回。
     * 用户手工编辑过的字段优先级更高，仍显示编辑值，不被跟随源盖掉。
     * 播放状态每次刷新都会走这里，必须零成本：读内存缓存，不碰磁盘。
     */
    fun applyFollowMeta(song: Song): Song {
        val meta = followMeta(song.key) ?: return song
        val edit = songInfoEdits()[song.key]
        return song.copy(
            cover = if (edit != null && edit.cover != edit.baseCover) {
                song.cover
            } else {
                meta.cover.ifBlank { song.cover }
            },
            artist = if (edit != null && edit.artist != edit.baseArtist) {
                song.artist
            } else {
                meta.artist.ifBlank { song.artist }
            },
        )
    }

    private fun followMetas(): Map<String, FollowMeta> {
        followMetaCache?.let { return it }
        val parsed = runCatching {
            val root = JSONObject(followMetaRaw.ifEmpty { "{}" })
            root.keys().asSequence().mapNotNull { key ->
                val o = root.optJSONObject(key) ?: return@mapNotNull null
                key to FollowMeta(
                    cover = o.optString("cover"),
                    artist = o.optString("artist"),
                    source = o.optString("source"),
                )
            }.toMap()
        }.getOrDefault(emptyMap())
        followMetaCache = parsed
        return parsed
    }

    @Volatile
    private var followMetaCache: Map<String, FollowMeta>? = null

    private var followMetaRaw: String
        get() = prefs.getString(KEY_FOLLOW_META, "") ?: ""
        set(value) = prefs.edit { putString(KEY_FOLLOW_META, value) }

    // ---------- 离线缓存 ----------
    /** 读取列表数据的 JSON 快照（歌单等），离线时兜底。 */
    fun cacheGet(key: String): String = prefs.getString("cache_$key", "") ?: ""

    /** 写入列表 JSON 快照；单条过大时放弃，防止 SharedPreferences 膨胀。 */
    fun cachePut(key: String, value: String) {
        if (value.length > MAX_CACHE_CHARS) return
        prefs.edit { putString("cache_$key", value) }
    }

    // ---------- 播放会话（上次播放进度） ----------
    /** 保存队列快照（仅在队列变化时调用，避免高频重写大 JSON）。 */
    fun savePlaybackQueue(songs: List<Song>) {
        if (songs.isEmpty()) return
        // 存原始信息，读取时套编辑，撤销编辑后恢复出来的队列才是干净的
        prefs.edit { putString(KEY_LAST_QUEUE, JsonCodecs.songsToJson(songs.map { stripSongInfoEdit(it) })) }
    }

    /** 更新播放下标与进度（高频调用，只写两个标量，不重写队列）。 */
    fun savePlaybackProgress(index: Int, positionMs: Long) {
        if (index < 0) return
        prefs.edit {
            putInt(KEY_LAST_INDEX, index)
            putLong(KEY_LAST_POSITION, positionMs.coerceAtLeast(0L))
        }
    }

    /** 读取播放快照；无有效快照时返回 null。 */
    fun loadPlaybackSession(): PlaybackSession? {
        val songs = JsonCodecs.songsFromJson(prefs.getString(KEY_LAST_QUEUE, "").orEmpty())
            .map { applySongInfoEdit(it) }
        if (songs.isEmpty()) return null
        return PlaybackSession(
            songs = songs,
            index = prefs.getInt(KEY_LAST_INDEX, 0).coerceIn(0, songs.size - 1),
            positionMs = prefs.getLong(KEY_LAST_POSITION, 0L).coerceAtLeast(0L),
        )
    }

    // ---------- 外观 ----------
    var useMiuix: Boolean
        get() = prefs.getBoolean(KEY_MIUIX, false)
        set(value) = prefs.edit { putBoolean(KEY_MIUIX, value) }

    /** 外观模式：system（跟随系统深色）/ light（白天）/ dark（黑夜）。 */
    var themeMode: String
        get() = prefs.getString(KEY_THEME_MODE, "system") ?: "system"
        set(value) = prefs.edit { putString(KEY_THEME_MODE, value) }

    /**
     * 界面语言：system（跟随系统）/ zh / ja / en，取值见 [top.aryun.cloudmusic.util.AppLocale]。
     *
     * 这里只负责落盘，与 [themeMode] 同一套读写；真正套 Locale 是在
     * `MainActivity.attachBaseContext` 里由 AppLocale 完成的——
     * 资源必须在 Context 建立时就定下来，所以语言**不能**像主题那样即时热切换，
     * 改完要重建 Activity 才会重包 Context。
     */
    var language: String
        get() = prefs.getString(KEY_LANGUAGE, KEY_LANGUAGE_DEFAULT) ?: KEY_LANGUAGE_DEFAULT
        set(value) = prefs.edit { putString(KEY_LANGUAGE, value) }

    /** 当前应用图标预设 id（设置 → 主题 → 应用图标）。 */
    var appIcon: String
        get() = prefs.getString(KEY_APP_ICON, "classic") ?: "classic"
        set(value) = prefs.edit { putString(KEY_APP_ICON, value) }

    /** 是否在桌面快捷方式使用自选图片。内置桌面图标仍由 [appIcon] 决定。 */
    var appIconUseCustom: Boolean
        get() = prefs.getBoolean(KEY_APP_ICON_USE_CUSTOM, false)
        set(value) = prefs.edit { putBoolean(KEY_APP_ICON_USE_CUSTOM, value) }

    /**
     * 屏幕方向：auto（跟随手机方向传感器，默认）/ portrait（竖屏）/ landscape（横屏）。
     * 手机想用平板那样的横屏排版，或平板上锁竖屏，都从设置 → 主题这里切。
     */
    var screenOrientation: String
        get() = prefs.getString(KEY_SCREEN_ORIENTATION, "auto") ?: "auto"
        set(value) = prefs.edit { putString(KEY_SCREEN_ORIENTATION, value) }

    // ---------- 直播间播放/弹幕偏好（PiliPlus 同款设置项） ----------
    /** 直播画面上的飘屏弹幕开关；聊天列表不受它影响。 */
    var liveDanmakuEnabled: Boolean
        get() = prefs.getBoolean(KEY_LIVE_DANMAKU_ENABLED, true)
        set(value) = prefs.edit { putBoolean(KEY_LIVE_DANMAKU_ENABLED, value) }

    /** 飘屏弹幕不透明度 0.2 ~ 1。 */
    var liveDanmakuOpacity: Float
        get() = prefs.getFloat(KEY_LIVE_DANMAKU_OPACITY, 1f).coerceIn(0.2f, 1f)
        set(value) = prefs.edit { putFloat(KEY_LIVE_DANMAKU_OPACITY, value.coerceIn(0.2f, 1f)) }

    /** 飘屏弹幕字号倍数 0.7 ~ 1.6。 */
    var liveDanmakuFontScale: Float
        get() = prefs.getFloat(KEY_LIVE_DANMAKU_FONT_SCALE, 1f).coerceIn(0.7f, 1.6f)
        set(value) = prefs.edit {
            putFloat(KEY_LIVE_DANMAKU_FONT_SCALE, value.coerceIn(0.7f, 1.6f))
        }

    /** 飘屏弹幕占用画面高度比例 0.2 ~ 0.8。 */
    var liveDanmakuShowArea: Float
        get() = prefs.getFloat(KEY_LIVE_DANMAKU_AREA, 0.5f).coerceIn(0.2f, 0.8f)
        set(value) = prefs.edit {
            putFloat(KEY_LIVE_DANMAKU_AREA, value.coerceIn(0.2f, 0.8f))
        }

    /** 飘屏弹幕速度倍数 0.6 ~ 1.8（数值越大越快）。 */
    var liveDanmakuSpeed: Float
        get() = prefs.getFloat(KEY_LIVE_DANMAKU_SPEED, 1f).coerceIn(0.6f, 1.8f)
        set(value) = prefs.edit {
            putFloat(KEY_LIVE_DANMAKU_SPEED, value.coerceIn(0.6f, 1.8f))
        }

    /** 屏蔽彩色弹幕（只保留白色弹幕飘过画面）。 */
    var liveBlockColorful: Boolean
        get() = prefs.getBoolean(KEY_LIVE_BLOCK_COLORFUL, false)
        set(value) = prefs.edit { putBoolean(KEY_LIVE_BLOCK_COLORFUL, value) }

    /** 按类型屏蔽飘屏弹幕。 */
    var liveBlockScroll: Boolean
        get() = prefs.getBoolean(KEY_LIVE_BLOCK_SCROLL, false)
        set(value) = prefs.edit { putBoolean(KEY_LIVE_BLOCK_SCROLL, value) }

    var liveBlockTop: Boolean
        get() = prefs.getBoolean(KEY_LIVE_BLOCK_TOP, false)
        set(value) = prefs.edit { putBoolean(KEY_LIVE_BLOCK_TOP, value) }

    var liveBlockBottom: Boolean
        get() = prefs.getBoolean(KEY_LIVE_BLOCK_BOTTOM, false)
        set(value) = prefs.edit { putBoolean(KEY_LIVE_BLOCK_BOTTOM, value) }

    /** 直播退到后台是否继续播放（默认关，省流量也省电）。 */
    var liveBackgroundPlay: Boolean
        get() = prefs.getBoolean(KEY_LIVE_BACKGROUND_PLAY, false)
        set(value) = prefs.edit { putBoolean(KEY_LIVE_BACKGROUND_PLAY, value) }

    /** 直播仅播放音频（仍保留画面区域，方便随时切回）。 */
    var liveOnlyAudio: Boolean
        get() = prefs.getBoolean(KEY_LIVE_ONLY_AUDIO, false)
        set(value) = prefs.edit { putBoolean(KEY_LIVE_ONLY_AUDIO, value) }

    /**
     * 界面大小：整套界面尺寸的倍数（1f 为默认）。
     * 在 Compose 根上缩放 Density 实现，dp 全部按倍数走，系统字体设置不受影响。
     */
    var uiScale: Float
        get() = prefs.getFloat(KEY_UI_SCALE, 1f).coerceIn(UI_SCALE_MIN, UI_SCALE_MAX)
        set(value) = prefs.edit { putFloat(KEY_UI_SCALE, value.coerceIn(UI_SCALE_MIN, UI_SCALE_MAX)) }

    /**
     * 字体大小：文字的倍数（1f 为默认）。
     * 缩放的是 sp → px 的换算，只影响字号，控件尺寸保持不变。
     */
    var fontScale: Float
        get() = prefs.getFloat(KEY_FONT_SCALE, 1f).coerceIn(FONT_SCALE_MIN, FONT_SCALE_MAX)
        set(value) = prefs.edit { putFloat(KEY_FONT_SCALE, value.coerceIn(FONT_SCALE_MIN, FONT_SCALE_MAX)) }

    // ---------- 底栏净化（隐藏不常用入口） ----------
    /** 底栏入口开关改变时自增，让 App 根部的底部导航立刻重排。 */
    val navSettingsRevision = MutableStateFlow(0)

    /** 咪咕登录 / 退出时自增，曲库的咪咕标签据此重新拉取用户歌单。 */
    val miguLoginRevision = MutableStateFlow(0)

    /** 净化里的网络代理提示开关变更时自增。 */
    val proxyPromptRevision = MutableStateFlow(0)

    /** 是否在检测到代理 / VPN 时提醒搜索可能变慢。 */
    var proxyPromptEnabled: Boolean
        get() = prefs.getBoolean(KEY_PROXY_PROMPT_ENABLED, true)
        set(value) {
            prefs.edit { putBoolean(KEY_PROXY_PROMPT_ENABLED, value) }
            proxyPromptRevision.value++
        }

    var hideNavHome: Boolean
        get() = prefs.getBoolean(KEY_HIDE_NAV_HOME, false)
        set(value) {
            prefs.edit { putBoolean(KEY_HIDE_NAV_HOME, value) }
            navSettingsRevision.value++
        }

    var hideNavAnime: Boolean
        get() = prefs.getBoolean(KEY_HIDE_NAV_ANIME, false)
        set(value) {
            prefs.edit { putBoolean(KEY_HIDE_NAV_ANIME, value) }
            navSettingsRevision.value += 1
        }

    var hideNavDynamic: Boolean
        get() = prefs.getBoolean(KEY_HIDE_NAV_DYNAMIC, false)
        set(value) {
            prefs.edit { putBoolean(KEY_HIDE_NAV_DYNAMIC, value) }
            navSettingsRevision.value++
        }

    var hideNavLibrary: Boolean
        get() = prefs.getBoolean(KEY_HIDE_NAV_LIBRARY, false)
        set(value) {
            prefs.edit { putBoolean(KEY_HIDE_NAV_LIBRARY, value) }
            navSettingsRevision.value++
        }

    var hideNavSettings: Boolean
        get() = prefs.getBoolean(KEY_HIDE_NAV_SETTINGS, false)
        set(value) {
            prefs.edit { putBoolean(KEY_HIDE_NAV_SETTINGS, value) }
            navSettingsRevision.value++
        }

    /**
     * 液态玻璃底栏（AndroidLiquidGlass / Backdrop 的 drawBackdrop 效果）。
     * 默认开启，关闭后使用标准 NavigationBar；切换后立即生效。
     */
    var liquidGlassBottomBar: Boolean
        get() = prefs.getBoolean(KEY_LIQUID_GLASS_NAV, true)
        set(value) {
            prefs.edit { putBoolean(KEY_LIQUID_GLASS_NAV, value) }
            navSettingsRevision.value++
        }

    // ---------- 欢迎界面 ----------
    var onboardingDone: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_DONE, false)
        set(value) = prefs.edit { putBoolean(KEY_ONBOARDING_DONE, value) }

    /** 是否已经同意软件使用协议；首次安装或升级到带协议版本时重新确认。 */
    var agreementAccepted: Boolean
        get() = prefs.getBoolean(KEY_AGREEMENT_ACCEPTED, false)
        set(value) = prefs.edit { putBoolean(KEY_AGREEMENT_ACCEPTED, value) }

    // ---------- 酷狗概念版每日会员 ----------
    /** 自动领取开关：默认开启，登录酷狗概念版后每日领取一次。 */
    var kugouAutoClaimVip: Boolean
        get() = prefs.getBoolean(KEY_KUGOU_AUTO_CLAIM_VIP, true)
        set(value) = prefs.edit { putBoolean(KEY_KUGOU_AUTO_CLAIM_VIP, value) }

    var kugouVipLastRunKey: String
        get() = prefs.getString(KEY_KUGOU_VIP_LAST_RUN_KEY, "") ?: ""
        set(value) = prefs.edit { putString(KEY_KUGOU_VIP_LAST_RUN_KEY, value) }

    var kugouVipLastStatus: String
        get() = prefs.getString(KEY_KUGOU_VIP_LAST_STATUS, "") ?: ""
        set(value) = prefs.edit { putString(KEY_KUGOU_VIP_LAST_STATUS, value) }

    var kugouVipLastMessage: String
        get() = prefs.getString(KEY_KUGOU_VIP_LAST_MESSAGE, "") ?: ""
        set(value) = prefs.edit { putString(KEY_KUGOU_VIP_LAST_MESSAGE, value) }

    var kugouVipLastTime: Long
        get() = prefs.getLong(KEY_KUGOU_VIP_LAST_TIME, 0L)
        set(value) = prefs.edit { putLong(KEY_KUGOU_VIP_LAST_TIME, value) }

    var kugouVipActive: Boolean
        get() = prefs.getBoolean(KEY_KUGOU_VIP_ACTIVE, false)
        set(value) = prefs.edit { putBoolean(KEY_KUGOU_VIP_ACTIVE, value) }

    var kugouVipType: String
        get() = prefs.getString(KEY_KUGOU_VIP_TYPE, "") ?: ""
        set(value) = prefs.edit { putString(KEY_KUGOU_VIP_TYPE, value) }

    var kugouVipEndTime: String
        get() = prefs.getString(KEY_KUGOU_VIP_END_TIME, "") ?: ""
        set(value) = prefs.edit { putString(KEY_KUGOU_VIP_END_TIME, value) }

    // ---------- 网络探测 ----------
    /**
     * 首页网络徽标的刷新间隔（秒）：0.01（几乎连续探测）~ 999。
     * 越小刷新越快、耗电流量越多，改动下一次轮询即生效。
     */
    var netRefreshSec: Float
        get() = prefs.getFloat(KEY_NET_REFRESH_SEC, NET_REFRESH_DEFAULT).coerceIn(NET_REFRESH_MIN, NET_REFRESH_MAX)
        set(value) = prefs.edit { putFloat(KEY_NET_REFRESH_SEC, value.coerceIn(NET_REFRESH_MIN, NET_REFRESH_MAX)) }

    /**
     * 单次延迟探测的超时（毫秒）：调大后慢网下不容易被判成「未连接」，调小则更快出结果。
     */
    var netProbeTimeoutMs: Int
        get() = prefs.getInt(KEY_NET_PROBE_TIMEOUT_MS, NET_PROBE_TIMEOUT_DEFAULT)
            .coerceIn(NET_PROBE_TIMEOUT_MIN, NET_PROBE_TIMEOUT_MAX)
        set(value) = prefs.edit {
            putInt(KEY_NET_PROBE_TIMEOUT_MS, value.coerceIn(NET_PROBE_TIMEOUT_MIN, NET_PROBE_TIMEOUT_MAX))
        }

    // ---------- Hook（Xposed 拓展） ----------
    /**
     * 系统设置入口：在系统设置首页显示本应用的入口（由 Xposed 侧注入）。
     * 取值与 UI 摆放参考 HyperIsland 的「设置 → Hook拓展 → 系统设置」。
     */
    var hookSettingsEntry: Boolean
        get() = prefs.getBoolean(KEY_HOOK_SETTINGS_ENTRY, true)
        set(value) = prefs.edit { putBoolean(KEY_HOOK_SETTINGS_ENTRY, value) }

    /** 系统设置入口是否与位置锚点归入同一栏目。 */
    var hookSettingsSameGroup: Boolean
        get() = prefs.getBoolean(KEY_HOOK_SETTINGS_SAME_GROUP, true)
        set(value) = prefs.edit { putBoolean(KEY_HOOK_SETTINGS_SAME_GROUP, value) }

    /** 系统设置入口位置：top（顶部，默认）/ middle（中部）/ bottom（底部），常量见 companion。 */
    var hookSettingsPosition: String
        get() = prefs.getString(KEY_HOOK_SETTINGS_POSITION, HOOK_POSITION_TOP) ?: HOOK_POSITION_TOP
        set(value) = prefs.edit { putString(KEY_HOOK_SETTINGS_POSITION, value) }

    /** 系统设置入口图标样式：default（默认）/ outline（描边），常量见 companion。 */
    var hookSettingsIconStyle: String
        get() = prefs.getString(KEY_HOOK_SETTINGS_ICON_STYLE, HOOK_ICON_DEFAULT) ?: HOOK_ICON_DEFAULT
        set(value) = prefs.edit { putString(KEY_HOOK_SETTINGS_ICON_STYLE, value) }

    // ---------- 播放行为 ----------
    /** 播放音质：standard / higher / exhigh（默认）/ lossless / hires。 */
    var playQuality: String
        get() = prefs.getString(KEY_PLAY_QUALITY, "exhigh") ?: "exhigh"
        set(value) = prefs.edit { putString(KEY_PLAY_QUALITY, value) }

    /** 酷狗音质：auto（按阶梯试探，默认）/ 128 / 320 / flac / high / super。 */
    var kugouQuality: String
        get() = prefs.getString(KEY_KUGOU_QUALITY, "auto") ?: "auto"
        set(value) = prefs.edit { putString(KEY_KUGOU_QUALITY, value) }

    /** 哔哩哔哩音质：auto（最高带宽，默认）/ 64 / 132 / 192（对应 dash audio id 30216/30232/30280）。 */
    var biliQuality: String
        get() = prefs.getString(KEY_BILI_QUALITY, "auto") ?: "auto"
        set(value) = prefs.edit { putString(KEY_BILI_QUALITY, value) }

    /** QQ 音质：auto / 128 / 320 / lossless / hires。 */
    var qqQuality: String
        get() = prefs.getString(KEY_QQ_QUALITY, "auto") ?: "auto"
        set(value) = prefs.edit { putString(KEY_QQ_QUALITY, value) }

    /** 酷我音质：auto / 128 / 320 / lossless。 */
    var kuwoQuality: String
        get() = prefs.getString(KEY_KUWO_QUALITY, "auto") ?: "auto"
        set(value) = prefs.edit { putString(KEY_KUWO_QUALITY, value) }

    // ---------- YouTube ----------
    /**
     * YouTube 总开关（设置里的 YouTube 开关，默认开启）。
     * 关闭时由 YouTubeFeatureGate 拒绝 YouTube 请求并停掉后台会话轮换 Worker。
     */
    var youtubeEnabled: Boolean
        get() = prefs.getBoolean(KEY_YOUTUBE_ENABLED, true)
        set(value) = prefs.edit { putBoolean(KEY_YOUTUBE_ENABLED, value) }

    /** YouTube 音质：fork 默认 high（低/中/高/极高），空串表示跟随播放层默认。 */
    var youtubeQuality: String
        get() = prefs.getString(KEY_YOUTUBE_QUALITY, "high") ?: "high"
        set(value) = prefs.edit { putString(KEY_YOUTUBE_QUALITY, value) }

    /**
     * YouTube 取链来源偏好：automatic（默认）/ visionos / android_vr / web_remix /
     * tv_html5 / web_creator，决定 /youtubei/v1/player 优先用哪个客户端。
     */
    var youtubePlaybackSourcePreference: String
        get() = prefs.getString(KEY_YOUTUBE_PLAYBACK_SOURCE, "automatic") ?: "automatic"
        set(value) = prefs.edit { putString(KEY_YOUTUBE_PLAYBACK_SOURCE, value) }

    /** 列表播完是否自动连播下一首。 */
    var autoPlayNext: Boolean
        get() = prefs.getBoolean(KEY_AUTO_PLAY_NEXT, true)
        set(value) = prefs.edit { putBoolean(KEY_AUTO_PLAY_NEXT, value) }

    /**
     * 当前源取不到播放链接时，是否自动去其它源按歌名+歌手找同一首。
     * 顺序固定为 网易云 → 酷狗 → 哔哩哔哩，从当前源之后接着找。
     */
    var autoSourceFallback: Boolean
        get() = prefs.getBoolean(KEY_AUTO_SOURCE_FALLBACK, true)
        set(value) = prefs.edit { putBoolean(KEY_AUTO_SOURCE_FALLBACK, value) }

    /**
     * 跨源跟随元数据：off（关闭）/ auto（按网易云→酷狗→B站→QQ 依次找）/
     * netease / kugou / bilibili / qq。
     * 选了某个源后，播放页与迷你条的封面、歌手、歌词优先取自该源（按歌名+歌手+时长匹配）。
     * 歌词另有兜底：本源取不到时本来就会自动去另一源补，与这个设置无关。
     */
    var metadataFollow: String
        get() = prefs.getString(KEY_METADATA_FOLLOW, FOLLOW_OFF) ?: FOLLOW_OFF
        set(value) = prefs.edit { putString(KEY_METADATA_FOLLOW, value) }

    /** 打开 App 时是否自动接着上次的队列继续播放（默认停在暂停态）。 */
    var autoPlayOnLaunch: Boolean
        get() = prefs.getBoolean(KEY_AUTO_PLAY_ON_LAUNCH, false)
        set(value) = prefs.edit { putBoolean(KEY_AUTO_PLAY_ON_LAUNCH, value) }

    /** 播放过就自动落盘（下次直接读本地文件，不走网络）。关掉后只有手动下载才写盘。 */
    var autoCacheAudio: Boolean
        get() = prefs.getBoolean(KEY_AUTO_CACHE_AUDIO, true)
        set(value) = prefs.edit { putBoolean(KEY_AUTO_CACHE_AUDIO, value) }

    /**
     * 音频缓存目录：空串表示用默认的应用缓存目录 `cacheDir/audio`；
     * 否则是用户在「设置 → 存储与缓存 → 存储文件管理」里选中的 SAF tree uri。
     * 换目录不搬老文件：老文件仍留在原目录，只是新缓存写到新目录。
     */
    var audioCacheDirUri: String
        get() = prefs.getString(KEY_AUDIO_CACHE_DIR, "") ?: ""
        set(value) = prefs.edit { putString(KEY_AUDIO_CACHE_DIR, value) }

    /**
     * 自定义缓存容量上限（字节）。0 表示没设置，沿用 AudioCache 默认的 800MB 上限；
     * 超限时仍按最后修改时间淘汰最旧的文件。
     */
    var audioCacheLimitBytes: Long
        get() = prefs.getLong(KEY_AUDIO_CACHE_LIMIT, 0L).coerceAtLeast(0L)
        set(value) = prefs.edit { putLong(KEY_AUDIO_CACHE_LIMIT, value.coerceAtLeast(0L)) }

    /**
     * 长时长播放确认：开着的时候，时长达到 [durationWarnMinutes] 的歌先弹确认框，
     * 确认后再算对一道数学题才真正开播（防手滑点开超长音频/直播回放）。
     */
    var durationWarnEnabled: Boolean
        get() = prefs.getBoolean(KEY_DURATION_WARN, true)
        set(value) = prefs.edit { putBoolean(KEY_DURATION_WARN, value) }

    /** 长时长播放确认的阈值（分钟），1 ~ 720（12 小时）。 */
    var durationWarnMinutes: Int
        get() = prefs.getInt(KEY_DURATION_WARN_MINUTES, DURATION_WARN_MIN_DEFAULT)
            .coerceIn(DURATION_WARN_MIN_MIN, DURATION_WARN_MIN_MAX)
        set(value) = prefs.edit {
            putInt(
                KEY_DURATION_WARN_MINUTES,
                value.coerceIn(DURATION_WARN_MIN_MIN, DURATION_WARN_MIN_MAX),
            )
        }

    /** 播放页歌词是否自动滚动到当前行。 */
    var lyricAutoScroll: Boolean
        get() = prefs.getBoolean(KEY_LYRIC_AUTO_SCROLL, true)
        set(value) = prefs.edit { putBoolean(KEY_LYRIC_AUTO_SCROLL, value) }

    /**
     * 自动寻找歌词：auto（当前源 → QQ→网易云→酷狗→B站→YouTube）或指定某个平台。
     * 指定平台时优先从该平台取，取不到再自动兜底。
     */
    var lyricFind: String
        get() = prefs.getString(KEY_LYRIC_FIND, LYRIC_FIND_AUTO) ?: LYRIC_FIND_AUTO
        set(value) = prefs.edit { putString(KEY_LYRIC_FIND, value) }

    // ---------- 歌词外观（播放页三个点 → 歌词样式） ----------

    /** 歌词字号倍数，1f 为默认。 */
    var lyricFontSize: Float
        get() = prefs.getFloat(KEY_LYRIC_FONT_SIZE, 1f).coerceIn(LYRIC_FONT_MIN, LYRIC_FONT_MAX)
        set(value) = prefs.edit {
            putFloat(KEY_LYRIC_FONT_SIZE, value.coerceIn(LYRIC_FONT_MIN, LYRIC_FONT_MAX))
        }

    /** 当前行歌词的波浪（弯曲）强度，0f 为直线。 */
    var lyricWave: Float
        get() = prefs.getFloat(KEY_LYRIC_WAVE, 0f).coerceIn(0f, 1f)
        set(value) = prefs.edit { putFloat(KEY_LYRIC_WAVE, value.coerceIn(0f, 1f)) }

    /** 当前行歌词的光亮程度，0f 为原样。 */
    var lyricGlow: Float
        get() = prefs.getFloat(KEY_LYRIC_GLOW, 0f).coerceIn(0f, 1f)
        set(value) = prefs.edit { putFloat(KEY_LYRIC_GLOW, value.coerceIn(0f, 1f)) }

    /** 歌词原文下面那行译文是否显示（歌词自带译文，只管显示不负责翻译）。 */
    var lyricShowTranslation: Boolean
        get() = prefs.getBoolean(KEY_LYRIC_SHOW_TRANSLATION, true)
        set(value) = prefs.edit { putBoolean(KEY_LYRIC_SHOW_TRANSLATION, value) }

    /** 播放页歌词对齐：left / center / right。 */
    var lyricAlignment: String
        get() = prefs.getString(KEY_LYRIC_ALIGNMENT, "left") ?: "left"
        set(value) = prefs.edit {
            putString(KEY_LYRIC_ALIGNMENT, value.takeIf { it in LYRIC_ALIGNMENTS } ?: "left")
        }

    // ---------- 播放页样式 ----------

    var useExpressivePlayer: Boolean
        get() = prefs.getBoolean(KEY_USE_EXPRESSIVE_PLAYER, false)
        set(value) = prefs.edit { putBoolean(KEY_USE_EXPRESSIVE_PLAYER, value) }

    /** 播放页风格：classic / immersive / apple。 */
    var playerStyle: String
        get() = prefs.getString(KEY_PLAYER_STYLE, "classic") ?: "classic"
        set(value) = prefs.edit {
            putString(KEY_PLAYER_STYLE, value.takeIf { it in PLAYER_STYLES } ?: "classic")
        }

    /** 切歌时是否做封面翻转交叉淡入。 */
    var playerCoverAnimation: Boolean
        get() = prefs.getBoolean(KEY_PLAYER_COVER_ANIMATION, true)
        set(value) = prefs.edit { putBoolean(KEY_PLAYER_COVER_ANIMATION, value) }

    /** 播放页背景是否模糊。 */
    var playerBackdropBlur: Boolean
        get() = prefs.getBoolean(KEY_PLAYER_BACKDROP_BLUR, true)
        set(value) = prefs.edit { putBoolean(KEY_PLAYER_BACKDROP_BLUR, value) }

    /** 切行时是否做当前行放大 / 其它行压暗的动画。 */
    var lyricAnimate: Boolean
        get() = prefs.getBoolean(KEY_LYRIC_ANIMATE, true)
        set(value) = prefs.edit { putBoolean(KEY_LYRIC_ANIMATE, value) }

    /** 悬浮歌词开关（播放页三点菜单里切换）。 */
    var floatingLyricEnabled: Boolean
        get() = prefs.getBoolean(KEY_FLOATING_LYRIC_ENABLED, false)
        set(value) = prefs.edit { putBoolean(KEY_FLOATING_LYRIC_ENABLED, value) }

    /** 悬浮歌词字号（sp）。 */
    var floatingLyricSize: Float
        get() = prefs.getFloat(KEY_FLOATING_LYRIC_SIZE, 18f).coerceIn(12f, 36f)
        set(value) = prefs.edit { putFloat(KEY_FLOATING_LYRIC_SIZE, value.coerceIn(12f, 36f)) }

    /** 悬浮歌词颜色 #RRGGBB。 */
    var floatingLyricColor: String
        get() = prefs.getString(KEY_FLOATING_LYRIC_COLOR, "#FFFFFF") ?: "#FFFFFF"
        set(value) = prefs.edit {
            val v = value.trim().takeIf { Regex("#[0-9a-fA-F]{6}").matches(it) } ?: "#FFFFFF"
            putString(KEY_FLOATING_LYRIC_COLOR, v)
        }

    /** 悬浮歌词在播放页的归一化位置（0..1）。 */
    var floatingLyricX: Float
        get() = prefs.getFloat(KEY_FLOATING_LYRIC_X, 0.12f).coerceIn(0f, 1f)
        set(value) = prefs.edit { putFloat(KEY_FLOATING_LYRIC_X, value.coerceIn(0f, 1f)) }

    var floatingLyricY: Float
        get() = prefs.getFloat(KEY_FLOATING_LYRIC_Y, 0.68f).coerceIn(0f, 1f)
        set(value) = prefs.edit { putFloat(KEY_FLOATING_LYRIC_Y, value.coerceIn(0f, 1f)) }

    /** 是否把 B 站视频的 CC 字幕当歌词（默认开启，移植自 NeriPlayer）。 */
    var biliCcSubtitleEnabled: Boolean
        get() = prefs.getBoolean(KEY_BILI_CC_SUBTITLE_ENABLED, true)
        set(value) = prefs.edit { putBoolean(KEY_BILI_CC_SUBTITLE_ENABLED, value) }

    /** CC 字幕轨道：空串表示自动（中文优先）。 */
    var biliCcSubtitleLanguage: String
        get() = prefs.getString(KEY_BILI_CC_SUBTITLE_LANGUAGE, "") ?: ""
        set(value) = prefs.edit { putString(KEY_BILI_CC_SUBTITLE_LANGUAGE, value) }

    /** 没有人工字幕时是否用 AI 自动生成的字幕兜底。 */
    var biliCcSubtitleAiFallback: Boolean
        get() = prefs.getBoolean(KEY_BILI_CC_SUBTITLE_AI_FALLBACK, true)
        set(value) = prefs.edit { putBoolean(KEY_BILI_CC_SUBTITLE_AI_FALLBACK, value) }

    /** 非当前行透明度（0.2..1）。 */
    var lyricNonActiveAlpha: Float
        get() = prefs.getFloat(KEY_LYRIC_NONACTIVE_ALPHA, 0.68f).coerceIn(0.2f, 1f)
        set(value) = prefs.edit { putFloat(KEY_LYRIC_NONACTIVE_ALPHA, value.coerceIn(0.2f, 1f)) }

    /** 当前行额外放大倍率（0.9..1.4）。 */
    var lyricActiveScale: Float
        get() = prefs.getFloat(KEY_LYRIC_ACTIVE_SCALE, 1f).coerceIn(0.9f, 1.4f)
        set(value) = prefs.edit { putFloat(KEY_LYRIC_ACTIVE_SCALE, value.coerceIn(0.9f, 1.4f)) }

    /** 歌词页是否使用移植自 NeriPlayer 的沉浸歌词（可与 YuefanBox 原歌词视图切换）。 */
    var neriImmersiveLyrics: Boolean
        get() = prefs.getBoolean(KEY_NERI_IMMERSIVE_LYRICS, false)
        set(value) = prefs.edit { putBoolean(KEY_NERI_IMMERSIVE_LYRICS, value) }

    /** 「悬浮于外部歌词」的全部偏好（JSON，字段见 FloatingLyricsSettings）。 */
    var floatingLyricsConfig: String
        get() = prefs.getString(KEY_FLOATING_LYRICS_CONFIG, "") ?: ""
        set(value) = prefs.edit { putString(KEY_FLOATING_LYRICS_CONFIG, value) }

    /** 「收藏的 MV」本地清单（JSON 数组）；收藏的是视频信息，不依赖登录账号。 */
    var mvFavoritesJson: String
        get() = prefs.getString(KEY_MV_FAVORITES, "") ?: ""
        set(value) = prefs.edit { putString(KEY_MV_FAVORITES, value) }

    /** 低频增强音效开关（旧版全局开关，现作为各源开关的迁移默认值）。 */
    var audioEffect: Boolean
        get() = prefs.getBoolean(KEY_AUDIO_EFFECT, false)
        set(value) = prefs.edit { putBoolean(KEY_AUDIO_EFFECT, value) }

    /** 指定源的低频增强音效开关。 */
    fun effectEnabled(source: Source): Boolean = prefs.getBoolean(
        when (source) {
            Source.NETEASE -> KEY_EFFECT_NETEASE
            Source.QQ -> KEY_EFFECT_QQ
            Source.KUWO -> KEY_EFFECT_KUWO
            Source.KUGOU -> KEY_EFFECT_KUGOU
            Source.BILIBILI -> KEY_EFFECT_BILIBILI
            Source.YOUTUBE -> KEY_EFFECT_YOUTUBE
            Source.MIGU -> KEY_EFFECT_MIGU
            Source.LOCAL -> KEY_EFFECT_LOCAL
        },
        audioEffect,
    )

    // ---------- 均衡器 / 音效 ----------

    /** 均衡器总开关。 */
    var eqEnabled: Boolean
        get() = prefs.getBoolean(KEY_EQ_ENABLED, false)
        set(value) = prefs.edit { putBoolean(KEY_EQ_ENABLED, value) }

    /** 均衡器预设名，取值来自 AudioEffects 的预设表。 */
    var eqPreset: String
        get() = prefs.getString(KEY_EQ_PRESET, "normal") ?: "normal"
        set(value) = prefs.edit { putString(KEY_EQ_PRESET, value) }

    /** 10 段均衡器曲线（millibel，逗号分隔）；空串时回退到 eqPreset 的预设曲线。 */
    var eqLevels: String
        get() = prefs.getString(KEY_EQ_LEVELS, "") ?: ""
        set(value) = prefs.edit { putString(KEY_EQ_LEVELS, value) }

    /** 当前选中的音效档案 id；空串表示未选档案。 */
    var eqProfile: String
        get() = prefs.getString(KEY_EQ_PROFILE, "") ?: ""
        set(value) = prefs.edit { putString(KEY_EQ_PROFILE, value) }

    /** 低频增强强度 0f..1f。 */
    var bassBoost: Float
        get() = prefs.getFloat(KEY_BASS_BOOST, 0f).coerceIn(0f, 1f)
        set(value) = prefs.edit { putFloat(KEY_BASS_BOOST, value.coerceIn(0f, 1f)) }

    /** 环绕声（Virtualizer）强度 0f..1f。 */
    var virtualizer: Float
        get() = prefs.getFloat(KEY_VIRTUALIZER, 0f).coerceIn(0f, 1f)
        set(value) = prefs.edit { putFloat(KEY_VIRTUALIZER, value.coerceIn(0f, 1f)) }

    /** 混响预设：none / small / medium / large。 */
    var reverb: String
        get() = prefs.getString(KEY_REVERB, "none") ?: "none"
        set(value) = prefs.edit { putString(KEY_REVERB, value) }

    // ---------- 新版本提醒 ----------

    // ---------- 启动动画 ----------

    /** 启动时显示自定义启动动画。 */
    var launchAnimationEnabled: Boolean
        get() = prefs.getBoolean(KEY_LAUNCH_ANIMATION, true)
        set(value) = prefs.edit { putBoolean(KEY_LAUNCH_ANIMATION, value) }

    /** 自定义启动素材（图片 / GIF / 视频）的 content Uri；空串用默认动漫图。 */
    var launchMediaUri: String
        get() = prefs.getString(KEY_LAUNCH_MEDIA_URI, "").orEmpty()
        set(value) = prefs.edit { putString(KEY_LAUNCH_MEDIA_URI, value.trim()) }

    /** 自定义启动素材类型：image / video。 */
    var launchMediaType: String
        get() = prefs.getString(KEY_LAUNCH_MEDIA_TYPE, "image") ?: "image"
        set(value) = prefs.edit { putString(KEY_LAUNCH_MEDIA_TYPE, value) }

    /** 自定义主题背景图片 / GIF 的 content Uri；空串用主题纯色。 */
    var themeBackgroundUri: String
        get() = prefs.getString(KEY_THEME_BACKGROUND_URI, "").orEmpty()
        set(value) = prefs.edit { putString(KEY_THEME_BACKGROUND_URI, value.trim()) }

    /** 启动动画背景：theme 或 #RRGGBB。 */
    var launchBackgroundColor: String
        get() = prefs.getString(KEY_LAUNCH_BACKGROUND, "theme") ?: "theme"
        set(value) = prefs.edit {
            val v = value.trim().takeIf { it == "theme" || Regex("#[0-9a-fA-F]{6}").matches(it) } ?: "theme"
            putString(KEY_LAUNCH_BACKGROUND, v)
        }

    /** 启动动画背景透明度：0 全透明，1 不透明。 */
    var launchBackgroundAlpha: Float
        get() = prefs.getFloat(KEY_LAUNCH_ALPHA, 1f).coerceIn(0f, 1f)
        set(value) = prefs.edit { putFloat(KEY_LAUNCH_ALPHA, value.coerceIn(0f, 1f)) }

    /** 启动动画时长（毫秒）。 */
    var launchDurationMs: Int
        get() = prefs.getInt(KEY_LAUNCH_DURATION, 3000).coerceIn(LAUNCH_DURATION_MIN, LAUNCH_DURATION_MAX)
        set(value) = prefs.edit {
            putInt(KEY_LAUNCH_DURATION, value.coerceIn(LAUNCH_DURATION_MIN, LAUNCH_DURATION_MAX))
        }

    /** 启动时自动检查 GitHub Releases 的新版本提醒开关。 */
    var updateReminderEnabled: Boolean
        get() = prefs.getBoolean(KEY_UPDATE_REMINDER, true)
        set(value) = prefs.edit { putBoolean(KEY_UPDATE_REMINDER, value) }

    /** 上次检查新版本的时间（毫秒），用于 12 小时节流。 */
    var updateLastCheckMs: Long
        get() = prefs.getLong(KEY_UPDATE_LAST_CHECK, 0L)
        set(value) = prefs.edit { putLong(KEY_UPDATE_LAST_CHECK, value) }

    fun setEffect(source: Source, enabled: Boolean) {
        prefs.edit {
            putBoolean(
                when (source) {
                    Source.NETEASE -> KEY_EFFECT_NETEASE
                    Source.QQ -> KEY_EFFECT_QQ
                    Source.KUWO -> KEY_EFFECT_KUWO
                    Source.KUGOU -> KEY_EFFECT_KUGOU
                    Source.BILIBILI -> KEY_EFFECT_BILIBILI
                    Source.YOUTUBE -> KEY_EFFECT_YOUTUBE
                    Source.MIGU -> KEY_EFFECT_MIGU
                    Source.LOCAL -> KEY_EFFECT_LOCAL
                },
                enabled,
            )
        }
    }

    // ---------- 搜索历史 ----------

    /**
     * 搜索历史，最新在前、去重、最多 [SEARCH_HISTORY_LIMIT] 条。
     *
     * 全局一份、**不按数据源分开**：同一首歌常在网易云/酷狗/B 站之间来回找，
     * 分开存会让人切到别的源就"历史不见了"。
     */
    fun searchHistory(): List<String> =
        (prefs.getString(KEY_SEARCH_HISTORY, "") ?: "")
            .split(SEARCH_HISTORY_SEPARATOR)
            .filter { it.isNotBlank() }
            .take(SEARCH_HISTORY_LIMIT)

    /** 记一次搜索：同词去重并提到最前；空词忽略。 */
    fun addSearchHistory(term: String) {
        // 输入框是 singleLine，正常带不进换行；仍替换一次，
        // 保证分隔符永远不会出现在数据里，否则解析会把一条词劈成两条
        val t = term.replace(SEARCH_HISTORY_SEPARATOR, " ").trim()
        if (t.isEmpty()) return
        val rest = searchHistory().filterNot { it == t }
        prefs.edit {
            putString(
                KEY_SEARCH_HISTORY,
                (listOf(t) + rest).take(SEARCH_HISTORY_LIMIT)
                    .joinToString(SEARCH_HISTORY_SEPARATOR),
            )
        }
    }

    /** 清空搜索历史。 */
    fun clearSearchHistory() = prefs.edit { remove(KEY_SEARCH_HISTORY) }

    /** 删掉单条历史（搜索页长按某条时用）。 */
    fun removeSearchHistory(term: String) {
        val rest = searchHistory().filterNot { it == term }
        prefs.edit {
            putString(
                KEY_SEARCH_HISTORY,
                rest.joinToString(SEARCH_HISTORY_SEPARATOR),
            )
        }
    }

    companion object {
        /** SharedPreferences 文件名（`readLanguage` 也要用，抽成常量避免两处对不上）。 */
        private const val PREF_NAME = "yzliyin_session"

        /** 登出时清除的凭证类 Cookie；设备标识类（guid/mid/dfid 等）保留。 */
        private val LOGIN_COOKIE_KEYS = setOf(
            "MUSIC_U", "__csrf", "__remember_me",
            "token", "userid", "vip_token", "vip_type",
            "SESSDATA", "bili_jct", "DedeUserID", "DedeUserID__ckMd5",
        )

        private const val KEY_NETEASE_VIP = "netease_vip"
        private const val KEY_NETEASE_UID = "netease_uid"
        private const val KEY_HISTORY_STARS = "history_stars"
        private const val KEY_RECENT_SONG_IDS = "recent_song_ids"
        private const val KEY_RECENT_SONGS = "recent_songs"
        private const val KEY_DOWNLOADED_SONGS = "downloaded_songs"
        private const val KEY_LOCAL_FAVORITES = "local_favorites"
        private const val KEY_LOCAL_PLAYLISTS = "local_playlists"
        private const val KEY_SCANNED_SONGS = "scanned_songs"
        private const val KEY_SONG_INFO_EDITS = "song_info_edits"
        private const val KEY_METADATA_FOLLOW = "metadata_follow"
        private const val KEY_FOLLOW_META = "follow_meta"

        /** 跨源跟随：关闭（用当前源的封面/歌手）。 */
        const val FOLLOW_OFF = "off"

        /** 跨源跟随：自动按网易云→酷狗→B站→QQ 的固定循环找封面/歌手。 */
        const val FOLLOW_AUTO = "auto"

        /** 自动跟随链里允许落库的来源（与 Settings 的「跨源跟随」选项一致）。 */
        val FOLLOW_AUTO_SOURCES = setOf("netease", "kugou", "bilibili", "qq")

        /** 跨源跟随缓存条数上限。 */
        private const val FOLLOW_META_LIMIT = 100

        /** 最近播放保留条数。 */
        private const val RECENT_LIMIT = 30

        /** 本地音频索引保留条数（远超缓存容量能容纳的量，只是兜底）。 */
        private const val DOWNLOAD_LIMIT = 500

        private const val KEY_MIUIX = "use_miuix"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_SCREEN_ORIENTATION = "screen_orientation"
        private const val KEY_LIVE_DANMAKU_ENABLED = "live_danmaku_enabled"
        private const val KEY_LIVE_DANMAKU_OPACITY = "live_danmaku_opacity"
        private const val KEY_LIVE_DANMAKU_FONT_SCALE = "live_danmaku_font_scale"
        private const val KEY_LIVE_DANMAKU_AREA = "live_danmaku_show_area"
        private const val KEY_LIVE_DANMAKU_SPEED = "live_danmaku_speed"
        private const val KEY_LIVE_BLOCK_COLORFUL = "live_block_colorful"
        private const val KEY_LIVE_BLOCK_SCROLL = "live_block_scroll"
        private const val KEY_LIVE_BLOCK_TOP = "live_block_top"
        private const val KEY_LIVE_BLOCK_BOTTOM = "live_block_bottom"
        private const val KEY_LIVE_BACKGROUND_PLAY = "live_background_play"
        private const val KEY_LIVE_ONLY_AUDIO = "live_only_audio"

        // ---------- Hook（Xposed 拓展） ----------
        private const val KEY_HOOK_SETTINGS_ENTRY = "hook_settings_entry"
        private const val KEY_HOOK_SETTINGS_SAME_GROUP = "hook_settings_same_group"
        private const val KEY_HOOK_SETTINGS_POSITION = "hook_settings_position"
        private const val KEY_HOOK_SETTINGS_ICON_STYLE = "hook_settings_icon_style"

        /** 系统设置入口位置：顶部。 */
        const val HOOK_POSITION_TOP = "top"

        /** 系统设置入口位置：中部。 */
        const val HOOK_POSITION_MIDDLE = "middle"

        /** 系统设置入口位置：底部。 */
        const val HOOK_POSITION_BOTTOM = "bottom"

        /** 入口图标样式：默认。 */
        const val HOOK_ICON_DEFAULT = "default"

        /** 入口图标样式：描边。 */
        const val HOOK_ICON_OUTLINE = "outline"

        /** 界面语言的 pref key 与默认值（跟随系统）。 */
        private const val KEY_LANGUAGE = "language"
        private const val KEY_APP_ICON = "app_icon"
        private const val KEY_APP_ICON_USE_CUSTOM = "app_icon_use_custom"
        private const val KEY_LANGUAGE_DEFAULT = "system"

        /** 搜索历史的 key 与存储格式：换行拼接（输入框 singleLine，词条里不会有换行）。 */
        private const val KEY_SEARCH_HISTORY = "search_history"
        private const val SEARCH_HISTORY_SEPARATOR = "\n"

        /** 搜索历史保留条数。 */
        private const val SEARCH_HISTORY_LIMIT = 20

        /**
         * 在 [AppGraph] 初始化之前读语言偏好：`Application.attachBaseContext` 和
         * `Activity.attachBaseContext` 都跑在 `Application.onCreate` 前面，
         * 那时 `AppGraph.store` 还没建，只能直接读同一份 SharedPreferences。
         */
        fun readLanguage(context: Context): String =
            context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .getString(KEY_LANGUAGE, KEY_LANGUAGE_DEFAULT) ?: KEY_LANGUAGE_DEFAULT
        private const val KEY_UI_SCALE = "ui_scale"
        private const val KEY_FONT_SCALE = "font_scale"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_AGREEMENT_ACCEPTED = "agreement_accepted"
        private const val KEY_PROXY_PROMPT_ENABLED = "proxy_prompt_enabled"
        private const val KEY_HIDE_NAV_HOME = "hide_nav_home"
        private const val KEY_HIDE_NAV_ANIME = "hide_nav_anime"
        private const val KEY_HIDE_NAV_DYNAMIC = "hide_nav_dynamic"
        private const val KEY_HIDE_NAV_LIBRARY = "hide_nav_library"
        private const val KEY_HIDE_NAV_SETTINGS = "hide_nav_settings"
        private const val KEY_LIQUID_GLASS_NAV = "liquid_glass_nav"
        private const val KEY_KUGOU_AUTO_CLAIM_VIP = "kugou_auto_claim_vip"
        private const val KEY_KUGOU_VIP_LAST_RUN_KEY = "kugou_vip_last_run_key"
        private const val KEY_KUGOU_VIP_LAST_STATUS = "kugou_vip_last_status"
        private const val KEY_KUGOU_VIP_LAST_MESSAGE = "kugou_vip_last_message"
        private const val KEY_KUGOU_VIP_LAST_TIME = "kugou_vip_last_time"
        private const val KEY_KUGOU_VIP_ACTIVE = "kugou_vip_active"
        private const val KEY_KUGOU_VIP_TYPE = "kugou_vip_type"
        private const val KEY_KUGOU_VIP_END_TIME = "kugou_vip_end_time"

        /** 界面大小倍数上下限（1f 为默认）。 */
        const val UI_SCALE_MIN = 0.85f
        const val UI_SCALE_MAX = 1.4f

        /** 字体大小倍数上下限（1f 为默认）。 */
        const val FONT_SCALE_MIN = 0.85f
        const val FONT_SCALE_MAX = 1.5f

        private const val KEY_NET_REFRESH_SEC = "net_refresh_sec"
        private const val KEY_NET_PROBE_TIMEOUT_MS = "net_probe_timeout_ms"

        /** 网络刷新间隔上下限（秒），默认 15 秒。 */
        const val NET_REFRESH_MIN = 0.01f
        const val NET_REFRESH_MAX = 999f
        const val NET_REFRESH_DEFAULT = 15f

        /** 网络探测超时上下限（毫秒），默认 2 秒。 */
        const val NET_PROBE_TIMEOUT_MIN = 500
        const val NET_PROBE_TIMEOUT_MAX = 15_000
        const val NET_PROBE_TIMEOUT_DEFAULT = 2_000

        private const val KEY_PLAY_QUALITY = "play_quality"
        private const val KEY_KUGOU_QUALITY = "kugou_quality"
        private const val KEY_BILI_QUALITY = "bili_quality"
        private const val KEY_QQ_QUALITY = "qq_quality"
        private const val KEY_KUWO_QUALITY = "kuwo_quality"
        private const val KEY_YOUTUBE_ENABLED = "youtube_enabled"
        private const val KEY_YOUTUBE_QUALITY = "youtube_quality"
        private const val KEY_YOUTUBE_PLAYBACK_SOURCE = "youtube_playback_source"
        private const val KEY_AUTO_PLAY_NEXT = "auto_play_next"
        private const val KEY_AUTO_SOURCE_FALLBACK = "auto_source_fallback"
        private const val KEY_AUTO_PLAY_ON_LAUNCH = "auto_play_on_launch"
        private const val KEY_AUTO_CACHE_AUDIO = "auto_cache_audio"
        private const val KEY_AUDIO_CACHE_DIR = "audio_cache_dir"
        private const val KEY_AUDIO_CACHE_LIMIT = "audio_cache_limit_bytes"
        private const val KEY_DURATION_WARN = "duration_warn"
        private const val KEY_DURATION_WARN_MINUTES = "duration_warn_minutes"

        /** 长时长播放确认的阈值（分钟）：默认 10，可在 1 ~ 720（12 小时）之间调。 */
        const val DURATION_WARN_MIN_DEFAULT = 10
        const val DURATION_WARN_MIN_MIN = 1
        const val DURATION_WARN_MIN_MAX = 720
        private const val KEY_LYRIC_AUTO_SCROLL = "lyric_auto_scroll"
        private const val KEY_LYRIC_FIND = "lyric_find"

        /** 自动寻找歌词的默认模式。 */
        const val LYRIC_FIND_AUTO = "auto"
        private const val KEY_LYRIC_FONT_SIZE = "lyric_font_size"
        private const val KEY_LYRIC_WAVE = "lyric_wave"
        private const val KEY_LYRIC_GLOW = "lyric_glow"
        private const val KEY_LYRIC_SHOW_TRANSLATION = "lyric_show_translation"
        private const val KEY_LYRIC_ALIGNMENT = "lyric_alignment"
        private const val KEY_USE_EXPRESSIVE_PLAYER = "use_expressive_player"
        private const val KEY_PLAYER_STYLE = "player_style"
        private const val KEY_PLAYER_COVER_ANIMATION = "player_cover_animation"
        private const val KEY_PLAYER_BACKDROP_BLUR = "player_backdrop_blur"
        private const val KEY_LYRIC_ANIMATE = "lyric_animate"
        private const val KEY_LYRIC_NONACTIVE_ALPHA = "lyric_nonactive_alpha"
        private const val KEY_LYRIC_ACTIVE_SCALE = "lyric_active_scale"
        private const val KEY_NERI_IMMERSIVE_LYRICS = "neri_immersive_lyrics"
        private const val KEY_FLOATING_LYRICS_CONFIG = "floating_lyrics_config"
        private const val KEY_FLOATING_LYRIC_ENABLED = "floating_lyric_enabled"
        private const val KEY_FLOATING_LYRIC_SIZE = "floating_lyric_size"
        private const val KEY_FLOATING_LYRIC_COLOR = "floating_lyric_color"
        private const val KEY_FLOATING_LYRIC_X = "floating_lyric_x"
        private const val KEY_FLOATING_LYRIC_Y = "floating_lyric_y"
        private const val KEY_BILI_CC_SUBTITLE_ENABLED = "bili_cc_subtitle_enabled"
        private const val KEY_BILI_CC_SUBTITLE_LANGUAGE = "bili_cc_subtitle_language"
        private const val KEY_BILI_CC_SUBTITLE_AI_FALLBACK = "bili_cc_subtitle_ai_fallback"
        private const val KEY_MV_FAVORITES = "mv_favorites"
        private val LYRIC_ALIGNMENTS = setOf("left", "center", "right")
        private val PLAYER_STYLES = setOf("classic", "immersive", "apple")

        /** 歌词字号倍数上下限。 */
        const val LYRIC_FONT_MIN = 0.5f
        const val LYRIC_FONT_MAX = 2.5f
        private const val KEY_AUDIO_EFFECT = "audio_effect"
        private const val KEY_EQ_ENABLED = "eq_enabled"
        private const val KEY_EQ_PRESET = "eq_preset"
        private const val KEY_EQ_LEVELS = "eq_levels"
        private const val KEY_EQ_PROFILE = "eq_profile"
        private const val KEY_BASS_BOOST = "bass_boost"
        private const val KEY_VIRTUALIZER = "virtualizer"
        private const val KEY_REVERB = "reverb"
        private const val KEY_LAUNCH_ANIMATION = "launch_animation_enabled"
        private const val KEY_LAUNCH_BACKGROUND = "launch_animation_background"
        private const val KEY_LAUNCH_MEDIA_URI = "launch_media_uri"
        private const val KEY_LAUNCH_MEDIA_TYPE = "launch_media_type"
        private const val KEY_THEME_BACKGROUND_URI = "theme_background_uri"
        private const val KEY_LAUNCH_ALPHA = "launch_animation_alpha"
        private const val KEY_LAUNCH_DURATION = "launch_animation_duration_ms"
        const val LAUNCH_DURATION_MIN = 1000
        const val LAUNCH_DURATION_MAX = 4000
        private const val KEY_UPDATE_REMINDER = "update_reminder_enabled"
        private const val KEY_UPDATE_LAST_CHECK = "update_last_check_ms"
        private const val KEY_EFFECT_NETEASE = "effect_netease"
        private const val KEY_EFFECT_QQ = "effect_qq"
        private const val KEY_EFFECT_KUWO = "effect_kuwo"
        private const val KEY_EFFECT_KUGOU = "effect_kugou"
        private const val KEY_EFFECT_BILIBILI = "effect_bilibili"
        private const val KEY_EFFECT_YOUTUBE = "effect_youtube"
        private const val KEY_EFFECT_MIGU = "effect_migu"
        private const val KEY_EFFECT_LOCAL = "effect_local"

        private const val KEY_LAST_QUEUE = "last_queue"
        private const val KEY_LAST_INDEX = "last_index"
        private const val KEY_LAST_POSITION = "last_position"

        /** 单条缓存上限（字符数），约 512KB。 */
        private const val MAX_CACHE_CHARS = 512 * 1024
    }
}
