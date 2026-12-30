package top.aryun.cloudmusic.ui.screen

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import top.aryun.cloudmusic.ui.widgets.Surface
import top.aryun.cloudmusic.ui.widgets.FilledTonalButton
import top.aryun.cloudmusic.ui.widgets.IconButton
import top.aryun.cloudmusic.ui.widgets.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import top.aryun.cloudmusic.R
import top.aryun.cloudmusic.core.AppGraph
import top.aryun.cloudmusic.ui.components.WaveProgress
import top.aryun.cloudmusic.ui.theme.YZLiYinTheme
import top.aryun.cloudmusic.util.AppLocale
import top.aryun.cloudmusic.util.applyScreenOrientation

internal fun openInBrowser(context: Context, url: String? = null) {
    context.startActivity(Intent(context, BrowserActivity::class.java).putExtra("url", url))
}

class BrowserActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        val lang = if (AppGraph.initialized) AppGraph.store.language else AppLocale.SYSTEM
        super.attachBaseContext(AppLocale.wrap(newBase, lang))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyScreenOrientation(this, AppGraph.store.screenOrientation)
        setContent {
            YZLiYinTheme {
                BrowserScreen(intent.getStringExtra("url").orEmpty(), ::finish)
            }
        }
    }
}

private fun webAddress(input: String): String? {
    val raw = input.trim()
    val url = (if ("://" in raw) raw else "https://$raw").toHttpUrlOrNull() ?: return null
    if (url.username.isNotEmpty() || url.password.isNotEmpty()) return null
    return url.toString()
}

/** 用系统默认浏览器打开；找不到浏览器包时退回普通 ACTION_VIEW。 */
private fun openExternalBrowser(context: Context, url: String): Boolean {
    val uri = Uri.parse(url)
    val browser = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_BROWSER)
        .resolveActivity(context.packageManager)?.packageName
    val intents = buildList {
        if (!browser.isNullOrBlank()) add(Intent(Intent.ACTION_VIEW, uri).setPackage(browser))
        add(Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE))
    }
    for (intent in intents) {
        val launched = runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
        if (launched) return true
    }
    Toast.makeText(context, R.string.set_no_browser_app, Toast.LENGTH_SHORT).show()
    return false
}

/** 交给系统处理自定义 scheme / intent:// / App Link；没有应用时提示。 */
private fun openExternalApp(context: Context, url: String): Boolean {
    val intent = if (url.startsWith("intent:")) {
        runCatching { Intent.parseUri(url, Intent.URI_INTENT_SCHEME) }.getOrNull()
    } else {
        Intent(Intent.ACTION_VIEW, Uri.parse(url))
    }
    if (intent == null) {
        Toast.makeText(context, R.string.set_no_browser_app, Toast.LENGTH_SHORT).show()
        return false
    }
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val fallback = if (url.startsWith("intent:")) {
        intent.getStringExtra("browser_fallback_url")
    } else {
        null
    }
    val launched = runCatching { context.startActivity(intent) }.isSuccess
    if (!launched && !fallback.isNullOrBlank()) return openExternalBrowser(context, fallback)
    if (!launched) {
        Toast.makeText(context, R.string.set_no_browser_app, Toast.LENGTH_SHORT).show()
    }
    return launched
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun BrowserScreen(initialUrl: String, close: () -> Unit) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    var url by rememberSaveable { mutableStateOf(webAddress(initialUrl).orEmpty()) }
    var address by remember { mutableStateOf(TextFieldValue(url)) }
    var editing by remember { mutableStateOf(false) }
    var loadProgress by remember { mutableIntStateOf(100) }
    var back by remember { mutableStateOf(false) }
    var forward by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var view by remember { mutableStateOf<WebView?>(null) }

    fun navigate(input: String) {
        val target = webAddress(input)
        if (target == null) {
            Toast.makeText(context, R.string.browser_invalid, Toast.LENGTH_SHORT).show()
            return
        }
        focus.clearFocus()
        failed = false
        val web = view
        if (web == null) url = target else web.loadUrl(target)
    }

    fun updateLocation(web: WebView) {
        web.url?.toHttpUrlOrNull()?.let { url = it.toString() }
        back = web.canGoBack()
        forward = web.canGoForward()
    }

    BackHandler(editing || back) {
        if (editing) focus.clearFocus() else view?.goBack()
    }
    LifecycleResumeEffect(view) {
        val web = view
        web?.onResume()
        onPauseOrDispose { web?.onPause() }
    }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = close) { Icon(Icons.Rounded.Close, stringResource(R.string.acc_close)) }
                if (top.aryun.cloudmusic.ui.theme.AppTheme.miuix) {
                    top.yukonga.miuix.kmp.basic.TextField(
                        value = if (editing) address else TextFieldValue(url),
                        onValueChange = { address = it },
                        label = stringResource(R.string.browser_address),
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { navigate(address.text) }),
                        modifier = Modifier.weight(1f).onFocusChanged {
                            if (it.isFocused && !editing) address = TextFieldValue(url, TextRange(0, url.length))
                            editing = it.isFocused
                        },
                    )
                } else OutlinedTextField(
                    value = if (editing) address else TextFieldValue(url),
                    onValueChange = { address = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.browser_address), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    shape = CircleShape,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { navigate(address.text) }),
                    modifier = Modifier.weight(1f).onFocusChanged {
                        if (it.isFocused && !editing) address = TextFieldValue(url, TextRange(0, url.length))
                        editing = it.isFocused
                    },
                )
                IconButton(
                    enabled = editing || url.isNotEmpty(),
                    onClick = { if (editing) navigate(address.text) else view?.reload() },
                ) {
                    if (editing) Icon(Icons.AutoMirrored.Rounded.ArrowForward, stringResource(R.string.browser_go))
                    else Icon(Icons.Rounded.Refresh, stringResource(R.string.lgn_refresh))
                }
            }
            Box(Modifier.fillMaxWidth().height(12.dp), contentAlignment = Alignment.Center) {
                if (loadProgress < 100 && !failed) {
                    WaveProgress({ loadProgress / 100f }, Modifier.fillMaxWidth().padding(horizontal = 4.dp))
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth().clipToBounds(), contentAlignment = Alignment.Center) {
                if (url.isEmpty()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Rounded.Language, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(stringResource(R.string.browser_title), style = MaterialTheme.typography.headlineSmall)
                        FilledTonalButton(onClick = { navigate(SITE_URL) }) { Text(stringResource(R.string.set_about_site)) }
                        TextButton(onClick = { navigate(GITHUB_URL) }) { Text("GitHub") }
                    }
                } else {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            val startUrl = url
                            WebView(ctx).apply {
                                if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
                                    WebViewCompat.setProfile(this, "browser")
                                }
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                settings.domStorageEnabled = true
                                settings.javaScriptEnabled = true
                                settings.builtInZoomControls = true
                                settings.displayZoomControls = false
                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(web: WebView, newProgress: Int) {
                                        loadProgress = newProgress
                                    }
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(web: WebView, request: WebResourceRequest): Boolean {
                                        val scheme = request.url.scheme?.lowercase()
                                        if (scheme == null || scheme == "http" || scheme == "https") return false
                                        if (scheme == "javascript" || scheme == "about" || scheme == "data" || scheme == "blob") {
                                            return false
                                        }
                                        // 自定义 scheme / intent://：交给系统打开对应 App 或回退链接。
                                        openExternalApp(context, request.url.toString())
                                        return true
                                    }

                                    override fun onPageStarted(web: WebView, link: String, favicon: android.graphics.Bitmap?) {
                                        failed = false
                                        updateLocation(web)
                                    }

                                    override fun doUpdateVisitedHistory(web: WebView, link: String, isReload: Boolean) {
                                        updateLocation(web)
                                    }

                                    override fun onPageFinished(web: WebView, link: String) {
                                        updateLocation(web)
                                    }

                                    override fun onReceivedError(web: WebView, request: WebResourceRequest, error: WebResourceError) {
                                        if (request.isForMainFrame) failed = true
                                    }
                                }
                                view = this
                                loadUrl(startUrl)
                            }
                        },
                        onRelease = {
                            view = null
                            it.stopLoading()
                            it.webChromeClient = null
                            it.webViewClient = WebViewClient()
                            it.destroy()
                        },
                    )
                    if (failed) {
                        Surface(Modifier.fillMaxSize()) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(stringResource(R.string.browser_error))
                                TextButton(onClick = { view?.reload() }) { Text(stringResource(R.string.bangumi_retry)) }
                            }
                        }
                    }
                }
            }
            if (url.isNotEmpty() && !editing) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    IconButton(onClick = { view?.goBack() }, enabled = back) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.pl_back))
                    }
                    IconButton(onClick = { view?.goForward() }, enabled = forward) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, stringResource(R.string.browser_forward))
                    }
                    IconButton(onClick = { openExternalBrowser(context, url) }) {
                        Icon(Icons.Rounded.OpenInBrowser, stringResource(R.string.browser_external))
                    }
                    IconButton(onClick = { openExternalApp(context, url) }) {
                        Icon(Icons.Rounded.OpenInNew, stringResource(R.string.browser_open_app))
                    }
                }
            }
        }
    }
}
