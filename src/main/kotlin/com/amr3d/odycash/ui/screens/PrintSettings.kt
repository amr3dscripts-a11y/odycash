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

import com.amr3d.odycash.*
import com.amr3d.odycash.print.Printing
import com.amr3d.odycash.core.Tax

@Composable
fun ShopAndPrinterCards(model: AppModel) {
    val d = model.data
    var shop by remember { mutableStateOf(d.shopName) }
    CardBox {
        Text("بيانات المحل والميزان", fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(shop, { shop = it }, label = { Text("اسم المحل (بيظهر على الفاتورة)") }, singleLine = true, modifier = Modifier.weight(1f))
            Button({ model.setShopName(shop) }, enabled = shop.trim() != d.shopName) { Text("حفظ") }
        }
        Text("باركود الميزان: الرقم اللي بعد كود الصنف يبقى:", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(d.scaleMode == "weight", { model.setScaleMode("weight") }, { Text("الوزن بالجرام") })
            FilterChip(d.scaleMode == "price", { model.setScaleMode("price") }, { Text("السعر بالقروش") })
        }
    }
    var taxPct by remember { mutableStateOf(Tax.pctText(d.tax.bp)) }
    CardBox {
        Text("الضريبة", fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) { Switch(d.tax.enabled, { model.setTax(d.tax.copy(enabled = it)) }); Text("  تفعيل الضريبة على الفواتير") }
        if (d.tax.enabled) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(taxPct, { taxPct = it }, label = { Text("النسبة ٪") }, singleLine = true, modifier = Modifier.width(140.dp))
                Button({ Tax.parseBp(taxPct)?.let { model.setTax(d.tax.copy(bp = it)) } }, enabled = Tax.parseBp(taxPct)?.let { it != d.tax.bp } == true) { Text("حفظ النسبة") }
            }
            if (Tax.parseBp(taxPct) == null) Text("اكتب نسبة صحيحة (مثلًا 14)", color = MaterialTheme.colorScheme.error)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(!d.tax.inclusive, { model.setTax(d.tax.copy(inclusive = false)) }, { Text("بتتضاف فوق السعر") })
                FilterChip(d.tax.inclusive, { model.setTax(d.tax.copy(inclusive = true)) }, { Text("مضمّنة في السعر") })
            }
            Text(if (d.tax.inclusive) "الأسعار اللي في الأصناف شاملة الضريبة. الفاتورة بتوضّح حصة الضريبة بس." else "الضريبة بتتحسب على مجموع الفاتورة وتتضاف عليه. التغيير بيسري على الفواتير الجديدة بس.", style = MaterialTheme.typography.bodySmall)
        }
    }
    val p = d.printer
    var ip by remember { mutableStateOf(p.ip) }
    var port by remember { mutableStateOf(p.port.toString()) }
    var header by remember { mutableStateOf(p.header) }
    var footer by remember { mutableStateOf(p.footer) }
    CardBox {
        Text("الطابعة (شبكة IP)", fontWeight = FontWeight.Bold)
        Text("ESC/POS على بورت 9100. اكتب عنوان IP بتاع الطابعة (أو تطبيق الموبايل اللي بيستقبل الطباعة للتجربة).", style = MaterialTheme.typography.bodySmall)
        Row(verticalAlignment = Alignment.CenterVertically) { Switch(p.enabled, { model.setPrinter(p.copy(enabled = it)) }); Text("  تفعيل الطباعة") }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(ip, { ip = it }, label = { Text("عنوان IP") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(port, { port = it }, label = { Text("البورت") }, singleLine = true, modifier = Modifier.width(110.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("عرض الورق:"); FilterChip(p.widthDots == 384, { model.setPrinter(p.copy(widthDots = 384)) }, { Text("58 مم") }); FilterChip(p.widthDots == 576, { model.setPrinter(p.copy(widthDots = 576)) }, { Text("80 مم") })
            Text("  الشكل:"); FilterChip(p.mode == "raster", { model.setPrinter(p.copy(mode = "raster")) }, { Text("صورة (عربي سليم)") }); FilterChip(p.mode == "text", { model.setPrinter(p.copy(mode = "text")) }, { Text("نص") })
        }
        Row(verticalAlignment = Alignment.CenterVertically) { Switch(p.autoPrint, { model.setPrinter(p.copy(autoPrint = it)) }); Text("  اطبع تلقائي بعد كل فاتورة"); Spacer(Modifier.width(16.dp)); Switch(p.openDrawer, { model.setPrinter(p.copy(openDrawer = it)) }); Text("  افتح درج الكاش") }
        OutlinedTextField(header, { header = it }, label = { Text("سطور أعلى الفاتورة (عنوان، تليفون)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(footer, { footer = it }, label = { Text("سطر أسفل الفاتورة") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button({ model.setPrinter(p.copy(ip = ip.trim(), port = port.trim().toIntOrNull() ?: 9100, header = header, footer = footer)) }) { Text("حفظ إعدادات الطابعة") }
            OutlinedButton({ model.setPrinter(p.copy(ip = ip.trim(), port = port.trim().toIntOrNull() ?: 9100, header = header, footer = footer)); Printing.testPage(model) }) { Text("طباعة تجربة") }
            if (Printing.status.isNotBlank()) Text(Printing.status, fontWeight = FontWeight.Bold)
        }
    }
}
