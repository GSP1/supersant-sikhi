package com.supersantsikhi.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.mediarouter.app.MediaRouteChooserDialog
import androidx.mediarouter.media.MediaRouteSelector
import com.google.android.gms.cast.CastMediaControlIntent
import com.supersantsikhi.app.tv.CastLink
import com.supersantsikhi.app.tv.DisplayLink
import com.supersantsikhi.app.tv.TvHost
import com.supersantsikhi.app.tv.TvPage
import com.supersantsikhi.app.tv.WifiLink
import com.supersantsikhi.app.ui.App
import com.supersantsikhi.app.ui.TvActions
import com.supersantsikhi.app.ui.isTv

class MainActivity : AppCompatActivity() {
    private val vm: GameViewModel by viewModels()
    private lateinit var cast: CastLink
    private lateinit var display: DisplayLink
    private lateinit var wifi: WifiLink

    // On a Google TV the app waits for a phone, and hands it the whole screen when one arrives.
    private val onTv by lazy { isTv() }
    private lateinit var host: TvHost
    private var guest by mutableStateOf(false)
    private var picture: String? = null
    private var page: TvPage? = null

    // Android 17 asks before an app may look for devices on the home network. If the answer is no, the
    // sheet says so and offers the settings page, because Android will not ask twice.
    private var afterAsking: () -> Unit = {}
    private val nearby = registerForActivityResult(ActivityResultContracts.RequestPermission()) { afterAsking() }

    override fun onCreate(state: Bundle?) {
        installSplashScreen()
        super.onCreate(state)
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        cast = CastLink(this, vm::picture, vm::castChanged)
        display = DisplayLink(this, vm::picture, vm::displayChanged)
        wifi = WifiLink(this, vm::picture, vm::wifiChanged)
        host = TvHost(this, ::guestPicture)
        if (!onTv) { vm.toTv = { cast.send(it); wifi.send(it); display.send(it) }; cast.start() }
        val tv = TvActions(
            !onTv && CastLink.available(this), { withNetwork(::chooseTv) }, ::openDisplaySettings, { cast.disconnect(); wifi.leave(); display.stop() },
            wifi.nearby, { withNetwork { if (mayLook()) wifi.look() else wifi.blocked() } }, wifi::stopLooking, wifi::join, wifi::joinNumber, wifi::me, ::openAppSettings,
        )
        setContent {
            val ui by vm.ui.collectAsStateWithLifecycle()
            // Stay awake in a game or while showing on a TV, and let the screen sleep as usual behind the menus.
            val awake = guest || ui.tv != null || ui.screen == Screen.GAME
            LaunchedEffect(awake) { if (awake) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
            if (guest) {
                BackHandler { host.sendAway() }
                // A few TVs have no web view. There the phone is sent home again, and the remote still works.
                AndroidView<View>({ c -> runCatching { TvPage(c, { picture }) { host.sendAway() }.also { page = it } }.getOrElse { host.sendAway(); View(c) } }, Modifier.fillMaxSize(), onRelease = { page?.destroy(); page = null })
            } else App(vm, tv)
        }
    }

    /** A picture from the phone, or null once it has gone. */
    private fun guestPicture(json: String?) {
        picture = json
        if (guest != (json != null)) { guest = json != null; vm.front(!guest && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
        if (json != null) page?.show(json)
    }

    override fun onStart() { super.onStart(); if (onTv) withNetwork(host::start) else display.start() }
    override fun onStop() { if (onTv) host.stop() else display.stop(); wifi.stopLooking(); super.onStop() }
    override fun onResume() { super.onResume(); vm.front(!guest) }
    override fun onPause() { vm.front(false); super.onPause() }
    override fun onDestroy() { vm.toTv = {}; cast.stop(); wifi.leave(); super.onDestroy() }

    private fun mayLook() = Build.VERSION.SDK_INT < 37 || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED

    private var asked = false
    private fun withNetwork(then: () -> Unit) {
        if (Build.VERSION.SDK_INT >= 37 && !asked && !mayLook()) { asked = true; afterAsking = then; nearby.launch(Manifest.permission.ACCESS_LOCAL_NETWORK) } else then()
    }

    private fun chooseTv() {
        if (isFinishing) return
        MediaRouteChooserDialog(this).apply {
            routeSelector = MediaRouteSelector.Builder().addControlCategory(CastMediaControlIntent.categoryForCast(BuildConfig.CAST_APP_ID)).build()
        }.show()
    }

    private fun openAppSettings() { runCatching { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))) } }

    private fun openDisplaySettings() {
        // Phone makers name this screen differently, so fall back to the general display page.
        for (page in listOf("android.settings.CAST_SETTINGS", Settings.ACTION_DISPLAY_SETTINGS)) {
            if (runCatching { startActivity(Intent(page)) }.isSuccess) return
        }
    }
}
