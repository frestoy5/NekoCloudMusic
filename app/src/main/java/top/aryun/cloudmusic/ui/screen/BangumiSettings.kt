package top.aryun.cloudmusic.ui.screen

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Pages
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Subtitles
import top.aryun.cloudmusic.ui.widgets.AlertDialog
import top.aryun.cloudmusic.ui.widgets.Button
import top.aryun.cloudmusic.ui.widgets.DropdownMenu
import top.aryun.cloudmusic.ui.widgets.DropdownMenuItem
import top.aryun.cloudmusic.ui.widgets.FilledTonalButton
import top.aryun.cloudmusic.ui.widgets.Surface
import top.aryun.cloudmusic.ui.widgets.FilterChip
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.IconButton
import androidx.compose.material3.MaterialTheme
import top.aryun.cloudmusic.ui.widgets.OutlinedTextField
import top.aryun.cloudmusic.ui.widgets.RadioButton
import top.aryun.cloudmusic.ui.widgets.Slider
import androidx.compose.material3.Text
import top.aryun.cloudmusic.ui.widgets.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.aryun.cloudmusic.ui.components.ExpressiveSwitch
import top.aryun.cloudmusic.ui.components.ChoiceStrip
import top.aryun.cloudmusic.ui.components.InlineLoader
import top.aryun.cloudmusic.ui.components.SegmentedGroup
import top.aryun.cloudmusic.ui.components.SettingBlockItem
import top.aryun.cloudmusic.ui.components.SettingNavWidget
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.anime.AnimeRule
import top.aryun.cloudmusic.core.anime.AnimeRuleRepository
import top.aryun.cloudmusic.core.bangumi.BangumiApi
import top.aryun.cloudmusic.core.net.NetworkSettings
import top.aryun.cloudmusic.ui.theme.AppTheme

internal enum class BangumiPage(
    val title: Int,
    val desc: Int,
    val icon: ImageVector,
) {
    PLAY(R.string.bangumi_settings_play_title, R.string.bangumi_settings_play_desc, Icons.Outlined.PlayCircle),
    DANMAKU(R.string.bangumi_settings_danmaku_title, R.string.bangumi_settings_danmaku_desc, Icons.Outlined.Subtitles),
    CONTROLS(R.string.bangumi_settings_controls_title, R.string.bangumi_settings_controls_desc, Icons.Outlined.Keyboard),
    RULES(R.string.bangumi_settings_rules_title, R.string.bangumi_settings_rules_desc, Icons.Outlined.Extension),
    DOWNLOAD(R.string.bangumi_settings_download_title, R.string.bangumi_settings_download_desc, Icons.Outlined.Download),
    APPEARANCE(R.string.bangumi_settings_appearance_title, R.string.bangumi_settings_appearance_desc, Icons.Outlined.Palette),
    SYNC(R.string.bangumi_settings_sync_title, R.string.bangumi_settings_sync_desc, Icons.Outlined.Cloud),
    NETWORK(R.string.bangumi_settings_network_title, R.string.bangumi_settings_network_desc, Icons.Outlined.Language),
    STORAGE(R.string.bangumi_settings_storage_title, R.string.bangumi_settings_storage_desc, Icons.Outlined.Storage),
    ;

    companion object {
        fun fromName(name: String?): BangumiPage? =
            name?.let { value -> entries.firstOrNull { it.name == value } }
    }
}

private data class BangumiPageGroup(val title: Int, val pages: List<BangumiPage>)

private val bangumiPageGroups = listOf(
    BangumiPageGroup(R.string.bangumi_settings_group_play, listOf(BangumiPage.PLAY, BangumiPage.DANMAKU, BangumiPage.CONTROLS)),
    BangumiPageGroup(R.string.bangumi_settings_group_resource, listOf(BangumiPage.RULES, BangumiPage.DOWNLOAD)),
    BangumiPageGroup(R.string.bangumi_settings_group_app, listOf(BangumiPage.APPEARANCE, BangumiPage.SYNC, BangumiPage.NETWORK)),
    BangumiPageGroup(R.string.bangumi_settings_group_other, listOf(BangumiPage.STORAGE)),
)

/**
 * 番剧设置内容：嵌在设置页的 [SettingSection.BANGUMI] 子页里，
 * 顶栏与返回由外层 ExpressiveSettingsScaffold 统一提供，这里只渲染分段内容。
 */
@Composable
internal fun BangumiSettingsSection(
    pageName: String?,
    onPageNameChange: (String?) -> Unit,
) {
    val page = BangumiPage.fromName(pageName)

    BackHandler(enabled = page != null) { onPageNameChange(null) }

    // 番剧设置内部的进入 / 返回也要跟设置总览一样滑动，不能直接闪现。
    AnimatedContent(
        targetState = page,
        transitionSpec = {
            val entering = targetState != null
            if (entering) {
                (slideInHorizontally(tween(220)) { it / 4 } + fadeIn(tween(180))) togetherWith
                    (slideOutHorizontally(tween(220)) { -it / 6 } + fadeOut(tween(120)))
            } else {
                (slideInHorizontally(tween(220)) { -it / 4 } + fadeIn(tween(180))) togetherWith
                    (slideOutHorizontally(tween(220)) { it / 6 } + fadeOut(tween(120)))
            }
        },
        label = "bangumiPage",
    ) { current ->
        if (current == null) {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.bangumi_settings_playback_note),
                    Modifier.padding(horizontal = 32.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                bangumiPageGroups.forEach { group ->
                    SegmentedGroup(title = stringResource(group.title)) {
                        group.pages.forEach { item ->
                            item(key = item.name) {
                                SettingNavWidget(
                                    title = stringResource(item.title),
                                    description = stringResource(item.desc),
                                    icon = item.icon,
                                    iconPlaceholder = true,
                                    onClick = { onPageNameChange(item.name) },
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Column(Modifier.fillMaxWidth()) {
                when (current) {
                    BangumiPage.PLAY -> PlaySettings()
                    BangumiPage.DANMAKU -> DanmakuSettings()
                    BangumiPage.CONTROLS -> VideoControlSettings()
                    BangumiPage.RULES -> RuleSettings()
                    BangumiPage.DOWNLOAD -> DownloadSettings()
                    BangumiPage.APPEARANCE -> AppearanceSettings()
                    BangumiPage.SYNC -> SyncSettings()
                    BangumiPage.NETWORK -> NetworkSettingsPage()
                    BangumiPage.STORAGE -> StorageSettings()
                }
            }
        }
    }
}

@Composable
private fun PlaySettings() {
    val store = AppGraph.bangumiStore
    val settingsRev by store.settingsRevision.collectAsStateWithLifecycle()
    val autoPlay = remember(settingsRev) { store.autoPlay }
    val rememberProgress = remember(settingsRev) { store.rememberProgress }
    val textColor = MaterialTheme.colorScheme.onSurface
    SegmentedGroup {
        item(key = "autoplay") {
            SwitchRow(
                title = R.string.bangumi_settings_autoplay,
                desc = R.string.bangumi_settings_autoplay_desc,
                checked = autoPlay,
                textColor = textColor,
                icon = Icons.Outlined.PlayCircle,
            ) { store.autoPlay = it }
        }
        item(key = "rememberProgress") {
            SwitchRow(
                title = R.string.bangumi_settings_remember_progress,
                desc = R.string.bangumi_settings_remember_progress_desc,
                checked = rememberProgress,
                textColor = textColor,
                icon = Icons.Outlined.Storage,
            ) { store.rememberProgress = it }
        }
    }
}

@Composable
private fun DanmakuSettings() {
    val store = AppGraph.bangumiStore
    val settingsRev by store.settingsRevision.collectAsStateWithLifecycle()
    val showDanmaku = remember(settingsRev) { store.showDanmaku }
    val textColor = MaterialTheme.colorScheme.onSurface
    var opacity by remember { mutableStateOf(store.danmakuOpacity) }
    SegmentedGroup {
        item(key = "showDanmaku") {
            SwitchRow(
                title = R.string.bangumi_settings_show_danmaku,
                desc = R.string.bangumi_settings_show_danmaku_desc,
                checked = showDanmaku,
                textColor = textColor,
                icon = Icons.Outlined.Subtitles,
            ) { store.showDanmaku = it }
        }
        item(key = "opacity") {
            SettingBlockItem(
                title = stringResource(R.string.bangumi_settings_danmaku_opacity) + " " +
                    "%.0f".format(opacity * 100) + "%",
            ) {
                Slider(
                    value = opacity,
                    onValueChange = { opacity = it },
                    valueRange = 0.2f..1f,
                    onValueChangeFinished = { store.danmakuOpacity = opacity },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
internal fun VideoControlSettings() {
    val store = AppGraph.bangumiStore
    val settingsRev by store.settingsRevision.collectAsStateWithLifecycle()
    val gestureSeek = remember(settingsRev) { store.gestureSeek }
    val longPressSpeed = remember(settingsRev) { store.longPressSpeed }
    val speed = remember(settingsRev) { store.holdSpeed }
    val preview = remember(settingsRev) { store.seekPreview }
    val autoPip = remember(settingsRev) { store.autoPip }
    val upscale = remember(settingsRev) { store.superResolution }
    val textColor = MaterialTheme.colorScheme.onSurface
    SegmentedGroup(title = stringResource(R.string.video_settings)) {
        item(key = "gestureSeek") {
            SwitchRow(
                title = R.string.bangumi_settings_gesture_seek,
                desc = R.string.bangumi_settings_gesture_seek_desc,
                checked = gestureSeek,
                textColor = textColor,
                icon = Icons.Rounded.Swipe,
            ) { store.gestureSeek = it }
        }
        item(key = "longPress") {
            SwitchRow(
                title = R.string.bangumi_settings_long_press_speed,
                desc = R.string.bangumi_settings_long_press_speed_desc,
                checked = longPressSpeed,
                textColor = textColor,
                icon = Icons.Rounded.Speed,
            ) { store.longPressSpeed = it }
        }
        if (longPressSpeed) {
            item(key = "holdSpeed") {
                SettingBlockItem(title = stringResource(R.string.video_hold_speed)) {
                    val rates = listOf(1.5f, 2f, 2.5f, 3f)
                    ChoiceStrip(
                        labels = rates.map(::videoSpeedLabel),
                        selectedIndex = rates.indexOf(speed),
                        onSelect = { store.holdSpeed = rates[it] },
                    )
                }
            }
        }
        item(key = "preview") {
            SwitchRow(
                R.string.video_preview, R.string.video_preview_desc, preview,
                textColor, Icons.Rounded.Preview,
            ) { store.seekPreview = it }
        }
        item(key = "autoPip") {
            SwitchRow(
                R.string.video_auto_pip, R.string.video_auto_pip_desc, autoPip,
                textColor, Icons.Rounded.PictureInPictureAlt,
            ) { store.autoPip = it }
        }
        item(key = "upscale") {
            SwitchRow(
                R.string.video_upscale, R.string.video_upscale_desc, upscale,
                textColor, Icons.Rounded.HighQuality,
            ) { store.superResolution = it }
        }
    }
}

@Composable
private fun RuleSettings() {
    val context = LocalContext.current
    val store = AppGraph.bangumiStore
    val settingsRev by store.settingsRevision.collectAsStateWithLifecycle()
    val disabled = remember(settingsRev) { store.disabledRules }
    val customNames = remember(settingsRev) { store.customRules().map { it.name }.toSet() }
    var rules by remember { mutableStateOf<List<AnimeRule>>(emptyList()) }
    var ordered by remember { mutableStateOf<List<AnimeRule>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var nonce by remember { mutableStateOf(0) }
    var query by remember { mutableStateOf("") }
    var showImport by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    var showRepo by remember { mutableStateOf(false) }
    var repoUrl by remember { mutableStateOf(store.rulesUrl) }
    var deleteTarget by remember { mutableStateOf<AnimeRule?>(null) }
    var editTarget by remember { mutableStateOf<AnimeRule?>(null) }
    var dragAccum by remember { mutableStateOf(0f) }
    val scope = rememberCoroutineScope()

    fun moveRule(name: String, direction: Int) {
        val current = ordered.indexOfFirst { it.name == name }
        if (current < 0) return
        val target = current + direction
        if (target !in ordered.indices) return
        ordered = ordered.toMutableList().also {
            val temp = it[current]
            it[current] = it[target]
            it[target] = temp
        }
        store.ruleOrder = ordered.map { it.name }
    }

    LaunchedEffect(nonce) {
        loading = true
        error = null
        runCatching { AnimeRuleRepository.load(force = nonce > 0) }
            .onSuccess {
                rules = it
                ordered = it
            }
            .onFailure { error = it.message ?: "规则加载失败" }
        loading = false
    }

    val localLabel = stringResource(R.string.bangumi_rules_local)
    val filtered = ordered.filter { rule ->
        query.isBlank() ||
            rule.name.contains(query, ignoreCase = true) ||
            ruleHost(rule.baseUrl, localLabel).contains(query, ignoreCase = true)
    }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            Column(
                Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.bangumi_rules_my_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(R.string.bangumi_rules_my_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                        )
                    }
                    Icon(
                        Icons.Outlined.Extension,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f),
                        modifier = Modifier.size(42.dp),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = {
                        importText = ""
                        importError = null
                        showImport = true
                    }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.bangumi_rules_add))
                    }
                    FilledTonalButton(onClick = {
                        repoUrl = store.rulesUrl
                        showRepo = true
                    }) {
                        Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.bangumi_rules_repo))
                    }
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            placeholder = stringResource(R.string.bangumi_rules_search_hint),
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(20.dp))
            },
            singleLine = true,
            shape = RoundedCornerShape(22.dp),
        )

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = true,
                onClick = {},
                label = { Text(stringResource(R.string.bangumi_rules_filter_all, ordered.size)) },
            )
            FilterChip(
                selected = false,
                enabled = false,
                onClick = {},
                label = { Text(stringResource(R.string.bangumi_rules_filter_updatable, 0)) },
            )
            Spacer(Modifier.weight(1f))
            TextButton(
                enabled = !loading,
                onClick = { nonce++ },
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.bangumi_rules_update_all))
            }
        }

        if (loading) {
            InlineLoader()
        }
        error?.let {
            Text(
                it,
                Modifier.padding(horizontal = 20.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (!loading && error == null && filtered.isEmpty()) {
            Text(
                stringResource(R.string.bangumi_rules_empty),
                Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        filtered.forEach { rule ->
            val index = ordered.indexOfFirst { it.name == rule.name }
            key(rule.name) {
                RuleCard(
                    rule = rule,
                    enabled = rule.name !in disabled,
                    host = ruleHost(rule.baseUrl, localLabel),
                    custom = rule.name in customNames,
                    canMoveUp = index > 0,
                    canMoveDown = index in 0 until ordered.lastIndex,
                    onToggle = { store.setRuleEnabled(rule.name, !(rule.name !in disabled)) },
                    onMoveUp = { moveRule(rule.name, -1) },
                    onMoveDown = { moveRule(rule.name, 1) },
                    onDelete = { deleteTarget = rule },
                    onClick = { editTarget = rule },
                    dragHandleModifier = Modifier.pointerInput(rule.name, query.isBlank()) {
                        if (query.isNotBlank()) return@pointerInput
                        val threshold = 72.dp.toPx()
                        detectDragGesturesAfterLongPress(
                            onDragStart = { dragAccum = 0f },
                            onDrag = { change, amount ->
                                change.consume()
                                dragAccum += amount.y
                                while (dragAccum > threshold) {
                                    moveRule(rule.name, 1)
                                    dragAccum -= threshold
                                }
                                while (dragAccum < -threshold) {
                                    moveRule(rule.name, -1)
                                    dragAccum += threshold
                                }
                            },
                            onDragEnd = { dragAccum = 0f },
                            onDragCancel = { dragAccum = 0f },
                        )
                    },
                )
            }
        }
    }

    if (showImport) {
        AlertDialog(
            onDismissRequest = { if (!importing) showImport = false },
            title = { Text(stringResource(R.string.bangumi_rules_import_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.bangumi_rules_import_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = importText,
                        onValueChange = {
                            importText = it
                            importError = null
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 130.dp, max = 240.dp),
                        placeholder = stringResource(R.string.bangumi_rules_import_hint),
                        maxLines = 10,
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
                            runCatching { AnimeRuleRepository.importRules(importText) }
                                .onSuccess { imported ->
                                    importing = false
                                    showImport = false
                                    query = ""
                                    nonce++
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.bangumi_rules_import_done, imported.size),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                                .onFailure {
                                    importing = false
                                    importError = it.message ?: context.getString(R.string.bangumi_rules_import_failed)
                                }
                        }
                    },
                ) { Text(if (importing) stringResource(R.string.bangumi_rules_importing) else stringResource(R.string.bangumi_rules_import_action)) }
            },
            dismissButton = {
                TextButton(onClick = { showImport = false }, enabled = !importing) {
                    Text(stringResource(R.string.set_cancel))
                }
            },
        )
    }

    if (showRepo) {
        AlertDialog(
            onDismissRequest = { showRepo = false },
            title = { Text(stringResource(R.string.bangumi_rules_repo_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.bangumi_rules_repo_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = repoUrl,
                        onValueChange = { repoUrl = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = stringResource(R.string.bangumi_rules_repo_hint),
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    store.rulesUrl = repoUrl
                    showRepo = false
                    nonce++
                    Toast.makeText(
                        context,
                        context.getString(R.string.bangumi_settings_rules_saved),
                        Toast.LENGTH_SHORT,
                    ).show()
                }) { Text(stringResource(R.string.bangumi_settings_rules_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showRepo = false }) { Text(stringResource(R.string.set_cancel)) }
            },
        )
    }

    editTarget?.let { target ->
        val enabled = target.name !in disabled
        val index = ordered.indexOfFirst { it.name == target.name }
        AlertDialog(
            onDismissRequest = { editTarget = null },
            title = { Text(target.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        ruleHost(target.baseUrl, localLabel),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "v${target.version.ifBlank { "1.0" }} · " +
                            if (enabled) stringResource(R.string.bangumi_rules_status_passed)
                            else stringResource(R.string.bangumi_rules_status_disabled),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(
                        onClick = { store.setRuleEnabled(target.name, !enabled) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            stringResource(if (enabled) R.string.bangumi_rules_disable else R.string.bangumi_rules_enable),
                            Modifier.fillMaxWidth(),
                        )
                    }
                    TextButton(
                        enabled = index > 0,
                        onClick = { moveRule(target.name, -1) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.bangumi_rules_move_up), Modifier.fillMaxWidth())
                    }
                    TextButton(
                        enabled = index in 0 until ordered.lastIndex,
                        onClick = { moveRule(target.name, 1) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.bangumi_rules_move_down), Modifier.fillMaxWidth())
                    }
                    if (target.name in customNames) {
                        TextButton(
                            onClick = {
                                editTarget = null
                                deleteTarget = target
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.set_delete), Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { editTarget = null }) {
                    Text(stringResource(R.string.anime_player_close))
                }
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.bangumi_rules_delete_title)) },
            text = { Text(stringResource(R.string.bangumi_rules_delete_desc, target.name)) },
            confirmButton = {
                TextButton(onClick = {
                    store.removeCustomRule(target.name)
                    ordered = ordered.filterNot { it.name == target.name }
                    deleteTarget = null
                }) { Text(stringResource(R.string.set_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.set_cancel)) }
            },
        )
    }
}

private fun ruleHost(baseUrl: String, fallback: String): String {
    val value = baseUrl.trim()
    if (value.isBlank()) return fallback
    return runCatching { java.net.URI(value).host }.getOrNull()?.ifBlank { value } ?: value
}

@Composable
private fun RuleCard(
    rule: AnimeRule,
    enabled: Boolean,
    host: String,
    custom: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggle: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
    onClick: () -> Unit,
    dragHandleModifier: Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val statusText = when {
        !enabled -> stringResource(R.string.bangumi_rules_status_disabled)
        rule.requiresCaptcha -> stringResource(R.string.bangumi_rules_status_captcha)
        else -> stringResource(R.string.bangumi_rules_status_passed)
    }
    val statusBg = when {
        !enabled -> MaterialTheme.colorScheme.surfaceVariant
        rule.requiresCaptcha -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val statusFg = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        rule.requiresCaptcha -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Extension,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    rule.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(
                    host,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "v${rule.version.ifBlank { "1.0" }}",
                        Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        statusText,
                        Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(statusBg)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = statusFg,
                    )
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.bangumi_rules_more))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(if (enabled) R.string.bangumi_rules_disable else R.string.bangumi_rules_enable)) },
                        onClick = {
                            menuOpen = false
                            onToggle()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.bangumi_rules_move_up)) },
                        enabled = canMoveUp,
                        onClick = {
                            menuOpen = false
                            onMoveUp()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.bangumi_rules_move_down)) },
                        enabled = canMoveDown,
                        onClick = {
                            menuOpen = false
                            onMoveDown()
                        },
                    )
                    if (custom) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.set_delete)) },
                            onClick = {
                                menuOpen = false
                                onDelete()
                            },
                        )
                    }
                }
            }
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .then(dragHandleModifier),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.DragHandle,
                    contentDescription = stringResource(R.string.bangumi_rules_drag),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DownloadSettings() {
    val store = AppGraph.bangumiStore
    val settingsRev by store.settingsRevision.collectAsStateWithLifecycle()
    val wifiOnly = remember(settingsRev) { store.wifiOnlyDownload }
    val threads = remember(settingsRev) { store.downloadThreads }
    val textColor = MaterialTheme.colorScheme.onSurface
    SegmentedGroup {
        item(key = "wifiOnly") {
            SwitchRow(
                title = R.string.bangumi_settings_wifi_only,
                desc = R.string.bangumi_settings_wifi_only_desc,
                checked = wifiOnly,
                textColor = textColor,
                icon = Icons.Outlined.Download,
            ) { store.wifiOnlyDownload = it }
        }
        item(key = "threads") {
            SettingBlockItem(
                title = stringResource(R.string.bangumi_settings_download_threads) + "：${threads}",
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (n in 1..5) {
                        FilterChip(
                            selected = threads == n,
                            onClick = { store.downloadThreads = n },
                            label = { Text(n.toString()) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppearanceSettings() {
    val store = AppGraph.bangumiStore
    val settingsRev by store.settingsRevision.collectAsStateWithLifecycle()
    val showRating = remember(settingsRev) { store.showRating }
    val gridColumns = remember(settingsRev) { store.gridColumns }
    val textColor = MaterialTheme.colorScheme.onSurface
    SegmentedGroup {
        item(key = "showRating") {
            SwitchRow(
                title = R.string.bangumi_settings_show_rating,
                desc = R.string.bangumi_settings_show_rating_desc,
                checked = showRating,
                textColor = textColor,
                icon = Icons.Outlined.Palette,
            ) { store.showRating = it }
        }
        item(key = "columns") {
            SettingBlockItem(title = stringResource(R.string.bangumi_settings_columns)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (n in 2..3) {
                        FilterChip(
                            selected = gridColumns == n,
                            onClick = { store.gridColumns = n },
                            label = { Text("$n") },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NetworkSettingsPage() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rev by NetworkSettings.revision.collectAsStateWithLifecycle()
    val textColor = if (AppTheme.isDark()) Color.White else Color.Black
    var picker by remember { mutableStateOf<NetworkPicker?>(null) }
    var proxyUrl by remember { mutableStateOf(NetworkSettings.proxyUrl) }
    var testUrl by remember { mutableStateOf(NetworkSettings.proxyTestUrl) }
    var testing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    val bangumiMode = remember(rev) { NetworkSettings.bangumiAcceleration }
    val rulesMode = remember(rev) { NetworkSettings.rulesMirror }
    val imageMode = remember(rev) { NetworkSettings.imageAcceleration }
    val proxyEnabled = remember(rev) { NetworkSettings.proxyEnabled }

    SegmentedGroup(title = stringResource(R.string.network_accel_title)) {
        item(key = "accelBangumi") {
            NetworkModeRow(
                icon = Icons.Outlined.Language,
                title = R.string.network_bangumi_title,
                desc = R.string.network_bangumi_desc,
                value = modeText(bangumiModes, bangumiMode),
                textColor = textColor,
            ) { picker = NetworkPicker.BANGUMI }
        }
        item(key = "accelRules") {
            NetworkModeRow(
                icon = Icons.Outlined.Extension,
                title = R.string.network_rules_title,
                desc = R.string.network_rules_desc,
                value = modeText(rulesModes, rulesMode),
                textColor = textColor,
            ) { picker = NetworkPicker.RULES }
        }
        item(key = "accelImage") {
            NetworkModeRow(
                icon = Icons.Outlined.Palette,
                title = R.string.network_image_title,
                desc = R.string.network_image_desc,
                value = modeText(imageModes, imageMode),
                textColor = textColor,
            ) { picker = NetworkPicker.IMAGE }
        }
    }

    SegmentedGroup(title = stringResource(R.string.network_proxy_title)) {
        item(key = "proxyEnable") {
            SwitchRow(
                title = R.string.network_proxy_enable,
                desc = R.string.network_proxy_enable_desc,
                checked = proxyEnabled,
                textColor = textColor,
                icon = Icons.Outlined.Language,
            ) { enabled ->
                if (enabled && NetworkSettings.proxyUrl.isBlank()) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.network_proxy_need_url),
                        Toast.LENGTH_SHORT,
                    ).show()
                } else {
                    NetworkSettings.proxyEnabled = enabled
                }
            }
        }
        item(key = "proxyConfig") {
            SettingBlockItem(
                title = stringResource(R.string.network_proxy_config),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = proxyUrl,
                    onValueChange = { proxyUrl = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.network_proxy_url),
                    placeholder = stringResource(R.string.network_proxy_url_hint),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = testUrl,
                    onValueChange = { testUrl = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.network_proxy_test_url),
                    placeholder = stringResource(R.string.network_proxy_test_url_hint),
                    singleLine = true,
                )
                Button(
                    enabled = !testing,
                    onClick = {
                        if (proxyUrl.isBlank()) {
                            message = context.getString(R.string.network_proxy_need_url)
                            return@Button
                        }
                        if (NetworkSettings.parseProxy(proxyUrl) == null) {
                            message = context.getString(R.string.network_proxy_invalid)
                            return@Button
                        }
                        NetworkSettings.proxyUrl = proxyUrl
                        NetworkSettings.proxyTestUrl = testUrl
                        testing = true
                        message = null
                        scope.launch {
                            val result = NetworkSettings.testProxy(proxyUrl, testUrl)
                            testing = false
                            result.onSuccess {
                                NetworkSettings.proxyEnabled = true
                                message = context.getString(R.string.network_proxy_test_ok)
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.network_proxy_test_ok),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }.onFailure {
                                NetworkSettings.proxyEnabled = false
                                message = context.getString(
                                    R.string.network_proxy_test_fail,
                                    it.message ?: "",
                                )
                            }
                        }
                    },
                ) {
                    Text(
                        if (testing) stringResource(R.string.network_proxy_testing)
                        else stringResource(R.string.network_proxy_save_test),
                    )
                }
                message?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (it == context.getString(R.string.network_proxy_test_ok)) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                }
                Text(
                    stringResource(R.string.network_proxy_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    picker?.let { kind ->
        val (title, options, current) = when (kind) {
            NetworkPicker.BANGUMI -> Triple(R.string.network_bangumi_title, bangumiModes, bangumiMode)
            NetworkPicker.RULES -> Triple(R.string.network_rules_title, rulesModes, rulesMode)
            NetworkPicker.IMAGE -> Triple(R.string.network_image_title, imageModes, imageMode)
        }
        ModePickerDialog(
            title = title,
            options = options,
            current = current,
            onSelect = { id ->
                when (kind) {
                    NetworkPicker.BANGUMI -> NetworkSettings.bangumiAcceleration = id
                    NetworkPicker.RULES -> {
                        NetworkSettings.rulesMirror = id
                        AppGraph.bangumiStore.rulesUrl = ""
                    }
                    NetworkPicker.IMAGE -> NetworkSettings.imageAcceleration = id
                }
                picker = null
            },
            onDismiss = { picker = null },
        )
    }
}

private enum class NetworkPicker { BANGUMI, RULES, IMAGE }

private data class NetworkModeOption(val id: String, val label: Int, val desc: Int)

private val bangumiModes = listOf(
    NetworkModeOption(NetworkSettings.BANGUMI_DIRECT, R.string.network_mode_direct, R.string.network_bangumi_direct_desc),
    NetworkModeOption(NetworkSettings.BANGUMI_MIRROR, R.string.network_mode_mirror, R.string.network_bangumi_mirror_desc),
)

private val rulesModes = listOf(
    NetworkModeOption(NetworkSettings.RULES_GHPROXY, R.string.network_mode_ghproxy, R.string.network_rules_ghproxy_desc),
    NetworkModeOption(NetworkSettings.RULES_GHFAST, R.string.network_mode_ghfast, R.string.network_rules_ghfast_desc),
    NetworkModeOption(NetworkSettings.RULES_GITCODE, R.string.network_mode_gitcode, R.string.network_rules_gitcode_desc),
    NetworkModeOption(NetworkSettings.RULES_DIRECT, R.string.network_mode_direct, R.string.network_rules_direct_desc),
)

private val imageModes = listOf(
    NetworkModeOption(NetworkSettings.IMAGE_DIRECT, R.string.network_mode_direct, R.string.network_image_direct_desc),
    NetworkModeOption(NetworkSettings.IMAGE_MIRROR, R.string.network_mode_mirror, R.string.network_image_mirror_desc),
)

@Composable
private fun modeText(options: List<NetworkModeOption>, id: String): String {
    val label = options.firstOrNull { it.id == id }?.label
    return if (label != null) stringResource(label) else id
}

@Composable
private fun NetworkModeRow(
    icon: ImageVector,
    @androidx.annotation.StringRes title: Int,
    @androidx.annotation.StringRes desc: Int,
    value: String,
    textColor: Color,
    onClick: () -> Unit,
) {
    SettingNavWidget(
        title = stringResource(title),
        description = stringResource(desc),
        icon = icon,
        iconPlaceholder = true,
        onClick = onClick,
        trailing = {
            // value 传进来的是 @StringRes 的文本或 current id；标签在调用处已转成可读值
            Text(
                value,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 8.dp),
            )
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
            )
        },
    )
}

@Composable
private fun ModePickerDialog(
    @androidx.annotation.StringRes title: Int,
    options: List<NetworkModeOption>,
    current: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = {
            Column {
                options.forEach { option ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(option.id) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = option.id == current,
                            onClick = { onSelect(option.id) },
                        )
                        Column(Modifier.padding(start = 8.dp)) {
                            Text(stringResource(option.label))
                            Text(
                                stringResource(option.desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.set_cancel))
            }
        },
    )
}

@Composable
private fun SyncSettings() {
    val context = LocalContext.current
    val store = AppGraph.bangumiStore
    val scope = rememberCoroutineScope()
    val textColor = if (AppTheme.isDark()) Color.White else Color.Black
    var username by remember { mutableStateOf(store.syncUsername) }
    var token by remember { mutableStateOf(store.syncToken) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showClear by remember { mutableStateOf(false) }

    SegmentedGroup {
      item(key = "sync") {
        SettingBlockItem(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                stringResource(R.string.bangumi_settings_sync_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.bangumi_settings_sync_username),
                singleLine = true,
            )
            OutlinedTextField(
                value = token,
                onValueChange = { token = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.bangumi_settings_sync_token),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
            )
            Button(
                enabled = !busy,
                onClick = {
                    store.syncUsername = username
                    store.syncToken = token
                    busy = true
                    error = null
                    scope.launch {
                        runCatching { BangumiApi.userCollections(username, token) }
                            .onSuccess { entries ->
                                if (entries.isEmpty()) {
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.bangumi_settings_sync_empty),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                } else {
                                    store.replaceCollections(entries)
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.bangumi_settings_sync_success, entries.size),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            }
                            .onFailure {
                                error = it.message ?: "Bangumi"
                                Toast.makeText(
                                    context,
                                    context.getString(
                                        R.string.bangumi_settings_sync_failed,
                                        error.orEmpty(),
                                    ),
                                    Toast.LENGTH_LONG,
                                ).show()
                            }
                        busy = false
                    }
                },
            ) {
                Text(
                    if (busy) stringResource(R.string.bangumi_loading)
                    else stringResource(R.string.bangumi_settings_sync_button),
                )
            }
            error?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Text(
                "${stringResource(R.string.bangumi_collection_search)}: ${store.collectionCount()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = { showClear = true }) {
                Text(stringResource(R.string.bangumi_settings_clear))
            }
        }
      }
    }
    if (showClear) {
        AlertDialog(
            onDismissRequest = { showClear = false },
            title = { Text(stringResource(R.string.bangumi_settings_clear)) },
            text = { Text(stringResource(R.string.bangumi_settings_clear_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    store.clearCollections()
                    showClear = false
                    Toast.makeText(
                        context,
                        context.getString(R.string.bangumi_settings_clear_done),
                        Toast.LENGTH_SHORT,
                    ).show()
                }) { Text(stringResource(R.string.bangumi_detail_remove)) }
            },
            dismissButton = {
                TextButton(onClick = { showClear = false }) {
                    Text(stringResource(R.string.bangumi_detail_back))
                }
            },
        )
    }
}

@Composable
private fun StorageSettings() {
    val context = LocalContext.current
    val store = AppGraph.bangumiStore
    var showClear by remember { mutableStateOf(false) }
    SegmentedGroup {
      item(key = "storage") {
        SettingBlockItem(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                stringResource(R.string.bangumi_settings_storage_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.bangumi_collection_search) + ": " + store.collectionCount(),
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = { showClear = true }) {
                Text(stringResource(R.string.bangumi_settings_clear))
            }
        }
      }
    }
    if (showClear) {
        AlertDialog(
            onDismissRequest = { showClear = false },
            title = { Text(stringResource(R.string.bangumi_settings_clear)) },
            text = { Text(stringResource(R.string.bangumi_settings_clear_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    store.clearCollections()
                    showClear = false
                    Toast.makeText(
                        context,
                        context.getString(R.string.bangumi_settings_clear_done),
                        Toast.LENGTH_SHORT,
                    ).show()
                }) { Text(stringResource(R.string.bangumi_detail_remove)) }
            },
            dismissButton = {
                TextButton(onClick = { showClear = false }) {
                    Text(stringResource(R.string.bangumi_detail_back))
                }
            },
        )
    }
}
