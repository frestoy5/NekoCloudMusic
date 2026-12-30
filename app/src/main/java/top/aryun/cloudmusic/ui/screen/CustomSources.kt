package top.aryun.cloudmusic.ui.screen

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.customsource.CustomSource
import top.aryun.cloudmusic.ui.components.InlineLoader
import top.aryun.cloudmusic.ui.components.SegmentedGroup
import top.aryun.cloudmusic.ui.components.SettingBaseWidget
import top.aryun.cloudmusic.ui.components.SettingBlockItem
import top.aryun.cloudmusic.ui.components.SettingSwitchWidget
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.AlertDialog
import top.aryun.cloudmusic.ui.widgets.Button
import top.aryun.cloudmusic.ui.widgets.FilledTonalButton
import top.aryun.cloudmusic.ui.widgets.IconButton
import top.aryun.cloudmusic.ui.widgets.OutlinedTextField
import top.aryun.cloudmusic.ui.widgets.Switch
import top.aryun.cloudmusic.ui.widgets.TextButton

@Composable
fun CustomSourcesSection() {
    val context = LocalContext.current
    val manager = AppGraph.customSources
    val sources by manager.sources.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var preferCustom by remember { mutableStateOf(manager.preferCustom()) }
    var importing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showImport by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }
    var deleteTarget by remember { mutableStateOf<CustomSource?>(null) }
    var configTarget by remember { mutableStateOf<CustomSource?>(null) }
    var configValues by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            importing = true
            error = null
            scope.launch {
                runCatching { manager.importFromUri(uri) }
                    .onSuccess {
                        importing = false
                        Toast.makeText(context, context.getString(R.string.custom_sources_import_done, it.name), Toast.LENGTH_SHORT).show()
                    }
                    .onFailure {
                        importing = false
                        error = it.message ?: context.getString(R.string.custom_sources_import_failed)
                    }
            }
        }
    }

    Column(
        Modifier.fillMaxWidth().padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.custom_sources_desc),
            Modifier.padding(horizontal = 32.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SegmentedGroup {
            item(key = "prefer") {
                SettingSwitchWidget(
                    title = stringResource(R.string.custom_sources_prefer_title),
                    description = stringResource(R.string.custom_sources_prefer_desc),
                    checked = preferCustom,
                    icon = Icons.Outlined.Code,
                    onCheckedChange = {
                        preferCustom = it
                        manager.setPreferCustom(it)
                    },
                )
            }
            item(key = "import") {
                SettingBlockItem(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            enabled = !importing,
                            onClick = { filePicker.launch(arrayOf("*/*")) },
                        ) {
                            Text(stringResource(R.string.custom_sources_import_file))
                        }
                        FilledTonalButton(
                            enabled = !importing,
                            onClick = {
                                importText = ""
                                importError = null
                                showImport = true
                            },
                        ) {
                            Text(stringResource(R.string.custom_sources_import_text))
                        }
                    }
                    if (importing) InlineLoader()
                    error?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }

        if (sources.isEmpty()) {
            Text(
                stringResource(R.string.custom_sources_empty),
                Modifier.padding(horizontal = 32.dp, vertical = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            SegmentedGroup(title = stringResource(R.string.custom_sources_list_title)) {
                sources.forEach { source ->
                    item(key = source.id) {
                        SettingBaseWidget(
                            title = source.name,
                            description = sourceDescription(source),
                            icon = if (source.isLx) Icons.Outlined.Code else Icons.Outlined.Extension,
                            onClick = {
                                scope.launch { manager.store.setEnabled(source.id, !source.enabled) }
                            },
                            trailingContent = {
                                Switch(
                                    checked = source.enabled,
                                    onCheckedChange = null,
                                )
                                if (source.userVariables.isNotEmpty()) {
                                    IconButton(onClick = {
                                        configValues = source.variables
                                        configTarget = source
                                    }) {
                                        Icon(
                                            Icons.Rounded.Settings,
                                            contentDescription = stringResource(R.string.custom_sources_config_title),
                                        )
                                    }
                                }
                                IconButton(onClick = { deleteTarget = source }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = stringResource(R.string.set_delete),
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    if (showImport) {
        AlertDialog(
            onDismissRequest = { if (!importing) showImport = false },
            title = { Text(stringResource(R.string.custom_sources_import_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.custom_sources_import_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = importText,
                        onValueChange = {
                            importText = it
                            importError = null
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp, max = 260.dp),
                        placeholder = stringResource(R.string.custom_sources_import_hint),
                        maxLines = 12,
                    )
                    importError?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !importing && importText.isNotBlank(),
                    onClick = {
                        importing = true
                        importError = null
                        scope.launch {
                            runCatching { manager.importFromText(importText) }
                                .onSuccess { source ->
                                    importing = false
                                    showImport = false
                                    importText = ""
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.custom_sources_import_done, source.name),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                                .onFailure {
                                    importing = false
                                    importError = it.message ?: context.getString(R.string.custom_sources_import_failed)
                                }
                        }
                    },
                ) {
                    Text(
                        if (importing) stringResource(R.string.custom_sources_importing)
                        else stringResource(R.string.custom_sources_import_action),
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showImport = false }, enabled = !importing) {
                    Text(stringResource(R.string.set_cancel))
                }
            },
        )
    }

    configTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { configTarget = null },
            title = { Text(stringResource(R.string.custom_sources_config_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.custom_sources_config_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    target.userVariables.forEach { variable ->
                        OutlinedTextField(
                            value = configValues[variable.key].orEmpty(),
                            onValueChange = { value ->
                                configValues = configValues + (variable.key to value)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = variable.name,
                            singleLine = true,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        manager.store.setVariables(target.id, configValues)
                        configTarget = null
                        Toast.makeText(
                            context,
                            context.getString(R.string.custom_sources_config_saved),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }) { Text(stringResource(R.string.pl_save)) }
            },
            dismissButton = {
                TextButton(onClick = { configTarget = null }) { Text(stringResource(R.string.set_cancel)) }
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.custom_sources_delete_title)) },
            text = { Text(stringResource(R.string.custom_sources_delete_desc, target.name)) },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    scope.launch { manager.store.delete(target.id) }
                }) { Text(stringResource(R.string.set_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.set_cancel)) }
            },
        )
    }
}

@Composable
private fun sourceDescription(source: CustomSource): String {
    val type = stringResource(if (source.isLx) R.string.custom_sources_type_lx else R.string.custom_sources_type_mf)
    val parts = mutableListOf(type)
    if (source.version.isNotBlank()) parts.add("v${source.version}")
    if (source.author.isNotBlank()) parts.add(source.author)
    if (source.userVariables.isNotEmpty()) parts.add(stringResource(R.string.custom_sources_needs_variables))
    if (source.isLx && source.sources.isNotEmpty()) {
        parts.add(source.sources.keys.joinToString("/"))
    }
    return parts.joinToString(" · ")
}
