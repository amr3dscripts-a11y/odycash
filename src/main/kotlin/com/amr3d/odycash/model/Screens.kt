package com.amr3d.odycash.model

/** سجل الصفحات كلها (من المشروع القديم + المواصفات). الحضور اتشال. `only` = الأنشطة اللي بتظهر فيها، `needs` = ميزة لازم تكون مفعّلة. */
data class NavGroup(val id: String, val title: String, val icon: String)
data class Screen(val id: String, val title: String, val group: String, val only: Set<String>? = null, val needs: String? = null)

object Screens {
    val groups = listOf(
        NavGroup("summary", "الملخص", "▦"), NavGroup("sale", "البيع", "🧾"), NavGroup("stock", "المخزون", "📦"),
        NavGroup("supply", "التوريد", "🚚"), NavGroup("money", "الفلوس", "💵"), NavGroup("team", "الفريق", "👥"),
    )
    val settingsGroup = NavGroup("settings", "الإعدادات", "⚙")
    val all = listOf(
        Screen("summary", "ملخص المدير", "summary"), Screen("day", "آخر اليوم", "summary"),
        Screen("reports", "التقارير", "summary"), Screen("exceptions", "الاستثناءات", "summary"),
        Screen("sale", "البيع", "sale", setOf("super", "cloth", "gold")),
        Screen("tables", "الطاولات", "sale", setOf("rest")),
        Screen("hall", "القاعة", "sale", setOf("ps")),
        Screen("invoices", "الفواتير", "sale"),
        Screen("exchange", "الاستبدال", "sale", setOf("cloth")),
        Screen("returns", "المرتجعات والاستبدال", "sale", setOf("super")),
        Screen("gold-buy", "شراء ذهب مستعمل", "sale", setOf("gold")),
        Screen("delivery", "التوصيل", "sale", setOf("super", "rest")),
        Screen("stock", "المخزون", "stock"),
        Screen("transfer", "نقل بين المخزن والمحل", "stock", needs = "warehouse"),
        Screen("stocktake", "الجرد", "stock"), Screen("mobile-items", "أصناف من الموبايل", "stock"),
        Screen("dead", "الراكد", "stock", setOf("super", "cloth")),
        Screen("price-raise", "رفع الأسعار", "stock"), Screen("offers", "العروض", "stock"),
        Screen("waste", "الهالك والتالف", "stock", setOf("super")), Screen("production", "التصنيع داخل المحل", "stock", setOf("super")),
        Screen("receive", "استلام بضاعة", "supply"), Screen("purchases", "المشتريات", "supply"),
        Screen("suppliers", "الموردين", "supply"), Screen("supplier-return", "مرتجع مورد", "supply"),
        Screen("supply-orders", "طلبات التوريد", "supply"),
        Screen("shifts", "الدرج والورديات", "money"), Screen("expenses", "المصروفات", "money"),
        Screen("customers", "العملاء والآجل", "money", needs = "credit"),
        Screen("cheques", "الشيكات", "money", setOf("super", "cloth", "gold"), needs = "credit"),
        Screen("permissions", "الموظفين والصلاحيات", "team"),
        Screen("settings", "الإعدادات", "settings"), Screen("backup", "النسخ الاحتياطي", "settings"),
    )
    fun forActivity(id: String, f: Features) = all.filter {
        (it.only == null || id in it.only) && (it.needs == null || (it.needs == "warehouse" && f.warehouse) || (it.needs == "credit" && f.credit))
    }
    /** الصفحات اللي اتبنت فعلًا. الباقي بيظهر "في الطريق". */
    fun isBuilt(activityId: String, screenId: String) = (screenId == "sale" && activityId == "super") ||
        (screenId == "stock" && activityId != "gold") || screenId in setOf("settings", "receive", "suppliers", "transfer", "mobile-items", "shifts", "expenses", "invoices", "customers", "day", "summary", "exceptions", "permissions", "reports", "backup", "offers", "price-raise", "stocktake", "waste", "production", "supplier-return", "purchases", "supply-orders", "cheques", "returns", "delivery") || (screenId == "dead" && activityId == "super")
}
