package com.example.batterysaver

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class MonitorWorker(private val ctx: Context, p: WorkerParameters) : CoroutineWorker(ctx, p) {
    override suspend fun doWork(): Result {
        val info = readBattery(ctx)
        val now = System.currentTimeMillis()
        val dao = AppDb.get(ctx).dao()
        dao.insert(BatteryLog(time = now, level = info.level, temp = info.tempC, charging = info.charging))
        dao.prune(now - 8L * 24 * 3_600_000)

        val prefs = Prefs(ctx)
        if (prefs.fullAlert) {
            if (info.charging && info.level >= 100 && !prefs.fullNotified) {
                Notifier.notify(ctx, 1, "اكتمل الشحن", "افصل الشاحن للحفاظ على عمر البطارية")
                prefs.fullNotified = true
            }
            if (!info.charging) prefs.fullNotified = false
        }
        if (prefs.heatAlert && info.tempC >= prefs.heatThreshold && now - prefs.heatLast > 30 * 60_000) {
            Notifier.notify(ctx, 2, "حرارة مرتفعة", "حرارة البطارية ${info.tempC}°م، أوقف الشحن أو الاستخدام الثقيل")
            prefs.heatLast = now
        }
        return Result.success()
    }
}
