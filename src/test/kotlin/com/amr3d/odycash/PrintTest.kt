package com.amr3d.odycash

import com.amr3d.odycash.model.*
import com.amr3d.odycash.print.Printing
import java.awt.image.BufferedImage
import kotlin.test.*

class PrintTest {
    private val inv = Invoice("i1", 7, 0, "أحمد", "s", listOf(SaleLine("a", "لبن", 2000, 1250, 2500, 1200), SaleLine("b", "جبنة", 500, 8000, 4000, 2500, offerPct = 10)),
        6500, listOf(PayPart("CASH", 7000)), change = 500, changeTo = "CASH")

    @Test fun receiptHasTotalsAndLines() {
        val l = Printing.receipt(inv, "محل", PrinterConfig(footer = "شكراً"), "منى")
        assertTrue(l.any { it.label == "الإجمالي" && it.value.isNotBlank() })
        assertTrue(l.any { it.label == "لبن" }); assertTrue(l.any { it.label.contains("عرض 10") })
        assertTrue(l.any { it.label == "الباقي" }); assertTrue(l.any { it.label == "العميل" && it.value == "منى" })
    }
    @Test fun rasterCommandIsWellFormed() {
        val img = BufferedImage(384, 40, BufferedImage.TYPE_INT_RGB)
        for (x in 0 until 384) for (y in 0 until 40) img.setRGB(x, y, if (y < 10) 0x000000 else 0xFFFFFF)
        val b = Printing.escposRaster(img, PrinterConfig(widthDots = 384))
        assertEquals(0x1B.toByte(), b[0]); assertEquals(0x40.toByte(), b[1])
        val i = b.indexOfFirst { it == 0x1D.toByte() }
        assertEquals(0x76.toByte(), b[i + 1]); assertEquals(48, b[i + 4].toInt()); assertEquals(0, b[i + 5].toInt()); assertEquals(40, b[i + 6].toInt())
        assertEquals(0xFF.toByte(), b[i + 8])            // أول صف أسود بالكامل
        assertEquals(0x00.toByte(), b[i + 8 + 48 * 20])  // صف أبيض
        assertEquals(0x56.toByte(), b[b.size - 3])        // أمر القص في الآخر
    }
    @Test fun textModeEncodesLines() {
        val b = Printing.escposText(Printing.receipt(inv, "محل", PrinterConfig(widthDots = 576), null), PrinterConfig(widthDots = 576, openDrawer = true))
        assertTrue(String(b, Charsets.UTF_8).contains("الإجمالي"))
        assertTrue(b.toList().windowed(2).any { it[0] == 0x1B.toByte() && it[1] == 0x70.toByte() })
    }
}
