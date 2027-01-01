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
 * The lock screen card follows BitChord's ui/lockscreen and LockScreenNowPlaying (GPL-3.0, see
 * NOTICE.md): credits above, the scrubber with the times either side, then the transport row. Its
 * glyphs are drawn here, not copied from its resources, and its name and logo are not used.
 */

package com.music.spotui.ui.lockscreen

import android.app.KeyguardManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.spotui.ui.components.ResilientArtworkImage
import java.util.Locale

/**
 * The player over the keyguard. Android has no API for replacing the lock screen, so this is an
 * activity that stands over it with `showWhenLocked`: the system lock screen is still underneath,
 * still holding the PIN, the pattern and the fingerprint, and swiping the card down hands over to
 * it. Nothing here unlocks, bypasses or reads the lock.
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
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (!LockScreenRules.mayOpen(
                enabled = LockScreenSettings.enabled(this),
                granted = LockScreenAccess.granted(this),
                keyguardLocked = keyguardLocked(),
            )
        ) {
            finishQuietly()
            return
        }
        LockScreenController.isVisible = true
        setContent {
            var state by remember { mutableStateOf(LockScreenSession.State()) }
            DisposableEffect(Unit) {
                val created = LockScreenSession(this@LockScreenActivity) { state = it }
                session = created
                created.connect()
                onDispose { created.release() }
            }
            LockScreenCard(
                state = state,
                onToggle = { session?.toggle() },
                onNext = { session?.next() },
                onPrevious = { session?.previous() },
                onSeek = { session?.seekTo(it) },
                onDismiss = { dismissToLockScreen() },
            )
            BackHandler { dismissToLockScreen() }
        }
    }

    override fun onResume() {
        super.onResume()
        // Unlocking hands the screen to the system lock screen's own content, so the card goes.
        if (!keyguardLocked()) finishQuietly()
    }

    override fun onDestroy() {
        LockScreenController.isVisible = false
        session?.release()
        session = null
        super.onDestroy()
    }

    private fun keyguardLocked(): Boolean =
        getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true

    /** Swiped away: the system lock screen takes over, and the card stays away for this lock. */
    private fun dismissToLockScreen() {
        LockScreenController.dismissedWhileLocked = true
        finishQuietly()
    }

    private fun finishQuietly() {
        LockScreenController.isVisible = false
        if (!isFinishing) finishAndRemoveTask()
    }
}

/**
 * BitChord's card: the cover blurred behind, credits above, the scrubber with the elapsed and
 * remaining times either side, then the transport row.
 */
@Composable
private fun LockScreenCard(
    state: LockScreenSession.State,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var drag by remember { mutableStateOf(0f) }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0B0C))
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (drag > 120f) onDismiss() else drag = 0f
                    },
                    onDragCancel = { drag = 0f },
                ) { _, amount -> drag = (drag + amount).coerceAtLeast(0f) }
            },
    ) {
        if (state.artwork.isNotBlank()) {
            // The cover itself, blurred and dimmed, so the card reads as the song it is showing.
            ResilientArtworkImage(
                url = state.artwork,
                modifier = Modifier.fillMaxSize().blur(48.dp),
                contentDescription = "",
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color(0xCC000000),
                            0.45f to Color(0xE6000000),
                            1f to Color(0xFA000000),
                        ),
                    ),
            )
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 40.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                if (state.artwork.isNotBlank()) {
                    ResilientArtworkImage(
                        url = state.artwork,
                        modifier = Modifier
                            .size(260.dp)
                            .clip(RoundedCornerShape(18.dp)),
                        highRes = true,
                        contentDescription = state.title,
                    )
                }
            }
            Spacer(Modifier.height(28.dp))
            Text(
                text = state.title.ifBlank { "Nothing playing" },
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = state.artist,
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(18.dp))
            LockScrubber(state = state, onSeek = onSeek)
            Spacer(Modifier.height(10.dp))
            LockTransport(state = state, onToggle = onToggle, onNext = onNext, onPrevious = onPrevious)
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Swipe down for the lock screen",
                color = Color.White.copy(alpha = 0.42f),
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Elapsed, the bar, and what is left; dragged, it scrubs and seeks on letting go. */
@Composable
private fun LockScrubber(state: LockScreenSession.State, onSeek: (Long) -> Unit) {
    var scrub by remember { mutableStateOf<Float?>(null) }
    val duration = state.durationMs.coerceAtLeast(0L)
    val played = scrub?.let { (it * duration).toLong() } ?: state.positionMs.coerceIn(0L, duration)
    val fraction = scrub ?: if (duration > 0) played.toFloat() / duration else 0f
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = lockTime(played),
            color = Color.White.copy(alpha = 0.78f),
            fontSize = 13.sp,
            modifier = Modifier.widthIn(min = 38.dp),
        )
        Box(
            Modifier
                .weight(1f)
                .padding(horizontal = 10.dp)
                .height(24.dp)
                .pointerInput(duration) {
                    val width = size.width.toFloat()
                    androidx.compose.foundation.gestures.detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            if (width > 0f) scrub = (offset.x / width).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            scrub?.takeIf { duration > 0L }?.let { onSeek((it * duration).toLong()) }
                            scrub = null
                        },
                        onDragCancel = { scrub = null },
                    ) { change, _ ->
                        if (width > 0f) scrub = (change.position.x / width).coerceIn(0f, 1f)
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Canvas(Modifier.fillMaxWidth().height(6.dp)) {
                val radius = size.height / 2f
                drawLine(
                    color = Color.White.copy(alpha = 0.26f),
                    start = Offset(radius, radius),
                    end = Offset(size.width - radius, radius),
                    strokeWidth = size.height,
                )
                val x = (size.width * fraction.coerceIn(0f, 1f))
                if (x > 0f) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.92f),
                        start = Offset(radius, radius),
                        end = Offset(x.coerceAtLeast(radius), radius),
                        strokeWidth = size.height,
                    )
                }
                drawCircle(color = Color.White, radius = 7.dp.toPx(), center = Offset(x, radius))
            }
        }
        Text(
            text = "-" + lockTime((duration - played).coerceAtLeast(0L)),
            color = Color.White.copy(alpha = 0.78f),
            fontSize = 13.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 44.dp),
        )
    }
}

/** Previous, play/pause and next, drawn as shapes so they stay crisp at any density. */
@Composable
private fun LockTransport(
    state: LockScreenSession.State,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LockGlyph(kind = Glyph.Previous, onClick = onPrevious, size = 30.dp)
        LockGlyph(
            kind = if (state.playing) Glyph.Pause else Glyph.Play,
            onClick = onToggle,
            size = 46.dp,
        )
        LockGlyph(kind = Glyph.Next, onClick = onNext, size = 30.dp)
    }
}

private enum class Glyph { Previous, Play, Pause, Next }

@Composable
private fun LockGlyph(kind: Glyph, onClick: () -> Unit, size: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier
            .size(size + 22.dp)
            .pointerInput(kind) { detectTap(onClick) },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val ink = Color.White
            when (kind) {
                Glyph.Play -> {
                    val path = Path().apply {
                        moveTo(w * 0.22f, h * 0.10f)
                        lineTo(w * 0.86f, h * 0.50f)
                        lineTo(w * 0.22f, h * 0.90f)
                        close()
                    }
                    drawPath(path, ink)
                }
                Glyph.Pause -> {
                    val barW = w * 0.20f
                    drawRect(ink, topLeft = Offset(w * 0.24f, h * 0.14f), size = Size(barW, h * 0.72f))
                    drawRect(ink, topLeft = Offset(w * 0.56f, h * 0.14f), size = Size(barW, h * 0.72f))
                }
                Glyph.Previous -> {
                    val path = Path().apply {
                        moveTo(w * 0.82f, h * 0.12f)
                        lineTo(w * 0.24f, h * 0.50f)
                        lineTo(w * 0.82f, h * 0.88f)
                        close()
                    }
                    drawPath(path, ink)
                    drawRect(ink, topLeft = Offset(w * 0.12f, h * 0.12f), size = Size(w * 0.10f, h * 0.76f))
                }
                Glyph.Next -> {
                    val path = Path().apply {
                        moveTo(w * 0.18f, h * 0.12f)
                        lineTo(w * 0.76f, h * 0.50f)
                        lineTo(w * 0.18f, h * 0.88f)
                        close()
                    }
                    drawPath(path, ink)
                    drawRect(ink, topLeft = Offset(w * 0.78f, h * 0.12f), size = Size(w * 0.10f, h * 0.76f))
                }
            }
        }
    }
}

private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.detectTap(onTap: () -> Unit) {
    androidx.compose.foundation.gestures.detectTapGestures { onTap() }
}

private fun lockTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return String.format(Locale.ROOT, "%d:%02d", total / 60, total % 60)
}
