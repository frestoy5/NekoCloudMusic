package top.aryun.cloudmusic.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

internal data class SwipeAction(val icon: ImageVector, val label: String, val perform: () -> Unit)

/** 末项为主操作。短滑露出按钮，完整滑动直接执行主操作；三点按钮共用同一个展开状态。 */
@Composable
internal fun SwipeActionRow(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    actions: List<SwipeAction>,
    content: @Composable (revealed: Boolean) -> Unit,
) {
    val density = LocalDensity.current
    val width = 52.dp * actions.size
    val menuPx = with(density) { width.toPx() }
    val fling = with(density) { 200.dp.toPx() }
    var rowPx by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var drag by remember { mutableFloatStateOf(0f) }
    val distance by animateFloatAsState(
        targetValue = if (dragging) drag else if (expanded) menuPx else 0f,
        animationSpec = if (dragging) snap() else spring(dampingRatio = 0.86f, stiffness = 520f),
        label = "listActions",
    )
    val fullSwipe = maxOf(menuPx * 1.35f, rowPx * 0.75f)
    val reveal = with(density) { distance.coerceIn(0f, menuPx).toDp() }
    val extra = with(density) { (distance - menuPx).coerceAtLeast(0f).toDp() }
    Box(
        Modifier.fillMaxWidth().clipToBounds()
            .onSizeChanged { rowPx = it.width.toFloat() }
            .draggable(
                orientation = Orientation.Horizontal,
                reverseDirection = LocalLayoutDirection.current == LayoutDirection.Rtl,
                state = rememberDraggableState { delta -> drag = (drag - delta).coerceIn(0f, rowPx) },
                onDragStarted = {
                    drag = distance
                    dragging = true
                    if (!expanded) onExpandedChange(false)
                },
                onDragStopped = { velocity ->
                    dragging = false
                    when {
                        drag >= fullSwipe -> {
                            onExpandedChange(false)
                            actions.last().perform()
                        }
                        velocity < -fling -> onExpandedChange(true)
                        velocity > fling -> onExpandedChange(false)
                        else -> onExpandedChange(drag > menuPx / 2)
                    }
                },
            ),
    ) {
        Box(Modifier.padding(end = reveal).offset(x = -extra)) {
            content(distance > 1f)
        }
        if (distance > 1f) {
            Box(
                Modifier.matchParentSize().padding(end = 12.dp, top = 2.dp, bottom = 2.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(Modifier.width(reveal + extra).clipToBounds(), contentAlignment = Alignment.CenterEnd) {
                    Row(
                        Modifier.requiredWidth(width + extra),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        actions.forEachIndexed { index, action ->
                            val primary = index == actions.lastIndex
                            IconButton(
                                onClick = {
                                    onExpandedChange(false)
                                    action.perform()
                                },
                                modifier = Modifier.fillMaxHeight().then(
                                    if (primary) Modifier.weight(1f) else Modifier.width(48.dp),
                                ),
                                shape = CircleShape,
                                colors = if (primary) {
                                    IconButtonDefaults.filledIconButtonColors()
                                } else {
                                    IconButtonDefaults.filledTonalIconButtonColors()
                                },
                            ) { Icon(action.icon, action.label) }
                        }
                    }
                }
            }
        }
    }
}
