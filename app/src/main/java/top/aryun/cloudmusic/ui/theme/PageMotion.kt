package top.aryun.cloudmusic.ui.theme

import android.os.Build
import android.view.RoundedCorner
import android.view.View
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

internal val LocalDeviceCornerRadius = staticCompositionLocalOf { 0.dp }

private fun View.cornerPixels(): Int {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val insets = rootWindowInsets
        val radius = listOf(
            RoundedCorner.POSITION_TOP_LEFT, RoundedCorner.POSITION_TOP_RIGHT,
            RoundedCorner.POSITION_BOTTOM_LEFT, RoundedCorner.POSITION_BOTTOM_RIGHT,
        ).maxOf { insets?.getRoundedCorner(it)?.radius ?: 0 }
        if (radius > 0) return radius
    }
    for (name in listOf("rounded_corner_radius_bottom", "rounded_corner_radius", "rounded_corner_radius_top")) {
        val id = resources.getIdentifier(name, "dimen", "android")
        if (id != 0) resources.getDimensionPixelSize(id).takeIf { it > 0 }?.let { return it }
    }
    return 0
}

@Composable
internal fun deviceCornerRadius(): Dp {
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    var radius by remember(view, configuration) { mutableIntStateOf(view.cornerPixels()) }
    DisposableEffect(view, configuration) {
        val listener = View.OnLayoutChangeListener { v, _, _, _, _, _, _, _, _ -> radius = v.cornerPixels() }
        view.addOnLayoutChangeListener(listener)
        onDispose { view.removeOnLayoutChangeListener(listener) }
    }
    return with(LocalDensity.current) { radius.toDp() }
}

private val pageEasing = run {
    val frequency = 2 * PI / 0.8
    val decay = frequency * 0.95
    val wave = frequency * sqrt(1 - 0.95 * 0.95)
    Easing { t ->
        (1 - exp(-decay * t) * (cos(wave * t) + decay / wave * sin(wave * t))).toFloat()
    }
}

@Composable
internal fun miuixPageMotion(pop: Boolean): androidx.compose.animation.ContentTransform {
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    return remember(direction, pop) {
        val slide = tween<androidx.compose.ui.unit.IntOffset>(500, easing = pageEasing)
        val dim = tween<Float>(500, easing = pageEasing)
        if (pop) {
            val uncover = slideInHorizontally(slide) { -it * direction / 4 } + fadeIn(dim, initialAlpha = 0.45f)
            val leave = slideOutHorizontally(slide) { it * direction }
            (uncover togetherWith leave).apply { targetContentZIndex = -1f }
        } else {
            val enter = slideInHorizontally(slide) { it * direction }
            val cover = slideOutHorizontally(slide) { -it * direction / 4 } + fadeOut(dim, targetAlpha = 0.45f)
            enter togetherWith cover
        }
    }
}

internal fun miuixTabEnter(shift: Int): EnterTransition =
    slideInHorizontally(tween(360, easing = pageEasing)) { it * shift }

internal fun miuixTabExit(shift: Int): ExitTransition =
    slideOutHorizontally(tween(360, easing = pageEasing)) { -it * shift }

@Composable
internal fun AnimatedVisibilityScope.PageLayer(content: @Composable () -> Unit) {
    val miuix = AppTheme.miuix
    val radius = LocalDeviceCornerRadius.current
    val corners = if (radius > 0.dp && transition.isRunning) {
        Modifier.clip(RoundedCornerShape(topStart = radius, bottomStart = radius))
    } else Modifier
    val layer = if (miuix) Modifier.fillMaxSize().then(corners).background(MaterialTheme.colorScheme.background) else Modifier
    Box(layer, propagateMinConstraints = true) {
        content()
    }
}
