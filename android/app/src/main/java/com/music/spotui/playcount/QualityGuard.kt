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

/** What the page reported about its audio quality (page.js "quality" / "qualityProbe"). */
data class QualityReport(
    val applied: Boolean,
    val how: String? = null,
    val why: String? = null,
    val probedLow: Boolean? = null,
    val format: List<String> = emptyList(),
    val src: String? = null,
)

/**
 * Whether the hidden page is really streaming at its lowest quality.
 *
 * The page's own report is not enough on its own: it says what it asked the player for, and a
 * player that ignores the request still answers that the call succeeded. So the decision rests on
 * what the page actually fetched: bytes of audio against the seconds of audio they carried. That
 * is measured inside the page ([PlayCountPage] receives it as an "audioBytes" message), because
 * proxying the segments in Android would put Spotishit in the path of the encrypted audio stream.
 *
 * Quality bands are Spotify's own: low is about 24 kbit/s, normal 96, high 160, very high 320. A
 * measurement only counts as low when it sits well under normal, with enough audio behind it to
 * mean something.
 */
object QualityGuard {
    /** [QualityReport.how] for a report made from the bytes the page fetched, not from the player. */
    const val MEASURED = "measured"

    /** Bytes needed before a measurement is believed at all. */
    const val MIN_BYTES = 20_000L

    /** Seconds of audio needed before a measurement is believed at all. */
    const val MIN_SECONDS = 5.0

    /** Below this the stream is low; at or above it, it is not. Sits between low and normal. */
    const val LOW_CEILING_KBPS = 64.0

    /**
     * Whether the bytes fetched so far show the low quality: true low, false not low, null when
     * there is not enough audio yet to say.
     */
    fun measuredLow(bytes: Long, seconds: Double): Boolean? {
        if (bytes < MIN_BYTES || seconds < MIN_SECONDS) return null
        return kbps(bytes, seconds) < LOW_CEILING_KBPS
    }

    /** The measured rate, for the log line. */
    fun kbps(bytes: Long, seconds: Double): Double = if (seconds <= 0.0) 0.0 else bytes * 8.0 / 1000.0 / seconds

    /**
     * Whether the hidden page may stream on a metered connection: only when the low quality was
     * measured. "Use mobile data" does not override this: that setting is about sending plays to
     * Spotify, not about paying for a second, unheard stream of every song.
     */
    fun mayStreamOnMetered(measuredLow: Boolean?): Boolean = measuredLow == true

    /** The line shown on screen when the page is held back for this reason, or null. */
    fun notice(measuredLow: Boolean?, metered: Boolean): String? = when {
        !metered -> null
        mayStreamOnMetered(measuredLow) -> null
        else -> NOTICE
    }

    const val NOTICE = "Counting plays is paused on mobile data: the page's audio quality could not be confirmed as low. Plays are sent when you are on Wi-Fi."
}
