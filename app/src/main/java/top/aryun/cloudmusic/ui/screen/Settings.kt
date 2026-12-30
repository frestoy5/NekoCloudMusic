package top.aryun.cloudmusic.ui.screen

import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Translate
import top.aryun.cloudmusic.ui.components.ExpressiveSettingsScaffold
import top.aryun.cloudmusic.ui.components.SegmentedGroup
import top.aryun.cloudmusic.ui.components.SettingBaseWidget
import top.aryun.cloudmusic.ui.components.SettingBlockItem
import top.aryun.cloudmusic.ui.components.SettingNavWidget
import top.aryun.cloudmusic.ui.components.SettingSwitchWidget
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Subtitles
import top.aryun.cloudmusic.ui.widgets.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import top.aryun.cloudmusic.ui.widgets.FilledTonalButton
import top.aryun.cloudmusic.ui.widgets.FilterChip
import androidx.compose.material3.HorizontalDivider
import top.aryun.cloudmusic.ui.theme.Icon
import top.aryun.cloudmusic.ui.widgets.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import top.aryun.cloudmusic.ui.widgets.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import top.aryun.cloudmusic.ui.widgets.Switch
import androidx.compose.material3.Text
import top.aryun.cloudmusic.ui.widgets.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlinx.coroutines.withContext
import top.aryun.cloudmusic.BuildConfig
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.appicon.AppIconPreset
import top.aryun.cloudmusic.core.appicon.CustomAppIcon
import top.aryun.cloudmusic.core.appicon.LauncherIconEntries
import top.aryun.cloudmusic.core.update.UpdateCheckOutcome
import top.aryun.cloudmusic.core.update.UpdateChecker
import top.aryun.cloudmusic.core.update.UpdateRelease
import top.aryun.cloudmusic.core.data.SessionStore
import top.aryun.cloudmusic.core.model.LyricLine
import top.aryun.cloudmusic.core.model.Source
import top.aryun.cloudmusic.player.AudioCache
import top.aryun.cloudmusic.player.CrossSourceMatch
import top.aryun.cloudmusic.player.PlayerController
import top.aryun.cloudmusic.ui.Routes
import top.aryun.cloudmusic.ui.components.ChoiceStrip
import top.aryun.cloudmusic.ui.components.ExpressiveSwitch
import top.aryun.cloudmusic.ui.components.InlineLoader
import top.aryun.cloudmusic.ui.components.UpdateDialog
import top.aryun.cloudmusic.ui.components.biliCcLanguageLabel
import top.aryun.cloudmusic.ui.components.minutesLabel
import top.aryun.cloudmusic.ui.theme.AppTheme
import top.aryun.cloudmusic.ui.theme.PageLayer
import top.aryun.cloudmusic.ui.theme.miuixPageMotion
import top.aryun.cloudmusic.ui.theme.reveal.findHostActivity
import top.aryun.cloudmusic.ui.theme.reveal.requestThemeModeChange
import top.aryun.cloudmusic.util.AppLocale
import top.aryun.cloudmusic.util.NPLogger
import top.aryun.cloudmusic.util.applyScreenOrientation

private data class Quality(val id: String, @StringRes val label: Int)

private data class Appearance(val id: String, @StringRes val label: Int)

/**
 * FilterChip 选项：id 落盘、label 上屏；横屏竖屏与跨源跟随两组都用它。
 *
 * label 是泛型而不是固定 @StringRes Int：界面语言那组要按各自原生语言显示
 * 「中文 / 日本語 / English」（不翻译、不上资源），其余组存资源 id、上屏前再
 * stringResource。
 */
private data class ChipOption<T>(val id: String, val label: T)

/** 外观模式选项，id 与 [AppTheme] 常量一致并持久化到 SessionStore。 */
private val appearances = listOf(
    Appearance(AppTheme.SYSTEM, R.string.lang_follow_system),
    Appearance(AppTheme.LIGHT, R.string.set_theme_light),
    Appearance(AppTheme.DARK, R.string.set_theme_dark),
)

/** 播放页样式：id 与 SessionStore.playerStyle 一致。 */
private val playerStyleOptions = listOf(
    ChipOption("classic", R.string.set_player_style_classic),
    ChipOption("immersive", R.string.set_player_style_immersive),
    ChipOption("apple", R.string.set_player_style_apple),
)

/** 屏幕方向：手机想用平板那样的横屏排版、平板想锁竖屏，都从这里切。 */
private val orientationOptions = listOf(
    ChipOption("auto", R.string.set_auto),
    ChipOption("portrait", R.string.set_orientation_portrait),
    ChipOption("landscape", R.string.set_orientation_landscape),
)

/**
 * 界面语言选项：id 与 [AppLocale] 常量一致，与 SessionStore.language 对齐。
 * 三个语言名按**它们自己的语言**显示（不翻译）；「跟随系统」那项的 label 不上屏，
 * 实际取 stringResource(lang_follow_system)，才能跟着当前界面语言走。
 */
private val languageOptions = listOf(
    ChipOption(AppLocale.SYSTEM, "跟随系统"),
    ChipOption(AppLocale.ZH, "中文"),
    ChipOption(AppLocale.JA, "日本語"),
    ChipOption(AppLocale.EN, "English"),
)

/** 跨源跟随元数据：id 与 SessionStore.metadataFollow 一致（off 为关闭、用当前源的封面/歌手）。 */
private val followOptions = listOf(
    ChipOption("off", R.string.set_follow_off),
    ChipOption("netease", R.string.set_src_netease),
    ChipOption("kugou", R.string.set_src_kugou),
    ChipOption("bilibili", R.string.set_src_bilibili),
    ChipOption("qq", R.string.set_src_qq),
    ChipOption(SessionStore.FOLLOW_AUTO, R.string.set_auto),
)

/** 自动寻找歌词：auto 或指定平台；id 与 SessionStore.lyricFind 一致。 */
private val lyricFindOptions = listOf(
    ChipOption(SessionStore.LYRIC_FIND_AUTO, R.string.set_auto),
    ChipOption("qq", R.string.src_qq),
    ChipOption("netease", R.string.set_src_netease),
    ChipOption("kugou", R.string.set_src_kugou),
    ChipOption("bilibili", R.string.set_src_bilibili),
    ChipOption("youtube", R.string.src_youtube),
)

private val neteaseQualities = listOf(
    Quality("standard", R.string.set_q_standard),
    Quality("higher", R.string.set_q_higher),
    Quality("exhigh", R.string.set_q_exhigh),
    Quality("lossless", R.string.set_q_lossless),
    Quality("hires", R.string.set_q_hires),
)

private val kugouQualities = listOf(
    Quality("auto", R.string.set_auto),
    Quality("128", R.string.set_q_128k),
    Quality("320", R.string.set_q_320k),
    Quality("flac", R.string.set_q_lossless),
    Quality("high", R.string.set_q_high),
    Quality("super", R.string.set_q_super),
)

private val biliQualities = listOf(
    Quality("auto", R.string.set_auto),
    Quality("64", R.string.set_q_64k),
    Quality("132", R.string.set_q_132k),
    Quality("192", R.string.set_q_192k),
)

private val qqQualities = listOf(
    Quality("auto", R.string.set_auto),
    Quality("128", R.string.set_q_128k),
    Quality("320", R.string.set_q_320k),
    Quality("lossless", R.string.set_q_lossless),
    Quality("hires", R.string.set_q_hires),
)

private val kuwoQualities = listOf(
    Quality("auto", R.string.set_auto),
    Quality("128", R.string.set_q_128k),
    Quality("320", R.string.set_q_320k),
    Quality("lossless", R.string.set_q_lossless),
)

private val youtubeQualities = listOf(
    Quality("low", R.string.pl_q_low),
    Quality("medium", R.string.pl_q_medium),
    Quality("high", R.string.pl_q_high),
    Quality("very_high", R.string.pl_q_exhigh),
)

/**
 * 设置页的一节。主页只列入口（图标 + 标题 + 一句话说明），具体条目放在各节的子页里，
 * 组织方式参考 NeriPlayer 的设置页。
 */
private enum class SettingSection(
    @StringRes val title: Int,
    @StringRes val desc: Int,
    val icon: ImageVector,
) {
    ACCOUNTS(
        R.string.set_sec_accounts_title,
        R.string.set_sec_accounts_desc,
        Icons.Filled.AccountCircle,
    ),
    THEME(R.string.set_sec_theme_title, R.string.set_sec_theme_desc, Icons.Outlined.Palette),
    QUALITY(R.string.set_sec_quality_title, R.string.set_sec_quality_desc, Icons.Filled.Audiotrack),
    PLAYBACK(
        R.string.set_sec_playback_title,
        R.string.set_sec_playback_desc,
        Icons.AutoMirrored.Outlined.PlaylistPlay,
    ),
    LYRICS(R.string.set_sec_lyrics_title, R.string.set_sec_lyrics_desc, Icons.Outlined.Subtitles),
    MEMBERSHIP(
        R.string.set_sec_membership_title,
        R.string.set_sec_membership_desc,
        Icons.Outlined.CardGiftcard,
    ),
    CUSTOM_SOURCES(
        R.string.set_sec_custom_sources_title,
        R.string.set_sec_custom_sources_desc,
        Icons.Outlined.Code,
    ),
    BANGUMI(R.string.set_sec_bangumi_title, R.string.set_sec_bangumi_desc, Icons.Filled.Tv),
    CLEANUP(R.string.set_sec_cleanup_title, R.string.set_sec_cleanup_desc, Icons.Filled.FilterAlt),
    CACHE(R.string.set_sec_cache_title, R.string.set_sec_cache_desc, Icons.Outlined.Storage),
    LISTEN_TOGETHER(
        R.string.set_sec_listen_together_title,
        R.string.set_sec_listen_together_desc,
        Icons.Outlined.Cloud,
    ),
    HOOK(R.string.set_sec_hook_title, R.string.set_sec_hook_desc, Icons.Outlined.Extension),
    ABOUT(R.string.set_sec_about_title, R.string.set_sec_about_desc, Icons.Outlined.Info),
}

/** 主页分组：账号/主题、音质/播放/歌词、缓存/一起听/Hook/关于。 */
private val settingsGroups = listOf(
    listOf(SettingSection.ACCOUNTS, SettingSection.THEME),
    listOf(
        SettingSection.QUALITY,
        SettingSection.PLAYBACK,
        SettingSection.LYRICS,
        SettingSection.MEMBERSHIP,
        SettingSection.CUSTOM_SOURCES,
    ),
    listOf(SettingSection.BANGUMI, SettingSection.CLEANUP),
    listOf(SettingSection.CACHE, SettingSection.LISTEN_TOGETHER, SettingSection.HOOK, SettingSection.ABOUT),
)

/** 与 [settingsGroups] 一一对应的分组标题。 */
private val settingsGroupTitles = listOf(
    R.string.set_group_accounts,
    R.string.set_group_playback,
    R.string.set_group_bangumi,
    R.string.set_group_other,
)

/**
 * 设置页（InstallerX-Revived MD3 Expressive 布局）：主页是分段入口组，点进去是对应子页。
 * 子页用 LargeFlexibleTopAppBar（默认折叠、圆返回钮 + 同行标题）+ SegmentedGroup 分段卡片。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(nav: NavController, initialSection: String? = null) {
    val latestUpdate by UpdateChecker.available.collectAsStateWithLifecycle()

    // 存 name 而不是枚举本身，rememberSaveable 对枚举的可保存性没有保证
    var sectionName by rememberSaveable { mutableStateOf<String?>(initialSection) }
    val section = sectionName?.let { name -> SettingSection.values().firstOrNull { it.name == name } }

    // 子页不是独立 nav 目的地；系统返回先回到设置总览，而不是直接退回首页。
    BackHandler(enabled = section != null) { sectionName = null }

    val miuix = AppTheme.miuix
    val motion = miuixPageMotion(pop = section == null)
    AnimatedContent(
        targetState = section,
        modifier = Modifier,
        transitionSpec = {
            if (miuix) motion else {
                (slideInHorizontally { it / 4 } + fadeIn(tween(180))) togetherWith
                    (slideOutHorizontally { -it / 4 } + fadeOut(tween(120)))
            }
        },
        label = "settingsSection",
    ) { targetSection ->
        PageLayer {
            if (targetSection == null) {
                ExpressiveSettingsScaffold(
                    title = stringResource(R.string.app_tab_settings),
                    onBack = {
                        if (!nav.popBackStack()) {
                            nav.navigate(Routes.HOME) { popUpTo(0) }
                        }
                    },
                ) {
                    settingsGroups.forEachIndexed { index, group ->
                        SegmentedGroup(title = stringResource(settingsGroupTitles[index])) {
                            group.forEach { s ->
                                item(key = s.name) {
                                    SettingNavWidget(
                                        title = stringResource(s.title),
                                        description = stringResource(s.desc),
                                        icon = s.icon,
                                        iconPlaceholder = true,
                                        badge = if (s == SettingSection.ABOUT && latestUpdate != null) {
                                            stringResource(R.string.home_update_available)
                                        } else {
                                            null
                                        },
                                        onClick = { sectionName = s.name },
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                SettingsDetail(
                    section = targetSection,
                    onBack = { sectionName = null },
                    nav = nav,
                )
            }
        }
    }
}

/** 子页：LargeFlexibleTopAppBar（圆返回钮 + 标题）+ 各节的分段设置组。 */
@Composable
private fun SettingsDetail(
    section: SettingSection,
    onBack: () -> Unit,
    nav: NavController,
) {
    // Bangumi 节内部还有一层子页，把页码抬到这里让顶栏标题与返回键直接接管
    var bangumiPageName by rememberSaveable(section.name) { mutableStateOf<String?>(null) }
    val bangumiPage = if (section == SettingSection.BANGUMI) {
        BangumiPage.fromName(bangumiPageName)
    } else {
        null
    }

    ExpressiveSettingsScaffold(
        title = stringResource(bangumiPage?.title ?: section.title),
        onBack = {
            if (bangumiPage != null) {
                bangumiPageName = null
            } else {
                onBack()
            }
        },
    ) {
        when (section) {
            SettingSection.ACCOUNTS -> Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                AccountsPane(nav)
            }

            SettingSection.THEME -> ThemeSection()
            SettingSection.QUALITY -> QualitySection(nav)
            SettingSection.PLAYBACK -> PlaybackSection()
            SettingSection.LYRICS -> LyricsSection()
            SettingSection.MEMBERSHIP -> MembershipClaimCards()
            SettingSection.CUSTOM_SOURCES -> CustomSourcesSection()
            SettingSection.BANGUMI -> BangumiSettingsSection(
                pageName = bangumiPageName,
                onPageNameChange = { bangumiPageName = it },
            )

            SettingSection.CLEANUP -> CleanupSection()
            SettingSection.CACHE -> CacheSection()
            SettingSection.LISTEN_TOGETHER -> ListenTogetherSection(nav)
            SettingSection.HOOK -> HookSection()
            SettingSection.ABOUT -> AboutSection(nav)
        }
    }
}

// ==================== 各节内容 ====================

@Composable
private fun ThemeSection() {
    val store = AppGraph.store
    val context = LocalContext.current
    val textColor = MaterialTheme.colorScheme.onSurface
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val rootView = LocalView.current
    val currentDark = AppTheme.isDark()
    val systemDark = isSystemInDarkTheme()
    val currentBackground = MaterialTheme.colorScheme.background
    var appearanceOrigin by remember { mutableStateOf(Offset.Zero) }
    var appearanceSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    var orientation by remember { mutableStateOf(store.screenOrientation) }
    var language by remember { mutableStateOf(store.language) }
    var uiScale by remember { mutableStateOf(AppTheme.uiScale) }
    var fontScale by remember { mutableStateOf(AppTheme.fontScale) }
    var useExpressivePlayer by remember { mutableStateOf(store.useExpressivePlayer) }
    var playerStyle by remember { mutableStateOf(store.playerStyle) }
    var playerCoverAnimation by remember { mutableStateOf(store.playerCoverAnimation) }
    var playerBackdropBlur by remember { mutableStateOf(store.playerBackdropBlur) }
    var launchEnabled by remember { mutableStateOf(store.launchAnimationEnabled) }
    var launchAlpha by remember { mutableStateOf(store.launchBackgroundAlpha) }
    var launchDuration by remember { mutableStateOf(store.launchDurationMs) }
    var launchMediaUri by remember { mutableStateOf(store.launchMediaUri) }
    var themeBackgroundUri by remember { mutableStateOf(store.themeBackgroundUri) }
    var liquidGlassNav by remember { mutableStateOf(store.liquidGlassBottomBar) }
    var appIcon by remember { mutableStateOf(AppIconPreset.fromId(store.appIcon)) }
    var appIconUseCustom by remember { mutableStateOf(store.appIconUseCustom) }
    var showIconPicker by remember { mutableStateOf(false) }
    val customIconPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val saved = withContext(Dispatchers.IO) { CustomAppIcon.saveFromUri(context, uri) }
            if (!saved) {
                Toast.makeText(context, R.string.app_icon_custom_failed, Toast.LENGTH_SHORT).show()
                return@launch
            }
            val shortcutBitmap = withContext(Dispatchers.IO) { CustomAppIcon.shortcutBitmap(context) }
            val pinned = shortcutBitmap?.let { CustomAppIcon.requestPinOrUpdate(context, it) } ?: false
            appIconUseCustom = true
            store.appIconUseCustom = true
            showIconPicker = false
            Toast.makeText(
                context,
                if (pinned) R.string.app_icon_custom_applied else R.string.app_icon_custom_pin_failed,
                Toast.LENGTH_LONG,
            ).show()
        }
    }
    val launchMediaPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        val mime = context.contentResolver.getType(uri).orEmpty()
        val lower = uri.toString().lowercase()
        val isVideo = mime.startsWith("video") ||
            listOf(".mp4", ".webm", ".mkv", ".mov", ".3gp").any { lower.endsWith(it) }
        store.launchMediaUri = uri.toString()
        store.launchMediaType = if (isVideo) "video" else "image"
        launchMediaUri = uri.toString()
    }

    val themeBackgroundPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        store.themeBackgroundUri = uri.toString()
        themeBackgroundUri = uri.toString()
    }

    SegmentedGroup(title = stringResource(R.string.set_appearance_title)) {
        item(key = "uiStyle") {
            SettingBlockItem(title = stringResource(R.string.set_ui_style)) {
                ChoiceStrip(
                    labels = listOf("Material", "Miuix"),
                    selectedIndex = if (AppTheme.miuix) 1 else 0,
                    onSelect = { AppTheme.applyMiuix(it == 1) },
                )
            }
        }
        item(key = "appearance") {
            SettingBlockItem(
                description = stringResource(R.string.set_appearance_desc),
            ) {
                ChoiceStrip(
                    labels = appearances.map { stringResource(it.label) },
                    selectedIndex = appearances.indexOfFirst { it.id == AppTheme.mode },
                    onSelect = { index ->
                        val target = appearances[index].id
                        val nextDark = when (target) {
                            AppTheme.LIGHT -> false
                            AppTheme.DARK -> true
                            else -> systemDark
                        }
                        // 先截下旧画面再切换，新主题在旧快照的圆形范围里显现
                        // 以被点中的那个选项中心作为圆形揭示的原点
                        val itemWidth = appearanceSize.width.toFloat() / appearances.size.coerceAtLeast(1)
                        val origin = Offset(
                            appearanceOrigin.x + itemWidth * (index + 0.5f),
                            appearanceOrigin.y + appearanceSize.height / 2f,
                        )
                        requestThemeModeChange(
                            scope = scope,
                            activity = context.findHostActivity(),
                            rootView = rootView.rootView,
                            originWindow = origin,
                            startRadiusPx = appearanceSize.height / 2f,
                            targetMode = target,
                            nextDark = nextDark,
                            currentDark = currentDark,
                            fallbackColor = currentBackground,
                        )
                    },
                    modifier = Modifier.onGloballyPositioned { coordinates ->
                        appearanceOrigin = coordinates.positionInWindow()
                        appearanceSize = coordinates.size
                    },
                )
            }
        }
        item(key = "language") {
            SettingBlockItem(
                title = stringResource(R.string.settings_language_title),
                description = stringResource(R.string.settings_language_desc),
            ) {
                ChoiceStrip(
                    labels = languageOptions.map {
                        if (it.id == AppLocale.SYSTEM) stringResource(R.string.lang_follow_system) else it.label
                    },
                    selectedIndex = languageOptions.indexOfFirst { it.id == language },
                    onSelect = {
                        val id = languageOptions[it].id
                        language = id
                        store.language = id
                        AppLocale.setLanguage(id)
                        activity?.recreate()
                    },
                )
            }
        }
        item(key = "orientation") {
            SettingBlockItem(
                title = stringResource(R.string.set_orientation_title),
                description = stringResource(R.string.set_orientation_desc),
            ) {
                ChoiceStrip(
                    labels = orientationOptions.map { stringResource(it.label) },
                    selectedIndex = orientationOptions.indexOfFirst { it.id == orientation },
                    onSelect = {
                        orientation = orientationOptions[it].id
                        store.screenOrientation = orientation
                        activity?.let { screen -> applyScreenOrientation(screen, orientation) }
                    },
                )
                Text(
                    stringResource(R.string.set_orientation_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item(key = "uiSize") {
            SettingBlockItem(
                title = stringResource(R.string.set_ui_size),
                description = stringResource(R.string.set_ui_size_desc),
            ) {
                StyleSlider(
                    label = stringResource(R.string.set_ui_size),
                    valueLabel = scalePercent(uiScale),
                    value = uiScale,
                    range = SessionStore.UI_SCALE_MIN..SessionStore.UI_SCALE_MAX,
                ) {
                    uiScale = it
                    AppTheme.applyUiScale(it)
                }
            }
        }
        item(key = "fontSize") {
            SettingBlockItem(
                title = stringResource(R.string.set_font_size),
                description = stringResource(R.string.set_font_size_desc),
            ) {
                StyleSlider(
                    label = stringResource(R.string.set_font_size),
                    valueLabel = scalePercent(fontScale),
                    value = fontScale,
                    range = SessionStore.FONT_SCALE_MIN..SessionStore.FONT_SCALE_MAX,
                ) {
                    fontScale = it
                    AppTheme.applyFontScale(it)
                }
                TextButton(
                    onClick = {
                        uiScale = 1f
                        fontScale = 1f
                        AppTheme.applyUiScale(1f)
                        AppTheme.applyFontScale(1f)
                    },
                    modifier = Modifier.align(Alignment.End),
                ) { Text(stringResource(R.string.set_restore_default_size)) }
            }
        }
    }

    if (!AppTheme.miuix) SegmentedGroup(title = stringResource(R.string.set_nav_style_title)) {
        item(key = "liquidGlassNav") {
            SwitchRow(
                title = R.string.set_liquid_glass_nav_title,
                desc = R.string.set_liquid_glass_nav_desc,
                checked = liquidGlassNav,
                textColor = textColor,
                icon = Icons.Rounded.Layers,
            ) {
                liquidGlassNav = it
                store.liquidGlassBottomBar = it
            }
        }
    }

    SegmentedGroup(title = stringResource(R.string.set_theme_background_title)) {
        item(key = "themeBg") {
            SettingBlockItem(
                description = stringResource(R.string.set_theme_background_desc),
            ) {
                Text(
                    stringResource(R.string.set_theme_background_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(onClick = { themeBackgroundPicker.launch(arrayOf("image/*")) }) {
                        Text(stringResource(R.string.set_theme_background_pick))
                    }
                    if (themeBackgroundUri.isNotBlank()) {
                        TextButton(onClick = {
                            store.themeBackgroundUri = ""
                            themeBackgroundUri = ""
                        }) {
                            Text(stringResource(R.string.set_theme_background_remove))
                        }
                    }
                }
            }
        }
    }

    SegmentedGroup(title = stringResource(R.string.set_player_style_title)) {
        item(key = "playerVersion") {
            SettingBlockItem(
                title = stringResource(R.string.set_player_version),
                description = stringResource(R.string.set_player_version_desc),
            ) {
                ChoiceStrip(
                    labels = listOf(stringResource(R.string.set_player_legacy), stringResource(R.string.set_player_expressive)),
                    selectedIndex = if (useExpressivePlayer) 1 else 0,
                    onSelect = {
                        useExpressivePlayer = it == 1
                        store.useExpressivePlayer = useExpressivePlayer
                    },
                )
            }
        }
        item(key = "playerStyle") {
            SettingBlockItem(description = stringResource(R.string.set_player_style_desc)) {
                ChoiceStrip(
                    labels = playerStyleOptions.map { stringResource(it.label) },
                    selectedIndex = playerStyleOptions.indexOfFirst { it.id == playerStyle },
                    onSelect = {
                        playerStyle = playerStyleOptions[it].id
                        store.playerStyle = playerStyle
                    },
                )
            }
        }
        item(key = "coverAnim") {
            SwitchRow(
                title = R.string.set_player_cover_animation,
                desc = R.string.set_player_cover_animation_desc,
                checked = playerCoverAnimation,
                textColor = textColor,
                icon = Icons.Outlined.PlayCircle,
                onCheckedChange = {
                    playerCoverAnimation = it
                    store.playerCoverAnimation = it
                },
            )
        }
        item(key = "backdropBlur") {
            SwitchRow(
                title = R.string.set_player_backdrop_blur,
                desc = R.string.set_player_backdrop_blur_desc,
                checked = playerBackdropBlur,
                textColor = textColor,
                icon = Icons.Outlined.Palette,
                onCheckedChange = {
                    playerBackdropBlur = it
                    store.playerBackdropBlur = it
                },
            )
        }
    }

    SegmentedGroup(title = stringResource(R.string.set_launch_title)) {
        item(key = "launchEnable") {
            SwitchRow(
                title = R.string.set_launch_enable,
                desc = R.string.set_launch_enable_desc,
                checked = launchEnabled,
                textColor = textColor,
                icon = Icons.Outlined.PlayCircle,
                onCheckedChange = {
                    launchEnabled = it
                    store.launchAnimationEnabled = it
                },
            )
        }
        item(key = "launchAlpha") {
            SettingBlockItem(
                title = stringResource(R.string.set_launch_alpha),
                description = stringResource(R.string.set_launch_alpha_desc),
            ) {
                StyleSlider(
                    label = stringResource(R.string.set_launch_alpha),
                    valueLabel = "${(launchAlpha * 100).toInt()}%",
                    value = launchAlpha,
                    range = 0f..1f,
                ) {
                    launchAlpha = it
                    store.launchBackgroundAlpha = it
                }
            }
        }
        item(key = "launchDuration") {
            SettingBlockItem(title = stringResource(R.string.set_launch_duration)) {
                StyleSlider(
                    label = stringResource(R.string.set_launch_duration),
                    valueLabel = stringResource(R.string.set_launch_duration_value, launchDuration / 1000),
                    value = launchDuration.toFloat(),
                    range = SessionStore.LAUNCH_DURATION_MIN.toFloat()..SessionStore.LAUNCH_DURATION_MAX.toFloat(),
                ) {
                    launchDuration = it.roundToInt()
                    store.launchDurationMs = launchDuration
                }
                Text(
                    stringResource(R.string.set_launch_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item(key = "launchMedia") {
            SettingBlockItem(
                title = stringResource(R.string.set_launch_media_title),
                description = stringResource(R.string.set_launch_media_desc),
            ) {
                Text(
                    stringResource(R.string.set_launch_media_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(onClick = {
                        launchMediaPicker.launch(arrayOf("image/*", "video/*"))
                    }) {
                        Text(stringResource(R.string.set_launch_media_pick))
                    }
                    if (launchMediaUri.isNotBlank()) {
                        TextButton(onClick = {
                            store.launchMediaUri = ""
                            store.launchMediaType = "image"
                            launchMediaUri = ""
                        }) {
                            Text(stringResource(R.string.set_launch_media_remove))
                        }
                    }
                }
            }
        }
    }

    SegmentedGroup(title = stringResource(R.string.app_icon_title)) {
        item(key = "appIcon") {
            SettingNavWidget(
                title = stringResource(
                    if (appIconUseCustom) R.string.app_icon_custom else appIcon.labelRes,
                ),
                description = stringResource(R.string.app_icon_note),
                icon = Icons.Outlined.Apps,
                onClick = { showIconPicker = true },
            )
        }
    }
    if (showIconPicker) {
        AppIconPickerDialog(
            current = appIcon,
            customSelected = appIconUseCustom,
            onDismiss = { showIconPicker = false },
            onSelect = { preset ->
                scope.launch {
                    val applied = withContext(Dispatchers.IO) {
                        LauncherIconEntries.apply(context, preset)
                    }
                    if (applied) {
                        appIcon = preset
                        store.appIcon = preset.id
                        appIconUseCustom = false
                        store.appIconUseCustom = false
                        // 之前固定过自选快捷方式的话，把桌面快捷方式也换成当前内置图标。
                        val presetBitmap = withContext(Dispatchers.IO) {
                            val res = if (preset.launcherIconRes != 0) preset.launcherIconRes else R.mipmap.ic_launcher
                            context.getDrawable(res)?.let { drawableToBitmap(it, APP_ICON_SIZE) }
                        }
                        presetBitmap?.let { bitmap ->
                            CustomAppIcon.updatePinned(context, bitmap)
                        }
                        showIconPicker = false
                    } else {
                        android.widget.Toast.makeText(
                            context,
                            context.getString(R.string.app_icon_apply_failed),
                            android.widget.Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            },
            onPickCustom = {
                showIconPicker = false
                customIconPicker.launch("image/*")
            },
        )
    }
}

@Composable
private fun CleanupSection() {
    val store = AppGraph.store
    val textColor = MaterialTheme.colorScheme.onSurface
    var hideHome by remember { mutableStateOf(store.hideNavHome) }
    var hideAnime by remember { mutableStateOf(store.hideNavAnime) }
    var hideDynamic by remember { mutableStateOf(store.hideNavDynamic) }
    var hideLibrary by remember { mutableStateOf(store.hideNavLibrary) }
    var proxyPrompt by remember { mutableStateOf(store.proxyPromptEnabled) }

    SegmentedGroup(title = stringResource(R.string.set_nav_clean_title)) {
        item(key = "hideHome") {
            SwitchRow(
                title = R.string.set_nav_hide_home,
                desc = R.string.set_nav_hide_home_desc,
                checked = hideHome,
                textColor = textColor,
                icon = Icons.Rounded.Home,
            ) {
                hideHome = it
                store.hideNavHome = it
            }
        }
        item(key = "hideAnime") {
            SwitchRow(
                title = R.string.set_nav_hide_anime,
                desc = R.string.set_nav_hide_anime_desc,
                checked = hideAnime,
                textColor = textColor,
                icon = Icons.Filled.Tv,
            ) {
                hideAnime = it
                store.hideNavAnime = it
            }
        }
        item(key = "hideDynamic") {
            SwitchRow(
                title = R.string.set_nav_hide_dynamic,
                desc = R.string.set_nav_hide_dynamic_desc,
                checked = hideDynamic,
                textColor = textColor,
                icon = Icons.Rounded.DynamicFeed,
            ) {
                hideDynamic = it
                store.hideNavDynamic = it
            }
        }
        item(key = "hideLibrary") {
            SwitchRow(
                title = R.string.set_nav_hide_library,
                desc = R.string.set_nav_hide_library_desc,
                checked = hideLibrary,
                textColor = textColor,
                icon = Icons.Rounded.LibraryMusic,
            ) {
                hideLibrary = it
                store.hideNavLibrary = it
            }
        }
    }
    SegmentedGroup(title = stringResource(R.string.set_proxy_hint_group)) {
        item(key = "proxyPrompt") {
            SwitchRow(
                title = R.string.set_proxy_prompt_title,
                desc = R.string.set_proxy_prompt_desc,
                checked = proxyPrompt,
                textColor = textColor,
                icon = Icons.Outlined.NetworkCheck,
            ) {
                proxyPrompt = it
                store.proxyPromptEnabled = it
            }
        }
    }
}

@Composable
private fun QualitySection(nav: NavController) {
    val store = AppGraph.store
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val textColor = MaterialTheme.colorScheme.onSurface

    var tip by remember { mutableStateOf<String?>(null) }
    var quality by remember { mutableStateOf(store.playQuality) }
    var kugouQuality by remember { mutableStateOf(store.kugouQuality) }
    var biliQuality by remember { mutableStateOf(store.biliQuality) }
    var qqQuality by remember { mutableStateOf(store.qqQuality) }
    var kuwoQuality by remember { mutableStateOf(store.kuwoQuality) }
    var youtubeQuality by remember { mutableStateOf(store.youtubeQuality) }
    var effectNetease by remember { mutableStateOf(store.effectEnabled(Source.NETEASE)) }
    var effectKugou by remember { mutableStateOf(store.effectEnabled(Source.KUGOU)) }
    var effectBili by remember { mutableStateOf(store.effectEnabled(Source.BILIBILI)) }

    fun applyQualityTip(label: String, q: Quality) {
        tip = context.getString(R.string.set_quality_tip_switching, context.getString(q.label))
        scope.launch {
            runCatching { PlayerController.reapplyQuality() }
            tip = context.getString(R.string.set_quality_tip_done, label, context.getString(q.label))
        }
    }

    SegmentedGroup(title = stringResource(R.string.set_quality_playback_title)) {
        item(key = "neteaseQ") {
            QualityGroup(R.string.set_src_netease_music, neteaseQualities, quality) { q ->
                quality = q.id
                store.playQuality = q.id
                applyQualityTip(context.getString(R.string.set_src_netease), q)
            }
        }
        item(key = "kugouQ") {
            QualityGroup(R.string.set_src_kugou_music, kugouQualities, kugouQuality) { q ->
                kugouQuality = q.id
                store.kugouQuality = q.id
                applyQualityTip(context.getString(R.string.set_src_kugou), q)
            }
        }
        item(key = "qqQ") {
            QualityGroup(R.string.set_src_qq, qqQualities, qqQuality) { q ->
                qqQuality = q.id
                store.qqQuality = q.id
                applyQualityTip(context.getString(R.string.set_src_qq), q)
            }
        }
        item(key = "kuwoQ") {
            QualityGroup(R.string.set_src_kuwo, kuwoQualities, kuwoQuality) { q ->
                kuwoQuality = q.id
                store.kuwoQuality = q.id
                applyQualityTip(context.getString(R.string.set_src_kuwo), q)
            }
        }
        item(key = "biliQ") {
            QualityGroup(R.string.set_src_bilibili, biliQualities, biliQuality) { q ->
                biliQuality = q.id
                store.biliQuality = q.id
                applyQualityTip(context.getString(R.string.set_src_bilibili), q)
            }
        }
        item(key = "ytQ") {
            QualityGroup(R.string.set_src_youtube, youtubeQualities, youtubeQuality) { q ->
                youtubeQuality = q.id
                store.youtubeQuality = q.id
                applyQualityTip(context.getString(R.string.set_src_youtube), q)
            }
        }
        tip?.let { text ->
            item(key = "tip") {
                SettingBlockItem {
                    Text(
                        text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }

    SegmentedGroup(title = stringResource(R.string.set_effect_title)) {
        item(key = "effNetease") {
            SwitchRow(
                title = R.string.set_src_netease_music,
                desc = R.string.set_effect_netease_desc,
                checked = effectNetease,
                textColor = textColor,
                icon = Icons.Rounded.Equalizer,
                onCheckedChange = {
                    effectNetease = it
                    store.setEffect(Source.NETEASE, it)
                    PlayerController.refreshAudioEffect()
                },
            )
        }
        item(key = "effKugou") {
            SwitchRow(
                title = R.string.set_src_kugou_music,
                desc = R.string.set_effect_kugou_desc,
                checked = effectKugou,
                textColor = textColor,
                icon = Icons.Rounded.Equalizer,
                onCheckedChange = {
                    effectKugou = it
                    store.setEffect(Source.KUGOU, it)
                    PlayerController.refreshAudioEffect()
                },
            )
        }
        item(key = "effBili") {
            SwitchRow(
                title = R.string.set_src_bilibili,
                desc = R.string.set_effect_bilibili_desc,
                checked = effectBili,
                textColor = textColor,
                icon = Icons.Rounded.Equalizer,
                onCheckedChange = {
                    effectBili = it
                    store.setEffect(Source.BILIBILI, it)
                    PlayerController.refreshAudioEffect()
                },
            )
        }
    }

    SegmentedGroup {
        item(key = "openEffects") {
            SettingNavWidget(
                title = stringResource(R.string.set_audio_effects_open),
                icon = Icons.Rounded.Equalizer,
                onClick = { nav.navigate(Routes.AUDIO_EFFECTS) },
            )
        }
    }
}

@Composable
private fun PlaybackSection() {
    val store = AppGraph.store
    val scope = rememberCoroutineScope()
    val textColor = MaterialTheme.colorScheme.onSurface

    var autoPlayOnLaunch by remember { mutableStateOf(store.autoPlayOnLaunch) }
    var autoPlay by remember { mutableStateOf(store.autoPlayNext) }
    var autoSourceFallback by remember { mutableStateOf(store.autoSourceFallback) }
    var metadataFollow by remember { mutableStateOf(store.metadataFollow) }
    var lyricFind by remember { mutableStateOf(store.lyricFind) }
    var longWarn by remember { mutableStateOf(store.durationWarnEnabled) }
    var longMinutes by remember { mutableStateOf(store.durationWarnMinutes) }

    var showTimer by rememberSaveable { mutableStateOf(false) }
    if (showTimer) SleepTimerDialog(onDismiss = { showTimer = false })

    SegmentedGroup(title = stringResource(R.string.set_pb_behavior_title)) {
        item(key = "sleepTimer") {
            SettingNavWidget(
                title = stringResource(R.string.pl_sleep_timer),
                description = stringResource(R.string.sleep_description),
                icon = Icons.Rounded.Timer,
                onClick = { showTimer = true },
            )
        }
        item(key = "autoLaunch") {
            SwitchRow(
                title = R.string.set_auto_play_on_launch_title,
                desc = R.string.set_auto_play_on_launch_desc,
                checked = autoPlayOnLaunch,
                textColor = textColor,
                icon = Icons.Outlined.PlayCircle,
                onCheckedChange = {
                    autoPlayOnLaunch = it
                    store.autoPlayOnLaunch = it
                },
            )
        }
        item(key = "autoNext") {
            SwitchRow(
                title = R.string.set_auto_next_title,
                desc = R.string.set_auto_next_desc,
                checked = autoPlay,
                textColor = textColor,
                icon = Icons.Rounded.SkipNext,
                onCheckedChange = {
                    autoPlay = it
                    store.autoPlayNext = it
                },
            )
        }
        item(key = "autoFallback") {
            SwitchRow(
                title = R.string.set_auto_source_title,
                desc = R.string.set_auto_source_desc,
                checked = autoSourceFallback,
                textColor = textColor,
                icon = Icons.Rounded.SyncAlt,
                onCheckedChange = {
                    autoSourceFallback = it
                    store.autoSourceFallback = it
                },
            )
        }
        item(key = "follow") {
            SettingBlockItem(
                title = stringResource(R.string.set_follow_title),
                description = stringResource(R.string.set_follow_desc),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    followOptions.forEach { o ->
                        FilterChip(
                            selected = metadataFollow == o.id,
                            onClick = {
                                val next = o.id
                                val changed = metadataFollow != next
                                metadataFollow = next
                                store.metadataFollow = next
                                PlayerController.state.value.current?.let { current ->
                                    // 从单源切到自动：丢掉旧来源的结果，重新按自动循环挑
                                    if (changed && next == SessionStore.FOLLOW_AUTO) {
                                        store.clearFollowMeta(current.key)
                                    }
                                }
                                // 在播的封面 / 歌手立刻按新选择重算（没选就还原成源站信息）
                                PlayerController.refreshDisplayMetadata()
                                // 新选中的源还没缓存时，当场匹配一次；刷新后再套到展示层
                                PlayerController.state.value.current?.let { current ->
                                    scope.launch {
                                        runCatching { CrossSourceMatch.refreshFollow(current) }
                                        PlayerController.refreshDisplayMetadata()
                                    }
                                }
                            },
                            label = { Text(stringResource(o.label)) },
                        )
                    }
                }
                Text(
                    stringResource(R.string.set_follow_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item(key = "lyricFind") {
            SettingBlockItem(
                title = stringResource(R.string.set_lyric_find_title),
                description = stringResource(R.string.set_lyric_find_desc),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    lyricFindOptions.forEach { o ->
                        FilterChip(
                            selected = lyricFind == o.id,
                            onClick = {
                                lyricFind = o.id
                                store.lyricFind = o.id
                            },
                            label = { Text(stringResource(o.label)) },
                        )
                    }
                }
            }
        }
    }

    VideoControlSettings()

    // 长时长确认：超长音频（电台、直播回放、长视频）点开前先弹「确定播放 → 算题」
    SegmentedGroup(title = stringResource(R.string.set_pb_longwarn_title)) {
        item(key = "longWarn") {
            SwitchRow(
                title = R.string.set_pb_longwarn_switch,
                desc = R.string.set_pb_longwarn_switch_desc,
                checked = longWarn,
                textColor = textColor,
                icon = Icons.Rounded.Timer,
                onCheckedChange = {
                    longWarn = it
                    store.durationWarnEnabled = it
                },
            )
        }
        item(key = "longLimit") {
            SettingBlockItem(
                title = stringResource(R.string.set_pb_longwarn_limit),
                description = stringResource(R.string.set_pb_longwarn_limit_desc),
            ) {
                StyleSlider(
                    label = stringResource(R.string.set_pb_longwarn_limit),
                    valueLabel = minutesLabel(longMinutes),
                    value = longMinutes.toFloat(),
                    range = SessionStore.DURATION_WARN_MIN_MIN.toFloat()
                        ..SessionStore.DURATION_WARN_MIN_MAX.toFloat(),
                ) {
                    longMinutes = it.toInt()
                    store.durationWarnMinutes = longMinutes
                }
            }
        }
    }
}

@Composable
private fun LyricsSection() {
    val store = AppGraph.store
    val textColor = MaterialTheme.colorScheme.onSurface

    var style by remember { mutableStateOf(LyricStyle.load(store)) }
    var autoScroll by remember { mutableStateOf(store.lyricAutoScroll) }
    var showTranslation by remember { mutableStateOf(store.lyricShowTranslation) }
    var floatingEnabled by remember { mutableStateOf(store.floatingLyricEnabled) }
    var floatingSize by remember { mutableStateOf(store.floatingLyricSize) }
    var floatingColor by remember { mutableStateOf(store.floatingLyricColor) }
    var floatingHex by remember { mutableStateOf(store.floatingLyricColor) }
    var ccEnabled by remember { mutableStateOf(store.biliCcSubtitleEnabled) }
    var ccLanguage by remember { mutableStateOf(store.biliCcSubtitleLanguage) }
    var ccAiFallback by remember { mutableStateOf(store.biliCcSubtitleAiFallback) }

    SegmentedGroup(title = stringResource(R.string.set_lyric_style_title)) {
        item(key = "lyricFont") {
            SettingBlockItem {
                StyleSlider(
                    label = stringResource(R.string.set_lyric_font_size),
                    valueLabel = stringResource(R.string.set_percent, "${(style.fontSize * 100).toInt()}"),
                    value = style.fontSize,
                    range = SessionStore.LYRIC_FONT_MIN..SessionStore.LYRIC_FONT_MAX,
                ) {
                    style = style.copy(fontSize = it)
                    style.save(store)
                }
            }
        }
        item(key = "lyricAlign") {
            SettingBlockItem(title = stringResource(R.string.pl_lyric_alignment)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LyricAlignment.entries.forEach { alignment ->
                        FilterChip(
                            selected = style.alignment == alignment,
                            onClick = {
                                style = style.copy(alignment = alignment)
                                style.save(store)
                            },
                            label = {
                                Text(stringResource(alignmentLabelRes(alignment)))
                            },
                        )
                    }
                }
            }
        }
        item(key = "lyricWave") {
            SettingBlockItem {
                StyleSlider(
                    label = stringResource(R.string.set_lyric_wave),
                    valueLabel = stringResource(R.string.set_percent, "${(style.wave * 100).toInt()}"),
                    value = style.wave,
                    range = 0f..1f,
                ) {
                    style = style.copy(wave = it)
                    style.save(store)
                }
            }
        }
        item(key = "lyricGlow") {
            SettingBlockItem {
                StyleSlider(
                    label = stringResource(R.string.set_lyric_glow),
                    valueLabel = stringResource(R.string.set_percent, "${(style.glow * 100).toInt()}"),
                    value = style.glow,
                    range = 0f..1f,
                ) {
                    style = style.copy(glow = it)
                    style.save(store)
                }
            }
        }
        item(key = "lyricPreview") {
            SettingBlockItem {
                // 预览用高亮行渲染，和播放页是同一套实现
                LyricLineView(
                    line = LyricLine(0L, "Yesterday once more", "昨日重现"),
                    active = true,
                    style = style,
                    onClick = {},
                )
                TextButton(
                    onClick = {
                        style = LyricStyle()
                        style.save(store)
                    },
                    modifier = Modifier.align(Alignment.End),
                ) { Text(stringResource(R.string.set_restore_default)) }
            }
        }
    }

    SegmentedGroup(title = stringResource(R.string.set_lyric_behavior_title)) {
        item(key = "autoScroll") {
            SwitchRow(
                title = R.string.set_autoscroll_title,
                desc = R.string.set_autoscroll_desc,
                checked = autoScroll,
                textColor = textColor,
                icon = Icons.Outlined.Subtitles,
                onCheckedChange = {
                    autoScroll = it
                    store.lyricAutoScroll = it
                },
            )
        }
        item(key = "trans") {
            SwitchRow(
                title = R.string.set_lyric_translation_title,
                desc = R.string.set_lyric_translation_desc,
                checked = showTranslation,
                textColor = textColor,
                icon = Icons.Rounded.Translate,
                onCheckedChange = {
                    showTranslation = it
                    // 与上面的外观滑杆共用一份存储，改完连同预览一起刷新
                    style = style.copy(showTranslation = it)
                    style.save(store)
                },
            )
        }
    }

    SegmentedGroup(title = stringResource(R.string.set_lyric_animation_title)) {
        item(key = "animate") {
            SwitchRow(
                title = R.string.set_lyric_animate_title,
                desc = R.string.set_lyric_animate_desc,
                checked = style.animate,
                textColor = textColor,
                icon = Icons.Rounded.Animation,
                onCheckedChange = {
                    style = style.copy(animate = it)
                    style.save(store)
                },
            )
        }
        item(key = "nonActiveAlpha") {
            SettingBlockItem {
                StyleSlider(
                    label = stringResource(R.string.set_lyric_nonactive_alpha),
                    valueLabel = stringResource(R.string.set_percent, "${(style.nonActiveAlpha * 100).toInt()}"),
                    value = style.nonActiveAlpha,
                    range = 0.2f..1f,
                ) {
                    style = style.copy(nonActiveAlpha = it)
                    style.save(store)
                }
            }
        }
        item(key = "activeScale") {
            SettingBlockItem {
                StyleSlider(
                    label = stringResource(R.string.set_lyric_active_scale),
                    valueLabel = stringResource(R.string.set_percent, "${(style.activeScale * 100).toInt()}"),
                    value = style.activeScale,
                    range = 0.9f..1.4f,
                ) {
                    style = style.copy(activeScale = it)
                    style.save(store)
                }
            }
        }
    }

    SegmentedGroup(title = stringResource(R.string.set_floating_lyric_title)) {
        item(key = "floatEnabled") {
            SwitchRow(
                title = R.string.set_floating_lyric_enabled,
                desc = R.string.set_floating_lyric_enabled_desc,
                checked = floatingEnabled,
                textColor = textColor,
                icon = Icons.Rounded.PictureInPictureAlt,
                onCheckedChange = {
                    floatingEnabled = it
                    store.floatingLyricEnabled = it
                },
            )
        }
        item(key = "floatSize") {
            SettingBlockItem {
                StyleSlider(
                    label = stringResource(R.string.set_floating_lyric_size),
                    valueLabel = "%.0f".format(floatingSize),
                    value = floatingSize,
                    range = 12f..36f,
                ) {
                    floatingSize = it
                    store.floatingLyricSize = it
                }
            }
        }
        item(key = "floatColor") {
            SettingBlockItem(title = stringResource(R.string.set_floating_lyric_color)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("#FFFFFF", "#FFD54F", "#FF80AB", "#80D8FF", "#B388FF", "#FF5252", "#69F0AE").forEach { hex ->
                        FilterChip(
                            selected = floatingColor.equals(hex, ignoreCase = true),
                            onClick = {
                                floatingColor = hex
                                floatingHex = hex
                                store.floatingLyricColor = hex
                            },
                            label = {
                                Text(
                                    "●",
                                    color = Color(android.graphics.Color.parseColor(hex)),
                                )
                            },
                        )
                    }
                }
                OutlinedTextField(
                    value = floatingHex,
                    onValueChange = { floatingHex = it.take(7) },
                    label = stringResource(R.string.set_floating_lyric_custom_color),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(
                    onClick = {
                        if (Regex("#[0-9a-fA-F]{6}").matches(floatingHex)) {
                            floatingColor = floatingHex
                            store.floatingLyricColor = floatingHex
                        }
                    },
                    modifier = Modifier.align(Alignment.End),
                ) { Text(stringResource(R.string.set_floating_lyric_apply)) }
                Text(
                    stringResource(R.string.set_floating_lyric_position_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = {
                        store.floatingLyricX = 0.12f
                        store.floatingLyricY = 0.68f
                    },
                    modifier = Modifier.align(Alignment.End),
                ) { Text(stringResource(R.string.set_floating_lyric_reset_position)) }
            }
        }
    }

    // Bilibili CC 字幕（移植自 NeriPlayer）：视频字幕作为歌词的开关、默认轨道与 AI 后备
    SegmentedGroup(title = stringResource(R.string.bili_cc_group)) {
        item(key = "ccEnabled") {
            SwitchRow(
                title = R.string.bili_cc_enabled,
                desc = R.string.bili_cc_enabled_desc,
                checked = ccEnabled,
                textColor = textColor,
                icon = Icons.Outlined.ClosedCaption,
                onCheckedChange = {
                    ccEnabled = it
                    store.biliCcSubtitleEnabled = it
                },
            )
        }
        item(key = "ccLanguage") {
            SettingBlockItem(
                title = stringResource(R.string.bili_cc_language),
                description = stringResource(R.string.bili_cc_language_desc),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    top.aryun.cloudmusic.core.lyric.BILI_SUBTITLE_LANGUAGES.forEach { language ->
                        FilterChip(
                            selected = ccLanguage == language,
                            enabled = ccEnabled,
                            onClick = {
                                ccLanguage = language
                                store.biliCcSubtitleLanguage = language
                            },
                            label = { Text(biliCcLanguageLabel(language)) },
                        )
                    }
                }
            }
        }
        item(key = "ccAiFallback") {
            SwitchRow(
                title = R.string.bili_cc_ai_fallback,
                desc = R.string.bili_cc_ai_fallback_desc,
                checked = ccAiFallback,
                textColor = textColor,
                icon = Icons.Outlined.ClosedCaption,
                onCheckedChange = {
                    ccAiFallback = it
                    store.biliCcSubtitleAiFallback = it
                },
            )
        }
    }

    // 悬浮于外部歌词（系统悬浮窗）的全部设置，移植自 NeriPlayer
    ExternalFloatingLyricsSettings(store)
}

@Composable
private fun CacheSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val textColor = if (AppTheme.isDark()) Color.White else Color.Black

    var dataCache by remember { mutableStateOf("") }
    var audioCache by remember { mutableStateOf(0L) }
    var audioCount by remember { mutableStateOf(0) }
    var autoCache by remember { mutableStateOf(AppGraph.store.autoCacheAudio) }
    // 缓存文件夹与容量上限：改完要同步回界面，所以各自持一份 state
    var cacheDir by remember { mutableStateOf(AudioCache.dirUri()) }
    var limitBytes by remember { mutableStateOf(AppGraph.store.audioCacheLimitBytes) }
    var showLimitDialog by remember { mutableStateOf(false) }
    var exportingLogs by remember { mutableStateOf(false) }

    fun refresh() {
        // 先复核目录里实际有哪些文件再统计，被文件管理器删掉的才不会继续算进占用
        AudioCache.refresh()
        dataCache = formatSize(context.cacheDir?.let { dir ->
            runCatching { dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() } }.getOrDefault(0L)
        } ?: 0L)
        audioCache = AudioCache.totalBytes()
        audioCount = AudioCache.cachedCount()
    }

    LaunchedEffect(Unit) { refresh() }

    // SAF 目录选择器：返回 tree uri，授权后切过去，之后新缓存都写进这个文件夹
    val dirPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (AudioCache.setCacheDir(context, uri.toString())) {
            cacheDir = AudioCache.dirUri()
            Toast.makeText(context, R.string.set_cache_loc_done, Toast.LENGTH_SHORT).show()
            refresh()
        } else {
            Toast.makeText(context, R.string.set_cache_loc_fail, Toast.LENGTH_SHORT).show()
        }
    }

    if (showLimitDialog) {
        CacheLimitDialog(
            initialBytes = limitBytes,
            defaultLabel = formatSize(AudioCache.defaultMaxBytes()),
            onDismiss = { showLimitDialog = false },
            onConfirm = { bytes ->
                AppGraph.store.audioCacheLimitBytes = bytes
                limitBytes = bytes
                AudioCache.trimToLimit()
                showLimitDialog = false
                refresh()
            },
        )
    }

    // 自动缓存单独一组，下面是缓存目录与容量上限
    SegmentedGroup {
        item(key = "autoCache") {
            SwitchRow(
                title = R.string.set_cache_auto_title,
                desc = R.string.set_cache_auto_desc,
                checked = autoCache,
                textColor = textColor,
                icon = Icons.Rounded.MusicNote,
                onCheckedChange = {
                    autoCache = it
                    AppGraph.store.autoCacheAudio = it
                },
            )
        }
    }

    SegmentedGroup(title = stringResource(R.string.set_cache_loc_title)) {
        item(key = "cacheDir") {
            SettingBlockItem {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.set_cache_loc_current),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            if (cacheDir.isBlank()) {
                                stringResource(R.string.set_cache_loc_default)
                            } else {
                                cacheDirLabel(cacheDir)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        )
                    }
                    TextButton(onClick = { dirPicker.launch(null) }) {
                        Text(stringResource(R.string.set_cache_loc_choose))
                    }
                }
                if (cacheDir.isNotBlank()) {
                    TextButton(
                        onClick = {
                            AudioCache.setCacheDir(context, "")
                            cacheDir = ""
                            refresh()
                        },
                        modifier = Modifier.align(Alignment.End),
                    ) { Text(stringResource(R.string.set_cache_loc_reset)) }
                }
            }
        }
        item(key = "cacheLimit") {
            SettingNavWidget(
                title = stringResource(R.string.set_cache_limit_title),
                description = stringResource(
                    R.string.set_cache_limit_value,
                    if (limitBytes > 0) formatSize(limitBytes)
                    else stringResource(R.string.set_cache_limit_auto),
                    formatSize(AudioCache.defaultMaxBytes()),
                ),
                icon = Icons.Outlined.Storage,
                onClick = { showLimitDialog = true },
            )
        }
    }

    SegmentedGroup(title = stringResource(R.string.set_cache_usage_title)) {
        item(key = "imgCache") {
            SettingNavWidget(
                title = stringResource(R.string.set_cache_image_title),
                description = stringResource(R.string.set_cache_image_size, dataCache),
                icon = Icons.Outlined.Storage,
                onClick = {
                    runCatching {
                        context.cacheDir?.deleteRecursively()
                        refresh()
                    }
                },
                trailing = {
                    TextButton(onClick = {
                        runCatching {
                            context.cacheDir?.deleteRecursively()
                            refresh()
                        }
                    }) { Text(stringResource(R.string.set_cache_clear)) }
                },
            )
        }
        item(key = "audioCache") {
            SettingBaseWidget(
                title = stringResource(R.string.set_cache_audio_title),
                description = stringResource(
                    R.string.set_cache_audio_desc,
                    "$audioCount",
                    formatSize(audioCache),
                ),
                icon = Icons.Rounded.MusicNote,
            )
        }
    }

    SegmentedGroup(title = stringResource(R.string.log_title)) {
        item(key = "logs") {
            SettingBlockItem(description = stringResource(R.string.log_desc)) {
                FilledTonalButton(
                    onClick = {
                        if (exportingLogs) return@FilledTonalButton
                        exportingLogs = true
                        scope.launch {
                            runCatching { NPLogger.shareLogs(context) }
                                .onFailure {
                                    Toast.makeText(
                                        context,
                                        R.string.log_export_failed,
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            exportingLogs = false
                        }
                    },
                    enabled = !exportingLogs,
                ) {
                    if (exportingLogs) {
                        InlineLoader(
                            Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.log_exporting))
                    } else {
                        Text(stringResource(R.string.log_export))
                    }
                }
            }
        }
    }
}

/** tree uri 里能给人看的那段路径（`primary:Music/CloudMusic` → `Music/CloudMusic`）。 */
private fun cacheDirLabel(uri: String): String =
    Uri.parse(uri).lastPathSegment?.substringAfterLast(':')?.ifBlank { uri } ?: uri

/** 容量单位：由小到大，和输入框里手写 `500mb` 时认的后缀一一对应。 */
private val CACHE_UNITS = listOf(
    "KB" to (1L shl 10),
    "MB" to (1L shl 20),
    "GB" to (1L shl 30),
    "TB" to (1L shl 40),
)

/** 从已存的字节数反推该显示成哪一档单位（给弹窗回显用）。 */
private fun unitScaleOf(bytes: Long): Long =
    CACHE_UNITS.lastOrNull { bytes >= it.second && bytes % it.second == 0L }?.second
        ?: (1L shl 10)

private fun unitNameOf(bytes: Long): String =
    CACHE_UNITS.lastOrNull { bytes >= it.second && bytes % it.second == 0L }?.first
        ?: "KB"

/**
 * 自定义缓存上限弹窗：数字随便输，单位既能点 chip 选、也能连着数字一起写（如 `500mb`），
 * 默认停在 0KB —— 0 表示不自定义、沿用默认上限。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CacheLimitDialog(
    initialBytes: Long,
    defaultLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    val textColor = if (AppTheme.isDark()) Color.White else Color.Black
    var digits by remember {
        mutableStateOf(if (initialBytes > 0) "${initialBytes / unitScaleOf(initialBytes)}" else "0")
    }
    var unit by remember {
        mutableStateOf(if (initialBytes > 0) unitNameOf(initialBytes) else "KB")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.set_cache_limit_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.set_cache_limit_hint, defaultLabel),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = digits,
                    onValueChange = { raw ->
                        // 两种写法都收：只写数字（单位用下面的 chip 选），或连单位一起写
                        val text = raw.replace(" ", "").lowercase()
                        val suffix = CACHE_UNITS.firstOrNull { text.endsWith(it.first.lowercase()) }?.first
                        val number = if (suffix == null) text else text.dropLast(suffix.length)
                        digits = number.filter { it.isDigit() }.take(6)
                        if (suffix != null && text.length > number.length) unit = suffix
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    suffix = { Text(unit) },
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CACHE_UNITS.forEach { (name, _) ->
                        FilterChip(
                            selected = unit == name,
                            onClick = { unit = name },
                            label = { Text(name, color = textColor) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val scale = CACHE_UNITS.first { it.first == unit }.second
                    val count = digits.toLongOrNull() ?: 0L
                    // 溢出按「无穷大」处理，总好过算成负数让淘汰逻辑反着来
                    val bytes = runCatching { Math.multiplyExact(count, scale) }
                        .getOrDefault(Long.MAX_VALUE)
                    onConfirm(bytes.coerceAtLeast(0L))
                },
            ) { Text(stringResource(R.string.set_ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.set_cancel)) }
        },
    )
}

@Composable
private fun ListenTogetherSection(nav: NavController) {
    val ltSession by AppGraph.listenTogether.sessionState.collectAsStateWithLifecycle()

    SegmentedGroup {
        item(key = "ltRoom") {
            SettingNavWidget(
                title = stringResource(R.string.set_lt_room),
                description = if (!ltSession.roomId.isNullOrBlank()) {
                    stringResource(
                        R.string.set_lt_room_info,
                        ltSession.roomId.orEmpty(),
                        if (ltSession.role == "controller") {
                            stringResource(R.string.set_lt_role_host)
                        } else {
                            stringResource(R.string.set_lt_role_listener)
                        },
                    )
                } else {
                    stringResource(R.string.set_sec_listen_together_desc)
                },
                icon = Icons.Outlined.Cloud,
                onClick = { nav.navigate(Routes.LISTEN_TOGETHER) },
            )
        }
    }

    ListenTogetherSettingsPanel()
}

// ==================== Hook（Xposed 拓展） ====================

/** Hook 节：「系统设置」开关与入口参数一组，「Xposed 作用域推荐」一组。 */
@Composable
private fun HookSection() {
    val store = AppGraph.store
    val textColor = MaterialTheme.colorScheme.onSurface

    var settingsEntry by remember { mutableStateOf(store.hookSettingsEntry) }
    var sameGroup by remember { mutableStateOf(store.hookSettingsSameGroup) }
    var position by remember { mutableStateOf(store.hookSettingsPosition) }
    var iconStyle by remember { mutableStateOf(store.hookSettingsIconStyle) }

    SegmentedGroup(title = stringResource(R.string.set_hook_system_settings_title)) {
        item(key = "entry") {
            SwitchRow(
                title = R.string.set_hook_settings_entry,
                desc = R.string.set_hook_settings_entry_summary,
                checked = settingsEntry,
                textColor = textColor,
                icon = Icons.Outlined.Extension,
            ) {
                settingsEntry = it
                store.hookSettingsEntry = it
            }
        }
        if (settingsEntry) {
            item(key = "sameGroup") {
                SwitchRow(
                    title = R.string.set_hook_settings_entry_same_group,
                    desc = R.string.set_hook_settings_entry_same_group_summary,
                    checked = sameGroup,
                    textColor = textColor,
                    icon = Icons.Filled.Group,
                ) {
                    sameGroup = it
                    store.hookSettingsSameGroup = it
                }
            }
            item(key = "pos") {
                HookChipGroup(
                    title = R.string.set_hook_settings_entry_position,
                    options = listOf(
                        ChipOption(SessionStore.HOOK_POSITION_TOP, R.string.set_hook_position_top),
                        ChipOption(SessionStore.HOOK_POSITION_MIDDLE, R.string.set_hook_position_middle),
                        ChipOption(SessionStore.HOOK_POSITION_BOTTOM, R.string.set_hook_position_bottom),
                    ),
                    selected = position,
                    textColor = textColor,
                ) {
                    position = it
                    store.hookSettingsPosition = it
                }
            }
            item(key = "iconStyle") {
                HookChipGroup(
                    title = R.string.set_hook_icon_style,
                    options = listOf(
                        ChipOption(SessionStore.HOOK_ICON_DEFAULT, R.string.set_hook_icon_default),
                        ChipOption(SessionStore.HOOK_ICON_OUTLINE, R.string.set_hook_icon_outline),
                    ),
                    selected = iconStyle,
                    textColor = textColor,
                ) {
                    iconStyle = it
                    store.hookSettingsIconStyle = it
                }
            }
        }
    }

    SegmentedGroup(title = stringResource(R.string.set_hook_xposed_title)) {
        item(key = "scopeSettings") {
            HookAppRow(
                packageName = PKG_SETTINGS,
                fallbackTitle = R.string.set_hook_settings_app_name,
                fallbackIcon = Icons.Outlined.Extension,
                summary = stringResource(R.string.set_hook_recommended_app, PKG_SETTINGS),
                textColor = textColor,
            )
        }
    }
}

/** Hook 节里的单选 chip 组：标题 + 一排 FilterChip（id 落盘、资源 id 上屏）。 */
@Composable
private fun HookChipGroup(
    @StringRes title: Int,
    options: List<ChipOption<Int>>,
    selected: String,
    textColor: Color,
    onSelect: (String) -> Unit,
) {
    SettingBlockItem(title = stringResource(title)) {
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { o ->
                FilterChip(
                    selected = selected == o.id,
                    onClick = { if (selected != o.id) onSelect(o.id) },
                    label = { Text(stringResource(o.label)) },
                )
            }
        }
    }
}

/** Xposed 作用域应用行：装了就显示应用图标 + 应用名，没装就退回自带图标 + 应用名。 */
@Composable
private fun HookAppRow(
    packageName: String,
    @StringRes fallbackTitle: Int,
    fallbackIcon: ImageVector,
    summary: String,
    textColor: Color,
) {
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(initialValue = null, packageName) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                drawableToBitmap(context.packageManager.getApplicationIcon(packageName), APP_ICON_SIZE)
                    .asImageBitmap()
            }.getOrNull()
        }
    }
    val appLabel = remember(packageName) {
        runCatching {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
        }.getOrNull()
    }

    SettingBaseWidget(
        title = appLabel ?: stringResource(fallbackTitle),
        description = summary,
        leadingContent = {
            Box(
                modifier = Modifier.size(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                val bitmap = icon
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                } else {
                    Icon(
                        fallbackIcon,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
    )
}

/** Drawable → Bitmap，画应用图标用；统一裁成 [size] 见方。 */
private fun drawableToBitmap(drawable: Drawable, size: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, size, size)
    drawable.draw(canvas)
    return bitmap
}

/**
 * 自适应图标（mipmap-anydpi-v26 的 <adaptive-icon>）不能直接交给
 * `painterResource`，否则 XML 解析会抛异常导致设置页闪退。
 * 这里先用系统 Drawable 解析，再画成 Bitmap 交给 Compose。
 */
@Composable
private fun rememberAppIconBitmap(resId: Int, size: Int = APP_ICON_SIZE): ImageBitmap? {
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(initialValue = null, resId, size) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.getDrawable(resId)?.let { drawableToBitmap(it, size).asImageBitmap() }
            }.getOrNull()
        }
    }
    return icon
}

/** Hook 节里 Xposed 作用域的推荐应用包名：系统设置。 */
private const val PKG_SETTINGS = "com.android.settings"

/** 应用图标的统一分辨率。 */
private const val APP_ICON_SIZE = 144

@Composable
private fun AboutSection(nav: NavController) {
    val context = LocalContext.current
    val textColor = MaterialTheme.colorScheme.onSurface
    val scope = rememberCoroutineScope()
    val latestUpdate by UpdateChecker.available.collectAsStateWithLifecycle()

    // 版本更新内容改为手动打开，进入「关于」不再自动弹出。
    var showChangelog by remember { mutableStateOf(false) }
    val aboutIcon = AppIconPreset.fromId(AppGraph.store.appIcon)
    val aboutUseCustom = AppGraph.store.appIconUseCustom
    val aboutIconRes = if (aboutIcon.launcherIconRes != 0) aboutIcon.launcherIconRes else R.mipmap.ic_launcher
    val aboutPresetBitmap = rememberAppIconBitmap(aboutIconRes)
    val aboutCustomBitmap by produceState<ImageBitmap?>(initialValue = null, aboutUseCustom) {
        value = withContext(Dispatchers.IO) {
            runCatching { CustomAppIcon.loadVisibleBitmap(context)?.asImageBitmap() }.getOrNull()
        }
    }
    val aboutIconBitmap = if (aboutUseCustom) aboutCustomBitmap ?: aboutPresetBitmap else aboutPresetBitmap
    var updateReminder by remember { mutableStateOf(AppGraph.store.updateReminderEnabled) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var manualRelease by remember { mutableStateOf<UpdateRelease?>(null) }
    if (showChangelog) ChangelogDialog(onDismiss = { showChangelog = false })
    manualRelease?.let { release ->
        UpdateDialog(
            release = release,
            onDismiss = { manualRelease = null },
            onNever = { manualRelease = null },
            isAuto = false,
        )
    }

    SegmentedGroup {
        item(key = "aboutHero") {
            SettingBlockItem(contentPadding = PaddingValues(20.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    val bitmap = aboutIconBitmap
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = stringResource(R.string.app_name),
                            modifier = Modifier.size(72.dp).clip(RoundedCornerShape(20.dp)),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            stringResource(R.string.set_about_sources),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (latestUpdate != null) {
        SegmentedGroup {
            item(key = "updateAvailable") {
                SettingNavWidget(
                    title = stringResource(R.string.home_update_available),
                    description = "v${latestUpdate?.version.orEmpty()}",
                    icon = Icons.Filled.NewReleases,
                    onClick = { manualRelease = latestUpdate },
                )
            }
        }
    }

    // 版本号末尾的 beta 之类标记单独排成斜体，正文部分保持常规字重
    val (versionBase, versionTag) = splitVersionTag(BuildConfig.VERSION_NAME)

    SegmentedGroup {
        item(key = "info") {
            SettingBlockItem {
                InfoRow(
                    R.string.set_about_app,
                    "${stringResource(R.string.app_name)} $versionBase",
                    textColor,
                    italicTail = versionTag,
                )
                InfoRow(R.string.set_about_package, BuildConfig.APPLICATION_ID, textColor)
                InfoRow(
                    R.string.set_about_sources_label,
                    stringResource(R.string.set_about_sources),
                    textColor,
                )
                InfoRow(R.string.set_about_stack, "Jetpack Compose · Material 3 · Media3", textColor)
                InfoRow(
                    R.string.set_about_license,
                    stringResource(R.string.set_about_license_value),
                    textColor,
                )
            }
        }
        item(key = "changelog") {
            SettingNavWidget(
                title = stringResource(R.string.set_changelog_title),
                icon = Icons.Rounded.Description,
                onClick = { showChangelog = true },
            )
        }
        item(key = "browseWelcome") {
            SettingNavWidget(
                title = stringResource(R.string.set_about_view_welcome),
                description = stringResource(R.string.set_about_view_welcome_desc),
                icon = Icons.Filled.AutoAwesome,
                iconPlaceholder = true,
                onClick = { nav.navigate(Routes.WELCOME_PREVIEW) },
            )
        }
        item(key = "browseAgreement") {
            SettingNavWidget(
                title = stringResource(R.string.set_about_view_agreement),
                description = stringResource(R.string.set_about_view_agreement_desc),
                icon = Icons.Rounded.Description,
                iconPlaceholder = true,
                onClick = { nav.navigate(Routes.AGREEMENT) },
            )
        }
    }

    SegmentedGroup {
        item(key = "reminder") {
            SwitchRow(
                title = R.string.set_update_reminder,
                desc = R.string.set_update_reminder_desc,
                checked = updateReminder,
                textColor = textColor,
                icon = Icons.Rounded.Notifications,
                onCheckedChange = {
                    updateReminder = it
                    AppGraph.store.updateReminderEnabled = it
                },
            )
        }
        item(key = "manualCheck") {
            SettingNavWidget(
                title = stringResource(R.string.update_manual_check),
                icon = Icons.Rounded.Refresh,
                onClick = {
                    if (checkingUpdate) return@SettingNavWidget
                    checkingUpdate = true
                    scope.launch {
                        when (val outcome = runCatching {
                            UpdateChecker.check(manual = true)
                        }.getOrNull()) {
                            is UpdateCheckOutcome.Available -> manualRelease = outcome.release
                            UpdateCheckOutcome.UpToDate -> Toast.makeText(
                                context,
                                R.string.update_up_to_date,
                                Toast.LENGTH_SHORT,
                            ).show()
                            else -> Toast.makeText(
                                context,
                                R.string.update_check_failed,
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                        checkingUpdate = false
                    }
                },
                trailing = {
                    if (checkingUpdate) {
                        InlineLoader(Modifier.size(20.dp))
                    } else {
                        Icon(
                            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                        )
                    }
                },
            )
        }
    }

    SegmentedGroup {
        item(key = "linkSite") {
            LinkCard(
                icon = Icons.Outlined.Language,
                title = stringResource(R.string.set_about_site),
                desc = "aryun.top",
                url = SITE_URL,
                context = context,
            )
        }
        item(key = "linkGithub") {
            LinkCard(
                icon = Icons.Outlined.Code,
                title = "Frestoy5",
                desc = "github.com/frestoy5",
                url = GITHUB_URL,
                context = context,
            )
        }
        item(key = "linkVideo") {
            LinkCard(
                icon = Icons.Outlined.PlayCircle,
                title = "UP主:幻月花之音",
                desc = "b23.tv/YU6ge0n",
                url = VIDEO_URL,
                context = context,
            )
        }
        item(key = "linkQq") {
            LinkCard(
                icon = Icons.Filled.Group,
                title = stringResource(R.string.set_about_qq_group),
                desc = "qm.qq.com/q/RBeQ7bQ1Co",
                url = "https://qm.qq.com/q/RBeQ7bQ1Co",
                context = context,
            )
        }
        item(key = "linkMemz2345") {
            LinkCard(
                icon = Icons.Outlined.Code,
                title = "memz2345",
                desc = "github.com/memz2345",
                url = MEMZ2345_GITHUB_URL,
                context = context,
            )
        }
    }
}

/** 版本号末尾的渠道标记（beta 之类）：`2.1.01022beta` → (`2.1.01022`, `beta`)。 */
private fun splitVersionTag(version: String): Pair<String, String?> {
    val at = version.indexOfFirst { it.isLetter() }
    return if (at > 0) version.substring(0, at) to version.substring(at) else version to null
}

/** 版本更新内容弹窗：由「本版本更新了什么」手动打开。 */
@Composable
private fun ChangelogDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.set_changelog_title)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.set_changelog_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.set_changelog_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.set_changelog_ok)) }
        },
    )
}

/** 关于页外链卡片的目标地址：官方站点 / GitHub 主页 / B 站视频。 */
internal const val SITE_URL = "https://aryun.top/"
internal const val GITHUB_URL = "https://github.com/frestoy5/"
internal const val MEMZ2345_GITHUB_URL = "https://github.com/memz2345"
private const val VIDEO_URL = "https://b23.tv/YU6ge0n"

/** 外链行：图标 + 标题 + 说明 + 右箭头，点击在浏览器里打开 [url]。 */
@Composable
private fun LinkCard(
    icon: ImageVector,
    title: String,
    desc: String,
    url: String,
    context: Context,
) {
    SettingNavWidget(
        title = title,
        description = desc,
        icon = icon,
        iconPlaceholder = true,
        onClick = { openInBrowser(context, url) },
    )
}

// ==================== 通用小部件 ====================

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun SwitchRow(
    @StringRes title: Int,
    @StringRes desc: Int,
    checked: Boolean,
    textColor: Color,
    icon: ImageVector? = null,
    iconPlaceholder: Boolean = icon != null,
    onCheckedChange: (Boolean) -> Unit,
) {
    SettingSwitchWidget(
        title = stringResource(title),
        description = if (desc != 0) stringResource(desc).takeIf { it.isNotBlank() } else null,
        checked = checked,
        onCheckedChange = onCheckedChange,
        icon = icon,
        iconPlaceholder = iconPlaceholder,
    )
}

/** 某个数据源的音质选项段（放在 SegmentedGroup.item 里的一段 SettingBlockItem）。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QualityGroup(
    @StringRes title: Int,
    options: List<Quality>,
    selected: String,
    onSelect: (Quality) -> Unit,
) {
    SettingBlockItem(title = stringResource(title)) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { q ->
                FilterChip(
                    selected = selected == q.id,
                    onClick = { if (selected != q.id) onSelect(q) },
                    label = { Text(stringResource(q.label)) },
                )
            }
        }
    }
}

/** 倍数 → 百分比标签，如 1f → "100%"。 */
@Composable
private fun scalePercent(scale: Float): String =
    stringResource(R.string.set_percent, "${(scale * 100).toInt()}")

private fun formatSize(bytes: Long): String = when {
    bytes >= 1L shl 30 -> "%.2f GB".format(bytes / (1L shl 30).toDouble())
    bytes >= 1L shl 20 -> "%.1f MB".format(bytes / (1L shl 20).toDouble())
    bytes >= 1L shl 10 -> "%.1f KB".format(bytes / (1L shl 10).toDouble())
    else -> "$bytes B"
}

@Composable
private fun InfoRow(
    @StringRes k: Int,
    v: String,
    color: Color,
    italicTail: String? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
    ) {
        Text(
            stringResource(k),
            Modifier.width(88.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            buildAnnotatedString {
                append(v)
                if (!italicTail.isNullOrEmpty()) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(italicTail) }
                }
            },
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = color,
        )
    }
}

@Composable
private fun AppIconPickerDialog(
    current: AppIconPreset,
    customSelected: Boolean,
    onDismiss: () -> Unit,
    onSelect: (AppIconPreset) -> Unit,
    onPickCustom: () -> Unit,
) {
    val context = LocalContext.current
    val bitmaps by produceState<Map<AppIconPreset, ImageBitmap>>(initialValue = emptyMap()) {
        value = withContext(Dispatchers.IO) {
            AppIconPreset.entries.mapNotNull { preset ->
                val res = if (preset.launcherIconRes != 0) preset.launcherIconRes else R.mipmap.ic_launcher
                runCatching {
                    context.getDrawable(res)?.let { preset to drawableToBitmap(it, APP_ICON_SIZE).asImageBitmap() }
                }.getOrNull()
            }.toMap()
        }
    }
    val customBitmap by produceState<ImageBitmap?>(initialValue = null, customSelected) {
        value = withContext(Dispatchers.IO) {
            runCatching { CustomAppIcon.loadVisibleBitmap(context)?.asImageBitmap() }.getOrNull()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.app_icon_change)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPickCustom() }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val custom = customBitmap
                    if (custom != null) {
                        Image(
                            bitmap = custom,
                            contentDescription = stringResource(R.string.app_icon_custom),
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Outlined.AddPhotoAlternate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(stringResource(R.string.app_icon_custom), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(R.string.app_icon_custom_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (customSelected) {
                        Text("✓", color = MaterialTheme.colorScheme.primary)
                    }
                }
                AppIconPreset.entries.forEach { preset ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(preset) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val bitmap = bitmaps[preset]
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = stringResource(preset.labelRes),
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(stringResource(preset.labelRes), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(preset.descriptionRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!customSelected && preset == current) {
                            Text("✓", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                Text(
                    stringResource(R.string.app_icon_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    stringResource(R.string.app_icon_custom_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.lt_cancel)) }
        },
    )
}
