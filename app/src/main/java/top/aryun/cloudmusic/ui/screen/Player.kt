package top.aryun.cloudmusic.ui.screen

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Refresh
import top.aryun.cloudmusic.ui.widgets.AlertDialog
import top.aryun.cloudmusic.ui.widgets.Button
import top.aryun.cloudmusic.ui.widgets.Checkbox
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import top.aryun.cloudmusic.ui.widgets.ModalBottomSheet
import top.aryun.cloudmusic.ui.widgets.FilterChip
import androidx.compose.material3.HorizontalDivider
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.IconButton
import androidx.compose.material3.MaterialTheme
import top.aryun.cloudmusic.ui.widgets.OutlinedButton
import top.aryun.cloudmusic.ui.widgets.OutlinedTextField
import top.aryun.cloudmusic.ui.widgets.Slider
import top.aryun.cloudmusic.ui.widgets.Surface
import androidx.compose.material3.Text
import top.aryun.cloudmusic.ui.widgets.TextButton
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import top.aryun.cloudmusic.ui.components.ExpressiveSwitch
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.data.LyricEdits
import top.aryun.cloudmusic.core.data.SessionStore
import top.aryun.cloudmusic.core.lyric.LyricCandidate
import top.aryun.cloudmusic.core.lyric.LyricConfidence
import top.aryun.cloudmusic.core.lyric.LyricMatch
import top.aryun.cloudmusic.core.lyric.LyricMatchSource
import top.aryun.cloudmusic.core.model.Artist
import top.aryun.cloudmusic.core.model.LyricLine
import top.aryun.cloudmusic.core.model.Parsers
import top.aryun.cloudmusic.core.model.Song
import top.aryun.cloudmusic.core.model.SongInfoEdit
import top.aryun.cloudmusic.core.model.Source
import top.aryun.cloudmusic.core.net.BiliApi
import top.aryun.cloudmusic.core.net.NeteaseApi
import top.aryun.cloudmusic.player.CrossSourceMatch
import top.aryun.cloudmusic.player.PlayState
import top.aryun.cloudmusic.player.PlayerController
import top.aryun.cloudmusic.ui.Routes
import top.aryun.cloudmusic.ui.components.InlineLoader
import top.aryun.cloudmusic.ui.components.PageLoader
import top.aryun.cloudmusic.ui.components.WaveProgress
import top.aryun.cloudmusic.ui.theme.AppTheme
import top.aryun.cloudmusic.ui.rememberWindowWidthDp
import top.aryun.cloudmusic.util.NPLogger
import top.aryun.cloudmusic.ui.components.BiliQuadButton
import top.aryun.cloudmusic.ui.components.BiliCcSubtitleDialog
import top.aryun.cloudmusic.ui.components.DlnaCastDialog
import top.aryun.cloudmusic.ui.components.formatDuration
import top.aryun.cloudmusic.ui.components.labelText
import kotlin.math.sin
import kotlin.math.roundToInt

@Composable
fun PlayerScreen(
    nav: NavController,
    onCollapse: () -> Unit = { nav.popBackStack() },
    contentModifier: Modifier = Modifier,
    coverModifier: Modifier = Modifier,
) {
    val state by PlayerController.state.collectAsStateWithLifecycle()
    val song = state.current
    val context = LocalContext.current
    val playerStyle = AppGraph.store.playerStyle

    val pagerState = rememberPagerState(pageCount = {
        if (song?.source == Source.BILIBILI) 3 else 2
    })
    // 当前歌曲不是 B 站时，若还停在第 3 页（视频页），退回歌词页，避免越界。
    LaunchedEffect(song?.key) {
        if (song?.source != Source.BILIBILI && pagerState.currentPage > 1) {
            pagerState.scrollToPage(1)
        }
    }
    var lyrics by remember { mutableStateOf<List<LyricLine>>(emptyList()) }
    var lyricTip by remember { mutableStateOf<String?>(null) }
    var seeking by remember { mutableStateOf<Float?>(null) }
    // 编辑歌词后自增，让下面的取词效果重跑一遍
    var lyricsRevision by remember { mutableStateOf(0) }

    // 点歌手名：B 站歌曲先问在哪个应用看 UP 主主页；其它源总是先列出当前曲目的全部歌手。
    var biliUpMid by remember { mutableStateOf<Long?>(null) }

    // 选择框要展示的歌手。id 来自曲目自带的 artistIds；曲目没带 id（酷狗、旧缓存、
    // B 站 upperMid 缺失）时按名字搜网易云补上，所以这里存的是搜索结果而不是 Song。
    var artistPicker by remember { mutableStateOf<List<Artist>?>(null) }
    var artistSearching by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // 「更换音频」挂在屏幕层而不是 ⋮ 菜单里：取链时菜单会因 state.resolving
    // 切换成指示圈而销毁，对话框与取链协程若挂在菜单上会被连带取消。
    var showReplaceAudio by remember { mutableStateOf(false) }
    if (showReplaceAudio && song != null) {
        ReplaceAudioDialog(
            song = song,
            onPick = { picked ->
                // 立马换：先关对话框，取链播放在屏幕层的 scope 里跑完
                showReplaceAudio = false
                scope.launch {
                    val ok = runCatching {
                        PlayerController.replaceCurrent(context, picked)
                    }.getOrDefault(false)
                    val msg = if (ok) {
                        context.getString(R.string.pl_replace_audio_done, picked.name)
                    } else {
                        context.getString(R.string.pl_replace_audio_failed)
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { showReplaceAudio = false },
        )
    }

    fun noArtistToast() {
        Toast.makeText(context, context.getString(R.string.pl_no_artist), Toast.LENGTH_SHORT).show()
    }

    /**
     * 曲目没给歌手 id 时的兜底：拿歌手名去网易云搜，命中一条就直接进主页，
     * 多条弹选择框，一条都没有才提示。避免点了歌手名毫无反应。
     */
    fun searchArtistsByName(rawName: String) {
        // 酷狗把多位歌手拼成「甲, 乙」、网易云拼成「甲/乙」，先按分隔符拆开
        val names = rawName.split('/', ',', '，', '、')
            .map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (names.isEmpty()) {
            Toast.makeText(context, context.getString(R.string.pl_no_artist), Toast.LENGTH_SHORT).show()
            return@searchArtistsByName
        }
        scope.launch {
            artistSearching = true
            // 逐个名字搜并合并，最多查三位，避免一首合唱曲连发一串请求
            val found = names.take(3).flatMap { name ->
                runCatching { NeteaseApi.searchArtists(name, pageSize = 10) }
                    .onFailure { NPLogger.w("Player", "搜歌手失败 $name：${it.message}") }
                    .getOrNull()?.items.orEmpty()
            }.distinctBy { it.id }.filter { it.id.isNotEmpty() }
            artistSearching = false

            when {
                found.isEmpty() ->
                    Toast.makeText(context, context.getString(R.string.pl_artist_not_found, names.first()), Toast.LENGTH_SHORT).show()

                // 只有一条且名字对得上，没有歧义，直接进主页
                found.size == 1 && found[0].name == names.first() ->
                    nav.navigate(Routes.artist(found[0].id))

                else -> artistPicker = found
            }
        }
    }

    /**
     * 点歌手名。B 站先问在哪个应用看 UP 主主页（应用内 / B 站 App）；
     * 其余源总是先弹出当前曲目的全部歌手，再点其中一位进入 / 搜索主页。
     */
    val onArtistClick: (Song) -> Unit = { s ->
        val candidates = s.artistCandidates
        when {
            // B 站的 artistId 存的是 UP 主 mid，主页另有两个去处，不走网易云那条 artist 页
            s.source == Source.BILIBILI ->
                candidates.firstOrNull()?.second?.toLongOrNull()?.let { biliUpMid = it }
                    ?: run { if (s.artist.isBlank()) noArtistToast() else searchArtistsByName(s.artist) }

            s.artist.isBlank() -> noArtistToast()

            else -> {
                // 酷狗把多位歌手拼成「甲, 乙」、网易云拼成「甲/乙」，全部拆出来展示。
                val names = s.artist.split('/', ',', '，', '、', '&')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                val idByName = candidates.associate { it.first to it.second }
                if (names.isEmpty()) {
                    noArtistToast()
                } else {
                    artistPicker = names.map { name ->
                        Artist(id = idByName[name].orEmpty(), name = name)
                    }
                }
            }
        }
    }

    /** 歌词页左下角评论：B 站、网易云直接进对应评论页；其它源先找网易云同曲。 */
    val openComments: (Song) -> Unit = { s ->
        when (s.source) {
            Source.BILIBILI -> nav.navigate(
                Routes.biliComments(s.playId.ifEmpty { s.id }, s.name),
            )
            Source.NETEASE -> if (s.id.isNotBlank()) {
                nav.navigate(Routes.comments(s.id, s.name))
            } else {
                Toast.makeText(
                    context,
                    context.getString(R.string.pl_comment_unavailable),
                    Toast.LENGTH_SHORT,
                ).show()
            }
            else -> scope.launch {
                val matched = runCatching { CrossSourceMatch.match(s, Source.NETEASE) }.getOrNull()
                if (matched != null && matched.id.isNotBlank()) {
                    nav.navigate(Routes.comments(matched.id, matched.name))
                } else {
                    Toast.makeText(
                        context,
                        context.getString(R.string.pl_comment_unavailable),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    // 歌词外观（字号 / 波浪 / 光亮），由三个点菜单里的「歌词样式」改
    var lyricStyle by remember { mutableStateOf(LyricStyle.load(AppGraph.store)) }
    var showLyricStyle by remember { mutableStateOf(false) }
    var lyricLoading by remember { mutableStateOf(false) }
    var floatingLyric by remember { mutableStateOf(AppGraph.store.floatingLyricEnabled) }
    var immersiveLyrics by remember { mutableStateOf(AppGraph.store.neriImmersiveLyrics) }

    // CC 字幕相关设置变化后也要重新取词（设置页改完返回播放页时生效）
    val ccSubtitleEnabled = AppGraph.store.biliCcSubtitleEnabled
    val ccSubtitleLanguage = AppGraph.store.biliCcSubtitleLanguage
    val ccSubtitleAiFallback = AppGraph.store.biliCcSubtitleAiFallback
    LaunchedEffect(song?.key, lyricsRevision, ccSubtitleEnabled, ccSubtitleLanguage, ccSubtitleAiFallback) {
        lyrics = emptyList()
        lyricTip = null
        lyricLoading = false
        val s = song ?: return@LaunchedEffect
        // 用户改过歌词就用改过的：内容为空也算（等于把这首歌的歌词清空），不再回落源站
        LyricEdits.read(s.key)?.let { edited ->
            val parsed = Parsers.parseEditedLrc(edited)
            if (parsed.isEmpty()) lyricTip = context.getString(R.string.pl_lyric_none) else {
                lyrics = parsed
                lyricTip = null
            }
            return@LaunchedEffect
        }
        lyricLoading = true
        lyricTip = context.getString(R.string.pl_lyric_loading)
        runCatching { CrossSourceMatch.lyrics(s) }
            .onSuccess {
                if (it.isEmpty()) lyricTip = context.getString(R.string.pl_lyric_none) else {
                    lyrics = it
                    lyricTip = null
                }
            }
            .onFailure { lyricTip = context.getString(R.string.pl_lyric_load_failed) }
        lyricLoading = false
    }

    val listState = rememberLazyListState()
    val activeIndex = activeLyricIndex(lyrics, state.positionMs)

    // 平板 / 横屏（宽度 ≥ 600dp）：主区分成左右两栏，右边歌词常驻
    // 宽度取真实窗口测量：与 App.kt 的侧边导航判定同源，避免一处刷新一处冻结的错位
    val wide = rememberWindowWidthDp() >= WIDE_MIN_WIDTH_DP
    val lyricPaneVisible = wide || pagerState.currentPage == 1

    // 歌词区实际高度（px）。滚动偏移与上下留白都按它算，不能再写死像素：
    // -220px 是按手机歌词区挑的，手表这类小屏上会把当前行滚出画面。
    var lyricPaneHeightPx by remember { mutableStateOf(0) }
    val lyricPanePadding = if (lyricPaneHeightPx > 0) {
        with(LocalDensity.current) { (lyricPaneHeightPx.toDp() * 0.45f).coerceAtMost(120.dp) }
    } else {
        120.dp
    }

    LaunchedEffect(activeIndex, lyricPaneVisible, lyricPaneHeightPx) {
        if (activeIndex < 0 || !lyricPaneVisible || !AppGraph.store.lyricAutoScroll) return@LaunchedEffect
        // 歌词区还没量到（面板刚显示）或量不到时不滚，免得按错的偏移跳
        if (lyricPaneHeightPx <= 0) return@LaunchedEffect
        // 手机上仍是 -220px；歌词区比它矮时（手表）收到半区高，当前行永远留在画面里
        val offset = (lyricPaneHeightPx / 2).coerceAtMost(220)
        runCatching { listState.animateScrollToItem(activeIndex, -offset) }
    }

    // 手动滑动歌词松手后，如果当前行已经离开可见区，就追回去。
    // 没有这一条时，只有等下一句 activeIndex 变化才会再滚，用户会觉得“滑走后不再追歌词”。
    LaunchedEffect(activeIndex, lyricPaneVisible, lyricPaneHeightPx, listState.isScrollInProgress) {
        if (activeIndex < 0 || !lyricPaneVisible || !AppGraph.store.lyricAutoScroll) return@LaunchedEffect
        if (listState.isScrollInProgress || lyricPaneHeightPx <= 0) return@LaunchedEffect
        val visible = listState.layoutInfo.visibleItemsInfo.any { it.index == activeIndex }
        if (visible) return@LaunchedEffect
        val offset = (lyricPaneHeightPx / 2).coerceAtMost(220)
        runCatching { listState.animateScrollToItem(activeIndex, -offset) }
    }

    if (song == null) {
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.pl_nothing_playing), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                Button(onClick = onCollapse) { Text(stringResource(R.string.pl_back)) }
            }
            IconButton(
                onClick = onCollapse,
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(4.dp)
                    .align(Alignment.TopStart),
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.pl_back))
            }
        }
        return
    }

    val progress =
        if (state.durationMs > 0) (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f)
        else 0f

    // B 站歌曲点 UP 主名：在应用内看投稿，还是跳去 B 站 App 看主页
    biliUpMid?.let { mid ->
        val upName = song.artist.ifBlank { stringResource(R.string.pl_this_up) }
        AlertDialog(
            onDismissRequest = { biliUpMid = null },
            title = { Text(stringResource(R.string.pl_view_up_title, upName)) },
            text = { Text(stringResource(R.string.pl_choose_app)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        biliUpMid = null
                        nav.navigate(Routes.biliUp(mid.toString()))
                    },
                ) { Text(stringResource(R.string.pl_watch_in_app)) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        biliUpMid = null
                        openBilibiliSpace(context, mid)
                    },
                ) { Text(stringResource(R.string.pl_watch_in_bili)) }
            },
        )
    }

    // 合作曲 / 按名字搜出来的歌手：列出全部，点谁进谁的主页
    artistPicker?.let { list ->
        AlertDialog(
            onDismissRequest = { artistPicker = null },
            title = { Text(stringResource(R.string.pl_pick_artist)) },
            text = {
                // 弹窗正文给的高度约束有限，先截断：合作歌手极少超过三五个，
                // 搜名字时若命中一串同名歌手也不该把对话框撑出屏幕
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    itemsIndexed(list, key = { _, a -> a.id + a.name }) { _, a ->
                        TextButton(
                            onClick = {
                                artistPicker = null
                                if (a.id.isNotBlank()) {
                                    nav.navigate(Routes.artist(a.id))
                                } else {
                                    searchArtistsByName(a.name)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(a.name, Modifier.fillMaxWidth()) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { artistPicker = null }) { Text(stringResource(R.string.pl_cancel)) } },
        )
    }

    // 歌曲没带歌手 id 时按名字搜，转圈期间给个反馈，免得像是点不动
    if (artistSearching) {
        AlertDialog(
            onDismissRequest = { artistSearching = false },
            title = { Text(stringResource(R.string.pl_pick_artist)) },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    InlineLoader(Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.pl_searching_artist))
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { artistSearching = false }) { Text(stringResource(R.string.pl_cancel)) } },
        )
    }

    if (showLyricStyle) {
        LyricStyleDialog(
            style = lyricStyle,
            onStyleChange = { next ->
                lyricStyle = next
                next.save(AppGraph.store)
            },
            onDismiss = { showLyricStyle = false },
        )
    }

    var showMore by remember(song.key) { mutableStateOf(false) }
    val moreButton = @Composable {
        if (state.resolving) InlineLoader(Modifier.size(20.dp))
        else IconButton(onClick = { showMore = true }) {
            Icon(Icons.Filled.MoreVert, stringResource(R.string.pl_more))
        }
    }
    androidx.compose.runtime.key(song.key) {
        PlayerMoreMenu(
            expanded = showMore,
            onDismiss = { showMore = false },
            nav = nav,
            song = song,
            seedLyrics = lyrics,
            onLyricsChanged = { lyricsRevision++ },
            onReplaceAudio = { showReplaceAudio = true },
            style = lyricStyle,
            onOpenLyricStyle = { showLyricStyle = true },
            onOpenLyrics = { scope.launch { pagerState.animateScrollToPage(1) } },
            onArtistClick = { onArtistClick(song) },
            floatingLyricEnabled = floatingLyric,
            onToggleFloatingLyric = {
                floatingLyric = !floatingLyric
                AppGraph.store.floatingLyricEnabled = floatingLyric
            },
            immersiveLyrics = immersiveLyrics,
            onToggleImmersive = {
                immersiveLyrics = !immersiveLyrics
                AppGraph.store.neriImmersiveLyrics = immersiveLyrics
            },
        )
    }

    Box(Modifier.fillMaxSize()) {
        PlayerBackdrop(song)

        Column(
            contentModifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onCollapse) {
                    Icon(
                        if (wide) Icons.AutoMirrored.Filled.ArrowBack else Icons.Filled.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.pl_collapse),
                    )
                }
                Column(
                    Modifier.weight(1f),
                    horizontalAlignment = if (wide || playerStyle == "apple") Alignment.CenterHorizontally else Alignment.Start,
                ) {
                    if (!wide && playerStyle == "classic") {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            PlayerPageDots(
                                current = pagerState.currentPage,
                                count = if (song.source == Source.BILIBILI) 3 else 2,
                                onSelect = { index ->
                                    scope.launch { pagerState.animateScrollToPage(index) }
                                },
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            song.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (song.vip) {
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    "VIP",
                                    Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                    Text(
                        song.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { onArtistClick(song) },
                    )
                }
                // B 站歌曲：评论与一键四连入口（其它源不显示）
                if (song.source == Source.BILIBILI) {
                    if (wide || pagerState.currentPage != 1) {
                        IconButton(onClick = {
                            nav.navigate(
                                Routes.biliComments(song.playId.ifEmpty { song.id }, song.name),
                            )
                        }) {
                            Icon(
                                Icons.Outlined.ChatBubbleOutline,
                                contentDescription = stringResource(R.string.pl_comment),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    BiliQuadButton(
                        bvid = song.playId.ifEmpty { song.id },
                        nav = nav,
                        title = song.name,
                    )
                }
                if (wide || pagerState.currentPage != 0) moreButton()
            }

            // 一起听房间状态条（在房间中才显示，点击进入房间页）
            val ltSession by AppGraph.listenTogether.sessionState.collectAsStateWithLifecycle()
            if (!ltSession.roomId.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 2.dp)
                        .clickable { nav.navigate(Routes.LISTEN_TOGETHER) },
                ) {
                    Text(
                        text = stringResource(
                            R.string.pl_lt_status,
                            stringResource(
                                if (ltSession.role == "controller") R.string.pl_lt_host else R.string.pl_lt_listener,
                            ),
                            ltSession.roomId.orEmpty(),
                        ),
                        Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            if (wide) {
                // 平板 / 横屏：左边封面 + 进度条 + 播放控制，右边整列歌词，两栏并排
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        PlayerCover(
                            song = song,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            artworkModifier = coverModifier,
                        )
                        PlayerTransport(
                            song = song,
                            state = state,
                            progress = progress,
                            seeking = seeking,
                            onSeekingChange = { seeking = it },
                            onSeekingDone = { target ->
                                if (target != null && state.durationMs > 0) {
                                    PlayerController.seekTo((target * state.durationMs).toLong())
                                }
                                seeking = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    VerticalDivider(Modifier.fillMaxHeight().padding(vertical = 8.dp))

                    if (immersiveLyrics) {
                        NeriImmersiveLyrics(
                            songKey = song.key,
                            lyrics = lyrics,
                            activeIndex = activeIndex,
                            positionMs = state.positionMs,
                            style = lyricStyle,
                            autoScroll = AppGraph.store.lyricAutoScroll,
                            loading = lyricLoading,
                            tip = lyricTip,
                            onSeek = { PlayerController.seekTo(it) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(horizontal = 16.dp),
                        )
                    } else {
                        LyricsPane(
                            lyrics = lyrics,
                            tip = lyricTip,
                            activeIndex = activeIndex,
                            listState = listState,
                            style = lyricStyle,
                            loading = lyricLoading,
                            onLineClick = { PlayerController.seekTo(it) },
                            verticalPadding = lyricPanePadding,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(horizontal = 16.dp)
                                .onSizeChanged { lyricPaneHeightPx = it.height },
                        )
                    }
                }
            } else {
                // 手机竖屏：封面页 / 歌词页左右滑动（对齐 E-cells-Music 的播放页）。
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) { page ->
                    if (page == 0) {
                        Column(Modifier.fillMaxSize()) {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                PlayerCover(
                                    song = song,
                                    modifier = Modifier.fillMaxWidth(),
                                    artworkModifier = coverModifier,
                                )
                            }
                            PlayerTransport(
                                moreButton = moreButton,
                                song = song,
                                state = state,
                                progress = progress,
                                seeking = seeking,
                                onSeekingChange = { seeking = it },
                                onSeekingDone = { target ->
                                    if (target != null && state.durationMs > 0) {
                                        PlayerController.seekTo((target * state.durationMs).toLong())
                                    }
                                    seeking = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else if (page == 2) {
                        BiliVideoContent(
                            bvid = song.playId.ifEmpty { song.id },
                            cid = song.playSubId,
                            name = song.name,
                            nav = nav,
                            showTopBar = false,
                            active = pagerState.currentPage == 2,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Column(Modifier.fillMaxSize()) {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp),
                            ) {
                                if (immersiveLyrics) {
                                    NeriImmersiveLyrics(
                                        songKey = song.key,
                                        lyrics = lyrics,
                                        activeIndex = activeIndex,
                                        positionMs = state.positionMs,
                                        style = lyricStyle,
                                        autoScroll = AppGraph.store.lyricAutoScroll,
                                        loading = lyricLoading,
                                        tip = lyricTip,
                                        onSeek = { PlayerController.seekTo(it) },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    LyricsPane(
                                        lyrics = lyrics,
                                        tip = lyricTip,
                                        activeIndex = activeIndex,
                                        listState = listState,
                                        style = lyricStyle,
                                        loading = lyricLoading,
                                        onLineClick = { PlayerController.seekTo(it) },
                                        verticalPadding = lyricPanePadding,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .onSizeChanged { lyricPaneHeightPx = it.height },
                                    )
                                }
                            }
                            LyricBottomBar(
                                song = song,
                                onOpenStyle = { showLyricStyle = true },
                                onComment = { openComments(song) },
                                immersive = immersiveLyrics,
                                onToggleImmersive = {
                                    immersiveLyrics = !immersiveLyrics
                                    AppGraph.store.neriImmersiveLyrics = immersiveLyrics
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
        if (floatingLyric) {
            FloatingLyricOverlay(
                songName = song.name,
                current = lyrics.getOrNull(activeIndex)?.text.orEmpty(),
                next = lyrics.getOrNull(activeIndex + 1)?.text.orEmpty(),
            )
        }
    }
}

/** 宽屏阈值，与 App.kt 的 WIDE_SCREEN_MIN_DP 保持一致：达到即播放页改排左右两栏。 */
private const val WIDE_MIN_WIDTH_DP = 600

/**
 * 播放页背景：封面放大模糊 + 渐变遮罩，歌词页能直接读到背后的封面色。
 * 这层始终在页面最底下；深色主题用黑遮罩，浅色主题用 surface 遮罩保证文字可读。
 */
@Composable
private fun PlayerBackdrop(song: Song) {
    val dark = AppTheme.isDark()
    val style = AppGraph.store.playerStyle
    val blurEnabled = AppGraph.store.playerBackdropBlur
    val blurRadius = if (!blurEnabled) 0.dp else when (style) {
        "immersive" -> 72.dp
        "apple" -> 54.dp
        else -> 46.dp
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        if (song.cover.isNotBlank()) {
            AsyncImage(
                model = song.cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.16f
                        scaleY = 1.16f
                        alpha = if (blurEnabled) 1f else 0.38f
                    }
                    .blur(blurRadius),
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        if (dark) {
                            listOf(
                                Color.Black.copy(alpha = 0.58f),
                                Color.Black.copy(alpha = 0.78f),
                            )
                        } else {
                            listOf(
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.93f),
                            )
                        },
                    ),
                ),
        )
    }
}

/** 封面页 / 歌词页的页码点（对齐 E-cells-Music 的顶部指示）。 */
@Composable
private fun PlayerPageDots(current: Int, count: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { index ->
            val active = index == current
            Box(
                Modifier
                    .clickable { onSelect(index) }
                    .padding(horizontal = 2.dp, vertical = 4.dp),
            ) {
                Box(
                    Modifier
                        .width(if (active) 14.dp else 5.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (active) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
                            },
                        ),
                )
            }
        }
    }
}

/**
 * 歌词页底栏：左下角评论、词样式按钮、上一首/播放/下一首。
 * 对齐 E-cells-Music 的 LyricBottomBar；它故意比封面页的 PlayerTransport 精简。
 */
@Composable
private fun LyricBottomBar(
    song: Song,
    onOpenStyle: () -> Unit,
    onComment: () -> Unit,
    immersive: Boolean,
    onToggleImmersive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by PlayerController.state.collectAsStateWithLifecycle()
    Row(
        modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onComment) {
            Icon(
                Icons.Outlined.ChatBubbleOutline,
                contentDescription = stringResource(R.string.pl_comment),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onToggleImmersive) {
            Icon(
                Icons.Filled.AutoAwesome,
                contentDescription = stringResource(R.string.pl_immersive_lyrics),
                tint = if (immersive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(4.dp))
        OutlinedButton(
            onClick = onOpenStyle,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
            modifier = Modifier.height(40.dp),
        ) {
            Text(
                stringResource(R.string.pl_lyric_style_short),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.width(10.dp))
        IconButton(onClick = { PlayerController.prev() }) {
            Icon(
                Icons.Filled.SkipPrevious,
                contentDescription = stringResource(R.string.pl_prev),
                modifier = Modifier.size(30.dp),
            )
        }
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .clickable { PlayerController.togglePlay() },
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    if (state.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (state.playing) {
                        stringResource(R.string.pl_pause)
                    } else {
                        stringResource(R.string.pl_play)
                    },
                    tint = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        IconButton(onClick = { PlayerController.next() }) {
            Icon(
                Icons.Filled.SkipNext,
                contentDescription = stringResource(R.string.pl_next),
                modifier = Modifier.size(30.dp),
            )
        }
    }
}

/**
 * 方形封面。宽屏（平板 / 横屏）下面板高度可能小于宽度，
 * 这里取宽高的较小值做成正方形，避免封面溢出面板。
 */
@Composable
private fun PlayerCover(song: Song, modifier: Modifier = Modifier, artworkModifier: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight)
        val density = LocalDensity.current
        val style = AppGraph.store.playerStyle
        val coverAnimation = AppGraph.store.playerCoverAnimation
        val corner = when (style) {
            "apple" -> 14.dp
            "immersive" -> 20.dp
            else -> 24.dp
        }
        // 切歌时做一次纵向 3D 翻转：旧封面转到 90°，换上新封面后转回 0°。
        var shownCover by remember { mutableStateOf(song.cover) }
        val rotation = remember { Animatable(0f) }
        LaunchedEffect(song.cover) {
            if (song.cover == shownCover) return@LaunchedEffect
            if (!coverAnimation) {
                shownCover = song.cover
                rotation.snapTo(0f)
                return@LaunchedEffect
            }
            rotation.animateTo(90f, tween(170, easing = FastOutSlowInEasing))
            shownCover = song.cover
            rotation.animateTo(0f, tween(230, easing = FastOutSlowInEasing))
        }
        // 封面缺失或加载失败时给兜底占位，否则播放页是一整块空白
        var coverFailed by remember(shownCover) { mutableStateOf(false) }
        Box(
            modifier = artworkModifier
                .size(side)
                .graphicsLayer {
                    rotationY = rotation.value
                    cameraDistance = 12f * density.density
                }
                .clip(RoundedCornerShape(corner))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (shownCover.isNotBlank() && !coverFailed) {
                AsyncImage(
                    model = shownCover,
                    contentDescription = song.name,
                    contentScale = ContentScale.Crop,
                    onSuccess = { coverFailed = false },
                    onError = { coverFailed = true },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(96.dp),
                )
            }
        }
    }
}

/**
 * 播放页悬浮歌词：当前行 + 下一行，长按后可拖动；位置/字号/颜色都持久化。
 * 它是应用内叠层，不是系统级悬浮窗（不申请 SYSTEM_ALERT_WINDOW）。
 */
@Composable
private fun FloatingLyricOverlay(
    songName: String,
    current: String,
    next: String,
) {
    val store = AppGraph.store
    val textColor = runCatching {
        Color(android.graphics.Color.parseColor(store.floatingLyricColor))
    }.getOrDefault(Color.White)
    val fontSize = store.floatingLyricSize
    var x by remember { mutableStateOf(store.floatingLyricX) }
    var y by remember { mutableStateOf(store.floatingLyricY) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val maxX = (constraints.maxWidth - boxSize.width).coerceAtLeast(1).toFloat()
        val maxY = (constraints.maxHeight - boxSize.height).coerceAtLeast(1).toFloat()
        Column(
            Modifier
                .offset { IntOffset((x * maxX).roundToInt(), (y * maxY).roundToInt()) }
                .onSizeChanged { boxSize = it }
                .pointerInput(maxX, maxY, boxSize) {
                    detectDragGesturesAfterLongPress(
                        onDragEnd = {
                            store.floatingLyricX = x
                            store.floatingLyricY = y
                        },
                        onDragCancel = {
                            store.floatingLyricX = x
                            store.floatingLyricY = y
                        },
                    ) { change, dragAmount ->
                        change.consume()
                        x = (x + dragAmount.x / maxX).coerceIn(0f, 1f)
                        y = (y + dragAmount.y / maxY).coerceIn(0f, 1f)
                    }
                }
                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(
                current.ifBlank { songName },
                color = textColor,
                fontSize = fontSize.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (next.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    next,
                    color = textColor.copy(alpha = 0.65f),
                    fontSize = (fontSize * 0.72f).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 歌词面板：有歌词时是可滚动列表，没有就显示提示。 */
@Composable
private fun LyricsPane(
    lyrics: List<LyricLine>,
    tip: String?,
    activeIndex: Int,
    listState: LazyListState,
    style: LyricStyle,
    loading: Boolean = false,
    onLineClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
    /** 上下留白：够首尾歌词滚到画面中间就行，小屏（手表）按区高收，免得占掉大半高度。 */
    verticalPadding: Dp = 120.dp,
) {
    if (lyrics.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.Center) {
            if (loading) {
                PageLoader()
            } else {
                Text(
                    tip ?: stringResource(R.string.pl_lyric_none),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        return
    }
    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(vertical = verticalPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        itemsIndexed(lyrics) { i, line ->
            LyricLineView(
                line = line,
                active = i == activeIndex,
                style = style,
                onClick = { onLineClick(line.timeMs) },
            )
        }
    }
}

/** 进度条 + 播放控制 + 错误提示 + 音源标识。 */
@Composable
private fun PlayerTransport(
    song: Song,
    state: PlayState,
    progress: Float,
    seeking: Float?,
    onSeekingChange: (Float) -> Unit,
    onSeekingDone: (Float?) -> Unit,
    moreButton: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Column(modifier.padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val shownMs = ((seeking ?: progress) * state.durationMs).toLong()
            Text(
                formatDuration(shownMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Slider(
                value = seeking ?: progress,
                onValueChange = onSeekingChange,
                onValueChangeFinished = { onSeekingDone(seeking) },
                track = { slider ->
                    WaveProgress(
                        progress = { slider.value },
                        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { },
                        moving = state.playing && seeking == null,
                    )
                },
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            )
            Text(
                formatDuration(state.durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { PlayerController.toggleShuffle() }) {
                Icon(
                    Icons.Filled.Shuffle,
                    contentDescription = stringResource(R.string.pl_shuffle),
                    tint = if (state.shuffle) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            IconButton(onClick = { PlayerController.prev() }) {
                Icon(
                    Icons.Filled.SkipPrevious,
                    contentDescription = stringResource(R.string.pl_prev),
                    modifier = Modifier.size(34.dp),
                )
            }
            val playCorner by animateDpAsState(
                targetValue = if (state.playing) 20.dp else 32.dp,
                label = "playCorner",
            )
            Surface(
                onClick = { PlayerController.togglePlay() },
                shape = RoundedCornerShape(playCorner),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(width = 76.dp, height = 64.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (state.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (state.playing) {
                            stringResource(R.string.pl_pause)
                        } else {
                            stringResource(R.string.pl_play)
                        },
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }
            IconButton(onClick = { PlayerController.next() }) {
                Icon(
                    Icons.Filled.SkipNext,
                    contentDescription = stringResource(R.string.pl_next),
                    modifier = Modifier.size(34.dp),
                )
            }
            IconButton(onClick = { PlayerController.cycleRepeatMode() }) {
                val repeatOne = state.repeatMode == Player.REPEAT_MODE_ONE
                Icon(
                    if (repeatOne) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                    contentDescription = when (state.repeatMode) {
                        Player.REPEAT_MODE_ONE -> stringResource(R.string.pl_repeat_one)
                        Player.REPEAT_MODE_ALL -> stringResource(R.string.pl_repeat_all)
                        else -> stringResource(R.string.pl_repeat_off)
                    },
                    tint = if (state.repeatMode != Player.REPEAT_MODE_OFF) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }

        state.error?.let { msg ->
            Text(
                msg,
                Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
        }

        // 右下角：当前这首歌实际由哪个客户端提供播放链接（跨源找音源后可能已换源）
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                SourceBadge(
                    songSource = song.source,
                    resolvedSource = state.currentSource,
                    fromCache = state.fromCache,
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                )
            }
            moreButton?.invoke()
        }
    }
}

private fun activeLyricIndex(lyrics: List<LyricLine>, positionMs: Long): Int {
    if (lyrics.isEmpty()) return -1
    var idx = -1
    for (i in lyrics.indices) {
        if (lyrics[i].timeMs <= positionMs) idx = i else break
    }
    return idx
}

// ================= 三点菜单 =================

private data class QualityOption(val id: String, @StringRes val label: Int)

private val neteaseQualities = listOf(
    QualityOption("standard", R.string.pl_q_standard),
    QualityOption("higher", R.string.pl_q_higher),
    QualityOption("exhigh", R.string.pl_q_exhigh),
    QualityOption("lossless", R.string.pl_q_lossless),
    QualityOption("hires", R.string.pl_q_hires),
)

private val kugouQualities = listOf(
    QualityOption("auto", R.string.pl_q_auto),
    QualityOption("128", R.string.pl_q_128k),
    QualityOption("320", R.string.pl_q_320k),
    QualityOption("flac", R.string.pl_q_lossless),
    QualityOption("high", R.string.pl_q_kugou_high),
    QualityOption("super", R.string.pl_q_hi_res),
)

private val biliQualities = listOf(
    QualityOption("auto", R.string.pl_q_auto),
    QualityOption("64", R.string.pl_q_64k),
    QualityOption("132", R.string.pl_q_132k),
    QualityOption("192", R.string.pl_q_192k),
)

private val qqQualities = listOf(
    QualityOption("auto", R.string.pl_q_auto),
    QualityOption("128", R.string.pl_q_128k),
    QualityOption("320", R.string.pl_q_320k),
    QualityOption("lossless", R.string.pl_q_lossless),
    QualityOption("hires", R.string.pl_q_hires),
)

private val kuwoQualities = listOf(
    QualityOption("auto", R.string.pl_q_auto),
    QualityOption("128", R.string.pl_q_128k),
    QualityOption("320", R.string.pl_q_320k),
    QualityOption("lossless", R.string.pl_q_lossless),
)

/** YouTube 音质档位：id 与移植栈 buildYouTubeQualityOptions 的 qualityKey 一致。 */
private val youtubeQualities = listOf(
    QualityOption("low", R.string.pl_q_low),
    QualityOption("medium", R.string.pl_q_medium),
    QualityOption("high", R.string.pl_q_high),
    QualityOption("very_high", R.string.pl_q_exhigh),
)

/** 播放倍速档位。 */
private val playbackSpeeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

private data class PlayerAction(
    @StringRes val title: Int,
    val icon: ImageVector,
    val detail: String? = null,
    val active: Boolean? = null,
    val enabled: Boolean = true,
    val run: () -> Unit,
)

@Composable
private fun PlayerActionGrid(actions: List<PlayerAction>, onDismiss: () -> Unit) {
    val pages = actions.chunked(8)
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HorizontalPager(state = pager, verticalAlignment = Alignment.Top) { page ->
            Column(Modifier.fillMaxWidth()) {
                pages[page].chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { action ->
                            val active = action.active == true
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                                    .semantics { action.active?.let { selected = it } }
                                    .clickable(enabled = action.enabled) {
                                        onDismiss()
                                        action.run()
                                    }
                                    .padding(horizontal = 2.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Box(
                                    Modifier.size(48.dp).background(
                                        if (active) colors.primary else colors.surfaceContainerHighest,
                                        if (AppTheme.miuix) RoundedCornerShape(16.dp) else CircleShape,
                                    ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(action.icon, null, tint = when {
                                        !action.enabled -> colors.onSurface.copy(alpha = 0.38f)
                                        active -> colors.onPrimary
                                        else -> colors.onSurface
                                    })
                                }
                                Text(
                                    stringResource(action.title), style = MaterialTheme.typography.labelMedium,
                                    textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    color = colors.onSurface.copy(alpha = if (action.enabled) 1f else 0.45f),
                                )
                                Text(
                                    action.detail.orEmpty(), style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (row.size < 4) Spacer(Modifier.weight((4 - row.size).toFloat()))
                    }
                }
            }
        }
        PlayerPageDots(pager.currentPage, pages.size) { scope.launch { pager.animateScrollToPage(it) } }
    }
}

@Composable
private fun PlayerChoiceSheet(
    title: String,
    labels: List<String>,
    selectedIndex: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text(title, Modifier.padding(12.dp), style = MaterialTheme.typography.titleLarge)
            labels.forEachIndexed { index, label ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .semantics { selected = index == selectedIndex }
                        .clickable { onSelect(index) }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, Modifier.weight(1f))
                    if (index == selectedIndex) Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun PlayerMoreMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    nav: NavController,
    song: Song,
    seedLyrics: List<LyricLine>,
    onLyricsChanged: () -> Unit,
    onReplaceAudio: () -> Unit,
    style: LyricStyle,
    onOpenLyricStyle: () -> Unit,
    onOpenLyrics: () -> Unit,
    onArtistClick: () -> Unit,
    floatingLyricEnabled: Boolean,
    onToggleFloatingLyric: () -> Unit,
    immersiveLyrics: Boolean,
    onToggleImmersive: () -> Unit,
) {
    val songSource = song.source
    var showQuality by remember { mutableStateOf(false) }
    var showSpeed by remember { mutableStateOf(false) }
    var showEditInfo by remember { mutableStateOf(false) }
    var showLyricMatch by remember { mutableStateOf(false) }
    var showMv by remember { mutableStateOf(false) }
    var showBiliCcSubtitle by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var showCastOutput by remember { mutableStateOf(false) }
    var showDlna by remember { mutableStateOf(false) }
    var mvResults by remember { mutableStateOf<List<Song>?>(null) }
    var localFavorite by remember(song.key) { mutableStateOf(AppGraph.store.isLocalFavorite(song.key)) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // 专辑：网易云直接进；其它源用歌名搜网易云专辑兜底
    fun openAlbum() {
        if (song.source == Source.NETEASE && song.albumId.isNotBlank()) {
            nav.navigate(Routes.album(song.albumId))
            return
        }
        if (song.albumName.isBlank()) {
            Toast.makeText(context, context.getString(R.string.pl_album_not_found), Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            val album = runCatching { NeteaseApi.searchAlbums(song.albumName, pageSize = 1) }
                .getOrNull()?.items?.firstOrNull()
            if (album != null && album.id.isNotBlank()) {
                nav.navigate(Routes.album(album.id))
            } else {
                Toast.makeText(context, context.getString(R.string.pl_album_not_found), Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(showMv) {
        if (showMv) {
            mvResults = null
            val items = runCatching {
                BiliApi.searchSongs("${song.name} ${song.artist} MV")
            }.getOrNull()?.items.orEmpty()
            mvResults = items
        }
    }

    val qualities = qualityOptionsFor(songSource)
    if (expanded) {
        ModalBottomSheet(onDismissRequest = onDismiss) {
            PlayerActionGrid(
                listOf(
                    PlayerAction(R.string.pl_quality, Icons.Filled.HighQuality, currentQualityLabel(songSource), enabled = qualities.isNotEmpty()) { showQuality = true },
                    PlayerAction(R.string.pl_speed, Icons.Filled.Speed, currentSpeedLabel()) { showSpeed = true },
                    PlayerAction(R.string.pl_sound_effect, Icons.Filled.GraphicEq) { nav.navigate(Routes.AUDIO_EFFECTS) },
                    PlayerAction(
                        title = if (localFavorite) R.string.pl_local_favorite_remove else R.string.pl_local_favorite,
                        icon = if (localFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        active = localFavorite,
                    ) {
                        if (localFavorite) {
                            AppGraph.store.removeLocalFavorite(song.key)
                            localFavorite = false
                            Toast.makeText(context, R.string.lib_local_favorite_removed, Toast.LENGTH_SHORT).show()
                        } else {
                            AppGraph.store.addLocalFavorite(song)
                            localFavorite = true
                            Toast.makeText(context, R.string.lib_local_favorite_added, Toast.LENGTH_SHORT).show()
                        }
                    },
                    PlayerAction(R.string.pl_sleep_timer, Icons.Filled.Timer) { showSleepTimer = true },
                    PlayerAction(R.string.pl_listen_together, Icons.Filled.Groups) { nav.navigate(Routes.LISTEN_TOGETHER) },
                    PlayerAction(R.string.pl_cast_output, Icons.Filled.Cast) { showCastOutput = true },
                    PlayerAction(R.string.pl_floating_lyric, Icons.Filled.Subtitles, active = floatingLyricEnabled, run = onToggleFloatingLyric),
                    PlayerAction(R.string.pl_immersive_lyrics, Icons.Filled.AutoAwesome, active = immersiveLyrics, run = onToggleImmersive),
                    PlayerAction(R.string.pl_lyric_style, Icons.Filled.FormatSize, styleSummary(style), run = onOpenLyricStyle),
                    PlayerAction(R.string.pl_artist, Icons.Filled.Person, run = onArtistClick),
                    PlayerAction(R.string.pl_album, Icons.Filled.Album, run = ::openAlbum),
                    PlayerAction(R.string.pl_mv, Icons.Filled.Movie) { showMv = true },
                    PlayerAction(R.string.pl_score, Icons.Filled.MusicNote, run = onOpenLyrics),
                    PlayerAction(R.string.pl_match_lyrics, Icons.Filled.Search) { showLyricMatch = true },
                    PlayerAction(R.string.pl_replace_audio, Icons.Filled.SwapHoriz, run = onReplaceAudio),
                    PlayerAction(R.string.pl_edit_info, Icons.Filled.Edit) { showEditInfo = true },
                ) + if (song.source == Source.BILIBILI) {
                    listOf(
                        PlayerAction(R.string.pl_cc_subtitle, Icons.Filled.ClosedCaption) {
                            showBiliCcSubtitle = true
                        },
                    )
                } else {
                    emptyList()
                },
                onDismiss,
            )
        }
    }
    if (showQuality) {
        PlayerChoiceSheet(
            stringResource(R.string.pl_quality),
            qualities.map { stringResource(it.label) },
            qualities.indexOfFirst { it.id == currentQualityId(songSource) },
            onDismiss = { showQuality = false },
        ) {
            showQuality = false
            applyQuality(songSource, qualities[it])
        }
    }
    if (showSpeed) {
        PlayerChoiceSheet(
            stringResource(R.string.pl_speed),
            playbackSpeeds.map { if (it % 1f == 0f) "${it.toInt()}x" else "${it}x" },
            playbackSpeeds.indexOfFirst { kotlin.math.abs(PlayerController.currentPlaybackRate() - it) < 0.01f },
            onDismiss = { showSpeed = false },
        ) {
            PlayerController.setPlaybackRate(playbackSpeeds[it])
            showSpeed = false
        }
    }

    if (showEditInfo) {
        EditSongInfoDialog(
            song = song,
            seedLyrics = seedLyrics,
            onLyricsChanged = onLyricsChanged,
            onDismiss = { showEditInfo = false },
        )
    }

    if (showLyricMatch) {
        LyricMatchDialog(
            song = song,
            onLyricsChanged = onLyricsChanged,
            onDismiss = { showLyricMatch = false },
        )
    }

    if (showMv) {
        AlertDialog(
            onDismissRequest = { showMv = false },
            title = { Text(stringResource(R.string.pl_mv_search_title)) },
            text = {
                val results = mvResults
                when {
                    results == null -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        InlineLoader(Modifier.size(20.dp))
                        Text(stringResource(R.string.pl_searching))
                    }
                    results.isEmpty() -> Text(stringResource(R.string.pl_mv_search_empty))
                    else -> LazyColumn(Modifier.heightIn(max = 320.dp)) {
                        itemsIndexed(results) { _, video ->
                            TextButton(
                                onClick = {
                                    showMv = false
                                    if (video.playId.isNotBlank()) {
                                        nav.navigate(Routes.biliVideo(video.playId, video.playSubId, video.name))
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(video.name, Modifier.fillMaxWidth(), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showMv = false }) { Text(stringResource(R.string.pl_cancel)) }
            },
        )
    }

    if (showSleepTimer) {
        SleepTimerDialog(onDismiss = { showSleepTimer = false })
    }

    if (showBiliCcSubtitle) {
        BiliCcSubtitleDialog(
            song = song,
            onDismiss = { showBiliCcSubtitle = false },
            onChanged = onLyricsChanged,
        )
    }

    if (showCastOutput) {
        CastOutputDialog(
            context = context,
            onDismiss = { showCastOutput = false },
            onOpenDlna = {
                showCastOutput = false
                showDlna = true
            },
        )
    }

    if (showDlna) {
        DlnaCastDialog(onDismiss = { showDlna = false })
    }
}

@Composable
private fun CastOutputDialog(
    context: Context,
    onDismiss: () -> Unit,
    onOpenDlna: () -> Unit,
) {
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val outputs = remember {
        runCatching { audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList() }
            .getOrDefault(emptyList())
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pl_cast_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(
                        R.string.pl_output_current,
                        stringResource(R.string.pl_output_default),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    stringResource(R.string.pl_output_devices),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                outputs.take(6).forEach { device ->
                    val name = device.productName?.toString()?.takeIf { it.isNotBlank() }
                        ?: context.getString(R.string.pl_output_unknown_device)
                    Text("• $name", style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    stringResource(R.string.pl_output_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider()
                TextButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(R.string.pl_output_settings),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Text(
                    stringResource(R.string.pl_cast_dlna),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = { onOpenDlna() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(R.string.pl_dlna_search),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                TextButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_CAST_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(R.string.pl_cast_system),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.pl_cancel)) }
        },
    )
}

private fun qualityOptionsFor(source: Source): List<QualityOption> = when (source) {
    Source.QQ -> qqQualities
    Source.KUWO -> kuwoQualities
    Source.MIGU -> emptyList()
    Source.KUGOU -> kugouQualities
    Source.BILIBILI -> biliQualities
    Source.NETEASE -> neteaseQualities
    Source.YOUTUBE -> youtubeQualities
    // 本机音乐直接播文件，没有取链画质可言
    Source.LOCAL -> emptyList()
}

private fun currentQualityId(source: Source): String = when (source) {
    Source.QQ -> AppGraph.store.qqQuality
    Source.KUWO -> AppGraph.store.kuwoQuality
    Source.MIGU -> ""
    Source.KUGOU -> AppGraph.store.kugouQuality
    Source.BILIBILI -> AppGraph.store.biliQuality
    Source.NETEASE -> AppGraph.store.playQuality
    Source.YOUTUBE -> AppGraph.store.youtubeQuality
    Source.LOCAL -> ""
}

/** 当前源选中的音质档位名；档位 label 是资源 id，这里转成当前语言的文案。 */
@Composable
private fun currentQualityLabel(source: Source): String {
    val id = currentQualityId(source)
    val label = qualityOptionsFor(source).firstOrNull { it.id == id }?.label
        ?: R.string.pl_q_default
    return stringResource(label)
}

private fun currentSpeedLabel(): String {
    val rate = PlayerController.currentPlaybackRate()
    return if (rate % 1f == 0f) "${rate.toInt()}x" else "${rate}x"
}

/** 写入对应源的音质设置；当前源取链的曲子立即重新解析。 */
private fun applyQuality(source: Source, option: QualityOption) {
    val store = AppGraph.store
    when (source) {
        Source.QQ -> store.qqQuality = option.id
        Source.KUWO -> store.kuwoQuality = option.id
        Source.MIGU -> Unit
        Source.KUGOU -> store.kugouQuality = option.id
        Source.BILIBILI -> store.biliQuality = option.id
        Source.NETEASE -> store.playQuality = option.id
        Source.YOUTUBE -> store.youtubeQuality = option.id
        // 本机音乐没有音质档位，这一支只是让 when 覆盖到它
        Source.LOCAL -> Unit
    }
    kotlinx.coroutines.MainScope().launch {
        runCatching { PlayerController.reapplyQuality() }
    }
}

// ================= 右下角客户端标识 =================

/**
 * 右下角小字：这首歌的播放链接实际来自哪个客户端。
 *
 * 跨源找音源后可能与曲目自身的源不同，此时额外标注「已切换」；
 * 命中本机缓存时标注「本地缓存」。
 */
@Composable
private fun SourceBadge(
    songSource: Source,
    resolvedSource: Source?,
    fromCache: Boolean,
    modifier: Modifier = Modifier,
) {
    // 还没取到链接时不显示，避免出现空白标签
    val source = resolvedSource ?: return

    val (label, note) = when {
        fromCache -> source.labelText() to stringResource(R.string.pl_source_cache)
        source != songSource -> source.labelText() to stringResource(R.string.pl_source_switched)
        else -> source.labelText() to null
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Row(
                Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Filled.GraphicEq,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    if (note == null) {
                        stringResource(R.string.pl_source_from, label)
                    } else {
                        stringResource(R.string.pl_source_from_note, label, note)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// ================= 歌词样式（字号 / 弯曲 / 光亮） =================

/**
 * 播放页歌词的外观档位，改完立即生效并落盘。
 *
 * 波浪与光亮只作用于**当前高亮的那一行**，其它行保持正常排版，
 * 免得整屏文字都在动，读不了。
 * [showTranslation] 管原文下面那行译文显不显示（译文来自歌词接口，不负责现翻）。
 */
internal data class LyricStyle(
    val fontSize: Float = 1f,
    val wave: Float = 0f,
    val glow: Float = 0f,
    val showTranslation: Boolean = true,
    val alignment: LyricAlignment = LyricAlignment.LEFT,
    val animate: Boolean = true,
    val nonActiveAlpha: Float = 0.68f,
    val activeScale: Float = 1f,
) {
    fun save(store: SessionStore) {
        store.lyricFontSize = fontSize
        store.lyricWave = wave
        store.lyricGlow = glow
        store.lyricShowTranslation = showTranslation
        store.lyricAlignment = alignment.prefValue
        store.lyricAnimate = animate
        store.lyricNonActiveAlpha = nonActiveAlpha
        store.lyricActiveScale = activeScale
    }

    companion object {
        fun load(store: SessionStore) = LyricStyle(
            fontSize = store.lyricFontSize,
            wave = store.lyricWave,
            glow = store.lyricGlow,
            showTranslation = store.lyricShowTranslation,
            alignment = LyricAlignment.fromPref(store.lyricAlignment),
            animate = store.lyricAnimate,
            nonActiveAlpha = store.lyricNonActiveAlpha,
            activeScale = store.lyricActiveScale,
        )
    }
}

/** 歌词在歌词区内的对齐方式；存入 store 的值是 [prefValue]。 */
internal enum class LyricAlignment(
    val prefValue: String,
    val horizontal: Alignment.Horizontal,
    val textAlign: TextAlign,
) {
    LEFT("left", Alignment.Start, TextAlign.Start),
    CENTER("center", Alignment.CenterHorizontally, TextAlign.Center),
    RIGHT("right", Alignment.End, TextAlign.End);

    companion object {
        fun fromPref(value: String): LyricAlignment =
            entries.firstOrNull { it.prefValue == value } ?: LEFT
    }
}

internal fun alignmentLabelRes(alignment: LyricAlignment): Int = when (alignment) {
    LyricAlignment.LEFT -> R.string.pl_lyric_align_left
    LyricAlignment.CENTER -> R.string.pl_lyric_align_center
    LyricAlignment.RIGHT -> R.string.pl_lyric_align_right
}

/** 菜单项右侧的摘要，例如「115% · 波浪 · 光亮」。 */
@Composable
private fun styleSummary(s: LyricStyle): String {
    val parts = mutableListOf("${(s.fontSize * 100).toInt()}%")
    if (s.wave > 0f) parts.add(stringResource(R.string.pl_style_wave))
    if (s.glow > 0f) parts.add(stringResource(R.string.pl_style_glow))
    return parts.joinToString(" · ")
}

/** 三个滑杆 + 实时预览。 */
/**
 * 编辑歌曲信息：改歌名 / 歌手 / 封面链接（参考 NeriPlayer 的编辑面板）。
 *
 * 保存后写进 [SessionStore] 并就地更新播放队列，播放页、迷你条、通知栏同步换新信息，
 * 播放不断、进度不动；三项都保持原值时按撤销处理，不留下编辑记录。
 * 「恢复原信息」还原的是**首次编辑前**源站给的值，不会把上一次的编辑当成原值。
 */
@Composable
internal fun EditSongInfoDialog(
    song: Song,
    seedLyrics: List<LyricLine>? = null,
    onLyricsChanged: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val saved = remember(song.key) { AppGraph.store.songInfoEdit(song.key) }
    var showLyricsEditor by remember(song.key) { mutableStateOf(false) }
    var showLyricMatch by remember(song.key) { mutableStateOf(false) }
    // 歌词是否已被手工编辑过（按钮右侧的状态提示）；读文件只在首次与编辑后各来一次
    var lyricsEdited by remember(song.key) { mutableStateOf(LyricEdits.read(song.key) != null) }

    // 原始信息：编辑过就取编辑记录里的 base*，否则就是当前值
    val baseName = (saved?.baseName ?: song.name).ifBlank { song.name }.trim()
    val baseArtist = (saved?.baseArtist ?: song.artist).ifBlank { song.artist }.trim()
    val baseCover = (saved?.baseCover ?: song.cover).ifBlank { song.cover }.trim()

    var name by remember(song.key) { mutableStateOf(song.name) }
    var artist by remember(song.key) { mutableStateOf(song.artist) }
    var cover by remember(song.key) { mutableStateOf(song.cover) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pl_edit_info)) },
        text = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        model = cover,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    )
                    Text(
                        stringResource(R.string.pl_edit_info_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                EditInfoField(R.string.pl_field_name, name, { name = it }, { name = baseName })
                EditInfoField(R.string.pl_field_artist, artist, { artist = it }, { artist = baseArtist })
                EditInfoField(R.string.pl_field_cover, cover, { cover = it }, { cover = baseCover })

                // 历史页只编辑元数据，歌词编辑需要播放页提供当前歌词。
                if (seedLyrics != null) {
                    OutlinedButton(
                        onClick = { showLyricsEditor = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.pl_edit_lyrics))
                        Spacer(Modifier.weight(1f, fill = true))
                        Text(
                            text = when {
                                lyricsEdited -> stringResource(R.string.pl_lyrics_edited)
                                seedLyrics.isEmpty() -> stringResource(R.string.pl_none)
                                else -> stringResource(R.string.pl_line_count, seedLyrics.size)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    OutlinedButton(
                        onClick = { showLyricMatch = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.pl_match_lyrics))
                        Spacer(Modifier.weight(1f, fill = true))
                        Text(
                            text = stringResource(R.string.pl_match_lyrics_desc),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            textAlign = TextAlign.End,
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        name = baseName
                        artist = baseArtist
                        cover = baseCover
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.pl_restore_info))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    commitSongInfoEdit(song, saved, name, artist, cover, baseName, baseArtist, baseCover)
                    onDismiss()
                },
            ) { Text(stringResource(R.string.pl_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.pl_cancel)) } },
    )

    // 歌词编辑器叠在信息面板之上，保存/恢复后由它负责让播放页重取歌词
    if (showLyricsEditor && seedLyrics != null) {
        LyricsEditorDialog(
            song = song,
            seedLines = seedLyrics,
            onLyricsChanged = {
                lyricsEdited = LyricEdits.read(song.key) != null
                onLyricsChanged()
            },
            onDismiss = { showLyricsEditor = false },
        )
    }

    // 「匹配歌词」叠在最上层：选中候选后同样写进 LyricEdits，播放页重取歌词
    if (showLyricMatch) {
        LyricMatchDialog(
            song = song,
            onLyricsChanged = {
                lyricsEdited = LyricEdits.read(song.key) != null
                onLyricsChanged()
            },
            onDismiss = { showLyricMatch = false },
        )
    }
}

/**
 * 歌词编辑器：把当前歌词摊成 LRC 文本给用户改，保存后立刻替换播放页正在显示的歌词。
 *
 * 存的是 LRC 原文（译文另起一行、与原文共用时间戳），存取见 [LyricEdits]；
 * 内容留空保存等于声明这首歌没有歌词，不再回落源站。
 */
@Composable
private fun LyricsEditorDialog(
    song: Song,
    seedLines: List<LyricLine>,
    onLyricsChanged: () -> Unit,
    onDismiss: () -> Unit,
) {
    // 已有编辑内容就用它，其次才是当前正在播的歌词
    var text by remember(song.key) {
        mutableStateOf(LyricEdits.read(song.key) ?: Parsers.toLrc(seedLines))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pl_edit_lyrics)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = stringResource(R.string.pl_lrc_label),
                    placeholder = stringResource(R.string.pl_lrc_placeholder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                )
                OutlinedButton(
                    onClick = {
                        LyricEdits.clear(song.key)
                        onLyricsChanged()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.pl_restore_lyrics))
                }
                Text(
                    stringResource(R.string.pl_lrc_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    LyricEdits.save(song.key, text)
                    onLyricsChanged()
                    onDismiss()
                },
            ) { Text(stringResource(R.string.pl_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.pl_cancel)) } },
    )
}

/** 「更换音频」要搜的源：所有在线源都搜——跨源匹配可能跳到任何一个，换也得哪个源都能选。 */
private val REPLACE_AUDIO_SOURCES = listOf(
    Source.NETEASE,
    Source.KUGOU,
    Source.BILIBILI,
    Source.QQ,
    Source.YOUTUBE,
)

/** 单源搜索超时：YouTube 走抓取可能偏慢，超时当没结果，不拖垮整次搜索。 */
private const val REPLACE_AUDIO_TIMEOUT_MS = 8_000L

/**
 * 「更换音频」：跨源匹配跳到错误的歌（现场版 / 翻唱 / 张冠李戴）时，
 * 从各平台搜索结果里挑一首对的，就地顶替队列当前位并从头播放（其余队列不动）。
 *
 * 关键字默认填当前曲的「歌名 歌手」，打开就自动搜一轮；各源并行、单源超时 8 秒，
 * 超时的源当作没结果，所有源全失败才报错。当前正在播的这条会从结果里剔掉——换它等于没换。
 *
 * 点选即交给 [onPick] 并随手关掉对话框；取链与播放在**屏幕层**的协程里跑
 * （PlayerScreen 挂载、用 PlayerScreen 的 scope 启动）——⋮ 菜单在取链时会因
 * state.resolving 切成指示圈而销毁，协程若挂在菜单上会被连带取消。
 */
@Composable
private fun ReplaceAudioDialog(
    song: Song,
    onPick: (Song) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var keyword by remember(song.key) {
        mutableStateOf(listOf(song.name, song.artist).filter { it.isNotBlank() }.joinToString(" "))
    }
    var searching by remember(song.key) { mutableStateOf(false) }
    var searched by remember(song.key) { mutableStateOf(false) }
    var error by remember(song.key) { mutableStateOf<String?>(null) }
    var results by remember(song.key) { mutableStateOf<List<Song>>(emptyList()) }

    fun search() {
        if (searching || keyword.isBlank()) return
        error = null
        searched = false
        results = emptyList()
        searching = true
        scope.launch {
            val outcomes = REPLACE_AUDIO_SOURCES.map { source ->
                async {
                    withTimeoutOrNull(REPLACE_AUDIO_TIMEOUT_MS) {
                        runCatching { CrossSourceMatch.search(source, keyword) }
                    }
                }
            }.awaitAll()
            if (outcomes.all { it == null || it.isFailure }) {
                val reason = outcomes.filterNotNull().firstOrNull()
                    ?.exceptionOrNull()?.message.orEmpty()
                NPLogger.w("ReplaceAudio", "搜索失败：$reason")
                error = context.getString(
                    R.string.pl_replace_audio_error,
                    reason.ifEmpty { "timeout" },
                )
                results = emptyList()
            } else {
                results = outcomes.filterNotNull()
                    .mapNotNull { it.getOrNull() }
                    .flatten()
                    .filterNot { it.key == song.key }
            }
            searched = true
            searching = false
        }
    }

    // 打开就按默认关键字搜一轮，省掉一次点按
    LaunchedEffect(song.key) { search() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pl_replace_audio)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.pl_replace_audio_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    label = stringResource(R.string.pl_replace_audio_keyword),
                    placeholder = stringResource(R.string.pl_match_keyword_hint),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedButton(
                    onClick = { search() },
                    enabled = !searching,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.pl_match_search))
                }

                when {
                    searching -> Row(verticalAlignment = Alignment.CenterVertically) {
                        InlineLoader(Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.pl_replace_audio_loading),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    error != null -> Text(
                        error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )

                    results.isEmpty() && searched -> Text(
                        stringResource(R.string.pl_replace_audio_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    else -> LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        itemsIndexed(results, key = { i, it -> "$i:${it.key}" }) { _, picked ->
                            ReplaceAudioResultRow(song = picked, onClick = {
                                // 立马换：点选即换、对话框随手关，取链播放在调用方协程里跑
                                onPick(picked)
                                onDismiss()
                            })
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.pl_cancel))
            }
        },
    )
}

/** 「更换音频」结果里的一条：标题 + 歌手 · 源 · 时长。 */
@Composable
private fun ReplaceAudioResultRow(song: Song, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
    ) {
        Text(
            song.name,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            listOf(
                song.artist.ifBlank { null },
                song.source.labelText(),
                song.durationMs.takeIf { it > 0 }?.let { formatDuration(it) },
            ).filterNotNull().joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 「匹配歌词」：把关键字丢给网易云 / 酷狗搜出多条候选，由用户挑一条对的替换当前歌词。
 *
 * 做的事和播放页自动取词一样（跨源找一首匹配的歌再下载它的 LRC + 译文），
 * 区别是**不替用户做决定**：自动匹配挑到现场版 / 翻唱时，这里可以自己点一条对的。
 * 选中即写进 [LyricEdits]（与手工编辑同一份存储），播放页立刻重取歌词，
 * 之后仍可在「编辑歌词」里继续改，或「恢复原歌词」回到源站。
 */
@Composable
private fun LyricMatchDialog(
    song: Song,
    onLyricsChanged: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var keyword by remember(song.key) {
        mutableStateOf(listOf(song.name, song.artist).filter { it.isNotBlank() }.joinToString(" "))
    }
    var platforms by remember(song.key) { mutableStateOf(LyricMatchSource.entries.toSet()) }
    var searching by remember(song.key) { mutableStateOf(false) }
    var searched by remember(song.key) { mutableStateOf(false) }
    var error by remember(song.key) { mutableStateOf<String?>(null) }
    var results by remember(song.key) { mutableStateOf<List<LyricCandidate>>(emptyList()) }

    fun search() {
        if (searching) return
        if (platforms.isEmpty()) {
            error = context.getString(R.string.pl_match_no_source)
            return
        }
        error = null
        searched = false
        results = emptyList()
        searching = true
        scope.launch {
            val found = runCatching {
                LyricMatch.search(song, keyword, LyricMatchSource.entries.filter { it in platforms })
            }.onFailure {
                NPLogger.w("LyricMatch", "匹配失败：${it.message}")
                error = context.getString(R.string.pl_match_error, it.message.orEmpty())
            }.getOrNull().orEmpty()
            results = found
            searched = true
            searching = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pl_match_lyrics)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    label = stringResource(R.string.pl_match_keyword),
                    placeholder = stringResource(R.string.pl_match_keyword_hint),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Column {
                    Text(
                        stringResource(R.string.pl_match_platforms),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LyricMatchSource.entries.forEach { source ->
                        val checked = source in platforms
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    platforms = if (checked) platforms - source else platforms + source
                                },
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { on -> platforms = if (on) platforms + source else platforms - source },
                            )
                            Text(matchSourceLabel(source), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                OutlinedButton(
                    onClick = { search() },
                    enabled = !searching,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.pl_match_search))
                }

                when {
                    searching -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        InlineLoader(Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.pl_match_loading),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    error != null -> Text(
                        error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )

                    // 还没搜过：先说明这一步要干什么
                    !searched -> Text(
                        stringResource(R.string.pl_match_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    results.isEmpty() -> Text(
                        stringResource(R.string.pl_match_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    else -> LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        itemsIndexed(results, key = { i, it -> "$i:${it.identity}" }) { _, candidate ->
                            LyricMatchResultRow(candidate = candidate, onClick = {
                                LyricEdits.save(song.key, Parsers.toLrc(candidate.lines))
                                onLyricsChanged()
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.pl_match_applied),
                                    Toast.LENGTH_SHORT,
                                ).show()
                                onDismiss()
                            })
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.pl_cancel)) } },
    )
}

/** 「匹配歌词」候选列表里的一条：标题 + 歌手 + 来源 / 时长差 / 置信度 / 行数。 */
@Composable
private fun LyricMatchResultRow(candidate: LyricCandidate, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
    ) {
        Text(
            candidate.title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            candidate.artist.ifBlank { stringResource(R.string.pl_none) },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 2.dp),
        ) {
            MatchTag(matchSourceLabel(candidate.source), primary = true)
            MatchTag(
                stringResource(R.string.pl_match_score, candidate.score),
                primary = false,
            )
            MatchTag(
                stringResource(
                    when (candidate.confidence) {
                        LyricConfidence.HIGH -> R.string.pl_match_confidence_high
                        LyricConfidence.MEDIUM -> R.string.pl_match_confidence_medium
                        LyricConfidence.LOW -> R.string.pl_match_confidence_low
                    },
                ),
                primary = false,
            )
        }
        // 换行放第二排：弹窗正文宽度有限，一行塞不下来源 / 分数 / 置信度 / 时长差 / 行数
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 2.dp),
        ) {
            candidate.durationDeltaMs?.let { delta ->
                Text(
                    stringResource(R.string.pl_match_duration_delta, formatDuration(delta)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                stringResource(R.string.pl_line_count, "${candidate.lines.size}"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (candidate.translatedLines > 0) {
                Text(
                    stringResource(R.string.pl_match_has_translation),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/** 候选行里的小标签。 */
@Composable
private fun MatchTag(text: String, primary: Boolean) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = if (primary) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
    )
}

/** 平台名，取自字符串资源。 */
@Composable
private fun matchSourceLabel(source: LyricMatchSource): String = stringResource(
    when (source) {
        LyricMatchSource.NETEASE -> R.string.pl_match_source_netease
        LyricMatchSource.KUGOU -> R.string.pl_match_source_kugou
        LyricMatchSource.QQ -> R.string.pl_match_source_qq
    },
)

/** 编辑面板里的单行输入框，右侧图标一键还原该项的原值。 */
@Composable
private fun EditInfoField(
    @StringRes label: Int,
    value: String,
    onValueChange: (String) -> Unit,
    onRestore: () -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = stringResource(label),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        trailingIcon = {
            IconButton(onClick = onRestore) {
                Icon(
                    Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.pl_restore_field, stringResource(label)),
                )
            }
        },
    )
}

/**
 * 打开这条投稿。先试 B 站的自定义 scheme（没装 App 这一步就会失败），
 * 再退回 https 直链（装了由应用链接拉起 App，没装就进浏览器）；都没有时提示。
 *
 * [BiliUpScreen][top.aryun.cloudmusic.ui.screen.BiliUpScreen] 的播放方式选择里也复用它，
 * 故放宽为 internal，避免在两处各抄一份兜底逻辑。
 */
internal fun openBilibiliVideo(context: Context, bvid: String) {
    val urls = listOf(
        "bilibili://www.bilibili.com/video/$bvid",
        "https://www.bilibili.com/video/$bvid",
    )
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

/**
 * 在 B 站 App / 浏览器里打开某个直播间。
 * 与 [openBilibiliVideo] 同一套兜底：先试 `bilibili://live/<房间号>`，再退回网页链接。
 */
internal fun openBilibiliLive(context: Context, roomId: Long) {
    val urls = listOf(
        "bilibili://live/$roomId",
        "https://live.bilibili.com/$roomId",
    )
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

/**
 * 在 B 站 App / 浏览器里打开某位 UP 主的主页。
 * 与 [openBilibiliVideo] 同一套兜底：先试自定义 scheme，再退回 https 空间页。
 */
internal fun openBilibiliSpace(context: Context, mid: Long) {
    val urls = listOf(
        "bilibili://space/$mid",
        "https://space.bilibili.com/$mid",
    )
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

/** 落库并刷新当前队列；歌名留空时回退原名，避免出现空白标题。 */
private fun commitSongInfoEdit(
    song: Song,
    saved: SongInfoEdit?,
    name: String,
    artist: String,
    cover: String,
    baseName: String,
    baseArtist: String,
    baseCover: String,
) {
    val finalName = name.trim().ifBlank { baseName }
    val finalArtist = artist.trim()
    val finalCover = cover.trim()
    val unchanged = finalName == baseName && finalArtist == baseArtist && finalCover == baseCover
    AppGraph.store.saveSongInfoEdit(
        song.key,
        if (unchanged) {
            null
        } else {
            SongInfoEdit(
                name = finalName,
                artist = finalArtist,
                cover = finalCover,
                baseName = baseName,
                baseArtist = baseArtist,
                baseCover = baseCover,
            )
        },
    )
    PlayerController.applySongInfoEdit(
        song.copy(name = finalName, artist = finalArtist, cover = finalCover),
    )
}

@Composable
private fun LyricStyleDialog(
    style: LyricStyle,
    onStyleChange: (LyricStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pl_lyric_style)) },
        text = {
            Column {
                StyleSlider(
                    label = stringResource(R.string.pl_lyric_font_size),
                    valueLabel = "${(style.fontSize * 100).toInt()}%",
                    value = style.fontSize,
                    range = SessionStore.LYRIC_FONT_MIN..SessionStore.LYRIC_FONT_MAX,
                ) { onStyleChange(style.copy(fontSize = it)) }

                Text(
                    stringResource(R.string.pl_lyric_alignment),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LyricAlignment.entries.forEach { alignment ->
                        FilterChip(
                            selected = style.alignment == alignment,
                            onClick = { onStyleChange(style.copy(alignment = alignment)) },
                            label = {
                                Text(stringResource(alignmentLabelRes(alignment)))
                            },
                        )
                    }
                }

                StyleSlider(
                    label = stringResource(R.string.pl_wave_amount),
                    valueLabel = "${(style.wave * 100).toInt()}%",
                    value = style.wave,
                    range = 0f..1f,
                ) { onStyleChange(style.copy(wave = it)) }

                StyleSlider(
                    label = stringResource(R.string.pl_glow_amount),
                    valueLabel = "${(style.glow * 100).toInt()}%",
                    value = style.glow,
                    range = 0f..1f,
                ) { onStyleChange(style.copy(glow = it)) }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onStyleChange(style.copy(showTranslation = !style.showTranslation)) }
                        .padding(top = 4.dp),
                ) {
                    Icon(
                        Icons.Filled.Translate,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.pl_show_translation),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.weight(1f),
                    )
                    ExpressiveSwitch(
                        checked = style.showTranslation,
                        onCheckedChange = { onStyleChange(style.copy(showTranslation = it)) },
                    )
                }

                Spacer(Modifier.height(8.dp))
                LyricLineView(
                    line = LyricLine(0L, "Yesterday once more", "昨日重现"),
                    active = true,
                    style = style,
                    onClick = {},
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.pl_done)) } },
        dismissButton = {
            TextButton(onClick = { onStyleChange(LyricStyle()) }) { Text(stringResource(R.string.pl_restore_default)) }
        },
    )
}

@Composable
internal fun StyleSlider(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.width(72.dp),
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.weight(1f),
        )
        Text(
            valueLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.width(56.dp),
        )
    }
}

/** 歌词列表里的一行：原文 + 中文译文 + 字号缩放，高亮行可加波浪与光亮。 */
@Composable
internal fun LyricLineView(
    line: LyricLine,
    active: Boolean,
    style: LyricStyle,
    onClick: () -> Unit,
) {
    val density = LocalDensity.current
    // 光亮强度只对当前行生效
    val glow = if (active) style.glow else 0f
    val baseColor = if (active) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val color = if (glow > 0f) lerp(baseColor, Color.White, 0.4f * glow) else baseColor
    val textStyle = if (glow > 0f) {
        TextStyle(
            shadow = Shadow(
                // Shadow 的 blurRadius 单位是像素，这里按 14dp 换算
                color = Color.White.copy(alpha = 0.25f + 0.5f * glow),
                blurRadius = with(density) { 14.dp.toPx() } * glow,
            ),
        )
    } else {
        TextStyle.Default
    }

    val animationSpec = if (style.animate) tween<Float>(260) else snap()
    val lineAlpha by animateFloatAsState(
        targetValue = if (active) 1f else style.nonActiveAlpha,
        animationSpec = animationSpec,
        label = "lyricLineAlpha",
    )
    val sizeFactor by animateFloatAsState(
        targetValue = if (active) style.activeScale * (19f / 15f) else 1f,
        animationSpec = animationSpec,
        label = "lyricLineScale",
    )
    val size = 15.sp * style.fontSize * sizeFactor
    val weight = if (active) FontWeight.Bold else FontWeight.Normal

    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = lineAlpha }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onClick() },
        horizontalAlignment = style.alignment.horizontal,
    ) {
        if (active && style.wave > 0f) {
            WavyText(
                text = line.text,
                fontSize = size,
                fontWeight = weight,
                color = color,
                style = textStyle,
                wave = style.wave,
                textAlign = style.alignment.textAlign,
            )
        } else {
            Text(
                line.text,
                fontSize = size,
                fontWeight = weight,
                color = color,
                textAlign = style.alignment.textAlign,
                modifier = Modifier.fillMaxWidth(),
                style = textStyle,
            )
        }

        // 译文开关关掉时整段不渲染（不是调透明度），免得留一截空白
        if (style.showTranslation) {
            line.translation?.let { translation ->
                Spacer(Modifier.height(2.dp))
                Text(
                    translation,
                    fontSize = size * 0.78f,
                    fontWeight = FontWeight.Normal,
                    color = color.copy(alpha = if (active) 0.9f else 0.72f),
                    textAlign = style.alignment.textAlign,
                    modifier = Modifier.fillMaxWidth(),
                    style = textStyle,
                )
            }
        }
    }
}

/** 每个字符走正弦波的相位步长（弧度）；7 个字一个完整波形。 */
private const val WAVE_STEP_RAD = (2.0 * Math.PI / 7.0).toFloat()

/**
 * 沿正弦波排布的一行字。
 *
 * 逐字 `graphicsLayer` 只改 `translationY`，相位由无限动画推进；动画值在
 * layer 块里读，只重绘图层不重组。波形随时间缓慢游走，看起来是在「起伏」。
 */
@Composable
private fun WavyText(
    text: String,
    fontSize: TextUnit,
    fontWeight: FontWeight,
    color: Color,
    style: TextStyle,
    wave: Float,
    textAlign: TextAlign,
    modifier: Modifier = Modifier,
) {
    if (text.isEmpty()) return
    val phase = rememberInfiniteTransition(label = "lyricWave").animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(3200, easing = LinearEasing)),
        label = "lyricWavePhase",
    )
    val amplitude = 14.dp * wave
    val chars = remember(text) { text.toList() }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = when (textAlign) {
            TextAlign.Start -> Arrangement.Start
            TextAlign.End -> Arrangement.End
            else -> Arrangement.Center
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        chars.forEachIndexed { index, ch ->
            Text(
                text = ch.toString(),
                fontSize = fontSize,
                fontWeight = fontWeight,
                color = color,
                style = style,
                modifier = Modifier.graphicsLayer {
                    translationY = amplitude.toPx() * sin(index * WAVE_STEP_RAD - phase.value)
                },
            )
        }
    }
}
