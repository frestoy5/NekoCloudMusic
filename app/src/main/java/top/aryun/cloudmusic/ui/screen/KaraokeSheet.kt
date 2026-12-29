package top.aryun.cloudmusic.ui.screen

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MicExternalOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.karaoke.Karaoke
import top.aryun.cloudmusic.karaoke.KaraokeController
import top.aryun.cloudmusic.karaoke.KaraokeRuntime
import top.aryun.cloudmusic.karaoke.model.KaraokeBlocker
import top.aryun.cloudmusic.karaoke.model.KaraokeEngineStatus
import top.aryun.cloudmusic.karaoke.model.KaraokeInstallState
import top.aryun.cloudmusic.karaoke.model.KaraokeModelInfo
import top.aryun.cloudmusic.karaoke.model.KaraokeModelTier
import top.aryun.cloudmusic.karaoke.model.KaraokePerformanceMode
import top.aryun.cloudmusic.karaoke.model.KaraokeUiState
import top.aryun.cloudmusic.ui.components.ChoiceStrip
import kotlin.math.roundToInt

/**
 * 卡拉 OK 面板（移植自 NeriPlayer 的 KaraokeSheet）。
 *
 * 人声 / 伴奏两路音量、快捷预设、性能档位与自定义占用、模型下载 / 选择 / 删除 / 导入。
 * 只是把 Neri 的那一套状态机接到 YuefanBox 的控制器上，界面用 YuefanBox 自己的组件重画。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KaraokeSheet(onDismiss: () -> Unit) {
    val controller = remember { Karaoke.controllerOrNull() }
    if (controller == null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.karaoke_title)) },
            text = { Text(stringResource(R.string.karaoke_need_model)) },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.bili_back)) }
            },
        )
        return
    }
    val state by controller.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            Karaoke.importFrom(context, listOf(uri), false)
        }
    }

    LaunchedEffect(controller) { controller.refreshCatalog() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            KaraokeHero(
                state = state,
                onEnabledChange = { enabled ->
                    if (!controller.setEnabled(enabled)) {
                        Toast.makeText(
                            context,
                            context.getString(R.string.karaoke_need_model),
                            Toast.LENGTH_SHORT,
                        ).show()
                        if (enabled && state.models.isNotEmpty() &&
                            state.install !is KaraokeInstallState.Downloading &&
                            state.install !is KaraokeInstallState.Importing
                        ) {
                            controller.install(thenEnable = true)
                        }
                    }
                },
            )

            KaraokeStatusLine(state)
            if (state.runtime.blocker == KaraokeBlocker.LOAD_FAILED) {
                KaraokeRuntime.lastLoadFailure?.let { failure ->
                    Text(
                        failure.take(500),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                TextButton(onClick = { controller.retryLoad() }) {
                    Text(stringResource(R.string.karaoke_retry_load))
                }
            }

            KaraokeLevelSlider(
                label = stringResource(R.string.karaoke_voice),
                value = state.settings.vocalLevel,
            ) { value ->
                controller.updateSettings { it.copy(vocalLevel = value) }
            }
            KaraokeLevelSlider(
                label = stringResource(R.string.karaoke_accompaniment),
                value = state.settings.accompanimentLevel,
            ) { value ->
                controller.updateSettings { it.copy(accompanimentLevel = value) }
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val presets = listOf(
                    Triple(R.string.karaoke_preset_accompaniment, 0f, 1f),
                    Triple(R.string.karaoke_preset_guide, 0.3f, 1f),
                    Triple(R.string.karaoke_preset_vocals, 1f, 0f),
                    Triple(R.string.karaoke_preset_original, 1f, 1f),
                )
                presets.forEach { (label, vocal, accompaniment) ->
                    FilterChip(
                        selected = state.settings.vocalLevel == vocal &&
                            state.settings.accompanimentLevel == accompaniment,
                        onClick = {
                            controller.updateSettings {
                                it.copy(vocalLevel = vocal, accompanimentLevel = accompaniment)
                            }
                        },
                        label = { Text(stringResource(label)) },
                    )
                }
            }

            KaraokePerformanceSection(state, controller)

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.karaoke_models),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { controller.refreshCatalog() }) {
                    Text(stringResource(R.string.karaoke_refresh))
                }
            }
            if (state.models.isEmpty()) {
                Text(
                    stringResource(R.string.karaoke_no_models),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                state.models.forEach { model ->
                    KaraokeModelRow(model, state, controller)
                }
            }

            val install = state.install
            if (install is KaraokeInstallState.Downloading) {
                LinearProgressIndicator(
                    progress = { install.fraction },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(R.string.karaoke_downloading, (install.fraction * 100).roundToInt()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (install is KaraokeInstallState.Failed) {
                Text(
                    stringResource(R.string.karaoke_download_failed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            TextButton(onClick = { importLauncher.launch(arrayOf("*/*")) }) {
                Text(stringResource(R.string.karaoke_import))
            }
        }
    }
}

@Composable
private fun KaraokeHero(
    state: KaraokeUiState,
    onEnabledChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Filled.MicExternalOn,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(30.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.karaoke_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                stringResource(
                    R.string.karaoke_hero_desc,
                    (state.settings.vocalLevel * 100).roundToInt(),
                    (state.settings.accompanimentLevel * 100).roundToInt(),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = state.enabled, onCheckedChange = onEnabledChange)
    }
}

@Composable
private fun KaraokeStatusLine(state: KaraokeUiState) {
    val status = state.runtime.status
    val text = when (status) {
        KaraokeEngineStatus.OFF -> stringResource(R.string.karaoke_status_off)
        KaraokeEngineStatus.PREPARING -> stringResource(R.string.karaoke_status_preparing)
        KaraokeEngineStatus.ACTIVE -> stringResource(R.string.karaoke_status_active)
        KaraokeEngineStatus.CATCHING_UP -> stringResource(R.string.karaoke_status_catching_up)
        KaraokeEngineStatus.BLOCKED -> when (state.runtime.blocker) {
            KaraokeBlocker.NOT_INSTALLED -> stringResource(R.string.karaoke_blocked_not_installed)
            KaraokeBlocker.UNSUPPORTED_DEVICE -> stringResource(R.string.karaoke_blocked_unsupported)
            KaraokeBlocker.UNSUPPORTED_FORMAT -> stringResource(R.string.karaoke_blocked_format)
            KaraokeBlocker.LOAD_FAILED -> stringResource(R.string.karaoke_blocked_load_failed)
            KaraokeBlocker.LOW_MEMORY -> stringResource(R.string.karaoke_blocked_low_memory)
            KaraokeBlocker.THERMAL -> stringResource(R.string.karaoke_blocked_thermal)
            else -> stringResource(R.string.karaoke_blocked_unsupported)
        }
    }
    if (text.isNotBlank()) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = if (status == KaraokeEngineStatus.BLOCKED) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

@Composable
private fun KaraokeLevelSlider(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.width(64.dp),
        )
        Slider(
            value = value.coerceIn(0f, 1.5f),
            onValueChange = onValueChange,
            valueRange = 0f..1.5f,
            modifier = Modifier.weight(1f),
        )
        Text(
            "${(value * 100).roundToInt()}%",
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.End,
            modifier = Modifier.width(52.dp),
        )
    }
}

@Composable
private fun KaraokePerformanceSection(state: KaraokeUiState, controller: KaraokeController) {
    val tuning = state.appliedTuning
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.karaoke_performance),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            stringResource(
                R.string.karaoke_performance_summary,
                tuning.threads,
                tuning.overlapPercent,
                tuning.cpuBudgetPercent,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ChoiceStrip(
            labels = KaraokePerformanceMode.entries.map { karaokeModeLabel(it) },
            selectedIndex = KaraokePerformanceMode.entries.indexOf(state.settings.performanceMode),
            onSelect = { index ->
                controller.updateSettings { it.copy(performanceMode = KaraokePerformanceMode.entries[index]) }
            },
        )
        if (state.settings.performanceMode == KaraokePerformanceMode.CUSTOM) {
            val custom = state.settings.customTuning
            val maxThreads = state.advice?.maxThreads?.coerceAtLeast(1) ?: 8
            StyleSlider(
                label = stringResource(R.string.karaoke_tuning_threads),
                valueLabel = "${custom.threads}",
                value = custom.threads.toFloat(),
                range = 1f..maxThreads.toFloat(),
            ) { value ->
                controller.updateSettings {
                    it.copy(customTuning = it.customTuning.copy(threads = value.roundToInt()))
                }
            }
            StyleSlider(
                label = stringResource(R.string.karaoke_tuning_overlap),
                valueLabel = "${custom.overlapPercent}%",
                value = custom.overlapPercent.toFloat(),
                range = 6f..50f,
            ) { value ->
                controller.updateSettings {
                    it.copy(customTuning = it.customTuning.copy(overlapPercent = value.roundToInt()))
                }
            }
            StyleSlider(
                label = stringResource(R.string.karaoke_tuning_lookahead),
                valueLabel = stringResource(R.string.karaoke_tuning_seconds, custom.lookaheadSeconds),
                value = custom.lookaheadSeconds.toFloat(),
                range = 10f..40f,
            ) { value ->
                controller.updateSettings {
                    it.copy(customTuning = it.customTuning.copy(lookaheadSeconds = value.roundToInt()))
                }
            }
            StyleSlider(
                label = stringResource(R.string.karaoke_tuning_cpu),
                valueLabel = "${custom.cpuBudgetPercent}%",
                value = custom.cpuBudgetPercent.toFloat(),
                range = 20f..100f,
            ) { value ->
                controller.updateSettings {
                    it.copy(customTuning = it.customTuning.copy(cpuBudgetPercent = value.roundToInt()))
                }
            }
        } else {
            Text(
                stringResource(R.string.karaoke_custom_tuning_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun karaokeModeLabel(mode: KaraokePerformanceMode): String = stringResource(
    when (mode) {
        KaraokePerformanceMode.AUTO -> R.string.karaoke_performance_auto
        KaraokePerformanceMode.EFFICIENT -> R.string.karaoke_performance_efficient
        KaraokePerformanceMode.BALANCED -> R.string.karaoke_performance_balanced
        KaraokePerformanceMode.QUALITY -> R.string.karaoke_performance_quality
        KaraokePerformanceMode.CUSTOM -> R.string.karaoke_performance_custom
    },
)

@Composable
private fun KaraokeModelRow(
    model: KaraokeModelInfo,
    state: KaraokeUiState,
    controller: KaraokeController,
) {
    val installed = model.installed
    val selected = model.id == state.selectedModelId
    val active = model.id == state.activeModelId
    Row(verticalAlignment = Alignment.CenterVertically) {
        RadioButton(
            selected = selected,
            onClick = { controller.updateSettings { it.copy(preferredModelId = model.id) } },
        )
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(
                        when (model.tier) {
                            KaraokeModelTier.STANDARD -> R.string.karaoke_model_standard
                            KaraokeModelTier.ULTRA -> R.string.karaoke_model_ultra
                        },
                    ),
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                )
                if (active) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.karaoke_in_use),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            val size = "%.1f MB".format(model.sizeBytes / 1024.0 / 1024.0)
            Text(
                stringResource(
                    if (installed) R.string.karaoke_model_installed_size else R.string.karaoke_model_download_size,
                    size,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (model.memoryMb > 0) {
                Text(
                    stringResource(R.string.karaoke_model_memory, model.memoryMb),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (installed) {
            IconButton(onClick = { controller.deleteModel(model.id) }) {
                Icon(
                    Icons.Filled.DeleteOutline,
                    contentDescription = stringResource(R.string.karaoke_delete),
                )
            }
        } else {
            TextButton(
                onClick = {
                    controller.updateSettings { it.copy(preferredModelId = model.id) }
                    controller.install(thenEnable = false)
                },
            ) {
                Text(stringResource(R.string.karaoke_download))
            }
        }
    }
}
