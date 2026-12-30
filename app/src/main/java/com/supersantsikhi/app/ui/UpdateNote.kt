package com.supersantsikhi.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.supersantsikhi.app.data.Updater
import com.supersantsikhi.app.data.Updater.State

/** True while the slip has buttons on it. */
val Updater.asking get() = state.let { it is State.Found || it is State.NotAllowed || it is State.Failed }

/** A slip at the top of the home screen when there is a newer version. Only there: nobody is stopped in a game. */
@Composable
fun UpdateNote(updater: Updater, modifier: Modifier = Modifier) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val watcher = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) { updater.returned(); updater.check() } }
        owner.lifecycle.addObserver(watcher)
        onDispose { owner.lifecycle.removeObserver(watcher) }
    }
    val state = updater.state
    LaunchedEffect(state is State.Ready) { if (state is State.Ready) updater.install() }

    val showing = state !is State.None && state !is State.Installing
    var last by remember { mutableStateOf(state) } // so it still has its words while it folds away
    if (showing && last != state) last = state
    AnimatedVisibility(showing, modifier, expandVertically() + fadeIn(), shrinkVertically() + fadeOut()) { Slip(last, updater) }

    if (state is State.Installing) Updating(updater::later)
}

/** The last word before Android closes the game. */
@Composable
fun Updating(onHide: () -> Unit) = Sheet("Updating SuperSant Sikhi", {}) {
    Words("If Android asks, say yes. The game closes by itself: open it again in a few seconds. Your trophies and best scores stay.", body(18.sp, Pale))
    Block(onHide, Modifier.startsHere().fillMaxWidth().heightIn(54.dp), Panel, Line) { Words("Hide this", title(18.sp, Pale)) }
}

@Composable
private fun Slip(state: State, updater: Updater) {
    val context = LocalContext.current
    Row(
        Modifier.padding(horizontal = 14.dp, vertical = 8.dp).widthIn(max = 520.dp).fillMaxWidth().box(RoundedCornerShape(16.dp), Panel, Kesri).padding(16.dp, 11.dp, 11.dp, 11.dp),
        Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(3.dp)) {
            val (name, more) = when (state) {
                is State.Found -> "New version available" to state.version.news.ifBlank { "Version ${state.version.name}" }
                is State.NotAllowed -> "One thing first" to if (LocalTv.current) "Switch on SuperSant Sikhi in the list, then come back here." else "Let the game update itself, then come back here."
                is State.Failed -> "That didn\u2019t work" to "Check the internet and try again in a few minutes."
                else -> "Getting the new version" to null
            }
            Words(name, title(19.sp, Kesri))
            more?.let { Words(it, body(15.sp, Pale), maxLines = 5) }
            if (state is State.Fetching) Box(Modifier.padding(top = 5.dp, end = 6.dp).fillMaxWidth().height(9.dp).clip(CircleShape).background(PanelUp)) {
                Box(Modifier.fillMaxWidth(state.part.coerceIn(.02f, 1f)).fillMaxHeight().background(Kesri, CircleShape))
            }
        }
        // One button that changes its words, so a TV remote never loses its place.
        if (state is State.Found || state is State.NotAllowed || state is State.Failed) {
            Block({ if (updater.state is State.NotAllowed) context.allowInstalls() else updater.fetch() }, Modifier.heightIn(50.dp), Kesri, KesriLight, padding = 16.dp) {
                Words(when (state) { is State.NotAllowed -> "Allow"; is State.Failed -> "Try again"; else -> "Update" }, title(18.sp, Dark), maxLines = 1)
            }
            RoundIcon(Icons.CLOSE, "Not now", updater::later, size = 44.dp)
        }
    }
}

/** The page where this app is allowed to install things. Some TVs only have the whole list, and a few only plain settings. */
private fun Context.allowInstalls() {
    val list = Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES
    for (page in listOf(Intent(list, Uri.fromParts("package", packageName, null)), Intent(list), Intent(Settings.ACTION_SECURITY_SETTINGS), Intent(Settings.ACTION_SETTINGS))) {
        if (runCatching { startActivity(page) }.isSuccess) return
    }
}
