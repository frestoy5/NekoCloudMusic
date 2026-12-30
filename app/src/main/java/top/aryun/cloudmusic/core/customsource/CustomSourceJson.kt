package top.aryun.cloudmusic.core.customsource

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.contentOrNull
import java.io.ByteArrayOutputStream
import java.io.InputStream

internal val customSourceJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

internal fun JsonObject.stringValue(key: String, default: String = ""): String =
    (get(key) as? JsonPrimitive)?.contentOrNull ?: default

internal fun JsonObject.longValue(key: String, default: Long = 0L): Long =
    (get(key) as? JsonPrimitive)?.longOrNull ?: default

internal fun InputStream.readLimited(limit: Int): ByteArray {
    val output = ByteArrayOutputStream(minOf(limit, 8192))
    val buffer = ByteArray(minOf(limit, 8192))
    while (output.size() < limit) {
        val count = read(buffer, 0, minOf(buffer.size, limit - output.size()))
        if (count < 0) break
        if (count > 0) output.write(buffer, 0, count)
    }
    return output.toByteArray()
}
