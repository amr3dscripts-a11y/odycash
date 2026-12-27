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
import com.odycash.app.core.PurchaseOrder
import com.odycash.app.core.StocktakeCount
import java.util.concurrent.TimeUnit

/**
 * فحص الخلفية (اختياري من صفحة «حول»): كل ساعة يقرأ ملفات كاشيرك من درايف
 * ويبعت إشعار لو في جديد. النظام هو اللي بيحدد وقت التنفيذ الفعلي، والبطارية
 * ممكن تأخّره. بيشتغل بس لو حساب كاشيرك مربوط.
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
            val sum = d.findSummary()?.let { CasherkParser.parse(d.readText(it.id)) }
            val counts = d.listCountFiles().take(40).mapNotNull { StocktakeCount.parse(d.readText(it.id)) }
            val pos = d.listPoFiles().take(60).mapNotNull { PurchaseOrder.parse(d.readText(it.id), it.id) }
            val low = sum?.lowStock ?: emptyList()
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

        fun isEnabled(context: Context): Boolean =
            context.getSharedPreferences("shopinfo", Context.MODE_PRIVATE).getBoolean(PREF_KEY, false)

        fun setEnabled(context: Context, enabled: Boolean) {
            val app = context.applicationContext
            app.getSharedPreferences("shopinfo", Context.MODE_PRIVATE).edit().putBoolean(PREF_KEY, enabled).apply()
            val wm = WorkManager.getInstance(app)
            if (enabled) {
                AlertChecker.ensureChannel(app)
                val req = PeriodicWorkRequestBuilder<CasherkCheckWorker>(1, TimeUnit.HOURS)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build()
                wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
            } else {
                wm.cancelUniqueWork(WORK_NAME)
            }
        }
    }
}
