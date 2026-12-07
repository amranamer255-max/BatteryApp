package com.example.batterysaver

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

enum class Mode(val title: String, val brightness: Int, val timeoutMs: Int) {
    NORMAL("عادي", 150, 60_000),
    MEDIUM("متوسط", 100, 30_000),
    MAX("أقصى توفير", 40, 15_000)
}

fun canWriteSettings(ctx: Context) = Settings.System.canWrite(ctx)

fun requestWriteSettings(ctx: Context) = ctx.startActivity(
    Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${ctx.packageName}"))
)

fun applyMode(ctx: Context, m: Mode) {
    val cr = ctx.contentResolver
    Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
    Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, m.brightness)
    Settings.System.putInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, m.timeoutMs)
}

fun openWifiPanel(ctx: Context) = ctx.startActivity(Intent(Settings.Panel.ACTION_WIFI))
fun openBluetoothSettings(ctx: Context) = ctx.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
fun openBatterySaver(ctx: Context) = ctx.startActivity(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))

fun smartTips(ctx: Context, info: BatteryInfo): List<String> {
    val cr = ctx.contentResolver
    val tips = mutableListOf<String>()
    val br = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, 128)
    val to = Settings.System.getInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, 30_000)
    if (br > 180) tips += "السطوع مرتفع، خفّضه أو فعّل السطوع التلقائي."
    if (to > 60_000) tips += "مهلة إطفاء الشاشة طويلة، اجعلها 30 ثانية أو أقل."
    if (info.tempC >= 40) tips += "الحرارة مرتفعة، أخرج الجهاز من الغطاء وتجنب الألعاب أثناء الشحن."
    if (info.level < 20 && !info.charging) tips += "البطارية منخفضة، فعّل وضع أقصى توفير."
    tips += "أوقف البلوتوث والواي فاي عند عدم الحاجة إليهما."
    tips += "أوقف الموقع (GPS) للتطبيقات التي لا تحتاجه."
    return tips
}
