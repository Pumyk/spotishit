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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The hidden page streams the song a second time, so what it costs depends on the quality it
 * really uses. These are the rules that decide when it may run on mobile data.
 */
class QualityGuardTest {

    @Test
    fun appliedAndUnreadIsConfirmed() {
        // The page found a setter and the call did not fail; it could read nothing back, which is
        // not evidence either way.
        assertTrue(QualityGuard.confirmed(applied = true, probedLow = null))
    }

    @Test
    fun appliedButReadBackHighIsNotConfirmed() {
        assertFalse(QualityGuard.confirmed(applied = true, probedLow = false))
    }

    @Test
    fun notAppliedIsNeverConfirmed() {
        assertFalse(QualityGuard.confirmed(applied = false, probedLow = null))
        assertFalse(QualityGuard.confirmed(applied = false, probedLow = true))
    }

    @Test
    fun meteredWithoutConfirmationIsRefused() {
        assertFalse(QualityGuard.mayStreamOnMetered(confirmed = false, mobileAllowed = false))
    }

    @Test
    fun meteredWithConfirmationStreams() {
        assertTrue(QualityGuard.mayStreamOnMetered(confirmed = true, mobileAllowed = false))
    }

    @Test
    fun mobileDataAllowedByTheListenerStreamsAnyway() {
        // The same switch Spotify Catchup uses: the listener said mobile data is fine.
        assertTrue(QualityGuard.mayStreamOnMetered(confirmed = false, mobileAllowed = true))
    }

    @Test
    fun theNoticeOnlyShowsWhenSomethingIsHeldBack() {
        assertEquals(QualityGuard.NOTICE, QualityGuard.notice(false, metered = true, mobileAllowed = false))
        assertNull(QualityGuard.notice(true, metered = true, mobileAllowed = false))
        assertNull(QualityGuard.notice(false, metered = false, mobileAllowed = false))
        assertNull(QualityGuard.notice(false, metered = true, mobileAllowed = true))
    }

    @Test
    fun heldBackOnMobileDataIsReplayedByCatchup() {
        val reason = PlayCountRules.skipReason(
            enabled = true,
            signedIn = true,
            trackId = "t1",
            providerLabel = "Lossless",
            speed = 1f,
            online = true,
            dataSaver = false,
            supported = true,
            qualityUnconfirmed = true,
        )
        assertEquals(PlayCountRules.REASON_QUALITY_UNCONFIRMED, reason)
        assertTrue("Catchup must send this play later", PlayCountRules.catchable(reason!!))
    }

    @Test
    fun aConfirmedQualitySkipsNothing() {
        assertNull(
            PlayCountRules.skipReason(
                enabled = true,
                signedIn = true,
                trackId = "t1",
                providerLabel = "Lossless",
                speed = 1f,
                online = true,
                dataSaver = false,
                supported = true,
                qualityUnconfirmed = false,
            ),
        )
    }

    @Test
    fun audioRequestsAreRecognisedAndPageImagesAreNot() {
        assertTrue(PlayCountRules.isAudioRequest("https://audio-fa.scdn.co/audio/abc123"))
        assertTrue(PlayCountRules.isAudioRequest("https://audio4-ak.spotifycdn.com/track/xyz.m4a"))
        assertFalse("cover art is not an audio stream", PlayCountRules.isAudioRequest("https://i.scdn.co/image/ab67616d0000b273"))
        assertFalse(PlayCountRules.isAudioRequest("https://open.spotify.com/track/abc"))
    }
}
