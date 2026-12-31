package top.aryun.cloudmusic.ui.widgets

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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
    if (onClick != null) {
        androidx.compose.material3.Surface(
            onClick, modifier, shape = shape, color = color, contentColor = contentColor,
            shadowElevation = shadowElevation, content = content,
        )
    } else {
        androidx.compose.material3.Surface(
            modifier, shape, color, contentColor, shadowElevation = shadowElevation, content = content,
        )
    }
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
        onClick != null -> androidx.compose.material3.Card(onClick, modifier, shape = shape, colors = colors, content = content)
        else -> androidx.compose.material3.Card(modifier, shape = shape, colors = colors, content = content)
    }
}
