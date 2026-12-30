package com.supersantsikhi.app.game

import kotlin.math.roundToInt
import kotlin.random.Random

/** Fifteen steps up to sava lakh: 125,000, from "sava lakh se ek ladaun", one Sikh equal to a lakh and a quarter. */
val LADDER = listOf(100, 200, 300, 500, 1_000, 2_000, 4_000, 8_000, 12_000, 20_000, 30_000, 45_000, 65_000, 90_000, 125_000)
/** Once these are reached the points can't be lost. */
val SAFE = setOf(5, 10, 15)

fun safePoints(rowsDone: Int): Int = SAFE.filter { it <= rowsDone }.maxOrNull()?.let { LADDER[it - 1] } ?: 0

enum class Mode { SOLO, FAMILY }

enum class Phase {
    TURN,      // family game: hand the phone to the next team
    ASKING, LOCKED, REVEALED,
    MILESTONE, // solo: a safe step has been reached
    FINISHED,
}

enum class Lifeline(val title: String, val short: String) {
    HALF("Half and Half", "Half"),
    SANGAT("Ask the Sangat", "Sangat"),
    BIBI("Ask Bibi Ji", "Bibi Ji"),
    SWAP("Swap it", "Swap"),
}

data class Team(
    val name: String, val colour: Int, val level: Level,
    val points: Int = 0, val right: Int = 0, val used: Set<Lifeline> = emptySet(),
)

data class Missed(val question: String, val answer: String, val fact: String)

data class GameState(
    val mode: Mode,
    val level: Level,
    val seed: Int,
    val teams: List<Team>,
    val turn: Int = 0,
    /** Questions fully finished. In a solo game this is also the number of right answers. */
    val index: Int = 0,
    val total: Int = 15,
    val asked: Asked,
    val phase: Phase = Phase.ASKING,
    val selected: Int? = null,
    val removed: Set<Int> = emptySet(),
    val poll: List<Int>? = null,
    val sangatTalk: Boolean = false,
    val bibi: String? = null,
    val chances: Int = 0,
    val timeLeft: Int = 0,
    val timed: Boolean = false,
    /** True when a wrong answer has been forgiven and the same question goes on. */
    val retry: Boolean = false,
    val wasRight: Boolean = false,
    val missed: List<Missed> = emptyList(),
    val walked: Boolean = false,
    val newBest: Boolean = false,
) {
    val team get() = teams[turn]
    /** The level this question is asked at. */
    val playing: Level get() = if (mode == Mode.FAMILY) team.level else level
    val round get() = index / teams.size + 1
    val rounds get() = total / teams.size
    /** What this question is worth. */
    val stake get() = if (mode == Mode.SOLO) LADDER[index.coerceAtMost(14)] else round * 100
    val points get() = team.points
    /** Right answers so far, counting a right answer that has only just been shown. */
    val rows get() = index + if (phase == Phase.REVEALED && wasRight) 1 else 0
    /** Stopping now would still earn a trophy. */
    val keeps get() = mode == Mode.SOLO && phase != Phase.LOCKED && rows > 0
}

/** The rules, with no Android and no clock, so they can be tested directly. */
class Game(private val picker: Picker, private val random: Random = Random.Default) {

    fun solo(level: Level, seed: Int, timer: Boolean): GameState {
        val asked = picker.ask(picker.next(level.at(0)))
        return GameState(
            Mode.SOLO, level, seed, listOf(Team("You", 0, level)), asked = asked, chances = level.chances,
            timed = timer && level.seconds > 0, timeLeft = level.seconds,
        )
    }

    fun family(teams: List<Team>, rounds: Int, seed: Int, timer: Boolean): GameState {
        val first = teams.first().level
        return GameState(
            Mode.FAMILY, first, seed, teams, total = rounds * teams.size, asked = picker.ask(picker.next(first.ordinal)),
            phase = Phase.TURN, timed = timer && first.seconds > 0, timeLeft = first.seconds,
        )
    }

    fun begin(s: GameState) = if (s.phase == Phase.TURN) s.copy(phase = Phase.ASKING) else s

    /** Tapping the picked answer again lets go of it. */
    fun select(s: GameState, i: Int) =
        if (s.phase == Phase.ASKING && i !in s.removed && i in s.asked.options.indices) s.copy(selected = i.takeIf { it != s.selected }) else s

    fun lock(s: GameState) = if (s.phase == Phase.ASKING && s.selected != null) s.copy(phase = Phase.LOCKED, sangatTalk = false) else s

    fun tick(s: GameState): GameState {
        if (s.phase != Phase.ASKING || !s.timed || s.sangatTalk) return s
        if (s.timeLeft > 1) return s.copy(timeLeft = s.timeLeft - 1)
        val out = s.copy(timeLeft = 0, phase = Phase.LOCKED)
        return if (s.selected != null) out else reveal(out)
    }

    fun reveal(s: GameState): GameState {
        if (s.phase != Phase.LOCKED) return s
        val q = s.asked.question
        if (s.selected == s.asked.correct) {
            val t = s.team.copy(
                points = if (s.mode == Mode.SOLO) s.stake else s.team.points + s.stake, right = s.team.right + 1,
            )
            return s.copy(phase = Phase.REVEALED, wasRight = true, retry = false, teams = s.teams.replace(s.turn, t))
        }
        if (s.mode == Mode.SOLO && s.chances > 0) {
            // A forgiven answer: it comes off the board and the question carries on.
            return s.copy(
                phase = Phase.ASKING, retry = true, chances = s.chances - 1, selected = null,
                removed = s.removed + listOfNotNull(s.selected), timeLeft = s.level.seconds, poll = null, bibi = null,
            )
        }
        val miss = s.missed + Missed(q.text, q.answer, q.fact)
        val t = if (s.mode == Mode.SOLO) s.team.copy(points = safePoints(s.index)) else s.team
        return s.copy(phase = Phase.REVEALED, wasRight = false, retry = false, missed = miss, teams = s.teams.replace(s.turn, t))
    }

    fun next(s: GameState): GameState {
        when (s.phase) {
            Phase.REVEALED -> {
                if (s.mode == Mode.SOLO && !s.wasRight) return s.copy(phase = Phase.FINISHED)
                val done = s.index + 1
                if (done >= s.total) return s.copy(index = done, phase = Phase.FINISHED)
                if (s.mode == Mode.SOLO && done in SAFE) return s.copy(index = done, phase = Phase.MILESTONE)
                return deal(s.copy(index = done))
            }
            Phase.MILESTONE -> return deal(s)
            else -> return s
        }
    }

    private fun deal(s: GameState): GameState {
        val turn = if (s.mode == Mode.FAMILY) s.index % s.teams.size else 0
        val rules = if (s.mode == Mode.FAMILY) s.teams[turn].level else s.level
        val level = if (s.mode == Mode.FAMILY) rules.ordinal else s.level.at(s.index)
        return s.copy(
            turn = turn, asked = picker.ask(picker.next(level)),
            phase = if (s.mode == Mode.FAMILY && s.teams.size > 1) Phase.TURN else Phase.ASKING,
            timed = s.timerWanted && rules.seconds > 0, timeLeft = rules.seconds,
        ).clean()
    }

    /** In a mixed-level family game one team may be timed and the next not, so remember the wish, not the result. */
    private val GameState.timerWanted get() = timerOn
    var timerOn: Boolean = true

    private fun GameState.clean() = copy(
        selected = null, removed = emptySet(), poll = null, sangatTalk = false, bibi = null, retry = false, wasRight = false,
    )

    fun use(s: GameState, l: Lifeline): GameState {
        if (s.phase != Phase.ASKING || l in s.team.used) return s
        val u = s.copy(teams = s.teams.replace(s.turn, s.team.copy(used = s.team.used + l)))
        val left = s.asked.options.indices.filter { it !in s.removed }
        val wrong = left.filter { it != s.asked.correct }
        return when (l) {
            Lifeline.HALF -> {
                if (left.size <= 2) return s
                val gone = wrong.shuffled(random).take(left.size - 2)
                u.copy(removed = s.removed + gone, selected = s.selected?.takeIf { it !in gone }, poll = null)
            }
            Lifeline.SANGAT ->
                // With the family in the room, the real sangat answers: the clock stops and everyone may help.
                if (s.mode == Mode.FAMILY) u.copy(sangatTalk = true) else u.copy(poll = poll(s, left))
            Lifeline.BIBI -> u.copy(bibi = bibi(s, left, wrong))
            Lifeline.SWAP -> {
                val level = if (s.mode == Mode.FAMILY) s.team.level.ordinal else s.level.at(s.index)
                u.copy(asked = picker.ask(picker.next(level)), timeLeft = s.playing.seconds).clean()
            }
        }
    }

    fun endTalk(s: GameState) = s.copy(sangatTalk = false)

    /** Stop now, whatever is on the screen, and keep what has been won. Null if there is nothing to keep. */
    fun stop(s: GameState): GameState? {
        if (s.phase == Phase.LOCKED) return stop(reveal(s)) // an answer that is locked in counts
        if (!s.keeps) return null
        return s.copy(index = s.rows, phase = Phase.FINISHED, walked = s.rows < s.total && !(s.phase == Phase.REVEALED && !s.wasRight))
    }

    private fun poll(s: GameState, left: List<Int>): List<Int> {
        val base = listOf(80, 70, 60, 50, 42)[s.asked.question.level]
        val right = (base + random.nextInt(-10, 13)).coerceIn(30, 95)
        val others = left.filter { it != s.asked.correct }
        val weights = others.map { random.nextDouble(0.3, 1.0) }
        val shares = weights.map { ((100 - right) * it / weights.sum()).roundToInt() }
        return s.asked.options.indices.map { i ->
            when (i) {
                s.asked.correct -> 100 - shares.sum()
                in left -> shares[others.indexOf(i)]
                else -> 0
            }
        }
    }

    private fun bibi(s: GameState, left: List<Int>, wrong: List<Int>): String {
        val sure = random.nextDouble() < listOf(.97, .93, .85, .74, .64)[s.asked.question.level] || left.size == 1
        val pick = "\"${s.asked.options[if (sure || wrong.isEmpty()) s.asked.correct else wrong.random(random)]}\""
        val lines = if (sure && random.nextInt(3) > 0) listOf(
            "Oh, I know this one, puttar! It's $pick.",
            "My own Bibi Ji taught me that. $pick, I'm sure of it.",
            "Easy! $pick. Now, have you eaten?",
        ) else listOf(
            "Hmm, let me find my glasses... I think it's $pick.",
            "It's been a long time, puttar. Maybe $pick?",
            "I'd go for $pick, but you decide.",
        )
        return lines.random(random)
    }

    private fun <T> List<T>.replace(i: Int, v: T) = mapIndexed { n, x -> if (n == i) v else x }
}
