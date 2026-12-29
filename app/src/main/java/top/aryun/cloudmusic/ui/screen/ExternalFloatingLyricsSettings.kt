package top.aryun.cloudmusic.ui.screen

import android.content.res.Configuration
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.data.FLOATING_LYRICS_ALIGNMENT_CENTER
import top.aryun.cloudmusic.core.data.FLOATING_LYRICS_ALIGNMENT_LEFT
import top.aryun.cloudmusic.core.data.FLOATING_LYRICS_LONG_LINE_SCROLL
import top.aryun.cloudmusic.core.data.FLOATING_LYRICS_LONG_LINE_WRAP
import top.aryun.cloudmusic.core.data.FLOATING_LYRICS_RENDER_OUTLINE
import top.aryun.cloudmusic.core.data.FLOATING_LYRICS_RENDER_SHADOW
import top.aryun.cloudmusic.core.data.FLOATING_LYRICS_FONT_MAX
import top.aryun.cloudmusic.core.data.FLOATING_LYRICS_FONT_MIN
import top.aryun.cloudmusic.core.data.FLOATING_LYRICS_EFFECT_WIDTH_MAX
import top.aryun.cloudmusic.core.data.FLOATING_LYRICS_EFFECT_WIDTH_MIN
import top.aryun.cloudmusic.core.data.FLOATING_LYRICS_LANDSCAPE_WIDTH_MAX
import top.aryun.cloudmusic.core.data.FLOATING_LYRICS_WIDTH_MIN
import top.aryun.cloudmusic.core.data.FLOATING_LYRICS_WIDTH_MAX
import top.aryun.cloudmusic.core.data.FloatingLyricsPrefsCodec
import top.aryun.cloudmusic.core.data.FloatingLyricsSettings
import top.aryun.cloudmusic.core.data.SessionStore
import top.aryun.cloudmusic.player.ExternalFloatingLyrics
import top.aryun.cloudmusic.player.FloatingDisplayLine
import top.aryun.cloudmusic.player.FloatingLyricsView
import top.aryun.cloudmusic.ui.components.ChoiceStrip
import top.aryun.cloudmusic.ui.components.SegmentedGroup
import top.aryun.cloudmusic.ui.components.SettingBlockItem
import top.aryun.cloudmusic.ui.widgets.AlertDialog
import top.aryun.cloudmusic.ui.widgets.FilterChip
import top.aryun.cloudmusic.ui.widgets.OutlinedTextField
import top.aryun.cloudmusic.ui.widgets.TextButton

private val FLOATING_COLOR_PRESETS = listOf(
    "FFFFFF", "F5F5F5", "FFD54F", "FF80AB", "80D8FF", "B388FF", "FF5252", "69F0AE",
    "121212", "000000", "1E88E5", "43A047",
)

private val FLOATING_ALIGNMENTS = listOf(
    FLOATING_LYRICS_ALIGNMENT_LEFT,
    FLOATING_LYRICS_ALIGNMENT_CENTER,
    "right",
)

/**
 * 设置 → 歌词 →「悬浮于外部歌词」的全部设置项（移植自 NeriPlayer）。
 *
 * 包含开关与悬浮窗权限、文字 / 侧边岛模式、样式（文字颜色、阴影/描边、字号、
 * 透明度、句数、长句处理、译文、动效）、位置（最大宽度、横竖屏位置、对齐）
 * 以及长按拖动、点击穿透、应用内隐藏。
 */
@Composable
internal fun ExternalFloatingLyricsSettings(store: SessionStore) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var state by remember { mutableStateOf(FloatingLyricsPrefsCodec.decode(store.floatingLyricsConfig)) }
    var permissionGranted by remember { mutableStateOf(ExternalFloatingLyrics.hasPermission(context)) }
    var showTextColorDialog by remember { mutableStateOf(false) }
    var showEffectColorDialog by remember { mutableStateOf(false) }
    var editingLandscape by remember { mutableStateOf(false) }
    val textColor = MaterialTheme.colorScheme.onSurface

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionGranted = ExternalFloatingLyrics.hasPermission(context)
                // 外部悬浮窗拖动后位置会写回存储，回到设置页时重新读一次
                state = FloatingLyricsPrefsCodec.decode(store.floatingLyricsConfig)
                ExternalFloatingLyrics.sync()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun update(next: FloatingLyricsSettings) {
        val normalized = next.normalized()
        state = normalized
        store.floatingLyricsConfig = FloatingLyricsPrefsCodec.encode(normalized)
        ExternalFloatingLyrics.sync()
    }

    SegmentedGroup(title = stringResource(R.string.ext_float_title)) {
        item(key = "extEnable") {
            SwitchRow(
                title = R.string.ext_float_enable,
                desc = if (permissionGranted) {
                    R.string.ext_float_enable_desc
                } else {
                    R.string.ext_float_permission_desc
                },
                checked = state.enabled,
                textColor = textColor,
                icon = Icons.Outlined.PictureInPictureAlt,
                onCheckedChange = { enabled ->
                    update(state.copy(enabled = enabled))
                    if (enabled && !permissionGranted) {
                        ExternalFloatingLyrics.requestPermission(context)
                    }
                },
            )
        }
        if (state.enabled && !permissionGranted) {
            item(key = "extPermission") {
                SettingBlockItem {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.ext_float_permission_desc),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        TextButton(onClick = { ExternalFloatingLyrics.requestPermission(context) }) {
                            Text(stringResource(R.string.ext_float_permission_grant))
                        }
                    }
                }
            }
        }
        item(key = "extMode") {
            SettingBlockItem(title = stringResource(R.string.ext_float_mode)) {
                ChoiceStrip(
                    labels = listOf(
                        stringResource(R.string.ext_float_mode_text),
                        stringResource(R.string.ext_float_mode_island),
                    ),
                    selectedIndex = if (state.sideIsland.enabled) 1 else 0,
                    onSelect = { index ->
                        update(state.copy(sideIsland = state.sideIsland.copy(enabled = index == 1)))
                    },
                )
            }
        }
        if (!state.sideIsland.enabled) {
            item(key = "extPreview") {
                val previewLines = listOf(
                    FloatingDisplayLine(
                        stringResource(R.string.ext_float_preview_line),
                        stringResource(R.string.ext_float_preview_translation),
                    ),
                    FloatingDisplayLine(stringResource(R.string.ext_float_preview_next), null),
                    FloatingDisplayLine(stringResource(R.string.ext_float_preview_next2), null),
                )
                SettingBlockItem(title = stringResource(R.string.ext_float_preview)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF101418))
                            .padding(12.dp),
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                FloatingLyricsView(ctx).apply {
                                    updateContent(state, previewLines)
                                    setPlaybackActive(true)
                                }
                            },
                            update = { view ->
                                view.updateContent(state, previewLines)
                                view.setPlaybackActive(true)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
        if (state.sideIsland.enabled) {
            item(key = "extIslandGuide") {
                SettingBlockItem {
                    Text(
                        stringResource(R.string.ext_float_island_guide),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item(key = "extIslandSide") {
                SettingBlockItem(title = stringResource(R.string.ext_float_island_side)) {
                    ChoiceStrip(
                        labels = listOf(
                            stringResource(R.string.ext_float_island_left),
                            stringResource(R.string.ext_float_island_right),
                        ),
                        selectedIndex = if (state.sideIsland.onRightEdge) 1 else 0,
                        onSelect = { index ->
                            update(state.copy(sideIsland = state.sideIsland.copy(onRightEdge = index == 1)))
                        },
                    )
                }
            }
            item(key = "extIslandY") {
                SettingBlockItem {
                    StyleSlider(
                        label = stringResource(R.string.ext_float_island_position_y),
                        valueLabel = "${(state.sideIsland.positionY * 100).toInt()}%",
                        value = state.sideIsland.positionY,
                        range = 0f..1f,
                    ) {
                        update(state.copy(sideIsland = state.sideIsland.copy(positionY = it)))
                    }
                }
            }
        }
        item(key = "extHideInApp") {
            SwitchRow(
                title = R.string.ext_float_hide_in_app,
                desc = R.string.ext_float_hide_in_app_desc,
                checked = state.hideInApp,
                textColor = textColor,
                icon = Icons.Outlined.VisibilityOff,
                onCheckedChange = { update(state.copy(hideInApp = it)) },
            )
        }
        if (!state.sideIsland.enabled) {
            item(key = "extLongPress") {
                SwitchRow(
                    title = R.string.ext_float_long_press_drag,
                    desc = R.string.ext_float_long_press_drag_desc,
                    checked = state.longPressDragEnabled,
                    textColor = textColor,
                    icon = Icons.Outlined.OpenWith,
                    onCheckedChange = { update(state.copy(longPressDragEnabled = it)) },
                )
            }
            if (!state.longPressDragEnabled) {
                item(key = "extClickThrough") {
                    SwitchRow(
                        title = R.string.ext_float_click_through,
                        desc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            R.string.ext_float_click_through_desc
                        } else {
                            R.string.ext_float_click_through_desc_legacy
                        },
                        checked = state.clickThroughEnabled,
                        textColor = textColor,
                        icon = Icons.Outlined.TouchApp,
                        onCheckedChange = { update(state.copy(clickThroughEnabled = it)) },
                    )
                }
            }
        }
    }

    if (!state.sideIsland.enabled) {
        SegmentedGroup(title = stringResource(R.string.ext_float_style_group)) {
            item(key = "extSentenceCount") {
                SettingBlockItem(title = stringResource(R.string.ext_float_sentence_count)) {
                    ChoiceStrip(
                        labels = listOf(
                            stringResource(R.string.ext_float_sentence_one),
                            stringResource(R.string.ext_float_sentence_two),
                            stringResource(R.string.ext_float_sentence_three),
                        ),
                        selectedIndex = (state.sentenceCount - 1).coerceIn(0, 2),
                        onSelect = { update(state.copy(sentenceCount = it + 1)) },
                    )
                }
            }
            item(key = "extLongLine") {
                SettingBlockItem(title = stringResource(R.string.ext_float_long_line_mode)) {
                    ChoiceStrip(
                        labels = listOf(
                            stringResource(R.string.ext_float_long_line_scroll),
                            stringResource(R.string.ext_float_long_line_wrap),
                        ),
                        selectedIndex = if (state.longLineMode == FLOATING_LYRICS_LONG_LINE_WRAP) 1 else 0,
                        onSelect = {
                            update(
                                state.copy(
                                    longLineMode = if (it == 1) {
                                        FLOATING_LYRICS_LONG_LINE_WRAP
                                    } else {
                                        FLOATING_LYRICS_LONG_LINE_SCROLL
                                    },
                                ),
                            )
                        },
                    )
                }
            }
            item(key = "extShowTranslation") {
                SwitchRow(
                    title = R.string.ext_float_show_translation,
                    desc = 0,
                    checked = state.showTranslation,
                    textColor = textColor,
                    onCheckedChange = { update(state.copy(showTranslation = it)) },
                )
            }
            item(key = "extRevealAnimation") {
                SwitchRow(
                    title = R.string.ext_float_reveal_animation,
                    desc = 0,
                    checked = state.revealAnimationEnabled,
                    textColor = textColor,
                    onCheckedChange = { update(state.copy(revealAnimationEnabled = it)) },
                )
            }
            item(key = "extTextColor") {
                SettingBlockItem(title = stringResource(R.string.ext_float_text_color)) {
                    TextButton(onClick = { showTextColorDialog = true }) {
                        Text(
                            "● ",
                            color = Color(0xFF000000.toInt() or parseAdaptiveHex(state.textColorHex)),
                        )
                        Text("#${state.textColorHex}")
                    }
                }
            }
            item(key = "extRenderStyle") {
                SettingBlockItem(title = stringResource(R.string.ext_float_render_style)) {
                    ChoiceStrip(
                        labels = listOf(
                            stringResource(R.string.ext_float_render_shadow),
                            stringResource(R.string.ext_float_render_outline),
                        ),
                        selectedIndex = if (state.renderStyle == FLOATING_LYRICS_RENDER_OUTLINE) 1 else 0,
                        onSelect = {
                            update(
                                state.copy(
                                    renderStyle = if (it == 1) {
                                        FLOATING_LYRICS_RENDER_OUTLINE
                                    } else {
                                        FLOATING_LYRICS_RENDER_SHADOW
                                    },
                                ),
                            )
                        },
                    )
                }
            }
            item(key = "extEffectColor") {
                SettingBlockItem(title = stringResource(R.string.ext_float_effect_color)) {
                    TextButton(onClick = { showEffectColorDialog = true }) {
                        Text(
                            "● ",
                            color = Color(0xFF000000.toInt() or parseAdaptiveHex(state.outlineColorHex)),
                        )
                        Text("#${state.outlineColorHex}")
                    }
                }
            }
            item(key = "extFontSize") {
                SettingBlockItem {
                    StyleSlider(
                        label = stringResource(R.string.ext_float_font_size),
                        valueLabel = "${state.fontSizeSp.toInt()}sp",
                        value = state.fontSizeSp,
                        range = FLOATING_LYRICS_FONT_MIN..FLOATING_LYRICS_FONT_MAX,
                    ) {
                        update(state.copy(fontSizeSp = it))
                    }
                }
            }
            item(key = "extEffectWidth") {
                SettingBlockItem {
                    StyleSlider(
                        label = stringResource(R.string.ext_float_effect_width),
                        valueLabel = "%.1f".format(state.outlineWidthDp),
                        value = state.outlineWidthDp,
                        range = FLOATING_LYRICS_EFFECT_WIDTH_MIN..FLOATING_LYRICS_EFFECT_WIDTH_MAX,
                    ) {
                        update(state.copy(outlineWidthDp = it))
                    }
                }
            }
            item(key = "extTranslationEffectWidth") {
                SettingBlockItem {
                    StyleSlider(
                        label = stringResource(R.string.ext_float_translation_effect_width),
                        valueLabel = "%.1f".format(state.translationOutlineWidthDp),
                        value = state.translationOutlineWidthDp,
                        range = FLOATING_LYRICS_EFFECT_WIDTH_MIN..FLOATING_LYRICS_EFFECT_WIDTH_MAX,
                    ) {
                        update(state.copy(translationOutlineWidthDp = it))
                    }
                }
            }
            item(key = "extLyricAlpha") {
                SettingBlockItem {
                    StyleSlider(
                        label = stringResource(R.string.ext_float_lyric_alpha),
                        valueLabel = "${(state.lyricAlpha * 100).toInt()}%",
                        value = state.lyricAlpha,
                        range = 0f..1f,
                    ) {
                        update(state.copy(lyricAlpha = it))
                    }
                }
            }
            item(key = "extTranslationAlpha") {
                SettingBlockItem {
                    StyleSlider(
                        label = stringResource(R.string.ext_float_translation_alpha),
                        valueLabel = "${(state.translationAlpha * 100).toInt()}%",
                        value = state.translationAlpha,
                        range = 0f..1f,
                    ) {
                        update(state.copy(translationAlpha = it))
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        !state.longPressDragEnabled &&
                        state.clickThroughEnabled
                    ) {
                        Text(
                            stringResource(R.string.ext_float_opacity_capped),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        SegmentedGroup(title = stringResource(R.string.ext_float_position_group)) {
            item(key = "extOrientation") {
                SettingBlockItem(title = stringResource(R.string.ext_float_orientation)) {
                    ChoiceStrip(
                        labels = listOf(
                            stringResource(R.string.ext_float_portrait),
                            stringResource(R.string.ext_float_landscape),
                        ),
                        selectedIndex = if (editingLandscape) 1 else 0,
                        onSelect = { editingLandscape = it == 1 },
                    )
                }
            }
            item(key = "extMaxWidth") {
                SettingBlockItem {
                    StyleSlider(
                        label = stringResource(R.string.ext_float_max_width),
                        valueLabel = "${state.maxWidthDp.toInt()}dp",
                        value = state.maxWidthDp,
                        range = FLOATING_LYRICS_WIDTH_MIN..FLOATING_LYRICS_WIDTH_MAX,
                    ) {
                        update(state.copy(maxWidthDp = it))
                    }
                }
            }
            item(key = "extLandscapeMaxWidth") {
                SettingBlockItem {
                    StyleSlider(
                        label = stringResource(R.string.ext_float_landscape_max_width),
                        valueLabel = "${state.landscapeMaxWidthDp.toInt()}dp",
                        value = state.landscapeMaxWidthDp,
                        range = FLOATING_LYRICS_WIDTH_MIN..FLOATING_LYRICS_LANDSCAPE_WIDTH_MAX,
                    ) {
                        update(state.copy(landscapeMaxWidthDp = it))
                    }
                }
            }
            item(key = "extPositionX") {
                SettingBlockItem {
                    val value = if (editingLandscape) state.landscapePositionX else state.positionX
                    StyleSlider(
                        label = stringResource(R.string.ext_float_position_x),
                        valueLabel = "${(value * 100).toInt()}%",
                        value = value,
                        range = 0f..1f,
                    ) {
                        update(
                            if (editingLandscape) {
                                state.copy(landscapePositionX = it)
                            } else {
                                state.copy(positionX = it)
                            },
                        )
                    }
                }
            }
            item(key = "extPositionY") {
                SettingBlockItem {
                    val value = if (editingLandscape) state.landscapePositionY else state.positionY
                    StyleSlider(
                        label = stringResource(R.string.ext_float_position_y),
                        valueLabel = "${(value * 100).toInt()}%",
                        value = value,
                        range = 0f..1f,
                    ) {
                        update(
                            if (editingLandscape) {
                                state.copy(landscapePositionY = it)
                            } else {
                                state.copy(positionY = it)
                            },
                        )
                    }
                }
            }
            item(key = "extAlignment") {
                SettingBlockItem(title = stringResource(R.string.ext_float_alignment)) {
                    ChoiceStrip(
                        labels = listOf(
                            stringResource(R.string.ext_float_align_left),
                            stringResource(R.string.ext_float_align_center),
                            stringResource(R.string.ext_float_align_right),
                        ),
                        selectedIndex = FLOATING_ALIGNMENTS.indexOf(state.alignment).coerceAtLeast(0),
                        onSelect = { update(state.copy(alignment = FLOATING_ALIGNMENTS[it])) },
                    )
                }
            }
        }
    }

    if (showTextColorDialog) {
        FloatingColorDialog(
            title = stringResource(R.string.ext_float_text_color),
            current = state.textColorHex,
            onDismiss = { showTextColorDialog = false },
        ) { hex ->
            update(state.copy(textColorHex = hex))
            showTextColorDialog = false
        }
    }
    if (showEffectColorDialog) {
        FloatingColorDialog(
            title = stringResource(R.string.ext_float_effect_color),
            current = state.outlineColorHex,
            onDismiss = { showEffectColorDialog = false },
        ) { hex ->
            update(state.copy(outlineColorHex = hex))
            showEffectColorDialog = false
        }
    }
}

private fun parseAdaptiveHex(hex: String): Int {
    return runCatching { android.graphics.Color.parseColor("#$hex") and 0xFFFFFF }
        .getOrDefault(0xFFFFFF)
}

@Composable
private fun FloatingColorDialog(
    title: String,
    current: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    var hex by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FLOATING_COLOR_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = current.equals(preset, ignoreCase = true),
                            onClick = { onPick(preset) },
                            label = {
                                Text(
                                    "●",
                                    color = Color(0xFF000000.toInt() or parseAdaptiveHex(preset)),
                                )
                            },
                        )
                    }
                }
                OutlinedTextField(
                    value = hex,
                    onValueChange = { hex = it.take(7) },
                    label = "#RRGGBB",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(R.string.set_floating_lyric_custom_color),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (Regex("#[0-9a-fA-F]{6}").matches(hex)) {
                        onPick(hex.removePrefix("#").uppercase())
                    }
                },
            ) {
                Text(stringResource(R.string.set_floating_lyric_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.pl_cancel)) }
        },
    )
}
