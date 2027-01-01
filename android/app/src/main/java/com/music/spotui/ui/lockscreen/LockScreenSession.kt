/*
 * Spotishit - an open music player framework.
 * Copyright (C) 2026 Spotishit contributors. Portions are derived from the
 * upstream projects listed in NOTICE.md, whose authors retain their copyright.
 *
 * This file is part of Spotishit and is distributed under the terms of the
 * GNU Affero General Public License version 3. See LICENSE and NOTICE.md in
 * the project root. Spotishit is not affiliated with, endorsed by, or
 * sponsored by any music streaming service.
 */

package com.music.spotui.ui.lockscreen

import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.music.spotui.ui.notification.PlaybackService

/**
 * The lock screen player's view of playback: a [MediaController] on the session
 * [PlaybackService] already publishes, so the player reads and drives the same playback the app
 * and its notification do, and nothing about how Spotishit plays is changed for it.
 *
 * The position is polled while the player is on screen because the session does not push it.
 */
internal class LockScreenSession(context: Context, private val onState: (State) -> Unit) {

    /** What the lock screen shows. */
    data class State(
        val title: String = "",
        val artist: String = "",
        val artwork: String = "",
        val playing: Boolean = false,
        val positionMs: Long = 0L,
        val durationMs: Long = 0L,
    )

    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val future = MediaController.Builder(
        app,
        SessionToken(app, ComponentName(app, PlaybackService::class.java)),
    ).buildAsync()
    private var controller: MediaController? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = publish()
    }

    private val ticker = object : Runnable {
        override fun run() {
            publish()
            main.postDelayed(this, POSITION_TICK_MS)
        }
    }

    fun connect() {
        future.addListener({
            controller = runCatching { future.get() }.getOrNull() ?: return@addListener
            controller?.addListener(listener)
            publish()
            main.post(ticker)
        }, ContextCompat.getMainExecutor(app))
    }

    fun release() {
        main.removeCallbacksAndMessages(null)
        controller?.removeListener(listener)
        controller = null
        runCatching { MediaController.releaseFuture(future) }
    }

    fun toggle() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else c.play()
    }

    fun next() {
        controller?.seekToNextMediaItem()
    }

    fun previous() {
        controller?.seekToPreviousMediaItem()
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0L))
    }

    private fun publish() {
        val c = controller ?: return
        val metadata = c.currentMediaItem?.mediaMetadata
        onState(
            State(
                title = metadata?.title?.toString().orEmpty(),
                artist = metadata?.artist?.toString().orEmpty(),
                artwork = metadata?.artworkUri?.toString().orEmpty(),
                playing = c.isPlaying,
                positionMs = c.currentPosition.coerceAtLeast(0L),
                durationMs = c.duration.coerceAtLeast(0L),
            ),
        )
    }

    private companion object {
        const val POSITION_TICK_MS = 500L
    }
}
