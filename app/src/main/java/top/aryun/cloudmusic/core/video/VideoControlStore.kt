package top.aryun.cloudmusic.core.video

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow

/** B 站视频播放的手势与画面设置（原番剧设置中仍在使用的部分）。 */
class VideoControlStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("yuefan_bangumi", Context.MODE_PRIVATE)

    val settingsRevision = MutableStateFlow(0)

    var gestureSeek: Boolean
        get() = prefs.getBoolean("gesture_seek", true)
        set(value) = setting { putBoolean("gesture_seek", value) }

    var longPressSpeed: Boolean
        get() = prefs.getBoolean("long_press_speed", true)
        set(value) = setting { putBoolean("long_press_speed", value) }

    var holdSpeed: Float
        get() = prefs.getFloat("video_hold_speed", 2f).coerceIn(1.5f, 3f)
        set(value) = setting { putFloat("video_hold_speed", value.coerceIn(1.5f, 3f)) }

    var seekPreview: Boolean
        get() = prefs.getBoolean("video_seek_preview", true)
        set(value) = setting { putBoolean("video_seek_preview", value) }

    var autoPip: Boolean
        get() = prefs.getBoolean("video_auto_pip", false)
        set(value) = setting { putBoolean("video_auto_pip", value) }

    var superResolution: Boolean
        get() = prefs.getBoolean("video_super_resolution", false)
        set(value) = setting { putBoolean("video_super_resolution", value) }

    private fun setting(block: SharedPreferences.Editor.() -> Unit) {
        prefs.edit().apply(block).apply()
        settingsRevision.value++
    }
}
