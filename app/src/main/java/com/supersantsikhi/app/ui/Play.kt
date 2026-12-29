package com.supersantsikhi.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.supersantsikhi.app.R
import com.supersantsikhi.app.art.Phulkari
import com.supersantsikhi.app.game.GameState
import com.supersantsikhi.app.game.Lifeline
import com.supersantsikhi.app.game.Mode
import com.supersantsikhi.app.game.Phase
import com.supersantsikhi.app.game.SAFE

class PlayActions(
    val select: (Int) -> Unit, val lock: () -> Unit, val next: () -> Unit, val use: (Lifeline) -> Unit,
    val endTalk: () -> Unit, val quit: () -> Unit, val aloud: () -> Unit, val begin: () -> Unit,
    val again: () -> Unit, val home: () -> Unit,
)

@Composable
fun PlayScreen(s: GameState, act: PlayActions) {
    when (s.phase) {
        Phase.TURN -> TurnScreen(s, act)
        Phase.MILESTONE -> MilestoneScreen(s, act)
        Phase.FINISHED -> if (s.mode == Mode.SOLO) ResultScreen(s, act) else PodiumScreen(s, act)
        else -> QuestionScreen(s, act)
    }
}

// ---------- the question ----------

@Composable
private fun QuestionScreen(s: GameState, act: PlayActions) = BoxWithConstraints(
    Modifier.fillMaxSize().khaddar(s.cloth.ground).windowInsetsPadding(WindowInsets.safeDrawing),
) {
    val shown = s.phase == Phase.REVEALED
    if (maxWidth > maxHeight && maxWidth > 560.dp) {
        val low = maxHeight < 480.dp
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            // A phone on its side has no height to spare, so the cloth moves up into the title bar.
            TopBar(s, act, strip = low)
            if (!low) Progress(s)
            Row(Modifier.weight(1f).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Clock(s)
                    Question(s, Modifier.weight(1f).fillMaxWidth(), portrait = !low && !shown)
                    if (shown) Verdict(s, if (low) 118.dp else 190.dp) else { Aside(s, act); Lifelines(s, act) }
                }
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(if (low) 6.dp else 10.dp, Alignment.CenterVertically)) {
                    if (shown) Learn(s, act, Modifier) else { Answers(s, act, if (low) 47.dp else 60.dp); LockIn(s, act, if (low) 52.dp else 62.dp) }
                }
            }
        }
    } else {
        val tight = maxHeight < 700.dp
        val side = if (maxWidth > 600.dp) 40.dp else 16.dp
        val half = maxHeight * .72f
        Column(Modifier.fillMaxSize().padding(horizontal = side)) {
            // A short phone lends its title bar to messages, so the question never loses its place.
            val message = !shown && s.selected == null && (s.sangatTalk || s.bibi != null || s.retry)
            if (tight && message) Box(Modifier.padding(top = 8.dp)) { Aside(s, act) } else { TopBar(s, act); Progress(s) }
            Clock(s)
            Question(s, Modifier.weight(1f).fillMaxWidth(), portrait = !tight && !shown)
            if (shown) Column(Modifier.heightIn(max = half)) { Verdict(s, if (tight) 118.dp else 150.dp); Learn(s, act, Modifier.weight(1f, fill = false)) } else {
                if (!tight) Aside(s, act)
                Answers(s, act, if (tight) 50.dp else 58.dp, hideGone = tight)
                Spacer(Modifier.height(10.dp))
                // On a short phone the two rows take turns in one place: help first, then the lock.
                if (!tight || s.selected != null) LockIn(s, act, 60.dp)
                if (!tight) Spacer(Modifier.height(10.dp))
                if (!tight || s.selected == null) Lifelines(s, act)
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun TopBar(s: GameState, act: PlayActions, strip: Boolean = false) = Row(
    Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
) {
    RoundIcon(Icons.CLOSE, "Leave the game", act.quit, s.cloth.shadow, Color.Black.copy(alpha = .35f), Color.White)
    Column(Modifier.weight(if (strip) .62f else 1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        if (s.mode == Mode.FAMILY) {
            Words(s.team.name, title(21.sp, Color.White), maxLines = 1)
            Words("Round ${s.round} of ${s.rounds}, ${points(s.points)} points", body(15.sp, Color.White), maxLines = 1)
        } else {
            Words("For ${points(s.stake)}", title(23.sp, Color(0xFFFFD166)), maxLines = 1)
            Words("Question ${minOf(s.index + 1, s.total)} of ${s.total}, ${s.level.title}", body(15.sp, Color.White), maxLines = 1)
        }
    }
    if (strip) Box(Modifier.weight(1f).padding(end = 12.dp)) { Progress(s) }
    RoundIcon(Icons.SPEAKER, "Read it aloud", act.aloud, s.cloth.shadow, Color.Black.copy(alpha = .35f), Color.White)
}

/** The cloth so far. Rows 5, 10 and 15 are knotted off: once stitched, their points are safe. */
@Composable
private fun Progress(s: GameState) {
    val done = s.index + if (s.phase == Phase.REVEALED && s.wasRight) 1 else 0
    if (s.mode == Mode.FAMILY) return Scores(s)
    val rows = remember(s.seed, s.level) { Phulkari.rows(s.seed, s.level.skip) }
    BoxWithConstraints(
        Modifier.fillMaxWidth().background(s.cloth.shadow, RoundedCornerShape(8.dp)).padding(6.dp, 5.dp)
            .clearAndSetSemantics { contentDescription = "$done of ${s.total} rows stitched" },
    ) {
        val cell = minOf(maxWidth / 15, 44.dp)
        Row(Modifier.align(Alignment.Center)) {
            for (i in 0 until 15) Column(Modifier.width(cell), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(cell), contentAlignment = Alignment.Center) {
                    if (i < done) {
                        val pop = remember(i < done) { Animatable(if (i == done - 1 && s.phase == Phase.REVEALED) .2f else 1f) }
                        LaunchedEffect(Unit) { pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
                        Motif(rows[i], cell, Modifier.scale(pop.value))
                    } else Diamond(cell * if (i == s.index) .62f else .34f, if (i == s.index) Color(0xFFFFD166) else Color.White.copy(alpha = .38f), i != s.index)
                }
                Box(Modifier.padding(top = 2.dp).size(cell * .7f, 3.dp).background(if (i + 1 in SAFE) Color(0xFFFFD166) else Color.Transparent, RoundedCornerShape(2.dp)))
            }
        }
    }
}

@Composable
private fun Diamond(size: Dp, colour: Color, filled: Boolean = true) = Canvas(Modifier.size(size)) {
    val w = this.size.width; val p = Path().apply { moveTo(w / 2, 0f); lineTo(w, w / 2); lineTo(w / 2, w); lineTo(0f, w / 2); close() }
    if (filled) drawPath(p, colour) else drawPath(p, colour, style = Stroke(w * .2f))
}

@Composable
private fun Scores(s: GameState) = Row(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = .3f), RoundedCornerShape(11.dp)).padding(5.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
    s.teams.forEachIndexed { i, t ->
        val now = i == s.turn
        Column(
            Modifier.weight(1f).background(TEAM_COLOURS[t.colour], RoundedCornerShape(7.dp)).padding(4.dp, 6.dp)
                .semantics(true) { contentDescription = "${t.name}, ${t.points} points" + if (now) ", playing now" else "" },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Words(points(t.points), title(18.sp, Color.White), maxLines = 1)
            Box(Modifier.padding(top = 4.dp).size(22.dp, 4.dp).background(if (now) Color.White else Color.Transparent, RoundedCornerShape(2.dp)))
        }
    }
}

/** A length of silk running out through a needle's eye. */
@Composable
private fun Clock(s: GameState) {
    if (!s.timed || s.phase == Phase.REVEALED) return Spacer(Modifier.height(6.dp))
    val left by animateFloatAsState(s.timeLeft / s.cloth.seconds.coerceAtLeast(1).toFloat(), tween(if (s.timeLeft == s.cloth.seconds) 200 else 1000, easing = LinearEasing), label = "thread")
    val low = s.timeLeft <= 5
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp).clearAndSetSemantics { contentDescription = if (s.sangatTalk) "The clock is stopped" else "${s.timeLeft} seconds left" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.weight(1f).height(16.dp)) {
            val y = size.height / 2; val needle = 34.dp.toPx(); val end = (size.width - needle) * left
            drawLine(Color.Black.copy(alpha = .22f), Offset(0f, y), Offset(size.width, y), 2.dp.toPx())
            drawLine(if (low) Color.White else Color(0xFFFFC23D), Offset(3.dp.toPx(), y), Offset(end + 3.dp.toPx(), y), 7.dp.toPx(), StrokeCap.Round)
            val n = Path().apply { moveTo(end, y); quadraticTo(end + 5.dp.toPx(), y - 5.dp.toPx(), end + needle, y); quadraticTo(end + 5.dp.toPx(), y + 5.dp.toPx(), end, y); close() }
            drawPath(n, Color(0xFFE9EDF2))
        }
        Words("${s.timeLeft}", title(if (low) 26.sp else 21.sp, Color.White).copy(textAlign = TextAlign.End), Modifier.width(42.dp))
    }
}

@Composable
private fun Question(s: GameState, modifier: Modifier, portrait: Boolean = false) = BoxWithConstraints(modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
    val space = maxHeight
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
        if (HEROES && portrait && space > 200.dp && s.poll == null && s.bibi == null && !s.sangatTalk) {
            val who = if (s.mode == Mode.SOLO && s.index % 2 == 1 || s.mode == Mode.FAMILY && s.turn % 2 == 1) R.drawable.noor_think else R.drawable.veer_think
            Bust(who, minOf(space * .5f, 230.dp))
            Spacer(Modifier.height(8.dp))
        }
        BasicText(
            s.asked.question.text, Modifier.weight(1f, fill = false).semantics { heading(); liveRegion = LiveRegionMode.Polite },
            style = body(30.sp, Color.White, true).copy(textAlign = TextAlign.Center, lineHeight = 1.24.em),
            autoSize = TextAutoSize.StepBased(14.sp, 30.sp, 1.sp),
        )
    }
}

/** Head and shoulders in a niche, so the cut edge of the picture never shows. */
@Composable
private fun Bust(res: Int, height: Dp) = Box(
    Modifier.size(height * 1.15f, height).clip(RoundedCornerShape(topStartPercent = 50, topEndPercent = 50, bottomStartPercent = 8, bottomEndPercent = 8)).background(Color.Black.copy(alpha = .2f)),
    contentAlignment = Alignment.TopCenter,
) { Cast3D(res, Modifier.padding(top = height * .06f).size(height * 1.15f, height * 1.45f).graphicsLayer { scaleX = 1.42f; scaleY = 1.42f; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, 0f) }, align = Alignment.TopCenter) }

/** Messages that sit just above the answers: a forgiven mistake, Bibi Ji's advice, or the sangat talking. */
@Composable
private fun Aside(s: GameState, act: PlayActions) {
    val live = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    when {
        s.sangatTalk -> Row(live.fillMaxWidth().padding(bottom = 10.dp).background(Cotton, RoundedCornerShape(14.dp)).padding(14.dp, 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Words("Ask the room!", title(20.sp, Ink)); Words("The clock is stopped. Anyone can help.", body(15.sp, Ink))
            }
            if (s.timed) Block(act.endTalk, Modifier.heightIn(52.dp), Haldi, HaldiDeep, radius = 12.dp, depth = 4.dp) { Words("Ready", title(17.sp, Ink)) }
        }
        s.bibi != null -> Row(live.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.Bottom) {
            Box(Modifier.size(84.dp, 92.dp).clip(RoundedCornerShape(topStartPercent = 50, topEndPercent = 50)).background(s.cloth.shadow), contentAlignment = Alignment.TopCenter) {
                Cast3D(R.drawable.bibi, Modifier.padding(top = 6.dp).height(150.dp).width(84.dp).graphicsLayer { scaleX = 1.35f; scaleY = 1.35f; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, 0f) }, align = Alignment.TopCenter)
            }
            Box(Modifier.weight(1f).padding(start = 8.dp).background(Cotton, RoundedCornerShape(16.dp, 16.dp, 16.dp, 3.dp)).padding(14.dp, 12.dp)) { Words(s.bibi, body(17.sp, Ink, true)) }
        }
        s.retry -> Row(live.fillMaxWidth().padding(bottom = 10.dp).background(s.cloth.shadow, RoundedCornerShape(14.dp)).padding(14.dp, 10.dp)) {
            Words(
                "Chardi kala! Have another go. " + when (s.chances) { 0 -> "That was your last second chance."; 1 -> "1 second chance left."; else -> "${s.chances} second chances left." },
                body(17.sp, Color.White, true),
            )
        }
    }
}

@Composable
private fun Answers(s: GameState, act: PlayActions, height: Dp, hideGone: Boolean = false) = Column(verticalArrangement = Arrangement.spacedBy(if (height < 55.dp) 6.dp else 8.dp)) {
    s.asked.options.forEachIndexed { i, o ->
        val gone = i in s.removed
        if (gone && hideGone) return@forEachIndexed
        val picked = s.selected == i
        val busy = s.phase == Phase.LOCKED
        val face = if (picked) Haldi else Cotton
        Box(Modifier.fillMaxWidth().graphicsLayer { alpha = if (gone) .28f else if (busy && !picked) .55f else 1f }) {
            Block(
                { act.select(i) }, Modifier.fillMaxWidth().heightIn(height + 5.dp), face, if (picked) HaldiDeep else CottonDeep, radius = 14.dp, depth = 5.dp,
                enabled = !gone && !busy, padding = 8.dp, sunk = picked,
                label = "${"ABCD"[i]}, $o" + when { gone -> ", ruled out"; picked -> ", picked"; else -> "" } + (s.poll?.let { ", ${it[i]} percent" } ?: ""),
            ) { AnswerFace("ABCD"[i], if (gone) "" else o, if (picked) Ink else s.cloth.ground, Ink, s.poll?.get(i)?.takeIf { !gone }, null) }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.AnswerFace(letter: Char, text: String, badge: Color, ink: Color, share: Int?, mark: String?) {
    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
        Diamond(42.dp, badge); if (mark != null) Icon(mark, Color.White, 20.dp) else Words("$letter", title(18.sp, Color.White))
    }
    Words(text, body(19.sp, ink, true), Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 5.dp))
    if (share != null) Row(Modifier.padding(end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp, 38.dp).background(Color(0x22000000), RoundedCornerShape(3.dp)), contentAlignment = Alignment.BottomCenter) {
            Box(Modifier.size(9.dp, 38.dp * (share / 100f)).background(Rani, RoundedCornerShape(3.dp)))
        }
        Words("$share%", title(17.sp, ink).copy(textAlign = TextAlign.End), Modifier.width(48.dp))
    }
}

@Composable
private fun LockIn(s: GameState, act: PlayActions, height: Dp) {
    val ready = s.selected != null && s.phase == Phase.ASKING
    val beat = if (s.phase == Phase.LOCKED) {
        val t = rememberInfiniteTransition(label = "wait")
        t.animateFloat(1f, .97f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "wait").value
    } else 1f
    Block(
        act.lock, Modifier.fillMaxWidth().heightIn(height).scale(beat).graphicsLayer { alpha = if (s.selected == null) .55f else 1f },
        if (s.selected == null) s.cloth.shadow else Haldi, if (s.selected == null) Color.Black.copy(alpha = .25f) else HaldiDeep, radius = 16.dp, enabled = ready,
    ) {
        Words(if (s.phase == Phase.LOCKED) "Locked in..." else if (ready) "Lock it in" else "Pick an answer", title(22.sp, if (s.selected == null) Color.White else Ink))
    }
}

@Composable
private fun Lifelines(s: GameState, act: PlayActions) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Lifeline.entries.forEach { l ->
        val used = l in s.team.used
        val can = !used && s.phase == Phase.ASKING && !(l == Lifeline.HALF && s.removed.size >= 2)
        Block(
            { act.use(l) }, Modifier.weight(1f).heightIn(64.dp).graphicsLayer { alpha = if (can) 1f else .38f }, s.cloth.shadow, Color.Black.copy(alpha = .3f),
            radius = 13.dp, depth = 4.dp, enabled = can, padding = 2.dp, label = l.title + if (used) ", used" else "",
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (l == Lifeline.BIBI) Box(Modifier.size(30.dp).clip(RoundedCornerShape(50)).background(Color(0xFFF0B8C6)), contentAlignment = Alignment.TopCenter) {
                    Cast3D(R.drawable.bibi, Modifier.size(30.dp, 38.dp).graphicsLayer { scaleX = 2f; scaleY = 2f; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, .03f) }, align = Alignment.TopCenter)
                } else Icon(when (l) { Lifeline.HALF -> Icons.HALF; Lifeline.SANGAT -> Icons.PEOPLE; else -> Icons.SWAP }, Color.White, 27.dp)
                Words(l.short, body(14.sp, Color.White, true), maxLines = 1)
            }
        }
    }
}

@Composable
private fun Verdict(s: GameState, size: Dp) = Row(verticalAlignment = Alignment.Bottom) {
    val boy = (s.index + s.turn) % 2 == 0
    val who = if (s.wasRight) { if (boy) R.drawable.veer_happy else R.drawable.noor_happy } else if (boy) R.drawable.veer_oops else R.drawable.noor_oops
    val hop = remember { Animatable(.7f) }
    LaunchedEffect(Unit) { hop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)) }
    if (HEROES) Cast3D(who, Modifier.height(size).weight(1f).graphicsLayer { scaleX = hop.value; scaleY = hop.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, 1f) })
    Column(Modifier.weight(1.25f).then(if (HEROES) Modifier.padding(start = 10.dp, bottom = size * .16f) else Modifier.padding(bottom = 18.dp).graphicsLayer { scaleX = hop.value; scaleY = hop.value }).semantics(true) { liveRegion = LiveRegionMode.Assertive }, horizontalAlignment = if (HEROES) Alignment.Start else Alignment.CenterHorizontally) {
        Words(if (s.wasRight) listOf("Shabash!", "Spot on!", "Brilliant!", "Yes!")[(s.index + s.seed.mod(4)) % 4] else if (s.selected == null) "Time's up" else "Not this time", title(if (HEROES) 29.sp else 36.sp, Color.White))
        Words(
            when {
                s.mode == Mode.FAMILY -> if (s.wasRight) "${s.stake} points for ${s.team.name}" else "No points this turn"
                s.wasRight -> "${points(s.points)} points"
                else -> "You keep ${points(s.points)}"
            }, body(18.sp, Color.White, true), Modifier.padding(top = 5.dp),
        )
    }
}

/** What was picked, what was right, and something worth remembering about it. */
@Composable
private fun Learn(s: GameState, act: PlayActions, modifier: Modifier) = Column(modifier) {
    val a = s.asked
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
        if (!s.wasRight && s.selected != null) {
            Row(Modifier.fillMaxWidth().heightIn(54.dp).background(Color(0xFF6E1B1B), RoundedCornerShape(14.dp)).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                AnswerFace("ABCD"[s.selected], a.options[s.selected], Color(0xFF4A0F0F), Color.White, null, Icons.CLOSE)
            }
            Spacer(Modifier.height(8.dp))
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Cotton)) {
            Row(Modifier.fillMaxWidth().heightIn(56.dp).background(RightDeep).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                AnswerFace("ABCD"[a.correct], a.options[a.correct], Color(0xFF0F4F29), Color.White, null, Icons.CHECK)
            }
            Words(a.question.fact, body(18.sp, Ink), Modifier.padding(16.dp, 13.dp))
        }
    }
    val last = s.index + 1 >= s.total || (s.mode == Mode.SOLO && !s.wasRight)
    Block(act.next, Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(62.dp), Haldi, HaldiDeep, radius = 16.dp) {
        Words(if (last) "See how it ended" else if (s.mode == Mode.FAMILY) "Next team" else "Next question", title(22.sp, Ink))
    }
}

// ---------- between questions ----------

@Composable
private fun TurnScreen(s: GameState, act: PlayActions) = BoxWithConstraints(
    Modifier.fillMaxSize().khaddar(TEAM_COLOURS[s.team.colour]).windowInsetsPadding(WindowInsets.safeDrawing),
) {
    val wide = maxWidth > maxHeight
    val hero: @Composable (Modifier) -> Unit = { Hero(if (s.turn % 2 == 0) R.drawable.veer_idle else R.drawable.noor_idle, it) }
    val name: @Composable () -> Unit = {
        Words(s.team.name, title(44.sp, Color.White), Modifier.semantics { heading() }, center = true, maxLines = 2)
        Words("Your turn! ${s.team.level.title} level, for ${s.stake} points", body(19.sp, Color.White, true), Modifier.padding(top = 6.dp, bottom = 10.dp), center = true)
    }
    val go: @Composable () -> Unit = {
        Column(Modifier.widthIn(max = 520.dp).padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Block(act.begin, Modifier.fillMaxWidth().heightIn(68.dp), Cotton, CottonDeep, radius = 18.dp, depth = 7.dp) { Words("We're ready", title(25.sp, Ink)) }
            Scores(s)
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIcon(Icons.CLOSE, "Leave the game", act.quit, Color.Black.copy(alpha = .3f), Color.Black.copy(alpha = .3f), Color.White)
            Words("Round ${s.round} of ${s.rounds}", title(20.sp, Color.White), Modifier.padding(start = 14.dp))
        }
        if (wide) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            if (HEROES) hero(Modifier.weight(1f).fillMaxHeight())
            Column(Modifier.weight(1.1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) { name(); go() }
        } else {
            Column(Modifier.weight(1f).widthIn(max = 520.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = if (HEROES) Arrangement.Bottom else Arrangement.Center) {
                name(); hero(Modifier.weight(1f, fill = false).heightIn(max = 400.dp).fillMaxWidth())
            }
            go()
        }
    }
}

/** Something to look at with buttons under it, or beside it when the screen is short. */
@Composable
private fun Ending(ground: Color, content: @Composable (tight: Boolean) -> Unit, buttons: @Composable () -> Unit) = BoxWithConstraints(
    Modifier.fillMaxSize().khaddar(ground).windowInsetsPadding(WindowInsets.safeDrawing),
) {
    val tight = maxHeight < 700.dp
    val main: @Composable (Modifier) -> Unit = { m ->
        BoxWithConstraints(m, contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 560.dp).verticalScroll(rememberScrollState()).heightIn(min = maxHeight).fillMaxWidth().padding(18.dp, 14.dp, 18.dp, 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            ) { content(tight) }
        }
    }
    if (maxWidth > maxHeight && maxHeight < 620.dp) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        main(Modifier.weight(1.5f).fillMaxHeight())
        Column(Modifier.weight(1f).padding(end = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { buttons() }
    } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        main(Modifier.weight(1f).fillMaxWidth())
        Column(Modifier.widthIn(max = 560.dp).padding(18.dp, 6.dp, 18.dp, 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { buttons() }
    }
}

@Composable
private fun sewing(key: Any): Float {
    val a = remember(key) { Animatable(0f) }
    LaunchedEffect(key) { a.animateTo(1f, tween(900)) }
    return a.value
}

@Composable
private fun MilestoneScreen(s: GameState, act: PlayActions) = Ending(FeroziDeep, { tight ->
    Words(if (s.index == 5) "Five rows stitched!" else "Ten rows stitched!", title(34.sp, Color.White), Modifier.semantics { heading() }, center = true)
    if (HEROES) Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.Center) { Hero(R.drawable.noor_happy, Modifier.height(if (tight) 112.dp else 170.dp)); Hero(R.drawable.veer_happy, Modifier.height(if (tight) 112.dp else 170.dp)) }
    Words("${points(s.points)} points are knotted in tight. Nothing can take them away now.", body(18.sp, Color.White, true), center = true)
    ClothPiece(s.seed, s.level, s.index, if (tight) 13.dp else 20.dp, Modifier.fillMaxWidth(if (tight) .7f else .86f), sewing(s.index))
}) { Block(act.next, Modifier.fillMaxWidth().heightIn(66.dp), Haldi, HaldiDeep, radius = 18.dp, depth = 7.dp) { Words("Keep climbing", title(24.sp, Ink)) } }

@Composable
private fun ResultScreen(s: GameState, act: PlayActions) {
    val whole = s.index >= s.total
    Ending(if (whole) Color(0xFFC94C06) else FeroziDeep, { tight ->
        Words(
            when { whole -> "Sava lakh! The whole cloth!"; s.walked -> "Good stop"; s.index >= 10 -> "What a climb!"; s.index >= 5 -> "Shabash!"; else -> "Chardi kala!" },
            title(36.sp, Color.White), Modifier.semantics { heading() }, center = true,
        )
        Words("${points(s.points)} points", title(27.sp, Color(0xFFFFE08A)))
        Words(
            if (s.newBest) "Your best ever at ${s.level.title}" else "${s.index} of ${s.total} rows stitched at ${s.level.title}",
            body(18.sp, Color.White, true), center = true,
        )
        if (s.index > 0) {
            ClothPiece(s.seed, s.level, s.index, if (tight) 12.dp else if (whole) 22.dp else 15.dp, Modifier.fillMaxWidth(if (whole && !tight) .9f else .62f), sewing("end"))
            Words("It's hanging in My cloths.", body(16.sp, Color.White))
        } else Hero(R.drawable.veer_oops, Modifier.height(210.dp))
        s.missed.forEach { m ->
            Column(Modifier.fillMaxWidth().background(Cotton, RoundedCornerShape(14.dp)).padding(16.dp, 13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Words("The one that got away", title(17.sp, Rani))
                Words(m.question, body(17.sp, Ink)); Words(m.answer, title(21.sp, RightDeep))
            }
        }
    }) {
        Block(act.again, Modifier.fillMaxWidth().heightIn(66.dp), Haldi, HaldiDeep, radius = 18.dp, depth = 7.dp) { Words("Play again", title(24.sp, Ink)) }
        Block(act.home, Modifier.fillMaxWidth().heightIn(54.dp), Cotton, CottonDeep) { Words("Home", title(19.sp, Ink)) }
    }
}

@Composable
private fun PodiumScreen(s: GameState, act: PlayActions) {
    val order = s.teams.sortedByDescending { it.points }
    val top = order.filter { it.points == order.first().points }
    Ending(Surmai, { tight ->
        Words(if (top.size > 1) "It's a draw!" else "Shabash, ${top[0].name}!", title(38.sp, Color.White), Modifier.semantics { heading() }, center = true)
        Words(if (top.size > 1) top.joinToString(" and ") { it.name } else "Everyone learned something today", body(18.sp, Color.White, true), center = true)
        if (HEROES) Row(horizontalArrangement = Arrangement.Center) {
            val h = if (tight) 120.dp else 190.dp; Hero(R.drawable.veer_happy, Modifier.height(h)); Hero(R.drawable.noor_happy, Modifier.height(h))
        }
        order.forEach { t ->
            val place = order.count { it.points > t.points } + 1
            Row(Modifier.fillMaxWidth().background(TEAM_COLOURS[t.colour], RoundedCornerShape(14.dp)).padding(14.dp, 11.dp).semantics(true) {}, verticalAlignment = Alignment.CenterVertically) {
                Words("$place", title(28.sp, Color.White), Modifier.width(34.dp))
                Column(Modifier.weight(1f)) { Words(t.name, title(21.sp, Color.White), maxLines = 1); Words("${t.right} right at ${t.level.title}", body(15.sp, Color.White)) }
                Words(points(t.points), title(26.sp, Color.White))
            }
        }
        s.missed.takeIf { it.isNotEmpty() }?.let { missed ->
            Column(Modifier.fillMaxWidth().background(Cotton, RoundedCornerShape(14.dp)).padding(16.dp, 13.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Words("Talk about these together", title(19.sp, Rani))
                missed.take(6).forEach { m -> Column { Words(m.question, body(16.sp, Ink)); Words(m.answer, title(19.sp, RightDeep), Modifier.padding(top = 3.dp)) } }
            }
        }
    }) {
        Block(act.again, Modifier.fillMaxWidth().heightIn(66.dp), Haldi, HaldiDeep, radius = 18.dp, depth = 7.dp) { Words("Rematch", title(24.sp, Ink)) }
        Block(act.home, Modifier.fillMaxWidth().heightIn(54.dp), Cotton, CottonDeep) { Words("Home", title(19.sp, Ink)) }
    }
}
