package com.example.batterysaver

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Process
import android.provider.Settings
import java.util.Calendar

data class AppUse(val name: String, val minutes: Long)

fun hasUsageAccess(ctx: Context): Boolean {
    val ops = ctx.getSystemService(AppOpsManager::class.java)
    return ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName) ==
            AppOpsManager.MODE_ALLOWED
}

fun openUsageAccessSettings(ctx: Context) =
    ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))

fun topApps(ctx: Context): List<AppUse> {
    val usm = ctx.getSystemService(UsageStatsManager::class.java)
    val start = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
    }.timeInMillis
    val pm = ctx.packageManager
    return usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, System.currentTimeMillis())
        .filter { it.totalTimeInForeground > 60_000 && it.packageName != ctx.packageName }
        .groupBy { it.packageName }
        .map { (pkg, list) ->
            val label = try {
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            } catch (e: Exception) { pkg }
            AppUse(label, list.sumOf { it.totalTimeInForeground } / 60_000)
        }
        .sortedByDescending { it.minutes }
        .take(15)
}
