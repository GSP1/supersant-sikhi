package com.supersantsikhi.app.tv

import android.content.Context
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastOptions
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.OptionsProvider
import com.google.android.gms.cast.framework.SessionProvider
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.supersantsikhi.app.BuildConfig
import java.util.concurrent.Executors

/** Named in the manifest; the Cast framework creates it. */
class CastSettings : OptionsProvider {
    override fun getCastOptions(context: Context): CastOptions = CastOptions.Builder()
        .setReceiverApplicationId(BuildConfig.CAST_APP_ID)
        .setStopReceiverApplicationWhenEndingSession(true)
        .build()

    override fun getAdditionalSessionProviders(context: Context): List<SessionProvider>? = null
}

/** Runs the game's own page on a Chromecast or Google TV. The TV draws everything; the phone sends only game state. */
class CastLink(
    private val context: Context,
    private val snapshot: () -> String,
    private val onChange: (name: String?) -> Unit,
) {
    private var cast: CastContext? = null
    private var session: CastSession? = null
    private val starter = Executors.newSingleThreadExecutor()

    private val listener = object : SessionManagerListener<CastSession> {
        override fun onSessionStarted(s: CastSession, id: String) = attach(s)
        override fun onSessionResumed(s: CastSession, wasSuspended: Boolean) = attach(s)
        override fun onSessionEnded(s: CastSession, error: Int) = detach()
        override fun onSessionSuspended(s: CastSession, reason: Int) = detach()
        override fun onSessionStarting(s: CastSession) = Unit
        override fun onSessionStartFailed(s: CastSession, error: Int) = detach()
        override fun onSessionEnding(s: CastSession) = Unit
        override fun onSessionResuming(s: CastSession, id: String) = Unit
        override fun onSessionResumeFailed(s: CastSession, error: Int) = detach()
    }

    fun start() {
        if (!available(context)) return
        runCatching {
            CastContext.getSharedInstance(context, starter).addOnSuccessListener { c ->
                cast = c
                c.sessionManager.addSessionManagerListener(listener, CastSession::class.java)
                c.sessionManager.currentCastSession?.takeIf { it.isConnected }?.let(::attach)
            }
        }
    }

    private fun attach(s: CastSession) {
        session = s
        // The TV page says hello once it has loaded, and gets the current picture back.
        runCatching { s.setMessageReceivedCallbacks(CHANNEL) { _, _, _ -> send(snapshot()) } }
        send(snapshot())
        onChange(s.castDevice?.friendlyName ?: "TV")
    }

    private fun detach() { session = null; onChange(null) }

    fun send(json: String) { runCatching { session?.sendMessage(CHANNEL, json) } }

    fun disconnect() { cast?.sessionManager?.endCurrentSession(true) }

    fun stop() {
        cast?.sessionManager?.removeSessionManagerListener(listener, CastSession::class.java)
        starter.shutdown()
    }

    companion object {
        const val CHANNEL = "urn:x-cast:com.supersantsikhi.game"

        /** False until the app is built with a Cast application ID, or on a phone without Google Play services. */
        fun available(context: Context) = BuildConfig.CAST_APP_ID.isNotEmpty() &&
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
    }
}
