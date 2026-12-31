package id.sapabapak.app.widgets

import id.sapabapak.app.logic.*

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.view.*
import android.widget.*
import id.sapabapak.app.MainActivity
import id.sapabapak.app.Logic
import id.sapabapak.app.R
import id.sapabapak.app.home.*
import id.sapabapak.app.profile.*
import id.sapabapak.app.settings.*
import id.sapabapak.app.theme.*
import id.sapabapak.app.ui.*

/** Widget Beranda: pilihan tampil, urutan, ukuran setengah/penuh dan tinggi. */

// ---------- widget Beranda ----------
internal fun MainActivity.widgetsOn(): List<String> {
    val saved = prefs.getString("widgets_on_${prof.id}", null)
    return if (saved == null) Logic.defaultWidgets(prof.id)
    else saved.split(",").filter { it.isNotBlank() }
}

internal fun MainActivity.widgetOrder(): List<String> = Logic.widgetOrder(
    (prefs.getString("widgets_order", "") ?: "").split(",").filter { it.isNotBlank() })

/** Lebar widget tersimpan per profil; kunci lama global jadi cadangan. */
internal fun MainActivity.widgetFull(id: String): Boolean {
    val def = Logic.widgets.first { it.id == id }
    val key = "widget_full_${prof.id}_$id"
    return if (prefs.contains(key)) prefs.getBoolean(key, def.full)
    else prefs.getBoolean("widget_full_$id", def.full)
}

/** Tinggi widget Pendek/Sedang/Tinggi (0/1/2), tersimpan per profil. */
internal fun MainActivity.widgetHeight(id: String): Int =
    prefs.getInt("widget_height_${prof.id}_$id", 1).coerceIn(0, 2)

internal fun MainActivity.saveWidgetSize(id: String, full: Boolean, level: Int) {
    prefs.edit()
        .putBoolean("widget_full_${prof.id}_$id", full)
        .putInt("widget_height_${prof.id}_$id", level.coerceIn(0, 2))
        .apply()
}

internal fun MainActivity.editTextWidget(key: String, title: String, hint: String) {
    val input = themedInput(hint).apply {
        setText(prefs.getString(key, "") ?: "")
        setSelection(text.length)
    }
    showDialog(title, "Tulis di bawah ini, lalu ketuk Simpan.", input, "Simpan", {
        prefs.edit().putString(key, input.text.toString().trim()).apply()
        restoreScrollOnce = true; showHome(); true
    })
}

internal fun MainActivity.widgetIcon(id: String): Pair<Int, Int> = when (id) {
    "kata" -> R.drawable.ic_sparkle to settingColor("#C98A1B")
    "sholat" -> R.drawable.ic_mosque to teal
    "taspen" -> R.drawable.ic_wallet to settingColor("#0B6B4F")
    "kalender" -> R.drawable.ic_calendar to settingColor("#2563A8")
    "cuaca" -> R.drawable.ic_cloud to settingColor("#1E88C7")
    "kontak" -> R.drawable.ic_people to settingColor("#C13584")
    "sering" -> R.drawable.ic_star to settingColor("#D97706")
    "catatan" -> R.drawable.ic_note to settingColor("#7A5A00")
    "pengingat" -> R.drawable.ic_bell to settingColor("#B91C1C")
    "foto" -> R.drawable.ic_photo to settingColor("#7C3AED")
    "jamdunia" -> R.drawable.ic_globe to settingColor("#0F766E")
    "terakhir" -> R.drawable.ic_clock to settingColor("#2563A8")
    "senter" -> R.drawable.ic_sun to settingColor("#D97706")
    "kalkulator" -> R.drawable.ic_grid to settingColor("#5B54C7")
    "hitung" -> R.drawable.ic_star to settingColor("#0EA5A4")
    "timer" -> R.drawable.ic_clock to settingColor("#B91C1C")
    "musik" -> R.drawable.ic_chat to settingColor("#1DB954")
    "peta" -> R.drawable.ic_globe to settingColor("#34A853")
    "cerita" -> R.drawable.ic_book to settingColor("#7C3AED")
    "suara" -> R.drawable.ic_chat to settingColor("#C2487A")
    "obat" -> R.drawable.ic_heart to settingColor("#C2487A")
    "acara" -> R.drawable.ic_calendar to settingColor("#2563A8")
    else -> R.drawable.ic_battery to settingColor("#2E7D32")
}
