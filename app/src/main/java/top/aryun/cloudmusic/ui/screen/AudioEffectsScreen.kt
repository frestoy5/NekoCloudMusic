package top.aryun.cloudmusic.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.player.EQ_PRESETS
import top.aryun.cloudmusic.player.EQ_PROFILES
import top.aryun.cloudmusic.player.EqProfile
import top.aryun.cloudmusic.player.PlayerController
import top.aryun.cloudmusic.player.eqPresetById
import top.aryun.cloudmusic.player.parseEqLevels
import top.aryun.cloudmusic.ui.components.ExpressiveSettingsScaffold
import top.aryun.cloudmusic.ui.components.SegmentedGroup
import top.aryun.cloudmusic.ui.components.SettingBlockItem
import top.aryun.cloudmusic.ui.components.SettingSwitchWidget
import top.aryun.cloudmusic.ui.widgets.FilterChip
import top.aryun.cloudmusic.ui.widgets.Slider
import top.aryun.cloudmusic.ui.widgets.TextButton
import java.util.Locale
import kotlin.math.roundToInt

private val EQ_BAND_LABELS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AudioEffectsScreen(nav: NavController) {
    val store = AppGraph.store
    var eqEnabled by remember { mutableStateOf(store.eqEnabled) }
    var eqPreset by remember { mutableStateOf(store.eqPreset) }
    var eqProfile by remember { mutableStateOf(store.eqProfile) }
    var eqLevels by remember {
        mutableStateOf(parseEqLevels(store.eqLevels) ?: eqPresetById(store.eqPreset).levels)
    }
    var bass by remember { mutableStateOf(store.bassBoost) }
    var virtualizer by remember { mutableStateOf(store.virtualizer) }
    var reverb by remember { mutableStateOf(store.reverb) }

    fun refresh() = PlayerController.refreshAudioEffect()
    fun saveLevels() {
        store.eqLevels = eqLevels.joinToString(",")
    }
    fun turnOff() {
        eqEnabled = false
        eqProfile = ""
        eqPreset = "normal"
        val flat = eqPresetById("normal").levels
        eqLevels = flat
        bass = 0f
        virtualizer = 0f
        reverb = "none"
        store.eqEnabled = false
        store.eqProfile = ""
        store.eqPreset = "normal"
        store.eqLevels = flat.joinToString(",")
        store.bassBoost = 0f
        store.virtualizer = 0f
        store.reverb = "none"
        refresh()
    }
    fun selectProfile(profile: EqProfile) {
        eqEnabled = true
        eqProfile = profile.id
        eqPreset = "normal"
        eqLevels = profile.levels
        bass = if (profile.bassBoost) profile.bassStrength else 0f
        virtualizer = if (profile.surround) profile.surroundStrength else 0f
        store.eqEnabled = true
        store.eqProfile = profile.id
        store.eqPreset = "normal"
        store.eqLevels = profile.levels.joinToString(",")
        store.bassBoost = bass
        store.virtualizer = virtualizer
        refresh()
    }

    val effectsOff = !eqEnabled && bass == 0f && virtualizer == 0f && reverb == "none" && eqProfile.isBlank()

    ExpressiveSettingsScaffold(
        title = stringResource(R.string.set_audio_effects_title),
        onBack = { nav.popBackStack() },
        actions = {
            TextButton(onClick = { turnOff() }) {
                Text(stringResource(R.string.set_audio_effects_reset))
            }
        },
    ) {
        Text(
            text = stringResource(R.string.set_audio_effects_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 4.dp),
        )
        SegmentedGroup(title = stringResource(R.string.eq_profile_title)) {
            item(key = "profileChips") {
                SettingBlockItem(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        FilterChip(
                            selected = effectsOff,
                            onClick = { turnOff() },
                            label = { Text(stringResource(R.string.eq_profile_off)) },
                        )
                        EQ_PROFILES.forEach { profile ->
                            FilterChip(
                                selected = eqEnabled && eqProfile == profile.id,
                                onClick = { selectProfile(profile) },
                                label = { Text(stringResource(profile.label)) },
                            )
                        }
                    }
                    eqProfile.takeIf { it.isNotBlank() }?.let { id ->
                        EQ_PROFILES.firstOrNull { it.id == id }?.let { profile ->
                            Text(
                                stringResource(profile.description),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        SegmentedGroup(title = stringResource(R.string.set_audio_effects_eq)) {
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
                                selected = eqProfile.isBlank() && eqPreset == preset.id,
                                onClick = {
                                    eqProfile = ""
                                    eqPreset = preset.id
                                    eqLevels = preset.levels
                                    store.eqProfile = ""
                                    store.eqPreset = preset.id
                                    saveLevels()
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
            item(key = "custom") {
                SettingBlockItem(
                    title = stringResource(R.string.eq_custom_title),
                    description = stringResource(R.string.eq_custom_desc),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        EQ_BAND_LABELS.forEachIndexed { index, label ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelSmall,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.padding(start = 2.dp),
                                )
                                Slider(
                                    value = (eqLevels.getOrElse(index) { 0 } / 100f).coerceIn(-12f, 12f),
                                    onValueChange = { value ->
                                        val updated = eqLevels.toMutableList()
                                        while (updated.size < 10) updated.add(0)
                                        updated[index] = (value * 100f).roundToInt()
                                        eqLevels = updated
                                        eqProfile = ""
                                        eqPreset = "custom"
                                        if (!eqEnabled) {
                                            eqEnabled = true
                                            store.eqEnabled = true
                                        }
                                        store.eqProfile = ""
                                        store.eqPreset = "custom"
                                        saveLevels()
                                        refresh()
                                    },
                                    valueRange = -12f..12f,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    String.format(Locale.ROOT, "%+.1f", eqLevels.getOrElse(index) { 0 } / 100f),
                                    style = MaterialTheme.typography.labelSmall,
                                    textAlign = TextAlign.End,
                                )
                            }
                        }
                    }
                }
            }
        }

        SegmentedGroup(title = stringResource(R.string.set_audio_effects_enhance)) {
            item(key = "bass") {
                EffectSliderBlock(
                    title = stringResource(R.string.set_bass_boost),
                    desc = stringResource(R.string.set_bass_boost_desc),
                    value = bass,
                    onValueChange = {
                        bass = it
                        store.bassBoost = it
                        eqProfile = ""
                        store.eqProfile = ""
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
                        eqProfile = ""
                        store.eqProfile = ""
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
