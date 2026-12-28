package top.aryun.cloudmusic.ui.screen

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.model.Song
import top.aryun.cloudmusic.core.net.BiliApi
import top.aryun.cloudmusic.core.net.BiliDynamicItem
import top.aryun.cloudmusic.core.net.BiliLiveBrief
import top.aryun.cloudmusic.core.net.BiliUpCard
import top.aryun.cloudmusic.core.net.BiliUpCollection
import top.aryun.cloudmusic.player.PlayerController
import top.aryun.cloudmusic.ui.Routes
import top.aryun.cloudmusic.ui.components.BiliDynamicCard
import top.aryun.cloudmusic.ui.components.LiveRoomEntryDialog
import top.aryun.cloudmusic.ui.components.SongRow
import top.aryun.cloudmusic.ui.components.copyTextToClipboard
import top.aryun.cloudmusic.ui.components.formatCount
import top.aryun.cloudmusic.ui.components.formatDuration
import top.aryun.cloudmusic.ui.theme.NetRed
import top.aryun.cloudmusic.util.NPLogger

/**
 * B 站 UP 主主页（应用内）：资料卡 + 「主页 / 动态 / 投稿 / 合集」tab。
 *
 * 主页 tab 给出代表作与最新动态；投稿 tab 列出全部投稿，点一条选播放方式；
 * 动态 tab 列出全部动态（文字 / 视频 / 转发等），视频动态同样可点进页内播放。
 * 分页由滚动到底触发；动态流用 offset 游标翻页。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BiliUpScreen(nav: NavController, mid: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val loggedIn = BiliApi.isLoggedIn
    val uid = mid.toLongOrNull()
    val isSelf = loggedIn && uid != null && uid == BiliApi.userId
    var card by remember { mutableStateOf<BiliUpCard?>(null) }
    // 主页 / 动态 / 投稿 / 合集。自己主页默认落「主页」，看别人主页仍默认「投稿」。
    var tab by rememberSaveable { mutableIntStateOf(if (isSelf) 0 else 2) }

    // 这位 UP 开没开播；查不到（没有直播间）就是 null，头像右边不显示「正在直播」
    var live by remember { mutableStateOf<BiliLiveBrief?>(null) }
    // 点了「正在直播」等用户选从哪进；null 表示不弹窗
    var liveRoomId by remember { mutableStateOf<Long?>(null) }

    var name by remember { mutableStateOf("") }

    // 投稿
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var cursor by remember { mutableStateOf("") }
    var hasMore by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    // 动态
    var dynamics by remember { mutableStateOf<List<BiliDynamicItem>>(emptyList()) }
    var dynOffset by remember { mutableStateOf("") }
    var dynHasMore by remember { mutableStateOf(true) }
    var dynLoading by remember { mutableStateOf(false) }
    var dynError by remember { mutableStateOf<String?>(null) }

    // 合集 / 系列
    var collections by remember { mutableStateOf<List<BiliUpCollection>>(emptyList()) }
    var collectionsLoading by remember { mutableStateOf(false) }
    var collectionsError by remember { mutableStateOf<String?>(null) }
    var collectionLoaded by remember { mutableStateOf(false) }
    var selectedCollection by remember { mutableStateOf<BiliUpCollection?>(null) }
    var collectionSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var collectionHasMore by remember { mutableStateOf(false) }
    var collectionPage by remember { mutableIntStateOf(1) }
    var collectionLoading by remember { mutableStateOf(false) }

    // 关注状态（需要 B 站登录）
    var followed by remember { mutableStateOf<Boolean?>(null) }
    var followBusy by remember { mutableStateOf(false) }

    BackHandler(enabled = selectedCollection != null) {
        selectedCollection = null
    }

    suspend fun loadCard() {
        runCatching { BiliApi.upCard(mid) }
            .onSuccess {
                card = it
                name = it.name.ifBlank { name }
            }
            .onFailure { NPLogger.w("BiliUpScreen", "资料卡加载失败：${it.message}") }
    }

    suspend fun loadLive() {
        val uid = mid.toLongOrNull() ?: return
        runCatching { BiliApi.liveBrief(uid) }
            .onSuccess { live = it }
            .onFailure { NPLogger.w("BiliUpScreen", "直播间状态加载失败：${it.message}") }
    }

    suspend fun loadFollowState() {
        if (!BiliApi.isLoggedIn) {
            followed = null
            return
        }
        val uid = mid.toLongOrNull() ?: return
        runCatching { BiliApi.liveRelation(uid) }
            .onSuccess { followed = it }
    }

    suspend fun loadCollections() {
        if (collectionsLoading) return
        collectionsLoading = true
        runCatching { BiliApi.upContents(mid) }
            .onSuccess {
                collections = it.items
                collectionsError = if (it.items.isEmpty()) {
                    context.getString(R.string.bili_up_no_collections)
                } else {
                    null
                }
                collectionLoaded = true
            }
            .onFailure { collectionsError = it.message ?: context.getString(R.string.bili_up_load_fail) }
        collectionsLoading = false
    }

    suspend fun loadCollectionPage(collection: BiliUpCollection, page: Int, append: Boolean) {
        if (collectionLoading) return
        collectionLoading = true
        runCatching { BiliApi.upCollectionVideos(mid, collection, page) }
            .onSuccess {
                val songs = BiliApi.upCollectionSongs(it)
                collectionSongs = if (append) collectionSongs + songs else songs
                collectionHasMore = it.hasMore
                collectionPage = page
            }
            .onFailure {
                Toast.makeText(context, it.message ?: context.getString(R.string.bili_up_load_fail), Toast.LENGTH_SHORT).show()
            }
        collectionLoading = false
    }

    suspend fun load(nextCursor: String, append: Boolean) {
        if (loading || (append && !hasMore)) return
        loading = true
        runCatching { BiliApi.upVideos(mid, nextCursor) }
            .onSuccess { result ->
                val more = BiliApi.upSongs(result)
                songs = if (append) songs + more else more
                hasMore = result.hasMore
                cursor = result.nextCursor
                error = if (more.isEmpty() && !append) {
                    context.getString(R.string.bili_up_no_videos)
                } else {
                    null
                }
            }
            .onFailure { error = it.message ?: context.getString(R.string.bili_up_load_fail) }
        loading = false
    }

    suspend fun loadDynamics(nextOffset: String, append: Boolean) {
        if (dynLoading) return
        dynLoading = true
        runCatching { BiliApi.upDynamics(mid, nextOffset) }
            .onSuccess { result ->
                dynamics = if (append) dynamics + result.items else result.items
                dynOffset = result.offset
                dynHasMore = result.hasMore
                dynError = if (result.items.isEmpty() && !append) {
                    context.getString(R.string.bili_up_no_dynamics)
                } else {
                    null
                }
            }
            .onFailure { dynError = it.message ?: context.getString(R.string.bili_up_load_fail) }
        dynLoading = false
    }

    LaunchedEffect(mid) {
        if (mid.isBlank()) {
            error = context.getString(R.string.bili_up_missing_id)
            return@LaunchedEffect
        }
        // 资料卡和直播间状态都是小请求，并行拉，别让「正在直播」等在资料卡后面
        coroutineScope {
            launch { loadCard() }
            launch { loadLive() }
            launch { loadFollowState() }
        }
        load("", append = false)
    }

    // 主页 / 动态 tab 共用动态流，首次切过去才拉；合集 tab 同理。
    LaunchedEffect(tab) {
        if ((tab == 0 || tab == 1) && dynamics.isEmpty() && !dynLoading && mid.isNotBlank()) {
            loadDynamics("", append = false)
        }
        if (tab == 3 && !collectionLoaded && !collectionsLoading && mid.isNotBlank()) {
            loadCollections()
        }
    }

    // 滚到接近底部才翻下一页；不能按 page 触发，否则一进来就把整本投稿拉完
    val listState = rememberLazyListState()
    val shouldLoadMore by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && last >= info.totalItemsCount - 5
        }
    }
    LaunchedEffect(shouldLoadMore, tab) {
        if (!shouldLoadMore) return@LaunchedEffect
        if (tab == 2) {
            if (!loading && hasMore && songs.isNotEmpty()) load(cursor, append = true)
        } else if (tab == 1) {
            if (!dynLoading && dynHasMore && dynamics.isNotEmpty()) loadDynamics(dynOffset, append = true)
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    selectedCollection?.title ?: name.ifBlank {
                        stringResource(if (isSelf) R.string.bili_up_my_home else R.string.bili_up_default_name)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            navigationIcon = {
                IconButton(onClick = {
                    if (selectedCollection != null) selectedCollection = null else nav.popBackStack()
                }) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.bili_back),
                    )
                }
            },
        )

        // 资料卡：头像 + 昵称 + 正在直播 + 关注/粉丝/获赞 + 大会员 + IP + 简介
        card?.let {
            UpProfileCard(
                card = it,
                live = live,
                followed = followed,
                followBusy = followBusy,
                loggedIn = loggedIn,
                isSelf = isSelf,
                onToggleFollow = {
                    if (!BiliApi.isLoggedIn) {
                        Toast.makeText(context, R.string.bili_up_login_needed, Toast.LENGTH_SHORT).show()
                        return@UpProfileCard
                    }
                    val targetUid = mid.toLongOrNull() ?: return@UpProfileCard
                    val target = !(followed ?: false)
                    followBusy = true
                    scope.launch {
                        runCatching { BiliApi.liveRelationModify(targetUid, target) }
                            .onSuccess { followed = it }
                            .onFailure {
                                Toast.makeText(
                                    context,
                                    it.message ?: context.getString(R.string.bili_up_follow_fail),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        followBusy = false
                    }
                },
                onLiveClick = { brief -> liveRoomId = brief.roomId },
                onOpenFollowing = {
                    uid?.let { nav.navigate(Routes.biliRelation(it, followers = false)) }
                },
                onOpenFollowers = {
                    uid?.let { nav.navigate(Routes.biliRelation(it, followers = true)) }
                },
                onPrivateMessage = {
                    if (!BiliApi.isLoggedIn) {
                        Toast.makeText(context, R.string.bili_up_login_needed, Toast.LENGTH_SHORT).show()
                    } else {
                        uid?.let { openBiliMessagePage(context, it) }
                    }
                },
                onOpenInBili = { uid?.let { openBilibiliSpace(context, it) } },
                onOpenCharging = { uid?.let { openBiliChargingPage(context, it) } },
                onOpenVideos = { tab = 2; selectedCollection = null },
            )
        }

        // tab 切换：主页 / 动态 / 投稿 / 合集
        TabRow(selectedTabIndex = tab) {
            Tab(
                selected = tab == 0,
                onClick = { tab = 0; selectedCollection = null },
                text = { Text(stringResource(R.string.bili_up_tab_home)) },
            )
            Tab(
                selected = tab == 1,
                onClick = { tab = 1; selectedCollection = null },
                text = { Text(stringResource(R.string.bili_up_tab_feed)) },
            )
            Tab(
                selected = tab == 2,
                onClick = { tab = 2; selectedCollection = null },
                text = { Text(stringResource(R.string.bili_up_tab_videos)) },
            )
            Tab(
                selected = tab == 3,
                onClick = { tab = 3; selectedCollection = null },
                text = { Text(stringResource(R.string.bili_up_tab_collections)) },
            )
        }

        val activeCollection = selectedCollection
        if (activeCollection != null) {
            CollectionVideosList(
                nav = nav,
                songs = collectionSongs,
                loading = collectionLoading,
                hasMore = collectionHasMore,
                onLoadMore = {
                    scope.launch { loadCollectionPage(activeCollection, collectionPage + 1, append = true) }
                },
            )
        } else if (tab == 0) {
            UploadHomeTab(
                nav = nav,
                songs = songs,
                videosLoading = loading,
                videosError = error,
                dynamics = dynamics,
                dynamicsLoading = dynLoading,
                dynamicsError = dynError,
                onRetryVideos = { scope.launch { load("", append = false) } },
                onRetryDynamics = { scope.launch { loadDynamics("", append = false) } },
            )
        } else if (tab == 1) {
            DynamicsList(
                nav = nav,
                listState = listState,
                dynamics = dynamics,
                loading = dynLoading,
                error = dynError,
                onLoadMore = { scope.launch { loadDynamics(dynOffset, append = true) } },
            )
        } else if (tab == 2) {
            UploadList(
                nav = nav,
                listState = listState,
                songs = songs,
                loading = loading,
                error = error,
                onRetryMore = { scope.launch { load(cursor, append = true) } },
            )
        } else {
            CollectionsList(
                items = collections,
                loading = collectionsLoading,
                error = collectionsError,
                onOpen = { collection ->
                    selectedCollection = collection
                    collectionSongs = emptyList()
                    collectionHasMore = false
                    collectionPage = 1
                    scope.launch { loadCollectionPage(collection, 1, append = false) }
                },
                onRetry = { scope.launch { collectionLoaded = false; loadCollections() } },
            )
        }
    }

    // 点「正在直播」先问从哪进：1. 本软件内观看  2. 在 B 站 APP 打开
    LiveRoomEntryDialog(roomId = liveRoomId, nav = nav, onDismiss = { liveRoomId = null })
}

/** UP 主资料卡：直播头像环 + 认证 + 充电人数 + 互动统计 + 私信 / 关注。 */
@Composable
private fun UpProfileCard(
    card: BiliUpCard,
    live: BiliLiveBrief?,
    followed: Boolean?,
    followBusy: Boolean,
    loggedIn: Boolean,
    isSelf: Boolean,
    onToggleFollow: () -> Unit,
    onLiveClick: (BiliLiveBrief) -> Unit,
    onOpenFollowing: () -> Unit,
    onOpenFollowers: () -> Unit,
    onPrivateMessage: () -> Unit,
    onOpenInBili: () -> Unit,
    onOpenCharging: () -> Unit,
    onOpenVideos: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UpAvatar(card.face, live?.liveStatus == 1)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            card.name.ifBlank { stringResource(R.string.bili_up_default_name) },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (card.vip) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                stringResource(R.string.bili_up_vip),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (live != null) {
                            LiveBadge(live = live, onClick = { onLiveClick(live) })
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (card.level > 0) {
                            Text(
                                "LV${card.level}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        Text(
                            "UID ${card.mid}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (card.sign.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            card.sign,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (card.officialType >= 0 || card.officialDesc.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        Icons.Filled.Verified,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.bili_up_verified),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (card.officialDesc.isNotBlank()) {
                            Text(
                                card.officialDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenCharging)
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Filled.Bolt,
                    contentDescription = null,
                    tint = NetRed,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(
                        R.string.bili_up_charging,
                        formatCount(card.chargingCount),
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    StatItem(
                        label = stringResource(R.string.bili_stat_following),
                        value = card.following,
                        onClick = onOpenFollowing,
                        modifier = Modifier.weight(1f),
                    )
                    StatItem(
                        label = stringResource(R.string.bili_stat_follower),
                        value = card.follower,
                        onClick = onOpenFollowers,
                        modifier = Modifier.weight(1f),
                    )
                    StatItem(
                        label = stringResource(R.string.bili_stat_likes),
                        value = card.likeNum,
                        modifier = Modifier.weight(1f),
                    )
                    StatItem(
                        label = stringResource(R.string.bili_up_tab_videos),
                        value = card.archiveCount.toLong(),
                        onClick = onOpenVideos,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            if (isSelf) {
                OutlinedButton(
                    onClick = onOpenInBili,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        Icons.Outlined.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.bili_up_open_in_bili))
                }
            } else {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = onPrivateMessage,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            Icons.Outlined.MailOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.bili_up_private_message))
                    }
                    Button(
                        onClick = onToggleFollow,
                        enabled = !followBusy,
                        modifier = Modifier.weight(1f),
                    ) {
                        if (!loggedIn) {
                            Text(stringResource(R.string.bili_up_follow))
                        } else {
                            Text(
                                stringResource(
                                    if (followed == true) R.string.bili_up_followed
                                    else R.string.bili_up_follow,
                                ),
                            )
                        }
                    }
                }
            }

            if (card.ipLocation.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.bili_up_ip_location, card.ipLocation),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun UpAvatar(face: String, live: Boolean) {
    val transition = rememberInfiniteTransition(label = "live-avatar")
    val ringAlpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "live-ring-alpha",
    )
    Box(
        Modifier
            .size(76.dp)
            .then(
                if (live) {
                    Modifier.border(3.dp, NetRed.copy(alpha = ringAlpha), CircleShape)
                } else {
                    Modifier
                },
            )
            .padding(6.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (face.isNotBlank()) {
            AsyncImage(
                model = face,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
            )
        }
    }
}

@Composable
private fun LiveBadge(live: BiliLiveBrief, onClick: () -> Unit) {
    val context = LocalContext.current
    // live_status：0 未开播 / 1 正在直播 / 2 轮播中
    val onAir = live.liveStatus == 1
    Surface(
        onClick = {
            if (live.liveStatus == 0) {
                Toast.makeText(
                    context,
                    context.getString(R.string.live_not_started),
                    Toast.LENGTH_SHORT,
                ).show()
            } else {
                onClick()
            }
        },
        shape = RoundedCornerShape(50),
        color = if (onAir) {
            NetRed.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (onAir) NetRed else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 12.dp),
    ) {
        Text(
            text = stringResource(if (onAir) R.string.live_on_air else R.string.live_off_air),
            color = if (onAir) NetRed else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun StatItem(
    label: String,
    value: Long,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Column(
        modifier
            .then(
                if (onClick != null) {
                    Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            formatCount(value),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 投稿列表（原 BiliUpScreen 主体，抽出复用）。 */
@Composable
private fun UploadList(
    nav: NavController,
    listState: LazyListState,
    songs: List<Song>,
    loading: Boolean,
    error: String?,
    onRetryMore: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // 点投稿先问「怎么播」，不再直接进页内播放：同一条投稿可能想看画面、
    // 也可能只想锁屏当音频听、或者干脆丢给装好的 B 站 App
    var pendingIndex by remember { mutableStateOf<Int?>(null) }
    var copySong by remember { mutableStateOf<Song?>(null) }
    var copyBusy by remember { mutableStateOf(false) }

    copySong?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!copyBusy) copySong = null },
            title = { Text(stringResource(R.string.bili_up_copy_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        target.name,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalButton(
                            onClick = {
                                if (copyBusy) return@FilledTonalButton
                                copyBusy = true
                                scope.launch {
                                    val bvid = target.playId.ifEmpty { target.id }
                                    val aid = target.videoAid.takeIf { it > 0L }
                                        ?: runCatching { BiliApi.videoInfo(bvid).aid }.getOrNull()
                                        ?: 0L
                                    if (aid > 0L) {
                                        copyTextToClipboard(context, "av$aid")
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.bili_copied),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    } else {
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.bili_copy_failed),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                    copyBusy = false
                                    copySong = null
                                }
                            },
                            enabled = !copyBusy,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.bili_copy_av))
                        }
                        FilledTonalButton(
                            onClick = {
                                if (copyBusy) return@FilledTonalButton
                                val bvid = target.playId.ifEmpty { target.id }
                                if (bvid.isNotBlank()) {
                                    copyTextToClipboard(context, bvid)
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.bili_copied),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                    copySong = null
                                } else {
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.bili_copy_failed),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                            enabled = !copyBusy,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.bili_up_copy_bv))
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { if (!copyBusy) copySong = null }) {
                    Text(stringResource(R.string.pl_cancel))
                }
            },
        )
    }

    pendingIndex?.let { index ->
        val song = songs.getOrNull(index)
        if (song == null) {
            pendingIndex = null
        } else {
            PlayChooserDialog(
                song = song,
                onDismiss = { pendingIndex = null },
                onBiliApp = {
                    pendingIndex = null
                    openBilibiliVideo(context, song.playId.ifEmpty { song.id })
                },
                onListen = {
                    pendingIndex = null
                    scope.launch { PlayerController.playQueue(context, songs, index) }
                },
                onPlayUpload = {
                    pendingIndex = null
                    nav.navigate(
                        Routes.biliVideo(song.playId.ifEmpty { song.id }, song.playSubId, song.name),
                    )
                },
            )
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 90.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        error?.let { msg ->
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        msg,
                        Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.error,
                    )
                    if (songs.isNotEmpty()) {
                        TextButton(onClick = onRetryMore) { Text(stringResource(R.string.bili_retry)) }
                    }
                }
            }
        }

        itemsIndexed(songs, key = { index, s -> "$index:${s.key}" }) { index, song ->
            // 只记下点的是哪条，真正去哪播交给上面的 PlayChooserDialog 决定；
            // 长按复制 AV/BV 是这一版新增的投稿快捷操作。
            UploadVideoRow(
                song = song,
                onClick = { pendingIndex = index },
                onLongClick = { copySong = song },
            )
        }

        if (loading) {
            item {
                CircularProgressIndicator(
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    strokeWidth = 2.dp,
                )
            }
        }
    }
}

@Composable
private fun UploadHomeTab(
    nav: NavController,
    songs: List<Song>,
    videosLoading: Boolean,
    videosError: String?,
    dynamics: List<BiliDynamicItem>,
    dynamicsLoading: Boolean,
    dynamicsError: String?,
    onRetryVideos: () -> Unit,
    onRetryDynamics: () -> Unit,
) {
    val highlights = remember(songs) {
        songs.sortedWith(
            compareByDescending<Song> { it.playCount }.thenByDescending { it.publishedAtSec },
        ).take(3)
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 90.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { HomeSectionTitle(stringResource(R.string.bili_up_home_videos)) }
        if (highlights.isEmpty()) {
            item {
                if (videosLoading) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                } else if (videosError != null) {
                    HomeErrorRow(text = videosError, onRetry = onRetryVideos)
                } else {
                    HomeEmptyText(stringResource(R.string.bili_up_no_videos))
                }
            }
        } else {
            itemsIndexed(highlights, key = { index, s -> "$index:${s.key}" }) { _, song ->
                UploadVideoRow(
                    song = song,
                    onClick = {
                        nav.navigate(
                            Routes.biliVideo(song.playId.ifEmpty { song.id }, song.playSubId, song.name),
                        )
                    },
                )
            }
        }

        item { HomeSectionTitle(stringResource(R.string.bili_up_home_feed)) }
        if (dynamics.isEmpty()) {
            item {
                if (dynamicsLoading) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                } else if (dynamicsError != null) {
                    HomeErrorRow(text = dynamicsError, onRetry = onRetryDynamics)
                } else {
                    HomeEmptyText(stringResource(R.string.bili_up_no_dynamics))
                }
            }
        } else {
            itemsIndexed(dynamics.take(3), key = { index, d -> "$index:${d.id}" }) { _, item ->
                BiliDynamicCard(item, nav)
            }
        }
    }
}

@Composable
private fun HomeSectionTitle(text: String) {
    Text(
        text,
        Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun HomeEmptyText(text: String) {
    Text(
        text,
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 12.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun HomeErrorRow(text: String, onRetry: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
        TextButton(onClick = onRetry) { Text(stringResource(R.string.bili_retry)) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UploadVideoRow(
    song: Song,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val timeText = relativePublishedTime(song)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .weight(0.42f)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (song.cover.isNotBlank()) {
                AsyncImage(
                    model = song.cover,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    Icons.Outlined.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(32.dp),
                )
            }
            if (song.durationMs > 0) {
                Text(
                    formatDuration(song.durationMs),
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(5.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                song.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (song.playCount > 0) {
                    Icon(
                        Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(1.dp))
                    Text(
                        formatCount(song.playCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (timeText.isNotBlank()) {
                    if (song.playCount > 0) Spacer(Modifier.width(10.dp))
                    Text(
                        timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** 投稿发布时间：24 小时内按小时，30 天内按天，更早用接口给的日期文本兜底。 */
@Composable
private fun relativePublishedTime(song: Song): String {
    val ts = song.publishedAtSec
    if (ts > 0L) {
        val diff = (System.currentTimeMillis() / 1000L - ts).coerceAtLeast(0L)
        if (diff < 60) return stringResource(R.string.bili_up_relative_now)
        if (diff < 3600) {
            return stringResource(R.string.bili_up_relative_minutes, (diff / 60).toInt())
        }
        if (diff < 86_400) {
            return stringResource(R.string.bili_up_relative_hours, (diff / 3600).toInt())
        }
        if (diff < 30L * 86_400) {
            return stringResource(R.string.bili_up_relative_days, (diff / 86_400).toInt())
        }
    }
    return song.publishedText
}

/**
 * 点投稿后的播放方式选择。
 *
 * 三条去向对应本 App 现有的三条路径：丢给 B 站 App / 浏览器（[openBilibiliVideo]，
 * 没装 App 会退回 https 直链进浏览器）、当纯音频进音乐播放器（可锁屏后台、走音效、入队列）、
 * 以及默认的页内视频播放（看画面、有弹幕）。
 *
 * 「播放投稿」放在确认位，因为它就是点投稿原本的行为，这样习惯老流程的人不用改手。
 */
@Composable
private fun PlayChooserDialog(
    song: Song,
    onDismiss: () -> Unit,
    onBiliApp: () -> Unit,
    onListen: () -> Unit,
    onPlayUpload: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.bili_play_where)) },
        text = { Text(song.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        confirmButton = {
            TextButton(onClick = onPlayUpload) { Text(stringResource(R.string.bili_play_upload)) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onBiliApp) { Text(stringResource(R.string.bili_play_biliapp)) }
                TextButton(onClick = onListen) { Text(stringResource(R.string.bili_play_listen)) }
            }
        },
    )
}

/** 动态列表：文字 / 视频 / 转发；视频动态可点进页内播放，其余只展示。 */
@Composable
private fun DynamicsList(
    nav: NavController,
    listState: LazyListState,
    dynamics: List<BiliDynamicItem>,
    loading: Boolean,
    error: String?,
    onLoadMore: () -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(bottom = 90.dp),
    ) {
        error?.let { msg ->
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(msg, Modifier.weight(1f), color = MaterialTheme.colorScheme.error)
                    if (dynamics.isNotEmpty()) {
                        TextButton(onClick = onLoadMore) { Text(stringResource(R.string.bili_retry)) }
                    }
                }
            }
        }

        itemsIndexed(dynamics, key = { _, d -> d.id }) { _, d ->
            BiliDynamicCard(d, nav)
        }

        if (loading) {
            item {
                CircularProgressIndicator(
                    Modifier.fillMaxWidth().padding(16.dp),
                    strokeWidth = 2.dp,
                )
            }
        }
    }
}

/** UP 主合集 / 系列列表。 */
@Composable
private fun CollectionsList(
    items: List<BiliUpCollection>,
    loading: Boolean,
    error: String?,
    onOpen: (BiliUpCollection) -> Unit,
    onRetry: () -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 90.dp),
    ) {
        if (loading && items.isEmpty()) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(24.dp),
                    horizontalArrangement = Arrangement.Center,
                ) { CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp) }
            }
        }
        if (error != null && items.isEmpty() && !loading) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(error, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = onRetry) { Text(stringResource(R.string.bili_retry)) }
                }
            }
        }
        itemsIndexed(items, key = { _, c -> "${if (c.isSeries) "s" else "c"}:${c.id}" }) { _, item ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onOpen(item) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (item.cover.isNotBlank()) {
                    AsyncImage(
                        model = item.cover,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(108.dp)
                            .height(66.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                    Spacer(Modifier.width(12.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.description.isNotBlank()) {
                        Text(
                            item.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        stringResource(
                            if (item.isSeries) R.string.bili_up_series_badge
                            else R.string.bili_up_collection_badge,
                        ) + " · " + stringResource(R.string.min_song_count, item.total),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

/** 某个合集 / 系列内的视频列表。 */
@Composable
private fun CollectionVideosList(
    nav: NavController,
    songs: List<Song>,
    loading: Boolean,
    hasMore: Boolean,
    onLoadMore: () -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 90.dp),
    ) {
        if (loading && songs.isEmpty()) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(24.dp),
                    horizontalArrangement = Arrangement.Center,
                ) { CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp) }
            }
        }
        itemsIndexed(songs, key = { index, song -> "$index:${song.key}" }) { index, song ->
            SongRow(
                song = song,
                index = index + 1,
                onClick = {
                    nav.navigate(
                        Routes.biliVideo(song.playId.ifEmpty { song.id }, song.playSubId, song.name),
                    )
                },
            )
        }
        if (loading && songs.isNotEmpty()) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.Center,
                ) { CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp) }
            }
        }
        if (hasMore && !loading && songs.isNotEmpty()) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    TextButton(onClick = onLoadMore) { Text(stringResource(R.string.bili_up_load_more)) }
                }
            }
        }
    }
}

/** 在浏览器 / B 站里打开一个链接，失败时提示没有可用应用。 */
private fun openBiliLink(context: Context, vararg urls: String) {
    for (url in urls) {
        val launched = runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.isSuccess
        if (launched) return
    }
    Toast.makeText(context, context.getString(R.string.pl_no_bili_app), Toast.LENGTH_SHORT).show()
}

/** 私信页。B 站 App 没有稳定到具体用户的 scheme 时，网页版是最稳的入口。 */
private fun openBiliMessagePage(context: Context, mid: Long) {
    openBiliLink(
        context,
        "https://message.bilibili.com/#/whisper/mid$mid",
        "https://space.bilibili.com/$mid",
    )
}

/** 充电页（UP 主主页上的「N 人为TA充电」点击进入）。 */
private fun openBiliChargingPage(context: Context, mid: Long) {
    openBiliLink(
        context,
        "https://www.bilibili.com/h5/upower/index?mid=$mid&navhide=1&prePage=space",
        "https://space.bilibili.com/$mid",
    )
}
