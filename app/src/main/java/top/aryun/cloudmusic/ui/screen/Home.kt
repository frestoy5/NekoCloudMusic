package top.aryun.cloudmusic.ui.screen

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.model.Playlist
import top.aryun.cloudmusic.core.model.Song
import top.aryun.cloudmusic.core.model.Source
import top.aryun.cloudmusic.core.net.BiliApi
import top.aryun.cloudmusic.core.net.BiliLiveRoom
import top.aryun.cloudmusic.core.net.KuwoApi
import top.aryun.cloudmusic.core.net.MiguApi
import top.aryun.cloudmusic.core.net.NetworkStatus
import top.aryun.cloudmusic.core.net.NeteaseApi
import top.aryun.cloudmusic.core.net.QQApi
import top.aryun.cloudmusic.core.update.UpdateChecker
import top.aryun.cloudmusic.player.PlayerController
import top.aryun.cloudmusic.ui.Routes
import top.aryun.cloudmusic.ui.components.LiveRoomEntryDialog
import top.aryun.cloudmusic.ui.components.SectionHeader
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** 网易云热歌榜（最新热度）。 */
private const val HOT_RANK_ID = "3778678"

@Composable
fun HomeScreen(nav: NavController) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val latestUpdate by UpdateChecker.available.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var hots by remember { mutableStateOf<List<String>>(emptyList()) }
    var hotSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var fresh by remember { mutableStateOf<List<Song>>(emptyList()) }
    var playlists by remember { mutableStateOf<List<Playlist>>(emptyList()) }
    var qqPlaylists by remember { mutableStateOf<List<Playlist>>(emptyList()) }
    var kuwoPlaylists by remember { mutableStateOf<List<Playlist>>(emptyList()) }
    var miguPlaylists by remember { mutableStateOf<List<Playlist>>(emptyList()) }
    var lives by remember { mutableStateOf<List<BiliLiveRoom>>(emptyList()) }
    var dailySongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    // 点了哪张直播卡片还没决定从哪进（软件内 / B 站 App）
    var livePicker by remember { mutableStateOf<Long?>(null) }
    var refreshKey by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }

    // 首次进入与右上角「刷新」共用同一条加载链路：几块内容一起重拉，
    // 拉不到就保留上一次的结果，免得刷新一次失败就把整页清空。
    LaunchedEffect(refreshKey) {
        if (refreshKey == 0) loading = true
        NetworkStatus.refresh()
        kotlinx.coroutines.coroutineScope {
            val h = async { NeteaseApi.hotSearch() }
            val hs = async {
                runCatching { NeteaseApi.playlistTracks(HOT_RANK_ID, page = 1, pageSize = 10).items }
                    .getOrDefault(emptyList())
            }
            val n = async { runCatching { NeteaseApi.newSongs(12) }.getOrDefault(emptyList()) }
            val p = async {
                runCatching { NeteaseApi.recommendedPlaylists(limit = 10) }.getOrDefault(emptyList())
            }
            // 首页只展示 QQ 音乐推荐歌单；账号自己的歌单留在「历史 → QQ 音乐」
            val q = async {
                runCatching { QQApi.recommendedPlaylists(limit = 10) }.getOrDefault(emptyList())
            }
            val kw = async {
                runCatching { KuwoApi.recommendedPlaylists(limit = 10) }.getOrDefault(emptyList())
            }
            val mg = async {
                runCatching { MiguApi.recommendedPlaylists(limit = 10) }.getOrDefault(emptyList())
            }
            // 直播是可失败的一块：拿不到就整块不显示，不拖累其它几块
            val l = async {
                runCatching { BiliApi.liveRooms(page = 1, pageSize = 12) }.getOrDefault(emptyList())
            }
            val d = async {
                if (AppGraph.store.isNeteaseLoggedIn) {
                    runCatching { NeteaseApi.dailyRecommendedSongs() }.getOrDefault(emptyList())
                } else {
                    emptyList()
                }
            }
            h.await().takeIf { it.isNotEmpty() }?.let { hots = it }
            hs.await().takeIf { it.isNotEmpty() }?.let { hotSongs = it }
            n.await().takeIf { it.isNotEmpty() }?.let { fresh = it }
            p.await().takeIf { it.isNotEmpty() }?.let { playlists = it }
            q.await().takeIf { it.isNotEmpty() }?.let { qqPlaylists = it }
            kw.await().takeIf { it.isNotEmpty() }?.let { kuwoPlaylists = it }
            mg.await().takeIf { it.isNotEmpty() }?.let { miguPlaylists = it }
            l.await().takeIf { it.isNotEmpty() }?.let { lives = it }
            d.await().takeIf { it.isNotEmpty() }?.let { dailySongs = it }
        }
        loading = false
    }

    fun play(songs: List<Song>, index: Int) {
        if (songs.isEmpty()) return
        scope.launch { PlayerController.playQueue(context, songs, index) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 220.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "YueFanBox",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                if (latestUpdate != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.home_update_available),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFE53935),
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = {
                    nav.navigate(Routes.SETTINGS) { launchSingleTop = true }
                }) {
                    Icon(
                        Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.app_tab_settings),
                    )
                }
            }
        }

        if (dailySongs.isNotEmpty()) {
            item {
                DailyHomeCard(
                    songs = dailySongs,
                    onOpen = { nav.navigate(Routes.DAILY) { launchSingleTop = true } },
                    onPlay = { play(dailySongs, 0) },
                )
            }
        }

        if (hots.isNotEmpty()) {
            item {
                SectionHeader(title = stringResource(R.string.home_hot_search))
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp)) {
                    items(hots, key = { it }) { word ->
                        SuggestionChip(
                            onClick = {
                                SearchQueryBus.pending = word
                                nav.navigate(Routes.SEARCH) {
                                    popUpTo(Routes.HOME) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            label = { Text(word, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.padding(end = 8.dp),
                        )
                    }
                }
            }
        }

        // 「正在直播中」：B 站直播入口，点了先问从哪进
        if (lives.isNotEmpty()) {
            item {
                SectionHeader(title = stringResource(R.string.live_home_section))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(lives, key = { it.roomId }) { room ->
                        LiveRoomCard(room = room, onClick = { livePicker = room.roomId })
                    }
                }
            }
        }

        if (hotSongs.isNotEmpty()) {
            item {
                SectionHeader(
                    title = stringResource(R.string.home_hot_rank),
                    action = stringResource(R.string.home_play_all),
                    onAction = { play(hotSongs, 0) },
                )
                Text(
                    stringResource(R.string.home_hot_rank_note),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(hotSongs, key = { it.id }) { song ->
                        val index = hotSongs.indexOf(song)
                        Column(
                            Modifier
                                .width(116.dp)
                                .clickable { play(hotSongs, index) },
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(12.dp)),
                            ) {
                                AsyncImage(
                                    model = song.cover,
                                    contentDescription = song.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                song.name,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                song.artist,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        if (fresh.isNotEmpty()) {
            item {
                SectionHeader(title = stringResource(R.string.home_new_songs), action = stringResource(R.string.home_play_all), onAction = { play(fresh, 0) })
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(fresh, key = { it.id }) { song ->
                        val index = fresh.indexOf(song)
                        Column(
                            Modifier
                                .width(116.dp)
                                .clickable { play(fresh, index) },
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(12.dp)),
                            ) {
                                AsyncImage(
                                    model = song.cover,
                                    contentDescription = song.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                song.name,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                song.artist,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = stringResource(R.string.home_rec_playlists),
                action = stringResource(R.string.home_refresh_batch),
                onAction = { refreshKey++ },
            )
            if (playlists.isEmpty() && loading) {
                Text(
                    stringResource(R.string.home_loading),
                    Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(playlists, key = { it.id }) { p ->
                    Column(
                        Modifier
                            .width(132.dp)
                            .clickable { nav.navigate(Routes.playlist(p.source, p.id)) },
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(12.dp)),
                        ) {
                            AsyncImage(
                                model = p.cover,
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
                            p.author,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        if (qqPlaylists.isNotEmpty() || loading) {
            item {
                SectionHeader(
                    title = stringResource(R.string.home_qq_playlists),
                    action = stringResource(R.string.home_refresh_batch),
                    onAction = { refreshKey++ },
                )
                if (qqPlaylists.isEmpty() && loading) {
                    Text(
                        stringResource(R.string.home_loading),
                        Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(qqPlaylists, key = { it.id }) { p ->
                        Column(
                            Modifier
                                .width(132.dp)
                                .clickable { nav.navigate(Routes.playlist(p.source, p.id)) },
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(12.dp)),
                            ) {
                                AsyncImage(
                                    model = p.cover,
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
                                p.author,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        if (kuwoPlaylists.isNotEmpty() || loading) {
            item {
                SectionHeader(
                    title = stringResource(R.string.home_kuwo_playlists),
                    action = stringResource(R.string.home_refresh_batch),
                    onAction = { refreshKey++ },
                )
                if (kuwoPlaylists.isEmpty() && loading) {
                    Text(
                        stringResource(R.string.home_loading),
                        Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(kuwoPlaylists, key = { it.id }) { p ->
                        Column(
                            Modifier
                                .width(132.dp)
                                .clickable { nav.navigate(Routes.playlist(p.source, p.id)) },
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(12.dp)),
                            ) {
                                AsyncImage(
                                    model = p.cover,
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
                                p.author,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        if (miguPlaylists.isNotEmpty() || loading) {
            item {
                SectionHeader(
                    title = stringResource(R.string.home_migu_playlists),
                    action = stringResource(R.string.home_refresh_batch),
                    onAction = { refreshKey++ },
                )
                if (miguPlaylists.isEmpty() && loading) {
                    Text(
                        stringResource(R.string.home_loading),
                        Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(miguPlaylists, key = { it.id }) { p ->
                        Column(
                            Modifier
                                .width(132.dp)
                                .clickable { nav.navigate(Routes.playlist(p.source, p.id)) },
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(12.dp)),
                            ) {
                                AsyncImage(
                                    model = p.cover,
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
                                p.author,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        if (!loading && hotSongs.isEmpty() && fresh.isEmpty() && playlists.isEmpty() &&
            qqPlaylists.isEmpty() && kuwoPlaylists.isEmpty() && miguPlaylists.isEmpty()
        ) {
            item {
                Text(
                    stringResource(R.string.home_offline_retry),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            }
        }
    }

    // 进直播间前先问从哪进：1. 本软件内观看  2. 在 B 站 APP 打开（与 UP 主页共用一个弹窗）
    LiveRoomEntryDialog(roomId = livePicker, nav = nav, onDismiss = { livePicker = null })
}

/** NeriPlayer 风格「每日推荐」卡片：点卡片看完整列表，点播放键直接播。 */
@Composable
private fun DailyHomeCard(
    songs: List<Song>,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
) {
    Card(
        onClick = onOpen,
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        val today = remember { LocalDate.now() }
        val month = remember(today) { today.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
        Row(
            Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                Modifier
                    .size(width = 52.dp, height = 58.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    month,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    today.dayOfMonth.toString(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.daily_recommend),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.home_daily_subtitle, songs.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onPlay) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.home_play_all),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/** 首页「正在直播中」的一张卡片：封面 + LIVE 角标 + 标题 + 主播/分区。 */
@Composable
private fun LiveRoomCard(room: BiliLiveRoom, onClick: () -> Unit) {
    Column(
        Modifier
            .width(152.dp)
            .clickable(onClick = onClick),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            AsyncImage(
                model = room.cover,
                contentDescription = room.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .background(Color(0xFFFF3B30), RoundedCornerShape(4.dp))
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            ) {
                Text(
                    "LIVE",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .background(Color(0xA6000000), RoundedCornerShape(4.dp))
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            ) {
                val watched = room.watchedText.ifBlank { room.online.toString() }
                Text(
                    // 接口有时直接给 text_large「1.6万人看过」，本身就带「人」，别再拼一遍
                    if ('人' in watched) {
                        watched
                    } else {
                        stringResource(R.string.live_watchers, watched)
                    },
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            room.title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = room.anchorFace,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                listOf(room.anchorName, room.areaName)
                    .filter { it.isNotBlank() }
                    .joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
