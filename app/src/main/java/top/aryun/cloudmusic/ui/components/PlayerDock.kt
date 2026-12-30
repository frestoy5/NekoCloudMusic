package top.aryun.cloudmusic.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.Surface

internal class DockScroll(private val threshold: Float) : NestedScrollConnection {
    private var distance = 0f
    var compact by mutableStateOf(false)
        private set

    fun expand() {
        distance = 0f
        compact = false
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero
        val dy = consumed.y + available.y
        if (abs(consumed.x + available.x) > abs(dy)) return Offset.Zero
        if (dy * distance < 0f) distance = 0f
        distance += dy
        if (abs(distance) >= threshold) {
            compact = distance < 0f
            distance = 0f
        }
        return Offset.Zero
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        distance = 0f
        return Velocity.Zero
    }
}

@Composable
internal fun PlayerDock(
    scroll: DockScroll,
    tab: GlassTab?,
    modifier: Modifier = Modifier,
    mini: @Composable () -> Unit,
    navigation: @Composable () -> Unit,
) {
    val fraction by key(scroll) {
        animateFloatAsState(
            targetValue = if (tab != null && scroll.compact) 1f else 0f,
            animationSpec = tween(260),
            label = "compactNavigation",
        )
    }
    val bottomInset = WindowInsets.navigationBars.getBottom(LocalDensity.current)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
            Column(Modifier.padding(start = 60.dp * fraction)) { mini() }
            if (tab != null && fraction > 0f) {
                Surface(
                    onClick = scroll::expand,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .size(52.dp)
                        .semantics {
                            expand {
                                scroll.expand()
                                true
                            }
                        }
                        .graphicsLayer {
                            alpha = fraction
                            scaleX = fraction
                            scaleY = fraction
                            translationY = (1f - fraction) * 44.dp.toPx()
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(tab.icon, tab.label, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        Box(
            Modifier
                .layout { measurable, constraints ->
                    val bar = measurable.measure(constraints)
                    val travel = (bar.height - bottomInset - 6.dp.roundToPx()).coerceAtLeast(0)
                    layout(bar.width, bar.height - (travel * fraction).roundToInt()) {
                        if (fraction < 1f) bar.placeRelative(0, 0)
                    }
                }
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.1f, 0f)
                    scaleX = 1f - 0.8f * fraction
                    scaleY = 1f - 0.45f * fraction
                    alpha = (1f - fraction * 1.5f).coerceAtLeast(0f)
                },
        ) { navigation() }
    }
}
