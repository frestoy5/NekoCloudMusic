package top.aryun.cloudmusic.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import android.net.Uri
import kotlinx.coroutines.delay
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.ui.theme.AppTheme

/**
 * 启动动画：透明背景的动漫图 + 主题背景/可调透明度。
 * 叠在主界面之上，透明度小于 1 时能看到后面的页面；点击可跳过。
 */
@Composable
fun LaunchSplashScreen(onFinished: () -> Unit) {
    val store = AppGraph.store
    val themeBackground = androidx.compose.material3.MaterialTheme.colorScheme.background
    val background = themeBackground
    val backgroundAlpha = store.launchBackgroundAlpha
    val durationMs = store.launchDurationMs
    val mediaUri = store.launchMediaUri
    val mediaType = store.launchMediaType

    val scale = remember { Animatable(0.84f) }
    val fade = remember { Animatable(0f) }
    val floatTransition = rememberInfiniteTransition(label = "launch-float")
    val float by floatTransition.animateFloat(
        initialValue = -7f,
        targetValue = 7f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "launch-bounce",
    )

    LaunchedEffect(Unit) {
        scale.animateTo(
            targetValue = 1f,
            animationSpec = tween(680, easing = FastOutSlowInEasing),
        )
    }
    LaunchedEffect(Unit) {
        fade.animateTo(1f, tween(420))
        delay((durationMs - 420 - 280).coerceAtLeast(0).toLong())
        fade.animateTo(0f, tween(280))
        onFinished()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(background.copy(alpha = backgroundAlpha))
            .pointerInput(Unit) {
                detectTapGestures { onFinished() }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (mediaUri.isNotBlank()) {
            LaunchMedia(
                uri = mediaUri,
                mediaType = mediaType,
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .widthIn(max = 480.dp)
                    .aspectRatio(
                        if (mediaType == "video") 16f / 9f else 438f / 389f,
                        matchHeightConstraintsFirst = false,
                    )
                    .graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                        alpha = fade.value
                        translationY = float
                    },
            )
        } else {
            Image(
                painter = painterResource(R.drawable.launch_anime),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .widthIn(max = 440.dp)
                    .aspectRatio(438f / 389f, matchHeightConstraintsFirst = false)
                    .graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                        alpha = fade.value
                        translationY = float
                    },
            )
        }
    }
}

/** 自定义启动素材：图片 / GIF 用 Coil，视频用 Media3 静音循环。 */
@Composable
private fun LaunchMedia(
    uri: String,
    mediaType: String,
    modifier: Modifier = Modifier,
) {
    if (mediaType == "video") {
        val context = LocalContext.current
        val player = remember(uri) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(Uri.parse(uri)))
                repeatMode = ExoPlayer.REPEAT_MODE_ONE
                volume = 0f
                playWhenReady = true
                prepare()
            }
        }
        DisposableEffect(player) {
            onDispose { player.release() }
        }
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                    this.player = player
                }
            },
            update = { view -> view.player = player },
            modifier = modifier,
        )
    } else {
        AsyncImage(
            model = uri,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier,
        )
    }
}

private fun launchColor(spec: String, fallback: Color): Color =
    if (spec == "theme") {
        fallback
    } else {
        runCatching { Color(android.graphics.Color.parseColor(spec)) }.getOrDefault(fallback)
    }
