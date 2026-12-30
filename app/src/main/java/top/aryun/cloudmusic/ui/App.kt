package top.aryun.cloudmusic.ui

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.DrawerDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.annotation.StringRes
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import top.aryun.cloudmusic.ui.widgets.AlertDialog
import top.aryun.cloudmusic.ui.theme.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import top.aryun.cloudmusic.ui.widgets.OutlinedTextField
import top.aryun.cloudmusic.ui.widgets.Surface
import androidx.compose.material3.Text
import top.aryun.cloudmusic.ui.widgets.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.widget.Toast
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NamedNavArgument
import top.aryun.cloudmusic.ui.theme.PageLayer
import top.aryun.cloudmusic.ui.theme.miuixPageMotion
import top.aryun.cloudmusic.ui.theme.miuixTabEnter
import top.aryun.cloudmusic.ui.theme.miuixTabExit
import top.yukonga.miuix.kmp.basic.NavigationBar as MiNavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem as MiNavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationRail as MiNavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem as MiNavigationRailItem
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentColors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.cache.PageCacheHost
import top.aryun.cloudmusic.core.model.Source
import top.aryun.cloudmusic.core.net.NetworkSettings
import top.aryun.cloudmusic.core.net.NetworkStatus
import top.aryun.cloudmusic.listentogether.ListenTogetherInviteBus
import top.aryun.cloudmusic.player.PlaybackGate
import top.aryun.cloudmusic.player.PlayerController
import top.aryun.cloudmusic.ui.components.GlassTab
import top.aryun.cloudmusic.ui.components.LaunchSplashScreen
import top.aryun.cloudmusic.ui.components.LiquidGlassBottomBar
import top.aryun.cloudmusic.ui.components.MiniPlayer
import top.aryun.cloudmusic.ui.components.DockScroll
import top.aryun.cloudmusic.ui.components.PlayerDock
import top.aryun.cloudmusic.ui.components.PlayerSheet
import top.aryun.cloudmusic.ui.components.PlayerSheetState
import top.aryun.cloudmusic.ui.components.UpdatePromptHost
import top.aryun.cloudmusic.ui.components.formatDuration
import top.aryun.cloudmusic.ui.components.minutesLabel
import top.aryun.cloudmusic.ui.screen.AccountCenterScreen
import top.aryun.cloudmusic.ui.screen.AgreementViewerScreen
import top.aryun.cloudmusic.ui.screen.AlbumScreen
import top.aryun.cloudmusic.ui.screen.AnimeHomeScreen
import top.aryun.cloudmusic.ui.screen.AnimePlayerScreen
import top.aryun.cloudmusic.ui.screen.AnimeScheduleScreen
import top.aryun.cloudmusic.ui.screen.AudioEffectsScreen
import top.aryun.cloudmusic.ui.screen.ArtistScreen
import top.aryun.cloudmusic.ui.screen.BiliCommentScreen
import top.aryun.cloudmusic.ui.screen.BangumiDetailScreen
import top.aryun.cloudmusic.ui.screen.BiliRelationScreen
import top.aryun.cloudmusic.ui.screen.BiliUpScreen
import top.aryun.cloudmusic.ui.screen.BiliVideoScreen
import top.aryun.cloudmusic.ui.screen.CommentScreen
import top.aryun.cloudmusic.ui.screen.DailyScreen
import top.aryun.cloudmusic.ui.screen.DynamicsScreen
import top.aryun.cloudmusic.ui.screen.HomeScreen
import top.aryun.cloudmusic.ui.screen.ListenTogetherDebugScreen
import top.aryun.cloudmusic.ui.screen.ListenTogetherScreen
import top.aryun.cloudmusic.ui.screen.LiveRoomScreen
import top.aryun.cloudmusic.ui.screen.LoginScreen
import top.aryun.cloudmusic.ui.screen.PlaylistDetailScreen
import top.aryun.cloudmusic.ui.screen.LocalPlaylistScreen
import top.aryun.cloudmusic.ui.screen.LibraryScreen
import top.aryun.cloudmusic.ui.screen.KugouCloudScreen
import top.aryun.cloudmusic.ui.screen.MvCollectionScreen
import top.aryun.cloudmusic.ui.screen.PlayerScreen
import top.aryun.cloudmusic.ui.screen.UserAgreementScreen
import top.aryun.cloudmusic.ui.screen.SettingsScreen
import top.aryun.cloudmusic.ui.screen.openInBrowser
import top.aryun.cloudmusic.ui.screen.SourceLoginScreen
import top.aryun.cloudmusic.ui.screen.joinListenTogetherFromInvite
import top.aryun.cloudmusic.ui.theme.AppTheme
import kotlin.math.roundToInt

object Routes {
    const val HOME = "home"
    const val ANIME = "anime"
    const val SCHEDULE = "schedule"
    const val BANGUMI = "bangumi/{id}"
    fun bangumi(id: Int) = "bangumi/$id"
    const val ANIME_PLAY = "animePlay/{id}"
    fun animePlay(id: Int) = "animePlay/$id"
    const val LIBRARY = "library"
    const val DYNAMICS = "dynamics"
    const val PLAYER = "player"
    const val BROWSER = "browser"
    const val SETTINGS = "settings"
    const val SETTINGS_SECTION = "settings/{section}"
    fun settings(section: String) = "settings/$section"
    const val DAILY = "daily"
    const val KUGOU_CLOUD = "kugouCloud"
    const val MV_COLLECTION = "mvCollection"
    const val AUDIO_EFFECTS = "audioEffects"
    const val ACCOUNT_CENTER = "accountCenter"
    const val AGREEMENT = "agreement"
    const val WELCOME_PREVIEW = "welcomePreview"

    /** 一起听房间页与调试面板。 */
    const val LISTEN_TOGETHER = "listenTogether"
    const val LISTEN_TOGETHER_DEBUG = "listenTogetherDebug"

    /** 登录页：login/{method}，method 见下方常量。 */
    const val LOGIN = "login/{method}"
    fun login(method: String) = "login/$method"

    /** 统一的来源登录页：上方选手机号登录 / 网页登录。 */
    const val LOGIN_SOURCE = "loginSource/{source}"
    fun loginSource(source: Source) = "loginSource/${source.id}"

    /** B 站投稿的页内播放：biliVideo/{bvid}/{cid}/{name}，name 走 URL 编码。 */
    const val BILI_VIDEO = "biliVideo/{bvid}/{cid}/{name}"
    fun biliVideo(bvid: String, cid: String, name: String) =
        "biliVideo/$bvid/$cid/${Uri.encode(name)}"

    /** B 站 UP 主主页（应用内）：biliUp/{mid}。 */
    const val BILI_UP = "biliUp/{mid}"
    fun biliUp(mid: String) = "biliUp/$mid"

    /** B 站关注 / 粉丝列表：biliRelation/{mid}/{type}。 */
    const val BILI_RELATION = "biliRelation/{mid}/{type}"
    fun biliRelation(mid: Long, followers: Boolean) =
        "biliRelation/$mid/${if (followers) "followers" else "following"}"

    /** B 站直播间（应用内）：liveRoom/{roomId}。 */
    const val LIVE_ROOM = "liveRoom/{roomId}"
    fun liveRoom(roomId: Long) = "liveRoom/$roomId"

    /** B 站评论区：biliComments/{bvid}/{name}，name 走 URL 编码。 */
    const val BILI_COMMENTS = "biliComments/{bvid}/{name}"
    fun biliComments(bvid: String, name: String) =
        "biliComments/$bvid/${Uri.encode(name)}"

    const val LOGIN_NETEASE_WEB = "netease_web"
    const val LOGIN_NETEASE_CAPTCHA = "netease_captcha"
    const val LOGIN_NETEASE_QR = "netease_qr"
    const val LOGIN_KUGOU_QR = "kugou_qr"
    const val LOGIN_BILIBILI_QR = "bilibili_qr"
    const val LOGIN_YOUTUBE_WEB = "youtube_web"

    /** 歌单/收藏夹详情带源标识，各源的同一数字 id 不会互相串。 */
    const val PLAYLIST = "playlist/{source}/{id}"
    fun playlist(source: Source, id: String) = "playlist/${source.id}/${Uri.encode(id)}"

    const val LOCAL_PLAYLIST = "localPlaylist/{id}"
    fun localPlaylist(id: String) = "localPlaylist/${Uri.encode(id)}"

    const val ARTIST = "artist/{id}"
    fun artist(id: String) = "artist/$id"

    const val ALBUM = "album/{id}"
    fun album(id: String) = "album/$id"

    const val COMMENTS = "comments/{mixsongid}/{name}"
    fun comments(mixsongid: String, name: String) = "comments/$mixsongid/${name.encodeURLPath()}"
}

@Composable
private fun PageBackground(customBackgroundUri: String) {
    if (customBackgroundUri.isNotBlank()) {
        AsyncImage(
            model = customBackgroundUri,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.62f)),
        )
    }
}

private fun NavGraphBuilder.page(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable (NavBackStackEntry) -> Unit,
) {
    composable(route, arguments) { entry ->
        PageLayer {
            ArtworkPage(entry) {
                if (AppTheme.miuix) PageBackground(AppGraph.store.themeBackgroundUri)
                content(entry)
            }
        }
    }
}

private val topLevel = setOf(Routes.HOME, Routes.ANIME, Routes.DYNAMICS, Routes.LIBRARY)

private val topLevelOrder = listOf(Routes.HOME, Routes.ANIME, Routes.DYNAMICS, Routes.LIBRARY)

private fun tabShift(from: String?, to: String?): Int {
    val a = topLevelOrder.indexOf(from)
    val b = topLevelOrder.indexOf(to)
    return if (a >= 0 && b >= 0 && b < a) -1 else 1
}

/**
 * 顶层 tab（标准 Material 3 NavigationBar）。
 *
 * label 存资源 id 而不是字符串：这个列表是顶层 val、不在组合期，
 * 取文案要到使用处再 stringResource，才能跟着设置里选的语言走。
 */
private data class TopTab(
    val route: String,
    @StringRes val label: Int,
    val icon: ImageVector,
)

/** 顶层 tab：贴底 NavigationBar 与宽屏侧边 NavigationRail 共用同一批。 */
private val topLevelTabs = listOf(
    TopTab(Routes.HOME, R.string.app_tab_home, Icons.Rounded.Home),
    TopTab(Routes.ANIME, R.string.app_tab_anime, Icons.Rounded.Tv),
    TopTab(Routes.DYNAMICS, R.string.app_tab_dynamics, Icons.Rounded.DynamicFeed),
    TopTab(Routes.LIBRARY, R.string.app_tab_library, Icons.Rounded.History),
)

/** 宽屏阈值（Material medium 窗口下限）：达到即换侧边导航并给内容限宽。 */
private const val WIDE_SCREEN_MIN_DP = 600

/** 侧边导航栏宽度（dp）。 */
private const val RAIL_WIDTH_DP = 80

/** 平板 / 横屏下内容列的最大宽度（dp），超出部分两侧留白居中。 */
private const val MAX_CONTENT_WIDTH_DP = 640

private fun String.encodeURLPath(): String =
    java.net.URLEncoder.encode(this, "UTF-8").replace("+", "%20")


/** 系统 VPN（例如代理 App 建立的 VPN）是否正在承载默认网络。 */
@Composable
private fun rememberVpnActive(): Boolean {
    val context = LocalContext.current
    var active by remember { mutableStateOf(false) }
    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                active = networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
            }

            override fun onLost(network: Network) {
                active = false
            }
        }
        runCatching {
            active = cm?.getNetworkCapabilities(cm.activeNetwork)
                ?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            cm?.registerDefaultNetworkCallback(callback)
        }
        onDispose { runCatching { cm?.unregisterNetworkCallback(callback) } }
    }
    return active
}

/**
 * 应用根：
 *  - 手机默认使用液态玻璃底栏，可切换回标准 NavigationBar；
 *  - 迷你播放条停靠在底栏正上方。
 */
@Composable
fun App() {
    val nav: NavHostController = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // 冷启动恢复上次播放的队列与进度（暂停态，点播放才继续）
    LaunchedEffect(Unit) { PlayerController.restoreLastSession(context) }

    var showLaunch by rememberSaveable { mutableStateOf(AppGraph.store.launchAnimationEnabled) }

    // 首次启动的完整欢迎流程（含语言、屏幕、图标、协议，最后才开始使用）。
    var showWelcome by remember { mutableStateOf(!AppGraph.store.onboardingDone) }
    if (showWelcome) {
        if (showLaunch) {
            LaunchSplashScreen(onFinished = { showLaunch = false })
            return
        }
        WelcomeScreen(
            onDone = {
                AppGraph.store.agreementAccepted = true
                AppGraph.store.onboardingDone = true
                showWelcome = false
            },
        )
        return
    }

    // 老用户升级后如果还没同意协议，单独补一次协议确认（同意按钮同样有 10 秒倒计时）。
    var showAgreement by remember { mutableStateOf(!AppGraph.store.agreementAccepted) }
    if (showAgreement) {
        if (showLaunch) {
            LaunchSplashScreen(onFinished = { showLaunch = false })
            return
        }
        UserAgreementScreen(
            onAgree = {
                AppGraph.store.agreementAccepted = true
                showAgreement = false
            },
        )
        return
    }

    // 深链邀请：MainActivity 解析后在此弹确认框
    val pendingInvite by ListenTogetherInviteBus.pending.collectAsStateWithLifecycle()
    var inviteJoining by remember { mutableStateOf(false) }
    pendingInvite?.let { invite ->
        AlertDialog(
            onDismissRequest = { ListenTogetherInviteBus.consume() },
            title = { Text(stringResource(R.string.app_invite_title)) },
            text = {
                val inviter = invite.inviterNickname?.takeIf { it.isNotBlank() }
                    ?: stringResource(R.string.app_invite_friend)
                Text(stringResource(R.string.app_invite_text, inviter, invite.roomId))
            },
            confirmButton = {
                TextButton(
                    enabled = !inviteJoining,
                    onClick = {
                        inviteJoining = true
                        scope.launch {
                            val message = runCatching {
                                joinListenTogetherFromInvite(
                                    manager = AppGraph.listenTogether,
                                    prefs = AppGraph.listenTogetherPrefs,
                                    invite = invite,
                                )
                            }.getOrElse { it.message ?: context.getString(R.string.app_invite_join_fail) }
                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                            inviteJoining = false
                            ListenTogetherInviteBus.consume()
                            nav.navigate(Routes.LISTEN_TOGETHER)
                        }
                    },
                ) {
                    Text(
                        if (inviteJoining) stringResource(R.string.app_invite_joining)
                        else stringResource(R.string.app_invite_join),
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { ListenTogetherInviteBus.consume() }) {
                    Text(stringResource(R.string.app_invite_ignore))
                }
            },
        )
    }

    // 长时长播放确认：第一问「确定播放吗」，第二问一道数学题，两问都过了才开播
    val durWarn by PlaybackGate.pending.collectAsStateWithLifecycle()
    var durMath by remember { mutableStateOf(false) }
    var durAnswer by remember { mutableStateOf("") }
    var durWrong by remember { mutableStateOf(false) }
    // 换一个请求（或请求被取消）就回到第一问，别把上一题的答案带到下一首
    LaunchedEffect(durWarn) {
        durMath = false
        durAnswer = ""
        durWrong = false
    }
    durWarn?.let { request ->
        if (!durMath) {
            AlertDialog(
                onDismissRequest = { PlaybackGate.cancel() },
                title = { Text(stringResource(R.string.app_durwarn_title)) },
                text = {
                    Text(
                        stringResource(
                            R.string.app_durwarn_text,
                            request.song.name,
                            formatDuration(request.durationMs),
                            minutesLabel((request.limitMs / 60_000L).toInt()),
                        ),
                    )
                },
                confirmButton = {
                    TextButton(onClick = { durMath = true }) {
                        Text(stringResource(R.string.app_durwarn_ok))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { PlaybackGate.cancel() }) {
                        Text(stringResource(R.string.app_durwarn_cancel))
                    }
                },
            )
        } else {
            AlertDialog(
                onDismissRequest = { PlaybackGate.cancel() },
                title = { Text(stringResource(R.string.app_durmath_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            stringResource(
                                R.string.app_durmath_prompt,
                                "${request.left} ${request.op} ${request.right}",
                            ),
                        )
                        OutlinedTextField(
                            value = durAnswer,
                            onValueChange = {
                                durAnswer = it.filter(Char::isDigit).take(6)
                                durWrong = false
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = durWrong,
                            supportingText = if (durWrong) {
                                { Text(stringResource(R.string.app_durmath_wrong)) }
                            } else {
                                null
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            if (durAnswer.trim().toIntOrNull() == request.answer) {
                                PlaybackGate.proceed()
                            } else {
                                durWrong = true
                            }
                        },
                    ) { Text(stringResource(R.string.app_durmath_ok)) }
                },
                dismissButton = {
                    TextButton(onClick = { PlaybackGate.cancel() }) {
                        Text(stringResource(R.string.app_durmath_cancel))
                    }
                },
            )
        }
    }

    // 底栏净化：隐藏首页 / 番剧 / 动态；设置变化时底部导航立即重排。
    val navRevision by AppGraph.store.navSettingsRevision.collectAsStateWithLifecycle()
    // 液态玻璃底栏开关（设置 → 主题 → 底栏样式）：改设置会自增 navRevision，这里跟着重排
    val glassNavBar = remember(navRevision) { AppGraph.store.liquidGlassBottomBar }
    fun isTopTabHidden(tabRoute: String): Boolean = when (tabRoute) {
        Routes.HOME -> AppGraph.store.hideNavHome
        Routes.ANIME -> AppGraph.store.hideNavAnime
        Routes.DYNAMICS -> AppGraph.store.hideNavDynamic
        Routes.LIBRARY -> AppGraph.store.hideNavLibrary
        else -> false
    }
    val visibleTopTabs = remember(navRevision) { topLevelTabs.filterNot { isTopTabHidden(it.route) } }
    val startDestination = remember {
        topLevelTabs.firstOrNull { !isTopTabHidden(it.route) }?.route ?: Routes.HOME
    }

    val backStackEntry by nav.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val showBar = route in topLevel

    // 网络代理 / 系统 VPN 提醒：可在设置 → 净化里关闭提示。
    val networkRev by NetworkSettings.revision.collectAsStateWithLifecycle()
    val proxyEnabled = remember(networkRev) { NetworkSettings.proxyEnabled }
    val vpnActive = rememberVpnActive()
    val proxyPromptRev by AppGraph.store.proxyPromptRevision.collectAsStateWithLifecycle()
    var proxyPromptAck by remember { mutableStateOf(false) }
    var showProxyPrompt by remember { mutableStateOf(false) }
    LaunchedEffect(proxyEnabled || vpnActive, proxyPromptRev) {
        val active = proxyEnabled || vpnActive
        if (!active) {
            proxyPromptAck = false
            showProxyPrompt = false
        } else if (AppGraph.store.proxyPromptEnabled && !proxyPromptAck) {
            showProxyPrompt = true
        } else if (!AppGraph.store.proxyPromptEnabled) {
            showProxyPrompt = false
        }
    }
    if (showProxyPrompt) {
        AlertDialog(
            onDismissRequest = {
                showProxyPrompt = false
                proxyPromptAck = true
            },
            title = { Text(stringResource(R.string.proxy_prompt_title)) },
            text = { Text(stringResource(R.string.proxy_prompt_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showProxyPrompt = false
                    proxyPromptAck = true
                }) { Text(stringResource(R.string.proxy_prompt_continue)) }
            },
            dismissButton = {
                if (proxyEnabled) {
                    TextButton(onClick = {
                        NetworkSettings.proxyEnabled = false
                        showProxyPrompt = false
                        proxyPromptAck = false
                    }) { Text(stringResource(R.string.proxy_prompt_disable)) }
                }
            },
        )
    }
    fun selectTab(tab: TopTab) {
        if (route != tab.route) nav.navigate(tab.route) {
            popUpTo(nav.graph.startDestinationId)
            launchSingleTop = true
        }
    }

    // 平板 / 横屏：宽度达到 600dp 即视为宽屏 —— 导航挪到左侧，内容限宽居中，避免大屏被拉伸
    // 宽度取自真实窗口测量（rememberWindowWidthDp）而非 Configuration：语言重包可能把
    // 尺寸配置冻在启动那一刻，平板旋转后就再也读不到新宽度，宽屏样式会整个丢掉。
    // 界面放大后一块屏幕能装下的 dp 更少，因此按缩放后的逻辑宽度判断，宽窄形态才符合实际观感
    val screenWidthDp = (rememberWindowWidthDp() / AppTheme.uiScale).roundToInt()
    val isWide = screenWidthDp >= WIDE_SCREEN_MIN_DP
    val railVisible = isWide && showBar
    val playerSheet = remember(backStackEntry) { PlayerSheetState(backStackEntry?.savedStateHandle) }
    val hasSong by remember {
        PlayerController.state.map { it.current != null }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = PlayerController.state.value.current != null)
    val selectedTab = if (hasSong && !isWide) visibleTopTabs.firstOrNull { it.route == route } else null
    val threshold = with(LocalDensity.current) { 16.dp.toPx() }
    val dockScroll = remember(backStackEntry, selectedTab, threshold) { DockScroll(threshold) }
    val behindPlayer = if (playerSheet.visible) Modifier.clearAndSetSemantics { } else Modifier
    val miuix = AppTheme.miuix
    val tabDirection = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    val push = miuixPageMotion(false)
    val pop = miuixPageMotion(true)
    val useGlass = !miuix && glassNavBar && showBar && !isWide
    // 保持采样层身份稳定，换肤时只重绘层内的底色，避免丢失已有的布局坐标。
    val glassBackdrop = if (useGlass && android.os.Build.VERSION.SDK_INT >= 31) {
        rememberLayerBackdrop()
    } else null
    // 宽屏内容列的可用宽度（扣掉侧边导航栏），据此算左右留白；
    // 手机上 maxWidth < 640 → 留白恒为 0，布局与原先完全一致。
    // 全屏页（B 站投稿播放 / 直播间）不吃这套限宽，否则平板上画面两侧会露出底色。
    val fullScreen = route == Routes.BILI_VIDEO || route == Routes.LIVE_ROOM || route == Routes.ANIME_PLAY
    val contentWidthDp = screenWidthDp - if (railVisible) RAIL_WIDTH_DP else 0
    val sidePadDp = if (fullScreen) {
        0
    } else {
        ((contentWidthDp - MAX_CONTENT_WIDTH_DP) / 2).coerceAtLeast(0)
    }
    // 侧栏是盖在 NavHost 上面的，起点要额外让开它，内容才在可视区里真正居中
    val startPadDp = sidePadDp + if (railVisible) RAIL_WIDTH_DP else 0

    // 播放页在宽屏上要排成「左封面 + 进度 / 右歌词」两栏，B 站投稿的页内播放页与
    // 直播间要铺满画面；640dp 的内容限宽会把它们挤得过窄、四周留黑边，因此这几屏
    // 不吃限宽，用满整屏宽度（其它页面保持两侧留白居中）
    val playerFullBleed = isWide &&
        (route == Routes.PLAYER || route == Routes.BILI_VIDEO || route == Routes.LIVE_ROOM)
    val navStartPadDp = if (playerFullBleed) 0f else startPadDp.toFloat()
    val navEndPadDp = if (playerFullBleed) 0f else sidePadDp.toFloat()

    // 根容器显式铺底色并给出 onBackground 内容色：很多页面只用默认 Text 颜色，
    // 没有 Surface 时 LocalContentColor 会一直停在黑色，深色模式下文字不会变浅。
    val customBackgroundUri = AppGraph.store.themeBackgroundUri
    androidx.compose.material3.Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        MainDrawer(nav, route, visibleTopTabs, isWide, playerSheet.visible) {
            // 内容层：液态玻璃底栏开启时录进 glassBackdrop 供 drawBackdrop 采样；
            // 关闭时不挂 layerBackdrop，免得白白多一层离屏录制
            Box(
                Modifier
                    .fillMaxSize()
                    .then(behindPlayer)
                    .then(if (selectedTab != null) Modifier.nestedScroll(dockScroll) else Modifier)
                    .then(if (glassBackdrop != null) Modifier.layerBackdrop(glassBackdrop) else Modifier)
                    .background(MaterialTheme.colorScheme.background),
            ) {
                if (!miuix) PageBackground(customBackgroundUri)
                NavHost(
                    navController = nav,
                    startDestination = startDestination,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = navStartPadDp.dp, end = navEndPadDp.dp),
                    enterTransition = {
                        val from = initialState.destination.route
                        val to = targetState.destination.route
                        if (miuix) {
                            if (from in topLevel && to in topLevel) miuixTabEnter(tabShift(from, to) * tabDirection)
                            else push.targetContentEnter
                        } else if (from in topLevel && to in topLevel) {
                            fadeIn(tween(180))
                        } else {
                            fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 12 }
                        }
                    },
                    exitTransition = {
                        val from = initialState.destination.route
                        val to = targetState.destination.route
                        if (miuix) {
                            if (from in topLevel && to in topLevel) miuixTabExit(tabShift(from, to) * tabDirection)
                            else push.initialContentExit
                        } else if (from in topLevel && to in topLevel) {
                            fadeOut(tween(160))
                        } else {
                            fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { -it / 16 }
                        }
                    },
                    popEnterTransition = {
                        val from = initialState.destination.route
                        val to = targetState.destination.route
                        if (miuix) {
                            if (from in topLevel && to in topLevel) miuixTabEnter(tabShift(from, to) * tabDirection)
                            else pop.targetContentEnter
                        } else {
                            fadeIn(tween(220)) + slideInHorizontally(tween(260)) { -it / 12 }
                        }
                    },
                    popExitTransition = {
                        val from = initialState.destination.route
                        val to = targetState.destination.route
                        if (miuix) {
                            if (from in topLevel && to in topLevel) miuixTabExit(tabShift(from, to) * tabDirection)
                            else pop.initialContentExit
                        } else {
                            fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { it / 16 }
                        }
                    },
                ) {
                    page(Routes.HOME) { PageCacheHost("home") { HomeScreen(nav) } }
                    page(Routes.ANIME) { PageCacheHost("anime") { AnimeHomeScreen(nav) } }
                    page(Routes.SCHEDULE) { PageCacheHost("schedule") { AnimeScheduleScreen(nav) } }
                    page(Routes.DYNAMICS) { PageCacheHost("dynamics") { DynamicsScreen(nav) } }
                    page(Routes.LIBRARY) { PageCacheHost("library") { LibraryScreen(nav) } }
                    page(Routes.KUGOU_CLOUD) { PageCacheHost("kugouCloud") { KugouCloudScreen(nav) } }
                    page(Routes.MV_COLLECTION) { PageCacheHost("mvCollection") { MvCollectionScreen(nav) } }
                    page(Routes.AUDIO_EFFECTS) { AudioEffectsScreen(nav) }
                    page(Routes.ACCOUNT_CENTER) { AccountCenterScreen(nav) }

                    page(Routes.DAILY) { PageCacheHost("daily") { DailyScreen(nav) } }
                    page(Routes.PLAYLIST) { entry ->
                        val id = entry.arguments?.getString("id").orEmpty()
                        val source = Source.fromId(entry.arguments?.getString("source").orEmpty())
                        PageCacheHost("playlist/${source.id}/$id") {
                            PlaylistDetailScreen(nav, id = id, source = source)
                        }
                    }
                    page(Routes.LOCAL_PLAYLIST) { entry ->
                        val id = entry.arguments?.getString("id").orEmpty()
                        PageCacheHost("localPlaylist/$id") {
                            LocalPlaylistScreen(nav, id = id)
                        }
                    }
                    page(Routes.ARTIST) { entry ->
                        val id = entry.arguments?.getString("id").orEmpty()
                        PageCacheHost("artist/$id") { ArtistScreen(nav, id) }
                    }
                    page(Routes.ALBUM) { entry ->
                        val id = entry.arguments?.getString("id").orEmpty()
                        PageCacheHost("album/$id") { AlbumScreen(nav, id) }
                    }
                    page(Routes.COMMENTS) { entry ->
                        val mixsongid = entry.arguments?.getString("mixsongid").orEmpty()
                        val name = entry.arguments?.getString("name").orEmpty()
                        PageCacheHost("comments/$mixsongid") {
                            CommentScreen(nav, mixsongid = mixsongid, name = name)
                        }
                    }
                    page(Routes.PLAYER) { PlayerScreen(nav) }
                    page(
                        route = Routes.LIVE_ROOM,
                        arguments = listOf(navArgument("roomId") { type = NavType.LongType }),
                    ) { entry ->
                        LiveRoomScreen(
                            roomId = entry.arguments?.getLong("roomId") ?: 0L,
                            onBack = { nav.popBackStack() },
                        )
                    }
                    page(
                        route = Routes.BILI_VIDEO,
                        arguments = listOf(
                            navArgument("bvid") { type = NavType.StringType },
                            navArgument("cid") {
                                type = NavType.StringType
                                defaultValue = ""
                            },
                            navArgument("name") {
                                type = NavType.StringType
                                defaultValue = ""
                            },
                        ),
                    ) { entry ->
                        BiliVideoScreen(
                            bvid = entry.arguments?.getString("bvid").orEmpty(),
                            cid = entry.arguments?.getString("cid").orEmpty(),
                            name = entry.arguments?.getString("name").orEmpty(),
                            nav = nav,
                            onBack = { nav.popBackStack() },
                        )
                    }
                    page(
                        route = Routes.BILI_COMMENTS,
                        arguments = listOf(
                            navArgument("bvid") { type = NavType.StringType },
                            navArgument("name") {
                                type = NavType.StringType
                                defaultValue = ""
                            },
                        ),
                    ) { entry ->
                        val bvid = entry.arguments?.getString("bvid").orEmpty()
                        val name = entry.arguments?.getString("name").orEmpty()
                        PageCacheHost("biliComments/$bvid") {
                            BiliCommentScreen(nav = nav, bvid = bvid, name = name)
                        }
                    }
                    page(
                        route = Routes.BILI_UP,
                        arguments = listOf(navArgument("mid") { type = NavType.StringType }),
                    ) { entry ->
                        BiliUpScreen(
                            nav = nav,
                            mid = entry.arguments?.getString("mid").orEmpty(),
                        )
                    }
                    page(
                        route = Routes.BILI_RELATION,
                        arguments = listOf(
                            navArgument("mid") { type = NavType.LongType },
                            navArgument("type") { type = NavType.StringType },
                        ),
                    ) { entry ->
                        val mid = entry.arguments?.getLong("mid") ?: 0L
                        val followers = entry.arguments?.getString("type") == "followers"
                        PageCacheHost("biliRelation/$mid/$followers") {
                            BiliRelationScreen(nav = nav, mid = mid, followers = followers)
                        }
                    }
                    page(
                        route = Routes.LOGIN,
                        arguments = listOf(navArgument("method") { defaultValue = Routes.LOGIN_NETEASE_WEB }),
                    ) { entry ->
                        LoginScreen(
                            nav,
                            method = entry.arguments?.getString("method") ?: Routes.LOGIN_NETEASE_WEB,
                        )
                    }
                    page(
                        route = Routes.LOGIN_SOURCE,
                        arguments = listOf(navArgument("source") { type = NavType.StringType }),
                    ) { entry ->
                        SourceLoginScreen(
                            nav,
                            source = Source.fromId(entry.arguments?.getString("source").orEmpty()),
                        )
                    }
                    page(
                        route = Routes.BANGUMI,
                        arguments = listOf(navArgument("id") { type = NavType.IntType }),
                    ) { entry ->
                        val id = entry.arguments?.getInt("id") ?: 0
                        PageCacheHost("bangumi/$id") { BangumiDetailScreen(nav = nav, id = id) }
                    }
                    page(
                        route = Routes.ANIME_PLAY,
                        arguments = listOf(navArgument("id") { type = NavType.IntType }),
                    ) { entry ->
                        AnimePlayerScreen(
                            nav = nav,
                            subjectId = entry.arguments?.getInt("id") ?: 0,
                        )
                    }
                    page(Routes.SETTINGS) { SettingsScreen(nav) }
                    page(Routes.SETTINGS_SECTION) { entry ->
                        SettingsScreen(nav, initialSection = entry.arguments?.getString("section"))
                    }
                    page(Routes.AGREEMENT) {
                        AgreementViewerScreen(onBack = { nav.popBackStack() })
                    }
                    page(Routes.WELCOME_PREVIEW) {
                        WelcomeScreen(preview = true, onDone = { nav.popBackStack() })
                    }
                    page(Routes.LISTEN_TOGETHER) { ListenTogetherScreen(nav) }
                    page(Routes.LISTEN_TOGETHER_DEBUG) {
                        ListenTogetherDebugScreen(onBack = { nav.popBackStack() })
                    }
                }

                // 宽屏：侧边导航栏盖在左侧（NavHost 已按 railVisible 让出左边距）
                if (railVisible) {
                    if (miuix) {
                        MiNavigationRail(Modifier.align(Alignment.CenterStart).fillMaxHeight(), minWidth = RAIL_WIDTH_DP.dp) {
                            visibleTopTabs.forEach { tab ->
                                MiNavigationRailItem(route == tab.route, { selectTab(tab) }, tab.icon, stringResource(tab.label))
                            }
                        }
                    } else NavigationRail(Modifier.align(Alignment.CenterStart).fillMaxHeight()) {
                        Spacer(Modifier.height(8.dp))
                        visibleTopTabs.forEach { tab ->
                            NavigationRailItem(
                                selected = route == tab.route,
                                onClick = {
                                    nav.navigate(tab.route) {
                                        popUpTo(nav.graph.startDestinationId) { inclusive = false }
                                        launchSingleTop = true
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = stringResource(tab.label)) },
                                label = { Text(stringResource(tab.label)) },
                            )
                        }
                    }
                }
            }

            // 迷你播放条和导航都放在采样层之外。
            val showMini = route != null &&
                route != Routes.PLAYER &&
                route != Routes.LOGIN &&
                route != Routes.BILI_VIDEO &&
                route != Routes.ANIME_PLAY &&
                route != Routes.LIVE_ROOM &&
                route != Routes.LISTEN_TOGETHER &&
                route != Routes.LISTEN_TOGETHER_DEBUG &&
                !route.startsWith("comments") &&
                !route.startsWith("biliComments")
            if (showBar || showMini) {
                PlayerDock(
                    scroll = dockScroll,
                    tab = selectedTab?.let { GlassTab(it.icon, stringResource(it.label)) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .then(behindPlayer)
                        // 宽屏时让开侧边导航栏，迷你播放条不被导航栏压住
                        .padding(start = if (railVisible) RAIL_WIDTH_DP.dp else 0.dp),
                    mini = {
                        if (showMini) {
                            if (NetworkStatus.offline) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        stringResource(R.string.app_offline),
                                        Modifier.padding(vertical = 6.dp),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                            MiniPlayer(
                                sheet = playerSheet,
                                onExpand = {
                                    if (isWide) nav.navigate(Routes.PLAYER) else playerSheet.settle(true)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (showBar && !isWide) Modifier else Modifier.navigationBarsPadding()),
                            )
                        }
                    },
                ) {
                    // 宽屏由左侧导航栏负责顶层切换，底栏只在手机形态下出现
                    if (showBar && !isWide) {
                        if (miuix) {
                            MiNavigationBar {
                                visibleTopTabs.forEach { tab ->
                                    MiNavigationBarItem(route == tab.route, { selectTab(tab) }, tab.icon, stringResource(tab.label))
                                }
                            }
                        } else if (useGlass) {
                            // 液态玻璃底栏：悬浮胶囊，采样 glassBackdrop 里的页面内容
                            LiquidGlassBottomBar(
                                backdrop = glassBackdrop,
                                tabs = visibleTopTabs.map { GlassTab(it.icon, stringResource(it.label)) },
                                selectedIndex = visibleTopTabs.indexOfFirst { it.route == route }.coerceAtLeast(0),
                                onSelect = { index ->
                                    visibleTopTabs.getOrNull(index)?.let { tab ->
                                        nav.navigate(tab.route) {
                                            popUpTo(nav.graph.startDestinationId) { inclusive = false }
                                            launchSingleTop = true
                                        }
                                    }
                                },
                            )
                        } else {
                            NavigationBar(Modifier.fillMaxWidth()) {
                                visibleTopTabs.forEach { tab ->
                                    NavigationBarItem(
                                        selected = route == tab.route,
                                        onClick = {
                                            nav.navigate(tab.route) {
                                                popUpTo(nav.graph.startDestinationId) { inclusive = false }
                                                launchSingleTop = true
                                            }
                                        },
                                        icon = { Icon(tab.icon, contentDescription = stringResource(tab.label)) },
                                        label = { Text(stringResource(tab.label)) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showMini) PlayerSheet(nav, playerSheet)
            UpdatePromptHost()
            if (showLaunch) {
                LaunchSplashScreen(onFinished = { showLaunch = false })
            }
        }
    }
}

internal val LocalOpenDrawer = staticCompositionLocalOf<() -> Unit> { error("Missing main drawer") }
internal val LocalWideLayout = staticCompositionLocalOf { false }

private val shortcuts = listOf(
    TopTab(Routes.ACCOUNT_CENTER, R.string.set_sec_accounts_title, Icons.Rounded.AccountCircle),
    TopTab(Routes.SCHEDULE, R.string.bangumi_schedule_title, Icons.Rounded.CalendarMonth),
    TopTab(Routes.MV_COLLECTION, R.string.my_mv_title, Icons.Rounded.VideoLibrary),
    TopTab(Routes.LISTEN_TOGETHER, R.string.pl_listen_together, Icons.Rounded.Groups),
    TopTab(Routes.AUDIO_EFFECTS, R.string.set_audio_effects_title, Icons.Rounded.Equalizer),
    TopTab(Routes.BROWSER, R.string.browser_title, Icons.Rounded.Language),
    TopTab(Routes.SETTINGS, R.string.app_tab_settings, Icons.Rounded.Settings),
)

@Composable
private fun MainDrawer(
    nav: NavHostController,
    route: String?,
    tabs: List<TopTab>,
    wide: Boolean,
    playerVisible: Boolean,
    content: @Composable BoxScope.() -> Unit,
) {
    val context = LocalContext.current
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val open: () -> Unit = remember(drawer, scope) { { scope.launch { drawer.open() } } }
    ModalNavigationDrawer(
        drawerState = drawer,
        gesturesEnabled = !playerVisible && (route in topLevel || drawer.isOpen),
        drawerContent = {
            val m = MiuixTheme.colorScheme
            ModalDrawerSheet(
                drawerState = drawer,
                drawerShape = if (AppTheme.miuix) RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp) else DrawerDefaults.shape,
                drawerContainerColor = if (AppTheme.miuix) m.surfaceContainer else DrawerDefaults.containerColor,
                drawerContentColor = if (AppTheme.miuix) m.onSurface else contentColorFor(DrawerDefaults.containerColor),
            ) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 12.dp)) {
                    Text(
                        stringResource(R.string.app_name),
                        Modifier.padding(horizontal = 28.dp, vertical = 20.dp),
                        style = if (AppTheme.miuix) MiuixTheme.textStyles.title1 else MaterialTheme.typography.headlineSmall,
                        color = if (AppTheme.miuix) m.onBackground else MaterialTheme.colorScheme.primary,
                    )
                    (tabs + shortcuts).forEach { item ->
                        if (item == shortcuts.first() || item.route == Routes.SETTINGS) {
                            HorizontalDivider(
                                Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                                color = if (AppTheme.miuix) m.dividerLine else MaterialTheme.colorScheme.outlineVariant,
                            )
                        }
                        val selected = route == item.route ||
                            (item.route == Routes.SETTINGS && route == Routes.SETTINGS_SECTION)
                        val navigate: () -> Unit = {
                            scope.launch {
                                drawer.close()
                                if (item.route == Routes.BROWSER) {
                                    openInBrowser(context)
                                } else if (route != item.route) {
                                    nav.navigate(item.route) {
                                        if (item in tabs) popUpTo(nav.graph.startDestinationId)
                                        launchSingleTop = true
                                    }
                                }
                            }
                        }
                        if (AppTheme.miuix) {
                            BasicComponent(
                                modifier = Modifier.padding(horizontal = 12.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) m.secondaryContainer else Color.Transparent),
                                title = stringResource(item.label),
                                titleColor = BasicComponentColors(
                                    color = if (selected) m.primary else m.onSurface,
                                    disabledColor = m.disabledOnSurface,
                                ),
                                startAction = {
                                    Icon(item.icon, null, tint = if (selected) m.primary else m.onSurface)
                                },
                                onClick = navigate,
                            )
                        } else NavigationDrawerItem(
                            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(stringResource(item.label)) },
                            selected = selected,
                            onClick = navigate,
                        )
                    }
                }
            }
        },
    ) {
        CompositionLocalProvider(LocalOpenDrawer provides open, LocalWideLayout provides wide) {
            ArtworkHost(nav) {
                Box(Modifier.fillMaxSize(), content = content)
            }
        }
    }
}
