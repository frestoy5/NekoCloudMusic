package top.aryun.cloudmusic.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import top.aryun.cloudmusic.BuildConfig
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.model.Source
import top.aryun.cloudmusic.ui.components.labelText

private const val WELCOME_PAGES = 3

/** 首次启动的欢迎界面：三页引导，支持跳过；完成后写回 SessionStore。 */
@Composable
fun WelcomeScreen(onDone: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { WELCOME_PAGES })
    val scope = rememberCoroutineScope()
    var exiting by remember { mutableStateOf(false) }
    var finishing by remember { mutableStateOf(false) }
    val finish = { exiting = true }
    LaunchedEffect(finishing) {
        if (finishing) {
            delay(900)
            exiting = true
        }
    }
    LaunchedEffect(exiting) {
        if (exiting) {
            delay(280)
            onDone()
        }
    }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val buttonScale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 520f),
        label = "welcome-button-scale",
    )

    Box(Modifier.fillMaxSize()) {
    AnimatedVisibility(
        visible = !exiting,
        enter = fadeIn(tween(380)) + scaleIn(initialScale = 0.97f, animationSpec = tween(380)),
        exit = fadeOut(tween(260)) + scaleOut(targetScale = 0.97f, animationSpec = tween(260)),
        modifier = Modifier.fillMaxSize(),
    ) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.welcome_icon),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(32.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    "YueFanBox",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = finish) {
                Text(stringResource(R.string.welcome_skip))
            }
        }
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) { page ->
            WelcomePage(page)
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LinearProgressIndicator(
                progress = { (pagerState.currentPage + 1).toFloat() / WELCOME_PAGES },
                modifier = Modifier.weight(1f),
                strokeCap = StrokeCap.Round,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                "${pagerState.currentPage + 1} / $WELCOME_PAGES",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(18.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (pagerState.currentPage > 0) {
                TextButton(onClick = {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                }) {
                    Text(stringResource(R.string.welcome_prev))
                }
            }
            Button(
                onClick = {
                    if (pagerState.currentPage == WELCOME_PAGES - 1) {
                        finishing = true
                    } else {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    }
                },
                interactionSource = interactionSource,
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        scaleX = buttonScale
                        scaleY = buttonScale
                    },
            ) {
                Text(
                    stringResource(
                        if (pagerState.currentPage == WELCOME_PAGES - 1) R.string.welcome_start
                        else R.string.welcome_next,
                    ),
                )
            }
        }
        Spacer(Modifier.height(28.dp))
    }
    }
    CelebrationBurst(active = finishing || exiting)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WelcomePage(page: Int) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        when (page) {
            0 -> {
                Image(
                    painter = painterResource(R.drawable.welcome_icon),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(190.dp),
                )
                Spacer(Modifier.height(28.dp))
                WelcomeTitle(stringResource(R.string.welcome_page1_title))
                WelcomeBody(stringResource(R.string.welcome_page1_desc))
            }

            1 -> {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    modifier = Modifier.size(140.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(72.dp),
                        )
                    }
                }
                Spacer(Modifier.height(28.dp))
                WelcomeTitle(stringResource(R.string.welcome_page2_title))
                WelcomeBody(stringResource(R.string.welcome_page2_desc))
                Spacer(Modifier.height(18.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Source.entries.filter { it != Source.LOCAL }.forEach { source ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                source.labelText(),
                                Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }

            else -> {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                    modifier = Modifier.size(140.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(72.dp),
                        )
                    }
                }
                Spacer(Modifier.height(28.dp))
                WelcomeTitle(stringResource(R.string.welcome_page3_title))
                WelcomeBody(stringResource(R.string.welcome_page3_desc))
            }
        }
    }
}

private data class WelcomeConfetti(
    val angle: Float,
    val speed: Float,
    val spin: Float,
    val width: Float,
    val height: Float,
    val colorIndex: Int,
)

/** 参考 NeriPlayer 的完成页彩带：从底部操作区向上散开再受重力回落。 */
@Composable
private fun CelebrationBurst(active: Boolean) {
    if (!active) return
    val colors = MaterialTheme.colorScheme
    val palette = listOf(colors.primary, colors.tertiary, colors.secondary, colors.primaryContainer, colors.error)
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(1150, easing = LinearOutSlowInEasing))
    }
    val confetti = remember {
        val random = Random(seed = 20261121)
        List(42) {
            WelcomeConfetti(
                angle = (-PI.toFloat() * (0.12f + random.nextFloat() * 0.76f)),
                speed = 0.45f + random.nextFloat() * 0.75f,
                spin = (random.nextFloat() - 0.5f) * 4f,
                width = 6f + random.nextFloat() * 8f,
                height = 10f + random.nextFloat() * 10f,
                colorIndex = random.nextInt(5),
            )
        }
    }
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .clearAndSetSemantics { },
    ) {
        val t = progress.value
        val center = Offset(size.width / 2f, size.height * 0.88f)
        val glowRadius = size.maxDimension * (0.15f + 0.55f * t)
        drawCircle(
            brush = Brush.radialGradient(
                0f to colors.primary.copy(alpha = 0.28f * (1f - t)),
                1f to Color.Transparent,
                center = center,
                radius = glowRadius,
            ),
            radius = glowRadius,
            center = center,
        )
        val travel = 1f - (1f - t) * (1f - t)
        confetti.forEach { piece ->
            val distance = piece.speed * size.minDimension * 0.9f * travel
            val gravity = size.height * 0.32f * t * t
            val position = center + Offset(cos(piece.angle) * distance, sin(piece.angle) * distance + gravity)
            val alpha = (1f - t * t).coerceIn(0f, 1f)
            val pieceSize = Size(piece.width.dp.toPx() * 0.6f, piece.height.dp.toPx() * 0.6f)
            rotate(degrees = piece.spin * 360f * t, pivot = position) {
                drawRoundRect(
                    color = palette[piece.colorIndex].copy(alpha = alpha),
                    topLeft = position - Offset(pieceSize.width / 2f, pieceSize.height / 2f),
                    size = pieceSize,
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
            }
        }
    }
}

@Composable
private fun WelcomeTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(14.dp))
}

@Composable
private fun WelcomeBody(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        lineHeight = MaterialTheme.typography.bodyLarge.lineHeight * 1.25f,
    )
}
