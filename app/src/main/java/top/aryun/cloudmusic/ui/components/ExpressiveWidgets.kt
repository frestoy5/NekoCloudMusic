@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package top.aryun.cloudmusic.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import top.aryun.cloudmusic.ui.theme.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlinx.coroutines.launch
import top.aryun.cloudmusic.ui.theme.AppTheme
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import top.yukonga.miuix.kmp.basic.TabRowWithContour

@Composable
fun PageLoader(modifier: Modifier = Modifier) {
    if (AppTheme.miuix) InfiniteProgressIndicator(modifier, size = 36.dp)
    else ContainedLoadingIndicator(modifier = modifier.size(56.dp))
}

@Composable
fun InlineLoader(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    if (AppTheme.miuix) InfiniteProgressIndicator(modifier, color)
    else LoadingIndicator(modifier = modifier, color = color)
}

@Composable
fun WaveProgress(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    moving: Boolean = true,
) {
    // 重新创建绘制节点，拖动结束时即使 progress 没变也要恢复波形。
    if (AppTheme.miuix) {
        LinearProgressIndicator(modifier, progress())
        return
    }
    key(moving) {
        LinearWavyProgressIndicator(
            progress = progress,
            modifier = modifier,
            waveSpeed = if (moving) 24.dp else 0.dp,
            amplitude = { if (moving) 1f else 0f },
        )
    }
}

/** 同一组只有一个选项生效。横向滚动保留翻译文本和大字号，不压缩触控区域。 */
@Composable
fun ChoiceStrip(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    if (labels.isEmpty()) return
    if (AppTheme.miuix) {
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Bold)
        val minWidth = remember(labels, style, density, measurer) {
            val widest = labels.maxOf { measurer.measure(it, style, maxLines = 1).size.width }
            with(density) { (widest.toDp() + 20.dp).coerceIn(64.dp, 220.dp) }
        }
        val palette = MiuixTheme.colorScheme
        val inCard = LocalInMiuixCard.current
        TabRowWithContour(
            labels, selectedIndex.coerceIn(labels.indices),
            { if (it != selectedIndex) onSelect(it) }, modifier,
            colors = TabRowDefaults.tabRowColors(
                backgroundColor = if (inCard) palette.surface else palette.surfaceContainer,
                selectedBackgroundColor = if (inCard) palette.surfaceContainer else palette.tertiaryContainer,
                selectedContentColor = if (inCard) palette.onSurface else lerp(palette.primary, palette.onSurface, 0.32f),
            ),
            height = (42.dp * density.fontScale).coerceAtLeast(42.dp),
            minWidth = minWidth,
            maxWidth = 220.dp,
            itemSpacing = 2.dp,
        )
        return
    }
    val scope = rememberCoroutineScope()
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val requester = remember { BringIntoViewRequester() }
            ToggleButton(
                checked = selected,
                onCheckedChange = {
                    if (!selected) {
                        onSelect(index)
                        scope.launch { requester.bringIntoView() }
                    }
                },
                modifier = Modifier.bringIntoViewRequester(requester).semantics { role = Role.RadioButton },
                shapes = when {
                    labels.size == 1 -> ToggleButtonDefaults.shapes()
                    index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    index == labels.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = ToggleButtonDefaults.toggleButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    checkedContainerColor = MaterialTheme.colorScheme.primary,
                    checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                contentPadding = PaddingValues(horizontal = 16.dp),
            ) {
                if (selected) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text(label, maxLines = 1)
            }
        }
        trailing?.invoke()
    }
}
