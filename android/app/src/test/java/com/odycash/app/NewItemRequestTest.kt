package com.odycash.app

import com.odycash.app.core.NewItemExtra
import com.odycash.app.core.NewItemRequest
import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * عقد ملف casherk-newitem-*.json بعد دمج الوحدات مع العلب/الكرتونات/كود الميزان:
 * الكمية بالوحدة الأساسية + `unitWord` و`scale` (كاشيرك 1.1.135)، ونفس الوحدة في `unit` كمان
 * (نسخة Odycash على الكمبيوتر)، والقطعة من غير أي مفتاح زيادة زي الأول.
 */
class NewItemRequestTest {

    private fun out(r: NewItemRequest) = JSONObject(r.toJson().toString())

    @Test
    fun kiloGoesAsBaseQuantityWithUnitWordAndScale() {
        // ٢.٥ كيلو اللي الكاشير كتبها = ٢٥٠٠ جرام في الملف
        val r = NewItemRequest.new("سكر", "6221031", qty = 2500.0, sellPrice = 30.0, buyPrice = 25.0, place = "shop", extra = NewItemExtra(unitWord = "كيلو", scale = 1000))
        val o = out(r)
        assertEquals(2500.0, o.getDouble("qty"))
        assertEquals("كيلو", o.getString("unitWord"))   // كاشيرك 1.1.135
        assertEquals("كيلو", o.getString("unit"))       // نسخة Odycash على الكمبيوتر
        assertEquals(1000, o.getInt("scale"))
        assertEquals("shop", o.getString("place"))
        val back = assertNotNull(NewItemRequest.parse(o.toString()))
        assertTrue(back.isMeasured)
        assertEquals("كيلو", back.unitWord)
        assertEquals(1000, back.unitScale)
        assertEquals(2500.0, back.qtyBase())
        assertEquals("2.5 كيلو", back.qtyText())
    }

    @Test
    fun meterIsCentimetresInTheFile() {
        val r = NewItemRequest.new("سلك", "555", qty = 35.0, sellPrice = 4.0, extra = NewItemExtra(unitWord = "متر", scale = 100))
        val o = out(r)
        assertEquals(35.0, o.getDouble("qty"))
        assertEquals(100, o.getInt("scale"))
        assertEquals("متر", o.getString("unitWord"))
        val back = assertNotNull(NewItemRequest.parse(o.toString()))
        assertEquals("35 سم", back.qtyText())
    }

    @Test
    fun pieceRequestHasNoUnitKeys() {
        val o = out(NewItemRequest.new("شاي", "123", qty = 6.0, sellPrice = 10.0))
        assertFalse(o.has("unitWord"))
        assertFalse(o.has("unit"))
        assertFalse(o.has("scale"))
        assertFalse(o.has("place"))
        assertFalse(o.has("boxQty"))
        assertFalse(o.has("plu"))
        assertEquals(6.0, o.getDouble("qty"))
        val back = assertNotNull(NewItemRequest.parse(o.toString()))
        assertFalse(back.isMeasured)
        assertEquals("قطعة", back.unitLabel)
        assertEquals(1, back.unitScale)
        assertEquals("6 قطعة", back.qtyText())
    }

    @Test
    fun boxAndCartonKeepTheirFields() {
        // علبة/كرتونة: عدد القطع في العلبة + سعر العلبة بيع وشراء (زي نسخة الويندوز)
        val r = NewItemRequest.new("عصير", "622", qty = 24.0, sellPrice = 10.0, buyPrice = 8.0, extra = NewItemExtra(boxQty = 12, boxSell = 120.0, boxBuy = 96.0))
        val o = out(r)
        assertEquals(12, o.getInt("boxQty"))
        assertEquals(120.0, o.getDouble("boxSellPrice"))
        assertEquals(96.0, o.getDouble("boxBuyPrice"))
        assertEquals(24.0, o.getDouble("qty"))
        assertFalse(o.has("unitWord"))
        val back = assertNotNull(NewItemRequest.parse(o.toString()))
        assertEquals(12, back.boxQty)
        assertEquals(120.0, back.boxSellPrice)
        assertEquals(96.0, back.boxBuyPrice)
        assertEquals("24 قطعة", back.qtyText())
    }

    @Test
    fun scaleCodeTravelsWithWeightedItems() {
        val r = NewItemRequest.new("جبنة", "", qty = 1000.0, sellPrice = 80.0, extra = NewItemExtra(unitWord = "كيلو", scale = 1000, plu = "12345"))
        val o = out(r)
        assertEquals("12345", o.getString("plu"))
        val back = assertNotNull(NewItemRequest.parse(o.toString()))
        assertEquals("12345", back.plu)
        assertEquals("1 كيلو", back.qtyText())
    }

    @Test
    fun boxQtyBelowTwoIsNotWritten() {
        val o = out(NewItemRequest.new("حاجة", "9", qty = 1.0, extra = NewItemExtra(boxQty = 1)))
        assertFalse(o.has("boxQty"))
    }

    @Test
    fun oldRequestWithoutAnyUnitFieldsIsPiece() {
        // طلب قديم على الدرايف (قبل الوحدات): قطعة، scale = 1، ومفيش أي كسر
        val back = assertNotNull(NewItemRequest.parse("""{"schemaVersion":1,"id":"a","name":"لبن","barcode":"1","status":"submitted","qty":10,"sellPrice":12.5,"buyPrice":8}"""))
        assertFalse(back.isMeasured)
        assertEquals(1, back.unitScale)
        assertEquals(10.0, back.qtyBase())
        assertEquals("10 قطعة", back.qtyText())
        assertNull(back.unitWord)
        assertNull(back.boxQty)
        assertNull(back.plu)
    }

    @Test
    fun oldKiloRequestWithBigUnitQuantityStillReadsRight() {
        // طلب اتكتب من نسخة 1.0.14: unit = كيلو والكمية ٢.٥ بالوحدة الكبيرة (مفيش scale)
        val back = assertNotNull(NewItemRequest.parse("""{"id":"b","name":"جبنة","barcode":"2","status":"submitted","unit":"كيلو","qty":2.5,"sellPrice":80,"plu":"12345"}"""))
        assertTrue(back.isMeasured)
        assertEquals("كيلو", back.unitWord)
        assertEquals(1000, back.unitScale)
        assertEquals(2500.0, back.qtyBase())
        assertEquals("2.5 كيلو", back.qtyText())
        assertEquals("12345", back.plu)
    }

    @Test
    fun zeroOrBadScaleFallsBack() {
        // scale = 0 أو مش رقم: القطعة بترجع 1، والوحدة المعروفة بترجع مقياسها (كيلو 1000)
        val piece = assertNotNull(NewItemRequest.parse("""{"id":"c","name":"شاي","qty":3,"scale":0}"""))
        assertEquals(1, piece.unitScale)
        assertEquals("3 قطعة", piece.qtyText())
        val kilo = assertNotNull(NewItemRequest.parse("""{"id":"d","name":"سكر","qty":2500,"unitWord":"كيلو","scale":0}"""))
        assertEquals(1000, kilo.unitScale)
        assertEquals(2500.0, kilo.qtyBase())
        assertEquals("2.5 كيلو", kilo.qtyText())
        val junk = assertNotNull(NewItemRequest.parse("""{"id":"e","name":"سكر","qty":2500,"unitWord":"كيلو","scale":"كسر"}"""))
        assertEquals(1000, junk.unitScale)
        assertEquals("2.5 كيلو", junk.qtyText())
    }

    @Test
    fun unknownUnitWordIsPieceNotAGuess() {
        val back = assertNotNull(NewItemRequest.parse("""{"id":"f","name":"حاجة","qty":4,"unitWord":"درزن","scale":12}"""))
        assertFalse(back.isMeasured)
        assertEquals(1, back.unitScale)
        assertEquals("4 قطعة", back.qtyText())
    }

    @Test
    fun pieceWithBoxesInBoxesIsSentAsPieces() {
        // الكمية بالعلب بتتحول لقطع قبل الإرسال (٣ علب × ١٢ = ٣٦ قطعة)
        val r = NewItemRequest.new("مياه", "777", qty = 36.0, extra = NewItemExtra(boxQty = 12))
        val back = assertNotNull(NewItemRequest.parse(out(r).toString()))
        assertEquals(36.0, back.qtyBase())
        assertEquals("36 قطعة", back.qtyText())
    }
}
