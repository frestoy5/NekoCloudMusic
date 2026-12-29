package top.aryun.cloudmusic.player

import android.content.Context
import android.graphics.Color
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.core.view.children
import top.aryun.cloudmusic.core.data.DEFAULT_LYRIC_LINE_SPACING_SCALE
import top.aryun.cloudmusic.core.data.FLOATING_LYRICS_ALIGNMENT_LEFT
import top.aryun.cloudmusic.core.data.FLOATING_LYRICS_ALIGNMENT_RIGHT
import top.aryun.cloudmusic.core.data.FLOATING_LYRICS_LONG_LINE_WRAP
import top.aryun.cloudmusic.core.data.FLOATING_LYRICS_PREVIEW_ALPHA_SCALE
import top.aryun.cloudmusic.core.data.FLOATING_LYRICS_TRANSLATION_STYLE_SCALE
import top.aryun.cloudmusic.core.data.FloatingLyricsSettings
import top.aryun.cloudmusic.core.data.normalizeFloatingColor
import top.aryun.cloudmusic.player.floating.AnimatedOutlinedLyricTextView
import kotlin.math.roundToInt

/** 外部悬浮歌词要显示的一行。 */
internal data class FloatingDisplayLine(
    val text: String,
    val translation: String?,
)

/**
 * 系统悬浮窗里的歌词画面（NeriPlayer 原版 `AnimatedOutlinedLyricTextView` 视图栈）。
 *
 * 一次显示当前句、译文、下一句、下下句四个独立文字视图，
 * 大小、颜色、阴影/描边、渐变揭示、对齐与长句滚动都复用 NeriPlayer 的实现；
 * 侧边岛模式仍由 [FloatingLyricsIslandView] 单独绘制。
 */
internal class FloatingLyricsView(context: Context) : FrameLayout(context) {
    private val textRoot = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
        clipChildren = false
        clipToPadding = false
        setPadding(0, 0, 0, 0)
    }
    private val lyricView = AnimatedOutlinedLyricTextView(context)
    private val translationView = AnimatedOutlinedLyricTextView(context).apply { visibility = View.GONE }
    private val nextView = AnimatedOutlinedLyricTextView(context).apply { visibility = View.GONE }
    private val secondNextView = AnimatedOutlinedLyricTextView(context).apply { visibility = View.GONE }
    private val islandView = FloatingLyricsIslandView(context)

    private var settings = FloatingLyricsSettings()
    private var lines: List<FloatingDisplayLine> = emptyList()
    private var playbackActive = false
    private var textMode = true

    init {
        addView(
            textRoot,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT),
        )
        listOf(lyricView, translationView, nextView, secondNextView).forEach { view ->
            textRoot.addView(
                view,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ),
            )
        }
        addView(
            islandView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT),
        )
    }

    /** 是否在播放中：只在播放时滚动长句，暂停 / 熄屏时不浪费帧。 */
    fun setPlaybackActive(active: Boolean) {
        if (playbackActive == active) {
            syncPlaybackActive()
            return
        }
        playbackActive = active
        syncPlaybackActive()
    }

    private fun syncPlaybackActive() {
        lyricView.setPlaybackActive(playbackActive && lyricView.visibility == View.VISIBLE)
        translationView.setPlaybackActive(playbackActive && translationView.visibility == View.VISIBLE)
        nextView.setPlaybackActive(playbackActive && nextView.visibility == View.VISIBLE)
        secondNextView.setPlaybackActive(playbackActive && secondNextView.visibility == View.VISIBLE)
    }

    fun updateContent(
        settings: FloatingLyricsSettings,
        lines: List<FloatingDisplayLine>,
        forceAnimate: Boolean = false,
    ) {
        this.settings = settings
        this.lines = lines
        val wantsText = !settings.sideIsland.enabled
        textMode = wantsText
        textRoot.visibility = if (wantsText) View.VISIBLE else View.GONE
        islandView.visibility = if (wantsText) View.GONE else View.VISIBLE

        if (!wantsText) {
            islandView.update(settings, lines.firstOrNull())
            requestLayout()
            invalidate()
            return
        }

        applyStyle()
        updateText(forceAnimate)
        syncPlaybackActive()
        requestLayout()
        invalidate()
    }

    private fun applyStyle() {
        val textColor = parseColor(settings.textColorHex)
        val outlineColor = parseColor(settings.outlineColorHex)
        val alignmentFactor = when (settings.alignment) {
            FLOATING_LYRICS_ALIGNMENT_LEFT -> 0f
            FLOATING_LYRICS_ALIGNMENT_RIGHT -> 1f
            else -> 0.5f
        }
        configureView(
            view = lyricView,
            textColor = textColor,
            outlineColor = outlineColor,
            textSizeSp = settings.fontSizeSp,
            alpha = settings.lyricAlpha,
            effectWidthDp = settings.outlineWidthDp,
            alignmentFactor = alignmentFactor,
            bold = true,
            revealAnimation = settings.revealAnimationEnabled,
        )
        configureView(
            view = translationView,
            textColor = textColor,
            outlineColor = outlineColor,
            textSizeSp = (settings.fontSizeSp * FLOATING_LYRICS_TRANSLATION_STYLE_SCALE).coerceAtLeast(7f),
            alpha = settings.translationAlpha,
            effectWidthDp = settings.translationOutlineWidthDp,
            alignmentFactor = alignmentFactor,
            bold = false,
            revealAnimation = settings.revealAnimationEnabled,
        )
        val previewAlpha = settings.lyricAlpha * FLOATING_LYRICS_PREVIEW_ALPHA_SCALE
        configureView(
            view = nextView,
            textColor = textColor,
            outlineColor = outlineColor,
            textSizeSp = settings.fontSizeSp,
            alpha = previewAlpha,
            effectWidthDp = settings.outlineWidthDp,
            alignmentFactor = alignmentFactor,
            bold = false,
            revealAnimation = false,
        )
        configureView(
            view = secondNextView,
            textColor = textColor,
            outlineColor = outlineColor,
            textSizeSp = settings.fontSizeSp,
            alpha = previewAlpha,
            effectWidthDp = settings.outlineWidthDp,
            alignmentFactor = alignmentFactor,
            bold = false,
            revealAnimation = false,
        )
        updateLineSpacing()
    }

    private fun configureView(
        view: AnimatedOutlinedLyricTextView,
        textColor: Int,
        outlineColor: Int,
        textSizeSp: Float,
        alpha: Float,
        effectWidthDp: Float,
        alignmentFactor: Float,
        bold: Boolean,
        revealAnimation: Boolean,
    ) {
        view.setWrapLongLines(settings.longLineMode == FLOATING_LYRICS_LONG_LINE_WRAP)
        view.setRevealAnimationEnabled(revealAnimation)
        view.setAlignmentFactor(alignmentFactor)
        view.setLyricStyle(
            textColor = withAlpha(textColor, alpha),
            effectColor = withAlpha(outlineColor, effectAlpha(alpha)),
            textSizePx = sp(textSizeSp),
            effectWidthPx = dp(effectWidthDp),
            renderStyle = settings.renderStyle,
            bold = bold,
        )
        view.setLineSpacingScale(DEFAULT_LYRIC_LINE_SPACING_SCALE)
    }

    private fun updateText(forceAnimate: Boolean) {
        val current = lines.firstOrNull()
        val translation = current?.translation
            ?.takeIf { settings.showTranslation && it.isNotBlank() }
        val revealDuration = if (settings.revealAnimationEnabled) {
            maxOf(
                AnimatedOutlinedLyricTextView.resolveRevealDurationMs(current?.text.orEmpty()),
                AnimatedOutlinedLyricTextView.resolveRevealDurationMs(translation.orEmpty()),
            )
        } else {
            null
        }
        lyricView.setLyricText(
            nextText = current?.text.orEmpty(),
            revealDurationMs = revealDuration,
            revealAnimationEnabled = settings.revealAnimationEnabled,
        )
        translationView.visibility = if (translation == null) View.GONE else View.VISIBLE
        translationView.setLyricText(
            nextText = translation.orEmpty(),
            revealDurationMs = revealDuration,
            revealAnimationEnabled = settings.revealAnimationEnabled,
        )
        updatePreview(nextView, lines.getOrNull(1)?.text, settings.sentenceCount >= 2)
        updatePreview(secondNextView, lines.getOrNull(2)?.text, settings.sentenceCount >= 3)
        updateMinimumHeight()
    }

    private fun updatePreview(view: AnimatedOutlinedLyricTextView, text: String?, enabled: Boolean) {
        val visible = enabled && !text.isNullOrBlank()
        view.visibility = if (visible) View.VISIBLE else View.GONE
        view.setLyricText(
            nextText = if (visible) text.orEmpty() else "",
            revealAnimationEnabled = false,
        )
    }

    private fun updateLineSpacing() {
        textRoot.children.forEachIndexed { index, child ->
            val view = child as AnimatedOutlinedLyricTextView
            view.setLineSpacingScale(DEFAULT_LYRIC_LINE_SPACING_SCALE)
            val params = view.layoutParams as LinearLayout.LayoutParams
            val topMargin = if (index == 0) 0 else view.lineSpacingAdjustmentPx.roundToInt()
            if (params.topMargin != topMargin) {
                params.topMargin = topMargin
                view.layoutParams = params
            }
        }
    }

    private fun updateMinimumHeight() {
        textRoot.minimumHeight = textRoot.children.filter { it.visibility == View.VISIBLE }.sumOf { child ->
            val view = child as AnimatedOutlinedLyricTextView
            view.preferredMeasuredHeightPx() +
                (view.layoutParams as LinearLayout.LayoutParams).topMargin
        }
    }

    private fun parseColor(hex: String): Int =
        runCatching { Color.parseColor("#" + normalizeFloatingColor(hex, "FFFFFF")) }
            .getOrDefault(Color.WHITE)

    private fun withAlpha(color: Int, alpha: Float): Int {
        val byte = (alpha.coerceIn(0f, 1f) * 255f).roundToInt()
        return (color and 0x00FFFFFF) or (byte shl 24)
    }

    private fun effectAlpha(alpha: Float): Float {
        val normalized = alpha.coerceIn(0f, 1f)
        return normalized * normalized
    }

    /** 与 NeriPlayer 一致：同色文字阴影/描边颜色按全局透明度的平方衰减。 */
    private fun sp(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics)

    private fun dp(value: Float): Float = value * resources.displayMetrics.density
}
