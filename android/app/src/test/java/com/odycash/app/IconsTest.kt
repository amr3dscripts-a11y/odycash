package com.odycash.app

import com.odycash.app.ui.Ic
import org.junit.Assert.assertTrue
import org.junit.Test

class IconsTest {
    @Test
    fun allIconsParse() {
        val names = listOf(
            "chart", "box", "clock", "wallet", "truck", "receipt", "clip", "unlink", "store", "phone", "alert",
            "plus", "check", "up", "down", "chev", "home", "users", "user", "info", "card", "undo", "cash",
        )
        for (n in names) {
            val v = Ic.vector(n)
            assertTrue("icon $n has no paths", v.root.size > 0)
        }
    }
}
