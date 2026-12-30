// Adapted from Mei (https://github.com/ljyh223/Mei), Apache-2.0.
package top.aryun.cloudmusic.core.customsource

import com.dokar.quickjs.QuickJs
import com.dokar.quickjs.binding.asyncFunction
import com.dokar.quickjs.binding.function
import com.dokar.quickjs.evaluate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.*
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Runs one LX script in a private QuickJS context. A fresh context is used for each
 * resolution, so a broken or cancelled script cannot poison another script.
 */
class LxRuntime(
    private val preload: String,
    private val httpFactory: () -> LxHttpTransport = { LxHttpTransport() },
) {
    suspend fun <T> use(script: LxScriptInfo, code: String, block: suspend Session.() -> T): T =
        withContext(Dispatchers.Default) {
            withTimeout(25_000) {
                val http = httpFactory()
                val js = QuickJs.create(Dispatchers.IO)
                val timers = ConcurrentHashMap<String, CompletableDeferred<Unit>>()
                try {
                    js.memoryLimit = 32L * 1024 * 1024
                    js.maxStackSize = 512L * 1024
                    js.asyncFunction("__meiHttp") { args -> http.request(args[0] as String) }
                    js.function("__meiCancel") { args -> http.cancel(args[0] as String); null }
                    js.function("__meiCrypto") { args -> LxCrypto.invoke(args[0] as String) }
                    js.asyncFunction("__meiDelay") { args ->
                        val id = args[0] as String
                        val timer = timers.getOrPut(id) { CompletableDeferred() }
                        try {
                            withTimeoutOrNull((args[1] as Number).toLong().coerceIn(1, 15_000)) {
                                timer.await()
                                null
                            }
                        } finally {
                            timers.remove(id)
                        }
                    }
                    js.function("__meiClearTimer") { args ->
                        timers.getOrPut(args[0] as String) { CompletableDeferred() }.complete(Unit)
                        null
                    }
                    js.evaluate<Any?>(preload, filename = "lx-host.js")
                    val info = buildJsonObject {
                        put("name", script.name)
                        put("version", script.version)
                        put("author", script.author)
                        put("description", script.description)
                        put("homepage", script.homepage)
                        put("rawScript", code)
                    }
                    js.evaluate<Any?>("__meiHost.setup($info)")
                    var evalError: Throwable? = null
                    try {
                        js.evaluate<Any?>(code, filename = "user-source.js")
                    } catch (error: kotlinx.coroutines.CancellationException) {
                        throw error
                    } catch (error: Throwable) {
                        // Community scripts often start an update check after sending
                        // `inited`. QuickJS-kt waits for that background request and
                        // turns its network failure into an evaluation error. If the
                        // script already initialized, the handlers are registered and
                        // the background failure must not invalidate the source.
                        evalError = error
                    }
                    val initialized = runCatching {
                        js.evaluate<Boolean>("__meiHost.isInited()")
                    }.getOrDefault(false)
                    if (!initialized) {
                        throw evalError ?: IllegalStateException("脚本没有发送初始化完成事件")
                    }
                    val raw = js.evaluate<String>("__meiHost.capabilities()")
                    val sources = customSourceJson.decodeFromString<Map<String, LxCapability>>(raw)
                        .filter { (id, capability) ->
                            id in LX_SOURCE_IDS &&
                                capability.type == "music" &&
                                "musicUrl" in capability.actions
                        }
                    require(sources.isNotEmpty()) { "脚本没有可用的 musicUrl 能力" }
                    Session(js, sources).block()
                } finally {
                    http.close()
                    js.close()
                }
            }
        }

    class Session internal constructor(
        private val js: QuickJs,
        val sources: Map<String, LxCapability>,
    ) {
        suspend fun musicUrl(source: String, musicInfo: JsonObject, quality: String): String {
            val key = "result_" + UUID.randomUUID().toString().replace("-", "")
            val request = buildJsonObject {
                put("source", source)
                put("action", "musicUrl")
                put("info", buildJsonObject {
                    put("type", JsonPrimitive(quality))
                    put("musicInfo", musicInfo)
                })
            }
            js.evaluate<Any?>("__meiHost.request(${JsonPrimitive(key)}, $request)")
            return js.evaluate<String>("__meiHost.result(${JsonPrimitive(key)})")
        }
    }
}

data class LxScriptInfo(
    val id: String,
    val name: String,
    val version: String = "",
    val author: String = "",
    val description: String = "",
    val homepage: String = "",
)
