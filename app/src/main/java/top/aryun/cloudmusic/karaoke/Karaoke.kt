package top.aryun.cloudmusic.karaoke

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import okhttp3.OkHttpClient
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.karaoke.assets.KaraokeAssetStore
import top.aryun.cloudmusic.karaoke.assets.KaraokeDownloader
import top.aryun.cloudmusic.karaoke.assets.KaraokeImportSource
import top.aryun.cloudmusic.karaoke.assets.KaraokeInstaller
import top.aryun.cloudmusic.karaoke.assets.KaraokeNativeRuntime
import top.aryun.cloudmusic.karaoke.assets.KaraokeNpuGuard
import top.aryun.cloudmusic.karaoke.assets.KaraokeRuntimeCatalog
import top.aryun.cloudmusic.karaoke.background.BackgroundDownload
import top.aryun.cloudmusic.karaoke.device.KaraokePowerMonitor
import top.aryun.cloudmusic.karaoke.device.readFreeMemoryMb
import top.aryun.cloudmusic.karaoke.device.readKaraokeDeviceProfile
import top.aryun.cloudmusic.karaoke.engine.VocalResultCache
import top.aryun.cloudmusic.karaoke.proxy.GitHubProxy
import java.io.File
import java.util.concurrent.TimeUnit

private const val STORAGE_DIRECTORY = "karaoke"
private const val RESULTS_DIRECTORY = "karaoke-vocals"
private const val NPU_GUARD_FILE = "npu-attempts"

/**
 * 界面使用卡拉 OK 功能的入口（移植自 NeriPlayer）。
 *
 * 第一次访问时才建立，没用过这个功能的用户不付出任何启动开销。
 * 只移植 CPU（ExecuTorch）路径；NPU 相关代码保留但 npuArchitecture 传 null，不会提供 NPU 下载。
 */
object Karaoke {
    private val storedSettings = MutableStateFlow("")

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    val controller: KaraokeController by lazy(LazyThreadSafetyMode.SYNCHRONIZED, ::createController)

    /** 应用还没初始化完时返回 null */
    fun controllerOrNull(): KaraokeController? =
        if (AppGraph.initialized) runCatching { controller }.getOrNull() else null

    /** 播放链路用它判断是否必须保持 PCM 输出 */
    val needsPcm: Boolean
        get() = KaraokeRuntimeState.current().let { it.enabled && it.model != null }

    /** 从系统文件选择器选中的文件安装 */
    fun importFrom(context: Context, uris: List<Uri>, thenEnable: Boolean) {
        val resolver = context.applicationContext.contentResolver
        controller.importFiles(
            uris.map { uri -> KaraokeImportSource { resolver.openInputStream(uri) } },
            thenEnable,
        )
    }

    @OptIn(UnstableApi::class)
    private fun createController(): KaraokeController {
        val context = AppGraph.applicationContext
        val profile = readKaraokeDeviceProfile(context)
        // 安装包自带原版 ExecuTorch 库；提前交给系统加载器，避免模型加载受下载运行库影响
        KaraokeNativeRuntime.prepareBundled(profile.abi)
        val bundledRuntimeAbis = profile.abi?.takeIf { abi ->
            abi == "arm64-v8a" && KaraokeRuntimeCatalog.device.buildsFor(abi).any { it.directoryName == abi }
        }?.let(::setOf) ?: emptySet()
        val power = KaraokePowerMonitor(context)
        val storage = File(context.noBackupFilesDir, STORAGE_DIRECTORY)
        val npuGuard = KaraokeNpuGuard(File(storage, NPU_GUARD_FILE))
        KaraokeRuntime.host = KaraokeRuntimeHost(
            abi = profile.abi,
            freeMemoryMb = { readFreeMemoryMb(context) },
            results = VocalResultCache(File(context.cacheDir, RESULTS_DIRECTORY)),
            npuGuard = npuGuard,
        )
        val background = BackgroundDownload()
        val installer = KaraokeInstaller(
            store = KaraokeAssetStore(storage),
            downloader = KaraokeDownloader(
                client = httpClient,
                proxies = flowOf<List<GitHubProxy>>(emptyList()),
                permitted = { background.permitted },
            ),
            abi = profile.abi,
            // YuefanBox 只提供 CPU 推理
            npuArchitecture = null,
            bundledRuntimeAbis = bundledRuntimeAbis,
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        storedSettings.value = AppGraph.store.karaokeSettings
        return KaraokeController(
            KaraokeEnvironment(
                scope = scope,
                ioDispatcher = Dispatchers.IO,
                runtime = LiveKaraokeRuntimePort,
                runtimeStats = KaraokeRuntimeState.stats,
                installer = installer,
                background = background,
                profile = profile,
                npuGuard = npuGuard,
                powerCondition = power.condition,
                storedSettings = storedSettings,
                saveSettings = { raw ->
                    AppGraph.store.karaokeSettings = raw
                    storedSettings.value = raw
                },
                onEnabledChanged = power::setListening,
                onPcmDemandChanged = {},
            ),
        ).also { it.start() }
    }
}
