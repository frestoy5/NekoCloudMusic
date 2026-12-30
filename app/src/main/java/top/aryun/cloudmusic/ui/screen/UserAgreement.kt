package top.aryun.cloudmusic.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.ui.widgets.AlertDialog
import top.aryun.cloudmusic.ui.widgets.FilledTonalButton
import top.aryun.cloudmusic.ui.widgets.OutlinedButton
import top.aryun.cloudmusic.ui.widgets.Surface
import top.aryun.cloudmusic.ui.widgets.TextButton
import top.aryun.cloudmusic.ui.widgets.IconButton

/** 协议正文：可上下滑动，SelectionContainer 支持长按选择 / 复制。 */
@Composable
internal fun AgreementDocument(
    modifier: Modifier = Modifier,
    showTitle: Boolean = true,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (showTitle) {
            Text(
                stringResource(R.string.agreement_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(
            stringResource(R.string.agreement_version),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            stringResource(R.string.agreement_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            stringResource(R.string.agreement_summary_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            stringResource(R.string.agreement_summary),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.86f),
                        )
                    }
                }
                SelectionContainer {
                    Text(
                        stringResource(R.string.agreement_body),
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 24.sp),
                    )
                }
            }
        }
    }
}

/** 同意按钮：阅读 10 秒后才允许点击。 */
@Composable
internal fun AgreementCountdownButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    seconds: Int = 10,
) {
    var remaining by remember(seconds) { mutableIntStateOf(seconds.coerceAtLeast(0)) }
    LaunchedEffect(seconds) {
        while (remaining > 0) {
            delay(1000)
            remaining -= 1
        }
    }
    FilledTonalButton(
        onClick = onClick,
        enabled = remaining == 0,
        modifier = modifier,
    ) {
        Text(
            text = if (remaining > 0) {
                stringResource(R.string.agreement_agree_countdown, remaining)
            } else {
                stringResource(R.string.agreement_agree)
            },
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * 首次启动 / 升级后显示的软件使用协议。
 * 协议正文支持上下滑动和长按选择复制；不同意时只能退出应用。
 */
@Composable
internal fun UserAgreementScreen(onAgree: () -> Unit) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var showReject by remember { mutableStateOf(false) }
    BackHandler { showReject = true }

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AgreementDocument(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
            AgreementCountdownButton(
                onClick = onAgree,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(
                onClick = { showReject = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.agreement_disagree))
            }
        }
    }

    if (showReject) {
        AlertDialog(
            onDismissRequest = { showReject = false },
            title = { Text(stringResource(R.string.agreement_reject_title)) },
            text = { Text(stringResource(R.string.agreement_reject_text)) },
            confirmButton = {
                TextButton(onClick = {
                    showReject = false
                    activity?.finish()
                }) { Text(stringResource(R.string.agreement_exit)) }
            },
            dismissButton = {
                TextButton(onClick = { showReject = false }) {
                    Text(stringResource(R.string.agreement_back))
                }
            },
        )
    }
}

/** 设置 → 关于里打开协议全文：只读、可滑动、可复制。 */
@Composable
internal fun AgreementViewerScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onBack) {
                    androidx.compose.material3.Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.agreement_back),
                    )
                }
                Text(
                    stringResource(R.string.agreement_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            AgreementDocument(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                showTitle = false,
            )
        }
    }
}
