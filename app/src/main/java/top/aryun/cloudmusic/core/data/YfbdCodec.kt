package top.aryun.cloudmusic.core.data

import org.json.JSONArray
import org.json.JSONObject
import top.aryun.cloudmusic.core.model.LocalPlaylist
import top.aryun.cloudmusic.core.model.Song

/** `.yfbd` 文件内容：本地收藏歌曲与本地歌单。 */
data class YfbdDocument(
    val favorites: List<Song>,
    val playlists: List<LocalPlaylist>,
)

/**
 * YuefanBox 自己的本地歌单格式。
 *
 * 顶层固定带 `"format":"yfbd"` 和版本号；只接受这种带魔数的 JSON 对象，
 * m3u / m3u8 / 普通 JSON 歌单都没有这个标记，解析直接失败。
 */
object YfbdCodec {
    const val MIME = "application/x-yfbd"
    const val EXTENSION = "yfbd"
    const val FORMAT = "yfbd"
    const val VERSION = 1

    fun encode(favorites: List<Song>, playlists: List<LocalPlaylist>): String =
        JSONObject().apply {
            put("format", FORMAT)
            put("version", VERSION)
            put("exportedAt", System.currentTimeMillis())
            put("favorites", JSONArray().apply { favorites.forEach { put(JsonCodecs.songToJson(it)) } })
            put(
                "playlists",
                JSONArray().apply {
                    playlists.forEach { playlist ->
                        put(
                            JSONObject().apply {
                                put("id", playlist.id)
                                put("name", playlist.name)
                                put("createdAt", playlist.createdAt)
                                put("updatedAt", playlist.updatedAt)
                                put(
                                    "songs",
                                    JSONArray().apply {
                                        playlist.songs.forEach { put(JsonCodecs.songToJson(it)) }
                                    },
                                )
                            },
                        )
                    }
                },
            )
        }.toString()

    fun encodePlaylist(playlist: LocalPlaylist): String = encode(emptyList(), listOf(playlist))

    fun decode(text: String): YfbdDocument? {
        if (text.isBlank()) return null
        return runCatching {
            val root = JSONObject(text)
            if (root.optString("format") != FORMAT) return null
            if (root.optInt("version", -1) != VERSION) return null
            val favorites = parseSongs(root.optJSONArray("favorites"))
            val playlistsArr = root.optJSONArray("playlists") ?: JSONArray()
            val playlists = (0 until playlistsArr.length()).mapNotNull { index ->
                val o = playlistsArr.optJSONObject(index) ?: return@mapNotNull null
                val id = o.optString("id").ifBlank { "import_" + index }
                LocalPlaylist(
                    id = id,
                    name = o.optString("name").ifBlank { "导入的歌单" },
                    songs = parseSongs(o.optJSONArray("songs")),
                    createdAt = o.optLong("createdAt", 0L),
                    updatedAt = o.optLong("updatedAt", 0L),
                )
            }
            YfbdDocument(favorites, playlists)
        }.getOrNull()
    }

    private fun parseSongs(array: JSONArray?): List<Song> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull { JsonCodecs.songFromJson(array.optJSONObject(it)) }
    }
}
