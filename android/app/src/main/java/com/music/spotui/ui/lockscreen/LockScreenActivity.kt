/*
 * Spotishit - an open music player framework.
 * Copyright (C) 2026 Spotishit contributors. Portions are derived from the
 * upstream projects listed in NOTICE.md, whose authors retain their copyright.
 *
 * This file is part of Spotishit and is distributed under the terms of the
 * GNU Affero General Public License version 3. See LICENSE and NOTICE.md in
 * the project root. Spotishit is not affiliated with, endorsed by, or
 * sponsored by any music streaming service.
 *
 * The window handling (showWhenLocked, turnScreenOn, dismissing back to the system lock screen)
 * is ported from BitChord's ui/lockscreen/LockScreenActivity.kt, Copyright (C) the BitChord
 * contributors, licensed under the GNU General Public License version 3. The player itself is
 * Spotishit's own, drawn from its media session.
 */

package com.music.spotui.ui.lockscreen

import android.app.KeyguardManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.spotui.ui.components.ResilientArtworkImage

/**
 * The player that stands over the keyguard.
 *
 * It is an activity over the system lock screen rather than a replacement for it: the PIN, the
 * pattern and the fingerprint stay the system's, and swiping the player away hands straight over
 * to it. Nothing here asks the phone to unlock anything.
 */
class LockScreenActivity : ComponentActivity() {

    private var session: LockScreenSession? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        if (!LockScreenSettings.enabled(this) || !LockScreenAccess.granted(this) || !keyguardLocked()) {
            finishQuietly()
            return
        }
        LockScreenController.isVisible = true
        setContent {
            var state by remember { mutableStateOf(LockScreenSession.State()) }
            DisposableEffect(Unit) {
                val bridge = LockScreenSession(this@LockScreenActivity) { state = it }
                session = bridge
                bridge.connect()
                onDispose {
                    bridge.release()
                    session = null
                }
            }
            BackHandler { dismissToSystemLockScreen() }
            LockScreenPlayerUi(
                state = state,
                onToggle = { session?.toggle() },
                onNext = { session?.next() },
                onPrevious = { session?.previous() },
                onSeek = { session?.seekTo(it) },
            )
        }
    }

    override fun onResume() {
        super.onResume()
        // Unlocked while the player was up: the app the listener left is the one to go back to.
        if (!LockScreenRules.staysWhileLocked(LockScreenSettings.enabled(this), keyguardLocked())) finishQuietly()
    }

    override fun onDestroy() {
        LockScreenController.isVisible = false
        session?.release()
        session = null
        super.onDestroy()
    }

    private fun keyguardLocked(): Boolean {
        val keyguard = getSystemService(KEYGUARD_SERVICE) as? KeyguardManager
        return keyguard?.isKeyguardLocked == true
    }

    /** Put the player away for the rest of this lock, leaving the system lock screen in front. */
    private fun dismissToSystemLockScreen() {
        LockScreenController.dismiss()
        finishQuietly()
    }

    private fun finishQuietly() {
        runCatching { finish() }
    }
}

@Composable
private fun LockScreenPlayerUi(
    state: LockScreenSession.State,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    val duration = state.durationMs.coerceAtLeast(1L).toFloat()
    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF121212))) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 48.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (state.artwork.isNotBlank()) {
                ResilientArtworkImage(
                    url = state.artwork,
                    modifier = Modifier.size(260.dp).clip(RoundedCornerShape(18.dp)),
                    highRes = true,
                    contentDescription = state.title,
                )
                Spacer(Modifier.height(28.dp))
            }
            Text(
                text = state.title.ifBlank { "Nothing playing" },
                color = Color.White,
                fontSize = 22.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = state.artist,
                color = Color(0xFFB3B3B3),
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(28.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Control("⏮", 30, onPrevious)
                Control(if (state.playing) "⏸" else "▶", 44, onToggle)
                Control("⏭", 30, onNext)
            }
            Spacer(Modifier.height(12.dp))
            Slider(
                value = (dragging ?: state.positionMs.toFloat()).coerceIn(0f, duration),
                onValueChange = { dragging = it },
                onValueChangeFinished = {
                    dragging?.let { onSeek(it.toLong()) }
                    dragging = null
                },
                valueRange = 0f..duration,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(clock(dragging?.toLong() ?: state.positionMs), color = Color(0xFFB3B3B3), fontSize = 12.sp)
                Text(clock(state.durationMs), color = Color(0xFFB3B3B3), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun Control(glyph: String, size: Int, action: () -> Unit) {
    Text(
        text = glyph,
        color = Color.White,
        fontSize = size.sp,
        modifier = Modifier.clickable { action() }.padding(16.dp),
    )
}

/** Minutes and seconds, for the two readouts beside the scrubber. */
private fun clock(ms: Long): String {
    val seconds = (ms.coerceAtLeast(0L) / 1000L)
    val minutes = seconds / 60L
    return "%d:%02d".format(minutes, seconds % 60L)
}
