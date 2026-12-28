package top.aryun.cloudmusic.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.model.Source
import top.aryun.cloudmusic.core.net.BiliApi
import top.aryun.cloudmusic.core.net.BiliVideoRelation
import top.aryun.cloudmusic.ui.Routes

/**
 * 「一键三连」入口：参考 PiliPlus 的互动按钮布局。
 *
 * 点右上角后弹出底部面板，里面并排显示 点赞 / 投币 / 收藏 / 评论 四个即时按钮；
 * 点赞、收藏按当前状态切换，投币会再弹一层面板选择一枚或两枚。
 * 面板底部保留分享 QQ/微信、复制 AV 号、复制投稿链接（上一版已有能力）。
 * 未登录或缺少稿件时只提示并跳登录页，不发任何业务请求。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BiliQuadButton(
    bvid: String,
    nav: NavController,
    title: String = "",
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showSheet by remember { mutableStateOf(false) }
    var showCoinDialog by remember { mutableStateOf(false) }
    var relation by remember { mutableStateOf<BiliVideoRelation?>(null) }
    var relationLoading by remember { mutableStateOf(false) }
    var relationError by remember { mutableStateOf<String?>(null) }
    var actionBusy by remember { mutableStateOf<String?>(null) }
    var coinBusy by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    fun loadRelation() {
        relationLoading = true
        relationError = null
        scope.launch {
            runCatching { BiliApi.videoRelation(bvid) }
                .onSuccess {
                    relation = it
                    relationError = null
                }
                .onFailure {
                    relationError = it.message ?: context.getString(R.string.bili_quad_state_fail)
                }
            relationLoading = false
        }
    }

    fun openSheet() {
        if (bvid.isBlank()) {
            toast(context.getString(R.string.bili_quad_missing))
            return
        }
        if (!BiliApi.isLoggedIn) {
            toast(context.getString(R.string.bili_quad_login_required))
            nav.navigate(Routes.loginSource(Source.BILIBILI)) { launchSingleTop = true }
            return
        }
        relation = null
        relationError = null
        showCoinDialog = false
        showSheet = true
        loadRelation()
    }

    fun toggleLike() {
        val current = relation ?: return
        if (actionBusy != null || coinBusy) return
        val target = !current.like
        actionBusy = "like"
        scope.launch {
            runCatching { BiliApi.setLike(bvid, target) }
                .onSuccess {
                    relation = relation?.copy(like = target)
                    toast(
                        context.getString(
                            if (target) R.string.bili_quad_liked else R.string.bili_quad_unliked,
                        ),
                    )
                }
                .onFailure { toast(it.message ?: context.getString(R.string.bili_quad_failed)) }
            actionBusy = null
        }
    }

    fun toggleFavorite() {
        val current = relation ?: return
        if (actionBusy != null || coinBusy) return
        val target = !current.favorite
        actionBusy = "favorite"
        scope.launch {
            runCatching { BiliApi.setFavorite(bvid, target) }
                .onSuccess {
                    relation = relation?.copy(favorite = target)
                    toast(
                        context.getString(
                            if (target) R.string.bili_quad_favorited else R.string.bili_quad_unfavorited,
                        ),
                    )
                }
                .onFailure { toast(it.message ?: context.getString(R.string.bili_quad_failed)) }
            actionBusy = null
        }
    }

    fun startCoin(count: Int) {
        if (coinBusy) return
        val current = relation ?: return
        if (current.coin + count > 2) {
            toast(context.getString(R.string.bili_quad_coin_limit))
            return
        }
        showCoinDialog = false
        coinBusy = true
        actionBusy = "coin"
        scope.launch {
            runCatching { BiliApi.addCoins(bvid, count) }
                .onSuccess {
                    relation = relation?.copy(coin = current.coin + count)
                    toast(context.getString(R.string.bili_quad_coin_success))
                }
                .onFailure { toast(it.message ?: context.getString(R.string.bili_quad_failed)) }
            coinBusy = false
            actionBusy = null
        }
    }

    fun closeSheetIfIdle() {
        if (actionBusy == null && !coinBusy) {
            showSheet = false
            showCoinDialog = false
        }
    }

    IconButton(onClick = { openSheet() }, modifier = modifier) {
        Icon(
            Icons.Filled.AutoAwesome,
            contentDescription = stringResource(R.string.bili_quad),
            tint = tint,
        )
    }

    if (showSheet) {
        ModalBottomSheet(
            onDismissRequest = { closeSheetIfIdle() },
            sheetState = sheetState,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    stringResource(R.string.bili_quad),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    stringResource(R.string.bili_quad_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                val ready = relation != null && !relationLoading && actionBusy == null && !coinBusy
                Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    QuadAction(
                        modifier = Modifier.weight(1f),
                        icon = if (relation?.like == true) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                        label = stringResource(
                            if (relation?.like == true) R.string.bili_unlike else R.string.bili_like,
                        ),
                        active = relation?.like == true,
                        enabled = ready,
                        busy = actionBusy == "like",
                        onClick = { toggleLike() },
                    )
                    QuadAction(
                        modifier = Modifier.weight(1f),
                        icon = if ((relation?.coin ?: 0) > 0) Icons.Filled.MonetizationOn
                        else Icons.Outlined.MonetizationOn,
                        label = stringResource(
                            if ((relation?.coin ?: 0) >= 2) R.string.bili_quad_coined
                            else R.string.bili_coin,
                        ),
                        active = (relation?.coin ?: 0) > 0,
                        enabled = ready && (relation?.coin ?: 0) < 2,
                        busy = actionBusy == "coin",
                        onClick = {
                            if ((relation?.coin ?: 0) >= 2) {
                                toast(context.getString(R.string.bili_quad_coin_limit))
                            } else {
                                showCoinDialog = true
                            }
                        },
                    )
                    QuadAction(
                        modifier = Modifier.weight(1f),
                        icon = if (relation?.favorite == true) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        label = stringResource(
                            if (relation?.favorite == true) R.string.bili_unfavorite else R.string.bili_favorite,
                        ),
                        active = relation?.favorite == true,
                        enabled = ready,
                        busy = actionBusy == "favorite",
                        onClick = { toggleFavorite() },
                    )
                    QuadAction(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Outlined.ChatBubbleOutline,
                        label = stringResource(R.string.bili_comments_title),
                        active = false,
                        enabled = actionBusy == null && !coinBusy,
                        busy = false,
                        onClick = {
                            showSheet = false
                            nav.navigate(Routes.biliComments(bvid, title))
                        },
                    )
                }

                if (relationLoading) {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        InlineLoader(Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.bili_quad_state_loading),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                relationError?.let { message ->
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            message,
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        TextButton(onClick = { loadRelation() }) {
                            Text(stringResource(R.string.bili_retry))
                        }
                    }
                }

                HorizontalDivider(Modifier.padding(top = 4.dp))

                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    TextButton(onClick = { shareToQqWechat(context, title, bvid) }) {
                        Text(stringResource(R.string.bili_share_qq_wechat))
                    }
                    TextButton(onClick = {
                        scope.launch {
                            runCatching { BiliApi.videoInfo(bvid).aid }
                                .onSuccess { aid ->
                                    if (aid > 0L) {
                                        copyTextToClipboard(context, "av$aid")
                                        toast(context.getString(R.string.bili_copied))
                                    } else {
                                        toast(context.getString(R.string.bili_copy_failed))
                                    }
                                }
                                .onFailure { toast(it.message ?: context.getString(R.string.bili_copy_failed)) }
                        }
                    }) {
                        Text(stringResource(R.string.bili_copy_av))
                    }
                    TextButton(onClick = {
                        copyTextToClipboard(context, "https://www.bilibili.com/video/$bvid")
                        toast(context.getString(R.string.bili_copied))
                    }) {
                        Text(stringResource(R.string.bili_copy_link))
                    }
                }
            }
        }
    }

    if (showCoinDialog) {
        val current = relation
        AlertDialog(
            onDismissRequest = { if (!coinBusy) showCoinDialog = false },
            title = { Text(stringResource(R.string.bili_quad_coin_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(stringResource(R.string.bili_quad_coin_prompt))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        FilledTonalButton(
                            onClick = { startCoin(1) },
                            enabled = !coinBusy && current != null && current.coin + 1 <= 2,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.bili_quad_coin_one))
                        }
                        FilledTonalButton(
                            onClick = { startCoin(2) },
                            enabled = !coinBusy && current != null && current.coin + 2 <= 2,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.bili_quad_coin_two))
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { if (!coinBusy) showCoinDialog = false }) {
                    Text(stringResource(R.string.bili_quad_cancel))
                }
            },
        )
    }
}

@Composable
private fun QuadAction(
    icon: ImageVector,
    label: String,
    active: Boolean,
    enabled: Boolean,
    busy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = if (active) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHighest
            },
            modifier = Modifier.size(44.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (busy) {
                    InlineLoader(Modifier.size(20.dp))
                } else {
                    Icon(
                        icon,
                        contentDescription = label,
                        tint = if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

/** 一键三连面板里的分享入口：走系统分享面板，用户自己选 QQ / 微信。 */
private fun shareToQqWechat(context: Context, title: String, bvid: String) {
    val text = buildString {
        if (title.isNotBlank()) append(title).append('\n')
        append("https://www.bilibili.com/video/").append(bvid)
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.bili_share_title)))
    }.onFailure {
        Toast.makeText(context, context.getString(R.string.bili_quad_failed), Toast.LENGTH_SHORT).show()
    }
}

internal fun copyTextToClipboard(context: Context, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    manager.setPrimaryClip(ClipData.newPlainText("bilibili", text))
}
