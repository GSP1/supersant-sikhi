package com.supersantsikhi.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.supersantsikhi.app.R
import com.supersantsikhi.app.Ui
import com.supersantsikhi.app.data.Settings
import com.supersantsikhi.app.data.Updater
import com.supersantsikhi.app.game.Level
import com.supersantsikhi.app.game.Team
import java.text.DateFormat
import java.util.Date

@Composable
fun HomeScreen(ui: Ui, number: String?, onPlay: () -> Unit, onFamily: () -> Unit, onTv: () -> Unit, onTrophies: () -> Unit, onSettings: () -> Unit, updater: Updater? = null) {
    BoxWithConstraints(Modifier.fillMaxSize().stage().windowInsetsPadding(safe())) {
        val wide = maxWidth > maxHeight && maxWidth > 520.dp
        val low = maxHeight < 700.dp
        val short = maxHeight < 360.dp
        // The slip takes its room from the title, so the buttons never move under anybody's finger.
        val note: @Composable () -> Unit = { if (updater != null) UpdateNote(updater) }
        val menu: @Composable () -> Unit = {
            Column(Modifier.widthIn(max = 480.dp).then(if (short) Modifier.verticalScroll(rememberScrollState()) else Modifier).padding(18.dp, 8.dp, 18.dp, 20.dp), verticalArrangement = Arrangement.spacedBy(if (low) 10.dp else 14.dp)) {
                Block(onPlay, Modifier.startsHere(updater?.asking).fillMaxWidth().wire().heightIn(if (low) 66.dp else 78.dp), Kesri, KesriLight) {
                    Icon(Icons.PLAY, Dark, 24.dp); Spacer(Modifier.size(12.dp)); Words("Play", title(31.sp, Dark))
                }
                Choice(Icons.PEOPLE, "Family game", onFamily)
                if (!LocalTv.current) Choice(Icons.CAST, if (ui.tv != null) "Playing on the TV" else "Play on the TV", onTv, if (ui.tv != null) Leaf else Kesri)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Choice(Icons.TROPHY, "Trophies", onTrophies, modifier = Modifier.weight(1f), small = true)
                    Choice(Icons.GEAR, "Settings", onSettings, modifier = Modifier.weight(1f), small = true)
                }
                if (LocalTv.current) Words(
                    if (number == null) "This TV isn't on the home network yet. Connect it to use a phone as the remote."
                    else "Phone as the remote: open SuperSant Sikhi on it, then Play on the TV.\nThis TV's number is $number", body(16.sp, Pale), Modifier.fillMaxWidth().padding(top = 4.dp), center = true,
                )
            }
        }
        if (wide) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1.1f).fillMaxHeight().zIndex(1f), horizontalAlignment = Alignment.CenterHorizontally) { note(); Marquee(Modifier.weight(1f).fillMaxWidth()) }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { menu() }
        } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) { note(); Marquee(Modifier.weight(1f).fillMaxWidth()); menu() }
    }
}

/** The title over the two heroes. */
@Composable
private fun Marquee(modifier: Modifier) = BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
    val h = maxHeight; val w = maxWidth
    if (h > 70.dp) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(h * .05f)) {
        Cast3D(R.drawable.logo, Modifier.widthIn(max = minOf(w * .84f, h * .9f, 460.dp)), "SuperSant Sikhi", Alignment.Center)
        Box(Modifier.height(h * .55f), contentAlignment = Alignment.BottomCenter) {
            Cast3D(R.drawable.noor_idle, Modifier.height(h * .52f).offset(x = h * .18f)); Cast3D(R.drawable.veer_idle, Modifier.height(h * .55f).offset(x = -h * .18f))
        }
    }
}

@Composable
private fun Choice(icon: String, text: String, onClick: () -> Unit, tint: Color = Kesri, modifier: Modifier = Modifier.fillMaxWidth(), small: Boolean = false) =
    Block(onClick, modifier.then(if (small) Modifier else Modifier.wire()).heightIn(if (small) 50.dp else 56.dp), padding = 14.dp) {
        Icon(icon, tint, if (small) 20.dp else 24.dp); Spacer(Modifier.size(10.dp)); Words(text, title(if (small) 17.sp else 21.sp, Pale), maxLines = 1)
    }

/** Title bar and page used by everything behind the home screen. */
@Composable
fun Page(name: String, onBack: () -> Unit, startAtBack: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().stage().windowInsetsPadding(safe()), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(14.dp, 10.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIcon(Icons.BACK, "Back", onBack, Modifier.startsHere(on = startAtBack))
            Words(name, title(28.sp, Pale), Modifier.padding(start = 14.dp).semantics { heading() })
        }
        content()
    }
}

@Composable
fun LevelsScreen(ui: Ui, onBack: () -> Unit, onPick: (Level) -> Unit) = Page("Pick your level", onBack) {
    Column(
        Modifier.widthIn(max = 620.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 2.dp, 16.dp, 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Level.entries.forEachIndexed { n, l ->
            Block({ onPick(l) }, Modifier.startsHere(on = n == 0).fillMaxWidth().wire().heightIn(86.dp), padding = 22.dp) {
                Words(if (l == Level.CLIMB) "1-5" else "${n + 1}", title(if (l == Level.CLIMB) 20.sp else 28.sp, Kesri), Modifier.widthIn(min = 38.dp))
                Column(Modifier.weight(1f).padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Words(l.title, title(23.sp, Pale)); Words(l.blurb, body(15.sp, Pale))
                }
                val best = ui.best[l.ordinal]
                if (best > 0) Column(Modifier.padding(start = 8.dp), horizontalAlignment = Alignment.End) { Words("Best", body(13.sp, Pale)); Words(points(best), title(18.sp, Kesri)) }
            }
        }
    }
}

@Composable
fun FamilyScreen(ui: Ui, onBack: () -> Unit, onStart: (List<Team>, Int) -> Unit) = Page("Family game", onBack) {
    val teams = remember {
        mutableStateListOf<Team>().apply {
            // Team Rani stays rani pink, wherever it stood last time. Other names take the colours that are left.
            val saved = ui.teamNames.take(6)
            val own = saved.map { TEAM_NAMES.indexOf(it) }.let { all -> all.mapIndexed { i, c -> c.takeIf { it >= 0 && all.indexOf(c) == i } } }
            val left = TEAM_COLOURS.indices.filterTo(mutableListOf()) { it !in own }
            saved.forEachIndexed { i, n -> add(Team(n, own[i] ?: left.removeAt(0), if (i == 0) Level.EASY else Level.MEDIUM)) }
            while (size < 2) { val c = left.removeAt(0); add(Team(TEAM_NAMES[c], c, if (isEmpty()) Level.EASY else Level.MEDIUM)) }
        }
    }
    var rounds by remember { mutableIntStateOf(5) }
    Column(Modifier.widthIn(max = 620.dp).fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Words("Every team picks its own level, so little ones and grown-ups can play fairly.", body(17.sp, Pale, true))
            teams.forEachIndexed { i, t ->
                Column(Modifier.fillMaxWidth().box().padding(12.dp, 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(14.dp, 40.dp).background(TEAM_COLOURS[t.colour], RoundedCornerShape(5.dp)))
                        // Typing with a TV remote is no fun, so there the teams go by their colours.
                        if (LocalTv.current) Words(t.name, title(21.sp, Pale), Modifier.weight(1f).padding(start = 12.dp)) else BasicTextField(
                            t.name, { v -> if (i < teams.size) teams[i] = t.copy(name = v.replace("\n", "").take(16).trimEnd(Char::isHighSurrogate)) },
                            Modifier.weight(1f).heightIn(48.dp).padding(start = 12.dp, end = 8.dp).semantics { contentDescription = "Name of team ${i + 1}" },
                            textStyle = title(21.sp, Pale), singleLine = true, cursorBrush = SolidColor(Kesri),
                            decorationBox = { f -> Box(contentAlignment = Alignment.CenterStart) { if (t.name.isEmpty()) Words(TEAM_NAMES[t.colour], title(21.sp, Line)); f() } },
                        )
                        if (teams.size > 2) RoundIcon(Icons.CLOSE, "Remove ${t.name}", { if (teams.size > 2) teams.remove(t) })
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val step = { d: Int -> if (i < teams.size) teams[i] = t.copy(level = Level.single[(t.level.ordinal + d + 5) % 5]) }
                        RoundIcon(Icons.BACK, "Easier level for ${t.name}", { step(-1) })
                        Box(Modifier.weight(1f).height(48.dp).background(t.level.ground, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                            Words(t.level.title, title(20.sp, Pale))
                        }
                        RoundIcon(Icons.NEXT, "Harder level for ${t.name}", { step(1) })
                    }
                }
            }
            if (teams.size < 6) Block(
                {
                    TEAM_COLOURS.indices.firstOrNull { n -> teams.none { it.colour == n } }?.let { c -> teams.add(Team(TEAM_NAMES[c], c, Level.EASY)) }
                }, Modifier.fillMaxWidth().heightIn(56.dp), Panel, Line,
            ) { Icon(Icons.PLUS, Pale, 20.dp); Spacer(Modifier.size(10.dp)); Words("Add a team", title(19.sp, Pale)) }
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Words("Rounds", title(21.sp, Pale), Modifier.weight(1f))
                listOf(3, 5, 8).forEach { n ->
                    val on = n == rounds
                    Block({ rounds = n }, Modifier.size(56.dp), if (on) Kesri else Panel, if (on) KesriLight else Line, padding = 0.dp, shape = CircleShape, label = "$n rounds" + if (on) ", chosen" else "") {
                        Words("$n", title(22.sp, if (on) Dark else Pale))
                    }
                }
            }
        }
        Block(
            { onStart(teams.map { if (it.name.isBlank()) it.copy(name = TEAM_NAMES[it.colour]) else it.copy(name = it.name.trim()) }, rounds) },
            Modifier.startsHere().padding(16.dp, 10.dp, 16.dp, 14.dp).fillMaxWidth().heightIn(70.dp), Kesri, KesriLight,
        ) { Words("Start", title(27.sp, Dark)) }
    }
}

@Composable
fun TrophiesScreen(ui: Ui, onBack: () -> Unit) = Page("My trophies", onBack, startAtBack = true) {
    if (ui.trophies.isEmpty()) Column(
        Modifier.fillMaxSize().padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom,
    ) {
        Words("No trophies yet", title(28.sp, Pale), center = true)
        Words("Play a game by yourself, and the trophy you win will stand here.", body(18.sp, Pale, true), Modifier.padding(top = 8.dp, bottom = 20.dp).widthIn(max = 420.dp), center = true)
        Cast3D(R.drawable.noor_happy, Modifier.fillMaxWidth().heightIn(max = 380.dp))
    } else LazyVerticalGrid(
        GridCells.Adaptive(150.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 20.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(ui.trophies.asReversed()) { c ->
            val l = Level.entries[c.level.coerceIn(0, 5)]
            // Bronze, silver from the first safe step, gold from the second.
            val metal = if (c.rows >= 10) Color(0xFFFFC23D) else if (c.rows >= 5) Color(0xFFDCE4F5) else Color(0xFFE39A62)
            Column(Modifier.readable(RoundedCornerShape(16.dp)).fillMaxWidth().box(RoundedCornerShape(16.dp), l.ground).padding(12.dp, 14.dp).semantics(true) {}, Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
                Box(Modifier.size(92.dp).background(Panel, CircleShape), contentAlignment = Alignment.Center) { Icon(Icons.TROPHY, metal, 54.dp) }
                Words(points(c.points), title(25.sp, Pale), Modifier.padding(top = 6.dp), maxLines = 1)
                Words(l.title, title(17.sp, Pale), maxLines = 1)
                Words("${c.rows} of 15 right", body(15.sp, Pale, true), maxLines = 1)
                Words(DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(c.at)), body(14.sp, Pale), maxLines = 1)
            }
        }
    }
}

@Composable
fun SettingsScreen(ui: Ui, onBack: () -> Unit, onChange: (Settings) -> Unit, onFresh: () -> Unit) = Page("Settings", onBack) {
    val s = ui.settings
    Column(
        Modifier.widthIn(max = 620.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 4.dp, 16.dp, 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Toggle("Sounds", "Taps, cheers and the lock-in", s.sound, Modifier.startsHere()) { onChange(s.copy(sound = it)) }
        Toggle("Thinking music", "Plays while you work out the answer", s.music) { onChange(s.copy(music = it)) }
        Toggle("Read questions aloud", "For children who are still learning to read", s.readAloud) { onChange(s.copy(readAloud = it)) }
        Toggle("Clock", "Turn it off for a slower game", s.timer) { onChange(s.copy(timer = it)) }
        Column(Modifier.fillMaxWidth().box().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Words("Question pile", title(20.sp, Pale))
            Words("You've seen ${minOf(ui.asked, ui.bank)} of ${ui.bank}. New ones always come first.", body(16.sp, Pale))
            var sure by remember { mutableStateOf(false) }
            Block({ if (sure) { onFresh(); sure = false } else sure = true }, Modifier.fillMaxWidth().heightIn(56.dp), if (sure) Kesri else PanelUp, if (sure) KesriLight else Line) {
                Words(if (sure) "Tap again to shuffle them all back" else "Shuffle all questions back in", body(16.sp, if (sure) Dark else Pale, true), center = true)
            }
        }
        Words(
            "Everything stays on this device. No ads, no accounts, no tracking. The questions were written for children and families. If a teacher or Granthi you trust says something different, follow them.",
            body(15.sp, Pale), Modifier.readable().padding(8.dp),
        )
    }
}

@Composable
private fun Toggle(name: String, about: String, on: Boolean, modifier: Modifier = Modifier, set: (Boolean) -> Unit) = Row(
    modifier.fillMaxWidth().box().lit().toggleable(on, role = Role.Switch, onValueChange = set).padding(16.dp, 12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Words(name, title(20.sp, Pale)); Words(about, body(15.sp, Pale))
    }
    Box(
        Modifier.size(64.dp, 36.dp).background(if (on) Right else PanelUp, RoundedCornerShape(12.dp)).padding(4.dp),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(Modifier.size(28.dp).background(Pale, RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) { if (on) Icon(Icons.CHECK, Right, 18.dp) }
    }
}
