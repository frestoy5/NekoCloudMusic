package top.aryun.cloudmusic.ui.screen

import android.graphics.Rect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.ui.components.InlineLoader
import top.aryun.cloudmusic.ui.components.formatDuration
import top.aryun.cloudmusic.util.PictureInPictureState

internal fun videoSpeedLabel(rate: Float) = rate.toString().removeSuffix(".0") + "×"

internal fun videoSeekTarget(start: Long, fraction: Float, duration: Long): Long {
    val span = duration.coerceIn(0L, 120_000L)
    return (start + (span * fraction).toLong()).coerceIn(0L, duration.coerceAtLeast(0L))
}

private fun ExoPlayer.displaySize(): VideoSize {
    val current = videoSize
    if (current.width > 0 && current.height > 0) return current
    val format = videoFormat ?: return current
    if (format.width <= 0 || format.height <= 0) return current
    return if (format.rotationDegrees == 90 || format.rotationDegrees == 270) {
        VideoSize(format.height, format.width, 1f / format.pixelWidthHeightRatio)
    } else {
        VideoSize(format.width, format.height, format.pixelWidthHeightRatio)
    }
}

@Composable
internal fun VideoPlayer(
    player: ExoPlayer,
    preview: PreviewSource?,
    resizeMode: Int = AspectRatioFrameLayout.RESIZE_MODE_FIT,
    embedded: Boolean = false,
    applyInsets: Boolean = false,
    onFullscreen: (() -> Unit)? = null,
    onVisibilityChange: (Boolean) -> Unit,
    overlay: @Composable () -> Unit = {},
) = key(player) {
    val store = AppGraph.videoControls
    val revision by store.settingsRevision.collectAsStateWithLifecycle()
    val holdRate = remember(revision) { store.holdSpeed.takeIf { store.longPressSpeed } }
    val swipe = remember(revision) { store.gestureSeek } && !embedded
    val previews = remember(revision) { store.seekPreview }
    val autoPip = remember(revision) { store.autoPip }
    val inPip = PictureInPictureState.isInPip
    var bounds by remember { mutableStateOf<Rect?>(null) }
    var videoSize by remember { mutableStateOf(player.displaySize()) }
    var playing by remember { mutableStateOf(player.isPlaying) }
    var buffering by remember { mutableStateOf(false) }
    var duration by remember { mutableLongStateOf(0L) }
    var position by remember { mutableLongStateOf(player.currentPosition) }
    var seeking by remember { mutableStateOf<Long?>(null) }
    var original by remember { mutableStateOf<PlaybackParameters?>(null) }
    var visible by remember { mutableStateOf(true) }
    var interaction by remember { mutableIntStateOf(0) }
    var feedback by remember { mutableStateOf<String?>(null) }
    val haptic = LocalHapticFeedback.current
    val controls = visible && !inPip && original == null
    val pip = rememberVideoPip(player, videoSize, bounds, autoPip && playing)
    fun refresh() {
        videoSize = player.displaySize()
        playing = player.isPlaying
        buffering = player.playbackState == Player.STATE_BUFFERING
        duration = if (player.isCurrentMediaItemSeekable) player.duration.coerceAtLeast(0L) else 0L
        position = player.currentPosition.coerceIn(0L, duration)
    }
    fun togglePlayback() {
        interaction++
        if (player.playWhenReady && player.playbackState != Player.STATE_ENDED) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
            player.play()
        }
    }
    fun seekTo(target: Long) {
        if (duration > 0L) {
            position = target.coerceIn(0L, duration)
            player.seekTo(position)
        }
        seeking = null
        interaction++
    }
    fun restoreSpeed() {
        original?.let { player.playbackParameters = it }
        original = null
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                refresh()
                if (player.playbackState == Player.STATE_ENDED || player.playerError != null ||
                    (events.contains(Player.EVENT_PLAY_WHEN_READY_CHANGED) && !player.playWhenReady)
                ) {
                    restoreSpeed()
                    visible = true
                }
            }
        }
        refresh()
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            restoreSpeed()
        }
    }
    LaunchedEffect(controls) { onVisibilityChange(controls) }
    LaunchedEffect(inPip) {
        if (inPip) {
            restoreSpeed()
            seeking = null
        }
    }
    LaunchedEffect(controls, playing) {
        while (controls && playing) {
            position = player.currentPosition.coerceIn(0L, duration)
            delay(200)
        }
    }
    LaunchedEffect(controls, playing, seeking != null, interaction) {
        if (controls && playing && seeking == null) {
            delay(3400)
            visible = false
        }
    }
    LaunchedEffect(feedback, interaction) {
        if (feedback != null) {
            delay(620)
            feedback = null
        }
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().onGloballyPositioned {
            if (!inPip) {
                val r = it.boundsInWindow()
                bounds = Rect(r.left.toInt(), r.top.toInt(), r.right.toInt(), r.bottom.toInt())
            }
        },
    ) {
        AndroidView(
            factory = { context ->
                PlayerView(context).apply {
                    useController = false
                    setEnableComposeSurfaceSyncWorkaround(true)
                    this.player = player
                }
            },
            update = {
                it.resizeMode = if (inPip) AspectRatioFrameLayout.RESIZE_MODE_FIT else resizeMode
                it.keepScreenOn = playing
                if (player.videoSize == VideoSize.UNKNOWN && videoSize.height > 0) {
                    it.findViewById<AspectRatioFrameLayout>(androidx.media3.ui.R.id.exo_content_frame)
                        ?.setAspectRatio(videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height)
                }
            },
            onRelease = { it.player = null },
            modifier = Modifier.fillMaxSize(),
        )
        if (inPip) return@BoxWithConstraints
        overlay()
        Box(
            Modifier.fillMaxSize()
                .pointerInput(holdRate) {
                    detectTapGestures(
                        onTap = { visible = !visible },
                        onDoubleTap = { tap ->
                            val jump = when {
                                tap.x < size.width / 3f -> -10_000L
                                tap.x > size.width * 2f / 3f -> 10_000L
                                else -> 0L
                            }
                            if (duration > 0 && jump != 0L) {
                                seekTo(player.currentPosition + jump)
                                feedback = if (jump > 0) "+10 s" else "−10 s"
                            } else {
                                togglePlayback()
                            }
                        },
                        onLongPress = {
                            if (holdRate != null && player.isPlaying) {
                                original = player.playbackParameters
                                player.setPlaybackSpeed(holdRate)
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        },
                        onPress = {
                            try {
                                tryAwaitRelease()
                            } finally {
                                restoreSpeed()
                            }
                        },
                    )
                }
                .pointerInput(swipe, duration) {
                    if (!swipe || duration <= 0L) return@pointerInput
                    var start = 0L
                    var distance = 0f
                    detectHorizontalDragGestures(
                        onDragStart = {
                            start = player.currentPosition
                            distance = 0f
                            visible = true
                        },
                        onHorizontalDrag = { change, delta ->
                            change.consume()
                            distance += delta
                            seeking = videoSeekTarget(start, distance / size.width, duration)
                        },
                        onDragEnd = { seeking?.let { seekTo(it) } },
                        onDragCancel = { seeking = null },
                    )
                },
        )
        if (buffering && seeking == null) InlineLoader(Modifier.align(Alignment.Center), Color.White)
        val badge = if (original != null && holdRate != null) videoSpeedLabel(holdRate) else feedback
        if (badge != null && seeking == null) {
            Surface(
                modifier = Modifier.align(Alignment.Center),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(
                    badge,
                    Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        val wide = maxWidth >= 500.dp
        val previewWidth = minOf(168.dp, (maxHeight - 108.dp).coerceAtLeast(0.dp) * 16 / 9)
        val travel = (maxWidth - maxOf(96.dp, previewWidth) - 32.dp).coerceAtLeast(0.dp)
        val fraction = (seeking ?: position).toFloat() / duration.coerceAtLeast(1L)
        val label = stringResource(R.string.pl_progress)
        AnimatedVisibility(
            visible = controls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                Modifier.fillMaxWidth().then(if (applyInsets) Modifier.navigationBarsPadding() else Modifier),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                seeking?.let { target ->
                    VideoPreview(
                        source = preview.takeIf { previews && previewWidth >= 80.dp },
                        position = target,
                        width = previewWidth,
                        modifier = Modifier.offset(x = travel * (fraction - 0.5f)).padding(bottom = 4.dp),
                    )
                }
                Row(
                    Modifier.fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f))))
                        .padding(start = 6.dp, end = 6.dp, top = 12.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val pause = playing || (buffering && player.playWhenReady)
                    FilledIconButton(
                        onClick = { togglePlayback() },
                        shape = if (pause) RoundedCornerShape(14.dp) else CircleShape,
                    ) {
                        Icon(
                            if (pause) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            stringResource(if (pause) R.string.pl_pause else R.string.pl_play),
                        )
                    }
                    if (wide) {
                        IconButton(onClick = { seekTo(position - 10_000L) }, enabled = duration > 0) {
                            Icon(Icons.Rounded.Replay10, stringResource(R.string.video_back), tint = Color.White)
                        }
                        IconButton(onClick = { seekTo(position + 10_000L) }, enabled = duration > 0) {
                            Icon(Icons.Rounded.Forward10, stringResource(R.string.video_forward), tint = Color.White)
                        }
                    }
                    Text(formatDuration(seeking ?: position), color = Color.White, style = MaterialTheme.typography.labelMedium)
                    ExpressiveSeekSlider(
                        value = fraction.coerceIn(0f, 1f),
                        onValueChange = { seeking = (it * duration).toLong().coerceIn(0L, duration) },
                        onValueChangeFinished = { seeking?.let { seekTo(it) } },
                        enabled = duration > 0L,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp).semantics { contentDescription = label },
                        ink = Color.White,
                        waving = playing && seeking == null,
                    )
                    Text(formatDuration(duration), color = Color.White, style = MaterialTheme.typography.labelMedium)
                    if (pip != null) {
                        IconButton(onClick = pip) {
                            Icon(Icons.Rounded.PictureInPictureAlt, stringResource(R.string.live_pip), tint = Color.White)
                        }
                    }
                    if (onFullscreen != null) {
                        IconButton(onClick = onFullscreen) {
                            Icon(Icons.Rounded.Fullscreen, stringResource(R.string.anime_player_fullscreen), tint = Color.White)
                        }
                    }
                }
            }
        }
    }
}
