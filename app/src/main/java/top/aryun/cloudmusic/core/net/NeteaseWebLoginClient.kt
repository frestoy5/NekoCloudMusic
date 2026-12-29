package top.aryun.cloudmusic.core.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.brotli.dec.BrotliInputStream
import org.json.JSONObject
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.UUID
import java.util.zip.GZIPInputStream

internal data class NeteaseLoginOutcome(
    val success: Boolean,
    val code: Int,
    val message: String?,
    val cookies: Map<String, String>,
)

/**
 * 与 music.163.com 网页一致的手机号登录：短信验证码或密码（MD5）。
 *
 * 移植自 NeriPlayer 的 NeteaseWebLoginTransport / NeteasePhoneLoginClient：
 * 使用桌面 UA 发 weapi 请求、带上随机的 checkToken，并从响应 Cookie 或
 * x-refresh-token 读取登录凭据。YuefanBox 原先用移动端 EAPI 直调，
 * 缺少网页登录所需的 checkToken 与 Cookie 环境，容易被网易风控返回登录失败。
 */
internal class NeteaseWebLoginClient {
    private val cookieStore: MutableMap<String, MutableList<Cookie>> = mutableMapOf()
    private val cookieLock = Any()

    @Volatile
    private var refreshToken: String = ""

    private val http = OkHttpClient.Builder()
        .cookieJar(object : CookieJar {
            override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                synchronized(cookieLock) {
                    cookies.forEach { fresh ->
                        removeCookie(fresh)
                        if (fresh.isUsable()) {
                            cookieStore.getOrPut(fresh.domain) { mutableListOf() }.add(fresh)
                        }
                    }
                }
            }

            override fun loadForRequest(url: HttpUrl): List<Cookie> = synchronized(cookieLock) {
                val now = System.currentTimeMillis()
                cookieStore.values.forEach { list -> list.removeAll { it.expiresAt <= now } }
                cookieStore.values.asSequence().flatMap { it.asSequence() }
                    .filter { it.expiresAt > now && it.matches(url) }
                    .toList()
            }
        })
        .build()

    fun reset() {
        synchronized(cookieLock) { cookieStore.clear() }
        refreshToken = ""
    }

    /** 只带入设备标识类 Cookie，账号凭据一律由本次登录重新签发。 */
    fun seed(cookies: Map<String, String>) {
        if (cookies.isEmpty()) return
        synchronized(cookieLock) {
            val list = cookieStore.getOrPut("music.163.com") { mutableListOf() }
            cookies.forEach { (name, value) ->
                if (name.isBlank() || value.isBlank()) return@forEach
                val cookie = runCatching {
                    Cookie.Builder().name(name).value(value).domain("music.163.com").path("/").build()
                }.getOrNull() ?: return@forEach
                list.removeAll { it.name == cookie.name && it.domain == cookie.domain && it.path == cookie.path }
                list.add(cookie)
            }
        }
    }

    fun cookies(): Map<String, String> = synchronized(cookieLock) {
        val out = LinkedHashMap<String, String>()
        cookieStore.values.forEach { list -> list.forEach { out[it.name] = it.value } }
        out
    }

    suspend fun sendCaptcha(phone: String, countryCode: Int = 86): NeteaseLoginOutcome =
        withContext(Dispatchers.IO) {
            val json = post(
                "/weapi/sms/captcha/sent",
                mapOf("cellphone" to phone, "ctcode" to countryCode.toString()),
            )
            val code = json.optInt("code", -1)
            val message = json.optString("message").ifBlank { json.optString("msg") }.ifBlank { null }
            NeteaseLoginOutcome(code == 200, code, message, emptyMap())
        }

    suspend fun loginBySms(phone: String, captcha: String, countryCode: Int = 86): NeteaseLoginOutcome =
        login(
            path = "/weapi/login/cellphone",
            params = linkedMapOf(
                "phone" to phone,
                "countrycode" to countryCode.toString(),
                "captcha" to captcha.trim(),
                "rememberLogin" to "true",
            ),
        )

    suspend fun loginByPassword(phone: String, password: String, countryCode: Int = 86): NeteaseLoginOutcome =
        login(
            path = "/weapi/w/login/cellphone",
            params = linkedMapOf<String, Any>(
                "phone" to phone,
                "password" to NeteaseCrypto.md5Hex(password),
                "rememberLogin" to "true",
            ).apply {
                if (countryCode != 86) put("countrycode", countryCode.toString())
            },
        )

    private suspend fun login(path: String, params: Map<String, Any>): NeteaseLoginOutcome =
        withContext(Dispatchers.IO) {
            refreshToken = ""
            val json = post(path, params + ("checkToken" to UUID.randomUUID().toString().replace("-", "")))
            val code = json.optInt("code", -1)
            val message = json.optString("message").ifBlank { json.optString("msg") }.ifBlank { null }
            if (code != 200) return@withContext NeteaseLoginOutcome(false, code, message, emptyMap())
            val cookies = cookies().toMutableMap()
            if (cookies["MUSIC_U"].isNullOrBlank() && refreshToken.isNotBlank()) {
                cookies["MUSIC_U"] = refreshToken
            }
            if (cookies["MUSIC_U"].isNullOrBlank()) {
                NeteaseLoginOutcome(false, code, message ?: "登录成功但没有拿到账号 Cookie", emptyMap())
            } else {
                NeteaseLoginOutcome(true, code, null, cookies)
            }
        }

    private fun post(path: String, params: Map<String, Any>): JSONObject {
        val url = "https://music.163.com$path"
        val encrypted = NeteaseCrypto.weApiEncrypt(params)
        val form = FormBody.Builder(StandardCharsets.UTF_8).apply {
            encrypted.forEach { (k, v) -> add(k, v) }
        }.build()
        val request = Request.Builder()
            .url(url)
            .header("Accept", "*/*")
            .header("Accept-Encoding", "gzip, br")
            .header("Accept-Language", "zh-CN,zh-Hans;q=0.9")
            .header("Cache-Control", "no-cache")
            .header("Pragma", "no-cache")
            .header("Referer", "https://music.163.com/")
            .header("Origin", "https://music.163.com")
            .header("User-Agent", NETEASE_WEB_UA)
            .header("x-os", "web")
            .header("x-channelsource", "undefined")
            .header("nm-gcore-status", "1")
            .post(form)
            .build()
        http.newCall(request).execute().use { response ->
            refreshToken = response.header("x-refresh-token").orEmpty()
            val body = response.body ?: throw IOException("Empty NetEase login response")
            val encoding = response.header("Content-Encoding")?.lowercase(Locale.ROOT)
            val bytes = when (encoding) {
                "br" -> BrotliInputStream(body.byteStream()).use { it.readBytes() }
                "gzip" -> GZIPInputStream(body.byteStream()).use { it.readBytes() }
                else -> body.bytes()
            }
            val text = String(bytes, StandardCharsets.UTF_8)
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}: ${text.take(300)}")
            if (text.isBlank()) throw IOException("网易云登录响应为空")
            return runCatching { JSONObject(text) }
                .getOrElse { throw IOException("网易云登录响应不是 JSON (${text.length} 字符)") }
        }
    }

    private fun removeCookie(fresh: Cookie) {
        cookieStore.values.forEach { list ->
            list.removeAll { it.name == fresh.name && it.domain == fresh.domain && it.path == fresh.path }
        }
    }

    private fun Cookie.isUsable(): Boolean = value.isNotBlank() && expiresAt > System.currentTimeMillis()

    private companion object {
        const val NETEASE_WEB_UA =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/149.0.0.0 Safari/537.36 Edg/149.0.0.0"
    }
}
