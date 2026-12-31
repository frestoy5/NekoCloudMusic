package top.aryun.cloudmusic.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.ui.theme.AppTheme
import top.aryun.cloudmusic.ui.theme.HoloActionBarDark
import top.aryun.cloudmusic.ui.theme.HoloActionBarLight
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.IconButton

/** Android 4 风格 ActionBar：48dp 深/浅灰条、左侧返回箭头、2dp Holo 蓝底线。 */
@Composable
fun HoloActionBar(
    title: String,
    onBack: (() -> Unit)? = null,
    onMenuClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val dark = AppTheme.isDark()
    val background = if (dark) HoloActionBarDark else HoloActionBarLight
    val foreground = if (dark) Color(0xFFFFFFFF) else Color(0xFF111111)
    val navigation = onBack ?: onMenuClick
    Column(Modifier.fillMaxWidth().background(background)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().height(48.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (navigation != null) {
                IconButton(onClick = navigation) {
                    Icon(
                        imageVector = if (onBack != null) Icons.AutoMirrored.Filled.ArrowBack else Icons.Rounded.Menu,
                        contentDescription = stringResource(if (onBack != null) R.string.set_back else R.string.app_open_drawer),
                        tint = foreground,
                    )
                }
            }
            Text(
                text = title,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = if (navigation == null) 16.dp else 0.dp, end = 8.dp),
                color = foreground,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, fontWeight = FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            CompositionLocalProvider(LocalContentColor provides foreground) {
                Row(verticalAlignment = Alignment.CenterVertically, content = actions)
            }
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(MaterialTheme.colorScheme.primary))
    }
}

/** Android 4 风格的页面骨架：简单 ActionBar + 可选页签 + 底部栏/内容。 */
@Composable
fun HoloPageScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    onMenuClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    modifier: Modifier = Modifier,
    bottomBar: @Composable () -> Unit = {},
    belowTitle: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                HoloActionBar(title, onBack, onMenuClick, actions)
                belowTitle()
            }
        },
        bottomBar = bottomBar,
    ) { paddingValues -> content(paddingValues) }
}
