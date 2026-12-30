package top.aryun.cloudmusic.ui.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import top.aryun.cloudmusic.ui.theme.AppTheme
import top.yukonga.miuix.kmp.basic.BasicComponent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import top.aryun.cloudmusic.ui.widgets.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import top.aryun.cloudmusic.ui.widgets.FilledTonalButton
import top.aryun.cloudmusic.ui.theme.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.model.Source
import top.aryun.cloudmusic.core.model.Song
import java.util.Locale

/** 只让正文滚动，顶栏和返回按钮始终可见。 */
@Composable
internal fun PinnedHeaderColumn(
    modifier: Modifier,
    topBar: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier) {
        topBar()
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), content = content)
    }
}

/** 封面图（占位 + 圆角）。 */
@Composable
fun Cover(
    url: String,
    modifier: Modifier = Modifier,
    corner: Int = 10,
    contentScale: ContentScale = ContentScale.Crop,
    placeholder: androidx.compose.ui.graphics.painter.Painter? = null,
    onLoad: ((androidx.compose.ui.graphics.painter.Painter) -> Unit)? = null,
) {
    val shape = RoundedCornerShape(corner.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        if (url.isEmpty()) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        } else {
            AsyncImage(
                model = url,
                placeholder = placeholder,
                onSuccess = { onLoad?.invoke(it.painter) },
                contentDescription = null,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** 毫秒 → mm:ss */
fun formatDuration(ms: Long): String {
    if (ms <= 0) return "0:00"
    val total = ms / 1000
    return "%d:%02d".format(total / 60, total % 60)
}

/**
 * 分钟数 → 人话标签：「30 分钟」/「1 小时」/「1 小时 30 分」。
 * 设置里的时长滑杆和长时长确认弹框共用同一个函数，保证两处显示的阈值一字不差。
 */
@Composable
fun minutesLabel(minutes: Int): String = when {
    minutes >= 60 && minutes % 60 == 0 -> stringResource(R.string.set_hours, minutes / 60)
    minutes >= 60 -> stringResource(R.string.set_hours_minutes, minutes / 60, minutes % 60)
    else -> stringResource(R.string.set_minutes, minutes)
}

/**
 * 播放量的紧凑写法：单位**随语言变**，不能统一翻成一个词。
 *  - 中文：1.2万 / 1.3亿
 *  - 日文：1.2万 / 1.3億（「億」不是「亿」）
 *  - 其它（含英文）：12K / 1.3M / 1.2B
 *
 * 依据是 [Locale.getDefault]——AppLocale.wrap 已经把进程默认 Locale
 * 设成了设置里选的语言（跟随系统时还原则是系统语言）。
 */
fun formatCount(n: Long): String = when (Locale.getDefault().language) {
    Locale.CHINESE.language -> when {
        n >= 100_000_000 -> "%.1f亿".format(n / 100_000_000.0)
        n >= 10_000 -> "%.1f万".format(n / 10_000.0)
        else -> n.toString()
    }

    Locale.JAPANESE.language -> when {
        n >= 100_000_000 -> "%.1f億".format(n / 100_000_000.0)
        n >= 10_000 -> "%.1f万".format(n / 10_000.0)
        else -> n.toString()
    }

    else -> when {
        n >= 1_000_000_000 -> "%.1fB".format(n / 1_000_000_000.0)
        n >= 1_000_000 -> "%.1fM".format(n / 1_000_000.0)
        n >= 1_000 -> "%.1fK".format(n / 1_000.0)
        else -> n.toString()
    }
}

/**
 * 源的**显示名**，随界面语言切换（中文 / 日本語 / English）。
 *
 * ⚠ 与 [Source.label] 的分工：`label` 是写死的中文，**只喂 NPLogger**（日志不翻译）；
 * 凡是进界面的文案一律走这里。这样 `core/model` 不必依赖 R，也顺带给
 * 「日志恒中文」划出了一条硬边界。
 *
 * 用法：`stringResource(R.string.srch_in_source, source.labelText())`、
 * `Text(detail?.name ?: source.labelText())`。
 */
@Composable
fun Source.labelText(): String = stringResource(
    when (this) {
        Source.NETEASE -> R.string.src_netease
        Source.QQ -> R.string.src_qq
        Source.KUWO -> R.string.src_kuwo
        Source.KUGOU -> R.string.src_kugou
        Source.BILIBILI -> R.string.src_bilibili
        Source.YOUTUBE -> R.string.src_youtube
        Source.MIGU -> R.string.src_migu
        Source.LOCAL -> R.string.src_local
    },
)

/** 区块标题 */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = if (AppTheme.miuix) FontWeight.Medium else null,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (trailing != null) {
            trailing()
        } else if (action != null && onAction != null) {
            FilledTonalButton(onClick = onAction) {
                Text(action, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** 歌曲列表行（支持选中态与长按进入多选）。 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SongRow(
    song: Song,
    position: Int,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showCover: Boolean = false,
    showDuration: Boolean = true,
    playing: Boolean = false,
    selecting: Boolean = false,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
    expressive: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    if (AppTheme.miuix) {
        val highlight = selected || (playing && !selecting)
        BasicComponent(
            modifier = modifier.padding(horizontal = 12.dp)
                .clip(miuixRowShape(position, count))
                .background(if (highlight) colors.primaryContainer else colors.surface)
                .combinedClickable(onLongClick = onLongClick, onClick = onClick),
            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            startAction = {
                when {
                    selecting -> Checkbox(selected, null)
                    showCover -> Cover(song.cover, Modifier.size(44.dp), corner = 10)
                    else -> Text(
                        (position + 1).toString(),
                        Modifier.width(28.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (highlight) colors.primary else colors.onSurfaceVariant,
                    )
                }
            },
            endActions = {
                if (showDuration && song.durationMs > 0) {
                    Text(
                        formatDuration(song.durationMs),
                        modifier = Modifier.align(Alignment.CenterVertically),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
                trailing?.invoke()
            },
        ) {
            Text(
                song.name, style = MaterialTheme.typography.titleMedium,
                color = if (highlight) colors.primary else colors.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOf(song.artist, song.albumName).filter { it.isNotEmpty() }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        return
    }
    val segmentShape = segmentedItemShape(position, count)
    SegmentedListItem(
        selected = selected || (playing && !selecting),
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = if (expressive) {
            modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 1.dp)
        } else {
            modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 1.dp)
        },
        shapes = if (expressive) {
            ListItemDefaults.shapes(
                shape = segmentShape,
                pressedShape = RoundedCornerShape(16.dp),
                selectedShape = segmentShape,
                focusedShape = segmentShape,
                hoveredShape = segmentShape,
            )
        } else {
            ListItemDefaults.segmentedShapes(position, count)
        },
        colors = ListItemDefaults.segmentedColors(
            containerColor = if (expressive) colors.surfaceBright else colors.surfaceContainerLow,
            selectedContainerColor = if (selecting) colors.secondaryContainer else colors.primaryContainer,
            selectedContentColor = if (selecting) colors.onSecondaryContainer else colors.onPrimaryContainer,
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        leadingContent = {
            when {
                selecting -> Checkbox(checked = selected, onCheckedChange = null)
                !showCover -> Text(
                    (position + 1).toString(),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.width(28.dp),
                )
                else -> Cover(url = song.cover, modifier = Modifier.size(44.dp), corner = 14)
            }
        },
        supportingContent = {
            Text(
                buildString {
                    if (song.artist.isNotEmpty()) append(song.artist)
                    if (song.albumName.isNotEmpty()) {
                        if (isNotEmpty()) append(" · ")
                        append(song.albumName)
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showDuration && song.durationMs > 0) {
                    Text(formatDuration(song.durationMs), style = MaterialTheme.typography.labelMedium)
                }
                trailing?.invoke()
            }
        },
    ) {
        Text(
            song.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 加载中 */
@Composable
fun Loading(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        PageLoader()
    }
}

/** 空态 / 错误态 */
@Composable
fun StateTip(
    text: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (actionText != null && onAction != null) {
            Spacer(Modifier.height(8.dp))
            FilledTonalButton(onClick = onAction) { Text(actionText) }
        }
    }
}

/** 标签 chip */
@Composable
fun Chip(text: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
