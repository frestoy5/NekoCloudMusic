package top.aryun.cloudmusic.core.bangumi

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import top.aryun.cloudmusic.core.anime.AnimeRule

/** 追番记录与番剧设置。追番默认只存本机；同步设置里填写 Bangumi 用户名/Token 后可拉取云端收藏。 */
class BangumiStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("yuefan_bangumi", Context.MODE_PRIVATE)

    val revision = MutableStateFlow(0)
    val settingsRevision = MutableStateFlow(0)

    // ---------- 追番 ----------
    fun collectionEntries(): List<BangumiCollectionEntry> {
        val raw = prefs.getString(KEY_COLLECTIONS, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.optJSONObject(i) ?: continue
                    BangumiCollectionEntry.fromJson(o)?.let { add(it) }
                }
            }.sortedByDescending { it.updatedAt }
        }.getOrDefault(emptyList())
    }

    fun status(id: Int): Int? = collectionEntries().firstOrNull { it.subject.id == id }?.status

    fun setStatus(subject: BangumiSubject, status: Int?) {
        val current = collectionEntries().filterNot { it.subject.id == subject.id }
        val next = if (status != null && status in 1..5) {
            current + BangumiCollectionEntry(subject, status, System.currentTimeMillis())
        } else {
            current
        }
        save(next)
    }

    fun replaceCollections(entries: List<BangumiCollectionEntry>) {
        save(entries)
    }

    fun clearCollections() {
        prefs.edit().remove(KEY_COLLECTIONS).apply()
        revision.value++
    }

    fun collectionCount(): Int = collectionEntries().size

    private fun save(entries: List<BangumiCollectionEntry>) {
        val array = JSONArray()
        entries.forEach { array.put(it.toJson()) }
        prefs.edit().putString(KEY_COLLECTIONS, array.toString()).apply()
        revision.value++
    }

    // ---------- KazumiRules 缓存 ----------
    fun rulesCache(baseUrl: String): String {
        val url = prefs.getString("rules_cache_url", "").orEmpty()
        if (url != baseUrl) return ""
        return prefs.getString("rules_cache", "").orEmpty()
    }

    fun saveRulesCache(baseUrl: String, json: String) {
        prefs.edit()
            .putString("rules_cache_url", baseUrl)
            .putString("rules_cache", json)
            .apply()
    }

    /** 本地导入的规则；和仓库规则按名字合并，自定义规则优先。 */
    fun customRules(): List<AnimeRule> {
        val raw = prefs.getString(KEY_CUSTOM_RULES, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.optJSONObject(i) ?: continue
                    runCatching { AnimeRule.fromJson(o) }.getOrNull()
                        ?.takeIf { it.name.isNotBlank() }?.let { add(it) }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun addOrReplaceCustomRules(rules: List<AnimeRule>) {
        if (rules.isEmpty()) return
        val merged = LinkedHashMap<String, AnimeRule>()
        customRules().forEach { merged[it.name] = it }
        rules.forEach { merged[it.name] = it }
        val array = JSONArray().apply { merged.values.forEach { put(it.toJson()) } }
        prefs.edit().putString(KEY_CUSTOM_RULES, array.toString()).apply()
        settingsRevision.value++
    }

    fun removeCustomRule(name: String) {
        val next = customRules().filterNot { it.name == name }
        val array = JSONArray().apply { next.forEach { put(it.toJson()) } }
        prefs.edit()
            .putString(KEY_CUSTOM_RULES, array.toString())
            .putStringSet("disabled_rules", disabledRules - name)
            .apply()
        ruleOrder = ruleOrder.filterNot { it == name }
        settingsRevision.value++
    }

    /** 规则搜索顺序；名字列表，未保存的规则排在后面。 */
    var ruleOrder: List<String>
        get() {
            val raw = prefs.getString(KEY_RULE_ORDER, "").orEmpty()
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val array = JSONArray(raw)
                buildList { for (i in 0 until array.length()) array.optString(i).takeIf { it.isNotBlank() }?.let { add(it) } }
            }.getOrDefault(emptyList())
        }
        set(value) {
            val array = JSONArray().apply { value.forEach { put(it) } }
            prefs.edit().putString(KEY_RULE_ORDER, array.toString()).apply()
            settingsRevision.value++
        }

    // ---------- 番剧设置（与 Kazumi 设置分类对应，部分播放/弹幕项先保存供后续接入） ----------
    var showRating: Boolean
        get() = prefs.getBoolean("show_rating", true)
        set(value) = setting { putBoolean("show_rating", value) }

    var gridColumns: Int
        get() = prefs.getInt("grid_columns", 2).coerceIn(2, 3)
        set(value) = setting { putInt("grid_columns", value.coerceIn(2, 3)) }

    var autoPlay: Boolean
        get() = prefs.getBoolean("auto_play", true)
        set(value) = setting { putBoolean("auto_play", value) }

    var rememberProgress: Boolean
        get() = prefs.getBoolean("remember_progress", true)
        set(value) = setting { putBoolean("remember_progress", value) }

    var showDanmaku: Boolean
        get() = prefs.getBoolean("show_danmaku", true)
        set(value) = setting { putBoolean("show_danmaku", value) }

    var danmakuOpacity: Float
        get() = prefs.getFloat("danmaku_opacity", 0.8f).coerceIn(0.2f, 1f)
        set(value) = setting { putFloat("danmaku_opacity", value.coerceIn(0.2f, 1f)) }

    /** 番剧播放画面：fit 适应、zoom 铺满裁切、fill 拉伸铺满。 */
    var videoResizeMode: String
        get() = prefs.getString("video_resize_mode", "fit")?.takeIf { it in setOf("fit", "zoom", "fill") } ?: "fit"
        set(value) = setting { putString("video_resize_mode", value.takeIf { it in setOf("fit", "zoom", "fill") } ?: "fit") }

    var gestureSeek: Boolean
        get() = prefs.getBoolean("gesture_seek", true)
        set(value) = setting { putBoolean("gesture_seek", value) }

    var longPressSpeed: Boolean
        get() = prefs.getBoolean("long_press_speed", true)
        set(value) = setting { putBoolean("long_press_speed", value) }

    var holdSpeed: Float
        get() = prefs.getFloat("video_hold_speed", 2f).coerceIn(1.5f, 3f)
        set(value) = setting { putFloat("video_hold_speed", value.coerceIn(1.5f, 3f)) }

    var seekPreview: Boolean
        get() = prefs.getBoolean("video_seek_preview", true)
        set(value) = setting { putBoolean("video_seek_preview", value) }

    var autoPip: Boolean
        get() = prefs.getBoolean("video_auto_pip", false)
        set(value) = setting { putBoolean("video_auto_pip", value) }

    var superResolution: Boolean
        get() = prefs.getBoolean("video_super_resolution", false)
        set(value) = setting { putBoolean("video_super_resolution", value) }

    var wifiOnlyDownload: Boolean
        get() = prefs.getBoolean("wifi_only_download", false)
        set(value) = setting { putBoolean("wifi_only_download", value) }

    var downloadThreads: Int
        get() = prefs.getInt("download_threads", 3).coerceIn(1, 5)
        set(value) = setting { putInt("download_threads", value.coerceIn(1, 5)) }

    var rulesUrl: String
        get() = prefs.getString("rules_url", "").orEmpty()
        set(value) = setting { putString("rules_url", value.trim()) }

    /** 规则管理中关闭的片源；自动搜索会跳过这些规则。默认全部启用。 */
    var disabledRules: Set<String>
        get() = prefs.getStringSet("disabled_rules", emptySet())?.toSet() ?: emptySet()
        set(value) = setting { putStringSet("disabled_rules", value) }

    fun isRuleEnabled(name: String): Boolean = name !in disabledRules

    fun setRuleEnabled(name: String, enabled: Boolean) {
        disabledRules = if (enabled) disabledRules - name else disabledRules + name
    }

    var mirrorEnabled: Boolean
        get() = prefs.getBoolean("mirror_enabled", false)
        set(value) = setting { putBoolean("mirror_enabled", value) }

    var openAnimeOnStart: Boolean
        get() = prefs.getBoolean("open_anime_on_start", false)
        set(value) = setting { putBoolean("open_anime_on_start", value) }

    var syncUsername: String
        get() = prefs.getString("sync_username", "").orEmpty()
        set(value) = prefs.edit().putString("sync_username", value.trim()).apply()

    var syncToken: String
        get() = prefs.getString("sync_token", "").orEmpty()
        set(value) = prefs.edit().putString("sync_token", value.trim()).apply()

    private fun setting(block: SharedPreferences.Editor.() -> Unit) {
        prefs.edit().apply(block).apply()
        settingsRevision.value++
    }

    private companion object {
        const val KEY_COLLECTIONS = "collections"
        const val KEY_CUSTOM_RULES = "custom_rules"
        const val KEY_RULE_ORDER = "rule_order"
    }
}
