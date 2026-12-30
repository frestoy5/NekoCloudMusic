package top.aryun.cloudmusic.core.customsource

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import java.io.File

/** Persistent metadata and script-file store for user-imported custom sources. */
class CustomSourceStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val dir = File(context.noBackupFilesDir, "custom_sources").apply { mkdirs() }
    private val mutex = Mutex()

    private val _sources = MutableStateFlow(read())
    val sources: StateFlow<List<CustomSource>> = _sources.asStateFlow()

    private fun read(): List<CustomSource> {
        val raw = prefs.getString(KEY_SOURCES, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            customSourceJson.decodeFromString<List<CustomSource>>(raw)
        }.getOrDefault(emptyList())
    }

    fun snapshot(): List<CustomSource> = _sources.value

    fun preferCustom(): Boolean = prefs.getBoolean(KEY_PREFER_CUSTOM, true)

    fun setPreferCustom(value: Boolean) {
        prefs.edit().putBoolean(KEY_PREFER_CUSTOM, value).apply()
    }

    private fun persist(list: List<CustomSource>) {
        prefs.edit().putString(KEY_SOURCES, customSourceJson.encodeToString(list)).apply()
        _sources.value = list
    }

    suspend fun add(source: CustomSource, code: String) = mutex.withLock {
        require(source.id.matches(ID_REGEX)) { "Invalid source id" }
        val bytes = code.toByteArray(Charsets.UTF_8)
        require(bytes.size in 1..MAX_CUSTOM_SOURCE_BYTES) { "Script too large" }
        val file = File(dir, "${source.id}.js")
        val temp = File(dir, "${source.id}.js.tmp")
        temp.writeBytes(bytes)
        if (!temp.renameTo(file)) {
            temp.delete()
            throw java.io.IOException("Cannot save source file")
        }
        val current = snapshot()
        val existing = current.firstOrNull { it.id == source.id }
        if (existing == null && current.size >= MAX_CUSTOM_SOURCES) {
            file.delete()
            throw IllegalStateException("最多导入 $MAX_CUSTOM_SOURCES 个音源，请先删除不用的音源")
        }
        val merged = if (existing == null) {
            current + source
        } else {
            current.map {
                if (it.id == source.id) {
                    source.copy(enabled = existing.enabled, variables = existing.variables)
                } else it
            }
        }
        persist(merged)
    }

    suspend fun update(id: String, transform: (CustomSource) -> CustomSource) = mutex.withLock {
        var changed: CustomSource? = null
        val next = snapshot().map { source ->
            if (source.id == id) transform(source).also { changed = it } else source
        }
        if (changed != null) persist(next)
    }

    suspend fun setEnabled(id: String, enabled: Boolean) = update(id) { it.copy(enabled = enabled) }

    suspend fun setVariables(id: String, variables: Map<String, String>) = update(id) { source ->
        val allowed = source.userVariables.map { it.key }.toSet()
        source.copy(variables = variables.filterKeys { it in allowed }.mapValues { it.value.take(8192) })
    }

    suspend fun delete(id: String) = mutex.withLock {
        val next = snapshot().filterNot { it.id == id }
        if (id.matches(ID_REGEX)) File(dir, "$id.js").delete()
        persist(next)
    }

    suspend fun code(id: String): String {
        require(id.matches(ID_REGEX)) { "Invalid source id" }
        val file = File(dir, "$id.js")
        require(file.exists()) { "Script file is missing; re-import the source" }
        val bytes = file.inputStream().use { it.readLimited(MAX_CUSTOM_SOURCE_BYTES + 1) }
        require(bytes.size <= MAX_CUSTOM_SOURCE_BYTES) { "Script too large" }
        return bytes.toString(Charsets.UTF_8)
    }

    fun source(id: String): CustomSource? = snapshot().firstOrNull { it.id == id }

    private companion object {
        const val PREFS = "custom_sources"
        const val KEY_SOURCES = "sources_v1"
        const val KEY_PREFER_CUSTOM = "prefer_custom"
        val ID_REGEX = Regex("[a-f0-9]{64}")
    }
}
