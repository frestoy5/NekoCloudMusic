package top.aryun.cloudmusic.core.customsource

import kotlinx.serialization.Serializable
import top.aryun.cloudmusic.core.model.Source
import java.util.Locale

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
    /** MusicFree 插件声明的 platform（用于自动识别所属平台）。 */
    val platform: String = "",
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

/** Maps an LX capability key (wy/tx/kg/kw/mg) to the app's built-in source. */
internal fun lxSourceKeyToSource(key: String): Source? = when (key.lowercase(Locale.ROOT)) {
    "wy" -> Source.NETEASE
    "tx" -> Source.QQ
    "kg" -> Source.KUGOU
    "kw" -> Source.KUWO
    "mg" -> Source.MIGU
    else -> null
}

/**
 * Best-effort platform detection for a MusicFree source. Older imports stored the
 * plugin platform in [CustomSource.name], so fall back to that when `platform` is blank.
 */
fun CustomSource.platformSource(): Source? {
    if (!isMusicFree) return null
    val text = platform.ifBlank { name }.lowercase(Locale.ROOT)
    return when {
        text == "wy" || text.contains("netease") || text.contains("网易") -> Source.NETEASE
        text == "tx" || text.contains("qq") -> Source.QQ
        text == "kg" || text.contains("kugou") || text.contains("酷狗") -> Source.KUGOU
        text == "kw" || text.contains("kuwo") || text.contains("酷我") -> Source.KUWO
        text == "mg" || text.contains("migu") || text.contains("咪咕") -> Source.MIGU
        text.contains("bilibili") || text.contains("b站") -> Source.BILIBILI
        text.contains("youtube") -> Source.YOUTUBE
        else -> null
    }
}
