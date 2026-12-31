package top.aryun.cloudmusic.ui.screen

import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.safeDrawingPadding
import top.aryun.cloudmusic.ui.components.MiuixPageScaffold
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowCompat
import androidx.compose.ui.window.DialogProperties
import top.aryun.cloudmusic.ui.theme.AppTheme
import top.yukonga.miuix.kmp.basic.SearchBar as MiSearchBar
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.InputField as MiInputField
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.AppBarWithSearch
import androidx.compose.material3.ExpandedDockedSearchBarWithGap
import androidx.compose.material3.ExpandedFullScreenContainedSearchBar
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarState
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.rememberContainedSearchBarState
import androidx.compose.ui.platform.LocalFocusManager
import top.aryun.cloudmusic.core.cache.PageCacheHost
import top.aryun.cloudmusic.ui.LocalWideLayout
import androidx.annotation.StringRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material3.ExperimentalMaterial3Api
import top.aryun.cloudmusic.ui.widgets.FilledTonalButton
import top.aryun.cloudmusic.ui.widgets.FilledTonalIconButton
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.customsource.lxSourceKeyToSource
import top.aryun.cloudmusic.core.customsource.platformSource
import top.aryun.cloudmusic.core.model.Album
import top.aryun.cloudmusic.core.model.Artist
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
import top.aryun.cloudmusic.ui.Routes
import top.aryun.cloudmusic.ui.artworkLink
import top.aryun.cloudmusic.ui.movingSearchArtwork
import top.aryun.cloudmusic.ui.components.ChoiceStrip
import top.aryun.cloudmusic.ui.components.InlineLoader
import top.aryun.cloudmusic.ui.components.RefreshList
import top.aryun.cloudmusic.ui.components.RefreshPage
import top.aryun.cloudmusic.ui.components.SongRow
import top.aryun.cloudmusic.ui.components.labelText
import top.aryun.cloudmusic.core.cache.rememberPageCache
import top.aryun.cloudmusic.ui.components.rememberPageRefresh

/** 结果分类页签：label 存资源 id，使用处再 stringResource（同 ui/App.kt 的 TopTab）。 */
private data class CatalogTab(@StringRes val label: Int)

private val catalogTabs = listOf(
    CatalogTab(R.string.srch_tab_songs),
    CatalogTab(R.string.srch_tab_playlists),
    CatalogTab(R.string.srch_tab_artists),
    CatalogTab(R.string.srch_tab_albums),
)

/** 「全部源」聚合视图里每个源最多预览几首，想看完整列表点「查看全部」进入单源视图。 */
private const val GROUP_PREVIEW = 6

/**
 * 单个数据源的搜索超时。
 *
 * 聚合视图是四源并行的，若不给单源设超时，最慢那个会拖住整体刷新——
 * 一个源连不上（典型是 YouTube 国内直连不上）就表现为「所有源一起转圈」。
 *
 * 放到 20s 是因为现在已经「到达即渲染」：慢源不再阻塞别的源，这里只需兜住
 * 「永远不回来」这一种情况。取值要高于 HTTP 层 15s 的 connect 超时，
 * 好让更具体的原生错误信息先浮出来，而不是被一句笼统的超时盖掉。
 */
private const val SOURCE_SEARCH_TIMEOUT_MS = 20_000L

private suspend fun searchSongsOn(source: Source, term: String): List<Song> = when (source) {
    Source.NETEASE -> NeteaseApi.searchSongs(term).items
    Source.QQ -> QQApi.searchSongs(term).items
    Source.KUWO -> KuwoApi.searchSongs(term).items
    Source.KUGOU -> KugouApi.searchSongs(term).items
    Source.BILIBILI -> BiliApi.searchSongs(term).items
    Source.YOUTUBE -> YouTubeApi.searchSongs(term).items
    Source.MIGU -> MiguApi.searchSongs(term).items
    Source.LOCAL -> emptyList()
}

/** 固定在各主页面的列表之外。热搜和输入框共用同一份搜索状态。 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MainSearchPage(
    nav: NavController,
    @StringRes title: Int,
    hotWord: String? = null,
    onWordConsumed: () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    tabs: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val state = rememberContainedSearchBarState()
    val field = rememberTextFieldState()
    val scope = rememberCoroutineScope()
    val miuix = AppTheme.miuix
    var miExpanded by rememberSaveable { mutableStateOf(false) }
    val expanded = if (miuix) miExpanded else state.currentValue == SearchBarValue.Expanded
    LaunchedEffect(hotWord) {
        if (hotWord != null) {
            field.setTextAndPlaceCursorAtEnd(hotWord)
            try {
                if (miuix) miExpanded = true else state.animateToExpanded()
            } finally {
                onWordConsumed()
            }
        }
    }
    LaunchedEffect(expanded) {
        if (!expanded && hotWord == null) field.setTextAndPlaceCursorAtEnd("")
    }
    if (miuix) {
        MiuixPageScaffold(
            title = stringResource(title),
            navigationIcon = {},
            actions = {
                IconButton(onClick = { miExpanded = true }) {
                    Icon(Icons.Filled.Search, stringResource(R.string.app_search_hint))
                }
                actions()
            },
            belowTitle = tabs,
        ) { content() }
    } else {
        Column(Modifier.fillMaxSize()) {
            AppBarWithSearch(
                state = state,
                inputField = {
                    SearchBarDefaults.InputField(
                        textFieldState = field,
                        searchBarState = state,
                        onSearch = { scope.launch { state.animateToExpanded() } },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(stringResource(R.string.app_search_hint), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        trailingIcon = {
                            IconButton(onClick = { scope.launch { state.animateToExpanded() } }) {
                                Icon(Icons.Filled.Search, stringResource(R.string.srch_action))
                            }
                        },
                    )
                },
                actions = actions,
            )
            tabs()
            content()
        }
    }
    if (expanded) {
        PageCacheHost("search") {
            SearchOverlay(nav, state, field, hotWord = hotWord, close = { miExpanded = false })
        }
    }
}

/** 底栏「搜索」页：直接进入搜索状态，不再依赖首页搜索框。 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SearchScreen(nav: NavController) {
    val state = rememberContainedSearchBarState()
    val field = rememberTextFieldState()
    LaunchedEffect(Unit) { state.animateToExpanded() }
    SearchOverlay(
        nav = nav,
        state = state,
        field = field,
        hotWord = null,
        close = {
            if (!nav.popBackStack()) {
                nav.navigate(Routes.HOME) { popUpTo(0) }
            }
        },
        standalone = true,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun SearchOverlay(
    nav: NavController,
    state: SearchBarState,
    field: TextFieldState,
    hotWord: String?,
    close: () -> Unit,
    standalone: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playState by PlayerController.state.collectAsStateWithLifecycle()

    // 搜索现场用 rememberSaveable 持久化：从搜索页进播放器/歌单/详情再返回时
    // （那些页面都是 popBackStack 回来、本页 composable 重建），关键词、已提交词、
    // 选中的源与页签都还在，结果列表由下方 LaunchedEffect 自动重新拉取——
    // 否则一回来就掉回热搜初始页，用户要重新输一遍词。
    val query = field.text.toString()
    var submitted by rememberSaveable { mutableStateOf(hotWord.orEmpty()) }
    var allSources by rememberSaveable { mutableStateOf(true) }
    var source by rememberSaveable { mutableStateOf(Source.NETEASE) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var customMode by rememberSaveable { mutableStateOf(false) }
    val customSources by AppGraph.customSources.sources.collectAsStateWithLifecycle()
    val enabledCustomSources = customSources.filter { it.enabled }
    val customSourceSignature = enabledCustomSources.joinToString("|") { it.id }
    val customSourceNames = enabledCustomSources.joinToString("、") { it.name }

    // 搜索结果挂在页面缓存上，按搜索词 / 页签 / 数据源分开存：
    // 刷新键（submitted / tab / source / allSources）与 rememberPageRefresh 的键一一对应，
    // 命中缓存时直接展示上次结果，换了词或筛选条件则各用各的缓存，不会串数据。
    val cache = rememberPageCache()
    var songsBySource by cache.state("songsBySource", submitted) { emptyMap<Source, List<Song>>() }
    var sourceErrors by cache.state("sourceErrors", submitted) { emptyMap<Source, String>() }
    var customSongs by cache.state("customSongs", submitted, customSourceSignature) { emptyList<Song>() }
    var customError by cache.state<String?>("customError", submitted, customSourceSignature) { null }
    var playlists by cache.state("playlists", submitted, tab, source, allSources) { emptyList<Playlist>() }
    var artists by cache.state("artists", submitted, tab, source, allSources) { emptyList<Artist>() }
    var albums by cache.state("albums", submitted, tab, source, allSources) { emptyList<Album>() }
    var suggests by remember { mutableStateOf<List<String>>(emptyList()) }
    var hotWords by cache.state("hotWords") { emptyList<String>() }
    // 搜索历史：进页面读一次，之后每次提交 / 删除都重读（存 SessionStore，跨启动保留）
    var history by remember { mutableStateOf(AppGraph.store.searchHistory()) }
    var error by cache.state<String?>("catalogError", submitted, tab, source, allSources) { null }
    var submitCount by remember { mutableIntStateOf(0) }
    val tabs = if (!allSources && source == Source.MIGU) catalogTabs.take(2) else catalogTabs

    LaunchedEffect(enabledCustomSources.isEmpty()) {
        if (enabledCustomSources.isEmpty()) customMode = false
    }

    LaunchedEffect(customMode) {
        if (customMode) {
            tab = 0
            allSources = false
        }
    }

    LaunchedEffect(Unit) {
        if (hotWord != null) {
            AppGraph.store.addSearchHistory(hotWord)
            history = AppGraph.store.searchHistory()
        }
    }

    val hotRefresh = rememberPageRefresh {
        NeteaseApi.hotSearch().takeIf { it.isNotEmpty() }?.let { hotWords = it }
    }

    LaunchedEffect(query, allSources, source, customMode) {
        suggests = emptyList()
        if (customMode || !(allSources || source == Source.NETEASE)) return@LaunchedEffect
        if (query.isBlank() || query == submitted) return@LaunchedEffect
        kotlinx.coroutines.delay(250)
        if (query.isNotBlank() && query != submitted) {
            suggests = runCatching { NeteaseApi.searchSuggest(query) }.getOrDefault(emptyList())
        }
    }

    // 提交一次搜索，所有在线源并行各搜各的：聚合视图直接分组展示，
    // 单源视图从同一份结果里取，不再重复请求。
    //
    // 这里有两处缺一不可，否则就会变成「所有源一起转圈」：
    //  1. 逐源超时（[SOURCE_SEARCH_TIMEOUT_MS]）。YouTube 走 Innertube、还要跑 EJS
    //     challenge 的 WebView 回退求解，直连不上时会长时间空转；不设超时的话
    //     协程会一直等它，而界面上网易云/酷狗/B 站明明早就搜完了。
    //  2. 到达即渲染。原本要等所有源全部回来才整体刷新，等于让快的等慢的；
    //     现在每个源一回来就并进 songsBySource，快的先显示。
    val customRefreshKey = if (customMode) customSourceSignature else ""
    val songRefresh = rememberPageRefresh("songs", submitted, customMode, customRefreshKey) { manual ->
        if (!manual) {
            if (customMode) {
                customSongs = emptyList()
                customError = null
            } else {
                songsBySource = emptyMap()
                sourceErrors = emptyMap()
            }
        }
        if (submitted.isBlank()) return@rememberPageRefresh
        val term = submitted
        if (customMode) {
            customError = null
            val builtInTargets = linkedMapOf<Source, String>()
            enabledCustomSources.forEach { customSource ->
                if (customSource.isLx) {
                    customSource.sources.keys.forEach { key ->
                        lxSourceKeyToSource(key)?.let { platform ->
                            builtInTargets.putIfAbsent(platform, customSource.id)
                        }
                    }
                } else if (customSource.isMusicFree && !customSource.canSearch && customSource.canResolve) {
                    customSource.platformSource()?.let { platform ->
                        builtInTargets.putIfAbsent(platform, customSource.id)
                    }
                }
            }
            val mfSources = enabledCustomSources.filter { it.isMusicFree && it.canSearch }
            if (builtInTargets.isEmpty() && mfSources.isEmpty()) {
                customSongs = emptyList()
                customError = context.getString(R.string.srch_custom_unavailable)
                return@rememberPageRefresh
            }
            coroutineScope {
                val builtInJobs = builtInTargets.map { (platform, customSourceId) ->
                    async {
                        runCatching {
                            val items = withTimeoutOrNull(SOURCE_SEARCH_TIMEOUT_MS) {
                                searchSongsOn(platform, term)
                            }
                            if (items == null) {
                                throw IllegalStateException(context.getString(R.string.srch_source_timeout))
                            }
                            if (customSourceId.isBlank()) items
                            else items.map { it.copy(customSourceId = customSourceId) }
                        }
                    }
                }
                val mfJobs = mfSources.map { customSource ->
                    async {
                        runCatching {
                            val items = withTimeoutOrNull(SOURCE_SEARCH_TIMEOUT_MS) {
                                AppGraph.customSources.searchMusicFree(term, customSource)
                            }
                            if (items == null) {
                                throw IllegalStateException(context.getString(R.string.srch_source_timeout))
                            }
                            items
                        }
                    }
                }
                val found = mutableListOf<Song>()
                var firstError: String? = null
                val collect: (Result<List<Song>>) -> Unit = { result ->
                    result.onSuccess { found += it }.onFailure {
                        if (firstError == null) {
                            firstError = it.message ?: context.getString(R.string.srch_fail)
                        }
                    }
                }
                builtInJobs.forEach { collect(it.await()) }
                mfJobs.forEach { collect(it.await()) }
                customSongs = found.distinctBy { it.key }
                customError = if (customSongs.isEmpty()) firstError else null
            }
            return@rememberPageRefresh
        }
        coroutineScope {
            Source.online.forEach { s ->
                async {
                    val result = runCatching {
                        val items = withTimeoutOrNull(SOURCE_SEARCH_TIMEOUT_MS) {
                            searchSongsOn(s, term)
                        }
                        // 超时要能落到该源自己的分组标题上，不能静默当成「没结果」——
                        // 否则用户会以为是搜不到。这里刻意不用 error()：
                        // 本作用域里有个叫 error 的局部状态变量，会撞名
                        if (items == null) {
                            throw IllegalStateException(context.getString(R.string.srch_source_timeout))
                        }
                        items
                    }
                    val ok = result.getOrNull()
                    if (ok != null) {
                        songsBySource = songsBySource + (s to ok)
                        sourceErrors = sourceErrors - s
                    } else {
                        val reason = result.exceptionOrNull()?.message
                            ?: context.getString(R.string.srch_fail)
                        sourceErrors = sourceErrors + (s to reason)
                    }
                }
            }
        }
    }

    // 网易云的歌单/歌手/专辑分类结果：切到对应页签才拉
    val catalogRefresh = rememberPageRefresh(submitted, tab, source, allSources) { manual ->
        if (!manual) {
            playlists = emptyList()
            artists = emptyList()
            albums = emptyList()
        }
        error = null
        if (customMode || submitted.isBlank() || tab == 0 || allSources ||
            (source != Source.NETEASE && source != Source.MIGU)
        ) return@rememberPageRefresh
        runCatching {
            when (tab) {
                1 -> playlists = if (source == Source.MIGU) {
                    MiguApi.searchPlaylists(submitted).items
                } else {
                    NeteaseApi.searchPlaylists(submitted).items
                }
                2 -> artists = NeteaseApi.searchArtists(submitted).items
                else -> albums = NeteaseApi.searchAlbums(submitted).items
            }
        }.onFailure { error = it.message ?: context.getString(R.string.srch_fail) }
    }

    val resultsRefresh = when {
        tab > 0 -> catalogRefresh
        else -> songRefresh
    }

    fun submit(term: String) {
        if (term.isBlank()) return
        if (term == submitted && term == query) resultsRefresh.refresh()
        field.setTextAndPlaceCursorAtEnd(term)
        submitted = term
        // 记进历史：热搜词、猜你想搜、历史条目点出来的搜索一样算数，
        // 下次进来就能直接点，不用再输一遍
        AppGraph.store.addSearchHistory(term)
        history = AppGraph.store.searchHistory()
        submitCount++
    }

    /** 进入单源视图：只看某个源的完整结果。 */
    fun focus(s: Source) {
        customMode = false
        allSources = false
        source = s
        tab = 0
    }

    val inputField = @Composable {
        SearchBarDefaults.InputField(
            textFieldState = field,
            searchBarState = state,
            onSearch = ::submit,
            modifier = Modifier.fillMaxWidth(),
            colors = SearchBarDefaults.containedColors(state).inputFieldColors,
            placeholder = {
                Text(
                    stringResource(R.string.srch_hint),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = {
                if (standalone) {
                    IconButton(onClick = close) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.srch_back))
                    }
                } else {
                    IconButton(onClick = { scope.launch { state.animateToCollapsed() } }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.srch_back))
                    }
                }
            },
            trailingIcon = {
                Row {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = {
                            field.setTextAndPlaceCursorAtEnd("")
                            submitted = ""
                        }) {
                            Icon(Icons.Filled.Close, stringResource(R.string.srch_clear))
                        }
                    }
                    FilledTonalIconButton(onClick = { submit(query) }, enabled = query.isNotBlank()) {
                        Icon(Icons.Filled.Search, stringResource(R.string.srch_action))
                    }
                }
            },
        )
    }
    val listState = rememberSaveable(
        submitted,
        tab,
        source,
        allSources,
        customMode,
        saver = LazyListState.Saver,
    ) { LazyListState() }
    val results = @Composable {
        val anchor = remember(listState) {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }
        LaunchedEffect(listState) {
            val (index, offset) = anchor
            if (index == 0 && offset == 0) return@LaunchedEffect
            withFrameNanos { }
            withFrameNanos { }
            if (!listState.isScrollInProgress) {
                listState.scrollToItem(index, offset)
            }
        }
        // 焦点属于搜索对话框窗口，在该窗口内提交后收起键盘。
        val focus = LocalFocusManager.current
        val keyboard = LocalSoftwareKeyboardController.current
        LaunchedEffect(submitCount) {
            if (submitted.isNotBlank() && submitted == query) {
                // 搜索组件在打开窗口的首帧自动聚焦。返回已有结果时，等它完成再清除焦点。
                withFrameNanos { }
                focus.clearFocus()
                keyboard?.hide()
            }
        }
        val sources = Source.online
        ChoiceStrip(
            labels = listOf(stringResource(R.string.srch_all_sources)) + sources.map { it.labelText() },
            selectedIndex = when {
                customMode -> -1
                allSources -> 0
                else -> sources.indexOf(source) + 1
            },
            onSelect = { index ->
                if (index == 0) {
                    customMode = false
                    allSources = true
                    tab = 0
                } else {
                    focus(sources[index - 1])
                }
            },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            trailing = if (enabledCustomSources.isNotEmpty()) {
                {
                    ToggleButton(
                        checked = customMode,
                        onCheckedChange = {
                            customMode = true
                            allSources = false
                            tab = 0
                        },
                        shapes = ToggleButtonDefaults.shapes(),
                        colors = ToggleButtonDefaults.toggleButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            checkedContainerColor = MaterialTheme.colorScheme.primary,
                            checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Extension,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.srch_custom_sources), maxLines = 1)
                    }
                }
            } else {
                null
            },
        )

        if (submitted.isEmpty() || query != submitted) {
            RefreshList(
                refresh = hotRefresh,
                enabled = !customMode && query.isBlank() && (allSources || source == Source.NETEASE),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // 搜索历史排最前，只在还没输入关键词时展示：
                // 输字过程中正被猜你想搜顶着，把历史挤走反而碍事
                if (query.isBlank() && history.isNotEmpty()) {
                    item {
                        val boxShape = RoundedCornerShape(8.dp)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                Modifier
                                    .clip(boxShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, boxShape)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    stringResource(R.string.srch_history),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            Box(
                                Modifier
                                    .clip(boxShape)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, boxShape)
                                    .clickable {
                                        AppGraph.store.clearSearchHistory()
                                        history = emptyList()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    stringResource(R.string.srch_history_clear),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                    item {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(history) { term ->
                                HistoryChip(
                                    text = term,
                                    onClick = { submit(term) },
                                    onRemove = {
                                        AppGraph.store.removeSearchHistory(term)
                                        history = AppGraph.store.searchHistory()
                                    },
                                )
                            }
                        }
                    }
                }

                if (customMode) {
                    item {
                        Text(
                            stringResource(R.string.srch_custom_detected, customSourceNames),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                } else if ((allSources || source == Source.NETEASE) && suggests.isNotEmpty()) {
                    item { Text(stringResource(R.string.srch_suggest), style = MaterialTheme.typography.titleSmall) }
                    items(suggests) { s ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { submit(s) }
                                .padding(vertical = 8.dp),
                        ) {
                            Icon(
                                Icons.Filled.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(s, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                } else if ((allSources || source == Source.NETEASE) && hotWords.isNotEmpty()) {
                    item { Text(stringResource(R.string.srch_hot), style = MaterialTheme.typography.titleSmall) }
                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            hotWords.forEach { w ->
                                FilledTonalButton(onClick = { submit(w) }) { Text(w) }
                            }
                        }
                    }
                } else if (!allSources && source != Source.NETEASE) {
                    item {
                        Text(
                            stringResource(R.string.srch_in_source, source.labelText()),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    item { Text(stringResource(R.string.srch_prompt), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        } else {
            // 歌曲/歌单/歌手/专辑页签：网易云保留完整分类，咪咕目前提供歌曲与歌单
            val showCatalogTabs = !customMode && !allSources &&
                (source == Source.NETEASE || source == Source.MIGU)
            if (AppTheme.miuix) {
                if (showCatalogTabs) ChoiceStrip(
                    tabs.map { stringResource(it.label) }, tab, { tab = it }, Modifier.padding(horizontal = 16.dp),
                )
            } else PrimaryTabRow(selectedTabIndex = if (showCatalogTabs) tab else 0) {
                if (showCatalogTabs) {
                    tabs.forEachIndexed { i, tabItem ->
                        Tab(
                            selected = tab == i,
                            onClick = { tab = i },
                            text = { Text(stringResource(tabItem.label)) },
                        )
                    }
                } else {
                    Tab(selected = true, onClick = {}, text = { Text(stringResource(catalogTabs[0].label)) })
                }
            }

            // 同一关键词下刷新保留旧结果。首次聚合搜索仍按来源逐个展示。
            val waiting = if (customMode) {
                customSongs.isEmpty() && customError == null
            } else if (allSources) {
                songsBySource.isEmpty() && sourceErrors.isEmpty()
            } else {
                source !in songsBySource && source !in sourceErrors
            }
            RefreshPage(
                refresh = resultsRefresh,
                showInitialLoader = resultsRefresh.initialLoading && (tab > 0 || waiting),
            ) {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = PaddingValues(top = 8.dp, bottom = 220.dp),
                ) {
                    error?.let { msg ->
                        item { Text(msg, Modifier.padding(24.dp), color = MaterialTheme.colorScheme.error) }
                    }
                    when {
                        customMode -> {
                            item(key = "custom_group_header") {
                                CustomSourceGroupHeader(
                                    count = customSongs.size,
                                    error = customError,
                                    loading = songRefresh.initialLoading &&
                                        customSongs.isEmpty() &&
                                        customError == null,
                                    sourceNames = customSourceNames,
                                )
                            }
                            if (customSongs.isEmpty() && customError == null && !songRefresh.initialLoading) {
                                emptyItem()
                            }
                            itemsIndexed(customSongs, key = { i, song -> "custom:$i:${song.key}" }) { i, song ->
                                SongRow(
                                    song = song,
                                    position = i,
                                    showCover = true,
                                    count = customSongs.size,
                                    onClick = {
                                        scope.launch {
                                            PlayerController.playQueue(context, customSongs, i)
                                        }
                                    },
                                    playing = playState.current?.key == song.key,
                                )
                            }
                        }
                        tab > 0 -> when (tab) {
                            1 -> {
                                if (playlists.isEmpty() && error == null) emptyItem()
                                items(playlists, key = { it.id }) { p ->
                                    PlaylistRow(p) { nav.navigate(Routes.playlist(p.source, p.id)) }
                                }
                            }
                            2 -> {
                                if (artists.isEmpty() && error == null) emptyItem()
                                items(artists, key = { it.id + it.name }) { a ->
                                    ArtistRow(a) { if (a.id.isNotEmpty()) nav.navigate(Routes.artist(a.id)) }
                                }
                            }
                            else -> {
                                if (albums.isEmpty() && error == null) emptyItem()
                                items(albums, key = { it.id + it.name }) { a ->
                                    AlbumRow(a) { if (a.id.isNotEmpty()) nav.navigate(Routes.album(a.id)) }
                                }
                            }
                        }
                        allSources -> Source.online.forEach { s ->
                            val list = songsBySource[s] ?: emptyList()
                            item(key = "hdr_${s.id}") {
                                SourceGroupHeader(
                                    source = s,
                                    count = list.size,
                                    error = sourceErrors[s],
                                    loading = songRefresh.initialLoading &&
                                        songsBySource[s] == null &&
                                        sourceErrors[s] == null,
                                    onClick = { focus(s) },
                                )
                            }
                            itemsIndexed(list.take(GROUP_PREVIEW), key = { i, song -> "$i:${song.key}" }) { i, song ->
                                SongRow(
                                    song = song,
                                    position = i,
                                    showCover = true,
                                    count = minOf(list.size, GROUP_PREVIEW),
                                    onClick = {
                                        scope.launch {
                                            PlayerController.playQueue(context, list, i)
                                        }
                                    },
                                    playing = playState.current?.key == song.key,
                                )
                            }
                            if (list.size > GROUP_PREVIEW) {
                                item(key = "more_${s.id}") {
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clickable { focus(s) }
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                    ) {
                                        Text(
                                            stringResource(R.string.srch_view_all, list.size),
                                            color = MaterialTheme.colorScheme.primary,
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                            }
                        }
                        else -> {
                            val songs = songsBySource[source] ?: emptyList()
                            val sourceError = sourceErrors[source]
                            sourceError?.let { msg ->
                                item { Text(msg, Modifier.padding(24.dp), color = MaterialTheme.colorScheme.error) }
                            }
                            if (songs.isEmpty() && sourceError == null) emptyItem()
                            itemsIndexed(songs, key = { i, s -> "$i:${s.key}" }) { i, song ->
                                SongRow(
                                    song = song,
                                    position = i,
                                    showCover = true,
                                    count = songs.size,
                                    onClick = {
                                        scope.launch {
                                            PlayerController.playQueue(context, songs, i)
                                        }
                                    },
                                    playing = playState.current?.key == song.key,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    if (movingSearchArtwork()) return
    if (standalone) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .safeDrawingPadding()
                .imePadding(),
        ) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                inputField()
            }
            // results() emits the source strip and the result list; keep them in a
            // Column. A Box would overlay the history header and the source chips.
            Column(Modifier.fillMaxWidth().weight(1f).padding(bottom = 150.dp)) {
                results()
            }
        }
    } else if (AppTheme.miuix) {
        Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            val view = LocalView.current
            val light = !AppTheme.isDark()
            SideEffect {
                val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = light
                    isAppearanceLightNavigationBars = light
                }
            }
            MiSearchBar(
                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().imePadding(),
                expanded = true,
                onExpandedChange = { if (!it) close() },
                inputField = {
                    MiInputField(
                        query = query,
                        label = stringResource(R.string.app_search_hint),
                        onQueryChange = {
                            field.setTextAndPlaceCursorAtEnd(it)
                            if (it.isEmpty()) submitted = ""
                        },
                        onSearch = ::submit,
                        expanded = true,
                        onExpandedChange = { if (!it) close() },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        leadingIcon = {
                            IconButton(onClick = close) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.srch_back))
                            }
                        },
                    )
                },
                outsideEndAction = {
                    IconButton(onClick = { submit(query) }, enabled = query.isNotBlank()) {
                        Icon(Icons.Filled.Search, stringResource(R.string.srch_action))
                    }
                },
            ) { Column(Modifier.fillMaxSize()) { results() } }
        }
    } else if (LocalWideLayout.current) {
        ExpandedDockedSearchBarWithGap(state, inputField) { Column { results() } }
    } else {
        ExpandedFullScreenContainedSearchBar(state, inputField) {
            Column(
                Modifier
                    .fillMaxSize()
                    .imePadding(),
            ) { results() }
        }
    }
}

/** 「全部源」聚合视图里每个数据源的分组标题：源名 + 结果数（或错误原因），点击进入该源完整列表。 */
@Composable
private fun SourceGroupHeader(
    source: Source,
    count: Int,
    error: String?,
    loading: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            source.labelText(),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(8.dp))
        if (loading) {
            // 还没回来：给个小转圈而不是「0 首」。到达即渲染之后，
            // 慢源会先以空列表出现，显示 0 会被误读成「这个源搜不到」
            InlineLoader(
                modifier = Modifier.size(14.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                text = error ?: stringResource(R.string.srch_count_unit, count),
                style = MaterialTheme.typography.bodySmall,
                color = if (error != null) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CustomSourceGroupHeader(
    count: Int,
    error: String?,
    loading: Boolean,
    sourceNames: String,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.srch_custom_sources),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(8.dp))
            if (loading) {
                InlineLoader(
                    modifier = Modifier.size(14.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = error ?: stringResource(R.string.srch_count_unit, count),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (error != null) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (sourceNames.isNotBlank()) {
            Text(
                stringResource(R.string.srch_custom_detected, sourceNames),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.emptyItem() {
    item {
        Text(
            stringResource(R.string.srch_empty),
            Modifier.padding(24.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * 搜索历史里的一条：点一下直接搜，**长按删掉这一条**。
 *
 * 没用 SuggestionChip 是因为它只认 onClick，塞不进长按删除；
 * 自己画一个圆角描边胶囊，和 SuggestionChip 长得差不多。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HistoryChip(text: String, onClick: () -> Unit, onRemove: () -> Unit) {
    val shape = RoundedCornerShape(50)
    val miuix = AppTheme.miuix
    Box(
        Modifier
            .clip(shape)
            .then(
                if (miuix) {
                    Modifier.background(MiuixTheme.colorScheme.secondaryContainer)
                } else {
                    Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                },
            )
            .combinedClickable(onClick = onClick, onLongClick = onRemove)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (miuix) MiuixTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PlaylistRow(p: Playlist, onClick: () -> Unit) {
    val link = artworkLink(p, p.cover, onClick)
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = link.onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = p.cover,
            onSuccess = { link.onLoad(it.painter) },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(56.dp)
                .then(link.modifier)
                .clip(RoundedCornerShape(10.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(p.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            Text(
                buildString {
                    if (p.author.isNotEmpty()) append(p.author)
                    if (p.songCount > 0) {
                        append(" · ")
                        append(stringResource(R.string.srch_count_unit, p.songCount))
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ArtistRow(a: Artist, onClick: () -> Unit) {
    val link = artworkLink(a, a.avatar, onClick)
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = link.onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = a.avatar,
            onSuccess = { link.onLoad(it.painter) },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(56.dp)
                .then(link.modifier)
                .clip(RoundedCornerShape(50)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(a.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            Text(
                stringResource(R.string.srch_artist_meta, a.songCount, a.albumCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AlbumRow(a: Album, onClick: () -> Unit) {
    val link = artworkLink(a, a.cover, onClick)
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = link.onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = a.cover,
            onSuccess = { link.onLoad(it.painter) },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(56.dp)
                .then(link.modifier)
                .clip(RoundedCornerShape(10.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(a.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            Text(
                buildString {
                    if (a.artist.isNotEmpty()) append(a.artist)
                    if (a.publishDate.isNotEmpty()) append(" · ${a.publishDate}")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
