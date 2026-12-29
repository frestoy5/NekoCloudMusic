package top.aryun.cloudmusic.ui.theme.reveal

import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Shader
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import kotlinx.coroutines.delay

private const val REVERSE_FADE_SPAN = 0.12f
private const val MAX_REVEAL_FRAME_STEP_NANOS = 40_000_000L
private val ForwardEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val ReverseEasing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

/**
 * 在主题包装层最上方挂载揭示动画，并加 4 秒看门狗兜底。
 *
 * 截图拿不到时 [ThemeReveal.active] 不会置位，这里什么都不画，主题正常切换。
 */
@Composable
internal fun ThemeRevealHost() {
    val snapshot = ThemeReveal.snapshot
    val origin = ThemeReveal.originWindow
    val token = ThemeReveal.token
    LaunchedEffect(ThemeReveal.active, token) {
        if (ThemeReveal.active) {
            delay(THEME_REVEAL_WATCHDOG_DELAY_MILLIS)
            ThemeReveal.finish(token)
        }
    }
    if (snapshot != null && origin != null) {
        ThemeRevealOverlay(
            snapshot = snapshot,
            originInWindow = origin,
            startRadiusPx = ThemeReveal.startRadiusPx,
            reverse = ThemeReveal.reverse,
            durationMillis = if (ThemeReveal.reverse) {
                THEME_REVEAL_REVERSE_DURATION_MILLIS
            } else {
                THEME_REVEAL_DURATION_MILLIS
            },
            onFinished = { ThemeReveal.finish(token) },
        )
    }
}

/**
 * 圆形主题交接（移植自 NeriPlayer 的 ThemeRevealOverlay）。
 *
 * 正向：新主题从 [originInWindow] 向外扩散，旧界面快照留在圆外；
 * 反向：旧界面快照收缩回点击位置，露出新主题。快照通过 BitmapShader 画成圆环或圆盘。
 */
@Composable
internal fun ThemeRevealOverlay(
    snapshot: ImageBitmap,
    originInWindow: Offset,
    modifier: Modifier = Modifier,
    startRadiusPx: Float = 1f,
    reverse: Boolean = false,
    durationMillis: Int = THEME_REVEAL_DURATION_MILLIS,
    onFinished: () -> Unit,
) {
    var containerOffsetInWindow by remember { mutableStateOf(Offset.Zero) }
    var hasFinished by remember { mutableStateOf(false) }
    val currentOnFinished by rememberUpdatedState(onFinished)
    val progress = remember { mutableFloatStateOf(0f) }
    val finishReveal = {
        if (!hasFinished) {
            hasFinished = true
            currentOnFinished()
        }
    }

    DisposableEffect(Unit) {
        onDispose(finishReveal)
    }

    LaunchedEffect(Unit) {
        try {
            progress.floatValue = 0f
            val easing = if (reverse) ReverseEasing else ForwardEasing
            val durationNanos = durationMillis * 1_000_000L
            var elapsed = 0L
            // 交接首帧开始计时，避免先停住等待图标和主题恢复平稳
            var last = withFrameNanos { it }
            while (elapsed < durationNanos) {
                val now = withFrameNanos { it }
                // 卡顿时暂停圆圈前进，不让它跳过看不见的一段
                elapsed += (now - last).coerceIn(0L, MAX_REVEAL_FRAME_STEP_NANOS)
                last = now
                progress.floatValue =
                    easing.transform((elapsed.toFloat() / durationNanos).coerceIn(0f, 1f))
            }
        } finally {
            finishReveal()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                containerOffsetInWindow = coordinates.positionInWindow()
            }
            .drawWithCache {
                val bitmap = snapshot.asAndroidBitmap()
                val shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                shader.setLocalMatrix(
                    Matrix().apply {
                        setScale(size.width / bitmap.width, size.height / bitmap.height)
                    },
                )
                val brush: Brush = ShaderBrush(shader)
                val origin = originInWindow - containerOffsetInWindow
                val maxRadius = maxRevealRadius(origin, size).coerceAtLeast(1f)
                val initialRadius = startRadiusPx.coerceIn(1f, maxRadius)
                onDrawBehind {
                    val fraction = progress.floatValue
                    if (reverse) {
                        // 收缩到原点，最后一点淡出，避免留下一个单帧消失的小圆点
                        val radius = maxRadius * (1f - fraction)
                        val alpha = ((1f - fraction) / REVERSE_FADE_SPAN).coerceIn(0f, 1f)
                        if (fraction < 1f && radius > 0.5f && alpha > 0f) {
                            drawCircle(brush = brush, radius = radius, center = origin, alpha = alpha)
                        }
                    } else {
                        val radius = initialRadius + (maxRadius - initialRadius) * fraction
                        val ringWidth = maxRadius - radius
                        if (ringWidth > 0.5f) {
                            drawCircle(
                                brush = brush,
                                radius = radius + ringWidth / 2f,
                                center = origin,
                                style = Stroke(width = ringWidth + 1f),
                            )
                        }
                    }
                }
            },
    )
}

private fun maxRevealRadius(origin: Offset, size: Size): Float {
    val corners = listOf(
        Offset.Zero,
        Offset(size.width, 0f),
        Offset(0f, size.height),
        Offset(size.width, size.height),
    )
    return corners.maxOf { corner -> (corner - origin).getDistance() }
}
