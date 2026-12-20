package com.example.data.audio

import android.media.AudioManager
import android.media.ToneGenerator

/**
 * Generates clean offline audio tones for countdown ticks, expiry alerts, and LAN buzzer chimes.
 */
class QuizAudioPlayer {

    private var toneGenerator: ToneGenerator? = null

    @Synchronized
    private fun getOrCreateToneGenerator(): ToneGenerator? {
        if (toneGenerator != null) return toneGenerator
        toneGenerator = runCatching {
            ToneGenerator(AudioManager.STREAM_MUSIC, 85)
        }.getOrNull()
        return toneGenerator
    }

    @Synchronized
    fun playCountdownTick() {
        runCatching {
            getOrCreateToneGenerator()?.startTone(ToneGenerator.TONE_PROP_BEEP, 130)
        }
    }

    @Synchronized
    fun playTimeUp() {
        runCatching {
            getOrCreateToneGenerator()?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 420)
        }
    }

    @Synchronized
    fun playBuzzerChime() {
        runCatching {
            getOrCreateToneGenerator()?.startTone(ToneGenerator.TONE_PROP_ACK, 240)
        }
    }

    @Synchronized
    fun release() {
        runCatching { toneGenerator?.release() }
        toneGenerator = null
    }
}
