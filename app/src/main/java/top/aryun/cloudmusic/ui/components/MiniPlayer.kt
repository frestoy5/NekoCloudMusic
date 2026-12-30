package top.aryun.cloudmusic.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import top.aryun.cloudmusic.ui.widgets.FilledIconButton
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.IconButton
import androidx.compose.material3.MaterialTheme
import top.aryun.cloudmusic.ui.widgets.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.player.PlayerController
import top.aryun.cloudmusic.ui.LocalWideLayout

/** 迷你播放器和底部导航独立布局，确保无底栏的页面仍可避开系统手势区。 */
@Composable
internal fun MiniPlayer(
    sheet: PlayerSheetState,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by PlayerController.state.collectAsStateWithLifecycle()
    val song = state.current ?: return

    val target =
        if (state.durationMs > 0) (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f)
        else 0f
    val progress by animateFloatAsState(targetValue = target, label = "miniProgress")

    Surface(
        modifier = modifier
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .onGloballyPositioned { sheet.card = it.playerBounds() }
            .then(if (LocalWideLayout.current) Modifier else sheet.dragModifier())
            .graphicsLayer { alpha = (1f - sheet.progress * 3f).coerceAtLeast(0f) },
        onClick = onExpand,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 2.dp,
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .onGloballyPositioned { sheet.thumbnail = it.playerBounds() }
                        .graphicsLayer { alpha = if (sheet.progress == 0f) 1f else 0f }
                        .clip(RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (song.cover.isBlank()) {
                        Icon(Icons.Filled.MusicNote, contentDescription = null)
                    } else {
                        CoilImage(song.cover, song.name, Modifier.fillMaxSize())
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        song.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        song.artist,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state.error != null) {
                    Text(
                        "!",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                FilledIconButton(onClick = { PlayerController.togglePlay() }) {
                    Icon(
                        if (state.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (state.playing) {
                            stringResource(R.string.cmp_pause)
                        } else {
                            stringResource(R.string.cmp_play)
                        },
                    )
                }
                IconButton(onClick = { PlayerController.next() }) {
                    Icon(Icons.Filled.SkipNext, contentDescription = stringResource(R.string.cmp_next))
                }
            }
            WaveProgress(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 8.dp),
                moving = state.playing,
            )
        }
    }
}

/** 简单封面图（避免在多处重复 AsyncImage 配置）。 */
@Composable
fun CoilImage(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant)) {
        if (url.isNotBlank()) {
            coil3.compose.AsyncImage(
                model = url,
                contentDescription = contentDescription,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
