package com.odycash.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import androidx.core.content.FileProvider
import com.odycash.app.core.Code128C
import java.io.File
import java.io.FileOutputStream

/**
 * صورة باركود العميل (Code128-C): خلفية بيضا، بارز سودا، اسم العميل فوق والرقم تحت، هامش واسع.
 * الصورة والرسالة بيشيلوا الاسم والباركود بس — مفيش رصيد ولا مديونية فيهم.
 */
object BarcodeImage {

    fun render(name: String, digits: String): Bitmap? {
        val widths = Code128C.widths(digits) ?: return null
        val quiet = 110
        val w = 1080
        val module = (w - quiet * 2) / widths.sum().toFloat()
        val topPad = 56
        val nameH = 104
        val barsH = 300
        val numH = 104
        val botPad = 56
        val h = topPad + nameH + barsH + numH + botPad
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        c.drawColor(android.graphics.Color.WHITE)

        val barsTop = topPad + nameH
        val barPaint = Paint().apply { color = android.graphics.Color.BLACK }
        var x = quiet.toFloat()
        var isBar = true
        for (wd in widths) {
            if (isBar) {
                c.drawRect(
                    x, barsTop.toFloat(),
                    x + wd * module, (barsTop + barsH).toFloat(), barPaint,
                )
            }
            x += wd * module
            isBar = !isBar
        }

        val tp = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.BLACK
            textAlign = Paint.Align.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        tp.textSize = 60f
        c.drawText(name.ifBlank { "عميل" }, w / 2f, (topPad + 66).toFloat(), tp)
        tp.textSize = 68f
        c.drawText(digits.chunked(4).joinToString("  "), w / 2f, (barsTop + barsH + 78).toFloat(), tp)
        return bmp
    }

    /**
     * يبعت صورة الباركود على واتساب لرقم العميل. بيرجع false لو الرقم مش صالح —
     * الشاشة بتسأل عن الرقم الأول، مفيش إرسال من غير رقم واضح.
     */
    fun shareToWhatsApp(context: Context, name: String, digits: String, phone: String): Boolean {
        val d = PoPdf.waDigits(phone)
        if (d.length < 10) return false
        val bmp = render(name, digits) ?: return false
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val f = File(dir, "customer-barcode.png")
        FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", f)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "باركود العميل: $name ($digits)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val wa = Intent(send).setPackage("com.whatsapp").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        wa.putExtra("jid", "$d@s.whatsapp.net")
        try {
            context.startActivity(wa)
        } catch (e: ActivityNotFoundException) {
            context.startActivity(
                Intent.createChooser(send, "إرسال الباركود")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
        return true
    }
}
