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

/**
 * The "Count plays on Spotify" setting. On by default, including for installs that never saw the
 * welcome screen option. Stored in the private `spotishit_playcount` preferences.
 */
object PlayCountSettings {
    private const val PREFS = "spotishit_playcount"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_LEAVE_OUT_ADS = "leave_out_ads"
    private const val KEY_MEASURED_LOW = "measured_low"
    private const val KEY_MEASUREMENT = "measurement"

    @JvmStatic
    fun enabled(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, true)

    /** Saves the setting and lets the mirror start or stop at once. */
    @JvmStatic
    fun setEnabled(context: Context, value: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, value)
            .apply()
        PlayCountMirror.settingChanged(context.applicationContext)
    }

    /**
     * "Leave out advertisements": the hidden page declines advertising and tracker requests where
     * that is safe, has its songs lead to the next song rather than to an advertisement item, and
     * ends advertisement items that start anyway quickly, muted ([PageAdFilter],
     * `assets/playcount/page.js`). On by default.
     */
    @JvmStatic
    fun leaveOutAds(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_LEAVE_OUT_ADS, true)

    /**
     * The last measured quality answer, or null when this phone has never measured. Kept between
     * restarts so a phone that measured on Wi-Fi still knows the rate on mobile data, instead of
     * having to stream once on the data it is trying not to spend.
     */
    @JvmStatic
    fun measuredLow(context: Context): Boolean? = when (
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_MEASURED_LOW, null)
    ) {
        "low" -> true
        "not" -> false
        else -> null
    }

    /** The line the last measurement produced, kept beside the answer for the settings row. */
    @JvmStatic
    fun measurementText(context: Context): String? =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_MEASUREMENT, null)

    /** Saves a measurement. [low] null means the audio was too short to decide anything. */
    @JvmStatic
    fun setMeasurement(context: Context, low: Boolean?, text: String?) {
        val answer = when (low) {
            true -> "low"
            false -> "not"
            null -> null
        }
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MEASURED_LOW, answer)
            .putString(KEY_MEASUREMENT, text)
            .apply()
    }

    /** Saves "Leave out advertisements" and applies it to the page if it is open. */
    @JvmStatic
    fun setLeaveOutAds(context: Context, value: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LEAVE_OUT_ADS, value)
            .apply()
        PlayCountMirror.adsSettingChanged(context.applicationContext)
    }
}
