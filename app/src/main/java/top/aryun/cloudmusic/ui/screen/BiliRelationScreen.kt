package top.aryun.cloudmusic.ui.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.model.Source
import top.aryun.cloudmusic.core.net.BiliApi
import top.aryun.cloudmusic.core.net.BiliRelationUser
import top.aryun.cloudmusic.ui.Routes
import top.aryun.cloudmusic.ui.components.LoginPromptCard
import top.aryun.cloudmusic.ui.components.formatCount

/**
 * B 站关注 / 粉丝列表。B 站只对登录用户返回关系明细；
 * 点击用户进入应用内的 UP 主主页。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BiliRelationScreen(nav: NavController, mid: Long, followers: Boolean) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var loggedIn by remember { mutableStateOf(BiliApi.isLoggedIn) }
    var users by remember { mutableStateOf<List<BiliRelationUser>>(emptyList()) }
    var page by remember { mutableIntStateOf(1) }
    var hasMore by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshTick by remember { mutableIntStateOf(0) }
    val listState = rememberLazyListState()

    suspend fun load(p: Int, append: Boolean) {
        if (loading || (append && !hasMore)) return
        if (!BiliApi.isLoggedIn) {
            loggedIn = false
            return
        }
        loading = true
        runCatching { BiliApi.relationUsers(mid, followers, p) }
            .onSuccess { result ->
                loggedIn = true
                users = if (append) users + result.items else result.items
                hasMore = result.hasMore
                page = p
                error = null
            }
            .onFailure { error = it.message ?: context.getString(R.string.bili_up_load_fail) }
        loading = false
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val now = BiliApi.isLoggedIn
                if (now != loggedIn) {
                    loggedIn = now
                    if (now) refreshTick++
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(loggedIn, refreshTick, mid, followers) {
        if (loggedIn) {
            users = emptyList()
            page = 1
            hasMore = true
            error = null
            load(1, append = false)
        } else {
            users = emptyList()
            error = null
        }
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            listState.layoutInfo.totalItemsCount > 0 && last >= listState.layoutInfo.totalItemsCount - 4
        }
    }
    LaunchedEffect(shouldLoadMore, loggedIn, hasMore) {
        if (shouldLoadMore && loggedIn && hasMore && users.isNotEmpty() && !loading) {
            load(page + 1, append = true)
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TopAppBar(
            title = {
                Text(
                    stringResource(
                        if (followers) R.string.bili_relation_title_followers
                        else R.string.bili_relation_title_following,
                    ),
                )
            },
            navigationIcon = {
                IconButton(onClick = { nav.popBackStack() }) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.bili_back),
                    )
                }
            },
            actions = {
                if (loggedIn) {
                    TextButton(onClick = { refreshTick++ }) {
                        Text(stringResource(R.string.bili_retry))
                    }
                }
            },
        )

        if (!loggedIn) {
            Box(
                Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 28.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                LoginPromptCard(
                    icon = Icons.Outlined.AccountCircle,
                    title = stringResource(R.string.bili_relation_login_title),
                    description = stringResource(R.string.bili_relation_login_desc),
                    buttonText = stringResource(R.string.lib_go_login),
                    onClick = {
                        nav.navigate(Routes.loginSource(Source.BILIBILI)) { launchSingleTop = true }
                    },
                )
            }
            return@Column
        }

        LazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (users.isEmpty() && loading) {
                item {
                    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                }
            }
            if (users.isEmpty() && !loading && error == null) {
                item {
                    Text(
                        stringResource(R.string.bili_relation_empty),
                        Modifier.fillMaxWidth().padding(vertical = 48.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
            error?.let { message ->
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            message,
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        TextButton(onClick = { refreshTick++ }) {
                            Text(stringResource(R.string.bili_retry))
                        }
                    }
                }
            }
            items(users, key = { it.mid }) { user ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { nav.navigate(Routes.biliUp(user.mid.toString())) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (user.face.isNotBlank()) {
                        AsyncImage(
                            model = user.face,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(46.dp).clip(CircleShape),
                        )
                    } else {
                        Box(Modifier.size(46.dp).clip(CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.AccountCircle, contentDescription = null)
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            user.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (user.sign.isNotBlank()) {
                            Text(
                                user.sign,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Text(
                        "UID ${user.mid}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (users.isNotEmpty() && loading) {
                item {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                }
            }
        }
    }
}
