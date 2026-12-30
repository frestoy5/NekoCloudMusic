package top.aryun.cloudmusic.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Settings
import top.aryun.cloudmusic.ui.widgets.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import top.aryun.cloudmusic.ui.widgets.FilledTonalButton
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import top.aryun.cloudmusic.ui.widgets.OutlinedButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import top.aryun.cloudmusic.ui.widgets.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.model.Playlist
import top.aryun.cloudmusic.core.model.Source
import top.aryun.cloudmusic.core.net.BiliApi
import top.aryun.cloudmusic.core.net.KugouApi
import top.aryun.cloudmusic.core.net.KugouVipInfo
import top.aryun.cloudmusic.core.net.MiguApi
import top.aryun.cloudmusic.core.net.NeteaseApi
import top.aryun.cloudmusic.core.net.YouTubeApi
import top.aryun.cloudmusic.ui.Routes
import top.aryun.cloudmusic.ui.artworkLink
import top.aryun.cloudmusic.ui.components.SectionHeader
import top.aryun.cloudmusic.ui.components.labelText

/**
 * 账号面板：各数据源一张账号卡片（登录态、昵称头像、登录/切换/退出）。
 * 「我的」页已并入「设置 → 账号」，这里只提供卡片内容，不再自带页面框架。
 */
@Composable
internal fun AccountsPane(nav: NavController) {
    val store = AppGraph.store
    val scope = rememberCoroutineScope()

    var loggedIn by remember { mutableStateOf(store.isNeteaseLoggedIn) }
    var kugouLoggedIn by remember { mutableStateOf(store.isLoggedIn(Source.KUGOU)) }
    var biliLoggedIn by remember { mutableStateOf(store.isLoggedIn(Source.BILIBILI)) }
    var qqLoggedIn by remember { mutableStateOf(store.isLoggedIn(Source.QQ)) }
    var kuwoLoggedIn by remember { mutableStateOf(store.isLoggedIn(Source.KUWO)) }
    var miguLoggedIn by remember { mutableStateOf(store.isLoggedIn(Source.MIGU)) }
    var youtubeLoggedIn by remember { mutableStateOf(store.isLoggedIn(Source.YOUTUBE)) }

    var kugouName by remember { mutableStateOf(store.displayName(Source.KUGOU)) }
    var kugouAvatar by remember { mutableStateOf(store.avatar(Source.KUGOU)) }
    var kugouVip by remember { mutableStateOf(KugouApi.cachedVipInfo()) }
    var biliName by remember { mutableStateOf(store.displayName(Source.BILIBILI)) }
    var biliAvatar by remember { mutableStateOf(store.avatar(Source.BILIBILI)) }
    var qqName by remember { mutableStateOf(store.displayName(Source.QQ)) }
    var kuwoName by remember { mutableStateOf(store.displayName(Source.KUWO)) }
    var miguName by remember { mutableStateOf(store.displayName(Source.MIGU)) }

    var refreshKey by remember { mutableStateOf(0) }

    /** 只刷新登录态与各源昵称/头像；歌单数据归「曲库」管，这里不再拉。 */
    suspend fun reload() {
        loggedIn = store.isNeteaseLoggedIn
        kugouLoggedIn = store.isLoggedIn(Source.KUGOU)
        biliLoggedIn = store.isLoggedIn(Source.BILIBILI)
        qqLoggedIn = store.isLoggedIn(Source.QQ)
        kuwoLoggedIn = store.isLoggedIn(Source.KUWO)
        miguLoggedIn = store.isLoggedIn(Source.MIGU)
        youtubeLoggedIn = store.isLoggedIn(Source.YOUTUBE)
        qqName = store.displayName(Source.QQ)
        kuwoName = store.displayName(Source.KUWO)
        miguName = store.displayName(Source.MIGU)

        if (store.isNeteaseLoggedIn) runCatching { NeteaseApi.refreshAccount() }
        if (kugouLoggedIn) {
            // 昵称与头像需要单独拉，扫码响应里没有；拉不到就沿用已存的值
            runCatching { KugouApi.refreshProfile() }
            runCatching { KugouApi.refreshVipInfo() }
            kugouName = store.displayName(Source.KUGOU)
            kugouAvatar = store.avatar(Source.KUGOU)
            kugouVip = KugouApi.cachedVipInfo()
        } else {
            kugouVip = KugouVipInfo()
        }
        if (biliLoggedIn) {
            runCatching { BiliApi.refreshProfile() }
            biliName = store.displayName(Source.BILIBILI)
            biliAvatar = store.avatar(Source.BILIBILI)
        }
        if (miguLoggedIn) {
            runCatching { MiguApi.refreshProfile() }
            miguName = store.displayName(Source.MIGU)
        }
    }

    // 每次回到前台刷新一次登录态与资料
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) scope.launch { runCatching { reload() } }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(refreshKey) { runCatching { reload() } }

    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // ===== 网易云音乐 =====
        AccountCard(
            title = stringResource(R.string.min_netease_title),
            avatar = store.neteaseAvatar.takeIf { loggedIn && it.isNotEmpty() },
            name = store.neteaseName.takeIf { loggedIn && it.isNotEmpty() },
            loggedIn = loggedIn,
            statusText = {
                if (loggedIn) {
                    stringResource(
                        if (store.neteaseVip) R.string.min_netease_status_vip else R.string.min_netease_status,
                        store.neteaseName.ifBlank { stringResource(R.string.min_logged_in) },
                    )
                } else {
                    stringResource(R.string.min_netease_offline)
                }
            },
            actions = {
                if (loggedIn) {
                    OutlinedButton(onClick = {
                        NeteaseApi.logout()
                        loggedIn = false
                        refreshKey++
                        nav.navigate(Routes.loginSource(Source.NETEASE)) { launchSingleTop = true }
                    }) { Text(stringResource(R.string.min_switch_account)) }
                    TextButton(onClick = {
                        NeteaseApi.logout()
                        loggedIn = false
                        refreshKey++
                    }) { Text(stringResource(R.string.min_sign_out), color = MaterialTheme.colorScheme.error) }
                } else {
                    FilledTonalButton(onClick = {
                        nav.navigate(Routes.loginSource(Source.NETEASE)) { launchSingleTop = true }
                    }) { Text(stringResource(R.string.min_login)) }
                }
            },
        )

        // ===== 酷狗音乐 =====
        AccountCard(
            title = stringResource(R.string.min_kugou_title),
            avatar = kugouAvatar.takeIf { kugouLoggedIn && it.isNotEmpty() },
            name = kugouName.takeIf { kugouLoggedIn && it.isNotEmpty() },
            loggedIn = kugouLoggedIn,
            onClick = if (kugouLoggedIn) {
                { nav.navigate(Routes.ACCOUNT_CENTER) }
            } else {
                null
            },
            statusText = {
                if (kugouLoggedIn) {
                    val base = kugouName.ifBlank { stringResource(R.string.min_logged_in) }
                    val member = when {
                        !kugouVip.isVip -> stringResource(R.string.kugou_vip_status_inactive)
                        kugouVip.productType == "svip" ->
                            stringResource(R.string.kugou_vip_label_concept) +
                                kugouVip.endTime.takeIf { it.isNotBlank() }
                                    ?.let { " · " + stringResource(R.string.min_kugou_vip_expiry, it) }
                                    .orEmpty()
                        kugouVip.productType == "tvip" ->
                            stringResource(R.string.kugou_vip_label_tvip) +
                                kugouVip.endTime.takeIf { it.isNotBlank() }
                                    ?.let { " · " + stringResource(R.string.min_kugou_vip_expiry, it) }
                                    .orEmpty()
                        else -> stringResource(R.string.kugou_vip_label_generic)
                    }
                    "$base · $member"
                } else {
                    stringResource(R.string.min_kugou_offline)
                }
            },
            actions = {
                if (kugouLoggedIn) {
                    TextButton(onClick = { nav.navigate(Routes.ACCOUNT_CENTER) }) {
                        Text(stringResource(R.string.acc_manage))
                    }
                    TextButton(onClick = {
                        KugouApi.logout()
                        kugouLoggedIn = false
                        kugouName = ""
                        kugouAvatar = ""
                        kugouVip = KugouVipInfo()
                        nav.navigate(Routes.loginSource(Source.KUGOU)) { launchSingleTop = true }
                    }) { Text(stringResource(R.string.min_switch_account)) }
                    TextButton(onClick = {
                        KugouApi.logout()
                        kugouLoggedIn = false
                        kugouName = ""
                        kugouAvatar = ""
                        kugouVip = KugouVipInfo()
                    }) { Text(stringResource(R.string.min_sign_out), color = MaterialTheme.colorScheme.error) }
                } else {
                    FilledTonalButton(onClick = {
                        nav.navigate(Routes.loginSource(Source.KUGOU)) { launchSingleTop = true }
                    }) { Text(stringResource(R.string.min_login)) }
                }
            },
        )

        // ===== 哔哩哔哩 =====
        AccountCard(
            title = stringResource(R.string.min_bili_title),
            avatar = biliAvatar.takeIf { biliLoggedIn && it.isNotEmpty() },
            name = biliName.takeIf { biliLoggedIn && it.isNotEmpty() },
            loggedIn = biliLoggedIn,
            onClick = if (biliLoggedIn && BiliApi.userId > 0L) {
                { nav.navigate(Routes.biliUp(BiliApi.userId.toString())) }
            } else {
                null
            },
            statusText = {
                if (biliLoggedIn) {
                    stringResource(
                        R.string.min_bili_status,
                        biliName.ifBlank { stringResource(R.string.min_logged_in) },
                    )
                } else {
                    stringResource(R.string.min_bili_offline)
                }
            },
            actions = {
                if (biliLoggedIn) {
                    if (BiliApi.userId > 0L) {
                        TextButton(onClick = {
                            nav.navigate(Routes.biliUp(BiliApi.userId.toString()))
                        }) { Text(stringResource(R.string.bili_up_my_home)) }
                    }
                    TextButton(onClick = {
                        BiliApi.logout()
                        biliLoggedIn = false
                        biliName = ""
                        biliAvatar = ""
                        nav.navigate(Routes.loginSource(Source.BILIBILI)) { launchSingleTop = true }
                    }) { Text(stringResource(R.string.min_switch_account)) }
                    TextButton(onClick = {
                        BiliApi.logout()
                        biliLoggedIn = false
                        biliName = ""
                        biliAvatar = ""
                    }) { Text(stringResource(R.string.min_sign_out), color = MaterialTheme.colorScheme.error) }
                } else {
                    FilledTonalButton(onClick = {
                        nav.navigate(Routes.loginSource(Source.BILIBILI)) { launchSingleTop = true }
                    }) { Text(stringResource(R.string.min_login)) }
                }
            },
        )

        // ===== QQ 音乐 =====
        AccountCard(
            title = stringResource(R.string.src_qq),
            avatar = null,
            name = qqName.takeIf { qqLoggedIn && it.isNotBlank() },
            loggedIn = qqLoggedIn,
            statusText = {
                stringResource(
                    if (qqLoggedIn) R.string.min_logged_in else R.string.min_qq_offline,
                )
            },
            actions = {
                if (qqLoggedIn) {
                    TextButton(onClick = {
                        store.clearSession(Source.QQ)
                        qqLoggedIn = false
                        qqName = ""
                        nav.navigate(Routes.loginSource(Source.QQ)) { launchSingleTop = true }
                    }) { Text(stringResource(R.string.min_switch_account)) }
                    TextButton(onClick = {
                        store.clearSession(Source.QQ)
                        qqLoggedIn = false
                        qqName = ""
                    }) { Text(stringResource(R.string.min_sign_out), color = MaterialTheme.colorScheme.error) }
                } else {
                    FilledTonalButton(onClick = {
                        nav.navigate(Routes.loginSource(Source.QQ)) { launchSingleTop = true }
                    }) { Text(stringResource(R.string.min_login)) }
                }
            },
        )

        // ===== 酷我音乐 =====
        AccountCard(
            title = stringResource(R.string.src_kuwo),
            avatar = null,
            name = kuwoName.takeIf { kuwoLoggedIn && it.isNotBlank() },
            loggedIn = kuwoLoggedIn,
            statusText = {
                stringResource(
                    if (kuwoLoggedIn) R.string.min_logged_in else R.string.min_kuwo_offline,
                )
            },
            actions = {
                if (kuwoLoggedIn) {
                    TextButton(onClick = {
                        store.clearSession(Source.KUWO)
                        kuwoLoggedIn = false
                        kuwoName = ""
                        nav.navigate(Routes.loginSource(Source.KUWO)) { launchSingleTop = true }
                    }) { Text(stringResource(R.string.min_switch_account)) }
                    TextButton(onClick = {
                        store.clearSession(Source.KUWO)
                        kuwoLoggedIn = false
                        kuwoName = ""
                    }) { Text(stringResource(R.string.min_sign_out), color = MaterialTheme.colorScheme.error) }
                } else {
                    FilledTonalButton(onClick = {
                        nav.navigate(Routes.loginSource(Source.KUWO)) { launchSingleTop = true }
                    }) { Text(stringResource(R.string.min_login)) }
                }
            },
        )

        // ===== 咪咕音乐 =====
        AccountCard(
            title = stringResource(R.string.src_migu),
            avatar = null,
            name = miguName.takeIf { miguLoggedIn && it.isNotBlank() },
            loggedIn = miguLoggedIn,
            statusText = {
                stringResource(
                    if (miguLoggedIn) R.string.min_logged_in else R.string.min_migu_offline,
                )
            },
            actions = {
                if (miguLoggedIn) {
                    TextButton(onClick = {
                        store.clearSession(Source.MIGU)
                        miguLoggedIn = false
                        miguName = ""
                        nav.navigate(Routes.loginSource(Source.MIGU)) { launchSingleTop = true }
                    }) { Text(stringResource(R.string.min_switch_account)) }
                    TextButton(onClick = {
                        store.clearSession(Source.MIGU)
                        miguLoggedIn = false
                        miguName = ""
                    }) { Text(stringResource(R.string.min_sign_out), color = MaterialTheme.colorScheme.error) }
                } else {
                    FilledTonalButton(onClick = {
                        nav.navigate(Routes.loginSource(Source.MIGU)) { launchSingleTop = true }
                    }) { Text(stringResource(R.string.min_login)) }
                }
            },
        )

        // ===== YouTube =====
        AccountCard(
            title = stringResource(R.string.src_youtube),
            avatar = null,
            name = null,
            loggedIn = youtubeLoggedIn,
            statusText = {
                stringResource(
                    if (youtubeLoggedIn) R.string.min_logged_in else R.string.min_youtube_offline,
                )
            },
            actions = {
                if (youtubeLoggedIn) {
                    TextButton(onClick = {
                        YouTubeApi.logout()
                        youtubeLoggedIn = false
                        nav.navigate(Routes.loginSource(Source.YOUTUBE)) { launchSingleTop = true }
                    }) { Text(stringResource(R.string.min_switch_account)) }
                    TextButton(onClick = {
                        YouTubeApi.logout()
                        youtubeLoggedIn = false
                    }) { Text(stringResource(R.string.min_sign_out), color = MaterialTheme.colorScheme.error) }
                } else {
                    FilledTonalButton(onClick = {
                        nav.navigate(Routes.loginSource(Source.YOUTUBE)) { launchSingleTop = true }
                    }) { Text(stringResource(R.string.min_login)) }
                }
            },
        )

        // 领取会员入口已从账号页移除，保留在 设置 → 领取会员。
    }
}

/** 「我喜欢」入口；该源没有对应列表时给出说明而不是留空。 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal fun LazyListScope.likesEntry(
    likes: Playlist?,
    source: Source,
    nav: NavController,
) {
    item {
        SectionHeader(title = stringResource(R.string.min_likes))
        if (top.aryun.cloudmusic.ui.theme.AppTheme.miuix) {
            top.aryun.cloudmusic.ui.components.SegmentedGroup {
                item {
                    top.aryun.cloudmusic.ui.components.SettingNavWidget(
                        title = likes?.name ?: stringResource(R.string.min_likes),
                        icon = Icons.Filled.Favorite,
                        enabled = likes != null,
                        description = when {
                            likes == null && source == Source.KUGOU -> stringResource(R.string.min_kugou_likes_missing)
                            likes == null -> stringResource(R.string.min_no_folder)
                            likes.songCount > 0 -> stringResource(R.string.min_song_count, likes.songCount)
                            else -> source.labelText()
                        },
                        onClick = { likes?.let { nav.navigate(Routes.playlist(it.source, it.id)) } },
                    )
                }
            }
        } else SegmentedListItem(
            onClick = { likes?.let { nav.navigate(Routes.playlist(it.source, it.id)) } },
            enabled = likes != null,
            shapes = ListItemDefaults.shapes(shape = MaterialTheme.shapes.large),
            colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            content = { Text(likes?.name ?: stringResource(R.string.min_likes)) },
            supportingContent = {
                Text(
                    when {
                        likes == null && source == Source.KUGOU -> stringResource(R.string.min_kugou_likes_missing)
                        likes == null -> stringResource(R.string.min_no_folder)
                        likes.songCount > 0 -> stringResource(R.string.min_song_count, likes.songCount)
                        else -> source.labelText()
                    },
                )
            },
            leadingContent = {
                Icon(
                    Icons.Filled.Favorite,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

internal fun LazyListScope.playlistGroup(
    title: String,
    playlists: List<Playlist>,
    nav: NavController,
) {
    if (playlists.isEmpty()) return
    item { SectionHeader(title = title) }
    items(playlists.chunked(2), key = { it.first().key }) { pair ->
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            pair.forEach { p ->
                PlaylistCard(p, Modifier.weight(1f)) { nav.navigate(Routes.playlist(p.source, p.id)) }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
internal fun PlaylistCard(p: Playlist, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val link = artworkLink(p, p.cover, onClick)
    Column(
        modifier
            .clickable(onClick = link.onClick),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1.4f)
                .then(link.modifier)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            AsyncImage(
                model = p.cover,
                onSuccess = { link.onLoad(it.painter) },
                contentDescription = p.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            p.name,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            if (p.songCount > 0) stringResource(R.string.min_song_count, p.songCount) else p.author,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountCard(
    title: String,
    avatar: String?,
    name: String?,
    loggedIn: Boolean,
    statusText: @Composable () -> String,
    actions: @Composable () -> Unit,
    onClick: (() -> Unit)? = null,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceBright,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (onClick != null) {
                            Modifier.clickable(onClick = onClick)
                        } else {
                            Modifier
                        },
                    ),
            ) {
                if (avatar != null) {
                    AsyncImage(
                        model = avatar,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape),
                    )
                } else {
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            title.take(1),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (loggedIn && name != null) name else title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    Text(
                        statusText(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                }
                if (onClick != null) {
                    Icon(
                        Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    )
                }
            }
            Spacer(Modifier.size(12.dp))
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                actions()
            }
        }
    }
}
