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
    // Removed from the picker; kept so existing installs keep a valid launcher entry
    // until the startup migration switches them to the classic icon.
    SAKURA("sakura", R.mipmap.ic_launcher_sakura, R.string.app_icon_sakura, R.string.app_icon_sakura_desc),
    MINIMAL("minimal", R.mipmap.ic_launcher_minimal, R.string.app_icon_minimal, R.string.app_icon_minimal_desc),
    WAVE("wave", R.mipmap.ic_launcher_wave, R.string.app_icon_wave, R.string.app_icon_wave_desc),
    RIBBON("ribbon", R.mipmap.ic_launcher_ribbon, R.string.app_icon_ribbon, R.string.app_icon_ribbon_desc),
    GOLD("gold", R.mipmap.ic_launcher_gold, R.string.app_icon_gold, R.string.app_icon_gold_desc),
    VINYL("vinyl", R.mipmap.ic_launcher_vinyl, R.string.app_icon_vinyl, R.string.app_icon_vinyl_desc),
    CASSETTE("cassette", R.mipmap.ic_launcher_cassette, R.string.app_icon_cassette, R.string.app_icon_cassette_desc),
    INK("ink", R.mipmap.ic_launcher_ink, R.string.app_icon_ink, R.string.app_icon_ink_desc);

    /** These presets were removed from the UI; only retained for legacy launcher entries. */
    val hiddenFromPicker: Boolean get() = id in setOf("sakura", "gold", "vinyl", "cassette")

    companion object {
        fun fromId(id: String?): AppIconPreset = entries.firstOrNull { it.id == id } ?: CLASSIC
    }
}
