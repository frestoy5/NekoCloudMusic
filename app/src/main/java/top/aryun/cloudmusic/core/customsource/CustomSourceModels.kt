package top.aryun.cloudmusic.core.customsource

import kotlinx.serialization.Serializable

@Serializable
data class LxCapability(
    val name: String = "",
    val type: String = "music",
    val actions: List<String> = emptyList(),
    val qualitys: List<String> = emptyList(),
)

@Serializable
data class CustomSourceVariable(
    val key: String,
    val name: String = key,
)

/** 用户导入的 LX / MusicFree 音源。脚本正文单独保存在私有目录，不写进这个 JSON。 */
@Serializable
data class CustomSource(
    val id: String,
    val name: String,
    /** lx / mf */
    val type: String,
    val version: String = "",
    val author: String = "",
    val description: String = "",
    val homepage: String = "",
    val enabled: Boolean = true,
    /** LX：初始化时声明的来源能力（wy/tx/kg/kw/mg 等）。 */
    val sources: Map<String, LxCapability> = emptyMap(),
    /** MusicFree：插件是否实现了 search / getMediaSource。 */
    val canSearch: Boolean = false,
    val canResolve: Boolean = false,
    val userVariables: List<CustomSourceVariable> = emptyList(),
    val variables: Map<String, String> = emptyMap(),
) {
    val isLx: Boolean get() = type == "lx"
    val isMusicFree: Boolean get() = type == "mf"
}

internal val LX_SOURCE_IDS = setOf("wy", "tx", "kg", "kw", "mg", "local")
internal const val MAX_CUSTOM_SOURCES = 20
internal const val MAX_CUSTOM_SOURCE_BYTES = 1024 * 1024
