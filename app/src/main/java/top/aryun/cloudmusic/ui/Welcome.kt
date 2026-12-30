package top.aryun.cloudmusic.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.aryun.cloudmusic.BuildConfig
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.appicon.AppIconPreset
import top.aryun.cloudmusic.core.appicon.CustomAppIcon
import top.aryun.cloudmusic.core.appicon.LauncherIconEntries
import top.aryun.cloudmusic.ui.components.ChoiceStrip
import top.aryun.cloudmusic.ui.components.WaveProgress
import top.aryun.cloudmusic.ui.screen.AgreementCountdownButton
import top.aryun.cloudmusic.ui.screen.AgreementDocument
import top.aryun.cloudmusic.ui.screen.StyleSlider
import top.aryun.cloudmusic.ui.screen.findActivity
import top.aryun.cloudmusic.ui.theme.AppTheme
import top.aryun.cloudmusic.ui.widgets.Button
import top.aryun.cloudmusic.ui.widgets.OutlinedButton
import top.aryun.cloudmusic.ui.widgets.TextButton
import top.aryun.cloudmusic.ui.widgets.AlertDialog
import top.aryun.cloudmusic.util.AppLocale
import top.aryun.cloudmusic.util.applyScreenOrientation
import kotlin.math.roundToInt

private const val WELCOME_STEPS = 6
private const val STEP_INTRO = 0
private const val STEP_LANGUAGE = 1
private const val STEP_SCREEN = 2
private const val STEP_ICON = 3
private const val STEP_AGREEMENT = 4
private const val STEP_START = 5
private const val APP_ICON_SIZE = 144

/**
 * 首次启动的完整欢迎流程：
 * 欢迎使用 → 设置语言 → 调整手机 / 平板屏幕 → 更换软件图标 → 使用协议 → 开始使用。
 *
 * `preview = true` 时用于设置 → 关于里的浏览，不会改写首次引导状态。
 * 协议步骤的「同意」按钮倒计时 10 秒，期间不可点击。
 */
@Composable
fun WelcomeScreen(
    onDone: () -> Unit,
    preview: Boolean = false,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val store = AppGraph.store
    var step by rememberSaveable { mutableIntStateOf(STEP_INTRO) }
    var agreed by rememberSaveable { mutableStateOf(store.agreementAccepted) }
    var showReject by remember { mutableStateOf(false) }

    BackHandler(enabled = step > 0 || preview) {
        when {
            step > 0 -> step -= 1
            preview -> onDone()
        }
    }

    fun finishWelcome() {
        if (!preview && !agreed) {
            step = STEP_AGREEMENT
            return
        }
        if (!preview) store.agreementAccepted = true
        onDone()
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            WelcomeHeader(
                step = step,
                preview = preview,
                onBack = { if (step > 0) step -= 1 },
                onClose = onDone,
                onSkip = { step = STEP_AGREEMENT },
            )
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                    },
                    label = "welcomeStep",
                ) { current ->
                    when (current) {
                        STEP_INTRO -> WelcomeIntroStep()
                        STEP_LANGUAGE -> WelcomeLanguageStep(activity)
                        STEP_SCREEN -> WelcomeScreenStep(activity)
                        STEP_ICON -> WelcomeIconStep()
                        STEP_AGREEMENT -> WelcomeAgreementStep(
                            preview = preview,
                            onAgree = {
                                agreed = true
                                if (!preview) store.agreementAccepted = true
                                step = STEP_START
                            },
                            onDisagree = { showReject = true },
                        )
                        else -> WelcomeStartStep(preview = preview)
                    }
                }
            }
            if (step != STEP_AGREEMENT) {
                Button(
                    onClick = {
                        if (step == STEP_START) finishWelcome() else step += 1
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp, vertical = 14.dp),
                ) {
                    Text(
                        stringResource(
                            if (step == STEP_START) R.string.welcome_start else R.string.welcome_next,
                        ),
                    )
                }
            }
        }
    }

    if (showReject) {
        val message = if (preview) {
            stringResource(R.string.welcome_preview_exit_text)
        } else {
            stringResource(R.string.agreement_reject_text)
        }
        val confirmText = if (preview) {
            stringResource(R.string.welcome_preview_exit)
        } else {
            stringResource(R.string.agreement_exit)
        }
        AlertDialog(
            onDismissRequest = { showReject = false },
            title = {
                Text(
                    stringResource(
                        if (preview) R.string.welcome_preview_exit_title else R.string.agreement_reject_title,
                    ),
                )
            },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = {
                    showReject = false
                    if (preview) onDone() else activity?.finish()
                }) { Text(confirmText) }
            },
            dismissButton = {
                TextButton(onClick = { showReject = false }) {
                    Text(stringResource(R.string.agreement_back))
                }
            },
        )
    }
}

@Composable
private fun WelcomeHeader(
    step: Int,
    preview: Boolean,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onSkip: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (step > 0) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.welcome_prev),
                    )
                }
            } else {
                Image(
                    painter = painterResource(R.drawable.welcome_icon),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(32.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    BuildConfig.VERSION_NAME,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (preview) {
                TextButton(onClick = onClose) {
                    Text(stringResource(R.string.welcome_close))
                }
            } else if (step < STEP_AGREEMENT) {
                TextButton(onClick = onSkip) {
                    Text(stringResource(R.string.welcome_skip))
                }
            }
        }
        if (preview) {
            Text(
                stringResource(R.string.welcome_preview_badge),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WaveProgress(
                progress = { (step + 1).toFloat() / WELCOME_STEPS },
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                "${step + 1} / $WELCOME_STEPS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WelcomeIntroStep() {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.welcome_icon),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(160.dp),
        )
        Spacer(Modifier.height(22.dp))
        WelcomeTitle(stringResource(R.string.welcome_page1_title))
        WelcomeBody(stringResource(R.string.welcome_page1_desc))
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(R.string.welcome_page2_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun WelcomeLanguageStep(activity: android.app.Activity?) {
    val store = AppGraph.store
    var language by remember { mutableStateOf(store.language) }
    val labels = listOf(
        stringResource(R.string.lang_follow_system),
        "中文",
        "日本語",
        "English",
    )
    val ids = listOf(AppLocale.SYSTEM, AppLocale.ZH, AppLocale.JA, AppLocale.EN)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        WelcomeTitle(stringResource(R.string.welcome_step_language_title))
        WelcomeBody(stringResource(R.string.welcome_step_language_desc))
        Spacer(Modifier.height(24.dp))
        ChoiceStrip(
            labels = labels,
            selectedIndex = ids.indexOf(language).coerceAtLeast(0),
            onSelect = { index ->
                val id = ids[index]
                language = id
                store.language = id
                AppLocale.setLanguage(id)
                activity?.recreate()
            },
        )
    }
}

@Composable
private fun WelcomeScreenStep(activity: android.app.Activity?) {
    val store = AppGraph.store
    var orientation by remember { mutableStateOf(store.screenOrientation) }
    var uiScale by remember { mutableStateOf(AppTheme.uiScale) }
    var fontScale by remember { mutableStateOf(AppTheme.fontScale) }
    val config = LocalConfiguration.current
    val wide = config.screenWidthDp >= 600

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 8.dp),
    ) {
        Text(
            stringResource(R.string.welcome_step_screen_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.welcome_step_screen_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(
                if (wide) R.string.welcome_screen_tablet else R.string.welcome_screen_phone,
            ),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(18.dp))
        Text(
            stringResource(R.string.set_orientation_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(8.dp))
        ChoiceStrip(
            labels = listOf(
                stringResource(R.string.set_auto),
                stringResource(R.string.set_orientation_portrait),
                stringResource(R.string.set_orientation_landscape),
            ),
            selectedIndex = listOf("auto", "portrait", "landscape").indexOf(orientation).coerceAtLeast(0),
            onSelect = { index ->
                orientation = listOf("auto", "portrait", "landscape")[index]
                store.screenOrientation = orientation
                activity?.let { applyScreenOrientation(it, orientation) }
            },
        )
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.set_orientation_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(22.dp))
        Text(
            stringResource(R.string.welcome_step_screen_size_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        StyleSlider(
            label = stringResource(R.string.set_ui_size),
            valueLabel = percentLabel(uiScale),
            value = uiScale,
            range = top.aryun.cloudmusic.core.data.SessionStore.UI_SCALE_MIN..
                top.aryun.cloudmusic.core.data.SessionStore.UI_SCALE_MAX,
        ) {
            uiScale = it
            AppTheme.applyUiScale(it)
        }
        StyleSlider(
            label = stringResource(R.string.set_font_size),
            valueLabel = percentLabel(fontScale),
            value = fontScale,
            range = top.aryun.cloudmusic.core.data.SessionStore.FONT_SCALE_MIN..
                top.aryun.cloudmusic.core.data.SessionStore.FONT_SCALE_MAX,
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
        ) {
            Text(stringResource(R.string.set_restore_default_size))
        }
    }
}

@Composable
private fun WelcomeIconStep() {
    val context = LocalContext.current
    val store = AppGraph.store
    val scope = rememberCoroutineScope()
    var appIcon by remember { mutableStateOf(AppIconPreset.fromId(store.appIcon)) }
    var customSelected by remember { mutableStateOf(store.appIconUseCustom) }
    var customRevision by remember { mutableIntStateOf(0) }

    val bitmaps by produceState<Map<AppIconPreset, ImageBitmap>>(initialValue = emptyMap()) {
        value = withContext(Dispatchers.IO) {
            AppIconPreset.entries.filterNot { it.hiddenFromPicker }.mapNotNull { preset ->
                val res = if (preset.launcherIconRes != 0) preset.launcherIconRes else R.mipmap.ic_launcher
                runCatching {
                    context.getDrawable(res)?.let { preset to drawableToBitmap(it, APP_ICON_SIZE).asImageBitmap() }
                }.getOrNull()
            }.toMap()
        }
    }
    val customBitmap by produceState<ImageBitmap?>(initialValue = null, customSelected, customRevision) {
        value = withContext(Dispatchers.IO) {
            runCatching { CustomAppIcon.loadVisibleBitmap(context)?.asImageBitmap() }.getOrNull()
        }
    }

    val customPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val saved = withContext(Dispatchers.IO) { CustomAppIcon.saveFromUri(context, uri) }
            if (!saved) {
                Toast.makeText(context, R.string.app_icon_custom_failed, Toast.LENGTH_SHORT).show()
                return@launch
            }
            val shortcutBitmap = withContext(Dispatchers.IO) { CustomAppIcon.shortcutBitmap(context) }
            val pinned = shortcutBitmap?.let { CustomAppIcon.requestPinOrUpdate(context, it) } ?: false
            customSelected = true
            store.appIconUseCustom = true
            customRevision += 1
            Toast.makeText(
                context,
                if (pinned) R.string.app_icon_custom_applied else R.string.app_icon_custom_pin_failed,
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(
            stringResource(R.string.welcome_step_icon_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.welcome_step_icon_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 12.dp),
        ) {
            item(key = "custom") {
                IconOptionCard(
                    selected = customSelected,
                    label = stringResource(R.string.app_icon_custom),
                    onClick = { customPicker.launch("image/*") },
                    content = {
                        val bitmap = customBitmap
                        if (bitmap != null) {
                            Image(bitmap, null, Modifier.size(58.dp).clip(RoundedCornerShape(18.dp)))
                        } else {
                            Icon(
                                Icons.Outlined.AddPhotoAlternate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    },
                )
            }
            items(AppIconPreset.entries.filterNot { it.hiddenFromPicker }, key = { it.id }) { preset ->
                IconOptionCard(
                    selected = !customSelected && preset == appIcon,
                    label = stringResource(preset.labelRes),
                    onClick = {
                        scope.launch {
                            val applied = withContext(Dispatchers.IO) {
                                LauncherIconEntries.apply(context, preset)
                            }
                            if (!applied) {
                                Toast.makeText(context, R.string.app_icon_apply_failed, Toast.LENGTH_SHORT).show()
                                return@launch
                            }
                            appIcon = preset
                            customSelected = false
                            store.appIcon = preset.id
                            store.appIconUseCustom = false
                            val res = if (preset.launcherIconRes != 0) preset.launcherIconRes else R.mipmap.ic_launcher
                            val bitmap = withContext(Dispatchers.IO) {
                                context.getDrawable(res)?.let { drawableToBitmap(it, APP_ICON_SIZE) }
                            }
                            bitmap?.let { CustomAppIcon.updatePinned(context, it) }
                        }
                    },
                    content = {
                        val bitmap = bitmaps[preset]
                        if (bitmap != null) {
                            Image(bitmap, null, Modifier.size(58.dp).clip(RoundedCornerShape(18.dp)))
                        } else {
                            Icon(
                                Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun IconOptionCard(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerLow,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(58.dp), contentAlignment = Alignment.Center) { content() }
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

@Composable
private fun WelcomeAgreementStep(
    preview: Boolean,
    onAgree: () -> Unit,
    onDisagree: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (preview) {
            Text(
                stringResource(R.string.welcome_preview_agreement_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AgreementDocument(
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
        AgreementCountdownButton(
            onClick = onAgree,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(
            onClick = onDisagree,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.agreement_disagree))
        }
        Spacer(Modifier.height(2.dp))
    }
}

@Composable
private fun WelcomeStartStep(preview: Boolean) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.welcome_icon),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(120.dp),
        )
        Spacer(Modifier.height(20.dp))
        WelcomeTitle(stringResource(R.string.welcome_step_start_title))
        WelcomeBody(stringResource(R.string.welcome_step_start_desc))
        if (preview) {
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.welcome_preview_start_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun WelcomeTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun WelcomeBody(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 8.dp),
    )
}

private fun percentLabel(value: Float): String = "${(value * 100).roundToInt()}%"

private fun drawableToBitmap(drawable: Drawable, size: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, size, size)
    drawable.draw(canvas)
    return bitmap
}
