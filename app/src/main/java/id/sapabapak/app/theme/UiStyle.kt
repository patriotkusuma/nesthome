package id.sapabapak.app.theme

import id.sapabapak.app.logic.*

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.view.*
import android.widget.*
import id.sapabapak.app.MainActivity
import id.sapabapak.app.Logic
import id.sapabapak.app.profile.*

/** Gaya tampilan UI aktif: dua belas gaya beda tata letak dan bentuk. */
internal val MainActivity.style get() = Logic.uiStyle(
    prefs.getString("style_${prof.id}", Logic.defaultStyle(prof.id))
        ?: Logic.defaultStyle(prof.id))

/** Gaya berlatar sendiri (neon, anak, minimal) menentukan terang/gelapnya. */
internal val MainActivity.styleDark get(): Boolean {
    if (style.bg.isEmpty()) return dark
    val c = Color.parseColor(style.bg)
    return (0.299 * Color.red(c) + 0.587 * Color.green(c) +
        0.114 * Color.blue(c)) < 110
}

internal fun MainActivity.styleColor(hex: String, fallback: Int) =
    if (hex.isEmpty()) fallback else Color.parseColor(hex)

internal fun MainActivity.styleRadius(radius: Int): Int = when (style.id) {
    "minimal" -> minOf(radius, 8)
    "majalah" -> minOf(radius, 5)
    "grid", "lansia" -> minOf(radius, 12)
    "lingkaran" -> maxOf(radius, 34)
    "anak" -> maxOf(radius, 24)
    "bento", "melayang" -> maxOf(radius, 22)
    "neon" -> maxOf(radius, 16)
    else -> radius
}
