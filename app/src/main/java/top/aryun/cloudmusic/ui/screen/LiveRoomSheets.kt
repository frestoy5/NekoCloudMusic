@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package top.aryun.cloudmusic.ui.screen

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import top.aryun.cloudmusic.ui.components.ExpressiveSwitch
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.net.BiliApi
import top.aryun.cloudmusic.core.net.BiliLiveBlockInfo
import top.aryun.cloudmusic.core.net.BiliLiveBlockedUser
import top.aryun.cloudmusic.core.net.BiliLiveMedalEntry
import top.aryun.cloudmusic.core.net.BiliLiveMedalState
import top.aryun.cloudmusic.core.net.BiliLivePlayInfo
import top.aryun.cloudmusic.core.net.BiliLiveRankItem
import top.aryun.cloudmusic.core.net.BiliLiveRankType
import top.aryun.cloudmusic.core.net.BiliLiveRoom
import top.aryun.cloudmusic.core.net.BiliLiveRoute
import top.aryun.cloudmusic.ui.components.PageLoader
import top.aryun.cloudmusic.ui.components.formatCount
import java.util.Locale

@Composable
internal fun LiveChoiceSheet(
    title: String,
    items: List<LiveChoiceItem>,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            Text(
                title,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
            if (items.isEmpty()) {
                Text(
                    stringResource(R.string.live_no_stream),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(20.dp),
                )
            } else {
                items.forEach { item ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(item.key) }
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = item.selected, onClick = null)
                        Text(
                            item.label,
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun LiveRouteSheet(
    routes: List<BiliLiveRoute>,
    current: BiliLiveRoute?,
    onDismiss: () -> Unit,
    onSelect: (BiliLiveRoute) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 12.dp),
        ) {
            Text(
                stringResource(R.string.live_route_title),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
            if (routes.isEmpty()) {
                Text(
                    stringResource(R.string.live_route_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(20.dp),
                )
            } else {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                    itemsIndexed(routes) { _, route ->
                        val selected = route == current
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(route) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = selected, onClick = null)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${protocolLabel(route.protocolName)} · " +
                                        "${route.formatName.uppercase(Locale.ROOT)} · " +
                                        route.codecName.uppercase(Locale.ROOT),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    route.host,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (selected) {
                                Text(
                                    stringResource(R.string.live_route_current),
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LiveBlockSheet(
    blockInfo: BiliLiveBlockInfo,
    busy: Boolean,
    isLoggedIn: Boolean,
    onAddKeyword: (String) -> Unit,
    onAddUser: (String) -> Unit,
    onRemoveKeyword: (String) -> Unit,
    onRemoveUser: (BiliLiveBlockedUser) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tab by remember { mutableStateOf(0) }
    var keyword by remember { mutableStateOf("") }
    var uidText by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
        ) {
            Text(
                stringResource(R.string.live_block_title),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            TabRow(
                selectedTabIndex = tab,
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                contentColor = MaterialTheme.colorScheme.primary,
            ) {
                Tab(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    text = { Text(stringResource(R.string.live_block_keywords)) },
                )
                Tab(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    text = { Text(stringResource(R.string.live_block_users)) },
                )
            }
            if (!isLoggedIn) {
                Text(
                    stringResource(R.string.live_not_login),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = if (tab == 0) keyword else uidText,
                    onValueChange = { value ->
                        if (tab == 0) keyword = value else uidText = value.filter(Char::isDigit)
                    },
                    singleLine = true,
                    enabled = isLoggedIn,
                    modifier = Modifier.weight(1f),
                    placeholder = {
                        Text(
                            stringResource(
                                if (tab == 0) {
                                    R.string.live_block_keyword_hint
                                } else {
                                    R.string.live_block_user_hint
                                },
                            ),
                        )
                    },
                )
                IconButton(
                    onClick = {
                        if (tab == 0) {
                            onAddKeyword(keyword)
                            keyword = ""
                        } else {
                            onAddUser(uidText)
                            uidText = ""
                        }
                    },
                    enabled = isLoggedIn && !busy &&
                        (if (tab == 0) keyword.isNotBlank() else uidText.isNotBlank()),
                ) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = stringResource(
                            if (tab == 0) R.string.live_block_add_keyword else R.string.live_block_add_user,
                        ),
                    )
                }
            }
            val isEmpty = if (tab == 0) blockInfo.keywords.isEmpty() else blockInfo.users.isEmpty()
            if (isEmpty) {
                Text(
                    stringResource(R.string.live_block_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                    if (tab == 0) {
                        itemsIndexed(blockInfo.keywords) { _, word ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    word,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { onRemoveKeyword(word) },
                                    enabled = !busy,
                                ) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = stringResource(R.string.live_block_title),
                                    )
                                }
                            }
                        }
                    } else {
                        itemsIndexed(blockInfo.users) { _, user ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        user.name.ifBlank { "UID ${user.uid}" },
                                        color = MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    Text(
                                        "UID ${user.uid}",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveUser(user) },
                                    enabled = !busy,
                                ) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = stringResource(R.string.live_block_title),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LiveDanmakuSettingsSheet(
    settings: LiveDanmakuSettings,
    onChange: (LiveDanmakuSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                stringResource(R.string.live_danmaku_settings),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            LiveSwitchRow(
                label = stringResource(R.string.live_danmaku_enabled),
                checked = settings.enabled,
                onCheckedChange = { onChange(settings.copy(enabled = it)) },
            )
            LiveSliderRow(
                label = stringResource(R.string.live_danmaku_opacity),
                valueText = "${(settings.opacity * 100).toInt()}%",
                value = settings.opacity,
                range = 0.2f..1f,
                onChange = { onChange(settings.copy(opacity = it)) },
            )
            LiveSliderRow(
                label = stringResource(R.string.live_danmaku_font_size),
                valueText = String.format(Locale.getDefault(), "%.1fx", settings.fontScale),
                value = settings.fontScale,
                range = 0.7f..1.6f,
                onChange = { onChange(settings.copy(fontScale = it)) },
            )
            LiveSliderRow(
                label = stringResource(R.string.live_danmaku_area),
                valueText = "${(settings.showArea * 100).toInt()}%",
                value = settings.showArea,
                range = 0.2f..0.8f,
                onChange = { onChange(settings.copy(showArea = it)) },
            )
            LiveSliderRow(
                label = stringResource(R.string.live_danmaku_speed),
                valueText = String.format(Locale.getDefault(), "%.2fx", settings.speed),
                value = settings.speed,
                range = 0.6f..1.8f,
                onChange = { onChange(settings.copy(speed = it)) },
            )
            LiveSwitchRow(
                label = stringResource(R.string.live_danmaku_colorful),
                checked = settings.blockColorful,
                onCheckedChange = { onChange(settings.copy(blockColorful = it)) },
            )
            Text(
                stringResource(R.string.live_danmaku_block_type),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(top = 10.dp),
            )
            LiveSwitchRow(
                label = stringResource(R.string.live_danmaku_block_scroll),
                checked = settings.blockScroll,
                onCheckedChange = { onChange(settings.copy(blockScroll = it)) },
            )
            LiveSwitchRow(
                label = stringResource(R.string.live_danmaku_block_top),
                checked = settings.blockTop,
                onCheckedChange = { onChange(settings.copy(blockTop = it)) },
            )
            LiveSwitchRow(
                label = stringResource(R.string.live_danmaku_block_bottom),
                checked = settings.blockBottom,
                onCheckedChange = { onChange(settings.copy(blockBottom = it)) },
            )
        }
    }
}

@Composable
private fun LiveSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        ExpressiveSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun LiveSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Text(
                valueText,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
        )
    }
}

@Composable
internal fun LiveMedalSheet(
    anchorUid: Long,
    onMedalChanged: (BiliLiveMedalState) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var items by remember { mutableStateOf<List<BiliLiveMedalEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(false) }
    var page by remember { mutableIntStateOf(1) }

    suspend fun load(nextPage: Int) {
        val panel = runCatching { BiliApi.liveFansMedalPanel(page = nextPage, pageSize = 30) }
        if (panel.isSuccess) {
            val value = panel.getOrNull() ?: return
            items = if (nextPage == 1) value.items else items + value.items
            hasMore = value.hasMore
            page = nextPage
            error = null
        } else {
            error = panel.exceptionOrNull()?.message
        }
    }

    LaunchedEffect(Unit) {
        if (BiliApi.isLoggedIn) {
            loading = true
            load(1)
            loading = false
        } else {
            loading = false
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
        ) {
            Text(
                stringResource(R.string.live_medal_title),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            when {
                loading && items.isEmpty() -> {
                    Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                        PageLoader()
                    }
                }
                error != null && items.isEmpty() -> {
                    Text(
                        error.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 20.dp),
                    )
                }
                items.isEmpty() -> {
                    Text(
                        if (BiliApi.isLoggedIn) {
                            stringResource(R.string.live_medal_none)
                        } else {
                            stringResource(R.string.live_not_login)
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
                else -> {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                        itemsIndexed(items) { _, entry ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                LiveMedalBadge(
                                    name = entry.medal.name,
                                    level = entry.medal.level,
                                    colorStart = entry.medal.colorStart,
                                    colorText = entry.medal.colorText,
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        entry.anchorName.ifBlank { "UID ${entry.medal.ruid}" },
                                        color = MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    if (entry.wearing) {
                                        Text(
                                            stringResource(R.string.live_medal_current),
                                            color = MaterialTheme.colorScheme.primary,
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                }
                                TextButton(
                                    enabled = !busy && BiliApi.isLoggedIn,
                                    onClick = {
                                        busy = true
                                        scope.launch {
                                            val ok = runCatching {
                                                if (entry.wearing) {
                                                    BiliApi.takeOffLiveMedal()
                                                } else {
                                                    BiliApi.wearLiveMedal(entry.medal.id)
                                                }
                                            }.isSuccess
                                            busy = false
                                            if (!ok) {
                                                Toast.makeText(
                                                    context,
                                                    context.getString(R.string.live_medal_action_fail),
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                            } else {
                                                items = items.map {
                                                    if (entry.wearing) {
                                                        it.copy(wearing = false)
                                                    } else if (it.medal.id == entry.medal.id) {
                                                        it.copy(wearing = true)
                                                    } else {
                                                        it.copy(wearing = false)
                                                    }
                                                }
                                                onMedalChanged(
                                                    if (entry.wearing) {
                                                        BiliLiveMedalState(hasMedal = true, current = null)
                                                    } else {
                                                        BiliLiveMedalState(
                                                            hasMedal = true,
                                                            current = entry.medal,
                                                        )
                                                    },
                                                )
                                            }
                                        }
                                    },
                                ) {
                                    Text(
                                        stringResource(
                                            if (entry.wearing) {
                                                R.string.live_medal_take_off
                                            } else {
                                                R.string.live_medal_wear
                                            },
                                        ),
                                    )
                                }
                            }
                        }
                        if (hasMore) {
                            item {
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            loading = true
                                            load(page + 1)
                                            loading = false
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(stringResource(R.string.bili_up_load_more))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LiveRankSheet(
    roomId: Long,
    anchorUid: Long,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    var rankType by remember { mutableStateOf(BiliLiveRankType.ONLINE) }
    var items by remember { mutableStateOf<List<BiliLiveRankItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(rankType) {
        loading = true
        error = null
        val result = runCatching { BiliApi.liveContributionRank(roomId, anchorUid, rankType) }
        loading = false
        if (result.isSuccess) {
            items = result.getOrDefault(emptyList())
        } else {
            items = emptyList()
            error = result.exceptionOrNull()?.message
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            Text(
                stringResource(R.string.live_rank_title),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            TabRow(
                selectedTabIndex = rankType.ordinal,
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                contentColor = MaterialTheme.colorScheme.primary,
            ) {
                BiliLiveRankType.values().forEach { type ->
                    Tab(
                        selected = rankType == type,
                        onClick = { rankType = type },
                        text = { Text(rankTitle(context, type)) },
                    )
                }
            }
            when {
                loading -> {
                    Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                        PageLoader()
                    }
                }
                error != null -> {
                    Text(
                        error.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(20.dp),
                    )
                }
                items.isEmpty() -> {
                    Text(
                        stringResource(R.string.live_rank_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(20.dp),
                    )
                }
                else -> {
                    LazyColumn(
                        Modifier.fillMaxWidth().heightIn(max = 440.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        itemsIndexed(items) { index, item ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    "${index + 1}",
                                    color = if (index < 3) {
                                        androidx.compose.ui.graphics.Color(0xFFFFC857)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.width(24.dp),
                                )
                                LiveAvatar(item.face, 32.dp)
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        item.name,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (item.medalName.isNotBlank()) {
                                        Text(
                                            "${item.medalName} ${item.medalLevel}",
                                            color = MaterialTheme.colorScheme.primary,
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                }
                                Text(
                                    formatCount(item.score),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LiveReportDialog(
    onSelect: (Int, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val reasons = listOf(
        1 to R.string.live_report_reason_1,
        2 to R.string.live_report_reason_2,
        3 to R.string.live_report_reason_3,
        4 to R.string.live_report_reason_4,
        5 to R.string.live_report_reason_5,
        6 to R.string.live_report_reason_6,
        0 to R.string.live_report_reason_7,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.live_report_title)) },
        text = {
            Column {
                reasons.forEach { (id, labelRes) ->
                    val label = context.getString(labelRes)
                    TextButton(
                        onClick = {
                            onSelect(id, label)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(label)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.live_cancel))
            }
        },
    )
}

@Composable
internal fun LiveSleepDialog(
    sleepActive: Boolean,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.live_sleep_title)) },
        text = {
            Column {
                listOf(15, 30, 60, 120).forEach { minutes ->
                    TextButton(
                        onClick = {
                            onSelect(minutes)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.live_sleep_minutes, minutes))
                    }
                }
                if (sleepActive) {
                    TextButton(
                        onClick = {
                            onSelect(0)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.live_sleep_off))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.live_cancel))
            }
        },
    )
}

@Composable
internal fun LivePlayInfoDialog(
    info: BiliLiveRoom,
    playInfo: BiliLivePlayInfo?,
    route: BiliLiveRoute?,
    qualityLabel: String,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.live_play_info)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LiveInfoLine(stringResource(R.string.live_quality), qualityLabel)
                LiveInfoLine(stringResource(R.string.live_route), protocolLabel(route?.protocolName.orEmpty()))
                LiveInfoLine(
                    stringResource(R.string.live_play_info_format),
                    route?.formatName.orEmpty().uppercase(Locale.ROOT),
                )
                LiveInfoLine(
                    stringResource(R.string.live_play_info_codec),
                    route?.codecName.orEmpty().uppercase(Locale.ROOT),
                )
                LiveInfoLine(stringResource(R.string.live_route_host), route?.host.orEmpty())
                LiveInfoLine(
                    stringResource(R.string.live_play_info_protocol),
                    "HLS / HTTP-FLV",
                )
                if (playInfo != null) {
                    LiveInfoLine(
                        stringResource(R.string.live_quality),
                        playInfo.availableQualities.joinToString(" / ") { "${it.name}(${it.qn})" },
                    )
                    Text(
                        "platform=web · ptype=8 · qn=${route?.qn ?: 0}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                if (route != null) {
                    Text(
                        route.url,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    info.background.ifBlank { "-" },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.bili_quad_close))
            }
        },
    )
}

@Composable
private fun LiveInfoLine(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.width(64.dp),
        )
        Text(
            value,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f),
        )
    }
}
