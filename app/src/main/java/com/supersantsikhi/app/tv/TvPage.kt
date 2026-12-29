package com.supersantsikhi.app.tv

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader

/** The big-screen page, bundled in the app so it needs no internet. [onGone] is called if Android drops the page. */
@SuppressLint("SetJavaScriptEnabled", "ViewConstructor")
class TvPage(context: Context, private val snapshot: () -> String?, private val onGone: () -> Unit) : WebView(context) {
    private var loaded = false

    init {
        val files = WebViewAssetLoader.Builder().addPathHandler("/", WebViewAssetLoader.AssetsPathHandler(context)).build()
        setBackgroundColor(Color.BLACK)
        isFocusable = false
        settings.javaScriptEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.allowFileAccess = false
        webViewClient = object : WebViewClient() {
            // Only the page's own files may run, whatever a picture says.
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest) = files.shouldInterceptRequest(request.url)?.apply {
                responseHeaders = (responseHeaders ?: emptyMap()) + ("Content-Security-Policy" to "default-src 'self'; style-src 'self' 'unsafe-inline'")
            }
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean { onGone(); return true }
            override fun onPageFinished(view: WebView, url: String) { loaded = true; snapshot()?.let(::show) }
        }
        loadUrl("https://${WebViewAssetLoader.DEFAULT_DOMAIN}/index.html?local=1")
    }

    fun show(json: String) { if (loaded) evaluateJavascript("SuperSant.show($json)", null) }

    override fun destroy() { loaded = false; super.destroy() }
}
