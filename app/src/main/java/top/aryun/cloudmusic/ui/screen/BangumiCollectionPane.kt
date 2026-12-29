package top.aryun.cloudmusic.ui.screen

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import top.aryun.cloudmusic.ui.widgets.FilterChip
import top.aryun.cloudmusic.ui.theme.Icon
import androidx.compose.material3.MaterialTheme
import top.aryun.cloudmusic.ui.widgets.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.ui.components.miuixTopPadding
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.bangumi.BangumiCollectionEntry
import top.aryun.cloudmusic.core.bangumi.BangumiStatus

@Composable
fun BangumiCollectionPane(
    entries: List<BangumiCollectionEntry>,
    filter: Int,
    query: String,
    onFilter: (Int) -> Unit,
    onQuery: (String) -> Unit,
    onClick: (BangumiCollectionEntry) -> Unit,
) {
    val store = AppGraph.bangumiStore
    val settingsRev by store.settingsRevision.collectAsStateWithLifecycle()
    val showRating = remember(settingsRev) { store.showRating }
    val columns = remember(settingsRev) { store.gridColumns }
    val filtered = entries.filter { entry ->
        (filter == 0 || entry.status == filter) &&
            (query.isBlank() || entry.subject.title.contains(query.trim(), ignoreCase = true) ||
                entry.subject.name.contains(query.trim(), ignoreCase = true))
    }

    Column(Modifier.fillMaxSize().padding(top = miuixTopPadding())) {
        OutlinedTextField(
            value = query,
            onValueChange = onQuery,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            singleLine = true,
            placeholder = stringResource(R.string.bangumi_collection_search_hint),
            leadingIcon = {
                Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.bangumi_collection_search))
            },
        )
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BangumiStatus.filters.forEach { status ->
                FilterChip(
                    selected = filter == status,
                    onClick = { onFilter(status) },
                    label = { Text(BangumiStatusText(status)) },
                )
            }
        }
        if (filtered.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(R.string.bangumi_collection_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns.coerceIn(2, 3)),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 16.dp, end = 16.dp, top = 8.dp, bottom = 220.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(filtered, key = { it.subject.id }) { entry ->
                    BangumiPosterCard(
                        subject = entry.subject,
                        showRating = showRating,
                        badge = BangumiStatusText(entry.status),
                        onClick = { onClick(entry) },
                    )
                }
            }
        }
    }
}
