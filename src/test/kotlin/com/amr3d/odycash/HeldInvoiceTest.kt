package com.amr3d.odycash

import com.amr3d.odycash.core.Item
import com.amr3d.odycash.core.Line
import com.amr3d.odycash.data.AppData
import com.amr3d.odycash.data.Loaded
import com.amr3d.odycash.data.Store
import java.nio.file.Files
import kotlin.test.*

class HeldInvoiceTest {
    private val a = Line(Item("a", "لبن", 1250), 2000)
    private val b = Line(Item("b", "سكر", 3000), 500)

    @Test fun holdSurvivesAndIsSavedOnDisk() {
        val dir = Files.createTempDirectory("ody-h").toFile()
        val store = Store(dir)
        val m = AppModel(store, Loaded(AppData(), false))
        m.cart.add(a); m.cart.add(b)
        assertTrue(m.holdCart())
        assertTrue(m.cart.isEmpty()); assertEquals(1, m.data.held.size)
        assertEquals(1, Store(dir).load().data.held.size) // لسه موجودة بعد إعادة فتح البرنامج
        assertTrue(m.resumeHeld(m.data.held.single().at))
        assertEquals(listOf(a, b), m.cart.toList()); assertTrue(m.data.held.isEmpty())
    }
    @Test fun resumingParksTheCurrentCartInsteadOfLosingIt() {
        val m = AppModel(Store(Files.createTempDirectory("ody-h2").toFile()), Loaded(AppData(), false))
        m.cart.add(a); m.holdCart()
        m.cart.add(b)
        m.resumeHeld(m.data.held.single().at)
        assertEquals(listOf(a), m.cart.toList())
        assertEquals(1, m.data.held.size); assertEquals("سكر", m.data.held.single().lines.single().name)
    }
    @Test fun emptyCartIsNotHeld() {
        val m = AppModel(Store(Files.createTempDirectory("ody-h3").toFile()), Loaded(AppData(), false))
        assertFalse(m.holdCart()); assertTrue(m.data.held.isEmpty())
    }
}
