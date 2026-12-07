package com.example.batterysaver

import android.content.Context

class Prefs(c: Context) {
    private val sp = c.getSharedPreferences("prefs", Context.MODE_PRIVATE)
    var fullAlert: Boolean
        get() = sp.getBoolean("full_alert", true)
        set(v) = sp.edit().putBoolean("full_alert", v).apply()
    var heatAlert: Boolean
        get() = sp.getBoolean("heat_alert", true)
        set(v) = sp.edit().putBoolean("heat_alert", v).apply()
    var heatThreshold: Int
        get() = sp.getInt("heat_th", 40)
        set(v) = sp.edit().putInt("heat_th", v).apply()
    var fullNotified: Boolean
        get() = sp.getBoolean("full_notified", false)
        set(v) = sp.edit().putBoolean("full_notified", v).apply()
    var heatLast: Long
        get() = sp.getLong("heat_last", 0L)
        set(v) = sp.edit().putLong("heat_last", v).apply()
}
