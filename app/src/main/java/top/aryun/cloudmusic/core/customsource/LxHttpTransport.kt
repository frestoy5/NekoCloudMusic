// Adapted from Mei (https://github.com/ljyh223/Mei), Apache-2.0.
// See app/src/main/assets/licenses/CUSTOM_SOURCE_NOTICE.txt.
package top.aryun.cloudmusic.core.customsource

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Anonymous network client for user-imported scripts. It never shares app cookies or credentials. */
class LxHttpTransport(private val client: OkHttpClient = anonymousClient) : AutoCloseable {
    private val calls = ConcurrentHashMap<String, Call>()
    private val cancelled = ConcurrentHashMap.newKeySet<String>()

    suspend fun request(raw: String): String {
        require(raw.length <= 2 * 1024 * 1024) { "Request too large" }
        val input = customSourceJson.parseToJsonElement(raw).jsonObject
        val id = input.stringValue("id")
        val options = input["options"] as? JsonObject ?: JsonObject(emptyMap())
        val method = options.stringValue("method", "GET").uppercase()
        val builder = Request.Builder().url(input.stringValue("url"))
            .header("User-Agent", "Mozilla/5.0")
        (options["headers"] as? JsonObject)?.forEach { (k, v) ->
            if (v is JsonPrimitive) builder.header(k, v.content)
        }
        val contentType = (options["headers"] as? JsonObject)?.entries
            ?.firstOrNull { it.key.equals("content-type", true) }
            ?.value?.let { (it as? JsonPrimitive)?.content }
        val form = options["form"] as? JsonObject
        val formData = options["formData"] as? JsonObject
        val body = when {
            form != null -> FormBody.Builder().apply {
                form.forEach { (k, v) -> (v as? JsonPrimitive)?.content?.let { add(k, it) } }
            }.build()
            formData != null -> MultipartBody.Builder().setType(MultipartBody.FORM).apply {
                formData.forEach { (k, v) ->
                    addFormDataPart(k, (v as? JsonPrimitive)?.content ?: v.toString())
                }
            }.build()
            options["body"] != null && options["body"] != JsonNull -> {
                val value = options.getValue("body")
                val text = if (value is JsonPrimitive) value.content else value.toString()
                text.toRequestBody((contentType ?: "application/json").toMediaTypeOrNull())
            }
            method !in setOf("GET", "HEAD") -> ByteArray(0).toRequestBody(null)
            else -> null
        }
        val call = client.newCall(builder.method(method, body).build())
        call.timeout().timeout(options.longValue("timeout", 8_000).coerceIn(1, 15_000), TimeUnit.MILLISECONDS)
        synchronized(calls) {
            require(calls.size < 16) { "Too many concurrent requests" }
            calls[id] = call
            if (cancelled.remove(id)) call.cancel()
        }
        return try {
            suspendCancellableCoroutine { cont ->
                cont.invokeOnCancellation { call.cancel() }
                call.enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        if (cont.isActive) cont.resumeWithException(e)
                    }

                    override fun onResponse(call: Call, response: Response) {
                        try {
                            val result = response.use {
                                val body = it.body
                                if (body == null) {
                                    buildJsonObject {
                                        put("statusCode", it.code)
                                        put("statusMessage", it.message)
                                        put("headers", buildJsonObject {
                                            it.headers.names().forEach { name -> put(name.lowercase(), it.header(name)) }
                                        })
                                        put("body", JsonPrimitive(""))
                                    }.toString()
                                } else {
                                    val source = body.source()
                                    source.request(MAX_BODY + 1)
                                    require(source.buffer.size <= MAX_BODY) { "Response too large" }
                                    val text = source.buffer.readString(contentTypeCharset(it))
                                    val parsed = if (it.header("Content-Type").orEmpty().contains("json", true)) {
                                        runCatching { customSourceJson.parseToJsonElement(text) }.getOrElse { JsonPrimitive(text) }
                                    } else {
                                        JsonPrimitive(text)
                                    }
                                    buildJsonObject {
                                        put("statusCode", it.code)
                                        put("statusMessage", it.message)
                                        put("headers", buildJsonObject {
                                            it.headers.names().forEach { name -> put(name.lowercase(), it.header(name)) }
                                        })
                                        put("body", parsed)
                                    }.toString()
                                }
                            }
                            if (cont.isActive) cont.resume(result)
                        } catch (e: Exception) {
                            if (cont.isActive) cont.resumeWithException(e)
                        }
                    }
                })
            }
        } finally {
            calls.remove(id, call)
        }
    }

    fun cancel(id: String) {
        if (cancelled.size < 128) cancelled.add(id)
        calls.remove(id)?.cancel()
    }

    override fun close() {
        calls.values.forEach(Call::cancel)
        calls.clear()
        cancelled.clear()
    }

    private fun contentTypeCharset(response: Response): java.nio.charset.Charset =
        response.body?.contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8

    companion object {
        private const val MAX_BODY = 2L * 1024 * 1024
        private val anonymousClient = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }
}
