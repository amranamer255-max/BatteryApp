package com.example.batterysaver

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import kotlin.math.abs

data class BatteryInfo(
    val level: Int,
    val charging: Boolean,
    val tempC: Float,
    val voltageV: Float,
    val currentMa: Int,
    val remaining: String
)

fun readBattery(ctx: Context): BatteryInfo {
    val i: Intent? = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
    val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val status = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
    val temp = (i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
    val volt = (i?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0) / 1000f
    val bm = ctx.getSystemService(BatteryManager::class.java)
    val raw = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
    // بعض الأجهزة تعيد التيار بالمللي أمبير وبعضها بالميكرو أمبير
    val currentUa = if (abs(raw) < 10_000) raw * 1000 else raw
    return BatteryInfo(
        level = level * 100 / scale,
        charging = charging,
        tempC = temp,
        voltageV = volt,
        currentMa = abs(currentUa) / 1000,
        remaining = remainingText(bm, charging, currentUa)
    )
}

private fun remainingText(bm: BatteryManager, charging: Boolean, currentUa: Int): String {
    val ms: Long = if (charging) {
        bm.computeChargeTimeRemaining()
    } else {
        val counterUah = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
        val cur = abs(currentUa)
        if (counterUah <= 0 || cur <= 0) -1 else (counterUah.toDouble() / cur * 3_600_000).toLong()
    }
    if (ms <= 0 || ms > 100L * 3_600_000) return "غير متاح"
    val h = ms / 3_600_000
    val m = (ms % 3_600_000) / 60_000
    return "${h} س ${m} د"
}
