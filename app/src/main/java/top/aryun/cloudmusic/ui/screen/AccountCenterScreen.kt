package top.aryun.cloudmusic.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import top.aryun.cloudmusic.ui.widgets.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import top.aryun.cloudmusic.ui.widgets.FilterChip
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.IconButton
import androidx.compose.material3.MaterialTheme
import top.aryun.cloudmusic.ui.widgets.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import top.aryun.cloudmusic.ui.widgets.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.model.Source
import top.aryun.cloudmusic.core.net.KugouApi
import top.aryun.cloudmusic.core.net.KugouBlacklistSnapshot
import top.aryun.cloudmusic.core.net.KugouGradeInfo
import top.aryun.cloudmusic.core.net.KugouLoginDevice
import top.aryun.cloudmusic.core.net.KugouPreference
import top.aryun.cloudmusic.core.net.KugouVipProduct
import top.aryun.cloudmusic.ui.Routes
import top.aryun.cloudmusic.ui.components.ExpressivePageScaffold
import top.aryun.cloudmusic.ui.components.miuixTopPadding
import top.aryun.cloudmusic.ui.components.InlineLoader
import top.aryun.cloudmusic.ui.components.SegmentedGroup
import top.aryun.cloudmusic.ui.components.SettingBaseWidget
import top.aryun.cloudmusic.ui.components.SettingBlockItem
import top.aryun.cloudmusic.ui.components.SettingNavWidget
import top.aryun.cloudmusic.ui.components.RefreshPage
import top.aryun.cloudmusic.ui.components.WaveProgress
import top.aryun.cloudmusic.ui.components.formatDuration
import top.aryun.cloudmusic.ui.components.labelText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import top.aryun.cloudmusic.ui.components.rememberPageRefresh

/** 酷狗「我的」：等级、累计时长、会员、账号管理、设备、黑名单、听歌偏好与本地年度总结。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountCenterScreen(nav: NavController) {
    val store = AppGraph.store
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var loggedIn by remember { mutableStateOf(KugouApi.isLoggedIn) }
    var name by remember { mutableStateOf(store.displayName(Source.KUGOU)) }
    var avatar by remember { mutableStateOf(store.avatar(Source.KUGOU)) }
    var userId by remember { mutableStateOf(AppGraph.kugou.cookies()["userid"].orEmpty()) }
    var grade by remember { mutableStateOf<KugouGradeInfo?>(null) }
    var syncing by remember { mutableStateOf(false) }
    var vips by remember { mutableStateOf<List<KugouVipProduct>>(emptyList()) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var showManage by remember { mutableStateOf(false) }
    var showDevices by remember { mutableStateOf(false) }
    var showBlacklist by remember { mutableStateOf(false) }
    var showPreference by remember { mutableStateOf(false) }
    var showYear by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshKey++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val refresh = rememberPageRefresh(refreshKey) {
        loggedIn = KugouApi.isLoggedIn
        name = store.displayName(Source.KUGOU)
        avatar = store.avatar(Source.KUGOU)
        userId = AppGraph.kugou.cookies()["userid"].orEmpty()
        if (!loggedIn) {
            grade = null
            vips = emptyList()
            return@rememberPageRefresh
        }
        val profile = async { runCatching { KugouApi.refreshProfile() } }
        val gradeJob = async { KugouApi.gradeInfo() }
        val vipJob = async { KugouApi.vipProducts() }
        profile.await()
        grade = gradeJob.await()
        vips = vipJob.await()
        name = store.displayName(Source.KUGOU)
        avatar = store.avatar(Source.KUGOU)
        userId = AppGraph.kugou.cookies()["userid"].orEmpty()
    }

    ExpressivePageScaffold(
        title = stringResource(R.string.acc_title),
        onBack = { nav.popBackStack() },
        actions = {
            if (loggedIn) {
                IconButton(onClick = refresh::refresh) {
                    Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.lgn_refresh))
                }
            }
        },
    ) { scaffoldPadding ->
        RefreshPage(
            refresh,
            topPadding = scaffoldPadding.calculateTopPadding(),
            enabled = loggedIn,
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(top = miuixTopPadding()),
            ) {
                if (!loggedIn) {
                    SegmentedGroup {
                        item(key = "loginRequired") {
                            SettingBlockItem(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(stringResource(R.string.acc_login_required))
                                OutlinedButton(
                                    onClick = {
                                        nav.navigate(Routes.loginSource(Source.KUGOU)) { launchSingleTop = true }
                                    },
                                ) { Text(stringResource(R.string.min_login)) }
                            }
                        }
                    }
                } else {
                    ProfileHero(
                        name = name,
                        avatar = avatar,
                        userId = userId,
                        grade = grade,
                        syncing = syncing,
                        onSync = {
                            if (!syncing) {
                                syncing = true
                                scope.launch {
                                    runCatching { KugouApi.gradeInfo() }
                                        .onSuccess { if (it != null) grade = it }
                                    syncing = false
                                }
                            }
                        },
                    )
                    VipCard(vips = vips)
                    AccountServicesCard(
                        onManage = { showManage = true },
                        onYear = { showYear = true },
                        onDevices = { showDevices = true },
                        onBlacklist = { showBlacklist = true },
                        onPreference = { showPreference = true },
                    )
                }
                Spacer(Modifier.height(160.dp))
            }
        }
    }

    if (showManage) {
        AccountManageDialog(
            name = name.ifBlank { context.getString(R.string.src_kugou) },
            onDismiss = { showManage = false },
            onSwitch = {
                KugouApi.logout()
                showManage = false
                nav.navigate(Routes.loginSource(Source.KUGOU)) { launchSingleTop = true }
            },
            onLogout = {
                KugouApi.logout()
                showManage = false
                refreshKey++
            },
        )
    }
    if (showDevices) DevicesDialog(onDismiss = { showDevices = false })
    if (showBlacklist) BlacklistDialog(onDismiss = { showBlacklist = false })
    if (showPreference) PreferenceDialog(onDismiss = { showPreference = false })
    if (showYear) YearSummaryDialog(onDismiss = { showYear = false })
}


@Composable
private fun ProfileHero(
    name: String,
    avatar: String,
    userId: String,
    grade: KugouGradeInfo?,
    syncing: Boolean,
    onSync: () -> Unit,
) {
    SegmentedGroup {
        item(key = "profileHero") {
            SettingBlockItem(contentPadding = PaddingValues(0.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (avatar.isNotBlank()) {
                            AsyncImage(
                                model = avatar,
                                contentDescription = name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape),
                            )
                        } else {
                            Icon(
                                Icons.Filled.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(64.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    stringResource(R.string.acc_level_short),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    (grade?.level?.takeIf { it > 0 } ?: 0).toString(),
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Text(
                                listenDurationText(grade?.listenSeconds ?: 0L),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        TextButton(onClick = onSync, enabled = !syncing) {
                            Text(
                                stringResource(if (syncing) R.string.acc_syncing else R.string.acc_sync_cloud),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                    if (grade != null && grade.nextGradePoint > 0) {
                        val progress = (grade.currentPoint.toFloat() / grade.nextGradePoint.toFloat())
                            .coerceIn(0f, 1f)
                        WaveProgress(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            stringResource(
                                R.string.acc_level_progress,
                                grade.level,
                                grade.currentPoint,
                                grade.nextGradePoint,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            name.ifBlank { stringResource(R.string.src_kugou) },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (userId.isNotBlank()) {
                            Text(
                                stringResource(R.string.acc_user_id, userId),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun listenDurationText(seconds: Long): String {
    val totalMinutes = (seconds / 60L).coerceAtLeast(0L)
    val days = totalMinutes / (24L * 60L)
    val hours = (totalMinutes % (24L * 60L)) / 60L
    val minutes = totalMinutes % 60L
    return when {
        days > 0L -> stringResource(R.string.acc_duration_days, days.toInt(), hours.toInt(), minutes.toInt())
        hours > 0L -> stringResource(R.string.acc_duration_hours, hours.toInt(), minutes.toInt())
        else -> stringResource(R.string.acc_duration_minutes, minutes.toInt())
    }
}

@Composable
private fun ProfileCard(name: String, avatar: String) {
    SegmentedGroup {
        item(key = "profile") {
            SettingBlockItem(contentPadding = PaddingValues(20.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (avatar.isNotBlank()) {
                        AsyncImage(
                            model = avatar,
                            contentDescription = name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape),
                        )
                    } else {
                        Icon(
                            Icons.Filled.AccountCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(64.dp),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            name.ifBlank { stringResource(R.string.src_kugou) },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            stringResource(R.string.src_kugou),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GradeCard(grade: KugouGradeInfo?) {
    SegmentedGroup(title = stringResource(R.string.acc_level_title)) {
        item(key = "grade") {
            SettingBlockItem(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    grade == null || (grade.level <= 0 && grade.nextGradePoint <= 0) -> {
                        Text(
                            stringResource(R.string.acc_no_grade),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    else -> {
                        val progress = if (grade.nextGradePoint > 0) {
                            (grade.currentPoint.toFloat() / grade.nextGradePoint.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        Text(
                            stringResource(R.string.acc_level_progress, grade.level, grade.currentPoint, grade.nextGradePoint),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        WaveProgress(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            stringResource(R.string.acc_listen_time, formatDuration(grade.listenSeconds * 1000L)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VipCard(vips: List<KugouVipProduct>) {
    SegmentedGroup(title = stringResource(R.string.acc_vip_title)) {
        item(key = "tvip") {
            VipRow(vips, "tvip", stringResource(R.string.kugou_vip_label_tvip))
        }
        item(key = "svip") {
            VipRow(vips, "svip", stringResource(R.string.kugou_vip_label_concept))
        }
    }
}

@Composable
private fun VipRow(vips: List<KugouVipProduct>, type: String, label: String) {
    val active = vips.firstOrNull { it.productType == type }
    SettingBaseWidget(
        title = label,
        description = if (!active?.endTime.isNullOrBlank()) {
            stringResource(R.string.acc_vip_expire, active?.endTime.orEmpty())
        } else {
            null
        },
        trailingContent = {
            Text(
                stringResource(if (active != null) R.string.acc_vip_active else R.string.acc_vip_inactive),
                style = MaterialTheme.typography.labelLarge,
                color = if (active != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    )
}

@Composable
private fun AccountServicesCard(
    onManage: () -> Unit,
    onYear: () -> Unit,
    onDevices: () -> Unit,
    onBlacklist: () -> Unit,
    onPreference: () -> Unit,
) {
    SegmentedGroup(title = stringResource(R.string.acc_services)) {
        item(key = "manage") {
            SettingNavWidget(
                title = stringResource(R.string.acc_manage),
                description = stringResource(R.string.acc_manage_desc),
                icon = Icons.Filled.ManageAccounts,
                onClick = onManage,
            )
        }
        item(key = "year") {
            SettingNavWidget(
                title = stringResource(R.string.acc_year),
                description = stringResource(R.string.acc_year_desc),
                icon = Icons.Filled.CalendarMonth,
                onClick = onYear,
            )
        }
        item(key = "devices") {
            SettingNavWidget(
                title = stringResource(R.string.acc_devices),
                description = stringResource(R.string.acc_devices_desc),
                icon = Icons.Filled.Devices,
                onClick = onDevices,
            )
        }
        item(key = "blacklist") {
            SettingNavWidget(
                title = stringResource(R.string.acc_blacklist),
                description = stringResource(R.string.acc_blacklist_desc),
                icon = Icons.Filled.Block,
                onClick = onBlacklist,
            )
        }
        item(key = "preference") {
            SettingNavWidget(
                title = stringResource(R.string.acc_preference),
                description = stringResource(R.string.acc_preference_desc),
                icon = Icons.Filled.Tune,
                onClick = onPreference,
            )
        }
    }
}

@Composable
private fun AccountManageDialog(
    name: String,
    onDismiss: () -> Unit,
    onSwitch: () -> Unit,
    onLogout: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.acc_manage)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.acc_current_account), style = MaterialTheme.typography.labelLarge)
                Text(name, style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.acc_account_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onSwitch, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.min_switch_account))
                }
                TextButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.min_sign_out), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.acc_close)) } },
    )
}

@Composable
private fun DevicesDialog(onDismiss: () -> Unit) {
    var devices by remember { mutableStateOf<List<KugouLoginDevice>?>(null) }
    LaunchedEffect(Unit) { devices = KugouApi.loginDevices() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.acc_devices)) },
        text = {
            val list = devices
            when {
                list == null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InlineLoader(Modifier.size(18.dp))
                    Text(stringResource(R.string.home_loading))
                }
                list.isEmpty() -> Text(stringResource(R.string.acc_devices_empty))
                else -> LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(list) { device ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    device.model.ifBlank { stringResource(R.string.acc_device_unknown) },
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                if (device.isCurrent) {
                                    Text(
                                        stringResource(R.string.acc_device_current),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            val where = listOf(device.platform, device.location, device.version)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                            if (where.isNotBlank()) {
                                Text(where, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (device.lastTime.isNotBlank()) {
                                Text(
                                    formatDeviceTime(device.lastTime),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.acc_close)) } },
    )
}

@Composable
private fun BlacklistDialog(onDismiss: () -> Unit) {
    var label by remember { mutableStateOf("song") }
    var snapshot by remember { mutableStateOf<KugouBlacklistSnapshot?>(null) }
    LaunchedEffect(label) {
        snapshot = null
        snapshot = KugouApi.blacklist(label)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.acc_blacklist)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = label == "song",
                        onClick = { label = "song" },
                        label = { Text(stringResource(R.string.acc_blacklist_song)) },
                    )
                    FilterChip(
                        selected = label == "singer",
                        onClick = { label = "singer" },
                        label = { Text(stringResource(R.string.acc_blacklist_singer)) },
                    )
                }
                val data = snapshot
                when {
                    data == null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        InlineLoader(Modifier.size(18.dp))
                        Text(stringResource(R.string.home_loading))
                    }
                    data.entries.isEmpty() -> Text(stringResource(R.string.acc_blacklist_empty))
                    else -> {
                        Text(
                            stringResource(R.string.acc_blacklist_count, data.total),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LazyColumn(Modifier.heightIn(max = 320.dp)) {
                            items(data.entries) { entry ->
                                Text(
                                    entry.name.ifBlank { entry.key },
                                    Modifier.padding(vertical = 6.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.acc_close)) } },
    )
}

@Composable
private fun PreferenceDialog(onDismiss: () -> Unit) {
    var pref by remember { mutableStateOf<KugouPreference?>(null) }
    LaunchedEffect(Unit) { pref = KugouApi.preference() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.acc_preference)) },
        text = {
            val p = pref
            if (p == null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InlineLoader(Modifier.size(18.dp))
                    Text(stringResource(R.string.home_loading))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val mode = when (p.mode) {
                        "0" -> stringResource(R.string.acc_pref_mode_default)
                        "1" -> stringResource(R.string.acc_pref_mode_familiar)
                        "2" -> stringResource(R.string.acc_pref_mode_new)
                        else -> stringResource(R.string.acc_pref_unset)
                    }
                    val gender = when (p.gender) {
                        "1" -> stringResource(R.string.acc_pref_gender_female)
                        "2" -> stringResource(R.string.acc_pref_gender_male)
                        else -> stringResource(R.string.acc_pref_unset)
                    }
                    PrefRow(R.string.acc_pref_mode, mode)
                    PrefRow(R.string.acc_pref_gender, gender)
                    PrefRow(R.string.acc_pref_age, p.age.ifBlank { stringResource(R.string.acc_pref_unset) })
                    PrefRow(R.string.acc_pref_lang, prefWeightSummary(p.lang))
                    PrefRow(R.string.acc_pref_style, prefWeightSummary(p.style))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.acc_close)) } },
    )
}

@Composable
private fun PrefRow(label: Int, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(label), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun prefWeightSummary(raw: String): String {
    if (raw.isBlank()) return stringResource(R.string.acc_pref_unset)
    val obj = runCatching { org.json.JSONObject(raw) }.getOrNull()
        ?: return raw
    val count = obj.keys().asSequence().count { obj.optInt(it) > 50 }
    return if (count > 0) stringResource(R.string.acc_pref_items, count)
    else stringResource(R.string.acc_pref_items, obj.length())
}

@Composable
private fun YearSummaryDialog(onDismiss: () -> Unit) {
    val songs = remember { AppGraph.store.readRecentSongs() }
    val topArtists = remember(songs) {
        songs.groupingBy { it.artist }.eachCount().entries
            .sortedByDescending { it.value }.take(5)
    }
    val topSources = remember(songs) {
        songs.groupingBy { it.source }.eachCount().entries
            .sortedByDescending { it.value }.take(5)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.acc_year_title)) },
        text = {
            if (songs.isEmpty()) {
                Text(stringResource(R.string.acc_year_empty))
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        stringResource(R.string.acc_year_songs) + " · " + songs.size,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    if (topArtists.isNotEmpty()) {
                        Text(stringResource(R.string.acc_year_artists), style = MaterialTheme.typography.labelLarge)
                        topArtists.forEach { (artist, count) ->
                            Text("$artist · $count", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (topSources.isNotEmpty()) {
                        Text(stringResource(R.string.acc_year_sources), style = MaterialTheme.typography.labelLarge)
                        topSources.forEach { (source, count) ->
                            Text("${source.labelText()} · $count", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Text(
                        stringResource(R.string.acc_year_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.acc_close)) } },
    )
}

private fun formatDeviceTime(raw: String): String {
    val value = raw.toLongOrNull() ?: return raw
    val ms = if (raw.length <= 10) value * 1000L else value
    return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(ms))
}
