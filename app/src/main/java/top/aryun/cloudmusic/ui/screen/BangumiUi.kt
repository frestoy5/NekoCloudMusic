package top.aryun.cloudmusic.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.rounded.Star
import top.aryun.cloudmusic.ui.theme.Icon
import androidx.compose.material3.MaterialTheme
import top.aryun.cloudmusic.ui.widgets.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.ui.artworkLink
import top.aryun.cloudmusic.ui.components.miuixTopPadding
import top.aryun.cloudmusic.core.bangumi.BangumiCollectionEntry
import top.aryun.cloudmusic.core.bangumi.BangumiStatus
import top.aryun.cloudmusic.core.bangumi.BangumiSubject
import java.util.Locale

@Composable
fun BangumiPosterCard(
    subject: BangumiSubject,
    showRating: Boolean,
    modifier: Modifier = Modifier,
    badge: String? = null,
    onClick: () -> Unit,
) {
    val link = artworkLink(subject, subject.cover, onClick)
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = link.onClick)
            .padding(2.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.70f)
                .then(link.modifier)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            if (subject.cover.isNotBlank()) {
                AsyncImage(
                    model = subject.cover,
                    onSuccess = { link.onLoad(it.painter) },
                    contentDescription = subject.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    Icons.Filled.Tv,
                    contentDescription = null,
                    modifier = Modifier.size(42.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (showRating && subject.ratingScore > 0.0) {
                Surface(
                    Modifier.align(Alignment.TopEnd).padding(6.dp),
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.68f),
                ) {
                    Row(
                        Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Star,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = Color(0xFFFFD54F),
                        )
                        Text(
                            String.format(Locale.US, "%.1f", subject.ratingScore),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }
            }
            if (!badge.isNullOrBlank()) {
                Surface(
                    Modifier.align(Alignment.TopStart).padding(6.dp),
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                ) {
                    Text(
                        badge,
                        Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            subject.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (subject.metaLine.isNotBlank()) {
            Text(
                subject.metaLine,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun BangumiGrid(
    items: List<BangumiSubject>,
    columns: Int,
    showRating: Boolean,
    modifier: Modifier = Modifier,
    bottomPadding: Int = 220,
    state: LazyGridState = rememberLazyGridState(),
    onClick: (BangumiSubject) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns.coerceIn(2, 3)),
        state = state,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = miuixTopPadding() + 8.dp, bottom = bottomPadding.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(items, key = { it.id }) { subject ->
            BangumiPosterCard(
                subject = subject,
                showRating = showRating,
                onClick = { onClick(subject) },
            )
        }
    }
}

@Composable
fun BangumiScheduleCard(
    subject: BangumiSubject,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val link = artworkLink(subject, subject.cover, onClick)
    Row(
        modifier
            .fillMaxWidth()
            .clickable(onClick = link.onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .width(72.dp)
                .height(102.dp)
                .then(link.modifier)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            if (subject.cover.isNotBlank()) {
                AsyncImage(
                    model = subject.cover,
                    onSuccess = { link.onLoad(it.painter) },
                    contentDescription = subject.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    Icons.Filled.Tv,
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                subject.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subject.metaLine.ifBlank { subject.date },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subject.date.isNotBlank()) {
                Text(
                    subject.date,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    maxLines = 1,
                )
            }
            if (subject.ratingScore > 0.0) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        Icons.Rounded.Star,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        String.format(Locale.US, "%.1f", subject.ratingScore) +
                            if (subject.ratingTotal > 0) " · ${subject.ratingTotal}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun BangumiStatusText(status: Int): String = when (status) {
    BangumiStatus.WISH -> stringResource(R.string.bangumi_status_wish)
    BangumiStatus.WATCHING -> stringResource(R.string.bangumi_status_watching)
    BangumiStatus.DONE -> stringResource(R.string.bangumi_status_done)
    BangumiStatus.ON_HOLD -> stringResource(R.string.bangumi_status_on_hold)
    BangumiStatus.DROPPED -> stringResource(R.string.bangumi_status_dropped)
    else -> stringResource(R.string.bangumi_status_all)
}

fun BangumiCollectionEntry.colorStatus(): Int = status
