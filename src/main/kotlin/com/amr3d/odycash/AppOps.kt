package com.amr3d.odycash

import com.amr3d.odycash.core.Money
import com.amr3d.odycash.core.OfferRule
import com.amr3d.odycash.core.PriceRaise
import com.amr3d.odycash.model.*

// عمليات المخزون والعروض والتصنيع والمرتجعات والتوصيل والشيكات. كلها بتمر على AppModel.update (حفظ آمن).

fun AppModel.offerRules(): List<OfferRule> = data.offers.filter { it.active }.mapNotNull { o ->
    val ids = data.items.filter { it.id in o.itemIds || (it.group.isNotBlank() && it.group in o.groups) }.map { it.id }.toSet()
    if (ids.isEmpty()) null else OfferRule(ids + ids.map { it + "#box" }, o.pct)
}

fun AppModel.saveOffer(o: OfferDef): Boolean {
    if (o.name.isBlank()) return fail("اكتب اسم العرض")
    if (o.pct !in 1..99) return fail("النسبة لازم تكون من ١ لـ٩٩")
    if (o.itemIds.isEmpty() && o.groups.isEmpty()) return fail("اختار أصناف أو مجموعات للعرض")
    return update { d -> d.copy(offers = if (d.offers.any { it.id == o.id }) d.offers.map { if (it.id == o.id) o else it } else d.offers + o) }
}
fun AppModel.deleteOffer(id: String): Boolean = update { d -> d.copy(offers = d.offers.filter { it.id != id }) }

/** الكمية المحجوزة في الفواتير المعلّقة (بالقطعة) علشان ما تتباعش لحد تاني. */
fun AppModel.reservedMilli(itemId: String): Long {
    val box = (data.items.firstOrNull { it.id == itemId }?.boxQty ?: 1).coerceAtLeast(1)
    return data.held.sumOf { h -> h.lines.sumOf { l ->
        if (l.id.substringBefore("#box") != itemId) 0L else if (l.id.endsWith("#box")) l.qtyMilli * box else l.qtyMilli } }
}

/** باركود الميزان: ١٣ رقم بيبدأ بـ٢: كود الصنف (٥) + القيمة (٥: جرامات أو سعر بالقروش حسب الإعداد) + رقم تحقق. */
fun AppModel.scaleParse(code: String): Pair<StockItem, Long>? {
    if (code.length != 13 || code[0] != '2' || !code.all { it.isDigit() }) return null
    val plu = code.substring(1, 6); val value = code.substring(6, 11).toLong()
    val item = data.items.firstOrNull { it.plu.isNotBlank() && it.plu == plu } ?: return null
    val q = if (data.scaleMode == "price") { if (item.price <= 0) return null else value * 1000 / item.price } else value
    return if (q <= 0) null else item to q
}

/** جرد: بيظبط رصيد المحل أو المخزن على العدّ الفعلي. counts = رصيد لكل صنف (بالألف). */
fun AppModel.applyCounts(counts: Map<String, Long>, warehouse: Boolean, note: String): Boolean {
    if (counts.isEmpty()) return fail("مفيش أصناف اتعدّت")
    val who = me.name
    return update { d ->
        val now = System.currentTimeMillis(); val logs = mutableListOf<LogEntry>()
        val items = d.items.map { i ->
            val c = counts[i.id] ?: return@map i
            val cur = if (warehouse) i.warehouseMilli else i.qtyMilli
            if (c == cur) return@map i
            logs += LogEntry(now, who, "جرد ${i.name} (${if (warehouse) "المخزن" else "المحل"}): كان ${Inv.fmtShop(i, cur)} وبقى ${Inv.fmtShop(i, c)}" + if (note.isBlank()) "" else " - $note")
            if (warehouse) i.copy(warehouseMilli = c)
            else {
                val diff = c - cur
                val layers = if (diff > 0) i.layers + CostLayer(now, diff, i.cost * diff / 1000) else Inv.consumeCost(i.layers, -diff, i.cost).first
                i.copy(qtyMilli = c, layers = layers)
            }
        }
        d.copy(items = items, log = d.log + logs)
    }
}

fun AppModel.recordWaste(itemId: String, qtyMilli: Long, warehouse: Boolean, reason: String): Boolean {
    val i0 = data.items.firstOrNull { it.id == itemId } ?: return fail("الصنف مش موجود")
    val have = if (warehouse) i0.warehouseMilli else i0.qtyMilli
    if (qtyMilli <= 0) return fail("اكتب كمية صحيحة")
    if (qtyMilli > have) return fail("الكمية أكبر من المتاح (${Inv.fmtShop(i0, have)})")
    if (reason.isBlank()) return fail("اكتب السبب (انتهت صلاحية، كسر، تلف...)")
    val who = me.name
    return update { d ->
        val now = System.currentTimeMillis(); var cost = 0L
        val items = d.items.map { i ->
            if (i.id != itemId) i
            else if (warehouse) { cost = i.cost * qtyMilli / 1000; i.copy(warehouseMilli = i.warehouseMilli - qtyMilli) }
            else { val (ly, c) = Inv.consumeCost(i.layers, qtyMilli, i.cost); cost = c; i.copy(qtyMilli = i.qtyMilli - qtyMilli, layers = ly) }
        }
        d.copy(items = items, waste = d.waste + WasteRec("w$now", now, who, itemId, i0.name, qtyMilli, cost, reason.trim()),
            log = d.log + LogEntry(now, who, "هالك ${i0.name}: ${Inv.fmtShop(i0, qtyMilli)} (${Money.fmt(cost)}) - ${reason.trim()}"))
    }
}

fun AppModel.raisePrices(changes: List<PriceRaise.Change>, label: String): Boolean {
    if (changes.isEmpty()) return fail("مفيش تغيير")
    val by = changes.associateBy { it.item.id }; val who = me.name
    return update { d ->
        d.copy(items = d.items.map { i -> by[i.id]?.let { i.copy(price = it.newPrice, boxPrice = it.newBoxPrice) } ?: i },
            log = d.log + LogEntry(System.currentTimeMillis(), who, "تعديل أسعار ${changes.size} صنف: $label"))
    }
}

// ---------- التصنيع داخل المحل ----------
fun AppModel.saveRecipe(r: Recipe): Boolean {
    if (r.name.isBlank()) return fail("اكتب اسم الوصفة")
    if (r.lines.isEmpty()) return fail("ضيف مكوّن واحد على الأقل")
    if (r.outputMilli <= 0) return fail("اكتب كمية الناتج")
    if (r.lines.any { it.itemId == r.outputId }) return fail("الصنف الناتج مينفعش يكون من مكوّناته")
    return update { d -> d.copy(recipes = if (d.recipes.any { it.id == r.id }) d.recipes.map { if (it.id == r.id) r else it } else d.recipes + r) }
}
fun AppModel.deleteRecipe(id: String): Boolean = update { d -> d.copy(recipes = d.recipes.filter { it.id != id }) }

/** تشغيل دفعات: بيخصم المكوّنات (بتكلفتها) ويزوّد الناتج بتكلفة محسوبة. */
fun AppModel.produce(recipeId: String, batches: Int): Boolean {
    val r = data.recipes.firstOrNull { it.id == recipeId } ?: return false
    if (batches <= 0) return fail("عدد الدفعات لازم يكون ١ أو أكتر")
    val out = data.items.firstOrNull { it.id == r.outputId } ?: return fail("الصنف الناتج اتمسح من المخزون")
    for (l in r.lines) {
        val i = data.items.firstOrNull { it.id == l.itemId } ?: return fail("مكوّن في الوصفة اتمسح من المخزون")
        if (i.qtyMilli < l.qtyMilli * batches) return fail("ناقص من ${i.name}: المتاح ${Inv.fmtShop(i, i.qtyMilli)}")
    }
    val who = me.name
    return update { d ->
        val now = System.currentTimeMillis(); var cost = 0L; var items = d.items
        r.lines.forEach { l ->
            items = items.map { i ->
                if (i.id != l.itemId) i else { val q = l.qtyMilli * batches; val (ly, c) = Inv.consumeCost(i.layers, q, i.cost); cost += c; i.copy(qtyMilli = i.qtyMilli - q, layers = ly) }
            }
        }
        val oq = r.outputMilli * batches
        items = items.map { i -> if (i.id != out.id) i else i.copy(qtyMilli = i.qtyMilli + oq, cost = if (oq > 0) cost * 1000 / oq else i.cost, layers = i.layers + CostLayer(now, oq, cost)) }
        d.copy(items = items, log = d.log + LogEntry(now, who, "تصنيع ${r.name} × $batches: ${Inv.fmtShop(out, oq)} بتكلفة ${Money.fmt(cost)}"))
    }
}

// ---------- مرتجع مورد وطلبات التوريد ----------
fun AppModel.supplierReturn(supplierId: String, itemId: String, warehouse: Boolean, qtyMilli: Long, credit: Long, cashBack: Boolean): Boolean {
    val s = data.suppliers.firstOrNull { it.id == supplierId } ?: return fail("اختار المورد")
    val i0 = data.items.firstOrNull { it.id == itemId } ?: return fail("اختار الصنف")
    val have = if (warehouse) i0.warehouseMilli else i0.qtyMilli
    if (qtyMilli <= 0 || qtyMilli > have) return fail("الكمية أكبر من المتاح (${Inv.fmtShop(i0, have)})")
    if (credit < 0) return fail("المبلغ لازم يكون صفر أو أكتر")
    if (cashBack && credit > 0 && currentShift == null) return fail("افتح وردية الأول عشان الفلوس ترجع للدرج")
    val who = me.name; val sid = currentShift?.id ?: ""
    return update { d ->
        val now = System.currentTimeMillis()
        val items = d.items.map { i ->
            if (i.id != itemId) i
            else if (warehouse) i.copy(warehouseMilli = i.warehouseMilli - qtyMilli)
            else i.copy(qtyMilli = i.qtyMilli - qtyMilli, layers = Inv.consumeCost(i.layers, qtyMilli, i.cost).first)
        }
        d.copy(items = items,
            suppliers = if (cashBack) d.suppliers else d.suppliers.map { if (it.id == supplierId) it.copy(owed = it.owed - credit) else it },
            moves = if (cashBack && credit > 0) d.moves + CashMove("m$now", now, sid, "supplier-return", "CASH", credit, who, supplierId, s.name) else d.moves,
            log = d.log + LogEntry(now, who, "مرتجع للمورد ${s.name}: ${Inv.fmtShop(i0, qtyMilli)} ${i0.name} بقيمة ${Money.fmt(credit)}" + if (cashBack) " (رجعت كاش)" else " (اتخصمت من حسابه)"))
    }
}
fun AppModel.saveSupplyOrder(o: SupplyOrder): Boolean = update { d -> d.copy(supplyOrders = if (d.supplyOrders.any { it.id == o.id }) d.supplyOrders.map { if (it.id == o.id) o else it } else d.supplyOrders + o) }
fun AppModel.deleteSupplyOrder(id: String): Boolean = update { d -> d.copy(supplyOrders = d.supplyOrders.filter { it.id != id }) }

// ---------- الشيكات ----------
fun AppModel.addCheque(c: Cheque): Boolean {
    if (c.amount <= 0) return fail("اكتب مبلغ الشيك")
    if (c.number.isBlank()) return fail("اكتب رقم الشيك")
    if (c.party.isBlank()) return fail("اكتب اسم صاحب الشيك")
    val who = me.name; val sid = currentShift?.id ?: ""
    return update { d ->
        val now = System.currentTimeMillis()
        d.copy(cheques = d.cheques + c,
            customers = if (c.incoming && c.partyId.isNotBlank()) d.customers.map { if (it.id == c.partyId) it.copy(balance = it.balance - c.amount) else it } else d.customers,
            suppliers = if (!c.incoming && c.partyId.isNotBlank()) d.suppliers.map { if (it.id == c.partyId) it.copy(owed = it.owed - c.amount) else it } else d.suppliers,
            moves = if (c.incoming && c.partyId.isNotBlank()) d.moves + CashMove("m$now", now, sid, "collect", "CHEQUE", c.amount, who, c.partyId, "شيك رقم ${c.number} - ${c.party}") else d.moves,
            log = d.log + LogEntry(now, who, "${if (c.incoming) "شيك وارد" else "شيك صادر"} رقم ${c.number} (${Money.fmt(c.amount)}) - ${c.party}"))
    }
}
/** تحصيل الشيك أو ارتداده. الارتداد بيرجّع المديونية. */
fun AppModel.setChequeStatus(id: String, status: String): Boolean {
    val c = data.cheques.firstOrNull { it.id == id } ?: return false
    if (c.status != "pending") return fail("الشيك ده اتقفل قبل كده")
    val who = me.name; val sid = currentShift?.id ?: ""
    return update { d ->
        val now = System.currentTimeMillis(); val bounced = status == "bounced"
        d.copy(cheques = d.cheques.map { if (it.id == id) it.copy(status = status) else it },
            customers = if (bounced && c.incoming && c.partyId.isNotBlank()) d.customers.map { if (it.id == c.partyId) it.copy(balance = it.balance + c.amount) else it } else d.customers,
            suppliers = if (bounced && !c.incoming && c.partyId.isNotBlank()) d.suppliers.map { if (it.id == c.partyId) it.copy(owed = it.owed + c.amount) else it } else d.suppliers,
            moves = if (bounced && c.incoming && c.partyId.isNotBlank()) d.moves + CashMove("m$now", now, sid, "collect", "CHEQUE", -c.amount, who, c.partyId, "شيك مرتد رقم ${c.number}") else d.moves,
            log = d.log + LogEntry(now, who, "شيك رقم ${c.number} (${c.party}): " + if (bounced) "ارتد" else "اتحصّل"))
    }
}

// ---------- مرتجعات المبيعات ----------
/** مرتجع جزئي أو كامل: qtys = كمية مرتجعة لكل سطر (برقم السطر، بنفس وحدة البيع). method = CASH / CUSTOMER / OTHER. */
fun AppModel.returnSale(invoiceId: String, qtys: Map<Int, Long>, method: String, customerId: String = "", restock: Boolean = true): ReturnRec? {
    val inv = data.invoices.firstOrNull { it.id == invoiceId } ?: return null
    if (inv.voided) { fail("الفاتورة دي ملغية"); return null }
    val cust = customerId.ifBlank { inv.customerId }
    if (method == "CUSTOMER" && cust.isBlank()) { fail("اختار العميل علشان الفلوس تروح على حسابه"); return null }
    if (method == "CASH" && currentShift == null) { fail("افتح وردية الأول عشان الفلوس تطلع من الدرج"); return null }
    val prior = data.returns.filter { it.invoiceId == invoiceId }.flatMap { it.parts }
    val parts = mutableListOf<RetPart>()
    for ((idx, q) in qtys.filter { it.value > 0 }) {
        val l = inv.lines.getOrNull(idx) ?: continue
        val done = prior.filter { it.lineIdx == idx }
        val left = l.qtyMilli - done.sumOf { it.qtyMilli }
        if (q > left) { fail("الكمية المرتجعة من ${l.name} أكبر من اللي اتباع (المتبقي ${Inv.text(left, 3)})"); return null }
        val last = q == left
        parts += RetPart(idx, q,
            if (last) l.total - done.sumOf { it.amount } else l.total * q / l.qtyMilli,
            if (last) l.cost - done.sumOf { it.cost } else l.cost * q / l.qtyMilli,
            if (last) l.baseMilli - done.sumOf { it.baseMilli } else l.baseMilli * q / l.qtyMilli)
    }
    if (parts.isEmpty()) { fail("اختار كمية للمرتجع"); return null }
    val amount = parts.sumOf { it.amount }; val cost = parts.sumOf { it.cost }
    val who = me.name; val sid = currentShift?.id ?: ""
    var made: ReturnRec? = null
    val ok = update { d ->
        val now = System.currentTimeMillis()
        val items = d.items.map { i ->
            val ps = parts.filter { inv.lines[it.lineIdx].itemId == i.id }
            if (ps.isEmpty() || !restock) i else i.copy(qtyMilli = i.qtyMilli + ps.sumOf { it.baseMilli }, layers = i.layers + CostLayer(now, ps.sumOf { it.baseMilli }, ps.sumOf { it.cost }))
        }
        val rec = ReturnRec("r$now", now, invoiceId, inv.no, who, parts, amount, cost, method, cust)
        made = rec
        val wasted = if (restock) emptyList() else parts.map { p -> WasteRec("w$now-${p.lineIdx}", now, who, inv.lines[p.lineIdx].itemId, inv.lines[p.lineIdx].name, p.baseMilli, p.cost, "مرتجع بدون إرجاع للمخزون (فاتورة ${inv.no})") }
        d.copy(items = items, returns = d.returns + rec, waste = d.waste + wasted,
            customers = if (method == "CUSTOMER") d.customers.map { if (it.id == cust) it.copy(balance = it.balance - amount) else it } else d.customers,
            moves = if (method == "CUSTOMER") d.moves else d.moves + CashMove("m$now", now, sid, "refund", if (method == "CASH") "CASH" else "OTHER", -amount, who, invoiceId, "مرتجع فاتورة ${inv.no}"),
            log = d.log + LogEntry(now, who, "مرتجع من فاتورة ${inv.no}: ${Money.fmt(amount)} (${when (method) { "CASH" -> "كاش من الدرج"; "CUSTOMER" -> "على حساب العميل"; else -> "غير كاش" }})"))
    }
    return if (ok) made else null
}

// ---------- التوصيل ----------
fun AppModel.addDelivery(dl: Delivery): Boolean {
    if (dl.address.isBlank()) return fail("اكتب العنوان")
    return update { d -> d.copy(deliveries = d.deliveries + dl) }
}
/** status: out (خرج) / done (اتسلّم) / failed (فشل) . مصروف المندوب بيتسجّل مرة واحدة عند التسليم أو الفشل. */
fun AppModel.setDeliveryStatus(id: String, status: String): Boolean {
    val dl = data.deliveries.firstOrNull { it.id == id } ?: return false
    val book = (status == "done" || status == "failed") && !dl.feeBooked && dl.fee > 0
    if (book && currentShift == null) return fail("افتح وردية الأول عشان مصروف المندوب يتسجّل")
    val ok = update { d -> d.copy(deliveries = d.deliveries.map { if (it.id == id) it.copy(status = status, feeBooked = it.feeBooked || book) else it }) }
    if (ok && book) addExpense("نقل وتوصيل", dl.fee, "مندوب ${dl.courier.ifBlank { "-" }} - فاتورة ${dl.no}", true)
    return ok
}

// ---------- الطابعة والنسخ الاحتياطي ----------
fun AppModel.setPrinter(p: PrinterConfig): Boolean = update { it.copy(printer = p) }
fun AppModel.setShopName(n: String): Boolean = update { it.copy(shopName = n.trim()) }
fun AppModel.setScaleMode(m: String): Boolean = update { it.copy(scaleMode = m) }
