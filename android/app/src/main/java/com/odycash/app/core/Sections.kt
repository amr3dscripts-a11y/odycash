package com.odycash.app.core

/**
 * أقسام النشاط. القايمة نفسها في biz-schema.json (مصدر الحقيقة)، والكود هنا بيحكم
 * التسميات القديمة بس: من نسخة ويندوز 572720e أقسام السوبر ماركت بقت ١٨ قسم + «أخرى»،
 * وترقية ويندوز (Store.kt، superGroups) بتغيّر تلات أسماء قديمة، فالتطبيق بيسمّيها بنفس الطريقة.
 */
object Sections {

    const val OTHER = "أخرى"

    /** نفس خريطة الترقية v3 في Store.kt (superGroups). */
    private val LEGACY = mapOf(
        "بقالة" to "بقالة جافة",
        "ألبان وجبن" to "ألبان وأجبان",
        "حلويات وسناكس" to "سناكس وبسكويت",
    )

    /** الاسم القديم بيرجع بالجديد، والاسم اللي مش في الخريطة بيرجع زي ما هو. */
    fun normalize(group: String?): String {
        val g = group?.trim().orEmpty()
        if (g.isEmpty()) return OTHER
        return LEGACY[g] ?: g
    }

    /** القايمة بأسماء مطبّعة، من غير تكرار، وبنفس الترتيب. */
    fun normalizeAll(groups: List<String>): List<String> {
        val out = LinkedHashSet<String>()
        groups.forEach { out.add(normalize(it)) }
        return out.toList()
    }

    fun known(groups: List<String>, group: String?): Boolean =
        groups.isNotEmpty() && groups.contains(normalize(group))

    /** عدد الأقسام الحقيقية: كل حاجة ما عدا «أخرى». */
    fun realCount(groups: List<String>): Int = groups.count { it != OTHER }
}
