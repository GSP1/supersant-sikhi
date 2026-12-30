package com.supersantsikhi.app.data

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import androidx.core.content.pm.PackageInfoCompat
import com.supersantsikhi.app.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Finds and installs new versions, for as long as the app is passed around by hand and not through the Play Store.
 *
 * The public repository holds latest.json beside the APK. The app only reads those two files and sends nothing about
 * itself. Android refuses an update that is not signed with the same key as the app already installed.
 */
class Updater(private val context: Context, private val scope: CoroutineScope, private val address: String = source) {

    data class Version(val code: Long, val name: String, val news: String, val apk: URL, val size: Long, val sha256: String)

    sealed interface State {
        data object None : State
        data class Found(val version: Version) : State
        /** Android wants to be told once that this app may install things. */
        data class NotAllowed(val version: Version) : State
        /** [part] goes from 0 to 1. */
        data class Fetching(val version: Version, val part: Float) : State
        /** Downloaded, and waiting for the home screen: a game is never interrupted. */
        data class Ready(val version: Version, val file: File) : State
        data class Installing(val version: Version) : State
        data class Failed(val version: Version) : State
    }

    var state by mutableStateOf<State>(State.None)
        private set

    private val folder = File(context.cacheDir, "update")
    private val installed = PackageInfoCompat.getLongVersionCode(context.packageManager.getPackageInfo(context.packageName, 0))
    private var checked = 0L
    private var refused = 0L

    /** Looks for a newer version. Says nothing when there is none, or no internet. */
    fun check(now: Long = System.currentTimeMillis()) {
        if (address.isEmpty() || state !is State.None || now - checked in 0 until EVERY) return
        checked = now
        scope.launch {
            val latest = withContext(Dispatchers.IO) {
                folder.deleteRecursively() // left from last time
                try { read() } catch (e: Exception) { Log.i(TAG, "No news of updates: $e"); null }
            }
            if (latest != null && latest.code > installed && latest.code != refused && state is State.None) state = State.Found(latest)
        }
    }

    private fun read(): Version {
        val base = URL(address)
        val json = JSONObject(open(base).use { it.readBytes().decodeToString() })
        val apk = URL(base, json.getString("apk"))
        if (apk.protocol != base.protocol || apk.host != base.host) throw IOException("Will not download from $apk")
        return Version(json.getLong("versionCode"), json.getString("versionName"), json.optString("news"), apk, json.getLong("size"), json.getString("sha256"))
    }

    private fun open(url: URL) = (url.openConnection() as HttpURLConnection).run {
        connectTimeout = 10_000
        readTimeout = 20_000
        useCaches = false
        if (responseCode != 200) { disconnect(); throw IOException("$responseCode from $url") }
        inputStream
    }

    /** Not now: this version is not mentioned again until the app is next started. */
    fun later() {
        version()?.let { refused = it.code }
        state = State.None
    }

    private fun version() = when (val s = state) {
        is State.Found -> s.version
        is State.NotAllowed -> s.version
        is State.Failed -> s.version
        is State.Installing -> s.version
        else -> null
    }

    // Before Android 8 there is one switch for the whole phone, and the installer itself asks about it.
    private fun allowed() = Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()

    /** Back from the settings screen, perhaps with permission. */
    fun returned() { if (state is State.NotAllowed && allowed()) fetch() }

    fun fetch() {
        val v = version() ?: return
        if (!allowed()) { state = State.NotAllowed(v); return }
        state = State.Fetching(v, 0f)
        scope.launch {
            state = try {
                State.Ready(v, withContext(Dispatchers.IO) { download(v) })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Could not download the update", e)
                State.Failed(v)
            }
        }
    }

    private suspend fun download(v: Version): File {
        folder.mkdirs()
        val file = File(folder, "supersant.apk")
        val sum = MessageDigest.getInstance("SHA-256")
        var done = 0L
        var shown = 0L
        open(v.apk).use { from ->
            file.outputStream().use { to ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = from.read(buffer)
                    if (n < 0) break
                    to.write(buffer, 0, n)
                    sum.update(buffer, 0, n)
                    done += n
                    if (done > v.size) throw IOException("Longer than it should be")
                    if (done - shown > v.size / 50) {
                        shown = done
                        withContext(Dispatchers.Main) { state = State.Fetching(v, done / v.size.toFloat()) }
                    }
                }
            }
        }
        val got = sum.digest().joinToString("") { "%02x".format(it) }
        if (!got.equals(v.sha256, ignoreCase = true)) { file.delete(); throw IOException("Not the file that was promised") }
        return file
    }

    /** Hands the download to Android, which closes the app, swaps it and keeps everything saved in it. */
    fun install() {
        val s = state as? State.Ready ?: return
        state = State.Installing(s.version)
        waiting = this
        scope.launch {
            try { withContext(Dispatchers.IO) { hand(s.file) } } catch (e: CancellationException) { throw e } catch (e: Exception) {
                Log.e(TAG, "Could not install the update", e)
                state = State.Failed(s.version)
            }
        }
    }

    private fun hand(file: File) {
        val installer = context.packageManager.packageInstaller
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(file.length())
            // An app may update itself without a second question from Android 12 on.
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("supersant", 0, file.length()).use { out ->
                file.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            // Android writes its answer into this intent, so it has to be a mutable one. It can only reach our own receiver.
            val mutable = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            val answer = PendingIntent.getBroadcast(context, id, Intent(context, Answer::class.java), PendingIntent.FLAG_UPDATE_CURRENT or mutable)
            session.commit(answer.intentSender)
        }
    }

    private fun answered(status: Int) {
        val v = version() ?: return
        state = when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> return
            PackageInstaller.STATUS_SUCCESS -> State.None
            PackageInstaller.STATUS_FAILURE_ABORTED -> State.Found(v) // they said no
            else -> State.Failed(v)
        }
    }

    /** The game has been closed. */
    fun stop() { if (waiting === this) waiting = null }

    class Answer : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            var status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
            if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                val ask = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                if (runCatching { context.startActivity(ask!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isFailure) status = PackageInstaller.STATUS_FAILURE
            } else if (status != PackageInstaller.STATUS_SUCCESS) Log.e(TAG, "Update refused: ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}")
            waiting?.answered(status)
        }
    }

    companion object {
        /** Where the newest version is announced. Empty in debug builds. Tests point it at themselves. */
        internal var source = BuildConfig.UPDATES
        private var waiting: Updater? = null
        private const val TAG = "SuperSant"
        private const val EVERY = 30 * 60_000L
    }
}
