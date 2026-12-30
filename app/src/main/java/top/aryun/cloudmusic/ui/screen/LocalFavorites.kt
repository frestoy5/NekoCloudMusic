package top.aryun.cloudmusic.ui.screen

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.data.YfbdCodec
import top.aryun.cloudmusic.core.model.LocalPlaylist
import top.aryun.cloudmusic.core.model.Song
import top.aryun.cloudmusic.player.PlayState
import top.aryun.cloudmusic.player.PlayerController
import top.aryun.cloudmusic.ui.components.Cover
import top.aryun.cloudmusic.ui.components.ExpressivePageScaffold
import top.aryun.cloudmusic.ui.components.SectionHeader
import top.aryun.cloudmusic.ui.Routes
import top.aryun.cloudmusic.ui.artworkLink
import top.aryun.cloudmusic.ui.artworkPreview
import top.aryun.cloudmusic.ui.artworkTarget
import top.aryun.cloudmusic.ui.components.SongRow
import top.aryun.cloudmusic.ui.components.miuixTopPadding
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.AlertDialog
import top.aryun.cloudmusic.ui.widgets.FilledTonalButton
import top.aryun.cloudmusic.ui.widgets.IconButton
import top.aryun.cloudmusic.ui.widgets.OutlinedTextField
import top.aryun.cloudmusic.ui.widgets.TextButton
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LocalFavoritesPane(
    nav: NavController,
    favorites: List<Song>,
    playlists: List<LocalPlaylist>,
    playState: PlayState,
    onRefresh: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showCreate by remember { mutableStateOf(false) }
    var pickerSong by remember { mutableStateOf<Song?>(null) }
    var pendingExportText by remember { mutableStateOf("") }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(YfbdCodec.MIME),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = pendingExportText
        scope.launch {
            val ok = writeText(context, uri, text)
            Toast.makeText(
                context,
                if (ok) R.string.lib_local_export_success else R.string.lib_local_export_failed,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val name = withContext(Dispatchers.IO) { displayName(context, uri) }
            if (name?.endsWith(".yfbd", ignoreCase = true) == false) {
                Toast.makeText(context, R.string.lib_local_import_invalid, Toast.LENGTH_SHORT).show()
                return@launch
            }
            val text = withContext(Dispatchers.IO) {
                readText(context, uri)?.removePrefix("\uFEFF")?.trim()
            }
            val doc = text?.let { YfbdCodec.decode(it) }
            if (doc == null) {
                Toast.makeText(context, R.string.lib_local_import_invalid, Toast.LENGTH_SHORT).show()
                return@launch
            }
            val favCount = AppGraph.store.importLocalFavorites(doc.favorites)
            val playlistCount = AppGraph.store.importLocalPlaylists(doc.playlists)
            onRefresh()
            Toast.makeText(
                context,
                context.getString(R.string.lib_local_import_success, favCount, playlistCount),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    fun play(list: List<Song>, index: Int) {
        if (list.isEmpty()) return
        scope.launch { PlayerController.playQueue(context, list, index) }
    }

    fun createPlaylist(name: String, song: Song?) {
        val created = AppGraph.store.createLocalPlaylist(name)
        if (song != null) {
            AppGraph.store.addSongsToLocalPlaylist(created.id, listOf(song))
        }
        onRefresh()
        Toast.makeText(
            context,
            context.getString(R.string.lib_local_playlist_created, created.name),
            Toast.LENGTH_SHORT,
        ).show()
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = miuixTopPadding() + 8.dp, bottom = 220.dp),
    ) {
        item(key = "localActions") {
            FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilledTonalButton(onClick = { showCreate = true }) {
                    Text(stringResource(R.string.lib_local_playlist_new))
                }
                FilledTonalButton(onClick = { importLauncher.launch(arrayOf("*/*")) }) {
                    Text(stringResource(R.string.lib_local_import))
                }
                FilledTonalButton(onClick = {
                    pendingExportText = YfbdCodec.encode(favorites, playlists)
                    exportLauncher.launch(
                        "NekoMusicA-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date()) + ".yfbd",
                    )
                }) {
                    Text(stringResource(R.string.lib_local_export_all))
                }
            }
        }
        item(key = "favoritesHeader") {
            SectionHeader(
                title = stringResource(R.string.lib_tab_local_favorites),
                action = if (favorites.isNotEmpty()) stringResource(R.string.lib_local_play_all) else null,
                onAction = if (favorites.isNotEmpty()) {
                    { play(favorites, 0) }
                } else {
                    null
                },
            )
        }
        if (favorites.isEmpty()) {
            item(key = "favoritesEmpty") {
                Text(
                    stringResource(R.string.lib_local_favorites_empty),
                    Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            item(key = "favoritesHint") {
                Text(
                    stringResource(R.string.lib_local_favorites_add_hint),
                    Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            itemsIndexed(
                favorites,
                key = { _, song -> "fav_${song.key}" },
            ) { index, song ->
                SongRow(
                    song = song,
                    position = index,
                    count = favorites.size,
                    showCover = true,
                    onClick = { play(favorites, index) },
                    playing = playState.current?.key == song.key,
                    trailing = {
                        IconButton(
                            onClick = { pickerSong = song },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.PlaylistAdd,
                                contentDescription = stringResource(R.string.lib_local_add_to_playlist),
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                AppGraph.store.removeLocalFavorite(song.key)
                                onRefresh()
                                Toast.makeText(
                                    context,
                                    R.string.lib_local_favorite_removed,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                Icons.Filled.Favorite,
                                contentDescription = stringResource(R.string.pl_local_favorite_remove),
                                modifier = Modifier.size(19.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                )
            }
        }
        item(key = "playlistsHeader") {
            SectionHeader(title = stringResource(R.string.lib_local_playlists_title))
        }
        if (playlists.isEmpty()) {
            item(key = "playlistsEmpty") {
                Text(
                    stringResource(R.string.lib_local_playlists_empty),
                    Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            itemsIndexed(
                playlists,
                key = { _, playlist -> "lp_${playlist.id}" },
            ) { _, playlist ->
                val link = artworkLink(playlist.id, playlist.cover) { nav.navigate(Routes.localPlaylist(playlist.id)) }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClick = link.onClick)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Cover(playlist.cover, Modifier.size(48.dp).then(link.modifier), corner = 12, onLoad = link.onLoad)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            playlist.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            stringResource(R.string.lib_local_playlist_count, playlist.songs.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        Icons.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (showCreate) {
        LocalPlaylistEditDialog(
            song = null,
            playlists = playlists,
            onDismiss = { showCreate = false },
            onPick = {},
            onCreate = { name ->
                createPlaylist(name, null)
                showCreate = false
            },
        )
    }
    pickerSong?.let { song ->
        LocalPlaylistEditDialog(
            song = song,
            playlists = playlists,
            onDismiss = { pickerSong = null },
            onPick = { playlist ->
                AppGraph.store.addSongsToLocalPlaylist(playlist.id, listOf(song))
                onRefresh()
                pickerSong = null
                Toast.makeText(
                    context,
                    context.getString(R.string.lib_local_playlist_added, playlist.name),
                    Toast.LENGTH_SHORT,
                ).show()
            },
            onCreate = { name ->
                createPlaylist(name, song)
                pickerSong = null
            },
        )
    }
}

@Composable
internal fun LocalPlaylistScreen(nav: NavController, id: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = AppGraph.store
    val playState by PlayerController.state.collectAsStateWithLifecycle()
    val localRev by store.localLibraryRevision.collectAsStateWithLifecycle()
    var playlist by remember { mutableStateOf(store.readLocalPlaylists().firstOrNull { it.id == id }) }
    var showAdd by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var pendingExportText by remember { mutableStateOf("") }

    LaunchedEffect(localRev) {
        playlist = store.readLocalPlaylists().firstOrNull { it.id == id }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(YfbdCodec.MIME),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = pendingExportText
        scope.launch {
            val ok = writeText(context, uri, text)
            Toast.makeText(
                context,
                if (ok) R.string.lib_local_export_success else R.string.lib_local_export_failed,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    ExpressivePageScaffold(
        title = playlist?.name ?: stringResource(R.string.lib_local_playlists_title),
        onBack = { nav.popBackStack() },
        actions = {
            playlist?.let { current ->
                IconButton(onClick = {
                    pendingExportText = YfbdCodec.encodePlaylist(current)
                    exportLauncher.launch(safeFileName(current.name) + ".yfbd")
                }) {
                    Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.lib_local_playlist_export))
                }
                IconButton(onClick = { showDelete = true }) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = stringResource(R.string.lib_local_playlist_delete))
                }
            }
        },
    ) { padding ->
        val current = playlist
        if (current == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(R.string.lib_local_playlist_not_found),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@ExpressivePageScaffold
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 120.dp),
        ) {
            item(key = "playlistActions") {
                val actions = @Composable {
                    FilledTonalButton(
                        enabled = current.songs.isNotEmpty(),
                        onClick = { scope.launch { PlayerController.playQueue(context, current.songs, 0) } },
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.lib_local_play_all))
                    }
                    FilledTonalButton(onClick = { showAdd = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.lib_local_playlist_add_songs))
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (current.cover.isBlank()) {
                        actions()
                    } else {
                        Cover(
                            current.cover,
                            Modifier.size(108.dp).artworkTarget(),
                            corner = 16,
                            placeholder = artworkPreview()?.painter,
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) { actions() }
                    }
                }
            }
            if (current.songs.isEmpty()) {
                item(key = "empty") {
                    Text(
                        stringResource(R.string.lib_local_playlist_empty),
                        Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                itemsIndexed(
                    current.songs,
                    key = { _, song -> "lp_song_${song.key}" },
                ) { index, song ->
                    SongRow(
                        song = song,
                        position = index,
                        count = current.songs.size,
                        showCover = true,
                        onClick = { scope.launch { PlayerController.playQueue(context, current.songs, index) } },
                        playing = playState.current?.key == song.key,
                        trailing = {
                            IconButton(
                                onClick = {
                                    AppGraph.store.removeSongFromLocalPlaylist(current.id, song.key)
                                    playlist = AppGraph.store.readLocalPlaylists().firstOrNull { it.id == id }
                                },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = stringResource(R.string.lib_local_remove),
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        },
                    )
                }
            }
        }
    }

    if (showAdd) {
        val favorites = remember(localRev) { store.readLocalFavorites() }
        LocalFavoritesPickerDialog(
            playlist = playlist,
            favorites = favorites,
            onDismiss = { showAdd = false },
            onAdd = { songs ->
                playlist?.let { current ->
                    AppGraph.store.addSongsToLocalPlaylist(current.id, songs)
                    playlist = AppGraph.store.readLocalPlaylists().firstOrNull { it.id == id }
                }
                showAdd = false
            },
        )
    }
    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text(stringResource(R.string.lib_local_playlist_delete)) },
            text = { Text(stringResource(R.string.lib_local_playlist_delete_confirm, playlist?.name.orEmpty())) },
            confirmButton = {
                TextButton(onClick = {
                    playlist?.let { AppGraph.store.deleteLocalPlaylist(it.id) }
                    showDelete = false
                    nav.popBackStack()
                }) { Text(stringResource(R.string.lib_local_remove)) }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) { Text(stringResource(R.string.lt_cancel)) }
            },
        )
    }
}

@Composable
private fun LocalPlaylistEditDialog(
    song: Song?,
    playlists: List<LocalPlaylist>,
    onDismiss: () -> Unit,
    onPick: (LocalPlaylist) -> Unit,
    onCreate: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (song == null) R.string.lib_local_playlist_new else R.string.lib_local_picker_title,
                ),
            )
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (song != null) {
                    if (playlists.isEmpty()) {
                        Text(
                            stringResource(R.string.lib_local_playlists_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            stringResource(R.string.lib_local_picker_add_existing),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        playlists.forEach { playlist ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onPick(playlist) }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Cover(playlist.cover, Modifier.size(36.dp), corner = 8)
                                Column(Modifier.weight(1f)) {
                                    Text(playlist.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        stringResource(R.string.lib_local_playlist_count, playlist.songs.size),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null)
                            }
                        }
                    }
                    Text(
                        stringResource(R.string.lib_local_picker_new),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = stringResource(R.string.lib_local_playlist_name),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = { onCreate(name.trim()) },
            ) {
                Text(
                    stringResource(
                        if (song == null) R.string.lib_local_playlist_create
                        else R.string.lib_local_picker_create_and_add,
                    ),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.lt_cancel)) }
        },
    )
}

@Composable
private fun LocalFavoritesPickerDialog(
    playlist: LocalPlaylist?,
    favorites: List<Song>,
    onDismiss: () -> Unit,
    onAdd: (List<Song>) -> Unit,
) {
    val existing = remember(playlist?.id, playlist?.songs) {
        playlist?.songs?.mapTo(HashSet()) { it.key } ?: emptySet()
    }
    var selected by remember(playlist?.id) { mutableStateOf(emptySet<String>()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.lib_local_playlist_add_songs)) },
        text = {
            if (favorites.isEmpty()) {
                Text(stringResource(R.string.lib_local_no_favorites))
            } else {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    favorites.forEach { song ->
                        val already = song.key in existing
                        val checked = song.key in selected
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !already) {
                                    selected = if (checked) selected - song.key else selected + song.key
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Checkbox(
                                checked = already || checked,
                                onCheckedChange = null,
                                enabled = !already,
                            )
                            Column(Modifier.weight(1f)) {
                                Text(song.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    song.artist,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = selected.isNotEmpty(),
                onClick = { onAdd(favorites.filter { it.key in selected }) },
            ) { Text(stringResource(R.string.lib_local_add)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.lt_cancel)) }
        },
    )
}

private fun safeFileName(name: String): String =
    name.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "NekoMusicA" }

private suspend fun readText(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    runCatching {
        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
    }.getOrNull()
}

private suspend fun writeText(context: Context, uri: Uri, text: String): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val stream = context.contentResolver.openOutputStream(uri) ?: return@runCatching false
        stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
        true
    }.getOrDefault(false)
}

private fun displayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
}.getOrNull()
