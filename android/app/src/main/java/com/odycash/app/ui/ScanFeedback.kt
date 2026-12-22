package com.odycash.app.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import android.os.VibrationEffect
import android.os.Vibrator

/** صوت واهتزاز تأكيد قراءة الباركود. الصوت بيتقفل من الإعداد `scan_sound`. */
class ScanFeedback(private val context: Context) {
    private val prefs = context.getSharedPreferences("scan_prefs", Context.MODE_PRIVATE)
    private val tone: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_MUSIC, 100)
    } catch (_: RuntimeException) { null }
    /** صفارة زي سكانر الباركود: نغمة حادة قصيرة (~2.8 كيلو هرتز، ١١٠ مللي ثانية) بتتولّد مرة واحدة. */
    private val beep: AudioTrack? = try {
        val rate = 44100
        val n = rate * 110 / 1000
        val pcm = ShortArray(n) { i ->
            val t = i.toDouble() / rate
            val fade = minOf(1.0, i / (rate * 0.004), (n - i) / (rate * 0.012))
            val s = Math.sin(2 * Math.PI * 2800 * t) + 0.25 * Math.sin(2 * Math.PI * 5600 * t)
            (s / 1.25 * 0.9 * fade * Short.MAX_VALUE).toInt().toShort()
        }
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(pcm, 0, pcm.size)
        track
    } catch (_: Exception) { null }
    private val vib: Vibrator? = context.getSystemService(Vibrator::class.java)

    var soundOn: Boolean
        get() = prefs.getBoolean("scan_sound", true)
        set(v) { prefs.edit().putBoolean("scan_sound", v).apply() }

    /** قراءة ناجحة: بيب قصير + اهتزازة خفيفة. */
    fun ok() {
        if (soundOn) playBeep()
        vibrate(longArrayOf(0, 60))
    }

    /** رقم مرفوض (رقم تحقق غلط): نغمة مختلفة واهتزازتين. */
    fun bad() {
        if (soundOn) tone?.startTone(ToneGenerator.TONE_PROP_NACK, 260)
        vibrate(longArrayOf(0, 70, 60, 70))
    }

    private fun playBeep() {
        val b = beep
        if (b == null) { tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 140); return }
        try { b.stop(); b.reloadStaticData(); b.play() } catch (_: Exception) { tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 140) }
    }

    private fun vibrate(pattern: LongArray) {
        try { vib?.vibrate(VibrationEffect.createWaveform(pattern, -1)) } catch (_: Exception) {}
    }

    fun release() { try { tone?.release() } catch (_: Exception) {}; try { beep?.release() } catch (_: Exception) {} }
}
