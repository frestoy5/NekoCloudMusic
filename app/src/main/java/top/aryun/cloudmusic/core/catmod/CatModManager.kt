package top.aryun.cloudmusic.core.catmod

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import top.aryun.cloudmusic.core.catmod.manifest.ModManifest
import top.aryun.cloudmusic.core.catmod.manifest.ModManifestParser
import top.aryun.cloudmusic.core.catmod.pack.ModPackage
import top.aryun.cloudmusic.core.catmod.pack.PackPaths
import java.io.File
import java.security.MessageDigest

/** 猫音进化：已安装的模组记录（清单、摘要、启停、用户授权与设置）。 */
@Serializable
data class CatMod(
    val manifest: ModManifest,
    val sha256: String,
    val enabled: Boolean = false,
    val grants: List<String> = emptyList(),
    val settings: Map<String, String> = emptyMap(),
    val isPackage: Boolean = false,
    val installedAt: Long = 0L,
)

/**
 * 猫音进化模组仓库。
 *
 * 清单格式与 NeriPlayer 模组完全兼容：`@neri 1` 开头的是 Neri 模组，否则按洛雪（LX）自定义源解析；
 * 支持单文件脚本与 ZIP 模组包。已安装模组的状态存在 `catmods/index.json`，脚本内容存在独立目录。
 */
class CatModManager(context: Context) {
    private val root = File(context.applicationContext.noBackupFilesDir, "catmods").apply { mkdirs() }
    private val modsDir = File(root, "mods").apply { mkdirs() }
    private val index = File(root, "index.json")
    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val _mods = MutableStateFlow(readIndex())
    val mods: StateFlow<List<CatMod>> = _mods.asStateFlow()

    private fun readIndex(): List<CatMod> = runCatching {
        if (!index.exists()) return emptyList<CatMod>()
        json.decodeFromString<List<CatMod>>(index.readText())
    }.getOrDefault(emptyList())

    private fun writeIndex(list: List<CatMod>) {
        index.writeText(json.encodeToString(list))
        _mods.value = list
    }

    fun snapshot(): List<CatMod> = _mods.value

    suspend fun install(bytes: ByteArray, language: String = ""): CatMod = withContext(Dispatchers.IO) {
        val pkg = ModPackage.read(bytes)
        val script = pkg.script
        val words = readWords(pkg)
        val manifest = ModManifestParser.parse(script, language, words = words)
        val sha = sha256(script)
        val record = CatMod(
            manifest = manifest,
            sha256 = sha,
            isPackage = pkg.isPackage,
            installedAt = System.currentTimeMillis(),
        )
        mutex.withLock {
            val file = File(modsDir, "${safeName(manifest.id)}.${if (pkg.isPackage) "zip" else "js"}")
            file.writeBytes(bytes)
            val next = snapshot().filterNot { it.manifest.id == manifest.id } + record
            writeIndex(next)
        }
        record
    }

    suspend fun uninstall(id: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            File(modsDir, "${safeName(id)}.js").delete()
            File(modsDir, "${safeName(id)}.zip").delete()
            writeIndex(snapshot().filterNot { it.manifest.id == id })
        }
    }

    suspend fun setEnabled(id: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        mutex.withLock {
            writeIndex(snapshot().map { if (it.manifest.id == id) it.copy(enabled = enabled) else it })
        }
    }

    suspend fun setGrant(id: String, permissionId: String, granted: Boolean) = withContext(Dispatchers.IO) {
        mutex.withLock {
            writeIndex(snapshot().map { mod ->
                if (mod.manifest.id != id) mod
                else mod.copy(grants = if (granted) (mod.grants + permissionId).distinct() else mod.grants - permissionId)
            })
        }
    }

    suspend fun setSetting(id: String, key: String, value: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            writeIndex(snapshot().map { mod ->
                if (mod.manifest.id != id) mod else mod.copy(settings = mod.settings + (key to value))
            })
        }
    }

    suspend fun readScript(id: String): String? = withContext(Dispatchers.IO) {
        val mod = snapshot().firstOrNull { it.manifest.id == id } ?: return@withContext null
        val file = File(modsDir, "${safeName(id)}.${if (mod.isPackage) "zip" else "js"}")
        if (!file.exists()) return@withContext null
        val bytes = file.readBytes()
        runCatching { if (mod.isPackage) ModPackage.read(bytes).script else bytes.toString(Charsets.UTF_8) }.getOrNull()
    }

    private fun readWords(pkg: ModPackage): Map<String, String> {
        val out = HashMap<String, String>()
        for (path in pkg.sizes.keys) {
            if (!path.startsWith(PackPaths.WORDS) || !path.endsWith(".json")) continue
            val text = pkg.text(path) ?: continue
            runCatching {
                val root = Json.parseToJsonElement(text).jsonObject
                root.forEach { (k, v) ->
                    val value = (v as? kotlinx.serialization.json.JsonPrimitive)?.content ?: return@forEach
                    out[k] = value
                    out["$k:${path.substringAfter(PackPaths.WORDS).substringBeforeLast('.')}"] = value
                }
            }
        }
        return out
    }

    private fun safeName(id: String): String = id.replace(Regex("[^A-Za-z0-9_.-]"), "_").take(120)

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xFF) }
}
