package top.aryun.cloudmusic.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import top.aryun.cloudmusic.ui.components.RefreshPage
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

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(stringResource(R.string.daily_recommend)) },
            navigationIcon = {
                IconButton(onClick = { nav.popBackStack() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.lgn_back))
                }
            },
        )
        RefreshPage(refresh, enabled = store.isNeteaseLoggedIn) {
            when {
                !store.isNeteaseLoggedIn -> Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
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

                songs.isEmpty() -> Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(error ?: stringResource(R.string.error_generic), color = MaterialTheme.colorScheme.error)
                    Button(onClick = refresh::refresh) { Text(stringResource(R.string.retry)) }
                }

                else -> {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.lib_song_count, songs.size),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                scope.launch { PlayerController.playQueue(context, songs, 0) }
                            },
                        ) { Text(stringResource(R.string.lib_play_all)) }
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 110.dp),
                    ) {
                        itemsIndexed(songs, key = { index, song -> "$index:${song.key}" }) { index, song ->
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
                    }
                }
            }
        }
    }
}
