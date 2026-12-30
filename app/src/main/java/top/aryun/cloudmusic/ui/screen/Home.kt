package top.aryun.cloudmusic.ui.screen

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import top.aryun.cloudmusic.ui.widgets.Card
import androidx.compose.material3.CardDefaults
import top.aryun.cloudmusic.ui.widgets.FilledIconButton
import top.aryun.cloudmusic.ui.widgets.FilledTonalButton
import top.aryun.cloudmusic.ui.widgets.FilledTonalIconButton
import top.aryun.cloudmusic.ui.theme.AppTheme
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.IconButton
import top.yukonga.miuix.kmp.basic.Card as MiCard
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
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
import top.aryun.cloudmusic.ui.artworkLink
import top.aryun.cloudmusic.ui.components.LiveRoomEntryDialog
import top.aryun.cloudmusic.ui.components.PlayAllButton
import top.aryun.cloudmusic.ui.components.RefreshList
import top.aryun.cloudmusic.ui.components.SectionHeader
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import top.aryun.cloudmusic.core.cache.rememberPageCache
import top.aryun.cloudmusic.ui.components.rememberPageRefresh

private fun LazyListScope.homeSection(content: @Composable () -> Unit) {
    item {
        if (AppTheme.miuix) {
            MiCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                insideMargin = PaddingValues(top = 4.dp, bottom = 16.dp),
            ) { content() }
        } else content()
    }
}

@Composable
private fun HomeCoverRow(defaultWidth: Dp, content: LazyListScope.(Dp) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val spacing = if (AppTheme.miuix) 16.dp else 12.dp
        val width = if (AppTheme.miuix) {
            val available = maxWidth - 32.dp
            val columns = ((available + spacing) / 120.dp).roundToInt().coerceIn(2, 5)
            ((available + spacing) / columns - spacing).coerceAtLeast(1.dp)
        } else defaultWidth
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(spacing),
        ) { content(width) }
    }
}

@Composable
private fun HomeCover(
    width: Dp,
    url: String,
    title: String,
    subtitle: String,
    lines: Int,
    playlist: Playlist? = null,
    onClick: () -> Unit,
) {
    val miuix = AppTheme.miuix
    val link = playlist?.let { artworkLink(it, url, onClick) }
    Column(Modifier.width(width).clickable(onClick = link?.onClick ?: onClick)) {
        AsyncImage(
            model = url,
            onSuccess = { link?.onLoad?.invoke(it.painter) },
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                .then(link?.modifier ?: Modifier)
                .clip(if (miuix) RoundedCornerShape(14.dp) else MaterialTheme.shapes.large),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            title,
            style = MaterialTheme.typography.bodySmall,
            minLines = if (miuix) lines else 1,
            maxLines = lines,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 网易云热歌榜（最新热度）。 */
private const val HOT_RANK_ID = "3778678"

@Composable
fun HomeScreen(nav: NavController) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val latestUpdate by UpdateChecker.available.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    // 首页数据挂在页面缓存上：切到别的 tab 再回来直接展示旧内容，不再每次重新拉一轮
    val cache = rememberPageCache()
    var hots by cache.state("hots") { emptyList<String>() }
    var hotSongs by cache.state("hotSongs") { emptyList<Song>() }
    var fresh by cache.state("fresh") { emptyList<Song>() }
    var playlists by cache.state("playlists") { emptyList<Playlist>() }
    var qqPlaylists by cache.state("qqPlaylists") { emptyList<Playlist>() }
    var kuwoPlaylists by cache.state("kuwoPlaylists") { emptyList<Playlist>() }
    var miguPlaylists by cache.state("miguPlaylists") { emptyList<Playlist>() }
    var lives by cache.state("lives") { emptyList<BiliLiveRoom>() }
    var dailySongs by cache.state("dailySongs") { emptyList<Song>() }
    // 点了哪张直播卡片还没决定从哪进（软件内 / B 站 App）
    var livePicker by remember { mutableStateOf<Long?>(null) }
    // 首次进入、下拉和「换一批」共用一轮请求，单个来源失败时保留已有结果。
    val refresh = rememberPageRefresh {
        NetworkStatus.refresh()
        kotlinx.coroutines.coroutineScope {
            val h = async { runCatching { NeteaseApi.hotSearch() }.getOrDefault(emptyList()) }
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
    }

    fun play(songs: List<Song>, index: Int) {
        if (songs.isEmpty()) return
        scope.launch { PlayerController.playQueue(context, songs, index) }
    }

    val miuix = AppTheme.miuix
    var hotWord by remember { mutableStateOf<String?>(null) }
    val feed: LazyListScope.() -> Unit = {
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
            homeSection {
                SectionHeader(title = stringResource(R.string.home_hot_search))
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp)) {
                    items(hots, key = { it }) { word ->
                        FilledTonalButton(
                            onClick = { hotWord = word },
                            contentPadding = if (miuix) PaddingValues(horizontal = 14.dp, vertical = 6.dp) else null,
                            content = {
                                Text(
                                    word,
                                    style = if (miuix) MaterialTheme.typography.bodyMedium else LocalTextStyle.current,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            modifier = Modifier.padding(end = 8.dp),
                        )
                    }
                }
            }
        }

        // 「正在直播中」：B 站直播入口，点了先问从哪进
        if (lives.isNotEmpty()) {
            homeSection {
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

        fun songSection(title: Int, songs: List<Song>, note: Int? = null) {
            if (songs.isEmpty()) return
            homeSection {
                SectionHeader(title = stringResource(title)) {
                    PlayAllButton(songs) { play(it, 0) }
                }
                if (note != null) {
                    Text(
                        stringResource(note),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                    )
                }
                HomeCoverRow(116.dp) { width ->
                    itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                        HomeCover(width, song.cover, song.name, song.artist, 1) { play(songs, index) }
                    }
                }
            }
        }

        fun playlistSection(title: Int, list: List<Playlist>, showEmpty: Boolean = false) {
            if (list.isEmpty() && !showEmpty) return
            homeSection {
                SectionHeader(
                    title = stringResource(title),
                    action = stringResource(R.string.home_refresh_batch),
                    onAction = refresh::refresh,
                )
                HomeCoverRow(132.dp) { width ->
                    items(list, key = { it.id }) { playlist ->
                        HomeCover(width, playlist.cover, playlist.name, playlist.author, 2, playlist) {
                            nav.navigate(Routes.playlist(playlist.source, playlist.id))
                        }
                    }
                }
            }
        }

        songSection(R.string.home_hot_rank, hotSongs, R.string.home_hot_rank_note)
        songSection(R.string.home_new_songs, fresh)
        playlistSection(R.string.home_rec_playlists, playlists, showEmpty = !miuix)
        playlistSection(R.string.home_qq_playlists, qqPlaylists)
        playlistSection(R.string.home_kuwo_playlists, kuwoPlaylists)
        playlistSection(R.string.home_migu_playlists, miguPlaylists)

        if (hotSongs.isEmpty() && fresh.isEmpty() && playlists.isEmpty() &&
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

    MainSearchPage(
        nav = nav,
        title = R.string.app_tab_home,
        hotWord = hotWord,
        onWordConsumed = { hotWord = null },
        actions = {
            val openSettings = { nav.navigate(Routes.SETTINGS) { launchSingleTop = true } }
            val settingsIcon: @Composable () -> Unit = {
                BadgedBox(badge = { if (latestUpdate != null) Badge() }) {
                    Icon(
                        Icons.Rounded.Settings,
                        contentDescription = stringResource(
                            if (latestUpdate != null) R.string.home_update_available else R.string.app_tab_settings,
                        ),
                    )
                }
            }
            if (miuix) IconButton(onClick = openSettings, content = settingsIcon)
            else FilledTonalIconButton(onClick = openSettings, content = settingsIcon)
        },
    ) {
        RefreshList(
            refresh = refresh,
            contentPadding = PaddingValues(top = 8.dp, bottom = 220.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (miuix) 12.dp else 14.dp),
            content = feed,
        )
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
                    .size(64.dp)
                    .clip(if (AppTheme.miuix) RoundedCornerShape(18.dp) else MaterialShapes.Cookie12Sided.toShape())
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
            FilledIconButton(onClick = onPlay) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.home_play_all),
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
                .clip(MaterialTheme.shapes.large)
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
