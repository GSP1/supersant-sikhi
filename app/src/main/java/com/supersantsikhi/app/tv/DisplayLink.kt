package com.supersantsikhi.app.tv

import android.app.Activity
import android.app.Presentation
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Display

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
    private var page: TvPage? = null

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        // If Android runs short of memory and drops the page, close the TV picture and let the game go on.
        page = TvPage(context, snapshot) { dismiss() }.also(::setContentView)
    }

    fun show(json: String) { page?.show(json) }

    override fun onStop() { page?.destroy(); page = null; super.onStop() }
}
