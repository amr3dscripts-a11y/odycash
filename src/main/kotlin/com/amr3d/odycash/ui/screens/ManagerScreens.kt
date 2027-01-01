package com.amr3d.odycash.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amr3d.odycash.AppModel
import com.amr3d.odycash.core.Ledger
import com.amr3d.odycash.core.Money
import com.amr3d.odycash.model.*

/** آخر اليوم: ملخص الوردية الحالية (أو آخر وردية) وحساب الدرج. */
@Composable
fun DayScreen(model: AppModel) {
    var closing by remember { mutableStateOf(false) }
    if (closing) CloseShiftDialog(model) { closing = false }
    val d = model.data
    val sh = model.currentShift ?: d.shifts.lastOrNull()
    val invs = if (sh == null) emptyList() else d.invoices.filter { it.shiftId == sh.id }
    val moves = if (sh == null) emptyList() else d.moves.filter { it.shiftId == sh.id }
    val live = invs.filter { !it.voided }
    ScreenBox("آخر اليوم", actions = { if (sh != null) OutlinedButton({ com.amr3d.odycash.print.Printing.printShift(model, sh) }) { Text("طباعة التقرير") }; if (model.currentShift != null) Button({ closing = true }) { Text("قفل الوردية") } }) {
        if (sh == null) { Text("مفيش ورديات لسه."); return@ScreenBox }
        Text((if (sh.closedAt == 0L) "الوردية المفتوحة" else "آخر وردية مقفولة") + ": ${sh.employee} من ${fmtTime(sh.openedAt)}" + if (sh.closedAt > 0) " لحد ${fmtTime(sh.closedAt)}" else "", fontWeight = FontWeight.Bold)
        CardBox {
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                Stat("عدد الفواتير", live.size.toString()); Stat("إجمالي المبيعات", Money.fmt(Ledger.sales(live)))
                if (live.any { it.tax > 0 }) Stat("منها ضريبة", Money.fmt(Ledger.tax(live)))
                if (model.can("reports")) Stat("الربح", Money.fmt(Ledger.profit(live)))
                Stat("فواتير ملغية", (invs.size - live.size).toString())
            }
            Text("حسب طريقة الدفع:", fontWeight = FontWeight.SemiBold)
            val bm = Ledger.methodTotals(invs)
            if (bm.isEmpty()) Text("لا يوجد")
            bm.forEach { (m, v) -> Text("${methodLabels[m] ?: m}: ${Money.fmt(v)}") }
        }
        CardBox {
            Text("حركة الدرج", fontWeight = FontWeight.SemiBold)
            Text("رصيد الافتتاح: ${Money.fmt(sh.openingCash)}")
            Text("كاش المبيعات: ${Money.fmt(live.sumOf { Ledger.cashIn(it) })}")
            Text("تحصيلات الآجل (كاش): ${Money.fmt(moves.filter { it.kind == "collect" && it.method == "CASH" }.sumOf { it.amount })}")
            Text("مصروفات من الدرج: ${Money.fmt(-moves.filter { it.kind == "expense" && it.method == "CASH" }.sumOf { it.amount })}")
            Text("سداد موردين من الدرج: ${Money.fmt(-moves.filter { it.kind == "supplier" }.sumOf { it.amount })}")
            Text("إدخال/سحب يدوي: ${Money.fmt(moves.filter { it.kind == "in" || it.kind == "out" }.sumOf { it.amount })}")
            HorizontalDivider()
            val exp = if (sh.closedAt == 0L) Ledger.expectedCash(sh, d.invoices, d.moves) else sh.expectedCash
            Text("المتوقع في الدرج: ${Money.fmt(exp)}", fontWeight = FontWeight.Bold)
            if (sh.closedAt > 0) Text("اللي اتعدّ: ${Money.fmt(sh.countedCash)}  (" + (sh.countedCash - exp).let { if (it == 0L) "مظبوط" else if (it > 0) "زيادة ${Money.fmt(it)}" else "عجز ${Money.fmt(-it)}" } + ")", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun SummaryScreen(model: AppModel) {
    val d = model.data
    val start = Ledger.startOfDay(System.currentTimeMillis())
    val today = d.invoices.filter { it.at >= start }
    val live = today.filter { !it.voided }
    // نفس تعريف البادج في شاشة المخزون بالظبط (isOut / isLow في Inventory.kt)
    val out = d.items.count { it.isOut }
    val low = d.items.count { it.isLow }
    val stockCost = d.items.sumOf { (it.qtyMilli + it.warehouseMilli) * it.cost / 1000 }
    ScreenBox("ملخص المدير") {
        ErrorLine(model)
        CardBox {
            Text("النهاردة", fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                Stat("المبيعات", Money.fmt(Ledger.sales(live))); Stat("عدد الفواتير", live.size.toString())
                Stat("الربح", Money.fmt(Ledger.profit(live)))
                Stat("المصروفات", Money.fmt(-d.moves.filter { it.kind == "expense" && it.at >= start }.sumOf { it.amount }))
            }
        }
        CardBox {
            Text("الفلوس", fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                Stat("الدرج دلوقتي", if (model.currentShift != null) Money.fmt(model.drawerCash()) else "مفيش وردية")
                Stat("آجل على العملاء", Money.fmt(d.customers.filter { it.balance > 0 }.sumOf { it.balance }))
                Stat("مستحق للموردين", Money.fmt(d.suppliers.sumOf { it.owed }), warn = d.suppliers.any { it.owed > 0 })
            }
        }
        CardBox {
            Text("المخزون والمتابعة", fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                Stat("قيمة البضاعة (بالتكلفة)", Money.fmt(stockCost))
                Stat("خلص (في المحل)", out.toString(), warn = out > 0)
                Stat("قرب يخلص (في المحل)", low.toString(), warn = low > 0)
                Stat("أصناف من الموبايل مستنية", d.inbox.size.toString(), warn = d.inbox.isNotEmpty()); Stat("فواتير معلّقة", d.held.size.toString())
            }
        }
    }
}

@Composable
fun ExceptionsScreen(model: AppModel) {
    val list = model.data.log.reversed().take(300)
    ScreenBox("الاستثناءات") {
        Text("كل حاجة غير عادية بتتسجّل هنا: فروق الدرج، إلغاء الفواتير، البيع بدون رصيد، الفكة المعلّقة…", style = MaterialTheme.typography.bodySmall)
        CardBox(Modifier.weight(1f)) {
            if (list.isEmpty()) Text("مفيش استثناءات")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(list) { e -> Text("${fmtTime(e.at)} · ${e.who}"); Text(e.text, fontWeight = FontWeight.SemiBold); HorizontalDivider() }
            }
        }
    }
}
