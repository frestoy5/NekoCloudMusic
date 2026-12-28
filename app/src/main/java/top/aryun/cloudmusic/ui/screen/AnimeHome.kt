package top.aryun.cloudmusic.ui.screen

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.bangumi.BangumiApi
import top.aryun.cloudmusic.core.bangumi.BangumiSubject
import top.aryun.cloudmusic.ui.Routes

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

    var category by remember { mutableIntStateOf(0) }
    var items by remember { mutableStateOf<List<BangumiSubject>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }

    LaunchedEffect(category, refresh) {
        loading = true
        error = null
        items = emptyList()
        runCatching {
            BangumiApi.search(
                keyword = "",
                tag = animeCategories[category].tag,
                sort = "heat",
                limit = 30,
            )
        }.onSuccess { items = it }
            .onFailure { error = it.message ?: "Bangumi" }
        loading = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.bangumi_home_title),
                        fontWeight = FontWeight.Bold,
                    )
                },
                actions = {
                    IconButton(onClick = { nav.navigate(Routes.SCHEDULE) }) {
                        Icon(
                            Icons.Filled.CalendarMonth,
                            contentDescription = stringResource(R.string.bangumi_schedule_title),
                        )
                    }
                    IconButton(onClick = { refresh++ }) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.bangumi_retry))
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
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                animeCategories.forEachIndexed { index, cat ->
                    FilterChip(
                        selected = category == index,
                        onClick = { category = index },
                        label = { Text(stringResource(cat.label)) },
                    )
                }
            }
            when {
                loading && items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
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
                    TextButton(onClick = { refresh++ }) { Text(stringResource(R.string.bangumi_retry)) }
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
