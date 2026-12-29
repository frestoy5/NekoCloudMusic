package top.aryun.cloudmusic.karaoke.background

/**
 * 卡拉 OK 模型下载请求。
 *
 * 移植自 NeriPlayer：Neri 用 WorkManager 在后台续传，YuefanBox 这里简化成当前进程内的协程下载，
 * 字段保留下来给 KaraokeController 使用。
 */
internal data class ModelDownloadRequest(
    val npuOnly: Boolean = false,
    val thenEnable: Boolean = false,
    val unmeteredOnly: Boolean = false,
)

/** 简化版后台下载协调器：不做跨进程续传，真正下载由 KaraokeController 的协程完成。 */
internal class BackgroundDownload(
    private val onUnmeteredNetwork: () -> Boolean = { true },
) {
    val permitted: Boolean get() = true

    fun newRequest(npuOnly: Boolean = false, thenEnable: Boolean = false) =
        ModelDownloadRequest(
            npuOnly = npuOnly,
            thenEnable = thenEnable,
            unmeteredOnly = onUnmeteredNetwork(),
        )

    fun start(request: ModelDownloadRequest) = Unit

    fun drop() = Unit
}
