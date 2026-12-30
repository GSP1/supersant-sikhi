package com.supersantsikhi.app

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.supersantsikhi.app.data.Settings
import com.supersantsikhi.app.game.*
import com.supersantsikhi.app.tv.TvClient
import com.supersantsikhi.app.tv.TvServer
import com.supersantsikhi.app.tv.TvState
import com.supersantsikhi.app.ui.App
import com.supersantsikhi.app.ui.TvActions
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.DataOutputStream
import java.net.InetAddress
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** The phone and the TV really talking, over a real socket. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [36])
class WifiTest {
    private val got = LinkedBlockingQueue<String>()
    private val server = TvServer { got += it ?: "gone" }
    private val here = InetAddress.getLoopbackAddress()
    @Volatile private var goodbye = false
    private fun take() = got.poll(5, TimeUnit.SECONDS) ?: "nothing"
    private fun lobby(n: Int) = TvState.lobby(Settings(), n, "tap")
    private fun join(down: CountDownLatch = CountDownLatch(1)): TvClient {
        val up = CountDownLatch(1); val c = TvClient(listOf(here), server.port, up::countDown) { goodbye = it; down.countDown() }
        assertTrue(up.await(5, TimeUnit.SECONDS)); return c
    }

    @Test fun picturesArriveInOrderAndGoodbyeIsNoticed() {
        val down = CountDownLatch(1); val c = join(down)
        repeat(50) { c.send(lobby(it)) }
        repeat(50) { assertEquals(it, JSONObject(take()).getInt("cueId")) }
        c.close(); assertEquals("gone", take()); assertTrue(down.await(5, TimeUnit.SECONDS)); server.close()
    }
    @Test fun theTvCanSendThePhoneAway() {
        val down = CountDownLatch(1); val c = join(down); c.send(lobby(1)); take()
        server.sendAway(); assertTrue(down.await(8, TimeUnit.SECONDS)); assertTrue(goodbye); assertEquals("gone", take()); server.close()
    }
    @Test fun theNewestPhoneTakesOver() {
        val down = CountDownLatch(1); val a = join(down); a.send(lobby(1)); take()
        val b = join(); b.send(lobby(2)); assertTrue(down.await(8, TimeUnit.SECONDS)); assertTrue(goodbye)
        assertEquals(2, JSONObject(take()).getInt("cueId")); b.send(lobby(3)); assertEquals(3, JSONObject(take()).getInt("cueId")); server.close()
    }
    @Test fun nobodyIsHome() {
        val port = server.port; server.close(); val down = CountDownLatch(1)
        TvClient(listOf(here), port, { fail("connected") }) { down.countDown() }; assertTrue(down.await(8, TimeUnit.SECONDS))
    }
    @Test fun strangersAreTurnedAway() {
        for (bad in listOf("hello", "{}", "{\"v\":1}", "{\"v\":2,\"screen\":\"lobby\"}")) assertNull(bad, TvServer.clean(bad))
        // Nothing after the picture may ride along into the page.
        val sly = TvServer.clean("{\"v\":1,\"screen\":\"lobby\"});alert(1);({}"); assertFalse(sly.orEmpty().contains("alert"))
        Socket(here, server.port).use { s -> DataOutputStream(s.getOutputStream()).apply { writeInt(900_000_000); flush() }; Thread.sleep(300) }
        assertTrue(got.isEmpty())
        val c = join(); c.send(lobby(7)); assertEquals(7, JSONObject(take()).getInt("cueId")); server.close()
    }
}

/** Plays on a TV with nothing but the arrows and OK. */
@OptIn(ExperimentalTestApi::class, com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class) @Config(sdk = [36], qualifiers = "w960dp-h540dp-land-television-320dpi-notouch-dpad")
class RemoteTest {
    init { InstrumentationRegistry.getInstrumentation().setInTouchMode(false) }
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private lateinit var vm: GameViewModel
    private val g get() = vm.ui.value.game!!

    @Before fun open() {
        vm = GameViewModel(ApplicationProvider.getApplicationContext<Application>()); vm.front(true)
        rule.setContent { App(vm, TvActions(false, {}, {}, {})) }; rule.waitForIdle()
    }
    private fun key(a: Key, b: Key? = null) = listOfNotNull(a, b).forEach { k -> rule.onNode(isFocused()).performKeyInput { pressKey(k) }; rule.waitForIdle() }
    private fun ok() = key(Key.DirectionCenter)
    private fun pause(ms: Long) { ShadowLooper.idleMainLooper(ms, TimeUnit.MILLISECONDS); rule.waitForIdle() }
    private fun lit(what: String) = rule.onNode(isFocused() and (hasText(what, substring = true) or hasContentDescription(what, substring = true))).assertExists("$what should be lit")
    private fun look(n: String) = captureScreenRoboImage("build/shots/tv/$n.png")

    @Test fun aWholeClimbByRemote() {
        lit("Play"); look("30-home"); ok(); lit("Beginner"); key(Key.DirectionDown); lit("Easy"); look("31-levels"); ok()
        repeat(5) { n ->
            lit("A, ")
            when (g.asked.correct) { 1 -> key(Key.DirectionRight); 2 -> key(Key.DirectionDown); 3 -> key(Key.DirectionDown, Key.DirectionRight) }
            lit("${"ABCD"[g.asked.correct]}, "); if (n == 0) look("32-answer"); ok(); lit("Lock it in"); if (n == 0) look("33-lock"); ok(); assertEquals(Phase.LOCKED, g.phase); pause(3500)
            assertTrue(g.wasRight); lit("Next question"); ok()
        }
        assertEquals(Phase.MILESTONE, g.phase); lit("Keep climbing"); ok(); lit("A, ")
    }

    @Test fun lifelinesAndBackToTheAnswers() {
        ok(); key(Key.DirectionDown, Key.DirectionDown); lit("Medium"); ok(); lit("A, ")
        key(Key.DirectionUp); if (rule.onAllNodes(isFocused() and hasContentDescription("Swap it")).fetchSemanticsNodes().isNotEmpty()) key(Key.DirectionLeft); lit("Ask Bibi Ji"); look("34-lifeline"); ok(); assertNotNull(g.bibi)
        rule.onNode(isFocused()).assert(hasContentDescription("A, ", substring = true))
        key(Key.DirectionUp); if (rule.onAllNodes(isFocused() and hasContentDescription("Swap it")).fetchSemanticsNodes().isEmpty()) key(Key.DirectionRight); lit("Swap it")
        ok(); lit("A, ")
    }

    @Test fun familyGameByRemote() {
        key(Key.DirectionDown); lit("Family game"); ok(); lit("Start"); look("35-family"); ok(); lit("We're ready"); ok(); lit("A, "); ok(); lit("Lock it in"); ok(); pause(3500); lit("Next team"); ok(); lit("We're ready")
        assertEquals(1, g.turn)
    }

    @Test fun aRetryStartsAgainAtAnOpenAnswer() {
        ok(); ok(); val wrong = (0..3).first { it != g.asked.correct }
        if (wrong == 1) key(Key.DirectionRight); ok(); ok(); pause(3500)
        assertEquals(Phase.ASKING, g.phase); lit("${"ABCD"[(0..3).first { it !in g.removed }]}, ")
    }
}

/** The app itself, started as a TV: a phone's picture takes the screen, and gives it back. */
@RunWith(RobolectricTestRunner::class)
class StartTest {
    private val app get() = ApplicationProvider.getApplicationContext<Application>()
    private fun page(a: MainActivity) = MainActivity::class.java.getDeclaredField("page").apply { isAccessible = true }.get(a)

    @Test @Config(sdk = [36], qualifiers = "w960dp-h540dp-land-television-320dpi-notouch-dpad") fun onTheTv() {
        org.robolectric.Shadows.shadowOf(app.packageManager).setSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK, true)
        androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java).use { s ->
            val picture = MainActivity::class.java.getDeclaredMethod("guestPicture", String::class.java).apply { isAccessible = true }
            s.onActivity { assertNull(page(it)); picture.invoke(it, TvState.lobby(Settings())) }
            ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS); s.onActivity { assertNotNull(page(it)); picture.invoke(it, null) }
            ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS); s.onActivity { assertNull(page(it)) }
        }
        val launcher = android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_LEANBACK_LAUNCHER).setPackage(app.packageName)
        assertEquals(1, app.packageManager.queryIntentActivities(launcher, 0).size)
    }

    @Test @Config(sdk = [36, 24], qualifiers = "w412dp-h892dp-420dpi") fun onAPhone() {
        androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java).use { s -> ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS); s.recreate(); s.onActivity { assertNull(page(it)) } }
    }
}
