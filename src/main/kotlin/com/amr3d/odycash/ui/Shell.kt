package com.amr3d.odycash.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amr3d.odycash.model.*
import com.amr3d.odycash.ui.screens.Placeholder
import com.amr3d.odycash.ui.screens.SaleSuper

/** الهيكل: شريط جانبي (على اليمين لأن الاتجاه RTL) + شريط علوي + تبويبات الصفحات + المحتوى. */
@Composable
fun Shell(activity: BusinessType, dark: Boolean, onToggleTheme: () -> Unit, onChangeActivity: () -> Unit) {
    val screens = remember(activity.id) { Screens.forActivity(activity.id) }
    var groupId by remember { mutableStateOf("sale") }
    var screenId by remember(activity.id) { mutableStateOf(screens.first { it.group == "sale" }.id) }
    val groupScreens = screens.filter { it.group == groupId }
    val current = screens.firstOrNull { it.id == screenId && it.group == groupId } ?: groupScreens.first()

    Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Rail(groupId) { g ->
            groupId = g
            screenId = screens.first { it.group == g }.id
        }
        Column(Modifier.weight(1f)) {
            TopBar(activity, dark, onToggleTheme, onChangeActivity)
            if (groupScreens.size > 1) Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                groupScreens.forEach { s -> FilterChip(selected = s.id == current.id, onClick = { screenId = s.id }, label = { Text(s.title) }) }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if ("${activity.id}:${current.id}" in Screens.built) SaleSuper(activity) else Placeholder(current)
            }
        }
    }
}

@Composable
private fun Rail(selected: String, onPick: (String) -> Unit) {
    Column(Modifier.width(92.dp).fillMaxHeight().background(MaterialTheme.colorScheme.surface).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Image(painterResource("brand/ody_mark.png"), null, Modifier.size(48.dp))
        Spacer(Modifier.height(8.dp))
        (Screens.groups).forEach { RailItem(it, it.id == selected, onPick) }
        Spacer(Modifier.weight(1f))
        RailItem(Screens.settingsGroup, selected == "settings", onPick)
    }
}

@Composable
private fun RailItem(g: NavGroup, on: Boolean, onPick: (String) -> Unit) {
    val bg = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val fg = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.width(76.dp).background(bg, RoundedCornerShape(18.dp)).clickable { onPick(g.id) }.padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(g.icon, fontSize = 22.sp, color = fg)
        Text(g.title, fontSize = 13.sp, color = fg, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun TopBar(activity: BusinessType, dark: Boolean, onToggleTheme: () -> Unit, onChangeActivity: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Text("محل التجربة", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(activity.nameAr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Pill("وردية مفتوحة"); Pill("أحمد (كاشير)")
        OutlinedButton(onClick = onToggleTheme) { Text(if (dark) "فاتح" else "غامق") }
        OutlinedButton(onClick = onChangeActivity) { Text("تغيير النشاط") }
    }
}

@Composable
fun Pill(t: String) = Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) { Text(t, Modifier.padding(horizontal = 12.dp, vertical = 6.dp), fontSize = 14.sp) }
