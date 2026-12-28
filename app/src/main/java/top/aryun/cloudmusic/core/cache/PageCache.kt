package top.aryun.cloudmusic.core.cache

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.LinkedHashMap
import java.util.concurrent.atomic.AtomicInteger

/** 页面缓存的默认新鲜期：5 分钟内再进同一页面直接用缓存，不重新请求。 */
const val PAGE_CACHE_FRESH_MS: Long = 5 * 60 * 1000L

/**
 * 页面级内存缓存（进程内有效，进程被杀即清空）。
 *
 * 目的：切走再回来 / 进详情再返回时，页面不必每次都转圈重新拉数据。
 * 两件事分开存：
 *  - [state]：页面里的数据状态（列表、详情、分页游标……）挂在组合之外，离开页面再回来直接拿回同一份数据；
 *  - [markLoaded] / [ageMs]：每个「页面 + 刷新 key」最近一次加载完成的时间，供 `rememberPageRefresh`
 *    判断该页是新鲜（跳过请求）、过期（先展示旧数据再静默刷新）还是从没加载过（正常首屏加载）。
 *
 * 两类都带容量上限（LRU），长期浏览大量详情页也不会无限涨内存。
 * 不做落盘：各接口的数据结构、账号态各不相同，落盘很容易出现串号 / 脏数据，需要离线可看的页面各自已有离线缓存。
 */
object PageCache {
    private const val MAX_STATES = 600
    private const val MAX_PAGES = 96

    private val states = object : LinkedHashMap<String, MutableState<*>>(64, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, MutableState<*>>?,
        ): Boolean = size > MAX_STATES
    }

    private val loadedAt = object : LinkedHashMap<String, Long>(32, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, Long>?,
        ): Boolean = size > MAX_PAGES
    }

    @Suppress("UNCHECKED_CAST")
    fun <T> state(key: String, initial: () -> T): MutableState<T> = synchronized(states) {
        (states[key] as MutableState<T>?)
            ?: mutableStateOf(initial()).also { states[key] = it }
    }

    fun hasState(key: String): Boolean = synchronized(states) { states.containsKey(key) }

    /** 记录某个 loadKey 最近一次加载完成的时间。 */
    fun markLoaded(loadKey: String, at: Long = SystemClock.elapsedRealtime()) {
        synchronized(loadedAt) { loadedAt[loadKey] = at }
    }

    /** loadKey 距上次加载完成过了多少毫秒；从没加载过返回 null。 */
    fun ageMs(loadKey: String): Long? = synchronized(loadedAt) { loadedAt[loadKey] }?.let {
        SystemClock.elapsedRealtime() - it
    }

    /** 清空全部页面缓存（退出登录 / 切换账号时调用，避免把上一个账号的数据带进来）。 */
    fun clear() {
        synchronized(states) { states.clear() }
        synchronized(loadedAt) { loadedAt.clear() }
    }
}

/** 当前页面的缓存 key 前缀，由 [PageCacheHost] 提供；不在 Host 里时为 null（不跨页面保留）。 */
val LocalPageCacheKey = staticCompositionLocalOf<String?> { null }

/** 给一页包上缓存命名空间：`key` 必须能唯一标识这一页（例如 `"album/$id"`、`"home"`）。 */
@Composable
fun PageCacheHost(key: String, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPageCacheKey provides key, content = content)
}

/**
 * 页面缓存作用域：页面里用 [state] 声明数据状态，用 [loadKey] / [ageMs] / [markLoaded] 管理刷新时间。
 *
 * 没有 [PageCacheHost] 包住时自动退化成普通 `remember`（局部 Map），行为与改造前完全一致。
 */
@Stable
class PageCacheScope internal constructor(private val pageKey: String?) {

    private val fallbackId: String =
        if (pageKey == null) "local#${fallbackSeq.incrementAndGet()}" else pageKey

    private val local = HashMap<String, MutableState<*>>()

    /**
     * 取（或创建）一个挂在页面缓存上的状态。同一页面内 [names] 拼起来必须唯一；
     * 数据依赖筛选条件（分类 / 搜索词 / 日期等）时把条件一并放进 [names]，
     * 这样不同条件下缓存互不覆盖、切回来也不会串数据。
     */
    @Suppress("UNCHECKED_CAST")
    fun <T> state(vararg names: Any?, initial: () -> T): MutableState<T> {
        val name = join(names)
        if (pageKey == null) {
            return local.getOrPut(name) { mutableStateOf(initial()) } as MutableState<T>
        }
        return PageCache.state("$pageKey/$name", initial)
    }

    /** 该状态是否已经存在（页面首次进入 vs 之前访问过），用于决定 loading 之类瞬态标志的初值。 */
    fun has(vararg names: Any?): Boolean {
        val name = join(names)
        return if (pageKey == null) local.containsKey(name) else PageCache.hasState("$pageKey/$name")
    }

    /** 某组刷新 key 对应的加载记录名（与 [rememberPageRefresh] 内部使用的一致）。 */
    fun loadKey(vararg keys: Any?): String = "$fallbackId/@${keys.joinToString("|") { it?.toString() ?: "-" }}"

    fun ageMs(vararg keys: Any?): Long? = PageCache.ageMs(loadKey(*keys))

    fun markLoaded(vararg keys: Any?) = PageCache.markLoaded(loadKey(*keys))

    private fun join(names: Array<out Any?>): String =
        names.joinToString("/") { it?.toString() ?: "-" }

    private companion object {
        val fallbackSeq = AtomicInteger(0)
    }
}

@Composable
fun rememberPageCache(): PageCacheScope {
    val key = LocalPageCacheKey.current
    return remember(key) { PageCacheScope(key) }
}
