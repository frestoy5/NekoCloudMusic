package top.aryun.cloudmusic.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import top.aryun.cloudmusic.ui.widgets.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import top.aryun.cloudmusic.ui.widgets.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.player.DlnaCaster
import top.aryun.cloudmusic.player.DlnaDevice
import top.aryun.cloudmusic.player.PlayerController

/**
 * DLNA 投屏对话框：自动搜索 MediaRenderer，点击设备把当前歌曲直链交给它播放。
 * 本地播放器在投屏成功后暂停；停止投屏只发 AVTransport Stop，不自动恢复本地进度。
 */
@Composable
fun DlnaCastDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by PlayerController.state.collectAsStateWithLifecycle()
    val mediaUrl by PlayerController.currentMediaUrlFlow.collectAsStateWithLifecycle()
    val song = state.current

    var devices by remember { mutableStateOf<List<DlnaDevice>?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var casting by remember { mutableStateOf<DlnaDevice?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    fun scan() {
        if (scanning) return
        scanning = true
        devices = null
        scope.launch {
            devices = DlnaCaster.discover(context)
            scanning = false
        }
    }

    LaunchedEffect(Unit) { scan() }

    fun castTo(device: DlnaDevice) {
        val url = mediaUrl
        if (url.isNullOrBlank()) {
            message = context.getString(R.string.pl_dlna_no_url)
            return
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            message = context.getString(R.string.pl_dlna_unsupported_url)
            return
        }
        casting = device
        message = null
        scope.launch {
            val result = DlnaCaster.cast(
                device = device,
                mediaUrl = url,
                title = song?.name.orEmpty(),
                artist = song?.artist.orEmpty(),
            )
            if (result.isSuccess) {
                runCatching { PlayerController.pause() }
                message = context.getString(R.string.pl_dlna_casting, device.name)
            } else {
                casting = null
                message = context.getString(
                    R.string.pl_dlna_cast_failed,
                    result.exceptionOrNull()?.message ?: "",
                )
            }
        }
    }

    fun stopCast() {
        val device = casting ?: return
        scope.launch {
            val result = DlnaCaster.stop(device)
            if (result.isSuccess) {
                casting = null
                message = context.getString(R.string.pl_dlna_stop_done)
            } else {
                message = context.getString(
                    R.string.pl_dlna_stop_failed,
                    result.exceptionOrNull()?.message ?: "",
                )
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pl_dlna_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val url = mediaUrl
                if (casting == null && (url.isNullOrBlank() || !url.startsWith("http"))) {
                    Text(
                        stringResource(
                            if (url.isNullOrBlank()) R.string.pl_dlna_no_url
                            else R.string.pl_dlna_unsupported_url,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Text(
                    stringResource(R.string.pl_dlna_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val active = casting
                if (active != null) {
                    Text(stringResource(R.string.pl_dlna_casting, active.name))
                    TextButton(
                        onClick = { stopCast() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            stringResource(R.string.pl_dlna_stop),
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                } else {
                    when {
                        scanning -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            InlineLoader(Modifier.size(18.dp))
                            Text(stringResource(R.string.pl_dlna_searching))
                        }
                        devices == null -> Text(stringResource(R.string.pl_dlna_searching))
                        devices!!.isEmpty() -> Text(stringResource(R.string.pl_dlna_empty))
                        else -> LazyColumn(Modifier.heightIn(max = 300.dp)) {
                            items(devices!!) { device ->
                                TextButton(
                                    onClick = { castTo(device) },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(device.name, modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }
                    TextButton(
                        onClick = { scan() },
                        enabled = !scanning,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            stringResource(R.string.pl_dlna_rescan),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                message?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (casting != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.acc_close)) }
        },
    )
}
