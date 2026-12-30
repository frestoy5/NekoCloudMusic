package top.aryun.cloudmusic.ui.screen

import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.drop
import top.aryun.cloudmusic.ui.components.InlineLoader
import top.aryun.cloudmusic.ui.components.formatDuration

internal data class PreviewSource(val item: MediaItem, val factory: DataSource.Factory)

@Composable
internal fun VideoPreview(source: PreviewSource?, position: Long, width: Dp, modifier: Modifier) {
    val context = LocalContext.current
    val target by rememberUpdatedState(position)
    var failed by remember(source) { mutableStateOf(false) }
    var rendered by remember(source) { mutableStateOf(false) }
    var aspect by remember(source) { mutableStateOf(16f / 9f) }
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = 0.86f)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (source != null && !failed) {
            var preview by remember(source) { mutableStateOf<ExoPlayer?>(null) }
            LaunchedEffect(source) {
                delay(100)
                val player = runCatching {
                    ExoPlayer.Builder(context)
                        .setMediaSourceFactory(DefaultMediaSourceFactory(source.factory))
                        .setLoadControl(
                            DefaultLoadControl.Builder().setBufferDurationsMs(250, 750, 0, 0)
                                .setTargetBufferBytes(2 * 1024 * 1024).build(),
                        )
                        .build()
                }.getOrNull()
                if (player == null) {
                    failed = true
                    return@LaunchedEffect
                }
                preview = player
                try {
                    player.addListener(object : Player.Listener {
                        override fun onPlayerError(error: PlaybackException) { failed = true }
                        override fun onRenderedFirstFrame() { rendered = true }
                        override fun onVideoSizeChanged(size: VideoSize) {
                            if (size.width > 0 && size.height > 0) {
                                aspect = size.width * size.pixelWidthHeightRatio / size.height
                            }
                        }
                    })
                    player.volume = 0f
                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        .setForceLowestBitrate(true)
                        .build()
                    player.setSeekParameters(SeekParameters.CLOSEST_SYNC)
                    player.setMediaItem(source.item, target)
                    player.prepare()
                    snapshotFlow { target / 250 }.drop(1).conflate().collect {
                        player.seekTo(target)
                        delay(120)
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: RuntimeException) {
                    failed = true
                } finally {
                    player.release()
                }
            }
            Box(
                Modifier.size(width, width * 9 / 16).background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                preview?.let { player ->
                    AndroidView(
                        factory = { TextureView(it).also(player::setVideoTextureView) },
                        modifier = Modifier.aspectRatio(aspect),
                    )
                }
                if (!rendered) InlineLoader(Modifier.size(24.dp), Color.White)
            }
        }
        Text(
            formatDuration(position),
            Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}
