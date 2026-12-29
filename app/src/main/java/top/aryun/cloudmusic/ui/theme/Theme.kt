package top.aryun.cloudmusic.ui.theme

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import android.os.Build
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.LocalOverscrollFactory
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
import androidx.compose.runtime.remember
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
import top.yukonga.miuix.kmp.anim.folmeSpring
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.darkColorScheme as miuixDark
import top.yukonga.miuix.kmp.theme.defaultTextStyles
import top.yukonga.miuix.kmp.theme.lightColorScheme as miuixLight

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

    var miuix by mutableStateOf(AppGraph.store.useMiuix)
        private set

    fun applyMiuix(value: Boolean) {
        miuix = value
        AppGraph.store.useMiuix = value
    }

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

internal fun Colors.sharedColors(dark: Boolean) = (if (dark) darkColorScheme() else lightColorScheme()).copy(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = tertiaryContainer,
    onPrimaryContainer = onTertiaryContainer,
    secondary = primary,
    onSecondary = onPrimary,
    secondaryContainer = secondaryContainer,
    onSecondaryContainer = onSurface,
    tertiary = primaryVariant,
    onTertiary = onPrimary,
    tertiaryContainer = tertiaryContainer,
    onTertiaryContainer = onTertiaryContainer,
    background = surface,
    onBackground = onSurface,
    surface = background,
    onSurface = onSurface,
    surfaceVariant = secondaryContainer,
    onSurfaceVariant = onSurfaceVariantSummary,
    surfaceBright = background,
    surfaceContainerLowest = surface,
    surfaceContainerLow = background,
    surfaceContainer = surface,
    surfaceContainerHigh = surfaceContainerHigh,
    surfaceContainerHighest = surfaceContainerHighest,
    outline = outline,
    outlineVariant = dividerLine,
    error = error,
    onError = onError,
    errorContainer = errorContainer,
    onErrorContainer = onErrorContainer,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private object MiuixMotion : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = folmeSpring(0.9f, 0.35f)
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = folmeSpring(0.9f, 0.2f)
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = folmeSpring(0.95f, 0.5f)
    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = folmeSpring(1f, 0.3f)
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = folmeSpring(1f, 0.2f)
    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = folmeSpring(1f, 0.45f)
}

private val MiuixTypography = with(defaultTextStyles()) {
    Typography(
        displaySmall = title1, headlineMedium = title1, headlineSmall = title2,
        titleLarge = title3, titleMedium = main, titleSmall = headline2,
        bodyLarge = body1, bodyMedium = body2, bodySmall = footnote1,
        labelLarge = body1, labelMedium = footnote1, labelSmall = footnote2,
    )
}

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
    val miuix = AppTheme.miuix
    // 设置 → 主题：界面大小改 dp 换算（所有控件一起放大缩小），
    // 字体大小改 sp 换算（在系统字号的基础上再乘一个倍数，只动文字）。
    // 两项都在根上换 Density，各页面无需感知，改完立即重排。
    val baseDensity = LocalDensity.current
    val appDensity = Density(
        density = baseDensity.density * AppTheme.uiScale,
        fontScale = baseDensity.fontScale * AppTheme.fontScale,
    )

    val fallbackPalette = remember(darkTheme) { if (darkTheme) miuixDark() else miuixLight() }
    val controller = remember(miuix, darkTheme, AppTheme.mode) {
        if (miuix) {
            ThemeController(
                colorSchemeMode = when (AppTheme.mode) {
                    AppTheme.LIGHT -> ColorSchemeMode.Light
                    AppTheme.DARK -> ColorSchemeMode.Dark
                    else -> ColorSchemeMode.System
                },
                isDark = darkTheme,
            )
        } else {
            ThemeController(
                colorSchemeMode = ColorSchemeMode.System,
                lightColors = fallbackPalette,
                darkColors = fallbackPalette,
                isDark = darkTheme,
            )
        }
    }
    val outerIndication = LocalIndication.current
    val outerOverscroll = LocalOverscrollFactory.current
    MiuixTheme(controller = controller) {
        val palette = MiuixTheme.colorScheme
        // Material You：Android 12+ 跟随壁纸动态取色，低版本回退到标准 M3 色板
        val colorScheme = if (miuix) {
            palette.sharedColors(darkTheme)
        } else {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && darkTheme ->
                    dynamicDarkColorScheme(context)

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                    dynamicLightColorScheme(context)

                darkTheme -> DarkColors
                else -> LightColors
            }
        }
        WindowAppearance(colorScheme.background, darkTheme)
        CompositionLocalProvider(LocalDensity provides appDensity) {
            MaterialExpressiveTheme(
                colorScheme = colorScheme,
                motionScheme = if (miuix) MiuixMotion else MotionScheme.expressive(),
                shapes = AppShapes,
                typography = if (miuix) MiuixTypography else AppTypography,
            ) {
                Box(Modifier.fillMaxSize()) {
                    CompositionLocalProvider(
                        top.yukonga.miuix.kmp.theme.LocalContentColor provides palette.onBackground,
                        LocalDeviceCornerRadius provides if (miuix) deviceCornerRadius() else 0.dp,
                        LocalIndication provides if (miuix) LocalIndication.current else outerIndication,
                        LocalOverscrollFactory provides if (miuix) LocalOverscrollFactory.current else outerOverscroll,
                        content = content,
                    )
                    // 深浅色切换的圆形揭示：盖在整个应用最上层，包括各页面与弹窗
                    ThemeRevealHost()
                }
            }
        }
    }
}
