@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package top.aryun.cloudmusic.ui.widgets

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.SliderState
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape

@Composable
internal fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape,
    colors: ButtonColors? = null,
    contentPadding: PaddingValues? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    androidx.compose.material3.Button(
        onClick, modifier, enabled, shape, colors ?: ButtonDefaults.buttonColors(),
        contentPadding = contentPadding ?: ButtonDefaults.ContentPadding,
        interactionSource = interactionSource, content = content,
    )
}

@Composable
internal fun TextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors? = null,
    contentPadding: PaddingValues? = null,
    content: @Composable RowScope.() -> Unit,
) {
    androidx.compose.material3.TextButton(
        onClick, modifier, enabled, colors = colors ?: ButtonDefaults.textButtonColors(),
        contentPadding = contentPadding ?: ButtonDefaults.TextButtonContentPadding, content = content,
    )
}

@Composable
internal fun OutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.outlinedShape,
    contentPadding: PaddingValues? = null,
    content: @Composable RowScope.() -> Unit,
) {
    androidx.compose.material3.OutlinedButton(
        onClick, modifier, enabled, shape, contentPadding = contentPadding ?: ButtonDefaults.ContentPadding, content = content,
    )
}

@Composable
internal fun FilledTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues? = null,
    content: @Composable RowScope.() -> Unit,
) {
    androidx.compose.material3.FilledTonalButton(
        onClick, modifier, enabled, contentPadding = contentPadding ?: ButtonDefaults.ContentPadding, content = content,
    )
}

@Composable
internal fun ElevatedButton(
    onClick: () -> Unit,
    modifier: Modifier,
    contentPadding: PaddingValues,
    content: @Composable RowScope.() -> Unit,
) {
    androidx.compose.material3.ElevatedButton(onClick, modifier, contentPadding = contentPadding, content = content)
}

@Composable
internal fun IconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: IconButtonColors = IconButtonDefaults.iconButtonColors(),
    shape: Shape = IconButtonDefaults.standardShape,
    shapes: IconButtonShapes? = null,
    content: @Composable () -> Unit,
) {
    if (shapes != null) {
        androidx.compose.material3.IconButton(
            onClick, shapes, modifier, enabled, colors = colors, content = content,
        )
    } else {
        androidx.compose.material3.IconButton(
            onClick, modifier, enabled, colors = colors, shape = shape, content = content,
        )
    }
}

@Composable
internal fun FilledIconButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    androidx.compose.material3.FilledIconButton(onClick, content = content)
}

@Composable
internal fun FilledTonalIconButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    androidx.compose.material3.FilledTonalIconButton(onClick, enabled = enabled, content = content)
}

@Composable
internal fun FilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    androidx.compose.material3.FilterChip(selected, onClick, label, modifier, enabled)
}

@Composable
internal fun Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: SwitchColors = SwitchDefaults.colors(),
    thumbContent: (@Composable () -> Unit)? = null,
) {
    androidx.compose.material3.Switch(checked, onCheckedChange, modifier, thumbContent, enabled, colors)
}

@Composable
internal fun Checkbox(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier) {
    androidx.compose.material3.Checkbox(checked, onCheckedChange, modifier)
}

@Composable
internal fun RadioButton(selected: Boolean, onClick: (() -> Unit)?, enabled: Boolean = true) {
    androidx.compose.material3.RadioButton(selected, onClick, enabled = enabled)
}

@Composable
internal fun Slider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: (() -> Unit)? = null,
    track: (@Composable (SliderState) -> Unit)? = null,
) {
    if (track != null) {
        androidx.compose.material3.Slider(
            value, onValueChange, modifier, valueRange = valueRange, onValueChangeFinished = onValueChangeFinished, track = track,
        )
    } else {
        androidx.compose.material3.Slider(
            value, onValueChange, modifier, valueRange = valueRange, onValueChangeFinished = onValueChangeFinished,
        )
    }
}
