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
import id.sapabapak.app.R
import id.sapabapak.app.profile.*

/** Wallpaper Beranda terang dan gelap, masing-masing 24 pilihan. */
// Wallpaper Beranda hasil generate, tersimpan per profil. Kontras
// tinggi mematikan wallpaper supaya tulisan tetap hitam di putih.
internal val MainActivity.wallpaperRes get() = listOf(
    R.drawable.wp_00, R.drawable.wp_01, R.drawable.wp_02, R.drawable.wp_03,
    R.drawable.wp_04, R.drawable.wp_05, R.drawable.wp_06, R.drawable.wp_07,
    R.drawable.wp_08, R.drawable.wp_09, R.drawable.wp_10, R.drawable.wp_11,
    R.drawable.wp_12, R.drawable.wp_13, R.drawable.wp_14, R.drawable.wp_15,
    R.drawable.wp_16, R.drawable.wp_17, R.drawable.wp_18, R.drawable.wp_19,
    R.drawable.wp_20, R.drawable.wp_21, R.drawable.wp_22, R.drawable.wp_23)

internal val MainActivity.wallpaperDarkRes get() = listOf(
    R.drawable.wpd_00, R.drawable.wpd_01, R.drawable.wpd_02, R.drawable.wpd_03,
    R.drawable.wpd_04, R.drawable.wpd_05, R.drawable.wpd_06, R.drawable.wpd_07,
    R.drawable.wpd_08, R.drawable.wpd_09, R.drawable.wpd_10, R.drawable.wpd_11,
    R.drawable.wpd_12, R.drawable.wpd_13, R.drawable.wpd_14, R.drawable.wpd_15,
    R.drawable.wpd_16, R.drawable.wpd_17, R.drawable.wpd_18, R.drawable.wpd_19,
    R.drawable.wpd_20, R.drawable.wpd_21, R.drawable.wpd_22, R.drawable.wpd_23)

/** Pilihan wallpaper terang dan gelap terpisah jelas, per profil. */
internal val MainActivity.lightWallpaperId get() =
    prefs.getString("wallpaper_${prof.id}", Logic.defaultWallpaper(prof.id))
        ?: Logic.defaultWallpaper(prof.id)

internal val MainActivity.darkWallpaperId get() =
    prefs.getString("wallpaper_gelap_${prof.id}",
        Logic.defaultDarkWallpaper(prof.id))
        ?: Logic.defaultDarkWallpaper(prof.id)

/** Tema/gaya gelap memakai wallpaper gelap, tulisan tetap terbaca. */
internal val MainActivity.wallpaperId get() =
    if (styleDark) darkWallpaperId else lightWallpaperId

internal fun MainActivity.wallpaperDefOf(id: String): Logic.WallpaperDef? =
    Logic.wallpaper(id) ?: Logic.darkWallpaper(id)

internal val MainActivity.wallpaperOn get() =
    !contrast && wallpaperDefOf(wallpaperId) != null

internal fun MainActivity.wallpaperResOf(id: String): Int {
    val d = Logic.darkWallpapers.indexOfFirst { it.id == id }
    if (d in wallpaperDarkRes.indices) return wallpaperDarkRes[d]
    val i = Logic.wallpapers.indexOfFirst { it.id == id }
    return if (i in wallpaperRes.indices) wallpaperRes[i] else wallpaperRes[0]
}
