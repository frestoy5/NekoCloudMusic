package top.aryun.cloudmusic.core.anime

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import android.util.Base64
import java.net.URLDecoder
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.net.NetworkSettings
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * 从 KazumiRules 仓库读取 index.json 和每条规则。
 * 规则仓库的加速方式来自网络设置；未填自定义地址时按 GitCode / gh-proxy / ghfast / 直连选择。
 */
object AnimeRuleRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    @Volatile private var memory: List<AnimeRule>? = null
    @Volatile private var memoryBase: String = ""

    suspend fun load(force: Boolean = false): List<AnimeRule> = withContext(Dispatchers.IO) {
        val custom = AppGraph.bangumiStore.rulesUrl.trim()
        val base = (custom.ifBlank { NetworkSettings.rulesBase() }).trimEnd('/') + "/"
        if (!force && memoryBase == base) memory?.let { return@withContext ordered(it) }
        if (!force) {
            val cached = AppGraph.bangumiStore.rulesCache(base)
            if (cached.isNotBlank()) {
                parseRules(cached)?.takeIf { it.isNotEmpty() }?.let {
                    memory = it
                    memoryBase = base
                    return@withContext ordered(it)
                }
            }
        }
        val errors = ArrayList<String>()
        val fallbacks = listOf(
            base,
            NetworkSettings.rulesBase(NetworkSettings.RULES_DIRECT),
            NetworkSettings.rulesBase(NetworkSettings.RULES_GITCODE),
        ).distinct()
        for (tryBase in fallbacks) {
            val result = runCatching { loadFrom(tryBase) }
            val rules = result.getOrNull()
            if (!rules.isNullOrEmpty()) {
                memory = rules
                memoryBase = base
                val json = JSONArray().apply { rules.forEach { put(it.toJson()) } }.toString()
                AppGraph.bangumiStore.saveRulesCache(base, json)
                return@withContext ordered(rules)
            }
            result.exceptionOrNull()?.message?.let { errors.add(it) }
        }
        // 离线时如果本地导入过规则，仍然让规则管理页和自动搜索可用。
        if (AppGraph.bangumiStore.customRules().isNotEmpty()) {
            return@withContext ordered(emptyList())
        }
        throw IOException(errors.firstOrNull() ?: "规则加载失败")
    }

    private suspend fun loadFrom(base: String): List<AnimeRule> = coroutineScope {
        val index = fetch("${base}index.json")
        val array = JSONArray(index)
        val names = ArrayList<String>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            if (item.optBoolean("deprecated", false)) continue
            val name = item.optString("name").trim()
            if (name.isNotEmpty()) names.add(name)
        }
        val rules = names.distinct().map { name ->
            async {
                runCatching {
                    val raw = fetch("$base$name.json")
                    val json = JSONObject(raw)
                    if (json.optBoolean("deprecated", false)) null
                    else AnimeRule.fromJson(json).takeIf { it.name.isNotBlank() }
                }.getOrNull()
            }
        }.awaitAll().filterNotNull()
        if (rules.isEmpty()) throw IOException("规则仓库没有可用规则")
        rules
    }

    /** 仓库规则 + 本地导入规则；同名时本地规则覆盖，再按用户拖动顺序排序。 */
    private fun ordered(remote: List<AnimeRule>): List<AnimeRule> {
        val merged = LinkedHashMap<String, AnimeRule>()
        remote.forEach { merged[it.name] = it }
        AppGraph.bangumiStore.customRules().forEach { merged[it.name] = it }
        val order = AppGraph.bangumiStore.ruleOrder
            .withIndex().associate { it.value to it.index }
        return merged.values.sortedWith(
            compareBy({ order[it.name] ?: Int.MAX_VALUE }, { it.name }),
        )
    }

    suspend fun importRules(input: String): List<AnimeRule> = withContext(Dispatchers.IO) {
        val text = input.trim()
        if (text.isBlank()) throw IOException("导入内容为空")
        val raw = if (text.startsWith("http://") || text.startsWith("https://")) {
            fetch(text)
        } else {
            text
        }
        val body = if (raw.startsWith("kazumi:", ignoreCase = true)) {
            val match = Regex("kazumi:(?://)?([A-Za-z0-9+/_=%\\-\\s]+)", RegexOption.IGNORE_CASE).find(raw)
                ?: throw IOException("无效的 kazumi 规则链接")
            val payload = URLDecoder.decode(match.groupValues[1], "UTF-8").replace(Regex("\\s+"), "")
            val decoded = runCatching {
                Base64.decode(payload, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
            }.recoverCatching {
                Base64.decode(payload, Base64.DEFAULT)
            }.getOrThrow()
            String(decoded, Charsets.UTF_8)
        } else {
            raw
        }
        val value = runCatching { JSONTokener(body).nextValue() }.getOrElse {
            throw IOException("规则不是有效 JSON")
        }
        val objects = when (value) {
            is JSONArray -> (0 until value.length()).mapNotNull { value.optJSONObject(it) }
            is JSONObject -> listOf(value)
            else -> emptyList()
        }
        val rules = objects.mapNotNull { item ->
            runCatching { AnimeRule.fromJson(item) }.getOrNull()?.takeIf { it.name.isNotBlank() }
        }
        if (rules.isEmpty()) throw IOException("没有找到可用规则")
        AppGraph.bangumiStore.addOrReplaceCustomRules(rules)
        rules
    }

    private fun fetch(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "YuefanBox/${top.aryun.cloudmusic.BuildConfig.VERSION_NAME}")
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("规则 HTTP ${response.code}")
            if (body.isBlank()) throw IOException("规则响应为空")
            return body
        }
    }

    private fun parseRules(raw: String): List<AnimeRule>? = runCatching {
        val array = JSONArray(raw)
        buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                if (item.optBoolean("deprecated", false)) continue
                runCatching { AnimeRule.fromJson(item) }.getOrNull()?.let { add(it) }
            }
        }
    }.getOrNull()
}
