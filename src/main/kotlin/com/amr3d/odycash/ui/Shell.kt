package com.amr3d.odycash.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amr3d.odycash.AppModel
import com.amr3d.odycash.google.GoogleSync
import com.amr3d.odycash.model.*
import com.amr3d.odycash.ui.screens.Placeholder
import com.amr3d.odycash.ui.screens.SaleSuper
import com.amr3d.odycash.ui.screens.StockScreen
import kotlinx.coroutines.launch

private fun iconFor(id: String): ImageVector = when (id) {
    "summary" -> Icons.Outlined.Dashboard; "sale" -> Icons.Outlined.ReceiptLong; "stock" -> Icons.Outlined.Inventory2
    "supply" -> Icons.Outlined.LocalShipping; "money" -> Icons.Outlined.Payments; "team" -> Icons.Outlined.Groups
    else -> Icons.Outlined.Settings
}

/** الهيكل: شريط جانبي (على اليمين لأن الاتجاه RTL) + شريط علوي + تبويبات الصفحات + المحتوى. */
@Composable
fun Shell(activity: BusinessType, model: AppModel, dark: Boolean, onToggleTheme: () -> Unit, onChangeActivity: () -> Unit) {
    val screens = remember(activity.id, model.data.features) { Screens.forActivity(activity.id, model.data.features) }
    var groupId by remember { mutableStateOf("sale") }
    var screenId by remember(activity.id) { mutableStateOf(screens.first { it.group == "sale" }.id) }
    val groupScreens = screens.filter { it.group == groupId }
    val current = screens.firstOrNull { it.id == screenId && it.group == groupId } ?: groupScreens.first()

    BoxWithConstraints(Modifier.fillMaxSize()) {
    val narrow = maxWidth < 800.dp
    Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Rail(groupId, dark, narrow) { g -> groupId = g; screenId = screens.first { it.group == g }.id }
        Column(Modifier.weight(1f)) {
            TopBar(activity, model, dark, narrow, onToggleTheme, onChangeActivity) { groupId = "settings"; screenId = "settings" }
            model.error?.let { Text(it, Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.error) }
            if (groupScreens.size > 1) Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                groupScreens.forEach { s -> FilterChip(selected = s.id == current.id, onClick = { screenId = s.id }, label = { Text(s.title) }) }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val need = when (current.id) {
                    "summary", "exceptions", "reports" -> "reports"
                    "price-raise", "offers" -> "price"
                    "receive", "purchases", "suppliers", "supplier-return", "supply-orders" -> "receive"
                    "stocktake", "dead", "transfer", "mobile-items", "waste", "production" -> "stock"
                    "returns" -> "refund"
                    "permissions", "settings", "backup" -> "admin"
                    else -> null
                }
                if (need != null && !model.can(need)) com.amr3d.odycash.ui.screens.NotAllowed()
                else if (Screens.isBuilt(activity.id, current.id)) when (current.id) {
                    "sale" -> SaleSuper(activity, model)
                    "stock" -> StockScreen(activity, model)
                    "settings" -> com.amr3d.odycash.ui.screens.SettingsScreen(model)
                    "receive" -> com.amr3d.odycash.ui.screens.ReceiveScreen(activity, model)
                    "suppliers" -> com.amr3d.odycash.ui.screens.SuppliersScreen(model)
                    "transfer" -> com.amr3d.odycash.ui.screens.TransferScreen(model)
                    "mobile-items" -> com.amr3d.odycash.ui.screens.MobileItemsScreen(model) { groupId = "settings"; screenId = "settings" }
                    "shifts" -> com.amr3d.odycash.ui.screens.ShiftsScreen(model)
                    "expenses" -> com.amr3d.odycash.ui.screens.ExpensesScreen(model)
                    "invoices" -> com.amr3d.odycash.ui.screens.InvoicesScreen(model)
                    "customers" -> com.amr3d.odycash.ui.screens.CustomersScreen(model)
                    "day" -> com.amr3d.odycash.ui.screens.DayScreen(model)
                    "summary" -> com.amr3d.odycash.ui.screens.SummaryScreen(model)
                    "exceptions" -> com.amr3d.odycash.ui.screens.ExceptionsScreen(model)
                    "permissions" -> com.amr3d.odycash.ui.screens.PermissionsScreen(model)
                    "reports" -> com.amr3d.odycash.ui.screens.ReportsScreen(model)
                    "backup" -> com.amr3d.odycash.ui.screens.BackupScreen(model)
                    "offers" -> com.amr3d.odycash.ui.screens.OffersScreen(model)
                    "price-raise" -> com.amr3d.odycash.ui.screens.PriceRaiseScreen(model)
                    "stocktake" -> com.amr3d.odycash.ui.screens.StocktakeScreen(model)
                    "dead" -> com.amr3d.odycash.ui.screens.DeadScreen(model)
                    "waste" -> com.amr3d.odycash.ui.screens.WasteScreen(model)
                    "production" -> com.amr3d.odycash.ui.screens.ProductionScreen(model)
                    "supplier-return" -> com.amr3d.odycash.ui.screens.SupplierReturnScreen(model)
                    "purchases" -> com.amr3d.odycash.ui.screens.PurchasesScreen(model)
                    "supply-orders" -> com.amr3d.odycash.ui.screens.SupplyOrdersScreen(model)
                    "returns" -> com.amr3d.odycash.ui.screens.ReturnsScreen(model)
                    "delivery" -> com.amr3d.odycash.ui.screens.DeliveryScreen(model)
                    else -> Placeholder(current)
                } else Placeholder(current)
            }
        }
    }
    }
}

@Composable
private fun Rail(selected: String, dark: Boolean, narrow: Boolean, onPick: (String) -> Unit) {
    Column(Modifier.width(if (narrow) 64.dp else 92.dp).fillMaxHeight().background(MaterialTheme.colorScheme.surface).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Image(painterResource(if (dark) "brand/ody_mark_dark.png" else "brand/ody_mark.png"), null, Modifier.size(if (narrow) 36.dp else 48.dp))
        Spacer(Modifier.height(8.dp))
        Screens.groups.forEach { RailItem(it, it.id == selected, narrow, onPick) }
        Spacer(Modifier.weight(1f))
        RailItem(Screens.settingsGroup, selected == "settings", narrow, onPick)
    }
}

@Composable
private fun RailItem(g: NavGroup, on: Boolean, narrow: Boolean, onPick: (String) -> Unit) {
    val bg = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val fg = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.width(if (narrow) 52.dp else 76.dp).background(bg, RoundedCornerShape(18.dp)).clickable { onPick(g.id) }.padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(iconFor(g.id), null, Modifier.size(26.dp), tint = fg)
        if (!narrow) Text(g.title, fontSize = 13.sp, color = fg, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun TopBar(activity: BusinessType, model: AppModel, dark: Boolean, narrow: Boolean, onToggleTheme: () -> Unit, onChangeActivity: () -> Unit, onOpenMobile: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Text(model.data.shopName.ifBlank { "محل التجربة" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(activity.nameAr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!narrow) {
            val sh = model.currentShift
            Pill(if (sh != null) "وردية مفتوحة · ${sh.employee}" else "مفيش وردية")
            Pill(model.me.name + when (model.me.role) { "owner" -> " (مدير)"; "manager" -> " (مدير مساعد)"; else -> " (كاشير)" })
        }
        MobileSyncButton(model, onOpenMobile)
        if (model.data.ownerCode.isNotBlank() || model.data.employees.any { it.code.isNotBlank() }) OutlinedButton(onClick = { model.logout() }) { Text("قفل") }
        OutlinedButton(onClick = onToggleTheme) { Text(if (dark) "فاتح" else "غامق") }
        OutlinedButton(onClick = onChangeActivity) { Text("تغيير النشاط") }
    }
}

/**
 * حالة الاستلام من الموبايل في الشريط العلوي: ظاهرة على كل الشاشات.
 * مربوط: آخر استلام + زرار «استلام من الموبايل». مش مربوط: زرار يوديه الإعدادات.
 * الربط مش متظبط في البناء: بيقول كده بصراحة بدل ما يسكت.
 */
@Composable
private fun MobileSyncButton(model: AppModel, onOpenMobile: () -> Unit) {
    val scope = rememberCoroutineScope()
    val text = com.amr3d.odycash.google.syncPillText(
        configured = GoogleSync.configured,
        linked = GoogleSync.linked,
        busy = GoogleSync.busy,
        lastError = GoogleSync.lastError,
        lastSyncLabel = GoogleSync.lastSyncLabel(),
    )
    // أي حالة سيئة بتبان بلون التحذير: النسخة مش متظبطة، أو آخر محاولة فشلت
    Pill(text, bad = !GoogleSync.configured || GoogleSync.lastError.isNotBlank())
    if (GoogleSync.configured && GoogleSync.linked && GoogleSync.accountEmail.isNotBlank()) Pill(GoogleSync.accountEmail)
    if (GoogleSync.configured && GoogleSync.linked) {
        OutlinedButton(onClick = { scope.launch { GoogleSync.syncNow(model) } }, enabled = !GoogleSync.busy) { Text("استلام من الموبايل") }
    } else {
        // الزرار ما بيتخفيش في أي حالة: المستخدم لازم يلاقي حاجة يدوس عليها
        OutlinedButton(onClick = onOpenMobile) { Text("ربط الموبايل") }
    }
}

@Composable
fun Pill(t: String, bad: Boolean = false) = Surface(
    shape = RoundedCornerShape(14.dp),
    color = if (bad) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(1.dp, if (bad) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline),
) { Text(t, Modifier.padding(horizontal = 12.dp, vertical = 6.dp), fontSize = 14.sp, color = if (bad) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface) }
