package top.aryun.cloudmusic.ui.components

import android.annotation.SuppressLint
import android.graphics.Color
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.alpha
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import top.aryun.cloudmusic.core.anime.AnimeRuleEngine
import java.io.File
import java.net.URI
import java.net.URLDecoder
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicReference

/** WebView 解析出的播放地址；可能是指向临时 m3u8 的本地 file URI。 */
data class ResolvedVideo(
    val url: String,
    val mimeType: String?,
)

/**
 * 用隐藏 WebView 打开剧集页，同时兼容 Kazumi 的两套解析方式：
 * 1. 新解析器：`fetch` / XHR 返回 `#EXTM3U` 清单（可能由 POST 接口返回）时，把清单中的相对
 *    地址转换为绝对地址并写入应用缓存，再交给 ExoPlayer；
 * 2. 旧解析器：iframe 的 src 里可能通过 query 参数携带一个编码过的 m3u8 / mp4 地址。
 * 页面自己播放器发出的媒体请求仍会被 WebView 拦截并优先使用。
 */
@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
fun AnimeVideoResolver(
    episodeUrl: String,
    onResolved: (ResolvedVideo) -> Unit,
    onError: (String) -> Unit,
) {
    val context = LocalContext.current
    val currentOnResolved by rememberUpdatedState(onResolved)
    val currentOnError by rememberUpdatedState(onError)
    val webView = remember(episodeUrl) {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(1, 1)
            setBackgroundColor(Color.TRANSPARENT)
        }
    }
    val deferred = remember(episodeUrl) { CompletableDeferred<ResolvedVideo>() }
    val best = remember(episodeUrl) { AtomicReference<ResolvedVideo?>(null) }

    DisposableEffect(webView) {
        onDispose {
            runCatching {
                webView.stopLoading()
                webView.loadUrl("about:blank")
                (webView.parent as? ViewGroup)?.removeView(webView)
                webView.destroy()
            }
        }
    }

    LaunchedEffect(episodeUrl) {
        val handler = Handler(Looper.getMainLooper())
        var delivered = false
        fun deliver(video: ResolvedVideo) {
            if (delivered) return
            delivered = true
            deferred.complete(video)
        }

        fun consider(
            url: String,
            fromRange: Boolean = false,
            method: String = "GET",
            body: String? = null,
        ) {
            val target = normalizeMediaUrl(url)
            if (target.isBlank() || isAdUrl(target)) return
            if (target.startsWith("blob:") || target.startsWith("data:")) return
            val playlistBody = body?.trim().orEmpty()
            val hasPlaylist = playlistBody.startsWith("#EXTM3U", ignoreCase = true)
            var mediaUrl = target
            var mediaType = directMediaType(mediaUrl)
            if (mediaType == null && !hasPlaylist) {
                var nested: String? = null
                var probe = mediaUrl
                for (depth in 0 until 2) {
                    val candidate = decodeNestedVideo(probe) ?: break
                    probe = candidate
                    nested = candidate
                    mediaType = directMediaType(probe)
                    if (mediaType != null) break
                }
                if (nested != null && mediaType != null) mediaUrl = nested
            }

            if (hasPlaylist) {
                // GET 拿到的直链清单可以交给 ExoPlayer；POST 接口的 URL 不能重放，
                // 以及接口路径不是 .m3u8 的清单，都需要写成本地 m3u8。
                val useLocal = mediaType == null || !method.equals("GET", ignoreCase = true)
                if (useLocal) {
                    writeLocalPlaylist(playlistBody, mediaUrl, context.cacheDir)?.let { local ->
                        deliver(ResolvedVideo(url = local, mimeType = "application/x-mpegURL"))
                        return
                    }
                }
            }

            if (mediaType == null) {
                if (!fromRange) return
                deliver(ResolvedVideo(url = mediaUrl, mimeType = null))
                return
            }

            val video = ResolvedVideo(
                url = mediaUrl,
                mimeType = when (mediaType) {
                    "hls" -> "application/x-mpegURL"
                    "mp4" -> "video/mp4"
                    else -> null
                },
            )
            if (mediaType == "hls") {
                deliver(video)
            } else {
                // 给 HLS 清单留一点时间；很多站点会先请求一个 MP4 广告/预加载，再请求 m3u8。
                if (best.get() == null) {
                    best.set(video)
                    handler.postDelayed({
                        if (best.get() === video && !delivered) deliver(video)
                    }, 1200)
                }
            }
        }

        fun onJsSource(url: String, method: String?, body: String?) {
            val fixed = normalizeMediaUrl(url)
            if (fixed.isNotBlank()) {
                consider(fixed, method = method ?: "GET", body = body.orEmpty())
            }
        }

        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        settings.loadsImagesAutomatically = false
        settings.blockNetworkImage = true
        settings.cacheMode = WebSettings.LOAD_NO_CACHE
        settings.javaScriptCanOpenWindowsAutomatically = true
        settings.userAgentString = AnimeRuleEngine.DEFAULT_UA
        settings.allowFileAccess = false
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true

        webView.addJavascriptInterface(object {
            @JavascriptInterface
            fun onVideo(url: String, method: String?, body: String?) {
                // JavaScriptInterface 回调不在主线程，切回主线程后统一处理。
                handler.post { onJsSource(url, method, body) }
            }

            @JavascriptInterface
            fun log(message: String) {
                // 页面可能把日志写到这里；不向外发。
            }
        }, "YuefanBox")
        webView.webChromeClient = WebChromeClient()
        webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                view?.evaluateJavascript(HOOK_JS, null)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                view?.evaluateJavascript(HOOK_JS, null)
                view?.evaluateJavascript(SCAN_JS, null)
            }

            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?,
            ): WebResourceResponse? {
                val url = request?.url?.toString().orEmpty()
                if (isAdUrl(url)) return null
                val method = request?.method ?: "GET"
                val path = directMediaType(url)
                if (path != null) {
                    handler.post { consider(url, method = method) }
                } else {
                    val range = request?.requestHeaders?.get("Range")
                        ?: request?.requestHeaders?.get("range")
                    if (range?.startsWith("bytes=") == true &&
                        !looksLikePageAsset(url)
                    ) {
                        handler.post { consider(url, fromRange = true, method = method) }
                    }
                }
                return null
            }
        }
        webView.loadUrl(episodeUrl)
        val result = withTimeoutOrNull(45_000) { deferred.await() }
        handler.removeCallbacksAndMessages(null)
        if (result != null) {
            currentOnResolved(result)
        } else {
            currentOnError("未能解析视频源，请换一个片源或剧集")
        }
    }

    Box(Modifier.size(1.dp)) {
        // 给页面一个正常手机视口，但透明且不占布局，避免部分站点因 1x1 视口不初始化播放器。
        AndroidView(
            factory = { webView },
            modifier = Modifier
                .requiredSize(360.dp, 640.dp)
                .alpha(0f),
        )
    }
}

private fun normalizeMediaUrl(url: String): String {
    val value = url.trim()
    return when {
        value.startsWith("//") -> "https:$value"
        value.startsWith("http://", ignoreCase = true) ||
            value.startsWith("https://", ignoreCase = true) -> value
        else -> ""
    }
}

private fun isAdUrl(url: String): Boolean {
    val lower = url.lowercase()
    return lower.contains("googleads") || lower.contains("googlesyndication") ||
        lower.contains("doubleclick") || lower.contains("adtrafficquality") ||
        lower.contains("prestrain")
}

private fun looksLikePageAsset(url: String): Boolean {
    val path = runCatching { Uri.parse(url).path?.lowercase().orEmpty() }.getOrDefault("")
    return path.endsWith(".js") || path.endsWith(".css") || path.endsWith(".html") ||
        path.endsWith(".json") || path.endsWith(".png") || path.endsWith(".jpg") ||
        path.endsWith(".jpeg") || path.endsWith(".gif") || path.endsWith(".svg") ||
        path.endsWith(".woff") || path.endsWith(".woff2") || path.endsWith(".wasm")
}

/** 返回 hls / mp4 / null。 */
private fun directMediaType(url: String): String? {
    val value = normalizeMediaUrl(url)
    if (value.isBlank()) return null
    val path = runCatching { Uri.parse(value).path?.lowercase().orEmpty() }.getOrDefault("")
    return when {
        path.endsWith(".m3u8") -> "hls"
        path.endsWith(".mp4") -> "mp4"
        else -> null
    }
}

/**
 * 旧解析器常见形态：iframe src 是播放页，query 里带着经过编码的真实 m3u8/mp4。
 * 例如 https://player/?url=https%3A%2F%2Fcdn%2Fvideo.m3u8。
 */
private fun decodeNestedVideo(url: String): String? {
    var decoded = url
    repeat(2) {
        val next = runCatching { URLDecoder.decode(decoded, "UTF-8") }.getOrDefault(decoded)
        if (next == decoded) return@repeat
        decoded = next
    }
    val uri = runCatching { Uri.parse(decoded) }.getOrNull() ?: return null
    for (name in uri.queryParameterNames) {
        val raw = uri.getQueryParameter(name).orEmpty()
        if (raw.isBlank()) continue
        val candidates = listOf(
            raw,
            runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw),
        )
        for (candidate in candidates) {
            val fixed = normalizeMediaUrl(candidate)
            if (fixed.isNotBlank() && directMediaType(fixed) != null) return fixed
        }
    }
    return null
}

/** 把 m3u8 里面的相对 URI 改成绝对地址，避免本地文件播放时找不到分片。 */
private fun writeLocalPlaylist(body: String, baseUrl: String, cacheDir: File): String? {
    if (body.length > 2 * 1024 * 1024) return null
    val base = runCatching { URI(baseUrl) }.getOrNull() ?: return null
    fun resolve(value: String): String =
        runCatching { base.resolve(value).toString() }.getOrDefault(value)

    val slow = body.lineSequence().joinToString("\n") { line ->
        val trimmed = line.trim()
        when {
            trimmed.isBlank() -> line
            trimmed.startsWith("#") -> {
                line.replace(Regex("URI=\"([^\"]+)\"")) { match ->
                    "URI=\"" + resolve(match.groupValues[1]) + "\""
                }
            }
            else -> resolve(trimmed)
        }
    }
    val hash = MessageDigest.getInstance("MD5")
        .digest((body + "\n" + baseUrl).toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it.toInt() and 255) }
    val dir = File(cacheDir, "anime_m3u8").apply { mkdirs() }
    val file = File(dir, "playlist_$hash.m3u8")
    runCatching { file.writeText(slow, Charsets.UTF_8) }.getOrNull() ?: return null
    return file.toURI().toString()
}

private const val HOOK_JS = """
(function () {
  if (window.__yuefanHooked) return;
  window.__yuefanHooked = true;
  function isAd(u) {
    var s = String(u || '').toLowerCase();
    return s.indexOf('googleads') >= 0 || s.indexOf('googlesyndication') >= 0 ||
      s.indexOf('doubleclick') >= 0 || s.indexOf('adtrafficquality') >= 0 ||
      s.indexOf('prestrain') >= 0;
  }
  function absolute(u) {
    try {
      var s = String(u || '');
      if (!s) return '';
      if (s.indexOf('blob:') === 0 || s.indexOf('data:') === 0) return '';
      if (s.indexOf('http') !== 0 && s.indexOf('//') !== 0) {
        s = new URL(s, window.location.href).href;
      }
      return s;
    } catch (e) { return ''; }
  }
  function isMedia(u) {
    var s = String(u || '').toLowerCase();
    return s.indexOf('.m3u8') >= 0 || s.indexOf('.mp4') >= 0;
  }
  function report(u, method, body) {
    try {
      var s = absolute(u);
      if (!s || isAd(s)) return;
      window.YuefanBox.onVideo(s, method || 'GET', body ? String(body) : '');
    } catch (e) {}
  }

  var fetchMethods = new WeakMap();
  try {
    var oldFetch = window.fetch;
    if (oldFetch) {
      window.fetch = function (input, init) {
        var url = typeof input === 'string' ? input : (input && input.url);
        var method = String((init && init.method) || (input && input.method) || 'GET').toUpperCase();
        if (isMedia(url)) report(url, method, '');
        return oldFetch.apply(this, arguments).then(function (resp) {
          try {
            fetchMethods.set(resp, method);
            var ct = resp.headers ? String(resp.headers.get('content-type') || '') : '';
            if (ct && (ct.toLowerCase().indexOf('mpegurl') >= 0 || ct.toLowerCase().indexOf('video/') >= 0)) {
              report(resp.url || url, method, '');
            }
          } catch (e) {}
          return resp;
        });
      };
    }
  } catch (e) {}

  try {
    if (window.Response && window.Response.prototype && window.Response.prototype.text) {
      var oldText = window.Response.prototype.text;
      window.Response.prototype.text = function () {
        var self = this;
        return oldText.call(this).then(function (text) {
          try {
            if (text && String(text).trim().indexOf('#EXTM3U') === 0) {
              report(self.url, fetchMethods.get(self) || 'GET', text);
            }
          } catch (e) {}
          return text;
        });
      };
    }
  } catch (e) {}

  try {
    var oldOpen = XMLHttpRequest.prototype.open;
    XMLHttpRequest.prototype.open = function (method, url) {
      this.__yuefanUrl = url;
      this.__yuefanMethod = String(method || 'GET').toUpperCase();
      return oldOpen.apply(this, arguments);
    };
    var oldSend = XMLHttpRequest.prototype.send;
    XMLHttpRequest.prototype.send = function () {
      this.addEventListener('load', function () {
        try {
          var url = this.responseURL || this.__yuefanUrl;
          var method = this.__yuefanMethod || 'GET';
          var text = '';
          try {
            if (!this.responseType || this.responseType === 'text') text = this.responseText || '';
          } catch (e) {}
          if (text.trim().indexOf('#EXTM3U') === 0) {
            report(url, method, text);
          } else if (isMedia(url)) {
            report(url, method, '');
          }
        } catch (e) {}
      });
      return oldSend.apply(this, arguments);
    };
  } catch (e) {}

  function scanVideos() {
    try {
      var vids = document.querySelectorAll('video');
      for (var i = 0; i < vids.length; i++) {
        var v = vids[i];
        if (v.src && v.src.indexOf('http') === 0) report(v.src, 'GET', '');
        var ss = v.querySelectorAll('source');
        for (var j = 0; j < ss.length; j++) if (ss[j].src) report(ss[j].src, 'GET', '');
      }
    } catch (e) {}
    try {
      var iframes = document.querySelectorAll('iframe');
      for (var k = 0; k < iframes.length; k++) {
        try {
          var src = iframes[k].getAttribute('src');
          if (src) report(src, 'GET', '');
          var w = iframes[k].contentWindow;
          if (!w) continue;
          var vs = w.document.querySelectorAll('video');
          for (var m = 0; m < vs.length; m++) if (vs[m].src) report(vs[m].src, 'GET', '');
        } catch (e) {}
      }
    } catch (e) {}
  }
  setInterval(scanVideos, 1200);
  scanVideos();
})();
"""

private const val SCAN_JS = """
(function () {
  try {
    var entries = performance.getEntriesByType('resource') || [];
    for (var i = 0; i < entries.length; i++) {
      var n = entries[i].name || '';
      var s = n.toLowerCase();
      if (s.indexOf('.m3u8') >= 0 || s.indexOf('.mp4') >= 0) window.YuefanBox.onVideo(n, 'GET', '');
    }
  } catch (e) {}
  try {
    var vids = document.querySelectorAll('video');
    for (var j = 0; j < vids.length; j++) {
      var v = vids[j];
      if (v.src && v.src.indexOf('http') === 0) window.YuefanBox.onVideo(v.src, 'GET', '');
      var ss = v.querySelectorAll('source');
      for (var k = 0; k < ss.length; k++) if (ss[k].src) window.YuefanBox.onVideo(ss[k].src, 'GET', '');
    }
  } catch (e) {}
})();
"""
