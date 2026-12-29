package top.aryun.cloudmusic.ui.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.Refresh
import top.aryun.cloudmusic.ui.widgets.Card
import androidx.compose.material3.CardDefaults
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import top.aryun.cloudmusic.ui.widgets.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.model.Source
import top.aryun.cloudmusic.core.net.BiliApi
import top.aryun.cloudmusic.core.net.BiliDynamicItem
import top.aryun.cloudmusic.core.net.BiliLiveFollow
import top.aryun.cloudmusic.ui.Routes
import top.aryun.cloudmusic.ui.components.BiliDynamicCard
import top.aryun.cloudmusic.ui.components.ChoiceStrip
import top.aryun.cloudmusic.ui.components.InlineLoader
import top.aryun.cloudmusic.ui.components.LoginPromptCard
import top.aryun.cloudmusic.ui.components.RefreshPage
import top.aryun.cloudmusic.ui.components.miuixTopPadding
import top.aryun.cloudmusic.ui.components.formatCount
import top.aryun.cloudmusic.core.cache.rememberPageCache
import top.aryun.cloudmusic.ui.components.rememberPageRefresh

/**
 * 底部「动态」：B 站关注动态流，参考 PiliPlus 的 dynamics 页。
 * 未登录时只显示登录卡片，登录后滚动到底继续翻页。
 */
@Composable
fun DynamicsScreen(nav: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cache = rememberPageCache()
    var loggedIn by cache.state("loggedIn") { BiliApi.isLoggedIn }
    var items by cache.state("items") { emptyList<BiliDynamicItem>() }
    var offset by cache.state("offset") { "" }
    var hasMore by cache.state("hasMore") { true }
    var loading by remember { mutableStateOf(false) }
    var error by cache.state<String?>("error") { null }
    var tab by cache.state("tab") { 0 }
    var liveRooms by cache.state("liveRooms") { emptyList<BiliLiveFollow>() }
    var liveLoading by remember { mutableStateOf(false) }
    var liveError by cache.state<String?>("liveError") { null }
    val listState = rememberLazyListState()

    suspend fun load(nextOffset: String, append: Boolean) {
        if (loading || (append && !hasMore)) return
        if (!BiliApi.isLoggedIn) {
            loggedIn = false
            return
        }
        loading = true
        runCatching { BiliApi.followingDynamics(nextOffset) }
            .onSuccess { page ->
                loggedIn = true
                items = if (append) items + page.items else page.items
                offset = page.offset
                hasMore = page.hasMore
                error = null
            }
            .onFailure {
                if (!BiliApi.isLoggedIn) loggedIn = false
                error = it.message ?: context.getString(R.string.bili_up_load_fail)
            }
        loading = false
    }

    suspend fun loadLive() {
        if (liveLoading) return
        if (!BiliApi.isLoggedIn) return
        liveLoading = true
        runCatching { BiliApi.followingLive() }
            .onSuccess {
                liveRooms = it
                liveError = null
            }
            .onFailure { liveError = it.message ?: context.getString(R.string.bili_up_load_fail) }
        liveLoading = false
    }

    // 从登录页回来时，页面可能还在返回栈里；重新读一次登录态并自动补拉。
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val nowLoggedIn = BiliApi.isLoggedIn
                if (nowLoggedIn != loggedIn) {
                    loggedIn = nowLoggedIn
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val refresh = rememberPageRefresh(loggedIn, tab) { manual ->
        if (!loggedIn) {
            items = emptyList()
            liveRooms = emptyList()
            error = null
            liveError = null
        } else if (tab == 1) {
            if (manual || liveRooms.isEmpty()) loadLive()
        } else if (manual || items.isEmpty()) {
            load("", append = false)
        }
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            listState.layoutInfo.totalItemsCount > 0 && last >= listState.layoutInfo.totalItemsCount - 4
        }
    }
    LaunchedEffect(shouldLoadMore, loggedIn, tab) {
        if (tab == 0 && shouldLoadMore && loggedIn && hasMore && items.isNotEmpty() && !loading) {
            load(offset, append = true)
        }
    }

    MainSearchPage(
        nav = nav,
        title = R.string.app_tab_dynamics,
        actions = {
            if (loggedIn) {
                IconButton(onClick = refresh::refresh, enabled = !loading && !liveLoading) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.lib_refresh),
                    )
                }
            }
        },
        tabs = {
            ChoiceStrip(
                labels = listOf(
                    stringResource(R.string.bili_dyn_tab_follow),
                    stringResource(R.string.bili_dyn_tab_live),
                ),
                selectedIndex = tab,
                onSelect = { tab = it },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        },
    ) {
        if (!loggedIn) {
            Box(
                Modifier.fillMaxSize().padding(top = miuixTopPadding()).padding(horizontal = 16.dp, vertical = 28.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                LoginPromptCard(
                    icon = Icons.Outlined.AccountCircle,
                    title = stringResource(R.string.bili_dyn_login_title),
                    description = stringResource(R.string.bili_dyn_login_desc),
                    buttonText = stringResource(R.string.lib_go_login),
                    onClick = {
                        nav.navigate(Routes.loginSource(Source.BILIBILI)) { launchSingleTop = true }
                    },
                )
            }
            return@MainSearchPage
        }

        RefreshPage(refresh, enabled = !loading && !liveLoading) {
            if (tab == 1) {
                FollowLiveList(
                    rooms = liveRooms,
                    error = liveError,
                    onRetry = refresh::refresh,
                    nav = nav,
                )
                return@RefreshPage
            }

            LazyColumn(
                Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = miuixTopPadding() + 8.dp, bottom = 220.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (items.isEmpty() && !loading && error == null) {
                    item {
                        Text(
                            stringResource(R.string.bili_dyn_empty),
                            Modifier.fillMaxWidth().padding(vertical = 48.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                error?.let { message ->
                    item {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                message,
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                            TextButton(onClick = refresh::refresh, enabled = !loading && !liveLoading) {
                                Text(stringResource(R.string.bili_retry))
                            }
                        }
                    }
                }

                items(items, key = { it.id }) { item ->
                    BiliDynamicCard(item = item, nav = nav)
                }
                if (items.isNotEmpty() && loading && !refresh.refreshing) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            InlineLoader(Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}


/** 动态页的「直播」页：当前关注中正在开播的主播。 */
@Composable
private fun FollowLiveList(
    rooms: List<BiliLiveFollow>,
    error: String?,
    onRetry: () -> Unit,
    nav: NavController,
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = miuixTopPadding() + 8.dp, bottom = 220.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (error != null && rooms.isEmpty()) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        error,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    TextButton(onClick = onRetry) { Text(stringResource(R.string.bili_retry)) }
                }
            }
        }
        if (error == null && rooms.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.bili_dyn_live_empty),
                    Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(rooms, key = { it.roomId }) { room ->
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { nav.navigate(Routes.liveRoom(room.roomId)) },
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AsyncImage(
                        model = room.face.ifBlank { room.cover },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(54.dp).clip(CircleShape),
                    )
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                room.name.ifBlank { stringResource(R.string.bili_up_default_name) },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                stringResource(R.string.live_on_air),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            room.title,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (room.area.isNotBlank()) {
                                Text(
                                    room.area,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            val watchers = room.textSmall.ifBlank {
                                if (room.online > 0L) {
                                    stringResource(R.string.live_watchers, formatCount(room.online))
                                } else {
                                    ""
                                }
                            }
                            if (watchers.isNotBlank()) {
                                Text(
                                    watchers,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
