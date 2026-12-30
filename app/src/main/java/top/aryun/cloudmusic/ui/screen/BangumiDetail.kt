package top.aryun.cloudmusic.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.rounded.PlayArrow
import top.aryun.cloudmusic.ui.widgets.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import top.aryun.cloudmusic.ui.widgets.FilterChip
import top.aryun.cloudmusic.ui.theme.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import top.aryun.cloudmusic.ui.widgets.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.ui.Routes
import top.aryun.cloudmusic.ui.artworkPreview
import top.aryun.cloudmusic.ui.artworkTarget
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.bangumi.BangumiApi
import top.aryun.cloudmusic.core.bangumi.BangumiStatus
import top.aryun.cloudmusic.core.bangumi.BangumiSubject
import java.util.Locale
import top.aryun.cloudmusic.ui.components.ExpressivePageScaffold
import top.aryun.cloudmusic.ui.components.miuixTopPadding
import top.aryun.cloudmusic.ui.components.RefreshPage
import top.aryun.cloudmusic.ui.components.SegmentedGroup
import top.aryun.cloudmusic.ui.components.SettingBlockItem
import top.aryun.cloudmusic.ui.components.SettingNavWidget
import top.aryun.cloudmusic.core.cache.rememberPageCache
import top.aryun.cloudmusic.ui.components.rememberPageRefresh

/**
 * 番剧详情页：采用与设置页一致的 InstallerX-Revived MD3 Expressive 布局——
 * LargeFlexibleTopAppBar（默认折叠、圆返回钮 + 同行标题，下拉/滚动展开大标题）+
 * surfaceContainer 底色上的 SegmentedGroup 分段卡片。
 * 保留原有页面缓存、下拉刷新（RefreshPage）、播放与收藏状态逻辑。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BangumiDetailScreen(nav: NavController, id: Int) {
    val store = AppGraph.bangumiStore
    val context = LocalContext.current
    val cache = rememberPageCache()
    val preview = artworkPreview()
    var subject by cache.state<BangumiSubject?>("subject") { null }
    var error by cache.state<String?>("error") { null }
    val header = subject ?: if (error == null) preview?.item as? BangumiSubject else null
    var status by remember(id) { mutableStateOf(store.status(id)) }

    val refresh = rememberPageRefresh(id) {
        error = null
        runCatching { BangumiApi.detail(id) }
            .onSuccess {
                subject = it
                if (it == null) error = "Not found"
            }
            .onFailure { error = it.message ?: "Bangumi" }
    }

    ExpressivePageScaffold(
        title = header?.title ?: stringResource(R.string.bangumi_home_title),
        onBack = { nav.popBackStack() },
    ) { scaffoldPadding ->
        RefreshPage(
            refresh,
            showInitialLoader = refresh.initialLoading && header == null,
            topPadding = scaffoldPadding.calculateTopPadding(),
        ) {
            when {
                header == null -> {
                    SegmentedGroup(modifier = Modifier.padding(top = miuixTopPadding())) {
                        item(key = "error") {
                            SettingBlockItem {
                                Text(
                                    stringResource(R.string.bangumi_error, error.orEmpty()),
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                TextButton(
                                    onClick = { refresh.refresh() },
                                    modifier = Modifier.align(Alignment.End),
                                ) {
                                    Text(stringResource(R.string.home_offline_retry))
                                }
                            }
                        }
                    }
                }

                else -> {
                    val item = header
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        // 底部给悬浮 MiniPlayer 和系统导航条留白
                        contentPadding = PaddingValues(top = miuixTopPadding(), bottom = 170.dp),
                    ) {
                        // 顶部主视觉卡：封面 + 标题 + 原名 + 元信息 + 评分
                        item(key = "hero") {
                            SegmentedGroup(
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 8.dp,
                                    bottom = 8.dp,
                                ),
                            ) {
                                item(key = "heroCard") {
                                    SettingBlockItem(
                                        contentPadding = PaddingValues(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                            Box(
                                                Modifier
                                                    .width(124.dp)
                                                    .height(176.dp)
                                                    .artworkTarget()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (item.cover.isNotBlank() || preview != null) {
                                                    AsyncImage(
                                                        model = item.cover.ifBlank { preview?.url },
                                                        placeholder = preview?.painter,
                                                        error = preview?.painter,
                                                        contentDescription = item.title,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize(),
                                                    )
                                                } else {
                                                    Icon(
                                                        Icons.Filled.Tv,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(48.dp),
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                            Column(
                                                Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    item.title,
                                                    style = MaterialTheme.typography.titleLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                                if (item.name.isNotBlank() && item.name != item.nameCn) {
                                                    Text(
                                                        item.name,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                val metaDate = buildString {
                                                    if (item.metaLine.isNotBlank()) append(item.metaLine)
                                                    if (item.date.isNotBlank()) {
                                                        if (isNotEmpty()) append(" · ")
                                                        append(item.date)
                                                    }
                                                }
                                                if (metaDate.isNotBlank()) {
                                                    Text(
                                                        metaDate,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                if (item.ratingScore > 0.0) {
                                                    Text(
                                                        "${stringResource(R.string.bangumi_detail_rating)} " +
                                                            String.format(Locale.US, "%.1f", item.ratingScore) +
                                                            if (item.ratingTotal > 0) " · ${item.ratingTotal}" else "",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                    )
                                                }
                                            }
                                        }
                                        Button(
                                            onClick = { nav.navigate(Routes.animePlay(item.id)) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp),
                                            shape = RoundedCornerShape(16.dp),
                                        ) {
                                            Icon(
                                                Icons.Rounded.PlayArrow,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(stringResource(R.string.bangumi_detail_play))
                                        }
                                    }
                                }
                            }
                        }

                        // 收藏状态
                        item(key = "status") {
                            SegmentedGroup(title = stringResource(R.string.bangumi_detail_status)) {
                                item(key = "statusChips") {
                                    SettingBlockItem(
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            BangumiStatus.choices.forEach { choice ->
                                                FilterChip(
                                                    selected = status == choice,
                                                    onClick = {
                                                        status = choice
                                                        store.setStatus(item, choice)
                                                    },
                                                    label = {
                                                        Text(
                                                            when (choice) {
                                                                BangumiStatus.WISH -> stringResource(R.string.bangumi_status_wish)
                                                                BangumiStatus.WATCHING -> stringResource(R.string.bangumi_status_watching)
                                                                BangumiStatus.DONE -> stringResource(R.string.bangumi_status_done)
                                                                BangumiStatus.ON_HOLD -> stringResource(R.string.bangumi_status_on_hold)
                                                                else -> stringResource(R.string.bangumi_status_dropped)
                                                            },
                                                        )
                                                    },
                                                )
                                            }
                                        }
                                        if (status != null) {
                                            TextButton(
                                                onClick = {
                                                    status = null
                                                    store.setStatus(item, null)
                                                },
                                                modifier = Modifier.align(Alignment.End),
                                            ) {
                                                Text(stringResource(R.string.bangumi_detail_remove))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 基本信息
                        item(key = "meta") {
                            SegmentedGroup {
                                item(key = "metaCard") {
                                    SettingBlockItem(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        InfoLine(R.string.bangumi_detail_type, item.typeLabel.ifBlank { "—" })
                                        InfoLine(R.string.bangumi_detail_country, item.country.ifBlank { "—" })
                                        InfoLine(R.string.bangumi_detail_episodes, item.episodesLabel.ifBlank { "—" })
                                        InfoLine(R.string.bangumi_detail_date, item.date.ifBlank { "—" })
                                    }
                                }
                            }
                        }

                        // 简介
                        if (item.summary.isNotBlank()) {
                            item(key = "summary") {
                                SegmentedGroup(title = stringResource(R.string.bangumi_detail_summary)) {
                                    item(key = "summaryCard") {
                                        SettingBlockItem {
                                            Text(
                                                item.summary,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 标签
                        if (item.tags.isNotEmpty()) {
                            item(key = "tags") {
                                SegmentedGroup(title = stringResource(R.string.bangumi_detail_tags)) {
                                    item(key = "tagsCard") {
                                        SettingBlockItem {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                item.tags.take(20).forEach { tag ->
                                                    Text(
                                                        tag,
                                                        Modifier
                                                            .clip(RoundedCornerShape(50))
                                                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 打开 Bangumi 网页
                        item(key = "openWeb") {
                            SegmentedGroup {
                                item(key = "webLink") {
                                    SettingNavWidget(
                                        title = stringResource(R.string.bangumi_detail_open),
                                        description = "bgm.tv/subject/${item.id}",
                                        icon = Icons.Outlined.Language,
                                        iconPlaceholder = true,
                                        onClick = { openInBrowser(context, "https://bgm.tv/subject/${item.id}") },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoLine(label: Int, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(label),
            Modifier.width(88.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
