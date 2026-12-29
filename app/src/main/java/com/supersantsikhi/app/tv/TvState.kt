package com.supersantsikhi.app.tv

import com.supersantsikhi.app.data.Settings
import com.supersantsikhi.app.game.GameState
import com.supersantsikhi.app.game.LADDER
import com.supersantsikhi.app.game.Level
import com.supersantsikhi.app.game.Mode
import com.supersantsikhi.app.game.Phase
import com.supersantsikhi.app.game.SAFE
import org.json.JSONArray
import org.json.JSONObject

/**
 * The whole TV picture as one message. The TV keeps nothing of its own, so a dropped message or a
 * reconnect puts itself right with the next one. The right answer is only sent once it may be shown.
 */
object TvState {
    private fun hex(c: Long) = "#%06X".format(c and 0xFFFFFF)
    private fun cloth(l: Level) = JSONObject().put("c", hex(l.cloth)).put("d", hex(l.deep)).put("skip", l.skip)

    private fun base(screen: String, settings: Settings, cueId: Int, cue: String?) = JSONObject()
        .put("v", 1).put("screen", screen).put("sound", settings.sound).put("music", settings.music)
        .put("cueId", cueId).put("cue", cue ?: JSONObject.NULL)

    fun lobby(settings: Settings, cueId: Int = 0, cue: String? = null): String =
        base("lobby", settings, cueId, cue).toString()

    fun game(s: GameState, settings: Settings, cueId: Int, cue: String?): String {
        val shown = s.phase == Phase.REVEALED
        val screen = when (s.phase) {
            Phase.TURN -> "turn"
            Phase.MILESTONE -> "milestone"
            Phase.FINISHED -> "result"
            else -> "game"
        }
        val j = base(screen, settings, cueId, cue)
            .put("mode", s.mode.name).put("level", s.cloth.title).put("cloth", cloth(s.cloth)).put("seed", s.seed)
            .put("index", s.index).put("total", s.total).put("stake", s.stake).put("round", s.round).put("rounds", s.rounds)
            .put("phase", s.phase.name).put("turn", s.turn)
            .put("done", s.index + if (shown && s.wasRight) 1 else 0)
            .put("teams", JSONArray(s.teams.map {
                JSONObject().put("n", it.name).put("c", it.colour).put("p", it.points).put("r", it.right).put("l", it.level.title)
            }))
            .put("used", JSONArray(s.team.used.map { it.name }))
        if (s.mode == Mode.SOLO) j.put("ladder", JSONArray(LADDER)).put("safe", JSONArray(SAFE.toList()))
        // Between turns the next question stays hidden, so nobody gets a head start.
        if (screen == "game") {
            j.put("q", s.asked.question.text).put("opts", JSONArray(s.asked.options))
                .put("removed", JSONArray(s.removed.toList())).put("selected", s.selected ?: -1)
                .put("timed", s.timed).put("time", s.timeLeft).put("full", s.cloth.seconds)
                .put("talk", s.sangatTalk).put("retry", s.retry).put("chances", s.chances)
            s.poll?.let { j.put("poll", JSONArray(it)) }
            s.bibi?.let { j.put("bibi", it) }
            if (shown) j.put("correct", s.asked.correct).put("right", s.wasRight).put("fact", s.asked.question.fact)
        }
        if (screen == "result") j.put("walked", s.walked).put("best", s.newBest)
        return j.toString()
    }
}
