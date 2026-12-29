package top.aryun.cloudmusic.ui.components

import android.graphics.BlendMode
import android.graphics.LinearGradient
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawPlainBackdrop
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal class MiuixTopBar(val scroll: ScrollBehavior, val padding: PaddingValues)

internal val LocalMiuixTopBar = compositionLocalOf<MiuixTopBar?> { null }

@Composable
internal fun miuixTopPadding() = LocalMiuixTopBar.current?.padding?.calculateTopPadding() ?: 0.dp

@Composable
internal fun Modifier.miuixPageScroll(): Modifier {
    val bar = LocalMiuixTopBar.current ?: return this
    return nestedScroll(bar.scroll.nestedScrollConnection)
}

@Composable
internal fun MiuixPageScaffold(
    title: String,
    navigationIcon: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
    belowTitle: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val scroll = MiuixScrollBehavior()
    val fadeDistance = with(LocalDensity.current) { 32.dp.toPx() }
    val hasOverlap by remember(scroll) {
        derivedStateOf { scroll.state.heightOffset < 0f || scroll.state.contentOffset < 0f }
    }
    val surface = MiuixTheme.colorScheme.surface
    val backdrop = if (hasOverlap && Build.VERSION.SDK_INT >= 31 && LocalView.current.isHardwareAccelerated) {
        rememberLayerBackdrop {
            drawRect(surface)
            drawContent()
        }
    } else null
    val measurer = rememberTextMeasurer()
    val titleStyle = MiuixTheme.textStyles.title1
    Scaffold(
        modifier = modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        containerColor = Color.Transparent,
        topBar = {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val actionWidth = maxWidth - 112.dp
                if (actionWidth <= 0.dp) return@BoxWithConstraints
                val toolbarActions: @Composable RowScope.() -> Unit = {
                    Row(
                        modifier = Modifier.widthIn(max = actionWidth).horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        content = actions,
                    )
                }
                val width = with(LocalDensity.current) { (maxWidth - 48.dp).roundToPx().coerceAtLeast(1) }
                val compact = maxHeight < 480.dp || remember(title, titleStyle, width, measurer) {
                    measurer.measure(title, titleStyle, constraints = Constraints(maxWidth = width), maxLines = 1)
                        .hasVisualOverflow
                }
                MiuixBlurBand(backdrop, Modifier.matchParentSize()) {
                    if (compact) (-scroll.state.contentOffset / fadeDistance).coerceIn(0f, 1f)
                    else scroll.state.collapsedFraction
                }
                if (compact) {
                    SmallTopAppBar(
                        scrollBehavior = scroll,
                        title = title,
                        color = Color.Transparent,
                        navigationIcon = navigationIcon,
                        actions = toolbarActions,
                        bottomContent = belowTitle,
                    )
                } else {
                    TopAppBar(
                        title = title,
                        color = Color.Transparent,
                        scrollBehavior = scroll,
                        navigationIcon = navigationIcon,
                        actions = toolbarActions,
                        titlePadding = 24.dp,
                        bottomContent = belowTitle,
                    )
                }
            }
        },
        bottomBar = bottomBar,
    ) { padding ->
        val bar = remember(scroll, padding) { MiuixTopBar(scroll, padding) }
        CompositionLocalProvider(LocalMiuixTopBar provides bar) {
            Box(
                Modifier.fillMaxSize()
                    .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
            ) {
                content(padding)
            }
        }
    }
}

@Composable
private fun MiuixBlurBand(backdrop: Backdrop?, modifier: Modifier, intensity: () -> Float) {
    val visible by remember(intensity) { derivedStateOf { intensity() > 0f } }
    if (!visible) return
    val surface = MiuixTheme.colorScheme.surface
    val tint = remember(surface, backdrop) {
        Brush.verticalGradient(
            0f to surface.copy(alpha = if (backdrop == null) 1f else 0.56f),
            0.74f to surface.copy(alpha = if (backdrop == null) 0.98f else 0.5f),
            1f to surface.copy(alpha = 0f),
        )
    }
    val blur = if (backdrop != null && Build.VERSION.SDK_INT >= 31) {
        Modifier.drawPlainBackdrop(
            backdrop = backdrop,
            shape = { RectangleShape },
            effects = { progressiveBlur() },
        )
    } else Modifier
    Spacer(modifier.clipToBounds().graphicsLayer { alpha = intensity() }.then(blur).background(tint))
}

@RequiresApi(31)
private fun BackdropEffectScope.progressiveBlur() {
    if (!size.isSpecified || size.height <= 0f) return
    fun band(radius: Float, start: Float, end: Float): RenderEffect {
        val gradient = LinearGradient(
            0f, size.height * start, 0f, size.height * end,
            android.graphics.Color.BLACK, android.graphics.Color.TRANSPARENT, Shader.TileMode.CLAMP,
        )
        return RenderEffect.createBlendModeEffect(
            RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP),
            RenderEffect.createShaderEffect(gradient),
            BlendMode.DST_IN,
        )
    }
    renderEffect = RenderEffect.createBlendModeEffect(
        band(4.dp.toPx(), 0.82f, 1f),
        band(10.dp.toPx(), 0.58f, 0.89f),
        BlendMode.SRC_OVER,
    )
}
