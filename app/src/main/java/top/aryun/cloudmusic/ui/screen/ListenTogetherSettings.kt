package top.aryun.cloudmusic.ui.screen

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.listentogether.invite.DEFAULT_LISTEN_TOGETHER_BASE_URL
import top.aryun.cloudmusic.listentogether.invite.parseListenTogetherInvite
import top.aryun.cloudmusic.listentogether.invite.resolveListenTogetherBaseUrl
import top.aryun.cloudmusic.listentogether.validation.validateListenTogetherNickname
import top.aryun.cloudmusic.ui.components.SegmentedGroup
import top.aryun.cloudmusic.ui.components.SettingBlockItem
import top.aryun.cloudmusic.ui.components.SettingNavWidget
import top.aryun.cloudmusic.ui.widgets.AlertDialog
import top.aryun.cloudmusic.ui.widgets.OutlinedTextField
import top.aryun.cloudmusic.ui.widgets.TextButton

/**
 * 设置 → 一起听：把 NeriPlayer 一起听设置页里的云端项目搬过来。
 * 加入房间、服务端地址（测试 / 保存 / 恢复默认）、默认昵称和重置身份。
 */
@Composable
internal fun ListenTogetherSettingsPanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = AppGraph.listenTogetherPrefs
    val session by AppGraph.listenTogether.sessionState.collectAsStateWithLifecycle()
    val workerBaseUrl by prefs.workerBaseUrl.collectAsStateWithLifecycle()
    val workerInput by prefs.workerBaseUrlInput.collectAsStateWithLifecycle()
    val nickname by prefs.nickname.collectAsStateWithLifecycle()
    val inRoom = !session.roomId.isNullOrBlank()

    var showJoin by remember { mutableStateOf(false) }
    var joinInput by remember { mutableStateOf("") }
    var joining by remember { mutableStateOf(false) }
    var showServer by remember { mutableStateOf(false) }
    var serverInput by remember(workerInput) { mutableStateOf(workerInput) }
    var serverMessage by remember { mutableStateOf<String?>(null) }
    var testing = remember { mutableStateOf(false) }
    var showNickname by remember { mutableStateOf(false) }
    var nicknameInput by remember(nickname) { mutableStateOf(nickname) }
    var showReset by remember { mutableStateOf(false) }

    SegmentedGroup(title = stringResource(R.string.set_lt_settings_title)) {
        item(key = "joinRoom") {
            SettingNavWidget(
                title = stringResource(R.string.lt_join_room),
                description = stringResource(
                    if (inRoom) R.string.set_lt_join_room_disabled else R.string.set_lt_join_room_desc,
                ),
                icon = Icons.Outlined.MeetingRoom,
                enabled = !inRoom,
                onClick = {
                    joinInput = ""
                    showJoin = true
                },
            )
        }
        item(key = "server") {
            SettingNavWidget(
                title = stringResource(R.string.lt_server),
                description = if (workerBaseUrl.isBlank()) {
                    stringResource(R.string.lt_server_default, DEFAULT_LISTEN_TOGETHER_BASE_URL)
                } else {
                    stringResource(R.string.lt_server_custom, workerBaseUrl)
                },
                icon = Icons.Outlined.Link,
                onClick = {
                    serverInput = workerInput
                    serverMessage = null
                    showServer = true
                },
            )
        }
        item(key = "nickname") {
            SettingNavWidget(
                title = stringResource(R.string.lt_nickname),
                description = when {
                    inRoom -> stringResource(R.string.set_lt_nickname_disabled)
                    nickname.isBlank() -> stringResource(R.string.set_lt_nickname_unset)
                    else -> nickname
                },
                icon = Icons.Outlined.FormatSize,
                enabled = !inRoom,
                onClick = {
                    nicknameInput = nickname
                    showNickname = true
                },
            )
        }
        item(key = "identity") {
            SettingNavWidget(
                title = stringResource(R.string.lt_reset_identity),
                description = stringResource(
                    if (inRoom) R.string.lt_leave_to_reset else R.string.set_lt_identity_desc,
                ),
                icon = Icons.Outlined.RestartAlt,
                enabled = !inRoom,
                onClick = { showReset = true },
            )
        }
    }

    if (showJoin) {
        AlertDialog(
            onDismissRequest = { if (!joining) showJoin = false },
            title = { Text(stringResource(R.string.lt_join_room)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        stringResource(R.string.set_lt_join_room_dialog_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = joinInput,
                        onValueChange = { joinInput = it },
                        label = stringResource(R.string.lt_paste_invite),
                        placeholder = stringResource(R.string.set_lt_invite_placeholder),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(onClick = {
                        val text = readClipboardText(context)
                        if (text.isNotBlank()) joinInput = text
                    }) { Text(stringResource(R.string.lgn_cookie_paste)) }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !joining && joinInput.isNotBlank(),
                    onClick = {
                        val invite = parseListenTogetherInvite(joinInput)
                        if (invite == null) {
                            Toast.makeText(context, R.string.lt_clipboard_no_invite, Toast.LENGTH_SHORT).show()
                            return@TextButton
                        }
                        joining = true
                        scope.launch {
                            val message = runCatching {
                                joinListenTogetherFromInvite(
                                    AppGraph.listenTogether,
                                    prefs,
                                    invite,
                                    context,
                                )
                            }.getOrElse { it.message ?: context.getString(R.string.lt_op_failed) }
                            joining = false
                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                            showJoin = false
                        }
                    },
                ) { Text(stringResource(R.string.lt_join_room)) }
            },
            dismissButton = {
                TextButton(onClick = { if (!joining) showJoin = false }) { Text(stringResource(R.string.lt_cancel)) }
            },
        )
    }

    if (showServer) {
        AlertDialog(
            onDismissRequest = { if (!testing.value) showServer = false },
            title = { Text(stringResource(R.string.lt_server)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        stringResource(R.string.set_lt_server_dialog_desc, DEFAULT_LISTEN_TOGETHER_BASE_URL),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = serverInput,
                        onValueChange = { serverInput = it; serverMessage = null },
                        label = stringResource(R.string.lt_server_url_label),
                        placeholder = DEFAULT_LISTEN_TOGETHER_BASE_URL,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    serverMessage?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            enabled = !testing.value,
                            onClick = {
                                testing.value = true
                                scope.launch {
                                    val base = resolveListenTogetherBaseUrl(serverInput.trim())
                                    val result = runCatching {
                                        AppGraph.listenTogetherApi.testServerAvailability(base)
                                    }.getOrNull()
                                    serverMessage = when {
                                        result == null -> context.getString(R.string.lt_op_failed)
                                        result.ok -> context.getString(R.string.set_lt_server_test_success)
                                        result.message == "invalid_base_url" ->
                                            context.getString(R.string.set_lt_server_test_invalid)
                                        result.message == "invalid_response" ->
                                            context.getString(R.string.set_lt_server_test_invalid)
                                        else -> context.getString(
                                            R.string.set_lt_server_test_failed,
                                            result.message,
                                        )
                                    }
                                    testing.value = false
                                }
                            },
                        ) { Text(stringResource(R.string.lt_test_server)) }
                        TextButton(onClick = {
                            serverInput = ""
                            prefs.setWorkerBaseUrlInput("")
                            prefs.setWorkerBaseUrl("")
                            serverMessage = context.getString(R.string.lt_server_reset)
                        }) { Text(stringResource(R.string.set_lt_server_reset)) }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !testing.value,
                    onClick = {
                        prefs.setWorkerBaseUrlInput(serverInput.trim())
                        prefs.setWorkerBaseUrl(serverInput.trim())
                        Toast.makeText(context, R.string.lt_server_saved, Toast.LENGTH_SHORT).show()
                        showServer = false
                    },
                ) { Text(stringResource(R.string.lt_save)) }
            },
            dismissButton = {
                TextButton(onClick = { if (!testing.value) showServer = false }) {
                    Text(stringResource(R.string.lt_cancel))
                }
            },
        )
    }

    if (showNickname) {
        AlertDialog(
            onDismissRequest = { showNickname = false },
            title = { Text(stringResource(R.string.lt_nickname)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nicknameInput,
                        onValueChange = { nicknameInput = it },
                        label = stringResource(R.string.lt_nickname),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val error = validateListenTogetherNickname(nicknameInput)?.formatForApp()
                    error?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = nicknameInput.isBlank() || validateListenTogetherNickname(nicknameInput) == null,
                    onClick = {
                        prefs.setNickname(nicknameInput)
                        Toast.makeText(context, R.string.lt_nickname_saved, Toast.LENGTH_SHORT).show()
                        showNickname = false
                    },
                ) { Text(stringResource(R.string.lt_save_nickname)) }
            },
            dismissButton = {
                TextButton(onClick = { showNickname = false }) { Text(stringResource(R.string.lt_cancel)) }
            },
        )
    }

    if (showReset) {
        AlertDialog(
            onDismissRequest = { showReset = false },
            title = { Text(stringResource(R.string.lt_reset_identity)) },
            text = { Text(stringResource(R.string.lt_reset_identity_message)) },
            confirmButton = {
                TextButton(onClick = {
                    prefs.resetUserUuid()
                    showReset = false
                    Toast.makeText(context, R.string.lt_identity_reset_done, Toast.LENGTH_SHORT).show()
                }) { Text(stringResource(R.string.lt_reset)) }
            },
            dismissButton = {
                TextButton(onClick = { showReset = false }) { Text(stringResource(R.string.lt_cancel)) }
            },
        )
    }
}
