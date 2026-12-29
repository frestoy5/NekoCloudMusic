package top.aryun.cloudmusic.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.lyric.BiliSubtitleTracks
import top.aryun.cloudmusic.core.model.Song
import top.aryun.cloudmusic.core.net.BiliApi

/**
 * CC 字幕语种在界面上的显示名。
 *
 * `ai-zh` 之类自动生成轨道单独标记，简繁写法（zh-CN / zh-Hans、zh-HK / zh-Hant）合并显示。
 */
@Composable
internal fun biliCcLanguageLabel(language: String): String {
    val isAi = language.startsWith("ai-", ignoreCase = true)
    val base = if (isAi) language.substring(3) else language
    return when {
        base.isBlank() -> stringResource(R.string.bili_cc_auto)
        isAi && base.startsWith("zh", ignoreCase = true) -> stringResource(R.string.bili_cc_lang_zh_ai)
        base.startsWith("zh", ignoreCase = true) && (
            base.contains("Hant", ignoreCase = true) ||
                base.contains("TW", ignoreCase = true) ||
                base.contains("HK", ignoreCase = true) ||
                base.contains("MO", ignoreCase = true)
            ) -> stringResource(R.string.bili_cc_lang_zh_hant)
        base.startsWith("zh", ignoreCase = true) -> stringResource(R.string.bili_cc_lang_zh_hans)
        base.startsWith("en", ignoreCase = true) -> stringResource(R.string.bili_cc_lang_en)
        base.startsWith("ja", ignoreCase = true) -> stringResource(R.string.bili_cc_lang_ja)
        base.startsWith("ko", ignoreCase = true) -> stringResource(R.string.bili_cc_lang_ko)
        else -> language
    }
}

/**
 * 播放页的 CC 字幕面板（移植自 NeriPlayer）。
 *
 * 关闭开关、轨道选择与 AI 后备写入全局偏好，设置页与播放页共用同一份状态；
 * 轨道列表随视频变化，所以每次打开都重新读取。
 */
@Composable
internal fun BiliCcSubtitleDialog(
    song: Song,
    onDismiss: () -> Unit,
    onChanged: () -> Unit,
) {
    val store = AppGraph.store
    var enabled by remember { mutableStateOf(store.biliCcSubtitleEnabled) }
    var language by remember { mutableStateOf(store.biliCcSubtitleLanguage) }
    var aiFallback by remember { mutableStateOf(store.biliCcSubtitleAiFallback) }
    var tracks by remember { mutableStateOf<BiliSubtitleTracks?>(null) }
    var failed by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var retry by remember { mutableIntStateOf(0) }

    LaunchedEffect(song.key, retry) {
        loading = true
        failed = false
        tracks = null
        runCatching { BiliApi.ccSubtitleTracks(song) }
            .onSuccess {
                tracks = it
                loading = false
            }
            .onFailure {
                failed = true
                loading = false
            }
    }

    fun apply(enabledValue: Boolean, languageValue: String) {
        enabled = enabledValue
        language = languageValue
        store.biliCcSubtitleEnabled = enabledValue
        store.biliCcSubtitleLanguage = languageValue
        onChanged()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.bili_cc_manage)) },
        text = {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                CcChoiceRow(
                    title = stringResource(R.string.bili_cc_off),
                    desc = stringResource(R.string.bili_cc_off_desc),
                    selected = !enabled,
                    onClick = { apply(false, language) },
                )
                when {
                    loading -> Row(
                        Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        InlineLoader()
                        Text(
                            stringResource(R.string.bili_cc_loading),
                            Modifier.padding(start = 8.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    failed -> Row(
                        Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.bili_cc_load_failed),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        TextButton(onClick = { retry++ }) {
                            Text(stringResource(R.string.bili_cc_retry))
                        }
                    }

                    else -> {
                        val current = tracks
                        if (current?.loginRequired == true) {
                            Text(
                                stringResource(R.string.bili_cc_login_required),
                                Modifier.padding(vertical = 8.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        CcChoiceRow(
                            title = stringResource(R.string.bili_cc_auto),
                            desc = stringResource(R.string.bili_cc_auto_desc),
                            selected = enabled && language.isEmpty(),
                            onClick = { apply(true, "") },
                        )
                        val list = current?.tracks.orEmpty()
                        if (list.isEmpty()) {
                            if (current?.loginRequired != true) {
                                Text(
                                    stringResource(R.string.bili_cc_empty),
                                    Modifier.padding(vertical = 8.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            list.forEach { track ->
                                CcChoiceRow(
                                    title = track.lanDoc.ifBlank { track.lan },
                                    desc = if (track.isAiGenerated) {
                                        stringResource(R.string.bili_cc_ai_badge)
                                    } else {
                                        track.lan
                                    },
                                    selected = enabled && language.equals(track.lan, ignoreCase = true),
                                    onClick = { apply(true, track.lan) },
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(
                    Modifier.padding(vertical = 6.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                )
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.bili_cc_ai_fallback),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            stringResource(R.string.bili_cc_ai_fallback_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = aiFallback,
                        enabled = enabled,
                        onCheckedChange = {
                            aiFallback = it
                            store.biliCcSubtitleAiFallback = it
                            onChanged()
                        },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.bili_back)) }
        },
    )
}

@Composable
private fun CcChoiceRow(
    title: String,
    desc: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (!desc.isNullOrBlank()) {
                Text(
                    desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        RadioButton(selected = selected, onClick = onClick)
    }
}
