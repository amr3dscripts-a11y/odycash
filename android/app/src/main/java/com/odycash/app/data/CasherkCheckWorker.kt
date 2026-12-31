package com.odycash.app.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.odycash.app.BuildConfig
import com.odycash.app.core.CasherkParser
import com.odycash.app.core.NewItemRequest
import com.odycash.app.core.NewSupplierRequest
import com.odycash.app.core.PurchaseOrder
import com.odycash.app.core.StocktakeCount
import java.util.concurrent.TimeUnit

/**
 * فحص الخلفية: كل ساعة يقرأ ملفات كاشيرك من درايف، يبعت إشعار لو في جديد،
 * ويحدّث الكاش المحفوظ على الجهاز — عشان التطبيق يفتح فورًا ببيانات قريبة من اللحظة.
 * النظام هو اللي بيحدد وقت التنفيذ الفعلي، والبطارية ممكن تأخّره.
 */
class CasherkCheckWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val clientId = BuildConfig.CASHERK_CLIENT_ID.trim()
        if (clientId.isBlank()) return Result.success()
        val auth = Auth(
            applicationContext, clientId, BuildConfig.CASHERK_CLIENT_SECRET.trim(),   // السر مطلوب لعميل Desktop (زي AppState)
            scope = Auth.SCOPE_APPDATA, prefsName = "auth_casherk",
        )
        if (!auth.isConnected) return Result.success()
        return try {
            val d = CasherkDrive(auth)
            val prev = SummaryCache.load(applicationContext)

            val summaryFile = d.findSummary()
            val summaryText = summaryFile?.let { d.readText(it.id) }

            /** يقرأ قائمة ملفات كاملة؛ لو النت قطع في النص، بيسيب نسخة آخر مرة بدل ما يمسحها. */
            fun entries(files: List<CasherkDrive.Remote>, before: List<SummaryCache.Entry>?): List<SummaryCache.Entry> =
                runCatching { files.map { f -> SummaryCache.Entry(f.id, f.modifiedTime, d.readText(f.id)) } }
                    .getOrElse { before ?: emptyList() }

            val poEntries = entries(d.listPoFiles().take(60), prev?.po)
            val countEntries = entries(d.listCountFiles().take(40), prev?.counts)
            val itemEntries = entries(d.listNewItemFiles().take(40), prev?.items)
            val supplierEntries = entries(d.listNewSupplierFiles().take(40), prev?.suppliers)

            val counts = countEntries.mapNotNull { StocktakeCount.parse(it.text)?.copy(driveId = it.id) }
            val pos = poEntries.mapNotNull { PurchaseOrder.parse(it.text, it.id) }
            val low = summaryText?.let { CasherkParser.parse(it) }?.lowStock ?: emptyList()

            AlertChecker.checkAndNotify(
                applicationContext,
                AlertChecker.Baseline(
                    submittedIds = counts.filter { it.status == "submitted" }.map { it.id }.toSet(),
                    lowIds = low.map { it.id }.toSet(),
                    lowNames = low.associate { it.id to it.name },
                    poStates = pos.associate { it.id to it.status },
                    poNumbers = pos.associate { it.id to it.number },
                ),
            )

            // كاش الفتح الفوري: نفس الملفات اللي اتقرأت فوق، محفوظة على الجهاز
            SummaryCache.save(
                applicationContext,
                SummaryCache.Snapshot(
                    savedAt = System.currentTimeMillis(),
                    summary = if (summaryFile != null && summaryText != null) {
                        SummaryCache.Entry(summaryFile.id, summaryFile.modifiedTime, summaryText)
                    } else prev?.summary,
                    po = poEntries,
                    counts = countEntries,
                    items = itemEntries,
                    suppliers = supplierEntries,
                ),
            )
            Result.success()
        } catch (e: java.io.IOException) {
            Result.retry()
        } catch (_: Exception) {
            Result.success()
        }
    }

    companion object {
        private const val WORK_NAME = "casherk-bg-check"
        private const val PREF_KEY = "bg_check_enabled"

        /** مفعّل افتراضيًا: البيانات تفضل طازة والتطبيق يفتح فورًا. المستخدم يقدر يقفله من «حول». */
        fun isEnabled(context: Context): Boolean =
            context.getSharedPreferences("shopinfo", Context.MODE_PRIVATE).getBoolean(PREF_KEY, true)

        fun setEnabled(context: Context, enabled: Boolean) {
            val app = context.applicationContext
            app.getSharedPreferences("shopinfo", Context.MODE_PRIVATE).edit().putBoolean(PREF_KEY, enabled).apply()
            val wm = WorkManager.getInstance(app)
            if (enabled) {
                AlertChecker.ensureChannel(app)
                wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request())
            } else {
                wm.cancelUniqueWork(WORK_NAME)
            }
        }

        /** يتظبط مرة بعد أول مزامنة ناجحة من غير ما يلخبط الجدول لو شغال أصلًا. */
        fun ensureScheduled(context: Context) {
            if (!isEnabled(context)) return
            val app = context.applicationContext
            runCatching {
                AlertChecker.ensureChannel(app)
                WorkManager.getInstance(app).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request())
            }
        }

        private fun request() = PeriodicWorkRequestBuilder<CasherkCheckWorker>(1, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
    }
}
