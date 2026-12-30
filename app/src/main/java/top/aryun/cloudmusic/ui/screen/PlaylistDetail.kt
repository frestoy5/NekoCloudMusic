package top.aryun.cloudmusic.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import top.aryun.cloudmusic.ui.widgets.FilledTonalButton
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.IconButton
import androidx.compose.material3.MaterialTheme
import top.aryun.cloudmusic.ui.widgets.OutlinedTextField
import androidx.compose.material3.Text
import top.aryun.cloudmusic.ui.widgets.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONObject
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.data.JsonCodecs
import top.aryun.cloudmusic.core.model.Paged
import top.aryun.cloudmusic.core.model.Playlist
import top.aryun.cloudmusic.core.model.Song
import top.aryun.cloudmusic.core.model.Source
import top.aryun.cloudmusic.core.net.BiliApi
import top.aryun.cloudmusic.core.net.KugouApi
import top.aryun.cloudmusic.core.net.KuwoApi
import top.aryun.cloudmusic.core.net.MiguApi
import top.aryun.cloudmusic.core.net.NeteaseApi
import top.aryun.cloudmusic.core.net.QQApi
import top.aryun.cloudmusic.core.net.YouTubeApi
import top.aryun.cloudmusic.player.PlayerController
import top.aryun.cloudmusic.player.downloadSong
import top.aryun.cloudmusic.ui.Routes
import top.aryun.cloudmusic.ui.artworkPreview
import top.aryun.cloudmusic.ui.artworkTarget
import top.aryun.cloudmusic.ui.components.ExpressivePageScaffold
import top.aryun.cloudmusic.ui.components.InlineLoader
import top.aryun.cloudmusic.ui.components.PlayAllButton
import top.aryun.cloudmusic.ui.components.RefreshList
import top.aryun.cloudmusic.ui.components.SegmentedGroup
import top.aryun.cloudmusic.ui.components.SettingBlockItem
import top.aryun.cloudmusic.ui.components.SongRow
import top.aryun.cloudmusic.ui.components.formatCount
import top.aryun.cloudmusic.ui.components.labelText
import top.aryun.cloudmusic.core.cache.rememberPageCache
import top.aryun.cloudmusic.ui.components.rememberPageRefresh
import top.aryun.cloudmusic.util.NPLogger

/**
 * 歌单/收藏夹详情，按 [source] 分派到对应数据源。
 * 只有网易云接入评论，其余源不显示评论入口。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(nav: NavController, id: String, source: Source = Source.NETEASE) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playState by PlayerController.state.collectAsStateWithLifecycle()

    // 歌单内容挂在页面缓存上：从播放器 / 歌手 / 专辑等返回时秒开，不再转圈重拉
    val cache = rememberPageCache()
    val hadSongs = remember { cache.has("songs") }
    val preview = artworkPreview()
    var loadedDetail by cache.state<Playlist?>("detail") { null }
    val detail = loadedDetail ?: preview?.item as? Playlist
    var songs by cache.state("songs") { emptyList<Song>() }
    var total by cache.state("total") { 0 }
    var page by cache.state("page") { 1 }
    var hasMore by cache.state("hasMore") { false }
    // 有缓存时直接停在非 loading 态，否则刷新按钮 / 下拉会被一直禁掉
    var loading by remember { mutableStateOf(!hadSongs) }
    var error by cache.state<String?>("error") { null }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val displayedSongs = remember(songs, query) {
        if (query.isBlank()) songs else songs.filter {
            it.name.contains(query, ignoreCase = true) || it.artist.contains(query, ignoreCase = true)
        }
    }

    suspend fun loadDetail() {
        NPLogger.i("PlaylistDetail", "打开歌单 source=${source.id} id=$id")
        loadedDetail = runCatching {
            when (source) {
                Source.NETEASE -> NeteaseApi.playlistDetail(id)
                Source.QQ -> QQApi.playlistDetail(id)
                Source.KUWO -> KuwoApi.playlistDetail(id)
                Source.MIGU -> MiguApi.playlistDetail(id)
                Source.KUGOU -> KugouApi.findPlaylist(id)
                Source.BILIBILI -> BiliApi.folderInfo(id)
                Source.YOUTUBE -> YouTubeApi.playlistDetail(id)
                // 本机音乐没有「歌单」这一说，页面会退回空态
                Source.LOCAL -> null
            }
        }.onFailure {
            NPLogger.w("PlaylistDetail", "歌单元信息加载失败 source=${source.id} id=$id：${it.message}", it)
        }.getOrNull()
    }

    // 离线缓存：首次成功加载后存快照（元信息 + 首页曲目），断网时回退展示
    val cacheKey = "playlist_${source.id}_$id"

    fun saveOfflineCache(result: Paged<Song>) {
        runCatching {
            val json = JSONObject()
            loadedDetail?.let { json.put("detail", JsonCodecs.playlistToJson(it)) }
            json.put("songs", JsonCodecs.songsToJson(result.items))
            json.put("total", result.total)
            AppGraph.store.cachePut(cacheKey, json.toString())
        }
    }

    fun restoreOfflineCache(): Boolean {
        val text = AppGraph.store.cacheGet(cacheKey)
        if (text.isBlank()) return false
        return runCatching {
            val json = JSONObject(text)
            val cachedSongs = JsonCodecs.songsFromJson(json.optString("songs"))
            if (cachedSongs.isEmpty()) return false
            if (loadedDetail == null) loadedDetail = JsonCodecs.playlistFromJson(json.optJSONObject("detail"))
            songs = cachedSongs
            total = json.optInt("total", cachedSongs.size)
            hasMore = false
            error = null
            page = 1
            true
        }.getOrDefault(false)
    }

    suspend fun loadPage(p: Int) {
        loading = true
        val pageSize = if (source == Source.NETEASE) 50 else 100
        runCatching {
            when (source) {
                Source.NETEASE -> NeteaseApi.playlistTracks(id, page = p, pageSize = pageSize)
                Source.QQ -> QQApi.playlistTracks(id)
                Source.KUWO -> KuwoApi.playlistTracks(id, page = p, pageSize = pageSize)
                Source.MIGU -> MiguApi.playlistTracks(id, page = p, pageSize = pageSize)
                Source.KUGOU -> KugouApi.playlistTracks(id, page = p, pageSize = pageSize)
                Source.BILIBILI -> BiliApi.folderTracks(id, page = p, pageSize = 20)
                Source.YOUTUBE -> YouTubeApi.playlistTracks(id, page = p, pageSize = 20)
                // 本机音乐没有远端歌单，直接给空页（外层 onSuccess 拿到空结果会停在空态）
                Source.LOCAL -> Paged(emptyList(), 0, 1, false)
            }
            }
            .onSuccess { result: Paged<Song> ->
                val existing = songs.mapTo(HashSet()) { it.key }
                val appended = if (p == 1) {
                    result.items
                } else {
                    result.items.filterNot { it.key in existing }
                }
                songs = if (p == 1) result.items else songs + appended
                total = result.total
                // 有些酷狗接口忽略 page 参数，重复返回第 1 页；没有新曲目时停住，避免死循环。
                hasMore = result.hasMore && (p == 1 || appended.isNotEmpty())
                page = p
                error = null
                if (p == 1) {
                    if (result.items.isEmpty()) restoreOfflineCache() else saveOfflineCache(result)
                }
            }
            .onFailure {
                NPLogger.w("PlaylistDetail", "歌单曲目加载失败 source=${source.id} id=$id page=$p：${it.message}", it)
                if (!(p == 1 && restoreOfflineCache())) error = it.message ?: context.getString(R.string.pld_load_fail)
            }
        loading = false
    }

    val refresh = rememberPageRefresh(id, source) {
        error = null
        if (id.isBlank()) {
            error = context.getString(R.string.pld_missing_id)
            loading = false
            return@rememberPageRefresh
        }
        loading = true
        loadDetail()
        loadPage(1)
    }

    fun play(index: Int, queue: List<Song> = displayedSongs) {
        scope.launch { PlayerController.playQueue(context, queue, index) }
    }

    // ---------- 长按多选下载 ----------
    var selecting by remember { mutableStateOf(false) }
    val selected = remember { mutableStateMapOf<String, Song>() }
    var downloading by remember { mutableStateOf(false) }
    var downloadTip by remember { mutableStateOf<String?>(null) }

    fun exitSelection() {
        selecting = false
        selected.clear()
    }

    fun toggleSelect(song: Song) {
        if (selected.containsKey(song.key)) selected.remove(song.key) else selected[song.key] = song
    }

    /** 下载选中的曲目到本地播放缓存（并发 3 首，已缓存的直接算成功）。 */
    fun downloadSongs(targets: List<Song>) {
        if (targets.isEmpty() || downloading) return
        downloading = true
        downloadTip = context.getString(R.string.pld_dl_start, targets.size)
        scope.launch {
            val results = kotlinx.coroutines.coroutineScope {
                val gate = Semaphore(3)
                targets.map { song ->
                    async(Dispatchers.IO) {
                        gate.withPermit { downloadSong(context, song) }
                    }
                }.awaitAll()
            }
            val failReasons = results.filterNotNull()
            val ok = results.size - failReasons.size
            downloading = false
            downloadTip = buildString {
                append(context.getString(R.string.pld_dl_done, ok))
                if (failReasons.isNotEmpty()) {
                    append(context.getString(R.string.pld_dl_fail, failReasons.size, failReasons.first()))
                }
            }
            if (failReasons.isEmpty()) exitSelection()
        }
    }

    val listState = rememberLazyListState()

    // 滚到接近底部时自动续下一页，不再要求手动点「加载更多」。
    // 必须用 snapshotFlow 持续观察滚动；只写 LaunchedEffect(listState, hasMore, loading)
    // 会在首屏检查一次后停住，导致永远只显示第一页（50/100/19 首）。
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible to info.totalItemsCount
        }.collect { (lastVisible, totalItemsCount) ->
            if (hasMore && !loading && !refresh.refreshing && totalItemsCount > 0 &&
                lastVisible >= totalItemsCount - 6
            ) {
                loadPage(page + 1)
            }
        }
    }

    ExpressivePageScaffold(
        title = if (selecting) {
            stringResource(R.string.pld_selected, selected.size)
        } else {
            detail?.name ?: source.labelText()
        },
        onBack = {
            if (selecting) exitSelection() else nav.popBackStack()
        },
        actions = {
            if (selecting) {
                TextButton(onClick = {
                    if (selected.size == songs.size) selected.clear()
                    else songs.forEach { selected[it.key] = it }
                }) {
                    Text(
                        if (selected.size == songs.size && songs.isNotEmpty()) stringResource(R.string.pld_unselect_all)
                        else stringResource(R.string.pld_select_all),
                    )
                }
                TextButton(
                    onClick = { downloadSongs(selected.values.toList()) },
                    enabled = selected.isNotEmpty() && !downloading,
                ) {
                    Text(
                        if (downloading) stringResource(R.string.pld_downloading)
                        else stringResource(R.string.pld_download),
                    )
                }
            } else {
                IconButton(onClick = {
                    searching = !searching
                    if (!searching) query = ""
                }) {
                    Icon(
                        if (searching) Icons.Filled.Close else Icons.Filled.Search,
                        contentDescription = stringResource(R.string.pld_search),
                    )
                }
                if (songs.isNotEmpty()) {
                    IconButton(onClick = { play(0) }, enabled = displayedSongs.isNotEmpty()) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.pld_play_all))
                    }
                }
            }
        },
    ) { scaffoldPadding ->
        RefreshList(
            refresh = refresh,
            enabled = !selecting && !loading,
            showInitialLoader = refresh.initialLoading && detail == null,
            topPadding = scaffoldPadding.calculateTopPadding(),
            state = listState,
            contentPadding = PaddingValues(bottom = 160.dp),
        ) {
            item(key = "playlistHeader") {
                SegmentedGroup {
                    item(key = "heroCard") {
                        SettingBlockItem(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AsyncImage(
                                    model = detail?.cover?.ifBlank { preview?.url },
                                    placeholder = preview?.painter,
                                    error = preview?.painter,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(112.dp)
                                        .artworkTarget()
                                        .clip(RoundedCornerShape(14.dp)),
                                )
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        detail?.name ?: source.labelText(),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.size(4.dp))
                                    val author = detail?.author.orEmpty()
                                    if (author.isNotBlank()) {
                                        Text(
                                            "by $author",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    val count = if (total > 0) total else detail?.songCount ?: 0
                                    val playCount = detail?.playCount ?: 0L
                                    Text(
                                        if (playCount > 0L) {
                                            stringResource(R.string.pld_meta_play, formatCount(playCount), count)
                                        } else {
                                            stringResource(R.string.pld_meta_count, count)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (detail?.tags?.isNotEmpty() == true) {
                                        Text(
                                            detail?.tags?.joinToString(" / ").orEmpty(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            val intro = detail?.intro.orEmpty()
                            if (intro.isNotBlank()) {
                                Text(
                                    intro,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PlayAllButton(displayedSongs, colors = ButtonDefaults.buttonColors()) { play(0, it) }
                                FilledTonalButton(onClick = refresh::refresh, enabled = !loading) {
                                    Text(stringResource(R.string.pld_refresh))
                                }
                            }
                        }
                    }
                }
            }

            error?.let { msg ->
                item(key = "error") { Text(msg, Modifier.padding(24.dp), color = MaterialTheme.colorScheme.error) }
            }

            downloadTip?.let { msg ->
                item(key = "downloadTip") {
                    Text(
                        msg,
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            if (searching) {
                item(key = "searchField") {
                    SegmentedGroup(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
                    ) {
                        item(key = "field") {
                            SettingBlockItem(
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                OutlinedTextField(
                                    value = query,
                                    onValueChange = { query = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = stringResource(R.string.pld_search_hint),
                                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                    trailingIcon = {
                                        if (query.isNotEmpty()) {
                                            IconButton(onClick = { query = "" }) {
                                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.pld_search_clear))
                                            }
                                        }
                                    },
                                    singleLine = true,
                                )
                            }
                        }
                    }
                }
            }

            itemsIndexed(displayedSongs, key = { i, s -> "$i:${s.key}" }) { index, song ->
                SongRow(
                    song = song,
                    position = index,
                    count = displayedSongs.size,
                    expressive = true,
                    onClick = {
                        if (selecting) toggleSelect(song) else play(index, displayedSongs)
                    },
                    onLongClick = {
                        if (!selecting) {
                            selecting = true
                            selected[song.key] = song
                        }
                    },
                    selecting = selecting,
                    selected = selected.containsKey(song.key),
                    playing = playState.current?.key == song.key,
                    trailing = if (source == Source.NETEASE && !selecting) {
                        {
                            IconButton(onClick = { nav.navigate(Routes.comments(song.id, song.name)) }) {
                                Icon(
                                    Icons.Filled.ChatBubbleOutline,
                                    contentDescription = stringResource(R.string.pld_comments),
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        null
                    },
                )
            }

            if (loading && !refresh.refreshing && (page > 1 || songs.isEmpty())) {
                item(key = "loadingMore") {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        InlineLoader(Modifier.size(22.dp))
                    }
                }
            }

            if (searching && query.isNotBlank() && displayedSongs.isEmpty()) {
                item(key = "searchEmpty") {
                    Text(
                        stringResource(R.string.pld_search_empty),
                        Modifier.padding(24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (songs.isEmpty() && error == null && !loading) {
                item(key = "empty") {
                    Text(
                        stringResource(R.string.pld_empty),
                        Modifier.padding(24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
