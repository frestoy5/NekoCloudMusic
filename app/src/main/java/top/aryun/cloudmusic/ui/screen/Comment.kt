package top.aryun.cloudmusic.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.core.model.Comment
import top.aryun.cloudmusic.core.model.Paged
import top.aryun.cloudmusic.core.model.Source
import top.aryun.cloudmusic.core.net.NeteaseApi
import top.aryun.cloudmusic.ui.Routes
import top.aryun.cloudmusic.ui.components.ExpressivePageScaffold
import top.aryun.cloudmusic.ui.components.RefreshList
import top.aryun.cloudmusic.ui.components.SettingBlockItem
import top.aryun.cloudmusic.ui.components.formatCount
import top.aryun.cloudmusic.core.cache.rememberPageCache
import top.aryun.cloudmusic.ui.components.rememberPageRefresh

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentScreen(nav: NavController, mixsongid: String, name: String = "") {
    val store = AppGraph.store
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val cache = rememberPageCache()
    val hadData = remember { cache.has("data") }
    var loggedIn by cache.state("loggedIn") { store.isNeteaseLoggedIn }
    var page by cache.state("page") { 1 }
    var data by cache.state<Paged<Comment>?>("data") { null }
    var draft by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var tip by remember { mutableStateOf<String?>(null) }
    var error by cache.state<String?>("error") { null }
    var loading by remember { mutableStateOf(!hadData) }
    var replyTarget by remember { mutableStateOf<Comment?>(null) }
    var likingIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) loggedIn = store.isNeteaseLoggedIn
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    suspend fun load(p: Int) {
        loading = true
        runCatching { NeteaseApi.comments(mixsongid, page = p) }
            .onSuccess {
                data = it
                page = p
                error = null
            }
            .onFailure { error = it.message ?: context.getString(R.string.cmt_load_fail) }
        loading = false
    }

    fun requireLogin(): Boolean {
        if (!store.isNeteaseLoggedIn) {
            tip = context.getString(R.string.cmt_not_logged_in)
            nav.navigate(Routes.loginSource(Source.NETEASE)) { launchSingleTop = true }
            return false
        }
        return true
    }

    fun likeComment(c: Comment) {
        if (!requireLogin() || c.id in likingIds) return
        val target = !(c.liked || c.likeAction == 1)
        likingIds = likingIds + c.id
        scope.launch {
            NeteaseApi.likeComment(mixsongid, c.id, target)
                .onSuccess {
                    data = data?.copy(
                        items = data?.items.orEmpty().map { item ->
                            if (item.id != c.id) item else item.copy(
                                liked = target,
                                likeAction = if (target) 1 else 0,
                                likeCount = (item.likeCount + if (target) 1 else -1).coerceAtLeast(0),
                            )
                        },
                    )
                }
                .onFailure { tip = it.message ?: context.getString(R.string.cmt_action_fail) }
            likingIds = likingIds - c.id
        }
    }

    val refresh = rememberPageRefresh(mixsongid) {
        error = null
        loggedIn = store.isNeteaseLoggedIn
        if (mixsongid.isBlank()) {
            error = context.getString(R.string.cmt_missing_id)
            loading = false
        } else {
            load(1)
        }
    }

    ExpressivePageScaffold(
        title = buildString {
            append(stringResource(R.string.cmt_title))
            data?.let { append(" ${formatCount(it.total.toLong())}") }
            if (name.isNotBlank()) append(" · $name")
        },
        onBack = { nav.popBackStack() },
        modifier = Modifier.imePadding(),
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(bottom = 4.dp),
                ) {
                    replyTarget?.let { target ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(R.string.cmt_reply_to, target.user),
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                            )
                            TextButton(onClick = { replyTarget = null }) {
                                Text(stringResource(R.string.cmt_cancel_reply))
                            }
                        }
                    }

                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            modifier = Modifier.weight(1f),
                            placeholder = {
                                Text(
                                    if (!loggedIn) stringResource(R.string.cmt_input_locked)
                                    else if (replyTarget != null) stringResource(R.string.cmt_reply_to, replyTarget?.user.orEmpty())
                                    else stringResource(R.string.cmt_input_hint)
                                )
                            },
                            enabled = loggedIn && !sending,
                            maxLines = 3,
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (draft.isBlank()) return@Button
                                sending = true
                                scope.launch {
                                    NeteaseApi.sendComment(mixsongid, draft.trim(), replyTarget?.id)
                                        .onSuccess {
                                            draft = ""
                                            replyTarget = null
                                            tip = it
                                            load(1)
                                        }
                                        .onFailure { tip = it.message ?: context.getString(R.string.cmt_send_fail) }
                                    sending = false
                                }
                            },
                            enabled = loggedIn && draft.isNotBlank() && !sending,
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }

                    if (!loggedIn) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(R.string.cmt_not_logged_in),
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(onClick = {
                                nav.navigate(Routes.loginSource(Source.NETEASE)) { launchSingleTop = true }
                            }) {
                                Text(stringResource(R.string.cmt_sign_in))
                            }
                        }
                    }
                }
            }
        },
    ) { scaffoldPadding ->
        RefreshList(
            refresh = refresh,
            enabled = !loading,
            modifier = Modifier
                .fillMaxSize()
                .padding(scaffoldPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            tip?.let { msg ->
                item(key = "tip") {
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            error?.let { msg ->
                item(key = "error") { Text(msg, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            }
            items(data?.items.orEmpty(), key = { it.id }) { c ->
                SettingBlockItem(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    CommentItem(
                        c = c,
                        liking = c.id in likingIds,
                        onLike = { likeComment(c) },
                        onReply = {
                            if (requireLogin()) replyTarget = c
                        },
                    )
                }
            }
            if (loading && !refresh.refreshing) {
                item(key = "loading") {
                    Text(stringResource(R.string.cmt_loading), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            data?.let { d ->
                if (d.items.isEmpty() && !loading && error == null) {
                    item(key = "empty") {
                        Text(stringResource(R.string.cmt_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (d.items.isNotEmpty()) {
                    item(key = "pager") {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (page > 1) {
                                Button(enabled = !loading, onClick = { scope.launch { load(page - 1) } }) { Text(stringResource(R.string.cmt_prev)) }
                                Spacer(Modifier.width(12.dp))
                            }
                            Text(
                                "$page${if (d.hasMore) "+" else ""}",
                                style = MaterialTheme.typography.labelLarge,
                            )
                            if (d.hasMore) {
                                Spacer(Modifier.width(12.dp))
                                Button(enabled = !loading, onClick = { scope.launch { load(page + 1) } }) { Text(stringResource(R.string.cmt_next)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentItem(
    c: Comment,
    liking: Boolean,
    onLike: () -> Unit,
    onReply: () -> Unit,
) {
    Row {
        AsyncImage(
            model = c.avatar,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    c.user,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                if (c.userLevel > 0) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "LV${c.userLevel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (c.isHot) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(R.string.cmt_hot),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    c.time,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (c.userId.isNotBlank()) {
                Text(
                    "UID ${c.userId}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(c.content, style = MaterialTheme.typography.bodyMedium)
            if (c.reply.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.cmt_reply, c.reply),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = onLike,
                    enabled = !liking,
                )
                {
                    val liked = c.liked || c.likeAction == 1
                    Icon(
                        if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = stringResource(R.string.cmt_like),
                        modifier = Modifier.size(16.dp),
                        tint = if (liked) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        c.likeCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (liked) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onReply) {
                    Text(
                        stringResource(R.string.cmt_reply_button),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}
