package top.aryun.cloudmusic.ui.theme

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.ui.theme.reveal.ThemeRevealHost

/**
 * 外观与尺寸：跟随系统 / 强制白天 / 强制黑夜，以及界面大小、字体大小倍数。
 *
 * 设置页写入后立即生效并持久化到 [AppGraph.store]，主题色板、窗口底色、
 * 状态栏图标与根 Density 统一从这里取值，避免各处各自判断导致不一致。
 */
object AppTheme {
    const val SYSTEM = "system"
    const val LIGHT = "light"
    const val DARK = "dark"

    /** 当前模式（Compose 可观察）。AppGraph 在 Application.onCreate 中先于界面初始化。 */
    var mode: String by mutableStateOf(AppGraph.store.themeMode)
        private set

    /**
     * 界面大小倍数（dp 尺寸整体缩放），持久化到 [AppGraph.store]。
     * 改动后整棵 Compose 树按新 Density 重排，无需重启。
     */
    var uiScale: Float by mutableStateOf(AppGraph.store.uiScale)
        private set

    /** 字体大小倍数（sp → px 的换算缩放），只影响字号。 */
    var fontScale: Float by mutableStateOf(AppGraph.store.fontScale)
        private set

    fun applyMode(value: String) {
        mode = value
        AppGraph.store.themeMode = value
    }

    fun applyUiScale(value: Float) {
        uiScale = value
        AppGraph.store.uiScale = value
    }

    fun applyFontScale(value: Float) {
        fontScale = value
        AppGraph.store.fontScale = value
    }

    /** 是否为深色：手动选择优先，跟随系统时取手机的深色开关。 */
    @Composable
    fun isDark(): Boolean = when (mode) {
        LIGHT -> false
        DARK -> true
        else -> isSystemInDarkTheme()
    }
}

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB2C5FF),
    onPrimary = Color(0xFF002B73),
    primaryContainer = Color(0xFF203F89),
    onPrimaryContainer = Color(0xFFDBE2FF),
    secondary = BrandViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF413667),
    onSecondaryContainer = Color(0xFFCFC4FF),
    tertiary = BrandAqua,
    onTertiary = Color(0xFF04231F),
    background = NightBackground,
    onBackground = NightOnBackground,
    surface = NightSurface,
    onSurface = NightOnBackground,
    surfaceVariant = NightSurfaceHigh,
    onSurfaceVariant = NightOnSurfaceVariant,
    surfaceContainerLowest = NightBackground,
    surfaceContainerLow = NightSurface,
    surfaceContainer = NightSurfaceHigh,
    surfaceContainerHigh = Color(0xFF282B35),
    surfaceContainerHighest = Color(0xFF333642),
    outline = NightOutline,
    outlineVariant = NightOutline,
    error = BrandRose,
    onError = Color.White,
)

private val LightColors = lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDFE6FF),
    onPrimaryContainer = Color(0xFF0B2B7A),
    secondary = BrandViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEAE3FF),
    onSecondaryContainer = Color(0xFF2A1B6B),
    tertiary = BrandAqua,
    background = DayBackground,
    onBackground = DayOnBackground,
    surface = DaySurface,
    onSurface = DayOnBackground,
    surfaceVariant = DaySurfaceHigh,
    onSurfaceVariant = DayOnSurfaceVariant,
    surfaceContainerLowest = DaySurface,
    surfaceContainerLow = DaySurface,
    surfaceContainer = DaySurfaceHigh,
    surfaceContainerHigh = Color(0xFFE7EAF5),
    surfaceContainerHighest = Color(0xFFDDE2F0),
    outline = DayOutline,
    outlineVariant = DayOutline,
    error = BrandRose,
    onError = Color.White,
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val AppTypography = Typography(
    displaySmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 42.sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 36.sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp),
)

@Composable
private fun WindowAppearance(background: Color, darkTheme: Boolean) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        LocalConfiguration.current
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.setBackgroundDrawable(ColorDrawable(background.toArgb()))
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun YZLiYinTheme(
    darkTheme: Boolean = AppTheme.isDark(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    // 设置 → 主题：界面大小改 dp 换算（所有控件一起放大缩小），
    // 字体大小改 sp 换算（在系统字号的基础上再乘一个倍数，只动文字）。
    // 两项都在根上换 Density，各页面无需感知，改完立即重排。
    val baseDensity = LocalDensity.current
    val appDensity = Density(
        density = baseDensity.density * AppTheme.uiScale,
        fontScale = baseDensity.fontScale * AppTheme.fontScale,
    )

    // Material You：Android 12+ 跟随壁纸动态取色，低版本回退到标准 M3 色板
    val colorScheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && darkTheme ->
            dynamicDarkColorScheme(context)

        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            dynamicLightColorScheme(context)

        darkTheme -> DarkColors
        else -> LightColors
    }
    WindowAppearance(colorScheme.background, darkTheme)
    CompositionLocalProvider(LocalDensity provides appDensity) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            shapes = AppShapes,
            typography = AppTypography,
        ) {
            Box(Modifier.fillMaxSize()) {
                content()
                // 深浅色切换的圆形揭示：盖在整个应用最上层，包括各页面与弹窗
                ThemeRevealHost()
            }
        }
    }
}
