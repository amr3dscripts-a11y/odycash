package com.odycash.app.ui

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.odycash.app.core.Calc
import com.odycash.app.core.PurchaseOrder
import com.odycash.app.core.fmtEgp
import com.odycash.app.core.fmtQty
import java.io.File
import java.io.FileOutputStream

/**
 * PDF طلب توريد بخط كبير واضح (A4 طولي، عربي من اليمين لليسار). الأسعار اختيارية.
 * الملف في مجلد reports بالكاش (نفس مسار FileProvider الحالي) فمفيش صلاحيات جديدة.
 */
object PoPdf {
    private const val W = 595
    private const val H = 842
    private const val M = 32f
    private const val RIGHT = W - M
    private const val CW = W - 2 * M
    private const val BOTTOM = H - 50f
    private const val ROW = 30f

    private val INK = Color.rgb(0x11, 0x13, 0x16)
    private val MUTED = Color.rgb(0x55, 0x5B, 0x66)
    private val ORANGE = Color.rgb(0xB4, 0x43, 0x00)
    private val HEAD_BG = Color.rgb(0xEC, 0xEE, 0xF2)
    private val LINE = Color.rgb(0xB8, 0xBD, 0xC7)

    private fun paint(size: Float, color: Int = INK, bold: Boolean = false, align: Paint.Align = Paint.Align.RIGHT) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            textAlign = align
        }

    private fun fit(p: Paint, text: String, width: Float): String {
        if (p.measureText(text) <= width) return text
        val n = p.breakText(text, true, width - p.measureText("…"), null)
        return text.take(n.coerceAtLeast(0)) + "…"
    }

    private class Col(val title: String, val width: Float)

    fun create(context: Context, shopName: String, po: PurchaseOrder, showPrices: Boolean): File {
        val doc = PdfDocument()
        var pageNo = 0
        var page: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var y = 0f

        fun finishPage() {
            val c = canvas ?: return
            c.drawText("صفحة $pageNo", W / 2f, H - 24f, paint(12f, MUTED, align = Paint.Align.CENTER))
            doc.finishPage(page!!)
            page = null
            canvas = null
        }

        fun startPage() {
            finishPage()
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
            canvas = page!!.canvas
            canvas!!.drawColor(Color.WHITE)
            y = M
        }

        val cols: List<Col> = if (showPrices) {
            listOf(Col("م", 34f), Col("الصنف", 215f), Col("الوحدة", 62f), Col("الكمية", 62f), Col("سعر العلبة", 85f), Col("الإجمالي", CW - 458f))
        } else {
            listOf(Col("م", 40f), Col("الصنف", CW - 40f - 90f - 90f), Col("الوحدة", 90f), Col("الكمية", 90f))
        }

        fun header() {
            val c = canvas!!
            c.drawRect(M, y, RIGHT, y + ROW, Paint().apply { color = HEAD_BG })
            val p = paint(15f, INK, bold = true)
            var x = RIGHT
            for (col in cols) {
                c.drawText(fit(p, col.title, col.width - 8f), x - 6f, y + 21f, p)
                x -= col.width
            }
            y += ROW
        }

        startPage()
        val c0 = canvas!!
        c0.drawRect(0f, 0f, W.toFloat(), 10f, Paint().apply { color = ORANGE })
        y = 52f
        c0.drawText(fit(paint(28f, bold = true), "طلب توريد", CW), RIGHT, y, paint(28f, ORANGE, bold = true))
        y += 30f
        if (shopName.isNotBlank()) {
            c0.drawText(fit(paint(18f, bold = true), shopName, CW), RIGHT, y, paint(18f, bold = true))
            y += 26f
        }
        val num = po.number.ifBlank { "—" }
        c0.drawText("رقم الطلب: $num", RIGHT, y, paint(16f))
        y += 24f
        c0.drawText("التاريخ: ${Calc.formatDate(System.currentTimeMillis())}", RIGHT, y, paint(16f))
        y += 24f
        val sup = if (po.supplierPhone.isBlank()) po.supplierName else "${po.supplierName}  ·  ${po.supplierPhone}"
        c0.drawText(fit(paint(18f, bold = true), "المورد: $sup", CW), RIGHT, y, paint(18f, bold = true))
        y += 34f
        header()

        val body = paint(16f)
        var i = 0
        for (l in po.lines) {
            i++
            if (y + ROW > BOTTOM) {
                startPage()
                header()
            }
            val c = canvas!!
            val cells = if (showPrices) {
                listOf("$i", l.name, l.unitLabel, fmtQty(l.orderedQty), fmtEgp(l.expectedPackBuyPrice), fmtEgp(l.lineTotal))
            } else {
                listOf("$i", l.name, l.unitLabel, fmtQty(l.orderedQty))
            }
            var x = RIGHT
            for ((k, col) in cols.withIndex()) {
                val bold = k == 3
                val p = if (bold) paint(18f, bold = true) else body
                c.drawText(fit(p, cells[k], col.width - 8f), x - 6f, y + 21f, p)
                x -= col.width
            }
            y += ROW
            c.drawLine(M, y, RIGHT, y, Paint().apply { color = LINE; strokeWidth = 0.8f })
        }
        if (showPrices) {
            if (y + ROW + 6 > BOTTOM) startPage()
            y += 8f
            canvas!!.drawText("الإجمالي: ${fmtEgp(po.total)} ج", RIGHT, y + 22f, paint(20f, ORANGE, bold = true))
            y += ROW + 6f
        }
        if (po.note.isNotBlank()) {
            if (y + 60f > BOTTOM) startPage()
            y += 14f
            canvas!!.drawText("ملاحظات:", RIGHT, y + 18f, paint(16f, MUTED, bold = true))
            y += 26f
            for (part in po.note.lines().take(6)) {
                canvas!!.drawText(fit(paint(16f), part, CW), RIGHT, y + 18f, paint(16f))
                y += 24f
            }
        }
        if (y + 60f > BOTTOM) startPage()
        y += 36f
        canvas!!.drawLine(M, y + 20f, M + 180f, y + 20f, Paint().apply { color = INK; strokeWidth = 1f })
        canvas!!.drawText("التوقيع", M + 90f, y + 40f, paint(13f, MUTED, align = Paint.Align.CENTER))
        finishPage()

        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        dir.listFiles()?.forEach { runCatching { it.delete() } }
        val safe = (po.number.ifBlank { "draft" }).replace(Regex("[^A-Za-z0-9-]"), "")
        val file = File(dir, "purchase-order-$safe.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    /** رقم المورد بصيغة دولية بدون + (01xxxxxxxxx تتحول لـ 20 1xxxxxxxxx). */
    fun waDigits(phone: String): String {
        val d = phone.filter { it.isDigit() }
        return when {
            d.startsWith("00") -> d.drop(2)
            d.startsWith("0") && d.length == 11 -> "20" + d.drop(1)
            d.length == 10 && d.startsWith("1") -> "20$d"
            else -> d
        }
    }

    /**
     * يشارك الـ PDF على واتساب لرقم المورد المتسجل في الطلب بس. لو مفيش رقم صالح ما يفتحش واتساب
     * خالص ويرجع false عشان الشاشة تسأل عن الرقم — ممنوع الإرسال من غير رقم واضح، ولا أي رقم بديل.
     * بنحاول نحدد دردشة المورد مسبقاً (طريقة غير رسمية ممكن واتساب يتجاهلها)، ولو واتساب مش متسطب نفتح قائمة المشاركة العادية.
     */
    fun shareToWhatsApp(context: Context, file: File, po: PurchaseOrder): Boolean {
        val digits = waDigits(po.supplierPhone)
        if (digits.length < 10) return false
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "طلب توريد ${po.number}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val wa = Intent(send).setPackage("com.whatsapp").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        wa.putExtra("jid", "$digits@s.whatsapp.net")
        try {
            context.startActivity(wa)
        } catch (e: android.content.ActivityNotFoundException) {
            context.startActivity(
                Intent.createChooser(send, "إرسال طلب التوريد")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
        return true
    }
}
