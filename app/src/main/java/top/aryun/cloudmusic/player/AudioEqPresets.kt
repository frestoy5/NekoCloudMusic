package top.aryun.cloudmusic.player

import androidx.annotation.StringRes
import top.aryun.cloudmusic.R
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 均衡器预设：10 个标准频段（31 / 62 / 125 / 250 / 500 / 1k / 2k / 4k / 8k / 16k Hz），
 * 数值单位为 millibel（100 = 1 dB），移植自 e-cells/E-cells-Music。
 */
data class EqPreset(
    val id: String,
    @StringRes val label: Int,
    val levels: List<Int>,
)

/** 酷狗风格的音效档案：EQ 曲线 + 低音/环绕开关和强度（0..1），移植自 E-cells。 */
data class EqProfile(
    val id: String,
    @StringRes val label: Int,
    @StringRes val description: Int,
    val levels: List<Int>,
    val bassBoost: Boolean,
    val bassStrength: Float,
    val surround: Boolean,
    val surroundStrength: Float,
)

val EQ_PRESETS = listOf(
    EqPreset("normal", R.string.eq_preset_flat, listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0)),
    EqPreset("pop", R.string.eq_preset_pop, listOf(0, 100, 250, 350, 300, 150, 100, 150, 250, 250)),
    EqPreset("rock", R.string.eq_preset_rock, listOf(400, 300, 100, -150, -200, -100, 200, 400, 450, 450)),
    EqPreset("vocal", R.string.eq_preset_vocal, listOf(-250, -150, 0, 250, 450, 500, 350, 150, 0, -150)),
    EqPreset("bass", R.string.eq_preset_bass, listOf(800, 700, 500, 250, 0, -100, -150, -200, -250, -300)),
    EqPreset("classical", R.string.eq_preset_classical, listOf(300, 250, 150, 0, 0, 0, 100, 200, 250, 300)),
    EqPreset("electronic", R.string.eq_preset_electronic, listOf(650, 500, 150, -100, -150, 0, 300, 500, 600, 700)),
    EqPreset("dance", R.string.eq_preset_dance, listOf(500, 400, 150, 0, -150, -300, -150, 150, 350, 450)),
    EqPreset("jazz", R.string.eq_preset_jazz, listOf(250, 200, 100, 0, 100, 150, 100, 150, 250, 250)),
    EqPreset("metal", R.string.eq_preset_metal, listOf(450, 300, 50, -200, -250, -150, 150, 350, 450, 500)),
    EqPreset("folk", R.string.eq_preset_folk, listOf(100, 150, 250, 300, 250, 150, 100, 100, 150, 200)),
    EqPreset("hiphop", R.string.eq_preset_hiphop, listOf(650, 550, 300, 50, -100, -100, 100, 250, 400, 450)),
    EqPreset("country", R.string.eq_preset_country, listOf(200, 250, 200, 50, -50, 0, 150, 250, 300, 250)),
    EqPreset("blues", R.string.eq_preset_blues, listOf(200, 250, 150, 50, 100, 200, 250, 250, 200, 150)),
    EqPreset("rnb", R.string.eq_preset_rnb, listOf(550, 450, 200, 0, -100, -50, 150, 300, 350, 300)),
    EqPreset("soft", R.string.eq_preset_soft, listOf(0, 0, 50, 100, 200, 250, 200, 100, -50, -150)),
    // 旧版 YuefanBox 的「高音增强」保留，方便老用户继续选中。
    EqPreset("treble", R.string.eq_preset_treble, listOf(0, 0, 0, 0, 0, 0, 100, 400, 600, 600)),
)

val EQ_PROFILES = listOf(
    EqProfile(
        id = "panorama",
        label = R.string.eq_profile_panorama,
        description = R.string.eq_profile_panorama_desc,
        levels = listOf(200, 150, 50, 0, -50, 0, 100, 200, 250, 200),
        bassBoost = true,
        bassStrength = 0.3f,
        surround = true,
        surroundStrength = 0.85f,
    ),
    EqProfile(
        id = "virtual3d",
        label = R.string.eq_profile_3d,
        description = R.string.eq_profile_3d_desc,
        levels = listOf(150, 100, 50, 0, 100, 100, 50, 100, 150, 150),
        bassBoost = true,
        bassStrength = 0.2f,
        surround = true,
        surroundStrength = 0.6f,
    ),
    EqProfile(
        id = "heavy_bass",
        label = R.string.eq_profile_bass,
        description = R.string.eq_profile_bass_desc,
        levels = listOf(900, 800, 600, 250, 0, -100, -150, -200, -150, -100),
        bassBoost = true,
        bassStrength = 0.95f,
        surround = false,
        surroundStrength = 0f,
    ),
    EqProfile(
        id = "pure_vocal",
        label = R.string.eq_profile_vocal,
        description = R.string.eq_profile_vocal_desc,
        levels = listOf(-200, -100, 50, 250, 450, 550, 400, 150, 0, -100),
        bassBoost = false,
        bassStrength = 0f,
        surround = false,
        surroundStrength = 0f,
    ),
    EqProfile(
        id = "live",
        label = R.string.eq_profile_live,
        description = R.string.eq_profile_live_desc,
        levels = listOf(300, 200, 80, -80, -150, 0, 200, 300, 350, 300),
        bassBoost = true,
        bassStrength = 0.35f,
        surround = true,
        surroundStrength = 0.6f,
    ),
    EqProfile(
        id = "night",
        label = R.string.eq_profile_night,
        description = R.string.eq_profile_night_desc,
        levels = listOf(-100, 0, 100, 200, 250, 150, 50, -50, -150, -300),
        bassBoost = true,
        bassStrength = 0.15f,
        surround = false,
        surroundStrength = 0f,
    ),
)

fun eqPresetById(id: String): EqPreset = EQ_PRESETS.firstOrNull { it.id == id } ?: EQ_PRESETS.first()

fun eqProfileById(id: String): EqProfile? = EQ_PROFILES.firstOrNull { it.id == id }

/** 把 10 段源曲线重采样到设备实际支持的频段数。 */
fun resampleEqLevels(source: List<Int>, count: Int): List<Int> {
    if (count <= 0 || source.isEmpty()) return emptyList()
    if (source.size == count) return source
    if (source.size == 1) return List(count) { source[0] }
    val last = source.lastIndex
    return List(count) { index ->
        val ratio = index.toFloat() / max(1, count - 1).toFloat()
        source[(ratio * last).roundToInt().coerceIn(0, last)]
    }
}

/** 解析 SessionStore 里保存的 10 段曲线；不合法时返回 null。 */
fun parseEqLevels(raw: String): List<Int>? {
    if (raw.isBlank()) return null
    val levels = raw.split(',').mapNotNull { it.trim().toIntOrNull() }
    return levels.takeIf { it.size == 10 }
}
