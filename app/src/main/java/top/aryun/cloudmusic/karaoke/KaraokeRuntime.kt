package top.aryun.cloudmusic.karaoke

import android.os.SystemClock
import androidx.media3.common.util.UnstableApi
import top.aryun.cloudmusic.util.NPLogger
import top.aryun.cloudmusic.karaoke.assets.KaraokeNativeRuntime
import top.aryun.cloudmusic.karaoke.assets.KaraokeNpuGuard
import top.aryun.cloudmusic.karaoke.assets.KaraokeNpuRuntime
import top.aryun.cloudmusic.karaoke.device.hasRoomForModel
import top.aryun.cloudmusic.karaoke.engine.ExecuTorchVocalSeparator
import top.aryun.cloudmusic.karaoke.engine.KaraokeEngine
import top.aryun.cloudmusic.karaoke.engine.KaraokeEngineListener
import top.aryun.cloudmusic.karaoke.engine.KaraokeStream
import top.aryun.cloudmusic.karaoke.engine.KaraokeStreamProgress
import top.aryun.cloudmusic.karaoke.engine.NoVocalResults
import top.aryun.cloudmusic.karaoke.engine.NpuVocalSeparator
import top.aryun.cloudmusic.karaoke.engine.VocalResultCache
import top.aryun.cloudmusic.karaoke.engine.VocalSeparator
import top.aryun.cloudmusic.karaoke.engine.VocalSeparatorFactory
import top.aryun.cloudmusic.karaoke.sink.KaraokeSinkHost
import top.aryun.cloudmusic.karaoke.model.KaraokeBlocker
import top.aryun.cloudmusic.karaoke.model.KaraokeEngineStatus
import top.aryun.cloudmusic.karaoke.model.KaraokeNpuIssue
import top.aryun.cloudmusic.karaoke.model.KaraokeRuntimeStats

private const val TAG = "NERI-Karaoke"
private const val SPEED_SMOOTHING = 0.3f
private const val HOLD_MARGIN_MS = 350L
private const val HOLD_MIN_MS = 600L

/**
 * 跳转后静候的时间跟着实测速度走：留够算完一个窗口的时间，再多就不如先放原声
 * 换模型时还在算的旧模型窗口不算数，否则新模型还没测过速度，等待就被旧模型缩短了
 */
internal fun karaokeHoldAfter(measured: KaraokeModelSpec, current: KaraokeModelSpec?, computeSeconds: Double, currentMs: Long): Long =
    if (measured != current) {
        currentMs
    } else {
        ((computeSeconds * 1_000).toLong() + HOLD_MARGIN_MS).coerceIn(HOLD_MIN_MS, HOLD_MAX_MS)
    }

/** 把当前状态归纳成界面上的一句话 */
internal fun karaokeStatusOf(
    snapshot: KaraokeRuntimeSnapshot,
    formatSupported: Boolean,
    progress: KaraokeStreamProgress?,
    wetSeen: Boolean
): Pair<KaraokeEngineStatus, KaraokeBlocker?> = when {
    !snapshot.enabled -> KaraokeEngineStatus.OFF to null
    snapshot.gains.isUniform && formatSupported -> KaraokeEngineStatus.ACTIVE to null
    !formatSupported -> KaraokeEngineStatus.BLOCKED to KaraokeBlocker.UNSUPPORTED_FORMAT
    snapshot.blocker != null -> KaraokeEngineStatus.BLOCKED to snapshot.blocker
    snapshot.model == null -> KaraokeEngineStatus.BLOCKED to KaraokeBlocker.NOT_INSTALLED
    progress == null -> KaraokeEngineStatus.ACTIVE to null
    progress.wet && !progress.starved -> KaraokeEngineStatus.ACTIVE to null
    wetSeen -> KaraokeEngineStatus.CATCHING_UP to null
    else -> KaraokeEngineStatus.PREPARING to null
}

/** 总控在启动时交给推理线程的设备能力 */
internal class KaraokeRuntimeHost(
    /** 有运行库可用的 ABI；null 表示这台设备跑不了 */
    val abi: String?,
    val freeMemoryMb: () -> Int,
    val results: VocalResultCache,
    val npuGuard: KaraokeNpuGuard
)

/** 推理线程上发生的事情，参数里的模型用来识别换模型或换权重之后才到的旧通知 */
internal interface KaraokeRuntimeEvents {
    /** 完成一个窗口：前进的音频秒数和计算秒数 */
    fun onWindowMeasured(modelId: String, audioSeconds: Double, computeSeconds: Double, bufferedSeconds: Float = 0f)
    fun onLoadFailed(model: KaraokeModelSpec)
    fun onMemoryShort(model: KaraokeModelSpec)

    /** 用不了 NPU，同一个模型还可以用 CPU 算 */
    fun onNpuUnavailable(model: KaraokeModelSpec, issue: KaraokeNpuIssue)
}

/**
 * 把播放链路上的处理级、推理线程和对外状态连在一起
 * 整个进程只有一份：模型和运行库在几个播放器实例之间共用
 */
@UnstableApi
internal object KaraokeRuntime : KaraokeSinkHost, KaraokeEngineListener {
    private val engine = KaraokeEngine(
        snapshot = KaraokeRuntimeState::current,
        separators = Separators,
        listener = this,
        results = { host?.results ?: NoVocalResults }
    )

    @Volatile
    var host: KaraokeRuntimeHost? = null

    @Volatile
    var events: KaraokeRuntimeEvents? = null

    /** 最近一次模型载入失败的原因，供卡拉 OK 面板显示；成功载入后清空 */
    @Volatile
    var lastLoadFailure: String? = null

    @Volatile
    private var formatSupported = true

    @Volatile
    private var lastProgress: KaraokeStreamProgress? = null

    @Volatile
    private var lastSampleRate = 0

    @Volatile
    private var wetSeen = false

    /** 换模型和记录实测速度都要改等待上限，两者不能交错 */
    private val holdLock = Any()

    /** 设置变化后调用：发布新快照并让推理线程重新决定要不要工作 */
    fun publish(next: KaraokeRuntimeSnapshot) {
        synchronized(holdLock) {
            // 另一个模型的速度不能用来估计这个模型
            if (next.model != KaraokeRuntimeState.current().model) KaraokeRuntimeState.holdTimeoutMs = HOLD_MAX_MS
            KaraokeRuntimeState.publish(next)
        }
        refreshStats()
        engine.wake()
    }

    /** 模型文件变化后，允许重新尝试载入 */
    fun retryLoading() {
        lastLoadFailure = null
        engine.forgetFailure()
    }

    override fun snapshot(): KaraokeRuntimeSnapshot = KaraokeRuntimeState.current()

    override fun holdTimeoutMs(): Long = KaraokeRuntimeState.holdTimeoutMs

    override fun elapsedRealtimeMs(): Long = SystemClock.elapsedRealtime()

    override fun attach(stream: KaraokeStream) {
        wetSeen = false
        lastProgress = null
        engine.attach(stream)
    }

    override fun detach(stream: KaraokeStream) {
        engine.detach(stream)
        lastProgress = null
        refreshStats()
    }

    override fun wake() = engine.wake()

    override fun onFormatSupport(supported: Boolean) {
        if (formatSupported == supported) return
        formatSupported = supported
        refreshStats()
    }

    override fun onWindow(model: KaraokeModelSpec, threads: Int, audioSeconds: Double, computeSeconds: Double) {
        lastLoadFailure = null
        val speed = if (computeSeconds > 0.0) (audioSeconds / computeSeconds).toFloat() else 0f
        synchronized(holdLock) {
            KaraokeRuntimeState.holdTimeoutMs = karaokeHoldAfter(
                measured = model,
                current = KaraokeRuntimeState.current().model,
                computeSeconds = computeSeconds,
                currentMs = KaraokeRuntimeState.holdTimeoutMs
            )
        }
        KaraokeRuntimeState.updateStats { it.measured(model, threads, speed) }
        events?.onWindowMeasured(model.id, audioSeconds, computeSeconds, KaraokeRuntimeState.stats.value.bufferedSeconds)
    }

    // 换了模型、线程数或处理器，以前的速度就不再有参考价值
    private fun KaraokeRuntimeStats.measured(model: KaraokeModelSpec, threads: Int, speed: Float): KaraokeRuntimeStats {
        val onNpu = model.npu != null
        val comparable = speedFactor > 0f && activeModelId == model.id && this.threads == threads && this.onNpu == onNpu
        return copy(
            speedFactor = if (comparable) speedFactor + SPEED_SMOOTHING * (speed - speedFactor) else speed,
            activeModelId = model.id,
            threads = threads,
            reused = false,
            onNpu = onNpu,
            memoryMb = model.workingMemoryMb
        )
    }

    override fun onReused(model: KaraokeModelSpec) = KaraokeRuntimeState.updateStats { it.copy(reused = true) }

    override fun onProgress(progress: KaraokeStreamProgress?, sampleRate: Int) {
        lastProgress = progress
        lastSampleRate = sampleRate
        if (progress?.wet == true) wetSeen = true
        refreshStats()
    }

    override fun onLoadFailed(model: KaraokeModelSpec, error: Throwable?) {
        lastLoadFailure = error?.stackTraceToString()?.take(3000)
            ?: "模型加载返回空（运行库、模型或音频格式不受支持）"
        NPLogger.e(TAG, "model ${model.id} could not be used, npu=${model.npu != null}", error)
        if (model.npu != null) events?.onNpuUnavailable(model, KaraokeNpuIssue.FAILED) else events?.onLoadFailed(model)
    }

    override fun onMemoryShort(model: KaraokeModelSpec) {
        NPLogger.w(TAG, "not enough free memory for ${model.id}, needs about ${model.workingMemoryMb} MB")
        if (model.npu != null) events?.onNpuUnavailable(model, KaraokeNpuIssue.LOW_MEMORY) else events?.onMemoryShort(model)
    }

    override fun onUnloaded() {
        NPLogger.i(TAG, "model unloaded after idling")
        KaraokeRuntimeState.updateStats { it.copy(activeModelId = "", threads = 0, memoryMb = 0) }
    }

    private fun refreshStats() {
        val progress = lastProgress
        val (status, blocker) = karaokeStatusOf(KaraokeRuntimeState.current(), formatSupported, progress, wetSeen)
        val buffered = if (progress != null && lastSampleRate > 0) {
            progress.bufferedVocalFrames.toFloat() / lastSampleRate
        } else {
            0f
        }
        KaraokeRuntimeState.updateStats { it.copy(status = status, blocker = blocker, bufferedSeconds = buffered) }
    }

    private object Separators : VocalSeparatorFactory {
        override fun create(model: KaraokeModelSpec, threads: Int): VocalSeparator? {
            val current = host ?: return null
            val npu = model.npu
            if (npu != null) {
                // 载入运行库也算在这次尝试里：驱动可能在载入时就让应用退出
                return NpuVocalSeparator.load(npu, model.layout, current.npuGuard, prepare = {
                    KaraokeNpuRuntime.ensureLoaded(npu.directory, npu.architecture)
                })
            }
            val abi = current.abi ?: return null
            if (!KaraokeNativeRuntime.ensureLoaded(model.runtimeDirectory, abi)) return null
            return ExecuTorchVocalSeparator.load(model, threads)
        }

        override fun hasRoomFor(model: KaraokeModelSpec): Boolean =
            hasRoomForModel(model.workingMemoryMb, host?.freeMemoryMb?.invoke() ?: Int.MAX_VALUE)
    }
}

/** 处理级和推理线程以外的代码只需要这几个入口，测试里可以替换 */
internal interface KaraokeRuntimePort {
    fun publish(snapshot: KaraokeRuntimeSnapshot)
    fun retryLoading()
    fun setEvents(events: KaraokeRuntimeEvents)

    /** 删掉保存的分离结果，在后台线程调用；执行时如果设置又要保存了就不删 */
    fun clearResults()
}

@UnstableApi
internal object LiveKaraokeRuntimePort : KaraokeRuntimePort {
    override fun publish(snapshot: KaraokeRuntimeSnapshot) = KaraokeRuntime.publish(snapshot)

    override fun retryLoading() = KaraokeRuntime.retryLoading()

    override fun setEvents(events: KaraokeRuntimeEvents) {
        KaraokeRuntime.events = events
    }

    override fun clearResults() {
        KaraokeRuntime.host?.results?.clear { KaraokeRuntimeState.current().reuseResults }
    }
}
