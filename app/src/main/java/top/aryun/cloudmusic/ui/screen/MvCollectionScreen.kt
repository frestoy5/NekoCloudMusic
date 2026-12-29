package top.aryun.cloudmusic.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import top.aryun.cloudmusic.ui.components.ExpressivePageScaffold
import top.aryun.cloudmusic.ui.components.miuixTopPadding
import top.aryun.cloudmusic.ui.components.RefreshPage
import top.aryun.cloudmusic.ui.components.SegmentedGroup
import top.aryun.cloudmusic.ui.components.SegmentedListItemBox
import top.aryun.cloudmusic.ui.components.SettingBaseWidget
import top.aryun.cloudmusic.ui.components.SettingBlockItem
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

    ExpressivePageScaffold(
        title = stringResource(R.string.my_mv_title),
        onBack = { nav.popBackStack() },
    ) { scaffoldPadding ->
        RefreshPage(
            refresh,
            topPadding = scaffoldPadding.calculateTopPadding(),
        ) {
            if (items.isEmpty()) {
                Column(Modifier.fillMaxSize().padding(top = miuixTopPadding())) {
                    SegmentedGroup {
                        item(key = "empty") {
                            SettingBlockItem(
                                title = stringResource(R.string.my_mv_empty),
                                description = stringResource(R.string.my_mv_empty_hint),
                            ) {}
                        }
                    }
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = miuixTopPadding() + 8.dp, bottom = 140.dp),
                ) {
                    itemsIndexed(items, key = { _, it -> it.bvid }) { index, mv ->
                        SegmentedListItemBox(position = index, count = items.size) {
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
}

@Composable
private fun MvRow(
    mv: MvFavorite,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    SettingBaseWidget(
        title = mv.title.ifBlank { stringResource(R.string.my_mv_untitled) },
        titleStyle = MaterialTheme.typography.bodyLarge,
        description = buildString {
            if (mv.ownerName.isNotBlank()) append(mv.ownerName)
            if (mv.durationSec > 0) {
                if (isNotEmpty()) append(" · ")
                append(formatDuration(mv.durationSec * 1000L))
            }
        },
        onClick = onClick,
        leadingContent = {
            AsyncImage(
                model = mv.cover,
                contentDescription = mv.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 112.dp, height = 64.dp)
                    .clip(RoundedCornerShape(10.dp)),
            )
        },
        trailingContent = {
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = onRemove) {
                Icon(
                    Icons.Filled.DeleteOutline,
                    contentDescription = stringResource(R.string.my_mv_remove),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}
