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

package com.music.spotui.playcount

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Both logs, as text the listener can read and copy: what "Count plays on Spotify" did with each
 * song (how long they heard it, how long the hidden page carried it on Spotify, and what was
 * decided), and what Spotify Catchup sent or held back. The lines are the ones the two services
 * already write, so nothing here has to be trusted second-hand.
 */
class PlayCountLogsActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { LogsScreen() }
    }

    companion object {
        @JvmStatic
        fun open(context: Context) {
            context.startActivity(Intent(context, PlayCountLogsActivity::class.java))
        }
    }
}

@Composable
private fun LogsScreen() {
    // The logs are written from the playcount's own threads; a once-a-second refresh is enough to
    // follow a song and keeps the screen cheap.
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            tick++
        }
    }
    val counting = remember(tick) { PlayCountMirror.logsSnapshot() }
    val catchup = remember(tick) { SpotifyCatchup.logsSnapshot() }
    val clipboard = LocalClipboardManager.current

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF101012))
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Playback logs", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        Text(
            "Counting plays writes, for each song: the seconds you heard, the seconds the hidden " +
                "page carried on Spotify, the seconds it started from, and what was decided " +
                "(counted, queue, too short, excluded). Spotify Catchup writes what it sent and " +
                "what it is waiting for.",
            color = Color.White.copy(alpha = 0.62f),
            fontSize = 13.sp,
        )
        LogSection(
            title = "Count plays on Spotify (${counting.size} lines)",
            lines = counting,
            onCopy = { clipboard.setText(AnnotatedString(counting.joinToString("\n"))) },
        )
        LogSection(
            title = "Spotify Catchup (${catchup.size} lines)",
            lines = catchup,
            onCopy = { clipboard.setText(AnnotatedString(catchup.joinToString("\n"))) },
        )
        Button(
            onClick = {
                clipboard.setText(
                    AnnotatedString(
                        "Count plays on Spotify\n" + counting.joinToString("\n") +
                            "\n\nSpotify Catchup\n" + catchup.joinToString("\n"),
                    ),
                )
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Copy both logs")
        }
    }
}

@Composable
private fun LogSection(title: String, lines: List<String>, onCopy: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF1B1B1F))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Button(onClick = onCopy) { Text("Copy") }
        }
        Text(
            text = if (lines.isEmpty()) "Nothing yet." else lines.joinToString("\n"),
            color = Color(0xFFD6D6D9),
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
        )
    }
}
