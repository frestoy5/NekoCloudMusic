package top.aryun.cloudmusic.ui.components

import android.os.SystemClock
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import top.aryun.cloudmusic.ui.theme.AppTheme
import top.aryun.cloudmusic.R
import androidx.compose.ui.res.stringArrayResource
import top.yukonga.miuix.kmp.basic.PullToRefresh
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import top.aryun.cloudmusic.core.cache.PAGE_CACHE_FRESH_MS
import top.aryun.cloudmusic.core.cache.rememberPageCache

/**
 * 首屏和手动刷新共用请求，但只有后者保留已显示的内容和滚动位置。
 *
 * [cached] / [stale] 是进入页面时从页面缓存读到的状态：
 *  - cached 且有数据 → [initialLoading] 直接为 false，先展示缓存内容；
 *  - cached 但过了新鲜期 → 首屏不发转圈，后台静默刷新（stale-while-revalidate）。
 */
@Stable
internal class PageRefreshState(
    initialLoading: Boolean = true,
    internal val cached: Boolean = false,
    internal val stale: Boolean = false,
) {
    var initialLoading by mutableStateOf(initialLoading)
        private set
    var refreshing by mutableStateOf(false)
        private set
    internal var revision by mutableIntStateOf(0)
        private set

    fun refresh() {
        if (initialLoading || refreshing) return
        refreshing = true
        revision++
    }

    internal fun finish() {
        initialLoading = false
        refreshing = false
    }
}

/**
 * 页面加载状态的统一入口（自带页面缓存）：
 *  - 第一次进页面：正常首屏加载（全屏 loading），加载完成后记下时间；
 *  - 新鲜期内再进页面：直接跳过请求，页面用 `cache.state(...)` 里留着的旧数据渲染；
 *  - 过了新鲜期再进页面：不转圈，先展示旧数据并静默刷新（失败也保留旧数据）；
 *  - 下拉 / 点刷新按钮：照常强制请求。
 *
 * [keys] 同时决定"哪份缓存"：同一页面里按分类 / 搜索词 / 日期切换时，各 key 各自的加载记录互不影响。
 */
@Composable
internal fun rememberPageRefresh(
    vararg keys: Any?,
    load: suspend CoroutineScope.(manual: Boolean) -> Unit,
): PageRefreshState {
    val cache = rememberPageCache()
    val state = remember(*keys) {
        val age = cache.ageMs(*keys)
        val cached = age != null
        PageRefreshState(
            initialLoading = !cached,
            cached = cached,
            stale = !cached || age!! >= PAGE_CACHE_FRESH_MS,
        )
    }
    LaunchedEffect(state, state.revision) {
        val manual = state.refreshing
        val started = SystemClock.elapsedRealtime()
        try {
            // 命中新鲜缓存：直接用页面缓存的旧数据，既不出全屏 loading 也不再发请求。
            if (!manual && state.cached && !state.stale) return@LaunchedEffect
            // 冷启动首进走 load(false)；手动刷新与"旧数据静默刷新"都按保留现有内容处理，
            // 免得把刚展示出来的缓存内容先清空、闪一下空态再等网络回来。
            load(manual || state.cached)
            // 页面中途被切走时协程会被取消，此时 load 里的 runCatching 可能已经吞掉取消异常并写了半截数据：
            // 必须在这里确认协程还活着才能记为"已加载"，否则下次进来会直接命中一份不完整/带取消报错的缓存。
            currentCoroutineContext().ensureActive()
            cache.markLoaded(*keys)
            // 本地数据可能在一帧内读完，给由按钮触发的顶部指示器留出入场时间。
            if (manual) delay(450L - (SystemClock.elapsedRealtime() - started))
        } finally {
            state.finish()
        }
    }
    return state
}

@Composable
internal fun RefreshPage(
    refresh: PageRefreshState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showInitialLoader: Boolean = refresh.initialLoading,
    topPadding: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (showInitialLoader) {
        Loading(modifier.padding(top = topPadding))
        return
    }
    ExpressiveRefreshBox(
        isRefreshing = refresh.refreshing,
        onRefresh = refresh::refresh,
        modifier = modifier.fillMaxSize().padding(top = if (AppTheme.miuix) 0.dp else topPadding),
        enabled = enabled && !refresh.initialLoading,
    ) {
        // 空态和错误页没有可滚动子项，仍要把未消费的下拉距离交给父层。
        Column(
            Modifier.fillMaxSize().scrollable(
                state = rememberScrollableState { 0f },
                orientation = Orientation.Vertical,
                enabled = enabled,
            ),
            content = content,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ExpressiveRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    if (AppTheme.miuix) {
        val bar = LocalMiuixTopBar.current
        if (enabled || isRefreshing) {
            PullToRefresh(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = modifier,
                contentPadding = bar?.padding ?: PaddingValues(0.dp),
                topAppBarScrollBehavior = bar?.scroll,
                refreshTexts = stringArrayResource(R.array.refresh_states).toList(),
            ) {
                Box(Modifier.fillMaxSize(), content = content)
            }
        } else Box(modifier.miuixPageScroll(), content = content)
        return
    }
    val pull = rememberPullToRefreshState()
    PullToRefreshBox(
        modifier = modifier,
        state = pull,
        isRefreshing = isRefreshing,
        enabled = enabled,
        onRefresh = onRefresh,
        indicator = {
            PullToRefreshDefaults.LoadingIndicator(
                state = pull,
                isRefreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        },
        content = content,
    )
}

@Composable
internal fun RefreshList(
    refresh: PageRefreshState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    topPadding: Dp = miuixTopPadding(),
    showInitialLoader: Boolean = refresh.initialLoading,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: LazyListScope.() -> Unit,
) {
    RefreshPage(refresh, modifier, enabled, showInitialLoader = showInitialLoader, topPadding = topPadding) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = state,
            contentPadding = if (AppTheme.miuix) contentPadding + PaddingValues(top = topPadding) else contentPadding,
            verticalArrangement = verticalArrangement,
            horizontalAlignment = horizontalAlignment,
            content = content,
        )
    }
}

/** WebView、视频等自行处理手势的内容，只显示按钮触发的同款顶部指示器。 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ManualRefreshIndicator(refreshing: Boolean, modifier: Modifier = Modifier) {
    val pull = rememberPullToRefreshState()
    if (AppTheme.miuix) {
        if (refreshing) InlineLoader(modifier)
        return
    }
    LaunchedEffect(refreshing) {
        if (refreshing) pull.animateToThreshold() else pull.animateToHidden()
    }
    PullToRefreshDefaults.LoadingIndicator(
        state = pull,
        isRefreshing = refreshing,
        modifier = modifier,
    )
}
