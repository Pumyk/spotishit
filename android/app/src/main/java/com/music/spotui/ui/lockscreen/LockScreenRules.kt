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

/**
 * When the lock screen player is allowed to stand over the keyguard. Kept apart from the
 * controller so the decisions can be tested without a phone: the controller only supplies what
 * the system answered.
 */
object LockScreenRules {

    /** Whether the player may be shown at all: the listener turned it on and the phone allows it. */
    fun wanted(enabled: Boolean, granted: Boolean): Boolean = enabled && granted

    /**
     * Screen off. Started here rather than on screen-on so the player is already drawn by the
     * time the display lights up, with no frame of the system lock screen first.
     */
    fun showOnScreenOff(wanted: Boolean, playing: Boolean): Boolean = wanted && playing

    /**
     * Screen on. Covers what screen-off missed: a keyguard that locks a few seconds after the
     * screen went dark, a start the system deferred, or a phone whose screen-off broadcast
     * arrived while the service was restarting (BitChord issue #2694).
     */
    fun showOnScreenOn(
        wanted: Boolean,
        playing: Boolean,
        dismissedWhileLocked: Boolean,
        alreadyVisible: Boolean,
        keyguardLocked: Boolean,
    ): Boolean = wanted && playing && !dismissedWhileLocked && !alreadyVisible && keyguardLocked

    /**
     * Whether the activity may keep drawing once it is up: only while the phone is still locked.
     * An unlocked phone goes back to the app it was showing.
     */
    fun staysWhileLocked(enabled: Boolean, keyguardLocked: Boolean): Boolean = enabled && keyguardLocked

    /** Whether the card may come up at all: the switch on, the access granted and the phone locked. */
    fun mayOpen(enabled: Boolean, granted: Boolean, keyguardLocked: Boolean): Boolean =
        wanted(enabled, granted) && keyguardLocked
}
