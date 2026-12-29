package top.aryun.cloudmusic.player

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.util.TypedValue
import android.view.View
import top.aryun.cloudmusic.core.data.FLOATING_LYRICS_RENDER_SHADOW
import top.aryun.cloudmusic.core.data.FloatingLyricsSettings
import top.aryun.cloudmusic.core.data.normalizeFloatingColor
import top.aryun.cloudmusic.player.floating.CardLyrics
import top.aryun.cloudmusic.player.floating.ColumnLyrics
import top.aryun.cloudmusic.player.floating.LyricInk
import top.aryun.cloudmusic.player.floating.SideIslandLyrics
import top.aryun.cloudmusic.player.floating.VerticalLyricsLayout
import top.aryun.cloudmusic.player.floating.readsAcross
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 侧边岛：贴在屏幕边缘的竖排歌词胶囊（竖排布局直接来自 NeriPlayer 的
 * `SideIslandLyrics` / `VerticalLyricsLayout`，英文等横排文字自动改为卡片）。
 *
 * 没有移植 Neri 的封面取色、实时模糊、应用图标和折叠把手；底色使用固定的深色胶囊。
 */
internal class FloatingLyricsIslandView(context: Context) : View(context) {
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val body = RectF()
    private val textArea = RectF()

    private var settings = FloatingLyricsSettings()
    private var text = ""
    private var lyrics: SideIslandLyrics? = null
    private var measuredWidth = 0
    private var contentHeight = 0

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    fun update(settings: FloatingLyricsSettings, line: FloatingDisplayLine?) {
        this.settings = settings
        text = line?.text.orEmpty()
        applyStyle()
        rebuildLyrics(measuredWidth.takeIf { it > 0 })
        requestLayout()
        invalidate()
    }

    private fun applyStyle() {
        textPaint.textSize = sp(settings.fontSizeSp)
    }

    private fun rebuildLyrics(widthPx: Int?) {
        if (text.isBlank()) {
            lyrics = null
            contentHeight = dp(48f).roundToInt()
            return
        }
        val emPx = textPaint.textSize
        val padding = dp(TEXT_PADDING_DP)
        val maxHeight = resources.displayMetrics.heightPixels * 0.55f - padding * 2f
        val maxLength = maxHeight.coerceAtLeast(emPx * 4f)
        lyrics = if (readsAcross(text)) {
            val cardWidth = ((widthPx?.toFloat() ?: dp(112f)) - padding * 2f).coerceAtLeast(emPx * 4f).toInt()
            CardLyrics(text, cardWidth, textPaint)
        } else {
            val vertical = VerticalLyricsLayout(emPx, textPaint::measureText).layout(text, maxLength)
            ColumnLyrics(vertical, emPx)
        }
        contentHeight = ceil((lyrics?.height ?: 0f) + padding * 2f).toInt().coerceAtLeast(dp(48f).roundToInt())
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        if (width > 0 && width != measuredWidth) {
            measuredWidth = width
            rebuildLyrics(width)
        }
        setMeasuredDimension(width, resolveSize(contentHeight, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val radius = dp(16f)
        body.set(0f, 0f, width.toFloat(), height.toFloat())
        backgroundPaint.color = Color.argb(170, 24, 24, 24)
        if (settings.renderStyle == FLOATING_LYRICS_RENDER_SHADOW) {
            backgroundPaint.setShadowLayer(dp(5f), 0f, dp(1f), Color.argb(0x38, 0, 0, 0))
        } else {
            backgroundPaint.clearShadowLayer()
        }
        canvas.drawRoundRect(body, radius, radius, backgroundPaint)
        rimPaint.color = Color.argb(52, 255, 255, 255)
        rimPaint.strokeWidth = dp(1f).coerceAtLeast(0.5f)
        canvas.drawRoundRect(body, radius, radius, rimPaint)
        backgroundPaint.clearShadowLayer()

        val current = lyrics ?: return
        val padding = dp(TEXT_PADDING_DP)
        textArea.set(padding, padding, width - padding, padding + current.height)
        val alpha = settings.lyricAlpha.coerceIn(0f, 1f)
        val textColor = parseColor(settings.textColorHex, "FFFFFF")
        val ink = LyricInk(
            sung = withAlpha(textColor, alpha),
            unsung = withAlpha(textColor, alpha * UNSUNG_ALPHA),
            sungCharacters = Float.MAX_VALUE,
            wordTimed = false,
        )
        current.draw(canvas, textArea, textPaint, ink)
    }

    private fun parseColor(hex: String, fallback: String): Int =
        runCatching { Color.parseColor("#" + normalizeFloatingColor(hex, fallback)) }.getOrDefault(Color.WHITE)

    private fun withAlpha(color: Int, alpha: Float): Int =
        (color and 0x00FFFFFF) or (((alpha.coerceIn(0f, 1f) * 255f).roundToInt()) shl 24)

    private fun sp(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics)

    private fun dp(value: Float): Float = value * resources.displayMetrics.density

    private companion object {
        const val TEXT_PADDING_DP = 12f
        const val UNSUNG_ALPHA = 0.5f
    }
}
