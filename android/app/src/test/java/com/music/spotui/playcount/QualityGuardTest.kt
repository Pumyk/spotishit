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

class QualityGuardTest {
    @Test
    fun aLowStreamIsAboutTwentyFourKbps() {
        // 30 000 bytes of audio for 10 s of it is 24 kbit/s, Spotify's low band.
        assertEquals(24.0, QualityGuard.kbps(30_000, 10.0), 0.01)
        assertEquals(true, QualityGuard.measuredLow(30_000, 10.0))
    }

    @Test
    fun aNormalStreamIsNotLow() {
        // 120 000 bytes for 10 s is 96 kbit/s, Spotify's normal band, which is not acceptable on
        // mobile data for an unheard stream.
        assertEquals(96.0, QualityGuard.kbps(120_000, 10.0), 0.01)
        assertEquals(false, QualityGuard.measuredLow(120_000, 10.0))
        assertEquals(false, QualityGuard.measuredLow(400_000, 10.0))
    }

    @Test
    fun tooLittleAudioDecidesNothing() {
        assertNull("a handful of bytes", QualityGuard.measuredLow(1_000, 10.0))
        assertNull("a second of audio", QualityGuard.measuredLow(30_000, 1.0))
        assertNull("nothing at all", QualityGuard.measuredLow(0, 0.0))
    }

    @Test
    fun theMeteredGateNeedsAMeasurementAndIgnoresTheMobileDataSetting() {
        assertFalse("unmeasured", QualityGuard.mayStreamOnMetered(null, mobileAllowed = false))
        assertFalse("measured not low", QualityGuard.mayStreamOnMetered(false, mobileAllowed = false))
        assertTrue("measured low", QualityGuard.mayStreamOnMetered(true, mobileAllowed = false))
        // "Use mobile data" is the listener spending their own data: it runs the page whatever
        // the rate, and they are warned rather than held back.
        assertTrue("allowed, unmeasured", QualityGuard.mayStreamOnMetered(null, mobileAllowed = true))
        assertTrue("allowed, not low", QualityGuard.mayStreamOnMetered(false, mobileAllowed = true))
    }

    @Test
    fun theNoticeOnlyShowsOnMeteredWhileHeldBack() {
        assertEquals(QualityGuard.NOTICE, QualityGuard.notice(null, metered = true, mobileAllowed = false))
        assertEquals(QualityGuard.NOTICE, QualityGuard.notice(false, metered = true, mobileAllowed = false))
        assertNull("confirmed low", QualityGuard.notice(true, metered = true, mobileAllowed = false))
        assertNull("on Wi-Fi", QualityGuard.notice(false, metered = false, mobileAllowed = false))
        // Allowed on mobile data and not low: it runs, and the listener is warned of the rate.
        assertEquals(QualityGuard.WARNING, QualityGuard.notice(false, metered = true, mobileAllowed = true))
        assertEquals(QualityGuard.WARNING, QualityGuard.notice(null, metered = true, mobileAllowed = true))
        assertNull("allowed and low", QualityGuard.notice(true, metered = true, mobileAllowed = true))
        assertNull("allowed on Wi-Fi", QualityGuard.notice(false, metered = false, mobileAllowed = true))
        // Held back only when mobile data is off.
        assertTrue(QualityGuard.blocked(null, metered = true, mobileAllowed = false))
        assertFalse(QualityGuard.blocked(null, metered = true, mobileAllowed = true))
        assertFalse(QualityGuard.blocked(true, metered = true, mobileAllowed = false))
        assertFalse(QualityGuard.blocked(null, metered = false, mobileAllowed = false))
    }

    @Test
    fun anUnconfirmedQualityIsASkipReasonThatCatchupReplays() {
        val reason = PlayCountRules.skipReason(
            enabled = true,
            signedIn = true,
            trackId = "abc",
            providerLabel = "Spotify",
            speed = 1f,
            online = true,
            dataSaver = false,
            supported = true,
            qualityUnconfirmed = true,
        )
        assertEquals(PlayCountRules.REASON_QUALITY_UNCONFIRMED, reason)
        assertTrue("the play is replayed on Wi-Fi", PlayCountRules.catchable(reason!!))
    }

    @Test
    fun dataSaverStillWinsOverTheQualityReason() {
        val reason = PlayCountRules.skipReason(
            enabled = true,
            signedIn = true,
            trackId = "abc",
            providerLabel = "Spotify",
            speed = 1f,
            online = true,
            dataSaver = true,
            supported = true,
            qualityUnconfirmed = true,
        )
        assertEquals(PlayCountRules.REASON_DATA_SAVER, reason)
    }

    @Test
    fun audioRequestsAreToldFromPagesAndPictures() {
        assertTrue(PlayCountRules.isAudioRequest("https://audio-fa.scdn.co/audio/abc123"))
        assertTrue(PlayCountRules.isAudioRequest("https://audio4-ak.spotifycdn.com/track/xyz.m4a"))
        assertFalse("a page", PlayCountRules.isAudioRequest("https://open.spotify.com/track/abc"))
        assertFalse("a picture", PlayCountRules.isAudioRequest("https://i.scdn.co/image/abcdef"))
    }
}
