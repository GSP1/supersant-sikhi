package com.supersantsikhi.app

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.supersantsikhi.app.data.Trophy
import com.supersantsikhi.app.data.QuestionBank
import com.supersantsikhi.app.game.*
import com.supersantsikhi.app.ui.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

/** Draws every screen to app/build/shots so a person can look at them. */
abstract class Shots(private val folder: String) {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val bank by lazy { QuestionBank.load(ApplicationProvider.getApplicationContext<Application>()) }
    private val picker by lazy { Picker(bank, emptyList(), Random(4)) }
    private val g by lazy { Game(picker, Random(4)) }
    private val none = PlayActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    private val ui = Ui(bank = 687, asked = 212, best = listOf(125000, 20000, 1000, 0, 0, 0))

    protected fun shot(name: String, content: @Composable () -> Unit) {
        rule.setContent { Sized(content) }
        rule.mainClock.advanceTimeBy(2500)
        rule.onRoot().captureRoboImage("build/shots/$folder/$name.png")
    }

    private fun play(name: String, s: GameState) = shot(name) { PlayScreen(s, none) }
    private fun solo(l: Level, rows: Int, seed: Int = 77): GameState {
        var s = g.solo(l, seed, true)
        while (s.index < rows) { s = right(s); s = g.next(s); if (s.phase == Phase.MILESTONE && s.index < rows) s = g.next(s) }
        return s
    }
    private fun right(s: GameState) = g.reveal(g.lock(g.select(s, s.asked.correct)))
    private fun wrong(s: GameState) = g.reveal(g.lock(g.select(s, (s.asked.correct + 1) % 4)))
    private fun asking(l: Level, rows: Int) = solo(l, rows).let { if (it.phase == Phase.MILESTONE) g.next(it) else it }
    private val teams = listOf(Team("Team Kesri", 0, Level.EASY, 600, 2), Team("Nani & Jasleen", 1, Level.EXPERT, 900, 3), Team("Team Ferozi", 2, Level.BEGINNER, 300, 1))

    @Test fun home() = shot("01-home") { HomeScreen(ui, "192.168.1.23", {}, {}, {}, {}, {}) }
    @Test fun levels() = shot("02-levels") { LevelsScreen(ui, {}, {}) }
    @Test fun ask() = play("03-ask", asking(Level.EASY, 3).copy(timeLeft = 41))
    @Test fun picked() = play("04-picked", asking(Level.MEDIUM, 6).let { g.select(it, 1) }.copy(timeLeft = 5))
    @Test fun poll() = play("05-poll", g.use(asking(Level.HARD, 11), Lifeline.SANGAT))
    @Test fun bibi() = play("06-bibi", g.use(g.use(asking(Level.EXPERT, 4), Lifeline.HALF), Lifeline.BIBI))
    @Test fun rightAnswer() = play("07-right", right(asking(Level.EASY, 7)))
    @Test fun wrongAnswer() = play("08-wrong", wrong(asking(Level.HARD, 12)))
    @Test fun retry() = play("09-retry", wrong(asking(Level.BEGINNER, 2)))
    @Test fun milestone() = play("10-milestone", solo(Level.CLIMB, 10))
    @Test fun ended() = play("11-result", g.next(wrong(asking(Level.HARD, 7))))
    @Test fun won() = play("12-sava-lakh", solo(Level.EXPERT, 15, 5))
    @Test fun familySetup() = shot("13-family") { FamilyScreen(ui.copy(teamNames = teams.map { it.name }), {}, { _, _ -> }) }
    @Test fun turn() = play("14-turn", g.family(teams, 5, 3, true).copy(turn = 1, index = 4))
    @Test fun talk() = play("15-talk", g.use(g.begin(g.family(teams, 5, 3, true)), Lifeline.SANGAT))
    @Test fun podium() = play("16-podium", g.family(teams, 5, 3, true).copy(phase = Phase.FINISHED, index = 15, missed = listOf(Missed(bank[5].text, bank[5].answer, ""))))
    @Test fun wall() = shot("17-trophies") { TrophiesScreen(ui.copy(trophies = List(5) { Trophy(91 * it + 3, it, listOf(15, 9, 15, 6, 12)[it], LADDER[listOf(14, 8, 14, 5, 11)[it]], 1_798_000_000_000) })) {} }
    @Test fun emptyWall() = shot("18-trophies-empty") { TrophiesScreen(ui) {} }
    @Test fun settings() = shot("19-settings") { SettingsScreen(ui, {}, {}, {}) }
    /** The longest question and answers in the bank must still fit. */
    @Test fun longest() {
        val q = bank.maxBy { it.text.length }
        val o = bank.maxBy { b -> b.wrong.map(String::length).sortedDescending().take(3).sum() + b.answer.length }
        play("20-longest", asking(Level.HARD, 3).copy(asked = picker.ask(q.copy(answer = o.answer, wrong = o.wrong.sortedByDescending(String::length).take(3))), bibi = "It's been a long time, puttar. Maybe \"${o.answer}\"?"))
    }
}

@RunWith(RobolectricTestRunner::class) @Config(sdk = [36], qualifiers = "w412dp-h892dp-420dpi")
class PhoneShots : Shots("phone")
@RunWith(RobolectricTestRunner::class) @Config(sdk = [36], qualifiers = "w360dp-h640dp-320dpi")
class SmallShots : Shots("small")
@RunWith(RobolectricTestRunner::class) @Config(sdk = [36], qualifiers = "w1180dp-h760dp-land-240dpi")
class TabletShots : Shots("tablet")
@RunWith(RobolectricTestRunner::class) @Config(sdk = [36], qualifiers = "w840dp-h390dp-land-320dpi")
class SidewaysShots : Shots("sideways")

@RunWith(RobolectricTestRunner::class) @Config(sdk = [36], qualifiers = "w960dp-h540dp-land-television-320dpi-notouch-dpad")
class TvShots : Shots("tv")
