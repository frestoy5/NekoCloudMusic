package top.aryun.cloudmusic.ui.components

import android.content.Intent
import android.net.Uri
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import top.aryun.cloudmusic.ui.widgets.AlertDialog
import top.aryun.cloudmusic.ui.widgets.Button
import top.aryun.cloudmusic.ui.widgets.FilterChip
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.update.UpdateCheckOutcome
import top.aryun.cloudmusic.core.update.UpdateChecker
import top.aryun.cloudmusic.core.update.UpdateDownloadSource
import top.aryun.cloudmusic.core.update.UpdateRelease
import java.io.File

/**
 * 启动后延迟检查新版本。未检测到更新或检查失败时完全静默，
 * 有更新才弹出对话框；对话框支持软件内下载 APK。
 */
@Composable
fun UpdatePromptHost() {
    var release by remember { mutableStateOf<UpdateRelease?>(null) }
    LaunchedEffect(Unit) {
        // 避开冷启动首帧与首屏接口竞争
        delay(4_000)
        when (val outcome = runCatching { UpdateChecker.check(manual = false) }.getOrNull()) {
            is UpdateCheckOutcome.Available -> release = outcome.release
            else -> Unit
        }
    }
    release?.let { update ->
        UpdateDialog(
            release = update,
            onDismiss = { release = null },
            onNever = {
                AppGraph.store.updateReminderEnabled = false
                release = null
            },
        )
    }
}

@Composable
fun UpdateDialog(
    release: UpdateRelease,
    onDismiss: () -> Unit,
    onNever: () -> Unit,
    isAuto: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var message by remember { mutableStateOf<String?>(null) }
    var downloaded by remember { mutableStateOf<File?>(null) }
    val mirrorAvailable = !release.apkMirrorUrl.isNullOrBlank()
    var source by remember {
        mutableStateOf(
            if (mirrorAvailable) UpdateDownloadSource.MIRROR else UpdateDownloadSource.GITHUB,
        )
    }

    val title = stringResource(R.string.update_found_title, release.tagName)
    val later = stringResource(R.string.update_later)
    val never = stringResource(R.string.update_never)
    val ok = stringResource(R.string.update_ok)
    val openDownload = stringResource(R.string.update_open_release)
    val permissionMessage = stringResource(R.string.update_install_permission)

    fun openRelease() {
        if (release.htmlUrl.isNotBlank()) {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(release.htmlUrl))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }

    fun install(file: File) {
        runCatching { UpdateChecker.installApk(context, file) }
            .onSuccess { started ->
                if (!started) message = permissionMessage
            }
            .onFailure {
                message = context.getString(R.string.update_install_failed, it.message ?: "")
            }
    }

    fun beginDownload() {
        val file = downloaded
        if (file != null) {
            install(file)
            return
        }
        if (release.apkUrl == null) {
            openRelease()
            return
        }
        downloading = true
        message = null
        scope.launch {
            runCatching {
                UpdateChecker.downloadApk(context, release, { progress = it }, source)
            }.onSuccess { file ->
                downloaded = file
                downloading = false
                install(file)
            }.onFailure { error ->
                downloading = false
                message = context.getString(R.string.update_download_failed, error.message ?: "")
            }
        }
    }

    if (downloading) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        if (progress <= 0f) stringResource(R.string.update_downloading_unknown)
                        else stringResource(R.string.update_downloading, (progress * 100).toInt()),
                    )
                    WaveProgress(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {},
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        stringResource(R.string.update_current_version, top.aryun.cloudmusic.BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (release.body.isNotBlank()) {
                        Text(
                            stringResource(R.string.update_release_notes),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Text(
                            release.body.trim(),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier
                                .heightIn(max = 180.dp)
                                .verticalScroll(rememberScrollState()),
                        )
                    }
                    if (release.apkSize > 0L) {
                        Text(
                            stringResource(
                                R.string.update_download_size,
                                Formatter.formatShortFileSize(context, release.apkSize),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (release.apkUrl != null) {
                        Text(
                            stringResource(R.string.update_download_source),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = source == UpdateDownloadSource.MIRROR,
                                enabled = mirrorAvailable,
                                onClick = { source = UpdateDownloadSource.MIRROR },
                                label = { Text(stringResource(R.string.update_source_mirror)) },
                            )
                            FilterChip(
                                selected = source == UpdateDownloadSource.GITHUB,
                                onClick = { source = UpdateDownloadSource.GITHUB },
                                label = { Text(stringResource(R.string.update_source_github)) },
                            )
                        }
                    }
                    if (release.apkUrl == null) {
                        Text(
                            stringResource(R.string.update_no_apk),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    message?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(if (top.aryun.cloudmusic.ui.theme.AppTheme.miuix) 8.dp else 0.dp)) {
                    TextButton(onClick = onDismiss) { Text(later) }
                    Button(onClick = { beginDownload() }) {
                        Text(if (release.apkUrl == null) openDownload else ok)
                    }
                }
            },
            dismissButton = {
                if (isAuto) {
                    TextButton(onClick = onNever) { Text(never) }
                }
            },
        )
    }
}
