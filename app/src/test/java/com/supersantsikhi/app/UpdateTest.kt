package com.supersantsikhi.app

import android.app.Application
import android.content.pm.PackageInstaller
import android.provider.Settings
import androidx.activity.compose.setContent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.supersantsikhi.app.data.Updater
import com.supersantsikhi.app.data.Updater.State
import com.supersantsikhi.app.tv.Sweep
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.net.InetSocketAddress
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** A small web server plays the part of the public repository. */
@OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class, ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class) @Config(sdk = [36], qualifiers = "w412dp-h892dp-420dpi")
class UpdateTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<Application>()
    private val apk = ByteArray(3_000_000) { (it * 31).toByte() }
    private var served = apk
    private var version = 999
    private var address = "supersant.apk"
    private val gate = CountDownLatch(1)
    @Volatile private var fetched = 0
    private lateinit var server: HttpServer
    private val real = Updater.source
    private val doors = Sweep.ports
    private val sessions = java.util.concurrent.CopyOnWriteArrayList<String?>()

    /** Android's side of it. The simulator closes each session at once, so note down what is handed over. */
    private fun listen() = app.packageManager.packageInstaller.registerSessionCallback(object : PackageInstaller.SessionCallback() {
        override fun onCreated(id: Int) { sessions += app.packageManager.packageInstaller.getSessionInfo(id)?.appPackageName }
        override fun onBadgingChanged(id: Int) {}
        override fun onActiveChanged(id: Int, active: Boolean) {}
        override fun onProgressChanged(id: Int, progress: Float) {}
        override fun onFinished(id: Int, success: Boolean) {}
    }, android.os.Handler(android.os.Looper.getMainLooper()))

    @Before fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = Executors.newCachedThreadPool { Thread(it).apply { isDaemon = true } }
        val sum = MessageDigest.getInstance("SHA-256").digest(apk).joinToString("") { "%02x".format(it) }
        fun serve(path: String, body: () -> ByteArray) = server.createContext(path) { x -> val b = body(); x.sendResponseHeaders(200, b.size.toLong()); runCatching { x.responseBody.use { it.write(b) } } }
        serve("/latest.json") { """{"versionCode": $version, "versionName": "9.9", "news": "Two new heroes, and forty more questions about Sikh history", "apk": "$address", "size": ${apk.size}, "sha256": "$sum"}""".toByteArray() }
        serve("/supersant.apk") { fetched++; gate.await(20, TimeUnit.SECONDS); served }
        server.start()
        Updater.source = "http://127.0.0.1:${server.address.port}/latest.json"
        allow(true); listen(); Sweep.ports = emptyList() // other tests are using the TV door
    }
    @After fun tearDown() { gate.countDown(); server.stop(0); Updater.source = real; Sweep.ports = doors }

    private fun allow(yes: Boolean) { if (android.os.Build.VERSION.SDK_INT >= 26) shadowOf(app.packageManager).setCanRequestPackageInstalls(yes) }
    private fun until(what: String, why: () -> Any? = { "" }, done: () -> Boolean) {
        val end = System.currentTimeMillis() + 20_000
        while (!done()) { assertTrue("waited too long: $what ${why()}", System.currentTimeMillis() < end); ShadowLooper.idleMainLooper(); Thread.sleep(10) }
    }
    private fun updater(from: String = Updater.source) = Updater(app, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate), from)
    private fun found() = updater().also { u -> u.check(); until("found") { u.state is State.Found } }
    private fun quiet(u: Updater) { u.check(); Thread.sleep(400); ShadowLooper.idleMainLooper(); assertEquals(State.None, u.state) }

    @Test @Config(sdk = [36, 24]) fun offeredFetchedWholeAndHandedToAndroid() {
        gate.countDown(); val u = found()
        assertEquals("nothing is downloaded before being asked", 0, fetched)
        u.fetch(); until("ready") { u.state is State.Ready }
        assertTrue((u.state as State.Ready).file.readBytes().contentEquals(apk))
        u.install(); until("handed over") { sessions.isNotEmpty() }
        assertEquals(app.packageName, sessions.single())
    }

    @Test fun quietWhenNothingIsNewerOrThereIsNoInternet() {
        val now = app.packageManager.getPackageInfo(app.packageName, 0).longVersionCode.toInt()
        for (v in listOf(now, now - 1)) { version = v; quiet(updater()) }
        version = 999; gate.countDown()
        for (nowhere in listOf("", "http://127.0.0.1:1/latest.json", Updater.source.replace("latest", "nothing"), Updater.source.replace("latest.json", "supersant.apk"))) quiet(updater(nowhere))
        address = "http://example.com/other.apk"; quiet(updater()) // only from the place it was announced
    }

    @Test fun aDamagedDownloadIsNeverInstalled() {
        gate.countDown()
        for (bad in listOf(apk.copyOf().also { it[1_234_567]++ }, apk.copyOf(1_000_000), apk + 1)) {
            served = bad; val u = found(); u.fetch(); until("failed") { u.state is State.Failed }
            u.install(); assertTrue(u.state is State.Failed)
            served = apk; u.fetch(); until("ready") { u.state is State.Ready }
        }
        assertTrue(sessions.isEmpty())
    }

    @Test fun asksForPermissionFirstAndCarriesOnWhenItComes() {
        gate.countDown(); allow(false); val u = found()
        u.fetch(); assertTrue(u.state is State.NotAllowed); u.returned(); assertTrue(u.state is State.NotAllowed); assertEquals(0, fetched)
        allow(true); u.returned(); until("ready") { u.state is State.Ready }
    }

    @Test fun notNowMeansNotNow() {
        val u = found(); u.later(); u.check(System.currentTimeMillis() + 3_600_000)
        Thread.sleep(400); ShadowLooper.idleMainLooper(); assertEquals(State.None, u.state)
    }

    @Test fun androidsAnswerIsHeard() {
        gate.countDown()
        fun answer(status: Int): State {
            val u = found(); u.fetch(); until("ready") { u.state is State.Ready }; u.install()
            Updater.Answer().onReceive(app, android.content.Intent().putExtra(PackageInstaller.EXTRA_STATUS, status)); return u.state
        }
        assertTrue(answer(PackageInstaller.STATUS_FAILURE_ABORTED) is State.Found)
        assertTrue(answer(PackageInstaller.STATUS_FAILURE_CONFLICT) is State.Failed)
        assertEquals(State.None, answer(PackageInstaller.STATUS_SUCCESS))
    }

    private fun seen(text: String) = rule.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
    private fun wait(what: String, why: () -> Any? = { "" }, done: () -> Boolean) = until(what, why) { rule.waitForIdle(); done() }
    private fun updaterOf(a: MainActivity) = androidx.lifecycle.ViewModelProvider(a)[GameViewModel::class.java].updater
    private fun look(folder: String, n: String) { ShadowLooper.idleMainLooper(600, TimeUnit.MILLISECONDS); rule.waitForIdle(); captureScreenRoboImage("build/shots/$folder/$n.png") }

    /** The whole way through in the real app, by touch or by remote. */
    private fun onScreen(folder: String, press: (String) -> Unit) = ActivityScenario.launch(MainActivity::class.java).use { s ->
        lateinit var u: Updater; s.onActivity { u = updaterOf(it) }
        wait("offer") { seen("New version available") }; look(folder, "40-update")
        allow(false); press("Update"); wait("asks") { seen("One thing first") }; look(folder, "41-update-allow")
        press("Allow"); assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, shadowOf(app).nextStartedActivity.action)
        allow(true); s.onActivity { u.returned() }; wait("fetching") { seen("Getting the new version") }; look(folder, "42-update-fetching")
        press("Play"); wait("levels") { seen("Beginner") } // off to a game while it downloads: the update has to wait
        gate.countDown(); wait("downloaded") { u.state is State.Ready }; look(folder, "43-update-waits"); assertTrue(u.state is State.Ready)
        s.onActivity { it.onBackPressedDispatcher.onBackPressed() }; wait("handed over") { u.state !is State.Ready }
        until("Android's reply") { u.state !is State.Installing } // the simulator answers at once, with a blank
        assertTrue(org.robolectric.shadows.ShadowLog.getLogsForTag("SuperSant").none { it.msg.startsWith("Could not") })
    }
    private fun tap(text: String) { rule.onAllNodes(hasClickAction() and hasText(text)).onFirst().performClick(); rule.waitForIdle() }

    @Test fun onAPhone() = onScreen("phone", ::tap)
    @Test @Config(qualifiers = "w360dp-h640dp-320dpi", fontScale = 1.3f) fun onASmallPhoneWithBigWords() = onScreen("small", ::tap)
    @Test @Config(qualifiers = "w840dp-h390dp-land-320dpi") fun onAPhoneOnItsSide() = onScreen("sideways", ::tap)
    @Test @Config(qualifiers = "w960dp-h540dp-land-television-320dpi-notouch-dpad") fun onTheTvByRemote() {
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
        fun lit(what: String) = rule.onAllNodes(isFocused() and hasText(what)).fetchSemanticsNodes().isNotEmpty()
        fun key(k: Key) { rule.onNode(isFocused()).performKeyInput { pressKey(k) }; rule.waitForIdle() }
        onScreen("tv") { what ->
            wait("something lit") { rule.onAllNodes(isFocused()).fetchSemanticsNodes().isNotEmpty() }
            if (what == "Play") wait("Play lit again") { lit("Play") } else if (!lit(what)) { assertTrue("Play is lit first", lit("Play")); key(Key.DirectionUp); if (!lit(what)) key(Key.DirectionLeft) }
            if (!lit(what)) look("tv", "49-lost"); assertTrue("$what can be reached", lit(what)); key(Key.DirectionCenter)
        }
    }

    @Test fun notNowByTouch() = ActivityScenario.launch(MainActivity::class.java).use {
        wait("offer") { seen("New version available") }
        rule.onNodeWithContentDescription("Not now").performClick(); wait("gone") { !seen("New version available") }
        tap("Play"); wait("levels") { seen("Beginner") }; it.onActivity { a -> a.onBackPressedDispatcher.onBackPressed() }; wait("home") { seen("Trophies") }; assertFalse(seen("New version available"))
    }

    @Test fun theLastWordBeforeItCloses() = ActivityScenario.launch(androidx.activity.ComponentActivity::class.java).use { s ->
        s.onActivity { a -> a.setContent { com.supersantsikhi.app.ui.Sized { com.supersantsikhi.app.ui.Updating {} } } }
        rule.waitForIdle(); assertTrue(seen("Updating SuperSant Sikhi")); look("phone", "44-update-installing")
    }
}
