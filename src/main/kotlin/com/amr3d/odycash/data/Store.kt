package com.amr3d.odycash.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

@Serializable
data class AppData(val schema: Int = 1, val shopName: String = "", val activityId: String = "", val items: List<com.amr3d.odycash.model.StockItem> = emptyList(),
    val allowSellBelowStock: Boolean = false, val log: List<com.amr3d.odycash.model.LogEntry> = emptyList(),
    val setupDone: Boolean = false, val features: com.amr3d.odycash.model.Features = com.amr3d.odycash.model.Features(),
    val suppliers: List<com.amr3d.odycash.model.Supplier> = emptyList(), val purchases: List<com.amr3d.odycash.model.Purchase> = emptyList(),
    /** أصناف مسجّلة من الموبايل مستنية مراجعة المدير + أرقام اللي اتراجع منها (عشان ما تتكررش). */
    val inbox: List<com.amr3d.odycash.model.MobileRequest> = emptyList(), val importedIds: List<String> = emptyList(),
    /** فواتير معلّقة مستنية تكمّلها. */
    val held: List<com.amr3d.odycash.model.HeldInvoice> = emptyList(),
    val invoices: List<com.amr3d.odycash.model.Invoice> = emptyList(), val nextNo: Int = 1,
    val shifts: List<com.amr3d.odycash.model.Shift> = emptyList(), val moves: List<com.amr3d.odycash.model.CashMove> = emptyList(),
    val customers: List<com.amr3d.odycash.model.Customer> = emptyList(),
    val employees: List<com.amr3d.odycash.model.Employee> = emptyList(), val ownerCode: String = "")

data class Loaded(val data: AppData, val restoredFromBackup: Boolean)

/** حفظ آمن: كتابة في ملف مؤقت + تحقق + نسخة احتياطية متتابعة + نقل ذري. لو الملف الأساسي باظ بنرجع آخر نسخة سليمة. */
class Store(private val dir: File, private val keep: Int = 5) {
    private val main = File(dir, "data.json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun save(d: AppData): Result<Unit> = runCatching {
        dir.mkdirs()
        val tmp = File(dir, "data.json.tmp")
        val text = json.encodeToString(d)
        FileOutputStream(tmp).use { it.write(text.toByteArray()); it.fd.sync() }
        json.decodeFromString<AppData>(tmp.readText())          // تأكد إن اللي اتكتب سليم
        if (main.exists()) rotate()
        Files.move(tmp.toPath(), main.toPath(), REPLACE_EXISTING, ATOMIC_MOVE)
    }

    private fun bak(i: Int) = File(dir, "data.json.bak$i")
    private fun rotate() {
        for (i in keep downTo 2) if (bak(i - 1).exists()) Files.move(bak(i - 1).toPath(), bak(i).toPath(), REPLACE_EXISTING)
        Files.copy(main.toPath(), bak(1).toPath(), REPLACE_EXISTING)
    }

    fun load(): Loaded {
        read(main)?.let { return Loaded(it, false) }
        for (i in 1..keep) read(bak(i))?.let { return Loaded(it, true) }
        return Loaded(AppData(), false)
    }
    private fun read(f: File): AppData? = if (!f.exists()) null else runCatching { json.decodeFromString<AppData>(f.readText()) }.getOrNull()
}
