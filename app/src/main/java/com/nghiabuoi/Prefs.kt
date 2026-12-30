package com.nghiabuoi

import android.content.Context

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("nb", Context.MODE_PRIVATE)

    var headshot: Boolean
        get() = sp.getBoolean("headshot", true)
        set(v) = sp.edit().putBoolean("headshot", v).apply()

    var fixRung: Boolean
        get() = sp.getBoolean("fixRung", false)
        set(v) = sp.edit().putBoolean("fixRung", v).apply()

    var fixRecoil: Boolean
        get() = sp.getBoolean("fixRecoil", false)
        set(v) = sp.edit().putBoolean("fixRecoil", v).apply()

    var fixOvershoot: Boolean
        get() = sp.getBoolean("fixOvershoot", false)
        set(v) = sp.edit().putBoolean("fixOvershoot", v).apply()

    var calibrated: Boolean
        get() = sp.getBoolean("calibrated", false)
        set(v) = sp.edit().putBoolean("calibrated", v).apply()

    var calOffX: Float
        get() = sp.getFloat("calOffX", 0f)
        set(v) = sp.edit().putFloat("calOffX", v).apply()

    var calOffY: Float
        get() = sp.getFloat("calOffY", 0f)
        set(v) = sp.edit().putFloat("calOffY", v).apply()
}
