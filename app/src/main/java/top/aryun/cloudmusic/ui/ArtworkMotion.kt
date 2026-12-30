package top.aryun.cloudmusic.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import top.aryun.cloudmusic.core.model.Artist
import top.aryun.cloudmusic.ui.theme.reveal.captureWindowSnapshot
import java.util.UUID

private val artworkBounds = BoundsTransform { _, _ ->
    tween(420, easing = CubicBezierEasing(0.22f, 0f, 0.08f, 1f))
}

internal class ArtworkPreview(
    val key: String,
    val item: Any,
    val url: String,
    val painter: Painter?,
)

internal class SearchFrame(val artwork: ArtworkPreview, val bounds: Rect, val image: ImageBitmap?)

internal class ArtworkMemory : ViewModel() {
    var incoming: ArtworkPreview? = null
    var dialog by mutableStateOf<SearchFrame?>(null)
}

private class ArtworkHostState(val nav: NavController, val shared: SharedTransitionScope)
private class ArtworkPageState(
    val scope: AnimatedVisibilityScope,
    val memory: ArtworkMemory,
    val view: android.view.View,
    val coroutineScope: CoroutineScope,
) {
    var origin = Offset.Zero
    var opening = false
}

private val LocalHost = staticCompositionLocalOf<ArtworkHostState?> { null }
private val LocalPage = staticCompositionLocalOf<ArtworkPageState?> { null }

@Composable
internal fun ArtworkHost(nav: NavController, content: @Composable () -> Unit) {
    SharedTransitionLayout {
        val host = remember(nav, this) { ArtworkHostState(nav, this) }
        CompositionLocalProvider(LocalHost provides host, content = content)
    }
}

@Composable
internal fun AnimatedVisibilityScope.ArtworkPage(entry: NavBackStackEntry, content: @Composable () -> Unit) {
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    val page = remember(this, entry, view) {
        ArtworkPageState(this, ViewModelProvider(entry)[ArtworkMemory::class.java], view, coroutineScope)
    }
    LaunchedEffect(transition.currentState, transition.targetState) {
        val frame = page.memory.dialog
        if (frame != null && transition.currentState == EnterExitState.Visible && transition.targetState == EnterExitState.Visible) {
            delay(220)
            if (page.memory.dialog === frame) page.memory.dialog = null
        }
    }
    CompositionLocalProvider(LocalPage provides page) {
        Box(Modifier.onGloballyPositioned { page.origin = it.positionOnScreen() }, propagateMinConstraints = true) {
            content()
            page.memory.dialog?.let { frame ->
                val preview = frame.artwork
                val bounds = frame.bounds
                val density = LocalDensity.current
                val background = MaterialTheme.colorScheme.background
                Box(Modifier.matchParentSize().background(background)) {
                    frame.image?.let {
                        Image(
                            it, null, contentScale = ContentScale.FillBounds,
                            modifier = Modifier.matchParentSize().drawWithContent {
                                drawContent()
                                drawRect(background, bounds.topLeft, bounds.size)
                            },
                        )
                    }
                    AsyncImage(
                        model = preview.url,
                        placeholder = preview.painter,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.absoluteOffset { bounds.topLeft.round() }
                            .size(with(density) { bounds.width.toDp() }, with(density) { bounds.height.toDp() })
                            .sharedArtwork(preview.key)
                            .clip(if (preview.item is Artist) CircleShape else RoundedCornerShape(10.dp)),
                    )
                }
            }
        }
    }
}

@Composable
internal fun movingSearchArtwork(): Boolean {
    val page = LocalPage.current ?: return false
    val transition = page.scope.transition
    return page.memory.dialog != null &&
        (transition.currentState != EnterExitState.Visible || transition.targetState != EnterExitState.Visible)
}

@Composable
private fun Modifier.sharedArtwork(key: String): Modifier {
    val host = LocalHost.current ?: return this
    val page = LocalPage.current ?: return this
    return with(host.shared) {
        sharedElement(rememberSharedContentState(key), page.scope, boundsTransform = artworkBounds)
    }
}

internal class ArtworkLink(
    val modifier: Modifier,
    val onClick: () -> Unit,
    val onLoad: (Painter) -> Unit,
)

private class Thumbnail {
    var painter: Painter? = null
    var bounds: Rect? = null
}

@Composable
internal fun artworkLink(item: Any, url: String, open: () -> Unit): ArtworkLink {
    val host = LocalHost.current
    val page = LocalPage.current
    if (host == null || page == null || url.isBlank()) return ArtworkLink(Modifier, open) {}
    val key = rememberSaveable(url) { UUID.randomUUID().toString() }
    val thumb = remember(key, url) { Thumbnail() }
    val view = LocalView.current
    val modifier = if (view === page.view) {
        Modifier.sharedArtwork(key)
    } else {
        Modifier.onGloballyPositioned {
            thumb.bounds = Rect(it.positionOnScreen() - page.origin, it.size.toSize())
        }
    }
    return ArtworkLink(modifier, click@{
        if (page.opening) return@click
        val before = host.nav.currentBackStackEntry
        val preview = ArtworkPreview(key, item, url, thumb.painter)
        val bounds = thumb.bounds
        page.opening = true
        page.coroutineScope.launch {
            try {
                if (bounds != null) {
                    val window = (view.parent as? DialogWindowProvider)?.window
                    val image = window?.let {
                        withTimeoutOrNull(100L) {
                            runCatching { captureWindowSnapshot(it, 1800)?.asImageBitmap() }.getOrNull()
                        }
                    }
                    page.memory.dialog = SearchFrame(preview, bounds, image)
                    withFrameNanos { }
                    withFrameNanos { }
                }
                if (host.nav.currentBackStackEntry != before || !view.isAttachedToWindow) {
                    page.memory.dialog = null
                    return@launch
                }
                open()
                val after = host.nav.currentBackStackEntry
                if (after != null && after != before) {
                    ViewModelProvider(after)[ArtworkMemory::class.java].incoming = preview
                } else {
                    page.memory.dialog = null
                }
            } finally {
                page.opening = false
            }
        }
    }) { thumb.painter = it }
}

@Composable
internal fun artworkPreview(): ArtworkPreview? = LocalPage.current?.memory?.incoming

@Composable
internal fun Modifier.artworkTarget(): Modifier {
    val preview = artworkPreview() ?: return this
    return sharedArtwork(preview.key)
}
