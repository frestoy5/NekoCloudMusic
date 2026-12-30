package top.aryun.cloudmusic.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.LaunchedEffect
import top.aryun.cloudmusic.ui.components.SwipeAction
import top.aryun.cloudmusic.ui.components.SwipeActionRow
import android.content.Intent
import android.net.Uri
import android.text.format.Formatter
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.LibraryMusic
import top.aryun.cloudmusic.ui.widgets.FilledTonalButton
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import top.aryun.cloudmusic.ui.widgets.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.anime.AnimeDownloadManager
import top.aryun.cloudmusic.core.anime.AnimeDownloadRecord
import top.aryun.cloudmusic.core.model.LocalPlaylist
import top.aryun.cloudmusic.core.model.Playlist
import top.aryun.cloudmusic.core.model.Song
import top.aryun.cloudmusic.core.model.Source
import top.aryun.cloudmusic.core.net.BiliApi
import top.aryun.cloudmusic.core.net.KugouApi
import top.aryun.cloudmusic.core.bangumi.BangumiCollectionEntry
import top.aryun.cloudmusic.core.net.KuwoApi
import top.aryun.cloudmusic.core.net.MiguApi
import top.aryun.cloudmusic.core.net.NeteaseApi
import top.aryun.cloudmusic.core.net.QQApi
import top.aryun.cloudmusic.core.net.YouTubeApi
import top.aryun.cloudmusic.player.AudioCache
import top.aryun.cloudmusic.player.LocalScan
import top.aryun.cloudmusic.player.PlayerController
import top.aryun.cloudmusic.player.downloadSong
import top.aryun.cloudmusic.ui.Routes
import top.aryun.cloudmusic.ui.components.ChoiceStrip
import top.aryun.cloudmusic.ui.components.InlineLoader
import top.aryun.cloudmusic.ui.components.LoginPromptCard
import top.aryun.cloudmusic.ui.components.PlayAllButton
import top.aryun.cloudmusic.ui.components.RefreshPage
import top.aryun.cloudmusic.ui.components.miuixTopPadding
import top.aryun.cloudmusic.ui.components.SectionHeader
import top.aryun.cloudmusic.ui.components.SongRow
import java.io.File
import top.aryun.cloudmusic.ui.components.WaveProgress
import top.aryun.cloudmusic.core.cache.rememberPageCache
import top.aryun.cloudmusic.ui.components.rememberPageRefresh

/**
 * 曲库：把各数据源的歌单/收藏夹、最近播放与本地音频聚到一页，
 * 顶部按标签切换（仿 NeriPlayer 的 Library）。
 */
@Composable
fun LibraryScreen(nav: NavController) {
    val store = AppGraph.store
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val playState by PlayerController.state.collectAsStateWithLifecycle()

    // 曲库各标签的数据挂在页面缓存上：切走再回来（以及标签来回切）都不必重新拉
    val cache = rememberPageCache()
    var tab by cache.state("tab") { LibraryTab.RECENT }

    // 最近播放 / 本地音频：只读本地存储，进页即取
    var recent by cache.state("recent") { store.readRecentSongs() }
    var local by cache.state("local") { emptyList<Song>() }
    //「已缓存 N 首」只数真归我们管的缓存；扫描进来的本机音乐不占字节，另算
    var localCachedCount by cache.state("localCachedCount") { 0 }
    var localBytes by cache.state("localBytes") { 0L }
    var localDropped by cache.state("localDropped") { 0 }
    var localFavorites by cache.state("localFavorites") { emptyList<Song>() }
    var localPlaylists by cache.state("localPlaylists") { emptyList<LocalPlaylist>() }

    // 各源歌单 / 收藏夹 / 我喜欢。只切到对应标签时拉取，互不清空。
    var neteasePlaylists by cache.state("neteasePlaylists") { emptyList<Playlist>() }
    var neteaseTip by cache.state<String?>("neteaseTip") { null }
    var kugouLikes by cache.state<Playlist?>("kugouLikes") { null }
    var kugouPlaylists by cache.state("kugouPlaylists") { emptyList<Playlist>() }
    var biliLikes by cache.state<Playlist?>("biliLikes") { null }
    var biliCreated by cache.state("biliCreated") { emptyList<Playlist>() }
    var biliCollected by cache.state("biliCollected") { emptyList<Playlist>() }
    var qqPlaylists by cache.state("qqPlaylists") { emptyList<Playlist>() }
    var qqTip by cache.state<String?>("qqTip") { null }
    var kuwoLikes by cache.state<Playlist?>("kuwoLikes") { null }
    var kuwoPlaylists by cache.state("kuwoPlaylists") { emptyList<Playlist>() }
    var kuwoRecommended by cache.state("kuwoRecommended") { emptyList<Playlist>() }
    var kuwoTip by cache.state<String?>("kuwoTip") { null }
    var miguPlaylists by cache.state("miguPlaylists") { emptyList<Playlist>() }
    var miguMyPlaylists by cache.state("miguMyPlaylists") { emptyList<Playlist>() }
    var miguTip by cache.state<String?>("miguTip") { null }
    var youtubePlaylists by cache.state("youtubePlaylists") { emptyList<Playlist>() }
    var bangumiCollections by cache.state("bangumiCollections") { emptyList<BangumiCollectionEntry>() }
    var bangumiFilter by cache.state("bangumiFilter") { 0 }
    var bangumiQuery by cache.state("bangumiQuery") { "" }
    val bangumiRev by AppGraph.bangumiStore.revision.collectAsStateWithLifecycle()
    val localLibraryRev by store.localLibraryRevision.collectAsStateWithLifecycle()
    val miguLoginRev by store.miguLoginRevision.collectAsStateWithLifecycle()
    val downloadRecords by AnimeDownloadManager.records.collectAsStateWithLifecycle()

    LaunchedEffect(localLibraryRev) {
        if (tab == LibraryTab.FAVORITES) {
            localFavorites = store.readLocalFavorites()
            localPlaylists = store.readLocalPlaylists()
        }
    }

    /**
     * 重新核对本地音频索引：文件已被淘汰的条目从索引里剔掉。
     * 扫描进来的本机音乐另外核对一遍 media id —— 用户在文件管理器里删掉的原文件要从列表摘掉。
     */
    fun refreshLocal() {
        // 先让缓存按目录实际内容重新列一遍，被文件管理器删掉的文件才不会算成「还缓存着」
        AudioCache.refresh()
        val indexed = store.readDownloadedSongs()
        val stale = indexed.filterNot { AudioCache.cachedSource(it.key) != null }
        stale.forEach { store.removeDownloadedSong(it.key) }
        val kept = indexed - stale.toSet()

        // aliveIds 返回 null 表示**查不了**（没给权限 / 查询失败）：这时原样保留，
        // 免得用户一收回权限，整份扫描清单就被当成失效一次性清空
        val scanned = store.readScannedSongs()
        val alive = LocalScan.aliveIds(context, scanned)
        if (alive == null) {
            local = kept + scanned
        } else {
            val keptScanned = scanned.filter { alive.contains(it.id) }
            if (keptScanned.size != scanned.size) store.writeScannedSongs(keptScanned)
            local = kept + keptScanned
        }
        localCachedCount = kept.size
        localBytes = AudioCache.totalBytes()
        localDropped = stale.size
    }

    // 「扫描歌曲」：先确认有权限，没给就走系统授权弹窗，拒绝了才提示原因
    var scanning by remember { mutableStateOf(false) }

    fun runScan() {
        if (scanning) return
        scanning = true
        scope.launch {
            val found = LocalScan.scan(context)
            scanning = false
            when {
                found == null -> Toast.makeText(context, R.string.lib_scan_denied, Toast.LENGTH_SHORT)
                    .show()

                found.isEmpty() -> Toast.makeText(context, R.string.lib_scan_empty, Toast.LENGTH_SHORT)
                    .show()

                else -> {
                    store.writeScannedSongs(found)
                    refreshLocal()
                    Toast.makeText(
                        context,
                        context.getString(R.string.lib_scan_done, found.size),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    val scanPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) runScan()
        else Toast.makeText(context, R.string.lib_scan_denied, Toast.LENGTH_SHORT).show()
    }

    // 「最近」的多选下载：长按任意一首进入多选，勾选后一次下多首
    var selecting by remember { mutableStateOf(false) }
    var selectedKeys by remember { mutableStateOf(setOf<String>()) }
    var downloading by remember { mutableStateOf(false) }

    /** 是否已把「最近」里的每一首都勾上了（供「全选 / 取消全选」切换文案）。 */
    val allSelected = recent.isNotEmpty() && recent.all { it.key in selectedKeys }

    fun exitSelection() {
        selecting = false
        selectedKeys = emptySet()
    }

    BackHandler(enabled = selecting, onBack = ::exitSelection)

    fun toggleSelect(song: Song) {
        selectedKeys = if (song.key in selectedKeys) {
            selectedKeys - song.key
        } else {
            selectedKeys + song.key
        }
    }

    /** 把勾中的歌下载到本地：已缓存的跳过，其余并发下载（并发度与歌单页一致）。 */
    fun downloadSelected() {
        if (downloading) return
        val targets = recent.filter { it.key in selectedKeys }
        val skipped = targets.count { AudioCache.cachedSource(it.key) != null }
        val todo = targets.filter { AudioCache.cachedSource(it.key) == null }
        if (todo.isEmpty()) {
            Toast.makeText(context, R.string.lib_dl_exists, Toast.LENGTH_SHORT).show()
            return
        }
        downloading = true
        Toast.makeText(
            context,
            context.getString(R.string.lib_dl_batch_start, todo.size),
            Toast.LENGTH_SHORT,
        ).show()
        scope.launch {
            val results = coroutineScope {
                val gate = Semaphore(MAX_DOWNLOAD_PARALLEL)
                todo.map { song ->
                    async(Dispatchers.IO) { gate.withPermit { downloadSong(context, song) } }
                }.awaitAll()
            }
            downloading = false
            val failed = results.filterNotNull()
            val ok = results.size - failed.size
            Toast.makeText(
                context,
                if (failed.isEmpty()) {
                    context.getString(R.string.lib_dl_batch_done, ok + skipped)
                } else {
                    context.getString(R.string.lib_dl_batch_fail, ok, failed.size, failed.first())
                },
                Toast.LENGTH_SHORT,
            ).show()
            refreshLocal()
            exitSelection()
        }
    }

    suspend fun loadSource() {
        when (tab) {
            LibraryTab.NETEASE -> {
                if (store.isNeteaseLoggedIn) {
                    val mine = runCatching { NeteaseApi.allUserPlaylists() }.getOrDefault(emptyList())
                    if (mine.isNotEmpty()) {
                        neteasePlaylists = mine
                        neteaseTip = null
                    } else {
                        neteasePlaylists = runCatching { NeteaseApi.recommendedPlaylists(12) }
                            .getOrDefault(emptyList())
                        neteaseTip = if (neteasePlaylists.isEmpty()) {
                            context.getString(R.string.lib_netease_tip_offline)
                        } else {
                            context.getString(R.string.lib_netease_tip_fallback)
                        }
                    }
                } else {
                    neteaseTip = context.getString(R.string.lib_netease_tip_login)
                    neteasePlaylists = runCatching { NeteaseApi.recommendedPlaylists(12) }
                        .getOrDefault(emptyList())
                }
            }

            LibraryTab.KUGOU -> {
                if (store.isLoggedIn(Source.KUGOU)) {
                    KugouApi.refreshProfile()
                    kugouLikes = KugouApi.likesPlaylist()
                    kugouPlaylists = KugouApi.userPlaylists()
                        .filterNot { KugouApi.isLikesName(it.name) }
                } else {
                    kugouLikes = null
                    kugouPlaylists = emptyList()
                }
            }

            LibraryTab.BILIBILI -> {
                if (store.isLoggedIn(Source.BILIBILI)) {
                    BiliApi.refreshProfile()
                    biliLikes = BiliApi.likesPlaylist()
                    biliCreated = BiliApi.createdFolders().filterNot { it.id == biliLikes?.id }
                    biliCollected = BiliApi.collectedFolders()
                } else {
                    biliLikes = null
                    biliCreated = emptyList()
                    biliCollected = emptyList()
                }
            }

            LibraryTab.QQ -> {
                if (store.isLoggedIn(Source.QQ)) {
                    val mine = runCatching { QQApi.userPlaylists() }.getOrDefault(emptyList())
                    if (mine.isNotEmpty()) {
                        qqPlaylists = mine
                        qqTip = null
                    } else {
                        qqPlaylists = runCatching { QQApi.recommendedPlaylists(12) }
                            .getOrDefault(emptyList())
                        qqTip = if (qqPlaylists.isEmpty()) {
                            context.getString(R.string.lib_qq_tip_offline)
                        } else {
                            context.getString(R.string.lib_qq_tip_fallback)
                        }
                    }
                } else {
                    qqTip = context.getString(R.string.lib_qq_tip_login)
                    qqPlaylists = runCatching { QQApi.recommendedPlaylists(12) }
                        .getOrDefault(emptyList())
                }
            }

            LibraryTab.KUWO -> {
                if (store.isLoggedIn(Source.KUWO)) {
                    val result = runCatching { KuwoApi.userPlaylists() }.getOrNull()
                    kuwoLikes = result?.likes
                    kuwoPlaylists = result?.playlists.orEmpty()
                    if (kuwoLikes == null && kuwoPlaylists.isEmpty()) {
                        val recommended = runCatching { KuwoApi.recommendedPlaylists() }
                            .getOrDefault(emptyList())
                        kuwoRecommended = recommended
                        kuwoTip = if (recommended.isNotEmpty()) {
                            context.getString(R.string.lib_kuwo_tip_fallback)
                        } else {
                            null
                        }
                    } else {
                        kuwoRecommended = emptyList()
                        kuwoTip = null
                    }
                } else {
                    kuwoLikes = null
                    kuwoPlaylists = emptyList()
                    kuwoRecommended = runCatching { KuwoApi.recommendedPlaylists() }
                        .getOrDefault(emptyList())
                    kuwoTip = null
                }
            }

            LibraryTab.MIGU -> {
                val logged = store.isLoggedIn(Source.MIGU)
                coroutineScope {
                    // 我的歌单和推荐歌单并行拉取，切到咪咕标签时不用等两个请求串行。
                    val my = async {
                        if (logged) runCatching { MiguApi.userPlaylists() } else null
                    }
                    val recommended = async {
                        runCatching { MiguApi.recommendedPlaylists(12) }
                    }
                    miguPlaylists = recommended.await().getOrDefault(emptyList())
                    val result = my.await()
                    if (result == null) {
                        miguMyPlaylists = emptyList()
                        miguTip = null
                    } else {
                        miguMyPlaylists = result.getOrDefault(emptyList())
                        miguTip = result.exceptionOrNull()?.message
                    }
                }
            }

            LibraryTab.YOUTUBE -> {
                youtubePlaylists = if (YouTubeApi.isLoggedIn()) {
                    runCatching { YouTubeApi.userPlaylists() }.getOrDefault(emptyList())
                } else {
                    emptyList()
                }
            }

            else -> Unit
        }
    }

    val refresh = rememberPageRefresh(
        tab,
        miguLoginRev,
        if (tab == LibraryTab.BANGUMI) bangumiRev else null,
    ) {
        when (tab) {
            LibraryTab.RECENT -> recent = store.readRecentSongs()
            LibraryTab.LOCAL -> refreshLocal()
            LibraryTab.FAVORITES -> {
                localFavorites = store.readLocalFavorites()
                localPlaylists = store.readLocalPlaylists()
            }
            LibraryTab.BANGUMI -> bangumiCollections = AppGraph.bangumiStore.collectionEntries()
            LibraryTab.ANIME_DOWNLOAD -> Unit
            else -> loadSource()
        }
    }

    fun play(list: List<Song>, index: Int) {
        if (list.isEmpty()) return
        scope.launch { PlayerController.playQueue(context, list, index) }
    }

    MainSearchPage(
        nav = nav,
        title = R.string.app_tab_library,
        actions = {
            IconButton(onClick = refresh::refresh) {
                Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.lib_refresh))
            }
        },
        tabs = {
            ChoiceStrip(
                labels = LibraryTab.entries.map { stringResource(it.label) },
                selectedIndex = tab.ordinal,
                onSelect = {
                    exitSelection()
                    tab = LibraryTab.entries[it]
                },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        },
    ) {
        RefreshPage(refresh, enabled = !selecting) {
            when (tab) {
                LibraryTab.RECENT -> SongPane(
                    songs = recent,
                    emptyText = stringResource(R.string.lib_recent_empty),
                    playState = playState,
                    onPlay = ::play,
                    onRecentEdited = { recent = store.readRecentSongs() },
                    // 长按进多选（不再一长按就直接下载）：勾好之后点「下载」一次下多首
                    selecting = selecting,
                    selectedKeys = selectedKeys,
                    onToggleSelect = ::toggleSelect,
                    onSongLongClick = { song ->
                        // 未在多选时长按 = 进多选并选中这一首；已在多选时长按 = 勾 / 取消勾
                        if (!selecting) selecting = true
                        toggleSelect(song)
                    },
                    selectionBar = {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 2.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    stringResource(R.string.lib_selected_count, selectedKeys.size),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(Modifier.weight(1f))
                                TextButton(
                                    onClick = {
                                        selectedKeys = if (allSelected) emptySet() else recent.mapTo(mutableSetOf()) { it.key }
                                    },
                                    enabled = recent.isNotEmpty(),
                                ) {
                                    Text(
                                        stringResource(
                                            if (allSelected) R.string.lib_select_clear else R.string.lib_select_all,
                                        ),
                                    )
                                }
                                IconButton(onClick = { exitSelection() }) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.lib_exit_selection),
                                    )
                                }
                            }
                            FilledTonalButton(
                                onClick = { downloadSelected() },
                                enabled = selectedKeys.isNotEmpty() && !downloading,
                                modifier = Modifier.padding(bottom = 6.dp),
                            ) {
                                Text(
                                    stringResource(
                                        if (downloading) R.string.lib_downloading
                                        else R.string.lib_dl_button_count,
                                        if (downloading) 0 else selectedKeys.size,
                                    ),
                                )
                            }
                        }
                    },
                )

                LibraryTab.LOCAL -> LocalPane(
                    songs = local,
                    cachedCount = localCachedCount,
                    bytes = localBytes,
                    dropped = localDropped,
                    emptyText = stringResource(R.string.lib_local_empty),
                    playState = playState,
                    onPlay = ::play,
                    scanning = scanning,
                    onScan = {
                        if (LocalScan.hasPermission(context)) runScan()
                        else scanPermission.launch(LocalScan.requiredPermission())
                    },
                    onClear = {
                        local.forEach {
                            // 扫描进来的音乐只是记在清单里，清空本地只清缓存，不动用户自己的文件
                            if (it.source != Source.LOCAL) AudioCache.remove(it.key)
                        }
                        store.readDownloadedSongs().forEach { store.removeDownloadedSong(it.key) }
                        store.writeScannedSongs(emptyList())
                        refreshLocal()
                    },
                    onRemove = { song ->
                        if (song.source == Source.LOCAL) {
                            store.writeScannedSongs(
                                store.readScannedSongs().filterNot { it.key == song.key },
                            )
                        } else {
                            AudioCache.remove(song.key)
                            store.removeDownloadedSong(song.key)
                        }
                        refreshLocal()
                    },
                )

                LibraryTab.FAVORITES -> LocalFavoritesPane(
                    nav = nav,
                    favorites = localFavorites,
                    playlists = localPlaylists,
                    playState = playState,
                    onRefresh = {
                        localFavorites = store.readLocalFavorites()
                        localPlaylists = store.readLocalPlaylists()
                    },
                )

                LibraryTab.BANGUMI -> BangumiCollectionPane(
                    entries = bangumiCollections,
                    filter = bangumiFilter,
                    query = bangumiQuery,
                    onFilter = { bangumiFilter = it },
                    onQuery = { bangumiQuery = it },
                    onClick = { nav.navigate(Routes.bangumi(it.subject.id)) },
                )

                LibraryTab.ANIME_DOWNLOAD -> AnimeDownloadsPane(downloadRecords)

                LibraryTab.NETEASE -> SourcePane(
                    tip = neteaseTip,
                    loggedIn = store.isNeteaseLoggedIn,
                    loginRoute = Routes.loginSource(Source.NETEASE),
                    nav = nav,
                    empty = neteasePlaylists.isEmpty(),
                    loginText = stringResource(R.string.lib_netease_empty_out),
                    emptyText = stringResource(R.string.lib_netease_empty_in),
                    loginIcon = Icons.Filled.MusicNote,
                    headerTitle = stringResource(
                        if (store.isNeteaseLoggedIn && neteaseTip == null) {
                            R.string.lib_my_playlists
                        } else {
                            R.string.lib_recommended
                        },
                    ),
                    content = {
                        items(neteasePlaylists.chunked(2), key = { it.first().key }) { pair ->
                            PlaylistGrid(pair, nav)
                        }
                    },
                )

                LibraryTab.KUGOU -> SourcePane(
                    tip = null,
                    loggedIn = store.isLoggedIn(Source.KUGOU),
                    loginRoute = Routes.loginSource(Source.KUGOU),
                    nav = nav,
                    empty = kugouLikes == null && kugouPlaylists.isEmpty(),
                    loginText = stringResource(R.string.lib_kugou_empty),
                    emptyText = stringResource(R.string.lib_kugou_empty_in),
                    loginIcon = Icons.Filled.Cloud,
                    headerTitle = "",
                    topContent = {
                        item {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                MyShortcut(
                                    label = stringResource(R.string.my_shortcut_cloud),
                                    icon = Icons.Filled.Cloud,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    if (store.isLoggedIn(Source.KUGOU)) {
                                        nav.navigate(Routes.KUGOU_CLOUD)
                                    } else {
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.my_cloud_login_needed),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                        nav.navigate(Routes.loginSource(Source.KUGOU)) { launchSingleTop = true }
                                    }
                                }
                                MyShortcut(
                                    label = stringResource(R.string.my_shortcut_mv),
                                    icon = Icons.Filled.VideoLibrary,
                                    modifier = Modifier.weight(1f),
                                ) { nav.navigate(Routes.MV_COLLECTION) }
                            }
                        }
                    },
                    content = {
                        if (kugouLikes != null) likesEntry(kugouLikes, Source.KUGOU, nav)
                        if (kugouPlaylists.isNotEmpty()) {
                            item { SectionHeader(title = stringResource(R.string.lib_my_playlists)) }
                            items(kugouPlaylists.chunked(2), key = { it.first().key }) { pair ->
                                PlaylistGrid(pair, nav)
                            }
                        }
                    },
                )

                LibraryTab.BILIBILI -> SourcePane(
                    tip = null,
                    loggedIn = store.isLoggedIn(Source.BILIBILI),
                    loginRoute = Routes.loginSource(Source.BILIBILI),
                    nav = nav,
                    empty = biliLikes == null && biliCreated.isEmpty() && biliCollected.isEmpty(),
                    loginText = stringResource(R.string.lib_bili_empty),
                    emptyText = stringResource(R.string.lib_bili_empty_in),
                    loginIcon = Icons.Filled.SmartDisplay,
                    headerTitle = "",
                    content = {
                        if (biliLikes != null) likesEntry(biliLikes, Source.BILIBILI, nav)
                        if (biliCreated.isNotEmpty()) {
                            item { SectionHeader(title = stringResource(R.string.lib_bili_created)) }
                            items(biliCreated.chunked(2), key = { it.first().key }) { pair ->
                                PlaylistGrid(pair, nav)
                            }
                        }
                        if (biliCollected.isNotEmpty()) {
                            item { SectionHeader(title = stringResource(R.string.lib_bili_subscribed)) }
                            items(biliCollected.chunked(2), key = { it.first().key }) { pair ->
                                PlaylistGrid(pair, nav)
                            }
                        }
                    },
                )

                LibraryTab.QQ -> SourcePane(
                    tip = qqTip,
                    loggedIn = store.isLoggedIn(Source.QQ),
                    loginRoute = Routes.loginSource(Source.QQ),
                    nav = nav,
                    empty = qqPlaylists.isEmpty(),
                    loginText = stringResource(R.string.lib_qq_empty),
                    emptyText = stringResource(R.string.lib_qq_empty_in),
                    loginIcon = Icons.Filled.MusicNote,
                    headerTitle = stringResource(
                        if (store.isLoggedIn(Source.QQ) && qqTip == null) {
                            R.string.lib_my_playlists
                        } else {
                            R.string.lib_recommended
                        },
                    ),
                    content = {
                        items(qqPlaylists.chunked(2), key = { it.first().key }) { pair ->
                            PlaylistGrid(pair, nav)
                        }
                    },
                )

                LibraryTab.KUWO -> SourcePane(
                    tip = kuwoTip,
                    loggedIn = store.isLoggedIn(Source.KUWO),
                    loginRoute = Routes.loginSource(Source.KUWO),
                    nav = nav,
                    empty = kuwoLikes == null && kuwoPlaylists.isEmpty() && kuwoRecommended.isEmpty(),
                    loginText = stringResource(R.string.lib_kuwo_empty),
                    emptyText = stringResource(R.string.lib_kuwo_empty_in),
                    loginIcon = Icons.Filled.MusicNote,
                    headerTitle = "",
                    content = {
                        if (kuwoLikes != null) likesEntry(kuwoLikes, Source.KUWO, nav)
                        if (kuwoPlaylists.isNotEmpty()) {
                            item { SectionHeader(title = stringResource(R.string.lib_my_playlists)) }
                            items(kuwoPlaylists.chunked(2), key = { it.first().key }) { pair ->
                                PlaylistGrid(pair, nav)
                            }
                        }
                        if (kuwoRecommended.isNotEmpty()) {
                            item { SectionHeader(title = stringResource(R.string.lib_recommended)) }
                            items(kuwoRecommended.chunked(2), key = { it.first().key }) { pair ->
                                PlaylistGrid(pair, nav)
                            }
                        }
                    },
                )

                LibraryTab.MIGU -> SourcePane(
                    tip = miguTip,
                    loggedIn = store.isLoggedIn(Source.MIGU),
                    loginRoute = Routes.loginSource(Source.MIGU),
                    nav = nav,
                    empty = miguMyPlaylists.isEmpty() && miguPlaylists.isEmpty(),
                    loginText = stringResource(R.string.lib_migu_empty),
                    emptyText = stringResource(R.string.lib_migu_empty_in),
                    loginIcon = Icons.Filled.MusicNote,
                    headerTitle = "",
                    content = {
                        if (miguMyPlaylists.isNotEmpty()) {
                            item {
                                SectionHeader(title = stringResource(R.string.lib_my_playlists))
                            }
                            items(miguMyPlaylists.chunked(2), key = { it.first().key }) { pair ->
                                PlaylistGrid(pair, nav)
                            }
                        }
                        if (miguPlaylists.isNotEmpty()) {
                            item {
                                SectionHeader(title = stringResource(R.string.lib_recommended))
                            }
                            items(miguPlaylists.chunked(2), key = { it.first().key }) { pair ->
                                PlaylistGrid(pair, nav)
                            }
                        }
                    },
                )

                LibraryTab.YOUTUBE -> SourcePane(
                    tip = null,
                    loggedIn = YouTubeApi.isLoggedIn(),
                    loginRoute = Routes.loginSource(Source.YOUTUBE),
                    nav = nav,
                    empty = youtubePlaylists.isEmpty(),
                    loginText = stringResource(R.string.lib_youtube_empty),
                    emptyText = stringResource(R.string.lib_youtube_empty_in),
                    loginIcon = Icons.Filled.PlayCircle,
                    headerTitle = stringResource(R.string.lib_my_playlists),
                    content = {
                        items(youtubePlaylists.chunked(2), key = { it.first().key }) { pair ->
                            PlaylistGrid(pair, nav)
                        }
                    },
                )
            }
        }
    }
}

/** 批量下载的并发度（与歌单详情页一致）。 */
private const val MAX_DOWNLOAD_PARALLEL = 3

/** 曲库子标签。 */
private enum class LibraryTab(@StringRes val label: Int) {
    RECENT(R.string.lib_tab_recent),
    LOCAL(R.string.lib_tab_local),
    FAVORITES(R.string.lib_tab_local_favorites),
    BANGUMI(R.string.lib_tab_bangumi),
    ANIME_DOWNLOAD(R.string.lib_tab_anime_download),
    NETEASE(R.string.lib_tab_netease),
    KUGOU(R.string.lib_tab_kugou),
    BILIBILI(R.string.lib_tab_bili),
    QQ(R.string.lib_tab_qq),
    KUWO(R.string.lib_tab_kuwo),
    MIGU(R.string.lib_tab_migu),
    YOUTUBE(R.string.lib_tab_youtube),
}

@Composable
private fun AnimeDownloadsPane(records: List<AnimeDownloadRecord>) {
    val context = LocalContext.current
    val sorted = remember(records) { records.sortedByDescending { it.createdAt } }
    val doneCount = sorted.count { it.status == AnimeDownloadManager.STATUS_DONE }

    fun open(record: AnimeDownloadRecord) {
        val path = record.filePath ?: return
        val file = File(path)
        if (!file.exists()) {
            Toast.makeText(context, R.string.anime_dl_no_file, Toast.LENGTH_SHORT).show()
            return
        }
        runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                context.packageName + ".fileprovider",
                file,
            )
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, if (path.endsWith(".mp4", true)) "video/mp4" else "video/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(Intent.createChooser(intent, record.episodeName))
        }.onFailure {
            Toast.makeText(context, R.string.anime_dl_open_failed, Toast.LENGTH_SHORT).show()
        }
    }

    Column(Modifier.fillMaxSize().padding(top = miuixTopPadding())) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.anime_dl_count, sorted.size),
                Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (doneCount > 0) {
                TextButton(onClick = { AnimeDownloadManager.clearCompleted() }) {
                    Text(stringResource(R.string.anime_dl_clear))
                }
            }
        }
        if (sorted.isEmpty()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.anime_dl_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 220.dp),
            ) {
                items(sorted, key = { it.id }) { record ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                record.subjectTitle.ifBlank { "—" },
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                when (record.status) {
                                    AnimeDownloadManager.STATUS_QUEUED -> stringResource(R.string.anime_dl_queued)
                                    AnimeDownloadManager.STATUS_DOWNLOADING -> stringResource(R.string.anime_dl_downloading)
                                    AnimeDownloadManager.STATUS_DONE -> stringResource(R.string.anime_dl_done)
                                    else -> stringResource(R.string.anime_dl_failed)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (record.status == AnimeDownloadManager.STATUS_FAILED) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                            )
                        }
                        Text(
                            record.episodeName,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (record.status == AnimeDownloadManager.STATUS_DOWNLOADING) {
                            WaveProgress(
                                progress = { record.progress },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                "${(record.progress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (record.status == AnimeDownloadManager.STATUS_DONE && record.sizeBytes > 0) {
                            Text(
                                Formatter.formatShortFileSize(context, record.sizeBytes),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        record.error?.takeIf { it.isNotBlank() }?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (record.status == AnimeDownloadManager.STATUS_DONE) {
                                TextButton(onClick = { open(record) }) {
                                    Text(stringResource(R.string.anime_dl_open))
                                }
                            }
                            if (record.status == AnimeDownloadManager.STATUS_FAILED) {
                                TextButton(onClick = { AnimeDownloadManager.retry(record.id) }) {
                                    Text(stringResource(R.string.anime_dl_retry))
                                }
                            }
                            TextButton(onClick = { AnimeDownloadManager.delete(record.id) }) {
                                Text(
                                    stringResource(R.string.anime_dl_delete),
                                    color = MaterialTheme.colorScheme.error,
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
private fun MyShortcut(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.size(6.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 两列歌单卡片；复用 Mine.kt 的 PlaylistCard。 */
@Composable
private fun PlaylistGrid(pair: List<Playlist>, nav: NavController) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        pair.forEach { p ->
            PlaylistCard(p, Modifier.weight(1f)) {
                nav.navigate(Routes.playlist(p.source, p.id))
            }
        }
        if (pair.size == 1) Spacer(Modifier.weight(1f))
    }
}

/** 通用歌曲列表页：「播放全部」+ 行点击播放，[onSongLongClick] 有值时长按会回调。
 *
 * [selecting] 打开后进入多选：行点击与长按都改成勾选，[selectionBar] 顶掉
 * 「播放全部」那一行，用来放全选 / 下载 / 退出。
 */
@Composable
private fun SongPane(
    songs: List<Song>,
    emptyText: String,
    playState: top.aryun.cloudmusic.player.PlayState,
    onPlay: (List<Song>, Int) -> Unit,
    headerContent: (@Composable () -> Unit)? = null,
    songTrailing: (@Composable (Song) -> Unit)? = null,
    onRecentEdited: (() -> Unit)? = null,
    onSongLongClick: ((Song) -> Unit)? = null,
    selecting: Boolean = false,
    selectedKeys: Set<String> = emptySet(),
    onToggleSelect: (Song) -> Unit = {},
    selectionBar: (@Composable () -> Unit)? = null,
) {
    val list = rememberLazyListState()
    var openKey by remember(selecting, songs) { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<Song?>(null) }
    var starred by remember { mutableStateOf(AppGraph.store.historyStars) }
    val context = LocalContext.current
    BackHandler(enabled = openKey != null) { openKey = null }
    LaunchedEffect(list.isScrollInProgress) {
        if (list.isScrollInProgress) openKey = null
    }
    editing?.let { song ->
        EditSongInfoDialog(song = song, onDismiss = {
            editing = null
            onRecentEdited?.invoke()
        })
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        state = list,
        contentPadding = PaddingValues(top = miuixTopPadding() + 8.dp, bottom = 220.dp),
    ) {
        item {
            if (selecting && selectionBar != null) {
                selectionBar()
            } else {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.lib_song_count, songs.size),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    PlayAllButton(songs) { onPlay(it, 0) }
                }
            }
        }
        item { headerContent?.invoke() }
        if (songs.isEmpty()) {
            item { EmptyTip(emptyText) }
        }
        itemsIndexed(songs, key = { index, song -> "$index:${song.key}" }) { index, song ->
            val longPress: (() -> Unit)? = onSongLongClick?.let { holder -> { holder(song) } }
            if (onRecentEdited == null || selecting) {
                SongRow(
                    song = song,
                    position = index,
                    count = songs.size,
                    playing = !selecting && playState.current?.key == song.key,
                    onClick = { if (selecting) onToggleSelect(song) else onPlay(songs, index) },
                    onLongClick = longPress,
                    selecting = selecting,
                    selected = selecting && song.key in selectedKeys,
                    trailing = if (selecting) null else songTrailing?.let { action -> { action(song) } },
                )
                return@itemsIndexed
            }
            val isStarred = song.key in starred
            val expanded = openKey == song.key
            val shareLabel = stringResource(R.string.history_share)
            SwipeActionRow(
                expanded = expanded,
                onExpandedChange = { openKey = if (it) song.key else null },
                actions = listOf(
                    SwipeAction(
                        if (isStarred) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                        stringResource(if (isStarred) R.string.history_unstar else R.string.history_star),
                    ) {
                        starred = if (isStarred) starred - song.key else starred + song.key
                        AppGraph.store.historyStars = starred
                    },
                    SwipeAction(Icons.Rounded.Share, shareLabel) {
                        val details = listOf(song.name, song.artist).filter { it.isNotBlank() }.joinToString(" — ")
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, details)
                        context.startActivity(Intent.createChooser(send, shareLabel))
                    },
                    SwipeAction(Icons.Rounded.Edit, stringResource(R.string.pl_edit_info)) { editing = song },
                ),
            ) { revealed ->
                SongRow(
                    song = song,
                    position = index,
                    count = songs.size,
                    showCover = true,
                    showDuration = !revealed,
                    playing = playState.current?.key == song.key,
                    onClick = { if (openKey != null) openKey = null else onPlay(songs, index) },
                    onLongClick = longPress,
                    trailing = {
                        if (isStarred && !revealed) {
                            Icon(
                                Icons.Rounded.Star, stringResource(R.string.history_star),
                                Modifier.padding(start = 6.dp).size(18.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(onClick = { openKey = if (expanded) null else song.key }) {
                            Icon(
                                Icons.Rounded.MoreHoriz,
                                stringResource(if (expanded) R.string.history_hide_actions else R.string.pl_more),
                            )
                        }
                    },
                )
            }
        }
    }
}

/** 「本地」页：在通用列表上加占用统计与缓存管理，列表下方给出「扫描歌曲」入口。 */
@Composable
private fun LocalPane(
    songs: List<Song>,
    cachedCount: Int,
    bytes: Long,
    dropped: Int,
    emptyText: String,
    playState: top.aryun.cloudmusic.player.PlayState,
    onPlay: (List<Song>, Int) -> Unit,
    scanning: Boolean,
    onScan: () -> Unit,
    onClear: () -> Unit,
    onRemove: (Song) -> Unit,
) {
    SongPane(
        songs = songs,
        emptyText = emptyText,
        playState = playState,
        onPlay = onPlay,
        songTrailing = { song ->
            IconButton(onClick = { onRemove(song) }, modifier = Modifier.size(36.dp)) {
                Icon(
                    // 本机音乐删的只是「从列表里移除」，缓存曲删的是文件，文案分开写
                    Icons.Filled.DeleteOutline,
                    contentDescription = stringResource(
                        if (song.source == Source.LOCAL) R.string.lib_remove_entry
                        else R.string.lib_remove_cache,
                    ),
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        headerContent = {
            Column {
                SectionHeader(
                    // 只数真占磁盘的缓存；扫描进来的本机音乐不计入「已缓存」
                    title = stringResource(R.string.lib_cached_header, cachedCount, formatBytes(bytes)),
                    action = if (songs.isEmpty()) null else stringResource(R.string.lib_clear),
                    onAction = if (songs.isEmpty()) null else onClear,
                )
                if (dropped > 0) {
                    Text(
                        stringResource(R.string.lib_dropped, dropped),
                        Modifier.padding(horizontal = 16.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ScanEntry(scanning = scanning, onScan = onScan)
            }
        },
    )
}

/** 「本地」列表下方的「扫描歌曲」入口：点一下把手机里已有的音乐列进本地。 */
@Composable
private fun ScanEntry(scanning: Boolean, onScan: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(enabled = !scanning, onClick = onScan)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (scanning) {
            InlineLoader(Modifier.size(18.dp))
        } else {
            Icon(
                Icons.Outlined.LibraryMusic,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.size(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(if (scanning) R.string.lib_scan_scanning else R.string.lib_scan),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                stringResource(R.string.lib_scan_desc),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            Icons.Filled.KeyboardArrowRight,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 各源歌单标签页：未登录给登录入口，加载中给转圈，有数据就铺歌单网格。 */
@Composable
private fun SourcePane(
    tip: String?,
    loggedIn: Boolean,
    loginRoute: String,
    nav: NavController,
    empty: Boolean,
    loginText: String,
    emptyText: String,
    headerTitle: String,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
    loginIcon: ImageVector = Icons.Outlined.AccountCircle,
    topContent: (androidx.compose.foundation.lazy.LazyListScope.() -> Unit)? = null,
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = miuixTopPadding() + 8.dp, bottom = 220.dp),
    ) {
        topContent?.invoke(this)
        if (!loggedIn) {
            item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    LoginPromptCard(
                        icon = loginIcon,
                        title = loginText,
                        buttonText = stringResource(R.string.lib_go_login),
                        onClick = { nav.navigate(loginRoute) { launchSingleTop = true } },
                    )
                }
            }
        }
        tip?.let { message ->
            item {
                Text(
                    message,
                    Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        when {
            empty && !loggedIn -> Unit
            empty -> item { EmptyTip(if (loggedIn) emptyText else "") }
            else -> {
                if (headerTitle.isNotEmpty()) item { SectionHeader(title = headerTitle) }
                content()
            }
        }
    }
}

/** 空态提示。 */
@Composable
private fun EmptyTip(text: String) {
    Text(
        text,
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 32.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** 字节数 → 人类可读。 */
internal fun formatBytes(bytes: Long): String = when {
    bytes >= 1L shl 30 -> "%.1f GB".format(bytes / (1L shl 30).toDouble())
    bytes >= 1L shl 20 -> "%.1f MB".format(bytes / (1L shl 20).toDouble())
    bytes >= 1L shl 10 -> "%.1f KB".format(bytes / (1L shl 10).toDouble())
    else -> "$bytes B"
}
