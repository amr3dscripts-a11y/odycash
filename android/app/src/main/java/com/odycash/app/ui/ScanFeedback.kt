package com.odycash.app.ui

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.VibrationEffect
import android.os.Vibrator

/** صوت واهتزاز تأكيد قراءة الباركود. الصوت بيتقفل من الإعداد `scan_sound`. */
class ScanFeedback(private val context: Context) {
    private val prefs = context.getSharedPreferences("scan_prefs", Context.MODE_PRIVATE)
    private val tone: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_MUSIC, 100)
    } catch (_: RuntimeException) { null }
    private val vib: Vibrator? = context.getSystemService(Vibrator::class.java)

    var soundOn: Boolean
        get() = prefs.getBoolean("scan_sound", true)
        set(v) { prefs.edit().putBoolean("scan_sound", v).apply() }

    /** قراءة ناجحة: بيب قصير + اهتزازة خفيفة. */
    fun ok() {
        if (soundOn) tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 140)
        vibrate(longArrayOf(0, 60))
    }

    /** رقم مرفوض (رقم تحقق غلط): نغمة مختلفة واهتزازتين. */
    fun bad() {
        if (soundOn) tone?.startTone(ToneGenerator.TONE_PROP_NACK, 260)
        vibrate(longArrayOf(0, 70, 60, 70))
    }

    private fun vibrate(pattern: LongArray) {
        try { vib?.vibrate(VibrationEffect.createWaveform(pattern, -1)) } catch (_: Exception) {}
    }

    fun release() { try { tone?.release() } catch (_: Exception) {} }
}
