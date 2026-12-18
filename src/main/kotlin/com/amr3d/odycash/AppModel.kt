package com.amr3d.odycash

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.amr3d.odycash.core.Line
import com.amr3d.odycash.data.AppData
import com.amr3d.odycash.data.Loaded
import com.amr3d.odycash.data.Store
import com.amr3d.odycash.model.*

data class RecvLine(val itemId: String, val qtyMilli: Long, val costTotal: Long, val toWarehouse: Boolean)

/** حالة التطبيق الواحدة: أي تعديل بيتحفظ على القرص الأول، ولو الحفظ فشل الشاشة ما بتتغيّرش. */
class AppModel(private val store: Store, initial: Loaded) {
    var data by mutableStateOf(initial.data); private set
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
