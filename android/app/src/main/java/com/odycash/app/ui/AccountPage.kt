package com.odycash.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odycash.app.AppState
import com.odycash.app.R
import com.odycash.app.core.Calc
import kotlinx.coroutines.launch

/** زرار أيقونة صغير في الهيدر (مزامنة/مظهر): ٤٤ زي صورة الحساب، ومابيزوّدش ارتفاع الشريط. */
@Composable
internal fun HeaderIconButton(icon: String, desc: String, busy: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(SurfaceAlt).border(1.dp, CardBorder, CircleShape)
            .clickable(enabled = !busy, onClick = onClick)
            .semantics { contentDescription = desc },
        contentAlignment = Alignment.Center,
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else LIcon(icon, 22.dp)
    }
}

/**
 * زرار الحساب في أعلى الشريط: دايرة فيها صورة حساب جوجل المربوط، وبيفتح صفحة الحساب.
 * لو الحساب مش مربوط أو الصورة ما وصلتش، بيعرض أيقونة المستخدم — مش دايرة فاضية.
 */
@Composable
internal fun AccountChip(
    photo: androidx.compose.ui.graphics.ImageBitmap?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier.size(44.dp).clip(CircleShape).background(SurfaceAlt).border(1.dp, CardBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (photo != null) {
            androidx.compose.foundation.Image(
                bitmap = photo,
                contentDescription = "الحساب",
                modifier = Modifier.fillMaxSize().clip(CircleShape),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            )
        } else {
            LIcon("user", 22.dp)
        }
    }
}

/** صفحة حساب الربط: الحالة، الإيميل، آخر مزامنة، المزامنة، وتسجيل الخروج في الآخر بس. */
@Composable
internal fun AccountPage(state: AppState, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var confirmOut by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)
    if (confirmOut) {
        AlertDialog(
            onDismissRequest = { confirmOut = false },
            title = { Text("تسجيل الخروج؟") },
            text = {
                Text(
                    "هيتشال ربط حساب جوجل من الموبايل. بيانات محلك على درايف مش هتتأثر." +
                        "\nهتحتاج تربط الحساب تاني عشان تشوف بياناتك على الموبايل.",
                    fontSize = 16.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmOut = false; state.closeAccount(); scope.launch { state.disconnectCasherk() } }) {
                    Text("تسجيل الخروج", color = DangerRed, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { confirmOut = false }) { Text("إلغاء", fontSize = 17.sp) } },
        )
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (state.demo) {
            // نسخة المعاينة: مفيش ربط بحساب، ومفيش أي طلب صلاحيات — بس توضيح.
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(WarnAmber.copy(alpha = 0.14f))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MIcon(R.drawable.ms_info, 20.dp, WarnAmber)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("نسخة معاينة ببيانات تجريبية", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = WarnAmber)
                    Text(
                        "الشاشة دي في التطبيق الحقيقي بتربط حساب جوجل عشان تنزّل بيانات المحل. في نسخة المعاينة الربط متوقف، ومفيش أي قراءة أو كتابة على درايف.",
                        fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("رجوع", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.weight(1f))
            Text("الحساب", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        }

        Column(
            Modifier.fillMaxWidth().clip(shape).background(CardBg).border(1.dp, CardBorder, shape).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(if (state.casherkConnected) OkGreen else MaterialTheme.colorScheme.onSurfaceVariant))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (state.casherkConnected) "مربوط بحساب جوجل" else "مش مربوط",
                    fontSize = 17.sp, fontWeight = FontWeight.ExtraBold,
                    color = if (state.casherkConnected) OkGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text("الحساب", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                if (state.casherkEmail.isBlank()) {
                    if (state.casherkConnected) "بيتقري من جوجل… اضغط «زامن دلوقتي» لو فضل فاضي" else "مفيش حساب مربوط"
                } else state.casherkEmail,
                fontSize = 17.sp, fontWeight = FontWeight.Bold,
            )
            Text("آخر مزامنة على الموبايل", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                state.casherkLastSyncMs?.let { Calc.formatDateTime(it) } ?: "لسه ما حصلتش",
                fontSize = 17.sp, fontWeight = FontWeight.Bold,
            )
            if (state.casherkFromCache) {
                val at = state.casherkLastSyncMs?.let { Calc.formatClock(it) }
                Text(
                    if (at != null) "بتشوف بيانات محفوظة من آخر تحديث الساعة $at — بيحدّث نفسه دلوقتي في الخلفية."
                    else "بتشوف بيانات محفوظة من آخر تحديث — بيحدّث نفسه دلوقتي في الخلفية.",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            state.casherkError?.let {
                Text(it, fontSize = 14.sp, color = MaterialTheme.colorScheme.error)
            }
        }

        if (state.casherkConnected) {
            BigTextButton(
                if (state.casherkSyncing) "بيزامن…" else "زامن دلوقتي",
                onClick = {
                    scope.launch {
                        state.syncNowCasherk()
                        state.loadAccountInfo()
                        android.widget.Toast.makeText(
                            context,
                            if (state.casherkError == null) "تمت المزامنة الكاملة من درايف" else "المزامنة ما تمتش — شوف الخطأ فوق",
                            android.widget.Toast.LENGTH_LONG,
                        ).show()
                    }
                },
                enabled = !state.casherkSyncing,
                filled = true,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            BigTextButton(
                if (state.casherkBusy) "بيربط…" else "اربط حساب جوجل",
                onClick = { scope.launch { state.connectCasherk(context) } },
                enabled = !state.casherkBusy,
                filled = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(6.dp))
        if (state.casherkConnected) {
            Box(
                Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(shape)
                    .border(1.dp, DangerRed.copy(alpha = 0.55f), shape)
                    .clickable { confirmOut = true },
                contentAlignment = Alignment.Center,
            ) {
                Text("تسجيل الخروج", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = DangerRed)
            }
        }
    }
}
