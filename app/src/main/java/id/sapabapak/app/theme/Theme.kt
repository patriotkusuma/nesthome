package id.sapabapak.app.theme

import android.content.*
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.view.*
import android.widget.*
import id.sapabapak.app.MainActivity
import id.sapabapak.app.profile.*
import id.sapabapak.app.ui.*

/** Warna dan huruf tema aktif NestHome (terang, gelap, kontras tinggi). */
internal val MainActivity.contrast get() = prefs.getBoolean("kontras_tinggi", false)

internal val MainActivity.fontScale get() = (prefs.getFloat("ukuran_huruf", 1f)
    .coerceIn(1f, 1.3f) * style.fontBoost).coerceAtMost(1.45f)

internal val MainActivity.bg get() = when {
    contrast -> Color.WHITE
    style.bg.isNotEmpty() -> Color.parseColor(style.bg)
    dark -> Color.parseColor("#14201D")
    else -> Color.parseColor(prof.bg)
}

internal val MainActivity.card get() = when {
    contrast -> Color.WHITE
    style.card.isNotEmpty() -> Color.parseColor(style.card)
    dark -> Color.parseColor("#1E332E")
    else -> Color.WHITE
}

internal val MainActivity.ink get() = when {
    contrast -> Color.BLACK
    style.ink.isNotEmpty() -> Color.parseColor(style.ink)
    dark -> Color.parseColor("#FFF7E8")
    else -> Color.parseColor(prof.ink)
}

internal val MainActivity.muted get() = when {
    contrast -> Color.parseColor("#222222")
    style.muted.isNotEmpty() -> Color.parseColor(style.muted)
    dark -> Color.parseColor("#B9D2CB")
    else -> Color.parseColor(prof.muted)
}

internal val MainActivity.teal get() = if (contrast) Color.parseColor("#004D40")
    else styleColor(style.primary, Color.parseColor(prof.primary))

internal val MainActivity.tealSoft get() = if (styleDark) Color.parseColor("#14534C") else pastel(teal)

internal val MainActivity.gold get() = styleColor(style.accent, Color.parseColor(prof.accent))

internal val MainActivity.goldSoft get() = if (styleDark) Color.parseColor("#4A3A14") else pastel(gold)

/** Garis tepi kartu senada gaya: neon menyala, lansia tegas, lain lembut. */
internal val MainActivity.cardStroke get() = when {
    contrast -> Color.BLACK
    style.id == "neon" -> Color.parseColor("#2DD4EE")
    styleDark -> Color.parseColor("#2A4A43")
    style.id == "minimal" -> bg
    else -> Color.parseColor("#EFE3CB")
}
