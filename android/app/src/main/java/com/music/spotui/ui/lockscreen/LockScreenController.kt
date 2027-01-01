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
 * Ported from BitChord's ui/lockscreen/LockScreenController.kt, Copyright (C) the
 * BitChord contributors, licensed under the GNU General Public License version 3.
 */

package com.music.spotui.ui.lockscreen

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * When the lock screen player comes up, driven by the playback service's screen receiver.
 *
 * Android has no API for replacing the keyguard, so the player is an activity that stands *over*
 * it ([LockScreenActivity], `showWhenLocked`): the system lock screen is still there underneath,
 * still holding the PIN, the pattern and the fingerprint, and swiping the player away hands over
 * to it.
 *
 * The receiver lives in [com.music.spotui.ui.notification.PlaybackService], which runs whenever
 * anything plays, rather than in the app's screen. That is what makes the player appear on a
 * phone whose app was in the background before it locked (BitChord issue #2694): nothing here
 * needs an activity to be alive.
 */
internal object LockScreenController {

    /** The player is on screen. */
    @Volatile
    var isVisible: Boolean = false

    /**
     * The listener swiped the player away to the system lock screen and has not unlocked since.
     * Holds it down for the rest of this lock, so waking the screen again does not put back what
     * they just put away.
     */
    @Volatile
    var dismissedWhileLocked: Boolean = false

    private fun wanted(context: Context): Boolean =
        LockScreenRules.wanted(LockScreenSettings.enabled(context), LockScreenAccess.granted(context))

    fun onScreenOff(context: Context, playing: Boolean) {
        dismissedWhileLocked = false
        if (!LockScreenRules.showOnScreenOff(wanted(context), playing)) return
        launch(context)
    }

    fun onScreenOn(context: Context, playing: Boolean) {
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val locked = keyguard?.isKeyguardLocked == true
        if (!LockScreenRules.showOnScreenOn(wanted(context), playing, dismissedWhileLocked, isVisible, locked)) return
        launch(context)
    }

    fun onUserPresent() {
        dismissedWhileLocked = false
    }

    /** The listener put the player away: the system lock screen takes over for the rest of this lock. */
    fun dismiss() {
        dismissedWhileLocked = true
    }

    private fun launch(context: Context) {
        runCatching {
            context.startActivity(
                Intent(context, LockScreenActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP,
                ),
            )
        }.onFailure { Log.d(TAG, "Lock screen player start refused", it) }
    }

    private const val TAG = "LockScreenPlayer"
}
