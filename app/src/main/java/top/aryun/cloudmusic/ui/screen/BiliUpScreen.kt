@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package top.aryun.cloudmusic.ui.screen

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import top.aryun.cloudmusic.ui.widgets.AlertDialog
import top.aryun.cloudmusic.ui.widgets.Button
import androidx.compose.material3.ButtonDefaults
import top.aryun.cloudmusic.ui.widgets.Card
import androidx.compose.material3.CardDefaults
import top.aryun.cloudmusic.ui.widgets.DropdownMenu
import top.aryun.cloudmusic.ui.widgets.DropdownMenuItem
import top.aryun.cloudmusic.ui.widgets.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import top.aryun.cloudmusic.ui.widgets.OutlinedTextField
import top.aryun.cloudmusic.ui.widgets.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import top.aryun.cloudmusic.ui.widgets.TextButton
import androidx.compose.material3.VerticalDivider
import top.aryun.cloudmusic.ui.components.ExpressiveRefreshBox
import top.aryun.cloudmusic.ui.components.ChoiceStrip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.model.Song
import top.aryun.cloudmusic.core.net.BiliApi
import top.aryun.cloudmusic.core.net.BiliDynamicItem
import top.aryun.cloudmusic.core.net.BiliFavFolder
import top.aryun.cloudmusic.core.net.BiliFavItem
import top.aryun.cloudmusic.core.net.BiliLiveBrief
import top.aryun.cloudmusic.core.net.BiliSpaceSearchSession
import top.aryun.cloudmusic.core.net.BiliSpaceInfo
import top.aryun.cloudmusic.core.net.BiliSpaceBangumiItem
import top.aryun.cloudmusic.core.net.BiliSpaceTabItem
import top.aryun.cloudmusic.core.net.BiliUpCollection
import top.aryun.cloudmusic.core.net.BiliUpPage
import top.aryun.cloudmusic.player.PlayerController
import top.aryun.cloudmusic.ui.Routes
import top.aryun.cloudmusic.ui.components.BiliDynamicCard
import top.aryun.cloudmusic.ui.components.InlineLoader
import top.aryun.cloudmusic.ui.components.LiveRoomEntryDialog
import top.aryun.cloudmusic.ui.components.PageLoader
import top.aryun.cloudmusic.ui.components.copyTextToClipboard
import top.aryun.cloudmusic.ui.components.formatCount
import top.aryun.cloudmusic.ui.components.formatDuration
import top.aryun.cloudmusic.ui.theme.AppTheme
import top.aryun.cloudmusic.util.NPLogger
import kotlin.math.roundToInt

private data class UpTabSpec(
    val param: String,
    val title: String,
)

private class SpaceVideoListState {
    var items by mutableStateOf<List<BiliFavItem>>(emptyList())
    var cursor by mutableStateOf("")
    var nextOffset by mutableIntStateOf(0)
    var page by mutableIntStateOf(1)
    var hasMore by mutableStateOf(true)
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var loaded by mutableStateOf(false)
    var order by mutableStateOf("pubdate")
    var totalCount by mutableIntStateOf(0)
}

private val BiliPink = Color(0xFFFB7299)
private val LevelColors = listOf(
    Color(0xFFB8C0C8),
    Color(0xFFC0C8D0),
    Color(0xFF5BC69A),
    Color(0xFF64C8F2),
    Color(0xFFFF9D5C),
    Color(0xFFFF6B6B),
    Color(0xFFE84A5F),
)

private fun BiliFavItem.asSong(): Song =
    BiliApi.upSongs(BiliUpPage(listOf(this), hasMore = false)).first()

private fun List<BiliFavItem>.asSongs(): List<Song> =
    BiliApi.upSongs(BiliUpPage(this, hasMore = false))

private fun parseColorOrDefault(raw: String, fallback: Color): Color =
    runCatching { Color(android.graphics.Color.parseColor(raw)) }.getOrDefault(fallback)

private fun String.compactCount(): String = formatCount(this.toLongOrNull() ?: 0L).replace(" ", "")

@Composable
fun BiliUpScreen(nav: NavController, mid: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val statusBarPx = WindowInsets.statusBars.getTop(density)
    val statusBarDp = with(density) { statusBarPx.toDp() }
    val collapsedHeaderPx = statusBarPx + with(density) { 56.dp.roundToPx() }

    val uid = mid.toLongOrNull() ?: 0L
    val isSelf = BiliApi.isLoggedIn && uid > 0L && uid == BiliApi.userId

    var space by remember { mutableStateOf<BiliSpaceInfo?>(null) }
    var pageLoading by remember { mutableStateOf(true) }
    var pageError by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var liveBrief by remember { mutableStateOf<BiliLiveBrief?>(null) }
    var liveRoomId by remember { mutableStateOf<Long?>(null) }
    var relation by remember { mutableIntStateOf(0) }
    var followBusy by remember { mutableStateOf(false) }
    var previewAvatar by remember { mutableStateOf(false) }

    var userTouchedTab by rememberSaveable { mutableStateOf(false) }
    var activeTabParam by rememberSaveable { mutableStateOf("home") }
    var subTabIndex by rememberSaveable { mutableIntStateOf(0) }

    val videoState = remember { SpaceVideoListState() }
    val chargingState = remember { SpaceVideoListState() }

    var dynamics by remember { mutableStateOf<List<BiliDynamicItem>>(emptyList()) }
    var dynOffset by remember { mutableStateOf("") }
    var dynHasMore by remember { mutableStateOf(true) }
    var dynLoading by remember { mutableStateOf(false) }
    var dynError by remember { mutableStateOf<String?>(null) }
    var dynLoaded by remember { mutableStateOf(false) }

    var collections by remember { mutableStateOf<List<BiliUpCollection>>(emptyList()) }
    var collectionsLoading by remember { mutableStateOf(false) }
    var collectionsError by remember { mutableStateOf<String?>(null) }
    var collectionLoaded by remember { mutableStateOf(false) }

    var selectedCollection by remember { mutableStateOf<BiliUpCollection?>(null) }
    var collectionSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var collectionHasMore by remember { mutableStateOf(false) }
    var collectionPage by remember { mutableIntStateOf(1) }
    var collectionLoading by remember { mutableStateOf(false) }

    var bangumiList by remember { mutableStateOf<List<BiliSpaceBangumiItem>>(emptyList()) }
    var bangumiPage by remember { mutableIntStateOf(1) }
    var bangumiHasMore by remember { mutableStateOf(false) }
    var bangumiLoading by remember { mutableStateOf(false) }
    var bangumiError by remember { mutableStateOf<String?>(null) }
    var bangumiLoaded by remember { mutableStateOf(false) }

    var favFolders by remember { mutableStateOf<List<BiliFavFolder>>(emptyList()) }
    var favLoading by remember { mutableStateOf(false) }
    var favError by remember { mutableStateOf<String?>(null) }
    var favLoaded by remember { mutableStateOf(false) }

    var selectedFolder by remember { mutableStateOf<BiliFavFolder?>(null) }
    var folderSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var folderHasMore by remember { mutableStateOf(false) }
    var folderPage by remember { mutableIntStateOf(1) }
    var folderLoading by remember { mutableStateOf(false) }

    var searchMode by remember { mutableStateOf(false) }
    var searchInput by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var searchItems by remember { mutableStateOf<List<BiliFavItem>>(emptyList()) }
    var searchSession by remember { mutableStateOf<BiliSpaceSearchSession?>(null) }
    var searchScanned by remember { mutableIntStateOf(0) }
    var searchHasMore by remember { mutableStateOf(false) }
    var searchLoading by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }

    var headerNaturalPx by remember { mutableIntStateOf(0) }
    var collapsePx by remember { mutableFloatStateOf(0f) }

    val upTabs by remember {
        derivedStateOf {
            val supported = setOf("home", "dynamic", "contribute", "favorite", "bangumi")
            val fromApi = space?.tabs.orEmpty()
                .filter { it.param in supported }
                .map {
                    UpTabSpec(
                        param = it.param,
                        title = it.title.ifBlank {
                            when (it.param) {
                                "home" -> context.getString(R.string.bili_up_tab_home)
                                "dynamic" -> context.getString(R.string.bili_up_tab_feed)
                                "contribute" -> context.getString(R.string.bili_up_tab_videos)
                                "bangumi" -> "追番"
                                else -> "收藏"
                            }
                        },
                    )
                }
            if (fromApi.isNotEmpty()) {
                fromApi
            } else {
                listOf(
                    UpTabSpec("home", context.getString(R.string.bili_up_tab_home)),
                    UpTabSpec("dynamic", context.getString(R.string.bili_up_tab_feed)),
                    UpTabSpec("contribute", context.getString(R.string.bili_up_tab_videos)),
                    UpTabSpec("favorite", "收藏"),
                )
            }
        }
    }

    val subTabs = remember(space, collections, context) {
        val list = mutableListOf<BiliSpaceTabItem>()
        val rawItems = space?.tabs?.firstOrNull { it.param == "contribute" }?.items.orEmpty()
        val videoItem = rawItems.firstOrNull { it.param == "video" }
        list += BiliSpaceTabItem(
            title = videoItem?.title?.ifBlank { context.getString(R.string.mem_video_unit) }
                ?: context.getString(R.string.mem_video_unit),
            param = "video",
        )
        rawItems.firstOrNull { it.param == "charging_video" }?.let {
            list += BiliSpaceTabItem(title = it.title.ifBlank { "充电专属" }, param = "charging_video")
        }
        if (space?.hasSeasonOrSeries == true || collections.isNotEmpty() || rawItems.any { it.param == "season" || it.param == "series" }) {
            list += BiliSpaceTabItem(title = context.getString(R.string.mem_all_seasons), param = "ugcSeason")
        }
        list
    }

    val effectiveSubIndex = subTabIndex.coerceIn(0, (subTabs.size - 1).coerceAtLeast(0))
    val activeSubParam = subTabs.getOrNull(effectiveSubIndex)?.param ?: "video"

    suspend fun loadSpace() {
        val parsedMid = mid.toLongOrNull() ?: 0L
        if (parsedMid <= 0L) {
            pageError = context.getString(R.string.bili_up_load_fail)
            pageLoading = false
            return
        }
        pageLoading = space == null
        runCatching { BiliApi.upSpace(mid) }
            .onSuccess { info ->
                space = info
                name = info.card.name.ifBlank { name }
                relation = info.relation
                pageError = null
            }
            .onFailure { err ->
                NPLogger.w("BiliUpScreen", "space 聚合接口失败，回退卡片接口：${err.message}")
                runCatching { BiliApi.upCard(mid) }
                    .onSuccess { c ->
                        name = c.name.ifBlank { name }
                        pageError = null
                    }
                    .onFailure { fallbackErr ->
                        if (space == null) pageError = fallbackErr.message ?: context.getString(R.string.bili_up_load_fail)
                    }
            }
        pageLoading = false
    }

    suspend fun loadLive() {
        if (uid <= 0L) return
        runCatching { BiliApi.liveBrief(uid) }
            .onSuccess { liveBrief = it }
    }

    suspend fun loadVideos(target: SpaceVideoListState, charging: Boolean, append: Boolean) {
        if (target.loading || (append && !target.hasMore)) return
        target.loading = true
        val result = runCatching {
            if (charging) {
                BiliApi.upChargingVideos(mid, if (append) target.page + 1 else 1, target.order)
            } else {
                BiliApi.upVideos(
                    mid = mid,
                    cursor = if (append) target.cursor else "",
                    order = target.order,
                    next = if (append) target.nextOffset else 0,
                )
            }
        }.getOrNull()
        if (result != null) {
            val merged = if (append) (target.items + result.items).distinctBy { it.bvid } else result.items
            target.items = merged
            target.cursor = result.nextCursor
            target.nextOffset = result.nextOffset
            target.page = if (append) target.page + 1 else 1
            target.hasMore = result.hasMore && result.items.isNotEmpty()
            if (result.totalCount > 0) target.totalCount = result.totalCount
            target.error = null
            target.loaded = true
        } else {
            target.error = context.getString(R.string.bili_up_load_fail)
            if (!append) target.hasMore = false
        }
        target.loading = false
    }

    suspend fun loadDynamics(append: Boolean) {
        if (dynLoading || (append && !dynHasMore)) return
        dynLoading = true
        runCatching { BiliApi.upDynamics(mid, if (append) dynOffset else "") }
            .onSuccess { result ->
                dynamics = if (append) (dynamics + result.items).distinctBy { it.id } else result.items
                dynOffset = result.offset
                dynHasMore = result.hasMore
                dynError = null
                dynLoaded = true
            }
            .onFailure { dynError = it.message ?: context.getString(R.string.bili_up_load_fail) }
        dynLoading = false
    }

    suspend fun loadCollections() {
        if (collectionsLoading) return
        collectionsLoading = true
        runCatching { BiliApi.upContents(mid) }
            .onSuccess {
                collections = it.items
                collectionsError = if (it.items.isEmpty()) context.getString(R.string.bili_up_no_collections) else null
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
                collectionSongs = if (append) (collectionSongs + songs).distinctBy { s -> s.key } else songs
                collectionHasMore = it.hasMore && songs.isNotEmpty()
                collectionPage = page
            }
            .onFailure {
                Toast.makeText(context, it.message ?: context.getString(R.string.bili_up_load_fail), Toast.LENGTH_SHORT).show()
            }
        collectionLoading = false
    }

    suspend fun loadBangumi(append: Boolean) {
        if (bangumiLoading || (append && !bangumiHasMore)) return
        bangumiLoading = true
        val targetPage = if (append) bangumiPage + 1 else 1
        runCatching { BiliApi.upSpaceBangumi(mid, targetPage) }
            .onSuccess { (list, total) ->
                val merged = if (append) (bangumiList + list).distinctBy { it.seasonId } else list
                bangumiList = merged
                bangumiPage = targetPage
                bangumiHasMore = merged.size < total && list.isNotEmpty()
                bangumiError = null
                bangumiLoaded = true
            }
            .onFailure { bangumiError = it.message ?: context.getString(R.string.bili_up_load_fail) }
        bangumiLoading = false
    }

    suspend fun loadFavFolders() {
        if (favLoading || uid <= 0L) return
        favLoading = true
        runCatching { BiliApi.userCreatedFolders(uid) }
            .onSuccess {
                favFolders = it
                favError = if (it.isEmpty()) "TA暂无公开收藏夹" else null
                favLoaded = true
            }
            .onFailure { favError = it.message ?: context.getString(R.string.bili_up_load_fail) }
        favLoading = false
    }

    suspend fun loadFolderPage(folder: BiliFavFolder, page: Int, append: Boolean) {
        if (folderLoading) return
        folderLoading = true
        runCatching { BiliApi.folderTracks(folder.mediaId.toString(), page) }
            .onSuccess { paged ->
                folderSongs = if (append) (folderSongs + paged.items).distinctBy { it.key } else paged.items
                folderHasMore = paged.hasMore && paged.items.isNotEmpty()
                folderPage = page
            }
            .onFailure {
                Toast.makeText(context, it.message ?: context.getString(R.string.bili_up_load_fail), Toast.LENGTH_SHORT).show()
            }
        folderLoading = false
    }

    suspend fun loadMoreSearchMatches() {
        if (searchLoading) return
        val s = searchSession ?: return
        searchLoading = true
        runCatching { s.nextMatches() }
            .onSuccess { batch ->
                searchItems = (searchItems + batch).distinctBy { it.bvid }
                searchHasMore = !s.exhausted
                searchScanned = s.scannedCount
                searchError = null
            }
            .onFailure { searchError = it.message }
        searchLoading = false
    }

    LaunchedEffect(searchLoading) {
        while (searchLoading) {
            searchScanned = searchSession?.scannedCount ?: 0
            kotlinx.coroutines.delay(200)
        }
        searchScanned = searchSession?.scannedCount ?: 0
    }

    fun submitSearch() {
        val q = searchInput.trim()
        if (q.isEmpty()) return
        searchQuery = q
        searchItems = emptyList()
        val session = BiliApi.createSpaceSearchSession(mid, q)
        searchSession = session
        searchScanned = 0
        searchHasMore = true
        scope.launch { loadMoreSearchMatches() }
    }

    fun toggleFollow() {
        if (!BiliApi.isLoggedIn) {
            Toast.makeText(context, R.string.bili_up_login_needed, Toast.LENGTH_SHORT).show()
            return
        }
        if (uid <= 0L || followBusy) return
        val target = !(relation == 1 || relation == 2 || relation == 4 || relation == 6 || relation == -10)
        followBusy = true
        scope.launch {
            runCatching { BiliApi.liveRelationModify(uid, target) }
                .onSuccess { nowFollowed -> relation = if (nowFollowed) 2 else 0 }
                .onFailure {
                    Toast.makeText(context, it.message ?: context.getString(R.string.bili_up_follow_fail), Toast.LENGTH_SHORT).show()
                }
            followBusy = false
        }
    }

    var pendingItem by remember { mutableStateOf<BiliFavItem?>(null) }
    var pendingSongList by remember { mutableStateOf<List<Song>>(emptyList()) }
    var copyItem by remember { mutableStateOf<BiliFavItem?>(null) }

    fun openVideoChooser(item: BiliFavItem, sourceItems: List<BiliFavItem>) {
        pendingItem = item
        pendingSongList = sourceItems.asSongs()
    }

    LaunchedEffect(mid) {
        loadSpace()
        launch { loadLive() }
    }

    LaunchedEffect(space?.defaultTab, upTabs) {
        if (!userTouchedTab && space != null) {
            val mapped = when (space?.defaultTab.orEmpty()) {
                "video", "contribute" -> "contribute"
                "dynamic" -> "dynamic"
                "favorite" -> "favorite"
                else -> "home"
            }
            if (upTabs.any { it.param == mapped }) activeTabParam = mapped
            if (upTabs.none { it.param == activeTabParam }) activeTabParam = upTabs.first().param
        }
    }

    LaunchedEffect(activeTabParam, activeSubParam) {
        when (activeTabParam) {
            "contribute" -> {
                when (activeSubParam) {
                    "video" -> if (!videoState.loaded) loadVideos(videoState, charging = false, append = false)
                    "charging_video" -> if (!chargingState.loaded) loadVideos(chargingState, charging = true, append = false)
                    "ugcSeason" -> if (!collectionLoaded) loadCollections()
                }
            }
            "dynamic" -> if (!dynLoaded) loadDynamics(append = false)
            "favorite" -> if (!favLoaded) loadFavFolders()
            "bangumi" -> if (!bangumiLoaded) loadBangumi(append = false)
        }
    }

    BackHandler(enabled = searchMode || selectedCollection != null || selectedFolder != null) {
        when {
            searchMode -> searchMode = false
            selectedCollection != null -> selectedCollection = null
            else -> selectedFolder = null
        }
    }

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (headerNaturalPx <= collapsedHeaderPx) return Offset.Zero
                val maxCollapse = (headerNaturalPx - collapsedHeaderPx).coerceAtLeast(1).toFloat()
                if (collapsePx > 0f || available.y < 0f) {
                    val prev = collapsePx
                    collapsePx = (collapsePx - available.y).coerceIn(0f, maxCollapse)
                    return Offset(0f, -(collapsePx - prev))
                }
                return Offset.Zero
            }
        }
    }

    val activeTabIndex = upTabs.indexOfFirst { it.param == activeTabParam }.coerceAtLeast(0)
    val maxCollapsePx = (headerNaturalPx - collapsedHeaderPx).coerceAtLeast(1)
    val topBarFraction = if (headerNaturalPx > collapsedHeaderPx) {
        (collapsePx / maxCollapsePx).coerceIn(0f, 1f)
    } else {
        1f
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Box(Modifier.fillMaxSize()) {
            when {
                pageLoading && space == null && name.isBlank() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    PageLoader()
                }

                pageError != null && space == null && name.isBlank() -> Column(
                    Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(pageError.orEmpty(), color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = { scope.launch { loadSpace(); loadLive() } }) {
                        Text(stringResource(R.string.bili_retry))
                    }
                }

                searchMode -> SpaceSearchView(
                    query = searchInput,
                    submittedQuery = searchQuery,
                    onQueryChange = { searchInput = it },
                    onSubmit = { submitSearch() },
                    onBack = {
                        if (searchQuery.isNotBlank()) {
                            searchQuery = ""
                            searchInput = ""
                            searchItems = emptyList()
                        } else {
                            searchMode = false
                        }
                    },
                    items = searchItems,
                    scannedCount = searchScanned,
                    loading = searchLoading,
                    error = searchError,
                    hasMore = searchHasMore,
                    onLoadMore = { scope.launch { loadMoreSearchMatches() } },
                    onItemClick = { item -> openVideoChooser(item, searchItems) },
                    onItemLongClick = { item -> copyItem = item },
                )

                else -> Column(
                    Modifier
                        .fillMaxSize()
                        .nestedScroll(nestedScrollConnection),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clipToBounds()
                            .layout { measurable, constraints ->
                                val natural = if (headerNaturalPx > 0) headerNaturalPx else collapsedHeaderPx + 900
                                val maxCollapse = (natural - collapsedHeaderPx).coerceAtLeast(1)
                                val effectiveCollapse = collapsePx.coerceIn(0f, maxCollapse.toFloat())
                                val h = (natural - effectiveCollapse).roundToInt().coerceIn(collapsedHeaderPx, natural)
                                val placeable = measurable.measure(
                                    constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity),
                                )
                                layout(constraints.maxWidth, h) {
                                    placeable.placeRelative(0, h - placeable.height)
                                }
                            },
                    ) {
                        UserInfoHeader(
                            space = space,
                            name = name,
                            uid = uid,
                            isSelf = isSelf,
                            relation = relation,
                            followBusy = followBusy,
                            liveBrief = liveBrief,
                            statusBarDp = statusBarDp,
                            onSizeChanged = { h -> if (headerNaturalPx != h) headerNaturalPx = h },
                            onAvatarClick = { previewAvatar = true },
                            onFollowClick = { toggleFollow() },
                            onMessageClick = {
                                if (!BiliApi.isLoggedIn) {
                                    Toast.makeText(context, R.string.bili_up_login_needed, Toast.LENGTH_SHORT).show()
                                } else if (uid > 0L) {
                                    openBiliMessagePage(context, uid)
                                }
                            },
                            onEditProfileClick = {
                                if (uid > 0L) openBiliLink(context, "https://account.bilibili.com/account/space")
                            },
                            onOpenFollowing = { if (uid > 0L) nav.navigate(Routes.biliRelation(uid, followers = false)) },
                            onOpenFollowers = { if (uid > 0L) nav.navigate(Routes.biliRelation(uid, followers = true)) },
                            onOpenCharging = { if (uid > 0L) openBiliChargingPage(context, uid) },
                            onOpenLive = { roomId -> liveRoomId = roomId },
                            onOpenUrl = { url -> openBiliLink(context, url) },
                        )
                    }

                    if (upTabs.size > 1) {
                        UpPrimaryTabBar(
                            tabs = upTabs,
                            selectedIndex = activeTabIndex,
                            onSelect = { index ->
                                userTouchedTab = true
                                activeTabParam = upTabs[index].param
                                selectedCollection = null
                                selectedFolder = null
                                collapsePx = 0f
                            },
                        )
                    }

                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        when (activeTabParam) {
                            "home" -> HomeTabContent(
                                space = space,
                                liveBrief = liveBrief,
                                refreshing = pageLoading && space != null,
                                onRefresh = { scope.launch { loadSpace(); loadLive() } },
                                onMoreParam = { param ->
                                    userTouchedTab = true
                                    if (upTabs.any { it.param == param }) {
                                        activeTabParam = param
                                        if (param == "contribute") subTabIndex = 0
                                    }
                                    collapsePx = 0f
                                },
                                onItemClick = { item, list -> openVideoChooser(item, list) },
                                onItemLongClick = { copyItem = it },
                                onFolderClick = { folder ->
                                    userTouchedTab = true
                                    activeTabParam = "favorite"
                                    selectedFolder = folder
                                    folderSongs = emptyList()
                                    scope.launch { loadFolderPage(folder, 1, append = false) }
                                },
                                onLiveClick = { id -> liveRoomId = id },
                            )

                            "dynamic" -> DynamicTabContent(
                                nav = nav,
                                dynamics = dynamics,
                                loading = dynLoading,
                                loaded = dynLoaded,
                                error = dynError,
                                hasMore = dynHasMore,
                                onRefresh = { scope.launch { loadDynamics(append = false) } },
                                onLoadMore = { scope.launch { loadDynamics(append = true) } },
                            )

                            "contribute" -> Column(Modifier.fillMaxSize()) {
                                if (subTabs.size > 1) {
                                    ContributeCapsuleTabs(
                                        items = subTabs,
                                        selectedIndex = effectiveSubIndex,
                                        onSelect = { subTabIndex = it },
                                    )
                                }
                                Box(Modifier.weight(1f).fillMaxWidth()) {
                                    if (activeSubParam == "ugcSeason") {
                                        CollectionTabPane(
                                            items = collections,
                                            loading = collectionsLoading,
                                            error = collectionsError,
                                            onRetry = { scope.launch { loadCollections() } },
                                            onOpen = { c ->
                                                selectedCollection = c
                                                collectionSongs = emptyList()
                                                scope.launch { loadCollectionPage(c, 1, append = false) }
                                            },
                                        )
                                    } else {
                                        val targetState = if (activeSubParam == "charging_video") chargingState else videoState
                                        val chargingFlag = activeSubParam == "charging_video"
                                        VideoListPane(
                                            state = targetState,
                                            onRefresh = { scope.launch { loadVideos(targetState, chargingFlag, append = false) } },
                                            onToggleOrder = {
                                                targetState.order = if (targetState.order == "pubdate") "click" else "pubdate"
                                                scope.launch { loadVideos(targetState, chargingFlag, append = false) }
                                            },
                                            onLoadMore = { scope.launch { loadVideos(targetState, chargingFlag, append = true) } },
                                            onPlayAll = {
                                                val songs = targetState.items.asSongs()
                                                if (songs.isNotEmpty()) scope.launch { PlayerController.playQueue(context, songs, 0) }
                                            },
                                            onItemClick = { item -> openVideoChooser(item, targetState.items) },
                                            onItemLongClick = { item -> copyItem = item },
                                        )
                                    }
                                }
                            }

                            "favorite" -> FavTabContent(
                                folders = favFolders,
                                loading = favLoading,
                                error = favError,
                                selectedFolder = selectedFolder,
                                folderSongs = folderSongs,
                                folderLoading = folderLoading,
                                folderHasMore = folderHasMore,
                                onRefresh = { scope.launch { loadFavFolders() } },
                                onOpenFolder = { folder ->
                                    selectedFolder = folder
                                    folderSongs = emptyList()
                                    scope.launch { loadFolderPage(folder, 1, append = false) }
                                },
                                onCloseFolder = { selectedFolder = null },
                                onLoadMoreFolder = {
                                    selectedFolder?.let { f -> scope.launch { loadFolderPage(f, folderPage + 1, append = true) } }
                                },
                                onSongClick = { index ->
                                    if (folderSongs.isNotEmpty()) {
                                        scope.launch { PlayerController.playQueue(context, folderSongs, index) }
                                    }
                                },
                            )

                            "bangumi" -> BangumiTabContent(
                                items = bangumiList,
                                loading = bangumiLoading,
                                loaded = bangumiLoaded,
                                error = bangumiError,
                                hasMore = bangumiHasMore,
                                onRefresh = { scope.launch { loadBangumi(append = false) } },
                                onLoadMore = { scope.launch { loadBangumi(append = true) } },
                                onOpen = { item ->
                                    if (item.seasonId > 0L) {
                                        openBiliLink(context, "https://www.bilibili.com/bangumi/play/ss${item.seasonId}")
                                    }
                                },
                            )
                        }

                        selectedCollection?.let { col ->
                            SubListOverlay(
                                title = col.title,
                                onBack = { selectedCollection = null },
                            ) {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(top = 4.dp, bottom = 150.dp),
                                ) {
                                    itemsIndexed(collectionSongs, key = { _, s -> s.key }) { index, song ->
                    HVideoItemCard(
                        cover = song.cover,
                        title = song.name,
                        durationSec = (song.durationMs / 1000L).toInt(),
                        timeText = song.artist.ifBlank { col.title },
                        playCount = -1L,
                        danmakuCount = -1L,
                        badgeText = "",
                        onClick = {
                            scope.launch { PlayerController.playQueue(context, collectionSongs, index) }
                        },
                    )
                                    }
                                    if (collectionLoading && collectionSongs.isEmpty()) {
                                        item { CenterLoading() }
                                    }
                                    if (collectionHasMore && !collectionLoading && collectionSongs.isNotEmpty()) {
                                        item {
                                            Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                                TextButton(onClick = { scope.launch { loadCollectionPage(col, collectionPage + 1, append = true) } }) {
                                                    Text(stringResource(R.string.bili_up_load_more))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!searchMode) {
                SpaceTopBarOverlay(
                    fraction = topBarFraction,
                    name = if (space?.card?.name?.isNotBlank() == true) space?.card?.name.orEmpty() else name,
                    uid = uid,
                    onBack = {
                        when {
                            selectedCollection != null -> selectedCollection = null
                            selectedFolder != null && activeTabParam == "favorite" -> selectedFolder = null
                            else -> nav.popBackStack()
                        }
                    },
                    onSearch = {
                        searchMode = true
                        searchQuery = ""
                        searchInput = ""
                        searchItems = emptyList()
                    },
                    onRefresh = {
                        scope.launch {
                            loadSpace()
                            loadLive()
                            when (activeTabParam) {
                                "contribute" -> when (activeSubParam) {
                                    "video" -> loadVideos(videoState, false, false)
                                    "charging_video" -> loadVideos(chargingState, true, false)
                                    else -> loadCollections()
                                }
                                "dynamic" -> loadDynamics(false)
                                "bangumi" -> loadBangumi(false)
                                "favorite" -> loadFavFolders()
                            }
                        }
                    },
                    onOpenInBili = { if (uid > 0L) openBilibiliSpace(context, uid) },
                )
            }
        }
    }

    LiveRoomEntryDialog(roomId = liveRoomId, nav = nav, onDismiss = { liveRoomId = null })

    pendingItem?.let { target ->
        val songs = pendingSongList
        PlayChooserDialog(
            title = target.title,
            onDismiss = { pendingItem = null },
            onBiliApp = {
                pendingItem = null
                openBilibiliVideo(context, target.bvid)
            },
            onListen = {
                pendingItem = null
                val queue = songs.ifEmpty { listOf(target.asSong()) }
                val idx = queue.indexOfFirst { it.id == target.bvid }.coerceAtLeast(0)
                scope.launch { PlayerController.playQueue(context, queue, idx) }
            },
            onPlayUpload = {
                pendingItem = null
                nav.navigate(Routes.biliVideo(target.bvid, "", target.title))
            },
        )
    }

    copyItem?.let { target ->
        AlertDialog(
            onDismissRequest = { copyItem = null },
            title = { Text(stringResource(R.string.bili_up_copy_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(target.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilledTonalButton(
                            onClick = {
                                if (target.id > 0L) {
                                    copyTextToClipboard(context, "av${target.id}")
                                    Toast.makeText(context, context.getString(R.string.bili_copied), Toast.LENGTH_SHORT).show()
                                    copyItem = null
                                } else {
                                    Toast.makeText(context, context.getString(R.string.bili_copy_failed), Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text(stringResource(R.string.bili_copy_av)) }
                        FilledTonalButton(
                            onClick = {
                                if (target.bvid.isNotBlank()) {
                                    copyTextToClipboard(context, target.bvid)
                                    Toast.makeText(context, context.getString(R.string.bili_copied), Toast.LENGTH_SHORT).show()
                                    copyItem = null
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text(stringResource(R.string.bili_up_copy_bv)) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { copyItem = null }) { Text(stringResource(R.string.pl_cancel)) }
            },
        )
    }

    if (previewAvatar && !space?.card?.face.isNullOrBlank()) {
        val avatar = @Composable {
            AsyncImage(
                model = space?.card?.face,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { previewAvatar = false },
            )
        }
        if (AppTheme.miuix) top.aryun.cloudmusic.ui.widgets.MiuixDialog({ previewAvatar = false }, avatar)
        else Dialog(onDismissRequest = { previewAvatar = false }, content = avatar)
    }
}

@Composable
private fun SpaceTopBarOverlay(
    fraction: Float,
    name: String,
    uid: Long,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onRefresh: () -> Unit,
    onOpenInBili: () -> Unit,
) {
    val context = LocalContext.current
    val surfaceColor = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    val solid = fraction > 0.6f
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(surfaceColor.copy(alpha = (fraction * 2.5f).coerceIn(0f, 1f)))
            .statusBarsPadding()
            .height(56.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = Color.Black.copy(alpha = 0.25f * (1f - fraction)),
                contentColor = if (solid) onSurface else Color.White,
            ),
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.bili_back))
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = name,
            modifier = Modifier.weight(1f).graphicsLayer { alpha = fraction },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        IconButton(
            onClick = onSearch,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = Color.Black.copy(alpha = 0.2f * (1f - fraction)),
                contentColor = if (solid) onSurface else Color.White,
            ),
        ) {
            Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.srch_action))
        }
        Box {
            IconButton(
                onClick = { menuOpen = true },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = Color.Black.copy(alpha = 0.2f * (1f - fraction)),
                    contentColor = if (solid) onSurface else Color.White,
                ),
            ) {
                Icon(Icons.Outlined.MoreVert, contentDescription = null)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.bili_retry)) },
                    leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(19.dp)) },
                    onClick = {
                        menuOpen = false
                        onRefresh()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.mem_share_up)) },
                    leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(19.dp)) },
                    onClick = {
                        menuOpen = false
                        runCatching {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "https://space.bilibili.com/$uid")
                            }
                            context.startActivity(Intent.createChooser(send, null))
                        }
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.mem_copy_link)) },
                    leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(19.dp)) },
                    onClick = {
                        menuOpen = false
                        copyTextToClipboard(context, "https://space.bilibili.com/$uid")
                        Toast.makeText(context, context.getString(R.string.bili_copied), Toast.LENGTH_SHORT).show()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.bili_up_open_in_bili)) },
                    leadingIcon = { Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(19.dp)) },
                    onClick = {
                        menuOpen = false
                        onOpenInBili()
                    },
                )
            }
        }
    }
}

@Composable
private fun UserInfoHeader(
    space: BiliSpaceInfo?,
    name: String,
    uid: Long,
    isSelf: Boolean,
    relation: Int,
    followBusy: Boolean,
    liveBrief: BiliLiveBrief?,
    statusBarDp: Dp,
    onSizeChanged: (Int) -> Unit,
    onAvatarClick: () -> Unit,
    onFollowClick: () -> Unit,
    onMessageClick: () -> Unit,
    onEditProfileClick: () -> Unit,
    onOpenFollowing: () -> Unit,
    onOpenFollowers: () -> Unit,
    onOpenCharging: () -> Unit,
    onOpenLive: (Long) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val context = LocalContext.current
    val isDark = AppTheme.isDark()
    val card = space?.card
    val outlineColor = MaterialTheme.colorScheme.outline

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .onSizeChanged { onSizeChanged(it.height) },
    ) {
        Column(Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(statusBarDp + 135.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                val headerUrl = if (isDark) {
                    space?.nightTopImage?.ifBlank { space.topImage }.orEmpty()
                } else {
                    space?.topImage.orEmpty()
                }
                if (headerUrl.isNotBlank()) {
                    AsyncImage(
                        model = headerUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(if (isDark) Color(0x8D000000) else Color(0x5DFFFFFF)),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 160.dp, end = 15.dp)
                    .padding(top = 5.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HeaderStatItem(
                        label = stringResource(R.string.mem_stat_follow),
                        value = card?.following ?: 0L,
                        onClick = onOpenFollowing,
                        modifier = Modifier.weight(1f),
                    )
                    VerticalDivider(modifier = Modifier.height(15.dp))
                    HeaderStatItem(
                        label = stringResource(R.string.mem_stat_fans),
                        value = card?.follower ?: 0L,
                        onClick = onOpenFollowers,
                        modifier = Modifier.weight(1f),
                    )
                    VerticalDivider(modifier = Modifier.height(15.dp))
                    HeaderStatItem(
                        label = stringResource(R.string.mem_stat_like),
                        value = card?.likeNum ?: 0L,
                        onClick = null,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(5.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!isSelf) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                                .clickable(onClick = onMessageClick),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Outlined.MailOutline,
                                contentDescription = stringResource(R.string.bili_up_private_message),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    val followedState = relation == 1 || relation == 2 || relation == 4 || relation == 6 || relation == -10
                    Button(
                        onClick = if (isSelf) onEditProfileClick else onFollowClick,
                        enabled = !followBusy,
                        modifier = Modifier.weight(1f).height(36.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = if (followedState && !isSelf) {
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.outline,
                            )
                        } else {
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            )
                        },
                    ) {
                        if (followedState && !isSelf) {
                            Icon(Icons.Filled.Sort, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = when {
                                isSelf -> stringResource(R.string.mem_edit_profile)
                                relation == -1 || relation == 128 -> stringResource(R.string.mem_follow)
                                relation == 1 -> stringResource(R.string.mem_quiet)
                                relation == 2 -> stringResource(R.string.mem_followed)
                                relation == 4 || relation == 6 -> stringResource(R.string.mem_mutual)
                                relation == -10 -> stringResource(R.string.mem_special)
                                else -> stringResource(R.string.mem_follow)
                            },
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 6.dp),
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = name.ifBlank { stringResource(R.string.bili_up_default_name) },
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (space?.vipStatus == 1 && space.vipType == 2) BiliPink else MaterialTheme.colorScheme.onSurface,
                        )
                        LevelBadge(level = card?.level ?: 0)
                        if (space?.vipStatus == 1) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(BiliPink)
                                    .padding(horizontal = 6.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = space.vipLabel.ifBlank { stringResource(R.string.bili_up_vip) },
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                )
                            }
                        }
                        val roomId = space?.live?.takeIf { it.liveStatus == 1 }?.roomId
                            ?: liveBrief?.takeIf { it.liveStatus == 1 }?.roomId
                        if (roomId != null && roomId > 0L) {
                            Surface(
                                onClick = { onOpenLive(roomId) },
                                shape = RoundedCornerShape(50),
                                color = BiliPink,
                            ) {
                                Text(
                                    text = stringResource(R.string.live_on_air),
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }

                    val officialTitle = card?.officialTitle.orEmpty().ifBlank { card?.officialDesc.orEmpty() }
                    if (officialTitle.isNotBlank() || (card?.officialType ?: -1) >= 0) {
                        Box(
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surface),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Bolt,
                                        contentDescription = null,
                                        tint = if (card?.officialType == 0) Color(0xFFF5A623) else Color(0xFF40C4FF),
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                                if (officialTitle.isNotBlank()) {
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = officialTitle,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    val sign = card?.sign.orEmpty().trim().replace(Regex("\\n{2,}"), "\n")
                    if (sign.isNotBlank()) {
                        SelectionContainer {
                            Text(
                                text = sign,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }

                    val chargeCount = space?.card?.chargingCount ?: 0L
                    if (chargeCount > 0L || space?.chargeFaces?.isNotEmpty() == true) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenCharging)
                                .padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OverlapAvatars(faces = space?.chargeFaces.orEmpty())
                            Text(
                                text = "${formatCount(chargeCount).replace(" ", "")}" + stringResource(R.string.mem_charge_desc),
                                fontSize = 13.sp,
                                color = outlineColor,
                            )
                            Spacer(Modifier.weight(1f))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = outlineColor,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    if (!space?.followUpNames.isNullOrEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OverlapAvatars(faces = space?.followUpFaces.orEmpty())
                            Text(
                                text = space?.followUpNames.orEmpty().joinToString("、"),
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${if (space.followUpTotal > 3) "等${space.followUpTotal}人" else ""}" + stringResource(R.string.mem_follow_them_too),
                                fontSize = 13.sp,
                                color = outlineColor,
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = outlineColor,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    FlowRow(
                        modifier = Modifier.padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "UID: $uid",
                            fontSize = 12.sp,
                            color = outlineColor,
                            modifier = Modifier.clickable {
                                copyTextToClipboard(context, uid.toString())
                                Toast.makeText(context, context.getString(R.string.bili_copied), Toast.LENGTH_SHORT).show()
                            },
                        )
                        space?.spaceTags.orEmpty().forEach { tag ->
                            if (tag.title.isNotBlank() && tag.type != "location") {
                                Text(
                                    text = tag.title,
                                    fontSize = 12.sp,
                                    color = if (tag.uri.isNotBlank()) MaterialTheme.colorScheme.secondary else outlineColor,
                                    modifier = if (tag.uri.isNotBlank()) {
                                        Modifier.clickable { onOpenUrl(tag.uri) }
                                    } else {
                                        Modifier
                                    },
                                )
                            }
                        }
                        val loc = card?.ipLocation.orEmpty()
                        if (loc.isNotBlank() && space?.spaceTags.orEmpty().none { it.title.contains(loc) }) {
                            Text(
                                text = loc,
                                fontSize = 12.sp,
                                color = outlineColor,
                            )
                        }
                    }

                    if (space?.silence == 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.errorContainer)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Outlined.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                stringResource(R.string.mem_banned),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontSize = 13.sp,
                            )
                        }
                    }
                }

                if (!space?.prInfoContent.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    val bgColor = parseColorOrDefault(
                        if (isDark) space.prInfoBgNight else space.prInfoBg,
                        MaterialTheme.colorScheme.surfaceContainer,
                    )
                    val textColor = parseColorOrDefault(
                        if (isDark) space.prInfoTextNight else space.prInfoText,
                        MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(bgColor)
                            .clickable(enabled = space.prInfoUrl.isNotBlank()) { onOpenUrl(space.prInfoUrl) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (space.prInfoIcon.isNotBlank()) {
                            AsyncImage(
                                model = space.prInfoIcon,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                        }
                        Text(
                            text = space.prInfoContent,
                            color = textColor,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f),
                        )
                        if (space.prInfoUrl.isNotBlank()) {
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = textColor,
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .offset(x = 20.dp, y = statusBarDp + 115.dp)
                .size(80.dp)
                .clip(CircleShape)
                .clickable(onClick = onAvatarClick),
            contentAlignment = Alignment.Center,
        ) {
            val isLiveOnAir = (space?.live?.liveStatus == 1) || (liveBrief?.liveStatus == 1)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (isLiveOnAir) Modifier.border(2.dp, BiliPink, CircleShape)
                        else Modifier.border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
                    )
                    .padding(3.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = card?.face.orEmpty(),
                    contentDescription = card?.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        if (!space?.pendant.isNullOrBlank()) {
            AsyncImage(
                model = space.pendant,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .offset(x = 6.dp, y = statusBarDp + 101.dp)
                    .size(108.dp),
            )
        }

    }
}

@Composable
private fun LevelBadge(level: Int) {
    if (level <= 0) return
    val lv = level.coerceIn(1, 6)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(LevelColors[lv]),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "LV$lv",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.5.dp),
        )
    }
}

@Composable
private fun OverlapAvatars(faces: List<String>) {
    if (faces.isEmpty()) return
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy((-10).dp)) {
        faces.take(3).forEach { url ->
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(20.dp)
                    .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            )
        }
        Spacer(Modifier.width(10.dp))
    }
}

@Composable
private fun HeaderStatItem(
    label: String,
    value: Long,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .then(if (onClick != null) Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick) else Modifier)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = formatCount(value).replace(" ", ""),
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.outline,
            maxLines = 1,
        )
    }
}

@Composable
private fun UpPrimaryTabBar(
    tabs: List<UpTabSpec>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    if (AppTheme.miuix && tabs.isNotEmpty()) ChoiceStrip(
        tabs.map { it.title }, selectedIndex.coerceIn(tabs.indices), onSelect, Modifier.padding(horizontal = 12.dp),
    ) else TabRow(
        selectedTabIndex = selectedIndex.coerceIn(0, (tabs.size - 1).coerceAtLeast(0)),
        modifier = Modifier.height(45.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.primary,
        divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)) },
    ) {
        tabs.forEachIndexed { index, item ->
            Tab(
                selected = selectedIndex == index,
                onClick = { onSelect(index) },
                selectedContentColor = MaterialTheme.colorScheme.primary,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                text = {
                    Text(
                        item.title,
                        fontSize = 14.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                    )
                },
            )
        }
    }
}

@Composable
private fun ContributeCapsuleTabs(
    items: List<BiliSpaceTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEachIndexed { index, item ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(
                    text = item.title,
                    fontSize = 14.sp,
                    color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun HomeTabContent(
    space: BiliSpaceInfo?,
    liveBrief: BiliLiveBrief?,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onMoreParam: (String) -> Unit,
    onItemClick: (BiliFavItem, List<BiliFavItem>) -> Unit,
    onItemLongClick: (BiliFavItem) -> Unit,
    onFolderClick: (BiliFavFolder) -> Unit,
    onLiveClick: (Long) -> Unit,
) {
    ExpressiveRefreshBox(
        isRefreshing = refreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 170.dp),
        ) {
            val archives = space?.homeArchives.orEmpty()
            if (archives.isNotEmpty()) {
                item(key = "archiveHeader") {
                    SectionHeaderRow(
                        title = stringResource(R.string.bili_up_tab_videos),
                        count = space?.homeArchivesCount ?: archives.size,
                        onMore = { onMoreParam("contribute") },
                    )
                }
                val rows = archives.chunked(2)
                items(rows.size) { rowIndex ->
                    val pair = rows[rowIndex]
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pair.forEach { item ->
                            HomeGridVideoCard(
                                item = item,
                                onClick = { onItemClick(item, archives) },
                                onLongClick = { onItemLongClick(item) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            val favs = space?.homeFavFolders.orEmpty()
            if (favs.isNotEmpty()) {
                item(key = "favHeader") {
                    SectionHeaderRow(
                        title = "收藏",
                        count = favs.size,
                        onMore = { onMoreParam("favorite") },
                    )
                }
                items(favs.take(3), key = { "homeFav_${it.mediaId}" }) { folder ->
                    FavFolderRow(
                        folder = folder,
                        onClick = { onFolderClick(folder) },
                    )
                }
            }

            val liveRoomId = space?.live?.roomId ?: liveBrief?.roomId ?: 0L
            val liveStatus = if (space?.live != null) space.live.liveStatus else (liveBrief?.liveStatus ?: 0)
            val roomStatus = space?.live?.roomStatus ?: 1
            if (liveRoomId > 0L) {
                item(key = "liveEntry") {
                    if (liveStatus == 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable { onLiveClick(liveRoomId) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                Modifier
                                    .width(112.dp)
                                    .height(70.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            ) {
                                AsyncImage(
                                    model = space?.live?.cover.orEmpty(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    space?.live?.title?.ifBlank { stringResource(R.string.live_on_air) }.orEmpty(),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(BiliPink)
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(stringResource(R.string.live_on_air), color = Color.White, fontSize = 10.sp)
                                }
                            }
                        }
                    } else if (roomStatus == 1) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable { onLiveClick(liveRoomId) }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.BarChart,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    stringResource(R.string.mem_not_live_go),
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            if (archives.isEmpty() && favs.isEmpty() && liveRoomId <= 0L) {
                item {
                    if (space == null) {
                        CenterLoading()
                    } else {
                        EmptyTip(stringResource(R.string.bili_up_no_videos))
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    count: Int,
    onMore: (() -> Unit)?,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = title, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.width(6.dp))
            Text(text = count.toString(), fontSize = 13.sp, color = MaterialTheme.colorScheme.outline)
        }
        if (onMore != null) {
            TextButton(
                onClick = onMore,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            ) {
                Text(stringResource(R.string.mem_more), fontSize = 13.sp, color = MaterialTheme.colorScheme.outline)
            }
        }
    }
}

@Composable
private fun HomeGridVideoCard(
    item: BiliFavItem,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            AsyncImage(
                model = item.cover,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (item.durationSec > 0) {
                DurationBadge(
                    text = formatDuration(item.durationSec * 1000L),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 6.dp, bottom = 6.dp),
                )
            }
            if (item.badgeText.isNotBlank()) {
                TopRightBadge(
                    text = item.badgeText,
                    isError = item.badgeText.contains("充电"),
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp),
                )
            }
        }
        Text(
            text = item.title,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 8.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun DurationBadge(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0x99000000))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        Text(text = text, color = Color.White, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun TopRightBadge(text: String, isError: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        Text(
            text = text,
            color = if (isError) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary,
            fontSize = 10.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun HVideoItemCard(
    cover: String,
    title: String,
    durationSec: Int,
    timeText: String,
    playCount: Long,
    danmakuCount: Long,
    badgeText: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .width(160.dp)
                .height(100.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            AsyncImage(
                model = cover,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (durationSec > 0) {
                DurationBadge(
                    text = formatDuration(durationSec * 1000L),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 6.dp, bottom = 6.dp),
                )
            }
            if (badgeText.isNotBlank()) {
                TopRightBadge(
                    text = badgeText,
                    isError = badgeText.contains("充电"),
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f).height(100.dp),
        ) {
            Text(
                text = title,
                fontSize = 14.sp,
                lineHeight = 19.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (timeText.isNotBlank()) {
                Text(
                    text = timeText,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(3.dp))
            if (playCount >= 0L || danmakuCount >= 0L) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (playCount >= 0L) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = formatCount(playCount).replace(" ", ""),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.outline,
                            )
                        }
                    }
                    if (danmakuCount >= 0L) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.ChatBubbleOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = formatCount(danmakuCount).replace(" ", ""),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.outline,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoListPane(
    state: SpaceVideoListState,
    onRefresh: () -> Unit,
    onToggleOrder: () -> Unit,
    onLoadMore: () -> Unit,
    onPlayAll: () -> Unit,
    onItemClick: (BiliFavItem) -> Unit,
    onItemLongClick: (BiliFavItem) -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(listState, state.hasMore, state.loading, state.items.size) {
        if (!state.hasMore || state.loading || state.items.isEmpty()) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { last ->
                if (!state.loading && state.hasMore && last >= listState.layoutInfo.totalItemsCount - 4) {
                    onLoadMore()
                }
            }
    }

    ExpressiveRefreshBox(
        isRefreshing = state.loading && state.loaded && state.items.isNotEmpty(),
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 2.dp, bottom = 170.dp),
        ) {
            item(key = "videoToolbar") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (state.totalCount > 0) {
                        Text(
                            text = stringResource(R.string.mem_video_count, state.totalCount),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (state.items.isNotEmpty()) {
                        TextButton(
                            onClick = onPlayAll,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        ) {
                            Icon(
                                Icons.Outlined.PlayCircleOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                stringResource(R.string.pld_play_all),
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        onClick = onToggleOrder,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) {
                        Icon(
                            Icons.Filled.Sort,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = if (state.order == "pubdate") stringResource(R.string.mem_latest) else stringResource(R.string.mem_most_played),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }

            if (state.items.isEmpty() && state.loading) {
                item(key = "loading") { CenterLoading() }
            } else if (state.items.isEmpty() && state.error != null) {
                item(key = "error") { ErrorTip(state.error.orEmpty(), onRetry = onRefresh) }
            } else if (state.items.isEmpty()) {
                item(key = "empty") { EmptyTip(stringResource(R.string.bili_up_no_videos)) }
            } else {
                itemsIndexed(state.items, key = { index, it -> "${it.bvid}_$index" }) { _, item ->
                    HVideoItemCard(
                        cover = item.cover,
                        title = item.title,
                        durationSec = item.durationSec,
                        timeText = item.publishTimeText,
                        playCount = item.playCount,
                        danmakuCount = item.danmakuCount,
                        badgeText = item.badgeText,
                        onClick = { onItemClick(item) },
                        onLongClick = { onItemLongClick(item) },
                    )
                }
                if (state.loading) {
                    item(key = "loadingMore") { CenterLoading() }
                }
            }
        }
    }
}

@Composable
private fun DynamicTabContent(
    nav: NavController,
    dynamics: List<BiliDynamicItem>,
    loading: Boolean,
    loaded: Boolean,
    error: String?,
    hasMore: Boolean,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(listState, hasMore, loading, dynamics.size) {
        if (!hasMore || loading || dynamics.isEmpty()) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { last ->
                if (!loading && hasMore && last >= listState.layoutInfo.totalItemsCount - 3) {
                    onLoadMore()
                }
            }
    }
    ExpressiveRefreshBox(
        isRefreshing = loading && loaded,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 170.dp),
        ) {
            if (dynamics.isEmpty() && loading) {
                item { CenterLoading() }
            } else if (dynamics.isEmpty() && error != null) {
                item { ErrorTip(error, onRetry = onRefresh) }
            } else if (dynamics.isEmpty()) {
                item { EmptyTip(stringResource(R.string.bili_up_no_dynamics)) }
            }
            items(dynamics, key = { it.id }) { item ->
                BiliDynamicCard(item, nav)
            }
            if (loading && dynamics.isNotEmpty()) {
                item { CenterLoading() }
            }
        }
    }
}

@Composable
private fun CollectionTabPane(
    items: List<BiliUpCollection>,
    loading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onOpen: (BiliUpCollection) -> Unit,
) {
    ExpressiveRefreshBox(
        isRefreshing = loading && items.isNotEmpty(),
        onRefresh = onRetry,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 170.dp),
        ) {
            when {
                items.isEmpty() && loading -> item { CenterLoading() }
                items.isEmpty() && error != null -> item { ErrorTip(error, onRetry = onRetry) }
                items.isEmpty() -> item { EmptyTip(stringResource(R.string.bili_up_no_collections)) }
            }
            itemsIndexed(items, key = { _, c -> "${if (c.isSeries) "s" else "c"}:${c.id}" }) { _, item ->
                HVideoItemCard(
                    cover = item.cover,
                    title = item.title,
                    durationSec = 0,
                    timeText = stringResource(
                        if (item.isSeries) R.string.bili_up_series_badge else R.string.bili_up_collection_badge,
                    ) + " · ${item.total} 个视频",
                    playCount = -1L,
                    danmakuCount = -1L,
                    badgeText = if (item.isSeries) "系列" else "合集",
                    onClick = { onOpen(item) },
                )
            }
        }
    }
}

@Composable
private fun FavFolderRow(folder: BiliFavFolder, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(160.dp)
                .height(100.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            AsyncImage(
                model = folder.cover,
                contentDescription = folder.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            DurationBadge(
                text = stringResource(R.string.mem_items_count, folder.count),
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 6.dp, bottom = 6.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f).height(100.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = folder.title,
                fontSize = 15.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.mem_items_count, folder.count),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.outline,
            )
        }
    }
}

@Composable
private fun BangumiTabContent(
    items: List<BiliSpaceBangumiItem>,
    loading: Boolean,
    loaded: Boolean,
    error: String?,
    hasMore: Boolean,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpen: (BiliSpaceBangumiItem) -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(listState, hasMore, loading, items.size) {
        if (!hasMore || loading || items.isEmpty()) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { last ->
                if (!loading && hasMore && last >= listState.layoutInfo.totalItemsCount - 3) onLoadMore()
            }
    }

    ExpressiveRefreshBox(
        isRefreshing = loading && loaded,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 170.dp),
        ) {
            when {
                items.isEmpty() && loading -> item { CenterLoading() }
                items.isEmpty() && error != null -> item { ErrorTip(error, onRetry = onRefresh) }
                items.isEmpty() -> item { EmptyTip("暂无公开追番") }
            }
            val rows = items.chunked(2)
            items(rows.size, key = { it }) { r ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val pair = rows[r]
                    pair.forEach { item ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(bottom = 10.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpen(item) },
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(3f / 4f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            ) {
                                AsyncImage(
                                    model = item.cover,
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                if (item.badge.isNotBlank()) {
                                    TopRightBadge(
                                        text = item.badge,
                                        isError = false,
                                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                                    )
                                }
                                if (item.score.isNotBlank()) {
                                    Text(
                                        text = item.score,
                                        color = Color(0xFFFFB300),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp)
                                            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 5.dp, vertical = 1.dp),
                                    )
                                }
                            }
                            Text(
                                text = item.title,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                            val sub = item.progress.ifBlank { item.subtitle }
                            if (sub.isNotBlank()) {
                                Text(
                                    text = sub,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.outline,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            if (loading && items.isNotEmpty()) item { CenterLoading() }
        }
    }
}

@Composable
private fun FavTabContent(
    folders: List<BiliFavFolder>,
    loading: Boolean,
    error: String?,
    selectedFolder: BiliFavFolder?,
    folderSongs: List<Song>,
    folderLoading: Boolean,
    folderHasMore: Boolean,
    onRefresh: () -> Unit,
    onOpenFolder: (BiliFavFolder) -> Unit,
    onCloseFolder: () -> Unit,
    onLoadMoreFolder: () -> Unit,
    onSongClick: (Int) -> Unit,
) {
    if (selectedFolder != null) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize()) {
                SubListTitleBar(title = selectedFolder.title, onBack = onCloseFolder)
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 170.dp),
                    ) {
                        itemsIndexed(folderSongs, key = { _, s -> s.key }) { index, song ->
                            HVideoItemCard(
                                cover = song.cover,
                                title = song.name,
                                durationSec = (song.durationMs / 1000L).toInt(),
                                timeText = song.artist,
                                playCount = -1L,
                                danmakuCount = -1L,
                                badgeText = "",
                                onClick = { onSongClick(index) },
                            )
                        }
                        if (folderLoading) item { CenterLoading() }
                        if (folderHasMore && !folderLoading && folderSongs.isNotEmpty()) {
                            item {
                                Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                    TextButton(onClick = onLoadMoreFolder) { Text(stringResource(R.string.bili_up_load_more)) }
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    ExpressiveRefreshBox(
        isRefreshing = loading && folders.isNotEmpty(),
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 170.dp),
        ) {
            when {
                folders.isEmpty() && loading -> item { CenterLoading() }
                folders.isEmpty() && error != null -> item { ErrorTip(error, onRetry = onRefresh) }
                folders.isEmpty() -> item { EmptyTip("TA暂无公开收藏夹") }
            }
            items(folders, key = { it.mediaId }) { folder ->
                FavFolderRow(folder = folder, onClick = { onOpenFolder(folder) })
            }
        }
    }
}

@Composable
private fun SpaceSearchView(
    query: String,
    submittedQuery: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
    items: List<BiliFavItem>,
    scannedCount: Int,
    loading: Boolean,
    error: String?,
    hasMore: Boolean,
    onLoadMore: () -> Unit,
    onItemClick: (BiliFavItem) -> Unit,
    onItemLongClick: (BiliFavItem) -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(listState, hasMore, loading, items.size) {
        if (!hasMore || loading || items.isEmpty()) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { last ->
                if (!loading && hasMore && last >= listState.layoutInfo.totalItemsCount - 3) onLoadMore()
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.bili_back))
            }
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f),
                placeholder = stringResource(R.string.mem_search_hint),
                placeholderFontSize = 14.sp,
                singleLine = true,
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Filled.Close, contentDescription = null)
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
            )
            TextButton(onClick = onSubmit) { Text(stringResource(R.string.srch_action)) }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 140.dp),
            ) {
                if (submittedQuery.isBlank()) {
                    item {
                        EmptyTip("输入关键词搜索该 UP 主的投稿视频")
                    }
                } else if (items.isEmpty() && loading) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            InlineLoader(Modifier.size(26.dp))
                            Text(
                                text = stringResource(R.string.mem_search_scanning, scannedCount),
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.outline,
                            )
                        }
                    }
                } else if (error != null && items.isEmpty()) {
                    item { ErrorTip(error, onRetry = onSubmit) }
                } else if (items.isEmpty() && !loading) {
                    item { EmptyTip(stringResource(R.string.mem_search_empty_scan, scannedCount)) }
                }
                itemsIndexed(items, key = { i, it -> "${it.bvid}_$i" }) { _, item ->
                    HVideoItemCard(
                        cover = item.cover,
                        title = item.title,
                        durationSec = item.durationSec,
                        timeText = item.publishTimeText,
                        playCount = item.playCount,
                        danmakuCount = item.danmakuCount,
                        badgeText = item.badgeText,
                        onClick = { onItemClick(item) },
                        onLongClick = { onItemLongClick(item) },
                    )
                }
                if (loading && items.isNotEmpty()) item { CenterLoading() }
            }
        }
    }
}

@Composable
private fun SubListOverlay(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize()) {
            SubListTitleBar(title = title, onBack = onBack)
            Box(Modifier.weight(1f).fillMaxWidth(), content = { content() })
        }
    }
}

@Composable
private fun SubListTitleBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.bili_back))
        }
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CenterLoading() {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        InlineLoader(Modifier.size(26.dp))
    }
}

@Composable
private fun EmptyTip(text: String) {
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 24.dp),
        color = MaterialTheme.colorScheme.outline,
        fontSize = 14.sp,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
}

@Composable
private fun ErrorTip(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(message, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
        TextButton(onClick = onRetry) { Text(stringResource(R.string.bili_retry)) }
    }
}

@Composable
private fun PlayChooserDialog(
    title: String,
    onDismiss: () -> Unit,
    onBiliApp: () -> Unit,
    onListen: () -> Unit,
    onPlayUpload: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.bili_play_where)) },
        text = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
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

private fun openBiliMessagePage(context: Context, mid: Long) {
    openBiliLink(
        context,
        "https://message.bilibili.com/#/whisper/mid$mid",
        "https://space.bilibili.com/$mid",
    )
}

private fun openBiliChargingPage(context: Context, mid: Long) {
    openBiliLink(
        context,
        "https://www.bilibili.com/h5/upower/index?mid=$mid&navhide=1&prePage=space",
        "https://space.bilibili.com/$mid",
    )
}
