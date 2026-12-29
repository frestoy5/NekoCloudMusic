@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package top.aryun.cloudmusic.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.RectangleShape
import top.aryun.cloudmusic.ui.theme.AppTheme
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentColors
import top.yukonga.miuix.kmp.basic.Card as MiCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiCardDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.Menu
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import top.aryun.cloudmusic.ui.widgets.RadioButton
import androidx.compose.material3.Scaffold
import top.aryun.cloudmusic.ui.widgets.Surface
import top.aryun.cloudmusic.ui.widgets.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.aryun.cloudmusic.R

/**
 * InstallerX-Revived（MD3 Expressive）同款设置页布局组件：
 * - 骨架：[ExpressiveSettingsScaffold]（Scaffold + LargeFlexibleTopAppBar，默认折叠态，下拉/上滑展开大标题）
 * - 分组：[SegmentedGroup]（外圈 16dp 圆角、内部连接处 5dp 圆角、2dp 分段间隙、surfaceBright 底色、primary 小标题）
 * - 条目：[SettingBaseWidget] / [SettingSwitchWidget] / [SettingNavWidget] / [SettingRadioWidget] / [SettingBlockItem]
 */

private val SegmentCornerRadius = 16.dp
private val SegmentConnectionRadius = 5.dp

/** [SegmentedGroup] 为当前条目计算出的圆角形状，供组内行容器读取。 */
val LocalSegmentedItemShape = compositionLocalOf<Shape> { RoundedCornerShape(SegmentCornerRadius) }

internal val LocalInMiuixCard = compositionLocalOf { false }

internal fun miuixRowShape(position: Int, count: Int): RoundedCornerShape {
    val top = if (position == 0) MiCardDefaults.CornerRadius else 0.dp
    val bottom = if (position == count - 1) MiCardDefaults.CornerRadius else 0.dp
    return RoundedCornerShape(top, top, bottom, bottom)
}

/** 与 [SegmentedGroup] 一致的分段圆角（外侧 16dp、相邻连接处 5dp），供 LazyColumn 列表项使用。 */
fun segmentedItemShape(position: Int, count: Int): RoundedCornerShape {
    val lastIndex = (count - 1).coerceAtLeast(0)
    val top = if (position <= 0) SegmentCornerRadius else SegmentConnectionRadius
    val bottom = if (position >= lastIndex) SegmentCornerRadius else SegmentConnectionRadius
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

/**
 * LazyColumn 里的分段行容器：复刻 [SegmentedGroup] 的水平 16dp 外边距、上下各 1dp（相邻共 2dp）间距
 * 与圆角分配，内部直接放 [SettingBaseWidget] / [SettingNavWidget] 等条目即可。
 */
@Composable
fun SegmentedListItemBox(
    position: Int,
    count: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (AppTheme.miuix) {
        Box(
            modifier.fillMaxWidth().padding(horizontal = 12.dp)
                .clip(miuixRowShape(position, count))
                .background(MiuixTheme.colorScheme.surfaceContainer),
        ) {
            CompositionLocalProvider(
                LocalInMiuixCard provides true,
                LocalSegmentedItemShape provides RectangleShape,
                content = content,
            )
        }
        return
    }
    CompositionLocalProvider(LocalSegmentedItemShape provides segmentedItemShape(position, count)) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 1.dp),
            content = { content() },
        )
    }
}

/** 圆形 Expressive 返回按钮（对应 InstallerX-Revived 的 AppExpressiveBackButton）。 */
@Composable
fun ExpressiveBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.AutoMirrored.Rounded.ArrowBack,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f),
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    contentDescription: String = stringResource(R.string.set_back),
) {
    if (AppTheme.miuix) {
        top.yukonga.miuix.kmp.basic.IconButton(onClick, modifier) {
            Icon(icon, contentDescription, tint = MiuixTheme.colorScheme.onBackground)
        }
        return
    }
    IconButton(
        onClick = onClick,
        modifier = modifier,
        shapes = IconButtonDefaults.shapes(shape = CircleShape),
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
    ) {
        Icon(imageVector = icon, contentDescription = contentDescription)
    }
}

/**
 * 通用 Expressive 扩展标题栏骨架（InstallerX-Revived `LargeFlexibleTopAppBar` 方案）：
 * 默认折叠（标题与返回圆钮同一行），下拉/滚动标题栏可展开成大标题。
 * 内容区不自包滚动，[content] 接收 Scaffold 的 [PaddingValues]，可自行放 `LazyColumn` / `RefreshPage`。
 */
@Composable
fun ExpressivePageScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    onMenuClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    modifier: Modifier = Modifier,
    bottomBar: @Composable () -> Unit = {},
    belowTitle: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    if (AppTheme.miuix) {
        MiuixPageScaffold(
            title = title,
            modifier = modifier,
            navigationIcon = {
                if (onBack != null) ExpressiveBackButton(onBack)
                else if (onMenuClick != null) ExpressiveBackButton(
                    onMenuClick,
                    icon = Icons.Rounded.Menu,
                    contentDescription = stringResource(R.string.app_open_drawer),
                )
            },
            actions = actions,
            belowTitle = { Column { belowTitle() } },
            bottomBar = bottomBar,
            content = content,
        )
        return
    }
    val topAppBarState = rememberTopAppBarState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(topAppBarState)

    // 进入页面默认折叠（与参考截图一致）。heightOffsetLimit 在首帧测量后才变为负值，
    // 因此监听它非负→负的变化设置一次，后续用户手动展开不会再被强制收回。
    var collapsedInitially by remember { mutableStateOf(false) }
    LaunchedEffect(topAppBarState.heightOffsetLimit) {
        if (!collapsedInitially && topAppBarState.heightOffsetLimit < 0f) {
            topAppBarState.heightOffset = topAppBarState.heightOffsetLimit
            collapsedInitially = true
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            Column {
                LargeFlexibleTopAppBar(
                    title = {
                        Text(
                            text = title,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = if (onBack == null && onMenuClick == null) {
                                Modifier.padding(start = 12.dp)
                            } else {
                                Modifier
                            },
                        )
                    },
                    navigationIcon = {
                        when {
                            onBack != null -> Row {
                                ExpressiveBackButton(onClick = onBack)
                                Spacer(Modifier.size(16.dp))
                            }

                            onMenuClick != null -> Row {
                                ExpressiveBackButton(
                                    onClick = onMenuClick,
                                    icon = Icons.Rounded.Menu,
                                    contentDescription = stringResource(R.string.app_open_drawer),
                                )
                                Spacer(Modifier.size(4.dp))
                            }
                        }
                    },
                    actions = actions,
                    windowInsets = if (onBack != null || onMenuClick != null) {
                        TopAppBarDefaults.windowInsets.add(WindowInsets(left = 12.dp))
                    } else {
                        TopAppBarDefaults.windowInsets
                    },
                    scrollBehavior = scrollBehavior,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                )
                belowTitle()
            }
        },
        bottomBar = bottomBar,
    ) { paddingValues ->
        content(paddingValues)
    }
}

/**
 * 设置页骨架：在 [ExpressivePageScaffold] 上包一层纵向滚动 Column，直接放 `SegmentedGroup` 列表。
 *
 * @param bottomSpacing 列表末尾额外留白，用来避开悬浮 MiniPlayer 与系统手势条。
 */
@Composable
fun ExpressiveSettingsScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    onMenuClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomSpacing: Dp = 160.dp,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    ExpressivePageScaffold(
        title = title,
        onBack = onBack,
        onMenuClick = onMenuClick,
        actions = actions,
        modifier = modifier,
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (AppTheme.miuix) Modifier.miuixPageScroll()
                        .verticalScroll(rememberScrollState()).padding(paddingValues)
                    else Modifier.padding(paddingValues).verticalScroll(rememberScrollState()),
                ),
            content = {
                content()
                Spacer(Modifier.height(bottomSpacing))
            },
        )
    }
}

@DslMarker
annotation class SegmentedGroupDsl

@Immutable
internal data class SegmentedGroupItem(
    val key: Any?,
    val content: @Composable () -> Unit,
)

@SegmentedGroupDsl
class SegmentedGroupScope internal constructor() {
    internal val items = mutableListOf<SegmentedGroupItem>()

    fun item(key: Any? = null, content: @Composable () -> Unit) {
        items.add(SegmentedGroupItem(key ?: items.size, content))
    }
}

/**
 * InstallerX-Revived `SegmentedColumn` 同款分组容器：
 * 组标题在上方（primary 色 titleSmall，左缩进 32dp = 组 16dp + 标题 16dp），
 * 组内各项间距 2dp，最外侧圆角 16dp、相邻连接处圆角 5dp。
 */
@Composable
fun SegmentedGroup(
    modifier: Modifier = Modifier,
    title: String = "",
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    content: SegmentedGroupScope.() -> Unit,
) {
    val scope = SegmentedGroupScope().apply(content)
    val allItems = scope.items
    if (allItems.isEmpty()) return
    if (AppTheme.miuix) {
        Column(modifier.padding(horizontal = 12.dp)) {
            if (title.isNotEmpty()) {
                SmallTitle(
                    text = title,
                    textColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                )
            } else {
                Spacer(Modifier.height(4.dp))
            }
            MiCard(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
                CompositionLocalProvider(
                    LocalSegmentedItemShape provides RectangleShape,
                    LocalInMiuixCard provides true,
                ) {
                    allItems.forEach { item -> key(item.key) { item.content() } }
                }
            }
        }
        return
    }

    Column(modifier = modifier.padding(contentPadding)) {
        if (title.isNotEmpty()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 16.dp),
            )
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            allItems.forEachIndexed { index, item ->
                key(item.key) {
                    val isFirst = index == 0
                    val isLast = index == allItems.lastIndex
                    val targetTop = if (isFirst) SegmentCornerRadius else SegmentConnectionRadius
                    val targetBottom = if (isLast) SegmentCornerRadius else SegmentConnectionRadius
                    // 圆角动画按参考实现只在 Android 13+ 开启动态插值
                    val topRadius = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        animateDpAsState(
                            targetValue = targetTop,
                            animationSpec = spring(dampingRatio = 0.5f, stiffness = 800f),
                            label = "SegmentTopRadius",
                        ).value
                    } else {
                        targetTop
                    }.coerceAtLeast(0.dp)
                    val bottomRadius = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        animateDpAsState(
                            targetValue = targetBottom,
                            animationSpec = spring(dampingRatio = 0.5f, stiffness = 800f),
                            label = "SegmentBottomRadius",
                        ).value
                    } else {
                        targetBottom
                    }.coerceAtLeast(0.dp)

                    val shape = RoundedCornerShape(
                        topStart = topRadius,
                        topEnd = topRadius,
                        bottomStart = bottomRadius,
                        bottomEnd = bottomRadius,
                    )
                    CompositionLocalProvider(LocalSegmentedItemShape provides shape) {
                        item.content()
                    }
                }
            }
        }
    }
}

/** 与 InstallerX 一致：ListItem 按压形变用 tween(180) 而非无界弹簧，避免小圆角过冲出负半径。 */
private class SettingListItemMotionScheme(delegate: MotionScheme) : MotionScheme by delegate {
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = tween(durationMillis = 180)
}

@Composable
private fun SettingListItemMotion(content: @Composable () -> Unit) {
    val motionScheme = MaterialTheme.motionScheme
    val wrapped = remember(motionScheme) { SettingListItemMotionScheme(motionScheme) }
    MaterialTheme(motionScheme = wrapped, content = content)
}

/** InstallerX `BaseWidget`：无彩色底托的 24dp 图标 + titleMedium 标题 + 0.7 透明度 bodyMedium 说明。 */
@Composable
fun SettingBaseWidget(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconPlaceholder: Boolean = icon != null,
    iconColor: Color? = null,
    titleStyle: TextStyle = MaterialTheme.typography.titleMedium,
    description: String? = null,
    descriptionStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    descriptionColor: Color? = null,
    enabled: Boolean = true,
    selected: Boolean = false,
    isError: Boolean = false,
    onClick: (() -> Unit)? = null,
    onTrailingClick: (() -> Unit)? = null,
    clickHaptic: HapticFeedbackType? = HapticFeedbackType.VirtualKey,
    trailingDivider: Boolean = false,
    leadingContent: (@Composable () -> Unit)? = null,
    foreContent: @Composable BoxScope.() -> Unit = {},
    trailingContent: @Composable RowScope.() -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    val alpha = if (enabled) 1f else 0.38f

    val interactionSource = remember { MutableInteractionSource() }
    val trailingInteractionSource = remember { MutableInteractionSource() }
    val handleTrailingClick = onTrailingClick?.let { callback ->
        {
            clickHaptic?.let { haptic.performHapticFeedback(it) }
            callback()
        }
    }

    val fontScale = LocalDensity.current.fontScale
    val defaultMinHeight = if (description == null) 56.dp else 72.dp
    val adaptiveMinHeight = (defaultMinHeight * fontScale).coerceAtLeast(48.dp)

    val baseShape = LocalSegmentedItemShape.current
    val colorsScheme = MaterialTheme.colorScheme
    val backgroundColor = if (selected) colorsScheme.primaryContainer else colorsScheme.surfaceBright
    val baseContentColor = if (selected) colorsScheme.contentColorFor(colorsScheme.primaryContainer) else colorsScheme.onSurface
    val resolvedIconColor = iconColor ?: if (selected) baseContentColor else colorsScheme.onSurfaceVariant
    val finalDescriptionColor = when {
        isError -> colorsScheme.error
        descriptionColor != null -> descriptionColor
        else -> baseContentColor.copy(alpha = 0.7f)
    }

    val itemModifier = modifier.fillMaxWidth().heightIn(min = adaptiveMinHeight)

    val resolvedLeadingContent: (@Composable () -> Unit)? = leadingContent ?: if (icon != null || iconPlaceholder) {
            {
                Box(
                    modifier = Modifier.size(24.dp).alpha(alpha),
                    contentAlignment = Alignment.Center,
                ) {
                    if (icon != null) {
                        Icon(imageVector = icon, contentDescription = null, tint = resolvedIconColor)
                    }
                }
            }
        } else {
            null
        }

    if (AppTheme.miuix) {
        val miuixColors = MiuixTheme.colorScheme
        val summaryColors = when {
            isError -> BasicComponentColors(miuixColors.error, miuixColors.disabledOnSurface)
            descriptionColor != null -> BasicComponentColors(descriptionColor, descriptionColor.copy(alpha = 0.4f))
            else -> BasicComponentColors(miuixColors.onSurfaceVariantSummary, miuixColors.disabledOnSurface)
        }
        val leading: (@Composable () -> Unit)? = leadingContent ?: if (icon != null || iconPlaceholder) {
            {
                Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                    if (icon != null) Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (enabled) iconColor ?: miuixColors.onSurface else miuixColors.disabledOnSurface,
                    )
                }
            }
        } else {
            null
        }
        val row: @Composable () -> Unit = {
            BasicComponent(
                modifier = modifier.fillMaxWidth(),
                title = title,
                summary = description,
                titleColor = BasicComponentColors(
                    color = if (selected) miuixColors.primary else miuixColors.onSurface,
                    disabledColor = miuixColors.disabledOnSurface,
                ),
                summaryColor = summaryColors,
                startAction = leading,
                endActions = {
                    if (trailingDivider) VerticalDivider(Modifier.height(32.dp))
                    if (handleTrailingClick != null) {
                        Row(
                            modifier = Modifier.clickable(enabled = enabled, onClick = handleTrailingClick).padding(start = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            content = trailingContent,
                        )
                    } else {
                        trailingContent()
                    }
                },
                onClick = onClick?.let { action ->
                    {
                        clickHaptic?.let { haptic.performHapticFeedback(it) }
                        action()
                    }
                },
                enabled = enabled,
            )
        }
        if (LocalInMiuixCard.current) {
            row()
        } else {
            MiCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) { row() }
        }
        return
    }

    val colors = ListItemDefaults.colors(
        containerColor = backgroundColor,
        contentColor = baseContentColor,
        leadingContentColor = resolvedIconColor,
        trailingContentColor = resolvedIconColor,
        supportingContentColor = finalDescriptionColor,
        selectedContainerColor = backgroundColor,
        selectedContentColor = baseContentColor,
        selectedLeadingContentColor = resolvedIconColor,
        selectedTrailingContentColor = resolvedIconColor,
        selectedSupportingContentColor = finalDescriptionColor,
        disabledContainerColor = backgroundColor,
        disabledContentColor = baseContentColor,
        disabledLeadingContentColor = resolvedIconColor,
        disabledTrailingContentColor = resolvedIconColor,
        disabledSupportingContentColor = finalDescriptionColor,
    )

    val shapes = ListItemDefaults.shapes(
        shape = baseShape,
        pressedShape = RoundedCornerShape(SegmentCornerRadius),
        selectedShape = baseShape,
        focusedShape = baseShape,
        hoveredShape = baseShape,
    )

    val supportingContent: (@Composable () -> Unit)? =
        description?.let { text ->
            {
                Text(text = text, style = descriptionStyle, modifier = Modifier.alpha(alpha))
            }
        }

    val trailing: @Composable () -> Unit = {
        Row(
            modifier = Modifier.alpha(alpha),
            verticalAlignment = Alignment.CenterVertically,
            content = {
                if (trailingDivider) VerticalDivider(modifier = Modifier.height(32.dp))
                Box(
                    modifier = Modifier
                        .then(
                            if (handleTrailingClick != null) {
                                Modifier.clickable(
                                    enabled = enabled,
                                    interactionSource = trailingInteractionSource,
                                    indication = LocalIndication.current,
                                    onClick = handleTrailingClick,
                                )
                            } else {
                                Modifier
                            },
                        )
                        .padding(start = if (trailingDivider) 16.dp else 0.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    trailingContent(this@Row)
                }
            },
        )
    }

    val headline: @Composable () -> Unit = {
        Box(modifier = Modifier.alpha(alpha)) {
            Text(text = title, style = titleStyle)
            foreContent()
        }
    }

    if (onClick != null) {
        SettingListItemMotion {
            ListItem(
                selected = selected,
                modifier = itemModifier,
                onClick = {
                    clickHaptic?.let { haptic.performHapticFeedback(it) }
                    onClick()
                },
                enabled = enabled,
                colors = colors,
                shapes = shapes,
                verticalAlignment = Alignment.CenterVertically,
                leadingContent = resolvedLeadingContent,
                supportingContent = supportingContent,
                trailingContent = trailing,
                interactionSource = interactionSource,
                content = headline,
            )
        }
    } else {
        ListItem(
            headlineContent = headline,
            modifier = itemModifier
                .clip(baseShape)
                .then(if (!enabled) Modifier.semantics { disabled() } else Modifier),
            colors = colors,
            leadingContent = resolvedLeadingContent,
            supportingContent = supportingContent,
            trailingContent = trailing,
        )
    }
}

/** InstallerX `SwitchWidget`：滑块恒带图标（开 ✓ / 关 ✕），整行点击切换并带震动反馈。 */
@Composable
fun SettingSwitchWidget(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    icon: ImageVector? = null,
    iconPlaceholder: Boolean = icon != null,
    enabled: Boolean = true,
    isError: Boolean = false,
    trailingDivider: Boolean = false,
) {
    val haptic = LocalHapticFeedback.current

    val handleCheckedChange: (Boolean) -> Unit = { newValue ->
        haptic.performHapticFeedback(if (newValue) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
        onCheckedChange(newValue)
    }

    val leftClickAction: () -> Unit = if (enabled) {
        { handleCheckedChange(!checked) }
    } else {
        {}
    }
    val trailingClickAction = if (trailingDivider) {
        { handleCheckedChange(!checked) }
    } else {
        null
    }
    val separateClickAreas = trailingDivider

    SettingBaseWidget(
        modifier = modifier.semantics(mergeDescendants = true) {
            role = Role.Switch
            toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
        },
        icon = icon,
        iconPlaceholder = iconPlaceholder,
        title = title,
        enabled = enabled,
        isError = isError,
        onTrailingClick = trailingClickAction,
        trailingDivider = trailingDivider,
        onClick = if (enabled) leftClickAction else null,
        clickHaptic = null,
        description = description,
    ) {
        Switch(
            modifier = Modifier.clearAndSetSemantics {},
            enabled = enabled,
            checked = checked,
            colors = SwitchDefaults.colors(
                checkedIconColor = MaterialTheme.colorScheme.primary,
                uncheckedIconColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
            thumbContent = {
                Icon(
                    imageVector = if (checked) Icons.Filled.Check else Icons.Filled.Close,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                )
            },
            onCheckedChange = if (separateClickAreas) handleCheckedChange else null,
        )
    }
}

/** InstallerX `NavigationItemWidget`：右侧圆头右箭头，可附带更新提示角标。 */
@Composable
fun SettingNavWidget(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    icon: ImageVector? = null,
    iconPlaceholder: Boolean = icon != null,
    badge: String? = null,
    enabled: Boolean = true,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    SettingBaseWidget(
        modifier = modifier,
        icon = icon,
        iconPlaceholder = iconPlaceholder,
        title = title,
        description = description,
        onClick = onClick,
        enabled = enabled,
    ) {
        if (trailing != null) {
            trailing()
        } else {
            if (!badge.isNullOrBlank()) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                modifier = if (AppTheme.miuix) Modifier.size(18.dp) else Modifier,
                tint = if (AppTheme.miuix) MiuixTheme.colorScheme.onSurfaceVariantSummary else LocalContentColor.current,
            )
        }
    }
}

/** 单选行（对应 InstallerX RadioButtonWidget）：整行可点，右侧 RadioButton。 */
@Composable
fun SettingRadioWidget(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    icon: ImageVector? = null,
    iconPlaceholder: Boolean = icon != null,
    enabled: Boolean = true,
) {
    SettingBaseWidget(
        modifier = modifier,
        icon = icon,
        iconPlaceholder = iconPlaceholder,
        title = title,
        description = description,
        selected = false,
        enabled = enabled,
        onClick = onClick,
        trailingContent = {
            RadioButton(selected = selected, onClick = null, enabled = enabled)
        },
    )
}

/**
 * 自定义控件块（ChoiceStrip / 滑块 / 输入框 / 按钮组等）在 [SegmentedGroup] 里的容器：
 * 与 [SettingBaseWidget] 相同的 surfaceBright 底色和分段圆角。
 */
@Composable
fun SettingBlockItem(
    modifier: Modifier = Modifier,
    title: String? = null,
    description: String? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(6.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    if (AppTheme.miuix) {
        val colors = MiuixTheme.colorScheme
        val block: @Composable (Modifier) -> Unit = { blockModifier ->
            Column(
                modifier = blockModifier.fillMaxWidth().padding(contentPadding),
                verticalArrangement = verticalArrangement,
            ) {
                if (!title.isNullOrEmpty()) {
                    Text(text = title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                }
                if (!description.isNullOrEmpty()) {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariantSummary,
                    )
                }
                content()
            }
        }
        if (LocalInMiuixCard.current) {
            block(modifier)
        } else {
            MiCard(modifier = modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) { block(Modifier) }
        }
        return
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = LocalSegmentedItemShape.current,
        color = MaterialTheme.colorScheme.surfaceBright,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(contentPadding),
            verticalArrangement = verticalArrangement,
        ) {
            if (!title.isNullOrEmpty()) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            }
            if (!description.isNullOrEmpty()) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                )
            }
            content()
        }
    }
}
