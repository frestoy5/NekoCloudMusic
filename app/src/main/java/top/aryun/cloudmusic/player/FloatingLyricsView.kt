package top.aryun.cloudmusic.player

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.SystemClock
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.View
import top.aryun.cloudmusic.core.data.FLOATING_LYRICS_ALIGNMENT_CENTER
import top.aryun.cloudmusic.core.data.FLOATING_LYRICS_ALIGNMENT_LEFT
import top.aryun.cloudmusic.core.data.FLOATING_LYRICS_LONG_LINE_WRAP
import top.aryun.cloudmusic.core.data.FLOATING_LYRICS_RENDER_SHADOW
import top.aryun.cloudmusic.core.data.FloatingLyricsSettings
import kotlin.math.ceil

/** 外部悬浮歌词要显示的一行。 */
internal data class FloatingDisplayLine(
    val text: String,
    val translation: String?,
)

/**
 * 系统悬浮窗里的歌词画面（移植自 NeriPlayer 的浮动歌词外观）。
 *
 * 用自定义 View 绘制：支持阴影 / 描边、颜色与透明度、字号、对齐、
 * 1~3 句、长句滚动 / 换行、译文以及侧边岛竖排模式。
 */
internal class FloatingLyricsView(context: Context) : View(context) {

    private val density = resources.displayMetrics.density
    private var settings = FloatingLyricsSettings()
    private var lines: List<FloatingDisplayLine> = emptyList()
    private var contentSignature = ""
    private var renderLines: List<RenderLine> = emptyList()
    private var contentHeight = 0
    private var islandHeight = 0
    private var revealStartMs = 0L
    private var animating = false
    private var marqueeStartMs = 0L
    private var hasMovingLongLine = false

    private val horizontalPadding get() = dp(8f)
    private val verticalPadding get() = dp(6f)
    private val lineGap get() = dp(6f)

    fun updateContent(
        settings: FloatingLyricsSettings,
        lines: List<FloatingDisplayLine>,
        forceAnimate: Boolean = false,
    ) {
        val signature = settings.toString() + "|" +
            lines.joinToString("\u0001") { it.text + "\u0002" + it.translation.orEmpty() }
        val changed = signature != contentSignature
        this.settings = settings
        this.lines = lines
        if (changed) {
            contentSignature = signature
            revealStartMs = SystemClock.uptimeMillis()
            marqueeStartMs = revealStartMs
            animating = settings.revealAnimationEnabled
        } else if (forceAnimate) {
            revealStartMs = SystemClock.uptimeMillis()
            animating = settings.revealAnimationEnabled
        }
        requestLayout()
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val maxHeight = MeasureSpec.getSize(heightMeasureSpec)
        val contentWidth = (width - horizontalPadding * 2f).toInt().coerceAtLeast(1)
        val height = if (settings.sideIsland.enabled) {
            rebuildIslandHeight(contentWidth)
        } else {
            rebuildTextLayouts(contentWidth)
            contentHeight
        }
        setMeasuredDimension(width, height.coerceAtMost(maxHeight.coerceAtLeast(1)))
    }

    private fun rebuildIslandHeight(contentWidth: Int): Int {
        val text = lines.firstOrNull()?.text.orEmpty()
        val paint = makeFillPaint(settings.fontSizeSp, settings.textColorHex, settings.lyricAlpha)
        val lineHeight = paint.fontMetrics.descent - paint.fontMetrics.ascent
        islandHeight = (lineHeight * text.length + verticalPadding * 2f).toInt().coerceAtLeast(dp(24f).toInt())
        return islandHeight
    }

    private fun rebuildTextLayouts(available: Int) {
        val shadow = settings.renderStyle == FLOATING_LYRICS_RENDER_SHADOW
        val wrap = settings.longLineMode == FLOATING_LYRICS_LONG_LINE_WRAP
        val fill = makeFillPaint(settings.fontSizeSp, settings.textColorHex, settings.lyricAlpha)
        val stroke = if (!shadow) {
            makeStrokePaint(
                settings.fontSizeSp,
                settings.textColorHex,
                settings.lyricAlpha,
                settings.outlineColorHex,
                settings.outlineWidthDp,
            )
        } else {
            null
        }
        if (shadow) {
            applyShadow(fill, settings.outlineColorHex, settings.outlineWidthDp)
            fill.color = withAlpha(fill.color, settings.lyricAlpha)
        }
        val translationFill = if (settings.showTranslation) {
            makeFillPaint(
                settings.fontSizeSp * 0.72f,
                settings.textColorHex,
                settings.translationAlpha,
            ).also {
                if (shadow) applyShadow(it, settings.outlineColorHex, settings.translationOutlineWidthDp)
            }
        } else {
            null
        }
        val translationStroke = if (!shadow && translationFill != null) {
            makeStrokePaint(
                settings.fontSizeSp * 0.72f,
                settings.textColorHex,
                settings.translationAlpha,
                settings.outlineColorHex,
                settings.translationOutlineWidthDp,
            )
        } else {
            null
        }

        var totalHeight = verticalPadding * 2f
        renderLines = lines.map { line ->
            val mainWidth = if (wrap) {
                available
            } else {
                maxOf(available, ceil(fill.measureText(line.text)).toInt() + 4)
            }
            val mainFill = buildLayout(line.text, fill, mainWidth, wrap)
            val mainStroke = stroke?.let { buildLayout(line.text, it, mainWidth, wrap) }
            val translation = line.translation?.takeIf { it.isNotBlank() }
            var transWidth = 0
            var transFillLayout: StaticLayout? = null
            var transStrokeLayout: StaticLayout? = null
            if (translationFill != null && translation != null) {
                transWidth = if (wrap) {
                    available
                } else {
                    maxOf(available, ceil(translationFill.measureText(translation)).toInt() + 4)
                }
                transFillLayout = buildLayout(translation, translationFill, transWidth, wrap)
                transStrokeLayout = translationStroke?.let { buildLayout(translation, it, transWidth, wrap) }
            }
            val height = mainFill.height +
                if (transFillLayout != null) transFillLayout.height + dp(2f).toInt() else 0
            totalHeight += height + lineGap
            RenderLine(
                mainFill = mainFill,
                mainStroke = mainStroke,
                mainWidth = mainWidth,
                translationFill = transFillLayout,
                translationStroke = transStrokeLayout,
                translationWidth = transWidth,
                height = height,
            )
        }
        contentHeight = totalHeight.toInt()
    }

    private fun buildLayout(text: String, paint: TextPaint, width: Int, wrap: Boolean): StaticLayout {
        val alignment = if (wrap) {
            when (settings.alignment) {
                FLOATING_LYRICS_ALIGNMENT_LEFT -> Layout.Alignment.ALIGN_NORMAL
                FLOATING_LYRICS_ALIGNMENT_CENTER -> Layout.Alignment.ALIGN_CENTER
                else -> Layout.Alignment.ALIGN_OPPOSITE
            }
        } else {
            Layout.Alignment.ALIGN_NORMAL
        }
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
            .setAlignment(alignment)
            .setIncludePad(false)
            .setLineSpacing(0f, 1.08f)
            .setMaxLines(if (wrap) Int.MAX_VALUE else 1)
            .build()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val revealFraction = if (animating) {
            ((SystemClock.uptimeMillis() - revealStartMs) / REVEAL_DURATION_MS.toFloat()).coerceIn(0f, 1f)
        } else {
            1f
        }
        val layer = if (revealFraction < 1f) {
            val save = canvas.saveLayerAlpha(0f, 0f, width.toFloat(), height.toFloat(), (revealFraction * 255).toInt())
            drawContent(canvas)
            canvas.restoreToCount(save)
            postInvalidateOnAnimation()
            save
        } else {
            drawContent(canvas)
            -1
        }
        if (hasMovingLongLine) postInvalidateOnAnimation()
        if (layer < 0 && revealFraction < 1f) postInvalidateOnAnimation()
        if (revealFraction >= 1f) animating = false
    }

    private fun drawContent(canvas: Canvas) {
        hasMovingLongLine = false
        if (settings.sideIsland.enabled) {
            drawIsland(canvas)
            return
        }
        val available = (width - horizontalPadding * 2f).toInt().coerceAtLeast(1)
        var y = verticalPadding
        for (line in renderLines) {
            if (line.mainStroke != null) {
                drawLayout(canvas, line.mainStroke, line.mainWidth, available, y)
            }
            drawLayout(canvas, line.mainFill, line.mainWidth, available, y)
            y += line.mainFill.height.toFloat()
            if (line.translationFill != null) {
                y += dp(2f)
                if (line.translationStroke != null) {
                    drawLayout(canvas, line.translationStroke, line.translationWidth, available, y)
                }
                drawLayout(canvas, line.translationFill, line.translationWidth, available, y)
                y += line.translationFill.height.toFloat()
            }
            y += lineGap
        }
    }

    private fun drawLayout(
        canvas: Canvas,
        layout: StaticLayout,
        layoutWidth: Int,
        available: Int,
        top: Float,
    ) {
        if (layoutWidth > available) {
            val offset = marqueeOffset(layoutWidth, available)
            hasMovingLongLine = true
            canvas.save()
            canvas.clipRect(
                horizontalPadding,
                top,
                (width - horizontalPadding).toFloat(),
                top + layout.height,
            )
            canvas.translate(horizontalPadding + offset, top)
            layout.draw(canvas)
            canvas.restore()
        } else {
            canvas.save()
            canvas.translate(horizontalPadding, top)
            layout.draw(canvas)
            canvas.restore()
        }
    }

    private fun marqueeOffset(layoutWidth: Int, available: Int): Float {
        val distance = (layoutWidth - available).toFloat()
        val elapsed = (SystemClock.uptimeMillis() - marqueeStartMs).coerceAtLeast(0L)
        val travelMs = (distance / dp(40f).coerceAtLeast(1f) * 1000f).coerceAtLeast(900f).toLong()
        val period = travelMs * 2 + 1200L
        val t = elapsed % period
        val offset = when {
            t < 600L -> 0f
            t < 600L + travelMs -> -distance * ((t - 600L) / travelMs.toFloat())
            else -> -distance * (1f - ((t - 600L - travelMs) / travelMs.toFloat()).coerceIn(0f, 1f))
        }
        return offset
    }

    private fun drawIsland(canvas: Canvas) {
        val text = lines.firstOrNull()?.text.orEmpty()
        val background = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(150, 0, 0, 0)
        }
        canvas.drawRoundRect(
            0f,
            0f,
            width.toFloat(),
            height.toFloat(),
            dp(16f),
            dp(16f),
            background,
        )
        if (text.isEmpty()) return
        val fill = makeFillPaint(settings.fontSizeSp, settings.textColorHex, settings.lyricAlpha)
        val stroke = if (settings.renderStyle == FLOATING_LYRICS_RENDER_SHADOW) {
            applyShadow(fill, settings.outlineColorHex, settings.outlineWidthDp)
            null
        } else {
            makeStrokePaint(
                settings.fontSizeSp,
                settings.textColorHex,
                settings.lyricAlpha,
                settings.outlineColorHex,
                settings.outlineWidthDp,
            )
        }
        val metrics = fill.fontMetrics
        val lineHeight = metrics.descent - metrics.ascent
        var y = verticalPadding - metrics.ascent
        val centerX = width / 2f
        for (char in text) {
            if (char == '\n') continue
            val charText = char.toString()
            if (stroke != null) {
                canvas.drawText(charText, centerX, y, stroke)
            }
            canvas.drawText(charText, centerX, y, fill)
            y += lineHeight
        }
    }

    private fun makeFillPaint(fontSizeSp: Float, colorHex: String, alpha: Float): TextPaint {
        return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = fontSizeSp * density * resources.configuration.fontScale
            color = withAlpha(parseColor(colorHex), alpha)
            isAntiAlias = true
            isSubpixelText = true
            textAlign = Paint.Align.CENTER
        }
    }

    private fun makeStrokePaint(
        fontSizeSp: Float,
        colorHex: String,
        alpha: Float,
        effectHex: String,
        widthDp: Float,
    ): TextPaint {
        return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = fontSizeSp * density * resources.configuration.fontScale
            color = withAlpha(parseColor(effectHex), alpha)
            style = Paint.Style.STROKE
            strokeWidth = (widthDp * density).coerceAtLeast(0.5f)
            isAntiAlias = true
            isSubpixelText = true
            textAlign = Paint.Align.CENTER
        }
    }

    private fun applyShadow(paint: TextPaint, effectHex: String, widthDp: Float) {
        paint.setShadowLayer(
            (widthDp * density).coerceAtLeast(0.5f),
            0f,
            density,
            withAlpha(parseColor(effectHex), 0.86f),
        )
    }

    private fun parseColor(hex: String): Int = runCatching { Color.parseColor("#$hex") }.getOrDefault(Color.WHITE)

    private fun withAlpha(color: Int, alpha: Float): Int {
        val byte = (alpha.coerceIn(0f, 1f) * 255f).toInt()
        return (color and 0x00FFFFFF) or (byte shl 24)
    }

    private fun dp(value: Float): Float = value * density

    private data class RenderLine(
        val mainFill: StaticLayout,
        val mainStroke: StaticLayout?,
        val mainWidth: Int,
        val translationFill: StaticLayout?,
        val translationStroke: StaticLayout?,
        val translationWidth: Int,
        val height: Int,
    )

    private companion object {
        const val REVEAL_DURATION_MS = 260
    }
}
