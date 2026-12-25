package com.amr3d.odycash.print

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.amr3d.odycash.AppModel
import com.amr3d.odycash.core.Money
import com.amr3d.odycash.model.Inv
import com.amr3d.odycash.model.Invoice
import com.amr3d.odycash.model.PrinterConfig
import java.awt.Color
import java.awt.Font
import java.awt.GraphicsEnvironment
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import java.net.Socket

/** طباعة ESC/POS على الشبكة (IP + بورت 9100). الوضع الافتراضي "صورة": الفاتورة بتتحوّل لصورة فبتطلع عربي سليم على أي طابعة. */
object Printing {
    class RLine(val label: String = "", val value: String = "", val center: Boolean = false, val bold: Boolean = false, val big: Boolean = false, val sep: Boolean = false)

    var status by mutableStateOf(""); private set

    private val methodNames = mapOf("CASH" to "كاش", "VODAFONE_CASH" to "فودافون كاش", "INSTAPAY" to "إنستاباي", "VISA" to "فيزا", "CREDIT" to "آجل")
    private fun stamp(ms: Long) = java.text.SimpleDateFormat("yyyy/MM/dd HH:mm").format(java.util.Date(ms))

    fun receipt(inv: Invoice, shop: String, cfg: PrinterConfig, customer: String?): List<RLine> {
        val o = mutableListOf<RLine>()
        o += RLine(label = shop.ifBlank { "اودي كاش" }, center = true, big = true, bold = true)
        cfg.header.lines().filter { it.isNotBlank() }.forEach { o += RLine(label = it, center = true) }
        o += RLine(sep = true)
        o += RLine("فاتورة رقم", inv.no.toString()); o += RLine("التاريخ", stamp(inv.at)); o += RLine("الكاشير", inv.cashier)
        if (!customer.isNullOrBlank()) o += RLine("العميل", customer)
        o += RLine(sep = true)
        inv.lines.forEach { l ->
            o += RLine(l.name, Money.fmt(l.total), bold = true)
            o += RLine("  ${Inv.text(l.qtyMilli, 3)} × ${Money.fmt(l.unit)}" + if (l.offerPct > 0) "  (عرض ${l.offerPct}٪)" else "", "")
        }
        o += RLine(sep = true)
        if (inv.tax > 0) { if (!inv.taxInclusive) o += RLine("المجموع قبل الضريبة", Money.fmt(inv.total - inv.tax)); o += RLine(if (inv.taxInclusive) "شامل ضريبة" else "الضريبة", Money.fmt(inv.tax)) }
        o += RLine("الإجمالي", Money.fmt(inv.total), bold = true, big = true)
        inv.parts.forEach { o += RLine(methodNames[it.method] ?: it.method, Money.fmt(it.amount)) }
        if (inv.change > 0) o += RLine("الباقي", Money.fmt(inv.change))
        if (inv.onCredit > 0) o += RLine("آجل", Money.fmt(inv.onCredit))
        if (inv.voided) o += RLine(label = "*** فاتورة ملغية ***", center = true, bold = true)
        o += RLine(sep = true)
        cfg.footer.lines().filter { it.isNotBlank() }.forEach { o += RLine(label = it, center = true) }
        return o
    }

    private fun fontName(): String {
        val names = GraphicsEnvironment.getLocalGraphicsEnvironment().availableFontFamilyNames.toSet()
        return listOf("Tahoma", "Arial", "Segoe UI", "Noto Sans Arabic").firstOrNull { it in names } ?: "SansSerif"
    }

    private class VRow(val left: String, val right: String, val font: Font, val center: Boolean, val sep: Boolean, val h: Int)

    fun render(lines: List<RLine>, width: Int): BufferedImage {
        val plain = Font(fontName(), Font.PLAIN, 22); val bold = plain.deriveFont(Font.BOLD); val big = bold.deriveFont(30f)
        val probe = BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).createGraphics()
        probe.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        val margin = 8
        val rows = mutableListOf<VRow>()
        for (l in lines) {
            if (l.sep) { rows += VRow("", "", plain, false, true, 14); continue }
            val f = if (l.big) big else if (l.bold) bold else plain
            val fm = probe.getFontMetrics(f); val h = fm.height + 6
            val vw = if (l.value.isEmpty()) 0 else fm.stringWidth(l.value) + 14
            val avail = width - 2 * margin - vw
            // نقسم الاسم الطويل على أكتر من سطر (القيمة بتفضل على أول سطر)
            val chunks = mutableListOf<String>(); var cur = ""
            for (w in l.label.split(' ')) { val t = if (cur.isEmpty()) w else "$cur $w"; if (cur.isNotEmpty() && fm.stringWidth(t) > avail) { chunks += cur; cur = w } else cur = t }
            if (cur.isNotEmpty() || chunks.isEmpty()) chunks += cur
            chunks.forEachIndexed { idx, c -> rows += VRow(if (idx == 0) l.value else "", c, f, l.center, false, h) }
        }
        val total = rows.sumOf { it.h } + 20
        val img = BufferedImage(width, total, BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.color = Color.WHITE; g.fillRect(0, 0, width, total); g.color = Color.BLACK
        var y = 6
        for (r in rows) {
            if (r.sep) { var x = margin; while (x < width - margin) { g.fillRect(x, y + 6, 6, 2); x += 10 } }
            else {
                g.font = r.font; val fm = g.fontMetrics; val base = y + fm.ascent + 3
                if (r.center) g.drawString(r.right, (width - fm.stringWidth(r.right)) / 2, base)
                else { if (r.right.isNotEmpty()) g.drawString(r.right, width - margin - fm.stringWidth(r.right), base); if (r.left.isNotEmpty()) g.drawString(r.left, margin, base) }
            }
            y += r.h
        }
        g.dispose(); probe.dispose()
        return img
    }

    fun escposRaster(img: BufferedImage, cfg: PrinterConfig): ByteArray {
        val w = img.width; val h = img.height; val wb = w / 8
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0x1B, 0x40))
        if (cfg.openDrawer) out.write(byteArrayOf(0x1B, 0x70, 0x00, 0x19, 0xFA.toByte()))
        var y = 0
        while (y < h) {
            val band = minOf(128, h - y)
            out.write(byteArrayOf(0x1D, 0x76, 0x30, 0x00, (wb and 0xFF).toByte(), (wb shr 8).toByte(), (band and 0xFF).toByte(), (band shr 8).toByte()))
            val data = ByteArray(wb * band)
            for (r in 0 until band) for (c in 0 until w) {
                val rgb = img.getRGB(c, y + r); val lum = (((rgb shr 16) and 0xFF) * 299 + ((rgb shr 8) and 0xFF) * 587 + (rgb and 0xFF) * 114) / 1000
                if (lum < 150) data[r * wb + c / 8] = (data[r * wb + c / 8].toInt() or (0x80 shr (c % 8))).toByte()
            }
            out.write(data); y += band
        }
        out.write(byteArrayOf(0x1B, 0x64, 0x04)); out.write(byteArrayOf(0x1D, 0x56, 0x42, 0x00))
        return out.toByteArray()
    }

    fun escposText(lines: List<RLine>, cfg: PrinterConfig): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0x1B, 0x40))
        if (cfg.openDrawer) out.write(byteArrayOf(0x1B, 0x70, 0x00, 0x19, 0xFA.toByte()))
        val cols = if (cfg.widthDots >= 576) 48 else 32
        for (l in lines) {
            val s = if (l.sep) "-".repeat(cols) else if (l.center) l.label else if (l.value.isEmpty()) l.label else l.label + " ".repeat((cols - l.label.length - l.value.length).coerceAtLeast(1)) + l.value
            out.write((s + "\n").toByteArray(Charsets.UTF_8))
        }
        out.write(byteArrayOf(0x1B, 0x64, 0x04)); out.write(byteArrayOf(0x1D, 0x56, 0x42, 0x00))
        return out.toByteArray()
    }

    /** يبعت البايتات للطابعة. بيرجّع null لو نجح، وإلا نص الخطأ. */
    fun sendBytes(ip: String, port: Int, bytes: ByteArray): String? = try {
        Socket().use { s -> s.connect(InetSocketAddress(ip.trim(), port), 3000); s.soTimeout = 5000; s.getOutputStream().use { it.write(bytes); it.flush() } }
        null
    } catch (e: Exception) { e.message ?: e.javaClass.simpleName }

    private fun send(cfg: PrinterConfig, lines: List<RLine>) {
        if (cfg.ip.isBlank()) { status = "اكتب عنوان IP الطابعة في الإعدادات"; return }
        status = "بيطبع…"
        Thread {
            val err = try {
                val bytes = if (cfg.mode == "text") escposText(lines, cfg) else escposRaster(render(lines, cfg.widthDots), cfg)
                sendBytes(cfg.ip, cfg.port, bytes)
            } catch (t: Throwable) { t.message ?: t.javaClass.simpleName }
            status = if (err == null) "تمت الطباعة" else "فشلت الطباعة: $err"
        }.start()
    }

    fun printInvoice(model: AppModel, inv: Invoice, auto: Boolean = false) {
        val cfg = model.data.printer
        if (!cfg.enabled || (auto && !cfg.autoPrint)) return
        val cust = model.data.customers.firstOrNull { it.id == inv.customerId }?.name
        send(cfg, receipt(inv, model.data.shopName, cfg, cust))
    }

    fun testPage(model: AppModel) {
        val cfg = model.data.printer
        val l = mutableListOf(RLine(label = model.data.shopName.ifBlank { "اودي كاش" }, center = true, big = true, bold = true), RLine(label = "صفحة تجربة الطابعة", center = true), RLine(sep = true),
            RLine("بند تجريبي", Money.fmt(1250), bold = true), RLine("  ٢ × " + Money.fmt(625), ""), RLine(sep = true), RLine("الإجمالي", Money.fmt(1250), bold = true, big = true), RLine(sep = true),
            RLine(label = "اللغة العربية: أهلاً بيك في اودي كاش", center = true), RLine(label = cfg.footer, center = true))
        send(cfg, l)
    }
}
