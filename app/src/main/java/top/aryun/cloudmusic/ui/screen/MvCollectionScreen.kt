package top.aryun.cloudmusic.ui.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.data.MvFavorites
import top.aryun.cloudmusic.core.model.MvFavorite
import top.aryun.cloudmusic.ui.Routes
import top.aryun.cloudmusic.ui.components.RefreshPage
import top.aryun.cloudmusic.ui.components.formatDuration
import top.aryun.cloudmusic.core.cache.rememberPageCache
import top.aryun.cloudmusic.ui.components.rememberPageRefresh

/**
 * 「收藏的 MV」：本地收藏的 B 站视频。
 * 对齐 E-cells-Music 的本地 MV 收藏页，不依赖登录账号；在视频播放页点红心加入。
 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun MvCollectionScreen(nav: NavController) {
    val store = AppGraph.store
    val cache = rememberPageCache()
    var items by cache.state("items") { MvFavorites.list(store) }
    val refresh = rememberPageRefresh { manual ->
        if (manual) items = MvFavorites.list(store)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.my_mv_title)) },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.bili_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        RefreshPage(refresh, Modifier.padding(padding)) {
            if (items.isEmpty()) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        stringResource(R.string.my_mv_empty),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        stringResource(R.string.my_mv_empty_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    Modifier
                        .fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 140.dp),
                ) {
                    items(items, key = { it.bvid }) { mv ->
                        MvRow(
                            mv = mv,
                            onClick = {
                                nav.navigate(Routes.biliVideo(mv.bvid, "", mv.title))
                            },
                            onRemove = {
                                MvFavorites.remove(store, mv.bvid)
                                items = MvFavorites.list(store)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MvRow(
    mv: MvFavorite,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = mv.cover,
            contentDescription = mv.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(width = 136.dp, height = 78.dp)
                .clip(RoundedCornerShape(10.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                mv.title.ifBlank { stringResource(R.string.my_mv_untitled) },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.size(4.dp))
            Text(
                buildString {
                    if (mv.ownerName.isNotBlank()) append(mv.ownerName)
                    if (mv.durationSec > 0) {
                        if (isNotEmpty()) append(" · ")
                        append(formatDuration(mv.durationSec * 1000L))
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onRemove) {
            Icon(
                Icons.Filled.DeleteOutline,
                contentDescription = stringResource(R.string.my_mv_remove),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
