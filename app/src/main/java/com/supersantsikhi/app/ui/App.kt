package com.supersantsikhi.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/** What the activity can do about TVs. [chromecast] is false until the app is built with a Cast application ID. */
class TvActions(
    val chromecast: Boolean, val find: () -> Unit, val screenCast: () -> Unit, val stop: () -> Unit,
    val nearby: StateFlow<Nearby> = MutableStateFlow(Nearby()), val look: () -> Unit = {}, val stopLooking: () -> Unit = {}, val join: (String) -> Unit = {},
    val joinNumber: (String) -> Unit = {}, val me: () -> String? = { null }, val appSettings: () -> Unit = {},
)

@Composable
fun App(vm: GameViewModel, tv: TvActions) = Sized {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var tvOpen by rememberSaveable { mutableStateOf(false) }
    var quitting by remember { mutableStateOf(false) }
    LaunchedEffect(quitting) { vm.hold(quitting) }
    val act = remember(vm) { PlayActions(vm::select, vm::lock, vm::next, vm::use, vm::endTalk, { quitting = true }, vm::readAloud, vm::beginTurn, vm::again, { vm.go(Screen.HOME) }) }
    val home = { vm.go(Screen.HOME) }
    // On a TV: its number on the home network, in case the phone cannot find it by itself.
    val onTv = LocalTv.current
    val number by produceState<String?>(null, onTv, ui.screen) { while (onTv && ui.screen == Screen.HOME) { value = withContext(Dispatchers.IO) { tv.me() }; delay(5000) } }
    val game = ui.game

    BackHandler(ui.screen != Screen.HOME) {
        if (ui.screen == Screen.GAME && game?.phase != Phase.FINISHED) quitting = true else home()
    }
    when (ui.screen) {
        Screen.HOME -> HomeScreen(ui, number, { vm.go(Screen.LEVELS) }, { vm.go(Screen.FAMILY) }, { tvOpen = true }, { vm.go(Screen.TROPHIES) }, { vm.go(Screen.SETTINGS) }, vm.updater)
        Screen.LEVELS -> LevelsScreen(ui, home, vm::startSolo)
        Screen.FAMILY -> FamilyScreen(ui, home, vm::startFamily)
        Screen.TROPHIES -> TrophiesScreen(ui, home)
        Screen.SETTINGS -> SettingsScreen(ui, home, vm::change, vm::freshQuestions)
        Screen.GAME -> if (game != null) PlayScreen(game, act)
    }
    if (quitting && game != null) QuitDialog(game, { quitting = false }) { quitting = false; vm.leave() }
    if (tvOpen) TvDialog(ui, tv) { tv.stopLooking(); tvOpen = false }
}

@Composable
fun Sheet(name: String, onClose: () -> Unit, content: @Composable () -> Unit) {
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
            s.keeps && s.points > 0 -> "You'll keep ${points(s.points)} points and get a trophy for them."
            s.keeps -> "You'll get a trophy for this game."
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
        Words("The game fills the TV, and this phone becomes the remote.", body(18.sp, Pale))
        GoogleTv(tv)
        if (tv.chromecast) Way("Chromecast", "Make sure both are on the same Wi-Fi.", "Find my Chromecast") { onClose(); tv.find() }
        Way("Cable or wireless display", "Plug in a USB-C to HDMI cable, or connect a wireless display.", "Open display settings") { onClose(); tv.screenCast() }
    }
}

/** A TV with this same app open on it. */
@Composable
private fun GoogleTv(tv: TvActions) {
    val near by tv.nearby.collectAsStateWithLifecycle()
    var number by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { tv.look() } // opening the sheet is asking for the TV
    Column(Modifier.fillMaxWidth().background(PanelUp, RoundedCornerShape(12.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Words("Google TV or Android TV", title(19.sp, Pale))
        Words(
            when {
                near.trying != null -> "Joining the TV..."
                near.blocked -> "Android isn't letting the game look for your TV. In the app's settings, open Permissions and allow Nearby devices or Local network."
                near.looking && near.me == null -> "This phone isn't on Wi-Fi. Join the same Wi-Fi as the TV."
                near.failed -> "That didn't work. Check that the game is open on the TV, then try again."
                near.names.isNotEmpty() -> "Tap your TV to join it:"
                near.slow -> "Can't see your TV yet, still looking. Is the game open on its first screen there? Type the number it shows:"
                near.looking -> "Looking for your TV. Open SuperSant Sikhi on it now."
                else -> "Install SuperSant Sikhi on the TV and open it there. Both need the same Wi-Fi."
            }, body(16.sp, Pale), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (near.blocked) Block(tv.appSettings, Modifier.fillMaxWidth().heightIn(56.dp), Kesri, KesriLight) { Words("Open app settings", title(18.sp, Dark)) }
        if (near.looking) near.names.forEach { n -> Block({ tv.join(n) }, Modifier.fillMaxWidth().heightIn(56.dp), Kesri, KesriLight, enabled = near.trying == null) { Words(n.removePrefix("SuperSant on "), title(19.sp, Dark), maxLines = 1) } }
        else Block(tv.look, Modifier.fillMaxWidth().heightIn(56.dp), Panel, Line) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { Icon(Icons.CAST, Pale, 22.dp); Words(if (near.failed) "Try again" else "Find my TV", title(18.sp, Pale)) }
        }
        if (near.looking && near.me != null && near.names.isEmpty() && (near.slow || near.failed)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                val go = { if (number.isNotBlank() && near.trying == null) tv.joinNumber(number) }
                BasicTextField(
                    number, { v -> number = v.filter { it.isDigit() || it in ".," || it == ' ' }.take(15) },
                    Modifier.weight(1f).heightIn(56.dp).box(RoundedCornerShape(12.dp)).padding(horizontal = 14.dp).semantics { contentDescription = "Number shown on the TV" },
                    textStyle = title(19.sp, Pale), singleLine = true, cursorBrush = SolidColor(Kesri),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Go), keyboardActions = KeyboardActions(onGo = { go() }),
                    decorationBox = { f -> Box(contentAlignment = Alignment.CenterStart) { if (number.isEmpty()) Words("192.168...", title(19.sp, Line), maxLines = 1); f() } },
                )
                Block(go, Modifier.heightIn(56.dp).widthIn(min = 92.dp), Kesri, KesriLight, enabled = near.trying == null) { Words("Join", title(18.sp, Dark), maxLines = 1) }
            }
            Words("This phone's number is ${near.me}. The first three parts should match the TV's. If they don't, the two are on different Wi-Fi networks.", body(15.sp, Pale))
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
