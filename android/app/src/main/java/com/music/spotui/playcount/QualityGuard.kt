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

/**
 * What the hidden page reported about the quality it streams at, from `page.js` ("quality" after
 * the setter is called, "qualityProbe" once audio has started).
 *
 * [applied] is the page's own answer: it found a quality setter and the call did not fail.
 * [probedLow] is what the page could read back; null when it could read nothing, which is not
 * evidence either way. [format] holds whatever the player exposes about its stream.
 */
data class QualityReport(
    val applied: Boolean,
    val how: String? = null,
    val why: String? = null,
    val probedLow: Boolean? = null,
    val format: List<String> = emptyList(),
    val src: String? = null,
)

/**
 * Whether the page's low quality can be relied on, and what that means on a metered connection.
 *
 * The page's audio is a second stream of the same song, never heard. At low quality it costs a
 * fraction of the song; at an unknown quality it could cost as much as the song itself, which the
 * listener did not ask for on mobile data. So the page is only allowed to stream on a metered
 * connection when the low quality is confirmed, unless the listener allowed mobile data anyway
 * (the same switch Spotify Catchup uses). Plays held back for this reason are sent later by
 * Catchup, like the ones held back by Data Saver.
 */
object QualityGuard {

    /** The low quality holds when the page applied it and, if it could read the stream, agrees. */
    fun confirmed(applied: Boolean, probedLow: Boolean?): Boolean = applied && probedLow != false

    /** Whether the page may stream on a metered connection. */
    fun mayStreamOnMetered(confirmed: Boolean, mobileAllowed: Boolean): Boolean = confirmed || mobileAllowed

    /** The line the settings page shows, or null when nothing is being held back. */
    fun notice(confirmed: Boolean, metered: Boolean, mobileAllowed: Boolean): String? = when {
        !metered -> null
        mayStreamOnMetered(confirmed, mobileAllowed) -> null
        else -> NOTICE
    }

    const val NOTICE = "Counting plays is paused on mobile data: the page's audio quality could not be " +
        "confirmed. Those plays are sent when you are back on Wi-Fi."
}
