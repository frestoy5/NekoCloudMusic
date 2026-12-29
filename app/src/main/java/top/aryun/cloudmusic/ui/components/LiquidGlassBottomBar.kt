package top.aryun.cloudmusic.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import top.aryun.cloudmusic.ui.theme.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlin.math.roundToInt
import top.aryun.cloudmusic.ui.theme.AppTheme

/** 液态玻璃底栏的一个入口：图标 + 文案（文案由调用方先 stringResource 好）。 */
data class GlassTab(
    val icon: ImageVector,
    val label: String,
)

/**
 * 液态玻璃底栏（Kyant0/AndroidLiquidGlass · `io.github.kyant0:backdrop`）。
 *
 * 底板采样页面，再把处理过的图层导出给选中透镜，避免透镜直接显示未模糊的文字。
 * Android 12 支持模糊，13 起支持折射。更早的系统使用不透明的悬浮底板。
 */
@Composable
fun LiquidGlassBottomBar(
    tabs: List<GlassTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    if (tabs.isEmpty()) return

    val isDark = AppTheme.isDark()
    val colors = MaterialTheme.colorScheme
    val containerColor = colors.surface.copy(alpha = if (isDark) 0.58f else 0.56f)
    val pillColor = colors.primaryContainer.copy(alpha = 0.64f)
    val capsule = CircleShape
    val plate = if (backdrop != null) rememberLayerBackdrop() else null
    val interactions = remember(tabs.size) { List(tabs.size) { MutableInteractionSource() } }

    val count = tabs.size
    val safeSelected = selectedIndex.coerceIn(0, count - 1)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val selectTab by rememberUpdatedState(onSelect)
    var dragPosition by remember(count, safeSelected, rtl) { mutableStateOf<Float?>(null) }
    val pressed by interactions[safeSelected].collectIsPressedAsState()
    val pressure by animateFloatAsState(
        if (pressed || dragPosition != null) 1f else 0f,
        label = "glassPress",
    )
    val indicatorFraction by animateFloatAsState(
        targetValue = dragPosition ?: safeSelected.toFloat(),
        animationSpec = if (dragPosition != null) snap() else spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "glassTabIndicator",
    )

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        val innerPad = 6.dp
        val barHeight = 64.dp
        val tabWidth = (maxWidth - innerPad * 2) / count

        Box(
            Modifier
                .fillMaxWidth()
                .height(barHeight),
        ) {
            val base = if (backdrop != null) {
                Modifier.drawBackdrop(
                    backdrop = backdrop,
                    exportedBackdrop = plate,
                    shape = { capsule },
                    effects = {
                        vibrancy()
                        blur(8.dp.toPx())
                        lens(24.dp.toPx(), 24.dp.toPx())
                    },
                    highlight = { Highlight.Default },
                    shadow = { Shadow(radius = 14.dp, alpha = if (isDark) 0.4f else 0.16f) },
                    onDrawSurface = { drawRect(containerColor) },
                )
            } else {
                Modifier.shadow(6.dp, capsule).background(colors.surfaceContainerHigh, capsule)
            }
            Box(Modifier.fillMaxSize().then(base))

            val selection = if (plate != null) {
                Modifier.drawBackdrop(
                    backdrop = plate,
                    shape = { capsule },
                    effects = {
                        lens(10.dp.toPx(), (8.dp + 6.dp * pressure).toPx(), chromaticAberration = true)
                    },
                    highlight = { Highlight.Default.copy(alpha = 0.45f + 0.55f * pressure) },
                    shadow = { Shadow(radius = 6.dp, alpha = 0.12f * pressure) },
                    innerShadow = { InnerShadow(radius = 6.dp, alpha = 0.12f) },
                    layerBlock = {
                        scaleX = 1f + 0.04f * pressure
                        scaleY = 1f + 0.08f * pressure
                    },
                    onDrawSurface = { drawRect(pillColor) },
                )
            } else {
                Modifier.background(colors.primaryContainer, capsule)
            }
            Box(
                Modifier
                    .padding(innerPad)
                    .offset {
                        val position = indicatorFraction.coerceIn(0f, tabs.lastIndex.toFloat())
                        IntOffset((position * tabWidth.toPx()).roundToInt(), 0)
                    }
                    .width(tabWidth)
                    .fillMaxHeight()
                    .then(selection),
            )

            Row(
                Modifier
                    .fillMaxSize()
                    .padding(innerPad)
                    .selectableGroup()
                    .pointerInput(count, safeSelected, rtl) {
                        if (count < 2) return@pointerInput
                        // 以实际可见标签区为坐标系。拖动只预览位置，松手后才切换页面。
                        fun position(x: Float): Float {
                            val fraction = x / size.width.coerceAtLeast(1)
                            val logical = if (rtl) 1f - fraction else fraction
                            return (logical * count - 0.5f).coerceIn(0f, count - 1f)
                        }
                        detectHorizontalDragGestures(
                            onDragStart = { dragPosition = position(it.x) },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                dragPosition = position(change.position.x)
                            },
                            onDragCancel = { dragPosition = null },
                            onDragEnd = {
                                val target = dragPosition?.roundToInt()
                                dragPosition = null
                                if (target != null && target != safeSelected) selectTab(target)
                            },
                        )
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { index, tab ->
                    val isSelected = index == safeSelected
                    val tint by animateColorAsState(
                        targetValue = if ((dragPosition?.roundToInt() ?: safeSelected) == index) {
                            colors.onPrimaryContainer
                        } else {
                            colors.onSurface
                        },
                        label = "glassTabTint",
                    )
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(capsule)
                            .selectable(
                                selected = isSelected,
                                interactionSource = interactions[index],
                                indication = null,
                                role = Role.Tab,
                                onClick = { onSelect(index) },
                            ),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            tab.icon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            tab.label,
                            color = tint,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
