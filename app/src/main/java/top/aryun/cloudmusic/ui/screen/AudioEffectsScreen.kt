package top.aryun.cloudmusic.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import top.aryun.cloudmusic.ui.widgets.FilterChip
import androidx.compose.material3.MaterialTheme
import top.aryun.cloudmusic.ui.widgets.Slider
import androidx.compose.material3.Text
import top.aryun.cloudmusic.ui.widgets.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.player.EQ_PRESETS
import top.aryun.cloudmusic.player.PlayerController
import top.aryun.cloudmusic.ui.components.ExpressiveSettingsScaffold
import top.aryun.cloudmusic.ui.components.SegmentedGroup
import top.aryun.cloudmusic.ui.components.SettingBlockItem
import top.aryun.cloudmusic.ui.components.SettingSwitchWidget

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AudioEffectsScreen(nav: NavController) {
    val store = AppGraph.store
    var eqEnabled by remember { mutableStateOf(store.eqEnabled) }
    var eqPreset by remember { mutableStateOf(store.eqPreset) }
    var bass by remember { mutableStateOf(store.bassBoost) }
    var virtualizer by remember { mutableStateOf(store.virtualizer) }
    var reverb by remember { mutableStateOf(store.reverb) }

    fun refresh() = PlayerController.refreshAudioEffect()

    ExpressiveSettingsScaffold(
        title = stringResource(R.string.set_audio_effects_title),
        onBack = { nav.popBackStack() },
        actions = {
            TextButton(onClick = {
                eqEnabled = false
                eqPreset = "normal"
                bass = 0f
                virtualizer = 0f
                reverb = "none"
                store.eqEnabled = false
                store.eqPreset = "normal"
                store.bassBoost = 0f
                store.virtualizer = 0f
                store.reverb = "none"
                refresh()
            }) { Text(stringResource(R.string.set_audio_effects_reset)) }
        },
    ) {
        Text(
            text = stringResource(R.string.set_audio_effects_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 4.dp),
        )
        SegmentedGroup {
            item(key = "eqEnabled") {
                SettingSwitchWidget(
                    title = stringResource(R.string.set_eq_enabled),
                    description = stringResource(R.string.set_eq_enabled_desc),
                    checked = eqEnabled,
                    onCheckedChange = {
                        eqEnabled = it
                        store.eqEnabled = it
                        refresh()
                    },
                )
            }
            item(key = "eqPreset") {
                SettingBlockItem(title = stringResource(R.string.set_eq_preset)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        EQ_PRESETS.forEach { preset ->
                            FilterChip(
                                selected = eqPreset == preset.id,
                                onClick = {
                                    eqPreset = preset.id
                                    store.eqPreset = preset.id
                                    if (!eqEnabled) {
                                        eqEnabled = true
                                        store.eqEnabled = true
                                    }
                                    refresh()
                                },
                                label = { Text(stringResource(preset.label)) },
                            )
                        }
                    }
                }
            }
            item(key = "bass") {
                EffectSliderBlock(
                    title = stringResource(R.string.set_bass_boost),
                    desc = stringResource(R.string.set_bass_boost_desc),
                    value = bass,
                    onValueChange = {
                        bass = it
                        store.bassBoost = it
                        refresh()
                    },
                )
            }
            item(key = "virtualizer") {
                EffectSliderBlock(
                    title = stringResource(R.string.set_virtualizer),
                    desc = stringResource(R.string.set_virtualizer_desc),
                    value = virtualizer,
                    onValueChange = {
                        virtualizer = it
                        store.virtualizer = it
                        refresh()
                    },
                )
            }
        }

        SegmentedGroup(title = stringResource(R.string.set_reverb)) {
            item(key = "reverbChips") {
                SettingBlockItem {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(
                            "none" to R.string.set_reverb_none,
                            "small" to R.string.set_reverb_small,
                            "medium" to R.string.set_reverb_medium,
                            "large" to R.string.set_reverb_large,
                        ).forEach { (id, label) ->
                            FilterChip(
                                selected = reverb == id,
                                onClick = {
                                    reverb = id
                                    store.reverb = id
                                    refresh()
                                },
                                label = { Text(stringResource(label)) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EffectSliderBlock(
    title: String,
    desc: String,
    value: Float,
    onValueChange: (Float) -> Unit,
) {
    SettingBlockItem(
        title = title,
        description = desc,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..1f,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
