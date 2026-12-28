package top.aryun.cloudmusic.ui.screen

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.net.KugouApi
import top.aryun.cloudmusic.core.net.KugouVipManager
import top.aryun.cloudmusic.ui.theme.AppTheme

/**
 * 「领取会员」聚合：酷狗概念版仍在应用内以接口领取；汽水音乐只做手动入口。
 *
 * 汽水的查询/签名依赖 mssdk 或电脑端 OCR 看广告脚本，不能伪装成 App 内自动领取。
 * 这里打开官方 App 让用户手动在福利中心领取，有效期也提示去官方 App 查看。
 */
@Composable
internal fun MembershipClaimCards() {
    KugouVipClaimCard()
    SodaMembershipCard()
}

@Composable
internal fun KugouVipClaimCard() {
    val store = AppGraph.store
    val scope = rememberCoroutineScope()
    val textColor = if (AppTheme.isDark()) Color.White else Color.Black
    var kugouAutoClaim by remember { mutableStateOf(store.kugouAutoClaimVip) }
    var kugouVipInfo by remember { mutableStateOf(KugouApi.cachedVipInfo()) }
    var kugouVipClaiming by remember { mutableStateOf(false) }
    var kugouVipMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (KugouApi.isLoggedIn) {
            runCatching { KugouApi.refreshVipInfo() }
            kugouVipInfo = KugouApi.cachedVipInfo()
        }
    }

    SettingsGroupCard {
        Column(Modifier.padding(vertical = 6.dp)) {
            SectionIntro(
                stringResource(R.string.kugou_vip_section_title),
                stringResource(R.string.kugou_vip_section_desc),
            )
            SwitchRow(
                title = R.string.kugou_vip_auto_claim_title,
                desc = R.string.kugou_vip_auto_claim_desc,
                checked = kugouAutoClaim,
                textColor = textColor,
                onCheckedChange = {
                    kugouAutoClaim = it
                    store.kugouAutoClaimVip = it
                    if (it) KugouVipManager.scheduleAutoClaim()
                },
            )
            val vipLabel = when (kugouVipInfo.productType) {
                "svip" -> stringResource(R.string.kugou_vip_label_concept)
                "tvip" -> stringResource(R.string.kugou_vip_label_tvip)
                else -> stringResource(R.string.kugou_vip_label_generic)
            }
            val expiry = kugouVipInfo.endTime.ifBlank {
                stringResource(R.string.min_kugou_vip_no_expiry)
            }
            val statusText = when {
                !KugouApi.isLoggedIn -> stringResource(R.string.kugou_vip_need_login)
                kugouVipInfo.isVip -> stringResource(R.string.kugou_vip_status_active, vipLabel, expiry)
                else -> stringResource(R.string.kugou_vip_status_inactive)
            }
            Text(
                stringResource(R.string.kugou_vip_current_label, statusText),
                Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = textColor,
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FilledTonalButton(
                    onClick = {
                        if (!KugouApi.isLoggedIn) {
                            kugouVipMessage = AppGraph.applicationContext.getString(R.string.kugou_vip_need_login)
                            return@FilledTonalButton
                        }
                        if (kugouVipClaiming) return@FilledTonalButton
                        kugouVipClaiming = true
                        kugouVipMessage = null
                        scope.launch {
                            val result = KugouVipManager.claimNow()
                            kugouVipMessage = result.message
                            kugouVipInfo = KugouApi.cachedVipInfo()
                            kugouVipClaiming = false
                        }
                    },
                    enabled = !kugouVipClaiming,
                ) {
                    if (kugouVipClaiming) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.kugou_vip_claiming))
                    } else {
                        Text(stringResource(R.string.kugou_vip_claim_now))
                    }
                }
                Text(
                    kugouVipMessage ?: KugouVipManager.statusText(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SodaMembershipCard() {
    val context = LocalContext.current
    SettingsGroupCard {
        Column(Modifier.padding(vertical = 6.dp)) {
            SectionIntro(
                stringResource(R.string.membership_soda_title),
                stringResource(R.string.membership_soda_desc),
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = { openSodaApp(context) },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.membership_soda_claim_1))
                }
                OutlinedButton(
                    onClick = { openSodaApp(context) },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.membership_soda_claim_2))
                }
            }
            Text(
                stringResource(R.string.membership_soda_expiry),
                Modifier.padding(horizontal = 18.dp, vertical = 2.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.membership_soda_auto_unavailable),
                Modifier.padding(horizontal = 18.dp, vertical = 2.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.membership_soda_note),
                Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun openSodaApp(context: Context) {
    val intent = context.packageManager.getLaunchIntentForPackage("com.luna.music")
    if (intent == null) {
        Toast.makeText(context, R.string.membership_soda_no_app, Toast.LENGTH_SHORT).show()
        return
    }
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }.onFailure {
        Toast.makeText(context, R.string.membership_soda_no_app, Toast.LENGTH_SHORT).show()
    }
}
