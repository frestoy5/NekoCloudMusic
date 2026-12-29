@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package top.aryun.cloudmusic.ui.widgets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import top.aryun.cloudmusic.ui.theme.AppTheme
import top.aryun.cloudmusic.ui.theme.LocalDeviceCornerRadius
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import top.yukonga.miuix.kmp.window.WindowDialog
import top.yukonga.miuix.kmp.window.WindowListPopup
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun MiuixDialog(onDismissRequest: () -> Unit, content: @Composable () -> Unit) {
    var visible by remember { mutableStateOf(true) }
    WindowDialog(
        show = visible,
        onDismissRequest = { visible = false },
        onDismissFinished = {
            onDismissRequest()
            visible = true
        },
    ) {
        CompositionLocalProvider(LocalContentColor provides MiuixTheme.colorScheme.onBackground, content = content)
    }
}

@Composable
internal fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) {
    if (!AppTheme.miuix) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest, confirmButton, dismissButton = dismissButton, title = title, text = text,
        )
        return
    }
    MiuixDialog(onDismissRequest) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (title != null) ProvideTextStyle(MiuixTheme.textStyles.title4, title)
            if (text != null) Box(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                ProvideTextStyle(MiuixTheme.textStyles.body1, text)
            }
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (dismissButton != null) CompositionLocalProvider(LocalDialogConfirm provides false, content = dismissButton)
                CompositionLocalProvider(LocalDialogConfirm provides true, content = confirmButton)
            }
        }
    }
}

@Composable
internal fun ModalBottomSheet(
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!AppTheme.miuix) {
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            content = content,
        )
        return
    }
    var visible by remember { mutableStateOf(true) }
    WindowBottomSheet(
        show = visible,
        insideMargin = DpSize.Zero,
        cornerRadius = LocalDeviceCornerRadius.current.coerceIn(28.dp, 52.dp),
        onDismissRequest = { visible = false },
        onDismissFinished = {
            onDismissRequest()
            visible = true
        },
    ) {
        CompositionLocalProvider(LocalContentColor provides MiuixTheme.colorScheme.onBackground) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding(), content = content)
        }
    }
}

@Composable
internal fun DropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = MenuDefaults.shape,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (AppTheme.miuix) {
        WindowListPopup(show = expanded, popupModifier = modifier, onDismissRequest = onDismissRequest) {
            ListPopupColumn { Column(content = content) }
        }
    } else androidx.compose.material3.DropdownMenu(expanded, onDismissRequest, modifier, shape = shape, content = content)
}

@Composable
internal fun DropdownMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
) {
    if (AppTheme.miuix) {
        Row(
            Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.4f)
                .clickable(enabled = enabled, onClick = onClick).padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(LocalContentColor provides MiuixTheme.colorScheme.onBackground) {
                leadingIcon?.invoke()
                Box(Modifier.weight(1f)) { ProvideTextStyle(MiuixTheme.textStyles.body1, text) }
                trailingIcon?.invoke()
            }
        }
    } else androidx.compose.material3.DropdownMenuItem(
        text, onClick, leadingIcon = leadingIcon, trailingIcon = trailingIcon, enabled = enabled,
    )
}
