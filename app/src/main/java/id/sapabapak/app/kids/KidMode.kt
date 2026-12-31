package id.sapabapak.app.kids

import id.sapabapak.app.logic.*

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.view.*
import android.widget.*
import java.util.Calendar
import id.sapabapak.app.MainActivity
import id.sapabapak.app.Logic
import id.sapabapak.app.R
import id.sapabapak.app.home.*
import id.sapabapak.app.i18n.*
import id.sapabapak.app.security.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*

/** Mode anak terkunci, batas waktu layar, dan jam istirahat anak. */
internal val MainActivity.kidLock get() = prefs.getBoolean("kid_lock", false)

internal fun MainActivity.kidUsedSeconds(): Long {
    val today = Calendar.getInstance().get(Calendar.DAY_OF_YEAR).toString() + "-" +
        Calendar.getInstance().get(Calendar.YEAR)
    if (prefs.getString("kid_used_day", "") != today) {
        prefs.edit().putString("kid_used_day", today)
            .putLong("kid_used_seconds", 0L).apply()
        return 0L
    }
    return prefs.getLong("kid_used_seconds", 0L)
}

internal fun MainActivity.tickKidUsage() {
    if (!kidLock || screen != "home") return
    val used = kidUsedSeconds() + 1 // tick 500ms dihitung kasar per detik layar anak
    prefs.edit().putLong("kid_used_seconds", used).apply()
    if (kidRestNeeded()) showKidRest()
}

internal fun MainActivity.kidRestNeeded(): Boolean {
    if (!prefsInitialized || !kidLock) return false
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return Logic.isBedtime(hour, prefs.getInt("kid_bed_start", 20),
            prefs.getInt("kid_bed_end", 6)) && prefs.getBoolean("kid_bedtime_on", false) ||
        Logic.screenTimeExceeded(kidUsedSeconds(), prefs.getInt("kid_limit_min", 0))
}

internal fun MainActivity.showKidRest() {
    screen = "kid-rest"
    val p = page()
    p.addView(mascotArt(120).apply { layoutParams = lp(-1, dp(130)) })
    p.addView(text(t("rest_title"), 32f, teal, true, true).apply { setPadding(0, dp(14), 0, 0) })
    p.addView(text(t("rest_desc"), 17f, muted, false, true).apply {
        setPadding(dp(12), dp(10), dp(12), 0); setLineSpacing(0f, 1.3f) })
    p.addView(wideButton(t("unlock_parent"), R.drawable.ic_key, teal, Color.WHITE) {
        gatePin {
            prefs.edit().putBoolean("kid_lock", false)
                .putLong("kid_used_seconds", 0L).apply()
            showHome()
        }
    }.apply { layoutParams = lp(-1, -2).apply { topMargin = dp(22) } })
    setContent(scroll(p))
}
