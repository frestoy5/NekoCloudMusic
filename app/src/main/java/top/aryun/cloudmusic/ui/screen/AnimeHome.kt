package top.aryun.cloudmusic.ui.screen

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.IconButton
import androidx.compose.material3.MaterialTheme
import top.aryun.cloudmusic.ui.widgets.Scaffold
import androidx.compose.material3.Text
import top.aryun.cloudmusic.ui.widgets.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.bangumi.BangumiApi
import top.aryun.cloudmusic.core.bangumi.BangumiSubject
import top.aryun.cloudmusic.ui.Routes
import top.aryun.cloudmusic.ui.components.ChoiceStrip
import top.aryun.cloudmusic.ui.components.RefreshPage
import top.aryun.cloudmusic.core.cache.rememberPageCache
import top.aryun.cloudmusic.ui.components.rememberPageRefresh

private data class AnimeCategory(
    @StringRes val label: Int,
    val tag: String,
)

private val animeCategories = listOf(
    AnimeCategory(R.string.bangumi_cat_hot, ""),
    AnimeCategory(R.string.bangumi_cat_daily, "日常"),
    AnimeCategory(R.string.bangumi_cat_original, "原创"),
    AnimeCategory(R.string.bangumi_cat_school, "校园"),
    AnimeCategory(R.string.bangumi_cat_comedy, "搞笑"),
    AnimeCategory(R.string.bangumi_cat_fantasy, "奇幻"),
    AnimeCategory(R.string.bangumi_cat_yuri, "百合"),
    AnimeCategory(R.string.bangumi_cat_romance, "恋爱"),
    AnimeCategory(R.string.bangumi_cat_mystery, "悬疑"),
    AnimeCategory(R.string.bangumi_cat_hotblood, "热血"),
    AnimeCategory(R.string.bangumi_cat_harem, "后宫"),
    AnimeCategory(R.string.bangumi_cat_mecha, "机战"),
    AnimeCategory(R.string.bangumi_cat_emotion, "情感"),
    AnimeCategory(R.string.bangumi_cat_idol, "偶像"),
    AnimeCategory(R.string.bangumi_cat_healing, "治愈"),
    AnimeCategory(R.string.bangumi_cat_isekai, "异世界"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnimeHomeScreen(nav: NavController) {
    val store = AppGraph.bangumiStore
    val settingsRev by store.settingsRevision.collectAsStateWithLifecycle()
    val columns = remember(settingsRev) { store.gridColumns }
    val showRating = remember(settingsRev) { store.showRating }

    val cache = rememberPageCache()
    var category by cache.state("category") { 0 }
    // 列表 / 错误按分类分开缓存：0 号分类和 1 号分类的内容互不覆盖
    var items by cache.state("items", category) { emptyList<BangumiSubject>() }
    var error by cache.state<String?>("error", category) { null }
    val refresh = rememberPageRefresh(category) { manual ->
        error = null
        if (!manual) items = emptyList()
        runCatching {
            BangumiApi.search(
                keyword = "",
                tag = animeCategories[category].tag,
                sort = "heat",
                limit = 30,
            )
        }.onSuccess { items = it }
            .onFailure { error = it.message ?: "Bangumi" }
    }

    Scaffold(
        topBar = {
            MainSearchBar(
                nav = nav,
                actions = {
                    IconButton(onClick = { nav.navigate(Routes.SCHEDULE) }) {
                        Icon(Icons.Filled.CalendarMonth, stringResource(R.string.bangumi_schedule_title))
                    }
                    IconButton(onClick = refresh::refresh) {
                        Icon(Icons.Filled.Refresh, stringResource(R.string.lib_refresh))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            ChoiceStrip(
                labels = animeCategories.map { stringResource(it.label) },
                selectedIndex = category,
                onSelect = { category = it },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            RefreshPage(refresh) {
                when {
                    error != null && items.isEmpty() -> Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            stringResource(R.string.bangumi_error, error.orEmpty()),
                            color = MaterialTheme.colorScheme.error,
                        )
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = refresh::refresh) { Text(stringResource(R.string.bangumi_retry)) }
                    }
                    items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.bangumi_empty))
                    }
                    else -> BangumiGrid(
                        items = items,
                        columns = columns,
                        showRating = showRating,
                        modifier = Modifier.weight(1f),
                        onClick = { nav.navigate(Routes.bangumi(it.id)) },
                    )
                }
            }
        }
    }
}
