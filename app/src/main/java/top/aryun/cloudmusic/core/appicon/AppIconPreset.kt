package top.aryun.cloudmusic.core.appicon

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import top.aryun.cloudmusic.R

/**
 * 内置应用图标。id 会写入偏好设置并决定桌面入口别名，发布后不要改名。
 * 资源移植自 NeriPlayer 的自适应图标。
 */
enum class AppIconPreset(
    val id: String,
    @param:DrawableRes @field:DrawableRes val launcherIconRes: Int,
    @param:StringRes @field:StringRes val labelRes: Int,
    @param:StringRes @field:StringRes val descriptionRes: Int,
) {
    CLASSIC("classic", 0, R.string.app_icon_classic, R.string.app_icon_classic_desc),
    MINIMAL("minimal", R.mipmap.ic_launcher_minimal, R.string.app_icon_minimal, R.string.app_icon_minimal_desc),
    WAVE("wave", R.mipmap.ic_launcher_wave, R.string.app_icon_wave, R.string.app_icon_wave_desc),
    RIBBON("ribbon", R.mipmap.ic_launcher_ribbon, R.string.app_icon_ribbon, R.string.app_icon_ribbon_desc),
    INK("ink", R.mipmap.ic_launcher_ink, R.string.app_icon_ink, R.string.app_icon_ink_desc);

    companion object {
        fun fromId(id: String?): AppIconPreset = entries.firstOrNull { it.id == id } ?: CLASSIC
    }
}
