package top.aryun.cloudmusic.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import top.aryun.cloudmusic.ui.components.ExpressiveSwitch
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.player.EQ_PRESETS
import top.aryun.cloudmusic.player.PlayerController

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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.set_audio_effects_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.lgn_back))
                    }
                },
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
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                stringResource(R.string.set_audio_effects_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Card(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.set_eq_enabled),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                stringResource(R.string.set_eq_enabled_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        ExpressiveSwitch(
                            checked = eqEnabled,
                            onCheckedChange = {
                                eqEnabled = it
                                store.eqEnabled = it
                                refresh()
                            },
                        )
                    }
                    Text(
                        stringResource(R.string.set_eq_preset),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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
            EffectSliderCard(
                title = stringResource(R.string.set_bass_boost),
                desc = stringResource(R.string.set_bass_boost_desc),
                value = bass,
                onValueChange = {
                    bass = it
                    store.bassBoost = it
                    refresh()
                },
            )
            EffectSliderCard(
                title = stringResource(R.string.set_virtualizer),
                desc = stringResource(R.string.set_virtualizer_desc),
                value = virtualizer,
                onValueChange = {
                    virtualizer = it
                    store.virtualizer = it
                    refresh()
                },
            )
            Card(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.set_reverb), style = MaterialTheme.typography.titleMedium)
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
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun EffectSliderCard(
    title: String,
    desc: String,
    value: Float,
    onValueChange: (Float) -> Unit,
) {
    Card(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Slider(value = value, onValueChange = onValueChange, valueRange = 0f..1f)
        }
    }
}
