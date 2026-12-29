package top.aryun.cloudmusic.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.model.Song
import top.aryun.cloudmusic.core.model.Source
import top.aryun.cloudmusic.core.net.NeteaseApi
import top.aryun.cloudmusic.player.PlayerController
import top.aryun.cloudmusic.ui.Routes
import top.aryun.cloudmusic.ui.components.ExpressivePageScaffold
import top.aryun.cloudmusic.ui.components.RefreshList
import top.aryun.cloudmusic.ui.components.SegmentedGroup
import top.aryun.cloudmusic.ui.components.SettingBaseWidget
import top.aryun.cloudmusic.ui.components.SettingBlockItem
import top.aryun.cloudmusic.ui.components.SongRow
import top.aryun.cloudmusic.core.cache.rememberPageCache
import top.aryun.cloudmusic.ui.components.rememberPageRefresh

/** 每日推荐：NeriPlayer 首页「每日推荐」卡片的详情列表。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyScreen(nav: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = AppGraph.store
    val playState by PlayerController.state.collectAsStateWithLifecycle()
    val cache = rememberPageCache()
    var songs by cache.state("songs") { emptyList<Song>() }
    var error by cache.state<String?>("error") { null }
    val refresh = rememberPageRefresh(store.isNeteaseLoggedIn) {
        if (!store.isNeteaseLoggedIn) {
            songs = emptyList()
            return@rememberPageRefresh
        }
        runCatching { NeteaseApi.dailyRecommendedSongs() }
            .onSuccess { songs = it; error = null }
            .onFailure { error = it.message }
    }

    ExpressivePageScaffold(
        title = stringResource(R.string.daily_recommend),
        onBack = { nav.popBackStack() },
    ) { scaffoldPadding ->
        RefreshList(
            refresh = refresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = scaffoldPadding.calculateTopPadding()),
            enabled = store.isNeteaseLoggedIn,
            contentPadding = PaddingValues(bottom = 160.dp),
        ) {
            when {
                !store.isNeteaseLoggedIn -> item(key = "loginRequired") {
                    SegmentedGroup {
                        item(key = "card") {
                            SettingBlockItem(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    stringResource(R.string.lib_netease_empty_out),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                FilledTonalButton(
                                    onClick = {
                                        nav.navigate(Routes.loginSource(Source.NETEASE)) { launchSingleTop = true }
                                    },
                                ) { Text(stringResource(R.string.min_login)) }
                            }
                        }
                    }
                }

                songs.isEmpty() -> item(key = "empty") {
                    SegmentedGroup {
                        item(key = "card") {
                            SettingBlockItem(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(error ?: stringResource(R.string.error_generic), color = MaterialTheme.colorScheme.error)
                                Button(onClick = refresh::refresh) { Text(stringResource(R.string.retry)) }
                            }
                        }
                    }
                }

                else -> {
                    item(key = "summary") {
                        SegmentedGroup(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                        ) {
                            item(key = "count") {
                                SettingBaseWidget(
                                    title = stringResource(R.string.lib_song_count, songs.size),
                                    onClick = {
                                        scope.launch { PlayerController.playQueue(context, songs, 0) }
                                    },
                                    trailingContent = {
                                        TextButton(
                                            onClick = {
                                                scope.launch { PlayerController.playQueue(context, songs, 0) }
                                            },
                                        ) { Text(stringResource(R.string.lib_play_all)) }
                                    },
                                )
                            }
                        }
                    }
                    itemsIndexed(songs, key = { index, song -> "$index:${song.key}" }) { index, song ->
                        SongRow(
                            song = song,
                            position = index,
                            count = songs.size,
                            playing = playState.current?.key == song.key,
                            expressive = true,
                            onClick = {
                                scope.launch { PlayerController.playQueue(context, songs, index) }
                            },
                        )
                    }
                }
            }
        }
    }
}
