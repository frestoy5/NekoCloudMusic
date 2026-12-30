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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import top.aryun.cloudmusic.ui.theme.AppTheme
import top.aryun.cloudmusic.ui.components.ChoiceStrip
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
import top.aryun.cloudmusic.ui.artworkLink
import top.aryun.cloudmusic.ui.artworkPreview
import top.aryun.cloudmusic.ui.artworkTarget
import top.aryun.cloudmusic.ui.components.Loading
import top.aryun.cloudmusic.ui.components.ExpressivePageScaffold
import top.aryun.cloudmusic.ui.components.RefreshList
import top.aryun.cloudmusic.ui.components.SegmentedGroup
import top.aryun.cloudmusic.ui.components.SegmentedListItemBox
import top.aryun.cloudmusic.ui.components.SettingBaseWidget
import top.aryun.cloudmusic.ui.components.SettingBlockItem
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
    val preview = artworkPreview()
    var loadedArtist by cache.state<Artist?>("artist") { null }
    val artist = loadedArtist ?: preview?.item as? Artist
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
        loadedArtist = runCatching { NeteaseApi.artistDetail(id) }.getOrNull()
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

    ExpressivePageScaffold(
        title = artist?.name?.ifBlank { stringResource(R.string.art_fallback_title) }
            ?: stringResource(R.string.art_fallback_title),
        onBack = { nav.popBackStack() },
        actions = {
            if (songs.isNotEmpty()) {
                IconButton(onClick = { play(0) }) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.art_play_all))
                }
            }
        },
        belowTitle = {
            if (AppTheme.miuix) ChoiceStrip(
                listOf(stringResource(R.string.art_tab_songs), stringResource(R.string.art_tab_albums, albums.size)),
                tab, { tab = it }, Modifier.padding(horizontal = 16.dp),
            ) else PrimaryTabRow(
                selectedTabIndex = tab,
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(stringResource(R.string.art_tab_songs)) })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(stringResource(R.string.art_tab_albums, albums.size)) })
            }
        },
    ) { scaffoldPadding ->
        Column {
            RefreshList(
                refresh = refresh,
                showInitialLoader = refresh.initialLoading && artist == null,
                topPadding = scaffoldPadding.calculateTopPadding(),
                contentPadding = PaddingValues(bottom = 160.dp),
            ) {
                if (tab == 0) {
                    artist?.let { a ->
                        item(key = "artistInfo") {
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
                                            if (a.avatar.isNotBlank() || preview != null) {
                                                AsyncImage(
                                                    model = a.avatar.ifBlank { preview?.url },
                                                    placeholder = preview?.painter,
                                                    error = preview?.painter,
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(72.dp)
                                                        .artworkTarget()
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
                                            }
                                        }
                                        if (a.intro.isNotBlank()) {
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
                    }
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
                    if (refresh.initialLoading && songs.isEmpty()) {
                        item(key = "loading") { Loading() }
                    } else if (songs.isEmpty() && error == null) {
                        item(key = "noSongs") {
                            Text(
                                stringResource(R.string.art_no_songs),
                                Modifier.padding(24.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    itemsIndexed(albums, key = { _, album -> album.id + album.name }) { index, album ->
                        val link = artworkLink(album, album.cover) {
                            if (album.id.isNotEmpty()) nav.navigate(Routes.album(album.id))
                        }
                        SegmentedListItemBox(position = index, count = albums.size) {
                            SettingBaseWidget(
                                title = album.name,
                                description = buildString {
                                    if (album.publishDate.isNotEmpty()) append(album.publishDate)
                                    if (album.songCount > 0) {
                                        if (isNotEmpty()) append(" · ")
                                        append(stringResource(R.string.art_count_unit, album.songCount))
                                    }
                                },
                                onClick = link.onClick,
                                leadingContent = {
                                    AsyncImage(
                                        model = album.cover,
                                        onSuccess = { link.onLoad(it.painter) },
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .then(link.modifier)
                                            .clip(RoundedCornerShape(10.dp)),
                                    )
                                },
                            )
                        }
                    }
                    if (refresh.initialLoading && albums.isEmpty()) {
                        item(key = "loading") { Loading() }
                    } else if (albums.isEmpty()) {
                        item(key = "noAlbums") {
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
}
