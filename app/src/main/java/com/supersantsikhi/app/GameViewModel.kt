package com.supersantsikhi.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.supersantsikhi.app.audio.Audio
import com.supersantsikhi.app.audio.Cue
import com.supersantsikhi.app.data.Trophy
import com.supersantsikhi.app.data.QuestionBank
import com.supersantsikhi.app.data.Settings
import com.supersantsikhi.app.data.Store
import com.supersantsikhi.app.data.Updater
import com.supersantsikhi.app.game.Game
import com.supersantsikhi.app.game.GameState
import com.supersantsikhi.app.game.Level
import com.supersantsikhi.app.game.Lifeline
import com.supersantsikhi.app.game.Mode
import com.supersantsikhi.app.game.Phase
import com.supersantsikhi.app.game.Picker
import com.supersantsikhi.app.game.Team
import com.supersantsikhi.app.tv.TvState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.concurrent.thread
import kotlin.random.Random

enum class Screen { HOME, LEVELS, FAMILY, GAME, TROPHIES, SETTINGS }

data class Ui(
    val screen: Screen = Screen.HOME,
    val game: GameState? = null,
    val settings: Settings = Settings(),
    val trophies: List<Trophy> = emptyList(),
    val best: List<Int> = List(Level.entries.size) { 0 },
    val teamNames: List<String> = emptyList(),
    val asked: Int = 0,
    val bank: Int = 0,
    /** The TV the game is showing on, if any. */
    val tv: String? = null,
)

class GameViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)
    private val bank by lazy { QuestionBank.load(app) }
    private val audio = Audio(app)
    private var engine: Game? = null
    /** Looks for newer versions while the home screen is open. */
    val updater = Updater(app, viewModelScope)
    private var picker: Picker? = null
    private var clock: Job? = null
    private var suspense: Job? = null
    private var cueId = 0
    private var cue: String? = null
    private var inFront = false
    private var held = false
    private var castName: String? = null
    private var displayName: String? = null
    private var wifiName: String? = null

    // Reading hundreds of questions takes a moment on a slow TV, so start before anyone presses Play.
    init { thread(isDaemon = true, name = "questions") { bank } }

    private val _ui = MutableStateFlow(home(0))
    val ui: StateFlow<Ui> = _ui

    /** Set by the activity: carries each new picture to whichever TV is connected. */
    var toTv: (String) -> Unit = {}

    private fun home(count: Int = bank.size) = Ui(
        settings = store.settings, trophies = store.trophies, best = Level.entries.map { store.best(it.ordinal) },
        teamNames = store.teamNames, asked = store.seen.size, bank = count,
    )

    fun go(screen: Screen) { tap(); _ui.update { home().copy(screen = screen, tv = it.tv) }; publish() }

    // ---------- starting ----------

    fun startSolo(level: Level) {
        val seed = Random.nextInt(1, Int.MAX_VALUE)
        begin { it.solo(level, seed, store.settings.timer) }
    }

    fun startFamily(teams: List<Team>, rounds: Int) {
        store.teamNames = teams.map { it.name }
        begin { it.family(teams, rounds, Random.nextInt(1, Int.MAX_VALUE), store.settings.timer) }
    }

    fun again() {
        val g = _ui.value.game ?: return
        if (g.mode == Mode.SOLO) startSolo(g.level) else startFamily(g.teams.map { Team(it.name, it.colour, it.level) }, g.rounds)
    }

    private fun begin(make: (Game) -> GameState) {
        stopClocks()
        val p = Picker(bank, store.seen)
        val g = Game(p).apply { timerOn = store.settings.timer }
        picker = p; engine = g
        val s = make(g)
        sound(Cue.LIFELINE)
        _ui.update { it.copy(screen = Screen.GAME, game = s) }
        settle(s)
    }

    // ---------- playing ----------

    fun beginTurn() = step { begin(it) }

    fun select(i: Int) {
        val g = _ui.value.game ?: return
        if (g.phase != Phase.ASKING || i in g.removed) return
        sound(Cue.TAP); step { select(it, i) }
    }

    fun lock() {
        val g = _ui.value.game ?: return
        if (g.phase != Phase.ASKING || g.selected == null) return
        audio.hush(); sound(Cue.LOCK); step { lock(it) }
    }

    fun next() {
        val before = _ui.value.game
        step { next(it) }
        val now = _ui.value.game
        if (now === before) return // a second finger on the same button
        audio.hush(); tap()
        when (now?.phase) {
            Phase.MILESTONE -> sound(Cue.MILESTONE)
            Phase.FINISHED -> finish()
            else -> Unit
        }
        publish()
    }

    fun use(l: Lifeline) {
        val before = _ui.value.game
        step { use(it, l) }
        if (_ui.value.game != before) { sound(Cue.LIFELINE); publish() }
    }

    fun endTalk() = step { endTalk(it) }

    /** Leave the game. In a solo game the points so far are kept. */
    fun leave() {
        val g = _ui.value.game ?: return
        if (g.phase == Phase.FINISHED) return go(Screen.HOME)
        stopClocks(); audio.hush()
        val end = engine?.stop(g) ?: return go(Screen.HOME)
        _ui.update { it.copy(game = end) }; finish(); publish()
    }

    fun readAloud() { _ui.value.game?.let(::speak) }

    private fun step(change: Game.(GameState) -> GameState) {
        val e = engine ?: return
        val old = _ui.value.game ?: return
        val new = e.change(old)
        if (new == old) return
        _ui.update { it.copy(game = new) }
        settle(new, old)
    }

    /** Whatever should be running for this state: the clock, the pause before the reveal, the music. */
    private fun settle(s: GameState, old: GameState? = null) {
        val fresh = old == null || old.asked != s.asked || old.phase == Phase.TURN
        if (fresh) picker?.let { store.seen = it.seenIds }
        if (s.phase == Phase.ASKING) {
            if (clock?.isActive != true) clock = viewModelScope.launch {
                while (true) {
                    delay(1000)
                    if (!inFront || held) continue
                    val before = _ui.value.game ?: break
                    if (before.phase != Phase.ASKING) break
                    step { tick(it) }
                    val now = _ui.value.game ?: break
                    if (now.timed && now.phase == Phase.ASKING && now.timeLeft in 1..5 && now.timeLeft != before.timeLeft) { sound(Cue.TICK); publish() }
                    if (now.phase == Phase.REVEALED || now.chances < before.chances) verdict(now)
                }
            }
            if (fresh && s.settingsAloud()) speak(s)
        }
        if (s.phase == Phase.LOCKED && old?.phase != Phase.LOCKED) {
            suspense?.cancel()
            suspense = viewModelScope.launch {
                // The higher the climb, the longer the wait.
                delay(if (s.mode == Mode.SOLO) 1300L + s.index * 90 else 1700L)
                step { reveal(it) }
                _ui.value.game?.let(::verdict)
            }
        }
        music()
        publish()
    }

    private fun GameState.settingsAloud() = store.settings.readAloud && phase == Phase.ASKING

    private fun verdict(s: GameState) {
        sound(if (s.phase == Phase.REVEALED && s.wasRight) Cue.CORRECT else Cue.WRONG)
        publish()
    }

    private fun finish() {
        stopClocks()
        val g = _ui.value.game ?: return
        val won = g.mode == Mode.FAMILY || g.index >= g.total
        if (g.mode == Mode.SOLO) {
            val best = store.offerBest(g.level.ordinal, g.points)
            if (g.index > 0) store.trophies += Trophy(g.seed, g.level.ordinal, g.index, g.points, System.currentTimeMillis())
            _ui.update { it.copy(game = g.copy(newBest = best && g.points > 0)) }
        }
        if (won) sound(Cue.WIN)
        music()
    }

    private fun stopClocks() { clock?.cancel(); clock = null; suspense?.cancel(); suspense = null; audio.thinking(false) }

    private fun speak(s: GameState) {
        if (s.phase != Phase.ASKING && s.phase != Phase.REVEALED) return
        if (s.phase == Phase.REVEALED) { audio.say(s.asked.question.fact); return }
        val options = s.asked.options.mapIndexedNotNull { i, o -> if (i in s.removed) null else "${"ABCD"[i]}. $o." }
        audio.say(s.asked.question.text + " " + options.joinToString(" "))
    }

    // ---------- sound and TV ----------

    private fun tap() { sound(Cue.TAP) }

    /** With a TV connected the sound comes from the TV, not from both. */
    private fun sound(c: Cue) {
        cueId++; cue = c.file
        if (inFront && store.settings.sound && _ui.value.tv == null) audio.play(c)
    }

    private fun music() {
        val g = _ui.value.game
        val open = _ui.value.screen == Screen.GAME && (g?.phase == Phase.ASKING || g?.phase == Phase.LOCKED)
        audio.thinking(open && inFront && store.settings.music && _ui.value.tv == null)
    }

    fun picture(): String {
        val u = _ui.value
        val g = u.game.takeIf { u.screen == Screen.GAME }
        val s = u.settings.copy(music = u.settings.music && inFront) // the TV goes quiet while the phone is away
        return if (g == null) TvState.lobby(s, cueId, cue) else TvState.game(g, s, cueId, cue)
    }

    private fun publish() = toTv(picture())

    fun castChanged(name: String?) { castName = name; tvChanged() }
    fun wifiChanged(name: String?) { wifiName = name; tvChanged() }
    fun displayChanged(name: String?) { displayName = name; tvChanged() }
    private fun tvChanged() { _ui.update { it.copy(tv = castName ?: wifiName ?: displayName) }; music(); publish() }

    fun front(on: Boolean) { inFront = on; if (!on) audio.hush(); music(); if (!on) audio.rest(); publish() }

    /** Stops the clock while something covers the question. */
    fun hold(on: Boolean) { held = on }

    fun change(s: Settings) { store.settings = s; _ui.update { it.copy(settings = s) }; tap(); publish() }

    fun freshQuestions() { store.forgetSeen(); _ui.update { it.copy(asked = 0) }; tap() }

    override fun onCleared() { stopClocks(); audio.release(); updater.stop() }
}
