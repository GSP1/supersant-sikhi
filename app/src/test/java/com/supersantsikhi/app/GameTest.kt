package com.supersantsikhi.app

import com.supersantsikhi.app.art.Phulkari
import com.supersantsikhi.app.data.QuestionBank
import com.supersantsikhi.app.data.Settings
import com.supersantsikhi.app.game.*
import com.supersantsikhi.app.tv.TvState
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class) @Config(sdk = [36], manifest = Config.NONE)
class GameTest {
    private val bank = QuestionBank.parse(File("src/main/assets/questions.json").readText())
    private fun game(seed: Int = 1, seen: List<String> = emptyList()) = Picker(bank, seen, Random(seed)).let { it to Game(it, Random(seed)) }
    private fun Game.right(s: GameState) = reveal(lock(select(s, s.asked.correct)))
    private fun Game.wrong(s: GameState) = reveal(lock(select(s, s.asked.options.indices.first { it != s.asked.correct && it !in s.removed })))

    @Test fun bankIsSound() {
        for (l in 0..4) assertTrue(bank.count { it.level == l } >= 120)
        for (q in bank) {
            assertTrue(q.id, q.wrong.size >= 3 && q.answer !in q.wrong && q.fact.isNotBlank())
            assertEquals(q.id, q.wrong.size, q.wrong.toSet().size)
        }
    }

    @Test fun noQuestionRepeatsUntilTheLevelRunsOut() {
        for (l in 0..4) {
            val (p, _) = game(l); val n = bank.count { it.level == l }
            val asked = List(n) { p.next(l).also { q -> assertEquals(l, q.level); p.ask(q) }.id }
            assertEquals(n, asked.toSet().size)
            p.ask(p.next(l)) // and then it carries on
        }
    }

    @Test fun anotherGameLaterStillGetsNewQuestions() {
        val (p, g) = game(3); var s = g.solo(Level.EASY, 1, true); val first = mutableSetOf(s.asked.question.id)
        repeat(14) { s = g.next(g.right(s)); if (s.phase == Phase.MILESTONE) s = g.next(s); first += s.asked.question.id }
        val (_, h) = game(9, p.seenIds); var t = h.solo(Level.EASY, 1, true)
        repeat(14) { assertFalse(t.asked.question.id in first); t = h.next(h.right(t)); if (t.phase == Phase.MILESTONE) t = h.next(t) }
    }

    @Test fun answersAreMixedEveryTime() {
        val (p, _) = game(5); val q = bank.first { it.wrong.size >= 4 }; val places = IntArray(4); val orders = mutableSetOf<List<String>>()
        repeat(4000) { val a = p.ask(q); assertEquals(4, a.options.toSet().size); assertEquals(q.answer, a.options[a.correct]); places[a.correct]++; orders += a.options }
        places.forEach { assertTrue("$it", it in 850..1150) }
        assertTrue(orders.size > 24)
    }

    @Test fun fifteenRightMakesSavaLakh() {
        val (_, g) = game(); var s = g.solo(Level.EXPERT, 1, true); val stops = mutableListOf<Int>()
        while (s.phase != Phase.FINISHED) { s = g.next(g.right(s)); if (s.phase == Phase.MILESTONE) { stops += s.index; s = g.next(s) } }
        assertEquals(125_000, s.points); assertEquals(15, s.index); assertEquals(listOf(5, 10), stops)
    }

    @Test fun theClimbGoesThroughEveryLevel() {
        val (_, g) = game(); var s = g.solo(Level.CLIMB, 1, true); val levels = mutableListOf(s.asked.question.level)
        repeat(14) { s = g.next(g.right(s)); if (s.phase == Phase.MILESTONE) s = g.next(s); levels += s.asked.question.level }
        assertEquals(listOf(0, 0, 0, 1, 1, 1, 2, 2, 2, 3, 3, 3, 4, 4, 4), levels)
    }

    @Test fun wrongAnswersFallBackToTheSafeRow() {
        for ((rows, kept) in listOf(0 to 0, 4 to 0, 5 to 1000, 9 to 1000, 10 to 20_000, 14 to 20_000)) {
            val (_, g) = game(rows); var s = g.solo(Level.HARD, 1, true)
            repeat(rows) { s = g.next(g.right(s)); if (s.phase == Phase.MILESTONE) s = g.next(s) }
            s = g.wrong(s); assertEquals(kept, s.points); assertEquals(Phase.FINISHED, g.next(s).phase); assertEquals(1, s.missed.size)
        }
    }

    @Test fun beginnersGetThreeSecondChances() {
        val (_, g) = game(); var s = g.solo(Level.BEGINNER, 1, true); val q = s.asked
        for (left in 2 downTo 0) { s = g.wrong(s); assertEquals(Phase.ASKING, s.phase); assertEquals(left, s.chances); assertSame(q, s.asked); assertTrue(s.retry) }
        assertEquals(setOf(0, 1, 2, 3) - q.correct, s.removed)
        s = g.right(s); assertTrue(s.wasRight); assertFalse(s.timed)
    }

    @Test fun clockRunningOutCountsAsWrong() {
        val (_, g) = game(); var s = g.solo(Level.EXPERT, 1, true); repeat(35) { s = g.tick(s) }
        assertEquals(Phase.REVEALED, s.phase); assertFalse(s.wasRight); assertNull(s.selected)
        s = g.select(g.solo(Level.EXPERT, 1, true).let { it.copy(selected = null) }, 2); repeat(35) { s = g.tick(s) }
        assertEquals("a picked answer is locked in", Phase.LOCKED, s.phase)
    }

    @Test fun lifelinesWorkOnceAndNeverRemoveTheAnswer() {
        repeat(200) { n ->
            val (_, g) = game(n); var s = g.solo(Level.entries[n % 5], 1, true)
            s = g.use(s, Lifeline.HALF); assertEquals(2, s.removed.size); assertFalse(s.asked.correct in s.removed); assertSame(s, g.use(s, Lifeline.HALF))
            s = g.use(s, Lifeline.SANGAT); assertEquals(100, s.poll!!.sum()); s.removed.forEach { assertEquals(0, s.poll!![it]) }; assertTrue(s.poll!!.all { it >= 0 })
            s = g.use(s, Lifeline.BIBI); assertTrue(s.asked.options.filterIndexed { i, _ -> i !in s.removed }.any { it in s.bibi!! })
            val old = s.asked.question; s = g.use(s, Lifeline.SWAP); assertNotEquals(old.id, s.asked.question.id); assertEquals(old.level, s.asked.question.level); assertTrue(s.removed.isEmpty())
        }
    }

    @Test fun familyTakesTurnsAtTheirOwnLevel() {
        val (_, g) = game(); g.timerOn = true
        var s = g.family(listOf(Team("A", 0, Level.BEGINNER), Team("B", 1, Level.EXPERT)), 3, 1, true); var n = 0
        while (s.phase != Phase.FINISHED) {
            assertEquals(Phase.TURN, s.phase); assertEquals(n % 2, s.turn); assertEquals(if (n % 2 == 0) 0 else 4, s.asked.question.level); assertEquals(n % 2 == 1, s.timed)
            s = g.begin(s); s = g.next(if (n % 2 == 0) g.right(s) else g.wrong(s)); n++
        }
        assertEquals(6, n); assertEquals(600, s.teams[0].points); assertEquals(0, s.teams[1].points); assertEquals(3, s.missed.size)
    }

    @Test fun tappingAgainLetsGo() {
        val (_, g) = game(); val s = g.solo(Level.EASY, 1, true)
        assertNull(g.select(g.select(s, 2), 2).selected); assertEquals(1, g.select(g.select(s, 2), 1).selected); assertEquals(Phase.ASKING, g.lock(s).phase)
    }

    @Test fun sangatTalkStopsTheClock() {
        val (_, g) = game(); var s = g.begin(g.family(listOf(Team("A", 0, Level.EASY), Team("B", 1, Level.EASY)), 3, 1, true))
        s = g.tick(s); s = g.use(s, Lifeline.SANGAT); val t = s.timeLeft; repeat(9) { s = g.tick(s) }; assertEquals(t, s.timeLeft)
        s = g.tick(g.endTalk(s)); assertEquals(t - 1, s.timeLeft)
    }

    @Test fun tvNeverGivesTheAnswerAway() {
        val (_, g) = game(); val s = g.solo(Level.MEDIUM, 1, true)
        fun tv(x: GameState) = JSONObject(TvState.game(x, Settings(), 1, "tap"))
        for (x in listOf(s, g.select(s, 0), g.lock(g.select(s, 0)))) { val j = tv(x); for (k in listOf("correct", "right", "fact")) assertFalse(k, j.has(k)) }
        assertTrue(tv(g.right(s)).has("correct"))
        val f = tv(g.family(listOf(Team("A", 0, Level.EASY), Team("B", 1, Level.EASY)), 3, 1, true)); assertFalse(f.has("q")); assertEquals("turn", f.getString("screen"))
    }

    /** Real messages and real cloths, written out for tools/check_tv.js to draw and compare. */
    @Test fun samplesForTheTvPage() {
        val dir = File("build/tv").apply { mkdirs() }; val (_, g) = game(4); val on = Settings()
        fun save(n: String, s: GameState) = File(dir, "$n.json").writeText(TvState.game(s, on, 1, "tap"))
        fun at(l: Level, rows: Int): GameState { var s = g.solo(l, 77, true); while (s.index < rows) { s = g.next(g.right(s)); if (s.phase == Phase.MILESTONE && s.index < rows) s = g.next(s) }; return if (s.phase == Phase.MILESTONE) g.next(s) else s }
        val teams = listOf(Team("Team Kesri", 0, Level.EASY, 600, 2), Team("Nani & Jasleen", 1, Level.EXPERT, 900, 3), Team("Team Ferozi", 2, Level.BEGINNER, 300, 1))
        val six = teams + listOf(Team("Team Mehndi", 3, Level.MEDIUM, 200, 1), Team("Team Neela", 4, Level.HARD, 0), Team("Wolverhampton FC", 5, Level.EASY, 500, 2))
        File(dir, "01-lobby.json").writeText(TvState.lobby(on))
        save("02-ask", at(Level.EASY, 3).copy(timeLeft = 41)); save("03-poll", g.use(at(Level.HARD, 11), Lifeline.SANGAT).copy(timeLeft = 5))
        save("04-bibi", g.use(g.use(at(Level.EXPERT, 6), Lifeline.HALF), Lifeline.BIBI)); save("05-locked", g.lock(g.select(at(Level.MEDIUM, 8), 2)))
        save("06-right", g.right(at(Level.EASY, 7))); save("07-wrong", g.wrong(at(Level.HARD, 12))); save("08-retry", g.wrong(at(Level.BEGINNER, 2)))
        save("09-turn", g.family(six, 5, 3, true).copy(turn = 1, index = 7)); save("10-talk", g.use(g.begin(g.family(teams, 5, 3, true)), Lifeline.SANGAT))
        save("11-podium", g.family(six, 5, 3, true).copy(phase = Phase.FINISHED, index = 30)); save("12-milestone", at(Level.CLIMB, 9).let { g.next(g.right(it)) })
        save("13-savalakh", at(Level.EXPERT, 14).let { g.next(g.right(it)) })
        val long = bank.maxBy { it.text.length }; val o = bank.maxBy { b -> b.wrong.map(String::length).sortedDescending().take(3).sum() + b.answer.length }
        val wide = long.copy(answer = o.answer, wrong = o.wrong.sortedByDescending(String::length).take(3), fact = bank.maxBy { it.fact.length }.fact)
        val p = Picker(bank, emptyList(), Random(2)); val s = g.begin(g.family(six, 5, 3, true)).copy(asked = p.ask(wide), bibi = "It's been a long time, puttar. Maybe \"${o.answer}\"?")
        save("14-longest", s); save("15-longest-told", g.wrong(s))
        File(dir, "cloths.json").writeText((1..40).joinToString(",", "[", "]") { n ->
            val seed = n * 53_687_091; val skip = Level.entries[n % 6].skip
            "[$seed,$skip,[" + Phulkari.rows(seed, skip).joinToString(",") { "[${it.motif},${it.colours}]" } + "]]"
        })
        File(dir, "cells.json").writeText((0 until 7).map { m -> List(256) { Phulkari.cell(m, it % 16, it / 16) } }.toString())
    }
}
