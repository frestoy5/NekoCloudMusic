package top.aryun.cloudmusic.ui.screen

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Extension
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.catmod.CatMod
import top.aryun.cloudmusic.core.catmod.manifest.ModSettingType
import top.aryun.cloudmusic.ui.components.InlineLoader
import top.aryun.cloudmusic.ui.components.SegmentedGroup
import top.aryun.cloudmusic.ui.components.SettingBaseWidget
import top.aryun.cloudmusic.ui.components.SettingBlockItem
import top.aryun.cloudmusic.ui.widgets.AlertDialog
import top.aryun.cloudmusic.ui.widgets.Button
import top.aryun.cloudmusic.ui.widgets.FilledTonalButton
import top.aryun.cloudmusic.ui.widgets.IconButton
import top.aryun.cloudmusic.ui.widgets.OutlinedTextField
import top.aryun.cloudmusic.ui.widgets.Switch
import top.aryun.cloudmusic.ui.widgets.TextButton
import top.aryun.cloudmusic.ui.theme.Icon

/** 猫音进化模组列表：支持 Neri/LX 单文件脚本、ZIP 包安装、权限授予与设置项。 */
@Composable
fun CatModsSection() {
    val context = LocalContext.current
    val manager = AppGraph.catMods
    val mods by manager.mods.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showImport by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }
    var detail by remember { mutableStateOf<CatMod?>(null) }
    var deleteTarget by remember { mutableStateOf<CatMod?>(null) }
    var settingTarget by remember { mutableStateOf<Pair<CatMod, String>?>(null) }
    var settingDraft by remember { mutableStateOf("") }

    fun install(bytes: ByteArray) {
        busy = true
        error = null
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { manager.install(bytes) } }
                .onSuccess {
                    busy = false
                    Toast.makeText(context, context.getString(R.string.catmod_installed, it.manifest.name), Toast.LENGTH_SHORT).show()
                }
                .onFailure {
                    busy = false
                    error = it.message ?: context.getString(R.string.catmod_install_failed)
                }
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val bytes = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: throw java.io.IOException("无法读取文件")
                    }
                    install(bytes)
                }.onFailure { error = it.message }
            }
        }
    }

    Column(
        Modifier.fillMaxWidth().padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.catmod_desc),
            Modifier.padding(horizontal = 32.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SegmentedGroup {
            item(key = "install") {
                SettingBlockItem(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            enabled = !busy,
                            onClick = { filePicker.launch(arrayOf("*/*")) },
                        ) { Text(stringResource(R.string.catmod_install_file)) }
                        FilledTonalButton(
                            enabled = !busy,
                            onClick = { importText = ""; importError = null; showImport = true },
                        ) { Text(stringResource(R.string.catmod_install_paste)) }
                    }
                    if (busy) InlineLoader()
                    error?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        if (mods.isEmpty()) {
            Text(
                stringResource(R.string.catmod_empty),
                Modifier.padding(horizontal = 32.dp, vertical = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            SegmentedGroup(title = stringResource(R.string.catmod_list_title)) {
                mods.forEach { mod ->
                    item(key = mod.manifest.id) {
                        SettingBaseWidget(
                            title = mod.manifest.name,
                            description = buildString {
                                append(if (mod.manifest.kind == top.aryun.cloudmusic.core.catmod.manifest.ModKind.Neri) "Neri" else "LX")
                                if (mod.manifest.version.isNotBlank()) append(" · ").append(mod.manifest.version)
                                if (mod.manifest.author.isNotBlank()) append(" · ").append(mod.manifest.author)
                                if (mod.manifest.description.isNotBlank()) append("\n").append(mod.manifest.description)
                            },
                            icon = Icons.Outlined.Extension,
                            onClick = { detail = mod },
                            trailingContent = {
                                Switch(
                                    checked = mod.enabled,
                                    onCheckedChange = { scope.launch { manager.setEnabled(mod.manifest.id, it) } },
                                )
                                IconButton(onClick = { deleteTarget = mod }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.set_delete))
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
            onDismissRequest = { if (!busy) showImport = false },
            title = { Text(stringResource(R.string.catmod_install_paste)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = importText,
                        onValueChange = { importText = it; importError = null },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp, max = 260.dp),
                        placeholder = stringResource(R.string.custom_sources_import_hint),
                        maxLines = 12,
                    )
                    importError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy && importText.isNotBlank(),
                    onClick = {
                        busy = true
                        importError = null
                        install(importText.toByteArray(Charsets.UTF_8))
                        showImport = false
                    },
                ) { Text(stringResource(R.string.catmod_install_action)) }
            },
            dismissButton = {
                TextButton(onClick = { showImport = false }, enabled = !busy) {
                    Text(stringResource(R.string.set_cancel))
                }
            },
        )
    }

    detail?.let { mod ->
        val current = mods.firstOrNull { it.manifest.id == mod.manifest.id } ?: mod
        AlertDialog(
            onDismissRequest = { detail = null },
            title = { Text(current.manifest.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ID: ${current.manifest.id}", style = MaterialTheme.typography.bodySmall)
                    if (current.manifest.permissions.isNotEmpty()) {
                        Text(stringResource(R.string.catmod_permissions), style = MaterialTheme.typography.titleSmall)
                        current.manifest.permissions.forEach { perm ->
                            val granted = current.grants.contains(perm)
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Text(perm, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                Switch(
                                    checked = granted,
                                    onCheckedChange = { scope.launch { manager.setGrant(current.manifest.id, perm, it) } },
                                )
                            }
                        }
                    }
                    if (current.manifest.settings.isNotEmpty()) {
                        Text(stringResource(R.string.catmod_settings), style = MaterialTheme.typography.titleSmall)
                        current.manifest.settings.forEach { s ->
                            SettingBaseWidget(
                                title = s.title,
                                description = s.description.ifBlank { null },
                                onClick = if (s.type == ModSettingType.Button) {
                                    { }
                                } else {
                                    {
                                        settingTarget = current to s.key
                                        settingDraft = current.settings[s.key] ?: (s.default?.content.orEmpty())
                                    }
                                },
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { detail = null }) { Text(stringResource(R.string.pl_save)) } },
            dismissButton = null,
        )
    }

    settingTarget?.let { (mod, key) ->
        val setting = mod.manifest.settings.firstOrNull { it.key == key } ?: return@let
        AlertDialog(
            onDismissRequest = { settingTarget = null },
            title = { Text(setting.title) },
            text = {
                OutlinedTextField(
                    value = settingDraft,
                    onValueChange = { settingDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { manager.setSetting(mod.manifest.id, key, settingDraft) }
                    settingTarget = null
                }) { Text(stringResource(R.string.pl_save)) }
            },
            dismissButton = {
                TextButton(onClick = { settingTarget = null }) { Text(stringResource(R.string.set_cancel)) }
            },
        )
    }

    deleteTarget?.let { mod ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.catmod_delete_title)) },
            text = { Text(stringResource(R.string.catmod_delete_desc, mod.manifest.name)) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { manager.uninstall(mod.manifest.id) }
                    deleteTarget = null
                }) { Text(stringResource(R.string.set_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.set_cancel)) }
            },
        )
    }
}
