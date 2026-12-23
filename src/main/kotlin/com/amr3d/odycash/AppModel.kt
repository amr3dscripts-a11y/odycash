package com.amr3d.odycash

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.amr3d.odycash.core.Item
import com.amr3d.odycash.core.Line
import com.amr3d.odycash.core.MobileImport
import com.amr3d.odycash.data.AppData
import com.amr3d.odycash.data.Loaded
import com.amr3d.odycash.data.Store
import com.amr3d.odycash.model.*

data class InboxResult(val added: Int, val duplicates: Int)

data class RecvLine(val itemId: String, val qtyMilli: Long, val costTotal: Long, val toWarehouse: Boolean)

/** حالة التطبيق الواحدة: أي تعديل بيتحفظ على القرص الأول، ولو الحفظ فشل الشاشة ما بتتغيّرش. */
class AppModel(private val store: Store, initial: Loaded) {
    var data by mutableStateOf(initial.data); private set

    /** سلة الفاتورة الحالية: هنا (مش جوّه الشاشة) عشان ما تضيعش لما تروح لصفحة تانية وترجع. */
    val cart = mutableStateListOf<Line>()

    /** يعلّق السلة الحالية ويفضّيها. بيتحفظ على الجهاز. */
    fun holdCart(): Boolean {
        if (cart.isEmpty()) return false
        val inv = HeldInvoice(System.currentTimeMillis(), cart.map { HeldLine(it.item.id, it.item.name, it.item.price, it.qtyMilli) })
        if (!update { it.copy(held = it.held + inv) }) return false
        cart.clear(); return true
    }

    /** يرجّع فاتورة معلّقة للسلة. لو في السلة أصناف بتتعلّق الأول عشان ما تضيعش. */
    fun resumeHeld(at: Long): Boolean {
        val inv = data.held.firstOrNull { it.at == at } ?: return false
        val parked = if (cart.isEmpty()) null else HeldInvoice(System.currentTimeMillis(), cart.map { HeldLine(it.item.id, it.item.name, it.item.price, it.qtyMilli) })
        if (!update { d -> d.copy(held = d.held.filter { it.at != at } + listOfNotNull(parked)) }) return false
        cart.clear(); cart.addAll(inv.lines.map { Line(Item(it.id, it.name, it.price), it.qtyMilli) }); return true
    }
    val restored = initial.restoredFromBackup
    var error by mutableStateOf<String?>(null); private set

    fun update(f: (AppData) -> AppData): Boolean {
        val d = f(data)
        val r = store.save(d)
        return if (r.isSuccess) { data = d; error = null; true } else { error = "مقدرتش أحفظ التعديل، حاول تاني"; false }
    }
    fun chooseActivity(id: String) = update { it.copy(activityId = id, items = if (it.items.isEmpty() && id == "super") Inv.sample() else it.items) }
    fun finishSetup(f: Features, sellBelow: Boolean) = update { it.copy(setupDone = true, features = f, allowSellBelowStock = sellBelow) }
    fun setFeatures(f: Features) = update { it.copy(features = f) }

    /** البيع بينقّص الرصيد (والعلبة بتنقّص بعدد قطعها) وبيخصم من طبقات التكلفة الأقدم أولًا. */
    fun sell(lines: List<Line>) = update { d ->
        val allow = d.allowSellBelowStock
        val extra = mutableListOf<LogEntry>()
        val items = d.items.map { i ->
            val q = lines.filter { it.item.id.substringBefore("#box") == i.id }
                .sumOf { if (it.item.id.endsWith("#box")) it.qtyMilli * i.boxQty.coerceAtLeast(1) else it.qtyMilli }
            if (q == 0L) i else {
                if (allow && q > i.qtyMilli) extra += LogEntry(System.currentTimeMillis(), "أحمد",
                    "بيع بدون رصيد كافي: ${i.name} - الرصيد ${Inv.fmtShop(i, i.qtyMilli)} والمباع ${Inv.fmtShop(i, q)}")
                i.copy(qtyMilli = if (allow) i.qtyMilli - q else (i.qtyMilli - q).coerceAtLeast(0), layers = Inv.consume(i.layers, q))
            }
        }
        d.copy(items = items, log = d.log + extra)
    }

    /** يحط الطلبات الجديدة في «أصناف من الموبايل» (من غير ما يلمس المخزون). اللي اتراجع قبل كده أو موجود في القايمة بيتتخطى. بيرجّع عدد الجديد. */
    fun addToInbox(reqs: List<MobileRequest>): Int {
        val known = data.inbox.map { it.id }.toSet() + data.importedIds
        val fresh = reqs.distinctBy { it.id }.filter { it.id !in known }
        if (fresh.isEmpty()) return 0
        return if (update { it.copy(inbox = it.inbox + fresh) }) fresh.size else 0
    }
    /** اعتماد الطلبات: الجديد يدخل المخزون بكميته وأسعاره، واللي باركوده موجود بيتخطى (رصيده الحالي هو الصح). */
    fun approveRequests(ids: Set<String>): InboxResult {
        var added = 0; var dup = 0
        val ok = update { d ->
            val now = System.currentTimeMillis()
            val picked = d.inbox.filter { it.id in ids }
            var items = d.items
            picked.forEach { r ->
                if (r.barcode.isNotBlank() && items.any { it.barcode == r.barcode }) dup++
                else {
                    val r2 = if (r.place == "warehouse" && !d.features.warehouse) r.copy(place = "shop") else r
                    items = items + MobileImport.toItem(r2, now); added++
                }
            }
            if (picked.isEmpty()) d else d.copy(items = items, inbox = d.inbox.filter { it.id !in ids }, importedIds = d.importedIds + picked.map { it.id },
                log = d.log + LogEntry(now, "أحمد", "اعتماد أصناف من الموبايل: $added جديد" + if (dup > 0) " و$dup موجود بالفعل" else ""))
        }
        return if (ok) InboxResult(added, dup) else InboxResult(0, 0)
    }
    /** تعديل طلب مستني قبل اعتماده (الاسم/الباركود/الكمية/الأسعار/المكان). */
    fun editRequest(x: MobileRequest): Boolean = update { d -> d.copy(inbox = d.inbox.map { if (it.id == x.id) x else it }) }
    fun rejectRequests(ids: Set<String>): Boolean = update { d ->
        d.copy(inbox = d.inbox.filter { it.id !in ids }, importedIds = d.importedIds + d.inbox.filter { it.id in ids }.map { it.id })
    }

    fun addSupplier(name: String, phone: String = ""): Supplier? {
        val s = Supplier("s${System.currentTimeMillis()}", name.trim(), phone.trim())
        return if (update { it.copy(suppliers = it.suppliers + s) }) s else null
    }
    /** الاستلام: بيزوّد الرصيد في المحل أو المخزن، وبيعمل طبقة تكلفة جديدة، وبيسجّل الباقي على المورد. سعر البيع ما بيتغيّرش أبدًا من هنا. */
    fun receive(supplierId: String?, supplierName: String, lines: List<RecvLine>, paid: Long): Boolean = update { d ->
        val now = System.currentTimeMillis()
        val total = lines.sumOf { it.costTotal }
        val items = d.items.map { i ->
            val ls = lines.filter { it.itemId == i.id }
            if (ls.isEmpty()) i else {
                var n = i
                ls.forEach { l ->
                    n = n.copy(
                        qtyMilli = n.qtyMilli + (if (l.toWarehouse) 0 else l.qtyMilli),
                        warehouseMilli = n.warehouseMilli + (if (l.toWarehouse) l.qtyMilli else 0),
                        cost = (l.costTotal * 1000 + l.qtyMilli / 2) / l.qtyMilli,
                        layers = n.layers + CostLayer(now, l.qtyMilli, l.costTotal))
                }
                n
            }
        }
        val sups = d.suppliers.map { if (it.id == supplierId) it.copy(owed = it.owed + total - paid) else it }
        val p = Purchase("p$now", now, supplierId ?: "", supplierName,
            lines.map { l -> PurchaseLine(l.itemId, d.items.first { it.id == l.itemId }.name, l.qtyMilli, l.costTotal, l.toWarehouse) }, total, paid)
        d.copy(items = items, suppliers = sups, purchases = d.purchases + p)
    }
    fun paySupplier(id: String, amount: Long) = update { d ->
        val name = d.suppliers.firstOrNull { it.id == id }?.name ?: ""
        d.copy(suppliers = d.suppliers.map { if (it.id == id) it.copy(owed = it.owed - amount) else it },
            log = d.log + LogEntry(System.currentTimeMillis(), "أحمد", "سداد للمورد $name: ${com.amr3d.odycash.core.Money.fmt(amount)}"))
    }
    /** نقل بين المخزن والمحل (لو المخزن مفعّل). */
    fun transfer(itemId: String, qMilli: Long, toShop: Boolean): Boolean {
        val it0 = data.items.firstOrNull { it.id == itemId } ?: return false
        val have = if (toShop) it0.warehouseMilli else it0.qtyMilli
        if (qMilli <= 0 || qMilli > have) { error = "المتاح للنقل ${Inv.fmtShop(it0, have)} بس"; return false }
        return update { d ->
            d.copy(items = d.items.map { i ->
                if (i.id != itemId) i
                else if (toShop) i.copy(qtyMilli = i.qtyMilli + qMilli, warehouseMilli = i.warehouseMilli - qMilli)
                else i.copy(qtyMilli = i.qtyMilli - qMilli, warehouseMilli = i.warehouseMilli + qMilli)
            })
        }
    }
}
