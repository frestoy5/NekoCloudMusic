package top.aryun.cloudmusic.ui.screen

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.model.LyricLine
import top.aryun.cloudmusic.ui.components.PageLoader
import kotlin.math.abs

/**
 * 移植自 NeriPlayer 的沉浸歌词视图（SyncedLyricsView 的精简实现）。
 *
 * 与 YuefanBox 原歌词视图的区别：
 *  - 当前行居中，按行距缩放 / 淡出，远行在 Android 12+ 加轻微模糊；
 *  - 当前行按行时长从左到右填充高亮色；
 *  - 译文显示在原文下方。
 *
 * 不引入 Accompanist 歌词库，直接用 YuefanBox 的 [LyricLine] 驱动。
 */
@Composable
internal fun NeriImmersiveLyrics(
    songKey: String,
    lyrics: List<LyricLine>,
    activeIndex: Int,
    positionMs: Long,
    style: LyricStyle,
    autoScroll: Boolean,
    loading: Boolean,
    tip: String?,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (lyrics.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (loading) {
                PageLoader()
            } else {
                Text(
                    tip ?: stringResource(R.string.pl_lyric_none),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 32.dp),
                )
            }
        }
        return
    }

    val listState = remember(songKey) { LazyListState() }
    var paneHeightPx by remember { mutableStateOf(0) }

    LaunchedEffect(activeIndex, paneHeightPx, autoScroll, songKey) {
        if (!autoScroll || activeIndex < 0 || paneHeightPx <= 0) return@LaunchedEffect
        runCatching { listState.animateScrollToItem(activeIndex) }
    }
    // 用户手动滑动松手后，如果当前行已经不在可见区，下一次位置变化时追回去
    LaunchedEffect(activeIndex, paneHeightPx, autoScroll, listState.isScrollInProgress) {
        if (!autoScroll || activeIndex < 0 || paneHeightPx <= 0) return@LaunchedEffect
        if (listState.isScrollInProgress) return@LaunchedEffect
        val visible = listState.layoutInfo.visibleItemsInfo.any { it.index == activeIndex }
        if (!visible) runCatching { listState.animateScrollToItem(activeIndex) }
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        // 上下留出足够空间让当前行稳定在中间
        val centerPadding = (maxHeight * 0.36f).coerceAtLeast(64.dp)
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { paneHeightPx = it.height },
            contentPadding = PaddingValues(vertical = centerPadding),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            itemsIndexed(lyrics, key = { index, line -> "$index:${line.timeMs}" }) { index, line ->
                NeriImmersiveLyricLine(
                    line = line,
                    nextTimeMs = lyrics.getOrNull(index + 1)?.timeMs,
                    active = index == activeIndex,
                    distance = abs(index - activeIndex),
                    positionMs = positionMs,
                    style = style,
                    onClick = { onSeek(line.timeMs) },
                )
            }
        }
    }
}

@Composable
private fun NeriImmersiveLyricLine(
    line: LyricLine,
    nextTimeMs: Long?,
    active: Boolean,
    distance: Int,
    positionMs: Long,
    style: LyricStyle,
    onClick: () -> Unit,
) {
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant
    val activeColor = MaterialTheme.colorScheme.primary

    val scaleTarget = when {
        active -> 1.06f
        distance == 1 -> 0.95f
        else -> 0.88f
    }
    val alphaTarget = when {
        active -> 1f
        distance == 1 -> 0.55f
        else -> 0.34f
    }
    val animationSpec = if (style.animate) {
        spring<Float>(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow)
    } else {
        snap()
    }
    val scale by animateFloatAsState(scaleTarget, animationSpec, label = "immersiveLyricScale")
    val alpha by animateFloatAsState(alphaTarget, animationSpec, label = "immersiveLyricAlpha")

    val endTimeMs = nextTimeMs?.takeIf { it > line.timeMs } ?: (line.timeMs + 5_000L)
    val progressTarget = if (active) {
        ((positionMs - line.timeMs).toFloat() / (endTimeMs - line.timeMs).coerceAtLeast(1L))
            .coerceIn(0f, 1f)
    } else {
        0f
    }
    val progress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = if (style.animate) tween(400) else snap(),
        label = "immersiveLyricProgress",
    )

    val blurRadius: Dp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        when {
            distance >= 2 -> 2.5.dp
            distance == 1 -> 1.2.dp
            else -> 0.dp
        }
    } else {
        0.dp
    }

    val baseSize = 20.sp * style.fontSize
    val weight = if (active) FontWeight.Bold else FontWeight.Normal

    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
            .then(if (blurRadius > 0.dp) Modifier.blur(blurRadius) else Modifier)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 24.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth()) {
            Text(
                text = line.text,
                fontSize = baseSize,
                fontWeight = weight,
                color = inactiveColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            if (active && progress > 0f) {
                Text(
                    text = line.text,
                    fontSize = baseSize,
                    fontWeight = weight,
                    color = activeColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawWithContent {
                            clipRect(right = size.width * progress) {
                                this@drawWithContent.drawContent()
                            }
                        },
                )
            }
        }
        if (style.showTranslation) {
            line.translation?.takeIf { it.isNotBlank() }?.let { translation ->
                Text(
                    text = translation,
                    fontSize = 14.sp * style.fontSize,
                    fontWeight = FontWeight.Normal,
                    color = if (active) inactiveColor else inactiveColor.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                )
            }
        }
    }
}
