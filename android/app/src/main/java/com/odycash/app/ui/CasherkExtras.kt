package com.odycash.app.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.odycash.app.AppState
import com.odycash.app.core.CCustomer
import com.odycash.app.core.CasherkSummary
import com.odycash.app.core.fmtEgp
import kotlinx.coroutines.launch

/**
 * طلب صنف جديد بأسهل طريقة: اسم + باركود وزرار إرسال.
 * كاشيرك على الكمبيوتر بيكمّل السعر والعبوة والباقي ويوافق عليه.
 */
@Composable
fun NewItemSection(state: AppState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var show by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    var scanning by remember { mutableStateOf(false) }

    if (scanning) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { scanning = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) {
            androidx.compose.material3.Surface(Modifier.fillMaxSize()) { ScanRegisterScreen(state) { scanning = false } }
        }
    }

    var showList by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BigTextButton("مسح وتسجيل", onClick = { scanning = true }, modifier = Modifier.weight(1f))
            BigTextButton("+ يدوي", onClick = { show = true }, filled = false, modifier = Modifier.weight(1f))
            if (state.newItems.isNotEmpty()) {
                val waiting = state.newItems.count { it.status == "submitted" }
                BigTextButton("طلباتي (${state.newItems.size})" + if (waiting > 0) " · $waiting" else "", onClick = { showList = true }, filled = false, modifier = Modifier.weight(1f))
            }
        }
        msg?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
    }

    if (showList) {
        AlertDialog(
            onDismissRequest = { showList = false },
            title = { Text("الأصناف اللي سجلتها", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold) },
            text = {
                androidx.compose.foundation.lazy.LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.newItems) { r ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(r.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                if (r.barcode.isNotBlank()) Text(r.barcode, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Pill(r.statusLabel, when (r.status) { "submitted" -> WarnAmber; "added" -> OkGreen; else -> TextMuted })
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showList = false }) { Text("تمام", fontSize = 17.sp, fontWeight = FontWeight.Bold) } },
        )
    }

    if (show) {
        AlertDialog(
            onDismissRequest = { if (!busy) show = false },
            title = { Text("طلب صنف جديد", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("اكتب الاسم والباركود بس. Odycash على الكمبيوتر هيكمّل السعر والباقي ويوافق عليه.", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = name, onValueChange = { name = it }, singleLine = true,
                        label = { Text("اسم الصنف") }, modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = barcode, onValueChange = { barcode = it }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        label = { Text("الباركود") }, modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isBlank()) {
                        Toast.makeText(context, "اكتب اسم الصنف الأول", Toast.LENGTH_LONG).show()
                        return@TextButton
                    }
                    scope.launch {
                        busy = true
                        val err = state.submitNewItem(name, barcode)
                        busy = false
                        if (err != null) msg = err else {
                            msg = null
                            show = false
                            name = ""
                            barcode = ""
                            Toast.makeText(context, "اتبعت لـ Odycash. هيظهر في الأصناف بعد ما يتكمّل على الكمبيوتر.", Toast.LENGTH_LONG).show()
                        }
                    }
                }) { Text(if (busy) "بيبعت…" else "إرسال", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { if (!busy) show = false }) { Text("إلغاء", fontSize = 17.sp) } },
        )
    }
}

/** صفحة «حول بتاعنا» في وضع كاشيرك: اسم المحل، وصف بسيط، ورقم النسخة. */
@Composable
fun CasherkAbout(state: AppState, sum: CasherkSummary?, onReplayTour: () -> Unit = {}, onBack: () -> Unit) {
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BigTextButton("رجوع", onClick = onBack, filled = false)
        }
        CCard {
            Text(sum?.shopName?.ifBlank { null } ?: "المحل", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = BrandOrange)
            Text("اودي كاش - نسخة الموبايل", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text("الإصدار $version", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        CCard {
            Text("الصفحة دي بتعمل إيه؟", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(
                "هنا بتشوف كل بيانات محلك من برنامج Odycash على الكمبيوتر:\n• نظرة عامة: مبيعات النهارده والشهر والربح والنواقص.\n• المخزون: كمية وسعر كل صنف، وطلب صنف جديد لو ناقص.\n• الورديات والمصروفات والتوصيل والفواتير.\n• العملاء: رصيد كل عميل وإرسال الباركود بتاعه على واتساب.\n• التوريد: تعمل طلب توريد وتبعته للمورد على واتساب.\n• الجرد: تعدّ المحل من الموبايل وتبعت الجرد للكمبيوتر.\nكل حاجة بتتزامن لوحدها من جوجل درايف طالما Odycash شغال على الكمبيوتر.",
                fontSize = 15.sp,
            )
        }
        var bgCheck by remember { mutableStateOf(com.odycash.app.data.CasherkCheckWorker.isEnabled(context)) }
        CCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("فحص كل ساعة في الخلفية", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "التطبيق يفحص كل ساعة وهو مقفول: يبعت إشعار لو في جديد ويحدّث بيانات الموبايل عشان يفتح فورًا. الفحص واحد في الساعة — نت وبطارية بسيطة جدًا.",
                        fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(10.dp))
                androidx.compose.material3.Switch(
                    checked = bgCheck,
                    onCheckedChange = {
                        bgCheck = it
                        com.odycash.app.data.CasherkCheckWorker.setEnabled(context, it)
                    },
                )
            }
        }
        CCard {
            Text("الإشعارات والبالونات", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(
                "في فقاعة واحدة بس على الشاشة طول ما فيه حاجة محتاجة مراجعتك (نواقص أو جرد أو طلبات توريد)، " +
                    "وبتطلع بصوت واهتزاز. دوس عليها تفتح على طول شاشة «محتاج مراجعة» — مش الرئيسية.\n" +
                    "لما تخلص المراجعة الفقاعة بتختفي لوحدها.\n" +
                    "لو الفقاعة مش ظاهرة: الإعدادات ← الإشعارات ← اودي كاش ← اسمح بالبالونات (Bubbles).",
                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (com.odycash.app.data.AlertChecker.notificationsBlocked(context)) {
                Text(
                    "الإشعارات مقفولة للتطبيق دلوقتي — الفقاعة مش هتظهر غير لما تسمح بالإشعارات.",
                    fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error,
                )
            }
            BigTextButton(
                "جرّب الإشعار والفقاعة دلوقتي",
                onClick = {
                    com.odycash.app.data.AlertChecker.postTest(
                        context,
                        com.odycash.app.data.AlertChecker.Review(
                            lowCount = sum?.lowStock?.size ?: 0,
                            stocktakeCount = state.stocktakes.count { it.status == "submitted" },
                            poOpenCount = state.purchaseOrders.count { it.status != "received" },
                            lowNames = sum?.lowStock?.map { it.name } ?: emptyList(),
                        ),
                    )
                    android.widget.Toast.makeText(context, "اتبعت إشعار تجربة — بص على الفقاعة", android.widget.Toast.LENGTH_SHORT).show()
                },
                filled = true,
                modifier = Modifier.fillMaxWidth(),
            )
            BigTextButton(
                "افتح إعدادات إشعارات التطبيق",
                onClick = { openNotificationSettings(context) },
                filled = false,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        LockSettingsCard()
        UpdateCheckCard(state.updater)
        CCard {
            Text("اتعمل بمساعدة Instinct", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        BigTextButton("إعادة الجولة التعريفية", onClick = onReplayTour, filled = false, modifier = Modifier.fillMaxWidth())
    }
}

/** خط متقطع زي فواصل الإيصال المطبوع. */private fun payLabelOf(method: String): String = when (method) {
    "cash" -> "كاش"
    "visa", "card" -> "فيزا"
    "vodafone" -> "فودافون كاش"
    "instapay" -> "إنستاباي"
    "credit" -> "آجل"
    else -> method
}

/** خط متقطع زي فواصل الإيصال المطبوع. */
@Composable
private fun DashedLine(color: Color = Color(0xFF999999)) {
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().heightIn(min = 2.dp).padding(vertical = 6.dp)) {
        drawLine(
            color = color, start = androidx.compose.ui.geometry.Offset(0f, 0f), end = androidx.compose.ui.geometry.Offset(size.width, 0f),
            strokeWidth = 2f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f),
        )
    }
}

/**
 * فاتورة بشكل الإيصال المطبوع من كاشيرك (نفس الترتيب والأقسام)، مضغوطة للموبايل:
 * ترويسة المحل، بيانات الفاتورة، جدول الأصناف، الإجماليات، التذييل. قراءة بس.
 */
@Composable
fun InvoiceReceipt(state: AppState, sum: CasherkSummary?, inv: com.odycash.app.core.CInvoice, onBack: () -> Unit) {
    val paper = Color(0xFFFFFFFF)
    val ink = Color(0xFF16181D)
    val muted = Color(0xFF5A5F6A)
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BigTextButton("رجوع", onClick = onBack, filled = false)
        }
        Column(
            Modifier.fillMaxWidth().clip(shape).background(paper).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            // الترويسة
            Text(
                sum?.shopName?.ifBlank { null } ?: "المحل",
                fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = ink,
                modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Text(
                "Odycash", fontSize = 12.sp, color = muted,
                modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            DashedLine()
            // بيانات الفاتورة
            Row(Modifier.fillMaxWidth()) {
                Text(inv.date.substringAfter('T').take(5), fontSize = 13.sp, color = muted)
                Spacer(Modifier.weight(1f))
                Text("فاتورة رقم ${inv.invoiceNo}", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = ink)
            }
            Row(Modifier.fillMaxWidth()) {
                Spacer(Modifier.weight(1f))
                Text(inv.date.take(10), fontSize = 13.sp, color = muted)
            }
            if (inv.employee.isNotBlank()) {
                Row(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.weight(1f))
                    Text("البائع: ${inv.employee}", fontSize = 13.sp, color = ink)
                }
            }
            if (inv.parts.size > 1) {
                Row(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.weight(1f))
                    Text("طريقة الدفع: مقسّم", fontSize = 13.sp, color = ink)
                }
                for (p in inv.parts) {
                    Row(Modifier.fillMaxWidth()) {
                        Text(com.odycash.app.core.fmtEgp(p.amount), fontSize = 12.sp, color = muted)
                        Spacer(Modifier.weight(1f))
                        Text(payLabelOf(p.method), fontSize = 12.sp, color = ink)
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.weight(1f))
                    Text("طريقة الدفع: " + payLabelOf(inv.payment), fontSize = 13.sp, color = ink)
                }
            }
            if (inv.customer.isNotBlank()) {
                Row(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.weight(1f))
                    Text("العميل: ${inv.customer}", fontSize = 13.sp, color = ink)
                }
            }
            DashedLine()
            // الأصناف
            Row(Modifier.fillMaxWidth()) {
                Text("الإجمالي", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ink)
                Spacer(Modifier.weight(1f))
                Text("الصنف", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ink)
            }
            HorizontalDivider(color = Color(0xFFCCCCCC))
            for (l in inv.lines) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(com.odycash.app.core.fmtEgp(l.qty * l.price), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = ink)
                    Text(l.qtyText, fontSize = 12.sp, color = muted, modifier = Modifier.padding(horizontal = 8.dp))
                    Spacer(Modifier.weight(1f))
                    Text(l.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = ink)
                }
                Row(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.weight(1f))
                    Text("${l.priceWord} ${com.odycash.app.core.fmtEgp(l.price)} ج.م", fontSize = 11.sp, color = muted)
                }
            }
            DashedLine()
            // الإجماليات (نفس ترتيب المطبوع)
            @Composable
            fun TotRow(label: String, value: String, big: Boolean = false) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(value, fontSize = if (big) 17.sp else 13.sp, fontWeight = if (big) FontWeight.ExtraBold else FontWeight.Normal, color = ink)
                    Spacer(Modifier.weight(1f))
                    Text(label, fontSize = if (big) 16.sp else 13.sp, fontWeight = if (big) FontWeight.ExtraBold else FontWeight.Normal, color = ink)
                }
            }
            if (inv.discount > 0.004) {
                TotRow("الإجمالي", com.odycash.app.core.fmtEgp(inv.total + inv.discount))
                TotRow(inv.offerName.ifBlank { "خصم" }, "-" + com.odycash.app.core.fmtEgp(inv.discount))
                TotRow("المطلوب", com.odycash.app.core.fmtEgp(inv.total), big = true)
            } else {
                TotRow("الإجمالي", com.odycash.app.core.fmtEgp(inv.total), big = true)
            }
            if (inv.delivery) {
                TotRow("توصيل", com.odycash.app.core.fmtEgp(inv.deliveryFee))
                TotRow("المطلوب من العميل", com.odycash.app.core.fmtEgp(inv.total + inv.deliveryFee))
                if (inv.deliveryName.isNotBlank()) TotRow("العميل: ${inv.deliveryName}", "")
                if (inv.deliveryPhone.isNotBlank()) TotRow("رقم العميل: ${inv.deliveryPhone}", "")
            }
            if (inv.commission > 0.004) {
                TotRow("عمولة التحويل", com.odycash.app.core.fmtEgp(inv.commission))
                TotRow("المبلغ المحوّل", com.odycash.app.core.fmtEgp(inv.total + inv.commission))
            }
            if (inv.parts.size <= 1 && inv.payment == "cash" && inv.paid > 0.004) {
                TotRow("المدفوع", com.odycash.app.core.fmtEgp(inv.paid))
                val change = inv.paid - (inv.total - inv.remaining) - inv.deliveryFee
                TotRow("الباقي", com.odycash.app.core.fmtEgp(if (change > 0) change else 0.0))
            }
            if (inv.remaining > 0.004) {
                TotRow("آجل على ${inv.customer}", com.odycash.app.core.fmtEgp(inv.remaining), big = true)
            } else if (inv.settled) {
                Row(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.weight(1f))
                    Text("الآجل اتسدّد ✔", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0E7A55))
                }
            }
            DashedLine()
            // التذييل
            Text(
                "شكرًا لزيارتكم", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = ink,
                modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Text(
                "الاستبدال أو الإرجاع خلال 14 يوم بفاتورة الشراء", fontSize = 11.sp, color = muted,
                modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

/** دايالوج تأكيد رقم واتساب قبل أي إرسال: الرقم ظاهر وقابل للتعديل، ومعاه اختيار من جهات الاتصال. */
@Composable
fun ConfirmWhatsAppNumberDialog(
    title: String,
    initialPhone: String,
    confirmLabel: String = "إرسال",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val context = LocalContext.current
    var phone by remember { mutableStateOf(initialPhone) }
    val pickContact = rememberContactNumberPicker { phone = it }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("راجع الرقم كويس — الإرسال بيتم على الرقم ده بالظبط:", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = phone, onValueChange = { phone = it }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    label = { Text("رقم الموبايل (واتساب)") }, placeholder = { Text("01xxxxxxxxx") },
                    modifier = Modifier.fillMaxWidth(),
                )
                BigTextButton("من جهات الاتصال", onClick = pickContact, filled = false, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (PoPdf.waDigits(phone).length < 10) {
                    Toast.makeText(context, "الرقم مش صحيح. اكتبه زي: 01012345678", Toast.LENGTH_LONG).show()
                } else {
                    onConfirm(phone.trim())
                }
            }) { Text(confirmLabel, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء", fontSize = 17.sp) } },
    )
}

/** إضافة مورد جديد من الموبايل: اسم + تليفون + ملاحظة، وكاشيرك على الكمبيوتر بيعتمده ويظهر في القايمة. */
@Composable
fun NewSupplierSection(state: AppState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var show by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BigTextButton("+ مورد جديد", onClick = { show = true }, filled = false, modifier = Modifier.fillMaxWidth())
        msg?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
        val recent = state.newSuppliers.take(3)
        if (recent.isNotEmpty()) {
            for (r in recent) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(r.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        if (r.phone.isNotBlank()) Text(r.phone, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Pill(r.statusLabel, when (r.status) { "added" -> OkGreen; "discarded" -> TextMuted; else -> WarnAmber })
                }
            }
        }
    }

    if (show) {
        AlertDialog(
            onDismissRequest = { if (!busy) show = false },
            title = { Text("مورد جديد", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("اكتب بيانات المورد. Odycash على الكمبيوتر هيعتمده ويظهر في قايمة الموردين.", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = name, onValueChange = { name = it }, singleLine = true,
                        label = { Text("اسم المورد") }, modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = phone, onValueChange = { phone = it }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        label = { Text("تليفون المورد (واتساب)") }, placeholder = { Text("01xxxxxxxxx") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = note, onValueChange = { note = it }, singleLine = true,
                        label = { Text("ملاحظة (اختياري)") }, modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isBlank()) {
                        Toast.makeText(context, "اكتب اسم المورد الأول", Toast.LENGTH_LONG).show()
                        return@TextButton
                    }
                    scope.launch {
                        busy = true
                        val err = state.submitNewSupplier(name, phone, note)
                        busy = false
                        if (err != null) msg = err else {
                            msg = null
                            show = false
                            name = ""
                            phone = ""
                            note = ""
                            Toast.makeText(context, "اتبعت لـ Odycash. هيظهر في الموردين بعد ما يتعتمد من الكمبيوتر.", Toast.LENGTH_LONG).show()
                        }
                    }
                }) { Text(if (busy) "بيبعت…" else "إرسال", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { if (!busy) show = false }) { Text("إلغاء", fontSize = 17.sp) } },
        )
    }
}

/** تبويب العملاء: الأسماء والأرصدة من ملخص كاشيرك، وإرسال باركود العميل على واتساب. */
@Composable
fun CustomersTab(state: AppState, sum: CasherkSummary?) {
    val customers = sum?.customers.orEmpty()
    var q by remember { mutableStateOf("") }
    var open by remember { mutableStateOf<CCustomer?>(null) }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = q, onValueChange = { q = it }, singleLine = true,
            placeholder = { Text("دور على عميل", fontSize = 16.sp) },
            modifier = Modifier.fillMaxWidth(),
        )
        if (customers.isEmpty()) {
            EmptyLine("مفيش عملاء متسجلين في Odycash لسه")
        } else {
            val shown = customers.filter { q.isBlank() || it.name.contains(q, ignoreCase = true) || it.phone.contains(q) }
            if (shown.isEmpty()) {
                EmptyLine("مفيش عميل يطابق")
            } else {
                androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(shown.size) { i ->
                        val c = shown[i]
                        CCard(Modifier.clickable { open = c }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(c.name.ifBlank { "عميل" }, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                    if (c.phone.isNotBlank()) Text(c.phone, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                when {
                                    c.debt > 0.005 -> Text("عليه ${fmtEgp(c.debt)} ج", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = DangerRed)
                                    c.credit > 0.005 -> Text("له ${fmtEgp(c.credit)} ج", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = OkGreen)
                                    else -> Text("متساوي", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    open?.let { c -> CustomerCard(c) { open = null } }
}

/** كارت العميل: الرصيد بالتفصيل وزرار إرسال الباركود (لو ليه باركود). */
@Composable
private fun CustomerCard(c: CCustomer, onClose: () -> Unit) {
    val context = LocalContext.current
    var askNumber by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(c.name.ifBlank { "عميل" }, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (c.phone.isNotBlank()) Text("الموبايل: ${c.phone}", fontSize = 16.sp)
                when {
                    c.debt > 0.005 -> Text("عليه للمحل: ${fmtEgp(c.debt)} ج", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = DangerRed)
                    c.credit > 0.005 -> Text("له عند المحل (رصيده): ${fmtEgp(c.credit)} ج", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = OkGreen)
                    else -> Text("مفيش مستحقات مفتوحة", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (c.barcode.isNotBlank()) Text("الباركود: ${c.barcode}", fontSize = 16.sp)
                else Text("مفيش باركود متسجل للعميل ده في Odycash لسه", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            if (c.barcode.isNotBlank()) {
                TextButton(onClick = { askNumber = true }) { Text("إرسال الباركود واتساب", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("قفل", fontSize = 17.sp) } },
    )
    if (askNumber) {
        ConfirmWhatsAppNumberDialog(
            title = "إرسال باركود ${c.name.ifBlank { "العميل" }}",
            initialPhone = c.phone,
            onDismiss = { askNumber = false },
        ) { chosen ->
            askNumber = false
            val ok = BarcodeImage.shareToWhatsApp(context, c.name, c.barcode, chosen)
            if (!ok) Toast.makeText(context, "تعذّر الإرسال — راجع الرقم وحاول تاني", Toast.LENGTH_LONG).show()
        }
    }
}

/** يفتح شاشة إشعارات التطبيق (فيها مفتاح البالونات). */
private fun openNotificationSettings(context: android.content.Context) {
    val tries = listOf(
        android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName),
        android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(android.net.Uri.parse("package:${context.packageName}")),
    )
    for (i in tries) {
        if (runCatching { context.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
    }
}
