package com.amr3d.odycash.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amr3d.odycash.AppModel
import com.amr3d.odycash.model.BusinessType
import com.amr3d.odycash.model.Features

/** إعداد سريع أول مرة بعد اختيار النشاط: أسئلة أيوه/لأ، وكل ميزة بتتقفل افتراضيًا وتتفتح بعدين من الإعدادات. */
@Composable
fun SetupWizard(model: AppModel, activity: BusinessType) {
    val qs = listOf(
        "عندك مخزن منفصل عن المحل؟" to "لو أيوه: هيظهر رصيد المخزن والنقل بينه وبين المحل، وفي الاستلام تختار الصنف رايح فين.",
        "بتبيع صنف قبل ما تدخّل رصيده في البرنامج؟" to "لو أيوه: هيسمحلك تبيع حتى لو الرصيد صفر، والعجز يظهر في المخزون.",
        "بتبيع بالآجل لعملاء معروفين؟" to "لو أيوه: هتظهر شاشة العملاء والآجل.",
    )
    var i by remember { mutableStateOf(0) }
    val ans = remember { mutableStateListOf(false, false, false) }
    Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        Text("إعداد سريع لمحلك (${activity.nameAr})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (i < qs.size) {
            Text("سؤال ${i + 1} من ${qs.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(qs[i].first, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text(qs[i].second, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Button({ ans[i] = true; i++ }, Modifier.size(180.dp, 64.dp)) { Text("أيوه", fontSize = 22.sp) }
                OutlinedButton({ ans[i] = false; i++ }, Modifier.size(180.dp, 64.dp)) { Text("لأ", fontSize = 22.sp) }
            }
            if (i > 0) TextButton({ i-- }) { Text("رجوع") }
        } else {
            Text("تمام، ده اللي اخترته:", fontSize = 22.sp)
            qs.forEachIndexed { k, q -> Text((if (ans[k]) "✓ " else "✗ ") + q.first) }
            Button({ model.finishSetup(Features(warehouse = ans[0], credit = ans[2]), ans[1]) }, Modifier.height(56.dp)) { Text("ابدأ الشغل", fontSize = 20.sp) }
            TextButton({ i = 0 }) { Text("غيّر إجاباتي") }
            Text("تقدر تغيّر أي إجابة بعدين من الإعدادات.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
