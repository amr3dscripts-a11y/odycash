package com.amr3d.odycash

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.amr3d.odycash.core.Item
import com.amr3d.odycash.core.ChangeTo
import com.amr3d.odycash.core.Ledger
import com.amr3d.odycash.core.Line
import com.amr3d.odycash.core.Money
import com.amr3d.odycash.core.Payments
import com.amr3d.odycash.core.Tax
import com.amr3d.odycash.core.Tender
import com.amr3d.odycash.core.Totals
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
    // ---------- الجلسة والصلاحيات ----------
    private val owner = Employee("owner", "المدير", "", "owner")
    var sessionId by mutableStateOf("")
    /** لو اتحط كود للمدير أو لأي موظف، لازم الدخول بالكود. من غير أكواد البرنامج بيفتح على طول بصلاحية المدير. */
    val needsLogin: Boolean get() = sessionId.isBlank() && (data.ownerCode.isNotBlank() || data.employees.any { it.code.isNotBlank() })
    val me: Employee get() = if (sessionId.isBlank() || sessionId == "owner") owner else data.employees.firstOrNull { it.id == sessionId } ?: owner
    /** admin = للمدير بس (الموظفين والإعدادات). المدير المساعد بياخد الباقي. الكاشير بياخد اللي اتفتح له بس. */
    fun can(p: String): Boolean = me.role == "owner" || (me.role == "manager" && p != "admin") || p in me.perms
    fun login(code: String): Boolean {
        val c = code.trim(); if (c.isEmpty()) return false
        if (data.ownerCode.isNotBlank() && c == data.ownerCode) { sessionId = "owner"; return true }
        val e = data.employees.firstOrNull { it.code.isNotBlank() && it.code == c } ?: return false
        sessionId = e.id; return true
    }
    fun logout() { sessionId = "" }

    // ---------- الورديات والدرج ----------
    val currentShift: Shift? get() = data.shifts.lastOrNull { it.closedAt == 0L }
    fun drawerCash(): Long = currentShift?.let { Ledger.expectedCash(it, data.invoices, data.moves) } ?: 0L

    fun openShift(opening: Long): Boolean {
        if (currentShift != null) { error = "في وردية مفتوحة بالفعل"; return false }
        if (opening < 0) { error = "الرصيد الافتتاحي لازم يكون صفر أو أكتر"; return false }
        val sh = Shift("sh${System.currentTimeMillis()}", me.name, System.currentTimeMillis(), opening)
        return update { it.copy(shifts = it.shifts + sh) }
    }
    /** قفل الوردية: بيحسب المتوقع، ولو في فرق بيتسجّل في الاستثناءات. بيرجّع الوردية المقفولة. */
    fun closeShift(counted: Long, note: String = ""): Shift? {
        val sh = currentShift ?: return null
        val now = System.currentTimeMillis()
        val exp = Ledger.expectedCash(sh, data.invoices, data.moves)
        val closed = sh.copy(closedAt = now, countedCash = counted, expectedCash = exp, note = note)
        val who = me.name
        val ok = update { d ->
            d.copy(shifts = d.shifts.map { if (it.id == sh.id) closed else it },
                log = if (counted != exp) d.log + LogEntry(now, who, "فرق في الدرج عند قفل الوردية: المتوقع ${Money.fmt(exp)} والمعدود ${Money.fmt(counted)}") else d.log)
        }
        return if (ok) closed else null
    }
    fun addMove(kind: String, method: String, amount: Long, note: String, ref: String = ""): Boolean {
        if (method == "CASH" && currentShift == null) { error = "افتح وردية الأول"; return false }
        val now = System.currentTimeMillis()
        val m = CashMove("m$now", now, currentShift?.id ?: "", kind, method, amount, me.name, ref, note)
        return update { it.copy(moves = it.moves + m) }
    }
    fun addExpense(category: String, amount: Long, note: String, fromDrawer: Boolean): Boolean {
        if (amount <= 0) { error = "اكتب مبلغ صحيح"; return false }
        return addMove("expense", if (fromDrawer) "CASH" else "OTHER", -amount, if (note.isBlank()) category else "$category - $note", category)
    }

    // ---------- البيع ----------
    /** يكمّل فاتورة: بينقّص الرصيد (العلبة بعدد قطعها) من الطبقات الأقدم، ويسجّل التكلفة والدفع والآجل. محتاج وردية مفتوحة. */
    fun completeSale(totals: Totals, tenders: List<Tender>, changeTo: ChangeTo, customerId: String = "", note: String = ""): Invoice? {
        val sh = currentShift ?: run { error = "افتح وردية الأول"; return null }
        if (totals.lines.isEmpty()) return null
        val tx = Tax.calc(totals.total, data.tax)
        val st = Payments.settle(tx.total, tenders, changeTo)
        if (st.needsCustomer && customerId.isBlank()) { error = "اختار العميل الأول"; return null }
        val who = me.name
        var made: Invoice? = null
        val ok = update { d ->
            val now = System.currentTimeMillis()
            val extra = mutableListOf<LogEntry>()
            var items = d.items
            val sl = totals.lines.map { pl ->
                val rawId = pl.line.item.id
                val base = rawId.substringBefore("#box"); val box = rawId.endsWith("#box")
                val i0 = items.firstOrNull { it.id == base }
                val q = if (box) pl.line.qtyMilli * (i0?.boxQty ?: 1).coerceAtLeast(1) else pl.line.qtyMilli
                var cost = 0L
                if (i0 != null) {
                    if (d.allowSellBelowStock && q > i0.qtyMilli)
                        extra += LogEntry(now, who, "بيع بدون رصيد كافي: ${i0.name} - الرصيد ${Inv.fmtShop(i0, i0.qtyMilli)} والمباع ${Inv.fmtShop(i0, q)}")
                    val (layers, c) = Inv.consumeCost(i0.layers, q, i0.cost)
                    cost = c
                    items = items.map { x -> if (x.id == base) x.copy(qtyMilli = if (d.allowSellBelowStock) x.qtyMilli - q else (x.qtyMilli - q).coerceAtLeast(0), layers = layers) else x }
                }
                SaleLine(base, pl.line.item.name, pl.line.qtyMilli, pl.unit, pl.total, cost, pl.offerPct, q, box)
            }
            val custs = if (customerId.isBlank()) d.customers else d.customers.map { c ->
                if (c.id == customerId) c.copy(balance = c.balance + st.onCredit - (if (st.changeTo == ChangeTo.CUSTOMER_CREDIT) st.change else 0L)) else c
            }
            val inv = Invoice("i$now", d.nextNo, now, who, sh.id, sl, tx.total, tenders.map { PayPart(it.method.name, it.amount) },
                st.change, st.changeTo?.name ?: "CASH", customerId, st.onCredit, note, tax = tx.tax, taxInclusive = data.tax.enabled && data.tax.inclusive)
            made = inv
            if (st.changeTo == ChangeTo.HELD && st.change > 0) extra += LogEntry(now, who, "فاتورة ${inv.no}: فكة معلّقة ${Money.fmt(st.change)}")
            d.copy(items = items, invoices = d.invoices + inv, nextNo = d.nextNo + 1, customers = custs, log = d.log + extra)
        }
        return if (ok) made else null
    }

    /** إلغاء فاتورة من الوردية المفتوحة: الأصناف ترجع للرصيد والآجل يتعدّل. */
    fun voidInvoice(id: String, reason: String): Boolean {
        val inv = data.invoices.firstOrNull { it.id == id } ?: return false
        if (inv.voided) { error = "الفاتورة ملغية بالفعل"; return false }
        val sh = currentShift
        if (sh == null || inv.shiftId != sh.id) { error = "الإلغاء متاح لفواتير الوردية المفتوحة بس"; return false }
        val who = me.name
        return update { d ->
            val now = System.currentTimeMillis()
            val items = d.items.map { i ->
                val ls = inv.lines.filter { it.itemId == i.id }
                if (ls.isEmpty()) i else i.copy(qtyMilli = i.qtyMilli + ls.sumOf { it.baseMilli }, layers = i.layers + CostLayer(now, ls.sumOf { it.baseMilli }, ls.sumOf { it.cost }))
            }
            val custs = d.customers.map { c ->
                if (c.id == inv.customerId) c.copy(balance = c.balance - inv.onCredit + (if (inv.changeTo == "CUSTOMER_CREDIT") inv.change else 0L)) else c
            }
            d.copy(items = items, customers = custs, invoices = d.invoices.map { if (it.id == id) it.copy(voided = true, voidedBy = who, voidReason = reason) else it },
                log = d.log + LogEntry(now, who, "إلغاء فاتورة رقم ${inv.no} (${Money.fmt(inv.total)}): $reason"))
        }
    }

    // ---------- العملاء والآجل ----------
    fun addCustomer(name: String, phone: String, barcode: String, limit: Long): Customer? {
        if (name.isBlank()) { error = "اكتب اسم العميل"; return null }
        if (barcode.isNotBlank() && data.customers.any { it.barcode == barcode.trim() }) { error = "الباركود ده مع عميل تاني"; return null }
        val c = Customer("c${System.currentTimeMillis()}", name.trim(), phone.trim(), barcode.trim(), 0, limit)
        return if (update { it.copy(customers = it.customers + c) }) c else null
    }
    fun editCustomer(c: Customer): Boolean = update { d -> d.copy(customers = d.customers.map { if (it.id == c.id) c else it }) }
    fun deleteCustomer(id: String): Boolean {
        val c = data.customers.firstOrNull { it.id == id } ?: return false
        if (c.balance != 0L) { error = "العميل عليه رصيد ${Money.fmt(c.balance)}، سدّده الأول"; return false }
        return update { d -> d.copy(customers = d.customers.filter { it.id != id }) }
    }
    /** تحصيل من عميل (كامل أو جزئي، بأي طريقة). الكاش بيدخل الدرج. */
    fun collect(customerId: String, amount: Long, method: String): Boolean {
        val c = data.customers.firstOrNull { it.id == customerId } ?: return false
        if (amount <= 0) { error = "اكتب مبلغ صحيح"; return false }
        if (method == "CASH" && currentShift == null) { error = "افتح وردية الأول عشان التحصيل الكاش يدخل الدرج"; return false }
        val who = me.name; val sid = currentShift?.id ?: ""
        return update { d ->
            val now = System.currentTimeMillis()
            d.copy(customers = d.customers.map { if (it.id == customerId) it.copy(balance = it.balance - amount) else it },
                moves = d.moves + CashMove("m$now", now, sid, "collect", method, amount, who, customerId, c.name))
        }
    }

    // ---------- الموظفين ----------
    fun saveEmployee(e: Employee): Boolean {
        if (e.name.isBlank()) { error = "اكتب اسم الموظف"; return false }
        if (e.code.isNotBlank() && (data.employees.any { it.id != e.id && it.code == e.code } || e.code == data.ownerCode)) { error = "الكود ده مستخدم"; return false }
        return update { d -> d.copy(employees = if (d.employees.any { it.id == e.id }) d.employees.map { if (it.id == e.id) e else it } else d.employees + e) }
    }
    fun deleteEmployee(id: String): Boolean = update { d -> d.copy(employees = d.employees.filter { it.id != id }) }
    fun setOwnerCode(code: String): Boolean {
        if (code.isNotBlank() && data.employees.any { it.code == code }) { error = "الكود ده مستخدم"; return false }
        return update { it.copy(ownerCode = code.trim()) }
    }

    val restored = initial.restoredFromBackup
    var error by mutableStateOf<String?>(null); private set
    /** بيسجّل رسالة خطأ للمستخدم ويرجّع false (للاستخدام من دوال العمليات). */
    fun fail(msg: String): Boolean { error = msg; return false }

    fun update(f: (AppData) -> AppData): Boolean {
        val d = f(data)
        val r = store.save(d)
        return if (r.isSuccess) { data = d; error = null; true } else { error = "مقدرتش أحفظ التعديل، حاول تاني"; false }
    }
    fun chooseActivity(id: String) = update { it.copy(activityId = id, items = if (it.items.isEmpty() && id == "super") Inv.sample() else it.items) }
    fun finishSetup(f: Features, sellBelow: Boolean) = update { it.copy(setupDone = true, features = f, allowSellBelowStock = sellBelow) }
    fun setFeatures(f: Features) = update { it.copy(features = f) }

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
                    val r1 = if (r.place == "warehouse" && !d.features.warehouse) r.copy(place = "shop") else r
                    val r2 = if (r1.plu.isNotBlank() && items.any { it.plu == r1.plu }) r1.copy(plu = "") else r1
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
    // ---------- النسخ الاحتياطي ----------
    fun exportBackup(dir: java.io.File): java.io.File? {
        val f = java.io.File(dir, "odycash-backup-" + java.text.SimpleDateFormat("yyyyMMdd-HHmm").format(java.util.Date()) + ".json")
        return if (store.exportTo(f).isSuccess) f else { error = "فشل حفظ النسخة"; null }
    }
    fun autoBackups(): List<java.io.File> = store.autoBackups()
    fun backupText(): String? = store.mainText()
    /** استرجاع نسخة: بيستبدل كل البيانات الحالية. بيتأكد إن الملف سليم الأول. */
    fun restoreFrom(f: java.io.File): Boolean {
        val d = store.readExternal(f) ?: return fail("الملف ده مش نسخة سليمة")
        val who = me.name
        return update { d.copy(log = d.log + LogEntry(System.currentTimeMillis(), who, "استرجاع نسخة احتياطية (${f.name})")) }
    }

    /** سداد للمورد. لو fromDrawer بيطلع من الدرج (محتاج وردية مفتوحة). */
    fun paySupplier(id: String, amount: Long, fromDrawer: Boolean = false): Boolean {
        if (amount <= 0) { error = "اكتب مبلغ صحيح"; return false }
        if (fromDrawer && currentShift == null) { error = "افتح وردية الأول عشان تسدد من الدرج"; return false }
        val who = me.name; val sid = currentShift?.id ?: ""
        return update { d ->
            val name = d.suppliers.firstOrNull { it.id == id }?.name ?: ""
            val now = System.currentTimeMillis()
            d.copy(suppliers = d.suppliers.map { if (it.id == id) it.copy(owed = it.owed - amount) else it },
                moves = if (fromDrawer) d.moves + CashMove("m$now", now, sid, "supplier", "CASH", -amount, who, id, name) else d.moves,
                log = d.log + LogEntry(now, who, "سداد للمورد $name: ${Money.fmt(amount)}" + if (fromDrawer) " (من الدرج)" else ""))
        }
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
