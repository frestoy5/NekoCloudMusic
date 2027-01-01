package top.aryun.cloudmusic.ui.screen

import android.widget.Toast
import android.os.SystemClock
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.IconButton
import androidx.compose.material3.Text
import top.aryun.cloudmusic.ui.widgets.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.navigation.NavController
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.data.MvFavorites
import top.aryun.cloudmusic.core.model.MvFavorite
import top.aryun.cloudmusic.core.net.BiliApi
import top.aryun.cloudmusic.core.net.BiliVideoStreams
import top.aryun.cloudmusic.player.PlaybackService
import top.aryun.cloudmusic.player.PlayerController
import top.aryun.cloudmusic.ui.Routes
import top.aryun.cloudmusic.ui.components.BiliQuadButton
import top.aryun.cloudmusic.ui.components.InlineLoader
import top.aryun.cloudmusic.util.PictureInPictureState

/**
 * 应用内观看 B 站投稿：取直链后用 ExoPlayer 播放（DASH 画面轨 + 声音轨合并成一路）。
 *
 * 打开即暂停正在放的音乐，免得两路声音打架；退出不自动恢复，
 * 迷你条还挂着，想接着听自己点播放。
 * 顶栏右侧加了评论与一键三连入口。
 */
@Composable
fun BiliVideoScreen(
    bvid: String,
    cid: String,
    name: String,
    nav: NavController,
    onBack: () -> Unit,
) {
    BiliVideoContent(
        bvid = bvid,
        cid = cid,
        name = name,
        nav = nav,
        onBack = onBack,
        showTopBar = true,
        active = true,
    )
}

internal class BiliVideoSession {
    private var cached: BiliVideoStreams? = null
    private var resolvedAt = 0L
    var position = 0L

    suspend fun resolve(bvid: String, cid: String, progressive: Boolean): BiliVideoStreams? {
        val previous = cached
        if (!progressive && previous != null && SystemClock.elapsedRealtime() - resolvedAt < 120_000L) {
            return previous
        }
        cached = null
        val result = BiliApi.videoStreams(bvid, cid, preferProgressive = progressive)
        currentCoroutineContext().ensureActive()
        if (!progressive) {
            cached = result
            resolvedAt = SystemClock.elapsedRealtime()
        }
        return result
    }
}

/**
 * 投稿视频播放内容。既给页内播放页用，也给音乐播放器的第三页（封面 / 歌词 / B 站视频）用。
 *
 * [showTopBar] 为 false 时不画返回、标题、评论、三连这些覆盖层——它们由外层播放器顶栏负责；
 * [active] 为 false 时只暂停不取流，避免在滑到封面或歌词页时偷偷下载、出声。
 */
@Composable
internal fun BiliVideoContent(
    bvid: String,
    cid: String,
    name: String,
    nav: NavController,
    onBack: (() -> Unit)? = null,
    showTopBar: Boolean = true,
    active: Boolean = true,
    preload: Boolean = false,
    session: BiliVideoSession = remember(bvid, cid) { BiliVideoSession() },
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var retryTick by remember(bvid, cid) { mutableStateOf(0) }
    // DASH 的 AV1/HEVC 轨在部分手机硬解失败时，回退到 durl 渐进 MP4（音画一体）。
    var progressive by remember(bvid, cid) { mutableStateOf(false) }
    var streams by remember(bvid, cid, retryTick, progressive) { mutableStateOf<BiliVideoStreams?>(null) }
    var error by remember(bvid, cid, retryTick, progressive) { mutableStateOf<String?>(null) }
    val loading = streams == null && error == null
    val requested = active || preload
    LaunchedEffect(bvid, cid, retryTick, progressive, requested) {
        error = null
        if (!requested) {
            streams = null
            return@LaunchedEffect
        }
        val result = session.resolve(bvid, cid, progressive)
        if (result == null) error = context.getString(R.string.bili_video_load_fail)
        else streams = result
    }
    if (!active) {
        Box(modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            if (preload) InlineLoader(color = Color.White)
        }
        return
    }
    var fallback by remember(bvid, cid, retryTick) { mutableStateOf<VideoResume?>(null) }
    var preview by remember(streams) { mutableStateOf<PreviewSource?>(null) }
    var controlsVisible by remember(streams) { mutableStateOf(true) }
    val inPip = PictureInPictureState.isInPip
    var mvInfo by remember(bvid) { mutableStateOf<top.aryun.cloudmusic.core.net.BiliVideoInfo?>(null) }
    var savedMv by remember(bvid) { mutableStateOf(MvFavorites.isFavorite(AppGraph.store, bvid)) }

    // 进出这个页面各建各的播放器，退出即释放
    val upscale = false
    val player = remember(bvid, cid, upscale) {
        ExoPlayer.Builder(context).build().apply {
            if (upscale) setVideoEffects(listOf(VideoUpscale))
        }
    }
    DisposableEffect(player) {
        onDispose {
            if (player.currentMediaItem != null) {
                session.position = if (player.playbackState == Player.STATE_ENDED) 0L else player.currentPosition
            }
            player.release()
        }
    }
    DisposableEffect(player, progressive) {
        val listener = object : Player.Listener {
            override fun onPlayerError(playbackError: PlaybackException) {
                if (upscale) player.recoverUpscale(context, playbackError)?.let {
                    fallback = it
                    return
                }
                if (!progressive) {
                    // 第一次失败先自动换渐进流；仍失败才把错误显示给用户。
                    session.position = player.currentPosition
                    progressive = true
                } else {
                    error = playbackError.message
                        ?: context.getString(R.string.bili_video_load_fail)
                }
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(player) { PlayerController.pause() }

    LaunchedEffect(bvid) {
        mvInfo = runCatching { BiliApi.videoInfo(bvid) }.getOrNull()
        savedMv = MvFavorites.isFavorite(AppGraph.store, bvid)
    }

    // 直链到手后组装音画两路并开播；数据源带上 B 站 CDN 要求的 Referer / UA，否则 403
    LaunchedEffect(streams, player) {
        val s = streams ?: return@LaunchedEffect
        val factory = DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(PlaybackService.BILI_REQUEST_HEADERS)
        val item = MediaItem.Builder().setUri(s.videoUrl)
            .setMimeType(s.videoMime.ifBlank { "video/mp4" }).build()
        preview = PreviewSource(item, factory)
        val video = ProgressiveMediaSource.Factory(factory).createMediaSource(item)
        val mediaSource = if (s.audioUrl.isBlank()) {
            // durl 兜底的整条 MP4 自带音轨
            video
        } else {
            MergingMediaSource(
                video,
                ProgressiveMediaSource.Factory(factory)
                    .createMediaSource(
                        MediaItem.Builder().setUri(s.audioUrl).setMimeType("audio/mp4").build(),
                    ),
            )
        }
        player.setMediaSource(mediaSource, fallback?.position ?: session.position)
        player.prepare()
        player.playWhenReady = fallback?.playing ?: true
    }

    fun toggleMvFavorite() {
        if (bvid.isBlank()) return
        val info = mvInfo
        val favorite = MvFavorite(
            bvid = bvid,
            aid = info?.aid ?: 0L,
            title = info?.title.orEmpty().ifBlank { name },
            cover = info?.cover.orEmpty(),
            ownerName = info?.ownerName.orEmpty(),
            ownerMid = info?.ownerMid ?: 0L,
            durationSec = info?.durationSec ?: 0,
        )
        savedMv = MvFavorites.toggle(AppGraph.store, favorite)
        Toast.makeText(
            context,
            context.getString(
                if (savedMv) R.string.my_mv_favorited else R.string.my_mv_unfavorited,
            ),
            Toast.LENGTH_SHORT,
        ).show()
    }

    Box(modifier.fillMaxSize().background(Color.Black)) {
        when {
            loading -> InlineLoader(
                color = Color.White,
                modifier = Modifier.align(Alignment.Center),
            )

            error != null -> Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(error.orEmpty(), color = Color.White, modifier = Modifier.padding(horizontal = 32.dp))
                TextButton(onClick = { retryTick++ }) { Text(stringResource(R.string.bili_retry)) }
            }

            else -> VideoPlayer(
                player = player,
                preview = preview,
                embedded = !showTopBar,
                applyInsets = showTopBar,
                onVisibilityChange = { controlsVisible = it },
            )
        }

        // 顶部：返回 + 投稿标题，盖在画面上
        if (showTopBar && !inPip && controlsVisible) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
            IconButton(onClick = { onBack?.invoke() }) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.bili_back),
                    tint = Color.White,
                )
            }
            Text(
                name.ifBlank { stringResource(R.string.bili_video_title_fallback) },
                color = Color.White,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
            )
            // 本地收藏 MV（E-cells 的「收藏的 MV」）：不依赖 B 站账号。
            IconButton(onClick = { toggleMvFavorite() }) {
                Icon(
                    if (savedMv) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = stringResource(
                        if (savedMv) R.string.my_mv_unfavorite else R.string.my_mv_favorite,
                    ),
                    tint = Color.White,
                )
            }
            // 评论入口
            IconButton(onClick = {
                nav.navigate(Routes.biliComments(bvid, name))
            }) {
                Icon(
                    Icons.Outlined.ChatBubbleOutline,
                    contentDescription = stringResource(R.string.bili_video_comment),
                    tint = Color.White,
                )
            }
                // 一键三连
                BiliQuadButton(
                    bvid = bvid,
                    nav = nav,
                    title = name,
                    tint = Color.White,
                )
            }
        }
        if (!showTopBar && !inPip && controlsVisible) {
            IconButton(
                onClick = { toggleMvFavorite() },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .background(Color.Black.copy(alpha = 0.35f), CircleShape),
            ) {
                Icon(
                    if (savedMv) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = stringResource(
                        if (savedMv) R.string.my_mv_unfavorite else R.string.my_mv_favorite,
                    ),
                    tint = Color.White,
                )
            }
        }
    }
}
