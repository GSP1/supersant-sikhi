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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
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
import com.supersantsikhi.app.R
import com.supersantsikhi.app.Ui
import com.supersantsikhi.app.art.Phulkari
import com.supersantsikhi.app.data.Settings
import com.supersantsikhi.app.game.Level
import com.supersantsikhi.app.game.Team
import java.text.DateFormat
import java.util.Date

@Composable
fun HomeScreen(ui: Ui, onPlay: () -> Unit, onFamily: () -> Unit, onTv: () -> Unit, onWall: () -> Unit, onSettings: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().khaddar(Ferozi)) {
        val wide = maxWidth > maxHeight
        val panel: @Composable (Modifier) -> Unit = { m ->
            Column(m.khaddar(Surmai)) {
                Band(remember { Phulkari.rows(1469, Level.EXPERT.skip)[2] }, 30.dp, Modifier.padding(top = 6.dp))
                Column(
                    Modifier.windowInsetsPadding(WindowInsets.safeDrawing.onlyBottom()).padding(20.dp, 14.dp, 20.dp, 14.dp).widthIn(max = 460.dp).align(Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Block(onPlay, Modifier.fillMaxWidth().heightIn(76.dp), Haldi, HaldiDeep, radius = 20.dp, depth = 8.dp) {
                        Icon(Icons.PLAY, Ink, 26.dp); Spacer(Modifier.size(12.dp)); Words("Play", title(32.sp, Ink))
                    }
                    Block(onFamily, Modifier.fillMaxWidth().heightIn(62.dp), Rani, RaniDeep, radius = 18.dp) {
                        Icon(Icons.PEOPLE, Color.White, 28.dp); Spacer(Modifier.size(12.dp)); Words("Family game", title(23.sp, Color.White))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Small(Icons.CAST, if (ui.tv != null) "On TV" else "TV", if (ui.tv != null) Haldi else Cotton, if (ui.tv != null) HaldiDeep else CottonDeep, Modifier.weight(1f), onTv)
                        Small(Icons.CLOTH, "My cloths", Cotton, CottonDeep, Modifier.weight(1f), onWall)
                        Small(Icons.GEAR, "Settings", Cotton, CottonDeep, Modifier.weight(1f), onSettings)
                    }
                }
            }
        }
        if (wide) Row(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1.1f).fillMaxHeight().windowInsetsPadding(WindowInsets.safeDrawing.onlyTopStart()), horizontalAlignment = Alignment.CenterHorizontally) {
                Logo(Modifier.padding(top = 14.dp).fillMaxWidth(.72f).widthIn(max = 420.dp))
                Heroes(Modifier.weight(1f).fillMaxWidth())
            }
            Box(Modifier.weight(1f).fillMaxHeight().khaddar(Surmai), contentAlignment = Alignment.Center) { panel(Modifier.fillMaxWidth()) }
        } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Logo(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.onlyTopStart()).padding(top = 18.dp).fillMaxWidth(.82f).widthIn(max = 460.dp))
            Heroes(Modifier.weight(1f).fillMaxWidth())
            panel(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun Logo(modifier: Modifier) = Cast3D(R.drawable.logo, modifier, "SuperSant Sikhi", Alignment.Center)

/** The two heroes stand behind the cloth, so their lower edge is always covered. Without them, a bagh hangs there instead. */
@Composable
private fun Heroes(modifier: Modifier) = BoxWithConstraints(modifier, contentAlignment = Alignment.BottomCenter) {
    if (!HEROES) {
        val rows = remember { Phulkari.rows(1699, 5) }
        val count = (maxHeight / 58.dp).toInt().coerceIn(0, 5)
        Column(Modifier.padding(bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { repeat(count) { Band(rows[it + 3], 50.dp) } }
        return@BoxWithConstraints
    }
    val h = minOf(maxHeight * .97f, maxWidth * .76f)
    Hero(R.drawable.noor_idle, Modifier.height(h * .95f).offset(x = h * .33f))
    Hero(R.drawable.veer_idle, Modifier.height(h).offset(x = -h * .33f))
}

@Composable
private fun Small(icon: String, text: String, face: Color, edge: Color, modifier: Modifier, onClick: () -> Unit) =
    Block(onClick, modifier.heightIn(66.dp), face, edge, radius = 16.dp, padding = 4.dp) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(icon, Surmai, 24.dp); Words(text, body(14.sp, Surmai, true), maxLines = 1)
        }
    }

/** Title bar and page used by everything behind the home screen. */
@Composable
fun Page(name: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().khaddar(Ferozi).windowInsetsPadding(WindowInsets.safeDrawing), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(14.dp, 10.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIcon(Icons.BACK, "Back", onBack, Cotton, CottonDeep, Surmai)
            Words(name, title(28.sp, Color.White), Modifier.padding(start = 14.dp).semantics { heading() })
        }
        content()
    }
}

@Composable
fun LevelsScreen(ui: Ui, onBack: () -> Unit, onPick: (Level) -> Unit) = Page("Pick your cloth", onBack) {
    Column(
        Modifier.widthIn(max = 620.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 2.dp, 16.dp, 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Level.entries.forEach { l ->
            val row = remember(l) { Phulkari.rows(300 + l.ordinal * 7, l.skip)[l.ordinal + 1] }
            Block({ onPick(l) }, Modifier.fillMaxWidth().heightIn(98.dp), l.ground, l.shadow, radius = 14.dp, depth = 7.dp, padding = 0.dp) {
                Column(Modifier.weight(1f)) {
                    Row(Modifier.padding(16.dp, 11.dp, 14.dp, 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Words(l.title, title(25.sp, Color.White)); Words(l.blurb, body(15.sp, Color.White))
                        }
                        val best = ui.best[l.ordinal]
                        if (best > 0) Column(Modifier.padding(start = 10.dp), horizontalAlignment = Alignment.End) {
                            Words("Best", body(13.sp, Color.White)); Words(points(best), title(19.sp, Color(0xFFFFD166)))
                        }
                    }
                    Band(row, 22.dp, Modifier.padding(bottom = 7.dp))
                }
            }
        }
    }
}

@Composable
fun FamilyScreen(ui: Ui, onBack: () -> Unit, onStart: (List<Team>, Int) -> Unit) = Page("Family game", onBack) {
    val teams = remember {
        mutableStateListOf<Team>().apply {
            val saved = ui.teamNames
            repeat(saved.size.coerceIn(2, 6)) { add(Team(saved.getOrNull(it) ?: TEAM_NAMES[it], it, if (it == 0) Level.EASY else Level.MEDIUM)) }
        }
    }
    var rounds by remember { mutableIntStateOf(5) }
    Column(Modifier.widthIn(max = 620.dp).fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Words("Every team picks its own level, so little ones and grown-ups can play fairly.", body(17.sp, Color.White, true))
            teams.forEachIndexed { i, t ->
                Column(Modifier.fillMaxWidth().background(Cotton, RoundedCornerShape(16.dp)).padding(12.dp, 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(14.dp, 40.dp).background(TEAM_COLOURS[t.colour], RoundedCornerShape(5.dp)))
                        BasicTextField(
                            t.name, { v -> teams[i] = t.copy(name = v.replace("\n", "").take(16)) },
                            Modifier.weight(1f).heightIn(48.dp).padding(start = 12.dp, end = 8.dp).semantics { contentDescription = "Name of team ${i + 1}" },
                            textStyle = title(21.sp, Ink), singleLine = true, cursorBrush = SolidColor(Rani),
                            decorationBox = { f -> Box(contentAlignment = Alignment.CenterStart) { if (t.name.isEmpty()) Words(TEAM_NAMES[t.colour], title(21.sp, Color(0xFF8A7A6A))); f() } },
                        )
                        if (teams.size > 2) RoundIcon(Icons.CLOSE, "Remove ${t.name}", { teams.removeAt(i) }, Color(0xFFEFE3CE), CottonDeep, Ink)
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val step = { d: Int -> teams[i] = t.copy(level = Level.single[(t.level.ordinal + d + 5) % 5]) }
                        RoundIcon(Icons.BACK, "Easier level for ${t.name}", { step(-1) }, Color(0xFFEFE3CE), CottonDeep, Ink)
                        Box(Modifier.weight(1f).height(48.dp).background(t.level.ground, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                            Words(t.level.title, title(20.sp, Color.White))
                        }
                        RoundIcon(Icons.NEXT, "Harder level for ${t.name}", { step(1) }, Color(0xFFEFE3CE), CottonDeep, Ink)
                    }
                }
            }
            if (teams.size < 6) Block(
                {
                    val c = TEAM_COLOURS.indices.first { n -> teams.none { it.colour == n } }
                    teams.add(Team(TEAM_NAMES[c], c, Level.EASY))
                }, Modifier.fillMaxWidth().heightIn(56.dp), Surmai, SurmaiDeep,
            ) { Icon(Icons.PLUS, Color.White, 20.dp); Spacer(Modifier.size(10.dp)); Words("Add a team", title(19.sp, Color.White)) }
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Words("Rounds", title(21.sp, Color.White), Modifier.weight(1f))
                listOf(3, 5, 8).forEach { n ->
                    val on = n == rounds
                    Block({ rounds = n }, Modifier.size(64.dp, 54.dp), if (on) Haldi else Cotton, if (on) HaldiDeep else CottonDeep, radius = 14.dp, depth = 5.dp, padding = 0.dp, label = "$n rounds" + if (on) ", chosen" else "") {
                        Words("$n", title(22.sp, Ink))
                    }
                }
            }
        }
        Block(
            { onStart(teams.map { if (it.name.isBlank()) it.copy(name = TEAM_NAMES[it.colour]) else it.copy(name = it.name.trim()) }, rounds) },
            Modifier.padding(16.dp, 10.dp, 16.dp, 14.dp).fillMaxWidth().heightIn(70.dp), Rani, RaniDeep, radius = 20.dp, depth = 7.dp,
        ) { Words("Start", title(27.sp, Color.White)) }
    }
}

@Composable
fun WallScreen(ui: Ui, onBack: () -> Unit) = Page("My cloths", onBack) {
    if (ui.cloths.isEmpty()) Column(
        Modifier.fillMaxSize().padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = if (HEROES) Arrangement.Bottom else Arrangement.Center,
    ) {
        Words("No cloths yet", title(28.sp, Color.White), center = true)
        Words("Each right answer stitches a row of your phulkari. Play a game and it will hang here.", body(18.sp, Color.White, true), Modifier.padding(top = 8.dp, bottom = 20.dp).widthIn(max = 420.dp), center = true)
        Hero(R.drawable.noor_happy, Modifier.fillMaxWidth().heightIn(max = 380.dp))
    } else LazyVerticalGrid(
        GridCells.Adaptive(150.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 20.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(ui.cloths.asReversed()) { c ->
            val l = Level.entries[c.level.coerceIn(0, 5)]
            Column(Modifier.semantics(true) {}) {
                ClothPiece(c.seed, l, c.rows, 11.dp, Modifier.fillMaxWidth())
                Words("${l.title}, ${points(c.points)}", body(16.sp, Color.White, true), Modifier.padding(top = 7.dp))
                Words(DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(c.at)), body(14.sp, Color.White))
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
        Toggle("Sounds", "Taps, cheers and the lock-in", s.sound) { onChange(s.copy(sound = it)) }
        Toggle("Thinking music", "Plays while you work out the answer", s.music) { onChange(s.copy(music = it)) }
        Toggle("Read questions aloud", "For children who are still learning to read", s.readAloud) { onChange(s.copy(readAloud = it)) }
        Toggle("Clock", "Turn it off for a slower game", s.timer) { onChange(s.copy(timer = it)) }
        Column(Modifier.fillMaxWidth().background(Cotton, RoundedCornerShape(16.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Words("Question pile", title(20.sp, Ink))
            Words("You've seen ${minOf(ui.asked, ui.bank)} of ${ui.bank}. New ones always come first.", body(16.sp, Ink))
            var sure by remember { mutableStateOf(false) }
            Block({ if (sure) { onFresh(); sure = false } else sure = true }, Modifier.fillMaxWidth().heightIn(56.dp), if (sure) Rani else Surmai, if (sure) RaniDeep else SurmaiDeep) {
                Words(if (sure) "Tap again to shuffle them all back" else "Shuffle all questions back in", body(16.sp, Color.White, true), center = true)
            }
        }
        Words(
            "Everything stays on this device. No ads, no accounts, no tracking. The questions were written for children and families. If a teacher or Granthi you trust says something different, follow them.",
            body(15.sp, Color.White), Modifier.padding(4.dp),
        )
    }
}

@Composable
private fun Toggle(name: String, about: String, on: Boolean, set: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().background(Cotton, RoundedCornerShape(16.dp)).toggleable(on, role = Role.Switch, onValueChange = set).padding(16.dp, 12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Words(name, title(20.sp, Ink)); Words(about, body(15.sp, Ink))
    }
    Box(
        Modifier.size(64.dp, 36.dp).background(if (on) Right else Color(0xFFCDBFA9), RoundedCornerShape(12.dp)).padding(4.dp),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(Modifier.size(28.dp).background(Color.White, RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) { if (on) Icon(Icons.CHECK, RightDeep, 18.dp) }
    }
}
