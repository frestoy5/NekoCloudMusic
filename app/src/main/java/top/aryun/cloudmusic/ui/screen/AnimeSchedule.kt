package top.aryun.cloudmusic.ui.screen

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import top.aryun.cloudmusic.ui.widgets.FilterChip
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.IconButton
import androidx.compose.material3.MaterialTheme
import top.aryun.cloudmusic.ui.widgets.ModalBottomSheet
import top.aryun.cloudmusic.ui.widgets.Surface
import androidx.compose.material3.Text
import top.aryun.cloudmusic.ui.widgets.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.bangumi.BangumiApi
import top.aryun.cloudmusic.core.bangumi.BangumiSubject
import top.aryun.cloudmusic.ui.Routes
import java.util.Calendar
import top.aryun.cloudmusic.ui.components.ExpressivePageScaffold
import top.aryun.cloudmusic.ui.components.RefreshPage
import top.aryun.cloudmusic.ui.components.SegmentedGroup
import top.aryun.cloudmusic.ui.components.SettingBlockItem
import top.aryun.cloudmusic.ui.components.SettingNavWidget
import top.aryun.cloudmusic.ui.components.SegmentedListItemBox
import top.aryun.cloudmusic.ui.components.miuixTopPadding
import top.aryun.cloudmusic.ui.components.LocalSegmentedItemShape
import top.aryun.cloudmusic.ui.theme.AppTheme
import top.aryun.cloudmusic.core.cache.rememberPageCache
import top.aryun.cloudmusic.ui.components.rememberPageRefresh

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnimeScheduleScreen(nav: NavController) {
    val today = remember { BangumiSubject.todayWeekday() }
    val thisYear = remember { Calendar.getInstance().get(Calendar.YEAR) }

    val cache = rememberPageCache()
    // -1 今天；0 全部日期；1..7 周一到周日。筛选条件也进页面缓存，返回后再进来保持上次选择
    var selectedDay by cache.state("selectedDay") { -1 }
    var year by cache.state("year") { thisYear }
    // 0 表示不按季度，使用当前周历
    var season by cache.state("season") { 0 }
    var seasonSheet by remember { mutableStateOf(false) }

    // 列表按筛选条件分开缓存，不同日期 / 季度之间互不覆盖
    var items by cache.state("items", selectedDay, year, season) { emptyList<BangumiSubject>() }
    var calendar by cache.state<List<List<BangumiSubject>>?>("calendar", selectedDay, year, season) { null }
    var error by cache.state<String?>("error", selectedDay, year, season) { null }
    val refresh = rememberPageRefresh(selectedDay, year, season) { manual ->
        error = null
        if (!manual) items = emptyList()
        if (manual) calendar = null
        runCatching {
            val days = if (season == 0) {
                calendar ?: BangumiApi.calendar().also { calendar = it }
            } else {
                val range = BangumiApi.seasonRange(year, season)
                BangumiApi.seasonMirror(range.start, range.end)
            }
            val picked = when (selectedDay) {
                -1 -> listOf(days.getOrElse(today - 1) { emptyList() })
                0 -> days
                else -> listOf(days.getOrElse(selectedDay - 1) { emptyList() })
            }
            picked.flatten().sortedByDescending { it.watchers }
        }.onSuccess { items = it }
            .onFailure { error = it.message ?: "Bangumi" }
    }

    ExpressivePageScaffold(
        title = stringResource(R.string.bangumi_schedule_title),
        onBack = { nav.popBackStack() },
        actions = {
            IconButton(onClick = refresh::refresh) {
                Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.bangumi_retry))
            }
        },
        belowTitle = {
            SegmentedGroup(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
            ) {
                item(key = "dayFilter") {
                    SettingBlockItem(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = selectedDay == -1,
                                onClick = { selectedDay = -1 },
                                label = { Text(stringResource(R.string.bangumi_schedule_today)) },
                            )
                            FilterChip(
                                selected = selectedDay == 0,
                                onClick = { selectedDay = 0 },
                                label = { Text(stringResource(R.string.bangumi_schedule_all_dates)) },
                            )
                            for (day in 1..7) {
                                FilterChip(
                                    selected = selectedDay == day,
                                    onClick = { selectedDay = day },
                                    label = { Text(stringResource(weekdayLabel(day))) },
                                )
                            }
                        }
                    }
                }
                item(key = "seasonPicker") {
                    val currentRange = if (season == 0) {
                        stringResource(R.string.bangumi_schedule_season_all)
                    } else {
                        stringResource(seasonLabel(season))
                    }
                    SettingNavWidget(
                        title = "$year · $currentRange",
                        description = if (AppTheme.miuix) {
                            listOfNotNull(
                                if (selectedDay == -1) stringResource(R.string.bangumi_schedule_today_header) else null,
                                stringResource(R.string.bangumi_schedule_hot),
                            ).joinToString(" · ")
                        } else null,
                        onClick = { seasonSheet = true },
                    )
                }
            }

            if (!AppTheme.miuix) Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 32.dp, end = 32.dp, top = 4.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selectedDay == -1) {
                    Text(
                        stringResource(R.string.bangumi_schedule_today_header),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.weight(1f))
                }
                Text(
                    stringResource(R.string.bangumi_schedule_hot),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    ) { scaffoldPadding ->
        RefreshPage(refresh, topPadding = scaffoldPadding.calculateTopPadding()) {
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
                    Text(stringResource(R.string.bangumi_schedule_empty))
                }
                else -> LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = miuixTopPadding() + 4.dp, bottom = 180.dp),
                ) {
                    itemsIndexed(items, key = { _, it -> it.id }) { index, subject ->
                        SegmentedListItemBox(index, items.size) {
                            Surface(
                                shape = LocalSegmentedItemShape.current,
                                color = MaterialTheme.colorScheme.surfaceBright,
                            ) {
                                BangumiScheduleCard(subject) {
                                    nav.navigate(Routes.bangumi(subject.id))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

        if (seasonSheet) {
            ModalBottomSheet(onDismissRequest = { seasonSheet = false }) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        stringResource(R.string.bangumi_schedule_quarter_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    val currentRange = if (season == 0) {
                        stringResource(R.string.bangumi_schedule_season_all)
                    } else {
                        stringResource(seasonLabel(season))
                    }
                    Text(
                        stringResource(R.string.bangumi_schedule_quarter_current, "$year $currentRange"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FilterChip(
                        selected = season == 0,
                        onClick = {
                            season = 0
                            seasonSheet = false
                        },
                        label = { Text(stringResource(R.string.bangumi_schedule_season_all)) },
                    )
                    for (y in thisYear downTo 1990) {
                        Text(
                            "$y",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            for (s in 1..4) {
                                FilterChip(
                                    selected = year == y && season == s,
                                    onClick = {
                                        year = y
                                        season = s
                                        seasonSheet = false
                                    },
                                    label = { Text(stringResource(seasonLabel(s))) },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
}

private fun weekdayLabel(day: Int): Int = when (day) {
    1 -> R.string.bangumi_weekday_1
    2 -> R.string.bangumi_weekday_2
    3 -> R.string.bangumi_weekday_3
    4 -> R.string.bangumi_weekday_4
    5 -> R.string.bangumi_weekday_5
    6 -> R.string.bangumi_weekday_6
    else -> R.string.bangumi_weekday_7
}

private fun seasonLabel(season: Int): Int = when (season) {
    1 -> R.string.bangumi_season_1
    2 -> R.string.bangumi_season_2
    3 -> R.string.bangumi_season_3
    else -> R.string.bangumi_season_4
}
