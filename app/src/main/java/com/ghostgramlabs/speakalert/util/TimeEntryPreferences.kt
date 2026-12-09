package com.ghostgramlabs.speakalert.util

import android.content.Context

/**
 * Whether the time picker opens as the clock dial or as scroll wheels. The dialog remembers the
 * mode last switched to, so someone who prefers the wheels gets them straight away. Kept in
 * SharedPreferences, like [WeekStartPreferences], because the dialog reads it synchronously when
 * it opens.
 */
internal object TimeEntryPreferences {
    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("time_entry", Context.MODE_PRIVATE)

    fun prefersWheel(context: Context): Boolean = prefs(context).getBoolean("prefers_wheel", false)

    fun setPrefersWheel(context: Context, wheel: Boolean) {
        prefs(context).edit().putBoolean("prefers_wheel", wheel).apply()
    }
}
