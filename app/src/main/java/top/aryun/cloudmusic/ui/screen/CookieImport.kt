package top.aryun.cloudmusic.ui.screen

import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.model.Source
import top.aryun.cloudmusic.core.net.BiliApi
import top.aryun.cloudmusic.core.net.KugouApi
import top.aryun.cloudmusic.core.net.MiguApi
import top.aryun.cloudmusic.core.net.NeteaseApi
import top.aryun.cloudmusic.ui.components.SegmentedGroup
import top.aryun.cloudmusic.ui.components.SettingBlockItem
import top.aryun.cloudmusic.ui.widgets.Button
import top.aryun.cloudmusic.ui.widgets.OutlinedTextField
import top.aryun.cloudmusic.ui.widgets.TextButton

private val COOKIE_ATTRIBUTES = setOf(
    "path", "domain", "expires", "max-age", "samesite", "secure", "httponly", "priority",
)

private data class CookieSpec(
    val requiredNames: String,
    val valid: (Map<String, String>) -> Boolean,
    val save: suspend (Map<String, String>) -> Unit,
)

private fun cookieSpec(source: Source): CookieSpec = when (source) {
    Source.NETEASE -> CookieSpec(
        requiredNames = "MUSIC_U",
        valid = { !it["MUSIC_U"].isNullOrBlank() },
        save = { cookies ->
            AppGraph.store.saveNeteaseCookies(cookies)
            NeteaseApi.syncCookies()
            runCatching { NeteaseApi.refreshAccount() }
        },
    )
    Source.KUGOU -> CookieSpec(
        requiredNames = "token、userid",
        valid = { !it["token"].isNullOrBlank() && !it["userid"].isNullOrBlank() },
        save = { cookies ->
            AppGraph.store.saveCookies(Source.KUGOU, cookies)
            AppGraph.kugou.seed(cookies)
            runCatching { KugouApi.refreshProfile() }
        },
    )
    Source.BILIBILI -> CookieSpec(
        requiredNames = "SESSDATA",
        valid = { !it["SESSDATA"].isNullOrBlank() },
        save = { cookies ->
            BiliApi.saveWebCookies(cookies)
            runCatching { BiliApi.refreshProfile() }
        },
    )
    Source.QQ -> CookieSpec(
        requiredNames = "uin/wxuin、qm_keyst/qqmusic_key",
        valid = { cookies ->
            val uin = (cookies["uin"] ?: cookies["wxuin"]).orEmpty().filter(Char::isDigit)
            uin.isNotEmpty() && uin != "0" &&
                (!cookies["qm_keyst"].isNullOrBlank() || !cookies["qqmusic_key"].isNullOrBlank())
        },
        save = { cookies ->
            AppGraph.store.saveCookies(Source.QQ, cookies)
            val uin = (cookies["uin"] ?: cookies["wxuin"]).orEmpty().filter(Char::isDigit)
            if (uin.isNotBlank() && uin != "0") AppGraph.store.saveDisplayName(Source.QQ, "QQ $uin")
        },
    )
    Source.KUWO -> CookieSpec(
        requiredNames = "userid、sid/websid",
        valid = { cookies ->
            !cookies["userid"].isNullOrBlank() &&
                (!cookies["sid"].isNullOrBlank() || !cookies["websid"].isNullOrBlank())
        },
        save = { cookies ->
            AppGraph.store.saveCookies(Source.KUWO, cookies)
            val userid = cookies["userid"].orEmpty()
            if (userid.isNotBlank()) AppGraph.store.saveDisplayName(Source.KUWO, "酷我 $userid")
        },
    )
    Source.MIGU -> CookieSpec(
        requiredNames = "pacmtoken / mg_auth_pacmtoken / mg_auth_utoken / migu_music_token",
        valid = { cookies ->
            !cookies["pacmtoken"].isNullOrBlank() ||
                !cookies["mg_auth_pacmtoken"].isNullOrBlank() ||
                !cookies["mg_auth_utoken"].isNullOrBlank() ||
                !cookies["migu_music_token"].isNullOrBlank()
        },
        save = { cookies ->
            AppGraph.store.saveCookies(Source.MIGU, cookies)
            val name = cookies["mg_auth_msisdn"].orEmpty().ifBlank { cookies["mg_auth_uid"].orEmpty() }
            if (name.isNotBlank()) AppGraph.store.saveDisplayName(Source.MIGU, name)
            runCatching { MiguApi.refreshProfile() }
        },
    )
    else -> CookieSpec("", { false }, {})
}

/**
 * Cookie 导入登录：把浏览器里已登录账号的 Cookie 整段粘贴进来。
 * 支持 `name=value; name2=value2`、每行一个、JSON 对象 / 数组以及浏览器扩展导出的
 * `{ "cookies": [{ "name": ..., "value": ... }] }`。
 */
@Composable
internal fun CookieImportContent(nav: NavController, source: Source) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val spec = remember(source) { cookieSpec(source) }
    var raw by remember(source) { mutableStateOf("") }
    var status by remember(source) { mutableStateOf<String?>(null) }
    var busy by remember(source) { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SegmentedGroup {
            item(key = "cookieForm") {
                SettingBlockItem(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        stringResource(R.string.lgn_cookie_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = raw,
                        onValueChange = { raw = it },
                        label = stringResource(R.string.lgn_cookie_label),
                        placeholder = stringResource(R.string.lgn_cookie_placeholder),
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        stringResource(R.string.lgn_cookie_required, spec.requiredNames),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            val clip = context.getSystemService(ClipboardManager::class.java)
                            val text = clip?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            if (text.isBlank()) {
                                Toast.makeText(context, R.string.lgn_cookie_clipboard_empty, Toast.LENGTH_SHORT).show()
                            } else {
                                raw = text
                                status = null
                            }
                        }) { Text(stringResource(R.string.lgn_cookie_paste)) }
                    }
                }
            }
        }
        status?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Button(
            onClick = {
                if (busy) return@Button
                val cookies = parseCookieInput(raw)
                if (cookies.isEmpty()) {
                    status = context.getString(R.string.lgn_cookie_invalid)
                    return@Button
                }
                if (!spec.valid(cookies)) {
                    status = context.getString(R.string.lgn_cookie_missing, spec.requiredNames)
                    return@Button
                }
                busy = true
                scope.launch {
                    runCatching { spec.save(cookies) }
                        .onSuccess {
                            Toast.makeText(context, R.string.lgn_cookie_imported, Toast.LENGTH_SHORT).show()
                            nav.popBackStack()
                        }
                        .onFailure {
                            status = it.message ?: context.getString(R.string.lgn_cookie_save_failed)
                        }
                    busy = false
                }
            },
            enabled = !busy && raw.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.lgn_cookie_import)) }
    }
}

internal fun parseCookieInput(raw: String): Map<String, String> {
    val text = raw.trim().removePrefix("Cookie:").trim()
    if (text.isEmpty()) return emptyMap()
    if (text.startsWith("{") || text.startsWith("[")) {
        val parsed = parseCookieJson(text)
        if (parsed.isNotEmpty()) return parsed
    }
    val out = LinkedHashMap<String, String>()
    text.split(';', '\n', '\r').forEach { part ->
        val pair = part.trim()
        if (pair.isEmpty()) return@forEach
        // 某些浏览器扩展导出的是制表符分隔的 Netscape Cookie 文件
        val tabParts = pair.split('\t')
        val candidate = if (tabParts.size >= 3 && tabParts[0].startsWith(".")) {
            "${tabParts[5]} = ${tabParts[6]}"
        } else {
            pair
        }
        val index = candidate.indexOf('=')
        if (index <= 0) return@forEach
        val name = candidate.substring(0, index).trim()
        val value = candidate.substring(index + 1).trim().removeSurrounding("\"")
        if (name.isBlank() || name.lowercase() in COOKIE_ATTRIBUTES) return@forEach
        out[name] = value
    }
    return out
}

private fun parseCookieJson(text: String): Map<String, String> {
    val out = LinkedHashMap<String, String>()
    runCatching {
        val root = JSONObject(text)
        val array = root.optJSONArray("cookies")
        if (array != null) {
            addCookieArray(array, out)
        } else {
            val keys = root.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (key.lowercase() in COOKIE_ATTRIBUTES) continue
                val value = root.opt(key)
                if (value is String || value is Number) out[key] = value.toString()
            }
        }
    }.onFailure {
        runCatching {
            addCookieArray(JSONArray(text), out)
        }
    }
    return out
}

private fun addCookieArray(array: JSONArray, out: MutableMap<String, String>) {
    for (i in 0 until array.length()) {
        val item = array.optJSONObject(i) ?: continue
        val name = item.optString("name").ifBlank { item.optString("key") }
        val value = item.optString("value")
        if (name.isNotBlank()) out[name] = value
    }
}
