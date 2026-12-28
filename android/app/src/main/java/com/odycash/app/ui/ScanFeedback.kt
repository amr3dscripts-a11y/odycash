package com.odycash.app.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator

/**
 * صوت واهتزاز تأكيد قراءة الباركود. الصوت بيتقفل من الإعداد `scan_sound`.
 *
 * البيب كان بيتقصف لأن شاشة الكاميرا بتتقفل فورًا بعد القراءة و`release()` بتقفل
 * الـAudioTrack وهو لسه شغال. دلوقتي كل بيب بياخد AudioTrack خاص بيه، والتنضيف
 * بيحصل بعد ما النغمة تخلص بمدة أمان، فإغلاق الشاشة مش بيقطع الصوت.
 */
class ScanFeedback(private val context: Context) {
    private val prefs = context.getSharedPreferences("scan_prefs", Context.MODE_PRIVATE)
    private val tone: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_MUSIC, 100)
    } catch (_: RuntimeException) { null }
    private val handler = Handler(Looper.getMainLooper())
    /** كل الـtracks اللي لسه بتشتغل أو مستنية التنضيف. */
    private val live = mutableListOf<AudioTrack>()

    private val rate = 44100
    /** طول النغمة: ١٦٠ مللي — أطول من الأول (١١٠) عشان تبان نغمة كاملة مش قصاصة. */
    private val durationMs = 160

    private val pcm: ShortArray by lazy { scanBeepPcm(rate, durationMs) }

    private val vib: Vibrator? = context.getSystemService(Vibrator::class.java)

    var soundOn: Boolean
        get() = prefs.getBoolean("scan_sound", true)
        set(v) { prefs.edit().putBoolean("scan_sound", v).apply() }

    /** قراءة ناجحة: بيب كامل + اهتزازة خفيفة. */
    fun ok() {
        if (soundOn) playBeep()
        vibrate(longArrayOf(0, 60))
    }

    /** رقم مرفوض (رقم تحقق غلط): نغمة مختلفة واهتزازتين. */
    fun bad() {
        if (soundOn) tone?.startTone(ToneGenerator.TONE_PROP_NACK, 260)
        vibrate(longArrayOf(0, 70, 60, 70))
    }

    /** بيب على AudioTrack خاص بالمرة دي. بيتقفل بعد النغمة + ٢٥٠ مللي، مش قبل كده. */
    private fun playBeep() {
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(rate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .build()
        } catch (_: Exception) { null }
        if (track == null) { tone?.startTone(ToneGenerator.TONE_PROP_BEEP, durationMs); return }
        try {
            track.write(pcm, 0, pcm.size)
            synchronized(live) { live += track }
            track.play()
            handler.postDelayed({
                synchronized(live) { live.remove(track) }
                runCatching { track.stop() }
                runCatching { track.release() }
            }, durationMs + 250L)
        } catch (_: Exception) {
            synchronized(live) { live.remove(track) }
            runCatching { track.release() }
            tone?.startTone(ToneGenerator.TONE_PROP_BEEP, durationMs)
        }
    }

    private fun vibrate(pattern: LongArray) {
        try { vib?.vibrate(VibrationEffect.createWaveform(pattern, -1)) } catch (_: Exception) {}
    }

    /**
     * إغلاق الشاشة. مش بنوقف البيب اللي شغال: بنسيبه يخلص وبعدين بيتقفل من التايمر بتاعه.
     * بنقفل بس الـToneGenerator وبنفضّي أي tracks قديمة اتقفلت خلاص.
     */
    fun release() {
        try { tone?.release() } catch (_: Exception) {}
        val stale = synchronized(live) { live.filter { runCatching { it.playState == AudioTrack.PLAYSTATE_STOPPED }.getOrDefault(false) } }
        synchronized(live) { live.removeAll(stale.toSet()) }
        stale.forEach { runCatching { it.release() } }
    }
}

/**
 * نغمة تأكيد القراءة: ٢٨٠٠ هرتز (+ هارمونيك خفيف) ببداية ونهاية متدرجة.
 * الدالة نقية (من غير أندرويد) عشان تتختبر: الطول مضبوط، وأول وآخر عيّنة قريبين من الصفر
 * (مفيش طقطقة)، والذروة في النص، ومفيش clipping.
 */
internal fun scanBeepPcm(rate: Int, durationMs: Int): ShortArray {
    val n = rate * durationMs / 1000
    val fadeIn = (rate * 0.006).toInt().coerceAtLeast(1)
    val fadeOut = (rate * 0.030).toInt().coerceAtLeast(1)
    return ShortArray(n) { i ->
        val t = i.toDouble() / rate
        val env = minOf(1.0, i.toDouble() / fadeIn, (n - 1 - i).toDouble() / fadeOut).coerceIn(0.0, 1.0)
        val s = Math.sin(2 * Math.PI * 2800 * t) + 0.22 * Math.sin(2 * Math.PI * 5600 * t)
        (s / 1.22 * 0.85 * env * Short.MAX_VALUE).toInt().toShort()
    }
}
