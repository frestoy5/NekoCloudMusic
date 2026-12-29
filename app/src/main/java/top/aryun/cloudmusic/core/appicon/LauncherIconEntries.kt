package top.aryun.cloudmusic.core.appicon

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/** 清单里每个 [AppIconPreset] 对应一个桌面入口别名，保证只启用选中的那一个。 */
internal object LauncherIconEntries {
    private const val TAG = "LauncherIconEntries"

    /** 经典图标沿用旧版 MainActivity 组件名，其余与清单里的 activity-alias 一一对应。 */
    fun componentClassName(preset: AppIconPreset): String =
        if (preset == AppIconPreset.CLASSIC) {
            "top.aryun.cloudmusic.MainActivity"
        } else {
            "top.aryun.cloudmusic.launcher." + preset.id.replaceFirstChar(Char::uppercaseChar)
        }

    /** 与清单默认状态一致时用 DEFAULT，避免在系统里留下多余的覆盖记录。 */
    fun desiredState(entry: AppIconPreset, selected: AppIconPreset): Int = when {
        entry == AppIconPreset.CLASSIC && entry == selected -> PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
        entry == AppIconPreset.CLASSIC -> PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        entry == selected -> PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        else -> PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
    }

    @Synchronized
    fun apply(context: Context, selected: AppIconPreset): Boolean {
        return try {
            val changes = pendingChanges(context, selected)
            if (changes.isEmpty()) return true
            context.packageManager.applyStates(changes)
            pendingChanges(context, selected).isEmpty()
        } catch (error: RuntimeException) {
            // 个别系统会限制应用启停自己的组件，失败时保留原来的入口
            false
        }
    }

    // 先启用新入口再停用旧入口，中途被打断也不会让桌面上一个入口都没有。
    private fun pendingChanges(context: Context, selected: AppIconPreset): List<Pair<ComponentName, Int>> =
        AppIconPreset.entries
            .sortedByDescending { it == selected }
            .map { ComponentName(context.packageName, componentClassName(it)) to desiredState(it, selected) }
            .filter { (component, state) -> context.packageManager.getComponentEnabledSetting(component) != state }

    private fun PackageManager.applyStates(changes: List<Pair<ComponentName, Int>>) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // 一次提交，桌面只收到一次变化，不会先少一个图标再多一个。
            setComponentEnabledSettings(
                changes.map { (component, state) ->
                    PackageManager.ComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
                },
            )
            return
        }
        changes.forEach { (component, state) ->
            setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
        }
    }
}
