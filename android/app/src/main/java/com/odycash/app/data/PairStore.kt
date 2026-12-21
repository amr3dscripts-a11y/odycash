package com.odycash.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.odycash.app.core.CmdPairing

/** مفتاح الربط مع كاشيرك. بيتخزّن مشفّر على الموبايل بس، ومش بيروح درايف ولا بيتكتب في أي لوج. */
class PairStore(private val prefs: SharedPreferences) {
    val paired: Boolean get() = prefs.getString(KEY, null).isNullOrBlank().not()
    val shopId: String get() = prefs.getString(SHOP, "").orEmpty()

    fun key(): ByteArray? = prefs.getString(KEY, null)?.let { runCatching { java.util.Base64.getUrlDecoder().decode(it) }.getOrNull() }?.takeIf { it.size == 32 }

    /** يحفظ المفتاح من الكود المكتوب. يرجع null لو تمام، أو رسالة الخطأ. */
    fun savePaste(text: String): String? {
        val k = CmdPairing.parse(text) ?: return "الكود مش صح. اكتبه زي ما هو ظاهر في Odycash (حروف وأرقام، 52 خانة)."
        prefs.edit().putString(KEY, java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(k.bytes)).putString(SHOP, k.shopId).apply()
        return null
    }

    fun clear() { prefs.edit().remove(KEY).remove(SHOP).apply() }

    companion object {
        private const val KEY = "pair_key"
        private const val SHOP = "shop_id"
        /** تخزين مشفّر بمفتاح الجهاز. لو فشل نرجع null (ما بنحطش المفتاح في تخزين عادي أبدًا). */
        fun encrypted(context: Context): PairStore? = runCatching {
            PairStore(
                EncryptedSharedPreferences.create(
                    context, "casherk_pair",
                    MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
                ),
            )
        }.getOrNull()
    }
}
