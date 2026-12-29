package top.aryun.cloudmusic.player

import android.app.Activity
import android.app.Application
import android.content.ComponentCallbacks
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.data.FloatingLyricsPrefsCodec
import top.aryun.cloudmusic.core.data.FloatingLyricsSettings
import top.aryun.cloudmusic.core.data.LyricEdits
import top.aryun.cloudmusic.core.model.LyricLine
import top.aryun.cloudmusic.core.model.Parsers
import top.aryun.cloudmusic.core.model.Song
import top.aryun.cloudmusic.player.floating.readsAcross
import top.aryun.cloudmusic.util.NPLogger
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 「悬浮于外部歌词」：盖在其它应用上面的系统悬浮窗（移植自 NeriPlayer）。
 *
 * 开关、位置、样式全部由 [FloatingLyricsSettings] 驱动。悬浮窗挂在 Application 上，
 * 不额外起前台服务；播放状态直接观察 [PlayerController.state]，切歌时自行加载歌词。
 * 需要用户在系统设置里授予「显示在其他应用上层」权限。
 */
object ExternalFloatingLyrics {
    private const val TAG = "FloatingLyrics"
    private const val LONG_PRESS_DELAY_MS = 350L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var application: Application? = null
    private var windowManager: WindowManager? = null
    private var view: FloatingLyricsView? = null
    private var params: WindowManager.LayoutParams? = null
    private var shown = false
    private var initialized = false
    private var settings = FloatingLyricsSettings()
    private var lyrics: List<LyricLine> = emptyList()
    private var songKey: String? = null
    private var lineIndex = Int.MIN_VALUE
    private var loadJob: Job? = null
    private var observeJob: Job? = null
    private var resumedActivities = 0
    private var touchSlop = 0

    private var dragDownRawX = 0f
    private var dragDownRawY = 0f
    private var dragStartX = 0
    private var dragStartY = 0
    private var dragging = false
    private var dragMoved = false

    private val longPressRunnable = Runnable {
        if (settings.longPressDragEnabled) {
            dragging = true
            view?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
    }

    private val lifecycle = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityStarted(activity: Activity) = Unit
        override fun onActivityResumed(activity: Activity) {
            resumedActivities++
            sync()
        }

        override fun onActivityPaused(activity: Activity) {
            resumedActivities = (resumedActivities - 1).coerceAtLeast(0)
            sync()
        }

        override fun onActivityStopped(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }

    private val configCallbacks = object : ComponentCallbacks {
        override fun onConfigurationChanged(newConfig: Configuration) {
            scope.launch { sync() }
        }

        override fun onLowMemory() = Unit
    }

    @Synchronized
    fun init(context: Context) {
        if (initialized) return
        initialized = true
        val app = context.applicationContext as? Application ?: return
        application = app
        windowManager = app.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        touchSlop = ViewConfiguration.get(app).scaledTouchSlop
        app.registerActivityLifecycleCallbacks(lifecycle)
        app.registerComponentCallbacks(configCallbacks)
        sync()
    }

    fun hasPermission(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun requestPermission(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
            .onFailure { NPLogger.w(TAG, "打开悬浮窗权限页失败：${it.message}") }
    }

    /**
     * 重新读取偏好并同步悬浮窗：设置页改完、授权页返回、前后台切换后都调用它。
     */
    fun sync() {
        val app = application ?: return
        settings = FloatingLyricsPrefsCodec.decode(AppGraph.store.floatingLyricsConfig)
        val visible = settings.enabled &&
            hasPermission(app) &&
            !(settings.hideInApp && resumedActivities > 0)
        if (!visible) {
            detach()
            return
        }
        ensureObserver()
        if (!attach()) return
        view?.setPlaybackActive(PlayerController.state.value.playing)
        lineIndex = Int.MIN_VALUE
        updateForPosition(PlayerController.state.value.positionMs)
    }

    private fun ensureObserver() {
        if (observeJob != null) return
        observeJob = scope.launch {
            PlayerController.state.collect { state ->
                view?.setPlaybackActive(state.playing)
                val song = state.current
                if (song == null) {
                    lyrics = emptyList()
                    songKey = null
                    lineIndex = Int.MIN_VALUE
                    updateViewContent()
                    return@collect
                }
                if (song.key != songKey) {
                    songKey = song.key
                    lyrics = emptyList()
                    lineIndex = Int.MIN_VALUE
                    loadLyrics(song)
                }
                updateForPosition(state.positionMs)
            }
        }
    }

    private fun loadLyrics(song: Song) {
        loadJob?.cancel()
        loadJob = scope.launch {
            val edited = LyricEdits.read(song.key)
            val lines = if (edited != null) {
                Parsers.parseEditedLrc(edited)
            } else {
                runCatching { CrossSourceMatch.lyrics(song) }
                    .onFailure { NPLogger.w(TAG, "加载外部悬浮歌词失败：${it.message}") }
                    .getOrDefault(emptyList())
            }
            if (songKey == song.key) {
                lyrics = lines
                lineIndex = Int.MIN_VALUE
                updateForPosition(PlayerController.state.value.positionMs)
            }
        }
    }

    private fun updateForPosition(positionMs: Long) {
        val index = if (lyrics.isEmpty()) -1 else lyrics.indexOfLast { it.timeMs <= positionMs }
        if (index == lineIndex) return
        lineIndex = index
        updateViewContent()
    }

    private fun updateViewContent() {
        val v = view ?: return
        if (!shown) return
        val content = displayLines()
        v.visibility = if (content.isEmpty()) View.GONE else View.VISIBLE
        v.updateContent(settings, content)
    }

    private fun displayLines(): List<FloatingDisplayLine> {
        if (lyrics.isEmpty()) return emptyList()
        val start = lineIndex.coerceAtLeast(0)
        return lyrics.drop(start).take(settings.sentenceCount).map {
            FloatingDisplayLine(it.text, it.translation)
        }
    }

    private fun attach(): Boolean {
        val app = application ?: return false
        val manager = windowManager ?: return false
        val v = view ?: FloatingLyricsView(app).also {
            view = it
            it.setOnTouchListener(touchListener)
        }
        val next = createParams(app) ?: return false
        val ok = runCatching {
            if (shown) manager.updateViewLayout(v, next) else manager.addView(v, next)
        }.isSuccess
        if (!ok) {
            NPLogger.w(TAG, "添加/更新悬浮窗失败（可能缺少悬浮窗权限）")
            return false
        }
        params = next
        shown = true
        // 悬浮窗高度要等布局完成才知道；按 Neri 的规则把 Y 重新映射到可拖动范围里
        v.post {
            if (shown && params === next) {
                applyStoredPosition(next)
                runCatching { manager.updateViewLayout(v, next) }
            }
        }
        return true
    }

    /** 把保存的相对位置映射到屏幕内可拖动范围：文字模式扣掉悬浮窗自身宽高。 */
    private fun applyStoredPosition(lp: WindowManager.LayoutParams) {
        val manager = windowManager ?: return
        val v = view ?: return
        val (screenWidth, screenHeight) = screenSize(manager)
        if (screenWidth <= 0 || screenHeight <= 0) return
        val viewHeight = v.height.takeIf { it > 0 } ?: return
        val horizontalRange = (screenWidth - lp.width).coerceAtLeast(0)
        val verticalRange = (screenHeight - viewHeight).coerceAtLeast(0)
        if (settings.sideIsland.enabled) {
            lp.x = if (settings.sideIsland.onRightEdge) horizontalRange else 0
            lp.y = (settings.sideIsland.positionY * verticalRange).roundToInt().coerceIn(0, verticalRange)
        } else {
            val (xNorm, yNorm) = positionFor(manager)
            lp.x = (xNorm * horizontalRange).roundToInt().coerceIn(0, horizontalRange)
            lp.y = (yNorm * verticalRange).roundToInt().coerceIn(0, verticalRange)
        }
    }

    private fun positionFor(manager: WindowManager): Pair<Float, Float> {
        val app = application ?: return settings.positionX to settings.positionY
        val landscape = app.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        return if (landscape) {
            settings.landscapePositionX to settings.landscapePositionY
        } else {
            settings.positionX to settings.positionY
        }
    }

    private fun detach() {
        applyViewRemoved()
        observeJob?.cancel()
        observeJob = null
        loadJob?.cancel()
        loadJob = null
        songKey = null
        lyrics = emptyList()
        lineIndex = Int.MIN_VALUE
    }

    private fun applyViewRemoved() {
        val v = view
        val manager = windowManager
        if (shown && v != null && manager != null) {
            runCatching { manager.removeView(v) }
        }
        shown = false
        params = null
    }

    private fun createParams(context: Context): WindowManager.LayoutParams? {
        val manager = windowManager ?: return null
        val (screenWidth, screenHeight) = screenSize(manager)
        if (screenWidth <= 0 || screenHeight <= 0) return null
        val density = context.resources.displayMetrics.density
        val landscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val width = if (settings.sideIsland.enabled) {
            val islandText = displayLines().firstOrNull()?.text.orEmpty()
            val textSizePx = settings.fontSizeSp * density
            val desired = if (readsAcross(islandText)) {
                dp(density, 120f)
            } else {
                textSizePx * 2.5f + dp(density, 24f)
            }
            desired.toInt().coerceIn(dp(density, 48f), screenWidth)
        } else {
            val maxWidthDp = if (landscape) settings.landscapeMaxWidthDp else settings.maxWidthDp
            (maxWidthDp * density).toInt().coerceIn(dp(density, 80f), screenWidth)
        }
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        val touchable = settings.longPressDragEnabled || !settings.clickThroughEnabled
        if (!touchable) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        val lp = WindowManager.LayoutParams(
            width,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT,
        )
        lp.gravity = Gravity.TOP or Gravity.START
        if (settings.sideIsland.enabled) {
            lp.x = if (settings.sideIsland.onRightEdge) screenWidth - width else 0
            lp.y = (settings.sideIsland.positionY * screenHeight).toInt()
                .coerceIn(0, (screenHeight - dp(density, 60f)).coerceAtLeast(0))
        } else {
            val xNorm = if (landscape) settings.landscapePositionX else settings.positionX
            val yNorm = if (landscape) settings.landscapePositionY else settings.positionY
            lp.x = (xNorm * screenWidth).toInt().coerceIn(0, (screenWidth - width).coerceAtLeast(0))
            lp.y = (yNorm * screenHeight).toInt().coerceIn(0, screenHeight)
        }
        return lp
    }

    private fun screenSize(manager: WindowManager): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = manager.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            manager.defaultDisplay.getRealMetrics(metrics)
            metrics.widthPixels to metrics.heightPixels
        }
    }

    private fun dp(density: Float, value: Float): Int = (value * density).toInt()

    private val touchListener = View.OnTouchListener { target, event ->
        val lp = params
        if (lp == null || !settings.longPressDragEnabled) {
            return@OnTouchListener false
        }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                dragDownRawX = event.rawX
                dragDownRawY = event.rawY
                dragStartX = lp.x
                dragStartY = lp.y
                dragging = false
                dragMoved = false
                target.postDelayed(longPressRunnable, LONG_PRESS_DELAY_MS)
                true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!dragging) {
                    if (abs(event.rawX - dragDownRawX) > touchSlop ||
                        abs(event.rawY - dragDownRawY) > touchSlop
                    ) {
                        target.removeCallbacks(longPressRunnable)
                    }
                    return@OnTouchListener true
                }
                dragMoved = true
                moveOverlay(
                    lp,
                    (dragStartX + (event.rawX - dragDownRawX)).toInt(),
                    (dragStartY + (event.rawY - dragDownRawY)).toInt(),
                )
                true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                target.removeCallbacks(longPressRunnable)
                if (dragging) {
                    dragging = false
                    if (dragMoved) persistDraggedPosition(lp)
                }
                true
            }

            else -> false
        }
    }

    private fun moveOverlay(lp: WindowManager.LayoutParams, x: Int, y: Int) {
        val manager = windowManager ?: return
        val (screenWidth, screenHeight) = screenSize(manager)
        val width = lp.width
        val height = view?.height ?: 0
        lp.x = x.coerceIn(0, (screenWidth - width).coerceAtLeast(0))
        lp.y = y.coerceIn(0, (screenHeight - height).coerceAtLeast(0))
        runCatching { manager.updateViewLayout(view, lp) }
    }

    private fun persistDraggedPosition(lp: WindowManager.LayoutParams) {
        val app = application ?: return
        val manager = windowManager ?: return
        val (screenWidth, screenHeight) = screenSize(manager)
        if (screenWidth <= 0 || screenHeight <= 0) return
        val landscape = app.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val viewHeight = view?.height ?: 0
        val horizontalRange = (screenWidth - lp.width).coerceAtLeast(1)
        val verticalRange = (screenHeight - viewHeight).coerceAtLeast(1)
        val next = if (settings.sideIsland.enabled) {
            val onRightEdge = lp.x + lp.width / 2f >= screenWidth / 2f
            val positionY = (lp.y / verticalRange.toFloat()).coerceIn(0f, 1f)
            settings.copy(
                sideIsland = settings.sideIsland.copy(
                    onRightEdge = onRightEdge,
                    positionY = positionY,
                ),
            )
        } else {
            val xNorm = (lp.x / horizontalRange.toFloat()).coerceIn(0f, 1f)
            val yNorm = (lp.y / verticalRange.toFloat()).coerceIn(0f, 1f)
            if (landscape) {
                settings.copy(landscapePositionX = xNorm, landscapePositionY = yNorm)
            } else {
                settings.copy(positionX = xNorm, positionY = yNorm)
            }
        }
        AppGraph.store.floatingLyricsConfig = FloatingLyricsPrefsCodec.encode(next.normalized())
        // 重新读取并吸附到屏幕边缘 / 重新排版
        sync()
    }
}
