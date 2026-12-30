package top.aryun.cloudmusic.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import top.aryun.cloudmusic.ui.widgets.FilledTonalButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.net.KugouApi
import top.aryun.cloudmusic.core.net.KugouVipManager
import top.aryun.cloudmusic.ui.components.InlineLoader
import top.aryun.cloudmusic.ui.components.SegmentedGroup
import top.aryun.cloudmusic.ui.components.SettingBlockItem
import top.aryun.cloudmusic.ui.theme.AppTheme

/** 「领取会员」聚合：仅保留酷狗概念版。 */
@Composable
internal fun MembershipClaimCards() {
    KugouVipClaimCard()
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

    SegmentedGroup(title = stringResource(R.string.kugou_vip_section_title)) {
        item(key = "autoClaim") {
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
        }
        item(key = "claimNow") {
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
            SettingBlockItem(description = stringResource(R.string.kugou_vip_section_desc)) {
                Text(
                    stringResource(R.string.kugou_vip_current_label, statusText),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    Modifier.fillMaxWidth(),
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
                            InlineLoader(Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.kugou_vip_claiming))
                        } else {
                            Text(stringResource(R.string.kugou_vip_claim_now))
                        }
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
