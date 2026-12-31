@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package top.aryun.cloudmusic.ui.widgets

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon as M3Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.aryun.cloudmusic.ui.theme.AppTheme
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
    if (AppTheme.android4) {
        val scheme = MaterialTheme.colorScheme
        val dark = AppTheme.isDark()
        val trackColor = if (checked) scheme.primary else if (dark) Color(0xFF3A3A3A) else Color(0xFFBDBDBD)
        val thumbColor = if (checked) Color.White else if (dark) Color(0xFF9E9E9E) else Color(0xFFF5F5F5)
        val offset by animateDpAsState(if (checked) 34.dp else 0.dp, label = "holoSwitchThumb")
        val toggleModifier = if (onCheckedChange != null) {
            Modifier.toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
        } else {
            Modifier
        }
        Box(
            modifier.width(60.dp).height(26.dp).then(toggleModifier).background(trackColor),
        ) {
            if (checked) {
                Text(
                    "ON",
                    Modifier.align(Alignment.CenterStart).padding(start = 6.dp),
                    color = scheme.onPrimary,
                    fontSize = 10.sp,
                )
            } else {
                Text(
                    "OFF",
                    Modifier.align(Alignment.CenterEnd).padding(end = 6.dp),
                    color = scheme.onSurfaceVariant,
                    fontSize = 10.sp,
                )
            }
            Box(Modifier.offset(x = offset).size(26.dp).background(thumbColor))
        }
        return
    }
    androidx.compose.material3.Switch(checked, onCheckedChange, modifier, thumbContent, enabled, colors)
}

@Composable
internal fun Checkbox(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier) {
    if (AppTheme.android4) {
        val scheme = MaterialTheme.colorScheme
        val toggleModifier = if (onCheckedChange != null) {
            Modifier.toggleable(
                value = checked,
                role = Role.Checkbox,
                onValueChange = onCheckedChange,
            )
        } else {
            Modifier
        }
        Box(
            modifier.size(20.dp).then(toggleModifier)
                .border(1.dp, if (checked) scheme.primary else scheme.onSurfaceVariant)
                .background(if (checked) scheme.primary else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                M3Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = scheme.onPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        return
    }
    androidx.compose.material3.Checkbox(checked, onCheckedChange, modifier)
}

@Composable
internal fun RadioButton(selected: Boolean, onClick: (() -> Unit)?, enabled: Boolean = true) {
    if (AppTheme.android4) {
        val scheme = MaterialTheme.colorScheme
        val toggleModifier = if (onClick != null) {
            Modifier.toggleable(
                value = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onValueChange = { if (it) onClick() },
            )
        } else {
            Modifier
        }
        Box(
            Modifier.size(22.dp).then(toggleModifier)
                .border(1.dp, if (selected) scheme.primary else scheme.onSurfaceVariant, CircleShape)
                .padding(5.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(scheme.primary))
            }
        }
        return
    }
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
