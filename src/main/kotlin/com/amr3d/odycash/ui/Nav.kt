package com.amr3d.odycash.ui

enum class Group(val title: String, val icon: String) {
    SUMMARY("الملخص", "▦"), SALE("البيع", "🧾"), STOCK("المخزون", "📦"), SUPPLY("التوريد", "🚚"),
    MONEY("الفلوس", "💵"), TEAM("الفريق", "👥"), SETTINGS("الإعدادات", "⚙")
}

/**
 * سجل كل الصفحات (من المشروع القديم + ملف التصميم + المواصفات) عشان ما نفقدش حاجة.
 * only = الأنشطة اللي الصفحة بتظهر فيها (null = كل الأنشطة). الحضور مش موجود عن قصد (جهاز البصمة بره).
 */
enum class Page(val title: String, val group: Group, val only: Set<String>? = null) {
    SUMMARY("ملخص المدير", Group.SUMMARY), END_OF_DAY("آخر اليوم", Group.SUMMARY), REPORTS("التقارير", Group.SUMMARY),
    SALE("البيع", Group.SALE), INVOICES("الفواتير", Group.SALE), RETURNS("المرتجع", Group.SALE),
    EXCHANGE("الاستبدال", Group.SALE, setOf("cloth")),
    TABLES("الطاولات", Group.SALE, setOf("rest")), KITCHEN("المطبخ", Group.SALE, setOf("rest")), RESERVATIONS("الحجوزات", Group.SALE, setOf("rest")),
    HALL("القاعة", Group.SALE, setOf("ps")), PS_ASSETS("الدراعات والأصول", Group.SALE, setOf("ps")),
    GOLD_PRICE("سعر الجرام", Group.SALE, setOf("gold")), BUY_USED("شراء مستعمل", Group.SALE, setOf("gold")),
    REPAIRS("الصيانة", Group.SALE, setOf("mobile", "spare")), WORK_ORDERS("أوامر الشغل", Group.SALE, setOf("cameras")),
    PREORDERS("الطلبات المسبقة", Group.SALE, setOf("sweets")), VAN("العربية والمناديب", Group.SALE, setOf("wholesale")),
    STOCK("المخزون", Group.STOCK, null), STOCKTAKE("الجرد", Group.STOCK), WASTE("الهالك", Group.STOCK), DEAD_STOCK("الراكد", Group.STOCK),
    OFFERS("العروض", Group.STOCK), PRICE_RAISE("رفع الأسعار", Group.STOCK), BULK_ITEMS("أصناف بجملة", Group.STOCK),
    SERIAL("سجل السيريال", Group.STOCK, setOf("mobile", "spare", "cameras")), ROLLS("اللفات", Group.STOCK, setOf("electric")),
    COILS("الكويلات", Group.STOCK, setOf("vape")), LIQUIDS("السوائل", Group.STOCK, setOf("vape")),
    RECEIVE("استلام بضاعة", Group.SUPPLY), SUPPLY_ORDERS("طلبات التوريد", Group.SUPPLY), SUPPLIERS("الموردين", Group.SUPPLY),
    PURCHASES("المشتريات", Group.SUPPLY), SUPPLIER_RETURN("مرتجع مورد", Group.SUPPLY),
    CUSTOMERS("العملاء والآجل", Group.MONEY), CHEQUES("الشيكات", Group.MONEY, setOf("wholesale", "electric", "cameras")),
    SHIFTS("الورديات والدرج", Group.MONEY), EXPENSES("المصروفات", Group.MONEY), DELIVERY("التوصيل", Group.MONEY),
    EXCEPTIONS("الاستثناءات", Group.MONEY),
    PERMISSIONS("الموظفين والصلاحيات", Group.TEAM),
    SETTINGS("الإعدادات", Group.SETTINGS), BACKUP("النسخ الاحتياطي", Group.SETTINGS), LICENSE("الترخيص", Group.SETTINGS);

    fun visibleFor(activityId: String) = only == null || activityId in only
}
