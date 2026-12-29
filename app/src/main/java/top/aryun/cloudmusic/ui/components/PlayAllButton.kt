package top.aryun.cloudmusic.ui.components

import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import top.aryun.cloudmusic.ui.theme.AppTheme
import top.yukonga.miuix.kmp.basic.Button as MiButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiButtonDefaults
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import top.aryun.cloudmusic.ui.widgets.IconButton
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import top.aryun.cloudmusic.ui.widgets.DropdownMenu
import top.aryun.cloudmusic.ui.widgets.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import top.aryun.cloudmusic.ui.theme.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.model.Song
import top.aryun.cloudmusic.player.PlayerController

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlayAllButton(
    songs: List<Song>,
    colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    onPlay: (List<Song>) -> Unit,
) {
    val context = LocalContext.current
    val playback = PlayerController.state.collectAsStateWithLifecycle()
    val canAppend by remember(playback) {
        derivedStateOf { playback.value.queue.isNotEmpty() && !playback.value.preparing }
    }
    val density = LocalDensity.current
    var buttonWidth by remember { mutableStateOf(0.dp) }
    val hasOptions = songs.size > 1 || (songs.isNotEmpty() && canAppend)
    var expanded by remember(songs, hasOptions) { mutableStateOf(false) }
    val rotation = animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "playOptions",
    )
    Box {
        if (AppTheme.miuix) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MiButton(
                    onClick = { onPlay(songs) },
                    enabled = songs.isNotEmpty(),
                    minHeight = 34.dp,
                    cornerRadius = 17.dp,
                    insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = MiButtonDefaults.buttonColorsPrimary(),
                ) {
                    val color = if (songs.isNotEmpty()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size(16.dp), tint = color)
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.lib_play_all), style = MaterialTheme.typography.bodyMedium, color = color, maxLines = 1)
                }
                if (hasOptions) {
                    IconButton(onClick = { expanded = !expanded }) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            stringResource(R.string.play_options),
                            Modifier.size(16.dp).graphicsLayer { rotationZ = 90f + rotation.value },
                        )
                    }
                }
            }
        } else SplitButtonLayout(
            modifier = Modifier.onSizeChanged { buttonWidth = with(density) { it.width.toDp() } },
            leadingButton = {
                SplitButtonDefaults.LeadingButton(
                    onClick = { onPlay(songs) },
                    enabled = songs.isNotEmpty(),
                    colors = colors,
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size(SplitButtonDefaults.LeadingIconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.lib_play_all), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            trailingButton = {
                SplitButtonDefaults.TrailingButton(
                    enabled = hasOptions,
                    checked = expanded,
                    onCheckedChange = { expanded = it },
                    colors = colors,
                ) {
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        stringResource(R.string.play_options),
                        Modifier.size(SplitButtonDefaults.TrailingIconSize).graphicsLayer {
                            rotationZ = rotation.value
                        },
                    )
                }
            },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.widthIn(min = buttonWidth),
            shape = MaterialTheme.shapes.large,
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.play_shuffled)) },
                leadingIcon = { Icon(Icons.Rounded.Shuffle, null) },
                enabled = songs.size > 1,
                onClick = {
                    expanded = false
                    onPlay(songs.shuffled())
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.play_append)) },
                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null) },
                enabled = canAppend,
                onClick = {
                    expanded = false
                    val message = when (val added = PlayerController.append(songs)) {
                        null -> context.getString(R.string.play_append_failed)
                        0 -> context.getString(R.string.play_already_queued)
                        else -> context.getString(R.string.play_appended, added)
                    }
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                },
            )
        }
    }
}
