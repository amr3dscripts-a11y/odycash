package com.odycash.app

import com.odycash.app.core.CmdBuilder
import com.odycash.app.core.CmdSigner
import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CmdSignerTest {
    private val key = "casherk-demo-pair-key".toByteArray()

    private fun check(canon: String, hex: String) {
        val o = JSONObject(canon)
        assertEquals(canon, CmdSigner.canonical(o))
        assertEquals(hex, CmdSigner.hmacHex(canon, key))
        assertEquals(hex, CmdSigner.sign(JSONObject(canon), key).getString("sig"))
        assertTrue(CmdSigner.verify(CmdSigner.sign(JSONObject(canon), key), key))
    }

    @Test fun v1() = check(
        """{"body":{"barcode":"6221001234567","sellPrice":"12.50"},"by":"محمود","cmdId":"cmd-001","schemaVersion":"1","ts":"2026-12-03T04:00:00+02:00","type":"price.set"}""",
        "2a413a1525a927373a69fd73b05215c14f028fe3d618d41c3211c2e476ebe298",
    )

    @Test fun v2() = check(
        """{"body":{"barcode":"555","buyPrice":"20","name":"قماش قطن","perPack":"1","qty":"250","sellPrice":"30","unitWord":"متر"},"by":"أحمد","cmdId":"cmd-002","schemaVersion":"1","ts":"2026-12-03T04:05:30+02:00","type":"item.upsert"}""",
        "2a2bf5b3f722b2b674b22cf1bad8971bdbb4a697a8a056da06d93487682cb790",
    )

    @Test fun v3() = check(
        """{"body":{"name":"انس \"الحج\" حسن","note":"خط أول\nثاني","phone":"01014389922"},"by":"محمود","cmdId":"cmd-003","schemaVersion":"1","ts":"2026-12-03T04:10:00+02:00","type":"supplier.add"}""",
        "87d319d5c52500ab78417b5338aaa5effb19af4829d6debaf1eadc01825c5a8f",
    )

    @Test fun keyOrderDoesNotMatterAndTamperFails() {
        val a = JSONObject("""{"b":"1","a":{"z":"2","y":["x","w"]}}""")
        val b = JSONObject("""{"a":{"y":["x","w"],"z":"2"},"b":"1"}""")
        assertEquals(CmdSigner.canonical(a), CmdSigner.canonical(b))
        assertEquals("""{"a":{"y":["x","w"],"z":"2"},"b":"1"}""", CmdSigner.canonical(a))
        val s = CmdSigner.sign(a, key)
        assertTrue(CmdSigner.verify(s, key))
        s.getJSONObject("a").put("z", "3")
        assertFalse(CmdSigner.verify(s, key))
        assertFalse(CmdSigner.verify(CmdSigner.sign(a, key), "other".toByteArray()))
    }

    @Test fun builderMatchesVectors() {
        val p = CmdBuilder.priceSet("cmd-001", "محمود", "2026-12-03T04:00:00+02:00", "6221001234567", 12.5)
        assertEquals("2a413a1525a927373a69fd73b05215c14f028fe3d618d41c3211c2e476ebe298", CmdSigner.sign(p, key).getString("sig"))
        val i = CmdBuilder.itemUpsert("cmd-002", "أحمد", "2026-12-03T04:05:30+02:00", "555", "قماش قطن", 30.0, buyPrice = 20.0, unitWord = "متر", perPack = 1, qtyBase = 250)
        // buyPrice "20.00" from the builder differs from vector's "20": the signer signs whatever strings it is given
        assertEquals("20.00", i.getJSONObject("body").getString("buyPrice"))
        assertEquals("12.50", CmdBuilder.money(12.5)); assertEquals("30.00", CmdBuilder.money(30.0)); assertEquals("0.10", CmdBuilder.money(0.1))
    }
}
