package top.aryun.cloudmusic.ui.screen

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.ui.components.ChoiceStrip
import top.aryun.cloudmusic.ui.components.SegmentedGroup
import top.aryun.cloudmusic.ui.components.SettingBlockItem

/** B 站视频播放手势、预览、自动画中画与超分设置；不再挂在番剧设置入口下。 */
@Composable
internal fun VideoControlSettings() {
    val store = AppGraph.videoControls
    val settingsRev by store.settingsRevision.collectAsStateWithLifecycle()
    val gestureSeek = remember(settingsRev) { store.gestureSeek }
    val longPressSpeed = remember(settingsRev) { store.longPressSpeed }
    val speed = remember(settingsRev) { store.holdSpeed }
    val preview = remember(settingsRev) { store.seekPreview }
    val autoPip = remember(settingsRev) { store.autoPip }
    val upscale = remember(settingsRev) { store.superResolution }
    val textColor = MaterialTheme.colorScheme.onSurface
    SegmentedGroup(title = stringResource(R.string.video_settings)) {
        item(key = "gestureSeek") {
            SwitchRow(
                title = R.string.bangumi_settings_gesture_seek,
                desc = R.string.bangumi_settings_gesture_seek_desc,
                checked = gestureSeek,
                textColor = textColor,
                icon = Icons.Rounded.Swipe,
            ) { store.gestureSeek = it }
        }
        item(key = "longPress") {
            SwitchRow(
                title = R.string.bangumi_settings_long_press_speed,
                desc = R.string.bangumi_settings_long_press_speed_desc,
                checked = longPressSpeed,
                textColor = textColor,
                icon = Icons.Rounded.Speed,
            ) { store.longPressSpeed = it }
        }
        if (longPressSpeed) {
            item(key = "holdSpeed") {
                SettingBlockItem(title = stringResource(R.string.video_hold_speed)) {
                    val rates = listOf(1.5f, 2f, 2.5f, 3f)
                    ChoiceStrip(
                        labels = rates.map(::videoSpeedLabel),
                        selectedIndex = rates.indexOf(speed),
                        onSelect = { store.holdSpeed = rates[it] },
                    )
                }
            }
        }
        item(key = "preview") {
            SwitchRow(
                R.string.video_preview, R.string.video_preview_desc, preview,
                textColor, Icons.Rounded.Preview,
            ) { store.seekPreview = it }
        }
        item(key = "autoPip") {
            SwitchRow(
                R.string.video_auto_pip, R.string.video_auto_pip_desc, autoPip,
                textColor, Icons.Rounded.PictureInPictureAlt,
            ) { store.autoPip = it }
        }
        item(key = "upscale") {
            SwitchRow(
                R.string.video_upscale, R.string.video_upscale_desc, upscale,
                textColor, Icons.Rounded.HighQuality,
            ) { store.superResolution = it }
        }
    }
}
