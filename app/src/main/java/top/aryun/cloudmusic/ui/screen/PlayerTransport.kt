@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package top.aryun.cloudmusic.ui.screen

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay30
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.player.PlayState
import top.aryun.cloudmusic.player.PlayerController
import top.aryun.cloudmusic.ui.components.SongRow
import top.aryun.cloudmusic.ui.components.formatDuration
import top.aryun.cloudmusic.ui.theme.AppTheme
import top.aryun.cloudmusic.ui.widgets.IconButton
import top.aryun.cloudmusic.ui.widgets.ModalBottomSheet

private data class TransportColors(
    val primary: Color,
    val onPrimary: Color,
    val tonal: Color,
    val surface: Color,
    val chip: Color,
    val ink: Color,
)

private val lightTransport = TransportColors(
    Color(0xFF6750A4), Color.White, Color(0xFFEADDFF),
    Color.White, Color(0xFFE2DCE5), Color(0xFF49454F),
)

private val darkTransport = TransportColors(
    Color(0xFFD0BCFF), Color(0xFF381E72), Color(0xFF493B62),
    Color(0xFF322E39), Color(0xFF3B3542), Color(0xFFE6E0E9),
)

@Composable
internal fun PlayerTransport(state: PlayState, compact: Boolean, onCast: () -> Unit) {
    val colors = if (AppTheme.isDark()) darkTransport else lightTransport
    var showQueue by remember { mutableStateOf(false) }
    if (showQueue) QueueSheet(state) { showQueue = false }

    SeekRow(state, colors.ink)
    Spacer(Modifier.height(if (compact) 2.dp else 18.dp))
    PlaybackButtons(state, colors, compact)
    Spacer(Modifier.height(if (compact) 8.dp else 32.dp))
    VolumeButtons(state.volume, colors, compact)
    state.error?.let {
        Text(
            it,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
    Spacer(Modifier.height(if (compact) 4.dp else 36.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TransportChip(Icons.Rounded.Speaker, stringResource(R.string.pl_output_default), colors, onCast)
        TransportChip(Icons.AutoMirrored.Rounded.PlaylistPlay, stringResource(R.string.pl_queue), colors) {
            showQueue = true
        }
    }
    if (!compact) Spacer(Modifier.height(8.dp))
}

@Composable
private fun SeekRow(state: PlayState, ink: Color) {
    var seeking by remember(state.current?.key) { mutableStateOf<Float?>(null) }
    val duration = state.durationMs.coerceAtLeast(0L)
    val position = state.positionMs.coerceIn(0L, duration)
    val fraction = seeking ?: (position.toFloat() / duration.coerceAtLeast(1L))
    val label = stringResource(R.string.pl_progress)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            formatDuration(seeking?.let { (it * duration).toLong() } ?: position),
            style = MaterialTheme.typography.labelLarge,
            color = ink,
        )
        ExpressiveSeekSlider(
            value = fraction,
            onValueChange = { seeking = it },
            onValueChangeFinished = {
                seeking?.let { PlayerController.seekTo((it * duration).toLong()) }
                seeking = null
            },
            enabled = duration > 0L,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp).semantics { contentDescription = label },
            ink = ink,
            waving = state.playing && seeking == null,
        )
        Text(formatDuration(duration), style = MaterialTheme.typography.labelLarge, color = ink)
    }
}

@Composable
internal fun ExpressiveSeekSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    enabled: Boolean,
    modifier: Modifier,
    ink: Color,
    waving: Boolean,
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        enabled = enabled,
        modifier = modifier,
        thumb = {
            Box(Modifier.width(4.dp).height(22.dp).background(ink, CircleShape))
        },
        track = { slider ->
            BoxWithConstraints(Modifier.fillMaxWidth().clearAndSetSemantics { }) {
                val inset = 6.dp / maxWidth.coerceAtLeast(12.dp)
                LinearWavyProgressIndicator(
                    progress = { (slider.value - inset).coerceAtLeast(0f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = ink,
                    trackColor = ink.copy(alpha = 0.24f),
                    gapSize = 12.dp,
                    stopSize = 0.dp,
                    amplitude = { 0.8f },
                    wavelength = 38.dp,
                    waveSpeed = if (waving) 28.dp else 0.dp,
                )
            }
        },
    )
}

private class ButtonPress {
    val source = MutableInteractionSource()
    val amount = Animatable(0f)
}

@Composable
private fun rememberButtonPress(): ButtonPress {
    val press = remember { ButtonPress() }
    LaunchedEffect(press) {
        press.source.interactions.collectLatest { interaction ->
            when (interaction) {
                is PressInteraction.Press -> press.amount.animateTo(1f, tween(105))
                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    if (interaction is PressInteraction.Release && press.amount.value < 0.85f) {
                        press.amount.animateTo(1f, tween(75))
                    }
                    press.amount.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = 480f))
                }
            }
        }
    }
    return press
}

@Composable
private fun MorphButton(
    press: ButtonPress,
    icon: ImageVector,
    label: String,
    background: Color,
    tint: Color,
    modifier: Modifier,
    pill: Boolean = false,
    readout: String? = null,
    longLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val amount = press.amount.value.coerceIn(0f, 1f)
    val corner = if (pill) 50f - 28f * amount else 29f + 21f * amount
    Box(
        modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(corner.roundToInt()))
            .background(background)
            .combinedClickable(
                interactionSource = press.source,
                indication = ripple(color = tint),
                role = Role.Button,
                onLongClickLabel = longLabel,
                onLongClick = onLongClick,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Crossfade(icon, animationSpec = tween(140), label = "transportIcon") {
                Icon(it, label, tint = tint, modifier = Modifier.size(if (pill) 22.dp else 30.dp))
            }
            if (readout != null) {
                Text(readout, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
            }
        }
    }
}

@Composable
private fun PlaybackButtons(state: PlayState, colors: TransportColors, compact: Boolean) {
    val back = rememberButtonPress()
    val play = rememberButtonPress()
    val forward = rememberButtonPress()
    Row(
        Modifier.fillMaxWidth().height(if (compact) 62.dp else 96.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MorphButton(
            back, Icons.Rounded.Replay30, stringResource(R.string.pl_rewind_30), colors.tonal, colors.ink,
            Modifier.weight(1f + 0.34f * back.amount.value),
            longLabel = stringResource(R.string.pl_prev),
            onLongClick = PlayerController::prev,
        ) {
            PlayerController.seekTo((state.positionMs - 30_000L).coerceAtLeast(0L))
        }
        MorphButton(
            play, if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            stringResource(if (state.playing) R.string.pl_pause else R.string.pl_play),
            colors.primary, colors.onPrimary,
            Modifier.weight(1.33f + 0.42f * play.amount.value),
            onClick = PlayerController::togglePlay,
        )
        MorphButton(
            forward, Icons.Rounded.Forward30, stringResource(R.string.pl_forward_30), colors.tonal, colors.ink,
            Modifier.weight(1f + 0.34f * forward.amount.value),
            longLabel = stringResource(R.string.pl_next),
            onLongClick = PlayerController::next,
        ) {
            if (state.durationMs > 0) {
                PlayerController.seekTo((state.positionMs + 30_000L).coerceAtMost(state.durationMs))
            }
        }
    }
}

@Composable
private fun VolumeButtons(volume: Float, colors: TransportColors, compact: Boolean) {
    val mute = rememberButtonPress()
    val lower = rememberButtonPress()
    val raise = rememberButtonPress()
    val height = if (compact) 48.dp else 56.dp
    var feedback by remember { mutableStateOf(0) }
    LaunchedEffect(feedback) {
        if (feedback != 0) {
            delay(1100)
            feedback = 0
        }
    }
    Row(
        Modifier.fillMaxWidth().height(height),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val muted = volume == 0f
        MorphButton(
            mute, Icons.AutoMirrored.Rounded.VolumeOff, stringResource(if (muted) R.string.pl_unmute else R.string.pl_mute),
            if (muted) colors.primary else colors.surface,
            if (muted) colors.onPrimary else colors.primary,
            Modifier.width(height + 14.dp * mute.amount.value),
            pill = true,
        ) {
            PlayerController.toggleMute()
            feedback++
        }
        MorphButton(
            lower, Icons.AutoMirrored.Rounded.VolumeDown, stringResource(R.string.pl_volume_down), colors.surface, colors.primary,
            Modifier.weight(1f + 0.36f * lower.amount.value),
            pill = true,
        ) {
            PlayerController.adjustVolume(-1)
            feedback++
        }
        MorphButton(
            raise, Icons.AutoMirrored.Rounded.VolumeUp, stringResource(R.string.pl_volume_up), colors.surface, colors.primary,
            Modifier.weight(1f + 0.36f * raise.amount.value),
            pill = true,
            readout = if (feedback != 0) "${(volume * 100f).roundToInt()}%" else null,
        ) {
            PlayerController.adjustVolume(1)
            feedback++
        }
    }
}

@Composable
private fun TransportChip(icon: ImageVector, label: String, colors: TransportColors, onClick: () -> Unit) {
    Row(
        Modifier
            .heightIn(min = 48.dp)
            .widthIn(max = 160.dp)
            .padding(vertical = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.chip)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, tint = colors.ink, modifier = Modifier.size(18.dp))
        Text(label, color = colors.ink, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun QueueSheet(state: PlayState, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.pl_queue), style = MaterialTheme.typography.titleLarge)
            state.current?.let {
                SourceBadge(it.source, state.currentSource, state.fromCache, Modifier.weight(1f))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            val colors = MaterialTheme.colorScheme
            IconButton(onClick = PlayerController::toggleShuffle) {
                Icon(
                    Icons.Rounded.Shuffle, stringResource(R.string.pl_shuffle),
                    tint = if (state.shuffle) colors.primary else colors.onSurfaceVariant,
                )
            }
            IconButton(onClick = PlayerController::prev) {
                Icon(Icons.Rounded.SkipPrevious, stringResource(R.string.pl_prev))
            }
            IconButton(onClick = PlayerController::next) {
                Icon(Icons.Rounded.SkipNext, stringResource(R.string.pl_next))
            }
            IconButton(onClick = PlayerController::cycleRepeatMode) {
                Icon(
                    if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    stringResource(
                        when (state.repeatMode) {
                            Player.REPEAT_MODE_ONE -> R.string.pl_repeat_one
                            Player.REPEAT_MODE_ALL -> R.string.pl_repeat_all
                            else -> R.string.pl_repeat_off
                        },
                    ),
                    tint = if (state.repeatMode == Player.REPEAT_MODE_OFF) colors.onSurfaceVariant else colors.primary,
                )
            }
        }
        val list = rememberLazyListState(initialFirstVisibleItemIndex = state.index.coerceAtLeast(0))
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 440.dp), state = list) {
            itemsIndexed(state.queue) { index, song ->
                SongRow(
                    song = song,
                    position = index,
                    count = state.queue.size,
                    showCover = true,
                    playing = index == state.index,
                    onClick = {
                        PlayerController.selectQueueItem(index)
                        onDismiss()
                    },
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
