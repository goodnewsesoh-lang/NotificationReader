package com.notifreader.app

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.applicationContext
        .getSharedPreferences("notif_reader", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = sp.getBoolean("enabled", true)
        set(v) { sp.edit().putBoolean("enabled", v).apply() }

    var enabledApps: Set<String>
        get() = HashSet(sp.getStringSet("apps", emptySet()) ?: emptySet())
        set(v) { sp.edit().putStringSet("apps", HashSet(v)).apply() }

    var languageTag: String
        get() = sp.getString("lang", "") ?: ""
        set(v) { sp.edit().putString("lang", v).apply() }

    var voiceName: String
        get() = sp.getString("voice", "") ?: ""
        set(v) { sp.edit().putString("voice", v).apply() }

    var rate: Float
        get() = sp.getFloat("rate", 1.0f)
        set(v) { sp.edit().putFloat("rate", v).apply() }

    var volume: Float
        get() = sp.getFloat("volume", 1.0f)
        set(v) { sp.edit().putFloat("volume", v).apply() }

    var headphonesOnly: Boolean
        get() = sp.getBoolean("headphones_only", false)
        set(v) { sp.edit().putBoolean("headphones_only", v).apply() }

    var quietEnabled: Boolean
        get() = sp.getBoolean("quiet_enabled", false)
        set(v) { sp.edit().putBoolean("quiet_enabled", v).apply() }

    /** Minutes after midnight. */
    var quietStart: Int
        get() = sp.getInt("quiet_start", 22 * 60)
        set(v) { sp.edit().putInt("quiet_start", v).apply() }

    /** Minutes after midnight. */
    var quietEnd: Int
        get() = sp.getInt("quiet_end", 6 * 60)
        set(v) { sp.edit().putInt("quiet_end", v).apply() }

    var callsInQuiet: Boolean
        get() = sp.getBoolean("calls_in_quiet", true)
        set(v) { sp.edit().putBoolean("calls_in_quiet", v).apply() }
}
