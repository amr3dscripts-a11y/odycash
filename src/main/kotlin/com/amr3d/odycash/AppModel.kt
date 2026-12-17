package com.amr3d.odycash

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.amr3d.odycash.core.Line
import com.amr3d.odycash.data.AppData
import com.amr3d.odycash.data.Loaded
import com.amr3d.odycash.data.Store
import com.amr3d.odycash.model.Inv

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
    /** البيع بينقّص الرصيد. */
    fun sell(lines: List<Line>) = update { d ->
        d.copy(items = d.items.map { i -> val q = lines.filter { it.item.id == i.id }.sumOf { it.qtyMilli }
            if (q == 0L) i else i.copy(qtyMilli = (i.qtyMilli - q).coerceAtLeast(0)) })
    }
}
