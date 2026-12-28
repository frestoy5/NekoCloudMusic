package top.aryun.cloudmusic.ui.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import top.aryun.cloudmusic.core.model.Artist
import top.aryun.cloudmusic.core.model.Song
import top.aryun.cloudmusic.core.net.NeteaseApi
import top.aryun.cloudmusic.player.PlayerController
import top.aryun.cloudmusic.ui.Routes
import top.aryun.cloudmusic.ui.components.RefreshList
import top.aryun.cloudmusic.ui.components.SongRow
import top.aryun.cloudmusic.core.cache.rememberPageCache
import top.aryun.cloudmusic.ui.components.rememberPageRefresh

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistScreen(nav: NavController, id: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playState by PlayerController.state.collectAsStateWithLifecycle()

    val cache = rememberPageCache()
    var artist by cache.state<Artist?>("artist") { null }
    var songs by cache.state("songs") { emptyList<Song>() }
    var albums by cache.state("albums") { emptyList<Album>() }
    var tab by cache.state("tab") { 0 }
    var error by cache.state<String?>("error") { null }

    val refresh = rememberPageRefresh(id) {
        error = null
        if (id.isBlank()) {
            error = context.getString(R.string.art_missing_id)
            return@rememberPageRefresh
        }
        artist = runCatching { NeteaseApi.artistDetail(id) }.getOrNull()
        runCatching { NeteaseApi.artistSongs(id, page = 1, pageSize = 50) }
            .onSuccess { songs = it.items }
            .onFailure { error = it.message ?: context.getString(R.string.art_load_songs_fail) }
        runCatching { NeteaseApi.artistAlbums(id, page = 1, pageSize = 30) }
            .onSuccess { albums = it.items }
            .onFailure { error = it.message ?: context.getString(R.string.art_load_albums_fail) }
    }

    fun play(index: Int) {
        scope.launch { PlayerController.playQueue(context, songs, index) }
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    artist?.name?.ifBlank { stringResource(R.string.art_fallback_title) }
                        ?: stringResource(R.string.art_fallback_title),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            navigationIcon = {
                IconButton(onClick = { nav.popBackStack() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.art_back))
                }
            },
            actions = {
                if (songs.isNotEmpty()) {
                    IconButton(onClick = { play(0) }) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.art_play_all))
                    }
                }
            },
        )

        PrimaryTabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(stringResource(R.string.art_tab_songs)) })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(stringResource(R.string.art_tab_albums, albums.size)) })
        }

        RefreshList(
            refresh = refresh,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 90.dp),
        ) {
            if (tab == 0) {
                artist?.let { a ->
                    item {
                        Row(
                            Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (a.avatar.isNotBlank()) {
                                AsyncImage(
                                    model = a.avatar,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(CircleShape),
                                )
                                Spacer(Modifier.width(14.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    a.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    stringResource(R.string.art_meta, a.songCount, a.albumCount),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (a.intro.isNotBlank()) {
                                    Spacer(Modifier.size(4.dp))
                                    Text(
                                        a.intro,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
                error?.let { msg ->
                    item { Text(msg, Modifier.padding(24.dp), color = MaterialTheme.colorScheme.error) }
                }
                itemsIndexed(songs, key = { i, s -> "$i:${s.id}" }) { i, song ->
                    SongRow(
                        song = song,
                        position = i,
                        count = songs.size,
                        onClick = { play(i) },
                        playing = playState.current?.id == song.id,
                    )
                }
                if (songs.isEmpty() && error == null) {
                    item {
                        Text(
                            stringResource(R.string.art_no_songs),
                            Modifier.padding(24.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(albums, key = { it.id + it.name }) { album ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (album.id.isNotEmpty()) nav.navigate(Routes.album(album.id))
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AsyncImage(
                            model = album.cover,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(10.dp)),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                album.name,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                buildString {
                                    if (album.publishDate.isNotEmpty()) append(album.publishDate)
                                    if (album.songCount > 0) {
                                        append(" · ")
                                        append(stringResource(R.string.art_count_unit, album.songCount))
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (albums.isEmpty()) {
                    item {
                        Text(
                            stringResource(R.string.art_no_albums),
                            Modifier.padding(24.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
