package top.aryun.cloudmusic.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.SavedStateHandle
import androidx.navigation.NavController
import top.aryun.cloudmusic.ui.screen.PlayerScreen

@Stable
internal class PlayerSheetState(private val savedState: SavedStateHandle?) {
    class Target(val open: Boolean, val velocity: Float)

    private var expanded by mutableStateOf(savedState?.get<Boolean>("playerExpanded") == true)
    var target by mutableStateOf<Target?>(null)
        private set
    var progress by mutableFloatStateOf(if (expanded) 1f else 0f)
        private set
    val visible by derivedStateOf { expanded || progress > 0f }
    val fullyOpen by derivedStateOf { progress == 1f }
    var card by mutableStateOf(Rect.Zero)
    var thumbnail by mutableStateOf(Rect.Zero)
    private val distance get() = card.top.coerceAtLeast(1f)

    fun settle(open: Boolean, velocity: Float = 0f) {
        expanded = open
        savedState?.set("playerExpanded", open)
        target = Target(open, velocity)
    }

    suspend fun animateTo(release: Target) {
        animate(
            initialValue = progress,
            targetValue = if (release.open) 1f else 0f,
            initialVelocity = -release.velocity / distance,
            animationSpec = spring(dampingRatio = 0.93f, stiffness = 250f, visibilityThreshold = 0.001f),
        ) { value, _ ->
            if (target === release) progress = value.coerceIn(0f, 1f)
        }
    }

    @Composable
    fun dragModifier(): Modifier = Modifier.draggable(
        orientation = Orientation.Vertical,
        state = rememberDraggableState { delta ->
            progress = (progress - delta / distance).coerceIn(0f, 1f)
        },
        onDragStarted = { target = null },
        onDragStopped = { velocity ->
            val projected = progress - velocity * 0.2f / distance
            val threshold = if (expanded) 0.68f else 0.32f
            settle(projected > threshold, velocity)
        },
    )
}

internal fun LayoutCoordinates.playerBounds() = Rect(positionInRoot(), size.toSize())

private fun DrawScope.drawMovingCover(
    artwork: GraphicsLayer,
    start: Rect,
    end: Rect,
    progress: Float,
    path: Path,
) {
    if (start.isEmpty || end.isEmpty || end.center.x !in 0f..size.width) return
    val offset = (start.bottom - end.bottom) * progress * (1f - progress)
    val bounds = lerp(start, end, progress).translate(0f, offset)
    val scale = bounds.width / end.width
    path.reset()
    path.addRoundRect(RoundRect(bounds, CornerRadius(14.dp.toPx() * (1f - progress))))
    clipPath(path) {
        withTransform({
            translate(bounds.left, bounds.top)
            scale(scale, scale, Offset.Zero)
        }) { drawLayer(artwork) }
    }
}

@Composable
internal fun PlayerSheet(nav: NavController, state: PlayerSheetState) {
    if (!state.visible) return
    BackHandler { state.settle(false) }
    val target = state.target
    LaunchedEffect(state, target) {
        if (target != null) state.animateTo(target)
    }
    val artwork = rememberGraphicsLayer()
    var destination by remember { mutableStateOf(Rect.Zero) }
    val path = remember { Path() }
    val coverPath = remember { Path() }
    val coverModifier = Modifier
        .onGloballyPositioned { destination = it.playerBounds() }
        .drawWithContent {
            if (state.fullyOpen) drawContent()
            else artwork.record { this@drawWithContent.drawContent() }
        }

    Box(
        Modifier
            .fillMaxSize()
            .then(state.dragModifier())
            .drawWithContent {
                val p = state.progress
                if (p == 1f || state.card.isEmpty) {
                    drawContent()
                    return@drawWithContent
                }
                if (p == 0f) return@drawWithContent
                val bounds = lerp(state.card, Rect(Offset.Zero, size), p)
                val radius = (16f + 8f * p).dp.toPx() * ((1f - p) * 6f).coerceAtMost(1f)
                path.reset()
                path.addRoundRect(RoundRect(bounds, CornerRadius(radius)))
                clipPath(path) {
                    this@drawWithContent.drawContent()
                    drawMovingCover(artwork, state.thumbnail, destination, p, coverPath)
                }
            }
            .graphicsLayer { alpha = (state.progress * 6f).coerceAtMost(1f) },
    ) {
        PlayerScreen(
            nav = nav,
            onCollapse = { state.settle(false) },
            contentModifier = Modifier
                .drawWithContent {
                    translate(top = state.card.top * (1f - state.progress)) {
                        this@drawWithContent.drawContent()
                    }
                }
                .graphicsLayer { alpha = ((state.progress - 0.22f) * 2.4f).coerceIn(0.01f, 1f) },
            coverModifier = coverModifier,
        )
    }
}
