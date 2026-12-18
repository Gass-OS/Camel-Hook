package com.camelos.app

import android.webkit.WebChromeClient
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import android.webkit.ConsoleMessage
import android.util.Log
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.MimeTypeMap
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import java.io.ByteArrayInputStream
import java.io.FileNotFoundException

private val MediaGold = Color(0xFFE6C15A)
private val MediaBackground = Color(0xFF080B14)

@Composable
fun CamelMediaScreen(
    app: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val isRadio = app == "radio"
    val title = if (isRadio) "RADIO GOLD" else "TV GOLD"
    val domain = if (isRadio) "radio.camelos.local" else "tv.camelos.local"

    val assetLoader = remember(app, context) {
        val assets = WebViewAssetLoader.AssetsPathHandler(context)
        WebViewAssetLoader.Builder()
            .setDomain(domain)
            .addPathHandler("/") { path -> assets.handle("$app/$path") }
            .build()
    }

    var activeWebView by remember { mutableStateOf<WebView?>(null) }
    var customView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var loadStatus by remember { mutableStateOf("Starting WebView...") }

    BackHandler(enabled = customView != null) {
        val callback = customViewCallback
        customView?.let { (it.parent as? ViewGroup)?.removeView(it) }
        customView = null
        customViewCallback = null
        callback?.onCustomViewHidden()
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                title,
                color = MediaGold,
                fontSize = 18.sp
            )
            TextButton(onClick = onBack) {
                Text("BACK", color = MediaGold)
            }
        }

        if (loadStatus.isNotBlank()) {
            Text(
                text = loadStatus,
                color = MediaGold,
                fontSize = 11.sp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }

        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            factory = { viewContext ->
                WebView(viewContext).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)

                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        allowFileAccess = false
                        allowContentAccess = false
                        javaScriptCanOpenWindowsAutomatically = false
                        setSupportMultipleWindows(false)
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        cacheMode = WebSettings.LOAD_DEFAULT
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                            Log.e("CamelMedia", "$app JS: ${message.message()} (${message.lineNumber()})")
                            return true
                        }

                        override fun onShowCustomView(
                            view: View?,
                            callback: WebChromeClient.CustomViewCallback?
                        ) {
                            if (view == null) return
                            customView?.let { oldView ->
                                (oldView.parent as? ViewGroup)?.removeView(oldView)
                                customViewCallback?.onCustomViewHidden()
                            }
                            (view.parent as? ViewGroup)?.removeView(view)
                            customViewCallback = callback
                            customView = view
                        }

                        override fun onHideCustomView() {
                            val callback = customViewCallback
                            customView?.let { (it.parent as? ViewGroup)?.removeView(it) }
                            customView = null
                            customViewCallback = null
                            callback?.onCustomViewHidden()
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                            loadStatus = "Loading: $url"
                            Log.i("CamelMedia", "$app page started: $url")
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            Log.i("CamelMedia", "$app page finished: $url")
                            view?.evaluateJavascript("""
                                (function() {
                                    const appHeight = (window.visualViewport?.height || window.innerHeight) + 'px';
                                    document.documentElement.style.setProperty('height', appHeight, 'important');
                                    document.documentElement.style.setProperty('min-height', appHeight, 'important');
                                    document.body.style.setProperty('height', appHeight, 'important');
                                    document.body.style.setProperty('min-height', appHeight, 'important');
                                    const root = document.getElementById('root');
                                    if (root) {
                                        root.style.setProperty('height', appHeight, 'important');
                                        root.style.setProperty('min-height', appHeight, 'important');
                                        root.style.setProperty('overflow-y', 'auto', 'important');
                                        root.style.setProperty('overflow-x', 'hidden', 'important');
                                    }
                                    document.documentElement.style.setProperty('overflow-y', 'auto', 'important');
                                    document.documentElement.style.setProperty('overflow-x', 'hidden', 'important');
                                    document.body.style.setProperty('overflow-y', 'auto', 'important');
                                    document.body.style.setProperty('overflow-x', 'hidden', 'important');
                                    return JSON.stringify({
                                        ready: document.readyState,
                                        title: document.title,
                                        scripts: Array.from(document.scripts).map(s => s.src),
                                        viewport: [innerWidth, innerHeight],
                                        root: (() => {
                                            const e = document.getElementById('root');
                                            if (!e) return null;
                                            const r = e.getBoundingClientRect();
                                            const c = getComputedStyle(e);
                                            return {
                                                rect:[r.x,r.y,r.width,r.height],
                                                computedHeight:c.height,
                                                inlineHeight:e.style.height,
                                                inlineMinHeight:e.style.minHeight,
                                                inlinePriority:e.style.getPropertyPriority('height'),
                                                offsetHeight:e.offsetHeight,
                                                clientHeight:e.clientHeight,
                                                display:c.display,
                                                visibility:c.visibility,
                                                opacity:c.opacity,
                                                html:e.innerHTML.length
                                            };
                                        })(),
                                        firstChild: (() => {
                                            const e = document.getElementById('root')?.firstElementChild;
                                            if (!e) return null;
                                            const r = e.getBoundingClientRect();
                                            const c = getComputedStyle(e);
                                            return {tag:e.tagName,rect:[r.x,r.y,r.width,r.height],display:c.display,visibility:c.visibility,opacity:c.opacity,color:c.color,background:c.backgroundColor,html:e.innerHTML.length};
                                        })(),
                                        body: {width:document.body.scrollWidth,height:document.body.scrollHeight,color:getComputedStyle(document.body).color,background:getComputedStyle(document.body).backgroundColor}
                                    });
                                })()
                            """.trimIndent()) { result ->
                                loadStatus = ""
                                Log.e("CamelMedia", "$app JS TEST: $result")
                            }
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest,
                            error: android.webkit.WebResourceError
                        ) {
                            if (request.isForMainFrame) {
                                loadStatus = "LOAD ERROR: ${error.description} (${error.errorCode})"
                            }
                            Log.e("CamelMedia", "$app load error: ${request.url} ${error.description}")
                        }

                        override fun onReceivedHttpError(
                            view: WebView?,
                            request: WebResourceRequest,
                            response: WebResourceResponse
                        ) {
                            Log.e("CamelMedia", "$app HTTP ${response.statusCode}: ${request.url}")
                            if (request.isForMainFrame) {
                                loadStatus = "HTTP ERROR ${response.statusCode}: ${request.url}"
                            }
                        }

                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest
                        ): WebResourceResponse? {
                            if (request.url.path?.endsWith("registerSW.js") == true) {
                                return WebResourceResponse(
                                    "application/javascript",
                                    "utf-8",
                                    ByteArrayInputStream(ByteArray(0))
                                )
                            }
                            return assetLoader.shouldInterceptRequest(request.url)
                        }
                    }

                    activeWebView = this
                    loadUrl("https://$domain/index.html")
                }
            },
            update = { }
        )
    }

    if (customView != null) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { viewContext ->
                FrameLayout(viewContext).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)
                }
            },
            update = { container ->
                container.removeAllViews()
                customView?.let { videoView ->
                    (videoView.parent as? ViewGroup)?.removeView(videoView)
                    container.addView(
                        videoView,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    )
                }
            }
        )
    }
    }

    DisposableEffect(app) {
        onDispose {
            activeWebView?.apply {
                stopLoading()
                loadUrl("about:blank")
                clearHistory()
                removeAllViews()
                destroy()
            }
            activeWebView = null
        }
    }
}

private class CamelMediaAssetHandler(
    private val context: android.content.Context,
    private val app: String
) : WebViewAssetLoader.PathHandler {

    override fun handle(path: String): WebResourceResponse {
        val safePath = path
            .removePrefix("/")
            .ifBlank { "index.html" }

        if (safePath.split("/").any { it == ".." }) {
            return errorResponse(403, "Forbidden")
        }

        return try {
            val input = context.assets.open("$app/$safePath")
            val extension = safePath.substringAfterLast('.', "").lowercase()

            val mime = MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(extension)
                ?: when (extension) {
                    "webmanifest" -> "application/manifest+json"
                    "m3u8" -> "application/vnd.apple.mpegurl"
                    "m3u" -> "audio/x-mpegurl"
                    "ts" -> "video/mp2t"
                    "wasm" -> "application/wasm"
                    else -> "application/octet-stream"
                }

            val textContent = mime.startsWith("text/") ||
                mime.contains("javascript") ||
                mime.contains("json") ||
                mime.contains("svg")

            WebResourceResponse(
                mime,
                if (textContent) "UTF-8" else null,
                input
            )
        } catch (_: FileNotFoundException) {
            errorResponse(404, "Not Found")
        } catch (_: Exception) {
            errorResponse(500, "Asset Error")
        }
    }

    private fun errorResponse(
        code: Int,
        message: String
    ): WebResourceResponse {
        return WebResourceResponse(
            "text/plain",
            "UTF-8",
            code,
            message,
            emptyMap(),
            ByteArrayInputStream(message.toByteArray())
        )
    }
}
