package com.supersantsikhi.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.speech.tts.TextToSpeech
import com.supersantsikhi.app.R
import java.util.Locale

enum class Cue(val res: Int) {
    TAP(R.raw.tap), TICK(R.raw.tick), LOCK(R.raw.lock), CORRECT(R.raw.correct), WRONG(R.raw.wrong),
    LIFELINE(R.raw.lifeline), MILESTONE(R.raw.milestone), WIN(R.raw.win);

    val file get() = name.lowercase()
}

class Audio(context: Context) {
    private val app = context.applicationContext
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    private val pool = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(attributes).build()
    private val ids = Cue.entries.associateWith { pool.load(app, it.res, 1) }
    private var bed: MediaPlayer? = null
    private var ready = false
    private var tts: TextToSpeech? = null
    private var waiting: String? = null

    fun play(cue: Cue) { pool.play(ids.getValue(cue), 1f, 1f, 1, 0, 1f) }

    /** The quiet drone and heartbeat while a question is open. */
    fun thinking(on: Boolean) {
        if (on) {
            if (bed == null) bed = MediaPlayer.create(app, R.raw.think, attributes, 0)?.apply { isLooping = true; setVolume(.7f, .7f) }
            bed?.let { if (!it.isPlaying) it.start() }
        } else bed?.let { if (it.isPlaying) { it.pause(); it.seekTo(0) } } // keep it: opening it again would make the next question stutter
    }

    /** Gives the player back while the app is out of sight. */
    fun rest() { bed?.release(); bed = null }

    fun say(text: String) {
        val engine = tts
        if (engine == null) {
            waiting = text
            tts = TextToSpeech(app) { status ->
                ready = status == TextToSpeech.SUCCESS
                if (ready) {
                    tts?.apply {
                        // An Indian English voice says Gurdwara and Waheguru far better than the default one.
                        val india = Locale.Builder().setLanguage("en").setRegion("IN").build()
                        language = if (isLanguageAvailable(india) >= TextToSpeech.LANG_AVAILABLE) india else Locale.ENGLISH
                        setSpeechRate(.92f)
                    }
                    waiting?.let(::say); waiting = null
                }
            }
        } else if (ready) engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "q") else waiting = text
    }

    fun hush() { waiting = null; if (ready) tts?.stop() }

    fun release() { rest(); pool.release(); tts?.shutdown(); tts = null }
}
