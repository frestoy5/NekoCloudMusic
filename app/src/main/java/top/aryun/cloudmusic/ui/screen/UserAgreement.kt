package top.aryun.cloudmusic.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.ui.widgets.AlertDialog
import top.aryun.cloudmusic.ui.widgets.FilledTonalButton
import top.aryun.cloudmusic.ui.widgets.OutlinedButton
import top.aryun.cloudmusic.ui.widgets.TextButton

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
            Text(
                stringResource(R.string.agreement_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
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
                SelectionContainer {
                    Text(
                        stringResource(R.string.agreement_body),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            FilledTonalButton(
                onClick = onAgree,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.agreement_agree))
            }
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
