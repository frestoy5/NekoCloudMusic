package top.aryun.cloudmusic.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.model.Album
import top.aryun.cloudmusic.core.model.Song
import top.aryun.cloudmusic.core.net.NeteaseApi
import top.aryun.cloudmusic.player.PlayerController
import top.aryun.cloudmusic.ui.artworkPreview
import top.aryun.cloudmusic.ui.artworkTarget
import top.aryun.cloudmusic.ui.components.ExpressivePageScaffold
import top.aryun.cloudmusic.ui.components.Loading
import top.aryun.cloudmusic.ui.components.RefreshList
import top.aryun.cloudmusic.ui.components.SegmentedGroup
import top.aryun.cloudmusic.ui.components.SettingBlockItem
import top.aryun.cloudmusic.ui.components.SongRow
import top.aryun.cloudmusic.core.cache.rememberPageCache
import top.aryun.cloudmusic.ui.components.rememberPageRefresh

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumScreen(nav: NavController, id: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playState by PlayerController.state.collectAsStateWithLifecycle()

    val cache = rememberPageCache()
    val preview = artworkPreview()
    var loadedAlbum by cache.state<Album?>("album") { null }
    val album = loadedAlbum ?: preview?.item as? Album
    var songs by cache.state("songs") { emptyList<Song>() }
    var error by cache.state<String?>("error") { null }

    val refresh = rememberPageRefresh(id) {
        error = null
        if (id.isBlank()) {
            error = context.getString(R.string.alb_missing_id)
            return@rememberPageRefresh
        }
        loadedAlbum = runCatching { NeteaseApi.albumDetail(id) }.getOrNull()
        runCatching { NeteaseApi.albumSongs(id) }
            .onSuccess { songs = it }
            .onFailure { error = it.message ?: context.getString(R.string.alb_load_fail) }
    }

    fun play(index: Int) {
        scope.launch { PlayerController.playQueue(context, songs, index) }
    }

    ExpressivePageScaffold(
        title = album?.name ?: stringResource(R.string.alb_fallback_title),
        onBack = { nav.popBackStack() },
        actions = {
            if (songs.isNotEmpty()) {
                IconButton(onClick = { play(0) }) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.alb_play_all))
                }
            }
        },
    ) { scaffoldPadding ->
        RefreshList(
            refresh = refresh,
            showInitialLoader = refresh.initialLoading && album == null,
            topPadding = scaffoldPadding.calculateTopPadding(),
            contentPadding = PaddingValues(bottom = 160.dp),
        ) {
            album?.let { d ->
                item(key = "albumInfo") {
                    SegmentedGroup {
                        item(key = "card") {
                            SettingBlockItem(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    AsyncImage(
                                        model = d.cover.ifBlank { preview?.url },
                                        placeholder = preview?.painter,
                                        error = preview?.painter,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(110.dp)
                                            .artworkTarget()
                                            .clip(RoundedCornerShape(12.dp)),
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            d.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.size(4.dp))
                                        if (d.artist.isNotBlank()) {
                                            Text(
                                                d.artist,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(
                                            buildString {
                                                if (d.publishDate.isNotEmpty()) append(d.publishDate)
                                                append(" · ")
                                                append(stringResource(R.string.alb_count_unit, if (refresh.initialLoading) d.songCount else songs.size))
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (refresh.initialLoading && songs.isEmpty()) item(key = "loading") { Loading() }
            error?.let { msg ->
                item(key = "error") { Text(msg, Modifier.padding(24.dp), color = MaterialTheme.colorScheme.error) }
            }
            itemsIndexed(songs, key = { i, s -> "$i:${s.id}" }) { i, song ->
                SongRow(
                    song = song,
                    position = i,
                    count = songs.size,
                    onClick = { play(i) },
                    playing = playState.current?.id == song.id,
                    expressive = true,
                )
            }
        }
    }
}
