package top.aryun.cloudmusic.core.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

const val FLOATING_LYRICS_ALIGNMENT_LEFT = "left"
const val FLOATING_LYRICS_ALIGNMENT_CENTER = "center"
const val FLOATING_LYRICS_ALIGNMENT_RIGHT = "right"
const val FLOATING_LYRICS_RENDER_SHADOW = "shadow"
const val FLOATING_LYRICS_RENDER_OUTLINE = "outline"
const val FLOATING_LYRICS_LONG_LINE_SCROLL = "scroll"
const val FLOATING_LYRICS_LONG_LINE_WRAP = "wrap"

const val FLOATING_LYRICS_FONT_MIN = 8f
const val FLOATING_LYRICS_FONT_MAX = 32f
const val FLOATING_LYRICS_EFFECT_WIDTH_MIN = 0f
const val FLOATING_LYRICS_EFFECT_WIDTH_MAX = 4f
const val FLOATING_LYRICS_ALPHA_MIN = 0f
const val FLOATING_LYRICS_ALPHA_MAX = 1f
const val FLOATING_LYRICS_WIDTH_MIN = 80f
const val FLOATING_LYRICS_WIDTH_MAX = 420f
const val FLOATING_LYRICS_LANDSCAPE_WIDTH_MAX = 1200f
const val DEFAULT_LYRIC_LINE_SPACING_SCALE = 1.0f
const val FLOATING_LYRICS_TRANSLATION_STYLE_SCALE = 0.72f
const val FLOATING_LYRICS_PREVIEW_ALPHA_SCALE = 0.55f
const val FLOATING_LYRICS_SIDE_ISLAND_DEFAULT_Y = 0.22f

/** 侧边岛：贴在屏幕左右边缘的竖排歌词胶囊。 */
@Serializable
data class FloatingLyricsSideIslandSettings(
    val enabled: Boolean = false,
    val onRightEdge: Boolean = true,
    val positionY: Float = FLOATING_LYRICS_SIDE_ISLAND_DEFAULT_Y,
    val collapsed: Boolean = false,
) {
    fun normalized(): FloatingLyricsSideIslandSettings = copy(
        positionY = positionY.finiteOr(FLOATING_LYRICS_SIDE_ISLAND_DEFAULT_Y).coerceIn(0f, 1f),
    )
}

/**
 * 「悬浮于外部歌词」的全部偏好（移植自 NeriPlayer 的 FloatingLyricsPreferences）。
 *
 * 与 YuefanBox 原有的应用内悬浮歌词（floatingLyric*）互不影响：
 * 这一份控制的是盖在其它应用上面的系统悬浮窗。
 */
@Serializable
data class FloatingLyricsSettings(
    val enabled: Boolean = false,
    val hideInApp: Boolean = false,
    val longPressDragEnabled: Boolean = true,
    val clickThroughEnabled: Boolean = true,
    val textColorHex: String = "FFFFFF",
    val renderStyle: String = FLOATING_LYRICS_RENDER_SHADOW,
    val outlineColorHex: String = "121212",
    val fontSizeSp: Float = 22f,
    val outlineWidthDp: Float = 1.6f,
    val lyricAlpha: Float = 1f,
    val translationOutlineWidthDp: Float = 1.6f,
    val translationAlpha: Float = 0.72f,
    val maxWidthDp: Float = 280f,
    val landscapeMaxWidthDp: Float = 280f,
    val positionX: Float = 0.10f,
    val positionY: Float = 0.70f,
    val landscapePositionX: Float = 0.10f,
    val landscapePositionY: Float = 0.70f,
    val alignment: String = FLOATING_LYRICS_ALIGNMENT_CENTER,
    val showTranslation: Boolean = true,
    val revealAnimationEnabled: Boolean = true,
    val sentenceCount: Int = 1,
    val longLineMode: String = FLOATING_LYRICS_LONG_LINE_SCROLL,
    val sideIsland: FloatingLyricsSideIslandSettings = FloatingLyricsSideIslandSettings(),
) {
    fun normalized(): FloatingLyricsSettings = copy(
        textColorHex = normalizeFloatingColor(textColorHex, "FFFFFF"),
        outlineColorHex = normalizeFloatingColor(outlineColorHex, "121212"),
        renderStyle = renderStyle.takeIf {
            it == FLOATING_LYRICS_RENDER_OUTLINE || it == FLOATING_LYRICS_RENDER_SHADOW
        } ?: FLOATING_LYRICS_RENDER_SHADOW,
        fontSizeSp = fontSizeSp.finiteOr(22f).coerceIn(FLOATING_LYRICS_FONT_MIN, FLOATING_LYRICS_FONT_MAX),
        outlineWidthDp = outlineWidthDp.finiteOr(1.6f)
            .coerceIn(FLOATING_LYRICS_EFFECT_WIDTH_MIN, FLOATING_LYRICS_EFFECT_WIDTH_MAX),
        translationOutlineWidthDp = translationOutlineWidthDp.finiteOr(1.6f)
            .coerceIn(FLOATING_LYRICS_EFFECT_WIDTH_MIN, FLOATING_LYRICS_EFFECT_WIDTH_MAX),
        lyricAlpha = lyricAlpha.finiteOr(1f).coerceIn(FLOATING_LYRICS_ALPHA_MIN, FLOATING_LYRICS_ALPHA_MAX),
        translationAlpha = translationAlpha.finiteOr(0.72f)
            .coerceIn(FLOATING_LYRICS_ALPHA_MIN, FLOATING_LYRICS_ALPHA_MAX),
        maxWidthDp = maxWidthDp.finiteOr(280f)
            .coerceIn(FLOATING_LYRICS_WIDTH_MIN, FLOATING_LYRICS_WIDTH_MAX),
        landscapeMaxWidthDp = landscapeMaxWidthDp.finiteOr(280f)
            .coerceIn(FLOATING_LYRICS_WIDTH_MIN, FLOATING_LYRICS_LANDSCAPE_WIDTH_MAX),
        positionX = positionX.finiteOr(0.10f).coerceIn(0f, 1f),
        positionY = positionY.finiteOr(0.70f).coerceIn(0f, 1f),
        landscapePositionX = landscapePositionX.finiteOr(0.10f).coerceIn(0f, 1f),
        landscapePositionY = landscapePositionY.finiteOr(0.70f).coerceIn(0f, 1f),
        alignment = alignment.takeIf {
            it == FLOATING_LYRICS_ALIGNMENT_LEFT ||
                it == FLOATING_LYRICS_ALIGNMENT_CENTER ||
                it == FLOATING_LYRICS_ALIGNMENT_RIGHT
        } ?: FLOATING_LYRICS_ALIGNMENT_CENTER,
        sentenceCount = sentenceCount.coerceIn(1, 3),
        longLineMode = longLineMode.takeIf {
            it == FLOATING_LYRICS_LONG_LINE_SCROLL || it == FLOATING_LYRICS_LONG_LINE_WRAP
        } ?: FLOATING_LYRICS_LONG_LINE_SCROLL,
        sideIsland = sideIsland.normalized(),
    )

    /** Android 12 起可穿透的悬浮窗会被系统压到 80% 不透明度。 */
    fun isOpacityCappedByClickThrough(): Boolean =
        !longPressDragEnabled && clickThroughEnabled
}

private fun Float.finiteOr(fallback: Float): Float = if (isFinite()) this else fallback

fun normalizeFloatingColor(hex: String, fallback: String): String {
    val trimmed = hex.trim().removePrefix("#").uppercase()
    if (trimmed.length == 6 && trimmed.all { it in '0'..'9' || it in 'A'..'F' }) return trimmed
    if (trimmed.length == 8 && trimmed.all { it in '0'..'9' || it in 'A'..'F' }) return trimmed.takeLast(6)
    return fallback
}

object FloatingLyricsPrefsCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun decode(raw: String): FloatingLyricsSettings =
        runCatching { json.decodeFromString<FloatingLyricsSettings>(raw) }
            .getOrNull()?.normalized() ?: FloatingLyricsSettings()

    fun encode(settings: FloatingLyricsSettings): String =
        json.encodeToString(settings.normalized())
}
