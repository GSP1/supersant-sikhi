package com.supersantsikhi.app

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.supersantsikhi.app.data.Store
import com.supersantsikhi.app.game.*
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
import java.util.concurrent.TimeUnit

/** Plays the real app by tapping it. */
@OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class) @Config(sdk = [36], qualifiers = "w412dp-h892dp-420dpi")
class FlowTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private lateinit var vm: GameViewModel
    private val app get() = ApplicationProvider.getApplicationContext<Application>()
    private val tvs = false
    private val sent = mutableListOf<String>()

    @Before fun open() {
        vm = GameViewModel(app); vm.toTv = { sent += it }; vm.front(true)
        rule.setContent { App(vm, TvActions(tvs, {}, {}, {})) }
    }
    private fun tap(text: String) { rule.onAllNodes(hasClickAction() and hasText(text, substring = true)).onFirst().performClick(); rule.waitForIdle() }
    private fun press(label: String) { rule.onNode(hasContentDescription(label, substring = true) and hasClickAction()).performClick(); rule.waitForIdle() }
    private fun pause(ms: Long) { ShadowLooper.idleMainLooper(ms, TimeUnit.MILLISECONDS); rule.waitForIdle() }
    private val g get() = vm.ui.value.game!!

    private fun answer(right: Boolean) {
        val i = if (right) g.asked.correct else g.asked.options.indices.first { it != g.asked.correct && it !in g.removed }
        press("${"ABCD"[i]}, "); assertEquals(i, g.selected); tap("Lock it in"); assertEquals(Phase.LOCKED, g.phase); pause(3500)
    }

    @Test fun soloGameFromHomeToTheTrophies() {
        tap("Play"); tap("Easy"); assertEquals(Screen.GAME, vm.ui.value.screen)
        repeat(5) { answer(true); assertEquals(Phase.REVEALED, g.phase); tap("Next question") }
        assertEquals(Phase.MILESTONE, g.phase); tap("Keep climbing"); assertEquals(5, g.index)
        repeat(2) { answer(false); assertEquals(Phase.ASKING, g.phase) }
        answer(false); assertEquals(Phase.REVEALED, g.phase); tap("See how it ended")
        assertEquals(1000, g.points); assertTrue(g.newBest)
        rule.onAllNodesWithText("Play again").assertCountEquals(1); tap("Home"); tap("Trophies")
        rule.onNodeWithText("1,000", substring = true).assertExists(); rule.onNodeWithText("5 of 15 right", substring = true).assertExists()
        val s = Store(app); assertEquals(1, s.trophies.size); assertEquals(5, s.trophies[0].rows); assertTrue(s.seen.size >= 6)
        assertTrue(sent.map { JSONObject(it).getString("screen") }.containsAll(listOf("lobby", "game", "milestone", "result")))
    }

    @Test fun theClockRunsAndStopsWhenAway() {
        tap("Play"); tap("Expert"); val t = g.timeLeft; pause(3000); val t2 = g.timeLeft; assertTrue("$t $t2", t2 in t - 4..t - 2)
        vm.front(false); pause(5000); assertEquals(t2, g.timeLeft)
        vm.front(true); pause(40_000); assertEquals(Phase.REVEALED, g.phase); rule.onNodeWithText("Time's up").assertExists()
    }

    @Test fun familyGameToThePodium() {
        tap("Family game"); tap("Add a team"); press("3 rounds"); tap("Start")
        assertEquals(3, g.teams.size); assertEquals(9, g.total)
        repeat(9) { n -> tap("We're ready"); answer(n % 3 == 0); tap(if (n == 8) "See how it ended" else "Next team") }
        assertEquals(Phase.FINISHED, g.phase); assertEquals(600, g.teams[0].points); rule.onNodeWithText("Shabash, Team Kesri!").assertExists()
        rule.onNode(hasText("Rematch") or hasAnyDescendant(hasText("Rematch")) and hasClickAction()).performClick(); pause(50)
        assertEquals(0, g.index); assertEquals(listOf(0, 0, 0), g.teams.map { it.points })
    }

    @Test fun stoppingKeepsThePoints() {
        tap("Play"); tap("Beginner"); answer(true); tap("Next question")
        press("Leave the game"); captureScreenRoboImage("build/shots/phone/22-leave.png"); tap("Stop and keep points"); assertEquals(Phase.FINISHED, g.phase); assertEquals(100, g.points); assertTrue(g.walked)
        assertEquals(100, Store(app).best(0))
    }

    @Test fun lifelinesByHand() {
        tap("Play"); tap("Medium"); press("Half and Half"); assertEquals(2, g.removed.size)
        press("Ask the Sangat"); assertNotNull(g.poll); press("Ask Bibi Ji"); assertNotNull(g.bibi)
        val q = g.asked; press("Swap it"); assertNotSame(q, g.asked)
        rule.onNode(hasContentDescription("Swap it, used")).assertIsNotEnabled()
    }

    @Test fun settingsAndTvSheet() {
        tap("Settings"); rule.onNodeWithText("Clock").performClick(); assertFalse(Store(app).settings.timer)
        rule.onNodeWithText("Shuffle all questions back in").performScrollTo(); tap("Shuffle all questions back in"); tap("Tap again"); assertEquals(0, vm.ui.value.asked)
        press("Back"); tap("TV"); captureScreenRoboImage("build/shots/phone/21-tv-sheet.png"); rule.onNodeWithText("Cable or wireless display").assertExists(); rule.onNodeWithText("Google TV or Android TV").assertExists(); rule.onNodeWithText("Chromecast").assertDoesNotExist()
    }

    @Test fun leavingAfterARightAnswerKeepsIt() {
        tap("Play"); tap("Easy"); answer(true); assertEquals(Phase.REVEALED, g.phase)
        press("Leave the game"); tap("Stop and keep points")
        assertEquals(Phase.FINISHED, g.phase); assertEquals(100, g.points); assertEquals(1, Store(app).trophies.single().rows); assertEquals(100, Store(app).best(1))
    }

    @Test fun leavingAtASafeRowKeepsIt() {
        tap("Play"); tap("Easy"); repeat(5) { answer(true); tap("Next question") }; assertEquals(Phase.MILESTONE, g.phase)
        vm.leave(); pause(50); assertEquals(Phase.FINISHED, g.phase); assertEquals(1000, g.points); assertEquals(5, Store(app).trophies.single().rows)
    }

    @Test fun leavingWithNothingWonGoesHome() {
        tap("Play"); tap("Easy"); press("Leave the game"); rule.onNodeWithText("This game won't be saved.").assertExists(); tap("Leave")
        assertEquals(Screen.HOME, vm.ui.value.screen); assertTrue(Store(app).trophies.isEmpty())
    }

    @Test fun theClockWaitsWhileLeavingIsBeingDecided() {
        tap("Play"); tap("Expert"); pause(2000); press("Leave the game"); val t = g.timeLeft; pause(20_000); assertEquals(t, g.timeLeft)
        tap("Keep playing"); pause(3000); assertTrue(g.timeLeft < t)
    }

    @Test fun twoFingersOnTheLastButtonWinOneTrophy() {
        tap("Play"); tap("Easy"); answer(true); tap("Next question"); repeat(3) { answer(false) }; assertEquals(Phase.REVEALED, g.phase)
        vm.next(); vm.next(); vm.next(); pause(50); assertEquals(Phase.FINISHED, g.phase); assertEquals(1, Store(app).trophies.size)
    }

    @Test fun teamsKeepTheirColours() {
        tap("Family game"); tap("Add a team"); press("Remove Team Kesri"); tap("Start"); assertEquals(listOf("Team Rani" to 1, "Team Ferozi" to 2), g.teams.map { it.name to it.colour })
        press("Leave the game"); tap("Leave"); tap("Family game"); tap("Add a team"); tap("Start")
        assertEquals(listOf("Team Rani" to 1, "Team Ferozi" to 2, "Team Kesri" to 0), g.teams.map { it.name to it.colour })
    }

    @Test fun seenQuestionsAreWrittenOncePerQuestion() {
        tap("Play"); tap("Easy"); var n = 0
        val p = app.getSharedPreferences("supersant", 0); val l = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, k -> if (k == "seen") n++ }
        p.edit().putString("seen", "").commit(); p.registerOnSharedPreferenceChangeListener(l); pause(10_000); assertEquals(0, n)
        press("Swap it"); pause(100); assertEquals(1, n)
    }
}
