package com.supersantsikhi.app.tv

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Presentation
import android.content.Context
import android.graphics.Color
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader

/**
 * Fills a second screen (USB-C or HDMI cable, wireless display, or the phone's own screen cast) with the same
 * page the Chromecast runs, instead of mirroring the phone. It is bundled in the app, so it needs no internet.
 */
class DisplayLink(
    private val activity: Activity,
    private val snapshot: () -> String,
    private val onChange: (name: String?) -> Unit,
) : DisplayManager.DisplayListener {
    private val displays = activity.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private var screen: TvPresentation? = null

    fun start() { displays.registerDisplayListener(this, Handler(Looper.getMainLooper())); refresh() }

    fun stop() { displays.unregisterDisplayListener(this); screen?.dismiss(); screen = null; onChange(null) }

    fun send(json: String) { screen?.show(json) }

    private fun refresh() {
        val display = displays.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION).firstOrNull()
        if (display?.displayId == screen?.display?.displayId) return
        screen?.dismiss(); screen = null
        if (display != null) {
            screen = runCatching { TvPresentation(activity, display, snapshot).apply { show() } }.getOrNull()
            screen?.setOnDismissListener { gone -> if (screen === gone) { screen = null; onChange(null) } }
        }
        onChange(if (screen != null) display?.name else null)
    }

    override fun onDisplayAdded(id: Int) = refresh()
    override fun onDisplayRemoved(id: Int) = refresh()
    override fun onDisplayChanged(id: Int) = Unit
}

private class TvPresentation(context: Context, display: Display, private val snapshot: () -> String) :
    Presentation(context, display, android.R.style.Theme_Black_NoTitleBar_Fullscreen) {
    private var web: WebView? = null
    private var loaded = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val files = WebViewAssetLoader.Builder().addPathHandler("/", WebViewAssetLoader.AssetsPathHandler(context)).build()
        web = WebView(context).apply {
            setBackgroundColor(Color.BLACK)
            settings.javaScriptEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.allowFileAccess = false
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest) = files.shouldInterceptRequest(request.url)
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
                // If Android runs short of memory and drops the page, close the TV picture and let the game go on.
                override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean { dismiss(); return true }
                override fun onPageFinished(view: WebView, url: String) { loaded = true; show(snapshot()) }
            }
            loadUrl("https://${WebViewAssetLoader.DEFAULT_DOMAIN}/index.html?local=1")
        }
        setContentView(web!!)
    }

    fun show(json: String) { if (loaded) web?.evaluateJavascript("SuperSant.show($json)", null) }

    override fun onStop() { web?.destroy(); web = null; loaded = false; super.onStop() }
}
