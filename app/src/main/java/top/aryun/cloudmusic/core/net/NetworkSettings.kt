package top.aryun.cloudmusic.core.net

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.ContextCompat
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * 番剧设置的网络面板：Bangumi / 规则仓库 / 图片加速，以及全局代理。
 *
 * 代理通过动态 [ProxySelector] 挂到所有 OkHttp 客户端上，启用后对整个 App 生效；
 * WebView 另外用 AndroidX WebKit 的 ProxyController 覆盖。
 */
object NetworkSettings {
    private const val PREF_NAME = "yuefan_network"
    private const val KEY_BANGUMI = "bangumi_acceleration"
    private const val KEY_RULES = "rules_mirror"
    private const val KEY_IMAGE = "image_acceleration"
    private const val KEY_PROXY_ENABLED = "proxy_enabled"
    private const val KEY_PROXY_URL = "proxy_url"
    private const val KEY_PROXY_TEST_URL = "proxy_test_url"

    const val BANGUMI_MIRROR = "mirror"
    const val BANGUMI_DIRECT = "direct"
    const val IMAGE_MIRROR = "mirror"
    const val IMAGE_DIRECT = "direct"
    const val RULES_GHPROXY = "ghproxy"
    const val RULES_GHFAST = "ghfast"
    const val RULES_GITCODE = "gitcode"
    const val RULES_DIRECT = "direct"

    private lateinit var prefs: SharedPreferences
    private lateinit var appContext: Context
    private var selectorInstalled = false
    private var baseSelector: ProxySelector? = null

    /** 设置页/播放页用它触发重组；实际网络请求每次直接读 prefs。 */
    val revision = MutableStateFlow(0)

    fun init(context: Context) {
        if (::prefs.isInitialized) {
            applyWebViewProxy()
            return
        }
        appContext = context.applicationContext
        prefs = appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        installProxySelector()
        applyWebViewProxy()
    }

    var bangumiAcceleration: String
        get() = prefs.getString(KEY_BANGUMI, BANGUMI_MIRROR) ?: BANGUMI_MIRROR
        set(value) = setString(KEY_BANGUMI, value)

    var rulesMirror: String
        get() = prefs.getString(KEY_RULES, RULES_GITCODE) ?: RULES_GITCODE
        set(value) = setString(KEY_RULES, value)

    var imageAcceleration: String
        get() = prefs.getString(KEY_IMAGE, IMAGE_MIRROR) ?: IMAGE_MIRROR
        set(value) = setString(KEY_IMAGE, value)

    var proxyEnabled: Boolean
        get() = prefs.getBoolean(KEY_PROXY_ENABLED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_PROXY_ENABLED, value).apply()
            revision.value++
            applyWebViewProxy()
        }

    var proxyUrl: String
        get() = prefs.getString(KEY_PROXY_URL, "") ?: ""
        set(value) {
            setString(KEY_PROXY_URL, value.trim())
            applyWebViewProxy()
        }

    var proxyTestUrl: String
        get() = prefs.getString(KEY_PROXY_TEST_URL, "https://api.bgm.tv") ?: "https://api.bgm.tv"
        set(value) = setString(KEY_PROXY_TEST_URL, value.trim())

    private fun setString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
        revision.value++
    }

    /** KazumiRules 仓库的基地址（末尾带 /）。 */
    fun rulesBase(mode: String = rulesMirror): String = when (mode) {
        RULES_GHPROXY -> "https://gh-proxy.org/https://raw.githubusercontent.com/Predidit/KazumiRules/main/"
        RULES_GHFAST -> "https://ghfast.top/https://raw.githubusercontent.com/Predidit/KazumiRules/main/"
        RULES_GITCODE -> "https://raw.gitcode.com/gh_mirrors/ka/KazumiRules/raw/main/"
        else -> "https://raw.githubusercontent.com/Predidit/KazumiRules/main/"
    }

    fun isBangumiMirror(): Boolean = bangumiAcceleration != BANGUMI_DIRECT

    fun isImageMirror(): Boolean = imageAcceleration == IMAGE_MIRROR

    /** Coil/OkHttp 图片请求的 URL 重写：把 Bangumi 图源换成 wsrv.nl 镜像。 */
    fun rewriteImageRequest(request: Request): Request {
        val rewritten = rewriteImageUrl(request.url.toString()) ?: return request
        if (rewritten == request.url.toString()) return request
        return runCatching { request.newBuilder().url(rewritten).build() }.getOrDefault(request)
    }

    fun rewriteImageUrl(url: String): String? {
        if (!isImageMirror()) return url
        val uri = runCatching { URI(url) }.getOrNull() ?: return url
        if (!isBangumiImage(uri)) return url
        val source = buildString {
            append(uri.host)
            append(uri.path)
            if (uri.rawQuery != null) {
                append('?')
                append(uri.rawQuery)
            }
        }
        val encoded = URLEncoder.encode(source, "UTF-8")
        val suffix = if (uri.path.lowercase().endsWith(".gif")) "&n=-1" else ""
        return "https://wsrv.nl/?url=$encoded$suffix"
    }

    private fun isBangumiImage(uri: URI): Boolean {
        if (uri.scheme != "http" && uri.scheme != "https") return false
        if (uri.host == "lain.bgm.tv") return true
        if (uri.host != "api.bgm.tv") return false
        val segments = uri.path.orEmpty().trim('/').split('/')
        if (segments.size != 4 || segments[0] != "v0" || segments[3] != "image") return false
        if (segments[1] !in setOf("subjects", "characters", "persons")) return false
        val id = segments[2].toIntOrNull() ?: return false
        return id > 0
    }

    fun parseProxy(url: String = proxyUrl): Triple<Proxy.Type, String, Int>? {
        val raw = url.trim()
        if (raw.isEmpty()) return null
        val normalized = if (raw.contains("://")) raw else "http://$raw"
        val uri = runCatching { URI(normalized) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: "http"
        val host = uri.host ?: return null
        val defaultPort = when (scheme) {
            "socks", "socks5" -> 1080
            "https" -> 443
            else -> 8080
        }
        val port = if (uri.port in 1..65535) uri.port else defaultPort
        val type = if (scheme.startsWith("socks")) Proxy.Type.SOCKS else Proxy.Type.HTTP
        return Triple(type, host, port)
    }

    fun proxyAddress(url: String = proxyUrl): String? {
        val parsed = parseProxy(url) ?: return null
        val scheme = if (parsed.first == Proxy.Type.SOCKS) "socks5" else "http"
        return "$scheme://${parsed.second}:${parsed.third}"
    }

    private fun installProxySelector() {
        if (selectorInstalled) return
        baseSelector = ProxySelector.getDefault()
        val delegate = baseSelector
        ProxySelector.setDefault(object : ProxySelector() {
            override fun select(uri: URI): List<Proxy> {
                if (!proxyEnabled) {
                    return delegate?.select(uri) ?: listOf(Proxy.NO_PROXY)
                }
                val parsed = parseProxy(proxyUrl)
                if (parsed == null) {
                    return delegate?.select(uri) ?: listOf(Proxy.NO_PROXY)
                }
                val host = uri.host.orEmpty()
                if (host == "localhost" || host == "127.0.0.1" || host == "::1") {
                    return listOf(Proxy.NO_PROXY)
                }
                return listOf(Proxy(parsed.first, InetSocketAddress(parsed.second, parsed.third)))
            }

            override fun connectFailed(uri: URI, sa: SocketAddress, ioe: IOException) {
                delegate?.connectFailed(uri, sa, ioe)
            }
        })
        selectorInstalled = true
    }

    /** 测试代理：显式指定代理地址，不依赖全局开关。 */
    suspend fun testProxy(proxy: String, testUrl: String): Result<Unit> = withContext(Dispatchers.IO) {
        val parsed = parseProxy(proxy)
            ?: return@withContext Result.failure(IllegalArgumentException("代理地址格式错误"))
        val url = testUrl.trim().ifBlank { "https://api.bgm.tv" }
        val client = OkHttpClient.Builder()
            .proxy(Proxy(parsed.first, InetSocketAddress(parsed.second, parsed.third)))
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
        runCatching {
            client.newCall(Request.Builder().url(url).header("User-Agent", "NekoMusicA").build()).execute().use {
                if (!it.isSuccessful) throw IOException("HTTP ${it.code}")
            }
        }
    }

    /** WebView（播放页视频源解析）也走同一个代理。 */
    fun applyWebViewProxy() {
        if (!::appContext.isInitialized) return
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) return
        val executor = ContextCompat.getMainExecutor(appContext)
        val address = if (proxyEnabled) proxyAddress() else null
        runCatching {
            if (address != null) {
                val config = ProxyConfig.Builder().addProxyRule(address).build()
                ProxyController.getInstance().setProxyOverride(config, executor) {}
            } else {
                ProxyController.getInstance().clearProxyOverride(executor) {}
            }
        }
    }
}
