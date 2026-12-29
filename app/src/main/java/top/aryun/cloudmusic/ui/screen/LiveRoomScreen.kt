package top.aryun.cloudmusic.ui.screen

import android.app.PictureInPictureParams
import android.content.pm.ActivityInfo
import android.os.Build
import android.util.Rational
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ButtonDefaults
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import top.aryun.cloudmusic.ui.widgets.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import coil3.compose.AsyncImage
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.net.BiliApi
import top.aryun.cloudmusic.core.net.BiliLiveBlockInfo
import top.aryun.cloudmusic.core.net.BiliLiveBlockedUser
import top.aryun.cloudmusic.core.net.BiliLiveDanmaku
import top.aryun.cloudmusic.core.net.BiliLiveDmInfo
import top.aryun.cloudmusic.core.net.BiliLiveEmote
import top.aryun.cloudmusic.core.net.BiliLiveEmotePackage
import top.aryun.cloudmusic.core.net.BiliLiveMedalState
import top.aryun.cloudmusic.core.net.BiliLiveMsg
import top.aryun.cloudmusic.core.net.BiliLiveMsgKind
import top.aryun.cloudmusic.core.net.BiliLivePlayInfo
import top.aryun.cloudmusic.core.net.BiliLiveRoom
import top.aryun.cloudmusic.core.net.BiliLiveRoomEvent
import top.aryun.cloudmusic.core.net.BiliLiveRoute
import top.aryun.cloudmusic.core.net.BiliSuperChat
import top.aryun.cloudmusic.player.PlaybackService
import top.aryun.cloudmusic.player.PlayerController
import top.aryun.cloudmusic.ui.components.ManualRefreshIndicator
import top.aryun.cloudmusic.ui.components.PageLoader
import top.aryun.cloudmusic.ui.theme.AppTheme
import top.aryun.cloudmusic.ui.theme.sharedColors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.aryun.cloudmusic.util.PictureInPictureState
import top.aryun.cloudmusic.util.applyScreenOrientation
import kotlin.math.min

private val liveColors = darkColorScheme()

@Composable
private fun LiveRoomTheme(content: @Composable () -> Unit) {
    if (AppTheme.miuix) {
        val palette = remember { top.yukonga.miuix.kmp.theme.darkColorScheme() }
        MaterialTheme(colorScheme = remember { palette.sharedColors(true) }) {
            MiuixTheme(colors = palette) {
                androidx.compose.runtime.CompositionLocalProvider(
                    top.yukonga.miuix.kmp.theme.LocalContentColor provides palette.onSurface,
                    content = content,
                )
            }
        }
    } else MaterialTheme(colorScheme = liveColors, content = content)
}

/**
 * 直播间主页面。播放、弹幕与所有面板都围绕 PiliPlus 的直播间能力组织：
 * H5 房间信息、HLS/FLV 线路、清晰度、全屏、聊天/SuperChat、点赞、
 * 粉丝牌、屏蔽规则、贡献榜、弹幕设置与定时关闭。
 */
@Composable
fun LiveRoomScreen(roomId: Long, onBack: () -> Unit) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val config = LocalConfiguration.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var info by remember { mutableStateOf<BiliLiveRoom?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var roomReady by remember { mutableStateOf(false) }
    var playInfo by remember { mutableStateOf<BiliLivePlayInfo?>(null) }
    var selectedRoute by remember { mutableStateOf<BiliLiveRoute?>(null) }
    var requestedQn by remember { mutableIntStateOf(10000) }
    var liveEnded by remember { mutableStateOf(false) }
    var playError by remember { mutableStateOf<String?>(null) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var buffering by remember { mutableStateOf(false) }
    var playerPlaying by remember { mutableStateOf(false) }
    var retryTick by remember { mutableIntStateOf(0) }
    var playRetryTick by remember { mutableIntStateOf(0) }

    var following by remember { mutableStateOf<Boolean?>(null) }
    var followBusy by remember { mutableStateOf(false) }

    var dmInfo by remember { mutableStateOf<BiliLiveDmInfo?>(null) }
    val messages = remember { mutableStateListOf<BiliLiveMsg>() }
    val floatingMessages = remember { mutableStateListOf<BiliLiveMsg>() }
    val superChats = remember { mutableStateListOf<BiliSuperChat>() }
    var chatRevision by remember { mutableIntStateOf(0) }

    var blockInfo by remember { mutableStateOf(BiliLiveBlockInfo()) }
    var blockBusy by remember { mutableStateOf(false) }
    var medalState by remember { mutableStateOf(BiliLiveMedalState()) }
    var emotePackages by remember { mutableStateOf<List<BiliLiveEmotePackage>>(emptyList()) }

    var chatTab by remember { mutableStateOf(LiveChatPage.CHAT) }
    var draft by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<BiliLiveMsg?>(null) }
    var sending by remember { mutableStateOf(false) }
    var showSendPanel by remember { mutableStateOf(false) }
    var showSendEmoji by remember { mutableStateOf(false) }

    var fullScreen by remember { mutableStateOf(false) }
    var aspectMode by remember { mutableIntStateOf(LIVE_ASPECT_FIT) }
    var danmakuSettings by remember {
        mutableStateOf(
            LiveDanmakuSettings(
                enabled = AppGraph.store.liveDanmakuEnabled,
                opacity = AppGraph.store.liveDanmakuOpacity,
                fontScale = AppGraph.store.liveDanmakuFontScale,
                showArea = AppGraph.store.liveDanmakuShowArea,
                speed = AppGraph.store.liveDanmakuSpeed,
                blockColorful = AppGraph.store.liveBlockColorful,
                blockScroll = AppGraph.store.liveBlockScroll,
                blockTop = AppGraph.store.liveBlockTop,
                blockBottom = AppGraph.store.liveBlockBottom,
            ),
        )
    }
    var backgroundPlay by remember { mutableStateOf(AppGraph.store.liveBackgroundPlay) }
    var onlyAudio by remember { mutableStateOf(AppGraph.store.liveOnlyAudio) }
    var sleepUntilMs by remember { mutableLongStateOf(0L) }
    var nowSec by remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }

    var likeTapCount by remember { mutableIntStateOf(0) }
    var likeJob by remember { mutableStateOf<Job?>(null) }

    var showQuality by remember { mutableStateOf(false) }
    var showRoutes by remember { mutableStateOf(false) }
    var showAspect by remember { mutableStateOf(false) }
    var showBlock by remember { mutableStateOf(false) }
    var showDanmakuSettings by remember { mutableStateOf(false) }
    var showMedal by remember { mutableStateOf(false) }
    var showRank by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }
    var showPlayInfo by remember { mutableStateOf(false) }
    var reportTarget by remember { mutableStateOf<LiveReportTarget?>(null) }
    var fullScreenSc by remember { mutableStateOf<BiliSuperChat?>(null) }
    val inPip = PictureInPictureState.isInPip

    val player = remember { ExoPlayer.Builder(context).build() }
    DisposableEffect(player) { onDispose { player.release() } }

    val isPortraitScreen = config.screenHeightDp >= config.screenWidthDp
    val isLandscape = !isPortraitScreen
    val verticalLive = playInfo?.isPortrait == true
    val chatOverlayHeight = (config.screenHeightDp * 0.32f).dp

    val visibleMessages by remember {
        derivedStateOf {
            messages.filter { message ->
                when (message.kind) {
                    BiliLiveMsgKind.SUPER_CHAT -> true
                    else -> {
                        val blockedUser = blockInfo.users.any { it.uid == message.uid }
                        val blockedKeyword = blockInfo.keywords.any { keyword ->
                            keyword.isNotBlank() && message.text.contains(keyword, ignoreCase = true)
                        }
                        !blockedUser && !blockedKeyword
                    }
                }
            }
        }
    }
    val allowFloating = danmakuSettings.enabled &&
        !(verticalLive && isPortraitScreen && !fullScreen)
    val visibleFloating by remember(
        allowFloating,
        danmakuSettings.blockColorful,
        danmakuSettings.blockScroll,
        danmakuSettings.blockTop,
        danmakuSettings.blockBottom,
    ) {
        derivedStateOf {
            if (!allowFloating) {
                emptyList()
            } else {
                floatingMessages.filter { message ->
                    if (message.kind != BiliLiveMsgKind.CHAT || message.text.isBlank()) {
                        false
                    } else {
                        val blockedUser = blockInfo.users.any { it.uid == message.uid }
                        val blockedKeyword = blockInfo.keywords.any { keyword ->
                            keyword.isNotBlank() && message.text.contains(keyword, ignoreCase = true)
                        }
                        val blockedColor = danmakuSettings.blockColorful &&
                            (message.color and 0xFFFFFF) != 0xFFFFFF
                        val blockedType = when (message.mode) {
                            1 -> danmakuSettings.blockScroll
                            4 -> danmakuSettings.blockBottom
                            5 -> danmakuSettings.blockTop
                            else -> false
                        }
                        !blockedUser && !blockedKeyword && !blockedColor && !blockedType
                    }
                }
            }
        }
    }

    fun appendMessage(message: BiliLiveMsg, floating: Boolean) {
        if (message.messageId.isNotBlank() && messages.any { it.messageId == message.messageId }) {
            return
        }
        messages.add(message)
        while (messages.size > LIVE_MAX_CHAT) messages.removeAt(0)
        if (floating) {
            floatingMessages.add(message)
            while (floatingMessages.size > LIVE_MAX_FLOAT) floatingMessages.removeAt(0)
        }
        chatRevision++
    }

    fun appendSuperChat(sc: BiliSuperChat) {
        if (sc.message.isBlank()) return
        superChats.removeAll { it.id == sc.id }
        superChats.add(0, sc)
        val item = BiliLiveMsg(
            text = sc.message,
            userName = sc.userName,
            uid = sc.uid,
            color = 0xFFFFFFFF.toInt(),
            mode = 5,
            kind = BiliLiveMsgKind.SUPER_CHAT,
            messageId = if (sc.id > 0L) "sc-${sc.id}" else "",
            superChat = sc,
            timestampSec = sc.ts,
        )
        appendMessage(item, floating = false)
        if (fullScreen && danmakuSettings.enabled) {
            val now = System.currentTimeMillis() / 1000L
            val end = if (sc.endTime > 0L) minOf(sc.endTime, now + 10L) else now + 10L
            fullScreenSc = sc.copy(endTime = end)
        }
    }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    fun toggleFollow() {
        val targetUid = info?.uid ?: return
        if (followBusy) return
        if (!BiliApi.isLoggedIn) {
            toast(context.getString(R.string.live_not_login))
            return
        }
        val target = !(following == true)
        followBusy = true
        scope.launch {
            val ok = runCatching { BiliApi.liveRelationModify(targetUid, target) }.getOrNull()
            followBusy = false
            if (ok == null) {
                toast(context.getString(R.string.bili_comments_action_fail))
            } else {
                following = target
            }
        }
    }

    fun like() {
        if (!BiliApi.isLoggedIn) {
            toast(context.getString(R.string.live_not_login))
            return
        }
        likeTapCount++
        likeJob?.cancel()
        likeJob = scope.launch {
            delay(800)
            val count = likeTapCount
            if (count <= 0) return@launch
            val ok = runCatching {
                BiliApi.liveLikeReport(roomId, BiliApi.userId, info?.uid ?: 0L, count)
            }.isSuccess
            likeTapCount = 0
            if (!ok) toast(context.getString(R.string.live_like_failed))
        }
    }

    fun sendDraft() {
        val text = draft.trim()
        if (text.isEmpty() || sending) return
        if (!BiliApi.isLoggedIn) {
            toast(context.getString(R.string.live_not_login))
            return
        }
        sending = true
        val target = replyTarget
        scope.launch {
            val ok = runCatching {
                BiliApi.sendLiveMsg(
                    roomId = roomId,
                    message = text,
                    replyMid = target?.uid ?: 0L,
                    replayDmid = target?.messageId.orEmpty(),
                    replyUname = target?.userName.orEmpty(),
                )
            }.isSuccess
            sending = false
            if (ok) {
                draft = ""
                replyTarget = null
                showSendPanel = false
                toast(context.getString(R.string.live_send_success))
            } else {
                toast(context.getString(R.string.live_send_fail))
            }
        }
    }

    fun sendEmote(emote: BiliLiveEmote) {
        if (emote.unique.isBlank()) {
            draft = (draft + emote.emoji).take(LIVE_MAX_DRAFT)
            return
        }
        if (!BiliApi.isLoggedIn) {
            toast(context.getString(R.string.live_not_login))
            return
        }
        if (sending) return
        sending = true
        scope.launch {
            val ok = runCatching {
                BiliApi.sendLiveMsg(
                    roomId = roomId,
                    message = emote.unique,
                    dmType = 1,
                    emoticonOptions = "[object Object]",
                )
            }.isSuccess
            sending = false
            if (ok) {
                showSendPanel = false
                toast(context.getString(R.string.live_send_success))
            } else {
                toast(context.getString(R.string.live_send_emote_fail))
            }
        }
    }

    fun openSendPanel(withEmoji: Boolean) {
        showSendEmoji = withEmoji
        showSendPanel = true
        if (withEmoji && emotePackages.isEmpty()) {
            scope.launch {
                emotePackages = BiliApi.liveEmotes(roomId)
            }
        }
    }

    fun replyTo(message: BiliLiveMsg) {
        replyTarget = message
        showSendEmoji = false
        showSendPanel = true
    }

    fun blockSender(uid: Long, name: String) {
        if (!BiliApi.isLoggedIn) {
            toast(context.getString(R.string.live_not_login))
            return
        }
        if (blockBusy || uid <= 0L) return
        blockBusy = true
        scope.launch {
            val result = runCatching { BiliApi.shieldLiveUser(roomId, uid, remove = false) }
            blockBusy = false
            if (result.isSuccess) {
                val blocked = result.getOrNull() ?: BiliLiveBlockedUser(uid, name)
                blockInfo = blockInfo.copy(
                    users = listOf(blocked) + blockInfo.users.filterNot { it.uid == uid },
                )
                toast(
                    context.getString(
                        R.string.bili_quad_step_ok,
                        context.getString(R.string.live_msg_block),
                    ),
                )
            } else {
                toast(context.getString(R.string.bili_comments_action_fail))
            }
        }
    }

    fun addKeyword(keyword: String) {
        val value = keyword.trim()
        if (value.isEmpty() || blockBusy) return
        if (!BiliApi.isLoggedIn) {
            toast(context.getString(R.string.live_not_login))
            return
        }
        blockBusy = true
        scope.launch {
            val ok = runCatching { BiliApi.addLiveShieldKeyword(value) }.isSuccess
            blockBusy = false
            if (ok) {
                blockInfo = blockInfo.copy(
                    keywords = listOf(value) + blockInfo.keywords.filterNot { it == value },
                )
                toast(
                    context.getString(
                        R.string.bili_quad_step_ok,
                        context.getString(R.string.live_block_keywords),
                    ),
                )
            } else {
                toast(context.getString(R.string.live_block_add_failed))
            }
        }
    }

    fun removeKeyword(keyword: String) {
        if (blockBusy) return
        blockBusy = true
        scope.launch {
            val ok = runCatching { BiliApi.removeLiveShieldKeyword(keyword) }.isSuccess
            blockBusy = false
            if (ok) {
                blockInfo = blockInfo.copy(keywords = blockInfo.keywords.filterNot { it == keyword })
            } else {
                toast(context.getString(R.string.bili_comments_action_fail))
            }
        }
    }

    fun addBlockedUser(uidText: String) {
        val uid = uidText.trim().toLongOrNull()
        if (uid == null || uid <= 0L || blockBusy) return
        if (!BiliApi.isLoggedIn) {
            toast(context.getString(R.string.live_not_login))
            return
        }
        blockBusy = true
        scope.launch {
            val result = runCatching { BiliApi.shieldLiveUser(roomId, uid, remove = false) }
            blockBusy = false
            if (result.isSuccess) {
                val blocked = result.getOrNull() ?: BiliLiveBlockedUser(uid, "")
                blockInfo = blockInfo.copy(
                    users = listOf(blocked) + blockInfo.users.filterNot { it.uid == uid },
                )
                toast(
                    context.getString(
                        R.string.bili_quad_step_ok,
                        context.getString(R.string.live_block_users),
                    ),
                )
            } else {
                toast(context.getString(R.string.live_block_add_failed))
            }
        }
    }

    fun removeBlockedUser(user: BiliLiveBlockedUser) {
        if (blockBusy) return
        blockBusy = true
        scope.launch {
            val ok = runCatching {
                BiliApi.shieldLiveUser(roomId, user.uid, remove = true)
            }.isSuccess
            blockBusy = false
            if (ok) {
                blockInfo = blockInfo.copy(users = blockInfo.users.filterNot { it.uid == user.uid })
            } else {
                toast(context.getString(R.string.bili_comments_action_fail))
            }
        }
    }

    fun submitReport(reasonId: Int, reason: String) {
        val target = reportTarget ?: return
        if (!BiliApi.isLoggedIn) {
            toast(context.getString(R.string.live_not_login))
            reportTarget = null
            return
        }
        reportTarget = null
        scope.launch {
            val ok = runCatching {
                when (target) {
                    is LiveReportTarget.Danmaku -> {
                        val message = target.message
                        BiliApi.reportLiveDanmaku(
                            roomId = roomId,
                            uid = message.uid,
                            message = message.text,
                            reason = reason,
                            reasonId = reasonId,
                            dmType = message.dmType,
                            idStr = message.messageId,
                            ts = message.checkTs,
                            sign = message.checkCt,
                        )
                    }
                    is LiveReportTarget.SuperChat -> {
                        val item = target.item
                        BiliApi.reportLiveSuperChat(
                            roomId = roomId,
                            id = item.id,
                            uid = item.uid,
                            message = item.message,
                            reason = reason,
                            ts = item.ts,
                            token = item.token,
                        )
                    }
                }
            }.isSuccess
            toast(
                context.getString(
                    if (ok) R.string.live_report_success else R.string.live_report_failed,
                ),
            )
        }
    }

    fun updateDanmakuSettings(settings: LiveDanmakuSettings) {
        danmakuSettings = settings
        AppGraph.store.liveDanmakuEnabled = settings.enabled
        AppGraph.store.liveDanmakuOpacity = settings.opacity
        AppGraph.store.liveDanmakuFontScale = settings.fontScale
        AppGraph.store.liveDanmakuShowArea = settings.showArea
        AppGraph.store.liveDanmakuSpeed = settings.speed
        AppGraph.store.liveBlockColorful = settings.blockColorful
        AppGraph.store.liveBlockScroll = settings.blockScroll
        AppGraph.store.liveBlockTop = settings.blockTop
        AppGraph.store.liveBlockBottom = settings.blockBottom
    }

    fun retryPlayback() {
        playerError = null
        playError = null
        runCatching { player.stop() }
        selectedRoute = null
        if (liveEnded) {
            retryTick++
        } else {
            playRetryTick++
        }
    }

    fun handleMenu(action: LiveMenuAction) {
        when (action) {
            LiveMenuAction.COPY_LINK -> copyText(context, "https://live.bilibili.com/$roomId")
            LiveMenuAction.SHARE -> shareLive(context, roomId, info?.title.orEmpty())
            LiveMenuAction.OPEN_BILI -> openBilibiliLive(context, roomId)
            LiveMenuAction.OPEN_WEB -> openInBrowser(context, "https://live.bilibili.com/$roomId")
            LiveMenuAction.PLAY_INFO -> showPlayInfo = true
            LiveMenuAction.SLEEP_TIMER -> showSleep = true
            LiveMenuAction.TOGGLE_BACKGROUND -> {
                backgroundPlay = !backgroundPlay
                AppGraph.store.liveBackgroundPlay = backgroundPlay
            }
            LiveMenuAction.ONLY_AUDIO -> {
                onlyAudio = !onlyAudio
                AppGraph.store.liveOnlyAudio = onlyAudio
            }
            LiveMenuAction.PIP -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                    val ratio = if (verticalLive) Rational(9, 16) else Rational(16, 9)
                    val params = PictureInPictureParams.Builder()
                        .setAspectRatio(ratio)
                        .build()
                    runCatching { activity.enterPictureInPictureMode(params) }
                        .onFailure { toast(context.getString(R.string.bili_comments_action_fail)) }
                }
            }
        }
    }

    LaunchedEffect(roomId, retryTick) {
        error = null
        roomReady = false
        info = null
        liveEnded = false
        playError = null
        playerError = null
        selectedRoute = null
        playInfo = null
        dmInfo = null
        messages.clear()
        floatingMessages.clear()
        superChats.clear()
        blockInfo = BiliLiveBlockInfo()
        medalState = BiliLiveMedalState()
        emotePackages = emptyList()
        following = null
        followBusy = false
        blockBusy = false
        chatRevision++
        showSendPanel = false
        runCatching { player.stop() }
        PlayerController.pause()

        val roomInfo = runCatching { BiliApi.liveRoomInfo(roomId) }.getOrNull()
        if (roomInfo == null) {
            error = context.getString(R.string.live_load_fail)
            return@LaunchedEffect
        }
        info = roomInfo
        liveEnded = roomInfo.liveStatus != 1
        roomReady = true

        val logged = BiliApi.isLoggedIn
        coroutineScope {
            val dm = async { runCatching { BiliApi.liveDmInfo(roomId) }.getOrNull() }
            val history = async {
                runCatching { BiliApi.liveDmHistory(roomId) }.getOrDefault(emptyList())
            }
            val follow = async {
                if (logged) runCatching { BiliApi.liveRelation(roomInfo.uid) }.getOrNull() else null
            }
            val block = async {
                if (logged) BiliApi.liveRoomUserInfo(roomId) else BiliLiveBlockInfo()
            }
            val sc = async { BiliApi.liveSuperChats(roomId) }
            val emotes = async { BiliApi.liveEmotes(roomId) }
            val entry = async { if (logged) BiliApi.liveRoomEntry(roomId) }

            val old = history.await()
            messages.clear()
            if (old.isNotEmpty()) {
                messages.addAll(old.takeLast(LIVE_MAX_CHAT))
                chatRevision++
            }
            following = follow.await()
            val rules = block.await()
            blockInfo = rules
            medalState = rules.medal
            superChats.clear()
            val now = System.currentTimeMillis() / 1000L
            superChats.addAll(sc.await().take(50).filterNot { it.expired(now) })
            emotePackages = emotes.await()
            entry.await()
            dmInfo = dm.await()
        }
    }

    LaunchedEffect(roomId, requestedQn, retryTick, playRetryTick, onlyAudio) {
        playError = null
        val result = runCatching { BiliApi.livePlayInfo(roomId, requestedQn, onlyAudio) }
        val loaded = result.getOrNull()
        if (loaded == null) {
            val message = result.exceptionOrNull()?.message
                ?: context.getString(R.string.live_no_stream)
            if (selectedRoute == null) playError = message else toast(message)
            return@LaunchedEffect
        }
        playInfo = loaded
        val route = loaded.preferredRoute() ?: loaded.routes.firstOrNull()
        if (route == null) {
            val message = context.getString(
                if (info?.liveStatus != 1) R.string.live_not_started else R.string.live_no_stream,
            )
            if (selectedRoute == null) playError = message else toast(message)
        } else {
            selectedRoute = route
            playError = null
        }
    }

    LaunchedEffect(selectedRoute, roomReady, liveEnded) {
        val route = selectedRoute
        if (!roomReady || liveEnded) {
            if (liveEnded) runCatching { player.stop() }
            return@LaunchedEffect
        }
        if (route == null) return@LaunchedEffect
        playerError = null
        buffering = true
        val factory = DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(PlaybackService.BILI_REQUEST_HEADERS)
        val source = if (route.isHls) {
            HlsMediaSource.Factory(factory).createMediaSource(MediaItem.fromUri(route.url))
        } else {
            ProgressiveMediaSource.Factory(factory).createMediaSource(MediaItem.fromUri(route.url))
        }
        player.setMediaSource(source)
        player.prepare()
        player.playWhenReady = true
    }

    LaunchedEffect(onlyAudio) {
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, onlyAudio)
            .build()
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playerPlaying = isPlaying
            }

            override fun onPlayerError(error: PlaybackException) {
                buffering = false
                playerError = error.message ?: error.errorCodeName
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    DisposableEffect(dmInfo, roomId) {
        val dm = dmInfo
        val client = if (dm != null && dm.hosts.isNotEmpty()) {
            BiliLiveDanmaku(
                hosts = dm.hosts,
                token = dm.token,
                roomId = roomId,
                uid = BiliApi.userId,
                onDanmaku = { message ->
                    scope.launch {
                        appendMessage(
                            message,
                            floating = message.kind == BiliLiveMsgKind.CHAT &&
                                (message.text.isNotBlank() || message.inlineEmotes.isNotEmpty()),
                        )
                    }
                },
                onSuperChat = { sc -> scope.launch { appendSuperChat(sc) } },
                onRoomEvent = { event ->
                    scope.launch {
                        when (event) {
                            is BiliLiveRoomEvent.Watched -> {
                                info = info?.copy(watchedText = event.text)
                            }
                            is BiliLiveRoomEvent.Online -> {
                                info = info?.copy(online = event.count)
                            }
                            is BiliLiveRoomEvent.Title -> {
                                info = info?.copy(title = event.title)
                            }
                            is BiliLiveRoomEvent.LiveEnded -> {
                                liveEnded = true
                                runCatching { player.stop() }
                            }
                            is BiliLiveRoomEvent.MedalChanged -> {
                                event.medal?.let { medal ->
                                    val anchorUid = info?.uid ?: 0L
                                    if (medal.ruid == 0L || medal.ruid == anchorUid) {
                                        medalState = medalState.copy(hasMedal = true, current = medal)
                                    }
                                }
                            }
                            is BiliLiveRoomEvent.SuperChatDeleted -> {
                                val ids = event.ids.toSet()
                                messages.removeAll { m ->
                                    m.kind == BiliLiveMsgKind.SUPER_CHAT &&
                                        m.superChat?.id in ids
                                }
                                superChats.removeAll { it.id in ids }
                                chatRevision++
                            }
                        }
                    }
                },
                onState = { },
            ).also { it.start() }
        } else {
            null
        }
        onDispose { client?.close() }
    }

    DisposableEffect(lifecycleOwner, backgroundPlay) {
        val owner = lifecycleOwner
        var resumeOnStart = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    if (!backgroundPlay &&
                        !PictureInPictureState.isInPip &&
                        player.playWhenReady
                    ) {
                        resumeOnStart = true
                        player.playWhenReady = false
                    }
                }
                Lifecycle.Event.ON_START -> {
                    if (resumeOnStart) {
                        resumeOnStart = false
                        if (!liveEnded) player.playWhenReady = true
                    }
                }
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(fullScreen) {
        val window = activity?.window
        if (activity != null && window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (fullScreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                applyScreenOrientation(activity, AppGraph.store.screenOrientation)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (activity != null) {
                applyScreenOrientation(activity, AppGraph.store.screenOrientation)
                activity.window?.let { window ->
                    WindowCompat.getInsetsController(window, window.decorView)
                        .show(WindowInsetsCompat.Type.systemBars())
                }
            }
        }
    }

    val appDark = AppTheme.isDark()
    SideEffect {
        val window = activity?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
    }
    DisposableEffect(appDark) {
        onDispose {
            val window = activity?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !appDark
                controller.isAppearanceLightNavigationBars = !appDark
            }
        }
    }

    LaunchedEffect(sleepUntilMs) {
        val target = sleepUntilMs
        if (target <= 0L) return@LaunchedEffect
        val remainingMs = (target - System.currentTimeMillis()).coerceAtLeast(0L)
        delay(remainingMs)
        runCatching { player.pause() }
        toast(context.getString(R.string.live_sleep_done))
        sleepUntilMs = 0L
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            nowSec = System.currentTimeMillis() / 1000L
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(5000)
            val now = System.currentTimeMillis() / 1000L
            superChats.removeAll { it.expired(now) }
        }
    }

    LaunchedEffect(fullScreen) {
        if (fullScreen) {
            showSendPanel = false
        } else {
            fullScreenSc = null
        }
    }

    BackHandler(enabled = fullScreen) { fullScreen = false }
    BackHandler(enabled = showSendPanel && !fullScreen) {
        showSendPanel = false
    }

    val room = info
    val qualityLabel = playInfo?.qualities
        ?.firstOrNull { it.qn == (selectedRoute?.qn ?: requestedQn) }
        ?.name
        ?: (selectedRoute?.qn ?: requestedQn).toString()
    val handleBack: () -> Unit = {
        if (fullScreen) fullScreen = false else onBack()
    }

    LiveRoomTheme {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (room == null) {
                LiveRoomLoadingOrError(
                    error = error,
                    retrying = retryTick > 0,
                    onBack = { onBack() },
                    onRetry = { retryTick++ },
                    onOpenBili = { openBilibiliLive(context, roomId) },
                )
            } else {
                if (!fullScreen && !inPip && room.background.isNotBlank()) {
                    AsyncImage(
                        model = secureUrl(room.background),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().background(Color.Black),
                    )
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.55f),
                                    Color.Black.copy(alpha = 0.75f),
                                ),
                            ),
                        ),
                    )
                }

                if (inPip) {
                    LivePlayerPane(
                        player = player,
                        route = selectedRoute,
                        aspectMode = aspectMode,
                        fullScreen = true,
                        liveEnded = liveEnded,
                        buffering = buffering,
                        playing = playerPlaying,
                        playerError = playerError,
                        playError = playError,
                        showFloating = allowFloating && !onlyAudio,
                        floatingMessages = visibleFloating,
                        danmakuSettings = danmakuSettings,
                        controlsBottomPadding = 0.dp,
                        danmakuTopPadding = 0.dp,
                        qualityLabel = qualityLabel,
                        onRefresh = { retryPlayback() },
                        onBlock = { showBlock = true },
                        onToggleDanmaku = {
                            updateDanmakuSettings(danmakuSettings.copy(enabled = !danmakuSettings.enabled))
                        },
                        onDanmakuSettings = { showDanmakuSettings = true },
                        onAspect = { showAspect = true },
                        onQuality = { showQuality = true },
                        onFullscreen = { fullScreen = false },
                        onRetry = { retryPlayback() },
                        onOpenBili = { openBilibiliLive(context, roomId) },
                        onPlayPause = { player.playWhenReady = !player.playWhenReady },
                        onlyAudio = onlyAudio,
                        showControls = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else if (fullScreen) {
                    LivePlayerPane(
                        player = player,
                        route = selectedRoute,
                        aspectMode = aspectMode,
                        fullScreen = true,
                        liveEnded = liveEnded,
                        buffering = buffering,
                        playing = playerPlaying,
                        playerError = playerError,
                        playError = playError,
                        showFloating = allowFloating && !onlyAudio,
                        floatingMessages = visibleFloating,
                        danmakuSettings = danmakuSettings,
                        controlsBottomPadding = 0.dp,
                        danmakuTopPadding = 60.dp,
                        qualityLabel = qualityLabel,
                        onRefresh = { retryPlayback() },
                        onBlock = { showBlock = true },
                        onToggleDanmaku = {
                            updateDanmakuSettings(danmakuSettings.copy(enabled = !danmakuSettings.enabled))
                        },
                        onDanmakuSettings = { showDanmakuSettings = true },
                        onAspect = { showAspect = true },
                        onQuality = { showQuality = true },
                        onFullscreen = { fullScreen = false },
                        onRetry = { retryPlayback() },
                        onOpenBili = { openBilibiliLive(context, roomId) },
                        onPlayPause = { player.playWhenReady = !player.playWhenReady },
                        onlyAudio = onlyAudio,
                        modifier = Modifier.fillMaxSize(),
                    )
                    LiveRoomHeader(
                        room = room,
                        following = following,
                        followBusy = followBusy,
                        nowSec = nowSec,
                        fullScreen = true,
                        compact = true,
                        backgroundPlay = backgroundPlay,
                        onlyAudio = onlyAudio,
                        sleepActive = sleepUntilMs > 0L,
                        onBack = handleBack,
                        onFollow = { toggleFollow() },
                        onShowRank = { showRank = true },
                        onMenu = { action -> handleMenu(action) },
                        modifier = Modifier.align(Alignment.TopCenter),
                    )
                    val fsSc = fullScreenSc?.takeIf {
                        it.endTime == 0L || it.endTime > nowSec
                    }
                    if (fsSc != null && danmakuSettings.enabled) {
                        Box(
                            Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 12.dp, top = 76.dp)
                                .widthIn(max = 300.dp),
                        ) {
                            LiveSuperChatCard(
                                item = fsSc,
                                nowSec = nowSec,
                                isLoggedIn = BiliApi.isLoggedIn,
                                onReport = {
                                    reportTarget = LiveReportTarget.SuperChat(fsSc)
                                },
                            )
                            IconButton(
                                onClick = { fullScreenSc = null },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(28.dp)
                                    .background(Color.Black.copy(alpha = 0.45f), CircleShape),
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.live_cancel),
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                } else if (isLandscape) {
                    Column(Modifier.fillMaxSize()) {
                        LiveRoomHeader(
                            room = room,
                            following = following,
                            followBusy = followBusy,
                            nowSec = nowSec,
                            fullScreen = false,
                            compact = true,
                            backgroundPlay = backgroundPlay,
                            onlyAudio = onlyAudio,
                            sleepActive = sleepUntilMs > 0L,
                            onBack = handleBack,
                            onFollow = { toggleFollow() },
                            onShowRank = { showRank = true },
                            onMenu = { action -> handleMenu(action) },
                        )
                        val maxWidth = config.screenWidthDp.toFloat()
                        val ratio = (config.screenHeightDp.toFloat() / maxWidth * 1.08f)
                            .coerceIn(0.56f, 0.70f)
                        val rightWidth = min(400f, maxWidth * (1f - ratio))
                        val leftWidth = (maxWidth - rightWidth).coerceAtLeast(1f)
                        Row(Modifier.fillMaxWidth().weight(1f)) {
                            LivePlayerPane(
                                player = player,
                                route = selectedRoute,
                                aspectMode = aspectMode,
                                fullScreen = false,
                                liveEnded = liveEnded,
                                buffering = buffering,
                                playing = playerPlaying,
                                playerError = playerError,
                                playError = playError,
                                showFloating = allowFloating && !onlyAudio,
                                floatingMessages = visibleFloating,
                                danmakuSettings = danmakuSettings,
                                controlsBottomPadding = 0.dp,
                                danmakuTopPadding = 0.dp,
                                qualityLabel = qualityLabel,
                                onRefresh = { retryPlayback() },
                                onBlock = { showBlock = true },
                                onToggleDanmaku = {
                                    updateDanmakuSettings(danmakuSettings.copy(enabled = !danmakuSettings.enabled))
                                },
                                onDanmakuSettings = { showDanmakuSettings = true },
                                onAspect = { showAspect = true },
                                onQuality = { showQuality = true },
                                onFullscreen = { fullScreen = true },
                                onRetry = { retryPlayback() },
                                onOpenBili = { openBilibiliLive(context, roomId) },
                                onPlayPause = { player.playWhenReady = !player.playWhenReady },
                                onlyAudio = onlyAudio,
                                modifier = Modifier.weight(leftWidth).fillMaxHeight(),
                            )
                            Column(Modifier.weight(rightWidth.coerceAtLeast(1f)).fillMaxHeight()) {
                                LiveChatArea(
                                    chatTab = chatTab,
                                    onChatTab = { chatTab = it },
                                    superChatCount = superChats.size,
                                    messages = visibleMessages,
                                    superChats = superChats,
                                    chatRevision = chatRevision,
                                    nowSec = nowSec,
                                    anchorUid = room.uid,
                                    isLoggedIn = BiliApi.isLoggedIn,
                                    onReply = { replyTo(it) },
                                    onBlockSender = { uid, name -> blockSender(uid, name) },
                                    onReportDanmaku = { reportTarget = LiveReportTarget.Danmaku(it) },
                                    onReportSuperChat = { reportTarget = LiveReportTarget.SuperChat(it) },
                                    onOpenRank = { showRank = true },
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                )
                                LiveInputBar(
                                    danmakuEnabled = danmakuSettings.enabled,
                                    medalState = medalState,
                                    likeTapCount = likeTapCount,
                                    onToggleDanmaku = {
                                        updateDanmakuSettings(danmakuSettings.copy(enabled = !danmakuSettings.enabled))
                                    },
                                    onOpenSend = { openSendPanel(false) },
                                    onOpenEmoji = { openSendPanel(true) },
                                    onOpenMedal = { showMedal = true },
                                    onLike = { like() },
                                )
                            }
                        }
                    }
                } else if (verticalLive) {
                    Column(Modifier.fillMaxSize()) {
                        LiveRoomHeader(
                            room = room,
                            following = following,
                            followBusy = followBusy,
                            nowSec = nowSec,
                            fullScreen = false,
                            compact = false,
                            backgroundPlay = backgroundPlay,
                            onlyAudio = onlyAudio,
                            sleepActive = sleepUntilMs > 0L,
                            onBack = handleBack,
                            onFollow = { toggleFollow() },
                            onShowRank = { showRank = true },
                            onMenu = { action -> handleMenu(action) },
                        )
                        Box(Modifier.fillMaxWidth().weight(1f)) {
                            LivePlayerPane(
                                player = player,
                                route = selectedRoute,
                                aspectMode = aspectMode,
                                fullScreen = false,
                                liveEnded = liveEnded,
                                buffering = buffering,
                                playing = playerPlaying,
                                playerError = playerError,
                                playError = playError,
                                showFloating = allowFloating && !onlyAudio,
                                floatingMessages = visibleFloating,
                                danmakuSettings = danmakuSettings,
                                controlsBottomPadding = chatOverlayHeight,
                                danmakuTopPadding = 0.dp,
                                qualityLabel = qualityLabel,
                                onRefresh = { retryPlayback() },
                                onBlock = { showBlock = true },
                                onToggleDanmaku = {
                                    updateDanmakuSettings(danmakuSettings.copy(enabled = !danmakuSettings.enabled))
                                },
                                onDanmakuSettings = { showDanmakuSettings = true },
                                onAspect = { showAspect = true },
                                onQuality = { showQuality = true },
                                onFullscreen = { fullScreen = true },
                                onRetry = { retryPlayback() },
                                onOpenBili = { openBilibiliLive(context, roomId) },
                                onPlayPause = { player.playWhenReady = !player.playWhenReady },
                                onlyAudio = onlyAudio,
                                modifier = Modifier.fillMaxSize(),
                            )
                            LiveChatArea(
                                chatTab = chatTab,
                                onChatTab = { chatTab = it },
                                superChatCount = superChats.size,
                                messages = visibleMessages,
                                superChats = superChats,
                                chatRevision = chatRevision,
                                nowSec = nowSec,
                                anchorUid = room.uid,
                                isLoggedIn = BiliApi.isLoggedIn,
                                onReply = { replyTo(it) },
                                onBlockSender = { uid, name -> blockSender(uid, name) },
                                onReportDanmaku = { reportTarget = LiveReportTarget.Danmaku(it) },
                                onReportSuperChat = { reportTarget = LiveReportTarget.SuperChat(it) },
                                onOpenRank = { showRank = true },
                                modifier = Modifier.align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(chatOverlayHeight),
                            )
                        }
                        LiveInputBar(
                            danmakuEnabled = danmakuSettings.enabled,
                            medalState = medalState,
                            likeTapCount = likeTapCount,
                            onToggleDanmaku = {
                                updateDanmakuSettings(danmakuSettings.copy(enabled = !danmakuSettings.enabled))
                            },
                            onOpenSend = { openSendPanel(false) },
                            onOpenEmoji = { openSendPanel(true) },
                            onOpenMedal = { showMedal = true },
                            onLike = { like() },
                        )
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        LiveRoomHeader(
                            room = room,
                            following = following,
                            followBusy = followBusy,
                            nowSec = nowSec,
                            fullScreen = false,
                            compact = false,
                            backgroundPlay = backgroundPlay,
                            onlyAudio = onlyAudio,
                            sleepActive = sleepUntilMs > 0L,
                            onBack = handleBack,
                            onFollow = { toggleFollow() },
                            onShowRank = { showRank = true },
                            onMenu = { action -> handleMenu(action) },
                        )
                        LivePlayerPane(
                            player = player,
                            route = selectedRoute,
                            aspectMode = aspectMode,
                            fullScreen = false,
                            liveEnded = liveEnded,
                            buffering = buffering,
                            playing = playerPlaying,
                            playerError = playerError,
                            playError = playError,
                            showFloating = allowFloating && !onlyAudio,
                            floatingMessages = visibleFloating,
                            danmakuSettings = danmakuSettings,
                            controlsBottomPadding = 0.dp,
                            danmakuTopPadding = 0.dp,
                            qualityLabel = qualityLabel,
                            onRefresh = { retryPlayback() },
                            onBlock = { showBlock = true },
                            onToggleDanmaku = {
                                updateDanmakuSettings(danmakuSettings.copy(enabled = !danmakuSettings.enabled))
                            },
                            onDanmakuSettings = { showDanmakuSettings = true },
                            onAspect = { showAspect = true },
                            onQuality = { showQuality = true },
                            onFullscreen = { fullScreen = true },
                            onRetry = { retryPlayback() },
                            onOpenBili = { openBilibiliLive(context, roomId) },
                            onPlayPause = { player.playWhenReady = !player.playWhenReady },
                            onlyAudio = onlyAudio,
                            modifier = Modifier.fillMaxWidth()
                                .height((config.screenWidthDp * 9f / 16f).dp),
                        )
                        LiveChatArea(
                            chatTab = chatTab,
                            onChatTab = { chatTab = it },
                            superChatCount = superChats.size,
                            messages = visibleMessages,
                            superChats = superChats,
                            chatRevision = chatRevision,
                            nowSec = nowSec,
                            anchorUid = room.uid,
                            isLoggedIn = BiliApi.isLoggedIn,
                            onReply = { replyTo(it) },
                            onBlockSender = { uid, name -> blockSender(uid, name) },
                            onReportDanmaku = { reportTarget = LiveReportTarget.Danmaku(it) },
                            onReportSuperChat = { reportTarget = LiveReportTarget.SuperChat(it) },
                            onOpenRank = { showRank = true },
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                        LiveInputBar(
                            danmakuEnabled = danmakuSettings.enabled,
                            medalState = medalState,
                            likeTapCount = likeTapCount,
                            onToggleDanmaku = {
                                updateDanmakuSettings(danmakuSettings.copy(enabled = !danmakuSettings.enabled))
                            },
                            onOpenSend = { openSendPanel(false) },
                            onOpenEmoji = { openSendPanel(true) },
                            onOpenMedal = { showMedal = true },
                            onLike = { like() },
                        )
                    }
                }
            }

            if (room != null && showSendPanel && !fullScreen && !inPip) {
                LiveSendPanel(
                    draft = draft,
                    replyTarget = replyTarget,
                    sending = sending,
                    showEmoji = showSendEmoji,
                    medalState = medalState,
                    emotePackages = emotePackages,
                    onDraftChange = { value -> draft = value.take(LIVE_MAX_DRAFT) },
                    onDismiss = { showSendPanel = false },
                    onToggleEmoji = { showSendEmoji = !showSendEmoji },
                    onSend = { sendDraft() },
                    onClear = { draft = "" },
                    onRemoveReply = { replyTarget = null },
                    onOpenMedal = { showMedal = true },
                    onEmoteClick = { pkg, emote ->
                        if (pkg.packageType == 3) {
                            draft = (draft + emote.emoji).take(LIVE_MAX_DRAFT)
                        } else {
                            sendEmote(emote)
                        }
                    },
                )
            }
        }

        if (room != null && !inPip && showQuality) {
            val items = (playInfo?.availableQualities ?: emptyList()).map { q ->
                LiveChoiceItem(q.qn, q.name, q.qn == (selectedRoute?.qn ?: requestedQn))
            }
            LiveChoiceSheet(
                title = stringResource(R.string.live_quality),
                items = items,
                onDismiss = { showQuality = false },
                onSelect = { qn ->
                    requestedQn = qn
                    showQuality = false
                },
            )
        }
        if (room != null && !inPip && showRoutes) {
            LiveRouteSheet(
                routes = playInfo?.routes.orEmpty(),
                current = selectedRoute,
                onDismiss = { showRoutes = false },
                onSelect = { route ->
                    selectedRoute = route
                    showRoutes = false
                },
            )
        }
        if (room != null && !inPip && showAspect) {
            LiveChoiceSheet(
                title = stringResource(R.string.live_aspect_title),
                items = listOf(
                    LiveChoiceItem(
                        LIVE_ASPECT_FIT,
                        stringResource(R.string.live_aspect_fit),
                        aspectMode == LIVE_ASPECT_FIT,
                    ),
                    LiveChoiceItem(
                        LIVE_ASPECT_ZOOM,
                        stringResource(R.string.live_aspect_zoom),
                        aspectMode == LIVE_ASPECT_ZOOM,
                    ),
                    LiveChoiceItem(
                        LIVE_ASPECT_FILL,
                        stringResource(R.string.live_aspect_fill),
                        aspectMode == LIVE_ASPECT_FILL,
                    ),
                ),
                onDismiss = { showAspect = false },
                onSelect = { mode ->
                    aspectMode = mode
                    showAspect = false
                },
            )
        }
        if (room != null && !inPip && showBlock) {
            LiveBlockSheet(
                blockInfo = blockInfo,
                busy = blockBusy,
                isLoggedIn = BiliApi.isLoggedIn,
                onAddKeyword = { addKeyword(it) },
                onAddUser = { addBlockedUser(it) },
                onRemoveKeyword = { removeKeyword(it) },
                onRemoveUser = { removeBlockedUser(it) },
                onDismiss = { showBlock = false },
            )
        }
        if (room != null && !inPip && showDanmakuSettings) {
            LiveDanmakuSettingsSheet(
                settings = danmakuSettings,
                onChange = { updateDanmakuSettings(it) },
                onDismiss = { showDanmakuSettings = false },
            )
        }
        if (room != null && !inPip && showMedal) {
            LiveMedalSheet(
                anchorUid = room.uid,
                onMedalChanged = { state -> medalState = state },
                onDismiss = { showMedal = false },
            )
        }
        if (room != null && !inPip && showRank) {
            LiveRankSheet(
                roomId = roomId,
                anchorUid = room.uid,
                onDismiss = { showRank = false },
            )
        }
        if (room != null && !inPip && showSleep) {
            SleepTimerDialog(
                deadlineMs = sleepUntilMs,
                onSchedule = { sleepUntilMs = it },
                onDismiss = { showSleep = false },
            )
        }
        if (room != null && !inPip && showPlayInfo) {
            LivePlayInfoDialog(
                info = room,
                playInfo = playInfo,
                route = selectedRoute,
                qualityLabel = qualityLabel,
                onDismiss = { showPlayInfo = false },
            )
        }
        if (room != null && !inPip && reportTarget != null) {
            LiveReportDialog(
                onSelect = { reasonId, reason -> submitReport(reasonId, reason) },
                onDismiss = { reportTarget = null },
            )
        }
    }
}

@Composable
private fun LiveRoomLoadingOrError(
    error: String?,
    retrying: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onOpenBili: () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (error == null) {
            if (retrying) {
                ManualRefreshIndicator(true, Modifier.align(Alignment.TopCenter).statusBarsPadding())
            } else {
                PageLoader(Modifier.align(Alignment.Center))
            }
        } else {
            Column(
                Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    error,
                    color = Color(0xFFCCCCCC),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Row {
                    TextButton(
                        onClick = onRetry,
                        colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                    ) {
                        Text(stringResource(R.string.bili_retry))
                    }
                    TextButton(
                        onClick = onOpenBili,
                        colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                    ) {
                        Text(stringResource(R.string.live_watch_in_bili))
                    }
                }
            }
        }
        IconButton(
            onClick = onBack,
            modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(4.dp),
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.bili_back),
                tint = Color.White,
            )
        }
    }
}
