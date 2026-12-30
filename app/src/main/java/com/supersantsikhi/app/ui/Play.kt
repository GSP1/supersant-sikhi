package com.supersantsikhi.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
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
import com.supersantsikhi.app.game.GameState
import com.supersantsikhi.app.game.LADDER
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

private enum class Pose { READY, THINK, HAPPY, OOPS }

/** Veer and Noor take turns, question by question or team by team. */
private fun GameState.hero(pose: Pose) = if ((if (mode == Mode.FAMILY) turn else index) % 2 == 0) when (pose) {
    Pose.READY -> R.drawable.veer_idle; Pose.THINK -> R.drawable.veer_think; Pose.HAPPY -> R.drawable.veer_happy; Pose.OOPS -> R.drawable.veer_oops
} else when (pose) {
    Pose.READY -> R.drawable.noor_idle; Pose.THINK -> R.drawable.noor_think; Pose.HAPPY -> R.drawable.noor_happy; Pose.OOPS -> R.drawable.noor_oops
}

/** Jumps in beside the verdict. */
@Composable
private fun Cheer(s: GameState, modifier: Modifier) {
    val hop = remember { Animatable(.7f) }
    LaunchedEffect(Unit) { hop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)) }
    Cast3D(s.hero(if (s.wasRight) Pose.HAPPY else Pose.OOPS), modifier.graphicsLayer { scaleX = hop.value; scaleY = hop.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, 1f) })
}

// ---------- the question ----------

/** The studio lights follow the game: down while an answer is locked in, up in green when it is right. */
@Composable
private fun QuestionScreen(s: GameState, act: PlayActions) {
    val glow = animateColorAsState(
        when { s.phase == Phase.LOCKED -> Color(0xFF13297C); s.phase != Phase.REVEALED -> Royal; s.wasRight -> Color(0xFF12805A); else -> Color(0xFF55307F) }, tween(500), label = "lights",
    )
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds().stage { glow.value }.windowInsetsPadding(safe())) {
        val wide = maxWidth > maxHeight && maxWidth > 560.dp
        val low = LocalTv.current || maxHeight < if (wide) 480.dp else 700.dp
        val side = if (wide) 20.dp else if (maxWidth > 600.dp) 40.dp else 14.dp
        val gap = if (low) 8.dp else 12.dp
        // The clock ticks every second. Everything that doesn't show it gets [still], which stays the same object, and is skipped.
        val still = remember(s.copy(timeLeft = 0)) { s }
        val big = 1f + (LocalDensity.current.fontScale - 1f).coerceAtLeast(0f) * .6f
        val ask = (if (low) (if (wide) 66.dp else 88.dp) else (if (wide) 96.dp else 118.dp)) * big
        // Split screen, or very large words on a small phone: let the page scroll under the main button, which always stays in sight.
        val room = maxHeight - ask - (if (wide) 108.dp else 216.dp) * big - 48.dp - gap * 5 - if (wide && low) 0.dp else 56.dp
        val squashed = room < if (wide) 72.dp else 126.dp
        val scroll = rememberScrollState()
        LaunchedEffect(still.asked, s.phase == Phase.REVEALED) { scroll.scrollTo(0) }
        Column(Modifier.fillMaxSize().padding(bottom = gap), verticalArrangement = Arrangement.spacedBy(gap)) {
        Column(Modifier.weight(1f).then(if (squashed) Modifier.verticalScroll(scroll) else Modifier).padding(horizontal = side), verticalArrangement = Arrangement.spacedBy(gap)) {
            if (!(wide && low)) TopBar(still, act)
            val top = if (squashed) Modifier.height(if (wide) 150.dp else 172.dp) else Modifier.weight(1f)
            if (wide) StageWide(s, still, act, low, top) else StageTall(s, still, act, low, top)
            Question(still, ask)
            Answers(still, act, if (low) 48.dp else 58.dp, wide)
        }
        Box(Modifier.padding(horizontal = side)) {
            if (s.phase == Phase.REVEALED) Onward(still, act, if (low) 48.dp else 60.dp) else LockIn(still, act, if (low) 48.dp else 60.dp, more = squashed && scroll.canScrollForward)
        }
        }
    }
}

@Composable
private fun TopBar(s: GameState, act: PlayActions) = Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    RoundIcon(Icons.CLOSE, "Leave the game", act.quit)
    Where(s, Modifier.weight(1f))
    RoundIcon(Icons.SPEAKER, "Read it aloud", act.aloud)
}

@Composable
private fun Where(s: GameState, modifier: Modifier) = Column(modifier.padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
    if (s.mode == Mode.FAMILY) {
        Words(s.team.name, title(21.sp, Pale), maxLines = 1)
        Words("Round ${s.round} of ${s.rounds}, for ${points(s.stake)}", body(15.sp, Pale), maxLines = 1)
    } else {
        Words("For ${points(s.stake)}", title(23.sp, Kesri), maxLines = 1)
        Words("Question ${minOf(s.index + 1, s.total)} of ${s.total}, ${s.level.title}", body(15.sp, Pale), maxLines = 1)
    }
}

/** Scales while drawing only, so a bounce doesn't rebuild the screen sixty times a second. */
private fun Modifier.grow(by: () -> Float) = graphicsLayer { val k = by(); scaleX = k; scaleY = k }

private val GameState.speaking get() = phase != Phase.REVEALED && (sangatTalk || bibi != null || retry)

/** Upright: lifelines on the left, shield and clock in the middle, the points on the right. */
@Composable
private fun StageTall(s: GameState, still: GameState, act: PlayActions, low: Boolean, modifier: Modifier) = Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    if (s.phase == Phase.REVEALED) {
        Learned(still, Modifier.weight(1f).fillMaxHeight(), hero = true)
        if (!low) Ladder(still, Modifier.width(134.dp).fillMaxHeight())
    } else {
        Lifelines(still, act, if (low) 2 else 1, Modifier.width(if (low) 128.dp else 76.dp).fillMaxHeight())
        if (s.speaking) Aside(s, act, Modifier.weight(1f).fillMaxHeight()) else {
            Middle(s, !low, Modifier.weight(1f).fillMaxHeight())
            Ladder(still, Modifier.width(if (low) 122.dp else 134.dp).fillMaxHeight())
        }
    }
}

/** On its side, or on a tablet: the same three, with room to spread. */
@Composable
private fun StageWide(s: GameState, still: GameState, act: PlayActions, low: Boolean, modifier: Modifier) = Row(
    modifier.fillMaxWidth().padding(top = if (low) 8.dp else 0.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
) {
    if (low) Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.SpaceEvenly) {
        RoundIcon(Icons.CLOSE, "Leave the game", act.quit); RoundIcon(Icons.SPEAKER, "Read it aloud", act.aloud)
    }
    if (s.phase == Phase.REVEALED) BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
        val room = maxWidth > 400.dp
        val hero = minOf(maxHeight * .8f, maxWidth * .36f)
        Row(Modifier.fillMaxSize(), Arrangement.spacedBy(10.dp)) {
            Learned(still, Modifier.weight(1f).fillMaxHeight())
            if (room) Cheer(still, Modifier.width(hero).fillMaxHeight())
        }
    } else {
        Lifelines(still, act, 2, Modifier.width(if (low) 190.dp else 230.dp).fillMaxHeight())
        if (s.speaking) Aside(s, act, Modifier.weight(1f).fillMaxHeight()) else Middle(s, true, Modifier.weight(1f).fillMaxHeight())
    }
    if (!s.speaking) Ladder(still, Modifier.width(if (low) 170.dp else 230.dp).fillMaxHeight())
}

@Composable
private fun Middle(s: GameState, both: Boolean, modifier: Modifier) = BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
    val two = both && s.timed && maxHeight > 190.dp
    val size = minOf(maxWidth, if (two) (maxHeight - 14.dp) / 2 else maxHeight, 190.dp).coerceAtLeast(24.dp)
    Column(verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (two || !s.timed) Shield(size)
        if (s.timed) Clock(s, size)
    }
}

/** A ring of lights. One goes out every second. */
@Composable
private fun Clock(s: GameState, size: Dp) {
    val full = s.playing.seconds.coerceAtLeast(1)
    val low = s.timeLeft <= 5
    Box(Modifier.size(size).clearAndSetSemantics { contentDescription = if (s.sangatTalk) "The clock is stopped" else "${s.timeLeft} seconds left" }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2; val c = center
            drawCircle(Night.copy(alpha = .8f), r); drawCircle(Line, r - 1.dp.toPx(), style = Stroke(2.dp.toPx())); drawCircle(Line.copy(alpha = .55f), r * .7f, style = Stroke(1.dp.toPx()))
            val step = 360f / full
            for (i in 0 until full) rotate(step * (i + .5f), c) {
                val on = i < s.timeLeft
                drawLine(if (!on) Line.copy(alpha = .28f) else if (low) Color(0xFFFF6A5E) else if (i % 5 == 0) KesriLight else Kesri,
                    Offset(c.x, c.y - r * .92f), Offset(c.x, c.y - r * .76f), (r * 6.283f * .84f / full * .56f), StrokeCap.Round)
            }
        }
        Words("${s.timeLeft}", title((size.value * .36f / LocalDensity.current.fontScale).sp, if (low) Color(0xFFFFB3AB) else Pale), maxLines = 1)
    }
}

/** Fifteen steps to sava lakh, or as many as fit around this one. Every climbed step has its star. */
@Composable
private fun Ladder(s: GameState, modifier: Modifier) {
    if (s.mode == Mode.FAMILY) return Scores(s, modifier)
    val done = s.rows
    BoxWithConstraints(modifier.box().padding(vertical = 7.dp).clearAndSetSemantics { contentDescription = "$done of ${s.total} steps climbed, playing for ${points(s.stake)}" }, contentAlignment = Alignment.Center) {
        val count = (maxHeight / 17.dp).toInt().coerceIn(3, 15)
        val high = minOf(maxHeight / count, 30.dp).coerceAtLeast(8.dp)
        val from = (s.index - count / 3).coerceIn(0, 15 - count)
        val text = (minOf(high.value * .66f, 18f) / LocalDensity.current.fontScale).sp
        Column {
            for (i in from + count - 1 downTo from) {
                val here = i == s.index; val ink = if (here) Dark else if (i + 1 in SAFE) Color.White else Kesri
                Row(Modifier.fillMaxWidth().height(high).padding(horizontal = 4.dp).then(if (here) Modifier.background(Kesri, Pointed) else Modifier).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Words("${i + 1}", title(text, ink).copy(textAlign = TextAlign.End), Modifier.width(high.coerceAtLeast(20.dp)), maxLines = 1)
                    Box(Modifier.width(high + 4.dp), contentAlignment = Alignment.Center) {
                        if (i < done) {
                            val pop = remember { Animatable(if (i == done - 1 && s.phase == Phase.REVEALED) .1f else 1f) }
                            LaunchedEffect(Unit) { pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
                            Box(Modifier.grow { pop.value }) { Icon(Icons.STAR, ink, high * .72f) }
                        } else if (here) Diamond(high * .42f, Dark)
                    }
                    Words(points(LADDER[i]), title(text, ink), Modifier.weight(1f), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun Diamond(size: Dp, colour: Color) = Canvas(Modifier.size(size)) {
    val w = this.size.width; drawPath(Path().apply { moveTo(w / 2, 0f); lineTo(w, w / 2); lineTo(w / 2, w); lineTo(0f, w / 2); close() }, colour)
}

/** The teams, in the place where the ladder stands in a solo game. */
@Composable
private fun Scores(s: GameState, modifier: Modifier) = BoxWithConstraints(modifier.box().padding(7.dp)) {
    val high = (maxHeight - 4.dp * (s.teams.size - 1)) / s.teams.size
    val type = (high.value * .62f / LocalDensity.current.fontScale).coerceIn(6f, 16f)
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) {
    s.teams.forEachIndexed { i, t ->
        val now = i == s.turn
        Row(
            Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 48.dp).fillMaxHeight().background(TEAM_COLOURS[t.colour], RoundedCornerShape(7.dp))
                .then(if (now) Modifier.border(2.dp, Color.White, RoundedCornerShape(7.dp)) else Modifier).padding(horizontal = 7.dp)
                .semantics(true) { contentDescription = "${t.name}, ${t.points} points" + if (now) ", playing now" else "" },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Words(t.name.removePrefix("Team "), title((type * .88f).sp, Color.White), Modifier.weight(1f), maxLines = 1)
            Words(points(t.points), title(type.sp, Color.White), Modifier.padding(start = 4.dp), maxLines = 1)
        }
    }
    }
}

@Composable
private fun Question(s: GameState, height: Dp) = Box(Modifier.fillMaxWidth().height(height).wire().box(Pointed), contentAlignment = Alignment.Center) {
    BasicText(
        s.asked.question.text, Modifier.padding(horizontal = 28.dp, vertical = 8.dp).semantics { heading(); liveRegion = LiveRegionMode.Polite },
        style = body(26.sp, Color.White, true).copy(textAlign = TextAlign.Center, lineHeight = 1.2.em),
        autoSize = TextAutoSize.StepBased(13.sp, 26.sp, 1.sp),
    )
}

/** Bibi Ji's advice, a forgiven mistake, or the room talking it over. The clock stays in sight. */
@Composable
private fun Aside(s: GameState, act: PlayActions, modifier: Modifier) = BoxWithConstraints(modifier.box().semantics { liveRegion = LiveRegionMode.Polite }) {
    val beside = maxWidth > 330.dp
    val roomy = maxWidth > 400.dp
    val cramped = maxHeight < 230.dp
    val art = (if (beside) minOf(maxHeight - 28.dp, 110.dp) else if (cramped) 46.dp else minOf(maxHeight * .36f, 110.dp)).coerceAtLeast(24.dp)
    val bibi = s.bibi?.takeIf { !s.sangatTalk }
    val clock: @Composable () -> Unit = { if (s.timed) Clock(s, minOf(art, 88.dp)) }
    val ready: @Composable (Modifier) -> Unit = { m -> if (s.sangatTalk && s.timed) Block(act.endTalk, m.startsHere().heightIn(48.dp), Kesri, KesriLight) { Words("Ready", title(19.sp, Dark)) } }
    val words: @Composable (Modifier) -> Unit = { m ->
        if (bibi != null) BasicText(bibi, m, style = body(19.sp, Pale, true).copy(lineHeight = 1.26.em), autoSize = TextAutoSize.StepBased(12.sp, 19.sp, 1.sp))
        else Column(m, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Words(if (s.sangatTalk) "Ask the room!" else "Chardi kala! Have another go.", title(20.sp, Kesri))
            if (!s.sangatTalk) Words(when (s.chances) { 0 -> "That was your last second chance."; 1 -> "1 second chance left."; else -> "${s.chances} second chances left." }, body(17.sp, Pale))
            else if (beside || !cramped) Words(if (s.timed) "The clock is stopped. Anyone can help." else "Anyone can help.", body(17.sp, Pale))
        }
    }
    val maxHeight = maxHeight
    if (beside) Row(Modifier.fillMaxSize().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (bibi != null) Bibi(art) else if (roomy) Cast3D(s.hero(Pose.THINK), Modifier.height(minOf(maxHeight - 28.dp, 150.dp)))
        words(Modifier.weight(1f)); if (s.sangatTalk && s.timed) ready(Modifier) else clock()
    } else Column(Modifier.fillMaxSize().padding(if (cramped) 10.dp else 14.dp), verticalArrangement = Arrangement.spacedBy(if (cramped) 7.dp else 12.dp, Alignment.CenterVertically)) {
        if (!(cramped && s.sangatTalk)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) { if (bibi != null) Bibi(art) else Cast3D(s.hero(Pose.THINK), Modifier.height(if (s.sangatTalk) minOf(art, 90.dp) else if (cramped) art else minOf(maxHeight * .4f, 130.dp))); clock() }
        words(Modifier.fillMaxWidth().weight(1f, fill = false)); ready(Modifier.fillMaxWidth())
    }
}

/** Head and shoulders in a round frame. */
@Composable
private fun Bibi(size: Dp) = Box(Modifier.size(size).clip(CircleShape).background(PanelUp).border(2.dp, Sky, CircleShape), contentAlignment = Alignment.TopCenter) {
    Cast3D(R.drawable.bibi, Modifier.padding(top = size * .04f).size(size, size * 1.27f).graphicsLayer { scaleX = 1.6f; scaleY = 1.6f; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, .03f) }, align = Alignment.TopCenter)
}

@Composable
private fun Answers(s: GameState, act: PlayActions, height: Dp, two: Boolean) {
    val gap = if (height < 55.dp) 6.dp else 9.dp
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        (0..3).chunked(if (two) 2 else 1).forEach { line ->
            Row(Modifier.wire(), horizontalArrangement = Arrangement.spacedBy(18.dp)) { line.forEach { Answer(s, it, act, height, Modifier.weight(1f)) } }
        }
    }
}

@Composable
private fun Answer(s: GameState, i: Int, act: PlayActions, height: Dp, modifier: Modifier) {
    val shown = s.phase == Phase.REVEALED; val busy = s.phase != Phase.ASKING
    val picked = s.selected == i; val right = shown && i == s.asked.correct; val wrong = shown && picked && !right
    val gone = i in s.removed && !right
    val quiet = gone || busy && !picked && !right
    val face = when { right -> Right; wrong -> Wrong; picked -> Kesri; else -> Panel }
    val edge = when { right -> Leaf; wrong -> Color(0xFFFF9C94); picked -> KesriLight; gone -> Line.copy(alpha = .4f); else -> Line }
    val ink = if (picked && !shown) Dark else Color.White
    val share = s.poll?.get(i)?.takeIf { !gone && !shown }
    val flash = remember(right) { Animatable(if (right) 1.05f else 1f) }
    LaunchedEffect(right) { flash.animateTo(1f, spring(Spring.DampingRatioHighBouncy, Spring.StiffnessMediumLow)) }
    val option = s.asked.options[i]
    Block(
        { act.select(i) }, modifier.startsHere(s.asked, s.team.used.size, s.chances, on = s.phase == Phase.ASKING && s.selected == null && !(s.sangatTalk && s.timed) && i == (0..3).first { it !in s.removed }).heightIn(height).grow { flash.value }, face, edge, enabled = !gone && !busy, padding = 0.dp,
        label = "${"ABCD"[i]}, $option" + when { right -> ", right answer"; wrong -> ", not right"; gone -> ", ruled out"; picked -> ", picked"; else -> "" } + (share?.let { ", $it percent" } ?: ""),
    ) {
        // Words dim but the bar stays solid, so the wire never shows through it.
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp).graphicsLayer { alpha = if (gone) .25f else if (quiet) .5f else 1f }, verticalAlignment = Alignment.CenterVertically) {
            if (right || wrong) Icon(if (right) Icons.CHECK else Icons.CLOSE, Color.White, 22.dp) else Diamond(9.dp, if (ink == Dark) Dark else Kesri)
            Words("${"ABCD"[i]}:", title(20.sp, if (ink == Dark) Dark else if (shown) Color.White else Kesri), Modifier.padding(start = 7.dp, end = 9.dp))
            Words(if (gone) "" else option, body(19.sp, ink, true), Modifier.weight(1f).padding(vertical = 5.dp))
            if (share != null) Row(Modifier.padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp, 34.dp).background(Color.White.copy(alpha = .16f), RoundedCornerShape(2.dp)), contentAlignment = Alignment.BottomCenter) {
                    Box(Modifier.size(9.dp, 34.dp * (share / 100f)).background(if (picked) Dark else Sky, RoundedCornerShape(2.dp)))
                }
                Words("$share%", title(17.sp, ink).copy(textAlign = TextAlign.End), Modifier.width(44.dp))
            }
        }
    }
}

@Composable
private fun LockIn(s: GameState, act: PlayActions, height: Dp, more: Boolean) {
    val none = s.selected == null
    val beat = if (s.phase == Phase.LOCKED) {
        val t = rememberInfiniteTransition(label = "wait")
        t.animateFloat(1f, .97f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "wait")
    } else null
    Block(act.lock, Modifier.startsHere(s.selected, on = !none && s.phase == Phase.ASKING).fillMaxWidth().heightIn(height).grow { beat?.value ?: 1f }, if (none) Night else Kesri, if (none) Line.copy(alpha = .35f) else KesriLight, enabled = !none && s.phase == Phase.ASKING) {
        Words(if (s.phase == Phase.LOCKED) "Locked in..." else if (none && more) "Scroll for the answers" else if (none) "Pick an answer" else "Lock it in", title(22.sp, if (none) Pale.copy(alpha = .75f) else Dark))
    }
}

/** Four ovals. One that has been spent is crossed out, just as on the show. */
@Composable
private fun Lifelines(s: GameState, act: PlayActions, columns: Int, modifier: Modifier) = BoxWithConstraints(modifier.box().padding(5.dp)) {
    val lines = Lifeline.entries.chunked(columns)
    val each = maxHeight / lines.size
    val named = each > 62.dp
    val oval = (if (named) minOf(each - 32.dp, 56.dp) else minOf(each - 6.dp, 50.dp)).coerceAtLeast(20.dp)
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
        lines.forEach { line ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                line.forEach { l ->
                    val used = l in s.team.used
                    val can = !used && s.phase == Phase.ASKING && !(l == Lifeline.HALF && s.removed.size >= 2)
                    var on by remember { mutableStateOf(false) }
                    Column(
                        Modifier.onFocusChanged { on = it.isFocused }.clickable(null, null, enabled = can, role = Role.Button) { act.use(l) }
                            .semantics { contentDescription = l.title + if (used) ", used" else "" }, horizontalAlignment = Alignment.CenterHorizontally, 
                    ) {
                        val faint = if (can) 1f else .4f
                        Box(Modifier.clearAndSetSemantics {}.size(minOf(oval * 1.42f, 62.dp), oval).box(OVAL, if (on) PanelUp else Color(0xFF0B0F26), Sky.copy(alpha = faint)).then(if (on) Modifier.border(5.dp, Color.White, OVAL) else Modifier), contentAlignment = Alignment.Center) {
                            Box(Modifier.graphicsLayer { alpha = faint }) {
                                if (l == Lifeline.HALF) Words("50:50", title((minOf(17f, oval.value * .36f) / LocalDensity.current.fontScale).sp, Pale), maxLines = 1)
                                else if (l == Lifeline.BIBI) Bibi(oval * .74f)
                                else Icon(if (l == Lifeline.SANGAT) Icons.PEOPLE else Icons.SWAP, Pale, oval * .56f)
                            }
                            if (used) Canvas(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
                                val w = 4.dp.toPx(); val red = Color(0xFFFF5A4F)
                                drawLine(red, Offset.Zero, Offset(size.width, size.height), w, StrokeCap.Round); drawLine(red, Offset(size.width, 0f), Offset(0f, size.height), w, StrokeCap.Round)
                            }
                        }
                        if (named) Words(l.short, body((14f / LocalDensity.current.fontScale.coerceAtLeast(1f)).sp, Pale.copy(alpha = if (can) 1f else .6f), true), Modifier.clearAndSetSemantics {}, maxLines = 1)
                    }
                }
            }
        }
    }
}
private val OVAL = RoundedCornerShape(50)

/** The verdict, and something worth remembering about the answer. */
@Composable
private fun Learned(s: GameState, modifier: Modifier, hero: Boolean = false) {
    val hop = remember { Animatable(.7f) }
    LaunchedEffect(Unit) { hop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)) }
    BoxWithConstraints(modifier.box(), contentAlignment = Alignment.Center) {
        val low = maxHeight < 190.dp
        val verdict = @Composable {
            Words(if (s.wasRight) listOf("Shabash!", "Spot on!", "Brilliant!", "Yes!")[(s.index + s.seed.mod(4)) % 4] else if (s.selected == null) "Time's up" else "Not this time", title(if (low) 25.sp else 32.sp, if (s.wasRight) Leaf else Color.White), Modifier.grow { hop.value })
        }
        val score = @Composable {
            Words(
                when {
                    s.mode == Mode.FAMILY -> if (s.wasRight) "${s.stake} points for ${s.team.name}" else "No points this turn"
                    s.wasRight -> "${points(s.points)} points"
                    else -> "You keep ${points(s.points)}"
                }, body(17.sp, Pale, true),
            )
        }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp, 12.dp).semantics { liveRegion = LiveRegionMode.Assertive }, verticalArrangement = Arrangement.spacedBy(if (low) 6.dp else 9.dp)) {
            if (low && this@BoxWithConstraints.maxWidth > 260.dp) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { verdict(); score() }
            else if (hero && this@BoxWithConstraints.maxHeight > 250.dp) {
                verdict()
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f)) { score() }; Cheer(s, Modifier.height(minOf(this@BoxWithConstraints.maxHeight * .38f, 150.dp))) }
            } else { verdict(); score() }
            Words(s.asked.question.fact, body(18.sp, Pale))
        }
    }
}

@Composable
private fun Onward(s: GameState, act: PlayActions, height: Dp) = Block(act.next, Modifier.startsHere().fillMaxWidth().heightIn(height), Kesri, KesriLight) {
    val last = s.index + 1 >= s.total || (s.mode == Mode.SOLO && !s.wasRight)
    Words(if (last) "See how it ended" else if (s.mode == Mode.FAMILY) "Next team" else "Next question", title(22.sp, Dark))
}

// ---------- between questions ----------

@Composable
private fun TurnScreen(s: GameState, act: PlayActions) = BoxWithConstraints(
    Modifier.fillMaxSize().clipToBounds().stage(TEAM_COLOURS[s.team.colour]).windowInsetsPadding(safe()),
) {
    val wide = maxWidth > maxHeight
    // Whatever room is left once the name and the button are in. If that is too little, the scores wait for the next screen.
    val board = minOf((s.teams.size * 44 + 14).dp, if (wide) 170.dp else 280.dp, maxHeight - 290.dp * LocalDensity.current.fontScale.coerceAtLeast(1f))
    val hero: @Composable (Modifier) -> Unit = { Cast3D(s.hero(Pose.READY), it) }
    val name: @Composable () -> Unit = {
        Words(s.team.name, title(44.sp, Color.White), Modifier.semantics { heading() }, center = true, maxLines = 2)
        Words("Your turn! ${s.team.level.title} level, for ${s.stake} points", body(19.sp, Color.White, true), Modifier.padding(top = 6.dp, bottom = 10.dp), center = true)
    }
    val go: @Composable () -> Unit = {
        Column(Modifier.widthIn(max = 520.dp).padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Block(act.begin, Modifier.startsHere(s.turn, s.index).fillMaxWidth().heightIn(68.dp), Kesri, KesriLight) { Words("We're ready", title(25.sp, Dark)) }
            if (board >= (s.teams.size * 24).dp) Scores(s, Modifier.fillMaxWidth().height(board))
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIcon(Icons.CLOSE, "Leave the game", act.quit)
            Words("Round ${s.round} of ${s.rounds}", title(20.sp, Color.White), Modifier.padding(start = 14.dp))
        }
        if (wide) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            hero(Modifier.weight(1f).fillMaxHeight())
            Column(Modifier.weight(1.1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) { name(); go() }
        } else {
            Column(Modifier.weight(1f).widthIn(max = 520.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                name(); hero(Modifier.weight(1f, fill = false).heightIn(max = 400.dp).fillMaxWidth())
            }
            go()
        }
    }
}

/** Something to look at with buttons under it, or beside it when the screen is short. */
@Composable
private fun Ending(ground: Color, content: @Composable (tight: Boolean) -> Unit, buttons: @Composable () -> Unit) = BoxWithConstraints(
    Modifier.fillMaxSize().clipToBounds().stage(ground).windowInsetsPadding(safe()),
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
    if (maxWidth > maxHeight && maxHeight < 620.dp && maxWidth > 520.dp) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        main(Modifier.weight(1.5f).fillMaxHeight())
        Column(Modifier.weight(1f).padding(end = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { buttons() }
    } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        main(Modifier.weight(1f).fillMaxWidth())
        Column(Modifier.widthIn(max = 560.dp).padding(18.dp, 6.dp, 18.dp, 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { buttons() }
    }
}

@Composable
private fun MilestoneScreen(s: GameState, act: PlayActions) = Ending(Royal, { tight ->
    Words(if (s.index == 5) "Five right answers!" else "Ten right answers!", title(34.sp, Color.White), Modifier.semantics { heading() }, center = true)
    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.Center) { Cast3D(R.drawable.noor_happy, Modifier.height(if (tight) 112.dp else 170.dp)); Cast3D(R.drawable.veer_happy, Modifier.height(if (tight) 112.dp else 170.dp)) }
    Words("${points(s.points)} points are safe now. Nothing can take them away.", body(18.sp, Color.White, true), center = true)
    Stars(s.index, if (tight) 24.dp else 34.dp)
}) { Block(act.next, Modifier.startsHere().fillMaxWidth().heightIn(66.dp), Kesri, KesriLight) { Words("Keep climbing", title(24.sp, Dark)) } }

@Composable
private fun ResultScreen(s: GameState, act: PlayActions) {
    val whole = s.index >= s.total
    Ending(if (whole) Color(0xFFB8520A) else Royal, { tight ->
        Words(
            when { whole -> "Sava lakh! All fifteen!"; s.walked -> "Good stop"; s.index >= 10 -> "What a climb!"; s.index >= 5 -> "Shabash!"; else -> "Chardi kala!" },
            title(36.sp, Color.White), Modifier.semantics { heading() }, center = true,
        )
        if (whole && !tight) Row(horizontalArrangement = Arrangement.Center) { Cast3D(R.drawable.veer_happy, Modifier.height(132.dp)); Cast3D(R.drawable.noor_happy, Modifier.height(132.dp)) }
        Words("${points(s.points)} points", title(27.sp, Kesri))
        Words(
            if (s.newBest) "Your best ever at ${s.level.title}" else "${s.index} of ${s.total} right at ${s.level.title}",
            body(18.sp, Color.White, true), center = true,
        )
        if (s.index > 0) {
            Stars(s.index, if (tight) 22.dp else if (whole) 38.dp else 30.dp)
            Words("Saved with your trophies.", body(16.sp, Color.White))
        } else Cast3D(s.hero(Pose.OOPS), Modifier.height(210.dp))
        s.missed.forEach { m ->
            Column(Modifier.readable().fillMaxWidth().box().padding(16.dp, 13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Words("The one that got away", title(17.sp, Kesri))
                Words(m.question, body(17.sp, Pale)); Words(m.answer, title(21.sp, Leaf))
            }
        }
    }) {
        Block(act.again, Modifier.startsHere().fillMaxWidth().heightIn(66.dp), Kesri, KesriLight) { Words("Play again", title(24.sp, Dark)) }
        Block(act.home, Modifier.fillMaxWidth().heightIn(54.dp), Panel, Line) { Words("Home", title(19.sp, Pale)) }
    }
}

@Composable
private fun PodiumScreen(s: GameState, act: PlayActions) {
    val order = s.teams.sortedByDescending { it.points }
    val top = order.filter { it.points == order.first().points }
    Ending(Royal, { tight ->
        Words(if (top.size > 1) "It's a draw!" else "Shabash, ${top[0].name}!", title(38.sp, Color.White), Modifier.semantics { heading() }, center = true)
        Words(if (top.size > 1) top.joinToString(" and ") { it.name } else "Everyone learned something today", body(18.sp, Color.White, true), center = true)
        Row(horizontalArrangement = Arrangement.Center) {
            val h = if (tight) 120.dp else 190.dp; Cast3D(R.drawable.veer_happy, Modifier.height(h)); Cast3D(R.drawable.noor_happy, Modifier.height(h))
        }
        order.forEach { t ->
            val place = order.count { it.points > t.points } + 1
            Row(Modifier.fillMaxWidth().box(Pointed, TEAM_COLOURS[t.colour]).padding(26.dp, 11.dp).semantics(true) {}, verticalAlignment = Alignment.CenterVertically) {
                Words("$place", title(28.sp, Color.White), Modifier.width(34.dp))
                Column(Modifier.weight(1f)) { Words(t.name, title(21.sp, Color.White), maxLines = 1); Words("${t.right} right at ${t.level.title}", body(15.sp, Color.White)) }
                Words(points(t.points), title(26.sp, Color.White))
            }
        }
        s.missed.takeIf { it.isNotEmpty() }?.let { missed ->
            Column(Modifier.readable().fillMaxWidth().box().padding(16.dp, 13.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Words("Talk about these together", title(19.sp, Kesri))
                missed.take(6).forEach { m -> Column { Words(m.question, body(16.sp, Pale)); Words(m.answer, title(19.sp, Leaf), Modifier.padding(top = 3.dp)) } }
            }
        }
    }) {
        Block(act.again, Modifier.startsHere().fillMaxWidth().heightIn(66.dp), Kesri, KesriLight) { Words("Rematch", title(24.sp, Dark)) }
        Block(act.home, Modifier.fillMaxWidth().heightIn(54.dp), Panel, Line) { Words("Home", title(19.sp, Pale)) }
    }
}
