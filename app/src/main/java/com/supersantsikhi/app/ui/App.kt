package com.supersantsikhi.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.supersantsikhi.app.GameViewModel
import com.supersantsikhi.app.Screen
import com.supersantsikhi.app.Ui
import com.supersantsikhi.app.game.Mode
import com.supersantsikhi.app.game.Phase
import com.supersantsikhi.app.game.GameState
import com.supersantsikhi.app.tv.Nearby
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** What the activity can do about TVs. [chromecast] is false until the app is built with a Cast application ID. */
class TvActions(
    val chromecast: Boolean, val find: () -> Unit, val screenCast: () -> Unit, val stop: () -> Unit,
    val nearby: StateFlow<Nearby> = MutableStateFlow(Nearby()), val look: () -> Unit = {}, val stopLooking: () -> Unit = {}, val join: (String) -> Unit = {},
)

@Composable
fun App(vm: GameViewModel, tv: TvActions) = Sized {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var tvOpen by rememberSaveable { mutableStateOf(false) }
    var quitting by remember { mutableStateOf(false) }
    LaunchedEffect(quitting) { vm.hold(quitting) }
    val act = remember(vm) { PlayActions(vm::select, vm::lock, vm::next, vm::use, vm::endTalk, { quitting = true }, vm::readAloud, vm::beginTurn, vm::again, { vm.go(Screen.HOME) }) }
    val home = { vm.go(Screen.HOME) }
    val game = ui.game

    BackHandler(ui.screen != Screen.HOME) {
        if (ui.screen == Screen.GAME && game?.phase != Phase.FINISHED) quitting = true else home()
    }
    when (ui.screen) {
        Screen.HOME -> HomeScreen(ui, { vm.go(Screen.LEVELS) }, { vm.go(Screen.FAMILY) }, { tvOpen = true }, { vm.go(Screen.WALL) }, { vm.go(Screen.SETTINGS) })
        Screen.LEVELS -> LevelsScreen(ui, home, vm::startSolo)
        Screen.FAMILY -> FamilyScreen(ui, home, vm::startFamily)
        Screen.WALL -> WallScreen(ui, home)
        Screen.SETTINGS -> SettingsScreen(ui, home, vm::change, vm::freshQuestions)
        Screen.GAME -> if (game != null) PlayScreen(game, act)
    }
    if (quitting && game != null) QuitDialog(game, { quitting = false }) { quitting = false; vm.leave() }
    if (tvOpen) TvDialog(ui, tv) { tv.stopLooking(); tvOpen = false }
}

@Composable
private fun Sheet(name: String, onClose: () -> Unit, content: @Composable () -> Unit) {
    val onTv = LocalTv.current
    val density = LocalDensity.current // a dialog is its own window, so carry the tablet size across
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        CompositionLocalProvider(LocalDensity provides density, LocalTv provides onTv) {
            Column(
                Modifier.padding(18.dp).widthIn(max = 420.dp).box(RoundedCornerShape(18.dp)).verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) { Words(name, title(26.sp, Pale), Modifier.semantics { heading() }); content() }
        }
    }
}

@Composable
private fun QuitDialog(s: GameState, onStay: () -> Unit, onLeave: () -> Unit) = Sheet(if (s.keeps) "Stop here?" else "Leave the game?", onStay) {
    Words(
        when {
            s.mode == Mode.SOLO && s.phase == Phase.LOCKED -> "Your answer is locked in, so it will count."
            s.keeps && s.points > 0 -> "You'll keep ${points(s.points)} points and your cloth goes on the wall."
            s.keeps -> "Your cloth goes on the wall."
            else -> "This game won't be saved."
        }, body(18.sp, Pale),
    )
    Block(onStay, Modifier.startsHere().fillMaxWidth().heightIn(60.dp), Kesri, KesriLight) { Words("Keep playing", title(21.sp, Dark)) }
    Block(onLeave, Modifier.fillMaxWidth().heightIn(54.dp), Panel, Line) { Words(if (s.keeps && s.points > 0) "Stop and keep points" else if (s.keeps) "Stop" else "Leave", title(18.sp, Pale)) }
}

@Composable
private fun TvDialog(ui: Ui, tv: TvActions, onClose: () -> Unit) = Sheet(if (ui.tv != null) "Playing on ${ui.tv}" else "Play on the TV", onClose) {
    if (ui.tv != null) {
        Words("The big screen shows the question. This device is now the remote.", body(18.sp, Pale))
        Block(onClose, Modifier.fillMaxWidth().heightIn(60.dp), Kesri, KesriLight) { Words("Let's play", title(21.sp, Dark)) }
        Block({ tv.stop(); onClose() }, Modifier.fillMaxWidth().heightIn(54.dp), Panel, Line) { Words("Stop showing on TV", title(18.sp, Pale)) }
    } else {
        Words("The game fills the whole TV with its own big-screen picture, and this device becomes the remote.", body(18.sp, Pale))
        GoogleTv(tv)
        if (tv.chromecast) Way("Chromecast", "Make sure both are on the same Wi-Fi.", "Find my Chromecast") { onClose(); tv.find() }
        Way("Cable or wireless display", "Plug in a USB-C to HDMI cable, or connect a wireless display.", "Open display settings") { onClose(); tv.screenCast() }
    }
}

/** A TV with this same app open on it. */
@Composable
private fun GoogleTv(tv: TvActions) {
    val near by tv.nearby.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxWidth().background(PanelUp, RoundedCornerShape(12.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Words("Google TV or Android TV", title(19.sp, Pale))
        Words(
            when {
                near.trying != null -> "Joining the TV..."
                near.failed -> "That didn't work. Check that the game is open on the TV and both are on the same Wi-Fi."
                near.names.isNotEmpty() -> "Pick your TV:"
                near.looking -> "Looking for your TV. Open SuperSant Sikhi on it now."
                else -> "Install SuperSant Sikhi on the TV and open it there. Both need the same Wi-Fi."
            }, body(16.sp, Pale), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (near.looking) near.names.forEach { n -> Block({ tv.join(n) }, Modifier.fillMaxWidth().heightIn(56.dp), Kesri, KesriLight, enabled = near.trying == null) { Words(n.removePrefix("SuperSant on "), title(19.sp, Dark), maxLines = 1) } }
        else Block(tv.look, Modifier.fillMaxWidth().heightIn(56.dp), Panel, Line) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { Icon(Icons.CAST, Pale, 22.dp); Words(if (near.failed) "Try again" else "Find my TV", title(18.sp, Pale)) }
        }
    }
}

@Composable
private fun Way(name: String, how: String, button: String, onClick: () -> Unit) = Column(
    Modifier.fillMaxWidth().background(PanelUp, RoundedCornerShape(12.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    Words(name, title(19.sp, Pale)); Words(how, body(16.sp, Pale))
    Block(onClick, Modifier.fillMaxWidth().heightIn(56.dp), Panel, Line) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { Icon(Icons.CAST, Pale, 22.dp); Words(button, title(18.sp, Pale)) }
    }
}
