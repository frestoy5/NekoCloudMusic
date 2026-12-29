package top.aryun.cloudmusic

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import okhttp3.OkHttpClient
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.anime.AnimeDownloadManager
import top.aryun.cloudmusic.core.net.KugouVipManager
import top.aryun.cloudmusic.core.net.NetworkSettings
import top.aryun.cloudmusic.core.net.NetworkStatus
import top.aryun.cloudmusic.player.AudioCache
import top.aryun.cloudmusic.player.ExternalFloatingLyrics
import top.aryun.cloudmusic.player.PlayerController
import top.aryun.cloudmusic.util.AppLocale
import top.aryun.cloudmusic.util.NPLogger

class YzliyinApp : Application() {

    /**
     * 界面语言：Application 自己也要按所选语言重包。
     *
     * 通知栏、后台 PlaybackService、以及 `core/net` 深层那些拿不到 Compose
     * 上下文的错误文案，解析资源用的都是 applicationContext——只包 MainActivity
     * 的话这些地方会一直按**系统语言**显示，跟界面里选的对不上。
     *
     * 这一步跑在 `Application.onCreate` 前面，`AppGraph` 还没初始化，
     * 所以 [AppLocale.init] / 读偏好都直接走 SharedPreferences。
     */
    override fun attachBaseContext(newBase: Context) {
        AppLocale.init(newBase)
        super.attachBaseContext(AppLocale.wrap(newBase, AppLocale.currentLanguage))
    }

    override fun onCreate() {
        super.onCreate()
        NPLogger.init(this)
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        if (defaultHandler !is CrashLogHandler) {
            Thread.setDefaultUncaughtExceptionHandler(CrashLogHandler(defaultHandler))
        }
        NetworkSettings.init(this)
        installImageLoader()
        AppGraph.init(this)
        AnimeDownloadManager.init(this)
        PlayerController.init(this)
        ExternalFloatingLyrics.init(this)
        AudioCache.init(this)
        NetworkStatus.start(this)
        KugouVipManager.scheduleAutoClaim()
        registerActivityLifecycleCallbacks(ListenTogetherLifecycleCallbacks())
    }

    /**
     * Coil 单例：给图片请求加一个拦截器，按「图片加速」把 Bangumi 图片改写到
     * wsrv.nl；直连模式不改 URL。代理也会随 OkHttp 默认 ProxySelector 一起生效。
     */
    private fun installImageLoader() {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                chain.proceed(NetworkSettings.rewriteImageRequest(chain.request()))
            }
            .build()
        SingletonImageLoader.setSafe { context ->
            ImageLoader.Builder(context)
                .components {
                    add(OkHttpNetworkFetcherFactory(callFactory = { client }))
                }
                .build()
        }
    }
}

/** 先写崩溃日志，再交回系统默认处理器，保留系统原有的闪退流程。 */
private class CrashLogHandler(
    private val delegate: Thread.UncaughtExceptionHandler?,
) : Thread.UncaughtExceptionHandler {
    override fun uncaughtException(thread: Thread, error: Throwable) {
        runCatching { NPLogger.crash(thread, error) }
        delegate?.uncaughtException(thread, error)
    }
}

/**
 * 用 Activity 前后台切换近似进程前后台：一起听据此决定要不要
 * 探活/重连前台 WS、是否持有后台 WakeLock 保活。
 */
private class ListenTogetherLifecycleCallbacks : Application.ActivityLifecycleCallbacks {

    private var startedActivities = 0

    override fun onActivityStarted(activity: Activity) {
        startedActivities++
        if (startedActivities == 1 && AppGraph.initialized) {
            AppGraph.listenTogether.onApplicationForegrounded()
        }
    }

    override fun onActivityStopped(activity: Activity) {
        startedActivities = (startedActivities - 1).coerceAtLeast(0)
        if (startedActivities == 0 && AppGraph.initialized) {
            AppGraph.listenTogether.onApplicationBackgrounded()
        }
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

    override fun onActivityResumed(activity: Activity) = Unit

    override fun onActivityPaused(activity: Activity) = Unit

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

    override fun onActivityDestroyed(activity: Activity) = Unit
}
