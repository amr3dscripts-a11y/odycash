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

@Composable
fun PermissionsScreen(model: AppModel) {
    var editing by remember { mutableStateOf<Employee?>(null) }
    var adding by remember { mutableStateOf(false) }
    var ownerCode by remember { mutableStateOf(model.data.ownerCode) }
    if (adding || editing != null) EmployeeForm(model, editing) { adding = false; editing = null }
    ScreenBox("الموظفين والصلاحيات", actions = { Button({ adding = true }) { Text("+ موظف جديد") } }) {
        ErrorLine(model)
        CardBox {
            Text("كود المدير", fontWeight = FontWeight.Bold)
            Text("لو حطيت كود (للمدير أو لأي موظف) البرنامج هيطلب الكود كل ما يتفتح. من غير أكواد بيفتح مباشرة.", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(ownerCode, { ownerCode = it }, label = { Text("كود المدير") }, singleLine = true, modifier = Modifier.width(220.dp))
                Button({ model.setOwnerCode(ownerCode) }, enabled = ownerCode.trim() != model.data.ownerCode) { Text("حفظ") }
            }
        }
        CardBox(Modifier.weight(1f)) {
            if (model.data.employees.isEmpty()) Text("لسه مفيش موظفين. الكل بيشتغل بحساب المدير.")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(model.data.employees, key = { it.id }) { e ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(e.name + if (e.role == "manager") " (مدير مساعد)" else " (كاشير)", fontWeight = FontWeight.Bold)
                            Text(if (e.role == "manager") "كل الصلاحيات ماعدا الموظفين والإعدادات" else if (e.perms.isEmpty()) "بيع وعملاء بس" else Perms.all.filter { it.first in e.perms }.joinToString("، ") { it.second }, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(if (e.code.isBlank()) "من غير كود" else "كود ****", style = MaterialTheme.typography.bodySmall)
                        TextButton({ editing = e }) { Text("تعديل") }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun EmployeeForm(model: AppModel, e: Employee?, onClose: () -> Unit) {
    var name by remember { mutableStateOf(e?.name ?: "") }
    var code by remember { mutableStateOf(e?.code ?: "") }
    var role by remember { mutableStateOf(e?.role ?: "cashier") }
    var perms by remember { mutableStateOf(e?.perms ?: emptySet()) }
    AlertDialog(onClose, title = { Text(if (e == null) "موظف جديد" else "تعديل الموظف") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("الاسم") }, singleLine = true)
            OutlinedTextField(code, { code = it }, label = { Text("كود الدخول") }, singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(role == "cashier", { role = "cashier" }, { Text("كاشير") }); FilterChip(role == "manager", { role = "manager" }, { Text("مدير مساعد") })
            }
            if (role == "cashier") {
                Text("صلاحيات إضافية للكاشير:", fontWeight = FontWeight.SemiBold)
                Perms.all.forEach { (k, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(k in perms, { on -> perms = if (on) perms + k else perms - k }); Text(label)
                    }
                }
            }
            ErrorLine(model)
        }
    }, confirmButton = {
        Button({ if (model.saveEmployee(Employee(e?.id ?: "e${System.currentTimeMillis()}", name.trim(), code.trim(), role, if (role == "cashier") perms else emptySet()))) onClose() }, enabled = name.isNotBlank()) { Text("حفظ") }
    }, dismissButton = {
        Row {
            if (e != null) TextButton({ model.deleteEmployee(e.id); onClose() }) { Text("حذف", color = MaterialTheme.colorScheme.error) }
            TextButton(onClose) { Text("إلغاء") }
        }
    })
}
