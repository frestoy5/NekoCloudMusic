package top.aryun.cloudmusic.ui.theme.reveal

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import android.view.ViewTreeObserver
import android.view.Window
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import top.aryun.cloudmusic.ui.theme.AppTheme
import kotlin.coroutines.resume
import kotlin.math.sqrt

/** 深浅色切换：正向（变深色）圆形扩散，反向（回浅色）旧画面收缩。 */
internal const val THEME_REVEAL_DURATION_MILLIS = 640
internal const val THEME_REVEAL_REVERSE_DURATION_MILLIS = 560
internal const val THEME_REVEAL_WATCHDOG_DELAY_MILLIS = 4000L

private const val SNAPSHOT_MAX_DIMENSION_PX = 4096
private const val SNAPSHOT_MAX_BYTES = 18L * 1024 * 1024
private const val SNAPSHOT_HEAP_DIVISOR = 16
private const val BYTES_PER_PIXEL = 4
private const val STABLE_DRAW_PASSES = 1
private const val MAX_REVEAL_FRAME_STEP_NANOS = 40_000_000L
private const val FALLBACK_DRAW_TIMEOUT_MS = 120L

/**
 * 主题揭示动画的状态（移植自 NeriPlayer 的 AppThemeRevealState）。
 *
 * 快照、原点、半径与方向都挂在全局单例上：设置页负责发起请求并截图，
 * 主题包装层负责把旧画面盖在最上层画圆。token 用于丢弃过期的截图结果。
 */
object ThemeReveal {
    var snapshot: ImageBitmap? by mutableStateOf(null)
    var originWindow: Offset? by mutableStateOf(null)
    var startRadiusPx: Float by mutableFloatStateOf(1f)
    var reverse: Boolean by mutableStateOf(false)
    var fallbackColor: Color by mutableStateOf(Color.Black)
    var token by mutableIntStateOf(0)
    var captureInFlight: Boolean by mutableStateOf(false)

    val active: Boolean
        get() = snapshot != null && originWindow != null

    fun finish(captureToken: Int) {
        if (captureToken == token) {
            snapshot = null
            originWindow = null
            startRadiusPx = 1f
        }
    }

    fun clear() {
        token++
        snapshot = null
        originWindow = null
        startRadiusPx = 1f
        captureInFlight = false
    }
}

/**
 * 请求切换明暗模式：先截下当前窗口，再改主题并播放圆形揭示动画。
 *
 * 目标模式解析出的明暗与当前一致时（例如跟随系统本来就是白天）直接写偏好，不播动画。
 */
fun requestThemeModeChange(
    scope: CoroutineScope,
    activity: Activity?,
    rootView: View,
    originWindow: Offset,
    startRadiusPx: Float,
    targetMode: String,
    nextDark: Boolean,
    currentDark: Boolean,
    fallbackColor: Color,
) {
    if (ThemeReveal.captureInFlight || ThemeReveal.active) return
    if (targetMode == AppTheme.mode) return
    if (nextDark == currentDark) {
        AppTheme.applyMode(targetMode)
        return
    }
    val captureToken = ThemeReveal.token + 1
    ThemeReveal.token = captureToken
    ThemeReveal.captureInFlight = true
    scope.launch {
        try {
            if (rootView.isAttachedToWindow) awaitStableDraw(rootView)
            val snapshot = runCatching {
                captureThemeRevealSnapshot(activity, rootView)
            }.getOrNull()
            if (ThemeReveal.token != captureToken) return@launch
            if (snapshot == null) {
                // 截图不可用时退回普通换色，保证切换仍然生效
                AppTheme.applyMode(targetMode)
                return@launch
            }
            ThemeReveal.snapshot = snapshot
            ThemeReveal.originWindow = originWindow
            ThemeReveal.startRadiusPx = startRadiusPx.coerceAtLeast(1f)
            ThemeReveal.reverse = !nextDark
            ThemeReveal.fallbackColor = fallbackColor
            AppTheme.applyMode(targetMode)
        } finally {
            if (ThemeReveal.token == captureToken) ThemeReveal.captureInFlight = false
        }
    }
}

/** 沿 Context 链找到 Activity（Compose 里 LocalContext 可能是 ContextThemeWrapper）。 */
fun Context.findHostActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private data class SnapshotSize(val width: Int, val height: Int)

private fun resolveSnapshotSize(width: Int, height: Int, maxDimension: Int = SNAPSHOT_MAX_DIMENSION_PX): SnapshotSize {
    val safeWidth = width.coerceAtLeast(1)
    val safeHeight = height.coerceAtLeast(1)
    val maxPixels = (resolveSnapshotByteBudget() / BYTES_PER_PIXEL).coerceAtLeast(1L)
    val dimensionLimit = minOf(maxDimension.toLong(), maxPixels).toDouble()
    val downsampleRatio = maxOf(
        1.0,
        maxOf(safeWidth, safeHeight) / dimensionLimit,
        sqrt(safeWidth.toDouble() * safeHeight / maxPixels),
    )
    return SnapshotSize(
        width = (safeWidth / downsampleRatio).toInt().coerceAtLeast(1),
        height = (safeHeight / downsampleRatio).toInt().coerceAtLeast(1),
    )
}

private fun resolveSnapshotByteBudget(): Long =
    minOf(
        SNAPSHOT_MAX_BYTES,
        (Runtime.getRuntime().maxMemory() / SNAPSHOT_HEAP_DIVISOR)
            .coerceAtLeast(BYTES_PER_PIXEL.toLong()),
    )

private suspend fun captureThemeRevealSnapshot(
    activity: Activity?,
    fallbackView: View,
): ImageBitmap? {
    val windowSnapshot = activity?.let { captureWindowSnapshot(it.window) }?.asImageBitmap()
    if (windowSnapshot != null) return windowSnapshot
    // 硬件加速的 View 不能直接 draw 到软件 Bitmap；普通换色兜底即可
    if (fallbackView.isHardwareAccelerated) return null
    return withContext(Dispatchers.Main.immediate) {
        runCatching { fallbackView.drawScaledBitmap()?.asImageBitmap() }.getOrNull()
    }
}

internal suspend fun captureWindowSnapshot(window: Window, maxDimension: Int = SNAPSHOT_MAX_DIMENSION_PX): Bitmap? =
    suspendCancellableCoroutine { continuation ->
        val decorView = window.decorView
        if (minOf(decorView.width, decorView.height) <= 0) {
            continuation.resume(null)
            return@suspendCancellableCoroutine
        }
        val target = resolveSnapshotSize(decorView.width, decorView.height, maxDimension)
        val bitmap = createBitmap(target.width, target.height, Bitmap.Config.ARGB_8888)
        PixelCopy.request(
            window,
            bitmap,
            { result ->
                if (result == PixelCopy.SUCCESS) {
                    continuation.resume(bitmap)
                } else {
                    bitmap.recycle()
                    continuation.resume(null)
                }
            },
            Handler(Looper.getMainLooper()),
        )
    }

private fun View.drawScaledBitmap(): Bitmap? {
    if (minOf(width, height) <= 0) return null
    val target = resolveSnapshotSize(width, height)
    return createBitmap(target.width, target.height, Bitmap.Config.ARGB_8888).also { bitmap ->
        val canvas = Canvas(bitmap)
        canvas.scale(
            target.width.toFloat() / width.toFloat(),
            target.height.toFloat() / height.toFloat(),
        )
        draw(canvas)
    }
}

private suspend fun awaitNextDraw(view: View) {
    if (!view.isAttachedToWindow || view.width <= 0 || view.height <= 0) return
    withTimeoutOrNull(FALLBACK_DRAW_TIMEOUT_MS) {
        suspendCancellableCoroutine { continuation ->
            val observer = view.viewTreeObserver
            var handled = false
            val listener = object : ViewTreeObserver.OnDrawListener {
                override fun onDraw() {
                    if (handled) return
                    handled = true
                    view.post {
                        if (observer.isAlive) observer.removeOnDrawListener(this)
                        if (continuation.isActive) continuation.resume(Unit)
                    }
                }
            }
            observer.addOnDrawListener(listener)
            continuation.invokeOnCancellation {
                if (handled) return@invokeOnCancellation
                handled = true
                view.post {
                    if (observer.isAlive) observer.removeOnDrawListener(listener)
                }
            }
            view.invalidate()
        }
    }
}

private suspend fun awaitStableDraw(view: View) {
    repeat(STABLE_DRAW_PASSES) { awaitNextDraw(view) }
}
