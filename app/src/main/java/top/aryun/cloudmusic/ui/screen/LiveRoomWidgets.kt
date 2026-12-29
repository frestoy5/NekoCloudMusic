package top.aryun.cloudmusic.ui.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureInPicture
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import top.aryun.cloudmusic.ui.widgets.DropdownMenu
import top.aryun.cloudmusic.ui.widgets.DropdownMenuItem
import top.aryun.cloudmusic.ui.widgets.ElevatedButton
import androidx.compose.material3.HorizontalDivider
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.IconButton
import androidx.compose.material3.MaterialTheme
import top.aryun.cloudmusic.ui.widgets.Surface
import androidx.compose.material3.Text
import top.aryun.cloudmusic.ui.widgets.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.net.BiliLiveBlockInfo
import top.aryun.cloudmusic.core.net.BiliLiveEmote
import top.aryun.cloudmusic.core.net.BiliLiveEmotePackage
import top.aryun.cloudmusic.core.net.BiliLiveMedalState
import top.aryun.cloudmusic.core.net.BiliLiveMsg
import top.aryun.cloudmusic.core.net.BiliLiveMsgKind
import top.aryun.cloudmusic.core.net.BiliLiveRoom
import top.aryun.cloudmusic.core.net.BiliLiveRoute
import top.aryun.cloudmusic.core.net.BiliSuperChat
import top.aryun.cloudmusic.ui.components.InlineLoader
import top.aryun.cloudmusic.ui.components.ManualRefreshIndicator
import top.aryun.cloudmusic.ui.components.formatCount

/* -------------------------------------------------------------------------- */
/* 顶栏                                                                       */
/* -------------------------------------------------------------------------- */

@Composable
internal fun LiveRoomHeader(
    room: BiliLiveRoom,
    following: Boolean?,
    followBusy: Boolean,
    nowSec: Long,
    fullScreen: Boolean,
    compact: Boolean,
    backgroundPlay: Boolean,
    onlyAudio: Boolean,
    sleepActive: Boolean,
    onBack: () -> Unit,
    onFollow: () -> Unit,
    onShowRank: () -> Unit,
    onMenu: (LiveMenuAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    val startTime = room.liveStartTime.takeIf { it > 0L }
    val durationLabel = when {
        room.liveStatus != 1 -> stringResource(R.string.live_not_live)
        startTime != null -> stringResource(
            R.string.live_live_duration,
            formatClock((nowSec - startTime).coerceAtLeast(0L)),
        )
        else -> null
    }
    val watchedText = when {
        room.watchedText.isNotBlank() -> room.watchedText
        room.online > 0 -> stringResource(
            R.string.live_watchers,
            formatCount(room.online.toLong()),
        )
        else -> ""
    }
    val onlineText = if (room.online > 0) {
        stringResource(R.string.live_high_energy, formatCount(room.online.toLong()))
    } else {
        ""
    }
    val isFollowing = following == true

    Box(
        modifier
            .fillMaxWidth()
            .background(
                if (fullScreen) {
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent),
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.66f), Color.Black.copy(alpha = 0.48f)),
                    )
                },
            ),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .let { if (!fullScreen) it.statusBarsPadding() else it }
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.bili_back),
                    tint = Color.White,
                )
            }
            Box(
                Modifier.size(36.dp).clip(CircleShape).clickable {
                    if (room.uid > 0L) openBilibiliSpace(context, room.uid)
                },
            ) {
                LiveAvatar(room.anchorFace, 36.dp)
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        room.anchorName,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!compact) {
                        TextButton(
                            onClick = onFollow,
                            enabled = !followBusy,
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = if (isFollowing) {
                                    Color(0xFFBDBDBD)
                                } else {
                                    Color(0xFF8AB4F8)
                                },
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        ) {
                            Text(
                                stringResource(
                                    if (isFollowing) R.string.live_following else R.string.live_follow,
                                ),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
                if (!compact && room.title.isNotBlank()) {
                    Text(
                        room.title,
                        color = Color(0xFFE6E6E6),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (watchedText.isNotBlank()) {
                        Text(
                            watchedText,
                            color = Color(0xFFBDBDBD),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                    }
                    if (onlineText.isNotBlank()) {
                        Text(
                            onlineText,
                            color = Color(0xFF8AB4F8),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            modifier = Modifier.clickable(onClick = onShowRank),
                        )
                    }
                    if (durationLabel != null) {
                        Text(
                            durationLabel,
                            color = Color(0xFF9E9E9E),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                    }
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.live_more),
                        tint = Color.White,
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    LiveMenuItem(
                        icon = { Icon(Icons.Filled.ContentCopy, null) },
                        text = stringResource(R.string.live_copy_link),
                        onClick = {
                            menuOpen = false
                            onMenu(LiveMenuAction.COPY_LINK)
                        },
                    )
                    LiveMenuItem(
                        icon = { Icon(Icons.Filled.Share, null) },
                        text = stringResource(R.string.live_share_room),
                        onClick = {
                            menuOpen = false
                            onMenu(LiveMenuAction.SHARE)
                        },
                    )
                    LiveMenuItem(
                        icon = { Icon(Icons.Filled.OpenInBrowser, null) },
                        text = stringResource(R.string.live_open_in_bili),
                        onClick = {
                            menuOpen = false
                            onMenu(LiveMenuAction.OPEN_BILI)
                        },
                    )
                    HorizontalDivider()
                    LiveMenuItem(
                        icon = { Icon(Icons.Filled.Language, null) },
                        text = stringResource(R.string.live_open_web),
                        onClick = {
                            menuOpen = false
                            onMenu(LiveMenuAction.OPEN_WEB)
                        },
                    )
                    LiveMenuItem(
                        icon = { Icon(Icons.Filled.Info, null) },
                        text = stringResource(R.string.live_play_info),
                        onClick = {
                            menuOpen = false
                            onMenu(LiveMenuAction.PLAY_INFO)
                        },
                    )
                    LiveMenuItem(
                        icon = { Icon(Icons.Filled.Timer, null) },
                        text = stringResource(R.string.live_sleep_title),
                        trailing = if (sleepActive) {
                            { Icon(Icons.Filled.Check, null) }
                        } else {
                            null
                        },
                        onClick = {
                            menuOpen = false
                            onMenu(LiveMenuAction.SLEEP_TIMER)
                        },
                    )
                    LiveMenuItem(
                        icon = { Icon(Icons.Filled.PlayArrow, null) },
                        text = stringResource(R.string.live_background_play),
                        trailing = if (backgroundPlay) {
                            { Icon(Icons.Filled.Check, null) }
                        } else {
                            null
                        },
                        onClick = {
                            menuOpen = false
                            onMenu(LiveMenuAction.TOGGLE_BACKGROUND)
                        },
                    )
                    LiveMenuItem(
                        icon = { Icon(Icons.Filled.Headphones, null) },
                        text = stringResource(R.string.live_only_audio),
                        trailing = if (onlyAudio) {
                            { Icon(Icons.Filled.Check, null) }
                        } else {
                            null
                        },
                        onClick = {
                            menuOpen = false
                            onMenu(LiveMenuAction.ONLY_AUDIO)
                        },
                    )
                    LiveMenuItem(
                        icon = { Icon(Icons.Filled.PictureInPicture, null) },
                        text = stringResource(R.string.live_pip),
                        onClick = {
                            menuOpen = false
                            onMenu(LiveMenuAction.PIP)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveMenuItem(
    icon: @Composable () -> Unit,
    text: String,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    DropdownMenuItem(
        text = { Text(text) },
        onClick = onClick,
        leadingIcon = icon,
        trailingIcon = trailing,
    )
}

/* -------------------------------------------------------------------------- */
/* 播放器                                                                     */
/* -------------------------------------------------------------------------- */

@Composable
internal fun LivePlayerPane(
    player: ExoPlayer,
    route: BiliLiveRoute?,
    aspectMode: Int,
    fullScreen: Boolean,
    liveEnded: Boolean,
    buffering: Boolean,
    playing: Boolean,
    playerError: String?,
    playError: String?,
    showFloating: Boolean,
    floatingMessages: List<BiliLiveMsg>,
    danmakuSettings: LiveDanmakuSettings,
    controlsBottomPadding: Dp,
    danmakuTopPadding: Dp,
    qualityLabel: String,
    onRefresh: () -> Unit,
    onBlock: () -> Unit,
    onToggleDanmaku: () -> Unit,
    onDanmakuSettings: () -> Unit,
    onAspect: () -> Unit,
    onQuality: () -> Unit,
    onFullscreen: () -> Unit,
    onRetry: () -> Unit,
    onOpenBili: () -> Unit,
    onPlayPause: () -> Unit,
    onlyAudio: Boolean = false,
    showControls: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val errorText = when {
        liveEnded -> stringResource(R.string.live_room_offline)
        playerError != null -> playerError
        route == null -> playError
        else -> null
    }
    val showError = liveEnded || playerError != null || (route == null && playError != null)
    val showLoading = !showError && route == null
    var manualReload by remember { mutableStateOf(false) }
    LaunchedEffect(showLoading) {
        if (!showLoading) manualReload = false
    }
    val tapSource = remember { MutableInteractionSource() }

    Box(modifier.background(Color.Black)) {
        if (route != null && !liveEnded) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        layoutParams = android.view.ViewGroup.LayoutParams(
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        useController = false
                        setKeepContentOnPlayerReset(true)
                        setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                    }
                },
                update = { view ->
                    view.player = player
                    view.resizeMode = when (aspectMode) {
                        LIVE_ASPECT_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        LIVE_ASPECT_FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            if (onlyAudio) {
                Box(
                    Modifier.fillMaxSize().background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Filled.Headphones,
                            contentDescription = null,
                            tint = Color(0xFFBDBDBD),
                            modifier = Modifier.size(56.dp),
                        )
                        Text(
                            stringResource(R.string.live_only_audio),
                            color = Color(0xFFBDBDBD),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = tapSource,
                        indication = null,
                    ) { onPlayPause() },
            )
            if (showFloating) {
                LiveDanmakuLayer(
                    messages = floatingMessages,
                    settings = danmakuSettings,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = danmakuTopPadding, bottom = controlsBottomPadding),
                )
            }
            if (buffering) {
                InlineLoader(
                    color = Color.White,
                    modifier = Modifier.align(Alignment.Center).size(28.dp),
                )
            } else if (showControls && !playing && playerError == null) {
                IconButton(
                    onClick = onPlayPause,
                    modifier = Modifier.align(Alignment.Center).size(56.dp),
                ) {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = stringResource(R.string.live_play),
                        tint = Color.White,
                        modifier = Modifier.size(44.dp),
                    )
                }
            }
            if (showControls && playerError == null) {
                PlayerControlBar(
                    qualityLabel = qualityLabel,
                    danmakuEnabled = danmakuSettings.enabled,
                    onRefresh = {
                        manualReload = true
                        onRefresh()
                    },
                    onBlock = onBlock,
                    onToggleDanmaku = onToggleDanmaku,
                    onDanmakuSettings = onDanmakuSettings,
                    onAspect = onAspect,
                    onQuality = onQuality,
                    onFullscreen = onFullscreen,
                    fullScreen = fullScreen,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(bottom = controlsBottomPadding),
                )
            }
        }

        if (showLoading && manualReload) {
            ManualRefreshIndicator(true, Modifier.align(Alignment.TopCenter))
        } else if (showLoading) {
            Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InlineLoader(color = Color.White, modifier = Modifier.size(30.dp))
                Text(
                    stringResource(R.string.live_reloading),
                    color = Color(0xFF9E9E9E),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }

        if (showError) {
            Column(
                Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    errorText.orEmpty(),
                    color = Color(0xFFDDDDDD),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Row {
                    TextButton(
                        onClick = {
                            manualReload = true
                            onRetry()
                        },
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
    }
}

@Composable
private fun PlayerControlBar(
    qualityLabel: String,
    danmakuEnabled: Boolean,
    onRefresh: () -> Unit,
    onBlock: () -> Unit,
    onToggleDanmaku: () -> Unit,
    onDanmakuSettings: () -> Unit,
    onAspect: () -> Unit,
    onQuality: () -> Unit,
    onFullscreen: () -> Unit,
    fullScreen: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier.background(
            Brush.verticalGradient(
                listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
            ),
        ),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onRefresh) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.live_refresh),
                    tint = Color.White,
                )
            }
            IconButton(onClick = onBlock) {
                Icon(
                    Icons.Filled.Block,
                    contentDescription = stringResource(R.string.live_block_title),
                    tint = Color.White,
                )
            }
            IconButton(onClick = onToggleDanmaku) {
                Icon(
                    if (danmakuEnabled) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                    contentDescription = stringResource(R.string.live_danmaku_enabled),
                    tint = Color.White,
                )
            }
            IconButton(onClick = onDanmakuSettings) {
                Icon(
                    Icons.Filled.Tune,
                    contentDescription = stringResource(R.string.live_danmaku_settings),
                    tint = Color.White,
                )
            }
            IconButton(onClick = onAspect) {
                Icon(
                    Icons.Filled.AspectRatio,
                    contentDescription = stringResource(R.string.live_aspect_title),
                    tint = Color.White,
                )
            }
            TextButton(
                onClick = onQuality,
                colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            ) {
                Text(qualityLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onFullscreen) {
                Icon(
                    if (fullScreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                    contentDescription = stringResource(
                        if (fullScreen) R.string.live_exit_fullscreen else R.string.live_fullscreen,
                    ),
                    tint = Color.White,
                )
            }
        }
    }
}

/* -------------------------------------------------------------------------- */
/* 聊天区                                                                     */
/* -------------------------------------------------------------------------- */

@Composable
internal fun LiveChatArea(
    chatTab: LiveChatPage,
    onChatTab: (LiveChatPage) -> Unit,
    superChatCount: Int,
    messages: List<BiliLiveMsg>,
    superChats: List<BiliSuperChat>,
    chatRevision: Int,
    nowSec: Long,
    anchorUid: Long,
    isLoggedIn: Boolean,
    onReply: (BiliLiveMsg) -> Unit,
    onBlockSender: (Long, String) -> Unit,
    onReportDanmaku: (BiliLiveMsg) -> Unit,
    onReportSuperChat: (BiliSuperChat) -> Unit,
    onOpenRank: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val chatListState = rememberLazyListState()
    val scListState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val atBottom by remember { derivedStateOf { !chatListState.canScrollForward } }

    LaunchedEffect(chatRevision, chatTab) {
        if (chatTab == LiveChatPage.CHAT && messages.isNotEmpty()) {
            val lastVisible = chatListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
            if (lastVisible == null || lastVisible >= messages.size - 3) {
                chatListState.animateScrollToItem(messages.lastIndex)
            }
        }
    }

    LaunchedEffect(superChats.size, chatTab) {
        if (chatTab == LiveChatPage.SUPER_CHAT && superChats.isNotEmpty()) {
            scListState.animateScrollToItem(0)
        }
    }

    Column(modifier.background(Color.Black.copy(alpha = 0.28f))) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LiveChatTabChip(
                label = stringResource(R.string.live_chat),
                selected = chatTab == LiveChatPage.CHAT,
                onClick = { onChatTab(LiveChatPage.CHAT) },
            )
            LiveChatTabChip(
                label = "${stringResource(R.string.live_sc_tab)} $superChatCount",
                selected = chatTab == LiveChatPage.SUPER_CHAT,
                onClick = { onChatTab(LiveChatPage.SUPER_CHAT) },
            )
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = onOpenRank,
                colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF8AB4F8)),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            ) {
                Text(stringResource(R.string.live_rank_title), style = MaterialTheme.typography.labelMedium)
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            if (chatTab == LiveChatPage.CHAT) {
                if (messages.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            stringResource(R.string.live_no_danmaku),
                            color = Color(0xFF777777),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                } else {
                    LazyColumn(
                        state = chatListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        itemsIndexed(messages) { _, message ->
                            when {
                                message.kind == BiliLiveMsgKind.SUPER_CHAT && message.superChat != null -> {
                                    LiveSuperChatCard(
                                        item = message.superChat,
                                        nowSec = nowSec,
                                        isLoggedIn = isLoggedIn,
                                        onReport = { onReportSuperChat(message.superChat) },
                                    )
                                }
                                message.kind == BiliLiveMsgKind.CHAT -> {
                                    LiveChatMessage(
                                        message = message,
                                        anchorUid = anchorUid,
                                        isLoggedIn = isLoggedIn,
                                        onReply = { onReply(message) },
                                        onBlockSender = { onBlockSender(message.uid, message.userName) },
                                        onReport = { onReportDanmaku(message) },
                                    )
                                }
                                else -> {
                                    Text(
                                        listOf(message.userName, message.text)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" "),
                                        color = Color(0xFFBDBDBD),
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }
                if (!atBottom && messages.isNotEmpty()) {
                    ElevatedButton(
                        onClick = {
                            scope.launch {
                                chatListState.animateScrollToItem(messages.lastIndex)
                            }
                        },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(stringResource(R.string.live_back_to_bottom))
                    }
                }
            } else {
                if (superChats.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            stringResource(R.string.live_superchat_empty),
                            color = Color(0xFF777777),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                } else {
                    LazyColumn(
                        state = scListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(superChats) { _, item ->
                            LiveSuperChatCard(
                                item = item,
                                nowSec = nowSec,
                                isLoggedIn = isLoggedIn,
                                onReport = { onReportSuperChat(item) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveChatTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) Color(0xFF3B6FE8) else Color.White.copy(alpha = 0.10f),
        contentColor = Color.White,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LiveChatMessage(
    message: BiliLiveMsg,
    anchorUid: Long,
    isLoggedIn: Boolean,
    onReply: () -> Unit,
    onBlockSender: () -> Unit,
    onReport: () -> Unit,
) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    val isAnchor = anchorUid > 0L && message.uid == anchorUid
    val bubbleColor = if (message.isSelf) {
        Color(0xFF2F5598).copy(alpha = 0.36f)
    } else {
        Color.White.copy(alpha = 0.09f)
    }

    Box(Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(bubbleColor)
                .combinedClickable(
                    onClick = { },
                    onLongClick = { menuOpen = true },
                )
                .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (isAnchor) {
                    LiveBadgeText(stringResource(R.string.live_anchor_badge), Color(0xFF8AB4F8))
                }
                if (message.medalName.isNotBlank()) {
                    LiveMedalBadge(
                        name = message.medalName,
                        level = message.medalLevel,
                        colorStart = message.medalColorStart,
                        colorText = message.medalColorText,
                    )
                }
                Text(
                    message.userName,
                    color = Color(0xFF8AB4F8),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 110.dp),
                )
                if (message.replyToName.isNotBlank()) {
                    Text(
                        "@${message.replyToName}",
                        color = Color(0xFF8AB4F8),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 90.dp),
                    )
                }
            }
            val emote = message.emoticon
            if (emote != null && emote.url.isNotBlank()) {
                val height = emoteHeightDp(emote)
                val width = emoteWidthDp(emote, height)
                AsyncImage(
                    model = secureUrl(emote.url),
                    contentDescription = emote.unique,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.padding(top = 2.dp).size(width, height),
                )
            } else {
                LiveRichMessageText(
                    message = message,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.live_msg_copy)) },
                onClick = {
                    menuOpen = false
                    copyText(context, message.text)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.live_msg_copy_info)) },
                onClick = {
                    menuOpen = false
                    copyText(context, messageInfo(message))
                },
            )
            if (message.uid > 0L) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.live_msg_visit)) },
                    onClick = {
                        menuOpen = false
                        openBilibiliSpace(context, message.uid)
                    },
                )
            }
            if (isLoggedIn && message.uid > 0L && !message.isSelf) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.live_msg_at)) },
                    onClick = {
                        menuOpen = false
                        onReply()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.live_msg_block)) },
                    onClick = {
                        menuOpen = false
                        onBlockSender()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.live_report)) },
                    onClick = {
                        menuOpen = false
                        onReport()
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LiveSuperChatCard(
    item: BiliSuperChat,
    nowSec: Long,
    isLoggedIn: Boolean = false,
    onReport: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val graphicsLayer = rememberGraphicsLayer()
    var menuOpen by remember { mutableStateOf(false) }
    var savingImage by remember { mutableStateOf(false) }
    val top = parseColor(item.backgroundColor, Color(0xFF3B4F91))
    val bottom = parseColor(item.backgroundBottomColor, Color(0xFF1D2B55))
    val priceColor = parseColor(item.backgroundPriceColor, Color(0xFFFFD966))
    val fontColor = parseColor(item.messageFontColor, Color.White)
    val remaining = (item.endTime - nowSec).coerceAtLeast(0L)
    val isExpired = item.endTime > 0L && remaining <= 0L

    Box(Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .drawWithContent {
                    graphicsLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(graphicsLayer)
                }
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.verticalGradient(listOf(top, bottom)))
                .combinedClickable(
                    onClick = { },
                    onLongClick = { menuOpen = true },
                )
                .padding(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiveAvatar(item.userFace, 28.dp)
                Text(
                    item.userName.ifBlank { "SuperChat" },
                    color = fontColor,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "￥${item.price}",
                    color = priceColor,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (item.medalName.isNotBlank()) {
                LiveMedalBadge(
                    name = item.medalName,
                    level = item.medalLevel,
                    colorStart = item.medalColorStart,
                    colorText = item.medalColorText,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            Text(
                item.message,
                color = fontColor,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
            if (item.endTime > 0L && !isExpired) {
                Text(
                    stringResource(R.string.live_sc_seconds, formatClock(remaining)),
                    color = fontColor.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            if (item.uid > 0L) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.live_sc_visit)) },
                    onClick = {
                        menuOpen = false
                        openBilibiliSpace(context, item.uid)
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.live_sc_copy_text)) },
                onClick = {
                    menuOpen = false
                    copyText(context, item.message)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.live_sc_copy_info)) },
                onClick = {
                    menuOpen = false
                    copyText(context, superChatInfo(item))
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.live_sc_save_image)) },
                enabled = !savingImage,
                onClick = {
                    menuOpen = false
                    if (savingImage) return@DropdownMenuItem
                    savingImage = true
                    scope.launch {
                        val ok = runCatching {
                            val bitmap = graphicsLayer.toImageBitmap().asAndroidBitmap()
                            withContext(Dispatchers.IO) {
                                saveLiveBitmap(
                                    context,
                                    bitmap,
                                    "SuperChat_${item.id}_${System.currentTimeMillis()}.png",
                                )
                            }
                        }.getOrDefault(false)
                        savingImage = false
                        Toast.makeText(
                            context,
                            context.getString(
                                if (ok) R.string.live_sc_saved else R.string.live_sc_save_failed,
                            ),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
            )
            if (isLoggedIn) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.live_report)) },
                    onClick = {
                        menuOpen = false
                        onReport()
                    },
                )
            }
        }
    }
}

/* -------------------------------------------------------------------------- */
/* 输入栏 / 发送面板                                                           */
/* -------------------------------------------------------------------------- */

@Composable
internal fun LiveInputBar(
    danmakuEnabled: Boolean,
    medalState: BiliLiveMedalState,
    likeTapCount: Int,
    onToggleDanmaku: () -> Unit,
    onOpenSend: () -> Unit,
    onOpenEmoji: () -> Unit,
    onOpenMedal: () -> Unit,
    onLike: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.42f))
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onToggleDanmaku) {
            Icon(
                if (danmakuEnabled) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                contentDescription = stringResource(R.string.live_danmaku_enabled),
                tint = Color.White,
            )
        }
        if (medalState.hasMedal) {
            val current = medalState.current
            if (current != null) {
                Box(Modifier.clickable(onClick = onOpenMedal)) {
                    LiveMedalBadge(
                        name = current.name,
                        level = current.level,
                        colorStart = current.colorStart,
                        colorText = current.colorText,
                    )
                }
            } else {
                Text(
                    stringResource(R.string.live_medal_not_worn),
                    color = Color(0xFFBDBDBD),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                        .clickable(onClick = onOpenMedal)
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.White.copy(alpha = 0.10f),
            modifier = Modifier
                .weight(1f)
                .height(36.dp)
                .clickable(onClick = onOpenSend),
        ) {
            Box(Modifier.fillMaxSize().padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                Text(
                    stringResource(R.string.live_send_danmaku),
                    color = Color(0xFFD0D0D0),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        Box {
            IconButton(onClick = onLike) {
                Icon(
                    Icons.Filled.ThumbUp,
                    contentDescription = stringResource(R.string.live_like),
                    tint = Color.White,
                )
            }
            if (likeTapCount > 0) {
                Text(
                    "x$likeTapCount",
                    color = Color(0xFF8AB4F8),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-4).dp),
                )
            }
        }
        IconButton(onClick = onOpenEmoji) {
            Icon(
                Icons.Filled.EmojiEmotions,
                contentDescription = stringResource(R.string.live_emote),
                tint = Color.White,
            )
        }
    }
}

@Composable
internal fun LiveSendPanel(
    draft: String,
    replyTarget: BiliLiveMsg?,
    sending: Boolean,
    showEmoji: Boolean,
    medalState: BiliLiveMedalState,
    emotePackages: List<BiliLiveEmotePackage>,
    onDraftChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onToggleEmoji: () -> Unit,
    onSend: () -> Unit,
    onClear: () -> Unit,
    onRemoveReply: () -> Unit,
    onOpenMedal: () -> Unit,
    onEmoteClick: (BiliLiveEmotePackage, BiliLiveEmote) -> Unit,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val bottomInsets = WindowInsets.ime.union(WindowInsets.navigationBars)
    val scrimSource = remember { MutableInteractionSource() }
    val panelSource = remember { MutableInteractionSource() }

    LaunchedEffect(showEmoji) {
        if (showEmoji) {
            keyboard?.hide()
        } else {
            delay(120)
            runCatching { focusRequester.requestFocus() }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.46f))
                .clickable(interactionSource = scrimSource, indication = null) {
                    keyboard?.hide()
                    onDismiss()
                },
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .background(Color(0xFF171717))
                .clickable(interactionSource = panelSource, indication = null) { }
                .windowInsetsPadding(bottomInsets),
        ) {
            if (replyTarget != null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.live_reply_to, replyTarget.userName),
                        color = Color(0xFF8AB4F8),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(onClick = onRemoveReply, modifier = Modifier.size(28.dp)) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.bili_comments_cancel_reply),
                            tint = Color(0xFFBDBDBD),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onToggleEmoji) {
                    Icon(
                        Icons.Filled.EmojiEmotions,
                        contentDescription = stringResource(R.string.live_emote),
                        tint = if (showEmoji) Color(0xFF8AB4F8) else Color.White,
                    )
                }
                if (medalState.hasMedal) {
                    val current = medalState.current
                    if (current != null) {
                        Box(Modifier.clickable(onClick = onOpenMedal)) {
                            LiveMedalBadge(
                                name = current.name,
                                level = current.level,
                                colorStart = current.colorStart,
                                colorText = current.colorText,
                            )
                        }
                    } else {
                        Text(
                            stringResource(R.string.live_medal_not_worn),
                            color = Color(0xFFBDBDBD),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier
                                .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                                .clickable(onClick = onOpenMedal)
                                .padding(horizontal = 5.dp, vertical = 2.dp),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                }
                BasicTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                    cursorBrush = SolidColor(Color.White),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                    modifier = Modifier.weight(1f).focusRequester(focusRequester),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (draft.isEmpty()) {
                                Text(
                                    stringResource(R.string.live_input_danmaku),
                                    color = Color(0xFF777777),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            inner()
                        }
                    },
                )
                if (draft.isNotEmpty()) {
                    IconButton(onClick = onClear, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.live_cancel),
                            tint = Color(0xFFBDBDBD),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onSend,
                    enabled = draft.trim().isNotEmpty() && !sending,
                ) {
                    if (sending) {
                        InlineLoader(
                            color = Color(0xFF8AB4F8),
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        Icon(
                            Icons.Filled.Send,
                            contentDescription = stringResource(R.string.live_send),
                            tint = if (draft.trim().isNotEmpty()) {
                                Color(0xFF8AB4F8)
                            } else {
                                Color(0xFF555555)
                            },
                        )
                    }
                }
            }
            if (showEmoji) {
                LiveEmoteGrid(
                    packages = emotePackages,
                    onSelect = onEmoteClick,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun LiveEmoteGrid(
    packages: List<BiliLiveEmotePackage>,
    onSelect: (BiliLiveEmotePackage, BiliLiveEmote) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (packages.isEmpty()) {
        Box(
            modifier.fillMaxWidth().height(180.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                stringResource(R.string.live_no_emotes),
                color = Color(0xFF777777),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        return
    }
    var selectedPackage by remember { mutableStateOf(0) }
    val selectedIndex = selectedPackage.coerceIn(0, packages.lastIndex)
    val pkg = packages[selectedIndex]
    Column(modifier) {
        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            packages.forEachIndexed { index, item ->
                val cover = item.cover.ifBlank { item.emotes.firstOrNull()?.url.orEmpty() }
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (index == selectedIndex) {
                                Color(0xFF3B6FE8)
                            } else {
                                Color.White.copy(alpha = 0.08f)
                            },
                        )
                        .clickable { selectedPackage = index }
                        .padding(4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (cover.isNotBlank()) {
                        AsyncImage(
                            model = secureUrl(cover),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text(
                            "${index + 1}",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            modifier = Modifier.fillMaxWidth().height(230.dp),
            contentPadding = PaddingValues(8.dp),
        ) {
            items(pkg.emotes) { emote ->
                Box(
                    Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelect(pkg, emote) }
                        .padding(6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (emote.url.isNotBlank()) {
                        AsyncImage(
                            model = secureUrl(emote.url),
                            contentDescription = emote.emoji,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text(
                            emote.emoji,
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}

/* -------------------------------------------------------------------------- */
/* 弹幕层                                                                     */
/* -------------------------------------------------------------------------- */

@Composable
internal fun LiveDanmakuLayer(
    messages: List<BiliLiveMsg>,
    settings: LiveDanmakuSettings,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val floating = remember { mutableStateListOf<FloatingDanmaku>() }
    val staticMessages = remember { mutableStateListOf<FloatingDanmaku>() }
    val laneLastStart = remember { LongArray(LIVE_LANE_COUNT) }
    var lastSeen by remember { mutableStateOf<BiliLiveMsg?>(null) }
    var now by remember { mutableStateOf(0L) }

    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { now = it }
        }
    }

    LaunchedEffect(messages) {
        val latest = messages.lastOrNull() ?: return@LaunchedEffect
        if (latest === lastSeen) return@LaunchedEffect
        lastSeen = latest
        val startNs = System.nanoTime()
        if (latest.mode == 4 || latest.mode == 5) {
            if (staticMessages.size >= 20) staticMessages.removeAt(0)
            staticMessages.add(
                FloatingDanmaku(
                    text = latest.text,
                    color = readableDanmakuColor(latest.color),
                    startNs = startNs,
                    lane = 0,
                    mode = latest.mode,
                ),
            )
            return@LaunchedEffect
        }

        var lane = 0
        var oldest = Long.MAX_VALUE
        for (i in 0 until LIVE_LANE_COUNT) {
            if (laneLastStart[i] < oldest) {
                oldest = laneLastStart[i]
                lane = i
            }
        }
        laneLastStart[lane] = startNs
        if (floating.size >= LIVE_MAX_FLOATING_ON_SCREEN) floating.removeAt(0)
        floating.add(
            FloatingDanmaku(
                text = latest.text,
                color = readableDanmakuColor(latest.color),
                startNs = startNs,
                lane = lane,
                mode = latest.mode,
            ),
        )
    }

    Canvas(modifier) {
        if (now == 0L) return@Canvas
        val duration = (LIVE_SCROLL_DURATION_NS / settings.speed.coerceAtLeast(0.1f)).toLong()
        val speed = size.width / duration
        val usableHeight = size.height * settings.showArea
        val laneHeight = usableHeight / LIVE_LANE_COUNT
        val fontSize = (14f * settings.fontScale).sp
        val expired = mutableListOf<FloatingDanmaku>()
        for (item in floating) {
            val elapsed = now - item.startNs
            if (elapsed < 0) continue
            val x = size.width - elapsed * speed
            if (x < -size.width) {
                expired.add(item)
                continue
            }
            val style = TextStyle(
                color = item.color.copy(alpha = settings.opacity.coerceIn(0f, 1f)),
                fontSize = fontSize,
                fontWeight = FontWeight.SemiBold,
            )
            val shadowStyle = style.copy(
                color = Color.Black.copy(alpha = settings.opacity.coerceIn(0f, 1f)),
            )
            val layout = textMeasurer.measure(AnnotatedString(item.text), style)
            val shadow = textMeasurer.measure(AnnotatedString(item.text), shadowStyle)
            val y = item.lane * laneHeight + (laneHeight - layout.size.height) / 2
            if (x + layout.size.width < 0) {
                expired.add(item)
                continue
            }
            drawText(textLayoutResult = shadow, topLeft = Offset(x + 1.5f, y + 1.5f))
            drawText(textLayoutResult = layout, topLeft = Offset(x, y))
        }
        if (expired.isNotEmpty()) floating.removeAll(expired)

        val activeStatic = staticMessages.filter { now - it.startNs < LIVE_STATIC_DURATION_NS }
        if (activeStatic.isNotEmpty()) {
            val lineHeight = (fontSize.value * 1.6f).sp.toPx()
            val topItems = activeStatic.filter { it.mode == 5 }.takeLast(LIVE_MAX_STATIC_LINES)
            val bottomItems = activeStatic.filter { it.mode == 4 }.takeLast(LIVE_MAX_STATIC_LINES)
            topItems.forEachIndexed { index, item ->
                val style = TextStyle(
                    color = item.color.copy(alpha = settings.opacity.coerceIn(0f, 1f)),
                    fontSize = fontSize,
                    fontWeight = FontWeight.SemiBold,
                )
                val shadowStyle = style.copy(
                    color = Color.Black.copy(alpha = settings.opacity.coerceIn(0f, 1f)),
                )
                val layout = textMeasurer.measure(AnnotatedString(item.text), style)
                val shadow = textMeasurer.measure(AnnotatedString(item.text), shadowStyle)
                val x = ((size.width - layout.size.width) / 2f).coerceAtLeast(0f)
                val y = index * lineHeight
                drawText(textLayoutResult = shadow, topLeft = Offset(x + 1.5f, y + 1.5f))
                drawText(textLayoutResult = layout, topLeft = Offset(x, y))
            }
            bottomItems.forEachIndexed { index, item ->
                val style = TextStyle(
                    color = item.color.copy(alpha = settings.opacity.coerceIn(0f, 1f)),
                    fontSize = fontSize,
                    fontWeight = FontWeight.SemiBold,
                )
                val shadowStyle = style.copy(
                    color = Color.Black.copy(alpha = settings.opacity.coerceIn(0f, 1f)),
                )
                val layout = textMeasurer.measure(AnnotatedString(item.text), style)
                val shadow = textMeasurer.measure(AnnotatedString(item.text), shadowStyle)
                val x = ((size.width - layout.size.width) / 2f).coerceAtLeast(0f)
                val y = size.height - (index + 1) * lineHeight
                drawText(textLayoutResult = shadow, topLeft = Offset(x + 1.5f, y + 1.5f))
                drawText(textLayoutResult = layout, topLeft = Offset(x, y))
            }
        }
        staticMessages.removeAll { now - it.startNs >= LIVE_STATIC_DURATION_NS }
    }
}

/* -------------------------------------------------------------------------- */
/* 聊天/SC 内容与头像                                                           */
/* -------------------------------------------------------------------------- */

@Composable
private fun LiveRichMessageText(
    message: BiliLiveMsg,
    modifier: Modifier = Modifier,
) {
    val textColor = readableDanmakuColor(message.color)
    val inlineEmotes = message.inlineEmotes
    if (inlineEmotes.isEmpty()) {
        Text(
            message.text,
            color = textColor,
            style = MaterialTheme.typography.bodySmall,
            modifier = modifier,
        )
        return
    }
    val density = LocalDensity.current
    val keys = inlineEmotes.keys
        .filter { it.isNotBlank() }
        .sortedByDescending { it.length }
    if (keys.isEmpty()) {
        Text(
            message.text,
            color = textColor,
            style = MaterialTheme.typography.bodySmall,
            modifier = modifier,
        )
        return
    }
    val regex = Regex(keys.joinToString("|") { Regex.escape(it) })
    val inlineContent = inlineEmotes
        .filterKeys { it in keys }
        .mapValues { (_, emote) ->
            val (width, height) = emotePlaceholder(emote, density)
            InlineTextContent(
                Placeholder(
                    width = width,
                    height = height,
                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
                ),
            ) {
                AsyncImage(
                    model = secureUrl(emote.url),
                    contentDescription = emote.unique,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    val annotated = buildAnnotatedString {
        var last = 0
        for (match in regex.findAll(message.text)) {
            if (match.range.first > last) {
                append(message.text.substring(last, match.range.first))
            }
            appendInlineContent(match.value, "[${match.value}]")
            last = match.range.last + 1
        }
        if (last < message.text.length) {
            append(message.text.substring(last))
        }
    }
    Text(
        text = annotated,
        inlineContent = inlineContent,
        color = textColor,
        style = MaterialTheme.typography.bodySmall,
        modifier = modifier,
    )
}

@Composable
internal fun LiveMedalBadge(
    name: String,
    level: Int,
    colorStart: String,
    colorText: String,
    modifier: Modifier = Modifier,
) {
    if (name.isBlank()) return
    val start = parseColor(colorStart, Color(0xFF5D6FA8))
    val textColor = parseColor(colorText, Color.White)
    Row(
        modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Brush.horizontalGradient(listOf(start, start.copy(alpha = 0.82f))))
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            name,
            color = textColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
        Text(
            " $level",
            color = textColor.copy(alpha = 0.85f),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
        )
    }
}

@Composable
private fun LiveBadgeText(text: String, color: Color) {
    Text(
        text,
        color = color,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
    )
}

@Composable
internal fun LiveAvatar(url: String, size: Dp) {
    if (url.isNotBlank()) {
        AsyncImage(
            model = secureUrl(url),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(CircleShape).background(Color(0xFF2A2A2A)),
        )
    } else {
        Box(
            Modifier.size(size).clip(CircleShape).background(Color(0xFF2A2A2A)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Person,
                contentDescription = null,
                tint = Color(0xFF888888),
                modifier = Modifier.size(size * 0.55f),
            )
        }
    }
}
