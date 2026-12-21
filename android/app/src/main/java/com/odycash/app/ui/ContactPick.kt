package com.odycash.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * زرار «من جهات الاتصال»: بيطلب صلاحية القراءة وقت الاستخدام (مع سبب واضح)،
 * يفتح منتقي جهات الاتصال، ويرجّع أول رقم للجهة المختارة. لو الرفض أو مفيش رقم
 * يفضل الإدخال اليدوي شغال عادي.
 */
@Composable
fun rememberContactNumberPicker(onPicked: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val pickLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri ->
        if (uri != null) {
            val num = readContactNumber(context, uri)
            if (num.isNullOrBlank()) {
                Toast.makeText(context, "جهة الاتصال دي مفيهاش رقم موبايل", Toast.LENGTH_LONG).show()
            } else {
                onPicked(num)
            }
        }
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            pickLauncher.launch(null)
        } else {
            Toast.makeText(context, "من غير صلاحية جهات الاتصال: اكتب الرقم يدوي", Toast.LENGTH_LONG).show()
        }
    }
    return {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
            pickLauncher.launch(null)
        } else {
            Toast.makeText(context, "الصلاحية عشان تقرأ الرقم من جهة الاتصال اللي هتختارها بس", Toast.LENGTH_SHORT).show()
            permLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
    }
}

/** أول رقم موبايل لجهة الاتصال المختارة، أو null. */
fun readContactNumber(context: Context, contactUri: Uri): String? {
    val id = contactUri.lastPathSegment ?: return null
    val cursor = context.contentResolver.query(
        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
        arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
        ContactsContract.CommonDataKinds.Phone.CONTACT_ID + " = ?",
        arrayOf(id),
        null,
    ) ?: return null
    cursor.use {
        if (it.moveToFirst()) return it.getString(0)
    }
    return null
}
