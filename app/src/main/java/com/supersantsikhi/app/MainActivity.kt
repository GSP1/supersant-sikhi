package com.supersantsikhi.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.mediarouter.app.MediaRouteChooserDialog
import androidx.mediarouter.media.MediaRouteSelector
import com.google.android.gms.cast.CastMediaControlIntent
import com.supersantsikhi.app.tv.CastLink
import com.supersantsikhi.app.tv.DisplayLink
import com.supersantsikhi.app.ui.App
import com.supersantsikhi.app.ui.TvActions

class MainActivity : AppCompatActivity() {
    private val vm: GameViewModel by viewModels()
    private lateinit var cast: CastLink
    private lateinit var display: DisplayLink

    // Android 17 asks before an app may look for devices on the home network. If the answer is no,
    // the chooser still opens: Google Play services can offer the TVs it already knows about.
    private val nearby = registerForActivityResult(ActivityResultContracts.RequestPermission()) { chooseTv() }

    override fun onCreate(state: Bundle?) {
        installSplashScreen()
        super.onCreate(state)
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        cast = CastLink(this, vm::picture, vm::castChanged)
        display = DisplayLink(this, vm::picture, vm::displayChanged)
        vm.toTv = { cast.send(it); display.send(it) }
        cast.start()
        val tv = TvActions(CastLink.available(this), ::findTv, ::openDisplaySettings) { cast.disconnect(); display.stop() }
        setContent { App(vm, tv) }
    }

    override fun onStart() { super.onStart(); display.start() }
    override fun onStop() { display.stop(); super.onStop() }
    override fun onResume() { super.onResume(); vm.front(true) }
    override fun onPause() { vm.front(false); super.onPause() }
    override fun onDestroy() { vm.toTv = {}; cast.stop(); super.onDestroy() }

    private fun findTv() {
        val ask = Build.VERSION.SDK_INT >= 37 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED
        if (ask) nearby.launch(Manifest.permission.ACCESS_LOCAL_NETWORK) else chooseTv()
    }

    private fun chooseTv() {
        if (isFinishing) return
        MediaRouteChooserDialog(this).apply {
            routeSelector = MediaRouteSelector.Builder().addControlCategory(CastMediaControlIntent.categoryForCast(BuildConfig.CAST_APP_ID)).build()
        }.show()
    }

    private fun openDisplaySettings() {
        // Phone makers name this screen differently, so fall back to the general display page.
        for (page in listOf("android.settings.CAST_SETTINGS", Settings.ACTION_DISPLAY_SETTINGS)) {
            if (runCatching { startActivity(Intent(page)) }.isSuccess) return
        }
    }
}
