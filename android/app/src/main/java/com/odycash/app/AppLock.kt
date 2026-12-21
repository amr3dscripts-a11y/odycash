package com.odycash.app

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** قاعدة القفل (نقية عشان تتختبر): يتقفل أول ما التطبيق يفتح، وبعد ما يقعد في الخلفية أكتر من دقيقة. */
object LockPolicy {
    const val BACKGROUND_LOCK_MS = 60_000L

    fun shouldLock(secure: Boolean, alreadyLocked: Boolean, stoppedAtMs: Long, nowMs: Long, delayMs: Long = BACKGROUND_LOCK_MS): Boolean {
        if (!secure) return false
        if (alreadyLocked) return true
        return stoppedAtMs > 0L && nowMs - stoppedAtMs > delayMs
    }
}

/** إعدادات القفل اللي المستخدم بيغيّرها بنفسه: شغّال/مقفول، والمهلة بالدقايق (1 أو 5 أو 15). الافتراضي شغّال ودقيقة. */
object LockSettings {
    const val PREFS = "shopinfo"
    const val KEY_ON = "lock_enabled"
    const val KEY_DELAY = "lock_delay_min"
    val DELAYS = listOf(1, 5, 15)

    fun enabled(p: android.content.SharedPreferences): Boolean = p.getBoolean(KEY_ON, true)
    fun delayMin(p: android.content.SharedPreferences): Int = p.getInt(KEY_DELAY, 1).let { if (it in DELAYS) it else 1 }
    fun delayMs(p: android.content.SharedPreferences): Long = delayMin(p) * 60_000L
    fun setEnabled(p: android.content.SharedPreferences, on: Boolean) = p.edit().putBoolean(KEY_ON, on).apply()
    fun setDelayMin(p: android.content.SharedPreferences, min: Int) = p.edit().putInt(KEY_DELAY, if (min in DELAYS) min else 1).apply()
}

/**
 * قفل التطبيق بقفل شاشة الموبايل نفسه (بصمة / رقم / نمط) من غير أي مكتبة زيادة.
 * لو الموبايل مالوش قفل شاشة أصلًا بنفتح التطبيق وبنحذّر المستخدم مرة (مفيش حاجة نتحقق بيها).
 */
class AppLock(private val activity: ComponentActivity) {
    /** lazy: الـ Activity ما تقدرش تطلب خدمات النظام قبل onCreate (المُنشئ بيتنده قبله). */
    private val km: KeyguardManager by lazy { activity.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager }
    private val prefs: android.content.SharedPreferences by lazy { activity.getSharedPreferences(LockSettings.PREFS, Context.MODE_PRIVATE) }
    /** الموبايل نفسه عليه قفل شاشة. */
    val deviceSecure: Boolean get() = km.isDeviceSecure
    /** المستخدم مفعّل قفل التطبيق (الافتراضي شغّال). */
    val enabled: Boolean get() = LockSettings.enabled(prefs)
    /** القفل شغّال فعلًا: مفعّل ومعاه قفل شاشة على الموبايل. */
    val secure: Boolean get() = enabled && deviceSecure

    var locked by mutableStateOf(false)
        private set

    /** بيتنده من أول onCreate: التطبيق يبدأ مقفول لو الموبايل عليه قفل شاشة. */
    fun onCreate() { locked = secure }

    private var stoppedAt = 0L
    private var authenticating = false

    private val launcher = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        authenticating = false
        if (r.resultCode == Activity.RESULT_OK) { locked = false; stoppedAt = 0L }
    }

    fun onStop() {
        if (!authenticating) stoppedAt = System.currentTimeMillis()
    }

    fun onStart() {
        locked = LockPolicy.shouldLock(secure, locked, stoppedAt, System.currentTimeMillis(), LockSettings.delayMs(prefs))
        if (locked) prompt()
    }

    fun prompt() {
        if (authenticating || !locked) return
        val intent = km.createConfirmDeviceCredentialIntent("فتح التطبيق", "اثبت إنك صاحب الموبايل") ?: run { locked = false; return }
        authenticating = true
        runCatching { launcher.launch(intent) }.onFailure { authenticating = false }
    }
}
