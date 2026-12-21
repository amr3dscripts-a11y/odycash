package com.odycash.app

import com.odycash.app.core.Barcode
import com.odycash.app.core.ScanConfirmer
import org.junit.Assert.*
import org.junit.Test

class BarcodeTest {
    @Test fun checkDigit_validCodes() {
        assertTrue(Barcode.checkDigitOk("4006381333931")) // EAN-13
        assertTrue(Barcode.checkDigitOk("036000291452"))  // UPC-A
        assertTrue(Barcode.checkDigitOk("96385074"))      // EAN-8
    }

    @Test fun checkDigit_rejectsWrongOrMalformed() {
        assertFalse(Barcode.checkDigitOk("4006381333932"))
        assertFalse(Barcode.checkDigitOk("12345"))
        assertFalse(Barcode.checkDigitOk("40063813339AB"))
        assertFalse(Barcode.checkDigitOk(""))
    }

    @Test fun confirmer_needsTwoReadsInARow() {
        val c = ScanConfirmer()
        assertFalse(c.feed("A", 0))
        assertTrue(c.feed("A", 200))
    }

    @Test fun confirmer_differentCodeResetsCount() {
        val c = ScanConfirmer()
        assertFalse(c.feed("A", 0))
        assertFalse(c.feed("B", 100))
        assertFalse(c.feed("A", 200))
        assertTrue(c.feed("A", 300))
    }

    @Test fun confirmer_oldReadExpires() {
        val c = ScanConfirmer(windowMs = 1000)
        assertFalse(c.feed("A", 0))
        assertFalse(c.feed("A", 5000))
        assertTrue(c.feed("A", 5100))
    }

    @Test fun confirmer_sameCodeNotAcceptedAgainWhileHeld() {
        val c = ScanConfirmer()
        c.feed("A", 0); assertTrue(c.feed("A", 100))
        assertFalse(c.feed("A", 200)); assertFalse(c.feed("A", 300))
        // بعد ما يبعد وييجي تاني بعد الـcooldown يتقبل
        assertFalse(c.feed("A", 3000)); assertTrue(c.feed("A", 3100))
    }
}
