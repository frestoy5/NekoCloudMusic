package top.aryun.cloudmusic.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.model.CloudDriveInfo
import top.aryun.cloudmusic.core.model.Song
import top.aryun.cloudmusic.core.model.Source
import top.aryun.cloudmusic.core.net.KugouApi
import top.aryun.cloudmusic.player.PlayerController
import top.aryun.cloudmusic.ui.Routes
import top.aryun.cloudmusic.ui.components.InlineLoader
import top.aryun.cloudmusic.ui.components.RefreshPage
import top.aryun.cloudmusic.ui.components.SongRow
import top.aryun.cloudmusic.ui.components.WaveProgress
import top.aryun.cloudmusic.core.cache.rememberPageCache
import top.aryun.cloudmusic.ui.components.rememberPageRefresh

/** 酷狗云盘：列表、容量和播放。数据取自 `/v1/get_list`（见 KugouClient.userCloud）。 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun KugouCloudScreen(nav: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val playState by PlayerController.state.collectAsStateWithLifecycle()
    val listState: LazyListState = rememberLazyListState()
    val cache = rememberPageCache()
    val hadSongs = remember { cache.has("songs") }
    var info by cache.state("info") { CloudDriveInfo() }
    var songs by cache.state("songs") { emptyList<Song>() }
    var page by cache.state("page") { 1 }
    var hasMore by cache.state("hasMore") { false }
    var loading by remember { mutableStateOf(!hadSongs) }
    var loadingMore by remember { mutableStateOf(false) }
    var loggedIn by cache.state("loggedIn") { KugouApi.isLoggedIn }
    var failed by cache.state("failed") { false }

    suspend fun load(target: Int, append: Boolean) {
        if (loadingMore || (append && loading)) return
        if (append) loadingMore = true else loading = true
        val result = runCatching { KugouApi.cloudDrive(target, 30) }.getOrNull()
        if (result != null) {
            failed = result.failed
            info = result.info
            songs = if (append) {
                (songs + result.songs).distinctBy { it.key }
            } else {
                result.songs
            }
            page = target
            hasMore = result.hasMore && result.songs.isNotEmpty()
        } else {
            failed = true
            hasMore = false
        }
        loading = false
        loadingMore = false
    }

    val refresh = rememberPageRefresh(loggedIn) {
        if (loggedIn) load(1, append = false) else loading = false
    }

    // 从登录页返回后自动识别新登录态并重新拉云盘。
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val nowLoggedIn = KugouApi.isLoggedIn
                loggedIn = nowLoggedIn
                if (!nowLoggedIn) {
                    songs = emptyList()
                    hasMore = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 滚到列表末尾附近自动拉下一页；云盘通常一页 30 首。
    LaunchedEffect(listState, hasMore, loading, songs.size) {
        if (!hasMore || loading || loadingMore || songs.isEmpty()) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { last ->
                if (!loadingMore && last >= listState.layoutInfo.totalItemsCount - 4) {
                    load(page + 1, append = true)
                }
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.my_cloud_title)) },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.bili_back),
                        )
                    }
                },
                actions = {
                    if (loggedIn) {
                        IconButton(onClick = refresh::refresh, enabled = !loadingMore) {
                            Icon(
                                Icons.Filled.Refresh,
                                contentDescription = stringResource(R.string.lib_refresh),
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        RefreshPage(refresh, Modifier.padding(padding), enabled = loggedIn && !loadingMore) {
            when {
                !loggedIn -> Column(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        stringResource(R.string.my_cloud_login_needed),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.size(14.dp))
                    FilledTonalButton(onClick = {
                        nav.navigate(Routes.loginSource(Source.KUGOU)) { launchSingleTop = true }
                    }) { Text(stringResource(R.string.lib_go_login)) }
                }

                songs.isEmpty() && failed -> Column(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        stringResource(R.string.my_cloud_load_fail),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.size(14.dp))
                    FilledTonalButton(onClick = refresh::refresh, enabled = !loadingMore) { Text(stringResource(R.string.bili_retry)) }
                }

                songs.isEmpty() -> Column(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        stringResource(R.string.my_cloud_empty),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        stringResource(R.string.my_cloud_empty_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                else -> LazyColumn(
                    Modifier
                        .fillMaxSize(),
                    state = listState,
                    contentPadding = PaddingValues(bottom = 140.dp),
                ) {
                    item {
                        CloudHeader(info = info, loaded = songs.size)
                    }
                    itemsIndexed(songs, key = { i, s -> "$i:${s.key}" }) { index, song ->
                        SongRow(
                            song = song,
                            position = index,
                            count = songs.size,
                            playing = playState.current?.key == song.key,
                            onClick = {
                                scope.launch { PlayerController.playQueue(context, songs, index) }
                            },
                        )
                    }
                    item {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            when {
                                loadingMore -> InlineLoader(
                                    Modifier.size(22.dp),
                                )
                                hasMore -> TextButton(onClick = {
                                    scope.launch { load(page + 1, append = true) }
                                }) { Text(stringResource(R.string.my_cloud_load_more)) }
                                else -> Text(
                                    stringResource(R.string.my_cloud_no_more),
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

@Composable
private fun CloudHeader(info: CloudDriveInfo, loaded: Int) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.my_cloud_count, info.totalCount.takeIf { it > 0 } ?: loaded),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            if (info.maxBytes > 0L) {
                Text(
                    stringResource(
                        R.string.my_cloud_capacity,
                        formatBytes(info.usedBytes),
                        formatBytes(info.maxBytes),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (info.maxBytes > 0L) {
            Spacer(Modifier.size(8.dp))
            WaveProgress(
                progress = { (info.usedBytes.toFloat() / info.maxBytes).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
            )
            if (info.availableBytes > 0L) {
                Spacer(Modifier.size(6.dp))
                Text(
                    stringResource(
                        R.string.my_cloud_remaining,
                        formatBytes(info.availableBytes),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
