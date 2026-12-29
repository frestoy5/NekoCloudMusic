package top.aryun.cloudmusic.ui.widgets

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.aryun.cloudmusic.ui.theme.AppTheme
import top.yukonga.miuix.kmp.basic.Card as MiCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiCardDefaults
import top.yukonga.miuix.kmp.basic.Surface as MiSurface
import top.yukonga.miuix.kmp.utils.PressFeedbackType

@Composable
internal fun Surface(
    modifier: Modifier = Modifier,
    shape: Shape = RectangleShape,
    color: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = contentColorFor(color),
    shadowElevation: Dp = 0.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    if (AppTheme.miuix) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            if (onClick != null) MiSurface(
                onClick, modifier, shape = shape, color = color, contentColor = contentColor,
                shadowElevation = shadowElevation, content = content,
            ) else MiSurface(
                modifier, shape, color, contentColor, shadowElevation = shadowElevation, content = content,
            )
        }
    } else if (onClick != null) androidx.compose.material3.Surface(
        onClick, modifier, shape = shape, color = color, contentColor = contentColor,
        shadowElevation = shadowElevation, content = content,
    ) else androidx.compose.material3.Surface(
        modifier, shape, color, contentColor, shadowElevation = shadowElevation, content = content,
    )
}

@Composable
internal fun Card(
    modifier: Modifier = Modifier,
    shape: Shape = CardDefaults.shape,
    colors: CardColors = CardDefaults.cardColors(),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    when {
        AppTheme.miuix -> CompositionLocalProvider(LocalContentColor provides colors.contentColor) {
            val palette = MiCardDefaults.defaultColors(colors.containerColor, colors.contentColor)
            if (onClick == null) MiCard(modifier, colors = palette, content = content)
            else MiCard(
                modifier, colors = palette, onClick = onClick, pressFeedbackType = PressFeedbackType.Sink,
                showIndication = true, content = content,
            )
        }
        onClick != null -> androidx.compose.material3.Card(onClick, modifier, shape = shape, colors = colors, content = content)
        else -> androidx.compose.material3.Card(modifier, shape = shape, colors = colors, content = content)
    }
}

@Composable
internal fun Scaffold(
    topBar: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    if (AppTheme.miuix) top.yukonga.miuix.kmp.basic.Scaffold(topBar = topBar, content = content)
    else androidx.compose.material3.Scaffold(topBar = topBar, content = content)
}
