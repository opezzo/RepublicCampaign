package com.example.ui.audio

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator

/**
 * Lightweight, permission-free tactical audio feedback controller with persistent mute preference.
 * Fails gracefully in headless/emulator environments where AudioTrack/ToneGenerator may be unavailable.
 */
class TacticalAudioManager(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private var toneGenerator: ToneGenerator? = null

    var isMuted: Boolean
        get() = prefs.getBoolean(KEY_MUTED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_MUTED, value).apply()
        }

    fun toggleMute(): Boolean {
        val next = !isMuted
        isMuted = next
        return next
    }

    private fun ensureTone(): ToneGenerator? {
        if (isMuted) return null
        val existing = toneGenerator
        if (existing != null) return existing
        return runCatching {
            ToneGenerator(AudioManager.STREAM_MUSIC, 38)
        }.getOrNull()?.also { toneGenerator = it }
    }

    fun playDeploy() = playTone(ToneGenerator.TONE_PROP_BEEP, 70)
    fun playOrder() = playTone(ToneGenerator.TONE_PROP_ACK, 55)
    fun playAbility() = playTone(ToneGenerator.TONE_SUP_CONFIRM, 90)
    fun playUltimate() = playTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 160)
    fun playAlert() = playTone(ToneGenerator.TONE_PROP_BEEP2, 85)
    fun playVictory() = playTone(ToneGenerator.TONE_CDMA_HIGH_L, 220)
    fun playDefeat() = playTone(ToneGenerator.TONE_SUP_ERROR, 220)

    private fun playTone(tone: Int, durationMs: Int) {
        if (isMuted) return
        runCatching {
            ensureTone()?.startTone(tone, durationMs)
        }
    }

    fun release() {
        runCatching { toneGenerator?.release() }
        toneGenerator = null
    }

    companion object {
        private const val PREFS_NAME = "republic_commander_prefs"
        private const val KEY_MUTED = "sfx_muted"
        private const val KEY_ACTIVE_MISSION_ID = "active_mission_id"

        fun saveActiveMission(context: Context, missionId: String?) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            if (missionId == null) {
                prefs.edit().remove(KEY_ACTIVE_MISSION_ID).apply()
            } else {
                prefs.edit().putString(KEY_ACTIVE_MISSION_ID, missionId).apply()
            }
        }

        fun consumeInterruptedMission(context: Context): String? {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val id = prefs.getString(KEY_ACTIVE_MISSION_ID, null)
            if (id != null) {
                prefs.edit().remove(KEY_ACTIVE_MISSION_ID).apply()
            }
            return id
        }
    }
}
