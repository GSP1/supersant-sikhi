package com.supersantsikhi.app

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.supersantsikhi.app.data.Trophy
import com.supersantsikhi.app.data.QuestionBank
import com.supersantsikhi.app.game.*
import com.supersantsikhi.app.ui.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.random.Random

/** Every screen on awkward sizes and with very large text: nothing may crash. Pictures go to app/build/shots/stress. */
@RunWith(ParameterizedRobolectricTestRunner::class) @Config(sdk = [36])
class StressTest(private val size: String, private val font: Float) {
    companion object {
        @JvmStatic @ParameterizedRobolectricTestRunner.Parameters(name = "{0} text {1}")
        fun all() = listOf("w320dp-h480dp", "w360dp-h640dp", "w411dp-h300dp", "w780dp-h340dp-land", "w600dp-h960dp", "w220dp-h220dp", "w960dp-h540dp-land-television")
            .flatMap { s -> listOf(1f, 1.3f, 2f).filter { !s.contains("television") || it == 1f }.map { arrayOf<Any>(s, it) } }
    }
    @get:Rule val rule = createEmptyComposeRule()

    @Test fun nothingBreaks() {
        RuntimeEnvironment.setQualifiers("$size-notnight-240dpi"); RuntimeEnvironment.setFontScale(font)
        val app = ApplicationProvider.getApplicationContext<Application>()
        val bank = QuestionBank.load(app); val picker = Picker(bank, emptyList(), Random(4)); val g = Game(picker, Random(4))
        val none = PlayActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {})
        val ui = Ui(bank = 687, asked = 212, best = listOf(125000, 20000, 1000, 0, 0, 0), trophies = List(5) { Trophy(91 * it + 3, it, 9, 12000, 1_798_000_000_000) })
        val six = List(6) { Team(if (it == 1) "Nani & Jasleen W" else TEAM_NAMES[it], it, Level.single[it % 5], 4100, 3) }
        val hard = g.solo(Level.HARD, 7, true).copy(index = 11, teams = listOf(Team("You", 0, Level.HARD, 30000)))
        val fact = bank.maxBy { it.fact.length }; val long = bank.maxBy { it.text.length }; val opts = bank.maxBy { b -> b.wrong.sumOf { it.length } }
        fun right(s: GameState) = g.reveal(g.lock(g.select(s, s.asked.correct)))
        val fam = g.family(six, 5, 3, true)
        val screens = linkedMapOf<String, @Composable () -> Unit>()
        fun play(n: String, s: GameState) { screens[n] = { PlayScreen(s, none) } }
        play("ask", hard.copy(asked = picker.ask(long.copy(wrong = opts.wrong, answer = opts.answer))))
        play("poll", g.use(hard, Lifeline.SANGAT)); play("bibi", g.use(hard, Lifeline.BIBI))
        play("retry", g.reveal(g.lock(g.select(g.solo(Level.BEGINNER, 7, true).let { it.copy(selected = null) }, 0)).let { if (it.asked.correct == 0) it.copy(selected = 1) else it }))
        play("right", right(hard.copy(asked = picker.ask(fact)))); play("won", hard.copy(phase = Phase.FINISHED, index = 15)); play("lost", hard.copy(phase = Phase.FINISHED, missed = listOf(Missed(long.text, long.answer, long.fact))))
        play("mile", hard.copy(phase = Phase.MILESTONE, index = 10)); play("turn", fam); play("team", g.begin(fam)); play("talk", g.use(g.begin(fam), Lifeline.SANGAT))
        play("podium", fam.copy(phase = Phase.FINISHED, index = 30))
        screens["home"] = { HomeScreen(ui, "192.168.1.23", {}, {}, {}, {}, {}) }; screens["levels"] = { LevelsScreen(ui, {}, {}) }
        screens["family"] = { FamilyScreen(ui.copy(teamNames = TEAM_NAMES), {}, { _, _ -> }) }; screens["wall"] = { TrophiesScreen(ui) {} }; screens["settings"] = { SettingsScreen(ui, {}, {}, {}) }
        var at by mutableStateOf("ask"); val broke = mutableListOf<String>()
        for (n in screens.keys) try {
            at = n
            ActivityScenario.launch(ComponentActivity::class.java).use { s ->
                s.onActivity { a -> a.setContent { Sized { key(at) { screens.getValue(at)() } } } }
                rule.mainClock.advanceTimeBy(1500)
                rule.onRoot().captureRoboImage("build/shots/stress/$size-$font-$n.png")
            }
        } catch (e: Throwable) { broke += "$n: ${e.toString().take(160)} @ ${e.stackTrace.firstOrNull { "supersant" in it.className }}" }
        check(broke.isEmpty()) { "$size text $font\n" + broke.joinToString("\n") }
    }
}
